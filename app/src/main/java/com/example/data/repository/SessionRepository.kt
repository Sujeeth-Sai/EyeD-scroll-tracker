package com.example.data.repository

import com.example.data.db.SessionDao
import com.example.data.db.SessionEntity
import com.example.tracking.CompletedSessionSegment
import com.example.tracking.TrackedApp
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class HourlyBucket(
    val hour: Int,
    val reelsMillis: Long,
    val shortsMillis: Long
) {
    val totalMillis: Long get() = reelsMillis + shortsMillis
}

data class DaySummary(
    val dateKey: String,
    val totalMillis: Long,
    val reelsMillis: Long,
    val shortsMillis: Long,
    val totalVideos: Int,
    val reelsVideos: Int,
    val shortsVideos: Int,
    val sessionCount: Int,
    val longestSessionMillis: Long,
    val avgMillisPerVideo: Long,
    val hourlyBuckets: List<HourlyBucket>,
    val sessions: List<SessionEntity>
)

enum class HistoryRange(val label: String) {
    DAY("Day"),
    WEEK("Week"),
    MONTH("Month")
}

data class HistoryBarBucket(
    val id: String,
    val label: String,
    val accessibilityLabel: String,
    val reelsMillis: Long,
    val shortsMillis: Long
) {
    val totalMillis: Long get() = reelsMillis + shortsMillis
}

data class HistorySummary(
    val range: HistoryRange,
    val periodTitle: String,
    val totalMillis: Long,
    val reelsMillis: Long,
    val shortsMillis: Long,
    val previousTotalMillis: Long,
    val percentChangeFromPrevious: Int?, // null if previous period had 0 tracked time
    val bars: List<HistoryBarBucket>,
    val sessions: List<SessionEntity>,
    val appFilter: TrackedApp? = null
)

enum class DayLimitStatus {
    NO_DATA,
    UNDER,
    NEAR,
    OVER
}

data class StreakDayDot(
    val dateKey: String,
    val shortLabel: String,
    val status: DayLimitStatus,
    val totalMillis: Long,
    val isToday: Boolean
)

data class StreakSummary(
    val currentStreakDays: Int,
    val bestStreakDays: Int,
    val hasRecordedHistory: Boolean,
    val last7Days: List<StreakDayDot>,
    val nextMilestoneDays: Int,
    val unlockedMilestones: List<Int>,
    val headline: String,
    val encouragement: String
)

class SessionRepository(private val sessionDao: SessionDao) {

    val allSessions: Flow<List<SessionEntity>> = sessionDao.observeAllSessions()

    fun observeSessionsForDate(dateKey: String): Flow<List<SessionEntity>> =
        sessionDao.observeSessionsForDate(dateKey)

    fun observeSessionsInRange(startDateKey: String, endDateKey: String): Flow<List<SessionEntity>> =
        sessionDao.observeSessionsInRange(startDateKey, endDateKey)

    suspend fun saveSegments(segments: List<CompletedSessionSegment>) {
        if (segments.isEmpty()) return
        val entities = segments.map { seg ->
            SessionEntity(
                app = seg.app.name,
                startTimeMillis = seg.startTimeMillis,
                endTimeMillis = seg.endTimeMillis,
                durationMillis = seg.durationMillis,
                videoCount = seg.videoCount,
                dateKey = seg.dateKey,
                hourOfDay = seg.hourOfDay,
                timezoneId = seg.timezoneId
            )
        }
        sessionDao.insertSessions(entities)
    }

