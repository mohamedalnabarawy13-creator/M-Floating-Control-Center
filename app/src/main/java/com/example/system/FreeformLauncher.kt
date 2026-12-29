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

import kotlinx.coroutines.delay

data class LaunchResult(
    val launched: Boolean,
    val usedLaunchBounds: Boolean,
    val blockedFullscreen: Boolean,
    val bounds: Rect?,
    val messageAr: String,
    val usedSplitScreen: Boolean = false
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
        DeviceDiagnostics.isFreeformLikelyAvailable(context)

    fun canLaunchDualScreen(context: Context): Boolean =
        SplitScreenAccessibilityService.canSplitNow(context) || canRequestFreeform(context)

    /**
     * 100% standalone, offline-capable dual-window launch pipeline (NO Shizuku, NO Wi-Fi, NO PC, NO root):
     * - SPLIT_ADJACENT (default): uses our built-in minimal Accessibility helper to toggle Android's
     *   native split-screen right on top of Minecraft, waits for the split animation, then opens the
     *   second app side-by-side using FLAG_ACTIVITY_LAUNCH_ADJACENT!
     * - FREEFORM_FLOATING: uses standard ActivityOptions + launchBounds + windowingMode=5 when
     *   Developer Options Freeform is enabled.
     * - Never silently replaces Minecraft full-screen if neither helper nor Freeform is enabled!
     */
    suspend fun launchNativeAppAsync(
        context: Context,
        packageName: String,
        label: String,
        config: MFloatingConfig,
        presetOverride: WindowSizePreset? = null,
        launchMode: LaunchMode = config.preferredLaunchMode,
        forceAllowFullscreen: Boolean = false
    ): LaunchResult {
        val pm = context.packageManager
        if (pm.getLaunchIntentForPackage(packageName) == null) {
            return LaunchResult(
                launched = false,
                usedLaunchBounds = false,
                blockedFullscreen = false,
                bounds = null,
                messageAr = "تعذر العثور على نشاط التشغيل للتطبيق: $label"
            )
        }

        // Path 1: Standalone offline Split-Screen (two real apps in one screen!)
        if (launchMode == LaunchMode.SPLIT_ADJACENT && !forceAllowFullscreen) {
            if (!SplitScreenAccessibilityService.isConnected()) {
                val msg = if (SplitScreenAccessibilityService.isEnabledInSettings(context)) {
                    "تم تفعيل مساعد التقسيم في الإعدادات لكن النظام لم يربطه بعد. أعد تشغيل الخدمة من إمكانية الوصول أو أعد تشغيل الموبايل."
                } else {
                    "فعّل «مساعد تقسيم الشاشة» المدمج داخل الموبايل (مرة واحدة وبدون نت أو تطبيقات خارجية) عشان نفتح $label بجانب ماين كرافت!"
                }
                RuntimeStateHolder.setPendingBlockedApp(packageName to label)
                RuntimeStateHolder.setLastLaunchFeedback(msg)
                return LaunchResult(
                    launched = false,
                    usedLaunchBounds = false,
                    blockedFullscreen = true,
                    bounds = null,
                    messageAr = msg
                )
            }

            val splitTriggered = SplitScreenAccessibilityService.toggleSplitScreen()
            if (!splitTriggered) {
                val msg =
                    "نظام HyperOS رفض تقسيم الشاشة تلقائيًا في هذه اللحظة. تأكد من تفعيل «فرض قابلية تغيير حجم الأنشطة» في خيارات المطور، أو اضغط زر التطبيقات الأخيرة واختر نافذة عائمة."
                RuntimeStateHolder.setPendingBlockedApp(packageName to label)
                RuntimeStateHolder.setLastLaunchFeedback(msg)
                return LaunchResult(
                    launched = false,
                    usedLaunchBounds = false,
                    blockedFullscreen = true,
                    bounds = null,
                    messageAr = msg
                )
            }

            // Wait briefly for HyperOS split-screen container animation to settle
            delay(500L)
            RuntimeStateHolder.setPendingBlockedApp(null)

            val launchIntent = pm.getLaunchIntentForPackage(packageName)!!
            launchIntent.addFlags(buildIntentFlags(LaunchMode.SPLIT_ADJACENT))
            return runCatching {
                context.startActivity(launchIntent)
                val note = "تم فتح $label بجانب التطبيق الحالي في شاشة واحدة ✓"
                val preset = presetOverride ?: config.defaultWindowPreset
                RuntimeStateHolder.addOrUpdateSession(
                    FloatingWindowSession(
                        packageName = packageName,
                        label = label,
                        preset = preset,
                        widthPercent = 50,
                        heightPercent = 100,
                        xPercent = 50,
                        yPercent = 0,
                        isMinimized = false,
                        lastResultNote = note,
                        usedSplitScreen = true
                    )
                )
                LaunchResult(
                    launched = true,
                    usedLaunchBounds = false,
                    blockedFullscreen = false,
                    bounds = null,
                    messageAr = note,
                    usedSplitScreen = true
                )
            }.getOrElse { ex ->
                val msg = "تم تقسيم الشاشة لكن تعذر إطلاق $label تلقائيًا: ${ex.localizedMessage ?: "مقيّد"}"
                RuntimeStateHolder.setLastLaunchFeedback(msg)
                LaunchResult(false, false, true, null, msg)
            }
        }

        // Path 2: Freeform (Developer Options) or explicit user override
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
        launchMode: LaunchMode = config.preferredLaunchMode,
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
                    "تم إرسال طلب فتح $label كنافذة حرة (${wPct}% × ${hPct}%). يعتمد تحجيمه الحر على HyperOS."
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
