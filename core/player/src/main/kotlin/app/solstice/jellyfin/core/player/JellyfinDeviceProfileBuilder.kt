package app.solstice.jellyfin.core.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import app.solstice.jellyfin.core.model.AssPlaybackMode
import app.solstice.jellyfin.core.model.AudioSinkCapability
import app.solstice.jellyfin.core.model.ExoPlayerOverrides
import app.solstice.jellyfin.core.model.ExperimentalPreferences
import app.solstice.jellyfin.core.model.HdrFormatSupport
import app.solstice.jellyfin.core.model.HdrOverrideMode
import app.solstice.jellyfin.core.model.MaxResolutionLimit
import app.solstice.jellyfin.core.model.PlaybackPreferences
import app.solstice.jellyfin.core.network.jellyfin.JellyfinVersionPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import org.jellyfin.sdk.model.api.CodecProfile
import org.jellyfin.sdk.model.api.CodecType
import org.jellyfin.sdk.model.api.DeviceProfile
import org.jellyfin.sdk.model.api.DirectPlayProfile
import org.jellyfin.sdk.model.api.DlnaProfileType
import org.jellyfin.sdk.model.api.EncodingContext
import org.jellyfin.sdk.model.api.MediaStreamProtocol
import org.jellyfin.sdk.model.api.ProfileCondition
import org.jellyfin.sdk.model.api.ProfileConditionType
import org.jellyfin.sdk.model.api.ProfileConditionValue
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import org.jellyfin.sdk.model.api.SubtitleProfile
import org.jellyfin.sdk.model.api.TranscodeSeekInfo
import org.jellyfin.sdk.model.api.TranscodingProfile
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Immutable snapshot of hardware decoding, HDR display, and audio sink capabilities.
 * Kept pure/data-driven so [JellyfinDeviceProfileBuilder] can be unit-tested across
 * Fire TV, Shield TV, Pixel Phone, and Jellyfin 10.10 vs 10.11+ matrices deterministically.
 */
data class HardwareCapabilitiesSnapshot(
    val deviceModel: String = Build.MODEL.orEmpty(),
    val apiLevel: Int = Build.VERSION.SDK_INT,
    val supportsHdr10: Boolean = true,
    val supportsHdr10Plus: Boolean = false,
    val supportsHlg: Boolean = true,
    val supportsDolbyVision: Boolean = false,
    val supportsDolbyVisionProfile5: Boolean = supportsDolbyVision,
    val supportsDolbyVisionProfile7: Boolean = false,
    val supportsDolbyVisionProfile8: Boolean = supportsDolbyVision,
    val supportsAv1Hardware: Boolean = false,
    val supportsVp9Hardware: Boolean = true,
    val supportsHevcMain10: Boolean = true,
    val maxAvcLevel: Int = 51, // Level 5.1 (51 = 5.1 * 10 in Jellyfin)
    val maxHevcLevel: Int = 153, // Level 5.1 (30 * 5.1 = 153 in Jellyfin HEVC level units)
    val maxAudioChannels: Int = 8,
    val supportsAc3Passthrough: Boolean = true,
    val supportsEac3Passthrough: Boolean = true,
    val supportsDtsPassthrough: Boolean = false,
    val supportsTrueHdPassthrough: Boolean = false,
    val audioSinkCapabilities: List<AudioSinkCapability> = emptyList(),
)

/**
 * Inspects Android runtime hardware codecs, display HDR capabilities, and audio sinks.
 */
