package app.solstice.jellyfin.feature.livetv

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.PulsingLiveDot
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.LiveTvTab
import app.solstice.jellyfin.core.model.ProgramCategory
import kotlinx.coroutines.delay

/**
 * Primary Live TV Hub screen supporting 10-foot Android TV D-pad ergonomics and Phone/Tablet touch.
 *
 * Tabs: `Guide` (48h 2D EPG), `On Now`, `Channels`, `Recordings`, `Schedule / Timers`.
 */
@Composable
fun LiveTvScreen(
    onPlayItem: (itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: LiveTvTab = LiveTvTab.GUIDE,
    applySystemBarInsets: Boolean = false,
    onNavigateBack: (() -> Unit)? = null,
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab) {
        viewModel.setInitialTabIfNeeded(initialTab)
    }

    // Keep Now-line & clock synchronized every 30s
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            viewModel.tickClock()
        }
    }

    // Auto-dismiss transient status toasts
    LaunchedEffect(uiState.statusMessage) {
        if (uiState.statusMessage != null) {
            delay(3_200L)
            viewModel.clearStatusMessage()
        }
    }

    LiveTvScreenContent(
        uiState = uiState,
        onSelectTab = viewModel::selectTab,
        onTuneChannel = onPlayItem,
        onPlayRecording = onPlayItem,
        onFocusProgram = viewModel::focusProgram,
        onOpenProgramSheet = viewModel::openProgramSheet,
        onDismissProgramSheet = viewModel::dismissProgramSheet,
        onToggleFavoriteChannel = viewModel::toggleFavoriteChannel,
        onRecordOnce = viewModel::scheduleRecordOnce,
        onRecordSeries = viewModel::scheduleRecordSeries,
        onCancelTimer = viewModel::cancelTimer,
        onCancelSeriesTimer = viewModel::cancelSeriesTimer,
        onToggleFavoritesFilter = viewModel::toggleFavoritesFilter,
        onToggleHdFilter = viewModel::toggleHdFilter,
        onSelectCategoryFilter = viewModel::selectCategoryFilter,
        onToggleShowIndicators = viewModel::toggleShowIndicators,
        onClearFilters = viewModel::clearAllFilters,
        onSetCategorySheetVisible = viewModel::setCategorySheetVisible,
        onSetGuideOptionsVisible = viewModel::setGuideOptionsSheetVisible,
        onUpdateEpgPreferences = viewModel::updateEpgPreferences,
        onShiftHours = viewModel::shiftTimelineByHours,
        onJumpToNow = viewModel::jumpToNow,
        onLoadMoreChannels = viewModel::loadMoreEpgChannels,
        onSelectRecordingFolder = viewModel::selectRecordingFolder,
        onRequestDeleteRecording = viewModel::requestDeleteRecording,
        onDismissDeleteRecording = viewModel::dismissDeleteRecording,
        onConfirmDeleteRecording = viewModel::confirmDeleteRecording,
        onRefresh = { viewModel.loadInitialData(forceRefresh = true) },
        onNavigateBack = onNavigateBack,
        applySystemBarInsets = applySystemBarInsets,
        modifier = modifier,
    )
}

/**
 * Dedicated Recordings route entrypoint (`AppRoute.LiveTvRecordings`) sharing [LiveTvViewModel].
 */
@Composable
fun LiveTvRecordingsScreen(
    onPlayRecording: (recordingId: String) -> Unit,
    modifier: Modifier = Modifier,
    folderId: String? = null,
    onNavigateBack: (() -> Unit)? = null,
    viewModel: LiveTvViewModel = hiltViewModel(),
) {
    LaunchedEffect(folderId) {
        viewModel.setInitialTabIfNeeded(LiveTvTab.RECORDINGS)
        if (folderId != null) {
            viewModel.selectRecordingFolder(folderId)
        }
    }

    LiveTvScreen(
        onPlayItem = onPlayRecording,
        initialTab = LiveTvTab.RECORDINGS,
        applySystemBarInsets = true,
        onNavigateBack = onNavigateBack,
        viewModel = viewModel,
        modifier = modifier,
    )
}

