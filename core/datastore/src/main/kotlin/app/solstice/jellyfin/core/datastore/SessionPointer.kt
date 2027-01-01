package app.solstice.jellyfin.core.datastore

import kotlinx.serialization.Serializable

/**
 * Lightweight active session pointers persisted alongside [app.solstice.jellyfin.core.model.AppPreferences].
 */
@Serializable
data class SessionPointer(
    val activeServerId: String? = null,
    val activeUserId: String? = null,
    val deviceId: String = "",
    val isDemoMode: Boolean = false,
    val lastRouteJson: String? = null,
) {
    val hasActiveSession: Boolean
        get() = isDemoMode || (!activeServerId.isNullOrBlank() && !activeUserId.isNullOrBlank())
}
