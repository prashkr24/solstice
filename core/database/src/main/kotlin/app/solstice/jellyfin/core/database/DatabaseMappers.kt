package app.solstice.jellyfin.core.database

import app.solstice.jellyfin.core.database.entity.CachedMediaItemEntity
import app.solstice.jellyfin.core.database.entity.HomeRowConfigEntity
import app.solstice.jellyfin.core.database.entity.LibraryViewPrefEntity
import app.solstice.jellyfin.core.database.entity.PhotoFilterEntity
import app.solstice.jellyfin.core.database.entity.RemovedNextUpEntity
import app.solstice.jellyfin.core.database.entity.SeerrConfigEntity
import app.solstice.jellyfin.core.database.entity.ServerEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceScope
import app.solstice.jellyfin.core.database.entity.UserAccountEntity
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.RowViewOptions
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.model.SubtitleSelectionMode
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import app.solstice.jellyfin.core.model.VideoFilterConfig
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber

object DatabaseJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    inline fun <reified T> decodeOrNull(raw: String?): T? {
        if (raw.isNullOrBlank()) return null
        return try {
            instance.decodeFromString<T>(raw)
        } catch (ex: Exception) {
            Timber.w(ex, "Failed to decode cached JSON payload")
            null
        }
    }

    inline fun <reified T> encode(value: T): String = instance.encodeToString(value)
}

private inline fun <reified E : Enum<E>> enumValueOrDefault(name: String?, default: E): E =
    if (name.isNullOrBlank()) default else enumValues<E>().firstOrNull { it.name == name } ?: default

fun ServerEntity.toModel(): ServerConnection =
    ServerConnection(
        id = id,
        name = name,
        url = url,
        version = version,
        versionStatus = enumValueOrDefault(versionStatus, ServerVersionStatus.UNKNOWN),
        quickConnectEnabled = quickConnectEnabled,
        isDemo = isDemo,
        hasCompanionPlugin = hasCompanionPlugin,
        lastConnectedEpochMs = lastConnectedEpochMs,
    )

fun ServerConnection.toEntity(): ServerEntity =
    ServerEntity(
        id = id,
        name = name,
        url = url,
        version = version,
        versionStatus = versionStatus.name,
        quickConnectEnabled = quickConnectEnabled,
        isDemo = isDemo,
        hasCompanionPlugin = hasCompanionPlugin,
        lastConnectedEpochMs = lastConnectedEpochMs,
    )

fun UserAccountEntity.toModel(): UserAccount =
    UserAccount(
        id = id,
        serverId = serverId,
        name = name,
        avatarUrl = avatarUrl,
        hasPin = !pinHash.isNullOrBlank(),
        requireLogin = requireLogin,
        isAdmin = isAdmin,
        localeOverride = localeOverride,
        canDeleteMedia = canDeleteMedia,
        hasLiveTvAccess = hasLiveTvAccess,
        hasSavedCredentials = !accessToken.isNullOrBlank(),
        serverAudioLanguage = serverAudioLanguage,
        serverSubtitleLanguage = serverSubtitleLanguage,
        serverSubtitleMode = enumValueOrDefault(serverSubtitleMode, SubtitleSelectionMode.DEFAULT),
        languageOverrides = UserProfileLanguageOverrides(
            preferredAudioLanguage = preferredAudioLanguageOverride,
            preferredSubtitleLanguage = preferredSubtitleLanguageOverride,
            subtitleMode = enumValueOrDefault(subtitleModeOverride, SubtitleSelectionMode.USE_USER_PROFILE),
        ),
    )

