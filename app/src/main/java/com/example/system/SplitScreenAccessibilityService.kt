package com.example.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 100% standalone, offline-capable Accessibility helper with ZERO screen reading
 * (`canRetrieveWindowContent="false"`).
 * Used exclusively to invoke the official Android OS action `GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN`
 * (or `GLOBAL_ACTION_RECENTS` fallback) when the user taps an app in M FLOATING, so two real
 * apps (e.g. Minecraft + TikTok / ChatGPT) stay open together on one screen without Wi-Fi,
 * Shizuku, root, or a PC.
 */
class SplitScreenAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _connected.value = true
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally empty — this service never inspects or reads screen content.
    }

    override fun onInterrupt() {
        // No ongoing feedback to interrupt.
    }

    override fun onUnbind(intent: Intent?): Boolean {
        if (instance === this) {
            instance = null
        }
        _connected.value = false
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _connected.value = false
        super.onDestroy()
    }

    companion object {
        @Volatile
        private var instance: SplitScreenAccessibilityService? = null

        private val _connected = MutableStateFlow(false)
        val connected: StateFlow<Boolean> = _connected.asStateFlow()

        fun isConnected(): Boolean = instance != null

        fun isEnabledInSettings(context: Context): Boolean {
            val enabledServices = runCatching {
                Settings.Secure.getString(
                    context.contentResolver,
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
                )
            }.getOrNull().orEmpty()
            val expectedFlat = "${context.packageName}/${SplitScreenAccessibilityService::class.java.name}"
            val expectedShort = "${context.packageName}/.system.SplitScreenAccessibilityService"
            return enabledServices.contains(expectedFlat, ignoreCase = true) ||
                enabledServices.contains(expectedShort, ignoreCase = true)
        }

        /**
         * Splits the screen right where the current foreground app (e.g. Minecraft) is running,
         * keeping Minecraft active and logged in while making room for the second app.
         */
        fun toggleSplitScreen(): Boolean {
            val svc = instance ?: return false
            return runCatching {
                svc.performGlobalAction(GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN)
            }.getOrDefault(false)
        }

        /**
         * Opens the system Recents switcher so the user can tap HyperOS's built-in
         * Floating Window / Split-Screen button directly if toggle action is blocked.
         */
        fun openRecents(): Boolean {
            val svc = instance ?: return false
            return runCatching {
                svc.performGlobalAction(GLOBAL_ACTION_RECENTS)
            }.getOrDefault(false)
        }

        fun accessibilitySettingsIntent(): Intent =
            Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }

        /**
         * Pure helper for determining whether the standalone dual-screen engine can run right now.
         */
        fun canSplitNow(context: Context): Boolean = isConnected() || isEnabledInSettings(context)

        fun requiresRestrictedSettingNote(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    }
}
