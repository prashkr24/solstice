package app.solstice.jellyfin.feature.settings.sections

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness2
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.displayName
import app.solstice.jellyfin.core.designsystem.theme.previewAccent
import app.solstice.jellyfin.core.designsystem.theme.previewSecondary
import app.solstice.jellyfin.core.model.AppearancePreferences
import app.solstice.jellyfin.core.model.BackdropDisplayMode
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.HomePreferences
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.NavigationStyle
import app.solstice.jellyfin.core.model.SolsticeThemePreset
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.core.model.WatchedBadgeEntity
import app.solstice.jellyfin.feature.settings.InstalledAppOption
import app.solstice.jellyfin.feature.settings.SettingsCatalogConstants
import app.solstice.jellyfin.feature.settings.SettingsSubFocus
import app.solstice.jellyfin.feature.settings.SettingsUiState
import app.solstice.jellyfin.feature.settings.components.SettingsChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsGroupCard
import app.solstice.jellyfin.feature.settings.components.SettingsMultiChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsStepperRow
import app.solstice.jellyfin.feature.settings.components.SettingsToggleRow
import app.solstice.jellyfin.feature.settings.displayLabel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearanceSettingsSection(
    state: SettingsUiState,
    subFocus: SettingsSubFocus,
    installedTrailerApps: List<InstalledAppOption>,
    onUpdateAppearance: ((AppearancePreferences) -> AppearancePreferences) -> Unit,
    onUpdateCardBadges: ((CardBadgeConfig) -> CardBadgeConfig) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appearance = state.preferences.appearance
    val badges = appearance.cardBadgeConfig

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Live Interactive 5-Preset Theme Swatch Picker
        SettingsGroupCard(
            eyebrow = "LIVELY THEME PRESETS",
            title = "Color Atmosphere & Canvas",
            subtitle = "Every preset is WCAG AA/AAA contrast-verified for living-room TVs and OLED phones.",
        ) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SolsticeThemePreset.entries.forEach { preset ->
                    ThemePresetSwatchCard(
                        preset = preset,
                        selected = appearance.themePreset == preset,
                        oledTrueBlack = appearance.oledTrueBlack,
                        onClick = { onUpdateAppearance { it.copy(themePreset = preset) } },
                    )
                }
            }

            SettingsToggleRow(
                title = "OLED True-Black Canvas",
                subtitle = "Shifts deep obsidian canvas (#0A0B0F) to pure #000000 black for OLED panels.",
                icon = Icons.Rounded.Brightness2,
                checked = appearance.oledTrueBlack,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(oledTrueBlack = enabled) } },
            )

            SettingsToggleRow(
                title = "Dynamic Backdrop Ambient Glow",
                subtitle = "Extracts vibrant Palette light washes from the active hero or focused poster.",
                icon = Icons.Rounded.AutoAwesome,
                checked = appearance.ambientBackdropGlow,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(ambientBackdropGlow = enabled) } },
            )

            SettingsChoiceChipsRow(
                title = "Backdrop Display Mode",
                subtitle = "Choose how hero and detail artwork blends into the canvas.",
                options = BackdropDisplayMode.entries,
                selectedOption = appearance.backdropDisplayMode,
                optionLabel = { mode ->
                    when (mode) {
                        BackdropDisplayMode.DYNAMIC_COLOR -> "Dynamic Color"
                        BackdropDisplayMode.IMAGE_ONLY -> "Image Only"
                        BackdropDisplayMode.NONE -> "None"
                    }
                },
                onSelect = { mode -> onUpdateAppearance { it.copy(backdropDisplayMode = mode) } },
            )
        }

        // 2. Navigation Style & Cinema Chrome
        SettingsGroupCard(
            eyebrow = "NAVIGATION & CHROME",
            title = "Shell Layout & Display",
            subtitle = "Switch seamlessly between Afterlight's floating glass pill bar and Wholphin's collapsible side rail.",
        ) {
            SettingsChoiceChipsRow(
                title = "TV Navigation Style",
                options = NavigationStyle.entries,
                selectedOption = appearance.navigationStyle,
                optionLabel = { style ->
                    when (style) {
                        NavigationStyle.TOP_GLASS_PILL -> "Top Glass Pill"
                        NavigationStyle.COLLAPSIBLE_SIDE_RAIL -> "Collapsible Side Rail"
                    }
                },
                onSelect = { style -> onUpdateAppearance { it.copy(navigationStyle = style) } },
            )

            SettingsToggleRow(
                title = "Show Header Clock",
                subtitle = "Displays current localized time in the top-right TV header.",
                icon = Icons.Rounded.AccessTime,
                checked = appearance.showClock,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(showClock = enabled) } },
            )

            SettingsToggleRow(
                title = "Prefer ClearLogos",
                subtitle = "Displays studio title logos on hero stages, detail headers, and screensaver.",
                icon = Icons.Rounded.Image,
                checked = appearance.showLogos,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(showLogos = enabled) } },
            )

            SettingsToggleRow(
                title = "Show Joyful Quick Hub Strip",
                subtitle = "Shows the 6 jewel-tinted shortcut tiles (Surprise Me, Live TV, Discover, etc.) below Hero.",
                icon = Icons.Rounded.DashboardCustomize,
                checked = appearance.showQuickHubStrip,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(showQuickHubStrip = enabled) } },
            )

            SettingsToggleRow(
                title = "Remember Selected Library Tab",
                subtitle = "Reopens each library on the last tab you browsed.",
                checked = appearance.rememberSelectedTab,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(rememberSelectedTab = enabled) } },
            )

            SettingsToggleRow(
                title = "Side Rail Switch on Focus (TV)",
                subtitle = "Automatically opens destinations when focusing items in the collapsible rail.",
                checked = appearance.navDrawerSwitchOnFocus,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(navDrawerSwitchOnFocus = enabled) } },
            )
        }

        // 3. Ratings & Granular Card Badges Configurator
        SettingsGroupCard(
            eyebrow = if (subFocus == SettingsSubFocus.CARD_BADGES) "CARD CUSTOMIZATION • ACTIVE" else "RATINGS & CARD BADGES",
            title = "Ratings Display & Granular Card Badges",
            subtitle = "Fine-tune metadata ratings and per-media-type card indicators across every poster and landscape shelf.",
            accentColor = if (subFocus == SettingsSubFocus.CARD_BADGES) {
                SolsticeTheme.colorScheme.primary
            } else {
                SolsticePalette.TileLime
            },
        ) {
            SettingsToggleRow(
                title = "Official Content Rating",
                subtitle = "Display certification chips such as PG-13, R, or TV-MA.",
                icon = Icons.Rounded.Visibility,
                checked = badges.showOfficialRating,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showOfficialRating = checked) } },
            )

            SettingsToggleRow(
                title = "Critic Rating (Rotten Tomatoes)",
                subtitle = "Display critic freshness percentage alongside community ratings.",
                icon = Icons.Rounded.Star,
                checked = badges.showCriticRating,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showCriticRating = checked) } },
            )

            SettingsToggleRow(
                title = "Community Star Rating",
                subtitle = "Display star score badges on cards, heroes, and detail pages.",
                icon = Icons.Rounded.Star,
                checked = badges.showCommunityRating,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showCommunityRating = checked) } },
            )

            SettingsToggleRow(
                title = "Technical Stream Badges",
                subtitle = "Show 4K, Dolby Vision, HDR10+, and Atmos glass pills.",
                checked = badges.showTechBadges,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showTechBadges = checked) } },
            )

            SettingsMultiChoiceChipsRow(
                title = "Watched Checkmark Indicator",
                subtitle = "Choose which item types show a completed checkmark badge.",
                options = WatchedBadgeEntity.entries,
                selectedOptions = badges.watchedIndicatorTypes,
                optionLabel = { it.displayLabel() },
                onToggle = { entity ->
                    onUpdateCardBadges { cfg ->
                        val next = if (entity in cfg.watchedIndicatorTypes) {
                            cfg.watchedIndicatorTypes - entity
                        } else {
                            cfg.watchedIndicatorTypes + entity
                        }
                        cfg.copy(watchedIndicatorTypes = next)
                    }
                },
            )

            SettingsMultiChoiceChipsRow(
                title = "Watched Progress Bar",
                subtitle = "Choose which item types show a bottom playback progress bar.",
                options = WatchedBadgeEntity.entries,
                selectedOptions = badges.watchedProgressTypes,
                optionLabel = { it.displayLabel() },
                onToggle = { entity ->
                    onUpdateCardBadges { cfg ->
                        val next = if (entity in cfg.watchedProgressTypes) {
                            cfg.watchedProgressTypes - entity
                        } else {
                            cfg.watchedProgressTypes + entity
                        }
                        cfg.copy(watchedProgressTypes = next)
                    }
                },
            )

            SettingsToggleRow(
                title = "Favorite Heart Badge",
                checked = badges.showFavoriteIndicator,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showFavoriteIndicator = checked) } },
            )

            SettingsToggleRow(
                title = "Unwatched Episode Count Badge",
                subtitle = "Shows remaining unwatched episode counts on TV series and seasons.",
                checked = badges.showUnwatchedCount,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showUnwatchedCount = checked) } },
            )

            SettingsToggleRow(
                title = "Multi-Version Indicator Badge",
                subtitle = "Indicates when multiple cuts or resolutions exist for an item.",
                checked = badges.showVersionsBadge,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showVersionsBadge = checked) } },
            )

            SettingsToggleRow(
                title = "Show Episode Number on Cards",
                subtitle = "Prefix episode titles with E04 / S02E04 identifiers.",
                checked = badges.showEpisodeNumber,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showEpisodeNumber = checked) } },
            )

            SettingsToggleRow(
                title = "Show Season Number on Episode Cards",
                subtitle = "Display season number alongside episode number in compact cards.",
                checked = badges.showSeasonNumber,
                onCheckedChange = { checked -> onUpdateCardBadges { it.copy(showSeasonNumber = checked) } },
            )
        }

        // 4. Theme Music, Motion & Media Management
        SettingsGroupCard(
            eyebrow = "ATMOSPHERE & INTERACTION",
            title = "Theme Songs, Motion & Media Actions",
        ) {
            SettingsChoiceChipsRow(
                title = "Theme Song Volume",
                subtitle = "Background theme music volume when browsing Movie, Series, or Collection details.",
                options = ThemeSongVolume.entries,
                selectedOption = appearance.playThemeSongs,
                optionLabel = { vol ->
                    when (vol) {
                        ThemeSongVolume.DISABLED -> "Disabled"
                        ThemeSongVolume.LOWEST -> "Lowest (15%)"
                        ThemeSongVolume.LOW -> "Low (30%)"
                        ThemeSongVolume.MEDIUM -> "Medium (50%)"
                        ThemeSongVolume.HIGH -> "High (75%)"
                        ThemeSongVolume.HIGHEST -> "Highest (100%)"
                    }
                },
                onSelect = { vol -> onUpdateAppearance { it.copy(playThemeSongs = vol) } },
            )

            SettingsToggleRow(
                title = "Reduced Motion",
                subtitle = "Minimizes focus spring zoom, ambient color animations, shimmer, and live pulse motion.",
                icon = Icons.Rounded.Animation,
                checked = appearance.reducedMotion,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(reducedMotion = enabled) } },
            )

            SettingsToggleRow(
                title = "Enable Media Management (Delete Items)",
                subtitle = "Reveals server delete controls in context menus when your Jellyfin account has permission.",
                icon = Icons.Rounded.DeleteOutline,
                checked = appearance.enableMediaManagement,
                onCheckedChange = { enabled -> onUpdateAppearance { it.copy(enableMediaManagement = enabled) } },
            )

            if (installedTrailerApps.isNotEmpty()) {
                val activeApp = installedTrailerApps.firstOrNull {
                    it.componentIdentifier == appearance.trailerAppComponent
                } ?: installedTrailerApps.first()

                SettingsChoiceChipsRow(
                    title = "Remote Trailer App",
                    subtitle = "Choose which YouTube / SmartTube handler opens remote trailers via vnd.youtube://.",
                    options = installedTrailerApps,
                    selectedOption = activeApp,
                    optionLabel = { it.label },
                    onSelect = { option ->
                        onUpdateAppearance { it.copy(trailerAppComponent = option.componentIdentifier) }
                    },
                )
            }
        }
    }
}

