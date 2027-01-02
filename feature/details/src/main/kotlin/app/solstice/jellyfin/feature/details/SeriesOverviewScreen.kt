package app.solstice.jellyfin.feature.details

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.components.formatEpisodeCode
import app.solstice.jellyfin.core.designsystem.components.formatRemainingRuntime
import app.solstice.jellyfin.core.designsystem.components.formatSolsticeRuntime
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SeriesOverviewUiState(
    val seriesId: String = "",
    val seriesTitle: String = "Series",
    val backdropUrl: String? = null,
    val seasons: List<MediaItem> = emptyList(),
    val selectedSeasonId: String? = null,
    val episodes: List<MediaItem> = emptyList(),
    val ambientGlowEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val isLoadingEpisodes: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class SeriesOverviewViewModel @Inject constructor(
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeriesOverviewUiState())
    val uiState: StateFlow<SeriesOverviewUiState> = _uiState.asStateFlow()

    private var loadedKey: String? = null
    private var episodesJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                _uiState.update { it.copy(ambientGlowEnabled = prefs.ambientBackdropGlow) }
            }
        }
    }

    fun load(seriesId: String, initialSeasonId: String?) {
        val key = "$seriesId|$initialSeasonId"
        if (loadedKey == key) return
        loadedKey = key

        _uiState.update {
            it.copy(seriesId = seriesId, isLoading = true, errorMessage = null)
        }

        viewModelScope.launch {
            val details = mediaDetailsRepository.getItemDetails(seriesId)
            if (details is AppResult.Success) {
                val item = details.data.item
                _uiState.update {
                    it.copy(
                        seriesTitle = item.name,
                        backdropUrl = item.backdropImageUrl ?: item.primaryImageUrl,
                    )
                }
            }
            when (val seasonsRes = mediaDetailsRepository.getSeasons(seriesId)) {
                is AppResult.Success -> {
                    val seasons = seasonsRes.data
                    val targetSeason = initialSeasonId?.takeIf { sid -> seasons.any { it.id == sid } }
                        ?: seasons.firstOrNull()?.id
                    _uiState.update {
                        it.copy(
                            seasons = seasons,
                            selectedSeasonId = targetSeason,
                            isLoading = false,
                        )
                    }
                    if (targetSeason != null) {
                        loadEpisodes(seriesId, targetSeason)
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = seasonsRes.message)
                }
            }
        }
    }

    fun selectSeason(seasonId: String) {
        if (seasonId == _uiState.value.selectedSeasonId) return
        _uiState.update { it.copy(selectedSeasonId = seasonId) }
        loadEpisodes(_uiState.value.seriesId, seasonId)
    }

    fun toggleEpisodePlayed(episode: MediaItem) {
        val next = !episode.userData.played
        viewModelScope.launch {
            if (mediaDetailsRepository.setPlayed(episode.id, next) is AppResult.Success) {
                _uiState.update { s ->
                    s.copy(
                        episodes = s.episodes.map { ep ->
                            if (ep.id == episode.id) ep.copy(userData = ep.userData.copy(played = next)) else ep
                        },
                    )
                }
            }
        }
    }

    fun toggleEpisodeFavorite(episode: MediaItem) {
        val next = !episode.userData.isFavorite
        viewModelScope.launch {
            if (mediaDetailsRepository.setFavorite(episode.id, next) is AppResult.Success) {
                _uiState.update { s ->
                    s.copy(
                        episodes = s.episodes.map { ep ->
                            if (ep.id == episode.id) ep.copy(userData = ep.userData.copy(isFavorite = next)) else ep
                        },
                    )
                }
            }
        }
    }

    private fun loadEpisodes(seriesId: String, seasonId: String) {
        episodesJob?.cancel()
        episodesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true, errorMessage = null) }
            when (val res = mediaDetailsRepository.getEpisodes(seriesId, seasonId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(episodes = res.data, isLoadingEpisodes = false, errorMessage = null)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoadingEpisodes = false, errorMessage = res.message)
                }
            }
        }
    }
}

