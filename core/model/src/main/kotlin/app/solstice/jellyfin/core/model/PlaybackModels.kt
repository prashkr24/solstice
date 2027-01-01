package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PlaybackEngineType {
    EXO_PLAYER,
    MPV,
    EXTERNAL_PLAYER,
    AUTO_PREFER_MPV,
}

@Serializable
enum class PlayMethod {
    DIRECT_PLAY,
    DIRECT_STREAM,
    TRANSCODE,
    EXTERNAL,
}

@Serializable
enum class VideoContentScale {
    FIT,
    NONE,
    CROP,
    FILL,
    FILL_WIDTH,
    FILL_HEIGHT,
}

@Serializable
enum class TrackSelectionSource {
    ITEM_SAVED,
    SERIES_RULE,
    USER_PROFILE,
    SERVER_DEFAULT,
    USER_MANUAL,
}

@Serializable
data class ExternalPlayerApp(
    val name: String,
    val componentIdentifier: String,
    val packageName: String = "",
)

@Serializable
data class PlaybackTrackSelection(
    val mediaSourceId: String? = null,
    val audioStreamIndex: Int? = null,
    val subtitleStreamIndex: Int? = null,
    val subtitlesEnabled: Boolean = true,
    val subtitleDelayMs: Long = 0L,
    val audioSelectionSource: TrackSelectionSource = TrackSelectionSource.SERVER_DEFAULT,
    val subtitleSelectionSource: TrackSelectionSource = TrackSelectionSource.SERVER_DEFAULT,
)

@Serializable
data class ExternalSubtitleTrack(
    val streamIndex: Int,
    val url: String,
    val mimeType: String,
    val language: String? = null,
    val label: String? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
)

@Serializable
data class StreamChoice(
    val itemId: String,
    val mediaSource: MediaSourceInfo,
    val streamUrl: String,
    val playMethod: PlayMethod,
    val playSessionId: String? = null,
    val liveStreamId: String? = null,
    val audioStreamIndex: Int? = null,
    val subtitleStreamIndex: Int? = null,
    val externalSubtitles: List<ExternalSubtitleTrack> = emptyList(),
    val transcodeReasons: List<String> = emptyList(),
    val mimeType: String? = null,
)

/**
 * Full "Stats for Nerds" telemetry snapshot for ExoPlayer and MPV.
 */
@Serializable
data class PlaybackStats(
    val engineType: PlaybackEngineType = PlaybackEngineType.EXO_PLAYER,
    val playMethod: PlayMethod = PlayMethod.DIRECT_PLAY,
    val videoCodec: String? = null,
    val videoDecoderName: String? = null,
    val isHardwareVideoDecoder: Boolean? = null,
    val videoWidth: Int? = null,
    val videoHeight: Int? = null,
    val videoFps: Float? = null,
    val videoBitrateBps: Long? = null,
    val videoRangeType: VideoRangeType = VideoRangeType.SDR,
    val displayModeSummary: String? = null,
    val audioCodec: String? = null,
    val audioDecoderName: String? = null,
    val audioChannels: Int? = null,
    val audioSampleRateHz: Int? = null,
    val audioBitrateBps: Long? = null,
    val audioPassthrough: Boolean = false,
    val droppedFrames: Long = 0L,
    val bufferDurationMs: Long = 0L,
    val networkThroughputBps: Long? = null,
    val appHeapUsedMb: Int? = null,
    val transcodeReasons: List<String> = emptyList(),
    val transcodeHardwareAccel: String? = null,
    val transcodeContainer: String? = null,
    val isVideoDirect: Boolean = true,
    val isAudioDirect: Boolean = true,
) {
    val resolutionLabel: String?
        get() = if (videoWidth != null && videoHeight != null) "${videoWidth}×${videoHeight}" else null
}

@Serializable
enum class SubtitleEdgeStyle {
    NONE,
    OUTLINE,
    DROP_SHADOW,
}

@Serializable
enum class SubtitleBackgroundStyle {
    NONE,
    WRAP,
    BOXED,
}

/**
 * All 13 Wholphin subtitle styling parameters (plus separate HDR toggle).
 */
@Serializable
data class SubtitleStyleConfig(
    val fontSizeSp: Int = 24,
    val fontColorRgb: Int = 0xFFFFFF,
    val fontBold: Boolean = false,
    val fontItalic: Boolean = false,
    val fontOpacityPercent: Int = 100,
    val edgeStyle: SubtitleEdgeStyle = SubtitleEdgeStyle.OUTLINE,
    val edgeColorRgb: Int = 0x000000,
    val edgeThicknessHalfDp: Int = 4, // 1..32 -> 0.5dp..16.0dp (default 2.0dp)
    val backgroundStyle: SubtitleBackgroundStyle = SubtitleBackgroundStyle.NONE,
    val backgroundColorRgb: Int = 0x000000,
    val backgroundOpacityPercent: Int = 50,
    val bottomMarginPercent: Int = 8,
    val imageSubtitleOpacityPercent: Int = 100,
    val useSeparateHdrStyle: Boolean = false,
) {
    val edgeThicknessDp: Float
        get() = edgeThicknessHalfDp / 2f
}

