package com.example

import com.example.data.db.SessionEntity
import com.example.data.repository.HistoryRange
import com.example.data.repository.SessionRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class HistoryAnalyticsTest {

    private fun session(
        id: Long,
        app: String,
        date: LocalDate,
        hour: Int,
        durationMinutes: Long,
        videos: Int
    ): SessionEntity {
        val start = date.atTime(hour, 10).atZone(ZoneId.of("UTC")).toInstant().toEpochMilli()
        val duration = durationMinutes * 60_000L
        return SessionEntity(
            id = id,
            app = app,
            startTimeMillis = start,
            endTimeMillis = start + duration,
            durationMillis = duration,
            videoCount = videos,
            dateKey = date.toString(),
            hourOfDay = hour,
            timezoneId = "UTC"
        )
    }

    @Test
    fun `percent comparison calculates decrease accurately and handles zero baseline`() {
        assertEquals(-18, SessionRepository.computePercentChange(82_000L, 100_000L))
        assertEquals(25, SessionRepository.computePercentChange(125_000L, 100_000L))
        assertNull(SessionRepository.computePercentChange(60_000L, 0L))
    }

    @Test
    fun `day summary splits Reels Shorts videos and computes average per video`() {
        val today = LocalDate.of(2026, 12, 22)
        val sessions = listOf(
            session(1, "REELS", today, 9, 10, 20),
            session(2, "SHORTS", today, 14, 5, 10)
        )
        val summary = SessionRepository.summarizeDay(today.toString(), sessions)
        assertEquals(15 * 60_000L, summary.totalMillis)
        assertEquals(10 * 60_000L, summary.reelsMillis)
        assertEquals(5 * 60_000L, summary.shortsMillis)
        assertEquals(30, summary.totalVideos)
        assertEquals(2, summary.sessionCount)
        assertEquals(10 * 60_000L, summary.longestSessionMillis)
        assertEquals(30_000L, summary.avgMillisPerVideo)
    }

    @Test
    fun `week history compares against previous week and filters by tapped bar`() {
        val anchor = LocalDate.of(2026, 12, 22) // Tuesday
        val sessions = listOf(
            // Current week: 82 minutes
            session(1, "REELS", LocalDate.of(2026, 12, 21), 10, 42, 40),
            session(2, "SHORTS", LocalDate.of(2026, 12, 22), 15, 40, 35),
            // Previous week: 100 minutes
            session(3, "REELS", LocalDate.of(2026, 12, 14), 10, 100, 90)
        )
        val history = SessionRepository.buildHistorySummary(sessions, HistoryRange.WEEK, anchor)
        assertEquals(82 * 60_000L, history.totalMillis)
        assertEquals(100 * 60_000L, history.previousTotalMillis)
        assertEquals(-18, history.percentChangeFromPrevious)

        val filtered = SessionRepository.filterSessionsByBar(
            sessions = history.sessions,
            range = HistoryRange.WEEK,
            barId = "2026-12-22",
            anchorDate = anchor
        )
        assertEquals(1, filtered.size)
        assertEquals("SHORTS", filtered.first().app)
    }
}
