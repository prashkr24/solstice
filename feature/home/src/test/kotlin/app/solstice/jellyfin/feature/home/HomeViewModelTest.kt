package app.solstice.jellyfin.feature.home

import app.cash.turbine.test
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.HomeFeedState
import app.solstice.jellyfin.core.model.HomeRowData
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.repository.HomeRepository
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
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
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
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
    fun surpriseMeEmitsOpenItemDetailEvent() = runTest {
        val sampleMovie = MediaItem(
            id = "m1",
            name = "Interstellar",
            type = MediaType.MOVIE,
            backdropImageUrl = "https://example.com/bg.jpg",
        )
        val homeRepo = mockk<HomeRepository>(relaxed = true)
        val libRepo = mockk<LibraryRepository>(relaxed = true)
        val detailsRepo = mockk<MediaDetailsRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)

        every { homeRepo.observeHomeFeed() } returns flowOf(
            HomeFeedState(
                heroItems = listOf(sampleMovie),
                rows = listOf(
                    HomeRowData(
                        spec = HomeRowSpec(id = "r1", type = HomeRowType.RECENTLY_ADDED, title = "Recently Added"),
                        items = listOf(sampleMovie),
                    ),
                ),
            ),
        )
        every { homeRepo.observeLibraries() } returns flowOf(emptyList())
        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        coEvery { homeRepo.refreshHome() } returns AppResult.Success(HomeFeedState())
        coEvery { libRepo.getRandomItem(null, any()) } returns AppResult.Success(sampleMovie)

        val vm = HomeViewModel(homeRepo, libRepo, detailsRepo, settingsRepo)
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.heroItems.size)
        assertEquals("https://example.com/bg.jpg", vm.uiState.value.focusedBackdropUrl)

        vm.events.test {
            vm.triggerSurpriseMe()
            advanceUntilIdle()
            assertEquals(HomeNavEvent.OpenItemDetail("m1", MediaType.MOVIE), awaitItem())
        }
    }
}
