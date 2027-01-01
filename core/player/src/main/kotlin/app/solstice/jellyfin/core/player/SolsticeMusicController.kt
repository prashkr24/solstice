package app.solstice.jellyfin.core.player

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MusicPlayerState
import app.solstice.jellyfin.core.model.MusicRepeatMode
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.SyncedLyrics
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.network.di.AuthOkHttpClient
import app.solstice.jellyfin.core.network.http.SolsticeClientConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Pure, deterministic helper matching playback timestamps against [SyncedLyrics] lines
 * (honoring `lyrics.offsetMs`) for the 150ms synced-lyrics ticker.
 */
object SyncedLyricsMatcher {

    fun findActiveLineIndex(lyrics: SyncedLyrics?, positionMs: Long): Int {
        if (lyrics == null || !lyrics.isSynced || lyrics.lines.isEmpty()) return -1
        val adjustedMs = positionMs + lyrics.offsetMs
        var activeIdx = -1
        for (i in lyrics.lines.indices) {
            val startMs = lyrics.lines[i].startMs ?: continue
            if (startMs <= adjustedMs) {
                activeIdx = i
            } else {
                break
            }
        }
        return activeIdx
    }

    fun seekPositionForLine(lyrics: SyncedLyrics?, lineIndex: Int): Long? {
        if (lyrics == null || lineIndex !in lyrics.lines.indices) return null
        val startMs = lyrics.lines[lineIndex].startMs ?: return null
        return (startMs - lyrics.offsetMs).coerceAtLeast(0L)
    }
}

/**
 * 96-bar real-time Audio Visualizer spectrum generator backed by Android's [Visualizer] FFT API,
 * falling back smoothly to a musical synthetic spectrum when `RECORD_AUDIO` permission is not
 * granted or when the device audio HAL rejects capture.
 */
class AudioVisualizerEngine(
    private val context: Context,
    private val barCount: Int = VISUALIZER_BAR_COUNT,
) {
    private var visualizer: Visualizer? = null
    private var attachedAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private val smoothedBars = FloatArray(barCount)

    @Volatile
    private var latestRealBands: FloatArray? = null

    fun attach(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) {
            detach()
            return
        }
        if (attachedAudioSessionId == audioSessionId && visualizer != null) return
        detach()

        val hasPermission = runCatching {
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        if (!hasPermission) {
            Timber.d("RECORD_AUDIO not granted; AudioVisualizerEngine using synthetic spectrum fallback")
            return
        }

        runCatching {
            val captureSize = Visualizer.getCaptureSizeRange().last().coerceAtMost(1024)
            val created = Visualizer(audioSessionId).apply {
                this.captureSize = captureSize
                setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(
                            v: Visualizer?,
                            waveform: ByteArray?,
                            samplingRate: Int,
                        ) = Unit

                        override fun onFftDataCapture(
                            v: Visualizer?,
                            fft: ByteArray?,
                            samplingRate: Int,
                        ) {
                            if (fft != null && fft.size >= 4) {
                                latestRealBands = computeFftBands(fft, barCount)
                            }
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true,
                )
                enabled = true
            }
            visualizer = created
            attachedAudioSessionId = audioSessionId
        }.onFailure { err ->
            Timber.w(err, "Hardware Visualizer unavailable; falling back to synthetic 96-bar spectrum")
            detach()
        }
    }

    fun detach() {
        visualizer?.let { v ->
            runCatching {
                v.enabled = false
                v.release()
            }
        }
        visualizer = null
        attachedAudioSessionId = C.AUDIO_SESSION_ID_UNSET
        latestRealBands = null
    }

    fun sampleBands(isPlaying: Boolean, positionMs: Long): List<Float> {
        val rawTarget = when {
            !isPlaying -> FloatArray(barCount) { 0f }
            latestRealBands != null -> latestRealBands!!
            else -> generateSyntheticSpectrum(positionMs, barCount)
        }
        for (i in 0 until barCount) {
            val prev = smoothedBars[i]
            val target = rawTarget[i].coerceIn(0f, 1f)
            // Fast attack, smooth decay for lively Afterlight-style equalizer feel
            smoothedBars[i] = if (target > prev) {
                prev + (target - prev) * 0.55f
            } else {
                prev + (target - prev) * 0.25f
            }
        }
        return smoothedBars.toList()
    }

    companion object {
        const val VISUALIZER_BAR_COUNT = 96

        fun computeFftBands(fft: ByteArray, barCount: Int = VISUALIZER_BAR_COUNT): FloatArray {
            val bands = FloatArray(barCount)
            val usableBins = (fft.size / 2).coerceAtLeast(1)
            for (i in 0 until barCount) {
                val bin = ((i.toFloat() / barCount) * usableBins).toInt().coerceIn(0, usableBins - 1)
                val re = fft[bin * 2].toFloat()
                val im = if (bin * 2 + 1 < fft.size) fft[bin * 2 + 1].toFloat() else 0f
                val magnitude = hypot(re.toDouble(), im.toDouble()).toFloat()
                // Normalize log-like energy into [0f..1f]
                bands[i] = (magnitude / 90f).coerceIn(0f, 1f)
            }
            return bands
        }

        fun generateSyntheticSpectrum(
            positionMs: Long,
            barCount: Int = VISUALIZER_BAR_COUNT,
        ): FloatArray {
            val t = positionMs / 1000.0
            return FloatArray(barCount) { index ->
                val norm = index.toDouble() / barCount.coerceAtLeast(1)
                val bassEnvelope = 1.0 - (norm * 0.65)
                val wave1 = sin(t * 4.2 + norm * PI * 6.0)
                val wave2 = sin(t * 7.8 - norm * PI * 11.0) * 0.55
                val wave3 = sin(t * 2.1 + norm * PI * 3.0) * 0.35
                val combined = abs(wave1 + wave2 + wave3) / 1.9
                (combined * bassEnvelope * 0.85 + 0.08).toFloat().coerceIn(0.04f, 1.0f)
            }
        }
    }
}