@Singleton
class AndroidHardwareCapabilitiesProvider @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    @Volatile
    private var cachedSnapshot: HardwareCapabilitiesSnapshot? = null

    fun snapshot(forceRefresh: Boolean = false): HardwareCapabilitiesSnapshot {
        if (!forceRefresh) {
            cachedSnapshot?.let { return it }
        }
        val probed = probeRuntime()
        cachedSnapshot = probed
        return probed
    }

    private fun probeRuntime(): HardwareCapabilitiesSnapshot {
        val displayHdrTypes = queryDisplayHdrTypes()
        val hasHdr10 = Display.HdrCapabilities.HDR_TYPE_HDR10 in displayHdrTypes
        val hasHdr10Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS in displayHdrTypes
        val hasHlg = Display.HdrCapabilities.HDR_TYPE_HLG in displayHdrTypes
        val hasDoviDisplay = Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in displayHdrTypes

        val codecs = runCatching {
            MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.filter { !it.isEncoder }
        }.getOrDefault(emptyList())

        val doviProfiles = collectSupportedProfiles(codecs, "video/dolby-vision")
        val hasDoviDecoder = doviProfiles.isNotEmpty()
        val doviP5 = hasDoviDisplay && hasDoviDecoder &&
            (MediaCodecInfo.CodecProfileLevel.DolbyVisionProfileDvheStn in doviProfiles ||
                MediaCodecInfo.CodecProfileLevel.DolbyVisionProfileDvavSe in doviProfiles)
        val doviP7 = hasDoviDisplay && hasDoviDecoder &&
            MediaCodecInfo.CodecProfileLevel.DolbyVisionProfileDvheDtb in doviProfiles
        val doviP8 = hasDoviDisplay && hasDoviDecoder &&
            MediaCodecInfo.CodecProfileLevel.DolbyVisionProfileDvheSt in doviProfiles

        val hasHevcMain10 = collectSupportedProfiles(codecs, MediaFormatMime.HEVC).any {
            it == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 ||
                it == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10 ||
                it == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10Plus
        }
        val hasAv1Hw = codecs.any { info ->
            info.supportedTypes.any { it.equals(MediaFormatMime.AV1, ignoreCase = true) } &&
                !isSoftwareCodec(info.name)
        }
        val hasVp9Hw = codecs.any { info ->
            info.supportedTypes.any { it.equals(MediaFormatMime.VP9, ignoreCase = true) } &&
                !isSoftwareCodec(info.name)
        }

        val audioEncodings = probeAudioEncodings()
        val supportsAc3 = AudioFormat.ENCODING_AC3 in audioEncodings
        val supportsEac3 = AudioFormat.ENCODING_E_AC3 in audioEncodings ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
                AudioFormat.ENCODING_E_AC3_JOC in audioEncodings)
        val supportsDts = AudioFormat.ENCODING_DTS in audioEncodings ||
            AudioFormat.ENCODING_DTS_HD in audioEncodings
        val supportsTrueHd = AudioFormat.ENCODING_DOLBY_TRUEHD in audioEncodings

        val sinkCapabilities = audioEncodings.map { enc ->
            AudioSinkCapability(
                encodingName = encodingName(enc),
                maxChannels = when (enc) {
                    AudioFormat.ENCODING_DOLBY_TRUEHD,
                    AudioFormat.ENCODING_E_AC3,
                    AudioFormat.ENCODING_E_AC3_JOC,
                    AudioFormat.ENCODING_DTS_HD,
                    -> 8
                    AudioFormat.ENCODING_AC3,
                    AudioFormat.ENCODING_DTS,
                    -> 6
                    else -> 2
                },
                isPassthroughSupported = enc != AudioFormat.ENCODING_PCM_16BIT &&
                    enc != AudioFormat.ENCODING_PCM_FLOAT,
            )
        }

        val maxChannels = sinkCapabilities.maxOfOrNull { it.maxChannels } ?: 6

        return HardwareCapabilitiesSnapshot(
            deviceModel = Build.MODEL.orEmpty(),
            apiLevel = Build.VERSION.SDK_INT,
            supportsHdr10 = hasHdr10,
            supportsHdr10Plus = hasHdr10Plus,
            supportsHlg = hasHlg,
            supportsDolbyVision = hasDoviDisplay && hasDoviDecoder,
            supportsDolbyVisionProfile5 = doviP5 || (hasDoviDisplay && hasDoviDecoder),
            supportsDolbyVisionProfile7 = doviP7,
            supportsDolbyVisionProfile8 = doviP8 || (hasDoviDisplay && hasDoviDecoder),
            supportsAv1Hardware = hasAv1Hw,
            supportsVp9Hardware = hasVp9Hw,
            supportsHevcMain10 = hasHevcMain10,
            maxAvcLevel = detectMaxAvcLevel(codecs),
            maxHevcLevel = detectMaxHevcLevel(codecs),
            maxAudioChannels = maxChannels.coerceIn(2, 8),
            supportsAc3Passthrough = supportsAc3,
            supportsEac3Passthrough = supportsEac3,
            supportsDtsPassthrough = supportsDts,
            supportsTrueHdPassthrough = supportsTrueHd,
            audioSinkCapabilities = sinkCapabilities,
        )
    }

    @Suppress("DEPRECATION")
    private fun queryDisplayHdrTypes(): Set<Int> = runCatching {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        display?.hdrCapabilities?.supportedHdrTypes?.toSet() ?: emptySet()
    }.getOrDefault(emptySet())

    private fun collectSupportedProfiles(codecs: List<MediaCodecInfo>, mime: String): Set<Int> {
        val result = mutableSetOf<Int>()
        for (codec in codecs) {
            if (codec.supportedTypes.none { it.equals(mime, ignoreCase = true) }) continue
            runCatching {
                codec.getCapabilitiesForType(mime).profileLevels.forEach { pl ->
                    result += pl.profile
                }
            }
        }
        return result
    }

    private fun detectMaxAvcLevel(codecs: List<MediaCodecInfo>): Int {
        var maxLevel = 41
        for (codec in codecs) {
            if (codec.supportedTypes.none { it.equals(MediaFormatMime.AVC, ignoreCase = true) }) continue
            runCatching {
                val levels = codec.getCapabilitiesForType(MediaFormatMime.AVC).profileLevels
                for (pl in levels) {
                    val mapped = when {
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel62 -> 62
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel61 -> 61
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel6 -> 60
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel52 -> 52
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel51 -> 51
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel5 -> 50
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel42 -> 42
                        pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel41 -> 41
                        else -> 40
                    }
                    if (mapped > maxLevel) maxLevel = mapped
                }
            }
        }
        return maxLevel
    }

    private fun detectMaxHevcLevel(codecs: List<MediaCodecInfo>): Int {
        var maxLevel = 150 // Level 5.0 (30 * 5.0)
        for (codec in codecs) {
            if (codec.supportedTypes.none { it.equals(MediaFormatMime.HEVC, ignoreCase = true) }) continue
            runCatching {
                val levels = codec.getCapabilitiesForType(MediaFormatMime.HEVC).profileLevels
                for (pl in levels) {
                    val mapped = when {
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel62 -> 186
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel61 -> 183
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel6 -> 180
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel52 -> 156
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel51 -> 153
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel5 -> 150
                        pl.level >= MediaCodecInfo.CodecProfileLevel.HEVCMainTierLevel41 -> 123
                        else -> 120
                    }
                    if (mapped > maxLevel) maxLevel = mapped
                }
            }
        }
        return maxLevel
    }

    private fun probeAudioEncodings(): Set<Int> = runCatching {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return emptySet()
        val found = mutableSetOf<Int>()
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).forEach { device ->
            if (device.type == AudioDeviceInfo.TYPE_HDMI ||
                device.type == AudioDeviceInfo.TYPE_HDMI_ARC ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    device.type == AudioDeviceInfo.TYPE_HDMI_EARC) ||
                device.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
            ) {
                device.encodings.forEach { found += it }
            }
        }
        found
    }.getOrDefault(emptySet())

    private fun isSoftwareCodec(name: String): Boolean {
        val lower = name.lowercase()
        return lower.startsWith("omx.google.") ||
            lower.startsWith("c2.android.") ||
            lower.startsWith("c2.google.") ||
            lower.contains("ffmpeg") ||
            lower.contains("dav1d") ||
            lower.contains("sw")
    }

    private fun encodingName(encoding: Int): String = when (encoding) {
        AudioFormat.ENCODING_PCM_16BIT -> "PCM 16-bit"
        AudioFormat.ENCODING_PCM_FLOAT -> "PCM Float"
        AudioFormat.ENCODING_AC3 -> "Dolby Digital (AC-3)"
        AudioFormat.ENCODING_E_AC3 -> "Dolby Digital+ (E-AC-3)"
        AudioFormat.ENCODING_E_AC3_JOC -> "Dolby Atmos (E-AC-3 JOC)"
        AudioFormat.ENCODING_DTS -> "DTS"
        AudioFormat.ENCODING_DTS_HD -> "DTS-HD"
        AudioFormat.ENCODING_DOLBY_TRUEHD -> "Dolby TrueHD"
        else -> "Encoding #$encoding"
    }

    private object MediaFormatMime {
        const val AVC = "video/avc"
        const val HEVC = "video/hevc"
        const val VP9 = "video/x-vnd.on2.vp9"
        const val AV1 = "video/av01"
    }
}

