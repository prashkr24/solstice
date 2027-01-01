package app.solstice.jellyfin.core.network.seerr

import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrQualityProfile
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRootFolder
import app.solstice.jellyfin.core.model.SeerrSeasonInfo
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import app.solstice.jellyfin.core.network.image.TmdbImageSize
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Jellyseerr / Seerr permission bitmask constants (matching Seerr server `Permission` enum).
 */
object SeerrPermissions {
    const val ADMIN = 2
    const val MANAGE_SETTINGS = 4
    const val MANAGE_USERS = 8
    const val MANAGE_REQUESTS = 16
    const val REQUEST = 32
    const val VOTE = 64
    const val AUTO_APPROVE = 128
    const val AUTO_APPROVE_MOVIE = 256
    const val AUTO_APPROVE_TV = 512
    const val REQUEST_4K = 1024
    const val REQUEST_4K_MOVIE = 2048
    const val REQUEST_4K_TV = 4096
    const val REQUEST_ADVANCED = 8192
    const val REQUEST_VIEW = 16384
    const val AUTO_APPROVE_4K = 32768
    const val REQUEST_MOVIE = 262144
    const val REQUEST_TV = 524288
    const val MANAGE_BLOCKLIST = 1048576
    const val VIEW_BLOCKLIST = 2097152

    fun has(mask: Int, permission: Int): Boolean =
        (mask and ADMIN) != 0 || (mask and permission) != 0

    fun canRequest(mask: Int, mediaType: SeerrMediaType): Boolean =
        when (mediaType) {
            SeerrMediaType.MOVIE -> has(mask, REQUEST) || has(mask, REQUEST_MOVIE)
            SeerrMediaType.TV -> has(mask, REQUEST) || has(mask, REQUEST_TV)
            SeerrMediaType.PERSON -> false
        }

    fun canRequest4k(mask: Int, mediaType: SeerrMediaType): Boolean =
        when (mediaType) {
            SeerrMediaType.MOVIE -> has(mask, REQUEST_4K) || has(mask, REQUEST_4K_MOVIE)
            SeerrMediaType.TV -> has(mask, REQUEST_4K) || has(mask, REQUEST_4K_TV)
            SeerrMediaType.PERSON -> false
        }

    fun canRequestAdvanced(mask: Int): Boolean = has(mask, REQUEST_ADVANCED)

    fun canManageRequests(mask: Int): Boolean = has(mask, MANAGE_REQUESTS)
}

@Serializable
data class SeerrStatusDto(
    @SerialName("version") val version: String = "",
    @SerialName("commitTag") val commitTag: String? = null,
    @SerialName("updateAvailable") val updateAvailable: Boolean = false,
    @SerialName("commitsBehind") val commitsBehind: Int = 0,
    @SerialName("restartRequired") val restartRequired: Boolean = false,
)

@Serializable
data class SeerrPublicSettingsDto(
    @SerialName("initialized") val initialized: Boolean = true,
    @SerialName("applicationTitle") val applicationTitle: String = "Seerr",
    @SerialName("applicationUrl") val applicationUrl: String? = null,
    @SerialName("cacheImages") val cacheImages: Boolean = false,
    @SerialName("mediaServerType") val mediaServerType: Int? = null,
    @SerialName("localLogin") val localLogin: Boolean = true,
    @SerialName("movie4kEnabled") val movie4kEnabled: Boolean = false,
    @SerialName("series4kEnabled") val series4kEnabled: Boolean = false,
)

@Serializable
data class SeerrUserDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("email") val email: String? = null,
    @SerialName("username") val username: String? = null,
    @SerialName("jellyfinUsername") val jellyfinUsername: String? = null,
    @SerialName("displayName") val displayName: String? = null,
    @SerialName("permissions") val permissions: Int = 0,
    @SerialName("avatar") val avatar: String? = null,
    @SerialName("userType") val userType: Int? = null,
) {
    val resolvedName: String
        get() = displayName?.takeIf { it.isNotBlank() }
            ?: username?.takeIf { it.isNotBlank() }
            ?: jellyfinUsername?.takeIf { it.isNotBlank() }
            ?: email?.takeIf { it.isNotBlank() }
            ?: "Seerr User"
}

