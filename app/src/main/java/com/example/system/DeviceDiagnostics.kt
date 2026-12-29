package com.example.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

enum class CapabilityLevel(val labelAr: String) {
    SUPPORTED("مدعوم فعليًا"),
    CONDITIONAL("مشروط بإعدادات النظام"),
    RESTRICTED("مقيّد من Android / HyperOS")
}

data class CapabilityItem(
    val id: String,
    val titleAr: String,
    val level: CapabilityLevel,
    val detailAr: String
)

data class TargetAppDiagnostic(
    val labelAr: String,
    val packageCandidates: List<String>,
    val installedPackage: String?,
    val isInstalled: Boolean,
    val targetSdk: Int?
)

data class DeviceReport(
    val manufacturer: String,
    val model: String,
    val androidVersion: String,
    val sdkInt: Int,
    val buildDisplay: String,
    val isXiaomiFamily: Boolean,
    val hasFreeformFeature: Boolean,
    val hasPipFeature: Boolean,
    val freeformDevOptionEnabled: Boolean,
    val forceResizableDevOptionEnabled: Boolean,
    val shizukuStatus: ShizukuStatus,
    val capabilities: List<CapabilityItem>,
    val targetApps: List<TargetAppDiagnostic>
)

object DeviceDiagnostics {

    fun isFreeformLikelyAvailable(context: Context): Boolean {
        val hasFeature = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT
        )
        val devSetting = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        return hasFeature || devSetting
    }

    fun inspect(context: Context): DeviceReport {
        val pm = context.packageManager
        val manufacturer = Build.MANUFACTURER ?: "Unknown"
        val model = Build.MODEL ?: "Unknown"
        val buildDisplay = Build.DISPLAY ?: "Unknown"
        val isXiaomi = manufacturer.contains("xiaomi", ignoreCase = true) ||
            manufacturer.contains("redmi", ignoreCase = true) ||
            manufacturer.contains("poco", ignoreCase = true)

        val hasFreeform = pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT)
        val hasPip = pm.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        val freeformDev = runCatching {
            Settings.Global.getInt(context.contentResolver, "enable_freeform_support", 0) == 1
        }.getOrDefault(false)
        val forceResizable = runCatching {
            Settings.Global.getInt(context.contentResolver, "force_resizable_activities", 0) == 1
        }.getOrDefault(false)

        val shizukuStatus = ShizukuFreeformEngine.refreshStatus(context)

        val capabilities = listOf(
            CapabilityItem(
                id = "overlay_bubble",
                titleAr = "الزر العائم واللوحة فوق الألعاب (SYSTEM_ALERT_WINDOW)",
                level = CapabilityLevel.SUPPORTED,
                detailAr = "يعمل رسميًا عبر نافذة WindowManager TYPE_APPLICATION_OVERLAY وخدمة foregroundServiceType=\"specialUse\" المتوافقة مع Android 16."
            ),
            CapabilityItem(
                id = "native_launch",
                titleAr = "تشغيل التطبيقات الأصلية (دون WebView)",
                level = CapabilityLevel.SUPPORTED,
                detailAr = "يتم تشغيل التطبيقات المثبتة فعليًا عبر Shizuku (am start --windowingMode 5) عند تفعيله، أو Intent النظام الرسمي."
            ),
            CapabilityItem(
                id = "third_party_freeform",
                titleAr = "فتح تيك توك و ChatGPT كنافذة صغيرة فوق ماين كرافت",
                level = when {
                    shizukuStatus == ShizukuStatus.READY -> CapabilityLevel.SUPPORTED
                    hasFreeform || freeformDev -> CapabilityLevel.CONDITIONAL
                    else -> CapabilityLevel.RESTRICTED
                },
                detailAr = when {
                    shizukuStatus == ShizukuStatus.READY ->
                        "محرك Shizuku جاهز ✓ سيتم فتح التطبيقات الأصلية مباشرة كنافذة حرة صغيرة فوق Minecraft دون خروج أو إعادة تسجيل دخول."
                    hasFreeform || freeformDev ->
                        "النوافذ الحرة مفعّلة بالنظام، لكن على HyperOS 3 قد يفتح التطبيق كاملًا بدون Shizuku. يُنصح بتفعيل Shizuku لضمان الفتح كنافذة صغيرة."
                    else ->
                        "Redmi 13 (HyperOS 3) يمنع التطبيقات العادية من فتح نافذة حرة وحدها. الحل الأفضل والأسرع بدون كمبيوتر أو روت هو Shizuku (بخطوة واحدة من تبويب الصلاحيات)."
                }
            ),
            CapabilityItem(
                id = "multi_window",
                titleAr = "تشغيل عدة نوافذ معًا (Multi-Window / Split)",
                level = CapabilityLevel.CONDITIONAL,
                detailAr = "يعتمد على دعم التطبيق المستهدف (resizeableActivity) وتفعيل النوافذ الحرة أو تقسيم الشاشة في HyperOS 3."
            ),
            CapabilityItem(
                id = "media_projection",
                titleAr = "تسجيل الشاشة الرسمي (MediaProjection)",
                level = CapabilityLevel.SUPPORTED,
                detailAr = "يعمل رسميًا بموافقة المستخدم الفردية لكل جلسة على Android 14–16، ويحفظ الفيديو مباشرة في مجلد Movies/M_FLOATING."
            ),
            CapabilityItem(
                id = "device_admin_lock",
                titleAr = "قفل الشاشة الآمن (DevicePolicyManager)",
                level = CapabilityLevel.SUPPORTED,
                detailAr = "يستخدم force-lock فقط دون أي صلاحيات Accessibility أو صلاحيات غير ضرورية."
            ),
            CapabilityItem(
                id = "hyperos_background",
                titleAr = "ثبات الخدمة العائمة أثناء الألعاب (HyperOS 3)",
                level = CapabilityLevel.CONDITIONAL,
                detailAr = "أجهزة Xiaomi / Redmi تُغلق الخدمات في الخلفية بقوة؛ يُنصح بضبط موفّر البطارية على 'بلا قيود' وتثبيت التطبيق في الحديثة."
            )
        )

        val candidates = listOf(
            "Minecraft" to listOf("com.mojang.minecraftpe", "com.mojang.minecrafttrialpe"),
            "TikTok" to listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill"),
            "ChatGPT" to listOf("com.openai.chatgpt"),
            "Google Chrome" to listOf("com.android.chrome")
        )

        val targetApps = candidates.map { (name, pkgs) ->
            var matchedPkg: String? = null
            var targetSdk: Int? = null
            for (pkg in pkgs) {
                val info = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getApplicationInfo(pkg, 0)
                    }
                }.getOrNull()
                if (info != null) {
                    matchedPkg = pkg
                    targetSdk = info.targetSdkVersion
                    break
                }
            }
            TargetAppDiagnostic(
                labelAr = name,
                packageCandidates = pkgs,
                installedPackage = matchedPkg,
                isInstalled = matchedPkg != null,
                targetSdk = targetSdk
            )
        }

        return DeviceReport(
            manufacturer = manufacturer,
            model = model,
            androidVersion = Build.VERSION.RELEASE ?: "?",
            sdkInt = Build.VERSION.SDK_INT,
            buildDisplay = buildDisplay,
            isXiaomiFamily = isXiaomi,
            hasFreeformFeature = hasFreeform,
            hasPipFeature = hasPip,
            freeformDevOptionEnabled = freeformDev,
            forceResizableDevOptionEnabled = forceResizable,
            shizukuStatus = shizukuStatus,
            capabilities = capabilities,
            targetApps = targetApps
        )
    }
}
