package app.solstice.jellyfin.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import app.solstice.jellyfin.core.database.dao.CachedMediaItemDao
import app.solstice.jellyfin.core.database.dao.HomeRowConfigDao
import app.solstice.jellyfin.core.database.dao.LibraryViewPrefDao
import app.solstice.jellyfin.core.database.dao.PhotoFilterDao
import app.solstice.jellyfin.core.database.dao.RemovedNextUpDao
import app.solstice.jellyfin.core.database.dao.SearchHistoryDao
import app.solstice.jellyfin.core.database.dao.SeerrConfigDao
import app.solstice.jellyfin.core.database.dao.ServerDao
import app.solstice.jellyfin.core.database.dao.StreamChoiceDao
import app.solstice.jellyfin.core.database.dao.UserAccountDao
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

@Database(
    entities = [
        ServerEntity::class,
        UserAccountEntity::class,
        HomeRowConfigEntity::class,
        RemovedNextUpEntity::class,
        LibraryViewPrefEntity::class,
        StreamChoiceEntity::class,
        SearchHistoryEntity::class,
        PhotoFilterEntity::class,
        CachedMediaItemEntity::class,
        SeerrConfigEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class SolsticeDatabase : RoomDatabase() {
    abstract fun serverDao(): ServerDao
    abstract fun userAccountDao(): UserAccountDao
    abstract fun homeRowConfigDao(): HomeRowConfigDao
    abstract fun removedNextUpDao(): RemovedNextUpDao
    abstract fun libraryViewPrefDao(): LibraryViewPrefDao
    abstract fun streamChoiceDao(): StreamChoiceDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun photoFilterDao(): PhotoFilterDao
    abstract fun cachedMediaItemDao(): CachedMediaItemDao
    abstract fun seerrConfigDao(): SeerrConfigDao

    companion object {
        const val DATABASE_NAME = "solstice.db"
    }
}
