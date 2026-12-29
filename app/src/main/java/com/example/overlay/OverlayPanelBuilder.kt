package com.example.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.data.BubbleStyle
import com.example.data.FloatingWindowSession
import com.example.data.InstalledAppsRepository
import com.example.data.LaunchMode
import com.example.data.MFloatingConfig
import com.example.data.PanelStyle
import com.example.data.RuntimeState
import com.example.data.WindowSizePreset
import com.example.recording.ScreenRecordService
import com.example.system.ShizukuFreeformEngine
import com.example.system.ShizukuStatus

object OverlayPanelBuilder {

    const val TAG_STATUS_BADGE = "m_floating_status_badge"

    private fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()

    fun buildBubbleView(
        context: Context,
        config: MFloatingConfig,
        isRecording: Boolean
    ): FrameLayout {
        val sizePx = dp(context, config.bubbleSizeDp.coerceIn(32, 64))
        val container = FrameLayout(context).apply {
            alpha = config.bubbleOpacity.coerceIn(0.30f, 1f)
            contentDescription = "زر M FLOATING العائم"
        }

        val bg = GradientDrawable()
        val (strokeColor, fillColor, textColor) = when (config.bubbleStyle) {
            BubbleStyle.CIRCLE_GOLD -> Triple(0xFFD4AF37.toInt(), 0xE60B0E11.toInt(), 0xFFF2D479.toInt())
            BubbleStyle.PILL_COMPACT -> Triple(0xFFD4AF37.toInt(), 0xE811161C.toInt(), 0xFFF4F1EA.toInt())
            BubbleStyle.DIAMOND_LUX -> Triple(0xFFF2D479.toInt(), 0xEB090C0F.toInt(), 0xFFD4AF37.toInt())
            BubbleStyle.EMERALD_GLASS -> Triple(0xFF10B981.toInt(), 0xCC0B2920.toInt(), 0xFF34D399.toInt())
        }

        bg.setColor(fillColor)
        bg.setStroke(dp(context, 2), strokeColor)
        bg.cornerRadius = when (config.bubbleStyle) {
            BubbleStyle.CIRCLE_GOLD -> sizePx / 2f
            BubbleStyle.PILL_COMPACT -> dp(context, 12).toFloat()
            BubbleStyle.DIAMOND_LUX -> dp(context, 10).toFloat()
            BubbleStyle.EMERALD_GLASS -> sizePx / 2f
        }

        val badge = FrameLayout(context).apply {
            background = bg
            elevation = dp(context, 6).toFloat()
        }

        if (config.bubbleStyle == BubbleStyle.DIAMOND_LUX) {
            badge.rotation = 45f
        }

        val label = TextView(context).apply {
            text = if (config.bubbleStyle == BubbleStyle.PILL_COMPACT) "M•" else "♛"
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (config.bubbleSizeDp <= 36) 13f else 15f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            if (config.bubbleStyle == BubbleStyle.DIAMOND_LUX) {
                rotation = -45f
            }
        }
        badge.addView(
            label,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val badgeParams = if (config.bubbleStyle == BubbleStyle.PILL_COMPACT) {
            FrameLayout.LayoutParams(sizePx + dp(context, 10), (sizePx * 0.78f).toInt())
        } else if (config.bubbleStyle == BubbleStyle.DIAMOND_LUX) {
            val inner = (sizePx * 0.78f).toInt()
            FrameLayout.LayoutParams(inner, inner, Gravity.CENTER)
        } else {
            FrameLayout.LayoutParams(sizePx, sizePx)
        }
        container.addView(badge, badgeParams)

        val dotSize = dp(context, 8)
        val dot = View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(if (isRecording) 0xFFEF4444.toInt() else 0xFF10B981.toInt())
                setStroke(dp(context, 1), 0xFF090C0F.toInt())
            }
        }
        container.addView(
            dot,
            FrameLayout.LayoutParams(dotSize, dotSize, Gravity.TOP or Gravity.END).apply {
                topMargin = dp(context, 1)
                marginEnd = dp(context, 1)
            }
        )

