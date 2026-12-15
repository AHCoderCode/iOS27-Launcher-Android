package com.ahcoder.ios27dashboard

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

private data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable
)

class MainActivity : Activity() {
    private val installedApps = mutableListOf<AppEntry>()
    private val appExecutor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private var hapticsEnabled = true
    private var appsLoaded = false

    private lateinit var clockLabel: TextView
    private lateinit var dateLabel: TextView
    private lateinit var appCountLabel: TextView
    private lateinit var dockContainer: LinearLayout
    private lateinit var widgetContainer: LinearLayout

    private lateinit var calendarDayLabel: TextView
    private lateinit var calendarMonthLabel: TextView
    private lateinit var batteryValueLabel: TextView
    private lateinit var batteryStatusLabel: TextView

    private val clockTicker = object : Runnable {
        override fun run() {
            refreshClock()
            mainHandler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hapticsEnabled = getSharedPreferences("dashboard_settings", MODE_PRIVATE)
            .getBoolean("haptics_enabled", true)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        setContentView(buildScreen())
        refreshClock()
        loadLaunchableAppsAsync()
    }

    override fun onResume() {
        super.onResume()
        mainHandler.removeCallbacks(clockTicker)
        mainHandler.post(clockTicker)
        refreshClock()
    }

    override fun onPause() {
        mainHandler.removeCallbacks(clockTicker)
        super.onPause()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacksAndMessages(null)
        appExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun buildScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(10, 16, 31),
                    Color.rgb(19, 28, 49),
                    Color.rgb(27, 34, 58)
                )
            )
            setPadding(dp(18), dp(8), dp(18), dp(8))
        }

        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars())
                view.setPadding(
                    dp(18) + bars.left,
                    dp(8) + bars.top,
                    dp(18) + bars.right,
                    dp(8) + bars.bottom
                )
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    dp(18) + insets.systemWindowInsetLeft,
                    dp(8) + insets.systemWindowInsetTop,
                    dp(18) + insets.systemWindowInsetRight,
                    dp(8) + insets.systemWindowInsetBottom
                )
            }
            insets
        }

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(0, dp(8), 0, dp(14))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        heading.addView(label("Good " + timeOfDayGreeting(), 24f, Color.WHITE, true))
        heading.addView(
            label("Your day, at a glance.", 13f, 0xFFBFC9E0.toInt()).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )
        header.addView(
            heading,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val settingsButton = label("⚙", 22f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(17, 0xFF252F49.toInt(), 0xFF3A4866.toInt())
            setPadding(dp(14), dp(11), dp(14), dp(11))
            contentDescription = "Dashboard settings"
            setOnClickListener { showSettings() }
        }
        header.addView(settingsButton)
        content.addView(header)
        content.addView(space(18))

        val clockCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBackground(25, 0xFF253452.toInt(), 0xFF405578.toInt())
            setPadding(dp(22), dp(19), dp(22), dp(19))
            minimumHeight = dp(142)
        }
        clockCard.addView(label("LOCAL TIME", 10f, 0xFFAFC0E5.toInt(), true))
        clockLabel = label("9:41", 48f, Color.WHITE, true).apply {
            letterSpacing = -0.04f
            setPadding(0, dp(2), 0, dp(3))
        }
        clockCard.addView(clockLabel)
        dateLabel = label("MONDAY, 15 DECEMBER", 12f, 0xFFD6E0F6.toInt(), true)
        clockCard.addView(dateLabel)
        content.addView(
            clockCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(space(20))

        val widgetHeading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        widgetHeading.addView(
            label("Widgets", 19f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        widgetHeading.addView(
            label("CUSTOMIZE  ↗", 10f, 0xFFB9C9EA.toInt(), true).apply {
                setOnClickListener { showWidgetSettings() }
            }
        )
        content.addView(widgetHeading)
        content.addView(space(10))

        widgetContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        content.addView(widgetContainer)
        renderWidgets()
        content.addView(space(22))

        val appsHeading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        appsHeading.addView(
            label("Favourites", 19f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        appsHeading.addView(label("4 SHORTCUTS", 9f, 0xFFB9C9EA.toInt(), true))
        content.addView(appsHeading)
        content.addView(space(10))

        dockContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBackground(22, 0xFF1B2740.toInt(), 0xFF354563.toInt())
            setPadding(dp(7), dp(12), dp(7), dp(10))
            minimumHeight = dp(88)
        }
        content.addView(
            dockContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        renderDock()
        content.addView(space(18))

        val libraryCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBackground(22, 0xFF222F4A.toInt(), 0xFF394A69.toInt())
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { showAppLibrary() }
        }
        val libraryIcon = label("▦", 27f, 0xFFE4ECFF.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(15, 0xFF344568.toInt(), 0xFF51658B.toInt())
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        libraryCard.addView(libraryIcon)
        val libraryText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(13), 0, 0, 0)
        }
        libraryText.addView(label("All applications", 15f, Color.WHITE, true))
        appCountLabel = label("Loading installed apps…", 11f, 0xFFB9C6E1.toInt()).apply {
            setPadding(0, dp(4), 0, 0)
        }
        libraryText.addView(appCountLabel)
        libraryCard.addView(
            libraryText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        libraryCard.addView(label("›", 26f, 0xFFD7E2FA.toInt(), true))
        content.addView(
            libraryCard,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(76)
            )
        )
        content.addView(space(14))

        content.addView(
            label(
                "Apps open normally. Your Android home screen stays XOS.",
                11f,
                0xFF9EACC9.toInt()
            ).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(4), dp(8), dp(8))
            }
        )

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val exitButton = label("Exit to XOS  ↗", 14f, 0xFF121B30.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(17, 0xFFF0F4FF.toInt(), 0xFFFFFFFF.toInt())
            setPadding(dp(18), dp(14), dp(18), dp(14))
            contentDescription = "Close dashboard and return to XOS"
            setOnClickListener { finish() }
        }
        footer.addView(
            exitButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(52)
            )
        )
        root.addView(
            footer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(58)
            )
        )

        return root
    }

    private fun renderWidgets() {
        if (!::widgetContainer.isInitialized) return
        widgetContainer.removeAllViews()
        val preferences = getSharedPreferences("dashboard_settings", MODE_PRIVATE)
        val cards = mutableListOf<View>()

        if (preferences.getBoolean("widget_calendar", true)) {
            val card = widgetCard("CALENDAR")
            calendarDayLabel = label("15", 34f, Color.WHITE, true)
            calendarMonthLabel = label("MONDAY · DECEMBER", 10f, 0xFFBAC9E5.toInt(), true)
            card.addView(calendarDayLabel)
            card.addView(space(4))
            card.addView(calendarMonthLabel)
            cards.add(card)
        }

        if (preferences.getBoolean("widget_battery", true)) {
            val card = widgetCard("BATTERY")
            batteryValueLabel = label("—%", 34f, Color.WHITE, true)
            batteryStatusLabel = label("Checking battery", 10f, 0xFFBAC9E5.toInt(), true)
            card.addView(batteryValueLabel)
            card.addView(space(4))
            card.addView(batteryStatusLabel)
            cards.add(card)
        }

        if (preferences.getBoolean("widget_shortcuts", true)) {
            val card = widgetCard("DEVICE SETTINGS").apply {
                setOnClickListener { openAndroidSettings() }
                isClickable = true
                isFocusable = true
            }
            card.addView(label("Wi-Fi  ·  Bluetooth", 17f, Color.WHITE, true))
            card.addView(space(7))
            card.addView(label("Open Android controls  ↗", 10f, 0xFFBAC9E5.toInt()))
            cards.add(card)
        }

        if (cards.isEmpty()) {
            widgetContainer.addView(
                label("No widgets are enabled. Tap Customize to add some.", 12f, 0xFFB9C6E1.toInt()).apply {
                    setPadding(dp(4), dp(10), dp(4), dp(10))
                }
            )
            return
        }

        val grid = GridLayout(this).apply {
            columnCount = 2
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        cards.forEachIndexed { index, card ->
            val params = GridLayout.LayoutParams().apply {
                rowSpec = GridLayout.spec(index / 2)
                columnSpec = GridLayout.spec(index % 2, 1f)
                width = 0
                height = dp(142)
                setMargins(dp(3), dp(3), dp(3), dp(3))
            }
            grid.addView(card, params)
        }
        widgetContainer.addView(
            grid,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        refreshWidgetValues()
    }

    private fun widgetCard(title: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBackground(20, 0xFF202C46.toInt(), 0xFF354867.toInt())
            setPadding(dp(15), dp(14), dp(12), dp(12))
            addView(label(title, 9f, 0xFFAFC0E4.toInt(), true))
            addView(space(12))
        }
    }

    private fun refreshWidgetValues() {
        if (::calendarDayLabel.isInitialized && ::calendarMonthLabel.isInitialized) {
            val now = Date()
            calendarDayLabel.text = SimpleDateFormat("d", Locale.getDefault()).format(now)
            calendarMonthLabel.text = SimpleDateFormat("EEE · MMMM", Locale.getDefault())
                .format(now)
                .uppercase(Locale.getDefault())
        }

        if (::batteryValueLabel.isInitialized && ::batteryStatusLabel.isInitialized) {
            val manager = getSystemService(BATTERY_SERVICE) as BatteryManager
            val level = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            batteryValueLabel.text = if (level in 0..100) level.toString() + "%" else "—%"
            batteryStatusLabel.text = when {
                manager.isCharging -> "Charging"
                level in 0..100 -> "On battery"
                else -> "Status unavailable"
            }
        }
    }

    private fun renderDock() {
        if (!::dockContainer.isInitialized) return
        dockContainer.removeAllViews()

        if (!appsLoaded || installedApps.isEmpty()) {
            dockContainer.addView(
                label(
                    if (appsLoaded) "No launchable apps found" else "Loading favourites…",
                    12f,
                    0xFFB9C6E1.toInt()
                ).apply {
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(58)
                )
            )
            return
        }

        val preferredWords = listOf("phone", "message", "camera", "setting")
        val chosen = mutableListOf<AppEntry>()
        preferredWords.forEach { word ->
            installedApps.firstOrNull {
                it.label.contains(word, ignoreCase = true) &&
                    chosen.none { selected -> selected.packageName == it.packageName }
            }?.let { chosen.add(it) }
        }
        installedApps.forEach { entry ->
            if (chosen.size < 4 && chosen.none { it.packageName == entry.packageName }) {
                chosen.add(entry)
            }
        }

        chosen.take(4).forEach { entry ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(2), dp(2), dp(2))
                setOnClickListener { tapAndRun(this) { launchApp(entry) } }
            }
            val icon = ImageView(this).apply {
                setImageDrawable(entry.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = null
            }
            item.addView(icon, LinearLayout.LayoutParams(dp(39), dp(39)))
            item.addView(space(5))
            item.addView(
                label(entry.label, 9f, 0xFFE5EBF8.toInt(), true).apply {
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }
            )
            dockContainer.addView(
                item,
                LinearLayout.LayoutParams(0, dp(64), 1f)
            )
        }
    }

    private fun loadLaunchableAppsAsync() {
        if (!::appCountLabel.isInitialized) return
        appCountLabel.text = "Loading installed apps…"

        appExecutor.execute {
            val discovered = mutableListOf<AppEntry>()
            val launcherIntent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)

            try {
                @Suppress("DEPRECATION")
                val results = packageManager.queryIntentActivities(launcherIntent, 0)
                val seenPackages = mutableSetOf<String>()
                results.forEach { info ->
                    val activityInfo = info.activityInfo ?: return@forEach
                    val packageName = activityInfo.packageName
                    if (packageName == this.packageName || !seenPackages.add(packageName)) {
                        return@forEach
                    }
                    try {
                        discovered.add(
                            AppEntry(
                                label = info.loadLabel(packageManager)?.toString()
                                    ?.ifBlank { packageName } ?: packageName,
                                packageName = packageName,
                                activityName = activityInfo.name,
                                icon = info.loadIcon(packageManager)
                            )
                        )
                    } catch (_: Exception) {
                        // Ignore apps whose label or icon cannot be loaded.
                    }
                }
            } catch (_: SecurityException) {
                // The app library will show an empty state if Android blocks discovery.
            }

            discovered.sortBy { it.label.lowercase(Locale.getDefault()) }
            mainHandler.post {
                if (isFinishing || isDestroyed) return@post
                installedApps.clear()
                installedApps.addAll(discovered)
                appsLoaded = true
                appCountLabel.text = installedApps.size.toString() + " apps available"
                renderDock()
            }
        }
    }

    private fun showAppLibrary() {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(26, 0xFF151F35.toInt(), 0xFF3B4C6B.toInt())
            setPadding(dp(18), dp(20), dp(18), dp(14))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        titleColumn.addView(label("App Library", 23f, Color.WHITE, true))
        titleColumn.addView(
            label("A simple list. No pages or sideways swiping.", 11f, 0xFFB9C6E1.toInt()).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )
        header.addView(
            titleColumn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(
            label("✕", 16f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER
                background = roundBackground(15, 0xFF2A3855.toInt(), 0xFF485B7C.toInt())
                setPadding(dp(12), dp(9), dp(12), dp(9))
                setOnClickListener { dialog.dismiss() }
            }
        )
        panel.addView(header)
        panel.addView(space(16))

        val search = EditText(this).apply {
            hint = "Search installed apps"
            setHintTextColor(0xFF98A9CC.toInt())
            setTextColor(Color.WHITE)
            textSize = 14f
            isSingleLine = true
            setPadding(dp(15), dp(12), dp(15), dp(12))
            background = roundBackground(15, 0xFF26334D.toInt(), 0xFF405475.toInt())
        }
        panel.addView(
            search,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            )
        )
        panel.addView(space(10))

        val adapter = AppListAdapter()
        val list = ListView(this).apply {
            this.adapter = adapter
            divider = ColorDrawable(0x223E5276)
            dividerHeight = dp(1)
            selector = ColorDrawable(Color.TRANSPARENT)
            overScrollMode = View.OVER_SCROLL_NEVER
            isVerticalScrollBarEnabled = false
        }
        val emptyLabel = label("No matching apps.", 13f, 0xFFB9C6E1.toInt()).apply {
            gravity = Gravity.CENTER
            visibility = View.GONE
        }
        val listArea = FrameLayout(this)
        listArea.addView(
            list,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        listArea.addView(
            emptyLabel,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        list.emptyView = emptyLabel
        panel.addView(
            listArea,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        list.setOnItemClickListener { _, _, position, _ ->
            val entry = adapter.getItem(position) ?: return@setOnItemClickListener
            dialog.dismiss()
            tapAndRun(list) { launchApp(entry) }
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                adapter.filter(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        panel.addView(space(8))
        panel.addView(
            label("Select an app to open it normally in Android.", 10f, 0xFF9DADCA.toInt()).apply {
                gravity = Gravity.CENTER
            }
        )

        dialog.setContentView(panel)
        dialog.setCanceledOnTouchOutside(true)
        dialog.show()
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT
            )
            window.setGravity(Gravity.CENTER)
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val attributes = window.attributes
            attributes.dimAmount = 0.35f
            window.attributes = attributes
        }
    }

    private inner class AppListAdapter : BaseAdapter() {
        private var visibleApps: List<AppEntry> = installedApps.toList()

        fun filter(query: String) {
            visibleApps = if (query.isBlank()) {
                installedApps.toList()
            } else {
                installedApps.filter { it.label.contains(query.trim(), ignoreCase = true) }
            }
            notifyDataSetChanged()
        }

        override fun getCount(): Int = visibleApps.size
        override fun getItem(position: Int): AppEntry? = visibleApps.getOrNull(position)
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView as? LinearLayout ?: LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(9), dp(7), dp(9), dp(7))
                addView(
                    ImageView(this@MainActivity),
                    LinearLayout.LayoutParams(dp(39), dp(39))
                )
                addView(
                    TextView(this@MainActivity).apply {
                        textSize = 14f
                        setTextColor(Color.WHITE)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        includeFontPadding = false
                        setPadding(dp(13), 0, dp(8), 0)
                    },
                    LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                )
            }
            val entry = visibleApps[position]
            (row.getChildAt(0) as ImageView).setImageDrawable(entry.icon)
            (row.getChildAt(1) as TextView).text = entry.label
            return row
        }
    }

    private fun showSettings() {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(25, 0xFF151F35.toInt(), 0xFF3B4C6B.toInt())
            setPadding(dp(21), dp(21), dp(21), dp(19))
        }
        panel.addView(label("Settings", 22f, Color.WHITE, true))
        panel.addView(space(5))
        panel.addView(
            label("Personalize the dashboard without changing XOS.", 12f, 0xFFB9C6E1.toInt())
        )
        panel.addView(space(18))
        panel.addView(
            preferenceButton(
                "Widget settings",
                "Choose which cards appear on your dashboard"
            ) { showWidgetSettings() }
        )
        panel.addView(space(10))

        val hapticRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val hapticText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        hapticText.addView(label("Haptic feedback", 14f, Color.WHITE, true))
        hapticText.addView(
            label("A small vibration when you tap a shortcut.", 10f, 0xFFB0BEDA.toInt()).apply {
                setPadding(0, dp(4), 0, 0)
            }
        )
        hapticRow.addView(
            hapticText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        hapticRow.addView(
            Switch(this).apply {
                isChecked = hapticsEnabled
                setOnCheckedChangeListener { _, checked ->
                    hapticsEnabled = checked
                    getSharedPreferences("dashboard_settings", MODE_PRIVATE)
                        .edit()
                        .putBoolean("haptics_enabled", checked)
                        .apply()
                }
            }
        )
        panel.addView(hapticRow)
        panel.addView(space(18))
        panel.addView(
            label(
                "This remains a normal Android app, not your default Home app. " +
                    "It does not add internet, overlay, accessibility, contacts, or SMS permissions.",
                11f,
                0xFFB9C6E1.toInt()
            )
        )
        panel.addView(space(18))
        panel.addView(actionButton("Done") { dialog.dismiss() })

        dialog.setContentView(panel)
        dialog.show()
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setLayout(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            window.setGravity(Gravity.CENTER)
        }
    }

    private fun showWidgetSettings() {
        val dialog = Dialog(this)
        val preferences = getSharedPreferences("dashboard_settings", MODE_PRIVATE)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(25, 0xFF151F35.toInt(), 0xFF3B4C6B.toInt())
            setPadding(dp(21), dp(21), dp(21), dp(19))
        }
        panel.addView(label("Widget settings", 21f, Color.WHITE, true))
        panel.addView(space(6))
        panel.addView(
            label("Turn individual dashboard widgets on or off.", 12f, 0xFFB9C6E1.toInt())
        )
        panel.addView(space(16))

        fun addWidgetToggle(title: String, description: String, key: String) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val textColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            textColumn.addView(label(title, 14f, Color.WHITE, true))
            textColumn.addView(
                label(description, 10f, 0xFFB0BEDA.toInt()).apply {
                    setPadding(0, dp(4), 0, 0)
                }
            )
            row.addView(
                textColumn,
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            )
            row.addView(
                CheckBox(this).apply {
                    isChecked = preferences.getBoolean(key, true)
                    setOnCheckedChangeListener { _, checked ->
                        preferences.edit().putBoolean(key, checked).apply()
                        renderWidgets()
                    }
                }
            )
            panel.addView(row)
            panel.addView(space(13))
        }

        addWidgetToggle("Calendar", "Shows today's date and month.", "widget_calendar")
        addWidgetToggle("Battery", "Shows your device battery level.", "widget_battery")
        addWidgetToggle("Device settings", "A shortcut to Android settings.", "widget_shortcuts")
        panel.addView(space(4))
        panel.addView(actionButton("Done") { dialog.dismiss() })

        dialog.setContentView(panel)
        dialog.show()
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setLayout(
                (resources.displayMetrics.widthPixels * 0.90f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT
            )
            window.setGravity(Gravity.CENTER)
        }
    }

    private fun preferenceButton(
        title: String,
        description: String,
        action: () -> Unit
    ): View {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(16, 0xFF26334D.toInt(), 0xFF405475.toInt())
            setPadding(dp(14), dp(13), dp(14), dp(13))
            addView(label(title, 14f, Color.WHITE, true))
            addView(
                label(description, 10f, 0xFFB0BEDA.toInt()).apply {
                    setPadding(0, dp(4), 0, 0)
                }
            )
            setOnClickListener { action() }
        }
    }

    private fun actionButton(title: String, action: () -> Unit): View {
        return label(title, 14f, 0xFF121B30.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(15, 0xFFF0F4FF.toInt(), Color.WHITE)
            setPadding(dp(12), dp(13), dp(12), dp(13))
            setOnClickListener { action() }
        }
    }

    private fun openAndroidSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Android settings could not be opened.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchApp(entry: AppEntry) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(entry.packageName, entry.activityName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "That app is no longer available. Refresh the dashboard.", Toast.LENGTH_SHORT).show()
            loadLaunchableAppsAsync()
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android blocked opening that app.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun tapAndRun(view: View, action: () -> Unit) {
        if (hapticsEnabled) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        action()
    }

    private fun refreshClock() {
        if (!::clockLabel.isInitialized || !::dateLabel.isInitialized) return
        val now = Date()
        clockLabel.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
        dateLabel.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
            .format(now)
            .uppercase(Locale.getDefault())
        refreshWidgetValues()
    }

    private fun timeOfDayGreeting(): String {
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        return when {
            hour < 12 -> "morning"
            hour < 17 -> "afternoon"
            else -> "evening"
        }
    }

    private fun label(
        value: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = sizeSp
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun roundBackground(radiusDp: Int, fill: Int, stroke: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fill)
            setStroke(dp(1), stroke)
        }
    }

    private fun space(heightDp: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(heightDp)
            )
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()
}
