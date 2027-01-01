package app.solstice.jellyfin.core.player

import androidx.media3.common.util.UnstableApi
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/**
 * Application-scoped [CoroutineScope] for `:core:player` controllers and tickers.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class PlayerScope

/**
 * Hilt DI module for `:core:player`, exposing [PlaybackEngine], [SolsticePlaybackController],
 * [SolsticeMusicController], [TrackPreferenceStore], [JellyfinDeviceProfileBuilder],
 * [StreamChoiceResolver], [SubtitleStyleMapper], [MediaSegmentSkipController],
 * [NextUpController], [TrickplayTileLoader], [RefreshRateController],
 * [ExternalPlayerLauncher], and [PlaybackStatsCollector].
 */
@Module
@InstallIn(SingletonComponent::class)
@UnstableApi
abstract class PlayerBindingsModule {

    @Binds
    @Singleton
    abstract fun bindPlaybackEngine(
        controller: SolsticePlaybackController,
    ): PlaybackEngine

    @Binds
    @Singleton
    abstract fun bindTrackPreferenceStore(
        store: InMemoryTrackPreferenceStore,
    ): TrackPreferenceStore
}

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    @Provides
    @Singleton
    @PlayerScope
    fun providePlayerCoroutineScope(): CoroutineScope =
        CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
