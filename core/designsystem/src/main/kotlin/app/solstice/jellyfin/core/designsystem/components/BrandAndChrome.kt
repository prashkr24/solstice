package app.solstice.jellyfin.core.designsystem.components

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.SpaceGroteskFontFamily
import coil3.compose.AsyncImage

/**
 * Radiant Solstice horizon-disc emblem sliced by projector scanlines with an angled play aperture
 * (echoing `afterlight.stream`'s iconic segmented sun mark), paired with lowercase Space Grotesk wordmark.
 */
@Composable
fun SolsticeBrandMark(
    modifier: Modifier = Modifier,
    showWordmark: Boolean = true,
    iconSize: Dp = 32.dp,
    wordmarkSizeSp: Float = 24f,
) {
    val extended = SolsticeTheme.extended
    val onBackground = SolsticeTheme.colorScheme.onBackground

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Canvas(modifier = Modifier.size(iconSize)) {
            val w = size.width
            val h = size.height
            val brush = Brush.linearGradient(
                colors = listOf(
                    extended.brandGradientStart,
                    extended.brandGradientMid,
                    extended.brandGradientEnd,
                ),
                start = Offset(0f, 0f),
                end = Offset(w * 0.95f, h),
            )

            // Upper sun dome with play-aperture cutout (even-odd fill)
            val dome = Path().apply {
                fillType = PathFillType.EvenOdd
                val r = w * 0.44f
                val cx = w * 0.5f
                val cy = h * 0.52f
                addArc(
                    oval = androidx.compose.ui.geometry.Rect(cx - r, cy - r, cx + r, cy + r),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = 180f,
                )
                lineTo(cx + r, cy)
                lineTo(cx - r, cy)
                close()

                // Angled cinema play wedge notch
                moveTo(w * 0.42f, h * 0.37f)
                lineTo(w * 0.65f, h * 0.52f)
                lineTo(w * 0.42f, h * 0.52f)
                close()
            }
            drawPath(path = dome, brush = brush)

            // Three horizon scanline bars tapering toward the base
            val bars = listOf(
                Triple(0.58f, 0.09f, 0.86f),
                Triple(0.73f, 0.08f, 0.68f),
                Triple(0.87f, 0.07f, 0.40f),
            )
            bars.forEach { (topRatio, heightRatio, widthRatio) ->
                val barW = w * widthRatio
                val barH = h * heightRatio
                val left = (w - barW) / 2f
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, h * topRatio),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(barH / 2f, barH / 2f),
                )
            }
        }

        if (showWordmark) {
            Text(
                text = "solstice",
                color = onBackground,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = wordmarkSizeSp.sp,
                letterSpacing = (-0.065).em,
                maxLines = 1,
            )
        }
    }
}

/**
 * Iconic 5-bar projector/equalizer beam motif (`afterlight.stream` `.beam`) paired with wide-tracked
 * uppercase Space Grotesk eyebrow copy (e.g. `SPOTLIGHT`, `CONTINUE WATCHING`, `ON AIR`).
 */
