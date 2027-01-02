package app.solstice.jellyfin.core.designsystem.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

/**
 * UI projection model for a Spotlight slide in [SolsticeHeroStage].
 */
@Immutable
data class SolsticeHeroItem(
    val id: String,
    val title: String,
    val eyebrow: String = "SPOTLIGHT",
    val backdropUrl: String?,
    val thumbnailUrl: String? = backdropUrl,
    val logoUrl: String? = null,
    val rating: String? = null,
    val year: String? = null,
    val runtime: String? = null,
    val genres: List<String> = emptyList(),
    val techBadges: List<String> = emptyList(),
    val overview: String? = null,
    val isFavorite: Boolean = false,
    val resumeProgress: Float? = null,
    val primaryActionLabel: String = if (resumeProgress != null && resumeProgress > 0.02f) {
        "Resume"
    } else {
        "Watch now"
    },
)

/**
 * Signature `afterlight.stream` Panoramic Stage Hero Carousel tailored for both 10-foot TV and Phone.
 *
 * - **TV / Landscape:** Right-offset 84% full-bleed backdrop with horizontal left alpha feather +
 *   triple atmospheric scrim, ClearLogo (w/ editorial display fallback), projector-beam eyebrow,
 *   metadata & tech badges, 2-line overview, pill CTAs, and bottom-right 6-slide filmstrip reel
 *   with live auto-advance progress bar, tabular `01 / 06` counter, and [MorphingPlayPauseButton].
 * - **Phone Portrait:** Vertical top-78% backdrop melting into obsidian, centered ClearLogo,
 *   compact metadata, centered pill CTAs, and horizontally scrollable thumbnail reel.
 */
@Composable
fun SolsticeHeroStage(
    items: List<SolsticeHeroItem>,
    onPlayClick: (SolsticeHeroItem) -> Unit,
    onDetailsClick: (SolsticeHeroItem) -> Unit,
    onToggleFavorite: (SolsticeHeroItem) -> Unit,
    modifier: Modifier = Modifier,
    autoAdvanceMs: Long = SolsticeMotion.HeroAutoAdvanceMs,
    heroHeight: Dp? = null,
    topContentInset: Dp = 68.dp,
    primaryActionFocusRequester: FocusRequester = remember { FocusRequester() },
    onActiveItemChanged: ((SolsticeHeroItem) -> Unit)? = null,
) {
    if (items.isEmpty()) return

    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val reducedMotion = LocalReducedMotion.current
    val safeItems = remember(items) { items.take(6) }

    var activeIndex by remember(safeItems) { mutableIntStateOf(0) }
    val clampedIndex = activeIndex.coerceIn(0, safeItems.lastIndex)
    val activeItem = safeItems[clampedIndex]

    var userPaused by remember { mutableStateOf(false) }
    var isHeroFocused by remember { mutableStateOf(false) }
    var slideProgress by remember(clampedIndex) { mutableFloatStateOf(0f) }

    val isCarouselRunning = !userPaused && !isHeroFocused && !reducedMotion && safeItems.size > 1

    LaunchedEffect(activeItem.id) {
        onActiveItemChanged?.invoke(activeItem)
    }

    LaunchedEffect(clampedIndex, isCarouselRunning, safeItems.size, autoAdvanceMs) {
        if (!isCarouselRunning || autoAdvanceMs <= 0L) {
            slideProgress = 0f
            return@LaunchedEffect
        }
        val steps = 70
        val stepDelay = (autoAdvanceMs / steps).coerceAtLeast(32L)
        for (i in 1..steps) {
            delay(stepDelay)
            slideProgress = i / steps.toFloat()
        }
        activeIndex = (clampedIndex + 1) % safeItems.size
    }

    val resolvedHeight = heroHeight ?: when {
        layoutInfo.isTv -> 396.dp
        layoutInfo.isTablet -> 416.dp
        layoutInfo.isLandscape -> 352.dp
        else -> 490.dp
    }

    // NOTE: Do NOT attach solsticeFocusGroup on the full-bleed Box (y=0..396dp), because it
    // overlaps SolsticeTopGlassBar (y=0..67dp) and causes Compose 2D focus search to reject DOWN
    // from the Top Bar. Attach focusGroup strictly on the bottom CTA & filmstrip rows below!
    val stageModifier = modifier
        .fillMaxWidth()
        .height(resolvedHeight)
        .background(SolsticeTheme.colorScheme.background)
        .onFocusChanged { isHeroFocused = it.hasFocus }

    if (layoutInfo.isCompactPhone) {
        MobileHeroStageContent(
            items = safeItems,
            activeIndex = clampedIndex,
            activeItem = activeItem,
            isPlaying = !userPaused,
            slideProgress = slideProgress,
            topContentInset = topContentInset,
            onSelectIndex = { activeIndex = it },
            onToggleAutoPlay = { userPaused = !userPaused },
            onPlayClick = { onPlayClick(activeItem) },
            onDetailsClick = { onDetailsClick(activeItem) },
            onToggleFavorite = { onToggleFavorite(activeItem) },
            modifier = stageModifier,
        )
    } else {
        PanoramicHeroStageContent(
            items = safeItems,
            activeIndex = clampedIndex,
            activeItem = activeItem,
            isPlaying = !userPaused,
            slideProgress = slideProgress,
            topContentInset = topContentInset,
            primaryActionFocusRequester = primaryActionFocusRequester,
            onSelectIndex = { activeIndex = it },
            onToggleAutoPlay = { userPaused = !userPaused },
            onPlayClick = { onPlayClick(activeItem) },
            onDetailsClick = { onDetailsClick(activeItem) },
            onToggleFavorite = { onToggleFavorite(activeItem) },
            modifier = stageModifier,
        )
    }
}

