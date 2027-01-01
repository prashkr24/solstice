package app.solstice.jellyfin.core.network.jellyfin

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.jellyfin.sdk.api.client.ApiClient
import org.jellyfin.sdk.api.sockets.SocketApiState
import org.jellyfin.sdk.api.sockets.subscribe
import org.jellyfin.sdk.model.api.GeneralCommandMessage
import org.jellyfin.sdk.model.api.GeneralCommandType
import org.jellyfin.sdk.model.api.PlayCommand
import org.jellyfin.sdk.model.api.PlayMessage
import org.jellyfin.sdk.model.api.PlaystateCommand
import org.jellyfin.sdk.model.api.PlaystateMessage
import org.jellyfin.sdk.model.api.UserUpdatedMessage
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

enum class WebSocketConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

enum class RemotePlaystateAction {
    STOP,
    PAUSE,
    UNPAUSE,
    NEXT_TRACK,
    PREVIOUS_TRACK,
    SEEK,
    REWIND,
    FAST_FORWARD,
    PLAY_PAUSE,
}

enum class RemotePlayAction {
    PLAY_NOW,
    PLAY_NEXT,
    PLAY_LAST,
    PLAY_INSTANT_MIX,
    PLAY_SHUFFLE,
}

/**
 * Typed remote-control and server push events emitted by the Jellyfin session WebSocket
 * (Domain 6, Domain 14, and Edge Case #10).
 */
sealed interface RemoteSessionCommand {
    data class Playstate(
        val action: RemotePlaystateAction,
        val seekPositionMs: Long? = null,
        val controllingUserId: String? = null,
    ) : RemoteSessionCommand

    data class PlayMedia(
        val itemIds: List<String>,
        val action: RemotePlayAction,
        val startPositionMs: Long? = null,
        val audioStreamIndex: Int? = null,
        val subtitleStreamIndex: Int? = null,
        val mediaSourceId: String? = null,
        val startIndex: Int? = null,
        val controllingUserId: String? = null,
    ) : RemoteSessionCommand

    data class DisplayMessage(
        val header: String?,
        val text: String,
        val timeoutMs: Long?,
    ) : RemoteSessionCommand

    data class SendString(
        val value: String,
    ) : RemoteSessionCommand

    data class GeneralAction(
        val commandName: String,
        val arguments: Map<String, String> = emptyMap(),
        val controllingUserId: String? = null,
    ) : RemoteSessionCommand

    data class UserProfileUpdated(
        val userId: String,
    ) : RemoteSessionCommand
}

/**
 * Manages the active Jellyfin WebSocket listener for remote playback control,
 * admin broadcast messages, and live user profile updates (Edge Case #10).
 */
