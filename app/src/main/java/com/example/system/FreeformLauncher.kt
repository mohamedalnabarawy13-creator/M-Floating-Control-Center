package com.example.system

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import com.example.data.FloatingWindowSession
import com.example.data.LaunchMode
import com.example.data.MFloatingConfig
import com.example.data.RuntimeStateHolder
import com.example.data.WindowSizePreset

data class LaunchResult(
    val launched: Boolean,
    val usedLaunchBounds: Boolean,
    val blockedFullscreen: Boolean,
    val bounds: Rect?,
    val messageAr: String,
    val usedShizuku: Boolean = false,
    val taskId: Int? = null
)

object FreeformLauncher {

    const val ADB_FREEFORM_COMMAND =
        "adb shell settings put global enable_freeform_support 1 && adb shell settings put global force_resizable_activities 1"

    /**
     * Pure calculation used by both runtime launching and JVM unit tests.
     * In landscape mode (e.g. Minecraft gaming), presets stay compact on the side so the game remains visible.
     */
    fun calculateBoundsPx(
        screenWidthPx: Int,
        screenHeightPx: Int,
        widthPercent: Int,
        heightPercent: Int,
        xPercent: Int,
        yPercent: Int
    ): Rect {
        val safeScreenW = screenWidthPx.coerceAtLeast(320)
        val safeScreenH = screenHeightPx.coerceAtLeast(320)
        val clampedWPct = widthPercent.coerceIn(25, 100)
        val clampedHPct = heightPercent.coerceIn(25, 100)
        val width = (safeScreenW * clampedWPct / 100f).toInt().coerceAtLeast(240)
        val height = (safeScreenH * clampedHPct / 100f).toInt().coerceAtLeast(240)

        val maxLeft = (safeScreenW - width).coerceAtLeast(0)
        val maxTop = (safeScreenH - height).coerceAtLeast(0)
        val left = (safeScreenW * xPercent.coerceIn(0, 100) / 100f).toInt().coerceIn(0, maxLeft)
        val top = (safeScreenH * yPercent.coerceIn(0, 100) / 100f).toInt().coerceIn(0, maxTop)

        return Rect(left, top, left + width, top + height)
    }

    /**
     * Returns orientation-aware percent bounds so a floating card looks like a sleek vertical window
     * in landscape gaming (like the user's Minecraft + TikTok layout) instead of covering the whole game.
     */
    fun presetPercentagesForOrientation(
        preset: WindowSizePreset,
        screenWidthPx: Int,
        screenHeightPx: Int,
        config: MFloatingConfig
    ): IntArray {
        if (preset == WindowSizePreset.MANUAL) {
            return intArrayOf(
                config.manualWidthPercent,
                config.manualHeightPercent,
                config.manualXPercent,
                config.manualYPercent
            )
        }
        val isLandscape = screenWidthPx > screenHeightPx
        return if (isLandscape) {
            when (preset) {
                WindowSizePreset.FLOATING_CARD -> intArrayOf(38, 78, 56, 11)
                WindowSizePreset.QUARTER -> intArrayOf(34, 52, 60, 12)
                WindowSizePreset.HALF -> intArrayOf(48, 86, 48, 7)
                WindowSizePreset.THREE_QUARTERS -> intArrayOf(68, 84, 28, 8)
                WindowSizePreset.FULL -> intArrayOf(94, 90, 3, 5)
                WindowSizePreset.MANUAL -> intArrayOf(
                    config.manualWidthPercent,
                    config.manualHeightPercent,
                    config.manualXPercent,
                    config.manualYPercent
                )
            }
        } else {
            // Portrait phone screen
            when (preset) {
                WindowSizePreset.FLOATING_CARD -> intArrayOf(68, 52, 16, 18)
                WindowSizePreset.QUARTER -> intArrayOf(50, 44, 25, 10)
                WindowSizePreset.HALF -> intArrayOf(88, 50, 6, 8)
                WindowSizePreset.THREE_QUARTERS -> intArrayOf(86, 72, 7, 12)
                WindowSizePreset.FULL -> intArrayOf(94, 90, 3, 5)
                WindowSizePreset.MANUAL -> intArrayOf(
                    config.manualWidthPercent,
                    config.manualHeightPercent,
                    config.manualXPercent,
                    config.manualYPercent
                )
            }
        }
    }

    /**
     * Pure flag builder for unit testing:
     * - FREEFORM_FLOATING MUST NOT include FLAG_ACTIVITY_LAUNCH_ADJACENT (that forces split-screen instead of freeform!)
     * - SPLIT_ADJACENT explicitly includes FLAG_ACTIVITY_LAUNCH_ADJACENT.
     */
    fun buildIntentFlags(mode: LaunchMode): Int = when (mode) {
        LaunchMode.FREEFORM_FLOATING ->
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        LaunchMode.SPLIT_ADJACENT ->
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        LaunchMode.STANDARD_FULLSCREEN ->
            Intent.FLAG_ACTIVITY_NEW_TASK
    }

