package app.solstice.jellyfin.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeDiscoveryTile
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeHeroStage
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeSquareCard
import app.solstice.jellyfin.core.designsystem.components.formatEpisodeCode
import app.solstice.jellyfin.core.designsystem.components.formatRemainingRuntime
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.components.toSolsticeHeroItem
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.HomeRowData
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType

@Composable
fun HomeRoute(
    onItemClick: (itemId: String, mediaType: MediaType) -> Unit,
    onPlayItem: (itemId: String, startPositionMs: Long?) -> Unit,
    onOpenLibrary: (libraryId: String, collectionType: String?, title: String?) -> Unit,
    onOpenLiveTv: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenHomeEditor: () -> Unit,
    modifier: Modifier = Modifier,
    topChromeInset: Dp = 68.dp,
    bottomChromeInset: Dp = 24.dp,
    onScrolledPastHeroChanged: ((Boolean) -> Unit)? = null,
    onAmbientGlowUrlChanged: ((String?) -> Unit)? = null,
    heroPrimaryFocusRequester: FocusRequester = remember { FocusRequester() },
    onRegisterTopBarDownHandler: (((() -> Boolean)?) -> Unit)? = null,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is HomeNavEvent.OpenItemDetail -> onItemClick(event.itemId, event.mediaType)
                is HomeNavEvent.PlayItem -> onPlayItem(event.itemId, event.startPositionMs)
            }
        }
    }

    LaunchedEffect(uiState.focusedBackdropUrl) {
        onAmbientGlowUrlChanged?.invoke(uiState.focusedBackdropUrl)
    }

    HomeScreen(
        state = uiState,
        topChromeInset = topChromeInset,
        bottomChromeInset = bottomChromeInset,
        onItemClick = onItemClick,
        onPlayItem = onPlayItem,
        onOpenLibrary = onOpenLibrary,
        onOpenLiveTv = onOpenLiveTv,
        onOpenFavorites = onOpenFavorites,
        onOpenDiscover = onOpenDiscover,
        onOpenHomeEditor = onOpenHomeEditor,
        onRefresh = viewModel::refresh,
        onFocusedBackdropChanged = viewModel::onFocusedBackdropChanged,
        onToggleFavorite = viewModel::toggleFavorite,
        onToggleWatched = viewModel::toggleWatched,
        onRemoveFromNextUp = viewModel::removeFromNextUp,
        onRemoveFromContinueWatching = viewModel::removeFromContinueWatching,
        onOpenContextMenu = viewModel::openContextMenu,
        onDismissContextMenu = viewModel::dismissContextMenu,
        onSurpriseMe = viewModel::triggerSurpriseMe,
        onQuickContinue = viewModel::triggerQuickContinue,
        onScrolledPastHeroChanged = onScrolledPastHeroChanged,
        heroPrimaryFocusRequester = heroPrimaryFocusRequester,
        onRegisterTopBarDownHandler = onRegisterTopBarDownHandler,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    state: HomeUiState,
    topChromeInset: Dp,
    bottomChromeInset: Dp,
    onItemClick: (itemId: String, mediaType: MediaType) -> Unit,
    onPlayItem: (itemId: String, startPositionMs: Long?) -> Unit,
    onOpenLibrary: (libraryId: String, collectionType: String?, title: String?) -> Unit,
    onOpenLiveTv: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDiscover: () -> Unit,
    onOpenHomeEditor: () -> Unit,
    onRefresh: () -> Unit,
    onFocusedBackdropChanged: (String?) -> Unit,
    onToggleFavorite: (MediaItem) -> Unit,
    onToggleWatched: (MediaItem) -> Unit,
    onRemoveFromNextUp: (MediaItem) -> Unit,
    onRemoveFromContinueWatching: (MediaItem) -> Unit,
    onOpenContextMenu: (MediaItem, HomeRowType?) -> Unit,
    onDismissContextMenu: () -> Unit,
    onSurpriseMe: () -> Unit,
    onQuickContinue: () -> Unit,
    onScrolledPastHeroChanged: ((Boolean) -> Unit)? = null,
    heroPrimaryFocusRequester: FocusRequester = remember { FocusRequester() },
    onRegisterTopBarDownHandler: (((() -> Boolean)?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val appearance = state.preferences.appearance
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val heroPrimaryFocus = heroPrimaryFocusRequester
    val feedFocusRequester = remember { FocusRequester() }
    val heroFocusHolder = remember { HeroFocusHolder() }
    var isHeroFocused by remember { mutableStateOf(false) }
    val hasHero = state.heroItems.isNotEmpty()
    val heroPinHeightPx = with(LocalDensity.current) { 404.dp.toPx() }

    // Register deterministic TopBar DPAD_DOWN escape handler so TV focus never traps in SolsticeTopGlassBar
    DisposableEffect(onRegisterTopBarDownHandler, hasHero, heroPrimaryFocus) {
        val handler: () -> Boolean = {
            if (hasHero) {
                val heroVisible = listState.layoutInfo.visibleItemsInfo.any { it.key == "hero_stage" }
                if (heroVisible && runCatching { heroPrimaryFocus.requestFocus() }.isSuccess) {
                    true
                } else {
                    coroutineScope.launch {
                        listState.scrollToItem(0, 0)
                        withFrameNanos { }
                        runCatching { heroPrimaryFocus.requestFocus() }
                    }
                    true
                }
            } else {
                runCatching { feedFocusRequester.requestFocus() }.isSuccess
            }
        }
        onRegisterTopBarDownHandler?.invoke(handler)
        onDispose {
            onRegisterTopBarDownHandler?.invoke(null)
        }
    }

    val scrolledPastHero by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 10
        }
    }

    LaunchedEffect(scrolledPastHero) {
        onScrolledPastHeroChanged?.invoke(scrolledPastHero)
    }

    LaunchedEffect(layoutInfo.isTv, hasHero) {
        if (layoutInfo.isTv && hasHero) {
            heroFocusHolder.focused = true
            isHeroFocused = true
            runCatching { heroPrimaryFocus.requestFocus() }
        }
    }

    // Whenever focus returns to the Hero stage from a lower shelf, anchor LazyColumn back to (0, 0)
    LaunchedEffect(layoutInfo.isTv, isHeroFocused) {
        if (
            layoutInfo.isTv &&
            isHeroFocused &&
            (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        ) {
            listState.animateScrollToItem(0, 0)
        }
    }

    val dynamicGlow = rememberAmbientGlowColor(
        imageUrl = state.focusedBackdropUrl,
        enabled = appearance.ambientBackdropGlow,
    )

    SolsticeAmbientCanvas(
        modifier = modifier,
        glowColor = dynamicGlow,
        glowAlpha = if (appearance.ambientBackdropGlow) 0.18f else 0f,
        enabled = appearance.ambientBackdropGlow,
    ) {
        val feedContent: @Composable () -> Unit = {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(feedFocusRequester),
                contentPadding = PaddingValues(bottom = bottomChromeInset + 32.dp),
                verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.rowGap),
            ) {
                // 1. Panoramic Afterlight Hero Stage
                if (state.heroItems.isNotEmpty()) {
                    item(key = "hero_stage") {
                        val heroProjections = remember(state.heroItems, appearance.showLogos) {
                            state.heroItems.take(6).map { item ->
                                item.toSolsticeHeroItem(showLogo = appearance.showLogos)
                            }
                        }
                        val itemLookup = remember(state.heroItems) {
                            state.heroItems.associateBy { it.id }
                        }

                        SolsticeHeroStage(
                            items = heroProjections,
                            topContentInset = topChromeInset,
                            primaryActionFocusRequester = heroPrimaryFocus,
                            modifier = Modifier.onFocusChanged { focusState ->
                                heroFocusHolder.focused = focusState.hasFocus
                                isHeroFocused = focusState.hasFocus
                            },
                            onActiveItemChanged = { active ->
                                onFocusedBackdropChanged(active.backdropUrl)
                            },
                            onPlayClick = { heroItem ->
                                val model = itemLookup[heroItem.id]
                                onPlayItem(
                                    heroItem.id,
                                    model?.userData?.playbackPositionMs?.takeIf { it > 0L },
                                )
                            },
                            onDetailsClick = { heroItem ->
                                val model = itemLookup[heroItem.id]
                                onItemClick(heroItem.id, model?.type ?: MediaType.MOVIE)
                            },
                            onToggleFavorite = { heroItem ->
                                itemLookup[heroItem.id]?.let(onToggleFavorite)
                            },
                        )
                    }
                } else {
                    item(key = "top_spacer") {
                        Spacer(modifier = Modifier.height(topChromeInset))
                    }
                }

                // Error Banner if refresh failed
                if (!state.errorMessage.isNullOrBlank()) {
                    item(key = "error_banner") {
                        SolsticeErrorBanner(
                            title = "Could not update feed",
                            message = state.errorMessage,
                            onRetry = onRefresh,
                            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                        )
                    }
                }

                // 2. Joyful 6-Tile Afterlight Discovery Hub Strip
                if (appearance.showQuickHubStrip) {
                    item(key = "quick_hub_strip") {
                        val collectionsLib = state.libraries.firstOrNull {
                            it.collectionType.equals("boxsets", ignoreCase = true)
                        } ?: state.libraries.firstOrNull()

                        QuickDiscoveryHubStrip(
                            isFindingSurprise = state.isFindingSurprise,
                            onSurpriseMe = onSurpriseMe,
                            onContinue = onQuickContinue,
                            onCollections = {
                                if (collectionsLib != null) {
                                    onOpenLibrary(collectionsLib.id, "boxsets", "Collections")
                                } else {
                                    onOpenFavorites()
                                }
                            },
                            onFavorites = onOpenFavorites,
                            onLiveTv = onOpenLiveTv,
                            onDiscover = onOpenDiscover,
                        )
                    }
                }

                // 3. Initial Loading Skeletons
                if (state.isInitialLoading && state.visibleRows.isEmpty()) {
                    items(3, key = { "skeleton_$it" }) {
                        SolsticePosterRowSkeleton()
                    }
                } else if (state.visibleRows.isEmpty() && state.heroItems.isEmpty()) {
                    item(key = "empty_home") {
                        SolsticeEmptyState(
                            title = "Your cinema awaits",
                            message = "No libraries or media items were returned yet. Pull down or press Refresh to sync with Jellyfin.",
                            actionLabel = "Refresh Home",
                            onActionClick = onRefresh,
                        )
                    }
                } else {
                    // 4. All Dynamic Wholphin Home Rows
                    items(
                        items = state.visibleRows,
                        key = { it.spec.id },
                    ) { rowData ->
                        HomeShelfSection(
                            rowData = rowData,
                            badgeConfig = appearance.cardBadgeConfig,
                            clickToPlayContinue = state.preferences.home.clickToPlayContinueWatching,
                            onItemClick = onItemClick,
                            onPlayItem = onPlayItem,
                            onOpenLibrary = onOpenLibrary,
                            onOpenLiveTv = onOpenLiveTv,
                            onOpenFavorites = onOpenFavorites,
                            onLongPressItem = { item -> onOpenContextMenu(item, rowData.spec.type) },
                            onFocusBackdrop = onFocusedBackdropChanged,
                        )
                    }
                }

                // 5. My Libraries Strip
                if (state.libraries.isNotEmpty()) {
                    item(key = "my_libraries_row") {
                        MyLibrariesShelf(
                            libraries = state.libraries,
                            onOpenLibrary = onOpenLibrary,
                        )
                    }
                }

                // 6. Customize Home Footer Pill
                item(key = "customize_home_footer") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = layoutInfo.horizontalSafePadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        SolsticeGlassPillButton(
                            text = "Customize Home Rows",
                            icon = Icons.Rounded.Tune,
                            onClick = onOpenHomeEditor,
                            height = 42.dp,
                        )
                    }
                }
            }
        }

        if (layoutInfo.isTv) {
            val shouldPinHeroToTop = remember(listState, hasHero, heroPinHeightPx) {
                { offset: Float, size: Float, _: Float ->
                    hasHero && (
                        heroFocusHolder.focused ||
                            (
                                listState.firstVisibleItemIndex == 0 &&
                                    listState.firstVisibleItemScrollOffset == 0 &&
                                    offset >= 0f &&
                                    (offset + size) <= heroPinHeightPx
                                )
                        )
                }
            }
            val heroPinnedScroll = remember(listState) {
                {
                    if (listState.firstVisibleItemIndex == 0) {
                        -listState.firstVisibleItemScrollOffset.toFloat()
                    } else {
                        0f
                    }
                }
            }
            ProvideSolsticePivotScroll(
                parentFraction = 0.32f,
                shouldPinToTop = shouldPinHeroToTop,
                pinnedScrollDistance = heroPinnedScroll,
            ) {
                feedContent()
            }
        } else {
            val pullRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = onRefresh,
                state = pullRefreshState,
                indicator = {
                    PullToRefreshDefaults.Indicator(
                        state = pullRefreshState,
                        isRefreshing = state.isRefreshing,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = topChromeInset),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                feedContent()
            }
        }

        // Subtle status toast pill
        if (!state.statusMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = bottomChromeInset + 18.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolsticeTheme.colorScheme.onBackground)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = state.statusMessage,
                    style = SolsticeTheme.typography.titleSmall,
                    color = SolsticeTheme.colorScheme.background,
                )
            }
        }
    }

    // Long-Press / KEYCODE_MENU Context Sheet
    val contextState = state.contextMenu
    if (contextState != null) {
        val item = contextState.item
        val actions = buildList {
            add(
                SolsticeContextAction(
                    id = "play",
                    label = if (item.userData.hasResumePosition && !item.userData.played) "Resume" else "Play Now",
                    icon = Icons.Rounded.PlayArrow,
                    subtitle = formatRemainingRuntime(item),
                    onClick = {
                        onPlayItem(
                            item.id,
                            item.userData.playbackPositionMs.takeIf { it > 0L && !item.userData.played },
                        )
                    },
                ),
            )
            if (item.userData.hasResumePosition) {
                add(
                    SolsticeContextAction(
                        id = "restart",
                        label = "Play from Beginning",
                        icon = Icons.Rounded.Replay,
                        onClick = { onPlayItem(item.id, 0L) },
                    ),
                )
            }
            add(
                SolsticeContextAction(
                    id = "details",
                    label = "View Details",
                    icon = Icons.Rounded.Info,
                    onClick = { onItemClick(item.id, item.type) },
                ),
            )
            if (item.type == MediaType.EPISODE && !item.seriesId.isNullOrBlank()) {
                add(
                    SolsticeContextAction(
                        id = "go_series",
                        label = "Go to Series",
                        subtitle = item.seriesName,
                        icon = Icons.Rounded.Tv,
                        onClick = { onItemClick(item.seriesId!!, MediaType.SERIES) },
                    ),
                )
            }
            add(
                SolsticeContextAction(
                    id = "watched",
                    label = if (item.userData.played) "Mark Unwatched" else "Mark Watched",
                    icon = Icons.Rounded.CheckCircle,
                    onClick = { onToggleWatched(item) },
                ),
            )
            add(
                SolsticeContextAction(
                    id = "favorite",
                    label = if (item.userData.isFavorite) "Remove from Favorites" else "Add to Favorites",
                    icon = if (item.userData.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    onClick = { onToggleFavorite(item) },
                ),
            )
            if (contextState.rowType == HomeRowType.NEXT_UP) {
                add(
                    SolsticeContextAction(
                        id = "hide_next_up",
                        label = "Remove from Next Up",
                        icon = Icons.Rounded.VisibilityOff,
                        isDestructive = true,
                        onClick = { onRemoveFromNextUp(item) },
                    ),
                )
            }
            if (
                contextState.rowType == HomeRowType.CONTINUE_WATCHING ||
                contextState.rowType == HomeRowType.CONTINUE_WATCHING_COMBINED
            ) {
                add(
                    SolsticeContextAction(
                        id = "remove_continue",
                        label = "Remove from Continue Watching",
                        icon = Icons.Rounded.VisibilityOff,
                        isDestructive = true,
                        onClick = { onRemoveFromContinueWatching(item) },
                    ),
                )
            }
        }

        SolsticeContextSheet(
            visible = true,
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            actions = actions,
            onDismiss = onDismissContextMenu,
        )
    }
}

