package app.solstice.jellyfin.core.designsystem.motion

import android.view.KeyEvent as AndroidKeyEvent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme

/**
 * Afterlight-derived motion constants and curves.
 */
object SolsticeMotion {
    /** Snappy deceleration curve (`--out: cubic-bezier(0.05, 0.7, 0.1, 1)`). */
    val OutEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Smooth standard easing (`--ease: cubic-bezier(0.2, 0, 0, 1)`). */
    val StandardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Morphing playback control curve (`cubic-bezier(0.4, 0, 0.2, 1)`). */
    val MorphEasing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)

    const val FocusDurationMs = 220
    const val PressDurationMs = 100
    const val ScrimDurationMs = 280
    const val MorphDurationMs = 420
    const val AmbientFadeMs = 650
    const val HeroAutoAdvanceMs = 14_000L

    const val TvCardFocusScale = 1.06f
    const val TvButtonFocusScale = 1.04f
    const val PressScale = 0.975f
}

val LocalReducedMotion = compositionLocalOf { false }

/**
 * Unmistakable 10-foot TV focus + crisp mobile press modifier.
 *
 * When focused on TV (or via keyboard navigation):
 * - Scales smoothly by [focusedScale] (default `1.06f`) with `zIndex(10f)` so neighbors never clip it
 * - Renders a dual-layer luminous ring: `2.dp` dark obsidian separation gap + `2.5.dp` `focusRing`
 *   outer stroke + soft radial ambient halo so focus is instantly readable from 3 meters away
 * - Handles `KEYCODE_MENU` and long-press `DPAD_CENTER` / touch long-press to trigger [onLongClick]
 *   (opening the Quick Context Sheet with zero focus traps).
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.solsticeTvFocusable(
    shape: Shape,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onFocusChanged: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
    focusedScale: Float = SolsticeMotion.TvCardFocusScale,
    ringWidth: Dp = 2.5.dp,
    ringGap: Dp = 2.dp,
    ringColor: Color? = null,
    showGlowHalo: Boolean = true,
    role: Role? = null,
    interactionSource: MutableInteractionSource? = null,
): Modifier = composed {
    val resolvedInteraction = interactionSource ?: remember { MutableInteractionSource() }
    val isFocused by resolvedInteraction.collectIsFocusedAsState()
    val isPressed by resolvedInteraction.collectIsPressedAsState()
    val reducedMotion = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current

    val activeRingColor = ringColor ?: SolsticeTheme.extended.focusRing
    val gapColor = SolsticeTheme.colorScheme.background

    val targetScale = when {
        !enabled -> 1f
        isPressed -> SolsticeMotion.PressScale
        isFocused -> focusedScale
        else -> 1f
    }

    val animatedScale by animateFloatAsState(
        targetValue = if (reducedMotion) 1f else targetScale,
        animationSpec = tween(
            durationMillis = if (isPressed) SolsticeMotion.PressDurationMs else SolsticeMotion.FocusDurationMs,
            easing = SolsticeMotion.OutEasing,
        ),
        label = "SolsticeFocusScale",
    )

    val animatedRingAlpha by animateFloatAsState(
        targetValue = if (isFocused && enabled) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 160,
            easing = SolsticeMotion.StandardEasing,
        ),
        label = "SolsticeFocusRingAlpha",
    )

    val animatedHaloColor by animateColorAsState(
        targetValue = if (isFocused && enabled && showGlowHalo) {
            activeRingColor.copy(alpha = 0.36f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else SolsticeMotion.FocusDurationMs,
            easing = SolsticeMotion.StandardEasing,
        ),
        label = "SolsticeFocusHaloColor",
    )

    this
        .zIndex(if (isFocused) 10f else 0f)
        .graphicsLayer {
            scaleX = animatedScale
            scaleY = animatedScale
        }
        .drawBehind {
            if (showGlowHalo && animatedHaloColor.alpha > 0.005f) {
                val expand = 18.dp.toPx()
                val radius = (maxOf(size.width, size.height) * 0.65f) + expand
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(animatedHaloColor, Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = radius.coerceAtLeast(1f),
                    ),
                    topLeft = Offset(-expand, -expand),
                    size = Size(size.width + expand * 2f, size.height + expand * 2f),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                )
            }
        }
        .drawWithContent {
            drawContent()
            if (animatedRingAlpha > 0.01f) {
                val gapPx = ringGap.toPx()
                val ringPx = ringWidth.toPx()
                val outline = shape.createOutline(size, layoutDirection, this)
                // Dark separation stroke so ring pops cleanly even against bright yellow/white posters
                drawOutline(
                    outline = outline,
                    color = gapColor.copy(alpha = animatedRingAlpha * 0.92f),
                    style = Stroke(width = ringPx + gapPx * 1.6f),
                )
                // Crisp outer luminous accent ring
                drawOutline(
                    outline = outline,
                    color = activeRingColor.copy(alpha = animatedRingAlpha),
                    style = Stroke(width = ringPx),
                )
            }
        }
        .onPreviewKeyEvent { keyEvent ->
            if (
                onLongClick != null &&
                enabled &&
                keyEvent.type == KeyEventType.KeyUp &&
                keyEvent.nativeKeyEvent.keyCode == AndroidKeyEvent.KEYCODE_MENU
            ) {
                onLongClick()
                true
            } else {
                false
            }
        }
        .onFocusChanged { state ->
            onFocusChanged?.invoke(state.isFocused)
        }
        .combinedClickable(
            interactionSource = resolvedInteraction,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick,
            onLongClick = onLongClick?.let { callback ->
                {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    callback()
                }
            },
        )
}

/**
 * Combines [focusGroup] and [focusRestorer] so navigating out of a horizontal shelf,
 * top bar, or filter strip and returning always restores the exact last-focused child.
 */
