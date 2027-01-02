package app.solstice.jellyfin.core.data.demo

import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.VideoFilterConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Live mutable in-memory state store backing Demo Cinema Mode so Favorites, Watched status,
 * Progress, Home Row order, Removed Next Up, Playlists, Timers, and Seerr Requests react immediately.
 */
@Singleton
class DemoCinemaState @Inject constructor() {

    private val _items = MutableStateFlow(
        buildList {
            addAll(DemoCinemaCatalog.movies)
            addAll(DemoCinemaCatalog.series)
            addAll(DemoCinemaCatalog.seasons)
            addAll(DemoCinemaCatalog.episodes)
            addAll(DemoCinemaCatalog.collections)
            addAll(DemoCinemaCatalog.playlists)
            addAll(DemoCinemaCatalog.musicAlbums)
        },
    )
    val items: StateFlow<List<MediaItem>> = _items.asStateFlow()

    private val _libraries = MutableStateFlow(DemoCinemaCatalog.libraries)
    val libraries: StateFlow<List<LibraryInfo>> = _libraries.asStateFlow()

    private val _homeRows = MutableStateFlow(DemoCinemaCatalog.defaultHomeRows)
    val homeRows: StateFlow<List<HomeRowSpec>> = _homeRows.asStateFlow()

    private val _removedNextUp = MutableStateFlow<List<RemovedNextUpEntry>>(emptyList())
    val removedNextUp: StateFlow<List<RemovedNextUpEntry>> = _removedNextUp.asStateFlow()

    private val _playlistItemIds = MutableStateFlow(
        mutableMapOf(
            "demo-pl-friday" to listOf("demo-mov-tears", "demo-mov-sintel", "demo-mov-blazes"),
            "demo-pl-synthwave" to listOf("demo-alb-solstice", "demo-alb-sintel"),
        ),
    )

    private val _collectionItemIds = mapOf(
        "demo-col-open-cinema" to listOf("demo-mov-tears", "demo-mov-sintel", "demo-mov-bbb", "demo-mov-elephants"),
        "demo-col-midnight-scifi" to listOf("demo-mov-tears", "demo-mov-blazes", "demo-mov-meltdowns", "demo-ser-orbital"),
    )

    private val _favoriteChannelIds = MutableStateFlow(setOf("ch-101", "ch-102", "ch-103", "ch-105"))
    val favoriteChannelIds: StateFlow<Set<String>> = _favoriteChannelIds.asStateFlow()

    private val _timers = MutableStateFlow(DemoCinemaCatalog.initialTimers(System.currentTimeMillis()))
    val timers: StateFlow<List<RecordingTimer>> = _timers.asStateFlow()

    private val _seriesTimers = MutableStateFlow(DemoCinemaCatalog.initialSeriesTimers)
    val seriesTimers: StateFlow<List<SeriesTimer>> = _seriesTimers.asStateFlow()

    private val _recordings = MutableStateFlow(DemoCinemaCatalog.initialRecordings)
    val recordings: StateFlow<List<RecordingItem>> = _recordings.asStateFlow()

    private val _seerrItems = MutableStateFlow(DemoCinemaCatalog.seerrItems)
    val seerrItems: StateFlow<List<SeerrMediaItem>> = _seerrItems.asStateFlow()

    private val _seerrRequests = MutableStateFlow(DemoCinemaCatalog.initialSeerrRequests)
    val seerrRequests: StateFlow<List<SeerrRequest>> = _seerrRequests.asStateFlow()

    private val _trackSelections = MutableStateFlow<Map<String, PlaybackTrackSelection>>(emptyMap())
    private val _photoFilters = MutableStateFlow<Map<String, VideoFilterConfig>>(emptyMap())
    private var nextRequestId = 200

    fun findItem(itemId: String): MediaItem? =
        _items.value.firstOrNull { it.id == itemId }
            ?: DemoCinemaCatalog.demoChannelMediaItem(itemId)

    fun setFavorite(itemId: String, favorite: Boolean) {
        _items.update { list ->
            list.map { item ->
                if (item.id == itemId) item.copy(userData = item.userData.copy(isFavorite = favorite)) else item
            }
        }
    }

