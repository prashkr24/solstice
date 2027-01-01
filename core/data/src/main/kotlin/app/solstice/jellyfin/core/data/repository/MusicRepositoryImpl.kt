package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.mapper.toDomainLyrics
import app.solstice.jellyfin.core.data.mapper.toMusicTrack
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MusicPlayerState
import app.solstice.jellyfin.core.model.MusicRepeatMode
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.SyncedLyrics
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.instantMixApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.lyricApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MusicRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val imageBuilder: JellyfinImageUrlBuilder,
) : MusicRepository {

    private val _playerState = MutableStateFlow(MusicPlayerState())
    override val playerState: Flow<MusicPlayerState> = _playerState.asStateFlow()

    override suspend fun getAlbumTracks(albumId: String): AppResult<List<MusicTrack>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val tracks = DemoCinemaCatalog.musicTracks.filter { it.albumId == albumId }
                .ifEmpty { DemoCinemaCatalog.musicTracks }
            return@withContext AppResult.Success(tracks)
        }
        runRepoCall("Failed to load album tracks") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val albumUuid = sessionContext.parseUuidOrNull(albumId) ?: throw IllegalArgumentException("Invalid albumId")
            sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                parentId = albumUuid,
                includeItemTypes = listOf(BaseItemKind.AUDIO),
                sortBy = listOf(ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER, ItemSortBy.SORT_NAME),
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map {
                it.toMusicTrack(sessionContext.activeBaseUrl, sessionContext.activeAccessToken, imageBuilder)
            }
        }
    }

    override suspend fun getArtistTracks(artistId: String): AppResult<List<MusicTrack>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(DemoCinemaCatalog.musicTracks)
        }
        runRepoCall("Failed to load artist tracks") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val artistUuid = sessionContext.parseUuidOrNull(artistId) ?: throw IllegalArgumentException("Invalid artistId")
            sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                artistIds = listOf(artistUuid),
                recursive = true,
                includeItemTypes = listOf(BaseItemKind.AUDIO),
                sortBy = listOf(ItemSortBy.ALBUM, ItemSortBy.PARENT_INDEX_NUMBER, ItemSortBy.INDEX_NUMBER),
                limit = 200,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map {
                it.toMusicTrack(sessionContext.activeBaseUrl, sessionContext.activeAccessToken, imageBuilder)
            }
        }
    }

    override suspend fun getInstantMix(itemId: String, limit: Int): AppResult<List<MusicTrack>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                return@withContext AppResult.Success(DemoCinemaCatalog.musicTracks.shuffled())
            }
            runRepoCall("Failed to create Instant Mix") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
                sessionContext.apiClient.instantMixApi.getInstantMixFromItem(
                    itemId = itemUuid,
                    userId = userUuid,
                    limit = limit.coerceIn(1, 200),
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map {
                    it.toMusicTrack(sessionContext.activeBaseUrl, sessionContext.activeAccessToken, imageBuilder)
                }
            }
        }

    override suspend fun getSyncedLyrics(trackId: String): AppResult<SyncedLyrics?> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(DemoCinemaCatalog.lyricsFor(trackId))
        }
        runRepoCall("Failed to load lyrics") {
            val itemUuid = sessionContext.parseUuidOrNull(trackId) ?: return@runRepoCall null
            runCatching {
                sessionContext.apiClient.lyricApi.getLyrics(itemId = itemUuid).content.toDomainLyrics(trackId)
            }.getOrNull()
        }
    }

    override suspend fun playTracks(tracks: List<MusicTrack>, startIndex: Int, shuffle: Boolean) {
        if (tracks.isEmpty()) return
        val queue = if (shuffle) tracks.shuffled() else tracks
        val safeIdx = if (shuffle) 0 else startIndex.coerceIn(0, queue.lastIndex)
        val current = queue[safeIdx]
        val lyrics = (getSyncedLyrics(current.id) as? AppResult.Success)?.data
        _playerState.value = MusicPlayerState(
            currentTrack = current,
            queue = queue,
            currentIndex = safeIdx,
            isPlaying = true,
            positionMs = 0L,
            durationMs = current.durationMs,
            isShuffled = shuffle,
            repeatMode = _playerState.value.repeatMode,
            lyrics = lyrics,
            lastPausedEpochMs = null,
        )
    }

    override suspend fun playNext(track: MusicTrack) {
        _playerState.update { state ->
            if (state.queue.isEmpty()) {
                state.copy(
                    currentTrack = track,
                    queue = listOf(track),
                    currentIndex = 0,
                    isPlaying = true,
                    durationMs = track.durationMs,
                )
            } else {
                val mutable = state.queue.toMutableList()
                val insertIdx = (state.currentIndex + 1).coerceIn(0, mutable.size)
                mutable.add(insertIdx, track)
                state.copy(queue = mutable)
            }
        }
    }

    override suspend fun addToQueue(tracks: List<MusicTrack>) {
        if (tracks.isEmpty()) return
        _playerState.update { state ->
            if (state.queue.isEmpty()) {
                val first = tracks.first()
                state.copy(
                    currentTrack = first,
                    queue = tracks,
                    currentIndex = 0,
                    isPlaying = true,
                    durationMs = first.durationMs,
                )
            } else {
                state.copy(queue = state.queue + tracks)
            }
        }
    }

    override suspend fun removeFromQueue(index: Int) {
        _playerState.update { state ->
            if (index !in state.queue.indices) return@update state
            val mutable = state.queue.toMutableList()
            mutable.removeAt(index)
            if (mutable.isEmpty()) {
                MusicPlayerState()
            } else {
                val newIdx = when {
                    index < state.currentIndex -> state.currentIndex - 1
                    index == state.currentIndex -> index.coerceAtMost(mutable.lastIndex)
                    else -> state.currentIndex
                }
                val newTrack = mutable[newIdx]
                state.copy(
                    queue = mutable,
                    currentIndex = newIdx,
                    currentTrack = newTrack,
                    durationMs = newTrack.durationMs,
                )
            }
        }
    }

    override suspend fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        _playerState.update { state ->
            if (fromIndex !in state.queue.indices || toIndex !in state.queue.indices) return@update state
            val mutable = state.queue.toMutableList()
            val moved = mutable.removeAt(fromIndex)
            mutable.add(toIndex, moved)
            val newCurrentIndex = state.currentTrack?.id?.let { id ->
                mutable.indexOfFirst { it.id == id }
            } ?: state.currentIndex
            state.copy(queue = mutable, currentIndex = newCurrentIndex)
        }
    }

    override suspend fun togglePlayPause() {
        _playerState.update { state ->
            val nowPlaying = !state.isPlaying
            state.copy(
                isPlaying = nowPlaying,
                lastPausedEpochMs = if (nowPlaying) null else System.currentTimeMillis(),
            )
        }
    }

    override suspend fun seekTo(positionMs: Long) {
        _playerState.update { state ->
            state.copy(positionMs = positionMs.coerceIn(0L, state.durationMs.coerceAtLeast(0L)))
        }
    }

    override suspend fun skipNext() {
        val state = _playerState.value
        if (state.queue.isEmpty()) return
        val nextIdx = when {
            state.currentIndex + 1 < state.queue.size -> state.currentIndex + 1
            state.repeatMode == MusicRepeatMode.ALL -> 0
            else -> return
        }
        val nextTrack = state.queue[nextIdx]
        val lyrics = (getSyncedLyrics(nextTrack.id) as? AppResult.Success)?.data
        _playerState.update {
            it.copy(
                currentIndex = nextIdx,
                currentTrack = nextTrack,
                positionMs = 0L,
                durationMs = nextTrack.durationMs,
                isPlaying = true,
                lyrics = lyrics,
                lastPausedEpochMs = null,
            )
        }
    }

    override suspend fun skipPrevious() {
        val state = _playerState.value
        if (state.queue.isEmpty()) return
        if (state.positionMs > 3_000L) {
            seekTo(0L)
            return
        }
        val prevIdx = when {
            state.currentIndex - 1 >= 0 -> state.currentIndex - 1
            state.repeatMode == MusicRepeatMode.ALL -> state.queue.lastIndex
            else -> 0
        }
        val prevTrack = state.queue[prevIdx]
        val lyrics = (getSyncedLyrics(prevTrack.id) as? AppResult.Success)?.data
        _playerState.update {
            it.copy(
                currentIndex = prevIdx,
                currentTrack = prevTrack,
                positionMs = 0L,
                durationMs = prevTrack.durationMs,
                isPlaying = true,
                lyrics = lyrics,
                lastPausedEpochMs = null,
            )
        }
    }

    override suspend fun toggleShuffle() {
        _playerState.update { state ->
            state.copy(isShuffled = !state.isShuffled)
        }
    }

    override suspend fun cycleRepeatMode() {
        _playerState.update { state ->
            val next = when (state.repeatMode) {
                MusicRepeatMode.OFF -> MusicRepeatMode.ALL
                MusicRepeatMode.ALL -> MusicRepeatMode.ONE
                MusicRepeatMode.ONE -> MusicRepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    override suspend fun stop() {
        _playerState.value = MusicPlayerState()
    }

    /**
     * Allows `:core:player` audio engine to push live playback telemetry (position, buffering,
     * visualizer FFT bands) into the shared [MusicPlayerState].
     */
    fun publishEngineTelemetry(
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        isBuffering: Boolean,
        visualizerBands: List<Float> = _playerState.value.visualizerBands,
    ) {
        _playerState.update { state ->
            state.copy(
                positionMs = positionMs,
                durationMs = durationMs.takeIf { it > 0L } ?: state.durationMs,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                visualizerBands = visualizerBands,
                lastPausedEpochMs = if (isPlaying) null else state.lastPausedEpochMs ?: System.currentTimeMillis(),
            )
        }
    }
}