fun UserAccount.toEntity(
    accessToken: String? = null,
    pinHash: String? = null,
    lastUsedEpochMs: Long = System.currentTimeMillis(),
): UserAccountEntity =
    UserAccountEntity(
        id = id,
        serverId = serverId,
        name = name,
        avatarUrl = avatarUrl,
        accessToken = accessToken,
        pinHash = pinHash,
        requireLogin = requireLogin,
        isAdmin = isAdmin,
        localeOverride = localeOverride,
        canDeleteMedia = canDeleteMedia,
        hasLiveTvAccess = hasLiveTvAccess,
        serverAudioLanguage = serverAudioLanguage,
        serverSubtitleLanguage = serverSubtitleLanguage,
        serverSubtitleMode = serverSubtitleMode.name,
        preferredAudioLanguageOverride = languageOverrides.preferredAudioLanguage,
        preferredSubtitleLanguageOverride = languageOverrides.preferredSubtitleLanguage,
        subtitleModeOverride = languageOverrides.subtitleMode.name,
        lastUsedEpochMs = lastUsedEpochMs,
    )

fun HomeRowConfigEntity.toModel(): HomeRowSpec =
    HomeRowSpec(
        id = rowId,
        type = enumValueOrDefault(rowType, HomeRowType.RECENTLY_ADDED),
        title = title,
        parentId = parentId,
        collectionType = collectionType,
        itemKindFilter = itemKindFilter?.let { enumValueOrDefault(it, MediaType.UNKNOWN) },
        customEndpointPath = customEndpointPath,
        sortOption = DatabaseJson.decodeOrNull<LibrarySortOption>(sortOptionJson),
        filter = DatabaseJson.decodeOrNull<LibraryFilter>(filterJson),
        viewOptions = DatabaseJson.decodeOrNull<RowViewOptions>(viewOptionsJson) ?: RowViewOptions(),
        enabled = enabled,
        sortOrder = sortOrder,
    )

fun HomeRowSpec.toEntity(
    serverId: String,
    userId: String,
    syncSource: HomeSyncSource = HomeSyncSource.LOCAL,
    pinned: Boolean = true,
): HomeRowConfigEntity =
    HomeRowConfigEntity(
        serverId = serverId,
        userId = userId,
        rowId = id,
        rowType = type.name,
        title = title,
        parentId = parentId,
        collectionType = collectionType,
        itemKindFilter = itemKindFilter?.name,
        customEndpointPath = customEndpointPath,
        sortOptionJson = sortOption?.let { DatabaseJson.encode(it) },
        filterJson = filter?.let { DatabaseJson.encode(it) },
        viewOptionsJson = DatabaseJson.encode(viewOptions),
        syncSource = syncSource.name,
        enabled = enabled,
        pinned = pinned,
        sortOrder = sortOrder,
    )

fun RemovedNextUpEntity.toModel(): RemovedNextUpEntry =
    RemovedNextUpEntry(
        seriesId = seriesId,
        seriesName = seriesName,
        removedAtEpochMs = removedAtEpochMs,
        imageUrl = imageUrl,
    )

fun RemovedNextUpEntry.toEntity(serverId: String, userId: String): RemovedNextUpEntity =
    RemovedNextUpEntity(
        serverId = serverId,
        userId = userId,
        seriesId = seriesId,
        seriesName = seriesName,
        imageUrl = imageUrl,
        removedAtEpochMs = removedAtEpochMs,
    )

fun LibraryViewPrefEntity.toViewOptions(): LibraryViewOptions =
    DatabaseJson.decodeOrNull<LibraryViewOptions>(viewOptionsJson) ?: LibraryViewOptions()

fun LibraryViewPrefEntity.toSortOption(): LibrarySortOption =
    DatabaseJson.decodeOrNull<LibrarySortOption>(sortOptionJson) ?: LibrarySortOption()

fun LibraryViewPrefEntity.toFilter(): LibraryFilter =
    DatabaseJson.decodeOrNull<LibraryFilter>(filterJson) ?: LibraryFilter()

fun LibraryViewPrefEntity.toRememberedTab(): LibraryTab? =
    rememberedTab?.let { tab -> LibraryTab.entries.firstOrNull { it.name == tab } }

