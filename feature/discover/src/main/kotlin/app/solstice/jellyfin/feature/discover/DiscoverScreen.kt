package app.solstice.jellyfin.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrDiscoverTab
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrSortBy
import coil3.compose.AsyncImage
import java.util.Locale

/**
 * Seerr / Jellyseerr 5-Tab Discover Hub (`Trending`, `Movies`, `TV Shows`, `Upcoming`, `My Requests`).
 */
@Composable
fun DiscoverScreen(
    initialTab: SeerrDiscoverTab = SeerrDiscoverTab.DISCOVER,
    applySystemBarInsets: Boolean = false,
    showBackButton: Boolean = true,
    onNavigateBack: () -> Unit = {},
    onOpenSeerrDetail: (tmdbId: Int, mediaType: SeerrMediaType) -> Unit = { _, _ -> },
    onOpenSeerrSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DiscoverViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val tabFocusRequester = remember { FocusRequester() }

    LaunchedEffect(initialTab) {
        viewModel.applyInitialTabIfNeeded(initialTab)
        if (layoutInfo.isTv) {
            runCatching { tabFocusRequester.requestFocus() }
        }
    }

    val safeH = layoutInfo.horizontalSafePadding
    val safeV = layoutInfo.verticalSafePadding

    SolsticeAmbientCanvas(
        modifier = modifier.fillMaxSize(),
        glowColor = SolsticePalette.TileOrchid,
        glowAlpha = 0.16f,
        enabled = uiState.ambientBackdropGlow,
    ) {
        if (!uiState.isConfigured) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!layoutInfo.isTv && applySystemBarInsets) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    )
                    .padding(horizontal = safeH, vertical = if (layoutInfo.isTv) safeV else 10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (showBackButton) {
                        SolsticeCircularGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onNavigateBack,
                            size = 44.dp,
                        )
                    }
                    SolsticeSectionHeader(title = "Discover", accentPeriod = true)
                }
                Box(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    SolsticeEmptyState(
                        title = "Connect Jellyseerr / Overseerr",
                        message = "Link your Seerr or Jellyseerr server to browse trending releases, check Rotten Tomatoes ratings, and submit 1-click HD & 4K requests straight from Solstice.",
                        icon = Icons.Rounded.TravelExplore,
                        actionLabel = "Connect Jellyseerr / Overseerr",
                        onActionClick = onOpenSeerrSettings,
                    )
                }
            }
            return@SolsticeAmbientCanvas
        }

        ProvideSolsticePivotScroll(parentFraction = 0.28f) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!layoutInfo.isTv && applySystemBarInsets) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = PaddingValues(
                    top = if (layoutInfo.isTv) safeV else 10.dp,
                    bottom = if (layoutInfo.isTv) safeV + 32.dp else 28.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Header
                item(key = "discover_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = safeH)
                            .solsticeFocusGroup(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (showBackButton) {
                            SolsticeCircularGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = onNavigateBack,
                                size = 44.dp,
                            )
                        }
                        SolsticeSectionHeader(
                            title = "Discover",
                            accentPeriod = true,
                            countText = if (uiState.activeTab == DiscoverHubTab.MY_REQUESTS) {
                                "${uiState.requests.size} requests"
                            } else {
                                "${uiState.visibleItems.size} titles"
                            },
                            modifier = Modifier.weight(1f),
                        )
                        SolsticeCircularGlassIconButton(
                            icon = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Discover",
                            onClick = viewModel::refresh,
                            size = 42.dp,
                        )
                        SolsticeGlassPillButton(
                            text = if (layoutInfo.isCompactPhone) "Seerr" else "Seerr Config",
                            icon = Icons.Rounded.Tune,
                            onClick = onOpenSeerrSettings,
                            height = 40.dp,
                        )
                    }
                }

                // 5-Tab Discover Pill Strip
                item(key = "discover_tabs") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .solsticeFocusGroup(fallback = tabFocusRequester),
                        contentPadding = PaddingValues(horizontal = safeH),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(DiscoverHubTab.entries, key = { it.name }) { tab ->
                            val isSelected = tab == uiState.activeTab
                            SolsticeFilterChip(
                                label = tab.label,
                                selected = isSelected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = if (isSelected) Modifier.focusRequester(tabFocusRequester) else Modifier,
                            )
                        }
                    }
                }

                // Availability + Sort + Genre Filter Bar (for Catalog tabs)
                if (uiState.activeTab != DiscoverHubTab.MY_REQUESTS) {
                    item(key = "discover_filters") {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .solsticeFocusGroup(),
                                contentPadding = PaddingValues(horizontal = safeH),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(DiscoverAvailabilityFilter.entries, key = { "avail_${it.name}" }) { avail ->
                                    SolsticeFilterChip(
                                        label = avail.label,
                                        selected = uiState.availabilityFilter == avail,
                                        onClick = { viewModel.selectAvailabilityFilter(avail) },
                                    )
                                }
                                if (uiState.activeTab == DiscoverHubTab.MOVIES || uiState.activeTab == DiscoverHubTab.TV_SHOWS) {
                                    items(
                                        listOf(
                                            SeerrSortBy.POPULARITY_DESC,
                                            SeerrSortBy.VOTE_AVERAGE_DESC,
                                            SeerrSortBy.RELEASE_DATE_DESC,
                                            SeerrSortBy.TITLE_ASC,
                                        ),
                                        key = { "sort_${it.name}" },
                                    ) { sortBy ->
                                        SolsticeFilterChip(
                                            label = sortBy.displayLabel(),
                                            selected = uiState.filter.sortBy == sortBy,
                                            onClick = { viewModel.updateSort(sortBy) },
                                        )
                                    }
                                }
                            }

                            if (uiState.activeTab == DiscoverHubTab.MOVIES || uiState.activeTab == DiscoverHubTab.TV_SHOWS) {
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .solsticeFocusGroup(),
                                    contentPadding = PaddingValues(horizontal = safeH),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    items(DiscoverFilterCatalog.PopularGenres, key = { "genre_${it.id}" }) { genre ->
                                        SolsticeFilterChip(
                                            label = genre.name,
                                            selected = genre.id in uiState.filter.genreIds,
                                            onClick = { viewModel.toggleGenre(genre.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Banner / Error
                if (!uiState.bannerMessage.isNullOrBlank()) {
                    item(key = "discover_banner") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = safeH)
                                .clip(RoundedCornerShape(14.dp))
                                .background(SolsticeTheme.colorScheme.primaryContainer)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = uiState.bannerMessage.orEmpty(),
                                style = SolsticeTheme.typography.bodyMedium,
                                color = SolsticeTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Close,
                                contentDescription = "Dismiss",
                                onClick = viewModel::dismissBanner,
                                size = 32.dp,
                            )
                        }
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "discover_error") {
                        SolsticeErrorBanner(
                            title = "Could not reach Seerr",
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = viewModel::refresh,
                            modifier = Modifier.padding(horizontal = safeH),
                        )
                    }
                }

                // Content Body
                when {
                    uiState.isLoading -> {
                        item(key = "discover_skel_1") { SolsticePosterRowSkeleton() }
                        item(key = "discover_skel_2") { SolsticePosterRowSkeleton() }
                    }

                    uiState.activeTab == DiscoverHubTab.MY_REQUESTS -> {
                        if (uiState.requests.isEmpty()) {
                            item(key = "requests_empty") {
                                SolsticeEmptyState(
                                    title = "No Requests Yet",
                                    message = "Movies and TV shows you request from Discover will appear here with live availability status.",
                                    icon = Icons.Rounded.TravelExplore,
                                    actionLabel = "Browse Trending",
                                    onActionClick = { viewModel.selectTab(DiscoverHubTab.TRENDING) },
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                            }
                        } else {
                            items(uiState.requests, key = { "req_${it.id}" }) { request ->
                                SeerrRequestRowCard(
                                    request = request,
                                    onOpen = { onOpenSeerrDetail(request.tmdbId, request.mediaType) },
                                    onCancel = { viewModel.cancelRequest(request.id, request.title) },
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                            }
                        }
                    }

                    uiState.visibleItems.isEmpty() -> {
                        item(key = "discover_empty") {
                            SolsticeEmptyState(
                                title = "No matching titles",
                                message = "Try clearing your genre or availability filters to see more releases.",
                                icon = Icons.Rounded.TravelExplore,
                                actionLabel = "Reset Filters",
                                onActionClick = viewModel::clearFilters,
                                modifier = Modifier.padding(horizontal = safeH),
                            )
                        }
                    }

                    else -> {
                        val columns = layoutInfo.posterGridColumns
                        val rows = uiState.visibleItems.chunked(columns)
                        items(rows.size, key = { idx -> "discover_grid_row_$idx" }) { rowIdx ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = safeH)
                                    .solsticeFocusGroup(),
                                horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                            ) {
                                rows[rowIdx].forEach { media ->
                                    Box(modifier = Modifier.weight(1f)) {
                                        DiscoverPosterCard(
                                            item = media,
                                            onClick = { onOpenSeerrDetail(media.tmdbId, media.mediaType) },
                                        )
                                    }
                                }
                                repeat(columns - rows[rowIdx].size) {
                                    Box(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Pagination Load More button
                if (uiState.hasMore && !uiState.isLoading) {
                    item(key = "discover_load_more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = safeH, vertical = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            SolsticePrimaryPillButton(
                                text = if (uiState.isLoadingMore) "Loading more..." else "Load More",
                                enabled = !uiState.isLoadingMore,
                                onClick = viewModel::loadMore,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DiscoverPosterCard(
    item: SeerrMediaItem,
    onClick: () -> Unit,
    cardWidth: androidx.compose.ui.unit.Dp? = null,
) {
    val (statusLabel, statusColor) = seerrStatusPresentation(item.status)
    val year = item.releaseDate?.take(4)
    val typeLabel = when (item.mediaType) {
        SeerrMediaType.MOVIE -> "Movie"
        SeerrMediaType.TV -> "Series"
        SeerrMediaType.PERSON -> "Person"
    }
    SolsticePosterCard(
        title = item.title,
        subtitle = listOfNotNull(year, typeLabel).joinToString(" · "),
        imageUrl = item.posterUrl,
        badges = SolsticeCardBadges(
            rating = item.voteAverage?.takeIf { it > 0f }?.let { String.format(Locale.US, "%.1f", it) },
            statusLabel = statusLabel,
            statusColor = statusColor,
            qualityTag = if (item.status4k == SeerrAvailabilityStatus.AVAILABLE) "4K" else null,
        ),
        cardWidth = cardWidth,
        onClick = onClick,
    )
}

@Composable
private fun SeerrRequestRowCard(
    request: SeerrRequest,
    onOpen: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)
    val (statusLabel, statusColor) = seerrStatusPresentation(request.status)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onOpen,
                focusedScale = 1.015f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AsyncImage(
            model = request.posterUrl,
            contentDescription = request.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .width(56.dp)
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(10.dp))
                .background(colorScheme.surfaceContainerHigh),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = request.title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SolsticeTechBadge(text = statusLabel, accentColor = statusColor)
                if (request.is4k) {
                    SolsticeTechBadge(text = "4K", accentColor = colorScheme.primary)
                }
                if (request.seasons.isNotEmpty()) {
                    SolsticeTechBadge(text = "Seasons: ${request.seasons.joinToString(",")}")
                }
            }
            if (!request.requestedBy.isNullOrBlank()) {
                Text(
                    text = "Requested by ${request.requestedBy}",
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        if (request.canCancel) {
            Spacer(modifier = Modifier.width(4.dp))
            SolsticeGlassPillButton(
                text = "Cancel",
                icon = Icons.Rounded.Cancel,
                height = 40.dp,
                onClick = onCancel,
            )
        }
    }
}

internal fun seerrStatusPresentation(status: SeerrAvailabilityStatus): Pair<String, Color> = when (status) {
    SeerrAvailabilityStatus.AVAILABLE -> "Available" to SolsticePalette.Success
    SeerrAvailabilityStatus.PARTIALLY_AVAILABLE -> "Partial" to SolsticePalette.Warning
    SeerrAvailabilityStatus.PENDING -> "Pending" to SolsticePalette.TileOrchid
    SeerrAvailabilityStatus.PROCESSING -> "Processing" to SolsticePalette.TileCyan
    SeerrAvailabilityStatus.BLOCKLISTED -> "Blocklisted" to SolsticePalette.Error
    SeerrAvailabilityStatus.DELETED -> "Removed" to SolsticePalette.QuietInk
    SeerrAvailabilityStatus.UNKNOWN -> "Request" to SolsticePalette.TileCyan
}
