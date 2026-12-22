package com.example

import com.example.tracking.DetectionResult
import com.example.tracking.SessionTracker
import com.example.tracking.TrackedApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SessionTrackerTest {

    private val utc: ZoneId = ZoneId.of("UTC")

    private fun ms(year: Int, month: Int, day: Int, hour: Int, min: Int, sec: Int = 0, zone: ZoneId = utc): Long =
        LocalDateTime.of(year, month, day, hour, min, sec).atZone(zone).toInstant().toEpochMilli()

    private fun active(app: TrackedApp, isSwipe: Boolean = false) = DetectionResult(
        detectedApp = app,
        isPlayerActive = true,
        isNewVideoSwipe = isSwipe,
        reason = "test active"
    )

    private val inactive = DetectionResult(
        detectedApp = null,
        isPlayerActive = false,
        isNewVideoSwipe = false,
        reason = "test inactive"
    )

    @Test
    fun `gap under 10 seconds merges into single session`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 10, 0, 0)

        tracker.onDetection(active(TrackedApp.REELS), t0)
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 5_000L, scrollPosition = 1)
        // Brief pause of 6 seconds (e.g., notification shade or accidental back tap)
        val pauseOutcome = tracker.onDetection(inactive, t0 + 10_000L)
        assertTrue(pauseOutcome.flushedSegments.isEmpty())

        // Return 6s later (< 10s merge gap)
        val resumeOutcome = tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 16_000L, scrollPosition = 2)
        assertTrue("Expected gap < 10s to merge instead of flushing", resumeOutcome.flushedSegments.isEmpty())
        assertEquals(3, resumeOutcome.activeVideos)

        val flushed = tracker.forceFlush(t0 + 30_000L)
        assertEquals(1, flushed.size)
        assertEquals(30_000L, flushed.first().durationMillis)
        assertEquals(3, flushed.first().videoCount)
    }

    @Test
    fun `gap of 10 seconds or more splits into two sessions`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 10, 0, 0)

        tracker.onDetection(active(TrackedApp.SHORTS), t0)
        tracker.onDetection(inactive, t0 + 12_000L)

        // Return exactly 10 seconds later (>= 10s threshold)
        val second = tracker.onDetection(active(TrackedApp.SHORTS), t0 + 22_000L)
        assertEquals(1, second.flushedSegments.size)
        assertEquals(12_000L, second.flushedSegments.first().durationMillis)

        val finalFlush = tracker.forceFlush(t0 + 37_000L)
        assertEquals(1, finalFlush.size)
        assertEquals(15_000L, finalFlush.first().durationMillis)
    }

    @Test
    fun `swipe counting deduplicates same index and debounce window`() {
        val tracker = SessionTracker(swipeDebounceMs = 450L, zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 14, 0, 0)

        // Initial video counts as 1
        tracker.onDetection(active(TrackedApp.REELS), t0, scrollPosition = 0)
        // Duplicate scroll event for same index 0 -> ignored
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 1_000L, scrollPosition = 0)
        assertEquals(1, tracker.activeVideoCount())

        // Genuine swipe to index 1 -> counted (2)
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 2_000L, scrollPosition = 1)
        assertEquals(2, tracker.activeVideoCount())

        // Too-fast bounce event to index 2 within 200ms -> debounced/ignored
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 2_200L, scrollPosition = 2)
        assertEquals(2, tracker.activeVideoCount())

        // Valid swipe after cooldown -> counted (3)
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 3_000L, scrollPosition = 2)
        assertEquals(3, tracker.activeVideoCount())
    }

    @Test
    fun `session crossing midnight splits cleanly across two dates`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val start = ms(2026, 12, 22, 23, 55, 0) // 5 min before midnight
        val end = ms(2026, 12, 23, 0, 5, 0)    // 5 min after midnight (10 min total)

        tracker.onDetection(active(TrackedApp.REELS), start, scrollPosition = 0)
        // 9 more swipes => 10 videos total
        for (i in 1..9) {
            tracker.onDetection(
                active(TrackedApp.REELS, isSwipe = true),
                start + i * 60_000L,
                scrollPosition = i
            )
        }

        val segments = tracker.forceFlush(end)
        assertEquals("Expected split into 2 calendar days", 2, segments.size)

        val day1 = segments[0]
        val day2 = segments[1]
        assertEquals("2026-12-22", day1.dateKey)
        assertEquals(23, day1.hourOfDay)
        assertEquals(5 * 60_000L, day1.durationMillis)

        assertEquals("2026-12-23", day2.dateKey)
        assertEquals(0, day2.hourOfDay)
        assertEquals(5 * 60_000L, day2.durationMillis)
        assertEquals(10, day1.videoCount + day2.videoCount)
    }

    @Test
    fun `switching directly from Reels to Shorts flushes Reels and starts Shorts`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 18, 0, 0)

        tracker.onDetection(active(TrackedApp.REELS), t0)
        val switchOutcome = tracker.onDetection(active(TrackedApp.SHORTS), t0 + 45_000L)
        assertEquals(1, switchOutcome.flushedSegments.size)
        assertEquals(TrackedApp.REELS, switchOutcome.flushedSegments.first().app)
        assertEquals(45_000L, switchOutcome.flushedSegments.first().durationMillis)
        assertEquals(TrackedApp.SHORTS, switchOutcome.activeApp)
    }

    @Test
    fun `continuous scrolling reminder triggers once per cycle and resets`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 20, 0, 0)
        val threshold = 15 * 60_000L

        tracker.onDetection(active(TrackedApp.SHORTS), t0)
        assertFalse(tracker.shouldFireContinuousReminder(t0 + 10 * 60_000L, threshold))
        assertTrue(tracker.shouldFireContinuousReminder(t0 + 15 * 60_000L, threshold))
        // Should not spam immediately after firing
        assertFalse(tracker.shouldFireContinuousReminder(t0 + 16 * 60_000L, threshold))

        // Reset cycle for another 15 min
        tracker.resetContinuousReminderCycle(t0 + 15 * 60_000L)
        assertFalse(tracker.shouldFireContinuousReminder(t0 + 25 * 60_000L, threshold))
        assertTrue(tracker.shouldFireContinuousReminder(t0 + 30 * 60_000L, threshold))
    }

    @Test
    fun `micro session under 1 second is discarded`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 12, 0, 0)
        tracker.onDetection(active(TrackedApp.REELS), t0)
        val flushed = tracker.forceFlush(t0 + 500L)
        assertTrue(flushed.isEmpty())
        assertNull(tracker.activeApp())
    }

    @Test
    fun `previewPendingSegments exposes paused session immediately without breaking merge window`() {
        val tracker = SessionTracker(zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 16, 0, 0)

        tracker.onDetection(active(TrackedApp.REELS), t0, scrollPosition = 0)
        tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 8_000L, scrollPosition = 1)
        tracker.onDetection(inactive, t0 + 15_000L)

        // Immediately visible before the 10-second merge timer expires
        val preview = tracker.previewPendingSegments(t0 + 16_000L)
        assertEquals(1, preview.size)
        assertEquals(15_000L, preview.first().durationMillis)
        assertEquals(2, preview.first().videoCount)

        // Still merges cleanly if user returns within 10 seconds
        val resumed = tracker.onDetection(active(TrackedApp.REELS, isSwipe = true), t0 + 20_000L, scrollPosition = 2)
        assertTrue(resumed.flushedSegments.isEmpty())
        assertEquals(3, resumed.activeVideos)
    }

    @Test
    fun `shorts swipes count when scrollY advances even if scrollPosition stays 0`() {
        val tracker = SessionTracker(swipeDebounceMs = 450L, zoneIdProvider = { utc })
        val t0 = ms(2026, 12, 22, 17, 0, 0)

        tracker.onDetection(active(TrackedApp.SHORTS), t0, scrollPosition = 0, scrollY = 0)
        assertEquals(1, tracker.activeVideoCount())

        // Same scrollPosition=0, same scrollY=0 -> deduplicated
        tracker.onDetection(active(TrackedApp.SHORTS, isSwipe = true), t0 + 2_000L, scrollPosition = 0, scrollY = 0)
        assertEquals(1, tracker.activeVideoCount())

        // Same scrollPosition=0, but scrollY jumped one full screen -> COUNTED (2)
        tracker.onDetection(active(TrackedApp.SHORTS, isSwipe = true), t0 + 4_000L, scrollPosition = 0, scrollY = 2340)
        assertEquals(2, tracker.activeVideoCount())

        // Next full screen swipe -> COUNTED (3)
        tracker.onDetection(active(TrackedApp.SHORTS, isSwipe = true), t0 + 7_000L, scrollPosition = 0, scrollY = 4680)
        assertEquals(3, tracker.activeVideoCount())
    }
}
