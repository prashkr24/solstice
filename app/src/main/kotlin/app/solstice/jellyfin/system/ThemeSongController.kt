package app.solstice.jellyfin.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import app.solstice.jellyfin.core.model.ThemeSongVolume
import app.solstice.jellyfin.core.network.http.CoilNetworkBridge
import dagger.hilt.android.qualifiers.ApplicationContext
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Dedicated lightweight ExoPlayer for ambient Jellyfin Theme Song playback on Movie, Series,
 * Episode, and Collection detail screens (Wholphin Domain 5 parity).
 * Automatically ducks/stops when navigating away, pausing the app, or starting video/music playback.
 */
@Singleton
@OptIn(UnstableApi::class)
class ThemeSongController @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coilNetworkBridge: CoilNetworkBridge,
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var exoPlayer: ExoPlayer? = null
    private var currentUrl: String? = null

    fun play(url: String?, volume: ThemeSongVolume) {
        runOnMain {
            if (url.isNullOrBlank() || volume == ThemeSongVolume.DISABLED) {
                stopInternal()
                return@runOnMain
            }
            val player = ensurePlayer()
            player.volume = volume.gain.coerceIn(0f, 1f)
            if (currentUrl == url && player.playbackState != Player.STATE_IDLE) {
                if (!player.isPlaying) {
                    player.play()
                }
                return@runOnMain
            }
            currentUrl = url
            runCatching {
                player.setMediaItem(Media3Item.fromUri(url))
                player.prepare()
                player.playWhenReady = true
            }.onFailure {
                Timber.w(it, "ThemeSongController failed playing theme song")
                stopInternal()
            }
        }
    }

    fun stop() {
        runOnMain { stopInternal() }
    }

    fun release() {
        runOnMain {
            currentUrl = null
            exoPlayer?.release()
            exoPlayer = null
        }
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        val dataSourceFactory = OkHttpDataSource.Factory(coilNetworkBridge.callFactory)
        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .build()
            .apply {
                repeatMode = Player.REPEAT_MODE_ONE
            }
            .also { exoPlayer = it }
    }

    private fun stopInternal() {
        currentUrl = null
        exoPlayer?.run {
            playWhenReady = false
            stop()
            clearMediaItems()
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
