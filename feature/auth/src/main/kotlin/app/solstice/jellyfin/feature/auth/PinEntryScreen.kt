package app.solstice.jellyfin.feature.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.KeyEvent as AndroidKeyEvent
import android.view.WindowManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.SpaceGroteskFontFamily
import app.solstice.jellyfin.core.model.PinEntryMode
import kotlin.math.roundToInt

private const val MAX_PIN_LENGTH = 6

@Composable
fun PinEntryRoute(
    serverId: String,
    userId: String,
    mode: PinEntryMode,
    onBack: () -> Unit,
    onUnlocked: () -> Unit,
    onPinUpdated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(mode) {
        viewModel.resetPinFlow(mode)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AuthNavEvent.Authenticated -> onUnlocked()
                AuthNavEvent.PinActionDone -> onPinUpdated()
                else -> Unit
            }
        }
    }

    PinEntryScreen(
        mode = mode,
        stage = uiState.pinStage,
        errorMessage = uiState.errorMessage,
        errorTrigger = uiState.pinErrorCount,
        isSubmitting = uiState.isSigningIn,
        onSubmitPin = { pin -> viewModel.submitPin(mode, serverId, userId, pin) },
        onBack = onBack,
        modifier = modifier,
    )
}

@Composable
fun PinEntryScreen(
    mode: PinEntryMode,
    stage: PinFlowStage,
    errorMessage: String?,
    errorTrigger: Int,
    isSubmitting: Boolean,
    onSubmitPin: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    // Apply FLAG_SECURE while PIN entry is visible (Wholphin security parity)
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        val hadSecureFlag = ((window?.attributes?.flags ?: 0) and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!hadSecureFlag) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }

    var enteredPin by remember(stage) { mutableStateOf("") }
    val shakeOffset = remember { Animatable(0f) }
    val firstDigitFocus = remember { FocusRequester() }

    LaunchedEffect(layoutInfo.isTv) {
        if (layoutInfo.isTv) {
            runCatching { firstDigitFocus.requestFocus() }
        }
    }

    LaunchedEffect(errorTrigger) {
        if (errorTrigger > 0) {
            enteredPin = ""
            for (delta in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) {
                shakeOffset.animateTo(delta, animationSpec = tween(42))
            }
        }
    }

    fun appendDigit(digit: Char) {
        if (enteredPin.length < MAX_PIN_LENGTH && !isSubmitting) {
            enteredPin += digit
        }
    }

    fun removeDigit() {
        if (enteredPin.isNotEmpty() && !isSubmitting) {
            enteredPin = enteredPin.dropLast(1)
        }
    }

    val title = when (mode) {
        PinEntryMode.UNLOCK -> "Enter Profile PIN"
        PinEntryMode.CREATE -> if (stage == PinFlowStage.CONFIRM_NEW) "Confirm New PIN" else "Create Profile PIN"
        PinEntryMode.CHANGE -> when (stage) {
            PinFlowStage.ENTER_CURRENT -> "Enter Current PIN"
            PinFlowStage.ENTER_NEW -> "Enter New PIN"
            PinFlowStage.CONFIRM_NEW -> "Confirm New PIN"
        }
        PinEntryMode.REMOVE -> "Enter PIN to Remove Lock"
    }

    SolsticeAmbientCanvas(
        modifier = modifier.onPreviewKeyEvent { keyEvent ->
            if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            when (val code = keyEvent.nativeKeyEvent.keyCode) {
                in AndroidKeyEvent.KEYCODE_0..AndroidKeyEvent.KEYCODE_9 -> {
                    appendDigit(('0'.code + (code - AndroidKeyEvent.KEYCODE_0)).toChar())
                    true
                }
                AndroidKeyEvent.KEYCODE_DEL -> {
                    removeDigit()
                    true
                }
                else -> false
            }
        },
        glowColor = colorScheme.tertiary,
        glowAlpha = 0.22f,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    } else {
                        Modifier
                    },
                )
                .padding(
                    horizontal = layoutInfo.horizontalSafePadding,
                    vertical = layoutInfo.verticalSafePadding,
                ),
        ) {
            SolsticeGlassPillButton(
                text = "Cancel",
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                onClick = onBack,
                height = 42.dp,
                modifier = Modifier.align(Alignment.TopStart),
            )

            val cardShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 390.dp)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colorScheme.surface)
                    .border(1.dp, extended.glassBorder, cardShape)
                    .padding(horizontal = 26.dp, vertical = 26.dp)
                    .solsticeFocusGroup(fallback = firstDigitFocus),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                ProjectorBeamEyebrow(text = "PROFILE SECURITY")

                Text(
                    text = title,
                    style = SolsticeTheme.typography.headlineMedium,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                // Masked PIN dots with shake feedback
                Row(
                    modifier = Modifier.offset { IntOffset(shakeOffset.value.roundToInt(), 0) },
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(MAX_PIN_LENGTH) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(if (filled) 16.dp else 14.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) colorScheme.primary else colorScheme.surfaceContainerHighest,
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (filled) colorScheme.primary else colorScheme.outlineVariant,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = SolsticeTheme.typography.bodySmall,
                        color = colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "Enter 4 to 6 digits, then confirm.",
                        style = SolsticeTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                // 3x4 Tactile Numpad (TV D-pad & Phone touch >= 56dp targets)
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    rows.forEachIndexed { rIdx, row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            row.forEachIndexed { cIdx, digit ->
                                PinDigitKey(
                                    label = digit,
                                    onClick = { appendDigit(digit[0]) },
                                    modifier = if (rIdx == 0 && cIdx == 0) {
                                        Modifier.focusRequester(firstDigitFocus)
                                    } else {
                                        Modifier
                                    },
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        PinActionKey(
                            icon = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Delete digit",
                            enabled = enteredPin.isNotEmpty() && !isSubmitting,
                            isPrimary = false,
                            onClick = ::removeDigit,
                        )
                        PinDigitKey(
                            label = "0",
                            onClick = { appendDigit('0') },
                        )
                        PinActionKey(
                            icon = Icons.Rounded.Check,
                            contentDescription = "Confirm PIN",
                            enabled = enteredPin.length >= 4 && !isSubmitting,
                            isPrimary = true,
                            onClick = { onSubmitPin(enteredPin) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PinDigitKey(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val keySize = if (LocalAdaptiveLayoutInfo.current.isTv) 58.dp else 64.dp

    Box(
        modifier = modifier
            .size(keySize)
            .solsticeTvFocusable(
                shape = CircleShape,
                onClick = onClick,
                focusedScale = 1.09f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
            )
            .clip(CircleShape)
            .background(colorScheme.surfaceContainer, CircleShape)
            .border(1.dp, extended.glassBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
            color = colorScheme.onBackground,
        )
    }
}

@Composable
private fun PinActionKey(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    enabled: Boolean,
    isPrimary: Boolean,
    onClick: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val keySize = if (LocalAdaptiveLayoutInfo.current.isTv) 58.dp else 64.dp

    val bg = when {
        !enabled -> colorScheme.surfaceContainerLow.copy(alpha = 0.5f)
        isPrimary -> colorScheme.primary
        else -> colorScheme.surfaceContainerHigh
    }
    val fg = when {
        !enabled -> colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        isPrimary -> colorScheme.onPrimary
        else -> colorScheme.onBackground
    }

    Box(
        modifier = Modifier
            .size(keySize)
            .solsticeTvFocusable(
                shape = CircleShape,
                onClick = onClick,
                enabled = enabled,
                focusedScale = 1.09f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                role = Role.Button,
            )
            .clip(CircleShape)
            .background(bg, CircleShape)
            .border(1.dp, if (isPrimary && enabled) colorScheme.primary else extended.glassBorder, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = fg,
            modifier = Modifier.size(24.dp),
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
