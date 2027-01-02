package app.solstice.jellyfin.feature.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.PinEntryMode
import app.solstice.jellyfin.core.model.SettingsSection
import app.solstice.jellyfin.feature.settings.components.ProfilePinDialog
import app.solstice.jellyfin.feature.settings.components.QuickConnectAuthorizeDialog
import app.solstice.jellyfin.feature.settings.components.SettingsBannerBar
import app.solstice.jellyfin.feature.settings.components.SettingsConfirmDialog
import app.solstice.jellyfin.feature.settings.sections.AccountsAndServersSettingsSection
import app.solstice.jellyfin.feature.settings.sections.AppearanceSettingsSection
import app.solstice.jellyfin.feature.settings.sections.HomeAndLibrariesSettingsSection
import app.solstice.jellyfin.feature.settings.sections.LiveTvSettingsSection
import app.solstice.jellyfin.feature.settings.sections.PlaybackAndEnginesSettingsSection
import app.solstice.jellyfin.feature.settings.sections.ScreensaverSettingsSection
import app.solstice.jellyfin.feature.settings.sections.SeerrSettingsSection
import app.solstice.jellyfin.feature.settings.sections.SkipSegmentsSettingsSection
import app.solstice.jellyfin.feature.settings.sections.SubtitlesSettingsSection
import app.solstice.jellyfin.feature.settings.sections.SystemAndUpdatesSettingsSection
import java.io.File
import kotlinx.coroutines.delay

/**
 * Complete Solstice Settings screen covering every Wholphin & Afterlight preference category.
 *
 * - **TV, Tablet & Phone Landscape:** 2-pane split layout with frosted 280dp category rail on the
 *   left (`solsticeFocusGroup` + `focusRestorer`) and pivot-scrolled settings pane on the right,
 *   zero focus traps, and `48.dp / 27.dp` TV overscan safe areas.
 * - **Phone Portrait:** Clean grouped category index list navigating into dedicated full-screen
 *   detail panes with `BackHandler` and `>= 48.dp` touch targets.
 */
