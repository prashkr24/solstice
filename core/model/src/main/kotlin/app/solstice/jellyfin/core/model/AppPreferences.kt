package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

/**
 * Solstice lively WCAG AA/AAA-verified theme presets (Afterlight-inspired).
 */
@Serializable
enum class SolsticeThemePreset {
    ELECTRIC_AFTERLIGHT,
    CORAL_SUNSET,
    AURORA_CYAN,
    EMERALD_CINEMA,
    GOLDEN_MARQUEE,
}

@Serializable
enum class NavigationStyle {
    TOP_GLASS_PILL,
    COLLAPSIBLE_SIDE_RAIL,
}

@Serializable
enum class BackdropDisplayMode {
    DYNAMIC_COLOR,
    IMAGE_ONLY,
    NONE,
}

@Serializable
enum class ThemeSongVolume(val gain: Float) {
    DISABLED(0f),
    LOWEST(0.15f),
    LOW(0.30f),
    MEDIUM(0.50f),
    HIGH(0.75f),
    HIGHEST(1.0f),
}

@Serializable
enum class SkipSegmentBehavior {
    OFF,
    AUTO_SKIP,
    ASK_TO_SKIP,
}

@Serializable
enum class ShowNextUpWhen {
    END_OF_PLAYBACK,
    DURING_CREDITS,
    NEVER,
}

@Serializable
enum class DpadSeekMode {
    MINIMAL,
    TRICKPLAY,
    NONE,
}

@Serializable
enum class MediaExtensionStatus {
    FALLBACK,
    PREFERRED,
    DISABLED,
}

@Serializable
enum class AssPlaybackMode {
    LIBASS,
    EXO_PLAYER,
    TRANSCODE,
}

@Serializable
enum class HdrOverrideMode {
    AUTO,
    FORCE_ENABLE,
    FORCE_DISABLE,
}

@Serializable
enum class MaxResolutionLimit(val heightPx: Int) {
    NO_LIMIT(0),
    UHD_8K(4320),
    UHD_4K(2160),
    FHD_1080P(1080),
    HD_720P(720),
    SD_576P(576),
    SD_480P(480),
    SD_360P(360),
}

@Serializable
enum class RefreshRateSwitchMode {
    OFF,
    ON,
    SEAMLESS_ONLY,
}

@Serializable
data class AppearancePreferences(
    val themePreset: SolsticeThemePreset = SolsticeThemePreset.ELECTRIC_AFTERLIGHT,
    val oledTrueBlack: Boolean = false,
    val ambientBackdropGlow: Boolean = true,
    val backdropDisplayMode: BackdropDisplayMode = BackdropDisplayMode.DYNAMIC_COLOR,
    val navigationStyle: NavigationStyle = NavigationStyle.TOP_GLASS_PILL,
    val showClock: Boolean = true,
    val showLogos: Boolean = true,
    val showQuickHubStrip: Boolean = true,
    val cardBadgeConfig: CardBadgeConfig = CardBadgeConfig(),
    val pinnedLibraryIds: List<String> = emptyList(),
    val rememberSelectedTab: Boolean = false,
    val navDrawerSwitchOnFocus: Boolean = false,
    val playThemeSongs: ThemeSongVolume = ThemeSongVolume.MEDIUM,
    val enableMediaManagement: Boolean = false,
    val reducedMotion: Boolean = false,
    val trailerAppComponent: String = "",
)

@Serializable
data class HomePreferences(
    val maxItemsPerRow: Int = 25,
    val maxDaysNextUp: Int = -1, // -1 = no limit
    val enableRewatchingNextUp: Boolean = false,
    val clickToPlayContinueWatching: Boolean = false,
    val syncSource: HomeSyncSource = HomeSyncSource.LOCAL,
)

