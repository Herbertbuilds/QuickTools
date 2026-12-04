package dev.herbert.quicktools

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import dev.herbert.quicktools.core.DeviceActions
import dev.herbert.quicktools.core.NetMode
import dev.herbert.quicktools.core.NetTarget
import dev.herbert.quicktools.core.NetworkControl
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.ShizukuBridge
import rikka.shizuku.Shizuku

class MainActivity : Activity() {

    private lateinit var shizukuValue: TextView
    private lateinit var settingsValue: TextView
    private lateinit var caffeineValue: TextView
    private lateinit var dozeValue: TextView
    private lateinit var networkValue: TextView
    private lateinit var networkSubtitle: TextView
    private lateinit var ramValue: TextView
    private lateinit var cacheValue: TextView
    private lateinit var messageView: TextView

    private val modeChips = mutableMapOf<NetMode, TextView>()
    private val targetChips = mutableMapOf<NetTarget, TextView>()

    private var cacheCleared = false
    private var dozeChecked = false

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuBridge.PERMISSION_REQUEST_CODE) {
                runOnUiThread {
                    refreshValues()
                    show(
                        if (grantResult == PackageManager.PERMISSION_GRANTED) {
                            "Shizuku access granted"
                        } else {
                            "Shizuku access denied"
                        },
                    )
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }
    }

    override fun onResume() {
        super.onResume()
        refreshValues()
    }

    override fun onDestroy() {
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
        super.onDestroy()
    }

    // ---- layout ----------------------------------------------------------

    private fun buildUi(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.bg))
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }

        root.addView(TextView(this).apply {
            text = "QuickTools"
            setTextColor(color(R.color.text))
            textSize = 30f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })

        root.addView(TextView(this).apply {
            text = "Five tiles for your quick settings"
            setTextColor(color(R.color.muted))
            textSize = 14f
            setPadding(0, dp(4), 0, dp(24))
        })

        root.addView(permissionsCard(), cardParams())
        root.addView(actionsCard(), cardParams())
        root.addView(networkCard(), cardParams())
        root.addView(hintCard(), cardParams())

        messageView = TextView(this).apply {
            setTextColor(color(R.color.accent))
            textSize = 13f
            setPadding(dp(4), dp(12), dp(4), 0)
        }
        root.addView(messageView)

        return ScrollView(this).apply {
            setBackgroundColor(color(R.color.bg))
            isFillViewport = true
            addView(root)
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                )
                view.setPadding(0, bars.top, 0, bars.bottom)
                WindowInsets.CONSUMED
            }
        }
    }

    private fun permissionsCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel("Permissions"))

        val shizuku = row(
            title = "Shizuku",
            subtitle = "Powers Doze, network, RAM and cache actions",
            trailing = "Checking",
        ) { grantShizuku() }
        shizukuValue = shizuku.value
        card.addView(shizuku.view)

        val settings = row(
            title = "Modify system settings",
            subtitle = "Needed by caffeine",
            trailing = "Checking",
        ) { grantWriteSettings() }
        settingsValue = settings.value
        card.addView(settings.view)

        card.addView(
            row(
                title = "Open Shizuku",
                subtitle = "Grant or revoke access",
                trailing = "›",
            ) { openShizuku() }.view,
        )

        return card
    }

    private fun actionsCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel("Try it"))

        val caffeine = row("Caffeine", "Keep the screen awake · no Shizuku", "Off") {
            testCaffeine()
        }
        caffeineValue = caffeine.value
        card.addView(caffeine.view)

        val doze = row("Doze", "Keep the phone awake with the screen off · needs Shizuku", "…") {
            testDoze()
        }
        dozeValue = doze.value
        card.addView(doze.view)

        val network = row("Network mode", "Step through your picked modes · needs Shizuku", "Pref 4G") {
            testNetwork()
        }
        networkValue = network.value
        networkSubtitle = network.subtitle
        card.addView(network.view)

        val ram = row("Free RAM", "Kill background processes · needs Shizuku", "0 MB free") {
            testRam()
        }
        ramValue = ram.value
        card.addView(ram.view)

        val cache = row("Clear caches", "Trim caches of all apps · needs Shizuku", "Tap to clear") {
            testCache()
        }
        cacheValue = cache.value
        card.addView(cache.view)

        return card
    }

    private fun networkCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel("Network tile"))
        card.addView(caption("Keep the modes the tile steps through. Tap one to remove it."))

        val modeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), 0, dp(8), dp(4))
        }
        modeChips.clear()
        NetMode.entries.forEach { mode ->
            val chip = chip(mode.title)
            chip.setOnClickListener { toggleMode(mode) }
            modeChips[mode] = chip
            modeRow.addView(chip, chipParams())
        }
        card.addView(modeRow)

        card.addView(caption("Applies to"))
        val targetRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), 0, dp(8), dp(10))
        }
        targetChips.clear()
        NetTarget.entries.forEach { target ->
            val chip = chip(target.label)
            chip.setOnClickListener { selectTarget(target) }
            targetChips[target] = chip
            targetRow.addView(chip, chipParams())
        }
        card.addView(targetRow)

        return card
    }

    private fun hintCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel("Tiles"))
        card.addView(TextView(this).apply {
            text = "Open the quick settings edit screen and add the five tiles. Once they sit in the tiles card, each one shows its state under the name."
            setTextColor(color(R.color.muted))
            textSize = 14f
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(14), dp(2), dp(14), dp(12))
        })
        return card
    }

    private class RowView(val view: View, val value: TextView, val subtitle: TextView)

    private fun row(title: String, subtitle: String, trailing: String, onClick: () -> Unit): RowView {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(12), dp(14), dp(12))
            isClickable = true
            isFocusable = true
            background = ripple(dp(14))
            setOnClickListener { onClick() }
        }

        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(TextView(this).apply {
            text = title
            setTextColor(color(R.color.text))
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })
        val subtitleView = TextView(this).apply {
            text = subtitle
            setTextColor(color(R.color.muted))
            textSize = 12.5f
            setPadding(0, dp(2), 0, 0)
        }
        texts.addView(subtitleView)
        container.addView(
            texts,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f),
        )

        val value = TextView(this).apply {
            text = trailing
            setTextColor(color(R.color.accent))
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(12), 0, 0, 0)
        }
        container.addView(value)

        return RowView(container, value, subtitleView)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(color(R.color.surface))
        }
        setPadding(dp(6), dp(4), dp(6), dp(6))
    }

    private fun cardParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = dp(14) }

    private fun sectionLabel(text: String) = TextView(this).apply {
        this.text = text.uppercase()
        setTextColor(color(R.color.muted))
        textSize = 12f
        letterSpacing = 0.1f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setPadding(dp(14), dp(12), dp(14), dp(8))
    }

    private fun ripple(radius: Int): RippleDrawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius.toFloat()
            setColor(0x00000000)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius.toFloat()
            setColor(0xFFFFFFFF.toInt())
        }
        return RippleDrawable(ColorStateList.valueOf(0x26FFFFFF), content, mask)
    }

    private fun caption(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(color(R.color.muted))
        textSize = 12.5f
        setPadding(dp(14), dp(2), dp(14), dp(8))
    }

    private fun chip(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(color(R.color.muted))
        textSize = 13f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        gravity = Gravity.CENTER
        setPadding(dp(4), dp(9), dp(4), dp(9))
        background = chipBackground(false)
        isClickable = true
        isFocusable = true
    }

    private fun chipParams() = LinearLayout.LayoutParams(
        0,
        ViewGroup.LayoutParams.WRAP_CONTENT,
        1f,
    ).apply {
        marginStart = dp(3)
        marginEnd = dp(3)
    }

    private fun chipBackground(selected: Boolean) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(12).toFloat()
        setColor(if (selected) 0x33FFC24B else color(R.color.surface_high))
        setStroke(dp(1), if (selected) color(R.color.accent) else 0x1FFFFFFF)
    }

    // ---- state -----------------------------------------------------------

    private fun refreshValues() {
        val running = ShizukuBridge.running()
        val granted = running && ShizukuBridge.granted()
        shizukuValue.text = when {
            granted -> "Granted"
            running -> "Not granted"
            else -> "Not running"
        }
        shizukuValue.setTextColor(
            color(
                when {
                    granted -> R.color.ok
                    running -> R.color.warn
                    else -> R.color.bad
                },
            ),
        )

        val canWrite = DeviceActions.canWriteSettings(this)
        settingsValue.text = if (canWrite) "Allowed" else "Not allowed"
        settingsValue.setTextColor(color(if (canWrite) R.color.ok else R.color.warn))

        val prefs = Prefs.get(this)
        caffeineValue.text = if (prefs.caffeineOn) "On" else "Off"
        networkValue.text = NetMode.fromStored(prefs.netMode).short
        val target = NetTarget.fromSlots(prefs.netSlots)
        networkSubtitle.text = "${target.label} · " +
            NetMode.cycle(prefs.netCycle).joinToString(" → ") { it.short } +
            " · needs Shizuku"
        ramValue.text = "${DeviceActions.freeRamBytes(this) / 1_048_576} MB free"
        refreshDoze()
        if (!cacheCleared) cacheValue.text = "Tap to clear"
        refreshChips()
    }

    /**
     * Each state read is two Shizuku round trips, so only check when Shizuku is
     * granted and once per app session; a tap keeps the value current.
     */
    private fun refreshDoze() {
        if (dozeChecked) return
        if (!ShizukuBridge.granted()) {
            dozeValue.text = "Needs Shizuku"
            return
        }
        dozeChecked = true
        Thread {
            val on = DeviceActions.dozeOn()
            runOnUiThread { dozeValue.text = if (on) "On" else "Off" }
        }.start()
    }

    private fun refreshChips() {
        val prefs = Prefs.get(this)
        modeChips.forEach { (mode, chip) -> styleChip(chip, mode.ordinal in prefs.netCycle) }
        val target = NetTarget.fromSlots(prefs.netSlots)
        targetChips.forEach { (candidate, chip) -> styleChip(chip, candidate == target) }
    }

    private fun styleChip(chip: TextView, selected: Boolean) {
        chip.background = chipBackground(selected)
        chip.setTextColor(color(if (selected) R.color.accent else R.color.muted))
    }

    private fun toggleMode(mode: NetMode) {
        val prefs = Prefs.get(this)
        val current = prefs.netCycle
        val next = if (mode.ordinal in current) current - mode.ordinal else current + mode.ordinal
        if (next.isEmpty()) {
            show("Keep at least one network mode")
            return
        }
        prefs.netCycle = next
        refreshValues()
        show(
            if (mode.ordinal in next) {
                "${mode.title} added to the cycle"
            } else {
                "${mode.title} removed from the cycle"
            },
        )
    }

    private fun selectTarget(target: NetTarget) {
        val prefs = Prefs.get(this)
        if (prefs.netSlots == target.storedSlots) return
        prefs.netSlots = target.storedSlots
        refreshValues()
        show("Network tile now applies to ${target.description}")
    }

    private fun show(message: String) {
        messageView.text = message
    }

    // ---- permissions -----------------------------------------------------

    private fun grantShizuku() {
        if (!ShizukuBridge.running()) {
            show("Start Shizuku first")
            return
        }
        if (ShizukuBridge.granted()) {
            show("Shizuku access is already granted")
            return
        }
        if (!ShizukuBridge.requestPermission()) {
            show("Could not request Shizuku permission")
        }
    }

    private fun grantWriteSettings() {
        startActivity(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:$packageName"),
            ),
        )
    }

    private fun openShizuku() {
        // Prefer the fork this phone runs, then upstream Shizuku.
        val managers = listOf(
            "com.hamondev.shevery",
            "moe.shizuku.privileged.api",
        )
        val intent = managers.firstNotNullOfOrNull {
            packageManager.getLaunchIntentForPackage(it)
        }
        if (intent == null) {
            Toast.makeText(this, "Shizuku is not installed", Toast.LENGTH_SHORT).show()
        } else {
            startActivity(intent)
        }
    }

    // ---- actions ---------------------------------------------------------

    private fun testCaffeine() {
        if (!DeviceActions.canWriteSettings(this)) {
            show("Allow “Modify system settings” first")
            return
        }
        val prefs = Prefs.get(this)
        val turnOn = !prefs.caffeineOn
        if (DeviceActions.setCaffeine(this, turnOn)) {
            show(if (turnOn) "Caffeine on — screen stays awake" else "Caffeine off — timeout restored")
        } else {
            show("Could not change the screen timeout")
        }
        refreshValues()
    }

    private fun testDoze() {
        if (!ShizukuBridge.granted()) {
            show("Grant Shizuku access first")
            return
        }
        show("Switching Doze…")
        Thread {
            val turningOn = !DeviceActions.dozeOn()
            val error = DeviceActions.setDoze(turningOn)
            runOnUiThread {
                if (error == null) {
                    dozeChecked = true
                    dozeValue.text = if (turningOn) "On" else "Off"
                    show(if (turningOn) "Doze on — phone stays awake" else "Doze off — phone sleeps normally")
                } else {
                    show("Doze failed: $error")
                }
            }
        }.start()
    }

    private fun testNetwork() {
        if (!ShizukuBridge.granted()) {
            show("Grant Shizuku access first")
            return
        }
        val prefs = Prefs.get(this)
        val next = NetMode.fromStored(prefs.netMode).nextIn(NetMode.cycle(prefs.netCycle))
        val target = NetTarget.fromSlots(prefs.netSlots)
        show("Switching ${target.description} to ${next.title}…")
        Thread {
            val error = NetworkControl.apply(next, target)
            runOnUiThread {
                if (error == null) {
                    prefs.netMode = next.ordinal
                    show("${target.label}: ${next.title}")
                    refreshValues()
                } else {
                    show("Network failed: $error")
                }
            }
        }.start()
    }

    private fun testRam() {
        if (!ShizukuBridge.granted()) {
            show("Grant Shizuku access first")
            return
        }
        Thread {
            val before = DeviceActions.freeRamBytes(this)
            val result = DeviceActions.killBackground()
            val after = DeviceActions.freeRamBytes(this)
            runOnUiThread {
                show(
                    if (result.ok) {
                        "Freed ${(after - before).coerceAtLeast(0) / 1_048_576} MB"
                    } else {
                        "Clear RAM failed: ${result.output}"
                    },
                )
                refreshValues()
            }
        }.start()
    }

    private fun testCache() {
        if (!ShizukuBridge.granted()) {
            show("Grant Shizuku access first")
            return
        }
        Thread {
            val result = DeviceActions.trimCaches()
            runOnUiThread {
                if (result.ok) {
                    cacheCleared = true
                    cacheValue.text = "Cleared"
                    show("App caches cleared")
                } else {
                    show("Failed: ${result.output}")
                }
            }
        }.start()
    }

    private fun color(id: Int): Int = getColor(id)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
