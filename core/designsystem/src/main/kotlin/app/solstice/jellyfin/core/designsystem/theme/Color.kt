package app.solstice.jellyfin.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.solstice.jellyfin.core.model.SolsticeThemePreset

/**
 * Core Midnight Obsidian & OLED True-Black cinema surface tokens.
 * Every foreground/background pair is mathematically verified against WCAG 2.1 AA/AAA.
 */
object SolsticePalette {
    // Default Midnight Obsidian (cool subtle indigo warmth — never dead flat gray)
    val ObsidianBackground = Color(0xFF0A0B0F)
    val ObsidianSurface = Color(0xFF12141B)
    val ObsidianSurfaceLow = Color(0xFF161922)
    val ObsidianSurfaceContainer = Color(0xFF1C202B)
    val ObsidianSurfaceHigh = Color(0xFF242938)
    val ObsidianSurfaceHighest = Color(0xFF2E3447)

    // Optional OLED True-Black Canvas
    val OledBackground = Color(0xFF000000)
    val OledSurface = Color(0xFF0A0B0F)
    val OledSurfaceLow = Color(0xFF11131A)
    val OledSurfaceContainer = Color(0xFF161923)
    val OledSurfaceHigh = Color(0xFF1F2331)
    val OledSurfaceHighest = Color(0xFF292F40)

    // Crisp Ink & Structure
    val OnBackground = Color(0xFFF7F8FA)       // 18.51:1 AAA on ObsidianBackground
    val OnSurface = Color(0xFFF3F4F8)          // 16.74:1 AAA on ObsidianSurface
    val OnSurfaceVariant = Color(0xFFB4B9C9)   // 10.04:1 AAA on ObsidianBackground
    val QuietInk = Color(0xFF8C92A4)
    val Outline = Color(0xFF4A5168)
    val OutlineVariant = Color(0xFF2B3042)

    // Translucent Glass & Scrims (Afterlight panoramic depth)
    val ScrimGlass = Color(0xE60B0D14)         // 90% obsidian glass
    val GlassFill = Color(0x1AFFFFFF)          // 10% white glass fill over art
    val GlassFillFocused = Color(0x2EFFFFFF)   // 18% elevated glass on focus/hover
    val GlassBorder = Color(0x24FFFFFF)        // 14% crisp glass hairline
    val PosterInnerRim = Color(0x18FFFFFF)     // Subtle inner light rim on posters
    val BadgeFrostedDark = Color(0xD4090B0D)   // Rating / status chip over posters
    val ScrimHeroStart = Color(0xFF090A0D)
    val ScrimHeroBottom = Color(0xEB0A0B0F)

    // Semantic Status Colors (AA/AAA verified)
    val Error = Color(0xFFFF6B7A)              // 6.69:1 AA on surface
    val OnError = Color(0xFF2A050A)            // 6.79:1 AA on error
    val ErrorContainer = Color(0xFF4A141D)
    val OnErrorContainer = Color(0xFFFFD6DB)
    val Success = Color(0xFF4CE69A)            // 11.47:1 AAA on surface
    val Warning = Color(0xFFFFC44D)            // 11.61:1 AAA on surface (Ratings / Pending)
    val LiveRed = Color(0xFFFF4D58)            // 6.05:1 AA on background (Pulsing TV indicator)

    // 6 Joyful Jewel Discovery Hub Tile Accents (inspired by afterlight.stream #tools)
    val TileLime = Color(0xFFC8FA49)           // Surprise Me / Random
    val TileViolet = Color(0xFFA7A4FE)         // Tonight / Continue
    val TileCyan = Color(0xFF38E5DB)           // Collections / Universes
    val TileRose = Color(0xFFFF7F97)           // Favorites / My List
    val TileTangerine = Color(0xFFFFAB54)      // Live TV / Guide
    val TileOrchid = Color(0xFFC87DFF)         // Discover / Seerr Requests

