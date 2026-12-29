package com.example.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

class ConfigRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _config = MutableStateFlow(loadConfig())
    val config: StateFlow<MFloatingConfig> = _config.asStateFlow()

    private fun loadConfig(): MFloatingConfig {
        val triggerApps = readStringList(KEY_TRIGGER_APPS)
        val panelApps = readStringList(KEY_PANEL_APPS)
        val pos = runCatching {
            BubblePosition.valueOf(prefs.getString(KEY_BUBBLE_POS, BubblePosition.CENTER_LEFT.name)!!)
        }.getOrDefault(BubblePosition.CENTER_LEFT)
        val style = runCatching {
            BubbleStyle.valueOf(prefs.getString(KEY_BUBBLE_STYLE, BubbleStyle.CIRCLE_GOLD.name)!!)
        }.getOrDefault(BubbleStyle.CIRCLE_GOLD)
        val panelStyle = runCatching {
            PanelStyle.valueOf(prefs.getString(KEY_PANEL_STYLE, PanelStyle.SIDEBAR_DOCK.name)!!)
        }.getOrDefault(PanelStyle.SIDEBAR_DOCK)
        val preset = runCatching {
            WindowSizePreset.valueOf(
                prefs.getString(KEY_WINDOW_PRESET, WindowSizePreset.FLOATING_CARD.name)!!
            )
        }.getOrDefault(WindowSizePreset.FLOATING_CARD)

        val launchMode = runCatching {
            LaunchMode.valueOf(
                prefs.getString(KEY_PREFERRED_LAUNCH_MODE, LaunchMode.SPLIT_ADJACENT.name)!!
            )
        }.getOrDefault(LaunchMode.SPLIT_ADJACENT)

        return MFloatingConfig(
            triggerApps = triggerApps,
            panelApps = panelApps,
            bubblePosition = pos,
            bubbleCustomXFraction = prefs.getFloat(KEY_CUSTOM_X, 0.03f).coerceIn(0f, 1f),
            bubbleCustomYFraction = prefs.getFloat(KEY_CUSTOM_Y, 0.45f).coerceIn(0f, 1f),
            bubbleSizeDp = prefs.getInt(KEY_BUBBLE_SIZE, 40).coerceIn(32, 64),
            bubbleOpacity = prefs.getFloat(KEY_BUBBLE_OPACITY, 0.88f).coerceIn(0.30f, 1f),
            bubbleStyle = style,
            panelStyle = panelStyle,
            showOnlyOnTriggerApps = prefs.getBoolean(KEY_ONLY_TRIGGER_APPS, true),
            alwaysShowInPreview = prefs.getBoolean(KEY_PREVIEW_IN_APP, true),
            preventAccidentalFullscreen = prefs.getBoolean(KEY_PREVENT_FULLSCREEN, true),
            preferredLaunchMode = launchMode,
            defaultWindowPreset = preset,
            manualWidthPercent = prefs.getInt(KEY_MANUAL_W, 44).coerceIn(28, 96),
            manualHeightPercent = prefs.getInt(KEY_MANUAL_H, 72).coerceIn(25, 94),
            manualXPercent = prefs.getInt(KEY_MANUAL_X, 50).coerceIn(0, 70),
            manualYPercent = prefs.getInt(KEY_MANUAL_Y, 14).coerceIn(0, 75),
            onboardingCompleted = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        )
    }

    private fun readStringList(key: String): List<String> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i)
                    if (value.isNotBlank() && !contains(value)) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeStringList(editor: SharedPreferences.Editor, key: String, items: List<String>) {
        val array = JSONArray()
        items.distinct().forEach { array.put(it) }
        editor.putString(key, array.toString())
    }

    fun update(transform: (MFloatingConfig) -> MFloatingConfig) {
        val next = transform(_config.value)
        _config.value = next
        persist(next)
    }

    fun toggleApp(listType: AppListType, packageName: String) {
        update { current ->
            when (listType) {
                AppListType.TRIGGER -> {
                    val updated = if (packageName in current.triggerApps) {
                        current.triggerApps - packageName
                    } else {
                        current.triggerApps + packageName
                    }
                    current.copy(triggerApps = updated)
                }
                AppListType.PANEL -> {
                    val updated = if (packageName in current.panelApps) {
                        current.panelApps - packageName
                    } else {
                        current.panelApps + packageName
                    }
                    current.copy(panelApps = updated)
                }
            }
        }
    }

    fun moveApp(listType: AppListType, packageName: String, delta: Int) {
        update { current ->
            val source = if (listType == AppListType.TRIGGER) current.triggerApps else current.panelApps
            val index = source.indexOf(packageName)
            if (index == -1) return@update current
            val target = (index + delta).coerceIn(0, source.lastIndex)
            if (target == index) return@update current
            val mutable = source.toMutableList()
            val item = mutable.removeAt(index)
            mutable.add(target, item)
            if (listType == AppListType.TRIGGER) {
                current.copy(triggerApps = mutable)
            } else {
                current.copy(panelApps = mutable)
            }
        }
    }

    fun moveAppToTop(listType: AppListType, packageName: String) {
        update { current ->
            val source = if (listType == AppListType.TRIGGER) current.triggerApps else current.panelApps
            if (packageName !in source) return@update current
            val reordered = listOf(packageName) + source.filterNot { it == packageName }
            if (listType == AppListType.TRIGGER) {
                current.copy(triggerApps = reordered)
            } else {
                current.copy(panelApps = reordered)
            }
        }
    }

    fun removeApp(listType: AppListType, packageName: String) {
        update { current ->
            when (listType) {
                AppListType.TRIGGER -> current.copy(triggerApps = current.triggerApps - packageName)
                AppListType.PANEL -> current.copy(panelApps = current.panelApps - packageName)
            }
        }
    }

    fun clearList(listType: AppListType) {
        update { current ->
            when (listType) {
                AppListType.TRIGGER -> current.copy(triggerApps = emptyList())
                AppListType.PANEL -> current.copy(panelApps = emptyList())
            }
        }
    }

    fun setCustomBubbleFraction(xFraction: Float, yFraction: Float) {
        update {
            it.copy(
                bubblePosition = BubblePosition.CUSTOM,
                bubbleCustomXFraction = xFraction.coerceIn(0f, 1f),
                bubbleCustomYFraction = yFraction.coerceIn(0f, 1f)
            )
        }
    }

    fun completeOnboarding() {
        update { it.copy(onboardingCompleted = true) }
    }

    private fun persist(cfg: MFloatingConfig) {
        prefs.edit().apply {
            writeStringList(this, KEY_TRIGGER_APPS, cfg.triggerApps)
            writeStringList(this, KEY_PANEL_APPS, cfg.panelApps)
            putString(KEY_BUBBLE_POS, cfg.bubblePosition.name)
            putFloat(KEY_CUSTOM_X, cfg.bubbleCustomXFraction)
            putFloat(KEY_CUSTOM_Y, cfg.bubbleCustomYFraction)
            putInt(KEY_BUBBLE_SIZE, cfg.bubbleSizeDp)
            putFloat(KEY_BUBBLE_OPACITY, cfg.bubbleOpacity)
            putString(KEY_BUBBLE_STYLE, cfg.bubbleStyle.name)
            putString(KEY_PANEL_STYLE, cfg.panelStyle.name)
            putBoolean(KEY_ONLY_TRIGGER_APPS, cfg.showOnlyOnTriggerApps)
            putBoolean(KEY_PREVIEW_IN_APP, cfg.alwaysShowInPreview)
            putBoolean(KEY_PREVENT_FULLSCREEN, cfg.preventAccidentalFullscreen)
            putString(KEY_PREFERRED_LAUNCH_MODE, cfg.preferredLaunchMode.name)
            putString(KEY_WINDOW_PRESET, cfg.defaultWindowPreset.name)
            putInt(KEY_MANUAL_W, cfg.manualWidthPercent)
            putInt(KEY_MANUAL_H, cfg.manualHeightPercent)
            putInt(KEY_MANUAL_X, cfg.manualXPercent)
            putInt(KEY_MANUAL_Y, cfg.manualYPercent)
            putBoolean(KEY_ONBOARDING_DONE, cfg.onboardingCompleted)
            apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "m_floating_local_config"
        private const val KEY_TRIGGER_APPS = "trigger_apps"
        private const val KEY_PANEL_APPS = "panel_apps"
        private const val KEY_BUBBLE_POS = "bubble_pos"
        private const val KEY_CUSTOM_X = "custom_x"
        private const val KEY_CUSTOM_Y = "custom_y"
        private const val KEY_BUBBLE_SIZE = "bubble_size"
        private const val KEY_BUBBLE_OPACITY = "bubble_opacity"
        private const val KEY_BUBBLE_STYLE = "bubble_style"
        private const val KEY_PANEL_STYLE = "panel_style"
        private const val KEY_ONLY_TRIGGER_APPS = "only_trigger_apps"
        private const val KEY_PREVIEW_IN_APP = "preview_in_app"
        private const val KEY_PREVENT_FULLSCREEN = "prevent_accidental_fullscreen"
        private const val KEY_PREFERRED_LAUNCH_MODE = "preferred_launch_mode"
        private const val KEY_WINDOW_PRESET = "window_preset"
        private const val KEY_MANUAL_W = "manual_w"
        private const val KEY_MANUAL_H = "manual_h"
        private const val KEY_MANUAL_X = "manual_x"
        private const val KEY_MANUAL_Y = "manual_y"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"
    }
}
