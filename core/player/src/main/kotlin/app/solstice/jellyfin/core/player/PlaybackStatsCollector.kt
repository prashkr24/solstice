package app.solstice.jellyfin.core.player

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import app.solstice.jellyfin.core.model.PlayMethod
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.VideoRangeType
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Collects live "Stats for Nerds" telemetry for both ExoPlayer (via [AnalyticsListener])
 * and MPV/External backends, reporting codecs, HW/SW decoder names, resolution, FPS,
 * dropped frames, HDR range, play method, audio passthrough, throughput, and heap usage.
 */
@Singleton
@UnstableApi
class PlaybackStatsCollector @Inject constructor() {

    @Volatile
    private var videoDecoderName: String? = null

    @Volatile
    private var audioDecoderName: String? = null

    @Volatile
    private var latestBandwidthBps: Long? = null

    private val totalDroppedFrames = AtomicLong(0L)

    fun reset() {
        videoDecoderName = null
        audioDecoderName = null
        latestBandwidthBps = null
        totalDroppedFrames.set(0L)
    }

    /**
     * Creates a Media3 [AnalyticsListener] to attach to an active [ExoPlayer] instance.
     */
    fun createAnalyticsListener(): AnalyticsListener = object : AnalyticsListener {
        override fun onVideoDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            videoDecoderName = decoderName
        }

        override fun onAudioDecoderInitialized(
            eventTime: AnalyticsListener.EventTime,
            decoderName: String,
            initializedTimestampMs: Long,
            initializationDurationMs: Long,
        ) {
            audioDecoderName = decoderName
        }

        override fun onDroppedVideoFrames(
            eventTime: AnalyticsListener.EventTime,
            droppedFrames: Int,
            elapsedMs: Long,
        ) {
            if (droppedFrames > 0) {
                totalDroppedFrames.addAndGet(droppedFrames.toLong())
            }
        }

