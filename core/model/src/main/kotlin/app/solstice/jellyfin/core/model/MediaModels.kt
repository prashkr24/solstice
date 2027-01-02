package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

const val TICKS_PER_MILLISECOND: Long = 10_000L
const val TICKS_PER_SECOND: Long = 10_000_000L

@Serializable
enum class MediaType {
    MOVIE,
    SERIES,
    SEASON,
    EPISODE,
    BOX_SET,
    PLAYLIST,
    MUSIC_ALBUM,
    MUSIC_ARTIST,
    AUDIO,
    PHOTO,
    HOME_VIDEO,
    LIVE_TV_CHANNEL,
    LIVE_TV_PROGRAM,
    FOLDER,
    PERSON,
    GENRE,
    STUDIO,
    UNKNOWN,
}

@Serializable
enum class MediaStreamType {
    VIDEO,
    AUDIO,
    SUBTITLE,
    EMBEDDED_IMAGE,
    DATA,
}

@Serializable
enum class VideoRangeType {
    SDR,
    HDR10,
    HDR10_PLUS,
    HLG,
    DOVI,
    DOVI_WITH_HDR10,
    DOVI_WITH_HLG,
    DOVI_WITH_SDR,
    DOVI_WITH_EL,
    DOVI_WITH_HDR10_PLUS,
    DOVI_WITH_EL_HDR10_PLUS,
    DOVI_INVALID,
    UNKNOWN,
}

@Serializable
enum class SubtitleDeliveryMethod {
    EMBED,
    EXTERNAL,
    ENCODE,
    HLS,
    DROP,
}

@Serializable
enum class MediaSegmentType {
    INTRO,
    OUTRO,
    RECAP,
    PREVIEW,
    COMMERCIAL,
    UNKNOWN,
}

@Serializable
enum class ExtraType {
    TRAILER,
    BEHIND_THE_SCENES,
    DELETED_SCENE,
    INTERVIEW,
    SCENE,
    SAMPLE,
    THEME_SONG,
    THEME_VIDEO,
    FEATURETTE,
    SHORT,
    CLIP,
    UNKNOWN,
}

@Serializable
data class MediaStreamInfo(
    val index: Int,
    val type: MediaStreamType,
    val codec: String? = null,
    val profile: String? = null,
    val language: String? = null,
    val displayTitle: String? = null,
    val title: String? = null,
    val width: Int? = null,
    val height: Int? = null,
    val aspectRatio: String? = null,
    val averageFrameRate: Float? = null,
    val realFrameRate: Float? = null,
    val bitRateBps: Int? = null,
    val bitDepth: Int? = null,
    val videoRangeType: VideoRangeType = VideoRangeType.SDR,
    val channels: Int? = null,
    val channelLayout: String? = null,
    val sampleRateHz: Int? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
    val isHearingImpaired: Boolean = false,
    val isExternal: Boolean = false,
    val deliveryMethod: SubtitleDeliveryMethod? = null,
    val deliveryUrl: String? = null,
    val path: String? = null,
) {
    val isHdr: Boolean
        get() = videoRangeType != VideoRangeType.SDR && videoRangeType != VideoRangeType.UNKNOWN

    val isDolbyVision: Boolean
        get() = videoRangeType.name.startsWith("DOVI")
}

@Serializable
data class MediaSourceInfo(
    val id: String,
    val name: String,
    val container: String? = null,
    val path: String? = null,
    val sizeBytes: Long? = null,
    val bitRateBps: Int? = null,
    val runTimeTicks: Long? = null,
    val supportsDirectPlay: Boolean = false,
    val supportsDirectStream: Boolean = false,
    val supportsTranscoding: Boolean = false,
    val isRemote: Boolean = false,
    val mediaStreams: List<MediaStreamInfo> = emptyList(),
    val defaultAudioStreamIndex: Int? = null,
    val defaultSubtitleStreamIndex: Int? = null,
    val eTag: String? = null,
    val liveStreamId: String? = null,
    val transcodingUrl: String? = null,
) {
    val videoStream: MediaStreamInfo?
        get() = mediaStreams.firstOrNull { it.type == MediaStreamType.VIDEO }

    val audioStreams: List<MediaStreamInfo>
        get() = mediaStreams.filter { it.type == MediaStreamType.AUDIO }

    val subtitleStreams: List<MediaStreamInfo>
        get() = mediaStreams.filter { it.type == MediaStreamType.SUBTITLE }
}

