package app.solstice.jellyfin.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.solstice.jellyfin.core.designsystem.motion.AmbientGlowExtractor
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppearancePreferences
import app.solstice.jellyfin.core.model.CardBadgeConfig
import app.solstice.jellyfin.core.model.EpgPreferences
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.HomePreferences
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.MpvPreferences
import app.solstice.jellyfin.core.model.MusicPreferences
import app.solstice.jellyfin.core.model.PhotoPreferences
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.RefreshRateSwitchMode
import app.solstice.jellyfin.core.model.ScreensaverPreferences
import app.solstice.jellyfin.core.model.SearchPreferences
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.SubtitleStyleConfig
import app.solstice.jellyfin.core.model.SystemPreferences
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.DiagnosticsRepository
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val homeRepository: HomeRepository,
    private val seerrRepository: SeerrRepository,
    private val diagnosticsRepository: DiagnosticsRepository,
) : ViewModel() {

    private data class TransientState(
        val removedNextUp: List<app.solstice.jellyfin.core.model.RemovedNextUpEntry> = emptyList(),
        val isLoadingRemovedNextUp: Boolean = false,
        val isSavingSeerr: Boolean = false,
        val seerrStatusMessage: String? = null,
        val seerrStatusIsError: Boolean = false,
        val isSubmittingQuickConnect: Boolean = false,
        val quickConnectFeedback: String? = null,
        val quickConnectFeedbackIsError: Boolean = false,
        val isCheckingUpdate: Boolean = false,
        val updateRelease: app.solstice.jellyfin.core.model.AppUpdateRelease? = null,
        val updateStatusMessage: String? = null,
        val updateStatusIsError: Boolean = false,
        val isClearingCache: Boolean = false,
        val banner: SettingsBanner? = null,
    )

    private val transientState = MutableStateFlow(TransientState())

    private val coreStreams = combine(
        settingsRepository.preferences,
        authRepository.sessionState,
        authRepository.savedServers,
        homeRepository.observeLibraries(),
        seerrRepository.config,
    ) { prefs, session, servers, libraries, seerr ->
        CoreSnapshot(prefs, session, servers, libraries, seerr)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        coreStreams,
        transientState,
    ) { core, transient ->
        val mergedSeerr = if (core.seerr.serverUrl.isNotBlank() || core.seerr.enabled) {
            core.seerr
        } else {
            core.preferences.seerr
        }
        SettingsUiState(
            preferences = core.preferences,
            sessionState = core.sessionState,
            savedServers = core.savedServers,
            libraries = core.libraries.sortedBy { it.sortOrder },
            removedNextUp = transient.removedNextUp,
            isLoadingRemovedNextUp = transient.isLoadingRemovedNextUp,
            seerrConfig = mergedSeerr,
            isSavingSeerr = transient.isSavingSeerr,
            seerrStatusMessage = transient.seerrStatusMessage,
            seerrStatusIsError = transient.seerrStatusIsError,
            isSubmittingQuickConnect = transient.isSubmittingQuickConnect,
            quickConnectFeedback = transient.quickConnectFeedback,
            quickConnectFeedbackIsError = transient.quickConnectFeedbackIsError,
            isCheckingUpdate = transient.isCheckingUpdate,
            updateRelease = transient.updateRelease,
            updateStatusMessage = transient.updateStatusMessage,
            updateStatusIsError = transient.updateStatusIsError,
            isClearingCache = transient.isClearingCache,
            banner = transient.banner,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState(),
    )

    init {
        refreshRemovedNextUp()
    }

    fun dismissBanner() {
        transientState.update { it.copy(banner = null) }
    }

    private fun showBanner(message: String, isError: Boolean = false) {
        transientState.update { it.copy(banner = SettingsBanner(message, isError)) }
    }

    // --- Preference Mutators ---

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch {
            settingsRepository.updatePreferences(transform)
        }
    }

    fun updateAppearance(transform: (AppearancePreferences) -> AppearancePreferences) {
        updatePreferences { prefs -> prefs.copy(appearance = transform(prefs.appearance)) }
    }

    fun updateCardBadges(transform: (CardBadgeConfig) -> CardBadgeConfig) {
        updateAppearance { app -> app.copy(cardBadgeConfig = transform(app.cardBadgeConfig)) }
    }

    fun updateHome(transform: (HomePreferences) -> HomePreferences) {
        updatePreferences { prefs -> prefs.copy(home = transform(prefs.home)) }
    }

    fun updatePlayback(transform: (PlaybackPreferences) -> PlaybackPreferences) {
        updatePreferences { prefs -> prefs.copy(playback = transform(prefs.playback)) }
    }

    fun updateExoOverrides(transform: (ExoPlayerOverrides) -> ExoPlayerOverrides) {
        updatePreferences { prefs ->
            val updatedExo = transform(prefs.playback.exoPlayerOverrides)
            val updatedExp = if (updatedExo.downmixStereo || !updatedExo.ac3Supported) {
                prefs.experimental.copy(preferAc3Surround = false)
            } else {
                prefs.experimental
            }
            prefs.copy(
                playback = prefs.playback.copy(exoPlayerOverrides = updatedExo),
                experimental = updatedExp,
            )
        }
    }

    fun updateRefreshRateMode(mode: RefreshRateSwitchMode) {
        updatePlayback { playback ->
            playback.copy(
                refreshRateSwitchMode = mode,
                resolutionSwitching = if (mode == RefreshRateSwitchMode.OFF) false else playback.resolutionSwitching,
            )
        }
    }

    fun updateResolutionSwitching(enabled: Boolean) {
        updatePlayback { playback ->
            playback.copy(
                resolutionSwitching = enabled,
                refreshRateSwitchMode = if (enabled && playback.refreshRateSwitchMode == RefreshRateSwitchMode.OFF) {
                    RefreshRateSwitchMode.ON
                } else {
                    playback.refreshRateSwitchMode
                },
            )
        }
    }

    fun setForceSdr(forceSdr: Boolean) {
        val target = if (forceSdr) HdrOverrideMode.FORCE_DISABLE else HdrOverrideMode.AUTO
        updateExoOverrides { exo ->
            exo.copy(
                hdr10Override = target,
                hdr10PlusOverride = target,
                doviProfile5Override = target,
                doviProfile7Override = target,
                doviProfile8Override = target,
            )
        }
        showBanner(
            if (forceSdr) "Forced SDR output (all HDR & Dolby Vision formats disabled)"
            else "Restored all HDR & Dolby Vision overrides to Auto",
        )
    }

    fun updateMpv(transform: (MpvPreferences) -> MpvPreferences) {
        updatePlayback { playback -> playback.copy(mpv = transform(playback.mpv)) }
    }

    fun updateSkipSegment(type: MediaSegmentType, behavior: SkipSegmentBehavior) {
        updatePlayback { playback ->
            val current = playback.skipSegments
            val updated = when (type) {
                MediaSegmentType.INTRO -> current.copy(intro = behavior)
                MediaSegmentType.OUTRO -> current.copy(outro = behavior)
                MediaSegmentType.RECAP -> current.copy(recap = behavior)
                MediaSegmentType.PREVIEW -> current.copy(preview = behavior)
                MediaSegmentType.COMMERCIAL -> current.copy(commercial = behavior)
                MediaSegmentType.UNKNOWN -> current
            }
            playback.copy(skipSegments = updated)
        }
    }

    fun applySkipPreset(
        intro: SkipSegmentBehavior,
        outro: SkipSegmentBehavior,
        recap: SkipSegmentBehavior,
        preview: SkipSegmentBehavior,
        commercial: SkipSegmentBehavior,
        label: String,
    ) {
        updatePlayback { playback ->
            playback.copy(
                skipSegments = playback.skipSegments.copy(
                    intro = intro,
                    outro = outro,
                    recap = recap,
                    preview = preview,
                    commercial = commercial,
                ),
            )
        }
        showBanner("Applied skip preset: $label")
    }

    fun updateSubtitleStyle(isHdr: Boolean, transform: (SubtitleStyleConfig) -> SubtitleStyleConfig) {
        updatePreferences { prefs ->
            if (isHdr) {
                prefs.copy(hdrSubtitleStyle = transform(prefs.hdrSubtitleStyle))
            } else {
                prefs.copy(subtitleStyle = transform(prefs.subtitleStyle))
            }
        }
    }

    fun setSeparateHdrSubtitleStyle(enabled: Boolean) {
        updatePreferences { prefs ->
            prefs.copy(
                subtitleStyle = prefs.subtitleStyle.copy(useSeparateHdrStyle = enabled),
                hdrSubtitleStyle = prefs.hdrSubtitleStyle.copy(useSeparateHdrStyle = enabled),
            )
        }
    }

    fun resetSubtitleStyle(isHdr: Boolean) {
        viewModelScope.launch {
            settingsRepository.resetSubtitleStyle(isHdr)
            showBanner(if (isHdr) "Reset HDR subtitle style to defaults" else "Reset SDR subtitle style to defaults")
        }
    }

    fun updateLiveTv(transform: (EpgPreferences) -> EpgPreferences) {
        updatePreferences { prefs -> prefs.copy(liveTv = transform(prefs.liveTv)) }
    }

    fun updateScreensaver(transform: (ScreensaverPreferences) -> ScreensaverPreferences) {
        updatePreferences { prefs -> prefs.copy(screensaver = transform(prefs.screensaver)) }
    }

    fun updateExperimental(transform: (ExperimentalPreferences) -> ExperimentalPreferences) {
        updatePreferences { prefs -> prefs.copy(experimental = transform(prefs.experimental)) }
    }

    fun updateSystem(transform: (SystemPreferences) -> SystemPreferences) {
        updatePreferences { prefs -> prefs.copy(system = transform(prefs.system)) }
    }

    fun updateMusic(transform: (MusicPreferences) -> MusicPreferences) {
        updatePreferences { prefs -> prefs.copy(music = transform(prefs.music)) }
    }

    fun updatePhoto(transform: (PhotoPreferences) -> PhotoPreferences) {
        updatePreferences { prefs -> prefs.copy(photo = transform(prefs.photo)) }
    }

    fun updateSearch(transform: (SearchPreferences) -> SearchPreferences) {
        updatePreferences { prefs -> prefs.copy(search = transform(prefs.search)) }
    }

    // --- Home & Libraries ---

    fun updateHomeSyncSource(source: HomeSyncSource) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(home = prefs.home.copy(syncSource = source))
            }
            val currentRows = homeRepository.observeHomeRowSpecs().first()
            when (val result = homeRepository.saveHomeRowSpecs(currentRows, source)) {
                is AppResult.Success -> showBanner("Home sync source set to ${source.displayLabel()}")
                is AppResult.Error -> showBanner(result.message, isError = true)
            }
        }
    }

    fun toggleLibraryPinned(libraryId: String) {
        val current = uiState.value.libraries
        if (current.isEmpty()) return
        val updated = current.mapIndexed { idx, lib ->
            if (lib.id == libraryId) lib.copy(isPinned = !lib.isPinned, sortOrder = idx) else lib.copy(sortOrder = idx)
        }
        persistLibraryPins(updated)
    }

    fun moveLibrary(libraryId: String, delta: Int) {
        val current = uiState.value.libraries.toMutableList()
        val index = current.indexOfFirst { it.id == libraryId }
        val targetIndex = (index + delta).coerceIn(0, current.lastIndex.coerceAtLeast(0))
        if (index == -1 || index == targetIndex) return
        val moved = current.removeAt(index)
        current.add(targetIndex, moved)
        val reindexed = current.mapIndexed { idx, lib -> lib.copy(sortOrder = idx) }
        persistLibraryPins(reindexed)
    }

    private fun persistLibraryPins(updated: List<LibraryInfo>) {
        viewModelScope.launch {
            settingsRepository.updatePreferences { prefs ->
                prefs.copy(
                    appearance = prefs.appearance.copy(
                        pinnedLibraryIds = updated.filter { it.isPinned }.map { it.id },
                    ),
                )
            }
            when (val res = homeRepository.updateLibraryPins(updated)) {
                is AppResult.Success -> Unit
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    fun refreshRemovedNextUp() {
        viewModelScope.launch {
            transientState.update { it.copy(isLoadingRemovedNextUp = true) }
            when (val res = homeRepository.getRemovedNextUp()) {
                is AppResult.Success -> {
                    transientState.update {
                        it.copy(removedNextUp = res.data, isLoadingRemovedNextUp = false)
                    }
                }
                is AppResult.Error -> {
                    transientState.update { it.copy(isLoadingRemovedNextUp = false) }
                }
            }
        }
    }

    fun restoreToNextUp(seriesId: String, seriesName: String) {
        viewModelScope.launch {
            when (val res = homeRepository.restoreToNextUp(seriesId)) {
                is AppResult.Success -> {
                    transientState.update { state ->
                        state.copy(
                            removedNextUp = state.removedNextUp.filterNot { it.seriesId == seriesId },
                            banner = SettingsBanner("Restored \"$seriesName\" to Next Up"),
                        )
                    }
                }
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    // --- Accounts, Security & Quick Connect ---

    fun clearQuickConnectFeedback() {
        transientState.update { it.copy(quickConnectFeedback = null, quickConnectFeedbackIsError = false) }
    }

    fun authorizeQuickConnect(code: String) {
        val cleaned = code.filter { it.isDigit() }
        if (cleaned.length < 4) {
            transientState.update {
                it.copy(
                    quickConnectFeedback = "Enter the 6-digit Quick Connect code shown on the other device.",
                    quickConnectFeedbackIsError = true,
                )
            }
            return
        }
        viewModelScope.launch {
            transientState.update {
                it.copy(isSubmittingQuickConnect = true, quickConnectFeedback = null, quickConnectFeedbackIsError = false)
            }
            when (val res = authRepository.authorizeQuickConnect(cleaned)) {
                is AppResult.Success -> {
                    if (res.data) {
                        transientState.update {
                            it.copy(
                                isSubmittingQuickConnect = false,
                                quickConnectFeedback = "Device authorized! The remote device will sign in shortly.",
                                quickConnectFeedbackIsError = false,
                                banner = SettingsBanner("Quick Connect code $cleaned authorized"),
                            )
                        }
                    } else {
                        transientState.update {
                            it.copy(
                                isSubmittingQuickConnect = false,
                                quickConnectFeedback = "Server rejected code $cleaned. Double-check the digits and try again.",
                                quickConnectFeedbackIsError = true,
                            )
                        }
                    }
                }
                is AppResult.Error -> {
                    transientState.update {
                        it.copy(
                            isSubmittingQuickConnect = false,
                            quickConnectFeedback = res.message,
                            quickConnectFeedbackIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun setProfilePin(pin: String?) {
        val user = uiState.value.activeUser ?: return
        viewModelScope.launch {
            when (val res = authRepository.setUserPin(user.id, pin)) {
                is AppResult.Success -> showBanner(
                    if (pin.isNullOrBlank()) "Profile PIN removed for ${user.name}"
                    else "Profile PIN updated for ${user.name}",
                )
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    fun setRequireLogin(requireLogin: Boolean) {
        val user = uiState.value.activeUser ?: return
        viewModelScope.launch {
            when (val res = authRepository.setRequireLogin(user.id, requireLogin)) {
                is AppResult.Success -> showBanner(
                    if (requireLogin) "Server login will be required on next profile switch"
                    else "Saved login enabled for ${user.name}",
                )
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    fun updateUserLocale(localeTag: String?) {
        val user = uiState.value.activeUser
        viewModelScope.launch {
            if (user != null) {
                when (val res = authRepository.updateUserLocale(user.id, localeTag)) {
                    is AppResult.Success -> showBanner(
                        "UI language set to ${localeTag ?: "System Default"}",
                    )
                    is AppResult.Error -> showBanner(res.message, isError = true)
                }
            } else {
                showBanner("UI language set to ${localeTag ?: "System Default"}")
            }
        }
    }

    fun updateUserLanguageOverrides(transform: (UserProfileLanguageOverrides) -> UserProfileLanguageOverrides) {
        val user = uiState.value.activeUser ?: return
        val updated = transform(user.languageOverrides)
        viewModelScope.launch {
            when (val res = authRepository.updateUserLanguageOverrides(user.id, updated)) {
                is AppResult.Success -> showBanner("Saved profile audio & subtitle overrides")
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    fun signOutOrExitDemo(onComplete: () -> Unit) {
        viewModelScope.launch {
            val wasDemo = uiState.value.isDemoMode
            when (val res = authRepository.signOut()) {
                is AppResult.Success -> {
                    if (wasDemo) {
                        settingsRepository.updatePreferences { prefs ->
                            prefs.copy(system = prefs.system.copy(demoModeEnabled = false))
                        }
                    }
                    showBanner(if (wasDemo) "Exited Demo Cinema" else "Signed out successfully")
                    onComplete()
                }
                is AppResult.Error -> showBanner(res.message, isError = true)
            }
        }
    }

    // --- Seerr / Jellyseerr ---

    fun updateSeerrLocalFlags(transform: (SeerrConfig) -> SeerrConfig) {
        updatePreferences { prefs -> prefs.copy(seerr = transform(prefs.seerr)) }
    }

    fun testAndSaveSeerr(
        serverUrl: String,
        authMode: SeerrAuthMode,
        usernameOrEmail: String,
        passwordOrApiKey: String,
        pluginManaged: Boolean,
        cacheImagesProxy: Boolean,
    ) {
        val normalizedUrl = serverUrl.trim().trimEnd('/')
        if (authMode != SeerrAuthMode.COMPANION_PLUGIN && normalizedUrl.isBlank()) {
            transientState.update {
                it.copy(
                    seerrStatusMessage = "Please enter your Seerr / Jellyseerr server URL.",
                    seerrStatusIsError = true,
                )
            }
            return
        }

        viewModelScope.launch {
            transientState.update {
                it.copy(isSavingSeerr = true, seerrStatusMessage = null, seerrStatusIsError = false)
            }

            if (authMode == SeerrAuthMode.COMPANION_PLUGIN) {
                settingsRepository.updatePreferences { prefs ->
                    prefs.copy(
                        seerr = prefs.seerr.copy(
                            enabled = true,
                            serverUrl = normalizedUrl.ifBlank { prefs.seerr.serverUrl },
                            authMode = SeerrAuthMode.COMPANION_PLUGIN,
                            isPluginManaged = true,
                            cacheImagesProxy = cacheImagesProxy,
                        ),
                    )
                }
                transientState.update {
                    it.copy(
                        isSavingSeerr = false,
                        seerrStatusMessage = "Companion Plugin Auto-Sync enabled. Seerr settings will sync from your Jellyfin server.",
                        seerrStatusIsError = false,
                        banner = SettingsBanner("Seerr Companion Plugin auto-sync saved"),
                    )
                }
                return@launch
            }

            val result = when (authMode) {
                SeerrAuthMode.API_KEY ->
                    seerrRepository.configureWithApiKey(normalizedUrl, passwordOrApiKey.trim())
                SeerrAuthMode.LOCAL ->
                    seerrRepository.configureWithLocalLogin(normalizedUrl, usernameOrEmail.trim(), passwordOrApiKey)
                SeerrAuthMode.JELLYFIN ->
                    seerrRepository.configureWithJellyfinLogin(normalizedUrl, usernameOrEmail.trim(), passwordOrApiKey)
                SeerrAuthMode.COMPANION_PLUGIN -> AppResult.Success(uiState.value.seerrConfig)
            }

            when (result) {
                is AppResult.Success -> {
                    val savedConfig = result.data.copy(
                        enabled = true,
                        isPluginManaged = pluginManaged,
                        cacheImagesProxy = cacheImagesProxy,
                    )
                    settingsRepository.updatePreferences { prefs -> prefs.copy(seerr = savedConfig) }
                    transientState.update {
                        it.copy(
                            isSavingSeerr = false,
                            seerrStatusMessage = "Connected to ${savedConfig.serverUrl} (${authMode.displayLabel()})",
                            seerrStatusIsError = false,
                            banner = SettingsBanner("Seerr connection verified and saved"),
                        )
                    }
                }
                is AppResult.Error -> {
                    transientState.update {
                        it.copy(
                            isSavingSeerr = false,
                            seerrStatusMessage = result.message,
                            seerrStatusIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun disconnectSeerr() {
        viewModelScope.launch {
            transientState.update { it.copy(isSavingSeerr = true) }
            when (val res = seerrRepository.disconnect()) {
                is AppResult.Success -> {
                    settingsRepository.updatePreferences { prefs ->
                        prefs.copy(seerr = SeerrConfig())
                    }
                    transientState.update {
                        it.copy(
                            isSavingSeerr = false,
                            seerrStatusMessage = "Disconnected from Seerr / Jellyseerr.",
                            seerrStatusIsError = false,
                            banner = SettingsBanner("Seerr integration disconnected"),
                        )
                    }
                }
                is AppResult.Error -> {
                    transientState.update {
                        it.copy(
                            isSavingSeerr = false,
                            seerrStatusMessage = res.message,
                            seerrStatusIsError = true,
                        )
                    }
                }
            }
        }
    }

    // --- System, Updates & Cache ---

    fun checkForUpdates() {
        viewModelScope.launch {
            transientState.update {
                it.copy(
                    isCheckingUpdate = true,
                    updateStatusMessage = null,
                    updateStatusIsError = false,
                )
            }
            when (val res = diagnosticsRepository.checkForAppUpdate()) {
                is AppResult.Success -> {
                    val release = res.data
                    transientState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateRelease = release,
                            updateStatusMessage = when {
                                release == null -> "You are running the latest release of Solstice."
                                release.isNewerThanInstalled -> "New Solstice release ${release.versionTag} is available!"
                                else -> "Solstice ${release.versionTag} is up to date."
                            },
                            updateStatusIsError = false,
                        )
                    }
                }
                is AppResult.Error -> {
                    transientState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = res.message,
                            updateStatusIsError = true,
                        )
                    }
                }
            }
        }
    }

    fun clearImageAndMetadataCache() {
        viewModelScope.launch {
            transientState.update { it.copy(isClearingCache = true) }
            AmbientGlowExtractor.clearCache()
            when (val res = settingsRepository.clearImageCache()) {
                is AppResult.Success -> {
                    transientState.update {
                        it.copy(
                            isClearingCache = false,
                            banner = SettingsBanner("Image, palette & metadata caches cleared"),
                        )
                    }
                }
                is AppResult.Error -> {
                    transientState.update {
                        it.copy(
                            isClearingCache = false,
                            banner = SettingsBanner(res.message, isError = true),
                        )
                    }
                }
            }
        }
    }

    fun resetPreferencesToDefaults() {
        viewModelScope.launch {
            val preserveDemo = uiState.value.preferences.system.demoModeEnabled
            settingsRepository.updatePreferences {
                AppPreferences(
                    system = SystemPreferences(demoModeEnabled = preserveDemo),
                )
            }
            showBanner("All preferences restored to Solstice defaults")
        }
    }

    private data class CoreSnapshot(
        val preferences: AppPreferences,
        val sessionState: app.solstice.jellyfin.core.model.SessionState,
        val savedServers: List<app.solstice.jellyfin.core.model.ServerConnection>,
        val libraries: List<LibraryInfo>,
        val seerr: SeerrConfig,
    )
}

fun HomeSyncSource.displayLabel(): String = when (this) {
    HomeSyncSource.LOCAL -> "Local Device"
    HomeSyncSource.SERVER_PROFILE -> "Jellyfin Server Profile"
    HomeSyncSource.PLUGIN -> "Companion Plugin"
    HomeSyncSource.WEB_CONFIG -> "Jellyfin Web Config"
    HomeSyncSource.DEFAULT -> "Solstice Default"
}

fun SeerrAuthMode.displayLabel(): String = when (this) {
    SeerrAuthMode.JELLYFIN -> "Jellyfin Account"
    SeerrAuthMode.LOCAL -> "Local Seerr Login"
    SeerrAuthMode.API_KEY -> "API Key"
    SeerrAuthMode.COMPANION_PLUGIN -> "Companion Plugin"
}