@Composable
fun SettingsScreen(
    initialSection: SettingsSection? = null,
    onNavigateBack: () -> Unit = {},
    onOpenHomeEditor: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onLaunchScreensaver: () -> Unit = {},
    onSwitchServer: () -> Unit = {},
    onSwitchUser: (serverId: String?) -> Unit = {},
    onAddServer: () -> Unit = {},
    onOpenPinEntry: ((serverId: String, userId: String, mode: PinEntryMode) -> Unit)? = null,
    onSignedOut: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val context = LocalContext.current

    val initialTarget = remember(initialSection) { initialSection.toSettingsTarget() }
    var selectedCategory by rememberSaveable(initialSection) { mutableStateOf(initialTarget.category) }
    var activeSubFocus by remember(initialSection) { mutableStateOf(initialTarget.subFocus) }
    var phoneShowingDetail by rememberSaveable(initialSection) { mutableStateOf(initialSection != null) }

    // Modal Dialog states
    var showQuickConnectDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    // Dynamically discovered Android video players & trailer handlers
    val installedExternalPlayers = remember(context) { queryInstalledVideoPlayers(context) }
    val installedTrailerApps = remember(context) { queryInstalledTrailerApps(context) }

    // Auto-dismiss non-error banners after 4.5s
    LaunchedEffect(uiState.banner) {
        val current = uiState.banner ?: return@LaunchedEffect
        if (!current.isError) {
            delay(4_500L)
            viewModel.dismissBanner()
        }
    }

    val useSplitPane = layoutInfo.isTv || layoutInfo.isTablet || layoutInfo.isLandscape

    // Handle Android Back cleanly when phone is inside a category detail pane
    BackHandler(enabled = !useSplitPane && phoneShowingDetail) {
        phoneShowingDetail = false
    }

    SolsticeAmbientCanvas(
        modifier = modifier.fillMaxSize(),
        glowColor = selectedCategory.accentHue,
        glowAlpha = 0.14f,
        enabled = uiState.preferences.ambientBackdropGlow,
    ) {
        if (useSplitPane) {
            SettingsSplitPaneLayout(
                uiState = uiState,
                selectedCategory = selectedCategory,
                subFocus = activeSubFocus,
                installedExternalPlayers = installedExternalPlayers,
                installedTrailerApps = installedTrailerApps,
                onSelectCategory = { cat ->
                    selectedCategory = cat
                    activeSubFocus = SettingsSubFocus.DEFAULT
                },
                onNavigateBack = onNavigateBack,
                onOpenHomeEditor = onOpenHomeEditor,
                onOpenDiagnostics = onOpenDiagnostics,
                onLaunchScreensaver = onLaunchScreensaver,
                onSwitchServer = onSwitchServer,
                onSwitchUser = onSwitchUser,
                onAddServer = onAddServer,
                onOpenQuickConnectDialog = {
                    viewModel.clearQuickConnectFeedback()
                    showQuickConnectDialog = true
                },
                onOpenPinAction = {
                    val user = uiState.activeUser
                    val server = uiState.activeServer
                    if (onOpenPinEntry != null && user != null && server != null) {
                        val mode = if (user.hasPin) PinEntryMode.CHANGE else PinEntryMode.CREATE
                        onOpenPinEntry(server.id, user.id, mode)
                    } else {
                        showPinDialog = true
                    }
                },
                onRequestResetPreferences = { showResetConfirmDialog = true },
                onRequestSignOut = { showSignOutConfirmDialog = true },
                onSaveMpvConfFile = { content -> writeMpvConfFile(context, content) },
                onApplyLocale = { tag ->
                    applyAppCompatLocale(tag)
                    viewModel.updateUserLocale(tag)
                },
                onOpenSystemDreamSettings = { openSystemScreensaverSettings(context) },
                onOpenDownloadUrl = { url -> openExternalUrl(context, url) },
                viewModel = viewModel,
            )
        } else {
            SettingsPhoneAdaptiveLayout(
                uiState = uiState,
                selectedCategory = selectedCategory,
                subFocus = activeSubFocus,
                showingDetail = phoneShowingDetail,
                installedExternalPlayers = installedExternalPlayers,
                installedTrailerApps = installedTrailerApps,
                onOpenCategory = { cat ->
                    selectedCategory = cat
                    activeSubFocus = SettingsSubFocus.DEFAULT
                    phoneShowingDetail = true
                },
                onBackToCategoryList = { phoneShowingDetail = false },
                onNavigateBack = onNavigateBack,
                onOpenHomeEditor = onOpenHomeEditor,
                onOpenDiagnostics = onOpenDiagnostics,
                onLaunchScreensaver = onLaunchScreensaver,
                onSwitchServer = onSwitchServer,
                onSwitchUser = onSwitchUser,
                onAddServer = onAddServer,
                onOpenQuickConnectDialog = {
                    viewModel.clearQuickConnectFeedback()
                    showQuickConnectDialog = true
                },
                onOpenPinAction = {
                    val user = uiState.activeUser
                    val server = uiState.activeServer
                    if (onOpenPinEntry != null && user != null && server != null) {
                        val mode = if (user.hasPin) PinEntryMode.CHANGE else PinEntryMode.CREATE
                        onOpenPinEntry(server.id, user.id, mode)
                    } else {
                        showPinDialog = true
                    }
                },
                onRequestResetPreferences = { showResetConfirmDialog = true },
                onRequestSignOut = { showSignOutConfirmDialog = true },
                onSaveMpvConfFile = { content -> writeMpvConfFile(context, content) },
                onApplyLocale = { tag ->
                    applyAppCompatLocale(tag)
                    viewModel.updateUserLocale(tag)
                },
                onOpenSystemDreamSettings = { openSystemScreensaverSettings(context) },
                onOpenDownloadUrl = { url -> openExternalUrl(context, url) },
                viewModel = viewModel,
            )
        }
    }

    // --- Modal Dialogs ---

    if (showQuickConnectDialog) {
        QuickConnectAuthorizeDialog(
            isSubmitting = uiState.isSubmittingQuickConnect,
            feedbackMessage = uiState.quickConnectFeedback,
            feedbackIsError = uiState.quickConnectFeedbackIsError,
            onAuthorize = viewModel::authorizeQuickConnect,
            onDismiss = { showQuickConnectDialog = false },
        )
    }

    if (showPinDialog) {
        val activeUser = uiState.activeUser
        if (activeUser != null) {
            ProfilePinDialog(
                userName = activeUser.name,
                hasExistingPin = activeUser.hasPin,
                onSavePin = { pin -> viewModel.setProfilePin(pin) },
                onDismiss = { showPinDialog = false },
            )
        }
    }

    if (showResetConfirmDialog) {
        SettingsConfirmDialog(
            title = "Reset All Preferences?",
            message = "This resets Appearance, Playback, Subtitles, Skip Segments, Screensaver, Live TV, and System preferences back to Solstice defaults. Your saved servers and accounts remain untouched.",
            confirmLabel = "Reset Defaults",
            isDestructive = true,
            onConfirm = viewModel::resetPreferencesToDefaults,
            onDismiss = { showResetConfirmDialog = false },
        )
    }

    if (showSignOutConfirmDialog) {
        val isDemo = uiState.isDemoMode
        SettingsConfirmDialog(
            title = if (isDemo) "Exit Demo Cinema?" else "Sign Out of ${uiState.activeUser?.name ?: "Solstice"}?",
            message = if (isDemo) {
                "Leaves Demo Cinema mode and returns to server setup so you can connect your own Jellyfin server."
            } else {
                "Signs out the current profile on this device."
            },
            confirmLabel = if (isDemo) "Exit Demo" else "Sign Out",
            isDestructive = !isDemo,
            onConfirm = { viewModel.signOutOrExitDemo(onSignedOut) },
            onDismiss = { showSignOutConfirmDialog = false },
        )
    }
}

