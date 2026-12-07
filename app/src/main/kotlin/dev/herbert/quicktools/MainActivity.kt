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
import android.text.Editable
import android.text.TextWatcher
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
import dev.herbert.quicktools.core.Prefs
import dev.herbert.quicktools.core.ShizukuBridge
import dev.herbert.quicktools.core.TileActions
import dev.herbert.quicktools.core.Tiles
import rikka.shizuku.Shizuku
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : Activity() {

    private lateinit var shizukuValue: TextView
    private lateinit var settingsValue: TextView
    private lateinit var caffeineValue: TextView
    private lateinit var networkValue: TextView
    private lateinit var networkSubtitle: TextView
    private lateinit var ramValue: TextView
    private lateinit var cacheValue: TextView
    private lateinit var messageView: TextView

    private val modeChips = mutableMapOf<NetMode, TextView>()
    private val targetChips = mutableMapOf<NetTarget, TextView>()

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
            if (requestCode == ShizukuBridge.PERMISSION_REQUEST_CODE) {
                runOnUiThread {
                    refreshValues()
                    show(
                        if (grantResult == PackageManager.PERMISSION_GRANTED) {
                            getString(R.string.msg_shizuku_granted)
                        } else {
                            getString(R.string.msg_shizuku_denied)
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
            text = getString(R.string.app_name)
            setTextColor(color(R.color.text))
            textSize = 30f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        })

        root.addView(TextView(this).apply {
            text = getString(R.string.tagline)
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
            // Announced by TalkBack when an action reports back.
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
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
        card.addView(sectionLabel(R.string.section_permissions))

        val shizuku = row(
            title = getString(R.string.shizuku_title),
            subtitle = getString(R.string.shizuku_subtitle),
            trailing = getString(R.string.state_checking),
            liveState = true,
        ) { grantShizuku() }
        shizukuValue = shizuku.value
        card.addView(shizuku.view)

        val settings = row(
            title = getString(R.string.settings_title),
            subtitle = getString(R.string.settings_subtitle),
            trailing = getString(R.string.state_checking),
            liveState = true,
        ) { grantWriteSettings() }
        settingsValue = settings.value
        card.addView(settings.view)

        card.addView(
            row(
                title = getString(R.string.open_shizuku_title),
                subtitle = getString(R.string.open_shizuku_subtitle),
                trailing = getString(R.string.state_chevron),
            ) { openShizuku() }.view,
        )

        return card
    }

    private fun actionsCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel(R.string.section_try))

        val caffeine = row(
            getString(R.string.action_caffeine_title),
            getString(R.string.action_caffeine_subtitle),
            getString(R.string.state_off),
            liveState = true,
        ) { testCaffeine() }
        caffeineValue = caffeine.value
        card.addView(caffeine.view)

        val network = row(
            getString(R.string.action_network_title),
            getString(R.string.action_network_subtitle),
            getString(R.string.state_working),
            liveState = true,
        ) { testNetwork() }
        networkValue = network.value
        networkSubtitle = network.subtitle
        card.addView(network.view)

        val ram = row(
            getString(R.string.action_ram_title),
            getString(R.string.action_ram_subtitle),
            getString(R.string.state_free_mb, 0),
            liveState = true,
        ) { testRam() }
        ramValue = ram.value
        card.addView(ram.view)

        val cache = row(
            getString(R.string.action_cache_title),
            getString(R.string.action_cache_subtitle),
            getString(R.string.state_tap_to_clear),
            liveState = true,
        ) { testCache() }
        cacheValue = cache.value
        card.addView(cache.view)

        return card
    }

    private fun networkCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel(R.string.section_network))
        card.addView(caption(getString(R.string.network_cycle_caption)))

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

        card.addView(caption(getString(R.string.network_target_caption)))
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
        card.addView(sectionLabel(R.string.section_tiles))
        card.addView(TextView(this).apply {
            text = getString(R.string.tiles_hint)
            setTextColor(color(R.color.muted))
            textSize = 14f
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(14), dp(2), dp(14), dp(12))
        })
        return card
    }

    private class RowView(val view: View, val value: TextView, val subtitle: TextView)

    private abstract class SimpleTextWatcher : TextWatcher {
        abstract fun after(s: CharSequence)

        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable) = after(s)
    }

    /** The whole row is one TalkBack stop that reads the title, then the live state. */
    private fun RowView.describe(title: String) {
        view.contentDescription = "$title. ${subtitle.text}. ${value.text}"
    }

    private fun row(
        title: String,
        subtitle: String,
        trailing: String,
        liveState: Boolean = false,
        onClick: () -> Unit,
    ): RowView {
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

        val rowView = RowView(container, value, subtitleView)
        // The whole row is one TalkBack stop that reads the row, then its state.
        if (liveState) {
            value.addTextChangedListener(object : SimpleTextWatcher() {
                override fun after(s: CharSequence) {
                    rowView.describe(title)
                }
            })
            subtitleView.addTextChangedListener(object : SimpleTextWatcher() {
                override fun after(s: CharSequence) {
                    rowView.describe(title)
                }
            })
        }
        rowView.describe(title)

        return rowView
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

    private fun sectionLabel(resId: Int) = TextView(this).apply {
        text = getString(resId).uppercase(Locale.getDefault())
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
        // Vertical padding reaches the 48 dp touch target the guidelines ask for.
        setPadding(dp(4), dp(15), dp(4), dp(15))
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
        shizukuValue.text = getString(
            when {
                granted -> R.string.state_granted
                running -> R.string.state_not_granted
                else -> R.string.state_not_running
            },
        )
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
        settingsValue.text =
            getString(if (canWrite) R.string.state_allowed else R.string.state_not_allowed)
        settingsValue.setTextColor(color(if (canWrite) R.color.ok else R.color.warn))

        val prefs = Prefs.get(this)
        caffeineValue.text = getString(if (prefs.caffeineOn) R.string.state_on else R.string.state_off)
        networkValue.text = NetMode.fromStored(prefs.netMode).short
        val target = NetTarget.fromSlots(prefs.netSlots)
        networkSubtitle.text = getString(
            R.string.state_network_detail,
            target.label,
            NetMode.cycle(prefs.netCycle).joinToString(" → ") { it.short },
        )
        ramValue.text =
            getString(R.string.state_free_mb, (DeviceActions.freeRamBytes(this) / MEGABYTE).toInt())
        refreshChips()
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
        chip.isSelected = selected
    }

    private fun toggleMode(mode: NetMode) {
        val prefs = Prefs.get(this)
        val current = prefs.netCycle
        val next = if (mode.ordinal in current) current - mode.ordinal else current + mode.ordinal
        if (next.isEmpty()) {
            show(getString(R.string.msg_keep_one_mode))
            return
        }
        prefs.netCycle = next
        refreshValues()
        Tiles.refreshAll(this)
        show(
            getString(
                if (mode.ordinal in next) R.string.msg_mode_added else R.string.msg_mode_removed,
                mode.title,
            ),
        )
    }

    private fun selectTarget(target: NetTarget) {
        val prefs = Prefs.get(this)
        if (prefs.netSlots == target.storedSlots) return
        prefs.netSlots = target.storedSlots
        refreshValues()
        Tiles.refreshAll(this)
        show(getString(R.string.msg_target_changed, target.description))
    }

    private fun show(message: String) {
        messageView.text = message
    }

    // ---- permissions -----------------------------------------------------

    private fun grantShizuku() {
        if (!ShizukuBridge.running()) {
            show(getString(R.string.msg_start_shizuku))
            return
        }
        if (ShizukuBridge.granted()) {
            show(getString(R.string.msg_shizuku_already_granted))
            return
        }
        if (!ShizukuBridge.requestPermission()) {
            show(getString(R.string.msg_shizuku_request_failed))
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
            Toast.makeText(this, R.string.msg_shizuku_not_installed, Toast.LENGTH_SHORT).show()
        } else {
            startActivity(intent)
        }
    }

    // ---- actions ---------------------------------------------------------

    private fun testCaffeine() {
        if (!DeviceActions.canWriteSettings(this)) {
            show(getString(R.string.msg_allow_settings))
            return
        }
        TileActions.toggleCaffeine(this) { result, on ->
            show(
                when (result) {
                    is TileActions.Result.Done -> getString(
                        if (on) R.string.msg_caffeine_on else R.string.msg_caffeine_off,
                    )
                    is TileActions.Result.Failed -> result.message
                },
            )
            refreshValues()
            Tiles.refreshAll(this)
        }
    }

    private fun testNetwork() {
        if (!ShizukuBridge.granted()) {
            show(getString(R.string.msg_grant_shizuku))
            return
        }
        val prefs = Prefs.get(this)
        val target = NetTarget.fromSlots(prefs.netSlots)
        val next = NetMode.fromStored(prefs.netMode)
            .nextIn(NetMode.cycle(prefs.netCycle))
        show(getString(R.string.msg_network_switching, target.description, next.title))
        TileActions.cycleNetwork(this) { result, applied ->
            when (result) {
                is TileActions.Result.Done -> {
                    show(getString(R.string.msg_network_applied, target.label, applied?.title.orEmpty()))
                    refreshValues()
                    Tiles.refreshAll(this)
                }
                is TileActions.Result.Failed -> show(
                    getString(R.string.msg_network_failed, result.message),
                )
            }
        }
    }

    private fun testRam() {
        if (!ShizukuBridge.granted()) {
            show(getString(R.string.msg_grant_shizuku))
            return
        }
        TileActions.freeRam(this) { result, freedMb ->
            show(
                when (result) {
                    is TileActions.Result.Done -> getString(R.string.msg_ram_freed, freedMb.toInt())
                    is TileActions.Result.Failed ->
                        getString(R.string.msg_ram_failed, result.message)
                },
            )
            refreshValues()
            Tiles.refreshAll(this)
        }
    }

    private fun testCache() {
        if (!ShizukuBridge.granted()) {
            show(getString(R.string.msg_grant_shizuku))
            return
        }
        TileActions.trimCaches(this) { result ->
            cacheValue.text = getString(
                if (result is TileActions.Result.Done) {
                    R.string.state_trimmed
                } else {
                    R.string.state_tap_to_clear
                },
            )
            show(
                when (result) {
                    is TileActions.Result.Done -> getString(R.string.msg_cache_cleared)
                    is TileActions.Result.Failed ->
                        getString(R.string.msg_cache_failed, result.message)
                },
            )
            Tiles.refreshAll(this)
        }
    }

    private fun color(id: Int): Int = getColor(id)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val MEGABYTE = 1_048_576L
    }
}