    fun getDisplayBounds(context: Context): Pair<Int, Int> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            ?: return 1080 to 2400
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.maximumWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val dm = context.resources.displayMetrics
            dm.widthPixels to dm.heightPixels
        }
    }

    fun canRequestFreeform(context: Context): Boolean =
        ShizukuFreeformEngine.isReady() || DeviceDiagnostics.isFreeformLikelyAvailable(context)

    /**
     * Async launch pipeline (recommended for UI & Overlay Service):
     * 1. If Shizuku is READY -> launches the REAL native app via `am start --windowingMode 5`
     *    and resizes its task directly over Minecraft (zero PC, zero root, no relogin!).
     * 2. Otherwise -> delegates to standard `launchNativeApp` with strict full-screen guard.
     */
    suspend fun launchNativeAppAsync(
        context: Context,
        packageName: String,
        label: String,
        config: MFloatingConfig,
        presetOverride: WindowSizePreset? = null,
        launchMode: LaunchMode = LaunchMode.FREEFORM_FLOATING,
        forceAllowFullscreen: Boolean = false
    ): LaunchResult {
        if (launchMode == LaunchMode.FREEFORM_FLOATING && ShizukuFreeformEngine.refreshStatus(context) == ShizukuStatus.READY) {
            val preset = presetOverride ?: config.defaultWindowPreset
            val (screenW, screenH) = getDisplayBounds(context)
            val pcts = presetPercentagesForOrientation(preset, screenW, screenH, config)
            val rect = calculateBoundsPx(screenW, screenH, pcts[0], pcts[1], pcts[2], pcts[3])

            val outcome = ShizukuFreeformEngine.launchInFreeform(context, packageName, label, rect)
            if (outcome.success) {
                RuntimeStateHolder.setPendingBlockedApp(null)
                RuntimeStateHolder.addOrUpdateSession(
                    FloatingWindowSession(
                        packageName = packageName,
                        label = label,
                        preset = preset,
                        widthPercent = pcts[0],
                        heightPercent = pcts[1],
                        xPercent = pcts[2],
                        yPercent = pcts[3],
                        isMinimized = false,
                        lastResultNote = outcome.messageAr,
                        taskId = outcome.taskId,
                        launchedViaShizuku = true
                    )
                )
                return LaunchResult(
                    launched = true,
                    usedLaunchBounds = outcome.resized,
                    blockedFullscreen = false,
                    bounds = rect,
                    messageAr = outcome.messageAr,
                    usedShizuku = true,
                    taskId = outcome.taskId
                )
            }
            // If Shizuku failed and we want to protect Minecraft, show the warning card instead of replacing Minecraft
            if (config.preventAccidentalFullscreen && !forceAllowFullscreen) {
                RuntimeStateHolder.setPendingBlockedApp(packageName to label)
                RuntimeStateHolder.setLastLaunchFeedback(outcome.messageAr)
                return LaunchResult(
                    launched = false,
                    usedLaunchBounds = false,
                    blockedFullscreen = true,
                    bounds = null,
                    messageAr = outcome.messageAr,
                    usedShizuku = true
                )
            }
        }
        return launchNativeApp(
            context = context,
            packageName = packageName,
            label = label,
            config = config,
            presetOverride = presetOverride,
            launchMode = launchMode,
            forceAllowFullscreen = forceAllowFullscreen
        )
    }

    fun launchNativeApp(
        context: Context,
        packageName: String,
        label: String,
        config: MFloatingConfig,
        presetOverride: WindowSizePreset? = null,
        launchMode: LaunchMode = LaunchMode.FREEFORM_FLOATING,
        forceAllowFullscreen: Boolean = false
    ): LaunchResult {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
            ?: return LaunchResult(
                launched = false,
                usedLaunchBounds = false,
                blockedFullscreen = false,
                bounds = null,
                messageAr = "تعذر العثور على نشاط التشغيل للتطبيق: $label"
            )

        val freeformAvailable = canRequestFreeform(context)

        // Root-cause fix: Do NOT silently replace Minecraft with full-screen TikTok/Chrome
        // when the device has not enabled system-level Freeform Windows!
        if (launchMode == LaunchMode.FREEFORM_FLOATING &&
            !freeformAvailable &&
            config.preventAccidentalFullscreen &&
            !forceAllowFullscreen
        ) {
            val warning =
                "النظام على هذا الجهاز (HyperOS / Android 16) لم يُفعّل وضع النوافذ الحرة (Freeform) بعد. تم إيقاف فتح $label بملء الشاشة لحماية استمرار اللعبة في الخلفية."
            RuntimeStateHolder.setPendingBlockedApp(packageName to label)
            RuntimeStateHolder.setLastLaunchFeedback(warning)
            return LaunchResult(
                launched = false,
                usedLaunchBounds = false,
                blockedFullscreen = true,
                bounds = null,
                messageAr = warning
            )
        }

        RuntimeStateHolder.setPendingBlockedApp(null)

        val preset = presetOverride ?: config.defaultWindowPreset
        val (screenW, screenH) = getDisplayBounds(context)
        val pcts = presetPercentagesForOrientation(preset, screenW, screenH, config)
        val wPct = pcts[0]
        val hPct = pcts[1]
        val xPct = pcts[2]
        val yPct = pcts[3]
        val rect = calculateBoundsPx(screenW, screenH, wPct, hPct, xPct, yPct)

        launchIntent.addFlags(buildIntentFlags(launchMode))

        val options = ActivityOptions.makeBasic()
        var appliedBounds = false
        if (launchMode == LaunchMode.FREEFORM_FLOATING && Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                options.launchBounds = rect
                appliedBounds = true
            }
        }
        val optionsBundle = options.toBundle()?.also { bundle ->
            if (launchMode == LaunchMode.FREEFORM_FLOATING) {
                // WINDOWING_MODE_FREEFORM = 5 (standard AOSP ActivityOptions key)
                bundle.putInt("android.activity.windowingMode", 5)
            }
        }

        return runCatching {
            context.startActivity(launchIntent, optionsBundle)
            val note = when {
                launchMode == LaunchMode.SPLIT_ADJACENT ->
                    "تم إرسال طلب فتح $label بوضع تقسيم الشاشة بجانب التطبيق الحالي."
                freeformAvailable && appliedBounds ->
                    "تم إرسال طلب فتح $label كنافذة حرة (${wPct}% × ${hPct}%). لو فتح كامل، فعّل Shizuku لتشغيل حقيقي فوق ماين كرافت."
                else ->
                    "تم فتح $label بملء الشاشة بناءً على اختيارك."
            }
            RuntimeStateHolder.addOrUpdateSession(
                FloatingWindowSession(
                    packageName = packageName,
                    label = label,
                    preset = preset,
                    widthPercent = wPct,
                    heightPercent = hPct,
                    xPercent = xPct,
                    yPercent = yPct,
                    isMinimized = false,
                    lastResultNote = note
                )
            )
            LaunchResult(
                launched = true,
                usedLaunchBounds = appliedBounds,
                blockedFullscreen = false,
                bounds = if (appliedBounds) rect else null,
                messageAr = note
            )
        }.getOrElse { ex ->
            runCatching {
                val simpleIntent = pm.getLaunchIntentForPackage(packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (simpleIntent != null && (forceAllowFullscreen || launchMode == LaunchMode.STANDARD_FULLSCREEN)) {
                    context.startActivity(simpleIntent)
                    val msg = "تم فتح $label بالوضع القياسي (رفض النظام وضع النافذة الحرة)."
                    RuntimeStateHolder.setLastLaunchFeedback(msg)
                    LaunchResult(true, false, false, null, msg)
                } else {
                    val msg = "رفض النظام فتح $label كنافذة حرة (${ex.localizedMessage ?: "مقيّد"}). فعّل النوافذ الحرة أو استخدم شريط HyperOS الجانبي."
                    RuntimeStateHolder.setPendingBlockedApp(packageName to label)
                    RuntimeStateHolder.setLastLaunchFeedback(msg)
                    LaunchResult(false, false, true, null, msg)
                }
            }.getOrElse { fallbackEx ->
                val msg = "فشل تشغيل $label: ${fallbackEx.localizedMessage ?: "خطأ في النظام"}"
                RuntimeStateHolder.setLastLaunchFeedback(msg)
                LaunchResult(false, false, false, null, msg)
            }
        }
    }

    /**
     * Attempts to open Xiaomi/HyperOS system Floating Windows / Sidebar settings officially if present.
     */
    fun openHyperOsFloatingSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("miui.intent.action.MULTI_WINDOW_SETTINGS"),
            Intent("com.miui.securitycenter.action.SIDEBAR_SETTINGS"),
            Intent().setClassName(
                "com.miui.securitycenter",
                "com.miui.gamebooster.ui.SettingsActivity"
            ),
            Intent(android.provider.Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val ok = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    fun returnToMainApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            } ?: return
        runCatching { context.startActivity(intent) }
    }
}