@Composable
fun ProjectorBeamEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = SolsticeTheme.colorScheme.primary,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Canvas(modifier = Modifier.size(width = 22.dp, height = 13.dp)) {
            val heights = floatArrayOf(0.24f, 0.62f, 1.0f, 0.72f, 0.44f)
            val barWidth = size.width * 0.11f
            val step = (size.width - barWidth) / (heights.size - 1)
            heights.forEachIndexed { index, ratio ->
                val barH = size.height * ratio
                val top = (size.height - barH) / 2f
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(index * step, top),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                )
            }
        }

        Text(
            text = text.uppercase(),
            style = SolsticeTheme.typography.labelSmall,
            color = SolsticeTheme.colorScheme.onBackground.copy(alpha = 0.9f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Pulsing live broadcast red dot with expanding sonar ring (`afterlight.stream` `@keyframes radioPulse`).
 */
@Composable
fun PulsingLiveDot(
    modifier: Modifier = Modifier,
    dotSize: Dp = 7.dp,
    color: Color = SolsticeTheme.extended.liveRed,
) {
    val reducedMotion = LocalReducedMotion.current
    val pulse = if (reducedMotion) {
        0f
    } else {
        val transition = rememberInfiniteTransition(label = "LivePulse")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = SolsticeMotion.OutEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "LivePulsePhase",
        ).value
    }

    Canvas(modifier = modifier.size(dotSize * 2.2f)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val coreRadius = dotSize.toPx() / 2f
        if (!reducedMotion && pulse > 0.1f) {
            val ringRadius = coreRadius * (1f + pulse * 1.15f)
            val ringAlpha = (1f - pulse).coerceIn(0f, 0.85f)
            drawCircle(
                color = color.copy(alpha = ringAlpha),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.25.dp.toPx()),
            )
        }
        drawCircle(
            color = color.copy(alpha = 0.25f),
            radius = coreRadius * 1.45f,
            center = center,
        )
        drawCircle(
            color = color,
            radius = coreRadius,
            center = center,
        )
    }
}

@Immutable
data class SolsticeNavDestination(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0,
    val isLiveIndicator: Boolean = false,
)

/**
 * Floating Afterlight-inspired Top Glass Pill Bar for TV and wide screens.
 *
 * Stays fully transparent over the panoramic Hero scrim and smoothly morphs (`280ms`) into
 * frosted obsidian glass (`glassSurface` + bottom hairline) once scrolled past the hero.
 */
@Composable
fun SolsticeTopGlassBar(
    destinations: List<SolsticeNavDestination>,
    selectedDestinationId: String,
    onSelectDestination: (SolsticeNavDestination) -> Unit,
    onSearchClick: () -> Unit,
    onProfileClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    isScrolled: Boolean = false,
    userAvatarUrl: String? = null,
    userName: String? = null,
    clockText: String? = null,
    activeTabFocusRequester: FocusRequester = remember { FocusRequester() },
    downFocusRequester: FocusRequester? = null,
    onRequestFocusDown: (() -> Boolean)? = null,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current

    val barBackground by animateColorAsState(
        targetValue = if (isScrolled) colorScheme.background else Color.Transparent,
        animationSpec = tween(if (reducedMotion) 0 else 160),
        label = "TopBarBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (isScrolled) extended.glassBorder else Color.Transparent,
        animationSpec = tween(if (reducedMotion) 0 else 160),
        label = "TopBarBorder",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isScrolled) {
                    Modifier.background(barBackground)
                } else {
                    Modifier.background(
                        Brush.verticalGradient(
                            0.0f to Color(0xCC0A0B0F),
                            0.65f to Color(0x660A0B0F),
                            1.0f to Color.Transparent,
                        ),
                    )
                },
            )
            .then(
                if (!layoutInfo.isTv) {
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (layoutInfo.isTv) 66.dp else 58.dp)
                .padding(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = 8.dp,
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (
                        onRequestFocusDown != null &&
                        keyEvent.type == KeyEventType.KeyDown &&
                        (
                            keyEvent.key == Key.DirectionDown ||
                                keyEvent.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_DPAD_DOWN
                            )
                    ) {
                        onRequestFocusDown()
                    } else {
                        false
                    }
                }
                .focusProperties {
                    if (downFocusRequester != null) {
                        down = downFocusRequester
                    }
                }
                .solsticeFocusGroup(fallback = activeTabFocusRequester),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 10.dp else 8.dp),
        ) {
            SolsticeBrandMark(
                showWordmark = !layoutInfo.isCompactPhone,
                iconSize = if (layoutInfo.isTv) 28.dp else 26.dp,
                wordmarkSizeSp = if (layoutInfo.isTv) 21f else 20f,
            )

            if (!layoutInfo.isCompactPhone && destinations.isNotEmpty()) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(
                        space = if (layoutInfo.isTv) 4.dp else 3.dp,
                        alignment = Alignment.CenterHorizontally,
                    ),
                ) {
                    destinations.forEach { destination ->
                        val isSelected = destination.id == selectedDestinationId
                        TopGlassNavPill(
                            destination = destination,
                            selected = isSelected,
                            isScrolled = isScrolled,
                            onClick = { onSelectDestination(destination) },
                            modifier = if (isSelected) {
                                Modifier.focusRequester(activeTabFocusRequester)
                            } else {
                                Modifier
                            },
                        )
                    }
                }
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 6.dp else 8.dp),
            ) {
                if (!clockText.isNullOrBlank() && layoutInfo.isTv) {
                    Text(
                        text = clockText,
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(end = 2.dp),
                    )
                }

                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search",
                    onClick = onSearchClick,
                    size = if (layoutInfo.isTv) 38.dp else 44.dp,
                )

                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    onClick = onSettingsClick,
                    size = if (layoutInfo.isTv) 38.dp else 44.dp,
                )

                UserAvatarPillButton(
                    avatarUrl = userAvatarUrl,
                    userName = userName,
                    onClick = onProfileClick,
                    size = if (layoutInfo.isTv) 38.dp else 44.dp,
                )
            }
        }

        if (borderColor.alpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(borderColor),
            )
        }
    }
}

