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
        Thread {
            val error = DeviceActions.setDoze(!DeviceActions.dozeOn())
            if (error != null) {
                toast("Doze failed: $error")
            }
            refreshOnMain()
        }.start()
    }
}
