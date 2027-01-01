package app.solstice.jellyfin.core.network.seerr

import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrSortBy
import app.solstice.jellyfin.core.network.http.SeerrCookieJar
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeerrApiClientAndParsingTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
        encodeDefaults = true
    }

    @Test
    fun `parses Seerr discover trending response and applies TMDB image proxy`() {
        val payload = """
            {
              "page": 1,
              "totalPages": 10,
              "totalResults": 200,
              "results": [
                {
                  "id": 693134,
                  "mediaType": "movie",
                  "title": "Dune: Part Two",
                  "originalTitle": "Dune: Part Two",
                  "overview": "Follow the mythic journey of Paul Atreides.",
                  "releaseDate": "2024-02-27",
                  "posterPath": "/dune2.jpg",
                  "backdropPath": "/dune2_bg.jpg",
                  "voteAverage": 8.3,
                  "mediaInfo": {
                    "id": 44,
                    "tmdbId": 693134,
                    "status": 5,
                    "status4k": 2,
                    "jellyfinMediaId": "jf-movie-uuid"
                  }
                },
                {
                  "id": 94997,
                  "mediaType": "tv",
                  "name": "House of the Dragon",
                  "firstAirDate": "2022-08-21",
                  "posterPath": "/hotd.jpg",
                  "voteAverage": 8.4,
                  "mediaInfo": {
                    "status": 4
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = json.decodeFromString(
            SeerrPagedResponseDto.serializer(SeerrDiscoverResultDto.serializer()),
            payload,
        )
        assertEquals(200, parsed.totalResults)
        assertEquals(2, parsed.results.size)

        val movie = parsed.results[0].toDomain(
            seerrBaseUrl = "http://192.168.1.20:5055",
            useImageProxy = true,
        )
        assertEquals(693134, movie.tmdbId)
        assertEquals(SeerrMediaType.MOVIE, movie.mediaType)
        assertEquals("Dune: Part Two", movie.title)
        assertEquals(SeerrAvailabilityStatus.AVAILABLE, movie.status)
        assertEquals(SeerrAvailabilityStatus.PENDING, movie.status4k)
        assertEquals("jf-movie-uuid", movie.jellyfinMediaId)
        assertTrue(movie.isAvailableInJellyfin)
        assertEquals(
            "http://192.168.1.20:5055/imageproxy/tmdb/t/p/w500/dune2.jpg",
            movie.posterUrl,
        )
        assertEquals(
            "http://192.168.1.20:5055/imageproxy/tmdb/t/p/w1280/dune2_bg.jpg",
            movie.backdropUrl,
        )

        val tv = parsed.results[1].toDomain(
            seerrBaseUrl = "http://192.168.1.20:5055",
            useImageProxy = false,
        )
        assertEquals(SeerrMediaType.TV, tv.mediaType)
        assertEquals(SeerrAvailabilityStatus.PARTIALLY_AVAILABLE, tv.status)
        assertEquals("https://image.tmdb.org/t/p/w500/hotd.jpg", tv.posterUrl)
    }

    @Test
    fun `parses Seerr TV details with seasons, RT ratings, trailer priority, and user permissions`() {
        val tvJson = """
            {
              "id": 1396,
              "name": "Breaking Bad",
              "tagline": "Change the equation.",
              "firstAirDate": "2008-01-20",
              "episodeRunTime": [47],
              "posterPath": "/bb.jpg",
              "backdropPath": "/bb_bg.jpg",
              "voteAverage": 8.9,
              "genres": [{"id": 18, "name": "Drama"}],
              "seasons": [
                {"id": 1, "seasonNumber": 0, "name": "Specials", "episodeCount": 8},
                {"id": 2, "seasonNumber": 1, "name": "Season 1", "episodeCount": 7},
                {"id": 3, "seasonNumber": 2, "name": "Season 2", "episodeCount": 13}
              ],
              "relatedVideos": [
                {"site": "YouTube", "key": "teaserKey", "name": "Teaser", "type": "Teaser"},
                {"site": "YouTube", "key": "officialKey", "name": "Official Trailer", "type": "Trailer"}
              ],
              "mediaInfo": {
                "status": 4,
                "status4k": 1,
                "seasons": [
                  {"seasonNumber": 1, "status": 5, "status4k": 1},
                  {"seasonNumber": 2, "status": 2, "status4k": 1}
                ],
                "requests": [
                  {
                    "id": 77,
                    "status": 1,
                    "type": "tv",
                    "is4k": false,
                    "createdAt": "2026-01-15T12:00:00.000Z",
                    "requestedBy": {"id": 5, "displayName": "Alex"},
                    "media": {"tmdbId": 1396, "status": 4},
                    "seasons": [{"seasonNumber": 2, "status": 1}]
                  }
                ]
              }
            }
        """.trimIndent()

        val dto = json.decodeFromString(SeerrTvDetailsDto.serializer(), tvJson)
        val ratings = SeerrRtRatingDto(criticsScore = 96, audienceScore = 97)
        val user = SeerrUserDto(
            id = 5,
            displayName = "Alex",
            permissions = SeerrPermissions.REQUEST_TV or SeerrPermissions.REQUEST_4K_TV or SeerrPermissions.REQUEST_ADVANCED,
        )

        val details = dto.toDomain(
            ratings = ratings,
            similar = emptyList(),
            recommended = emptyList(),
            seerrBaseUrl = "https://seerr.example.com",
            useImageProxy = false,
            currentUser = user,
            series4kEnabled = true,
        )

        assertEquals("Breaking Bad", details.item.title)
        assertEquals(96, details.rottenTomatoesCriticScore)
        assertEquals(97, details.rottenTomatoesAudienceScore)
        assertEquals("https://www.youtube.com/watch?v=officialKey", details.trailerUrl)
        assertEquals(3, details.seasons.size)
        assertEquals(SeerrAvailabilityStatus.AVAILABLE, details.seasons[1].status)
        assertEquals(SeerrAvailabilityStatus.PENDING, details.seasons[2].status)
        assertTrue(details.canRequest)
        assertTrue(details.canRequest4k)
        assertTrue(details.canRequestAdvanced)
        assertFalse(details.canManageRequests)
        assertEquals(1, details.requests.size)
        // Own pending request should be cancellable even without MANAGE_REQUESTS
        assertTrue(details.requests[0].canCancel)
        assertEquals(listOf(2), details.requests[0].seasons)
    }

    @Test
    fun `parses Radarr server detail response with profiles and rootFolders`() {
        val arrJson = """
            {
              "server": {
                "id": 1,
                "name": "Radarr 4K",
                "is4k": true,
                "isDefault": true
              },
              "profiles": [
                {"id": 6, "name": "Ultra-HD"},
                {"id": 7, "name": "Remux-2160p"}
              ],
              "rootFolders": [
                {"id": 1, "path": "/media/movies-4k", "freeSpace": 4500000000000}
              ]
            }
        """.trimIndent()

        val detail = json.decodeFromString(SeerrArrServerDetailResponseDto.serializer(), arrJson).toDomain()
        assertEquals(1, detail.id)
        assertEquals("Radarr 4K", detail.name)
        assertTrue(detail.is4k)
        assertTrue(detail.isDefault)
        assertEquals(2, detail.qualityProfiles.size)
        assertEquals("Remux-2160p", detail.qualityProfiles[1].name)
        assertEquals("/media/movies-4k", detail.rootFolders[0].path)
        assertEquals(4_500_000_000_000L, detail.rootFolders[0].freeSpaceBytes)
    }

    @Test
    fun `builds Seerr discover filter query params and normalizes server URL`() {
        assertEquals("https://seerr.home.local", SeerrApiClient.normalizeSeerrUrl("https://seerr.home.local/api/v1/"))
        assertEquals("http://192.168.1.5:5055", SeerrApiClient.normalizeSeerrUrl("  http://192.168.1.5:5055/  "))

        val filter = SeerrFilter(
            sortBy = SeerrSortBy.RELEASE_DATE_DESC,
            genreIds = setOf(28, 878),
            studioOrProviderIds = setOf(420),
            minVoteAverage = 7.5f,
            certification = "PG-13",
            language = "en",
        )
        val movieParams = SeerrApiClient.buildDiscoverQueryParams(filter, page = 2, isMovie = true)
        assertEquals("2", movieParams["page"])
        assertEquals("primary_release_date.desc", movieParams["sortBy"])
        assertEquals("28,878", movieParams["genre"])
        assertEquals("420", movieParams["studio"])
        assertEquals("7.5", movieParams["voteAverageGte"])
        assertEquals("PG-13", movieParams["certification"])

        val tvParams = SeerrApiClient.buildDiscoverQueryParams(
            filter.copy(tvStatus = "0"),
            page = 1,
            isMovie = false,
        )
        assertEquals("first_air_date.desc", tvParams["sortBy"])
        assertEquals("420", tvParams["network"])
        assertEquals("0", tvParams["status"])
    }

    @Test
    fun `SeerrCookieJar imports, loads, exports, and clears connect_sid session cookies`() {
        val jar = SeerrCookieJar()
        val baseUrl = "https://seerr.home.arpa"

        jar.importCookieHeader(baseUrl, "connect.sid=s%3Aabcdef123456; Path=/; HttpOnly")
        val loaded = jar.loadForRequest("$baseUrl/api/v1/auth/me".toHttpUrl())
        assertEquals(1, loaded.size)
        assertEquals("connect.sid", loaded[0].name)
        assertEquals("s%3Aabcdef123456", loaded[0].value)

        val exported = jar.exportCookieHeader(baseUrl)
        assertNotNull(exported)
        assertTrue(exported!!.contains("connect.sid=s%3Aabcdef123456"))

        // Other hosts must never receive Seerr cookies
        assertTrue(jar.loadForRequest("https://other.example.com/api/v1/auth/me".toHttpUrl()).isEmpty())

        jar.clearHost(baseUrl)
        assertNull(jar.exportCookieHeader(baseUrl))
    }
}
