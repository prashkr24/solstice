package app.solstice.jellyfin.core.data

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.diagnostics.LogRingBuffer
import app.solstice.jellyfin.core.data.mapper.SolsticeDeviceProfileBuilder
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequestPayload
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
}
