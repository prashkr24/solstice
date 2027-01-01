package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.ShowNextUpWhen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NextUpControllerTest {

    private fun episode(number: Int) = MediaItem(
        id = "ep-$number",
        name = "Episode $number",
        type = MediaType.EPISODE,
        seriesId = "series-1",
        seasonNumber = 1,
        episodeNumber = number,
    )

    @Test
    fun `triggers countdown during credits and auto-advances when countdown hits zero`() {
        var nowMs = 1_000_000L
        val controller = NextUpController(clockMs = { nowMs })
        val prefs = PlaybackPreferences(
            showNextUpWhen = ShowNextUpWhen.DURING_CREDITS,
            autoPlayNext = true,
            autoPlayNextDelaySeconds = 3,
            passOutProtectionMs = 2L * 60L * 60L * 1000L,
        )

        val state = controller.onPlaybackProgress(
            positionMs = 1_200_000L,
            durationMs = 1_300_000L,
            nextItem = episode(2),
            preferences = prefs,
            triggeredByOutroSegment = true,
        )
        assertNotNull(state)
        assertEquals(3, state!!.remainingSeconds)
        assertTrue(state.isTriggeredByCredits)
        assertTrue(state.isAutoPlayEnabled)
        assertFalse(state.isSuppressedByPassOut)

        assertFalse(controller.tickOneSecond()) // 2s left
        assertEquals(2, controller.state.value?.remainingSeconds)
        assertFalse(controller.tickOneSecond()) // 1s left
        assertEquals(1, controller.state.value?.remainingSeconds)
        assertTrue(controller.tickOneSecond()) // 0s -> auto-advance fires!
        assertEquals(0, controller.state.value?.remainingSeconds)
    }

    @Test
    fun `pass out protection pauses auto play after configured consecutive auto-played episodes`() {
        var nowMs = 1_000_000L
        val controller = NextUpController(
            clockMs = { nowMs },
            defaultMaxConsecutiveAutoPlayEpisodes = 3,
        )
        val prefs = PlaybackPreferences(
            showNextUpWhen = ShowNextUpWhen.END_OF_PLAYBACK,
            autoPlayNext = true,
            autoPlayNextDelaySeconds = 10,
            passOutProtectionMs = 2L * 60L * 60L * 1000L,
        )

        // Simulate 3 consecutive unattended auto-played episodes
        controller.onNewItemStarted(wasAutoPlayed = true)
        controller.onNewItemStarted(wasAutoPlayed = true)
        assertFalse(controller.isPassOutProtectionTriggered(prefs))

        controller.onNewItemStarted(wasAutoPlayed = true)
        assertEquals(3, controller.currentConsecutiveAutoPlayedEpisodes)
        assertTrue(controller.isPassOutProtectionTriggered(prefs))

        // At end of 3rd consecutive episode, Next Up displays but auto-play is paused/suppressed
        val shouldAdvanceImmediately = controller.onPlaybackEnded(
            nextItem = episode(4),
            preferences = prefs,
        )
        assertFalse(shouldAdvanceImmediately)
        val nextUp = controller.state.value
        assertNotNull(nextUp)
        assertTrue(nextUp!!.isSuppressedByPassOut)
        assertFalse(nextUp.isAutoPlayEnabled)

        // Ticking does NOT advance while suppressed
        assertFalse(controller.tickOneSecond())
        assertEquals(10, controller.state.value?.remainingSeconds)

        // Recording user interaction resets Pass-Out Protection cleanly
        controller.recordUserInteraction()
        assertEquals(0, controller.currentConsecutiveAutoPlayedEpisodes)
        assertFalse(controller.isPassOutProtectionTriggered(prefs))
    }

    @Test
    fun `pass out protection also pauses auto play after idle time exceeds configured limit`() {
        var nowMs = 10_000L
        val controller = NextUpController(clockMs = { nowMs })
        val oneHourMs = 60L * 60L * 1000L
        val prefs = PlaybackPreferences(
            showNextUpWhen = ShowNextUpWhen.END_OF_PLAYBACK,
            autoPlayNext = true,
            autoPlayNextDelaySeconds = 5,
            passOutProtectionMs = oneHourMs,
        )

        controller.onNewItemStarted(wasAutoPlayed = false)
        assertFalse(controller.isPassOutProtectionTriggered(prefs))

        // Advance clock past 1 hour without interaction
        nowMs += oneHourMs + 5_000L
        assertTrue(controller.isPassOutProtectionTriggered(prefs))

        controller.onPlaybackEnded(nextItem = episode(2), preferences = prefs)
        assertTrue(controller.state.value?.isSuppressedByPassOut == true)
        assertFalse(controller.state.value?.isAutoPlayEnabled == true)
    }

    @Test
    fun `pass out protection disabled when passOutProtectionMs is zero`() {
        var nowMs = 0L
        val controller = NextUpController(clockMs = { nowMs }, defaultMaxConsecutiveAutoPlayEpisodes = 2)
        val disabledPrefs = PlaybackPreferences(
            autoPlayNext = true,
            passOutProtectionMs = 0L,
        )

        controller.onNewItemStarted(wasAutoPlayed = true)
        controller.onNewItemStarted(wasAutoPlayed = true)
        controller.onNewItemStarted(wasAutoPlayed = true)
        nowMs += 10L * 60L * 60L * 1000L

        assertFalse(controller.isPassOutProtectionTriggered(disabledPrefs))
    }

    @Test
    fun `showNextUpWhen NEVER suppresses Next Up overlay completely`() {
        val controller = NextUpController()
        val neverPrefs = PlaybackPreferences(showNextUpWhen = ShowNextUpWhen.NEVER)

        assertNull(
            controller.onPlaybackProgress(
                positionMs = 1_195_000L,
                durationMs = 1_200_000L,
                nextItem = episode(2),
                preferences = neverPrefs,
                triggeredByOutroSegment = true,
            ),
        )
        assertFalse(controller.onPlaybackEnded(episode(2), neverPrefs))
        assertNull(controller.state.value)
    }
}
