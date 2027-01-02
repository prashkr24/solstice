package app.solstice.jellyfin.feature.library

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.designsystem.adaptive.LocalAdaptiveLayoutInfo
import app.solstice.jellyfin.core.designsystem.components.SolsticeCircularGlassIconButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeEmptyState
import app.solstice.jellyfin.core.designsystem.components.SolsticeErrorBanner
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticeSectionHeader
import app.solstice.jellyfin.core.designsystem.components.SolsticeShimmerBox
import app.solstice.jellyfin.core.designsystem.components.formatSolsticeRuntime
import app.solstice.jellyfin.core.designsystem.components.toSolsticeCardSubtitle
import app.solstice.jellyfin.core.designsystem.motion.ProvideSolsticePivotScroll
import app.solstice.jellyfin.core.designsystem.motion.SolsticeAmbientCanvas
import app.solstice.jellyfin.core.designsystem.motion.rememberAmbientGlowColor
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.motion.solsticeTvFocusable
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import coil3.compose.AsyncImage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlaylistDetailUiState(
    val playlistId: String = "",
    val title: String = "Playlist",
    val items: List<MediaItem> = emptyList(),
    val backdropUrl: String? = null,
    val ambientGlowEnabled: Boolean = true,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val deleted: Boolean = false,
)

