package app.solstice.jellyfin.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import app.solstice.jellyfin.core.model.AppPreferences
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AppPrefsDataStore

@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SessionPrefsDataStore

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {

    private const val APP_PREFERENCES_FILE = "solstice_app_preferences.json"
    private const val SESSION_PREFERENCES_NAME = "solstice_session_prefs"

    @Provides
    @Singleton
    @AppPrefsDataStore
    fun provideAppPreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<AppPreferences> =
        DataStoreFactory.create(
            serializer = AppPreferencesSerializer,
            corruptionHandler = ReplaceFileCorruptionHandler { AppPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.dataStoreFile(APP_PREFERENCES_FILE) },
        )

    @Provides
    @Singleton
    @SessionPrefsDataStore
    fun provideSessionPreferencesDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob()),
            produceFile = { context.preferencesDataStoreFile(SESSION_PREFERENCES_NAME) },
        )
}