@Serializable
internal data class SeerrLocalLoginBody(
    @SerialName("email") val email: String,
    @SerialName("password") val password: String,
)

@Serializable
internal data class SeerrJellyfinLoginBody(
    @SerialName("username") val username: String,
    @SerialName("password") val password: String,
    @SerialName("hostname") val hostname: String? = null,
)

@Serializable
data class SeerrGenreDto(
    @SerialName("id") val id: Int,
    @SerialName("name") val name: String,
    @SerialName("backdrops") val backdrops: List<String> = emptyList(),
)

@Serializable
data class SeerrPagedResponseDto<T>(
    @SerialName("page") val page: Int = 1,
    @SerialName("totalPages") val totalPages: Int = 1,
    @SerialName("totalResults") val totalResults: Int = 0,
    @SerialName("results") val results: List<T> = emptyList(),
)

@Serializable
data class SeerrSeasonStatusDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("seasonNumber") val seasonNumber: Int = 0,
    @SerialName("status") val status: Int = 1,
    @SerialName("status4k") val status4k: Int = 1,
)

@Serializable
data class SeerrMediaInfoDto(
    @SerialName("id") val id: Int? = null,
    @SerialName("tmdbId") val tmdbId: Int? = null,
    @SerialName("tvdbId") val tvdbId: Int? = null,
    @SerialName("mediaType") val mediaType: String? = null,
    @SerialName("status") val status: Int = 1,
    @SerialName("status4k") val status4k: Int = 1,
    @SerialName("jellyfinMediaId") val jellyfinMediaId: String? = null,
    @SerialName("jellyfinMediaId4k") val jellyfinMediaId4k: String? = null,
    @SerialName("seasons") val seasons: List<SeerrSeasonStatusDto> = emptyList(),
    @SerialName("requests") val requests: List<SeerrRequestDto> = emptyList(),
)

@Serializable
data class SeerrDiscoverResultDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("mediaType") val mediaType: String? = null,
    @SerialName("title") val title: String? = null,
    @SerialName("originalTitle") val originalTitle: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("originalName") val originalName: String? = null,
    @SerialName("overview") val overview: String? = null,
    @SerialName("releaseDate") val releaseDate: String? = null,
    @SerialName("firstAirDate") val firstAirDate: String? = null,
    @SerialName("posterPath") val posterPath: String? = null,
    @SerialName("backdropPath") val backdropPath: String? = null,
    @SerialName("profilePath") val profilePath: String? = null,
    @SerialName("voteAverage") val voteAverage: Float? = null,
    @SerialName("genreIds") val genreIds: List<Int> = emptyList(),
    @SerialName("mediaInfo") val mediaInfo: SeerrMediaInfoDto? = null,
)

@Serializable
data class SeerrCastDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("character") val character: String? = null,
    @SerialName("profilePath") val profilePath: String? = null,
    @SerialName("order") val order: Int = 0,
)

@Serializable
data class SeerrCrewDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("job") val job: String? = null,
    @SerialName("department") val department: String? = null,
    @SerialName("profilePath") val profilePath: String? = null,
)

@Serializable
data class SeerrCreditsDto(
    @SerialName("cast") val cast: List<SeerrCastDto> = emptyList(),
    @SerialName("crew") val crew: List<SeerrCrewDto> = emptyList(),
)

@Serializable
data class SeerrVideoDto(
    @SerialName("site") val site: String? = null,
    @SerialName("key") val key: String? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("type") val type: String? = null,
    @SerialName("url") val url: String? = null,
)

@Serializable
data class SeerrMovieDetailsDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("title") val title: String = "",
    @SerialName("originalTitle") val originalTitle: String? = null,
    @SerialName("overview") val overview: String? = null,
    @SerialName("tagline") val tagline: String? = null,
    @SerialName("releaseDate") val releaseDate: String? = null,
    @SerialName("runtime") val runtime: Int? = null,
    @SerialName("posterPath") val posterPath: String? = null,
    @SerialName("backdropPath") val backdropPath: String? = null,
    @SerialName("voteAverage") val voteAverage: Float? = null,
    @SerialName("genres") val genres: List<SeerrGenreDto> = emptyList(),
    @SerialName("credits") val credits: SeerrCreditsDto? = null,
    @SerialName("relatedVideos") val relatedVideos: List<SeerrVideoDto> = emptyList(),
    @SerialName("mediaInfo") val mediaInfo: SeerrMediaInfoDto? = null,
)

