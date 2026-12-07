package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.TileActions

class RamTile : BaseTile() {
    override fun refresh() {
        val freeMb = DeviceActions.freeRamBytes(this) / MEGABYTE
        render("Free RAM", "$freeMb MB free", false)
    }

    override fun onTileClick() {
        if (!requireShizuku()) return
        val started = TileActions.freeRam(this) { result, freedMb ->
            when (result) {
                is TileActions.Result.Done -> {
                    toast("Freed $freedMb MB")
                    // Re-read rather than claim "Cleared": the number is what is true now.
                    refreshOnMain()
                }
                is TileActions.Result.Failed -> toast("Clear RAM failed: ${result.message}")
            }
        }
        if (started) renderWorkingOnMain()
    }

    private companion object {
        const val MEGABYTE = 1_048_576L
    }
}