@Serializable
data class ExoPlayerOverrides(
    val ffmpegExtension: MediaExtensionStatus = MediaExtensionStatus.FALLBACK,
    val ac3Supported: Boolean = true,
    val downmixStereo: Boolean = false,
    val assPlaybackMode: AssPlaybackMode = AssPlaybackMode.LIBASS,
    val directPlayPgs: Boolean = true,
    val softwareDecodeAv1: Boolean = true,
    val avcLevelOverride: Int = 0, // 0 = auto-detected
    val hevcLevelOverride: Int = 0, // 0 = auto-detected
    val hdr10Override: HdrOverrideMode = HdrOverrideMode.AUTO,
    val hdr10PlusOverride: HdrOverrideMode = HdrOverrideMode.AUTO,
    val doviProfile5Override: HdrOverrideMode = HdrOverrideMode.AUTO,
    val doviProfile7Override: HdrOverrideMode = HdrOverrideMode.AUTO,
    val doviProfile8Override: HdrOverrideMode = HdrOverrideMode.AUTO,
)

@Serializable
data class MpvPreferences(
    val hardwareDecoding: Boolean = true,
    val useGpuNext: Boolean = false,
    val customMpvConf: String = "",
)

@Serializable
data class SkipSegmentPreferences(
    val intro: SkipSegmentBehavior = SkipSegmentBehavior.ASK_TO_SKIP,
    val outro: SkipSegmentBehavior = SkipSegmentBehavior.ASK_TO_SKIP,
    val commercial: SkipSegmentBehavior = SkipSegmentBehavior.ASK_TO_SKIP,
    val preview: SkipSegmentBehavior = SkipSegmentBehavior.OFF,
    val recap: SkipSegmentBehavior = SkipSegmentBehavior.OFF,
) {
    fun behaviorFor(type: MediaSegmentType): SkipSegmentBehavior =
        when (type) {
            MediaSegmentType.INTRO -> intro
            MediaSegmentType.OUTRO -> outro
            MediaSegmentType.COMMERCIAL -> commercial
            MediaSegmentType.PREVIEW -> preview
            MediaSegmentType.RECAP -> recap
            MediaSegmentType.UNKNOWN -> SkipSegmentBehavior.OFF
        }
}

@Serializable
data class PlaybackPreferences(
    val engineType: PlaybackEngineType = PlaybackEngineType.EXO_PLAYER,
    val externalPlayerComponent: String = "",
    val skipForwardMs: Long = 30_000L,
    val skipBackMs: Long = 10_000L,
    val skipBackOnResumeMs: Long = 0L,
    val controllerTimeoutMs: Long = 5_000L,
    val seekBarSteps: Int = 16,
    val oneClickPause: Boolean = false,
    val cinemaMode: Boolean = true,
    val globalContentScale: VideoContentScale = VideoContentScale.FIT,
    val dpadSeekMode: DpadSeekMode = DpadSeekMode.MINIMAL,
    val maxBitrateBps: Long = DEFAULT_MAX_BITRATE_BPS,
    val maxRemoteBitrateBps: Long = 20L * 1024L * 1024L,
    val maxResolution: MaxResolutionLimit = MaxResolutionLimit.NO_LIMIT,
    val refreshRateSwitchMode: RefreshRateSwitchMode = RefreshRateSwitchMode.OFF,
    val resolutionSwitching: Boolean = false,
    val audioPassthrough: Boolean = true,
    val audioNightMode: Boolean = false,
    val showDebugOverlay: Boolean = false,
    val autoEnterPipOnPhone: Boolean = true,
    val watchedCompletionPercent: Int = 90,
    val showNextUpWhen: ShowNextUpWhen = ShowNextUpWhen.END_OF_PLAYBACK,
    val autoPlayNext: Boolean = true,
    val autoPlayNextDelaySeconds: Int = 15,
    val passOutProtectionMs: Long = 2L * 60L * 60L * 1000L,
    val exoPlayerOverrides: ExoPlayerOverrides = ExoPlayerOverrides(),
    val mpv: MpvPreferences = MpvPreferences(),
    val skipSegments: SkipSegmentPreferences = SkipSegmentPreferences(),
) {
    companion object {
        const val DEFAULT_MAX_BITRATE_BPS: Long = 100L * 1024L * 1024L
    }
}