@Serializable
data class SeerrTvSeasonDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("seasonNumber") val seasonNumber: Int = 0,
    @SerialName("name") val name: String? = null,
    @SerialName("episodeCount") val episodeCount: Int = 0,
    @SerialName("airDate") val airDate: String? = null,
    @SerialName("posterPath") val posterPath: String? = null,
    @SerialName("overview") val overview: String? = null,
)

@Serializable
data class SeerrTvDetailsDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("originalName") val originalName: String? = null,
    @SerialName("overview") val overview: String? = null,
    @SerialName("tagline") val tagline: String? = null,
    @SerialName("firstAirDate") val firstAirDate: String? = null,
    @SerialName("episodeRunTime") val episodeRunTime: List<Int> = emptyList(),
    @SerialName("posterPath") val posterPath: String? = null,
    @SerialName("backdropPath") val backdropPath: String? = null,
    @SerialName("voteAverage") val voteAverage: Float? = null,
    @SerialName("genres") val genres: List<SeerrGenreDto> = emptyList(),
    @SerialName("seasons") val seasons: List<SeerrTvSeasonDto> = emptyList(),
    @SerialName("credits") val credits: SeerrCreditsDto? = null,
    @SerialName("relatedVideos") val relatedVideos: List<SeerrVideoDto> = emptyList(),
    @SerialName("mediaInfo") val mediaInfo: SeerrMediaInfoDto? = null,
    @SerialName("status") val status: String? = null,
)

@Serializable
data class SeerrRtRatingDto(
    @SerialName("criticsScore") val criticsScore: Int? = null,
    @SerialName("audienceScore") val audienceScore: Int? = null,
    @SerialName("criticsRating") val criticsRating: String? = null,
    @SerialName("audienceRating") val audienceRating: String? = null,
)

@Serializable
data class SeerrRatingsCombinedDto(
    @SerialName("rt") val rt: SeerrRtRatingDto? = null,
)

@Serializable
data class SeerrPersonCombinedCreditsDto(
    @SerialName("cast") val cast: List<SeerrDiscoverResultDto> = emptyList(),
    @SerialName("crew") val crew: List<SeerrDiscoverResultDto> = emptyList(),
)

@Serializable
data class SeerrRequestSeasonDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("seasonNumber") val seasonNumber: Int = 0,
    @SerialName("status") val status: Int = 1,
)

@Serializable
data class SeerrRequestDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("status") val status: Int = 1,
    @SerialName("type") val type: String = "movie",
    @SerialName("is4k") val is4k: Boolean = false,
    @SerialName("createdAt") val createdAt: String? = null,
    @SerialName("updatedAt") val updatedAt: String? = null,
    @SerialName("requestedBy") val requestedBy: SeerrUserDto? = null,
    @SerialName("media") val media: SeerrMediaInfoDto? = null,
    @SerialName("seasons") val seasons: List<SeerrRequestSeasonDto> = emptyList(),
    @SerialName("serverId") val serverId: Int? = null,
    @SerialName("profileId") val profileId: Int? = null,
    @SerialName("rootFolder") val rootFolder: String? = null,
)

@Serializable
data class SeerrPageInfoDto(
    @SerialName("pages") val pages: Int = 1,
    @SerialName("pageSize") val pageSize: Int = 20,
    @SerialName("results") val results: Int = 0,
    @SerialName("page") val page: Int = 1,
)

@Serializable
data class SeerrRequestsPageDto(
    @SerialName("pageInfo") val pageInfo: SeerrPageInfoDto = SeerrPageInfoDto(),
    @SerialName("results") val results: List<SeerrRequestDto> = emptyList(),
)

