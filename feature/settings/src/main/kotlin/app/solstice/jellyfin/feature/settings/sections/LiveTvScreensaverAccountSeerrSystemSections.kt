package app.solstice.jellyfin.feature.settings.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SettingsSystemDaydream
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.EpgPreferences
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicPreferences
import app.solstice.jellyfin.core.model.PhotoPreferences
import app.solstice.jellyfin.core.model.ScreensaverPreferences
import app.solstice.jellyfin.core.model.SearchPreferences
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.model.SubtitleSelectionMode
import app.solstice.jellyfin.core.model.SystemPreferences
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import app.solstice.jellyfin.feature.settings.SettingsBanner
import app.solstice.jellyfin.feature.settings.SettingsCatalogConstants
import app.solstice.jellyfin.feature.settings.SettingsSubFocus
import app.solstice.jellyfin.feature.settings.SettingsUiState
import app.solstice.jellyfin.feature.settings.components.SettingsActionRow
import app.solstice.jellyfin.feature.settings.components.SettingsBannerBar
import app.solstice.jellyfin.feature.settings.components.SettingsChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsGroupCard
import app.solstice.jellyfin.feature.settings.components.SettingsMultiChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsStepperRow
import app.solstice.jellyfin.feature.settings.components.SettingsToggleRow
import app.solstice.jellyfin.feature.settings.components.SolsticeTextField
import app.solstice.jellyfin.feature.settings.displayLabel
import coil3.compose.AsyncImage

// =================================================================================================
// 6. LIVE TV & DVR
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTvSettingsSection(
    state: SettingsUiState,
    onUpdateLiveTv: ((EpgPreferences) -> EpgPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val liveTv = state.preferences.liveTv

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsGroupCard(
            eyebrow = "EPG PROGRAM GUIDE",
            title = "Live TV Guide Appearance & Channel Sorting",
            subtitle = "Matches Wholphin's 48-hour EPG grid options and color-coded program indicators.",
            accentColor = SolsticePalette.TileTangerine,
        ) {
            SettingsToggleRow(
                title = "Color-Code Programs by Genre",
                subtitle = "Highlights Movies, Sports, News, Kids, and Series blocks with jewel accents.",
                icon = Icons.Rounded.ColorLens,
                checked = liveTv.colorCodePrograms,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(colorCodePrograms = enabled) } },
            )

            if (liveTv.colorCodePrograms) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SolsticeTechBadge(text = "Movies", accentColor = SolsticePalette.TileRose)
                    SolsticeTechBadge(text = "Sports", accentColor = SolsticePalette.EmeraldPrimary)
                    SolsticeTechBadge(text = "News", accentColor = SolsticePalette.TileCyan)
                    SolsticeTechBadge(text = "Kids", accentColor = SolsticePalette.TileViolet)
                    SolsticeTechBadge(text = "Series", accentColor = SolsticePalette.TileTangerine)
                    SolsticeTechBadge(text = "LIVE / REC", accentColor = SolsticePalette.LiveRed)
                }
            }

            SettingsToggleRow(
                title = "Show Program Details Header",
                subtitle = "Displays focused program synopsis, time slot, and NEW/LIVE/REC indicators above the guide.",
                icon = Icons.Rounded.ViewHeadline,
                checked = liveTv.showHeader,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(showHeader = enabled) } },
            )

            SettingsToggleRow(
                title = "Favorite Channels First",
                subtitle = "Pins starred favorite channels to the top of the EPG guide.",
                icon = Icons.Rounded.Favorite,
                checked = liveTv.favoriteChannelsFirst,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(favoriteChannelsFirst = enabled) } },
            )

            SettingsToggleRow(
                title = "Sort Channels by Recently Watched",
                subtitle = "Orders channels based on your most recently tuned live broadcasts.",
                icon = Icons.Rounded.History,
                checked = liveTv.sortByRecentlyWatched,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(sortByRecentlyWatched = enabled) } },
            )

            SettingsToggleRow(
                title = "Show Channel Numbers",
                subtitle = "Displays numeric channel identifiers beside channel logos.",
                icon = Icons.Rounded.Numbers,
                checked = liveTv.showChannelNumbers,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(showChannelNumbers = enabled) } },
            )

            SettingsToggleRow(
                title = "Instant Tune on Click",
                subtitle = "Starts live playback immediately on click instead of opening the Program Details dialog.",
                icon = Icons.Rounded.PlayArrow,
                checked = liveTv.instantTune,
                onCheckedChange = { enabled -> onUpdateLiveTv { it.copy(instantTune = enabled) } },
            )
        }

        SettingsGroupCard(
            eyebrow = "DVR RECORDING TIMERS",
            title = "Default Recording Padding",
            subtitle = "Automatic pre- and post-padding applied when scheduling single or series DVR recordings.",
            accentColor = SolsticePalette.TileTangerine,
        ) {
            val preSelected = SettingsCatalogConstants.DvrPaddingSecondsOptions.minBy {
                kotlin.math.abs(it.first - liveTv.defaultPrePaddingSeconds)
            }
            SettingsChoiceChipsRow(
                title = "Pre-Padding (Start Early)",
                options = SettingsCatalogConstants.DvrPaddingSecondsOptions,
                selectedOption = preSelected,
                optionLabel = { it.second },
                onSelect = { (sec, _) -> onUpdateLiveTv { it.copy(defaultPrePaddingSeconds = sec) } },
            )

            val postSelected = SettingsCatalogConstants.DvrPaddingSecondsOptions.minBy {
                kotlin.math.abs(it.first - liveTv.defaultPostPaddingSeconds)
            }
            SettingsChoiceChipsRow(
                title = "Post-Padding (End Late)",
                options = SettingsCatalogConstants.DvrPaddingSecondsOptions,
                selectedOption = postSelected,
                optionLabel = { it.second },
                onSelect = { (sec, _) -> onUpdateLiveTv { it.copy(defaultPostPaddingSeconds = sec) } },
            )
        }
    }
}

