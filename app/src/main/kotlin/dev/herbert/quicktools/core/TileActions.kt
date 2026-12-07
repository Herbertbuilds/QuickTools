package dev.herbert.quicktools.core

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.telephony.TelephonyManager
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean

/**
 * The tile actions, shared by the tiles and the app so the two cannot drift,
 * and so a double-tap cannot run the same action twice.
 *
 * Every action runs off the main thread, is skipped while an earlier run of the
 * same action is still going (returning false), and reports on the main thread.
 */
object TileActions {
    private const val TAG = "QuickTools"
    private const val MEGABYTE = 1_048_576L

    sealed interface Result {
        data object Done : Result
        data class Failed(val message: String) : Result
    }

    private val main = Handler(Looper.getMainLooper())
    private val networkBusy = AtomicBoolean(false)
    private val ramBusy = AtomicBoolean(false)
    private val cacheBusy = AtomicBoolean(false)

    /** A message when Shizuku cannot run an action right now, else null. */
    fun blockReason(): String? = when {
        !ShizukuBridge.running() -> "Start Shizuku, then grant QuickTools access"
        !ShizukuBridge.granted() -> "Grant Shizuku access in QuickTools"
        else -> null
    }

    /**
     * Pins or restores the screen timeout. Writes Settings synchronously, so the
     * caller can refresh its state straight after; only the callback is posted.
     */
    fun toggleCaffeine(context: Context, done: (Result, Boolean) -> Unit) {
        val prefs = Prefs.get(context)
        val turningOn = !prefs.caffeineOn
        val ok = DeviceActions.setCaffeine(context, turningOn)
        if (!ok) Log.w(TAG, "Could not write the screen timeout")
        main.post {
            done(
                if (ok) Result.Done else Result.Failed("Could not change the screen timeout"),
                turningOn,
            )
        }
    }

    /** Applies the next mode in the user's cycle. Returns false if one is still running. */
    fun cycleNetwork(context: Context, done: (Result, NetMode?) -> Unit): Boolean =
        runOnce(networkBusy) {
            val prefs = Prefs.get(context)
            val next = currentMode(context, prefs).nextIn(NetMode.cycle(prefs.netCycle))
            val target = NetTarget.fromSlots(prefs.netSlots)
            val error = NetworkControl.apply(next, target)
            main.post {
                if (error == null) {
                    prefs.netMode = next.ordinal
                    done(Result.Done, next)
                } else {
                    Log.w(TAG, "Network switch to ${next.title} failed: $error")
                    done(Result.Failed(shortError(error)), null)
                }
            }
        }

    /** Runs `am kill-all` and reports how much free RAM changed. */
    fun freeRam(context: Context, done: (Result, freedMb: Long) -> Unit): Boolean =
        runOnce(ramBusy) {
            val before = DeviceActions.freeRamBytes(context)
            val result = DeviceActions.killBackground()
            val after = DeviceActions.freeRamBytes(context)
            main.post {
                if (result.ok) {
                    done(Result.Done, ((after - before) / MEGABYTE).coerceAtLeast(0))
                } else {
                    Log.w(TAG, "am kill-all failed: ${result.output}")
                    done(Result.Failed(shortError(result.output)), 0L)
                }
            }
        }

    /** Runs `pm trim-caches`. */
    fun trimCaches(context: Context, done: (Result) -> Unit): Boolean =
        runOnce(cacheBusy) {
            val result = DeviceActions.trimCaches()
            main.post {
                if (result.ok) {
                    done(Result.Done)
                } else {
                    Log.w(TAG, "pm trim-caches failed: ${result.output}")
                    done(Result.Failed(shortError(result.output)))
                }
            }
        }

    /**
     * Runs [block] on a daemon worker unless the same action is already running.
     * A skipped call starts nothing and says so, so callers never show a
     * "working" state for work that never began.
     */
    private fun runOnce(busy: AtomicBoolean, block: () -> Unit): Boolean {
        if (!busy.compareAndSet(false, true)) return false
        Thread {
            try {
                block()
            } catch (t: Throwable) {
                Log.e(TAG, "Tile action crashed", t)
            } finally {
                busy.set(false)
            }
        }.apply {
            isDaemon = true
            start()
        }
        return true
    }

    /** Current mode: what the radio reports, falling back to what we last applied. */
    private fun currentMode(context: Context, prefs: Prefs): NetMode =
        readNetworkType(context) ?: NetMode.fromStored(prefs.netMode)

    /** The radio's current technology, or null when it cannot say. */
    @SuppressLint("MissingPermission")
    private fun readNetworkType(context: Context): NetMode? = runCatching {
        // getDataNetworkType throws without READ_PHONE_STATE. QuickTools has
        // only ever asked for WRITE_SETTINGS, so the tile just uses its
        // stored mode when the platform will not answer.
        val manager = context.getSystemService(TelephonyManager::class.java)
            ?: return@runCatching null
        NetMode.fromNetworkType(
            activeType = manager.dataNetworkType,
            isReady = manager.simState == TelephonyManager.SIM_STATE_READY,
        )
    }.getOrNull()

    /** First non-blank line of shell output: enough to diagnose, short enough for a toast. */
    private fun shortError(output: String): String =
        output.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(120)
            ?: "The command was rejected"
}
