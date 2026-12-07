package dev.herbert.quicktools.core

import android.telephony.SubscriptionManager

/**
 * Applies a network mode through the platform's own phone command, which runs
 * as the shell identity under Shizuku. Returns null on success or a short error.
 *
 * `cmd phone set-allowed-network-types-for-users` takes the bitmask as a binary
 * string and needs the SIM slot, not the subscription id.
 */
object NetworkControl {

    /**
     * Where the current mode is read from. The tile applies modes outside this
     * app (and airplane mode changes them too), so real telephony state is
     * authoritative; the stored value only answers when the platform cannot say.
     */
    var currentMode: () -> NetMode? = { null }

    fun apply(mode: NetMode, target: NetTarget = NetTarget.DATA): String? {
        val slots = target.slots(dataSlot())
        val bitmask = mode.mask.toString(2)
        var failure: String? = null

        for (slot in slots) {
            val result = ShizukuBridge.shell(
                "cmd phone set-allowed-network-types-for-users -s $slot $bitmask",
            )
            val error = parseResult(result.exitCode, result.output)
                ?: continue
            if (failure == null) {
                failure = if (slots.size > 1) "SIM ${slot + 1}: $error" else error
            }
        }

        return failure
    }

    /** Null when the command succeeded, otherwise the short reason it did not. */
    fun parseResult(exitCode: Int, output: String): String? = when {
        exitCode != 0 -> output.ifBlank { "exit $exitCode" }
        !output.contains("completed") -> output.ifBlank { "rejected by telephony" }
        else -> null
    }

    /** Inferred mode from a 4G command's success: the state the device is in now. */
    fun inferredMode(commandExitCode: Int, output: String, requested: NetMode): NetMode? =
        if (parseResult(commandExitCode, output) == null) requested else null

    /** Slot index of the SIM that currently carries mobile data. */
    fun dataSlot(): Int {
        val subId = runCatching { SubscriptionManager.getDefaultDataSubscriptionId() }
            .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return 0
        val slot = runCatching { SubscriptionManager.getSlotIndex(subId) }.getOrDefault(-1)
        return if (slot < 0) 0 else slot
    }
}
