package app.solstice.jellyfin.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import app.solstice.jellyfin.core.database.entity.CachedMediaItemEntity
import app.solstice.jellyfin.core.database.entity.HomeRowConfigEntity
import app.solstice.jellyfin.core.database.entity.LibraryViewPrefEntity
import app.solstice.jellyfin.core.database.entity.PhotoFilterEntity
import app.solstice.jellyfin.core.database.entity.RemovedNextUpEntity
import app.solstice.jellyfin.core.database.entity.SearchHistoryEntity
import app.solstice.jellyfin.core.database.entity.SeerrConfigEntity
import app.solstice.jellyfin.core.database.entity.ServerEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceEntity
import app.solstice.jellyfin.core.database.entity.UserAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ServerDao {
    @Query("SELECT * FROM servers ORDER BY lastConnectedEpochMs DESC, name ASC")
    fun observeAll(): Flow<List<ServerEntity>>

    @Query("SELECT * FROM servers ORDER BY lastConnectedEpochMs DESC, name ASC")
    suspend fun getAll(): List<ServerEntity>

    @Query("SELECT * FROM servers WHERE id = :serverId LIMIT 1")
    suspend fun getById(serverId: String): ServerEntity?

    @Upsert
    suspend fun upsert(server: ServerEntity)

    @Query("DELETE FROM servers WHERE id = :serverId")
    suspend fun deleteById(serverId: String)
}

@Dao
interface UserAccountDao {
    @Query("SELECT * FROM user_accounts WHERE serverId = :serverId ORDER BY lastUsedEpochMs DESC, name ASC")
    fun observeUsersForServer(serverId: String): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts WHERE serverId = :serverId ORDER BY lastUsedEpochMs DESC, name ASC")
    suspend fun getUsersForServer(serverId: String): List<UserAccountEntity>

    @Query("SELECT * FROM user_accounts WHERE serverId = :serverId AND id = :userId LIMIT 1")
    suspend fun getUser(serverId: String, userId: String): UserAccountEntity?

    @Query("SELECT accessToken FROM user_accounts WHERE serverId = :serverId AND id = :userId LIMIT 1")
    suspend fun getAccessToken(serverId: String, userId: String): String?

    @Upsert
    suspend fun upsert(user: UserAccountEntity)

    @Query("UPDATE user_accounts SET pinHash = :pinHash, requireLogin = 0 WHERE serverId = :serverId AND id = :userId")
    suspend fun updatePinHash(serverId: String, userId: String, pinHash: String?)

    @Query("UPDATE user_accounts SET requireLogin = :requireLogin, pinHash = NULL WHERE serverId = :serverId AND id = :userId")
    suspend fun updateRequireLogin(serverId: String, userId: String, requireLogin: Boolean)

    @Query("UPDATE user_accounts SET localeOverride = :localeTag WHERE serverId = :serverId AND id = :userId")
    suspend fun updateLocale(serverId: String, userId: String, localeTag: String?)

    @Query(
        """
        UPDATE user_accounts
        SET preferredAudioLanguageOverride = :audioLang,
            preferredSubtitleLanguageOverride = :subtitleLang,
            subtitleModeOverride = :subtitleMode
        WHERE serverId = :serverId AND id = :userId
        """,
    )
    suspend fun updateLanguageOverrides(
        serverId: String,
        userId: String,
        audioLang: String?,
        subtitleLang: String?,
        subtitleMode: String,
    )

    @Query("UPDATE user_accounts SET accessToken = NULL WHERE serverId = :serverId AND id = :userId")
    suspend fun clearAccessToken(serverId: String, userId: String)

    @Query("DELETE FROM user_accounts WHERE serverId = :serverId AND id = :userId")
    suspend fun deleteUser(serverId: String, userId: String)
}

@Dao
interface HomeRowConfigDao {
    @Query("SELECT * FROM home_row_configs WHERE serverId = :serverId AND userId = :userId ORDER BY sortOrder ASC")
    fun observeRows(serverId: String, userId: String): Flow<List<HomeRowConfigEntity>>

    @Query("SELECT * FROM home_row_configs WHERE serverId = :serverId AND userId = :userId ORDER BY sortOrder ASC")
    suspend fun getRows(serverId: String, userId: String): List<HomeRowConfigEntity>

    @Upsert
    suspend fun upsert(row: HomeRowConfigEntity)

    @Upsert
    suspend fun upsertAll(rows: List<HomeRowConfigEntity>)

