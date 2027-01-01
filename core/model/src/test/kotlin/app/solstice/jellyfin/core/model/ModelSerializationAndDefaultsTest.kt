package app.solstice.jellyfin.core.model

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelSerializationAndDefaultsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun `AppPreferences defaults match Wholphin and Afterlight parity`() {
        val prefs = AppPreferences()

        assertEquals(SolsticeThemePreset.ELECTRIC_AFTERLIGHT, prefs.themePreset)
        assertFalse(prefs.oledTrueBlack)
        assertTrue(prefs.ambientBackdropGlow)
        assertEquals(NavigationStyle.TOP_GLASS_PILL, prefs.navigationStyle)
        assertTrue(prefs.showClock)
        assertTrue(prefs.showLogos)

        assertEquals(PlaybackEngineType.EXO_PLAYER, prefs.playback.engineType)
        assertEquals(30_000L, prefs.playback.skipForwardMs)
        assertEquals(10_000L, prefs.playback.skipBackMs)
        assertEquals(5_000L, prefs.playback.controllerTimeoutMs)
        assertEquals(PlaybackPreferences.DEFAULT_MAX_BITRATE_BPS, prefs.playback.maxBitrateBps)
        assertEquals(15, prefs.playback.autoPlayNextDelaySeconds)
        assertEquals(2L * 60L * 60L * 1000L, prefs.playback.passOutProtectionMs)

        assertEquals(SkipSegmentBehavior.ASK_TO_SKIP, prefs.playback.skipSegments.behaviorFor(MediaSegmentType.INTRO))
        assertEquals(SkipSegmentBehavior.ASK_TO_SKIP, prefs.playback.skipSegments.behaviorFor(MediaSegmentType.OUTRO))
        assertEquals(SkipSegmentBehavior.ASK_TO_SKIP, prefs.playback.skipSegments.behaviorFor(MediaSegmentType.COMMERCIAL))
        assertEquals(SkipSegmentBehavior.OFF, prefs.playback.skipSegments.behaviorFor(MediaSegmentType.PREVIEW))
        assertEquals(SkipSegmentBehavior.OFF, prefs.playback.skipSegments.behaviorFor(MediaSegmentType.RECAP))

        assertEquals(24, prefs.subtitleStyle.fontSizeSp)
        assertEquals(2.0f, prefs.subtitleStyle.edgeThicknessDp, 0.001f)
        assertEquals(8, prefs.subtitleStyle.bottomMarginPercent)
        assertEquals(25, prefs.home.maxItemsPerRow)
        assertEquals(-1, prefs.home.maxDaysNextUp)
        assertFalse(prefs.demoModeEnabled)

        val encoded = json.encodeToString(prefs)
        val decoded = json.decodeFromString<AppPreferences>(encoded)
        assertEquals(prefs, decoded)
    }

    @Test
    fun `AppRoute serialization round-trips parameterized destinations`() {
        val routes: List<AppRoute> = listOf(
            AppRoute.Onboarding,
            AppRoute.Home,
            AppRoute.Library(libraryId = "lib-1", collectionType = "movies", initialTab = "LIBRARY"),
            AppRoute.Player(
                itemId = "ep-42",
                startPositionMs = 123_456L,
                audioStreamIndex = 1,
                subtitleStreamIndex = 3,
                queueIds = listOf("ep-42", "ep-43"),
                engineOverride = PlaybackEngineType.MPV,
            ),
            AppRoute.SeerrDetail(tmdbId = 693134, mediaType = SeerrMediaType.MOVIE),
            AppRoute.Settings(section = SettingsSection.SUBTITLES),
            AppRoute.AmbientScreensaver,
        )

        routes.forEach { route ->
            val raw = json.encodeToString<AppRoute>(route)
            val restored = json.decodeFromString<AppRoute>(raw)
            assertEquals(route, restored)
        }
    }

    @Test
    fun `TrickplayInfo calculates exact sheet index and tile coordinates`() {
        val trickplay = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 250,
            intervalMs = 10_000,
        )

        assertEquals(0, trickplay.sheetIndexFor(0L))
        assertEquals(0 to 0, trickplay.tileCoordinatesFor(0L))

        // Index 105 -> sheet 1, localIndex 5 -> col 5, row 0
        assertEquals(1, trickplay.sheetIndexFor(1_050_000L))
        assertEquals(5 to 0, trickplay.tileCoordinatesFor(1_050_000L))

        // Index 123 -> sheet 1, localIndex 23 -> col 3, row 2
        assertEquals(1, trickplay.sheetIndexFor(1_230_000L))
        assertEquals(3 to 2, trickplay.tileCoordinatesFor(1_230_000L))
    }

    @Test
    fun `LibraryFilter counts all 9 Wholphin facets accurately`() {
        val empty = LibraryFilter()
        assertFalse(empty.isActive)
        assertEquals(0, empty.activeFilterCount)

        val full = LibraryFilter(
            playedFilter = PlayedFilter.UNPLAYED,
            favoritesOnly = true,
            genres = setOf("Sci-Fi"),
            studios = setOf("A24"),
            minCommunityRating = 7.5f,
            officialRatings = setOf("PG-13"),
            videoTypes = setOf(VideoQualityFilter.UHD_4K),
            years = setOf(2024),
            decades = setOf(2020),
        )
        assertTrue(full.isActive)
        assertEquals(9, full.activeFilterCount)
    }

    @Test
    fun `AppResult helpers preserve success and propagate errors`() {
        val ok: AppResult<Int> = AppResult.Success(21).map { it * 2 }
        assertEquals(42, ok.getOrNull())

        val err: AppResult<Int> = AppResult.Error("Network offline", isNetworkError = true)
        assertNull(err.getOrNull())
        assertEquals(-1, err.getOrDefault(-1))
        assertTrue(err.map { it + 1 } is AppResult.Error)
    }

    @Test
    fun `All 15 HomeRowType and 16 LibrarySortField enums are present`() {
        assertEquals(15, HomeRowType.entries.size)
        assertEquals(16, LibrarySortField.entries.size)
        assertEquals(5, HomeSyncSource.entries.size)
        assertEquals(5, SolsticeThemePreset.entries.size)
    }
}
