package app.solstice.jellyfin.core.player

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import app.solstice.jellyfin.core.model.ExternalPlayerApp
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.StreamChoice
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Emitted by [SolsticePlaybackController] when playback is routed to an external video player
 * so the foreground Activity can launch [intent] via `ActivityResultLauncher` and pass results
 * back to [SolsticePlaybackController.onExternalPlayerResult].
 */
data class ExternalPlayerLaunchRequest(
    val item: MediaItem,
    val streamChoice: StreamChoice,
    val intent: Intent,
    val targetAppComponent: String,
    val startPositionMs: Long,
)

/**
 * Parsed return result from VLC, MX Player, mpv-android, or Vimu (Edge Case #20).
 */
data class ExternalPlayerReturnResult(
    val positionMs: Long?,
    val durationMs: Long?,
    val completed: Boolean,
    val endReason: String? = null,
)

/**
 * Discovers installed external video players (VLC, MX Player, mpv-android, Vimu, System Chooser),
 * builds comprehensive vendor-compatible launch Intents with title, headers, subtitle URIs, and
 * resume position extras, and parses return Intent resume positions for Jellyfin progress reporting
 * (Wholphin `PlayExternalPage` / Edge Case #20 parity).
 */
@Singleton
class ExternalPlayerLauncher @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    /**
     * Queries installed external video players capable of handling `ACTION_VIEW` for video streams.
     */
    fun discoverInstalledPlayers(): List<ExternalPlayerApp> {
        val probe = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("https://example.invalid/video.mkv"), "video/*")
        }
        val pm = context.packageManager
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    probe,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(probe, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrDefault(emptyList())

        val ownPackage = context.packageName
        return resolved
            .filter { it.activityInfo != null && it.activityInfo.packageName != ownPackage }
            .map { info ->
                val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
                ExternalPlayerApp(
                    name = info.loadLabel(pm)?.toString()?.takeIf { it.isNotBlank() }
                        ?: info.activityInfo.packageName,
                    componentIdentifier = component.flattenToString(),
                    packageName = info.activityInfo.packageName,
                )
            }
            .distinctBy { it.componentIdentifier }
            .sortedWith(
                compareBy<ExternalPlayerApp>(
                    { knownPlayerPriority(it.packageName) },
                    { it.name.lowercase() },
                ),
            )
    }

    /**
     * Builds a vendor-comprehensive `ACTION_VIEW` Intent covering VLC, MX Player, mpv-android,
     * Vimu, and the Android System Chooser.
     */
    fun buildLaunchIntent(
        item: MediaItem,
        streamChoice: StreamChoice,
        startPositionMs: Long,
        headers: Map<String, String> = emptyMap(),
        targetComponentIdentifier: String = "",
        chooserTitle: String = "Play with...",
    ): Intent {
        val mediaUri = Uri.parse(streamChoice.streamUrl)
        val mimeType = streamChoice.mimeType ?: inferVideoMimeType(streamChoice.mediaSource.container)

        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(mediaUri, mimeType)

            // Standard title extras (VLC, MX Player, mpv-android, Vimu)
            putExtra(EXTRA_TITLE, item.name)
            putExtra(EXTRA_VIMU_TITLE, item.name)

            // Resume position & return-result contract (Edge Case #20)
            putExtra(EXTRA_RETURN_RESULT, true)
            if (startPositionMs > 0L) {
                putExtra(EXTRA_POSITION, startPositionMs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                putExtra(EXTRA_START_POSITION_LONG, startPositionMs)
                putExtra(EXTRA_FROM_START, false)
            } else {
                putExtra(EXTRA_FROM_START, true)
            }

            // External subtitle URIs (MX Player `subs`/`subs.name`, VLC `subtitles_location`)
            val externalSubs = streamChoice.externalSubtitles
            if (externalSubs.isNotEmpty()) {
                val subUris = externalSubs.map { Uri.parse(it.url) }.toTypedArray()
                val subNames = externalSubs.map {
                    it.label ?: it.language ?: "Subtitle ${it.streamIndex}"
                }.toTypedArray()
                putExtra(EXTRA_MX_SUBS, subUris)
                putExtra(EXTRA_MX_SUBS_NAME, subNames)
                val preferredSub = externalSubs.firstOrNull { it.streamIndex == streamChoice.subtitleStreamIndex }
                    ?: externalSubs.first()
                putExtra(EXTRA_VLC_SUBTITLE_LOCATION, preferredSub.url)
                putExtra(EXTRA_MX_SUBS_ENABLE, arrayOf(Uri.parse(preferredSub.url)))
            }

            // HTTP auth/User-Agent headers (MX Player/mpv alternating array + Vimu Bundle)
            if (headers.isNotEmpty()) {
                val flatHeaders = headers.entries.flatMap { (k, v) -> listOf(k, v) }.toTypedArray()
                putExtra(EXTRA_HEADERS_ARRAY, flatHeaders)
                val headerBundle = Bundle().apply {
                    headers.forEach { (k, v) -> putString(k, v) }
                }
                putExtra(EXTRA_VIMU_HEADERS_BUNDLE, headerBundle)
            }
        }

        val parsedComponent = targetComponentIdentifier.takeIf { it.isNotBlank() }?.let {
            ComponentName.unflattenFromString(it)
        }
        return if (parsedComponent != null) {
            baseIntent.apply { component = parsedComponent }
        } else {
            Intent.createChooser(baseIntent, chooserTitle)
        }
    }

    /**
     * Parses resume position and completion flags returned by VLC, MX Player, mpv-android,
     * and Vimu via `ActivityResult` (Edge Case #20).
     */
    fun parseReturnResult(
        resultCode: Int,
        data: Intent?,
        fallbackDurationMs: Long = 0L,
    ): ExternalPlayerReturnResult {
        if (data == null) {
            return ExternalPlayerReturnResult(
                positionMs = null,
                durationMs = fallbackDurationMs.takeIf { it > 0L },
                completed = false,
                endReason = if (resultCode == Activity.RESULT_CANCELED) "canceled" else null,
            )
        }

        val extras = data.extras
        val endBy = extras?.getString(EXTRA_END_BY)?.lowercase()
        val parsedPosition = extractNumericExtra(extras, EXTRA_POSITION)
            ?: extractNumericExtra(extras, EXTRA_VLC_POSITION)
            ?: extractNumericExtra(extras, EXTRA_START_POSITION_LONG)
        val parsedDuration = extractNumericExtra(extras, EXTRA_DURATION)
            ?: extractNumericExtra(extras, EXTRA_VLC_DURATION)
            ?: fallbackDurationMs.takeIf { it > 0L }

        val completedByFlag = endBy == END_BY_COMPLETION
        val completedByPercent = parsedPosition != null &&
            parsedDuration != null &&
            parsedDuration > 0L &&
            (parsedPosition.toDouble() / parsedDuration.toDouble()) >= 0.95

        val completed = completedByFlag || completedByPercent
        val finalPosition = when {
            completedByFlag && parsedDuration != null && parsedDuration > 0L -> parsedDuration
            else -> parsedPosition?.coerceAtLeast(0L)
        }

        Timber.d(
            "External player return: resultCode=%d endBy=%s positionMs=%s durationMs=%s completed=%b",
            resultCode,
            endBy,
            finalPosition,
            parsedDuration,
            completed,
        )

        return ExternalPlayerReturnResult(
            positionMs = finalPosition,
            durationMs = parsedDuration,
            completed = completed,
            endReason = endBy,
        )
    }

    private fun extractNumericExtra(bundle: Bundle?, key: String): Long? {
        if (bundle == null || !bundle.containsKey(key)) return null
        @Suppress("DEPRECATION")
        return when (val raw = bundle.get(key)) {
            is Long -> raw
            is Int -> raw.toLong()
            is Double -> raw.toLong()
            is Float -> raw.toLong()
            is String -> raw.toLongOrNull()
            else -> null
        }
    }

    private fun inferVideoMimeType(container: String?): String = when (container?.lowercase()) {
        "mkv", "matroska" -> "video/x-matroska"
        "mp4", "m4v" -> "video/mp4"
        "webm" -> "video/webm"
        "ts", "mpegts", "m2ts" -> "video/mp2t"
        "m3u8" -> "application/x-mpegURL"
        "avi" -> "video/x-msvideo"
        else -> "video/*"
    }

    private fun knownPlayerPriority(packageName: String): Int = when {
        packageName.startsWith("org.videolan.vlc") -> 0
        packageName.startsWith("com.mxtech.videoplayer") -> 1
        packageName.startsWith("is.xyz.mpv") -> 2
        packageName.startsWith("net.gtvbox.videoplayer") -> 3 // Vimu
        packageName.startsWith("com.brouken.player") -> 4 // Just Player
        else -> 10
    }

    companion object {
        const val EXTRA_TITLE = "title"
        const val EXTRA_VIMU_TITLE = "forcename"
        const val EXTRA_POSITION = "position"
        const val EXTRA_VLC_POSITION = "extra_position"
        const val EXTRA_START_POSITION_LONG = "start_position"
        const val EXTRA_DURATION = "duration"
        const val EXTRA_VLC_DURATION = "extra_duration"
        const val EXTRA_FROM_START = "from_start"
        const val EXTRA_RETURN_RESULT = "return_result"
        const val EXTRA_END_BY = "end_by"
        const val END_BY_COMPLETION = "playback_completion"
        const val EXTRA_MX_SUBS = "subs"
        const val EXTRA_MX_SUBS_NAME = "subs.name"
        const val EXTRA_MX_SUBS_ENABLE = "subs.enable"
        const val EXTRA_VLC_SUBTITLE_LOCATION = "subtitles_location"
        const val EXTRA_HEADERS_ARRAY = "headers"
        const val EXTRA_VIMU_HEADERS_BUNDLE = "http_headers"
    }
}
