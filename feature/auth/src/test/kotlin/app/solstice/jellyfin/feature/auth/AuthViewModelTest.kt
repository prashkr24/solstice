package app.solstice.jellyfin.feature.auth

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.DiscoveredServer
import app.solstice.jellyfin.core.model.PinEntryMode
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.repository.AuthRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.cash.turbine.test
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun enterDemoModeEmitsAuthenticatedEvent() = runTest {
        val authRepo = mockk<AuthRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        every { authRepo.savedServers } returns flowOf(emptyList())
        every { authRepo.discoverLocalServers() } returns flowOf(
            DiscoveredServer(id = "lan1", name = "Living Room JF", address = "http://192.168.1.50:8096"),
        )
        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        coEvery { authRepo.enterDemoMode() } returns AppResult.Success(
            SessionState.Authenticated(
                server = ServerConnection(id = "demo", name = "Solstice Demo", url = "demo://solstice", isDemo = true),
                user = UserAccount(id = "demo_user", serverId = "demo", name = "Demo Viewer"),
                isDemo = true,
            ),
        )

        val vm = AuthViewModel(authRepo, settingsRepo)
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.discoveredServers.size)

        vm.events.test {
            vm.enterDemoMode()
            advanceUntilIdle()
            assertEquals(AuthNavEvent.Authenticated, awaitItem())
        }
    }

    @Test
    fun pinCreateRequiresMatchingConfirmation() = runTest {
        val authRepo = mockk<AuthRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        every { authRepo.savedServers } returns flowOf(emptyList())
        every { authRepo.discoverLocalServers() } returns flowOf()
        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        coEvery { authRepo.setUserPin("u1", "2468") } returns AppResult.Success(Unit)

        val vm = AuthViewModel(authRepo, settingsRepo)
        vm.resetPinFlow(PinEntryMode.CREATE)
        assertEquals(PinFlowStage.ENTER_NEW, vm.uiState.value.pinStage)

        vm.submitPin(PinEntryMode.CREATE, "s1", "u1", "2468")
        advanceUntilIdle()
        assertEquals(PinFlowStage.CONFIRM_NEW, vm.uiState.value.pinStage)

        vm.events.test {
            vm.submitPin(PinEntryMode.CREATE, "s1", "u1", "2468")
            advanceUntilIdle()
            assertEquals(AuthNavEvent.PinActionDone, awaitItem())
        }
        assertTrue(vm.uiState.value.errorMessage == null)
    }
}
