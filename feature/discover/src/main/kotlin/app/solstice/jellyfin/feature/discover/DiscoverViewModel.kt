package app.solstice.jellyfin.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.SeerrDiscoverTab
import app.solstice.jellyfin.core.model.SeerrFilter
import app.solstice.jellyfin.core.model.SeerrSortBy
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DiscoverViewModel @Inject constructor(
    private val seerrRepository: SeerrRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(DiscoverUiState())
    val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

    private var initialTabApplied = false

    init {
        observeConfigAndPrefs()
    }

    private fun observeConfigAndPrefs() {
        viewModelScope.launch {
            combine(
                seerrRepository.config,
                settingsRepository.preferences,
            ) { repoConfig, prefs ->
                val effectiveConfig = if (repoConfig.enabled || repoConfig.serverUrl.isNotBlank()) {
                    repoConfig
                } else {
                    prefs.seerr
                }
                effectiveConfig to prefs.appearance.ambientBackdropGlow
            }.collect { (config, glow) ->
                val wasConfigured = _uiState.value.isConfigured
                _uiState.update { it.copy(seerrConfig = config, ambientBackdropGlow = glow) }
                if (config.enabled && (!wasConfigured || (_uiState.value.items.isEmpty() && _uiState.value.requests.isEmpty()))) {
                    loadActiveTab(reset = true)
                }
            }
        }
    }

    fun applyInitialTabIfNeeded(initialTab: SeerrDiscoverTab) {
        if (!initialTabApplied) {
            initialTabApplied = true
            val mapped = initialTab.toHubTab()
            if (_uiState.value.activeTab != mapped) {
                selectTab(mapped)
            }
        }
    }

    fun selectTab(tab: DiscoverHubTab) {
        if (_uiState.value.activeTab == tab && (_uiState.value.items.isNotEmpty() || _uiState.value.requests.isNotEmpty())) {
            return
        }
        _uiState.update {
            it.copy(
                activeTab = tab,
                currentPage = 1,
                hasMore = false,
                errorMessage = null,
            )
        }
        if (_uiState.value.isConfigured) {
            loadActiveTab(reset = true)
        }
    }

    fun updateSort(sortBy: SeerrSortBy) {
        _uiState.update { it.copy(filter = it.filter.copy(sortBy = sortBy)) }
        if (_uiState.value.activeTab == DiscoverHubTab.MOVIES || _uiState.value.activeTab == DiscoverHubTab.TV_SHOWS) {
            loadActiveTab(reset = true)
        }
    }

    fun toggleGenre(genreId: Int) {
        _uiState.update { state ->
            val current = state.filter.genreIds
            val next = if (genreId in current) current - genreId else current + genreId
            state.copy(filter = state.filter.copy(genreIds = next))
        }
        if (_uiState.value.activeTab == DiscoverHubTab.MOVIES || _uiState.value.activeTab == DiscoverHubTab.TV_SHOWS) {
            loadActiveTab(reset = true)
        }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                filter = SeerrFilter(),
                availabilityFilter = DiscoverAvailabilityFilter.ALL,
            )
        }
        if (_uiState.value.isConfigured) {
            loadActiveTab(reset = true)
        }
    }

    fun selectAvailabilityFilter(filter: DiscoverAvailabilityFilter) {
        _uiState.update { it.copy(availabilityFilter = filter) }
    }

    fun refresh() {
        if (_uiState.value.isConfigured) {
            loadActiveTab(reset = true)
        }
    }

    fun loadMore() {
        val state = _uiState.value
        if (!state.isConfigured || state.isLoading || state.isLoadingMore || !state.hasMore) return
        loadActiveTab(reset = false)
    }

    fun cancelRequest(requestId: Int, title: String) {
        viewModelScope.launch {
            when (val res = seerrRepository.cancelRequest(requestId)) {
                is AppResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            requests = state.requests.filterNot { it.id == requestId },
                            bannerMessage = "Canceled request for \"$title\"",
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(errorMessage = res.message) }
                }
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(bannerMessage = null) }
    }

    private fun loadActiveTab(reset: Boolean) {
        val snapshot = _uiState.value
        val targetPage = if (reset) 1 else snapshot.currentPage + 1

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = reset,
                    isLoadingMore = !reset,
                    errorMessage = null,
                )
            }

            when (snapshot.activeTab) {
                DiscoverHubTab.MY_REQUESTS -> {
                    when (val res = seerrRepository.getRequests(page = targetPage)) {
                        is AppResult.Success -> {
                            val merged = if (reset) res.data.items else (snapshot.requests + res.data.items).distinctBy { it.id }
                            _uiState.update {
                                it.copy(
                                    requests = merged,
                                    currentPage = targetPage,
                                    hasMore = res.data.hasMore,
                                    isLoading = false,
                                    isLoadingMore = false,
                                )
                            }
                        }
                        is AppResult.Error -> handleError(res.message)
                    }
                }

                DiscoverHubTab.UPCOMING -> {
                    coroutineScope {
                        val moviesDef = async { seerrRepository.getUpcomingMovies(page = targetPage) }
                        val tvDef = async { seerrRepository.getUpcomingTv(page = targetPage) }
                        val moviesRes = moviesDef.await()
                        val tvRes = tvDef.await()

                        val combined = buildList {
                            if (moviesRes is AppResult.Success) addAll(moviesRes.data.items)
                            if (tvRes is AppResult.Success) addAll(tvRes.data.items)
                        }.distinctBy { "${it.mediaType}_${it.tmdbId}" }

                        val hasMore = ((moviesRes as? AppResult.Success)?.data?.hasMore == true) ||
                            ((tvRes as? AppResult.Success)?.data?.hasMore == true)

                        if (combined.isEmpty() && moviesRes is AppResult.Error && tvRes is AppResult.Error) {
                            handleError(moviesRes.message)
                        } else {
                            val merged = if (reset) combined else (snapshot.items + combined).distinctBy { "${it.mediaType}_${it.tmdbId}" }
                            _uiState.update {
                                it.copy(
                                    items = merged,
                                    currentPage = targetPage,
                                    hasMore = hasMore,
                                    isLoading = false,
                                    isLoadingMore = false,
                                )
                            }
                        }
                    }
                }

                DiscoverHubTab.TRENDING,
                DiscoverHubTab.MOVIES,
                DiscoverHubTab.TV_SHOWS,
                -> {
                    val result = when (snapshot.activeTab) {
                        DiscoverHubTab.TRENDING -> seerrRepository.getTrending(page = targetPage)
                        DiscoverHubTab.MOVIES -> seerrRepository.getDiscoverMovies(filter = snapshot.filter, page = targetPage)
                        DiscoverHubTab.TV_SHOWS -> seerrRepository.getDiscoverTv(filter = snapshot.filter, page = targetPage)
                    }
                    when (result) {
                        is AppResult.Success -> {
                            val merged = if (reset) {
                                result.data.items
                            } else {
                                (snapshot.items + result.data.items).distinctBy { "${it.mediaType}_${it.tmdbId}" }
                            }
                            _uiState.update {
                                it.copy(
                                    items = merged,
                                    currentPage = targetPage,
                                    hasMore = result.data.hasMore,
                                    isLoading = false,
                                    isLoadingMore = false,
                                )
                            }
                        }
                        is AppResult.Error -> handleError(result.message)
                    }
                }
            }
        }
    }

    private fun handleError(message: String) {
        _uiState.update {
            it.copy(
                isLoading = false,
                isLoadingMore = false,
                errorMessage = message,
            )
        }
    }
}
