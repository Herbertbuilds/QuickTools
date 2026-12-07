package dev.herbert.quicktools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NetTargetTest {

    @Test
    fun `data resolves to the current data slot`() {
        assertEquals(listOf(0), NetTarget.DATA.slots(0))
        assertEquals(listOf(1), NetTarget.DATA.slots(1))
    }

    @Test
    fun `fixed targets ignore the data slot`() {
        assertEquals(listOf(0), NetTarget.SIM1.slots(1))
        assertEquals(listOf(1), NetTarget.SIM2.slots(0))
        assertEquals(listOf(0, 1), NetTarget.BOTH.slots(0))
    }

    @Test
    fun `every target round-trips through its stored slots`() {
        NetTarget.entries.forEach { target ->
            assertEquals(target, NetTarget.fromSlots(target.storedSlots))
        }
    }

    @Test
    fun `an unknown selection falls back to the data SIM`() {
        assertEquals(NetTarget.DATA, NetTarget.fromSlots(setOf(7)))
    }

    @Test
    fun `a successful command reports the requested mode`() {
        assertEquals(
            NetMode.PREF_3G,
            NetworkControl.inferredMode(0, "completed", NetMode.PREF_3G),
        )
        assertNull(NetworkControl.inferredMode(1, "permission denied", NetMode.PREF_3G))
    }

    @Test
    fun `a failing command is not treated as success`() {
        assertEquals("exit 1", NetworkControl.parseResult(1, ""))
        assertEquals("rejected by telephony", NetworkControl.parseResult(0, ""))
        assertEquals("some error", NetworkControl.parseResult(1, "some error"))
        assertNull(NetworkControl.parseResult(0, "Network types applied (completed)"))
    }
}
