package app.solstice.jellyfin.core.data.di

import app.solstice.jellyfin.core.data.repository.AuthRepositoryImpl
import app.solstice.jellyfin.core.data.repository.DiagnosticsRepositoryImpl
import app.solstice.jellyfin.core.data.repository.HomeRepositoryImpl
import app.solstice.jellyfin.core.data.repository.LibraryRepositoryImpl
import app.solstice.jellyfin.core.data.repository.LiveTvRepositoryImpl
import app.solstice.jellyfin.core.data.repository.MediaDetailsRepositoryImpl
import app.solstice.jellyfin.core.data.repository.MusicRepositoryImpl
import app.solstice.jellyfin.core.data.repository.PhotoRepositoryImpl
import app.solstice.jellyfin.core.data.repository.PlaybackRepositoryImpl
import app.solstice.jellyfin.core.data.repository.SearchRepositoryImpl
import app.solstice.jellyfin.core.data.repository.SeerrRepositoryImpl
import app.solstice.jellyfin.core.data.repository.SettingsRepositoryImpl
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.DiagnosticsRepository
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.LiveTvRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.model.repository.PhotoRepository
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import app.solstice.jellyfin.core.model.repository.SearchRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindHomeRepository(impl: HomeRepositoryImpl): HomeRepository

    @Binds
    @Singleton
    abstract fun bindLibraryRepository(impl: LibraryRepositoryImpl): LibraryRepository

    @Binds
    @Singleton
    abstract fun bindMediaDetailsRepository(impl: MediaDetailsRepositoryImpl): MediaDetailsRepository

    @Binds
    @Singleton
    abstract fun bindPlaybackRepository(impl: PlaybackRepositoryImpl): PlaybackRepository

    @Binds
    @Singleton
    abstract fun bindLiveTvRepository(impl: LiveTvRepositoryImpl): LiveTvRepository

    @Binds
    @Singleton
    abstract fun bindMusicRepository(impl: MusicRepositoryImpl): MusicRepository

    @Binds
    @Singleton
    abstract fun bindPhotoRepository(impl: PhotoRepositoryImpl): PhotoRepository

    @Binds
    @Singleton
    abstract fun bindSearchRepository(impl: SearchRepositoryImpl): SearchRepository

    @Binds
    @Singleton
    abstract fun bindSeerrRepository(impl: SeerrRepositoryImpl): SeerrRepository

    @Binds
    @Singleton
    abstract fun bindDiagnosticsRepository(impl: DiagnosticsRepositoryImpl): DiagnosticsRepository
}
