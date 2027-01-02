package app.solstice.jellyfin.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeDiscoveryTile
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeSquareCard
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryLayoutMode
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlayedFilter
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.VideoQualityFilter
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

private val ALPHA_LETTERS: List<Char> = listOf('#') + ('A'..'Z').toList()

@Composable
fun LibraryScreen(
    libraryId: String,
    collectionType: String? = null,
    initialTab: String? = null,
    title: String? = null,
    onItemClick: (MediaItem) -> Unit,
    onPlayItem: (MediaItem) -> Unit,
    onCollectionClick: (collectionId: String, title: String) -> Unit = { _, _ -> },
    onPlaylistClick: (playlistId: String, title: String) -> Unit = { _, _ -> },
    onPhotoSlideshowClick: (folderId: String, startItemId: String?) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    LaunchedEffect(libraryId, collectionType, initialTab, title) {
        viewModel.initialize(libraryId, collectionType, initialTab, title)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current

    var focusedBackdropUrl by remember { mutableStateOf<String?>(null) }
    var showFilterModal by remember { mutableStateOf(false) }
    var showSortModal by remember { mutableStateOf(false) }
    var showViewOptionsModal by remember { mutableStateOf(false) }
    var contextItem by remember { mutableStateOf<MediaItem?>(null) }
    var playlistTargetItem by remember { mutableStateOf<MediaItem?>(null) }

    LaunchedEffect(state.randomPickedItem) {
        state.randomPickedItem?.let { picked ->
            viewModel.consumeRandomItemEvent()
            onItemClick(picked)
        }
    }

    LaunchedEffect(state.snackbarMessage) {
        if (state.snackbarMessage != null) {
            delay(2800L)
            viewModel.consumeSnackbar()
        }
    }

    val ambientColor = rememberAmbientGlowColor(
        imageUrl = focusedBackdropUrl ?: state.items.firstOrNull()?.backdropImageUrl,
        enabled = state.ambientGlowEnabled && state.viewOptions.showBackdrop,
    )

    val handleItemOpen: (MediaItem) -> Unit = { item ->
        when (item.type) {
            MediaType.BOX_SET -> onCollectionClick(item.id, item.name)
            MediaType.PLAYLIST -> onPlaylistClick(item.id, item.name)
            MediaType.PHOTO, MediaType.HOME_VIDEO -> onPhotoSlideshowClick(item.parentId ?: libraryId, item.id)
            else -> onItemClick(item)
        }
    }

    SolsticeAmbientCanvas(
        glowColor = ambientColor,
        enabled = state.ambientGlowEnabled && state.viewOptions.showBackdrop,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (layoutInfo.isTv) layoutInfo.verticalSafePadding else 10.dp),
        ) {
            // Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layoutInfo.horizontalSafePadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!layoutInfo.isTv && showBackButton) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 44.dp,
                    )
                }
                SolsticeSectionHeader(
                    title = state.title,
                    accentPeriod = true,
                    countText = if (state.totalCount > 0) "${state.totalCount} items" else null,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Library-Specific Tabs Strip
            if (state.availableTabs.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                ) {
                    items(state.availableTabs, key = { it.name }) { tab ->
                        SolsticeFilterChip(
                            label = LibraryViewModel.tabLabel(tab, state.collectionType),
                            selected = state.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Filter, Sort, Surprise Me & View Options Toolbar (hidden on Recommended/Genres/Studios)
            val showToolbar = state.selectedTab !in setOf(LibraryTab.RECOMMENDED, LibraryTab.GENRES, LibraryTab.STUDIOS)
            if (showToolbar) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                ) {
                    item(key = "filter") {
                        val badge = if (state.filter.activeFilterCount > 0) " (${state.filter.activeFilterCount})" else ""
                        SolsticeFilterChip(
                            label = "Filter$badge",
                            leadingIcon = Icons.Rounded.FilterList,
                            selected = state.filter.isActive,
                            onClick = { showFilterModal = true },
                        )
                    }
                    item(key = "sort") {
                        SolsticeFilterChip(
                            label = LibraryViewModel.sortLabel(state.sort.field),
                            leadingIcon = Icons.AutoMirrored.Rounded.Sort,
                            trailingIcon = if (state.sort.direction == SortDirection.ASCENDING) {
                                Icons.Rounded.ArrowUpward
                            } else {
                                Icons.Rounded.ArrowDownward
                            },
                            selected = false,
                            onClick = { showSortModal = true },
                        )
                    }
                    item(key = "sortDir") {
                        SolsticeCircularGlassIconButton(
                            icon = if (state.sort.direction == SortDirection.ASCENDING) {
                                Icons.Rounded.ArrowUpward
                            } else {
                                Icons.Rounded.ArrowDownward
                            },
                            contentDescription = "Toggle sort direction",
                            onClick = viewModel::toggleSortDirection,
                            size = 40.dp,
                        )
                    }
                    item(key = "quickUnwatched") {
                        SolsticeFilterChip(
                            label = "Unwatched",
                            selected = state.filter.playedFilter == PlayedFilter.UNPLAYED,
                            onClick = viewModel::toggleUnwatchedQuickFilter,
                        )
                    }
                    item(key = "quickFav") {
                        SolsticeFilterChip(
                            label = "Favorites",
                            selected = state.filter.favoritesOnly,
                            onClick = viewModel::toggleFavoritesQuickFilter,
                        )
                    }
                    item(key = "quick4k") {
                        SolsticeFilterChip(
                            label = "4K",
                            selected = VideoQualityFilter.UHD_4K in state.filter.videoTypes,
                            onClick = viewModel::toggle4kQuickFilter,
                        )
                    }
                    item(key = "surprise") {
                        SolsticeFilterChip(
                            label = "Surprise Me",
                            leadingIcon = Icons.Rounded.Casino,
                            selected = false,
                            onClick = viewModel::pickRandomItem,
                        )
                    }
                    item(key = "viewOptions") {
                        SolsticeCircularGlassIconButton(
                            icon = Icons.Rounded.GridView,
                            contentDescription = "View options",
                            onClick = { showViewOptionsModal = true },
                            size = 40.dp,
                        )
                    }
                    if (state.filter.isActive) {
                        item(key = "clearFilters") {
                            SolsticeFilterChip(
                                label = "Clear",
                                leadingIcon = Icons.Rounded.Clear,
                                selected = false,
                                onClick = viewModel::clearFilters,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Main Body
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                            modifier = Modifier.padding(top = 8.dp),
                        ) {
                            SolsticePosterRowSkeleton(itemCount = layoutInfo.posterGridColumns)
                            SolsticePosterRowSkeleton(itemCount = layoutInfo.posterGridColumns)
                        }
                    }

                    state.errorMessage != null -> {
                        Box(modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding)) {
                            SolsticeErrorBanner(
                                message = state.errorMessage!!,
                                onRetry = viewModel::refresh,
                            )
                        }
                    }

                    state.selectedTab == LibraryTab.RECOMMENDED -> {
                        RecommendedTabContent(
                            sections = state.recommendedSections,
                            badgeConfig = state.cardBadgeConfig,
                            onItemClick = handleItemOpen,
                            onItemLongClick = { contextItem = it },
                            onFocusedBackdrop = { focusedBackdropUrl = it },
                        )
                    }

                    state.selectedTab == LibraryTab.GENRES -> {
                        CategoryTilesGrid(
                            items = state.genres,
                            emptyTitle = "No genres found",
                            onTileClick = { viewModel.applyGenreAndBrowse(it.name) },
                        )
                    }

                    state.selectedTab == LibraryTab.STUDIOS -> {
                        CategoryTilesGrid(
                            items = state.studios,
                            emptyTitle = "No studios found",
                            onTileClick = { viewModel.applyStudioAndBrowse(it.name) },
                        )
                    }

                    state.items.isEmpty() -> {
                        SolsticeEmptyState(
                            title = if (state.filter.isActive) "No matching titles" else "This library is empty",
                            message = if (state.filter.isActive) {
                                "Try relaxing your active filters to see more titles."
                            } else {
                                "Add media to your Jellyfin server and refresh to see it here."
                            },
                            icon = Icons.Rounded.Movie,
                            actionLabel = if (state.filter.isActive) "Clear Filters" else "Refresh",
                            onActionClick = if (state.filter.isActive) viewModel::clearFilters else viewModel::refresh,
                        )
                    }

                    else -> {
                        LibraryItemsWithAlphaJump(
                            state = state,
                            onItemClick = handleItemOpen,
                            onItemLongClick = { contextItem = it },
                            onFocusedBackdrop = { focusedBackdropUrl = it },
                            onLoadMore = viewModel::loadMore,
                            onAlphaJump = viewModel::jumpToLetter,
                            onScrollConsumed = viewModel::consumeScrollEvent,
                        )
                    }
                }

                // Subtle Snackbar pill at bottom
                state.snackbarMessage?.let { msg ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 20.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(SolsticeTheme.colorScheme.surfaceContainerHighest)
                            .border(1.dp, SolsticeTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                            .padding(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = msg,
                            style = SolsticeTheme.typography.titleSmall,
                            color = SolsticeTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }

    // Modals & Context Sheet
    LibraryFilterModal(
        visible = showFilterModal,
        currentFilter = state.filter,
        options = state.filterOptions,
        onApply = viewModel::updateFilter,
        onDismiss = { showFilterModal = false },
    )

    LibrarySortModal(
        visible = showSortModal,
        currentSort = state.sort,
        onSelect = viewModel::updateSort,
        onDismiss = { showSortModal = false },
    )

    LibraryViewOptionsModal(
        visible = showViewOptionsModal,
        options = state.viewOptions,
        onUpdate = viewModel::updateViewOptions,
        onDismiss = { showViewOptionsModal = false },
    )

    contextItem?.let { item ->
        SolsticeContextSheet(
            visible = true,
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            onDismiss = { contextItem = null },
            actions = listOf(
                SolsticeContextAction(
                    id = "play",
                    label = if (item.userData.hasResumePosition) "Resume" else "Play",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onPlayItem(item) },
                ),
                SolsticeContextAction(
                    id = "watched",
                    label = if (item.userData.played) "Mark Unwatched" else "Mark Watched",
                    icon = if (item.userData.played) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    onClick = { viewModel.togglePlayed(item) },
                ),
                SolsticeContextAction(
                    id = "favorite",
                    label = if (item.userData.isFavorite) "Remove Favorite" else "Add to Favorites",
                    icon = if (item.userData.isFavorite) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                    onClick = { viewModel.toggleFavorite(item) },
                ),
                SolsticeContextAction(
                    id = "playlist",
                    label = "Add to Playlist",
                    icon = Icons.Rounded.PlaylistAdd,
                    onClick = { playlistTargetItem = item },
                ),
                SolsticeContextAction(
                    id = "details",
                    label = "Open Details",
                    icon = Icons.Rounded.Info,
                    onClick = { handleItemOpen(item) },
                ),
            ),
        )
    }

    AddToPlaylistModal(
        visible = playlistTargetItem != null,
        item = playlistTargetItem,
        playlists = state.userPlaylists,
        onSelectPlaylist = { pid -> playlistTargetItem?.let { viewModel.addItemToPlaylist(pid, it) } },
        onCreatePlaylist = { name -> playlistTargetItem?.let { viewModel.createPlaylistWithItem(name, it) } },
        onDismiss = { playlistTargetItem = null },
    )
}

@Composable
private fun LibraryItemsWithAlphaJump(
    state: LibraryUiState,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onFocusedBackdrop: (String?) -> Unit,
    onLoadMore: () -> Unit,
    onAlphaJump: (Char) -> Unit,
    onScrollConsumed: () -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    LaunchedEffect(state.scrollToIndex, state.viewOptions.layoutMode) {
        val idx = state.scrollToIndex ?: return@LaunchedEffect
        val clamped = idx.coerceIn(0, (state.items.size - 1).coerceAtLeast(0))
        if (state.viewOptions.layoutMode == LibraryLayoutMode.GRID) {
            gridState.scrollToItem(clamped)
        } else {
            listState.scrollToItem(clamped)
        }
        onScrollConsumed()
    }

    // Pagination trigger
    val shouldLoadMoreGrid by remember(state.items.size, state.hasMore) {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            state.hasMore && state.items.isNotEmpty() && lastVisible >= state.items.size - 12
        }
    }
    val shouldLoadMoreList by remember(state.items.size, state.hasMore) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            state.hasMore && state.items.isNotEmpty() && lastVisible >= state.items.size - 8
        }
    }
    LaunchedEffect(shouldLoadMoreGrid) {
        if (state.viewOptions.layoutMode == LibraryLayoutMode.GRID && shouldLoadMoreGrid) onLoadMore()
    }
    LaunchedEffect(shouldLoadMoreList) {
        if (state.viewOptions.layoutMode != LibraryLayoutMode.GRID && shouldLoadMoreList) onLoadMore()
    }

    val effectiveAspect = remember(state.selectedTab, state.viewOptions.aspectRatio) {
        when (state.selectedTab) {
            LibraryTab.ALBUMS, LibraryTab.ARTISTS, LibraryTab.SONGS -> ImageAspectRatio.SQUARE_1_1
            LibraryTab.PHOTOS -> ImageAspectRatio.WIDE_16_9
            else -> state.viewOptions.aspectRatio
        }
    }

    val gridColumns = remember(layoutInfo, state.viewOptions.columns, effectiveAspect) {
        val base = if (layoutInfo.isTv) {
            state.viewOptions.columns.coerceIn(3, 7)
        } else if (layoutInfo.isTablet) {
            state.viewOptions.columns.coerceIn(3, 5)
        } else {
            layoutInfo.posterGridColumns
        }
        when (effectiveAspect) {
            ImageAspectRatio.WIDE_16_9 -> (base / 2).coerceAtLeast(if (layoutInfo.isCompactPhone) 1 else 2)
            else -> base
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            ProvideSolsticePivotScroll {
                if (state.viewOptions.layoutMode == LibraryLayoutMode.GRID) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(gridColumns),
                        state = gridState,
                        contentPadding = PaddingValues(
                            start = layoutInfo.horizontalSafePadding,
                            end = if (layoutInfo.isTv) 12.dp else 8.dp,
                            top = 6.dp,
                            bottom = if (layoutInfo.isTv) 48.dp else 28.dp,
                        ),
                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                        verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap + 4.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(
                            items = state.items,
                            key = { _, item -> item.id },
                        ) { _, item ->
                            LibraryGridItemCard(
                                item = item,
                                aspectRatio = effectiveAspect,
                                showTitle = state.viewOptions.showTitles,
                                badgeConfig = state.cardBadgeConfig,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                                onFocusChanged = { focused ->
                                    if (focused) onFocusedBackdrop(item.backdropImageUrl ?: item.primaryImageUrl)
                                },
                            )
                        }

                        if (state.isLoadingMore) {
                            item(span = { GridItemSpan(gridColumns) }) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = SolsticeTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    val dense = state.viewOptions.layoutMode == LibraryLayoutMode.DENSE_LIST
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            start = layoutInfo.horizontalSafePadding,
                            end = if (layoutInfo.isTv) 12.dp else 8.dp,
                            top = 6.dp,
                            bottom = if (layoutInfo.isTv) 48.dp else 28.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (dense) 6.dp else 10.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        itemsIndexed(state.items, key = { _, item -> item.id }) { _, item ->
                            LibraryListItemRow(
                                item = item,
                                dense = dense,
                                onClick = { onItemClick(item) },
                                onLongClick = { onItemLongClick(item) },
                                onFocusChanged = { focused ->
                                    if (focused) onFocusedBackdrop(item.backdropImageUrl ?: item.primaryImageUrl)
                                },
                            )
                        }
                    }
                }
            }
        }

        // A–Z Alpha Jump Bar (TV D-pad focusable + Phone vertical drag scrub)
        AlphaJumpBar(
            activeLetter = state.activeAlphaLetter,
            onSelectLetter = onAlphaJump,
            modifier = Modifier
                .fillMaxHeight()
                .padding(end = if (layoutInfo.isTv) 20.dp else 6.dp, top = 4.dp, bottom = if (layoutInfo.isTv) 32.dp else 12.dp),
        )
    }
}

