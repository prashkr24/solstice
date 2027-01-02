package app.solstice.jellyfin.feature.search

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SeerrMediaType

/**
 * Unified 15-type Jellyfin + Seerr Search Screen with Voice Search (`SpeechRecognizer` + RMS meter),
 * Grouped vs Combined relevance ranking, and Recent Search History.
 */
@Composable
fun SearchScreen(
    initialQuery: String? = null,
    voiceAutoStart: Boolean = false,
    onNavigateBack: () -> Unit = {},
    onOpenMediaItem: (MediaItem) -> Unit = {},
    onOpenPerson: (personId: String, name: String) -> Unit = { _, _ -> },
    onPlayLiveChannel: (channelId: String) -> Unit = {},
    onOpenLiveTvGuide: () -> Unit = {},
    onOpenSeerrItem: (tmdbId: Int, mediaType: SeerrMediaType) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val inputFocusRequester = remember { FocusRequester() }

    val voiceController = remember(context) {
        VoiceSearchController(
            context = context,
            scope = coroutineScope,
            onListeningStarted = viewModel::onVoiceListeningStarted,
            onRmsChanged = viewModel::onVoiceRmsChanged,
            onCountdownTick = viewModel::onVoiceCountdownTick,
            onPartialResult = viewModel::onVoicePartialTranscript,
            onFinalResult = viewModel::onVoiceFinalTranscript,
            onError = { message -> viewModel.onVoiceError(message, permissionRequired = false) },
        )
    }

    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            voiceController.startListening()
        } else {
            viewModel.onVoiceError(
                message = "Microphone permission is needed to use Voice Search.",
                permissionRequired = true,
            )
        }
    }

    fun triggerVoiceSearch() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            voiceController.startListening()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(initialQuery, voiceAutoStart) {
        viewModel.applyInitialQueryIfNeeded(initialQuery)
        if (voiceAutoStart) {
            triggerVoiceSearch()
        } else if (layoutInfo.isTv) {
            runCatching { inputFocusRequester.requestFocus() }
        }
    }

    fun handleMediaClick(item: MediaItem) {
        viewModel.recordCurrentQueryInHistory()
        when (item.type) {
            MediaType.PERSON -> onOpenPerson(item.id, item.name)
            MediaType.LIVE_TV_PROGRAM -> viewModel.openLiveProgramSheet(item)
            MediaType.LIVE_TV_CHANNEL -> onPlayLiveChannel(item.id)
            else -> onOpenMediaItem(item)
        }
    }

    val safeH = layoutInfo.horizontalSafePadding
    val safeV = layoutInfo.verticalSafePadding

    SolsticeAmbientCanvas(
        modifier = modifier.fillMaxSize(),
        glowColor = SolsticePalette.TileCyan,
        glowAlpha = 0.14f,
    ) {
        ProvideSolsticePivotScroll(parentFraction = 0.28f) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                                .imePadding()
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = PaddingValues(top = safeV, bottom = safeV + 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Header + Editorial Title
                item(key = "search_title") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = safeH),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        SolsticeCircularGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onNavigateBack,
                            size = 44.dp,
                        )
                        SolsticeSectionHeader(
                            title = "Search",
                            accentPeriod = true,
                            countText = if (uiState.hasActiveQuery && !uiState.isSearching) {
                                "${uiState.totalResultCount} results"
                            } else {
                                null
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Frosted Search Bar + Voice + Grouped/Combined Toggle
                item(key = "search_input_bar") {
                    SearchInputHeaderBar(
                        query = uiState.query,
                        showVoiceButton = uiState.showVoiceSearchButton,
                        isListeningVoice = uiState.voiceState is VoiceSearchState.Listening,
                        layoutMode = uiState.layoutMode,
                        inputFocusRequester = inputFocusRequester,
                        onQueryChanged = viewModel::onQueryChanged,
                        onSubmit = viewModel::submitQuery,
                        onClear = viewModel::clearQuery,
                        onStartVoice = ::triggerVoiceSearch,
                        onToggleLayoutMode = viewModel::toggleLayoutMode,
                        modifier = Modifier.padding(horizontal = safeH),
                    )
                }

                // 15 Jellyfin Types + Seerr Filter Pill Bar
                item(key = "search_type_filters") {
                    SearchTypeFilterStrip(
                        uiState = uiState,
                        onSelectFilter = viewModel::selectTypeFilter,
                        onToggleSeerr = viewModel::toggleSeerrInclusion,
                        contentPadding = PaddingValues(horizontal = safeH),
                    )
                }

                // Error Banner
                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "search_error") {
                        SolsticeErrorBanner(
                            title = "Search failed",
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = viewModel::retrySearch,
                            modifier = Modifier.padding(horizontal = safeH),
                        )
                    }
                }

                // Body States: Empty/Recent History vs Loading vs Results
                when {
                    !uiState.hasActiveQuery -> {
                        if (uiState.recentQueries.isNotEmpty()) {
                            item(key = "search_recent_history") {
                                RecentSearchHistoryCard(
                                    recentQueries = uiState.recentQueries,
                                    onSelectRecent = viewModel::selectRecentQuery,
                                    onClearHistory = viewModel::clearSearchHistory,
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                            }
                        } else {
                            item(key = "search_idle_prompt") {
                                SolsticeEmptyState(
                                    title = "Find anything in your cinema",
                                    message = "Search across all 15 Jellyfin media types — movies, shows, episodes, actors, live channels, music, photos — plus Seerr Discover.",
                                    icon = Icons.Rounded.TravelExplore,
                                    actionLabel = if (uiState.showVoiceSearchButton) "Try Voice Search" else null,
                                    onActionClick = if (uiState.showVoiceSearchButton) ::triggerVoiceSearch else null,
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                            }
                        }
                    }

                    uiState.isSearching && uiState.totalResultCount == 0 -> {
                        item(key = "search_skeleton_1") { SolsticePosterRowSkeleton() }
                        item(key = "search_skeleton_2") { SolsticePosterRowSkeleton() }
                    }

                    uiState.totalResultCount == 0 -> {
                        item(key = "search_no_results") {
                            SolsticeEmptyState(
                                title = "No matches for \"${uiState.submittedQuery.ifBlank { uiState.query }}\"",
                                message = "Try a shorter keyword, switch the media type filter back to All, or try Voice Search.",
                                icon = Icons.Rounded.SearchOff,
                                actionLabel = "Clear Search",
                                onActionClick = viewModel::clearQuery,
                                modifier = Modifier.padding(horizontal = safeH),
                            )
                        }
                    }

                    uiState.layoutMode == SearchResultLayoutMode.COMBINED -> {
                        val combined = uiState.visibleCombinedResults
                        val columns = layoutInfo.posterGridColumns
                        if (combined.isNotEmpty()) {
                            item(key = "combined_header") {
                                SolsticeSectionHeader(
                                    title = "Top Matches",
                                    countText = "${combined.size}",
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                            }
                            val rows = combined.chunked(columns)
                            items(rows.size, key = { idx -> "combined_row_$idx" }) { rowIdx ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = safeH)
                                        .solsticeFocusGroup(),
                                    horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                ) {
                                    rows[rowIdx].forEach { mediaItem ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            SearchMediaResultCard(
                                                item = mediaItem,
                                                badgeConfig = uiState.cardBadgeConfig,
                                                onClick = { handleMediaClick(mediaItem) },
                                                cardWidth = null,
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

                    else -> {
                        // Grouped Shelves by Jellyfin MediaType
                        val grouped = uiState.visibleGroupedResults
                        items(grouped, key = { (type, _) -> "group_${type.name}" }) { (type, itemsList) ->
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                SolsticeSectionHeader(
                                    title = type.searchDisplayLabel(),
                                    countText = "${itemsList.size}",
                                    modifier = Modifier.padding(horizontal = safeH),
                                )
                                LazyRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .solsticeFocusGroup(),
                                    contentPadding = PaddingValues(horizontal = safeH),
                                    horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                ) {
                                    items(itemsList, key = { it.id }) { mediaItem ->
                                        SearchMediaResultCard(
                                            item = mediaItem,
                                            badgeConfig = uiState.cardBadgeConfig,
                                            onClick = { handleMediaClick(mediaItem) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Seerr / Jellyseerr Discover Shelf (always shown below local results when available)
                val seerrItems = uiState.visibleSeerrResults
                if (seerrItems.isNotEmpty()) {
                    item(key = "seerr_results_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SolsticeSectionHeader(
                                title = "Request on Seerr",
                                countText = "${seerrItems.size}",
                                modifier = Modifier.padding(horizontal = safeH),
                            )
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .solsticeFocusGroup(),
                                contentPadding = PaddingValues(horizontal = safeH),
                                horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                            ) {
                                items(seerrItems, key = { "${it.mediaType.name}_${it.tmdbId}" }) { seerrItem ->
                                    SeerrSearchResultCard(
                                        item = seerrItem,
                                        onClick = {
                                            viewModel.recordCurrentQueryInHistory()
                                            onOpenSeerrItem(seerrItem.tmdbId, seerrItem.mediaType)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Voice Search Animated Modal
    VoiceSearchOverlayDialog(
        voiceState = uiState.voiceState,
        onStop = {
            voiceController.stopListening()
            viewModel.dismissVoiceOverlay()
        },
        onRetry = ::triggerVoiceSearch,
        onDismiss = {
            voiceController.stopListening()
            viewModel.dismissVoiceOverlay()
        },
    )

    // Live TV Program Quick Dialog
    uiState.selectedLiveProgram?.let { liveProgram ->
        LiveProgramQuickDialog(
            program = liveProgram,
            onWatchLive = onPlayLiveChannel,
            onOpenLiveTvGuide = onOpenLiveTvGuide,
            onDismiss = viewModel::dismissLiveProgramSheet,
        )
    }
}
