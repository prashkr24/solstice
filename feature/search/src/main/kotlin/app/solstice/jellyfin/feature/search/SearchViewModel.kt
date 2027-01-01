package app.solstice.jellyfin.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.SearchRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val searchRepository: SearchRepository,
    private val seerrRepository: SeerrRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private val queryStream = MutableStateFlow("")
    private var initialQueryApplied = false

    init {
        observePreferences()
        observeSeerrConfig()
        observeRecentQueries()
        observeDebouncedSearch()
    }

    private fun observePreferences() {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        layoutMode = if (prefs.search.combinedResults) {
                            SearchResultLayoutMode.COMBINED
                        } else {
                            SearchResultLayoutMode.GROUPED
                        },
                        showVoiceSearchButton = prefs.search.showVoiceSearchButton,
                        includeSeerrResults = prefs.search.includeSeerrResults,
                        excludedTypes = prefs.search.excludedTypes,
                        cardBadgeConfig = prefs.appearance.cardBadgeConfig,
                    )
                }
            }
        }
    }

    private fun observeSeerrConfig() {
        viewModelScope.launch {
            seerrRepository.config.collect { config ->
                _uiState.update { it.copy(seerrEnabled = config.enabled) }
            }
        }
    }

    private fun observeRecentQueries() {
        viewModelScope.launch {
            searchRepository.observeRecentQueries().collect { history ->
                _uiState.update { it.copy(recentQueries = history) }
            }
        }
    }

    private fun observeDebouncedSearch() {
        viewModelScope.launch {
            queryStream
                .map { it.trim() }
                .debounce(SEARCH_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collectLatest { trimmed ->
                    if (trimmed.isEmpty()) {
                        _uiState.update {
                            it.copy(
                                isSearching = false,
                                errorMessage = null,
                                submittedQuery = "",
                                localResultsByType = emptyMap(),
                                combinedLocalResults = emptyList(),
                                seerrResults = emptyList(),
                            )
                        }
                    } else {
                        executeSearch(trimmed)
                    }
                }
        }
    }

    fun applyInitialQueryIfNeeded(initialQuery: String?) {
        if (!initialQueryApplied && !initialQuery.isNullOrBlank()) {
            initialQueryApplied = true
            onQueryChanged(initialQuery)
            submitQuery()
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update { it.copy(query = newQuery, errorMessage = null) }
        queryStream.value = newQuery
    }

    fun clearQuery() {
        _uiState.update {
            it.copy(
                query = "",
                submittedQuery = "",
                isSearching = false,
                errorMessage = null,
                localResultsByType = emptyMap(),
                combinedLocalResults = emptyList(),
                seerrResults = emptyList(),
            )
        }
        queryStream.value = ""
    }

    fun submitQuery() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isEmpty()) return
        queryStream.value = trimmed
        viewModelScope.launch {
            searchRepository.saveRecentQuery(trimmed)
            executeSearch(trimmed)
        }
    }

    fun selectRecentQuery(recent: String) {
        _uiState.update { it.copy(query = recent, errorMessage = null) }
        queryStream.value = recent
        viewModelScope.launch {
            searchRepository.saveRecentQuery(recent)
            executeSearch(recent)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            searchRepository.clearRecentQueries()
        }
    }

    fun recordCurrentQueryInHistory() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { searchRepository.saveRecentQuery(trimmed) }
        }
    }

    fun toggleLayoutMode() {
        val nextCombined = _uiState.value.layoutMode == SearchResultLayoutMode.GROUPED
        _uiState.update {
            it.copy(
                layoutMode = if (nextCombined) {
                    SearchResultLayoutMode.COMBINED
                } else {
                    SearchResultLayoutMode.GROUPED
                },
            )
        }
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(search = prefs.search.copy(combinedResults = nextCombined))
            }
        }
    }

    fun selectTypeFilter(filter: SearchTypeFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun toggleSeerrInclusion() {
        val next = !_uiState.value.includeSeerrResults
        _uiState.update { it.copy(includeSeerrResults = next) }
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(search = prefs.search.copy(includeSeerrResults = next))
            }
        }
        val currentQuery = _uiState.value.query.trim()
        if (next && currentQuery.isNotEmpty() && _uiState.value.seerrEnabled) {
            viewModelScope.launch { executeSearch(currentQuery) }
        }
    }

    fun openLiveProgramSheet(program: MediaItem) {
        _uiState.update { it.copy(selectedLiveProgram = program) }
    }

    fun dismissLiveProgramSheet() {
        _uiState.update { it.copy(selectedLiveProgram = null) }
    }

    // Voice Search State Integration
    fun onVoiceListeningStarted() {
        _uiState.update { it.copy(voiceState = VoiceSearchState.Listening()) }
    }

    fun onVoiceRmsChanged(rmsNormalized: Float) {
        _uiState.update { state ->
            val current = state.voiceState as? VoiceSearchState.Listening ?: VoiceSearchState.Listening()
            state.copy(voiceState = current.copy(rmsNormalized = rmsNormalized.coerceIn(0f, 1f)))
        }
    }

    fun onVoiceCountdownTick(remainingSeconds: Int) {
        _uiState.update { state ->
            val current = state.voiceState as? VoiceSearchState.Listening ?: return@update state
            state.copy(voiceState = current.copy(remainingSeconds = remainingSeconds.coerceAtLeast(0)))
        }
    }

    fun onVoicePartialTranscript(partial: String) {
        _uiState.update { state ->
            val current = state.voiceState as? VoiceSearchState.Listening ?: VoiceSearchState.Listening()
            state.copy(voiceState = current.copy(partialTranscript = partial))
        }
    }

    fun onVoiceFinalTranscript(transcript: String) {
        val cleaned = transcript.trim()
        _uiState.update { it.copy(voiceState = VoiceSearchState.Idle) }
        if (cleaned.isNotEmpty()) {
            onQueryChanged(cleaned)
            submitQuery()
        }
    }

    fun onVoiceError(message: String, permissionRequired: Boolean = false) {
        _uiState.update {
            it.copy(voiceState = VoiceSearchState.Error(message = message, permissionRequired = permissionRequired))
        }
    }

    fun dismissVoiceOverlay() {
        _uiState.update { it.copy(voiceState = VoiceSearchState.Idle) }
    }

    fun retrySearch() {
        val trimmed = _uiState.value.query.trim()
        if (trimmed.isNotEmpty()) {
            viewModelScope.launch { executeSearch(trimmed) }
        }
    }

    private suspend fun executeSearch(trimmedQuery: String) {
        val snapshot = _uiState.value
        _uiState.update {
            it.copy(
                isSearching = true,
                errorMessage = null,
                submittedQuery = trimmedQuery,
            )
        }

        coroutineScope {
            val localDeferred = async {
                searchRepository.searchLocal(
                    query = trimmedQuery,
                    excludedTypes = snapshot.excludedTypes,
                    limitPerType = LIMIT_PER_TYPE,
                )
            }
            val seerrDeferred = if (snapshot.seerrEnabled && snapshot.includeSeerrResults) {
                async { searchRepository.searchSeerr(query = trimmedQuery, page = 1) }
            } else {
                null
            }

            val localResult = localDeferred.await()
            val seerrResult = seerrDeferred?.await()

            _uiState.update { state ->
                val localMap: Map<MediaType, List<MediaItem>> = when (localResult) {
                    is AppResult.Success -> localResult.data
                    is AppResult.Error -> emptyMap()
                }
                val seerrItems = when (seerrResult) {
                    is AppResult.Success -> seerrResult.data.items
                    else -> emptyList()
                }
                val error = (localResult as? AppResult.Error)?.message
                    ?.takeIf { seerrItems.isEmpty() }

                state.copy(
                    isSearching = false,
                    errorMessage = error,
                    localResultsByType = localMap,
                    combinedLocalResults = SearchRelevanceRanker.rank(trimmedQuery, localMap),
                    seerrResults = seerrItems,
                )
            }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS: Long = 280L
        const val LIMIT_PER_TYPE: Int = 24
    }
}
