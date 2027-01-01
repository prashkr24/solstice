package app.solstice.jellyfin.core.data.repository

import android.app.UiModeManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.os.Build
import android.view.Display
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.diagnostics.LogRingBuffer
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppUpdateRelease
import app.solstice.jellyfin.core.model.AudioSinkCapability
import app.solstice.jellyfin.core.model.DeviceCapabilitiesReport
import app.solstice.jellyfin.core.model.DisplayModeInfo
import app.solstice.jellyfin.core.model.HdrFormatSupport
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.NativeExtensionStatus
import app.solstice.jellyfin.core.model.repository.DiagnosticsRepository
import app.solstice.jellyfin.core.network.companion.CompanionApiClient
import app.solstice.jellyfin.core.network.http.SolsticeClientConfig
import app.solstice.jellyfin.core.network.updater.GitHubReleaseClient
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DiagnosticsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val logRingBuffer: LogRingBuffer,
    private val companionApiClient: CompanionApiClient,
    private val gitHubReleaseClient: GitHubReleaseClient,
    private val clientConfig: SolsticeClientConfig,
    private val demoState: DemoCinemaState,
) : DiagnosticsRepository {

    override suspend fun collectDeviceCapabilities(): DeviceCapabilitiesReport = withContext(Dispatchers.IO) {
        val prefs = preferencesDataSource.preferences.first()
        val overrides = prefs.playback.exoPlayerOverrides

        val uiModeManager = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiModeManager?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)

        val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val defaultDisplay = displayManager?.getDisplay(Display.DEFAULT_DISPLAY)
        val supportedHdrTypes = extractDisplayHdrNames(defaultDisplay)

        val displayModes = defaultDisplay?.supportedModes?.map { mode ->
            val altRates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                mode.alternativeRefreshRates.toList()
            } else {
                emptyList()
            }
            DisplayModeInfo(
                modeId = mode.modeId,
                width = mode.physicalWidth,
                height = mode.physicalHeight,
                refreshRateHz = mode.refreshRate,
                supportedHdrTypes = supportedHdrTypes,
                alternativeRefreshRatesHz = altRates,
            )
        }.orEmpty()

        val activeModeId = defaultDisplay?.mode?.modeId ?: 0
        val audioCaps = collectAudioSinkCapabilities()

        val hasHdr10 = "HDR10" in supportedHdrTypes
        val hasHdr10Plus = "HDR10+" in supportedHdrTypes
        val hasHlg = "HLG" in supportedHdrTypes
        val hasDovi = "Dolby Vision" in supportedHdrTypes

        fun effective(supported: Boolean, override: HdrOverrideMode): Boolean =
            when (override) {
                HdrOverrideMode.AUTO -> supported
                HdrOverrideMode.FORCE_ENABLE -> true
                HdrOverrideMode.FORCE_DISABLE -> false
            }

        val hdrSupport = listOf(
            HdrFormatSupport("HDR10", hasHdr10, overrides.hdr10Override, effective(hasHdr10, overrides.hdr10Override)),
            HdrFormatSupport("HDR10+", hasHdr10Plus, overrides.hdr10PlusOverride, effective(hasHdr10Plus, overrides.hdr10PlusOverride)),
            HdrFormatSupport("HLG", hasHlg, HdrOverrideMode.AUTO, hasHlg),
            HdrFormatSupport("Dolby Vision P5", hasDovi, overrides.doviProfile5Override, effective(hasDovi, overrides.doviProfile5Override)),
            HdrFormatSupport("Dolby Vision P7", hasDovi, overrides.doviProfile7Override, effective(hasDovi, overrides.doviProfile7Override)),
            HdrFormatSupport("Dolby Vision P8", hasDovi, overrides.doviProfile8Override, effective(hasDovi, overrides.doviProfile8Override)),
        )

        val runtime = Runtime.getRuntime()
        val maxHeapMb = (runtime.maxMemory() / (1024L * 1024L)).toInt()
        val usedHeapMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()

        DeviceCapabilitiesReport(
            appVersion = clientConfig.clientVersion,
            buildType = "debug",
            deviceModel = Build.MODEL.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty(),
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            apiLevel = Build.VERSION.SDK_INT,
            isTvDevice = isTv,
            nativeExtensions = NativeExtensionStatus(
                ffmpegLoaded = isClassPresent("androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer"),
                av1Loaded = isClassPresent("androidx.media3.decoder.av1.Libdav1dVideoRenderer"),
                libassLoaded = isClassPresent("io.github.peerless2012.ass.media.AssHandler"),
                libmpvLoaded = isClassPresent("is.xyz.mpv.MPVLib"),
            ),
            displayModes = displayModes,
            activeDisplayModeId = activeModeId,
            audioCapabilities = audioCaps,
            hdrSupport = hdrSupport,
            maxHeapMb = maxHeapMb,
            usedHeapMb = usedHeapMb,
        )
    }

    override fun observeRecentLogs(maxLines: Int): Flow<List<LogEntry>> =
        logRingBuffer.observe(maxLines)

    override suspend fun uploadAppLogsToServer(): AppResult<LogUploadResult> = withContext(Dispatchers.IO) {
        val report = collectDeviceCapabilities()
        val payload = buildString {
            appendLine("=== Solstice Diagnostics Report ===")
            appendLine("App: ${report.appVersion} | Device: ${report.manufacturer} ${report.deviceModel} (Android ${report.androidVersion} / API ${report.apiLevel})")
            appendLine("FormFactor: ${if (report.isTvDevice) "Android TV" else "Phone/Tablet"} | Heap: ${report.usedHeapMb}/${report.maxHeapMb} MB")
            appendLine("Native: ffmpeg=${report.nativeExtensions.ffmpegLoaded}, av1=${report.nativeExtensions.av1Loaded}, libass=${report.nativeExtensions.libassLoaded}, mpv=${report.nativeExtensions.libmpvLoaded}")
            appendLine("--- Recent Logs ---")
            appendLine(logRingBuffer.snapshotText().ifBlank { "(no buffered logs)" })
        }

        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(
                LogUploadResult(
                    success = true,
                    serverLogFileName = "solstice_demo_client.log",
                    message = "Demo Mode: simulated client log upload (${payload.length} bytes)",
                ),
            )
        }
        companionApiClient.uploadClientLog(payload)
    }

    override suspend fun uploadMediaInfoToServer(itemId: String): AppResult<LogUploadResult> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val item = demoState.findItem(itemId)
                return@withContext AppResult.Success(
                    LogUploadResult(
                        success = true,
                        serverLogFileName = "mediainfo_${itemId}.log",
                        message = "Demo Mode: MediaInfo snapshot captured for ${item?.name ?: itemId}",
                    ),
                )
            }
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: return@withContext AppResult.Error("No active Jellyfin user")
            val itemUuid = sessionContext.parseUuidOrNull(itemId)
                ?: return@withContext AppResult.Error("Invalid itemId: $itemId")

            val payload = try {
                val dto = sessionContext.apiClient.libraryApi.getItem(userId = userUuid, itemId = itemUuid).content
                buildString {
                    appendLine("=== Solstice MediaInfo Diagnostic ===")
                    appendLine("Item: ${dto.name} (${dto.id}) | Type: ${dto.type}")
                    dto.mediaSources.orEmpty().forEachIndexed { idx, src ->
                        appendLine("Source #$idx: id=${src.id}, container=${src.container}, bitrate=${src.bitrate}, directPlay=${src.supportsDirectPlay}")
                        src.mediaStreams.orEmpty().forEach { s ->
                            appendLine("  Stream[${s.index}] ${s.type}: codec=${s.codec}, profile=${s.profile}, range=${s.videoRangeType}, ch=${s.channels}, lang=${s.language}, title=${s.displayTitle}")
                        }
                    }
                }
            } catch (t: Throwable) {
                return@withContext AppResult.Error(t.message ?: "Failed to read item MediaInfo", cause = t)
            }
            companionApiClient.uploadClientLog(payload)
        }

    override suspend fun checkForAppUpdate(): AppResult<AppUpdateRelease?> {
        val prefs = preferencesDataSource.preferences.first()
        val url = prefs.system.updateUrl.ifBlank { GitHubReleaseClient.DEFAULT_RELEASE_API_URL }
        return when (val result = gitHubReleaseClient.fetchLatestRelease(url, clientConfig.clientVersion)) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(result.data)
        }
    }

    private fun extractDisplayHdrNames(display: Display?): List<String> {
        if (display == null) return emptyList()
        @Suppress("DEPRECATION")
        val types = display.hdrCapabilities?.supportedHdrTypes ?: return emptyList()
        return types.toList().mapNotNull { code ->
            when (code) {
                Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION -> "Dolby Vision"
                Display.HdrCapabilities.HDR_TYPE_HDR10 -> "HDR10"
                Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS -> "HDR10+"
                Display.HdrCapabilities.HDR_TYPE_HLG -> "HLG"
                else -> null
            }
        }.distinct()
    }

    private fun collectAudioSinkCapabilities(): List<AudioSinkCapability> {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return emptyList()
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val capsByEncoding = linkedMapOf<Int, AudioSinkCapability>()
        devices.forEach { device ->
            val maxCh = device.channelCounts.maxOrNull() ?: 2
            val isPassthroughCapable = device.type == AudioDeviceInfo.TYPE_HDMI ||
                device.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && device.type == AudioDeviceInfo.TYPE_HDMI_EARC)
            device.encodings.forEach { enc ->
                val name = audioEncodingLabel(enc) ?: return@forEach
                val existing = capsByEncoding[enc]
                if (existing == null || maxCh > existing.maxChannels) {
                    capsByEncoding[enc] = AudioSinkCapability(
                        encodingName = name,
                        maxChannels = maxCh,
                        isPassthroughSupported = isPassthroughCapable && enc != AudioFormat.ENCODING_PCM_16BIT,
                    )
                }
            }
        }
        return capsByEncoding.values.toList()
    }

    private fun audioEncodingLabel(encoding: Int): String? =
        when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
            AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float"
            AudioFormat.ENCODING_AC3 -> "AC3 (Dolby Digital)"
            AudioFormat.ENCODING_E_AC3 -> "E-AC3 (Dolby Digital+)"
            AudioFormat.ENCODING_E_AC3_JOC -> "E-AC3 JOC (Dolby Atmos)"
            AudioFormat.ENCODING_DTS -> "DTS"
            AudioFormat.ENCODING_DTS_HD -> "DTS-HD"
            AudioFormat.ENCODING_DOLBY_TRUEHD -> "Dolby TrueHD"
            AudioFormat.ENCODING_AC4 -> "AC4"
            else -> null
        }

    private fun isClassPresent(className: String): Boolean =
        try {
            Class.forName(className)
            true
        } catch (_: Throwable) {
            false
        }
}
