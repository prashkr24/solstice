package app.solstice.jellyfin.core.data.demo

import app.solstice.jellyfin.core.model.ChapterInfo
import app.solstice.jellyfin.core.model.ExtraType
import app.solstice.jellyfin.core.model.HomeRowSpec
import app.solstice.jellyfin.core.model.HomeRowType
import app.solstice.jellyfin.core.model.ImageAspectRatio
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.MediaSegment
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.MediaSourceInfo
import app.solstice.jellyfin.core.model.MediaStreamInfo
import app.solstice.jellyfin.core.model.MediaStreamType
import app.solstice.jellyfin.core.model.MediaType
import app.solstice.jellyfin.core.model.MusicTrack
import app.solstice.jellyfin.core.model.PersonCredit
import app.solstice.jellyfin.core.model.PhotoItem
import app.solstice.jellyfin.core.model.ProgramCategory
import app.solstice.jellyfin.core.model.RecordingItem
import app.solstice.jellyfin.core.model.RecordingTimer
import app.solstice.jellyfin.core.model.RowViewOptions
import app.solstice.jellyfin.core.model.SeerrArrServer
import app.solstice.jellyfin.core.model.SeerrAvailabilityStatus
import app.solstice.jellyfin.core.model.SeerrMediaItem
import app.solstice.jellyfin.core.model.SeerrMediaType
import app.solstice.jellyfin.core.model.SeerrQualityProfile
import app.solstice.jellyfin.core.model.SeerrRequest
import app.solstice.jellyfin.core.model.SeerrRootFolder
import app.solstice.jellyfin.core.model.SeerrSeasonInfo
import app.solstice.jellyfin.core.model.SeriesTimer
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.ServerVersionStatus
import app.solstice.jellyfin.core.model.SubtitleDeliveryMethod
import app.solstice.jellyfin.core.model.SyncedLyricLine
import app.solstice.jellyfin.core.model.SyncedLyrics
import app.solstice.jellyfin.core.model.TrailerInfo
import app.solstice.jellyfin.core.model.TrickplayInfo
import app.solstice.jellyfin.core.model.TvChannel
import app.solstice.jellyfin.core.model.TvProgram
import app.solstice.jellyfin.core.model.UserAccount
import app.solstice.jellyfin.core.model.UserItemData
import app.solstice.jellyfin.core.model.VideoRangeType

/**
 * Curated, vivid, playback-capable Demo Cinema catalog so first-time users and automated
 * TV + Phone verifiers can experience every Solstice screen with zero server setup.
 */
object DemoCinemaCatalog {

    const val DEMO_SERVER_ID = "demo-solstice-server"
    const val DEMO_USER_ID = "demo-solstice-user"

    const val LIB_MOVIES_ID = "demo-lib-movies"
    const val LIB_SHOWS_ID = "demo-lib-shows"
    const val LIB_MUSIC_ID = "demo-lib-music"
    const val LIB_PHOTOS_ID = "demo-lib-photos"
    const val LIB_LIVE_TV_ID = "demo-lib-livetv"
    const val LIB_COLLECTIONS_ID = "demo-lib-collections"
    const val LIB_PLAYLISTS_ID = "demo-lib-playlists"

    private const val STREAM_BBB = "https://storage.googleapis.com/shaka-demo-assets/bbb-dark-truths-hls/hls.m3u8"
    private const val STREAM_SINTEL = "https://storage.googleapis.com/shaka-demo-assets/angel-one-hls/hls.m3u8"
    private const val STREAM_TEARS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
    private const val STREAM_ELEPHANT = "https://media.w3.org/2010/05/sintel/trailer.mp4"
    private const val STREAM_BLAZES = "https://media.w3.org/2010/05/bunny/trailer.mp4"
    private const val STREAM_ESCAPES = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"

    private const val IMG_SINTEL = "https://picsum.photos/seed/solstice-sintel/1280/720.jpg"
    private const val IMG_TEARS = "https://picsum.photos/seed/solstice-tears-of-steel/1280/720.jpg"
    private const val IMG_BBB = "https://picsum.photos/seed/solstice-big-buck-bunny/1280/720.jpg"
    private const val IMG_ELEPHANT = "https://picsum.photos/seed/solstice-elephants-dream/1280/720.jpg"
    private const val IMG_BLAZES = "https://picsum.photos/seed/solstice-blazes/1280/720.jpg"
    private const val IMG_ESCAPES = "https://picsum.photos/seed/solstice-escapes/1280/720.jpg"
    private const val IMG_FUN = "https://picsum.photos/seed/solstice-fun/1280/720.jpg"
    private const val IMG_JOYRIDES = "https://picsum.photos/seed/solstice-joyrides/1280/720.jpg"
    private const val IMG_MELTDOWNS = "https://picsum.photos/seed/solstice-meltdowns/1280/720.jpg"
    private const val IMG_SUBARU = "https://picsum.photos/seed/solstice-roadtrip/1280/720.jpg"
    private const val IMG_BULLRUN = "https://picsum.photos/seed/solstice-bullrun/1280/720.jpg"
    private const val IMG_CAR = "https://picsum.photos/seed/solstice-classic-car/1280/720.jpg"
    private const val IMG_AVATAR_USER = "https://picsum.photos/seed/solstice-cinephile/200/200.jpg"
    private const val IMG_PERSON_1 = "https://picsum.photos/seed/solstice-director-1/300/300.jpg"
    private const val IMG_PERSON_2 = "https://picsum.photos/seed/solstice-director-2/300/300.jpg"
    private const val IMG_PERSON_3 = "https://picsum.photos/seed/solstice-actor-3/300/300.jpg"
    private const val IMG_PERSON_4 = "https://picsum.photos/seed/solstice-actor-4/300/300.jpg"
    private const val IMG_PERSON_5 = "https://picsum.photos/seed/solstice-director-5/300/300.jpg"

    val demoServer = ServerConnection(
        id = DEMO_SERVER_ID,
        name = "Solstice Demo Cinema",
        url = "https://demo.solstice.local",
        version = "10.11.0",
        versionStatus = ServerVersionStatus.SUPPORTED,
        quickConnectEnabled = true,
        isDemo = true,
        isOnline = true,
        hasCompanionPlugin = true,
        lastConnectedEpochMs = 1_750_000_000_000L,
    )

    val demoUser = UserAccount(
        id = DEMO_USER_ID,
        serverId = DEMO_SERVER_ID,
        name = "Demo Cinephile",
        avatarUrl = IMG_AVATAR_USER,
        hasPin = false,
        requireLogin = false,
        isAdmin = true,
        canDeleteMedia = true,
        hasLiveTvAccess = true,
        hasSavedCredentials = true,
        serverAudioLanguage = "eng",
        serverSubtitleLanguage = "eng",
    )

    val libraries: List<LibraryInfo> = listOf(
        LibraryInfo(LIB_MOVIES_ID, "Movies", "movies", IMG_TEARS, 8, isPinned = true, sortOrder = 0),
        LibraryInfo(LIB_SHOWS_ID, "TV Shows", "tvshows", IMG_SINTEL, 4, isPinned = true, sortOrder = 1),
        LibraryInfo(LIB_LIVE_TV_ID, "Live TV", "livetv", IMG_BLAZES, 8, isPinned = true, sortOrder = 2),
        LibraryInfo(LIB_MUSIC_ID, "Music", "music", IMG_FUN, 12, isPinned = true, sortOrder = 3),
        LibraryInfo(LIB_PHOTOS_ID, "Photos & Home Videos", "homevideos", IMG_SUBARU, 8, isPinned = true, sortOrder = 4),
        LibraryInfo(LIB_COLLECTIONS_ID, "Collections", "boxsets", IMG_BBB, 2, isPinned = false, sortOrder = 5),
        LibraryInfo(LIB_PLAYLISTS_ID, "Playlists", "playlists", IMG_ESCAPES, 2, isPinned = false, sortOrder = 6),
    )