@Composable
private fun ThemePresetSwatchCard(
    preset: SolsticeThemePreset,
    selected: Boolean,
    oledTrueBlack: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(16.dp)

    val canvasPreview = if (oledTrueBlack) SolsticePalette.OledBackground else SolsticePalette.ObsidianBackground
    val accent = preset.previewAccent
    val secondary = preset.previewSecondary

    val borderColor by animateColorAsState(
        targetValue = when {
            selected -> accent
            isFocused -> colorScheme.primary
            else -> extended.glassBorder
        },
        animationSpec = tween(160),
        label = "PresetCardBorder",
    )

    Column(
        modifier = Modifier
            .width(172.dp)
            .clip(shape)
            .background(colorScheme.surfaceContainer, shape)
            .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.04f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                ringColor = accent,
                role = Role.RadioButton,
                interactionSource = interactionSource,
            )
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Mini Cinema Stage Preview
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            canvasPreview,
                            canvasPreview,
                            accent.copy(alpha = 0.28f),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(10.dp))
                .padding(8.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(46.dp)
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(
                        modifier = Modifier
                            .width(26.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(secondary),
                    )
                    Box(
                        modifier = Modifier
                            .width(18.dp)
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.28f)),
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected theme",
                        tint = Color(0xFF0A0B0F),
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(secondary),
            )
            Text(
                text = preset.displayName,
                style = SolsticeTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                ),
                color = if (selected) accent else colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HomeAndLibrariesSettingsSection(
    state: SettingsUiState,
    onOpenHomeEditor: () -> Unit,
    onSelectSyncSource: (HomeSyncSource) -> Unit,
    onToggleLibraryPinned: (String) -> Unit,
    onMoveLibrary: (String, Int) -> Unit,
    onRestoreNextUp: (String, String) -> Unit,
    onRefreshRemovedNextUp: () -> Unit,
    onUpdateHome: ((HomePreferences) -> HomePreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val home = state.preferences.home
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val dateFormatter = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. Home Row Editor Launch + Sync Source
        SettingsGroupCard(
            eyebrow = "HOME CUSTOMIZATION",
            title = "Home Layout & Synchronization",
            subtitle = "Customize all 15 Home row types, presets, and cross-device layout sync.",
            accentColor = SolsticePalette.TileViolet,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.primaryContainer.copy(alpha = 0.45f))
                    .border(1.dp, colorScheme.primary.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = "Visual Home Page Editor",
                        style = SolsticeTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                    )
                    Text(
                        text = "Reorder shelves, toggle visibility, pin collections, and choose curated presets.",
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                SolsticePrimaryPillButton(
                    text = "Open Home Editor",
                    icon = Icons.Rounded.DashboardCustomize,
                    onClick = onOpenHomeEditor,
                )
            }

            SettingsChoiceChipsRow(
                title = "Home Settings Sync Source",
                subtitle = "Server Profile syncs your Home rows seamlessly between your Android TV and Phone.",
                options = HomeSyncSource.entries,
                selectedOption = home.syncSource,
                optionLabel = { it.displayLabel() },
                onSelect = onSelectSyncSource,
            )
        }

        // 2. Pinned Libraries Manager
        SettingsGroupCard(
            eyebrow = "NAVIGATION PINS",
            title = "Pinned Libraries Manager",
            subtitle = "Pin or reorder your Jellyfin libraries in the top bar and collapsible navigation rail.",
            accentColor = SolsticePalette.TileViolet,
        ) {
            if (state.libraries.isEmpty()) {
                Text(
                    text = "No libraries loaded yet. Sign in to a Jellyfin server or enable Demo Cinema to manage library pins.",
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.libraries.forEachIndexed { index, library ->
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colorScheme.surfaceContainer.copy(alpha = 0.72f), shape)
                                .border(1.dp, extended.glassBorder.copy(alpha = 0.6f), shape)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .solsticeFocusGroup(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                tint = if (library.isPinned) colorScheme.primary else colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = library.name,
                                    style = SolsticeTheme.typography.titleMedium,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val detail = listOfNotNull(
                                    library.collectionType?.replaceFirstChar { it.uppercase() },
                                    library.itemCount?.let { "$it items" },
                                    if (library.isPinned) "Pinned" else "Hidden under More",
                                ).joinToString(" • ")
                                Text(
                                    text = detail,
                                    style = SolsticeTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }

                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.ArrowUpward,
                                contentDescription = "Move ${library.name} up",
                                enabled = index > 0,
                                onClick = { onMoveLibrary(library.id, -1) },
                                size = 38.dp,
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.ArrowDownward,
                                contentDescription = "Move ${library.name} down",
                                enabled = index < state.libraries.lastIndex,
                                onClick = { onMoveLibrary(library.id, 1) },
                                size = 38.dp,
                            )
                            SolsticeGlassPillButton(
                                text = if (library.isPinned) "Pinned" else "Pin",
                                active = library.isPinned,
                                height = 38.dp,
                                onClick = { onToggleLibraryPinned(library.id) },
                            )
                        }
                    }
                }
            }
        }

        // 3. Removed from Next Up Restore List
        SettingsGroupCard(
            eyebrow = "NEXT UP MANAGER",
            title = "Removed from Next Up",
            subtitle = "Restore TV series you previously hid from your Next Up row.",
            accentColor = SolsticePalette.TileViolet,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (state.removedNextUp.isEmpty()) {
                        "No hidden series in Next Up."
                    } else {
                        "${state.removedNextUp.size} hidden series"
                    },
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                SolsticeGlassPillButton(
                    text = if (state.isLoadingRemovedNextUp) "Refreshing..." else "Refresh",
                    icon = Icons.Rounded.Refresh,
                    enabled = !state.isLoadingRemovedNextUp,
                    height = 38.dp,
                    onClick = onRefreshRemovedNextUp,
                )
            }

            if (state.removedNextUp.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.removedNextUp.forEach { entry ->
                        val shape = RoundedCornerShape(14.dp)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .background(colorScheme.surfaceContainer.copy(alpha = 0.72f), shape)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.seriesName,
                                    style = SolsticeTheme.typography.titleMedium,
                                    color = colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "Hidden on ${dateFormatter.format(Date(entry.removedAtEpochMs))}",
                                    style = SolsticeTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                            SolsticeGlassPillButton(
                                text = "Restore",
                                icon = Icons.Rounded.Restore,
                                height = 38.dp,
                                onClick = { onRestoreNextUp(entry.seriesId, entry.seriesName) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Row View Defaults
        SettingsGroupCard(
            eyebrow = "SHELF DEFAULTS",
            title = "Home Row Behavior",
            accentColor = SolsticePalette.TileViolet,
        ) {
            SettingsStepperRow(
                title = "Max Items Per Row",
                subtitle = "Maximum cards loaded per horizontal shelf on the Home screen.",
                valueLabel = "${home.maxItemsPerRow} items",
                progressFraction = (home.maxItemsPerRow - 5f) / 45f,
                canDecrease = home.maxItemsPerRow > 5,
                canIncrease = home.maxItemsPerRow < 50,
                onDecrease = {
                    onUpdateHome { it.copy(maxItemsPerRow = (it.maxItemsPerRow - 5).coerceAtLeast(5)) }
                },
                onIncrease = {
                    onUpdateHome { it.copy(maxItemsPerRow = (it.maxItemsPerRow + 5).coerceAtMost(50)) }
                },
            )

            val selectedDays = SettingsCatalogConstants.NextUpMaxDaysOptions.firstOrNull {
                it.first == home.maxDaysNextUp
            } ?: SettingsCatalogConstants.NextUpMaxDaysOptions.last()

            SettingsChoiceChipsRow(
                title = "Next Up Lookback Window",
                subtitle = "Hide Next Up shows that haven't been watched within this timeframe.",
                options = SettingsCatalogConstants.NextUpMaxDaysOptions,
                selectedOption = selectedDays,
                optionLabel = { it.second },
                onSelect = { (days, _) -> onUpdateHome { it.copy(maxDaysNextUp = days) } },
            )

            SettingsToggleRow(
                title = "Enable Rewatching in Next Up",
                subtitle = "Include previously watched episodes when rewatching a series.",
                checked = home.enableRewatchingNextUp,
                onCheckedChange = { enabled -> onUpdateHome { it.copy(enableRewatchingNextUp = enabled) } },
            )

            SettingsToggleRow(
                title = "Click Continue Watching to Play Immediately",
                subtitle = "Resume playback directly on click instead of opening the Details page.",
                checked = home.clickToPlayContinueWatching,
                onCheckedChange = { enabled -> onUpdateHome { it.copy(clickToPlayContinueWatching = enabled) } },
            )
        }
    }
}

private fun WatchedBadgeEntity.displayLabel(): String = when (this) {
    WatchedBadgeEntity.MOVIE -> "Movies"
    WatchedBadgeEntity.EPISODE -> "Episodes"
    WatchedBadgeEntity.TV_SEASON -> "TV Seasons"
    WatchedBadgeEntity.TV_SHOW -> "TV Shows"
    WatchedBadgeEntity.COLLECTION -> "Collections"
    WatchedBadgeEntity.PLAYLIST -> "Playlists"
    WatchedBadgeEntity.OTHER -> "Other"
}
