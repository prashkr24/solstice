package app.solstice.jellyfin.core.network.http

import android.os.Build
import app.solstice.jellyfin.core.network.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.Call
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import org.jellyfin.sdk.api.client.util.AuthorizationHeaderBuilder
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Client identity and HTTP tuning parameters for Solstice.
 */
data class SolsticeClientConfig(
    val clientName: String = DEFAULT_CLIENT_NAME,
    val clientVersion: String = DEFAULT_CLIENT_VERSION,
    val connectTimeoutSeconds: Long = 15L,
    val readTimeoutSeconds: Long = 30L,
    val writeTimeoutSeconds: Long = 30L,
    val callTimeoutSeconds: Long = 45L,
    val webSocketPingIntervalSeconds: Long = 30L,
) {
    val userAgent: String
        get() {
            val androidVersion = runCatching { Build.VERSION.RELEASE }.getOrNull().orEmpty().ifBlank { "Android" }
            val model = runCatching { Build.MODEL }.getOrNull().orEmpty().ifBlank { "Device" }
            return "$clientName/$clientVersion (Android $androidVersion; $model)"
        }

    companion object {
        const val DEFAULT_CLIENT_NAME = "Solstice"
        const val DEFAULT_CLIENT_VERSION = "0.1.0-alpha01"
    }
}

/**
 * Immutable snapshot of the currently active Jellyfin server/user credentials.
 */
data class ActiveJellyfinSession(
    val serverId: String? = null,
    val baseUrl: String,
    val accessToken: String? = null,
    val userId: String? = null,
    val serverVersion: String? = null,
    val deviceId: String,
    val deviceName: String,
    val clientName: String = SolsticeClientConfig.DEFAULT_CLIENT_NAME,
    val clientVersion: String = SolsticeClientConfig.DEFAULT_CLIENT_VERSION,
) {
    internal val parsedBaseUrl: HttpUrl? = baseUrl.trimEnd('/').toHttpUrlOrNull()

    fun buildAuthorizationHeader(): String =
        AuthorizationHeaderBuilder.buildHeader(
            clientName = clientName,
            clientVersion = clientVersion,
            deviceId = deviceId,
            deviceName = deviceName,
            accessToken = accessToken,
        )
}

/**
 * Thread-safe provider holding active Jellyfin credentials without coupling `:core:network`
 * to `:core:datastore` or `:core:database`. Updated by `JellyfinClientManager` whenever
 * the active server or user changes.
 */
@Singleton
class ActiveSessionCredentialsProvider @Inject constructor() {
    private val _session = MutableStateFlow<ActiveJellyfinSession?>(null)
    val session: StateFlow<ActiveJellyfinSession?> = _session.asStateFlow()

    val currentSession: ActiveJellyfinSession?
        get() = _session.value

    val activeBaseUrl: String?
        get() = _session.value?.baseUrl

    val activeAccessToken: String?
        get() = _session.value?.accessToken

    val activeUserId: String?
        get() = _session.value?.userId

    fun update(session: ActiveJellyfinSession?) {
        _session.value = session
    }

    fun clear() {
        _session.value = null
    }

    fun buildAuthorizationHeader(): String? = _session.value?.buildAuthorizationHeader()

    /**
     * Strictly verifies scheme, host, and port match the active Jellyfin server so
     * Jellyfin `Authorization` headers can NEVER leak to external hosts (e.g. TMDB, GitHub).
     */
    fun matchesActiveServer(url: HttpUrl): Boolean {
        val activeUrl = _session.value?.parsedBaseUrl ?: return false
        return activeUrl.scheme.equals(url.scheme, ignoreCase = true) &&
            activeUrl.host.equals(url.host, ignoreCase = true) &&
            activeUrl.port == url.port
    }

    /**
     * Builds auth + User-Agent headers for external callers such as Media3 `OkHttpDataSource`,
     * Coil custom requests, or External Player intents (Edge Case #20).
     */
    fun buildMediaHeadersFor(
        url: String,
        userAgent: String,
    ): Map<String, String> = buildMap {
        put("User-Agent", userAgent)
        val parsed = url.toHttpUrlOrNull()
        val active = _session.value
        if (parsed != null && active != null && matchesActiveServer(parsed)) {
            put("Authorization", active.buildAuthorizationHeader())
            active.accessToken?.takeIf { it.isNotBlank() }?.let { token ->
                put("X-Emby-Token", token)
            }
        }
    }
}