/**
 * Builds accurate Jellyfin `DeviceProfile` definitions for Solstice with full Wholphin parity
 * and battle-tested server/hardware edge-case guards:
 *
 * - **Edge Case #1**: Always sets explicit `maxAudioChannels` (`"2"` when downmixing stereo,
 *   else `"6"`/`"8"`) on video `TranscodingProfile` so Jellyfin never falls back to 128 kbps audio.
 * - **Edge Case #2**: Pairs `VIDEO_RANGE_TYPE NOT_EQUALS` with `applyConditions` `EQUALS_ANY`
 *   on unsupported HDR range sets so Jellyfin's `StreamBuilder` activates tone-mapping cleanly.
 * - **Edge Case #3**: Guards Jellyfin 10.11+ `VideoRangeType` strings (`DOVI_INVALID`,
 *   `DOVI_WITH_EL`, `DOVI_WITH_HDR10_PLUS`, `DOVI_WITH_EL_HDR10_PLUS`) behind
 *   [JellyfinVersionPolicy.supportsJellyfin1011VideoRanges].
 * - **Edge Case #4**: Applies known Amazon Fire TV hardware workarounds (`AFTKA`, `AFTKM`,
 *   `AFTKRT`, `AFTMA08C15`, `AFTMM`).
 * - **Edge Case #5**: Restricts `SubtitleDeliveryMethod.HLS` strictly to `vtt` / `webvtt` so
 *   Jellyfin never rewrites ASS/SRT into stripped WebVTT.
 */