@Composable
private fun TopGlassNavPill(
    destination: SolsticeNavDestination,
    selected: Boolean,
    isScrolled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(24.dp)

    val containerColor = when {
        isFocused -> extended.glassFillFocused
        selected && isScrolled -> colorScheme.surfaceContainerHigh
        selected -> extended.glassFill
        else -> Color.Transparent
    }

    val textColor = when {
        isFocused || selected -> colorScheme.onBackground
        else -> colorScheme.onBackground.copy(alpha = 0.74f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = 40.dp)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = SolsticeMotion.TvButtonFocusScale,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Tab,
                interactionSource = interactionSource,
            )
            .clip(shape)
            .background(containerColor, shape)
            .then(
                if (selected && !isFocused) {
                    Modifier.border(1.dp, extended.glassBorder, shape)
                } else {
                    Modifier
                },
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (selected) {
            val dotColor = colorScheme.primary
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .drawBehind {
                        drawCircle(
                            color = dotColor.copy(alpha = 0.45f),
                            radius = size.minDimension * 1.35f,
                        )
                    }
                    .background(dotColor, CircleShape),
            )
        } else if (destination.isLiveIndicator) {
            PulsingLiveDot(dotSize = 5.dp)
        }

        Text(
            text = destination.label,
            style = SolsticeTheme.typography.titleSmall,
            color = textColor,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun UserAvatarPillButton(
    avatarUrl: String?,
    userName: String?,
    onClick: () -> Unit,
    size: Dp,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val shape = CircleShape

    Box(
        modifier = Modifier
            .size(size)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.08f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
            )
            .clip(shape)
            .background(colorScheme.primaryContainer.copy(alpha = 0.85f), shape)
            .border(1.dp, extended.glassBorder, shape)
            .semantics {
                contentDescription = userName?.let { "Profile: $it" } ?: "Switch profile"
            },
        contentAlignment = Alignment.Center,
    ) {
        // Always render initial / person icon beneath AsyncImage so avatar is never a blank circle
        if (!userName.isNullOrBlank()) {
            Text(
                text = userName.trim().take(1).uppercase(),
                style = SolsticeTheme.typography.labelLarge,
                color = colorScheme.onPrimaryContainer,
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Person,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }

        if (!avatarUrl.isNullOrBlank()) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
            )
        }
    }
}

/**
 * Collapsible Side Navigation Rail (Wholphin / Plex-style optional TV drawer & Tablet rail).
 * Smoothly expands when any rail item receives D-pad focus on TV or when [expanded] is true.
 */
