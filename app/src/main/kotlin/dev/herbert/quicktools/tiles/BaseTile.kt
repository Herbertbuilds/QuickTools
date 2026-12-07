package dev.herbert.quicktools.tiles

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import android.widget.Toast
import dev.herbert.quicktools.MainActivity
import dev.herbert.quicktools.core.TileActions

abstract class BaseTile : TileService() {
    private val main = Handler(Looper.getMainLooper())

    final override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    final override fun onClick() {
        super.onClick()
        onTileClick()
    }

    abstract fun refresh()

    abstract fun onTileClick()

    /** Shows the tile is working on a command that can take seconds. */
    protected fun renderWorking() {
        val tile = qsTile ?: return
        tile.subtitle = "Working…"
        tile.updateTile()
    }

    protected fun render(label: String, subtitle: String, active: Boolean) {
        val tile = qsTile ?: return
        tile.label = label
        tile.subtitle = subtitle
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    /** All UI updates go through the main thread: this service's calls arrive off it. */
    protected fun renderOnMain(label: String, subtitle: String, active: Boolean) {
        main.post {
            runCatching { render(label, subtitle, active) }
                .onFailure { Log.w(TAG, "Could not update tile", it) }
        }
    }

    protected fun renderWorkingOnMain() {
        main.post {
            runCatching { renderWorking() }
                .onFailure { Log.w(TAG, "Could not update tile", it) }
        }
    }

    protected fun refreshOnMain() {
        main.post {
            runCatching { refresh() }
                .onFailure { Log.w(TAG, "Could not refresh tile", it) }
        }
    }

    protected fun toast(message: String) {
        main.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Fails fast: without Shizuku there is nothing an action can do, so say why
     * (not running vs. not granted) and open the app to fix it.
     */
    protected fun requireShizuku(): Boolean {
        val reason = TileActions.blockReason() ?: return true
        toast(reason)
        openApp()
        return false
    }

    protected fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(pending)
        } else {
            // Below 34 the Intent overload is the only one that exists; it is
            // deprecated, not broken, for API 30-33.
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }

    private companion object {
        const val TAG = "QuickTools"
    }
}
