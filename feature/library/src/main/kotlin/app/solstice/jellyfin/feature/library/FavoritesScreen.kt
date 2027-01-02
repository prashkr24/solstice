package app.solstice.jellyfin.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeBackdropCard
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeDiscoveryTile
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticePersonCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeSquareCard
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Full 15-tab Favorites Hub matching Wholphin's exhaustive Favorites breakdown.
 */
enum class FavoritesTab(val label: String, val mediaType: MediaType?) {
    ALL("All", null),
    MOVIES("Movies", MediaType.MOVIE),
    SERIES("Series", MediaType.SERIES),
    EPISODES("Episodes", MediaType.EPISODE),
    PEOPLE("People", MediaType.PERSON),
    ALBUMS("Albums", MediaType.MUSIC_ALBUM),
    ARTISTS("Artists", MediaType.MUSIC_ARTIST),
    SONGS("Songs", MediaType.AUDIO),
    PLAYLISTS("Playlists", MediaType.PLAYLIST),
    COLLECTIONS("Collections", MediaType.BOX_SET),
    CHANNELS("Channels", MediaType.LIVE_TV_CHANNEL),
    PHOTOS("Photos", MediaType.PHOTO),
    HOME_VIDEOS("Home Videos", MediaType.HOME_VIDEO),
    FOLDERS("Folders", MediaType.FOLDER),
    GENRES("Genres", MediaType.GENRE),
}

data class FavoritesUiState(
    val selectedTab: FavoritesTab = FavoritesTab.ALL,
    val favoritesByType: Map<MediaType, List<MediaItem>> = emptyMap(),
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val ambientGlowEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val allItems: List<MediaItem>
        get() = favoritesByType.values.flatten()

    fun itemsForTab(tab: FavoritesTab): List<MediaItem> =
        if (tab.mediaType == null) allItems else favoritesByType[tab.mediaType].orEmpty()

    val visibleItems: List<MediaItem>
        get() = itemsForTab(selectedTab)
}

@HiltViewModel
class FavoritesViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FavoritesUiState())
    val uiState: StateFlow<FavoritesUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                _uiState.update {
                    it.copy(
                        cardBadgeConfig = prefs.cardBadgeConfig,
                        ambientGlowEnabled = prefs.ambientBackdropGlow,
                    )
                }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = libraryRepository.getFavorites(type = null)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(favoritesByType = res.data, isLoading = false, errorMessage = null)
                }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun selectTab(tab: FavoritesTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun removeFromFavorites(item: MediaItem) {
        viewModelScope.launch {
            if (mediaDetailsRepository.setFavorite(item.id, false) is AppResult.Success) {
                _uiState.update { state ->
                    val updated = state.favoritesByType.mapValues { (_, list) ->
                        list.filterNot { it.id == item.id }
                    }
                    state.copy(favoritesByType = updated)
                }
            }
        }
    }
}

