package app.solstice.jellyfin.feature.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.repository.SeerrRepository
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
class SeerrDetailViewModel @Inject constructor(
    private val seerrRepository: SeerrRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SeerrDetailUiState())
    val uiState: StateFlow<SeerrDetailUiState> = _uiState.asStateFlow()

    private var loadedKey: Pair<Int, SeerrMediaType>? = null

    init {
        viewModelScope.launch {
            settingsRepository.preferences.collect { prefs ->
                _uiState.update { it.copy(ambientBackdropGlow = prefs.appearance.ambientBackdropGlow) }
            }
        }
    }

    fun load(tmdbId: Int, mediaType: SeerrMediaType, force: Boolean = false) {
        val key = tmdbId to mediaType
        if (!force && loadedKey == key && _uiState.value.details != null) return
        loadedKey = key

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            coroutineScope {
                val detailsDeferred = async { seerrRepository.getMediaDetails(tmdbId, mediaType) }
                val serversDeferred = async { seerrRepository.getArrServers(mediaType) }

                val detailsRes = detailsDeferred.await()
                val serversRes = serversDeferred.await()

                when (detailsRes) {
                    is AppResult.Success -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                details = detailsRes.data,
                                arrServers = (serversRes as? AppResult.Success)?.data.orEmpty(),
                                errorMessage = null,
                            )
                        }
                    }
                    is AppResult.Error -> {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = detailsRes.message,
                            )
                        }
                    }
                }
            }
        }
    }

    fun openAdvancedRequestSheet(is4k: Boolean) {
        _uiState.update {
            it.copy(
                showAdvancedRequestSheet = true,
                initialRequestIs4k = is4k,
            )
        }
    }

    fun dismissAdvancedRequestSheet() {
        _uiState.update { it.copy(showAdvancedRequestSheet = false) }
    }

    fun submitQuickRequest(is4k: Boolean) {
        val details = _uiState.value.details ?: return
        val item = details.item
        if (item.mediaType == SeerrMediaType.TV && details.seasons.isNotEmpty()) {
            // TV shows benefit from season selection sheet
            openAdvancedRequestSheet(is4k)
            return
        }
        submitRequest(
            SeerrRequestPayload(
                tmdbId = item.tmdbId,
                mediaType = item.mediaType,
                is4k = is4k,
            ),
        )
    }

    fun submitRequest(payload: SeerrRequestPayload) {
        val key = loadedKey ?: return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSubmittingAction = true,
                    showAdvancedRequestSheet = false,
                    feedbackMessage = null,
                )
            }
            when (val res = seerrRepository.submitRequest(payload)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = if (payload.is4k) "4K request submitted!" else "Request submitted!",
                            feedbackIsError = false,
                        )
                    }
                    load(key.first, key.second, force = true)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = res.message,
                            feedbackIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun cancelRequest(requestId: Int) {
        val key = loadedKey ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true, feedbackMessage = null) }
            when (val res = seerrRepository.cancelRequest(requestId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = "Request canceled.",
                            feedbackIsError = false,
                        )
                    }
                    load(key.first, key.second, force = true)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = res.message,
                            feedbackIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun toggleBlocklist() {
        val details = _uiState.value.details ?: return
        val key = loadedKey ?: return
        val nextBlocklist = !details.isBlocklisted
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingAction = true, feedbackMessage = null) }
            when (val res = seerrRepository.toggleBlocklist(details.item.tmdbId, details.item.mediaType, nextBlocklist)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = if (nextBlocklist) "Added to Seerr blocklist." else "Removed from blocklist.",
                            feedbackIsError = false,
                        )
                    }
                    load(key.first, key.second, force = true)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmittingAction = false,
                            feedbackMessage = res.message,
                            feedbackIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun dismissFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }
}
