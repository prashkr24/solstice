package app.solstice.jellyfin.core.player

import android.content.Intent
import android.view.Window
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import app.solstice.jellyfin.core.model.ActiveSkipSegment
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.NextUpState
import app.solstice.jellyfin.core.model.PlayMethod
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackState
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.VideoContentScale
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.core.network.http.CoilNetworkBridge
import app.solstice.jellyfin.core.network.jellyfin.JellyfinWebSocketManager
import app.solstice.jellyfin.core.network.jellyfin.RemotePlaystateAction
import app.solstice.jellyfin.core.network.jellyfin.RemoteSessionCommand
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight user-facing event banner emitted during playback (e.g. "Skipped Intro",
 * "Fallback to ExoPlayer", or "Transcoding fallback").
 */
data class PlaybackToastEvent(
    val message: String,
    val timestampEpochMs: Long = System.currentTimeMillis(),
)

/**
 * Public video playback engine contract for Solstice TV & Phone UI layers (`:feature:player`, `:app`).
 */
@UnstableApi
interface PlaybackEngine {
    val playbackState: StateFlow<PlaybackState>
    val playbackStats: StateFlow<PlaybackStats>
    val activeSkipSegment: StateFlow<ActiveSkipSegment?>
    val nextUpState: StateFlow<NextUpState?>
    val showStatsForNerds: StateFlow<Boolean>
    val toastEvents: SharedFlow<PlaybackToastEvent>
    val externalPlayerRequests: SharedFlow<ExternalPlayerLaunchRequest>

    fun playItem(
        item: MediaItem,
        startPositionMs: Long? = null,
        mediaSourceId: String? = null,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        forceTranscode: Boolean = false,
        engineOverride: PlaybackEngineType? = null,
    )

    fun playQueue(
        items: List<MediaItem>,
        startIndex: Int = 0,
        startPositionMs: Long? = null,
        engineOverride: PlaybackEngineType? = null,
    )

    fun togglePlayPause()
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun seekRelative(deltaMs: Long)
    fun skipForward()
    fun skipBack()
    fun setPlaybackSpeed(speed: Float)
    fun setContentScale(scale: VideoContentScale)
    fun selectAudioTrack(streamIndex: Int)
    fun selectSubtitleTrack(streamIndex: Int?)
    fun setSubtitleDelayMs(delayMs: Long)
    fun selectMediaSource(mediaSourceId: String)
    fun setMaxBitrate(bitrateBps: Long)
    fun setVideoFilters(filter: VideoFilterConfig, persistToParent: Boolean = false)
    fun skipCurrentSegment()
    fun dismissCurrentSegment()
    fun playNext()
    fun playPrevious()
    fun cancelNextUp()
    fun triggerNextUpNow()
    fun recordUserInteraction()
    fun toggleStatsForNerds(visible: Boolean? = null)
    fun getPlayerForSurface(): Player?
    fun bindSubtitleView(subtitleView: SubtitleView)
    fun onExternalPlayerResult(resultCode: Int, data: Intent?)
    fun applyRefreshRate(window: Window)
    fun restoreRefreshRate(window: Window)
    fun stop()
    fun release()
}

/**
 * Production video playback controller orchestrating pluggable backends (Media3 ExoPlayer,
 * libmpv w/ fallback, External Players), 3-tier stream selection, MediaSegments auto/ask skipping,
 * Next Up countdown + Pass-Out Protection, Cinema Mode & multi-part queueing, Refresh Rate switching,
 * live GlEffect filters, Stats for Nerds telemetry, WebSocket Playstate control, and Jellyfin
 * start/10s-progress/pause/stop reporting.
 */
