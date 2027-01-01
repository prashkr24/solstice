package app.solstice.jellyfin.core.network.updater

import android.os.Build
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppUpdateRelease
import app.solstice.jellyfin.core.network.di.NetworkJson
import app.solstice.jellyfin.core.network.di.StandardOkHttpClient
import app.solstice.jellyfin.core.network.http.awaitResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
internal data class GitHubReleaseDto(
    @SerialName("tag_name") val tagName: String = "",
    @SerialName("name") val name: String? = null,
    @SerialName("body") val body: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("draft") val draft: Boolean = false,
    @SerialName("prerelease") val prerelease: Boolean = false,
    @SerialName("assets") val assets: List<GitHubReleaseAssetDto> = emptyList(),
)

@Serializable
internal data class GitHubReleaseAssetDto(
    @SerialName("name") val name: String = "",
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    @SerialName("content_type") val contentType: String? = null,
    @SerialName("size") val size: Long = 0L,
)

/**
 * Semantic version parser & comparator supporting `v1.2.3`, `0.1.0-alpha01`, `1.2.0-beta.2`, etc.
 */
data class SemVer(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemVer> {

    override fun compareTo(other: SemVer): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        // Stable release > any pre-release of the same core version
        if (preRelease == null && other.preRelease == null) return 0
        if (preRelease == null) return 1
        if (other.preRelease == null) return -1
        return comparePreRelease(preRelease, other.preRelease)
    }

    companion object {
        private val SEMVER_REGEX = Regex("""^[vV]?(\d+)\.(\d+)(?:\.(\d+))?(?:-([0-9A-Za-z.-]+))?(?:\+.*)?$""")

        fun parse(raw: String?): SemVer? {
            val cleaned = raw?.trim() ?: return null
            val match = SEMVER_REGEX.matchEntire(cleaned) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: 0
            val pre = match.groupValues[4].takeIf { it.isNotBlank() }
            return SemVer(major = major, minor = minor, patch = patch, preRelease = pre)
        }

        private fun comparePreRelease(a: String, b: String): Int {
            val partsA = a.split('.', '-')
            val partsB = b.split('.', '-')
            val len = maxOf(partsA.size, partsB.size)
            for (i in 0 until len) {
                val segA = partsA.getOrNull(i) ?: return -1
                val segB = partsB.getOrNull(i) ?: return 1
                val cmp = compareAlphanumericSegment(segA, segB)
                if (cmp != 0) return cmp
            }
            return 0
        }

        private fun compareAlphanumericSegment(a: String, b: String): Int {
            val numA = a.toIntOrNull()
            val numB = b.toIntOrNull()
            if (numA != null && numB != null) return numA.compareTo(numB)
            // Split embedded digits like alpha01 vs alpha02
            val prefixA = a.takeWhile { !it.isDigit() }
            val prefixB = b.takeWhile { !it.isDigit() }
            if (prefixA.equals(prefixB, ignoreCase = true) && prefixA.isNotEmpty()) {
                val suffixA = a.drop(prefixA.length).toIntOrNull()
                val suffixB = b.drop(prefixB.length).toIntOrNull()
                if (suffixA != null && suffixB != null) return suffixA.compareTo(suffixB)
            }
            return a.compareTo(b, ignoreCase = true)
        }
    }
}

/**
 * GitHub Releases self-updater client (Domain 14 & Edge Case #11).
 * Uses `@StandardOkHttpClient` exclusively so Jellyfin credentials are never sent to GitHub.
 */
@Singleton
class GitHubReleaseClient @Inject constructor(
    @StandardOkHttpClient private val httpClient: OkHttpClient,
    @NetworkJson private val json: Json,
) {
    suspend fun fetchLatestRelease(
        releaseApiUrl: String = DEFAULT_RELEASE_API_URL,
        installedVersion: String,
        preferredAbis: List<String> = runCatching { Build.SUPPORTED_ABIS.toList() }.getOrDefault(emptyList()),
    ): AppResult<AppUpdateRelease> = withContext(Dispatchers.IO) {
        val targetUrl = releaseApiUrl.trim().ifEmpty { DEFAULT_RELEASE_API_URL }
        try {
            val request = Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .get()
                .build()

            httpClient.newCall(request).awaitResponse().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = "GitHub release check failed (HTTP ${response.code})",
                        errorCode = response.code,
                        isNetworkError = response.code >= 500,
                    )
                }

                val release = parseReleaseJson(
                    rawJson = body,
                    installedVersion = installedVersion,
                    preferredAbis = preferredAbis,
                    json = json,
                )
                AppResult.Success(release)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Failed to check GitHub release at %s", targetUrl)
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Could not check for updates",
                cause = t,
                isNetworkError = true,
            )
        }
    }

    companion object {
        const val DEFAULT_RELEASE_API_URL = "https://api.github.com/repos/prashkr24/solstice/releases/latest"
        private val APP_NOTE_REGEX = Regex("""<!--\s*app-note:\s*(.*?)\s*-->""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        internal fun parseReleaseJson(
            rawJson: String,
            installedVersion: String,
            preferredAbis: List<String>,
            json: Json,
        ): AppUpdateRelease {
            val dto = json.decodeFromString(GitHubReleaseDto.serializer(), rawJson)
            val apkUrl = selectBestApkAsset(dto.assets, preferredAbis)?.browserDownloadUrl
            val remoteVer = SemVer.parse(dto.tagName) ?: SemVer.parse(dto.name)
            val localVer = SemVer.parse(installedVersion)
            val isNewer = when {
                remoteVer != null && localVer != null -> remoteVer > localVer
                dto.tagName.isNotBlank() && installedVersion.isNotBlank() ->
                    dto.tagName.removePrefix("v") != installedVersion.removePrefix("v")
                else -> false
            }

            return AppUpdateRelease(
                versionTag = dto.tagName,
                versionName = dto.name?.takeIf { it.isNotBlank() } ?: dto.tagName,
                releaseNotesMarkdown = dto.body.orEmpty(),
                downloadUrl = apkUrl,
                publishedAtIso = dto.publishedAt,
                isNewerThanInstalled = isNewer,
            )
        }

        /**
         * Selects the best matching APK asset for the device's supported ABIs:
         * exact ABI match in priority order -> universal APK -> first `.apk` asset.
         */
        internal fun selectBestApkAsset(
            assets: List<GitHubReleaseAssetDto>,
            preferredAbis: List<String>,
        ): GitHubReleaseAssetDto? {
            val apkAssets = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    asset.browserDownloadUrl.isNotBlank()
            }
            if (apkAssets.isEmpty()) return null

            for (abi in preferredAbis) {
                val match = apkAssets.firstOrNull { it.name.contains(abi, ignoreCase = true) }
                if (match != null) return match
            }

            return apkAssets.firstOrNull { it.name.contains("universal", ignoreCase = true) }
                ?: apkAssets.firstOrNull { asset ->
                    !asset.name.contains("arm64-v8a", ignoreCase = true) &&
                        !asset.name.contains("armeabi-v7a", ignoreCase = true) &&
                        !asset.name.contains("x86_64", ignoreCase = true) &&
                        !asset.name.contains("x86", ignoreCase = true)
                }
                ?: apkAssets.first()
        }

        /**
         * Extracts optional `<!-- app-note:... -->` release banner notes (Wholphin Domain 14 parity).
         */
        fun extractAppNote(releaseNotesMarkdown: String): String? =
            APP_NOTE_REGEX.find(releaseNotesMarkdown)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
    }
}