        return container
    }

    data class PanelCallbacks(
        val onLaunchApp: (
            packageName: String,
            label: String,
            preset: WindowSizePreset,
            mode: LaunchMode,
            forceFullscreen: Boolean
        ) -> Unit,
        val onSelectPreset: (WindowSizePreset) -> Unit,
        val onToggleRecording: () -> Unit,
        val onLockScreen: () -> Unit,
        val onMinimizePanel: () -> Unit,
        val onMinimizeAllSessions: () -> Unit,
        val onCloseAllSessions: () -> Unit,
        val onRemoveSession: (String) -> Unit,
        val onToggleMinimizeSession: (String) -> Unit,
        val onReturnToMain: () -> Unit,
        val onShizukuAction: () -> Unit,
        val onOpenDeveloperOptions: () -> Unit,
        val onOpenHyperOsFloatingSettings: () -> Unit,
        val onDismissBlockedWarning: () -> Unit,
        val onDragPanel: (dx: Float, dy: Float) -> Unit,
        val onResizePanel: (dw: Float, dh: Float) -> Unit
    )

    fun buildPanelView(
        context: Context,
        config: MFloatingConfig,
        runtime: RuntimeState,
        appsRepo: InstalledAppsRepository,
        panelWidthPx: Int,
        panelHeightPx: Int,
        callbacks: PanelCallbacks
    ): LinearLayout {
        // When an app launch was intercepted to protect Minecraft from being replaced full-screen,
        // show the crisp Arabic Freeform Guidance & Action Card directly over the game!
        val blocked = runtime.pendingBlockedApp
        if (blocked != null) {
            return buildBlockedWarningCard(
                context = context,
                pkg = blocked.first,
                label = blocked.second,
                preset = config.defaultWindowPreset,
                callbacks = callbacks
            )
        }

        if (config.panelStyle == PanelStyle.SIDEBAR_DOCK) {
            return buildSidebarDockView(
                context = context,
                config = config,
                runtime = runtime,
                appsRepo = appsRepo,
                callbacks = callbacks
            )
        }

        return buildFullControlPanelView(
            context = context,
            config = config,
            runtime = runtime,
            appsRepo = appsRepo,
            panelWidthPx = panelWidthPx,
            panelHeightPx = panelHeightPx,
            callbacks = callbacks
        )
    }

    /**
     * Sleek vertical gold & obsidian edge dock matching the user's attached reference screenshot.
     */
    private fun buildSidebarDockView(
        context: Context,
        config: MFloatingConfig,
        runtime: RuntimeState,
        appsRepo: InstalledAppsRepository,
        callbacks: PanelCallbacks
    ): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(0xEB0B0E11.toInt())
                setStroke(dp(context, 2), 0xFFD4AF37.toInt())
                cornerRadius = dp(context, 22).toFloat()
            }
            elevation = dp(context, 12).toFloat()
            setPadding(dp(context, 6), dp(context, 8), dp(context, 6), dp(context, 8))
        }

        // Golden Crown Header (draggable!)
        val crown = TextView(context).apply {
            text = "♛"
            gravity = Gravity.CENTER
            setTextColor(0xFFF2D479.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            setPadding(dp(context, 4), dp(context, 2), dp(context, 4), dp(context, 4))
            contentDescription = "اسحب الشريط الجانبي"
        }
        var lastX = 0f
        var lastY = 0f
        crown.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    lastX = event.rawX
                    lastY = event.rawY
                    callbacks.onDragPanel(dx, dy)
                    true
                }
                else -> false
            }
        }
        root.addView(crown)

        // Status dot / compact recording timer badge
        val statusBadge = TextView(context).apply {
            tag = TAG_STATUS_BADGE
            text = if (runtime.isRecording) {
                ScreenRecordService.formatDuration(runtime.recordingDurationSeconds)
            } else {
                "●"
            }
            gravity = Gravity.CENTER
            setTextColor(if (runtime.isRecording) 0xFFEF4444.toInt() else 0xFF10B981.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            setPadding(0, 0, 0, dp(context, 4))
        }
        root.addView(statusBadge)

        // Vertical scrollable stack of ORIGINAL app icons (List 2: Panel Apps)
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                0,
                1f
            )
        }
        val iconStack = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        if (config.panelApps.isEmpty()) {
            val hint = TextView(context).apply {
                text = "+"
                gravity = Gravity.CENTER
                setTextColor(0xFFD4AF37.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
                background = GradientDrawable().apply {
                    setColor(0xFF171E26.toInt())
                    setStroke(dp(context, 1), 0x66D4AF37)
                    cornerRadius = dp(context, 12).toFloat()
                }
                setOnClickListener { callbacks.onReturnToMain() }
            }
            iconStack.addView(hint, LinearLayout.LayoutParams(dp(context, 42), dp(context, 42)))
        } else {
            config.panelApps.forEach { pkg ->
                val info = appsRepo.getAppInfoQuick(pkg) ?: return@forEach
                val btnFrame = FrameLayout(context).apply {
                    background = GradientDrawable().apply {
                        setColor(0x44171E26)
                        setStroke(dp(context, 1), 0x44D4AF37)
                        cornerRadius = dp(context, 12).toFloat()
                    }
                    setPadding(dp(context, 4), dp(context, 4), dp(context, 4), dp(context, 4))
                    contentDescription = info.label
                    setOnClickListener {
                        callbacks.onLaunchApp(
                            info.packageName,
                            info.label,
                            config.defaultWindowPreset,
                            LaunchMode.FREEFORM_FLOATING,
                            false
                        )
                    }
                }
                val iconView = ImageView(context).apply {
                    setImageDrawable(info.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                btnFrame.addView(
                    iconView,
                    FrameLayout.LayoutParams(dp(context, 36), dp(context, 36), Gravity.CENTER)
                )
                iconStack.addView(
                    btnFrame,
                    LinearLayout.LayoutParams(dp(context, 44), dp(context, 44)).apply {
                        bottomMargin = dp(context, 6)
                    }
                )
            }
        }
        scroll.addView(iconStack)
        root.addView(scroll)

        // Gold divider
        root.addView(
            View(context).apply { setBackgroundColor(0x66D4AF37) },
            LinearLayout.LayoutParams(dp(context, 36), dp(context, 1)).apply {
                topMargin = dp(context, 6)
                bottomMargin = dp(context, 6)
            }
        )

        // Quick action icons matching the screenshot sidebar controls
        val recIcon = makeDockAction(
            context,
            if (runtime.isRecording) "■" else "●",
            if (runtime.isRecording) 0xFFEF4444.toInt() else 0xFF10B981.toInt(),
            if (runtime.isRecording) "إيقاف التسجيل" else "تسجيل الشاشة"
        ) { callbacks.onToggleRecording() }
        root.addView(recIcon)

        val lockIcon = makeDockAction(
            context,
            "⚿",
            0xFFF2D479.toInt(),
            "قفل الشاشة"
        ) { callbacks.onLockScreen() }
        root.addView(lockIcon)

        val homeIcon = makeDockAction(
            context,
            "⊞",
            0xFFF4F1EA.toInt(),
            "فتح التطبيق الرئيسي"
        ) { callbacks.onReturnToMain() }
        root.addView(homeIcon)

        val minIcon = makeDockAction(
            context,
            "—",
            0xFF94A3B8.toInt(),
            "تصغير الشريط"
        ) { callbacks.onMinimizePanel() }
        root.addView(minIcon)

        return root
    }

    private fun makeDockAction(
        context: Context,
        glyph: String,
        fg: Int,
        desc: String,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = glyph
        gravity = Gravity.CENTER
        setTextColor(fg)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
        typeface = Typeface.DEFAULT_BOLD
        contentDescription = desc
        background = GradientDrawable().apply {
            setColor(0xFF171E26.toInt())
            cornerRadius = dp(context, 10).toFloat()
        }
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(context, 40), dp(context, 34)).apply {
            bottomMargin = dp(context, 4)
        }
    }

    /**
     * Shown cleanly over Minecraft when Freeform isn't enabled on HyperOS 3 / Android 16,
     * instead of silently replacing the game with full-screen TikTok / Chrome!
     */
    private fun buildBlockedWarningCard(
        context: Context,
        pkg: String,
        label: String,
        preset: WindowSizePreset,
        callbacks: PanelCallbacks
    ): LinearLayout {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                setColor(0xF50B0E11.toInt())
                setStroke(dp(context, 2), 0xFFF59E0B.toInt())
                cornerRadius = dp(context, 18).toFloat()
            }
            elevation = dp(context, 14).toFloat()
            setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12))
        }

        val shizukuStatus = ShizukuFreeformEngine.refreshStatus(context)
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(context).apply {
            text = "حماية ماين كرافت: «$label» يحتاج تفعيل النوافذ الحرة"
            setTextColor(0xFFF2D479.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(title)
        header.addView(makeHeaderActionButton(context, "×", 0xFF1A222C.toInt(), 0xFFEF4444.toInt()) {
            callbacks.onDismissBlockedWarning()
        })
        root.addView(header)

        val message = TextView(context).apply {
            text = when (shizukuStatus) {
                ShizukuStatus.READY ->
                    "Shizuku شغّال وجاهز، لكن النظام رفض فتح «$label» كنافذة حرة. جرّب تفعيل إعدادات النوافذ الحرة بالزر الذهبي ثم أعد المحاولة:"
                ShizukuStatus.PERMISSION_REQUIRED ->
                    "تم منع فتح «$label» كاملًا حتى لا تخرج من اللعبة. امنح إذن Shizuku ليفتح في نافذة صغيرة فوق Minecraft مباشرة!"
                else ->
                    "جهازك Redmi 13 (HyperOS 3) يمنع التطبيقات العادية من فتح «$label» كنافذة عائمة وحده. شغّل Shizuku (بدون كمبيوتر أو روت) ليفتح فوق Minecraft دون خروج أو إعادة تسجيل دخول:"
            }
            setTextColor(0xFFF4F1EA.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(0, dp(context, 6), 0, dp(context, 9))
        }
        root.addView(message)

        val primaryLabel = when (shizukuStatus) {
            ShizukuStatus.NOT_INSTALLED -> "1. تثبيت Shizuku (الحل الحقيقي بدون كمبيوتر)"
            ShizukuStatus.NOT_RUNNING -> "1. فتح وتشغيل Shizuku فوق الألعاب"
            ShizukuStatus.PERMISSION_REQUIRED -> "1. منح إذن Shizuku الآن (ثانية واحدة)"
            ShizukuStatus.READY -> "1. تفعيل إعدادات Freeform عبر Shizuku"
        }
        root.addView(makeWarningActionButton(context, primaryLabel, 0xFFD4AF37.toInt(), 0xFF090C0F.toInt()) {
            callbacks.onDismissBlockedWarning()
            callbacks.onShizukuAction()
        })
        root.addView(makeWarningActionButton(context, "2. فتح إعدادات نوافذ HyperOS / Game Turbo", 0xFF10B981.toInt(), 0xFF090C0F.toInt()) {
            callbacks.onDismissBlockedWarning()
            callbacks.onOpenHyperOsFloatingSettings()
        })
        root.addView(makeWarningActionButton(context, "3. تجربة تقسيم الشاشة بجانب اللعبة", 0xFF1E2732.toInt(), 0xFF34D399.toInt()) {
            callbacks.onDismissBlockedWarning()
            callbacks.onLaunchApp(pkg, label, preset, LaunchMode.SPLIT_ADJACENT, true)
        })
        root.addView(makeWarningActionButton(context, "4. فتح «$label» كاملًا (سيخرج من اللعبة)", 0xFF171E26.toInt(), 0xFFCBD5E1.toInt()) {
            callbacks.onDismissBlockedWarning()
            callbacks.onLaunchApp(pkg, label, preset, LaunchMode.STANDARD_FULLSCREEN, true)
        })

        return root
    }

    private fun makeWarningActionButton(
        context: Context,
        text: String,
        bgColor: Int,
        textColor: Int,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        this.text = text
        gravity = Gravity.CENTER
        setTextColor(textColor)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            setColor(bgColor)
            cornerRadius = dp(context, 10).toFloat()
        }
        setPadding(dp(context, 10), dp(context, 9), dp(context, 10), dp(context, 9))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(context, 6)
        }
    }

    private fun buildFullControlPanelView(
        context: Context,
        config: MFloatingConfig,
        runtime: RuntimeState,
        appsRepo: InstalledAppsRepository,
        panelWidthPx: Int,
        panelHeightPx: Int,
        callbacks: PanelCallbacks
    ): LinearLayout {
        val (bgColor, strokeColor, accentColor, chipBg) = when (config.panelStyle) {
            PanelStyle.OBSIDIAN_GOLD, PanelStyle.SIDEBAR_DOCK -> listOf(
                0xF20D1116.toInt(),
                0xFFD4AF37.toInt(),
                0xFFF2D479.toInt(),
                0xFF1A222C.toInt()
            )
            PanelStyle.EMERALD_DARK -> listOf(
                0xF2071813.toInt(),
                0xFF10B981.toInt(),
                0xFF34D399.toInt(),
                0xFF0D2D23.toInt()
            )
            PanelStyle.COMPACT_BAR -> listOf(
                0xEB090C0F.toInt(),
                0xFF2E3A48.toInt(),
                0xFFD4AF37.toInt(),
                0xFF171E26.toInt()
            )
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable().apply {
                setColor(bgColor)
                setStroke(dp(context, 1), strokeColor)
                cornerRadius = dp(context, 18).toFloat()
            }
            elevation = dp(context, 12).toFloat()
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
            layoutParams = LinearLayout.LayoutParams(panelWidthPx, panelHeightPx)
        }

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 4), dp(context, 2), dp(context, 4), dp(context, 6))
        }

        val title = TextView(context).apply {
            text = "♛ M FLOATING"
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        header.addView(title)

        val statusBadge = TextView(context).apply {
            tag = TAG_STATUS_BADGE
            text = if (runtime.isRecording) {
                "● ${ScreenRecordService.formatDuration(runtime.recordingDurationSeconds)}"
            } else {
                "اسحب للتحريك"
            }
            setTextColor(if (runtime.isRecording) 0xFFEF4444.toInt() else 0xFF94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2))
        }
        header.addView(statusBadge)

        header.addView(makeHeaderActionButton(context, "—", chipBg, accentColor) {
            callbacks.onMinimizePanel()
        })

        var lastRawX = 0f
        var lastRawY = 0f
        header.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastRawX
                    val dy = event.rawY - lastRawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    callbacks.onDragPanel(dx, dy)
                    true
                }
                else -> false
            }
        }
        root.addView(header)

        val presetsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(context, 6))
        }
        val compactPresets = listOf(
            WindowSizePreset.FLOATING_CARD to "عائمة",
            WindowSizePreset.QUARTER to "ربع",
            WindowSizePreset.HALF to "نصف",
            WindowSizePreset.THREE_QUARTERS to "¾",
            WindowSizePreset.FULL to "كامل",
            WindowSizePreset.MANUAL to "يدوي"
        )
        compactPresets.forEach { (preset, shortLabel) ->
            val selected = config.defaultWindowPreset == preset
            val chip = TextView(context).apply {
                text = shortLabel
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) 0xFF090C0F.toInt() else 0xFFF4F1EA.toInt())
                background = GradientDrawable().apply {
                    setColor(if (selected) accentColor else chipBg)
                    cornerRadius = dp(context, 8).toFloat()
                }
                setPadding(dp(context, 4), dp(context, 5), dp(context, 4), dp(context, 5))
                setOnClickListener { callbacks.onSelectPreset(preset) }
            }
            presetsRow.addView(
                chip,
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(context, 2)
                }
            )
        }
        root.addView(presetsRow)

        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            isVerticalScrollBarEnabled = false
        }
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        if (config.panelApps.isEmpty()) {
            val empty = TextView(context).apply {
                text = "لا توجد تطبيقات في قائمة اللوحة بعد.\nافتح التطبيق واختر تطبيقات اللوحة."
                setTextColor(0xFF94A3B8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                gravity = Gravity.CENTER
                setPadding(dp(context, 8), dp(context, 16), dp(context, 8), dp(context, 16))
            }
            body.addView(empty)
        } else {
            val cols = if (config.panelStyle == PanelStyle.COMPACT_BAR) 4 else 3
            val grid = GridLayout(context).apply {
                columnCount = cols
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            }
            config.panelApps.forEach { pkg ->
                val info = appsRepo.getAppInfoQuick(pkg) ?: return@forEach
                val tile = LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER
                    setPadding(dp(context, 4), dp(context, 6), dp(context, 4), dp(context, 6))
                    background = GradientDrawable().apply {
                        setColor(0x331E2732)
                        cornerRadius = dp(context, 10).toFloat()
                    }
                    setOnClickListener {
                        callbacks.onLaunchApp(
                            info.packageName,
                            info.label,
                            config.defaultWindowPreset,
                            LaunchMode.FREEFORM_FLOATING,
                            false
                        )
                    }
                }
                val iconView = ImageView(context).apply {
                    setImageDrawable(info.icon)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                tile.addView(iconView, LinearLayout.LayoutParams(dp(context, 34), dp(context, 34)))

                val nameView = TextView(context).apply {
                    text = info.label
                    setTextColor(0xFFF4F1EA.toInt())
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                    gravity = Gravity.CENTER
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(0, dp(context, 3), 0, 0)
                }
                tile.addView(nameView)

                val params = GridLayout.LayoutParams().apply {
                    width = 0
                    columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                    setMargins(dp(context, 3), dp(context, 3), dp(context, 3), dp(context, 3))
                }
                grid.addView(tile, params)
            }
            body.addView(grid)
        }

        if (runtime.activeSessions.isNotEmpty()) {
            val sessionsHeader = TextView(context).apply {
                text = "النوافذ الأخيرة (${runtime.activeSessions.size})"
                setTextColor(0xFF94A3B8.toInt())
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                setPadding(dp(context, 2), dp(context, 8), dp(context, 2), dp(context, 4))
            }
            body.addView(sessionsHeader)
            runtime.activeSessions.take(4).forEach { session ->
                body.addView(buildSessionRow(context, session, chipBg, accentColor, callbacks))
            }
        }

        scroll.addView(body)
        root.addView(scroll)

        root.addView(
            View(context).apply { setBackgroundColor(0x33D4AF37) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(context, 1)).apply {
                topMargin = dp(context, 6)
                bottomMargin = dp(context, 6)
            }
        )

        val toolsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val recLabel = if (runtime.isRecording) "إيقاف" else "تسجيل"
        val recColor = if (runtime.isRecording) 0xFFEF4444.toInt() else 0xFF10B981.toInt()
        toolsRow.addView(makeToolChip(context, recLabel, chipBg, recColor) { callbacks.onToggleRecording() })
        toolsRow.addView(makeToolChip(context, "قفل", chipBg, accentColor) { callbacks.onLockScreen() })
        toolsRow.addView(makeToolChip(context, "تصغير", chipBg, 0xFFF4F1EA.toInt()) {
            callbacks.onMinimizeAllSessions()
            callbacks.onMinimizePanel()
        })
        toolsRow.addView(makeToolChip(context, "إغلاق", chipBg, 0xFF94A3B8.toInt()) {
            callbacks.onCloseAllSessions()
            callbacks.onMinimizePanel()
        })
        toolsRow.addView(makeToolChip(context, "الرئيسية", chipBg, accentColor) { callbacks.onReturnToMain() })
        root.addView(toolsRow)

        val footer = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 4), dp(context, 4), dp(context, 2), 0)
        }
        footer.addView(TextView(context).apply {
            text = "تغيير الحجم اليدوي"
            setTextColor(0xFF94A3B8.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        val resizeHandle = TextView(context).apply {
            text = "◢"
            gravity = Gravity.CENTER
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(dp(context, 14), dp(context, 4), dp(context, 8), dp(context, 4))
            contentDescription = "اسحب لتغيير حجم اللوحة"
        }
        var lastResizeX = 0f
        var lastResizeY = 0f
        resizeHandle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastResizeX = event.rawX
                    lastResizeY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastResizeX
                    val dy = event.rawY - lastResizeY
                    lastResizeX = event.rawX
                    lastResizeY = event.rawY
                    callbacks.onResizePanel(dx, dy)
                    true
                }
                else -> false
            }
        }
        footer.addView(resizeHandle)
        root.addView(footer)

        return root
    }

    private fun buildSessionRow(
        context: Context,
        session: FloatingWindowSession,
        bgColor: Int,
        accentColor: Int,
        callbacks: PanelCallbacks
    ): LinearLayout {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 6), dp(context, 4), dp(context, 6), dp(context, 4))
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(context, 8).toFloat()
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(context, 3)
            }
        }
        row.addView(TextView(context).apply {
            text = "${session.label} • ${session.preset.labelAr}" + if (session.isMinimized) " (مصغّرة)" else ""
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                callbacks.onLaunchApp(
                    session.packageName,
                    session.label,
                    session.preset,
                    LaunchMode.FREEFORM_FLOATING,
                    false
                )
            }
        })
        row.addView(TextView(context).apply {
            text = if (session.isMinimized) "فتح" else "−"
            setTextColor(accentColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setPadding(dp(context, 6), dp(context, 2), dp(context, 6), dp(context, 2))
            setOnClickListener { callbacks.onToggleMinimizeSession(session.packageName) }
        })
        row.addView(TextView(context).apply {
            text = "×"
            setTextColor(0xFFEF4444.toInt())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(dp(context, 6), dp(context, 2), dp(context, 4), dp(context, 2))
            setOnClickListener { callbacks.onRemoveSession(session.packageName) }
        })
        return row
    }

    private fun makeHeaderActionButton(
        context: Context,
        label: String,
        bg: Int,
        fg: Int,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        setTextColor(fg)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(context, 8).toFloat()
        }
        setPadding(dp(context, 10), dp(context, 3), dp(context, 10), dp(context, 3))
        setOnClickListener { onClick() }
    }

    private fun makeToolChip(
        context: Context,
        label: String,
        bg: Int,
        fg: Int,
        onClick: () -> Unit
    ): TextView = TextView(context).apply {
        text = label
        gravity = Gravity.CENTER
        setTextColor(fg)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(context, 8).toFloat()
        }
        setPadding(dp(context, 4), dp(context, 7), dp(context, 4), dp(context, 7))
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
            marginEnd = dp(context, 3)
        }
    }
}