@Composable
fun FavoritesScreen(
    onItemClick: (MediaItem) -> Unit,
    onPlayItem: (MediaItem) -> Unit,
    onPersonClick: (personId: String, name: String) -> Unit = { _, _ -> },
    onCollectionClick: (collectionId: String, title: String) -> Unit = { _, _ -> },
    onPlaylistClick: (playlistId: String, title: String) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    showBackButton: Boolean = true,
    viewModel: FavoritesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    val extended = SolsticeTheme.extended
    var contextItem by remember { mutableStateOf<MediaItem?>(null) }

    val handleOpen: (MediaItem) -> Unit = { item ->
        when (item.type) {
            MediaType.PERSON -> onPersonClick(item.id, item.name)
            MediaType.BOX_SET -> onCollectionClick(item.id, item.name)
            MediaType.PLAYLIST -> onPlaylistClick(item.id, item.name)
            else -> onItemClick(item)
        }
    }

    SolsticeAmbientCanvas(
        glowColor = extended.tileRose,
        glowAlpha = 0.14f,
        enabled = state.ambientGlowEnabled,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (layoutInfo.isTv) layoutInfo.verticalSafePadding else 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = layoutInfo.horizontalSafePadding),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!layoutInfo.isTv && showBackButton) {
                    SolsticeCircularGlassIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        onClick = onBack,
                        size = 44.dp,
                    )
                }
                SolsticeSectionHeader(
                    title = "Favorites",
                    accentPeriod = true,
                    countText = "${state.visibleItems.size} saved",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 15-tab horizontal scrollable glass pill strip
            LazyRow(
                contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
            ) {
                items(FavoritesTab.entries, key = { it.name }) { tab ->
                    val count = state.itemsForTab(tab).size
                    val label = if (count > 0) "${tab.label} ($count)" else tab.label
                    SolsticeFilterChip(
                        label = label,
                        selected = state.selectedTab == tab,
                        onClick = { viewModel.selectTab(tab) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> SolsticePosterRowSkeleton(itemCount = layoutInfo.posterGridColumns)
                    state.errorMessage != null -> Box(
                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                    ) {
                        SolsticeErrorBanner(message = state.errorMessage!!, onRetry = viewModel::refresh)
                    }
                    state.visibleItems.isEmpty() -> SolsticeEmptyState(
                        title = "No favorites in ${state.selectedTab.label}",
                        message = "Tap the heart icon on any title, episode, artist, or person to keep it close.",
                        icon = Icons.Rounded.FavoriteBorder,
                    )
                    else -> {
                        val isWideTab = state.selectedTab in setOf(
                            FavoritesTab.EPISODES,
                            FavoritesTab.CHANNELS,
                            FavoritesTab.PHOTOS,
                            FavoritesTab.HOME_VIDEOS,
                        )
                        val cols = when {
                            isWideTab -> layoutInfo.backdropGridColumns
                            state.selectedTab == FavoritesTab.GENRES -> if (layoutInfo.isTv) 4 else 2
                            else -> layoutInfo.posterGridColumns
                        }

                        val jewelPalette = remember(extended) {
                            listOf(
                                extended.tileLime,
                                extended.tileViolet,
                                extended.tileCyan,
                                extended.tileRose,
                                extended.tileTangerine,
                                extended.tileOrchid,
                            )
                        }

                        ProvideSolsticePivotScroll {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(cols),
                                contentPadding = PaddingValues(
                                    start = layoutInfo.horizontalSafePadding,
                                    end = layoutInfo.horizontalSafePadding,
                                    bottom = if (layoutInfo.isTv) 48.dp else 28.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap + 4.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(state.visibleItems, key = { idx, item -> "${item.id}_$idx" }) { idx, item ->
                                    when (item.type) {
                                        MediaType.PERSON -> Box(
                                            modifier = Modifier.fillMaxWidth(),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            SolsticePersonCard(
                                                name = item.name,
                                                role = "Favorite",
                                                imageUrl = item.primaryImageUrl,
                                                onClick = { handleOpen(item) },
                                            )
                                        }
                                        MediaType.GENRE -> SolsticeDiscoveryTile(
                                            title = item.name,
                                            icon = Icons.Rounded.AutoAwesome,
                                            accentHue = jewelPalette[idx % jewelPalette.size],
                                            onClick = { handleOpen(item) },
                                        )
                                        MediaType.MUSIC_ALBUM, MediaType.MUSIC_ARTIST, MediaType.AUDIO -> SolsticeSquareCard(
                                            title = item.name,
                                            subtitle = item.toSolsticeCardSubtitle(),
                                            imageUrl = item.primaryImageUrl,
                                            onClick = { handleOpen(item) },
                                            onLongClick = { contextItem = item },
                                        )
                                        MediaType.EPISODE, MediaType.LIVE_TV_CHANNEL, MediaType.PHOTO, MediaType.HOME_VIDEO -> SolsticeBackdropCard(
                                            title = item.name,
                                            subtitle = item.toSolsticeCardSubtitle(),
                                            imageUrl = item.thumbImageUrl ?: item.backdropImageUrl ?: item.primaryImageUrl,
                                            isLive = item.type == MediaType.LIVE_TV_CHANNEL,
                                            progress = if (item.userData.hasResumePosition) item.progressFraction else null,
                                            onClick = { handleOpen(item) },
                                            onLongClick = { contextItem = item },
                                        )
                                        else -> SolsticePosterCard(
                                            title = item.name,
                                            subtitle = item.toSolsticeCardSubtitle(),
                                            imageUrl = item.primaryImageUrl,
                                            badges = item.toSolsticeCardBadges(state.cardBadgeConfig),
                                            onClick = { handleOpen(item) },
                                            onLongClick = { contextItem = item },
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

    contextItem?.let { item ->
        SolsticeContextSheet(
            visible = true,
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            onDismiss = { contextItem = null },
            actions = listOf(
                SolsticeContextAction("play", "Play", Icons.Rounded.PlayArrow) { onPlayItem(item) },
                SolsticeContextAction("details", "Open Details", Icons.Rounded.Info) { handleOpen(item) },
                SolsticeContextAction(
                    id = "unfavorite",
                    label = "Remove from Favorites",
                    icon = Icons.Rounded.FavoriteBorder,
                    isDestructive = true,
                ) { viewModel.removeFromFavorites(item) },
            ),
        )
    }
}
