package app.solstice.jellyfin.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.PinEntryMode
import app.solstice.jellyfin.core.model.QuickConnectState
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class PinFlowStage {
    ENTER_CURRENT,
    ENTER_NEW,
    CONFIRM_NEW,
}

data class AuthUiState(
    val savedServers: List<ServerConnection> = emptyList(),
    val discoveredServers: List<DiscoveredServer> = emptyList(),
    val isDiscovering: Boolean = false,
    val serverUrlInput: String = "",
    val isConnectingServer: Boolean = false,
    val isEnteringDemo: Boolean = false,
    val activeServer: ServerConnection? = null,
    val users: List<UserAccount> = emptyList(),
    val isLoadingUsers: Boolean = false,
    val isSigningIn: Boolean = false,
    val quickConnectState: QuickConnectState = QuickConnectState.Idle,
    val pinStage: PinFlowStage = PinFlowStage.ENTER_CURRENT,
    val pendingNewPin: String? = null,
    val pinErrorCount: Int = 0,
    val errorMessage: String? = null,
    val statusMessage: String? = null,
)

sealed interface AuthNavEvent {
    data class OpenUserSelect(val serverId: String) : AuthNavEvent
    data class OpenPinUnlock(val serverId: String, val userId: String) : AuthNavEvent
    data object Authenticated : AuthNavEvent
    data object PinActionDone : AuthNavEvent
}

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    @Suppress("unused")
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AuthNavEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<AuthNavEvent> = _events.asSharedFlow()

    private var discoveryJob: Job? = null
    private var quickConnectJob: Job? = null

    init {
        viewModelScope.launch {
            authRepository.savedServers.collect { servers ->
                _uiState.update { state ->
                    val resolvedActive = state.activeServer?.let { current ->
                        servers.firstOrNull { it.id == current.id } ?: current
                    }
                    state.copy(
                        savedServers = servers,
                        activeServer = resolvedActive,
                    )
                }
            }
        }
        startDiscovery()
    }

    fun startDiscovery() {
        discoveryJob?.cancel()
        discoveryJob = viewModelScope.launch {
            authRepository.discoverLocalServers()
                .onStart {
                    _uiState.update { it.copy(isDiscovering = true, errorMessage = null) }
                }
                .catch {
                    _uiState.update { it.copy(isDiscovering = false) }
                }
                .onCompletion {
                    _uiState.update { it.copy(isDiscovering = false) }
                }
                .collect { discovered ->
                    _uiState.update { state ->
                        val deduped = (state.discoveredServers.filterNot {
                            it.id == discovered.id || it.address.equals(discovered.address, ignoreCase = true)
                        } + discovered)
                        state.copy(discoveredServers = deduped)
                    }
                }
        }
    }

    fun onServerUrlChanged(url: String) {
        _uiState.update { it.copy(serverUrlInput = url, errorMessage = null) }
    }

    fun connectToServer(rawUrl: String = _uiState.value.serverUrlInput) {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Enter your Jellyfin server URL or IP address.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isConnectingServer = true, errorMessage = null, statusMessage = null) }
            when (val result = authRepository.testAndAddServer(trimmed)) {
                is AppResult.Success -> {
                    val server = result.data
                    _uiState.update {
                        it.copy(
                            isConnectingServer = false,
                            activeServer = server,
                            serverUrlInput = server.url,
                            statusMessage = "Connected to ${server.name}",
                        )
                    }
                    _events.tryEmit(AuthNavEvent.OpenUserSelect(server.id))
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isConnectingServer = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun selectSavedServer(server: ServerConnection) {
        viewModelScope.launch {
            _uiState.update { it.copy(isConnectingServer = true, activeServer = server, errorMessage = null) }
            val probed = authRepository.probeServerStatus(server.id)
            val resolved = if (probed is AppResult.Success) probed.data else server
            _uiState.update { it.copy(isConnectingServer = false, activeServer = resolved) }
            _events.tryEmit(AuthNavEvent.OpenUserSelect(resolved.id))
        }
    }

    fun removeSavedServer(serverId: String) {
        viewModelScope.launch {
            authRepository.removeServer(serverId)
        }
    }

    fun enterDemoMode() {
        viewModelScope.launch {
            _uiState.update { it.copy(isEnteringDemo = true, errorMessage = null) }
            when (val result = authRepository.enterDemoMode()) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isEnteringDemo = false) }
                    _events.tryEmit(AuthNavEvent.Authenticated)
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isEnteringDemo = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun loadUsersForServer(serverId: String?) {
        val targetId = serverId ?: _uiState.value.activeServer?.id ?: _uiState.value.savedServers.firstOrNull()?.id
        if (targetId == null) return

        viewModelScope.launch {
            _uiState.update { state ->
                val server = state.savedServers.firstOrNull { it.id == targetId } ?: state.activeServer
                state.copy(
                    activeServer = server,
                    isLoadingUsers = true,
                    errorMessage = null,
                )
            }
            when (val result = authRepository.getUsersForServer(targetId)) {
                is AppResult.Success -> {
                    _uiState.update {
                        it.copy(
                            users = result.data,
                            isLoadingUsers = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoadingUsers = false,
                            errorMessage = result.message,
                        )
                    }
                }
            }
        }
    }

    fun selectUser(serverId: String, user: UserAccount) {
        if (user.hasPin) {
            _events.tryEmit(AuthNavEvent.OpenPinUnlock(serverId = serverId, userId = user.id))
            return
        }
        if (user.hasSavedCredentials && !user.requireLogin) {
            viewModelScope.launch {
                _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
                when (val result = authRepository.selectSavedUser(serverId, user.id, pin = null)) {
                    is AppResult.Success -> {
                        _uiState.update { it.copy(isSigningIn = false) }
                        _events.tryEmit(AuthNavEvent.Authenticated)
                    }
                    is AppResult.Error -> {
                        _uiState.update { it.copy(isSigningIn = false, errorMessage = result.message) }
                    }
                }
            }
        }
    }

    fun signInWithPassword(serverId: String, username: String, password: String) {
        val trimmedUser = username.trim()
        if (trimmedUser.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Please enter a username.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
            when (val result = authRepository.signInWithPassword(serverId, trimmedUser, password)) {
                is AppResult.Success -> {
                    _uiState.update { it.copy(isSigningIn = false) }
                    _events.tryEmit(AuthNavEvent.Authenticated)
                }
                is AppResult.Error -> {
                    _uiState.update { it.copy(isSigningIn = false, errorMessage = result.message) }
                }
            }
        }
    }

    fun startQuickConnect(serverId: String) {
        quickConnectJob?.cancel()
        quickConnectJob = viewModelScope.launch {
            authRepository.startQuickConnect(serverId)
                .onStart {
                    _uiState.update {
                        it.copy(
                            quickConnectState = QuickConnectState.Initiating,
                            errorMessage = null,
                        )
                    }
                }
                .catch { error ->
                    _uiState.update {
                        it.copy(
                            quickConnectState = QuickConnectState.Error(
                                error.message ?: "Quick Connect failed",
                            ),
                        )
                    }
                }
                .collect { qcState ->
                    _uiState.update { it.copy(quickConnectState = qcState) }
                    if (qcState is QuickConnectState.Authenticated) {
                        _events.tryEmit(AuthNavEvent.Authenticated)
                    }
                }
        }
    }

    fun stopQuickConnect() {
        quickConnectJob?.cancel()
        quickConnectJob = null
        _uiState.update { it.copy(quickConnectState = QuickConnectState.Idle) }
    }

    fun resetPinFlow(mode: PinEntryMode) {
        val initialStage = when (mode) {
            PinEntryMode.UNLOCK, PinEntryMode.CHANGE, PinEntryMode.REMOVE -> PinFlowStage.ENTER_CURRENT
            PinEntryMode.CREATE -> PinFlowStage.ENTER_NEW
        }
        _uiState.update {
            it.copy(
                pinStage = initialStage,
                pendingNewPin = null,
                errorMessage = null,
            )
        }
    }

    fun submitPin(
        mode: PinEntryMode,
        serverId: String,
        userId: String,
        pin: String,
    ) {
        if (pin.length < 4) {
            _uiState.update {
                it.copy(
                    errorMessage = "PIN must be at least 4 digits.",
                    pinErrorCount = it.pinErrorCount + 1,
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSigningIn = true, errorMessage = null) }
            when (mode) {
                PinEntryMode.UNLOCK -> {
                    val result = if (serverId.isNotBlank() && userId.isNotBlank()) {
                        authRepository.selectSavedUser(serverId, userId, pin = pin)
                    } else {
                        when (val unlock = authRepository.unlockWithPin(pin)) {
                            is AppResult.Success -> if (unlock.data) {
                                AppResult.Success(Unit)
                            } else {
                                AppResult.Error("Incorrect PIN. Please try again.")
                            }
                            is AppResult.Error -> unlock
                        }
                    }
                    when (result) {
                        is AppResult.Success -> {
                            _uiState.update { it.copy(isSigningIn = false) }
                            _events.tryEmit(AuthNavEvent.Authenticated)
                        }
                        is AppResult.Error -> {
                            _uiState.update {
                                it.copy(
                                    isSigningIn = false,
                                    errorMessage = result.message,
                                    pinErrorCount = it.pinErrorCount + 1,
                                )
                            }
                        }
                    }
                }

                PinEntryMode.CREATE -> {
                    val state = _uiState.value
                    if (state.pinStage == PinFlowStage.ENTER_NEW) {
                        _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                pendingNewPin = pin,
                                pinStage = PinFlowStage.CONFIRM_NEW,
                            )
                        }
                    } else {
                        if (pin != state.pendingNewPin) {
                            _uiState.update {
                                it.copy(
                                    isSigningIn = false,
                                    errorMessage = "PINs did not match. Enter new PIN again.",
                                    pendingNewPin = null,
                                    pinStage = PinFlowStage.ENTER_NEW,
                                    pinErrorCount = it.pinErrorCount + 1,
                                )
                            }
                        } else {
                            when (val save = authRepository.setUserPin(userId, pin)) {
                                is AppResult.Success -> {
                                    _uiState.update { it.copy(isSigningIn = false, statusMessage = "PIN enabled") }
                                    _events.tryEmit(AuthNavEvent.PinActionDone)
                                }
                                is AppResult.Error -> {
                                    _uiState.update {
                                        it.copy(
                                            isSigningIn = false,
                                            errorMessage = save.message,
                                            pinErrorCount = it.pinErrorCount + 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PinEntryMode.CHANGE -> {
                    val state = _uiState.value
                    when (state.pinStage) {
                        PinFlowStage.ENTER_CURRENT -> {
                            when (val verified = authRepository.unlockWithPin(pin)) {
                                is AppResult.Success -> if (verified.data) {
                                    _uiState.update {
                                        it.copy(isSigningIn = false, pinStage = PinFlowStage.ENTER_NEW)
                                    }
                                } else {
                                    _uiState.update {
                                        it.copy(
                                            isSigningIn = false,
                                            errorMessage = "Current PIN is incorrect.",
                                            pinErrorCount = it.pinErrorCount + 1,
                                        )
                                    }
                                }
                                is AppResult.Error -> _uiState.update {
                                    it.copy(
                                        isSigningIn = false,
                                        errorMessage = verified.message,
                                        pinErrorCount = it.pinErrorCount + 1,
                                    )
                                }
                            }
                        }
                        PinFlowStage.ENTER_NEW -> {
                            _uiState.update {
                                it.copy(
                                    isSigningIn = false,
                                    pendingNewPin = pin,
                                    pinStage = PinFlowStage.CONFIRM_NEW,
                                )
                            }
                        }
                        PinFlowStage.CONFIRM_NEW -> {
                            if (pin != state.pendingNewPin) {
                                _uiState.update {
                                    it.copy(
                                        isSigningIn = false,
                                        errorMessage = "PINs did not match. Try again.",
                                        pendingNewPin = null,
                                        pinStage = PinFlowStage.ENTER_NEW,
                                        pinErrorCount = it.pinErrorCount + 1,
                                    )
                                }
                            } else {
                                when (val save = authRepository.setUserPin(userId, pin)) {
                                    is AppResult.Success -> {
                                        _uiState.update { it.copy(isSigningIn = false, statusMessage = "PIN updated") }
                                        _events.tryEmit(AuthNavEvent.PinActionDone)
                                    }
                                    is AppResult.Error -> _uiState.update {
                                        it.copy(isSigningIn = false, errorMessage = save.message)
                                    }
                                }
                            }
                        }
                    }
                }

                PinEntryMode.REMOVE -> {
                    when (val verified = authRepository.unlockWithPin(pin)) {
                        is AppResult.Success -> if (verified.data) {
                            when (val cleared = authRepository.setUserPin(userId, null)) {
                                is AppResult.Success -> {
                                    _uiState.update { it.copy(isSigningIn = false, statusMessage = "PIN removed") }
                                    _events.tryEmit(AuthNavEvent.PinActionDone)
                                }
                                is AppResult.Error -> _uiState.update {
                                    it.copy(isSigningIn = false, errorMessage = cleared.message)
                                }
                            }
                        } else {
                            _uiState.update {
                                it.copy(
                                    isSigningIn = false,
                                    errorMessage = "Incorrect PIN.",
                                    pinErrorCount = it.pinErrorCount + 1,
                                )
                            }
                        }
                        is AppResult.Error -> _uiState.update {
                            it.copy(
                                isSigningIn = false,
                                errorMessage = verified.message,
                                pinErrorCount = it.pinErrorCount + 1,
                            )
                        }
                    }
                }
            }
        }
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, statusMessage = null) }
    }

    override fun onCleared() {
        discoveryJob?.cancel()
        quickConnectJob?.cancel()
        super.onCleared()
    }
}
