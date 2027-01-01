package app.solstice.jellyfin.core.network.di

import app.solstice.jellyfin.core.network.BuildConfig
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import app.solstice.jellyfin.core.network.http.HttpClientFactory
import app.solstice.jellyfin.core.network.http.SeerrCookieJar
import app.solstice.jellyfin.core.network.http.SolsticeClientConfig
import app.solstice.jellyfin.core.network.jellyfin.JellyfinClientManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.OkHttpClient
import org.jellyfin.sdk.Jellyfin
import org.jellyfin.sdk.api.client.ApiClient
import javax.inject.Singleton

/**
 * Hilt dependency injection module for `:core:network`.
 *
 * Exposes:
 * - `@NetworkJson Json`
 * - `SolsticeClientConfig`
 * - `@StandardOkHttpClient OkHttpClient` (public traffic, zero Jellyfin credential leakage)
 * - `@AuthOkHttpClient OkHttpClient` & `Call.Factory` (host-scoped Jellyfin auth for Coil/Media3)
 * - `@SeerrOkHttpClient OkHttpClient` (isolated cookie jar for Seerr/Jellyseerr)
 * - `Jellyfin` SDK singleton & active `ApiClient`
 *
 * `@Singleton` classes (`ActiveSessionCredentialsProvider`, `SeerrCookieJar`, `CoilNetworkBridge`,
 * `JellyfinImageUrlBuilder`, `JellyfinWebSocketManager`, `JellyfinClientManager`, `SeerrApiClient`,
 * `GitHubReleaseClient`, `CompanionApiClient`) are bound via constructor injection.
 */
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    @NetworkJson
    fun provideNetworkJson(): Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideSolsticeClientConfig(): SolsticeClientConfig = SolsticeClientConfig()

    @Provides
    @Singleton
    @StandardOkHttpClient
    fun provideStandardOkHttpClient(
        config: SolsticeClientConfig,
    ): OkHttpClient = HttpClientFactory.createStandardClient(
        config = config,
        enableHttpLogging = BuildConfig.DEBUG,
    )

    @Provides
    @Singleton
    @AuthOkHttpClient
    fun provideAuthOkHttpClient(
        @StandardOkHttpClient standardClient: OkHttpClient,
        credentialsProvider: ActiveSessionCredentialsProvider,
    ): OkHttpClient = HttpClientFactory.createAuthClient(
        standardClient = standardClient,
        credentialsProvider = credentialsProvider,
    )

    @Provides
    @Singleton
    @SeerrOkHttpClient
    fun provideSeerrOkHttpClient(
        @StandardOkHttpClient standardClient: OkHttpClient,
        cookieJar: SeerrCookieJar,
    ): OkHttpClient = HttpClientFactory.createSeerrClient(
        standardClient = standardClient,
        cookieJar = cookieJar,
    )

    @Provides
    @Singleton
    @AuthOkHttpClient
    fun provideAuthCallFactory(
        @AuthOkHttpClient authOkHttpClient: OkHttpClient,
    ): Call.Factory = authOkHttpClient

    @Provides
    @Singleton
    fun provideJellyfin(
        clientManager: JellyfinClientManager,
    ): Jellyfin = clientManager.jellyfin

    @Provides
    fun provideActiveApiClient(
        clientManager: JellyfinClientManager,
    ): ApiClient = clientManager.activeApiClient
}