@Singleton
class JellyfinDeviceProfileBuilder @Inject constructor(
    private val hardwareCapabilitiesProvider: AndroidHardwareCapabilitiesProvider,
) {
    fun build(
        playbackPreferences: PlaybackPreferences,
        experimentalPreferences: ExperimentalPreferences = ExperimentalPreferences(),
        serverVersion: String? = null,
        maxBitrateOverrideBps: Long? = null,
        capabilities: HardwareCapabilitiesSnapshot = hardwareCapabilitiesProvider.snapshot(),
    ): DeviceProfile {
        val overrides = playbackPreferences.exoPlayerOverrides
        val effectiveBitrateBps = (maxBitrateOverrideBps ?: playbackPreferences.maxBitrateBps)
            .coerceIn(MIN_BITRATE_BPS, Int.MAX_VALUE.toLong())
            .toInt()
        val effectiveMaxAudioChannels = resolveMaxAudioChannels(
            playbackPreferences = playbackPreferences,
            overrides = overrides,
            capabilities = capabilities,
        )
        val allowPreferAc3Surround = experimentalPreferences.enabled &&
            experimentalPreferences.preferAc3Surround &&
            overrides.ac3Supported &&
            !overrides.downmixStereo

        val videoCodecs = buildSupportedVideoCodecs(overrides, capabilities)
        val directPlayAudioCodecs = buildDirectPlayAudioCodecs(
            playbackPreferences = playbackPreferences,
            overrides = overrides,
            capabilities = capabilities,
            preferAc3Surround = allowPreferAc3Surround,
        )
        val transcodeAudioCodecs = buildTranscodeAudioCodecs(
            overrides = overrides,
            preferAc3Surround = allowPreferAc3Surround,
        )

        val directPlayProfiles = buildDirectPlayProfiles(
            videoCodecs = videoCodecs,
            audioCodecs = directPlayAudioCodecs,
        )
        val transcodingProfiles = buildTranscodingProfiles(
            videoCodecs = videoCodecs,
            audioCodecs = transcodeAudioCodecs,
            maxAudioChannels = effectiveMaxAudioChannels,
        )
        val codecProfiles = buildCodecProfiles(
            playbackPreferences = playbackPreferences,
            overrides = overrides,
            experimental = experimentalPreferences,
            capabilities = capabilities,
            serverVersion = serverVersion,
            allowPreferAc3Surround = allowPreferAc3Surround,
        )
        val subtitleProfiles = buildSubtitleProfiles(overrides)

        return DeviceProfile(
            name = "Solstice Android (${capabilities.deviceModel.ifBlank { "Device" }})",
            maxStreamingBitrate = effectiveBitrateBps,
            maxStaticBitrate = effectiveBitrateBps,
            musicStreamingTranscodingBitrate = MUSIC_TRANSCODE_BITRATE_BPS,
            maxStaticMusicBitrate = effectiveBitrateBps,
            directPlayProfiles = directPlayProfiles,
            transcodingProfiles = transcodingProfiles,
            containerProfiles = emptyList(),
            codecProfiles = codecProfiles,
            subtitleProfiles = subtitleProfiles,
        )
    }

    /**
     * Produces a human-readable HDR support matrix for Settings / Diagnostics UI.
     */
    fun evaluateHdrSupportMatrix(
        overrides: ExoPlayerOverrides,
        capabilities: HardwareCapabilitiesSnapshot = hardwareCapabilitiesProvider.snapshot(),
    ): List<HdrFormatSupport> = listOf(
        HdrFormatSupport(
            formatName = "HDR10",
            isDeviceSupported = capabilities.supportsHdr10,
            overrideMode = overrides.hdr10Override,
            isEffectivelyEnabled = resolveHdrEnabled(capabilities.supportsHdr10, overrides.hdr10Override),
        ),
        HdrFormatSupport(
            formatName = "HDR10+",
            isDeviceSupported = capabilities.supportsHdr10Plus,
            overrideMode = overrides.hdr10PlusOverride,
            isEffectivelyEnabled = resolveHdrEnabled(capabilities.supportsHdr10Plus, overrides.hdr10PlusOverride),
        ),
        HdrFormatSupport(
            formatName = "Dolby Vision Profile 5",
            isDeviceSupported = capabilities.supportsDolbyVisionProfile5,
            overrideMode = overrides.doviProfile5Override,
            isEffectivelyEnabled = resolveHdrEnabled(
                capabilities.supportsDolbyVisionProfile5,
                overrides.doviProfile5Override,
            ),
        ),
        HdrFormatSupport(
            formatName = "Dolby Vision Profile 7",
            isDeviceSupported = capabilities.supportsDolbyVisionProfile7,
            overrideMode = overrides.doviProfile7Override,
            isEffectivelyEnabled = resolveHdrEnabled(
                capabilities.supportsDolbyVisionProfile7,
                overrides.doviProfile7Override,
            ),
        ),
        HdrFormatSupport(
            formatName = "Dolby Vision Profile 8",
            isDeviceSupported = capabilities.supportsDolbyVisionProfile8,
            overrideMode = overrides.doviProfile8Override,
            isEffectivelyEnabled = resolveHdrEnabled(
                capabilities.supportsDolbyVisionProfile8,
                overrides.doviProfile8Override,
            ),
        ),
    )

    internal fun computeUnsupportedVideoRangeTypes(
        overrides: ExoPlayerOverrides,
        experimental: ExperimentalPreferences,
        capabilities: HardwareCapabilitiesSnapshot,
        serverVersion: String?,
    ): Set<String> {
        val is1011Plus = JellyfinVersionPolicy.supportsJellyfin1011VideoRanges(serverVersion)
        val hdr10Enabled = resolveHdrEnabled(capabilities.supportsHdr10, overrides.hdr10Override)
        val hdr10PlusEnabled = resolveHdrEnabled(capabilities.supportsHdr10Plus, overrides.hdr10PlusOverride)
        val hlgEnabled = capabilities.supportsHlg || hdr10Enabled

        val doviP5Enabled = resolveHdrEnabled(
            capabilities.supportsDolbyVisionProfile5,
            overrides.doviProfile5Override,
        )
        val convertP7ToP8 = experimental.enabled && experimental.convertDolbyVisionProfile7
        val doviP8Enabled = resolveHdrEnabled(
            capabilities.supportsDolbyVisionProfile8,
            overrides.doviProfile8Override,
        )
        val doviP7Enabled = resolveHdrEnabled(
            capabilities.supportsDolbyVisionProfile7,
            overrides.doviProfile7Override,
        ) || (convertP7ToP8 && doviP8Enabled)

        val anyDoviEnabled = doviP5Enabled || doviP7Enabled || doviP8Enabled
        val unsupported = linkedSetOf<String>()

        if (!hdr10Enabled) {
            unsupported += "HDR10"
        }
        if (!hdr10PlusEnabled) {
            unsupported += "HDR10Plus"
        }
        if (!hlgEnabled) {
            unsupported += "HLG"
        }
        if (!doviP5Enabled && !anyDoviEnabled) {
            unsupported += "DOVI"
        } else if (!doviP5Enabled) {
            unsupported += "DOVI"
        }
        if (!doviP8Enabled && !hdr10Enabled) {
            unsupported += "DOVIWithHDR10"
        }
        if (!doviP8Enabled && !hlgEnabled) {
            unsupported += "DOVIWithHLG"
        }
        if (!doviP8Enabled) {
            unsupported += "DOVIWithSDR"
        }

        // Edge Case #3: Only emit Jellyfin 10.11+ VideoRangeType identifiers when server >= 10.11.0
        if (is1011Plus) {
            if (!doviP7Enabled) {
                unsupported += "DOVIWithEL"
            }
            val maskHdr10Plus = experimental.enabled && experimental.preferDolbyVisionOverHdr10Plus
            val hasFireTvDoviHdr10PlusBug = capabilities.deviceModel in FIRE_TV_DOVI_HDR10_PLUS_DEFECT_MODELS

            if ((!doviP8Enabled && !hdr10PlusEnabled) ||
                (hasFireTvDoviHdr10PlusBug && !maskHdr10Plus && overrides.doviProfile8Override == HdrOverrideMode.AUTO)
            ) {
                unsupported += "DOVIWithHDR10Plus"
            }
            if ((!doviP7Enabled && !hdr10PlusEnabled) ||
                (hasFireTvDoviHdr10PlusBug && !maskHdr10Plus && overrides.doviProfile7Override == HdrOverrideMode.AUTO)
            ) {
                unsupported += "DOVIWithELHDR10Plus"
            }
            val allowInvalidDovi = experimental.enabled && experimental.directPlayInvalidDolbyVision
            if (!allowInvalidDovi) {
                unsupported += "DOVIInvalid"
            }
        }

        return unsupported
    }

    private fun resolveHdrEnabled(deviceSupported: Boolean, override: HdrOverrideMode): Boolean =
        when (override) {
            HdrOverrideMode.AUTO -> deviceSupported
            HdrOverrideMode.FORCE_ENABLE -> true
            HdrOverrideMode.FORCE_DISABLE -> false
        }

    private fun resolveMaxAudioChannels(
        playbackPreferences: PlaybackPreferences,
        overrides: ExoPlayerOverrides,
        capabilities: HardwareCapabilitiesSnapshot,
    ): Int {
        if (overrides.downmixStereo) return 2
        if (!playbackPreferences.audioPassthrough) {
            return capabilities.maxAudioChannels.coerceAtMost(6).coerceAtLeast(2)
        }
        return capabilities.maxAudioChannels.coerceIn(2, 8)
    }

    private fun buildSupportedVideoCodecs(
        overrides: ExoPlayerOverrides,
        capabilities: HardwareCapabilitiesSnapshot,
    ): List<String> = buildList {
        add("h264")
        add("hevc")
        if (capabilities.supportsVp9Hardware) add("vp9")
        if (capabilities.supportsAv1Hardware || overrides.softwareDecodeAv1) add("av1")
        add("vp8")
        add("mpeg2video")
        add("mpeg4")
    }

    private fun buildDirectPlayAudioCodecs(
        playbackPreferences: PlaybackPreferences,
        overrides: ExoPlayerOverrides,
        capabilities: HardwareCapabilitiesSnapshot,
        preferAc3Surround: Boolean,
    ): List<String> = buildList {
        add("aac")
        add("mp3")
        add("opus")
        add("vorbis")
        add("flac")
        add("alac")
        add("pcm_s16le")
        add("pcm_s24le")
        if (overrides.ac3Supported && (capabilities.supportsAc3Passthrough || !playbackPreferences.audioPassthrough)) {
            add("ac3")
        }
        if (!preferAc3Surround) {
            if (overrides.ac3Supported && (capabilities.supportsEac3Passthrough || !playbackPreferences.audioPassthrough)) {
                add("eac3")
            }
            if (playbackPreferences.audioPassthrough && capabilities.supportsDtsPassthrough) {
                add("dts")
                add("dca")
            }
            if (playbackPreferences.audioPassthrough && capabilities.supportsTrueHdPassthrough) {
                add("truehd")
            }
        }
    }

    private fun buildTranscodeAudioCodecs(
        overrides: ExoPlayerOverrides,
        preferAc3Surround: Boolean,
    ): List<String> = buildList {
        if (preferAc3Surround) {
            add("ac3")
            add("aac")
        } else {
            add("aac")
            if (overrides.ac3Supported && !overrides.downmixStereo) {
                add("ac3")
                add("eac3")
            }
            add("mp3")
            add("opus")
        }
    }

    private fun buildDirectPlayProfiles(
        videoCodecs: List<String>,
        audioCodecs: List<String>,
    ): List<DirectPlayProfile> {
        val videoCsv = videoCodecs.joinToString(",")
        val audioCsv = audioCodecs.joinToString(",")
        return listOf(
            DirectPlayProfile(
                container = "mkv,mp4,m4v,mov,webm,ts,mpegts,avi,asf,flv",
                videoCodec = videoCsv,
                audioCodec = audioCsv,
                type = DlnaProfileType.VIDEO,
            ),
            DirectPlayProfile(
                container = "mp3,flac,aac,m4a,ogg,oga,opus,wav,webm,alac",
                audioCodec = "mp3,flac,aac,vorbis,opus,pcm_s16le,pcm_s24le,alac",
                type = DlnaProfileType.AUDIO,
            ),
        )
    }

    private fun buildTranscodingProfiles(
        videoCodecs: List<String>,
        audioCodecs: List<String>,
        maxAudioChannels: Int,
    ): List<TranscodingProfile> {
        val hlsVideoCodecs = videoCodecs.filter { it in setOf("hevc", "h264", "av1") }
            .ifEmpty { listOf("h264") }
            .joinToString(",")
        val audioCsv = audioCodecs.joinToString(",")

        return listOf(
            // Edge Case #1: Explicit maxAudioChannels avoids Jellyfin's 128 kbps unknown-bitrate trap
            TranscodingProfile(
                container = "ts",
                type = DlnaProfileType.VIDEO,
                videoCodec = hlsVideoCodecs,
                audioCodec = audioCsv,
                protocol = MediaStreamProtocol.HLS,
                estimateContentLength = false,
                enableMpegtsM2TsMode = false,
                transcodeSeekInfo = TranscodeSeekInfo.AUTO,
                copyTimestamps = false,
                context = EncodingContext.STREAMING,
                enableSubtitlesInManifest = true,
                maxAudioChannels = maxAudioChannels.toString(),
                minSegments = 2,
                segmentLength = 6,
                breakOnNonKeyFrames = true,
                conditions = emptyList(),
                enableAudioVbrEncoding = true,
            ),
            TranscodingProfile(
                container = "mp4",
                type = DlnaProfileType.VIDEO,
                videoCodec = hlsVideoCodecs,
                audioCodec = audioCsv,
                protocol = MediaStreamProtocol.HLS,
                estimateContentLength = false,
                enableMpegtsM2TsMode = false,
                transcodeSeekInfo = TranscodeSeekInfo.AUTO,
                copyTimestamps = false,
                context = EncodingContext.STREAMING,
                enableSubtitlesInManifest = true,
                maxAudioChannels = maxAudioChannels.toString(),
                minSegments = 2,
                segmentLength = 6,
                breakOnNonKeyFrames = true,
                conditions = emptyList(),
                enableAudioVbrEncoding = true,
            ),
            TranscodingProfile(
                container = "mp3",
                type = DlnaProfileType.AUDIO,
                videoCodec = "",
                audioCodec = "mp3",
                protocol = MediaStreamProtocol.HTTP,
                estimateContentLength = false,
                enableMpegtsM2TsMode = false,
                transcodeSeekInfo = TranscodeSeekInfo.AUTO,
                copyTimestamps = false,
                context = EncodingContext.STREAMING,
                enableSubtitlesInManifest = false,
                maxAudioChannels = "2",
                minSegments = 0,
                segmentLength = 0,
                breakOnNonKeyFrames = false,
                conditions = emptyList(),
                enableAudioVbrEncoding = true,
            ),
        )
    }

    private fun buildCodecProfiles(
        playbackPreferences: PlaybackPreferences,
        overrides: ExoPlayerOverrides,
        experimental: ExperimentalPreferences,
        capabilities: HardwareCapabilitiesSnapshot,
        serverVersion: String?,
        allowPreferAc3Surround: Boolean,
    ): List<CodecProfile> = buildList {
        // Max Resolution limit across all video codecs
        val maxRes = playbackPreferences.maxResolution
        if (maxRes != MaxResolutionLimit.NO_LIMIT && maxRes.heightPx > 0) {
            val maxWidth = (maxRes.heightPx * 16) / 9
            add(
                CodecProfile(
                    type = CodecType.VIDEO,
                    applyConditions = emptyList(),
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.HEIGHT,
                            value = maxRes.heightPx.toString(),
                            isRequired = false,
                        ),
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.WIDTH,
                            value = maxWidth.toString(),
                            isRequired = false,
                        ),
                    ),
                ),
            )
        }

        // Edge Case #2 & #3: Unsupported HDR VideoRangeType condition WITH applyConditions guard
        val unsupportedRanges = computeUnsupportedVideoRangeTypes(
            overrides = overrides,
            experimental = experimental,
            capabilities = capabilities,
            serverVersion = serverVersion,
        )
        if (unsupportedRanges.isNotEmpty()) {
            val rangeListValue = unsupportedRanges.joinToString("|")
            add(
                CodecProfile(
                    type = CodecType.VIDEO,
                    codec = "hevc,h264,vp9,av1",
                    applyConditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.EQUALS_ANY,
                            property = ProfileConditionValue.VIDEO_RANGE_TYPE,
                            value = rangeListValue,
                            isRequired = false,
                        ),
                    ),
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.NOT_EQUALS,
                            property = ProfileConditionValue.VIDEO_RANGE_TYPE,
                            value = rangeListValue,
                            isRequired = false,
                        ),
                    ),
                ),
            )
        }

        // AVC level & Fire TV Hi10P 5.2 quirk (Edge Case #4)
        val isFireTvHi10p = capabilities.deviceModel in FIRE_TV_HI10P_MODELS
        val avcLevel = when {
            overrides.avcLevelOverride > 0 -> overrides.avcLevelOverride
            isFireTvHi10p -> maxOf(capabilities.maxAvcLevel, 52)
            else -> capabilities.maxAvcLevel
        }
        val avcProfiles = if (isFireTvHi10p) {
            "high|main|baseline|constrained baseline|high 10"
        } else {
            "high|main|baseline|constrained baseline"
        }
        add(
            CodecProfile(
                type = CodecType.VIDEO,
                codec = "h264",
                applyConditions = emptyList(),
                conditions = listOf(
                    ProfileCondition(
                        condition = ProfileConditionType.LESS_THAN_EQUAL,
                        property = ProfileConditionValue.VIDEO_LEVEL,
                        value = avcLevel.toString(),
                        isRequired = false,
                    ),
                    ProfileCondition(
                        condition = ProfileConditionType.EQUALS_ANY,
                        property = ProfileConditionValue.VIDEO_PROFILE,
                        value = avcProfiles,
                        isRequired = false,
                    ),
                ),
            ),
        )

        // HEVC level & 10-bit profile
        val hevcLevel = if (overrides.hevcLevelOverride > 0) {
            overrides.hevcLevelOverride
        } else {
            capabilities.maxHevcLevel
        }
        val hevcProfileStr = if (capabilities.supportsHevcMain10) "main|main 10" else "main"
        add(
            CodecProfile(
                type = CodecType.VIDEO,
                codec = "hevc",
                applyConditions = emptyList(),
                conditions = listOf(
                    ProfileCondition(
                        condition = ProfileConditionType.LESS_THAN_EQUAL,
                        property = ProfileConditionValue.VIDEO_LEVEL,
                        value = hevcLevel.toString(),
                        isRequired = false,
                    ),
                    ProfileCondition(
                        condition = ProfileConditionType.EQUALS_ANY,
                        property = ProfileConditionValue.VIDEO_PROFILE,
                        value = hevcProfileStr,
                        isRequired = false,
                    ),
                ),
            ),
        )

        // Audio channel cap when downmixing stereo
        if (overrides.downmixStereo) {
            add(
                CodecProfile(
                    type = CodecType.VIDEO_AUDIO,
                    applyConditions = emptyList(),
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.AUDIO_CHANNELS,
                            value = "2",
                            isRequired = false,
                        ),
                    ),
                ),
            )
        }

        // Experimental Prefer AC3 for Surround (>2ch non-AC3 audio transcodes to AC3)
        if (allowPreferAc3Surround) {
            add(
                CodecProfile(
                    type = CodecType.VIDEO_AUDIO,
                    codec = "aac,opus,vorbis,flac,alac,eac3,dts,dca,truehd",
                    applyConditions = emptyList(),
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.AUDIO_CHANNELS,
                            value = "2",
                            isRequired = false,
                        ),
                    ),
                ),
            )
        }

        // Edge Case #4: Amazon Fire TV 4K Max 2nd Gen (AFTKRT) 8ch EAC3-in-TS defect
        if (capabilities.deviceModel == FIRE_TV_AFTKRT_MODEL) {
            add(
                CodecProfile(
                    type = CodecType.VIDEO_AUDIO,
                    codec = "eac3",
                    container = "ts,mpegts",
                    applyConditions = emptyList(),
                    conditions = listOf(
                        ProfileCondition(
                            condition = ProfileConditionType.LESS_THAN_EQUAL,
                            property = ProfileConditionValue.AUDIO_CHANNELS,
                            value = "7",
                            isRequired = false,
                        ),
                    ),
                ),
            )
        }
    }

    private fun buildSubtitleProfiles(overrides: ExoPlayerOverrides): List<SubtitleProfile> = buildList {
        // Edge Case #5: HLS delivery strictly for WebVTT so Jellyfin never strips SRT/ASS styling
        add(SubtitleProfile(format = "vtt", method = SubtitleDeliveryMethod.HLS))
        add(SubtitleProfile(format = "webvtt", method = SubtitleDeliveryMethod.HLS))

        // Plain text / timed text formats: EMBED + EXTERNAL
        for (format in listOf("srt", "subrip", "vtt", "webvtt", "ttml", "dfxp", "tx3g", "mov_text")) {
            add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.EMBED))
            add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.EXTERNAL))
        }

        // ASS / SSA handling according to AssPlaybackMode
        for (format in listOf("ass", "ssa")) {
            when (overrides.assPlaybackMode) {
                AssPlaybackMode.LIBASS,
                AssPlaybackMode.EXO_PLAYER,
                -> {
                    add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.EMBED))
                    add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.EXTERNAL))
                    add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.ENCODE))
                }
                AssPlaybackMode.TRANSCODE -> {
                    add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.ENCODE))
                }
            }
        }

        // PGS / Blu-ray bitmap subtitles
        for (format in listOf("pgs", "pgssub")) {
            if (overrides.directPlayPgs) {
                add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.EMBED))
            }
            add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.ENCODE))
        }

        // DVD / DVB bitmap subtitles require burn-in encode
        for (format in listOf("dvdsub", "vobsub", "dvbsub", "dvb_subtitle")) {
            add(SubtitleProfile(format = format, method = SubtitleDeliveryMethod.ENCODE))
        }
    }

    companion object {
        private const val MIN_BITRATE_BPS = 500_000L
        private const val MUSIC_TRANSCODE_BITRATE_BPS = 320_000

        internal const val FIRE_TV_AFTKRT_MODEL = "AFTKRT"
        internal val FIRE_TV_DOVI_HDR10_PLUS_DEFECT_MODELS = setOf("AFTKA", "AFTKM")
        internal val FIRE_TV_HI10P_MODELS = setOf("AFTMA08C15", "AFTKRT", "AFTKA", "AFTKM", "AFTMM")
    }
}
