package dev.herbert.quicktools.core

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

data class ShellResult(val exitCode: Int, val output: String) {
    val ok: Boolean get() = exitCode == 0
}

object ShizukuBridge {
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
        false
    }

    fun shell(command: String): ShellResult = try {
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
        waiter.join(TimeUnit.SECONDS.toMillis(SHELL_TIMEOUT_SECONDS))
        if (waiter.isAlive) {
            process.destroy()
            waiter.join(1_000)
            return ShellResult(-1, "Shell command timed out")
        }

        val output = process.inputStream.bufferedReader().use { it.readText() }.trim()
        ShellResult(exitCode, output)
    } catch (t: Throwable) {
        ShellResult(-1, t.message ?: t.javaClass.simpleName)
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
        }.getOrNull()
    }
}
