package app.solstice.jellyfin.core.database

import android.content.Context
import androidx.room.Room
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSolsticeDatabase(
        @ApplicationContext context: Context,
    ): SolsticeDatabase =
        Room.databaseBuilder(
            context,
            SolsticeDatabase::class.java,
            SolsticeDatabase.DATABASE_NAME,
        )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideServerDao(db: SolsticeDatabase): ServerDao = db.serverDao()

    @Provides
    fun provideUserAccountDao(db: SolsticeDatabase): UserAccountDao = db.userAccountDao()

    @Provides
    fun provideHomeRowConfigDao(db: SolsticeDatabase): HomeRowConfigDao = db.homeRowConfigDao()

    @Provides
    fun provideRemovedNextUpDao(db: SolsticeDatabase): RemovedNextUpDao = db.removedNextUpDao()

    @Provides
    fun provideLibraryViewPrefDao(db: SolsticeDatabase): LibraryViewPrefDao = db.libraryViewPrefDao()

    @Provides
    fun provideStreamChoiceDao(db: SolsticeDatabase): StreamChoiceDao = db.streamChoiceDao()

    @Provides
    fun provideSearchHistoryDao(db: SolsticeDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    fun providePhotoFilterDao(db: SolsticeDatabase): PhotoFilterDao = db.photoFilterDao()

    @Provides
    fun provideCachedMediaItemDao(db: SolsticeDatabase): CachedMediaItemDao = db.cachedMediaItemDao()

    @Provides
    fun provideSeerrConfigDao(db: SolsticeDatabase): SeerrConfigDao = db.seerrConfigDao()
}
