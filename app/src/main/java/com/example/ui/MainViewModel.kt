package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.MFloatingApp
import com.example.data.AppListType
import com.example.data.InstalledAppInfo
import com.example.data.MFloatingConfig
import com.example.data.RuntimeState
import com.example.data.RuntimeStateHolder
import com.example.data.WindowSizePreset
import com.example.overlay.FloatingOverlayService
import com.example.recording.ScreenRecordService
import com.example.system.DeviceDiagnostics
import com.example.system.DeviceReport
import com.example.system.FreeformLauncher
import com.example.system.LaunchResult
import com.example.system.PermissionHelper
import com.example.system.PermissionStatus
import com.example.system.ShizukuFreeformEngine
import com.example.system.ShizukuStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MainTab(val labelAr: String) {
    HOME("الرئيسية"),
    LISTS("القوائم"),
    CUSTOMIZE("التخصيص"),
    SYSTEM("الصلاحيات")
}

data class UiFeedback(
    val message: String,
    val isError: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MFloatingApp
    val configRepo = app.configRepository

    val config: StateFlow<MFloatingConfig> = configRepo.config
    val runtime: StateFlow<RuntimeState> = RuntimeStateHolder.state

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(true)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _permissions = MutableStateFlow(PermissionHelper.checkAll(application))
    val permissions: StateFlow<PermissionStatus> = _permissions.asStateFlow()

    private val _deviceReport = MutableStateFlow(DeviceDiagnostics.inspect(application))
    val deviceReport: StateFlow<DeviceReport> = _deviceReport.asStateFlow()

    val shizukuStatus: StateFlow<ShizukuStatus> = ShizukuFreeformEngine.status

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _selectedListType = MutableStateFlow(AppListType.TRIGGER)
    val selectedListType: StateFlow<AppListType> = _selectedListType.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _showSystemApps = MutableStateFlow(false)
    val showSystemApps: StateFlow<Boolean> = _showSystemApps.asStateFlow()

    private val _showOnboarding = MutableStateFlow(!configRepo.config.value.onboardingCompleted)
    val showOnboarding: StateFlow<Boolean> = _showOnboarding.asStateFlow()

    private val _feedback = MutableStateFlow<UiFeedback?>(null)
    val feedback: StateFlow<UiFeedback?> = _feedback.asStateFlow()

    init {
        refreshApps()
    }

    fun refreshSystemStatus() {
        ShizukuFreeformEngine.refreshStatus(app)
        _permissions.value = PermissionHelper.checkAll(app)
        _deviceReport.value = DeviceDiagnostics.inspect(app)
    }

    fun refreshApps() {
        viewModelScope.launch {
            _isLoadingApps.value = true
            _installedApps.value = app.installedAppsRepository.loadLaunchableApps()
            _isLoadingApps.value = false
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun selectListType(type: AppListType) {
        _selectedListType.value = type
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setShowSystemApps(show: Boolean) {
        _showSystemApps.value = show
    }

    fun dismissOnboarding() {
        configRepo.completeOnboarding()
        _showOnboarding.value = false
    }

    fun openOnboarding() {
        _showOnboarding.value = true
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun showFeedback(message: String, isError: Boolean = false) {
        _feedback.value = UiFeedback(message, isError)
    }

    fun toggleApp(listType: AppListType, packageName: String) {
        configRepo.toggleApp(listType, packageName)
    }

    fun moveApp(listType: AppListType, packageName: String, delta: Int) {
        configRepo.moveApp(listType, packageName, delta)
    }

    fun moveAppToTop(listType: AppListType, packageName: String) {
        configRepo.moveAppToTop(listType, packageName)
    }

    fun removeApp(listType: AppListType, packageName: String) {
        configRepo.removeApp(listType, packageName)
    }

    fun clearList(listType: AppListType) {
        configRepo.clearList(listType)
        showFeedback("تم مسح قائمة ${listType.labelAr}")
    }

    fun updateConfig(transform: (MFloatingConfig) -> MFloatingConfig) {
        configRepo.update(transform)
    }

    fun toggleOverlayService() {
        val currentRunning = runtime.value.isOverlayServiceRunning
        if (currentRunning) {
            FloatingOverlayService.stop(app)
            showFeedback("تم إيقاف خدمة M FLOATING العائمة")
        } else {
            if (!PermissionHelper.hasOverlayPermission(app)) {
                showFeedback("يرجى منح صلاحية الظهور فوق التطبيقات الأخرى أولًا", isError = true)
                _selectedTab.value = MainTab.SYSTEM
                return
            }
            FloatingOverlayService.start(app)
            showFeedback("تم تشغيل الزر العائم بنجاح")
        }
    }

    fun openFloatingPanel() {
        if (!PermissionHelper.hasOverlayPermission(app)) {
            showFeedback("يلزم تفعيل صلاحية الظهور فوق التطبيقات أولًا", isError = true)
            _selectedTab.value = MainTab.SYSTEM
            return
        }
        FloatingOverlayService.showPanel(app)
    }

    fun toggleScreenRecording() {
        if (runtime.value.isRecording) {
            ScreenRecordService.stop(app)
            showFeedback("جاري إيقاف التسجيل وحفظ الفيديو…")
        } else {
            ScreenRecordService.requestStartFromAnywhere(app)
        }
    }

    fun lockScreen() {
        val locked = PermissionHelper.lockScreenSafely(app)
        if (!locked) {
            showFeedback("يرجى تفعيل صلاحية قفل الشاشة (Device Admin) أولًا", isError = true)
            PermissionHelper.openSafe(app, PermissionHelper.deviceAdminRequestIntent(app))
        }
    }

    fun handleShizukuAction() {
        val status = ShizukuFreeformEngine.refreshStatus(app)
        when (status) {
            ShizukuStatus.NOT_INSTALLED, ShizukuStatus.NOT_RUNNING -> {
                ShizukuFreeformEngine.openShizukuOrDownload(app)
            }
            ShizukuStatus.PERMISSION_REQUIRED -> {
                val ok = ShizukuFreeformEngine.requestPermission()
                showFeedback(
                    if (ok) "اضغط «سماح» في نافذة إذن Shizuku" else "تعذر طلب إذن Shizuku؛ تأكد أنه يعمل.",
                    isError = !ok
                )
            }
            ShizukuStatus.READY -> {
                enableFreeformViaShizuku()
            }
        }
    }

    fun enableFreeformViaShizuku() {
        viewModelScope.launch {
            val (ok, msg) = ShizukuFreeformEngine.enableFreeformSystemFlags()
            refreshSystemStatus()
            showFeedback(msg, isError = !ok)
        }
    }

    fun launchNativeApp(
        packageName: String,
        label: String,
        presetOverride: WindowSizePreset? = null,
        launchMode: com.example.data.LaunchMode = com.example.data.LaunchMode.FREEFORM_FLOATING,
        forceAllowFullscreen: Boolean = false
    ) {
        viewModelScope.launch {
            val result = FreeformLauncher.launchNativeAppAsync(
                context = app,
                packageName = packageName,
                label = label,
                config = config.value,
                presetOverride = presetOverride,
                launchMode = launchMode,
                forceAllowFullscreen = forceAllowFullscreen
            )
            showFeedback(result.messageAr, isError = !result.launched)
        }
    }

    fun removeSession(packageName: String) {
        val taskId = runtime.value.activeSessions.firstOrNull { it.packageName == packageName }?.taskId
        RuntimeStateHolder.removeSession(packageName)
        if (taskId != null) {
            viewModelScope.launch { ShizukuFreeformEngine.closeTask(taskId) }
        }
    }

    fun minimizeAllSessions() {
        RuntimeStateHolder.minimizeAllSessions()
        showFeedback("تم تصغير جميع النوافذ النشطة")
    }

    fun clearAllSessions() {
        val taskIds = runtime.value.activeSessions.mapNotNull { it.taskId }
        RuntimeStateHolder.clearAllSessions()
        if (taskIds.isNotEmpty()) {
            viewModelScope.launch {
                taskIds.forEach { ShizukuFreeformEngine.closeTask(it) }
            }
        }
        showFeedback("تم إغلاق قائمة النوافذ العائمة")
    }

    fun appLabelFor(packageName: String): String =
        _installedApps.value.firstOrNull { it.packageName == packageName }?.label ?: packageName

    fun appInfoFor(packageName: String): InstalledAppInfo? =
        _installedApps.value.firstOrNull { it.packageName == packageName }

    fun testTargetApp(packageName: String, label: String, preset: WindowSizePreset) {
        launchNativeApp(packageName, label, preset)
    }
}
