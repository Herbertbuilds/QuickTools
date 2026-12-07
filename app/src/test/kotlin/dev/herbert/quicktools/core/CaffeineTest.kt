package dev.herbert.quicktools.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaffeineTest {

    /** In-memory stand-in for the system setting and the stored timeout. */
    private class FakeSettings(
        initial: Int = 60_000,
        storedTimeout: Int? = null,
        initiallyOn: Boolean = false,
        canWrite: Boolean = true,
    ) : Caffeine.Settings {
        var current: Int = initial
        var stored: Int? = storedTimeout
        var isOn: Boolean = initiallyOn
        var writeSucceeds: Boolean = canWrite
        var writes = 0
        override fun read(): Int = current
        override fun write(ms: Int): Boolean {
            writes++
            if (!writeSucceeds) return false
            current = ms
            return true
        }

        override fun savedTimeout(): Int? = stored
        override fun save(timeout: Int) {
            stored = timeout
        }

        override fun markPinned(value: Boolean) {
            isOn = value
        }
    }

    @Test
    fun `enable pins the timeout and remembers what was there`() {
        val settings = FakeSettings(initial = 30_000)

        assertTrue(Caffeine.enable(settings))
        assertEquals(Caffeine.MAX_TIMEOUT, settings.current.toLong())
        assertEquals(30_000, settings.stored)
        assertTrue(settings.isOn)
    }

    @Test
    fun `disable restores the remembered timeout`() {
        val settings = FakeSettings(initial = Caffeine.MAX_TIMEOUT.toInt(), storedTimeout = 30_000, initiallyOn = true)

        assertTrue(Caffeine.disable(settings))
        assertEquals(30_000, settings.current)
        assertFalse(settings.isOn)
    }

    @Test
    fun `disable keeps a timeout the user changed while caffeine was on`() {
        // Caffeine pinned the timeout, but the user has since picked 15 s.
        val settings = FakeSettings(initial = 15_000, storedTimeout = 30_000, initiallyOn = true)

        assertTrue(Caffeine.disable(settings))
        assertEquals(15_000, settings.current)
        assertFalse(settings.isOn)
    }

    @Test
    fun `disable without a remembered timeout falls back to the default`() {
        val settings = FakeSettings(initial = Caffeine.MAX_TIMEOUT.toInt(), storedTimeout = null, initiallyOn = true)

        assertTrue(Caffeine.disable(settings))
        assertEquals(Caffeine.DEFAULT_TIMEOUT_MS, settings.current)
    }

    @Test
    fun `a remembered pin never restores forever-screen-on`() {
        val settings = FakeSettings(initial = Caffeine.MAX_TIMEOUT.toInt(), storedTimeout = Int.MAX_VALUE, initiallyOn = true)

        assertTrue(Caffeine.disable(settings))
        assertEquals(Caffeine.DEFAULT_TIMEOUT_MS, settings.current)
    }

    @Test
    fun `enabling when already pinned does not overwrite the real timeout`() {
        // A previous run was killed after pinning but before saving the timeout.
        val settings = FakeSettings(initial = Caffeine.MAX_TIMEOUT.toInt(), storedTimeout = 45_000)

        assertTrue(Caffeine.enable(settings))
        assertEquals(45_000, settings.stored)
        assertEquals(Caffeine.MAX_TIMEOUT, settings.current.toLong())
        assertEquals(0, settings.writes)
    }

    @Test
    fun `a failed write leaves the state alone`() {
        val settings = FakeSettings(initial = 60_000, canWrite = false)

        assertFalse(Caffeine.enable(settings))
        assertFalse(settings.isOn)
        assertNull(settings.stored)
        assertEquals(60_000, settings.current)
    }

    @Test
    fun `pin stays below the maximum integer so it can be recognised`() {
        assertTrue(Caffeine.MAX_TIMEOUT < Int.MAX_VALUE.toLong())
    }

    @Test
    fun `pin is long enough that it never expires during a session`() {
        assertTrue(Caffeine.MAX_TIMEOUT >= 12 * 60 * 60 * 1000L)
    }
}
