package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.TileActions

class CacheTile : BaseTile() {
    override fun refresh() {
        render("Clear caches", "Tap to clear", false)
    }

    override fun onTileClick() {
        if (!requireShizuku()) return
        val started = TileActions.trimCaches(this) { result ->
            when (result) {
                is TileActions.Result.Done -> {
                    toast("App caches cleared")
                    // "Trimmed", not "Cleared": running apps keep their caches.
                    renderOnMain("Clear caches", "Trimmed", false)
                }
                is TileActions.Result.Failed -> toast("Failed: ${result.message}")
            }
        }
        if (started) renderWorkingOnMain()
    }
}