    val people: List<PersonCredit> = listOf(
        PersonCredit(
            id = "person-1",
            name = "Colin Levy",
            role = "Director",
            type = "Director",
            imageUrl = IMG_PERSON_1,
            isFavorite = true,
            birthDate = "1985-08-29",
            birthPlace = "Atlanta, Georgia, USA",
            biography = "Filmmaker and director known for Blender Open Movie Sintel and lush atmospheric sci-fi storytelling.",
        ),
        PersonCredit(
            id = "person-2",
            name = "Ian Hubert",
            role = "Director & VFX Lead",
            type = "Director",
            imageUrl = IMG_PERSON_2,
            birthDate = "1984-05-12",
            birthPlace = "Seattle, Washington, USA",
            biography = "Visual effects artist and filmmaker behind Tears of Steel and world-building cyberpunk shorts.",
        ),
        PersonCredit(
            id = "person-3",
            name = "Halina Reijn",
            role = "Sintel (Voice)",
            type = "Actor",
            imageUrl = IMG_PERSON_3,
            birthDate = "1975-11-10",
            birthPlace = "Amsterdam, Netherlands",
            biography = "Acclaimed Dutch actress and filmmaker lending emotive depth to animated fantasy and prestige drama.",
        ),
        PersonCredit(
            id = "person-4",
            name = "Derek de Lint",
            role = "Old Thom",
            type = "Actor",
            imageUrl = IMG_PERSON_4,
            birthDate = "1950-07-17",
            birthPlace = "The Hague, Netherlands",
            biography = "Veteran international actor appearing in sci-fi thrillers and European cinema classics.",
        ),
        PersonCredit(
            id = "person-5",
            name = "Sacha Goedegebure",
            role = "Director",
            type = "Director",
            imageUrl = IMG_PERSON_5,
            birthDate = "1978-03-04",
            birthPlace = "Amsterdam, Netherlands",
            biography = "Animation director celebrated for warm, kinetic character comedy and crisp stylized lighting.",
        ),
    )

    private fun buildMediaSources(
        idPrefix: String,
        streamUrl: String,
        is4k: Boolean = true,
        rangeType: VideoRangeType = VideoRangeType.DOVI_WITH_HDR10,
        runTimeTicks: Long = 888_000_000L * 10L,
    ): List<MediaSourceInfo> {
        val main = MediaSourceInfo(
            id = "$idPrefix-4k",
            name = if (is4k) "2160p Remux · HEVC · TrueHD Atmos" else "1080p Bluray · H.264 · EAC3 5.1",
            container = if (streamUrl.contains(".m3u8", ignoreCase = true)) "hls" else "mp4",
            path = streamUrl,
            sizeBytes = if (is4k) 42_800_000_000L else 12_400_000_000L,
            bitRateBps = if (is4k) 68_400_000 else 18_500_000,
            runTimeTicks = runTimeTicks,
            supportsDirectPlay = true,
            supportsDirectStream = true,
            supportsTranscoding = true,
            defaultAudioStreamIndex = 1,
            defaultSubtitleStreamIndex = 3,
            mediaStreams = listOf(
                MediaStreamInfo(
                    index = 0,
                    type = MediaStreamType.VIDEO,
                    codec = if (is4k) "hevc" else "h264",
                    profile = if (is4k) "Main 10" else "High",
                    displayTitle = if (is4k) "4K HEVC Dolby Vision" else "1080p H.264 SDR",
                    width = if (is4k) 3840 else 1920,
                    height = if (is4k) 2160 else 1080,
                    averageFrameRate = 23.976f,
                    realFrameRate = 23.976f,
                    bitRateBps = if (is4k) 62_000_000 else 16_000_000,
                    bitDepth = if (is4k) 10 else 8,
                    videoRangeType = if (is4k) rangeType else VideoRangeType.SDR,
                    isDefault = true,
                ),
                MediaStreamInfo(
                    index = 1,
                    type = MediaStreamType.AUDIO,
                    codec = if (is4k) "truehd" else "eac3",
                    language = "eng",
                    displayTitle = if (is4k) "English — TrueHD Atmos 7.1" else "English — Dolby Digital+ 5.1",
                    channels = if (is4k) 8 else 6,
                    channelLayout = if (is4k) "7.1" else "5.1",
                    sampleRateHz = 48_000,
                    bitRateBps = if (is4k) 4_800_000 else 768_000,
                    isDefault = true,
                ),
                MediaStreamInfo(
                    index = 2,
                    type = MediaStreamType.AUDIO,
                    codec = "aac",
                    language = "jpn",
                    displayTitle = "Japanese — AAC Stereo 2.0",
                    channels = 2,
                    channelLayout = "stereo",
                    sampleRateHz = 48_000,
                    bitRateBps = 256_000,
                ),
                MediaStreamInfo(
                    index = 3,
                    type = MediaStreamType.SUBTITLE,
                    codec = "subrip",
                    language = "eng",
                    displayTitle = "English (SRT)",
                    isDefault = true,
                    deliveryMethod = SubtitleDeliveryMethod.EMBED,
                ),
                MediaStreamInfo(
                    index = 4,
                    type = MediaStreamType.SUBTITLE,
                    codec = "ass",
                    language = "eng",
                    displayTitle = "English — Signs & Songs (ASS)",
                    isForced = true,
                    deliveryMethod = SubtitleDeliveryMethod.EMBED,
                ),
                MediaStreamInfo(
                    index = 5,
                    type = MediaStreamType.SUBTITLE,
                    codec = "pgssub",
                    language = "spa",
                    displayTitle = "Spanish (PGS)",
                    deliveryMethod = SubtitleDeliveryMethod.EMBED,
                ),
            ),
        )
        val alt = main.copy(
            id = "$idPrefix-1080p",
            name = "1080p Web-DL · H.264 · AAC 2.0",
            bitRateBps = 8_500_000,
            sizeBytes = 4_200_000_000L,
        )
        return listOf(main, alt)
    }

    private fun demoChapters(imageUrl: String): List<ChapterInfo> = listOf(
        ChapterInfo(0, "Opening Sequence", 0L, imageUrl),
        ChapterInfo(1, "The Departure", 120_000L * 10_000L, imageUrl),
        ChapterInfo(2, "Crossing the Horizon", 280_000L * 10_000L, imageUrl),
        ChapterInfo(3, "Climax & Resolution", 520_000L * 10_000L, imageUrl),
    )

