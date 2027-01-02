package app.solstice.jellyfin.feature.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.PlaybackStats
import app.solstice.jellyfin.core.model.VideoContentScale
import app.solstice.jellyfin.core.model.VideoFilterConfig
import coil3.compose.AsyncImage

/**
 * Translucent frosted obsidian Stats for Nerds telemetry HUD (`PlaybackDebugOverlay` parity).
 */
@Composable
fun StatsForNerdsOverlay(
    stats: PlaybackStats,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = modifier
            .widthIn(min = 280.dp, max = 380.dp)
            .clip(shape)
            .background(extended.glassSurface, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Stats for Nerds",
                style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = colorScheme.primary,
            )
            SolsticeTechBadge(text = stats.playMethod.name.replace('_', ' '))
        }
        HorizontalDivider(color = extended.glassBorder)
        StatLine("Backend", "${stats.engineType.name} • ${stats.videoDecoderName ?: "Auto"}")
        StatLine(
            "Video",
            listOfNotNull(
                stats.videoCodec,
                stats.resolutionLabel,
                stats.videoFps?.let { "${"%.2f".format(it)} fps" },
                stats.videoRangeType.name,
            ).joinToString(" · ").ifBlank { "—" },
        )
        StatLine(
            "Audio",
            listOfNotNull(
                stats.audioCodec,
                stats.audioChannels?.let { "${it}ch" },
                stats.audioSampleRateHz?.let { "${it / 1000} kHz" },
                if (stats.audioPassthrough) "Passthrough" else "PCM",
            ).joinToString(" · ").ifBlank { "—" },
        )
        stats.displayModeSummary?.let { StatLine("Display", it) }
        StatLine(
            "Bitrate / Buffer",
            "${formatBitrate(stats.videoBitrateBps)} • ${stats.bufferDurationMs / 1000}s buf",
        )
        StatLine(
            "Frames / Heap",
            "${stats.droppedFrames} dropped • ${stats.appHeapUsedMb ?: 0} MB heap",
        )
        if (stats.transcodeReasons.isNotEmpty()) {
            StatLine("Transcode", stats.transcodeReasons.joinToString(", "))
        }
    }
}

