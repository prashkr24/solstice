package app.solstice.jellyfin.feature.player

import android.view.KeyEvent as AndroidKeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.MorphingPlayPauseButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.VideoFilterConfig
import coil3.compose.AsyncImage

@Composable
fun PhotoSlideshowRoute(
    folderId: String,
    startItemId: String? = null,
    autoPlay: Boolean = false,
    onNavigateBack: () -> Unit,
    onPlayVideoItem: (String) -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: PhotoSlideshowViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(folderId, startItemId, autoPlay) {
        viewModel.loadFolder(folderId = folderId, startItemId = startItemId, autoPlay = autoPlay)
    }

    PhotoSlideshowScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onNext = viewModel::nextPhoto,
        onPrevious = viewModel::previousPhoto,
        onToggleSlideshow = viewModel::toggleSlideshow,
        onRotate = viewModel::rotateClockwise,
        onToggleFilterDrawer = { viewModel.toggleFilterDrawer() },
        onUpdateFilter = viewModel::updateFilter,
        onResetFilter = viewModel::resetFilter,
        onPlayVideoItem = onPlayVideoItem,
        modifier = modifier,
    )
}

@Composable
fun PhotoSlideshowScreen(
    uiState: PhotoSlideshowUiState,
    onNavigateBack: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleSlideshow: () -> Unit,
    onRotate: () -> Unit,
    onToggleFilterDrawer: () -> Unit,
    onUpdateFilter: (VideoFilterConfig, Boolean) -> Unit,
    onResetFilter: () -> Unit,
    onPlayVideoItem: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    var chromeVisible by remember { mutableStateOf(true) }
    var dragAccumulator by remember { mutableFloatStateOf(0f) }

    BackHandler {
        if (uiState.showFilterDrawer) {
            onToggleFilterDrawer()
        } else {
            onNavigateBack()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (keyEvent.nativeKeyEvent.keyCode) {
                    AndroidKeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!uiState.showFilterDrawer) {
                            onNext()
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!uiState.showFilterDrawer) {
                            onPrevious()
                            true
                        } else {
                            false
                        }
                    }
                    AndroidKeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                        onToggleSlideshow()
                        true
                    }
                    AndroidKeyEvent.KEYCODE_DPAD_CENTER, AndroidKeyEvent.KEYCODE_ENTER -> {
                        if (!uiState.showFilterDrawer) {
                            chromeVisible = !chromeVisible
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { chromeVisible = !chromeVisible })
            }
            .pointerInput(uiState.photos.size) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulator = 0f },
                    onHorizontalDrag = { _, dragAmount -> dragAccumulator += dragAmount },
                    onDragEnd = {
                        if (dragAccumulator < -90f) onNext()
                        else if (dragAccumulator > 90f) onPrevious()
                        dragAccumulator = 0f
                    },
                )
            },
    ) {
        when {
            uiState.isLoading -> {
                CircularProgressIndicator(
                    color = SolsticeTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            uiState.currentPhoto == null -> {
                SolsticeEmptyState(
                    title = "No Photos Found",
                    message = uiState.errorMessage ?: "This photo album is currently empty.",
                    icon = Icons.Rounded.PhotoLibrary,
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
            else -> {
                val photo = uiState.currentPhoto!!
                val colorFilter = remember(uiState.activeFilter) {
                    buildPhotoColorFilter(uiState.activeFilter)
                }

                Crossfade(
                    targetState = photo,
                    label = "PhotoSlideshowCrossfade",
                    modifier = Modifier.fillMaxSize(),
                ) { current ->
                    AsyncImage(
                        model = current.fullResolutionUrl ?: current.thumbnailUrl,
                        contentDescription = current.name,
                        contentScale = ContentScale.Fit,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                rotationZ = uiState.activeFilter.rotationDegrees.toFloat()
                            },
                    )
                }

                if (photo.isVideo) {
                    SolsticePrimaryPillButton(
                        text = "Play Home Video",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = { onPlayVideoItem(photo.id) },
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                // Top & bottom translucent chrome
                AnimatedVisibility(
                    visible = chromeVisible && !uiState.showFilterDrawer,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent),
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
                                Text(
                                    text = photo.name,
                                    style = SolsticeTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = SolsticeTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val meta = listOfNotNull(
                                    "${uiState.currentIndex + 1} / ${uiState.photos.size}",
                                    if (photo.width != null && photo.height != null) "${photo.width}×${photo.height}" else null,
                                    photo.cameraModel,
                                ).joinToString(" • ")
                                Text(
                                    text = meta,
                                    style = SolsticeTheme.typography.labelMedium,
                                    color = SolsticeTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.RotateRight,
                                contentDescription = "Rotate 90 degrees",
                                onClick = onRotate,
                                size = 42.dp,
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.Rounded.Tune,
                                contentDescription = "Color & Rotation Filters",
                                active = !uiState.activeFilter.isIdentity,
                                onClick = onToggleFilterDrawer,
                                size = 42.dp,
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)),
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
                                ),
                            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SolsticeCircularGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous photo",
                                onClick = onPrevious,
                                size = 48.dp,
                            )
                            MorphingPlayPauseButton(
                                isPlaying = uiState.isSlideshowPlaying,
                                onToggle = onToggleSlideshow,
                                size = 56.dp,
                                containerColor = SolsticeTheme.colorScheme.primary,
                                contentColor = SolsticeTheme.colorScheme.onPrimary,
                            )
                            SolsticeCircularGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next photo",
                                onClick = onNext,
                                size = 48.dp,
                            )
                        }
                    }
                }

                // Live Photo Color & Rotation Filter Panel
                AnimatedVisibility(
                    visible = uiState.showFilterDrawer,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    PhotoFilterDrawer(
                        filter = uiState.activeFilter,
                        onUpdate = onUpdateFilter,
                        onReset = onResetFilter,
                        onDismiss = onToggleFilterDrawer,
                    )
                }
            }
        }
    }
}