@Composable
internal fun LiveTvScreenContent(
    uiState: LiveTvUiState,
    onSelectTab: (LiveTvTab) -> Unit,
    onTuneChannel: (String) -> Unit,
    onPlayRecording: (String) -> Unit,
    onFocusProgram: (app.solstice.jellyfin.core.model.TvProgram, app.solstice.jellyfin.core.model.TvChannel) -> Unit,
    onOpenProgramSheet: (app.solstice.jellyfin.core.model.TvProgram, app.solstice.jellyfin.core.model.TvChannel) -> Unit,
    onDismissProgramSheet: () -> Unit,
    onToggleFavoriteChannel: (String) -> Unit,
    onRecordOnce: (app.solstice.jellyfin.core.model.TvProgram) -> Unit,
    onRecordSeries: (app.solstice.jellyfin.core.model.TvProgram) -> Unit,
    onCancelTimer: (String) -> Unit,
    onCancelSeriesTimer: (String) -> Unit,
    onToggleFavoritesFilter: () -> Unit,
    onToggleHdFilter: () -> Unit,
    onSelectCategoryFilter: (ProgramCategory?) -> Unit,
    onToggleShowIndicators: () -> Unit,
    onClearFilters: () -> Unit,
    onSetCategorySheetVisible: (Boolean) -> Unit,
    onSetGuideOptionsVisible: (Boolean) -> Unit,
    onUpdateEpgPreferences: ((app.solstice.jellyfin.core.model.EpgPreferences) -> app.solstice.jellyfin.core.model.EpgPreferences) -> Unit,
    onShiftHours: (Int) -> Unit,
    onJumpToNow: () -> Unit,
    onLoadMoreChannels: () -> Unit,
    onSelectRecordingFolder: (String?) -> Unit,
    onRequestDeleteRecording: (app.solstice.jellyfin.core.model.RecordingItem) -> Unit,
    onDismissDeleteRecording: () -> Unit,
    onConfirmDeleteRecording: () -> Unit,
    onRefresh: () -> Unit,
    onNavigateBack: (() -> Unit)?,
    applySystemBarInsets: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val gridFocusRequester = remember { FocusRequester() }

    SolsticeAmbientCanvas(
        glowColor = extended.tileTangerine,
        glowAlpha = 0.14f,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!layoutInfo.isTv && applySystemBarInsets) {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    } else {
                        Modifier
                    },
                )
                .padding(
                    top = if (layoutInfo.isTv) 4.dp else 10.dp,
                    bottom = if (layoutInfo.isTv) 6.dp else 0.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 6.dp else 8.dp),
        ) {
            // Top Editorial Header + Pulsing LIVE Badge + Quick Actions
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layoutInfo.horizontalSafePadding)
                    .solsticeFocusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (layoutInfo.isCompactPhone) 8.dp else 10.dp),
            ) {
                if (onNavigateBack != null && !layoutInfo.isTv && (applySystemBarInsets || !layoutInfo.isCompactPhone)) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        size = 42.dp,
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    SolsticeSectionHeader(
                        title = "Live TV",
                        accentPeriod = true,
                        liveBadgeText = if (uiState.activeRecordingsCount > 0 && !layoutInfo.isCompactPhone) {
                            "LIVE · ${uiState.activeRecordingsCount} REC"
                        } else {
                            "LIVE"
                        },
                        onLiveBadgeClick = onJumpToNow,
                    )
                }

                // Only show inline clock when Top Glass Bar clock is absent (Tablet / Phone Landscape / standalone Recordings)
                if (!layoutInfo.isCompactPhone && (!layoutInfo.isTv || applySystemBarInsets)) {
                    Text(
                        text = formatEpgTime(uiState.nowEpochMs),
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                if (!layoutInfo.isCompactPhone && uiState.activeTab == LiveTvTab.GUIDE) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.FastRewind,
                        contentDescription = "Rewind guide 2 hours",
                        onClick = { onShiftHours(-2) },
                        size = if (layoutInfo.isTv) 36.dp else 40.dp,
                    )
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.FastForward,
                        contentDescription = "Advance guide 2 hours",
                        onClick = { onShiftHours(2) },
                        size = if (layoutInfo.isTv) 36.dp else 40.dp,
                    )
                }

                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Tune,
                    contentDescription = "Guide Options",
                    onClick = { onSetGuideOptionsVisible(true) },
                    size = if (layoutInfo.isTv) 36.dp else 40.dp,
                )

                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh Live TV",
                    onClick = onRefresh,
                    size = if (layoutInfo.isTv) 36.dp else 40.dp,
                )
            }

            // Primary Pill Tabs (+ Inline Filters on TV so the 48h EPG grid fits 4+ full channel rows!)
            val orderedTabs = remember {
                listOf(
                    LiveTvTab.GUIDE to ("Guide" to Icons.Rounded.CalendarMonth),
                    LiveTvTab.ON_NOW to ("On Now" to Icons.Rounded.LiveTv),
                    LiveTvTab.CHANNELS to ("Channels" to Icons.Rounded.Tv),
                    LiveTvTab.RECORDINGS to ("Recordings" to Icons.Rounded.VideoLibrary),
                    LiveTvTab.DVR_SCHEDULE to ("Schedule / Timers" to Icons.Rounded.Schedule),
                )
            }
            val showFilters = uiState.activeTab in setOf(LiveTvTab.GUIDE, LiveTvTab.CHANNELS, LiveTvTab.ON_NOW)

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items(orderedTabs, key = { it.first.name }) { (tab, labelAndIcon) ->
                    SolsticeFilterChip(
                        label = labelAndIcon.first,
                        leadingIcon = labelAndIcon.second,
                        selected = uiState.activeTab == tab,
                        onClick = { onSelectTab(tab) },
                    )
                }
                if (layoutInfo.isTv && showFilters) {
                    item(key = "tv_tab_filter_divider") {
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .width(1.dp)
                                .height(22.dp)
                                .background(extended.glassBorder),
                        )
                    }
                    item(key = "tv_filter_fav") {
                        SolsticeFilterChip(
                            label = "Favorites",
                            leadingIcon = Icons.Rounded.Star,
                            selected = uiState.filters.favoritesOnly,
                            onClick = onToggleFavoritesFilter,
                        )
                    }
                    item(key = "tv_filter_hd") {
                        SolsticeFilterChip(
                            label = "HD",
                            leadingIcon = Icons.Rounded.Hd,
                            selected = uiState.filters.hdOnly,
                            onClick = onToggleHdFilter,
                        )
                    }
                    item(key = "tv_filter_category") {
                        val activeCat = uiState.filters.selectedCategory
                        SolsticeFilterChip(
                            label = activeCat?.displayLabel() ?: "Categories",
                            leadingIcon = Icons.Rounded.Category,
                            selected = activeCat != null,
                            onClick = { onSetCategorySheetVisible(true) },
                        )
                    }
                    item(key = "tv_filter_indicators") {
                        SolsticeFilterChip(
                            label = "Indicators",
                            leadingIcon = Icons.Rounded.Info,
                            selected = uiState.filters.showIndicators,
                            onClick = onToggleShowIndicators,
                        )
                    }
                    if (uiState.filters.activeCount > 0) {
                        item(key = "tv_filter_clear") {
                            SolsticeFilterChip(
                                label = "Clear (${uiState.filters.activeCount})",
                                leadingIcon = Icons.Rounded.Cancel,
                                selected = false,
                                onClick = onClearFilters,
                            )
                        }
                    }
                }
            }

            // Dedicated Filter Chips Row on Phone / Tablet
            if (!layoutInfo.isTv && showFilters) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                    contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "filter_fav") {
                        SolsticeFilterChip(
                            label = "Favorites",
                            leadingIcon = Icons.Rounded.Star,
                            selected = uiState.filters.favoritesOnly,
                            onClick = onToggleFavoritesFilter,
                        )
                    }
                    item(key = "filter_hd") {
                        SolsticeFilterChip(
                            label = "HD",
                            leadingIcon = Icons.Rounded.Hd,
                            selected = uiState.filters.hdOnly,
                            onClick = onToggleHdFilter,
                        )
                    }
                    item(key = "filter_category") {
                        val activeCat = uiState.filters.selectedCategory
                        SolsticeFilterChip(
                            label = activeCat?.displayLabel() ?: "Categories",
                            leadingIcon = Icons.Rounded.Category,
                            selected = activeCat != null,
                            onClick = { onSetCategorySheetVisible(true) },
                        )
                    }
                    item(key = "filter_indicators") {
                        SolsticeFilterChip(
                            label = "Show Indicators",
                            leadingIcon = Icons.Rounded.Info,
                            selected = uiState.filters.showIndicators,
                            onClick = onToggleShowIndicators,
                        )
                    }
                    if (uiState.filters.activeCount > 0) {
                        item(key = "filter_clear") {
                            SolsticeFilterChip(
                                label = "Clear (${uiState.filters.activeCount})",
                                leadingIcon = Icons.Rounded.Cancel,
                                selected = false,
                                onClick = onClearFilters,
                            )
                        }
                    }
                }
            }

            // Error Banner
            if (uiState.errorMessage != null) {
                SolsticeErrorBanner(
                    title = "Unable to load Live TV",
                    message = uiState.errorMessage,
                    onRetry = onRefresh,
                    modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                )
            }

            // Main Tab Content
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                if (uiState.isLoading) {
                    LiveTvLoadingSkeleton(
                        horizontalPadding = layoutInfo.horizontalSafePadding,
                    )
                } else {
                    when (uiState.activeTab) {
                        LiveTvTab.GUIDE -> EpgTimelineGuideContent(
                            uiState = uiState,
                            onFocusProgram = onFocusProgram,
                            onProgramClick = onOpenProgramSheet,
                            onTuneChannel = onTuneChannel,
                            onRecordOnce = onRecordOnce,
                            onRecordSeries = onRecordSeries,
                            onCancelTimer = onCancelTimer,
                            onCancelSeriesTimer = onCancelSeriesTimer,
                            onToggleFavoriteChannel = onToggleFavoriteChannel,
                            onShiftHours = onShiftHours,
                            onJumpToNow = onJumpToNow,
                            onLoadMoreChannels = onLoadMoreChannels,
                            onClearFilters = onClearFilters,
                            gridFocusRequester = gridFocusRequester,
                        )
                        LiveTvTab.ON_NOW -> LiveTvOnNowTabContent(
                            uiState = uiState,
                            onTuneChannel = onTuneChannel,
                            onProgramClick = onOpenProgramSheet,
                            onClearFilters = onClearFilters,
                        )
                        LiveTvTab.CHANNELS -> LiveTvChannelsTabContent(
                            uiState = uiState,
                            onTuneChannel = onTuneChannel,
                            onToggleFavoriteChannel = onToggleFavoriteChannel,
                            onClearFilters = onClearFilters,
                        )
                        LiveTvTab.RECORDINGS -> LiveTvRecordingsTabContent(
                            recordings = uiState.recordings,
                            recordingFolders = uiState.recordingFolders,
                            selectedFolderId = uiState.selectedRecordingFolderId,
                            enableMediaManagement = uiState.enableMediaManagement,
                            onSelectFolder = onSelectRecordingFolder,
                            onPlayRecording = onPlayRecording,
                            onRequestDeleteRecording = onRequestDeleteRecording,
                        )
                        LiveTvTab.DVR_SCHEDULE -> LiveTvScheduleTabContent(
                            timers = uiState.scheduledTimers,
                            seriesTimers = uiState.seriesTimers,
                            busyIds = uiState.busyActionIds,
                            onCancelTimer = onCancelTimer,
                            onCancelSeriesTimer = onCancelSeriesTimer,
                        )
                    }
                }
            }
        }

        // Transient Toast Pill (Recording scheduled, favorite toggled, etc.)
        AnimatedVisibility(
            visible = uiState.statusMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (layoutInfo.isTv) 36.dp else 24.dp),
        ) {
            uiState.statusMessage?.let { msg ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(24.dp))
                        .background(colorScheme.surfaceContainerHighest)
                        .border(1.dp, colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PulsingLiveDot(dotSize = 5.dp, color = colorScheme.primary)
                    Text(
                        text = msg,
                        style = SolsticeTheme.typography.titleSmall,
                        color = colorScheme.onBackground,
                    )
                }
            }
        }
    }

    // Program Action Sheet / TV Dialog
    val sheetCtx = uiState.activeProgramSheet
    if (sheetCtx != null) {
        val program = sheetCtx.program
        val channel = sheetCtx.channel
        val actions = buildList {
            add(
                SolsticeContextAction(
                    id = "watch_now",
                    label = "Watch ${channel.name} Now",
                    subtitle = formatEpgRange(program.startEpochMs, program.endEpochMs),
                    icon = Icons.Rounded.PlayArrow,
                    onClick = { onTuneChannel(channel.id) },
                ),
            )
            if (!program.isPlaceholderGap) {
                val timerId = program.timerId
                if (timerId != null) {
                    add(
                        SolsticeContextAction(
                            id = "cancel_timer",
                            label = "Cancel Recording Timer",
                            subtitle = "Remove this scheduled recording",
                            icon = Icons.Rounded.Cancel,
                            isDestructive = true,
                            onClick = { onCancelTimer(timerId) },
                        ),
                    )
                } else {
                    add(
                        SolsticeContextAction(
                            id = "record_once",
                            label = "Record Once",
                            subtitle = "Record this broadcast to DVR",
                            icon = Icons.Rounded.FiberManualRecord,
                            onClick = { onRecordOnce(program) },
                        ),
                    )
                }

                val seriesTimerId = program.seriesTimerId
                if (seriesTimerId != null) {
                    add(
                        SolsticeContextAction(
                            id = "cancel_series",
                            label = "Cancel Series Recording",
                            subtitle = "Stop recurring recordings for this show",
                            icon = Icons.Rounded.Cancel,
                            isDestructive = true,
                            onClick = { onCancelSeriesTimer(seriesTimerId) },
                        ),
                    )
                } else {
                    add(
                        SolsticeContextAction(
                            id = "record_series",
                            label = "Record Series",
                            subtitle = "Automatically record upcoming episodes",
                            icon = Icons.Rounded.Repeat,
                            onClick = { onRecordSeries(program) },
                        ),
                    )
                }
            }
            add(
                SolsticeContextAction(
                    id = "toggle_fav_channel",
                    label = if (channel.isFavorite) "Remove Favorite Channel" else "Add to Favorite Channels",
                    subtitle = channel.name,
                    icon = if (channel.isFavorite) Icons.Rounded.StarBorder else Icons.Rounded.Star,
                    onClick = { onToggleFavoriteChannel(channel.id) },
                ),
            )
        }

        SolsticeContextSheet(
            visible = true,
            title = program.title,
            subtitle = buildString {
                if (!channel.number.isNullOrBlank()) append("${channel.number} ")
                append(channel.name)
                append(" · ")
                append(formatEpgRange(program.startEpochMs, program.endEpochMs))
            },
            actions = actions,
            onDismiss = onDismissProgramSheet,
        )
    }

    // Category Filter Sheet / Dialog
    if (uiState.showCategorySheet) {
        val categories = listOf<ProgramCategory?>(
            null,
            ProgramCategory.MOVIE,
            ProgramCategory.SPORTS,
            ProgramCategory.NEWS,
            ProgramCategory.KIDS,
            ProgramCategory.LIVE,
            ProgramCategory.PREMIERE,
            ProgramCategory.SERIES,
            ProgramCategory.REPEAT,
        )
        val actions = categories.map { cat ->
            SolsticeContextAction(
                id = "cat_${cat?.name ?: "ALL"}",
                label = cat?.displayLabel() ?: "All Categories",
                subtitle = if (uiState.filters.selectedCategory == cat) "Currently active" else null,
                icon = Icons.Rounded.Category,
                onClick = { onSelectCategoryFilter(cat) },
            )
        }
        SolsticeContextSheet(
            visible = true,
            title = "Filter by Program Category",
            actions = actions,
            onDismiss = { onSetCategorySheetVisible(false) },
        )
    }

    // Guide Display Options Sheet / Dialog
    if (uiState.showGuideOptionsSheet) {
        val prefs = uiState.epgPreferences
        val actions = listOf(
            SolsticeContextAction(
                id = "opt_header",
                label = if (prefs.showHeader) "Hide Focused Program Banner" else "Show Focused Program Banner",
                subtitle = "Details & quick actions above the TV guide",
                icon = Icons.Rounded.Info,
                onClick = { onUpdateEpgPreferences { it.copy(showHeader = !it.showHeader) } },
            ),
            SolsticeContextAction(
                id = "opt_color",
                label = if (prefs.colorCodePrograms) "Disable Category Color-Coding" else "Enable Category Color-Coding",
                subtitle = "Color-code Movies, Sports, News, Kids, Live & Premiere",
                icon = Icons.Rounded.Category,
                onClick = { onUpdateEpgPreferences { it.copy(colorCodePrograms = !it.colorCodePrograms) } },
            ),
            SolsticeContextAction(
                id = "opt_fav_first",
                label = if (prefs.favoriteChannelsFirst) "Don't Pin Favorites First" else "Pin Favorite Channels First",
                subtitle = "Keep starred channels at the top of the EPG",
                icon = Icons.Rounded.Star,
                onClick = { onUpdateEpgPreferences { it.copy(favoriteChannelsFirst = !it.favoriteChannelsFirst) } },
            ),
            SolsticeContextAction(
                id = "opt_recent",
                label = if (prefs.sortByRecentlyWatched) "Sort by Channel Number" else "Sort by Recently Watched",
                subtitle = "Order channels by your viewing history",
                icon = Icons.Rounded.Schedule,
                onClick = { onUpdateEpgPreferences { it.copy(sortByRecentlyWatched = !it.sortByRecentlyWatched) } },
            ),
            SolsticeContextAction(
                id = "opt_instant",
                label = if (prefs.instantTune) "Open Details Before Tuning" else "Instant Tune on Live Click",
                subtitle = "Immediately play currently airing programs when clicked",
                icon = Icons.Rounded.PlayArrow,
                onClick = { onUpdateEpgPreferences { it.copy(instantTune = !it.instantTune) } },
            ),
        )
        SolsticeContextSheet(
            visible = true,
            title = "TV Guide Preferences",
            actions = actions,
            onDismiss = { onSetGuideOptionsVisible(false) },
        )
    }

    // Delete Recording Confirmation Dialog
    uiState.pendingDeleteRecording?.let { rec ->
        Dialog(
            onDismissRequest = onDismissDeleteRecording,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 320.dp, max = 440.dp)
                    .clip(RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                    .background(colorScheme.surface)
                    .border(1.dp, extended.glassBorder, RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Delete Recording?",
                    style = SolsticeTheme.typography.titleLarge,
                    color = colorScheme.onBackground,
                )
                Text(
                    text = "Permanently remove \"${rec.name}\" from your Jellyfin server? This cannot be undone.",
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    SolsticeGlassPillButton(
                        text = "Keep",
                        onClick = onDismissDeleteRecording,
                        height = 44.dp,
                    )
                    SolsticePrimaryPillButton(
                        text = "Delete",
                        icon = Icons.Rounded.DeleteOutline,
                        onClick = onConfirmDeleteRecording,
                        height = 44.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveTvLoadingSkeleton(
    horizontalPadding: androidx.compose.ui.unit.Dp,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = horizontalPadding, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SolsticeShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp),
            shape = RoundedCornerShape(16.dp),
        )
        repeat(6) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SolsticeShimmerBox(
                    modifier = Modifier
                        .size(width = 140.dp, height = 58.dp),
                    shape = RoundedCornerShape(10.dp),
                )
                SolsticeShimmerBox(
                    modifier = Modifier
                        .weight(1f)
                        .height(58.dp),
                    shape = RoundedCornerShape(10.dp),
                )
                SolsticeShimmerBox(
                    modifier = Modifier
                        .weight(1.3f)
                        .height(58.dp),
                    shape = RoundedCornerShape(10.dp),
                )
            }
        }
    }
}
