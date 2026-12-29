package com.example.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MFloatingApp
import com.example.MainActivity
import com.example.R
import com.example.data.BubblePosition
import com.example.data.ConfigRepository
import com.example.data.InstalledAppsRepository
import com.example.data.LaunchMode
import com.example.data.MFloatingConfig
import com.example.data.PanelStyle
import com.example.data.RuntimeStateHolder
import com.example.data.WindowSizePreset
import com.example.recording.ScreenRecordService
import com.example.system.FreeformLauncher
import com.example.system.PermissionHelper
import com.example.system.ShizukuFreeformEngine
import com.example.system.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class FloatingOverlayService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var configRepo: ConfigRepository
    private lateinit var appsRepo: InstalledAppsRepository

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private var isBubbleAttached = false
    private var isPanelAttached = false
    private var isScreenInteractive = true
    private var currentForegroundPkg: String? = null
    private var monitorJob: Job? = null

    private var panelWidthPx: Int = 0
    private var panelHeightPx: Int = 0
    private var lastBubbleRecordingState: Boolean = false
    private var lastPanelRecordingState: Boolean = false
    private var lastPanelSessionsCount: Int = 0
    private var lastPanelSessionsSignature: String = ""
    private var lastPendingBlockedPkg: String? = null

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopForegroundPolling()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    startForegroundPolling()
                    refreshOverlayVisibility()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val app = application as MFloatingApp
        configRepo = app.configRepository
        appsRepo = app.installedAppsRepository

        val (sw, sh) = FreeformLauncher.getDisplayBounds(this)
        panelWidthPx = (sw * 0.78f).toInt().coerceIn(dp(250), dp(380))
        panelHeightPx = (sh * 0.42f).toInt().coerceIn(dp(260), dp(520))

        isScreenInteractive = (getSystemService(Context.POWER_SERVICE) as? PowerManager)
            ?.isInteractive ?: true

        createNotificationChannel()
        registerScreenReceiver()
        observeState()
        startForegroundPolling()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                removeAllWindows()
                RuntimeStateHolder.setOverlayServiceRunning(false)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_SHOW_PANEL -> {
                ensureForeground()
                if (Settings.canDrawOverlays(this)) {
                    RuntimeStateHolder.setOverlayServiceRunning(true)
                    showPanel()
                }
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                "يرجى منح صلاحية الظهور فوق التطبيقات الأخرى أولًا",
                Toast.LENGTH_LONG
            ).show()
            RuntimeStateHolder.setOverlayServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        ensureForeground()
        RuntimeStateHolder.setOverlayServiceRunning(true)
        refreshOverlayVisibility()
        return START_STICKY
    }

    private fun ensureForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun observeState() {
        scope.launch {
            configRepo.config.collectLatest { cfg ->
                if (!RuntimeStateHolder.state.value.isOverlayServiceRunning) return@collectLatest
                if (!Settings.canDrawOverlays(this@FloatingOverlayService)) return@collectLatest
                rebuildBubbleIfNeeded(cfg)
                if (isPanelAttached) {
                    rebuildPanel(cfg)
                }
                refreshOverlayVisibility()
            }
        }
        scope.launch {
            RuntimeStateHolder.state.collectLatest { runtime ->
                if (!runtime.isOverlayServiceRunning) return@collectLatest
                if (isBubbleAttached && runtime.isRecording != lastBubbleRecordingState) {
                    rebuildBubbleIfNeeded(configRepo.config.value)
                }
                if (isPanelAttached && runtime.isPanelExpanded) {
                    val sessionsSig = runtime.activeSessions.joinToString("|") {
                        "${it.packageName}:${it.isMinimized}:${it.preset.name}"
                    }
                    val structureChanged =
                        runtime.isRecording != lastPanelRecordingState ||
                            runtime.activeSessions.size != lastPanelSessionsCount ||
                            sessionsSig != lastPanelSessionsSignature ||
                            runtime.pendingBlockedApp?.first != lastPendingBlockedPkg

                    if (structureChanged) {
                        rebuildPanel(configRepo.config.value)
                    } else {
                        // Lightweight in-place timer update (no flicker, zero gesture interruption!)
                        panelView?.findViewWithTag<TextView>(OverlayPanelBuilder.TAG_STATUS_BADGE)?.apply {
                            text = if (runtime.isRecording) {
                                "● ${ScreenRecordService.formatDuration(runtime.recordingDurationSeconds)}"
                            } else {
                                "اسحب للتحريك"
                            }
                            setTextColor(
                                if (runtime.isRecording) 0xFFEF4444.toInt() else 0xFF94A3B8.toInt()
                            )
                        }
                    }
                }
            }
        }
    }

    private fun startForegroundPolling() {
        monitorJob?.cancel()
        monitorJob = scope.launch {
            while (isActive) {
                if (isScreenInteractive && PermissionHelper.hasUsageStatsPermission(this@FloatingOverlayService)) {
                    val detected = queryTopPackage()
                    if (detected != null && detected != currentForegroundPkg) {
                        currentForegroundPkg = detected
                        RuntimeStateHolder.setForegroundPackage(detected)
                        refreshOverlayVisibility()
                    }
                }
                delay(700L)
            }
        }
    }

    private fun stopForegroundPolling() {
        monitorJob?.cancel()
        monitorJob = null
    }

    private fun queryTopPackage(): String? {
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val end = System.currentTimeMillis()
        val start = end - 10_000L
        return runCatching {
            val events = usm.queryEvents(start, end) ?: return null
            val event = UsageEvents.Event()
            var lastPkg: String? = null
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                ) {
                    lastPkg = event.packageName
                }
            }
            lastPkg
        }.getOrNull()
    }

    private fun shouldShowBubble(config: MFloatingConfig): Boolean {
        if (!Settings.canDrawOverlays(this)) return false
        if (isPanelAttached) return false
        if (!config.showOnlyOnTriggerApps) return true
        if (!PermissionHelper.hasUsageStatsPermission(this)) {
            // Without Usage Access, system doesn't tell us the foreground app; stay visible cleanly.
            return true
        }
        val fg = currentForegroundPkg ?: return config.alwaysShowInPreview
        if (fg == packageName && config.alwaysShowInPreview) return true
        return fg in config.triggerApps
    }

    private fun refreshOverlayVisibility() {
        val cfg = configRepo.config.value
        if (shouldShowBubble(cfg)) {
            attachBubble(cfg)
        } else {
            detachBubble()
        }
    }

    private fun computeBubbleXY(config: MFloatingConfig): Pair<Int, Int> {
        val (sw, sh) = FreeformLauncher.getDisplayBounds(this)
        val bubblePx = dp(config.bubbleSizeDp.coerceIn(32, 64))
        val edgePad = dp(6)
        val maxX = (sw - bubblePx - edgePad).coerceAtLeast(edgePad)
        val maxY = (sh - bubblePx - dp(40)).coerceAtLeast(dp(40))

        return when (config.bubblePosition) {
            BubblePosition.TOP_RIGHT -> maxX to dp(84).coerceAtMost(maxY)
            BubblePosition.TOP_LEFT -> edgePad to dp(84).coerceAtMost(maxY)
            BubblePosition.CENTER_RIGHT -> maxX to (sh / 2 - bubblePx / 2).coerceIn(dp(40), maxY)
            BubblePosition.CENTER_LEFT -> edgePad to (sh / 2 - bubblePx / 2).coerceIn(dp(40), maxY)
            BubblePosition.CUSTOM -> {
                val x = (config.bubbleCustomXFraction * maxX).toInt().coerceIn(edgePad, maxX)
                val y = (config.bubbleCustomYFraction * maxY).toInt().coerceIn(dp(36), maxY)
                x to y
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubble(config: MFloatingConfig) {
        if (isBubbleAttached) return
        val isRec = RuntimeStateHolder.state.value.isRecording
        val view = OverlayPanelBuilder.buildBubbleView(this, config, isRec)
        val (initX, initY) = computeBubbleXY(config)

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayWindowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            x = initX
            y = initY
        }

        attachBubbleTouchListener(view, params)

        runCatching {
            windowManager.addView(view, params)
            bubbleView = view
            bubbleParams = params
            lastBubbleRecordingState = isRec
            isBubbleAttached = true
        }
    }

    private fun rebuildBubbleIfNeeded(config: MFloatingConfig) {
        if (!isBubbleAttached) return
        val oldParams = bubbleParams
        detachBubble()
        if (shouldShowBubble(config)) {
            attachBubble(config)
            if (oldParams != null && config.bubblePosition == BubblePosition.CUSTOM) {
                // Keep exact dragged position
                bubbleParams?.let { params ->
                    val (x, y) = computeBubbleXY(config)
                    params.x = x
                    params.y = y
                    bubbleView?.let { runCatching { windowManager.updateViewLayout(it, params) } }
                }
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachBubbleTouchListener(view: View, params: WindowManager.LayoutParams) {
        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        view.setOnTouchListener { _, event ->
            val (sw, sh) = FreeformLauncher.getDisplayBounds(this)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (abs(dx) > dp(8) || abs(dy) > dp(8)) moved = true

                    // Swipe inward from edge opens panel quickly
                    val isNearRightEdge = startX > sw / 2
                    val swipedInward = if (isNearRightEdge) dx < -dp(48) else dx > dp(48)
                    if (swipedInward && abs(dy) < dp(36)) {
                        showPanel()
                        return@setOnTouchListener true
                    }

                    val bubbleW = view.width.takeIf { it > 0 } ?: dp(configRepo.config.value.bubbleSizeDp)
                    val bubbleH = view.height.takeIf { it > 0 } ?: dp(configRepo.config.value.bubbleSizeDp)
                    params.x = (startX + dx).toInt().coerceIn(0, (sw - bubbleW).coerceAtLeast(0))
                    params.y = (startY + dy).toInt().coerceIn(0, (sh - bubbleH).coerceAtLeast(0))
                    runCatching { windowManager.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        showPanel()
                    } else {
                        val bubbleW = view.width.takeIf { it > 0 } ?: dp(configRepo.config.value.bubbleSizeDp)
                        val bubbleH = view.height.takeIf { it > 0 } ?: dp(configRepo.config.value.bubbleSizeDp)
                        val maxX = (sw - bubbleW).coerceAtLeast(1)
                        val maxY = (sh - bubbleH).coerceAtLeast(1)
                        configRepo.setCustomBubbleFraction(
                            params.x.toFloat() / maxX,
                            params.y.toFloat() / maxY
                        )
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun detachBubble() {
        if (!isBubbleAttached) return
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
        isBubbleAttached = false
    }

    private fun showPanel() {
        if (!Settings.canDrawOverlays(this)) return
        detachBubble()
        RuntimeStateHolder.setPanelExpanded(true)
        rebuildPanel(configRepo.config.value)
    }

    private fun hidePanel() {
        detachPanel()
        RuntimeStateHolder.setPanelExpanded(false)
        refreshOverlayVisibility()
    }

    private fun rebuildPanel(config: MFloatingConfig) {
        val (sw, sh) = FreeformLauncher.getDisplayBounds(this)
        val runtimeSnapshot = RuntimeStateHolder.state.value
        val isShowingBlocked = runtimeSnapshot.pendingBlockedApp != null
        val isSidebarMode = !isShowingBlocked && config.panelStyle == PanelStyle.SIDEBAR_DOCK

        val effectiveW = when {
            isShowingBlocked -> (sw * 0.80f).toInt().coerceIn(dp(270), dp(420))
            isSidebarMode -> dp(64)
            else -> panelWidthPx.coerceIn(dp(230), (sw * 0.96f).toInt())
        }
        val effectiveH = when {
            isShowingBlocked -> (sh * 0.68f).toInt().coerceIn(dp(330), dp(480))
            isSidebarMode -> (sh * 0.78f).toInt().coerceIn(dp(280), dp(520))
            else -> panelHeightPx.coerceIn(dp(230), (sh * 0.88f).toInt())
        }

        val callbacks = OverlayPanelBuilder.PanelCallbacks(
            onLaunchApp = { pkg, label, preset, mode, forceFullscreen ->
                scope.launch {
                    val result = FreeformLauncher.launchNativeAppAsync(
                        context = this@FloatingOverlayService,
                        packageName = pkg,
                        label = label,
                        config = configRepo.config.value,
                        presetOverride = preset,
                        launchMode = mode,
                        forceAllowFullscreen = forceFullscreen
                    )
                    if (result.blockedFullscreen) {
                        // Stay inside overlay over Minecraft and show the actionable Shizuku/Freeform card!
                        rebuildPanel(configRepo.config.value)
                    } else {
                        Toast.makeText(this@FloatingOverlayService, result.messageAr, Toast.LENGTH_LONG).show()
                        hidePanel()
                    }
                }
            },
            onSelectPreset = { preset ->
                configRepo.update { it.copy(defaultWindowPreset = preset) }
            },
            onToggleRecording = {
                if (RuntimeStateHolder.state.value.isRecording) {
                    ScreenRecordService.stop(this)
                } else {
                    hidePanel()
                    ScreenRecordService.requestStartFromAnywhere(this)
                }
            },
            onLockScreen = {
                val locked = PermissionHelper.lockScreenSafely(this)
                if (!locked) {
                    Toast.makeText(
                        this,
                        "فعّل صلاحية قفل الشاشة من تبويب الصلاحيات أولًا",
                        Toast.LENGTH_LONG
                    ).show()
                    hidePanel()
                    PermissionHelper.openSafe(this, PermissionHelper.deviceAdminRequestIntent(this))
                } else {
                    hidePanel()
                }
            },
            onMinimizePanel = {
                RuntimeStateHolder.setPendingBlockedApp(null)
                hidePanel()
            },
            onMinimizeAllSessions = { RuntimeStateHolder.minimizeAllSessions() },
            onCloseAllSessions = {
                val sessions = RuntimeStateHolder.state.value.activeSessions
                RuntimeStateHolder.clearAllSessions()
                scope.launch {
                    sessions.mapNotNull { it.taskId }.forEach { tid ->
                        ShizukuFreeformEngine.closeTask(tid)
                    }
                }
            },
            onRemoveSession = { pkg ->
                val taskId = RuntimeStateHolder.state.value.activeSessions
                    .firstOrNull { it.packageName == pkg }?.taskId
                RuntimeStateHolder.removeSession(pkg)
                if (taskId != null) {
                    scope.launch { ShizukuFreeformEngine.closeTask(taskId) }
                }
            },
            onToggleMinimizeSession = { pkg -> RuntimeStateHolder.toggleMinimizeSession(pkg) },
            onReturnToMain = {
                RuntimeStateHolder.setPendingBlockedApp(null)
                hidePanel()
                FreeformLauncher.returnToMainApp(this)
            },
            onShizukuAction = {
                val st = ShizukuFreeformEngine.refreshStatus(this)
                when (st) {
                    ShizukuStatus.READY -> {
                        scope.launch {
                            val (_, msg) = ShizukuFreeformEngine.enableFreeformSystemFlags()
                            Toast.makeText(this@FloatingOverlayService, msg, Toast.LENGTH_LONG).show()
                        }
                    }
                    ShizukuStatus.PERMISSION_REQUIRED -> {
                        val requested = ShizukuFreeformEngine.requestPermission()
                        if (!requested) {
                            hidePanel()
                            FreeformLauncher.returnToMainApp(this)
                        } else {
                            Toast.makeText(
                                this,
                                "وافق على طلب إذن Shizuku الظاهر الآن",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                    ShizukuStatus.NOT_RUNNING, ShizukuStatus.NOT_INSTALLED -> {
                        hidePanel()
                        ShizukuFreeformEngine.openShizukuOrDownload(this)
                    }
                }
            },
            onOpenDeveloperOptions = {
                hidePanel()
                PermissionHelper.openSafe(this, PermissionHelper.developerOptionsIntent())
            },
            onOpenHyperOsFloatingSettings = {
                hidePanel()
                FreeformLauncher.openHyperOsFloatingSettings(this)
            },
            onDismissBlockedWarning = {
                RuntimeStateHolder.setPendingBlockedApp(null)
                rebuildPanel(configRepo.config.value)
            },
            onDragPanel = { dx, dy ->
                val (curW, curH) = FreeformLauncher.getDisplayBounds(this)
                val p = panelParams ?: return@PanelCallbacks
                val v = panelView ?: return@PanelCallbacks
                p.x = (p.x + dx).toInt().coerceIn(0, (curW - p.width).coerceAtLeast(0))
                p.y = (p.y + dy).toInt().coerceIn(0, (curH - p.height).coerceAtLeast(0))
                runCatching { windowManager.updateViewLayout(v, p) }
            },
            onResizePanel = { dw, dh ->
                val (curW, curH) = FreeformLauncher.getDisplayBounds(this)
                val p = panelParams ?: return@PanelCallbacks
                val v = panelView ?: return@PanelCallbacks
                panelWidthPx = (panelWidthPx + dw).toInt().coerceIn(dp(230), (curW * 0.96f).toInt())
                panelHeightPx = (panelHeightPx + dh).toInt().coerceIn(dp(230), (curH * 0.88f).toInt())
                p.width = panelWidthPx
                p.height = panelHeightPx
                runCatching { windowManager.updateViewLayout(v, p) }
            }
        )

        lastPanelRecordingState = runtimeSnapshot.isRecording
        lastPanelSessionsCount = runtimeSnapshot.activeSessions.size
        lastPanelSessionsSignature = runtimeSnapshot.activeSessions.joinToString("|") {
            "${it.packageName}:${it.isMinimized}:${it.preset.name}"
        }
        lastPendingBlockedPkg = runtimeSnapshot.pendingBlockedApp?.first

        val view = OverlayPanelBuilder.buildPanelView(
            context = this,
            config = config,
            runtime = runtimeSnapshot,
            appsRepo = appsRepo,
            panelWidthPx = effectiveW,
            panelHeightPx = effectiveH,
            callbacks = callbacks
        )

        val targetX = when {
            isShowingBlocked -> ((sw - effectiveW) / 2).coerceAtLeast(0)
            isSidebarMode -> {
                val placeRight = config.bubblePosition == BubblePosition.TOP_RIGHT ||
                    config.bubblePosition == BubblePosition.CENTER_RIGHT
                if (placeRight) (sw - effectiveW - dp(8)).coerceAtLeast(0) else dp(8)
            }
            else -> ((sw - effectiveW) / 2).coerceAtLeast(0)
        }
        val targetY = when {
            isShowingBlocked -> ((sh - effectiveH) / 2).coerceAtLeast(dp(24))
            isSidebarMode -> ((sh - effectiveH) / 2).coerceAtLeast(dp(24))
            else -> ((sh - effectiveH) / 3).coerceAtLeast(dp(48))
        }

        if (isPanelAttached && panelParams != null) {
            val oldView = panelView
            val params = panelParams!!
            params.width = effectiveW
            params.height = effectiveH
            if (isShowingBlocked || isSidebarMode) {
                params.x = targetX
                params.y = targetY
            }
            runCatching {
                windowManager.addView(view, params)
                oldView?.let { windowManager.removeView(it) }
                panelView = view
            }
        } else {
            val params = WindowManager.LayoutParams(
                effectiveW,
                effectiveH,
                overlayWindowType(),
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.LEFT
                x = targetX
                y = targetY
            }
            runCatching {
                windowManager.addView(view, params)
                panelView = view
                panelParams = params
                isPanelAttached = true
            }
        }
    }

    private fun detachPanel() {
        if (!isPanelAttached) return
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelParams = null
        isPanelAttached = false
    }

    private fun removeAllWindows() {
        detachPanel()
        detachBubble()
    }

    private fun overlayWindowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val (sw, sh) = FreeformLauncher.getDisplayBounds(this)
        panelWidthPx = panelWidthPx.coerceIn(dp(230), (sw * 0.94f).toInt().coerceAtLeast(dp(230)))
        panelHeightPx = panelHeightPx.coerceIn(dp(230), (sh * 0.86f).toInt().coerceAtLeast(dp(230)))
        if (isBubbleAttached) {
            val cfg = configRepo.config.value
            val (bx, by) = computeBubbleXY(cfg)
            bubbleParams?.let { p ->
                p.x = bx
                p.y = by
                bubbleView?.let { runCatching { windowManager.updateViewLayout(it, p) } }
            }
        }
        if (isPanelAttached) {
            panelParams?.let { p ->
                p.width = panelWidthPx
                p.height = panelHeightPx
                p.x = p.x.coerceIn(0, (sw - panelWidthPx).coerceAtLeast(0))
                p.y = p.y.coerceIn(0, (sh - panelHeightPx).coerceAtLeast(0))
                panelView?.let { runCatching { windowManager.updateViewLayout(it, p) } }
            }
        }
    }

    private fun registerScreenReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            ContextCompat.registerReceiver(
                this,
                screenReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }

    override fun onDestroy() {
        stopForegroundPolling()
        runCatching { unregisterReceiver(screenReceiver) }
        removeAllWindows()
        RuntimeStateHolder.setOverlayServiceRunning(false)
        scope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.overlay_service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.overlay_service_channel_desc)
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val openPanelIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingOverlayService::class.java).setAction(ACTION_SHOW_PANEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FloatingOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_mfloating)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, getString(R.string.overlay_notification_show_panel), openPanelIntent)
            .addAction(0, getString(R.string.overlay_notification_stop), stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.example.overlay.START"
        const val ACTION_STOP = "com.example.overlay.STOP"
        const val ACTION_SHOW_PANEL = "com.example.overlay.SHOW_PANEL"
        private const val CHANNEL_ID = "m_floating_overlay"
        private const val NOTIFICATION_ID = 2001

        fun start(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).setAction(ACTION_START)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun showPanel(context: Context) {
            val intent = Intent(context, FloatingOverlayService::class.java).setAction(ACTION_SHOW_PANEL)
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, FloatingOverlayService::class.java))
            }
        }
    }
}