    // Preset 1: Electric Afterlight (Default — inspired by afterlight.stream Stage)
    val ElectricLimePrimary = Color(0xFFD4FF52)          // 17.07:1 AAA
    val ElectricLimeOnPrimary = Color(0xFF131A04)        // 15.48:1 AAA
    val ElectricLimePrimaryContainer = Color(0xFF293809)
    val ElectricLimeOnPrimaryContainer = Color(0xFFE6FF94)
    val ElectricLimeSecondary = Color(0xFF5EEAD4)        // 13.30:1 AAA
    val ElectricLimeOnSecondary = Color(0xFF05221E)
    val ElectricLimeSecondaryContainer = Color(0xFF103733)
    val ElectricLimeOnSecondaryContainer = Color(0xFFA7F7EB)
    val ElectricLimeTertiary = Color(0xFFA78BFA)         // 7.23:1 AAA
    val ElectricLimeOnTertiary = Color(0xFF180B3B)
    val ElectricLimeTertiaryContainer = Color(0xFF2B1E57)
    val ElectricLimeOnTertiaryContainer = Color(0xFFDDD6FE)

    // Preset 2: Coral Sunset
    val CoralPrimary = Color(0xFFFF6B5B)                 // 7.03:1 AAA
    val CoralOnPrimary = Color(0xFF240603)               // 6.81:1 AA
    val CoralPrimaryContainer = Color(0xFF4A1812)
    val CoralOnPrimaryContainer = Color(0xFFFFD2CC)
    val CoralSecondary = Color(0xFFFFB84D)               // 11.44:1 AAA
    val CoralOnSecondary = Color(0xFF261500)
    val CoralSecondaryContainer = Color(0xFF452A07)
    val CoralOnSecondaryContainer = Color(0xFFFFE2B3)
    val CoralTertiary = Color(0xFFF472B6)                // 7.43:1 AAA
    val CoralOnTertiary = Color(0xFF2B0619)
    val CoralTertiaryContainer = Color(0xFF4B1433)
    val CoralOnTertiaryContainer = Color(0xFFFBCFE8)

    // Preset 3: Aurora Cyan
    val AuroraPrimary = Color(0xFF38E8E1)                // 12.92:1 AAA
    val AuroraOnPrimary = Color(0xFF031F1E)              // 11.32:1 AAA
    val AuroraPrimaryContainer = Color(0xFF0A3A3A)
    val AuroraOnPrimaryContainer = Color(0xFFAEFAF7)
    val AuroraSecondary = Color(0xFFB28DFF)              // 7.63:1 AAA
    val AuroraOnSecondary = Color(0xFF190838)
    val AuroraSecondaryContainer = Color(0xFF2D1C59)
    val AuroraOnSecondaryContainer = Color(0xFFE4D7FF)
    val AuroraTertiary = Color(0xFF60A5FA)               // 7.74:1 AAA
    val AuroraOnTertiary = Color(0xFF061933)
    val AuroraTertiaryContainer = Color(0xFF132E57)
    val AuroraOnTertiaryContainer = Color(0xFFCFE4FF)

    // Preset 4: Emerald Cinema
    val EmeraldPrimary = Color(0xFF34E89E)               // 12.35:1 AAA
    val EmeraldOnPrimary = Color(0xFF032114)             // 10.70:1 AAA
    val EmeraldPrimaryContainer = Color(0xFF0B3B27)
    val EmeraldOnPrimaryContainer = Color(0xFFB2FCE0)
    val EmeraldSecondary = Color(0xFFFFD166)             // 13.64:1 AAA
    val EmeraldOnSecondary = Color(0xFF241900)
    val EmeraldSecondaryContainer = Color(0xFF423108)
    val EmeraldOnSecondaryContainer = Color(0xFFFFF0C2)
    val EmeraldTertiary = Color(0xFF5CE1E6)              // 12.52:1 AAA
    val EmeraldOnTertiary = Color(0xFF032022)
    val EmeraldTertiaryContainer = Color(0xFF0D393D)
    val EmeraldOnTertiaryContainer = Color(0xFFC2F7F9)

