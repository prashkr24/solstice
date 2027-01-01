package app.solstice.jellyfin.system

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.solstice.jellyfin.MainActivity
import app.solstice.jellyfin.core.network.http.CoilNetworkBridge
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates the active [Player] shared between `:core:player` controllers and
 * [MediaPlaybackService] without tight coupling to concrete playback backends.
 * When a controller attaches its [Player] (e.g. Music or Video playback), the active
 * [MediaSession] adopts it immediately on the main thread; when detached, the service
 * falls back cleanly to its owned standby [ExoPlayer].
 */
@Singleton
class MediaSessionPlayerBridge @Inject constructor() {
    @Volatile
    private var externalPlayer: Player? = null

    @Volatile
    private var listener: ((Player?) -> Unit)? = null

    private val mainHandler = Handler(Looper.getMainLooper())

    fun attachPlayer(player: Player) {
        externalPlayer = player
        notifyListener(player)
    }

    fun detachPlayer(player: Player) {
        if (externalPlayer === player) {
            externalPlayer = null
            notifyListener(null)
        }
    }

    internal fun currentExternalPlayer(): Player? = externalPlayer

    internal fun setListener(onPlayerChanged: ((Player?) -> Unit)?) {
        listener = onPlayerChanged
    }

    private fun notifyListener(player: Player?) {
        val currentListener = listener ?: return
        if (Looper.myLooper() == Looper.getMainLooper()) {
            currentListener(player)
        } else {
            mainHandler.post { currentListener(player) }
        }
    }
}

/**
 * Media3 1.11.2 [MediaSessionService] providing:
 * - Foreground background audio service & persistent media notification on Android Phone
 * - Lock-screen, Bluetooth, Google Home, and Cast remote transport controls on both TV and Phone
 * - [TrustAllControllersCallback] (Edge Case #8: required on Media3 1.11+ so external TV/Home/BT
 *   controllers retain Play/Pause/Seek/Skip commands).
 */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class MediaPlaybackService : MediaSessionService() {

    @Inject
    lateinit var coilNetworkBridge: CoilNetworkBridge

    @Inject
    lateinit var playerBridge: MediaSessionPlayerBridge

    private var ownedExoPlayer: ExoPlayer? = null
    private var mediaSession: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val fallbackPlayer = createManagedExoPlayer()
        ownedExoPlayer = fallbackPlayer

        val initialPlayer: Player = playerBridge.currentExternalPlayer() ?: fallbackPlayer
        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            SESSION_ACTIVITY_REQUEST_CODE,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, initialPlayer)
            .setId(MEDIA_SESSION_ID)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(TrustAllControllersCallback())
            .build()

        playerBridge.setListener { attachedPlayer ->
            val session = mediaSession ?: return@setListener
            val targetPlayer = attachedPlayer ?: ownedExoPlayer ?: return@setListener
            if (session.player !== targetPlayer) {
                runCatching {
                    session.player = targetPlayer
                }.onFailure { Timber.w(it, "Failed swapping MediaSession player") }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        playerBridge.setListener(null)
        mediaSession?.run {
            release()
        }
        mediaSession = null
        ownedExoPlayer?.release()
        ownedExoPlayer = null
        super.onDestroy()
    }

    private fun createManagedExoPlayer(): ExoPlayer {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(coilNetworkBridge.callFactory)
        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
    }

    /**
     * Wholphin Edge Case #8: Media3 1.11+ tightened default controller trust checks, which can
     * strip transport controls from Google Home, Android TV remote apps, and Bluetooth headsets
     * unless `onConnect` explicitly accepts them with full player/session commands.
     */
    private class TrustAllControllersCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult = MediaSession.ConnectionResult.accept(
            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS,
            MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS,
        )
    }

    companion object {
        private const val MEDIA_SESSION_ID = "solstice_media_session"
        private const val SESSION_ACTIVITY_REQUEST_CODE = 1001
    }
}
