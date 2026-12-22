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
    OBSIDIAN_GOLD("أسود وذهبي"),
    EMERALD_DARK("داكن زمردي"),
    COMPACT_BAR("شريط مصغر")
}

enum class WindowSizePreset(
    val labelAr: String,
    val widthPercent: Int,
    val heightPercent: Int,
    val xPercent: Int,
    val yPercent: Int
) {
    QUARTER("ربع الشاشة", 50, 50, 25, 10),
    HALF("نصف الشاشة", 92, 50, 4, 8),
    THREE_QUARTERS("ثلاثة أرباع", 86, 75, 7, 12),
    FULL("تملأ الشاشة تقريبًا", 94, 90, 3, 5),
    MANUAL("تحكم يدوي مخصص", 72, 62, 14, 18)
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
    val bubblePosition: BubblePosition = BubblePosition.TOP_RIGHT,
    val bubbleCustomXFraction: Float = 0.88f,
    val bubbleCustomYFraction: Float = 0.16f,
    val bubbleSizeDp: Int = 40,
    val bubbleOpacity: Float = 0.85f,
    val bubbleStyle: BubbleStyle = BubbleStyle.CIRCLE_GOLD,
    val panelStyle: PanelStyle = PanelStyle.OBSIDIAN_GOLD,
    val showOnlyOnTriggerApps: Boolean = true,
    val alwaysShowInPreview: Boolean = true,
    val defaultWindowPreset: WindowSizePreset = WindowSizePreset.HALF,
    val manualWidthPercent: Int = 72,
    val manualHeightPercent: Int = 62,
    val manualXPercent: Int = 14,
    val manualYPercent: Int = 18,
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
    val lastResultNote: String = ""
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
    val lastLaunchFeedback: String? = null
)
