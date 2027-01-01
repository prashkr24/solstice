package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.database.PinHasher
import app.solstice.jellyfin.core.database.dao.ServerDao
import app.solstice.jellyfin.core.database.dao.UserAccountDao
import app.solstice.jellyfin.core.database.toEntity
import app.solstice.jellyfin.core.database.toModel
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.QuickConnectState
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.network.companion.CompanionApiClient
import app.solstice.jellyfin.core.network.jellyfin.JellyfinClientManager
import app.solstice.jellyfin.core.network.jellyfin.JellyfinVersionPolicy
import app.solstice.jellyfin.core.network.jellyfin.QuickConnectFlowEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val serverDao: ServerDao,
    private val userAccountDao: UserAccountDao,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val clientManager: JellyfinClientManager,
    private val companionApiClient: CompanionApiClient,
) : AuthRepository {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _sessionState = MutableStateFlow<SessionState>(SessionState.Restoring)
    override val sessionState: Flow<SessionState> = _sessionState.asStateFlow()

    override val savedServers: Flow<List<ServerConnection>> =
        serverDao.observeAll().map { list -> list.map { it.toModel() } }

    init {
        scope.launch {
            restoreSessionOnStartup()
        }
    }

    private suspend fun restoreSessionOnStartup() {
        try {
            val pointer = preferencesDataSource.sessionPointer.first()
            val prefs = preferencesDataSource.preferences.first()
            if (pointer.isDemoMode) {
                _sessionState.value = SessionState.Authenticated(
                    server = DemoCinemaCatalog.demoServer,
                    user = DemoCinemaCatalog.demoUser,
                    isDemo = true,
                )
                return
            }

            val serverId = pointer.activeServerId
            val userId = pointer.activeUserId
            if (!prefs.system.signInAutomatically || serverId.isNullOrBlank() || userId.isNullOrBlank()) {
                _sessionState.value = SessionState.Unauthenticated
                return
            }

            val serverEntity = serverDao.getById(serverId)
            val userEntity = userAccountDao.getUser(serverId, userId)
            if (serverEntity == null || userEntity == null) {
                _sessionState.value = SessionState.Unauthenticated
                return
            }

            val server = serverEntity.toModel()
            val user = userEntity.toModel()
            if (userEntity.requireLogin || userEntity.accessToken.isNullOrBlank()) {
                _sessionState.value = SessionState.Unauthenticated
                return
            }
            if (!userEntity.pinHash.isNullOrBlank()) {
                _sessionState.value = SessionState.Locked(server = server, user = user)
                return
            }

            activateLiveSession(server, user, userEntity.accessToken)
        } catch (t: Throwable) {
            Timber.w(t, "Failed to restore active session; defaulting to Unauthenticated")
            _sessionState.value = SessionState.Unauthenticated
        }
    }

    override fun discoverLocalServers(): Flow<DiscoveredServer> =
        clientManager.discoverLocalServers()

    override suspend fun testAndAddServer(inputUrl: String): AppResult<ServerConnection> {
        val probed = when (val result = clientManager.resolveAndProbeServer(inputUrl)) {
            is AppResult.Error -> return result
            is AppResult.Success -> result.data
        }

        val pluginInfo = companionApiClient.probeCompanionPlugin(probed.url)
        val enriched = probed.copy(hasCompanionPlugin = pluginInfo != null)
        serverDao.upsert(enriched.toEntity())
        return AppResult.Success(enriched)
    }

    override suspend fun removeServer(serverId: String): AppResult<Unit> = runRepoCall("Failed to remove server") {
        serverDao.deleteById(serverId)
        val pointer = preferencesDataSource.sessionPointer.first()
        if (pointer.activeServerId == serverId) {
            clientManager.clearSession()
            preferencesDataSource.clearSession()
            _sessionState.value = SessionState.Unauthenticated
        }
    }

    override suspend fun probeServerStatus(serverId: String): AppResult<ServerConnection> {
        if (serverId == DemoCinemaCatalog.DEMO_SERVER_ID) {
            return AppResult.Success(DemoCinemaCatalog.demoServer)
        }
        val entity = serverDao.getById(serverId)
            ?: return AppResult.Error("Server not found")
        val infoResult = clientManager.getPublicSystemInfo(entity.url)
        return when (infoResult) {
            is AppResult.Error -> {
                AppResult.Success(entity.toModel().copy(isOnline = false))
            }

            is AppResult.Success -> {
                val info = infoResult.data
                val qc = when (val qcRes = clientManager.isQuickConnectEnabled(entity.url)) {
                    is AppResult.Success -> qcRes.data
                    is AppResult.Error -> entity.quickConnectEnabled
                }
                val plugin = companionApiClient.probeCompanionPlugin(entity.url) != null
                val updated = entity.toModel().copy(
                    name = info.serverName?.takeIf { it.isNotBlank() } ?: entity.name,
                    version = info.version ?: entity.version,
                    versionStatus = JellyfinVersionPolicy.evaluate(info.version ?: entity.version),
                    quickConnectEnabled = qc,
                    isOnline = true,
                    hasCompanionPlugin = plugin,
                    lastConnectedEpochMs = System.currentTimeMillis(),
                )
                serverDao.upsert(updated.toEntity())
                AppResult.Success(updated)
            }
        }
    }

    override suspend fun getUsersForServer(serverId: String): AppResult<List<UserAccount>> {
        if (serverId == DemoCinemaCatalog.DEMO_SERVER_ID) {
            return AppResult.Success(listOf(DemoCinemaCatalog.demoUser))
        }
        val server = serverDao.getById(serverId)
            ?: return AppResult.Error("Server not found")
        val localUsers = userAccountDao.getUsersForServer(serverId).associateBy { it.id }
        val publicUsersResult = clientManager.getPublicUsers(server.url, serverId)
        val merged = linkedMapOf<String, UserAccount>()

        localUsers.values.forEach { entity ->
            merged[entity.id] = entity.toModel()
        }
        if (publicUsersResult is AppResult.Success) {
            publicUsersResult.data.forEach { publicUser ->
                val existing = merged[publicUser.id]
                merged[publicUser.id] = if (existing != null) {
                    existing.copy(
                        name = publicUser.name,
                        avatarUrl = publicUser.avatarUrl ?: existing.avatarUrl,
                    )
                } else {
                    publicUser
                }
            }
        } else if (merged.isEmpty()) {
            return publicUsersResult
        }

        return AppResult.Success(merged.values.toList())
    }

    override suspend fun signInWithPassword(
        serverId: String,
        username: String,
        password: String,
    ): AppResult<UserAccount> {
        val server = serverDao.getById(serverId)?.toModel()
            ?: return AppResult.Error("Server not found")
        val deviceId = preferencesDataSource.getOrCreateDeviceId()

        val authResult = clientManager.authenticateByName(
            baseUrl = server.url,
            username = username,
            password = password,
            deviceId = deviceId,
        )
        return when (authResult) {
            is AppResult.Error -> authResult
            is AppResult.Success -> {
                val auth = authResult.data
                val existing = userAccountDao.getUser(serverId, auth.user.id)
                val entity = auth.user.copy(serverId = serverId).toEntity(
                    accessToken = auth.accessToken,
                    pinHash = existing?.pinHash,
                    lastUsedEpochMs = System.currentTimeMillis(),
                ).copy(
                    requireLogin = existing?.requireLogin ?: false,
                    localeOverride = existing?.localeOverride,
                    preferredAudioLanguageOverride = existing?.preferredAudioLanguageOverride,
                    preferredSubtitleLanguageOverride = existing?.preferredSubtitleLanguageOverride,
                    subtitleModeOverride = existing?.subtitleModeOverride ?: "USE_USER_PROFILE",
                )
                userAccountDao.upsert(entity)
                val userModel = entity.toModel()
                activateLiveSession(server, userModel, auth.accessToken)
                AppResult.Success(userModel)
            }
        }
    }

    override fun startQuickConnect(serverId: String): Flow<QuickConnectState> = flow {
        val server = serverDao.getById(serverId)?.toModel()
        if (server == null) {
            emit(QuickConnectState.Error("Server not found"))
            return@flow
        }
        val deviceId = preferencesDataSource.getOrCreateDeviceId()
        clientManager.observeQuickConnectFlow(baseUrl = server.url, deviceId = deviceId).collect { event ->
            when (event) {
                QuickConnectFlowEvent.Initiating -> emit(QuickConnectState.Initiating)
                is QuickConnectFlowEvent.AwaitingApproval -> emit(
                    QuickConnectState.AwaitingApproval(code = event.code, secret = event.secret),
                )

                is QuickConnectFlowEvent.Authenticated -> {
                    val auth = event.auth
                    val existing = userAccountDao.getUser(serverId, auth.user.id)
                    val entity = auth.user.copy(serverId = serverId).toEntity(
                        accessToken = auth.accessToken,
                        pinHash = existing?.pinHash,
                        lastUsedEpochMs = System.currentTimeMillis(),
                    ).copy(
                        requireLogin = existing?.requireLogin ?: false,
                        localeOverride = existing?.localeOverride,
                        preferredAudioLanguageOverride = existing?.preferredAudioLanguageOverride,
                        preferredSubtitleLanguageOverride = existing?.preferredSubtitleLanguageOverride,
                        subtitleModeOverride = existing?.subtitleModeOverride ?: "USE_USER_PROFILE",
                    )
                    userAccountDao.upsert(entity)
                    val userModel = entity.toModel()
                    activateLiveSession(server, userModel, auth.accessToken)
                    emit(QuickConnectState.Authenticated(userModel))
                }

                is QuickConnectFlowEvent.Failed -> emit(QuickConnectState.Error(event.message))
            }
        }
    }

    override suspend fun authorizeQuickConnect(code: String): AppResult<Boolean> {
        if (preferencesDataSource.sessionPointer.first().isDemoMode) {
            return AppResult.Success(code.trim().length >= 4)
        }
        return clientManager.authorizeQuickConnect(code)
    }

    override suspend fun selectSavedUser(
        serverId: String,
        userId: String,
        pin: String?,
    ): AppResult<UserAccount> {
        if (serverId == DemoCinemaCatalog.DEMO_SERVER_ID) {
            enterDemoMode()
            return AppResult.Success(DemoCinemaCatalog.demoUser)
        }
        val server = serverDao.getById(serverId)?.toModel()
            ?: return AppResult.Error("Server not found")
        val entity = userAccountDao.getUser(serverId, userId)
            ?: return AppResult.Error("User requires password or Quick Connect sign-in")

        if (entity.requireLogin || entity.accessToken.isNullOrBlank()) {
            return AppResult.Error("This profile requires signing in with credentials")
        }

        if (!entity.pinHash.isNullOrBlank()) {
            if (pin == null) {
                _sessionState.value = SessionState.Locked(server = server, user = entity.toModel())
                return AppResult.Error("PIN required")
            }
            if (!PinHasher.verify(pin, entity.pinHash)) {
                return AppResult.Error("Incorrect PIN")
            }
        }

        val updated = entity.copy(lastUsedEpochMs = System.currentTimeMillis())
        userAccountDao.upsert(updated)
        val userModel = updated.toModel()
        activateLiveSession(server, userModel, updated.accessToken)
        return AppResult.Success(userModel)
    }

    override suspend fun unlockWithPin(pin: String): AppResult<Boolean> {
        val current = _sessionState.value
        val (server, user) = when (current) {
            is SessionState.Locked -> current.server to current.user
            is SessionState.Authenticated -> current.server to current.user
            else -> return AppResult.Error("No locked profile")
        }
        val entity = userAccountDao.getUser(server.id, user.id)
            ?: return AppResult.Error("Profile not found")
        if (!PinHasher.verify(pin, entity.pinHash)) {
            return AppResult.Success(false)
        }
        activateLiveSession(server, entity.toModel(), entity.accessToken)
        return AppResult.Success(true)
    }

    override suspend fun setUserPin(userId: String, pin: String?): AppResult<Unit> = runRepoCall("Failed to update PIN") {
        val pointer = preferencesDataSource.sessionPointer.first()
        val serverId = pointer.activeServerId ?: return@runRepoCall
        val hash = pin?.takeIf { it.isNotBlank() }?.let { PinHasher.hash(it) }
        userAccountDao.updatePinHash(serverId, userId, hash)
        refreshSessionUserFromDb(serverId, userId)
    }

    override suspend fun setRequireLogin(userId: String, requireLogin: Boolean): AppResult<Unit> =
        runRepoCall("Failed to update login requirement") {
            val pointer = preferencesDataSource.sessionPointer.first()
            val serverId = pointer.activeServerId ?: return@runRepoCall
            userAccountDao.updateRequireLogin(serverId, userId, requireLogin)
            refreshSessionUserFromDb(serverId, userId)
        }

    override suspend fun updateUserLocale(userId: String, localeTag: String?): AppResult<Unit> =
        runRepoCall("Failed to update locale") {
            val pointer = preferencesDataSource.sessionPointer.first()
            val serverId = pointer.activeServerId ?: return@runRepoCall
            userAccountDao.updateLocale(serverId, userId, localeTag)
            refreshSessionUserFromDb(serverId, userId)
        }

    override suspend fun updateUserLanguageOverrides(
        userId: String,
        overrides: UserProfileLanguageOverrides,
    ): AppResult<Unit> = runRepoCall("Failed to update language overrides") {
        val pointer = preferencesDataSource.sessionPointer.first()
        val serverId = pointer.activeServerId ?: return@runRepoCall
        userAccountDao.updateLanguageOverrides(
            serverId = serverId,
            userId = userId,
            audioLang = overrides.preferredAudioLanguage,
            subtitleLang = overrides.preferredSubtitleLanguage,
            subtitleMode = overrides.subtitleMode.name,
        )
        refreshSessionUserFromDb(serverId, userId)
    }

    override suspend fun removeSavedUser(serverId: String, userId: String): AppResult<Unit> =
        runRepoCall("Failed to remove user") {
            userAccountDao.deleteUser(serverId, userId)
            val pointer = preferencesDataSource.sessionPointer.first()
            if (pointer.activeServerId == serverId && pointer.activeUserId == userId) {
                signOut()
            }
        }

    override suspend fun enterDemoMode(): AppResult<SessionState.Authenticated> {
        clientManager.clearSession()
        preferencesDataSource.setActiveSession(
            serverId = DemoCinemaCatalog.DEMO_SERVER_ID,
            userId = DemoCinemaCatalog.DEMO_USER_ID,
            isDemoMode = true,
        )
        val authed = SessionState.Authenticated(
            server = DemoCinemaCatalog.demoServer,
            user = DemoCinemaCatalog.demoUser,
            isDemo = true,
        )
        _sessionState.value = authed
        return AppResult.Success(authed)
    }

    override suspend fun signOut(): AppResult<Unit> = runRepoCall("Failed to sign out") {
        clientManager.clearSession()
        preferencesDataSource.clearSession()
        _sessionState.value = SessionState.Unauthenticated
    }

    private suspend fun activateLiveSession(
        server: ServerConnection,
        user: UserAccount,
        accessToken: String?,
    ) {
        val deviceId = preferencesDataSource.getOrCreateDeviceId()
        clientManager.configureSession(
            baseUrl = server.url,
            accessToken = accessToken,
            userId = user.id,
            serverId = server.id,
            serverVersion = server.version,
            deviceId = deviceId,
            connectWebSocket = !accessToken.isNullOrBlank(),
        )
        preferencesDataSource.setActiveSession(
            serverId = server.id,
            userId = user.id,
            isDemoMode = false,
        )
        _sessionState.value = SessionState.Authenticated(
            server = server,
            user = user,
            isDemo = false,
        )
        // Fire-and-forget session capability registration (Edge Case #10)
        scope.launch {
            clientManager.reportSessionCapabilities()
        }
    }

    private suspend fun refreshSessionUserFromDb(serverId: String, userId: String) {
        val current = _sessionState.value
        if (current is SessionState.Authenticated && current.server.id == serverId && current.user.id == userId) {
            val fresh = userAccountDao.getUser(serverId, userId)?.toModel() ?: return
            _sessionState.value = current.copy(user = fresh)
        }
    }
}
