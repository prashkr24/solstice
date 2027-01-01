package app.solstice.jellyfin.feature.search

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.repository.SearchRepository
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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class SearchViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val prefsFlow = MutableStateFlow(AppPreferences())
    private val seerrFlow = MutableStateFlow(SeerrConfig(enabled = true, serverUrl = "https://seerr.local"))

    private lateinit var searchRepository: SearchRepository
    private lateinit var seerrRepository: SeerrRepository
    private lateinit var settingsRepository: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        searchRepository = mockk(relaxed = true)
        seerrRepository = mockk(relaxed = true)
        settingsRepository = mockk(relaxed = true)

        every { settingsRepository.preferences } returns prefsFlow
        every { seerrRepository.config } returns seerrFlow
        every { searchRepository.observeRecentQueries() } returns flowOf(listOf("Dune", "Blade Runner"))
        coEvery { searchRepository.searchLocal(any(), any(), any()) } returns AppResult.Success(
            mapOf(
                MediaType.MOVIE to listOf(
                    MediaItem(id = "m1", name = "Dune: Part Two", type = MediaType.MOVIE, communityRating = 8.7f),
                    MediaItem(id = "m2", name = "Dune", type = MediaType.MOVIE, communityRating = 8.2f),
                ),
                MediaType.PERSON to listOf(
                    MediaItem(id = "p1", name = "Denis Villeneuve", type = MediaType.PERSON),
                ),
            ),
        )
        coEvery { searchRepository.searchSeerr(any(), any()) } returns AppResult.Success(
            PagedResult(
                items = listOf(
                    SeerrMediaItem(tmdbId = 693134, mediaType = SeerrMediaType.MOVIE, title = "Dune: Messiah"),
                ),
                totalCount = 1,
            ),
        )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `debounced search fetches local and Seerr results and ranks exact match first`() = runTest {
        val vm = SearchViewModel(searchRepository, seerrRepository, settingsRepository)
        advanceUntilIdle()

        vm.onQueryChanged("Dune")
        advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS + 50L)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(3, state.visibleCombinedResults.size)
        assertEquals("Dune", state.visibleCombinedResults.first().name)
        assertEquals(1, state.visibleSeerrResults.size)
        assertEquals(4, state.totalResultCount)
    }

    @Test
    fun `voice final transcript triggers query submission and saves recent history`() = runTest {
        val vm = SearchViewModel(searchRepository, seerrRepository, settingsRepository)
        advanceUntilIdle()

        vm.onVoiceListeningStarted()
        vm.onVoiceRmsChanged(0.8f)
        vm.onVoiceFinalTranscript("Dune")
        advanceUntilIdle()

        assertEquals("Dune", vm.uiState.value.query)
        assertEquals(VoiceSearchState.Idle, vm.uiState.value.voiceState)
        coVerify { searchRepository.saveRecentQuery("Dune") }
    }

    @Test
    fun `type filter narrows visible results to chosen category`() = runTest {
        val vm = SearchViewModel(searchRepository, seerrRepository, settingsRepository)
        vm.onQueryChanged("Dune")
        advanceTimeBy(SearchViewModel.SEARCH_DEBOUNCE_MS + 50L)
        advanceUntilIdle()

        vm.selectTypeFilter(SearchTypeFilter.JellyfinType(MediaType.PERSON))
        assertEquals(1, vm.uiState.value.visibleGroupedResults.size)
        assertEquals(MediaType.PERSON, vm.uiState.value.visibleGroupedResults.first().first)
        assertTrue(vm.uiState.value.visibleSeerrResults.isEmpty())
    }
}
