package app.solstice.jellyfin.core.network.seerr

import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.SeerrSortBy
import app.solstice.jellyfin.core.model.getOrDefault
import app.solstice.jellyfin.core.model.getOrNull
import app.solstice.jellyfin.core.network.companion.CompanionSeerrSettings
import app.solstice.jellyfin.core.network.di.NetworkJson
import app.solstice.jellyfin.core.network.di.SeerrOkHttpClient
import app.solstice.jellyfin.core.network.http.SeerrCookieJar
import app.solstice.jellyfin.core.network.http.awaitResponse
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import timber.log.Timber
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import javax.inject.Singleton

data class SeerrSessionState(
    val baseUrl: String = "",
    val authMode: SeerrAuthMode = SeerrAuthMode.JELLYFIN,
    val apiKey: String? = null,
    val cacheImagesProxy: Boolean = false,
    val movie4kEnabled: Boolean = false,
    val series4kEnabled: Boolean = false,
    val currentUser: SeerrUserDto? = null,
    val isPluginManaged: Boolean = false,
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank()
}

data class SeerrAuthResult(
    val config: SeerrConfig,
    val user: SeerrUserDto?,
    val exportedSessionCookie: String?,
)

/**
 * Complete OkHttp + Kotlinx Serialization REST client for Seerr / Jellyseerr (`/api/v1`).
 *
 * Supports:
 * - All 4 auth modes: `JELLYFIN`, `LOCAL`, `API_KEY`, and `COMPANION_PLUGIN` auto-sync
 * - Persistent session cookie (`connect.sid`) import/export via [SeerrCookieJar] (Edge Case #22)
 * - `X-Api-Key` header authentication
 * - Transparent TMDB image proxy rewriting (`{seerrUrl}/imageproxy/tmdb/...`) when `cacheImages == true`
 * - Discover (Trending, Movies, TV, Upcoming, Popular, Genres, Filters), Search, Movie/TV/Person Details
 * - Radarr & Sonarr server/profile/rootFolder inspection
 * - Create/Update Request (incl. 4K, seasons, advanced server/profile/rootFolder), My Requests,
 *   Cancel Request, Retry Request, and Blocklist management.
 */
