package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.toMediaItem
import app.solstice.jellyfin.core.data.mapper.toSdkBaseItemKind
import app.solstice.jellyfin.core.data.mapper.toSdkItemSortBy
import app.solstice.jellyfin.core.data.mapper.toSdkSortOrder
import app.solstice.jellyfin.core.database.DatabaseJson
import app.solstice.jellyfin.core.database.dao.LibraryViewPrefDao
import app.solstice.jellyfin.core.database.entity.LibraryViewPrefEntity
import app.solstice.jellyfin.core.database.toRememberedTab
import app.solstice.jellyfin.core.database.toViewOptions
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibraryFilterOptions
import app.solstice.jellyfin.core.model.LibrarySortField
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.PlayedFilter
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.VideoQualityFilter
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.filterApi
import org.jellyfin.sdk.api.client.extensions.genreApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.playlistApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.studioApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CreatePlaylistDto
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.jellyfin.sdk.model.api.VideoType
import javax.inject.Inject
import javax.inject.Singleton
import org.jellyfin.sdk.model.api.MediaType as SdkMediaType

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val libraryViewPrefDao: LibraryViewPrefDao,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val demoState: DemoCinemaState,
) : LibraryRepository {

    override suspend fun getLibraryItems(
        libraryId: String,
        collectionType: String?,
        itemTypes: Set<MediaType>,
        sort: LibrarySortOption,
        filter: LibraryFilter,
        startIndex: Int,
        limit: Int,
    ): AppResult<PagedResult<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val filtered = filterAndSortDemoItems(libraryId, collectionType, itemTypes, sort, filter)
            val page = filtered.drop(startIndex.coerceAtLeast(0)).take(limit.coerceAtLeast(1))
            return@withContext AppResult.Success(
                PagedResult(items = page, totalCount = filtered.size, startIndex = startIndex),
            )
        }

        runRepoCall("Failed to load library items") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            val sdkFilters = buildList {
                when (filter.playedFilter) {
                    PlayedFilter.PLAYED -> add(ItemFilter.IS_PLAYED)
                    PlayedFilter.UNPLAYED -> add(ItemFilter.IS_UNPLAYED)
                    PlayedFilter.ALL -> Unit
                }
                if (filter.favoritesOnly) add(ItemFilter.IS_FAVORITE)
            }
            val expandedYears = (filter.years + filter.decades.flatMap { d -> (d until d + 10) }).toList()
            val sdkVideoTypes = buildList {
                if (VideoQualityFilter.BLURAY in filter.videoTypes) add(VideoType.BLU_RAY)
                if (VideoQualityFilter.DVD in filter.videoTypes) add(VideoType.DVD)
            }
            val is4k = if (VideoQualityFilter.UHD_4K in filter.videoTypes) true else null
            val isHd = when {
                VideoQualityFilter.HD in filter.videoTypes -> true
                VideoQualityFilter.SD in filter.videoTypes -> false
                else -> null
            }
            val is3d = if (VideoQualityFilter.THREE_D in filter.videoTypes) true else null

            val resolvedTypes = itemTypes.mapNotNull { it.toSdkBaseItemKind() }.ifEmpty {
                defaultItemTypesForCollection(collectionType)
            }

            val result = sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                includeItemTypes = resolvedTypes.takeIf { it.isNotEmpty() },
                filters = sdkFilters.takeIf { it.isNotEmpty() },
                genres = filter.genres.toList().takeIf { it.isNotEmpty() },
                studios = filter.studios.toList().takeIf { it.isNotEmpty() },
                officialRatings = filter.officialRatings.toList().takeIf { it.isNotEmpty() },
                minCommunityRating = filter.minCommunityRating?.toDouble(),
                years = expandedYears.takeIf { it.isNotEmpty() },
                videoTypes = sdkVideoTypes.takeIf { it.isNotEmpty() },
                is4k = is4k,
                isHd = isHd,
                is3d = is3d,
                sortBy = listOf(sort.field.toSdkItemSortBy()),
                sortOrder = listOf(sort.direction.toSdkSortOrder()),
                startIndex = startIndex,
                limit = limit,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                enableTotalRecordCount = true,
            ).content

            val mapped = result.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
            PagedResult(
                items = mapped,
                totalCount = result.totalRecordCount,
                startIndex = result.startIndex,
            )
        }
    }

    override suspend fun getRecommendedItems(
        libraryId: String,
        collectionType: String?,
    ): AppResult<List<Pair<String, List<MediaItem>>>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val base = filterAndSortDemoItems(libraryId, collectionType, emptySet(), LibrarySortOption(), LibraryFilter())
            val rows = buildList {
                val continueItems = base.filter { it.userData.hasResumePosition }
                if (continueItems.isNotEmpty()) add("Continue Watching" to continueItems)
                add("Recently Added" to base.sortedByDescending { it.dateAddedEpochMs ?: 0L })
                add("Top Rated Unwatched" to base.filter { !it.userData.played }.sortedByDescending { it.communityRating ?: 0f })
            }.filter { it.second.isNotEmpty() }
            return@withContext AppResult.Success(rows)
        }

        runRepoCall("Failed to load recommended items") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            val baseUrl = sessionContext.activeBaseUrl
            val api = sessionContext.apiClient

            val rows = mutableListOf<Pair<String, List<MediaItem>>>()
            val resume = api.libraryApi.getResumeItems(
                userId = userUuid,
                parentId = parentUuid,
                limit = 20,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            if (resume.isNotEmpty()) rows += "Continue Watching" to resume

            if (collectionType.equals("tvshows", ignoreCase = true)) {
                val nextUp = api.showApi.getNextUp(
                    userId = userUuid,
                    parentId = parentUuid,
                    limit = 20,
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                if (nextUp.isNotEmpty()) rows += "Next Up" to nextUp
            }

            val latest = api.libraryApi.getLatestMedia(
                userId = userUuid,
                parentId = parentUuid,
                limit = 20,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.map { it.toMediaItem(baseUrl, imageBuilder) }
            if (latest.isNotEmpty()) rows += "Recently Added" to latest

            val topUnwatched = api.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                filters = listOf(ItemFilter.IS_UNPLAYED),
                sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
                sortOrder = listOf(SortOrder.DESCENDING),
                limit = 20,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            if (topUnwatched.isNotEmpty()) rows += "Top Rated Unwatched" to topUnwatched

            rows
        }
    }

    override suspend fun getFilterOptions(libraryId: String): AppResult<LibraryFilterOptions> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val items = demoState.items.value
                val years = items.mapNotNull { it.productionYear }.distinct().sortedDescending()
                val decades = years.map { (it / 10) * 10 }.distinct().sortedDescending()
                return@withContext AppResult.Success(
                    LibraryFilterOptions(
                        genres = items.flatMap { it.genres }.distinct().sorted(),
                        studios = items.flatMap { it.studios }.distinct().sorted(),
                        officialRatings = items.mapNotNull { it.officialRating }.distinct().sorted(),
                        years = years,
                        decades = decades,
                    ),
                )
            }

            runRepoCall("Failed to load filter options") {
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val parentUuid = sessionContext.parseUuidOrNull(libraryId)
                val filters = sessionContext.apiClient.filterApi.getQueryFiltersLegacy(
                    userId = userUuid,
                    parentId = parentUuid,
                ).content
                val years = filters.years.orEmpty().distinct().sortedDescending()
                val studios = sessionContext.apiClient.studioApi.getStudios(
                    userId = userUuid,
                    parentId = parentUuid,
                ).content.items.mapNotNull { it.name }.distinct().sorted()
                LibraryFilterOptions(
                    genres = filters.genres.orEmpty().distinct().sorted(),
                    studios = studios,
                    officialRatings = filters.officialRatings.orEmpty().distinct().sorted(),
                    years = years,
                    decades = years.map { (it / 10) * 10 }.distinct().sortedDescending(),
                )
            }
        }

    override suspend fun getAlphaJumpIndex(
        libraryId: String,
        letter: Char,
        sort: LibrarySortOption,
        filter: LibraryFilter,
    ): AppResult<Int> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val sorted = filterAndSortDemoItems(libraryId, null, emptySet(), sort, filter)
            val target = letter.uppercaseChar()
            val idx = sorted.indexOfFirst { item ->
                val first = (item.sortName ?: item.name).firstOrNull()?.uppercaseChar() ?: '#'
                if (target == '#') !first.isLetter() else first >= target
            }
            return@withContext AppResult.Success(idx.coerceAtLeast(0))
        }

        runRepoCall("Failed to compute A-Z jump index") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            val target = letter.uppercaseChar()
            if (target == '#') return@runRepoCall 0

            val countBefore = sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                nameLessThan = target.toString(),
                limit = 0,
                enableTotalRecordCount = true,
            ).content.totalRecordCount

            if (sort.direction == SortDirection.DESCENDING) {
                val total = sessionContext.apiClient.libraryApi.getItems(
                    userId = userUuid,
                    parentId = parentUuid,
                    recursive = true,
                    limit = 0,
                    enableTotalRecordCount = true,
                ).content.totalRecordCount
                (total - countBefore - 1).coerceAtLeast(0)
            } else {
                countBefore.coerceAtLeast(0)
            }
        }
    }

    override suspend fun getRandomItem(
        libraryId: String?,
        filter: LibraryFilter,
    ): AppResult<MediaItem?> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val pool = filterAndSortDemoItems(
                libraryId = libraryId.orEmpty(),
                collectionType = null,
                itemTypes = setOf(MediaType.MOVIE, MediaType.SERIES),
                sort = LibrarySortOption(LibrarySortField.RANDOM),
                filter = filter,
            )
            return@withContext AppResult.Success(pool.randomOrNull())
        }

        runRepoCall("Failed to pick random item") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            val result = sessionContext.apiClient.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                genres = filter.genres.toList().takeIf { it.isNotEmpty() },
                sortBy = listOf(ItemSortBy.RANDOM),
                limit = 1,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.firstOrNull()
            result?.toMediaItem(sessionContext.activeBaseUrl, imageBuilder)
        }
    }

    override suspend fun getGenres(libraryId: String?): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val items = demoState.items.value
            val genres = items.flatMap { it.genres }.distinct().sorted().mapIndexed { idx, genre ->
                MediaItem(
                    id = "demo-genre-$idx",
                    name = genre,
                    type = MediaType.GENRE,
                    primaryImageUrl = items.firstOrNull { genre in it.genres }?.primaryImageUrl,
                    childCount = items.count { genre in it.genres },
                )
            }
            return@withContext AppResult.Success(genres)
        }

        runRepoCall("Failed to load genres") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            sessionContext.apiClient.genreApi.getGenres(
                userId = userUuid,
                parentId = parentUuid,
            ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getStudios(libraryId: String?): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val items = demoState.items.value
            val studios = items.flatMap { it.studios }.distinct().sorted().mapIndexed { idx, studio ->
                MediaItem(
                    id = "demo-studio-$idx",
                    name = studio,
                    type = MediaType.STUDIO,
                    primaryImageUrl = items.firstOrNull { studio in it.studios }?.primaryImageUrl,
                    childCount = items.count { studio in it.studios },
                )
            }
            return@withContext AppResult.Success(studios)
        }

        runRepoCall("Failed to load studios") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val parentUuid = sessionContext.parseUuidOrNull(libraryId)
            sessionContext.apiClient.studioApi.getStudios(
                userId = userUuid,
                parentId = parentUuid,
            ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getFavorites(type: MediaType?): AppResult<Map<MediaType, List<MediaItem>>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val favs = demoState.items.value.filter { it.userData.isFavorite }
                val filtered = if (type != null) favs.filter { it.type == type } else favs
                return@withContext AppResult.Success(filtered.groupBy { it.type })
            }

            runRepoCall("Failed to load favorites") {
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val include = type?.toSdkBaseItemKind()?.let { listOf(it) }
                val items = sessionContext.apiClient.libraryApi.getItems(
                    userId = userUuid,
                    recursive = true,
                    filters = listOf(ItemFilter.IS_FAVORITE),
                    includeItemTypes = include,
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                    limit = 200,
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
                items.groupBy { it.type }
            }
        }

    override suspend fun getCollectionItems(collectionId: String): AppResult<List<MediaItem>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                return@withContext AppResult.Success(demoState.getCollectionItems(collectionId))
            }
            runRepoCall("Failed to load collection items") {
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val parentUuid = sessionContext.parseUuidOrNull(collectionId)
                    ?: throw IllegalArgumentException("Invalid collectionId")
                sessionContext.apiClient.libraryApi.getItems(
                    userId = userUuid,
                    parentId = parentUuid,
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
            }
        }

    override suspend fun getPlaylistItems(playlistId: String): AppResult<List<MediaItem>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                return@withContext AppResult.Success(demoState.getPlaylistItems(playlistId))
            }
            runRepoCall("Failed to load playlist items") {
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val playlistUuid = sessionContext.parseUuidOrNull(playlistId)
                    ?: throw IllegalArgumentException("Invalid playlistId")
                sessionContext.apiClient.playlistApi.getPlaylistItems(
                    playlistId = playlistUuid,
                    userId = userUuid,
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
            }
        }

    override suspend fun createPlaylist(
        name: String,
        itemIds: List<String>,
        mediaType: MediaType?,
    ): AppResult<MediaItem> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(demoState.createPlaylist(name, itemIds))
        }
        runRepoCall("Failed to create playlist") {
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val uuids = itemIds.mapNotNull { sessionContext.parseUuidOrNull(it) }
            val sdkMediaType = when (mediaType) {
                MediaType.AUDIO, MediaType.MUSIC_ALBUM, MediaType.MUSIC_ARTIST -> SdkMediaType.AUDIO
                else -> SdkMediaType.VIDEO
            }
            val created = sessionContext.apiClient.playlistApi.createPlaylist(
                data = CreatePlaylistDto(
                    name = name.trim(),
                    ids = uuids,
                    userId = userUuid,
                    mediaType = sdkMediaType,
                    users = emptyList(),
                    isPublic = false,
                ),
            ).content
            MediaItem(
                id = created.id,
                name = name.trim(),
                type = MediaType.PLAYLIST,
                childCount = uuids.size,
            )
        }
    }

    override suspend fun addToPlaylist(playlistId: String, itemIds: List<String>): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                demoState.addToPlaylist(playlistId, itemIds)
                return@withContext AppResult.Success(Unit)
            }
            runRepoCall("Failed to add items to playlist") {
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val playlistUuid = sessionContext.parseUuidOrNull(playlistId)
                    ?: throw IllegalArgumentException("Invalid playlistId")
                val uuids = itemIds.mapNotNull { sessionContext.parseUuidOrNull(it) }
                sessionContext.apiClient.playlistApi.addItemToPlaylist(
                    playlistId = playlistUuid,
                    ids = uuids,
                    userId = userUuid,
                )
                Unit
            }
        }

    override suspend fun removeFromPlaylist(playlistId: String, entryIds: List<String>): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                demoState.removeFromPlaylist(playlistId, entryIds)
                return@withContext AppResult.Success(Unit)
            }
            runRepoCall("Failed to remove items from playlist") {
                sessionContext.apiClient.playlistApi.removeItemFromPlaylist(
                    playlistId = playlistId,
                    entryIds = entryIds,
                )
                Unit
            }
        }

    override suspend fun movePlaylistItem(playlistId: String, itemId: String, newIndex: Int): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                demoState.movePlaylistItem(playlistId, itemId, newIndex)
                return@withContext AppResult.Success(Unit)
            }
            runRepoCall("Failed to reorder playlist item") {
                sessionContext.apiClient.playlistApi.moveItem(
                    playlistId = playlistId,
                    itemId = itemId,
                    newIndex = newIndex,
                )
                Unit
            }
        }

    override fun observeViewOptions(libraryId: String): Flow<LibraryViewOptions> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            val serverId = pointer.activeServerId ?: DemoCinemaCatalog.DEMO_SERVER_ID
            val userId = pointer.activeUserId ?: DemoCinemaCatalog.DEMO_USER_ID
            libraryViewPrefDao.observe(serverId, userId, libraryId).map { entity ->
                entity?.toViewOptions() ?: LibraryViewOptions()
            }
        }

    override suspend fun saveViewOptions(libraryId: String, options: LibraryViewOptions): AppResult<Unit> =
        runRepoCall("Failed to save library view options") {
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            val existing = libraryViewPrefDao.get(serverId, userId, libraryId)
            val entity = (existing ?: LibraryViewPrefEntity(serverId, userId, libraryId)).copy(
                viewOptionsJson = DatabaseJson.encode(options),
                updatedAtEpochMs = System.currentTimeMillis(),
            )
            libraryViewPrefDao.upsert(entity)
        }

    override suspend fun getRememberedTab(libraryId: String): LibraryTab? {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        return libraryViewPrefDao.get(serverId, userId, libraryId)?.toRememberedTab()
    }

    override suspend fun saveRememberedTab(libraryId: String, tab: LibraryTab) {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        val existing = libraryViewPrefDao.get(serverId, userId, libraryId)
        val entity = (existing ?: LibraryViewPrefEntity(serverId, userId, libraryId)).copy(
            rememberedTab = tab.name,
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        libraryViewPrefDao.upsert(entity)
    }

    private fun defaultItemTypesForCollection(collectionType: String?): List<BaseItemKind> =
        when (collectionType?.lowercase()) {
            "movies" -> listOf(BaseItemKind.MOVIE)
            "tvshows" -> listOf(BaseItemKind.SERIES)
            "music" -> listOf(BaseItemKind.MUSIC_ALBUM)
            "boxsets" -> listOf(BaseItemKind.BOX_SET)
            "playlists" -> listOf(BaseItemKind.PLAYLIST)
            "homevideos", "photos" -> listOf(BaseItemKind.PHOTO, BaseItemKind.VIDEO, BaseItemKind.PHOTO_ALBUM)
            else -> emptyList()
        }

    private fun filterAndSortDemoItems(
        libraryId: String,
        collectionType: String?,
        itemTypes: Set<MediaType>,
        sort: LibrarySortOption,
        filter: LibraryFilter,
    ): List<MediaItem> {
        val all = demoState.items.value
        val scoped = when {
            itemTypes.isNotEmpty() -> all.filter { it.type in itemTypes }
            libraryId == DemoCinemaCatalog.LIB_MOVIES_ID || collectionType == "movies" ->
                all.filter { it.type == MediaType.MOVIE }
            libraryId == DemoCinemaCatalog.LIB_SHOWS_ID || collectionType == "tvshows" ->
                all.filter { it.type == MediaType.SERIES }
            libraryId == DemoCinemaCatalog.LIB_MUSIC_ID || collectionType == "music" ->
                all.filter { it.type == MediaType.MUSIC_ALBUM }
            libraryId == DemoCinemaCatalog.LIB_COLLECTIONS_ID || collectionType == "boxsets" ->
                all.filter { it.type == MediaType.BOX_SET }
            libraryId == DemoCinemaCatalog.LIB_PLAYLISTS_ID || collectionType == "playlists" ->
                all.filter { it.type == MediaType.PLAYLIST }
            libraryId.isNotBlank() -> all.filter { it.parentId == libraryId }
            else -> all.filter { it.type == MediaType.MOVIE || it.type == MediaType.SERIES }
        }

        val expandedYears = filter.years + filter.decades.flatMap { d -> (d until d + 10) }
        val filtered = scoped.filter { item ->
            val playedOk = when (filter.playedFilter) {
                PlayedFilter.ALL -> true
                PlayedFilter.PLAYED -> item.userData.played
                PlayedFilter.UNPLAYED -> !item.userData.played
            }
            val favOk = !filter.favoritesOnly || item.userData.isFavorite
            val genreOk = filter.genres.isEmpty() || item.genres.any { it in filter.genres }
            val studioOk = filter.studios.isEmpty() || item.studios.any { it in filter.studios }
            val ratingOk = filter.minCommunityRating == null || (item.communityRating ?: 0f) >= filter.minCommunityRating!!
            val officialOk = filter.officialRatings.isEmpty() || item.officialRating in filter.officialRatings
            val yearOk = expandedYears.isEmpty() || item.productionYear in expandedYears
            val qualityOk = filter.videoTypes.isEmpty() ||
                (VideoQualityFilter.UHD_4K in filter.videoTypes && item.is4k) ||
                (VideoQualityFilter.HD in filter.videoTypes)
            playedOk && favOk && genreOk && studioOk && ratingOk && officialOk && yearOk && qualityOk
        }

        val sorted = when (sort.field) {
            LibrarySortField.SORT_NAME -> filtered.sortedBy { (it.sortName ?: it.name).lowercase() }
            LibrarySortField.PREMIERE_DATE, LibrarySortField.PRODUCTION_YEAR ->
                filtered.sortedBy { it.productionYear ?: 0 }
            LibrarySortField.DATE_CREATED -> filtered.sortedBy { it.dateAddedEpochMs ?: 0L }
            LibrarySortField.DATE_PLAYED -> filtered.sortedBy { it.userData.lastPlayedEpochMs ?: 0L }
            LibrarySortField.COMMUNITY_RATING -> filtered.sortedBy { it.communityRating ?: 0f }
            LibrarySortField.CRITIC_RATING -> filtered.sortedBy { it.criticRating ?: 0f }
            LibrarySortField.RUNTIME -> filtered.sortedBy { it.runTimeTicks ?: 0L }
            LibrarySortField.OFFICIAL_RATING -> filtered.sortedBy { it.officialRating.orEmpty() }
            LibrarySortField.PLAY_COUNT -> filtered.sortedBy { it.userData.playCount }
            LibrarySortField.RANDOM -> filtered.shuffled()
            LibrarySortField.INDEX_NUMBER -> filtered.sortedBy { it.episodeNumber ?: it.trackNumber ?: 0 }
            LibrarySortField.PARENT_INDEX_NUMBER -> filtered.sortedBy { it.seasonNumber ?: it.discNumber ?: 0 }
            LibrarySortField.ALBUM -> filtered.sortedBy { it.albumName.orEmpty() }
            LibrarySortField.ALBUM_ARTIST -> filtered.sortedBy { it.albumArtist.orEmpty() }
            LibrarySortField.ARTIST -> filtered.sortedBy { it.artists.firstOrNull().orEmpty() }
        }

        return if (sort.direction == SortDirection.DESCENDING && sort.field != LibrarySortField.RANDOM) {
            sorted.reversed()
        } else {
            sorted
        }
    }
}
