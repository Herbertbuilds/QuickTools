package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.ShizukuBridge

class CacheTile : BaseTile() {
    override fun refresh() {
        render("Clear caches", "Tap to clear", false)
    }

    override fun onTileClick() {
        if (!ShizukuBridge.granted()) {
            toast("Grant Shizuku access in QuickTools")
            openApp()
            return
        }
        Thread {
            val result = DeviceActions.trimCaches()
            if (result.ok) {
                toast("App caches cleared")
                renderOnMain("Clear caches", "Cleared", false)
            } else {
                toast("Failed: ${result.output}")
            }
        }.start()
    }
}
