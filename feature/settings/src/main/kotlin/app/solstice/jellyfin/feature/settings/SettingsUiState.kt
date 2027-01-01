package app.solstice.jellyfin.feature.settings

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.AppUpdateRelease
import app.solstice.jellyfin.core.model.DeviceCapabilitiesReport
import app.solstice.jellyfin.core.model.LibraryInfo
import app.solstice.jellyfin.core.model.LogEntry
import app.solstice.jellyfin.core.model.LogSeverity
import app.solstice.jellyfin.core.model.LogUploadResult
import app.solstice.jellyfin.core.model.RemovedNextUpEntry
import app.solstice.jellyfin.core.model.SeerrConfig
import app.solstice.jellyfin.core.model.ServerConnection
import app.solstice.jellyfin.core.model.SessionState
import app.solstice.jellyfin.core.model.UserAccount

@Immutable
data class SettingsBanner(
    val message: String,
    val isError: Boolean = false,
)

@Immutable
data class InstalledAppOption(
    val label: String,
    val componentIdentifier: String,
    val subtitle: String? = null,
)

@Immutable
data class SubtitleColorSwatch(
    val name: String,
    val rgb: Int,
) {
    val composeColor: Color
        get() = Color(0xFF000000 or rgb.toLong())
}

@Immutable
data class LocaleOption(
    val label: String,
    val languageTag: String?,
)

@Immutable
data class LanguageOption(
    val label: String,
    val isoCode: String?,
)

@Immutable
data class SettingsUiState(
    val preferences: AppPreferences = AppPreferences(),
    val sessionState: SessionState = SessionState.Restoring,
    val savedServers: List<ServerConnection> = emptyList(),
    val libraries: List<LibraryInfo> = emptyList(),
    val removedNextUp: List<RemovedNextUpEntry> = emptyList(),
    val isLoadingRemovedNextUp: Boolean = false,
    val seerrConfig: SeerrConfig = SeerrConfig(),
    val isSavingSeerr: Boolean = false,
    val seerrStatusMessage: String? = null,
    val seerrStatusIsError: Boolean = false,
    val isSubmittingQuickConnect: Boolean = false,
    val quickConnectFeedback: String? = null,
    val quickConnectFeedbackIsError: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateRelease: AppUpdateRelease? = null,
    val updateStatusMessage: String? = null,
    val updateStatusIsError: Boolean = false,
    val isClearingCache: Boolean = false,
    val banner: SettingsBanner? = null,
) {
    val activeServer: ServerConnection?
        get() = when (val session = sessionState) {
            is SessionState.Authenticated -> session.server
            is SessionState.Locked -> session.server
            else -> null
        }

    val activeUser: UserAccount?
        get() = when (val session = sessionState) {
            is SessionState.Authenticated -> session.user
            is SessionState.Locked -> session.user
            else -> null
        }

    val isDemoMode: Boolean
        get() = (sessionState as? SessionState.Authenticated)?.isDemo == true ||
            preferences.demoModeEnabled ||
            activeServer?.isDemo == true
}

@Immutable
data class DiagnosticsUiState(
    val isLoadingCapabilities: Boolean = true,
    val capabilities: DeviceCapabilitiesReport? = null,
    val capabilitiesError: String? = null,
    val allLogs: List<LogEntry> = emptyList(),
    val selectedSeverityFilter: LogSeverity? = null,
    val searchQuery: String = "",
    val autoScrollLogs: Boolean = true,
    val isUploadingLogs: Boolean = false,
    val uploadResult: LogUploadResult? = null,
    val verboseLoggingEnabled: Boolean = false,
) {
    val filteredLogs: List<LogEntry>
        get() = allLogs.filter { entry ->
            val matchesSeverity = selectedSeverityFilter == null || entry.severity == selectedSeverityFilter
            val query = searchQuery.trim()
            val matchesQuery = query.isEmpty() ||
                entry.tag.contains(query, ignoreCase = true) ||
                entry.message.contains(query, ignoreCase = true)
            matchesSeverity && matchesQuery
        }

    fun countForSeverity(severity: LogSeverity): Int = allLogs.count { it.severity == severity }
}

/**
 * Shared Wholphin-parity reference constants for Settings controls.
 */
object SettingsCatalogConstants {
    /** All 23 Wholphin discrete bitrate stops (500 kbps to 200 Mbps). */
    val BitrateStopsBps: List<Long> = listOf(
        500_000L,
        750_000L,
        1_000_000L,
        2_000_000L,
        3_000_000L,
        5_000_000L,
        8_000_000L,
        10_000_000L,
        15_000_000L,
        20_000_000L,
        30_000_000L,
        40_000_000L,
        50_000_000L,
        60_000_000L,
        70_000_000L,
        80_000_000L,
        90_000_000L,
        100_000_000L,
        120_000_000L,
        140_000_000L,
        160_000_000L,
        180_000_000L,
        200_000_000L,
    )

    /** 10-color Wholphin subtitle swatch palette. */
    val SubtitleColors: List<SubtitleColorSwatch> = listOf(
        SubtitleColorSwatch("White", 0xFFFFFF),
        SubtitleColorSwatch("Black", 0x000000),
        SubtitleColorSwatch("Light Gray", 0xCCCCCC),
        SubtitleColorSwatch("Dark Gray", 0x555555),
        SubtitleColorSwatch("Yellow", 0xFFE84D),
        SubtitleColorSwatch("Cyan", 0x38E8E1),
        SubtitleColorSwatch("Green", 0x4CE69A),
        SubtitleColorSwatch("Red", 0xFF6B7A),
        SubtitleColorSwatch("Blue", 0x60A5FA),
        SubtitleColorSwatch("Magenta", 0xF472B6),
    )

