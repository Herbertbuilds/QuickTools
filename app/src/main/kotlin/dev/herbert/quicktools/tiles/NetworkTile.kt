package dev.herbert.quicktools.tiles

import dev.herbert.quicktools.core.NetMode
import dev.herbert.quicktools.core.NetTarget
import dev.herbert.quicktools.core.NetworkControl
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.ShizukuBridge

class NetworkTile : BaseTile() {
    override fun refresh() {
        val prefs = Prefs.get(this)
        val mode = NetMode.fromStored(prefs.netMode)
        val target = NetTarget.fromSlots(prefs.netSlots)
        render("Network", "${mode.short} · ${target.label}", mode.forced)
    }

    override fun onTileClick() {
        if (!ShizukuBridge.granted()) {
            toast("Grant Shizuku access in QuickTools")
            openApp()
            return
        }
        val prefs = Prefs.get(this)
        val next = NetMode.fromStored(prefs.netMode).nextIn(NetMode.cycle(prefs.netCycle))
        val target = NetTarget.fromSlots(prefs.netSlots)
        Thread {
            val error = NetworkControl.apply(next, target)
            if (error == null) {
                Prefs.get(this).netMode = next.ordinal
                refreshOnMain()
            } else {
                toast("Network: $error")
            }
        }.start()
    }
}
