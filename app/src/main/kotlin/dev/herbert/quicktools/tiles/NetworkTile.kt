package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.NetMode
import dev.herbert.quicktools.core.NetTarget
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.TileActions

class NetworkTile : BaseTile() {
    override fun refresh() {
        val prefs = Prefs.get(this)
        val mode = NetMode.fromStored(prefs.netMode)
        val target = NetTarget.fromSlots(prefs.netSlots)
        render("Network", "${mode.short} · ${target.label}", mode.isActive)
    }

    override fun onTileClick() {
        if (!requireShizuku()) return
        val started = TileActions.cycleNetwork(this) { result, _ ->
            when (result) {
                is TileActions.Result.Done -> refreshOnMain()
                is TileActions.Result.Failed -> {
                    toast("Network: ${result.message}")
                    refreshOnMain()
                }
            }
        }
        // A tap dropped while a switch is in flight needs no message: the tile
        // already shows the mode it last applied.
        if (started) renderWorkingOnMain()
    }
}
