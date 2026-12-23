package com.example.tracking

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory reactive stores shared between [ScrollAccessibilityService] and the Compose UI.
 * Nothing here writes to disk or logs.
 */
object TrackingStateStore {
    private val _liveState = MutableStateFlow(LiveTrackingState())
    val liveState: StateFlow<LiveTrackingState> = _liveState.asStateFlow()

    @Volatile
    private var flushCallback: ((Long, String) -> Unit)? = null

    @Volatile
    private var disableSelfCallback: ((String) -> Unit)? = null

    fun registerFlushCallback(callback: ((Long, String) -> Unit)?) {
        flushCallback = callback
    }

    fun registerDisableSelfCallback(callback: ((String) -> Unit)?) {
        disableSelfCallback = callback
    }

    /**
     * Immediately flushes any active or paused session from the running AccessibilityService
     * into Room (e.g., the moment the user opens EyeD). Zero-latency, same-process call.
     */
    fun requestImmediateFlush(reason: String, nowMs: Long = System.currentTimeMillis()) {
        flushCallback?.invoke(nowMs, reason)
    }

    /**
     * Requests the running AccessibilityService to flush and call `disableSelf()`.
     * Returns true if an active service instance received the request.
     */
    fun requestDisableService(reason: String): Boolean {
        val cb = disableSelfCallback ?: return false
        cb.invoke(reason)
        return true
    }

    fun update(transform: (LiveTrackingState) -> LiveTrackingState) {
        _liveState.update(transform)
    }

    fun setServiceConnected(connected: Boolean, enabledInSettings: Boolean, nowMs: Long = System.currentTimeMillis()) {
        _liveState.update {
            it.copy(
                isServiceConnected = connected,
                isServiceEnabledInSettings = enabledInSettings,
                lastHeartbeatMs = if (connected) nowMs else it.lastHeartbeatMs,
                activeApp = if (!connected) null else it.activeApp,
                activeSessionStartMs = if (!connected) 0L else it.activeSessionStartMs,
                activeSessionVideos = if (!connected) 0 else it.activeSessionVideos,
                pendingSegments = if (!connected) emptyList() else it.pendingSegments
            )
        }
    }
}

object DebugTelemetryStore {
    private val _snapshot = MutableStateFlow(DebugSnapshot())
    val snapshot: StateFlow<DebugSnapshot> = _snapshot.asStateFlow()

    fun update(snapshot: DebugSnapshot) {
        _snapshot.value = snapshot
    }

    fun clear() {
        val current = _snapshot.value
        _snapshot.value = DebugSnapshot(
            serviceEnabled = current.serviceEnabled,
            serviceConnected = current.serviceConnected
        )
    }
}
