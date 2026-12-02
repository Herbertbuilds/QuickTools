package dev.herbert.quicktools.core

object Timeouts {
    val presets = intArrayOf(15_000, 30_000, 60_000, 120_000, 300_000, 600_000, 1_800_000)

    fun next(current: Int): Int = presets[(presets.indexOf(current) + 1) % presets.size]

    fun label(ms: Int): String = when {
        ms >= DeviceActions.MAX_TIMEOUT -> "Never"
        ms >= 60_000 -> "${ms / 60_000} min"
        else -> "${ms / 1000} s"
    }
}
