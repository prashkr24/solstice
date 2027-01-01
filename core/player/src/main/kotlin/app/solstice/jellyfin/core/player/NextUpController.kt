package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.NextUpState
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.ShowNextUpWhen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/**
 * Manages the Next Up countdown overlay (near credits/outro or at end of playback)
 * and Wholphin-parity **Pass-Out Protection**, pausing automatic episode advancement
 * after either:
 * 1. [maxConsecutiveAutoPlayEpisodes] consecutive unattended auto-played episodes, OR
 * 2. Elapsed idle time since the last user interaction exceeding [PlaybackPreferences.passOutProtectionMs].
 */
class NextUpController(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val defaultMaxConsecutiveAutoPlayEpisodes: Int = DEFAULT_MAX_CONSECUTIVE_AUTO_PLAY_EPISODES,
) {
    @Inject
    constructor() : this(
        clockMs = { System.currentTimeMillis() },
        defaultMaxConsecutiveAutoPlayEpisodes = DEFAULT_MAX_CONSECUTIVE_AUTO_PLAY_EPISODES,
    )

    private val _state = MutableStateFlow<NextUpState?>(null)
    val state: StateFlow<NextUpState?> = _state.asStateFlow()

    private var lastUserInteractionEpochMs: Long = clockMs()
    private var consecutiveAutoPlayedEpisodes: Int = 0
    private var dismissedForCurrentItem: Boolean = false

    val currentConsecutiveAutoPlayedEpisodes: Int
        get() = consecutiveAutoPlayedEpisodes

    /**
     * Records active viewer interaction (remote D-pad, touch, play/pause, seek, manual next),
     * resetting Pass-Out Protection counters and idle timer.
     */
    fun recordUserInteraction() {
        lastUserInteractionEpochMs = clockMs()
        consecutiveAutoPlayedEpisodes = 0
    }

    /**
     * Resets per-item Next Up overlay state when loading a new item.
     * Preserves Pass-Out Protection history across consecutive auto-played episodes!
     */
    fun onNewItemStarted(wasAutoPlayed: Boolean) {
        _state.value = null
        dismissedForCurrentItem = false
        if (wasAutoPlayed) {
            consecutiveAutoPlayedEpisodes += 1
        } else {
            recordUserInteraction()
        }
    }

    /**
     * Returns `true` when Pass-Out Protection should pause automatic episode playback.
     */
    fun isPassOutProtectionTriggered(
        preferences: PlaybackPreferences,
        maxConsecutiveEpisodes: Int = defaultMaxConsecutiveAutoPlayEpisodes,
    ): Boolean {
        val timeLimitMs = preferences.passOutProtectionMs
        val timeProtectionEnabled = timeLimitMs > 0L
        val episodeProtectionEnabled = maxConsecutiveEpisodes > 0 && timeProtectionEnabled

        val idleExceeded = timeProtectionEnabled &&
            (clockMs() - lastUserInteractionEpochMs) >= timeLimitMs
        val consecutiveExceeded = episodeProtectionEnabled &&
            consecutiveAutoPlayedEpisodes >= maxConsecutiveEpisodes

        return idleExceeded || consecutiveExceeded
    }

    /**
     * Evaluates whether Next Up should activate during playback (credits/outro or final seconds).
     */
    fun onPlaybackProgress(
        positionMs: Long,
        durationMs: Long,
        nextItem: MediaItem?,
        preferences: PlaybackPreferences,
        triggeredByOutroSegment: Boolean = false,
        maxConsecutiveEpisodes: Int = defaultMaxConsecutiveAutoPlayEpisodes,
    ): NextUpState? {
        if (dismissedForCurrentItem || nextItem == null) return _state.value
        if (preferences.showNextUpWhen == ShowNextUpWhen.NEVER) return null
        if (_state.value != null) return _state.value

        val nearEndFallback = durationMs > NEAR_END_MIN_DURATION_MS &&
            (durationMs - positionMs) in 1L..DEFAULT_CREDITS_FALLBACK_WINDOW_MS

        val shouldShow = when (preferences.showNextUpWhen) {
            ShowNextUpWhen.DURING_CREDITS -> triggeredByOutroSegment || nearEndFallback
            ShowNextUpWhen.END_OF_PLAYBACK -> false
            ShowNextUpWhen.NEVER -> false
        }

        if (!shouldShow) return null
        return activateNextUp(
            nextItem = nextItem,
            preferences = preferences,
            isTriggeredByCredits = true,
            maxConsecutiveEpisodes = maxConsecutiveEpisodes,
        )
    }

    /**
     * Triggers Next Up when the current media item finishes playback.
     * Returns `true` if playback should auto-advance immediately (delay == 0 and not suppressed).
     */
    fun onPlaybackEnded(
        nextItem: MediaItem?,
        preferences: PlaybackPreferences,
        maxConsecutiveEpisodes: Int = defaultMaxConsecutiveAutoPlayEpisodes,
    ): Boolean {
        if (dismissedForCurrentItem || nextItem == null) return false
        if (preferences.showNextUpWhen == ShowNextUpWhen.NEVER) return false

        val existing = _state.value
        val active = existing ?: activateNextUp(
            nextItem = nextItem,
            preferences = preferences,
            isTriggeredByCredits = false,
            maxConsecutiveEpisodes = maxConsecutiveEpisodes,
        )

        return active.isAutoPlayEnabled && !active.isSuppressedByPassOut && active.remainingSeconds <= 0
    }

    /**
     * Advances the countdown timer by 1 second.
     * Returns `true` on the tick when auto-play should fire immediately.
     */
    fun tickOneSecond(): Boolean {
        val current = _state.value ?: return false
        if (!current.isAutoPlayEnabled || current.isSuppressedByPassOut) {
            return false
        }
        val nextRemaining = (current.remainingSeconds - 1).coerceAtLeast(0)
        _state.value = current.copy(remainingSeconds = nextRemaining)
        return nextRemaining == 0
    }

    /**
     * Dismisses the Next Up overlay for the current item without advancing.
     */
    fun dismiss() {
        dismissedForCurrentItem = true
        _state.value = null
        recordUserInteraction()
    }

    /**
     * Clears overlay state completely (e.g. on stop/release).
     */
    fun resetAll() {
        _state.value = null
        dismissedForCurrentItem = false
        consecutiveAutoPlayedEpisodes = 0
        lastUserInteractionEpochMs = clockMs()
    }

    private fun activateNextUp(
        nextItem: MediaItem,
        preferences: PlaybackPreferences,
        isTriggeredByCredits: Boolean,
        maxConsecutiveEpisodes: Int,
    ): NextUpState {
        val suppressedByPassOut = isPassOutProtectionTriggered(
            preferences = preferences,
            maxConsecutiveEpisodes = maxConsecutiveEpisodes,
        )
        val autoPlayActive = preferences.autoPlayNext && !suppressedByPassOut
        val delaySeconds = preferences.autoPlayNextDelaySeconds.coerceIn(0, 60)

        val nextState = NextUpState(
            nextItem = nextItem,
            remainingSeconds = delaySeconds,
            totalCountdownSeconds = delaySeconds,
            isTriggeredByCredits = isTriggeredByCredits,
            isAutoPlayEnabled = autoPlayActive,
            isSuppressedByPassOut = suppressedByPassOut,
        )
        _state.value = nextState
        return nextState
    }

    companion object {
        const val DEFAULT_MAX_CONSECUTIVE_AUTO_PLAY_EPISODES = 3
        private const val DEFAULT_CREDITS_FALLBACK_WINDOW_MS = 15_000L
        private const val NEAR_END_MIN_DURATION_MS = 60_000L
    }
}