@HiltViewModel
class PlaylistDetailViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlaylistDetailUiState())
    val uiState: StateFlow<PlaylistDetailUiState> = _uiState.asStateFlow()

    private var loadedId: String? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                _uiState.update { it.copy(ambientGlowEnabled = prefs.ambientBackdropGlow) }
            }
        }
    }

    fun load(playlistId: String, title: String?) {
        if (loadedId == playlistId) return
        loadedId = playlistId
        _uiState.update {
            it.copy(
                playlistId = playlistId,
                title = title?.takeIf { t -> t.isNotBlank() } ?: "Playlist",
                isLoading = true,
                errorMessage = null,
            )
        }
        refresh()
    }

    fun refresh() {
        val id = _uiState.value.playlistId
        if (id.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            when (val res = libraryRepository.getPlaylistItems(id)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        items = res.data,
                        backdropUrl = res.data.firstOrNull()?.backdropImageUrl ?: res.data.firstOrNull()?.primaryImageUrl,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
            }
        }
    }

    fun moveItem(fromIndex: Int, toIndex: Int) {
        val items = _uiState.value.items
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val item = items[fromIndex]
        val reordered = items.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        _uiState.update { it.copy(items = reordered) }

        val playlistId = _uiState.value.playlistId
        viewModelScope.launch {
            when (val res = libraryRepository.movePlaylistItem(playlistId, item.id, toIndex)) {
                is AppResult.Success -> Unit
                is AppResult.Error -> {
                    _uiState.update { it.copy(items = items, snackbarMessage = res.message) }
                }
            }
        }
    }

    fun removeItem(item: MediaItem) {
        val playlistId = _uiState.value.playlistId
        val previous = _uiState.value.items
        _uiState.update { it.copy(items = previous.filterNot { m -> m.id == item.id }) }
        viewModelScope.launch {
            when (val res = libraryRepository.removeFromPlaylist(playlistId, listOf(item.id))) {
                is AppResult.Success -> _uiState.update { it.copy(snackbarMessage = "Removed \"${item.name}\"") }
                is AppResult.Error -> _uiState.update { it.copy(items = previous, snackbarMessage = res.message) }
            }
        }
    }

    fun createNewPlaylist(name: String, onCreated: (MediaItem) -> Unit = {}) {
        if (name.isBlank()) return
        viewModelScope.launch {
            when (val res = libraryRepository.createPlaylist(name.trim(), emptyList(), null)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(snackbarMessage = "Created \"${res.data.name}\"") }
                    onCreated(res.data)
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun deletePlaylist() {
        val playlistId = _uiState.value.playlistId
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.deleteItem(playlistId)) {
                is AppResult.Success -> _uiState.update { it.copy(deleted = true) }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}

@Composable
fun PlaylistDetailScreen(
    playlistId: String,
    title: String? = null,
    onItemClick: (MediaItem) -> Unit,
    onPlayQueue: (itemIds: List<String>, shuffle: Boolean) -> Unit,
    onPlaylistCreated: (playlistId: String, title: String) -> Unit = { _, _ -> },
    onBack: () -> Unit = {},
    viewModel: PlaylistDetailViewModel = hiltViewModel(),
) {
    LaunchedEffect(playlistId, title) {
        viewModel.load(playlistId, title)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutInfo = LocalAdaptiveLayoutInfo.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(state.deleted) {
        if (state.deleted) onBack()
    }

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
                    countText = "${state.items.size} items",
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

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
                item(key = "newPlaylist") {
                    SolsticeGlassPillButton(
                        text = "New Playlist",
                        icon = Icons.Rounded.Add,
                        onClick = { showCreateDialog = true },
                    )
                }
                item(key = "delete") {
                    SolsticeGlassPillButton(
                        text = "Delete",
                        icon = Icons.Rounded.Delete,
                        onClick = { showDeleteConfirm = true },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> {
                        Column(
                            modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            repeat(5) {
                                SolsticeShimmerBox(
                                    modifier = Modifier.fillMaxWidth().height(74.dp),
                                    shape = RoundedCornerShape(14.dp),
                                )
                            }
                        }
                    }

                    state.errorMessage != null -> Box(
                        modifier = Modifier.padding(horizontal = layoutInfo.horizontalSafePadding),
                    ) {
                        SolsticeErrorBanner(message = state.errorMessage!!, onRetry = viewModel::refresh)
                    }

                    state.items.isEmpty() -> SolsticeEmptyState(
                        title = "Playlist is empty",
                        message = "Use the context menu on any movie, episode, or song to add it here.",
                        icon = Icons.Rounded.PlaylistPlay,
                    )

                    else -> {
                        ProvideSolsticePivotScroll {
                            LazyColumn(
                                contentPadding = PaddingValues(
                                    start = layoutInfo.horizontalSafePadding,
                                    end = layoutInfo.horizontalSafePadding,
                                    bottom = if (layoutInfo.isTv) 48.dp else navBottomInset + 32.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                itemsIndexed(state.items, key = { idx, item -> "${item.id}_$idx" }) { index, item ->
                                    PlaylistEntryRow(
                                        index = index,
                                        totalCount = state.items.size,
                                        item = item,
                                        onPlayFromHere = {
                                            val queue = state.items.drop(index).map { it.id }
                                            onPlayQueue(queue, false)
                                        },
                                        onOpenDetails = { onItemClick(item) },
                                        onMoveUp = { viewModel.moveItem(index, index - 1) },
                                        onMoveDown = { viewModel.moveItem(index, index + 1) },
                                        onRemove = { viewModel.removeItem(item) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create Playlist Modal
    var newName by remember(showCreateDialog) { mutableStateOf("") }
    SolsticeAdaptiveModal(
        visible = showCreateDialog,
        title = "Create Playlist",
        onDismiss = { showCreateDialog = false },
    ) { firstFocus ->
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                placeholder = { Text("Playlist name...") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = SolsticeTheme.colorScheme.primary,
                    unfocusedBorderColor = SolsticeTheme.extended.glassBorder,
                    focusedTextColor = SolsticeTheme.colorScheme.onBackground,
                    unfocusedTextColor = SolsticeTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(firstFocus),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
            ) {
                SolsticeGlassPillButton(text = "Cancel", onClick = { showCreateDialog = false })
                SolsticePrimaryPillButton(
                    text = "Create",
                    enabled = newName.isNotBlank(),
                    onClick = {
                        viewModel.createNewPlaylist(newName) { created ->
                            onPlaylistCreated(created.id, created.name)
                        }
                        showCreateDialog = false
                    },
                )
            }
        }
    }

    // Delete Playlist Confirmation Modal
    SolsticeAdaptiveModal(
        visible = showDeleteConfirm,
        title = "Delete Playlist?",
        subtitle = "This removes \"${state.title}\" from your Jellyfin server. Media files are untouched.",
        onDismiss = { showDeleteConfirm = false },
    ) { firstFocus ->
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
        ) {
            SolsticeGlassPillButton(
                text = "Cancel",
                onClick = { showDeleteConfirm = false },
                modifier = Modifier.focusRequester(firstFocus),
            )
            SolsticePrimaryPillButton(
                text = "Delete Playlist",
                icon = Icons.Rounded.Delete,
                onClick = {
                    showDeleteConfirm = false
                    viewModel.deletePlaylist()
                },
            )
        }
    }
}

@Composable
private fun PlaylistEntryRow(
    index: Int,
    totalCount: Int,
    item: MediaItem,
    onPlayFromHere: () -> Unit,
    onOpenDetails: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    val colorScheme = SolsticeTheme.colorScheme
    val extended = SolsticeTheme.extended
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colorScheme.surfaceContainerLow, shape)
            .border(1.dp, extended.glassBorder, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "%02d".format(index + 1),
            style = SolsticeTheme.typography.labelLarge,
            color = colorScheme.primary,
            modifier = Modifier.width(28.dp),
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .solsticeTvFocusable(
                    shape = RoundedCornerShape(10.dp),
                    onClick = onPlayFromHere,
                    onLongClick = onOpenDetails,
                    focusedScale = 1.02f,
                    ringWidth = 2.dp,
                    ringGap = 1.5.dp,
                    showGlowHalo = false,
                    role = Role.Button,
                )
                .padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AsyncImage(
                model = item.primaryImageUrl ?: item.thumbImageUrl,
                contentDescription = item.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 52.dp, height = 52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorScheme.surfaceContainerHigh),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = SolsticeTheme.typography.titleMedium,
                    color = colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = item.toSolsticeCardSubtitle().ifBlank { formatSolsticeRuntime(item.runTimeMs).orEmpty() },
                    style = SolsticeTheme.typography.labelMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Reorder & remove controls (D-pad & touch friendly)
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.ArrowUpward,
            contentDescription = "Move up",
            enabled = index > 0,
            onClick = onMoveUp,
            size = 38.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.ArrowDownward,
            contentDescription = "Move down",
            enabled = index < totalCount - 1,
            onClick = onMoveDown,
            size = 38.dp,
        )
        SolsticeCircularGlassIconButton(
            icon = Icons.Rounded.RemoveCircleOutline,
            contentDescription = "Remove from playlist",
            onClick = onRemove,
            size = 38.dp,
        )
    }
}
