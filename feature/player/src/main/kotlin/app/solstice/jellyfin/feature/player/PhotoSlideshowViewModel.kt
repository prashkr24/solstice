package app.solstice.jellyfin.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.PhotoItem
import app.solstice.jellyfin.core.model.PhotoPreferences
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.model.repository.PhotoRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PhotoSlideshowUiState(
    val folderId: String = "",
    val photos: List<PhotoItem> = emptyList(),
    val currentIndex: Int = 0,
    val isSlideshowPlaying: Boolean = false,
    val activeFilter: VideoFilterConfig = VideoFilterConfig(),
    val photoPreferences: PhotoPreferences = PhotoPreferences(),
    val showFilterDrawer: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
) {
    val currentPhoto: PhotoItem?
        get() = photos.getOrNull(currentIndex)
}

@HiltViewModel
class PhotoSlideshowViewModel @Inject constructor(
    private val photoRepository: PhotoRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhotoSlideshowUiState())
    val uiState: StateFlow<PhotoSlideshowUiState> = _uiState.asStateFlow()

    private var loadedFolderId: String? = null
    private var slideshowJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(photoPreferences = prefs.photo) }
            }
        }
    }

    fun loadFolder(folderId: String, startItemId: String? = null, autoPlay: Boolean = false) {
        if (loadedFolderId == folderId && _uiState.value.photos.isNotEmpty()) return
        loadedFolderId = folderId

        viewModelScope.launch {
            _uiState.update { it.copy(folderId = folderId, isLoading = true, errorMessage = null) }
            when (val res = photoRepository.getFolderPhotos(folderId)) {
                is AppResult.Success -> {
                    val items = res.data
                    val startIdx = startItemId?.let { id ->
                        items.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                    } ?: 0
                    val firstPhoto = items.getOrNull(startIdx)
                    val savedFilter = firstPhoto?.let {
                        photoRepository.getPhotoFilter(it.id, folderId)
                    } ?: VideoFilterConfig()

                    _uiState.update {
                        it.copy(
                            photos = items,
                            currentIndex = startIdx,
                            activeFilter = savedFilter,
                            isLoading = false,
                            isSlideshowPlaying = autoPlay && items.size > 1,
                        )
                    }
                    if (autoPlay && items.size > 1) {
                        startSlideshowLoop()
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun nextPhoto() {
        val state = _uiState.value
        if (state.photos.isEmpty()) return
        val nextIdx = (state.currentIndex + 1) % state.photos.size
        selectIndex(nextIdx)
    }

    fun previousPhoto() {
        val state = _uiState.value
        if (state.photos.isEmpty()) return
        val prevIdx = if (state.currentIndex - 1 < 0) state.photos.lastIndex else state.currentIndex - 1
        selectIndex(prevIdx)
    }

    fun selectIndex(index: Int) {
        val state = _uiState.value
        val target = state.photos.getOrNull(index) ?: return
        _uiState.update { it.copy(currentIndex = index) }
        viewModelScope.launch {
            val savedFilter = photoRepository.getPhotoFilter(target.id, state.folderId)
            _uiState.update { it.copy(activeFilter = savedFilter) }
        }
    }

    fun toggleSlideshow() {
        val nextPlaying = !_uiState.value.isSlideshowPlaying
        _uiState.update { it.copy(isSlideshowPlaying = nextPlaying) }
        if (nextPlaying) {
            startSlideshowLoop()
        } else {
            slideshowJob?.cancel()
        }
    }

    fun toggleFilterDrawer(show: Boolean? = null) {
        _uiState.update { it.copy(showFilterDrawer = show ?: !it.showFilterDrawer) }
    }

    fun updateFilter(filter: VideoFilterConfig, applyToAlbum: Boolean = false) {
        _uiState.update { it.copy(activeFilter = filter) }
        val current = _uiState.value.currentPhoto ?: return
        val targetId = if (applyToAlbum) _uiState.value.folderId else current.id
        viewModelScope.launch {
            photoRepository.savePhotoFilter(
                itemId = targetId,
                filter = filter,
                applyToAlbum = applyToAlbum,
            )
        }
    }

    fun rotateClockwise() {
        val current = _uiState.value.activeFilter
        updateFilter(current.copy(rotationDegrees = (current.rotationDegrees + 90) % 360))
    }

    fun resetFilter() {
        updateFilter(VideoFilterConfig())
    }

    private fun startSlideshowLoop() {
        slideshowJob?.cancel()
        slideshowJob = viewModelScope.launch {
            while (isActive && _uiState.value.isSlideshowPlaying) {
                val intervalMs = _uiState.value.photoPreferences.slideshowDurationMs.coerceIn(1_000L, 30_000L)
                delay(intervalMs)
                if (_uiState.value.isSlideshowPlaying) {
                    nextPhoto()
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        slideshowJob?.cancel()
    }
}
