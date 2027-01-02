package app.solstice.jellyfin.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.getOrDefault
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBrandMark
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.designsystem.theme.SpaceGroteskFontFamily
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.ScreensaverPreferences
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

/**
 * ViewModel powering the in-app `AppRoute.AmbientScreensaver` destination.
 */
@HiltViewModel
class AmbientScreensaverViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    val preferences: StateFlow<AppPreferences> = settingsRepository.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AppPreferences(),
    )

    private val _items = MutableStateFlow<List<MediaItem>>(emptyList())
    val items: StateFlow<List<MediaItem>> = _items.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _items.value = settingsRepository.getScreensaverItems(limit = 40).getOrDefault(emptyList())
        }
    }
}

/**
 * Turnkey NavHost route composable for `AppRoute.AmbientScreensaver`.
 */
@Composable
fun AmbientScreensaverRoute(
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AmbientScreensaverViewModel = hiltViewModel(),
) {
    val prefs by viewModel.preferences.collectAsState()
    val items by viewModel.items.collectAsState()

    AmbientScreensaverScreen(
        items = items,
        preferences = prefs.screensaver,
        showLogos = prefs.showLogos,
        onWake = onWake,
        modifier = modifier,
    )
}

/**
 * Shared cinema-grade Ambient Screensaver rendered identically by BOTH:
 * - In-App Idle Screensaver (`AppRoute.AmbientScreensaver`)
 * - Android OS Daydream (`AmbientDreamService` on Android TV & docked Android Phones)
 *
 * Features Wholphin + Afterlight parity:
 * - Ken Burns slow zoom (`1.0x -> 1.12x`) + gentle focal drift
 * - Smooth `2500ms` crossfade between filtered library backdrops/photos
 * - Age rating & media type filtering from [ScreensaverPreferences]
 * - Configurable screen dimming overlay (`dimEnabled`, `dimPercent`)
 * - Floating `Space Grotesk` tabular clock + ClearLogo (fallback display title) + metadata
 * - Instant wake on any D-pad key press or touch tap!
 */
