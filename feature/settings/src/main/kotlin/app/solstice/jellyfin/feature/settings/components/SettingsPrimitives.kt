package app.solstice.jellyfin.feature.settings.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.feature.settings.SettingsBanner

/**
 * Elevated frosted obsidian card grouping related settings with an Afterlight eyebrow header.
 */
@Composable
fun SettingsGroupCard(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    accentColor: Color = SolsticeTheme.colorScheme.primary,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!eyebrow.isNullOrBlank()) {
                ProjectorBeamEyebrow(text = eyebrow, accentColor = accentColor)
                Spacer(modifier = Modifier.height(2.dp))
            }
            Text(
                text = title,
                style = SolsticeTheme.typography.titleLarge,
                color = colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.65f))
        content()
    }
}

/**
 * TV + Phone focus-safe boolean preference toggle row.
 */
@Composable
fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg by animateColorAsState(
        targetValue = when {
            !enabled -> colorScheme.surfaceContainer.copy(alpha = 0.4f)
            isFocused -> colorScheme.surfaceContainerHigh
            else -> colorScheme.surfaceContainer.copy(alpha = 0.72f)
        },
        animationSpec = tween(150),
        label = "SettingsToggleBg",
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(shape)
            .background(bg, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = { onCheckedChange(!checked) },
                enabled = enabled,
                focusedScale = 1.015f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Switch,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (checked && enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.92f else 0.55f),
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = null, // Handled by row click so D-pad never splits focus inside switch
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = colorScheme.onPrimary,
                checkedTrackColor = colorScheme.primary,
                uncheckedThumbColor = colorScheme.onSurfaceVariant,
                uncheckedTrackColor = colorScheme.surfaceContainerHighest,
                uncheckedBorderColor = colorScheme.outline,
            ),
        )
    }
}

/**
 * TV + Phone single-choice setting presenting crisp Afterlight pill chips in a focus-grouped flow.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingsChoiceChipsRow(
    title: String,
    options: List<T>,
    selectedOption: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainer.copy(alpha = 0.62f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selectedOption
                SolsticeFilterChip(
                    label = optionLabel(option),
                    selected = isSelected,
                    leadingIcon = if (isSelected) Icons.Rounded.Check else null,
                    onClick = { if (enabled) onSelect(option) },
                )
            }
        }
    }
}

/**
 * Multi-choice pill chip configurator (e.g. Granular Card Badges, Screensaver Media Types).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> SettingsMultiChoiceChipsRow(
    title: String,
    options: List<T>,
    selectedOptions: Set<T>,
    optionLabel: (T) -> String,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainer.copy(alpha = 0.62f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            options.forEach { option ->
                val isSelected = option in selectedOptions
                SolsticeFilterChip(
                    label = optionLabel(option),
                    selected = isSelected,
                    leadingIcon = if (isSelected) Icons.Rounded.Check else null,
                    onClick = { onToggle(option) },
                )
            }
        }
    }
}

/**
 * Zero-focus-trap discrete stepper + visual progress bar for numeric/range settings on TV and Phone.
 */
@Composable
fun SettingsStepperRow(
    title: String,
    valueLabel: String,
    progressFraction: Float,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainer.copy(alpha = 0.62f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = SolsticeTheme.typography.titleMedium,
                    color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                modifier = Modifier.solsticeFocusGroup(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Remove,
                    contentDescription = "Decrease $title",
                    onClick = onDecrease,
                    enabled = enabled && canDecrease,
                    size = 40.dp,
                )
                Box(
                    modifier = Modifier
                        .widthIn(min = 78.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colorScheme.surfaceContainerHighest)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = valueLabel,
                        style = SolsticeTheme.typography.labelLarge,
                        color = colorScheme.primary,
                        maxLines = 1,
                    )
                }
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Add,
                    contentDescription = "Increase $title",
                    onClick = onIncrease,
                    enabled = enabled && canIncrease,
                    size = 40.dp,
                )
            }
        }

        // Visual progress bar mirroring the discrete step value
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colorScheme.surfaceContainerHighest),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
                    .height(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (enabled) colorScheme.primary else colorScheme.outline),
            )
        }
    }
}

/**
 * Clickable navigation or trigger preference row with icon, trailing badge, and chevron.
 */
