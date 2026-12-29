package com.example.data

import android.graphics.drawable.Drawable

enum class BubblePosition(val labelAr: String) {
    TOP_RIGHT("أعلى اليمين"),
    TOP_LEFT("أعلى اليسار"),
    CENTER_RIGHT("منتصف اليمين"),
    CENTER_LEFT("منتصف اليسار"),
    CUSTOM("موضع مخصص بالسحب")
}

enum class BubbleStyle(val labelAr: String) {
    CIRCLE_GOLD("دائري ذهبي"),
    PILL_COMPACT("كبسولة مصغرة"),
    DIAMOND_LUX("معين فاخر"),
    EMERALD_GLASS("زمردي شفاف")
}

enum class PanelStyle(val labelAr: String) {
    SIDEBAR_DOCK("شريط جانبي للألعاب"),
    OBSIDIAN_GOLD("أسود وذهبي"),
    EMERALD_DARK("داكن زمردي"),
    COMPACT_BAR("شريط مصغر")
}

enum class LaunchMode(val labelAr: String) {
    FREEFORM_FLOATING("نافذة عائمة حرة (Freeform)"),
    SPLIT_ADJACENT("تقسيم الشاشة (جانب اللعبة)"),
    STANDARD_FULLSCREEN("تشغيل قياسي (ملء الشاشة)")
}

enum class WindowSizePreset(
    val labelAr: String,
    val widthPercent: Int,
    val heightPercent: Int,
    val xPercent: Int,
    val yPercent: Int
) {
    FLOATING_CARD("نافذة عائمة صغيرة", 42, 76, 52, 12),
    QUARTER("ربع الشاشة", 46, 48, 48, 12),
    HALF("نصف الشاشة", 50, 88, 46, 6),
    THREE_QUARTERS("ثلاثة أرباع", 72, 82, 24, 9),
    FULL("تملأ الشاشة تقريبًا", 94, 90, 3, 5),
    MANUAL("تحكم يدوي مخصص", 44, 72, 50, 14)
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isSystemApp: Boolean,
    val isResizeable: Boolean,
    val targetSdkVersion: Int,
    val icon: Drawable? = null
)

data class MFloatingConfig(
    val triggerApps: List<String> = emptyList(),
    val panelApps: List<String> = emptyList(),
    val bubblePosition: BubblePosition = BubblePosition.CENTER_LEFT,
    val bubbleCustomXFraction: Float = 0.03f,
    val bubbleCustomYFraction: Float = 0.45f,
    val bubbleSizeDp: Int = 40,
    val bubbleOpacity: Float = 0.88f,
    val bubbleStyle: BubbleStyle = BubbleStyle.CIRCLE_GOLD,
    val panelStyle: PanelStyle = PanelStyle.SIDEBAR_DOCK,
    val showOnlyOnTriggerApps: Boolean = true,
    val alwaysShowInPreview: Boolean = true,
    val preventAccidentalFullscreen: Boolean = true,
    val preferredLaunchMode: LaunchMode = LaunchMode.SPLIT_ADJACENT,
    val defaultWindowPreset: WindowSizePreset = WindowSizePreset.FLOATING_CARD,
    val manualWidthPercent: Int = 44,
    val manualHeightPercent: Int = 72,
    val manualXPercent: Int = 50,
    val manualYPercent: Int = 14,
    val onboardingCompleted: Boolean = false
)

enum class AppListType(val labelAr: String, val subtitleAr: String) {
    TRIGGER(
        labelAr = "تطبيقات الظهور",
        subtitleAr = "التطبيقات التي يظهر فوقها زر M FLOATING"
    ),
    PANEL(
        labelAr = "تطبيقات اللوحة",
        subtitleAr = "التطبيقات التي تظهر داخل لوحة التحكم عند فتحها"
    )
}

data class FloatingWindowSession(
    val packageName: String,
    val label: String,
    val preset: WindowSizePreset,
    val widthPercent: Int,
    val heightPercent: Int,
    val xPercent: Int,
    val yPercent: Int,
    val isMinimized: Boolean = false,
    val launchTimestampMs: Long = System.currentTimeMillis(),
    val lastResultNote: String = "",
    val usedSplitScreen: Boolean = false
)

data class RuntimeState(
    val isOverlayServiceRunning: Boolean = false,
    val isPanelExpanded: Boolean = false,
    val isRecording: Boolean = false,
    val recordingDurationSeconds: Long = 0L,
    val lastRecordedVideoUri: String? = null,
    val lastRecordedVideoPath: String? = null,
    val recordingStatusMessage: String = "جاهز للتسجيل",
    val foregroundPackage: String? = null,
    val activeSessions: List<FloatingWindowSession> = emptyList(),
    val lastLaunchFeedback: String? = null,
    val pendingBlockedApp: Pair<String, String>? = null
)
