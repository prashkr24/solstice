package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

/**
 * All 15 Wholphin Home Row configuration types.
 */
@Serializable
enum class HomeRowType {
    CONTINUE_WATCHING,
    NEXT_UP,
    CONTINUE_WATCHING_COMBINED,
    RECENTLY_ADDED,
    RECENTLY_RELEASED,
    GENRES,
    STUDIOS,
    FAVORITES,
    RECORDINGS,
    TV_PROGRAMS,
    TV_CHANNELS,
    SUGGESTIONS,
    BY_PARENT,
    GET_ITEMS,
    CUSTOM_ENDPOINT,
}

/**
 * All 5 Wholphin Home Settings synchronization sources.
 */
@Serializable
enum class HomeSyncSource {
    LOCAL,
    SERVER_PROFILE,
    PLUGIN,
    WEB_CONFIG,
    DEFAULT,
}

@Serializable
enum class ImageAspectRatio(val ratio: Float) {
    POSTER_2_3(2f / 3f),
    WIDE_16_9(16f / 9f),
    STANDARD_4_3(4f / 3f),
    SQUARE_1_1(1f),
}

@Serializable
enum class CardImageType {
    PRIMARY,
    THUMB,
    BACKDROP,
    LOGO,
}

@Serializable
enum class CardContentScale {
    FIT,
    CROP,
    FILL,
    FILL_WIDTH,
    FILL_HEIGHT,
    NONE,
}

@Serializable
data class RowViewOptions(
    val heightDp: Int = 216,
    val spacingDp: Int = 16,
    val aspectRatio: ImageAspectRatio = ImageAspectRatio.POSTER_2_3,
    val imageType: CardImageType = CardImageType.PRIMARY,
    val contentScale: CardContentScale = CardContentScale.CROP,
    val showTitles: Boolean = true,
    val useSeriesArtwork: Boolean = false,
    val episodeAspectRatio: ImageAspectRatio = ImageAspectRatio.WIDE_16_9,
    val episodeImageType: CardImageType = CardImageType.THUMB,
    val episodeContentScale: CardContentScale = CardContentScale.CROP,
)

@Serializable
data class HomeRowSpec(
    val id: String,
    val type: HomeRowType,
    val title: String,
    val parentId: String? = null,
    val collectionType: String? = null,
    val itemKindFilter: MediaType? = null,
    val customEndpointPath: String? = null,
    val sortOption: LibrarySortOption? = null,
    val filter: LibraryFilter? = null,
    val viewOptions: RowViewOptions = RowViewOptions(),
    val enabled: Boolean = true,
    val sortOrder: Int = 0,
)

@Serializable
data class HomeRowData(
    val spec: HomeRowSpec,
    val items: List<MediaItem> = emptyList(),
    val totalCount: Int = items.size,
    val isLoading: Boolean = false,
)

@Serializable
data class HomeFeedState(
    val heroItems: List<MediaItem> = emptyList(),
    val rows: List<HomeRowData> = emptyList(),
    val syncSource: HomeSyncSource = HomeSyncSource.DEFAULT,
    val isRefreshing: Boolean = false,
)

@Serializable
enum class VideoQualityFilter {
    UHD_4K,
    HD,
    SD,
    THREE_D,
    BLURAY,
    DVD,
}

@Serializable
enum class PlayedFilter {
    ALL,
    UNPLAYED,
    PLAYED,
}

/**
 * All 9 Wholphin library filter facets.
 */
@Serializable
data class LibraryFilter(
    val playedFilter: PlayedFilter = PlayedFilter.ALL,
    val favoritesOnly: Boolean = false,
    val genres: Set<String> = emptySet(),
    val studios: Set<String> = emptySet(),
    val minCommunityRating: Float? = null,
    val officialRatings: Set<String> = emptySet(),
    val videoTypes: Set<VideoQualityFilter> = emptySet(),
    val years: Set<Int> = emptySet(),
    val decades: Set<Int> = emptySet(),
) {
    val activeFilterCount: Int
        get() = listOf(
            playedFilter != PlayedFilter.ALL,
            favoritesOnly,
            genres.isNotEmpty(),
            studios.isNotEmpty(),
            minCommunityRating != null,
            officialRatings.isNotEmpty(),
            videoTypes.isNotEmpty(),
            years.isNotEmpty(),
            decades.isNotEmpty(),
        ).count { it }

    val isActive: Boolean
        get() = activeFilterCount > 0
}

