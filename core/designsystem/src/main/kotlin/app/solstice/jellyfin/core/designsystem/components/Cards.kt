package app.solstice.jellyfin.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import coil3.compose.AsyncImage

/**
 * Joyful jewel-tinted hub/discovery tile directly inspired by `afterlight.stream`'s `#tools` row.
 *
 * Renders a `125°` subtle color wash (`hue @ 14%` -> `surfaceContainerLow`) with a luminous icon
 * container that playfully tilts and scales when focused or hovered.
 */
@Composable
fun SolsticeDiscoveryTile(
    title: String,
    icon: ImageVector,
    accentHue: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    tiltRight: Boolean = false,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val reducedMotion = LocalReducedMotion.current
    val shape = RoundedCornerShape(SolsticeTheme.spacing.tileRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val iconRotation by animateFloatAsState(
        targetValue = if (isFocused && !reducedMotion) (if (tiltRight) 16f else -14f) else 0f,
        animationSpec = tween(durationMillis = 420, easing = SolsticeMotion.OutEasing),
        label = "TileIconRotate",
    )
    val iconScale by animateFloatAsState(
        targetValue = if (isFocused && !reducedMotion) 1.14f else 1f,
        animationSpec = tween(durationMillis = 420, easing = SolsticeMotion.OutEasing),
        label = "TileIconScale",
    )

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) accentHue.copy(alpha = 0.7f) else extended.glassBorder,
        animationSpec = tween(220),
        label = "TileBorder",
    )

    val tileHeight = if (layoutInfo.isTv) 64.dp else 56.dp

    Row(
        modifier = modifier
            .height(tileHeight)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.04f,
                ringWidth = 2.5.dp,
                ringGap = 2.dp,
                ringColor = accentHue,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        accentHue.copy(alpha = if (isFocused) 0.24f else 0.13f),
                        colorScheme.surfaceContainerLow,
                    ),
                    start = Offset.Zero,
                    end = Offset(360f, 180f),
                ),
                shape = shape,
            )
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(if (layoutInfo.isTv) 38.dp else 34.dp)
                .graphicsLayer {
                    rotationZ = iconRotation
                    scaleX = iconScale
                    scaleY = iconScale
                }
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentHue.copy(alpha = 0.32f), Color.Transparent),
                        ),
                        radius = size.minDimension * 0.85f,
                    )
                }
                .background(accentHue.copy(alpha = 0.18f), CircleShape)
                .border(1.dp, accentHue.copy(alpha = 0.42f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentHue,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(verticalArrangement = Arrangement.Center) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Immutable
data class SolsticeCardBadges(
    val rating: String? = null,
    val isWatched: Boolean = false,
    val unplayedCount: Int? = null,
    val isFavorite: Boolean = false,
    val qualityTag: String? = null,
    val statusLabel: String? = null,
    val statusColor: Color? = null,
    val progress: Float? = null,
)

/**
 * Signature `2:3` Poster Card (`afterlight.stream` `.card`) for Movies, TV Series, Collections,
 * and Discover items.
 *
 * Features a `15.dp` rounded cover with subtle `1dp` inner glass rim light, frosted top-left star
 * rating badge, top-right watched/unplayed/favorite cluster, bottom `4dp` progress bar, and a
 * crisp 2-line caption whose title smoothly tints to `primary` on focus.
 */
@Composable
fun SolsticePosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badges: SolsticeCardBadges = SolsticeCardBadges(),
    cardWidth: Dp? = null,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val radius = SolsticeTheme.spacing.posterRadius
    val coverShape = RoundedCornerShape(radius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val titleColor by animateColorAsState(
        targetValue = if (isFocused) colorScheme.primary else colorScheme.onSurface,
        animationSpec = tween(150),
        label = "PosterTitleColor",
    )

    Column(
        modifier = modifier
            .then(if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .solsticeTvFocusable(
                    shape = coverShape,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onFocusChanged = onFocusChanged,
                    focusedScale = SolsticeMotion.TvCardFocusScale,
                    ringWidth = 2.5.dp,
                    ringGap = 2.dp,
                    role = Role.Button,
                    interactionSource = interactionSource,
                )
                .clip(coverShape)
                .background(colorScheme.surfaceContainerHigh, coverShape),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PosterFallbackArtwork(title = title)
            }

            // Subtle top vignette + 1dp inner glass rim so dark posters never vanish into obsidian
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.28f),
                            0.25f to Color.Transparent,
                            0.78f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.35f),
                        ),
                    )
                    .border(1.dp, extended.posterInnerRim, coverShape),
            )

            // Top-Left Frosted Rating Chip
            if (!badges.rating.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extended.badgeFrostedDark)
                        .padding(horizontal = 7.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = extended.warning,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = badges.rating,
                        style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                }
            }

            // Top-Right Status / Watched / Unplayed / Favorite Badge Cluster
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (!badges.statusLabel.isNullOrBlank()) {
                    val statusBg = badges.statusColor ?: extended.success
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(statusBg.copy(alpha = 0.92f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = badges.statusLabel,
                            style = SolsticeTheme.typography.labelMedium.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            ),
                            color = Color(0xFF0A0B0F),
                        )
                    }
                }

                if (badges.unplayedCount != null && badges.unplayedCount > 0) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.primary)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = badges.unplayedCount.toString(),
                            style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = colorScheme.onPrimary,
                        )
                    }
                } else if (badges.isWatched) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(extended.badgeFrostedDark)
                            .border(1.dp, extended.success.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Watched",
                            tint = extended.success,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }

                if (badges.isFavorite) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(extended.badgeFrostedDark),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Favorite",
                            tint = extended.tileRose,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }
            }

            // Bottom-Left Quality Tag (e.g. 4K DV)
            if (!badges.qualityTag.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 8.dp, bottom = if (badges.progress != null) 11.dp else 8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(extended.badgeFrostedDark)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = badges.qualityTag,
                        style = SolsticeTheme.typography.labelMedium.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                        ),
                        color = colorScheme.primary,
                    )
                }
            }

            // Bottom Resume Progress Bar (`4dp` accent over translucent track)
            val progress = badges.progress?.coerceIn(0f, 1f)
            if (progress != null && progress > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.32f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(progress)
                            .background(colorScheme.primary),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            style = SolsticeTheme.typography.titleMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * `16:9` Landscape Card for Continue Watching, Next Up, Episodes, and Live TV On Now.
 */
@Composable
fun SolsticeBackdropCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeTopStart: String? = null,
    badgeTopEnd: String? = null,
    isLive: Boolean = false,
    progress: Float? = null,
    cardWidth: Dp? = null,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(SolsticeTheme.spacing.backdropRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val titleColor by animateColorAsState(
        targetValue = if (isFocused) colorScheme.primary else colorScheme.onSurface,
        animationSpec = tween(150),
        label = "BackdropTitleColor",
    )

    Column(
        modifier = modifier
            .then(if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .solsticeTvFocusable(
                    shape = shape,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    onFocusChanged = onFocusChanged,
                    focusedScale = 1.05f,
                    ringWidth = 2.5.dp,
                    ringGap = 2.dp,
                    role = Role.Button,
                    interactionSource = interactionSource,
                )
                .clip(shape)
                .background(colorScheme.surfaceContainerHigh, shape),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PosterFallbackArtwork(title = title)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.24f),
                            0.45f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.52f),
                        ),
                    )
                    .border(1.dp, extended.posterInnerRim, shape),
            )

            // Subtle frosted play icon peek on TV focus
            if (isFocused) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(extended.badgeFrostedDark)
                        .border(1.dp, colorScheme.primary.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }

            // Top-Start Pill (e.g. `S02 · E05` or `LIVE`)
            if (isLive || !badgeTopStart.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extended.badgeFrostedDark)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    if (isLive) {
                        PulsingLiveDot(dotSize = 5.dp)
                    }
                    if (!badgeTopStart.isNullOrBlank()) {
                        Text(
                            text = badgeTopStart,
                            style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
            }

            // Top-End Pill (e.g. `34m left`)
            if (!badgeTopEnd.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(extended.badgeFrostedDark)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = badgeTopEnd,
                        style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = colorScheme.onBackground,
                    )
                }
            }

            // Bottom Progress Bar
            val clamped = progress?.coerceIn(0f, 1f)
            if (clamped != null && clamped > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(Color.White.copy(alpha = 0.34f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(clamped)
                            .background(if (isLive) extended.liveRed else colorScheme.primary),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = title,
            style = SolsticeTheme.typography.titleMedium,
            color = titleColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Circular/squircle Person Card for Cast & Crew shelves.
 */
@Composable
fun SolsticePersonCard(
    name: String,
    role: String?,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    avatarSize: Dp = if (LocalAdaptiveLayoutInfo.current.isTv) 96.dp else 80.dp,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier.width(avatarSize + 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .solsticeTvFocusable(
                    shape = CircleShape,
                    onClick = onClick,
                    focusedScale = 1.08f,
                    ringWidth = 2.5.dp,
                    ringGap = 2.dp,
                    role = Role.Button,
                    interactionSource = interactionSource,
                )
                .clip(CircleShape)
                .background(colorScheme.surfaceContainerHigh, CircleShape)
                .border(1.dp, extended.posterInnerRim, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(avatarSize * 0.44f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = name,
            style = SolsticeTheme.typography.titleSmall,
            color = if (isFocused) colorScheme.primary else colorScheme.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!role.isNullOrBlank()) {
            Text(
                text = role,
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * `1:1` Square Artwork Card for Music Albums, Artists, and Playlists.
 */
@Composable
fun SolsticeSquareCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    cardWidth: Dp? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier
            .then(if (cardWidth != null) Modifier.width(cardWidth) else Modifier.fillMaxWidth()),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .solsticeTvFocusable(
                    shape = shape,
                    onClick = onClick,
                    onLongClick = onLongClick,
                    focusedScale = 1.06f,
                    ringWidth = 2.5.dp,
                    ringGap = 2.dp,
                    role = Role.Button,
                    interactionSource = interactionSource,
                )
                .clip(shape)
                .background(colorScheme.surfaceContainerHigh, shape)
                .border(1.dp, extended.posterInnerRim, shape),
        ) {
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                PosterFallbackArtwork(title = title)
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = title,
            style = SolsticeTheme.typography.titleMedium,
            color = if (isFocused) colorScheme.primary else colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (!subtitle.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PosterFallbackArtwork(title: String) {
    val colorScheme = SolsticeTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colorScheme.primaryContainer.copy(alpha = 0.7f),
                        colorScheme.surfaceContainerLow,
                    ),
                ),
            )
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = null,
                tint = colorScheme.primary.copy(alpha = 0.75f),
                modifier = Modifier.size(28.dp),
            )
            Text(
                text = title,
                style = SolsticeTheme.typography.titleSmall,
                color = colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
