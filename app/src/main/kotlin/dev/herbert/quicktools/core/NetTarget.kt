package dev.herbert.quicktools.core

/**
 * Which SIMs the network tile changes. [DATA] follows the current data SIM, so
 * it keeps working when the user swaps which SIM carries mobile data.
 */
enum class NetTarget(
    val label: String,
    val description: String,
    val storedSlots: Set<Int>,
) {
    DATA("Data", "the data SIM", emptySet()),
    SIM1("SIM 1", "SIM 1", setOf(0)),
    SIM2("SIM 2", "SIM 2", setOf(1)),
    BOTH("Both", "both SIMs", setOf(0, 1));

    /** Concrete SIM slots to command, resolving [DATA] to the current data slot. */
    fun slots(dataSlot: Int): List<Int> = when (this) {
        DATA -> listOf(dataSlot)
        SIM1 -> listOf(0)
        SIM2 -> listOf(1)
        BOTH -> listOf(0, 1)
    }

    companion object {
        fun fromSlots(slots: Set<Int>): NetTarget =
            entries.firstOrNull { it.storedSlots == slots } ?: DATA
    }
}
