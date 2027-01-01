package app.solstice.jellyfin.core.player

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.view.Display
import android.view.Window
import app.solstice.jellyfin.core.model.DisplayModeInfo
import app.solstice.jellyfin.core.model.RefreshRateSwitchMode
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Outcome of matching a video's resolution & frame rate against supported [Display.Mode]s.
 */
data class DisplayModeSelectionResult(
    val targetMode: DisplayModeInfo? = null,
    val isSeamless: Boolean = true,
    val requiresSettleDelayMs: Long = 0L,
    val summary: String? = null,
)

/**
 * Android Display Mode refresh-rate and TV resolution switcher (Edge Case #17):
 * - Matches exact integer multiples (`1x`, `2x`, `3x`, `4x`, `5x` — e.g. `23.976 -> 23.976/47.95/71.93/119.88Hz`),
 *   falling back to `2.5x` (`24 -> 60Hz` pulldown) if no integer multiple exists.
 * - Detects Android 12+ (`API 31+`) seamless switching via `Display.Mode.alternativeRefreshRates`.
 * - Flags a **2-second HDMI settle delay** (`2000ms`) on non-seamless switches so playback pauses
 *   briefly while TV/AVR handshakes complete.
 * - Always restores `window.attributes.preferredDisplayModeId = 0` on playback exit.
 */
