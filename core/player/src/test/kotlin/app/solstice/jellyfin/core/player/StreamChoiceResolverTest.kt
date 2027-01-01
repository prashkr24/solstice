package app.solstice.jellyfin.core.player

import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.MediaStreamType
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.SubtitleSelectionMode
import app.solstice.jellyfin.core.model.TrackSelectionSource
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserProfileLanguageOverrides
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamChoiceResolverTest {

    private fun animeEpisode(
        id: String,
        seasonId: String = "season-1",
        seriesId: String = "series-anime",
        streams: List<MediaStreamInfo>,
        defaultAudioIndex: Int? = 1,
        defaultSubIndex: Int? = null,
    ): MediaItem = MediaItem(
        id = id,
        name = "Episode $id",
        type = MediaType.EPISODE,
        seasonId = seasonId,
        seriesId = seriesId,
        mediaSources = listOf(
            MediaSourceInfo(
                id = "src-$id",
                name = "1080p",
                defaultAudioStreamIndex = defaultAudioIndex,
                defaultSubtitleStreamIndex = defaultSubIndex,
                mediaStreams = streams,
            ),
        ),
    )

    @Test
    fun `three tier hierarchy prioritizes ITEM over SEASON over SERIES over USER_PROFILE`() = runTest {
        val store = InMemoryTrackPreferenceStore()
        val resolver = StreamChoiceResolver(store)

        val streams = listOf(
            MediaStreamInfo(index = 0, type = MediaStreamType.VIDEO, width = 1920, height = 1080),
            MediaStreamInfo(index = 1, type = MediaStreamType.AUDIO, language = "eng", channels = 6, isDefault = true),
            MediaStreamInfo(index = 2, type = MediaStreamType.AUDIO, language = "jpn", channels = 2),
            MediaStreamInfo(index = 3, type = MediaStreamType.SUBTITLE, language = "eng", title = "English Signs & Songs", isForced = true),
            MediaStreamInfo(index = 4, type = MediaStreamType.SUBTITLE, language = "eng", title = "English Full Dialogue"),
        )
        val ep1 = animeEpisode(id = "ep-1", streams = streams)
        val ep2 = animeEpisode(id = "ep-2", streams = streams)
        val user = UserAccount(
            id = "u1",
            serverId = "s1",
            name = "Viewer",
            languageOverrides = UserProfileLanguageOverrides(
                preferredAudioLanguage = "eng",
                preferredSubtitleLanguage = "eng",
                subtitleMode = SubtitleSelectionMode.SMART,
            ),
        )

        // Initially falls back to USER_PROFILE: English audio -> SMART mode selects forced signs/songs sub
        val initial = resolver.resolve(ep1, userAccount = user)
        assertEquals(1, initial.audioStreamIndex)
        assertEquals(TrackSelectionSource.USER_PROFILE, initial.audioSelectionSource)
        assertEquals(3, initial.subtitleStreamIndex)

        // User switches ep-1 to Japanese audio + English Full Dialogue subtitle -> saved across ITEM, SEASON, SERIES
        resolver.recordManualSelection(
            item = ep1,
            source = ep1.mediaSources.first(),
            audioStreamIndex = 2,
            subtitleStreamIndex = 4,
            subtitlesEnabled = true,
        )

        // On ep-1, Tier 1 (ITEM_SAVED) wins
        val resolvedEp1 = resolver.resolve(ep1, userAccount = user)
        assertEquals(2, resolvedEp1.audioStreamIndex)
        assertEquals(4, resolvedEp1.subtitleStreamIndex)
        assertEquals(TrackSelectionSource.ITEM_SAVED, resolvedEp1.audioSelectionSource)
        assertEquals(TrackSelectionSource.ITEM_SAVED, resolvedEp1.subtitleSelectionSource)

        // On ep-2 with shifted stream indices, Tier 2 (SEASON/SERIES fuzzy match) selects Japanese audio + Full Dialogue (NOT Signs & Songs!)
        val shiftedStreams = listOf(
            MediaStreamInfo(index = 0, type = MediaStreamType.VIDEO, width = 1920, height = 1080),
            MediaStreamInfo(index = 5, type = MediaStreamType.AUDIO, language = "en", channels = 6),
            MediaStreamInfo(index = 6, type = MediaStreamType.AUDIO, language = "ja", channels = 2),
            MediaStreamInfo(index = 7, type = MediaStreamType.SUBTITLE, language = "en", title = "Signs & Songs", isForced = true),
            MediaStreamInfo(index = 8, type = MediaStreamType.SUBTITLE, language = "en", title = "Full Dialogue"),
        )
        val ep2Shifted = animeEpisode(id = "ep-2", streams = shiftedStreams)
        val resolvedEp2 = resolver.resolve(ep2Shifted, userAccount = user)
        assertEquals(6, resolvedEp2.audioStreamIndex)
        assertEquals(8, resolvedEp2.subtitleStreamIndex)
        assertEquals(TrackSelectionSource.SERIES_RULE, resolvedEp2.audioSelectionSource)
        assertEquals(TrackSelectionSource.SERIES_RULE, resolvedEp2.subtitleSelectionSource)
    }

    @Test
    fun `smart subtitle mode enables full subtitles when audio differs from preferred language`() = runTest {
        val resolver = StreamChoiceResolver(InMemoryTrackPreferenceStore())
        val ep = animeEpisode(
            id = "foreign-film",
            streams = listOf(
                MediaStreamInfo(index = 0, type = MediaStreamType.VIDEO, width = 3840, height = 2160),
                MediaStreamInfo(index = 1, type = MediaStreamType.AUDIO, language = "kor", channels = 6, isDefault = true),
                MediaStreamInfo(index = 2, type = MediaStreamType.SUBTITLE, language = "eng", title = "English Signs", isForced = true),
                MediaStreamInfo(index = 3, type = MediaStreamType.SUBTITLE, language = "eng", title = "English"),
            ),
        )
        val user = UserAccount(
            id = "u1",
            serverId = "s1",
            name = "Viewer",
            serverAudioLanguage = "eng",
            serverSubtitleLanguage = "eng",
            serverSubtitleMode = SubtitleSelectionMode.SMART,
        )

        val resolved = resolver.resolve(ep, userAccount = user)
        assertEquals(1, resolved.audioStreamIndex)
        assertEquals(3, resolved.subtitleStreamIndex)
        assertTrue(resolved.subtitlesEnabled)
    }

    @Test
    fun `subtitle mode NONE disables subtitles cleanly`() = runTest {
        val resolver = StreamChoiceResolver(InMemoryTrackPreferenceStore())
        val ep = animeEpisode(
            id = "movie-1",
            streams = listOf(
                MediaStreamInfo(index = 0, type = MediaStreamType.VIDEO, width = 1920, height = 1080),
                MediaStreamInfo(index = 1, type = MediaStreamType.AUDIO, language = "eng"),
                MediaStreamInfo(index = 2, type = MediaStreamType.SUBTITLE, language = "eng", isDefault = true),
            ),
            defaultSubIndex = 2,
        )
        val user = UserAccount(
            id = "u1",
            serverId = "s1",
            name = "Viewer",
            languageOverrides = UserProfileLanguageOverrides(subtitleMode = SubtitleSelectionMode.NONE),
        )

        val resolved = resolver.resolve(ep, userAccount = user)
        assertNull(resolved.subtitleStreamIndex)
        assertFalse(resolved.subtitlesEnabled)
    }

    @Test
    fun `selectMediaSource picks highest resolution source by default`() {
        val resolver = StreamChoiceResolver(InMemoryTrackPreferenceStore())
        val sd = MediaSourceInfo(
            id = "sd",
            name = "720p",
            bitRateBps = 4_000_000,
            mediaStreams = listOf(MediaStreamInfo(0, MediaStreamType.VIDEO, width = 1280, height = 720)),
        )
        val uhd = MediaSourceInfo(
            id = "uhd",
            name = "4K HDR",
            bitRateBps = 45_000_000,
            mediaStreams = listOf(MediaStreamInfo(0, MediaStreamType.VIDEO, width = 3840, height = 2160)),
        )

        val picked = resolver.selectMediaSource(listOf(sd, uhd))
        assertEquals("uhd", picked?.id)
    }

    @Test
    fun `compensateAudioIndexAfterSubtitleDownload shifts audio index by plus one when needed`() {
        val resolver = StreamChoiceResolver(InMemoryTrackPreferenceStore())
        val updatedSource = MediaSourceInfo(
            id = "src-1",
            name = "MKV",
            mediaStreams = listOf(
                MediaStreamInfo(0, MediaStreamType.VIDEO),
                MediaStreamInfo(1, MediaStreamType.SUBTITLE, language = "eng", isExternal = true), // newly inserted!
                MediaStreamInfo(2, MediaStreamType.AUDIO, language = "eng"), // shifted from 1 -> 2
            ),
        )

        val compensated = resolver.compensateAudioIndexAfterSubtitleDownload(
            currentAudioStreamIndex = 1,
            newSubtitleStreamIndex = 1,
            updatedSource = updatedSource,
        )
        assertEquals(2, compensated)

        // When subtitle is appended after audio index, audio index remains unchanged
        val unshifted = resolver.compensateAudioIndexAfterSubtitleDownload(
            currentAudioStreamIndex = 2,
            newSubtitleStreamIndex = 5,
            updatedSource = updatedSource,
        )
        assertEquals(2, unshifted)
    }
}
