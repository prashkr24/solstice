package app.solstice.jellyfin.feature.livetv

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.PulsingLiveDot
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val TimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
private val ShortDayFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE", Locale.US)

fun formatEpgTime(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(TimeFormatter)

fun formatEpgRange(startEpochMs: Long, endEpochMs: Long): String =
    "${formatEpgTime(startEpochMs)} – ${formatEpgTime(endEpochMs)}"

/**
 * Full 48-Hour 2D EPG Program Guide Grid.
 *
 * Architecture:
 * - Sticky top 30-min time ruler (`Space Grotesk` tabular numerals) + live Now-Line accent bar
 * - Sticky left channel column (logo + number + name + favorite badge)
 * - Synchronized horizontal `ScrollState` shared between time ruler and every channel row
 * - Lazy vertical channel list with rolling pagination (`onLoadMoreChannels`)
 * - Hardware TV remote shortcuts (`FF`/`RW` +/- 2 hours, `CH+`/`CH-` page 6 channels)
 * - Focused program detail banner with instant `Watch Now`, `Record Once`, `Record Series`, `Cancel Timer`
 */
@Composable
fun EpgTimelineGuideContent(
    uiState: LiveTvUiState,
    onFocusProgram: (TvProgram, TvChannel) -> Unit,
    onProgramClick: (TvProgram, TvChannel) -> Unit,
    onTuneChannel: (String) -> Unit,
    onRecordOnce: (TvProgram) -> Unit,
    onRecordSeries: (TvProgram) -> Unit,
    onCancelTimer: (String) -> Unit,
    onCancelSeriesTimer: (String) -> Unit,
    onToggleFavoriteChannel: (String) -> Unit,
    onShiftHours: (Int) -> Unit,
    onJumpToNow: () -> Unit,
    onLoadMoreChannels: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
    gridFocusRequester: FocusRequester = remember { FocusRequester() },
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val channels = uiState.visibleChannels
    if (channels.isEmpty()) {
        SolsticeEmptyState(
            title = if (uiState.filters.activeCount > 0) "No channels match your filters" else "No TV guide data",
            message = if (uiState.filters.activeCount > 0) {
                "Try clearing Favorites, HD, or category filters to view all available channels."
            } else {
                "Configure a Live TV tuner or XMLTV guide source on your Jellyfin server to populate the 48-hour EPG."
            },
            icon = Icons.Rounded.LiveTv,
            actionLabel = if (uiState.filters.activeCount > 0) "Clear Filters" else null,
            onActionClick = if (uiState.filters.activeCount > 0) onClearFilters else null,
            modifier = modifier,
        )
        return
    }

    val horizontalScrollState = rememberScrollState()
    val channelListState = rememberLazyListState()

    val dpPerMinute: Dp = if (layoutInfo.isTv) 4.5.dp else 3.6.dp
    val channelColWidth: Dp = when {
        layoutInfo.isTv -> 176.dp
        layoutInfo.isTablet -> 148.dp
        else -> 104.dp
    }
    val rowHeight: Dp = if (layoutInfo.isTv) 66.dp else 62.dp
    val slotCount = LiveTvUiState.EPG_WINDOW_HOURS * 2 // 96 x 30-min slots = 48 hours
    val slotWidth = dpPerMinute * 30f
    val totalTimelineWidth = slotWidth * slotCount

    val dpPerMinutePx = with(density) { dpPerMinute.toPx() }
    val nowOffsetDp = remember(uiState.nowEpochMs, uiState.windowStartEpochMs, dpPerMinute) {
        val minutes = ((uiState.nowEpochMs - uiState.windowStartEpochMs) / 60_000f)
            .coerceIn(0f, LiveTvUiState.EPG_WINDOW_HOURS * 60f)
        dpPerMinute * minutes
    }

    // Respond to explicit timeline jump commands (+2h, -2h, Jump to Now)
    LaunchedEffect(uiState.timelineScrollRevision, uiState.windowStartEpochMs) {
        val minutesOffset = ((uiState.timelineScrollTargetEpochMs - uiState.windowStartEpochMs) / 60_000f)
            .coerceAtLeast(0f)
        val targetPx = (minutesOffset * dpPerMinutePx).roundToInt()
        horizontalScrollState.animateScrollTo(targetPx)
    }

    // Rolling windowed pagination as user nears end of loaded channels
    val shouldLoadMore by remember {
        derivedStateOf {
            val lastVisible = channelListState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            uiState.hasMoreChannels && !uiState.isLoadingMoreChannels && lastVisible >= (channels.size - 8)
        }
    }
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) onLoadMoreChannels()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        onShiftHours(2)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                        onShiftHours(-2)
                        true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_UP -> {
                        scope.launch {
                            val target = (channelListState.firstVisibleItemIndex - 6).coerceAtLeast(0)
                            channelListState.animateScrollToItem(target)
                        }
                        true
                    }
                    AndroidKeyEvent.KEYCODE_CHANNEL_DOWN -> {
                        scope.launch {
                            val target = (channelListState.firstVisibleItemIndex + 6)
                                .coerceAtMost((channels.size - 1).coerceAtLeast(0))
                            channelListState.animateScrollToItem(target)
                        }
                        true
                    }
                    else -> false
                }
            },
        verticalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 10.dp else 8.dp),
    ) {
        // Top Focused Program Detail Banner (TV default when showHeader is enabled)
        if (uiState.epgPreferences.showHeader && layoutInfo.isTv) {
            uiState.focusedProgram?.let { selected ->
                FocusedProgramDetailBanner(
                    context = selected,
                    nowEpochMs = uiState.nowEpochMs,
                    isBusy = selected.program.id in uiState.busyActionIds ||
                        selected.program.timerId in uiState.busyActionIds ||
                        selected.program.seriesTimerId in uiState.busyActionIds,
                    onWatchNow = { onTuneChannel(selected.channel.id) },
                    onRecordOnce = { onRecordOnce(selected.program) },
                    onRecordSeries = { onRecordSeries(selected.program) },
                    onCancelTimer = { timerId -> onCancelTimer(timerId) },
                    onCancelSeriesTimer = { seriesId -> onCancelSeriesTimer(seriesId) },
                    onToggleFavoriteChannel = { onToggleFavoriteChannel(selected.channel.id) },
                    modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                )
            }
        }

        // Main 2D Guide Surface
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = if (layoutInfo.isTv) layoutInfo.horizontalSafePadding else 0.dp)
                .clip(RoundedCornerShape(if (layoutInfo.isTv) 18.dp else 14.dp))
                .background(SolsticeTheme.colorScheme.surface)
                .border(
                    width = 1.dp,
                    color = SolsticeTheme.extended.glassBorder,
                    shape = RoundedCornerShape(if (layoutInfo.isTv) 18.dp else 14.dp),
                ),
        ) {
            // Sticky Top 30-Min Time Ruler
            EpgTimeRulerRow(
                windowStartEpochMs = uiState.windowStartEpochMs,
                slotCount = slotCount,
                slotWidth = slotWidth,
                totalTimelineWidth = totalTimelineWidth,
                channelColWidth = channelColWidth,
                nowOffsetDp = nowOffsetDp,
                horizontalScrollState = horizontalScrollState,
                onJumpToNow = onJumpToNow,
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SolsticeTheme.colorScheme.outlineVariant),
            )

            // Lazy Vertical Channels x Synchronized Horizontal Program Tracks
            LazyColumn(
                state = channelListState,
                modifier = Modifier
                    .fillMaxSize()
                    .solsticeFocusGroup(fallback = gridFocusRequester),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                itemsIndexed(
                    items = channels,
                    key = { _, channel -> channel.id },
                ) { channelIdx, channel ->
                    val programs = uiState.programsByChannelId[channel.id].orEmpty().ifEmpty {
                        normalizeAndFillEpgGaps(
                            channel = channel,
                            rawPrograms = listOfNotNull(channel.currentProgram, channel.nextProgram),
                            windowStartEpochMs = uiState.windowStartEpochMs,
                            windowEndEpochMs = uiState.windowEndEpochMs,
                        )
                    }

                    EpgChannelRow(
                        channel = channel,
                        programs = programs,
                        channelColWidth = channelColWidth,
                        rowHeight = rowHeight,
                        dpPerMinute = dpPerMinute,
                        totalTimelineWidth = totalTimelineWidth,
                        nowEpochMs = uiState.nowEpochMs,
                        nowOffsetDp = nowOffsetDp,
                        horizontalScrollState = horizontalScrollState,
                        showChannelNumbers = uiState.epgPreferences.showChannelNumbers,
                        colorCodePrograms = uiState.epgPreferences.colorCodePrograms,
                        showIndicators = uiState.filters.showIndicators,
                        firstCellFocusRequester = if (channelIdx == 0) gridFocusRequester else null,
                        onChannelClick = { onTuneChannel(channel.id) },
                        onChannelLongClick = { onToggleFavoriteChannel(channel.id) },
                        onProgramFocus = { program ->
                            onFocusProgram(program, channel)
                            if (layoutInfo.isTv) {
                                val startMinutes = ((program.startEpochMs - uiState.windowStartEpochMs) / 60_000f)
                                    .coerceAtLeast(0f)
                                val cellStartPx = (startMinutes * dpPerMinutePx).roundToInt()
                                val currentScroll = horizontalScrollState.value
                                if (cellStartPx < currentScroll || cellStartPx > currentScroll + 600) {
                                    scope.launch {
                                        horizontalScrollState.animateScrollTo((cellStartPx - 64).coerceAtLeast(0))
                                    }
                                }
                            }
                        },
                        onProgramClick = { program ->
                            val isAiringNow = uiState.nowEpochMs in program.startEpochMs until program.endEpochMs
                            if (uiState.epgPreferences.instantTune && isAiringNow) {
                                onTuneChannel(channel.id)
                            } else {
                                onProgramClick(program, channel)
                            }
                        },
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(SolsticeTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    )
                }
            }
        }

        // Bottom Focused Program Compact Action Strip on Phone/Tablet (thumb-ergonomic!)
        if (!layoutInfo.isTv && uiState.epgPreferences.showHeader) {
            uiState.focusedProgram?.let { selected ->
                FocusedProgramDetailBanner(
                    context = selected,
                    nowEpochMs = uiState.nowEpochMs,
                    isBusy = selected.program.id in uiState.busyActionIds ||
                        selected.program.timerId in uiState.busyActionIds ||
                        selected.program.seriesTimerId in uiState.busyActionIds,
                    onWatchNow = { onTuneChannel(selected.channel.id) },
                    onRecordOnce = { onRecordOnce(selected.program) },
                    onRecordSeries = { onRecordSeries(selected.program) },
                    onCancelTimer = { timerId -> onCancelTimer(timerId) },
                    onCancelSeriesTimer = { seriesId -> onCancelSeriesTimer(seriesId) },
                    onToggleFavoriteChannel = { onToggleFavoriteChannel(selected.channel.id) },
                    compact = true,
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun EpgTimeRulerRow(
    windowStartEpochMs: Long,
    slotCount: Int,
    slotWidth: Dp,
    totalTimelineWidth: Dp,
    channelColWidth: Dp,
    nowOffsetDp: Dp,
    horizontalScrollState: ScrollState,
    onJumpToNow: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val zoneId = remember { ZoneId.systemDefault() }
    val todayDayOfYear = remember(windowStartEpochMs) {
        Instant.ofEpochMilli(windowStartEpochMs).atZone(zoneId).dayOfYear
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(colorScheme.surfaceContainerLow),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Corner "NOW" snap button aligned above the sticky channel column
        Box(
            modifier = Modifier
                .width(channelColWidth)
                .fillMaxHeight()
                .background(colorScheme.surfaceContainerLow)
                .drawBehind {
                    drawLine(
                        color = colorScheme.outlineVariant,
                        start = Offset(size.width - 1.dp.toPx(), 0f),
                        end = Offset(size.width - 1.dp.toPx(), size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(horizontal = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val pillShape = RoundedCornerShape(16.dp)
            Row(
                modifier = Modifier
                    .clip(pillShape)
                    .background(colorScheme.surfaceContainer, pillShape)
                    .border(1.dp, extended.glassBorder, pillShape)
                    .solsticeTvFocusable(
                        shape = pillShape,
                        onClick = onJumpToNow,
                        focusedScale = 1.05f,
                        ringWidth = 2.dp,
                        ringGap = 1.dp,
                        showGlowHalo = false,
                        role = Role.Button,
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                PulsingLiveDot(dotSize = 5.dp)
                Text(
                    text = "NOW",
                    style = SolsticeTheme.typography.labelSmall,
                    color = colorScheme.onBackground,
                )
            }
        }

        // Horizontally synchronized 48h time ruler
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(horizontalScrollState),
        ) {
            Row(
                modifier = Modifier
                    .width(totalTimelineWidth)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (slot in 0 until slotCount) {
                    val slotStartMs = windowStartEpochMs + slot * LiveTvUiState.HALF_HOUR_MS
                    val zoned = Instant.ofEpochMilli(slotStartMs).atZone(zoneId)
                    val isMidnight = zoned.hour == 0 && zoned.minute == 0 && zoned.dayOfYear != todayDayOfYear
                    val label = if (isMidnight) {
                        "${zoned.format(ShortDayFormatter).uppercase()} 12:00 AM"
                    } else {
                        zoned.format(TimeFormatter)
                    }

                    Box(
                        modifier = Modifier
                            .width(slotWidth)
                            .fillMaxHeight()
                            .drawBehind {
                                drawLine(
                                    color = colorScheme.outlineVariant.copy(alpha = 0.6f),
                                    start = Offset(0f, size.height * 0.28f),
                                    end = Offset(0f, size.height),
                                    strokeWidth = 1.dp.toPx(),
                                )
                            }
                            .padding(start = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = label,
                            style = SolsticeTheme.typography.labelLarge,
                            color = if (isMidnight) colorScheme.primary else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                }
            }

            // Live Now-Line Header Marker
            Box(
                modifier = Modifier
                    .offset(x = (nowOffsetDp - 3.dp).coerceAtLeast(0.dp))
                    .width(6.dp)
                    .fillMaxHeight(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(colorScheme.primary),
                )
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun EpgChannelRow(
    channel: TvChannel,
    programs: List<TvProgram>,
    channelColWidth: Dp,
    rowHeight: Dp,
    dpPerMinute: Dp,
    totalTimelineWidth: Dp,
    nowEpochMs: Long,
    nowOffsetDp: Dp,
    horizontalScrollState: ScrollState,
    showChannelNumbers: Boolean,
    colorCodePrograms: Boolean,
    showIndicators: Boolean,
    firstCellFocusRequester: FocusRequester?,
    onChannelClick: () -> Unit,
    onChannelLongClick: () -> Unit,
    onProgramFocus: (TvProgram) -> Unit,
    onProgramClick: (TvProgram) -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val layoutInfo = LocalAdaptiveLayoutInfo.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Sticky Left Channel Cell
        val channelShape = RoundedCornerShape(10.dp)
        Row(
            modifier = Modifier
                .width(channelColWidth)
                .fillMaxHeight()
                .background(colorScheme.surfaceContainerLow)
                .drawBehind {
                    drawLine(
                        color = colorScheme.outlineVariant,
                        start = Offset(size.width - 1.dp.toPx(), 0f),
                        end = Offset(size.width - 1.dp.toPx(), size.height),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
                .padding(horizontal = 6.dp, vertical = 5.dp)
                .clip(channelShape)
                .solsticeTvFocusable(
                    shape = channelShape,
                    onClick = onChannelClick,
                    onLongClick = onChannelLongClick,
                    focusedScale = 1.03f,
                    ringWidth = 2.dp,
                    ringGap = 1.dp,
                    showGlowHalo = false,
                    role = Role.Button,
                )
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(if (layoutInfo.isTv) 36.dp else 30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                if (!channel.logoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = channel.logoUrl,
                        contentDescription = channel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(3.dp),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                if (showChannelNumbers && !channel.number.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = channel.number!!,
                            style = SolsticeTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = colorScheme.primary,
                            maxLines = 1,
                        )
                        if (channel.isFavorite) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = "Favorite channel",
                                tint = extended.warning,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                }
                Text(
                    text = channel.name,
                    style = SolsticeTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = if (layoutInfo.isTv) 13.sp else 11.sp,
                    ),
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Horizontally Synchronized Program Cells Track + Now-Line Slice
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(horizontalScrollState),
        ) {
            Row(
                modifier = Modifier
                    .width(totalTimelineWidth)
                    .fillMaxHeight(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                programs.forEachIndexed { idx, program ->
                    val durationMin = max(program.durationMs / 60_000f, 5f)
                    val cellWidth = dpPerMinute * durationMin
                    val isCurrentlyAiring = nowEpochMs in program.startEpochMs until program.endEpochMs

                    EpgProgramCell(
                        program = program,
                        width = cellWidth,
                        isCurrentlyAiring = isCurrentlyAiring,
                        progress = if (isCurrentlyAiring) program.progressAt(nowEpochMs) else 0f,
                        colorCodePrograms = colorCodePrograms,
                        showIndicators = showIndicators,
                        onFocus = { onProgramFocus(program) },
                        onClick = { onProgramClick(program) },
                        modifier = if (idx == 0 && firstCellFocusRequester != null) {
                            Modifier.focusRequester(firstCellFocusRequester)
                        } else {
                            Modifier
                        },
                    )
                }
            }

            // Live Now-Line Vertical Accent Bar slicing across the row
            Box(
                modifier = Modifier
                    .offset(x = nowOffsetDp)
                    .width(2.dp)
                    .fillMaxHeight()
                    .zIndex(5f)
                    .background(colorScheme.primary.copy(alpha = 0.85f)),
            )
        }
    }
}

@Composable
private fun EpgProgramCell(
    program: TvProgram,
    width: Dp,
    isCurrentlyAiring: Boolean,
    progress: Float,
    colorCodePrograms: Boolean,
    showIndicators: Boolean,
    onFocus: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(10.dp)

    val category = program.effectiveCategory()
    val accentHue = programCategoryColor(category)
    val baseFill = when {
        program.isPlaceholderGap -> colorScheme.surfaceContainerLowest
        isFocused -> colorScheme.surfaceContainerHighest
        colorCodePrograms && category != ProgramCategory.OTHER -> accentHue.copy(alpha = 0.14f)
        isCurrentlyAiring -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainer
    }

    Box(
        modifier = modifier
            .width(width)
            .fillMaxHeight()
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .clip(shape)
            .background(baseFill, shape)
            .border(
                width = 1.dp,
                color = when {
                    isCurrentlyAiring -> colorScheme.primary.copy(alpha = 0.36f)
                    colorCodePrograms && category != ProgramCategory.OTHER -> accentHue.copy(alpha = 0.32f)
                    else -> extended.glassBorder.copy(alpha = 0.6f)
                },
                shape = shape,
            )
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                onFocusChanged = { focused -> if (focused) onFocus() },
                focusedScale = 1.02f,
                ringWidth = 2.5.dp,
                ringGap = 1.dp,
                ringColor = if (colorCodePrograms && category != ProgramCategory.OTHER) accentHue else null,
                showGlowHalo = false,
                role = Role.Button,
                interactionSource = interactionSource,
            ),
    ) {
        // Left category color stripe
        if (colorCodePrograms && !program.isPlaceholderGap && category != ProgramCategory.OTHER) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accentHue),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = if (colorCodePrograms && category != ProgramCategory.OTHER) 10.dp else 8.dp,
                    end = 8.dp,
                    top = 6.dp,
                    bottom = 6.dp,
                ),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Text(
                    text = program.title,
                    style = SolsticeTheme.typography.titleSmall.copy(
                        fontWeight = if (isFocused || isCurrentlyAiring) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = when {
                        program.isPlaceholderGap -> colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                        isFocused -> colorScheme.primary
                        else -> colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )

                if (showIndicators && !program.isPlaceholderGap) {
                    if (program.isRecordingScheduled) {
                        Icon(
                            imageVector = Icons.Rounded.FiberManualRecord,
                            contentDescription = "Scheduled Recording",
                            tint = extended.liveRed,
                            modifier = Modifier.size(11.dp),
                        )
                    }
                    if (program.isLive) {
                        MicroIndicatorPill(label = "LIVE", color = extended.liveRed)
                    } else if (program.isPremiere) {
                        MicroIndicatorPill(label = "NEW", color = extended.tileTangerine)
                    } else if (program.isRepeat) {
                        MicroIndicatorPill(label = "RPT", color = extended.quietInk)
                    }
                }
            }

            if (!program.isPlaceholderGap) {
                val sub = program.episodeTitle?.takeIf { it.isNotBlank() }
                    ?: formatEpgRange(program.startEpochMs, program.endEpochMs)
                Text(
                    text = sub,
                    style = SolsticeTheme.typography.labelMedium.copy(fontSize = 11.sp),
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Bottom live airing progress strip
        if (isCurrentlyAiring && !program.isPlaceholderGap && progress > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.16f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .background(colorScheme.primary),
                )
            }
        }
    }
}

@Composable
private fun MicroIndicatorPill(
    label: String,
    color: Color,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.22f))
            .border(0.75.dp, color.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    ) {
        Text(
            text = label,
            style = SolsticeTheme.typography.labelMedium.copy(
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
            ),
            color = color,
            maxLines = 1,
        )
    }
}

/**
 * Focused Program Detail Banner with instant Watch Now, Record Once, Record Series,
 * Cancel Timer, and Favorite Channel controls.
 */
@Composable
fun FocusedProgramDetailBanner(
    context: SelectedProgramContext,
    nowEpochMs: Long,
    isBusy: Boolean,
    onWatchNow: () -> Unit,
    onRecordOnce: () -> Unit,
    onRecordSeries: () -> Unit,
    onCancelTimer: (String) -> Unit,
    onCancelSeriesTimer: (String) -> Unit,
    onToggleFavoriteChannel: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val program = context.program
    val channel = context.channel
    val isAiring = nowEpochMs in program.startEpochMs until program.endEpochMs
    val category = program.effectiveCategory()
    val categoryColor = programCategoryColor(category)
    val shape = RoundedCornerShape(16.dp)

    if (compact) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            categoryColor.copy(alpha = 0.16f),
                            colorScheme.surfaceContainerLow,
                        ),
                    ),
                    shape,
                )
                .border(1.dp, extended.glassBorder, shape)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isAiring) {
                        PulsingLiveDot(dotSize = 6.dp)
                    }
                    Text(
                        text = buildString {
                            if (!channel.number.isNullOrBlank()) append("${channel.number} · ")
                            append(channel.name)
                        },
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatEpgRange(program.startEpochMs, program.endEpochMs),
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Text(
                    text = buildString {
                        append(program.title)
                        if (!program.episodeTitle.isNullOrBlank()) {
                            append(" — ${program.episodeTitle}")
                        }
                    },
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().solsticeFocusGroup(),
            ) {
                SolsticePrimaryPillButton(
                    text = "Watch",
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onWatchNow,
                    height = 42.dp,
                )
                if (!program.isPlaceholderGap) {
                    val activeTimerId = program.timerId
                    if (activeTimerId != null) {
                        SolsticeGlassPillButton(
                            text = "Cancel",
                            icon = Icons.Rounded.Cancel,
                            active = true,
                            enabled = !isBusy,
                            onClick = { onCancelTimer(activeTimerId) },
                            height = 42.dp,
                        )
                    } else {
                        SolsticeGlassPillButton(
                            text = "Record",
                            icon = Icons.Rounded.FiberManualRecord,
                            enabled = !isBusy,
                            onClick = onRecordOnce,
                            height = 42.dp,
                        )
                    }
                }
            }
        }
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        categoryColor.copy(alpha = 0.14f),
                        colorScheme.surfaceContainerLow,
                    ),
                ),
                shape,
            )
            .border(1.dp, extended.glassBorder, shape)
            .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (!compact) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(70.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                val art = program.imageUrl ?: channel.logoUrl
                if (!art.isNullOrBlank()) {
                    AsyncImage(
                        model = art,
                        contentDescription = program.title,
                        contentScale = if (program.imageUrl != null) ContentScale.Crop else ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(28.dp),
                    )
                }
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
                if (isAiring) {
                    PulsingLiveDot(dotSize = 6.dp)
                }
                Text(
                    text = buildString {
                        if (!channel.number.isNullOrBlank()) append("${channel.number} · ")
                        append(channel.name)
                    },
                    style = SolsticeTheme.typography.labelLarge,
                    color = colorScheme.primary,
                    maxLines = 1,
                )
                Text(
                    text = formatEpgRange(program.startEpochMs, program.endEpochMs),
                    style = SolsticeTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                if (category != ProgramCategory.OTHER) {
                    SolsticeTechBadge(
                        text = category.displayLabel().uppercase(),
                        accentColor = categoryColor,
                    )
                }
                if (!program.officialRating.isNullOrBlank()) {
                    SolsticeTechBadge(text = program.officialRating!!)
                }
            }

            Text(
                text = buildString {
                    append(program.title)
                    if (!program.episodeTitle.isNullOrBlank()) {
                        append(" — ${program.episodeTitle}")
                    }
                },
                style = SolsticeTheme.typography.titleLarge,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (!compact && !program.overview.isNullOrBlank()) {
                Text(
                    text = program.overview!!,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Instant Action Pills
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.solsticeFocusGroup(),
        ) {
            SolsticePrimaryPillButton(
                text = if (compact) "Watch" else "Watch Now",
                icon = Icons.Rounded.PlayArrow,
                onClick = onWatchNow,
                height = if (compact) 42.dp else 44.dp,
            )

            if (!program.isPlaceholderGap) {
                val activeTimerId = program.timerId
                val activeSeriesTimerId = program.seriesTimerId

                if (activeTimerId != null) {
                    SolsticeGlassPillButton(
                        text = if (compact) "Cancel" else "Cancel Timer",
                        icon = Icons.Rounded.Cancel,
                        active = true,
                        enabled = !isBusy,
                        onClick = { onCancelTimer(activeTimerId) },
                        height = if (compact) 42.dp else 44.dp,
                    )
                } else {
                    SolsticeGlassPillButton(
                        text = if (compact) "Record" else "Record Once",
                        icon = Icons.Rounded.FiberManualRecord,
                        enabled = !isBusy,
                        onClick = onRecordOnce,
                        height = if (compact) 42.dp else 44.dp,
                    )
                }

                if (!compact) {
                    if (activeSeriesTimerId != null) {
                        SolsticeGlassPillButton(
                            text = "Cancel Series",
                            icon = Icons.Rounded.Cancel,
                            active = true,
                            enabled = !isBusy,
                            onClick = { onCancelSeriesTimer(activeSeriesTimerId) },
                            height = 44.dp,
                        )
                    } else if (program.isSeries || category == ProgramCategory.SERIES) {
                        SolsticeGlassPillButton(
                            text = "Record Series",
                            icon = Icons.Rounded.Repeat,
                            enabled = !isBusy,
                            onClick = onRecordSeries,
                            height = 44.dp,
                        )
                    }
                }
            }

            if (!compact) {
                SolsticeCircularGlassIconButton(
                    icon = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = if (channel.isFavorite) "Remove Favorite Channel" else "Favorite Channel",
                    active = channel.isFavorite,
                    onClick = onToggleFavoriteChannel,
                    size = 44.dp,
                )
            }
        }
    }
}

@Composable
fun programCategoryColor(category: ProgramCategory): Color {
    val extended = SolsticeTheme.extended
    return when (category) {
        ProgramCategory.MOVIE -> extended.tileRose
        ProgramCategory.SPORTS -> extended.success
        ProgramCategory.NEWS -> extended.tileCyan
        ProgramCategory.KIDS -> extended.tileOrchid
        ProgramCategory.SERIES -> extended.tileViolet
        ProgramCategory.LIVE -> extended.liveRed
        ProgramCategory.PREMIERE -> extended.tileTangerine
        ProgramCategory.REPEAT -> extended.quietInk
        ProgramCategory.OTHER -> SolsticeTheme.colorScheme.primary
    }
}
