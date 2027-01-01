package app.solstice.jellyfin.core.model.repository

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppUpdateRelease
import app.solstice.jellyfin.core.model.DeviceCapabilitiesReport
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.EpgGridData
import app.solstice.jellyfin.core.model.HomeFeedState
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.ItemDetailsBundle
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibraryFilterOptions
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicPlayerState
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.PhotoItem
import app.solstice.jellyfin.core.model.PlayMethod
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.QuickConnectState
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.SubtitleSearchResult
import app.solstice.jellyfin.core.model.SyncedLyrics
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import app.solstice.jellyfin.core.model.VideoFilterConfig
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    val sessionState: Flow<SessionState>
    val savedServers: Flow<List<ServerConnection>>

    fun discoverLocalServers(): Flow<DiscoveredServer>
    suspend fun testAndAddServer(inputUrl: String): AppResult<ServerConnection>
    suspend fun removeServer(serverId: String): AppResult<Unit>
    suspend fun probeServerStatus(serverId: String): AppResult<ServerConnection>

    suspend fun getUsersForServer(serverId: String): AppResult<List<UserAccount>>
    suspend fun signInWithPassword(
        serverId: String,
        username: String,
        password: String,
    ): AppResult<UserAccount>

    fun startQuickConnect(serverId: String): Flow<QuickConnectState>
    suspend fun authorizeQuickConnect(code: String): AppResult<Boolean>

    suspend fun selectSavedUser(serverId: String, userId: String, pin: String? = null): AppResult<UserAccount>
    suspend fun unlockWithPin(pin: String): AppResult<Boolean>
    suspend fun setUserPin(userId: String, pin: String?): AppResult<Unit>
    suspend fun setRequireLogin(userId: String, requireLogin: Boolean): AppResult<Unit>
    suspend fun updateUserLocale(userId: String, localeTag: String?): AppResult<Unit>
    suspend fun updateUserLanguageOverrides(
        userId: String,
        overrides: UserProfileLanguageOverrides,
    ): AppResult<Unit>

    suspend fun removeSavedUser(serverId: String, userId: String): AppResult<Unit>
    suspend fun enterDemoMode(): AppResult<SessionState.Authenticated>
    suspend fun signOut(): AppResult<Unit>
}

interface HomeRepository {
    fun observeHomeFeed(): Flow<HomeFeedState>
    fun observeLibraries(): Flow<List<LibraryInfo>>
    fun observeHomeRowSpecs(): Flow<List<HomeRowSpec>>

    suspend fun refreshHome(): AppResult<HomeFeedState>
    suspend fun saveHomeRowSpecs(
        rows: List<HomeRowSpec>,
        syncSource: HomeSyncSource,
    ): AppResult<Unit>

    suspend fun applyHomePreset(presetId: String): AppResult<List<HomeRowSpec>>
    suspend fun updateLibraryPins(libraries: List<LibraryInfo>): AppResult<Unit>

    suspend fun getRemovedNextUp(): AppResult<List<RemovedNextUpEntry>>
    suspend fun removeFromNextUp(seriesId: String, seriesName: String): AppResult<Unit>
    suspend fun restoreToNextUp(seriesId: String): AppResult<Unit>
    suspend fun removeFromContinueWatching(itemId: String): AppResult<Unit>
}

interface LibraryRepository {
    suspend fun getLibraryItems(
        libraryId: String,
        collectionType: String? = null,
        itemTypes: Set<MediaType> = emptySet(),
        sort: LibrarySortOption = LibrarySortOption(),
        filter: LibraryFilter = LibraryFilter(),
        startIndex: Int = 0,
        limit: Int = 50,
    ): AppResult<PagedResult<MediaItem>>

    suspend fun getRecommendedItems(
        libraryId: String,
        collectionType: String?,
    ): AppResult<List<Pair<String, List<MediaItem>>>>

    suspend fun getFilterOptions(libraryId: String): AppResult<LibraryFilterOptions>
    suspend fun getAlphaJumpIndex(
        libraryId: String,
        letter: Char,
        sort: LibrarySortOption,
        filter: LibraryFilter,
    ): AppResult<Int>

    suspend fun getRandomItem(
        libraryId: String? = null,
        filter: LibraryFilter = LibraryFilter(),
    ): AppResult<MediaItem?>

    suspend fun getGenres(libraryId: String? = null): AppResult<List<MediaItem>>
    suspend fun getStudios(libraryId: String? = null): AppResult<List<MediaItem>>
    suspend fun getFavorites(type: MediaType? = null): AppResult<Map<MediaType, List<MediaItem>>>

