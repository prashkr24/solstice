package app.solstice.jellyfin.core.network.jellyfin

import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.network.http.ActiveJellyfinSession
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import app.solstice.jellyfin.core.network.http.JellyfinAuthInterceptor
import app.solstice.jellyfin.core.network.updater.GitHubReleaseClient
import app.solstice.jellyfin.core.network.updater.SemVer
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyfinNetworkCoreTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    @Test
    fun `evaluates Jellyfin 10_8 through 10_11 server versions and 10_11 HDR range gate`() {
        assertEquals(ServerVersionStatus.NOT_SUPPORTED, JellyfinVersionPolicy.evaluate("10.8.13"))
        assertEquals(ServerVersionStatus.NOT_SUPPORTED_IN_FUTURE, JellyfinVersionPolicy.evaluate("10.9.11"))
        assertEquals(ServerVersionStatus.SUPPORTED, JellyfinVersionPolicy.evaluate("10.10.7"))
        assertEquals(ServerVersionStatus.SUPPORTED, JellyfinVersionPolicy.evaluate("10.11.0-rc1"))
        assertEquals(ServerVersionStatus.UNKNOWN, JellyfinVersionPolicy.evaluate(null as String?))
        assertEquals(ServerVersionStatus.UNKNOWN, JellyfinVersionPolicy.evaluate("not-a-version"))

        assertFalse(JellyfinVersionPolicy.supportsJellyfin1011VideoRanges("10.10.7"))
        assertTrue(JellyfinVersionPolicy.supportsJellyfin1011VideoRanges("10.11.0"))
        assertTrue(JellyfinVersionPolicy.supportsJellyfin1011VideoRanges("10.11.2"))
    }

    @Test
    fun `JellyfinAuthInterceptor injects auth header only on active server host and never leaks externally`() {
        val creds = ActiveSessionCredentialsProvider()
        creds.update(
            ActiveJellyfinSession(
                baseUrl = "http://192.168.1.50:8096",
                accessToken = "super-secret-jf-token",
                userId = "user-1",
                deviceId = "solstice-tv-1",
                deviceName = "Living Room TV",
            ),
        )
        val interceptor = JellyfinAuthInterceptor(creds)

        // 1. Active Jellyfin server URL receives MediaBrowser Authorization header
        val jfReq = Request.Builder().url("http://192.168.1.50:8096/Items/abc/Images/Primary").build()
        val capturedJfReq = slot<Request>()
        val jfChain = mockk<Interceptor.Chain> {
            every { request() } returns jfReq
            every { proceed(capture(capturedJfReq)) } answers {
                Response.Builder()
                    .request(capturedJfReq.captured)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("".toResponseBody())
                    .build()
            }
        }
        interceptor.intercept(jfChain)
        val authHeader = capturedJfReq.captured.header("Authorization")
        assertNotNull(authHeader)
        assertTrue(authHeader!!.startsWith("MediaBrowser "))
        assertTrue(authHeader.contains("Token=\"super-secret-jf-token\""))

        // 2. External URL (TMDB / GitHub / different port) NEVER receives Jellyfin token
        val tmdbReq = Request.Builder().url("https://image.tmdb.org/t/p/w500/poster.jpg").build()
        val capturedExtReq = slot<Request>()
        val extChain = mockk<Interceptor.Chain> {
            every { request() } returns tmdbReq
            every { proceed(capture(capturedExtReq)) } answers {
                Response.Builder()
                    .request(capturedExtReq.captured)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("".toResponseBody())
                    .build()
            }
        }
        interceptor.intercept(extChain)
        assertNull(capturedExtReq.captured.header("Authorization"))
    }

    @Test
    fun `parses GitHub release JSON, compares SemVer, picks ABI APK, and extracts app-note`() {
        val releaseJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Solstice 1.2.0",
              "published_at": "2026-12-31T12:00:00Z",
              "body": "<!-- app-note: Clear cache if upgrading from alpha -->\n## What's New\n- Full HDR10+ support",
              "assets": [
                {
                  "name": "solstice-1.2.0-armeabi-v7a.apk",
                  "browser_download_url": "https://github.com/prashkr24/solstice/releases/download/v1.2.0/solstice-1.2.0-armeabi-v7a.apk"
                },
                {
                  "name": "solstice-1.2.0-arm64-v8a.apk",
                  "browser_download_url": "https://github.com/prashkr24/solstice/releases/download/v1.2.0/solstice-1.2.0-arm64-v8a.apk"
                },
                {
                  "name": "solstice-1.2.0-universal.apk",
                  "browser_download_url": "https://github.com/prashkr24/solstice/releases/download/v1.2.0/solstice-1.2.0-universal.apk"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseClient.parseReleaseJson(
            rawJson = releaseJson,
            installedVersion = "0.1.0-alpha01",
            preferredAbis = listOf("arm64-v8a", "armeabi-v7a"),
            json = json,
        )

        assertEquals("v1.2.0", release.versionTag)
        assertEquals("Solstice 1.2.0", release.versionName)
        assertTrue(release.isNewerThanInstalled)
        assertEquals(
            "https://github.com/prashkr24/solstice/releases/download/v1.2.0/solstice-1.2.0-arm64-v8a.apk",
            release.downloadUrl,
        )
        assertEquals(
            "Clear cache if upgrading from alpha",
            GitHubReleaseClient.extractAppNote(release.releaseNotesMarkdown),
        )

        // Fallback to universal when device ABI (x86_64) isn't listed
        val universalRelease = GitHubReleaseClient.parseReleaseJson(
            rawJson = releaseJson,
            installedVersion = "1.2.0",
            preferredAbis = listOf("x86_64"),
            json = json,
        )
        assertFalse(universalRelease.isNewerThanInstalled)
        assertEquals(
            "https://github.com/prashkr24/solstice/releases/download/v1.2.0/solstice-1.2.0-universal.apk",
            universalRelease.downloadUrl,
        )

        // SemVer comparison edge cases
        assertTrue(SemVer.parse("0.1.0-alpha01")!! < SemVer.parse("0.1.0-alpha02")!!)
        assertTrue(SemVer.parse("0.1.0-alpha02")!! < SemVer.parse("0.1.0")!!)
        assertTrue(SemVer.parse("1.2.0")!! > SemVer.parse("1.1.9")!!)
    }
}
