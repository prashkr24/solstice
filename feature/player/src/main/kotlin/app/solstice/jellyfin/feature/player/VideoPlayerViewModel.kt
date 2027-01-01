package app.solstice.jellyfin.feature.player

import android.content.Intent
import android.view.Window
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import app.solstice.jellyfin.core.model.ActiveSkipSegment
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.ExternalPlayerApp
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.NextUpState
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackState
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.SubtitleSearchResult
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.core.model.VideoContentScale
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.core.player.ExternalPlayerLaunchRequest
import app.solstice.jellyfin.core.player.ExternalPlayerLauncher
import app.solstice.jellyfin.core.player.PlaybackEngine
import app.solstice.jellyfin.core.player.SubtitleStyleMapper
import app.solstice.jellyfin.core.player.TrickplayTileLoader
import app.solstice.jellyfin.core.player.TrickplayTileSpec
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PlayerDrawerType {
    TRACKS,
    SUBTITLE_SEARCH,
    SPEED_AND_SCALE,
    CHAPTERS,
    FILTERS,
    VERSIONS_AND_QUALITY,
    EXTERNAL_PLAYER,
}

data class VideoPlayerUiState(
    val playbackState: PlaybackState = PlaybackState(),
    val playbackStats: PlaybackStats = PlaybackStats(),
    val activeSkipSegment: ActiveSkipSegment? = null,
    val nextUpState: NextUpState? = null,
    val showStatsForNerds: Boolean = false,
    val preferences: AppPreferences = AppPreferences(),
    val activeDrawer: PlayerDrawerType? = null,
    val scrubPositionMs: Long? = null,
    val trickplayPreview: TrickplayTileSpec? = null,
    val installedExternalPlayers: List<ExternalPlayerApp> = emptyList(),
    val subtitleSearchLanguage: String = "eng",
    val subtitleSearchResults: List<SubtitleSearchResult> = emptyList(),
    val isSearchingSubtitles: Boolean = false,
    val isDownloadingSubtitle: Boolean = false,
    val toastMessage: String? = null,
    val isLoadingItem: Boolean = false,
    val loadError: String? = null,
) {
    val effectivePositionMs: Long
        get() = scrubPositionMs ?: playbackState.positionMs
}

