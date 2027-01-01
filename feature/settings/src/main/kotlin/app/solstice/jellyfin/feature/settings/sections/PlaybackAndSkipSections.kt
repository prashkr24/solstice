package app.solstice.jellyfin.feature.settings.sections

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ClosedCaption
import androidx.compose.material.icons.rounded.DisplaySettings
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HdrOn
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.solstice.jellyfin.core.designsystem.components.SolsticeFilterChip
import app.solstice.jellyfin.core.designsystem.components.SolsticeGlassPillButton
import app.solstice.jellyfin.core.designsystem.components.SolsticePrimaryPillButton
import app.solstice.jellyfin.core.designsystem.motion.solsticeFocusGroup
import app.solstice.jellyfin.core.designsystem.theme.SolsticePalette
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.DpadSeekMode
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.MaxResolutionLimit
import app.solstice.jellyfin.core.model.MediaExtensionStatus
import app.solstice.jellyfin.core.model.MediaSegmentType
import app.solstice.jellyfin.core.model.MpvPreferences
import app.solstice.jellyfin.core.model.PlaybackEngineType
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.model.RefreshRateSwitchMode
import app.solstice.jellyfin.core.model.ShowNextUpWhen
import app.solstice.jellyfin.core.model.SkipSegmentBehavior
import app.solstice.jellyfin.core.model.VideoContentScale
import app.solstice.jellyfin.feature.settings.InstalledAppOption
import app.solstice.jellyfin.feature.settings.SettingsCatalogConstants
import app.solstice.jellyfin.feature.settings.SettingsSubFocus
import app.solstice.jellyfin.feature.settings.SettingsUiState
import app.solstice.jellyfin.feature.settings.components.SettingsChoiceChipsRow
import app.solstice.jellyfin.feature.settings.components.SettingsGroupCard
import app.solstice.jellyfin.feature.settings.components.SettingsStepperRow
import app.solstice.jellyfin.feature.settings.components.SettingsToggleRow
import app.solstice.jellyfin.feature.settings.components.SolsticeTextField

