package app.solstice.jellyfin.feature.livetv

import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppResult
import app.solstice.jellyfin.core.model.EpgGridData
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.repository.LiveTvRepository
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LiveTvViewModelTest {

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
    fun normalizeAndFillEpgGaps_fillsLeadingMiddleAndTrailingScheduleGaps() {
        val channel = TvChannel(id = "ch1", number = "5.1", name = "Solstice Cinema HD")
        val start = 1_700_000_000_000L
        val halfHour = LiveTvUiState.HALF_HOUR_MS
        val prog1 = TvProgram(
            id = "p1",
            channelId = "ch1",
            title = "Evening Movie",
            startEpochMs = start + halfHour,
            endEpochMs = start + halfHour * 3,
            primaryCategory = ProgramCategory.MOVIE,
        )
        val prog2 = TvProgram(
            id = "p2",
            channelId = "ch1",
            title = "Late News",
            startEpochMs = start + halfHour * 5,
            endEpochMs = start + halfHour * 6,
            primaryCategory = ProgramCategory.NEWS,
        )

        val filled = normalizeAndFillEpgGaps(
            channel = channel,
            rawPrograms = listOf(prog1, prog2),
            windowStartEpochMs = start,
            windowEndEpochMs = start + halfHour * 8,
        )

        assertEquals(start, filled.first().startEpochMs)
        assertEquals(start + halfHour * 8, filled.last().endEpochMs)
        assertTrue(filled.first().isPlaceholderGap)
        assertTrue(filled.any { it.id == "p1" && !it.isPlaceholderGap })
        assertTrue(filled.any { it.id == "p2" && !it.isPlaceholderGap })
        for (i in 0 until filled.lastIndex) {
            assertEquals(filled[i].endEpochMs, filled[i + 1].startEpochMs)
        }
    }

    @Test
    fun viewModel_filtersChannels_schedulesAndCancelsTimers_andDeletesRecording() = runTest {
        val now = alignToHalfHourFloor(System.currentTimeMillis())
        val ch1 = TvChannel(id = "ch1", number = "2", name = "Sports HD", isFavorite = true)
        val ch2 = TvChannel(id = "ch2", number = "4", name = "Classic SD", isFavorite = false)
        val prog = TvProgram(
            id = "p-sport",
            channelId = "ch1",
            title = "Championship Final",
            startEpochMs = now,
            endEpochMs = now + 3_600_000L,
            primaryCategory = ProgramCategory.SPORTS,
            isSports = true,
            isLive = true,
        )
        val recording = RecordingItem(id = "rec-1", name = "Recorded Match", canDelete = true)

        val liveRepo = mockk<LiveTvRepository>(relaxed = true)
        val settingsRepo = mockk<SettingsRepository>(relaxed = true)
        val detailsRepo = mockk<MediaDetailsRepository>(relaxed = true)

        every { settingsRepo.preferences } returns flowOf(AppPreferences())
        coEvery { liveRepo.getEpgGrid(any(), any(), any(), any()) } returns AppResult.Success(
            EpgGridData(
                channels = listOf(ch2, ch1),
                programsByChannelId = mapOf("ch1" to listOf(prog), "ch2" to emptyList()),
                windowStartEpochMs = now,
                windowEndEpochMs = now + LiveTvUiState.EPG_WINDOW_DURATION_MS,
                totalChannelCount = 2,
            ),
        )
        coEvery { liveRepo.getOnNowPrograms() } returns AppResult.Success(listOf(prog))
        coEvery { liveRepo.getScheduledTimers() } returns AppResult.Success(emptyList())
        coEvery { liveRepo.getSeriesTimers() } returns AppResult.Success(emptyList())
        coEvery { liveRepo.getRecordingFolders() } returns AppResult.Success(emptyList())
        coEvery { liveRepo.getRecordings(any()) } returns AppResult.Success(listOf(recording))
        coEvery { liveRepo.scheduleProgramRecording("p-sport") } returns AppResult.Success(
            RecordingTimer(
                id = "t-1",
                programId = "p-sport",
                channelId = "ch1",
                name = "Championship Final",
                startEpochMs = now,
                endEpochMs = now + 3_600_000L,
            ),
        )
        coEvery { liveRepo.scheduleSeriesRecording("p-sport") } returns AppResult.Success(
            SeriesTimer(id = "st-1", name = "Championship Series", channelId = "ch1"),
        )
        coEvery { liveRepo.cancelTimer("t-1") } returns AppResult.Success(Unit)
        coEvery { detailsRepo.deleteItem("rec-1") } returns AppResult.Success(Unit)

        val vm = LiveTvViewModel(liveRepo, settingsRepo, detailsRepo)
        advanceUntilIdle()

        // Favorite channel sorted first by default
        assertEquals("ch1", vm.uiState.value.visibleChannels.first().id)

        // HD + Category filters
        vm.toggleHdFilter()
        assertEquals(listOf("ch1"), vm.uiState.value.visibleChannels.map { it.id })
        vm.selectCategoryFilter(ProgramCategory.SPORTS)
        assertEquals(1, vm.uiState.value.visibleChannels.size)
        vm.clearAllFilters()
        assertEquals(2, vm.uiState.value.visibleChannels.size)

        // Focus program on ch1, then Record Once + Cancel Timer
        vm.focusProgram(prog, ch1)
        vm.scheduleRecordOnce(prog)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.scheduledTimers.size)
        assertEquals("t-1", vm.uiState.value.focusedProgram?.program?.timerId)

        vm.cancelTimer("t-1")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.scheduledTimers.isEmpty())
        assertNull(vm.uiState.value.focusedProgram?.program?.timerId)

        // Record Series (mock returns updated list on refreshTimers)
        val seriesTimer = SeriesTimer(id = "st-1", name = "Championship Series", channelId = "ch1")
        coEvery { liveRepo.getSeriesTimers() } returns AppResult.Success(listOf(seriesTimer))
        vm.scheduleRecordSeries(prog)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.seriesTimers.size)

        // Delete Recording flow
        vm.requestDeleteRecording(recording)
        vm.confirmDeleteRecording()
        advanceUntilIdle()
        assertFalse(vm.uiState.value.recordings.any { it.id == "rec-1" })
        coVerify(exactly = 1) { detailsRepo.deleteItem("rec-1") }
    }
}
