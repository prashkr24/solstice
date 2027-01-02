package app.solstice.jellyfin.feature.player

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.media.AudioManager
import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Forward30
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.adaptive.LocalIsInPipMode
import app.solstice.jellyfin.core.designsystem.components.MorphingPlayPauseButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.ActiveSkipSegment
import app.solstice.jellyfin.core.model.NextUpState
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.VideoContentScale
import app.solstice.jellyfin.core.player.MediaSegmentSkipController
import app.solstice.jellyfin.core.player.TrickplayTileSpec
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay

@UnstableApi
@Composable
fun VideoPlayerRoute(
    itemId: String,
    startPositionMs: Long? = null,
    mediaSourceId: String? = null,
    audioStreamIndex: Int? = null,
    subtitleStreamIndex: Int? = null,
    shuffle: Boolean = false,
    queueIds: List<String> = emptyList(),
    forceTranscode: Boolean = false,
    engineOverride: PlaybackEngineType? = null,
    onNavigateBack: () -> Unit,
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    viewModel: VideoPlayerViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    val externalPlayerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        viewModel.onExternalPlayerResult(result.resultCode, result.data)
    }

    LaunchedEffect(itemId, mediaSourceId, audioStreamIndex, subtitleStreamIndex, forceTranscode, engineOverride) {
        viewModel.startPlaybackIfNeeded(
            itemId = itemId,
            startPositionMs = startPositionMs,
            mediaSourceId = mediaSourceId,
            audioStreamIndex = audioStreamIndex,
            subtitleStreamIndex = subtitleStreamIndex,
            shuffle = shuffle,
            queueIds = queueIds,
            forceTranscode = forceTranscode,
            engineOverride = engineOverride,
        )
    }

    LaunchedEffect(viewModel) {
        viewModel.externalPlayerRequests.collect { req ->
            runCatching { externalPlayerLauncher.launch(req.intent) }
        }
    }

    // Apply & restore Display.Mode refresh rate / resolution cleanly (Edge Case #17)
    LaunchedEffect(uiState.playbackStats.videoFps, uiState.playbackState.streamChoice?.streamUrl) {
        activity?.window?.let { window ->
            if ((uiState.playbackStats.videoFps ?: 0f) > 0f) {
                viewModel.applyRefreshRate(window)
            }
        }
    }

    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { viewModel.restoreRefreshRate(it) }
            viewModel.stopPlayback()
        }
    }

    VideoPlayerScreen(
        uiState = uiState,
        viewModel = viewModel,
        onNavigateBack = {
            viewModel.stopPlayback()
            onNavigateBack()
        },
        onEnterPip = onEnterPip,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun VideoPlayerScreen(
    uiState: VideoPlayerUiState,
    viewModel: VideoPlayerViewModel,
    onNavigateBack: () -> Unit,
    onEnterPip: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val isInPip = LocalIsInPipMode.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var isTouchLocked by remember { mutableStateOf(false) }
    var lastInteractionSignal by remember { mutableLongStateOf(0L) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudPercent by remember { mutableFloatStateOf(0f) }
    var seekHoldStartMs by remember { mutableLongStateOf(0L) }

    val playPauseFocus = remember { FocusRequester() }
    val skipPillFocus = remember { FocusRequester() }

    // True fullscreen immersive mode on Phone/Tablet during playback; restore bars on exit or PiP
    DisposableEffect(activity, layoutInfo.isTv, isInPip) {
        val window = activity?.window
        if (window != null && !layoutInfo.isTv && !isInPip) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (window != null && !layoutInfo.isTv) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    fun bumpControls() {
        controlsVisible = true
        lastInteractionSignal++
        viewModel.recordUserInteraction()
    }

    // Auto-hide OSD timer respecting PlaybackPreferences.controllerTimeoutMs
    LaunchedEffect(controlsVisible, lastInteractionSignal, uiState.playbackState.isPlaying, uiState.activeDrawer, uiState.scrubPositionMs) {
        if (!controlsVisible || uiState.activeDrawer != null || uiState.scrubPositionMs != null) return@LaunchedEffect
        if (!uiState.playbackState.isPlaying) return@LaunchedEffect
        val timeout = uiState.preferences.playback.controllerTimeoutMs.coerceIn(1_500L, 15_000L)
        delay(timeout)
        controlsVisible = false
    }

    LaunchedEffect(controlsVisible, uiState.activeDrawer) {
        if (controlsVisible && layoutInfo.isTv && uiState.activeDrawer == null) {
            runCatching { playPauseFocus.requestFocus() }
        }
    }

    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(1_100L)
            gestureHudLabel = null
        }
    }

    BackHandler {
        when {
            uiState.activeDrawer != null -> viewModel.closeDrawer()
            isTouchLocked -> isTouchLocked = false
            controlsVisible && uiState.playbackState.isPlaying -> controlsVisible = false
            else -> onNavigateBack()
        }
    }

    val player = viewModel.getPlayerForSurface()
    val contentScale = uiState.playbackState.contentScale

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                val code = keyEvent.nativeKeyEvent.keyCode
                if (keyEvent.type == KeyEventType.KeyDown) {
                    viewModel.recordUserInteraction()
                    when (code) {
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            viewModel.togglePlayPause()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PLAY -> {
                            viewModel.play()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            viewModel.pause()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            viewModel.skipForward()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_REWIND -> {
                            viewModel.skipBack()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_NEXT -> {
                            viewModel.playNext()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                            viewModel.playPrevious()
                            bumpControls()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_INFO, AndroidKeyEvent.KEYCODE_I -> {
                            viewModel.toggleStatsForNerds()
                            true
                        }
                        AndroidKeyEvent.KEYCODE_MENU, AndroidKeyEvent.KEYCODE_CAPTIONS -> {
                            viewModel.openDrawer(PlayerDrawerType.TRACKS)
                            true
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_LEFT, AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (!controlsVisible && uiState.activeDrawer == null) {
                                val now = System.currentTimeMillis()
                                if (seekHoldStartMs == 0L) seekHoldStartMs = now
                                viewModel.onAcceleratedDpadSeek(
                                    forward = code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT,
                                    holdDurationMs = now - seekHoldStartMs,
                                )
                                true
                            } else {
                                lastInteractionSignal++
                                false
                            }
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                            if (!controlsVisible && uiState.activeDrawer == null) {
                                if (uiState.preferences.playback.oneClickPause) {
                                    viewModel.togglePlayPause()
                                } else {
                                    bumpControls()
                                }
                                true
                            } else {
                                lastInteractionSignal++
                                false
                            }
                        }
                        AndroidKeyEvent.KEYCODE_DPAD_UP, AndroidKeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!controlsVisible && uiState.activeDrawer == null) {
                                bumpControls()
                                true
                            } else {
                                lastInteractionSignal++
                                false
                            }
                        }
                        else -> false
                    }
                } else if (keyEvent.type == KeyEventType.KeyUp) {
                    if ((code == AndroidKeyEvent.KEYCODE_DPAD_LEFT || code == AndroidKeyEvent.KEYCODE_DPAD_RIGHT) &&
                        seekHoldStartMs > 0L
                    ) {
                        seekHoldStartMs = 0L
                        viewModel.commitScrub()
                        true
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            // Android Phone Touch Gestures (tap, double-tap seek, left/right brightness & volume swipes)
            .then(
                if (!layoutInfo.isTv && !isInPip) {
                    Modifier
                        .pointerInput(isTouchLocked, controlsVisible) {
                            detectTapGestures(
                                onTap = {
                                    if (isTouchLocked) {
                                        bumpControls()
                                    } else {
                                        controlsVisible = !controlsVisible
                                        if (controlsVisible) lastInteractionSignal++
                                    }
                                },
                                onDoubleTap = { offset ->
                                    if (isTouchLocked) return@detectTapGestures
                                    val third = size.width / 3f
                                    when {
                                        offset.x < third -> {
                                            viewModel.skipBack()
                                            gestureHudLabel = "-${uiState.preferences.playback.skipBackMs / 1000}s"
                                            gestureHudPercent = -1f
                                        }
                                        offset.x > third * 2f -> {
                                            viewModel.skipForward()
                                            gestureHudLabel = "+${uiState.preferences.playback.skipForwardMs / 1000}s"
                                            gestureHudPercent = -1f
                                        }
                                        else -> viewModel.togglePlayPause()
                                    }
                                },
                            )
                        }
                        .pointerInput(isTouchLocked) {
                            detectVerticalDragGestures { change, dragAmount ->
                                if (isTouchLocked) return@detectVerticalDragGestures
                                val deltaFraction = -dragAmount / (size.height.coerceAtLeast(1) * 0.7f)
                                if (change.position.x < size.width * 0.5f) {
                                    // Left half -> Brightness
                                    val win = activity?.window ?: return@detectVerticalDragGestures
                                    val attrs = win.attributes
                                    val cur = if (attrs.screenBrightness < 0f) 0.5f else attrs.screenBrightness
                                    val next = (cur + deltaFraction).coerceIn(0.05f, 1f)
                                    attrs.screenBrightness = next
                                    win.attributes = attrs
                                    gestureHudLabel = "Brightness"
                                    gestureHudPercent = next
                                } else {
                                    // Right half -> Media Volume
                                    val am = audioManager ?: return@detectVerticalDragGestures
                                    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = am.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val nextFloat = (curVol.toFloat() / maxVol + deltaFraction).coerceIn(0f, 1f)
                                    am.setStreamVolume(
                                        AudioManager.STREAM_MUSIC,
                                        (nextFloat * maxVol).toInt(),
                                        0,
                                    )
                                    gestureHudLabel = "Volume"
                                    gestureHudPercent = nextFloat
                                }
                            }
                        }
                } else {
                    Modifier
                },
            ),
    ) {
        // 1. Live Media3 PlayerView Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    resizeMode = contentScale.toMedia3ResizeMode()
                    this.player = player
                    subtitleView?.let { sv ->
                        viewModel.bindSubtitleView(sv)
                    }
                }
            },
            update = { pv ->
                if (pv.player !== player) {
                    pv.player = player
                }
                pv.resizeMode = contentScale.toMedia3ResizeMode()
                pv.subtitleView?.let { sv ->
                    viewModel.bindSubtitleView(sv)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        // 2. Buffering / Loading Indicator
        if (uiState.isLoadingItem || uiState.playbackState.isBuffering) {
            CircularProgressIndicator(
                color = SolsticeTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center).size(52.dp),
            )
        }

        // 3. Error Banner
        val errorMsg = uiState.loadError ?: uiState.playbackState.errorMessage
        if (!errorMsg.isNullOrBlank() && !isInPip) {
            SolsticeErrorBanner(
                message = errorMsg,
                title = "Playback Error",
                onRetry = onNavigateBack,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 32.dp)
                    .widthIn(max = 520.dp),
            )
        }

        // 4. Stats for Nerds Overlay
        if (uiState.showStatsForNerds && !isInPip) {
            StatsForNerdsOverlay(
                stats = uiState.playbackStats,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(
                        start = layoutInfo.horizontalSafePadding,
                        top = if (controlsVisible) 88.dp else layoutInfo.verticalSafePadding,
                    ),
            )
        }

        // 5. Gesture Feedback Pill (Phone Brightness / Volume / Double-Tap Seek)
        AnimatedVisibility(
            visible = gestureHudLabel != null && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            val label = gestureHudLabel.orEmpty()
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(SolsticeTheme.extended.glassSurface)
                    .border(1.dp, SolsticeTheme.extended.glassBorder, RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val icon = when (label) {
                    "Brightness" -> Icons.Rounded.Brightness6
                    "Volume" -> Icons.Rounded.VolumeUp
                    else -> if (label.startsWith("+")) Icons.Rounded.FastForward else Icons.Rounded.FastRewind
                }
                Icon(icon, contentDescription = null, tint = SolsticeTheme.colorScheme.primary)
                Text(
                    text = if (gestureHudPercent >= 0f) {
                        "$label ${(gestureHudPercent * 100).toInt()}%"
                    } else {
                        label
                    },
                    style = SolsticeTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = SolsticeTheme.colorScheme.onBackground,
                )
            }
        }

        // 6. Floating Skip Segment Pill (Intro / Outro / Recap / Preview / Commercial)
        val activeSkip = uiState.activeSkipSegment
        AnimatedVisibility(
            visible = activeSkip != null && uiState.nextUpState == null && !isInPip && uiState.activeDrawer == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    end = layoutInfo.horizontalSafePadding,
                    bottom = if (controlsVisible) 156.dp else 44.dp,
                ),
        ) {
            if (activeSkip != null) {
                SkipSegmentPill(
                    activeSkip = activeSkip,
                    onSkip = { viewModel.skipCurrentSegment() },
                    onDismiss = { viewModel.dismissCurrentSegment() },
                    modifier = Modifier.focusRequester(skipPillFocus),
                )
            }
        }

        // 7. Next Up Countdown & Pass-Out Protection Card
        val nextUp = uiState.nextUpState
        AnimatedVisibility(
            visible = nextUp != null && !isInPip && uiState.activeDrawer == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.End),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(
                    end = layoutInfo.horizontalSafePadding,
                    bottom = if (controlsVisible) 156.dp else 40.dp,
                ),
        ) {
            if (nextUp != null) {
                NextUpOverlayCard(
                    nextUp = nextUp,
                    onPlayNow = { viewModel.triggerNextUpNow() },
                    onCancel = { viewModel.cancelNextUp() },
                )
            }
        }

        // 8. Toast Banner (e.g. "Skipped Intro", "MPV fallback")
        AnimatedVisibility(
            visible = !uiState.toastMessage.isNullOrBlank() && !isInPip,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
                    } else {
                        Modifier
                    },
                )
                .padding(top = layoutInfo.verticalSafePadding + 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(SolsticeTheme.extended.glassSurface)
                    .border(1.dp, SolsticeTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(
                    text = uiState.toastMessage.orEmpty(),
                    style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = SolsticeTheme.colorScheme.onBackground,
                )
            }
        }

        // 9. Touch Lock Unlock Pill (Phone only)
        if (isTouchLocked && controlsVisible && !isInPip) {
            SolsticePrimaryPillButton(
                text = "Unlock Controls",
                icon = Icons.Rounded.LockOpen,
                onClick = { isTouchLocked = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        } else {
                            Modifier
                        },
                    )
                    .padding(bottom = 32.dp),
            )
        }

        // 10. Afterlight Cinema OSD (Top Bar + Trickplay Preview + Scrub Bar + Transport Controls)
        AnimatedVisibility(
            visible = (controlsVisible || uiState.scrubPositionMs != null) && !isTouchLocked && !isInPip && uiState.activeDrawer == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top gradient header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.85f), Color.Transparent),
                            ),
                        )
                        .then(
                            if (!layoutInfo.isTv) {
                                Modifier.windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(
                            horizontal = layoutInfo.horizontalSafePadding,
                            vertical = layoutInfo.verticalSafePadding,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onNavigateBack,
                        size = 42.dp,
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val item = uiState.playbackState.item
                        Text(
                            text = item?.name ?: "Loading…",
                            style = SolsticeTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = SolsticeTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val subtitle = listOfNotNull(
                            item?.seriesName,
                            if (item?.seasonNumber != null && item.episodeNumber != null) {
                                "S${item.seasonNumber} · E${item.episodeNumber}"
                            } else {
                                item?.productionYear?.toString()
                            },
                            if (uiState.playbackState.isCinemaIntro) "Cinema Intro" else null,
                        ).joinToString(" • ")
                        if (subtitle.isNotBlank()) {
                            Text(
                                text = subtitle,
                                style = SolsticeTheme.typography.bodyMedium,
                                color = SolsticeTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Tech badges + Quick Top Actions
                    uiState.playbackStats.resolutionLabel?.let {
                        SolsticeTechBadge(text = it)
                    }
                    if (!layoutInfo.isTv) {
                        SolsticeCircularGlassIconButton(
                            icon = Icons.Rounded.Lock,
                            contentDescription = "Lock touch controls",
                            onClick = { isTouchLocked = true },
                            size = 40.dp,
                        )
                        if (onEnterPip != null) {
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Picture in Picture",
                                onClick = onEnterPip,
                                size = 40.dp,
                            )
                        }
                    }
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.Info,
                        contentDescription = "Stats for Nerds",
                        active = uiState.showStatsForNerds,
                        onClick = { viewModel.toggleStatsForNerds() },
                        size = 40.dp,
                    )
                }

                // Bottom frosted cinema dock
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.92f)),
                            ),
                        )
                        .then(
                            if (!layoutInfo.isTv) {
                                Modifier.windowInsetsPadding(
                                    WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                                )
                            } else {
                                Modifier
                            },
                        )
                        .padding(
                            horizontal = layoutInfo.horizontalSafePadding,
                            vertical = layoutInfo.verticalSafePadding,
                        )
                        .solsticeFocusGroup(fallback = playPauseFocus),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Trickplay Thumbnail Preview Card during scrub
                    if (uiState.scrubPositionMs != null) {
                        TrickplayPreviewCard(
                            spec = uiState.trickplayPreview,
                            timestampMs = uiState.scrubPositionMs,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }

                    // Scrub Bar + Timestamps (sleek continuous cinema bar without M3 detached thumb/stop-dot)
                    val durationMs = uiState.playbackState.durationMs.coerceAtLeast(1L)
                    val displayPos = uiState.effectivePositionMs.coerceIn(0L, durationMs)
                    val progressFraction = (displayPos.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        SolsticeCinemaScrubBar(
                            progress = progressFraction,
                            onSeekFraction = { frac ->
                                viewModel.onScrubPreview((frac * durationMs).toLong())
                            },
                            onSeekFinished = { viewModel.commitScrub() },
                            trackHeight = 6.dp,
                            thumbSize = 16.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatTimestamp(displayPos),
                                style = SolsticeTheme.typography.labelLarge,
                                color = SolsticeTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "-${formatTimestamp((durationMs - displayPos).coerceAtLeast(0L))}",
                                style = SolsticeTheme.typography.labelLarge,
                                color = SolsticeTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Transport Row + Drawer Shortcuts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        // Left: Transport Controls
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (uiState.playbackState.hasPreviousInQueue) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous",
                                    onClick = { viewModel.playPrevious() },
                                    size = 42.dp,
                                )
                            }
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Replay10,
                                contentDescription = "Skip back",
                                onClick = { viewModel.skipBack() },
                                size = 44.dp,
                            )
                            MorphingPlayPauseButton(
                                isPlaying = uiState.playbackState.isPlaying,
                                onToggle = { viewModel.togglePlayPause() },
                                size = 54.dp,
                                containerColor = SolsticeTheme.colorScheme.primary,
                                contentColor = SolsticeTheme.colorScheme.onPrimary,
                                modifier = Modifier.focusRequester(playPauseFocus),
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Forward30,
                                contentDescription = "Skip forward",
                                onClick = { viewModel.skipForward() },
                                size = 44.dp,
                            )
                            if (uiState.playbackState.hasNextInQueue) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.Rounded.SkipNext,
                                    contentDescription = "Next",
                                    onClick = { viewModel.playNext() },
                                    size = 42.dp,
                                )
                            }
                        }

                        // Right: Quick Drawers (Tracks, Speed/Aspect, Chapters, Filters, Quality, External)
                        Row(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .then(
                                    if (layoutInfo.isCompactPhone) {
                                        Modifier.horizontalScroll(rememberScrollState())
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Subtitles,
                                contentDescription = "Audio & Subtitles",
                                onClick = { viewModel.openDrawer(PlayerDrawerType.TRACKS) },
                                size = 42.dp,
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Speed,
                                contentDescription = "Speed & Aspect",
                                onClick = { viewModel.openDrawer(PlayerDrawerType.SPEED_AND_SCALE) },
                                size = 42.dp,
                            )
                            if (uiState.playbackState.chapters.isNotEmpty()) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = "Chapters",
                                    onClick = { viewModel.openDrawer(PlayerDrawerType.CHAPTERS) },
                                    size = 42.dp,
                                )
                            }
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.HighQuality,
                                contentDescription = "Versions & Quality",
                                onClick = { viewModel.openDrawer(PlayerDrawerType.VERSIONS_AND_QUALITY) },
                                size = 42.dp,
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Video Filters",
                                onClick = { viewModel.openDrawer(PlayerDrawerType.FILTERS) },
                                size = 42.dp,
                            )
                            if (layoutInfo.isTv || layoutInfo.isLandscape) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.Rounded.AspectRatio,
                                    contentDescription = "Cycle aspect ratio",
                                    onClick = {
                                        val entries = VideoContentScale.entries
                                        val nextIdx = (entries.indexOf(contentScale) + 1) % entries.size
                                        viewModel.setContentScale(entries[nextIdx])
                                    },
                                    size = 42.dp,
                                )
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.Rounded.OpenInNew,
                                    contentDescription = "External Player",
                                    onClick = { viewModel.openDrawer(PlayerDrawerType.EXTERNAL_PLAYER) },
                                    size = 42.dp,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 11. Active Slide-Over Drawer (Tracks / Subtitles / Speed / Chapters / Filters / Quality / External)
        if (!isInPip) {
            VideoPlayerSideDrawer(
                uiState = uiState,
                onDismiss = { viewModel.closeDrawer() },
                onSelectAudio = { viewModel.selectAudioTrack(it) },
                onSelectSubtitle = { viewModel.selectSubtitleTrack(it) },
                onAdjustSubtitleDelay = { viewModel.adjustSubtitleDelayBy(it) },
                onResetSubtitleDelay = { viewModel.resetSubtitleDelay() },
                onOpenSubtitleSearch = { viewModel.openDrawer(PlayerDrawerType.SUBTITLE_SEARCH) },
                onSearchSubtitles = { viewModel.searchRemoteSubtitles(it) },
                onDownloadSubtitle = { viewModel.downloadRemoteSubtitle(it) },
                onSetSpeed = { viewModel.setPlaybackSpeed(it) },
                onSetScale = { viewModel.setContentScale(it) },
                onSeekChapter = { viewModel.seekTo(it) },
                onUpdateFilter = { viewModel.setVideoFilters(it) },
                onSelectMediaSource = { viewModel.selectMediaSource(it) },
                onSetMaxBitrate = { viewModel.setMaxBitrate(it) },
                onLaunchExternalPlayer = { viewModel.launchWithExternalPlayer(it) },
            )
        }
    }
}

