package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.ShowNextUpWhen
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.SkipSegmentPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSegmentSkipControllerTest {

    private fun segment(
        id: String,
        type: MediaSegmentType,
        startSec: Long,
        endSec: Long,
    ) = MediaSegment(
        id = id,
        itemId = "item-1",
        type = type,
        startTicks = startSec * 10_000_000L,
        endTicks = endSec * 10_000_000L,
    )

    @Test
    fun `auto skip fires once with toast and guards against infinite loop on scrub back`() {
        val controller = MediaSegmentSkipController()
        val intro = segment("seg-intro", MediaSegmentType.INTRO, 10, 90)
        val prefs = SkipSegmentPreferences(intro = SkipSegmentBehavior.AUTO_SKIP)

        // First entry triggers AUTO_SKIP + toast
        val first = controller.evaluate(positionMs = 15_000L, segments = listOf(intro), preferences = prefs)
        assertEquals(90_000L, first.autoSkipTargetMs)
        assertEquals("Skipped Intro", first.toastMessage)
        assertNull(first.activeSkipSegment)

        // User manually scrubs back into the same intro: anti-loop guard shows ASK pill instead of looping
        val second = controller.evaluate(positionMs = 20_000L, segments = listOf(intro), preferences = prefs)
        assertNull(second.autoSkipTargetMs)
        assertNotNull(second.activeSkipSegment)
        assertEquals(SkipSegmentBehavior.ASK_TO_SKIP, second.activeSkipSegment?.behavior)
    }

    @Test
    fun `ask to skip emits active segment and respects user dismissal`() {
        val controller = MediaSegmentSkipController()
        val commercial = segment("seg-ad", MediaSegmentType.COMMERCIAL, 100, 140)
        val prefs = SkipSegmentPreferences(commercial = SkipSegmentBehavior.ASK_TO_SKIP)

        val active = controller.evaluate(positionMs = 110_000L, segments = listOf(commercial), preferences = prefs)
        assertEquals("seg-ad", active.activeSkipSegment?.segment?.id)
        assertEquals(SkipSegmentBehavior.ASK_TO_SKIP, active.activeSkipSegment?.behavior)

        controller.dismissSegment("seg-ad")
        val afterDismiss = controller.evaluate(positionMs = 115_000L, segments = listOf(commercial), preferences = prefs)
        assertNull(afterDismiss.activeSkipSegment)
    }

    @Test
    fun `all five segment types honor OFF behavior cleanly`() {
        val controller = MediaSegmentSkipController()
        val allTypes = listOf(
            segment("s1", MediaSegmentType.INTRO, 0, 10),
            segment("s2", MediaSegmentType.OUTRO, 20, 30),
            segment("s3", MediaSegmentType.RECAP, 40, 50),
            segment("s4", MediaSegmentType.PREVIEW, 60, 70),
            segment("s5", MediaSegmentType.COMMERCIAL, 80, 90),
        )
        val offPrefs = SkipSegmentPreferences(
            intro = SkipSegmentBehavior.OFF,
            outro = SkipSegmentBehavior.OFF,
            recap = SkipSegmentBehavior.OFF,
            preview = SkipSegmentBehavior.OFF,
            commercial = SkipSegmentBehavior.OFF,
        )

        listOf(5_000L, 25_000L, 45_000L, 65_000L, 85_000L).forEach { pos ->
            val result = controller.evaluate(positionMs = pos, segments = allTypes, preferences = offPrefs)
            assertNull(result.activeSkipSegment)
            assertNull(result.autoSkipTargetMs)
            assertFalse(result.triggerNextUpDuringCredits)
        }
    }

    @Test
    fun `outro triggers Next Up during credits when next episode exists`() {
        val controller = MediaSegmentSkipController()
        val outro = segment("seg-outro", MediaSegmentType.OUTRO, 1200, 1290)
        val prefs = SkipSegmentPreferences(outro = SkipSegmentBehavior.ASK_TO_SKIP)

        val first = controller.evaluate(
            positionMs = 1_210_000L,
            segments = listOf(outro),
            preferences = prefs,
            hasNextEpisode = true,
            showNextUpWhen = ShowNextUpWhen.DURING_CREDITS,
        )
        assertTrue(first.triggerNextUpDuringCredits)
        assertNull(first.activeSkipSegment)

        // Subsequent ticks within same outro do not re-fire triggerNextUpDuringCredits
        val second = controller.evaluate(
            positionMs = 1_215_000L,
            segments = listOf(outro),
            preferences = prefs,
            hasNextEpisode = true,
            showNextUpWhen = ShowNextUpWhen.DURING_CREDITS,
        )
        assertFalse(second.triggerNextUpDuringCredits)
    }

    @Test
    fun `reset clears auto-skipped and dismissed memory for new item`() {
        val controller = MediaSegmentSkipController()
        val recap = segment("seg-recap", MediaSegmentType.RECAP, 0, 45)
        val prefs = SkipSegmentPreferences(recap = SkipSegmentBehavior.AUTO_SKIP)

        assertEquals(45_000L, controller.evaluate(5_000L, listOf(recap), prefs).autoSkipTargetMs)
        assertNull(controller.evaluate(10_000L, listOf(recap), prefs).autoSkipTargetMs)

        controller.reset()
        assertEquals(45_000L, controller.evaluate(5_000L, listOf(recap), prefs).autoSkipTargetMs)
    }
}
