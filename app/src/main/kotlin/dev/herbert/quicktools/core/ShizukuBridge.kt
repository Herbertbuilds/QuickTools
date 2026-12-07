package dev.herbert.quicktools.core

import android.content.pm.PackageManager
import android.util.Log
import rikka.shizuku.Shizuku
import java.io.InputStream
import java.util.concurrent.TimeUnit

data class ShellResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

object ShizukuBridge {
    private const val TAG = "QuickTools"
    const val PERMISSION_REQUEST_CODE = 4001
    private const val SHELL_TIMEOUT_SECONDS = 20L

    fun running(): Boolean = try {
        Shizuku.pingBinder()
    } catch (t: Throwable) {
        false
    }

    fun granted(): Boolean = try {
        running() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (t: Throwable) {
        false
    }

    fun requestPermission(): Boolean = try {
        Shizuku.requestPermission(PERMISSION_REQUEST_CODE)
        true
    } catch (t: Throwable) {
        Log.w(TAG, "Shizuku permission request failed", t)
        false
    }

    fun shell(command: String): ShellResult = try {
        shellOrTimeout(command)
    } catch (t: Throwable) {
        Log.w(TAG, "Shell command failed: $command", t)
        ShellResult(-1, t.message ?: t.javaClass.simpleName)
    }

    private fun shellOrTimeout(command: String): ShellResult {
        val method = newProcessMethod ?: return ShellResult(-1, "Shizuku shell unavailable")
        val process = method.invoke(
            null,
            arrayOf("sh", "-c", "$command 2>&1"),
            null,
            null,
        ) as? Process ?: return ShellResult(-1, "Shizuku did not create a shell process")

        // Shizuku's remote Process does not implement waitFor(timeout), so wait
        // for it on a helper thread and stop it when that takes too long.
        var exitCode = -1
        val waiter = Thread {
            exitCode = runCatching { process.waitFor() }.getOrDefault(-1)
        }.apply {
            isDaemon = true
            start()
        }
        // Drain the output while the process runs. Reading only after waitFor()
        // deadlocks any command that fills the pipe buffer (about 64 KB).
        val output = StringBuilder()
        val reader = Thread {
            runCatching { readAll(process.inputStream, output) }
        }.apply {
            isDaemon = true
            start()
        }

        waiter.join(TimeUnit.SECONDS.toMillis(SHELL_TIMEOUT_SECONDS))
        if (waiter.isAlive) {
            process.destroy()
            waiter.join(1_000)
            reader.join(1_000)
            return ShellResult(-1, "Shell command timed out")
        }
        reader.join(1_000)

        val text = synchronized(output) { output.toString().trim() }
        return ShellResult(exitCode, text)
    }

    private fun readAll(stream: InputStream, into: StringBuilder) {
        stream.bufferedReader().use { reader ->
            val buffer = CharArray(8_192)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                synchronized(into) { into.append(buffer, 0, count) }
            }
        }
    }

    // The API keeps newProcess private; reflection is the supported escape hatch.
    private val newProcessMethod: java.lang.reflect.Method? by lazy {
        runCatching {
            Shizuku::class.java
                .getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java,
                    Array<String>::class.java,
                    String::class.java,
                )
                .apply { isAccessible = true }
        }.onFailure { Log.e(TAG, "Shizuku newProcess not found", it) }
            .getOrNull()
    }
}