@Serializable
data class ChapterInfo(
    val index: Int,
    val name: String,
    val startPositionTicks: Long,
    val imageUrl: String? = null,
) {
    val startPositionMs: Long
        get() = startPositionTicks.coerceAtLeast(0L) / TICKS_PER_MILLISECOND
}

/**
 * Sanitizes chapter markers returned by Jellyfin servers and embedded media containers:
 * - Drops negative timestamps and out-of-bounds chapters (`startPositionTicks >= runTimeTicks`),
 *   preventing malformed container chapters (e.g. `8:20:00` on a `1h 46m` film) from displaying
 *   bogus timestamps or seeking past EOF.
 * - Sorts chronologically and deduplicates identical start timestamps.
 * - Hides a lone `00:00` placeholder chapter when no real subsequent chapters exist.
 */
fun sanitizeChapters(
    chapters: List<ChapterInfo>,
    runTimeTicks: Long?,
): List<ChapterInfo> {
    if (chapters.isEmpty()) return emptyList()
    val validRuntime = runTimeTicks?.takeIf { it > 0L }
    val filtered = chapters
        .filter { ch ->
            ch.startPositionTicks >= 0L &&
                (validRuntime == null || ch.startPositionTicks < validRuntime)
        }
        .sortedBy { it.startPositionTicks }
        .distinctBy { it.startPositionTicks }
    if (filtered.size == 1 && filtered.first().startPositionTicks == 0L) {
        return emptyList()
    }
    return filtered.mapIndexed { displayIdx, ch ->
        if (ch.name.isBlank()) ch.copy(name = "Chapter ${displayIdx + 1}") else ch
    }
}

@Serializable
data class MediaSegment(
    val id: String,
    val itemId: String,
    val type: MediaSegmentType,
    val startTicks: Long,
    val endTicks: Long,
) {
    val startMs: Long
        get() = startTicks / 10_000L

    val endMs: Long
        get() = endTicks / 10_000L
}

@Serializable
data class TrickplayInfo(
    val width: Int,
    val height: Int,
    val tileWidth: Int,
    val tileHeight: Int,
    val thumbnailCount: Int,
    val intervalMs: Int,
    val bandwidth: Int = 0,
    val mediaSourceId: String? = null,
) {
    val tilesPerSheet: Int
        get() = (tileWidth * tileHeight).coerceAtLeast(1)

    fun sheetIndexFor(positionMs: Long): Int {
        if (intervalMs <= 0) return 0
        val globalIndex = (positionMs.coerceAtLeast(0L) / intervalMs).toInt()
            .coerceIn(0, (thumbnailCount - 1).coerceAtLeast(0))
        return globalIndex / tilesPerSheet
    }

    fun tileCoordinatesFor(positionMs: Long): Pair<Int, Int> {
        if (intervalMs <= 0 || tileWidth <= 0) return 0 to 0
        val globalIndex = (positionMs.coerceAtLeast(0L) / intervalMs).toInt()
            .coerceIn(0, (thumbnailCount - 1).coerceAtLeast(0))
        val localIndex = globalIndex % tilesPerSheet
        val col = localIndex % tileWidth
        val row = localIndex / tileWidth
        return col to row
    }
}

@Serializable
data class ExternalUrl(
    val name: String,
    val url: String,
)

@Serializable
data class PersonCredit(
    val id: String,
    val name: String,
    val role: String? = null,
    val type: String? = null,
    val imageUrl: String? = null,
    val isFavorite: Boolean = false,
    val birthDate: String? = null,
    val deathDate: String? = null,
    val birthPlace: String? = null,
    val biography: String? = null,
)

@Serializable
data class UserItemData(
    val played: Boolean = false,
    val playbackPositionTicks: Long = 0L,
    val isFavorite: Boolean = false,
    val unplayedItemCount: Int? = null,
    val playedPercentage: Double? = null,
    val playCount: Int = 0,
    val lastPlayedEpochMs: Long? = null,
) {
    val playbackPositionMs: Long
        get() = playbackPositionTicks / 10_000L

    val hasResumePosition: Boolean
        get() = playbackPositionTicks > 0L
}