@Serializable
data class SubtitleSearchResult(
    val id: String,
    val name: String,
    val language: String? = null,
    val format: String? = null,
    val author: String? = null,
    val comment: String? = null,
    val communityRating: Float? = null,
    val downloadCount: Int? = null,
    val isHashMatch: Boolean = false,
    val isForced: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val providerName: String? = null,
)

/**
 * Real-time OpenGL / image filter state persisted per item or album.
 */
@Serializable
data class VideoFilterConfig(
    val rotationDegrees: Int = 0,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val hueDegrees: Float = 0f,
    val redScale: Float = 1f,
    val greenScale: Float = 1f,
    val blueScale: Float = 1f,
    val gaussianBlurRadius: Float = 0f,
) {
    val isIdentity: Boolean
        get() = rotationDegrees % 360 == 0 &&
            brightness == 0f &&
            contrast == 1f &&
            saturation == 1f &&
            hueDegrees == 0f &&
            redScale == 1f &&
            greenScale == 1f &&
            blueScale == 1f &&
            gaussianBlurRadius == 0f
}

@Serializable
data class ActiveSkipSegment(
    val segment: MediaSegment,
    val behavior: SkipSegmentBehavior,
    val autoSkipRemainingSeconds: Int? = null,
)

@Serializable
data class NextUpState(
    val nextItem: MediaItem,
    val remainingSeconds: Int,
    val totalCountdownSeconds: Int,
    val isTriggeredByCredits: Boolean = false,
    val isAutoPlayEnabled: Boolean = true,
    val isSuppressedByPassOut: Boolean = false,
)

@Serializable
data class PlaybackState(
    val item: MediaItem? = null,
    val queue: List<MediaItem> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isEnded: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val contentScale: VideoContentScale = VideoContentScale.FIT,
    val engineType: PlaybackEngineType = PlaybackEngineType.EXO_PLAYER,
    val streamChoice: StreamChoice? = null,
    val trackSelection: PlaybackTrackSelection = PlaybackTrackSelection(),
    val activeSkipSegment: ActiveSkipSegment? = null,
    val nextUpState: NextUpState? = null,
    val stats: PlaybackStats = PlaybackStats(),
    val videoFilter: VideoFilterConfig = VideoFilterConfig(),
    val chapters: List<ChapterInfo> = emptyList(),
    val mediaSegments: List<MediaSegment> = emptyList(),
    val isCinemaIntro: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasNextInQueue: Boolean
        get() = queueIndex in 0 until (queue.size - 1)

    val hasPreviousInQueue: Boolean
        get() = queueIndex > 0 && queue.isNotEmpty()
}

// --- Music & Audio Models ---

@Serializable
data class MusicTrack(
    val id: String,
    val title: String,
    val artists: List<String> = emptyList(),
    val albumArtist: String? = null,
    val albumId: String? = null,
    val albumName: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val durationMs: Long = 0L,
    val streamUrl: String? = null,
    val artworkUrl: String? = null,
    val backdropUrls: List<String> = emptyList(),
    val hasLyrics: Boolean = false,
    val isFavorite: Boolean = false,
) {
    val displayArtist: String
        get() = artists.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: albumArtist.orEmpty()
}

@Serializable
data class SyncedLyricLine(
    val startMs: Long?,
    val text: String,
)

@Serializable
data class SyncedLyrics(
    val trackId: String,
    val offsetMs: Long = 0L,
    val isSynced: Boolean = false,
    val lines: List<SyncedLyricLine> = emptyList(),
)

@Serializable
enum class MusicRepeatMode {
    OFF,
    ALL,
    ONE,
}

@Serializable
data class MusicPlayerState(
    val currentTrack: MusicTrack? = null,
    val queue: List<MusicTrack> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isShuffled: Boolean = false,
    val repeatMode: MusicRepeatMode = MusicRepeatMode.OFF,
    val lyrics: SyncedLyrics? = null,
    val visualizerBands: List<Float> = emptyList(),
    val lastPausedEpochMs: Long? = null,
    val errorMessage: String? = null,
) {
    val isActive: Boolean
        get() = currentTrack != null
}

// --- Photos & Home Videos Slideshow Models ---

@Serializable
data class PhotoItem(
    val id: String,
    val name: String,
    val parentId: String? = null,
    val thumbnailUrl: String? = null,
    val fullResolutionUrl: String? = null,
    val isVideo: Boolean = false,
    val dateTakenEpochMs: Long? = null,
    val width: Int? = null,
    val height: Int? = null,
    val cameraModel: String? = null,
    val isFavorite: Boolean = false,
)

@Serializable
data class PhotoFilterState(
    val itemFilter: VideoFilterConfig = VideoFilterConfig(),
    val albumFilter: VideoFilterConfig = VideoFilterConfig(),
    val isSlideshowPlaying: Boolean = false,
    val slideshowDurationMs: Long = 5_000L,
    val playVideosInSlideshow: Boolean = false,
)