/**
 * Adds Solstice's `User-Agent` header when a request does not already specify one.
 */
class UserAgentInterceptor(
    private val userAgentProvider: () -> String,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.header("User-Agent") != null) {
            return chain.proceed(original)
        }
        val updated = original.newBuilder()
            .header("User-Agent", userAgentProvider())
            .build()
        return chain.proceed(updated)
    }
}

/**
 * Host-scoped Jellyfin authorization interceptor.
 * Injects `Authorization: MediaBrowser ...` via `AuthorizationHeaderBuilder` ONLY when the
 * target request matches the active Jellyfin server's scheme, host, and port (Edge Case #11).
 */
class JellyfinAuthInterceptor(
    private val credentialsProvider: ActiveSessionCredentialsProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        if (original.header("Authorization") != null) {
            return chain.proceed(original)
        }
        val session = credentialsProvider.currentSession ?: return chain.proceed(original)
        if (!credentialsProvider.matchesActiveServer(original.url)) {
            return chain.proceed(original)
        }
        val updated = original.newBuilder()
            .header("Authorization", session.buildAuthorizationHeader())
            .build()
        return chain.proceed(updated)
    }
}

/**
 * Thread-safe OkHttp CookieJar supporting Seerr / Jellyseerr `connect.sid` session cookie
 * persistence across app launches (Edge Case #22).
 */
