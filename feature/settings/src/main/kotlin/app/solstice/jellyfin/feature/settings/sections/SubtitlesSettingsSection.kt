package app.solstice.jellyfin.feature.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.ManropeFontFamily
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.SubtitleBackgroundStyle
import app.solstice.jellyfin.core.model.SubtitleEdgeStyle
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.feature.settings.SettingsCatalogConstants
import app.solstice.jellyfin.feature.settings.SettingsUiState
import app.solstice.jellyfin.feature.settings.SubtitleColorSwatch
import app.solstice.jellyfin.feature.settings.components.SettingsChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsGroupCard
import app.solstice.jellyfin.feature.settings.components.SettingsStepperRow
import app.solstice.jellyfin.feature.settings.components.SettingsToggleRow

@Composable
fun SubtitlesSettingsSection(
    state: SettingsUiState,
    initialHdrTab: Boolean,
    onToggleSeparateHdr: (Boolean) -> Unit,
    onUpdateSubtitleStyle: (isHdr: Boolean, (SubtitleStyleConfig) -> SubtitleStyleConfig) -> Unit,
    onResetSubtitleStyle: (isHdr: Boolean) -> Unit,
    onUpdateExoOverrides: ((ExoPlayerOverrides) -> ExoPlayerOverrides) -> Unit,
    modifier: Modifier = Modifier,
) {
    val separateHdrEnabled = state.preferences.subtitleStyle.useSeparateHdrStyle ||
        state.preferences.hdrSubtitleStyle.useSeparateHdrStyle
    var editingHdr by remember(initialHdrTab, separateHdrEnabled) {
        mutableStateOf(initialHdrTab && separateHdrEnabled)
    }
    val activeIsHdr = editingHdr && separateHdrEnabled
    val style = if (activeIsHdr) state.preferences.hdrSubtitleStyle else state.preferences.subtitleStyle
    val exo = state.preferences.playback.exoPlayerOverrides

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Live Cinema Subtitle Preview + SDR/HDR Mode Selector
        SettingsGroupCard(
            eyebrow = if (activeIsHdr) "HDR SUBTITLE PREVIEW" else "LIVE CINEMA PREVIEW",
            title = "Subtitle Styler & HDR Profile",
            subtitle = "All 13 style options apply identically to ExoPlayer and libmpv. Enable a dimmer HDR profile to prevent bright white glare on HDR10/Dolby Vision TVs.",
            accentColor = SolsticePalette.TileRose,
        ) {
            SettingsToggleRow(
                title = "Use Separate Subtitle Style for HDR",
                subtitle = "Automatically switches to your HDR subtitle profile during HDR10, HLG, HDR10+, and Dolby Vision playback.",
                icon = Icons.Rounded.HdrOn,
                checked = separateHdrEnabled,
                onCheckedChange = { enabled ->
                    onToggleSeparateHdr(enabled)
                    if (!enabled) editingHdr = false
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticeFilterChip(
                    label = "SDR Standard Style",
                    selected = !activeIsHdr,
                    onClick = { editingHdr = false },
                )
                SolsticeFilterChip(
                    label = if (separateHdrEnabled) "HDR Subtitle Style" else "HDR Style (Enable Above)",
                    selected = activeIsHdr,
                    onClick = {
                        if (!separateHdrEnabled) {
                            onToggleSeparateHdr(true)
                        }
                        editingHdr = true
                    },
                )
            }

            // Live Cinematic Preview Box
            LiveSubtitlePreviewBox(
                style = style,
                isHdrMode = activeIsHdr,
            )
        }

        // 2. Typography & Text Appearance (Options 1–5)
        SettingsGroupCard(
            eyebrow = if (activeIsHdr) "HDR TYPOGRAPHY" else "SDR TYPOGRAPHY",
            title = "Text Size, Weight & Color",
            accentColor = SolsticePalette.TileRose,
        ) {
            SettingsStepperRow(
                title = "1. Font Size",
                subtitle = "Base subtitle text size (8–70 sp).",
                valueLabel = "${style.fontSizeSp} sp",
                progressFraction = (style.fontSizeSp - 8f) / 62f,
                canDecrease = style.fontSizeSp > 8,
                canIncrease = style.fontSizeSp < 70,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) { it.copy(fontSizeSp = (it.fontSizeSp - 2).coerceAtLeast(8)) }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) { it.copy(fontSizeSp = (it.fontSizeSp + 2).coerceAtMost(70)) }
                },
            )

            SubtitleColorPickerRow(
                title = "2. Text Color",
                selectedRgb = style.fontColorRgb,
                onSelectRgb = { rgb ->
                    onUpdateSubtitleStyle(activeIsHdr) { it.copy(fontColorRgb = rgb) }
                },
            )

            SettingsToggleRow(
                title = "3. Bold Font",
                icon = Icons.Rounded.FormatBold,
                checked = style.fontBold,
                onCheckedChange = { bold -> onUpdateSubtitleStyle(activeIsHdr) { it.copy(fontBold = bold) } },
            )

            SettingsToggleRow(
                title = "4. Italic Font",
                icon = Icons.Rounded.FormatItalic,
                checked = style.fontItalic,
                onCheckedChange = { italic -> onUpdateSubtitleStyle(activeIsHdr) { it.copy(fontItalic = italic) } },
            )

            SettingsStepperRow(
                title = "5. Font Opacity",
                subtitle = "Lower to 60–80% in HDR mode for softer luminance.",
                valueLabel = "${style.fontOpacityPercent}%",
                progressFraction = (style.fontOpacityPercent - 10f) / 90f,
                canDecrease = style.fontOpacityPercent > 10,
                canIncrease = style.fontOpacityPercent < 100,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(fontOpacityPercent = (it.fontOpacityPercent - 10).coerceAtLeast(10))
                    }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(fontOpacityPercent = (it.fontOpacityPercent + 10).coerceAtMost(100))
                    }
                },
            )
        }

        // 3. Edge Outline / Drop Shadow (Options 6–8)
        SettingsGroupCard(
            eyebrow = "EDGE & LEGIBILITY",
            title = "Outline & Drop Shadow",
            accentColor = SolsticePalette.TileRose,
        ) {
            SettingsChoiceChipsRow(
                title = "6. Edge Style",
                options = SubtitleEdgeStyle.entries,
                selectedOption = style.edgeStyle,
                optionLabel = { edge ->
                    when (edge) {
                        SubtitleEdgeStyle.NONE -> "None"
                        SubtitleEdgeStyle.OUTLINE -> "Outline"
                        SubtitleEdgeStyle.DROP_SHADOW -> "Drop Shadow"
                    }
                },
                onSelect = { edge -> onUpdateSubtitleStyle(activeIsHdr) { it.copy(edgeStyle = edge) } },
            )

            SubtitleColorPickerRow(
                title = "7. Edge Color",
                selectedRgb = style.edgeColorRgb,
                onSelectRgb = { rgb ->
                    onUpdateSubtitleStyle(activeIsHdr) { it.copy(edgeColorRgb = rgb) }
                },
            )

            SettingsStepperRow(
                title = "8. Edge Thickness",
                subtitle = "Outline stroke or shadow radius (0.5 dp – 16.0 dp).",
                valueLabel = String.format(java.util.Locale.US, "%.1f dp", style.edgeThicknessDp),
                progressFraction = (style.edgeThicknessHalfDp - 1f) / 31f,
                canDecrease = style.edgeThicknessHalfDp > 1,
                canIncrease = style.edgeThicknessHalfDp < 32,
                enabled = style.edgeStyle != SubtitleEdgeStyle.NONE,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(edgeThicknessHalfDp = (it.edgeThicknessHalfDp - 1).coerceAtLeast(1))
                    }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(edgeThicknessHalfDp = (it.edgeThicknessHalfDp + 1).coerceAtMost(32))
                    }
                },
            )
        }

        // 4. Background Box, Vertical Margin & Image Subtitles (Options 9–13)
        SettingsGroupCard(
            eyebrow = "BACKGROUND & POSITION",
            title = "Caption Box, Margin & Image Subtitles",
            accentColor = SolsticePalette.TileRose,
        ) {
            SettingsChoiceChipsRow(
                title = "9. Background Style",
                options = SubtitleBackgroundStyle.entries,
                selectedOption = style.backgroundStyle,
                optionLabel = { bg ->
                    when (bg) {
                        SubtitleBackgroundStyle.NONE -> "None"
                        SubtitleBackgroundStyle.WRAP -> "Wrap Text"
                        SubtitleBackgroundStyle.BOXED -> "Full Boxed Bar"
                    }
                },
                onSelect = { bg -> onUpdateSubtitleStyle(activeIsHdr) { it.copy(backgroundStyle = bg) } },
            )

            SubtitleColorPickerRow(
                title = "10. Background Color",
                selectedRgb = style.backgroundColorRgb,
                onSelectRgb = { rgb ->
                    onUpdateSubtitleStyle(activeIsHdr) { it.copy(backgroundColorRgb = rgb) }
                },
            )

            SettingsStepperRow(
                title = "11. Background Opacity",
                valueLabel = "${style.backgroundOpacityPercent}%",
                progressFraction = (style.backgroundOpacityPercent - 10f) / 90f,
                canDecrease = style.backgroundOpacityPercent > 10,
                canIncrease = style.backgroundOpacityPercent < 100,
                enabled = style.backgroundStyle != SubtitleBackgroundStyle.NONE,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(backgroundOpacityPercent = (it.backgroundOpacityPercent - 10).coerceAtLeast(10))
                    }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(backgroundOpacityPercent = (it.backgroundOpacityPercent + 10).coerceAtMost(100))
                    }
                },
            )

            SettingsStepperRow(
                title = "12. Vertical Bottom Margin",
                subtitle = "Distance from the bottom of the video frame (0%–100%).",
                valueLabel = "${style.bottomMarginPercent}%",
                progressFraction = style.bottomMarginPercent / 100f,
                canDecrease = style.bottomMarginPercent > 0,
                canIncrease = style.bottomMarginPercent < 100,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(bottomMarginPercent = (it.bottomMarginPercent - 2).coerceAtLeast(0))
                    }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(bottomMarginPercent = (it.bottomMarginPercent + 2).coerceAtMost(100))
                    }
                },
            )

            SettingsStepperRow(
                title = "13. Image Subtitle (PGS / VobSub) Opacity",
                subtitle = "Dims bitmap Blu-ray/DVD subtitles independently without transcoding.",
                valueLabel = "${style.imageSubtitleOpacityPercent}%",
                progressFraction = (style.imageSubtitleOpacityPercent - 10f) / 90f,
                canDecrease = style.imageSubtitleOpacityPercent > 10,
                canIncrease = style.imageSubtitleOpacityPercent < 100,
                onDecrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(imageSubtitleOpacityPercent = (it.imageSubtitleOpacityPercent - 5).coerceAtLeast(10))
                    }
                },
                onIncrease = {
                    onUpdateSubtitleStyle(activeIsHdr) {
                        it.copy(imageSubtitleOpacityPercent = (it.imageSubtitleOpacityPercent + 5).coerceAtMost(100))
                    }
                },
            )
        }

        // 5. Burn-in / PGS / ASS Handling & Reset
        SettingsGroupCard(
            eyebrow = "RENDERING & BURN-IN",
            title = "ASS/SSA & PGS Subtitle Handling",
            accentColor = SolsticePalette.TileRose,
        ) {
            SettingsChoiceChipsRow(
                title = "ASS / SSA Subtitle Rendering",
                subtitle = "Choose native libass rendering, Media3 plain text, or server burn-in.",
                options = AssPlaybackMode.entries,
                selectedOption = exo.assPlaybackMode,
                optionLabel = { mode ->
                    when (mode) {
                        AssPlaybackMode.LIBASS -> "libass Direct Play"
                        AssPlaybackMode.EXO_PLAYER -> "ExoPlayer Native"
                        AssPlaybackMode.TRANSCODE -> "Burn-In (Transcode)"
                    }
                },
                onSelect = { mode -> onUpdateExoOverrides { it.copy(assPlaybackMode = mode) } },
            )

            SettingsToggleRow(
                title = "Direct Play PGS Subtitles",
                subtitle = "Disable to force server-side burn-in for PGS Blu-ray subtitles.",
                icon = Icons.Rounded.ClosedCaption,
                checked = exo.directPlayPgs,
                onCheckedChange = { enabled -> onUpdateExoOverrides { it.copy(directPlayPgs = enabled) } },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                SolsticeGlassPillButton(
                    text = if (activeIsHdr) "Reset HDR Style to Defaults" else "Reset SDR Style to Defaults",
                    icon = Icons.Rounded.RestartAlt,
                    onClick = { onResetSubtitleStyle(activeIsHdr) },
                )
            }
        }
    }
}

