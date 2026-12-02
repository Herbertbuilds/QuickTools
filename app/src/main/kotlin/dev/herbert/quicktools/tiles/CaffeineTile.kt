package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.Prefs

class CaffeineTile : BaseTile() {
    override fun refresh() {
        val on = Prefs.get(this).caffeineOn
        render("Caffeine", if (on) "On" else "Off", on)
    }

    override fun onTileClick() {
        if (!DeviceActions.canWriteSettings(this)) {
            toast("Allow 'Modify system settings' for QuickTools")
            openApp()
            return
        }
        val prefs = Prefs.get(this)
        if (DeviceActions.setCaffeine(this, !prefs.caffeineOn)) {
            refresh()
        } else {
            toast("Could not change the screen timeout")
            openApp()
        }
    }
}
