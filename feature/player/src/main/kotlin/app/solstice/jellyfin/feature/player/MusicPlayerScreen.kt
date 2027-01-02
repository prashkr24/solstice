package app.solstice.jellyfin.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.MorphingPlayPauseButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.MusicRepeatMode
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.SyncedLyrics
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun MusicPlayerRoute(
    itemId: String? = null,
    albumId: String? = null,
    shuffle: Boolean = false,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MusicPlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(itemId, albumId, shuffle) {
        viewModel.startIfRequested(itemId = itemId, albumId = albumId, shuffle = shuffle)
    }

    MusicPlayerScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onTogglePlayPause = viewModel::togglePlayPause,
        onSkipNext = viewModel::skipNext,
        onSkipPrevious = viewModel::skipPrevious,
        onSeekTo = viewModel::seekTo,
        onSeekToLyric = viewModel::seekToLyricLine,
        onToggleShuffle = viewModel::toggleShuffle,
        onCycleRepeat = viewModel::cycleRepeatMode,
        onStartInstantMix = viewModel::startInstantMix,
        onToggleVisualizer = viewModel::toggleVisualizer,
        onSelectTab = viewModel::selectTab,
        onSkipToQueueIndex = viewModel::skipToQueueIndex,
        onRemoveQueueItem = viewModel::removeFromQueue,
        onMoveQueueItem = viewModel::moveQueueItem,
        modifier = modifier,
    )
}

