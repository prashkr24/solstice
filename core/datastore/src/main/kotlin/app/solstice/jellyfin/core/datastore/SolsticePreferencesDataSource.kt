package app.solstice.jellyfin.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppearancePreferences
import app.solstice.jellyfin.core.model.EpgPreferences
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.HomePreferences
import app.solstice.jellyfin.core.model.MpvPreferences
import app.solstice.jellyfin.core.model.MusicPreferences
import app.solstice.jellyfin.core.model.PhotoPreferences
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.ScreensaverPreferences
import app.solstice.jellyfin.core.model.SearchPreferences
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SkipSegmentPreferences
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.core.model.SystemPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reactive single source of truth for [AppPreferences] and active [SessionPointer] state.
 */
@Singleton
class SolsticePreferencesDataSource @Inject constructor(
    @param:AppPrefsDataStore private val appPreferencesStore: DataStore<AppPreferences>,
    @param:SessionPrefsDataStore private val sessionPreferencesStore: DataStore<Preferences>,
) {
    val preferences: Flow<AppPreferences> =
        appPreferencesStore.data.catch { exception ->
            if (exception is IOException) {
                Timber.e(exception, "Error reading AppPreferences DataStore; emitting defaults")
                emit(AppPreferences())
            } else {
                throw exception
            }
        }

    val sessionPointer: Flow<SessionPointer> =
        sessionPreferencesStore.data
            .catch { exception ->
                if (exception is IOException) {
                    Timber.e(exception, "Error reading SessionPointer DataStore; emitting empty")
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                SessionPointer(
                    activeServerId = prefs[KEY_ACTIVE_SERVER_ID],
                    activeUserId = prefs[KEY_ACTIVE_USER_ID],
                    deviceId = prefs[KEY_DEVICE_ID].orEmpty(),
                    isDemoMode = prefs[KEY_IS_DEMO_MODE] ?: false,
                    lastRouteJson = prefs[KEY_LAST_ROUTE_JSON],
                )
            }

    val deviceId: Flow<String> = sessionPointer.map { it.deviceId }

    suspend fun getOrCreateDeviceId(): String {
        val current = sessionPointer.first().deviceId
        if (current.isNotBlank()) return current
        val generated = UUID.randomUUID().toString()
        sessionPreferencesStore.edit { prefs ->
            if (prefs[KEY_DEVICE_ID].isNullOrBlank()) {
                prefs[KEY_DEVICE_ID] = generated
            }
        }
        return sessionPointer.first().deviceId
    }

    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        appPreferencesStore.updateData(transform)
    }

    suspend fun updateAppearance(transform: (AppearancePreferences) -> AppearancePreferences) {
        updatePreferences { it.copy(appearance = transform(it.appearance)) }
    }

    suspend fun updateHome(transform: (HomePreferences) -> HomePreferences) {
        updatePreferences { it.copy(home = transform(it.home)) }
    }

    suspend fun updatePlayback(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        updatePreferences { it.copy(playback = transform(it.playback)) }
    }

    suspend fun updateExoPlayerOverrides(transform: (ExoPlayerOverrides) -> ExoPlayerOverrides) {
        updatePlayback { it.copy(exoPlayerOverrides = transform(it.exoPlayerOverrides)) }
    }

    suspend fun updateMpv(transform: (MpvPreferences) -> MpvPreferences) {
        updatePlayback { it.copy(mpv = transform(it.mpv)) }
    }

    suspend fun updateSkipSegments(transform: (SkipSegmentPreferences) -> SkipSegmentPreferences) {
        updatePlayback { it.copy(skipSegments = transform(it.skipSegments)) }
    }

    suspend fun updateSubtitleStyle(
        isHdr: Boolean = false,
        transform: (SubtitleStyleConfig) -> SubtitleStyleConfig,
    ) {
        updatePreferences { prefs ->
            if (isHdr) {
                prefs.copy(hdrSubtitleStyle = transform(prefs.hdrSubtitleStyle))
            } else {
                prefs.copy(subtitleStyle = transform(prefs.subtitleStyle))
            }
        }
    }

    suspend fun resetSubtitleStyle(isHdr: Boolean = false) {
        updatePreferences { prefs ->
            if (isHdr) {
                prefs.copy(hdrSubtitleStyle = SubtitleStyleConfig(useSeparateHdrStyle = prefs.subtitleStyle.useSeparateHdrStyle))
            } else {
                prefs.copy(subtitleStyle = SubtitleStyleConfig(useSeparateHdrStyle = prefs.subtitleStyle.useSeparateHdrStyle))
            }
        }
    }

    suspend fun updateLiveTv(transform: (EpgPreferences) -> EpgPreferences) {
        updatePreferences { it.copy(liveTv = transform(it.liveTv)) }
    }

    suspend fun updateScreensaver(transform: (ScreensaverPreferences) -> ScreensaverPreferences) {
        updatePreferences { it.copy(screensaver = transform(it.screensaver)) }
    }

    suspend fun updateSearch(transform: (SearchPreferences) -> SearchPreferences) {
        updatePreferences { it.copy(search = transform(it.search)) }
    }

    suspend fun updateMusic(transform: (MusicPreferences) -> MusicPreferences) {
        updatePreferences { it.copy(music = transform(it.music)) }
    }

    suspend fun updatePhoto(transform: (PhotoPreferences) -> PhotoPreferences) {
        updatePreferences { it.copy(photo = transform(it.photo)) }
    }

    suspend fun updateSeerr(transform: (SeerrConfig) -> SeerrConfig) {
        updatePreferences { it.copy(seerr = transform(it.seerr)) }
    }

    suspend fun updateExperimental(transform: (ExperimentalPreferences) -> ExperimentalPreferences) {
        updatePreferences { it.copy(experimental = transform(it.experimental)) }
    }

    suspend fun updateSystem(transform: (SystemPreferences) -> SystemPreferences) {
        updatePreferences { it.copy(system = transform(it.system)) }
    }

    suspend fun setActiveSession(
        serverId: String?,
        userId: String?,
        isDemoMode: Boolean = false,
    ) {
        sessionPreferencesStore.edit { prefs ->
            if (serverId.isNullOrBlank()) prefs.remove(KEY_ACTIVE_SERVER_ID) else prefs[KEY_ACTIVE_SERVER_ID] = serverId
            if (userId.isNullOrBlank()) prefs.remove(KEY_ACTIVE_USER_ID) else prefs[KEY_ACTIVE_USER_ID] = userId
            prefs[KEY_IS_DEMO_MODE] = isDemoMode
        }
        if (isDemoMode) {
            updateSystem { it.copy(demoModeEnabled = true) }
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        sessionPreferencesStore.edit { prefs ->
            prefs[KEY_IS_DEMO_MODE] = enabled
        }
        updateSystem { it.copy(demoModeEnabled = enabled) }
    }

    suspend fun setLastRouteJson(routeJson: String?) {
        sessionPreferencesStore.edit { prefs ->
            if (routeJson.isNullOrBlank()) {
                prefs.remove(KEY_LAST_ROUTE_JSON)
            } else {
                prefs[KEY_LAST_ROUTE_JSON] = routeJson
            }
        }
    }

    suspend fun clearSession() {
        sessionPreferencesStore.edit { prefs ->
            prefs.remove(KEY_ACTIVE_SERVER_ID)
            prefs.remove(KEY_ACTIVE_USER_ID)
            prefs[KEY_IS_DEMO_MODE] = false
            prefs.remove(KEY_LAST_ROUTE_JSON)
        }
        updateSystem { it.copy(demoModeEnabled = false) }
    }

    companion object {
        private val KEY_ACTIVE_SERVER_ID = stringPreferencesKey("active_server_id")
        private val KEY_ACTIVE_USER_ID = stringPreferencesKey("active_user_id")
        private val KEY_DEVICE_ID = stringPreferencesKey("device_id")
        private val KEY_IS_DEMO_MODE = booleanPreferencesKey("is_demo_mode")
        private val KEY_LAST_ROUTE_JSON = stringPreferencesKey("last_route_json")
    }
}
