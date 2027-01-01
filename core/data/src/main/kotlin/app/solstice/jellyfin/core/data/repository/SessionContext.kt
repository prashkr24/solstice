package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.network.jellyfin.JellyfinClientManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.jellyfin.sdk.api.client.ApiClient
import timber.log.Timber
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared active-session helper injected across all `:core:data` repositories to determine
 * Demo Cinema Mode vs authenticated Jellyfin session IDs cleanly.
 */
@Singleton
class SessionContext @Inject constructor(
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val clientManager: JellyfinClientManager,
) {
    val apiClient: ApiClient
        get() = clientManager.activeApiClient

    val activeBaseUrl: String?
        get() = clientManager.activeSession.value?.baseUrl ?: apiClient.baseUrl

    val activeAccessToken: String?
        get() = clientManager.activeSession.value?.accessToken ?: apiClient.accessToken

    val activeServerVersion: String?
        get() = clientManager.activeSession.value?.serverVersion

    suspend fun isDemoMode(): Boolean {
        val pointer = preferencesDataSource.sessionPointer.first()
        return pointer.isDemoMode || pointer.activeServerId == DemoCinemaCatalog.DEMO_SERVER_ID
    }

    suspend fun activeServerId(): String {
        val pointer = preferencesDataSource.sessionPointer.first()
        return pointer.activeServerId
            ?: clientManager.activeSession.value?.serverId
            ?: DemoCinemaCatalog.DEMO_SERVER_ID
    }

    suspend fun activeUserId(): String {
        val pointer = preferencesDataSource.sessionPointer.first()
        return pointer.activeUserId
            ?: clientManager.activeSession.value?.userId
            ?: DemoCinemaCatalog.DEMO_USER_ID
    }

    suspend fun activeUserUuidOrNull(): UUID? =
        runCatching { UUID.fromString(activeUserId()) }.getOrNull()

    fun parseUuidOrNull(raw: String?): UUID? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { UUID.fromString(it) }.getOrNull() }
}

internal suspend inline fun <T> runRepoCall(
    defaultMessage: String,
    crossinline block: suspend () -> T,
): AppResult<T> = try {
    AppResult.Success(block())
} catch (ce: CancellationException) {
    throw ce
} catch (t: Throwable) {
    Timber.w(t, defaultMessage)
    AppResult.Error(
        message = t.message?.takeIf { it.isNotBlank() } ?: defaultMessage,
        cause = t,
        isNetworkError = t is IOException,
    )
}
