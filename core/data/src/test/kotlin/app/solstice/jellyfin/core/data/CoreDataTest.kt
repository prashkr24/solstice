package app.solstice.jellyfin.core.data

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.diagnostics.LogRingBuffer
import app.solstice.jellyfin.core.data.mapper.SolsticeDeviceProfileBuilder
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.ChapterInfo
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.TICKS_PER_MILLISECOND
import app.solstice.jellyfin.core.model.TICKS_PER_SECOND
import app.solstice.jellyfin.core.model.sanitizeChapters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreDataTest {

    @Test
    fun `DeviceProfile honors maxAudioChannels, HLS WebVTT-only, and Jellyfin 10_11 HDR range rules`() {
        val prefs = AppPreferences().let { base ->
            base.copy(
                playback = base.playback.copy(
                    exoPlayerOverrides = base.playback.exoPlayerOverrides.copy(
                        hdr10PlusOverride = HdrOverrideMode.FORCE_DISABLE,
                    ),
                ),
            )
        }
        val profile = SolsticeDeviceProfileBuilder.build(prefs, serverVersion = "10.11.0")

        // Edge Case #1: Explicit maxAudioChannels on video transcoding profile
        val videoTranscode = profile.transcodingProfiles.first { it.type == DlnaProfileType.VIDEO }
        assertEquals("8", videoTranscode.maxAudioChannels)

        // Edge Case #2 & #3: VIDEO_RANGE_TYPE notEquals paired with applyConditions including DOVIInvalid + HDR10Plus
        val hevcHdrProfile = profile.codecProfiles.firstOrNull { cp ->
            cp.codec == "hevc" && cp.conditions.any { it.property == ProfileConditionValue.VIDEO_RANGE_TYPE }
        }
        assertNotNull(hevcHdrProfile)
        assertTrue(hevcHdrProfile!!.applyConditions.any { it.property == ProfileConditionValue.VIDEO_RANGE_TYPE })
        val condValue = hevcHdrProfile.conditions.first().value.orEmpty()
        assertTrue(condValue.contains("DOVIInvalid"))
        assertTrue(condValue.contains("HDR10Plus"))

        // Edge Case #5: Only VTT/WEBVTT have HLS subtitle delivery
        val hlsSubFormats = profile.subtitleProfiles
            .filter { it.method == SubtitleDeliveryMethod.HLS }
            .map { it.format }
            .toSet()
        assertEquals(setOf("vtt", "webvtt"), hlsSubFormats)
    }

    @Test
    fun `DemoCinemaState supports live mutations for favorites, watched, playlists, next-up, and Seerr`() {
        val state = DemoCinemaState()

        val movId = DemoCinemaCatalog.movies.first().id
        state.setFavorite(movId, false)
        assertFalse(state.findItem(movId)!!.userData.isFavorite)
        state.setFavorite(movId, true)
        assertTrue(state.findItem(movId)!!.userData.isFavorite)

        state.setPlayed(movId, true)
        assertTrue(state.findItem(movId)!!.userData.played)

        state.removeFromNextUp("demo-ser-orbital", "Orbital Meridian")
        assertTrue(state.removedNextUp.value.any { it.seriesId == "demo-ser-orbital" })
        state.restoreToNextUp("demo-ser-orbital")
        assertTrue(state.removedNextUp.value.isEmpty())

        val created = state.createPlaylist("Sci-Fi Marathon", listOf("demo-mov-tears", "demo-mov-blazes"))
        assertEquals(2, state.getPlaylistItems(created.id).size)
        state.movePlaylistItem(created.id, "demo-mov-blazes", 0)
        assertEquals("demo-mov-blazes", state.getPlaylistItems(created.id).first().id)

        val req = state.submitSeerrRequest(
            SeerrRequestPayload(tmdbId = 550002, mediaType = SeerrMediaType.MOVIE, is4k = true),
        )
        assertEquals(SeerrAvailabilityStatus.PENDING, req.status)
        state.cancelSeerrRequest(req.id)
        assertFalse(state.seerrRequests.value.any { it.id == req.id })
    }

    @Test
    fun `DemoCinemaCatalog builds aligned 48h Live TV EPG with 8 channels`() {
        val now = 1_750_000_000_000L
        val (channels, programsByChannel) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(now)
        assertEquals(8, channels.size)
        channels.forEach { ch ->
            assertNotNull("Expected currentProgram for ${ch.name}", ch.currentProgram)
            val progs = programsByChannel[ch.id].orEmpty()
            assertTrue("Expected >= 20 programs over 48h for ${ch.name}", progs.size >= 20)
        }
    }

    @Test
    fun `LogRingBuffer caps entries at 500 lines`() = runTest {
        val buffer = LogRingBuffer()
        repeat(550) { idx ->
            buffer.append(LogSeverity.INFO, "Test", "Line $idx")
        }
        val observed = buffer.observe().first()
        assertEquals(500, observed.size)
        assertEquals("Line 50", observed.first().message)
        assertEquals("Line 549", observed.last().message)
    }

    @Test
    fun `ChapterInfo converts ticks to ms accurately and filters out-of-bounds chapters`() {
        assertEquals(10_000L, TICKS_PER_MILLISECOND)
        assertEquals(10_000_000L, TICKS_PER_SECOND)

        val chFiveMin = ChapterInfo(index = 1, name = "Chapter 2", startPositionTicks = 300L * TICKS_PER_SECOND)
        assertEquals(300_000L, chFiveMin.startPositionMs)

        val chFiftyMin = ChapterInfo(index = 2, name = "Chapter 3", startPositionTicks = 3_000L * TICKS_PER_SECOND)
        assertEquals(3_000_000L, chFiftyMin.startPositionMs)

        // Regression test: 1h 46m movie (6,360s) with corrupt Chapter 2 at 8:20:00 (30,000s = 300_000_000_000 ticks)
        val movieRuntimeTicks = 6_360L * TICKS_PER_SECOND
        val bogusChapters = listOf(
            ChapterInfo(index = 0, name = "Chapter 1", startPositionTicks = 0L),
            ChapterInfo(index = 1, name = "Chapter 2", startPositionTicks = 30_000L * TICKS_PER_SECOND),
        )
        val movieWithBogus = MediaItem(
            id = "whalefall",
            name = "Whalefall",
            type = MediaType.MOVIE,
            runTimeTicks = movieRuntimeTicks,
            chapters = bogusChapters,
        )
        // Out-of-bounds 8:20:00 chapter is stripped; lone 00:00 placeholder is hidden cleanly
        assertTrue(movieWithBogus.validChapters.isEmpty())

        // Valid chapters mixed with negative & out-of-bounds markers keep only valid sorted chapters
        val mixed = listOf(
            ChapterInfo(index = 0, name = "Bad Negative", startPositionTicks = -10_000L),
            ChapterInfo(index = 1, name = "Act II", startPositionTicks = 3_000L * TICKS_PER_SECOND),
            ChapterInfo(index = 2, name = "Opening", startPositionTicks = 0L),
            ChapterInfo(index = 3, name = "Act I", startPositionTicks = 300L * TICKS_PER_SECOND),
            ChapterInfo(index = 4, name = "Corrupt EOF", startPositionTicks = 30_000L * TICKS_PER_SECOND),
        )
        val cleaned = sanitizeChapters(mixed, movieRuntimeTicks)
        assertEquals(listOf("Opening", "Act I", "Act II"), cleaned.map { it.name })
        assertEquals(listOf(0L, 300_000L, 3_000_000L), cleaned.map { it.startPositionMs })

        // Regression test: Demo Live TV channels (ch-101..ch-108) resolve cleanly for playback
        val demoState = DemoCinemaState()
        val liveChannel = demoState.findItem("ch-103")
        assertNotNull("Expected Demo Live TV channel ch-103 to resolve", liveChannel)
        assertEquals(MediaType.LIVE_TV_CHANNEL, liveChannel!!.type)
        assertTrue(liveChannel.mediaSources.isNotEmpty())
    }
}