@Composable
private fun PanoramicHeroStageContent(
    items: List<SolsticeHeroItem>,
    activeIndex: Int,
    activeItem: SolsticeHeroItem,
    isPlaying: Boolean,
    slideProgress: Float,
    topContentInset: Dp,
    primaryActionFocusRequester: FocusRequester,
    onSelectIndex: (Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current

    Box(modifier = modifier) {
        // Right-offset 84% panoramic backdrop with horizontal alpha feather (`afterlight.stream` .frame)
        Crossfade(
            targetState = activeItem.backdropUrl,
            animationSpec = tween(if (reducedMotion) 0 else 720, easing = SolsticeMotion.StandardEasing),
            label = "HeroBackdropCrossfade",
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.84f)
                .align(Alignment.CenterEnd)
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.38f to Color.Black,
                            1.0f to Color.Black,
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                },
        ) { backdropUrl ->
            if (!backdropUrl.isNullOrBlank()) {
                AsyncImage(
                    model = backdropUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    extended.ambientGlow.copy(alpha = 0.25f),
                                    colorScheme.background,
                                ),
                            ),
                        ),
                )
            }
        }

        // Triple-layer atmospheric scrim (top navbar fade, bottom melt, 90deg left reading gradient)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to extended.scrimHeroStart.copy(alpha = 0.85f),
                        0.22f to extended.scrimHeroStart.copy(alpha = 0.22f),
                        0.40f to Color.Transparent,
                        0.60f to colorScheme.background.copy(alpha = 0.14f),
                        0.92f to extended.scrimHeroBottom,
                        1.0f to colorScheme.background,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0.0f to extended.scrimHeroStart,
                        0.22f to extended.scrimHeroStart.copy(alpha = 0.84f),
                        0.44f to extended.scrimHeroStart.copy(alpha = 0.36f),
                        0.68f to Color.Transparent,
                    ),
                ),
        )

        // Left Editorial Copy & Actions (50% column anchored strictly below top chrome bar)
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.50f)
                .padding(
                    start = layoutInfo.horizontalSafePadding,
                    top = topContentInset + 18.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            AnimatedContent(
                targetState = activeItem,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(380, easing = SolsticeMotion.OutEasing)) +
                            slideInVertically(tween(420, easing = SolsticeMotion.OutEasing)) { it / 12 }) togetherWith
                            fadeOut(tween(180))
                    }
                },
                label = "HeroCopyTransition",
            ) { item ->
                Column(modifier = Modifier.widthIn(max = 430.dp)) {
                    ProjectorBeamEyebrow(text = item.eyebrow)

                    Spacer(modifier = Modifier.height(8.dp))

                    if (!item.logoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .height(if (layoutInfo.isTv) 80.dp else 64.dp)
                                .widthIn(max = 340.dp),
                        )
                    } else {
                        Text(
                            text = item.title,
                            style = SolsticeTheme.typography.displayLarge,
                            color = colorScheme.onBackground,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    HeroMetadataStrip(
                        rating = item.rating,
                        year = item.year,
                        runtime = item.runtime,
                        genres = item.genres,
                        techBadges = item.techBadges,
                        centered = false,
                    )

                    if (!item.overview.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = item.overview,
                            style = SolsticeTheme.typography.bodyLarge,
                            color = colorScheme.onBackground.copy(alpha = 0.85f),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.solsticeFocusGroup(fallback = primaryActionFocusRequester),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SolsticePrimaryPillButton(
                    text = activeItem.primaryActionLabel,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPlayClick,
                    modifier = Modifier.focusRequester(primaryActionFocusRequester),
                )
                SolsticeGlassPillButton(
                    text = "Details",
                    icon = Icons.Rounded.Info,
                    onClick = onDetailsClick,
                )
                SolsticeCircularGlassIconButton(
                    icon = if (activeItem.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (activeItem.isFavorite) "Remove from My List" else "Add to My List",
                    active = activeItem.isFavorite,
                    onClick = onToggleFavorite,
                )
            }
        }

        // Bottom-Right Filmstrip Thumbnail Reel (`afterlight.stream` .reel) sized for >= 48dp clearance from CTA row
        if (items.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = layoutInfo.horizontalSafePadding, bottom = 26.dp)
                    .solsticeFocusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MorphingPlayPauseButton(
                    isPlaying = isPlaying,
                    onToggle = onToggleAutoPlay,
                    size = 32.dp,
                )

                // Tabular slide counter `01 / 06` with skewed divider
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "%02d".format(activeIndex + 1),
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.onBackground,
                    )
                    Canvas(modifier = Modifier.size(width = 5.dp, height = 12.dp)) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.45f),
                            start = Offset(size.width, 0f),
                            end = Offset(0f, size.height),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }
                    Text(
                        text = "%02d".format(items.size),
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items.forEachIndexed { idx, slide ->
                        HeroFilmstripThumb(
                            imageUrl = slide.thumbnailUrl ?: slide.backdropUrl,
                            title = slide.title,
                            isActive = idx == activeIndex,
                            progress = if (idx == activeIndex) slideProgress else 0f,
                            onClick = { onSelectIndex(idx) },
                            thumbWidth = if (layoutInfo.isTv) 48.dp else 40.dp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileHeroStageContent(
    items: List<SolsticeHeroItem>,
    activeIndex: Int,
    activeItem: SolsticeHeroItem,
    isPlaying: Boolean,
    slideProgress: Float,
    topContentInset: Dp,
    onSelectIndex: (Int) -> Unit,
    onToggleAutoPlay: () -> Unit,
    onPlayClick: () -> Unit,
    onDetailsClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current

    Box(modifier = modifier) {
        Crossfade(
            targetState = activeItem.backdropUrl,
            animationSpec = tween(if (reducedMotion) 0 else 600),
            label = "MobileHeroBackdrop",
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .align(Alignment.TopCenter),
        ) { url ->
            if (!url.isNullOrBlank()) {
                AsyncImage(
                    model = url,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // Vertical obsidian melt scrim matching `afterlight.stream` mobile stage
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to extended.scrimHeroStart.copy(alpha = 0.82f),
                        0.26f to Color.Transparent,
                        0.45f to colorScheme.background.copy(alpha = 0.25f),
                        0.72f to colorScheme.background.copy(alpha = 0.88f),
                        0.88f to colorScheme.background,
                        1.0f to colorScheme.background,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = topContentInset, bottom = 14.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!activeItem.logoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = activeItem.logoUrl,
                    contentDescription = activeItem.title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .height(78.dp)
                        .fillMaxWidth(0.72f),
                )
            } else {
                Text(
                    text = activeItem.title,
                    style = SolsticeTheme.typography.displayLarge,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            HeroMetadataStrip(
                rating = activeItem.rating,
                year = activeItem.year,
                runtime = activeItem.runtime,
                genres = activeItem.genres.take(2),
                techBadges = activeItem.techBadges.take(2),
                centered = true,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticePrimaryPillButton(
                    text = activeItem.primaryActionLabel,
                    icon = Icons.Rounded.PlayArrow,
                    onClick = onPlayClick,
                )
                SolsticeGlassPillButton(
                    text = "Details",
                    icon = Icons.Rounded.Info,
                    onClick = onDetailsClick,
                )
                SolsticeCircularGlassIconButton(
                    icon = if (activeItem.isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Save to My List",
                    active = activeItem.isFavorite,
                    onClick = onToggleFavorite,
                )
            }

            if (items.size > 1) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MorphingPlayPauseButton(
                        isPlaying = isPlaying,
                        onToggle = onToggleAutoPlay,
                        size = 34.dp,
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp),
                    ) {
                        itemsIndexed(items, key = { _, item -> item.id }) { idx, slide ->
                            HeroFilmstripThumb(
                                imageUrl = slide.thumbnailUrl ?: slide.backdropUrl,
                                title = slide.title,
                                isActive = idx == activeIndex,
                                progress = if (idx == activeIndex) slideProgress else 0f,
                                onClick = { onSelectIndex(idx) },
                                thumbWidth = 52.dp,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetadataStrip(
    rating: String?,
    year: String?,
    runtime: String?,
    genres: List<String>,
    techBadges: List<String>,
    centered: Boolean,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val entries = buildList {
        if (!year.isNullOrBlank()) add(year)
        if (!runtime.isNullOrBlank()) add(runtime)
        addAll(genres.take(2))
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(
            space = 8.dp,
            alignment = if (centered) Alignment.CenterHorizontally else Alignment.Start,
        ),
    ) {
        if (!rating.isNullOrBlank()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = rating,
                    style = SolsticeTheme.typography.labelLarge,
                    color = colorScheme.primary,
                )
            }
        }

        entries.forEachIndexed { idx, entry ->
            if (idx > 0 || !rating.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .size(3.dp)
                        .background(colorScheme.onBackground.copy(alpha = 0.45f), CircleShape),
                )
            }
            Text(
                text = entry,
                style = SolsticeTheme.typography.titleSmall,
                color = colorScheme.onBackground.copy(alpha = 0.92f),
                maxLines = 1,
            )
        }

        techBadges.take(2).forEach { badge ->
            SolsticeTechBadge(text = badge)
        }
    }
}

@Composable
private fun HeroFilmstripThumb(
    imageUrl: String?,
    title: String,
    isActive: Boolean,
    progress: Float,
    onClick: () -> Unit,
    thumbWidth: Dp,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(8.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = LinearEasing),
        label = "HeroThumbProgress",
    )

    Box(
        modifier = Modifier
            .width(thumbWidth)
            .aspectRatio(1.46f)
            .alpha(if (isActive || isFocused) 1f else 0.62f)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.09f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Tab,
                interactionSource = interactionSource,
            )
            .clip(shape)
            .background(colorScheme.surfaceContainerHigh, shape)
            .then(
                if (isActive && !isFocused) {
                    Modifier.border(2.dp, colorScheme.primary, shape)
                } else {
                    Modifier
                },
            ),
    ) {
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(Color.White.copy(alpha = 0.25f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedProgress.coerceAtLeast(0.06f))
                        .background(colorScheme.primary),
                )
            }
        }
    }
}