    @Query("DELETE FROM home_row_configs WHERE serverId = :serverId AND userId = :userId AND rowId = :rowId")
    suspend fun deleteRow(serverId: String, userId: String, rowId: String)

    @Query("DELETE FROM home_row_configs WHERE serverId = :serverId AND userId = :userId")
    suspend fun clearForUser(serverId: String, userId: String)

    @Transaction
    suspend fun replaceAllForUser(
        serverId: String,
        userId: String,
        rows: List<HomeRowConfigEntity>,
    ) {
        clearForUser(serverId, userId)
        if (rows.isNotEmpty()) {
            upsertAll(rows)
        }
    }
}

@Dao
interface RemovedNextUpDao {
    @Query("SELECT * FROM removed_next_up WHERE serverId = :serverId AND userId = :userId ORDER BY removedAtEpochMs DESC")
    fun observeAll(serverId: String, userId: String): Flow<List<RemovedNextUpEntity>>

    @Query("SELECT * FROM removed_next_up WHERE serverId = :serverId AND userId = :userId ORDER BY removedAtEpochMs DESC")
    suspend fun getAll(serverId: String, userId: String): List<RemovedNextUpEntity>

    @Query("SELECT * FROM removed_next_up WHERE serverId = :serverId AND userId = :userId AND seriesId = :seriesId LIMIT 1")
    suspend fun get(serverId: String, userId: String, seriesId: String): RemovedNextUpEntity?

    @Upsert
    suspend fun upsert(entry: RemovedNextUpEntity)

    @Query("DELETE FROM removed_next_up WHERE serverId = :serverId AND userId = :userId AND seriesId = :seriesId")
    suspend fun delete(serverId: String, userId: String, seriesId: String)

    @Query("DELETE FROM removed_next_up WHERE removedAtEpochMs < :cutoffEpochMs")
    suspend fun pruneOlderThan(cutoffEpochMs: Long)
}

@Dao
interface LibraryViewPrefDao {
    @Query("SELECT * FROM library_view_prefs WHERE serverId = :serverId AND userId = :userId AND libraryId = :libraryId LIMIT 1")
    fun observe(serverId: String, userId: String, libraryId: String): Flow<LibraryViewPrefEntity?>

    @Query("SELECT * FROM library_view_prefs WHERE serverId = :serverId AND userId = :userId ORDER BY drawerSortOrder ASC")
    fun observeAllForUser(serverId: String, userId: String): Flow<List<LibraryViewPrefEntity>>

    @Query("SELECT * FROM library_view_prefs WHERE serverId = :serverId AND userId = :userId AND libraryId = :libraryId LIMIT 1")
    suspend fun get(serverId: String, userId: String, libraryId: String): LibraryViewPrefEntity?

    @Upsert
    suspend fun upsert(pref: LibraryViewPrefEntity)

    @Upsert
    suspend fun upsertAll(prefs: List<LibraryViewPrefEntity>)

    @Query("DELETE FROM library_view_prefs WHERE serverId = :serverId AND userId = :userId AND libraryId = :libraryId")
    suspend fun deleteForLibrary(serverId: String, userId: String, libraryId: String)
}

@Dao
interface StreamChoiceDao {
    @Query(
        """
        SELECT * FROM stream_choices
        WHERE serverId = :serverId AND userId = :userId AND scopeType = :scopeType AND targetId = :targetId
        LIMIT 1
        """,
    )
    suspend fun get(
        serverId: String,
        userId: String,
        scopeType: String,
        targetId: String,
    ): StreamChoiceEntity?

    @Query(
        """
        SELECT * FROM stream_choices
        WHERE serverId = :serverId AND userId = :userId AND targetId IN (:targetIds)
        """,
    )
    suspend fun getForTargets(
        serverId: String,
        userId: String,
        targetIds: List<String>,
    ): List<StreamChoiceEntity>

    @Upsert
    suspend fun upsert(choice: StreamChoiceEntity)

    @Query(
        """
        UPDATE stream_choices
        SET subtitleDelayMs = :delayMs, updatedAtEpochMs = :updatedAtEpochMs
        WHERE serverId = :serverId AND userId = :userId AND scopeType = :scopeType AND targetId = :targetId
        """,
    )
    suspend fun updateSubtitleDelay(
        serverId: String,
        userId: String,
        scopeType: String,
        targetId: String,
        delayMs: Long,
        updatedAtEpochMs: Long,
    )

    @Query(
        """
        DELETE FROM stream_choices
        WHERE serverId = :serverId AND userId = :userId AND scopeType = :scopeType AND targetId = :targetId
        """,
    )
    suspend fun delete(
        serverId: String,
        userId: String,
        scopeType: String,
        targetId: String,
    )

