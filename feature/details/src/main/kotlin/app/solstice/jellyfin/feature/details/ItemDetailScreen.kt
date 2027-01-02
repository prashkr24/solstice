package app.solstice.jellyfin.feature.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Hd
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.ProjectorBeamEyebrow
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePersonCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.components.SolsticeTechBadge
import app.solstice.jellyfin.core.designsystem.components.formatEpisodeCode
import app.solstice.jellyfin.core.designsystem.components.formatRemainingRuntime
import app.solstice.jellyfin.core.designsystem.components.formatSolsticeRuntime
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.core.model.TrailerInfo
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemDetailScreen(
    itemId: String,
    itemType: MediaType = MediaType.MOVIE,
    onPlayItem: (
        itemId: String,
        startPositionMs: Long?,
        mediaSourceId: String?,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ) -> Unit,
    onOpenMusicPlayer: (itemId: String?, albumId: String?, shuffle: Boolean) -> Unit = { _, _, _ -> },
    onOpenItemDetail: (itemId: String, itemType: MediaType) -> Unit = { _, _ -> },
    onOpenSeriesOverview: (seriesId: String, seasonId: String?) -> Unit = { _, _ -> },
    onOpenPersonDetail: (personId: String, personName: String?) -> Unit = { _, _ -> },
    onOpenCollection: (collectionId: String, title: String) -> Unit = { _, _ -> },
    onOpenSeerrDetail: (tmdbId: Int, mediaType: SeerrMediaType) -> Unit = { _, _ -> },
    onThemeSongUrlChanged: (url: String?, volume: ThemeSongVolume) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    viewModel: ItemDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(itemId, itemType) {
        viewModel.load(itemId, itemType)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val context = LocalContext.current

    var expandSynopsis by remember(itemId) { mutableStateOf(false) }
    var showMoreSheet by remember { mutableStateOf(false) }
    var showVersionPicker by remember { mutableStateOf(false) }
    var showAudioPicker by remember { mutableStateOf(false) }
    var showSubtitlePicker by remember { mutableStateOf(false) }
    var showTrailerPicker by remember { mutableStateOf(false) }
    var showMediaInfo by remember { mutableStateOf(false) }
    var showPlaylistModal by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val primaryActionFocus = remember { FocusRequester() }
    val detailListState = rememberLazyListState()
    var isHeroFocused by remember { mutableStateOf(true) }

    // Theme song lifecycle hook: plays subtle theme audio respecting ThemeSongVolume and stops cleanly on exit
    LaunchedEffect(state.activeThemeSongUrl, state.appearance.playThemeSongs) {
        onThemeSongUrlChanged(state.activeThemeSongUrl, state.appearance.playThemeSongs)
    }
    DisposableEffect(Unit) {
        onDispose {
            onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
        }
    }

    LaunchedEffect(state.deletedSuccessfully) {
        if (state.deletedSuccessfully) onBack()
    }

    LaunchedEffect(state.snackbarMessage) {
        if (state.snackbarMessage != null) {
            delay(2800L)
            viewModel.consumeSnackbar()
        }
    }

    val item = state.item
    val bundle = state.bundle
    val backdropUrl = item?.backdropImageUrl ?: item?.thumbImageUrl ?: item?.primaryImageUrl
    val ambientColor = rememberAmbientGlowColor(
        imageUrl = backdropUrl,
        enabled = state.appearance.ambientBackdropGlow,
    )

    LaunchedEffect(item?.id) {
        if (item != null && layoutInfo.isTv) {
            isHeroFocused = true
            detailListState.scrollToItem(0, 0)
            runCatching { primaryActionFocus.requestFocus() }
        }
    }

    LaunchedEffect(layoutInfo.isTv, isHeroFocused) {
        if (
            layoutInfo.isTv &&
            isHeroFocused &&
            (detailListState.firstVisibleItemIndex > 0 || detailListState.firstVisibleItemScrollOffset > 0)
        ) {
            detailListState.animateScrollToItem(0, 0)
        }
    }

    val playTrailer: (TrailerInfo) -> Unit = { trailer ->
        onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
        if (trailer.isLocal && !trailer.localItemId.isNullOrBlank()) {
            onPlayItem(trailer.localItemId!!, 0L, null, null, null)
        } else if (!trailer.url.isNullOrBlank()) {
            launchRemoteTrailer(context, trailer.url!!, state.appearance.trailerAppComponent)
        }
    }

    val statusTopInset = if (!layoutInfo.isTv) {
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues().calculateTopPadding()
    } else {
        0.dp
    }
    val navBottomInset = if (!layoutInfo.isTv) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    SolsticeAmbientCanvas(
        glowColor = ambientColor,
        enabled = state.appearance.ambientBackdropGlow,
    ) {
        when {
            state.isLoading && bundle == null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                        .padding(
                            horizontal = layoutInfo.horizontalSafePadding,
                            vertical = layoutInfo.verticalSafePadding + 24.dp,
                        ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    SolsticeShimmerBox(
                        modifier = Modifier.fillMaxWidth().height(if (layoutInfo.isTv) 320.dp else 240.dp),
                        shape = RoundedCornerShape(20.dp),
                    )
                    SolsticePosterRowSkeleton(itemCount = layoutInfo.posterGridColumns)
                }
            }

            state.errorMessage != null && bundle == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
                        .padding(layoutInfo.horizontalSafePadding),
                    contentAlignment = Alignment.Center,
                ) {
                    SolsticeErrorBanner(message = state.errorMessage!!, onRetry = viewModel::refresh)
                }
            }

            item != null && bundle != null -> {
                val colorScheme = SolsticeTheme.colorScheme
                val extended = SolsticeTheme.extended
                val activeSource = state.activeMediaSource
                val techBadges = remember(item, activeSource) { buildDetailTechBadges(item, activeSource) }
                val validChapters = remember(item.chapters, item.runTimeTicks, item.mediaSources) { item.validChapters }
                val isMusic = item.type == MediaType.MUSIC_ALBUM || item.type == MediaType.MUSIC_ARTIST || item.type == MediaType.AUDIO
                val isSeries = item.type == MediaType.SERIES

                ProvideSolsticePivotScroll(
                    shouldPinToTop = { _, _, _ -> layoutInfo.isTv && isHeroFocused },
                    pinnedScrollDistance = {
                        if (detailListState.firstVisibleItemIndex == 0) {
                            -detailListState.firstVisibleItemScrollOffset.toFloat()
                        } else {
                            0f
                        }
                    },
                ) {
                    LazyColumn(
                        state = detailListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = if (layoutInfo.isTv) 56.dp else navBottomInset + 36.dp),
                        verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.rowGap),
                    ) {
                        // 1. Full-Bleed Feathered Cinema Backdrop + Hero Details Block
                        item(key = "hero") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { isHeroFocused = it.hasFocus },
                            ) {
                                // Panoramic Backdrop
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(if (layoutInfo.isTv) 440.dp else 300.dp + statusTopInset),
                                ) {
                                    if (!backdropUrl.isNullOrBlank()) {
                                        AsyncImage(
                                            model = backdropUrl,
                                            contentDescription = item.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    // Triple atmospheric scrim melting smoothly into obsidian canvas
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.horizontalGradient(
                                                    0.0f to colorScheme.background.copy(alpha = 0.94f),
                                                    0.42f to colorScheme.background.copy(alpha = 0.62f),
                                                    1.0f to Color.Transparent,
                                                ),
                                            ),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(
                                                Brush.verticalGradient(
                                                    0.0f to colorScheme.background.copy(alpha = 0.58f),
                                                    0.26f to colorScheme.background.copy(alpha = 0.22f),
                                                    0.60f to colorScheme.background.copy(alpha = 0.58f),
                                                    1.0f to colorScheme.background,
                                                ),
                                            ),
                                    )
                                }

                                // Back button on Mobile/Tablet (clears status bar & display cutout cleanly)
                                if (!layoutInfo.isTv) {
                                    SolsticeCircularGlassIconButton(
                                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Back",
                                        onClick = onBack,
                                        size = 44.dp,
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .windowInsetsPadding(
                                                WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Start),
                                            )
                                            .padding(
                                                start = layoutInfo.horizontalSafePadding,
                                                top = 8.dp,
                                            ),
                                    )
                                }

                                // Hero Foreground Metadata & Actions
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            start = layoutInfo.horizontalSafePadding,
                                            end = layoutInfo.horizontalSafePadding,
                                            top = if (layoutInfo.isTv) 136.dp else statusTopInset + 144.dp,
                                        ),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Bottom,
                                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        // Square album artwork on Music Album/Artist details
                                        if (isMusic && !item.primaryImageUrl.isNullOrBlank()) {
                                            AsyncImage(
                                                model = item.primaryImageUrl,
                                                contentDescription = item.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(if (layoutInfo.isTv) 168.dp else 112.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .border(1.dp, extended.posterInnerRim, RoundedCornerShape(16.dp)),
                                            )
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            val eyebrowText = when (item.type) {
                                                MediaType.SERIES -> "TELEVISION SERIES"
                                                MediaType.EPISODE -> item.seriesName?.uppercase(Locale.US) ?: "EPISODE"
                                                MediaType.MUSIC_ALBUM -> item.albumArtist?.uppercase(Locale.US) ?: "ALBUM"
                                                MediaType.MUSIC_ARTIST -> "ARTIST"
                                                else -> item.studios.firstOrNull()?.uppercase(Locale.US) ?: "FEATURE PRESENTATION"
                                            }
                                            ProjectorBeamEyebrow(text = eyebrowText)

                                            // ClearLogo or Editorial Title
                                            if (state.appearance.showLogos && !item.logoImageUrl.isNullOrBlank()) {
                                                AsyncImage(
                                                    model = item.logoImageUrl,
                                                    contentDescription = item.name,
                                                    contentScale = ContentScale.Fit,
                                                    alignment = Alignment.CenterStart,
                                                    modifier = Modifier
                                                        .height(if (layoutInfo.isTv) 84.dp else 64.dp)
                                                        .widthIn(max = if (layoutInfo.isTv) 440.dp else 280.dp),
                                                )
                                            } else {
                                                Text(
                                                    text = item.name,
                                                    style = SolsticeTheme.typography.displayMedium,
                                                    color = colorScheme.onBackground,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            if (!item.tagline.isNullOrBlank()) {
                                                Text(
                                                    text = "\"${item.tagline}\"",
                                                    style = SolsticeTheme.typography.titleSmall,
                                                    color = colorScheme.primary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }

                                            // Metadata line (Year · Runtime · Official Rating · Ratings · Genres)
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                item.communityRating?.let { rating ->
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Star,
                                                            contentDescription = null,
                                                            tint = extended.warning,
                                                            modifier = Modifier.size(16.dp),
                                                        )
                                                        Text(
                                                            text = String.format(Locale.US, "%.1f", rating),
                                                            style = SolsticeTheme.typography.labelLarge,
                                                            color = colorScheme.onBackground,
                                                        )
                                                    }
                                                }
                                                item.criticRating?.let { critic ->
                                                    SolsticeTechBadge(
                                                        text = "${critic.toInt()}% Critics",
                                                        accentColor = if (critic >= 60f) extended.success else extended.warning,
                                                    )
                                                }
                                                item.productionYear?.let { year ->
                                                    Text(
                                                        text = year.toString(),
                                                        style = SolsticeTheme.typography.titleSmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                formatSolsticeRuntime(item.runTimeMs)?.let { rt ->
                                                    Text(
                                                        text = rt,
                                                        style = SolsticeTheme.typography.titleSmall,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                                item.officialRating?.takeIf { it.isNotBlank() }?.let { r ->
                                                    SolsticeTechBadge(text = r)
                                                }
                                                if (item.genres.isNotEmpty()) {
                                                    Text(
                                                        text = item.genres.take(3).joinToString(" · "),
                                                        style = SolsticeTheme.typography.bodyMedium,
                                                        color = colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }

                                            // Technical capability badges (4K, DV, HDR10+, Atmos, HEVC...)
                                            if (techBadges.isNotEmpty()) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    techBadges.forEach { badge ->
                                                        val accent = when {
                                                            badge.contains("Dolby") || badge.contains("HDR") || badge == "4K" -> colorScheme.primary
                                                            else -> null
                                                        }
                                                        SolsticeTechBadge(text = badge, accentColor = accent)
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    // Action Row (Primary Play/Resume + Trailer + Watched + Favorite + Playlist + More)
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .solsticeFocusGroup(fallback = primaryActionFocus),
                                    ) {
                                        item(key = "primaryPlay") {
                                            when {
                                                isMusic -> SolsticePrimaryPillButton(
                                                    text = "Play All",
                                                    icon = Icons.Rounded.PlayArrow,
                                                    onClick = {
                                                        onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                        viewModel.playAlbumTracks(startIndex = 0, shuffle = false) {
                                                            onOpenMusicPlayer(null, item.id, false)
                                                        }
                                                    },
                                                    modifier = Modifier.focusRequester(primaryActionFocus),
                                                )

                                                isSeries -> {
                                                    val nextUp = bundle.nextUpEpisode ?: state.seasonEpisodes.firstOrNull()
                                                    val ctaLabel = nextUp?.let { ep ->
                                                        val code = formatEpisodeCode(ep)
                                                        if (ep.userData.hasResumePosition) "Resume ${code ?: "Episode"}" else "Continue ${code ?: "Series"}"
                                                    } ?: "Play Series"
                                                    SolsticePrimaryPillButton(
                                                        text = ctaLabel,
                                                        icon = Icons.Rounded.PlayArrow,
                                                        onClick = {
                                                            onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                            val target = nextUp ?: item
                                                            onPlayItem(
                                                                target.id,
                                                                target.userData.playbackPositionMs.takeIf { it > 0L },
                                                                null,
                                                                null,
                                                                null,
                                                            )
                                                        },
                                                        modifier = Modifier.focusRequester(primaryActionFocus),
                                                    )
                                                }

                                                else -> {
                                                    val hasResume = item.userData.hasResumePosition && !item.userData.played
                                                    val playLabel = if (hasResume) {
                                                        formatRemainingRuntime(item)?.let { "Resume ($it)" } ?: "Resume"
                                                    } else {
                                                        "Play"
                                                    }
                                                    SolsticePrimaryPillButton(
                                                        text = playLabel,
                                                        icon = Icons.Rounded.PlayArrow,
                                                        onClick = {
                                                            onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                            onPlayItem(
                                                                item.id,
                                                                if (hasResume) item.userData.playbackPositionMs else 0L,
                                                                state.selectedMediaSourceId,
                                                                state.selectedAudioStreamIndex,
                                                                if (state.subtitlesEnabled) state.selectedSubtitleStreamIndex else -1,
                                                            )
                                                        },
                                                        modifier = Modifier.focusRequester(primaryActionFocus),
                                                    )
                                                }
                                            }
                                        }

                                        if (isMusic) {
                                            item(key = "shuffleMusic") {
                                                SolsticeGlassPillButton(
                                                    text = "Shuffle",
                                                    icon = Icons.Rounded.Shuffle,
                                                    onClick = {
                                                        viewModel.playAlbumTracks(startIndex = 0, shuffle = true) {
                                                            onOpenMusicPlayer(null, item.id, true)
                                                        }
                                                    },
                                                )
                                            }
                                            item(key = "instantMix") {
                                                SolsticeGlassPillButton(
                                                    text = "Instant Mix",
                                                    icon = Icons.Rounded.AutoAwesome,
                                                    onClick = {
                                                        viewModel.startInstantMix {
                                                            onOpenMusicPlayer(item.id, null, false)
                                                        }
                                                    },
                                                )
                                            }
                                        }

                                        if (isSeries) {
                                            item(key = "allSeasons") {
                                                SolsticeGlassPillButton(
                                                    text = "All Episodes",
                                                    icon = Icons.Rounded.ViewList,
                                                    onClick = { onOpenSeriesOverview(item.id, state.selectedSeasonId) },
                                                )
                                            }
                                        }

                                        if (bundle.trailers.isNotEmpty()) {
                                            item(key = "trailer") {
                                                SolsticeGlassPillButton(
                                                    text = "Trailer",
                                                    icon = Icons.Rounded.Theaters,
                                                    onClick = {
                                                        if (bundle.trailers.size == 1) {
                                                            playTrailer(bundle.trailers.first())
                                                        } else {
                                                            showTrailerPicker = true
                                                        }
                                                    },
                                                )
                                            }
                                        }

                                        item(key = "watched") {
                                            SolsticeCircularGlassIconButton(
                                                icon = if (item.userData.played) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                                contentDescription = if (item.userData.played) "Mark unwatched" else "Mark watched",
                                                active = item.userData.played,
                                                onClick = viewModel::togglePlayed,
                                            )
                                        }

                                        item(key = "favorite") {
                                            SolsticeCircularGlassIconButton(
                                                icon = if (item.userData.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = if (item.userData.isFavorite) "Remove favorite" else "Add favorite",
                                                active = item.userData.isFavorite,
                                                onClick = viewModel::toggleFavorite,
                                            )
                                        }

                                        item(key = "addPlaylist") {
                                            SolsticeCircularGlassIconButton(
                                                icon = Icons.Rounded.PlaylistAdd,
                                                contentDescription = "Add to playlist",
                                                onClick = { showPlaylistModal = true },
                                            )
                                        }

                                        item(key = "more") {
                                            SolsticeCircularGlassIconButton(
                                                icon = Icons.Rounded.MoreHoriz,
                                                contentDescription = "More actions",
                                                onClick = { showMoreSheet = true },
                                            )
                                        }
                                    }

                                    // Quick Pre-Playback Track & Version Pills (persisted via savePrePlaybackTrackSelection)
                                    if (!isMusic && !isSeries && activeSource != null) {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .solsticeFocusGroup(),
                                        ) {
                                            if (item.mediaSources.size > 1) {
                                                item(key = "versionChip") {
                                                    SolsticeFilterChip(
                                                        label = "Version: ${activeSource.name}",
                                                        leadingIcon = Icons.Rounded.Hd,
                                                        selected = false,
                                                        onClick = { showVersionPicker = true },
                                                    )
                                                }
                                            }
                                            if (activeSource.audioStreams.isNotEmpty()) {
                                                val activeAudio = activeSource.audioStreams.firstOrNull {
                                                    it.index == state.selectedAudioStreamIndex
                                                } ?: activeSource.audioStreams.first()
                                                item(key = "audioChip") {
                                                    SolsticeFilterChip(
                                                        label = "Audio: ${activeAudio.shortTrackLabel("Audio")}",
                                                        leadingIcon = Icons.Rounded.Audiotrack,
                                                        selected = false,
                                                        onClick = { showAudioPicker = true },
                                                    )
                                                }
                                            }
                                            if (activeSource.subtitleStreams.isNotEmpty()) {
                                                val activeSub = if (state.subtitlesEnabled) {
                                                    activeSource.subtitleStreams.firstOrNull {
                                                        it.index == state.selectedSubtitleStreamIndex
                                                    }
                                                } else {
                                                    null
                                                }
                                                item(key = "subChip") {
                                                    SolsticeFilterChip(
                                                        label = "Subtitles: ${activeSub?.shortTrackLabel("Sub") ?: "Off"}",
                                                        leadingIcon = Icons.Rounded.Subtitles,
                                                        selected = false,
                                                        onClick = { showSubtitlePicker = true },
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Synopsis (expandable only when long enough to truncate, with visible TV focus ring)
                                    if (!item.overview.isNullOrBlank()) {
                                        val isExpandable = item.overview!!.length > 220
                                        val synopsisShape = RoundedCornerShape(10.dp)
                                        Text(
                                            text = item.overview!!,
                                            style = SolsticeTheme.typography.bodyLarge,
                                            color = colorScheme.onSurface.copy(alpha = 0.9f),
                                            maxLines = if (expandSynopsis) Int.MAX_VALUE else 4,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .widthIn(max = 780.dp)
                                                .then(
                                                    if (isExpandable) {
                                                        Modifier
                                                            .solsticeTvFocusable(
                                                                shape = synopsisShape,
                                                                onClick = { expandSynopsis = !expandSynopsis },
                                                                focusedScale = 1.01f,
                                                                ringWidth = 2.dp,
                                                                ringGap = 1.5.dp,
                                                                showGlowHalo = false,
                                                                role = Role.Button,
                                                            )
                                                            .clip(synopsisShape)
                                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                                    } else {
                                                        Modifier.padding(vertical = 2.dp)
                                                    },
                                                ),
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Series Two-Tier Section: Seasons Strip + Quick Episodes + All Seasons Overview CTA
                        if (isSeries && bundle.seasons.isNotEmpty()) {
                            item(key = "seriesSeasons") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Seasons & Episodes",
                                        countText = "${bundle.seasons.size} seasons",
                                        actionLabel = "Full Guide",
                                        onActionClick = { onOpenSeriesOverview(item.id, state.selectedSeasonId) },
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )

                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(bundle.seasons, key = { it.id }) { season ->
                                            SolsticeFilterChip(
                                                label = season.name,
                                                selected = season.id == state.selectedSeasonId,
                                                onClick = { viewModel.selectSeason(season.id) },
                                            )
                                        }
                                    }

                                    if (state.seasonEpisodes.isNotEmpty()) {
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                            horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                            modifier = Modifier.solsticeFocusGroup(),
                                        ) {
                                            items(state.seasonEpisodes, key = { it.id }) { ep ->
                                                SolsticeBackdropCard(
                                                    title = ep.name,
                                                    subtitle = formatSolsticeRuntime(ep.runTimeMs) ?: ep.premiereDate?.take(10),
                                                    imageUrl = ep.primaryImageUrl ?: ep.thumbImageUrl ?: ep.backdropImageUrl,
                                                    badgeTopStart = formatEpisodeCode(ep),
                                                    badgeTopEnd = if (ep.userData.played) "Watched" else formatRemainingRuntime(ep),
                                                    progress = if (ep.userData.hasResumePosition && !ep.userData.played) ep.progressFraction else null,
                                                    cardWidth = if (layoutInfo.isTv) 268.dp else 230.dp,
                                                    onClick = {
                                                        onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                        onPlayItem(
                                                            ep.id,
                                                            ep.userData.playbackPositionMs.takeIf { it > 0L },
                                                            null,
                                                            null,
                                                            null,
                                                        )
                                                    },
                                                    onLongClick = { onOpenItemDetail(ep.id, MediaType.EPISODE) },
                                                )
                                            }
                                        }
                                    } else {
                                        // Season Poster Cards fallback when episodes haven't loaded yet
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                            horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                            modifier = Modifier.solsticeFocusGroup(),
                                        ) {
                                            items(bundle.seasons, key = { "card_${it.id}" }) { season ->
                                                SolsticePosterCard(
                                                    title = season.name,
                                                    subtitle = season.childCount?.let { "$it episodes" },
                                                    imageUrl = season.primaryImageUrl,
                                                    badges = season.toSolsticeCardBadges(state.appearance.cardBadgeConfig),
                                                    cardWidth = if (layoutInfo.isTv) 148.dp else 124.dp,
                                                    onClick = { onOpenSeriesOverview(item.id, season.id) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 3. Music Album / Artist Tracklist
                        if (isMusic && state.albumTracks.isNotEmpty()) {
                            item(key = "musicHeader") {
                                SolsticeSectionHeader(
                                    title = "Tracks",
                                    countText = "${state.albumTracks.size} tracks",
                                    modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                )
                            }
                            itemsIndexed(state.albumTracks, key = { idx, t -> "${t.id}_$idx" }) { index, track ->
                                MusicTrackRow(
                                    track = track,
                                    index = index,
                                    onPlay = {
                                        viewModel.playAlbumTracks(startIndex = index, shuffle = false) {
                                            onOpenMusicPlayer(track.id, track.albumId, false)
                                        }
                                    },
                                    onToggleFavorite = { viewModel.toggleTrackFavorite(track) },
                                    modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                )
                            }
                        }

                        // 4. Chapters Preview Rail
                        if (validChapters.isNotEmpty()) {
                            item(key = "chapters") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Chapters",
                                        countText = "${validChapters.size}",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(validChapters, key = { "${it.index}_${it.startPositionTicks}" }) { chapter ->
                                            SolsticeBackdropCard(
                                                title = chapter.name.ifBlank { "Chapter ${chapter.index + 1}" },
                                                imageUrl = chapter.imageUrl ?: backdropUrl,
                                                badgeTopStart = formatTimestampMs(chapter.startPositionMs),
                                                cardWidth = if (layoutInfo.isTv) 224.dp else 190.dp,
                                                onClick = {
                                                    onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                    onPlayItem(
                                                        item.id,
                                                        chapter.startPositionMs,
                                                        state.selectedMediaSourceId,
                                                        state.selectedAudioStreamIndex,
                                                        if (state.subtitlesEnabled) state.selectedSubtitleStreamIndex else -1,
                                                    )
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 5. Cast & Crew Rail
                        if (item.people.isNotEmpty()) {
                            item(key = "cast") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Cast & Crew",
                                        countText = "${item.people.size}",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(item.people, key = { "${it.id}_${it.role}" }) { person ->
                                            SolsticePersonCard(
                                                name = person.name,
                                                role = person.role ?: person.type,
                                                imageUrl = person.imageUrl,
                                                onClick = { onOpenPersonDetail(person.id, person.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 6. Extras & Special Features Rail
                        if (bundle.extras.isNotEmpty()) {
                            item(key = "extras") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Extras & Special Features",
                                        countText = "${bundle.extras.size}",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(bundle.extras, key = { it.id }) { extra ->
                                            SolsticeBackdropCard(
                                                title = extra.name,
                                                subtitle = formatSolsticeRuntime(extra.runTimeMs),
                                                imageUrl = extra.thumbImageUrl ?: extra.primaryImageUrl ?: backdropUrl,
                                                badgeTopStart = extraTypeLabel(extra.extraType),
                                                cardWidth = if (layoutInfo.isTv) 244.dp else 208.dp,
                                                onClick = {
                                                    onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                                                    onPlayItem(extra.id, 0L, null, null, null)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 7. Part of Collections Rail
                        if (bundle.memberCollections.isNotEmpty()) {
                            item(key = "collections") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Collections",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(bundle.memberCollections, key = { it.id }) { col ->
                                            SolsticePosterCard(
                                                title = col.name,
                                                subtitle = col.childCount?.let { "$it titles" },
                                                imageUrl = col.primaryImageUrl,
                                                cardWidth = if (layoutInfo.isTv) 148.dp else 124.dp,
                                                onClick = { onOpenCollection(col.id, col.name) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 8. More Like This / Similar Rail
                        if (bundle.similarItems.isNotEmpty()) {
                            item(key = "similar") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "More Like This",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(bundle.similarItems, key = { it.id }) { sim ->
                                            SolsticePosterCard(
                                                title = sim.name,
                                                subtitle = sim.toSolsticeCardSubtitle(),
                                                imageUrl = sim.primaryImageUrl,
                                                badges = sim.toSolsticeCardBadges(state.appearance.cardBadgeConfig),
                                                cardWidth = if (layoutInfo.isTv) 152.dp else 128.dp,
                                                onClick = { onOpenItemDetail(sim.id, sim.type) },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 9. Seerr / Jellyseerr Cross-Link Rail (when Seerr is configured)
                        if (state.seerrEnabled && bundle.seerrSimilarItems.isNotEmpty()) {
                            item(key = "seerrSimilar") {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    SolsticeSectionHeader(
                                        title = "Discover & Request via Seerr",
                                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                    )
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                        horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                        modifier = Modifier.solsticeFocusGroup(),
                                    ) {
                                        items(bundle.seerrSimilarItems, key = { "${it.mediaType}_${it.tmdbId}" }) { sm ->
                                            val statusBadge = when (sm.status) {
                                                SeerrAvailabilityStatus.AVAILABLE -> "Available" to extended.success
                                                SeerrAvailabilityStatus.PARTIALLY_AVAILABLE -> "Partial" to extended.tileCyan
                                                SeerrAvailabilityStatus.PENDING, SeerrAvailabilityStatus.PROCESSING -> "Requested" to extended.warning
                                                else -> null to null
                                            }
                                            SolsticePosterCard(
                                                title = sm.title,
                                                subtitle = sm.releaseDate?.take(4),
                                                imageUrl = sm.posterUrl,
                                                badges = SolsticeCardBadges(
                                                    rating = sm.voteAverage?.let { String.format(Locale.US, "%.1f", it) },
                                                    statusLabel = statusBadge.first,
                                                    statusColor = statusBadge.second,
                                                ),
                                                cardWidth = if (layoutInfo.isTv) 148.dp else 126.dp,
                                                onClick = { onOpenSeerrDetail(sm.tmdbId, sm.mediaType) },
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

        // Bottom snackbar pill
        state.snackbarMessage?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (!layoutInfo.isTv) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier)
                    .padding(bottom = 24.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(SolsticeTheme.colorScheme.surfaceContainerHighest)
                    .border(1.dp, SolsticeTheme.colorScheme.primary.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = msg,
                    style = SolsticeTheme.typography.titleSmall,
                    color = SolsticeTheme.colorScheme.onBackground,
                )
            }
        }
    }

    // More Actions Context Sheet
    if (item != null) {
        val moreActions = buildList {
            if (item.userData.hasResumePosition) {
                add(
                    SolsticeContextAction("playFromStart", "Play from Beginning", Icons.Rounded.RestartAlt) {
                        onThemeSongUrlChanged(null, ThemeSongVolume.DISABLED)
                        onPlayItem(
                            item.id,
                            0L,
                            state.selectedMediaSourceId,
                            state.selectedAudioStreamIndex,
                            if (state.subtitlesEnabled) state.selectedSubtitleStreamIndex else -1,
                        )
                    },
                )
            }
            if (item.type == MediaType.EPISODE && !item.seriesId.isNullOrBlank()) {
                add(
                    SolsticeContextAction("goToSeries", "Go to Series", Icons.Rounded.Tv) {
                        onOpenItemDetail(item.seriesId!!, MediaType.SERIES)
                    },
                )
            }
            add(
                SolsticeContextAction("mediaInfo", "Media Information", Icons.Rounded.Info) {
                    showMediaInfo = true
                },
            )
            add(
                SolsticeContextAction("refreshMeta", "Refresh Metadata", Icons.Rounded.Refresh) {
                    viewModel.refreshMetadata()
                },
            )
            add(
                SolsticeContextAction("clearTracks", "Reset Saved Track Choices", Icons.Rounded.Audiotrack) {
                    viewModel.clearSavedTrackSelection()
                },
            )
            if (state.canDeleteItem) {
                add(
                    SolsticeContextAction(
                        id = "delete",
                        label = "Delete from Server",
                        icon = Icons.Rounded.Delete,
                        isDestructive = true,
                    ) { showDeleteConfirm = true },
                )
            }
        }

        SolsticeContextSheet(
            visible = showMoreSheet,
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            actions = moreActions,
            onDismiss = { showMoreSheet = false },
        )

        MediaSourcePickerModal(
            visible = showVersionPicker,
            sources = item.mediaSources,
            selectedId = state.selectedMediaSourceId,
            onSelect = viewModel::selectMediaSource,
            onDismiss = { showVersionPicker = false },
        )

        AudioTrackPickerModal(
            visible = showAudioPicker,
            streams = state.activeMediaSource?.audioStreams.orEmpty(),
            selectedIndex = state.selectedAudioStreamIndex,
            onSelect = viewModel::selectAudioStream,
            onDismiss = { showAudioPicker = false },
        )

        SubtitleTrackPickerModal(
            visible = showSubtitlePicker,
            streams = state.activeMediaSource?.subtitleStreams.orEmpty(),
            selectedIndex = if (state.subtitlesEnabled) state.selectedSubtitleStreamIndex else null,
            onSelect = viewModel::selectSubtitleStream,
            onDismiss = { showSubtitlePicker = false },
        )

        TrailerPickerModal(
            visible = showTrailerPicker,
            trailers = bundle?.trailers.orEmpty(),
            onSelectTrailer = playTrailer,
            onDismiss = { showTrailerPicker = false },
        )

        MediaInfoModal(
            visible = showMediaInfo,
            item = item,
            source = state.activeMediaSource,
            onDismiss = { showMediaInfo = false },
        )

        DetailsAddToPlaylistModal(
            visible = showPlaylistModal,
            itemTitle = item.name,
            playlists = state.userPlaylists,
            onSelectPlaylist = viewModel::addToPlaylist,
            onCreatePlaylist = viewModel::createPlaylistWithItem,
            onDismiss = { showPlaylistModal = false },
        )

        DeleteConfirmationModal(
            visible = showDeleteConfirm,
            itemTitle = item.name,
            onConfirm = viewModel::confirmDelete,
            onDismiss = { showDeleteConfirm = false },
        )
    }
}

@Composable
private fun MusicTrackRow(
    track: MusicTrack,
    index: Int,
    onPlay: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .solsticeTvFocusable(
                shape = shape,
                onClick = onPlay,
                focusedScale = 1.02f,
                ringWidth = 2.dp,
                ringGap = 1.5.dp,
                showGlowHalo = false,
                role = Role.Button,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "%02d".format(track.trackNumber ?: (index + 1)),
            style = SolsticeTheme.typography.labelLarge,
            color = colorScheme.primary,
            modifier = Modifier.width(28.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = SolsticeTheme.typography.titleMedium,
                color = colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track.displayArtist.isNotBlank()) {
                Text(
                    text = track.displayArtist,
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Text(
            text = formatTimestampMs(track.durationMs),
            style = SolsticeTheme.typography.labelLarge,
            color = colorScheme.onSurfaceVariant,
        )
        SolsticeCircularGlassIconButton(
            icon = if (track.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = if (track.isFavorite) "Unfavorite track" else "Favorite track",
            active = track.isFavorite,
            onClick = onToggleFavorite,
            size = 38.dp,
        )
    }
}
