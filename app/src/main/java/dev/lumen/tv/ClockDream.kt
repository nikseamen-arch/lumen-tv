package dev.lumen.tv

import android.service.dreams.DreamService
import dev.lumen.tv.ui.components.ClockView

/** Системная заставка с часами. Выбирается в настройках Android TV. */
class ClockDream : DreamService() {
    private var clock: ClockView? = null

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = false
        isFullscreen = true
        clock = ClockView(this).also { setContentView(it) }
    }

    override fun onDreamingStopped() {
        clock?.stop()
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        clock?.stop()
        clock = null
        super.onDetachedFromWindow()
    }
}
