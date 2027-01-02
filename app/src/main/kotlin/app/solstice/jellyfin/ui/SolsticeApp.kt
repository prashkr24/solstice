package app.solstice.jellyfin.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.solstice.jellyfin.BuildConfig
import app.solstice.jellyfin.core.designsystem.adaptive.DeviceFormFactor
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.adaptive.SolsticeAdaptiveProvider
import app.solstice.jellyfin.core.designsystem.adaptive.rememberAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeBrandMark
import app.solstice.jellyfin.core.designsystem.components.SolsticeCollapsibleSideRail
import app.solstice.jellyfin.core.designsystem.components.SolsticeMobileBottomBar
import app.solstice.jellyfin.core.designsystem.components.SolsticeNavDestination
import app.solstice.jellyfin.core.designsystem.components.SolsticeTopGlassBar
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.solsticeColorSchemeFor
import app.solstice.jellyfin.core.model.AppRoute
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.NavigationStyle
import app.solstice.jellyfin.core.model.PinEntryMode
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.system.ParsedDeepLink
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/**
 * Root Solstice Compose Shell unifying Android TV (10-Foot Glass Top Pill or Collapsible Side
 * Rail) and Android Phone/Tablet (Adaptive Top Bar + Floating Bottom Nav Bar / Rail), dynamic
 * [SolsticeTheme], ambient backdrop glow, idle screensaver timer, deep links, and WebSocket
 * broadcast banners.
 */
