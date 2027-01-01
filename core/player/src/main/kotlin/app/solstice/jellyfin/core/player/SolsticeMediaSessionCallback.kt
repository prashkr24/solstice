package app.solstice.jellyfin.core.player

import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession

/**
 * Edge Case #8: Media3 1.11+ tightened external controller verification, which can cause
 * Google Home, Cast, Android TV remotes, and Bluetooth headsets to lose transport controls
 * unless [MediaSession.Callback.onConnect] explicitly accepts external controllers with
 * full playback & session commands.
 *
 * Shared cleanly between `:core:player` and `:app`'s foreground `MediaPlaybackService`.
 */
@UnstableApi
open class TrustAllControllersCallback : MediaSession.Callback {

    override fun onConnect(
        session: MediaSession,
        controller: MediaSession.ControllerInfo,
    ): MediaSession.ConnectionResult =
        MediaSession.ConnectionResult.AcceptedResultBuilder(session)
            .setAvailableSessionCommands(
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS,
            )
            .setAvailablePlayerCommands(
                MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
            )
            .build()
}
