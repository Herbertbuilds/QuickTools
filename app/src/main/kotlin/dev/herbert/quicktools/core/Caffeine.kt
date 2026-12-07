package dev.herbert.quicktools.core

import android.content.Context
import android.provider.Settings
import android.util.Log

/**
 * The screen-timeout half of Caffeine, free of context plumbing so it can be
 * unit tested. All functions are fail-soft: a false return means "did not write".
 */
internal object Caffeine {

    /**
     * 24 hours in milliseconds, deliberately below [Int.MAX_VALUE]: a maximum
     * timeout is also what caffeine writes, so a stored maximum could never be
     * told apart from caffeine's own pin and would restore forever-screen-on.
     */
    const val MAX_TIMEOUT = 86_400_000L

    /** Android's own default screen timeout, used when Settings has no value. */
    const val DEFAULT_TIMEOUT_MS = 60_000

    interface Settings {
        fun read(): Int
        fun write(ms: Int): Boolean
        fun savedTimeout(): Int?
        fun save(timeout: Int)
        fun markPinned(value: Boolean)
    }

    /** Android-backed settings; the app passes one of these in. */
    fun settings(context: Context): Settings {
        val prefs = Prefs.get(context)
        return object : Settings {
            override fun read(): Int = DeviceActions.screenTimeout(context)
            override fun write(ms: Int): Boolean = DeviceActions.setScreenTimeout(context, ms)
            override fun savedTimeout(): Int? =
                if (prefs.hasSavedTimeout) prefs.savedTimeout else null
            override fun save(timeout: Int) {
                prefs.savedTimeout = timeout
            }
            override fun markPinned(value: Boolean) {
                prefs.caffeineOn = value
            }
        }
    }

    /**
     * Pin the timeout to [MAX_TIMEOUT] and remember the user's value.
     *
     * Already-pinned is treated as success: an earlier run was killed before it
     * could save the timeout, and pinning again would overwrite the real value.
     */
    fun enable(settings: Settings): Boolean {
        val current = settings.read()
        if (current.toLong() == MAX_TIMEOUT) {
            settings.markPinned(true)
            return true
        }
        if (!settings.write(MAX_TIMEOUT.toInt())) return false
        settings.save(current)
        settings.markPinned(true)
        return true
    }

    /**
     * Restore the remembered timeout, unless the user has changed the timeout
     * in Settings since (their value is newer and wins), and never restore
     * something that is itself a pin or nonsense.
     */
    fun disable(settings: Settings): Boolean {
        val current = settings.read()
        val remembered = settings.savedTimeout()
        val target = when {
            current.toLong() != MAX_TIMEOUT -> current
            remembered == null -> DEFAULT_TIMEOUT_MS
            remembered <= 0 || remembered.toLong() >= MAX_TIMEOUT -> DEFAULT_TIMEOUT_MS
            else -> remembered
        }
        if (!settings.write(target)) return false
        settings.markPinned(false)
        return true
    }
}
