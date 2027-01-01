package app.solstice.jellyfin.feature.discover

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrMediaDetails
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrQualityProfile
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRequestPayload
import app.solstice.jellyfin.core.model.SeerrRootFolder
import app.solstice.jellyfin.core.model.SeerrSeasonInfo
import app.solstice.jellyfin.core.model.repository.SeerrRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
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
class DiscoverAndSeerrViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val prefsFlow = MutableStateFlow(AppPreferences())
    private val seerrConfigFlow = MutableStateFlow(
        SeerrConfig(enabled = true, serverUrl = "https://seerr.local"),
    )

    private lateinit var seerrRepository: SeerrRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        seerrRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        every { settingsRepository.preferences } returns prefsFlow
        every { seerrRepository.config } returns seerrConfigFlow

        coEvery { seerrRepository.getTrending(1) } returns AppResult.Success(
            PagedResult(
                items = listOf(
                    SeerrMediaItem(
                        tmdbId = 101,
                        mediaType = SeerrMediaType.MOVIE,
                        title = "Interstellar",
                        status = SeerrAvailabilityStatus.AVAILABLE,
                    ),
                    SeerrMediaItem(
                        tmdbId = 102,
                        mediaType = SeerrMediaType.TV,
                        title = "Silo",
                        status = SeerrAvailabilityStatus.UNKNOWN,
                    ),
                ),
                totalCount = 2,
            ),
        )
        coEvery { seerrRepository.getRequests(1) } returns AppResult.Success(
            PagedResult(
                items = listOf(
                    SeerrRequest(
                        id = 55,
                        tmdbId = 102,
                        mediaType = SeerrMediaType.TV,
                        title = "Silo",
                        canCancel = true,
                    ),
                ),
                totalCount = 1,
            ),
        )
        coEvery { seerrRepository.cancelRequest(55) } returns AppResult.Success(Unit)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `discover viewmodel loads trending items, filters availability, and cancels requests`() = runTest {
        val vm = DiscoverViewModel(seerrRepository, settingsRepository)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.visibleItems.size)

        vm.selectAvailabilityFilter(DiscoverAvailabilityFilter.REQUESTABLE)
        assertEquals(1, vm.uiState.value.visibleItems.size)
        assertEquals("Silo", vm.uiState.value.visibleItems.first().title)

        vm.selectTab(DiscoverHubTab.MY_REQUESTS)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.requests.size)

        vm.cancelRequest(55, "Silo")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.requests.isEmpty())
    }

    @Test
    fun `seerr detail viewmodel loads arr servers, submits advanced request, and toggles blocklist`() = runTest {
        val details = SeerrMediaDetails(
            item = SeerrMediaItem(tmdbId = 102, mediaType = SeerrMediaType.TV, title = "Silo"),
            seasons = listOf(SeerrSeasonInfo(seasonNumber = 1, name = "Season 1", episodeCount = 10)),
            canRequest = true,
            canRequest4k = true,
            canRequestAdvanced = true,
        )
        val arrServers = listOf(
            SeerrArrServer(
                id = 1,
                name = "Sonarr 4K",
                is4k = true,
                qualityProfiles = listOf(SeerrQualityProfile(7, "Ultra-HD")),
                rootFolders = listOf(SeerrRootFolder(1, "/tv-4k", 500_000_000_000L)),
            ),
        )
        coEvery { seerrRepository.getMediaDetails(102, SeerrMediaType.TV) } returns AppResult.Success(details)
        coEvery { seerrRepository.getArrServers(SeerrMediaType.TV) } returns AppResult.Success(arrServers)
        coEvery { seerrRepository.submitRequest(any()) } returns AppResult.Success(
            SeerrRequest(id = 77, tmdbId = 102, mediaType = SeerrMediaType.TV, title = "Silo", is4k = true),
        )
        coEvery { seerrRepository.toggleBlocklist(102, SeerrMediaType.TV, true) } returns AppResult.Success(Unit)

        val vm = SeerrDetailViewModel(seerrRepository, settingsRepository)
        vm.load(102, SeerrMediaType.TV)
        advanceUntilIdle()

        assertEquals("Silo", vm.uiState.value.details?.item?.title)
        assertEquals(1, vm.uiState.value.arrServers.size)

        val payload = SeerrRequestPayload(
            tmdbId = 102,
            mediaType = SeerrMediaType.TV,
            is4k = true,
            seasons = listOf(1),
            serverId = 1,
            profileId = 7,
            rootFolder = "/tv-4k",
        )
        vm.submitRequest(payload)
        vm.toggleBlocklist()
        advanceUntilIdle()

        coVerify { seerrRepository.submitRequest(payload) }
        coVerify { seerrRepository.toggleBlocklist(102, SeerrMediaType.TV, true) }
    }
}
