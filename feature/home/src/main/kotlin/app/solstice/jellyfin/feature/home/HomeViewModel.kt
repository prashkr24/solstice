package app.solstice.jellyfin.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.HomeFeedState
import app.solstice.jellyfin.core.model.HomeRowData
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeContextMenuState(
    val item: MediaItem,
    val rowType: HomeRowType?,
)

data class HomeUiState(
    val feed: HomeFeedState = HomeFeedState(),
    val libraries: List<LibraryInfo> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val isInitialLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val isFindingSurprise: Boolean = false,
    val focusedBackdropUrl: String? = null,
    val contextMenu: HomeContextMenuState? = null,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
) {
    val heroItems: List<MediaItem>
        get() = if (feed.heroItems.isNotEmpty()) {
            feed.heroItems
        } else {
            feed.rows.asSequence()
                .flatMap { it.items.asSequence() }
                .distinctBy { it.id }
                .take(6)
                .toList()
        }

    val visibleRows: List<HomeRowData>
        get() = feed.rows.filter { it.spec.enabled && (it.items.isNotEmpty() || it.isLoading) }

    val primaryContinueItem: MediaItem?
        get() = feed.rows
            .firstOrNull {
                it.spec.type == HomeRowType.CONTINUE_WATCHING ||
                    it.spec.type == HomeRowType.CONTINUE_WATCHING_COMBINED ||
                    it.spec.type == HomeRowType.NEXT_UP
            }
            ?.items
            ?.firstOrNull()
}

sealed interface HomeNavEvent {
    data class OpenItemDetail(val itemId: String, val mediaType: MediaType) : HomeNavEvent
    data class PlayItem(val itemId: String, val startPositionMs: Long? = null) : HomeNavEvent
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val libraryRepository: LibraryRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<HomeNavEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<HomeNavEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            combine(
                homeRepository.observeHomeFeed(),
                homeRepository.observeLibraries(),
                settingsRepository.preferences,
            ) { feed, libraries, prefs ->
                Triple(feed, libraries, prefs)
            }
                .catch { err ->
                    _uiState.update {
                        it.copy(
                            isInitialLoading = false,
                            errorMessage = err.message ?: "Failed to load home feed.",
                        )
                    }
                }
                .collect { (feed, libraries, prefs) ->
                    _uiState.update { current ->
                        val fallbackBackdrop = current.focusedBackdropUrl
                            ?: feed.heroItems.firstOrNull()?.let { it.backdropImageUrl ?: it.primaryImageUrl }
                        current.copy(
                            feed = feed,
                            libraries = libraries,
                            preferences = prefs,
                            isInitialLoading = false,
                            isRefreshing = feed.isRefreshing,
                            focusedBackdropUrl = fallbackBackdrop,
                        )
                    }
                }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
            when (val res = homeRepository.refreshHome()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isRefreshing = false, isInitialLoading = false) }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isRefreshing = false,
                            isInitialLoading = false,
                            errorMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun onFocusedBackdropChanged(backdropUrl: String?) {
        if (!backdropUrl.isNullOrBlank()) {
            _uiState.update { it.copy(focusedBackdropUrl = backdropUrl) }
        }
    }

    fun openContextMenu(item: MediaItem, rowType: HomeRowType?) {
        _uiState.update { it.copy(contextMenu = HomeContextMenuState(item = item, rowType = rowType)) }
    }

    fun dismissContextMenu() {
        _uiState.update { it.copy(contextMenu = null) }
    }

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch {
            val nextFav = !item.userData.isFavorite
            when (val res = mediaDetailsRepository.setFavorite(item.id, nextFav)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (nextFav) "Added to Favorites" else "Removed from Favorites",
                        )
                    }
                    homeRepository.refreshHome()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.message) }
                }
            }
        }
    }

    fun toggleWatched(item: MediaItem) {
        viewModelScope.launch {
            val nextPlayed = !item.userData.played
            when (val res = mediaDetailsRepository.setPlayed(item.id, nextPlayed)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (nextPlayed) "Marked as watched" else "Marked as unwatched",
                        )
                    }
                    homeRepository.refreshHome()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.message) }
                }
            }
        }
    }

    fun removeFromNextUp(item: MediaItem) {
        val seriesId = item.seriesId ?: item.id
        val seriesName = item.seriesName ?: item.name
        viewModelScope.launch {
            when (val res = homeRepository.removeFromNextUp(seriesId, seriesName)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(statusMessage = "Hidden \"$seriesName\" from Next Up") }
                    homeRepository.refreshHome()
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun removeFromContinueWatching(item: MediaItem) {
        viewModelScope.launch {
            when (val res = homeRepository.removeFromContinueWatching(item.id)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(statusMessage = "Removed from Continue Watching") }
                    homeRepository.refreshHome()
                }
                is AppResult.Error -> _uiState.update { it.copy(errorMessage = res.message) }
            }
        }
    }

    fun triggerSurpriseMe() {
        viewModelScope.launch {
            _uiState.update { it.copy(isFindingSurprise = true, errorMessage = null) }
            when (val res = libraryRepository.getRandomItem(libraryId = null)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isFindingSurprise = false) }
                    val picked = res.data
                    if (picked != null) {
                        _events.tryEmit(HomeNavEvent.OpenItemDetail(picked.id, picked.type))
                    } else {
                        _uiState.update { it.copy(statusMessage = "No items available for Surprise Me yet.") }
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isFindingSurprise = false,
                            errorMessage = res.message,
                        )
                    }
                }
            }
        }
    }

    fun triggerQuickContinue() {
        val item = _uiState.value.primaryContinueItem
        if (item != null) {
            _events.tryEmit(
                HomeNavEvent.PlayItem(
                    itemId = item.id,
                    startPositionMs = item.userData.playbackPositionMs.takeIf { it > 0L },
                ),
            )
        } else {
            _uiState.update { it.copy(statusMessage = "Nothing in progress yet — pick a spotlight title!") }
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }
}
