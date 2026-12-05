package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.ShizukuBridge

class DozeTile : BaseTile() {
    override fun refresh() {
        if (!ShizukuBridge.granted()) {
            renderOnMain("Doze", "Needs Shizuku", false)
            return
        }
        Thread {
            val on = DeviceActions.dozeOn()
            renderOnMain("Doze", if (on) "On" else "Off", on)
        }.start()
    }

    override fun onTileClick() {
        if (!ShizukuBridge.granted()) {
            toast("Grant Shizuku access in QuickTools")
            openApp()
            return
        }
        // The state read works from a background thread, but the write has to
        // run on the main thread: Shizuku's request sender rejects a null looper.
        Thread {
            val on = DeviceActions.dozeOn()
            onMain { switchDoze(on) }
        }.start()
    }

    private fun switchDoze(on: Boolean) {
        Thread {
            val error = DeviceActions.setDoze(!on)
            if (error != null) toast("Doze failed: $error")
            refreshOnMain()
        }.start()
    }
}
