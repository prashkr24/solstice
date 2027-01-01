package app.solstice.jellyfin.core.player

import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.SubtitleView
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.SubtitleBackgroundStyle
import app.solstice.jellyfin.core.model.SubtitleEdgeStyle
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import io.github.peerless2012.ass.media.AssHandler
import io.github.peerless2012.ass.media.kt.withAssSupport
import io.github.peerless2012.ass.media.type.AssRenderType
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

/**
 * Maps Solstice's 13-option [SubtitleStyleConfig] (plus separate HDR subtitle style) to:
 * 1. Media3 [CaptionStyleCompat], fractional text size, bottom padding fraction, and guarded
 *    `SubtitlePainter` outline-width override (Edge Case #7).
 * 2. libmpv property maps (`sub-font-size`, `sub-margin-y`, `sub-outline-size`,
 *    `sub-shadow-offset`, `sub-border-style`, `sub-delay`) using Wholphin's 0.8x parity scaling.
 * 3. `ass-media` (`libass`) [AssHandler] integration hooks when [AssPlaybackMode.LIBASS] is enabled.
 */
@Singleton
@UnstableApi
class SubtitleStyleMapper @Inject constructor() {

    /**
     * Resolves the effective [SubtitleStyleConfig], switching to [hdrStyle] when separate HDR
     * styling is enabled and both the media and display are HDR-capable.
     */
    fun resolveActiveStyle(
        sdrStyle: SubtitleStyleConfig,
        hdrStyle: SubtitleStyleConfig,
        isHdrContent: Boolean,
        isHdrDisplay: Boolean = true,
    ): SubtitleStyleConfig =
        if (sdrStyle.useSeparateHdrStyle && isHdrContent && isHdrDisplay) {
            hdrStyle
        } else {
            sdrStyle
        }

    /**
     * Converts all 13 Wholphin subtitle style fields into a Media3 [CaptionStyleCompat].
     */
    fun toCaptionStyleCompat(config: SubtitleStyleConfig): CaptionStyleCompat {
        val foreground = withOpacityPercent(config.fontColorRgb, config.fontOpacityPercent)
        val bgArgb = withOpacityPercent(config.backgroundColorRgb, config.backgroundOpacityPercent)
        val edgeArgb = withOpacityPercent(config.edgeColorRgb, 100)

        val (backgroundColor, windowColor) = when (config.backgroundStyle) {
            SubtitleBackgroundStyle.NONE -> Color.TRANSPARENT to Color.TRANSPARENT
            SubtitleBackgroundStyle.WRAP -> bgArgb to Color.TRANSPARENT
            SubtitleBackgroundStyle.BOXED -> Color.TRANSPARENT to bgArgb
        }

        val edgeType = when (config.edgeStyle) {
            SubtitleEdgeStyle.NONE -> CaptionStyleCompat.EDGE_TYPE_NONE
            SubtitleEdgeStyle.OUTLINE -> CaptionStyleCompat.EDGE_TYPE_OUTLINE
            SubtitleEdgeStyle.DROP_SHADOW -> CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW
        }

        val typefaceStyle = when {
            config.fontBold && config.fontItalic -> Typeface.BOLD_ITALIC
            config.fontBold -> Typeface.BOLD
            config.fontItalic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        val typeface = Typeface.create(Typeface.DEFAULT, typefaceStyle)

        return CaptionStyleCompat(
            foreground,
            backgroundColor,
            windowColor,
            edgeType,
            edgeArgb,
            typeface,
        )
    }

    /**
     * Converts Wholphin's `8..70 sp` (default `24 sp`) font size into Media3's fractional
     * subtitle text size (anchored to [SubtitleView.DEFAULT_TEXT_SIZE_FRACTION] = `0.0533f`).
     */
    fun toFractionalTextSize(fontSizeSp: Int): Float {
        val clamped = fontSizeSp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP)
        return SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * (clamped / DEFAULT_FONT_SIZE_SP.toFloat())
    }

    /**
     * Converts `0..100%` bottom margin (default `8%`) to Media3's `0.0..1.0` bottom padding fraction.
     */
    fun toBottomPaddingFraction(bottomMarginPercent: Int): Float =
        (bottomMarginPercent.coerceIn(0, 100) / 100f)

    /**
     * Returns `[0.1f..1.0f]` alpha for bitmap/image subtitles (PGS/VobSub).
     */
    fun toImageSubtitleAlpha(imageSubtitleOpacityPercent: Int): Float =
        (imageSubtitleOpacityPercent.coerceIn(10, 100) / 100f)

    /**
     * Applies [config] directly to a Media3 [SubtitleView], including Edge Case #7 custom outline
     * thickness override (safely guarded via reflection).
     */
    fun applyToSubtitleView(
        subtitleView: SubtitleView,
        config: SubtitleStyleConfig,
    ) {
        applyToSubtitleViewWithAss(subtitleView, config, assHandler = null)
    }

    /**
     * Internal overload attaching an active `libass` [AssHandler] alongside [config].
     */
    internal fun applyToSubtitleViewWithAss(
        subtitleView: SubtitleView,
        config: SubtitleStyleConfig,
        assHandler: AssHandler? = null,
    ) {
        subtitleView.setApplyEmbeddedStyles(false)
        subtitleView.setApplyEmbeddedFontSizes(false)
        subtitleView.setStyle(toCaptionStyleCompat(config))
        subtitleView.setFractionalTextSize(toFractionalTextSize(config.fontSizeSp))
        subtitleView.setBottomPaddingFraction(toBottomPaddingFraction(config.bottomMarginPercent))
        subtitleView.alpha = toImageSubtitleAlpha(config.imageSubtitleOpacityPercent)

        applyOutlineWidthOverride(subtitleView, config.edgeThicknessDp)

        if (assHandler != null) {
            runCatching {
                subtitleView.withAssSupport(assHandler)
            }.onFailure { err ->
                Timber.w(err, "Unable to attach AssHandler to SubtitleView")
            }
        }
    }

