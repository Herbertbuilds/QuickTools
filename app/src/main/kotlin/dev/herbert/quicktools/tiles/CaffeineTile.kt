package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.TileActions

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
        TileActions.toggleCaffeine(this) { result, on ->
            when (result) {
                is TileActions.Result.Done -> renderOnMain("Caffeine", if (on) "On" else "Off", on)
                is TileActions.Result.Failed -> toast(result.message)
            }
        }
    }
}
