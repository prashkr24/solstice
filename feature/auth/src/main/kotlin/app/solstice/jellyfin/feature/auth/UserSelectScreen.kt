package app.solstice.jellyfin.feature.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBrandMark
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.UserAccount
import coil3.compose.AsyncImage

@Composable
fun UserSelectRoute(
    serverId: String?,
    onSwitchServer: () -> Unit,
    onOpenQuickConnect: (serverId: String) -> Unit,
    onRequirePin: (serverId: String, userId: String) -> Unit,
    onAuthenticated: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AuthViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(serverId) {
        viewModel.loadUsersForServer(serverId)
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                AuthNavEvent.Authenticated -> onAuthenticated()
                is AuthNavEvent.OpenPinUnlock -> onRequirePin(event.serverId, event.userId)
                else -> Unit
            }
        }
    }

    val resolvedServerId = serverId ?: uiState.activeServer?.id.orEmpty()

    UserSelectScreen(
        state = uiState,
        serverId = resolvedServerId,
        onSwitchServer = onSwitchServer,
        onQuickConnectClick = { if (resolvedServerId.isNotBlank()) onOpenQuickConnect(resolvedServerId) },
        onSelectUser = { user -> viewModel.selectUser(resolvedServerId, user) },
        onSignInWithPassword = { username, password ->
            viewModel.signInWithPassword(resolvedServerId, username, password)
        },
        onDismissError = viewModel::clearError,
        modifier = modifier,
    )
}

