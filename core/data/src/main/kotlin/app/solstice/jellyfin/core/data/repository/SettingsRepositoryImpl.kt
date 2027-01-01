package app.solstice.jellyfin.core.data.repository

import android.content.Context
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.core.model.runAppCatching
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val demoState: DemoCinemaState,
) : SettingsRepository {

    override val preferences: Flow<AppPreferences> = preferencesDataSource.preferences

    override suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        preferencesDataSource.updatePreferences(transform)
    }

    override suspend fun resetSubtitleStyle(isHdr: Boolean) {
        preferencesDataSource.resetSubtitleStyle(isHdr)
    }

    override suspend fun clearImageCache(): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            runAppCatching("Failed to clear image cache") {
                File(context.cacheDir, "image_cache").deleteRecursively()
                File(context.cacheDir, "coil3_disk_cache").deleteRecursively()
                Unit
            }
        }

    override suspend fun getScreensaverItems(limit: Int): AppResult<List<MediaItem>> {
        val prefs = preferencesDataSource.preferences.first()
        val allowed = prefs.screensaver.includeTypes.ifEmpty { setOf(MediaType.MOVIE, MediaType.SERIES) }
        val pool = demoState.items.value
            .filter { it.type in allowed && !it.backdropImageUrl.isNullOrBlank() }
            .shuffled()
            .take(limit)
        return AppResult.Success(pool)
    }
}