fun StreamChoiceEntity.toTrackSelection(): PlaybackTrackSelection {
    val source = when (scopeType) {
        StreamChoiceScope.ITEM -> TrackSelectionSource.ITEM_SAVED
        StreamChoiceScope.SEASON, StreamChoiceScope.SERIES -> TrackSelectionSource.SERIES_RULE
        else -> TrackSelectionSource.SERVER_DEFAULT
    }
    return PlaybackTrackSelection(
        mediaSourceId = mediaSourceId,
        audioStreamIndex = audioStreamIndex,
        subtitleStreamIndex = subtitleStreamIndex,
        subtitlesEnabled = subtitlesEnabled,
        subtitleDelayMs = subtitleDelayMs,
        audioSelectionSource = source,
        subtitleSelectionSource = source,
    )
}

fun PhotoFilterEntity.toFilterConfig(): VideoFilterConfig =
    DatabaseJson.decodeOrNull<VideoFilterConfig>(filterJson) ?: VideoFilterConfig()

fun VideoFilterConfig.toPhotoFilterEntity(
    serverId: String,
    userId: String,
    targetId: String,
    isAlbumDefault: Boolean = false,
    updatedAtEpochMs: Long = System.currentTimeMillis(),
): PhotoFilterEntity =
    PhotoFilterEntity(
        serverId = serverId,
        userId = userId,
        targetId = targetId,
        isAlbumDefault = isAlbumDefault,
        filterJson = DatabaseJson.encode(this),
        updatedAtEpochMs = updatedAtEpochMs,
    )

fun CachedMediaItemEntity.toMediaItemOrNull(): MediaItem? =
    DatabaseJson.decodeOrNull<MediaItem>(mediaItemJson)

fun MediaItem.toCachedEntity(
    serverId: String,
    userId: String,
    bucket: String,
    sortOrder: Int,
    cachedAtEpochMs: Long = System.currentTimeMillis(),
): CachedMediaItemEntity =
    CachedMediaItemEntity(
        serverId = serverId,
        userId = userId,
        bucket = bucket,
        itemId = id,
        sortOrder = sortOrder,
        mediaItemJson = DatabaseJson.encode(this),
        cachedAtEpochMs = cachedAtEpochMs,
    )

fun SeerrConfigEntity.toModel(): SeerrConfig =
    SeerrConfig(
        enabled = enabled,
        serverUrl = serverUrl,
        authMode = enumValueOrDefault(authMode, SeerrAuthMode.JELLYFIN),
        username = username,
        isPluginManaged = isPluginManaged,
        cacheImagesProxy = cacheImagesProxy,
        defaultMovieServerId = defaultMovieServerId,
        defaultMovieProfileId = defaultMovieProfileId,
        defaultMovieRootFolder = defaultMovieRootFolder,
        defaultTvServerId = defaultTvServerId,
        defaultTvProfileId = defaultTvProfileId,
        defaultTvRootFolder = defaultTvRootFolder,
    )

fun SeerrConfig.toEntity(
    serverId: String,
    userId: String,
    apiKey: String? = null,
    sessionCookie: String? = null,
    updatedAtEpochMs: Long = System.currentTimeMillis(),
): SeerrConfigEntity =
    SeerrConfigEntity(
        serverId = serverId,
        userId = userId,
        enabled = enabled,
        serverUrl = serverUrl,
        authMode = authMode.name,
        username = username,
        apiKey = apiKey,
        sessionCookie = sessionCookie,
        isPluginManaged = isPluginManaged,
        cacheImagesProxy = cacheImagesProxy,
        defaultMovieServerId = defaultMovieServerId,
        defaultMovieProfileId = defaultMovieProfileId,
        defaultMovieRootFolder = defaultMovieRootFolder,
        defaultTvServerId = defaultTvServerId,
        defaultTvProfileId = defaultTvProfileId,
        defaultTvRootFolder = defaultTvRootFolder,
        updatedAtEpochMs = updatedAtEpochMs,
    )