        override fun onBandwidthEstimate(
            eventTime: AnalyticsListener.EventTime,
            totalLoadTimeMs: Int,
            totalBytesLoaded: Long,
            bitrateEstimate: Long,
        ) {
            if (bitrateEstimate > 0L) {
                latestBandwidthBps = bitrateEstimate
            }
        }
    }

    /**
     * Captures a fresh [PlaybackStats] snapshot from an active [ExoPlayer], merged with
     * Jellyfin's [StreamChoice] metadata and optional backend fallback label.
     */
    fun collectFromExoPlayer(
        player: ExoPlayer,
        streamChoice: StreamChoice?,
        engineType: PlaybackEngineType,
        displayModeSummary: String? = null,
        backendNote: String? = null,
    ): PlaybackStats {
        val videoFormat: Format? = player.videoFormat
        val audioFormat: Format? = player.audioFormat
        val videoSize: VideoSize = player.videoSize
        val sourceVideo = streamChoice?.mediaSource?.videoStream
        val sourceAudio = streamChoice?.mediaSource?.audioStreams?.firstOrNull {
            it.index == streamChoice.audioStreamIndex
        } ?: streamChoice?.mediaSource?.audioStreams?.firstOrNull()

        val width = videoFormat?.width?.takeIf { it > 0 }
            ?: videoSize.width.takeIf { it > 0 }
            ?: sourceVideo?.width
        val height = videoFormat?.height?.takeIf { it > 0 }
            ?: videoSize.height.takeIf { it > 0 }
            ?: sourceVideo?.height
        val fps = videoFormat?.frameRate?.takeIf { it > 0f }
            ?: sourceVideo?.realFrameRate
            ?: sourceVideo?.averageFrameRate

        val vCodec = normalizeCodecLabel(videoFormat?.sampleMimeType, videoFormat?.codecs)
            ?: sourceVideo?.codec?.uppercase()
        val aCodec = normalizeCodecLabel(audioFormat?.sampleMimeType, audioFormat?.codecs)
            ?: sourceAudio?.codec?.uppercase()

        val activeVideoDecoder = videoDecoderName ?: backendNote
        val isHwDecoder = videoDecoderName?.let { !isSoftwareDecoderName(it) }
        val audioPassthrough = detectAudioPassthrough(audioFormat, audioDecoderName)

        val playMethod = streamChoice?.playMethod ?: PlayMethod.DIRECT_PLAY
        val videoRange = detectVideoRange(videoFormat, sourceVideo?.videoRangeType)

        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val bufferedPositionMs = player.bufferedPosition.coerceAtLeast(positionMs)
        val bufferDurationMs = (bufferedPositionMs - positionMs).coerceAtLeast(0L)

        val runtime = Runtime.getRuntime()
        val usedHeapMb = ((runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L)).toInt()

        val decoderDisplay = when {
            activeVideoDecoder != null && backendNote != null && activeVideoDecoder != backendNote ->
                "$activeVideoDecoder ($backendNote)"
            else -> activeVideoDecoder
        }

        return PlaybackStats(
            engineType = engineType,
            playMethod = playMethod,
            videoCodec = vCodec,
            videoDecoderName = decoderDisplay,
            isHardwareVideoDecoder = isHwDecoder,
            videoWidth = width,
            videoHeight = height,
            videoFps = fps,
            videoBitrateBps = videoFormat?.bitrate?.takeIf { it > 0 }?.toLong()
                ?: sourceVideo?.bitRateBps?.toLong()
                ?: streamChoice?.mediaSource?.bitRateBps?.toLong(),
            videoRangeType = videoRange,
            displayModeSummary = displayModeSummary,
            audioCodec = aCodec,
            audioDecoderName = audioDecoderName,
            audioChannels = audioFormat?.channelCount?.takeIf { it > 0 } ?: sourceAudio?.channels,
            audioSampleRateHz = audioFormat?.sampleRate?.takeIf { it > 0 } ?: sourceAudio?.sampleRateHz,
            audioBitrateBps = audioFormat?.bitrate?.takeIf { it > 0 }?.toLong()
                ?: sourceAudio?.bitRateBps?.toLong(),
            audioPassthrough = audioPassthrough,
            droppedFrames = totalDroppedFrames.get(),
            bufferDurationMs = bufferDurationMs,
            networkThroughputBps = latestBandwidthBps,
            appHeapUsedMb = usedHeapMb,
            transcodeReasons = streamChoice?.transcodeReasons.orEmpty(),
            transcodeContainer = if (playMethod == PlayMethod.TRANSCODE) {
                streamChoice?.mediaSource?.container ?: "hls"
            } else {
                streamChoice?.mediaSource?.container
            },
            isVideoDirect = playMethod == PlayMethod.DIRECT_PLAY || playMethod == PlayMethod.DIRECT_STREAM,
            isAudioDirect = playMethod == PlayMethod.DIRECT_PLAY,
        )
    }

    private fun detectVideoRange(format: Format?, sourceRange: VideoRangeType?): VideoRangeType {
        if (sourceRange != null && sourceRange != VideoRangeType.UNKNOWN && sourceRange != VideoRangeType.SDR) {
            return sourceRange
        }
        val colorInfo = format?.colorInfo
        if (format?.sampleMimeType == MimeTypes.VIDEO_DOLBY_VISION) {
            return VideoRangeType.DOVI
        }
        return when (colorInfo?.colorTransfer) {
            C.COLOR_TRANSFER_ST2084 -> VideoRangeType.HDR10
            C.COLOR_TRANSFER_HLG -> VideoRangeType.HLG
            else -> sourceRange ?: VideoRangeType.SDR
        }
    }

    private fun detectAudioPassthrough(audioFormat: Format?, decoderName: String?): Boolean {
        val mime = audioFormat?.sampleMimeType ?: return false
        val isCompressedBitstream = mime in PASSTHROUGH_MIMES
        if (!isCompressedBitstream) return false
        // When Android AudioTrack passes through compressed bitstreams, no PCM software decoder runs
        return decoderName.isNullOrBlank() || !isSoftwareDecoderName(decoderName)
    }

    private fun isSoftwareDecoderName(decoderName: String): Boolean {
        val lower = decoderName.lowercase()
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.startsWith("c2.google.") ||
            lower.contains("ffmpeg") ||
            lower.contains("dav1d") ||
            lower.contains("libgav1") ||
            lower.contains("sw")
    }

    private fun normalizeCodecLabel(mimeType: String?, codecs: String?): String? = when (mimeType) {
        MimeTypes.VIDEO_H264 -> "H.264 / AVC"
        MimeTypes.VIDEO_H265 -> "H.265 / HEVC"
        MimeTypes.VIDEO_AV1 -> "AV1"
        MimeTypes.VIDEO_VP9 -> "VP9"
        MimeTypes.VIDEO_VP8 -> "VP8"
        MimeTypes.VIDEO_DOLBY_VISION -> "Dolby Vision"
        MimeTypes.VIDEO_MPEG2 -> "MPEG-2"
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC-3"
        MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
        MimeTypes.AUDIO_E_AC3_JOC -> "E-AC-3 Atmos"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_DTS -> "DTS"
        MimeTypes.AUDIO_DTS_HD -> "DTS-HD"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.AUDIO_RAW -> "PCM"
        else -> codecs?.uppercase() ?: mimeType?.substringAfter('/')?.uppercase()
    }

    companion object {
        private val PASSTHROUGH_MIMES = setOf(
            MimeTypes.AUDIO_AC3,
            MimeTypes.AUDIO_E_AC3,
            MimeTypes.AUDIO_E_AC3_JOC,
            MimeTypes.AUDIO_DTS,
            MimeTypes.AUDIO_DTS_HD,
            MimeTypes.AUDIO_TRUEHD,
        )
    }
}
