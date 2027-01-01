package app.solstice.jellyfin.feature.search

import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SeerrMediaItem

/**
 * All 15 searchable Jellyfin [MediaType] categories ordered for presentation in Search filter pills
 * and grouped result shelves.
 */
val SearchableJellyfinMediaTypes: List<MediaType> = listOf(
    MediaType.MOVIE,
    MediaType.SERIES,
    MediaType.EPISODE,
    MediaType.PERSON,
    MediaType.BOX_SET,
    MediaType.PLAYLIST,
    MediaType.MUSIC_ALBUM,
    MediaType.MUSIC_ARTIST,
    MediaType.AUDIO,
    MediaType.LIVE_TV_CHANNEL,
    MediaType.LIVE_TV_PROGRAM,
    MediaType.HOME_VIDEO,
    MediaType.PHOTO,
    MediaType.GENRE,
    MediaType.STUDIO,
)

fun MediaType.searchDisplayLabel(): String = when (this) {
    MediaType.MOVIE -> "Movies"
    MediaType.SERIES -> "TV Shows"
    MediaType.EPISODE -> "Episodes"
    MediaType.PERSON -> "People"
    MediaType.BOX_SET -> "Collections"
    MediaType.PLAYLIST -> "Playlists"
    MediaType.MUSIC_ALBUM -> "Albums"
    MediaType.MUSIC_ARTIST -> "Artists"
    MediaType.AUDIO -> "Songs"
    MediaType.LIVE_TV_CHANNEL -> "Live Channels"
    MediaType.LIVE_TV_PROGRAM -> "TV Programs"
    MediaType.HOME_VIDEO -> "Home Videos"
    MediaType.PHOTO -> "Photos"
    MediaType.GENRE -> "Genres"
    MediaType.STUDIO -> "Studios"
    MediaType.SEASON -> "Seasons"
    MediaType.FOLDER -> "Folders"
    MediaType.UNKNOWN -> "Other"
}

enum class SearchResultLayoutMode {
    GROUPED,
    COMBINED,
}

sealed interface VoiceSearchState {
    data object Idle : VoiceSearchState

    data class Listening(
        val rmsNormalized: Float = 0f,
        val partialTranscript: String = "",
        val remainingSeconds: Int = 8,
    ) : VoiceSearchState

    data object Processing : VoiceSearchState

    data class Error(
        val message: String,
        val permissionRequired: Boolean = false,
    ) : VoiceSearchState
}

/**
 * Filter target for the type pill bar (`All`, any of the 15 Jellyfin [MediaType]s, or `Seerr`).
 */
sealed interface SearchTypeFilter {
    data object All : SearchTypeFilter
    data class JellyfinType(val type: MediaType) : SearchTypeFilter
    data object SeerrOnly : SearchTypeFilter
}

data class SearchUiState(
    val query: String = "",
    val submittedQuery: String = "",
    val isSearching: Boolean = false,
    val errorMessage: String? = null,
    val layoutMode: SearchResultLayoutMode = SearchResultLayoutMode.GROUPED,
    val activeFilter: SearchTypeFilter = SearchTypeFilter.All,
    val excludedTypes: Set<MediaType> = emptySet(),
    val showVoiceSearchButton: Boolean = true,
    val seerrEnabled: Boolean = false,
    val includeSeerrResults: Boolean = true,
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val localResultsByType: Map<MediaType, List<MediaItem>> = emptyMap(),
    val combinedLocalResults: List<MediaItem> = emptyList(),
    val seerrResults: List<SeerrMediaItem> = emptyList(),
    val recentQueries: List<String> = emptyList(),
    val voiceState: VoiceSearchState = VoiceSearchState.Idle,
    val selectedLiveProgram: MediaItem? = null,
) {
    val hasActiveQuery: Boolean
        get() = query.trim().isNotEmpty()

    val visibleGroupedResults: List<Pair<MediaType, List<MediaItem>>>
        get() {
            if (activeFilter == SearchTypeFilter.SeerrOnly) return emptyList()
            val typesToShow = when (val f = activeFilter) {
                SearchTypeFilter.All -> SearchableJellyfinMediaTypes.filterNot { it in excludedTypes }
                is SearchTypeFilter.JellyfinType -> listOf(f.type)
                SearchTypeFilter.SeerrOnly -> emptyList()
            }
            return typesToShow.mapNotNull { type ->
                val items = localResultsByType[type].orEmpty()
                if (items.isEmpty()) null else type to items
            }
        }

    val visibleCombinedResults: List<MediaItem>
        get() = when (val f = activeFilter) {
            SearchTypeFilter.All -> combinedLocalResults.filterNot { it.type in excludedTypes }
            is SearchTypeFilter.JellyfinType -> localResultsByType[f.type].orEmpty()
            SearchTypeFilter.SeerrOnly -> emptyList()
        }

    val visibleSeerrResults: List<SeerrMediaItem>
        get() = if (!seerrEnabled || !includeSeerrResults) {
            emptyList()
        } else {
            when (activeFilter) {
                SearchTypeFilter.All, SearchTypeFilter.SeerrOnly -> seerrResults
                is SearchTypeFilter.JellyfinType -> emptyList()
            }
        }

    val totalResultCount: Int
        get() = visibleGroupedResults.sumOf { it.second.size } + visibleSeerrResults.size

    fun countForType(type: MediaType): Int = localResultsByType[type]?.size ?: 0
}

/**
 * Pure Kotlin relevance ranker matching Wholphin's combined search ranking:
 * exact title > prefix > word-boundary > substring > community rating tie-breaker.
 */
object SearchRelevanceRanker {
    fun rank(query: String, resultsByType: Map<MediaType, List<MediaItem>>): List<MediaItem> {
        val needle = query.trim().lowercase()
        if (needle.isEmpty()) return emptyList()

        return resultsByType.values
            .flatten()
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<MediaItem> { score(needle, it) }
                    .thenByDescending { it.communityRating ?: 0f }
                    .thenBy { it.name.lowercase() },
            )
    }

    internal fun score(needleLower: String, item: MediaItem): Int {
        val title = item.name.lowercase()
        val series = item.seriesName?.lowercase().orEmpty()
        var points = when {
            title == needleLower -> 100
            title.startsWith(needleLower) -> 80
            title.contains(" $needleLower") -> 65
            title.contains(needleLower) -> 50
            series.startsWith(needleLower) -> 45
            series.contains(needleLower) -> 35
            else -> 15
        }
        // Slight boost for primary catalog entities (Movies, Series, People)
        points += when (item.type) {
            MediaType.MOVIE, MediaType.SERIES -> 8
            MediaType.PERSON, MediaType.BOX_SET -> 5
            MediaType.LIVE_TV_CHANNEL, MediaType.LIVE_TV_PROGRAM -> 4
            else -> 0
        }
        return points
    }
}