@Composable
private fun LiveSubtitlePreviewBox(
    style: SubtitleStyleConfig,
    isHdrMode: Boolean,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val density = LocalDensity.current

    val textColor = Color(0xFF000000 or style.fontColorRgb.toLong())
        .copy(alpha = (style.fontOpacityPercent / 100f).coerceIn(0.1f, 1f))
    val edgeColor = Color(0xFF000000 or style.edgeColorRgb.toLong())
        .copy(alpha = (style.fontOpacityPercent / 100f).coerceIn(0.2f, 1f))
    val bgColor = if (style.backgroundStyle == SubtitleBackgroundStyle.NONE) {
        Color.Transparent
    } else {
        Color(0xFF000000 or style.backgroundColorRgb.toLong())
            .copy(alpha = (style.backgroundOpacityPercent / 100f).coerceIn(0.1f, 1f))
    }

    // Scale 8..70sp proportionally inside the preview cinema box so all extremes stay readable
    val previewFontSizeSp = (style.fontSizeSp * 0.72f).coerceIn(10f, 38f)
    val fontWeight = if (style.fontBold) FontWeight.ExtraBold else FontWeight.SemiBold
    val fontStyle = if (style.fontItalic) FontStyle.Italic else FontStyle.Normal
    val strokePx = with(density) { (style.edgeThicknessDp * 1.15f).coerceIn(1f, 14f).dp.toPx() }

    val sampleLine = "The horizon wakes in golden light.\n— Live ${if (isHdrMode) "HDR" else "SDR"} Subtitle Preview"

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 7.5f)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = if (isHdrMode) {
                        listOf(
                            Color(0xFF070A14),
                            Color(0xFF1A2542),
                            Color(0xFF3E2918),
                            Color(0xFF0B0E17),
                        )
                    } else {
                        listOf(
                            Color(0xFF0A0D16),
                            Color(0xFF1B2335),
                            Color(0xFF14212D),
                            Color(0xFF080A10),
                        )
                    },
                ),
            )
            .border(1.dp, extended.glassBorder, RoundedCornerShape(16.dp)),
    ) {
        val boxHeight = maxHeight
        // Letterbox cinema bars for authentic movie feel
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .align(Alignment.TopStart),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticeTechBadge(
                    text = if (isHdrMode) "HDR10 / DOLBY VISION PREVIEW" else "SDR CINEMA PREVIEW",
                    accentColor = if (isHdrMode) SolsticePalette.TileTangerine else colorScheme.primary,
                )
                SolsticeTechBadge(
                    text = "PGS ${style.imageSubtitleOpacityPercent}% • ${style.fontSizeSp}sp",
                )
            }
        }

        // Dynamic bottom margin shifted within safe preview range (0% -> 8dp, 100% -> 58% box height)
        val bottomOffset = (8.dp + (boxHeight * 0.50f * (style.bottomMarginPercent / 100f)))

        val containerModifier = when (style.backgroundStyle) {
            SubtitleBackgroundStyle.NONE -> Modifier
                .padding(horizontal = 20.dp)
            SubtitleBackgroundStyle.WRAP -> Modifier
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
                .padding(horizontal = 14.dp, vertical = 6.dp)
            SubtitleBackgroundStyle.BOXED -> Modifier
                .fillMaxWidth()
                .background(bgColor)
                .padding(horizontal = 20.dp, vertical = 8.dp)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomOffset),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = containerModifier,
                contentAlignment = Alignment.Center,
            ) {
                val baseTextStyle = TextStyle(
                    fontFamily = ManropeFontFamily,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    fontSize = previewFontSizeSp.sp,
                    lineHeight = (previewFontSizeSp * 1.28f).sp,
                    textAlign = TextAlign.Center,
                )

                if (style.edgeStyle == SubtitleEdgeStyle.OUTLINE) {
                    Text(
                        text = sampleLine,
                        style = baseTextStyle.copy(
                            color = edgeColor,
                            drawStyle = Stroke(
                                width = strokePx,
                                join = StrokeJoin.Round,
                            ),
                        ),
                    )
                }

                val shadow = if (style.edgeStyle == SubtitleEdgeStyle.DROP_SHADOW) {
                    Shadow(
                        color = edgeColor,
                        offset = Offset(strokePx * 0.45f, strokePx * 0.45f),
                        blurRadius = strokePx * 0.85f,
                    )
                } else {
                    null
                }

                Text(
                    text = sampleLine,
                    style = baseTextStyle.copy(
                        color = textColor,
                        shadow = shadow,
                    ),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleColorPickerRow(
    title: String,
    selectedRgb: Int,
    onSelectRgb: (Int) -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val selectedName = SettingsCatalogConstants.SubtitleColors.firstOrNull { it.rgb == selectedRgb }?.name ?: "Custom"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainer.copy(alpha = 0.62f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Text(
                text = selectedName,
                style = SolsticeTheme.typography.labelLarge,
                color = colorScheme.primary,
            )
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SettingsCatalogConstants.SubtitleColors.forEach { swatch ->
                ColorSwatchButton(
                    swatch = swatch,
                    selected = swatch.rgb == selectedRgb,
                    onClick = { onSelectRgb(swatch.rgb) },
                )
            }
        }
    }
}

@Composable
private fun ColorSwatchButton(
    swatch: SubtitleColorSwatch,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val isLight = swatch.rgb == 0xFFFFFF || swatch.rgb == 0xCCCCCC || swatch.rgb == 0xFFE84D || swatch.rgb == 0x38E8E1 || swatch.rgb == 0x4CE69A

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(swatch.composeColor, CircleShape)
            .border(
                width = if (selected || isFocused) 2.5.dp else 1.dp,
                color = if (selected || isFocused) colorScheme.primary else Color.White.copy(alpha = 0.35f),
                shape = CircleShape,
            )
            .solsticeTvFocusable(
                shape = CircleShape,
                onClick = onClick,
                focusedScale = 1.14f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.RadioButton,
                interactionSource = interactionSource,
            )
            .semantics { contentDescription = swatch.name },
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (isLight) Color(0xFF0A0B0F) else Color.White,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
