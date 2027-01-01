package app.solstice.jellyfin.core.network.companion

import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.getOrNull
import app.solstice.jellyfin.core.network.di.AuthOkHttpClient
import app.solstice.jellyfin.core.network.di.NetworkJson
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import app.solstice.jellyfin.core.network.http.awaitResponse
import app.solstice.jellyfin.core.network.jellyfin.JellyfinClientManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.extensions.displayPreferenceApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.model.api.DisplayPreferencesDto
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class CompanionPluginInfo(
    @SerialName("version") val version: String? = null,
    @SerialName("Version") val versionPascal: String? = null,
    @SerialName("seerrEnabled") val seerrEnabled: Boolean = false,
    @SerialName("SeerrEnabled") val seerrEnabledPascal: Boolean = false,
    @SerialName("homeSettingsEnabled") val homeSettingsEnabled: Boolean = false,
    @SerialName("HomeSettingsEnabled") val homeSettingsEnabledPascal: Boolean = false,
) {
    val resolvedVersion: String? get() = version ?: versionPascal
    val isSeerrEnabled: Boolean get() = seerrEnabled || seerrEnabledPascal
    val isHomeSettingsEnabled: Boolean get() = homeSettingsEnabled || homeSettingsEnabledPascal
}

@Serializable
data class CompanionSeerrSettings(
    @SerialName("url") val url: String? = null,
    @SerialName("Url") val urlPascal: String? = null,
    @SerialName("apiKey") val apiKey: String? = null,
    @SerialName("ApiKey") val apiKeyPascal: String? = null,
    @SerialName("authType") val authType: String? = null,
    @SerialName("AuthType") val authTypePascal: String? = null,
    @SerialName("cacheImages") val cacheImages: Boolean = false,
    @SerialName("CacheImages") val cacheImagesPascal: Boolean = false,
) {
    val resolvedUrl: String? get() = (url ?: urlPascal)?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() }
    val resolvedApiKey: String? get() = (apiKey ?: apiKeyPascal)?.trim()?.takeIf { it.isNotEmpty() }
    val isCacheImagesEnabled: Boolean get() = cacheImages || cacheImagesPascal

    fun resolvedAuthMode(): SeerrAuthMode {
        val raw = (authType ?: authTypePascal)?.uppercase().orEmpty()
        return when {
            raw.contains("API") || !resolvedApiKey.isNullOrBlank() -> SeerrAuthMode.API_KEY
            raw.contains("LOCAL") -> SeerrAuthMode.LOCAL
            raw.contains("JELLYFIN") -> SeerrAuthMode.JELLYFIN
            else -> SeerrAuthMode.COMPANION_PLUGIN
        }
    }
}

/**
 * Companion & Server Utility Client covering:
 * 1. Uploading diagnostic logs & MediaInfo dumps to Jellyfin `/ClientLog/Document` (Domain 14).
 * 2. Probing & reading optional `/wholphin/...` companion plugin endpoints cleanly without crashing
 *    when the plugin is not installed (HTTP 404/401 -> `null`).
 * 3. Reading/writing Jellyfin `DisplayPreferences` for Server Profile Home Settings, Web Home
 *    Sections (`client = "emby"`), and Removed Next Up persistence (Domain 3 & Edge Case #15).
 */
