package app.solstice.jellyfin.feature.details

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppearancePreferences
import app.solstice.jellyfin.core.model.ItemDetailsBundle
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ItemDetailUiState(
    val itemId: String = "",
    val itemType: MediaType = MediaType.MOVIE,
    val bundle: ItemDetailsBundle? = null,
    val selectedMediaSourceId: String? = null,
    val selectedAudioStreamIndex: Int? = null,
    val selectedSubtitleStreamIndex: Int? = null,
    val subtitlesEnabled: Boolean = true,
    val selectedSeasonId: String? = null,
    val seasonEpisodes: List<MediaItem> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val albumTracks: List<MusicTrack> = emptyList(),
    val userPlaylists: List<MediaItem> = emptyList(),
    val appearance: AppearancePreferences = AppearancePreferences(),
    val seerrEnabled: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val snackbarMessage: String? = null,
    val deletedSuccessfully: Boolean = false,
) {
    val item: MediaItem? get() = bundle?.item

    val activeMediaSource: MediaSourceInfo?
        get() {
            val sources = item?.mediaSources.orEmpty()
            return sources.firstOrNull { it.id == selectedMediaSourceId } ?: sources.firstOrNull()
        }

    val activeThemeSongUrl: String?
        get() = if (appearance.playThemeSongs != ThemeSongVolume.DISABLED) {
            bundle?.themeSongUrls?.firstOrNull()
        } else {
            null
        }

    val canDeleteItem: Boolean
        get() = item?.canDelete == true || appearance.enableMediaManagement
}