@Composable
fun SolsticeApp(
    isInPipMode: Boolean,
    pendingDeepLink: ParsedDeepLink?,
    onDeepLinkConsumed: () -> Unit,
    lastInteractionEpochMs: Long,
    onSecureFlagChanged: (Boolean) -> Unit,
    onThemeSongUrlChanged: (url: String?, volume: ThemeSongVolume) -> Unit,
    onVideoPlaybackActiveChanged: (Boolean) -> Unit,
    onRequestPip: () -> Unit,
    viewModel: SolsticeAppViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val prefs = uiState.preferences

    var ambientBackdropUrl by remember { mutableStateOf<String?>(null) }
    val fallbackPrimary = remember(prefs.themePreset, prefs.oledTrueBlack) {
        solsticeColorSchemeFor(prefs.themePreset, prefs.oledTrueBlack).primary
    }
    val ambientGlowColor = rememberAmbientGlowColor(
        imageUrl = ambientBackdropUrl,
        fallbackColor = fallbackPrimary,
        enabled = prefs.ambientBackdropGlow,
    )

    // Activate FLAG_SECURE whenever a PIN-protected user is signed in or locked (Edge Case #21)
    LaunchedEffect(uiState.sessionState) {
        val requireSecure = when (val s = uiState.sessionState) {
            is SessionState.Authenticated -> s.user.hasPin
            is SessionState.Locked -> s.user.hasPin
            else -> false
        }
        onSecureFlagChanged(requireSecure)
    }

    // TV APK forces 10-foot TV layout even on AOSP TV boxes/projectors that omit UI_MODE_TYPE_TELEVISION.
    // Phone APK uses adaptive Phone/Tablet detection.
    val forcedFormFactor = if (BuildConfig.IS_TV_FLAVOR) DeviceFormFactor.Tv else null

    SolsticeAdaptiveProvider(
        layoutInfo = rememberAdaptiveLayoutInfo(override = forcedFormFactor),
        isInPipMode = isInPipMode,
    ) {
        SolsticeTheme(
            appearance = prefs.appearance,
            ambientGlowColor = ambientGlowColor,
        ) {
            if (uiState.sessionState is SessionState.Restoring) {
                SolsticeRestoringSplash()
            } else {
                SolsticeMainShell(
                    uiState = uiState,
                    isInPipMode = isInPipMode,
                    pendingDeepLink = pendingDeepLink,
                    onDeepLinkConsumed = onDeepLinkConsumed,
                    lastInteractionEpochMs = lastInteractionEpochMs,
                    onAmbientGlowUrlChanged = { ambientBackdropUrl = it },
                    onThemeSongUrlChanged = onThemeSongUrlChanged,
                    onVideoPlaybackActiveChanged = onVideoPlaybackActiveChanged,
                    onRequestPip = onRequestPip,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun SolsticeRestoringSplash() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SolsticeTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        SolsticeBrandMark(
            showWordmark = true,
            iconSize = 48.dp,
            wordmarkSizeSp = 36f,
        )
    }
}

@Composable
private fun SolsticeMainShell(
    uiState: SolsticeAppUiState,
    isInPipMode: Boolean,
    pendingDeepLink: ParsedDeepLink?,
    onDeepLinkConsumed: () -> Unit,
    lastInteractionEpochMs: Long,
    onAmbientGlowUrlChanged: (String?) -> Unit,
    onThemeSongUrlChanged: (url: String?, volume: ThemeSongVolume) -> Unit,
    onVideoPlaybackActiveChanged: (Boolean) -> Unit,
    onRequestPip: () -> Unit,
    viewModel: SolsticeAppViewModel,
) {
    val navController = rememberNavController()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val prefs = uiState.preferences

    val startDestination = remember(uiState.sessionState) {
        when (val s = uiState.sessionState) {
            is SessionState.Authenticated -> AppRoute.Home
            is SessionState.Locked -> AppRoute.PinEntry(
                serverId = s.server.id,
                userId = s.user.id,
                mode = PinEntryMode.UNLOCK,
            )
            else -> AppRoute.Onboarding
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    var isScrolledPastHero by remember { mutableStateOf(false) }
    var isSideRailExpanded by remember { mutableStateOf(false) }
    var clockText by remember { mutableStateOf<String?>(null) }
    val homeHeroFocusRequester = remember { FocusRequester() }
    val homeFocusDownRef = remember { FocusDownHandlerRef() }
    val registerHomeFocusDown = remember(homeFocusDownRef) {
        { handler: (() -> Boolean)? -> homeFocusDownRef.handler = handler }
    }

    // Live localized clock for TV Top Bar
    LaunchedEffect(prefs.showClock) {
        if (!prefs.showClock) {
            clockText = null
            return@LaunchedEffect
        }
        while (true) {
            clockText = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
            delay(30_000L)
        }
    }

    // Consume deep-link intents once session is authenticated (or for unauth-safe routes)
    LaunchedEffect(pendingDeepLink, uiState.sessionState) {
        val deepLink = pendingDeepLink ?: return@LaunchedEffect
        if (uiState.sessionState is SessionState.Authenticated) {
            navController.navigate(deepLink.route) {
                launchSingleTop = true
            }
            onDeepLinkConsumed()
        }
    }

    // Consume remote WebSocket navigation commands (PlayMedia, GoHome, GoToSearch, Guide)
    LaunchedEffect(Unit) {
        viewModel.remoteNavigation.collect { route ->
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    // In-App Idle Screensaver Timer (Domain 13)
    val isPlaybackOrScreensaver = currentDestination.isPlaybackOrScreensaverRoute()
    LaunchedEffect(
        lastInteractionEpochMs,
        prefs.screensaver.enabled,
        prefs.screensaver.startDelayMs,
        isPlaybackOrScreensaver,
        uiState.sessionState,
    ) {
        if (!prefs.screensaver.enabled || isPlaybackOrScreensaver ||
            uiState.sessionState !is SessionState.Authenticated
        ) {
            return@LaunchedEffect
        }
        val delayMs = prefs.screensaver.startDelayMs.coerceAtLeast(30_000L)
        delay(delayMs)
        navController.navigate(AppRoute.AmbientScreensaver) {
            launchSingleTop = true
        }
    }

    val isAuthenticated = uiState.sessionState is SessionState.Authenticated
    val authenticatedUser = (uiState.sessionState as? SessionState.Authenticated)?.user
    val showGlobalChrome = isAuthenticated && !isInPipMode && currentDestination.isPrimaryHubRoute()

    val navTargets = remember(
        uiState.libraries,
        uiState.seerrEnabled,
        uiState.isNowPlayingVisible,
        layoutInfo.isCompactPhone,
        prefs.navigationStyle,
    ) {
        buildPrimaryDestinations(
            libraries = uiState.libraries,
            seerrEnabled = uiState.seerrEnabled,
            isNowPlayingVisible = uiState.isNowPlayingVisible,
            isCompactPhone = layoutInfo.isCompactPhone,
            isSideRail = prefs.navigationStyle == NavigationStyle.COLLAPSIBLE_SIDE_RAIL && !layoutInfo.isCompactPhone,
        )
    }

    val selectedDestId = resolveSelectedDestinationId(
        destination = currentDestination,
        currentLibraryId = backStackEntry?.arguments?.getString("libraryId"),
        navTargets = navTargets,
    )

    val onSelectNavTarget: (SolsticeNavDestination) -> Unit = { target ->
        val route = resolveRouteForDestinationId(target.id, uiState.libraries)
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val useSideRail = showGlobalChrome &&
        !layoutInfo.isCompactPhone &&
        (prefs.navigationStyle == NavigationStyle.COLLAPSIBLE_SIDE_RAIL || layoutInfo.isTablet)
    val useTopGlassBar = showGlobalChrome && !useSideRail
    val useBottomMobileBar = showGlobalChrome && layoutInfo.isCompactPhone

    val primaryTabLibraryIds = remember(navTargets) {
        navTargets.mapNotNull { target ->
            target.id.takeIf { it.startsWith(DEST_LIBRARY_PREFIX) }?.removePrefix(DEST_LIBRARY_PREFIX)
        }.toSet()
    }
    val hasDiscoverTab = remember(navTargets) {
        navTargets.any { it.id == DEST_DISCOVER }
    }

    var topBarHeightPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(useTopGlassBar) {
        if (!useTopGlassBar) topBarHeightPx = 0
    }

    val statusTopInset = if (!layoutInfo.isTv) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val navBottomInset = if (!layoutInfo.isTv) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }
    val measuredTopBarDp = with(LocalDensity.current) { topBarHeightPx.toDp() }

    val isHomeRoute = currentDestination?.hasRoute<AppRoute.Home>() == true
    val topInset = when {
        useTopGlassBar -> {
            val baseline = statusTopInset + if (layoutInfo.isTv) 74.dp else 59.dp
            maxOf(baseline, measuredTopBarDp)
        }
        !layoutInfo.isTv -> statusTopInset
        else -> 0.dp
    }
    val bottomInset = when {
        useBottomMobileBar -> 0.dp // Mobile bottom bar lives in a dedicated Column slot below NavHost
        layoutInfo.isTv -> 27.dp
        else -> navBottomInset
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SolsticeTheme.colorScheme.background),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (useSideRail) {
                SolsticeCollapsibleSideRail(
                    destinations = navTargets,
                    selectedDestinationId = selectedDestId,
                    onSelectDestination = onSelectNavTarget,
                    expanded = isSideRailExpanded,
                    modifier = Modifier.onFocusChanged { focusState ->
                        isSideRailExpanded = focusState.hasFocus
                    },
                )
            }

            Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    SolsticeNavHost(
                        navController = navController,
                        startDestination = startDestination,
                        topChromeInset = topInset,
                        bottomChromeInset = bottomInset,
                        primaryTabLibraryIds = primaryTabLibraryIds,
                        hasDiscoverTab = hasDiscoverTab,
                        homeHeroFocusRequester = homeHeroFocusRequester,
                        onRegisterHomeFocusDown = registerHomeFocusDown,
                        onScrolledPastHeroChanged = { scrolled ->
                            isScrolledPastHero = scrolled
                        },
                        onAmbientGlowUrlChanged = onAmbientGlowUrlChanged,
                        onThemeSongUrlChanged = onThemeSongUrlChanged,
                        onVideoPlaybackActiveChanged = onVideoPlaybackActiveChanged,
                        onRequestPip = onRequestPip,
                        modifier = Modifier.fillMaxSize(),
                    )

                    if (useTopGlassBar) {
                        SolsticeTopGlassBar(
                            destinations = navTargets,
                            selectedDestinationId = selectedDestId,
                            onSelectDestination = onSelectNavTarget,
                            onSearchClick = { navController.navigate(AppRoute.Search()) },
                            onProfileClick = {
                                val serverId = (uiState.sessionState as? SessionState.Authenticated)?.server?.id
                                navController.navigate(AppRoute.UserSelect(serverId = serverId))
                            },
                            onSettingsClick = { navController.navigate(AppRoute.Settings()) },
                            isScrolled = !isHomeRoute || isScrolledPastHero,
                            userAvatarUrl = authenticatedUser?.avatarUrl,
                            userName = authenticatedUser?.name,
                            clockText = if (prefs.showClock) clockText else null,
                            downFocusRequester = if (isHomeRoute && !isScrolledPastHero) homeHeroFocusRequester else null,
                            onRequestFocusDown = if (isHomeRoute) {
                                {
                                    homeFocusDownRef.handler?.invoke()
                                        ?: runCatching { homeHeroFocusRequester.requestFocus() }.isSuccess
                                }
                            } else {
                                null
                            },
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .onSizeChanged { size -> topBarHeightPx = size.height },
                        )
                    }
                }

                if (useBottomMobileBar) {
                    SolsticeMobileBottomBar(
                        destinations = navTargets,
                        selectedDestinationId = selectedDestId,
                        onSelectDestination = onSelectNavTarget,
                    )
                }
            }
        }

        // Server Admin WebSocket Broadcast Message Banner (Edge Case #10)
        AnimatedVisibility(
            visible = !uiState.remoteToastMessage.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.statusBars) else Modifier)
                .padding(top = if (layoutInfo.isTv) 32.dp else 12.dp, start = 24.dp, end = 24.dp),
        ) {
            val extended = SolsticeTheme.extended
            Box(
                modifier = Modifier
                    .background(extended.glassSurface, RoundedCornerShape(20.dp))
                    .border(1.dp, SolsticeTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
            ) {
                Text(
                    text = uiState.remoteToastMessage.orEmpty(),
                    style = SolsticeTheme.typography.titleSmall,
                    color = SolsticeTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

private class FocusDownHandlerRef {
    var handler: (() -> Boolean)? = null
}

private fun NavDestination?.isPrimaryHubRoute(): Boolean {
    if (this == null) return false
    return hasRoute<AppRoute.Home>() ||
        hasRoute<AppRoute.Library>() ||
        hasRoute<AppRoute.LiveTvGuide>() ||
        hasRoute<AppRoute.Discover>() ||
        hasRoute<AppRoute.Favorites>()
}

private fun NavDestination?.isPlaybackOrScreensaverRoute(): Boolean {
    if (this == null) return false
    return hasRoute<AppRoute.Player>() ||
        hasRoute<AppRoute.MusicPlayer>() ||
        hasRoute<AppRoute.PhotoSlideshow>() ||
        hasRoute<AppRoute.AmbientScreensaver>() ||
        hasRoute<AppRoute.Onboarding>() ||
        hasRoute<AppRoute.ServerSelect>() ||
        hasRoute<AppRoute.UserSelect>() ||
        hasRoute<AppRoute.QuickConnect>() ||
        hasRoute<AppRoute.PinEntry>()
}

private fun buildPrimaryDestinations(
    libraries: List<LibraryInfo>,
    seerrEnabled: Boolean,
    isNowPlayingVisible: Boolean,
    isCompactPhone: Boolean,
    isSideRail: Boolean,
): List<SolsticeNavDestination> = buildList {
    add(SolsticeNavDestination(id = DEST_HOME, label = "Home", icon = Icons.Rounded.Home))

    if (isSideRail) {
        add(SolsticeNavDestination(id = DEST_SEARCH, label = "Search", icon = Icons.Rounded.Search))
    }

    if (isNowPlayingVisible && !isCompactPhone) {
        add(SolsticeNavDestination(id = DEST_NOW_PLAYING, label = "Now Playing", icon = Icons.Rounded.MusicNote))
    }

    val pinnedLibs = libraries.filter { it.isPinned }.sortedBy { it.sortOrder }
    val maxLibraries = when {
        isCompactPhone -> 1
        isSideRail -> 6
        else -> 2
    }
    pinnedLibs.take(maxLibraries).forEach { lib ->
        add(
            SolsticeNavDestination(
                id = "$DEST_LIBRARY_PREFIX${lib.id}",
                label = lib.name,
                icon = iconForCollectionType(lib.collectionType),
            ),
        )
    }

    add(
        SolsticeNavDestination(
            id = DEST_LIVE_TV,
            label = "Live TV",
            icon = Icons.Rounded.LiveTv,
            isLiveIndicator = true,
        ),
    )

    if (seerrEnabled) {
        add(
            SolsticeNavDestination(
                id = DEST_DISCOVER,
                label = "Discover",
                icon = Icons.Rounded.AutoAwesome,
            ),
        )
    }

    add(
        SolsticeNavDestination(
            id = DEST_FAVORITES,
            label = "Favorites",
            icon = Icons.Rounded.Favorite,
        ),
    )

    if (isSideRail) {
        add(
            SolsticeNavDestination(
                id = DEST_SETTINGS,
                label = "Settings",
                icon = Icons.Rounded.Settings,
            ),
        )
    }
}

private fun resolveSelectedDestinationId(
    destination: NavDestination?,
    currentLibraryId: String?,
    navTargets: List<SolsticeNavDestination>,
): String {
    if (destination == null) return DEST_HOME
    return when {
        destination.hasRoute<AppRoute.Home>() -> DEST_HOME
        destination.hasRoute<AppRoute.LiveTvGuide>() -> DEST_LIVE_TV
        destination.hasRoute<AppRoute.Discover>() -> DEST_DISCOVER
        destination.hasRoute<AppRoute.Favorites>() -> DEST_FAVORITES
        destination.hasRoute<AppRoute.Search>() -> DEST_SEARCH
        destination.hasRoute<AppRoute.Settings>() -> DEST_SETTINGS
        destination.hasRoute<AppRoute.Library>() -> {
            val candidate = currentLibraryId?.let { "$DEST_LIBRARY_PREFIX$it" }
            if (candidate != null && navTargets.any { it.id == candidate }) candidate else DEST_HOME
        }
        else -> DEST_HOME
    }
}

private fun resolveRouteForDestinationId(
    id: String,
    libraries: List<LibraryInfo>,
): AppRoute = when {
    id == DEST_HOME -> AppRoute.Home
    id == DEST_SEARCH -> AppRoute.Search()
    id == DEST_NOW_PLAYING -> AppRoute.MusicPlayer()
    id == DEST_LIVE_TV -> AppRoute.LiveTvGuide()
    id == DEST_DISCOVER -> AppRoute.Discover()
    id == DEST_FAVORITES -> AppRoute.Favorites
    id == DEST_SETTINGS -> AppRoute.Settings()
    id.startsWith(DEST_LIBRARY_PREFIX) -> {
        val libId = id.removePrefix(DEST_LIBRARY_PREFIX)
        val lib = libraries.firstOrNull { it.id == libId }
        AppRoute.Library(
            libraryId = libId,
            collectionType = lib?.collectionType,
            title = lib?.name,
        )
    }
    else -> AppRoute.Home
}

private fun iconForCollectionType(collectionType: String?): ImageVector =
    when (collectionType?.lowercase()) {
        "movies" -> Icons.Rounded.Movie
        "tvshows" -> Icons.Rounded.Tv
        "music" -> Icons.Rounded.MusicNote
        "homevideos", "photos" -> Icons.Rounded.PhotoLibrary
        "livetv" -> Icons.Rounded.LiveTv
        else -> Icons.Rounded.VideoLibrary
    }

private const val DEST_HOME = "home"
private const val DEST_SEARCH = "search"
private const val DEST_NOW_PLAYING = "now_playing"
private const val DEST_LIVE_TV = "livetv"
private const val DEST_DISCOVER = "discover"
private const val DEST_FAVORITES = "favorites"
private const val DEST_SETTINGS = "settings"
private const val DEST_LIBRARY_PREFIX = "library:"