@Singleton
@UnstableApi
class SolsticePlaybackController @Inject constructor(
    private val playbackRepository: PlaybackRepository,
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val media3Backend: Media3PlaybackBackend,
    private val mpvBackend: MpvPlaybackBackend,
    private val externalPlayerLauncher: ExternalPlayerLauncher,
    private val streamChoiceResolver: StreamChoiceResolver,
    private val skipController: MediaSegmentSkipController,
    private val nextUpController: NextUpController,
    private val refreshRateController: RefreshRateController,
    private val subtitleStyleMapper: SubtitleStyleMapper,
    private val coilNetworkBridge: CoilNetworkBridge,
    private val webSocketManager: JellyfinWebSocketManager,
    @PlayerScope private val scope: CoroutineScope,
) : PlaybackEngine {

    private val _playbackState = MutableStateFlow(PlaybackState())
    override val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

    private val _playbackStats = MutableStateFlow(PlaybackStats())
    override val playbackStats: StateFlow<PlaybackStats> = _playbackStats.asStateFlow()

    private val _activeSkipSegment = MutableStateFlow<ActiveSkipSegment?>(null)
    override val activeSkipSegment: StateFlow<ActiveSkipSegment?> = _activeSkipSegment.asStateFlow()

    override val nextUpState: StateFlow<NextUpState?> = nextUpController.state

    private val _showStatsForNerds = MutableStateFlow(false)
    override val showStatsForNerds: StateFlow<Boolean> = _showStatsForNerds.asStateFlow()

    private val _toastEvents = MutableSharedFlow<PlaybackToastEvent>(extraBufferCapacity = 16)
    override val toastEvents: SharedFlow<PlaybackToastEvent> = _toastEvents.asSharedFlow()

    private val _externalPlayerRequests = MutableSharedFlow<ExternalPlayerLaunchRequest>(extraBufferCapacity = 4)
    override val externalPlayerRequests: SharedFlow<ExternalPlayerLaunchRequest> = _externalPlayerRequests.asSharedFlow()

    private var activeBackend: PlaybackBackend = media3Backend
    private var latestPreferences: AppPreferences = AppPreferences()
    private var latestUserAccount: UserAccount? = null
    private var currentDisplayModeSummary: String? = null
    private var currentMaxBitrateOverrideBps: Long? = null
    private var currentEngineOverride: PlaybackEngineType? = null
    private var pendingExternalRequest: ExternalPlayerLaunchRequest? = null
    private var nextEpisodeCandidate: MediaItem? = null
    private var cinemaIntroQueue: MutableList<MediaItem> = mutableListOf()
    private var pendingMainItemAfterIntros: MediaItem? = null
    private var hasRetriedWithTranscode: Boolean = false
    private var hasReportedStartForCurrent: Boolean = false
    private var lastReportedPositionMs: Long = 0L

    private var loadJob: Job? = null
    private var positionTickerJob: Job? = null
    private var progressReportJob: Job? = null
    private var nextUpCountdownJob: Job? = null
    private var subtitleDelayPersistJob: Job? = null

    private val backendListener = object : PlaybackBackendListener {
        override fun onPlaybackStateChanged(isPlaying: Boolean, isBuffering: Boolean, isEnded: Boolean) {
            val prevPlaying = _playbackState.value.isPlaying
            val posMs = activeBackend.getCurrentPositionMs()
            val durMs = activeBackend.getDurationMs().takeIf { it > 0L } ?: _playbackState.value.durationMs
            val bufMs = activeBackend.getBufferedPositionMs()

            _playbackState.update {
                it.copy(
                    isPlaying = isPlaying,
                    isBuffering = isBuffering,
                    isEnded = isEnded,
                    positionMs = posMs,
                    durationMs = durMs,
                    bufferedPositionMs = bufMs,
                )
            }

            if (isPlaying && !hasReportedStartForCurrent) {
                hasReportedStartForCurrent = true
                reportStartToServer(posMs)
            } else if (prevPlaying != isPlaying && hasReportedStartForCurrent && !isEnded) {
                reportProgressToServer(posMs, isPaused = !isPlaying)
            }

            if (isEnded) {
                handlePlaybackEnded()
            }
        }

        override fun onVideoSizeChanged(width: Int, height: Int, fps: Float?) {
            refreshStatsSnapshot()
        }

        override fun onTracksChanged(audioStreamIndex: Int?, subtitleStreamIndex: Int?) {
            refreshStatsSnapshot()
        }

        override fun onPlaybackError(message: String, cause: Throwable?, isFatal: Boolean) {
            Timber.e(cause, "Playback backend error: %s (fatal=%b)", message, isFatal)
            val current = _playbackState.value
            val currentItem = current.item
            val currentChoice = current.streamChoice

            // Automatic Direct Play / Direct Stream -> Transcode fallback once per item
            if (isFatal &&
                currentItem != null &&
                currentChoice != null &&
                currentChoice.playMethod != PlayMethod.TRANSCODE &&
                !hasRetriedWithTranscode
            ) {
                hasRetriedWithTranscode = true
                emitToast("Switching to server transcode…")
                launchItemInternal(
                    item = currentItem,
                    startPositionMs = current.positionMs,
                    mediaSourceId = currentChoice.mediaSource.id,
                    audioStreamIndex = current.trackSelection.audioStreamIndex,
                    subtitleStreamIndex = current.trackSelection.subtitleStreamIndex,
                    forceTranscode = true,
                    engineOverride = currentEngineOverride,
                    wasAutoPlayed = false,
                    allowCinemaIntros = false,
                )
                return
            }

            _playbackState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = message,
                )
            }
        }
    }

    init {
        media3Backend.setListener(backendListener)
        mpvBackend.setListener(backendListener)

        scope.launch {
            settingsRepository.preferences.collect { prefs ->
                latestPreferences = prefs
                _showStatsForNerds.value = prefs.playback.showDebugOverlay
                _playbackState.update { state ->
                    if (state.item == null) {
                        state.copy(contentScale = prefs.playback.globalContentScale)
                    } else {
                        state
                    }
                }
            }
        }

        scope.launch {
            authRepository.sessionState.collect { session ->
                latestUserAccount = when (session) {
                    is SessionState.Authenticated -> session.user
                    is SessionState.Locked -> session.user
                    else -> null
                }
            }
        }

        // Bridge Jellyfin WebSocket Playstate remote commands (Edge Case #10)
        scope.launch {
            webSocketManager.remoteCommands.collect { command ->
                if (command is RemoteSessionCommand.Playstate && _playbackState.value.item != null) {
                    handleRemotePlaystate(command)
                }
            }
        }
    }

    override fun playItem(
        item: MediaItem,
        startPositionMs: Long?,
        mediaSourceId: String?,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        forceTranscode: Boolean,
        engineOverride: PlaybackEngineType?,
    ) {
        recordUserInteraction()
        currentEngineOverride = engineOverride
        currentMaxBitrateOverrideBps = null
        cinemaIntroQueue.clear()
        pendingMainItemAfterIntros = null

        _playbackState.update {
            it.copy(
                queue = listOf(item),
                queueIndex = 0,
                errorMessage = null,
            )
        }

        launchItemInternal(
            item = item,
            startPositionMs = startPositionMs,
            mediaSourceId = mediaSourceId,
            audioStreamIndex = audioStreamIndex,
            subtitleStreamIndex = subtitleStreamIndex,
            forceTranscode = forceTranscode,
            engineOverride = engineOverride,
            wasAutoPlayed = false,
            allowCinemaIntros = true,
        )
    }

    override fun playQueue(
        items: List<MediaItem>,
        startIndex: Int,
        startPositionMs: Long?,
        engineOverride: PlaybackEngineType?,
    ) {
        if (items.isEmpty()) return
        recordUserInteraction()
        val safeIdx = startIndex.coerceIn(0, items.lastIndex)
        currentEngineOverride = engineOverride
        currentMaxBitrateOverrideBps = null
        cinemaIntroQueue.clear()
        pendingMainItemAfterIntros = null

        _playbackState.update {
            it.copy(
                queue = items,
                queueIndex = safeIdx,
                errorMessage = null,
            )
        }

        launchItemInternal(
            item = items[safeIdx],
            startPositionMs = startPositionMs,
            mediaSourceId = null,
            audioStreamIndex = null,
            subtitleStreamIndex = null,
            forceTranscode = false,
            engineOverride = engineOverride,
            wasAutoPlayed = false,
            allowCinemaIntros = safeIdx == 0,
        )
    }

    override fun togglePlayPause() {
        recordUserInteraction()
        if (activeBackend.isPlaying()) {
            pause()
        } else {
            play()
        }
    }

    override fun play() {
        recordUserInteraction()
        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.play()
        }
    }

    override fun pause() {
        recordUserInteraction()
        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.pause()
            val pos = activeBackend.getCurrentPositionMs()
            reportProgressToServer(pos, isPaused = true)
        }
    }

    override fun seekTo(positionMs: Long) {
        recordUserInteraction()
        scope.launch(Dispatchers.Main.immediate) {
            val dur = activeBackend.getDurationMs().takeIf { it > 0L } ?: _playbackState.value.durationMs
            val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
            activeBackend.seekTo(clamped)
            _playbackState.update { it.copy(positionMs = clamped) }
            reportProgressToServer(clamped, isPaused = !activeBackend.isPlaying())
        }
    }

    override fun seekRelative(deltaMs: Long) {
        val currentPos = activeBackend.getCurrentPositionMs()
            .takeIf { it > 0L } ?: _playbackState.value.positionMs
        seekTo(currentPos + deltaMs)
    }

    override fun skipForward() {
        seekRelative(latestPreferences.playback.skipForwardMs)
    }

    override fun skipBack() {
        seekRelative(-latestPreferences.playback.skipBackMs)
    }

    override fun setPlaybackSpeed(speed: Float) {
        recordUserInteraction()
        val clamped = speed.coerceIn(0.25f, 2.0f)
        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.setPlaybackSpeed(clamped)
            _playbackState.update { it.copy(playbackSpeed = clamped) }
        }
    }

    override fun setContentScale(scale: VideoContentScale) {
        recordUserInteraction()
        _playbackState.update { it.copy(contentScale = scale) }
    }

    override fun selectAudioTrack(streamIndex: Int) {
        recordUserInteraction()
        val current = _playbackState.value
        val item = current.item ?: return
        val choice = current.streamChoice ?: return
        val audioStream = choice.mediaSource.audioStreams.firstOrNull { it.index == streamIndex }

        scope.launch(Dispatchers.Main.immediate) {
            val updatedTrackSelection = current.trackSelection.copy(
                audioStreamIndex = streamIndex,
                audioSelectionSource = TrackSelectionSource.USER_MANUAL,
            )
            _playbackState.update { it.copy(trackSelection = updatedTrackSelection) }

            streamChoiceResolver.recordManualSelection(
                item = item,
                source = choice.mediaSource,
                audioStreamIndex = streamIndex,
                subtitleStreamIndex = updatedTrackSelection.subtitleStreamIndex,
                subtitlesEnabled = updatedTrackSelection.subtitlesEnabled,
                subtitleDelayMs = updatedTrackSelection.subtitleDelayMs,
            )

            if (choice.playMethod == PlayMethod.DIRECT_PLAY) {
                activeBackend.selectAudioTrack(streamIndex, audioStream?.language)
                reportProgressToServer(activeBackend.getCurrentPositionMs(), isPaused = !activeBackend.isPlaying())
            } else {
                // Transcoded streams require reloading the HLS playlist with the new audioStreamIndex
                launchItemInternal(
                    item = item,
                    startPositionMs = activeBackend.getCurrentPositionMs(),
                    mediaSourceId = choice.mediaSource.id,
                    audioStreamIndex = streamIndex,
                    subtitleStreamIndex = updatedTrackSelection.subtitleStreamIndex,
                    forceTranscode = choice.playMethod == PlayMethod.TRANSCODE,
                    engineOverride = currentEngineOverride,
                    wasAutoPlayed = false,
                    allowCinemaIntros = false,
                )
            }
        }
    }

    override fun selectSubtitleTrack(streamIndex: Int?) {
        recordUserInteraction()
        val current = _playbackState.value
        val item = current.item ?: return
        val choice = current.streamChoice ?: return
        val enabled = streamIndex != null
        val subStream = streamIndex?.let { idx -> choice.mediaSource.subtitleStreams.firstOrNull { it.index == idx } }

        scope.launch(Dispatchers.Main.immediate) {
            val savedDelay = if (streamIndex != null) {
                runCatching { playbackRepository.getSubtitleDelayMs(item.id, streamIndex) }.getOrDefault(0L)
            } else {
                0L
            }

            val updatedSelection = current.trackSelection.copy(
                subtitleStreamIndex = streamIndex,
                subtitlesEnabled = enabled,
                subtitleDelayMs = savedDelay,
                subtitleSelectionSource = TrackSelectionSource.USER_MANUAL,
            )
            _playbackState.update { it.copy(trackSelection = updatedSelection) }

            streamChoiceResolver.recordManualSelection(
                item = item,
                source = choice.mediaSource,
                audioStreamIndex = updatedSelection.audioStreamIndex,
                subtitleStreamIndex = streamIndex,
                subtitlesEnabled = enabled,
                subtitleDelayMs = savedDelay,
            )

            val requiresBurnInReload = subStream?.deliveryMethod ==
                app.solstice.jellyfin.core.model.SubtitleDeliveryMethod.ENCODE
            if (choice.playMethod == PlayMethod.DIRECT_PLAY && !requiresBurnInReload) {
                activeBackend.selectSubtitleTrack(streamIndex, enabled, subStream?.language)
                activeBackend.setSubtitleDelayMs(savedDelay)
                reportProgressToServer(activeBackend.getCurrentPositionMs(), isPaused = !activeBackend.isPlaying())
            } else {
                launchItemInternal(
                    item = item,
                    startPositionMs = activeBackend.getCurrentPositionMs(),
                    mediaSourceId = choice.mediaSource.id,
                    audioStreamIndex = updatedSelection.audioStreamIndex,
                    subtitleStreamIndex = streamIndex,
                    forceTranscode = requiresBurnInReload || choice.playMethod == PlayMethod.TRANSCODE,
                    engineOverride = currentEngineOverride,
                    wasAutoPlayed = false,
                    allowCinemaIntros = false,
                )
            }
        }
    }

    override fun setSubtitleDelayMs(delayMs: Long) {
        recordUserInteraction()
        val clamped = delayMs.coerceIn(-MAX_SUBTITLE_DELAY_MS, MAX_SUBTITLE_DELAY_MS)
        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.setSubtitleDelayMs(clamped)
            _playbackState.update {
                it.copy(trackSelection = it.trackSelection.copy(subtitleDelayMs = clamped))
            }
        }

        // Debounced 1.5s persistence per (item, subtitleIndex) — Wholphin parity
        val itemId = _playbackState.value.item?.id ?: return
        val subIdx = _playbackState.value.trackSelection.subtitleStreamIndex ?: return
        subtitleDelayPersistJob?.cancel()
        subtitleDelayPersistJob = scope.launch(Dispatchers.IO) {
            delay(SUBTITLE_DELAY_PERSIST_DEBOUNCE_MS)
            runCatching {
                playbackRepository.saveSubtitleDelayMs(itemId, subIdx, clamped)
            }
        }
    }

    override fun selectMediaSource(mediaSourceId: String) {
        recordUserInteraction()
        val current = _playbackState.value
        val item = current.item ?: return
        launchItemInternal(
            item = item,
            startPositionMs = activeBackend.getCurrentPositionMs().takeIf { it > 0L } ?: current.positionMs,
            mediaSourceId = mediaSourceId,
            audioStreamIndex = null,
            subtitleStreamIndex = null,
            forceTranscode = false,
            engineOverride = currentEngineOverride,
            wasAutoPlayed = false,
            allowCinemaIntros = false,
        )
    }

    override fun setMaxBitrate(bitrateBps: Long) {
        recordUserInteraction()
        currentMaxBitrateOverrideBps = bitrateBps
        val current = _playbackState.value
        val item = current.item ?: return
        launchItemInternal(
            item = item,
            startPositionMs = activeBackend.getCurrentPositionMs().takeIf { it > 0L } ?: current.positionMs,
            mediaSourceId = current.streamChoice?.mediaSource?.id,
            audioStreamIndex = current.trackSelection.audioStreamIndex,
            subtitleStreamIndex = current.trackSelection.subtitleStreamIndex,
            forceTranscode = false,
            engineOverride = currentEngineOverride,
            wasAutoPlayed = false,
            allowCinemaIntros = false,
        )
    }

    override fun setVideoFilters(filter: VideoFilterConfig, persistToParent: Boolean) {
        recordUserInteraction()
        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.setVideoFilter(filter)
            _playbackState.update { it.copy(videoFilter = filter) }
        }

        val item = _playbackState.value.item ?: return
        scope.launch(Dispatchers.IO) {
            val targetId = if (persistToParent) item.parentId ?: item.seriesId ?: item.id else item.id
            runCatching {
                playbackRepository.saveVideoFilter(targetId, filter, applyToParent = persistToParent)
            }
        }
    }

    override fun skipCurrentSegment() {
        recordUserInteraction()
        val active = _activeSkipSegment.value ?: return
        skipController.markSkipped(active.segment.id)
        _activeSkipSegment.value = null
        _playbackState.update { it.copy(activeSkipSegment = null) }
        seekTo(active.segment.endMs)
        emitToast("Skipped ${MediaSegmentSkipController.labelFor(active.segment.type)}")
    }

    override fun dismissCurrentSegment() {
        recordUserInteraction()
        val active = _activeSkipSegment.value ?: return
        skipController.dismissSegment(active.segment.id)
        _activeSkipSegment.value = null
        _playbackState.update { it.copy(activeSkipSegment = null) }
    }

    override fun playNext() {
        recordUserInteraction()
        advanceToNextItem(wasAutoPlayed = false)
    }

    override fun playPrevious() {
        recordUserInteraction()
        val current = _playbackState.value
        if (current.positionMs > PREVIOUS_RESTART_THRESHOLD_MS) {
            seekTo(0L)
            return
        }
        if (!current.hasPreviousInQueue) {
            seekTo(0L)
            return
        }
        val prevIndex = current.queueIndex - 1
        _playbackState.update { it.copy(queueIndex = prevIndex) }
        launchItemInternal(
            item = current.queue[prevIndex],
            startPositionMs = 0L,
            mediaSourceId = null,
            audioStreamIndex = null,
            subtitleStreamIndex = null,
            forceTranscode = false,
            engineOverride = currentEngineOverride,
            wasAutoPlayed = false,
            allowCinemaIntros = false,
        )
    }

    override fun cancelNextUp() {
        nextUpCountdownJob?.cancel()
        nextUpController.dismiss()
        _playbackState.update { it.copy(nextUpState = null) }
    }

    override fun triggerNextUpNow() {
        recordUserInteraction()
        nextUpCountdownJob?.cancel()
        advanceToNextItem(wasAutoPlayed = false)
    }

    override fun recordUserInteraction() {
        nextUpController.recordUserInteraction()
    }

    override fun toggleStatsForNerds(visible: Boolean?) {
        val next = visible ?: !_showStatsForNerds.value
        _showStatsForNerds.value = next
        if (next) {
            refreshStatsSnapshot()
        }
    }

    override fun getPlayerForSurface(): Player? = activeBackend.activePlayer

    override fun bindSubtitleView(subtitleView: SubtitleView) {
        val isHdr = _playbackState.value.item?.isHdr == true ||
            _playbackStats.value.videoRangeType.name != "SDR"
        val style = subtitleStyleMapper.resolveActiveStyle(
            sdrStyle = latestPreferences.subtitleStyle,
            hdrStyle = latestPreferences.hdrSubtitleStyle,
            isHdrContent = isHdr,
        )
        activeBackend.bindSubtitleView(subtitleView, style)
    }

    override fun onExternalPlayerResult(resultCode: Int, data: Intent?) {
        val pending = pendingExternalRequest ?: return
        pendingExternalRequest = null

        val fallbackDuration = pending.item.runTimeMs ?: 0L
        val parsed = externalPlayerLauncher.parseReturnResult(
            resultCode = resultCode,
            data = data,
            fallbackDurationMs = fallbackDuration,
        )

        val finalPositionMs = parsed.positionMs ?: pending.startPositionMs
        scope.launch(Dispatchers.IO) {
            runCatching {
                playbackRepository.reportPlaybackStopped(
                    itemId = pending.item.id,
                    mediaSourceId = pending.streamChoice.mediaSource.id,
                    playSessionId = pending.streamChoice.playSessionId,
                    liveStreamId = pending.streamChoice.liveStreamId,
                    positionMs = finalPositionMs,
                )
            }
        }

        _playbackState.update {
            it.copy(
                isPlaying = false,
                isEnded = parsed.completed,
                positionMs = finalPositionMs,
                durationMs = parsed.durationMs ?: it.durationMs,
            )
        }

        if (parsed.completed) {
            handlePlaybackEnded()
        }
    }

    override fun applyRefreshRate(window: Window) {
        val stats = _playbackStats.value
        val sourceVideo = _playbackState.value.streamChoice?.mediaSource?.videoStream
        val width = stats.videoWidth ?: sourceVideo?.width ?: 0
        val height = stats.videoHeight ?: sourceVideo?.height ?: 0
        val fps = stats.videoFps ?: sourceVideo?.realFrameRate ?: sourceVideo?.averageFrameRate ?: 0f
        if (fps <= 0f) {
            currentDisplayModeSummary = refreshRateController.getCurrentDisplayModeSummary(window)
            return
        }

        val prefs = latestPreferences.playback
        val result = refreshRateController.applyForVideo(
            window = window,
            videoWidth = width,
            videoHeight = height,
            videoFps = fps,
            switchMode = prefs.refreshRateSwitchMode,
            allowResolutionSwitch = prefs.resolutionSwitching,
        )
        currentDisplayModeSummary = result.summary
        refreshStatsSnapshot()

        // Edge Case #17: Pause briefly on non-seamless HDMI switch so TV/AVR handshakes cleanly
        if (result.requiresSettleDelayMs > 0L && activeBackend.isPlaying()) {
            scope.launch(Dispatchers.Main.immediate) {
                activeBackend.pause()
                delay(result.requiresSettleDelayMs)
                if (_playbackState.value.item != null && !_playbackState.value.isEnded) {
                    activeBackend.play()
                }
            }
        }
    }

    override fun restoreRefreshRate(window: Window) {
        refreshRateController.restoreDefaultMode(window)
        currentDisplayModeSummary = refreshRateController.getCurrentDisplayModeSummary(window)
    }

    override fun stop() {
        val current = _playbackState.value
        val posMs = activeBackend.getCurrentPositionMs().takeIf { it > 0L } ?: current.positionMs
        stopInternal(reportStopPositionMs = posMs)
    }

    override fun release() {
        stop()
        scope.launch(Dispatchers.Main.immediate) {
            media3Backend.release()
            mpvBackend.release()
        }
    }

    private fun launchItemInternal(
        item: MediaItem,
        startPositionMs: Long?,
        mediaSourceId: String?,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        forceTranscode: Boolean,
        engineOverride: PlaybackEngineType?,
        wasAutoPlayed: Boolean,
        allowCinemaIntros: Boolean,
        isCinemaIntroItem: Boolean = false,
    ) {
        loadJob?.cancel()
        positionTickerJob?.cancel()
        progressReportJob?.cancel()
        nextUpCountdownJob?.cancel()

        // Report stopped on previous active item before switching (releases Live TV tuners & FFmpeg jobs!)
        val prevState = _playbackState.value
        val prevItem = prevState.item
        val prevChoice = prevState.streamChoice
        if (prevItem != null && prevChoice != null && hasReportedStartForCurrent) {
            val prevPos = activeBackend.getCurrentPositionMs().takeIf { it > 0L } ?: prevState.positionMs
            reportStoppedToServer(prevItem.id, prevChoice, prevPos)
        }

        hasRetriedWithTranscode = forceTranscode
        hasReportedStartForCurrent = false
        lastReportedPositionMs = 0L
        skipController.reset()
        _activeSkipSegment.value = null
        nextUpController.onNewItemStarted(wasAutoPlayed = wasAutoPlayed)
        nextEpisodeCandidate = null

        loadJob = scope.launch {
            val prefs = runCatching { settingsRepository.preferences.first() }.getOrDefault(latestPreferences)
            latestPreferences = prefs
            val playbackPrefs = prefs.playback

            // Cinema Mode pre-roll intros when starting from the beginning
            if (allowCinemaIntros &&
                !isCinemaIntroItem &&
                playbackPrefs.cinemaMode &&
                (startPositionMs ?: item.userData.playbackPositionMs) <= 0L &&
                (item.type == MediaType.MOVIE || item.type == MediaType.EPISODE)
            ) {
                val intros = (playbackRepository.getCinemaIntros(item.id) as? AppResult.Success)?.data.orEmpty()
                if (intros.isNotEmpty()) {
                    cinemaIntroQueue = intros.drop(1).toMutableList()
                    pendingMainItemAfterIntros = item
                    launchItemInternal(
                        item = intros.first(),
                        startPositionMs = 0L,
                        mediaSourceId = null,
                        audioStreamIndex = null,
                        subtitleStreamIndex = null,
                        forceTranscode = false,
                        engineOverride = engineOverride,
                        wasAutoPlayed = false,
                        allowCinemaIntros = false,
                        isCinemaIntroItem = true,
                    )
                    return@launch
                }
            }

            _playbackState.update {
                it.copy(
                    item = item,
                    isBuffering = true,
                    isEnded = false,
                    isCinemaIntro = isCinemaIntroItem,
                    contentScale = playbackPrefs.globalContentScale,
                    activeSkipSegment = null,
                    nextUpState = null,
                    chapters = item.validChapters,
                    mediaSegments = emptyList(),
                    errorMessage = null,
                )
            }

            // 1. Resolve 3-tier track selection (ITEM -> SEASON -> SERIES -> USER_PROFILE -> DEFAULT)
            val resolvedTracks = streamChoiceResolver.resolve(
                item = item,
                userAccount = latestUserAccount,
                explicitMediaSourceId = mediaSourceId,
                explicitAudioIndex = audioStreamIndex,
                explicitSubtitleIndex = subtitleStreamIndex,
            )

            // 2. Determine playback engine backend
            val requestedEngine = engineOverride ?: playbackPrefs.engineType
            val selection = PlaybackBackendSelector.select(
                requested = requestedEngine,
                item = item,
                isMpvAvailable = mpvBackend.isAvailable,
            )
            selection.fallbackNotice?.let { emitToast(it) }

            // 3. Resolve playable stream URL & metadata from PlaybackRepository
            val streamResult = playbackRepository.resolveStream(
                itemId = item.id,
                mediaSourceId = resolvedTracks.mediaSourceId,
                audioStreamIndex = resolvedTracks.audioStreamIndex,
                subtitleStreamIndex = if (resolvedTracks.subtitlesEnabled) resolvedTracks.subtitleStreamIndex else null,
                maxBitrateBps = currentMaxBitrateOverrideBps ?: playbackPrefs.maxBitrateBps,
                forceTranscode = forceTranscode,
                engineType = selection.resolvedEngine,
            )

            val streamChoice = when (streamResult) {
                is AppResult.Success -> streamResult.data
                is AppResult.Error -> {
                    _playbackState.update {
                        it.copy(isBuffering = false, isPlaying = false, errorMessage = streamResult.message)
                    }
                    return@launch
                }
            }

            // 4. Compute effective start position (honoring Skip Back on Resume!)
            val rawResumeMs = startPositionMs ?: item.userData.playbackPositionMs
            val effectiveStartMs = if (startPositionMs == null && rawResumeMs > 0L) {
                (rawResumeMs - playbackPrefs.skipBackOnResumeMs).coerceAtLeast(0L)
            } else {
                rawResumeMs.coerceAtLeast(0L)
            }

            // 5. External Player flow (VLC / MX Player / mpv-android / Vimu / System Chooser)
            if (selection.resolvedEngine == PlaybackEngineType.EXTERNAL_PLAYER) {
                val headers = coilNetworkBridge.buildHeadersForUrl(streamChoice.streamUrl)
                val intent = externalPlayerLauncher.buildLaunchIntent(
                    item = item,
                    streamChoice = streamChoice,
                    startPositionMs = effectiveStartMs,
                    headers = headers,
                    targetComponentIdentifier = playbackPrefs.externalPlayerComponent,
                )
                val request = ExternalPlayerLaunchRequest(
                    item = item,
                    streamChoice = streamChoice,
                    intent = intent,
                    targetAppComponent = playbackPrefs.externalPlayerComponent,
                    startPositionMs = effectiveStartMs,
                )
                pendingExternalRequest = request
                val extChoice = streamChoice.copy(playMethod = PlayMethod.EXTERNAL)
                _playbackState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        engineType = PlaybackEngineType.EXTERNAL_PLAYER,
                        streamChoice = extChoice,
                        trackSelection = resolvedTracks,
                        positionMs = effectiveStartMs,
                        durationMs = item.runTimeMs ?: 0L,
                    )
                }
                reportStartToServer(effectiveStartMs)
                _externalPlayerRequests.tryEmit(request)
                return@launch
            }

            // 6. Parallel enrichment: MediaSegments, Subtitle Delay, Video Filters, Additional Parts, Next Episode
            val segments = if (!isCinemaIntroItem) {
                (playbackRepository.getMediaSegments(item.id) as? AppResult.Success)?.data.orEmpty()
            } else {
                emptyList()
            }
            val savedDelayMs = streamChoice.subtitleStreamIndex?.let { subIdx ->
                runCatching { playbackRepository.getSubtitleDelayMs(item.id, subIdx) }.getOrDefault(0L)
            } ?: resolvedTracks.subtitleDelayMs

            val savedFilter = runCatching {
                playbackRepository.getVideoFilter(item.id, item.parentId ?: item.seriesId)
            }.getOrDefault(VideoFilterConfig())

            val finalTrackSelection = resolvedTracks.copy(
                mediaSourceId = streamChoice.mediaSource.id,
                audioStreamIndex = streamChoice.audioStreamIndex ?: resolvedTracks.audioStreamIndex,
                subtitleStreamIndex = streamChoice.subtitleStreamIndex,
                subtitlesEnabled = streamChoice.subtitleStreamIndex != null,
                subtitleDelayMs = savedDelayMs,
            )

            // Append multi-part videos & resolve Next Episode candidate in background
            launch(Dispatchers.IO) {
                if (!isCinemaIntroItem) {
                    val parts = (playbackRepository.getAdditionalParts(item.id) as? AppResult.Success)?.data.orEmpty()
                    if (parts.isNotEmpty()) {
                        _playbackState.update { state ->
                            val existingIds = state.queue.map { it.id }.toSet()
                            val newParts = parts.filter { it.id !in existingIds }
                            if (newParts.isNotEmpty()) state.copy(queue = state.queue + newParts) else state
                        }
                    }
                    nextEpisodeCandidate = resolveNextItemCandidate(item)
                }
            }

            // 7. Prepare chosen pluggable backend on Main thread
            val chosenBackend: PlaybackBackend = when (selection.resolvedEngine) {
                PlaybackEngineType.MPV -> mpvBackend
                else -> {
                    media3Backend.setBackendNote(selection.fallbackNotice)
                    media3Backend
                }
            }

            withContext(Dispatchers.Main.immediate) {
                if (activeBackend !== chosenBackend) {
                    activeBackend.stop()
                    activeBackend = chosenBackend
                }

                val headers = coilNetworkBridge.buildHeadersForUrl(streamChoice.streamUrl)
                val backendRequest = BackendPlaybackRequest(
                    item = item,
                    streamChoice = streamChoice,
                    startPositionMs = effectiveStartMs,
                    preferences = playbackPrefs,
                    experimental = prefs.experimental,
                    subtitleStyle = prefs.subtitleStyle,
                    hdrSubtitleStyle = prefs.hdrSubtitleStyle,
                    videoFilter = savedFilter,
                    headers = headers,
                )
                activeBackend.prepare(backendRequest)
                if (savedDelayMs != 0L) {
                    activeBackend.setSubtitleDelayMs(savedDelayMs)
                }
            }

            _playbackState.update {
                it.copy(
                    engineType = selection.resolvedEngine,
                    streamChoice = streamChoice,
                    trackSelection = finalTrackSelection,
                    videoFilter = savedFilter,
                    mediaSegments = segments,
                    positionMs = effectiveStartMs,
                    durationMs = item.runTimeMs ?: 0L,
                    errorMessage = null,
                )
            }

            startPositionAndSegmentsTicker()
            startPeriodicProgressReporter()
        }
    }

    private fun startPositionAndSegmentsTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch(Dispatchers.Main.immediate) {
            var tickCount = 0
            while (isActive) {
                val state = _playbackState.value
                if (state.item == null) break

                val posMs = activeBackend.getCurrentPositionMs()
                val durMs = activeBackend.getDurationMs().takeIf { it > 0L } ?: state.durationMs
                val bufMs = activeBackend.getBufferedPositionMs()

                // Evaluate MediaSegments every 500ms (Edge Case #13)
                val nextItem = resolveImmediateNextItem()
                val segmentEval = skipController.evaluate(
                    positionMs = posMs,
                    segments = state.mediaSegments,
                    preferences = latestPreferences.playback.skipSegments,
                    hasNextEpisode = nextItem != null,
                    showNextUpWhen = latestPreferences.playback.showNextUpWhen,
                )

                if (segmentEval.autoSkipTargetMs != null) {
                    activeBackend.seekTo(segmentEval.autoSkipTargetMs)
                    segmentEval.toastMessage?.let { emitToast(it) }
                }

                if (_activeSkipSegment.value != segmentEval.activeSkipSegment) {
                    _activeSkipSegment.value = segmentEval.activeSkipSegment
                }

                // Evaluate Next Up during credits / final 15 seconds
                val activatedNextUp = nextUpController.onPlaybackProgress(
                    positionMs = posMs,
                    durationMs = durMs,
                    nextItem = nextItem,
                    preferences = latestPreferences.playback,
                    triggeredByOutroSegment = segmentEval.triggerNextUpDuringCredits,
                )
                if (activatedNextUp != null && nextUpCountdownJob?.isActive != true) {
                    startNextUpCountdownTicker()
                }

                _playbackState.update {
                    it.copy(
                        positionMs = segmentEval.autoSkipTargetMs ?: posMs,
                        durationMs = durMs,
                        bufferedPositionMs = bufMs,
                        activeSkipSegment = segmentEval.activeSkipSegment,
                        nextUpState = nextUpController.state.value,
                    )
                }

                // Refresh Stats for Nerds every 1s when overlay is shown (or every 2s otherwise)
                tickCount++
                if ((_showStatsForNerds.value && tickCount % 2 == 0) || tickCount % 4 == 0) {
                    refreshStatsSnapshot()
                }

                delay(POSITION_TICK_INTERVAL_MS)
            }
        }
    }

    private fun startPeriodicProgressReporter() {
        progressReportJob?.cancel()
        progressReportJob = scope.launch {
            while (isActive) {
                delay(PROGRESS_REPORT_INTERVAL_MS)
                val state = _playbackState.value
                if (state.item != null && state.streamChoice != null && hasReportedStartForCurrent) {
                    val posMs = withContext(Dispatchers.Main.immediate) {
                        activeBackend.getCurrentPositionMs()
                    }
                    reportProgressToServer(posMs, isPaused = !state.isPlaying)
                }
            }
        }
    }

    private fun startNextUpCountdownTicker() {
        nextUpCountdownJob?.cancel()
        nextUpCountdownJob = scope.launch {
            while (isActive) {
                val currentNextUp = nextUpController.state.value ?: break
                if (!currentNextUp.isAutoPlayEnabled || currentNextUp.isSuppressedByPassOut) {
                    _playbackState.update { it.copy(nextUpState = currentNextUp) }
                    break
                }
                delay(1_000L)
                val shouldAutoAdvance = nextUpController.tickOneSecond()
                _playbackState.update { it.copy(nextUpState = nextUpController.state.value) }
                if (shouldAutoAdvance) {
                    advanceToNextItem(wasAutoPlayed = true)
                    break
                }
            }
        }
    }

    private fun handlePlaybackEnded() {
        val state = _playbackState.value
        val item = state.item ?: return
        val choice = state.streamChoice

        if (choice != null && hasReportedStartForCurrent) {
            val endPos = state.durationMs.takeIf { it > 0L } ?: state.positionMs
            reportStoppedToServer(item.id, choice, endPos)
            hasReportedStartForCurrent = false
        }

        // Advance through Cinema Mode pre-roll intros into the main feature automatically
        if (state.isCinemaIntro) {
            val nextIntro = cinemaIntroQueue.removeFirstOrNull()
            if (nextIntro != null) {
                launchItemInternal(
                    item = nextIntro,
                    startPositionMs = 0L,
                    mediaSourceId = null,
                    audioStreamIndex = null,
                    subtitleStreamIndex = null,
                    forceTranscode = false,
                    engineOverride = currentEngineOverride,
                    wasAutoPlayed = false,
                    allowCinemaIntros = false,
                    isCinemaIntroItem = true,
                )
                return
            }
            val mainItem = pendingMainItemAfterIntros
            if (mainItem != null) {
                pendingMainItemAfterIntros = null
                launchItemInternal(
                    item = mainItem,
                    startPositionMs = 0L,
                    mediaSourceId = null,
                    audioStreamIndex = null,
                    subtitleStreamIndex = null,
                    forceTranscode = false,
                    engineOverride = currentEngineOverride,
                    wasAutoPlayed = false,
                    allowCinemaIntros = false,
                    isCinemaIntroItem = false,
                )
                return
            }
        }

        val nextItem = resolveImmediateNextItem()
        val autoAdvanceNow = nextUpController.onPlaybackEnded(
            nextItem = nextItem,
            preferences = latestPreferences.playback,
        )
        _playbackState.update { it.copy(nextUpState = nextUpController.state.value) }

        if (autoAdvanceNow) {
            advanceToNextItem(wasAutoPlayed = true)
        } else if (nextUpController.state.value != null) {
            startNextUpCountdownTicker()
        }
    }

    private fun advanceToNextItem(wasAutoPlayed: Boolean) {
        val state = _playbackState.value
        if (state.hasNextInQueue) {
            val nextIdx = state.queueIndex + 1
            _playbackState.update { it.copy(queueIndex = nextIdx) }
            launchItemInternal(
                item = state.queue[nextIdx],
                startPositionMs = 0L,
                mediaSourceId = null,
                audioStreamIndex = null,
                subtitleStreamIndex = null,
                forceTranscode = false,
                engineOverride = currentEngineOverride,
                wasAutoPlayed = wasAutoPlayed,
                allowCinemaIntros = false,
            )
            return
        }

        val nextEp = nextEpisodeCandidate
        if (nextEp != null) {
            val updatedQueue = state.queue + nextEp
            _playbackState.update { it.copy(queue = updatedQueue, queueIndex = updatedQueue.lastIndex) }
            launchItemInternal(
                item = nextEp,
                startPositionMs = 0L,
                mediaSourceId = null,
                audioStreamIndex = null,
                subtitleStreamIndex = null,
                forceTranscode = false,
                engineOverride = currentEngineOverride,
                wasAutoPlayed = wasAutoPlayed,
                allowCinemaIntros = false,
            )
        }
    }

    private fun resolveImmediateNextItem(): MediaItem? {
        val state = _playbackState.value
        if (state.hasNextInQueue) {
            return state.queue.getOrNull(state.queueIndex + 1)
        }
        return nextEpisodeCandidate
    }

    private suspend fun resolveNextItemCandidate(item: MediaItem): MediaItem? {
        val state = _playbackState.value
        if (state.hasNextInQueue) return state.queue.getOrNull(state.queueIndex + 1)
        if (item.type != MediaType.EPISODE) return null
        return (playbackRepository.getNextEpisode(item.id) as? AppResult.Success)?.data
    }

    private fun handleRemotePlaystate(command: RemoteSessionCommand.Playstate) {
        when (command.action) {
            RemotePlaystateAction.STOP -> stop()
            RemotePlaystateAction.PAUSE -> pause()
            RemotePlaystateAction.UNPAUSE -> play()
            RemotePlaystateAction.PLAY_PAUSE -> togglePlayPause()
            RemotePlaystateAction.NEXT_TRACK -> playNext()
            RemotePlaystateAction.PREVIOUS_TRACK -> playPrevious()
            RemotePlaystateAction.SEEK -> command.seekPositionMs?.let { seekTo(it) }
            RemotePlaystateAction.REWIND -> skipBack()
            RemotePlaystateAction.FAST_FORWARD -> skipForward()
        }
    }

    private fun reportStartToServer(positionMs: Long) {
        val state = _playbackState.value
        val item = state.item ?: return
        val choice = state.streamChoice ?: return
        lastReportedPositionMs = positionMs
        scope.launch(Dispatchers.IO) {
            runCatching {
                playbackRepository.reportPlaybackStart(
                    itemId = item.id,
                    mediaSourceId = choice.mediaSource.id,
                    playSessionId = choice.playSessionId,
                    liveStreamId = choice.liveStreamId,
                    positionMs = positionMs,
                    playMethod = choice.playMethod,
                    audioStreamIndex = state.trackSelection.audioStreamIndex,
                    subtitleStreamIndex = state.trackSelection.subtitleStreamIndex,
                )
            }
        }
    }

    private fun reportProgressToServer(positionMs: Long, isPaused: Boolean) {
        val state = _playbackState.value
        val item = state.item ?: return
        val choice = state.streamChoice ?: return
        lastReportedPositionMs = positionMs
        scope.launch(Dispatchers.IO) {
            runCatching {
                playbackRepository.reportPlaybackProgress(
                    itemId = item.id,
                    mediaSourceId = choice.mediaSource.id,
                    playSessionId = choice.playSessionId,
                    liveStreamId = choice.liveStreamId,
                    positionMs = positionMs,
                    isPaused = isPaused,
                    playMethod = choice.playMethod,
                    audioStreamIndex = state.trackSelection.audioStreamIndex,
                    subtitleStreamIndex = state.trackSelection.subtitleStreamIndex,
                )
            }
        }
    }

    private fun reportStoppedToServer(itemId: String, choice: StreamChoice, positionMs: Long) {
        scope.launch(Dispatchers.IO) {
            runCatching {
                playbackRepository.reportPlaybackStopped(
                    itemId = itemId,
                    mediaSourceId = choice.mediaSource.id,
                    playSessionId = choice.playSessionId,
                    liveStreamId = choice.liveStreamId,
                    positionMs = positionMs,
                )
            }
        }
    }

    private fun stopInternal(reportStopPositionMs: Long) {
        loadJob?.cancel()
        positionTickerJob?.cancel()
        progressReportJob?.cancel()
        nextUpCountdownJob?.cancel()
        subtitleDelayPersistJob?.cancel()

        val state = _playbackState.value
        val item = state.item
        val choice = state.streamChoice
        if (item != null && choice != null && hasReportedStartForCurrent) {
            reportStoppedToServer(item.id, choice, reportStopPositionMs)
            hasReportedStartForCurrent = false
        }

        scope.launch(Dispatchers.Main.immediate) {
            activeBackend.stop()
        }

        skipController.reset()
        nextUpController.resetAll()
        cinemaIntroQueue.clear()
        pendingMainItemAfterIntros = null
        nextEpisodeCandidate = null
        pendingExternalRequest = null

        _activeSkipSegment.value = null
        _playbackStats.value = PlaybackStats()
        _playbackState.value = PlaybackState(
            contentScale = latestPreferences.playback.globalContentScale,
        )
    }

    private fun refreshStatsSnapshot() {
        val state = _playbackState.value
        val snapshot = activeBackend.collectLiveStats(
            streamChoice = state.streamChoice,
            displayModeSummary = currentDisplayModeSummary,
        )
        _playbackStats.value = snapshot
        _playbackState.update { it.copy(stats = snapshot) }
    }

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(PlaybackToastEvent(message = message))
    }

    companion object {
        const val POSITION_TICK_INTERVAL_MS = 500L
        const val PROGRESS_REPORT_INTERVAL_MS = 10_000L
        private const val SUBTITLE_DELAY_PERSIST_DEBOUNCE_MS = 1_500L
        private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
        private const val MAX_SUBTITLE_DELAY_MS = 30_000L
    }
}
