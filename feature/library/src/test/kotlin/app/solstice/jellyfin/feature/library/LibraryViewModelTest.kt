package app.solstice.jellyfin.feature.library

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.LibraryFilter
import app.solstice.jellyfin.core.model.LibraryFilterOptions
import app.solstice.jellyfin.core.model.LibrarySortField
import app.solstice.jellyfin.core.model.LibrarySortOption
import app.solstice.jellyfin.core.model.LibraryTab
import app.solstice.jellyfin.core.model.LibraryViewOptions
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SortDirection
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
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

class LibraryViewModelTest {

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
    fun initialize_loadsMoviesTabsAndItems_andAlphaJumpFindsLocalPrefix() = runTest {
        val sampleItems = listOf(
            MediaItem(id = "1", name = "Arrival", type = MediaType.MOVIE),
            MediaItem(id = "2", name = "Blade Runner 2049", type = MediaType.MOVIE),
            MediaItem(id = "3", name = "Dune: Part Two", type = MediaType.MOVIE),
        )
        val libraryRepo = mockk<LibraryRepository>(relaxed = true)
        val detailsRepo = mockk<MediaDetailsRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)

        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        every { libraryRepo.observeViewOptions("movies-1") } returns flowOf(LibraryViewOptions())
        coEvery { libraryRepo.getRememberedTab("movies-1") } returns null
        coEvery { libraryRepo.getFilterOptions("movies-1") } returns AppResult.Success(LibraryFilterOptions(genres = listOf("Sci-Fi")))
        coEvery {
            libraryRepo.getLibraryItems(
                libraryId = any(),
                collectionType = any(),
                itemTypes = any(),
                sort = any(),
                filter = any(),
                startIndex = any(),
                limit = any(),
            )
        } returns AppResult.Success(PagedResult(items = sampleItems, totalCount = 3))

        val vm = LibraryViewModel(libraryRepo, detailsRepo, settingsRepo)
        vm.initialize("movies-1", "movies", null, "Movies")
        advanceUntilIdle()

        assertEquals(LibraryTab.LIBRARY, vm.uiState.value.selectedTab)
        assertEquals(3, vm.uiState.value.items.size)
        assertTrue(LibraryTab.COLLECTIONS in vm.uiState.value.availableTabs)

        vm.jumpToLetter('D')
        assertEquals(2, vm.uiState.value.scrollToIndex)

        vm.updateSort(LibrarySortOption(LibrarySortField.COMMUNITY_RATING, SortDirection.DESCENDING))
        advanceUntilIdle()
        assertEquals(LibrarySortField.COMMUNITY_RATING, vm.uiState.value.sort.field)
        coVerify(atLeast = 2) {
            libraryRepo.getLibraryItems(
                libraryId = "movies-1",
                collectionType = "movies",
                itemTypes = any(),
                sort = any(),
                filter = any(),
                startIndex = 0,
                limit = any(),
            )
        }
    }

    @Test
    fun favoritesHub_exposesAll15WholphinTabs() {
        assertEquals(15, FavoritesTab.entries.size)
        assertEquals(16, LibrarySortField.entries.size)
    }
}