    suspend fun getTodayTotalsSnapshot(dateKey: String = todayDateKey()): Triple<Long, Long, Long> {
        val sessions = sessionDao.getSessionsForDateSnapshot(dateKey)
        val reels = sessions.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis }
        val shorts = sessions.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
        return Triple(reels + shorts, reels, shorts)
    }

    suspend fun buildCsvExport(): String {
        val sessions = sessionDao.getAllSessionsForExport()
        val sb = StringBuilder()
        sb.appendLine("id,app,date,hour_of_day,start_iso,end_iso,duration_seconds,videos_watched,timezone")
        val isoFormatter = DateTimeFormatter.ISO_OFFSET_DATE_TIME
        for (s in sessions) {
            val zone = runCatching { ZoneId.of(s.timezoneId) }.getOrDefault(ZoneId.systemDefault())
            val startIso = Instant.ofEpochMilli(s.startTimeMillis).atZone(zone).format(isoFormatter)
            val endIso = Instant.ofEpochMilli(s.endTimeMillis).atZone(zone).format(isoFormatter)
            val durationSeconds = s.durationMillis / 1000L
            sb.appendLine(
                listOf(
                    s.id.toString(),
                    csvEscape(s.app),
                    csvEscape(s.dateKey),
                    s.hourOfDay.toString(),
                    csvEscape(startIso),
                    csvEscape(endIso),
                    durationSeconds.toString(),
                    s.videoCount.toString(),
                    csvEscape(s.timezoneId)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun deleteAllData() {
        sessionDao.deleteAllSessions()
    }

    companion object {
        private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun todayDateKey(zone: ZoneId = ZoneId.systemDefault()): String =
            DATE_FMT.format(LocalDate.now(zone))

        fun summarizeDay(dateKey: String, sessions: List<SessionEntity>): DaySummary {
            val reelsSessions = sessions.filter { it.app == TrackedApp.REELS.name }
            val shortsSessions = sessions.filter { it.app == TrackedApp.SHORTS.name }
            val reelsMillis = reelsSessions.sumOf { it.durationMillis }
            val shortsMillis = shortsSessions.sumOf { it.durationMillis }
            val totalMillis = reelsMillis + shortsMillis
            val reelsVideos = reelsSessions.sumOf { it.videoCount }
            val shortsVideos = shortsSessions.sumOf { it.videoCount }
            val totalVideos = reelsVideos + shortsVideos
            val longest = sessions.maxOfOrNull { it.durationMillis } ?: 0L
            val avgPerVideo = if (totalVideos > 0) totalMillis / totalVideos else 0L

            val reelsByHour = LongArray(24)
            val shortsByHour = LongArray(24)
            for (s in sessions) {
                val h = s.hourOfDay.coerceIn(0, 23)
                if (s.app == TrackedApp.REELS.name) {
                    reelsByHour[h] += s.durationMillis
                } else {
                    shortsByHour[h] += s.durationMillis
                }
            }
            val hourly = (0..23).map { hour ->
                HourlyBucket(hour = hour, reelsMillis = reelsByHour[hour], shortsMillis = shortsByHour[hour])
            }

            return DaySummary(
                dateKey = dateKey,
                totalMillis = totalMillis,
                reelsMillis = reelsMillis,
                shortsMillis = shortsMillis,
                totalVideos = totalVideos,
                reelsVideos = reelsVideos,
                shortsVideos = shortsVideos,
                sessionCount = sessions.size,
                longestSessionMillis = longest,
                avgMillisPerVideo = avgPerVideo,
                hourlyBuckets = hourly,
                sessions = sessions.sortedByDescending { it.startTimeMillis }
            )
        }

        fun buildHistorySummary(
            allSessions: List<SessionEntity>,
            range: HistoryRange,
            anchorDate: LocalDate,
            appFilter: TrackedApp? = null
        ): HistorySummary {
            val scoped = if (appFilter == null) {
                allSessions
            } else {
                allSessions.filter { it.app == appFilter.name }
            }
            val grouped = scoped.groupBy { it.dateKey }
            val raw = when (range) {
                HistoryRange.DAY -> buildDayHistory(grouped, anchorDate)
                HistoryRange.WEEK -> buildWeekHistory(grouped, anchorDate)
                HistoryRange.MONTH -> buildMonthHistory(grouped, anchorDate)
            }
            return raw.copy(appFilter = appFilter)
        }

        fun computeStreakSummary(
            allSessions: List<SessionEntity>,
            dailyLimitMinutes: Int,
            today: LocalDate = LocalDate.now()
        ): StreakSummary {
            val milestones = listOf(1, 3, 7, 14, 30)
            val limitMs = dailyLimitMinutes.coerceAtLeast(1) * 60_000L
            val totalsByDate = allSessions
                .groupBy { it.dateKey }
                .mapValues { (_, list) -> list.sumOf { it.durationMillis } }

            val firstDate = totalsByDate.keys
                .mapNotNull { runCatching { LocalDate.parse(it, DATE_FMT) }.getOrNull() }
                .minOrNull()

            if (firstDate == null || firstDate.isAfter(today)) {
                val emptyDots = (6L downTo 0L).map { offset ->
                    val day = today.minusDays(offset)
                    StreakDayDot(
                        dateKey = DATE_FMT.format(day),
                        shortLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                        status = DayLimitStatus.NO_DATA,
                        totalMillis = 0L,
                        isToday = day == today
                    )
                }
                return StreakSummary(
                    currentStreakDays = 0,
                    bestStreakDays = 0,
                    hasRecordedHistory = false,
                    last7Days = emptyDots,
                    nextMilestoneDays = 1,
                    unlockedMilestones = emptyList(),
                    headline = "Ready for Day 1",
                    encouragement = "Stay under ${dailyLimitMinutes}m today to unlock your first mindful day."
                )
            }

            fun statusFor(day: LocalDate): DayLimitStatus {
                if (day.isBefore(firstDate) || day.isAfter(today)) return DayLimitStatus.NO_DATA
                val total = totalsByDate[DATE_FMT.format(day)] ?: 0L
                return when {
                    total > limitMs -> DayLimitStatus.OVER
                    total >= (limitMs * 0.8) -> DayLimitStatus.NEAR
                    else -> DayLimitStatus.UNDER
                }
            }

            // Current consecutive run ending today
            var currentStreak = 0
            var cursor = today
            while (!cursor.isBefore(firstDate)) {
                val status = statusFor(cursor)
                if (status == DayLimitStatus.UNDER || status == DayLimitStatus.NEAR) {
                    currentStreak++
                    cursor = cursor.minusDays(1)
                } else {
                    break
                }
            }

            // Best consecutive run from firstDate through today
            var bestStreak = 0
            var running = 0
            var scan: LocalDate = firstDate
            while (!scan.isAfter(today)) {
                val status = statusFor(scan)
                if (status == DayLimitStatus.UNDER || status == DayLimitStatus.NEAR) {
                    running++
                    if (running > bestStreak) bestStreak = running
                } else {
                    running = 0
                }
                scan = scan.plusDays(1)
            }

            val last7Dots = (6L downTo 0L).map { offset ->
                val day = today.minusDays(offset)
                val key = DATE_FMT.format(day)
                StreakDayDot(
                    dateKey = key,
                    shortLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()),
                    status = statusFor(day),
                    totalMillis = totalsByDate[key] ?: 0L,
                    isToday = day == today
                )
            }

            val unlocked = milestones.filter { bestStreak >= it }
            val nextTarget = milestones.firstOrNull { currentStreak < it } ?: 30
            val todayStatus = statusFor(today)

            val headline = when {
                currentStreak == 0 -> "Fresh reset tomorrow"
                currentStreak == 1 -> "1 day under your goal"
                else -> "$currentStreak days under your goal"
            }

            val encouragement = when {
                todayStatus == DayLimitStatus.OVER -> "Over ${dailyLimitMinutes}m today — no stress, tomorrow starts a new streak."
                currentStreak >= 30 -> "Incredible rhythm. You've built a steady mindful habit."
                currentStreak >= nextTarget -> "Milestone reached! Keep going gently at your own pace."
                else -> {
                    val remaining = (nextTarget - currentStreak).coerceAtLeast(1)
                    "$remaining more ${if (remaining == 1) "day" else "days"} to reach your $nextTarget-day milestone."
                }
            }

            return StreakSummary(
                currentStreakDays = currentStreak,
                bestStreakDays = bestStreak,
                hasRecordedHistory = true,
                last7Days = last7Dots,
                nextMilestoneDays = nextTarget,
                unlockedMilestones = unlocked,
                headline = headline,
                encouragement = encouragement
            )
        }

        private fun buildDayHistory(
            grouped: Map<String, List<SessionEntity>>,
            date: LocalDate
        ): HistorySummary {
            val key = DATE_FMT.format(date)
            val prevKey = DATE_FMT.format(date.minusDays(1))
            val currentSessions = grouped[key].orEmpty().sortedByDescending { it.startTimeMillis }
            val prevTotal = grouped[prevKey].orEmpty().sumOf { it.durationMillis }
            val reelsTotal = currentSessions.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis }
            val shortsTotal = currentSessions.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
            val total = reelsTotal + shortsTotal

            // Group day into 6 four-hour blocks for clean, tappable stacked bars
            val blocks = listOf(0..3, 4..7, 8..11, 12..15, 16..19, 20..23)
            val bars = blocks.map { hourRange ->
                val inBlock = currentSessions.filter { it.hourOfDay in hourRange }
                val label = "${hourRange.first}h"
                HistoryBarBucket(
                    id = "${hourRange.first}-${hourRange.last}",
                    label = label,
                    accessibilityLabel = "${hourRange.first}:00 to ${hourRange.last}:59",
                    reelsMillis = inBlock.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis },
                    shortsMillis = inBlock.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
                )
            }

            val title = when (date) {
                LocalDate.now() -> "Today"
                LocalDate.now().minusDays(1) -> "Yesterday"
                else -> date.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
            }

            return HistorySummary(
                range = HistoryRange.DAY,
                periodTitle = title,
                totalMillis = total,
                reelsMillis = reelsTotal,
                shortsMillis = shortsTotal,
                previousTotalMillis = prevTotal,
                percentChangeFromPrevious = computePercentChange(total, prevTotal),
                bars = bars,
                sessions = currentSessions
            )
        }

        private fun buildWeekHistory(
            grouped: Map<String, List<SessionEntity>>,
            anchorDate: LocalDate
        ): HistorySummary {
            val startOfWeek = anchorDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val endOfWeek = startOfWeek.plusDays(6)
            val prevStart = startOfWeek.minusWeeks(1)

            val currentDays = (0L..6L).map { startOfWeek.plusDays(it) }
            val prevDays = (0L..6L).map { prevStart.plusDays(it) }

            val currentSessions = currentDays.flatMap { grouped[DATE_FMT.format(it)].orEmpty() }
                .sortedByDescending { it.startTimeMillis }
            val prevTotal = prevDays.flatMap { grouped[DATE_FMT.format(it)].orEmpty() }
                .sumOf { it.durationMillis }

            val reelsTotal = currentSessions.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis }
            val shortsTotal = currentSessions.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
            val total = reelsTotal + shortsTotal

            val bars = currentDays.map { day ->
                val key = DATE_FMT.format(day)
                val dayList = grouped[key].orEmpty()
                val shortLabel = day.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault())
                val fullLabel = day.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.getDefault()))
                HistoryBarBucket(
                    id = key,
                    label = shortLabel,
                    accessibilityLabel = fullLabel,
                    reelsMillis = dayList.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis },
                    shortsMillis = dayList.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
                )
            }

            val fmt = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())
            val title = "${startOfWeek.format(fmt)} – ${endOfWeek.format(fmt)}"

            return HistorySummary(
                range = HistoryRange.WEEK,
                periodTitle = title,
                totalMillis = total,
                reelsMillis = reelsTotal,
                shortsMillis = shortsTotal,
                previousTotalMillis = prevTotal,
                percentChangeFromPrevious = computePercentChange(total, prevTotal),
                bars = bars,
                sessions = currentSessions
            )
        }

        private fun buildMonthHistory(
            grouped: Map<String, List<SessionEntity>>,
            anchorDate: LocalDate
        ): HistorySummary {
            val month = YearMonth.from(anchorDate)
            val prevMonth = month.minusMonths(1)

            val currentDays = (1..month.lengthOfMonth()).map { month.atDay(it) }
            val prevDays = (1..prevMonth.lengthOfMonth()).map { prevMonth.atDay(it) }

            val currentSessions = currentDays.flatMap { grouped[DATE_FMT.format(it)].orEmpty() }
                .sortedByDescending { it.startTimeMillis }
            val prevTotal = prevDays.flatMap { grouped[DATE_FMT.format(it)].orEmpty() }
                .sumOf { it.durationMillis }

            val reelsTotal = currentSessions.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis }
            val shortsTotal = currentSessions.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
            val total = reelsTotal + shortsTotal

            // Group month into weekly chunks (W1..W5) for clean readable bars
            val chunks = currentDays.chunked(7)
            val bars = chunks.mapIndexed { idx, daysInChunk ->
                val chunkList = daysInChunk.flatMap { grouped[DATE_FMT.format(it)].orEmpty() }
                val firstDay = daysInChunk.first().dayOfMonth
                val lastDay = daysInChunk.last().dayOfMonth
                HistoryBarBucket(
                    id = "W${idx + 1}",
                    label = "W${idx + 1}",
                    accessibilityLabel = "${month.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())} $firstDay to $lastDay",
                    reelsMillis = chunkList.filter { it.app == TrackedApp.REELS.name }.sumOf { it.durationMillis },
                    shortsMillis = chunkList.filter { it.app == TrackedApp.SHORTS.name }.sumOf { it.durationMillis }
                )
            }

            val title = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))

            return HistorySummary(
                range = HistoryRange.MONTH,
                periodTitle = title,
                totalMillis = total,
                reelsMillis = reelsTotal,
                shortsMillis = shortsTotal,
                previousTotalMillis = prevTotal,
                percentChangeFromPrevious = computePercentChange(total, prevTotal),
                bars = bars,
                sessions = currentSessions
            )
        }

        fun filterSessionsByBar(
            sessions: List<SessionEntity>,
            range: HistoryRange,
            barId: String?,
            anchorDate: LocalDate
        ): List<SessionEntity> {
            if (barId == null) return sessions
            return when (range) {
                HistoryRange.DAY -> {
                    val parts = barId.split("-")
                    val startH = parts.getOrNull(0)?.toIntOrNull() ?: return sessions
                    val endH = parts.getOrNull(1)?.toIntOrNull() ?: return sessions
                    sessions.filter { it.hourOfDay in startH..endH }
                }
                HistoryRange.WEEK -> sessions.filter { it.dateKey == barId }
                HistoryRange.MONTH -> {
                    val weekNum = barId.removePrefix("W").toIntOrNull() ?: return sessions
                    val month = YearMonth.from(anchorDate)
                    val chunks = (1..month.lengthOfMonth()).map { DATE_FMT.format(month.atDay(it)) }.chunked(7)
                    val keys = chunks.getOrNull(weekNum - 1)?.toSet() ?: return sessions
                    sessions.filter { it.dateKey in keys }
                }
            }
        }

        fun computePercentChange(current: Long, previous: Long): Int? {
            if (previous <= 0L) return null
            val delta = ((current - previous).toDouble() / previous.toDouble()) * 100.0
            return kotlin.math.round(delta).toInt()
        }

        private fun csvEscape(value: String): String {
            return if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
                "\"${value.replace("\"", "\"\"")}\""
            } else {
                value
            }
        }
    }
}
