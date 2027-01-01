package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

/**
 * All 4 Seerr / Jellyseerr authentication modes supported by Wholphin.
 */
@Serializable
enum class SeerrAuthMode {
    API_KEY,
    LOCAL,
    JELLYFIN,
    COMPANION_PLUGIN,
}

@Serializable
data class SeerrConfig(
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val authMode: SeerrAuthMode = SeerrAuthMode.JELLYFIN,
    val username: String? = null,
    val isPluginManaged: Boolean = false,
    val cacheImagesProxy: Boolean = false,
    val defaultMovieServerId: Int? = null,
    val defaultMovieProfileId: Int? = null,
    val defaultMovieRootFolder: String? = null,
    val defaultTvServerId: Int? = null,
    val defaultTvProfileId: Int? = null,
    val defaultTvRootFolder: String? = null,
)

@Serializable
enum class SeerrMediaType {
    MOVIE,
    TV,
    PERSON,
}

@Serializable
enum class SeerrAvailabilityStatus {
    UNKNOWN,
    PENDING,
    PROCESSING,
    PARTIALLY_AVAILABLE,
    AVAILABLE,
    BLOCKLISTED,
    DELETED,
}

@Serializable
enum class SeerrDiscoverTab {
    DISCOVER,
    REQUESTS,
    SEARCH,
    MOVIES,
    TV,
}

@Serializable
enum class SeerrSortBy {
    POPULARITY_DESC,
    POPULARITY_ASC,
    RELEASE_DATE_DESC,
    RELEASE_DATE_ASC,
    VOTE_AVERAGE_DESC,
    VOTE_AVERAGE_ASC,
    TITLE_ASC,
    TITLE_DESC,
}

@Serializable
data class SeerrFilter(
    val sortBy: SeerrSortBy = SeerrSortBy.POPULARITY_DESC,
    val genreIds: Set<Int> = emptySet(),
    val studioOrProviderIds: Set<Int> = emptySet(),
    val minVoteAverage: Float? = null,
    val certification: String? = null,
    val tvStatus: String? = null,
    val language: String? = null,
)

@Serializable
data class SeerrMediaItem(
    val tmdbId: Int,
    val mediaType: SeerrMediaType,
    val title: String,
    val originalTitle: String? = null,
    val overview: String? = null,
    val releaseDate: String? = null,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val voteAverage: Float? = null,
    val status: SeerrAvailabilityStatus = SeerrAvailabilityStatus.UNKNOWN,
    val status4k: SeerrAvailabilityStatus = SeerrAvailabilityStatus.UNKNOWN,
    val jellyfinMediaId: String? = null,
    val genreNames: List<String> = emptyList(),
) {
    val isAvailableInJellyfin: Boolean
        get() = status == SeerrAvailabilityStatus.AVAILABLE ||
            status == SeerrAvailabilityStatus.PARTIALLY_AVAILABLE ||
            jellyfinMediaId != null
}

@Serializable
data class SeerrSeasonInfo(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int = 0,
    val airDate: String? = null,
    val posterUrl: String? = null,
    val status: SeerrAvailabilityStatus = SeerrAvailabilityStatus.UNKNOWN,
    val status4k: SeerrAvailabilityStatus = SeerrAvailabilityStatus.UNKNOWN,
)

@Serializable
data class SeerrQualityProfile(
    val id: Int,
    val name: String,
)

@Serializable
data class SeerrRootFolder(
    val id: Int? = null,
    val path: String,
    val freeSpaceBytes: Long? = null,
)

@Serializable
data class SeerrArrServer(
    val id: Int,
    val name: String,
    val is4k: Boolean = false,
    val isDefault: Boolean = false,
    val qualityProfiles: List<SeerrQualityProfile> = emptyList(),
    val rootFolders: List<SeerrRootFolder> = emptyList(),
)

@Serializable
data class SeerrRequest(
    val id: Int,
    val tmdbId: Int,
    val mediaType: SeerrMediaType,
    val title: String,
    val posterUrl: String? = null,
    val backdropUrl: String? = null,
    val is4k: Boolean = false,
    val status: SeerrAvailabilityStatus = SeerrAvailabilityStatus.PENDING,
    val mediaStatus: SeerrAvailabilityStatus = SeerrAvailabilityStatus.UNKNOWN,
    val requestedBy: String? = null,
    val createdAtEpochMs: Long = 0L,
    val seasons: List<Int> = emptyList(),
    val canCancel: Boolean = false,
    val serverId: Int? = null,
    val profileId: Int? = null,
    val rootFolder: String? = null,
)

@Serializable
data class SeerrMediaDetails(
    val item: SeerrMediaItem,
    val tagline: String? = null,
    val runtimeMinutes: Int? = null,
    val rottenTomatoesCriticScore: Int? = null,
    val rottenTomatoesAudienceScore: Int? = null,
    val trailerUrl: String? = null,
    val cast: List<PersonCredit> = emptyList(),
    val seasons: List<SeerrSeasonInfo> = emptyList(),
    val similar: List<SeerrMediaItem> = emptyList(),
    val recommended: List<SeerrMediaItem> = emptyList(),
    val requests: List<SeerrRequest> = emptyList(),
    val canRequest: Boolean = true,
    val canRequest4k: Boolean = false,
    val canRequestAdvanced: Boolean = false,
    val canManageRequests: Boolean = false,
    val isBlocklisted: Boolean = false,
)

@Serializable
data class SeerrRequestPayload(
    val tmdbId: Int,
    val mediaType: SeerrMediaType,
    val is4k: Boolean = false,
    val seasons: List<Int> = emptyList(),
    val serverId: Int? = null,
    val profileId: Int? = null,
    val rootFolder: String? = null,
    val languageProfileId: Int? = null,
    val existingRequestId: Int? = null,
)
