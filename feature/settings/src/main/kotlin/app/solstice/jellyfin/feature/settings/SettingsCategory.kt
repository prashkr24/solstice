package app.solstice.jellyfin.feature.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SettingsSystemDaydream
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.model.SettingsSection

/**
 * Top-level Settings navigation categories uniting 100% of Wholphin and Afterlight preferences.
 */
enum class SettingsCategory(
    val title: String,
    val shortSubtitle: String,
    val icon: ImageVector,
    val accentHue: Color,
) {
    APPEARANCE(
        title = "Appearance & Theme",
        shortSubtitle = "Presets, OLED, glow, navigation & badges",
        icon = Icons.Rounded.Palette,
        accentHue = SolsticePalette.TileLime,
    ),
    HOME_AND_LIBRARIES(
        title = "Home & Libraries",
        shortSubtitle = "Home editor, sync source, pins & Next Up",
        icon = Icons.Rounded.Home,
        accentHue = SolsticePalette.TileViolet,
    ),
    PLAYBACK_AND_ENGINES(
        title = "Playback & Engines",
        shortSubtitle = "ExoPlayer, MPV, HDR/DV, audio & seek",
        icon = Icons.Rounded.PlayCircle,
        accentHue = SolsticePalette.TileCyan,
    ),
    SKIP_SEGMENTS(
        title = "Skip Segments",
        shortSubtitle = "Intro, outro, recap, preview & commercials",
        icon = Icons.Rounded.FastForward,
        accentHue = SolsticePalette.TileTangerine,
    ),
    SUBTITLES(
        title = "Subtitles & HDR",
        shortSubtitle = "13-option live styler & separate HDR style",
        icon = Icons.Rounded.Subtitles,
        accentHue = SolsticePalette.TileRose,
    ),
    LIVE_TV(
        title = "Live TV & DVR",
        shortSubtitle = "EPG colors, channel order & DVR padding",
        icon = Icons.Rounded.LiveTv,
        accentHue = SolsticePalette.TileTangerine,
    ),
    SCREENSAVER(
        title = "Screensaver",
        shortSubtitle = "Ambient idle showcase, Ken Burns & DreamService",
        icon = Icons.Rounded.SettingsSystemDaydream,
        accentHue = SolsticePalette.TileOrchid,
    ),
    ACCOUNTS_AND_SERVERS(
        title = "Accounts & Servers",
        shortSubtitle = "Quick Connect, PIN lock, locale & languages",
        icon = Icons.Rounded.AccountCircle,
        accentHue = SolsticePalette.TileViolet,
    ),
    SEERR(
        title = "Seerr / Jellyseerr",
        shortSubtitle = "Discover server, auth mode & plugin sync",
        icon = Icons.Rounded.TravelExplore,
        accentHue = SolsticePalette.TileOrchid,
    ),
    SYSTEM_AND_UPDATES(
        title = "System & Updates",
        shortSubtitle = "GitHub releases, cache, reset & diagnostics",
        icon = Icons.Rounded.SystemUpdate,
        accentHue = SolsticePalette.TileCyan,
    ),
}

/**
 * Optional sub-tab anchor within a [SettingsCategory] when deep-linking from [SettingsSection].
 */
enum class SettingsSubFocus {
    DEFAULT,
    CARD_BADGES,
    EXO_PLAYER,
    HDR_FORMATS,
    MPV,
    EXPERIMENTAL,
    HDR_SUBTITLES,
    USER_OVERRIDES,
}

data class ResolvedSettingsTarget(
    val category: SettingsCategory,
    val subFocus: SettingsSubFocus = SettingsSubFocus.DEFAULT,
)

fun SettingsSection?.toSettingsTarget(): ResolvedSettingsTarget =
    when (this) {
        null, SettingsSection.APPEARANCE, SettingsSection.AUDIO_AND_THEME ->
            ResolvedSettingsTarget(SettingsCategory.APPEARANCE)
        SettingsSection.CARD_CUSTOMIZATION ->
            ResolvedSettingsTarget(SettingsCategory.APPEARANCE, SettingsSubFocus.CARD_BADGES)
        SettingsSection.HOME_CUSTOMIZATION ->
            ResolvedSettingsTarget(SettingsCategory.HOME_AND_LIBRARIES)
        SettingsSection.PLAYBACK ->
            ResolvedSettingsTarget(SettingsCategory.PLAYBACK_AND_ENGINES)
        SettingsSection.EXO_PLAYER ->
            ResolvedSettingsTarget(SettingsCategory.PLAYBACK_AND_ENGINES, SettingsSubFocus.EXO_PLAYER)
        SettingsSection.HDR_FORMATS ->
            ResolvedSettingsTarget(SettingsCategory.PLAYBACK_AND_ENGINES, SettingsSubFocus.HDR_FORMATS)
        SettingsSection.MPV ->
            ResolvedSettingsTarget(SettingsCategory.PLAYBACK_AND_ENGINES, SettingsSubFocus.MPV)
        SettingsSection.EXPERIMENTAL ->
            ResolvedSettingsTarget(SettingsCategory.PLAYBACK_AND_ENGINES, SettingsSubFocus.EXPERIMENTAL)
        SettingsSection.SKIP_SEGMENTS ->
            ResolvedSettingsTarget(SettingsCategory.SKIP_SEGMENTS)
        SettingsSection.SUBTITLES ->
            ResolvedSettingsTarget(SettingsCategory.SUBTITLES)
        SettingsSection.HDR_SUBTITLES ->
            ResolvedSettingsTarget(SettingsCategory.SUBTITLES, SettingsSubFocus.HDR_SUBTITLES)
        SettingsSection.LIVE_TV ->
            ResolvedSettingsTarget(SettingsCategory.LIVE_TV)
        SettingsSection.SCREENSAVER ->
            ResolvedSettingsTarget(SettingsCategory.SCREENSAVER)
        SettingsSection.SERVERS_AND_USERS ->
            ResolvedSettingsTarget(SettingsCategory.ACCOUNTS_AND_SERVERS)
        SettingsSection.USER_PROFILE_OVERRIDES ->
            ResolvedSettingsTarget(SettingsCategory.ACCOUNTS_AND_SERVERS, SettingsSubFocus.USER_OVERRIDES)
        SettingsSection.SEERR ->
            ResolvedSettingsTarget(SettingsCategory.SEERR)
        SettingsSection.DIAGNOSTICS, SettingsSection.ABOUT ->
            ResolvedSettingsTarget(SettingsCategory.SYSTEM_AND_UPDATES)
    }