@Singleton
class SeerrCookieJar @Inject constructor() : CookieJar {
    private val cookieStore = ConcurrentHashMap<String, ConcurrentHashMap<String, Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val hostMap = cookieStore.computeIfAbsent(url.host.lowercase()) { ConcurrentHashMap() }
        val now = System.currentTimeMillis()
        for (cookie in cookies) {
            if (cookie.expiresAt < now || cookie.value.isEmpty()) {
                hostMap.remove(cookie.name)
            } else {
                hostMap[cookie.name] = cookie
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val hostMap = cookieStore[url.host.lowercase()] ?: return emptyList()
        val now = System.currentTimeMillis()
        val valid = mutableListOf<Cookie>()
        val expiredKeys = mutableListOf<String>()
        for ((name, cookie) in hostMap) {
            if (cookie.expiresAt < now) {
                expiredKeys.add(name)
            } else if (cookie.matches(url)) {
                valid.add(cookie)
            }
        }
        expiredKeys.forEach { hostMap.remove(it) }
        return valid
    }

    /**
     * Imports a previously persisted `Cookie` header or raw `connect.sid=...` value for [baseUrl].
     */
    fun importCookieHeader(baseUrl: String, rawCookieHeader: String) {
        val parsedUrl = baseUrl.trimEnd('/').toHttpUrlOrNull() ?: return
        val trimmed = rawCookieHeader.trim()
        if (trimmed.isEmpty()) return
        val hostMap = cookieStore.computeIfAbsent(parsedUrl.host.lowercase()) { ConcurrentHashMap() }
        val parts = trimmed.split(";").map { it.trim() }.filter { it.contains("=") }
        for (part in parts) {
            val idx = part.indexOf('=')
            val name = part.substring(0, idx).trim()
            val value = part.substring(idx + 1).trim()
            if (name.isNotEmpty() && value.isNotEmpty() &&
                !name.equals("Path", ignoreCase = true) &&
                !name.equals("Domain", ignoreCase = true) &&
                !name.equals("Expires", ignoreCase = true) &&
                !name.equals("Max-Age", ignoreCase = true) &&
                !name.equals("SameSite", ignoreCase = true)
            ) {
                val cookie = Cookie.Builder()
                    .name(name)
                    .value(value)
                    .domain(parsedUrl.host)
                    .path("/")
                    .apply { if (parsedUrl.isHttps) secure() }
                    .build()
                hostMap[name] = cookie
            }
        }
    }

    /**
     * Exports all active cookies for [baseUrl] as a `name=value; name2=value2` string suitable
     * for encrypted storage in Room (`SeerrConfigEntity`).
     */
    fun exportCookieHeader(baseUrl: String): String? {
        val parsedUrl = baseUrl.trimEnd('/').toHttpUrlOrNull() ?: return null
        val cookies = loadForRequest(parsedUrl)
        if (cookies.isEmpty()) return null
        return cookies.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun clearHost(baseUrl: String) {
        val host = baseUrl.trimEnd('/').toHttpUrlOrNull()?.host?.lowercase() ?: return
        cookieStore.remove(host)
    }

    fun clearAll() {
        cookieStore.clear()
    }
}

/**
 * Factory creating cleanly separated OkHttp clients sharing connection pools and dispatchers:
 * - Standard client (public requests, zero auth leakage)
 * - Auth client (host-scoped Jellyfin `MediaBrowser` auth for artwork, Trickplay, Media3, downloads)
 * - Seerr client (cookie-jar isolated for Jellyseerr/Seerr)
 */
object HttpClientFactory {

    fun createStandardClient(
        config: SolsticeClientConfig = SolsticeClientConfig(),
        enableHttpLogging: Boolean = BuildConfig.DEBUG,
    ): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(config.connectTimeoutSeconds, TimeUnit.SECONDS)
            .readTimeout(config.readTimeoutSeconds, TimeUnit.SECONDS)
            .writeTimeout(config.writeTimeoutSeconds, TimeUnit.SECONDS)
            .callTimeout(config.callTimeoutSeconds, TimeUnit.SECONDS)
            .pingInterval(config.webSocketPingIntervalSeconds, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor(UserAgentInterceptor { config.userAgent })

        if (enableHttpLogging) {
            val logging = HttpLoggingInterceptor { message ->
                Timber.tag("SolsticeHttp").v(message)
            }.apply {
                level = HttpLoggingInterceptor.Level.BASIC
                redactHeader("Authorization")
                redactHeader("X-Emby-Authorization")
                redactHeader("X-Emby-Token")
                redactHeader("X-Api-Key")
                redactHeader("Cookie")
                redactHeader("Set-Cookie")
            }
            builder.addInterceptor(logging)
        }

        return builder.build()
    }

    fun createAuthClient(
        standardClient: OkHttpClient,
        credentialsProvider: ActiveSessionCredentialsProvider,
    ): OkHttpClient =
        standardClient.newBuilder()
            .addInterceptor(JellyfinAuthInterceptor(credentialsProvider))
            .build()

    fun createSeerrClient(
        standardClient: OkHttpClient,
        cookieJar: SeerrCookieJar,
    ): OkHttpClient =
        standardClient.newBuilder()
            .cookieJar(cookieJar)
            .build()
}

/**
 * Lightweight Coil 3 / Media3 OkHttp integration helper exposed to `:app` and `:core:player`.
 * In `:app` (`SolsticeApplication`), wire directly into Coil 3's `OkHttpNetworkFetcherFactory`:
 * ```kotlin
 * OkHttpNetworkFetcherFactory(callFactory = { coilNetworkBridge.callFactory })
 * ```
 * Because [callFactory] uses `@AuthOkHttpClient` with strict host-scoped auth injection,
 * Jellyfin LAN/HTTPS artwork receives `Authorization: MediaBrowser ...` while external
 * TMDB/Seerr URLs never receive Jellyfin credentials.
 */
@Singleton
class CoilNetworkBridge @Inject constructor(
    @app.solstice.jellyfin.core.network.di.AuthOkHttpClient
    private val authOkHttpClient: OkHttpClient,
    private val credentialsProvider: ActiveSessionCredentialsProvider,
    private val clientConfig: SolsticeClientConfig,
) {
    val callFactory: Call.Factory
        get() = authOkHttpClient

    fun buildHeadersForUrl(url: String): Map<String, String> =
        credentialsProvider.buildMediaHeadersFor(url = url, userAgent = clientConfig.userAgent)
}
