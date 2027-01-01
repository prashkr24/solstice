package app.solstice.jellyfin.core.designsystem

import androidx.compose.ui.graphics.Color
import app.solstice.jellyfin.core.designsystem.motion.AmbientGlowExtractor
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.solsticeColorSchemeFor
import app.solstice.jellyfin.core.model.SolsticeThemePreset
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class SolsticeColorContrastTest {

    private fun relativeLuminance(color: Color): Double {
        fun channel(c: Float): Double =
            if (c <= 0.03928f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val l1 = relativeLuminance(a)
        val l2 = relativeLuminance(b)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun allThemePresetsMeetWcagAaOrBetter() {
        for (preset in SolsticeThemePreset.entries) {
            for (oled in listOf(false, true)) {
                val scheme = solsticeColorSchemeFor(preset = preset, oledTrueBlack = oled)

                val onBg = contrastRatio(scheme.onBackground, scheme.background)
                assertTrue("$preset onBackground contrast ($onBg) < 7.0", onBg >= 7.0)

                val onSurf = contrastRatio(scheme.onSurface, scheme.surfaceContainer)
                assertTrue("$preset onSurface contrast ($onSurf) < 7.0", onSurf >= 7.0)

                val primaryOnBg = contrastRatio(scheme.primary, scheme.background)
                assertTrue("$preset primary on bg ($primaryOnBg) < 4.5", primaryOnBg >= 4.5)

                val onPrimary = contrastRatio(scheme.onPrimary, scheme.primary)
                assertTrue("$preset onPrimary ($onPrimary) < 4.5", onPrimary >= 4.5)

                val onPrimaryContainer = contrastRatio(scheme.onPrimaryContainer, scheme.primaryContainer)
                assertTrue("$preset onPrimaryContainer ($onPrimaryContainer) < 7.0", onPrimaryContainer >= 7.0)

                val onSecondary = contrastRatio(scheme.onSecondary, scheme.secondary)
                assertTrue("$preset onSecondary ($onSecondary) < 4.5", onSecondary >= 4.5)
            }
        }
    }

    @Test
    fun semanticStatusTokensMeetWcagContrast() {
        assertTrue(contrastRatio(SolsticePalette.Error, SolsticePalette.ObsidianSurface) >= 4.5)
        assertTrue(contrastRatio(SolsticePalette.OnError, SolsticePalette.Error) >= 4.5)
        assertTrue(contrastRatio(SolsticePalette.Success, SolsticePalette.ObsidianSurface) >= 7.0)
        assertTrue(contrastRatio(SolsticePalette.Warning, SolsticePalette.ObsidianSurface) >= 7.0)
        assertTrue(contrastRatio(SolsticePalette.LiveRed, SolsticePalette.ObsidianBackground) >= 4.5)
    }

    @Test
    fun ambientGlowClampingKeepsVibrantSweetSpot() {
        val muddyGray = Color(0xFF444444)
        val clamped = AmbientGlowExtractor.clampAmbientColor(muddyGray)
        assertTrue("Clamped color should not be transparent", clamped.alpha == 1f)
        // Result must remain strictly visible on dark obsidian without blowing out to pure white
        val ratio = contrastRatio(clamped, SolsticePalette.ObsidianBackground)
        assertTrue("Clamped glow luminance ratio ($ratio) should be well balanced", ratio in 2.0..15.0)
    }
}
