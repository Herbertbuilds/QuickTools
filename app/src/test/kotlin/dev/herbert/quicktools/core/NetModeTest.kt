package dev.herbert.quicktools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetModeTest {

    @Test
    fun `empty selection means all modes in enum order`() {
        assertEquals(NetMode.entries, NetMode.cycle(emptySet()))
    }

    @Test
    fun `selection keeps enum order regardless of insertion`() {
        assertEquals(
            listOf(NetMode.FOUR_G_ONLY, NetMode.PREF_3G),
            NetMode.cycle(setOf(NetMode.PREF_3G.ordinal, NetMode.FOUR_G_ONLY.ordinal)),
        )
    }

    @Test
    fun `next wraps around the cycle`() {
        val cycle = NetMode.cycle(NetMode.entries.map { it.ordinal }.toSet())
        assertEquals(NetMode.PREF_4G, NetMode.FOUR_G_ONLY.nextIn(cycle))
        assertEquals(NetMode.PREF_3G, NetMode.PREF_4G.nextIn(cycle))
        assertEquals(NetMode.FOUR_G_ONLY, NetMode.PREF_3G.nextIn(cycle))
    }

    @Test
    fun `next for a mode outside the cycle is the first in it`() {
        val cycle = listOf(NetMode.FOUR_G_ONLY, NetMode.PREF_3G)
        assertEquals(NetMode.FOUR_G_ONLY, NetMode.PREF_4G.nextIn(cycle))
    }

    @Test
    fun `stored ordinal survives and garbage falls back to prefer 4G`() {
        assertEquals(NetMode.PREF_3G, NetMode.fromStored(NetMode.PREF_3G.ordinal))
        assertEquals(NetMode.PREF_4G, NetMode.fromStored(99))
        assertEquals(NetMode.PREF_4G, NetMode.fromStored(-1))
    }

    @Test
    fun `lte reading means 4G was forced`() {
        assertEquals(NetMode.FOUR_G_ONLY, NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_LTE, true))
    }

    @Test
    fun `3G and 2G readings mean the radio fell back`() {
        assertEquals(NetMode.PREF_3G, NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_HSPAP, true))
        assertEquals(NetMode.PREF_3G, NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_EDGE, true))
    }

    @Test
    fun `an idle or unknown radio says nothing`() {
        assertNull(NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_UNKNOWN, true))
        assertNull(NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_NR, true))
        assertNull(NetMode.fromNetworkType(android.telephony.TelephonyManager.NETWORK_TYPE_LTE, false))
    }

    @Test
    fun `the tile is active in every mode`() {
        NetMode.entries.forEach { assert(it.isActive) }
    }
}