@Composable
fun UserSelectScreen(
    state: AuthUiState,
    serverId: String,
    onSwitchServer: () -> Unit,
    onQuickConnectClick: () -> Unit,
    onSelectUser: (UserAccount) -> Unit,
    onSignInWithPassword: (username: String, password: String) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended

    var showManualLogin by rememberSaveable { mutableStateOf(false) }
    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val firstProfileFocus = remember { FocusRequester() }
    val manualLoginFocus = remember { FocusRequester() }

    // Returning Back from UserSelect always lands cleanly on Server Select rather than closing the app
    BackHandler(onBack = onSwitchServer)

    LaunchedEffect(state.users, layoutInfo.isTv) {
        if (layoutInfo.isTv) {
            if (state.users.isNotEmpty()) {
                runCatching { firstProfileFocus.requestFocus() }
            } else if (!state.isLoadingUsers) {
                showManualLogin = true
            }
        }
    }

    SolsticeAmbientCanvas(
        modifier = modifier,
        glowColor = colorScheme.secondary,
        glowAlpha = 0.20f,
    ) {
        Column(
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
            verticalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 14.dp else 18.dp),
        ) {
            // Pinned top bar with Back / Switch Server & Brand (never scrolls off top edge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SolsticeGlassPillButton(
                    text = "Switch Server",
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    onClick = onSwitchServer,
                    height = 42.dp,
                )
                SolsticeBrandMark(
                    showWordmark = !layoutInfo.isCompactPhone,
                    iconSize = 30.dp,
                    wordmarkSizeSp = 22f,
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 16.dp else 20.dp),
            ) {
                // Server Heading
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AuthStepMeter(activeStep = 2, totalSteps = 2)
                Spacer(modifier = Modifier.height(4.dp))
                ProjectorBeamEyebrow(text = state.activeServer?.name ?: "JELLYFIN SERVER")
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "Who's watching?",
                        style = SolsticeTheme.typography.displayMedium,
                        color = colorScheme.onBackground,
                    )
                    state.activeServer?.version?.let { ver ->
                        SolsticeTechBadge(text = "Jellyfin $ver", accentColor = colorScheme.primary)
                    }
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                SolsticeErrorBanner(
                    title = "Sign-in failed",
                    message = state.errorMessage,
                    onRetry = onDismissError,
                )
            }

            // Quick Connect Hero Strip (Primary 10-foot login method!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.activeServer?.quickConnectEnabled != false && serverId.isNotBlank()) {
                    SolsticePrimaryPillButton(
                        text = "Sign in with Quick Connect",
                        icon = Icons.Rounded.QrCode2,
                        onClick = onQuickConnectClick,
                    )
                }
                SolsticeGlassPillButton(
                    text = if (showManualLogin) "Hide Password Form" else "Password Login",
                    icon = Icons.Rounded.PersonAdd,
                    active = showManualLogin,
                    onClick = { showManualLogin = !showManualLogin },
                    modifier = Modifier.focusRequester(manualLoginFocus),
                )
            }

            // Public / Saved User Avatars Rail
            if (state.isLoadingUsers) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(vertical = 24.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = colorScheme.primary,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Loading profiles...",
                        style = SolsticeTheme.typography.bodyLarge,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            } else if (state.users.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(fallback = firstProfileFocus),
                    contentPadding = PaddingValues(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (layoutInfo.isTv) 24.dp else 16.dp),
                ) {
                    itemsIndexed(state.users, key = { _, u -> u.id }) { index, user ->
                        UserProfileTile(
                            user = user,
                            onClick = {
                                if (user.hasSavedCredentials && !user.requireLogin || user.hasPin) {
                                    onSelectUser(user)
                                } else {
                                    username = user.name
                                    password = ""
                                    showManualLogin = true
                                }
                            },
                            modifier = if (index == 0) Modifier.focusRequester(firstProfileFocus) else Modifier,
                        )
                    }
                }
            }

            // Password Sign-In Frosted Card
            AnimatedVisibility(visible = showManualLogin || state.users.isEmpty()) {
                val cardShape = RoundedCornerShape(22.dp)
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .fillMaxWidth()
                        .clip(cardShape)
                        .background(colorScheme.surface)
                        .border(1.dp, extended.glassBorder, cardShape)
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "Sign in with Jellyfin Account",
                        style = SolsticeTheme.typography.titleLarge,
                        color = colorScheme.onBackground,
                    )

                    OutlinedTextField(
                        value = username,
                        onValueChange = { username = it },
                        label = { Text("Username") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = colorScheme.primary)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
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

                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("Password (leave blank if none)") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Lock, contentDescription = null, tint = colorScheme.secondary)
                        },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password",
                                    tint = colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { onSignInWithPassword(username, password) },
                        ),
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
                    ) {
                        SolsticePrimaryPillButton(
                            text = if (state.isSigningIn) "Signing in..." else "Sign In",
                            icon = Icons.AutoMirrored.Rounded.Login,
                            enabled = !state.isSigningIn && username.isNotBlank(),
                            onClick = { onSignInWithPassword(username, password) },
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun UserProfileTile(
    user: UserAccount,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val avatarSize = if (layoutInfo.isTv) 104.dp else 82.dp
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier.width(avatarSize + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(avatarSize)
                .solsticeTvFocusable(
                    shape = CircleShape,
                    onClick = onClick,
                    focusedScale = 1.09f,
                    ringWidth = 2.5.dp,
                    ringGap = 2.dp,
                    role = Role.Button,
                    interactionSource = interactionSource,
                )
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colorScheme.primary.copy(alpha = 0.25f),
                            colorScheme.secondary.copy(alpha = 0.16f),
                            colorScheme.surfaceContainerHigh,
                        ),
                    ),
                    CircleShape,
                )
                .border(1.dp, extended.glassBorder, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (!user.avatarUrl.isNullOrBlank()) {
                AsyncImage(
                    model = user.avatarUrl,
                    contentDescription = user.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Text(
                    text = user.name.take(2).uppercase(),
                    style = SolsticeTheme.typography.headlineLarge,
                    color = colorScheme.primary,
                )
            }

            if (user.hasPin) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(colorScheme.surface)
                        .border(1.dp, colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "PIN protected",
                        tint = colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = user.name,
            style = SolsticeTheme.typography.titleMedium.copy(
                fontWeight = if (isFocused) FontWeight.ExtraBold else FontWeight.Bold,
            ),
            color = if (isFocused) colorScheme.primary else colorScheme.onBackground,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (user.isAdmin) {
            Text(
                text = "Admin",
                style = SolsticeTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
