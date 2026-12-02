package dev.herbert.quicktools.core

import android.content.Context

class Prefs private constructor(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("quicktools", Context.MODE_PRIVATE)

    var caffeineOn: Boolean
        get() = sp.getBoolean("caffeine_on", false)
        set(value) {
            sp.edit().putBoolean("caffeine_on", value).apply()
        }

    var savedTimeout: Int
        get() = sp.getInt("saved_timeout", 60_000)
        set(value) {
            sp.edit().putInt("saved_timeout", value).apply()
        }

    var netMode: Int
        get() = sp.getInt("net_mode", NetMode.PREF_4G.ordinal)
        set(value) {
            sp.edit().putInt("net_mode", value).apply()
        }

    /** Modes included in the tile cycle, by [NetMode] ordinal. Defaults to all. */
    var netCycle: Set<Int>
        get() = sp.getStringSet("net_cycle", null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            ?: NetMode.entries.map { it.ordinal }.toSet()
        set(value) {
            sp.edit().putStringSet("net_cycle", value.map { it.toString() }.toSet()).apply()
        }

    /** SIM slots the tile applies to; an empty set means the data SIM. */
    var netSlots: Set<Int>
        get() = sp.getStringSet("net_slots", null)
            ?.mapNotNull { it.toIntOrNull() }
            ?.toSet()
            .orEmpty()
        set(value) {
            sp.edit().putStringSet("net_slots", value.map { it.toString() }.toSet()).apply()
        }

    companion object {
        @Volatile
        private var instance: Prefs? = null

        fun get(context: Context): Prefs =
            instance ?: synchronized(this) {
                instance ?: Prefs(context).also { instance = it }
            }
    }
}
