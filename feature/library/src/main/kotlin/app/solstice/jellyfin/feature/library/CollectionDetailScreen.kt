package app.solstice.jellyfin.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CollectionsBookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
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
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextAction
import app.solstice.jellyfin.core.designsystem.components.SolsticeContextSheet
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterCard
import app.solstice.jellyfin.core.designsystem.components.SolsticePosterRowSkeleton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardBadges
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.LibraryViewOptions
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

data class CollectionDetailUiState(
    val collectionId: String = "",
    val title: String = "Collection",
    val overview: String? = null,
    val backdropUrl: String? = null,
    val items: List<MediaItem> = emptyList(),
    val separateTypes: Boolean = false,
    val viewOptions: LibraryViewOptions = LibraryViewOptions(),
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val ambientGlowEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val groupedByType: List<Pair<String, List<MediaItem>>>
        get() {
            val order = listOf(
                MediaType.MOVIE to "Movies",
                MediaType.SERIES to "TV Shows",
                MediaType.EPISODE to "Episodes",
                MediaType.MUSIC_ALBUM to "Albums",
                MediaType.BOX_SET to "Collections",
            )
            val grouped = items.groupBy { it.type }
            val result = mutableListOf<Pair<String, List<MediaItem>>>()
            order.forEach { (type, label) ->
                grouped[type]?.takeIf { it.isNotEmpty() }?.let { result += label to it }
            }
            val knownTypes = order.map { it.first }.toSet()
            val others = items.filter { it.type !in knownTypes }
            if (others.isNotEmpty()) result += "Other" to others
            return result
        }
}

