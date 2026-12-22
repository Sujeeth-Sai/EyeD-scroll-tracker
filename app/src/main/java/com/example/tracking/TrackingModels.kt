package com.example.tracking

/**
 * Supported short-form video surfaces tracked by EyeD.
 */
enum class TrackedApp(val displayName: String, val packageName: String) {
    REELS("Reels", DetectionConfig.INSTAGRAM_PACKAGE),
    SHORTS("Shorts", DetectionConfig.YOUTUBE_PACKAGE);

    companion object {
        fun fromName(name: String): TrackedApp? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Sanitized structural snapshot extracted from an AccessibilityNodeInfo tree.
 * Contains NO user text, captions, messages, or usernames — only structural metadata.
 */
data class UiSnapshot(
    val packageName: String,
    val className: String? = null,
    val viewIds: Set<String> = emptySet(),
    val eventSourceViewId: String? = null,
    val eventSourceClassName: String? = null,
    val isScrollEvent: Boolean = false,
    val scrollIndex: Int = -1,
    val scrollFromIndex: Int = -1,
    val scrollToIndex: Int = -1,
    val scrollDeltaY: Int = 0,
    val scrollDeltaX: Int = 0,
    val scrollY: Int = -1,
    val itemCount: Int = -1,
    val timestampMs: Long = 0L
)

/**
 * Result produced by [DetectionEngine] for a single accessibility event snapshot.
 */
data class DetectionResult(
    val detectedApp: TrackedApp?,
    val isPlayerActive: Boolean,
    val isNewVideoSwipe: Boolean,
    val reason: String,
    val matchedViewIds: List<String> = emptyList(),
    val excludedViewIds: List<String> = emptyList()
)

/**
 * Persisted segment ready to be written to Room. A single user session that spans midnight
 * is automatically split into separate segments per local calendar day.
 */
data class CompletedSessionSegment(
    val app: TrackedApp,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val durationMillis: Long,
    val videoCount: Int,
    val dateKey: String,
    val hourOfDay: Int,
    val timezoneId: String
)

/**
 * In-memory snapshot shown on the Today screen while an active session is running.
 */
data class LiveTrackingState(
    val isServiceConnected: Boolean = false,
    val isServiceEnabledInSettings: Boolean = false,
    val activeApp: TrackedApp? = null,
    val activeSessionStartMs: Long = 0L,
    val activeSessionVideos: Int = 0,
    val lastActiveElapsedMs: Long = 0L,
    val lastHeartbeatMs: Long = 0L,
    val pendingSegments: List<CompletedSessionSegment> = emptyList()
)

/**
 * In-memory structural telemetry shown ONLY in the Settings -> Debug Screen.
 * Never persisted to disk or written to logs.
 */
data class DebugSnapshot(
    val serviceEnabled: Boolean = false,
    val serviceConnected: Boolean = false,
    val lastEventTimeMs: Long = 0L,
    val currentPackage: String = "—",
    val currentClassName: String = "—",
    val detectionApp: String = "None",
    val detectionActive: Boolean = false,
    val detectionReason: String = "Waiting for Instagram or YouTube events",
    val matchedViewIds: List<String> = emptyList(),
    val excludedViewIds: List<String> = emptyList(),
    val observedViewIds: List<String> = emptyList(),
    val activeVideosInSession: Int = 0,
    val activeSessionSeconds: Long = 0L,
    val lastSwipeReason: String = "—"
)