// =================================================================================================
// 7. SCREENSAVER
// =================================================================================================

@Composable
fun ScreensaverSettingsSection(
    state: SettingsUiState,
    onUpdateScreensaver: ((ScreensaverPreferences) -> ScreensaverPreferences) -> Unit,
    onLaunchScreensaverNow: () -> Unit,
    onOpenSystemDreamSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val screensaver = state.preferences.screensaver

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsGroupCard(
            eyebrow = "AMBIENT SHOWCASE",
            title = "In-App & Android TV Screensaver",
            subtitle = "Turns your idle screen into a curated gallery of your Jellyfin fanart with Ken Burns motion and clock.",
            accentColor = SolsticePalette.TileOrchid,
        ) {
            SettingsToggleRow(
                title = "Enable In-App Screensaver",
                subtitle = "Automatically launches Solstice Ambient Mode after the idle timeout.",
                icon = Icons.Rounded.SettingsSystemDaydream,
                checked = screensaver.enabled,
                onCheckedChange = { enabled -> onUpdateScreensaver { it.copy(enabled = enabled) } },
            )

            val selectedDelay = SettingsCatalogConstants.ScreensaverDelayOptionsMs.minBy {
                kotlin.math.abs(it.first - screensaver.startDelayMs)
            }
            SettingsChoiceChipsRow(
                title = "Idle Timeout (Start After)",
                options = SettingsCatalogConstants.ScreensaverDelayOptionsMs,
                selectedOption = selectedDelay,
                optionLabel = { it.second },
                onSelect = { (ms, _) -> onUpdateScreensaver { it.copy(startDelayMs = ms) } },
            )

            val selectedSlideDuration = SettingsCatalogConstants.ScreensaverSlideDurationOptionsMs.minBy {
                kotlin.math.abs(it.first - screensaver.slideDurationMs)
            }
            SettingsChoiceChipsRow(
                title = "Slide & Crossfade Duration",
                subtitle = "Time each backdrop stays on screen before smoothly crossfading to the next.",
                options = SettingsCatalogConstants.ScreensaverSlideDurationOptionsMs,
                selectedOption = selectedSlideDuration,
                optionLabel = { it.second },
                onSelect = { (ms, _) -> onUpdateScreensaver { it.copy(slideDurationMs = ms) } },
            )

            SettingsToggleRow(
                title = "Ken Burns Slow Motion",
                subtitle = "Applies subtle cinematic pan & 1.0x -> 1.1x zoom across each slide.",
                checked = screensaver.animateKenBurns,
                onCheckedChange = { enabled -> onUpdateScreensaver { it.copy(animateKenBurns = enabled) } },
            )

            SettingsToggleRow(
                title = "Show Clock & Title Metadata",
                subtitle = "Displays ClearLogo/title, release year, and burn-in-safe drifting clock.",
                checked = screensaver.showClock,
                onCheckedChange = { enabled -> onUpdateScreensaver { it.copy(showClock = enabled) } },
            )

            SettingsToggleRow(
                title = "Dim Screen Overlay",
                subtitle = "Applies a protective darkening veil over backdrops for OLED living rooms.",
                checked = screensaver.dimEnabled,
                onCheckedChange = { enabled -> onUpdateScreensaver { it.copy(dimEnabled = enabled) } },
            )

            SettingsStepperRow(
                title = "Screen Dim Level",
                valueLabel = "${screensaver.dimPercent}%",
                progressFraction = screensaver.dimPercent / 95f,
                canDecrease = screensaver.dimPercent > 0,
                canIncrease = screensaver.dimPercent < 95,
                enabled = screensaver.dimEnabled,
                onDecrease = {
                    onUpdateScreensaver { it.copy(dimPercent = (it.dimPercent - 5).coerceAtLeast(0)) }
                },
                onIncrease = {
                    onUpdateScreensaver { it.copy(dimPercent = (it.dimPercent + 5).coerceAtMost(95)) }
                },
            )
        }

        SettingsGroupCard(
            eyebrow = "CONTENT FILTERS",
            title = "Parental Rating & Media Type Filters",
            accentColor = SolsticePalette.TileOrchid,
        ) {
            val selectedAge = SettingsCatalogConstants.ScreensaverMaxAgeOptions.firstOrNull {
                it.first == screensaver.maxAgeRating
            } ?: SettingsCatalogConstants.ScreensaverMaxAgeOptions.last()

            SettingsChoiceChipsRow(
                title = "Maximum Age Rating",
                subtitle = "Prevents mature artwork from appearing while the living-room TV is idle.",
                options = SettingsCatalogConstants.ScreensaverMaxAgeOptions,
                selectedOption = selectedAge,
                optionLabel = { it.second },
                onSelect = { (age, _) -> onUpdateScreensaver { it.copy(maxAgeRating = age) } },
            )

            val allowedTypes = listOf(MediaType.MOVIE, MediaType.SERIES, MediaType.PHOTO)
            SettingsMultiChoiceChipsRow(
                title = "Included Media Types",
                options = allowedTypes,
                selectedOptions = screensaver.includeTypes,
                optionLabel = { type ->
                    when (type) {
                        MediaType.MOVIE -> "Movies"
                        MediaType.SERIES -> "TV Shows"
                        MediaType.PHOTO -> "Photos"
                        else -> type.name
                    }
                },
                onToggle = { type ->
                    onUpdateScreensaver { cfg ->
                        val next = if (type in cfg.includeTypes && cfg.includeTypes.size > 1) {
                            cfg.includeTypes - type
                        } else {
                            cfg.includeTypes + type
                        }
                        cfg.copy(includeTypes = next)
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SolsticePrimaryPillButton(
                    text = "Start Screensaver Now",
                    icon = Icons.Rounded.Slideshow,
                    onClick = onLaunchScreensaverNow,
                )
                SolsticeGlassPillButton(
                    text = "Android TV OS Screensaver (DreamService)",
                    icon = Icons.Rounded.OpenInNew,
                    onClick = onOpenSystemDreamSettings,
                )
            }
        }
    }
}

// =================================================================================================
// 8. ACCOUNTS & SERVERS
// =================================================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountsAndServersSettingsSection(
    state: SettingsUiState,
    subFocus: SettingsSubFocus,
    onSwitchServer: () -> Unit,
    onSwitchUser: (String?) -> Unit,
    onAddServer: () -> Unit,
    onOpenQuickConnectDialog: () -> Unit,
    onOpenPinDialog: () -> Unit,
    onSetRequireLogin: (Boolean) -> Unit,
    onUpdateAutoSignIn: (Boolean) -> Unit,
    onSelectLocale: (String?) -> Unit,
    onUpdateLanguageOverrides: ((UserProfileLanguageOverrides) -> UserProfileLanguageOverrides) -> Unit,
    onSignOutOrExitDemo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val user = state.activeUser
    val server = state.activeServer

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Active Server & User Hero Card
        SettingsGroupCard(
            eyebrow = if (state.isDemoMode) "DEMO CINEMA SESSION" else "ACTIVE SESSION",
            title = "Active Server & Profile",
            accentColor = SolsticePalette.TileViolet,
        ) {
            if (state.isDemoMode) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(SolsticePalette.Warning.copy(alpha = 0.14f))
                        .border(1.dp, SolsticePalette.Warning.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = SolsticePalette.Warning,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Demo Cinema Mode Active",
                            style = SolsticeTheme.typography.titleMedium,
                            color = colorScheme.onBackground,
                        )
                        Text(
                            text = "You are exploring Solstice's built-in showcase catalog. Add your Jellyfin server anytime or exit Demo Mode.",
                            style = SolsticeTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colorScheme.surfaceContainer)
                    .border(1.dp, extended.glassBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer)
                        .border(1.5.dp, colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!user?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = user?.avatarUrl,
                            contentDescription = user?.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape),
                        )
                    } else if (user != null) {
                        Text(
                            text = user.name.take(1).uppercase(),
                            style = SolsticeTheme.typography.headlineMedium,
                            color = colorScheme.primary,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = user?.name ?: "Not Signed In",
                            style = SolsticeTheme.typography.titleLarge,
                            color = colorScheme.onBackground,
                        )
                        if (user?.isAdmin == true) {
                            SolsticeTechBadge(text = "ADMIN", accentColor = colorScheme.primary)
                        }
                        if (user?.hasPin == true) {
                            SolsticeTechBadge(text = "PIN LOCKED", accentColor = SolsticePalette.TileViolet)
                        }
                    }
                    Text(
                        text = server?.let { "${it.name} • ${it.url}" } ?: "No active Jellyfin server",
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (server != null) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            server.version?.let { ver ->
                                SolsticeTechBadge(
                                    text = "Jellyfin $ver",
                                    accentColor = when (server.versionStatus) {
                                        ServerVersionStatus.SUPPORTED -> extended.success
                                        ServerVersionStatus.NOT_SUPPORTED_IN_FUTURE -> extended.warning
                                        ServerVersionStatus.NOT_SUPPORTED -> colorScheme.error
                                        ServerVersionStatus.UNKNOWN -> null
                                    },
                                )
                            }
                            if (server.quickConnectEnabled) {
                                SolsticeTechBadge(text = "Quick Connect", accentColor = SolsticePalette.TileCyan)
                            }
                            if (server.hasCompanionPlugin) {
                                SolsticeTechBadge(text = "Companion Plugin", accentColor = SolsticePalette.TileOrchid)
                            }
                        }
                    }
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SolsticePrimaryPillButton(
                    text = "Switch User",
                    icon = Icons.Rounded.SwapHoriz,
                    onClick = { onSwitchUser(server?.id) },
                )
                SolsticeGlassPillButton(
                    text = "Switch Server",
                    icon = Icons.Rounded.Dns,
                    onClick = onSwitchServer,
                )
                SolsticeGlassPillButton(
                    text = "Add Server",
                    icon = Icons.Rounded.Add,
                    onClick = onAddServer,
                )
                SolsticeGlassPillButton(
                    text = if (state.isDemoMode) "Exit Demo Mode" else "Sign Out",
                    icon = Icons.Rounded.Logout,
                    onClick = onSignOutOrExitDemo,
                )
            }
        }

        // Quick Connect & Profile Security
        SettingsGroupCard(
            eyebrow = "SECURITY & QUICK CONNECT",
            title = "Authorize Quick Connect & Profile PIN Lock",
            accentColor = SolsticePalette.TileViolet,
        ) {
            SettingsActionRow(
                title = "Authorize Quick Connect Code",
                subtitle = "Enter a 6-digit code displayed on another TV or device to approve its sign-in.",
                icon = Icons.Rounded.QrCode2,
                trailingBadge = "6-Digit Code",
                onClick = onOpenQuickConnectDialog,
            )

            SettingsActionRow(
                title = if (user?.hasPin == true) "Manage Profile PIN (Change / Remove)" else "Set Profile PIN Lock",
                subtitle = if (user?.hasPin == true) {
                    "Local PIN enabled (FLAG_SECURE active to block screenshots & recents)."
                } else {
                    "Protect this profile with a local 4–6 digit PIN on shared living-room TVs."
                },
                icon = Icons.Rounded.Lock,
                trailingBadge = if (user?.hasPin == true) "Protected" else "Off",
                enabled = user != null,
                onClick = onOpenPinDialog,
            )

            SettingsToggleRow(
                title = "Require Server Login on Profile Switch",
                subtitle = "Requires password or Quick Connect re-authentication when switching to this profile.",
                icon = Icons.Rounded.Shield,
                checked = user?.requireLogin == true,
                enabled = user != null,
                onCheckedChange = onSetRequireLogin,
            )

            SettingsToggleRow(
                title = "Sign In Automatically",
                subtitle = "Restores the last active server and user on app launch (unless locked by PIN).",
                icon = Icons.Rounded.VerifiedUser,
                checked = state.preferences.system.signInAutomatically,
                onCheckedChange = onUpdateAutoSignIn,
            )
        }

        // Per-User Locale & Language Overrides
        SettingsGroupCard(
            eyebrow = if (subFocus == SettingsSubFocus.USER_OVERRIDES) "PROFILE OVERRIDES • ACTIVE" else "LOCALE & TRACK LANGUAGES",
            title = "Per-User UI Locale & Audio / Subtitle Overrides",
            subtitle = "Overrides Jellyfin server language defaults locally for the active user profile.",
            accentColor = SolsticePalette.TileViolet,
        ) {
            val activeLocale = SettingsCatalogConstants.SupportedLocales.firstOrNull {
                it.languageTag == user?.localeOverride
            } ?: SettingsCatalogConstants.SupportedLocales.first()

            SettingsChoiceChipsRow(
                title = "Per-User App Interface Language",
                subtitle = "Applies immediately via AppCompat per-app locales.",
                options = SettingsCatalogConstants.SupportedLocales,
                selectedOption = activeLocale,
                optionLabel = { it.label },
                onSelect = { option -> onSelectLocale(option.languageTag) },
            )

            val overrides = user?.languageOverrides ?: UserProfileLanguageOverrides()
            val selectedAudio = SettingsCatalogConstants.MediaLanguages.firstOrNull {
                it.isoCode == overrides.preferredAudioLanguage
            } ?: SettingsCatalogConstants.MediaLanguages.first()

            SettingsChoiceChipsRow(
                title = "Preferred Audio Language Override",
                subtitle = user?.serverAudioLanguage?.let { "Server profile default: $it" } ?: "Falls back to Jellyfin profile setting.",
                options = SettingsCatalogConstants.MediaLanguages,
                selectedOption = selectedAudio,
                optionLabel = { it.label },
                enabled = user != null,
                onSelect = { option ->
                    onUpdateLanguageOverrides { it.copy(preferredAudioLanguage = option.isoCode) }
                },
            )

            val selectedSub = SettingsCatalogConstants.MediaLanguages.firstOrNull {
                it.isoCode == overrides.preferredSubtitleLanguage
            } ?: SettingsCatalogConstants.MediaLanguages.first()

            SettingsChoiceChipsRow(
                title = "Preferred Subtitle Language Override",
                subtitle = user?.serverSubtitleLanguage?.let { "Server profile default: $it" } ?: "Falls back to Jellyfin profile setting.",
                options = SettingsCatalogConstants.MediaLanguages,
                selectedOption = selectedSub,
                optionLabel = { it.label },
                enabled = user != null,
                onSelect = { option ->
                    onUpdateLanguageOverrides { it.copy(preferredSubtitleLanguage = option.isoCode) }
                },
            )

            SettingsChoiceChipsRow(
                title = "Subtitle Selection Mode",
                options = SubtitleSelectionMode.entries,
                selectedOption = overrides.subtitleMode,
                optionLabel = { mode ->
                    when (mode) {
                        SubtitleSelectionMode.USE_USER_PROFILE -> "Use Server Profile"
                        SubtitleSelectionMode.DEFAULT -> "Default"
                        SubtitleSelectionMode.SMART -> "Smart (Foreign Audio)"
                        SubtitleSelectionMode.ONLY_FORCED -> "Only Forced"
                        SubtitleSelectionMode.ALWAYS -> "Always Play"
                        SubtitleSelectionMode.NONE -> "None (Off)"
                    }
                },
                enabled = user != null,
                onSelect = { mode ->
                    onUpdateLanguageOverrides { it.copy(subtitleMode = mode) }
                },
            )
        }

        // Saved Servers Summary
        if (state.savedServers.isNotEmpty()) {
            SettingsGroupCard(
                eyebrow = "SAVED SERVERS",
                title = "Configured Jellyfin Servers (${state.savedServers.size})",
                accentColor = SolsticePalette.TileViolet,
            ) {
                state.savedServers.forEach { saved ->
                    val isCurrent = saved.id == server?.id
                    val shape = RoundedCornerShape(12.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(
                                if (isCurrent) colorScheme.primaryContainer.copy(alpha = 0.45f)
                                else colorScheme.surfaceContainer.copy(alpha = 0.6f),
                                shape,
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = if (saved.isOnline == false) Icons.Rounded.CloudOff else Icons.Rounded.CloudDone,
                            contentDescription = null,
                            tint = if (saved.isOnline == false) colorScheme.error else extended.success,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = saved.name,
                                style = SolsticeTheme.typography.titleMedium,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = saved.url,
                                style = SolsticeTheme.typography.labelMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isCurrent) {
                            SolsticeTechBadge(text = "ACTIVE", accentColor = colorScheme.primary)
                        } else if (!saved.version.isNullOrBlank()) {
                            SolsticeTechBadge(text = "v${saved.version}")
                        }
                    }
                }
            }
        }
    }
}

