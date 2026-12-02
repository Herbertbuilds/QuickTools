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

    fun apply(mode: NetMode, target: NetTarget = NetTarget.DATA): String? {
        val slots = target.slots(dataSlot())
        val bitmask = mode.mask.toString(2)
        var failure: String? = null

        for (slot in slots) {
            val result = ShizukuBridge.shell(
                "cmd phone set-allowed-network-types-for-users -s $slot $bitmask",
            )
            val error = when {
                !result.ok -> result.output.ifBlank { "exit ${result.exitCode}" }
                !result.output.contains("completed") ->
                    result.output.ifBlank { "rejected by telephony" }
                else -> null
            }
            if (error != null && failure == null) {
                failure = if (slots.size > 1) "SIM ${slot + 1}: $error" else error
            }
        }

        return failure
    }

    /** Slot index of the SIM that currently carries mobile data. */
    fun dataSlot(): Int {
        val subId = runCatching { SubscriptionManager.getDefaultDataSubscriptionId() }
            .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return 0
        val slot = runCatching { SubscriptionManager.getSlotIndex(subId) }.getOrDefault(-1)
        return if (slot < 0) 0 else slot
    }
}
