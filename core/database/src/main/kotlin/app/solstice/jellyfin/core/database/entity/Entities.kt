package app.solstice.jellyfin.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "servers")
data class ServerEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val url: String,
    val version: String? = null,
    val versionStatus: String = "UNKNOWN",
    val quickConnectEnabled: Boolean = false,
    val isDemo: Boolean = false,
    val hasCompanionPlugin: Boolean = false,
    val lastConnectedEpochMs: Long = 0L,
)

@Entity(
    tableName = "user_accounts",
    primaryKeys = ["serverId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ServerEntity::class,
            parentColumns = ["id"],
            childColumns = ["serverId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["serverId"])],
)
data class UserAccountEntity(
    val id: String,
    val serverId: String,
    val name: String,
    val avatarUrl: String? = null,
    val accessToken: String? = null,
    val pinHash: String? = null,
    val requireLogin: Boolean = false,
    val isAdmin: Boolean = false,
    val localeOverride: String? = null,
    val canDeleteMedia: Boolean = false,
    val hasLiveTvAccess: Boolean = false,
    val serverAudioLanguage: String? = null,
    val serverSubtitleLanguage: String? = null,
    val serverSubtitleMode: String = "DEFAULT",
    val preferredAudioLanguageOverride: String? = null,
    val preferredSubtitleLanguageOverride: String? = null,
    val subtitleModeOverride: String = "USE_USER_PROFILE",
    val lastUsedEpochMs: Long = 0L,
)

@Entity(
    tableName = "home_row_configs",
    primaryKeys = ["serverId", "userId", "rowId"],
    indices = [Index(value = ["serverId", "userId", "sortOrder"])],
)
data class HomeRowConfigEntity(
    val serverId: String,
    val userId: String,
    val rowId: String,
    val rowType: String,
    val title: String,
    val parentId: String? = null,
    val collectionType: String? = null,
    val itemKindFilter: String? = null,
    val customEndpointPath: String? = null,
    val sortOptionJson: String? = null,
    val filterJson: String? = null,
    val viewOptionsJson: String? = null,
    val syncSource: String = "LOCAL",
    val enabled: Boolean = true,
    val pinned: Boolean = true,
    val sortOrder: Int = 0,
)

@Entity(
    tableName = "removed_next_up",
    primaryKeys = ["serverId", "userId", "seriesId"],
    indices = [Index(value = ["serverId", "userId"])],
)
data class RemovedNextUpEntity(
    val serverId: String,
    val userId: String,
    val seriesId: String,
    val seriesName: String,
    val imageUrl: String? = null,
    val removedAtEpochMs: Long,
)

@Entity(
    tableName = "library_view_prefs",
    primaryKeys = ["serverId", "userId", "libraryId"],
    indices = [Index(value = ["serverId", "userId", "drawerSortOrder"])],
)
data class LibraryViewPrefEntity(
    val serverId: String,
    val userId: String,
    val libraryId: String,
    val rememberedTab: String? = null,
    val sortOptionJson: String? = null,
    val filterJson: String? = null,
    val viewOptionsJson: String? = null,
    val isPinnedInDrawer: Boolean = true,
    val drawerSortOrder: Int = 0,
    val updatedAtEpochMs: Long = 0L,
)

object StreamChoiceScope {
    const val ITEM = "ITEM"
    const val SEASON = "SEASON"
    const val SERIES = "SERIES"
}

/**
 * Persists Wholphin's 3-tier stream/audio/subtitle choice hierarchy (ITEM -> SEASON -> SERIES)
 * plus per-track subtitle delay offset and track fingerprints for cross-episode fuzzy matching.
 */
@Entity(
    tableName = "stream_choices",
    primaryKeys = ["serverId", "userId", "scopeType", "targetId"],
    indices = [Index(value = ["serverId", "userId", "targetId"])],
)
data class StreamChoiceEntity(
    val serverId: String,
    val userId: String,
    val scopeType: String = StreamChoiceScope.ITEM,
    val targetId: String,
    val mediaSourceId: String? = null,
    val audioStreamIndex: Int? = null,
    val subtitleStreamIndex: Int? = null,
    val subtitlesEnabled: Boolean = true,
    val subtitleDelayMs: Long = 0L,
    val audioLanguage: String? = null,
    val audioChannels: Int? = null,
    val audioTitle: String? = null,
    val subtitleLanguage: String? = null,
    val subtitleForced: Boolean = false,
    val subtitleSdh: Boolean = false,
    val subtitleExternal: Boolean = false,
    val subtitleSignsSongs: Boolean = false,
    val subtitleTitle: String? = null,
    val updatedAtEpochMs: Long = 0L,
)

@Entity(
    tableName = "search_history",
    primaryKeys = ["serverId", "userId", "normalizedQuery"],
    indices = [Index(value = ["serverId", "userId", "searchedAtEpochMs"])],
)
data class SearchHistoryEntity(
    val serverId: String,
    val userId: String,
    val normalizedQuery: String,
    val query: String,
    val searchedAtEpochMs: Long,
)

@Entity(
    tableName = "photo_filters",
    primaryKeys = ["serverId", "userId", "targetId", "isAlbumDefault"],
    indices = [Index(value = ["serverId", "userId", "targetId"])],
)
data class PhotoFilterEntity(
    val serverId: String,
    val userId: String,
    val targetId: String,
    val isAlbumDefault: Boolean = false,
    val filterJson: String,
    val updatedAtEpochMs: Long = 0L,
)

@Entity(
    tableName = "cached_media_items",
    primaryKeys = ["serverId", "userId", "bucket", "itemId"],
    indices = [Index(value = ["serverId", "userId", "bucket", "sortOrder"])],
)
data class CachedMediaItemEntity(
    val serverId: String,
    val userId: String,
    val bucket: String,
    val itemId: String,
    val sortOrder: Int = 0,
    val mediaItemJson: String,
    val cachedAtEpochMs: Long = 0L,
)

@Entity(
    tableName = "seerr_configs",
    primaryKeys = ["serverId", "userId"],
)
data class SeerrConfigEntity(
    val serverId: String,
    val userId: String,
    val enabled: Boolean = false,
    val serverUrl: String = "",
    val authMode: String = "JELLYFIN",
    val username: String? = null,
    val apiKey: String? = null,
    val sessionCookie: String? = null,
    val isPluginManaged: Boolean = false,
    val cacheImagesProxy: Boolean = false,
    val defaultMovieServerId: Int? = null,
    val defaultMovieProfileId: Int? = null,
    val defaultMovieRootFolder: String? = null,
    val defaultTvServerId: Int? = null,
    val defaultTvProfileId: Int? = null,
    val defaultTvRootFolder: String? = null,
    val updatedAtEpochMs: Long = 0L,
)
