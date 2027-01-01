package app.solstice.jellyfin.core.network.jellyfin

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.model.SubtitleSelectionMode
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.getOrDefault
import app.solstice.jellyfin.core.network.di.StandardOkHttpClient
import app.solstice.jellyfin.core.network.http.ActiveJellyfinSession
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import app.solstice.jellyfin.core.network.http.SolsticeClientConfig
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.android.androidDevice
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.client.HttpClientOptions
import org.jellyfin.sdk.api.client.exception.ApiClientException
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.api.client.extensions.authenticateUserByName
import org.jellyfin.sdk.api.client.extensions.authenticateWithQuickConnect
import org.jellyfin.sdk.api.client.extensions.authenticationApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.systemApi
import org.jellyfin.sdk.api.client.extensions.userApi
import org.jellyfin.sdk.api.okhttp.OkHttpFactory
import org.jellyfin.sdk.createJellyfin
import org.jellyfin.sdk.discovery.RecommendedServerInfoScore
import org.jellyfin.sdk.discovery.RecommendedServerIssue
import org.jellyfin.sdk.model.ClientInfo
import org.jellyfin.sdk.model.DeviceInfo
import org.jellyfin.sdk.model.api.ClientCapabilitiesDto
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.PublicSystemInfo
import org.jellyfin.sdk.model.api.SubtitlePlaybackMode
import org.jellyfin.sdk.model.api.SystemInfo
import org.jellyfin.sdk.model.api.UserDto
import timber.log.Timber
import java.io.IOException
import java.net.SocketException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.milliseconds
import org.jellyfin.sdk.model.api.MediaType as JellyfinMediaType

data class RecommendedServerCandidate(
    val address: String,
    val score: RecommendedServerInfoScore,
    val responseTimeMs: Long,
    val systemInfo: PublicSystemInfo?,
    val versionStatus: ServerVersionStatus,
    val issues: List<String>,
)

data class JellyfinAuthResponse(
    val serverId: String,
    val accessToken: String,
    val user: UserAccount,
    val rawUser: UserDto,
)

data class QuickConnectSession(
    val code: String,
    val secret: String,
    val authenticated: Boolean,
)

data class QuickConnectPollResult(
    val authenticated: Boolean,
    val code: String,
    val secret: String,
)

sealed interface QuickConnectFlowEvent {
    data object Initiating : QuickConnectFlowEvent
    data class AwaitingApproval(val code: String, val secret: String) : QuickConnectFlowEvent
    data class Authenticated(val auth: JellyfinAuthResponse) : QuickConnectFlowEvent
    data class Failed(val message: String, val cause: Throwable? = null) : QuickConnectFlowEvent
}

/**
 * Central manager for the Jellyfin Kotlin SDK 1.9.4 singleton, active multi-server/multi-user
 * [ApiClient] switching, LAN UDP discovery, URL recommendation, Quick Connect, password auth,
 * session capabilities reporting, and WebSocket lifecycle coordination.
 */