@Composable
internal fun LibraryGridItemCard(
    item: MediaItem,
    aspectRatio: ImageAspectRatio,
    showTitle: Boolean,
    badgeConfig: CardBadgeConfig,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val badges = remember(item, badgeConfig) { item.toSolsticeCardBadges(badgeConfig) }
    val title = if (showTitle) item.name else ""
    val subtitle = if (showTitle) item.toSolsticeCardSubtitle() else null

    when (aspectRatio) {
        ImageAspectRatio.WIDE_16_9 -> SolsticeBackdropCard(
            title = title,
            subtitle = subtitle,
            imageUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl,
            progress = badges.progress,
            onClick = onClick,
            onLongClick = onLongClick,
            onFocusChanged = onFocusChanged,
            modifier = modifier,
        )
        ImageAspectRatio.SQUARE_1_1 -> SolsticeSquareCard(
            title = title,
            subtitle = subtitle,
            imageUrl = item.primaryImageUrl ?: item.thumbImageUrl,
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier,
        )
        else -> SolsticePosterCard(
            title = title,
            subtitle = subtitle,
            imageUrl = item.primaryImageUrl ?: item.thumbImageUrl,
            badges = badges,
            onClick = onClick,
            onLongClick = onLongClick,
            onFocusChanged = onFocusChanged,
            modifier = modifier,
        )
    }
}

