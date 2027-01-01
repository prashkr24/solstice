package app.solstice.jellyfin.feature.discover

import androidx.compose.runtime.Immutable
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrDiscoverTab
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrSortBy

/**
 * 5-Tab Seerr / Jellyseerr Discover Hub destinations.
 */
enum class DiscoverHubTab(val label: String) {
    TRENDING("Trending"),
    MOVIES("Movies"),
    TV_SHOWS("TV Shows"),
    UPCOMING("Upcoming"),
    MY_REQUESTS("My Requests"),
}

fun SeerrDiscoverTab.toHubTab(): DiscoverHubTab = when (this) {
    SeerrDiscoverTab.DISCOVER, SeerrDiscoverTab.SEARCH -> DiscoverHubTab.TRENDING
    SeerrDiscoverTab.MOVIES -> DiscoverHubTab.MOVIES
    SeerrDiscoverTab.TV -> DiscoverHubTab.TV_SHOWS
    SeerrDiscoverTab.REQUESTS -> DiscoverHubTab.MY_REQUESTS
}

enum class DiscoverAvailabilityFilter(val label: String) {
    ALL("All"),
    REQUESTABLE("Requestable"),
    REQUESTED("Pending"),
    AVAILABLE("In Library"),
}

@Immutable
data class DiscoverGenreOption(
    val id: Int,
    val name: String,
)

object DiscoverFilterCatalog {
    val PopularGenres: List<DiscoverGenreOption> = listOf(
        DiscoverGenreOption(28, "Action"),
        DiscoverGenreOption(12, "Adventure"),
        DiscoverGenreOption(16, "Animation"),
        DiscoverGenreOption(35, "Comedy"),
        DiscoverGenreOption(80, "Crime"),
        DiscoverGenreOption(99, "Documentary"),
        DiscoverGenreOption(18, "Drama"),
        DiscoverGenreOption(14, "Fantasy"),
        DiscoverGenreOption(27, "Horror"),
        DiscoverGenreOption(9648, "Mystery"),
        DiscoverGenreOption(878, "Sci-Fi"),
        DiscoverGenreOption(53, "Thriller"),
    )
}

fun SeerrSortBy.displayLabel(): String = when (this) {
    SeerrSortBy.POPULARITY_DESC -> "Most Popular"
    SeerrSortBy.POPULARITY_ASC -> "Least Popular"
    SeerrSortBy.RELEASE_DATE_DESC -> "Newest First"
    SeerrSortBy.RELEASE_DATE_ASC -> "Oldest First"
    SeerrSortBy.VOTE_AVERAGE_DESC -> "Top Rated"
    SeerrSortBy.VOTE_AVERAGE_ASC -> "Lowest Rated"
    SeerrSortBy.TITLE_ASC -> "Title A–Z"
    SeerrSortBy.TITLE_DESC -> "Title Z–A"
}

@Immutable
data class DiscoverUiState(
    val seerrConfig: SeerrConfig = SeerrConfig(),
    val ambientBackdropGlow: Boolean = true,
    val activeTab: DiscoverHubTab = DiscoverHubTab.TRENDING,
    val filter: SeerrFilter = SeerrFilter(),
    val availabilityFilter: DiscoverAvailabilityFilter = DiscoverAvailabilityFilter.ALL,
    val items: List<SeerrMediaItem> = emptyList(),
    val requests: List<SeerrRequest> = emptyList(),
    val currentPage: Int = 1,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val bannerMessage: String? = null,
) {
    val isConfigured: Boolean
        get() = seerrConfig.enabled && (seerrConfig.serverUrl.isNotBlank() || seerrConfig.isPluginManaged)

    val visibleItems: List<SeerrMediaItem>
        get() = when (availabilityFilter) {
            DiscoverAvailabilityFilter.ALL -> items
            DiscoverAvailabilityFilter.AVAILABLE -> items.filter { it.isAvailableInJellyfin }
            DiscoverAvailabilityFilter.REQUESTED -> items.filter {
                it.status == SeerrAvailabilityStatus.PENDING || it.status == SeerrAvailabilityStatus.PROCESSING
            }
            DiscoverAvailabilityFilter.REQUESTABLE -> items.filter {
                it.status == SeerrAvailabilityStatus.UNKNOWN && !it.isAvailableInJellyfin
            }
        }
}

@Immutable
data class SeerrDetailUiState(
    val isLoading: Boolean = true,
    val details: SeerrMediaDetails? = null,
    val arrServers: List<SeerrArrServer> = emptyList(),
    val ambientBackdropGlow: Boolean = true,
    val isSubmittingAction: Boolean = false,
    val errorMessage: String? = null,
    val feedbackMessage: String? = null,
    val feedbackIsError: Boolean = false,
    val showAdvancedRequestSheet: Boolean = false,
    val initialRequestIs4k: Boolean = false,
)