@Serializable
data class ExperimentalPreferences(
    val enabled: Boolean = false,
    val videoTunnelingEnabled: Boolean = false,
    val preferAc3Surround: Boolean = false,
    val disableAudioOffload: Boolean = false,
    val preferDolbyVisionOverHdr10Plus: Boolean = false,
    val convertDolbyVisionProfile7: Boolean = false,
    val directPlayInvalidDolbyVision: Boolean = false,
)

@Serializable
data class ScreensaverPreferences(
    val enabled: Boolean = false,
    val startDelayMs: Long = 15L * 60L * 1000L,
    val slideDurationMs: Long = 30_000L,
    val animateKenBurns: Boolean = true,
    val showClock: Boolean = true,
    val maxAgeRating: Int = 16, // -1 = no max, 0 = all ages
    val includeTypes: Set<MediaType> = setOf(MediaType.MOVIE, MediaType.SERIES),
    val dimEnabled: Boolean = false,
    val dimPercent: Int = 75,
)

@Serializable
data class SearchPreferences(
    val combinedResults: Boolean = false,
    val showVoiceSearchButton: Boolean = true,
    val includeSeerrResults: Boolean = true,
    val excludedTypes: Set<MediaType> = emptySet(),
)

@Serializable
data class MusicPreferences(
    val showAlbumCover: Boolean = true,
    val showVisualizer: Boolean = false,
    val showBackdrop: Boolean = true,
    val showLyrics: Boolean = true,
    val backgroundAudioEnabled: Boolean = true,
)

@Serializable
data class PhotoPreferences(
    val slideshowDurationMs: Long = 5_000L,
    val slideshowPlayVideos: Boolean = false,
)

@Serializable
data class SystemPreferences(
    val signInAutomatically: Boolean = true,
    val watchNextSyncEnabled: Boolean = true,
    val globalVoiceSearchEnabled: Boolean = true,
    val imageDiskCacheSizeMb: Int = 200,
    val autoCheckForUpdates: Boolean = true,
    val updateUrl: String = "https://api.github.com/repos/prashkr24/solstice/releases/latest",
    val sendCrashReports: Boolean = true,
    val verboseLogging: Boolean = false,
    val demoModeEnabled: Boolean = false,
)

/**
 * Master Solstice preference document covering 100% of Wholphin & Afterlight UX settings.
 */
@Serializable
data class AppPreferences(
    val appearance: AppearancePreferences = AppearancePreferences(),
    val home: HomePreferences = HomePreferences(),
    val playback: PlaybackPreferences = PlaybackPreferences(),
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val hdrSubtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val liveTv: EpgPreferences = EpgPreferences(),
    val screensaver: ScreensaverPreferences = ScreensaverPreferences(),
    val search: SearchPreferences = SearchPreferences(),
    val music: MusicPreferences = MusicPreferences(),
    val photo: PhotoPreferences = PhotoPreferences(),
    val seerr: SeerrConfig = SeerrConfig(),
    val experimental: ExperimentalPreferences = ExperimentalPreferences(),
    val system: SystemPreferences = SystemPreferences(),
) {
    // Convenience top-level aliases for ergonomics across UI modules
    val themePreset: SolsticeThemePreset get() = appearance.themePreset
    val oledTrueBlack: Boolean get() = appearance.oledTrueBlack
    val ambientBackdropGlow: Boolean get() = appearance.ambientBackdropGlow
    val navigationStyle: NavigationStyle get() = appearance.navigationStyle
    val showClock: Boolean get() = appearance.showClock
    val showLogos: Boolean get() = appearance.showLogos
    val cardBadgeConfig: CardBadgeConfig get() = appearance.cardBadgeConfig
    val pinnedLibraryIds: List<String> get() = appearance.pinnedLibraryIds
    val reducedMotion: Boolean get() = appearance.reducedMotion
    val demoModeEnabled: Boolean get() = system.demoModeEnabled
}
