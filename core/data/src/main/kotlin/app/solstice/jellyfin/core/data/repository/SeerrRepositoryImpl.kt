package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.database.dao.SeerrConfigDao
import app.solstice.jellyfin.core.database.toEntity
import app.solstice.jellyfin.core.database.toModel
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.network.companion.CompanionApiClient
import app.solstice.jellyfin.core.network.seerr.SeerrApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class SeerrRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val seerrConfigDao: SeerrConfigDao,
    private val seerrApiClient: SeerrApiClient,
    private val companionApiClient: CompanionApiClient,
    private val demoState: DemoCinemaState,
) : SeerrRepository {

    override val config: Flow<SeerrConfig> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            if (pointer.isDemoMode || pointer.activeServerId == DemoCinemaCatalog.DEMO_SERVER_ID) {
                flowOf(
                    SeerrConfig(
                        enabled = true,
                        serverUrl = "https://seerr.demo.solstice.local",
                        authMode = SeerrAuthMode.COMPANION_PLUGIN,
                        username = DemoCinemaCatalog.demoUser.name,
                        isPluginManaged = true,
                    ),
                )
            } else {
                val serverId = pointer.activeServerId ?: return@flatMapLatest flowOf(SeerrConfig())
                val userId = pointer.activeUserId ?: return@flatMapLatest flowOf(SeerrConfig())
                seerrConfigDao.observe(serverId, userId).map { entity ->
                    if (entity != null && entity.enabled && !seerrApiClient.currentSession.isConfigured) {
                        seerrApiClient.configureSession(
                            baseUrl = entity.serverUrl,
                            authMode = entity.toModel().authMode,
                            apiKey = entity.apiKey,
                            sessionCookie = entity.sessionCookie,
                            cacheImagesProxy = entity.cacheImagesProxy,
                            isPluginManaged = entity.isPluginManaged,
                        )
                    }
                    entity?.toModel() ?: SeerrConfig()
                }
            }
        }

    override suspend fun configureWithApiKey(serverUrl: String, apiKey: String): AppResult<SeerrConfig> =
        withContext(Dispatchers.IO) {
            val result = seerrApiClient.authenticateWithApiKey(serverUrl, apiKey)
            when (result) {
                is AppResult.Error -> result
                is AppResult.Success -> {
                    val cfg = result.data.config
                    persistConfig(cfg, apiKey = apiKey, sessionCookie = null)
                    AppResult.Success(cfg)
                }
            }
        }

    override suspend fun configureWithLocalLogin(
        serverUrl: String,
        email: String,
        password: String,
    ): AppResult<SeerrConfig> = withContext(Dispatchers.IO) {
        val result = seerrApiClient.authenticateWithLocalCredentials(serverUrl, email, password)
        when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val cfg = result.data.config
                persistConfig(cfg, apiKey = null, sessionCookie = result.data.exportedSessionCookie)
                AppResult.Success(cfg)
            }
        }
    }

    override suspend fun configureWithJellyfinLogin(
        serverUrl: String,
        username: String,
        password: String,
    ): AppResult<SeerrConfig> = withContext(Dispatchers.IO) {
        val result = seerrApiClient.authenticateWithJellyfinCredentials(
            serverUrl = serverUrl,
            username = username,
            password = password,
            jellyfinHostname = sessionContext.activeBaseUrl,
        )
        when (result) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val cfg = result.data.config
                persistConfig(cfg, apiKey = null, sessionCookie = result.data.exportedSessionCookie)
                AppResult.Success(cfg)
            }
        }
    }

    /**
     * Attempts zero-config Seerr setup via Wholphin Companion Plugin `/wholphin/seerrsettings`.
     */
    suspend fun tryAutoConfigureFromCompanionPlugin(): AppResult<SeerrConfig?> = withContext(Dispatchers.IO) {
        val pluginSettings = companionApiClient.getPluginSeerrSettings()
            ?: return@withContext AppResult.Success(null)
        when (val result = seerrApiClient.configureFromCompanionPlugin(pluginSettings)) {
            is AppResult.Error -> result
            is AppResult.Success -> {
                val cfg = result.data.config
                persistConfig(
                    config = cfg,
                    apiKey = pluginSettings.resolvedApiKey,
                    sessionCookie = result.data.exportedSessionCookie,
                )
                AppResult.Success(cfg)
            }
        }
    }

    override suspend fun disconnect(): AppResult<Unit> = runRepoCall("Failed to disconnect Seerr") {
        seerrApiClient.logout()
        if (!sessionContext.isDemoMode()) {
            seerrConfigDao.delete(sessionContext.activeServerId(), sessionContext.activeUserId())
        }
        preferencesDataSource.updateSeerr { SeerrConfig() }
    }

    override suspend fun getTrending(page: Int): AppResult<PagedResult<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            val items = demoState.seerrItems.value
            return AppResult.Success(PagedResult(items, items.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getTrending(page)
    }

    override suspend fun getDiscoverMovies(filter: SeerrFilter, page: Int): AppResult<PagedResult<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            val items = demoState.seerrItems.value.filter { it.mediaType == SeerrMediaType.MOVIE }
            return AppResult.Success(PagedResult(items, items.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getDiscoverMovies(filter, page)
    }

    override suspend fun getDiscoverTv(filter: SeerrFilter, page: Int): AppResult<PagedResult<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            val items = demoState.seerrItems.value.filter { it.mediaType == SeerrMediaType.TV }
            return AppResult.Success(PagedResult(items, items.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getDiscoverTv(filter, page)
    }

    override suspend fun getUpcomingMovies(page: Int): AppResult<PagedResult<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            val items = demoState.seerrItems.value.filter { it.mediaType == SeerrMediaType.MOVIE }
            return AppResult.Success(PagedResult(items, items.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getUpcomingMovies(page)
    }

    override suspend fun getUpcomingTv(page: Int): AppResult<PagedResult<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            val items = demoState.seerrItems.value.filter { it.mediaType == SeerrMediaType.TV }
            return AppResult.Success(PagedResult(items, items.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getUpcomingTv(page)
    }

    override suspend fun getRequests(page: Int): AppResult<PagedResult<SeerrRequest>> {
        if (sessionContext.isDemoMode()) {
            val reqs = demoState.seerrRequests.value
            return AppResult.Success(PagedResult(reqs, reqs.size, 0))
        }
        ensureConfiguredSession()
        return seerrApiClient.getMyRequests(page = page)
    }

    override suspend fun getMediaDetails(tmdbId: Int, mediaType: SeerrMediaType): AppResult<SeerrMediaDetails> {
        if (sessionContext.isDemoMode()) {
            val item = demoState.seerrItems.value.firstOrNull { it.tmdbId == tmdbId }
                ?: demoState.seerrItems.value.first()
            return AppResult.Success(
                SeerrMediaDetails(
                    item = item,
                    tagline = "Discover and request directly into Solstice Cinema.",
                    runtimeMinutes = 148,
                    rottenTomatoesCriticScore = 94,
                    rottenTomatoesAudienceScore = 96,
                    trailerUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
                    cast = DemoCinemaCatalog.people,
                    seasons = if (item.mediaType == SeerrMediaType.TV) DemoCinemaCatalog.seerrSeasons else emptyList(),
                    similar = demoState.seerrItems.value.filter { it.tmdbId != item.tmdbId }.take(4),
                    recommended = demoState.seerrItems.value.filter { it.tmdbId != item.tmdbId }.reversed().take(4),
                    requests = demoState.seerrRequests.value.filter { it.tmdbId == item.tmdbId },
                    canRequest = true,
                    canRequest4k = true,
                    canRequestAdvanced = true,
                    canManageRequests = true,
                    isBlocklisted = item.status == SeerrAvailabilityStatus.BLOCKLISTED,
                ),
            )
        }
        ensureConfiguredSession()
        return seerrApiClient.getMediaDetails(tmdbId, mediaType)
    }

    override suspend fun getPersonCredits(personName: String): AppResult<List<SeerrMediaItem>> {
        if (sessionContext.isDemoMode()) {
            return AppResult.Success(demoState.seerrItems.value.take(4))
        }
        ensureConfiguredSession()
        return seerrApiClient.getPersonCreditsByName(personName)
    }

    override suspend fun getArrServers(mediaType: SeerrMediaType): AppResult<List<SeerrArrServer>> {
        if (sessionContext.isDemoMode()) {
            return AppResult.Success(DemoCinemaCatalog.seerrArrServers)
        }
        ensureConfiguredSession()
        return seerrApiClient.getArrServers(mediaType)
    }

    override suspend fun submitRequest(payload: SeerrRequestPayload): AppResult<SeerrRequest> {
        if (sessionContext.isDemoMode()) {
            return AppResult.Success(demoState.submitSeerrRequest(payload))
        }
        ensureConfiguredSession()
        return seerrApiClient.createOrUpdateRequest(payload)
    }

    override suspend fun cancelRequest(requestId: Int): AppResult<Unit> {
        if (sessionContext.isDemoMode()) {
            demoState.cancelSeerrRequest(requestId)
            return AppResult.Success(Unit)
        }
        ensureConfiguredSession()
        return seerrApiClient.cancelRequest(requestId)
    }

    override suspend fun toggleBlocklist(
        tmdbId: Int,
        mediaType: SeerrMediaType,
        blocklist: Boolean,
    ): AppResult<Unit> {
        if (sessionContext.isDemoMode()) {
            demoState.toggleSeerrBlocklist(tmdbId, blocklist)
            return AppResult.Success(Unit)
        }
        ensureConfiguredSession()
        return if (blocklist) {
            seerrApiClient.addToBlocklist(tmdbId, mediaType)
        } else {
            seerrApiClient.removeFromBlocklist(tmdbId)
        }
    }

    private suspend fun ensureConfiguredSession() {
        if (seerrApiClient.currentSession.isConfigured) return
        val entity = seerrConfigDao.get(sessionContext.activeServerId(), sessionContext.activeUserId()) ?: return
        if (entity.enabled && entity.serverUrl.isNotBlank()) {
            seerrApiClient.configureSession(
                baseUrl = entity.serverUrl,
                authMode = entity.toModel().authMode,
                apiKey = entity.apiKey,
                sessionCookie = entity.sessionCookie,
                cacheImagesProxy = entity.cacheImagesProxy,
                isPluginManaged = entity.isPluginManaged,
            )
        }
    }

    private suspend fun persistConfig(
        config: SeerrConfig,
        apiKey: String?,
        sessionCookie: String?,
    ) {
        seerrConfigDao.upsert(
            config.toEntity(
                serverId = sessionContext.activeServerId(),
                userId = sessionContext.activeUserId(),
                apiKey = apiKey,
                sessionCookie = sessionCookie,
            ),
        )
        preferencesDataSource.updateSeerr { config }
    }
}
