package app.solstice.jellyfin.feature.discover

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePersonCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrSeasonInfo
import coil3.compose.AsyncImage
import java.util.Locale

/**
 * Full-bleed TMDB / Seerr media detail screen with dynamic ambient glow, Rotten Tomatoes & TMDB
 * scores, Request HD / Request 4K / Advanced Request sheet, Cancel Request, Blocklist, Seasons,
 * Cast & Crew, Similar, and Recommended shelves.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeerrDetailScreen(
    tmdbId: Int,
    mediaType: SeerrMediaType,
    onNavigateBack: () -> Unit = {},
    onOpenInJellyfin: (jellyfinItemId: String) -> Unit = {},
    onOpenSeerrDetail: (tmdbId: Int, mediaType: SeerrMediaType) -> Unit = { _, _ -> },
    onOpenPerson: (personId: String, name: String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier,
    viewModel: SeerrDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val primaryActionFocus = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var isHeroFocused by remember { mutableStateOf(true) }

    LaunchedEffect(tmdbId, mediaType) {
        viewModel.load(tmdbId, mediaType)
    }

    val details = uiState.details
    val backdropUrl = details?.item?.backdropUrl ?: details?.item?.posterUrl
    val ambientColor = rememberAmbientGlowColor(
        imageUrl = backdropUrl,
        fallbackColor = SolsticePalette.TileOrchid,
        enabled = uiState.ambientBackdropGlow,
    )

    LaunchedEffect(details != null) {
        if (details != null && layoutInfo.isTv) {
            isHeroFocused = true
            listState.scrollToItem(0, 0)
            runCatching { primaryActionFocus.requestFocus() }
        }
    }

    LaunchedEffect(layoutInfo.isTv, isHeroFocused) {
        if (
            layoutInfo.isTv &&
            isHeroFocused &&
            (listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        ) {
            listState.animateScrollToItem(0, 0)
        }
    }

    val safeH = layoutInfo.horizontalSafePadding
    val safeV = layoutInfo.verticalSafePadding

    SolsticeAmbientCanvas(
        modifier = modifier.fillMaxSize(),
        glowColor = ambientColor,
        glowAlpha = 0.22f,
        enabled = uiState.ambientBackdropGlow,
    ) {
        ProvideSolsticePivotScroll(
            parentFraction = 0.26f,
            shouldPinToTop = { _, _, _ -> layoutInfo.isTv && isHeroFocused },
            pinnedScrollDistance = {
                if (listState.firstVisibleItemIndex == 0) -listState.firstVisibleItemScrollOffset.toFloat() else 0f
            },
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!layoutInfo.isTv) {
                            Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        } else {
                            Modifier
                        },
                    ),
                contentPadding = PaddingValues(bottom = safeV + 36.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                when {
                    uiState.isLoading && details == null -> {
                        item(key = "seerr_loading") {
                            Column(
                                modifier = Modifier.padding(horizontal = safeH, vertical = safeV),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = onNavigateBack,
                                    size = 44.dp,
                                )
                                SolsticeShimmerBox(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(260.dp),
                                    shape = RoundedCornerShape(20.dp),
                                )
                                SolsticePosterRowSkeleton()
                            }
                        }
                    }

                    uiState.errorMessage != null && details == null -> {
                        item(key = "seerr_error") {
                            Column(
                                modifier = Modifier.padding(horizontal = safeH, vertical = safeV),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                SolsticeCircularGlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    onClick = onNavigateBack,
                                    size = 44.dp,
                                )
                                SolsticeErrorBanner(
                                    title = "Unable to load Seerr details",
                                    message = uiState.errorMessage.orEmpty(),
                                    onRetry = { viewModel.load(tmdbId, mediaType, force = true) },
                                )
                            }
                        }
                    }

                    details != null -> {
                        // Hero Backdrop + Metadata + Actions
                        item(key = "seerr_hero") {
                            Box(modifier = Modifier.onFocusChanged { isHeroFocused = it.hasFocus }) {
                                SeerrDetailHeroStage(
                                    details = details,
                                    isSubmitting = uiState.isSubmittingAction,
                                    feedbackMessage = uiState.feedbackMessage,
                                    feedbackIsError = uiState.feedbackIsError,
                                    primaryFocus = primaryActionFocus,
                                    onNavigateBack = onNavigateBack,
                                    onOpenInJellyfin = onOpenInJellyfin,
                                    onRequestHd = { viewModel.submitQuickRequest(is4k = false) },
                                    onRequest4k = { viewModel.submitQuickRequest(is4k = true) },
                                    onOpenAdvanced = { viewModel.openAdvancedRequestSheet(is4k = false) },
                                    onCancelRequest = viewModel::cancelRequest,
                                    onToggleBlocklist = viewModel::toggleBlocklist,
                                    onRetry = { viewModel.load(tmdbId, mediaType, force = true) },
                                    onDismissFeedback = viewModel::dismissFeedback,
                                )
                            }
                        }

                        // Seasons Row (for TV)
                        if (details.seasons.isNotEmpty()) {
                            item(key = "seerr_seasons") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Seasons",
                                        countText = "${details.seasons.size}",
                                        modifier = Modifier.padding(horizontal = safeH),
                                    )
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .solsticeFocusGroup(),
                                        contentPadding = PaddingValues(horizontal = safeH),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(details.seasons, key = { "season_${it.seasonNumber}" }) { season ->
                                            SeerrSeasonChipCard(season = season)
                                        }
                                    }
                                }
                            }
                        }

                        // Cast & Crew Rail
                        if (details.cast.isNotEmpty()) {
                            item(key = "seerr_cast") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Cast & Crew",
                                        countText = "${details.cast.size}",
                                        modifier = Modifier.padding(horizontal = safeH),
                                    )
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .solsticeFocusGroup(),
                                        contentPadding = PaddingValues(horizontal = safeH),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        items(details.cast, key = { "cast_${it.id}_${it.name}" }) { credit ->
                                            SolsticePersonCard(
                                                name = credit.name,
                                                role = credit.role,
                                                imageUrl = credit.imageUrl,
                                                onClick = { onOpenPerson(credit.id, credit.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Similar Shelf
                        if (details.similar.isNotEmpty()) {
                            item(key = "seerr_similar") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Similar Titles",
                                        modifier = Modifier.padding(horizontal = safeH),
                                    )
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .solsticeFocusGroup(),
                                        contentPadding = PaddingValues(horizontal = safeH),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                    ) {
                                        items(details.similar, key = { "sim_${it.mediaType}_${it.tmdbId}" }) { item ->
                                            DiscoverPosterCard(
                                                item = item,
                                                cardWidth = if (layoutInfo.isTv) 144.dp else 124.dp,
                                                onClick = { onOpenSeerrDetail(item.tmdbId, item.mediaType) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Recommended Shelf
                        if (details.recommended.isNotEmpty()) {
                            item(key = "seerr_recommended") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Recommended",
                                        modifier = Modifier.padding(horizontal = safeH),
                                    )
                                    LazyRow(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .solsticeFocusGroup(),
                                        contentPadding = PaddingValues(horizontal = safeH),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                    ) {
                                        items(details.recommended, key = { "rec_${it.mediaType}_${it.tmdbId}" }) { item ->
                                            DiscoverPosterCard(
                                                item = item,
                                                cardWidth = if (layoutInfo.isTv) 144.dp else 124.dp,
                                                onClick = { onOpenSeerrDetail(item.tmdbId, item.mediaType) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showAdvancedRequestSheet && details != null) {
        AdvancedRequestDialog(
            details = details,
            arrServers = uiState.arrServers,
            initialIs4k = uiState.initialRequestIs4k,
            isSubmitting = uiState.isSubmittingAction,
            onSubmit = viewModel::submitRequest,
            onDismiss = viewModel::dismissAdvancedRequestSheet,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeerrDetailHeroStage(
    details: SeerrMediaDetails,
    isSubmitting: Boolean,
    feedbackMessage: String?,
    feedbackIsError: Boolean,
    primaryFocus: FocusRequester,
    onNavigateBack: () -> Unit,
    onOpenInJellyfin: (String) -> Unit,
    onRequestHd: () -> Unit,
    onRequest4k: () -> Unit,
    onOpenAdvanced: () -> Unit,
    onCancelRequest: (Int) -> Unit,
    onToggleBlocklist: () -> Unit,
    onRetry: () -> Unit,
    onDismissFeedback: () -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val item = details.item
    val safeH = layoutInfo.horizontalSafePadding
    val safeV = layoutInfo.verticalSafePadding
    val (statusLabel, statusColor) = seerrStatusPresentation(item.status)
    val cancellableRequest = details.requests.firstOrNull { it.canCancel || details.canManageRequests }

    Box(modifier = Modifier.fillMaxWidth()) {
        // Full-bleed TMDB backdrop with atmospheric triple scrim
        if (!item.backdropUrl.isNullOrBlank()) {
            AsyncImage(
                model = item.backdropUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (layoutInfo.isTv) 380.dp else 320.dp),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (layoutInfo.isTv) 380.dp else 320.dp)
                .background(
                    Brush.verticalGradient(
                        0.0f to extended.scrimHeroStart.copy(alpha = 0.65f),
                        0.45f to extended.scrimHeroStart.copy(alpha = 0.35f),
                        0.88f to colorScheme.background.copy(alpha = 0.94f),
                        1.0f to colorScheme.background,
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = safeH, vertical = safeV),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SolsticeCircularGlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onNavigateBack,
                    size = 44.dp,
                )
                SolsticeCircularGlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Refresh details",
                    onClick = onRetry,
                    size = 44.dp,
                )
            }

            Spacer(modifier = Modifier.height(if (layoutInfo.isTv) 72.dp else 44.dp))

            ProjectorBeamEyebrow(
                text = if (item.mediaType == SeerrMediaType.TV) "DISCOVER SERIES" else "DISCOVER MOVIE",
                accentColor = SolsticePalette.TileOrchid,
            )

            Text(
                text = item.title,
                style = SolsticeTheme.typography.displayMedium,
                color = colorScheme.onBackground,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (!details.tagline.isNullOrBlank()) {
                Text(
                    text = details.tagline.orEmpty(),
                    style = SolsticeTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = colorScheme.onSurfaceVariant,
                )
            }

            // Ratings & Status Badge Strip
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeTechBadge(text = statusLabel, accentColor = statusColor)
                item.releaseDate?.take(4)?.let { SolsticeTechBadge(text = it) }
                details.runtimeMinutes?.takeIf { it > 0 }?.let { mins ->
                    SolsticeTechBadge(text = "${mins}m")
                }
                item.voteAverage?.takeIf { it > 0f }?.let { rating ->
                    SolsticeTechBadge(
                        text = "★ ${String.format(Locale.US, "%.1f", rating)} TMDB",
                        accentColor = extended.warning,
                    )
                }
                details.rottenTomatoesCriticScore?.let { rt ->
                    SolsticeTechBadge(text = "RT Critics $rt%", accentColor = SolsticePalette.TileRose)
                }
                details.rottenTomatoesAudienceScore?.let { aud ->
                    SolsticeTechBadge(text = "RT Audience $aud%", accentColor = SolsticePalette.TileLime)
                }
                item.genreNames.take(4).forEach { genre ->
                    SolsticeTechBadge(text = genre)
                }
            }

            if (!item.overview.isNullOrBlank()) {
                Text(
                    text = item.overview.orEmpty(),
                    style = SolsticeTheme.typography.bodyLarge,
                    color = colorScheme.onSurface.copy(alpha = 0.92f),
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Feedback Banner
            if (!feedbackMessage.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (feedbackIsError) colorScheme.errorContainer else colorScheme.primaryContainer)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = feedbackMessage,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = if (feedbackIsError) colorScheme.onErrorContainer else colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    SolsticeCircularGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        onClick = onDismissFeedback,
                        size = 32.dp,
                    )
                }
            }

            // Action Row: Go to Jellyfin / Request HD / Request 4K / Advanced / Cancel / Blocklist
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(fallback = primaryFocus),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val jellyfinId = item.jellyfinMediaId
                if (!jellyfinId.isNullOrBlank()) {
                    SolsticePrimaryPillButton(
                        text = "Go to Jellyfin",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = { onOpenInJellyfin(jellyfinId) },
                        modifier = Modifier.focusRequester(primaryFocus),
                    )
                }

                if (details.canRequest && !details.isBlocklisted) {
                    SolsticePrimaryPillButton(
                        text = if (isSubmitting) "Requesting..." else "Request HD",
                        icon = Icons.Rounded.Download,
                        enabled = !isSubmitting,
                        onClick = onRequestHd,
                        modifier = if (jellyfinId.isNullOrBlank()) Modifier.focusRequester(primaryFocus) else Modifier,
                    )
                }

                if (details.canRequest4k && !details.isBlocklisted) {
                    SolsticeGlassPillButton(
                        text = "Request 4K",
                        icon = Icons.Rounded.Download,
                        enabled = !isSubmitting,
                        onClick = onRequest4k,
                    )
                }

                if (details.canRequestAdvanced || item.mediaType == SeerrMediaType.TV) {
                    SolsticeGlassPillButton(
                        text = "Advanced Request",
                        icon = Icons.Rounded.Tune,
                        enabled = !isSubmitting,
                        onClick = onOpenAdvanced,
                    )
                }

                if (cancellableRequest != null) {
                    SolsticeGlassPillButton(
                        text = "Cancel Request",
                        icon = Icons.Rounded.Cancel,
                        enabled = !isSubmitting,
                        onClick = { onCancelRequest(cancellableRequest.id) },
                    )
                }

                SolsticeGlassPillButton(
                    text = if (details.isBlocklisted) "Remove Blocklist" else "Blocklist",
                    icon = Icons.Rounded.Block,
                    enabled = !isSubmitting,
                    active = details.isBlocklisted,
                    onClick = onToggleBlocklist,
                )
            }
        }
    }
}

@Composable
private fun SeerrSeasonChipCard(season: SeerrSeasonInfo) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val (statusLabel, statusColor) = seerrStatusPresentation(season.status)
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(168.dp)
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = season.name.ifBlank { if (season.seasonNumber == 0) "Specials" else "Season ${season.seasonNumber}" },
            style = SolsticeTheme.typography.titleMedium,
            color = colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${season.episodeCount} episodes" + (season.airDate?.take(4)?.let { " · $it" }.orEmpty()),
            style = SolsticeTheme.typography.labelMedium,
            color = colorScheme.onSurfaceVariant,
        )
        SolsticeTechBadge(text = statusLabel, accentColor = statusColor)
    }
}
