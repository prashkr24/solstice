package app.solstice.jellyfin.system

import android.service.dreams.DreamService
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import app.solstice.jellyfin.core.designsystem.adaptive.SolsticeAdaptiveProvider
import app.solstice.jellyfin.core.designsystem.theme.SolsticeTheme
import app.solstice.jellyfin.core.model.AppPreferences
import app.solstice.jellyfin.core.model.MediaItem
import app.solstice.jellyfin.core.model.getOrDefault
import app.solstice.jellyfin.core.model.repository.SettingsRepository
import app.solstice.jellyfin.ui.AmbientScreensaverScreen
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import timber.log.Timber

/**
 * Android OS Daydream Screensaver (`DreamService`) hosting [AmbientScreensaverScreen] inside a
 * custom lifecycle-aware [ComposeView] (Wholphin Domain 13 parity).
 * Works cleanly on BOTH Android TV (ambient idle screen) and Android Phone (charging/docked).
 */
class AmbientDreamService : DreamService() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface DreamEntryPoint {
        fun settingsRepository(): SettingsRepository
    }

    private var dreamScope: CoroutineScope? = null
    private var composeOwner: DreamComposeOwner? = null
    private val screensaverItems = MutableStateFlow<List<MediaItem>>(emptyList())

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true

        val owner = DreamComposeOwner().also {
            it.performRestore()
            it.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        }
        composeOwner = owner

        val settingsRepository = EntryPointAccessors.fromApplication(
            applicationContext,
            DreamEntryPoint::class.java,
        ).settingsRepository()

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        dreamScope = scope

        scope.launch {
            runCatching {
                settingsRepository.getScreensaverItems(limit = 40).getOrDefault(emptyList())
            }.onSuccess { loaded ->
                screensaverItems.value = loaded
            }.onFailure { error ->
                Timber.w(error, "Failed loading screensaver items for AmbientDreamService")
            }
        }

        window?.decorView?.let { decorView ->
            decorView.setViewTreeLifecycleOwner(owner)
            decorView.setViewTreeViewModelStoreOwner(owner)
            decorView.setViewTreeSavedStateRegistryOwner(owner)
        }

        val composeView = ComposeView(this).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setContent {
                val preferences by settingsRepository.preferences.collectAsState(initial = AppPreferences())
                val items by screensaverItems.collectAsState()
                SolsticeAdaptiveProvider {
                    SolsticeTheme(appearance = preferences.appearance) {
                        AmbientScreensaverScreen(
                            items = items,
                            preferences = preferences.screensaver,
                            showLogos = preferences.showLogos,
                            onWake = { finish() },
                        )
                    }
                }
            }
        }

        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        composeOwner?.handleLifecycleEvent(Lifecycle.Event.ON_START)
        composeOwner?.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        composeOwner?.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        composeOwner?.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        dreamScope?.cancel()
        dreamScope = null
        composeOwner?.let { owner ->
            owner.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            owner.viewModelStore.clear()
        }
        composeOwner = null
        super.onDetachedFromWindow()
    }

    private class DreamComposeOwner : LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateController = SavedStateRegistryController.create(this)
        override val viewModelStore: ViewModelStore = ViewModelStore()

        override val lifecycle: Lifecycle
            get() = lifecycleRegistry

        override val savedStateRegistry: SavedStateRegistry
            get() = savedStateController.savedStateRegistry

        fun performRestore() {
            savedStateController.performAttach()
            savedStateController.performRestore(null)
        }

        fun handleLifecycleEvent(event: Lifecycle.Event) {
            lifecycleRegistry.handleLifecycleEvent(event)
        }
    }
}