// =================================================================================================
// 9. SEERR / JELLYSEERR
// =================================================================================================

@Composable
fun SeerrSettingsSection(
    state: SettingsUiState,
    onUpdateLocalSeerr: ((SeerrConfig) -> SeerrConfig) -> Unit,
    onTestAndSave: (String, SeerrAuthMode, String, String, Boolean, Boolean) -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val config = state.seerrConfig
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    var serverUrl by remember(config.serverUrl) { mutableStateOf(config.serverUrl) }
    var authMode by remember(config.authMode) { mutableStateOf(config.authMode) }
    var usernameOrEmail by remember(config.username) { mutableStateOf(config.username.orEmpty()) }
    var passwordOrApiKey by remember { mutableStateOf("") }
    var pluginAutoSync by remember(config.isPluginManaged) { mutableStateOf(config.isPluginManaged) }
    var cacheImagesProxy by remember(config.cacheImagesProxy) { mutableStateOf(config.cacheImagesProxy) }

    LaunchedEffect(config.serverUrl, config.authMode, config.username, config.isPluginManaged, config.cacheImagesProxy) {
        if (config.serverUrl.isNotBlank()) serverUrl = config.serverUrl
        authMode = config.authMode
        config.username?.takeIf { it.isNotBlank() }?.let { usernameOrEmail = it }
        pluginAutoSync = config.isPluginManaged
        cacheImagesProxy = config.cacheImagesProxy
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsGroupCard(
            eyebrow = "DISCOVER & REQUESTS",
            title = "Seerr / Jellyseerr Integration",
            subtitle = "Connect Overseerr, Jellyseerr, or Seerr for trending discovery, Rotten Tomatoes scores, and 1-click 4K/Radarr/Sonarr requests.",
            accentColor = SolsticePalette.TileOrchid,
        ) {
            // Connection status pill row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(colorScheme.surfaceContainer)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = if (config.enabled) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (config.enabled) extended.success else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = if (config.enabled) "Connected" else "Not Connected",
                            style = SolsticeTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = config.serverUrl.ifBlank { "Configure server URL and authentication below" },
                            style = SolsticeTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
                SolsticeTechBadge(
                    text = config.authMode.displayLabel(),
                    accentColor = if (config.enabled) SolsticePalette.TileOrchid else null,
                )
            }

            SettingsToggleRow(
                title = "Companion Plugin Auto-Sync",
                subtitle = "Automatically pulls Seerr server configuration from the Wholphin Companion Jellyfin plugin.",
                icon = Icons.Rounded.CloudSync,
                checked = pluginAutoSync,
                onCheckedChange = { enabled ->
                    pluginAutoSync = enabled
                    if (enabled) authMode = SeerrAuthMode.COMPANION_PLUGIN
                    onUpdateLocalSeerr { it.copy(isPluginManaged = enabled) }
                },
            )

            SettingsToggleRow(
                title = "Proxy TMDB Images Through Seerr",
                subtitle = "Uses {seerrUrl}/imageproxy/tmdb for environments where TMDB is blocked or cached locally.",
                checked = cacheImagesProxy,
                onCheckedChange = { enabled ->
                    cacheImagesProxy = enabled
                    onUpdateLocalSeerr { it.copy(cacheImagesProxy = enabled) }
                },
            )

            SettingsChoiceChipsRow(
                title = "Authentication Mode",
                subtitle = "Supports all 4 Wholphin Seerr authentication flows.",
                options = listOf(
                    SeerrAuthMode.JELLYFIN,
                    SeerrAuthMode.LOCAL,
                    SeerrAuthMode.API_KEY,
                    SeerrAuthMode.COMPANION_PLUGIN,
                ),
                selectedOption = authMode,
                optionLabel = { it.displayLabel() },
                onSelect = { selected ->
                    authMode = selected
                    if (selected == SeerrAuthMode.COMPANION_PLUGIN) {
                        pluginAutoSync = true
                    }
                },
            )

            if (authMode != SeerrAuthMode.COMPANION_PLUGIN) {
                SolsticeTextField(
                    value = serverUrl,
                    onValueChange = { serverUrl = it },
                    label = "Seerr / Jellyseerr Server URL",
                    placeholder = "https://requests.yourdomain.com",
                    keyboardType = KeyboardType.Uri,
                )

                when (authMode) {
                    SeerrAuthMode.API_KEY -> {
                        SolsticeTextField(
                            value = passwordOrApiKey,
                            onValueChange = { passwordOrApiKey = it },
                            label = "Seerr API Key",
                            placeholder = "Paste X-Api-Key from Seerr Settings -> General",
                            isPassword = true,
                        )
                    }
                    SeerrAuthMode.LOCAL -> {
                        SolsticeTextField(
                            value = usernameOrEmail,
                            onValueChange = { usernameOrEmail = it },
                            label = "Seerr Account Email",
                            placeholder = "you@example.com",
                            keyboardType = KeyboardType.Email,
                        )
                        SolsticeTextField(
                            value = passwordOrApiKey,
                            onValueChange = { passwordOrApiKey = it },
                            label = "Seerr Password",
                            isPassword = true,
                        )
                    }
                    SeerrAuthMode.JELLYFIN -> {
                        SolsticeTextField(
                            value = usernameOrEmail,
                            onValueChange = { usernameOrEmail = it },
                            label = "Jellyfin Username",
                            placeholder = state.activeUser?.name ?: "username",
                        )
                        SolsticeTextField(
                            value = passwordOrApiKey,
                            onValueChange = { passwordOrApiKey = it },
                            label = "Jellyfin Password",
                            isPassword = true,
                        )
                    }
                    SeerrAuthMode.COMPANION_PLUGIN -> Unit
                }
            }

            if (!state.seerrStatusMessage.isNullOrBlank()) {
                SettingsBannerBar(
                    banner = SettingsBanner(
                        message = state.seerrStatusMessage,
                        isError = state.seerrStatusIsError,
                    ),
                    onDismiss = {},
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SolsticePrimaryPillButton(
                    text = if (state.isSavingSeerr) "Testing Connection..." else "Test Connection & Save",
                    icon = Icons.Rounded.Key,
                    enabled = !state.isSavingSeerr,
                    onClick = {
                        onTestAndSave(
                            serverUrl,
                            authMode,
                            usernameOrEmail,
                            passwordOrApiKey,
                            pluginAutoSync,
                            cacheImagesProxy,
                        )
                    },
                )
                if (config.enabled || config.serverUrl.isNotBlank()) {
                    SolsticeGlassPillButton(
                        text = "Disconnect",
                        icon = Icons.Rounded.LinkOff,
                        enabled = !state.isSavingSeerr,
                        onClick = onDisconnect,
                    )
                }
            }
        }
    }
}

