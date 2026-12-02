package dev.herbert.quicktools.core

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
    }
}