@Composable
private fun QuickDiscoveryHubStrip(
    isFindingSurprise: Boolean,
    onSurpriseMe: () -> Unit,
    onContinue: () -> Unit,
    onCollections: () -> Unit,
    onFavorites: () -> Unit,
    onLiveTv: () -> Unit,
    onDiscover: () -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended

    val tiles = listOf(
        HubTileSpec(
            id = "surprise",
            title = if (isFindingSurprise) "Spinning..." else "Surprise me",
            icon = Icons.Rounded.Casino,
            hue = extended.tileLime,
            tiltRight = true,
            onClick = onSurpriseMe,
        ),
        HubTileSpec(
            id = "continue",
            title = "Continue",
            icon = Icons.Rounded.PlayCircle,
            hue = extended.tileViolet,
            tiltRight = false,
            onClick = onContinue,
        ),
        HubTileSpec(
            id = "collections",
            title = "Collections",
            icon = Icons.Rounded.CollectionsBookmark,
            hue = extended.tileCyan,
            tiltRight = true,
            onClick = onCollections,
        ),
        HubTileSpec(
            id = "favorites",
            title = "Favorites",
            icon = Icons.Rounded.Favorite,
            hue = extended.tileRose,
            tiltRight = false,
            onClick = onFavorites,
        ),
        HubTileSpec(
            id = "livetv",
            title = "Live TV",
            icon = Icons.Rounded.LiveTv,
            hue = extended.tileTangerine,
            tiltRight = true,
            onClick = onLiveTv,
        ),
        HubTileSpec(
            id = "discover",
            title = "Discover",
            icon = Icons.Rounded.Explore,
            hue = extended.tileOrchid,
            tiltRight = false,
            onClick = onDiscover,
        ),
    )

    ProvideSolsticePivotScroll(parentFraction = 0.24f) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            contentPadding = PaddingValues(
                horizontal = layoutInfo.horizontalSafePadding,
                vertical = 8.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 12.dp else 10.dp),
        ) {
            items(tiles, key = { it.id }) { tile ->
                SolsticeDiscoveryTile(
                    title = tile.title,
                    icon = tile.icon,
                    accentHue = tile.hue,
                    tiltRight = tile.tiltRight,
                    onClick = tile.onClick,
                )
            }
        }
    }
}