fun Modifier.solsticeFocusGroup(
    fallback: FocusRequester = FocusRequester.Default,
): Modifier = this
    .focusGroup()
    .focusRestorer(fallback)

/**
 * Android TV pivot scrolling spec anchoring the focused row or card cleanly at
 * [parentFraction] (`0.32f` default — 32% from the top/start edge) so living-room users
 * always maintain context of both the focused shelf and the upcoming shelf below.
 */
@OptIn(ExperimentalFoundationApi::class)
class SolsticePivotBringIntoViewSpec(
    private val parentFraction: Float = 0.32f,
    private val childFraction: Float = 0f,
    private val shouldPinToTop: (offset: Float, size: Float, containerSize: Float) -> Boolean = { _, _, _ -> false },
    private val pinnedScrollDistance: () -> Float = { 0f },
) : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        if (shouldPinToTop(offset, size, containerSize)) {
            return pinnedScrollDistance()
        }
        val leadingEdgeOfItemRequestingFocus = offset
        val trailingEdgeOfItemRequestingFocus = offset + size
        val sizeOfItemRequestingFocus = kotlin.math.abs(
            trailingEdgeOfItemRequestingFocus - leadingEdgeOfItemRequestingFocus,
        )
        val childSmallerThanParent = sizeOfItemRequestingFocus <= containerSize
        val initialTargetForLeadingEdge =
            parentFraction * containerSize - (childFraction * sizeOfItemRequestingFocus)
        val spaceAvailableToShowItem = containerSize - initialTargetForLeadingEdge

        val targetForLeadingEdge =
            if (childSmallerThanParent && spaceAvailableToShowItem < sizeOfItemRequestingFocus) {
                containerSize - sizeOfItemRequestingFocus
            } else {
                initialTargetForLeadingEdge
            }

        return leadingEdgeOfItemRequestingFocus - targetForLeadingEdge
    }
}

/**
 * Provides [SolsticePivotBringIntoViewSpec] to nested `LazyColumn` / `LazyRow` lists on TV.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ProvideSolsticePivotScroll(
    parentFraction: Float = 0.32f,
    shouldPinToTop: (offset: Float, size: Float, containerSize: Float) -> Boolean = { _, _, _ -> false },
    pinnedScrollDistance: () -> Float = { 0f },
    content: @Composable () -> Unit,
) {
    val spec = remember(parentFraction, shouldPinToTop, pinnedScrollDistance) {
        SolsticePivotBringIntoViewSpec(
            parentFraction = parentFraction,
            shouldPinToTop = shouldPinToTop,
            pinnedScrollDistance = pinnedScrollDistance,
        )
    }
    CompositionLocalProvider(
        androidx.compose.foundation.gestures.LocalBringIntoViewSpec provides spec,
        content = content,
    )
}
