package app.solstice.jellyfin.core.designsystem.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.model.AppearancePreferences
import app.solstice.jellyfin.core.model.SolsticeThemePreset

@Immutable
data class SolsticeSpacing(
    val screenHorizontal: Dp = 16.dp,
    val screenVertical: Dp = 12.dp,
    val rowGap: Dp = 24.dp,
    val cardGap: Dp = 12.dp,
    val sectionHeaderBottom: Dp = 12.dp,
    val posterRadius: Dp = 12.dp,
    val backdropRadius: Dp = 12.dp,
    val pillRadius: Dp = 28.dp,
    val tileRadius: Dp = 14.dp,
    val dialogRadius: Dp = 22.dp,
) {
    companion object {
        val Tv = SolsticeSpacing(
            screenHorizontal = 48.dp,
            screenVertical = 27.dp,
            rowGap = 28.dp,
            cardGap = 16.dp,
            sectionHeaderBottom = 14.dp,
            posterRadius = 15.dp,
            backdropRadius = 14.dp,
            pillRadius = 28.dp,
            tileRadius = 16.dp,
            dialogRadius = 22.dp,
        )

        val Mobile = SolsticeSpacing(
            screenHorizontal = 16.dp,
            screenVertical = 12.dp,
            rowGap = 24.dp,
            cardGap = 12.dp,
            sectionHeaderBottom = 12.dp,
            posterRadius = 13.dp,
            backdropRadius = 12.dp,
            pillRadius = 28.dp,
            tileRadius = 14.dp,
            dialogRadius = 24.dp,
        )
    }
}

val LocalSolsticeSpacing = staticCompositionLocalOf { SolsticeSpacing.Mobile }

val SolsticeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(15.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

/**
 * Root Solstice Material 3 + Extended Afterlight Design System theme.
 *
 * Smoothly animates dynamic backdrop [ambientGlowColor] shifts over 650ms (unless [reducedMotion]
 * is enabled) and selects either 10-foot TV typography/spacing or arm's-length Mobile tokens.
 */
@Composable
fun SolsticeTheme(
    themePreset: SolsticeThemePreset = SolsticeThemePreset.ELECTRIC_AFTERLIGHT,
    oledTrueBlack: Boolean = false,
    ambientGlowColor: Color? = null,
    isTv: Boolean = LocalAdaptiveLayoutInfo.current.isTv,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = solsticeColorSchemeFor(
        preset = themePreset,
        oledTrueBlack = oledTrueBlack,
    )
    val targetAmbient = ambientGlowColor ?: colorScheme.primary
    val animatedAmbient by animateColorAsState(
        targetValue = targetAmbient,
        animationSpec = if (reducedMotion) {
            tween(durationMillis = 0)
        } else {
            tween(
                durationMillis = SolsticeMotion.AmbientFadeMs,
                easing = SolsticeMotion.StandardEasing,
            )
        },
        label = "SolsticeAmbientGlow",
    )

    val extendedColors = solsticeExtendedColorsFor(
        preset = themePreset,
        oledTrueBlack = oledTrueBlack,
        ambientGlow = animatedAmbient,
    )
    val typography = if (isTv) SolsticeTvTypography else SolsticeMobileTypography
    val spacing = if (isTv) SolsticeSpacing.Tv else SolsticeSpacing.Mobile

    CompositionLocalProvider(
        LocalSolsticeColors provides extendedColors,
        LocalSolsticeSpacing provides spacing,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SolsticeShapes,
            content = content,
        )
    }
}

/**
 * Convenience overload driven directly by [AppearancePreferences] from `:core:model`.
 */
@Composable
fun SolsticeTheme(
    appearance: AppearancePreferences,
    ambientGlowColor: Color? = null,
    isTv: Boolean = LocalAdaptiveLayoutInfo.current.isTv,
    content: @Composable () -> Unit,
) {
    SolsticeTheme(
        themePreset = appearance.themePreset,
        oledTrueBlack = appearance.oledTrueBlack,
        ambientGlowColor = if (appearance.ambientBackdropGlow) ambientGlowColor else null,
        isTv = isTv,
        reducedMotion = appearance.reducedMotion,
        content = content,
    )
}

/**
 * Ergonomic design-token accessor mirroring [MaterialTheme].
 */
object SolsticeTheme {
    val colorScheme: ColorScheme
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.colorScheme

    val extended: SolsticeExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSolsticeColors.current

    val typography: Typography
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography

    val spacing: SolsticeSpacing
        @Composable
        @ReadOnlyComposable
        get() = LocalSolsticeSpacing.current

    val shapes: Shapes
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.shapes
}