@Composable
private fun SettingsSplitPaneLayout(
    uiState: SettingsUiState,
    selectedCategory: SettingsCategory,
    subFocus: SettingsSubFocus,
    installedExternalPlayers: List<InstalledAppOption>,
    installedTrailerApps: List<InstalledAppOption>,
    onSelectCategory: (SettingsCategory) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHomeEditor: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onLaunchScreensaver: () -> Unit,
    onSwitchServer: () -> Unit,
    onSwitchUser: (String?) -> Unit,
    onAddServer: () -> Unit,
    onOpenQuickConnectDialog: () -> Unit,
    onOpenPinAction: () -> Unit,
    onRequestResetPreferences: () -> Unit,
    onRequestSignOut: () -> Unit,
    onSaveMpvConfFile: (String) -> Unit,
    onApplyLocale: (String?) -> Unit,
    onOpenSystemDreamSettings: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    val railRequesters = remember {
        SettingsCategory.entries.associateWith { FocusRequester() }
    }
    val detailPaneFocusRequester = remember { FocusRequester() }
    val detailListState = rememberLazyListState()

    // Deterministic entry focus on TV to active category rail item
    LaunchedEffect(Unit) {
        if (layoutInfo.isTv) {
            runCatching { railRequesters[selectedCategory]?.requestFocus() }
        }
    }

    // Reset detail scroll to top when switching categories
    LaunchedEffect(selectedCategory) {
        detailListState.scrollToItem(0)
    }

    val safeH = layoutInfo.horizontalSafePadding
    val safeV = layoutInfo.verticalSafePadding

    Row(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (!layoutInfo.isTv) {
                    Modifier
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.navigationBars)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = safeH, vertical = safeV),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Left Category Rail (`280.dp` frosted glass pane with focusRestorer)
        val railShape = RoundedCornerShape(22.dp)
        Column(
            modifier = Modifier
                .width(if (layoutInfo.isTv) 286.dp else 264.dp)
                .fillMaxHeight()
                .clip(railShape)
                .background(extended.glassSurface, railShape)
                .border(1.dp, extended.glassBorder, railShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SolsticeCircularGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onNavigateBack,
                    size = 40.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    SolsticeSectionHeader(title = "Settings", accentPeriod = true)
                }
            }

            if (uiState.isDemoMode) {
                SolsticeTechBadge(
                    text = "DEMO CINEMA MODE",
                    accentColor = extended.warning,
                )
            }

            val activeRailFallback = railRequesters[selectedCategory] ?: FocusRequester.Default

            ProvideSolsticePivotScroll(parentFraction = 0.35f) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .solsticeFocusGroup(fallback = activeRailFallback),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 14.dp, start = 2.dp, end = 2.dp),
                    ) {
                        items(SettingsCategory.entries, key = { it.name }) { category ->
                            val isSelected = category == selectedCategory
                            val itemRequester = railRequesters.getValue(category)
                            SettingsRailItem(
                                category = category,
                                selected = isSelected,
                                onClick = { onSelectCategory(category) },
                                onFocusGained = {
                                    if (layoutInfo.isTv && !isSelected) {
                                        onSelectCategory(category)
                                    }
                                },
                                modifier = Modifier
                                    .focusRequester(itemRequester)
                                    .focusProperties {
                                        right = detailPaneFocusRequester
                                    },
                            )
                        }
                    }
                    // Soft bottom fade gradient so scrolling rail items never flat-slice at the edge
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(18.dp)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, extended.glassSurface),
                                ),
                            ),
                    )
                }
            }

            // Quick Diagnostics shortcut pinned at rail footer
            SolsticeGlassPillButton(
                text = "Device Diagnostics",
                icon = Icons.Rounded.BugReport,
                height = 42.dp,
                onClick = onOpenDiagnostics,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Right Focusable Settings Detail Pane
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Category Title Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(selectedCategory.accentHue.copy(alpha = 0.16f))
                            .border(1.dp, selectedCategory.accentHue.copy(alpha = 0.45f), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = selectedCategory.icon,
                            contentDescription = null,
                            tint = selectedCategory.accentHue,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Column {
                        Text(
                            text = selectedCategory.title,
                            style = SolsticeTheme.typography.headlineMedium,
                            color = colorScheme.onBackground,
                        )
                        Text(
                            text = selectedCategory.shortSubtitle,
                            style = SolsticeTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = uiState.banner != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(180)),
            ) {
                uiState.banner?.let { banner ->
                    SettingsBannerBar(
                        banner = banner,
                        onDismiss = viewModel::dismissBanner,
                    )
                }
            }

            ProvideSolsticePivotScroll(parentFraction = 0.28f) {
                LazyColumn(
                    state = detailListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .focusRequester(detailPaneFocusRequester)
                        .solsticeFocusGroup(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 56.dp, start = 4.dp, end = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = selectedCategory.name) {
                        SettingsCategoryContent(
                            category = selectedCategory,
                            subFocus = subFocus,
                            uiState = uiState,
                            installedExternalPlayers = installedExternalPlayers,
                            installedTrailerApps = installedTrailerApps,
                            onOpenHomeEditor = onOpenHomeEditor,
                            onOpenDiagnostics = onOpenDiagnostics,
                            onLaunchScreensaver = onLaunchScreensaver,
                            onSwitchServer = onSwitchServer,
                            onSwitchUser = onSwitchUser,
                            onAddServer = onAddServer,
                            onOpenQuickConnectDialog = onOpenQuickConnectDialog,
                            onOpenPinAction = onOpenPinAction,
                            onRequestResetPreferences = onRequestResetPreferences,
                            onRequestSignOut = onRequestSignOut,
                            onSaveMpvConfFile = onSaveMpvConfFile,
                            onApplyLocale = onApplyLocale,
                            onOpenSystemDreamSettings = onOpenSystemDreamSettings,
                            onOpenDownloadUrl = onOpenDownloadUrl,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPhoneAdaptiveLayout(
    uiState: SettingsUiState,
    selectedCategory: SettingsCategory,
    subFocus: SettingsSubFocus,
    showingDetail: Boolean,
    installedExternalPlayers: List<InstalledAppOption>,
    installedTrailerApps: List<InstalledAppOption>,
    onOpenCategory: (SettingsCategory) -> Unit,
    onBackToCategoryList: () -> Unit,
    onNavigateBack: () -> Unit,
    onOpenHomeEditor: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onLaunchScreensaver: () -> Unit,
    onSwitchServer: () -> Unit,
    onSwitchUser: (String?) -> Unit,
    onAddServer: () -> Unit,
    onOpenQuickConnectDialog: () -> Unit,
    onOpenPinAction: () -> Unit,
    onRequestResetPreferences: () -> Unit,
    onRequestSignOut: () -> Unit,
    onSaveMpvConfFile: (String) -> Unit,
    onApplyLocale: (String?) -> Unit,
    onOpenSystemDreamSettings: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        // Compact Phone Top Bar (frosted glass surface seamlessly fills behind status bar / cutout)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(extended.glassSurface)
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SolsticeCircularGlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = if (showingDetail) "Back to categories" else "Back",
                onClick = { if (showingDetail) onBackToCategoryList() else onNavigateBack() },
                size = 44.dp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (showingDetail) selectedCategory.title else "Settings.",
                    style = SolsticeTheme.typography.headlineMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (showingDetail) {
                    Text(
                        text = selectedCategory.shortSubtitle,
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (!showingDetail) {
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.BugReport,
                    contentDescription = "Diagnostics",
                    onClick = onOpenDiagnostics,
                    size = 44.dp,
                )
            }
        }

        AnimatedVisibility(visible = uiState.banner != null) {
            uiState.banner?.let { banner ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    SettingsBannerBar(banner = banner, onDismiss = viewModel::dismissBanner)
                }
            }
        }

        AnimatedContent(
            targetState = showingDetail,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "PhoneSettingsPane",
            modifier = Modifier.weight(1f),
        ) { isDetail ->
            if (!isDetail) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = navBottomInset + 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(SettingsCategory.entries, key = { it.name }) { category ->
                        PhoneCategoryCard(
                            category = category,
                            onClick = { onOpenCategory(category) },
                        )
                    }
                    item(key = "phone_diagnostics_footer") {
                        Spacer(modifier = Modifier.height(6.dp))
                        SolsticeGlassPillButton(
                            text = "Device Diagnostics & 500-Line Logcat",
                            icon = Icons.Rounded.BugReport,
                            onClick = onOpenDiagnostics,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = navBottomInset + 28.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(key = selectedCategory.name) {
                        SettingsCategoryContent(
                            category = selectedCategory,
                            subFocus = subFocus,
                            uiState = uiState,
                            installedExternalPlayers = installedExternalPlayers,
                            installedTrailerApps = installedTrailerApps,
                            onOpenHomeEditor = onOpenHomeEditor,
                            onOpenDiagnostics = onOpenDiagnostics,
                            onLaunchScreensaver = onLaunchScreensaver,
                            onSwitchServer = onSwitchServer,
                            onSwitchUser = onSwitchUser,
                            onAddServer = onAddServer,
                            onOpenQuickConnectDialog = onOpenQuickConnectDialog,
                            onOpenPinAction = onOpenPinAction,
                            onRequestResetPreferences = onRequestResetPreferences,
                            onRequestSignOut = onRequestSignOut,
                            onSaveMpvConfFile = onSaveMpvConfFile,
                            onApplyLocale = onApplyLocale,
                            onOpenSystemDreamSettings = onOpenSystemDreamSettings,
                            onOpenDownloadUrl = onOpenDownloadUrl,
                            viewModel = viewModel,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsRailItem(
    category: SettingsCategory,
    selected: Boolean,
    onClick: () -> Unit,
    onFocusGained: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(13.dp)

    val bg by animateColorAsState(
        targetValue = when {
            isFocused -> colorScheme.primary
            selected -> colorScheme.primaryContainer
            else -> Color.Transparent
        },
        animationSpec = tween(150),
        label = "RailItemBg",
    )

    val titleColor = when {
        isFocused -> colorScheme.onPrimary
        selected -> colorScheme.onPrimaryContainer
        else -> colorScheme.onSurface
    }
    val iconTint = when {
        isFocused -> colorScheme.onPrimary
        selected -> colorScheme.primary
        else -> category.accentHue
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 42.dp)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                onFocusChanged = { focused -> if (focused) onFocusGained() },
                focusedScale = 1.02f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Tab,
                interactionSource = interactionSource,
            )
            .clip(shape)
            .background(bg, shape)
            .semantics { this.selected = selected }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = category.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp),
        )
        Text(
            text = category.title,
            style = SolsticeTheme.typography.titleSmall.copy(
                fontWeight = if (selected || isFocused) FontWeight.ExtraBold else FontWeight.SemiBold,
            ),
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected && !isFocused) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primary),
            )
        }
    }
}

@Composable
private fun PhoneCategoryCard(
    category: SettingsCategory,
    onClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 68.dp)
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.02f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Button,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(category.accentHue.copy(alpha = 0.16f))
                .border(1.dp, category.accentHue.copy(alpha = 0.4f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = category.accentHue,
                modifier = Modifier.size(22.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = category.title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
            )
            Text(
                text = category.shortSubtitle,
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun SettingsCategoryContent(
    category: SettingsCategory,
    subFocus: SettingsSubFocus,
    uiState: SettingsUiState,
    installedExternalPlayers: List<InstalledAppOption>,
    installedTrailerApps: List<InstalledAppOption>,
    onOpenHomeEditor: () -> Unit,
    onOpenDiagnostics: () -> Unit,
    onLaunchScreensaver: () -> Unit,
    onSwitchServer: () -> Unit,
    onSwitchUser: (String?) -> Unit,
    onAddServer: () -> Unit,
    onOpenQuickConnectDialog: () -> Unit,
    onOpenPinAction: () -> Unit,
    onRequestResetPreferences: () -> Unit,
    onRequestSignOut: () -> Unit,
    onSaveMpvConfFile: (String) -> Unit,
    onApplyLocale: (String?) -> Unit,
    onOpenSystemDreamSettings: () -> Unit,
    onOpenDownloadUrl: (String) -> Unit,
    viewModel: SettingsViewModel,
) {
    when (category) {
        SettingsCategory.APPEARANCE -> AppearanceSettingsSection(
            state = uiState,
            subFocus = subFocus,
            installedTrailerApps = installedTrailerApps,
            onUpdateAppearance = viewModel::updateAppearance,
            onUpdateCardBadges = viewModel::updateCardBadges,
        )
        SettingsCategory.HOME_AND_LIBRARIES -> HomeAndLibrariesSettingsSection(
            state = uiState,
            onOpenHomeEditor = onOpenHomeEditor,
            onSelectSyncSource = viewModel::updateHomeSyncSource,
            onToggleLibraryPinned = viewModel::toggleLibraryPinned,
            onMoveLibrary = viewModel::moveLibrary,
            onRestoreNextUp = viewModel::restoreToNextUp,
            onRefreshRemovedNextUp = viewModel::refreshRemovedNextUp,
            onUpdateHome = viewModel::updateHome,
        )
        SettingsCategory.PLAYBACK_AND_ENGINES -> PlaybackAndEnginesSettingsSection(
            state = uiState,
            subFocus = subFocus,
            installedExternalPlayers = installedExternalPlayers,
            onUpdatePlayback = viewModel::updatePlayback,
            onUpdateExoOverrides = viewModel::updateExoOverrides,
            onUpdateRefreshRateMode = viewModel::updateRefreshRateMode,
            onUpdateResolutionSwitching = viewModel::updateResolutionSwitching,
            onSetForceSdr = viewModel::setForceSdr,
            onUpdateMpv = viewModel::updateMpv,
            onSaveMpvConfFile = onSaveMpvConfFile,
            onUpdateExperimental = viewModel::updateExperimental,
        )
        SettingsCategory.SKIP_SEGMENTS -> SkipSegmentsSettingsSection(
            state = uiState,
            onUpdateSkipSegment = viewModel::updateSkipSegment,
            onApplyPreset = viewModel::applySkipPreset,
            onUpdatePlayback = viewModel::updatePlayback,
        )
        SettingsCategory.SUBTITLES -> SubtitlesSettingsSection(
            state = uiState,
            initialHdrTab = subFocus == SettingsSubFocus.HDR_SUBTITLES,
            onToggleSeparateHdr = viewModel::setSeparateHdrSubtitleStyle,
            onUpdateSubtitleStyle = viewModel::updateSubtitleStyle,
            onResetSubtitleStyle = viewModel::resetSubtitleStyle,
            onUpdateExoOverrides = viewModel::updateExoOverrides,
        )
        SettingsCategory.LIVE_TV -> LiveTvSettingsSection(
            state = uiState,
            onUpdateLiveTv = viewModel::updateLiveTv,
        )
        SettingsCategory.SCREENSAVER -> ScreensaverSettingsSection(
            state = uiState,
            onUpdateScreensaver = viewModel::updateScreensaver,
            onLaunchScreensaverNow = onLaunchScreensaver,
            onOpenSystemDreamSettings = onOpenSystemDreamSettings,
        )
        SettingsCategory.ACCOUNTS_AND_SERVERS -> AccountsAndServersSettingsSection(
            state = uiState,
            subFocus = subFocus,
            onSwitchServer = onSwitchServer,
            onSwitchUser = onSwitchUser,
            onAddServer = onAddServer,
            onOpenQuickConnectDialog = onOpenQuickConnectDialog,
            onOpenPinDialog = onOpenPinAction,
            onSetRequireLogin = viewModel::setRequireLogin,
            onUpdateAutoSignIn = { enabled ->
                viewModel.updateSystem { it.copy(signInAutomatically = enabled) }
            },
            onSelectLocale = onApplyLocale,
            onUpdateLanguageOverrides = viewModel::updateUserLanguageOverrides,
            onSignOutOrExitDemo = onRequestSignOut,
        )
        SettingsCategory.SEERR -> SeerrSettingsSection(
            state = uiState,
            onUpdateLocalSeerr = viewModel::updateSeerrLocalFlags,
            onTestAndSave = viewModel::testAndSaveSeerr,
            onDisconnect = viewModel::disconnectSeerr,
        )
        SettingsCategory.SYSTEM_AND_UPDATES -> SystemAndUpdatesSettingsSection(
            state = uiState,
            onCheckForUpdates = viewModel::checkForUpdates,
            onOpenDownloadUrl = onOpenDownloadUrl,
            onClearCache = viewModel::clearImageAndMetadataCache,
            onRequestResetPreferences = onRequestResetPreferences,
            onOpenDiagnostics = onOpenDiagnostics,
            onUpdateSystem = viewModel::updateSystem,
            onUpdateMusic = viewModel::updateMusic,
            onUpdatePhoto = viewModel::updatePhoto,
            onUpdateSearch = viewModel::updateSearch,
        )
    }
}

// --- Platform Integration Helpers ---

private fun applyAppCompatLocale(languageTag: String?) {
    val locales = if (languageTag.isNullOrBlank()) {
        LocaleListCompat.getEmptyLocaleList()
    } else {
        LocaleListCompat.forLanguageTags(languageTag)
    }
    runCatching {
        AppCompatDelegate.setApplicationLocales(locales)
    }
}

private fun writeMpvConfFile(context: Context, content: String) {
    runCatching {
        val file = File(context.filesDir, "mpv.conf")
        if (content.isBlank()) {
            if (file.exists()) file.delete()
        } else {
            file.writeText(content)
        }
    }
}

private fun openSystemScreensaverSettings(context: Context) {
    val candidates = listOf(
        Intent(Settings.ACTION_DREAM_SETTINGS),
        Intent(Settings.ACTION_DISPLAY_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )
    for (intent in candidates) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { context.startActivity(intent) }.isSuccess) {
            return
        }
    }
}

private fun openExternalUrl(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}

private fun queryInstalledVideoPlayers(context: Context): List<InstalledAppOption> =
    runCatching {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse("http://localhost/video.mp4"), "video/*")
        }
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { resolveInfo ->
                val label = resolveInfo.loadLabel(pm)?.toString().orEmpty()
                    .ifBlank { resolveInfo.activityInfo.packageName }
                val component = "${resolveInfo.activityInfo.packageName}/${resolveInfo.activityInfo.name}"
                InstalledAppOption(label = label, componentIdentifier = component)
            }
            .distinctBy { it.componentIdentifier }
    }.getOrDefault(emptyList())

private fun queryInstalledTrailerApps(context: Context): List<InstalledAppOption> {
    val base = listOf(InstalledAppOption("System Default", ""))
    val discovered = runCatching {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube://dQw4w9WgXcQ"))
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            .filter { it.activityInfo.packageName != context.packageName }
            .map { resolveInfo ->
                val label = resolveInfo.loadLabel(pm)?.toString().orEmpty()
                    .ifBlank { resolveInfo.activityInfo.packageName }
                val component = "${resolveInfo.activityInfo.packageName}/${resolveInfo.activityInfo.name}"
                InstalledAppOption(label = label, componentIdentifier = component)
            }
            .distinctBy { it.componentIdentifier }
    }.getOrDefault(emptyList())
    return base + discovered
}
