package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.extractRemoteTrailers
import app.solstice.jellyfin.core.data.mapper.toDomainSegment
import app.solstice.jellyfin.core.data.mapper.toMediaItem
import app.solstice.jellyfin.core.database.dao.StreamChoiceDao
import app.solstice.jellyfin.core.database.entity.StreamChoiceEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceScope
import app.solstice.jellyfin.core.database.toTrackSelection
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.ItemDetailsBundle
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.PlaybackTrackSelection
import app.solstice.jellyfin.core.model.TrailerInfo
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import app.solstice.jellyfin.core.network.seerr.SeerrApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.mediaSegmentApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemSortBy
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaDetailsRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val streamChoiceDao: StreamChoiceDao,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val seerrApiClient: SeerrApiClient,
    private val demoState: DemoCinemaState,
) : MediaDetailsRepository {

    override suspend fun getItemDetails(itemId: String): AppResult<ItemDetailsBundle> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val item = demoState.findItem(itemId)
                ?: return@withContext AppResult.Error("Demo item not found: $itemId")
            val seasons = if (item.type == MediaType.SERIES) {
                demoState.items.value.filter { it.type == MediaType.SEASON && it.seriesId == item.id }
            } else {
                emptyList()
            }
            val episodes = when (item.type) {
                MediaType.SERIES -> demoState.items.value.filter { it.type == MediaType.EPISODE && it.seriesId == item.id }
                MediaType.SEASON -> demoState.items.value.filter { it.type == MediaType.EPISODE && it.seasonId == item.id }
                else -> emptyList()
            }
            val nextUp = episodes.firstOrNull { !it.userData.played } ?: episodes.firstOrNull()
            val similar = demoState.items.value
                .filter { it.type == item.type && it.id != item.id }
                .take(6)
            return@withContext AppResult.Success(
                ItemDetailsBundle(
                    item = item,
                    seasons = seasons,
                    episodes = episodes,
                    nextUpEpisode = nextUp,
                    extras = DemoCinemaCatalog.extrasFor(item.id),
                    trailers = DemoCinemaCatalog.trailersFor(item.id, item.name),
                    themeSongUrls = emptyList(),
                    memberCollections = demoState.items.value.filter { it.type == MediaType.BOX_SET },
                    similarItems = similar,
                    seerrSimilarItems = DemoCinemaCatalog.seerrItems.take(4),
                    mediaSegments = DemoCinemaCatalog.mediaSegmentsFor(item.id),
                    trackSelection = demoState.getTrackSelection(item.id),
                ),
            )
        }

        runRepoCall("Failed to load item details") {
            coroutineScope {
                val api = sessionContext.apiClient
                val baseUrl = sessionContext.activeBaseUrl
                val userUuid = sessionContext.activeUserUuidOrNull()
                    ?: throw IllegalStateException("No active user")
                val itemUuid = sessionContext.parseUuidOrNull(itemId)
                    ?: throw IllegalArgumentException("Invalid itemId: $itemId")
                val serverId = sessionContext.activeServerId()
                val userId = sessionContext.activeUserId()

                val rawItem = api.libraryApi.getItem(userId = userUuid, itemId = itemUuid).content
                val item = rawItem.toMediaItem(baseUrl, imageBuilder)

                val seasonsDef = async {
                    if (item.type == MediaType.SERIES) {
                        runCatching {
                            api.showApi.getSeasons(
                                seriesId = itemUuid,
                                userId = userUuid,
                                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }

                val episodesDef = async {
                    when (item.type) {
                        MediaType.SERIES -> runCatching {
                            api.showApi.getEpisodes(
                                seriesId = itemUuid,
                                userId = userUuid,
                                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                        }.getOrDefault(emptyList())

                        MediaType.SEASON -> {
                            val seriesUuid = sessionContext.parseUuidOrNull(item.seriesId)
                            if (seriesUuid != null) {
                                runCatching {
                                    api.showApi.getEpisodes(
                                        seriesId = seriesUuid,
                                        seasonId = itemUuid,
                                        userId = userUuid,
                                        fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                                    ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                                }.getOrDefault(emptyList())
                            } else {
                                emptyList()
                            }
                        }

                        else -> emptyList()
                    }
                }

                val nextUpDef = async {
                    if (item.type == MediaType.SERIES) {
                        runCatching {
                            api.showApi.getNextUp(
                                userId = userUuid,
                                seriesId = itemUuid,
                                limit = 1,
                                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                            ).content.items.firstOrNull()?.toMediaItem(baseUrl, imageBuilder)
                        }.getOrNull()
                    } else {
                        null
                    }
                }

                val extrasDef = async {
                    runCatching {
                        api.libraryApi.getSpecialFeatures(userId = userUuid, itemId = itemUuid)
                            .content.map { it.toMediaItem(baseUrl, imageBuilder) }
                    }.getOrDefault(emptyList())
                }

                val localTrailersDef = async {
                    runCatching {
                        api.libraryApi.getLocalTrailers(userId = userUuid, itemId = itemUuid)
                            .content.map { dto ->
                                TrailerInfo(
                                    id = dto.id.toString(),
                                    name = dto.name.orEmpty().ifBlank { "Local Trailer" },
                                    url = null,
                                    isLocal = true,
                                    localItemId = dto.id.toString(),
                                )
                            }
                    }.getOrDefault(emptyList())
                }

                val themeSongsDef = async {
                    runCatching {
                        val songs = api.libraryApi.getThemeSongs(
                            itemId = itemUuid,
                            userId = userUuid,
                            inheritFromParent = true,
                        ).content.items
                        val cleanBase = baseUrl?.trimEnd('/')
                        val token = sessionContext.activeAccessToken
                        val tokenParam = token?.takeIf { it.isNotBlank() }?.let { "?api_key=$it" }.orEmpty()
                        songs.mapNotNull { song ->
                            if (cleanBase.isNullOrBlank()) null
                            else "$cleanBase/Audio/${song.id}/universal$tokenParam"
                        }
                    }.getOrDefault(emptyList())
                }

                val similarDef = async {
                    runCatching {
                        api.libraryApi.getSimilarItems(
                            itemId = itemUuid,
                            userId = userUuid,
                            limit = 16,
                            fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                        ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                    }.getOrDefault(emptyList())
                }

                val segmentsDef = async {
                    runCatching {
                        api.mediaSegmentApi.getItemSegments(itemId = itemUuid)
                            .content.items.map { it.toDomainSegment() }
                    }.getOrDefault(emptyList())
                }

                val collectionsDef = async {
                    runCatching {
                        api.libraryApi.getItems(
                            userId = userUuid,
                            recursive = true,
                            includeItemTypes = listOf(BaseItemKind.BOX_SET),
                            limit = 20,
                        ).content.items
                            .filter { it.id != itemUuid }
                            .take(6)
                            .map { it.toMediaItem(baseUrl, imageBuilder) }
                    }.getOrDefault(emptyList())
                }

                val seerrSimilarDef = async {
                    if (seerrApiClient.currentSession.isConfigured &&
                        (item.type == MediaType.MOVIE || item.type == MediaType.SERIES)
                    ) {
                        val res = seerrApiClient.search(item.name, page = 1)
                        if (res is AppResult.Success) res.data.items.take(8) else emptyList()
                    } else {
                        emptyList()
                    }
                }

                val savedSelection = streamChoiceDao.get(serverId, userId, StreamChoiceScope.ITEM, itemId)
                    ?.toTrackSelection()

                val allTrailers = localTrailersDef.await() + rawItem.extractRemoteTrailers()

                ItemDetailsBundle(
                    item = item,
                    seasons = seasonsDef.await(),
                    episodes = episodesDef.await(),
                    nextUpEpisode = nextUpDef.await(),
                    extras = extrasDef.await(),
                    trailers = allTrailers,
                    themeSongUrls = themeSongsDef.await(),
                    memberCollections = collectionsDef.await(),
                    similarItems = similarDef.await(),
                    seerrSimilarItems = seerrSimilarDef.await(),
                    mediaSegments = segmentsDef.await(),
                    trackSelection = savedSelection,
                )
            }
        }
    }

    override suspend fun getSeasons(seriesId: String): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(
                demoState.items.value.filter { it.type == MediaType.SEASON && it.seriesId == seriesId },
            )
        }
        runRepoCall("Failed to load seasons") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val seriesUuid = sessionContext.parseUuidOrNull(seriesId) ?: throw IllegalArgumentException("Invalid seriesId")
            sessionContext.apiClient.showApi.getSeasons(
                seriesId = seriesUuid,
                userId = userUuid,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getEpisodes(seriesId: String, seasonId: String?): AppResult<List<MediaItem>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val eps = demoState.items.value.filter {
                    it.type == MediaType.EPISODE &&
                        it.seriesId == seriesId &&
                        (seasonId == null || it.seasonId == seasonId)
                }
                return@withContext AppResult.Success(eps)
            }
            runRepoCall("Failed to load episodes") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val seriesUuid = sessionContext.parseUuidOrNull(seriesId) ?: throw IllegalArgumentException("Invalid seriesId")
                val seasonUuid = sessionContext.parseUuidOrNull(seasonId)
                sessionContext.apiClient.showApi.getEpisodes(
                    seriesId = seriesUuid,
                    seasonId = seasonUuid,
                    userId = userUuid,
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
            }
        }

    override suspend fun getPersonDetails(personId: String): AppResult<Pair<PersonCredit, List<MediaItem>>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val person = DemoCinemaCatalog.people.firstOrNull { it.id == personId }
                    ?: DemoCinemaCatalog.people.first()
                val appearances = demoState.items.value.filter { item ->
                    item.people.any { it.id == person.id }
                }.ifEmpty { demoState.items.value.filter { it.type == MediaType.MOVIE }.take(4) }
                return@withContext AppResult.Success(person to appearances)
            }
            runRepoCall("Failed to load person details") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val personUuid = sessionContext.parseUuidOrNull(personId) ?: throw IllegalArgumentException("Invalid personId")
                val baseUrl = sessionContext.activeBaseUrl
                val api = sessionContext.apiClient

                val dto = api.libraryApi.getItem(userId = userUuid, itemId = personUuid).content
                val credit = PersonCredit(
                    id = dto.id.toString(),
                    name = dto.name.orEmpty().ifBlank { "Person" },
                    imageUrl = dto.imageTags?.get(org.jellyfin.sdk.model.api.ImageType.PRIMARY)?.let {
                        imageBuilder.primaryUrl(dto.id.toString(), tag = it, maxWidth = 480, baseUrl = baseUrl)
                    },
                    isFavorite = dto.userData?.isFavorite == true,
                    birthDate = dto.premiereDate?.toLocalDate()?.toString(),
                    deathDate = dto.endDate?.toLocalDate()?.toString(),
                    birthPlace = dto.productionLocations?.firstOrNull(),
                    biography = dto.overview,
                )

                val appearances = api.libraryApi.getItems(
                    userId = userUuid,
                    personIds = listOf(personUuid),
                    recursive = true,
                    includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES, BaseItemKind.EPISODE),
                    sortBy = listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.SORT_NAME),
                    fields = listOf(ItemFields.OVERVIEW, ItemFields.PRIMARY_IMAGE_ASPECT_RATIO),
                    limit = 100,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }

                credit to appearances
            }
        }

    override suspend fun setPlayed(itemId: String, played: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.setPlayed(itemId, played)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to update watched state") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
            if (played) {
                sessionContext.apiClient.userDataApi.markPlayedItem(userId = userUuid, itemId = itemUuid)
            } else {
                sessionContext.apiClient.userDataApi.markUnplayedItem(userId = userUuid, itemId = itemUuid)
            }
            Unit
        }
    }

    override suspend fun setFavorite(itemId: String, favorite: Boolean): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.setFavorite(itemId, favorite)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to update favorite state") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
            if (favorite) {
                sessionContext.apiClient.userDataApi.markFavoriteItem(userId = userUuid, itemId = itemUuid)
            } else {
                sessionContext.apiClient.userDataApi.unmarkFavoriteItem(userId = userUuid, itemId = itemUuid)
            }
            Unit
        }
    }

    override suspend fun deleteItem(itemId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.deleteItem(itemId)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to delete item") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
            sessionContext.apiClient.libraryApi.deleteItem(itemId = itemUuid)
            Unit
        }
    }

    override suspend fun refreshMetadata(itemId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) return@withContext AppResult.Success(Unit)
        runRepoCall("Failed to refresh metadata") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
            sessionContext.apiClient.libraryApi.getItem(userId = userUuid, itemId = itemUuid)
            Unit
        }
    }

    override suspend fun savePrePlaybackTrackSelection(
        itemId: String,
        selection: PlaybackTrackSelection,
    ): AppResult<Unit> = runRepoCall("Failed to save track selection") {
        if (sessionContext.isDemoMode()) {
            demoState.saveTrackSelection(itemId, selection)
            return@runRepoCall
        }
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        streamChoiceDao.upsert(
            StreamChoiceEntity(
                serverId = serverId,
                userId = userId,
                scopeType = StreamChoiceScope.ITEM,
                targetId = itemId,
                mediaSourceId = selection.mediaSourceId,
                audioStreamIndex = selection.audioStreamIndex,
                subtitleStreamIndex = selection.subtitleStreamIndex,
                subtitlesEnabled = selection.subtitlesEnabled,
                subtitleDelayMs = selection.subtitleDelayMs,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun clearSavedTrackSelection(itemId: String): AppResult<Unit> =
        runRepoCall("Failed to clear saved track selection") {
            if (sessionContext.isDemoMode()) {
                demoState.clearTrackSelection(itemId)
                return@runRepoCall
            }
            streamChoiceDao.delete(
                serverId = sessionContext.activeServerId(),
                userId = sessionContext.activeUserId(),
                scopeType = StreamChoiceScope.ITEM,
                targetId = itemId,
            )
        }
}