@Composable
private fun StatLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = SolsticeTheme.typography.labelMedium,
            color = SolsticeTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(102.dp),
        )
        Text(
            text = value,
            style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = SolsticeTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Adaptive slide-over drawer hosting all 7 in-player control panels with deterministic TV focus.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoPlayerSideDrawer(
    uiState: VideoPlayerUiState,
    onDismiss: () -> Unit,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onAdjustSubtitleDelay: (Long) -> Unit,
    onResetSubtitleDelay: () -> Unit,
    onOpenSubtitleSearch: () -> Unit,
    onSearchSubtitles: (String) -> Unit,
    onDownloadSubtitle: (app.solstice.jellyfin.core.model.SubtitleSearchResult) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onSetScale: (VideoContentScale) -> Unit,
    onSeekChapter: (Long) -> Unit,
    onUpdateFilter: (VideoFilterConfig) -> Unit,
    onSelectMediaSource: (String) -> Unit,
    onSetMaxBitrate: (Long) -> Unit,
    onLaunchExternalPlayer: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val drawerType = uiState.activeDrawer ?: return
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val closeFocus = remember { FocusRequester() }

    LaunchedEffect(drawerType) {
        runCatching { closeFocus.requestFocus() }
    }

    val drawerShape = if (layoutInfo.isTv || layoutInfo.isLandscape) {
        RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)
    } else {
        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = if (layoutInfo.isTv || layoutInfo.isLandscape) Alignment.CenterEnd else Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .then(
                    if (layoutInfo.isTv || layoutInfo.isLandscape) {
                        Modifier.fillMaxHeight().width(if (layoutInfo.isTv) 420.dp else 380.dp)
                    } else {
                        Modifier.fillMaxWidth().fillMaxHeight(0.72f)
                    },
                )
                .clip(drawerShape)
                .background(colorScheme.surface, drawerShape)
                .border(1.dp, extended.glassBorder, drawerShape)
                .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                .padding(20.dp)
                .solsticeFocusGroup(fallback = closeFocus),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = drawerTitle(drawerType),
                    style = SolsticeTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = colorScheme.onBackground,
                )
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close drawer",
                    onClick = onDismiss,
                    size = 40.dp,
                    modifier = Modifier.focusRequester(closeFocus),
                )
            }
            HorizontalDivider(color = extended.glassBorder)

            when (drawerType) {
                PlayerDrawerType.TRACKS -> TracksDrawerContent(
                    uiState = uiState,
                    onSelectAudio = onSelectAudio,
                    onSelectSubtitle = onSelectSubtitle,
                    onAdjustSubtitleDelay = onAdjustSubtitleDelay,
                    onResetSubtitleDelay = onResetSubtitleDelay,
                    onOpenSubtitleSearch = onOpenSubtitleSearch,
                )
                PlayerDrawerType.SUBTITLE_SEARCH -> SubtitleSearchDrawerContent(
                    uiState = uiState,
                    onSearchSubtitles = onSearchSubtitles,
                    onDownloadSubtitle = onDownloadSubtitle,
                )
                PlayerDrawerType.SPEED_AND_SCALE -> SpeedAndScaleDrawerContent(
                    currentSpeed = uiState.playbackState.playbackSpeed,
                    currentScale = uiState.playbackState.contentScale,
                    onSetSpeed = onSetSpeed,
                    onSetScale = onSetScale,
                )
                PlayerDrawerType.CHAPTERS -> ChaptersDrawerContent(
                    uiState = uiState,
                    onSeekChapter = { pos ->
                        onSeekChapter(pos)
                        onDismiss()
                    },
                )
                PlayerDrawerType.FILTERS -> FiltersDrawerContent(
                    filter = uiState.playbackState.videoFilter,
                    onUpdateFilter = onUpdateFilter,
                )
                PlayerDrawerType.VERSIONS_AND_QUALITY -> VersionsAndQualityDrawerContent(
                    uiState = uiState,
                    onSelectMediaSource = { id ->
                        onSelectMediaSource(id)
                        onDismiss()
                    },
                    onSetMaxBitrate = { bps ->
                        onSetMaxBitrate(bps)
                        onDismiss()
                    },
                )
                PlayerDrawerType.EXTERNAL_PLAYER -> ExternalPlayerDrawerContent(
                    uiState = uiState,
                    onLaunchExternalPlayer = onLaunchExternalPlayer,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TracksDrawerContent(
    uiState: VideoPlayerUiState,
    onSelectAudio: (Int) -> Unit,
    onSelectSubtitle: (Int?) -> Unit,
    onAdjustSubtitleDelay: (Long) -> Unit,
    onResetSubtitleDelay: () -> Unit,
    onOpenSubtitleSearch: () -> Unit,
) {
    val source = uiState.playbackState.streamChoice?.mediaSource
    val selection = uiState.playbackState.trackSelection

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "Audio Tracks",
                style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = SolsticeTheme.colorScheme.primary,
            )
        }
        val audioStreams = source?.audioStreams.orEmpty()
        if (audioStreams.isEmpty()) {
            item {
                Text(
                    text = "Default audio track",
                    style = SolsticeTheme.typography.bodyMedium,
                    color = SolsticeTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(audioStreams, key = { "audio_${it.index}" }) { stream ->
                val isSelected = selection.audioStreamIndex == stream.index
                val title = stream.displayTitle ?: stream.title ?: stream.language?.uppercase() ?: "Track ${stream.index}"
                val meta = listOfNotNull(
                    stream.codec?.uppercase(),
                    stream.channels?.let { "${it}ch" },
                    stream.language?.uppercase(),
                ).joinToString(" · ")
                SelectableTrackRow(
                    title = title,
                    subtitle = meta,
                    selected = isSelected,
                    icon = Icons.Rounded.Audiotrack,
                    onClick = { onSelectAudio(stream.index) },
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Subtitles",
                    style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SolsticeTheme.colorScheme.primary,
                )
                SolsticeGlassPillButton(
                    text = "Search Online",
                    icon = Icons.Rounded.Search,
                    onClick = onOpenSubtitleSearch,
                    height = 36.dp,
                )
            }
        }

        item {
            SelectableTrackRow(
                title = "Off",
                subtitle = "Disable subtitles",
                selected = !selection.subtitlesEnabled || selection.subtitleStreamIndex == null,
                icon = Icons.Rounded.SubtitlesOff,
                onClick = { onSelectSubtitle(null) },
            )
        }

        val subStreams = source?.subtitleStreams.orEmpty()
        items(subStreams, key = { "sub_${it.index}" }) { stream ->
            val isSelected = selection.subtitlesEnabled && selection.subtitleStreamIndex == stream.index
            val title = stream.displayTitle ?: stream.title ?: stream.language?.uppercase() ?: "Subtitle ${stream.index}"
            val flags = listOfNotNull(
                stream.codec?.uppercase(),
                if (stream.isForced) "Forced" else null,
                if (stream.isHearingImpaired) "SDH" else null,
                if (stream.isExternal) "External" else null,
            ).joinToString(" · ")
            SelectableTrackRow(
                title = title,
                subtitle = flags,
                selected = isSelected,
                icon = Icons.Rounded.ClosedCaption,
                onClick = { onSelectSubtitle(stream.index) },
            )
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Subtitle Offset (${selection.subtitleDelayMs} ms)",
                style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = SolsticeTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(-1000L to "-1s", -250L to "-250ms", -50L to "-50ms").forEach { (delta, label) ->
                    SolsticeFilterChip(label = label, selected = false, onClick = { onAdjustSubtitleDelay(delta) })
                }
                SolsticeFilterChip(label = "Reset", selected = selection.subtitleDelayMs == 0L, onClick = onResetSubtitleDelay)
                listOf(50L to "+50ms", 250L to "+250ms", 1000L to "+1s").forEach { (delta, label) ->
                    SolsticeFilterChip(label = label, selected = false, onClick = { onAdjustSubtitleDelay(delta) })
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubtitleSearchDrawerContent(
    uiState: VideoPlayerUiState,
    onSearchSubtitles: (String) -> Unit,
    onDownloadSubtitle: (app.solstice.jellyfin.core.model.SubtitleSearchResult) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("eng" to "English", "spa" to "Spanish", "fra" to "French", "deu" to "German", "jpn" to "Japanese")
                .forEach { (code, label) ->
                    SolsticeFilterChip(
                        label = label,
                        selected = uiState.subtitleSearchLanguage == code,
                        onClick = { onSearchSubtitles(code) },
                    )
                }
        }

        if (uiState.isSearchingSubtitles || uiState.isDownloadingSubtitle) {
            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = SolsticeTheme.colorScheme.primary)
            }
        } else if (uiState.subtitleSearchResults.isEmpty()) {
            Text(
                text = "No remote subtitles found for ${uiState.subtitleSearchLanguage.uppercase()}.",
                style = SolsticeTheme.typography.bodyMedium,
                color = SolsticeTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(uiState.subtitleSearchResults, key = { it.id }) { item ->
                    val meta = listOfNotNull(
                        if (item.isHashMatch) "Hash Match" else null,
                        item.format?.uppercase(),
                        item.communityRating?.let { "★ ${"%.1f".format(it)}" },
                        item.downloadCount?.let { "$it DL" },
                    ).joinToString(" · ")
                    SelectableTrackRow(
                        title = item.name,
                        subtitle = meta,
                        selected = false,
                        icon = Icons.Rounded.Download,
                        onClick = { onDownloadSubtitle(item) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedAndScaleDrawerContent(
    currentSpeed: Float,
    currentScale: VideoContentScale,
    onSetSpeed: (Float) -> Unit,
    onSetScale: (VideoContentScale) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Playback Speed",
            style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = SolsticeTheme.colorScheme.primary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(0.25f, 0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { speed ->
                SolsticeFilterChip(
                    label = "${speed}x",
                    selected = kotlin.math.abs(currentSpeed - speed) < 0.02f,
                    onClick = { onSetSpeed(speed) },
                )
            }
        }

        Text(
            text = "Aspect & Content Scale",
            style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = SolsticeTheme.colorScheme.primary,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            VideoContentScale.entries.forEach { scale ->
                SolsticeFilterChip(
                    label = scale.name.replace('_', ' '),
                    selected = currentScale == scale,
                    onClick = { onSetScale(scale) },
                )
            }
        }
    }
}

@Composable
private fun ChaptersDrawerContent(
    uiState: VideoPlayerUiState,
    onSeekChapter: (Long) -> Unit,
) {
    val chapters = uiState.playbackState.chapters
    if (chapters.isEmpty()) {
        Text(
            text = "No chapter markers available for this title.",
            style = SolsticeTheme.typography.bodyMedium,
            color = SolsticeTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(chapters, key = { it.index }) { chapter ->
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(SolsticeTheme.colorScheme.surfaceContainerLow, shape)
                    .solsticeTvFocusable(
                        shape = shape,
                        onClick = { onSeekChapter(chapter.startPositionMs) },
                        focusedScale = 1.02f,
                        showGlowHalo = false,
                    )
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!chapter.imageUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = chapter.imageUrl,
                        contentDescription = chapter.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 88.dp, height = 50.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = chapter.name,
                        style = SolsticeTheme.typography.titleSmall,
                        color = SolsticeTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = formatTimestamp(chapter.startPositionMs),
                        style = SolsticeTheme.typography.labelMedium,
                        color = SolsticeTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun FiltersDrawerContent(
    filter: VideoFilterConfig,
    onUpdateFilter: (VideoFilterConfig) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticeGlassPillButton(
                    text = "Rotate (${filter.rotationDegrees}°)",
                    icon = Icons.Rounded.RotateRight,
                    onClick = {
                        onUpdateFilter(filter.copy(rotationDegrees = (filter.rotationDegrees + 90) % 360))
                    },
                    height = 40.dp,
                )
                SolsticeGlassPillButton(
                    text = "Reset",
                    icon = Icons.Rounded.Tune,
                    onClick = { onUpdateFilter(VideoFilterConfig()) },
                    height = 40.dp,
                )
            }
        }
        item {
            FilterSliderRow("Brightness", filter.brightness, -0.5f..0.5f) {
                onUpdateFilter(filter.copy(brightness = it))
            }
        }
        item {
            FilterSliderRow("Contrast", filter.contrast, 0.5f..1.5f) {
                onUpdateFilter(filter.copy(contrast = it))
            }
        }
        item {
            FilterSliderRow("Saturation", filter.saturation, 0f..2f) {
                onUpdateFilter(filter.copy(saturation = it))
            }
        }
        item {
            FilterSliderRow("Hue", filter.hueDegrees, -90f..90f) {
                onUpdateFilter(filter.copy(hueDegrees = it))
            }
        }
    }
}

@Composable
private fun FilterSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(text = label, style = SolsticeTheme.typography.titleSmall, color = SolsticeTheme.colorScheme.onSurface)
            Text(
                text = "%.2f".format(value),
                style = SolsticeTheme.typography.labelMedium,
                color = SolsticeTheme.colorScheme.primary,
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = SolsticeTheme.colorScheme.primary,
                activeTrackColor = SolsticeTheme.colorScheme.primary,
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VersionsAndQualityDrawerContent(
    uiState: VideoPlayerUiState,
    onSelectMediaSource: (String) -> Unit,
    onSetMaxBitrate: (Long) -> Unit,
) {
    val sources = uiState.playbackState.item?.mediaSources.orEmpty()
    val activeSourceId = uiState.playbackState.streamChoice?.mediaSource?.id
    val currentMaxBitrate = uiState.preferences.playback.maxBitrateBps

    LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (sources.isNotEmpty()) {
            item {
                Text(
                    text = "Media Versions",
                    style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SolsticeTheme.colorScheme.primary,
                )
            }
            items(sources, key = { it.id }) { source ->
                SelectableTrackRow(
                    title = source.name,
                    subtitle = listOfNotNull(
                        source.container?.uppercase(),
                        source.videoStream?.let { "${it.width}×${it.height}" },
                        formatBitrate(source.bitRateBps?.toLong()),
                    ).joinToString(" · "),
                    selected = source.id == activeSourceId,
                    icon = Icons.Rounded.Tune,
                    onClick = { onSelectMediaSource(source.id) },
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Max Streaming Bitrate",
                style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = SolsticeTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                    100_000_000L to "Max (100M)",
                    40_000_000L to "40 Mbps",
                    20_000_000L to "20 Mbps",
                    10_000_000L to "10 Mbps",
                    5_000_000L to "5 Mbps",
                    2_000_000L to "2 Mbps",
                ).forEach { (bps, label) ->
                    SolsticeFilterChip(
                        label = label,
                        selected = currentMaxBitrate == bps,
                        onClick = { onSetMaxBitrate(bps) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExternalPlayerDrawerContent(
    uiState: VideoPlayerUiState,
    onLaunchExternalPlayer: (String) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            SolsticePrimaryPillButton(
                text = "Open System Player Chooser",
                icon = Icons.Rounded.OpenInNew,
                onClick = { onLaunchExternalPlayer("") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        items(uiState.installedExternalPlayers, key = { it.componentIdentifier }) { app ->
            SelectableTrackRow(
                title = app.name,
                subtitle = app.packageName,
                selected = false,
                icon = Icons.Rounded.OpenInNew,
                onClick = { onLaunchExternalPlayer(app.componentIdentifier) },
            )
        }
        if (uiState.installedExternalPlayers.isEmpty()) {
            item {
                Text(
                    text = "No third-party players (VLC, MX Player, mpv-android, Vimu) detected on this device.",
                    style = SolsticeTheme.typography.bodyMedium,
                    color = SolsticeTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SelectableTrackRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerLow,
                shape,
            )
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.02f,
                showGlowHalo = false,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleSmall.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                ),
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private fun drawerTitle(type: PlayerDrawerType): String = when (type) {
    PlayerDrawerType.TRACKS -> "Audio & Subtitles"
    PlayerDrawerType.SUBTITLE_SEARCH -> "Download Subtitles"
    PlayerDrawerType.SPEED_AND_SCALE -> "Speed & Aspect"
    PlayerDrawerType.CHAPTERS -> "Chapters"
    PlayerDrawerType.FILTERS -> "Video Filters"
    PlayerDrawerType.VERSIONS_AND_QUALITY -> "Versions & Quality"
    PlayerDrawerType.EXTERNAL_PLAYER -> "External Player"
}

internal fun formatTimestamp(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}

internal fun formatBitrate(bps: Long?): String {
    if (bps == null || bps <= 0L) return "—"
    return if (bps >= 1_000_000L) {
        "${"%.1f".format(bps / 1_000_000.0)} Mbps"
    } else {
        "${bps / 1_000L} kbps"
    }
}
