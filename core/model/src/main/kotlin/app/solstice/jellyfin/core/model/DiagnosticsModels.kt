package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

@Serializable
data class DisplayModeInfo(
    val modeId: Int,
    val width: Int,
    val height: Int,
    val refreshRateHz: Float,
    val supportedHdrTypes: List<String> = emptyList(),
    val alternativeRefreshRatesHz: List<Float> = emptyList(),
)

@Serializable
data class AudioSinkCapability(
    val encodingName: String,
    val maxChannels: Int,
    val isPassthroughSupported: Boolean = false,
)

@Serializable
data class HdrFormatSupport(
    val formatName: String,
    val isDeviceSupported: Boolean,
    val overrideMode: HdrOverrideMode = HdrOverrideMode.AUTO,
    val isEffectivelyEnabled: Boolean = isDeviceSupported,
)

@Serializable
data class NativeExtensionStatus(
    val ffmpegLoaded: Boolean = false,
    val av1Loaded: Boolean = false,
    val libassLoaded: Boolean = false,
    val libmpvLoaded: Boolean = false,
)

@Serializable
data class DeviceCapabilitiesReport(
    val appVersion: String,
    val buildType: String,
    val deviceModel: String,
    val manufacturer: String = "",
    val androidVersion: String,
    val apiLevel: Int,
    val isTvDevice: Boolean,
    val nativeExtensions: NativeExtensionStatus = NativeExtensionStatus(),
    val displayModes: List<DisplayModeInfo> = emptyList(),
    val activeDisplayModeId: Int = 0,
    val audioCapabilities: List<AudioSinkCapability> = emptyList(),
    val hdrSupport: List<HdrFormatSupport> = emptyList(),
    val maxHeapMb: Int = 0,
    val usedHeapMb: Int = 0,
)

@Serializable
data class AppUpdateRelease(
    val versionTag: String,
    val versionName: String,
    val releaseNotesMarkdown: String,
    val downloadUrl: String? = null,
    val publishedAtIso: String? = null,
    val isNewerThanInstalled: Boolean = false,
)

@Serializable
enum class LogSeverity {
    VERBOSE,
    DEBUG,
    INFO,
    WARN,
    ERROR,
}

@Serializable
data class LogEntry(
    val timestampEpochMs: Long,
    val severity: LogSeverity,
    val tag: String,
    val message: String,
)

@Serializable
data class LogUploadResult(
    val success: Boolean,
    val serverLogFileName: String? = null,
    val message: String,
)