private class HeroFocusHolder {
    var focused: Boolean = false
}

private data class HubTileSpec(
    val id: String,
    val title: String,
    val icon: ImageVector,
    val hue: Color,
    val tiltRight: Boolean,
    val onClick: () -> Unit,
)

@Composable
private fun HomeShelfSection(
    rowData: HomeRowData,
    badgeConfig: CardBadgeConfig,
    clickToPlayContinue: Boolean,
    onItemClick: (String, MediaType) -> Unit,
    onPlayItem: (String, Long?) -> Unit,
    onOpenLibrary: (String, String?, String?) -> Unit,
    onOpenLiveTv: () -> Unit,
    onOpenFavorites: () -> Unit,
    onLongPressItem: (MediaItem) -> Unit,
    onFocusBackdrop: (String?) -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val spec = rowData.spec
    val isLiveRow = spec.type == HomeRowType.TV_PROGRAMS || spec.type == HomeRowType.TV_CHANNELS
    val isContinueRow = spec.type == HomeRowType.CONTINUE_WATCHING ||
        spec.type == HomeRowType.CONTINUE_WATCHING_COMBINED ||
        spec.type == HomeRowType.NEXT_UP

    val useWideCard = isContinueRow ||
        isLiveRow ||
        spec.type == HomeRowType.RECORDINGS ||
        spec.viewOptions.aspectRatio == ImageAspectRatio.WIDE_16_9

    val useSquareCard = !useWideCard && (
        spec.viewOptions.aspectRatio == ImageAspectRatio.SQUARE_1_1 ||
            spec.collectionType.equals("music", ignoreCase = true)
        )

    val seeAllAction: (() -> Unit)? = when {
        isLiveRow -> onOpenLiveTv
        spec.type == HomeRowType.FAVORITES -> onOpenFavorites
        !spec.parentId.isNullOrBlank() -> ({
            onOpenLibrary(spec.parentId!!, spec.collectionType, spec.title)
        })
        else -> null
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.sectionHeaderBottom),
    ) {
        SolsticeSectionHeader(
            title = spec.title,
            countText = rowData.totalCount.takeIf { it > 0 }?.let { "$it" },
            accentPeriod = spec.type == HomeRowType.RECENTLY_ADDED || spec.type == HomeRowType.SUGGESTIONS,
            liveBadgeText = if (isLiveRow) "LIVE" else null,
            onLiveBadgeClick = if (isLiveRow) onOpenLiveTv else null,
            actionLabel = if (seeAllAction != null) "See all" else null,
            onActionClick = seeAllAction,
            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
        )

        if (rowData.isLoading && rowData.items.isEmpty()) {
            SolsticePosterRowSkeleton(itemCount = 5)
        } else {
            val posterWidth = if (layoutInfo.isTv) 144.dp else 128.dp
            val wideWidth = if (layoutInfo.isTv) 252.dp else 224.dp
            val squareWidth = if (layoutInfo.isTv) 152.dp else 136.dp

            ProvideSolsticePivotScroll(parentFraction = 0.24f) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                    contentPadding = PaddingValues(
                        horizontal = layoutInfo.horizontalSafePadding,
                        vertical = 10.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                ) {
                    items(
                        items = rowData.items,
                        key = { "${spec.id}_${it.id}" },
                    ) { item ->
                        val onActivate: () -> Unit = {
                            if (isContinueRow && clickToPlayContinue) {
                                onPlayItem(
                                    item.id,
                                    item.userData.playbackPositionMs.takeIf { it > 0L && !item.userData.played },
                                )
                            } else if (item.type == MediaType.LIVE_TV_CHANNEL) {
                                onPlayItem(item.id, null)
                            } else {
                                onItemClick(item.id, item.type)
                            }
                        }

                        val onCardFocus: (Boolean) -> Unit = { focused ->
                            if (focused) {
                                onFocusBackdrop(item.backdropImageUrl ?: item.thumbImageUrl ?: item.primaryImageUrl)
                            }
                        }

                        when {
                            useWideCard -> {
                                val titleText = if (item.type == MediaType.EPISODE && !item.seriesName.isNullOrBlank()) {
                                    item.seriesName!!
                                } else {
                                    item.name
                                }
                                val subText = if (item.type == MediaType.EPISODE) {
                                    listOfNotNull(formatEpisodeCode(item), item.name).joinToString(" · ")
                                } else {
                                    item.toSolsticeCardSubtitle()
                                }
                                SolsticeBackdropCard(
                                    title = titleText,
                                    subtitle = subText.takeIf { spec.viewOptions.showTitles },
                                    imageUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl,
                                    badgeTopStart = if (isLiveRow) {
                                        item.channelNumber?.let { "CH $it" } ?: "ON NOW"
                                    } else {
                                        formatEpisodeCode(item)
                                    },
                                    badgeTopEnd = formatRemainingRuntime(item),
                                    isLive = isLiveRow,
                                    progress = item.progressFraction.takeIf { it > 0.01f && !item.userData.played },
                                    cardWidth = wideWidth,
                                    onClick = onActivate,
                                    onLongClick = { onLongPressItem(item) },
                                    onFocusChanged = onCardFocus,
                                )
                            }

                            useSquareCard || item.type == MediaType.MUSIC_ALBUM || item.type == MediaType.AUDIO -> {
                                SolsticeSquareCard(
                                    title = item.name,
                                    subtitle = item.toSolsticeCardSubtitle().takeIf { spec.viewOptions.showTitles },
                                    imageUrl = item.primaryImageUrl ?: item.thumbImageUrl,
                                    cardWidth = squareWidth,
                                    onClick = onActivate,
                                    onLongClick = { onLongPressItem(item) },
                                )
                            }

                            else -> {
                                SolsticePosterCard(
                                    title = item.name,
                                    subtitle = item.toSolsticeCardSubtitle().takeIf { spec.viewOptions.showTitles },
                                    imageUrl = item.primaryImageUrl ?: item.thumbImageUrl ?: item.backdropImageUrl,
                                    badges = item.toSolsticeCardBadges(badgeConfig),
                                    cardWidth = posterWidth,
                                    onClick = onActivate,
                                    onLongClick = { onLongPressItem(item) },
                                    onFocusChanged = onCardFocus,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MyLibrariesShelf(
    libraries: List<LibraryInfo>,
    onOpenLibrary: (String, String?, String?) -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val hues = listOf(
        extended.tileLime,
        extended.tileCyan,
        extended.tileViolet,
        extended.tileRose,
        extended.tileTangerine,
        extended.tileOrchid,
    )

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.sectionHeaderBottom),
    ) {
        SolsticeSectionHeader(
            title = "My Libraries",
            countText = "${libraries.size}",
            accentPeriod = true,
            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
        )
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            contentPadding = PaddingValues(
                horizontal = layoutInfo.horizontalSafePadding,
                vertical = 10.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(libraries, key = { it.id }) { lib ->
                val idx = libraries.indexOf(lib).coerceAtLeast(0)
                val icon = when (lib.collectionType?.lowercase()) {
                    "movies" -> Icons.Rounded.Movie
                    "tvshows" -> Icons.Rounded.Tv
                    "music" -> Icons.Rounded.MusicNote
                    "livetv" -> Icons.Rounded.LiveTv
                    "photos", "homevideos" -> Icons.Rounded.PhotoLibrary
                    "boxsets" -> Icons.Rounded.CollectionsBookmark
                    else -> Icons.Rounded.Folder
                }
                SolsticeDiscoveryTile(
                    title = lib.name,
                    subtitle = lib.itemCount?.let { "$it items" },
                    icon = icon,
                    accentHue = hues[idx % hues.size],
                    tiltRight = idx % 2 == 0,
                    onClick = { onOpenLibrary(lib.id, lib.collectionType, lib.name) },
                    modifier = Modifier.width(if (layoutInfo.isTv) 210.dp else 184.dp),
                )
            }
        }
    }
}
