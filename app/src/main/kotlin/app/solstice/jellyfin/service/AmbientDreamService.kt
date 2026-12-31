package app.solstice.jellyfin.service

import android.service.dreams.DreamService

class AmbientDreamService : DreamService() {
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
    }
}
