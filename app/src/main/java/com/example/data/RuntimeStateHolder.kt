package com.example.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Process-local reactive hub connecting Compose UI, FloatingOverlayService, and ScreenRecordService.
 * Zero network or cloud dependencies.
 */
object RuntimeStateHolder {
    private val _state = MutableStateFlow(RuntimeState())
    val state: StateFlow<RuntimeState> = _state.asStateFlow()

    fun setOverlayServiceRunning(running: Boolean) {
        _state.update {
            it.copy(
                isOverlayServiceRunning = running,
                isPanelExpanded = if (!running) false else it.isPanelExpanded
            )
        }
    }

    fun setPanelExpanded(expanded: Boolean) {
        _state.update { it.copy(isPanelExpanded = expanded) }
    }

    fun setForegroundPackage(pkg: String?) {
        _state.update { it.copy(foregroundPackage = pkg) }
    }

    fun setRecordingState(
        isRecording: Boolean,
        durationSeconds: Long = _state.value.recordingDurationSeconds,
        statusMessage: String = _state.value.recordingStatusMessage,
        videoUri: String? = _state.value.lastRecordedVideoUri,
        videoPath: String? = _state.value.lastRecordedVideoPath
    ) {
        _state.update {
            it.copy(
                isRecording = isRecording,
                recordingDurationSeconds = durationSeconds,
                recordingStatusMessage = statusMessage,
                lastRecordedVideoUri = videoUri,
                lastRecordedVideoPath = videoPath
            )
        }
    }

    fun addOrUpdateSession(session: FloatingWindowSession) {
        _state.update { current ->
            val filtered = current.activeSessions.filterNot { it.packageName == session.packageName }
            current.copy(
                activeSessions = listOf(session) + filtered,
                lastLaunchFeedback = session.lastResultNote
            )
        }
    }

    fun toggleMinimizeSession(packageName: String) {
        _state.update { current ->
            current.copy(
                activeSessions = current.activeSessions.map {
                    if (it.packageName == packageName) it.copy(isMinimized = !it.isMinimized) else it
                }
            )
        }
    }

    fun minimizeAllSessions() {
        _state.update { current ->
            current.copy(
                activeSessions = current.activeSessions.map { it.copy(isMinimized = true) }
            )
        }
    }

    fun removeSession(packageName: String) {
        _state.update { current ->
            current.copy(
                activeSessions = current.activeSessions.filterNot { it.packageName == packageName }
            )
        }
    }

    fun clearAllSessions() {
        _state.update { it.copy(activeSessions = emptyList()) }
    }

    fun setLastLaunchFeedback(note: String?) {
        _state.update { it.copy(lastLaunchFeedback = note) }
    }

    fun setPendingBlockedApp(app: Pair<String, String>?) {
        _state.update { it.copy(pendingBlockedApp = app) }
    }
}