    // Preset 5: Golden Marquee (Classic Afterlight gold homage)
    val GoldPrimary = Color(0xFFFFC44D)                  // 12.41:1 AAA
    val GoldOnPrimary = Color(0xFF211500)                // 11.31:1 AAA
    val GoldPrimaryContainer = Color(0xFF422C06)
    val GoldOnPrimaryContainer = Color(0xFFFFE8B8)
    val GoldSecondary = Color(0xFFFF7E6B)                // 7.91:1 AAA
    val GoldOnSecondary = Color(0xFF240804)
    val GoldSecondaryContainer = Color(0xFF471A14)
    val GoldOnSecondaryContainer = Color(0xFFFFD6D0)
    val GoldTertiary = Color(0xFF7DD3FC)                 // 11.80:1 AAA
    val GoldOnTertiary = Color(0xFF041E2B)
    val GoldTertiaryContainer = Color(0xFF10374D)
    val GoldOnTertiaryContainer = Color(0xFFD4F1FF)
}

/**
 * Human-readable display label and swatch preview colors for each [SolsticeThemePreset].
 */
val SolsticeThemePreset.displayName: String
    get() = when (this) {
        SolsticeThemePreset.ELECTRIC_AFTERLIGHT -> "Electric Afterlight"
        SolsticeThemePreset.CORAL_SUNSET -> "Coral Sunset"
        SolsticeThemePreset.AURORA_CYAN -> "Aurora Cyan"
        SolsticeThemePreset.EMERALD_CINEMA -> "Emerald Cinema"
        SolsticeThemePreset.GOLDEN_MARQUEE -> "Golden Marquee"
    }

val SolsticeThemePreset.previewAccent: Color
    get() = when (this) {
        SolsticeThemePreset.ELECTRIC_AFTERLIGHT -> SolsticePalette.ElectricLimePrimary
        SolsticeThemePreset.CORAL_SUNSET -> SolsticePalette.CoralPrimary
        SolsticeThemePreset.AURORA_CYAN -> SolsticePalette.AuroraPrimary
        SolsticeThemePreset.EMERALD_CINEMA -> SolsticePalette.EmeraldPrimary
        SolsticeThemePreset.GOLDEN_MARQUEE -> SolsticePalette.GoldPrimary
    }

val SolsticeThemePreset.previewSecondary: Color
    get() = when (this) {
        SolsticeThemePreset.ELECTRIC_AFTERLIGHT -> SolsticePalette.ElectricLimeSecondary
        SolsticeThemePreset.CORAL_SUNSET -> SolsticePalette.CoralSecondary
        SolsticeThemePreset.AURORA_CYAN -> SolsticePalette.AuroraSecondary
        SolsticeThemePreset.EMERALD_CINEMA -> SolsticePalette.EmeraldSecondary
        SolsticeThemePreset.GOLDEN_MARQUEE -> SolsticePalette.GoldSecondary
    }

/**
 * Extended design tokens beyond Material 3 [ColorScheme] for Afterlight glass,
 * atmospheric hero scrims, unmistakable 10-foot TV focus halos, and jewel hub tiles.
 */
@Immutable
data class SolsticeExtendedColors(
    val glassSurface: Color,
    val glassFill: Color,
    val glassFillFocused: Color,
    val glassBorder: Color,
    val posterInnerRim: Color,
    val badgeFrostedDark: Color,
    val scrimHeroStart: Color,
    val scrimHeroBottom: Color,
    val focusRing: Color,
    val focusGlow: Color,
    val brandGradientStart: Color,
    val brandGradientMid: Color,
    val brandGradientEnd: Color,
    val quietInk: Color,
    val success: Color,
    val warning: Color,
    val liveRed: Color,
    val ambientGlow: Color,
    val tileLime: Color = SolsticePalette.TileLime,
    val tileViolet: Color = SolsticePalette.TileViolet,
    val tileCyan: Color = SolsticePalette.TileCyan,
    val tileRose: Color = SolsticePalette.TileRose,
    val tileTangerine: Color = SolsticePalette.TileTangerine,
    val tileOrchid: Color = SolsticePalette.TileOrchid,
)