@Singleton
class SeerrApiClient @Inject constructor(
    @SeerrOkHttpClient private val httpClient: OkHttpClient,
    private val cookieJar: SeerrCookieJar,
    @NetworkJson private val json: Json,
) {
    private val _session = MutableStateFlow(SeerrSessionState())
    val session: StateFlow<SeerrSessionState> = _session.asStateFlow()

    val currentSession: SeerrSessionState
        get() = _session.value

    /**
     * Restores or updates Seerr connection state (e.g., from persisted `SeerrConfigEntity`).
     */
    fun configureSession(
        baseUrl: String,
        authMode: SeerrAuthMode,
        apiKey: String? = null,
        sessionCookie: String? = null,
        cacheImagesProxy: Boolean = false,
        movie4kEnabled: Boolean = false,
        series4kEnabled: Boolean = false,
        isPluginManaged: Boolean = authMode == SeerrAuthMode.COMPANION_PLUGIN,
    ) {
        val normalized = normalizeSeerrUrl(baseUrl)
        if (!sessionCookie.isNullOrBlank() && normalized.isNotBlank()) {
            cookieJar.importCookieHeader(normalized, sessionCookie)
        }
        _session.value = SeerrSessionState(
            baseUrl = normalized,
            authMode = authMode,
            apiKey = apiKey?.trim()?.takeIf { it.isNotEmpty() },
            cacheImagesProxy = cacheImagesProxy,
            movie4kEnabled = movie4kEnabled,
            series4kEnabled = series4kEnabled,
            currentUser = _session.value.takeIf { it.baseUrl == normalized }?.currentUser,
            isPluginManaged = isPluginManaged,
        )
    }

    fun exportSessionCookie(baseUrl: String = _session.value.baseUrl): String? =
        baseUrl.takeIf { it.isNotBlank() }?.let { cookieJar.exportCookieHeader(it) }

    fun clearSession() {
        val currentUrl = _session.value.baseUrl
        if (currentUrl.isNotBlank()) {
            cookieJar.clearHost(currentUrl)
        }
        _session.value = SeerrSessionState()
    }

    // --- Authentication (All 4 Modes) ---

    suspend fun authenticateWithApiKey(
        serverUrl: String,
        apiKey: String,
        isPluginManaged: Boolean = false,
    ): AppResult<SeerrAuthResult> {
        val normalized = normalizeSeerrUrl(serverUrl)
        val cleanKey = apiKey.trim()
        if (normalized.isEmpty()) return AppResult.Error("Seerr server URL is required")
        if (cleanKey.isEmpty()) return AppResult.Error("Seerr API key is required")

        configureSession(
            baseUrl = normalized,
            authMode = if (isPluginManaged) SeerrAuthMode.COMPANION_PLUGIN else SeerrAuthMode.API_KEY,
            apiKey = cleanKey,
            isPluginManaged = isPluginManaged,
        )

        // Verify connectivity via /status and load public settings + current user
        val statusResult = getStatus(normalized)
        if (statusResult is AppResult.Error) {
            clearSession()
            return statusResult
        }

        val publicSettings = getPublicSettings(normalized).getOrNull()
        val user = getCurrentUser().getOrNull()

        val updatedState = _session.value.copy(
            cacheImagesProxy = publicSettings?.cacheImages == true,
            movie4kEnabled = publicSettings?.movie4kEnabled == true,
            series4kEnabled = publicSettings?.series4kEnabled == true,
            currentUser = user,
        )
        _session.value = updatedState

        return AppResult.Success(
            SeerrAuthResult(
                config = SeerrConfig(
                    enabled = true,
                    serverUrl = normalized,
                    authMode = updatedState.authMode,
                    username = user?.resolvedName,
                    isPluginManaged = isPluginManaged,
                    cacheImagesProxy = updatedState.cacheImagesProxy,
                ),
                user = user,
                exportedSessionCookie = null,
            ),
        )
    }

    suspend fun authenticateWithLocalCredentials(
        serverUrl: String,
        email: String,
        password: String,
    ): AppResult<SeerrAuthResult> {
        val normalized = normalizeSeerrUrl(serverUrl)
        if (normalized.isEmpty()) return AppResult.Error("Seerr server URL is required")

        cookieJar.clearHost(normalized)
        configureSession(
            baseUrl = normalized,
            authMode = SeerrAuthMode.LOCAL,
            apiKey = null,
            isPluginManaged = false,
        )

        val bodyJson = json.encodeToString(
            SeerrLocalLoginBody.serializer(),
            SeerrLocalLoginBody(email = email.trim(), password = password),
        )
        val loginResult = executeJson(
            method = "POST",
            url = buildApiUrl(normalized, "auth", "local") ?: return AppResult.Error("Invalid Seerr URL"),
            body = bodyJson.toRequestBody(JSON_MEDIA_TYPE),
            serializer = SeerrUserDto.serializer(),
            apiKeyOverride = null,
        )
        if (loginResult is AppResult.Error) {
            clearSession()
            return loginResult
        }

        val user = (loginResult as AppResult.Success).data
        val publicSettings = getPublicSettings(normalized).getOrNull()
        val cookie = cookieJar.exportCookieHeader(normalized)

        _session.value = _session.value.copy(
            cacheImagesProxy = publicSettings?.cacheImages == true,
            movie4kEnabled = publicSettings?.movie4kEnabled == true,
            series4kEnabled = publicSettings?.series4kEnabled == true,
            currentUser = user,
        )

        return AppResult.Success(
            SeerrAuthResult(
                config = SeerrConfig(
                    enabled = true,
                    serverUrl = normalized,
                    authMode = SeerrAuthMode.LOCAL,
                    username = user.resolvedName,
                    isPluginManaged = false,
                    cacheImagesProxy = _session.value.cacheImagesProxy,
                ),
                user = user,
                exportedSessionCookie = cookie,
            ),
        )
    }

    suspend fun authenticateWithJellyfinCredentials(
        serverUrl: String,
        username: String,
        password: String,
        jellyfinHostname: String? = null,
        isPluginManaged: Boolean = false,
    ): AppResult<SeerrAuthResult> {
        val normalized = normalizeSeerrUrl(serverUrl)
        if (normalized.isEmpty()) return AppResult.Error("Seerr server URL is required")

        cookieJar.clearHost(normalized)
        configureSession(
            baseUrl = normalized,
            authMode = if (isPluginManaged) SeerrAuthMode.COMPANION_PLUGIN else SeerrAuthMode.JELLYFIN,
            apiKey = null,
            isPluginManaged = isPluginManaged,
        )

        val bodyJson = json.encodeToString(
            SeerrJellyfinLoginBody.serializer(),
            SeerrJellyfinLoginBody(
                username = username.trim(),
                password = password,
                hostname = jellyfinHostname?.trim()?.takeIf { it.isNotEmpty() },
            ),
        )
        val loginResult = executeJson(
            method = "POST",
            url = buildApiUrl(normalized, "auth", "jellyfin") ?: return AppResult.Error("Invalid Seerr URL"),
            body = bodyJson.toRequestBody(JSON_MEDIA_TYPE),
            serializer = SeerrUserDto.serializer(),
            apiKeyOverride = null,
        )
        if (loginResult is AppResult.Error) {
            clearSession()
            return loginResult
        }

        val user = (loginResult as AppResult.Success).data
        val publicSettings = getPublicSettings(normalized).getOrNull()
        val cookie = cookieJar.exportCookieHeader(normalized)

        _session.value = _session.value.copy(
            cacheImagesProxy = publicSettings?.cacheImages == true,
            movie4kEnabled = publicSettings?.movie4kEnabled == true,
            series4kEnabled = publicSettings?.series4kEnabled == true,
            currentUser = user,
        )

        return AppResult.Success(
            SeerrAuthResult(
                config = SeerrConfig(
                    enabled = true,
                    serverUrl = normalized,
                    authMode = _session.value.authMode,
                    username = user.resolvedName,
                    isPluginManaged = isPluginManaged,
                    cacheImagesProxy = _session.value.cacheImagesProxy,
                ),
                user = user,
                exportedSessionCookie = cookie,
            ),
        )
    }

    /**
     * Auto-configures Seerr from Wholphin Companion Plugin `/wholphin/seerrsettings`
     * (`PLUGIN_AUTO_SYNC` / `SeerrAuthMode.COMPANION_PLUGIN`).
     */
    suspend fun configureFromCompanionPlugin(
        pluginSettings: CompanionSeerrSettings,
        jellyfinUsername: String? = null,
        jellyfinPassword: String? = null,
        jellyfinHostname: String? = null,
    ): AppResult<SeerrAuthResult> {
        val url = pluginSettings.resolvedUrl
            ?: return AppResult.Error("Companion plugin did not supply a Seerr URL")
        val apiKey = pluginSettings.resolvedApiKey
        return when {
            !apiKey.isNullOrBlank() -> authenticateWithApiKey(
                serverUrl = url,
                apiKey = apiKey,
                isPluginManaged = true,
            )

            !jellyfinUsername.isNullOrBlank() && jellyfinPassword != null -> authenticateWithJellyfinCredentials(
                serverUrl = url,
                username = jellyfinUsername,
                password = jellyfinPassword,
                jellyfinHostname = jellyfinHostname,
                isPluginManaged = true,
            )

            else -> {
                configureSession(
                    baseUrl = url,
                    authMode = SeerrAuthMode.COMPANION_PLUGIN,
                    cacheImagesProxy = pluginSettings.isCacheImagesEnabled,
                    isPluginManaged = true,
                )
                val publicSettings = getPublicSettings(url).getOrNull()
                _session.value = _session.value.copy(
                    cacheImagesProxy = publicSettings?.cacheImages ?: pluginSettings.isCacheImagesEnabled,
                    movie4kEnabled = publicSettings?.movie4kEnabled == true,
                    series4kEnabled = publicSettings?.series4kEnabled == true,
                )
                AppResult.Success(
                    SeerrAuthResult(
                        config = SeerrConfig(
                            enabled = true,
                            serverUrl = url,
                            authMode = SeerrAuthMode.COMPANION_PLUGIN,
                            isPluginManaged = true,
                            cacheImagesProxy = _session.value.cacheImagesProxy,
                        ),
                        user = null,
                        exportedSessionCookie = exportSessionCookie(url),
                    ),
                )
            }
        }
    }

    // --- Status, Settings & Current User ---

    suspend fun getStatus(
        baseUrl: String = _session.value.baseUrl,
    ): AppResult<SeerrStatusDto> {
        val url = buildApiUrl(baseUrl, "status")
            ?: return AppResult.Error("Seerr server URL is not configured")
        return executeJson(method = "GET", url = url, serializer = SeerrStatusDto.serializer())
    }

    suspend fun getPublicSettings(
        baseUrl: String = _session.value.baseUrl,
    ): AppResult<SeerrPublicSettingsDto> {
        val url = buildApiUrl(baseUrl, "settings", "public")
            ?: return AppResult.Error("Seerr server URL is not configured")
        val result = executeJson(method = "GET", url = url, serializer = SeerrPublicSettingsDto.serializer())
        if (result is AppResult.Success && normalizeSeerrUrl(baseUrl) == _session.value.baseUrl) {
            _session.value = _session.value.copy(
                cacheImagesProxy = result.data.cacheImages,
                movie4kEnabled = result.data.movie4kEnabled,
                series4kEnabled = result.data.series4kEnabled,
            )
        }
        return result
    }

    suspend fun getCurrentUser(): AppResult<SeerrUserDto> {
        val url = buildApiUrl(_session.value.baseUrl, "auth", "me")
            ?: return AppResult.Error("Seerr server URL is not configured")
        val result = executeJson(method = "GET", url = url, serializer = SeerrUserDto.serializer())
        if (result is AppResult.Success) {
            _session.value = _session.value.copy(currentUser = result.data)
        }
        return result
    }

    suspend fun logout(): AppResult<Unit> {
        val baseUrl = _session.value.baseUrl
        val url = buildApiUrl(baseUrl, "auth", "logout")
        val result = if (url != null) {
            executeEmpty(method = "POST", url = url, body = "{}".toRequestBody(JSON_MEDIA_TYPE))
        } else {
            AppResult.Success(Unit)
        }
        clearSession()
        return result
    }

    // --- Discover & Genres ---

    suspend fun getTrending(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>> =
        fetchDiscoverPage(
            pathSegments = arrayOf("discover", "trending"),
            queryParams = mapOf("page" to page.coerceAtLeast(1).toString()),
            defaultType = SeerrMediaType.MOVIE,
        )

    suspend fun getPopularMovies(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>> =
        getDiscoverMovies(filter = SeerrFilter(sortBy = SeerrSortBy.POPULARITY_DESC), page = page)

    suspend fun getPopularTv(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>> =
        getDiscoverTv(filter = SeerrFilter(sortBy = SeerrSortBy.POPULARITY_DESC), page = page)

    suspend fun getUpcomingMovies(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>> =
        fetchDiscoverPage(
            pathSegments = arrayOf("discover", "movies", "upcoming"),
            queryParams = mapOf("page" to page.coerceAtLeast(1).toString()),
            defaultType = SeerrMediaType.MOVIE,
        )

    suspend fun getUpcomingTv(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>> =
        fetchDiscoverPage(
            pathSegments = arrayOf("discover", "tv", "upcoming"),
            queryParams = mapOf("page" to page.coerceAtLeast(1).toString()),
            defaultType = SeerrMediaType.TV,
        )

    suspend fun getDiscoverMovies(
        filter: SeerrFilter = SeerrFilter(),
        page: Int = 1,
    ): AppResult<PagedResult<SeerrMediaItem>> {
        val params = buildDiscoverQueryParams(filter = filter, page = page, isMovie = true)
        return fetchDiscoverPage(
            pathSegments = arrayOf("discover", "movies"),
            queryParams = params,
            defaultType = SeerrMediaType.MOVIE,
        )
    }

    suspend fun getDiscoverTv(
        filter: SeerrFilter = SeerrFilter(),
        page: Int = 1,
    ): AppResult<PagedResult<SeerrMediaItem>> {
        val params = buildDiscoverQueryParams(filter = filter, page = page, isMovie = false)
        return fetchDiscoverPage(
            pathSegments = arrayOf("discover", "tv"),
            queryParams = params,
            defaultType = SeerrMediaType.TV,
        )
    }

    suspend fun getMovieGenres(): AppResult<List<SeerrGenreDto>> {
        val url = buildApiUrl(_session.value.baseUrl, "genres", "movie")
            ?: return AppResult.Error("Seerr server URL is not configured")
        return executeJson(
            method = "GET",
            url = url,
            serializer = ListSerializer(SeerrGenreDto.serializer()),
        )
    }

    suspend fun getTvGenres(): AppResult<List<SeerrGenreDto>> {
        val url = buildApiUrl(_session.value.baseUrl, "genres", "tv")
            ?: return AppResult.Error("Seerr server URL is not configured")
        return executeJson(
            method = "GET",
            url = url,
            serializer = ListSerializer(SeerrGenreDto.serializer()),
        )
    }

    // --- Search ---

    suspend fun search(
        query: String,
        page: Int = 1,
    ): AppResult<PagedResult<SeerrMediaItem>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Success(PagedResult(items = emptyList(), totalCount = 0, startIndex = 0))
        }
        val state = _session.value
        val base = buildApiUrl(state.baseUrl, "search")
            ?: return AppResult.Error("Seerr server URL is not configured")

        // Jellyseerr requires `%20` percent-encoding rather than `+` for spaces in search query
        val encodedQuery = URLEncoder.encode(trimmed, Charsets.UTF_8.name()).replace("+", "%20")
        val url = base.newBuilder()
            .addEncodedQueryParameter("query", encodedQuery)
            .addQueryParameter("page", page.coerceAtLeast(1).toString())
            .build()

        return when (val result = executeJson("GET", url, SeerrPagedResponseDto.serializer(SeerrDiscoverResultDto.serializer()))) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val dto = result.data
                val items = dto.results.map {
                    it.toDomain(
                        seerrBaseUrl = state.baseUrl,
                        useImageProxy = state.cacheImagesProxy,
                    )
                }
                AppResult.Success(
                    PagedResult(
                        items = items,
                        totalCount = dto.totalResults.coerceAtLeast(items.size),
                        startIndex = (dto.page - 1).coerceAtLeast(0) * DEFAULT_PAGE_SIZE,
                    ),
                )
            }
        }
    }

    // --- Details (Movie, TV, Person) ---

    suspend fun getMovieDetails(tmdbId: Int): AppResult<SeerrMediaDetails> = coroutineScope {
        val state = _session.value
        val detailUrl = buildApiUrl(state.baseUrl, "movie", tmdbId.toString())
            ?: return@coroutineScope AppResult.Error("Seerr server URL is not configured")

        val detailDeferred = async {
            executeJson("GET", detailUrl, SeerrMovieDetailsDto.serializer())
        }
        val ratingsDeferred = async {
            val url = buildApiUrl(state.baseUrl, "movie", tmdbId.toString(), "ratingscombined")
            if (url != null) executeJson("GET", url, SeerrRatingsCombinedDto.serializer()).getOrNull() else null
        }
        val similarDeferred = async {
            fetchDiscoverPage(
                pathSegments = arrayOf("movie", tmdbId.toString(), "similar"),
                queryParams = mapOf("page" to "1"),
                defaultType = SeerrMediaType.MOVIE,
            ).getOrNull()?.items.orEmpty()
        }
        val recommendedDeferred = async {
            fetchDiscoverPage(
                pathSegments = arrayOf("movie", tmdbId.toString(), "recommendations"),
                queryParams = mapOf("page" to "1"),
                defaultType = SeerrMediaType.MOVIE,
            ).getOrNull()?.items.orEmpty()
        }

        when (val detailResult = detailDeferred.await()) {
            is AppResult.Error -> detailResult
            is AppResult.Success -> AppResult.Success(
                detailResult.data.toDomain(
                    ratings = ratingsDeferred.await(),
                    similar = similarDeferred.await(),
                    recommended = recommendedDeferred.await(),
                    seerrBaseUrl = state.baseUrl,
                    useImageProxy = state.cacheImagesProxy,
                    currentUser = state.currentUser,
                    movie4kEnabled = state.movie4kEnabled,
                    isApiKeyAdminFallback = !state.apiKey.isNullOrBlank(),
                ),
            )
        }
    }

    suspend fun getTvDetails(tmdbId: Int): AppResult<SeerrMediaDetails> = coroutineScope {
        val state = _session.value
        val detailUrl = buildApiUrl(state.baseUrl, "tv", tmdbId.toString())
            ?: return@coroutineScope AppResult.Error("Seerr server URL is not configured")

        val detailDeferred = async {
            executeJson("GET", detailUrl, SeerrTvDetailsDto.serializer())
        }
        val ratingsDeferred = async {
            val url = buildApiUrl(state.baseUrl, "tv", tmdbId.toString(), "ratings")
            if (url != null) executeJson("GET", url, SeerrRtRatingDto.serializer()).getOrNull() else null
        }
        val similarDeferred = async {
            fetchDiscoverPage(
                pathSegments = arrayOf("tv", tmdbId.toString(), "similar"),
                queryParams = mapOf("page" to "1"),
                defaultType = SeerrMediaType.TV,
            ).getOrNull()?.items.orEmpty()
        }
        val recommendedDeferred = async {
            fetchDiscoverPage(
                pathSegments = arrayOf("tv", tmdbId.toString(), "recommendations"),
                queryParams = mapOf("page" to "1"),
                defaultType = SeerrMediaType.TV,
            ).getOrNull()?.items.orEmpty()
        }

        when (val detailResult = detailDeferred.await()) {
            is AppResult.Error -> detailResult
            is AppResult.Success -> AppResult.Success(
                detailResult.data.toDomain(
                    ratings = ratingsDeferred.await(),
                    similar = similarDeferred.await(),
                    recommended = recommendedDeferred.await(),
                    seerrBaseUrl = state.baseUrl,
                    useImageProxy = state.cacheImagesProxy,
                    currentUser = state.currentUser,
                    series4kEnabled = state.series4kEnabled,
                    isApiKeyAdminFallback = !state.apiKey.isNullOrBlank(),
                ),
            )
        }
    }

    suspend fun getMediaDetails(tmdbId: Int, mediaType: SeerrMediaType): AppResult<SeerrMediaDetails> =
        when (mediaType) {
            SeerrMediaType.MOVIE -> getMovieDetails(tmdbId)
            SeerrMediaType.TV -> getTvDetails(tmdbId)
            SeerrMediaType.PERSON -> AppResult.Error("Use getPersonCombinedCredits for Person items")
        }

    suspend fun getPersonCombinedCredits(personId: Int): AppResult<List<SeerrMediaItem>> {
        val state = _session.value
        val url = buildApiUrl(state.baseUrl, "person", personId.toString(), "combined_credits")
            ?: return AppResult.Error("Seerr server URL is not configured")
        return when (val result = executeJson("GET", url, SeerrPersonCombinedCreditsDto.serializer())) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val combined = (result.data.cast + result.data.crew)
                    .distinctBy { "${it.mediaType}_${it.id}" }
                    .map {
                        it.toDomain(
                            seerrBaseUrl = state.baseUrl,
                            useImageProxy = state.cacheImagesProxy,
                        )
                    }
                AppResult.Success(combined)
            }
        }
    }

    /**
     * Resolves a Jellyfin Person name to Seerr Discover filmography (Domain 4 & Domain 11).
     */
    suspend fun getPersonCreditsByName(personName: String): AppResult<List<SeerrMediaItem>> {
        val searchResult = search(query = personName, page = 1)
        return when (searchResult) {
            is AppResult.Error -> searchResult
            is AppResult.Success -> {
                val person = searchResult.data.items.firstOrNull { it.mediaType == SeerrMediaType.PERSON }
                    ?: return AppResult.Success(emptyList())
                getPersonCombinedCredits(person.tmdbId)
            }
        }
    }

    // --- Radarr / Sonarr Servers, Profiles & Root Folders ---

    suspend fun getRadarrServers(): AppResult<List<SeerrArrServer>> = fetchArrServers("radarr")

    suspend fun getSonarrServers(): AppResult<List<SeerrArrServer>> = fetchArrServers("sonarr")

    suspend fun getArrServers(mediaType: SeerrMediaType): AppResult<List<SeerrArrServer>> =
        when (mediaType) {
            SeerrMediaType.MOVIE -> getRadarrServers()
            SeerrMediaType.TV -> getSonarrServers()
            SeerrMediaType.PERSON -> AppResult.Success(emptyList())
        }

    private suspend fun fetchArrServers(servicePath: String): AppResult<List<SeerrArrServer>> = coroutineScope {
        val state = _session.value
        val listUrl = buildApiUrl(state.baseUrl, "service", servicePath)
            ?: return@coroutineScope AppResult.Error("Seerr server URL is not configured")

        val summariesResult = executeJson(
            method = "GET",
            url = listUrl,
            serializer = ListSerializer(SeerrArrServerSummaryDto.serializer()),
        )
        val summaries = when (summariesResult) {
            is AppResult.Error -> return@coroutineScope summariesResult
            is AppResult.Success -> summariesResult.data
        }

        val details = summaries.map { summary ->
            async {
                val detailUrl = buildApiUrl(state.baseUrl, "service", servicePath, summary.id.toString())
                if (detailUrl != null) {
                    executeJson("GET", detailUrl, SeerrArrServerDetailResponseDto.serializer())
                        .getOrNull()
                        ?.toDomain()
                } else {
                    null
                } ?: SeerrArrServer(
                    id = summary.id,
                    name = summary.name.ifBlank { "${servicePath.replaceFirstChar(Char::uppercase)} #${summary.id}" },
                    is4k = summary.is4k,
                    isDefault = summary.isDefault,
                )
            }
        }.awaitAll()

        AppResult.Success(details)
    }

    // --- Requests, Cancel, Retry & Blocklist ---

    suspend fun createOrUpdateRequest(payload: SeerrRequestPayload): AppResult<SeerrRequest> {
        val state = _session.value
        val existingId = payload.existingRequestId
        val seasonsList = payload.seasons.takeIf { payload.mediaType == SeerrMediaType.TV && it.isNotEmpty() }

        val (method, url, bodyJson) = if (existingId != null) {
            val targetUrl = buildApiUrl(state.baseUrl, "request", existingId.toString())
                ?: return AppResult.Error("Seerr server URL is not configured")
            val body = json.encodeToString(
                SeerrUpdateRequestBody.serializer(),
                SeerrUpdateRequestBody(
                    mediaType = payload.mediaType.toApiString(),
                    seasons = seasonsList,
                    is4k = payload.is4k,
                    serverId = payload.serverId,
                    profileId = payload.profileId,
                    rootFolder = payload.rootFolder,
                    languageProfileId = payload.languageProfileId,
                ),
            )
            Triple("PUT", targetUrl, body)
        } else {
            val targetUrl = buildApiUrl(state.baseUrl, "request")
                ?: return AppResult.Error("Seerr server URL is not configured")
            val body = json.encodeToString(
                SeerrCreateRequestBody.serializer(),
                SeerrCreateRequestBody(
                    mediaType = payload.mediaType.toApiString(),
                    mediaId = payload.tmdbId,
                    is4k = payload.is4k,
                    seasons = seasonsList,
                    serverId = payload.serverId,
                    profileId = payload.profileId,
                    rootFolder = payload.rootFolder,
                    languageProfileId = payload.languageProfileId,
                ),
            )
            Triple("POST", targetUrl, body)
        }

        val permMask = state.currentUser?.permissions ?: if (!state.apiKey.isNullOrBlank()) SeerrPermissions.ADMIN else 0
        return when (val result = executeJson(method, url, SeerrRequestDto.serializer(), bodyJson.toRequestBody(JSON_MEDIA_TYPE))) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(
                result.data.toDomain(
                    currentUserId = state.currentUser?.id,
                    canManageRequests = SeerrPermissions.canManageRequests(permMask),
                ),
            )
        }
    }

    suspend fun getRequests(
        take: Int = DEFAULT_PAGE_SIZE,
        skip: Int = 0,
        filter: String = "all",
        sort: String = "added",
        requestedByUserId: Int? = null,
    ): AppResult<PagedResult<SeerrRequest>> {
        val state = _session.value
        val base = buildApiUrl(state.baseUrl, "request")
            ?: return AppResult.Error("Seerr server URL is not configured")

        val urlBuilder = base.newBuilder()
            .addQueryParameter("take", take.coerceIn(1, 100).toString())
            .addQueryParameter("skip", skip.coerceAtLeast(0).toString())
            .addQueryParameter("filter", filter)
            .addQueryParameter("sort", sort)

        if (requestedByUserId != null) {
            urlBuilder.addQueryParameter("requestedBy", requestedByUserId.toString())
        }

        val permMask = state.currentUser?.permissions ?: if (!state.apiKey.isNullOrBlank()) SeerrPermissions.ADMIN else 0
        val canManage = SeerrPermissions.canManageRequests(permMask)

        return when (val result = executeJson("GET", urlBuilder.build(), SeerrRequestsPageDto.serializer())) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val pageDto = result.data
                val mapped = pageDto.results.map { req ->
                    req.toDomain(
                        currentUserId = state.currentUser?.id,
                        canManageRequests = canManage,
                    )
                }
                AppResult.Success(
                    PagedResult(
                        items = mapped,
                        totalCount = pageDto.pageInfo.results.coerceAtLeast(mapped.size),
                        startIndex = skip.coerceAtLeast(0),
                    ),
                )
            }
        }
    }

    suspend fun getMyRequests(
        page: Int = 1,
        pageSize: Int = DEFAULT_PAGE_SIZE,
    ): AppResult<PagedResult<SeerrRequest>> {
        val skip = (page.coerceAtLeast(1) - 1) * pageSize
        return getRequests(
            take = pageSize,
            skip = skip,
            requestedByUserId = _session.value.currentUser?.id,
        )
    }

    suspend fun cancelRequest(requestId: Int): AppResult<Unit> {
        val url = buildApiUrl(_session.value.baseUrl, "request", requestId.toString())
            ?: return AppResult.Error("Seerr server URL is not configured")
        return executeEmpty(method = "DELETE", url = url)
    }

    suspend fun retryRequest(requestId: Int): AppResult<SeerrRequest> {
        val state = _session.value
        val url = buildApiUrl(state.baseUrl, "request", requestId.toString(), "retry")
            ?: return AppResult.Error("Seerr server URL is not configured")
        val permMask = state.currentUser?.permissions ?: if (!state.apiKey.isNullOrBlank()) SeerrPermissions.ADMIN else 0
        return when (val result = executeJson("POST", url, SeerrRequestDto.serializer(), "{}".toRequestBody(JSON_MEDIA_TYPE))) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(
                result.data.toDomain(
                    currentUserId = state.currentUser?.id,
                    canManageRequests = SeerrPermissions.canManageRequests(permMask),
                ),
            )
        }
    }

    suspend fun addToBlocklist(
        tmdbId: Int,
        mediaType: SeerrMediaType,
        title: String? = null,
    ): AppResult<Unit> {
        val state = _session.value
        val url = buildApiUrl(state.baseUrl, "blocklist")
            ?: return AppResult.Error("Seerr server URL is not configured")
        val bodyJson = json.encodeToString(
            SeerrBlocklistBody.serializer(),
            SeerrBlocklistBody(
                tmdbId = tmdbId,
                mediaType = mediaType.toApiString(),
                title = title,
                userId = state.currentUser?.id,
            ),
        )
        return executeEmpty(method = "POST", url = url, body = bodyJson.toRequestBody(JSON_MEDIA_TYPE))
    }

    suspend fun removeFromBlocklist(tmdbId: Int): AppResult<Unit> {
        val url = buildApiUrl(_session.value.baseUrl, "blocklist", tmdbId.toString())
            ?: return AppResult.Error("Seerr server URL is not configured")
        return executeEmpty(method = "DELETE", url = url)
    }

    suspend fun getBlocklist(
        take: Int = DEFAULT_PAGE_SIZE,
        skip: Int = 0,
    ): AppResult<PagedResult<SeerrBlocklistEntryDto>> {
        val base = buildApiUrl(_session.value.baseUrl, "blocklist")
            ?: return AppResult.Error("Seerr server URL is not configured")
        val url = base.newBuilder()
            .addQueryParameter("take", take.coerceIn(1, 100).toString())
            .addQueryParameter("skip", skip.coerceAtLeast(0).toString())
            .build()
        return when (val result = executeJson("GET", url, SeerrBlocklistPageDto.serializer())) {
            is AppResult.Error -> result
            is AppResult.Success -> AppResult.Success(
                PagedResult(
                    items = result.data.results,
                    totalCount = result.data.pageInfo.results.coerceAtLeast(result.data.results.size),
                    startIndex = skip.coerceAtLeast(0),
                ),
            )
        }
    }

    // --- Internal HTTP Plumbing ---

    private suspend fun fetchDiscoverPage(
        pathSegments: Array<String>,
        queryParams: Map<String, String>,
        defaultType: SeerrMediaType,
    ): AppResult<PagedResult<SeerrMediaItem>> {
        val state = _session.value
        val base = buildApiUrl(state.baseUrl, *pathSegments)
            ?: return AppResult.Error("Seerr server URL is not configured")
        val urlBuilder = base.newBuilder()
        queryParams.forEach { (k, v) -> urlBuilder.addQueryParameter(k, v) }

        return when (val result = executeJson("GET", urlBuilder.build(), SeerrPagedResponseDto.serializer(SeerrDiscoverResultDto.serializer()))) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val dto = result.data
                val items = dto.results.map {
                    it.toDomain(
                        defaultType = defaultType,
                        seerrBaseUrl = state.baseUrl,
                        useImageProxy = state.cacheImagesProxy,
                    )
                }
                AppResult.Success(
                    PagedResult(
                        items = items,
                        totalCount = dto.totalResults.coerceAtLeast(items.size),
                        startIndex = (dto.page - 1).coerceAtLeast(0) * DEFAULT_PAGE_SIZE,
                    ),
                )
            }
        }
    }

    private suspend fun <T> executeJson(
        method: String,
        url: HttpUrl,
        serializer: KSerializer<T>,
        body: RequestBody? = null,
        apiKeyOverride: String? = _session.value.apiKey,
    ): AppResult<T> = withContext(Dispatchers.IO) {
        try {
            val request = buildRequest(method, url, body, apiKeyOverride)
            httpClient.newCall(request).awaitResponse().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = extractSeerrErrorMessage(responseBody, response.code),
                        errorCode = response.code,
                        isNetworkError = response.code >= 500,
                    )
                }
                val parsed = json.decodeFromString(serializer, responseBody)
                AppResult.Success(parsed)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Seerr API %s %s failed", method, url)
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Seerr request failed",
                cause = t,
                isNetworkError = t is IOException,
            )
        }
    }

    private suspend fun executeEmpty(
        method: String,
        url: HttpUrl,
        body: RequestBody? = null,
        apiKeyOverride: String? = _session.value.apiKey,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        try {
            val request = buildRequest(method, url, body, apiKeyOverride)
            httpClient.newCall(request).awaitResponse().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext AppResult.Error(
                        message = extractSeerrErrorMessage(responseBody, response.code),
                        errorCode = response.code,
                        isNetworkError = response.code >= 500,
                    )
                }
                AppResult.Success(Unit)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Seerr API %s %s failed", method, url)
            AppResult.Error(
                message = t.message?.takeIf { it.isNotBlank() } ?: "Seerr request failed",
                cause = t,
                isNetworkError = t is IOException,
            )
        }
    }

    private fun buildRequest(
        method: String,
        url: HttpUrl,
        body: RequestBody?,
        apiKey: String?,
    ): Request {
        val builder = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
        if (!apiKey.isNullOrBlank()) {
            builder.header("X-Api-Key", apiKey)
        }
        when (method.uppercase()) {
            "GET" -> builder.get()
            "DELETE" -> if (body != null) builder.delete(body) else builder.delete()
            "POST" -> builder.post(body ?: EMPTY_JSON_BODY)
            "PUT" -> builder.put(body ?: EMPTY_JSON_BODY)
            else -> builder.method(method, body)
        }
        return builder.build()
    }

    companion object {
        private const val DEFAULT_PAGE_SIZE = 20
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val EMPTY_JSON_BODY = "{}".toRequestBody(JSON_MEDIA_TYPE)

        fun normalizeSeerrUrl(raw: String): String =
            raw.trim().trimEnd('/').removeSuffix("/api/v1").trimEnd('/')

        internal fun buildApiUrl(baseUrl: String, vararg segments: String): HttpUrl? {
            val normalized = normalizeSeerrUrl(baseUrl)
            if (normalized.isEmpty()) return null
            val parsed = normalized.toHttpUrlOrNull() ?: return null
            val builder = parsed.newBuilder()
                .addPathSegment("api")
                .addPathSegment("v1")
            for (seg in segments) {
                builder.addPathSegment(seg)
            }
            return builder.build()
        }

        internal fun buildDiscoverQueryParams(
            filter: SeerrFilter,
            page: Int,
            isMovie: Boolean,
        ): Map<String, String> = buildMap {
            put("page", page.coerceAtLeast(1).toString())
            put("sortBy", filter.sortBy.toApiSortParam(isMovie))
            if (filter.genreIds.isNotEmpty()) {
                put("genre", filter.genreIds.joinToString(","))
            }
            if (filter.studioOrProviderIds.isNotEmpty()) {
                val key = if (isMovie) "studio" else "network"
                put(key, filter.studioOrProviderIds.joinToString(","))
            }
            filter.minVoteAverage?.let { put("voteAverageGte", it.toString()) }
            filter.certification?.takeIf { it.isNotBlank() }?.let { put("certification", it) }
            if (!isMovie) {
                filter.tvStatus?.takeIf { it.isNotBlank() }?.let { put("status", it) }
            }
            filter.language?.takeIf { it.isNotBlank() }?.let { put("language", it) }
        }

        private fun SeerrSortBy.toApiSortParam(isMovie: Boolean): String =
            when (this) {
                SeerrSortBy.POPULARITY_DESC -> "popularity.desc"
                SeerrSortBy.POPULARITY_ASC -> "popularity.asc"
                SeerrSortBy.RELEASE_DATE_DESC -> if (isMovie) "primary_release_date.desc" else "first_air_date.desc"
                SeerrSortBy.RELEASE_DATE_ASC -> if (isMovie) "primary_release_date.asc" else "first_air_date.asc"
                SeerrSortBy.VOTE_AVERAGE_DESC -> "vote_average.desc"
                SeerrSortBy.VOTE_AVERAGE_ASC -> "vote_average.asc"
                SeerrSortBy.TITLE_ASC -> if (isMovie) "title.asc" else "name.asc"
                SeerrSortBy.TITLE_DESC -> if (isMovie) "title.desc" else "name.desc"
            }

        private fun extractSeerrErrorMessage(body: String, statusCode: Int): String {
            if (body.isNotBlank()) {
                val regex = Regex(""""message"\s*:\s*"([^"]+)"""")
                val extracted = regex.find(body)?.groupValues?.getOrNull(1)
                if (!extracted.isNullOrBlank()) return extracted
            }
            return when (statusCode) {
                401 -> "Seerr authentication failed or session expired"
                403 -> "You do not have permission for this Seerr action"
                404 -> "Requested item or Seerr endpoint not found"
                409 -> "This media has already been requested"
                else -> "Seerr server returned HTTP $statusCode"
            }
        }
    }
}