/**
 * Dedicated ExoPlayer-backed Music & Audio queue controller for Solstice:
 * - Full queue management (Play, Play Next, Add to Queue, Remove, Move, Skip, Shuffle, Repeat).
 * - **200-item Instant Mix** trigger via [MusicRepository.getInstantMix].
 * - **150ms Synced Lyrics ticker** updating [activeLyricIndex] + tap-to-seek (`seekToLyricLine`).
 * - **96-bar Audio Visualizer** spectrum state (`Visualizer` API w/ graceful synthetic fallback).
 * - Exposes [getPlayer] for `:app`'s foreground `MediaPlaybackService` / Media3 `MediaSession`.
 */
@Singleton
@UnstableApi
class SolsticeMusicController @Inject constructor(
    @ApplicationContext private val context: Context,
    @AuthOkHttpClient private val authOkHttpClient: OkHttpClient,
    private val clientConfig: SolsticeClientConfig,
    private val musicRepository: MusicRepository,
    @PlayerScope private val scope: CoroutineScope,
) {
    private val _musicState = MutableStateFlow(MusicPlayerState())
    val musicState: StateFlow<MusicPlayerState> = _musicState.asStateFlow()

    private val _activeLyricIndex = MutableStateFlow(-1)
    val activeLyricIndex: StateFlow<Int> = _activeLyricIndex.asStateFlow()

    private val _isNowPlayingVisible = MutableStateFlow(false)
    val isNowPlayingVisible: StateFlow<Boolean> = _isNowPlayingVisible.asStateFlow()

    private val visualizerEngine = AudioVisualizerEngine(context)
    private val lyricsCache = ConcurrentHashMap<String, SyncedLyrics>()

    private var exoPlayer: ExoPlayer? = null
    private var tickerJob: Job? = null
    private var lyricsFetchJob: Job? = null

    @Volatile
    private var visualizerEnabled: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            syncStateFromPlayer()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            syncStateFromPlayer()
        }

        override fun onMediaItemTransition(mediaItem: Media3Item?, reason: Int) {
            val player = exoPlayer ?: return
            val idx = player.currentMediaItemIndex
            val queue = _musicState.value.queue
            val track = queue.getOrNull(idx)
            _musicState.update {
                it.copy(
                    currentIndex = if (track != null) idx else -1,
                    currentTrack = track,
                    positionMs = 0L,
                    durationMs = player.duration.takeIf { d -> d != C.TIME_UNSET && d > 0L }
                        ?: track?.durationMs
                        ?: 0L,
                    lyrics = track?.let { t -> lyricsCache[t.id] },
                )
            }
            _activeLyricIndex.value = -1
            if (track != null) {
                loadLyricsForTrack(track)
            }
            syncStateFromPlayer()
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (visualizerEnabled) {
                visualizerEngine.attach(audioSessionId)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            Timber.e(error, "Music ExoPlayer playback error")
            _musicState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Audio playback error",
                )
            }
        }
    }

    /**
     * Returns the dedicated audio [ExoPlayer], initializing lazily on the main thread.
     * Used by `:app`'s foreground `MediaPlaybackService` to host Media3 `MediaSession`.
     */
    fun getPlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val okHttpFactory = OkHttpDataSource.Factory(authOkHttpClient)
            .setUserAgent(clientConfig.userAgent)
        val dataSourceFactory = DefaultDataSource.Factory(context, okHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .apply {
                addListener(playerListener)
            }

        exoPlayer = player
        return player
    }

    fun playTracks(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
    ) {
        if (tracks.isEmpty()) return
        val effectiveQueue = if (shuffle) tracks.shuffled() else tracks
        val safeIndex = if (shuffle) 0 else startIndex.coerceIn(0, effectiveQueue.lastIndex)

        scope.launch(Dispatchers.Main.immediate) {
            val player = getPlayer()
            val mediaItems = effectiveQueue.map { it.toMedia3Item() }
            player.shuffleModeEnabled = shuffle
            player.setMediaItems(mediaItems, safeIndex, 0L)
            player.prepare()
            player.playWhenReady = true

            val currentTrack = effectiveQueue[safeIndex]
            _musicState.update {
                it.copy(
                    currentTrack = currentTrack,
                    queue = effectiveQueue,
                    currentIndex = safeIndex,
                    isPlaying = true,
                    isBuffering = true,
                    positionMs = 0L,
                    durationMs = currentTrack.durationMs,
                    isShuffled = shuffle,
                    lyrics = lyricsCache[currentTrack.id],
                    lastPausedEpochMs = null,
                    errorMessage = null,
                )
            }
            _isNowPlayingVisible.value = true
            _activeLyricIndex.value = -1

            if (visualizerEnabled) {
                visualizerEngine.attach(player.audioSessionId)
            }
            loadLyricsForTrack(currentTrack)
            startLyricsAndVisualizerTicker()
        }
    }

    /**
     * Triggers Jellyfin's up-to-200-item **Instant Mix** from [seedItemId] via [MusicRepository]
     * and starts playback immediately.
     */
    fun startInstantMix(seedItemId: String, limit: Int = INSTANT_MIX_DEFAULT_LIMIT) {
        scope.launch {
            _musicState.update { it.copy(isBuffering = true, errorMessage = null) }
            when (val result = musicRepository.getInstantMix(seedItemId, limit.coerceIn(1, 200))) {
                is AppResult.Success -> {
                    if (result.data.isEmpty()) {
                        _musicState.update {
                            it.copy(isBuffering = false, errorMessage = "No tracks found for Instant Mix")
                        }
                    } else {
                        playTracks(result.data, startIndex = 0, shuffle = false)
                    }
                }
                is AppResult.Error -> {
                    _musicState.update {
                        it.copy(isBuffering = false, errorMessage = result.message)
                    }
                }
            }
        }
    }

    fun playNext(track: MusicTrack) {
        scope.launch(Dispatchers.Main.immediate) {
            val current = _musicState.value
            if (current.queue.isEmpty()) {
                playTracks(listOf(track), startIndex = 0)
                return@launch
            }
            val insertIdx = (current.currentIndex + 1).coerceIn(0, current.queue.size)
            val updatedQueue = current.queue.toMutableList().apply { add(insertIdx, track) }
            getPlayer().addMediaItem(insertIdx, track.toMedia3Item())
            _musicState.update { it.copy(queue = updatedQueue) }
        }
    }

    fun addToQueue(tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        scope.launch(Dispatchers.Main.immediate) {
            val current = _musicState.value
            if (current.queue.isEmpty()) {
                playTracks(tracks, startIndex = 0)
                return@launch
            }
            getPlayer().addMediaItems(tracks.map { it.toMedia3Item() })
            _musicState.update { it.copy(queue = it.queue + tracks) }
        }
    }

    fun removeFromQueue(index: Int) {
        scope.launch(Dispatchers.Main.immediate) {
            val current = _musicState.value
            if (index !in current.queue.indices) return@launch
            val player = getPlayer()
            if (index < player.mediaItemCount) {
                player.removeMediaItem(index)
            }
            val updatedQueue = current.queue.toMutableList().apply { removeAt(index) }
            if (updatedQueue.isEmpty()) {
                stop()
            } else {
                val newIdx = player.currentMediaItemIndex.coerceIn(0, updatedQueue.lastIndex)
                _musicState.update {
                    it.copy(
                        queue = updatedQueue,
                        currentIndex = newIdx,
                        currentTrack = updatedQueue[newIdx],
                    )
                }
            }
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        scope.launch(Dispatchers.Main.immediate) {
            val current = _musicState.value
            if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices) return@launch
            if (fromIndex == toIndex) return@launch

            val player = getPlayer()
            if (fromIndex < player.mediaItemCount && toIndex < player.mediaItemCount) {
                player.moveMediaItem(fromIndex, toIndex)
            }
            val mutable = current.queue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val newCurrent = player.currentMediaItemIndex.coerceIn(0, mutable.lastIndex)
            _musicState.update {
                it.copy(
                    queue = mutable,
                    currentIndex = newCurrent,
                    currentTrack = mutable[newCurrent],
                )
            }
        }
    }

    fun skipToQueueIndex(index: Int) {
        scope.launch(Dispatchers.Main.immediate) {
            val current = _musicState.value
            if (index !in current.queue.indices) return@launch
            val player = getPlayer()
            if (index < player.mediaItemCount) {
                player.seekToDefaultPosition(index)
                player.play()
            }
        }
    }

    fun togglePlayPause() {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            if (player.isPlaying) {
                player.pause()
            } else {
                player.play()
            }
        }
    }

    fun play() {
        scope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.play()
        }
    }

    fun pause() {
        scope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.pause()
        }
    }

    fun skipNext() {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.play()
            }
        }
    }

    fun skipPrevious() {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            if (player.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
                player.seekTo(0L)
            } else if (player.hasPreviousMediaItem()) {
                player.seekToPreviousMediaItem()
                player.play()
            } else {
                player.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        scope.launch(Dispatchers.Main.immediate) {
            val player = exoPlayer ?: return@launch
            val clamped = positionMs.coerceAtLeast(0L)
            player.seekTo(clamped)
            _musicState.update { it.copy(positionMs = clamped) }
            _activeLyricIndex.value = SyncedLyricsMatcher.findActiveLineIndex(_musicState.value.lyrics, clamped)
        }
    }

    /**
     * Seeks playback directly to the timestamp of [lineIndex] in the active track's [SyncedLyrics].
     */
    fun seekToLyricLine(lineIndex: Int) {
        val targetMs = SyncedLyricsMatcher.seekPositionForLine(_musicState.value.lyrics, lineIndex) ?: return
        seekTo(targetMs)
    }

    fun toggleShuffle() {
        scope.launch(Dispatchers.Main.immediate) {
            val next = !_musicState.value.isShuffled
            exoPlayer?.shuffleModeEnabled = next
            _musicState.update { it.copy(isShuffled = next) }
        }
    }

    fun cycleRepeatMode() {
        val next = when (_musicState.value.repeatMode) {
            MusicRepeatMode.OFF -> MusicRepeatMode.ALL
            MusicRepeatMode.ALL -> MusicRepeatMode.ONE
            MusicRepeatMode.ONE -> MusicRepeatMode.OFF
        }
        setRepeatMode(next)
    }

    fun setRepeatMode(mode: MusicRepeatMode) {
        scope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.repeatMode = when (mode) {
                MusicRepeatMode.OFF -> Player.REPEAT_MODE_OFF
                MusicRepeatMode.ALL -> Player.REPEAT_MODE_ALL
                MusicRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
            _musicState.update { it.copy(repeatMode = mode) }
        }
    }

    fun setVisualizerEnabled(enabled: Boolean) {
        visualizerEnabled = enabled
        scope.launch(Dispatchers.Main.immediate) {
            if (enabled) {
                exoPlayer?.let { visualizerEngine.attach(it.audioSessionId) }
            } else {
                visualizerEngine.detach()
                _musicState.update { it.copy(visualizerBands = emptyList()) }
            }
        }
    }

    fun stop() {
        tickerJob?.cancel()
        lyricsFetchJob?.cancel()
        visualizerEngine.detach()
        scope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.stop()
            exoPlayer?.clearMediaItems()
        }
        _activeLyricIndex.value = -1
        _isNowPlayingVisible.value = false
        _musicState.value = MusicPlayerState()
    }

    fun release() {
        stop()
        scope.launch(Dispatchers.Main.immediate) {
            exoPlayer?.let { player ->
                player.removeListener(playerListener)
                runCatching { player.release() }
            }
            exoPlayer = null
        }
    }

    private fun startLyricsAndVisualizerTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val player = exoPlayer
                val state = _musicState.value
                if (player == null || state.currentTrack == null) {
                    _isNowPlayingVisible.value = false
                    break
                }

                val posMs = player.currentPosition.coerceAtLeast(0L)
                val durMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L }
                    ?: state.durationMs
                val playing = player.isPlaying

                // 150ms Synced Lyrics ticker
                val lyricIdx = SyncedLyricsMatcher.findActiveLineIndex(state.lyrics, posMs)
                if (_activeLyricIndex.value != lyricIdx) {
                    _activeLyricIndex.value = lyricIdx
                }

                // 96-bar Audio Visualizer spectrum (real Visualizer API or graceful synthetic fallback)
                val bands = if (visualizerEnabled) {
                    visualizerEngine.sampleBands(isPlaying = playing, positionMs = posMs)
                } else {
                    emptyList()
                }

                // Wholphin parity: hide Now Playing nav item 2 hours after pausing
                val pausedAt = state.lastPausedEpochMs
                val stillVisible = playing ||
                    pausedAt == null ||
                    (System.currentTimeMillis() - pausedAt) < NOW_PLAYING_PAUSE_HIDE_MS
                if (_isNowPlayingVisible.value != stillVisible) {
                    _isNowPlayingVisible.value = stillVisible
                }

                _musicState.update {
                    it.copy(
                        positionMs = posMs,
                        durationMs = durMs,
                        isPlaying = playing,
                        isBuffering = player.playbackState == Player.STATE_BUFFERING,
                        visualizerBands = bands,
                    )
                }

                delay(LYRICS_AND_VISUALIZER_TICK_MS)
            }
        }
    }

    private fun loadLyricsForTrack(track: MusicTrack) {
        lyricsFetchJob?.cancel()
        val cached = lyricsCache[track.id]
        if (cached != null) {
            _musicState.update { it.copy(lyrics = cached) }
            return
        }
        lyricsFetchJob = scope.launch(Dispatchers.IO) {
            val fetched = (musicRepository.getSyncedLyrics(track.id) as? AppResult.Success)?.data
            if (fetched != null) {
                lyricsCache[track.id] = fetched
                withContext(Dispatchers.Main.immediate) {
                    if (_musicState.value.currentTrack?.id == track.id) {
                        _musicState.update { it.copy(lyrics = fetched) }
                        val pos = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: 0L
                        _activeLyricIndex.value = SyncedLyricsMatcher.findActiveLineIndex(fetched, pos)
                    }
                }
            }
        }
    }

    private fun syncStateFromPlayer() {
        val player = exoPlayer ?: return
        val playing = player.isPlaying
        val buffering = player.playbackState == Player.STATE_BUFFERING
        _musicState.update { state ->
            state.copy(
                isPlaying = playing,
                isBuffering = buffering,
                positionMs = player.currentPosition.coerceAtLeast(0L),
                durationMs = player.duration.takeIf { it != C.TIME_UNSET && it > 0L } ?: state.durationMs,
                lastPausedEpochMs = if (playing) null else state.lastPausedEpochMs ?: System.currentTimeMillis(),
            )
        }
    }

    private fun MusicTrack.toMedia3Item(): Media3Item {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(displayArtist)
            .setAlbumTitle(albumName)
            .setAlbumArtist(albumArtist)
            .setArtworkUri(artworkUrl?.let { Uri.parse(it) })
            .build()
        return Media3Item.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(streamUrl.orEmpty()))
            .setMediaMetadata(metadata)
            .build()
    }

    companion object {
        const val LYRICS_AND_VISUALIZER_TICK_MS = 150L
        const val INSTANT_MIX_DEFAULT_LIMIT = 200
        const val NOW_PLAYING_PAUSE_HIDE_MS = 2L * 60L * 60L * 1000L // 2 hours (Wholphin parity)
        private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L
    }
}
