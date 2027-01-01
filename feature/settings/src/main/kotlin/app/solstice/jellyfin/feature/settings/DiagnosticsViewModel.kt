package app.solstice.jellyfin.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.repository.DiagnosticsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class DiagnosticsViewModel @Inject constructor(
    private val diagnosticsRepository: DiagnosticsRepository,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private data class DiagnosticsMutableState(
        val isLoadingCapabilities: Boolean = true,
        val capabilities: app.solstice.jellyfin.core.model.DeviceCapabilitiesReport? = null,
        val capabilitiesError: String? = null,
        val selectedSeverityFilter: LogSeverity? = null,
        val searchQuery: String = "",
        val autoScrollLogs: Boolean = true,
        val isUploadingLogs: Boolean = false,
        val uploadResult: LogUploadResult? = null,
    )

    private val localState = MutableStateFlow(DiagnosticsMutableState())

    val uiState: StateFlow<DiagnosticsUiState> = combine(
        localState,
        diagnosticsRepository.observeRecentLogs(maxLines = 500),
        settingsRepository.preferences,
    ) { state, logs, prefs ->
        DiagnosticsUiState(
            isLoadingCapabilities = state.isLoadingCapabilities,
            capabilities = state.capabilities,
            capabilitiesError = state.capabilitiesError,
            allLogs = logs,
            selectedSeverityFilter = state.selectedSeverityFilter,
            searchQuery = state.searchQuery,
            autoScrollLogs = state.autoScrollLogs,
            isUploadingLogs = state.isUploadingLogs,
            uploadResult = state.uploadResult,
            verboseLoggingEnabled = prefs.system.verboseLogging,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = DiagnosticsUiState(),
    )

    init {
        refreshCapabilities()
    }

    fun refreshCapabilities() {
        viewModelScope.launch {
            localState.update { it.copy(isLoadingCapabilities = true, capabilitiesError = null) }
            runCatching { diagnosticsRepository.collectDeviceCapabilities() }
                .onSuccess { report ->
                    localState.update {
                        it.copy(
                            isLoadingCapabilities = false,
                            capabilities = report,
                            capabilitiesError = null,
                        )
                    }
                }
                .onFailure { error ->
                    localState.update {
                        it.copy(
                            isLoadingCapabilities = false,
                            capabilitiesError = error.message ?: "Unable to collect device capabilities",
                        )
                    }
                }
        }
    }

    fun selectSeverityFilter(severity: LogSeverity?) {
        localState.update { it.copy(selectedSeverityFilter = severity) }
    }

    fun updateSearchQuery(query: String) {
        localState.update { it.copy(searchQuery = query) }
    }

    fun toggleAutoScroll() {
        localState.update { it.copy(autoScrollLogs = !it.autoScrollLogs) }
    }

    fun toggleVerboseLogging(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(system = prefs.system.copy(verboseLogging = enabled))
            }
        }
    }

    fun uploadLogsToServer() {
        if (localState.value.isUploadingLogs) return
        viewModelScope.launch {
            localState.update { it.copy(isUploadingLogs = true, uploadResult = null) }
            when (val res = diagnosticsRepository.uploadAppLogsToServer()) {
                is AppResult.Success -> {
                    localState.update {
                        it.copy(
                            isUploadingLogs = false,
                            uploadResult = res.data,
                        )
                    }
                }
                is AppResult.Error -> {
                    localState.update {
                        it.copy(
                            isUploadingLogs = false,
                            uploadResult = LogUploadResult(
                                success = false,
                                serverLogFileName = null,
                                message = res.message,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun dismissUploadResult() {
        localState.update { it.copy(uploadResult = null) }
    }
}