@Serializable
internal data class SeerrCreateRequestBody(
    @SerialName("mediaType") val mediaType: String,
    @SerialName("mediaId") val mediaId: Int,
    @SerialName("is4k") val is4k: Boolean = false,
    @SerialName("seasons") val seasons: List<Int>? = null,
    @SerialName("serverId") val serverId: Int? = null,
    @SerialName("profileId") val profileId: Int? = null,
    @SerialName("rootFolder") val rootFolder: String? = null,
    @SerialName("languageProfileId") val languageProfileId: Int? = null,
)

@Serializable
internal data class SeerrUpdateRequestBody(
    @SerialName("mediaType") val mediaType: String,
    @SerialName("seasons") val seasons: List<Int>? = null,
    @SerialName("is4k") val is4k: Boolean? = null,
    @SerialName("serverId") val serverId: Int? = null,
    @SerialName("profileId") val profileId: Int? = null,
    @SerialName("rootFolder") val rootFolder: String? = null,
    @SerialName("languageProfileId") val languageProfileId: Int? = null,
)

@Serializable
data class SeerrArrServerSummaryDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
    @SerialName("is4k") val is4k: Boolean = false,
    @SerialName("isDefault") val isDefault: Boolean = false,
    @SerialName("activeProfileId") val activeProfileId: Int? = null,
    @SerialName("activeDirectory") val activeDirectory: String? = null,
)

@Serializable
data class SeerrQualityProfileDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("name") val name: String = "",
)

@Serializable
data class SeerrRootFolderDto(
    @SerialName("id") val id: Int? = null,
    @SerialName("path") val path: String = "",
    @SerialName("freeSpace") val freeSpace: Long? = null,
)

@Serializable
data class SeerrArrServerDetailResponseDto(
    @SerialName("server") val server: SeerrArrServerSummaryDto = SeerrArrServerSummaryDto(),
    @SerialName("profiles") val profiles: List<SeerrQualityProfileDto> = emptyList(),
    @SerialName("rootFolders") val rootFolders: List<SeerrRootFolderDto> = emptyList(),
)

@Serializable
internal data class SeerrBlocklistBody(
    @SerialName("tmdbId") val tmdbId: Int,
    @SerialName("mediaType") val mediaType: String,
    @SerialName("title") val title: String? = null,
    @SerialName("user") val userId: Int? = null,
)

@Serializable
data class SeerrBlocklistEntryDto(
    @SerialName("id") val id: Int = 0,
    @SerialName("tmdbId") val tmdbId: Int = 0,
    @SerialName("mediaType") val mediaType: String = "movie",
    @SerialName("title") val title: String? = null,
    @SerialName("createdAt") val createdAt: String? = null,
)

@Serializable
data class SeerrBlocklistPageDto(
    @SerialName("pageInfo") val pageInfo: SeerrPageInfoDto = SeerrPageInfoDto(),
    @SerialName("results") val results: List<SeerrBlocklistEntryDto> = emptyList(),
)

// --- Mapping helpers to `:core:model` ---

internal fun mapSeerrMediaStatus(code: Int?): SeerrAvailabilityStatus =
    when (code) {
        2 -> SeerrAvailabilityStatus.PENDING
        3 -> SeerrAvailabilityStatus.PROCESSING
        4 -> SeerrAvailabilityStatus.PARTIALLY_AVAILABLE
        5 -> SeerrAvailabilityStatus.AVAILABLE
        6 -> SeerrAvailabilityStatus.BLOCKLISTED
        7 -> SeerrAvailabilityStatus.DELETED
        else -> SeerrAvailabilityStatus.UNKNOWN
    }

internal fun mapSeerrRequestStatus(code: Int?): SeerrAvailabilityStatus =
    when (code) {
        1 -> SeerrAvailabilityStatus.PENDING
        2 -> SeerrAvailabilityStatus.PROCESSING // Approved
        3 -> SeerrAvailabilityStatus.DELETED // Declined
        4 -> SeerrAvailabilityStatus.UNKNOWN // Failed
        5 -> SeerrAvailabilityStatus.AVAILABLE // Completed
        else -> SeerrAvailabilityStatus.UNKNOWN
    }