@Composable
private fun LibraryListItemRow(
    item: MediaItem,
    dense: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onFocusChanged: (Boolean) -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                onLongClick = onLongClick,
                onFocusChanged = onFocusChanged,
                focusedScale = 1.02f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Button,
            )
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(horizontal = 12.dp, vertical = if (dense) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!dense) {
            AsyncImage(
                model = item.primaryImageUrl ?: item.thumbImageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 48.dp, height = 68.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorScheme.surfaceContainerHigh),
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = item.name,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.toSolsticeCardSubtitle(),
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!dense && !item.overview.isNullOrBlank()) {
                Text(
                    text = item.overview!!,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (item.userData.played) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Watched",
                tint = extended.success,
                modifier = Modifier.size(18.dp),
            )
        }
        if (item.userData.isFavorite) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Favorite",
                tint = extended.tileRose,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun RecommendedTabContent(
    sections: List<Pair<String, List<MediaItem>>>,
    badgeConfig: CardBadgeConfig,
    onItemClick: (MediaItem) -> Unit,
    onItemLongClick: (MediaItem) -> Unit,
    onFocusedBackdrop: (String?) -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    if (sections.isEmpty()) {
        SolsticeEmptyState(
            title = "No suggestions yet",
            message = "Watch a few titles in this library to unlock tailored recommendations.",
            icon = Icons.Rounded.AutoAwesome,
        )
        return
    }

    ProvideSolsticePivotScroll {
        LazyColumn(
            contentPadding = PaddingValues(
                top = 8.dp,
                bottom = if (layoutInfo.isTv) 48.dp else 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.rowGap),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(sections, key = { it.first }) { (sectionTitle, rowItems) ->
                Column(verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.sectionHeaderBottom)) {
                    SolsticeSectionHeader(
                        title = sectionTitle,
                        countText = "${rowItems.size}",
                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                        modifier = Modifier.solsticeFocusGroup(),
                    ) {
                        items(rowItems, key = { it.id }) { item ->
                            val isWide = item.type == MediaType.EPISODE
                            if (isWide) {
                                SolsticeBackdropCard(
                                    title = item.name,
                                    subtitle = item.toSolsticeCardSubtitle(),
                                    imageUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl,
                                    cardWidth = if (layoutInfo.isTv) 264.dp else 220.dp,
                                    progress = if (item.userData.hasResumePosition) item.progressFraction else null,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) },
                                    onFocusChanged = { if (it) onFocusedBackdrop(item.backdropImageUrl ?: item.primaryImageUrl) },
                                )
                            } else {
                                SolsticePosterCard(
                                    title = item.name,
                                    subtitle = item.toSolsticeCardSubtitle(),
                                    imageUrl = item.primaryImageUrl,
                                    badges = item.toSolsticeCardBadges(badgeConfig),
                                    cardWidth = if (layoutInfo.isTv) 152.dp else 130.dp,
                                    onClick = { onItemClick(item) },
                                    onLongClick = { onItemLongClick(item) },
                                    onFocusChanged = { if (it) onFocusedBackdrop(item.backdropImageUrl ?: item.primaryImageUrl) },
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
private fun CategoryTilesGrid(
    items: List<MediaItem>,
    emptyTitle: String,
    onTileClick: (MediaItem) -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val jewelPalette = remember(extended) {
        listOf(
            extended.tileLime,
            extended.tileViolet,
            extended.tileCyan,
            extended.tileRose,
            extended.tileTangerine,
            extended.tileOrchid,
        )
    }

    if (items.isEmpty()) {
        SolsticeEmptyState(
            title = emptyTitle,
            message = "No categories were returned by your server for this library.",
        )
        return
    }

    val cols = when {
        layoutInfo.isTv -> 4
        layoutInfo.isTablet -> 3
        layoutInfo.isLandscape -> 3
        else -> 2
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(cols),
        contentPadding = PaddingValues(
            start = layoutInfo.horizontalSafePadding,
            end = layoutInfo.horizontalSafePadding,
            top = 8.dp,
            bottom = if (layoutInfo.isTv) 48.dp else 28.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { idx, item ->
            SolsticeDiscoveryTile(
                title = item.name,
                subtitle = item.childCount?.let { "$it titles" },
                icon = Icons.Rounded.AutoAwesome,
                accentHue = jewelPalette[idx % jewelPalette.size],
                tiltRight = idx % 2 == 1,
                onClick = { onTileClick(item) },
            )
        }
    }
}

/**
 * Edge-docked A–Z Alpha Jump Bar (`#`, `A`–`Z`).
 * - **TV:** D-pad focusable compact vertical strip with glowing active accent badge.
 * - **Phone / Tablet:** Touch tap & smooth vertical drag scrubbing across letters!
 */
@Composable
private fun AlphaJumpBar(
    activeLetter: Char?,
    onSelectLetter: (Char) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    var barHeightPx by remember { mutableStateOf(1) }

    val letters = remember { ALPHA_LETTERS }

    if (layoutInfo.isTv) {
        // Scrollable 10-foot A–Z rail with readable 28dp circular targets (never vertically crushed)
        LazyColumn(
            modifier = modifier
                .width(42.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(extended.glassSurface.copy(alpha = 0.78f))
                .border(1.dp, extended.glassBorder, RoundedCornerShape(18.dp))
                .solsticeFocusGroup(),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(letters, key = { it.toString() }) { letter ->
                val selected = activeLetter == letter
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .solsticeTvFocusable(
                            shape = CircleShape,
                            onClick = { onSelectLetter(letter) },
                            focusedScale = 1.15f,
                            ringWidth = 2.dp,
                            ringGap = 1.dp,
                            showGlowHalo = false,
                            role = Role.Button,
                        )
                        .clip(CircleShape)
                        .background(
                            if (selected) colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = letter.toString(),
                        style = SolsticeTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                        ),
                        color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .width(26.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(extended.glassSurface.copy(alpha = 0.72f))
            .border(1.dp, extended.glassBorder, RoundedCornerShape(16.dp))
            .onSizeChanged { barHeightPx = it.height.coerceAtLeast(1) }
            .pointerInput(letters) {
                detectVerticalDragGestures { change, _ ->
                    val frac = (change.position.y / barHeightPx.toFloat()).coerceIn(0f, 0.999f)
                    val index = (frac * letters.size).toInt().coerceIn(0, letters.lastIndex)
                    onSelectLetter(letters[index])
                }
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly,
    ) {
        letters.forEach { letter ->
            val selected = activeLetter == letter
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
                    .solsticeTvFocusable(
                        shape = CircleShape,
                        onClick = { onSelectLetter(letter) },
                        focusedScale = 1.25f,
                        ringWidth = 1.5.dp,
                        ringGap = 1.dp,
                        showGlowHalo = false,
                        role = Role.Button,
                    )
                    .clip(CircleShape)
                    .background(if (selected) colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = letter.toString(),
                    style = SolsticeTheme.typography.labelMedium.copy(
                        fontSize = 9.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Bold,
                    ),
                    color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