private enum class PlaybackSubTab(val label: String) {
    ALL("All"),
    CORE_AUDIO("Engines & Audio"),
    NEXT_UP_SEEK("Next Up & Seek"),
    EXO_PLAYER("ExoPlayer"),
    HDR_DV("HDR & Dolby Vision"),
    MPV("MPV Config"),
    EXPERIMENTAL("Experimental"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackAndEnginesSettingsSection(
    state: SettingsUiState,
    subFocus: SettingsSubFocus,
    installedExternalPlayers: List<InstalledAppOption>,
    onUpdatePlayback: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    onUpdateExoOverrides: ((ExoPlayerOverrides) -> ExoPlayerOverrides) -> Unit,
    onUpdateRefreshRateMode: (RefreshRateSwitchMode) -> Unit,
    onUpdateResolutionSwitching: (Boolean) -> Unit,
    onSetForceSdr: (Boolean) -> Unit,
    onUpdateMpv: ((MpvPreferences) -> MpvPreferences) -> Unit,
    onSaveMpvConfFile: (String) -> Unit,
    onUpdateExperimental: ((ExperimentalPreferences) -> ExperimentalPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playback = state.preferences.playback
    val exo = playback.exoPlayerOverrides
    val mpv = playback.mpv
    val experimental = state.preferences.experimental

    var activeTab by remember(subFocus) {
        mutableStateOf(
            when (subFocus) {
                SettingsSubFocus.EXO_PLAYER -> PlaybackSubTab.EXO_PLAYER
                SettingsSubFocus.HDR_FORMATS -> PlaybackSubTab.HDR_DV
                SettingsSubFocus.MPV -> PlaybackSubTab.MPV
                SettingsSubFocus.EXPERIMENTAL -> PlaybackSubTab.EXPERIMENTAL
                else -> PlaybackSubTab.ALL
            },
        )
    }

    var mpvConfDraft by remember(mpv.customMpvConf) { mutableStateOf(mpv.customMpvConf) }
    LaunchedEffect(mpv.customMpvConf) {
        mpvConfDraft = mpv.customMpvConf
    }

    fun show(tab: PlaybackSubTab): Boolean = activeTab == PlaybackSubTab.ALL || activeTab == tab

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Sub-category jump pills so TV users can jump straight to ExoPlayer / HDR / MPV
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .solsticeFocusGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlaybackSubTab.entries.forEach { tab ->
                SolsticeFilterChip(
                    label = tab.label,
                    selected = activeTab == tab,
                    onClick = { activeTab = tab },
                )
            }
        }

        // 1. Engine, External Player, Quality & Direct Play
        if (show(PlaybackSubTab.CORE_AUDIO)) {
            SettingsGroupCard(
                eyebrow = "PLAYBACK ENGINES",
                title = "Engine Selection & External Player",
                subtitle = "Choose between native Media3 ExoPlayer, libmpv, smart auto-selection, or an external Android video player.",
                accentColor = SolsticePalette.TileCyan,
            ) {
                SettingsChoiceChipsRow(
                    title = "Default Playback Engine",
                    options = listOf(
                        PlaybackEngineType.EXO_PLAYER,
                        PlaybackEngineType.MPV,
                        PlaybackEngineType.AUTO_PREFER_MPV,
                        PlaybackEngineType.EXTERNAL_PLAYER,
                    ),
                    selectedOption = playback.engineType,
                    optionLabel = { engine ->
                        when (engine) {
                            PlaybackEngineType.EXO_PLAYER -> "ExoPlayer"
                            PlaybackEngineType.MPV -> "MPV (libmpv)"
                            PlaybackEngineType.AUTO_PREFER_MPV -> "Auto (Prefer MPV)"
                            PlaybackEngineType.EXTERNAL_PLAYER -> "External Player"
                        }
                    },
                    onSelect = { engine -> onUpdatePlayback { it.copy(engineType = engine) } },
                )

                val allExternalOptions = remember(installedExternalPlayers) {
                    val presetIds = SettingsCatalogConstants.ExternalPlayerPresets.map { it.componentIdentifier }.toSet()
                    SettingsCatalogConstants.ExternalPlayerPresets +
                        installedExternalPlayers.filter { it.componentIdentifier !in presetIds }
                }
                val selectedExternal = allExternalOptions.firstOrNull {
                    it.componentIdentifier == playback.externalPlayerComponent
                } ?: allExternalOptions.first()

                SettingsChoiceChipsRow(
                    title = "External Player Target",
                    subtitle = "Passes full title, resume position, subtitles, and auth headers to VLC, MX Player, mpv-android, or Vimu.",
                    options = allExternalOptions,
                    selectedOption = selectedExternal,
                    optionLabel = { it.label },
                    onSelect = { option ->
                        onUpdatePlayback { it.copy(externalPlayerComponent = option.componentIdentifier) }
                    },
                )
            }

            SettingsGroupCard(
                eyebrow = "STREAMING & TRANSCODE",
                title = "Bitrate, Resolution & Direct Play",
                accentColor = SolsticePalette.TileCyan,
            ) {
                val localIdx = SettingsCatalogConstants.nearestBitrateIndex(playback.maxBitrateBps)
                val maxIdx = SettingsCatalogConstants.BitrateStopsBps.lastIndex
                SettingsStepperRow(
                    title = "Max Local Bitrate",
                    subtitle = "Maximum stream bitrate on LAN before Jellyfin transcodes.",
                    valueLabel = SettingsCatalogConstants.formatBitrate(SettingsCatalogConstants.BitrateStopsBps[localIdx]),
                    progressFraction = localIdx.toFloat() / maxIdx.toFloat(),
                    canDecrease = localIdx > 0,
                    canIncrease = localIdx < maxIdx,
                    onDecrease = {
                        val nextBps = SettingsCatalogConstants.BitrateStopsBps[(localIdx - 1).coerceAtLeast(0)]
                        onUpdatePlayback { it.copy(maxBitrateBps = nextBps) }
                    },
                    onIncrease = {
                        val nextBps = SettingsCatalogConstants.BitrateStopsBps[(localIdx + 1).coerceAtMost(maxIdx)]
                        onUpdatePlayback { it.copy(maxBitrateBps = nextBps) }
                    },
                )

                val remoteIdx = SettingsCatalogConstants.nearestBitrateIndex(playback.maxRemoteBitrateBps)
                SettingsStepperRow(
                    title = "Max Remote / Cellular Bitrate",
                    subtitle = "Bitrate ceiling when streaming outside your home network.",
                    valueLabel = SettingsCatalogConstants.formatBitrate(SettingsCatalogConstants.BitrateStopsBps[remoteIdx]),
                    progressFraction = remoteIdx.toFloat() / maxIdx.toFloat(),
                    canDecrease = remoteIdx > 0,
                    canIncrease = remoteIdx < maxIdx,
                    onDecrease = {
                        val nextBps = SettingsCatalogConstants.BitrateStopsBps[(remoteIdx - 1).coerceAtLeast(0)]
                        onUpdatePlayback { it.copy(maxRemoteBitrateBps = nextBps) }
                    },
                    onIncrease = {
                        val nextBps = SettingsCatalogConstants.BitrateStopsBps[(remoteIdx + 1).coerceAtMost(maxIdx)]
                        onUpdatePlayback { it.copy(maxRemoteBitrateBps = nextBps) }
                    },
                )

                SettingsChoiceChipsRow(
                    title = "Max Resolution Limit",
                    subtitle = "Caps resolution in DeviceProfile to force server downscaling when needed.",
                    options = MaxResolutionLimit.entries,
                    selectedOption = playback.maxResolution,
                    optionLabel = { it.displayLabel() },
                    onSelect = { res -> onUpdatePlayback { it.copy(maxResolution = res) } },
                )

                SettingsChoiceChipsRow(
                    title = "Global Video Aspect / Content Scale",
                    options = VideoContentScale.entries,
                    selectedOption = playback.globalContentScale,
                    optionLabel = { scale ->
                        when (scale) {
                            VideoContentScale.FIT -> "Fit"
                            VideoContentScale.CROP -> "Crop / Zoom"
                            VideoContentScale.FILL -> "Fill Stretch"
                            VideoContentScale.FILL_WIDTH -> "Fill Width"
                            VideoContentScale.FILL_HEIGHT -> "Fill Height"
                            VideoContentScale.NONE -> "Original (1:1)"
                        }
                    },
                    onSelect = { scale -> onUpdatePlayback { it.copy(globalContentScale = scale) } },
                )

                SettingsStepperRow(
                    title = "Watched Completion Threshold",
                    subtitle = "Percentage played before marking an item completely watched.",
                    valueLabel = "${playback.watchedCompletionPercent}%",
                    progressFraction = (playback.watchedCompletionPercent - 75f) / 23f,
                    canDecrease = playback.watchedCompletionPercent > 75,
                    canIncrease = playback.watchedCompletionPercent < 98,
                    onDecrease = {
                        onUpdatePlayback { it.copy(watchedCompletionPercent = (it.watchedCompletionPercent - 1).coerceAtLeast(75)) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(watchedCompletionPercent = (it.watchedCompletionPercent + 1).coerceAtMost(98)) }
                    },
                )
            }

            SettingsGroupCard(
                eyebrow = "AUDIO & HDMI DISPLAY",
                title = "Audio Pipeline, Display Switching & Cinema Mode",
                accentColor = SolsticePalette.TileCyan,
            ) {
                SettingsToggleRow(
                    title = "Audio Passthrough (HDMI / eARC)",
                    subtitle = "Pass AC3, E-AC3, TrueHD, and DTS bitstreams directly to AV receivers.",
                    icon = Icons.Rounded.SurroundSound,
                    checked = playback.audioPassthrough,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(audioPassthrough = enabled) } },
                )

                SettingsToggleRow(
                    title = "Audio Night Mode",
                    subtitle = "Compresses loud explosions and boosts quiet dialogue for late-night viewing.",
                    icon = Icons.Rounded.NightlightRound,
                    checked = playback.audioNightMode,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(audioNightMode = enabled) } },
                )