@Composable
fun SeriesOverviewScreen(
    seriesId: String,
    initialSeasonId: String? = null,
    onPlayEpisode: (episodeId: String, startPositionMs: Long?) -> Unit,
    onOpenEpisodeDetail: (episodeId: String) -> Unit,
    onBack: () -> Unit = {},
    viewModel: SeriesOverviewViewModel = hiltViewModel(),
) {
    LaunchedEffect(seriesId, initialSeasonId) {
        viewModel.load(seriesId, initialSeasonId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    var contextEpisode by remember { mutableStateOf<MediaItem?>(null) }

    val ambientColor = rememberAmbientGlowColor(
        imageUrl = state.backdropUrl,
        enabled = state.ambientGlowEnabled,
    )

    val navBottomInset = if (!layoutInfo.isTv) {
        WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    } else {
        0.dp
    }

    SolsticeAmbientCanvas(glowColor = ambientColor, enabled = state.ambientGlowEnabled) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!layoutInfo.isTv) {
                        Modifier.windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                        )
                    } else {
                        Modifier
                    },
                )
                .padding(top = if (layoutInfo.isTv) layoutInfo.verticalSafePadding else 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layoutInfo.horizontalSafePadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!layoutInfo.isTv) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 44.dp,
                    )
                }
                SolsticeSectionHeader(
                    title = state.seriesTitle,
                    accentPeriod = true,
                    countText = "${state.episodes.size} episodes",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Season Switcher Pill Bar
            if (state.seasons.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                ) {
                    items(state.seasons, key = { it.id }) { season ->
                        SolsticeFilterChip(
                            label = season.name,
                            selected = season.id == state.selectedSeasonId,
                            onClick = { viewModel.selectSeason(season.id) },
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading || state.isLoadingEpisodes -> {
                        Column(
                            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            repeat(4) {
                                SolsticeShimmerBox(
                                    modifier = Modifier.fillMaxWidth().height(116.dp),
                                    shape = RoundedCornerShape(16.dp),
                                )
                            }
                        }
                    }

                    state.errorMessage != null -> Box(
                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                    ) {
                        SolsticeErrorBanner(
                            message = state.errorMessage!!,
                            onRetry = { state.selectedSeasonId?.let(viewModel::selectSeason) },
                        )
                    }

                    state.episodes.isEmpty() -> SolsticeEmptyState(
                        title = "No episodes in this season",
                        message = "Select another season above to browse episodes.",
                        icon = Icons.Rounded.Tv,
                    )

                    else -> {
                        ProvideSolsticePivotScroll {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = layoutInfo.horizontalSafePadding,
                                    end = layoutInfo.horizontalSafePadding,
                                    bottom = if (layoutInfo.isTv) 48.dp else navBottomInset + 32.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(state.episodes, key = { it.id }) { episode ->
                                    RichEpisodeCard(
                                        episode = episode,
                                        onPlay = {
                                            onPlayEpisode(
                                                episode.id,
                                                episode.userData.playbackPositionMs.takeIf { it > 0L },
                                            )
                                        },
                                        onTogglePlayed = { viewModel.toggleEpisodePlayed(episode) },
                                        onMore = { contextEpisode = episode },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    contextEpisode?.let { ep ->
        SolsticeContextSheet(
            visible = true,
            title = ep.name,
            subtitle = formatEpisodeCode(ep),
            onDismiss = { contextEpisode = null },
            actions = listOf(
                SolsticeContextAction(
                    "play",
                    if (ep.userData.hasResumePosition) "Resume Episode" else "Play Episode",
                    Icons.Rounded.PlayArrow,
                ) { onPlayEpisode(ep.id, ep.userData.playbackPositionMs.takeIf { it > 0L }) },
                SolsticeContextAction("details", "Episode Details", Icons.Rounded.Info) {
                    onOpenEpisodeDetail(ep.id)
                },
                SolsticeContextAction(
                    "watched",
                    if (ep.userData.played) "Mark Unwatched" else "Mark Watched",
                    if (ep.userData.played) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                ) { viewModel.toggleEpisodePlayed(ep) },
                SolsticeContextAction(
                    "favorite",
                    if (ep.userData.isFavorite) "Remove Favorite" else "Add to Favorites",
                    if (ep.userData.isFavorite) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                ) { viewModel.toggleEpisodeFavorite(ep) },
            ),
        )
    }
}

@Composable
private fun RichEpisodeCard(
    episode: MediaItem,
    onPlay: () -> Unit,
    onTogglePlayed: () -> Unit,
    onMore: () -> Unit,
) {
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(16.dp)
    val thumbWidth = if (layoutInfo.isTv) 224.dp else 142.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Focusable primary episode play surface (16:9 still + metadata)
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .solsticeTvFocusable(
                    shape = RoundedCornerShape(12.dp),
                    onClick = onPlay,
                    onLongClick = onMore,
                    focusedScale = 1.02f,
                    ringWidth = 2.dp,
                    ringGap = 1.5.dp,
                    showGlowHalo = false,
                    role = Role.Button,
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(thumbWidth)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceContainerHigh),
            ) {
                AsyncImage(
                    model = episode.primaryImageUrl ?: episode.thumbImageUrl ?: episode.backdropImageUrl,
                    contentDescription = episode.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                formatEpisodeCode(episode)?.let { code ->
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(extended.badgeFrostedDark)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = code,
                            style = SolsticeTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                    }
                }
                if (episode.userData.played) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(extended.badgeFrostedDark)
                            .padding(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Watched",
                            tint = extended.success,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
                val progress = episode.progressFraction
                if (progress > 0.01f && !episode.userData.played) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(4.dp)
                            .background(Color.White.copy(alpha = 0.3f)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(progress)
                                .background(colorScheme.primary),
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = episode.name,
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = listOfNotNull(
                    episode.premiereDate?.take(10),
                    formatSolsticeRuntime(episode.runTimeMs),
                    if (!episode.userData.played) formatRemainingRuntime(episode) else "Watched",
                ).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = SolsticeTheme.typography.labelMedium,
                        color = colorScheme.primary,
                        maxLines = 1,
                    )
                }
                if (!episode.overview.isNullOrBlank()) {
                    Text(
                        text = episode.overview!!,
                        style = SolsticeTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = if (layoutInfo.isTv) 3 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        // Quick episode action icons
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SolsticeCircularGlassIconButton(
                icon = if (episode.userData.played) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                contentDescription = if (episode.userData.played) "Mark unwatched" else "Mark watched",
                active = episode.userData.played,
                onClick = onTogglePlayed,
                size = 38.dp,
            )
            SolsticeCircularGlassIconButton(
                icon = Icons.Rounded.MoreHoriz,
                contentDescription = "Episode options",
                onClick = onMore,
                size = 38.dp,
            )
        }
    }
}