@Composable
fun SettingsActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    trailingBadge: String? = null,
    isDestructive: Boolean = false,
    enabled: Boolean = true,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val bg = when {
        !enabled -> colorScheme.surfaceContainer.copy(alpha = 0.4f)
        isFocused && isDestructive -> colorScheme.errorContainer
        isFocused -> colorScheme.surfaceContainerHigh
        else -> colorScheme.surfaceContainer.copy(alpha = 0.72f)
    }
    val titleColor = when {
        !enabled -> colorScheme.onSurfaceVariant
        isDestructive -> colorScheme.error
        isFocused -> colorScheme.primary
        else -> colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(shape)
            .background(bg, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                enabled = enabled,
                focusedScale = 1.015f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Button,
                interactionSource = interactionSource,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isDestructive) colorScheme.error else colorScheme.primary,
                modifier = Modifier.size(21.dp),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = SolsticeTheme.typography.titleMedium,
                color = titleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (!trailingBadge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(colorScheme.surfaceContainerHighest)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = trailingBadge,
                    style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.primary,
                    maxLines = 1,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

/**
 * Dismissible status banner for Settings confirmations and errors.
 */
@Composable
fun SettingsBannerBar(
    banner: SettingsBanner,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)
    val bg = if (banner.isError) colorScheme.errorContainer else colorScheme.primaryContainer
    val borderColor = if (banner.isError) colorScheme.error.copy(alpha = 0.55f) else extended.success.copy(alpha = 0.55f)
    val fg = if (banner.isError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = if (banner.isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = if (banner.isError) colorScheme.error else extended.success,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = banner.message,
            style = SolsticeTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.weight(1f),
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.Close,
            contentDescription = "Dismiss notification",
            onClick = onDismiss,
            size = 34.dp,
        )
    }
}

/**
 * Styled Obsidian TextField shared across Quick Connect, PIN, Seerr, Update URL, and mpv.conf.
 */
@Composable
fun SolsticeTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 8,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    val colorScheme = SolsticeTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = SolsticeTheme.typography.labelMedium) },
        placeholder = if (placeholder.isNotBlank()) {
            { Text(placeholder, color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f)) }
        } else {
            null
        },
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        visualTransformation = if (isPassword) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colorScheme.primary,
            unfocusedBorderColor = colorScheme.outline,
            focusedLabelColor = colorScheme.primary,
            unfocusedLabelColor = colorScheme.onSurfaceVariant,
            focusedTextColor = colorScheme.onBackground,
            unfocusedTextColor = colorScheme.onSurface,
            cursorColor = colorScheme.primary,
            focusedContainerColor = colorScheme.surfaceContainer,
            unfocusedContainerColor = colorScheme.surfaceContainerLow,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

/**
 * Focus-trapped confirmation dialog for destructive or global actions (Reset Preferences, Sign Out).
 */
@Composable
fun SettingsConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    isDestructive: Boolean = false,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val confirmFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { confirmFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .background(colorScheme.surface)
                .border(1.dp, extended.glassBorder, RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .padding(24.dp)
                .solsticeFocusGroup(fallback = confirmFocus),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = title,
                style = SolsticeTheme.typography.headlineSmall,
                color = if (isDestructive) colorScheme.error else colorScheme.onBackground,
            )
            Text(
                text = message,
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(
                    text = "Cancel",
                    onClick = onDismiss,
                )
                SolsticePrimaryPillButton(
                    text = confirmLabel,
                    onClick = {
                        onConfirm()
                        onDismiss()
                    },
                    modifier = Modifier.focusRequester(confirmFocus),
                )
            }
        }
    }
}

/**
 * Authorize Quick Connect dialog: enter a 6-digit code displayed on another Jellyfin device.
 * Supports both direct text input and TV D-pad 3x4 digit keypad!
 */
@Composable
fun QuickConnectAuthorizeDialog(
    isSubmitting: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    onAuthorize: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    var code by remember { mutableStateOf("") }
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { primaryFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 480.dp)
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .background(colorScheme.surface)
                .border(1.dp, extended.glassBorder, RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .padding(24.dp)
                .solsticeFocusGroup(fallback = primaryFocus),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProjectorBeamEyebrow(text = "QUICK CONNECT")
            Text(
                text = "Authorize Another Device",
                style = SolsticeTheme.typography.headlineSmall,
                color = colorScheme.onBackground,
            )
            Text(
                text = "Enter the 6-digit Quick Connect code displayed on the TV or device you want to sign in.",
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )

            // Large tabular 6-digit preview strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                for (index in 0 until 6) {
                    val ch = code.getOrNull(index)?.toString() ?: ""
                    Box(
                        modifier = Modifier
                            .size(width = 44.dp, height = 54.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.surfaceContainer)
                            .border(
                                width = 1.5.dp,
                                color = if (ch.isNotEmpty()) colorScheme.primary else colorScheme.outlineVariant,
                                shape = RoundedCornerShape(12.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ch.ifEmpty { "•" },
                            style = SolsticeTheme.typography.displaySmall.copy(fontSize = 24.sp),
                            color = if (ch.isNotEmpty()) colorScheme.primary else colorScheme.outline,
                        )
                    }
                }
            }

            SolsticeTextField(
                value = code,
                onValueChange = { input -> code = input.filter { it.isDigit() }.take(6) },
                label = "6-Digit Code",
                placeholder = "e.g. 482910",
                keyboardType = KeyboardType.Number,
            )

            // Compact TV D-pad friendly digit buttons
            CompactNumericPad(
                onDigit = { digit -> if (code.length < 6) code += digit },
                onBackspace = { if (code.isNotEmpty()) code = code.dropLast(1) },
                onClear = { code = "" },
                firstButtonFocusRequester = primaryFocus,
            )

            if (!feedbackMessage.isNullOrBlank()) {
                SettingsBannerBar(
                    banner = SettingsBanner(feedbackMessage, isError = feedbackIsError),
                    onDismiss = {},
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(text = "Close", onClick = onDismiss)
                SolsticePrimaryPillButton(
                    text = if (isSubmitting) "Authorizing..." else "Authorize",
                    enabled = !isSubmitting && code.length >= 4,
                    onClick = { onAuthorize(code) },
                )
            }
        }
    }
}

