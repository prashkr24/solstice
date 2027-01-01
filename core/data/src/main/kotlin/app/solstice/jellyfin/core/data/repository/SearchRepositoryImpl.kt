package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.toMediaItem
import app.solstice.jellyfin.core.data.mapper.toSdkBaseItemKind
import app.solstice.jellyfin.core.database.dao.SearchHistoryDao
import app.solstice.jellyfin.core.database.entity.SearchHistoryEntity
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.repository.SearchRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import app.solstice.jellyfin.core.network.seerr.SeerrApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.personApi
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class SearchRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val searchHistoryDao: SearchHistoryDao,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val seerrApiClient: SeerrApiClient,
    private val demoState: DemoCinemaState,
) : SearchRepository {

    override suspend fun searchLocal(
        query: String,
        excludedTypes: Set<MediaType>,
        limitPerType: Int,
    ): AppResult<Map<MediaType, List<MediaItem>>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext AppResult.Success(emptyMap())

        if (sessionContext.isDemoMode()) {
            val q = trimmed.lowercase()
            val allDemo = buildList {
                addAll(demoState.items.value)
                DemoCinemaCatalog.people.forEach { person ->
                    add(
                        MediaItem(
                            id = person.id,
                            name = person.name,
                            type = MediaType.PERSON,
                            overview = person.biography,
                            primaryImageUrl = person.imageUrl,
                        ),
                    )
                }
                val (channels, _) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(System.currentTimeMillis())
                channels.forEach { ch ->
                    add(
                        MediaItem(
                            id = ch.id,
                            name = ch.name,
                            type = MediaType.LIVE_TV_CHANNEL,
                            overview = ch.currentProgram?.title,
                            primaryImageUrl = ch.logoUrl,
                            channelNumber = ch.number,
                            channelName = ch.name,
                        ),
                    )
                }
            }
            val matches = allDemo
                .filter { it.type !in excludedTypes }
                .filter { item ->
                    item.name.lowercase().contains(q) ||
                        item.overview?.lowercase()?.contains(q) == true ||
                        item.genres.any { it.lowercase().contains(q) } ||
                        item.seriesName?.lowercase()?.contains(q) == true
                }
                .sortedByDescending { relevanceScore(it.name, q) }
                .groupBy { it.type }
                .mapValues { (_, list) -> list.take(limitPerType) }
            return@withContext AppResult.Success(matches)
        }

        runRepoCall("Search failed") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val api = sessionContext.apiClient
            val baseUrl = sessionContext.activeBaseUrl
            val targetTypes = SEARCHABLE_TYPES.filterNot { it in excludedTypes }
            val sdkItemTypes = targetTypes
                .filterNot { it == MediaType.PERSON }
                .mapNotNull { it.toSdkBaseItemKind() }

            val found = mutableListOf<MediaItem>()
            if (sdkItemTypes.isNotEmpty()) {
                val items = api.libraryApi.getItems(
                    userId = userUuid,
                    searchTerm = trimmed,
                    recursive = true,
                    includeItemTypes = sdkItemTypes,
                    limit = (limitPerType * 4).coerceAtMost(150),
                    fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                found += items
            }

            if (MediaType.PERSON in targetTypes) {
                runCatching {
                    api.personApi.getPersons(
                        searchTerm = trimmed,
                        userId = userUuid,
                        limit = limitPerType,
                    ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                }.getOrNull()?.let { found += it }
            }

            val q = trimmed.lowercase()
            found
                .sortedByDescending { relevanceScore(it.name, q) }
                .groupBy { it.type }
                .mapValues { (_, list) -> list.take(limitPerType) }
        }
    }

    override suspend fun searchSeerr(query: String, page: Int): AppResult<PagedResult<SeerrMediaItem>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) return@withContext AppResult.Success(PagedResult(emptyList(), 0, 0))
            if (sessionContext.isDemoMode()) {
                val q = trimmed.lowercase()
                val matches = demoState.seerrItems.value.filter {
                    it.title.lowercase().contains(q) || it.overview?.lowercase()?.contains(q) == true
                }
                return@withContext AppResult.Success(PagedResult(matches, matches.size, 0))
            }
            if (!seerrApiClient.currentSession.isConfigured) {
                return@withContext AppResult.Success(PagedResult(emptyList(), 0, 0))
            }
            seerrApiClient.search(trimmed, page)
        }

    override fun observeRecentQueries(): Flow<List<String>> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            val serverId = pointer.activeServerId ?: DemoCinemaCatalog.DEMO_SERVER_ID
            val userId = pointer.activeUserId ?: DemoCinemaCatalog.DEMO_USER_ID
            searchHistoryDao.observeRecent(serverId, userId, limit = 20).map { list ->
                list.map { it.query }
            }
        }

    override suspend fun saveRecentQuery(query: String) {
        val cleaned = query.trim()
        if (cleaned.length < 2) return
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                serverId = sessionContext.activeServerId(),
                userId = sessionContext.activeUserId(),
                normalizedQuery = cleaned.lowercase(),
                query = cleaned,
                searchedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun clearRecentQueries() {
        searchHistoryDao.clearForUser(
            serverId = sessionContext.activeServerId(),
            userId = sessionContext.activeUserId(),
        )
    }

    private fun relevanceScore(title: String, queryLower: String): Int {
        val lower = title.lowercase()
        return when {
            lower == queryLower -> 100
            lower.startsWith(queryLower) -> 80
            lower.contains(" $queryLower") -> 60
            lower.contains(queryLower) -> 40
            else -> 10
        }
    }

    companion object {
        /**
         * All 15 searchable Jellyfin item kinds matching Wholphin Domain 10.
         */
        val SEARCHABLE_TYPES: List<MediaType> = listOf(
            MediaType.MOVIE,
            MediaType.SERIES,
            MediaType.EPISODE,
            MediaType.BOX_SET,
            MediaType.PLAYLIST,
            MediaType.PERSON,
            MediaType.MUSIC_ALBUM,
            MediaType.MUSIC_ARTIST,
            MediaType.AUDIO,
            MediaType.HOME_VIDEO,
            MediaType.PHOTO,
            MediaType.LIVE_TV_CHANNEL,
            MediaType.LIVE_TV_PROGRAM,
            MediaType.GENRE,
            MediaType.STUDIO,
        )
    }
}