@Serializable
data class LibraryFilterOptions(
    val genres: List<String> = emptyList(),
    val studios: List<String> = emptyList(),
    val officialRatings: List<String> = emptyList(),
    val years: List<Int> = emptyList(),
    val decades: List<Int> = emptyList(),
)

@Serializable
enum class SortDirection {
    ASCENDING,
    DESCENDING,
}

/**
 * All 16 Wholphin sort modes across movies, TV, episodes, collections, playlists, and music.
 */
@Serializable
enum class LibrarySortField {
    SORT_NAME,
    PREMIERE_DATE,
    DATE_CREATED,
    DATE_PLAYED,
    COMMUNITY_RATING,
    CRITIC_RATING,
    RUNTIME,
    OFFICIAL_RATING,
    PLAY_COUNT,
    RANDOM,
    INDEX_NUMBER,
    PARENT_INDEX_NUMBER,
    ALBUM,
    ALBUM_ARTIST,
    ARTIST,
    PRODUCTION_YEAR,
}

@Serializable
data class LibrarySortOption(
    val field: LibrarySortField = LibrarySortField.SORT_NAME,
    val direction: SortDirection = SortDirection.ASCENDING,
)

@Serializable
enum class LibraryLayoutMode {
    GRID,
    LIST,
    DENSE_LIST,
}

@Serializable
enum class ArtistSourceMode {
    ARTIST,
    ALBUM_ARTIST,
}

@Serializable
data class LibraryViewOptions(
    val layoutMode: LibraryLayoutMode = LibraryLayoutMode.GRID,
    val columns: Int = 6,
    val spacingDp: Int = 16,
    val aspectRatio: ImageAspectRatio = ImageAspectRatio.POSTER_2_3,
    val imageType: CardImageType = CardImageType.PRIMARY,
    val contentScale: CardContentScale = CardContentScale.CROP,
    val showDetailsHeader: Boolean = true,
    val showBackdrop: Boolean = true,
    val showTitles: Boolean = true,
    val artistSource: ArtistSourceMode = ArtistSourceMode.ALBUM_ARTIST,
    val separateCollectionTypes: Boolean = false,
)

@Serializable
enum class LibraryTab {
    RECOMMENDED,
    LIBRARY,
    COLLECTIONS,
    GENRES,
    STUDIOS,
    ALBUMS,
    ARTISTS,
    SONGS,
    TV_GUIDE,
    DVR_SCHEDULE,
    RECORDINGS,
    PLAYLISTS,
    FAVORITES,
    PHOTOS,
}

@Serializable
enum class WatchedBadgeEntity {
    MOVIE,
    EPISODE,
    TV_SEASON,
    TV_SHOW,
    COLLECTION,
    PLAYLIST,
    OTHER,
}

/**
 * Granular Wholphin Card Interface & Rating Display customization.
 */
@Serializable
data class CardBadgeConfig(
    val watchedIndicatorTypes: Set<WatchedBadgeEntity> = setOf(
        WatchedBadgeEntity.MOVIE,
        WatchedBadgeEntity.EPISODE,
        WatchedBadgeEntity.TV_SHOW,
        WatchedBadgeEntity.TV_SEASON,
    ),
    val watchedProgressTypes: Set<WatchedBadgeEntity> = setOf(
        WatchedBadgeEntity.MOVIE,
        WatchedBadgeEntity.EPISODE,
        WatchedBadgeEntity.TV_SHOW,
        WatchedBadgeEntity.TV_SEASON,
    ),
    val showFavoriteIndicator: Boolean = true,
    val showUnwatchedCount: Boolean = true,
    val showVersionsBadge: Boolean = true,
    val showEpisodeNumber: Boolean = true,
    val showSeasonNumber: Boolean = false,
    val showOfficialRating: Boolean = true,
    val showCriticRating: Boolean = true,
    val showCommunityRating: Boolean = true,
    val showTechBadges: Boolean = true,
)

@Serializable
data class RemovedNextUpEntry(
    val seriesId: String,
    val seriesName: String,
    val removedAtEpochMs: Long,
    val imageUrl: String? = null,
)
