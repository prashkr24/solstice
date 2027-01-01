package app.solstice.jellyfin.core.network.jellyfin

import app.solstice.jellyfin.core.model.ServerVersionStatus
import org.jellyfin.sdk.model.ServerVersion

/**
 * Jellyfin server version gating and capability checks (Domain 1 & Edge Case #3).
 *
 * - Minimum supported server: Jellyfin 10.9.0
 * - Recommended / non-deprecated server: Jellyfin 10.10.0+
 * - Extended HDR `VideoRangeType` values (`DOVI_INVALID`, `DOVI_WITH_EL`,
 *   `DOVI_WITH_HDR10_PLUS`, `DOVI_WITH_EL_HDR10_PLUS`): Jellyfin 10.11.0+
 */
object JellyfinVersionPolicy {

    val MINIMUM_SUPPORTED_VERSION = ServerVersion(10, 9, 0)
    val RECOMMENDED_VERSION = ServerVersion(10, 10, 0)
    val JELLYFIN_10_11_VERSION = ServerVersion(10, 11, 0)

    fun parseVersion(raw: String?): ServerVersion? {
        val cleaned = raw?.trim()?.removePrefix("v")?.removePrefix("V") ?: return null
        if (cleaned.isEmpty()) return null
        // Strip optional pre-release suffix like "-rc1" or "+build" before parsing
        val numericPart = cleaned.substringBefore('-').substringBefore('+')
        return ServerVersion.fromString(numericPart)
    }

    fun evaluate(versionString: String?): ServerVersionStatus {
        val parsed = parseVersion(versionString) ?: return ServerVersionStatus.UNKNOWN
        return evaluate(parsed)
    }

    fun evaluate(version: ServerVersion?): ServerVersionStatus {
        if (version == null) return ServerVersionStatus.UNKNOWN
        return when {
            version < MINIMUM_SUPPORTED_VERSION -> ServerVersionStatus.NOT_SUPPORTED
            version < RECOMMENDED_VERSION -> ServerVersionStatus.NOT_SUPPORTED_IN_FUTURE
            else -> ServerVersionStatus.SUPPORTED
        }
    }

    /**
     * Edge Case #3: Jellyfin 10.11.0+ introduced `DOVI_INVALID`, `DOVI_WITH_EL`,
     * `DOVI_WITH_HDR10_PLUS`, and `DOVI_WITH_EL_HDR10_PLUS`. Check this before
     * adding those strings to `DeviceProfile` `VIDEO_RANGE_TYPE` conditions.
     */
    fun supportsJellyfin1011VideoRanges(versionString: String?): Boolean {
        val parsed = parseVersion(versionString) ?: return false
        return parsed >= JELLYFIN_10_11_VERSION
    }
}