@Serializable
data class TrailerInfo(
    val id: String,
    val name: String,
    val url: String? = null,
    val isLocal: Boolean = false,
    val localItemId: String? = null,
)

@Serializable
data class MediaItem(
    val id: String,
    val serverId: String? = null,
    val name: String,
    val originalTitle: String? = null,
    val sortName: String? = null,
    val type: MediaType,
    val collectionType: String? = null,
    val overview: String? = null,
    val tagline: String? = null,
    val productionYear: Int? = null,
    val premiereDate: String? = null,
    val endDate: String? = null,
    val runTimeTicks: Long? = null,
    val officialRating: String? = null,
    val communityRating: Float? = null,
    val criticRating: Float? = null,
    val primaryImageUrl: String? = null,
    val backdropImageUrl: String? = null,
    val thumbImageUrl: String? = null,
    val logoImageUrl: String? = null,
    val blurHash: String? = null,
    val genres: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val people: List<PersonCredit> = emptyList(),
    val seriesId: String? = null,
    val seriesName: String? = null,
    val seasonId: String? = null,
    val seasonName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val albumId: String? = null,
    val albumName: String? = null,
    val albumArtist: String? = null,
    val artists: List<String> = emptyList(),
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val parentId: String? = null,
    val childCount: Int? = null,
    val mediaSources: List<MediaSourceInfo> = emptyList(),
    val chapters: List<ChapterInfo> = emptyList(),
    val trickplay: TrickplayInfo? = null,
    val externalUrls: List<ExternalUrl> = emptyList(),
    val userData: UserItemData = UserItemData(),
    val extraType: ExtraType? = null,
    val canDelete: Boolean = false,
    val versionCount: Int = 1,
    val dateAddedEpochMs: Long? = null,
    val channelNumber: String? = null,
    val channelName: String? = null,
    val path: String? = null,
) {
    val runTimeMs: Long?
        get() = runTimeTicks?.div(TICKS_PER_MILLISECOND)

    val effectiveRunTimeTicks: Long?
        get() = runTimeTicks?.takeIf { it > 0L }
            ?: mediaSources.firstNotNullOfOrNull { it.runTimeTicks?.takeIf { r -> r > 0L } }

    val validChapters: List<ChapterInfo>
        get() = sanitizeChapters(chapters, effectiveRunTimeTicks)

    val progressFraction: Float
        get() {
            val pct = userData.playedPercentage
            if (pct != null) return (pct / 100.0).toFloat().coerceIn(0f, 1f)
            val total = runTimeTicks ?: return 0f
            if (total <= 0L) return 0f
            return (userData.playbackPositionTicks.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        }

    val is4k: Boolean
        get() = mediaSources.any { source ->
            val video = source.videoStream
            (video?.width ?: 0) >= 3800 || (video?.height ?: 0) >= 2100
        }

    val isHdr: Boolean
        get() = mediaSources.any { it.videoStream?.isHdr == true }

    val isDolbyVision: Boolean
        get() = mediaSources.any { it.videoStream?.isDolbyVision == true }
}

@Serializable
data class LibraryInfo(
    val id: String,
    val name: String,
    val collectionType: String? = null,
    val primaryImageUrl: String? = null,
    val itemCount: Int? = null,
    val isPinned: Boolean = true,
    val sortOrder: Int = 0,
    val isRecordingFolder: Boolean = false,
)

@Serializable
data class ItemDetailsBundle(
    val item: MediaItem,
    val seasons: List<MediaItem> = emptyList(),
    val episodes: List<MediaItem> = emptyList(),
    val nextUpEpisode: MediaItem? = null,
    val extras: List<MediaItem> = emptyList(),
    val trailers: List<TrailerInfo> = emptyList(),
    val themeSongUrls: List<String> = emptyList(),
    val memberCollections: List<MediaItem> = emptyList(),
    val similarItems: List<MediaItem> = emptyList(),
    val seerrSimilarItems: List<SeerrMediaItem> = emptyList(),
    val mediaSegments: List<MediaSegment> = emptyList(),
    val trackSelection: PlaybackTrackSelection? = null,
)