@Singleton
class JellyfinWebSocketManager @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _connectionState = MutableStateFlow(WebSocketConnectionState.DISCONNECTED)
    val connectionState: StateFlow<WebSocketConnectionState> = _connectionState.asStateFlow()

    private val _remoteCommands = MutableSharedFlow<RemoteSessionCommand>(
        replay = 0,
        extraBufferCapacity = 32,
    )
    val remoteCommands: SharedFlow<RemoteSessionCommand> = _remoteCommands.asSharedFlow()

    @Volatile
    private var activeJobs: List<Job> = emptyList()

    /**
     * Connects to the WebSocket for [apiClient], cleanly cancelling any previous session listeners.
     * Should be invoked after authentication and session capability registration.
     */
    @Synchronized
    fun connect(apiClient: ApiClient) {
        disconnectInternal()

        if (apiClient.baseUrl.isNullOrBlank() || apiClient.accessToken.isNullOrBlank()) {
            Timber.d("Skipping WebSocket connect: ApiClient missing baseUrl or accessToken")
            return
        }

        val socket = apiClient.webSocket
        val jobs = mutableListOf<Job>()

        jobs += scope.launch {
            socket.state
                .catch { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "WebSocket state flow error")
                    _connectionState.value = WebSocketConnectionState.DISCONNECTED
                }
                .collect { state ->
                    _connectionState.value = when (state) {
                        is SocketApiState.Connected -> WebSocketConnectionState.CONNECTED
                        is SocketApiState.Connecting -> WebSocketConnectionState.CONNECTING
                        is SocketApiState.Disconnected -> WebSocketConnectionState.DISCONNECTED
                    }
                }
        }

        jobs += scope.launch {
            socket.subscribe<PlaystateMessage>()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "WebSocket PlaystateMessage listener error")
                }
                .collect { message ->
                    val data = message.data ?: return@collect
                    val action = data.command.toRemotePlaystateAction()
                    val seekMs = data.seekPositionTicks?.div(TICKS_PER_MS)
                    _remoteCommands.tryEmit(
                        RemoteSessionCommand.Playstate(
                            action = action,
                            seekPositionMs = seekMs,
                            controllingUserId = data.controllingUserId,
                        ),
                    )
                }
        }

        jobs += scope.launch {
            socket.subscribe<PlayMessage>()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "WebSocket PlayMessage listener error")
                }
                .collect { message ->
                    val data = message.data ?: return@collect
                    val itemIds = data.itemIds?.map { it.toString() }.orEmpty()
                    if (itemIds.isEmpty()) return@collect
                    _remoteCommands.tryEmit(
                        RemoteSessionCommand.PlayMedia(
                            itemIds = itemIds,
                            action = data.playCommand.toRemotePlayAction(),
                            startPositionMs = data.startPositionTicks?.div(TICKS_PER_MS),
                            audioStreamIndex = data.audioStreamIndex,
                            subtitleStreamIndex = data.subtitleStreamIndex,
                            mediaSourceId = data.mediaSourceId,
                            startIndex = data.startIndex,
                            controllingUserId = data.controllingUserId?.toString(),
                        ),
                    )
                }
        }

        jobs += scope.launch {
            socket.subscribe<GeneralCommandMessage>()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "WebSocket GeneralCommandMessage listener error")
                }
                .collect { message ->
                    val data = message.data ?: return@collect
                    val args = data.arguments
                        .mapNotNull { (key, value) -> value?.let { key to it } }
                        .toMap()

                    val command = when (data.name) {
                        GeneralCommandType.DISPLAY_MESSAGE -> {
                            val text = args["Text"] ?: args["text"] ?: ""
                            if (text.isBlank()) return@collect
                            RemoteSessionCommand.DisplayMessage(
                                header = args["Header"] ?: args["header"],
                                text = text,
                                timeoutMs = (args["TimeoutMs"] ?: args["timeoutMs"])?.toLongOrNull(),
                            )
                        }

                        GeneralCommandType.SEND_STRING -> {
                            val value = args["String"] ?: args["string"] ?: ""
                            RemoteSessionCommand.SendString(value = value)
                        }

                        else -> RemoteSessionCommand.GeneralAction(
                            commandName = data.name.serialName,
                            arguments = args,
                            controllingUserId = data.controllingUserId.toString(),
                        )
                    }
                    _remoteCommands.tryEmit(command)
                }
        }

        jobs += scope.launch {
            socket.subscribe<UserUpdatedMessage>()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Timber.w(error, "WebSocket UserUpdatedMessage listener error")
                }
                .collect { message ->
                    val userId = message.data?.id?.toString() ?: return@collect
                    _remoteCommands.tryEmit(RemoteSessionCommand.UserProfileUpdated(userId = userId))
                }
        }

        activeJobs = jobs
    }

    @Synchronized
    fun disconnect() {
        disconnectInternal()
    }

    private fun disconnectInternal() {
        activeJobs.forEach { it.cancel() }
        activeJobs = emptyList()
        _connectionState.value = WebSocketConnectionState.DISCONNECTED
    }

    private fun PlaystateCommand.toRemotePlaystateAction(): RemotePlaystateAction =
        when (this) {
            PlaystateCommand.STOP -> RemotePlaystateAction.STOP
            PlaystateCommand.PAUSE -> RemotePlaystateAction.PAUSE
            PlaystateCommand.UNPAUSE -> RemotePlaystateAction.UNPAUSE
            PlaystateCommand.NEXT_TRACK -> RemotePlaystateAction.NEXT_TRACK
            PlaystateCommand.PREVIOUS_TRACK -> RemotePlaystateAction.PREVIOUS_TRACK
            PlaystateCommand.SEEK -> RemotePlaystateAction.SEEK
            PlaystateCommand.REWIND -> RemotePlaystateAction.REWIND
            PlaystateCommand.FAST_FORWARD -> RemotePlaystateAction.FAST_FORWARD
            PlaystateCommand.PLAY_PAUSE -> RemotePlaystateAction.PLAY_PAUSE
        }

    private fun PlayCommand.toRemotePlayAction(): RemotePlayAction =
        when (this) {
            PlayCommand.PLAY_NOW -> RemotePlayAction.PLAY_NOW
            PlayCommand.PLAY_NEXT -> RemotePlayAction.PLAY_NEXT
            PlayCommand.PLAY_LAST -> RemotePlayAction.PLAY_LAST
            PlayCommand.PLAY_INSTANT_MIX -> RemotePlayAction.PLAY_INSTANT_MIX
            PlayCommand.PLAY_SHUFFLE -> RemotePlayAction.PLAY_SHUFFLE
        }

    companion object {
        private const val TICKS_PER_MS = 10_000L
    }
}