@Singleton
class CompanionApiClient @Inject constructor(
    @AuthOkHttpClient private val authOkHttpClient: OkHttpClient,
    @NetworkJson private val json: Json,
    private val credentialsProvider: ActiveSessionCredentialsProvider,
    private val jellyfinClientManager: JellyfinClientManager,
) {
    /**
     * Uploads diagnostic log text to Jellyfin `POST /ClientLog/Document`.
     * Prefers the official Jellyfin SDK `systemApi.logFile(body)` and falls back cleanly
     * to a direct authenticated POST when needed.
     */
    suspend fun uploadClientLog(
        logContents: String,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): AppResult<LogUploadResult> = withContext(Dispatchers.IO) {
        if (logContents.isBlank()) {
            return@withContext AppResult.Error("Log payload is empty")
        }
        val baseUrl = apiClient.baseUrl ?: credentialsProvider.activeBaseUrl
        if (baseUrl.isNullOrBlank()) {
            return@withContext AppResult.Error("No active Jellyfin server connected")
        }

        // Primary path: Jellyfin SDK SystemApi.logFile (/ClientLog/Document)
        try {
            val response = apiClient.systemApi.logFile(data = logContents).content
            return@withContext AppResult.Success(
                LogUploadResult(
                    success = true,
                    serverLogFileName = response.fileName,
                    message = "Uploaded log file to server: ${response.fileName ?: "client.log"}",
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (sdkError: Throwable) {
            Timber.d(sdkError, "SDK systemApi.logFile failed, attempting direct POST /ClientLog/Document")
        }

        // Fallback path: direct authenticated OkHttp POST /ClientLog/Document
        try {
            val url = baseUrl.trimEnd('/').toHttpUrlOrNull()
                ?.newBuilder()
                ?.addPathSegment("ClientLog")
                ?.addPathSegment("Document")
                ?.build()
                ?: return@withContext AppResult.Error("Invalid Jellyfin server URL")

            val request = Request.Builder()
                .url(url)
                .post(logContents.toRequestBody(TEXT_PLAIN_MEDIA_TYPE))
                .build()

            authOkHttpClient.newCall(request).awaitResponse().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = "Server rejected log upload (HTTP ${response.code})",
                        errorCode = response.code,
                        isNetworkError = response.code >= 500,
                    )
                }
                val fileName = runCatching {
                    json.decodeFromString(ClientLogFileDto.serializer(), body).fileName
                }.getOrNull()
                AppResult.Success(
                    LogUploadResult(
                        success = true,
                        serverLogFileName = fileName,
                        message = "Uploaded log file to server${fileName?.let { ": $it" }.orEmpty()}",
                    ),
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Failed to upload client log to server")
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Failed to upload client log",
                cause = t,
                isNetworkError = true,
            )
        }
    }

    /**
     * Probes optional `/wholphin/public` companion plugin endpoint.
     * Returns `null` cleanly without throwing when the plugin is absent (404/401/offline).
     */
    suspend fun probeCompanionPlugin(
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): CompanionPluginInfo? = withContext(Dispatchers.IO) {
        val rawBody = fetchOptionalPluginPath(baseUrl = baseUrl, relativePath = "wholphin/public")
            ?: return@withContext null
        runCatching {
            if (rawBody.isBlank()) {
                CompanionPluginInfo()
            } else {
                json.decodeFromString(CompanionPluginInfo.serializer(), rawBody)
            }
        }.onFailure {
            Timber.d(it, "Could not parse /wholphin/public response, treating as installed")
        }.getOrDefault(CompanionPluginInfo())
    }

    /**
     * Reads optional `/wholphin/homesettings` JSON layout from the companion server plugin.
     * Returns `null` cleanly when absent.
     */
    suspend fun getPluginHomeSettings(
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): String? = withContext(Dispatchers.IO) {
        fetchOptionalPluginPath(baseUrl = baseUrl, relativePath = "wholphin/homesettings")
            ?.takeIf { it.isNotBlank() }
    }

    /**
     * Reads optional `/wholphin/seerrsettings` configuration from the companion server plugin
     * for zero-config Seerr setup (Domain 11 & Domain 14). Returns `null` cleanly when absent.
     */
    suspend fun getPluginSeerrSettings(
        baseUrl: String? = credentialsProvider.activeBaseUrl,
    ): CompanionSeerrSettings? = withContext(Dispatchers.IO) {
        val rawBody = fetchOptionalPluginPath(baseUrl = baseUrl, relativePath = "wholphin/seerrsettings")
            ?.takeIf { it.isNotBlank() }
            ?: return@withContext null
        runCatching {
            json.decodeFromString(CompanionSeerrSettings.serializer(), rawBody)
        }.onFailure {
            Timber.w(it, "Failed to parse /wholphin/seerrsettings payload")
        }.getOrNull()
    }

    /**
     * Fetches a Jellyfin `DisplayPreferences` document (used for `SERVER_PROFILE` home sync,
     * `WEB_CONFIG` `client = "emby"` home sections, and `removeNextUp` storage).
     */
    suspend fun getDisplayPreferences(
        userId: String,
        displayPreferencesId: String = DEFAULT_DISPLAY_PREFS_ID,
        client: String = SOLSTICE_DISPLAY_CLIENT,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): AppResult<DisplayPreferencesDto> = withContext(Dispatchers.IO) {
        val uuid = runCatching { UUID.fromString(userId) }.getOrNull()
            ?: return@withContext AppResult.Error("Invalid userId UUID: $userId")
        try {
            val dto = apiClient.displayPreferenceApi.getDisplayPreferences(
                displayPreferencesId = displayPreferencesId,
                userId = uuid,
                client = client,
            ).content
            AppResult.Success(dto)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Failed to fetch DisplayPreferences (client=%s)", client)
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Failed to load display preferences",
                cause = t,
                isNetworkError = true,
            )
        }
    }

    /**
     * Reads Jellyfin Web `homesection0..9` preferences (`client = "emby"`) for `WEB_CONFIG`
     * home row import (Domain 3).
     */
    suspend fun getWebHomeSections(
        userId: String,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): AppResult<List<String>> =
        when (val result = getDisplayPreferences(userId = userId, client = WEB_DISPLAY_CLIENT, apiClient = apiClient)) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val prefs = result.data.customPrefs
                val sections = (0..9).mapNotNull { idx ->
                    prefs["homesection$idx"]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("none", ignoreCase = true) }
                }
                AppResult.Success(sections)
            }
        }

    /**
     * Reads raw `home_settings` JSON stored in Jellyfin server profile `DisplayPreferences`
     * (checks `"solstice"` first, then falls back to `"wholphin"` for cross-client compatibility).
     */
    suspend fun getServerProfileHomeSettingsJson(
        userId: String,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): String? {
        val solsticePrefs = getDisplayPreferences(
            userId = userId,
            client = SOLSTICE_DISPLAY_CLIENT,
            apiClient = apiClient,
        ).getOrNull()?.customPrefs?.get(CUSTOM_PREF_HOME_SETTINGS)

        if (!solsticePrefs.isNullOrBlank()) return solsticePrefs

        return getDisplayPreferences(
            userId = userId,
            client = WHOLPHIN_COMPAT_CLIENT,
            apiClient = apiClient,
        ).getOrNull()?.customPrefs?.get(CUSTOM_PREF_HOME_SETTINGS)?.takeIf { it.isNotBlank() }
    }

    /**
     * Persists `home_settings` JSON into Jellyfin server profile `DisplayPreferences` so TV and
     * Phone devices stay automatically synchronized (Domain 3).
     */
    suspend fun saveServerProfileHomeSettingsJson(
        userId: String,
        homeSettingsJson: String,
        client: String = SOLSTICE_DISPLAY_CLIENT,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): AppResult<Unit> = updateCustomDisplayPref(
        userId = userId,
        key = CUSTOM_PREF_HOME_SETTINGS,
        value = homeSettingsJson,
        client = client,
        apiClient = apiClient,
    )

    /**
     * Reads the `{seriesId: removedEpochMs}` map used to hide series from Next Up
     * (Edge Case #15).
     */
    suspend fun getRemovedNextUpMap(
        userId: String,
        client: String = SOLSTICE_DISPLAY_CLIENT,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): Map<String, Long> {
        val raw = getDisplayPreferences(userId = userId, client = client, apiClient = apiClient)
            .getOrNull()
            ?.customPrefs
            ?.get(CUSTOM_PREF_REMOVE_NEXT_UP)
            ?: return emptyMap()
        return runCatching {
            json.decodeFromString(MapSerializer(String.serializer(), Long.serializer()), raw)
        }.getOrDefault(emptyMap())
    }

    /**
     * Persists the `{seriesId: removedEpochMs}` map into Jellyfin `DisplayPreferences`
     * (Edge Case #15).
     */
    suspend fun saveRemovedNextUpMap(
        userId: String,
        removedMap: Map<String, Long>,
        client: String = SOLSTICE_DISPLAY_CLIENT,
        apiClient: ApiClient = jellyfinClientManager.activeApiClient,
    ): AppResult<Unit> {
        val encoded = json.encodeToString(
            MapSerializer(String.serializer(), Long.serializer()),
            removedMap,
        )
        return updateCustomDisplayPref(
            userId = userId,
            key = CUSTOM_PREF_REMOVE_NEXT_UP,
            value = encoded,
            client = client,
            apiClient = apiClient,
        )
    }

    private suspend fun updateCustomDisplayPref(
        userId: String,
        key: String,
        value: String,
        client: String,
        apiClient: ApiClient,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        val uuid = runCatching { UUID.fromString(userId) }.getOrNull()
            ?: return@withContext AppResult.Error("Invalid userId UUID: $userId")
        try {
            val existing = apiClient.displayPreferenceApi.getDisplayPreferences(
                displayPreferencesId = DEFAULT_DISPLAY_PREFS_ID,
                userId = uuid,
                client = client,
            ).content
            val merged = existing.customPrefs.toMutableMap().apply {
                put(key, value)
            }
            val updated = existing.copy(customPrefs = merged)
            apiClient.displayPreferenceApi.updateDisplayPreferences(
                displayPreferencesId = DEFAULT_DISPLAY_PREFS_ID,
                userId = uuid,
                client = client,
                data = updated,
            )
            AppResult.Success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Failed to update DisplayPreferences key=%s", key)
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Failed to save server profile preferences",
                cause = t,
                isNetworkError = true,
            )
        }
    }

    private suspend fun fetchOptionalPluginPath(
        baseUrl: String?,
        relativePath: String,
    ): String? {
        val parsedBase = baseUrl?.trim()?.trimEnd('/')?.toHttpUrlOrNull() ?: return null
        val url = parsedBase.newBuilder()
            .addPathSegments(relativePath.trimStart('/'))
            .build()
        return try {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .get()
                .build()
            authOkHttpClient.newCall(request).awaitResponse().use { response ->
                if (!response.isSuccessful) {
                    Timber.d("Optional plugin endpoint %s returned HTTP %d", relativePath, response.code)
                    return null
                }
                response.body?.string()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.d(t, "Optional plugin endpoint %s unavailable", relativePath)
            null
        }
    }

    @Serializable
    private data class ClientLogFileDto(
        @SerialName("FileName") val fileName: String? = null,
    )

    companion object {
        const val DEFAULT_DISPLAY_PREFS_ID = "usersettings"
        const val SOLSTICE_DISPLAY_CLIENT = "solstice"
        const val WHOLPHIN_COMPAT_CLIENT = "wholphin"
        const val WEB_DISPLAY_CLIENT = "emby"
        const val CUSTOM_PREF_HOME_SETTINGS = "home_settings"
        const val CUSTOM_PREF_REMOVE_NEXT_UP = "removeNextUp"
        private val TEXT_PLAIN_MEDIA_TYPE = "text/plain; charset=utf-8".toMediaType()
    }
}
