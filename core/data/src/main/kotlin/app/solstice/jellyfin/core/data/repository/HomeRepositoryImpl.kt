package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.toLibraryInfo
import app.solstice.jellyfin.core.data.mapper.toMediaItem
import app.solstice.jellyfin.core.data.mapper.toSdkBaseItemKind
import app.solstice.jellyfin.core.data.mapper.toSdkItemSortBy
import app.solstice.jellyfin.core.data.mapper.toSdkSortOrder
import app.solstice.jellyfin.core.database.DatabaseJson
import app.solstice.jellyfin.core.database.dao.CachedMediaItemDao
import app.solstice.jellyfin.core.database.dao.HomeRowConfigDao
import app.solstice.jellyfin.core.database.dao.LibraryViewPrefDao
import app.solstice.jellyfin.core.database.dao.RemovedNextUpDao
import app.solstice.jellyfin.core.database.entity.LibraryViewPrefEntity
import app.solstice.jellyfin.core.database.entity.RemovedNextUpEntity
import app.solstice.jellyfin.core.database.toCachedEntity
import app.solstice.jellyfin.core.database.toEntity
import app.solstice.jellyfin.core.database.toMediaItemOrNull
import app.solstice.jellyfin.core.database.toModel
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.HomeFeedState
import app.solstice.jellyfin.core.model.HomeRowData
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.RowViewOptions
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.network.companion.CompanionApiClient
import app.solstice.jellyfin.core.network.di.AuthOkHttpClient
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jellyfin.sdk.api.client.extensions.genreApi
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.liveTvApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.studioApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.api.client.extensions.userViewApi
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemFields
import org.jellyfin.sdk.model.api.ItemFilter
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import timber.log.Timber
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
@OptIn(ExperimentalCoroutinesApi::class)
class HomeRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val homeRowConfigDao: HomeRowConfigDao,
    private val removedNextUpDao: RemovedNextUpDao,
    private val libraryViewPrefDao: LibraryViewPrefDao,
    private val cachedMediaItemDao: CachedMediaItemDao,
    private val companionApiClient: CompanionApiClient,
    private val imageBuilder: JellyfinImageUrlBuilder,
    @param:AuthOkHttpClient private val authOkHttpClient: OkHttpClient,
    private val demoState: DemoCinemaState,
) : HomeRepository {

    private val liveFeedState = MutableStateFlow(HomeFeedState())
    private val liveLibrariesState = MutableStateFlow<List<LibraryInfo>>(emptyList())

    override fun observeHomeFeed(): Flow<HomeFeedState> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            if (pointer.isDemoMode || pointer.activeServerId == DemoCinemaCatalog.DEMO_SERVER_ID) {
                combine(
                    demoState.items,
                    demoState.homeRows,
                    demoState.removedNextUp,
                    preferencesDataSource.preferences,
                ) { _, rows, removed, prefs ->
                    buildDemoHomeFeed(rows, removed, prefs.home.maxItemsPerRow)
                }
            } else {
                liveFeedState
            }
        }

    override fun observeLibraries(): Flow<List<LibraryInfo>> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            if (pointer.isDemoMode || pointer.activeServerId == DemoCinemaCatalog.DEMO_SERVER_ID) {
                demoState.libraries
            } else {
                val serverId = pointer.activeServerId ?: return@flatMapLatest liveLibrariesState
                val userId = pointer.activeUserId ?: return@flatMapLatest liveLibrariesState
                combine(
                    liveLibrariesState,
                    libraryViewPrefDao.observeAllForUser(serverId, userId),
                ) { libs, prefs ->
                    val prefMap = prefs.associateBy { it.libraryId }
                    libs.map { lib ->
                        val p = prefMap[lib.id]
                        if (p != null) {
                            lib.copy(isPinned = p.isPinnedInDrawer, sortOrder = p.drawerSortOrder)
                        } else {
                            lib
                        }
                    }.sortedBy { it.sortOrder }
                }
            }
        }

    override fun observeHomeRowSpecs(): Flow<List<HomeRowSpec>> =
        preferencesDataSource.sessionPointer.flatMapLatest { pointer ->
            if (pointer.isDemoMode || pointer.activeServerId == DemoCinemaCatalog.DEMO_SERVER_ID) {
                demoState.homeRows
            } else {
                val serverId = pointer.activeServerId ?: return@flatMapLatest flowOf(emptyList())
                val userId = pointer.activeUserId ?: return@flatMapLatest flowOf(emptyList())
                homeRowConfigDao.observeRows(serverId, userId).map { entities ->
                    entities.map { it.toModel() }
                }
            }
        }

    override suspend fun refreshHome(): AppResult<HomeFeedState> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val prefs = preferencesDataSource.preferences.first()
            val feed = buildDemoHomeFeed(
                rows = demoState.homeRows.value,
                removedNextUp = demoState.removedNextUp.value,
                maxItems = prefs.home.maxItemsPerRow,
            )
            return@withContext AppResult.Success(feed)
        }

        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        val userUuid = sessionContext.activeUserUuidOrNull()
            ?: return@withContext AppResult.Error("No authenticated Jellyfin user")

        // Emit fast-boot cached feed immediately if current state is empty
        if (liveFeedState.value.rows.isEmpty()) {
            val cachedHero = cachedMediaItemDao.getBucket(serverId, userId, BUCKET_HERO)
                .mapNotNull { it.toMediaItemOrNull() }
            if (cachedHero.isNotEmpty()) {
                liveFeedState.value = liveFeedState.value.copy(heroItems = cachedHero, isRefreshing = true)
            }
        } else {
            liveFeedState.value = liveFeedState.value.copy(isRefreshing = true)
        }

        runRepoCall("Failed to load Home feed") {
            val api = sessionContext.apiClient
            val baseUrl = sessionContext.activeBaseUrl
            val prefs = preferencesDataSource.preferences.first()
            val maxItems = prefs.home.maxItemsPerRow.coerceIn(5, 50)

            // 1. Load user libraries & DVR recording folders
            val views = api.userViewApi.getUserViews(userId = userUuid).content.items
            val prefMap = libraryViewPrefDao.observeAllForUser(serverId, userId).first().associateBy { it.libraryId }
            val libraries = views.mapIndexed { idx, dto ->
                val savedPref = prefMap[dto.id.toString()]
                dto.toLibraryInfo(
                    baseUrl = baseUrl,
                    imageBuilder = imageBuilder,
                    sortOrder = savedPref?.drawerSortOrder ?: idx,
                    isPinned = savedPref?.isPinnedInDrawer ?: true,
                )
            }.sortedBy { it.sortOrder }
            liveLibrariesState.value = libraries

            // 2. Sync removed Next Up map from Jellyfin DisplayPreferences (Edge Case #15)
            val remoteRemoved = companionApiClient.getRemovedNextUpMap(userId)
            val localRemoved = removedNextUpDao.getAll(serverId, userId).associate { it.seriesId to it.removedAtEpochMs }
            val removedMap = localRemoved + remoteRemoved

            // 3. Resolve row specs across all 5 HomeSyncSources
            val (specs, resolvedSyncSource) = resolveRowSpecs(
                serverId = serverId,
                userId = userId,
                preferredSource = prefs.home.syncSource,
                libraries = libraries,
            )

            // 4. Fetch all enabled rows in parallel
            val populatedRows = coroutineScope {
                specs.filter { it.enabled }.map { spec ->
                    async {
                        val items = runCatching {
                            loadItemsForRow(
                                spec = spec,
                                userUuid = userUuid,
                                maxItems = maxItems,
                                maxDaysNextUp = prefs.home.maxDaysNextUp,
                                enableRewatchingNextUp = prefs.home.enableRewatchingNextUp,
                                removedNextUp = removedMap,
                            )
                        }.onFailure {
                            Timber.w(it, "Failed to load Home row %s (%s)", spec.title, spec.type)
                        }.getOrDefault(emptyList())
                        HomeRowData(spec = spec, items = items, totalCount = items.size)
                    }
                }.awaitAll()
            }.filter { it.items.isNotEmpty() }

            // 5. Build 6-slide Panoramic Spotlight Hero list from richest backdrop items
            val heroPool = buildList {
                populatedRows.forEach { row ->
                    row.items.forEach { item ->
                        if (!item.backdropImageUrl.isNullOrBlank() &&
                            (item.type == MediaType.MOVIE || item.type == MediaType.SERIES || item.type == MediaType.EPISODE)
                        ) {
                            add(item)
                        }
                    }
                }
            }.distinctBy { it.id }.take(6)

            // Cache hero & watch-next buckets for fast startup and Android TV Watch Next sync
            val now = System.currentTimeMillis()
            cachedMediaItemDao.replaceBucket(
                serverId = serverId,
                userId = userId,
                bucket = BUCKET_HERO,
                items = heroPool.mapIndexed { idx, item -> item.toCachedEntity(serverId, userId, BUCKET_HERO, idx, now) },
            )
            val continueRow = populatedRows.firstOrNull {
                it.spec.type == HomeRowType.CONTINUE_WATCHING_COMBINED || it.spec.type == HomeRowType.CONTINUE_WATCHING
            }?.items.orEmpty()
            cachedMediaItemDao.replaceBucket(
                serverId = serverId,
                userId = userId,
                bucket = BUCKET_WATCH_NEXT,
                items = continueRow.mapIndexed { idx, item ->
                    item.toCachedEntity(serverId, userId, BUCKET_WATCH_NEXT, idx, now)
                },
            )

            val feed = HomeFeedState(
                heroItems = heroPool,
                rows = populatedRows,
                syncSource = resolvedSyncSource,
                isRefreshing = false,
            )
            liveFeedState.value = feed
            feed
        }.also {
            if (it is AppResult.Error) {
                liveFeedState.value = liveFeedState.value.copy(isRefreshing = false)
            }
        }
    }

    override suspend fun saveHomeRowSpecs(
        rows: List<HomeRowSpec>,
        syncSource: HomeSyncSource,
    ): AppResult<Unit> = runRepoCall("Failed to save Home layout") {
        val ordered = rows.mapIndexed { idx, spec -> spec.copy(sortOrder = idx) }
        preferencesDataSource.updateHome { it.copy(syncSource = syncSource) }

        if (sessionContext.isDemoMode()) {
            demoState.saveHomeRows(ordered)
            return@runRepoCall
        }

        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        homeRowConfigDao.replaceAllForUser(
            serverId = serverId,
            userId = userId,
            rows = ordered.map { it.toEntity(serverId, userId, syncSource) },
        )

        if (syncSource == HomeSyncSource.SERVER_PROFILE) {
            val encoded = DatabaseJson.encode(ordered)
            companionApiClient.saveServerProfileHomeSettingsJson(userId = userId, homeSettingsJson = encoded)
        }
    }

    override suspend fun applyHomePreset(presetId: String): AppResult<List<HomeRowSpec>> {
        val libraries = if (sessionContext.isDemoMode()) demoState.libraries.value else liveLibrariesState.value
        val presetRows = buildPresetRows(presetId, libraries)
        val syncSource = preferencesDataSource.preferences.first().home.syncSource
        return when (val saved = saveHomeRowSpecs(presetRows, syncSource)) {
            is AppResult.Error -> saved
            is AppResult.Success -> AppResult.Success(presetRows)
        }
    }

    override suspend fun updateLibraryPins(libraries: List<LibraryInfo>): AppResult<Unit> =
        runRepoCall("Failed to update library pins") {
            val ordered = libraries.mapIndexed { idx, lib -> lib.copy(sortOrder = idx) }
            preferencesDataSource.updateAppearance {
                it.copy(pinnedLibraryIds = ordered.filter { lib -> lib.isPinned }.map { lib -> lib.id })
            }
            if (sessionContext.isDemoMode()) {
                demoState.updateLibraries(ordered)
                return@runRepoCall
            }
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            val now = System.currentTimeMillis()
            val entities = ordered.map { lib ->
                val existing = libraryViewPrefDao.get(serverId, userId, lib.id)
                (existing ?: LibraryViewPrefEntity(serverId = serverId, userId = userId, libraryId = lib.id)).copy(
                    isPinnedInDrawer = lib.isPinned,
                    drawerSortOrder = lib.sortOrder,
                    updatedAtEpochMs = now,
                )
            }
            libraryViewPrefDao.upsertAll(entities)
        }

    override suspend fun getRemovedNextUp(): AppResult<List<RemovedNextUpEntry>> {
        if (sessionContext.isDemoMode()) {
            return AppResult.Success(demoState.removedNextUp.value)
        }
        return runRepoCall("Failed to load removed Next Up list") {
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            removedNextUpDao.getAll(serverId, userId).map { it.toModel() }
        }
    }

    override suspend fun removeFromNextUp(seriesId: String, seriesName: String): AppResult<Unit> =
        runRepoCall("Failed to remove series from Next Up") {
            if (sessionContext.isDemoMode()) {
                demoState.removeFromNextUp(seriesId, seriesName)
                return@runRepoCall
            }
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            val now = System.currentTimeMillis()
            removedNextUpDao.upsert(
                RemovedNextUpEntity(
                    serverId = serverId,
                    userId = userId,
                    seriesId = seriesId,
                    seriesName = seriesName,
                    removedAtEpochMs = now,
                ),
            )
            val map = removedNextUpDao.getAll(serverId, userId).associate { it.seriesId to it.removedAtEpochMs }
            companionApiClient.saveRemovedNextUpMap(userId, map)
        }

    override suspend fun restoreToNextUp(seriesId: String): AppResult<Unit> =
        runRepoCall("Failed to restore series to Next Up") {
            if (sessionContext.isDemoMode()) {
                demoState.restoreToNextUp(seriesId)
                return@runRepoCall
            }
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            removedNextUpDao.delete(serverId, userId, seriesId)
            val map = removedNextUpDao.getAll(serverId, userId).associate { it.seriesId to it.removedAtEpochMs }
            companionApiClient.saveRemovedNextUpMap(userId, map)
        }

    override suspend fun removeFromContinueWatching(itemId: String): AppResult<Unit> =
        runRepoCall("Failed to remove item from Continue Watching") {
            if (sessionContext.isDemoMode()) {
                demoState.removeFromContinueWatching(itemId)
                return@runRepoCall
            }
            val uuid = sessionContext.parseUuidOrNull(itemId)
                ?: throw IllegalArgumentException("Invalid itemId: $itemId")
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            sessionContext.apiClient.userDataApi.markUnplayedItem(userId = userUuid, itemId = uuid)
        }

    // --- Row resolution across all 5 Wholphin sync sources & all 15 row types ---

    private suspend fun resolveRowSpecs(
        serverId: String,
        userId: String,
        preferredSource: HomeSyncSource,
        libraries: List<LibraryInfo>,
    ): Pair<List<HomeRowSpec>, HomeSyncSource> {
        when (preferredSource) {
            HomeSyncSource.PLUGIN -> {
                val raw = companionApiClient.getPluginHomeSettings()
                val parsed = DatabaseJson.decodeOrNull<List<HomeRowSpec>>(raw)
                if (!parsed.isNullOrEmpty()) return parsed to HomeSyncSource.PLUGIN
            }

            HomeSyncSource.SERVER_PROFILE -> {
                val raw = companionApiClient.getServerProfileHomeSettingsJson(userId)
                val parsed = DatabaseJson.decodeOrNull<List<HomeRowSpec>>(raw)
                if (!parsed.isNullOrEmpty()) return parsed to HomeSyncSource.SERVER_PROFILE
            }

            HomeSyncSource.WEB_CONFIG -> {
                val webSections = companionApiClient.getWebHomeSections(userId)
                if (webSections is AppResult.Success && webSections.data.isNotEmpty()) {
                    val mapped = mapWebSectionsToRows(webSections.data, libraries)
                    if (mapped.isNotEmpty()) return mapped to HomeSyncSource.WEB_CONFIG
                }
            }

            HomeSyncSource.LOCAL -> {
                val localRows = homeRowConfigDao.getRows(serverId, userId).map { it.toModel() }
                if (localRows.isNotEmpty()) return localRows to HomeSyncSource.LOCAL
            }

            HomeSyncSource.DEFAULT -> Unit
        }

        val localFallback = homeRowConfigDao.getRows(serverId, userId).map { it.toModel() }
        if (localFallback.isNotEmpty()) return localFallback to HomeSyncSource.LOCAL

        return buildPresetRows(PRESET_DEFAULT, libraries) to HomeSyncSource.DEFAULT
    }

    private suspend fun loadItemsForRow(
        spec: HomeRowSpec,
        userUuid: java.util.UUID,
        maxItems: Int,
        maxDaysNextUp: Int,
        enableRewatchingNextUp: Boolean,
        removedNextUp: Map<String, Long>,
    ): List<MediaItem> {
        val api = sessionContext.apiClient
        val baseUrl = sessionContext.activeBaseUrl
        val parentUuid = sessionContext.parseUuidOrNull(spec.parentId)

        return when (spec.type) {
            HomeRowType.CONTINUE_WATCHING -> {
                api.libraryApi.getResumeItems(
                    userId = userUuid,
                    limit = maxItems,
                    fields = STANDARD_ITEM_FIELDS,
                    enableImageTypes = STANDARD_IMAGE_TYPES,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.NEXT_UP -> {
                fetchNextUpFiltered(userUuid, maxItems, maxDaysNextUp, enableRewatchingNextUp, removedNextUp)
            }

            HomeRowType.CONTINUE_WATCHING_COMBINED -> coroutineScope {
                val resumeDef = async {
                    api.libraryApi.getResumeItems(
                        userId = userUuid,
                        limit = maxItems,
                        fields = STANDARD_ITEM_FIELDS,
                        enableImageTypes = STANDARD_IMAGE_TYPES,
                    ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
                }
                val nextUpDef = async {
                    fetchNextUpFiltered(userUuid, maxItems, maxDaysNextUp, enableRewatchingNextUp, removedNextUp)
                }
                val resume = resumeDef.await()
                val resumeIds = resume.map { it.id }.toSet()
                val nextUp = nextUpDef.await().filterNot { it.id in resumeIds }
                // Chronological interleaving (Edge Case #15)
                (resume + nextUp)
                    .sortedByDescending { it.userData.lastPlayedEpochMs ?: it.dateAddedEpochMs ?: 0L }
                    .take(maxItems)
            }

            HomeRowType.RECENTLY_ADDED -> {
                api.libraryApi.getLatestMedia(
                    userId = userUuid,
                    parentId = parentUuid,
                    limit = maxItems,
                    fields = STANDARD_ITEM_FIELDS,
                    enableImageTypes = STANDARD_IMAGE_TYPES,
                ).content.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.RECENTLY_RELEASED -> {
                api.libraryApi.getItems(
                    userId = userUuid,
                    parentId = parentUuid,
                    recursive = true,
                    sortBy = listOf(ItemSortBy.PREMIERE_DATE, ItemSortBy.PRODUCTION_YEAR),
                    sortOrder = listOf(SortOrder.DESCENDING),
                    limit = maxItems,
                    fields = STANDARD_ITEM_FIELDS,
                    includeItemTypes = listOfNotNull(spec.itemKindFilter?.toSdkBaseItemKind())
                        .ifEmpty { listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES) },
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.GENRES -> {
                api.genreApi.getGenres(
                    userId = userUuid,
                    parentId = parentUuid,
                    limit = maxItems,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.STUDIOS -> {
                api.studioApi.getStudios(
                    userId = userUuid,
                    parentId = parentUuid,
                    limit = maxItems,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.FAVORITES -> {
                api.libraryApi.getItems(
                    userId = userUuid,
                    recursive = true,
                    filters = listOf(ItemFilter.IS_FAVORITE),
                    includeItemTypes = listOfNotNull(spec.itemKindFilter?.toSdkBaseItemKind()),
                    sortBy = listOf(ItemSortBy.SORT_NAME),
                    limit = maxItems,
                    fields = STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.RECORDINGS -> {
                api.liveTvApi.getRecordings(
                    userId = userUuid,
                    limit = maxItems,
                    isInProgress = true,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.TV_PROGRAMS -> {
                api.liveTvApi.getRecommendedPrograms(
                    userId = userUuid,
                    isAiring = true,
                    limit = maxItems,
                    enableImageTypes = STANDARD_IMAGE_TYPES,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.TV_CHANNELS -> {
                api.liveTvApi.getLiveTvChannels(
                    userId = userUuid,
                    limit = maxItems,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.SUGGESTIONS -> {
                // Wholphin 40% genre-matched unwatched from top-3 recently played, 30% fresh unwatched, 30% random unwatched
                fetchPersonalizedSuggestions(userUuid, parentUuid, maxItems)
            }

            HomeRowType.BY_PARENT, HomeRowType.GET_ITEMS -> {
                val sortBy = spec.sortOption?.field?.toSdkItemSortBy() ?: ItemSortBy.DATE_CREATED
                val sortOrder = spec.sortOption?.direction?.toSdkSortOrder() ?: SortOrder.DESCENDING
                api.libraryApi.getItems(
                    userId = userUuid,
                    parentId = parentUuid,
                    recursive = spec.type == HomeRowType.GET_ITEMS,
                    sortBy = listOf(sortBy),
                    sortOrder = listOf(sortOrder),
                    includeItemTypes = listOfNotNull(spec.itemKindFilter?.toSdkBaseItemKind()),
                    genres = spec.filter?.genres?.toList()?.takeIf { it.isNotEmpty() },
                    limit = maxItems,
                    fields = STANDARD_ITEM_FIELDS,
                ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
            }

            HomeRowType.CUSTOM_ENDPOINT -> {
                fetchCustomEndpointItems(spec.customEndpointPath, baseUrl)
            }
        }
    }

    private suspend fun fetchNextUpFiltered(
        userUuid: java.util.UUID,
        maxItems: Int,
        maxDaysNextUp: Int,
        enableRewatchingNextUp: Boolean,
        removedNextUp: Map<String, Long>,
    ): List<MediaItem> {
        val cutoff = if (maxDaysNextUp > 0) {
            Instant.now().minus(maxDaysNextUp.toLong(), ChronoUnit.DAYS).atOffset(ZoneOffset.UTC).toLocalDateTime()
        } else {
            null
        }
        val items = sessionContext.apiClient.showApi.getNextUp(
            userId = userUuid,
            limit = maxItems,
            fields = STANDARD_ITEM_FIELDS,
            enableRewatching = enableRewatchingNextUp,
            nextUpDateCutoff = cutoff,
        ).content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }

        return items.filterNot { item ->
            val removedAt = item.seriesId?.let { removedNextUp[it] } ?: return@filterNot false
            val playedAt = item.userData.lastPlayedEpochMs ?: 0L
            playedAt <= removedAt
        }
    }

    private suspend fun fetchPersonalizedSuggestions(
        userUuid: java.util.UUID,
        parentUuid: java.util.UUID?,
        maxItems: Int,
    ): List<MediaItem> = coroutineScope {
        val api = sessionContext.apiClient
        val baseUrl = sessionContext.activeBaseUrl

        val recentPlayed = api.libraryApi.getItems(
            userId = userUuid,
            parentId = parentUuid,
            recursive = true,
            filters = listOf(ItemFilter.IS_PLAYED),
            includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
            sortBy = listOf(ItemSortBy.DATE_PLAYED),
            sortOrder = listOf(SortOrder.DESCENDING),
            limit = 3,
            fields = listOf(ItemFields.GENRES),
        ).content.items

        val topGenres = recentPlayed.flatMap { it.genres.orEmpty() }.distinct().take(4)
        val genreQuota = (maxItems * 0.4f).toInt().coerceAtLeast(1)
        val freshQuota = (maxItems * 0.3f).toInt().coerceAtLeast(1)
        val randomQuota = (maxItems - genreQuota - freshQuota).coerceAtLeast(1)

        val genreDef = async {
            if (topGenres.isEmpty()) emptyList()
            else api.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                filters = listOf(ItemFilter.IS_UNPLAYED),
                genres = topGenres,
                includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                sortBy = listOf(ItemSortBy.COMMUNITY_RATING),
                sortOrder = listOf(SortOrder.DESCENDING),
                limit = genreQuota,
                fields = STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
        }
        val freshDef = async {
            api.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                filters = listOf(ItemFilter.IS_UNPLAYED),
                includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                sortBy = listOf(ItemSortBy.DATE_CREATED),
                sortOrder = listOf(SortOrder.DESCENDING),
                limit = freshQuota,
                fields = STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
        }
        val randomDef = async {
            api.libraryApi.getItems(
                userId = userUuid,
                parentId = parentUuid,
                recursive = true,
                filters = listOf(ItemFilter.IS_UNPLAYED),
                includeItemTypes = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES),
                sortBy = listOf(ItemSortBy.RANDOM),
                limit = randomQuota,
                fields = STANDARD_ITEM_FIELDS,
            ).content.items.map { it.toMediaItem(baseUrl, imageBuilder) }
        }

        (genreDef.await() + freshDef.await() + randomDef.await())
            .distinctBy { it.id }
            .take(maxItems)
    }

    private suspend fun fetchCustomEndpointItems(
        relativePath: String?,
        baseUrl: String?,
    ): List<MediaItem> {
        val cleanPath = relativePath?.trim()?.trimStart('/')?.takeIf { it.isNotEmpty() } ?: return emptyList()
        val parsedBase = baseUrl?.trimEnd('/')?.toHttpUrlOrNull() ?: return emptyList()
        val url = parsedBase.newBuilder().addPathSegments(cleanPath).build()
        return runCatching {
            val request = Request.Builder().url(url).get().build()
            authOkHttpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val raw = resp.body?.string().orEmpty()
                val dto = DatabaseJson.decodeOrNull<org.jellyfin.sdk.model.api.BaseItemDtoQueryResult>(raw)
                dto?.items.orEmpty().map { it.toMediaItem(baseUrl, imageBuilder) }
            }
        }.getOrDefault(emptyList())
    }

    private fun buildDemoHomeFeed(
        rows: List<HomeRowSpec>,
        removedNextUp: List<RemovedNextUpEntry>,
        maxItems: Int,
    ): HomeFeedState {
        val allItems = demoState.items.value
        val removedSeriesIds = removedNextUp.map { it.seriesId }.toSet()
        val heroItems = (allItems.filter { it.type == MediaType.MOVIE } + allItems.filter { it.type == MediaType.SERIES })
            .take(6)

        val rowData = rows.filter { it.enabled }.sortedBy { it.sortOrder }.mapNotNull { spec ->
            val items: List<MediaItem> = when (spec.type) {
                HomeRowType.CONTINUE_WATCHING -> allItems.filter { it.userData.hasResumePosition }
                HomeRowType.NEXT_UP -> allItems.filter {
                    it.type == MediaType.EPISODE && !it.userData.played && it.seriesId !in removedSeriesIds
                }

                HomeRowType.CONTINUE_WATCHING_COMBINED -> {
                    val resume = allItems.filter { it.userData.hasResumePosition }
                    val resumeIds = resume.map { it.id }.toSet()
                    val nextUp = allItems.filter {
                        it.type == MediaType.EPISODE &&
                            !it.userData.played &&
                            it.id !in resumeIds &&
                            it.seriesId !in removedSeriesIds
                    }
                    (resume + nextUp).sortedByDescending { it.userData.lastPlayedEpochMs ?: 0L }
                }

                HomeRowType.RECENTLY_ADDED, HomeRowType.RECENTLY_RELEASED -> {
                    when (spec.parentId) {
                        DemoCinemaCatalog.LIB_MOVIES_ID -> allItems.filter { it.type == MediaType.MOVIE }
                        DemoCinemaCatalog.LIB_SHOWS_ID -> allItems.filter { it.type == MediaType.SERIES }
                        else -> allItems.filter { it.type == MediaType.MOVIE || it.type == MediaType.SERIES }
                    }.sortedByDescending { it.dateAddedEpochMs ?: 0L }
                }

                HomeRowType.SUGGESTIONS -> allItems
                    .filter { (it.type == MediaType.MOVIE || it.type == MediaType.SERIES) && !it.userData.played }
                    .sortedByDescending { it.communityRating ?: 0f }

                HomeRowType.FAVORITES -> allItems.filter { it.userData.isFavorite }
                HomeRowType.BY_PARENT -> {
                    if (spec.parentId == DemoCinemaCatalog.LIB_COLLECTIONS_ID) {
                        allItems.filter { it.type == MediaType.BOX_SET }
                    } else if (spec.parentId == DemoCinemaCatalog.LIB_PLAYLISTS_ID) {
                        allItems.filter { it.type == MediaType.PLAYLIST }
                    } else {
                        allItems.filter { it.parentId == spec.parentId }
                    }
                }

                HomeRowType.TV_PROGRAMS, HomeRowType.TV_CHANNELS -> {
                    val (channels, _) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(System.currentTimeMillis())
                    channels.map { ch ->
                        MediaItem(
                            id = ch.id,
                            serverId = DemoCinemaCatalog.DEMO_SERVER_ID,
                            name = ch.currentProgram?.title ?: ch.name,
                            type = MediaType.LIVE_TV_CHANNEL,
                            overview = ch.currentProgram?.overview,
                            primaryImageUrl = ch.logoUrl,
                            backdropImageUrl = ch.logoUrl,
                            thumbImageUrl = ch.logoUrl,
                            channelNumber = ch.number,
                            channelName = ch.name,
                        )
                    }
                }

                HomeRowType.RECORDINGS -> demoState.recordings.value.map { rec ->
                    MediaItem(
                        id = rec.id,
                        name = rec.name,
                        type = MediaType.HOME_VIDEO,
                        overview = rec.overview,
                        primaryImageUrl = rec.imageUrl,
                        backdropImageUrl = rec.imageUrl,
                    )
                }

                HomeRowType.GENRES -> allItems.flatMap { it.genres }.distinct().mapIndexed { idx, genre ->
                    MediaItem(
                        id = "demo-genre-$idx",
                        name = genre,
                        type = MediaType.GENRE,
                        primaryImageUrl = allItems.firstOrNull { genre in it.genres }?.primaryImageUrl,
                    )
                }

                HomeRowType.STUDIOS -> allItems.flatMap { it.studios }.distinct().mapIndexed { idx, studio ->
                    MediaItem(
                        id = "demo-studio-$idx",
                        name = studio,
                        type = MediaType.STUDIO,
                        primaryImageUrl = allItems.firstOrNull { studio in it.studios }?.primaryImageUrl,
                    )
                }

                HomeRowType.GET_ITEMS, HomeRowType.CUSTOM_ENDPOINT -> allItems.filter { it.type == MediaType.MOVIE }
            }.take(maxItems)

            if (items.isEmpty()) null else HomeRowData(spec = spec, items = items, totalCount = items.size)
        }

        return HomeFeedState(
            heroItems = heroItems,
            rows = rowData,
            syncSource = HomeSyncSource.LOCAL,
            isRefreshing = false,
        )
    }

    private fun buildPresetRows(presetId: String, libraries: List<LibraryInfo>): List<HomeRowSpec> {
        var order = 0
        return when (presetId.lowercase()) {
            "minimal" -> buildList {
                add(
                    HomeRowSpec(
                        id = "row-continue-combined",
                        type = HomeRowType.CONTINUE_WATCHING_COMBINED,
                        title = "Continue Watching",
                        viewOptions = RowViewOptions(heightDp = 152, aspectRatio = ImageAspectRatio.WIDE_16_9),
                        sortOrder = order++,
                    ),
                )
                libraries.filter { it.collectionType in setOf("movies", "tvshows") }.forEach { lib ->
                    add(
                        HomeRowSpec(
                            id = "row-latest-${lib.id}",
                            type = HomeRowType.RECENTLY_ADDED,
                            title = "Latest ${lib.name}",
                            parentId = lib.id,
                            collectionType = lib.collectionType,
                            sortOrder = order++,
                        ),
                    )
                }
            }

            "split" -> buildList {
                add(
                    HomeRowSpec(
                        id = "row-continue",
                        type = HomeRowType.CONTINUE_WATCHING,
                        title = "Continue Watching",
                        viewOptions = RowViewOptions(heightDp = 152, aspectRatio = ImageAspectRatio.WIDE_16_9),
                        sortOrder = order++,
                    ),
                )
                add(
                    HomeRowSpec(
                        id = "row-nextup",
                        type = HomeRowType.NEXT_UP,
                        title = "Next Up",
                        viewOptions = RowViewOptions(heightDp = 152, aspectRatio = ImageAspectRatio.WIDE_16_9),
                        sortOrder = order++,
                    ),
                )
                libraries.forEach { lib ->
                    add(
                        HomeRowSpec(
                            id = "row-latest-${lib.id}",
                            type = HomeRowType.RECENTLY_ADDED,
                            title = "Recently Added ${lib.name}",
                            parentId = lib.id,
                            collectionType = lib.collectionType,
                            sortOrder = order++,
                        ),
                    )
                }
                add(HomeRowSpec(id = "row-suggestions", type = HomeRowType.SUGGESTIONS, title = "Picked For You", sortOrder = order++))
                add(HomeRowSpec(id = "row-favorites", type = HomeRowType.FAVORITES, title = "Favorites", sortOrder = order++))
            }

            else -> buildList {
                add(
                    HomeRowSpec(
                        id = "row-continue-combined",
                        type = HomeRowType.CONTINUE_WATCHING_COMBINED,
                        title = "Continue Watching & Next Up",
                        viewOptions = RowViewOptions(heightDp = 152, aspectRatio = ImageAspectRatio.WIDE_16_9),
                        sortOrder = order++,
                    ),
                )
                libraries.filterNot { it.collectionType == "livetv" }.forEach { lib ->
                    add(
                        HomeRowSpec(
                            id = "row-latest-${lib.id}",
                            type = HomeRowType.RECENTLY_ADDED,
                            title = "Recently Added ${lib.name}",
                            parentId = lib.id,
                            collectionType = lib.collectionType,
                            sortOrder = order++,
                        ),
                    )
                }
                add(HomeRowSpec(id = "row-suggestions", type = HomeRowType.SUGGESTIONS, title = "Picked For Tonight", sortOrder = order++))
                if (libraries.any { it.collectionType == "livetv" }) {
                    add(
                        HomeRowSpec(
                            id = "row-livetv-programs",
                            type = HomeRowType.TV_PROGRAMS,
                            title = "On Now — Live TV",
                            viewOptions = RowViewOptions(heightDp = 148, aspectRatio = ImageAspectRatio.WIDE_16_9),
                            sortOrder = order++,
                        ),
                    )
                }
                add(HomeRowSpec(id = "row-favorites", type = HomeRowType.FAVORITES, title = "Your Favorites", sortOrder = order++))
            }
        }
    }

    private fun mapWebSectionsToRows(sections: List<String>, libraries: List<LibraryInfo>): List<HomeRowSpec> {
        val result = mutableListOf<HomeRowSpec>()
        var order = 0
        sections.forEach { sec ->
            when (sec.lowercase()) {
                "resume" -> result += HomeRowSpec("web-resume", HomeRowType.CONTINUE_WATCHING, "Continue Watching", viewOptions = RowViewOptions(aspectRatio = ImageAspectRatio.WIDE_16_9), sortOrder = order++)
                "nextup" -> result += HomeRowSpec("web-nextup", HomeRowType.NEXT_UP, "Next Up", viewOptions = RowViewOptions(aspectRatio = ImageAspectRatio.WIDE_16_9), sortOrder = order++)
                "latestmedia" -> libraries.forEach { lib ->
                    result += HomeRowSpec("web-latest-${lib.id}", HomeRowType.RECENTLY_ADDED, "Latest ${lib.name}", parentId = lib.id, collectionType = lib.collectionType, sortOrder = order++)
                }
                "livetv" -> result += HomeRowSpec("web-livetv", HomeRowType.TV_PROGRAMS, "On Now — Live TV", viewOptions = RowViewOptions(aspectRatio = ImageAspectRatio.WIDE_16_9), sortOrder = order++)
                "activerecordings" -> result += HomeRowSpec("web-rec", HomeRowType.RECORDINGS, "Active Recordings", sortOrder = order++)
            }
        }
        return result
    }

    companion object {
        const val PRESET_DEFAULT = "default"
        const val BUCKET_HERO = "HOME_HERO"
        const val BUCKET_WATCH_NEXT = "WATCH_NEXT"

        val STANDARD_ITEM_FIELDS = listOf(
            ItemFields.OVERVIEW,
            ItemFields.GENRES,
            ItemFields.STUDIOS,
            ItemFields.MEDIA_SOURCES,
            ItemFields.DATE_CREATED,
            ItemFields.PRIMARY_IMAGE_ASPECT_RATIO,
            ItemFields.TAGLINES,
            ItemFields.TRICKPLAY,
        )

        val STANDARD_IMAGE_TYPES = listOf(
            org.jellyfin.sdk.model.api.ImageType.PRIMARY,
            org.jellyfin.sdk.model.api.ImageType.BACKDROP,
            org.jellyfin.sdk.model.api.ImageType.THUMB,
            org.jellyfin.sdk.model.api.ImageType.LOGO,
        )
    }
}
