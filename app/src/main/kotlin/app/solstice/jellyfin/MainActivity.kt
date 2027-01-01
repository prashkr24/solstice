package app.solstice.jellyfin

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import app.solstice.jellyfin.system.DeepLinkParser
import app.solstice.jellyfin.system.ParsedDeepLink
import app.solstice.jellyfin.system.ThemeSongController
import app.solstice.jellyfin.system.WatchNextScheduler
import app.solstice.jellyfin.ui.SolsticeApp
import dagger.hilt.android.AndroidEntryPoint
import timber.log.Timber
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var watchNextScheduler: WatchNextScheduler

    @Inject
    lateinit var themeSongController: ThemeSongController

    private var isInPipModeState by mutableStateOf(false)
    private var pendingDeepLinkState by mutableStateOf<ParsedDeepLink?>(null)
    private var lastInteractionEpochMsState by mutableLongStateOf(System.currentTimeMillis())

    @Volatile
    private var isVideoPlaybackActive: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        pendingDeepLinkState = DeepLinkParser.parseIntent(intent)

        setContent {
            SolsticeApp(
                isInPipMode = isInPipModeState,
                pendingDeepLink = pendingDeepLinkState,
                onDeepLinkConsumed = { pendingDeepLinkState = null },
                lastInteractionEpochMs = lastInteractionEpochMsState,
                onSecureFlagChanged = ::applyWindowSecureFlag,
                onThemeSongUrlChanged = { url, volume ->
                    themeSongController.play(url = url, volume = volume)
                },
                onVideoPlaybackActiveChanged = { active ->
                    isVideoPlaybackActive = active
                    updateAutoPipParams(active)
                },
                onRequestPip = ::tryEnterPictureInPicture,
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        DeepLinkParser.parseIntent(intent)?.let { parsed ->
            pendingDeepLinkState = parsed
        }
    }

    override fun onPause() {
        themeSongController.stop()
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Sync Android TV Watch Next & Preview Channel when leaving app (TV-only via LEANBACK guard)
        watchNextScheduler.triggerImmediateSync()
    }

    override fun onDestroy() {
        if (isFinishing) {
            themeSongController.release()
        }
        super.onDestroy()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        lastInteractionEpochMsState = System.currentTimeMillis()
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        lastInteractionEpochMsState = System.currentTimeMillis()
        return super.dispatchTouchEvent(ev)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && isVideoPlaybackActive) {
            tryEnterPictureInPicture()
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
    }

    private fun applyWindowSecureFlag(secure: Boolean) {
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    private fun supportsPhonePip(): Boolean {
        if (BuildConfig.IS_TV_FLAVOR) return false
        val isTv = packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
        if (isTv) return false
        return packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun updateAutoPipParams(active: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !supportsPhonePip()) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .setAutoEnterEnabled(active)
                .build()
            setPictureInPictureParams(params)
        }.onFailure { Timber.d(it, "Unable to update auto-PiP params") }
    }

    private fun tryEnterPictureInPicture() {
        if (!supportsPhonePip()) return
        runCatching {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }.onFailure { Timber.d(it, "Unable to enter Picture-in-Picture mode") }
    }
}