    /** Well-known external video player presets matching Wholphin's intent contract. */
    val ExternalPlayerPresets: List<InstalledAppOption> = listOf(
        InstalledAppOption("System Chooser", "", "Ask Android which player to launch"),
        InstalledAppOption("VLC", "org.videolan.vlc/org.videolan.vlc.gui.video.VideoPlayerActivity", "org.videolan.vlc"),
        InstalledAppOption("MX Player", "com.mxtech.videoplayer.ad/com.mxtech.videoplayer.ad.ActivityScreen", "com.mxtech.videoplayer"),
        InstalledAppOption("mpv-android", "is.xyz.mpv/is.xyz.mpv.MPVActivity", "is.xyz.mpv"),
        InstalledAppOption("Vimu Media Player", "net.gtvbox.videoplayer/net.gtvbox.videoplayer.VimuPlayer", "net.gtvbox.videoplayer"),
    )

    val NextUpMaxDaysOptions: List<Pair<Int, String>> = listOf(
        7 to "7 days",
        14 to "14 days",
        30 to "30 days",
        60 to "60 days",
        90 to "90 days",
        180 to "180 days",
        365 to "365 days",
        -1 to "No limit",
    )

    val ScreensaverDelayOptionsMs: List<Pair<Long, String>> = listOf(
        30_000L to "30s",
        60_000L to "1 min",
        2L * 60_000L to "2 min",
        5L * 60_000L to "5 min",
        10L * 60_000L to "10 min",
        15L * 60_000L to "15 min",
        30L * 60_000L to "30 min",
        60L * 60_000L to "60 min",
    )

    val ScreensaverSlideDurationOptionsMs: List<Pair<Long, String>> = listOf(
        15_000L to "15s",
        30_000L to "30s",
        60_000L to "1 min",
        120_000L to "2 min",
    )

    val ScreensaverMaxAgeOptions: List<Pair<Int, String>> = listOf(
        0 to "All Ages",
        5 to "5+",
        10 to "10+",
        13 to "13+",
        14 to "14+",
        16 to "16+",
        18 to "18+",
        21 to "21+",
        -1 to "No Max",
    )

    val PassOutProtectionOptionsMs: List<Pair<Long, String>> = listOf(
        0L to "Disabled",
        1L * 60L * 60L * 1000L to "1 hour (~2 episodes)",
        2L * 60L * 60L * 1000L to "2 hours (~3-4 episodes)",
        3L * 60L * 60L * 1000L to "3 hours (~5-6 episodes)",
        4L * 60L * 60L * 1000L to "4 hours",
    )

    val AvcHevcLevelOptions: List<Pair<Int, String>> = listOf(
        0 to "Auto-detected",
        40 to "Level 4.0",
        41 to "Level 4.1",
        42 to "Level 4.2",
        50 to "Level 5.0",
        51 to "Level 5.1",
        52 to "Level 5.2",
        60 to "Level 6.0",
        61 to "Level 6.1",
        62 to "Level 6.2",
    )

    val DvrPaddingSecondsOptions: List<Pair<Int, String>> = listOf(
        0 to "0 min",
        60 to "1 min",
        120 to "2 min",
        300 to "5 min",
        600 to "10 min",
        900 to "15 min",
        1800 to "30 min",
    )

    val SupportedLocales: List<LocaleOption> = listOf(
        LocaleOption("System Default", null),
        LocaleOption("English", "en"),
        LocaleOption("Español (Spanish)", "es"),
        LocaleOption("Français (French)", "fr"),
        LocaleOption("Deutsch (German)", "de"),
        LocaleOption("日本語 (Japanese)", "ja"),
        LocaleOption("한국어 (Korean)", "ko"),
        LocaleOption("中文 (Chinese)", "zh"),
        LocaleOption("Português (Portuguese)", "pt"),
        LocaleOption("Italiano (Italian)", "it"),
        LocaleOption("Nederlands (Dutch)", "nl"),
        LocaleOption("Polski (Polish)", "pl"),
        LocaleOption("हिन्दी (Hindi)", "hi"),
    )

    val MediaLanguages: List<LanguageOption> = listOf(
        LanguageOption("Server Profile Default", null),
        LanguageOption("Any Language", "any"),
        LanguageOption("English (eng)", "eng"),
        LanguageOption("Japanese (jpn)", "jpn"),
        LanguageOption("Spanish (spa)", "spa"),
        LanguageOption("French (fra)", "fra"),
        LanguageOption("German (deu)", "deu"),
        LanguageOption("Korean (kor)", "kor"),
        LanguageOption("Chinese (zho)", "zho"),
        LanguageOption("Italian (ita)", "ita"),
        LanguageOption("Portuguese (por)", "por"),
        LanguageOption("Hindi (hin)", "hin"),
        LanguageOption("Russian (rus)", "rus"),
        LanguageOption("Arabic (ara)", "ara"),
        LanguageOption("Dutch (nld)", "nld"),
        LanguageOption("Polish (pol)", "pol"),
    )

    fun formatBitrate(bps: Long): String {
        val kbps = bps / 1_000L
        return if (kbps >= 1_000L) {
            val mbps = bps / 1_000_000.0
            if (mbps % 1.0 == 0.0) "${mbps.toInt()} Mbps" else String.format(java.util.Locale.US, "%.1f Mbps", mbps)
        } else {
            "$kbps kbps"
        }
    }

    fun nearestBitrateIndex(bps: Long): Int {
        var bestIdx = 0
        var bestDiff = Long.MAX_VALUE
        BitrateStopsBps.forEachIndexed { idx, stop ->
            val diff = kotlin.math.abs(stop - bps)
            if (diff < bestDiff) {
                bestDiff = diff
                bestIdx = idx
            }
        }
        return bestIdx
    }
}
