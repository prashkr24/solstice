package app.solstice.jellyfin.core.network.image

import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.network.http.ActiveJellyfinSession
import app.solstice.jellyfin.core.network.http.ActiveSessionCredentialsProvider
import org.jellyfin.sdk.model.api.ImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class JellyfinImageUrlBuilderTest {

    private fun createBuilder(baseUrl: String? = "http://192.168.1.50:8096/"): JellyfinImageUrlBuilder {
        val provider = ActiveSessionCredentialsProvider()
        if (baseUrl != null) {
            provider.update(
                ActiveJellyfinSession(
                    baseUrl = baseUrl,
                    accessToken = "secret-token",
                    deviceId = "dev-1",
                    deviceName = "Shield TV",
                ),
            )
        }
        return JellyfinImageUrlBuilder(provider)
    }

    @Test
    fun `builds primary backdrop logo thumb banner chapter and avatar URLs cleanly`() {
        val builder = createBuilder("https://media.example.com/jellyfin/")

        val primary = builder.primaryUrl(itemId = "item-123", tag = "tag-p", maxWidth = 480)
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Primary?tag=tag-p&maxWidth=480&quality=90",
            primary,
        )

        val backdrop = builder.backdropUrl(itemId = "item-123", tag = "tag-b", imageIndex = 2, maxWidth = 1920, maxHeight = 1080)
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Backdrop/2?tag=tag-b&maxWidth=1920&maxHeight=1080&quality=85",
            backdrop,
        )

        val logo = builder.logoUrl(itemId = "item-123", tag = "tag-l")
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Logo?tag=tag-l&maxWidth=800&maxHeight=320&quality=95&format=Png",
            logo,
        )

        val thumb = builder.thumbUrl(itemId = "item-123", tag = "tag-t", format = ImageFormat.WEBP)
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Thumb?tag=tag-t&maxWidth=960&quality=90&format=Webp",
            thumb,
        )

        val banner = builder.bannerUrl(itemId = "item-123", tag = "tag-bn")
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Banner?tag=tag-bn&maxWidth=1200&quality=90",
            banner,
        )

        val chapter = builder.chapterImageUrl(itemId = "item-123", chapterIndex = 4, tag = "chap-tag")
        assertEquals(
            "https://media.example.com/jellyfin/Items/item-123/Images/Chapter/4?tag=chap-tag&maxWidth=480&quality=85",
            chapter,
        )

        val avatar = builder.userAvatarUrl(userId = "user-99", tag = "av-tag")
        assertEquals(
            "https://media.example.com/jellyfin/Users/user-99/Images/Primary?tag=av-tag&maxWidth=320&maxHeight=320&quality=90",
            avatar,
        )
    }

    @Test
    fun `builds trickplay tile URL and computes exact sprite sheet slice coordinates`() {
        val builder = createBuilder("http://192.168.1.50:8096")
        val trickplay = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 350,
            intervalMs = 10_000,
            mediaSourceId = "src-abc",
        )

        // Position 1,250,000 ms -> globalIndex = 125 -> tilesPerSheet = 100
        // sheetIndex = 1, localIndex = 25 -> row = 2, col = 5
        val tileUrl = builder.trickplayTileUrlForPosition(
            itemId = "vid-42",
            trickplay = trickplay,
            positionMs = 1_250_000L,
        )
        assertEquals(
            "http://192.168.1.50:8096/Videos/vid-42/Trickplay/320/1.jpg?mediaSourceId=src-abc",
            tileUrl,
        )

        val slice = JellyfinImageUrlBuilder.computeTrickplaySlice(trickplay, 1_250_000L)
        assertEquals(1, slice.sheetIndex)
        assertEquals(5, slice.col)
        assertEquals(2, slice.row)
        assertEquals(5 * 320, slice.leftPx)
        assertEquals(2 * 180, slice.topPx)
        assertEquals(320, slice.widthPx)
        assertEquals(180, slice.heightPx)

        // Without mediaSourceId
        val noSourceUrl = builder.trickplayTileUrl(itemId = "vid-42", width = 320, sheetIndex = 0)
        assertEquals("http://192.168.1.50:8096/Videos/vid-42/Trickplay/320/0.jpg", noSourceUrl)
    }

    @Test
    fun `builds download URL with optional api_key`() {
        val builder = createBuilder("http://10.0.0.12:8096")
        assertEquals(
            "http://10.0.0.12:8096/Items/photo-1/Download",
            builder.itemDownloadUrl("photo-1", includeApiKeyQuery = false),
        )
        assertEquals(
            "http://10.0.0.12:8096/Items/photo-1/Download?api_key=secret-token",
            builder.itemDownloadUrl("photo-1", includeApiKeyQuery = true),
        )
    }

    @Test
    fun `rewrites TMDB image URLs through Seerr imageproxy when cacheImages is enabled`() {
        val direct = JellyfinImageUrlBuilder.buildTmdbImageUrl(
            path = "/abc123.jpg",
            size = TmdbImageSize.W500,
            seerrBaseUrl = "http://192.168.1.50:5055",
            useSeerrImageProxy = false,
        )
        assertEquals("https://image.tmdb.org/t/p/w500/abc123.jpg", direct)

        val proxied = JellyfinImageUrlBuilder.buildTmdbImageUrl(
            path = "/abc123.jpg",
            size = TmdbImageSize.W1280,
            seerrBaseUrl = "http://192.168.1.50:5055/",
            useSeerrImageProxy = true,
        )
        assertEquals(
            "http://192.168.1.50:5055/imageproxy/tmdb/t/p/w1280/abc123.jpg",
            proxied,
        )

        val proxiedFullUrl = JellyfinImageUrlBuilder.buildTmdbImageUrl(
            path = "https://image.tmdb.org/t/p/w780/backdrop.jpg",
            seerrBaseUrl = "https://seerr.home.arpa/subpath/",
            useSeerrImageProxy = true,
        )
        assertEquals(
            "https://seerr.home.arpa/subpath/imageproxy/tmdb/t/p/w780/backdrop.jpg",
            proxiedFullUrl,
        )
    }

    @Test
    fun `returns null gracefully when baseUrl or itemId is missing`() {
        val builder = createBuilder(baseUrl = null)
        assertNull(builder.primaryUrl("item-1"))
        assertNull(JellyfinImageUrlBuilder.buildTmdbImageUrl(null))
        assertNull(JellyfinImageUrlBuilder.buildTmdbImageUrl("   "))
        assertTrue(JellyfinImageUrlBuilder.buildTrickplayTileUrl("http://192.168.1.1:8096", "id", 0, 0) == null)
    }
}
