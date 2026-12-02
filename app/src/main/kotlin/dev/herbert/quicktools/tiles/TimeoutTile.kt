package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.Timeouts

class TimeoutTile : BaseTile() {
    override fun refresh() {
        render("Timeout", Timeouts.label(DeviceActions.screenTimeout(this)), false)
    }

    override fun onTileClick() {
        if (!DeviceActions.canWriteSettings(this)) {
            toast("Allow 'Modify system settings' for QuickTools")
            openApp()
            return
        }
        val next = Timeouts.next(DeviceActions.screenTimeout(this))
        if (DeviceActions.setScreenTimeout(this, next)) {
            Prefs.get(this).caffeineOn = false
            refresh()
        } else {
            toast("Could not change the screen timeout")
            openApp()
        }
    }
}
