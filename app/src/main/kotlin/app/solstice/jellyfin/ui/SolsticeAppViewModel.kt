package app.solstice.jellyfin.ui

import androidx.annotation.OptIn
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppRoute
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.core.network.jellyfin.JellyfinWebSocketManager
import app.solstice.jellyfin.core.network.jellyfin.RemoteSessionCommand
import app.solstice.jellyfin.core.player.PlaybackEngine
import app.solstice.jellyfin.core.player.SolsticeMusicController
import app.solstice.jellyfin.system.MediaSessionPlayerBridge
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SolsticeAppUiState(
    val sessionState: SessionState = SessionState.Restoring,
    val preferences: AppPreferences = AppPreferences(),
    val libraries: List<LibraryInfo> = emptyList(),
    val seerrEnabled: Boolean = false,
    val isNowPlayingVisible: Boolean = false,
    val remoteToastMessage: String? = null,
)

@HiltViewModel
@OptIn(UnstableApi::class)
class SolsticeAppViewModel @Inject constructor(
    authRepository: AuthRepository,
    homeRepository: HomeRepository,
    settingsRepository: SettingsRepository,
    seerrRepository: SeerrRepository,
    private val webSocketManager: JellyfinWebSocketManager,
    private val playbackEngine: PlaybackEngine,
    private val musicController: SolsticeMusicController,
    private val playerBridge: MediaSessionPlayerBridge,
) : ViewModel() {

    private val _remoteToast = MutableStateFlow<String?>(null)
    private val _remoteNavigation = MutableSharedFlow<AppRoute>(extraBufferCapacity = 8)
    val remoteNavigation: SharedFlow<AppRoute> = _remoteNavigation.asSharedFlow()

    val uiState: StateFlow<SolsticeAppUiState> = combine(
        authRepository.sessionState,
        settingsRepository.preferences,
        homeRepository.observeLibraries(),
        seerrRepository.config,
        combine(musicController.isNowPlayingVisible, _remoteToast) { nowPlaying, toast ->
            nowPlaying to toast
        },
    ) { session, prefs, libraries, seerrConfig, (nowPlayingVisible, toast) ->
        SolsticeAppUiState(
            sessionState = session,
            preferences = prefs,
            libraries = libraries,
            seerrEnabled = seerrConfig.enabled || prefs.seerr.enabled || prefs.demoModeEnabled,
            isNowPlayingVisible = nowPlayingVisible,
            remoteToastMessage = toast,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SolsticeAppUiState(),
    )

    init {
        observeRemoteWebSocketEvents()
        observeActivePlayersForMediaSession()
    }

    private fun observeActivePlayersForMediaSession() {
        viewModelScope.launch {
            combine(
                playbackEngine.playbackState,
                musicController.musicState,
            ) { video, music ->
                Pair(video.item != null, music.isActive)
            }.collect { (isVideoActive, isMusicActive) ->
                if (isVideoActive) {
                    playbackEngine.getPlayerForSurface()?.let { playerBridge.attachPlayer(it) }
                } else if (isMusicActive) {
                    playerBridge.attachPlayer(musicController.getPlayer())
                }
            }
        }
    }

    fun dismissRemoteToast() {
        _remoteToast.value = null
    }

    private fun observeRemoteWebSocketEvents() {
        viewModelScope.launch {
            webSocketManager.remoteCommands.collect { command ->
                when (command) {
                    is RemoteSessionCommand.DisplayMessage -> {
                        val formatted = listOfNotNull(
                            command.header?.takeIf { it.isNotBlank() },
                            command.text.takeIf { it.isNotBlank() },
                        ).joinToString(" · ")
                        if (formatted.isNotBlank()) {
                            _remoteToast.value = formatted
                            val timeout = (command.timeoutMs ?: 5_000L).coerceIn(2_000L, 15_000L)
                            launch {
                                delay(timeout)
                                if (_remoteToast.value == formatted) {
                                    _remoteToast.value = null
                                }
                            }
                        }
                    }

                    is RemoteSessionCommand.PlayMedia -> {
                        val firstId = command.itemIds.firstOrNull() ?: return@collect
                        _remoteNavigation.tryEmit(
                            AppRoute.Player(
                                itemId = firstId,
                                startPositionMs = command.startPositionMs,
                                mediaSourceId = command.mediaSourceId,
                                audioStreamIndex = command.audioStreamIndex,
                                subtitleStreamIndex = command.subtitleStreamIndex,
                                queueIds = command.itemIds,
                            ),
                        )
                    }

                    is RemoteSessionCommand.GeneralAction -> {
                        when (command.commandName) {
                            "GoHome" -> _remoteNavigation.tryEmit(AppRoute.Home)
                            "GoToSettings" -> _remoteNavigation.tryEmit(AppRoute.Settings())
                            "GoToSearch" -> _remoteNavigation.tryEmit(AppRoute.Search())
                            "Guide" -> _remoteNavigation.tryEmit(AppRoute.LiveTvGuide())
                        }
                    }

                    else -> Unit
                }
            }
        }
    }
}