internal fun parseSeerrMediaType(raw: String?, fallback: SeerrMediaType = SeerrMediaType.MOVIE): SeerrMediaType =
    when (raw?.lowercase()) {
        "movie" -> SeerrMediaType.MOVIE
        "tv" -> SeerrMediaType.TV
        "person" -> SeerrMediaType.PERSON
        else -> fallback
    }

internal fun SeerrMediaType.toApiString(): String =
    when (this) {
        SeerrMediaType.MOVIE -> "movie"
        SeerrMediaType.TV -> "tv"
        SeerrMediaType.PERSON -> "person"
    }

internal fun parseIsoEpochMs(iso: String?): Long =
    iso?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() } ?: 0L

internal fun SeerrDiscoverResultDto.toDomain(
    defaultType: SeerrMediaType = SeerrMediaType.MOVIE,
    seerrBaseUrl: String?,
    useImageProxy: Boolean,
    genreLookup: Map<Int, String> = emptyMap(),
): SeerrMediaItem {
    val resolvedType = parseSeerrMediaType(
        raw = mediaType ?: mediaInfo?.mediaType,
        fallback = if (title != null || releaseDate != null) SeerrMediaType.MOVIE
        else if (name != null || firstAirDate != null) SeerrMediaType.TV
        else defaultType,
    )
    val imagePath = if (resolvedType == SeerrMediaType.PERSON) profilePath ?: posterPath else posterPath
    return SeerrMediaItem(
        tmdbId = id,
        mediaType = resolvedType,
        title = title ?: name ?: originalTitle ?: originalName ?: "Untitled",
        originalTitle = originalTitle ?: originalName,
        overview = overview,
        releaseDate = releaseDate ?: firstAirDate,
        posterUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
            path = imagePath,
            size = TmdbImageSize.W500,
            seerrBaseUrl = seerrBaseUrl,
            useSeerrImageProxy = useImageProxy,
        ),
        backdropUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
            path = backdropPath,
            size = TmdbImageSize.W1280,
            seerrBaseUrl = seerrBaseUrl,
            useSeerrImageProxy = useImageProxy,
        ),
        voteAverage = voteAverage,
        status = mapSeerrMediaStatus(mediaInfo?.status),
        status4k = mapSeerrMediaStatus(mediaInfo?.status4k),
        jellyfinMediaId = mediaInfo?.jellyfinMediaId ?: mediaInfo?.jellyfinMediaId4k,
        genreNames = genreIds.mapNotNull { genreLookup[it] },
    )
}

internal fun SeerrRequestDto.toDomain(
    titleOverride: String? = null,
    posterUrl: String? = null,
    backdropUrl: String? = null,
    currentUserId: Int? = null,
    canManageRequests: Boolean = false,
): SeerrRequest {
    val resolvedType = parseSeerrMediaType(type, SeerrMediaType.MOVIE)
    val requestStatus = mapSeerrRequestStatus(status)
    val mediaStatus = mapSeerrMediaStatus(media?.status)
    val isOwnPending = currentUserId != null &&
        requestedBy?.id == currentUserId &&
        requestStatus == SeerrAvailabilityStatus.PENDING

    return SeerrRequest(
        id = id,
        tmdbId = media?.tmdbId ?: 0,
        mediaType = resolvedType,
        title = titleOverride ?: "#${media?.tmdbId ?: id}",
        posterUrl = posterUrl,
        backdropUrl = backdropUrl,
        is4k = is4k,
        status = requestStatus,
        mediaStatus = mediaStatus,
        requestedBy = requestedBy?.resolvedName,
        createdAtEpochMs = parseIsoEpochMs(createdAt),
        seasons = seasons.map { it.seasonNumber },
        canCancel = canManageRequests || isOwnPending,
        serverId = serverId,
        profileId = profileId,
        rootFolder = rootFolder,
    )
}

