package dev.herbert.quicktools.core

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings

object DeviceActions {
    const val MAX_TIMEOUT = Int.MAX_VALUE

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun screenTimeout(context: Context): Int =
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            60_000,
        )

    fun setScreenTimeout(context: Context, ms: Int): Boolean = try {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
        true
    } catch (t: Throwable) {
        false
    }

    /** Caffeine holds the screen on by pinning the system timeout to its maximum. */
    fun setCaffeine(context: Context, on: Boolean): Boolean {
        val prefs = Prefs.get(context)
        if (on) {
            val previous = screenTimeout(context)
            if (!setScreenTimeout(context, MAX_TIMEOUT)) return false
            prefs.savedTimeout = previous
            prefs.caffeineOn = true
        } else {
            if (!setScreenTimeout(context, prefs.savedTimeout)) return false
            prefs.caffeineOn = false
        }
        return true
    }

    fun freeRamBytes(context: Context): Long {
        val manager = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(info)
        return info.availMem
    }

    fun killBackground(): ShellResult = ShizukuBridge.shell("am kill-all")

    fun trimCaches(): ShellResult = ShizukuBridge.shell("pm trim-caches 999999999999")
}