@Composable
private fun PhotoFilterDrawer(
    filter: VideoFilterConfig,
    onUpdate: (VideoFilterConfig, Boolean) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp)

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(360.dp)
                .clip(shape)
                .background(colorScheme.surface, shape)
                .border(1.dp, extended.glassBorder, shape)
                .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Photo Filters",
                    style = SolsticeTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = colorScheme.onBackground,
                )
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    size = 38.dp,
                )
            }

            PhotoFilterSlider("Brightness", filter.brightness, -0.5f..0.5f) {
                onUpdate(filter.copy(brightness = it), false)
            }
            PhotoFilterSlider("Contrast", filter.contrast, 0.5f..1.5f) {
                onUpdate(filter.copy(contrast = it), false)
            }
            PhotoFilterSlider("Saturation", filter.saturation, 0f..2f) {
                onUpdate(filter.copy(saturation = it), false)
            }
            PhotoFilterSlider("Red Channel", filter.redScale, 0.5f..1.5f) {
                onUpdate(filter.copy(redScale = it), false)
            }
            PhotoFilterSlider("Blue Channel", filter.blueScale, 0.5f..1.5f) {
                onUpdate(filter.copy(blueScale = it), false)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeGlassPillButton(
                    text = "Apply to Album",
                    onClick = { onUpdate(filter, true) },
                    height = 40.dp,
                )
                SolsticeGlassPillButton(
                    text = "Reset",
                    onClick = onReset,
                    height = 40.dp,
                )
            }
        }
    }
}

@Composable
private fun PhotoFilterSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = SolsticeTheme.typography.labelLarge, color = SolsticeTheme.colorScheme.onSurface)
            Text("%.2f".format(value), style = SolsticeTheme.typography.labelMedium, color = SolsticeTheme.colorScheme.primary)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = SolsticeTheme.colorScheme.primary,
                activeTrackColor = SolsticeTheme.colorScheme.primary,
            ),
        )
    }
}

private fun buildPhotoColorFilter(filter: VideoFilterConfig): ColorFilter? {
    if (filter.isIdentity) return null
    val satMatrix = ColorMatrix().apply { setToSaturation(filter.saturation.coerceIn(0f, 2f)) }
    val c = filter.contrast.coerceIn(0.2f, 2f)
    val b = filter.brightness.coerceIn(-1f, 1f) * 255f
    val translate = (-0.5f * c + 0.5f) * 255f + b
    val scaleAndBias = ColorMatrix(
        floatArrayOf(
            c * filter.redScale, 0f, 0f, 0f, translate,
            0f, c * filter.greenScale, 0f, 0f, translate,
            0f, 0f, c * filter.blueScale, 0f, translate,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
    satMatrix.timesAssign(scaleAndBias)
    return ColorFilter.colorMatrix(satMatrix)
}
