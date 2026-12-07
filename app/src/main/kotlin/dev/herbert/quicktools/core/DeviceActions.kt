package dev.herbert.quicktools.core

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import android.util.Log

object DeviceActions {
    private const val TAG = "QuickTools"

    fun canWriteSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun screenTimeout(context: Context): Int =
        Settings.System.getInt(
            context.contentResolver,
            Settings.System.SCREEN_OFF_TIMEOUT,
            Caffeine.DEFAULT_TIMEOUT_MS,
        )

    fun setScreenTimeout(context: Context, ms: Int): Boolean = try {
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_OFF_TIMEOUT, ms)
    } catch (t: Throwable) {
        Log.w(TAG, "Could not write screen timeout", t)
        false
    }

    /** Caffeine holds the screen on by pinning the system timeout; see [Caffeine]. */
    fun setCaffeine(context: Context, on: Boolean): Boolean {
        val settings = Caffeine.settings(context)
        return if (on) Caffeine.enable(settings) else Caffeine.disable(settings)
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
