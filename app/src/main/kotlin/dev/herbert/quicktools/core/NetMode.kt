package dev.herbert.quicktools.core

import android.telephony.TelephonyManager

/**
 * The three modes the tile can cycle through, in tap order.
 *
 * Masks match Samsung's own network-type bitmasks: everything except NR so
 * "Prefer 4G" caps at LTE, and 3G drops LTE as well.
 */
enum class NetMode(val title: String, val short: String, val mask: Long, val forced: Boolean) {
    FOUR_G_ONLY(
        title = "4G only",
        short = "4G only",
        mask = 0b1000000000000L,
        forced = true,
    ),
    PREF_4G(
        title = "Prefer 4G",
        short = "Pref 4G",
        mask = 392191L,
        forced = false,
    ),
    PREF_3G(
        title = "Prefer 3G",
        short = "Pref 3G",
        mask = 125951L,
        forced = true,
    );

    /**
     * The tile is active whenever it holds a chosen mode, which is always:
     * highlighting only "forced" modes read as "broken" for the default mode.
     */
    val isActive: Boolean
        get() = true

    /** Next mode in [cycle], wrapping around; the first one when this is not in it. */
    fun nextIn(cycle: List<NetMode>): NetMode {
        if (cycle.isEmpty()) return this
        val index = cycle.indexOf(this)
        return cycle[(index + 1) % cycle.size]
    }

    companion object {
        fun fromStored(value: Int): NetMode = entries.getOrElse(value) { PREF_4G }

        /** Selected cycle modes in enum order; an empty selection means all three. */
        fun cycle(stored: Set<Int>): List<NetMode> =
            entries.filter { it.ordinal in stored }.ifEmpty { entries }

        /**
         * Best guess at the mode a working radio is in, from the network type it
         * currently reports: LTE means 4G was forced, a 3G or 2G hit means the
         * radio fell back to a lower technology.
         *
         * Null when nothing can be told (idle radio, no service, NR), and callers
         * fall back to the mode the tile last applied.
         */
        fun fromNetworkType(activeType: Int, isReady: Boolean): NetMode? {
            if (!isReady) return null
            return when (activeType) {
                TelephonyManager.NETWORK_TYPE_LTE,
                TelephonyManager.NETWORK_TYPE_IWLAN,
                -> FOUR_G_ONLY

                TelephonyManager.NETWORK_TYPE_UMTS,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA,
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_GPRS,
                TelephonyManager.NETWORK_TYPE_EDGE,
                // 2.5G and CDMA family. These constants are deprecated (their
                // values are frozen) but a phone that reports them on the
                // 3G-only mask has still fallen back, which is what we want.
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_CDMA,
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_1xRTT,
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_IDEN,
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_EVDO_0,
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_EVDO_A,
                @Suppress("DEPRECATION")
                TelephonyManager.NETWORK_TYPE_EVDO_B,
                -> PREF_3G

                else -> null
            }
        }
    }
}
