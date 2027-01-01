package app.solstice.jellyfin.feature.livetv

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.PulsingLiveDot
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.components.formatSolsticeRuntime
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import coil3.compose.AsyncImage
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val DateHeadingFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US)

/**
 * On Now Tab — Live broadcast cards showing currently airing shows with live progress & instant Tune.
 */
@Composable
fun LiveTvOnNowTabContent(
    uiState: LiveTvUiState,
    onTuneChannel: (String) -> Unit,
    onProgramClick: (TvProgram, TvChannel) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val programs = uiState.visibleOnNowPrograms
    val channelById = remember(uiState.channels) { uiState.channels.associateBy { it.id } }

    if (programs.isEmpty()) {
        SolsticeEmptyState(
            title = "Nothing airing right now",
            message = if (uiState.filters.activeCount > 0) {
                "No live broadcasts match your active filters."
            } else {
                "Live TV programs airing right now will appear here once your guide syncs."
            },
            icon = Icons.Rounded.LiveTv,
            actionLabel = if (uiState.filters.activeCount > 0) "Clear Filters" else null,
            onActionClick = if (uiState.filters.activeCount > 0) onClearFilters else null,
            modifier = modifier,
        )
        return
    }

    val columns = when {
        layoutInfo.isTv -> 2
        layoutInfo.isTablet -> 2
        else -> 1
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier
            .fillMaxSize()
            .solsticeFocusGroup(),
        contentPadding = PaddingValues(
            horizontal = layoutInfo.horizontalSafePadding,
            vertical = 12.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(items = programs, key = { "${it.channelId}_${it.id}" }) { program ->
            val channel = channelById[program.channelId] ?: TvChannel(
                id = program.channelId,
                number = program.channelNumber,
                name = program.channelName ?: "Channel",
            )
            OnNowBroadcastCard(
                program = program,
                channel = channel,
                nowEpochMs = uiState.nowEpochMs,
                onTune = { onTuneChannel(channel.id) },
                onLongClick = { onProgramClick(program, channel) },
            )
        }
    }
}

@Composable
private fun OnNowBroadcastCard(
    program: TvProgram,
    channel: TvChannel,
    nowEpochMs: Long,
    onTune: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)
    val progress = program.progressAt(nowEpochMs)
    val categoryColor = programCategoryColor(program.effectiveCategory())

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onTune,
                onLongClick = onLongClick,
                focusedScale = 1.03f,
                ringWidth = 2.5.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .width(126.dp)
                .height(74.dp)
                .clip(RoundedCornerShape(11.dp))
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
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(extended.badgeFrostedDark)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                PulsingLiveDot(dotSize = 4.dp)
                Text(
                    text = "LIVE",
                    style = SolsticeTheme.typography.labelMedium.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
                    color = Color.White,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = buildString {
                        if (!channel.number.isNullOrBlank()) append("${channel.number} · ")
                        append(channel.name)
                    },
                    style = SolsticeTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = colorScheme.primary,
                    maxLines = 1,
                )
                if (program.isRecordingScheduled) {
                    SolsticeTechBadge(text = "REC", accentColor = extended.liveRed)
                }
            }

            Text(
                text = program.title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = buildString {
                    append(formatEpgRange(program.startEpochMs, program.endEpochMs))
                    channel.nextProgram?.let { next -> append("  ·  Up next: ${next.title}") }
                },
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(2.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                        .background(categoryColor),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Tune ${channel.name}",
                tint = colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

/**
 * Channels Grid / List Tab — Fast channel browser with favorite stars & current/next program preview.
 */
@Composable
fun LiveTvChannelsTabContent(
    uiState: LiveTvUiState,
    onTuneChannel: (String) -> Unit,
    onToggleFavoriteChannel: (String) -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val channels = uiState.visibleChannels

    if (channels.isEmpty()) {
        SolsticeEmptyState(
            title = "No channels found",
            message = if (uiState.filters.activeCount > 0) {
                "No TV channels match your active filters."
            } else {
                "Channels configured on your Jellyfin Live TV tuner will appear here."
            },
            icon = Icons.Rounded.Tv,
            actionLabel = if (uiState.filters.activeCount > 0) "Clear Filters" else null,
            onActionClick = if (uiState.filters.activeCount > 0) onClearFilters else null,
            modifier = modifier,
        )
        return
    }

    val columns = when {
        layoutInfo.isTv -> 3
        layoutInfo.isTablet -> 2
        else -> 1
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier
            .fillMaxSize()
            .solsticeFocusGroup(),
        contentPadding = PaddingValues(
            horizontal = layoutInfo.horizontalSafePadding,
            vertical = 12.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items = channels, key = { it.id }) { channel ->
            ChannelTileCard(
                channel = channel,
                nowEpochMs = uiState.nowEpochMs,
                showChannelNumbers = uiState.epgPreferences.showChannelNumbers,
                onTune = { onTuneChannel(channel.id) },
                onToggleFavorite = { onToggleFavoriteChannel(channel.id) },
            )
        }
    }
}

@Composable
private fun ChannelTileCard(
    channel: TvChannel,
    nowEpochMs: Long,
    showChannelNumbers: Boolean,
    onTune: () -> Unit,
    onToggleFavorite: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)
    val current = channel.currentProgram

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onTune,
                onLongClick = onToggleFavorite,
                focusedScale = 1.03f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(12.dp))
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
                        .padding(6.dp),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Tv,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(26.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (showChannelNumbers && !channel.number.isNullOrBlank()) {
                    Text(
                        text = channel.number!!,
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.primary,
                    )
                }
                Text(
                    text = channel.name,
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Text(
                text = current?.title ?: "Live Broadcast",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (current != null) {
                val progress = current.progressAt(nowEpochMs)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(colorScheme.surfaceContainerHighest),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                            .background(colorScheme.primary),
                    )
                }
            }
        }

        SolsticeCircularGlassIconButton(
            icon = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
            contentDescription = if (channel.isFavorite) "Unfavorite ${channel.name}" else "Favorite ${channel.name}",
            active = channel.isFavorite,
            onClick = onToggleFavorite,
            size = 42.dp,
        )
    }
}