@Composable
fun SolsticeCollapsibleSideRail(
    destinations: List<SolsticeNavDestination>,
    selectedDestinationId: String,
    onSelectDestination: (SolsticeNavDestination) -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = false,
    footerContent: (@Composable () -> Unit)? = null,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val railWidth by animateDpAsState(
        targetValue = if (expanded) 224.dp else 76.dp,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else SolsticeMotion.FocusDurationMs,
            easing = SolsticeMotion.OutEasing,
        ),
        label = "SolsticeSideRailWidth",
    )

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(extended.glassSurface)
            .then(
                if (!layoutInfo.isTv) {
                    Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start),
                    )
                } else {
                    Modifier
                },
            )
            .drawBehind {
                drawLine(
                    color = extended.glassBorder,
                    start = Offset(size.width - 1.dp.toPx(), 0f),
                    end = Offset(size.width - 1.dp.toPx(), size.height),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .padding(vertical = 24.dp, horizontal = 12.dp)
            .solsticeFocusGroup(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            SolsticeBrandMark(
                showWordmark = expanded,
                iconSize = 32.dp,
                wordmarkSizeSp = 22f,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        destinations.forEach { destination ->
            val isSelected = destination.id == selectedDestinationId
            val shape = RoundedCornerShape(14.dp)
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()

            val bgColor = when {
                isFocused -> colorScheme.primary
                isSelected -> colorScheme.primaryContainer
                else -> Color.Transparent
            }
            val fgColor = when {
                isFocused -> colorScheme.onPrimary
                isSelected -> colorScheme.onPrimaryContainer
                else -> colorScheme.onSurfaceVariant
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .solsticeTvFocusable(
                        shape = shape,
                        onClick = { onSelectDestination(destination) },
                        focusedScale = 1.03f,
                        ringWidth = 2.dp,
                        ringGap = 1.5.dp,
                        showGlowHalo = false,
                        role = Role.Tab,
                        interactionSource = interactionSource,
                    )
                    .clip(shape)
                    .background(bgColor, shape)
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = destination.label,
                    tint = fgColor,
                    modifier = Modifier.size(22.dp),
                )
                AnimatedVisibility(
                    visible = expanded,
                    enter = fadeIn(tween(150)) + expandHorizontally(),
                    exit = fadeOut(tween(100)) + shrinkHorizontally(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = destination.label,
                            style = SolsticeTheme.typography.titleSmall,
                            color = fgColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (destination.isLiveIndicator) {
                            PulsingLiveDot(dotSize = 5.dp)
                        }
                    }
                }
            }
        }

        if (footerContent != null) {
            Spacer(modifier = Modifier.weight(1f))
            footerContent()
        }
    }
}

/**
 * Fixed translucent frosted dock anchored at the bottom of Android Phone portrait screens,
 * echoing `afterlight.stream`'s `#mobileNav` with safe-area insets and >= 48dp touch targets.
 */
@Composable
fun SolsticeMobileBottomBar(
    destinations: List<SolsticeNavDestination>,
    selectedDestinationId: String,
    onSelectDestination: (SolsticeNavDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(extended.glassSurface)
            .windowInsetsPadding(
                WindowInsets.navigationBars,
            ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(extended.glassBorder),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            destinations.forEach { destination ->
                val isSelected = destination.id == selectedDestinationId
                val tint by animateColorAsState(
                    targetValue = if (isSelected) colorScheme.primary else colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "MobileNavTint",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            role = Role.Tab,
                            onClick = { onSelectDestination(destination) },
                        )
                        .semantics { selected = isSelected }
                        .padding(vertical = 6.dp, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        if (destination.isLiveIndicator) {
                            PulsingLiveDot(
                                dotSize = 4.dp,
                                modifier = Modifier.padding(start = 14.dp),
                            )
                        }
                    }
                    Text(
                        text = destination.label,
                        style = SolsticeTheme.typography.labelMedium.copy(fontSize = 11.sp),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