@Composable
internal fun SolsticeCinemaScrubBar(
    progress: Float,
    onSeekFraction: (Float) -> Unit,
    onSeekFinished: () -> Unit,
    trackHeight: androidx.compose.ui.unit.Dp = 6.dp,
    thumbSize: androidx.compose.ui.unit.Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val clampedProgress = progress.coerceIn(0f, 1f)
    val accent = SolsticeTheme.colorScheme.primary
    val currentOnSeek by rememberUpdatedState(onSeekFraction)
    val currentOnFinished by rememberUpdatedState(onSeekFinished)
    BoxWithConstraints(
        modifier = modifier
            .height(34.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val widthPx = size.width.toFloat().coerceAtLeast(1f)
                    currentOnSeek((offset.x / widthPx).coerceIn(0f, 1f))
                    currentOnFinished()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        currentOnSeek((offset.x / widthPx).coerceIn(0f, 1f))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        currentOnSeek((change.position.x / widthPx).coerceIn(0f, 1f))
                    },
                    onDragEnd = { currentOnFinished() },
                    onDragCancel = { currentOnFinished() },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val travelWidth = (maxWidth - thumbSize).coerceAtLeast(0.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(trackHeight / 2))
                .background(Color.White.copy(alpha = 0.26f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clampedProgress)
                    .height(trackHeight)
                    .clip(RoundedCornerShape(trackHeight / 2))
                    .background(accent),
            )
        }
        Box(
            modifier = Modifier
                .offset(x = travelWidth * clampedProgress)
                .size(thumbSize)
                .clip(CircleShape)
                .background(accent)
                .border(2.dp, Color.Black.copy(alpha = 0.7f), CircleShape),
        )
    }
}

