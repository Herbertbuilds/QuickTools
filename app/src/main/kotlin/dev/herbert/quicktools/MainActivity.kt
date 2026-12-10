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
import android.widget.ImageView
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
    private lateinit var scrollView: ScrollView
    private lateinit var tilesPage: LinearLayout
    private lateinit var permissionsPage: LinearLayout
    private lateinit var tilesNav: NavItem
    private lateinit var permissionsNav: NavItem

    private class NavItem(
        val view: LinearLayout,
        val icon: ImageView,
        val label: TextView,
    )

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
        // Outer column: fixed header, the scrolling tab pages, the shared
        // message line, and the bottom nav pill pinned below them all.
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(color(R.color.background))
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(
                    WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
                )
                // Pad all four sides (landscape cutouts need the horizontal
                // insets too): the top inset drops the header below the status
                // bar and the bottom inset lifts the pill above the gesture
                // bar. Insets keep travelling; nothing below pads for them.
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), 0)
        }
        header.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(color(R.color.on_surface))
            textSize = 30f
            // Headline emphasis from the platform face instead of a named family.
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        header.addView(TextView(this).apply {
            text = getString(R.string.tagline)
            setTextColor(color(R.color.on_surface_variant))
            textSize = 14f
            setPadding(0, dp(4), 0, dp(16))
        })
        root.addView(header)

        // Both pages are built eagerly (refreshValues writes into views on both)
        // and swapped by visibility from selectTab().
        tilesPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(actionsCard(), cardParams())
            addView(networkCard(), cardParams())
            addView(hintCard(), cardParams())
        }
        permissionsPage = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(permissionsCard(), cardParams())
            addView(aboutCard(), cardParams())
        }

        val pages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(16))
            addView(tilesPage)
            addView(permissionsPage)
        }

        scrollView = ScrollView(this).apply {
            isFillViewport = true
            addView(pages)
        }
        root.addView(
            scrollView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f,
            ),
        )

        // One message line shared by both tabs, so permission results are
        // visible from the Permissions tab and tile results from Tiles.
        messageView = TextView(this).apply {
            setTextColor(color(R.color.primary))
            textSize = 13f
            minHeight = dp(20)
            setPadding(dp(24), dp(4), dp(24), dp(4))
            // Announced by TalkBack when an action reports back.
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        root.addView(messageView)

        root.addView(navBar())

        selectTab(permissions = false)
        return root
    }

    // ---- pages -----------------------------------------------------------

    private fun aboutCard(): LinearLayout {
        val card = card()
        card.addView(sectionLabel(R.string.section_about))

        // App identity block: not a row, it does not go anywhere.
        val identity = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(4), dp(14), dp(10))
        }
        identity.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            setTextColor(color(R.color.on_surface))
            textSize = 16f
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        identity.addView(TextView(this).apply {
            text = getString(R.string.about_subtitle, appVersionName())
            setTextColor(color(R.color.on_surface_variant))
            textSize = 12.5f
            setPadding(0, dp(2), 0, 0)
        })
        card.addView(identity)

        card.addView(
            row(
                title = getString(R.string.about_github),
                subtitle = getString(R.string.about_github_subtitle),
                trailing = getString(R.string.state_chevron),
            ) { openUrl(GITHUB_URL) }.view,
        )
        card.addView(
            row(
                title = getString(R.string.about_email),
                subtitle = getString(R.string.about_email_subtitle),
                trailing = getString(R.string.state_chevron),
            ) { openEmail() }.view,
        )

        card.addView(caption(getString(R.string.about_note)))
        return card
    }

    private fun appVersionName(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull().orEmpty()

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (e: Exception) {
            show(getString(R.string.msg_no_app_for_link))
        }
    }

    private fun openEmail() {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(EMAIL_ADDRESS))
        try {
            startActivity(intent)
        } catch (e: Exception) {
            show(getString(R.string.msg_no_app_for_link))
        }
    }

    // ---- bottom nav pill -------------------------------------------------

    private fun navBar(): View {
        val pill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(32).toFloat()
                setColor(color(R.color.surface_container_high))
                setStroke(dp(1), color(R.color.outline))
            }
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }

        tilesNav = navItem(R.drawable.ic_nav_tiles, R.string.tab_tiles) {
            selectTab(permissions = false)
        }
        permissionsNav = navItem(R.drawable.ic_nav_permissions, R.string.tab_permissions) {
            selectTab(permissions = true)
        }
        // Fixed-width items (not weights) so the pill wraps its content and
        // sits as a small floating pill in the middle of the bar, instead of
        // stretching edge to edge.
        val itemParams = LinearLayout.LayoutParams(dp(104), ViewGroup.LayoutParams.WRAP_CONTENT)
        pill.addView(tilesNav.view, itemParams)
        pill.addView(permissionsNav.view, LinearLayout.LayoutParams(dp(104), ViewGroup.LayoutParams.WRAP_CONTENT))

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(4), dp(20), dp(12))
            addView(pill, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun navItem(iconRes: Int, labelRes: Int, onClick: () -> Unit): NavItem {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
        val icon = ImageView(this).apply {
            setImageResource(iconRes)
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
            contentDescription = null
        }
        val label = TextView(this).apply {
            text = getString(labelRes)
            textSize = 12f
            setTypeface(Typeface.DEFAULT_BOLD)
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        }
        container.addView(icon)
        container.addView(label)
        return NavItem(container, icon, label)
    }

    private fun selectTab(permissions: Boolean) {
        tilesPage.visibility = if (permissions) View.GONE else View.VISIBLE
        permissionsPage.visibility = if (permissions) View.VISIBLE else View.GONE
        if (::scrollView.isInitialized) scrollView.scrollTo(0, 0)
        styleNavItem(tilesNav, selected = !permissions)
        styleNavItem(permissionsNav, selected = permissions)
    }

    private fun styleNavItem(item: NavItem, selected: Boolean) {
        item.view.background = navItemRipple(selected)
        val tint = color(if (selected) R.color.primary else R.color.on_surface_variant)
        item.icon.setColorFilter(tint)
        item.label.setTextColor(tint)
        item.view.isSelected = selected
        // TalkBack announces the tab state, not just the label.
        item.view.stateDescription =
            getString(if (selected) R.string.state_selected else R.string.state_not_selected)
    }

    /** Selected tab fills with primary at 20% alpha, like a selected chip. */
    private fun navItemRipple(selected: Boolean): RippleDrawable {
        val radius = dp(26).toFloat()
        val primary = color(R.color.primary)
        val content = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(if (selected) (primary and 0x00FFFFFF) or 0x33000000 else 0x00000000)
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(0xFFFFFFFF.toInt())
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor()), content, mask)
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
            setTextColor(color(R.color.on_surface_variant))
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
            setTextColor(color(R.color.on_surface))
            textSize = 16f
            setTypeface(Typeface.DEFAULT_BOLD)
        })
        val subtitleView = TextView(this).apply {
            text = subtitle
            setTextColor(color(R.color.on_surface_variant))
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
            setTextColor(color(R.color.primary))
            textSize = 14f
            setTypeface(Typeface.DEFAULT_BOLD)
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
        // Outlined-card treatment: surface-container fill plus a 1 dp outline, so
        // cards stay defined against the background without elevation shadows.
        // The 20 dp corner matches the row ripple radius (20 - 6 dp padding = 14).
        background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(20).toFloat()
            setColor(color(R.color.surface_container_low))
            setStroke(dp(1), color(R.color.outline))
        }
        setPadding(dp(6), dp(4), dp(6), dp(6))
    }

    private fun cardParams() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT,
    ).apply { bottomMargin = dp(14) }

    private fun sectionLabel(resId: Int) = TextView(this).apply {
        text = getString(resId).uppercase(Locale.getDefault())
        setTextColor(color(R.color.on_surface_variant))
        textSize = 12f
        letterSpacing = 0.1f
        setTypeface(Typeface.DEFAULT_BOLD)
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
        // Theme highlight colour, not a hardcoded alpha, so feedback tracks the
        // platform theme the window is wearing.
        return RippleDrawable(ColorStateList.valueOf(rippleColor()), content, mask)
    }

    private fun caption(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(color(R.color.on_surface_variant))
        textSize = 12.5f
        setPadding(dp(14), dp(2), dp(14), dp(8))
    }

    private fun chip(text: String) = TextView(this).apply {
        this.text = text
        setTextColor(color(R.color.on_surface_variant))
        textSize = 13f
        setTypeface(Typeface.DEFAULT_BOLD)
        gravity = Gravity.CENTER
        // Vertical padding reaches the 48 dp touch target the guidelines ask for.
        setPadding(dp(4), dp(15), dp(4), dp(15))
        background = chipRipple(false)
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
        // Selected fill is primary at 20% alpha, derived from the role colour
        // instead of a second hardcoded copy of it. Unselected is surface + outline.
        val primary = color(R.color.primary)
        setColor(if (selected) (primary and 0x00FFFFFF) or 0x33000000 else color(R.color.surface_container_high))
        setStroke(dp(1), if (selected) primary else color(R.color.outline))
    }

    /** Bounded ripple inside the chip corners, tinted from the theme. */
    private fun chipRipple(selected: Boolean): RippleDrawable {
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(0xFFFFFFFF.toInt())
        }
        return RippleDrawable(
            ColorStateList.valueOf(rippleColor()),
            chipBackground(selected),
            mask,
        )
    }

    /**
     * Ripple tint derived from the primary role colour at 25% alpha. The theme's
     * colorControlHighlight resolves (near-)invisible under the platform dark
     * Material theme on device — presses on rows/chips showed no feedback at
     * all — so the ripple carries the app's accent instead, matching the
     * selected chip/nav-pill fill.
     */
    private fun rippleColor(): Int {
        val primary = color(R.color.primary)
        return (primary and 0x00FFFFFF) or 0x40000000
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
                    else -> R.color.error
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
        chip.background = chipRipple(selected)
        chip.setTextColor(color(if (selected) R.color.primary else R.color.on_surface_variant))
        chip.isSelected = selected
        // TalkBack announces the toggle/single-select state, not just the label.
        chip.stateDescription = getString(if (selected) R.string.state_selected else R.string.state_not_selected)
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
        const val GITHUB_URL = "https://github.com/Herbertbuilds"
        const val EMAIL_ADDRESS = "Herbertbuilds@gmail.com"
    }
}