/**
 * Profile PIN Setup / Change / Remove dialog with masked dot indicators and TV D-pad keypad.
 */
@Composable
fun ProfilePinDialog(
    userName: String,
    hasExistingPin: Boolean,
    onSavePin: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var isConfirmStep by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    val firstFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstFocus.requestFocus() }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 340.dp, max = 460.dp)
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .background(colorScheme.surface)
                .border(1.dp, extended.glassBorder, RoundedCornerShape(SolsticeTheme.spacing.dialogRadius))
                .padding(24.dp)
                .solsticeFocusGroup(fallback = firstFocus),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProjectorBeamEyebrow(text = "PROFILE SECURITY")
            Text(
                text = when {
                    isConfirmStep -> "Confirm New PIN"
                    hasExistingPin -> "Change Profile PIN"
                    else -> "Set Profile PIN"
                },
                style = SolsticeTheme.typography.headlineSmall,
                color = colorScheme.onBackground,
            )
            Text(
                text = if (isConfirmStep) {
                    "Re-enter the PIN for $userName to confirm."
                } else {
                    "Choose a 4–6 digit local PIN to lock $userName and enable FLAG_SECURE privacy."
                },
                style = SolsticeTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
            )

            val activeValue = if (isConfirmStep) confirmPin else pin
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            ) {
                for (i in 0 until 6) {
                    val filled = i < activeValue.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(if (filled) colorScheme.primary else colorScheme.surfaceContainerHighest)
                            .border(1.dp, if (filled) colorScheme.primary else colorScheme.outline, CircleShape),
                    )
                }
            }

            CompactNumericPad(
                onDigit = { digit ->
                    errorText = null
                    if (isConfirmStep) {
                        if (confirmPin.length < 6) confirmPin += digit
                    } else {
                        if (pin.length < 6) pin += digit
                    }
                },
                onBackspace = {
                    errorText = null
                    if (isConfirmStep) {
                        if (confirmPin.isNotEmpty()) confirmPin = confirmPin.dropLast(1)
                    } else {
                        if (pin.isNotEmpty()) pin = pin.dropLast(1)
                    }
                },
                onClear = {
                    errorText = null
                    if (isConfirmStep) confirmPin = "" else pin = ""
                },
                firstButtonFocusRequester = firstFocus,
            )

            if (!errorText.isNullOrBlank()) {
                Text(
                    text = errorText.orEmpty(),
                    style = SolsticeTheme.typography.bodyMedium,
                    color = colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                if (hasExistingPin && !isConfirmStep) {
                    SolsticeGlassPillButton(
                        text = "Remove PIN",
                        onClick = {
                            onSavePin(null)
                            onDismiss()
                        },
                    )
                }
                SolsticeGlassPillButton(text = "Cancel", onClick = onDismiss)
                SolsticePrimaryPillButton(
                    text = if (isConfirmStep) "Save PIN" else "Continue",
                    enabled = activeValue.length >= 4,
                    onClick = {
                        if (!isConfirmStep) {
                            isConfirmStep = true
                        } else if (confirmPin != pin) {
                            errorText = "PINs do not match. Please try again."
                            confirmPin = ""
                        } else {
                            onSavePin(pin)
                            onDismiss()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CompactNumericPad(
    onDigit: (String) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    firstButtonFocusRequester: FocusRequester,
) {
    val rows = listOf(
        listOf("1", "2", "3", "4", "5"),
        listOf("6", "7", "8", "9", "0"),
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        rows.forEachIndexed { rowIdx, digits ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                digits.forEachIndexed { colIdx, digit ->
                    SolsticeGlassPillButton(
                        text = digit,
                        onClick = { onDigit(digit) },
                        height = 42.dp,
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (rowIdx == 0 && colIdx == 0) {
                                    Modifier.focusRequester(firstButtonFocusRequester)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SolsticeGlassPillButton(
                text = "Clear",
                onClick = onClear,
                height = 40.dp,
                modifier = Modifier.weight(1f),
            )
            SolsticeGlassPillButton(
                text = "Backspace",
                onClick = onBackspace,
                height = 40.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