@Composable
private fun SkipSegmentPill(
    activeSkip: ActiveSkipSegment,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = MediaSegmentSkipController.labelFor(activeSkip.segment.type)
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SolsticePrimaryPillButton(
            text = "Skip $label",
            icon = Icons.Rounded.SkipNext,
            onClick = onSkip,
        )
        SolsticeGlassPillButton(
            text = "Hide",
            onClick = onDismiss,
        )
    }
}

@Composable
private fun NextUpOverlayCard(
    nextUp: NextUpState,
    onPlayNow: () -> Unit,
    onCancel: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .widthIn(min = 300.dp, max = 380.dp)
            .clip(shape)
            .background(extended.glassSurface, shape)
            .border(1.dp, colorScheme.primary.copy(alpha = 0.55f), shape)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = if (nextUp.isSuppressedByPassOut) {
                "Still watching? Auto-play paused"
            } else if (nextUp.isAutoPlayEnabled) {
                "Up Next in ${nextUp.remainingSeconds}s"
            } else {
                "Up Next"
            },
            style = SolsticeTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            color = colorScheme.primary,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val thumb = nextUp.nextItem.thumbImageUrl ?: nextUp.nextItem.primaryImageUrl
            if (!thumb.isNullOrBlank()) {
                AsyncImage(
                    model = thumb,
                    contentDescription = nextUp.nextItem.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 104.dp, height = 60.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = nextUp.nextItem.name,
                    style = SolsticeTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                nextUp.nextItem.episodeNumber?.let { ep ->
                    Text(
                        text = "S${nextUp.nextItem.seasonNumber ?: 1} · E$ep",
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SolsticePrimaryPillButton(
                text = "Play Now",
                icon = Icons.Rounded.PlayArrow,
                onClick = onPlayNow,
                height = 42.dp,
            )
            SolsticeGlassPillButton(
                text = "Dismiss",
                onClick = onCancel,
                height = 42.dp,
            )
        }
    }
}

@Composable
private fun TrickplayPreviewCard(
    spec: TrickplayTileSpec?,
    timestampMs: Long,
    modifier: Modifier = Modifier,
) {
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(extended.glassSurface, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (spec != null) {
            Box(
                modifier = Modifier
                    .size(width = 192.dp, height = 108.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black),
            ) {
                AsyncImage(
                    model = spec.sheetUrl,
                    contentDescription = "Preview at ${formatTimestamp(timestampMs)}",
                    contentScale = ContentScale.None,
                    alignment = Alignment.TopStart,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            translationX = -spec.cropX.toFloat()
                            translationY = -spec.cropY.toFloat()
                        },
                )
            }
        }
        Text(
            text = formatTimestamp(timestampMs),
            style = SolsticeTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = SolsticeTheme.colorScheme.primary,
        )
    }
}

@UnstableApi
private fun VideoContentScale.toMedia3ResizeMode(): Int = when (this) {
    VideoContentScale.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoContentScale.NONE -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoContentScale.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    VideoContentScale.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    VideoContentScale.FILL_WIDTH -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_WIDTH
    VideoContentScale.FILL_HEIGHT -> AspectRatioFrameLayout.RESIZE_MODE_FIXED_HEIGHT
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
