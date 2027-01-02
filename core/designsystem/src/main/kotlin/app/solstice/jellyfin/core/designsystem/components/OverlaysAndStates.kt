package app.solstice.jellyfin.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.motion.LocalReducedMotion
import app.solstice.jellyfin.core.designsystem.motion.SolsticeMotion
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme

/**
 * Editorial section header echoing `afterlight.stream` (`The collection.` + count + live/action chip).
 */
@Composable
fun SolsticeSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    countText: String? = null,
    accentPeriod: Boolean = false,
    liveBadgeText: String? = null,
    onLiveBadgeClick: (() -> Unit)? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = if (accentPeriod) {
                    buildAnnotatedString {
                        append(title)
                        withStyle(SpanStyle(color = colorScheme.primary)) { append(".") }
                    }
                } else {
                    buildAnnotatedString { append(title) }
                },
                style = SolsticeTheme.typography.headlineMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            if (!countText.isNullOrBlank()) {
                Text(
                    text = countText,
                    style = SolsticeTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 2.dp),
                )
            }

            if (!liveBadgeText.isNullOrBlank()) {
                val pillShape = RoundedCornerShape(20.dp)
                Row(
                    modifier = Modifier
                        .then(
                            if (onLiveBadgeClick != null) {
                                Modifier.solsticeTvFocusable(
                                    shape = pillShape,
                                    onClick = onLiveBadgeClick,
                                    focusedScale = 1.05f,
                                    ringWidth = 2.dp,
                                    ringGap = 1.dp,
                                    showGlowHalo = false,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .clip(pillShape)
                        .background(colorScheme.surfaceContainer, pillShape)
                        .border(1.dp, extended.glassBorder, pillShape)
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PulsingLiveDot(dotSize = 6.dp)
                    Text(
                        text = liveBadgeText,
                        style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = colorScheme.onSurface,
                    )
                }
            }
        }

        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            val pillShape = RoundedCornerShape(20.dp)
            Row(
                modifier = Modifier
                    .solsticeTvFocusable(
                        shape = pillShape,
                        onClick = onActionClick,
                        focusedScale = 1.04f,
                        ringWidth = 2.dp,
                        ringGap = 1.dp,
                        showGlowHalo = false,
                        role = Role.Button,
                    )
                    .clip(pillShape)
                    .background(colorScheme.surfaceContainer, pillShape)
                    .border(1.dp, extended.glassBorder, pillShape)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = actionLabel,
                    style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onSurface,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Crisp glass pill for technical media metadata (`4K`, `DV`, `HDR10+`, `Atmos`, `Direct Play`).
 */
@Composable
fun SolsticeTechBadge(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
) {
    val extended = SolsticeTheme.extended
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(7.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                if (accentColor != null) accentColor.copy(alpha = 0.16f) else extended.glassFill,
                shape,
            )
            .border(
                width = 1.dp,
                color = accentColor?.copy(alpha = 0.45f) ?: extended.glassBorder,
                shape = shape,
            )
            .padding(horizontal = 7.dp, vertical = 3.dp),
    ) {
        Text(
            text = text,
            style = SolsticeTheme.typography.labelMedium.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
            color = accentColor ?: colorScheme.onBackground,
            maxLines = 1,
        )
    }
}

@Immutable
data class SolsticeContextAction(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val subtitle: String? = null,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * Adaptive Quick Context Sheet triggered by long-press `DPAD_CENTER` / `KEYCODE_MENU` on TV
 * or long-press / overflow tap on Phone.
 *
 * - **TV:** Focus-trapped frosted obsidian dialog with deterministic initial focus on the first action
 *   and clean `Back` dismissal.
 * - **Phone / Tablet:** Native Material 3 [ModalBottomSheet] with drag handle and >= 52dp rows.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SolsticeContextSheet(
    visible: Boolean,
    title: String,
    actions: List<SolsticeContextAction>,
    onDismiss: () -> Unit,
    subtitle: String? = null,
) {
    if (!visible) return

    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    if (layoutInfo.isTv) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            val firstFocus = remember { FocusRequester() }
            LaunchedEffect(Unit) {
                runCatching { firstFocus.requestFocus() }
            }

            Column(
                modifier = Modifier
                    .widthIn(min = 340.dp, max = 440.dp)
                    .clip(RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                    .background(colorScheme.surface)
                    .border(1.dp, extended.glassBorder, RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                    .padding(24.dp)
                    .solsticeFocusGroup(fallback = firstFocus),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = title,
                    style = SolsticeTheme.typography.titleLarge,
                    color = colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                actions.forEachIndexed { index, action ->
                    ContextActionRow(
                        action = action,
                        onInvoke = {
                            onDismiss()
                            action.onClick()
                        },
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
            }
        }
    } else {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            containerColor = colorScheme.surface,
            contentColor = colorScheme.onSurface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(start = 18.dp, end = 18.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = title,
                    style = SolsticeTheme.typography.titleLarge,
                    color = colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                actions.forEach { action ->
                    ContextActionRow(
                        action = action,
                        onInvoke = {
                            onDismiss()
                            action.onClick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextActionRow(
    action: SolsticeContextAction,
    onInvoke: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bgColor = when {
        isFocused && action.isDestructive -> colorScheme.error
        isFocused -> colorScheme.primary
        else -> colorScheme.surfaceContainerLow
    }
    val fgColor = when {
        isFocused && action.isDestructive -> colorScheme.onError
        isFocused -> colorScheme.onPrimary
        action.isDestructive -> colorScheme.error
        else -> colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 52.dp)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onInvoke,
                focusedScale = 1.02f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .clip(shape)
            .background(bgColor, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Icon(
            imageVector = action.icon,
            contentDescription = null,
            tint = fgColor,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = action.label,
                style = SolsticeTheme.typography.titleMedium,
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!action.subtitle.isNullOrBlank()) {
                Text(
                    text = action.subtitle,
                    style = SolsticeTheme.typography.labelMedium,
                    color = fgColor.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Smooth obsidian-glass shimmer placeholder honoring [LocalReducedMotion].
 */
@Composable
fun SolsticeShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(SolsticeTheme.spacing.posterRadius),
) {
    val colorScheme = SolsticeTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val base = colorScheme.surfaceContainerLow
    val highlight = colorScheme.surfaceContainerHigh

    val offset = if (reducedMotion) {
        0.5f
    } else {
        val transition = rememberInfiniteTransition(label = "SolsticeShimmer")
        transition.animateFloat(
            initialValue = -0.5f,
            targetValue = 1.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = SolsticeMotion.StandardEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "SolsticeShimmerOffset",
        ).value
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(offset * 400f - 200f, 0f),
                    end = Offset(offset * 400f + 200f, 240f),
                ),
                shape = shape,
            ),
    )
}

/**
 * Ready-to-use horizontal skeleton row matching [SolsticePosterCard] proportions.
 */
@Composable
fun SolsticePosterRowSkeleton(
    modifier: Modifier = Modifier,
    itemCount: Int = 6,
    cardWidth: Dp = if (LocalAdaptiveLayoutInfo.current.isTv) 144.dp else 124.dp,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SolsticeShimmerBox(
            modifier = Modifier
                .padding(horizontal = layoutInfo.horizontalSafePadding)
                .width(180.dp)
                .height(24.dp),
            shape = RoundedCornerShape(8.dp),
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
            horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
        ) {
            items(itemCount) {
                Column(modifier = Modifier.width(cardWidth)) {
                    SolsticeShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(2f / 3f),
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SolsticeShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(14.dp),
                        shape = RoundedCornerShape(6.dp),
                    )
                }
            }
        }
    }
}

/**
 * Inviting empty-state card with clear optional CTA.
 */
@Composable
fun SolsticeEmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(colorScheme.surfaceContainer)
                .border(1.dp, extended.glassBorder, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(30.dp),
            )
        }
        Text(
            text = title,
            style = SolsticeTheme.typography.titleLarge,
            color = colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = SolsticeTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 420.dp),
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(4.dp))
            SolsticePrimaryPillButton(
                text = actionLabel,
                onClick = onActionClick,
            )
        }
    }
}

/**
 * High-contrast accessible error banner with optional Retry pill button.
 */
@Composable
fun SolsticeErrorBanner(
    message: String,
    modifier: Modifier = Modifier,
    title: String = "Something went wrong",
    onRetry: (() -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.errorContainer, shape)
            .border(1.dp, colorScheme.error.copy(alpha = 0.45f), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = colorScheme.error,
            modifier = Modifier.size(24.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleSmall,
                color = colorScheme.onErrorContainer,
            )
            Text(
                text = message,
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onErrorContainer.copy(alpha = 0.85f),
            )
        }
        if (onRetry != null) {
            SolsticeGlassPillButton(
                text = "Retry",
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                height = 40.dp,
            )
        }
    }
}