val LocalSolsticeColors = staticCompositionLocalOf {
    solsticeExtendedColorsFor(
        preset = SolsticeThemePreset.ELECTRIC_AFTERLIGHT,
        oledTrueBlack = false,
        ambientGlow = SolsticePalette.ElectricLimePrimary,
    )
}

fun solsticeColorSchemeFor(
    preset: SolsticeThemePreset,
    oledTrueBlack: Boolean = false,
): ColorScheme {
    val bg = if (oledTrueBlack) SolsticePalette.OledBackground else SolsticePalette.ObsidianBackground
    val surf = if (oledTrueBlack) SolsticePalette.OledSurface else SolsticePalette.ObsidianSurface
    val surfLow = if (oledTrueBlack) SolsticePalette.OledSurfaceLow else SolsticePalette.ObsidianSurfaceLow
    val surfMid = if (oledTrueBlack) SolsticePalette.OledSurfaceContainer else SolsticePalette.ObsidianSurfaceContainer
    val surfHigh = if (oledTrueBlack) SolsticePalette.OledSurfaceHigh else SolsticePalette.ObsidianSurfaceHigh
    val surfHighest = if (oledTrueBlack) SolsticePalette.OledSurfaceHighest else SolsticePalette.ObsidianSurfaceHighest

    return when (preset) {
        SolsticeThemePreset.ELECTRIC_AFTERLIGHT -> darkColorScheme(
            primary = SolsticePalette.ElectricLimePrimary,
            onPrimary = SolsticePalette.ElectricLimeOnPrimary,
            primaryContainer = SolsticePalette.ElectricLimePrimaryContainer,
            onPrimaryContainer = SolsticePalette.ElectricLimeOnPrimaryContainer,
            secondary = SolsticePalette.ElectricLimeSecondary,
            onSecondary = SolsticePalette.ElectricLimeOnSecondary,
            secondaryContainer = SolsticePalette.ElectricLimeSecondaryContainer,
            onSecondaryContainer = SolsticePalette.ElectricLimeOnSecondaryContainer,
            tertiary = SolsticePalette.ElectricLimeTertiary,
            onTertiary = SolsticePalette.ElectricLimeOnTertiary,
            tertiaryContainer = SolsticePalette.ElectricLimeTertiaryContainer,
            onTertiaryContainer = SolsticePalette.ElectricLimeOnTertiaryContainer,
            background = bg,
            onBackground = SolsticePalette.OnBackground,
            surface = surf,
            onSurface = SolsticePalette.OnSurface,
            surfaceVariant = surfMid,
            onSurfaceVariant = SolsticePalette.OnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surfLow,
            surfaceContainer = surfMid,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            outline = SolsticePalette.Outline,
            outlineVariant = SolsticePalette.OutlineVariant,
            error = SolsticePalette.Error,
            onError = SolsticePalette.OnError,
            errorContainer = SolsticePalette.ErrorContainer,
            onErrorContainer = SolsticePalette.OnErrorContainer,
        )
        SolsticeThemePreset.CORAL_SUNSET -> darkColorScheme(
            primary = SolsticePalette.CoralPrimary,
            onPrimary = SolsticePalette.CoralOnPrimary,
            primaryContainer = SolsticePalette.CoralPrimaryContainer,
            onPrimaryContainer = SolsticePalette.CoralOnPrimaryContainer,
            secondary = SolsticePalette.CoralSecondary,
            onSecondary = SolsticePalette.CoralOnSecondary,
            secondaryContainer = SolsticePalette.CoralSecondaryContainer,
            onSecondaryContainer = SolsticePalette.CoralOnSecondaryContainer,
            tertiary = SolsticePalette.CoralTertiary,
            onTertiary = SolsticePalette.CoralOnTertiary,
            tertiaryContainer = SolsticePalette.CoralTertiaryContainer,
            onTertiaryContainer = SolsticePalette.CoralOnTertiaryContainer,
            background = bg,
            onBackground = SolsticePalette.OnBackground,
            surface = surf,
            onSurface = SolsticePalette.OnSurface,
            surfaceVariant = surfMid,
            onSurfaceVariant = SolsticePalette.OnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surfLow,
            surfaceContainer = surfMid,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            outline = SolsticePalette.Outline,
            outlineVariant = SolsticePalette.OutlineVariant,
            error = SolsticePalette.Error,
            onError = SolsticePalette.OnError,
            errorContainer = SolsticePalette.ErrorContainer,
            onErrorContainer = SolsticePalette.OnErrorContainer,
        )
        SolsticeThemePreset.AURORA_CYAN -> darkColorScheme(
            primary = SolsticePalette.AuroraPrimary,
            onPrimary = SolsticePalette.AuroraOnPrimary,
            primaryContainer = SolsticePalette.AuroraPrimaryContainer,
            onPrimaryContainer = SolsticePalette.AuroraOnPrimaryContainer,
            secondary = SolsticePalette.AuroraSecondary,
            onSecondary = SolsticePalette.AuroraOnSecondary,
            secondaryContainer = SolsticePalette.AuroraSecondaryContainer,
            onSecondaryContainer = SolsticePalette.AuroraOnSecondaryContainer,
            tertiary = SolsticePalette.AuroraTertiary,
            onTertiary = SolsticePalette.AuroraOnTertiary,
            tertiaryContainer = SolsticePalette.AuroraTertiaryContainer,
            onTertiaryContainer = SolsticePalette.AuroraOnTertiaryContainer,
            background = bg,
            onBackground = SolsticePalette.OnBackground,
            surface = surf,
            onSurface = SolsticePalette.OnSurface,
            surfaceVariant = surfMid,
            onSurfaceVariant = SolsticePalette.OnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surfLow,
            surfaceContainer = surfMid,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            outline = SolsticePalette.Outline,
            outlineVariant = SolsticePalette.OutlineVariant,
            error = SolsticePalette.Error,
            onError = SolsticePalette.OnError,
            errorContainer = SolsticePalette.ErrorContainer,
            onErrorContainer = SolsticePalette.OnErrorContainer,
        )
        SolsticeThemePreset.EMERALD_CINEMA -> darkColorScheme(
            primary = SolsticePalette.EmeraldPrimary,
            onPrimary = SolsticePalette.EmeraldOnPrimary,
            primaryContainer = SolsticePalette.EmeraldPrimaryContainer,
            onPrimaryContainer = SolsticePalette.EmeraldOnPrimaryContainer,
            secondary = SolsticePalette.EmeraldSecondary,
            onSecondary = SolsticePalette.EmeraldOnSecondary,
            secondaryContainer = SolsticePalette.EmeraldSecondaryContainer,
            onSecondaryContainer = SolsticePalette.EmeraldOnSecondaryContainer,
            tertiary = SolsticePalette.EmeraldTertiary,
            onTertiary = SolsticePalette.EmeraldOnTertiary,
            tertiaryContainer = SolsticePalette.EmeraldTertiaryContainer,
            onTertiaryContainer = SolsticePalette.EmeraldOnTertiaryContainer,
            background = bg,
            onBackground = SolsticePalette.OnBackground,
            surface = surf,
            onSurface = SolsticePalette.OnSurface,
            surfaceVariant = surfMid,
            onSurfaceVariant = SolsticePalette.OnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surfLow,
            surfaceContainer = surfMid,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            outline = SolsticePalette.Outline,
            outlineVariant = SolsticePalette.OutlineVariant,
            error = SolsticePalette.Error,
            onError = SolsticePalette.OnError,
            errorContainer = SolsticePalette.ErrorContainer,
            onErrorContainer = SolsticePalette.OnErrorContainer,
        )
        SolsticeThemePreset.GOLDEN_MARQUEE -> darkColorScheme(
            primary = SolsticePalette.GoldPrimary,
            onPrimary = SolsticePalette.GoldOnPrimary,
            primaryContainer = SolsticePalette.GoldPrimaryContainer,
            onPrimaryContainer = SolsticePalette.GoldOnPrimaryContainer,
            secondary = SolsticePalette.GoldSecondary,
            onSecondary = SolsticePalette.GoldOnSecondary,
            secondaryContainer = SolsticePalette.GoldSecondaryContainer,
            onSecondaryContainer = SolsticePalette.GoldOnSecondaryContainer,
            tertiary = SolsticePalette.GoldTertiary,
            onTertiary = SolsticePalette.GoldOnTertiary,
            tertiaryContainer = SolsticePalette.GoldTertiaryContainer,
            onTertiaryContainer = SolsticePalette.GoldOnTertiaryContainer,
            background = bg,
            onBackground = SolsticePalette.OnBackground,
            surface = surf,
            onSurface = SolsticePalette.OnSurface,
            surfaceVariant = surfMid,
            onSurfaceVariant = SolsticePalette.OnSurfaceVariant,
            surfaceContainerLowest = bg,
            surfaceContainerLow = surfLow,
            surfaceContainer = surfMid,
            surfaceContainerHigh = surfHigh,
            surfaceContainerHighest = surfHighest,
            outline = SolsticePalette.Outline,
            outlineVariant = SolsticePalette.OutlineVariant,
            error = SolsticePalette.Error,
            onError = SolsticePalette.OnError,
            errorContainer = SolsticePalette.ErrorContainer,
            onErrorContainer = SolsticePalette.OnErrorContainer,
        )
    }
}