    val movies: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-mov-tears",
            serverId = DEMO_SERVER_ID,
            name = "Tears of Steel",
            sortName = "Tears of Steel",
            type = MediaType.MOVIE,
            overview = "In an apocalyptic Amsterdam, a lone scientist and a squad of cybernetic warriors gather at the Oude Kerk to recreate a crucial memory before humanity's final stand against rogue machines.",
            tagline = "Memory is the last frontier.",
            productionYear = 2024,
            premiereDate = "2024-09-26",
            runTimeTicks = 734_000_000L * 10L,
            officialRating = "PG-13",
            communityRating = 8.7f,
            criticRating = 94f,
            primaryImageUrl = IMG_TEARS,
            backdropImageUrl = IMG_TEARS,
            thumbImageUrl = IMG_TEARS,
            genres = listOf("Sci-Fi", "Action", "Cyberpunk"),
            studios = listOf("Blender Studio", "Solstice Originals"),
            people = listOf(people[1], people[3], people[2]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("tears", STREAM_TEARS, is4k = true, rangeType = VideoRangeType.DOVI_WITH_HDR10),
            chapters = demoChapters(IMG_TEARS),
            trickplay = TrickplayInfo(320, 180, 5, 5, 60, 10_000),
            userData = UserItemData(
                played = false,
                playbackPositionTicks = 278_000_000L * 10L,
                playedPercentage = 38.0,
                isFavorite = true,
                lastPlayedEpochMs = 1_750_000_900_000L,
            ),
            canDelete = true,
            versionCount = 2,
            dateAddedEpochMs = 1_750_000_800_000L,
            path = "/media/movies/Tears of Steel (2024)/Tears.of.Steel.2160p.DV.mp4",
        ),
        MediaItem(
            id = "demo-mov-sintel",
            serverId = DEMO_SERVER_ID,
            name = "Sintel",
            sortName = "Sintel",
            type = MediaType.MOVIE,
            overview = "A fearless young wanderer crosses frost-bitten peaks and sunlit bazaars searching for the baby dragon she nursed back to health, uncovering a bittersweet destiny.",
            tagline = "Some bonds outlast the fire.",
            productionYear = 2023,
            premiereDate = "2023-10-01",
            runTimeTicks = 888_000_000L * 10L,
            officialRating = "PG",
            communityRating = 8.9f,
            criticRating = 97f,
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_SINTEL,
            thumbImageUrl = IMG_SINTEL,
            genres = listOf("Fantasy", "Adventure", "Animation"),
            studios = listOf("Blender Studio"),
            people = listOf(people[0], people[2]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("sintel", STREAM_SINTEL, is4k = true, rangeType = VideoRangeType.HDR10_PLUS),
            chapters = demoChapters(IMG_SINTEL),
            userData = UserItemData(
                played = false,
                playbackPositionTicks = 568_000_000L * 10L,
                playedPercentage = 64.0,
                isFavorite = true,
                lastPlayedEpochMs = 1_750_000_850_000L,
            ),
            canDelete = true,
            versionCount = 2,
            dateAddedEpochMs = 1_750_000_750_000L,
            path = "/media/movies/Sintel (2023)/Sintel.2160p.HDR10Plus.mp4",
        ),
        MediaItem(
            id = "demo-mov-bbb",
            serverId = DEMO_SERVER_ID,
            name = "Big Buck Bunny",
            sortName = "Big Buck Bunny",
            type = MediaType.MOVIE,
            overview = "A gentle giant rabbit wakes to a vibrant spring morning until three mischievous forest bullies test his patience—sparking a hilarious Rube Goldberg counterattack.",
            tagline = "Big heart. Bigger payback.",
            productionYear = 2022,
            premiereDate = "2022-05-30",
            runTimeTicks = 596_000_000L * 10L,
            officialRating = "G",
            communityRating = 8.2f,
            criticRating = 91f,
            primaryImageUrl = IMG_BBB,
            backdropImageUrl = IMG_BBB,
            thumbImageUrl = IMG_BBB,
            genres = listOf("Animation", "Comedy", "Family"),
            studios = listOf("Blender Studio"),
            people = listOf(people[4]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("bbb", STREAM_BBB, is4k = true, rangeType = VideoRangeType.HDR10),
            chapters = demoChapters(IMG_BBB),
            userData = UserItemData(played = true, isFavorite = false, playCount = 2),
            canDelete = true,
            versionCount = 2,
            dateAddedEpochMs = 1_750_000_700_000L,
        ),
        MediaItem(
            id = "demo-mov-elephants",
            serverId = DEMO_SERVER_ID,
            name = "Elephants Dream",
            sortName = "Elephants Dream",
            type = MediaType.MOVIE,
            overview = "Two eccentric explorers journey deeper into a surreal, impossibly vast mechanical world whose rooms shift with each character's perception of reality.",
            tagline = "Inside the machine, imagination rules.",
            productionYear = 2021,
            premiereDate = "2021-03-24",
            runTimeTicks = 653_000_000L * 10L,
            officialRating = "PG",
            communityRating = 7.9f,
            criticRating = 86f,
            primaryImageUrl = IMG_ELEPHANT,
            backdropImageUrl = IMG_ELEPHANT,
            thumbImageUrl = IMG_ELEPHANT,
            genres = listOf("Sci-Fi", "Mystery", "Animation"),
            studios = listOf("Orange Open Movie"),
            people = listOf(people[0], people[3]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("elephant", STREAM_ELEPHANT, is4k = false),
            chapters = demoChapters(IMG_ELEPHANT),
            userData = UserItemData(played = false, isFavorite = false),
            canDelete = true,
            versionCount = 1,
            dateAddedEpochMs = 1_750_000_650_000L,
        ),
        MediaItem(
            id = "demo-mov-blazes",
            serverId = DEMO_SERVER_ID,
            name = "Afterglow Horizon",
            sortName = "Afterglow Horizon",
            type = MediaType.MOVIE,
            overview = "A deep-space cartographer racing the solar terminator discovers a luminous rogue moon broadcasting music from a forgotten Earth expedition.",
            tagline = "Chase the light before nightfall.",
            productionYear = 2025,
            premiereDate = "2025-02-14",
            runTimeTicks = 7_440_000_000L * 10L,
            officialRating = "PG-13",
            communityRating = 8.8f,
            criticRating = 95f,
            primaryImageUrl = IMG_BLAZES,
            backdropImageUrl = IMG_BLAZES,
            thumbImageUrl = IMG_BLAZES,
            genres = listOf("Sci-Fi", "Drama", "Adventure"),
            studios = listOf("Solstice Originals", "A24"),
            people = listOf(people[1], people[2]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("blazes", STREAM_BLAZES, is4k = true, rangeType = VideoRangeType.DOVI_WITH_HDR10),
            chapters = demoChapters(IMG_BLAZES),
            userData = UserItemData(played = false, isFavorite = true),
            canDelete = true,
            versionCount = 2,
            dateAddedEpochMs = 1_750_000_950_000L,
        ),
        MediaItem(
            id = "demo-mov-escapes",
            serverId = DEMO_SERVER_ID,
            name = "Midnight Drift",
            sortName = "Midnight Drift",
            type = MediaType.MOVIE,
            overview = "Across neon-drenched alpine passes, an underground rally navigator and a retired stunt driver have one night to outrun a syndicate across three borders.",
            tagline = "One tank. Zero brakes.",
            productionYear = 2024,
            premiereDate = "2024-06-18",
            runTimeTicks = 6_840_000_000L * 10L,
            officialRating = "R",
            communityRating = 8.3f,
            criticRating = 89f,
            primaryImageUrl = IMG_ESCAPES,
            backdropImageUrl = IMG_ESCAPES,
            thumbImageUrl = IMG_ESCAPES,
            genres = listOf("Action", "Thriller"),
            studios = listOf("Solstice Originals"),
            people = listOf(people[3], people[4]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("escapes", STREAM_ESCAPES, is4k = true, rangeType = VideoRangeType.HDR10),
            chapters = demoChapters(IMG_ESCAPES),
            userData = UserItemData(played = false, isFavorite = false),
            canDelete = true,
            versionCount = 1,
            dateAddedEpochMs = 1_750_000_920_000L,
        ),
        MediaItem(
            id = "demo-mov-joyrides",
            serverId = DEMO_SERVER_ID,
            name = "Neon Coastal Run",
            sortName = "Neon Coastal Run",
            type = MediaType.MOVIE,
            overview = "Two estranged siblings inherit a restored 1988 coupe and a cryptic cassette tape leading to a hidden cinema vault on the Pacific coast.",
            productionYear = 2023,
            runTimeTicks = 6_120_000_000L * 10L,
            officialRating = "PG-13",
            communityRating = 8.0f,
            criticRating = 88f,
            primaryImageUrl = IMG_JOYRIDES,
            backdropImageUrl = IMG_JOYRIDES,
            thumbImageUrl = IMG_JOYRIDES,
            genres = listOf("Adventure", "Comedy", "Drama"),
            studios = listOf("A24"),
            people = listOf(people[2], people[4]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("joyrides", STREAM_BBB, is4k = false),
            chapters = demoChapters(IMG_JOYRIDES),
            userData = UserItemData(played = false, isFavorite = false),
            dateAddedEpochMs = 1_750_000_600_000L,
        ),
        MediaItem(
            id = "demo-mov-meltdowns",
            serverId = DEMO_SERVER_ID,
            name = "Solaris Echo",
            sortName = "Solaris Echo",
            type = MediaType.MOVIE,
            overview = "A deep-ocean acoustic engineer intercepts a harmonic pulse beneath the Marianas Trench that mirrors signals received simultaneously on Europa.",
            productionYear = 2025,
            runTimeTicks = 7_980_000_000L * 10L,
            officialRating = "PG-13",
            communityRating = 8.5f,
            criticRating = 92f,
            primaryImageUrl = IMG_MELTDOWNS,
            backdropImageUrl = IMG_MELTDOWNS,
            thumbImageUrl = IMG_MELTDOWNS,
            genres = listOf("Sci-Fi", "Thriller", "Mystery"),
            studios = listOf("Solstice Originals"),
            people = listOf(people[0], people[1]),
            parentId = LIB_MOVIES_ID,
            mediaSources = buildMediaSources("meltdowns", STREAM_TEARS, is4k = true, rangeType = VideoRangeType.DOVI_WITH_HDR10),
            chapters = demoChapters(IMG_MELTDOWNS),
            userData = UserItemData(played = false, isFavorite = true),
            canDelete = true,
            versionCount = 2,
            dateAddedEpochMs = 1_750_000_980_000L,
        ),
    )

    val series: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-ser-orbital",
            serverId = DEMO_SERVER_ID,
            name = "Orbital Meridian",
            sortName = "Orbital Meridian",
            type = MediaType.SERIES,
            overview = "Aboard a rotating ring-station orbiting Saturn's twilight edge, an international crew investigates mysterious signal blackouts threatening every colony ship.",
            tagline = "In the shadow of the rings, truth bends.",
            productionYear = 2024,
            officialRating = "TV-MA",
            communityRating = 9.0f,
            criticRating = 96f,
            primaryImageUrl = IMG_TEARS,
            backdropImageUrl = IMG_TEARS,
            thumbImageUrl = IMG_TEARS,
            genres = listOf("Sci-Fi", "Drama", "Thriller"),
            studios = listOf("Solstice Originals"),
            people = listOf(people[1], people[3], people[2]),
            parentId = LIB_SHOWS_ID,
            childCount = 2,
            userData = UserItemData(played = false, isFavorite = true, unplayedItemCount = 4),
            dateAddedEpochMs = 1_750_000_940_000L,
        ),
        MediaItem(
            id = "demo-ser-ember",
            serverId = DEMO_SERVER_ID,
            name = "Chronicles of Ember",
            sortName = "Chronicles of Ember",
            type = MediaType.SERIES,
            overview = "In a sun-drenched archipelago powered by ancient sky-forges, an apprentice mapmaker uncovers a forgotten guild protecting the last dragons.",
            tagline = "Every legend begins with a spark.",
            productionYear = 2023,
            officialRating = "TV-14",
            communityRating = 8.6f,
            criticRating = 93f,
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_SINTEL,
            thumbImageUrl = IMG_SINTEL,
            genres = listOf("Fantasy", "Adventure"),
            studios = listOf("Blender Studio"),
            people = listOf(people[0], people[2]),
            parentId = LIB_SHOWS_ID,
            childCount = 1,
            userData = UserItemData(played = false, isFavorite = true, unplayedItemCount = 3),
            dateAddedEpochMs = 1_750_000_890_000L,
        ),
        MediaItem(
            id = "demo-ser-grandtour",
            serverId = DEMO_SERVER_ID,
            name = "Apex Telemetry",
            sortName = "Apex Telemetry",
            type = MediaType.SERIES,
            overview = "Inside the world's boldest endurance racing teams as engineers push hybrid prototypes across 24 hours of torrential rain and dawn light.",
            productionYear = 2025,
            officialRating = "TV-PG",
            communityRating = 8.4f,
            criticRating = 90f,
            primaryImageUrl = IMG_BULLRUN,
            backdropImageUrl = IMG_BULLRUN,
            thumbImageUrl = IMG_BULLRUN,
            genres = listOf("Documentary", "Sports"),
            studios = listOf("Solstice Originals"),
            people = listOf(people[4]),
            parentId = LIB_SHOWS_ID,
            childCount = 1,
            userData = UserItemData(played = false, isFavorite = false, unplayedItemCount = 2),
            dateAddedEpochMs = 1_750_000_860_000L,
        ),
        MediaItem(
            id = "demo-ser-cinema",
            serverId = DEMO_SERVER_ID,
            name = "Frames of Light",
            sortName = "Frames of Light",
            type = MediaType.SERIES,
            overview = "Master cinematographers break down the lenses, practical lighting, and color science behind cinema's most iconic nocturnal sequences.",
            productionYear = 2024,
            officialRating = "TV-PG",
            communityRating = 8.8f,
            criticRating = 98f,
            primaryImageUrl = IMG_FUN,
            backdropImageUrl = IMG_FUN,
            thumbImageUrl = IMG_FUN,
            genres = listOf("Documentary"),
            studios = listOf("A24"),
            people = listOf(people[0], people[1]),
            parentId = LIB_SHOWS_ID,
            childCount = 1,
            userData = UserItemData(played = false, isFavorite = false, unplayedItemCount = 2),
            dateAddedEpochMs = 1_750_000_820_000L,
        ),
    )

    val seasons: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-sea-orbital-1",
            serverId = DEMO_SERVER_ID,
            name = "Season 1",
            type = MediaType.SEASON,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonNumber = 1,
            primaryImageUrl = IMG_TEARS,
            backdropImageUrl = IMG_TEARS,
            childCount = 3,
            userData = UserItemData(played = false, unplayedItemCount = 2),
        ),
        MediaItem(
            id = "demo-sea-orbital-2",
            serverId = DEMO_SERVER_ID,
            name = "Season 2",
            type = MediaType.SEASON,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonNumber = 2,
            primaryImageUrl = IMG_BLAZES,
            backdropImageUrl = IMG_BLAZES,
            childCount = 2,
            userData = UserItemData(played = false, unplayedItemCount = 2),
        ),
        MediaItem(
            id = "demo-sea-ember-1",
            serverId = DEMO_SERVER_ID,
            name = "Season 1",
            type = MediaType.SEASON,
            seriesId = "demo-ser-ember",
            seriesName = "Chronicles of Ember",
            seasonNumber = 1,
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_SINTEL,
            childCount = 3,
            userData = UserItemData(played = false, unplayedItemCount = 3),
        ),
    )

    val episodes: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-ep-orb-101",
            serverId = DEMO_SERVER_ID,
            name = "Ring Shadow",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonId = "demo-sea-orbital-1",
            seasonName = "Season 1",
            seasonNumber = 1,
            episodeNumber = 1,
            overview = "A routine optical relay calibration intercepts a repeating beacon originating from inside Saturn's C-ring.",
            runTimeTicks = 3_120_000_000L * 10L,
            communityRating = 8.8f,
            primaryImageUrl = IMG_TEARS,
            backdropImageUrl = IMG_TEARS,
            thumbImageUrl = IMG_TEARS,
            mediaSources = buildMediaSources("orb101", STREAM_TEARS, is4k = true),
            chapters = demoChapters(IMG_TEARS),
            userData = UserItemData(played = true, playCount = 1, lastPlayedEpochMs = 1_750_000_880_000L),
        ),
        MediaItem(
            id = "demo-ep-orb-102",
            serverId = DEMO_SERVER_ID,
            name = "Aphelion Drift",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonId = "demo-sea-orbital-1",
            seasonName = "Season 1",
            seasonNumber = 1,
            episodeNumber = 2,
            overview = "With communications jammed across Sector 4, Commander Lin deploys an autonomous tug to retrieve the damaged probe before orbital decay.",
            runTimeTicks = 3_240_000_000L * 10L,
            communityRating = 9.1f,
            primaryImageUrl = IMG_BLAZES,
            backdropImageUrl = IMG_BLAZES,
            thumbImageUrl = IMG_BLAZES,
            mediaSources = buildMediaSources("orb102", STREAM_BLAZES, is4k = true),
            chapters = demoChapters(IMG_BLAZES),
            userData = UserItemData(
                played = false,
                playbackPositionTicks = 1_100_000_000L * 10L,
                playedPercentage = 34.0,
                lastPlayedEpochMs = 1_750_000_930_000L,
            ),
        ),
        MediaItem(
            id = "demo-ep-orb-103",
            serverId = DEMO_SERVER_ID,
            name = "The Cassini Accord",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonId = "demo-sea-orbital-1",
            seasonName = "Season 1",
            seasonNumber = 1,
            episodeNumber = 3,
            overview = "An encrypted core log reveals that Meridian Station was never meant to be a scientific outpost.",
            runTimeTicks = 3_480_000_000L * 10L,
            communityRating = 9.3f,
            primaryImageUrl = IMG_MELTDOWNS,
            backdropImageUrl = IMG_MELTDOWNS,
            thumbImageUrl = IMG_MELTDOWNS,
            mediaSources = buildMediaSources("orb103", STREAM_ESCAPES, is4k = true),
            chapters = demoChapters(IMG_MELTDOWNS),
            userData = UserItemData(played = false),
        ),
        MediaItem(
            id = "demo-ep-orb-201",
            serverId = DEMO_SERVER_ID,
            name = "First Light",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonId = "demo-sea-orbital-2",
            seasonName = "Season 2",
            seasonNumber = 2,
            episodeNumber = 1,
            overview = "Six months after the blackout, a fresh supply vessel brings an unexpected envoy from Titan.",
            runTimeTicks = 3_300_000_000L * 10L,
            communityRating = 8.9f,
            primaryImageUrl = IMG_ESCAPES,
            backdropImageUrl = IMG_ESCAPES,
            thumbImageUrl = IMG_ESCAPES,
            mediaSources = buildMediaSources("orb201", STREAM_TEARS, is4k = true),
            chapters = demoChapters(IMG_ESCAPES),
            userData = UserItemData(played = false),
        ),
        MediaItem(
            id = "demo-ep-orb-202",
            serverId = DEMO_SERVER_ID,
            name = "Event Horizon",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-orbital",
            seriesName = "Orbital Meridian",
            seasonId = "demo-sea-orbital-2",
            seasonName = "Season 2",
            seasonNumber = 2,
            episodeNumber = 2,
            overview = "The crew makes a daring gravitational slingshot to intercept the rogue signal at its source.",
            runTimeTicks = 3_600_000_000L * 10L,
            communityRating = 9.4f,
            primaryImageUrl = IMG_ELEPHANT,
            backdropImageUrl = IMG_ELEPHANT,
            thumbImageUrl = IMG_ELEPHANT,
            mediaSources = buildMediaSources("orb202", STREAM_ELEPHANT, is4k = true),
            chapters = demoChapters(IMG_ELEPHANT),
            userData = UserItemData(played = false),
        ),
        MediaItem(
            id = "demo-ep-emb-101",
            serverId = DEMO_SERVER_ID,
            name = "Ashes of the Forge",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-ember",
            seriesName = "Chronicles of Ember",
            seasonId = "demo-sea-ember-1",
            seasonName = "Season 1",
            seasonNumber = 1,
            episodeNumber = 1,
            overview = "A sudden storm reveals a buried compass pointing toward the Forbidden Spire.",
            runTimeTicks = 2_880_000_000L * 10L,
            communityRating = 8.5f,
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_SINTEL,
            thumbImageUrl = IMG_SINTEL,
            mediaSources = buildMediaSources("emb101", STREAM_SINTEL, is4k = true),
            chapters = demoChapters(IMG_SINTEL),
            userData = UserItemData(played = false),
        ),
        MediaItem(
            id = "demo-ep-emb-102",
            serverId = DEMO_SERVER_ID,
            name = "Wings Over Glass",
            type = MediaType.EPISODE,
            seriesId = "demo-ser-ember",
            seriesName = "Chronicles of Ember",
            seasonId = "demo-sea-ember-1",
            seasonName = "Season 1",
            seasonNumber = 1,
            episodeNumber = 2,
            overview = "Crossing the mirrored salt flats requires negotiating safe passage with sky-sailors.",
            runTimeTicks = 2_940_000_000L * 10L,
            communityRating = 8.7f,
            primaryImageUrl = IMG_BBB,
            backdropImageUrl = IMG_BBB,
            thumbImageUrl = IMG_BBB,
            mediaSources = buildMediaSources("emb102", STREAM_BBB, is4k = true),
            chapters = demoChapters(IMG_BBB),
            userData = UserItemData(played = false),
        ),
    )

    val collections: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-col-open-cinema",
            serverId = DEMO_SERVER_ID,
            name = "Open Cinema Anthology",
            type = MediaType.BOX_SET,
            overview = "Landmark open-source animated and sci-fi films mastered in 4K HDR.",
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_TEARS,
            childCount = 4,
            parentId = LIB_COLLECTIONS_ID,
            userData = UserItemData(isFavorite = true),
        ),
        MediaItem(
            id = "demo-col-midnight-scifi",
            serverId = DEMO_SERVER_ID,
            name = "Midnight Sci-Fi Showcase",
            type = MediaType.BOX_SET,
            overview = "Atmospheric, luminous science fiction curated for dark-room living room viewing.",
            primaryImageUrl = IMG_BLAZES,
            backdropImageUrl = IMG_MELTDOWNS,
            childCount = 4,
            parentId = LIB_COLLECTIONS_ID,
        ),
    )

    val playlists: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-pl-friday",
            serverId = DEMO_SERVER_ID,
            name = "Friday Night 4K Showcase",
            type = MediaType.PLAYLIST,
            overview = "Reference HDR & Dolby Atmos scenes to test your living room setup.",
            primaryImageUrl = IMG_TEARS,
            backdropImageUrl = IMG_BLAZES,
            childCount = 3,
            parentId = LIB_PLAYLISTS_ID,
            userData = UserItemData(isFavorite = true),
        ),
        MediaItem(
            id = "demo-pl-synthwave",
            serverId = DEMO_SERVER_ID,
            name = "Late Night Synth & Soundtracks",
            type = MediaType.PLAYLIST,
            overview = "Atmospheric film scores for coding, cruising, and stargazing.",
            primaryImageUrl = IMG_FUN,
            backdropImageUrl = IMG_JOYRIDES,
            childCount = 4,
            parentId = LIB_PLAYLISTS_ID,
        ),
    )

    val musicAlbums: List<MediaItem> = listOf(
        MediaItem(
            id = "demo-alb-solstice",
            serverId = DEMO_SERVER_ID,
            name = "Solstice Nocturne (OST)",
            type = MediaType.MUSIC_ALBUM,
            albumArtist = "Lumen Collective",
            artists = listOf("Lumen Collective"),
            productionYear = 2025,
            genres = listOf("Electronic", "Soundtrack"),
            primaryImageUrl = IMG_BLAZES,
            backdropImageUrl = IMG_TEARS,
            parentId = LIB_MUSIC_ID,
            childCount = 4,
            userData = UserItemData(isFavorite = true),
        ),
        MediaItem(
            id = "demo-alb-sintel",
            serverId = DEMO_SERVER_ID,
            name = "Sintel — Original Motion Picture Score",
            type = MediaType.MUSIC_ALBUM,
            albumArtist = "Jan Morgenstern",
            artists = listOf("Jan Morgenstern"),
            productionYear = 2023,
            genres = listOf("Orchestral", "Soundtrack"),
            primaryImageUrl = IMG_SINTEL,
            backdropImageUrl = IMG_SINTEL,
            parentId = LIB_MUSIC_ID,
            childCount = 4,
        ),
    )

    val musicTracks: List<MusicTrack> = listOf(
        MusicTrack(
            id = "demo-trk-1",
            title = "Horizon Overture",
            artists = listOf("Lumen Collective"),
            albumArtist = "Lumen Collective",
            albumId = "demo-alb-solstice",
            albumName = "Solstice Nocturne (OST)",
            trackNumber = 1,
            discNumber = 1,
            durationMs = 214_000L,
            streamUrl = STREAM_BLAZES,
            artworkUrl = IMG_BLAZES,
            backdropUrls = listOf(IMG_BLAZES, IMG_TEARS),
            hasLyrics = true,
            isFavorite = true,
        ),
        MusicTrack(
            id = "demo-trk-2",
            title = "Electric Afterlight",
            artists = listOf("Lumen Collective", "Kira Vance"),
            albumArtist = "Lumen Collective",
            albumId = "demo-alb-solstice",
            albumName = "Solstice Nocturne (OST)",
            trackNumber = 2,
            discNumber = 1,
            durationMs = 246_000L,
            streamUrl = STREAM_ESCAPES,
            artworkUrl = IMG_TEARS,
            backdropUrls = listOf(IMG_TEARS, IMG_MELTDOWNS),
            hasLyrics = true,
            isFavorite = true,
        ),
        MusicTrack(
            id = "demo-trk-3",
            title = "Neon Rain on Glass",
            artists = listOf("Lumen Collective"),
            albumArtist = "Lumen Collective",
            albumId = "demo-alb-solstice",
            albumName = "Solstice Nocturne (OST)",
            trackNumber = 3,
            discNumber = 1,
            durationMs = 198_000L,
            streamUrl = STREAM_BBB,
            artworkUrl = IMG_JOYRIDES,
            backdropUrls = listOf(IMG_JOYRIDES, IMG_ESCAPES),
            hasLyrics = true,
        ),
        MusicTrack(
            id = "demo-trk-4",
            title = "I Move On (Sintel Theme)",
            artists = listOf("Jan Morgenstern", "Helena Fix"),
            albumArtist = "Jan Morgenstern",
            albumId = "demo-alb-sintel",
            albumName = "Sintel — Original Motion Picture Score",
            trackNumber = 1,
            discNumber = 1,
            durationMs = 232_000L,
            streamUrl = STREAM_SINTEL,
            artworkUrl = IMG_SINTEL,
            backdropUrls = listOf(IMG_SINTEL, IMG_ELEPHANT),
            hasLyrics = true,
            isFavorite = true,
        ),
    )

    fun lyricsFor(trackId: String): SyncedLyrics =
        SyncedLyrics(
            trackId = trackId,
            offsetMs = 0L,
            isSynced = true,
            lines = listOf(
                SyncedLyricLine(0L, "♪ Soft projector hum fades into midnight ♪"),
                SyncedLyricLine(8_000L, "Golden light breaks across the obsidian sky"),
                SyncedLyricLine(16_000L, "Frames in motion, shadows drifting slow"),
                SyncedLyricLine(25_000L, "Hold the horizon where the afterlight glows"),
                SyncedLyricLine(35_000L, "Every reel remembers where we used to dream"),
                SyncedLyricLine(46_000L, "♪ Ambient synth swell — Solstice Theme ♪"),
            ),
        )

    val photos: List<PhotoItem> = listOf(
        PhotoItem("demo-ph-1", "Alpine Dawn Overlook", LIB_PHOTOS_ID, IMG_SUBARU, IMG_SUBARU, false, 1_749_000_000_000L, 1920, 1080, "Sony A7 IV", true),
        PhotoItem("demo-ph-2", "Coastal Highway Golden Hour", LIB_PHOTOS_ID, IMG_BULLRUN, IMG_BULLRUN, false, 1_749_100_000_000L, 1920, 1080, "Leica Q3", false),
        PhotoItem("demo-ph-3", "Midnight Studio Lights", LIB_PHOTOS_ID, IMG_TEARS, IMG_TEARS, false, 1_749_200_000_000L, 1920, 1080, "Fujifilm X-T5", true),
        PhotoItem("demo-ph-4", "Autumn Valley Roadtrip", LIB_PHOTOS_ID, IMG_CAR, IMG_CAR, false, 1_749_300_000_000L, 1920, 1080, "Pixel 9 Pro", false),
        PhotoItem("demo-ph-5", "Snowy Peak Reel (Home Video)", LIB_PHOTOS_ID, IMG_SINTEL, STREAM_SINTEL, true, 1_749_400_000_000L, 1920, 1080, "GoPro Hero 13", false),
        PhotoItem("demo-ph-6", "Spring Meadow Timelapse (Home Video)", LIB_PHOTOS_ID, IMG_BBB, STREAM_BBB, true, 1_749_500_000_000L, 1920, 1080, "DJI Osmo Pocket 3", true),
    )

    fun mediaSegmentsFor(itemId: String): List<MediaSegment> = listOf(
        MediaSegment(
            id = "$itemId-seg-recap",
            itemId = itemId,
            type = MediaSegmentType.RECAP,
            startTicks = 0L,
            endTicks = 6_000L * 10_000L,
        ),
        MediaSegment(
            id = "$itemId-seg-intro",
            itemId = itemId,
            type = MediaSegmentType.INTRO,
            startTicks = 8_000L * 10_000L,
            endTicks = 32_000L * 10_000L,
        ),
        MediaSegment(
            id = "$itemId-seg-outro",
            itemId = itemId,
            type = MediaSegmentType.OUTRO,
            startTicks = 540_000L * 10_000L,
            endTicks = 590_000L * 10_000L,
        ),
    )

    fun extrasFor(itemId: String): List<MediaItem> = listOf(
        MediaItem(
            id = "$itemId-extra-bts",
            serverId = DEMO_SERVER_ID,
            name = "Behind the Visual Effects",
            type = MediaType.HOME_VIDEO,
            extraType = ExtraType.BEHIND_THE_SCENES,
            runTimeTicks = 420_000_000L * 10L,
            primaryImageUrl = IMG_ELEPHANT,
            backdropImageUrl = IMG_ELEPHANT,
            thumbImageUrl = IMG_ELEPHANT,
            mediaSources = buildMediaSources("$itemId-bts", STREAM_ELEPHANT, is4k = false),
        ),
        MediaItem(
            id = "$itemId-extra-deleted",
            serverId = DEMO_SERVER_ID,
            name = "Alternate Ending Sequence",
            type = MediaType.HOME_VIDEO,
            extraType = ExtraType.DELETED_SCENE,
            runTimeTicks = 210_000_000L * 10L,
            primaryImageUrl = IMG_FUN,
            backdropImageUrl = IMG_FUN,
            thumbImageUrl = IMG_FUN,
            mediaSources = buildMediaSources("$itemId-del", STREAM_FUN_FALLBACK, is4k = false),
        ),
    )

    private const val STREAM_FUN_FALLBACK = STREAM_ESCAPES

    fun trailersFor(itemId: String, title: String): List<TrailerInfo> = listOf(
        TrailerInfo(
            id = "$itemId-trailer-local",
            name = "$title — Official 4K Trailer",
            url = STREAM_BLAZES,
            isLocal = true,
            localItemId = itemId,
        ),
        TrailerInfo(
            id = "$itemId-trailer-yt",
            name = "$title — Theatrical Teaser (YouTube)",
            url = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
            isLocal = false,
        ),
    )

    val defaultHomeRows: List<HomeRowSpec> = listOf(
        HomeRowSpec(
            id = "row-continue-combined",
            type = HomeRowType.CONTINUE_WATCHING_COMBINED,
            title = "Continue Watching & Next Up",
            viewOptions = RowViewOptions(heightDp = 152, aspectRatio = ImageAspectRatio.WIDE_16_9),
            sortOrder = 0,
        ),
        HomeRowSpec(
            id = "row-latest-movies",
            type = HomeRowType.RECENTLY_ADDED,
            title = "Recently Added Movies",
            parentId = LIB_MOVIES_ID,
            collectionType = "movies",
            sortOrder = 1,
        ),
        HomeRowSpec(
            id = "row-latest-shows",
            type = HomeRowType.RECENTLY_ADDED,
            title = "Recently Added TV Shows",
            parentId = LIB_SHOWS_ID,
            collectionType = "tvshows",
            sortOrder = 2,
        ),
        HomeRowSpec(
            id = "row-suggestions",
            type = HomeRowType.SUGGESTIONS,
            title = "Picked For Tonight",
            sortOrder = 3,
        ),
        HomeRowSpec(
            id = "row-livetv-now",
            type = HomeRowType.TV_PROGRAMS,
            title = "On Now — Live TV",
            viewOptions = RowViewOptions(heightDp = 148, aspectRatio = ImageAspectRatio.WIDE_16_9),
            sortOrder = 4,
        ),
        HomeRowSpec(
            id = "row-collections",
            type = HomeRowType.BY_PARENT,
            title = "Curated Collections",
            parentId = LIB_COLLECTIONS_ID,
            sortOrder = 5,
        ),
        HomeRowSpec(
            id = "row-favorites",
            type = HomeRowType.FAVORITES,
            title = "Your Favorites",
            sortOrder = 6,
        ),
    )

    fun buildLiveTvChannelsAndPrograms(nowEpochMs: Long): Pair<List<TvChannel>, Map<String, List<TvProgram>>> {
        // Align to nearest half-hour slot
        val slotMs = 30L * 60L * 1000L
        val baseStart = (nowEpochMs / slotMs) * slotMs - slotMs

        data class ChannelSeed(
            val id: String,
            val num: String,
            val name: String,
            val logo: String,
            val cat: ProgramCategory,
            val fav: Boolean,
            val shows: List<Pair<String, Int>>, // title to duration slots (30m each)
        )

        val seeds = listOf(
            ChannelSeed("ch-101", "101", "Solstice Cinema 4K", IMG_TEARS, ProgramCategory.MOVIE, true, listOf("Tears of Steel (4K HDR)" to 3, "Sintel: Director's Cut" to 2, "Afterglow Horizon" to 4, "Midnight Drift" to 3)),
            ChannelSeed("ch-102", "102", "Apex Sports Live", IMG_BULLRUN, ProgramCategory.SPORTS, true, listOf("24h Endurance Qualifying LIVE" to 3, "Paddock Telemetry Post-Show" to 1, "Grand Prix Classics" to 4, "Night Rally Highlights" to 2)),
            ChannelSeed("ch-103", "103", "World News 24", IMG_MELTDOWNS, ProgramCategory.NEWS, true, listOf("Global Evening Briefing" to 2, "Tech & Science Desk" to 1, "Markets Overnight" to 2, "World Report" to 3)),
            ChannelSeed("ch-104", "104", "Wonder Kids HD", IMG_BBB, ProgramCategory.KIDS, false, listOf("Big Buck Bunny Adventures" to 2, "Forest Friends" to 1, "Sky Dragon Tales" to 2, "Bedtime Stories" to 3)),
            ChannelSeed("ch-105", "105", "Prestige Drama", IMG_SINTEL, ProgramCategory.SERIES, true, listOf("Orbital Meridian — S1E2" to 2, "Orbital Meridian — S1E3" to 2, "Chronicles of Ember — Premiere" to 2, "Frames of Light" to 2)),
            ChannelSeed("ch-106", "106", "Horizon Docs", IMG_SUBARU, ProgramCategory.LIVE, false, listOf("Deep Ocean Acoustics" to 2, "Alpine Passes in 4K" to 2, "Modern Architecture" to 2, "Starlight Observatories" to 2)),
            ChannelSeed("ch-107", "107", "Classic Action", IMG_ESCAPES, ProgramCategory.MOVIE, false, listOf("Neon Coastal Run" to 3, "Midnight Drift" to 3, "Elephants Dream" to 2, "Noir Double Feature" to 4)),
            ChannelSeed("ch-108", "108", "Synth & Concerts", IMG_FUN, ProgramCategory.PREMIERE, false, listOf("Lumen Collective: Live in Tokyo" to 3, "Orchestral Film Scores" to 2, "Late Night Vinyl Session" to 3, "Ambient Dawn" to 4)),
        )

        val programsByChannel = linkedMapOf<String, List<TvProgram>>()
        val channels = seeds.map { seed ->
            var cursor = baseStart
            val channelPrograms = mutableListOf<TvProgram>()
            var repeatIdx = 0
            val horizonEnd = baseStart + 48L * 60L * 60L * 1000L
            while (cursor < horizonEnd) {
                val (title, slots) = seed.shows[repeatIdx % seed.shows.size]
                val end = cursor + slots * slotMs
                channelPrograms += TvProgram(
                    id = "${seed.id}-prog-$repeatIdx",
                    channelId = seed.id,
                    channelNumber = seed.num,
                    channelName = seed.name,
                    title = title,
                    overview = "Live broadcast on ${seed.name}. Available to watch live or schedule for DVR recording.",
                    startEpochMs = cursor,
                    endEpochMs = end,
                    imageUrl = seed.logo,
                    primaryCategory = seed.cat,
                    categories = listOf(seed.cat),
                    isLive = seed.cat == ProgramCategory.SPORTS || seed.cat == ProgramCategory.NEWS || seed.cat == ProgramCategory.LIVE,
                    isPremiere = seed.cat == ProgramCategory.PREMIERE || repeatIdx == 0,
                    isMovie = seed.cat == ProgramCategory.MOVIE,
                    isNews = seed.cat == ProgramCategory.NEWS,
                    isSports = seed.cat == ProgramCategory.SPORTS,
                    isKids = seed.cat == ProgramCategory.KIDS,
                    isSeries = seed.cat == ProgramCategory.SERIES,
                    officialRating = if (seed.cat == ProgramCategory.KIDS) "TV-Y" else "TV-14",
                )
                cursor = end
                repeatIdx++
            }
            programsByChannel[seed.id] = channelPrograms
            val current = channelPrograms.firstOrNull { nowEpochMs in it.startEpochMs until it.endEpochMs }
            val next = channelPrograms.firstOrNull { it.startEpochMs >= (current?.endEpochMs ?: nowEpochMs) }
            TvChannel(
                id = seed.id,
                number = seed.num,
                name = seed.name,
                logoUrl = seed.logo,
                currentProgram = current,
                nextProgram = next,
                isFavorite = seed.fav,
            )
        }
        return channels to programsByChannel
    }

    /**
     * Resolves any Demo Live TV channel ID (`ch-101`..`ch-108`) into a playable [MediaItem]
     * backed by a verified HTTP 200 demo stream so tuning from EPG / On Now / Channels works live.
     */
    fun demoChannelMediaItem(channelId: String, nowEpochMs: Long = System.currentTimeMillis()): MediaItem? {
        val (channels, _) = buildLiveTvChannelsAndPrograms(nowEpochMs)
        val channel = channels.firstOrNull { it.id == channelId } ?: return null
        val fallbackStreams = listOf(
            STREAM_TEARS,
            STREAM_SINTEL,
            STREAM_BBB,
            STREAM_BLAZES,
            STREAM_ESCAPES,
            STREAM_ELEPHANT,
        )
        val streamIndex = channels.indexOf(channel).coerceAtLeast(0)
        val streamUrl = fallbackStreams[streamIndex % fallbackStreams.size]
        val currentTitle = channel.currentProgram?.title ?: channel.name
        return MediaItem(
            id = channel.id,
            serverId = DEMO_SERVER_ID,
            name = "${channel.name} — $currentTitle",
            type = MediaType.LIVE_TV_CHANNEL,
            overview = channel.currentProgram?.overview ?: "Live broadcast on ${channel.name}.",
            primaryImageUrl = channel.logoUrl,
            backdropImageUrl = channel.currentProgram?.imageUrl ?: channel.logoUrl,
            thumbImageUrl = channel.currentProgram?.imageUrl ?: channel.logoUrl,
            channelNumber = channel.number,
            channelName = channel.name,
            mediaSources = buildMediaSources(
                idPrefix = channel.id,
                streamUrl = streamUrl,
                is4k = false,
                rangeType = VideoRangeType.SDR,
            ),
            path = streamUrl,
        )
    }

    fun initialTimers(nowEpochMs: Long): List<RecordingTimer> = listOf(
        RecordingTimer(
            id = "demo-timer-1",
            programId = "ch-105-prog-1",
            channelId = "ch-105",
            channelName = "Prestige Drama",
            name = "Orbital Meridian — S1E3",
            overview = "Scheduled DVR recording in 1080p.",
            startEpochMs = nowEpochMs + 3_600_000L,
            endEpochMs = nowEpochMs + 7_200_000L,
            prePaddingSeconds = 60,
            postPaddingSeconds = 180,
            imageUrl = IMG_SINTEL,
        ),
    )

    val initialSeriesTimers: List<SeriesTimer> = listOf(
        SeriesTimer(
            id = "demo-stimer-1",
            name = "Orbital Meridian",
            channelId = "ch-105",
            channelName = "Prestige Drama",
            recordNewOnly = true,
            keepUpTo = 10,
            prePaddingSeconds = 60,
            postPaddingSeconds = 180,
            imageUrl = IMG_TEARS,
        ),
    )

    val initialRecordings: List<RecordingItem> = listOf(
        RecordingItem(
            id = "demo-rec-1",
            name = "24h Endurance Qualifying",
            channelName = "Apex Sports Live",
            startEpochMs = 1_749_900_000_000L,
            runTimeTicks = 5_400_000_000L * 10L,
            overview = "Full recorded qualifying session from dusk into night.",
            imageUrl = IMG_BULLRUN,
            status = "Completed",
            canDelete = true,
        ),
    )

    val seerrItems: List<SeerrMediaItem> = listOf(
        SeerrMediaItem(693134, SeerrMediaType.MOVIE, "Dune: Messiah", overview = "Twelve years after ascending the Golden Lion Throne, Paul Atreides faces political conspiracies across the Imperium.", releaseDate = "2026-12-18", posterUrl = IMG_BLAZES, backdropUrl = IMG_BLAZES, voteAverage = 8.9f, status = SeerrAvailabilityStatus.PENDING, genreNames = listOf("Sci-Fi", "Adventure")),
        SeerrMediaItem(550001, SeerrMediaType.MOVIE, "Tears of Steel", overview = "Available right now in your Solstice Cinema library in 4K Dolby Vision.", releaseDate = "2024-09-26", posterUrl = IMG_TEARS, backdropUrl = IMG_TEARS, voteAverage = 8.7f, status = SeerrAvailabilityStatus.AVAILABLE, status4k = SeerrAvailabilityStatus.AVAILABLE, jellyfinMediaId = "demo-mov-tears", genreNames = listOf("Sci-Fi", "Action")),
        SeerrMediaItem(550002, SeerrMediaType.MOVIE, "Project Hail Mary", overview = "A lone astronaut wakes aboard an interstellar vessel with no memory and the fate of Earth resting on an impossible alliance.", releaseDate = "2026-03-20", posterUrl = IMG_MELTDOWNS, backdropUrl = IMG_MELTDOWNS, voteAverage = 8.8f, status = SeerrAvailabilityStatus.UNKNOWN, genreNames = listOf("Sci-Fi", "Drama")),
        SeerrMediaItem(550003, SeerrMediaType.TV, "Orbital Meridian", overview = "Partially available in your library — request Season 3 in 4K.", releaseDate = "2024-04-12", posterUrl = IMG_SINTEL, backdropUrl = IMG_SINTEL, voteAverage = 9.0f, status = SeerrAvailabilityStatus.PARTIALLY_AVAILABLE, jellyfinMediaId = "demo-ser-orbital", genreNames = listOf("Sci-Fi", "Thriller")),
        SeerrMediaItem(550004, SeerrMediaType.TV, "Neuromancer", overview = "A damaged console cowboy is hired for one last run inside the matrix of orbital corporate fortresses.", releaseDate = "2026-10-01", posterUrl = IMG_ESCAPES, backdropUrl = IMG_ESCAPES, voteAverage = 8.5f, status = SeerrAvailabilityStatus.PROCESSING, genreNames = listOf("Cyberpunk", "Sci-Fi")),
        SeerrMediaItem(550005, SeerrMediaType.MOVIE, "The Odyssey", overview = "An epic widescreen voyage across mythic seas on a ten-year return home.", releaseDate = "2026-07-17", posterUrl = IMG_JOYRIDES, backdropUrl = IMG_JOYRIDES, voteAverage = 8.6f, status = SeerrAvailabilityStatus.UNKNOWN, genreNames = listOf("Adventure", "Drama")),
    )

    val seerrArrServers: List<SeerrArrServer> = listOf(
        SeerrArrServer(
            id = 1,
            name = "Radarr HD",
            is4k = false,
            isDefault = true,
            qualityProfiles = listOf(SeerrQualityProfile(1, "HD-1080p Bluray"), SeerrQualityProfile(2, "WEB-1080p")),
            rootFolders = listOf(SeerrRootFolder(1, "/media/movies", 4_200_000_000_000L)),
        ),
        SeerrArrServer(
            id = 2,
            name = "Radarr 4K HDR",
            is4k = true,
            isDefault = false,
            qualityProfiles = listOf(SeerrQualityProfile(3, "Ultra-HD Remux DV"), SeerrQualityProfile(4, "WEB-2160p HDR")),
            rootFolders = listOf(SeerrRootFolder(2, "/media/movies-4k", 8_900_000_000_000L)),
        ),
    )

    val seerrSeasons: List<SeerrSeasonInfo> = listOf(
        SeerrSeasonInfo(1, "Season 1", 8, "2024-04-12", IMG_TEARS, SeerrAvailabilityStatus.AVAILABLE),
        SeerrSeasonInfo(2, "Season 2", 8, "2025-05-18", IMG_BLAZES, SeerrAvailabilityStatus.AVAILABLE),
        SeerrSeasonInfo(3, "Season 3", 10, "2026-09-01", IMG_MELTDOWNS, SeerrAvailabilityStatus.UNKNOWN),
    )

    val initialSeerrRequests: List<SeerrRequest> = listOf(
        SeerrRequest(
            id = 101,
            tmdbId = 693134,
            mediaType = SeerrMediaType.MOVIE,
            title = "Dune: Messiah",
            posterUrl = IMG_BLAZES,
            backdropUrl = IMG_BLAZES,
            is4k = true,
            status = SeerrAvailabilityStatus.PENDING,
            mediaStatus = SeerrAvailabilityStatus.PENDING,
            requestedBy = "Demo Cinephile",
            createdAtEpochMs = 1_750_000_500_000L,
            canCancel = true,
            serverId = 2,
            profileId = 3,
            rootFolder = "/media/movies-4k",
        ),
    )
}
