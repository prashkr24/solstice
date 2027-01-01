package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

/**
 * Resolved Trickplay sprite sheet URL and exact pixel crop rectangle `(x, y, width, height)`
 * for rendering scrub-bar preview thumbnails cleanly on TV and Phone.
 */
data class TrickplayTileSpec(
    val sheetUrl: String,
    val sheetIndex: Int,
    val tileColumn: Int,
    val tileRow: Int,
    val cropX: Int,
    val cropY: Int,
    val cropWidth: Int,
    val cropHeight: Int,
    val thumbnailIndex: Int,
)

/**
 * Accelerated hold-to-seek calculation output for D-pad and touch scrubbing.
 */
data class AcceleratedSeekStep(
    val deltaMs: Long,
    val multiplier: Int,
    val targetPositionMs: Long,
)

/**
 * Resolves Trickplay sprite sheet URLs & exact tile crop rects (Edge Case #14) and
 * computes duration-aware hold-to-seek acceleration steps (Domain 6).
 */
@Singleton
class TrickplayTileLoader @Inject constructor(
    private val playbackRepository: PlaybackRepository,
) {
    /**
     * Pure tile-coordinate resolver suitable for both production callers and deterministic unit tests.
     */
    fun resolveTile(
        itemId: String,
        trickplay: TrickplayInfo,
        positionMs: Long,
        sheetUrlProvider: (itemId: String, width: Int, sheetIndex: Int, mediaSourceId: String?) -> String?,
    ): TrickplayTileSpec? {
        if (trickplay.width <= 0 || trickplay.height <= 0 ||
            trickplay.tileWidth <= 0 || trickplay.tileHeight <= 0 ||
            trickplay.intervalMs <= 0 || trickplay.thumbnailCount <= 0
        ) {
            return null
        }

        val clampedPos = positionMs.coerceAtLeast(0L)
        val globalIndex = (clampedPos / trickplay.intervalMs).toInt()
            .coerceIn(0, trickplay.thumbnailCount - 1)
        val tilesPerSheet = trickplay.tileWidth * trickplay.tileHeight
        val sheetIndex = globalIndex / tilesPerSheet
        val localIndex = globalIndex % tilesPerSheet
        val row = localIndex / trickplay.tileWidth
        val col = localIndex % trickplay.tileWidth

        val sheetUrl = sheetUrlProvider(
            itemId,
            trickplay.width,
            sheetIndex,
            trickplay.mediaSourceId,
        )?.takeIf { it.isNotBlank() } ?: return null

        return TrickplayTileSpec(
            sheetUrl = sheetUrl,
            sheetIndex = sheetIndex,
            tileColumn = col,
            tileRow = row,
            cropX = col * trickplay.width,
            cropY = row * trickplay.height,
            cropWidth = trickplay.width,
            cropHeight = trickplay.height,
            thumbnailIndex = globalIndex,
        )
    }

    /**
     * Resolves a [TrickplayTileSpec] using [PlaybackRepository.getTrickplaySheetUrl].
     */
    suspend fun resolveTileForPosition(
        itemId: String,
        trickplay: TrickplayInfo,
        positionMs: Long,
    ): TrickplayTileSpec? {
        if (trickplay.intervalMs <= 0 || trickplay.thumbnailCount <= 0 ||
            trickplay.tileWidth <= 0 || trickplay.tileHeight <= 0
        ) {
            return null
        }
        val clampedPos = positionMs.coerceAtLeast(0L)
        val globalIndex = (clampedPos / trickplay.intervalMs).toInt()
            .coerceIn(0, trickplay.thumbnailCount - 1)
        val sheetIndex = globalIndex / (trickplay.tileWidth * trickplay.tileHeight)
        val url = playbackRepository.getTrickplaySheetUrl(
            itemId = itemId,
            width = trickplay.width,
            sheetIndex = sheetIndex,
            mediaSourceId = trickplay.mediaSourceId,
        )
        return resolveTile(
            itemId = itemId,
            trickplay = trickplay,
            positionMs = positionMs,
            sheetUrlProvider = { _, _, _, _ -> url },
        )
    }

    /**
     * Returns adjacent sprite sheet indices (current +/- [lookAheadSheets]) to prefetch while scrubbing.
     */
    fun prefetchSheetIndices(
        trickplay: TrickplayInfo,
        positionMs: Long,
        lookAheadSheets: Int = 1,
    ): List<Int> {
        if (trickplay.intervalMs <= 0 || trickplay.thumbnailCount <= 0 ||
            trickplay.tileWidth <= 0 || trickplay.tileHeight <= 0
        ) {
            return emptyList()
        }
        val tilesPerSheet = trickplay.tileWidth * trickplay.tileHeight
        val maxSheet = ((trickplay.thumbnailCount - 1) / tilesPerSheet).coerceAtLeast(0)
        val currentSheet = trickplay.sheetIndexFor(positionMs).coerceIn(0, maxSheet)
        val start = (currentSheet - lookAheadSheets).coerceAtLeast(0)
        val end = (currentSheet + lookAheadSheets).coerceAtMost(maxSheet)
        return (start..end).toList()
    }

    /**
     * Calculates Wholphin-style hold-to-seek accelerated step sizes (`1x..10x`) dynamically scaled
     * by hold duration and media runtime so both 5-minute clips and 3-hour epics scrub smoothly.
     */
    fun calculateAcceleratedSeek(
        currentPositionMs: Long,
        mediaDurationMs: Long,
        holdDurationMs: Long,
        forward: Boolean,
        baseStepMs: Long = DEFAULT_BASE_STEP_MS,
        seekBarSteps: Int = DEFAULT_SEEK_BAR_STEPS,
    ): AcceleratedSeekStep {
        val multiplier = when {
            holdDurationMs < 750L -> 1
            holdDurationMs < 1_750L -> 2
            holdDurationMs < 3_000L -> 4
            holdDurationMs < 4_500L -> 6
            holdDurationMs < 6_500L -> 8
            else -> 10
        }

        val durationScaledBase = if (mediaDurationMs > 0L) {
            val stepFromDivisions = (mediaDurationMs.toDouble() / seekBarSteps.coerceIn(4, 64))
                .roundToLong()
                .coerceIn(MIN_STEP_MS, MAX_BASE_STEP_MS)
            minOf(baseStepMs.coerceAtLeast(MIN_STEP_MS), stepFromDivisions)
        } else {
            baseStepMs.coerceAtLeast(MIN_STEP_MS)
        }

        val maxSingleJump = if (mediaDurationMs > 0L) {
            (mediaDurationMs / 8L).coerceAtLeast(durationScaledBase)
        } else {
            durationScaledBase * 10L
        }

        val magnitude = (durationScaledBase * multiplier).coerceAtMost(maxSingleJump)
        val signedDelta = if (forward) magnitude else -magnitude
        val rawTarget = currentPositionMs + signedDelta
        val clampedTarget = if (mediaDurationMs > 0L) {
            rawTarget.coerceIn(0L, mediaDurationMs)
        } else {
            rawTarget.coerceAtLeast(0L)
        }

        return AcceleratedSeekStep(
            deltaMs = signedDelta,
            multiplier = multiplier,
            targetPositionMs = clampedTarget,
        )
    }

    companion object {
        const val DEFAULT_BASE_STEP_MS = 10_000L
        const val DEFAULT_SEEK_BAR_STEPS = 16
        private const val MIN_STEP_MS = 2_000L
        private const val MAX_BASE_STEP_MS = 30_000L
    }
}