@Singleton
class JellyfinClientManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @StandardOkHttpClient private val standardOkHttpClient: OkHttpClient,
    private val clientConfig: SolsticeClientConfig,
    private val credentialsProvider: ActiveSessionCredentialsProvider,
    private val webSocketManager: JellyfinWebSocketManager,
) {
    private val defaultDeviceInfo: DeviceInfo = androidDevice(context)

    private val sdkClientInfo: ClientInfo = ClientInfo(
        name = clientConfig.clientName,
        version = clientConfig.clientVersion,
    )

    private val okHttpFactory: OkHttpFactory = OkHttpFactory(base = standardOkHttpClient)

    val jellyfin: Jellyfin = createJellyfin {
        context = this@JellyfinClientManager.context
        clientInfo = sdkClientInfo
        deviceInfo = defaultDeviceInfo
        apiClientFactory = okHttpFactory
        socketConnectionFactory = okHttpFactory
        minimumServerVersion = JellyfinVersionPolicy.MINIMUM_SUPPORTED_VERSION
    }

    /**
     * Reusable active [ApiClient] updated cleanly on server/user switches.
     */
    val activeApiClient: ApiClient = jellyfin.createApi(
        baseUrl = null,
        accessToken = null,
        clientInfo = sdkClientInfo,
        deviceInfo = defaultDeviceInfo,
    )

    val activeSession: StateFlow<ActiveJellyfinSession?> = credentialsProvider.session

    val currentDeviceId: String
        get() = credentialsProvider.currentSession?.deviceId ?: defaultDeviceInfo.id

    val currentDeviceName: String
        get() = credentialsProvider.currentSession?.deviceName ?: defaultDeviceInfo.name

    /**
     * Switches the active [ApiClient] and updates [ActiveSessionCredentialsProvider] so
     * `@AuthOkHttpClient` (Coil, Media3, CompanionApi) immediately authenticates against the
     * selected server/user. Optionally connects the WebSocket and reports capabilities.
     */
    fun configureSession(
        baseUrl: String,
        accessToken: String? = null,
        userId: String? = null,
        serverId: String? = null,
        serverVersion: String? = null,
        deviceId: String? = null,
        connectWebSocket: Boolean = false,
    ): ApiClient {
        val normalizedUrl = baseUrl.trim().trimEnd('/')
        val resolvedDeviceInfo = if (!deviceId.isNullOrBlank()) {
            defaultDeviceInfo.copy(id = deviceId)
        } else {
            defaultDeviceInfo
        }

        activeApiClient.update(
            baseUrl = normalizedUrl,
            accessToken = accessToken,
            clientInfo = sdkClientInfo,
            deviceInfo = resolvedDeviceInfo,
        )

        credentialsProvider.update(
            ActiveJellyfinSession(
                serverId = serverId,
                baseUrl = normalizedUrl,
                accessToken = accessToken,
                userId = userId,
                serverVersion = serverVersion,
                deviceId = resolvedDeviceInfo.id,
                deviceName = resolvedDeviceInfo.name,
                clientName = sdkClientInfo.name,
                clientVersion = sdkClientInfo.version,
            ),
        )

        if (connectWebSocket && !accessToken.isNullOrBlank()) {
            webSocketManager.connect(activeApiClient)
        } else if (accessToken.isNullOrBlank()) {
            webSocketManager.disconnect()
        }

        return activeApiClient
    }

    /**
     * Clears active session credentials and stops the WebSocket listener.
     */
    fun clearSession() {
        webSocketManager.disconnect()
        credentialsProvider.clear()
        activeApiClient.update(
            baseUrl = null,
            accessToken = null,
            clientInfo = sdkClientInfo,
            deviceInfo = defaultDeviceInfo,
        )
    }

    /**
     * Creates an isolated transient [ApiClient] for probing servers or signing in on another
     * server without mutating the currently active session.
     */
    fun createTransientClient(
        baseUrl: String,
        accessToken: String? = null,
        deviceId: String? = null,
        timeoutMs: Long? = null,
    ): ApiClient {
        val normalizedUrl = baseUrl.trim().trimEnd('/')
        val resolvedDevice = if (!deviceId.isNullOrBlank()) {
            defaultDeviceInfo.copy(id = deviceId)
        } else {
            defaultDeviceInfo
        }
        val httpOptions = if (timeoutMs != null) {
            val d = timeoutMs.milliseconds
            HttpClientOptions(
                requestTimeout = d,
                connectTimeout = d,
                socketTimeout = d,
            )
        } else {
            HttpClientOptions()
        }
        return jellyfin.createApi(
            baseUrl = normalizedUrl,
            accessToken = accessToken,
            clientInfo = sdkClientInfo,
            deviceInfo = resolvedDevice,
            httpClientOptions = httpOptions,
        )
    }

    /**
     * Returns whether Android 16+ `ACCESS_LOCAL_NETWORK` permission is granted (Edge Case #21).
     * Always returns `true` on Android 15 (API 35) and below.
     */
    fun hasLocalNetworkPermission(): Boolean {
        if (Build.VERSION.SDK_INT < ANDROID_16_API_LEVEL) return true
        return ContextCompat.checkSelfPermission(
            context,
            PERMISSION_ACCESS_LOCAL_NETWORK,
        ) == PackageManager.PERMISSION_GRANTED
    }

    /**
     * Discovers Jellyfin servers on the local LAN via UDP broadcast.
     * Gracefully handles Android 16 `ACCESS_LOCAL_NETWORK` `SecurityException` and socket errors
     * without crashing (Domain 1 & Edge Case #21).
     */
    fun discoverLocalServers(
        timeoutMs: Int = DEFAULT_DISCOVERY_TIMEOUT_MS,
        maxServers: Int = DEFAULT_DISCOVERY_MAX_SERVERS,
    ): Flow<DiscoveredServer> =
        jellyfin.discovery
            .discoverLocalServers(timeout = timeoutMs, maxServers = maxServers)
            .map { info ->
                DiscoveredServer(
                    id = info.id,
                    name = info.name,
                    address = info.address.trimEnd('/'),
                    endpointAddress = info.endpointAddress?.trimEnd('/'),
                )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                when (error) {
                    is SecurityException -> Timber.w(
                        error,
                        "LAN discovery blocked by SecurityException (Android 16 ACCESS_LOCAL_NETWORK)",
                    )
                    is SocketException, is IOException -> Timber.w(
                        error,
                        "LAN server discovery failed due to network socket error",
                    )
                    else -> Timber.w(error, "Unexpected LAN server discovery error")
                }
            }
            .flowOn(Dispatchers.IO)

    /**
     * Uses Jellyfin SDK URL normalization and recommendation scoring (`HTTP`/`HTTPS`, ports
     * `8096`/`8920`, subpaths) and evaluates every candidate against [JellyfinVersionPolicy].
     */
    suspend fun getRecommendedServers(
        inputUrl: String,
    ): AppResult<List<RecommendedServerCandidate>> = withContext(Dispatchers.IO) {
        val trimmed = inputUrl.trim()
        if (trimmed.isEmpty()) {
            return@withContext AppResult.Error("Server URL cannot be empty")
        }
        try {
            val candidates = jellyfin.discovery.getAddressCandidates(trimmed)
            val evaluated = jellyfin.discovery.getRecommendedServers(
                servers = candidates,
                minimumScore = RecommendedServerInfoScore.OK,
            ).ifEmpty {
                jellyfin.discovery.getRecommendedServers(
                    servers = candidates,
                    minimumScore = RecommendedServerInfoScore.BAD,
                )
            }

            val mapped = evaluated.map { info ->
                val sysInfo = info.systemInfo.getOrNull()
                RecommendedServerCandidate(
                    address = info.address.trimEnd('/'),
                    score = info.score,
                    responseTimeMs = info.responseTime,
                    systemInfo = sysInfo,
                    versionStatus = JellyfinVersionPolicy.evaluate(sysInfo?.version),
                    issues = info.issues.map { it.toHumanMessage() },
                )
            }
            AppResult.Success(mapped)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Timber.w(t, "Failed to resolve server URL: %s", trimmed)
            AppResult.Error(
                message = t.toFriendlyNetworkMessage("Could not resolve server address"),
                cause = t,
                isNetworkError = true,
            )
        }
    }

    /**
     * Resolves a user-entered URL into the best reachable [ServerConnection] candidate,
     * including Quick Connect capability detection and server version status.
     */
    suspend fun resolveAndProbeServer(
        inputUrl: String,
    ): AppResult<ServerConnection> = withContext(Dispatchers.IO) {
        val recommended = when (val result = getRecommendedServers(inputUrl)) {
            is AppResult.Error -> return@withContext result
            is AppResult.Success -> result.data
        }

        val best = recommended.firstOrNull {
            it.score == RecommendedServerInfoScore.GREAT ||
                it.score == RecommendedServerInfoScore.GOOD ||
                it.score == RecommendedServerInfoScore.OK
        } ?: recommended.firstOrNull { it.systemInfo != null }

        if (best == null || best.systemInfo == null) {
            val firstIssue = recommended.firstOrNull()?.issues?.firstOrNull()
                ?: "Unable to reach a Jellyfin server at $inputUrl"
            return@withContext AppResult.Error(message = firstIssue, isNetworkError = true)
        }

        val sysInfo = best.systemInfo
        val quickConnectEnabled = isQuickConnectEnabled(best.address).getOrDefault(false)
        AppResult.Success(
            ServerConnection(
                id = sysInfo.id ?: UUID.nameUUIDFromBytes(best.address.toByteArray()).toString(),
                name = sysInfo.serverName?.takeIf { it.isNotBlank() } ?: best.address,
                url = best.address,
                version = sysInfo.version,
                versionStatus = best.versionStatus,
                quickConnectEnabled = quickConnectEnabled,
                isDemo = false,
                isOnline = true,
                lastConnectedEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    /**
     * Probes a known server URL with Wholphin's 6-second timeout (Domain 1).
     */
    suspend fun getPublicSystemInfo(
        baseUrl: String,
        timeoutMs: Long = SERVER_PROBE_TIMEOUT_MS,
    ): AppResult<PublicSystemInfo> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to reach Jellyfin server") {
            val client = createTransientClient(baseUrl = baseUrl, timeoutMs = timeoutMs)
            withTimeout(timeoutMs) {
                client.systemApi.getPublicSystemInfo().content
            }
        }
    }

    suspend fun getSystemInfo(
        apiClient: ApiClient = activeApiClient,
    ): AppResult<SystemInfo> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to fetch server system info") {
            apiClient.systemApi.getSystemInfo().content
        }
    }

    suspend fun getPublicUsers(
        baseUrl: String,
        serverId: String? = null,
    ): AppResult<List<UserAccount>> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to load public users") {
            val client = createTransientClient(baseUrl = baseUrl)
            val normalizedBase = baseUrl.trim().trimEnd('/')
            client.userApi.getPublicUsers().content.map { dto ->
                dto.toUserAccount(
                    baseUrl = normalizedBase,
                    fallbackServerId = serverId,
                    hasSavedCredentials = false,
                )
            }
        }
    }

    suspend fun getCurrentUser(
        apiClient: ApiClient = activeApiClient,
    ): AppResult<UserAccount> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to load current user") {
            val dto = apiClient.userApi.getCurrentUser().content
            dto.toUserAccount(
                baseUrl = apiClient.baseUrl,
                fallbackServerId = credentialsProvider.currentSession?.serverId,
                hasSavedCredentials = !apiClient.accessToken.isNullOrBlank(),
            )
        }
    }

    /**
     * Authenticates a user via username and password against [baseUrl].
     */
    suspend fun authenticateByName(
        baseUrl: String,
        username: String,
        password: String,
        deviceId: String? = null,
    ): AppResult<JellyfinAuthResponse> = withContext(Dispatchers.IO) {
        runSdkCall("Authentication failed") {
            val normalizedBase = baseUrl.trim().trimEnd('/')
            val client = createTransientClient(baseUrl = normalizedBase, deviceId = deviceId)
            val result = client.authenticationApi
                .authenticateUserByName(username = username.trim(), password = password)
                .content

            val token = result.accessToken
                ?: throw IllegalStateException("Jellyfin returned empty access token")
            val userDto = result.user
                ?: throw IllegalStateException("Jellyfin returned empty user payload")
            val resolvedServerId = result.serverId ?: userDto.serverId.orEmpty()

            JellyfinAuthResponse(
                serverId = resolvedServerId,
                accessToken = token,
                user = userDto.toUserAccount(
                    baseUrl = normalizedBase,
                    fallbackServerId = resolvedServerId,
                    hasSavedCredentials = true,
                ),
                rawUser = userDto,
            )
        }
    }

    /**
     * Checks whether Quick Connect is enabled on [baseUrl].
     */
    suspend fun isQuickConnectEnabled(
        baseUrl: String,
    ): AppResult<Boolean> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to check Quick Connect status") {
            val client = createTransientClient(baseUrl = baseUrl, timeoutMs = SERVER_PROBE_TIMEOUT_MS)
            client.authenticationApi.getQuickConnectEnabled().content
        }
    }

    /**
     * Initiates a Quick Connect session and returns the 6-digit display code + polling secret.
     */
    suspend fun initiateQuickConnect(
        baseUrl: String,
        deviceId: String? = null,
    ): AppResult<QuickConnectSession> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to initiate Quick Connect") {
            val client = createTransientClient(baseUrl = baseUrl, deviceId = deviceId)
            val result = client.authenticationApi.initiateQuickConnect().content
            QuickConnectSession(
                code = result.code,
                secret = result.secret,
                authenticated = result.authenticated,
            )
        }
    }

    /**
     * Polls Quick Connect approval state for [secret].
     */
    suspend fun pollQuickConnect(
        baseUrl: String,
        secret: String,
        deviceId: String? = null,
    ): AppResult<QuickConnectPollResult> = withContext(Dispatchers.IO) {
        runSdkCall("Failed to poll Quick Connect state") {
            val client = createTransientClient(baseUrl = baseUrl, deviceId = deviceId)
            val result = client.authenticationApi.getQuickConnectState(secret = secret).content
            QuickConnectPollResult(
                authenticated = result.authenticated,
                code = result.code,
                secret = result.secret,
            )
        }
    }

    /**
     * Completes Quick Connect login once approved and returns the access token and user account.
     */
    suspend fun authenticateWithQuickConnect(
        baseUrl: String,
        secret: String,
        deviceId: String? = null,
    ): AppResult<JellyfinAuthResponse> = withContext(Dispatchers.IO) {
        runSdkCall("Quick Connect authentication failed") {
            val normalizedBase = baseUrl.trim().trimEnd('/')
            val client = createTransientClient(baseUrl = normalizedBase, deviceId = deviceId)
            val result = client.authenticationApi
                .authenticateWithQuickConnect(secret = secret)
                .content

            val token = result.accessToken
                ?: throw IllegalStateException("Jellyfin returned empty access token")
            val userDto = result.user
                ?: throw IllegalStateException("Jellyfin returned empty user payload")
            val resolvedServerId = result.serverId ?: userDto.serverId.orEmpty()

            JellyfinAuthResponse(
                serverId = resolvedServerId,
                accessToken = token,
                user = userDto.toUserAccount(
                    baseUrl = normalizedBase,
                    fallbackServerId = resolvedServerId,
                    hasSavedCredentials = true,
                ),
                rawUser = userDto,
            )
        }
    }

    /**
     * Full cancellable Quick Connect polling Flow: initiates, emits 6-digit code, polls every
     * **5 seconds** (Edge Case #16), stops immediately upon approval or cancellation, and exchanges
     * the approved secret for a full [JellyfinAuthResponse].
     */
    fun observeQuickConnectFlow(
        baseUrl: String,
        deviceId: String? = null,
        pollIntervalMs: Long = QUICK_CONNECT_POLL_INTERVAL_MS,
    ): Flow<QuickConnectFlowEvent> = flow {
        emit(QuickConnectFlowEvent.Initiating)

        val initResult = initiateQuickConnect(baseUrl = baseUrl, deviceId = deviceId)
        val session = when (initResult) {
            is AppResult.Success -> initResult.data
            is AppResult.Error -> {
                emit(QuickConnectFlowEvent.Failed(initResult.message, initResult.cause))
                return@flow
            }
        }

        emit(QuickConnectFlowEvent.AwaitingApproval(code = session.code, secret = session.secret))

        var approved = session.authenticated
        var consecutiveErrors = 0
        while (!approved && currentCoroutineContext().isActive) {
            delay(pollIntervalMs)
            when (val poll = pollQuickConnect(baseUrl = baseUrl, secret = session.secret, deviceId = deviceId)) {
                is AppResult.Success -> {
                    consecutiveErrors = 0
                    approved = poll.data.authenticated
                }

                is AppResult.Error -> {
                    consecutiveErrors++
                    if (poll.errorCode == 404 || consecutiveErrors >= MAX_QUICK_CONNECT_POLL_ERRORS) {
                        emit(
                            QuickConnectFlowEvent.Failed(
                                message = poll.message.ifBlank { "Quick Connect code expired" },
                                cause = poll.cause,
                            ),
                        )
                        return@flow
                    }
                }
            }
        }

        if (!approved) return@flow

        when (val auth = authenticateWithQuickConnect(baseUrl = baseUrl, secret = session.secret, deviceId = deviceId)) {
            is AppResult.Success -> emit(QuickConnectFlowEvent.Authenticated(auth.data))
            is AppResult.Error -> emit(QuickConnectFlowEvent.Failed(auth.message, auth.cause))
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Authorizes ANOTHER device's Quick Connect 6-digit [code] using the currently signed-in
     * session (Domain 1: Settings -> Advanced -> Quick Connect).
     */
    suspend fun authorizeQuickConnect(
        code: String,
        userId: String? = credentialsProvider.activeUserId,
        apiClient: ApiClient = activeApiClient,
    ): AppResult<Boolean> = withContext(Dispatchers.IO) {
        val cleanCode = code.trim()
        if (cleanCode.isEmpty()) {
            return@withContext AppResult.Error("Quick Connect code cannot be empty")
        }
        runSdkCall("Failed to authorize Quick Connect code") {
            val parsedUserId = userId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
            apiClient.authenticationApi
                .authorizeQuickConnect(code = cleanCode, userId = parsedUserId)
                .content
        }
    }

    /**
     * Registers full remote-control session capabilities immediately after auth/connect so
     * Jellyfin server and remote controllers can send Playstate, DisplayMessage, and
     * GeneralCommand events over WebSocket (Edge Case #10).
     */
    suspend fun reportSessionCapabilities(
        deviceProfile: DeviceProfile? = null,
        apiClient: ApiClient = activeApiClient,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (apiClient.baseUrl.isNullOrBlank() || apiClient.accessToken.isNullOrBlank()) {
            return@withContext AppResult.Error("No active authenticated Jellyfin session")
        }
        runSdkCall("Failed to report session capabilities") {
            val capabilities = ClientCapabilitiesDto(
                playableMediaTypes = listOf(
                    JellyfinMediaType.VIDEO,
                    JellyfinMediaType.AUDIO,
                    JellyfinMediaType.PHOTO,
                ),
                supportedCommands = SUPPORTED_REMOTE_COMMANDS,
                supportsMediaControl = true,
                supportsPersistentIdentifier = true,
                deviceProfile = deviceProfile,
            )
            apiClient.sessionApi.postFullCapabilities(data = capabilities)
            Unit
        }
    }

    private suspend inline fun <T> runSdkCall(
        defaultMessage: String,
        crossinline block: suspend () -> T,
    ): AppResult<T> = try {
        AppResult.Success(block())
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: InvalidStatusException) {
        Timber.w(e, "Jellyfin HTTP %d error", e.status)
        AppResult.Error(
            message = e.toFriendlyNetworkMessage(defaultMessage),
            cause = e,
            errorCode = e.status,
            isNetworkError = e.status >= 500,
        )
    } catch (e: TimeoutException) {
        Timber.w(e, "Jellyfin request timeout")
        AppResult.Error(
            message = "Server timed out while responding",
            cause = e,
            isNetworkError = true,
        )
    } catch (e: SecureConnectionException) {
        Timber.w(e, "Jellyfin TLS/SSL connection failure")
        AppResult.Error(
            message = "Secure HTTPS connection failed (check SSL certificate)",
            cause = e,
            isNetworkError = true,
        )
    } catch (e: ApiClientException) {
        Timber.w(e, "Jellyfin API client error")
        AppResult.Error(
            message = e.toFriendlyNetworkMessage(defaultMessage),
            cause = e,
            isNetworkError = true,
        )
    } catch (t: Throwable) {
        Timber.w(t, "Unexpected Jellyfin client error")
        AppResult.Error(
            message = t.toFriendlyNetworkMessage(defaultMessage),
            cause = t,
            isNetworkError = t is IOException,
        )
    }

    companion object {
        const val SERVER_PROBE_TIMEOUT_MS = 6_000L
        const val QUICK_CONNECT_POLL_INTERVAL_MS = 5_000L
        const val DEFAULT_DISCOVERY_TIMEOUT_MS = 5_000
        const val DEFAULT_DISCOVERY_MAX_SERVERS = 25
        private const val MAX_QUICK_CONNECT_POLL_ERRORS = 4
        private const val ANDROID_16_API_LEVEL = 36
        const val PERMISSION_ACCESS_LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

        val SUPPORTED_REMOTE_COMMANDS: List<GeneralCommandType> = listOf(
            GeneralCommandType.DISPLAY_MESSAGE,
            GeneralCommandType.SEND_STRING,
            GeneralCommandType.DISPLAY_CONTENT,
            GeneralCommandType.MOVE_UP,
            GeneralCommandType.MOVE_DOWN,
            GeneralCommandType.MOVE_LEFT,
            GeneralCommandType.MOVE_RIGHT,
            GeneralCommandType.SELECT,
            GeneralCommandType.BACK,
            GeneralCommandType.GO_HOME,
            GeneralCommandType.GO_TO_SETTINGS,
            GeneralCommandType.GO_TO_SEARCH,
            GeneralCommandType.VOLUME_UP,
            GeneralCommandType.VOLUME_DOWN,
            GeneralCommandType.MUTE,
            GeneralCommandType.UNMUTE,
            GeneralCommandType.TOGGLE_MUTE,
            GeneralCommandType.SET_VOLUME,
            GeneralCommandType.SET_AUDIO_STREAM_INDEX,
            GeneralCommandType.SET_SUBTITLE_STREAM_INDEX,
            GeneralCommandType.SET_REPEAT_MODE,
            GeneralCommandType.SET_SHUFFLE_QUEUE,
            GeneralCommandType.PLAY,
            GeneralCommandType.PLAY_NEXT,
            GeneralCommandType.PLAY_STATE,
            GeneralCommandType.TOGGLE_OSD,
            GeneralCommandType.TOGGLE_STATS,
        )
    }
}

fun UserDto.toUserAccount(
    baseUrl: String?,
    fallbackServerId: String? = null,
    hasSavedCredentials: Boolean = false,
): UserAccount {
    val userIdStr = id.toString()
    val avatar = if (!primaryImageTag.isNullOrBlank()) {
        JellyfinImageUrlBuilder.buildUserAvatarUrl(
            baseUrl = baseUrl,
            userId = userIdStr,
            tag = primaryImageTag,
        )
    } else {
        null
    }

    return UserAccount(
        id = userIdStr,
        serverId = serverId ?: fallbackServerId.orEmpty(),
        name = name ?: "Jellyfin User",
        avatarUrl = avatar,
        isAdmin = policy?.isAdministrator == true,
        canDeleteMedia = policy?.enableContentDeletion == true,
        hasLiveTvAccess = policy?.enableLiveTvAccess == true,
        hasSavedCredentials = hasSavedCredentials,
        serverAudioLanguage = configuration?.audioLanguagePreference,
        serverSubtitleLanguage = configuration?.subtitleLanguagePreference,
        serverSubtitleMode = configuration?.subtitleMode.toSubtitleSelectionMode(),
    )
}

private fun SubtitlePlaybackMode?.toSubtitleSelectionMode(): SubtitleSelectionMode =
    when (this) {
        SubtitlePlaybackMode.ALWAYS -> SubtitleSelectionMode.ALWAYS
        SubtitlePlaybackMode.ONLY_FORCED -> SubtitleSelectionMode.ONLY_FORCED
        SubtitlePlaybackMode.NONE -> SubtitleSelectionMode.NONE
        SubtitlePlaybackMode.SMART -> SubtitleSelectionMode.SMART
        SubtitlePlaybackMode.DEFAULT, null -> SubtitleSelectionMode.DEFAULT
    }

private fun RecommendedServerIssue.toHumanMessage(): String =
    when (this) {
        is RecommendedServerIssue.ServerUnreachable -> "Server unreachable"
        is RecommendedServerIssue.SecureConnectionFailed -> "HTTPS certificate or TLS handshake failed"
        is RecommendedServerIssue.InvalidProductName -> "Server is not a Jellyfin instance"
        is RecommendedServerIssue.MissingSystemInfo -> "Server did not return system information"
        is RecommendedServerIssue.MissingVersion -> "Server version information missing"
        is RecommendedServerIssue.OutdatedServerVersion -> "Jellyfin server version is outdated"
        is RecommendedServerIssue.UnsupportedServerVersion -> "Jellyfin server version is unsupported"
        is RecommendedServerIssue.SlowResponse -> "Server responded slowly"
        else -> toString()
    }

private fun Throwable.toFriendlyNetworkMessage(fallback: String): String =
    when (this) {
        is InvalidStatusException -> when (status) {
            401 -> "Invalid username, password, or expired session"
            403 -> "Access denied by Jellyfin server"
            404 -> "Requested Jellyfin endpoint was not found"
            else -> "Jellyfin server returned HTTP $status"
        }

        else -> message?.takeIf { it.isNotBlank() } ?: fallback
    }
