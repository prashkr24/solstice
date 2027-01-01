package app.solstice.jellyfin.feature.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.util.UnstableApi
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MusicPlayerState
import app.solstice.jellyfin.core.model.MusicPreferences
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.core.player.SolsticeMusicController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class MusicSideTab {
    LYRICS,
    QUEUE,
}

data class MusicPlayerUiState(
    val playerState: MusicPlayerState = MusicPlayerState(),
    val activeLyricIndex: Int = -1,
    val preferences: MusicPreferences = MusicPreferences(),
    val selectedTab: MusicSideTab = MusicSideTab.LYRICS,
    val isLoadingQueue: Boolean = false,
    val loadError: String? = null,
)

@UnstableApi
@HiltViewModel
class MusicPlayerViewModel @Inject constructor(
    private val musicController: SolsticeMusicController,
    private val musicRepository: MusicRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val localTab = MutableStateFlow(MusicSideTab.LYRICS)
    private val localLoading = MutableStateFlow(false)
    private val localError = MutableStateFlow<String?>(null)
    private var lastLoadedRequestKey: String? = null

    val uiState: StateFlow<MusicPlayerUiState> = combine(
        musicController.musicState,
        musicController.activeLyricIndex,
        settingsRepository.preferences,
        localTab,
        combine(localLoading, localError) { loading, err -> loading to err },
    ) { state, lyricIdx, prefs, tab, (loading, err) ->
        MusicPlayerUiState(
            playerState = state,
            activeLyricIndex = lyricIdx,
            preferences = prefs.music,
            selectedTab = tab,
            isLoadingQueue = loading,
            loadError = err ?: state.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MusicPlayerUiState(),
    )

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                musicController.setVisualizerEnabled(prefs.music.showVisualizer)
            }
        }
    }

    fun startIfRequested(
        itemId: String?,
        albumId: String?,
        shuffle: Boolean,
    ) {
        if (itemId == null && albumId == null) return
        val key = "$itemId|$albumId|$shuffle"
        if (lastLoadedRequestKey == key && musicController.musicState.value.isActive) return
        lastLoadedRequestKey = key

        viewModelScope.launch {
            localLoading.value = true
            localError.value = null
            when {
                !albumId.isNullOrBlank() -> {
                    when (val res = musicRepository.getAlbumTracks(albumId)) {
                        is AppResult.Success -> {
                            val tracks = res.data
                            if (tracks.isEmpty()) {
                                localError.value = "This album has no playable tracks."
                            } else {
                                val startIdx = itemId?.let { id ->
                                    tracks.indexOfFirst { it.id == id }.takeIf { it >= 0 }
                                } ?: 0
                                musicController.playTracks(tracks, startIndex = startIdx, shuffle = shuffle)
                            }
                        }
                        is AppResult.Error -> localError.value = res.message
                    }
                }

                !itemId.isNullOrBlank() -> {
                    val existingIdx = musicController.musicState.value.queue
                        .indexOfFirst { it.id == itemId }
                    if (existingIdx >= 0) {
                        musicController.skipToQueueIndex(existingIdx)
                    } else {
                        when (val details = mediaDetailsRepository.getItemDetails(itemId)) {
                            is AppResult.Success -> {
                                val item = details.data.item
                                val targetAlbumId = item.albumId
                                if (!targetAlbumId.isNullOrBlank()) {
                                    val albumTracks = (musicRepository.getAlbumTracks(targetAlbumId) as? AppResult.Success)
                                        ?.data.orEmpty()
                                    if (albumTracks.isNotEmpty()) {
                                        val idx = albumTracks.indexOfFirst { it.id == item.id }.coerceAtLeast(0)
                                        musicController.playTracks(albumTracks, startIndex = idx, shuffle = shuffle)
                                        localLoading.value = false
                                        return@launch
                                    }
                                }
                                val singleTrack = MusicTrack(
                                    id = item.id,
                                    title = item.name,
                                    artists = item.artists,
                                    albumArtist = item.albumArtist,
                                    albumId = item.albumId,
                                    albumName = item.albumName,
                                    trackNumber = item.trackNumber,
                                    discNumber = item.discNumber,
                                    durationMs = item.runTimeMs ?: 0L,
                                    streamUrl = item.mediaSources.firstOrNull()?.path,
                                    artworkUrl = item.primaryImageUrl,
                                    backdropUrls = listOfNotNull(item.backdropImageUrl),
                                    isFavorite = item.userData.isFavorite,
                                )
                                musicController.playTracks(listOf(singleTrack), startIndex = 0, shuffle = shuffle)
                            }
                            is AppResult.Error -> localError.value = details.message
                        }
                    }
                }
            }
            localLoading.value = false
        }
    }

    fun selectTab(tab: MusicSideTab) {
        localTab.value = tab
    }

    fun togglePlayPause() = musicController.togglePlayPause()
    fun skipNext() = musicController.skipNext()
    fun skipPrevious() = musicController.skipPrevious()
    fun seekTo(positionMs: Long) = musicController.seekTo(positionMs)
    fun seekToLyricLine(index: Int) = musicController.seekToLyricLine(index)
    fun toggleShuffle() = musicController.toggleShuffle()
    fun cycleRepeatMode() = musicController.cycleRepeatMode()
    fun skipToQueueIndex(index: Int) = musicController.skipToQueueIndex(index)
    fun removeFromQueue(index: Int) = musicController.removeFromQueue(index)
    fun moveQueueItem(fromIndex: Int, toIndex: Int) = musicController.moveQueueItem(fromIndex, toIndex)

    fun startInstantMix() {
        val seedId = musicController.musicState.value.currentTrack?.id ?: return
        musicController.startInstantMix(seedItemId = seedId, limit = 200)
    }

    fun toggleVisualizer() {
        val next = !uiState.value.preferences.showVisualizer
        musicController.setVisualizerEnabled(next)
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(music = prefs.music.copy(showVisualizer = next))
            }
        }
    }

    fun toggleLyricsVisibility() {
        val next = !uiState.value.preferences.showLyrics
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(music = prefs.music.copy(showLyrics = next))
            }
        }
    }

    fun stopMusic() = musicController.stop()
}