    /**
     * Generates libmpv subtitle styling properties matching Wholphin's `applyToMpv` parity
     * (Edge Case #7: scales font size and margin by `0.8x`).
     */
    fun toMpvSubtitleProperties(
        config: SubtitleStyleConfig,
        delayMs: Long = 0L,
    ): Map<String, String> = buildMap {
        val scaledFontSize = (config.fontSizeSp.coerceIn(MIN_FONT_SIZE_SP, MAX_FONT_SIZE_SP) * MPV_SCALE_FACTOR)
            .roundToInt()
            .coerceAtLeast(8)
        val scaledMarginY = (config.bottomMarginPercent.coerceIn(0, 100) * MPV_SCALE_FACTOR)
            .roundToInt()
            .coerceAtLeast(0)

        put("sub-font-size", scaledFontSize.toString())
        put("sub-color", toMpvArgbHex(config.fontColorRgb, config.fontOpacityPercent))
        put("sub-bold", if (config.fontBold) "yes" else "no")
        put("sub-italic", if (config.fontItalic) "yes" else "no")
        put("sub-margin-y", scaledMarginY.toString())
        put("sub-delay", "%.3f".format(delayMs / 1000.0))

        when (config.backgroundStyle) {
            SubtitleBackgroundStyle.NONE -> {
                put("sub-border-style", "outline-and-shadow")
                put("sub-back-color", "#00000000")
            }
            SubtitleBackgroundStyle.WRAP -> {
                put("sub-border-style", "opaque-box")
                put("sub-back-color", toMpvArgbHex(config.backgroundColorRgb, config.backgroundOpacityPercent))
            }
            SubtitleBackgroundStyle.BOXED -> {
                put("sub-border-style", "background-box")
                put("sub-back-color", toMpvArgbHex(config.backgroundColorRgb, config.backgroundOpacityPercent))
            }
        }

        when (config.edgeStyle) {
            SubtitleEdgeStyle.NONE -> {
                put("sub-outline-size", "0")
                put("sub-shadow-offset", "0")
            }
            SubtitleEdgeStyle.OUTLINE -> {
                put("sub-outline-size", "%.1f".format(config.edgeThicknessDp))
                put("sub-outline-color", toMpvArgbHex(config.edgeColorRgb, 100))
                put("sub-shadow-offset", "0")
            }
            SubtitleEdgeStyle.DROP_SHADOW -> {
                put("sub-outline-size", "0")
                put("sub-shadow-offset", "%.1f".format(config.edgeThicknessDp))
                put("sub-shadow-color", toMpvArgbHex(config.edgeColorRgb, 85))
            }
        }
    }

    /**
     * Creates an `ass-media` [AssHandler] when [AssPlaybackMode.LIBASS] is active,
     * selecting OpenGL overlay on API 29+ and Canvas overlay on API 26-28.
     */
    fun createAssHandlerIfEnabled(mode: AssPlaybackMode): AssHandler? {
        if (mode != AssPlaybackMode.LIBASS) return null
        return runCatching {
            val renderType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                AssRenderType.OVERLAY_OPEN_GL
            } else {
                AssRenderType.OVERLAY_CANVAS
            }
            AssHandler(renderType = renderType)
        }.onFailure { err ->
            Timber.w(err, "libass AssHandler initialization unavailable; falling back to Media3 built-in text renderer")
        }.getOrNull()
    }

    /**
     * Edge Case #7: Media3 `SubtitleView` hardcodes `CanvasSubtitleOutput`/`SubtitlePainter`
     * `outlineWidth` regardless of preferences. Applies custom dp width safely via reflection,
     * silently ignoring internal class/field renames in future Media3 versions.
     */
    private fun applyOutlineWidthOverride(subtitleView: SubtitleView, edgeThicknessDp: Float) {
        runCatching {
            val outlinePx = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                edgeThicknessDp.coerceIn(0.5f, 16f),
                subtitleView.resources.displayMetrics,
            )
            val outputField = SubtitleView::class.java.getDeclaredField("output").apply {
                isAccessible = true
            }
            val output = outputField.get(subtitleView) ?: return
            val paintersField = output.javaClass.getDeclaredField("painters").apply {
                isAccessible = true
            }
            val painters = paintersField.get(output) as? List<*> ?: return
            for (painter in painters) {
                if (painter == null) continue
                val widthField = painter.javaClass.getDeclaredField("outlineWidth").apply {
                    isAccessible = true
                }
                widthField.setFloat(painter, outlinePx)
            }
        }
    }

    companion object {
        private const val MIN_FONT_SIZE_SP = 8
        private const val MAX_FONT_SIZE_SP = 70
        private const val DEFAULT_FONT_SIZE_SP = 24
        private const val MPV_SCALE_FACTOR = 0.8f

        fun withOpacityPercent(rgb: Int, opacityPercent: Int): Int {
            val alpha = ((opacityPercent.coerceIn(0, 100) / 100f) * 255f).roundToInt().coerceIn(0, 255)
            return (alpha shl 24) or (rgb and 0x00FFFFFF)
        }

        fun toMpvArgbHex(rgb: Int, opacityPercent: Int): String {
            val argb = withOpacityPercent(rgb, opacityPercent)
            return String.format("#%08X", argb)
        }
    }
}
