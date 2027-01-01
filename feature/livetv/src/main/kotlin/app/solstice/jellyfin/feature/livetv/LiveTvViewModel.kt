package app.solstice.jellyfin.feature.livetv

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.EpgPreferences
import app.solstice.jellyfin.core.model.LiveTvTab
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.repository.LiveTvRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class LiveTvViewModel @Inject constructor(
    private val liveTvRepository: LiveTvRepository,
    private val settingsRepository: SettingsRepository,
    private val mediaDetailsRepository: MediaDetailsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LiveTvUiState())
    val uiState: StateFlow<LiveTvUiState> = _uiState.asStateFlow()

    private var initialized = false

    init {
        observePreferences()
        loadInitialData()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        epgPreferences = prefs.liveTv,
                        enableMediaManagement = prefs.appearance.enableMediaManagement,
                    )
                }
            }
        }
    }

    fun setInitialTabIfNeeded(tab: LiveTvTab) {
        if (!initialized) {
            initialized = true
            _uiState.update { it.copy(activeTab = tab) }
        }
    }

    fun selectTab(tab: LiveTvTab) {
        initialized = true
        _uiState.update { it.copy(activeTab = tab) }
        when (tab) {
            LiveTvTab.RECORDINGS -> refreshRecordings(_uiState.value.selectedRecordingFolderId)
            LiveTvTab.DVR_SCHEDULE -> refreshTimers()
            LiveTvTab.ON_NOW -> refreshOnNow()
            LiveTvTab.GUIDE, LiveTvTab.CHANNELS -> {
                if (_uiState.value.channels.isEmpty() && !_uiState.value.isLoading) {
                    loadInitialData()
                }
            }
        }
    }

    fun loadInitialData(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            val nowMs = System.currentTimeMillis()
            val windowStart = alignToHalfHourFloor(nowMs)
            val windowEnd = windowStart + LiveTvUiState.EPG_WINDOW_DURATION_MS

            _uiState.update {
                it.copy(
                    isLoading = if (forceRefresh) it.channels.isEmpty() else true,
                    isRefreshing = forceRefresh,
                    errorMessage = null,
                    nowEpochMs = nowMs,
                    windowStartEpochMs = windowStart,
                    windowEndEpochMs = windowEnd,
                    timelineScrollTargetEpochMs = windowStart,
                )
            }

            coroutineScope {
                val epgDeferred = async {
                    liveTvRepository.getEpgGrid(
                        windowStartEpochMs = windowStart,
                        windowEndEpochMs = windowEnd,
                        startChannelIndex = 0,
                        channelLimit = LiveTvUiState.INITIAL_CHANNEL_PAGE_SIZE,
                    )
                }
                val onNowDeferred = async { liveTvRepository.getOnNowPrograms() }
                val timersDeferred = async { liveTvRepository.getScheduledTimers() }
                val seriesTimersDeferred = async { liveTvRepository.getSeriesTimers() }
                val foldersDeferred = async { liveTvRepository.getRecordingFolders() }
                val recordingsDeferred = async {
                    liveTvRepository.getRecordings(_uiState.value.selectedRecordingFolderId)
                }

                val epgResult = epgDeferred.await()
                val onNowResult = onNowDeferred.await()
                val timersResult = timersDeferred.await()
                val seriesTimersResult = seriesTimersDeferred.await()
                val foldersResult = foldersDeferred.await()
                val recordingsResult = recordingsDeferred.await()

                val firstError = listOf(epgResult, onNowResult).filterIsInstance<AppResult.Error>().firstOrNull()

                _uiState.update { state ->
                    val epgData = (epgResult as? AppResult.Success)?.data
                    val loadedChannels = epgData?.channels ?: state.channels
                    val normalizedPrograms = if (epgData != null) {
                        loadedChannels.associate { channel ->
                            val raw = epgData.programsByChannelId[channel.id].orEmpty()
                            channel.id to normalizeAndFillEpgGaps(
                                channel = channel,
                                rawPrograms = raw,
                                windowStartEpochMs = windowStart,
                                windowEndEpochMs = windowEnd,
                            )
                        }
                    } else {
                        state.programsByChannelId
                    }

                    val totalCount = epgData?.totalChannelCount ?: loadedChannels.size
                    val updatedOnNow = (onNowResult as? AppResult.Success)?.data ?: state.onNowPrograms
                    val updatedTimers = (timersResult as? AppResult.Success)?.data ?: state.scheduledTimers
                    val updatedSeriesTimers = (seriesTimersResult as? AppResult.Success)?.data ?: state.seriesTimers
                    val updatedFolders = (foldersResult as? AppResult.Success)?.data ?: state.recordingFolders
                    val updatedRecordings = (recordingsResult as? AppResult.Success)?.data ?: state.recordings

                    val defaultFocus = state.focusedProgram ?: pickDefaultFocusedProgram(
                        channels = loadedChannels,
                        programsByChannelId = normalizedPrograms,
                        nowMs = nowMs,
                    )

                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        errorMessage = if (loadedChannels.isEmpty() && firstError != null) {
                            firstError.message
                        } else {
                            null
                        },
                        channels = loadedChannels,
                        totalChannelCount = totalCount,
                        hasMoreChannels = loadedChannels.size < totalCount,
                        programsByChannelId = normalizedPrograms,
                        onNowPrograms = updatedOnNow,
                        scheduledTimers = updatedTimers,
                        seriesTimers = updatedSeriesTimers,
                        recordingFolders = updatedFolders,
                        recordings = updatedRecordings,
                        focusedProgram = defaultFocus,
                    )
                }
            }
        }
    }

    fun loadMoreEpgChannels() {
        val current = _uiState.value
        if (current.isLoadingMoreChannels || !current.hasMoreChannels) return

        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreChannels = true) }
            val startIndex = current.channels.size
            val result = liveTvRepository.getEpgGrid(
                windowStartEpochMs = current.windowStartEpochMs,
                windowEndEpochMs = current.windowEndEpochMs,
                startChannelIndex = startIndex,
                channelLimit = LiveTvUiState.ROLLING_CHANNEL_PAGE_SIZE,
            )

            when (result) {
                is AppResult.Success -> {
                    val data = result.data
                    _uiState.update { state ->
                        val existingIds = state.channels.mapTo(HashSet()) { it.id }
                        val newChannels = data.channels.filter { it.id !in existingIds }
                        val mergedChannels = state.channels + newChannels
                        val mergedPrograms = state.programsByChannelId.toMutableMap()
                        newChannels.forEach { channel ->
                            mergedPrograms[channel.id] = normalizeAndFillEpgGaps(
                                channel = channel,
                                rawPrograms = data.programsByChannelId[channel.id].orEmpty(),
                                windowStartEpochMs = state.windowStartEpochMs,
                                windowEndEpochMs = state.windowEndEpochMs,
                            )
                        }
                        state.copy(
                            isLoadingMoreChannels = false,
                            channels = mergedChannels,
                            totalChannelCount = maxOf(data.totalChannelCount, mergedChannels.size),
                            hasMoreChannels = newChannels.isNotEmpty() && mergedChannels.size < data.totalChannelCount,
                            programsByChannelId = mergedPrograms,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingMoreChannels = false,
                            statusMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun tickClock(nowMs: Long = System.currentTimeMillis()) {
        _uiState.update { it.copy(nowEpochMs = nowMs) }
    }

    fun shiftTimelineByHours(hoursDelta: Int) {
        _uiState.update { state ->
            val shifted = (state.timelineScrollTargetEpochMs + hoursDelta * 60L * 60L * 1000L)
                .coerceIn(state.windowStartEpochMs, state.windowEndEpochMs - LiveTvUiState.HALF_HOUR_MS * 4)
            state.copy(
                timelineScrollTargetEpochMs = shifted,
                timelineScrollRevision = state.timelineScrollRevision + 1,
            )
        }
    }

    fun jumpToNow() {
        val nowMs = System.currentTimeMillis()
        val floorNow = alignToHalfHourFloor(nowMs)
        _uiState.update { state ->
            state.copy(
                nowEpochMs = nowMs,
                timelineScrollTargetEpochMs = floorNow.coerceIn(state.windowStartEpochMs, state.windowEndEpochMs),
                timelineScrollRevision = state.timelineScrollRevision + 1,
            )
        }
    }

    fun focusProgram(program: TvProgram, channel: TvChannel) {
        _uiState.update { it.copy(focusedProgram = SelectedProgramContext(program, channel)) }
    }

    fun openProgramSheet(program: TvProgram, channel: TvChannel) {
        _uiState.update {
            it.copy(
                focusedProgram = SelectedProgramContext(program, channel),
                activeProgramSheet = SelectedProgramContext(program, channel),
            )
        }
    }

    fun dismissProgramSheet() {
        _uiState.update { it.copy(activeProgramSheet = null) }
    }

    fun toggleFavoritesFilter() {
        _uiState.update { it.copy(filters = it.filters.copy(favoritesOnly = !it.filters.favoritesOnly)) }
    }

    fun toggleHdFilter() {
        _uiState.update { it.copy(filters = it.filters.copy(hdOnly = !it.filters.hdOnly)) }
    }

    fun selectCategoryFilter(category: ProgramCategory?) {
        _uiState.update {
            it.copy(
                filters = it.filters.copy(selectedCategory = category),
                showCategorySheet = false,
            )
        }
    }

    fun toggleShowIndicators() {
        _uiState.update { it.copy(filters = it.filters.copy(showIndicators = !it.filters.showIndicators)) }
    }

    fun clearAllFilters() {
        _uiState.update {
            it.copy(
                filters = it.filters.copy(
                    favoritesOnly = false,
                    hdOnly = false,
                    selectedCategory = null,
                ),
            )
        }
    }

    fun setCategorySheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showCategorySheet = visible) }
    }

    fun setGuideOptionsSheetVisible(visible: Boolean) {
        _uiState.update { it.copy(showGuideOptionsSheet = visible) }
    }

    fun updateEpgPreferences(transform: (EpgPreferences) -> EpgPreferences) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(liveTv = transform(prefs.liveTv))
            }
        }
    }

    fun toggleFavoriteChannel(channelId: String) {
        val currentChannel = _uiState.value.channels.firstOrNull { it.id == channelId } ?: return
        val newFavorite = !currentChannel.isFavorite

        // Optimistic update
        updateChannelFavoriteLocally(channelId, newFavorite)

        viewModelScope.launch {
            when (val result = liveTvRepository.toggleFavoriteChannel(channelId, newFavorite)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            statusMessage = if (newFavorite) {
                                "Added ${currentChannel.name} to favorite channels"
                            } else {
                                "Removed ${currentChannel.name} from favorite channels"
                            },
                        )
                    }
                }
                is AppResult.Error -> {
                    // Revert optimistic update
                    updateChannelFavoriteLocally(channelId, !newFavorite)
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
        }
    }

    fun scheduleRecordOnce(program: TvProgram) {
        if (program.isPlaceholderGap) return
        viewModelScope.launch {
            setBusy(program.id, true)
            when (val result = liveTvRepository.scheduleProgramRecording(program.id)) {
                is AppResult.Success -> {
                    val timer = result.data
                    patchProgramRecordingLocally(program.id, timerId = timer.id, seriesTimerId = program.seriesTimerId)
                    _uiState.update { state ->
                        state.copy(
                            scheduledTimers = (state.scheduledTimers.filterNot { it.id == timer.id } + timer)
                                .sortedBy { it.startEpochMs },
                            statusMessage = "Scheduled recording for ${program.title}",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
            setBusy(program.id, false)
        }
    }

    fun scheduleRecordSeries(program: TvProgram) {
        if (program.isPlaceholderGap) return
        viewModelScope.launch {
            setBusy(program.id, true)
            when (val result = liveTvRepository.scheduleSeriesRecording(program.id)) {
                is AppResult.Success -> {
                    val seriesTimer = result.data
                    patchProgramRecordingLocally(
                        programId = program.id,
                        timerId = program.timerId,
                        seriesTimerId = seriesTimer.id,
                    )
                    _uiState.update { state ->
                        state.copy(
                            seriesTimers = state.seriesTimers.filterNot { it.id == seriesTimer.id } + seriesTimer,
                            statusMessage = "Scheduled series recording for ${program.title}",
                        )
                    }
                    refreshTimers()
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
            setBusy(program.id, false)
        }
    }

    fun cancelTimer(timerId: String) {
        viewModelScope.launch {
            setBusy(timerId, true)
            when (val result = liveTvRepository.cancelTimer(timerId)) {
                is AppResult.Success -> {
                    clearTimerIdLocally(timerId)
                    _uiState.update { state ->
                        state.copy(
                            scheduledTimers = state.scheduledTimers.filterNot { it.id == timerId },
                            statusMessage = "Recording timer cancelled",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
            setBusy(timerId, false)
        }
    }

    fun cancelSeriesTimer(seriesTimerId: String) {
        viewModelScope.launch {
            setBusy(seriesTimerId, true)
            when (val result = liveTvRepository.cancelSeriesTimer(seriesTimerId)) {
                is AppResult.Success -> {
                    clearSeriesTimerIdLocally(seriesTimerId)
                    _uiState.update { state ->
                        state.copy(
                            seriesTimers = state.seriesTimers.filterNot { it.id == seriesTimerId },
                            scheduledTimers = state.scheduledTimers.filterNot { it.seriesTimerId == seriesTimerId },
                            statusMessage = "Series timer cancelled",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
            setBusy(seriesTimerId, false)
        }
    }

    fun selectRecordingFolder(folderId: String?) {
        _uiState.update { it.copy(selectedRecordingFolderId = folderId) }
        refreshRecordings(folderId)
    }

    fun requestDeleteRecording(recording: RecordingItem) {
        _uiState.update { it.copy(pendingDeleteRecording = recording) }
    }

    fun dismissDeleteRecording() {
        _uiState.update { it.copy(pendingDeleteRecording = null) }
    }

    fun confirmDeleteRecording() {
        val recording = _uiState.value.pendingDeleteRecording ?: return
        _uiState.update { it.copy(pendingDeleteRecording = null) }
        viewModelScope.launch {
            setBusy(recording.id, true)
            when (val result = mediaDetailsRepository.deleteItem(recording.id)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            recordings = state.recordings.filterNot { it.id == recording.id },
                            statusMessage = "Deleted ${recording.name}",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(statusMessage = result.message) }
                }
            }
            setBusy(recording.id, false)
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun refreshOnNow() {
        viewModelScope.launch {
            when (val result = liveTvRepository.getOnNowPrograms()) {
                is AppResult.Success -> _uiState.update { it.copy(onNowPrograms = result.data) }
                is AppResult.Error -> _uiState.update { it.copy(statusMessage = result.message) }
            }
        }
    }

    private fun refreshRecordings(folderId: String?) {
        viewModelScope.launch {
            coroutineScope {
                val folders = async { liveTvRepository.getRecordingFolders() }
                val items = async { liveTvRepository.getRecordings(folderId) }
                val folderRes = folders.await()
                val itemRes = items.await()
                _uiState.update { state ->
                    state.copy(
                        recordingFolders = (folderRes as? AppResult.Success)?.data ?: state.recordingFolders,
                        recordings = (itemRes as? AppResult.Success)?.data ?: state.recordings,
                        statusMessage = (itemRes as? AppResult.Error)?.message ?: state.statusMessage,
                    )
                }
            }
        }
    }

    private fun refreshTimers() {
        viewModelScope.launch {
            coroutineScope {
                val timers = async { liveTvRepository.getScheduledTimers() }
                val series = async { liveTvRepository.getSeriesTimers() }
                val tRes = timers.await()
                val sRes = series.await()
                _uiState.update { state ->
                    state.copy(
                        scheduledTimers = (tRes as? AppResult.Success)?.data ?: state.scheduledTimers,
                        seriesTimers = (sRes as? AppResult.Success)?.data ?: state.seriesTimers,
                    )
                }
            }
        }
    }

    private fun setBusy(id: String, busy: Boolean) {
        _uiState.update { state ->
            state.copy(
                busyActionIds = if (busy) state.busyActionIds + id else state.busyActionIds - id,
            )
        }
    }

    private fun updateChannelFavoriteLocally(channelId: String, isFavorite: Boolean) {
        _uiState.update { state ->
            val updatedChannels = state.channels.map { ch ->
                if (ch.id == channelId) ch.copy(isFavorite = isFavorite) else ch
            }
            val updatedFocused = state.focusedProgram?.let { ctx ->
                if (ctx.channel.id == channelId) ctx.copy(channel = ctx.channel.copy(isFavorite = isFavorite)) else ctx
            }
            val updatedSheet = state.activeProgramSheet?.let { ctx ->
                if (ctx.channel.id == channelId) ctx.copy(channel = ctx.channel.copy(isFavorite = isFavorite)) else ctx
            }
            state.copy(
                channels = updatedChannels,
                focusedProgram = updatedFocused,
                activeProgramSheet = updatedSheet,
            )
        }
    }

    private fun patchProgramRecordingLocally(
        programId: String,
        timerId: String?,
        seriesTimerId: String?,
    ) {
        _uiState.update { state ->
            val updatedMap = state.programsByChannelId.mapValues { (_, list) ->
                list.map { p ->
                    if (p.id == programId) p.copy(timerId = timerId, seriesTimerId = seriesTimerId) else p
                }
            }
            val updatedOnNow = state.onNowPrograms.map { p ->
                if (p.id == programId) p.copy(timerId = timerId, seriesTimerId = seriesTimerId) else p
            }
            val updatedFocused = state.focusedProgram?.let { ctx ->
                if (ctx.program.id == programId) {
                    ctx.copy(program = ctx.program.copy(timerId = timerId, seriesTimerId = seriesTimerId))
                } else {
                    ctx
                }
            }
            val updatedSheet = state.activeProgramSheet?.let { ctx ->
                if (ctx.program.id == programId) {
                    ctx.copy(program = ctx.program.copy(timerId = timerId, seriesTimerId = seriesTimerId))
                } else {
                    ctx
                }
            }
            state.copy(
                programsByChannelId = updatedMap,
                onNowPrograms = updatedOnNow,
                focusedProgram = updatedFocused,
                activeProgramSheet = updatedSheet,
            )
        }
    }

    private fun clearTimerIdLocally(timerId: String) {
        _uiState.update { state ->
            val updatedMap = state.programsByChannelId.mapValues { (_, list) ->
                list.map { p -> if (p.timerId == timerId) p.copy(timerId = null) else p }
            }
            val updatedOnNow = state.onNowPrograms.map { p ->
                if (p.timerId == timerId) p.copy(timerId = null) else p
            }
            val updatedFocused = state.focusedProgram?.let { ctx ->
                if (ctx.program.timerId == timerId) ctx.copy(program = ctx.program.copy(timerId = null)) else ctx
            }
            val updatedSheet = state.activeProgramSheet?.let { ctx ->
                if (ctx.program.timerId == timerId) ctx.copy(program = ctx.program.copy(timerId = null)) else ctx
            }
            state.copy(
                programsByChannelId = updatedMap,
                onNowPrograms = updatedOnNow,
                focusedProgram = updatedFocused,
                activeProgramSheet = updatedSheet,
            )
        }
    }

    private fun clearSeriesTimerIdLocally(seriesTimerId: String) {
        _uiState.update { state ->
            val updatedMap = state.programsByChannelId.mapValues { (_, list) ->
                list.map { p -> if (p.seriesTimerId == seriesTimerId) p.copy(seriesTimerId = null) else p }
            }
            val updatedOnNow = state.onNowPrograms.map { p ->
                if (p.seriesTimerId == seriesTimerId) p.copy(seriesTimerId = null) else p
            }
            val updatedFocused = state.focusedProgram?.let { ctx ->
                if (ctx.program.seriesTimerId == seriesTimerId) {
                    ctx.copy(program = ctx.program.copy(seriesTimerId = null))
                } else {
                    ctx
                }
            }
            val updatedSheet = state.activeProgramSheet?.let { ctx ->
                if (ctx.program.seriesTimerId == seriesTimerId) {
                    ctx.copy(program = ctx.program.copy(seriesTimerId = null))
                } else {
                    ctx
                }
            }
            state.copy(
                programsByChannelId = updatedMap,
                onNowPrograms = updatedOnNow,
                focusedProgram = updatedFocused,
                activeProgramSheet = updatedSheet,
            )
        }
    }

    private fun pickDefaultFocusedProgram(
        channels: List<TvChannel>,
        programsByChannelId: Map<String, List<TvProgram>>,
        nowMs: Long,
    ): SelectedProgramContext? {
        val firstChannel = channels.firstOrNull() ?: return null
        val programs = programsByChannelId[firstChannel.id].orEmpty()
        val airing = programs.firstOrNull { nowMs in it.startEpochMs until it.endEpochMs && !it.isPlaceholderGap }
            ?: programs.firstOrNull { !it.isPlaceholderGap }
            ?: firstChannel.currentProgram
            ?: programs.firstOrNull()
            ?: return null
        return SelectedProgramContext(airing, firstChannel)
    }
}