    suspend fun getCollectionItems(collectionId: String): AppResult<List<MediaItem>>
    suspend fun getPlaylistItems(playlistId: String): AppResult<List<MediaItem>>
    suspend fun createPlaylist(name: String, itemIds: List<String>, mediaType: MediaType?): AppResult<MediaItem>
    suspend fun addToPlaylist(playlistId: String, itemIds: List<String>): AppResult<Unit>
    suspend fun removeFromPlaylist(playlistId: String, entryIds: List<String>): AppResult<Unit>
    suspend fun movePlaylistItem(playlistId: String, itemId: String, newIndex: Int): AppResult<Unit>

    fun observeViewOptions(libraryId: String): Flow<LibraryViewOptions>
    suspend fun saveViewOptions(libraryId: String, options: LibraryViewOptions): AppResult<Unit>
    suspend fun getRememberedTab(libraryId: String): LibraryTab?
    suspend fun saveRememberedTab(libraryId: String, tab: LibraryTab)
}

interface MediaDetailsRepository {
    suspend fun getItemDetails(itemId: String): AppResult<ItemDetailsBundle>
    suspend fun getSeasons(seriesId: String): AppResult<List<MediaItem>>
    suspend fun getEpisodes(seriesId: String, seasonId: String? = null): AppResult<List<MediaItem>>
    suspend fun getPersonDetails(personId: String): AppResult<Pair<PersonCredit, List<MediaItem>>>

    suspend fun setPlayed(itemId: String, played: Boolean): AppResult<Unit>
    suspend fun setFavorite(itemId: String, favorite: Boolean): AppResult<Unit>
    suspend fun deleteItem(itemId: String): AppResult<Unit>
    suspend fun refreshMetadata(itemId: String): AppResult<Unit>

    suspend fun savePrePlaybackTrackSelection(
        itemId: String,
        selection: PlaybackTrackSelection,
    ): AppResult<Unit>

    suspend fun clearSavedTrackSelection(itemId: String): AppResult<Unit>
}

interface PlaybackRepository {
    suspend fun resolveStream(
        itemId: String,
        mediaSourceId: String? = null,
        audioStreamIndex: Int? = null,
        subtitleStreamIndex: Int? = null,
        maxBitrateBps: Long? = null,
        forceTranscode: Boolean = false,
        engineType: PlaybackEngineType? = null,
    ): AppResult<StreamChoice>

    suspend fun getAdditionalParts(itemId: String): AppResult<List<MediaItem>>
    suspend fun getCinemaIntros(itemId: String): AppResult<List<MediaItem>>
    suspend fun getMediaSegments(itemId: String): AppResult<List<MediaSegment>>
    suspend fun getNextEpisode(currentEpisodeId: String): AppResult<MediaItem?>
    suspend fun getTrickplaySheetUrl(itemId: String, width: Int, sheetIndex: Int, mediaSourceId: String?): String?

    suspend fun searchRemoteSubtitles(itemId: String, languageCode: String): AppResult<List<SubtitleSearchResult>>
    suspend fun downloadRemoteSubtitle(itemId: String, subtitleId: String): AppResult<MediaItem>

    suspend fun getSubtitleDelayMs(itemId: String, subtitleStreamIndex: Int): Long
    suspend fun saveSubtitleDelayMs(itemId: String, subtitleStreamIndex: Int, delayMs: Long)

    suspend fun getVideoFilter(itemId: String, parentId: String?): VideoFilterConfig
    suspend fun saveVideoFilter(itemId: String, filter: VideoFilterConfig, applyToParent: Boolean = false)

    suspend fun reportPlaybackStart(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
        playMethod: PlayMethod,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ): AppResult<Unit>

    suspend fun reportPlaybackProgress(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
        isPaused: Boolean,
        playMethod: PlayMethod,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ): AppResult<Unit>

    suspend fun reportPlaybackStopped(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
    ): AppResult<Unit>
}

interface LiveTvRepository {
    suspend fun getOnNowPrograms(): AppResult<List<TvProgram>>
    suspend fun getChannels(startIndex: Int = 0, limit: Int = 100): AppResult<PagedResult<TvChannel>>
    suspend fun getEpgGrid(
        windowStartEpochMs: Long,
        windowEndEpochMs: Long,
        startChannelIndex: Int = 0,
        channelLimit: Int = 100,
    ): AppResult<EpgGridData>

    suspend fun toggleFavoriteChannel(channelId: String, isFavorite: Boolean): AppResult<Unit>
    suspend fun getScheduledTimers(): AppResult<List<RecordingTimer>>
    suspend fun getSeriesTimers(): AppResult<List<SeriesTimer>>
    suspend fun scheduleProgramRecording(programId: String): AppResult<RecordingTimer>
    suspend fun scheduleSeriesRecording(programId: String): AppResult<SeriesTimer>
    suspend fun cancelTimer(timerId: String): AppResult<Unit>
    suspend fun cancelSeriesTimer(seriesTimerId: String): AppResult<Unit>
    suspend fun getRecordings(folderId: String? = null): AppResult<List<RecordingItem>>
    suspend fun getRecordingFolders(): AppResult<List<LibraryInfo>>
}

