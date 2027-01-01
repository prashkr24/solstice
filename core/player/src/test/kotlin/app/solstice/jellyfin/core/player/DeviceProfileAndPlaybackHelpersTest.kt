package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.DisplayModeInfo
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.MaxResolutionLimit
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.RefreshRateSwitchMode
import app.solstice.jellyfin.core.model.SyncedLyricLine
import app.solstice.jellyfin.core.model.SyncedLyrics
import io.mockk.mockk
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceProfileAndPlaybackHelpersTest {

    private val profileBuilder = JellyfinDeviceProfileBuilder(mockk(relaxed = true))

    @Test
    fun `device profile sets explicit maxAudioChannels on video transcoding profile to avoid 128kbps trap`() {
        val prefs = PlaybackPreferences(
            exoPlayerOverrides = ExoPlayerOverrides(downmixStereo = false),
        )
        val caps = HardwareCapabilitiesSnapshot(maxAudioChannels = 8)
        val profile = profileBuilder.build(
            playbackPreferences = prefs,
            serverVersion = "10.10.7",
            capabilities = caps,
        )

        val videoTranscodes = profile.transcodingProfiles.filter { it.type == DlnaProfileType.VIDEO }
        assertTrue(videoTranscodes.isNotEmpty())
        videoTranscodes.forEach { tp ->
            assertEquals("8", tp.maxAudioChannels)
        }

        val stereoProfile = profileBuilder.build(
            playbackPreferences = prefs.copy(exoPlayerOverrides = ExoPlayerOverrides(downmixStereo = true)),
            serverVersion = "10.10.7",
            capabilities = caps,
        )
        stereoProfile.transcodingProfiles
            .filter { it.type == DlnaProfileType.VIDEO }
            .forEach { tp -> assertEquals("2", tp.maxAudioChannels) }
    }

    @Test
    fun `device profile guards Jellyfin 10_11 HDR range types and pairs applyConditions with NOT_EQUALS`() {
        val sdrOnlyCaps = HardwareCapabilitiesSnapshot(
            supportsHdr10 = false,
            supportsHdr10Plus = false,
            supportsHlg = false,
            supportsDolbyVision = false,
            supportsDolbyVisionProfile5 = false,
            supportsDolbyVisionProfile7 = false,
            supportsDolbyVisionProfile8 = false,
        )

        val profile1010 = profileBuilder.build(
            playbackPreferences = PlaybackPreferences(),
            serverVersion = "10.10.7",
            capabilities = sdrOnlyCaps,
        )
        val hdrCodecProfile1010 = profile1010.codecProfiles.firstOrNull { cp ->
            cp.conditions.any { it.property == ProfileConditionValue.VIDEO_RANGE_TYPE }
        }
        assertNotNull(hdrCodecProfile1010)
        // Edge Case #2: paired applyConditions EQUALS_ANY + conditions NOT_EQUALS
        assertTrue(
            hdrCodecProfile1010!!.applyConditions.any {
                it.condition == ProfileConditionType.EQUALS_ANY &&
                    it.property == ProfileConditionValue.VIDEO_RANGE_TYPE
            },
        )
        val value1010 = hdrCodecProfile1010.conditions.first().value.orEmpty()
        assertFalse(value1010.contains("DOVIInvalid"))
        assertFalse(value1010.contains("DOVIWithEL"))

        val profile1011 = profileBuilder.build(
            playbackPreferences = PlaybackPreferences(),
            serverVersion = "10.11.0",
            capabilities = sdrOnlyCaps,
        )
        val value1011 = profile1011.codecProfiles
            .first { cp -> cp.conditions.any { it.property == ProfileConditionValue.VIDEO_RANGE_TYPE } }
            .conditions.first().value.orEmpty()
        assertTrue(value1011.contains("DOVIInvalid"))
        assertTrue(value1011.contains("DOVIWithEL"))
        assertTrue(value1011.contains("DOVIWithHDR10Plus"))
    }

    @Test
    fun `device profile restricts HLS subtitles strictly to WebVTT and honors MaxResolutionLimit`() {
        val prefs = PlaybackPreferences(
            maxResolution = MaxResolutionLimit.FHD_1080P,
            exoPlayerOverrides = ExoPlayerOverrides(
                assPlaybackMode = AssPlaybackMode.LIBASS,
                hdr10Override = HdrOverrideMode.FORCE_ENABLE,
            ),
        )
        val profile = profileBuilder.build(
            playbackPreferences = prefs,
            experimentalPreferences = ExperimentalPreferences(enabled = true, convertDolbyVisionProfile7 = true),
            serverVersion = "10.11.0",
            capabilities = HardwareCapabilitiesSnapshot(supportsDolbyVisionProfile8 = true),
        )

        val hlsSubFormats = profile.subtitleProfiles
            .filter { it.method == SubtitleDeliveryMethod.HLS }
            .map { it.format?.lowercase() }
            .toSet()
        assertEquals(setOf("vtt", "webvtt"), hlsSubFormats)

        val maxHeightCond = profile.codecProfiles
            .flatMap { it.conditions }
            .firstOrNull { it.property == ProfileConditionValue.HEIGHT }
        assertEquals("1080", maxHeightCond?.value)
    }

    @Test
    fun `mpv conf parser handles comments quotes flags and overrides`() {
        val parsed = MpvPlaybackBackend.parseMpvConf(
            """
            # Custom Solstice mpv settings
            vo = "gpu-next"
            hwdec=mediacodec # inline comment
            --no-sub-auto
            deband
            profile-desc="Cinema #1"
            """.trimIndent(),
        )

        assertEquals("gpu-next", parsed["vo"])
        assertEquals("mediacodec", parsed["hwdec"])
        assertEquals("no", parsed["sub-auto"])
        assertEquals("yes", parsed["deband"])
        assertEquals("Cinema #1", parsed["profile-desc"])
    }

    @Test
    fun `refresh rate controller picks exact integer multiple and detects non-seamless settle delay`() {
        val controller = RefreshRateController(mockk(relaxed = true))
        val mode60 = DisplayModeInfo(
            modeId = 1,
            width = 3840,
            height = 2160,
            refreshRateHz = 60.0f,
            alternativeRefreshRatesHz = listOf(120.0f),
        )
        val mode23976 = DisplayModeInfo(
            modeId = 2,
            width = 3840,
            height = 2160,
            refreshRateHz = 23.976f,
        )
        val mode120 = DisplayModeInfo(
            modeId = 3,
            width = 3840,
            height = 2160,
            refreshRateHz = 120.0f,
        )

        // With ON mode, 23.976fps matches 23.976Hz (non-seamless -> 2s settle delay)
        val fullSwitch = controller.selectBestDisplayMode(
            videoWidth = 3840,
            videoHeight = 2160,
            videoFps = 23.976f,
            currentMode = mode60,
            supportedModes = listOf(mode60, mode23976, mode120),
            switchMode = RefreshRateSwitchMode.ON,
            allowResolutionSwitch = false,
        )
        assertEquals(2, fullSwitch.targetMode?.modeId)
        assertFalse(fullSwitch.isSeamless)
        assertEquals(RefreshRateController.NON_SEAMLESS_SETTLE_DELAY_MS, fullSwitch.requiresSettleDelayMs)

        // With SEAMLESS_ONLY, switches smoothly to 120Hz (5x multiple of 24fps, in alternativeRefreshRatesHz)
        val seamlessSwitch = controller.selectBestDisplayMode(
            videoWidth = 3840,
            videoHeight = 2160,
            videoFps = 24.0f,
            currentMode = mode60,
            supportedModes = listOf(mode60, mode23976, mode120),
            switchMode = RefreshRateSwitchMode.SEAMLESS_ONLY,
            allowResolutionSwitch = false,
        )
        assertEquals(3, seamlessSwitch.targetMode?.modeId)
        assertTrue(seamlessSwitch.isSeamless)
        assertEquals(0L, seamlessSwitch.requiresSettleDelayMs)
    }

    @Test
    fun `synced lyrics matcher honors offset and synthetic visualizer emits 96 normalized bars`() {
        val lyrics = SyncedLyrics(
            trackId = "t-1",
            offsetMs = 500L,
            isSynced = true,
            lines = listOf(
                SyncedLyricLine(startMs = 1_000L, text = "Line 1"),
                SyncedLyricLine(startMs = 5_000L, text = "Line 2"),
                SyncedLyricLine(startMs = 10_000L, text = "Line 3"),
            ),
        )

        assertEquals(-1, SyncedLyricsMatcher.findActiveLineIndex(lyrics, 400L)) // 400 + 500 < 1000
        assertEquals(0, SyncedLyricsMatcher.findActiveLineIndex(lyrics, 600L)) // 600 + 500 = 1100
        assertEquals(1, SyncedLyricsMatcher.findActiveLineIndex(lyrics, 4_600L)) // 4600 + 500 = 5100
        assertEquals(4_500L, SyncedLyricsMatcher.seekPositionForLine(lyrics, 1))

        val bars = AudioVisualizerEngine.generateSyntheticSpectrum(positionMs = 12_345L)
        assertEquals(AudioVisualizerEngine.VISUALIZER_BAR_COUNT, bars.size)
        assertTrue(bars.all { it in 0f..1f })
    }
}
