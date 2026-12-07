package dev.herbert.quicktools.core

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService

/** Tells the quick settings panel that the state a tile shows has changed. */
object Tiles {
    private const val PACKAGE = "dev.herbert.quicktools"
    private const val TILES = "dev.herbert.quicktools.tiles"

    private val services = listOf("CaffeineTile", "NetworkTile", "RamTile", "CacheTile")

    /**
     * Without this the panel keeps a stale copy of the tile until it happens to
     * rebind: change caffeine or the network mode in the app, close the panel,
     * reopen it, and it still showed the old subtitle.
     */
    fun refreshAll(context: Context) {
        services.forEach { name ->
            runCatching {
                TileService.requestListeningState(
                    context,
                    ComponentName(PACKAGE, "$TILES.$name"),
                )
            }
        }
    }
}
