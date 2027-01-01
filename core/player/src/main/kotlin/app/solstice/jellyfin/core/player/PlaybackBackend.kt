package app.solstice.jellyfin.core.player

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.core.model.VideoFilterConfig

/**
 * Immutable request passed to a [PlaybackBackend] when preparing an item for playback.
 */
data class BackendPlaybackRequest(
    val item: MediaItem,
    val streamChoice: StreamChoice,
    val startPositionMs: Long,
    val preferences: PlaybackPreferences,
    val experimental: ExperimentalPreferences,
    val subtitleStyle: SubtitleStyleConfig,
    val hdrSubtitleStyle: SubtitleStyleConfig,
    val videoFilter: VideoFilterConfig = VideoFilterConfig(),
    val headers: Map<String, String> = emptyMap(),
)

/**
 * Callbacks emitted by an active [PlaybackBackend] back to [SolsticePlaybackController].
 */
interface PlaybackBackendListener {
    fun onPlaybackStateChanged(isPlaying: Boolean, isBuffering: Boolean, isEnded: Boolean)
    fun onVideoSizeChanged(width: Int, height: Int, fps: Float?)
    fun onTracksChanged(audioStreamIndex: Int?, subtitleStreamIndex: Int?)
    fun onPlaybackError(message: String, cause: Throwable?, isFatal: Boolean)
}

/**
 * Pluggable media playback backend contract supporting Media3/ExoPlayer, libmpv (with
 * graceful ExoPlayer fallback), and future native renderers under a unified controller.
 */
@UnstableApi
interface PlaybackBackend {
    val engineType: PlaybackEngineType
    val backendLabel: String
    val isAvailable: Boolean
    val activePlayer: Player?

    fun setListener(listener: PlaybackBackendListener?)
    fun prepare(request: BackendPlaybackRequest)
    fun play()
    fun pause()
    fun stop()
    fun seekTo(positionMs: Long)
    fun setPlaybackSpeed(speed: Float)
    fun selectAudioTrack(streamIndex: Int?, language: String? = null)
    fun selectSubtitleTrack(streamIndex: Int?, enabled: Boolean, language: String? = null)
    fun setSubtitleDelayMs(delayMs: Long)
    fun setVideoFilter(filter: VideoFilterConfig)
    fun applySubtitleStyle(style: SubtitleStyleConfig, isHdrContent: Boolean)
    fun bindSubtitleView(subtitleView: SubtitleView, style: SubtitleStyleConfig)
    fun getCurrentPositionMs(): Long
    fun getDurationMs(): Long
    fun getBufferedPositionMs(): Long
    fun isPlaying(): Boolean
    fun collectLiveStats(streamChoice: StreamChoice?, displayModeSummary: String?): PlaybackStats
    fun release()
}

/**
 * Resolves the concrete engine to use for a media item based on user preference,
 * HDR/4K auto-routing (`AUTO_PREFER_MPV`), and optional native `libmpv` availability.
 */
object PlaybackBackendSelector {

    data class Selection(
        val resolvedEngine: PlaybackEngineType,
        val fallbackNotice: String? = null,
    )

    fun select(
        requested: PlaybackEngineType,
        item: MediaItem,
        isMpvAvailable: Boolean,
    ): Selection = when (requested) {
        PlaybackEngineType.EXO_PLAYER -> Selection(PlaybackEngineType.EXO_PLAYER)
        PlaybackEngineType.EXTERNAL_PLAYER -> Selection(PlaybackEngineType.EXTERNAL_PLAYER)
        PlaybackEngineType.MPV -> {
            if (isMpvAvailable) {
                Selection(PlaybackEngineType.MPV)
            } else {
                Selection(
                    resolvedEngine = PlaybackEngineType.EXO_PLAYER,
                    fallbackNotice = "MPV unavailable (libmpv AAR not bundled) — using ExoPlayer",
                )
            }
        }
        PlaybackEngineType.AUTO_PREFER_MPV -> {
            // Wholphin parity: route HDR or 4K content to ExoPlayer for native hardware HDR/DV pipeline
            if (item.isHdr || item.is4k) {
                Selection(
                    resolvedEngine = PlaybackEngineType.EXO_PLAYER,
                    fallbackNotice = "Auto-routed HDR/4K stream to ExoPlayer",
                )
            } else if (isMpvAvailable) {
                Selection(PlaybackEngineType.MPV)
            } else {
                Selection(
                    resolvedEngine = PlaybackEngineType.EXO_PLAYER,
                    fallbackNotice = "MPV unavailable (libmpv AAR not bundled) — using ExoPlayer",
                )
            }
        }
    }
}