    @Query("DELETE FROM stream_choices WHERE serverId = :serverId AND userId = :userId")
    suspend fun clearForUser(serverId: String, userId: String)
}

@Dao
interface SearchHistoryDao {
    @Query(
        """
        SELECT * FROM search_history
        WHERE serverId = :serverId AND userId = :userId
        ORDER BY searchedAtEpochMs DESC
        LIMIT :limit
        """,
    )
    fun observeRecent(serverId: String, userId: String, limit: Int = 20): Flow<List<SearchHistoryEntity>>

    @Upsert
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query(
        """
        DELETE FROM search_history
        WHERE serverId = :serverId AND userId = :userId AND normalizedQuery = :normalizedQuery
        """,
    )
    suspend fun delete(serverId: String, userId: String, normalizedQuery: String)

    @Query("DELETE FROM search_history WHERE serverId = :serverId AND userId = :userId")
    suspend fun clearForUser(serverId: String, userId: String)
}

@Dao
interface PhotoFilterDao {
    @Query(
        """
        SELECT * FROM photo_filters
        WHERE serverId = :serverId AND userId = :userId AND targetId = :targetId AND isAlbumDefault = :isAlbumDefault
        LIMIT 1
        """,
    )
    suspend fun getFilter(
        serverId: String,
        userId: String,
        targetId: String,
        isAlbumDefault: Boolean = false,
    ): PhotoFilterEntity?

    @Query(
        """
        SELECT * FROM photo_filters
        WHERE serverId = :serverId AND userId = :userId AND targetId = :targetId AND isAlbumDefault = :isAlbumDefault
        LIMIT 1
        """,
    )
    fun observeFilter(
        serverId: String,
        userId: String,
        targetId: String,
        isAlbumDefault: Boolean = false,
    ): Flow<PhotoFilterEntity?>

    @Upsert
    suspend fun upsert(entity: PhotoFilterEntity)

    @Query(
        """
        DELETE FROM photo_filters
        WHERE serverId = :serverId AND userId = :userId AND targetId = :targetId AND isAlbumDefault = :isAlbumDefault
        """,
    )
    suspend fun deleteFilter(
        serverId: String,
        userId: String,
        targetId: String,
        isAlbumDefault: Boolean = false,
    )
}

@Dao
interface CachedMediaItemDao {
    @Query(
        """
        SELECT * FROM cached_media_items
        WHERE serverId = :serverId AND userId = :userId AND bucket = :bucket
        ORDER BY sortOrder ASC
        """,
    )
    fun observeBucket(serverId: String, userId: String, bucket: String): Flow<List<CachedMediaItemEntity>>

    @Query(
        """
        SELECT * FROM cached_media_items
        WHERE serverId = :serverId AND userId = :userId AND bucket = :bucket
        ORDER BY sortOrder ASC
        """,
    )
    suspend fun getBucket(serverId: String, userId: String, bucket: String): List<CachedMediaItemEntity>

    @Upsert
    suspend fun upsertAll(items: List<CachedMediaItemEntity>)

    @Query("DELETE FROM cached_media_items WHERE serverId = :serverId AND userId = :userId AND bucket = :bucket")
    suspend fun clearBucket(serverId: String, userId: String, bucket: String)

    @Query("DELETE FROM cached_media_items WHERE cachedAtEpochMs < :cutoffEpochMs")
    suspend fun clearOlderThan(cutoffEpochMs: Long)

    @Transaction
    suspend fun replaceBucket(
        serverId: String,
        userId: String,
        bucket: String,
        items: List<CachedMediaItemEntity>,
    ) {
        clearBucket(serverId, userId, bucket)
        if (items.isNotEmpty()) {
            upsertAll(items)
        }
    }
}

@Dao
interface SeerrConfigDao {
    @Query("SELECT * FROM seerr_configs WHERE serverId = :serverId AND userId = :userId LIMIT 1")
    fun observe(serverId: String, userId: String): Flow<SeerrConfigEntity?>

    @Query("SELECT * FROM seerr_configs WHERE serverId = :serverId AND userId = :userId LIMIT 1")
    suspend fun get(serverId: String, userId: String): SeerrConfigEntity?

    @Upsert
    suspend fun upsert(config: SeerrConfigEntity)

    @Query("DELETE FROM seerr_configs WHERE serverId = :serverId AND userId = :userId")
    suspend fun delete(serverId: String, userId: String)
}
