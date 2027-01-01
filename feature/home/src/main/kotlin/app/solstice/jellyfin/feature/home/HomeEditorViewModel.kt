package app.solstice.jellyfin.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.RowViewOptions
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class HomeEditorUiState(
    val rows: List<HomeRowSpec> = emptyList(),
    val libraries: List<LibraryInfo> = emptyList(),
    val syncSource: HomeSyncSource = HomeSyncSource.LOCAL,
    val removedNextUp: List<RemovedNextUpEntry> = emptyList(),
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeEditorViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeEditorUiState())
    val uiState: StateFlow<HomeEditorUiState> = _uiState.asStateFlow()

    init {
        loadEditorState()
    }

    fun loadEditorState() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val (specs, libs, prefs) = combine(
                homeRepository.observeHomeRowSpecs(),
                homeRepository.observeLibraries(),
                settingsRepository.preferences,
            ) { r, l, p -> Triple(r, l, p) }.first()

            val removed = when (val res = homeRepository.getRemovedNextUp()) {
                is AppResult.Success -> res.data
                is AppResult.Error -> emptyList()
            }

            _uiState.update {
                it.copy(
                    rows = specs.sortedBy { row -> row.sortOrder },
                    libraries = libs,
                    syncSource = prefs.home.syncSource,
                    removedNextUp = removed,
                    isLoading = false,
                    hasUnsavedChanges = false,
                )
            }
        }
    }

    fun moveRow(index: Int, delta: Int) {
        val current = _uiState.value.rows.toMutableList()
        val target = index + delta
        if (index !in current.indices || target !in current.indices) return
        val item = current.removeAt(index)
        current.add(target, item)
        val reindexed = current.mapIndexed { idx, row -> row.copy(sortOrder = idx) }
        _uiState.update { it.copy(rows = reindexed, hasUnsavedChanges = true) }
    }

    fun toggleRowEnabled(rowId: String) {
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { if (it.id == rowId) it.copy(enabled = !it.enabled) else it },
                hasUnsavedChanges = true,
            )
        }
    }

    fun cycleRowAspectRatio(rowId: String) {
        val order = listOf(
            ImageAspectRatio.POSTER_2_3,
            ImageAspectRatio.WIDE_16_9,
            ImageAspectRatio.SQUARE_1_1,
        )
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    if (row.id == rowId) {
                        val nextIdx = (order.indexOf(row.viewOptions.aspectRatio) + 1) % order.size
                        row.copy(viewOptions = row.viewOptions.copy(aspectRatio = order[nextIdx]))
                    } else {
                        row
                    }
                },
                hasUnsavedChanges = true,
            )
        }
    }

    fun toggleRowTitles(rowId: String) {
        _uiState.update { state ->
            state.copy(
                rows = state.rows.map { row ->
                    if (row.id == rowId) {
                        row.copy(viewOptions = row.viewOptions.copy(showTitles = !row.viewOptions.showTitles))
                    } else {
                        row
                    }
                },
                hasUnsavedChanges = true,
            )
        }
    }

    fun addRow(
        type: HomeRowType,
        title: String,
        parentLibrary: LibraryInfo? = null,
    ) {
        val defaultAspect = when (type) {
            HomeRowType.CONTINUE_WATCHING,
            HomeRowType.NEXT_UP,
            HomeRowType.CONTINUE_WATCHING_COMBINED,
            HomeRowType.TV_PROGRAMS,
            HomeRowType.RECORDINGS,
            -> ImageAspectRatio.WIDE_16_9
            else -> ImageAspectRatio.POSTER_2_3
        }
        val newSpec = HomeRowSpec(
            id = "row_${UUID.randomUUID().toString().take(8)}",
            type = type,
            title = title.ifBlank { type.displayLabel() },
            parentId = parentLibrary?.id,
            collectionType = parentLibrary?.collectionType,
            viewOptions = RowViewOptions(aspectRatio = defaultAspect),
            enabled = true,
            sortOrder = _uiState.value.rows.size,
        )
        _uiState.update { state ->
            state.copy(
                rows = state.rows + newSpec,
                hasUnsavedChanges = true,
                statusMessage = "Added \"${newSpec.title}\"",
            )
        }
    }

    fun deleteRow(rowId: String) {
        _uiState.update { state ->
            val filtered = state.rows
                .filterNot { it.id == rowId }
                .mapIndexed { idx, row -> row.copy(sortOrder = idx) }
            state.copy(rows = filtered, hasUnsavedChanges = true)
        }
    }

    fun selectSyncSource(source: HomeSyncSource) {
        _uiState.update { it.copy(syncSource = source, hasUnsavedChanges = true) }
    }

    fun applyPreset(presetId: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = homeRepository.applyHomePreset(presetId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            rows = res.data.sortedBy { r -> r.sortOrder },
                            isSaving = false,
                            hasUnsavedChanges = false,
                            statusMessage = "Applied preset",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSaving = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun saveChanges() {
        viewModelScope.launch {
            val state = _uiState.value
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            when (val res = homeRepository.saveHomeRowSpecs(state.rows, state.syncSource)) {
                is AppResult.Success -> {
                    settingsRepository.updatePreferences { prefs ->
                        prefs.copy(home = prefs.home.copy(syncSource = state.syncSource))
                    }
                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            hasUnsavedChanges = false,
                            statusMessage = "Home layout saved",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSaving = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun restoreToNextUp(seriesId: String) {
        viewModelScope.launch {
            when (val res = homeRepository.restoreToNextUp(seriesId)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            removedNextUp = state.removedNextUp.filterNot { it.seriesId == seriesId },
                            statusMessage = "Restored to Next Up",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.message) }
                }
            }
        }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }
}

fun HomeRowType.displayLabel(): String = when (this) {
    HomeRowType.CONTINUE_WATCHING -> "Continue Watching"
    HomeRowType.NEXT_UP -> "Next Up"
    HomeRowType.CONTINUE_WATCHING_COMBINED -> "Continue & Next Up (Combined)"
    HomeRowType.RECENTLY_ADDED -> "Recently Added"
    HomeRowType.RECENTLY_RELEASED -> "Recently Released"
    HomeRowType.GENRES -> "Genres"
    HomeRowType.STUDIOS -> "Studios"
    HomeRowType.FAVORITES -> "Favorites"
    HomeRowType.RECORDINGS -> "DVR Recordings"
    HomeRowType.TV_PROGRAMS -> "Live TV On Now"
    HomeRowType.TV_CHANNELS -> "Live TV Channels"
    HomeRowType.SUGGESTIONS -> "Suggestions For You"
    HomeRowType.BY_PARENT -> "Library Shelf"
    HomeRowType.GET_ITEMS -> "Custom Filter Shelf"
    HomeRowType.CUSTOM_ENDPOINT -> "Custom Server Endpoint"
}

fun HomeSyncSource.displayLabel(): String = when (this) {
    HomeSyncSource.LOCAL -> "Local Device"
    HomeSyncSource.SERVER_PROFILE -> "Jellyfin Profile"
    HomeSyncSource.PLUGIN -> "Companion Plugin"
    HomeSyncSource.WEB_CONFIG -> "Jellyfin Web"
    HomeSyncSource.DEFAULT -> "Solstice Default"
}
