package com.ahcoder.ios27dashboard

import android.app.Activity
import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max

private data class AppEntry(
    val label: String,
    val packageName: String,
    val activityName: String,
    val icon: Drawable
)

class MainActivity : Activity() {
    private val installedApps = mutableListOf<AppEntry>()
    private val pageSize = 8
    private var currentPage = 0
    private var motionEnabled = true

    private lateinit var appGrid: GridLayout
    private lateinit var pager: SwipePager
    private lateinit var pageLabel: TextView
    private lateinit var clockLabel: TextView
    private lateinit var dateLabel: TextView

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockTicker = object : Runnable {
        override fun run() {
            refreshClock()
            clockHandler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        motionEnabled = getSharedPreferences("dashboard_settings", MODE_PRIVATE)
            .getBoolean("motion_enabled", true)

        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        loadLaunchableApps()
        setContentView(buildScreen())
        showPage(0, 0)
        refreshClock()
    }

    override fun onResume() {
        super.onResume()
        if (::clockLabel.isInitialized) {
            clockHandler.removeCallbacks(clockTicker)
            clockHandler.post(clockTicker)
        }
    }

    override fun onPause() {
        clockHandler.removeCallbacks(clockTicker)
        super.onPause()
    }

    override fun onDestroy() {
        clockHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun buildScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(13, 20, 43),
                    Color.rgb(26, 37, 72),
                    Color.rgb(65, 52, 91)
                )
            )
            clipToPadding = false
            setPadding(dp(22), dp(10), dp(22), dp(8))
        }

        root.setOnApplyWindowInsetsListener { view, insets ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bars = insets.getInsets(WindowInsets.Type.systemBars())
                view.setPadding(
                    dp(22) + bars.left,
                    dp(10) + bars.top,
                    dp(22) + bars.right,
                    dp(8) + bars.bottom
                )
            } else {
                @Suppress("DEPRECATION")
                view.setPadding(
                    dp(22) + insets.systemWindowInsetLeft,
                    dp(10) + insets.systemWindowInsetTop,
                    dp(22) + insets.systemWindowInsetRight,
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

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        titleColumn.addView(
            label("Good ${timeOfDayGreeting()}", 25f, Color.WHITE, true)
        )
        titleColumn.addView(
            label("A little more calm in every tap.", 13f, 0xFFD0D7F2.toInt())
        )
        titleRow.addView(
            titleColumn,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val sparkle = label("✦", 25f, 0xFFE0E6FF.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(18, 0x30FFFFFF, 0x66FFFFFF)
            setPadding(dp(13), dp(9), dp(13), dp(9))
        }
        titleRow.addView(sparkle)
        content.addView(titleRow)
        content.addView(space(18))

        val hero = glassPanel(25, 0x28FFFFFF, 0x55FFFFFF).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(18), dp(18))
        }
        val heroText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        heroText.addView(label("YOUR SPACE", 10f, 0xFFC6D2FF.toInt(), true))
        clockLabel = label("9:41", 42f, Color.WHITE, true).apply {
            letterSpacing = -0.035f
        }
        heroText.addView(clockLabel)
        dateLabel = label("MONDAY, JANUARY 1", 11f, 0xFFE0E5FA.toInt(), true)
        heroText.addView(dateLabel)
        hero.addView(
            heroText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        val heroBadge = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = roundBackground(20, 0x22FFFFFF, 0x55FFFFFF)
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        heroBadge.addView(label("✧", 31f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        })
        heroBadge.addView(label("DASHBOARD", 8f, 0xFFE0E5FA.toInt(), true).apply {
            gravity = Gravity.CENTER
        })
        hero.addView(
            heroBadge,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        content.addView(
            hero,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(140)
            )
        )
        content.addView(space(17))

        val search = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = roundBackground(19, 0x25FFFFFF, 0x44FFFFFF)
            setPadding(dp(17), 0, dp(17), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { showAppDrawer() }
        }
        search.addView(label("⌕", 27f, 0xFFE7ECFF.toInt(), true))
        search.addView(
            label("Search your apps", 15f, 0xFFD2D9F2.toInt()).apply {
                setPadding(dp(11), dp(16), 0, dp(16))
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        search.addView(label("↗", 17f, 0xFFD2D9F2.toInt(), true))
        content.addView(
            search,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(54)
            )
        )
        content.addView(space(22))

        val sectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        sectionHeader.addView(
            label("Your apps", 19f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        sectionHeader.addView(
            label("SWIPE TO EXPLORE", 9f, 0xFFBFCBF0.toInt(), true)
        )
        content.addView(sectionHeader)
        content.addView(space(9))

        pager = SwipePager(this) { direction ->
            showPage(currentPage + direction, direction)
        }.apply {
            clipChildren = false
            clipToPadding = false
        }
        appGrid = GridLayout(this).apply {
            columnCount = 4
            rowCount = 2
            useDefaultMargins = false
            alignmentMode = GridLayout.ALIGN_BOUNDS
        }
        pager.addView(
            appGrid,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(204)
            )
        )
        content.addView(
            pager,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(204)
            )
        )

        pageLabel = label("PAGE 1 OF 1  ·  SWIPE TO SWITCH", 9f, 0xFFC3CFF2.toInt(), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(2), 0, dp(10))
            isClickable = true
            setOnClickListener {
                val pages = max(1, (installedApps.size + pageSize - 1) / pageSize)
                showPage((currentPage + 1) % pages, 1)
            }
        }
        content.addView(pageLabel)
        content.addView(space(4))

        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBackground(25, 0x35FFFFFF, 0x66FFFFFF)
            setPadding(dp(8), dp(10), dp(8), dp(10))
        }
        content.addView(
            dock,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(78)
            )
        )
        refreshDock(dock)

        val allApps = label("OPEN APP LIBRARY   ⟶", 10f, 0xFFE0E6FF.toInt(), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
            setPadding(0, dp(16), 0, dp(8))
            isClickable = true
            setOnClickListener { showAppDrawer() }
        }
        content.addView(allApps)

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val settingsButton = label("⚙  Settings", 13f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(17, 0x27FFFFFF, 0x55FFFFFF)
            setPadding(dp(15), dp(14), dp(15), dp(14))
            isClickable = true
            setOnClickListener { showSettings() }
        }
        footer.addView(
            settingsButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(52)
            )
        )

        val exitButton = label("Exit to XOS  ↗", 14f, 0xFF17203C.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(17, 0xFFF0F3FF.toInt(), 0xFFFFFFFF.toInt())
            setPadding(dp(18), dp(14), dp(18), dp(14))
            isClickable = true
            isFocusable = true
            contentDescription = "Exit dashboard and return to the previous Android home screen"
            setOnClickListener {
                finish()
            }
        }
        footer.addView(
            exitButton,
            LinearLayout.LayoutParams(
                0,
                dp(52),
                1f
            ).apply {
                marginStart = dp(10)
            }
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

    private fun loadLaunchableApps() {
        installedApps.clear()
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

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
                    installedApps.add(
                        AppEntry(
                            label = info.loadLabel(packageManager)?.toString()
                                ?.ifBlank { packageName } ?: packageName,
                            packageName = packageName,
                            activityName = activityInfo.name,
                            icon = info.loadIcon(packageManager)
                        )
                    )
                } catch (_: Exception) {
                    // Skip an app whose icon or label cannot be read.
                }
            }
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android did not provide the app list.", Toast.LENGTH_LONG).show()
        }

        installedApps.sortBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun showPage(requestedPage: Int, direction: Int) {
        val pageCount = max(1, (installedApps.size + pageSize - 1) / pageSize)
        currentPage = requestedPage.coerceIn(0, pageCount - 1)
        appGrid.removeAllViews()

        val start = currentPage * pageSize
        val pageApps = installedApps.drop(start).take(pageSize)

        if (pageApps.isEmpty()) {
            val empty = label(
                "No launchable apps were found.",
                14f,
                Color.WHITE
            ).apply {
                gravity = Gravity.CENTER
            }
            val params = GridLayout.LayoutParams().apply {
                rowSpec = GridLayout.spec(0, 2f)
                columnSpec = GridLayout.spec(0, 4f)
                width = 0
                height = dp(190)
            }
            appGrid.addView(empty, params)
        } else {
            pageApps.forEachIndexed { index, entry ->
                val cell = createAppCell(entry)
                val params = GridLayout.LayoutParams().apply {
                    rowSpec = GridLayout.spec(index / 4, 1f)
                    columnSpec = GridLayout.spec(index % 4, 1f)
                    width = 0
                    height = dp(100)
                    setMargins(dp(2), dp(2), dp(2), dp(2))
                }
                appGrid.addView(cell, params)
            }
        }

        pageLabel.text = "PAGE ${currentPage + 1} OF $pageCount  ·  SWIPE TO SWITCH"
        if (direction != 0 && motionEnabled) {
            appGrid.alpha = 0f
            appGrid.translationX = if (direction > 0) dp(24).toFloat() else -dp(24).toFloat()
            appGrid.animate()
                .alpha(1f)
                .translationX(0f)
                .setDuration(210L)
                .start()
        } else {
            appGrid.alpha = 1f
            appGrid.translationX = 0f
        }
    }

    private fun createAppCell(entry: AppEntry): View {
        val cell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(5), dp(2), dp(5))
            isClickable = true
            isFocusable = true
            contentDescription = "Open ${entry.label}"
            setOnClickListener { tapAndRun(this) { launchApp(entry) } }
        }
        val icon = ImageView(this).apply {
            setImageDrawable(entry.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = null
        }
        cell.addView(
            icon,
            LinearLayout.LayoutParams(dp(48), dp(48))
        )
        cell.addView(space(6))
        cell.addView(
            label(entry.label, 11f, 0xFFF4F6FF.toInt(), true).apply {
                gravity = Gravity.CENTER
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        return cell
    }

    private fun refreshDock(dock: LinearLayout) {
        dock.removeAllViews()
        val preferredWords = listOf("phone", "message", "camera", "setting")
        val chosen = mutableListOf<AppEntry>()

        preferredWords.forEach { word ->
            installedApps.firstOrNull {
                it.label.lowercase(Locale.getDefault()).contains(word) &&
                    chosen.none { selected -> selected.packageName == it.packageName }
            }?.let { chosen.add(it) }
        }
        installedApps.forEach { entry ->
            if (chosen.size < 4 && chosen.none { it.packageName == entry.packageName }) {
                chosen.add(entry)
            }
        }

        chosen.take(4).forEach { entry ->
            val holder = FrameLayout(this).apply {
                isClickable = true
                isFocusable = true
                contentDescription = "Open ${entry.label}"
                setOnClickListener { tapAndRun(this) { launchApp(entry) } }
            }
            val icon = ImageView(this).apply {
                setImageDrawable(entry.icon)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            holder.addView(
                icon,
                FrameLayout.LayoutParams(dp(42), dp(42), Gravity.CENTER)
            )
            dock.addView(
                holder,
                LinearLayout.LayoutParams(0, dp(52), 1f)
            )
        }
    }

    private fun showAppDrawer() {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(28, 0xF21A2341.toInt(), 0x66FFFFFF)
            setPadding(dp(20), dp(18), dp(20), dp(16))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(
            label("App Library", 21f, Color.WHITE, true),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val close = label("✕", 16f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(18, 0x2EFFFFFF, 0x55FFFFFF)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            isClickable = true
            setOnClickListener { dialog.dismiss() }
        }
        header.addView(close)
        panel.addView(header)
        panel.addView(space(14))

        val search = EditText(this).apply {
            hint = "Find an installed app"
            setHintTextColor(0xFFB6C1E1.toInt())
            setTextColor(Color.WHITE)
            textSize = 15f
            isSingleLine = true
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = roundBackground(16, 0x27FFFFFF, 0x44FFFFFF)
        }
        panel.addView(
            search,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            )
        )
        panel.addView(space(12))

        val listScroll = ScrollView(this).apply {
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        listScroll.addView(
            list,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        panel.addView(
            listScroll,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        fun populate(query: String) {
            list.removeAllViews()
            val filtered = installedApps.filter {
                it.label.contains(query, ignoreCase = true)
            }.take(100)

            if (filtered.isEmpty()) {
                list.addView(
                    label("No matching apps found.", 14f, 0xFFDDE4FA.toInt()).apply {
                        setPadding(dp(4), dp(18), dp(4), dp(18))
                    }
                )
            } else {
                filtered.forEach { entry ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(dp(8), dp(8), dp(8), dp(8))
                        isClickable = true
                        isFocusable = true
                        background = roundBackground(15, 0x16FFFFFF, 0x22FFFFFF)
                        setOnClickListener {
                            dialog.dismiss()
                            launchApp(entry)
                        }
                    }
                    val icon = ImageView(this).apply {
                        setImageDrawable(entry.icon)
                    }
                    row.addView(
                        icon,
                        LinearLayout.LayoutParams(dp(40), dp(40))
                    )
                    row.addView(
                        label(entry.label, 14f, Color.WHITE, true).apply {
                            setPadding(dp(13), 0, 0, 0)
                        },
                        LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            1f
                        )
                    )
                    row.addView(label("›", 22f, 0xFFBBC8F1.toInt()))
                    val rowParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dp(58)
                    ).apply {
                        bottomMargin = dp(5)
                    }
                    list.addView(row, rowParams)
                }
            }
        }

        populate("")
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populate(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        dialog.setContentView(panel)
        dialog.setOnShowListener {
            dialog.window?.let { window ->
                window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                window.setLayout(
                    WindowManager.LayoutParams.MATCH_PARENT,
                    (resources.displayMetrics.heightPixels * 0.78f).toInt()
                )
                window.setGravity(Gravity.BOTTOM)
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                val attributes = window.attributes
                attributes.dimAmount = 0.52f
                window.attributes = attributes
            }
        }
        dialog.show()
        dialog.window?.let { window ->
            window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            window.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                (resources.displayMetrics.heightPixels * 0.78f).toInt()
            )
            window.setGravity(Gravity.BOTTOM)
        }
    }

    private fun showSettings() {
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBackground(25, 0xF21A2341.toInt(), 0x66FFFFFF)
            setPadding(dp(22), dp(22), dp(22), dp(20))
        }
        panel.addView(label("Dashboard settings", 21f, Color.WHITE, true))
        panel.addView(space(8))
        panel.addView(
            label(
                "Tune the motion and keep the experience comfortable.",
                13f,
                0xFFD0D9F5.toInt()
            )
        )
        panel.addView(space(18))

        val motionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val motionText = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        motionText.addView(label("Smooth transitions", 15f, Color.WHITE, true))
        motionText.addView(label("Turn off movement effects when preferred.", 11f, 0xFFBFC9E8.toInt()))
        motionRow.addView(
            motionText,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        val motionSwitch = Switch(this).apply {
            isChecked = motionEnabled
            setOnCheckedChangeListener { _, checked ->
                motionEnabled = checked
                getSharedPreferences("dashboard_settings", MODE_PRIVATE)
                    .edit()
                    .putBoolean("motion_enabled", checked)
                    .apply()
            }
        }
        motionRow.addView(motionSwitch)
        panel.addView(motionRow)
        panel.addView(space(18))
        panel.addView(
            label(
                "Safety: this is a normal Android app, not your system launcher. " +
                    "It does not request internet, accessibility, overlay, contacts, SMS, " +
                    "or all-apps permissions. Android and XOS remain in control.",
                12f,
                0xFFD0D9F5.toInt()
            )
        )
        panel.addView(space(20))
        val close = label("Done", 14f, 0xFF17203C.toInt(), true).apply {
            gravity = Gravity.CENTER
            background = roundBackground(16, 0xFFF0F3FF.toInt(), 0xFFFFFFFF.toInt())
            setPadding(0, dp(13), 0, dp(13))
            isClickable = true
            setOnClickListener { dialog.dismiss() }
        }
        panel.addView(close)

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

    private fun launchApp(entry: AppEntry) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(entry.packageName, entry.activityName)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "That app is no longer available.", Toast.LENGTH_SHORT).show()
            loadLaunchableApps()
            showPage(currentPage, 0)
        } catch (_: SecurityException) {
            Toast.makeText(this, "Android blocked opening that app.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun tapAndRun(view: View, action: () -> Unit) {
        if (!motionEnabled) {
            action()
            return
        }
        view.animate()
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(75L)
            .withEndAction {
                view.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(105L)
                    .withEndAction(action)
                    .start()
            }
            .start()
    }

    private fun refreshClock() {
        if (!::clockLabel.isInitialized || !::dateLabel.isInitialized) return
        val now = Date()
        clockLabel.text = SimpleDateFormat("h:mm", Locale.getDefault()).format(now)
        dateLabel.text = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
            .format(now)
            .uppercase(Locale.getDefault())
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
            if (bold) {
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
            }
            includeFontPadding = false
        }
    }

    private fun glassPanel(
        radius: Int,
        fill: Int,
        stroke: Int
    ): LinearLayout {
        return LinearLayout(this).apply {
            background = roundBackground(radius, fill, stroke)
        }
    }

    private fun roundBackground(
        radiusDp: Int,
        fill: Int,
        stroke: Int
    ): GradientDrawable {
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

    private inner class SwipePager(
        context: Context,
        private val onSwipe: (Int) -> Unit
    ) : FrameLayout(context) {
        private var downX = 0f
        private var downY = 0f

        override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.x
                    downY = event.y
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    if (dx > dp(38) && dx > dy * 1.25f) {
                        return true
                    }
                }
            }
            return super.onInterceptTouchEvent(event)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_UP -> {
                    val delta = event.x - downX
                    if (abs(delta) > dp(38)) {
                        onSwipe(if (delta < 0) 1 else -1)
                    }
                    performClick()
                    return true
                }
                MotionEvent.ACTION_CANCEL -> return true
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            return true
        }
    }
}
