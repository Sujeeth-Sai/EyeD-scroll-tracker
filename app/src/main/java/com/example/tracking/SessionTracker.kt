package com.example.tracking

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Pure Kotlin session tracking state machine — zero Android dependencies so it is 100% unit-testable.
 *
 * Responsibilities:
 * - Track active Reels / Shorts scrolling session with start timestamp and video count
 * - Merge gaps shorter than [mergeGapMs] (default 10s) into the same session when returning to the same app
 * - Count each swipe to a new video once (deduplicating repeated scroll indices + cooldown)
 * - Stop immediately on leaving Reels/Shorts, switching apps, locking screen, or display off
 * - Split completed sessions cleanly across midnight boundaries and timezone changes
 * - Track continuous scrolling duration for break reminders
 */
class SessionTracker(
    private val mergeGapMs: Long = DetectionConfig.SESSION_MERGE_GAP_MS,
    private val minValidSessionMs: Long = DetectionConfig.MIN_VALID_SESSION_MS,
    private val swipeDebounceMs: Long = DetectionConfig.SWIPE_DEBOUNCE_MS,
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() }
) {
    private data class OpenSession(
        val app: TrackedApp,
        val startTimeMs: Long,
        var lastActiveMs: Long,
        var videoCount: Int,
        var lastSwipeMs: Long,
        var lastScrollPosition: Int,
        var lastScrollY: Int = -1,
        var lastZoneId: ZoneId
    )

    private var active: OpenSession? = null
    private var pausedSession: OpenSession? = null
    private var continuousStartMs: Long = 0L
    private var continuousReminderFiredForCycle: Boolean = false

    data class UpdateOutcome(
        val flushedSegments: List<CompletedSessionSegment> = emptyList(),
        val activeApp: TrackedApp? = null,
        val activeSessionStartMs: Long = 0L,
        val activeVideos: Int = 0,
        val continuousDurationMs: Long = 0L,
        val swipeCounted: Boolean = false
    )

    /**
     * Feed a newly evaluated structural detection result into the state machine.
     */
    fun onDetection(
        result: DetectionResult,
        timestampMs: Long,
        scrollPosition: Int = -1,
        scrollY: Int = -1,
        scrollDeltaY: Int = 0
    ): UpdateOutcome {
        val flushed = mutableListOf<CompletedSessionSegment>()
        val nowZone = zoneIdProvider()

        if (!result.isPlayerActive || result.detectedApp == null) {
            // Leaving Reels/Shorts or switching apps: pause so a <10s return merges seamlessly.
            pauseCurrent(timestampMs)
            return currentOutcome(flushed, timestampMs, swipeCounted = false)
        }

        val app = result.detectedApp

        // If timezone changed mid-session, finalize the old zone's portion and start fresh in the new zone.
        active?.let { current ->
            if (current.lastZoneId != nowZone) {
                flushed += splitAndBuildSegments(current, current.lastActiveMs.coerceAtLeast(current.startTimeMs))
                active = OpenSession(
                    app = app,
                    startTimeMs = timestampMs,
                    lastActiveMs = timestampMs,
                    videoCount = 1,
                    lastSwipeMs = timestampMs,
                    lastScrollPosition = scrollPosition,
                    lastScrollY = scrollY,
                    lastZoneId = nowZone
                )
                continuousStartMs = timestampMs
                continuousReminderFiredForCycle = false
                return currentOutcome(flushed, timestampMs, swipeCounted = false)
            }
        }

        // Case 1: Already active in the SAME app.
        val current = active
        if (current != null && current.app == app) {
            current.lastActiveMs = maxOf(current.lastActiveMs, timestampMs)
            val swipeCounted = maybeCountSwipe(current, result.isNewVideoSwipe, timestampMs, scrollPosition, scrollY, scrollDeltaY)
            return currentOutcome(flushed, timestampMs, swipeCounted)
        }

        // Case 2: Active in a DIFFERENT app (e.g., direct switch from Reels -> Shorts).
        if (current != null && current.app != app) {
            flushed += splitAndBuildSegments(current, timestampMs)
            active = null
            pausedSession = null
        }

        // Case 3: Returning from a brief pause (< 10 seconds) to the SAME app -> merge session!
        val paused = pausedSession
        if (paused != null) {
            val gap = timestampMs - paused.lastActiveMs
            if (paused.app == app && gap in 0L until mergeGapMs && paused.lastZoneId == nowZone) {
                paused.lastActiveMs = timestampMs
                active = paused
                pausedSession = null
                val swipeCounted = maybeCountSwipe(paused, result.isNewVideoSwipe, timestampMs, scrollPosition, scrollY, scrollDeltaY)
                return currentOutcome(flushed, timestampMs, swipeCounted)
            } else {
                // Gap >= 10s or different app or timezone changed: commit paused session first.
                flushed += splitAndBuildSegments(paused, paused.lastActiveMs)
                pausedSession = null
                continuousStartMs = 0L
                continuousReminderFiredForCycle = false
            }
        }

        // Case 4: Brand new session.
        active = OpenSession(
            app = app,
            startTimeMs = timestampMs,
            lastActiveMs = timestampMs,
            videoCount = 1, // Entering a Reels/Shorts player immediately views the first video.
            lastSwipeMs = timestampMs,
            lastScrollPosition = scrollPosition,
            lastScrollY = scrollY,
            lastZoneId = nowZone
        )
        if (continuousStartMs == 0L) {
            continuousStartMs = timestampMs
            continuousReminderFiredForCycle = false
        }

        return currentOutcome(flushed, timestampMs, swipeCounted = false)
    }

    /**
     * Immediately stop and flush the current or paused session (e.g., screen off, lock, service stop,
     * midnight rollover, or timezone change). Does NOT wait for the 10-second merge gap.
     */
    fun forceFlush(timestampMs: Long): List<CompletedSessionSegment> {
        val flushed = mutableListOf<CompletedSessionSegment>()
        active?.let { current ->
            val effectiveEnd = maxOf(current.startTimeMs, minOf(timestampMs, maxOf(timestampMs, current.lastActiveMs)))
            flushed += splitAndBuildSegments(current, effectiveEnd)
            active = null
        }
        pausedSession?.let { paused ->
            flushed += splitAndBuildSegments(paused, paused.lastActiveMs)
            pausedSession = null
        }
        continuousStartMs = 0L
        continuousReminderFiredForCycle = false
        return flushed
    }

    /**
     * Flush any paused session whose 10-second merge window has expired.
     * Safe to call on a delayed timer scheduled strictly when a session pauses (no constant polling).
     */
    fun flushExpiredPause(nowMs: Long): List<CompletedSessionSegment> {
        val paused = pausedSession ?: return emptyList()
        return if (nowMs - paused.lastActiveMs >= mergeGapMs) {
            pausedSession = null
            continuousStartMs = 0L
            continuousReminderFiredForCycle = false
            splitAndBuildSegments(paused, paused.lastActiveMs)
        } else {
            emptyList()
        }
    }

    /**
     * Check whether the continuous scrolling reminder threshold has been reached for this cycle.
     */
    fun shouldFireContinuousReminder(nowMs: Long, thresholdMs: Long): Boolean {
        val current = active ?: return false
        if (continuousReminderFiredForCycle || continuousStartMs == 0L || thresholdMs <= 0L) return false
        val elapsed = nowMs - continuousStartMs
        if (elapsed >= thresholdMs && current.app.name.isNotEmpty()) {
            continuousReminderFiredForCycle = true
            return true
        }
        return false
    }

    /**
     * Allow repeating the break reminder after another cycle if the user keeps scrolling.
     */
    fun resetContinuousReminderCycle(nowMs: Long) {
        if (active != null) {
            continuousStartMs = nowMs
            continuousReminderFiredForCycle = false
        }
    }

    /**
     * Keep the active session's last active timestamp fresh while user remains inside Reels/Shorts.
     */
    fun touchActive(nowMs: Long) {
        active?.let { it.lastActiveMs = maxOf(it.lastActiveMs, nowMs) }
    }

    fun hasActiveSession(): Boolean = active != null
    fun hasPausedSession(): Boolean = pausedSession != null
    fun activeApp(): TrackedApp? = active?.app
    fun activeStartMs(): Long = active?.startTimeMs ?: 0L
    fun activeVideoCount(): Int = active?.videoCount ?: 0
    fun lastActiveMs(): Long = active?.lastActiveMs ?: pausedSession?.lastActiveMs ?: 0L

    /**
     * Build a non-mutating preview of the currently active or paused (waiting-to-merge) session
     * so the UI can show accurate time and videos watched immediately with zero 10s lag.
     */
    fun previewPendingSegments(nowMs: Long): List<CompletedSessionSegment> {
        active?.let { current ->
            val endMs = maxOf(current.lastActiveMs, nowMs)
            return splitAndBuildSegments(current, endMs)
        }
        pausedSession?.let { paused ->
            return splitAndBuildSegments(paused, paused.lastActiveMs)
        }
        return emptyList()
    }

    fun getCurrentContinuousMs(nowMs: Long): Long {
        if (active == null || continuousStartMs == 0L) return 0L
        return (nowMs - continuousStartMs).coerceAtLeast(0L)
    }

    /**
     * Check elapsed duration of any active session today (used for live UI ring & widget).
     */
    fun getActiveElapsedMs(nowMs: Long): Long {
        val current = active ?: return 0L
        return (nowMs - current.startTimeMs).coerceAtLeast(0L)
    }

    private fun pauseCurrent(timestampMs: Long) {
        val current = active ?: return
        current.lastActiveMs = maxOf(current.lastActiveMs, timestampMs)
        pausedSession = current
        active = null
    }

    private fun maybeCountSwipe(
        session: OpenSession,
        isNewVideoSwipe: Boolean,
        timestampMs: Long,
        scrollPosition: Int,
        scrollY: Int,
        scrollDeltaY: Int
    ): Boolean {
        if (!isNewVideoSwipe) return false
        val scrollYChanged = scrollY >= 0 && session.lastScrollY >= 0 && kotlin.math.abs(scrollY - session.lastScrollY) >= 180
        val largeVerticalDelta = kotlin.math.abs(scrollDeltaY) >= 200
        // Deduplicate repeated adapter indices ONLY when neither scrollY nor a large vertical delta moved.
        // YouTube Shorts full-screen snapped pagers often keep reporting index=0 while scrolling vertically.
        if (scrollPosition >= 0 && scrollPosition == session.lastScrollPosition && !scrollYChanged && !largeVerticalDelta) {
            return false
        }
        // Cooldown prevents double counting bounce/overscroll events from one swipe gesture.
        if (timestampMs - session.lastSwipeMs < swipeDebounceMs) {
            return false
        }
        session.videoCount += 1
        session.lastSwipeMs = timestampMs
        if (scrollPosition >= 0) {
            session.lastScrollPosition = scrollPosition
        }
        if (scrollY >= 0) {
            session.lastScrollY = scrollY
        }
        return true
    }

    private fun currentOutcome(
        flushed: List<CompletedSessionSegment>,
        nowMs: Long,
        swipeCounted: Boolean
    ): UpdateOutcome {
        val current = active
        return UpdateOutcome(
            flushedSegments = flushed,
            activeApp = current?.app,
            activeSessionStartMs = current?.startTimeMs ?: 0L,
            activeVideos = current?.videoCount ?: 0,
            continuousDurationMs = getCurrentContinuousMs(nowMs),
            swipeCounted = swipeCounted
        )
    }

    /**
     * Split a session cleanly across local midnight boundaries so every calendar day receives
     * exact duration and proportional video count.
     */
    private fun splitAndBuildSegments(
        session: OpenSession,
        endTimeMs: Long
    ): List<CompletedSessionSegment> {
        val safeEnd = maxOf(endTimeMs, session.startTimeMs)
        val totalDuration = safeEnd - session.startTimeMs
        if (totalDuration < minValidSessionMs) return emptyList()

        val zone = session.lastZoneId
        val result = mutableListOf<CompletedSessionSegment>()
        var cursorStart = session.startTimeMs
        var remainingVideos = session.videoCount.coerceAtLeast(1)

        while (cursorStart < safeEnd) {
            val startZdt = Instant.ofEpochMilli(cursorStart).atZone(zone)
            val nextMidnightMs = startZdt.toLocalDate()
                .plusDays(1)
                .atStartOfDay(zone)
                .toInstant()
                .toEpochMilli()

            val segmentEnd = minOf(safeEnd, nextMidnightMs)
            val segmentDuration = segmentEnd - cursorStart
            if (segmentDuration > 0L) {
                val isLastSegment = segmentEnd >= safeEnd
                val videosForSegment = if (isLastSegment) {
                    remainingVideos.coerceAtLeast(1)
                } else {
                    val share = ((segmentDuration.toDouble() / totalDuration.toDouble()) * session.videoCount)
                        .toInt()
                        .coerceIn(1, (remainingVideos - 1).coerceAtLeast(1))
                    remainingVideos = (remainingVideos - share).coerceAtLeast(1)
                    share
                }

                result += CompletedSessionSegment(
                    app = session.app,
                    startTimeMillis = cursorStart,
                    endTimeMillis = segmentEnd,
                    durationMillis = segmentDuration,
                    videoCount = videosForSegment,
                    dateKey = DATE_FORMATTER.format(startZdt.toLocalDate()),
                    hourOfDay = startZdt.hour,
                    timezoneId = zone.id
                )
            }
            if (segmentEnd <= cursorStart) break // Guard against DST edge cases
            cursorStart = segmentEnd
        }

        return result
    }

    companion object {
        val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    }
}
