package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.ShizukuBridge

class RamTile : BaseTile() {
    override fun refresh() {
        val freeMb = DeviceActions.freeRamBytes(this) / 1_048_576
        render("Free RAM", "$freeMb MB free", false)
    }

    override fun onTileClick() {
        if (!ShizukuBridge.granted()) {
            toast("Grant Shizuku access in QuickTools")
            openApp()
            return
        }
        Thread {
            val before = DeviceActions.freeRamBytes(this)
            val result = DeviceActions.killBackground()
            val after = DeviceActions.freeRamBytes(this)
            if (result.ok) {
                val freed = (after - before).coerceAtLeast(0) / 1_048_576
                toast("Freed $freed MB")
                renderOnMain("Free RAM", "Cleared", false)
            } else {
                toast("Clear RAM failed: ${result.output}")
            }
        }.start()
    }
}