@Composable
fun MusicPlayerScreen(
    uiState: MusicPlayerUiState,
    onNavigateBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekToLyric: (Int) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onStartInstantMix: () -> Unit,
    onToggleVisualizer: () -> Unit,
    onSelectTab: (MusicSideTab) -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val track = uiState.playerState.currentTrack
    val ambientGlow = rememberAmbientGlowColor(imageUrl = track?.artworkUrl)

    // Rotate Song + Artist backdrops every 2 minutes (Wholphin Music parity)
    val backdrops = remember(track?.id) {
        listOfNotNull(track?.backdropUrls?.firstOrNull(), track?.artworkUrl)
            .plus(track?.backdropUrls.orEmpty())
            .distinct()
    }
    var backdropIndex by remember(track?.id) { mutableIntStateOf(0) }
    LaunchedEffect(backdrops) {
        if (backdrops.size > 1) {
            while (true) {
                delay(120_000L)
                backdropIndex = (backdropIndex + 1) % backdrops.size
            }
        }
    }

    SolsticeAmbientCanvas(
        glowColor = ambientGlow,
        glowAlpha = 0.28f,
        modifier = modifier.fillMaxSize(),
    ) {
        // Subtle rotated artist backdrop behind frosted cinema canvas
        if (uiState.preferences.showBackdrop && backdrops.isNotEmpty()) {
            AsyncImage(
                model = backdrops[backdropIndex % backdrops.size],
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().alpha(0.20f),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                SolsticeTheme.colorScheme.background.copy(alpha = 0.55f),
                                SolsticeTheme.colorScheme.background.copy(alpha = 0.92f),
                            ),
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                .padding(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = layoutInfo.verticalSafePadding,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        size = 42.dp,
                    )
                    Column {
                        Text(
                            text = "Now Playing",
                            style = SolsticeTheme.typography.labelLarge,
                            color = SolsticeTheme.colorScheme.primary,
                        )
                        Text(
                            text = track?.albumName ?: "Solstice Audio",
                            style = SolsticeTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = SolsticeTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolsticeGlassPillButton(
                        text = "Instant Mix (200)",
                        icon = Icons.Rounded.AutoAwesome,
                        onClick = onStartInstantMix,
                        enabled = track != null,
                        height = 40.dp,
                    )
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.GraphicEq,
                        contentDescription = "Toggle 96-bar Visualizer",
                        active = uiState.preferences.showVisualizer,
                        onClick = onToggleVisualizer,
                        size = 40.dp,
                    )
                }
            }

            if (uiState.isLoadingQueue) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = SolsticeTheme.colorScheme.primary)
                }
            } else if (track == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    SolsticeEmptyState(
                        title = "Nothing Playing",
                        message = uiState.loadError ?: "Pick an album, song, or Instant Mix from your Music library to begin listening.",
                        icon = Icons.Rounded.MusicNote,
                        actionLabel = "Go Back",
                        onActionClick = onNavigateBack,
                    )
                }
            } else if (layoutInfo.isTv || layoutInfo.isLandscape || layoutInfo.isTablet) {
                // 2-column panoramic stage for TV, Tablet, and Phone Landscape
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    MusicDeckColumn(
                        uiState = uiState,
                        track = track,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        modifier = Modifier.weight(0.46f).fillMaxHeight(),
                    )
                    MusicSidePanel(
                        uiState = uiState,
                        onSelectTab = onSelectTab,
                        onSeekToLyric = onSeekToLyric,
                        onSkipToQueueIndex = onSkipToQueueIndex,
                        onRemoveQueueItem = onRemoveQueueItem,
                        onMoveQueueItem = onMoveQueueItem,
                        modifier = Modifier.weight(0.54f).fillMaxHeight(),
                    )
                }
            } else {
                // Compact Phone Portrait layout
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MusicDeckColumn(
                        uiState = uiState,
                        track = track,
                        onTogglePlayPause = onTogglePlayPause,
                        onSkipNext = onSkipNext,
                        onSkipPrevious = onSkipPrevious,
                        onSeekTo = onSeekTo,
                        onToggleShuffle = onToggleShuffle,
                        onCycleRepeat = onCycleRepeat,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    MusicSidePanel(
                        uiState = uiState,
                        onSelectTab = onSelectTab,
                        onSeekToLyric = onSeekToLyric,
                        onSkipToQueueIndex = onSkipToQueueIndex,
                        onRemoveQueueItem = onRemoveQueueItem,
                        onMoveQueueItem = onMoveQueueItem,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MusicDeckColumn(
    uiState: MusicPlayerUiState,
    track: MusicTrack,
    onTogglePlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val reducedMotion = LocalReducedMotion.current
    val state = uiState.playerState
    val colorScheme = SolsticeTheme.colorScheme

    // Subtle vinyl rotation while playing
    val rotationDeg = if (state.isPlaying && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "AlbumDiscSpin")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 28_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "DiscRotation",
        ).value
    } else {
        0f
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
    ) {
        if (uiState.preferences.showAlbumCover) {
            val coverMaxSize = if (layoutInfo.isTv) 260.dp else 210.dp
            Box(
                modifier = Modifier
                    .widthIn(max = coverMaxSize)
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colorScheme.surfaceContainer)
                    .border(1.5.dp, SolsticeTheme.extended.glassBorder, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                if (!track.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                if (uiState.preferences.showVisualizer) {
                                    rotationZ = rotationDeg * 0.05f
                                }
                            },
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(72.dp),
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = track.title,
                style = SolsticeTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.displayArtist.ifBlank { "Unknown Artist" },
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 96-Bar Audio Visualizer Spectrum
        if (uiState.preferences.showVisualizer && state.visualizerBands.isNotEmpty()) {
            NinetySixBarVisualizer(
                bands = state.visualizerBands,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            )
        }

        // Scrub bar + tabular timestamps (sleek continuous cinema bar without M3 detached thumb)
        val durationMs = state.durationMs.coerceAtLeast(1L)
        val posMs = state.positionMs.coerceIn(0L, durationMs)
        val musicProgress = (posMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        Column(modifier = Modifier.fillMaxWidth()) {
            SolsticeCinemaScrubBar(
                progress = musicProgress,
                onSeekFraction = { frac -> onSeekTo((frac * durationMs).toLong()) },
                onSeekFinished = {},
                trackHeight = 5.dp,
                thumbSize = 14.dp,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatTimestamp(posMs),
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatTimestamp(durationMs),
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        // Transport controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SolsticeCircularGlassIconButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                active = state.isShuffled,
                onClick = onToggleShuffle,
                size = 42.dp,
            )
            SolsticeCircularGlassIconButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                onClick = onSkipPrevious,
                size = 48.dp,
            )
            MorphingPlayPauseButton(
                isPlaying = state.isPlaying,
                onToggle = onTogglePlayPause,
                size = 62.dp,
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
            )
            SolsticeCircularGlassIconButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                onClick = onSkipNext,
                size = 48.dp,
            )
            val repeatIcon = if (state.repeatMode == MusicRepeatMode.ONE) {
                Icons.Rounded.RepeatOne
            } else {
                Icons.Rounded.Repeat
            }
            SolsticeCircularGlassIconButton(
                icon = repeatIcon,
                contentDescription = "Repeat mode",
                active = state.repeatMode != MusicRepeatMode.OFF,
                onClick = onCycleRepeat,
                size = 42.dp,
            )
        }
    }
}

@Composable
private fun NinetySixBarVisualizer(
    bands: List<Float>,
    modifier: Modifier = Modifier,
) {
    val primary = SolsticeTheme.colorScheme.primary
    val secondary = SolsticeTheme.colorScheme.secondary

    Canvas(modifier = modifier) {
        if (bands.isEmpty()) return@Canvas
        val count = bands.size
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.68f).coerceAtLeast(1.5f)
        val brush = Brush.verticalGradient(listOf(primary, secondary))

        bands.forEachIndexed { idx, value ->
            val clamped = value.coerceIn(0.03f, 1f)
            val barHeight = (size.height * clamped).coerceAtLeast(3f)
            val x = idx * slotWidth + (slotWidth - barWidth) / 2f
            val y = size.height - barHeight
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
private fun MusicSidePanel(
    uiState: MusicPlayerUiState,
    onSelectTab: (MusicSideTab) -> Unit,
    onSeekToLyric: (Int) -> Unit,
    onSkipToQueueIndex: (Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(22.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(extended.glassSurface, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SolsticeFilterChip(
                label = "Synced Lyrics",
                leadingIcon = Icons.Rounded.Lyrics,
                selected = uiState.selectedTab == MusicSideTab.LYRICS,
                onClick = { onSelectTab(MusicSideTab.LYRICS) },
            )
            SolsticeFilterChip(
                label = "Up Next (${uiState.playerState.queue.size})",
                leadingIcon = Icons.AutoMirrored.Rounded.QueueMusic,
                selected = uiState.selectedTab == MusicSideTab.QUEUE,
                onClick = { onSelectTab(MusicSideTab.QUEUE) },
            )
        }

        when (uiState.selectedTab) {
            MusicSideTab.LYRICS -> SyncedLyricsList(
                lyrics = uiState.playerState.lyrics,
                activeLyricIndex = uiState.activeLyricIndex,
                onSeekToLyric = onSeekToLyric,
                modifier = Modifier.fillMaxSize(),
            )
            MusicSideTab.QUEUE -> MusicQueueList(
                queue = uiState.playerState.queue,
                currentIndex = uiState.playerState.currentIndex,
                onSkipToIndex = onSkipToQueueIndex,
                onRemove = onRemoveQueueItem,
                onMove = onMoveQueueItem,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun SyncedLyricsList(
    lyrics: SyncedLyrics?,
    activeLyricIndex: Int,
    onSeekToLyric: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val colorScheme = SolsticeTheme.colorScheme

    LaunchedEffect(activeLyricIndex) {
        if (activeLyricIndex >= 0) {
            runCatching {
                listState.animateScrollToItem((activeLyricIndex - 2).coerceAtLeast(0))
            }
        }
    }

    if (lyrics == null || lyrics.lines.isEmpty()) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = "No lyrics available for this track.",
                style = SolsticeTheme.typography.bodyLarge,
                color = colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(lyrics.lines, key = { idx, _ -> "lyric_$idx" }) { index, line ->
            val isActive = index == activeLyricIndex
            val shape = RoundedCornerShape(12.dp)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (isActive) colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent,
                        shape,
                    )
                    .solsticeTvFocusable(
                        shape = shape,
                        onClick = { onSeekToLyric(index) },
                        enabled = line.startMs != null,
                        focusedScale = 1.02f,
                        showGlowHalo = false,
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = line.text.ifBlank { "♪" },
                    style = if (isActive) {
                        SolsticeTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold)
                    } else {
                        SolsticeTheme.typography.titleMedium
                    },
                    color = if (isActive) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                )
            }
        }
    }
}

@Composable
private fun MusicQueueList(
    queue: List<MusicTrack>,
    currentIndex: Int,
    onSkipToIndex: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(queue, key = { idx, track -> "${track.id}_$idx" }) { index, track ->
            val isCurrent = index == currentIndex
            val shape = RoundedCornerShape(14.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(
                        if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainerLow,
                        shape,
                    )
                    .solsticeTvFocusable(
                        shape = shape,
                        onClick = { onSkipToIndex(index) },
                        focusedScale = 1.02f,
                        showGlowHalo = false,
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!track.artworkUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = track.artworkUrl,
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = SolsticeTheme.typography.titleSmall.copy(
                            fontWeight = if (isCurrent) FontWeight.ExtraBold else FontWeight.SemiBold,
                        ),
                        color = if (isCurrent) colorScheme.onPrimaryContainer else colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${track.displayArtist} · ${formatTimestamp(track.durationMs)}",
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (index > 0) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Move up",
                        onClick = { onMove(index, index - 1) },
                        size = 34.dp,
                    )
                }
                if (index < queue.lastIndex) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Move down",
                        onClick = { onMove(index, index + 1) },
                        size = 34.dp,
                    )
                }
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.DeleteOutline,
                    contentDescription = "Remove from queue",
                    onClick = { onRemove(index) },
                    size = 34.dp,
                )
            }
        }
    }
}