internal fun SeerrMovieDetailsDto.toDomain(
    ratings: SeerrRatingsCombinedDto?,
    similar: List<SeerrMediaItem>,
    recommended: List<SeerrMediaItem>,
    seerrBaseUrl: String?,
    useImageProxy: Boolean,
    currentUser: SeerrUserDto?,
    movie4kEnabled: Boolean,
    isApiKeyAdminFallback: Boolean = false,
): SeerrMediaDetails {
    val permMask = currentUser?.permissions ?: if (isApiKeyAdminFallback) SeerrPermissions.ADMIN else 0
    val canManage = SeerrPermissions.canManageRequests(permMask)
    val poster = JellyfinImageUrlBuilder.buildTmdbImageUrl(posterPath, TmdbImageSize.W500, seerrBaseUrl, useImageProxy)
    val backdrop = JellyfinImageUrlBuilder.buildTmdbImageUrl(backdropPath, TmdbImageSize.W1280, seerrBaseUrl, useImageProxy)

    val item = SeerrMediaItem(
        tmdbId = id,
        mediaType = SeerrMediaType.MOVIE,
        title = title,
        originalTitle = originalTitle,
        overview = overview,
        releaseDate = releaseDate,
        posterUrl = poster,
        backdropUrl = backdrop,
        voteAverage = voteAverage,
        status = mapSeerrMediaStatus(mediaInfo?.status),
        status4k = mapSeerrMediaStatus(mediaInfo?.status4k),
        jellyfinMediaId = mediaInfo?.jellyfinMediaId ?: mediaInfo?.jellyfinMediaId4k,
        genreNames = genres.map { it.name },
    )

    return SeerrMediaDetails(
        item = item,
        tagline = tagline?.takeIf { it.isNotBlank() },
        runtimeMinutes = runtime,
        rottenTomatoesCriticScore = ratings?.rt?.criticsScore,
        rottenTomatoesAudienceScore = ratings?.rt?.audienceScore,
        trailerUrl = pickPreferredTrailerUrl(relatedVideos),
        cast = credits?.cast.orEmpty().sortedBy { it.order }.map { cast ->
            PersonCredit(
                id = cast.id.toString(),
                name = cast.name,
                role = cast.character,
                type = "Actor",
                imageUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
                    path = cast.profilePath,
                    size = TmdbImageSize.W300,
                    seerrBaseUrl = seerrBaseUrl,
                    useSeerrImageProxy = useImageProxy,
                ),
            )
        },
        similar = similar,
        recommended = recommended,
        requests = mediaInfo?.requests.orEmpty().map { req ->
            req.toDomain(
                titleOverride = title,
                posterUrl = poster,
                backdropUrl = backdrop,
                currentUserId = currentUser?.id,
                canManageRequests = canManage,
            )
        },
        canRequest = SeerrPermissions.canRequest(permMask, SeerrMediaType.MOVIE),
        canRequest4k = movie4kEnabled && SeerrPermissions.canRequest4k(permMask, SeerrMediaType.MOVIE),
        canRequestAdvanced = SeerrPermissions.canRequestAdvanced(permMask),
        canManageRequests = canManage,
        isBlocklisted = item.status == SeerrAvailabilityStatus.BLOCKLISTED,
    )
}