interface MusicRepository {
    val playerState: Flow<MusicPlayerState>

    suspend fun getAlbumTracks(albumId: String): AppResult<List<MusicTrack>>
    suspend fun getArtistTracks(artistId: String): AppResult<List<MusicTrack>>
    suspend fun getInstantMix(itemId: String, limit: Int = 200): AppResult<List<MusicTrack>>
    suspend fun getSyncedLyrics(trackId: String): AppResult<SyncedLyrics?>

    suspend fun playTracks(tracks: List<MusicTrack>, startIndex: Int = 0, shuffle: Boolean = false)
    suspend fun playNext(track: MusicTrack)
    suspend fun addToQueue(tracks: List<MusicTrack>)
    suspend fun removeFromQueue(index: Int)
    suspend fun moveQueueItem(fromIndex: Int, toIndex: Int)
    suspend fun togglePlayPause()
    suspend fun seekTo(positionMs: Long)
    suspend fun skipNext()
    suspend fun skipPrevious()
    suspend fun toggleShuffle()
    suspend fun cycleRepeatMode()
    suspend fun stop()
}

interface PhotoRepository {
    suspend fun getFolderPhotos(folderId: String): AppResult<List<PhotoItem>>
    suspend fun getPhotoFilter(itemId: String, albumId: String?): VideoFilterConfig
    suspend fun savePhotoFilter(itemId: String, filter: VideoFilterConfig, applyToAlbum: Boolean = false)
}

interface SearchRepository {
    suspend fun searchLocal(
        query: String,
        excludedTypes: Set<MediaType> = emptySet(),
        limitPerType: Int = 24,
    ): AppResult<Map<MediaType, List<MediaItem>>>

    suspend fun searchSeerr(query: String, page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    fun observeRecentQueries(): Flow<List<String>>
    suspend fun saveRecentQuery(query: String)
    suspend fun clearRecentQueries()
}

interface SeerrRepository {
    val config: Flow<SeerrConfig>

    suspend fun configureWithApiKey(serverUrl: String, apiKey: String): AppResult<SeerrConfig>
    suspend fun configureWithLocalLogin(serverUrl: String, email: String, password: String): AppResult<SeerrConfig>
    suspend fun configureWithJellyfinLogin(serverUrl: String, username: String, password: String): AppResult<SeerrConfig>
    suspend fun disconnect(): AppResult<Unit>

    suspend fun getTrending(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    suspend fun getDiscoverMovies(filter: SeerrFilter = SeerrFilter(), page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    suspend fun getDiscoverTv(filter: SeerrFilter = SeerrFilter(), page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    suspend fun getUpcomingMovies(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    suspend fun getUpcomingTv(page: Int = 1): AppResult<PagedResult<SeerrMediaItem>>
    suspend fun getRequests(page: Int = 1): AppResult<PagedResult<SeerrRequest>>

    suspend fun getMediaDetails(tmdbId: Int, mediaType: SeerrMediaType): AppResult<SeerrMediaDetails>
    suspend fun getPersonCredits(personName: String): AppResult<List<SeerrMediaItem>>
    suspend fun getArrServers(mediaType: SeerrMediaType): AppResult<List<SeerrArrServer>>

    suspend fun submitRequest(payload: SeerrRequestPayload): AppResult<SeerrRequest>
    suspend fun cancelRequest(requestId: Int): AppResult<Unit>
    suspend fun toggleBlocklist(tmdbId: Int, mediaType: SeerrMediaType, blocklist: Boolean): AppResult<Unit>
}

interface SettingsRepository {
    val preferences: Flow<AppPreferences>

    suspend fun updatePreferences(transform: (AppPreferences) -> AppPreferences)
    suspend fun resetSubtitleStyle(isHdr: Boolean)
    suspend fun clearImageCache(): AppResult<Unit>
    suspend fun getScreensaverItems(limit: Int = 30): AppResult<List<MediaItem>>
}

interface DiagnosticsRepository {
    suspend fun collectDeviceCapabilities(): DeviceCapabilitiesReport
    fun observeRecentLogs(maxLines: Int = 500): Flow<List<LogEntry>>
    suspend fun uploadAppLogsToServer(): AppResult<LogUploadResult>
    suspend fun uploadMediaInfoToServer(itemId: String): AppResult<LogUploadResult>
    suspend fun checkForAppUpdate(): AppResult<AppUpdateRelease?>
}
