package com.example.system

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.WindowManager
import com.example.data.FloatingWindowSession
import com.example.data.MFloatingConfig
import com.example.data.RuntimeStateHolder
import com.example.data.WindowSizePreset

data class LaunchResult(
    val launched: Boolean,
    val usedLaunchBounds: Boolean,
    val bounds: Rect?,
    val messageAr: String
)

object FreeformLauncher {

    /**
     * Pure calculation used by both runtime launching and JVM unit tests.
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
        val safeScreenH = screenHeightPx.coerceAtLeast(480)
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

    fun launchNativeApp(
        context: Context,
        packageName: String,
        label: String,
        config: MFloatingConfig,
        presetOverride: WindowSizePreset? = null,
        customWidthPct: Int? = null,
        customHeightPct: Int? = null,
        customXPct: Int? = null,
        customYPct: Int? = null
    ): LaunchResult {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName)
            ?: return LaunchResult(
                launched = false,
                usedLaunchBounds = false,
                bounds = null,
                messageAr = "تعذر العثور على نشاط التشغيل للتطبيق: $label"
            )

        val preset = presetOverride ?: config.defaultWindowPreset
        val wPct = customWidthPct ?: if (preset == WindowSizePreset.MANUAL) config.manualWidthPercent else preset.widthPercent
        val hPct = customHeightPct ?: if (preset == WindowSizePreset.MANUAL) config.manualHeightPercent else preset.heightPercent
        val xPct = customXPct ?: if (preset == WindowSizePreset.MANUAL) config.manualXPercent else preset.xPercent
        val yPct = customYPct ?: if (preset == WindowSizePreset.MANUAL) config.manualYPercent else preset.yPercent

        val (screenW, screenH) = getDisplayBounds(context)
        val rect = calculateBoundsPx(screenW, screenH, wPct, hPct, xPct, yPct)

        // Strict official Android flags — NO hidden APIs, NO unsafe reflection
        launchIntent.addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or
                Intent.FLAG_ACTIVITY_MULTIPLE_TASK
        )

        val freeformLikelyAllowed = DeviceDiagnostics.isFreeformLikelyAvailable(context)
        val options = ActivityOptions.makeBasic()
        var appliedBounds = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching {
                options.launchBounds = rect
                appliedBounds = true
            }
        }

        return runCatching {
            context.startActivity(launchIntent, options.toBundle())
            val note = if (freeformLikelyAllowed && appliedBounds) {
                "تم تشغيل $label مع إرسال أبعاد ${preset.labelAr} الرسمية (${wPct}% × ${hPct}%). يتوقف وضع النافذة الحرة الفعلي على قبول النظام."
            } else {
                "تم تشغيل التطبيق الأصلي ($label). ملاحظة: نظام HyperOS 3 / Android 16 قد يفتحه بملء الشاشة إذا لم تكن النوافذ الحرة مفعّلة في خيارات المطور."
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
                bounds = rect,
                messageAr = note
            )
        }.getOrElse { ex ->
            // Fallback without adjacent/multiple flags for apps refusing multi-task flags
            runCatching {
                val simpleIntent = pm.getLaunchIntentForPackage(packageName)
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (simpleIntent != null) {
                    context.startActivity(simpleIntent)
                    val msg = "تم تشغيل $label بالوضع القياسي (رفض التطبيق أو النظام وضع النوافذ المتعددة)."
                    RuntimeStateHolder.setLastLaunchFeedback(msg)
                    LaunchResult(true, false, null, msg)
                } else {
                    LaunchResult(false, false, null, "تعذر تشغيل $label: ${ex.localizedMessage ?: "غير مدعوم"}")
                }
            }.getOrElse { fallbackEx ->
                val msg = "فشل تشغيل $label: ${fallbackEx.localizedMessage ?: "خطأ في النظام"}"
                RuntimeStateHolder.setLastLaunchFeedback(msg)
                LaunchResult(false, false, null, msg)
            }
        }
    }

    fun returnToMainApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
            } ?: return
        runCatching { context.startActivity(intent) }
    }
}
