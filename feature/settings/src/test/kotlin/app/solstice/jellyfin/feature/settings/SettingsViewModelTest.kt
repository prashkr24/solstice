package app.solstice.jellyfin.feature.settings

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.AppUpdateRelease
import app.solstice.jellyfin.core.model.DeviceCapabilitiesReport
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.HomeSyncSource
import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.RefreshRateSwitchMode
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.SeerrAuthMode
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.SettingsSection
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.SolsticeThemePreset
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.DiagnosticsRepository
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val prefsFlow = MutableStateFlow(AppPreferences())
    private val sessionFlow = MutableStateFlow<SessionState>(
        SessionState.Authenticated(
            server = ServerConnection(id = "srv-1", name = "Living Room", url = "http://192.168.1.5:8096"),
            user = UserAccount(id = "usr-1", serverId = "srv-1", name = "Alex"),
        ),
    )
    private val serversFlow = MutableStateFlow(emptyList<ServerConnection>())
    private val seerrFlow = MutableStateFlow(SeerrConfig())

    private lateinit var settingsRepository: SettingsRepository
    private lateinit var authRepository: AuthRepository
    private lateinit var homeRepository: HomeRepository
    private lateinit var seerrRepository: SeerrRepository
    private lateinit var diagnosticsRepository: DiagnosticsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        settingsRepository = mockk(relaxed = true)
        authRepository = mockk(relaxed = true)
        homeRepository = mockk(relaxed = true)
        seerrRepository = mockk(relaxed = true)
        diagnosticsRepository = mockk(relaxed = true)

        every { settingsRepository.preferences } returns prefsFlow
        coEvery { settingsRepository.updatePreferences(any()) } answers {
            val transform = firstArg<(AppPreferences) -> AppPreferences>()
            prefsFlow.value = transform(prefsFlow.value)
        }
        every { authRepository.sessionState } returns sessionFlow
        every { authRepository.savedServers } returns serversFlow
        every { homeRepository.observeLibraries() } returns flowOf(emptyList())
        every { homeRepository.observeHomeRowSpecs() } returns flowOf(emptyList())
        coEvery { homeRepository.getRemovedNextUp() } returns AppResult.Success(
            listOf(RemovedNextUpEntry(seriesId = "s-1", seriesName = "Severance", removedAtEpochMs = 1_700_000_000_000L)),
        )
        coEvery { homeRepository.restoreToNextUp("s-1") } returns AppResult.Success(Unit)
        every { seerrRepository.config } returns seerrFlow
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `theme preset, skip segment, refresh rate and force SDR update preferences accurately`() = runTest {
        val vm = SettingsViewModel(
            settingsRepository,
            authRepository,
            homeRepository,
            seerrRepository,
            diagnosticsRepository,
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        vm.updateAppearance { it.copy(themePreset = SolsticeThemePreset.AURORA_CYAN, oledTrueBlack = true) }
        vm.updateSkipSegment(MediaSegmentType.INTRO, SkipSegmentBehavior.AUTO_SKIP)
        vm.updateResolutionSwitching(true)
        vm.setForceSdr(true)
        advanceUntilIdle()

        val prefs = vm.uiState.value.preferences
        assertEquals(SolsticeThemePreset.AURORA_CYAN, prefs.themePreset)
        assertTrue(prefs.oledTrueBlack)
        assertEquals(SkipSegmentBehavior.AUTO_SKIP, prefs.playback.skipSegments.intro)
        assertTrue(prefs.playback.resolutionSwitching)
        assertEquals(RefreshRateSwitchMode.ON, prefs.playback.refreshRateSwitchMode)
        assertEquals(HdrOverrideMode.FORCE_DISABLE, prefs.playback.exoPlayerOverrides.hdr10Override)
        assertEquals(HdrOverrideMode.FORCE_DISABLE, prefs.playback.exoPlayerOverrides.doviProfile7Override)

        collectJob.cancel()
    }

    @Test
    fun `quick connect authorization, removed next up restore, and update check update transient state`() = runTest {
        coEvery { authRepository.authorizeQuickConnect("123456") } returns AppResult.Success(true)
        coEvery { diagnosticsRepository.checkForAppUpdate() } returns AppResult.Success(
            AppUpdateRelease(
                versionTag = "v1.2.0",
                versionName = "Solstice 1.2.0",
                releaseNotesMarkdown = "- Added HDR subtitles",
                downloadUrl = "https://github.com/prashkr24/solstice/releases/tag/v1.2.0",
                isNewerThanInstalled = true,
            ),
        )
        coEvery { seerrRepository.configureWithApiKey("https://seerr.local", "secret-key") } returns AppResult.Success(
            SeerrConfig(enabled = true, serverUrl = "https://seerr.local", authMode = SeerrAuthMode.API_KEY),
        )
        coEvery { homeRepository.saveHomeRowSpecs(any(), HomeSyncSource.SERVER_PROFILE) } returns AppResult.Success(Unit)

        val vm = SettingsViewModel(
            settingsRepository,
            authRepository,
            homeRepository,
            seerrRepository,
            diagnosticsRepository,
        )
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.removedNextUp.size)

        vm.restoreToNextUp("s-1", "Severance")
        vm.authorizeQuickConnect("123456")
        vm.checkForUpdates()
        vm.testAndSaveSeerr(
            serverUrl = "https://seerr.local/",
            authMode = SeerrAuthMode.API_KEY,
            usernameOrEmail = "",
            passwordOrApiKey = "secret-key",
            pluginManaged = false,
            cacheImagesProxy = true,
        )
        vm.updateHomeSyncSource(HomeSyncSource.SERVER_PROFILE)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.removedNextUp.isEmpty())
        assertFalse(vm.uiState.value.quickConnectFeedbackIsError)
        assertEquals("v1.2.0", vm.uiState.value.updateRelease?.versionTag)
        assertEquals(HomeSyncSource.SERVER_PROFILE, vm.uiState.value.preferences.home.syncSource)
        coVerify { authRepository.authorizeQuickConnect("123456") }

        collectJob.cancel()
    }

    @Test
    fun `settings section deep links map cleanly to categories and sub focus`() {
        val hdrSubTarget = SettingsSection.HDR_SUBTITLES.toSettingsTarget()
        assertEquals(SettingsCategory.SUBTITLES, hdrSubTarget.category)
        assertEquals(SettingsSubFocus.HDR_SUBTITLES, hdrSubTarget.subFocus)

        val mpvTarget = SettingsSection.MPV.toSettingsTarget()
        assertEquals(SettingsCategory.PLAYBACK_AND_ENGINES, mpvTarget.category)
        assertEquals(SettingsSubFocus.MPV, mpvTarget.subFocus)
    }

    @Test
    fun `diagnostics viewmodel filters 500-line logs by severity and reports upload result`() = runTest {
        val logs = listOf(
            LogEntry(1L, LogSeverity.INFO, "Solstice", "Started"),
            LogEntry(2L, LogSeverity.WARN, "ExoPlayer", "Dropped 2 frames"),
            LogEntry(3L, LogSeverity.ERROR, "Network", "Timeout"),
        )
        coEvery { diagnosticsRepository.collectDeviceCapabilities() } returns DeviceCapabilitiesReport(
            appVersion = "1.0.0",
            buildType = "debug",
            deviceModel = "Pixel 9 Pro",
            androidVersion = "16",
            apiLevel = 36,
            isTvDevice = false,
        )
        every { diagnosticsRepository.observeRecentLogs(500) } returns flowOf(logs)
        coEvery { diagnosticsRepository.uploadAppLogsToServer() } returns AppResult.Success(
            LogUploadResult(success = true, serverLogFileName = "solstice-client.log", message = "Uploaded"),
        )

        val vm = DiagnosticsViewModel(diagnosticsRepository, settingsRepository)
        val collectJob = launch { vm.uiState.collect {} }
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.filteredLogs.size)
        vm.selectSeverityFilter(LogSeverity.ERROR)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredLogs.size)
        assertEquals("Network", vm.uiState.value.filteredLogs.first().tag)

        vm.uploadLogsToServer()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.uploadResult?.success == true)
        assertEquals("solstice-client.log", vm.uiState.value.uploadResult?.serverLogFileName)

        collectJob.cancel()
    }
}
