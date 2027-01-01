package app.solstice.jellyfin.core.network.di

import javax.inject.Qualifier

/**
 * Standard unauthenticated OkHttpClient for public requests (GitHub updates,
 * TMDB/external URLs, unauthenticated server probes).
 * NEVER injects Jellyfin authentication headers.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class StandardOkHttpClient

/**
 * Jellyfin-authenticated OkHttpClient that injects `Authorization: MediaBrowser ...`
 * strictly for requests whose host/scheme/port match the active Jellyfin server.
 * Safe to wire into Coil 3 (`OkHttpNetworkFetcherFactory`), Media3 `OkHttpDataSource`,
 * Trickplay tile loading, and Android TV `ImageProvider`.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AuthOkHttpClient

/**
 * Dedicated OkHttpClient for Seerr / Jellyseerr API requests with persistent
 * session cookie management (`connect.sid`) and isolated auth headers.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class SeerrOkHttpClient

/**
 * Shared Kotlinx Serialization Json instance configured for tolerant API decoding.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class NetworkJson