                SettingsChoiceChipsRow(
                    title = "Max Audio Channels",
                    subtitle = "Sets DeviceProfile maxAudioChannels (prevents Jellyfin 128 kbps audio transcode trap).",
                    options = listOf(false, true),
                    selectedOption = exo.downmixStereo,
                    optionLabel = { downmix -> if (downmix) "Stereo Downmix (2.0)" else "Multichannel Surround (Up to 7.1)" },
                    onSelect = { downmix -> onUpdateExoOverrides { it.copy(downmixStereo = downmix) } },
                )

                SettingsToggleRow(
                    title = "AC3 (Dolby Digital) Supported",
                    subtitle = "Advertise AC3 capability in DeviceProfile.",
                    icon = Icons.Rounded.GraphicEq,
                    checked = exo.ac3Supported,
                    onCheckedChange = { supported -> onUpdateExoOverrides { it.copy(ac3Supported = supported) } },
                )

                SettingsChoiceChipsRow(
                    title = "Refresh Rate Switching",
                    subtitle = "Matches display Hz to video frame rate (with 2s settle guard on non-seamless HDMI switches).",
                    options = RefreshRateSwitchMode.entries,
                    selectedOption = playback.refreshRateSwitchMode,
                    optionLabel = { mode ->
                        when (mode) {
                            RefreshRateSwitchMode.OFF -> "Off"
                            RefreshRateSwitchMode.ON -> "On (All Modes)"
                            RefreshRateSwitchMode.SEAMLESS_ONLY -> "Seamless Only (API 31+)"
                        }
                    },
                    onSelect = onUpdateRefreshRateMode,
                )

                SettingsToggleRow(
                    title = "HDMI Resolution Switching",
                    subtitle = "Allows TV display resolution to match source video (auto-enables Refresh Rate Switching).",
                    icon = Icons.Rounded.DisplaySettings,
                    checked = playback.resolutionSwitching,
                    onCheckedChange = onUpdateResolutionSwitching,
                )

