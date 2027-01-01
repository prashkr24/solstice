package app.solstice.jellyfin.core.data.repository

import app.solstice.jellyfin.core.data.demo.DemoCinemaCatalog
import app.solstice.jellyfin.core.data.demo.DemoCinemaState
import app.solstice.jellyfin.core.data.mapper.toDomainSeriesTimer
import app.solstice.jellyfin.core.data.mapper.toDomainTimer
import app.solstice.jellyfin.core.data.mapper.toLibraryInfo
import app.solstice.jellyfin.core.data.mapper.toRecordingItem
import app.solstice.jellyfin.core.data.mapper.toTvChannel
import app.solstice.jellyfin.core.data.mapper.toTvProgram
import app.solstice.jellyfin.core.datastore.SolsticePreferencesDataSource
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.EpgGridData
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.repository.LiveTvRepository
import app.solstice.jellyfin.core.network.image.JellyfinImageUrlBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.api.client.extensions.liveTvApi
import org.jellyfin.sdk.api.client.extensions.userDataApi
import org.jellyfin.sdk.model.api.GetProgramsDto
import org.jellyfin.sdk.model.api.TimerInfoDto
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LiveTvRepositoryImpl @Inject constructor(
    private val sessionContext: SessionContext,
    private val preferencesDataSource: SolsticePreferencesDataSource,
    private val imageBuilder: JellyfinImageUrlBuilder,
    private val demoState: DemoCinemaState,
) : LiveTvRepository {

    override suspend fun getOnNowPrograms(): AppResult<List<TvProgram>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val (channels, _) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(System.currentTimeMillis())
            return@withContext AppResult.Success(channels.mapNotNull { it.currentProgram })
        }

        runRepoCall("Failed to load On Now programs") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            sessionContext.apiClient.liveTvApi.getRecommendedPrograms(
                userId = userUuid,
                isAiring = true,
                limit = 40,
            ).content.items.map { it.toTvProgram(sessionContext.activeBaseUrl, imageBuilder) }
        }
    }

    override suspend fun getChannels(startIndex: Int, limit: Int): AppResult<PagedResult<TvChannel>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val (rawChannels, _) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(System.currentTimeMillis())
                val favIds = demoState.favoriteChannelIds.value
                val prefs = preferencesDataSource.preferences.first().liveTv
                val channels = rawChannels.map { it.copy(isFavorite = it.id in favIds) }
                    .let { list ->
                        if (prefs.favoriteChannelsFirst) list.sortedByDescending { it.isFavorite } else list
                    }
                val page = channels.drop(startIndex.coerceAtLeast(0)).take(limit.coerceAtLeast(1))
                return@withContext AppResult.Success(PagedResult(page, channels.size, startIndex))
            }

            runRepoCall("Failed to load Live TV channels") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val prefs = preferencesDataSource.preferences.first().liveTv
                val result = sessionContext.apiClient.liveTvApi.getLiveTvChannels(
                    userId = userUuid,
                    startIndex = startIndex,
                    limit = limit,
                    addCurrentProgram = true,
                    enableFavoriteSorting = prefs.favoriteChannelsFirst,
                    enableUserData = true,
                ).content
                val mapped = result.items.map { it.toTvChannel(sessionContext.activeBaseUrl, imageBuilder) }
                PagedResult(mapped, result.totalRecordCount, result.startIndex)
            }
        }

    override suspend fun getEpgGrid(
        windowStartEpochMs: Long,
        windowEndEpochMs: Long,
        startChannelIndex: Int,
        channelLimit: Int,
    ): AppResult<EpgGridData> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            val now = System.currentTimeMillis()
            val (rawChannels, rawPrograms) = DemoCinemaCatalog.buildLiveTvChannelsAndPrograms(now)
            val favIds = demoState.favoriteChannelIds.value
            val timersByProgram = demoState.timers.value.associateBy { it.programId }
            val prefs = preferencesDataSource.preferences.first().liveTv
            val channels = rawChannels.map { it.copy(isFavorite = it.id in favIds) }
                .let { list ->
                    if (prefs.favoriteChannelsFirst) list.sortedByDescending { it.isFavorite } else list
                }
                .drop(startChannelIndex.coerceAtLeast(0))
                .take(channelLimit.coerceAtLeast(1))

            val filled = channels.associate { ch ->
                val progs = rawPrograms[ch.id].orEmpty()
                    .filter { it.endEpochMs > windowStartEpochMs && it.startEpochMs < windowEndEpochMs }
                    .map { p ->
                        val timer = timersByProgram[p.id]
                        if (timer != null) p.copy(timerId = timer.id) else p
                    }
                ch.id to fillProgramGaps(ch, progs, windowStartEpochMs, windowEndEpochMs)
            }
            return@withContext AppResult.Success(
                EpgGridData(
                    channels = channels,
                    programsByChannelId = filled,
                    windowStartEpochMs = windowStartEpochMs,
                    windowEndEpochMs = windowEndEpochMs,
                    totalChannelCount = rawChannels.size,
                ),
            )
        }

        runRepoCall("Failed to load EPG guide") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            val prefs = preferencesDataSource.preferences.first().liveTv
            val baseUrl = sessionContext.activeBaseUrl
            val api = sessionContext.apiClient

            val channelsRes = api.liveTvApi.getLiveTvChannels(
                userId = userUuid,
                startIndex = startChannelIndex,
                limit = channelLimit,
                addCurrentProgram = true,
                enableFavoriteSorting = prefs.favoriteChannelsFirst,
                enableUserData = true,
            ).content
            val channels = channelsRes.items.map { it.toTvChannel(baseUrl, imageBuilder) }
            val channelUuids = channels.mapNotNull { sessionContext.parseUuidOrNull(it.id) }

            val programs = if (channelUuids.isNotEmpty()) {
                val minEnd = Instant.ofEpochMilli(windowStartEpochMs).atOffset(ZoneOffset.UTC).toLocalDateTime()
                val maxStart = Instant.ofEpochMilli(windowEndEpochMs).atOffset(ZoneOffset.UTC).toLocalDateTime()
                api.liveTvApi.getPrograms(
                    GetProgramsDto(
                        channelIds = channelUuids,
                        userId = userUuid,
                        minEndDate = minEnd,
                        maxStartDate = maxStart,
                        enableImageTypes = HomeRepositoryImpl.STANDARD_IMAGE_TYPES,
                    ),
                ).content.items.map { it.toTvProgram(baseUrl, imageBuilder) }
            } else {
                emptyList()
            }

            val grouped = programs.groupBy { it.channelId }
            val gapFilled = channels.associate { channel ->
                channel.id to fillProgramGaps(
                    channel = channel,
                    programs = grouped[channel.id].orEmpty(),
                    windowStartMs = windowStartEpochMs,
                    windowEndMs = windowEndEpochMs,
                )
            }

            EpgGridData(
                channels = channels,
                programsByChannelId = gapFilled,
                windowStartEpochMs = windowStartEpochMs,
                windowEndEpochMs = windowEndEpochMs,
                totalChannelCount = channelsRes.totalRecordCount,
            )
        }
    }

    override suspend fun toggleFavoriteChannel(channelId: String, isFavorite: Boolean): AppResult<Unit> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                demoState.toggleFavoriteChannel(channelId, isFavorite)
                return@withContext AppResult.Success(Unit)
            }
            runRepoCall("Failed to update favorite channel") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                val chUuid = sessionContext.parseUuidOrNull(channelId) ?: throw IllegalArgumentException("Invalid channelId")
                if (isFavorite) {
                    sessionContext.apiClient.userDataApi.markFavoriteItem(userId = userUuid, itemId = chUuid)
                } else {
                    sessionContext.apiClient.userDataApi.unmarkFavoriteItem(userId = userUuid, itemId = chUuid)
                }
                Unit
            }
        }

    override suspend fun getScheduledTimers(): AppResult<List<RecordingTimer>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) return@withContext AppResult.Success(demoState.timers.value)
        runRepoCall("Failed to load scheduled timers") {
            sessionContext.apiClient.liveTvApi.getTimers().content.items.map { it.toDomainTimer() }
        }
    }

    override suspend fun getSeriesTimers(): AppResult<List<SeriesTimer>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) return@withContext AppResult.Success(demoState.seriesTimers.value)
        runRepoCall("Failed to load series timers") {
            sessionContext.apiClient.liveTvApi.getSeriesTimers().content.items.map { it.toDomainSeriesTimer() }
        }
    }

    override suspend fun scheduleProgramRecording(programId: String): AppResult<RecordingTimer> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val now = System.currentTimeMillis()
                val timer = RecordingTimer(
                    id = "demo-timer-${UUID.randomUUID().toString().take(8)}",
                    programId = programId,
                    channelId = "ch-101",
                    channelName = "Solstice Cinema 4K",
                    name = "Scheduled Recording",
                    startEpochMs = now,
                    endEpochMs = now + 3_600_000L,
                )
                demoState.addTimer(timer)
                return@withContext AppResult.Success(timer)
            }

            runRepoCall("Failed to schedule recording") {
                val api = sessionContext.apiClient.liveTvApi
                val defaultTimer = api.getDefaultTimer(programId = programId).content
                val payload = TimerInfoDto(
                    id = defaultTimer.id,
                    type = defaultTimer.type,
                    serverId = defaultTimer.serverId,
                    externalId = defaultTimer.externalId,
                    channelId = defaultTimer.channelId,
                    externalChannelId = defaultTimer.externalChannelId,
                    channelName = defaultTimer.channelName,
                    programId = defaultTimer.programId,
                    externalProgramId = defaultTimer.externalProgramId,
                    name = defaultTimer.name,
                    overview = defaultTimer.overview,
                    startDate = defaultTimer.startDate,
                    endDate = defaultTimer.endDate,
                    serviceName = defaultTimer.serviceName,
                    priority = defaultTimer.priority,
                    prePaddingSeconds = defaultTimer.prePaddingSeconds,
                    postPaddingSeconds = defaultTimer.postPaddingSeconds,
                    isPrePaddingRequired = defaultTimer.isPrePaddingRequired,
                    isPostPaddingRequired = defaultTimer.isPostPaddingRequired,
                    keepUntil = defaultTimer.keepUntil,
                )
                api.createTimer(data = payload)
                payload.toDomainTimer()
            }
        }

    override suspend fun scheduleSeriesRecording(programId: String): AppResult<SeriesTimer> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) {
                val st = SeriesTimer(
                    id = "demo-stimer-${UUID.randomUUID().toString().take(8)}",
                    name = "Series Recording",
                    channelId = "ch-105",
                    channelName = "Prestige Drama",
                )
                demoState.addSeriesTimer(st)
                return@withContext AppResult.Success(st)
            }

            runRepoCall("Failed to schedule series recording") {
                val api = sessionContext.apiClient.liveTvApi
                val defaultTimer = api.getDefaultTimer(programId = programId).content
                api.createSeriesTimer(data = defaultTimer)
                defaultTimer.toDomainSeriesTimer()
            }
        }

    override suspend fun cancelTimer(timerId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.cancelTimer(timerId)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to cancel timer") {
            sessionContext.apiClient.liveTvApi.cancelTimer(timerId = timerId)
            Unit
        }
    }

    override suspend fun cancelSeriesTimer(seriesTimerId: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            demoState.cancelSeriesTimer(seriesTimerId)
            return@withContext AppResult.Success(Unit)
        }
        runRepoCall("Failed to cancel series timer") {
            sessionContext.apiClient.liveTvApi.cancelSeriesTimer(timerId = seriesTimerId)
            Unit
        }
    }

    override suspend fun getRecordings(folderId: String?): AppResult<List<RecordingItem>> =
        withContext(Dispatchers.IO) {
            if (sessionContext.isDemoMode()) return@withContext AppResult.Success(demoState.recordings.value)
            runRepoCall("Failed to load DVR recordings") {
                val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
                sessionContext.apiClient.liveTvApi.getRecordings(
                    userId = userUuid,
                ).content.items.map { it.toRecordingItem(sessionContext.activeBaseUrl, imageBuilder) }
            }
        }

    override suspend fun getRecordingFolders(): AppResult<List<LibraryInfo>> = withContext(Dispatchers.IO) {
        if (sessionContext.isDemoMode()) {
            return@withContext AppResult.Success(
                listOf(LibraryInfo("demo-rec-folder", "DVR Recordings", "livetv", isRecordingFolder = true)),
            )
        }
        runRepoCall("Failed to load recording folders") {
            val userUuid = sessionContext.activeUserUuidOrNull() ?: throw IllegalStateException("No active user")
            sessionContext.apiClient.liveTvApi.getRecordingFolders(userId = userUuid)
                .content.items.mapIndexed { idx, dto ->
                    dto.toLibraryInfo(
                        baseUrl = sessionContext.activeBaseUrl,
                        imageBuilder = imageBuilder,
                        sortOrder = idx,
                        isRecordingFolder = true,
                    )
                }
        }
    }

    /**
     * Fills empty EPG timeline gaps with aligned `"No Program Info"` placeholder slots
     * (Wholphin Domain 7 parity) so the 2D EPG grid never collapses or misaligns.
     */
    internal fun fillProgramGaps(
        channel: TvChannel,
        programs: List<TvProgram>,
        windowStartMs: Long,
        windowEndMs: Long,
    ): List<TvProgram> {
        if (windowEndMs <= windowStartMs) return programs
        val sorted = programs
            .filter { it.endEpochMs > windowStartMs && it.startEpochMs < windowEndMs }
            .sortedBy { it.startEpochMs }
        val result = mutableListOf<TvProgram>()
        var cursor = windowStartMs
        var gapIndex = 0
        for (prog in sorted) {
            if (prog.startEpochMs > cursor + MIN_GAP_MS) {
                result += placeholderSlot(channel, cursor, prog.startEpochMs, gapIndex++)
            }
            result += prog
            cursor = maxOf(cursor, prog.endEpochMs)
        }
        if (cursor + MIN_GAP_MS < windowEndMs) {
            result += placeholderSlot(channel, cursor, windowEndMs, gapIndex)
        }
        return result
    }

    private fun placeholderSlot(
        channel: TvChannel,
        startMs: Long,
        endMs: Long,
        idx: Int,
    ): TvProgram = TvProgram(
        id = "gap-${channel.id}-$idx-$startMs",
        channelId = channel.id,
        channelNumber = channel.number,
        channelName = channel.name,
        title = "No Program Info",
        startEpochMs = startMs,
        endEpochMs = endMs,
        primaryCategory = ProgramCategory.OTHER,
        categories = listOf(ProgramCategory.OTHER),
        isPlaceholderGap = true,
    )

    companion object {
        private const val MIN_GAP_MS = 60_000L
    }
}
