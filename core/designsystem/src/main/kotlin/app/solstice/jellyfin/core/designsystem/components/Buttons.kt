package app.solstice.jellyfin.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme

/**
 * Signature Afterlight primary pill CTA (`#D4FF52` / active preset primary with deep ink,
 * crisp 1dp inner top highlight sheen, >= 48dp touch target, and radiant TV focus halo).
 */
@Composable
fun SolsticePrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = if (LocalAdaptiveLayoutInfo.current.isTv) 46.dp else 48.dp,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(SolsticeTheme.spacing.pillRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        !enabled -> colorScheme.primary.copy(alpha = 0.35f)
        isFocused -> colorScheme.primary
        else -> colorScheme.primary.copy(alpha = 0.94f)
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 96.dp, minHeight = height)
            .height(height)
            .clip(shape)
            .background(bg, shape)
            .drawBehind {
                // Subtle top inner light sheen (`inset 0 1px #fff5`)
                drawLine(
                    color = Color.White.copy(alpha = 0.34f),
                    start = Offset(size.height * 0.45f, 1.dp.toPx()),
                    end = Offset(size.width - size.height * 0.45f, 1.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                enabled = enabled,
                focusedScale = SolsticeMotion.TvButtonFocusScale,
                ringWidth = 2.5.dp,
                ringGap = 2.dp,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.onPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(
            text = text,
            style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = colorScheme.onPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Translucent frosted glass secondary pill button (`#FFFFFF1A` fill + `1dp` `#FFFFFF24` border)
 * engineered for Hero action rows, Detail headers, and Player drawers.
 */
@Composable
fun SolsticeGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    active: Boolean = false,
    height: Dp = if (LocalAdaptiveLayoutInfo.current.isTv) 46.dp else 48.dp,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(SolsticeTheme.spacing.pillRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> extended.glassFill.copy(alpha = 0.05f)
            active && isFocused -> colorScheme.primary
            isFocused -> extended.glassFillFocused
            active -> colorScheme.primaryContainer
            else -> extended.glassFill
        },
        animationSpec = tween(160),
        label = "GlassPillBg",
    )

    val fg = when {
        active && isFocused -> colorScheme.onPrimary
        active -> colorScheme.onPrimaryContainer
        else -> colorScheme.onBackground
    }

    Row(
        modifier = modifier
            .defaultMinSize(minWidth = 80.dp, minHeight = height)
            .height(height)
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                enabled = enabled,
                focusedScale = SolsticeMotion.TvButtonFocusScale,
                ringWidth = 2.5.dp,
                ringGap = 2.dp,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(19.dp),
            )
        }
        Text(
            text = text,
            style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Circular frosted glass icon button (`>= 48.dp` on Phone, `42-48.dp` on TV) with active/saved accent tint.
 */
@Composable
fun SolsticeCircularGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = if (LocalAdaptiveLayoutInfo.current.isTv) 46.dp else 48.dp,
    active: Boolean = false,
    enabled: Boolean = true,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        !enabled -> extended.glassFill.copy(alpha = 0.05f)
        isFocused -> extended.glassFillFocused
        active -> colorScheme.primaryContainer
        else -> extended.glassFill
    }
    val tint = when {
        active -> colorScheme.primary
        else -> colorScheme.onBackground
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(1.dp, extended.glassBorder, CircleShape)
            .solsticeTvFocusable(
                shape = CircleShape,
                onClick = onClick,
                enabled = enabled,
                focusedScale = 1.08f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(size * 0.45f),
        )
    }
}

/**
 * Bespoke animated Play <-> Pause morphing button faithfully inspired by `afterlight.stream`'s
 * `.sl-playback` control: two adjoining polygon halves seamlessly open from a crisp Play triangle
 * into two Pause bars over 420ms.
 */
@Composable
fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    contentColor: Color = SolsticeTheme.colorScheme.onBackground,
    containerColor: Color = SolsticeTheme.extended.badgeFrostedDark,
) {
    val reducedMotion = LocalReducedMotion.current
    val extended = SolsticeTheme.extended
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val morph by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else SolsticeMotion.MorphDurationMs,
            easing = SolsticeMotion.MorphEasing,
        ),
        label = "PlayPauseMorph",
    )

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                if (isFocused) extended.glassFillFocused else containerColor,
                CircleShape,
            )
            .border(1.dp, extended.glassBorder, CircleShape)
            .solsticeTvFocusable(
                shape = CircleShape,
                onClick = onToggle,
                focusedScale = 1.1f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .semantics {
                contentDescription = if (isPlaying) "Pause" else "Play"
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.56f)) {
            val w = this.size.width
            val h = this.size.height

            fun lerp(a: Float, b: Float) = a + (b - a) * morph

            // Left polygon: left half of play triangle -> left pause bar
            val leftPath = Path().apply {
                moveTo(w * lerp(0.2917f, 0.2500f), h * 0.2083f)
                lineTo(w * lerp(0.4600f, 0.4167f), h * lerp(0.3155f, 0.2083f))
                lineTo(w * lerp(0.4600f, 0.4167f), h * lerp(0.6845f, 0.7917f))
                lineTo(w * lerp(0.2917f, 0.2500f), h * 0.7917f)
                close()
            }

            // Right polygon: tip half of play triangle -> right pause bar
            val rightPath = Path().apply {
                moveTo(w * lerp(0.4583f, 0.5833f), h * lerp(0.3144f, 0.2083f))
                lineTo(w * 0.7500f, h * lerp(0.5000f, 0.2083f))
                lineTo(w * 0.7500f, h * lerp(0.5000f, 0.7917f))
                lineTo(w * lerp(0.4583f, 0.5833f), h * lerp(0.6856f, 0.7917f))
                close()
            }

            drawPath(leftPath, color = contentColor)
            drawPath(rightPath, color = contentColor)
        }
    }
}

/**
 * Rounded catalog filter/sort pill (`afterlight.stream` `.toolbar .pills button`).
 * Flips cleanly to vivid `primary` fill + dark `onPrimary` ink when [selected] is true.
 */
@Composable
fun SolsticeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(22.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bgColor = when {
        selected -> colorScheme.primary
        isFocused -> colorScheme.surfaceContainerHighest
        else -> colorScheme.surfaceContainer
    }
    val contentColor = when {
        selected -> colorScheme.onPrimary
        isFocused -> colorScheme.onBackground
        else -> colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .defaultMinSize(minHeight = if (LocalAdaptiveLayoutInfo.current.isTv) 38.dp else 40.dp)
            .clip(shape)
            .background(bgColor, shape)
            .border(
                width = 1.dp,
                color = if (selected) colorScheme.primary else extended.glassBorder,
                shape = shape,
            )
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                focusedScale = 1.04f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Checkbox,
                interactionSource = interactionSource,
            )
            .semantics { this.selected = selected }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = label,
            style = SolsticeTheme.typography.titleSmall.copy(
                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            ),
            color = contentColor,
            maxLines = 1,
        )
        if (trailingIcon != null) {
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.8f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