                SettingsToggleRow(
                    title = "Cinema Mode (Pre-Roll Intros)",
                    subtitle = "Plays server-configured cinema trailers or pre-roll clips before movies.",
                    icon = Icons.Rounded.MovieFilter,
                    checked = playback.cinemaMode,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(cinemaMode = enabled) } },
                )

                SettingsToggleRow(
                    title = "Auto-Enter Picture-in-Picture (Phone)",
                    subtitle = "Automatically minimizes active playback to PiP when pressing Home on phones.",
                    icon = Icons.Rounded.PictureInPictureAlt,
                    checked = playback.autoEnterPipOnPhone,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(autoEnterPipOnPhone = enabled) } },
                )

                SettingsToggleRow(
                    title = "Show Stats for Nerds Debug Overlay",
                    subtitle = "Displays live codec, decoder, bitrate, dropped frames, and display mode telemetry.",
                    icon = Icons.Rounded.BugReport,
                    checked = playback.showDebugOverlay,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(showDebugOverlay = enabled) } },
                )
            }
        }

        // 2. Next Up Timing, Pass-Out Protection & D-Pad Seek
        if (show(PlaybackSubTab.NEXT_UP_SEEK)) {
            SettingsGroupCard(
                eyebrow = "BINGE & PASS-OUT PROTECTION",
                title = "Next Up Timing & Auto-Play Cap",
                accentColor = SolsticePalette.TileCyan,
            ) {
                SettingsChoiceChipsRow(
                    title = "Show Next Up Overlay",
                    options = ShowNextUpWhen.entries,
                    selectedOption = playback.showNextUpWhen,
                    optionLabel = { mode ->
                        when (mode) {
                            ShowNextUpWhen.END_OF_PLAYBACK -> "End of Playback"
                            ShowNextUpWhen.DURING_CREDITS -> "During Credits (Outro)"
                            ShowNextUpWhen.NEVER -> "Never"
                        }
                    },
                    onSelect = { mode -> onUpdatePlayback { it.copy(showNextUpWhen = mode) } },
                )

                SettingsToggleRow(
                    title = "Auto-Play Next Episode",
                    subtitle = "Automatically begins the next episode when countdown finishes.",
                    checked = playback.autoPlayNext,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(autoPlayNext = enabled) } },
                )

                SettingsStepperRow(
                    title = "Auto-Play Countdown Delay",
                    subtitle = "Seconds before automatically advancing to the next episode.",
                    valueLabel = if (playback.autoPlayNextDelaySeconds == 0) "Immediate" else "${playback.autoPlayNextDelaySeconds}s",
                    progressFraction = playback.autoPlayNextDelaySeconds / 60f,
                    canDecrease = playback.autoPlayNextDelaySeconds > 0,
                    canIncrease = playback.autoPlayNextDelaySeconds < 60,
                    enabled = playback.autoPlayNext,
                    onDecrease = {
                        onUpdatePlayback { it.copy(autoPlayNextDelaySeconds = (it.autoPlayNextDelaySeconds - 5).coerceAtLeast(0)) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(autoPlayNextDelaySeconds = (it.autoPlayNextDelaySeconds + 5).coerceAtMost(60)) }
                    },
                )

                val selectedPassOut = SettingsCatalogConstants.PassOutProtectionOptionsMs.minBy {
                    kotlin.math.abs(it.first - playback.passOutProtectionMs)
                }
                SettingsChoiceChipsRow(
                    title = "Pass-Out Protection (Auto-Play Cap)",
                    subtitle = "Pauses auto-play after continuous unassisted viewing so episodes don't run all night.",
                    options = SettingsCatalogConstants.PassOutProtectionOptionsMs,
                    selectedOption = selectedPassOut,
                    optionLabel = { it.second },
                    onSelect = { (ms, _) -> onUpdatePlayback { it.copy(passOutProtectionMs = ms) } },
                )
            }

            SettingsGroupCard(
                eyebrow = "SEEK & CONTROLS",
                title = "D-Pad Seek Mode & Skip Durations",
                accentColor = SolsticePalette.TileCyan,
            ) {
                SettingsChoiceChipsRow(
                    title = "D-Pad Seek Mode (TV)",
                    options = DpadSeekMode.entries,
                    selectedOption = playback.dpadSeekMode,
                    optionLabel = { mode ->
                        when (mode) {
                            DpadSeekMode.MINIMAL -> "Minimal Seekbar"
                            DpadSeekMode.TRICKPLAY -> "Trickplay Thumbnails"
                            DpadSeekMode.NONE -> "Off"
                        }
                    },
                    onSelect = { mode -> onUpdatePlayback { it.copy(dpadSeekMode = mode) } },
                )

                val skipFwdSec = (playback.skipForwardMs / 1000L).toInt().coerceIn(5, 300)
                SettingsStepperRow(
                    title = "Skip Forward Duration",
                    valueLabel = "${skipFwdSec}s",
                    progressFraction = (skipFwdSec - 5f) / 295f,
                    canDecrease = skipFwdSec > 5,
                    canIncrease = skipFwdSec < 300,
                    onDecrease = {
                        onUpdatePlayback { it.copy(skipForwardMs = (skipFwdSec - 5).coerceAtLeast(5) * 1000L) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(skipForwardMs = (skipFwdSec + 5).coerceAtMost(300) * 1000L) }
                    },
                )

                val skipBackSec = (playback.skipBackMs / 1000L).toInt().coerceIn(5, 300)
                SettingsStepperRow(
                    title = "Skip Back Duration",
                    valueLabel = "${skipBackSec}s",
                    progressFraction = (skipBackSec - 5f) / 295f,
                    canDecrease = skipBackSec > 5,
                    canIncrease = skipBackSec < 300,
                    onDecrease = {
                        onUpdatePlayback { it.copy(skipBackMs = (skipBackSec - 5).coerceAtLeast(5) * 1000L) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(skipBackMs = (skipBackSec + 5).coerceAtMost(300) * 1000L) }
                    },
                )

                val skipResumeSec = (playback.skipBackOnResumeMs / 1000L).toInt().coerceIn(0, 10)
                SettingsStepperRow(
                    title = "Skip Back on Resume",
                    subtitle = "Rewinds briefly when resuming a paused movie or episode.",
                    valueLabel = if (skipResumeSec == 0) "Disabled" else "${skipResumeSec}s",
                    progressFraction = skipResumeSec / 10f,
                    canDecrease = skipResumeSec > 0,
                    canIncrease = skipResumeSec < 10,
                    onDecrease = {
                        onUpdatePlayback { it.copy(skipBackOnResumeMs = (skipResumeSec - 1).coerceAtLeast(0) * 1000L) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(skipBackOnResumeMs = (skipResumeSec + 1).coerceAtMost(10) * 1000L) }
                    },
                )

                SettingsToggleRow(
                    title = "One-Click Pause (TV Remote OK)",
                    subtitle = "Pressing OK/Center pauses immediately without opening the HUD first.",
                    icon = Icons.Rounded.TouchApp,
                    checked = playback.oneClickPause,
                    onCheckedChange = { enabled -> onUpdatePlayback { it.copy(oneClickPause = enabled) } },
                )

                val timeoutSec = (playback.controllerTimeoutMs / 1000L).toInt().coerceIn(1, 15)
                SettingsStepperRow(
                    title = "HUD Controller Timeout",
                    valueLabel = "${timeoutSec}s",
                    progressFraction = (timeoutSec - 1f) / 14f,
                    canDecrease = timeoutSec > 1,
                    canIncrease = timeoutSec < 15,
                    onDecrease = {
                        onUpdatePlayback { it.copy(controllerTimeoutMs = (timeoutSec - 1).coerceAtLeast(1) * 1000L) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(controllerTimeoutMs = (timeoutSec + 1).coerceAtMost(15) * 1000L) }
                    },
                )

                SettingsStepperRow(
                    title = "Seek Bar Steps",
                    subtitle = "Number of step increments across the timeline scrubber.",
                    valueLabel = "${playback.seekBarSteps} steps",
                    progressFraction = (playback.seekBarSteps - 4f) / 60f,
                    canDecrease = playback.seekBarSteps > 4,
                    canIncrease = playback.seekBarSteps < 64,
                    onDecrease = {
                        onUpdatePlayback { it.copy(seekBarSteps = (it.seekBarSteps - 4).coerceAtLeast(4)) }
                    },
                    onIncrease = {
                        onUpdatePlayback { it.copy(seekBarSteps = (it.seekBarSteps + 4).coerceAtMost(64)) }
                    },
                )
            }
        }

        // 3. ExoPlayer Overrides
        if (show(PlaybackSubTab.EXO_PLAYER)) {
            SettingsGroupCard(
                eyebrow = "EXOPLAYER (MEDIA3)",
                title = "ExoPlayer Decoder & Subtitle Overrides",
                subtitle = "Configure native FFmpeg/AV1 extensions, libass ASS/SSA rendering, PGS direct play, and H.264/HEVC levels.",
                accentColor = SolsticePalette.TileCyan,
            ) {
                SettingsChoiceChipsRow(
                    title = "FFmpeg Native Decoder Extension",
                    subtitle = "Decodes exotic audio/video codecs (DTS, TrueHD, FLAC, Vorbis) natively on-device.",
                    options = MediaExtensionStatus.entries,
                    selectedOption = exo.ffmpegExtension,
                    optionLabel = { status ->
                        when (status) {
                            MediaExtensionStatus.FALLBACK -> "Fallback (Recommended)"
                            MediaExtensionStatus.PREFERRED -> "Preferred"
                            MediaExtensionStatus.DISABLED -> "Disabled"
                        }
                    },
                    onSelect = { status -> onUpdateExoOverrides { it.copy(ffmpegExtension = status) } },
                )

                SettingsToggleRow(
                    title = "Software Decode AV1 (libdav1d)",
                    subtitle = "Enables software AV1 decoding on devices without hardware AV1 support.",
                    icon = Icons.Rounded.Bolt,
                    checked = exo.softwareDecodeAv1,
                    onCheckedChange = { enabled -> onUpdateExoOverrides { it.copy(softwareDecodeAv1 = enabled) } },
                )

                SettingsChoiceChipsRow(
                    title = "ASS / SSA Subtitle Playback Mode",
                    subtitle = "libass preserves full anime typesetting, fonts, and positioning without server burn-in.",
                    options = AssPlaybackMode.entries,
                    selectedOption = exo.assPlaybackMode,
                    optionLabel = { mode ->
                        when (mode) {
                            AssPlaybackMode.LIBASS -> "Direct Play (libass)"
                            AssPlaybackMode.EXO_PLAYER -> "ExoPlayer Built-In"
                            AssPlaybackMode.TRANSCODE -> "Transcode Burn-In"
                        }
                    },
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(assPlaybackMode = mode) } },
                )

                SettingsToggleRow(
                    title = "Direct Play PGS Image Subtitles",
                    subtitle = "Renders Blu-ray PGS subtitles on-device without forcing video transcoding.",
                    icon = Icons.Rounded.ClosedCaption,
                    checked = exo.directPlayPgs,
                    onCheckedChange = { enabled -> onUpdateExoOverrides { it.copy(directPlayPgs = enabled) } },
                )

                val avcIdx = SettingsCatalogConstants.AvcHevcLevelOptions.indexOfFirst { it.first == exo.avcLevelOverride }
                    .coerceAtLeast(0)
                SettingsStepperRow(
                    title = "H.264 / AVC Level Override",
                    valueLabel = SettingsCatalogConstants.AvcHevcLevelOptions[avcIdx].second,
                    progressFraction = avcIdx.toFloat() / SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex.toFloat(),
                    canDecrease = avcIdx > 0,
                    canIncrease = avcIdx < SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex,
                    onDecrease = {
                        val next = SettingsCatalogConstants.AvcHevcLevelOptions[(avcIdx - 1).coerceAtLeast(0)].first
                        onUpdateExoOverrides { it.copy(avcLevelOverride = next) }
                    },
                    onIncrease = {
                        val next = SettingsCatalogConstants.AvcHevcLevelOptions[(avcIdx + 1).coerceAtMost(SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex)].first
                        onUpdateExoOverrides { it.copy(avcLevelOverride = next) }
                    },
                )

                val hevcIdx = SettingsCatalogConstants.AvcHevcLevelOptions.indexOfFirst { it.first == exo.hevcLevelOverride }
                    .coerceAtLeast(0)
                SettingsStepperRow(
                    title = "H.265 / HEVC Level Override",
                    valueLabel = SettingsCatalogConstants.AvcHevcLevelOptions[hevcIdx].second,
                    progressFraction = hevcIdx.toFloat() / SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex.toFloat(),
                    canDecrease = hevcIdx > 0,
                    canIncrease = hevcIdx < SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex,
                    onDecrease = {
                        val next = SettingsCatalogConstants.AvcHevcLevelOptions[(hevcIdx - 1).coerceAtLeast(0)].first
                        onUpdateExoOverrides { it.copy(hevcLevelOverride = next) }
                    },
                    onIncrease = {
                        val next = SettingsCatalogConstants.AvcHevcLevelOptions[(hevcIdx + 1).coerceAtMost(SettingsCatalogConstants.AvcHevcLevelOptions.lastIndex)].first
                        onUpdateExoOverrides { it.copy(hevcLevelOverride = next) }
                    },
                )
            }
        }

        // 4. HDR & Dolby Vision Overrides
        if (show(PlaybackSubTab.HDR_DV)) {
            val isForceSdr = exo.hdr10Override == HdrOverrideMode.FORCE_DISABLE &&
                exo.hdr10PlusOverride == HdrOverrideMode.FORCE_DISABLE &&
                exo.doviProfile5Override == HdrOverrideMode.FORCE_DISABLE &&
                exo.doviProfile7Override == HdrOverrideMode.FORCE_DISABLE &&
                exo.doviProfile8Override == HdrOverrideMode.FORCE_DISABLE

            SettingsGroupCard(
                eyebrow = "HDR & DOLBY VISION",
                title = "HDR Tone-Mapping & Dolby Vision Bitstream Overrides",
                subtitle = "Control per-format HDR advertisement, DV Profile 7 -> 8.1 RPU conversion, HDR10+ fallback, or Force SDR.",
                accentColor = SolsticePalette.TileTangerine,
            ) {
                SettingsToggleRow(
                    title = "Force SDR (Disable All HDR & Dolby Vision)",
                    subtitle = "Forces Jellyfin server tone-mapping to SDR across all HDR10, HDR10+, and Dolby Vision streams.",
                    icon = Icons.Rounded.HdrOn,
                    checked = isForceSdr,
                    onCheckedChange = onSetForceSdr,
                )

                SettingsToggleRow(
                    title = "Convert Dolby Vision Profile 7 -> Profile 8.1",
                    subtitle = "Applies real-time RPU bitstream conversion for UHD Blu-ray Profile 7 rips on Profile 8 TVs.",
                    icon = Icons.Rounded.Tune,
                    checked = experimental.convertDolbyVisionProfile7,
                    onCheckedChange = { enabled ->
                        onUpdateExperimental { it.copy(convertDolbyVisionProfile7 = enabled) }
                    },
                )

                SettingsToggleRow(
                    title = "Prefer Dolby Vision over HDR10+ (HDR10+ Masking)",
                    subtitle = "Masks HDR10+ metadata on dual-layer files so displays fall back cleanly to Dolby Vision.",
                    checked = experimental.preferDolbyVisionOverHdr10Plus,
                    onCheckedChange = { enabled ->
                        onUpdateExperimental { it.copy(preferDolbyVisionOverHdr10Plus = enabled) }
                    },
                )

                SettingsToggleRow(
                    title = "Direct Play Invalid Dolby Vision (Jellyfin 10.11+)",
                    subtitle = "Allows direct play on files tagged DOVI_INVALID instead of forcing transcode.",
                    checked = experimental.directPlayInvalidDolbyVision,
                    onCheckedChange = { enabled ->
                        onUpdateExperimental { it.copy(directPlayInvalidDolbyVision = enabled) }
                    },
                )

                HdrOverrideRow(
                    title = "HDR10",
                    selected = exo.hdr10Override,
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(hdr10Override = mode) } },
                )
                HdrOverrideRow(
                    title = "HDR10+",
                    selected = exo.hdr10PlusOverride,
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(hdr10PlusOverride = mode) } },
                )
                HdrOverrideRow(
                    title = "Dolby Vision Profile 5",
                    selected = exo.doviProfile5Override,
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(doviProfile5Override = mode) } },
                )
                HdrOverrideRow(
                    title = "Dolby Vision Profile 7",
                    selected = exo.doviProfile7Override,
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(doviProfile7Override = mode) } },
                )
                HdrOverrideRow(
                    title = "Dolby Vision Profile 8",
                    selected = exo.doviProfile8Override,
                    onSelect = { mode -> onUpdateExoOverrides { it.copy(doviProfile8Override = mode) } },
                )
            }
        }

        // 5. MPV Config (`mpv.conf` editor + hardware decoding)
        if (show(PlaybackSubTab.MPV)) {
            SettingsGroupCard(
                eyebrow = "LIBMPV ENGINE",
                title = "MPV Hardware Decoding & mpv.conf Editor",
                subtitle = "Fine-tune libmpv rendering. Disable hardware decoding if a specific device crashes.",
                accentColor = SolsticePalette.TileViolet,
            ) {
                SettingsToggleRow(
                    title = "Hardware Video Decoding (hwdec)",
                    subtitle = "Uses MediaCodec hardware decoding inside libmpv (disable if experiencing crashes).",
                    icon = Icons.Rounded.Terminal,
                    checked = mpv.hardwareDecoding,
                    onCheckedChange = { enabled -> onUpdateMpv { it.copy(hardwareDecoding = enabled) } },
                )

                SettingsToggleRow(
                    title = "Use gpu-next Renderer",
                    subtitle = "Enables modern libplacebo gpu-next video output backend for tone-mapping & shaders.",
                    checked = mpv.useGpuNext,
                    onCheckedChange = { enabled -> onUpdateMpv { it.copy(useGpuNext = enabled) } },
                )

                SolsticeTextField(
                    value = mpvConfDraft,
                    onValueChange = { mpvConfDraft = it },
                    label = "Custom mpv.conf",
                    placeholder = "vo=gpu\nhwdec=mediacodec-copy\ndeband=yes",
                    singleLine = false,
                    minLines = 4,
                    maxLines = 8,
                )

                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val snippets = listOf(
                        "hwdec=mediacodec-copy",
                        "deband=yes",
                        "scale=ewa_lanczossharp",
                        "target-trc=auto",
                    )
                    snippets.forEach { snippet ->
                        SolsticeFilterChip(
                            label = "+ $snippet",
                            selected = mpvConfDraft.contains(snippet),
                            onClick = {
                                if (!mpvConfDraft.contains(snippet)) {
                                    mpvConfDraft = if (mpvConfDraft.isBlank()) snippet else "$mpvConfDraft\n$snippet"
                                }
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .solsticeFocusGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SolsticePrimaryPillButton(
                        text = "Save mpv.conf",
                        icon = Icons.Rounded.Save,
                        onClick = {
                            onUpdateMpv { it.copy(customMpvConf = mpvConfDraft) }
                            onSaveMpvConfFile(mpvConfDraft)
                        },
                    )
                    SolsticeGlassPillButton(
                        text = "Clear Config",
                        onClick = {
                            mpvConfDraft = ""
                            onUpdateMpv { it.copy(customMpvConf = "") }
                            onSaveMpvConfFile("")
                        },
                    )
                }
            }
        }

        // 6. Experimental Pipeline Settings
        if (show(PlaybackSubTab.EXPERIMENTAL)) {
            SettingsGroupCard(
                eyebrow = "EXPERIMENTAL",
                title = "Advanced Engine Experiments",
                subtitle = "Low-level Media3 / Android AudioTrack flags for specialized AV receivers and TV panels.",
                accentColor = SolsticePalette.TileRose,
            ) {
                SettingsToggleRow(
                    title = "Enable Experimental Settings",
                    subtitle = "Unlocks experimental Media3 tunneling and audio offload switches.",
                    icon = Icons.Rounded.Science,
                    checked = experimental.enabled,
                    onCheckedChange = { enabled -> onUpdateExperimental { it.copy(enabled = enabled) } },
                )

                SettingsToggleRow(
                    title = "Video Tunneling (Media3)",
                    subtitle = "Uses Android TV hardware tunneled video playback pipeline for lower jitter.",
                    checked = experimental.videoTunnelingEnabled,
                    enabled = experimental.enabled,
                    onCheckedChange = { enabled -> onUpdateExperimental { it.copy(videoTunnelingEnabled = enabled) } },
                )

                val ac3SurroundEligible = experimental.enabled && exo.ac3Supported && !exo.downmixStereo
                SettingsToggleRow(
                    title = "Prefer AC3 for Surround Transcoding",
                    subtitle = if (exo.ac3Supported && !exo.downmixStereo) {
                        "Transcodes unsupported >2ch tracks to AC3 5.1 instead of stereo."
                    } else {
                        "Requires AC3 Supported = On and Multichannel (non-stereo downmix)."
                    },
                    checked = experimental.preferAc3Surround,
                    enabled = ac3SurroundEligible,
                    onCheckedChange = { enabled -> onUpdateExperimental { it.copy(preferAc3Surround = enabled) } },
                )

                SettingsToggleRow(
                    title = "Disable Android Audio Offload",
                    subtitle = "Workaround for receivers experiencing crackling or silence during offload.",
                    checked = experimental.disableAudioOffload,
                    enabled = experimental.enabled,
                    onCheckedChange = { enabled -> onUpdateExperimental { it.copy(disableAudioOffload = enabled) } },
                )
            }
        }
    }
}