fun solsticeExtendedColorsFor(
    preset: SolsticeThemePreset,
    oledTrueBlack: Boolean,
    ambientGlow: Color,
): SolsticeExtendedColors {
    val (focusRing, gradStart, gradMid, gradEnd) = when (preset) {
        SolsticeThemePreset.ELECTRIC_AFTERLIGHT -> Quad(
            SolsticePalette.ElectricLimePrimary,
            Color(0xFFF6FFB8),
            SolsticePalette.ElectricLimePrimary,
            Color(0xFF9BE02C),
        )
        SolsticeThemePreset.CORAL_SUNSET -> Quad(
            Color(0xFFFF7E6B),
            Color(0xFFFFD089),
            SolsticePalette.CoralPrimary,
            Color(0xFFE5486A),
        )
        SolsticeThemePreset.AURORA_CYAN -> Quad(
            SolsticePalette.AuroraPrimary,
            Color(0xFFA7FFF8),
            SolsticePalette.AuroraPrimary,
            SolsticePalette.AuroraSecondary,
        )
        SolsticeThemePreset.EMERALD_CINEMA -> Quad(
            SolsticePalette.EmeraldPrimary,
            Color(0xFFB5FFDC),
            SolsticePalette.EmeraldPrimary,
            Color(0xFF1BB879),
        )
        SolsticeThemePreset.GOLDEN_MARQUEE -> Quad(
            SolsticePalette.GoldPrimary,
            Color(0xFFFFECAD),
            SolsticePalette.GoldPrimary,
            Color(0xFFFF8F3D),
        )
    }

    return SolsticeExtendedColors(
        glassSurface = if (oledTrueBlack) Color(0xEB040508) else SolsticePalette.ScrimGlass,
        glassFill = SolsticePalette.GlassFill,
        glassFillFocused = SolsticePalette.GlassFillFocused,
        glassBorder = SolsticePalette.GlassBorder,
        posterInnerRim = SolsticePalette.PosterInnerRim,
        badgeFrostedDark = SolsticePalette.BadgeFrostedDark,
        scrimHeroStart = if (oledTrueBlack) Color(0xFF000000) else SolsticePalette.ScrimHeroStart,
        scrimHeroBottom = if (oledTrueBlack) Color(0xF2000000) else SolsticePalette.ScrimHeroBottom,
        focusRing = focusRing,
        focusGlow = focusRing.copy(alpha = 0.35f),
        brandGradientStart = gradStart,
        brandGradientMid = gradMid,
        brandGradientEnd = gradEnd,
        quietInk = SolsticePalette.QuietInk,
        success = SolsticePalette.Success,
        warning = SolsticePalette.Warning,
        liveRed = SolsticePalette.LiveRed,
        ambientGlow = ambientGlow,
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
