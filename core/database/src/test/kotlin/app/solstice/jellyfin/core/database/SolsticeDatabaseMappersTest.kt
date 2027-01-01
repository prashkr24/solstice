package app.solstice.jellyfin.core.database

import app.solstice.jellyfin.core.database.entity.StreamChoiceEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceScope
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlayedFilter
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.VideoFilterConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SolsticeDatabaseMappersTest {

    @Test
    fun `PinHasher produces salted hashes and verifies accurately`() {
        val hash1 = PinHasher.hash("2468")
        val hash2 = PinHasher.hash("2468")

        assertNotEquals(hash1, hash2)
        assertTrue(PinHasher.verify("2468", hash1))
        assertTrue(PinHasher.verify("2468", hash2))
        assertFalse(PinHasher.verify("0000", hash1))
        assertFalse(PinHasher.verify("2468", null))
        assertFalse(PinHasher.verify("2468", "malformed"))
    }

    @Test
    fun `Server, User, HomeRow, Seerr, PhotoFilter, and Cache mappers round-trip cleanly`() {
        val server = ServerConnection(
            id = "srv-1",
            name = "Home Cinema",
            url = "http://192.168.1.50:8096",
            version = "10.11.0",
            versionStatus = ServerVersionStatus.SUPPORTED,
            quickConnectEnabled = true,
            hasCompanionPlugin = true,
            lastConnectedEpochMs = 1_700_000_000L,
        )
        assertEquals(server, server.toEntity().toModel())

        val user = UserAccount(
            id = "usr-1",
            serverId = "srv-1",
            name = "Alex",
            hasPin = true,
            isAdmin = true,
            canDeleteMedia = true,
            hasLiveTvAccess = true,
            hasSavedCredentials = true,
            localeOverride = "en-US",
        )
        val userEntity = user.toEntity(accessToken = "secret-tok", pinHash = PinHasher.hash("1234"))
        assertEquals(user, userEntity.toModel())

        val row = HomeRowSpec(
            id = "row-continue",
            type = HomeRowType.CONTINUE_WATCHING_COMBINED,
            title = "Continue Watching",
            filter = LibraryFilter(playedFilter = PlayedFilter.UNPLAYED, genres = setOf("Sci-Fi")),
            sortOrder = 0,
        )
        assertEquals(row, row.toEntity("srv-1", "usr-1", HomeSyncSource.SERVER_PROFILE).toModel())

        val seerr = SeerrConfig(
            enabled = true,
            serverUrl = "http://192.168.1.50:5055",
            authMode = SeerrAuthMode.API_KEY,
            cacheImagesProxy = true,
            defaultMovieProfileId = 4,
        )
        assertEquals(seerr, seerr.toEntity("srv-1", "usr-1", apiKey = "abc").toModel())

        val filter = VideoFilterConfig(rotationDegrees = 90, brightness = 0.2f, contrast = 1.15f)
        assertEquals(filter, filter.toPhotoFilterEntity("srv-1", "usr-1", "photo-1").toFilterConfig())

        val media = MediaItem(
            id = "mov-99",
            name = "Dune: Part Two",
            type = MediaType.MOVIE,
            productionYear = 2024,
            communityRating = 8.6f,
        )
        assertEquals(media, media.toCachedEntity("srv-1", "usr-1", "HOME_HERO", 0).toMediaItemOrNull())

        val streamChoice = StreamChoiceEntity(
            serverId = "srv-1",
            userId = "usr-1",
            scopeType = StreamChoiceScope.SERIES,
            targetId = "ser-10",
            audioStreamIndex = 2,
            subtitleStreamIndex = 5,
            subtitleDelayMs = -250L,
        )
        val trackSel = streamChoice.toTrackSelection()
        assertEquals(2, trackSel.audioStreamIndex)
        assertEquals(5, trackSel.subtitleStreamIndex)
        assertEquals(-250L, trackSel.subtitleDelayMs)
        assertEquals(TrackSelectionSource.SERIES_RULE, trackSel.audioSelectionSource)
    }
}