@Composable
fun AmbientScreensaverScreen(
    items: List<MediaItem>,
    preferences: ScreensaverPreferences,
    onWake: () -> Unit,
    modifier: Modifier = Modifier,
    showLogos: Boolean = true,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val focusRequester = remember { FocusRequester() }

    val filteredItems = remember(items, preferences.includeTypes, preferences.maxAgeRating) {
        filterScreensaverItems(items = items, preferences = preferences)
    }

    var currentIndex by remember(filteredItems) { mutableIntStateOf(0) }
    var currentClock by remember { mutableStateOf(formatCurrentTime()) }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    // Live clock updater
    LaunchedEffect(preferences.showClock) {
        if (!preferences.showClock) return@LaunchedEffect
        while (true) {
            currentClock = formatCurrentTime()
            delay(15_000L)
        }
    }

    // Slide rotation loop
    val slideDurationMs = preferences.slideDurationMs.coerceIn(5_000L, 180_000L)
    LaunchedEffect(filteredItems, slideDurationMs) {
        if (filteredItems.size <= 1) return@LaunchedEffect
        while (true) {
            delay(slideDurationMs)
            currentIndex = (currentIndex + 1) % filteredItems.size
        }
    }

    val activeItem = filteredItems.getOrNull(currentIndex)
    val dimAlpha = if (preferences.dimEnabled) {
        (preferences.dimPercent.coerceIn(0, 95) / 100f)
    } else {
        0f
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B0F))
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    onWake()
                    true
                } else {
                    false
                }
            }
            .pointerInput(onWake) {
                detectTapGestures(onTap = { onWake() })
            },
    ) {
        if (activeItem != null) {
            AnimatedContent(
                targetState = activeItem,
                transitionSpec = {
                    fadeIn(tween(durationMillis = CROSSFADE_DURATION_MS)) togetherWith
                        fadeOut(tween(durationMillis = CROSSFADE_DURATION_MS))
                },
                contentKey = { it.id },
                label = "AmbientSlideCrossfade",
                modifier = Modifier.fillMaxSize(),
            ) { slideItem ->
                AmbientArtworkSlide(
                    item = slideItem,
                    animateKenBurns = preferences.animateKenBurns,
                    slideDurationMs = slideDurationMs,
                    slideIndex = currentIndex,
                )
            }
        } else {
            AmbientSolsticeHorizonFallback(animate = preferences.animateKenBurns)
        }

        // Atmospheric bottom-left & top-right readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0x6607080A),
                        0.32f to Color.Transparent,
                        0.68f to Color(0x4D07080A),
                        1f to Color(0xE60A0B0F),
                    ),
                ),
        )

        // Configurable screen dimming layer (OLED burn-in & dark room protection)
        if (dimAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = dimAlpha)),
            )
        }

        // Floating Space Grotesk tabular clock (top-right safe area)
        if (preferences.showClock) {
            Text(
                text = currentClock,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (layoutInfo.isTv) 44.sp else 32.sp,
                letterSpacing = (-0.03).sp,
                color = Color(0xFFF7F8FA).copy(alpha = 0.92f),
                style = SolsticeTheme.typography.labelLarge,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier.windowInsetsPadding(
                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.End),
                            )
                        } else {
                            Modifier
                        },
                    )
                    .padding(
                        horizontal = layoutInfo.horizontalSafePadding,
                        vertical = layoutInfo.verticalSafePadding,
                    ),
            )
        }

        // Bottom-left ClearLogo / Title + Year / Genre metadata
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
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
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (activeItem != null) {
                    val eyebrowText = buildList {
                        activeItem.productionYear?.let { add(it.toString()) }
                        activeItem.officialRating?.takeIf { it.isNotBlank() }?.let { add(it) }
                        addAll(activeItem.genres.take(2))
                    }.joinToString(" · ")

                    if (eyebrowText.isNotBlank()) {
                        ProjectorBeamEyebrow(text = eyebrowText)
                    }

                    if (showLogos && !activeItem.logoImageUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = activeItem.logoImageUrl,
                            contentDescription = activeItem.name,
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.CenterStart,
                            modifier = Modifier
                                .widthIn(max = if (layoutInfo.isTv) 420.dp else 260.dp)
                                .heightIn(max = if (layoutInfo.isTv) 128.dp else 84.dp),
                        )
                    } else {
                        Text(
                            text = activeItem.name,
                            style = SolsticeTheme.typography.displayMedium,
                            color = Color(0xFFF7F8FA),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    activeItem.tagline?.takeIf { it.isNotBlank() }?.let { tagline ->
                        Text(
                            text = tagline,
                            style = SolsticeTheme.typography.bodyLarge,
                            color = Color(0xFFB4B9C9),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    ProjectorBeamEyebrow(text = "AMBIENT CINEMA")
                    Spacer(modifier = Modifier.height(4.dp))
                    SolsticeBrandMark(
                        showWordmark = true,
                        iconSize = if (layoutInfo.isTv) 44.dp else 34.dp,
                        wordmarkSizeSp = if (layoutInfo.isTv) 34f else 26f,
                    )
                }
            }

            if (activeItem != null) {
                SolsticeBrandMark(
                    showWordmark = layoutInfo.isTv,
                    iconSize = 24.dp,
                    wordmarkSizeSp = 18f,
                    modifier = Modifier.padding(start = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun AmbientArtworkSlide(
    item: MediaItem,
    animateKenBurns: Boolean,
    slideDurationMs: Long,
    slideIndex: Int,
) {
    val artworkUrl = item.backdropImageUrl ?: item.thumbImageUrl ?: item.primaryImageUrl
    val transition = rememberInfiniteTransition(label = "KenBurns_${item.id}")

    val progress by if (animateKenBurns) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = slideDurationMs.toInt().coerceAtLeast(10_000),
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "KenBurnsProgress",
        )
    } else {
        remember { mutableStateOf(0f) }
    }

    val direction = if (slideIndex % 2 == 0) 1f else -1f
    val scale = 1.0f + (0.12f * progress)
    val panX = direction * (28f * progress)
    val panY = -direction * (14f * progress)

    AsyncImage(
        model = artworkUrl,
        contentDescription = item.name,
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                translationX = panX
                translationY = panY
            },
    )
}

@Composable
private fun AmbientSolsticeHorizonFallback(animate: Boolean) {
    val colorScheme = SolsticeTheme.colorScheme
    val transition = rememberInfiniteTransition(label = "HorizonBreath")
    val phase by if (animate) {
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "HorizonPhase",
        )
    } else {
        remember { mutableStateOf(0.5f) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        colorScheme.primary.copy(alpha = 0.16f + (0.08f * phase)),
                        colorScheme.secondary.copy(alpha = 0.10f),
                        Color(0xFF0A0B0F),
                    ),
                    center = Offset(
                        x = 900f + (240f * phase),
                        y = 420f - (80f * phase),
                    ),
                    radius = 1200f,
                ),
            ),
    )
}

internal fun filterScreensaverItems(
    items: List<MediaItem>,
    preferences: ScreensaverPreferences,
): List<MediaItem> =
    items.filter { item ->
        val hasVisual = !item.backdropImageUrl.isNullOrBlank() ||
            !item.thumbImageUrl.isNullOrBlank() ||
            !item.primaryImageUrl.isNullOrBlank()
        if (!hasVisual) return@filter false

        val matchesType = preferences.includeTypes.isEmpty() || item.type in preferences.includeTypes
        if (!matchesType) return@filter false

        val maxAge = preferences.maxAgeRating
        if (maxAge < 0) return@filter true

        val itemAge = parseOfficialRatingMinAge(item.officialRating)
        itemAge == null || itemAge <= maxAge
    }

internal fun parseOfficialRatingMinAge(officialRating: String?): Int? {
    val normalized = officialRating?.trim()?.uppercase() ?: return null
    if (normalized.isEmpty()) return null
    return when {
        normalized in setOf("G", "TV-G", "TV-Y", "U", "ALL", "APPROVED") -> 0
        normalized in setOf("TV-Y7", "TV-Y7-FV") -> 7
        normalized in setOf("PG", "TV-PG") -> 10
        normalized in setOf("PG-13", "12", "12A") -> 13
        normalized in setOf("TV-14", "14", "14A") -> 14
        normalized in setOf("15", "16", "M") -> 16
        normalized in setOf("R", "TV-MA", "18", "NC-17", "X", "MA15+") -> 18
        else -> Regex("""(\d+)""").find(normalized)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }
}

private fun formatCurrentTime(): String =
    DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())

private const val CROSSFADE_DURATION_MS = 2_500