// =================================================================================================
// 10. SYSTEM & UPDATES
// =================================================================================================

@Composable
fun SystemAndUpdatesSettingsSection(
    state: SettingsUiState,
    onCheckForUpdates: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    onClearCache: () -> Unit,
    onRequestResetPreferences: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onUpdateSystem: ((SystemPreferences) -> SystemPreferences) -> Unit,
    onUpdateMusic: ((MusicPreferences) -> MusicPreferences) -> Unit,
    onUpdatePhoto: ((PhotoPreferences) -> PhotoPreferences) -> Unit,
    onUpdateSearch: ((SearchPreferences) -> SearchPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val system = state.preferences.system
    val music = state.preferences.music
    val photo = state.preferences.photo
    val search = state.preferences.search
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    var updateUrlDraft by remember(system.updateUrl) { mutableStateOf(system.updateUrl) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // 1. GitHub Releases Self-Updater (`prashkr24/solstice`)
        SettingsGroupCard(
            eyebrow = "GITHUB RELEASES • PRASHKR24/SOLSTICE",
            title = "App Updates & Release Notes",
            subtitle = "Checks GitHub Releases for new Solstice TV & Phone builds.",
            accentColor = SolsticePalette.TileCyan,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Solstice for Jellyfin",
                        style = SolsticeTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                    )
                    Text(
                        text = state.updateStatusMessage ?: "Repository: github.com/prashkr24/solstice",
                        style = SolsticeTheme.typography.bodyMedium,
                        color = if (state.updateStatusIsError) colorScheme.error else colorScheme.onSurfaceVariant,
                    )
                }
                SolsticePrimaryPillButton(
                    text = if (state.isCheckingUpdate) "Checking..." else "Check for Updates",
                    icon = Icons.Rounded.SystemUpdate,
                    enabled = !state.isCheckingUpdate,
                    onClick = onCheckForUpdates,
                )
            }

            state.updateRelease?.let { release ->
                val shape = RoundedCornerShape(16.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(colorScheme.surfaceContainer, shape)
                        .border(
                            width = 1.dp,
                            color = if (release.isNewerThanInstalled) colorScheme.primary else extended.glassBorder,
                            shape = shape,
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = release.versionName.ifBlank { release.versionTag },
                                style = SolsticeTheme.typography.titleLarge,
                                color = colorScheme.onBackground,
                            )
                            val publishedAt = release.publishedAtIso
                            if (!publishedAt.isNullOrBlank()) {
                                Text(
                                    text = "Published ${publishedAt.take(10)}",
                                    style = SolsticeTheme.typography.labelMedium,
                                    color = colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        SolsticeTechBadge(
                            text = if (release.isNewerThanInstalled) "UPDATE AVAILABLE" else "UP TO DATE",
                            accentColor = if (release.isNewerThanInstalled) colorScheme.primary else extended.success,
                        )
                    }

                    if (release.releaseNotesMarkdown.isNotBlank()) {
                        Text(
                            text = release.releaseNotesMarkdown,
                            style = SolsticeTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 8,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    val downloadUrl = release.downloadUrl
                    if (!downloadUrl.isNullOrBlank()) {
                        SolsticePrimaryPillButton(
                            text = "Download Release APK",
                            icon = Icons.Rounded.Download,
                            onClick = { onOpenDownloadUrl(downloadUrl) },
                        )
                    }
                }
            }

            SettingsToggleRow(
                title = "Auto-Check for Updates",
                subtitle = "Checks for new Solstice GitHub releases on launch (12-hour cooldown).",
                checked = system.autoCheckForUpdates,
                onCheckedChange = { enabled -> onUpdateSystem { it.copy(autoCheckForUpdates = enabled) } },
            )

            SolsticeTextField(
                value = updateUrlDraft,
                onValueChange = {
                    updateUrlDraft = it
                    onUpdateSystem { s -> s.copy(updateUrl = it) }
                },
                label = "GitHub Releases Feed URL",
                placeholder = "https://api.github.com/repos/prashkr24/solstice/releases/latest",
                keyboardType = KeyboardType.Uri,
            )
        }

        // 2. Android TV & System Integrations
        SettingsGroupCard(
            eyebrow = "ANDROID TV & SYSTEM",
            title = "Launcher Sync, Voice Search & Telemetry",
            accentColor = SolsticePalette.TileCyan,
        ) {
            SettingsToggleRow(
                title = "Android TV Watch Next Sync",
                subtitle = "Publishes Continue Watching & Next Up to the Android TV Home launcher row.",
                icon = Icons.Rounded.Tv,
                checked = system.watchNextSyncEnabled,
                onCheckedChange = { enabled -> onUpdateSystem { it.copy(watchNextSyncEnabled = enabled) } },
            )

            SettingsToggleRow(
                title = "Global Voice Search Indexing",
                subtitle = "Enables Google Assistant / Android TV voice search queries into Solstice.",
                icon = Icons.Rounded.Mic,
                checked = system.globalVoiceSearchEnabled,
                onCheckedChange = { enabled -> onUpdateSystem { it.copy(globalVoiceSearchEnabled = enabled) } },
            )

            SettingsToggleRow(
                title = "Send Crash Reports to Jellyfin Server",
                subtitle = "Uploads crash diagnostics strictly to your own Jellyfin server (zero third-party telemetry).",
                checked = system.sendCrashReports,
                onCheckedChange = { enabled -> onUpdateSystem { it.copy(sendCrashReports = enabled) } },
            )

            SettingsToggleRow(
                title = "Verbose Debug Logging",
                subtitle = "Captures detailed Media3, MPV, and Jellyfin SDK logs in the Diagnostics viewer.",
                checked = system.verboseLogging,
                onCheckedChange = { enabled -> onUpdateSystem { it.copy(verboseLogging = enabled) } },
            )
        }

        // 3. Music, Photos & Search Defaults (100% AppPreferences Parity)
        SettingsGroupCard(
            eyebrow = "MEDIA & SEARCH PREFERENCES",
            title = "Music, Photo Slideshow & Search Defaults",
            accentColor = SolsticePalette.TileCyan,
        ) {
            SettingsToggleRow(
                title = "Music: Background Audio Playback",
                subtitle = "Continues music playback with persistent MediaSession controls while browsing or locked.",
                checked = music.backgroundAudioEnabled,
                onCheckedChange = { enabled -> onUpdateMusic { it.copy(backgroundAudioEnabled = enabled) } },
            )
            SettingsToggleRow(
                title = "Music: Show Synced Lyrics & Album Art",
                checked = music.showLyrics && music.showAlbumCover,
                onCheckedChange = { enabled -> onUpdateMusic { it.copy(showLyrics = enabled, showAlbumCover = enabled) } },
            )
            SettingsToggleRow(
                title = "Music: Show Real-Time Audio Visualizer",
                checked = music.showVisualizer,
                onCheckedChange = { enabled -> onUpdateMusic { it.copy(showVisualizer = enabled) } },
            )
            SettingsToggleRow(
                title = "Music: Rotating Artist Backdrops",
                checked = music.showBackdrop,
                onCheckedChange = { enabled -> onUpdateMusic { it.copy(showBackdrop = enabled) } },
            )

            val photoSlideSec = (photo.slideshowDurationMs / 1000L).toInt().coerceIn(1, 30)
            SettingsStepperRow(
                title = "Photo Slideshow Interval",
                valueLabel = "${photoSlideSec}s",
                progressFraction = (photoSlideSec - 1f) / 29f,
                canDecrease = photoSlideSec > 1,
                canIncrease = photoSlideSec < 30,
                onDecrease = { onUpdatePhoto { it.copy(slideshowDurationMs = (photoSlideSec - 1).coerceAtLeast(1) * 1000L) } },
                onIncrease = { onUpdatePhoto { it.copy(slideshowDurationMs = (photoSlideSec + 1).coerceAtMost(30) * 1000L) } },
            )
            SettingsToggleRow(
                title = "Play Home Videos Inside Photo Slideshows",
                checked = photo.slideshowPlayVideos,
                onCheckedChange = { enabled -> onUpdatePhoto { it.copy(slideshowPlayVideos = enabled) } },
            )

            SettingsToggleRow(
                title = "Search: Combined Relevance Results",
                subtitle = "Blend Movies, Shows, People, and Music into one relevance-ranked list instead of grouped rows.",
                checked = search.combinedResults,
                onCheckedChange = { enabled -> onUpdateSearch { it.copy(combinedResults = enabled) } },
            )
            SettingsToggleRow(
                title = "Search: Show Voice Microphone Button",
                checked = search.showVoiceSearchButton,
                onCheckedChange = { enabled -> onUpdateSearch { it.copy(showVoiceSearchButton = enabled) } },
            )
            SettingsToggleRow(
                title = "Search: Include Seerr Discover Results",
                checked = search.includeSeerrResults,
                onCheckedChange = { enabled -> onUpdateSearch { it.copy(includeSeerrResults = enabled) } },
            )
        }

        // 4. Storage, Diagnostics & Reset
        SettingsGroupCard(
            eyebrow = "STORAGE & DIAGNOSTICS",
            title = "Cache, Device Inspector & Factory Reset",
            accentColor = SolsticePalette.TileCyan,
        ) {
            SettingsStepperRow(
                title = "Image Disk Cache Size",
                subtitle = "Coil disk cache limit for posters, backdrops, and trickplay sheets (25–1000 MB).",
                valueLabel = "${system.imageDiskCacheSizeMb} MB",
                progressFraction = (system.imageDiskCacheSizeMb - 25f) / 975f,
                canDecrease = system.imageDiskCacheSizeMb > 25,
                canIncrease = system.imageDiskCacheSizeMb < 1000,
                onDecrease = {
                    onUpdateSystem { it.copy(imageDiskCacheSizeMb = (it.imageDiskCacheSizeMb - 25).coerceAtLeast(25)) }
                },
                onIncrease = {
                    onUpdateSystem { it.copy(imageDiskCacheSizeMb = (it.imageDiskCacheSizeMb + 25).coerceAtMost(1000)) }
                },
            )

            SettingsActionRow(
                title = if (state.isClearingCache) "Clearing Image & Metadata Cache..." else "Clear Image & Metadata Cache",
                subtitle = "Purges Coil disk/memory artwork and ambient palette caches.",
                icon = Icons.Rounded.CleaningServices,
                trailingBadge = "${system.imageDiskCacheSizeMb} MB max",
                enabled = !state.isClearingCache,
                onClick = onClearCache,
            )

            SettingsActionRow(
                title = "Open Diagnostics & Live Logcat",
                subtitle = "Inspect Display Modes, HDR/Audio capabilities, Native Extensions, 500-line Logcat, and Upload Logs to Server.",
                icon = Icons.Rounded.BugReport,
                trailingBadge = "DebugPage",
                onClick = onOpenDiagnostics,
            )

            SettingsActionRow(
                title = "Reset All Preferences to Defaults",
                subtitle = "Restores theme, playback, subtitles, skip segments, and system toggles (keeps saved servers & accounts).",
                icon = Icons.Rounded.RestartAlt,
                isDestructive = true,
                onClick = onRequestResetPreferences,
            )
        }
    }
}