    fun setPlayed(itemId: String, played: Boolean) {
        _items.update { list ->
            list.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        userData = item.userData.copy(
                            played = played,
                            playbackPositionTicks = if (played) 0L else item.userData.playbackPositionTicks,
                            playedPercentage = if (played) 100.0 else 0.0,
                            lastPlayedEpochMs = System.currentTimeMillis(),
                        ),
                    )
                } else {
                    item
                }
            }
        }
    }

    fun updatePlaybackPosition(itemId: String, positionMs: Long) {
        _items.update { list ->
            list.map { item ->
                if (item.id == itemId) {
                    val ticks = positionMs.coerceAtLeast(0L) * 10_000L
                    val total = item.runTimeTicks ?: 0L
                    val pct = if (total > 0L) (ticks.toDouble() / total.toDouble() * 100.0).coerceIn(0.0, 100.0) else 0.0
                    item.copy(
                        userData = item.userData.copy(
                            playbackPositionTicks = if (pct >= 90.0) 0L else ticks,
                            played = pct >= 90.0 || item.userData.played,
                            playedPercentage = pct,
                            lastPlayedEpochMs = System.currentTimeMillis(),
                        ),
                    )
                } else {
                    item
                }
            }
        }
    }

    fun removeFromContinueWatching(itemId: String) {
        _items.update { list ->
            list.map { item ->
                if (item.id == itemId) {
                    item.copy(userData = item.userData.copy(playbackPositionTicks = 0L, playedPercentage = 0.0))
                } else {
                    item
                }
            }
        }
    }

    fun deleteItem(itemId: String) {
        _items.update { list -> list.filterNot { it.id == itemId } }
    }

    fun saveHomeRows(rows: List<HomeRowSpec>) {
        _homeRows.value = rows.mapIndexed { idx, spec -> spec.copy(sortOrder = idx) }
    }

    fun updateLibraries(updated: List<LibraryInfo>) {
        _libraries.value = updated
    }

    fun removeFromNextUp(seriesId: String, seriesName: String) {
        val image = findItem(seriesId)?.primaryImageUrl
        _removedNextUp.update { list ->
            list.filterNot { it.seriesId == seriesId } + RemovedNextUpEntry(
                seriesId = seriesId,
                seriesName = seriesName,
                removedAtEpochMs = System.currentTimeMillis(),
                imageUrl = image,
            )
        }
    }

    fun restoreToNextUp(seriesId: String) {
        _removedNextUp.update { list -> list.filterNot { it.seriesId == seriesId } }
    }

    fun getCollectionItems(collectionId: String): List<MediaItem> {
        val ids = _collectionItemIds[collectionId].orEmpty()
        val map = _items.value.associateBy { it.id }
        return ids.mapNotNull { map[it] }
    }

    fun getPlaylistItems(playlistId: String): List<MediaItem> {
        val ids = _playlistItemIds.value[playlistId].orEmpty()
        val map = _items.value.associateBy { it.id }
        return ids.mapNotNull { map[it] }
    }

    fun createPlaylist(name: String, itemIds: List<String>): MediaItem {
        val id = "demo-pl-${UUID.randomUUID().toString().take(8)}"
        val firstThumb = itemIds.firstOrNull()?.let { findItem(it)?.primaryImageUrl }
        val playlist = MediaItem(
            id = id,
            serverId = DemoCinemaCatalog.DEMO_SERVER_ID,
            name = name,
            type = MediaType.PLAYLIST,
            primaryImageUrl = firstThumb,
            backdropImageUrl = firstThumb,
            childCount = itemIds.size,
            parentId = DemoCinemaCatalog.LIB_PLAYLISTS_ID,
        )
        _playlistItemIds.update { map ->
            map.toMutableMap().apply { put(id, itemIds) }
        }
        _items.update { it + playlist }
        return playlist
    }

    fun addToPlaylist(playlistId: String, itemIds: List<String>) {
        _playlistItemIds.update { map ->
            map.toMutableMap().apply {
                val updated = (get(playlistId).orEmpty() + itemIds).distinct()
                put(playlistId, updated)
            }
        }
    }

    fun removeFromPlaylist(playlistId: String, entryIds: List<String>) {
        val removeSet = entryIds.toSet()
        _playlistItemIds.update { map ->
            map.toMutableMap().apply {
                put(playlistId, get(playlistId).orEmpty().filterNot { it in removeSet })
            }
        }
    }

    fun movePlaylistItem(playlistId: String, itemId: String, newIndex: Int) {
        _playlistItemIds.update { map ->
            map.toMutableMap().apply {
                val current = get(playlistId).orEmpty().toMutableList()
                val oldIdx = current.indexOf(itemId)
                if (oldIdx >= 0) {
                    val item = current.removeAt(oldIdx)
                    current.add(newIndex.coerceIn(0, current.size), item)
                    put(playlistId, current)
                }
            }
        }
    }

    fun toggleFavoriteChannel(channelId: String, isFavorite: Boolean) {
        _favoriteChannelIds.update { set -> if (isFavorite) set + channelId else set - channelId }
    }

    fun addTimer(timer: RecordingTimer) {
        _timers.update { it.filterNot { t -> t.id == timer.id } + timer }
    }

    fun cancelTimer(timerId: String) {
        _timers.update { it.filterNot { t -> t.id == timerId } }
    }

    fun addSeriesTimer(timer: SeriesTimer) {
        _seriesTimers.update { it.filterNot { t -> t.id == timer.id } + timer }
    }

    fun cancelSeriesTimer(seriesTimerId: String) {
        _seriesTimers.update { it.filterNot { t -> t.id == seriesTimerId } }
    }

    fun submitSeerrRequest(payload: SeerrRequestPayload): SeerrRequest {
        val item = _seerrItems.value.firstOrNull { it.tmdbId == payload.tmdbId }
        val req = SeerrRequest(
            id = payload.existingRequestId ?: nextRequestId++,
            tmdbId = payload.tmdbId,
            mediaType = payload.mediaType,
            title = item?.title ?: "TMDB #${payload.tmdbId}",
            posterUrl = item?.posterUrl,
            backdropUrl = item?.backdropUrl,
            is4k = payload.is4k,
            status = SeerrAvailabilityStatus.PENDING,
            mediaStatus = SeerrAvailabilityStatus.PENDING,
            requestedBy = DemoCinemaCatalog.demoUser.name,
            createdAtEpochMs = System.currentTimeMillis(),
            seasons = payload.seasons,
            canCancel = true,
            serverId = payload.serverId,
            profileId = payload.profileId,
            rootFolder = payload.rootFolder,
        )
        _seerrRequests.update { list -> list.filterNot { it.id == req.id } + req }
        _seerrItems.update { list ->
            list.map {
                if (it.tmdbId == payload.tmdbId) {
                    if (payload.is4k) it.copy(status4k = SeerrAvailabilityStatus.PENDING)
                    else it.copy(status = SeerrAvailabilityStatus.PENDING)
                } else {
                    it
                }
            }
        }
        return req
    }

    fun cancelSeerrRequest(requestId: Int) {
        val removed = _seerrRequests.value.firstOrNull { it.id == requestId }
        _seerrRequests.update { list -> list.filterNot { it.id == requestId } }
        if (removed != null) {
            _seerrItems.update { list ->
                list.map {
                    if (it.tmdbId == removed.tmdbId && it.status == SeerrAvailabilityStatus.PENDING) {
                        it.copy(status = SeerrAvailabilityStatus.UNKNOWN)
                    } else {
                        it
                    }
                }
            }
        }
    }

    fun toggleSeerrBlocklist(tmdbId: Int, blocklist: Boolean) {
        _seerrItems.update { list ->
            list.map {
                if (it.tmdbId == tmdbId) {
                    it.copy(status = if (blocklist) SeerrAvailabilityStatus.BLOCKLISTED else SeerrAvailabilityStatus.UNKNOWN)
                } else {
                    it
                }
            }
        }
    }

    fun getTrackSelection(itemId: String): PlaybackTrackSelection? = _trackSelections.value[itemId]

    fun saveTrackSelection(itemId: String, selection: PlaybackTrackSelection) {
        _trackSelections.update { it + (itemId to selection) }
    }

    fun clearTrackSelection(itemId: String) {
        _trackSelections.update { it - itemId }
    }

    fun getPhotoFilter(key: String): VideoFilterConfig? = _photoFilters.value[key]

    fun savePhotoFilter(key: String, filter: VideoFilterConfig) {
        _photoFilters.update { it + (key to filter) }
    }
}
