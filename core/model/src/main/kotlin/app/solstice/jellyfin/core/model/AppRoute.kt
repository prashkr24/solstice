package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class PinEntryMode {
    UNLOCK,
    CREATE,
    CHANGE,
    REMOVE,
}

@Serializable
enum class LiveTvTab {
    ON_NOW,
    GUIDE,
    CHANNELS,
    DVR_SCHEDULE,
    RECORDINGS,
}

@Serializable
enum class SettingsSection {
    APPEARANCE,
    HOME_CUSTOMIZATION,
    CARD_CUSTOMIZATION,
    PLAYBACK,
    EXO_PLAYER,
    HDR_FORMATS,
    MPV,
    SUBTITLES,
    HDR_SUBTITLES,
    SKIP_SEGMENTS,
    AUDIO_AND_THEME,
    LIVE_TV,
    SCREENSAVER,
    SEERR,
    SERVERS_AND_USERS,
    USER_PROFILE_OVERRIDES,
    EXPERIMENTAL,
    DIAGNOSTICS,
    ABOUT,
}

/**
 * Type-safe Navigation Compose route hierarchy shared across TV and Phone shells.
 */
@Serializable
sealed interface AppRoute {
    @Serializable
    data object Onboarding : AppRoute

    @Serializable
    data object ServerSelect : AppRoute

    @Serializable
    data class UserSelect(
        val serverId: String? = null,
    ) : AppRoute

    @Serializable
    data class QuickConnect(
        val serverId: String,
    ) : AppRoute

    @Serializable
    data class PinEntry(
        val serverId: String,
        val userId: String,
        val mode: PinEntryMode = PinEntryMode.UNLOCK,
    ) : AppRoute

    @Serializable
    data object Home : AppRoute

    @Serializable
    data class Library(
        val libraryId: String,
        val collectionType: String? = null,
        val initialTab: String? = null,
        val title: String? = null,
    ) : AppRoute

    @Serializable
    data class CollectionDetail(
        val collectionId: String,
        val title: String? = null,
    ) : AppRoute

    @Serializable
    data class PlaylistDetail(
        val playlistId: String,
        val title: String? = null,
    ) : AppRoute

    @Serializable
    data object Favorites : AppRoute

    @Serializable
    data class ItemDetail(
        val itemId: String,
        val itemType: MediaType = MediaType.MOVIE,
    ) : AppRoute

    @Serializable
    data class SeriesOverview(
        val seriesId: String,
        val seasonId: String? = null,
        val initialEpisodeId: String? = null,
    ) : AppRoute

    @Serializable
    data class PersonDetail(
        val personId: String,
        val personName: String? = null,
    ) : AppRoute

    @Serializable
    data class Player(
        val itemId: String,
        val startPositionMs: Long? = null,
        val mediaSourceId: String? = null,
        val audioStreamIndex: Int? = null,
        val subtitleStreamIndex: Int? = null,
        val shuffle: Boolean = false,
        val queueIds: List<String> = emptyList(),
        val forceTranscode: Boolean = false,
        val engineOverride: PlaybackEngineType? = null,
    ) : AppRoute

    @Serializable
    data class MusicPlayer(
        val itemId: String? = null,
        val albumId: String? = null,
        val shuffle: Boolean = false,
    ) : AppRoute

    @Serializable
    data class PhotoSlideshow(
        val folderId: String,
        val startItemId: String? = null,
        val autoPlay: Boolean = false,
    ) : AppRoute

    @Serializable
    data class LiveTvGuide(
        val initialTab: LiveTvTab = LiveTvTab.GUIDE,
    ) : AppRoute

    @Serializable
    data class LiveTvRecordings(
        val folderId: String? = null,
    ) : AppRoute

    @Serializable
    data class Search(
        val initialQuery: String? = null,
        val voiceAutoStart: Boolean = false,
    ) : AppRoute

    @Serializable
    data class Discover(
        val initialTab: SeerrDiscoverTab = SeerrDiscoverTab.DISCOVER,
    ) : AppRoute

    @Serializable
    data class SeerrDetail(
        val tmdbId: Int,
        val mediaType: SeerrMediaType,
    ) : AppRoute

    @Serializable
    data class Settings(
        val section: SettingsSection? = null,
    ) : AppRoute

    @Serializable
    data object HomeEditor : AppRoute

    @Serializable
    data object Diagnostics : AppRoute

    @Serializable
    data object AmbientScreensaver : AppRoute
}