@HiltViewModel
class CollectionDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CollectionDetailUiState())
    val uiState: StateFlow<CollectionDetailUiState> = _uiState.asStateFlow()

    private var loadedId: String? = null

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
    }

    fun load(collectionId: String, title: String?) {
        if (loadedId == collectionId) return
        loadedId = collectionId
        _uiState.update {
            it.copy(
                collectionId = collectionId,
                title = title?.takeIf { t -> t.isNotBlank() } ?: "Collection",
                isLoading = true,
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            libraryRepository.observeViewOptions(collectionId).collectLatest { opts ->
                _uiState.update { it.copy(viewOptions = opts, separateTypes = opts.separateCollectionTypes) }
            }
        }
        refresh()
    }

    fun refresh() {
        val id = _uiState.value.collectionId
        if (id.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val details = mediaDetailsRepository.getItemDetails(id)
            if (details is AppResult.Success) {
                val meta = details.data.item
                _uiState.update {
                    it.copy(
                        title = meta.name,
                        overview = meta.overview,
                        backdropUrl = meta.backdropImageUrl ?: meta.primaryImageUrl,
                    )
                }
            }
            when (val res = libraryRepository.getCollectionItems(id)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        items = res.data,
                        backdropUrl = it.backdropUrl ?: res.data.firstOrNull()?.backdropImageUrl,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun toggleSeparateTypes() {
        val next = !_uiState.value.separateTypes
        val updated = _uiState.value.viewOptions.copy(separateCollectionTypes = next)
        _uiState.update { it.copy(separateTypes = next, viewOptions = updated) }
        val id = _uiState.value.collectionId
        viewModelScope.launch { libraryRepository.saveViewOptions(id, updated) }
    }

    fun togglePlayed(item: MediaItem) {
        val next = !item.userData.played
        viewModelScope.launch {
            if (mediaDetailsRepository.setPlayed(item.id, next) is AppResult.Success) {
                _uiState.update { s ->
                    s.copy(items = s.items.map { if (it.id == item.id) it.copy(userData = it.userData.copy(played = next)) else it })
                }
            }
        }
    }

    fun toggleFavorite(item: MediaItem) {
        val next = !item.userData.isFavorite
        viewModelScope.launch {
            if (mediaDetailsRepository.setFavorite(item.id, next) is AppResult.Success) {
                _uiState.update { s ->
                    s.copy(items = s.items.map { if (it.id == item.id) it.copy(userData = it.userData.copy(isFavorite = next)) else it })
                }
            }
        }
    }
}

@Composable
fun CollectionDetailScreen(
    collectionId: String,
    title: String? = null,
    onItemClick: (MediaItem) -> Unit,
    onPlayQueue: (itemIds: List<String>, shuffle: Boolean) -> Unit,
    onBack: () -> Unit = {},
    viewModel: CollectionDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(collectionId, title) {
        viewModel.load(collectionId, title)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    var contextItem by remember { mutableStateOf<MediaItem?>(null) }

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
                    title = state.title,
                    accentPeriod = true,
                    countText = "${state.items.size} titles",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Collection Actions Row: Play All, Shuffle, Wholphin separateTypes toggle
            LazyRow(
                contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.solsticeFocusGroup(),
            ) {
                item(key = "playAll") {
                    SolsticePrimaryPillButton(
                        text = "Play All",
                        icon = Icons.Rounded.PlayArrow,
                        enabled = state.items.isNotEmpty(),
                        onClick = { onPlayQueue(state.items.map { it.id }, false) },
                    )
                }
                item(key = "shuffle") {
                    SolsticeGlassPillButton(
                        text = "Shuffle",
                        icon = Icons.Rounded.Shuffle,
                        enabled = state.items.isNotEmpty(),
                        onClick = { onPlayQueue(state.items.map { it.id }, true) },
                    )
                }
                item(key = "separateTypes") {
                    SolsticeFilterChip(
                        label = "Separate Types",
                        leadingIcon = Icons.Rounded.Category,
                        selected = state.separateTypes,
                        onClick = viewModel::toggleSeparateTypes,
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
                    state.items.isEmpty() -> SolsticeEmptyState(
                        title = "Collection is empty",
                        message = "No titles have been assigned to this collection yet.",
                        icon = Icons.Rounded.CollectionsBookmark,
                    )
                    state.separateTypes -> {
                        ProvideSolsticePivotScroll {
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = if (layoutInfo.isTv) 48.dp else navBottomInset + 32.dp),
                                verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.rowGap),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(state.groupedByType, key = { it.first }) { (groupTitle, groupItems) ->
                                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        SolsticeSectionHeader(
                                            title = groupTitle,
                                            countText = "${groupItems.size}",
                                            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                                        )
                                        LazyRow(
                                            contentPadding = PaddingValues(horizontal = layoutInfo.horizontalSafePadding),
                                            horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                            modifier = Modifier.solsticeFocusGroup(),
                                        ) {
                                            items(groupItems, key = { it.id }) { item ->
                                                SolsticePosterCard(
                                                    title = item.name,
                                                    subtitle = item.toSolsticeCardSubtitle(),
                                                    imageUrl = item.primaryImageUrl,
                                                    badges = item.toSolsticeCardBadges(state.cardBadgeConfig),
                                                    cardWidth = if (layoutInfo.isTv) 152.dp else 130.dp,
                                                    onClick = { onItemClick(item) },
                                                    onLongClick = { contextItem = item },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        ProvideSolsticePivotScroll {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(layoutInfo.posterGridColumns),
                                contentPadding = PaddingValues(
                                    start = layoutInfo.horizontalSafePadding,
                                    end = layoutInfo.horizontalSafePadding,
                                    bottom = if (layoutInfo.isTv) 48.dp else navBottomInset + 32.dp,
                                ),
                                horizontalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap),
                                verticalArrangement = Arrangement.spacedBy(SolsticeTheme.spacing.cardGap + 4.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                items(state.items, key = { it.id }) { item ->
                                    SolsticePosterCard(
                                        title = item.name,
                                        subtitle = item.toSolsticeCardSubtitle(),
                                        imageUrl = item.primaryImageUrl,
                                        badges = item.toSolsticeCardBadges(state.cardBadgeConfig),
                                        onClick = { onItemClick(item) },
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

    contextItem?.let { item ->
        SolsticeContextSheet(
            visible = true,
            title = item.name,
            subtitle = item.toSolsticeCardSubtitle(),
            onDismiss = { contextItem = null },
            actions = listOf(
                SolsticeContextAction("play", "Play", Icons.Rounded.PlayArrow) {
                    onPlayQueue(listOf(item.id), false)
                },
                SolsticeContextAction(
                    "watched",
                    if (item.userData.played) "Mark Unwatched" else "Mark Watched",
                    if (item.userData.played) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                ) { viewModel.togglePlayed(item) },
                SolsticeContextAction(
                    "favorite",
                    if (item.userData.isFavorite) "Remove Favorite" else "Add to Favorites",
                    if (item.userData.isFavorite) Icons.Rounded.FavoriteBorder else Icons.Rounded.Favorite,
                ) { viewModel.toggleFavorite(item) },
                SolsticeContextAction("details", "Open Details", Icons.Rounded.Info) {
                    onItemClick(item)
                },
            ),
        )
    }
}
