package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrickplayTileLoaderTest {

    private val mockRepo = mockk<PlaybackRepository>(relaxed = true)
    private val loader = TrickplayTileLoader(mockRepo)

    @Test
    fun `resolveTile calculates exact sheet index and x y width height crop coordinates`() {
        // 10x10 sprite sheets (100 tiles per sheet), 320x180 each, 10s interval
        val info = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 250,
            intervalMs = 10_000,
            mediaSourceId = "ms-42",
        )

        // Position 1,235,000 ms -> globalIndex = 123 -> sheet 1, localIndex = 23 -> row 2, col 3
        val spec = loader.resolveTile(
            itemId = "movie-99",
            trickplay = info,
            positionMs = 1_235_000L,
            sheetUrlProvider = { itemId, width, sheetIndex, sourceId ->
                "https://jf.local/Videos/$itemId/Trickplay/$width/$sheetIndex.jpg?mediaSourceId=$sourceId"
            },
        )

        assertNotNull(spec)
        assertEquals(1, spec!!.sheetIndex)
        assertEquals(123, spec.thumbnailIndex)
        assertEquals(3, spec.tileColumn)
        assertEquals(2, spec.tileRow)
        assertEquals(3 * 320, spec.cropX)
        assertEquals(2 * 180, spec.cropY)
        assertEquals(320, spec.cropWidth)
        assertEquals(180, spec.cropHeight)
        assertEquals(
            "https://jf.local/Videos/movie-99/Trickplay/320/1.jpg?mediaSourceId=ms-42",
            spec.sheetUrl,
        )
    }

    @Test
    fun `resolveTile clamps negative and out-of-range timestamps safely`() {
        val info = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 5,
            tileHeight = 5,
            thumbnailCount = 30,
            intervalMs = 10_000,
        )

        val negative = loader.resolveTile("id", info, -5_000L) { _, _, s, _ -> "sheet-$s" }
        assertEquals(0, negative?.thumbnailIndex)
        assertEquals(0, negative?.cropX)
        assertEquals(0, negative?.cropY)

        // Clamps to thumbnailCount - 1 = 29 -> sheet 1, localIndex = 4 -> row 0, col 4
        val pastEnd = loader.resolveTile("id", info, 99_999_000L) { _, _, s, _ -> "sheet-$s" }
        assertEquals(29, pastEnd?.thumbnailIndex)
        assertEquals(1, pastEnd?.sheetIndex)
        assertEquals(4, pastEnd?.tileColumn)
        assertEquals(0, pastEnd?.tileRow)
        assertEquals(4 * 320, pastEnd?.cropX)
    }

    @Test
    fun `resolveTileForPosition delegates to PlaybackRepository`() = runTest {
        val info = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 50,
            intervalMs = 10_000,
            mediaSourceId = "src-1",
        )
        coEvery {
            mockRepo.getTrickplaySheetUrl("item-7", 320, 0, "src-1")
        } returns "https://demo/Trickplay/320/0.jpg"

        val spec = loader.resolveTileForPosition("item-7", info, 45_000L)
        assertNotNull(spec)
        assertEquals("https://demo/Trickplay/320/0.jpg", spec?.sheetUrl)
        assertEquals(4 * 320, spec?.cropX)
        assertEquals(0, spec?.cropY)
    }

    @Test
    fun `resolveTile returns null on invalid trickplay metadata`() {
        val invalid = TrickplayInfo(
            width = 0,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 10,
            intervalMs = 10_000,
        )
        assertNull(loader.resolveTile("id", invalid, 10_000L) { _, _, _, _ -> "url" })
    }

    @Test
    fun `prefetchSheetIndices returns bounded current plus adjacent sheets`() {
        val info = TrickplayInfo(
            width = 320,
            height = 180,
            tileWidth = 10,
            tileHeight = 10,
            thumbnailCount = 250, // sheets 0, 1, 2
            intervalMs = 10_000,
        )
        assertEquals(listOf(0, 1), loader.prefetchSheetIndices(info, positionMs = 0L))
        assertEquals(listOf(0, 1, 2), loader.prefetchSheetIndices(info, positionMs = 1_200_000L))
        assertEquals(listOf(1, 2), loader.prefetchSheetIndices(info, positionMs = 2_400_000L))
    }

    @Test
    fun `accelerated hold to seek ramps from 1x to 10x and clamps to duration`() {
        val twoHoursMs = 7_200_000L

        val tap = loader.calculateAcceleratedSeek(
            currentPositionMs = 600_000L,
            mediaDurationMs = twoHoursMs,
            holdDurationMs = 200L,
            forward = true,
            baseStepMs = 10_000L,
        )
        val mediumHold = loader.calculateAcceleratedSeek(
            currentPositionMs = 600_000L,
            mediaDurationMs = twoHoursMs,
            holdDurationMs = 2_500L,
            forward = true,
            baseStepMs = 10_000L,
        )
        val longHold = loader.calculateAcceleratedSeek(
            currentPositionMs = 600_000L,
            mediaDurationMs = twoHoursMs,
            holdDurationMs = 7_000L,
            forward = true,
            baseStepMs = 10_000L,
        )
        val rewindClamped = loader.calculateAcceleratedSeek(
            currentPositionMs = 5_000L,
            mediaDurationMs = twoHoursMs,
            holdDurationMs = 7_000L,
            forward = false,
            baseStepMs = 10_000L,
        )

        assertEquals(1, tap.multiplier)
        assertEquals(10_000L, tap.deltaMs)
        assertEquals(4, mediumHold.multiplier)
        assertEquals(40_000L, mediumHold.deltaMs)
        assertEquals(10, longHold.multiplier)
        assertTrue(longHold.deltaMs > mediumHold.deltaMs)
        assertEquals(0L, rewindClamped.targetPositionMs)
    }
}
