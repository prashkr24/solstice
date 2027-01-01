package app.solstice.jellyfin.feature.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBrandMark
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.ServerVersionStatus

@Composable
fun OnboardingRoute(
    onServerConnected: (serverId: String) -> Unit,
    onDemoEntered: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is AuthNavEvent.OpenUserSelect -> onServerConnected(event.serverId)
                AuthNavEvent.Authenticated -> onDemoEntered()
                else -> Unit
            }
        }
    }

    OnboardingScreen(
        state = uiState,
        onUrlChanged = viewModel::onServerUrlChanged,
        onConnectUrl = { viewModel.connectToServer() },
        onSelectDiscovered = { viewModel.connectToServer(it.address) },
        onSelectSavedServer = viewModel::selectSavedServer,
        onRemoveSavedServer = viewModel::removeSavedServer,
        onRefreshDiscovery = viewModel::startDiscovery,
        onExploreDemo = viewModel::enterDemoMode,
        onDismissError = viewModel::clearError,
        modifier = modifier,
    )
}

@Composable
fun OnboardingScreen(
    state: AuthUiState,
    onUrlChanged: (String) -> Unit,
    onConnectUrl: () -> Unit,
    onSelectDiscovered: (DiscoveredServer) -> Unit,
    onSelectSavedServer: (ServerConnection) -> Unit,
    onRemoveSavedServer: (String) -> Unit,
    onRefreshDiscovery: () -> Unit,
    onExploreDemo: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val primaryFocus = remember { FocusRequester() }

    LaunchedEffect(layoutInfo.isTv) {
        if (layoutInfo.isTv) {
            runCatching { primaryFocus.requestFocus() }
        }
    }

    SolsticeAmbientCanvas(
        modifier = modifier,
        glowColor = SolsticeTheme.colorScheme.primary,
        glowAlpha = 0.24f,
    ) {
        val baseModifier = Modifier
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
            )

        if (layoutInfo.isTv || layoutInfo.isTablet) {
            Row(
                modifier = baseModifier.solsticeFocusGroup(fallback = primaryFocus),
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Left Cinematic Brand & Demo Stage
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.Center,
                ) {
                    AuthStepMeter(activeStep = 1, totalSteps = 2)
                    Spacer(modifier = Modifier.height(18.dp))
                    ProjectorBeamEyebrow(text = "WELCOME TO YOUR CINEMA")
                    Spacer(modifier = Modifier.height(16.dp))
                    SolsticeBrandMark(iconSize = 46.dp, wordmarkSizeSp = 36f)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Your Jellyfin library, bathed in luminous living-room energy.",
                        style = SolsticeTheme.typography.headlineMedium,
                        color = SolsticeTheme.colorScheme.onBackground,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Connect any Jellyfin server on your local network or remote domain, or jump straight into our curated Demo Cinema.",
                        style = SolsticeTheme.typography.bodyLarge,
                        color = SolsticeTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(26.dp))

                    DemoCinemaHighlightCard(
                        isLoading = state.isEnteringDemo,
                        onClick = onExploreDemo,
                        modifier = Modifier.focusRequester(primaryFocus),
                    )
                }

                // Right Frosted Server Connection Panel
                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.Center,
                ) {
                    ServerConnectionPanel(
                        state = state,
                        onUrlChanged = onUrlChanged,
                        onConnectUrl = onConnectUrl,
                        onSelectDiscovered = onSelectDiscovered,
                        onSelectSavedServer = onSelectSavedServer,
                        onRemoveSavedServer = onRemoveSavedServer,
                        onRefreshDiscovery = onRefreshDiscovery,
                        onDismissError = onDismissError,
                    )
                }
            }
        } else {
            Column(
                modifier = baseModifier
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                AuthStepMeter(activeStep = 1, totalSteps = 2)
                SolsticeBrandMark(iconSize = 38.dp, wordmarkSizeSp = 28f)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectorBeamEyebrow(text = "WELCOME TO YOUR CINEMA")
                    Text(
                        text = "Connect your Jellyfin server",
                        style = SolsticeTheme.typography.displayMedium,
                        color = SolsticeTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Auto-discover on LAN, enter a custom URL, or explore Demo Cinema right away.",
                        style = SolsticeTheme.typography.bodyMedium,
                        color = SolsticeTheme.colorScheme.onSurfaceVariant,
                    )
                }

                DemoCinemaHighlightCard(
                    isLoading = state.isEnteringDemo,
                    onClick = onExploreDemo,
                )

                ServerConnectionPanel(
                    state = state,
                    onUrlChanged = onUrlChanged,
                    onConnectUrl = onConnectUrl,
                    onSelectDiscovered = onSelectDiscovered,
                    onSelectSavedServer = onSelectSavedServer,
                    onRemoveSavedServer = onRemoveSavedServer,
                    onRefreshDiscovery = onRefreshDiscovery,
                    onDismissError = onDismissError,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun DemoCinemaHighlightCard(
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colorScheme.primary.copy(alpha = 0.22f),
                        colorScheme.secondary.copy(alpha = 0.10f),
                        colorScheme.surfaceContainerLow,
                    ),
                ),
                shape,
            )
            .border(1.dp, colorScheme.primary.copy(alpha = 0.45f), shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onClick,
                enabled = !isLoading,
                focusedScale = 1.03f,
                ringColor = colorScheme.primary,
                role = Role.Button,
            )
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Explore Demo Cinema",
                style = SolsticeTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = colorScheme.onBackground,
            )
            Text(
                text = "Instant showcase with spotlight films, Live TV EPG & sample streams",
                style = SolsticeTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
            contentDescription = null,
            tint = extended.focusRing,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ServerConnectionPanel(
    state: AuthUiState,
    onUrlChanged: (String) -> Unit,
    onConnectUrl: () -> Unit,
    onSelectDiscovered: (DiscoveredServer) -> Unit,
    onSelectSavedServer: (ServerConnection) -> Unit,
    onRemoveSavedServer: (String) -> Unit,
    onRefreshDiscovery: () -> Unit,
    onDismissError: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val cardShape = RoundedCornerShape(22.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(colorScheme.surface)
            .border(1.dp, extended.glassBorder, cardShape)
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!state.errorMessage.isNullOrBlank()) {
            SolsticeErrorBanner(
                title = "Connection issue",
                message = state.errorMessage,
                onRetry = onDismissError,
            )
        }

        // Manual Server Address Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Server Address",
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
            )
            OutlinedTextField(
                value = state.serverUrlInput,
                onValueChange = onUrlChanged,
                placeholder = {
                    Text(
                        text = "http://192.168.1.50:8096 or https://media.example.com",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Dns,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onConnectUrl() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colorScheme.primary,
                    unfocusedBorderColor = colorScheme.outlineVariant,
                    focusedContainerColor = colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = colorScheme.surfaceContainerLow,
                    focusedTextColor = colorScheme.onBackground,
                    unfocusedTextColor = colorScheme.onBackground,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticePrimaryPillButton(
                    text = if (state.isConnectingServer) "Connecting..." else "Connect Server",
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    enabled = !state.isConnectingServer && state.serverUrlInput.isNotBlank(),
                    onClick = onConnectUrl,
                )
            }
        }

        // Local Network Auto-Discovery Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = extended.tileCyan,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Discovered on Local Network",
                        style = SolsticeTheme.typography.titleMedium,
                        color = colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (state.isDiscovering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = colorScheme.primary,
                        )
                    }
                }
                SolsticeGlassPillButton(
                    text = "Scan",
                    icon = Icons.Rounded.Refresh,
                    height = 38.dp,
                    onClick = onRefreshDiscovery,
                )
            }

            if (state.discoveredServers.isEmpty()) {
                Text(
                    text = if (state.isDiscovering) {
                        "Listening for Jellyfin servers on LAN (UDP 7359)..."
                    } else {
                        "No local servers responded yet. Enter your address above or tap Scan."
                    },
                    style = SolsticeTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                state.discoveredServers.forEach { server ->
                    ServerChoiceRow(
                        title = server.name,
                        subtitle = server.address,
                        badge = server.version?.let { "v$it" } ?: "LAN",
                        accentColor = extended.tileCyan,
                        onClick = { onSelectDiscovered(server) },
                    )
                }
            }
        }

        // Saved Servers Section
        if (state.savedServers.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saved Servers",
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                )
                state.savedServers.forEach { saved ->
                    val badge = when {
                        saved.isDemo -> "DEMO"
                        saved.versionStatus == ServerVersionStatus.NOT_SUPPORTED -> "UPDATE"
                        !saved.version.isNullOrBlank() -> "v${saved.version}"
                        else -> null
                    }
                    ServerChoiceRow(
                        title = saved.name,
                        subtitle = saved.url,
                        badge = badge,
                        accentColor = if (saved.isDemo) colorScheme.primary else extended.tileViolet,
                        onClick = { onSelectSavedServer(saved) },
                        onDelete = if (!saved.isDemo) ({ onRemoveSavedServer(saved.id) }) else null,
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerChoiceRow(
    title: String,
    subtitle: String,
    badge: String?,
    accentColor: Color,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 56.dp)
                .clip(shape)
                .background(colorScheme.surfaceContainerLow, shape)
                .border(1.dp, extended.glassBorder, shape)
                .solsticeTvFocusable(
                    shape = shape,
                    onClick = onClick,
                    focusedScale = 1.02f,
                    ringWidth = 2.dp,
                    ringGap = 1.5.dp,
                    showGlowHalo = false,
                    role = Role.Button,
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!badge.isNullOrBlank()) {
                SolsticeTechBadge(text = badge, accentColor = accentColor)
            }
        }

        if (onDelete != null) {
            SolsticeCircularGlassIconButton(
                icon = Icons.Rounded.DeleteOutline,
                contentDescription = "Remove $title",
                onClick = onDelete,
                size = 44.dp,
            )
        }
    }
}

/**
 * Step progress indicator inspired by `afterlight.stream`'s `.passMeter`.
 */
@Composable
internal fun AuthStepMeter(
    activeStep: Int,
    totalSteps: Int,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    Row(
        modifier = modifier.widthIn(max = 220.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        for (step in 1..totalSteps) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        if (step <= activeStep) colorScheme.primary else colorScheme.outlineVariant,
                    ),
            )
        }
    }
}