internal fun SeerrTvDetailsDto.toDomain(
    ratings: SeerrRtRatingDto?,
    similar: List<SeerrMediaItem>,
    recommended: List<SeerrMediaItem>,
    seerrBaseUrl: String?,
    useImageProxy: Boolean,
    currentUser: SeerrUserDto?,
    series4kEnabled: Boolean,
    isApiKeyAdminFallback: Boolean = false,
): SeerrMediaDetails {
    val permMask = currentUser?.permissions ?: if (isApiKeyAdminFallback) SeerrPermissions.ADMIN else 0
    val canManage = SeerrPermissions.canManageRequests(permMask)
    val poster = JellyfinImageUrlBuilder.buildTmdbImageUrl(posterPath, TmdbImageSize.W500, seerrBaseUrl, useImageProxy)
    val backdrop = JellyfinImageUrlBuilder.buildTmdbImageUrl(backdropPath, TmdbImageSize.W1280, seerrBaseUrl, useImageProxy)

    val seasonStatusByNum = mediaInfo?.seasons.orEmpty().associateBy { it.seasonNumber }

    val item = SeerrMediaItem(
        tmdbId = id,
        mediaType = SeerrMediaType.TV,
        title = name,
        originalTitle = originalName,
        overview = overview,
        releaseDate = firstAirDate,
        posterUrl = poster,
        backdropUrl = backdrop,
        voteAverage = voteAverage,
        status = mapSeerrMediaStatus(mediaInfo?.status),
        status4k = mapSeerrMediaStatus(mediaInfo?.status4k),
        jellyfinMediaId = mediaInfo?.jellyfinMediaId ?: mediaInfo?.jellyfinMediaId4k,
        genreNames = genres.map { it.name },
    )

    return SeerrMediaDetails(
        item = item,
        tagline = tagline?.takeIf { it.isNotBlank() },
        runtimeMinutes = episodeRunTime.firstOrNull(),
        rottenTomatoesCriticScore = ratings?.criticsScore,
        rottenTomatoesAudienceScore = ratings?.audienceScore,
        trailerUrl = pickPreferredTrailerUrl(relatedVideos),
        cast = credits?.cast.orEmpty().sortedBy { it.order }.map { cast ->
            PersonCredit(
                id = cast.id.toString(),
                name = cast.name,
                role = cast.character,
                type = "Actor",
                imageUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
                    path = cast.profilePath,
                    size = TmdbImageSize.W300,
                    seerrBaseUrl = seerrBaseUrl,
                    useSeerrImageProxy = useImageProxy,
                ),
            )
        },
        seasons = seasons.map { season ->
            val st = seasonStatusByNum[season.seasonNumber]
            SeerrSeasonInfo(
                seasonNumber = season.seasonNumber,
                name = season.name?.takeIf { it.isNotBlank() }
                    ?: if (season.seasonNumber == 0) "Specials" else "Season ${season.seasonNumber}",
                episodeCount = season.episodeCount,
                airDate = season.airDate,
                posterUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
                    path = season.posterPath,
                    size = TmdbImageSize.W300,
                    seerrBaseUrl = seerrBaseUrl,
                    useSeerrImageProxy = useImageProxy,
                ),
                status = mapSeerrMediaStatus(st?.status),
                status4k = mapSeerrMediaStatus(st?.status4k),
            )
        },
        similar = similar,
        recommended = recommended,
        requests = mediaInfo?.requests.orEmpty().map { req ->
            req.toDomain(
                titleOverride = name,
                posterUrl = poster,
                backdropUrl = backdrop,
                currentUserId = currentUser?.id,
                canManageRequests = canManage,
            )
        },
        canRequest = SeerrPermissions.canRequest(permMask, SeerrMediaType.TV),
        canRequest4k = series4kEnabled && SeerrPermissions.canRequest4k(permMask, SeerrMediaType.TV),
        canRequestAdvanced = SeerrPermissions.canRequestAdvanced(permMask),
        canManageRequests = canManage,
        isBlocklisted = item.status == SeerrAvailabilityStatus.BLOCKLISTED,
    )
}

internal fun SeerrArrServerDetailResponseDto.toDomain(): SeerrArrServer =
    SeerrArrServer(
        id = server.id,
        name = server.name.ifBlank { "Server #${server.id}" },
        is4k = server.is4k,
        isDefault = server.isDefault,
        qualityProfiles = profiles.map { SeerrQualityProfile(id = it.id, name = it.name) },
        rootFolders = rootFolders.map {
            SeerrRootFolder(id = it.id, path = it.path, freeSpaceBytes = it.freeSpace)
        },
    )

private fun pickPreferredTrailerUrl(videos: List<SeerrVideoDto>): String? {
    if (videos.isEmpty()) return null
    val prioritized = videos.sortedBy { video ->
        val name = video.name.orEmpty().lowercase()
        val type = video.type.orEmpty().lowercase()
        when {
            type == "trailer" && name.contains("official") -> 0
            type == "trailer" -> 1
            type == "teaser" -> 2
            else -> 3
        }
    }
    val chosen = prioritized.firstOrNull { !it.url.isNullOrBlank() || !it.key.isNullOrBlank() } ?: return null
    if (!chosen.url.isNullOrBlank()) return chosen.url
    val key = chosen.key ?: return null
    return if (chosen.site.equals("YouTube", ignoreCase = true) || chosen.site == null) {
        "https://www.youtube.com/watch?v=$key"
    } else {
        key
    }
}
