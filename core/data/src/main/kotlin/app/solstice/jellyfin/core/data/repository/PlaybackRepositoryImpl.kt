package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.SolsticeDeviceProfileBuilder
import app.solstice.jellyfin.core.data.mapper.toDomainMediaSource
import app.solstice.jellyfin.core.data.mapper.toDomainSegment
import app.solstice.jellyfin.core.data.mapper.toDomainSubtitleSearch
import app.solstice.jellyfin.core.data.mapper.toMediaItem
import app.solstice.jellyfin.core.data.mapper.toSdkPlayMethod
import app.solstice.jellyfin.core.database.dao.PhotoFilterDao
import app.solstice.jellyfin.core.database.dao.StreamChoiceDao
import app.solstice.jellyfin.core.database.entity.StreamChoiceEntity
import app.solstice.jellyfin.core.database.entity.StreamChoiceScope
import app.solstice.jellyfin.core.database.toFilterConfig
import app.solstice.jellyfin.core.database.toPhotoFilterEntity
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.ExternalSubtitleTrack
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PlayMethod
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.StreamChoice
import app.solstice.jellyfin.core.model.SubtitleDeliveryMethod
import app.solstice.jellyfin.core.model.SubtitleSearchResult
import app.solstice.jellyfin.core.model.VideoFilterConfig
import app.solstice.jellyfin.core.model.repository.PlaybackRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.libraryApi
import org.jellyfin.sdk.api.client.extensions.mediaInfoApi
import org.jellyfin.sdk.api.client.extensions.mediaSegmentApi
import org.jellyfin.sdk.api.client.extensions.sessionApi
import org.jellyfin.sdk.api.client.extensions.showApi
import org.jellyfin.sdk.api.client.extensions.subtitleApi
import org.jellyfin.sdk.api.client.extensions.videoApi
import org.jellyfin.sdk.model.api.PlaybackInfoDto
import org.jellyfin.sdk.model.api.PlaybackOrder
import org.jellyfin.sdk.model.api.PlaybackProgressInfo
import org.jellyfin.sdk.model.api.PlaybackStartInfo
import org.jellyfin.sdk.model.api.PlaybackStopInfo
import org.jellyfin.sdk.model.api.RepeatMode
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaybackRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val streamChoiceDao: StreamChoiceDao,
    private val photoFilterDao: PhotoFilterDao,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val demoState: DemoCinemaState,
) : PlaybackRepository {

    override suspend fun resolveStream(
        itemId: String,
        mediaSourceId: String?,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
        maxBitrateBps: Long?,
        forceTranscode: Boolean,
        engineType: PlaybackEngineType?,
    ): AppResult<StreamChoice> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val demoItem = demoState.findItem(itemId)
                ?: DemoCinemaCatalog.movies.first()
            val saved = demoState.getTrackSelection(itemId)
            val chosenSource = demoItem.mediaSources.firstOrNull {
                it.id == (mediaSourceId ?: saved?.mediaSourceId)
            } ?: demoItem.mediaSources.firstOrNull()
                ?: DemoCinemaCatalog.movies.first().mediaSources.first()
            val resolvedAudio = audioStreamIndex ?: saved?.audioStreamIndex ?: chosenSource.defaultAudioStreamIndex
            val resolvedSub = subtitleStreamIndex ?: saved?.subtitleStreamIndex ?: chosenSource.defaultSubtitleStreamIndex
            val resolvedUrl = chosenSource.path.orEmpty().ifBlank {
                DemoCinemaCatalog.movies.first().mediaSources.first().path.orEmpty()
            }
            val resolvedMimeType = when {
                resolvedUrl.contains(".m3u8", ignoreCase = true) -> "application/x-mpegURL"
                resolvedUrl.contains(".mpd", ignoreCase = true) -> "application/dash+xml"
                else -> "video/mp4"
            }
            return@withContext AppResult.Success(
                StreamChoice(
                    itemId = itemId,
                    mediaSource = chosenSource,
                    streamUrl = resolvedUrl,
                    playMethod = if (forceTranscode) PlayMethod.TRANSCODE else PlayMethod.DIRECT_PLAY,
                    playSessionId = "demo-session-$itemId",
                    audioStreamIndex = resolvedAudio,
                    subtitleStreamIndex = resolvedSub,
                    mimeType = resolvedMimeType,
                ),
            )
        }

        runRepoCall("Failed to resolve playback stream") {
            val api = sessionContext.apiClient
            val baseUrl = sessionContext.activeBaseUrl?.trimEnd('/')
                ?: throw IllegalStateException("No active Jellyfin server URL")
            val accessToken = sessionContext.activeAccessToken
            val userUuid = sessionContext.activeUserUuidOrNull()
                ?: throw IllegalStateException("No active user")
            val itemUuid = sessionContext.parseUuidOrNull(itemId)
                ?: throw IllegalArgumentException("Invalid itemId: $itemId")
            val serverId = sessionContext.activeServerId()
            val userId = sessionContext.activeUserId()
            val prefs = preferencesDataSource.preferences.first()

            // Load item metadata to support Wholphin's 3-tier StreamChoice lookup (ITEM -> SEASON -> SERIES)
            val rawItem = api.libraryApi.getItem(userId = userUuid, itemId = itemUuid).content
            val targetIds = listOfNotNull(
                itemId,
                rawItem.seasonId?.toString(),
                rawItem.seriesId?.toString(),
            )
            val savedChoices = streamChoiceDao.getForTargets(serverId, userId, targetIds)
            val itemChoice = savedChoices.firstOrNull { it.scopeType == StreamChoiceScope.ITEM && it.targetId == itemId }
            val seasonChoice = savedChoices.firstOrNull { it.scopeType == StreamChoiceScope.SEASON }
            val seriesChoice = savedChoices.firstOrNull { it.scopeType == StreamChoiceScope.SERIES }

            val effectiveMediaSourceId = mediaSourceId ?: itemChoice?.mediaSourceId
            val effectiveAudioHint = audioStreamIndex ?: itemChoice?.audioStreamIndex
            val effectiveSubHint = subtitleStreamIndex ?: itemChoice?.subtitleStreamIndex

            val deviceProfile = SolsticeDeviceProfileBuilder.build(
                preferences = prefs,
                serverVersion = sessionContext.activeServerVersion,
                maxBitrateOverrideBps = maxBitrateBps,
            )

            val effectiveBitrate = (maxBitrateBps ?: prefs.playback.maxBitrateBps)
                .coerceIn(500_000L, Int.MAX_VALUE.toLong())
                .toInt()

            val playbackInfo = api.mediaInfoApi.getPostedPlaybackInfo(
                itemId = itemUuid,
                data = PlaybackInfoDto(
                    userId = userUuid,
                    maxStreamingBitrate = effectiveBitrate,
                    audioStreamIndex = effectiveAudioHint,
                    subtitleStreamIndex = effectiveSubHint,
                    mediaSourceId = effectiveMediaSourceId,
                    deviceProfile = deviceProfile,
                    enableDirectPlay = !forceTranscode,
                    enableDirectStream = !forceTranscode,
                    enableTranscoding = true,
                    autoOpenLiveStream = true,
                ),
            ).content

            val mappedSources = playbackInfo.mediaSources.map { it.toDomainMediaSource(baseUrl) }
            // Wholphin default: pick requested mediaSourceId OR highest-resolution source
            val chosenSource = mappedSources.firstOrNull { it.id == effectiveMediaSourceId }
                ?: mappedSources.maxByOrNull { (it.videoStream?.height ?: 0) * (it.videoStream?.width ?: 0) }
                ?: throw IllegalStateException("Server returned no playable MediaSources for $itemId")

            // 3-Tier fuzzy match if no explicit item index was provided (Edge Case #12)
            val resolvedAudioIndex = effectiveAudioHint
                ?: matchAudioStream(chosenSource, seasonChoice ?: seriesChoice)
                ?: chosenSource.defaultAudioStreamIndex
            val resolvedSubIndex = effectiveSubHint
                ?: matchSubtitleStream(chosenSource, seasonChoice ?: seriesChoice)
                ?: chosenSource.defaultSubtitleStreamIndex

            val playMethod = when {
                forceTranscode -> PlayMethod.TRANSCODE
                chosenSource.supportsDirectPlay -> PlayMethod.DIRECT_PLAY
                chosenSource.supportsDirectStream -> PlayMethod.DIRECT_STREAM
                else -> PlayMethod.TRANSCODE
            }

            val tokenQuery = accessToken?.takeIf { it.isNotBlank() }?.let { "&api_key=$it" }.orEmpty()
            val streamUrl = when {
                playMethod == PlayMethod.DIRECT_PLAY -> {
                    val container = chosenSource.container?.takeIf { it.isNotBlank() } ?: "mkv"
                    "$baseUrl/Videos/$itemId/stream.$container?static=true&mediaSourceId=${chosenSource.id}$tokenQuery"
                }

                !chosenSource.transcodingUrl.isNullOrBlank() -> {
                    val raw = chosenSource.transcodingUrl!!
                    if (raw.contains("api_key=", ignoreCase = true) || tokenQuery.isEmpty()) raw
                    else if (raw.contains("?")) "$raw$tokenQuery" else "$raw?${tokenQuery.trimStart('&')}"
                }

                else -> {
                    "$baseUrl/Videos/$itemId/master.m3u8?mediaSourceId=${chosenSource.id}&playSessionId=${playbackInfo.playSessionId.orEmpty()}$tokenQuery"
                }
            }

            val externalSubtitles = chosenSource.subtitleStreams
                .filter { it.deliveryMethod == SubtitleDeliveryMethod.EXTERNAL && !it.deliveryUrl.isNullOrBlank() }
                .map { stream ->
                    ExternalSubtitleTrack(
                        streamIndex = stream.index,
                        url = stream.deliveryUrl!!,
                        mimeType = subtitleMimeType(stream.codec),
                        language = stream.language,
                        label = stream.displayTitle ?: stream.title ?: stream.language,
                        isDefault = stream.isDefault,
                        isForced = stream.isForced,
                    )
                }

            val transcodeReasons = buildList {
                if (playMethod == PlayMethod.TRANSCODE) {
                    val url = chosenSource.transcodingUrl.orEmpty()
                    Regex("""TranscodeReasons=([^&]+)""").find(url)?.groupValues?.getOrNull(1)
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.let(::addAll)
                }
            }

            StreamChoice(
                itemId = itemId,
                mediaSource = chosenSource,
                streamUrl = streamUrl,
                playMethod = playMethod,
                playSessionId = playbackInfo.playSessionId,
                liveStreamId = chosenSource.liveStreamId,
                audioStreamIndex = resolvedAudioIndex,
                subtitleStreamIndex = resolvedSubIndex,
                externalSubtitles = externalSubtitles,
                transcodeReasons = transcodeReasons,
                mimeType = if (streamUrl.contains(".m3u8", ignoreCase = true)) "application/x-mpegURL" else null,
            )
        }
    }

    override suspend fun getAdditionalParts(itemId: String): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) return@withContext AppResult.Success(emptyList())
        runRepoCall("Failed to load additional parts") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: return@runRepoCall emptyList()
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall emptyList()
            sessionContext.apiClient.videoApi.getAdditionalPart(itemId = itemUuid, userId = userUuid)
                .content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getCinemaIntros(itemId: String): AppResult<List<MediaItem>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) return@withContext AppResult.Success(emptyList())
        runRepoCall("Failed to load Cinema Mode intros") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: return@runRepoCall emptyList()
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall emptyList()
            sessionContext.apiClient.libraryApi.getIntros(userId = userUuid, itemId = itemUuid)
                .content.items.map { it.toMediaItem(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getMediaSegments(itemId: String): AppResult<List<MediaSegment>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(DemoCinemaCatalog.mediaSegmentsFor(itemId))
        }
        runRepoCall("Failed to load MediaSegments") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall emptyList()
            sessionContext.apiClient.mediaSegmentApi.getItemSegments(itemId = itemUuid)
                .content.items.map { it.toDomainSegment() }
        }
    }

    override suspend fun getNextEpisode(currentEpisodeId: String): AppResult<MediaItem?> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val current = demoState.findItem(currentEpisodeId)
            if (current?.type == MediaType.EPISODE && current.seriesId != null) {
                val seriesEps = demoState.items.value
                    .filter { it.type == MediaType.EPISODE && it.seriesId == current.seriesId }
                    .sortedWith(compareBy({ it.seasonNumber ?: 0 }, { it.episodeNumber ?: 0 }))
                val idx = seriesEps.indexOfFirst { it.id == currentEpisodeId }
                return@withContext AppResult.Success(seriesEps.getOrNull(idx + 1))
            }
            return@withContext AppResult.Success(null)
        }

        runRepoCall("Failed to resolve next episode") {
            val api = sessionContext.apiClient
            val userUuid = sessionContext.activeUserUuidOrNull() ?: return@runRepoCall null
            val currentUuid = sessionContext.parseUuidOrNull(currentEpisodeId) ?: return@runRepoCall null
            val current = api.libraryApi.getItem(userId = userUuid, itemId = currentUuid).content
            val seriesUuid = current.seriesId ?: return@runRepoCall null

            val episodes = api.showApi.getEpisodes(
                seriesId = seriesUuid,
                userId = userUuid,
                startItemId = currentUuid,
                limit = 2,
                fields = HomeRepositoryImpl.STANDARD_ITEM_FIELDS,
            ).content.items
            episodes.firstOrNull { it.id != currentUuid }
                ?.toMediaItem(sessionContext.activeBaseUrl, imageBuilder)
        }
    }

    override suspend fun getTrickplaySheetUrl(
        itemId: String,
        width: Int,
        sheetIndex: Int,
        mediaSourceId: String?,
    ): String? {
        if (sessionContext.isDemoMode()) return null
        return imageBuilder.trickplayTileUrl(
            itemId = itemId,
            width = width,
            sheetIndex = sheetIndex,
            mediaSourceId = mediaSourceId,
            baseUrl = sessionContext.activeBaseUrl,
        )
    }

    override suspend fun searchRemoteSubtitles(
        itemId: String,
        languageCode: String,
    ): AppResult<List<SubtitleSearchResult>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(
                listOf(
                    SubtitleSearchResult(
                        id = "demo-sub-1",
                        name = "English (Official Hash Match)",
                        language = languageCode,
                        format = "srt",
                        communityRating = 9.8f,
                        downloadCount = 42_150,
                        isHashMatch = true,
                        providerName = "OpenSubtitles",
                    ),
                    SubtitleSearchResult(
                        id = "demo-sub-2",
                        name = "English SDH (Hearing Impaired)",
                        language = languageCode,
                        format = "srt",
                        communityRating = 9.1f,
                        downloadCount = 12_890,
                        isHearingImpaired = true,
                        providerName = "OpenSubtitles",
                    ),
                ),
            )
        }

        runRepoCall("Failed to search remote subtitles") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId)
                ?: throw IllegalArgumentException("Invalid itemId")
            sessionContext.apiClient.subtitleApi.searchRemoteSubtitles(
                itemId = itemUuid,
                language = languageCode,
            ).content
                // Wholphin priority: Hash Match -> Community Rating -> Download Count
                .sortedWith(
                    compareByDescending<org.jellyfin.sdk.model.api.RemoteSubtitleInfo> { it.isHashMatch == true }
                        .thenByDescending { it.communityRating ?: 0f }
                        .thenByDescending { it.downloadCount ?: 0 },
                )
                .map { it.toDomainSubtitleSearch() }
        }
    }

    /**
     * Edge Case #6: Downloads remote subtitle, polls `getItem` up to 4×1.5s until the server
     * indexes the new stream, and shifts persisted `audioStreamIndex` by +1 if the server inserts
     * the new subtitle before the currently selected audio stream!
     */
    override suspend fun downloadRemoteSubtitle(itemId: String, subtitleId: String): AppResult<MediaItem> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val item = demoState.findItem(itemId) ?: DemoCinemaCatalog.movies.first()
                return@withContext AppResult.Success(item)
            }

            runRepoCall("Failed to download remote subtitle") {
                val api = sessionContext.apiClient
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: throw IllegalArgumentException("Invalid itemId")
                val serverId = sessionContext.activeServerId()
                val userId = sessionContext.activeUserId()

                val beforeItem = api.libraryApi.getItem(userId = userUuid, itemId = itemUuid).content
                    .toMediaItem(sessionContext.activeBaseUrl, imageBuilder)
                val beforeSubtitleIndices = beforeItem.mediaSources.firstOrNull()?.subtitleStreams
                    ?.map { it.index }?.toSet().orEmpty()
                val beforeCount = beforeSubtitleIndices.size

                api.subtitleApi.downloadRemoteSubtitles(itemId = itemUuid, subtitleId = subtitleId)

                var latest = beforeItem
                repeat(4) {
                    delay(1_500L)
                    val refreshed = api.libraryApi.getItem(userId = userUuid, itemId = itemUuid).content
                        .toMediaItem(sessionContext.activeBaseUrl, imageBuilder)
                    latest = refreshed
                    val afterStreams = refreshed.mediaSources.firstOrNull()?.subtitleStreams.orEmpty()
                    if (afterStreams.size > beforeCount) {
                        val newlyAdded = afterStreams.firstOrNull { it.index !in beforeSubtitleIndices }
                        if (newlyAdded != null) {
                            val saved = streamChoiceDao.get(serverId, userId, StreamChoiceScope.ITEM, itemId)
                            val shiftedAudio = saved?.audioStreamIndex?.let { audioIdx ->
                                if (newlyAdded.index <= audioIdx) audioIdx + 1 else audioIdx
                            }
                            streamChoiceDao.upsert(
                                (saved ?: StreamChoiceEntity(serverId, userId, StreamChoiceScope.ITEM, itemId)).copy(
                                    audioStreamIndex = shiftedAudio ?: saved?.audioStreamIndex,
                                    subtitleStreamIndex = newlyAdded.index,
                                    subtitlesEnabled = true,
                                    updatedAtEpochMs = System.currentTimeMillis(),
                                ),
                            )
                        }
                        return@runRepoCall refreshed
                    }
                }
                latest
            }
        }

    override suspend fun getSubtitleDelayMs(itemId: String, subtitleStreamIndex: Int): Long {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        val targetKey = "$itemId:sub:$subtitleStreamIndex"
        return streamChoiceDao.get(serverId, userId, StreamChoiceScope.ITEM, targetKey)?.subtitleDelayMs
            ?: streamChoiceDao.get(serverId, userId, StreamChoiceScope.ITEM, itemId)?.subtitleDelayMs
            ?: 0L
    }

    override suspend fun saveSubtitleDelayMs(itemId: String, subtitleStreamIndex: Int, delayMs: Long) {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        val targetKey = "$itemId:sub:$subtitleStreamIndex"
        val existing = streamChoiceDao.get(serverId, userId, StreamChoiceScope.ITEM, targetKey)
        streamChoiceDao.upsert(
            (existing ?: StreamChoiceEntity(serverId, userId, StreamChoiceScope.ITEM, targetKey)).copy(
                subtitleStreamIndex = subtitleStreamIndex,
                subtitleDelayMs = delayMs,
                updatedAtEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun getVideoFilter(itemId: String, parentId: String?): VideoFilterConfig {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        return photoFilterDao.getFilter(serverId, userId, itemId, isAlbumDefault = false)?.toFilterConfig()
            ?: parentId?.let {
                photoFilterDao.getFilter(serverId, userId, it, isAlbumDefault = true)?.toFilterConfig()
            }
            ?: VideoFilterConfig()
    }

    override suspend fun saveVideoFilter(
        itemId: String,
        filter: VideoFilterConfig,
        applyToParent: Boolean,
    ) {
        val serverId = sessionContext.activeServerId()
        val userId = sessionContext.activeUserId()
        photoFilterDao.upsert(
            filter.toPhotoFilterEntity(
                serverId = serverId,
                userId = userId,
                targetId = itemId,
                isAlbumDefault = applyToParent,
            ),
        )
    }

    override suspend fun reportPlaybackStart(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
        playMethod: PlayMethod,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.updatePlaybackPosition(itemId, positionMs)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to report playback start") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall
            sessionContext.apiClient.sessionApi.reportPlaybackStart(
                PlaybackStartInfo(
                    canSeek = true,
                    itemId = itemUuid,
                    mediaSourceId = mediaSourceId,
                    playSessionId = playSessionId,
                    liveStreamId = liveStreamId,
                    positionTicks = positionMs.coerceAtLeast(0L) * 10_000L,
                    isPaused = false,
                    isMuted = false,
                    playMethod = playMethod.toSdkPlayMethod(),
                    repeatMode = RepeatMode.REPEAT_NONE,
                    playbackOrder = PlaybackOrder.DEFAULT,
                    audioStreamIndex = audioStreamIndex,
                    subtitleStreamIndex = subtitleStreamIndex,
                ),
            )
        }
    }

    override suspend fun reportPlaybackProgress(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
        isPaused: Boolean,
        playMethod: PlayMethod,
        audioStreamIndex: Int?,
        subtitleStreamIndex: Int?,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.updatePlaybackPosition(itemId, positionMs)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to report playback progress") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall
            sessionContext.apiClient.sessionApi.reportPlaybackProgress(
                PlaybackProgressInfo(
                    canSeek = true,
                    itemId = itemUuid,
                    mediaSourceId = mediaSourceId,
                    playSessionId = playSessionId,
                    liveStreamId = liveStreamId,
                    positionTicks = positionMs.coerceAtLeast(0L) * 10_000L,
                    isPaused = isPaused,
                    isMuted = false,
                    playMethod = playMethod.toSdkPlayMethod(),
                    repeatMode = RepeatMode.REPEAT_NONE,
                    playbackOrder = PlaybackOrder.DEFAULT,
                    audioStreamIndex = audioStreamIndex,
                    subtitleStreamIndex = subtitleStreamIndex,
                ),
            )
        }
    }

    override suspend fun reportPlaybackStopped(
        itemId: String,
        mediaSourceId: String?,
        playSessionId: String?,
        liveStreamId: String?,
        positionMs: Long,
    ): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.updatePlaybackPosition(itemId, positionMs)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to report playback stop") {
            val itemUuid = sessionContext.parseUuidOrNull(itemId) ?: return@runRepoCall
            sessionContext.apiClient.sessionApi.reportPlaybackStopped(
                PlaybackStopInfo(
                    itemId = itemUuid,
                    mediaSourceId = mediaSourceId,
                    playSessionId = playSessionId,
                    liveStreamId = liveStreamId,
                    positionTicks = positionMs.coerceAtLeast(0L) * 10_000L,
                    failed = false,
                ),
            )
        }
    }

    // --- 3-Tier Fuzzy Track Matching (Wholphin StreamChoiceService parity) ---

    private fun matchAudioStream(source: MediaSourceInfo, rule: StreamChoiceEntity?): Int? {
        if (rule == null) return null
        val streams = source.audioStreams
        if (streams.isEmpty()) return null
        return streams.maxByOrNull { stream ->
            var score = 0
            if (!rule.audioLanguage.isNullOrBlank() && stream.language.equals(rule.audioLanguage, ignoreCase = true)) score += 100
            if (rule.audioChannels != null && stream.channels == rule.audioChannels) score += 20
            if (!rule.audioTitle.isNullOrBlank() && stream.displayTitle.equals(rule.audioTitle, ignoreCase = true)) score += 30
            if (stream.isDefault) score += 5
            score
        }?.takeIf { stream ->
            rule.audioLanguage.isNullOrBlank() || stream.language.equals(rule.audioLanguage, ignoreCase = true)
        }?.index
    }

    private fun matchSubtitleStream(source: MediaSourceInfo, rule: StreamChoiceEntity?): Int? {
        if (rule == null) return null
        if (!rule.subtitlesEnabled) return -1
        val streams = source.subtitleStreams
        if (streams.isEmpty()) return null
        return streams.maxByOrNull { stream ->
            var score = 0
            if (!rule.subtitleLanguage.isNullOrBlank() && stream.language.equals(rule.subtitleLanguage, ignoreCase = true)) score += 100
            if (stream.isForced == rule.subtitleForced) score += 25
            if (stream.isHearingImpaired == rule.subtitleSdh) score += 20
            if (stream.isExternal == rule.subtitleExternal) score += 10
            if (isSignsAndSongs(stream) == rule.subtitleSignsSongs) score += 35
            if (!rule.subtitleTitle.isNullOrBlank() && stream.displayTitle.equals(rule.subtitleTitle, ignoreCase = true)) score += 30
            score
        }?.takeIf { stream ->
            rule.subtitleLanguage.isNullOrBlank() || stream.language.equals(rule.subtitleLanguage, ignoreCase = true)
        }?.index
    }

    private fun isSignsAndSongs(stream: MediaStreamInfo): Boolean {
        val text = "${stream.title.orEmpty()} ${stream.displayTitle.orEmpty()}".lowercase()
        return text.contains("sign") || text.contains("song")
    }

    private fun subtitleMimeType(codec: String?): String =
        when (codec?.lowercase()) {
            "vtt", "webvtt" -> "text/vtt"
            "ass", "ssa" -> "text/x-ssa"
            "ttml" -> "application/ttml+xml"
            else -> "application/x-subrip"
        }
}