@UnstableApi
@HiltViewModel
class VideoPlayerViewModel @Inject constructor(
    private val playbackEngine: PlaybackEngine,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val playbackRepository: PlaybackRepository,
    private val settingsRepository: SettingsRepository,
    private val externalPlayerLauncher: ExternalPlayerLauncher,
    private val trickplayTileLoader: TrickplayTileLoader,
    val subtitleStyleMapper: SubtitleStyleMapper,
) : ViewModel() {

    private data class OverlayLocalState(
        val activeDrawer: PlayerDrawerType? = null,
        val scrubPositionMs: Long? = null,
        val trickplayPreview: TrickplayTileSpec? = null,
        val installedExternalPlayers: List<ExternalPlayerApp> = emptyList(),
        val subtitleSearchLanguage: String = "eng",
        val subtitleSearchResults: List<SubtitleSearchResult> = emptyList(),
        val isSearchingSubtitles: Boolean = false,
        val isDownloadingSubtitle: Boolean = false,
        val toastMessage: String? = null,
        val isLoadingItem: Boolean = false,
        val loadError: String? = null,
    )

    private val localState = MutableStateFlow(OverlayLocalState())
    private var loadedSessionKey: String? = null
    private var toastClearJob: Job? = null
    private var trickplayJob: Job? = null

    val externalPlayerRequests: SharedFlow<ExternalPlayerLaunchRequest> =
        playbackEngine.externalPlayerRequests

    val uiState: StateFlow<VideoPlayerUiState> = combine(
        combine(
            playbackEngine.playbackState,
            playbackEngine.playbackStats,
            playbackEngine.activeSkipSegment,
            playbackEngine.nextUpState,
            playbackEngine.showStatsForNerds,
        ) { state, stats, skip, nextUp, showStats ->
            EngineSnapshot(state, stats, skip, nextUp, showStats)
        },
        settingsRepository.preferences,
        localState,
    ) { engine, prefs, local ->
        VideoPlayerUiState(
            playbackState = engine.state,
            playbackStats = engine.stats,
            activeSkipSegment = engine.skip,
            nextUpState = engine.nextUp,
            showStatsForNerds = engine.showStats,
            preferences = prefs,
            activeDrawer = local.activeDrawer,
            scrubPositionMs = local.scrubPositionMs,
            trickplayPreview = local.trickplayPreview,
            installedExternalPlayers = local.installedExternalPlayers,
            subtitleSearchLanguage = local.subtitleSearchLanguage,
            subtitleSearchResults = local.subtitleSearchResults,
            isSearchingSubtitles = local.isSearchingSubtitles,
            isDownloadingSubtitle = local.isDownloadingSubtitle,
            toastMessage = local.toastMessage,
            isLoadingItem = local.isLoadingItem,
            loadError = local.loadError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = VideoPlayerUiState(),
    )

    private data class EngineSnapshot(
        val state: PlaybackState,
        val stats: PlaybackStats,
        val skip: ActiveSkipSegment?,
        val nextUp: NextUpState?,
        val showStats: Boolean,
    )

    init {
        viewModelScope.launch {
            playbackEngine.toastEvents.collect { event ->
                showToast(event.message)
            }
        }
        viewModelScope.launch {
            val players = runCatching { externalPlayerLauncher.discoverInstalledPlayers() }
                .getOrDefault(emptyList())
            localState.update { it.copy(installedExternalPlayers = players) }
        }
    }

    fun startPlaybackIfNeeded(
        itemId: String,
        startPositionMs: Long? = null,
        mediaSourceId: String? = null,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        shuffle: Boolean = false,
        queueIds: List<String> = emptyList(),
        forceTranscode: Boolean = false,
        engineOverride: PlaybackEngineType? = null,
    ) {
        val key = "$itemId|$mediaSourceId|$audioStreamIndex|$subtitleStreamIndex|$forceTranscode|$engineOverride|${queueIds.joinToString(",")}"
        if (loadedSessionKey == key && playbackEngine.playbackState.value.item?.id == itemId) {
            return
        }
        loadedSessionKey = key

        viewModelScope.launch {
            localState.update { it.copy(isLoadingItem = true, loadError = null) }
            val primaryResult = mediaDetailsRepository.getItemDetails(itemId)
            val primaryItem = when (primaryResult) {
                is AppResult.Success -> primaryResult.data.item
                is AppResult.Error -> {
                    localState.update {
                        it.copy(isLoadingItem = false, loadError = primaryResult.message)
                    }
                    return@launch
                }
            }

            if (queueIds.size > 1) {
                val loadedQueue = queueIds.mapNotNull { id ->
                    if (id == itemId) {
                        primaryItem
                    } else {
                        (mediaDetailsRepository.getItemDetails(id) as? AppResult.Success)?.data?.item
                    }
                }.ifEmpty { listOf(primaryItem) }

                val finalQueue = if (shuffle) loadedQueue.shuffled() else loadedQueue
                val startIdx = if (shuffle) 0 else finalQueue.indexOfFirst { it.id == itemId }.coerceAtLeast(0)
                playbackEngine.playQueue(
                    items = finalQueue,
                    startIndex = startIdx,
                    startPositionMs = startPositionMs,
                    engineOverride = engineOverride,
                )
            } else {
                playbackEngine.playItem(
                    item = primaryItem,
                    startPositionMs = startPositionMs,
                    mediaSourceId = mediaSourceId,
                    audioStreamIndex = audioStreamIndex,
                    subtitleStreamIndex = subtitleStreamIndex,
                    forceTranscode = forceTranscode,
                    engineOverride = engineOverride,
                )
            }

            localState.update { it.copy(isLoadingItem = false) }
        }
    }

    fun getPlayerForSurface(): Player? = playbackEngine.getPlayerForSurface()

    fun bindSubtitleView(subtitleView: SubtitleView) {
        playbackEngine.bindSubtitleView(subtitleView)
    }

    fun activeSubtitleStyle(): SubtitleStyleConfig {
        val state = uiState.value
        val isHdr = state.playbackState.item?.isHdr == true ||
            state.playbackStats.videoRangeType.name != "SDR"
        return subtitleStyleMapper.resolveActiveStyle(
            sdrStyle = state.preferences.subtitleStyle,
            hdrStyle = state.preferences.hdrSubtitleStyle,
            isHdrContent = isHdr,
        )
    }

    fun togglePlayPause() = playbackEngine.togglePlayPause()
    fun play() = playbackEngine.play()
    fun pause() = playbackEngine.pause()
    fun seekTo(positionMs: Long) = playbackEngine.seekTo(positionMs)
    fun seekRelative(deltaMs: Long) = playbackEngine.seekRelative(deltaMs)
    fun skipForward() = playbackEngine.skipForward()
    fun skipBack() = playbackEngine.skipBack()
    fun setPlaybackSpeed(speed: Float) = playbackEngine.setPlaybackSpeed(speed)
    fun setContentScale(scale: VideoContentScale) = playbackEngine.setContentScale(scale)
    fun selectAudioTrack(index: Int) = playbackEngine.selectAudioTrack(index)
    fun selectSubtitleTrack(index: Int?) = playbackEngine.selectSubtitleTrack(index)
    fun adjustSubtitleDelayBy(deltaMs: Long) {
        val current = playbackEngine.playbackState.value.trackSelection.subtitleDelayMs
        playbackEngine.setSubtitleDelayMs(current + deltaMs)
    }
    fun resetSubtitleDelay() = playbackEngine.setSubtitleDelayMs(0L)
    fun selectMediaSource(sourceId: String) = playbackEngine.selectMediaSource(sourceId)
    fun setMaxBitrate(bitrateBps: Long) = playbackEngine.setMaxBitrate(bitrateBps)
    fun setVideoFilters(filter: VideoFilterConfig) = playbackEngine.setVideoFilters(filter)
    fun skipCurrentSegment() = playbackEngine.skipCurrentSegment()
    fun dismissCurrentSegment() = playbackEngine.dismissCurrentSegment()
    fun playNext() = playbackEngine.playNext()
    fun playPrevious() = playbackEngine.playPrevious()
    fun cancelNextUp() = playbackEngine.cancelNextUp()
    fun triggerNextUpNow() = playbackEngine.triggerNextUpNow()
    fun recordUserInteraction() = playbackEngine.recordUserInteraction()
    fun toggleStatsForNerds(visible: Boolean? = null) = playbackEngine.toggleStatsForNerds(visible)
    fun applyRefreshRate(window: Window) = playbackEngine.applyRefreshRate(window)
    fun restoreRefreshRate(window: Window) = playbackEngine.restoreRefreshRate(window)
    fun onExternalPlayerResult(resultCode: Int, data: Intent?) =
        playbackEngine.onExternalPlayerResult(resultCode, data)

    fun launchWithExternalPlayer(componentIdentifier: String) {
        val current = playbackEngine.playbackState.value
        val item = current.item ?: return
        val pos = current.positionMs
        closeDrawer()
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(playback = prefs.playback.copy(externalPlayerComponent = componentIdentifier))
            }
            playbackEngine.playItem(
                item = item,
                startPositionMs = pos,
                mediaSourceId = current.streamChoice?.mediaSource?.id,
                audioStreamIndex = current.trackSelection.audioStreamIndex,
                subtitleStreamIndex = current.trackSelection.subtitleStreamIndex,
                engineOverride = PlaybackEngineType.EXTERNAL_PLAYER,
            )
        }
    }

    fun openDrawer(type: PlayerDrawerType) {
        recordUserInteraction()
        localState.update { it.copy(activeDrawer = type) }
        if (type == PlayerDrawerType.SUBTITLE_SEARCH && localState.value.subtitleSearchResults.isEmpty()) {
            searchRemoteSubtitles(localState.value.subtitleSearchLanguage)
        }
    }

    fun closeDrawer() {
        localState.update { it.copy(activeDrawer = null) }
    }

    fun onScrubPreview(positionMs: Long) {
        recordUserInteraction()
        val state = playbackEngine.playbackState.value
        val clamped = if (state.durationMs > 0L) positionMs.coerceIn(0L, state.durationMs) else positionMs.coerceAtLeast(0L)
        localState.update { it.copy(scrubPositionMs = clamped) }

        val item = state.item
        val trickplay = item?.trickplay
        if (item != null && trickplay != null) {
            trickplayJob?.cancel()
            trickplayJob = viewModelScope.launch {
                val spec = trickplayTileLoader.resolveTileForPosition(item.id, trickplay, clamped)
                localState.update { it.copy(trickplayPreview = spec) }
            }
        }
    }

    fun onAcceleratedDpadSeek(forward: Boolean, holdDurationMs: Long) {
        val state = playbackEngine.playbackState.value
        val basePos = localState.value.scrubPositionMs ?: state.positionMs
        val step = trickplayTileLoader.calculateAcceleratedSeek(
            currentPositionMs = basePos,
            mediaDurationMs = state.durationMs,
            holdDurationMs = holdDurationMs,
            forward = forward,
            baseStepMs = if (forward) uiState.value.preferences.playback.skipForwardMs else uiState.value.preferences.playback.skipBackMs,
            seekBarSteps = uiState.value.preferences.playback.seekBarSteps,
        )
        onScrubPreview(step.targetPositionMs)
    }

    fun commitScrub() {
        val pending = localState.value.scrubPositionMs ?: return
        localState.update { it.copy(scrubPositionMs = null, trickplayPreview = null) }
        seekTo(pending)
    }

    fun cancelScrub() {
        localState.update { it.copy(scrubPositionMs = null, trickplayPreview = null) }
    }

    fun searchRemoteSubtitles(languageCode: String) {
        val itemId = playbackEngine.playbackState.value.item?.id ?: return
        localState.update {
            it.copy(
                subtitleSearchLanguage = languageCode,
                isSearchingSubtitles = true,
            )
        }
        viewModelScope.launch {
            when (val res = playbackRepository.searchRemoteSubtitles(itemId, languageCode)) {
                is AppResult.Success -> localState.update {
                    it.copy(isSearchingSubtitles = false, subtitleSearchResults = res.data)
                }
                is AppResult.Error -> {
                    localState.update { it.copy(isSearchingSubtitles = false) }
                    showToast(res.message)
                }
            }
        }
    }

    fun downloadRemoteSubtitle(result: SubtitleSearchResult) {
        val itemId = playbackEngine.playbackState.value.item?.id ?: return
        localState.update { it.copy(isDownloadingSubtitle = true) }
        viewModelScope.launch {
            when (val res = playbackRepository.downloadRemoteSubtitle(itemId, result.id)) {
                is AppResult.Success -> {
                    localState.update { it.copy(isDownloadingSubtitle = false) }
                    showToast("Downloaded subtitle: ${result.name}")
                    val current = playbackEngine.playbackState.value
                    playbackEngine.playItem(
                        item = res.data,
                        startPositionMs = current.positionMs,
                        mediaSourceId = current.streamChoice?.mediaSource?.id,
                    )
                    closeDrawer()
                }
                is AppResult.Error -> {
                    localState.update { it.copy(isDownloadingSubtitle = false) }
                    showToast(res.message)
                }
            }
        }
    }

    fun stopPlayback() {
        playbackEngine.stop()
    }

    private fun showToast(message: String) {
        toastClearJob?.cancel()
        localState.update { it.copy(toastMessage = message) }
        toastClearJob = viewModelScope.launch {
            delay(3_200L)
            localState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        playbackEngine.stop()
    }
}
