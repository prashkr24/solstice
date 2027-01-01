package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.ActiveSkipSegment
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.ShowNextUpWhen
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.SkipSegmentPreferences
import javax.inject.Inject

/**
 * Outcome of evaluating the current playback timestamp against an item's [MediaSegment] list.
 */
data class SegmentEvaluationResult(
    val activeSkipSegment: ActiveSkipSegment? = null,
    val autoSkipTargetMs: Long? = null,
    val autoSkippedSegment: MediaSegment? = null,
    val toastMessage: String? = null,
    val triggerNextUpDuringCredits: Boolean = false,
)

/**
 * Tracks playback position against Jellyfin MediaSegments across all 5 segment types
 * (`INTRO`, `OUTRO`, `RECAP`, `PREVIEW`, `COMMERCIAL`), honoring per-type [SkipSegmentBehavior]
 * (`AUTO_SKIP` with toast + anti-loop guard, `ASK_TO_SKIP`, `OFF`) and Wholphin's
 * Edge Case #13 Next Up during-credits precedence.
 */
class MediaSegmentSkipController @Inject constructor() {

    private val autoSkippedSegmentIds = mutableSetOf<String>()
    private val dismissedSegmentIds = mutableSetOf<String>()
    private var creditsNextUpTriggeredForOutroId: String? = null

    fun evaluate(
        positionMs: Long,
        segments: List<MediaSegment>,
        preferences: SkipSegmentPreferences,
        hasNextEpisode: Boolean = false,
        showNextUpWhen: ShowNextUpWhen = ShowNextUpWhen.END_OF_PLAYBACK,
    ): SegmentEvaluationResult {
        if (segments.isEmpty() || positionMs < 0L) {
            return SegmentEvaluationResult()
        }

        val matching = segments.firstOrNull { segment ->
            segment.endMs > segment.startMs &&
                positionMs >= segment.startMs &&
                positionMs < segment.endMs - SEGMENT_END_GUARD_MS
        } ?: return SegmentEvaluationResult()

        // Edge Case #13: Outro + Next Episode + DURING_CREDITS triggers Next Up overlay instead of only a skip pill
        if (matching.type == MediaSegmentType.OUTRO &&
            hasNextEpisode &&
            showNextUpWhen == ShowNextUpWhen.DURING_CREDITS
        ) {
            val shouldTriggerNextUp = creditsNextUpTriggeredForOutroId != matching.id
            if (shouldTriggerNextUp) {
                creditsNextUpTriggeredForOutroId = matching.id
            }
            return SegmentEvaluationResult(
                activeSkipSegment = null,
                triggerNextUpDuringCredits = shouldTriggerNextUp,
            )
        }

        val behavior = preferences.behaviorFor(matching.type)
        return when (behavior) {
            SkipSegmentBehavior.OFF -> SegmentEvaluationResult()

            SkipSegmentBehavior.AUTO_SKIP -> {
                if (matching.id in autoSkippedSegmentIds) {
                    // Anti-loop guard: user manually scrubbed back into an already-skipped segment;
                    // show a non-intrusive ask button instead of trapping them in an infinite loop.
                    if (matching.id in dismissedSegmentIds) {
                        SegmentEvaluationResult()
                    } else {
                        SegmentEvaluationResult(
                            activeSkipSegment = ActiveSkipSegment(
                                segment = matching,
                                behavior = SkipSegmentBehavior.ASK_TO_SKIP,
                            ),
                        )
                    }
                } else {
                    autoSkippedSegmentIds += matching.id
                    SegmentEvaluationResult(
                        activeSkipSegment = null,
                        autoSkipTargetMs = matching.endMs,
                        autoSkippedSegment = matching,
                        toastMessage = "Skipped ${labelFor(matching.type)}",
                    )
                }
            }

            SkipSegmentBehavior.ASK_TO_SKIP -> {
                if (matching.id in dismissedSegmentIds) {
                    SegmentEvaluationResult()
                } else {
                    SegmentEvaluationResult(
                        activeSkipSegment = ActiveSkipSegment(
                            segment = matching,
                            behavior = SkipSegmentBehavior.ASK_TO_SKIP,
                        ),
                    )
                }
            }
        }
    }

    /**
     * Marks a segment as manually skipped so it does not re-trigger immediately.
     */
    fun markSkipped(segmentId: String) {
        autoSkippedSegmentIds += segmentId
        dismissedSegmentIds += segmentId
    }

    /**
     * Dismisses the skip prompt for [segmentId] for the remainder of this playback item.
     */
    fun dismissSegment(segmentId: String) {
        dismissedSegmentIds += segmentId
    }

    /**
     * Resets all tracking state when starting a new media item.
     */
    fun reset() {
        autoSkippedSegmentIds.clear()
        dismissedSegmentIds.clear()
        creditsNextUpTriggeredForOutroId = null
    }

    companion object {
        private const val SEGMENT_END_GUARD_MS = 250L

        fun labelFor(type: MediaSegmentType): String = when (type) {
            MediaSegmentType.INTRO -> "Intro"
            MediaSegmentType.OUTRO -> "Outro"
            MediaSegmentType.RECAP -> "Recap"
            MediaSegmentType.PREVIEW -> "Preview"
            MediaSegmentType.COMMERCIAL -> "Commercial"
            MediaSegmentType.UNKNOWN -> "Segment"
        }
    }
}
