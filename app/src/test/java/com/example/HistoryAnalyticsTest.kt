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

    @Test
    fun `history app filter scopes totals bars and comparison percentage`() {
        val anchor = LocalDate.of(2026, 12, 22)
        val sessions = listOf(
            session(1, "REELS", LocalDate.of(2026, 12, 21), 10, 30, 20),
            session(2, "SHORTS", LocalDate.of(2026, 12, 22), 15, 20, 15),
            session(3, "REELS", LocalDate.of(2026, 12, 14), 10, 60, 45)
        )

        val reelsOnly = SessionRepository.buildHistorySummary(
            allSessions = sessions,
            range = HistoryRange.WEEK,
            anchorDate = anchor,
            appFilter = com.example.tracking.TrackedApp.REELS
        )
        assertEquals(30 * 60_000L, reelsOnly.totalMillis)
        assertEquals(0L, reelsOnly.shortsMillis)
        assertEquals(-50, reelsOnly.percentChangeFromPrevious)
        assertEquals(1, reelsOnly.sessions.size)
    }

    @Test
    fun `streak summary tracks consecutive under-limit days milestones and resets when over`() {
        val today = LocalDate.of(2026, 12, 22)

        // Empty history -> honest 0-day ready state
        val empty = SessionRepository.computeStreakSummary(emptyList(), dailyLimitMinutes = 45, today = today)
        assertEquals(0, empty.currentStreakDays)
        assertEquals(false, empty.hasRecordedHistory)
        assertEquals(7, empty.last7Days.size)

        // 4 consecutive days under/near limit (day 2 has 0 sessions -> counts as mindful day)
        val underStreak = listOf(
            session(1, "REELS", today.minusDays(3), 10, 20, 15),
            session(2, "SHORTS", today.minusDays(1), 18, 40, 25), // 40/45 near limit, still counts!
            session(3, "REELS", today, 12, 15, 10)
        )
        val streak = SessionRepository.computeStreakSummary(underStreak, dailyLimitMinutes = 45, today = today)
        assertEquals(4, streak.currentStreakDays)
        assertEquals(4, streak.bestStreakDays)
        assertEquals(listOf(1, 3), streak.unlockedMilestones)
        assertEquals(7, streak.nextMilestoneDays)
        assertEquals(com.example.data.repository.DayLimitStatus.NEAR, streak.last7Days[5].status)
        assertEquals(com.example.data.repository.DayLimitStatus.UNDER, streak.last7Days[6].status)

        // Going over limit today resets current streak to 0 while keeping bestStreakDays = 3
        val overToday = underStreak + session(4, "SHORTS", today, 19, 40, 30)
        val broken = SessionRepository.computeStreakSummary(overToday, dailyLimitMinutes = 45, today = today)
        assertEquals(0, broken.currentStreakDays)
        assertEquals(3, broken.bestStreakDays)
        assertEquals(com.example.data.repository.DayLimitStatus.OVER, broken.last7Days[6].status)
    }
}