@Singleton
class RefreshRateController @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val isTvDevice: Boolean by lazy {
        runCatching {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        }.getOrDefault(false)
    }

    /**
     * Pure, unit-testable display mode selection algorithm.
     */
    fun selectBestDisplayMode(
        videoWidth: Int,
        videoHeight: Int,
        videoFps: Float,
        currentMode: DisplayModeInfo,
        supportedModes: List<DisplayModeInfo>,
        switchMode: RefreshRateSwitchMode,
        allowResolutionSwitch: Boolean,
    ): DisplayModeSelectionResult {
        if (switchMode == RefreshRateSwitchMode.OFF || videoFps <= 0f || supportedModes.isEmpty()) {
            return DisplayModeSelectionResult(
                targetMode = null,
                isSeamless = true,
                requiresSettleDelayMs = 0L,
                summary = formatModeSummary(currentMode),
            )
        }

        // Filter resolution candidates: keep current resolution unless TV resolution switching is enabled
        val resolutionCandidates = if (allowResolutionSwitch && videoWidth > 0 && videoHeight > 0) {
            val equalOrHigher = supportedModes.filter {
                it.width >= videoWidth && it.height >= videoHeight
            }
            if (equalOrHigher.isNotEmpty()) {
                val minArea = equalOrHigher.minOf { it.width.toLong() * it.height.toLong() }
                equalOrHigher.filter { it.width.toLong() * it.height.toLong() == minArea }
            } else {
                // Video exceeds max display resolution; pick highest display resolution
                val maxArea = supportedModes.maxOf { it.width.toLong() * it.height.toLong() }
                supportedModes.filter { it.width.toLong() * it.height.toLong() == maxArea }
            }
        } else {
            supportedModes.filter {
                it.width == currentMode.width && it.height == currentMode.height
            }.ifEmpty { listOf(currentMode) }
        }

        val candidates = if (switchMode == RefreshRateSwitchMode.SEAMLESS_ONLY) {
            resolutionCandidates.filter { candidate ->
                candidate.modeId == currentMode.modeId || isModeSeamlessFrom(currentMode, candidate)
            }
        } else {
            resolutionCandidates
        }

        if (candidates.isEmpty()) {
            return DisplayModeSelectionResult(summary = formatModeSummary(currentMode))
        }

        val best = pickBestRefreshCandidate(videoFps, candidates, currentMode)
            ?: return DisplayModeSelectionResult(summary = formatModeSummary(currentMode))

        if (best.modeId == currentMode.modeId) {
            return DisplayModeSelectionResult(
                targetMode = null,
                isSeamless = true,
                requiresSettleDelayMs = 0L,
                summary = formatModeSummary(currentMode),
            )
        }

        val seamless = isModeSeamlessFrom(currentMode, best)
        return DisplayModeSelectionResult(
            targetMode = best,
            isSeamless = seamless,
            requiresSettleDelayMs = if (seamless) 0L else NON_SEAMLESS_SETTLE_DELAY_MS,
            summary = formatModeSummary(best),
        )
    }

    /**
     * Applies the optimal [Display.Mode] to [window] for the active video stream.
     * Returns the selection result (including [DisplayModeSelectionResult.requiresSettleDelayMs]).
     */
    fun applyForVideo(
        window: Window,
        videoWidth: Int,
        videoHeight: Int,
        videoFps: Float,
        switchMode: RefreshRateSwitchMode,
        allowResolutionSwitch: Boolean,
    ): DisplayModeSelectionResult {
        val display = resolveDisplay(window) ?: return DisplayModeSelectionResult()
        val currentMode = display.mode.toDisplayModeInfo()
        val supportedModes = display.supportedModes.map { it.toDisplayModeInfo() }

        // Resolution switching is TV-only to avoid unexpected scaling on fixed-resolution phones
        val effectiveResSwitch = allowResolutionSwitch && isTvDevice && switchMode != RefreshRateSwitchMode.OFF

        val selection = selectBestDisplayMode(
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            videoFps = videoFps,
            currentMode = currentMode,
            supportedModes = supportedModes,
            switchMode = switchMode,
            allowResolutionSwitch = effectiveResSwitch,
        )

        val target = selection.targetMode
        if (target != null) {
            runCatching {
                val attrs = window.attributes
                if (attrs.preferredDisplayModeId != target.modeId) {
                    attrs.preferredDisplayModeId = target.modeId
                    window.attributes = attrs
                    Timber.i(
                        "Switched display mode -> %s (seamless=%b, settle=%dms)",
                        selection.summary,
                        selection.isSeamless,
                        selection.requiresSettleDelayMs,
                    )
                }
            }.onFailure { err ->
                Timber.w(err, "Failed to switch display mode to %d", target.modeId)
            }
        }
        return selection
    }

    /**
     * Restores the default system display mode (`preferredDisplayModeId = 0`) on playback exit.
     */
    fun restoreDefaultMode(window: Window) {
        runCatching {
            val attrs = window.attributes
            if (attrs.preferredDisplayModeId != 0) {
                attrs.preferredDisplayModeId = 0
                window.attributes = attrs
                Timber.d("Restored system default display mode (preferredDisplayModeId = 0)")
            }
        }.onFailure { err ->
            Timber.w(err, "Failed to restore default display mode")
        }
    }

    fun getCurrentDisplayModeSummary(window: Window?): String? {
        val display = window?.let { resolveDisplay(it) } ?: return null
        return formatModeSummary(display.mode.toDisplayModeInfo())
    }

    private fun pickBestRefreshCandidate(
        videoFps: Float,
        candidates: List<DisplayModeInfo>,
        currentMode: DisplayModeInfo,
    ): DisplayModeInfo? {
        // Pass 1: Exact integer multiples (1x..5x) within tight tolerance (0.05 Hz)
        val exactMultiples = candidates.mapNotNull { mode ->
            val matchedMultiplier = (1..5).firstOrNull { mult ->
                abs(mode.refreshRateHz - (videoFps * mult)) <= EXACT_FPS_TOLERANCE_HZ
            }
            if (matchedMultiplier != null) {
                val delta = abs(mode.refreshRateHz - (videoFps * matchedMultiplier))
                Triple(mode, matchedMultiplier, delta)
            } else {
                null
            }
        }
        if (exactMultiples.isNotEmpty()) {
            return exactMultiples.minWithOrNull(
                compareBy<Triple<DisplayModeInfo, Int, Float>>(
                    { it.third > 0.01f }, // Prefer ultra-exact fractional match (23.976 vs 24.000)
                    { !isModeSeamlessFrom(currentMode, it.first) }, // Prefer seamless when tied
                    { it.second }, // Prefer lowest exact multiple (1x > 2x > 3x)
                    { it.third },
                ),
            )?.first
        }

        // Pass 2: Broader integer multiple tolerance (e.g. 23.976 -> 24Hz / 48Hz / 120Hz)
        val nearMultiples = candidates.mapNotNull { mode ->
            val matchedMultiplier = (1..5).firstOrNull { mult ->
                abs(mode.refreshRateHz - (videoFps * mult)) <= NEAR_FPS_TOLERANCE_HZ
            }
            if (matchedMultiplier != null) {
                Triple(mode, matchedMultiplier, abs(mode.refreshRateHz - (videoFps * matchedMultiplier)))
            } else {
                null
            }
        }
        if (nearMultiples.isNotEmpty()) {
            return nearMultiples.minWithOrNull(
                compareBy<Triple<DisplayModeInfo, Int, Float>>(
                    { it.third },
                    { !isModeSeamlessFrom(currentMode, it.first) },
                    { it.second },
                ),
            )?.first
        }

        // Pass 3: 2.5x pulldown fallback (24fps / 23.976fps -> 60Hz / 59.94Hz)
        val pulldownCandidates = candidates.filter { mode ->
            abs(mode.refreshRateHz - (videoFps * 2.5f)) <= NEAR_FPS_TOLERANCE_HZ
        }
        if (pulldownCandidates.isNotEmpty()) {
            return pulldownCandidates.minByOrNull { abs(it.refreshRateHz - (videoFps * 2.5f)) }
        }

        return null
    }

    private fun isModeSeamlessFrom(current: DisplayModeInfo, target: DisplayModeInfo): Boolean {
        if (current.modeId == target.modeId) return true
        if (current.width != target.width || current.height != target.height) return false
        return current.alternativeRefreshRatesHz.any { altHz ->
            abs(altHz - target.refreshRateHz) <= EXACT_FPS_TOLERANCE_HZ
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveDisplay(window: Window): Display? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.context.display ?: window.windowManager.defaultDisplay
        } else {
            window.windowManager.defaultDisplay
        }

    private fun Display.Mode.toDisplayModeInfo(): DisplayModeInfo {
        val altRates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alternativeRefreshRates.toList()
        } else {
            emptyList()
        }
        return DisplayModeInfo(
            modeId = modeId,
            width = physicalWidth,
            height = physicalHeight,
            refreshRateHz = refreshRate,
            alternativeRefreshRatesHz = altRates,
        )
    }

    companion object {
        const val NON_SEAMLESS_SETTLE_DELAY_MS = 2_000L
        private const val EXACT_FPS_TOLERANCE_HZ = 0.05f
        private const val NEAR_FPS_TOLERANCE_HZ = 0.15f

        fun formatModeSummary(mode: DisplayModeInfo): String =
            "${mode.width}×${mode.height} @ ${"%.2f".format(mode.refreshRateHz)} Hz"
    }
}