@Composable
private fun HdrOverrideRow(
    title: String,
    selected: HdrOverrideMode,
    onSelect: (HdrOverrideMode) -> Unit,
) {
    SettingsChoiceChipsRow(
        title = title,
        options = HdrOverrideMode.entries,
        selectedOption = selected,
        optionLabel = { mode ->
            when (mode) {
                HdrOverrideMode.AUTO -> "Auto"
                HdrOverrideMode.FORCE_ENABLE -> "Force Enable"
                HdrOverrideMode.FORCE_DISABLE -> "Force Disable"
            }
        },
        onSelect = onSelect,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkipSegmentsSettingsSection(
    state: SettingsUiState,
    onUpdateSkipSegment: (MediaSegmentType, SkipSegmentBehavior) -> Unit,
    onApplyPreset: (SkipSegmentBehavior, SkipSegmentBehavior, SkipSegmentBehavior, SkipSegmentBehavior, SkipSegmentBehavior, String) -> Unit,
    onUpdatePlayback: ((PlaybackPreferences) -> PlaybackPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    val playback = state.preferences.playback
    val segments = playback.skipSegments

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        SettingsGroupCard(
            eyebrow = "MEDIA SEGMENTS",
            title = "Per-Segment Skip Behavior",
            subtitle = "Configure Auto-Skip, Ask to Skip (floating pill), or Off independently for all 5 Jellyfin MediaSegment types.",
            accentColor = SolsticePalette.TileTangerine,
        ) {
            // Quick Presets Row
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .solsticeFocusGroup(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SolsticeGlassPillButton(
                    text = "Binge (Auto-Skip All)",
                    height = 40.dp,
                    onClick = {
                        onApplyPreset(
                            SkipSegmentBehavior.AUTO_SKIP,
                            SkipSegmentBehavior.AUTO_SKIP,
                            SkipSegmentBehavior.AUTO_SKIP,
                            SkipSegmentBehavior.AUTO_SKIP,
                            SkipSegmentBehavior.AUTO_SKIP,
                            "Binge (Auto-Skip All)",
                        )
                    },
                )
                SolsticeGlassPillButton(
                    text = "Balanced (Ask Intro/Outro)",
                    height = 40.dp,
                    onClick = {
                        onApplyPreset(
                            SkipSegmentBehavior.ASK_TO_SKIP,
                            SkipSegmentBehavior.ASK_TO_SKIP,
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.ASK_TO_SKIP,
                            "Balanced",
                        )
                    },
                )
                SolsticeGlassPillButton(
                    text = "Purist (All Off)",
                    height = 40.dp,
                    onClick = {
                        onApplyPreset(
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.OFF,
                            SkipSegmentBehavior.OFF,
                            "Purist (All Off)",
                        )
                    },
                )
            }

            val orderedSegments = listOf(
                Triple(MediaSegmentType.INTRO, "Intro / Opening Credits", segments.intro),
                Triple(MediaSegmentType.OUTRO, "Outro / End Credits", segments.outro),
                Triple(MediaSegmentType.RECAP, "Previously On / Recap", segments.recap),
                Triple(MediaSegmentType.PREVIEW, "Next-Episode Preview", segments.preview),
                Triple(MediaSegmentType.COMMERCIAL, "Commercial Breaks", segments.commercial),
            )

            orderedSegments.forEach { (type, title, currentBehavior) ->
                SettingsChoiceChipsRow(
                    title = title,
                    options = listOf(
                        SkipSegmentBehavior.AUTO_SKIP,
                        SkipSegmentBehavior.ASK_TO_SKIP,
                        SkipSegmentBehavior.OFF,
                    ),
                    selectedOption = currentBehavior,
                    optionLabel = { behavior ->
                        when (behavior) {
                            SkipSegmentBehavior.AUTO_SKIP -> "Auto-Skip"
                            SkipSegmentBehavior.ASK_TO_SKIP -> "Ask to Skip"
                            SkipSegmentBehavior.OFF -> "Off"
                        }
                    },
                    onSelect = { selected -> onUpdateSkipSegment(type, selected) },
                )
            }
        }

        SettingsGroupCard(
            eyebrow = "TIMING & COUNTDOWN",
            title = "Skip Toast & Credits Countdown Timing",
            subtitle = "Control how long skip pills stay visible and how Outro segments trigger Next Up.",
            accentColor = SolsticePalette.TileTangerine,
        ) {
            SettingsChoiceChipsRow(
                title = "Outro / Credits Next Up Behavior",
                subtitle = "When set to During Credits, an Outro MediaSegment triggers Next Up immediately.",
                options = ShowNextUpWhen.entries,
                selectedOption = playback.showNextUpWhen,
                optionLabel = { mode ->
                    when (mode) {
                        ShowNextUpWhen.END_OF_PLAYBACK -> "End of Playback"
                        ShowNextUpWhen.DURING_CREDITS -> "During Credits"
                        ShowNextUpWhen.NEVER -> "Never"
                    }
                },
                onSelect = { mode -> onUpdatePlayback { it.copy(showNextUpWhen = mode) } },
            )

            SettingsStepperRow(
                title = "Countdown Delay (Next Up / Credits)",
                subtitle = "Countdown window before auto-advancing to the next episode.",
                valueLabel = if (playback.autoPlayNextDelaySeconds == 0) "Immediate" else "${playback.autoPlayNextDelaySeconds}s",
                progressFraction = playback.autoPlayNextDelaySeconds / 60f,
                canDecrease = playback.autoPlayNextDelaySeconds > 0,
                canIncrease = playback.autoPlayNextDelaySeconds < 60,
                onDecrease = {
                    onUpdatePlayback { it.copy(autoPlayNextDelaySeconds = (it.autoPlayNextDelaySeconds - 5).coerceAtLeast(0)) }
                },
                onIncrease = {
                    onUpdatePlayback { it.copy(autoPlayNextDelaySeconds = (it.autoPlayNextDelaySeconds + 5).coerceAtMost(60)) }
                },
            )

            val toastSec = (playback.controllerTimeoutMs / 1000L).toInt().coerceIn(1, 15)
            SettingsStepperRow(
                title = "Overlay / Skip Toast Visibility",
                subtitle = "How long on-screen controls and skip notifications remain visible.",
                valueLabel = "${toastSec}s",
                progressFraction = (toastSec - 1f) / 14f,
                canDecrease = toastSec > 1,
                canIncrease = toastSec < 15,
                onDecrease = {
                    onUpdatePlayback { it.copy(controllerTimeoutMs = (toastSec - 1).coerceAtLeast(1) * 1000L) }
                },
                onIncrease = {
                    onUpdatePlayback { it.copy(controllerTimeoutMs = (toastSec + 1).coerceAtMost(15) * 1000L) }
                },
            )
        }
    }
}

private fun MaxResolutionLimit.displayLabel(): String = when (this) {
    MaxResolutionLimit.NO_LIMIT -> "No Limit"
    MaxResolutionLimit.UHD_8K -> "8K (4320p)"
    MaxResolutionLimit.UHD_4K -> "4K (2160p)"
    MaxResolutionLimit.FHD_1080P -> "1080p"
    MaxResolutionLimit.HD_720P -> "720p"
    MaxResolutionLimit.SD_576P -> "576p"
    MaxResolutionLimit.SD_480P -> "480p"
    MaxResolutionLimit.SD_360P -> "360p"
}
