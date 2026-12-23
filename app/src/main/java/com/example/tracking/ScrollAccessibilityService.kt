package com.example.tracking

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.EyeDApp
import com.example.data.prefs.UserPreferences
import com.example.notifications.NudgeDecision
import com.example.notifications.NudgePolicy
import com.example.util.PermissionUtils
import com.example.widget.EyeDWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

/**
 * Event-driven AccessibilityService limited strictly to com.instagram.android and
 * com.google.android.youtube via accessibility_service_config.xml.
 *
 * Battery & privacy design:
 * - Zero continuous polling loops.
 * - Debounces content change events (>= 220ms).
 * - Immediately stops tracking on screen off, device lock, app switch, or leaving Reels/Shorts.
 * - Never reads node text, content descriptions, captions, messages, usernames, or typed input.
 */
class ScrollAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val engine = DetectionEngine()
    private val tracker = SessionTracker()

    private var lastContentEvalMs: Long = 0L
    private var pauseFlushJob: Job? = null
    private var reminderJob: Job? = null
    private var lastKnownPackage: String = ""
    private var lastKnownClassName: String = ""
    private var lastKnownWindowClass: String = ""
    private var lastSwipeReason: String = "—"
    @Volatile
    private var cachedPrefs: UserPreferences = UserPreferences()
    private var prefsCollectorJob: Job? = null
    private var continuousReminderCount: Int = 0

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            val now = System.currentTimeMillis()
            when (action) {
                Intent.ACTION_SCREEN_OFF -> {
                    flushSessionImmediately(now, "Screen turned off")
                }
                Intent.ACTION_TIMEZONE_CHANGED,
                Intent.ACTION_DATE_CHANGED,
                Intent.ACTION_TIME_CHANGED -> {
                    flushSessionImmediately(now, "Date or timezone changed")
                    EyeDWidgetProvider.requestRefresh(this@ScrollAccessibilityService)
                }
                Intent.ACTION_USER_PRESENT -> {
                    // Nothing resumes until a real Reels/Shorts accessibility event arrives.
                    updateHeartbeat(now)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        registerReceiver(systemReceiver, filter)

        val now = System.currentTimeMillis()
        TrackingStateStore.registerFlushCallback { flushAtMs, reason ->
            // If user opened EyeD straight from Home/Reels without another Instagram event,
            // cap at lastActiveMs if the service hasn't seen Instagram recently, or nowMs if fresh.
            val lastSeen = tracker.lastActiveMs()
            val effectiveEnd = if (lastSeen > 0L && (flushAtMs - lastSeen) > DetectionConfig.SESSION_MERGE_GAP_MS) {
                lastSeen
            } else {
                flushAtMs
            }
            flushSessionImmediately(effectiveEnd, reason)
        }
        TrackingStateStore.registerDisableSelfCallback { reason ->
            val flushNow = System.currentTimeMillis()
            flushSessionImmediately(flushNow, reason)
            val app = application as? EyeDApp
            if (app != null) {
                scope.launch(Dispatchers.IO) {
                    app.container.preferencesRepository.recordServiceHeartbeat(flushNow, enabled = false)
                }
                app.container.notificationHelper.postUpiPauseReminder()
            }
            TrackingStateStore.setServiceConnected(connected = false, enabledInSettings = false, nowMs = flushNow)
            disableSelf()
        }
        TrackingStateStore.setServiceConnected(
            connected = true,
            enabledInSettings = true,
            nowMs = now
        )
        DebugTelemetryStore.update(
            DebugSnapshot(
                serviceEnabled = true,
                serviceConnected = true,
                detectionReason = "Service connected — waiting for Instagram or YouTube"
            )
        )
        val app = application as? EyeDApp
        prefsCollectorJob?.cancel()
        if (app != null) {
            prefsCollectorJob = scope.launch {
                app.container.preferencesRepository.preferencesFlow.collect { prefs ->
                    cachedPrefs = prefs
                    val active = tracker.activeApp()
                    if (active == TrackedApp.REELS && !prefs.trackReelsEnabled) {
                        flushSessionImmediately(System.currentTimeMillis(), "Reels tracking paused in Settings")
                    } else if (active == TrackedApp.SHORTS && !prefs.trackShortsEnabled) {
                        flushSessionImmediately(System.currentTimeMillis(), "Shorts tracking paused in Settings")
                    }
                }
            }
        }
        updateHeartbeat(now)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val pkg = event.packageName?.toString() ?: return
        val now = System.currentTimeMillis()

        // Ignore screen-off events defensively in case a delayed accessibility event arrives while locked.
        val pm = getSystemService(PowerManager::class.java)
        if (pm != null && !pm.isInteractive) {
            flushSessionImmediately(now, "Display not interactive")
            return
        }

        // Ignore brief system overlays like volume slider or notification shade briefly.
        if (pkg in DetectionConfig.IGNORED_SYSTEM_OVERLAYS) {
            return
        }

        val eventType = event.eventType
        val isScroll = eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        val isWindowChange = eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

        // Debounce high-frequency window content updates to keep CPU/battery usage ultra-low.
        if (!isScroll && !isWindowChange && now - lastContentEvalMs < DetectionConfig.CONTENT_EVENT_DEBOUNCE_MS) {
            return
        }
        lastContentEvalMs = now

        // Update structural package/class metadata (never text/captions).
        lastKnownPackage = pkg
        val eventClass = event.className?.toString()?.takeIf { it.isNotBlank() }
        if (eventClass != null) {
            lastKnownClassName = eventClass
            if (isWindowChange) {
                lastKnownWindowClass = eventClass
            }
        }

        // If user switched to any non-target app, pause/close immediately.
        if (pkg !in DetectionConfig.TARGET_PACKAGES) {
            val outcome = tracker.onDetection(
                result = DetectionResult(
                    detectedApp = null,
                    isPlayerActive = false,
                    isNewVideoSwipe = false,
                    reason = "Left Instagram/YouTube ($pkg)"
                ),
                timestampMs = now
            )
            handleOutcome(outcome, now)
            schedulePauseFlushIfNeeded(now)
            cancelReminderJob()
            continuousReminderCount = 0
            DebugTelemetryStore.update(
                DebugSnapshot(
                    serviceEnabled = PermissionUtils.isAccessibilityServiceEnabled(this),
                    serviceConnected = true,
                    lastEventTimeMs = now,
                    currentPackage = pkg,
                    currentClassName = lastKnownWindowClass.ifBlank { lastKnownClassName },
                    detectionApp = "None",
                    detectionActive = false,
                    detectionReason = "Outside target apps ($pkg)",
                    activeVideosInSession = 0,
                    activeSessionSeconds = 0L,
                    lastSwipeReason = lastSwipeReason
                )
            )
            return
        }

        // Respect per-app tracking toggles (Reels / Shorts) with zero disk I/O.
        val prefsNow = cachedPrefs
        val isReelsPkg = pkg == DetectionConfig.INSTAGRAM_PACKAGE
        val isShortsPkg = pkg == DetectionConfig.YOUTUBE_PACKAGE
        if ((isReelsPkg && !prefsNow.trackReelsEnabled) || (isShortsPkg && !prefsNow.trackShortsEnabled)) {
            val disabledLabel = if (isReelsPkg) "Reels" else "Shorts"
            val outcome = tracker.onDetection(
                result = DetectionResult(
                    detectedApp = null,
                    isPlayerActive = false,
                    isNewVideoSwipe = false,
                    reason = "$disabledLabel tracking turned off in Settings"
                ),
                timestampMs = now
            )
            handleOutcome(outcome, now)
            schedulePauseFlushIfNeeded(now)
            cancelReminderJob()
            continuousReminderCount = 0
            DebugTelemetryStore.update(
                DebugSnapshot(
                    serviceEnabled = PermissionUtils.isAccessibilityServiceEnabled(this),
                    serviceConnected = true,
                    lastEventTimeMs = now,
                    currentPackage = pkg,
                    currentClassName = lastKnownWindowClass.ifBlank { lastKnownClassName },
                    detectionApp = "Paused",
                    detectionActive = false,
                    detectionReason = "$disabledLabel tracking disabled by user toggle",
                    activeVideosInSession = 0,
                    activeSessionSeconds = 0L,
                    lastSwipeReason = lastSwipeReason
                )
            )
            return
        }

        // Collect ONLY visible structural view resource IDs (never .text or .contentDescription),
        // plus the event source and its ancestors so deep Litho trees like YouTube Shorts are never missed.
        val sourceNode = runCatching { event.source }.getOrNull()
        val sourceViewId = runCatching { sourceNode?.viewIdResourceName }.getOrNull()
        val sourceClassName = runCatching { sourceNode?.className?.toString() }.getOrNull() ?: eventClass
        val structuralIds = collectStructuralViewIds(rootInActiveWindow, sourceNode)

        val snapshot = UiSnapshot(
            packageName = pkg,
            className = lastKnownWindowClass.ifBlank { lastKnownClassName.ifBlank { sourceClassName } },
            viewIds = structuralIds,
            eventSourceViewId = sourceViewId,
            eventSourceClassName = sourceClassName,
            isScrollEvent = isScroll,
            scrollIndex = event.toIndex.takeIf { it >= 0 } ?: event.fromIndex,
            scrollFromIndex = event.fromIndex,
            scrollToIndex = event.toIndex,
            scrollDeltaY = event.scrollDeltaY,
            scrollDeltaX = event.scrollDeltaX,
            scrollY = event.scrollY,
            itemCount = event.itemCount,
            timestampMs = now
        )

        var result = engine.evaluate(snapshot)
        // Mid-animation safeguard: during a fast Shorts flick, rootInActiveWindow can briefly be empty.
        if (isScroll && !result.isPlayerActive && structuralIds.isEmpty() && tracker.activeApp() == TrackedApp.SHORTS) {
            result = DetectionResult(
                detectedApp = TrackedApp.SHORTS,
                isPlayerActive = true,
                isNewVideoSwipe = true,
                reason = "Shorts scroll during transition"
            )
        }

        val outcome = tracker.onDetection(
            result = result,
            timestampMs = now,
            scrollPosition = if (result.isNewVideoSwipe) snapshot.scrollIndex else -1,
            scrollY = snapshot.scrollY,
            scrollDeltaY = snapshot.scrollDeltaY
        )
        if (isScroll) {
            val tag = if (outcome.swipeCounted) "COUNTED" else if (result.isNewVideoSwipe) "deduped" else "ignored"
            lastSwipeReason = "$tag ${sourceViewId?.substringAfterLast('/') ?: sourceClassName?.substringAfterLast('.') ?: "scroll"} ${snapshot.scrollFromIndex}→${snapshot.scrollToIndex} dy=${snapshot.scrollDeltaY} dx=${snapshot.scrollDeltaX} sy=${snapshot.scrollY}"
        }
        handleOutcome(outcome, now)

        if (result.isPlayerActive && result.detectedApp != null) {
            pauseFlushJob?.cancel()
            scheduleNextReminderIfNeeded(now)
            checkDailyLimitsAsync(now, includeActive = true)
        } else {
            cancelReminderJob()
            schedulePauseFlushIfNeeded(now)
            continuousReminderCount = 0
        }

        // Publish sanitized structural telemetry to in-memory Debug screen.
        val activeSeconds = if (tracker.hasActiveSession()) tracker.getActiveElapsedMs(now) / 1000L else 0L
        DebugTelemetryStore.update(
            DebugSnapshot(
                serviceEnabled = PermissionUtils.isAccessibilityServiceEnabled(this),
                serviceConnected = true,
                lastEventTimeMs = now,
                currentPackage = pkg,
                currentClassName = lastKnownWindowClass.ifBlank { lastKnownClassName.ifBlank { "—" } },
                detectionApp = result.detectedApp?.displayName ?: "None",
                detectionActive = result.isPlayerActive,
                detectionReason = result.reason,
                matchedViewIds = result.matchedViewIds,
                excludedViewIds = result.excludedViewIds,
                observedViewIds = structuralIds.take(DetectionConfig.MAX_DEBUG_VIEW_IDS),
                activeVideosInSession = tracker.activeVideoCount(),
                activeSessionSeconds = activeSeconds,
                lastSwipeReason = lastSwipeReason
            )
        )
    }

    override fun onInterrupt() {
        flushSessionImmediately(System.currentTimeMillis(), "Service interrupted")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        TrackingStateStore.registerFlushCallback(null)
        TrackingStateStore.registerDisableSelfCallback(null)
        flushSessionImmediately(System.currentTimeMillis(), "Service unbound")
        TrackingStateStore.setServiceConnected(
            connected = false,
            enabledInSettings = PermissionUtils.isAccessibilityServiceEnabled(this)
        )
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        TrackingStateStore.registerFlushCallback(null)
        TrackingStateStore.registerDisableSelfCallback(null)
        runCatching { unregisterReceiver(systemReceiver) }
        flushSessionImmediately(System.currentTimeMillis(), "Service destroyed")
        TrackingStateStore.setServiceConnected(
            connected = false,
            enabledInSettings = PermissionUtils.isAccessibilityServiceEnabled(this)
        )
        scope.cancel()
        super.onDestroy()
    }

    /**
     * Traverse visible window nodes collecting ONLY non-blank `viewIdResourceName` values,
     * plus ancestors of `sourceNode`. Skipping invisible subtrees prevents hidden YouTube
     * watch/panel containers from causing false exclusions while slashing traversal cost.
     */
    private fun collectStructuralViewIds(
        root: AccessibilityNodeInfo?,
        sourceNode: AccessibilityNodeInfo?
    ): Set<String> {
        val ids = LinkedHashSet<String>()

        // Always walk up from the event source so Shorts scroll containers in huge trees are caught.
        var ancestor = sourceNode
        var hops = 0
        while (ancestor != null && hops < 12) {
            val resId = runCatching { ancestor.viewIdResourceName }.getOrNull()
            if (!resId.isNullOrBlank()) {
                ids.add(resId)
            }
            ancestor = runCatching { ancestor.parent }.getOrNull()
            hops++
        }

        if (root == null) return ids
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        val maxNodes = 600 // Supports deep Litho hierarchies like YouTube Shorts

        while (queue.isNotEmpty() && visited < maxNodes) {
            val node = queue.removeFirst()
            visited++
            val visible = if (node === root) true else runCatching { node.isVisibleToUser }.getOrDefault(true)
            if (!visible) continue

            val resId = runCatching { node.viewIdResourceName }.getOrNull()
            if (!resId.isNullOrBlank()) {
                ids.add(resId)
            }
            val childCount = node.childCount
            for (i in 0 until childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    queue.add(child)
                }
            }
        }
        return ids
    }

    private fun handleOutcome(outcome: SessionTracker.UpdateOutcome, nowMs: Long) {
        if (outcome.flushedSegments.isNotEmpty()) {
            persistSegments(outcome.flushedSegments)
        }
        val preview = tracker.previewPendingSegments(nowMs)
        TrackingStateStore.update {
            it.copy(
                isServiceConnected = true,
                isServiceEnabledInSettings = true,
                activeApp = outcome.activeApp,
                activeSessionStartMs = outcome.activeSessionStartMs,
                activeSessionVideos = outcome.activeVideos,
                lastHeartbeatMs = nowMs,
                pendingSegments = preview
            )
        }
    }

    private fun flushSessionImmediately(nowMs: Long, reason: String) {
        pauseFlushJob?.cancel()
        cancelReminderJob()
        val segments = tracker.forceFlush(nowMs)
        // Keep segments visible via pendingSegments until Room insert finishes to prevent flicker/0m flash
        if (segments.isNotEmpty()) {
            TrackingStateStore.update {
                it.copy(
                    activeApp = null,
                    activeSessionStartMs = 0L,
                    activeSessionVideos = 0,
                    lastHeartbeatMs = nowMs,
                    pendingSegments = segments
                )
            }
            persistSegments(segments, clearPendingAfterSave = true)
        } else {
            TrackingStateStore.update {
                it.copy(
                    activeApp = null,
                    activeSessionStartMs = 0L,
                    activeSessionVideos = 0,
                    lastHeartbeatMs = nowMs,
                    pendingSegments = emptyList()
                )
            }
        }
        DebugTelemetryStore.update(
            DebugTelemetryStore.snapshot.value.copy(
                detectionActive = false,
                detectionApp = "None",
                detectionReason = reason,
                activeVideosInSession = 0,
                activeSessionSeconds = 0L
            )
        )
    }

    private fun schedulePauseFlushIfNeeded(nowMs: Long) {
        if (!tracker.hasPausedSession()) return
        pauseFlushJob?.cancel()
        pauseFlushJob = scope.launch {
            delay(DetectionConfig.SESSION_MERGE_GAP_MS + 150L)
            val segments = tracker.flushExpiredPause(System.currentTimeMillis())
            if (segments.isNotEmpty()) {
                persistSegments(segments, clearPendingAfterSave = true)
            } else {
                TrackingStateStore.update { it.copy(pendingSegments = tracker.previewPendingSegments(System.currentTimeMillis())) }
            }
        }
    }

    /**
     * Schedules a single coroutine wakeup precisely for the user's continuous scrolling reminder
     * threshold — never a polling loop.
     */
    private fun scheduleNextReminderIfNeeded(nowMs: Long) {
        if (reminderJob?.isActive == true) return
        val app = application as? EyeDApp ?: return
        reminderJob = scope.launch {
            val prefs = app.container.preferencesRepository.getSnapshot()
            if (!prefs.continuousReminderEnabled) return@launch
            val thresholdMs = prefs.continuousReminderMinutes * 60_000L
            val elapsed = tracker.getCurrentContinuousMs(nowMs)
            val remaining = (thresholdMs - elapsed).coerceAtLeast(1_000L)
            delay(remaining)
            val checkNow = System.currentTimeMillis()
            // Verify user is still actually inside Instagram/YouTube (not Home screen or another app)
            val currentWindowPkg = rootInActiveWindow?.packageName?.toString()
            if (currentWindowPkg == null || currentWindowPkg !in DetectionConfig.TARGET_PACKAGES) {
                val safeEnd = tracker.lastActiveMs().takeIf { it > 0L } ?: checkNow
                flushSessionImmediately(safeEnd, "Window left target app")
                return@launch
            }
            val latestPrefs = app.container.preferencesRepository.getSnapshot()
            val todayKey = SessionTracker.DATE_FORMATTER.format(
                Instant.ofEpochMilli(checkNow).atZone(ZoneId.systemDefault()).toLocalDate()
            )
            if (NudgePolicy.isSuppressed(latestPrefs, todayKey, checkNow)) {
                tracker.resetContinuousReminderCycle(checkNow)
                return@launch
            }
            val activeApp = tracker.activeApp() ?: return@launch
            if (tracker.shouldFireContinuousReminder(checkNow, thresholdMs)) {
                continuousReminderCount = if (latestPrefs.escalatingNudgesEnabled) {
                    continuousReminderCount + 1
                } else {
                    1
                }
                app.container.notificationHelper.postContinuousScrollingReminder(
                    app = activeApp,
                    continuousMinutes = latestPrefs.continuousReminderMinutes,
                    streakCount = continuousReminderCount
                )
                app.container.preferencesRepository.setContinuousNudgeCount(continuousReminderCount)
                // Re-arm for another cycle if user chooses to keep watching.
                tracker.resetContinuousReminderCycle(checkNow)
            }
        }
    }

    private fun cancelReminderJob() {
        reminderJob?.cancel()
        reminderJob = null
    }

    private fun persistSegments(
        segments: List<CompletedSessionSegment>,
        clearPendingAfterSave: Boolean = false
    ) {
        val app = application as? EyeDApp ?: return
        scope.launch(Dispatchers.IO) {
            app.container.sessionRepository.saveSegments(segments)
            if (clearPendingAfterSave) {
                TrackingStateStore.update { state ->
                    // Clear only if no new active/paused session started while writing to disk
                    if (state.activeApp == null) {
                        state.copy(pendingSegments = emptyList())
                    } else {
                        state
                    }
                }
            }
            EyeDWidgetProvider.requestRefresh(this@ScrollAccessibilityService)
            checkDailyLimitsAsync(System.currentTimeMillis(), includeActive = false)
        }
    }

    private fun checkDailyLimitsAsync(nowMs: Long, includeActive: Boolean) {
        val app = application as? EyeDApp ?: return
        scope.launch(Dispatchers.IO) {
            val prefs = app.container.preferencesRepository.getSnapshot()
            val todayKey = SessionTracker.DATE_FORMATTER.format(
                Instant.ofEpochMilli(nowMs).atZone(ZoneId.systemDefault()).toLocalDate()
            )
            val (savedTotal, _, _) = app.container.sessionRepository.getTodayTotalsSnapshot(todayKey)
            val activeBonus = if (includeActive) tracker.getActiveElapsedMs(nowMs) else 0L
            val totalToday = savedTotal + activeBonus

            when (NudgePolicy.evaluateDailyLimitNudge(prefs, todayKey, totalToday, nowMs)) {
                NudgeDecision.WARNING_80 -> {
                    app.container.notificationHelper.postDailyLimitWarning80(totalToday, prefs.dailyLimitMinutes)
                    app.container.preferencesRepository.markLimit80Notified(todayKey)
                }
                NudgeDecision.LIMIT_100 -> {
                    app.container.notificationHelper.postDailyLimitReachedOrEscalation(
                        totalMillis = totalToday,
                        limitMinutes = prefs.dailyLimitMinutes,
                        nudgeCount = 1
                    )
                    app.container.preferencesRepository.markLimit100Notified(todayKey, nowMs)
                }
                NudgeDecision.OVER_LIMIT_ESCALATION -> {
                    val nextCount = if (prefs.overLimitNudgeDate == todayKey) {
                        prefs.overLimitNudgeCount + 1
                    } else {
                        2
                    }
                    app.container.notificationHelper.postDailyLimitReachedOrEscalation(
                        totalMillis = totalToday,
                        limitMinutes = prefs.dailyLimitMinutes,
                        nudgeCount = nextCount
                    )
                    app.container.preferencesRepository.recordOverLimitEscalation(todayKey, nextCount, nowMs)
                }
                NudgeDecision.NONE -> Unit
            }
        }
    }

    private fun updateHeartbeat(nowMs: Long) {
        val app = application as? EyeDApp ?: return
        scope.launch(Dispatchers.IO) {
            app.container.preferencesRepository.recordServiceHeartbeat(nowMs, enabled = true)
        }
    }
}
