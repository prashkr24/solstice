package app.solstice.jellyfin.feature.details

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.ItemDetailsBundle
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.MediaStreamType
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.PagedResult
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.VideoRangeType
import app.solstice.jellyfin.core.model.repository.LibraryRepository
import app.solstice.jellyfin.core.model.repository.MediaDetailsRepository
import app.solstice.jellyfin.core.model.repository.MusicRepository
import app.solstice.jellyfin.core.model.repository.SeerrRepository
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

class ItemDetailViewModelTest {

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
    fun loadMovie_initializesTracksThemeSong_andPersistsPrePlaybackChoice() = runTest {
        val source = MediaSourceInfo(
            id = "src-1",
            name = "4K Remux",
            mediaStreams = listOf(
                MediaStreamInfo(index = 0, type = MediaStreamType.VIDEO, codec = "hevc", width = 3840, height = 2160, videoRangeType = VideoRangeType.DOVI_WITH_HDR10),
                MediaStreamInfo(index = 1, type = MediaStreamType.AUDIO, codec = "truehd", language = "eng", displayTitle = "English TrueHD 7.1"),
                MediaStreamInfo(index = 2, type = MediaStreamType.SUBTITLE, codec = "srt", language = "eng", displayTitle = "English SRT"),
            ),
            defaultAudioStreamIndex = 1,
            defaultSubtitleStreamIndex = 2,
        )
        val movie = MediaItem(
            id = "movie-42",
            name = "Interstellar",
            type = MediaType.MOVIE,
            mediaSources = listOf(source),
        )
        val bundle = ItemDetailsBundle(
            item = movie,
            themeSongUrls = listOf("https://server/Items/movie-42/ThemeSongs/1"),
        )

        val detailsRepo = mockk<MediaDetailsRepository>(relaxed = true)
        val libraryRepo = mockk<LibraryRepository>(relaxed = true)
        val musicRepo = mockk<MusicRepository>(relaxed = true)
        val seerrRepo = mockk<SeerrRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)

        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        every { seerrRepo.config } returns flowOf(SeerrConfig(enabled = false))
        coEvery { detailsRepo.getItemDetails("movie-42") } returns AppResult.Success(bundle)
        coEvery { detailsRepo.savePrePlaybackTrackSelection(any(), any()) } returns AppResult.Success(Unit)
        coEvery {
            libraryRepo.getLibraryItems(any(), any(), any(), any(), any(), any(), any())
        } returns AppResult.Success(PagedResult(emptyList(), 0))

        val vm = ItemDetailViewModel(detailsRepo, libraryRepo, musicRepo, seerrRepo, settingsRepo)
        vm.load("movie-42", MediaType.MOVIE)
        advanceUntilIdle()

        assertEquals("https://server/Items/movie-42/ThemeSongs/1", vm.uiState.value.activeThemeSongUrl)
        assertEquals(1, vm.uiState.value.selectedAudioStreamIndex)
        assertEquals(2, vm.uiState.value.selectedSubtitleStreamIndex)

        vm.selectSubtitleStream(null)
        advanceUntilIdle()

        assertEquals(null, vm.uiState.value.selectedSubtitleStreamIndex)
        coVerify(exactly = 1) { detailsRepo.savePrePlaybackTrackSelection("movie-42", any()) }

        val badges = buildDetailTechBadges(movie, source)
        assertTrue("4K" in badges)
        assertTrue("Dolby Vision" in badges)
        assertEquals("dQw4w9WgXcQ", extractYouTubeVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
    }
}