@HiltViewModel
class ItemDetailViewModel @Inject constructor(
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val libraryRepository: LibraryRepository,
    private val musicRepository: MusicRepository,
    private val seerrRepository: SeerrRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ItemDetailUiState())
    val uiState: StateFlow<ItemDetailUiState> = _uiState.asStateFlow()

    private var loadedItemId: String? = null
    private var episodesJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collectLatest { prefs ->
                _uiState.update { it.copy(appearance = prefs.appearance) }
            }
        }
        viewModelScope.launch {
            seerrRepository.config.collectLatest { cfg ->
                _uiState.update { it.copy(seerrEnabled = cfg.enabled && cfg.serverUrl.isNotBlank()) }
            }
        }
    }

    fun load(itemId: String, itemType: MediaType) {
        if (loadedItemId == itemId && _uiState.value.bundle != null) return
        loadedItemId = itemId
        _uiState.update {
            it.copy(
                itemId = itemId,
                itemType = itemType,
                isLoading = true,
                errorMessage = null,
                deletedSuccessfully = false,
            )
        }
        refresh()
    }

    fun refresh() {
        val itemId = _uiState.value.itemId
        if (itemId.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            launch { loadUserPlaylists() }
            when (val res = mediaDetailsRepository.getItemDetails(itemId)) {
                is AppResult.Success -> {
                    val bundle = res.data
                    val item = bundle.item
                    val saved = bundle.trackSelection
                    val activeSource = item.mediaSources.firstOrNull { it.id == saved?.mediaSourceId }
                        ?: item.mediaSources.firstOrNull()
                    val audioIdx = saved?.audioStreamIndex
                        ?: activeSource?.defaultAudioStreamIndex
                        ?: activeSource?.audioStreams?.firstOrNull()?.index
                    val subEnabled = saved?.subtitlesEnabled ?: (activeSource?.defaultSubtitleStreamIndex != null)
                    val subIdx = if (subEnabled) {
                        saved?.subtitleStreamIndex ?: activeSource?.defaultSubtitleStreamIndex
                    } else {
                        null
                    }
                    val initialSeasonId = bundle.nextUpEpisode?.seasonId
                        ?: bundle.seasons.firstOrNull()?.id

                    _uiState.update {
                        it.copy(
                            itemType = item.type,
                            bundle = bundle,
                            selectedMediaSourceId = activeSource?.id,
                            selectedAudioStreamIndex = audioIdx,
                            selectedSubtitleStreamIndex = subIdx,
                            subtitlesEnabled = subEnabled,
                            selectedSeasonId = initialSeasonId,
                            seasonEpisodes = bundle.episodes.filter { ep ->
                                initialSeasonId == null || ep.seasonId == initialSeasonId
                            },
                            isLoading = false,
                            errorMessage = null,
                        )
                    }

                    if (item.type == MediaType.SERIES && initialSeasonId != null && _uiState.value.seasonEpisodes.isEmpty()) {
                        selectSeason(initialSeasonId)
                    } else if (item.type == MediaType.SEASON && item.seriesId != null) {
                        loadEpisodesForSeason(item.seriesId!!, item.id)
                    } else if (item.type == MediaType.MUSIC_ALBUM || item.type == MediaType.MUSIC_ARTIST) {
                        loadMusicTracks(item)
                    }
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoading = false, errorMessage = res.message)
                }
            }
        }
    }

    fun selectMediaSource(mediaSourceId: String) {
        val source = _uiState.value.item?.mediaSources?.firstOrNull { it.id == mediaSourceId } ?: return
        val audioIdx = source.defaultAudioStreamIndex ?: source.audioStreams.firstOrNull()?.index
        val subIdx = source.defaultSubtitleStreamIndex
        _uiState.update {
            it.copy(
                selectedMediaSourceId = source.id,
                selectedAudioStreamIndex = audioIdx,
                selectedSubtitleStreamIndex = subIdx,
                subtitlesEnabled = subIdx != null,
            )
        }
        persistCurrentTrackSelection()
    }

    fun selectAudioStream(streamIndex: Int) {
        _uiState.update { it.copy(selectedAudioStreamIndex = streamIndex) }
        persistCurrentTrackSelection()
    }

    fun selectSubtitleStream(streamIndex: Int?) {
        _uiState.update {
            it.copy(
                selectedSubtitleStreamIndex = streamIndex,
                subtitlesEnabled = streamIndex != null,
            )
        }
        persistCurrentTrackSelection()
    }

    fun clearSavedTrackSelection() {
        val itemId = _uiState.value.itemId
        viewModelScope.launch {
            mediaDetailsRepository.clearSavedTrackSelection(itemId)
            val source = _uiState.value.item?.mediaSources?.firstOrNull()
            _uiState.update {
                it.copy(
                    selectedMediaSourceId = source?.id,
                    selectedAudioStreamIndex = source?.defaultAudioStreamIndex ?: source?.audioStreams?.firstOrNull()?.index,
                    selectedSubtitleStreamIndex = source?.defaultSubtitleStreamIndex,
                    subtitlesEnabled = source?.defaultSubtitleStreamIndex != null,
                    snackbarMessage = "Reset saved track preferences",
                )
            }
        }
    }

    fun selectSeason(seasonId: String) {
        val seriesId = _uiState.value.item?.id ?: return
        _uiState.update { it.copy(selectedSeasonId = seasonId) }
        loadEpisodesForSeason(seriesId, seasonId)
    }

    fun togglePlayed() {
        val item = _uiState.value.item ?: return
        val next = !item.userData.played
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.setPlayed(item.id, next)) {
                is AppResult.Success -> _uiState.update { state ->
                    val updatedItem = item.copy(userData = item.userData.copy(played = next))
                    state.copy(
                        bundle = state.bundle?.copy(item = updatedItem),
                        snackbarMessage = if (next) "Marked watched" else "Marked unwatched",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun toggleFavorite() {
        val item = _uiState.value.item ?: return
        val next = !item.userData.isFavorite
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.setFavorite(item.id, next)) {
                is AppResult.Success -> _uiState.update { state ->
                    val updatedItem = item.copy(userData = item.userData.copy(isFavorite = next))
                    state.copy(
                        bundle = state.bundle?.copy(item = updatedItem),
                        snackbarMessage = if (next) "Added to Favorites" else "Removed from Favorites",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun toggleTrackFavorite(track: MusicTrack) {
        val next = !track.isFavorite
        viewModelScope.launch {
            if (mediaDetailsRepository.setFavorite(track.id, next) is AppResult.Success) {
                _uiState.update { state ->
                    state.copy(
                        albumTracks = state.albumTracks.map {
                            if (it.id == track.id) it.copy(isFavorite = next) else it
                        },
                    )
                }
            }
        }
    }

    fun playAlbumTracks(startIndex: Int = 0, shuffle: Boolean = false, onReady: () -> Unit = {}) {
        val tracks = _uiState.value.albumTracks
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            musicRepository.playTracks(tracks = tracks, startIndex = startIndex, shuffle = shuffle)
            onReady()
        }
    }

    fun startInstantMix(onReady: () -> Unit = {}) {
        val itemId = _uiState.value.itemId
        if (itemId.isBlank()) return
        viewModelScope.launch {
            when (val res = musicRepository.getInstantMix(itemId, limit = 200)) {
                is AppResult.Success -> {
                    if (res.data.isNotEmpty()) {
                        musicRepository.playTracks(tracks = res.data, startIndex = 0, shuffle = false)
                        onReady()
                    } else {
                        _uiState.update { it.copy(snackbarMessage = "No Instant Mix tracks found") }
                    }
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun refreshMetadata() {
        val itemId = _uiState.value.itemId
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.refreshMetadata(itemId)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(snackbarMessage = "Metadata refresh requested") }
                    refresh()
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun confirmDelete() {
        val itemId = _uiState.value.itemId
        viewModelScope.launch {
            when (val res = mediaDetailsRepository.deleteItem(itemId)) {
                is AppResult.Success -> _uiState.update { it.copy(deletedSuccessfully = true) }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun addToPlaylist(playlistId: String) {
        val item = _uiState.value.item ?: return
        viewModelScope.launch {
            when (val res = libraryRepository.addToPlaylist(playlistId, listOf(item.id))) {
                is AppResult.Success -> _uiState.update { it.copy(snackbarMessage = "Added to playlist") }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun createPlaylistWithItem(name: String) {
        val item = _uiState.value.item ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            when (val res = libraryRepository.createPlaylist(name.trim(), listOf(item.id), item.type)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(
                        userPlaylists = (listOf(res.data) + it.userPlaylists).distinctBy { p -> p.id },
                        snackbarMessage = "Created \"${res.data.name}\"",
                    )
                }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private fun persistCurrentTrackSelection() {
        val s = _uiState.value
        val itemId = s.itemId
        if (itemId.isBlank()) return
        val selection = PlaybackTrackSelection(
            mediaSourceId = s.selectedMediaSourceId,
            audioStreamIndex = s.selectedAudioStreamIndex,
            subtitleStreamIndex = s.selectedSubtitleStreamIndex,
            subtitlesEnabled = s.subtitlesEnabled,
            audioSelectionSource = TrackSelectionSource.USER_MANUAL,
            subtitleSelectionSource = TrackSelectionSource.USER_MANUAL,
        )
        viewModelScope.launch {
            mediaDetailsRepository.savePrePlaybackTrackSelection(itemId, selection)
        }
    }

    private fun loadEpisodesForSeason(seriesId: String, seasonId: String) {
        episodesJob?.cancel()
        episodesJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingEpisodes = true) }
            when (val res = mediaDetailsRepository.getEpisodes(seriesId, seasonId)) {
                is AppResult.Success -> _uiState.update {
                    it.copy(seasonEpisodes = res.data, isLoadingEpisodes = false)
                }
                is AppResult.Error -> _uiState.update {
                    it.copy(isLoadingEpisodes = false, snackbarMessage = res.message)
                }
            }
        }
    }

    private fun loadMusicTracks(item: MediaItem) {
        viewModelScope.launch {
            val res = when (item.type) {
                MediaType.MUSIC_ARTIST -> musicRepository.getArtistTracks(item.id)
                else -> musicRepository.getAlbumTracks(item.id)
            }
            when (res) {
                is AppResult.Success -> _uiState.update { it.copy(albumTracks = res.data) }
                is AppResult.Error -> _uiState.update { it.copy(snackbarMessage = res.message) }
            }
        }
    }

    private suspend fun loadUserPlaylists() {
        val res = libraryRepository.getLibraryItems(
            libraryId = "",
            collectionType = "playlists",
            itemTypes = setOf(MediaType.PLAYLIST),
            limit = 50,
        )
        if (res is AppResult.Success) {
            _uiState.update { it.copy(userPlaylists = res.data.items) }
        }
    }
}
