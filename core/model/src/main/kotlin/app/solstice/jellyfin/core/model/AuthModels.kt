package app.solstice.jellyfin.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ServerVersionStatus {
    SUPPORTED,
    NOT_SUPPORTED,
    NOT_SUPPORTED_IN_FUTURE,
    UNKNOWN,
}

@Serializable
enum class SubtitleSelectionMode {
    USE_USER_PROFILE,
    DEFAULT,
    SMART,
    ONLY_FORCED,
    ALWAYS,
    NONE,
}

@Serializable
data class ServerConnection(
    val id: String,
    val name: String,
    val url: String,
    val version: String? = null,
    val versionStatus: ServerVersionStatus = ServerVersionStatus.UNKNOWN,
    val quickConnectEnabled: Boolean = false,
    val isDemo: Boolean = false,
    val isOnline: Boolean? = null,
    val hasCompanionPlugin: Boolean = false,
    val lastConnectedEpochMs: Long = 0L,
)

@Serializable
data class UserProfileLanguageOverrides(
    val preferredAudioLanguage: String? = null,
    val preferredSubtitleLanguage: String? = null,
    val subtitleMode: SubtitleSelectionMode = SubtitleSelectionMode.USE_USER_PROFILE,
)

@Serializable
data class UserAccount(
    val id: String,
    val serverId: String,
    val name: String,
    val avatarUrl: String? = null,
    val hasPin: Boolean = false,
    val requireLogin: Boolean = false,
    val isAdmin: Boolean = false,
    val localeOverride: String? = null,
    val canDeleteMedia: Boolean = false,
    val hasLiveTvAccess: Boolean = false,
    val hasSavedCredentials: Boolean = false,
    val serverAudioLanguage: String? = null,
    val serverSubtitleLanguage: String? = null,
    val serverSubtitleMode: SubtitleSelectionMode = SubtitleSelectionMode.DEFAULT,
    val languageOverrides: UserProfileLanguageOverrides = UserProfileLanguageOverrides(),
)

@Serializable
data class DiscoveredServer(
    val id: String,
    val name: String,
    val address: String,
    val endpointAddress: String? = null,
    val version: String? = null,
)

@Serializable
sealed interface QuickConnectState {
    @Serializable
    data object Idle : QuickConnectState

    @Serializable
    data object Initiating : QuickConnectState

    @Serializable
    data class AwaitingApproval(
        val code: String,
        val secret: String,
        val expiresAtEpochMs: Long? = null,
    ) : QuickConnectState

    @Serializable
    data class Authenticated(
        val user: UserAccount,
    ) : QuickConnectState

    @Serializable
    data class Error(
        val message: String,
    ) : QuickConnectState
}

@Serializable
sealed interface SessionState {
    @Serializable
    data object Restoring : SessionState

    @Serializable
    data object Unauthenticated : SessionState

    @Serializable
    data class Locked(
        val server: ServerConnection,
        val user: UserAccount,
    ) : SessionState

    @Serializable
    data class Authenticated(
        val server: ServerConnection,
        val user: UserAccount,
        val isDemo: Boolean = false,
    ) : SessionState
}
