package dev.herbert.quicktools.tiles

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import dev.herbert.quicktools.MainActivity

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

    protected fun render(label: String, subtitle: String, active: Boolean) {
        val tile = qsTile ?: return
        tile.label = label
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = subtitle
        }
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }

    protected fun renderOnMain(label: String, subtitle: String, active: Boolean) {
        main.post { render(label, subtitle, active) }
    }

    protected fun refreshOnMain() {
        main.post { refresh() }
    }

    protected fun onMain(block: () -> Unit) {
        main.post(block)
    }

    protected fun toast(message: String) {
        main.post {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    protected fun openApp() {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pending = PendingIntent.getActivity(
                this,
                0,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
