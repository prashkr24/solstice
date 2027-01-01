package app.solstice.jellyfin.feature.auth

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.PulsingLiveDot
import app.solstice.jellyfin.core.designsystem.components.SolsticeBrandMark
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.SpaceGroteskFontFamily
import app.solstice.jellyfin.core.model.QuickConnectState

@Composable
fun QuickConnectRoute(
    serverId: String,
    onBack: () -> Unit,
    onFallbackPassword: () -> Unit,
    onAuthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(serverId) {
        viewModel.startQuickConnect(serverId)
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.stopQuickConnect() }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            if (event is AuthNavEvent.Authenticated) {
                onAuthenticated()
            }
        }
    }

    QuickConnectScreen(
        quickConnectState = uiState.quickConnectState,
        serverName = uiState.activeServer?.name,
        onRetry = { viewModel.startQuickConnect(serverId) },
        onBack = onBack,
        onFallbackPassword = onFallbackPassword,
        modifier = modifier,
    )
}

@Composable
fun QuickConnectScreen(
    quickConnectState: QuickConnectState,
    serverName: String?,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onFallbackPassword: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(layoutInfo.isTv) {
        if (layoutInfo.isTv) {
            runCatching { backFocus.requestFocus() }
        }
    }

    SolsticeAmbientCanvas(
        modifier = modifier,
        glowColor = colorScheme.primary,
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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticeGlassPillButton(
                    text = "Back",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onBack,
                    height = 42.dp,
                    modifier = Modifier.focusRequester(backFocus),
                )
                SolsticeBrandMark(
                    showWordmark = !layoutInfo.isCompactPhone,
                    iconSize = 30.dp,
                    wordmarkSizeSp = 22f,
                )
            }

            val cardShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 540.dp)
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(colorScheme.surface)
                    .border(1.dp, extended.glassBorder, cardShape)
                    .padding(horizontal = 28.dp, vertical = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                ProjectorBeamEyebrow(text = serverName ?: "QUICK CONNECT")

                Text(
                    text = "Sign in with Quick Connect",
                    style = SolsticeTheme.typography.displayMedium,
                    color = colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "On your phone or computer, open Jellyfin → Settings → Quick Connect and enter the code below.",
                    style = SolsticeTheme.typography.bodyLarge,
                    color = colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                when (quickConnectState) {
                    QuickConnectState.Idle,
                    QuickConnectState.Initiating,
                    -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 24.dp),
                        ) {
                            CircularProgressIndicator(
                                color = colorScheme.primary,
                                strokeWidth = 3.dp,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "Generating Quick Connect code...",
                                style = SolsticeTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is QuickConnectState.AwaitingApproval -> {
                        val spacedCode = quickConnectState.code.chunked(3).joinToString("  ")
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(colorScheme.surfaceContainerLow)
                                .border(1.5.dp, colorScheme.primary.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                                .padding(vertical = 24.dp, horizontal = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = spacedCode,
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (layoutInfo.isTv) 52.sp else 42.sp,
                                letterSpacing = 0.14.em,
                                color = colorScheme.primary,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            PulsingLiveDot(dotSize = 6.dp, color = colorScheme.primary)
                            Text(
                                text = "Waiting for approval from your Jellyfin dashboard...",
                                style = SolsticeTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is QuickConnectState.Authenticated -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 20.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = extended.success,
                                modifier = Modifier.size(28.dp),
                            )
                            Text(
                                text = "Welcome, ${quickConnectState.user.name}!",
                                style = SolsticeTheme.typography.headlineMedium,
                                color = colorScheme.onBackground,
                            )
                        }
                    }

                    is QuickConnectState.Error -> {
                        SolsticeErrorBanner(
                            title = "Quick Connect unavailable",
                            message = quickConnectState.message,
                            onRetry = onRetry,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (quickConnectState is QuickConnectState.Error) {
                        SolsticePrimaryPillButton(
                            text = "Generate New Code",
                            icon = Icons.Rounded.Refresh,
                            onClick = onRetry,
                        )
                    }
                    SolsticeGlassPillButton(
                        text = "Use Password Instead",
                        icon = Icons.Rounded.Password,
                        onClick = onFallbackPassword,
                    )
                }
            }
        }
    }
}