/**
 * Recordings Library Tab — Server recording folders + playable/deletable DVR library.
 */
@Composable
fun LiveTvRecordingsTabContent(
    recordings: List<RecordingItem>,
    recordingFolders: List<LibraryInfo>,
    selectedFolderId: String?,
    enableMediaManagement: Boolean,
    onSelectFolder: (String?) -> Unit,
    onPlayRecording: (String) -> Unit,
    onRequestDeleteRecording: (RecordingItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current

    Column(modifier = modifier.fillMaxSize()) {
        if (recordingFolders.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                contentPadding = PaddingValues(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = 8.dp,
                ),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "all_folders") {
                    SolsticeFilterChip(
                        label = "All Recordings",
                        selected = selectedFolderId == null,
                        onClick = { onSelectFolder(null) },
                    )
                }
                items(items = recordingFolders, key = { it.id }) { folder ->
                    SolsticeFilterChip(
                        label = folder.name,
                        selected = selectedFolderId == folder.id,
                        onClick = { onSelectFolder(folder.id) },
                    )
                }
            }
        }

        if (recordings.isEmpty()) {
            SolsticeEmptyState(
                title = "No DVR recordings yet",
                message = "Record any show or series directly from the 48-hour TV Guide and watch it here anytime.",
                icon = Icons.Rounded.VideoLibrary,
                modifier = Modifier.weight(1f),
            )
            return
        }

        val columns = layoutInfo.backdropGridColumns.coerceAtLeast(1)

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .solsticeFocusGroup(),
            contentPadding = PaddingValues(
                horizontal = layoutInfo.horizontalSafePadding,
                vertical = 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            items(items = recordings, key = { it.id }) { recording ->
                val canDelete = enableMediaManagement && recording.canDelete
                val runtimeText = formatSolsticeRuntime(recording.runTimeTicks?.div(10_000L))
                val subtitle = buildList {
                    recording.episodeTitle?.takeIf { it.isNotBlank() }?.let(::add)
                    recording.channelName?.takeIf { it.isNotBlank() }?.let(::add)
                    runtimeText?.let(::add)
                }.joinToString(" · ")

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolsticeBackdropCard(
                        title = recording.name,
                        subtitle = subtitle.ifBlank { null },
                        imageUrl = recording.imageUrl,
                        badgeTopStart = if (recording.isActiveRecording) "RECORDING" else recording.channelName,
                        badgeTopEnd = runtimeText,
                        isLive = recording.isActiveRecording,
                        onClick = { onPlayRecording(recording.id) },
                        onLongClick = if (canDelete) {
                            { onRequestDeleteRecording(recording) }
                        } else {
                            null
                        },
                    )
                    if (canDelete) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SolsticeGlassPillButton(
                                text = "Delete",
                                icon = Icons.Rounded.DeleteOutline,
                                onClick = { onRequestDeleteRecording(recording) },
                                height = 38.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * DVR Schedule & Series Timers Manager Tab.
 */
@Composable
fun LiveTvScheduleTabContent(
    timers: List<RecordingTimer>,
    seriesTimers: List<SeriesTimer>,
    busyIds: Set<String>,
    onCancelTimer: (String) -> Unit,
    onCancelSeriesTimer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val zoneId = remember { ZoneId.systemDefault() }

    if (timers.isEmpty() && seriesTimers.isEmpty()) {
        SolsticeEmptyState(
            title = "No scheduled recordings",
            message = "Pick any upcoming broadcast in the TV Guide to schedule a one-time or recurring series recording.",
            icon = Icons.Rounded.Schedule,
            modifier = modifier,
        )
        return
    }

    val groupedTimers = remember(timers) {
        timers
            .sortedBy { it.startEpochMs }
            .groupBy { timer ->
                Instant.ofEpochMilli(timer.startEpochMs)
                    .atZone(zoneId)
                    .toLocalDate()
                    .format(DateHeadingFormatter)
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .solsticeFocusGroup(),
        contentPadding = PaddingValues(
            horizontal = layoutInfo.horizontalSafePadding,
            vertical = 12.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (groupedTimers.isNotEmpty()) {
            item(key = "header_upcoming") {
                SolsticeSectionHeader(
                    title = "Scheduled Recordings",
                    countText = "${timers.size}",
                    accentPeriod = true,
                )
            }

            groupedTimers.forEach { (dateHeader, dayTimers) ->
                item(key = "date_$dateHeader") {
                    Text(
                        text = dateHeader.uppercase(),
                        style = SolsticeTheme.typography.labelSmall,
                        color = SolsticeTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(items = dayTimers, key = { "timer_${it.id}" }) { timer ->
                    ScheduledTimerRow(
                        timer = timer,
                        isBusy = timer.id in busyIds,
                        onCancel = { onCancelTimer(timer.id) },
                    )
                }
            }
        }

        if (seriesTimers.isNotEmpty()) {
            item(key = "header_series") {
                Spacer(modifier = Modifier.height(8.dp))
                SolsticeSectionHeader(
                    title = "Series Timers",
                    countText = "${seriesTimers.size}",
                    accentPeriod = true,
                )
            }

            items(items = seriesTimers, key = { "series_${it.id}" }) { seriesTimer ->
                SeriesTimerRow(
                    seriesTimer = seriesTimer,
                    isBusy = seriesTimer.id in busyIds,
                    onCancel = { onCancelSeriesTimer(seriesTimer.id) },
                )
            }
        }
    }
}

@Composable
private fun ScheduledTimerRow(
    timer: RecordingTimer,
    isBusy: Boolean,
    onCancel: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(
                width = 1.dp,
                color = if (timer.isInProgress) extended.liveRed.copy(alpha = 0.55f) else extended.glassBorder,
                shape = shape,
            )
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (timer.isInProgress) extended.liveRed.copy(alpha = 0.2f) else colorScheme.surfaceContainerHigh,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (timer.isInProgress) {
                PulsingLiveDot(dotSize = 8.dp)
            } else {
                Icon(
                    imageVector = Icons.Rounded.FiberManualRecord,
                    contentDescription = null,
                    tint = extended.liveRed,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = timer.name,
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (timer.isInProgress) {
                    SolsticeTechBadge(text = "RECORDING", accentColor = extended.liveRed)
                }
                if (timer.seriesTimerId != null) {
                    SolsticeTechBadge(text = "SERIES", accentColor = extended.tileViolet)
                }
            }

            Text(
                text = buildString {
                    timer.channelName?.let { append("$it · ") }
                    append(formatEpgRange(timer.startEpochMs, timer.endEpochMs))
                    if (timer.prePaddingSeconds > 0 || timer.postPaddingSeconds > 0) {
                        append("  ·  Pad -${timer.prePaddingSeconds / 60}m/+${timer.postPaddingSeconds / 60}m")
                    }
                },
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        SolsticeGlassPillButton(
            text = "Cancel",
            icon = Icons.Rounded.Cancel,
            enabled = !isBusy,
            onClick = onCancel,
            height = 42.dp,
        )
    }
}

@Composable
private fun SeriesTimerRow(
    seriesTimer: SeriesTimer,
    isBusy: Boolean,
    onCancel: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    val rules = buildList {
        seriesTimer.channelName?.let(::add)
        add(if (seriesTimer.recordNewOnly) "New episodes only" else "All episodes")
        if (seriesTimer.recordAnyChannel) add("Any channel")
        if (seriesTimer.recordAnyTime) add("Any time")
        if (seriesTimer.keepUpTo > 0) add("Keep ${seriesTimer.keepUpTo}")
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(extended.tileViolet.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Repeat,
                contentDescription = null,
                tint = extended.tileViolet,
                modifier = Modifier.size(22.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = seriesTimer.name,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = rules,
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        SolsticeGlassPillButton(
            text = "Cancel Series",
            icon = Icons.Rounded.Cancel,
            enabled = !isBusy,
            onClick = onCancel,
            height = 42.dp,
        )
    }
}
