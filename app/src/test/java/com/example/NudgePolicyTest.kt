package com.example

import com.example.data.prefs.UserPreferences
import com.example.notifications.NudgeDecision
import com.example.notifications.NudgePolicy
import com.example.tracking.TrackedApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NudgePolicyTest {

    private val today = "2026-12-22"

    @Test
    fun triggers80PercentWarningOnceBeforeLimit() {
        val prefs = UserPreferences(dailyLimitMinutes = 30)
        val at85Pct = 26 * 60_000L

        assertEquals(
            NudgeDecision.WARNING_80,
            NudgePolicy.evaluateDailyLimitNudge(prefs, today, at85Pct, nowMs = 1_000_000L)
        )

        val afterMarked = prefs.copy(limit80NotifiedDate = today)
        assertEquals(
            NudgeDecision.NONE,
            NudgePolicy.evaluateDailyLimitNudge(afterMarked, today, at85Pct, nowMs = 1_500_000L)
        )
    }

    @Test
    fun escalatesEvery10MinutesPastDailyLimitWhenEnabled() {
        val baseTime = 10_000_000L
        val prefs = UserPreferences(dailyLimitMinutes = 30, escalatingNudgesEnabled = true)
        val overLimitMs = 35 * 60_000L

        // First breach -> LIMIT_100
        assertEquals(
            NudgeDecision.LIMIT_100,
            NudgePolicy.evaluateDailyLimitNudge(prefs, today, overLimitMs, nowMs = baseTime)
        )

        val afterFirst = prefs.copy(
            limit100NotifiedDate = today,
            overLimitNudgeDate = today,
            overLimitNudgeCount = 1,
            lastOverLimitNudgeMs = baseTime
        )

        // 5 minutes later -> still in cooldown
        assertEquals(
            NudgeDecision.NONE,
            NudgePolicy.evaluateDailyLimitNudge(afterFirst, today, overLimitMs, nowMs = baseTime + 5 * 60_000L)
        )

        // 10 minutes later -> OVER_LIMIT_ESCALATION
        assertEquals(
            NudgeDecision.OVER_LIMIT_ESCALATION,
            NudgePolicy.evaluateDailyLimitNudge(afterFirst, today, overLimitMs, nowMs = baseTime + 10 * 60_000L)
        )

        // When escalation disabled -> NONE
        val noEsc = afterFirst.copy(escalatingNudgesEnabled = false)
        assertEquals(
            NudgeDecision.NONE,
            NudgePolicy.evaluateDailyLimitNudge(noEsc, today, overLimitMs, nowMs = baseTime + 20 * 60_000L)
        )
    }

    @Test
    fun snoozeAndDailyMuteSuppressAllNudges() {
        val now = 20_000_000L
        val snoozed = UserPreferences(
            dailyLimitMinutes = 30,
            nudgesSnoozedUntilMs = now + 10 * 60_000L
        )
        assertTrue(NudgePolicy.isSuppressed(snoozed, today, now))
        assertEquals(
            NudgeDecision.NONE,
            NudgePolicy.evaluateDailyLimitNudge(snoozed, today, 45 * 60_000L, now)
        )

        // After snooze expires
        val later = now + 11 * 60_000L
        assertFalse(NudgePolicy.isSuppressed(snoozed, today, later))
        assertEquals(
            NudgeDecision.LIMIT_100,
            NudgePolicy.evaluateDailyLimitNudge(snoozed, today, 45 * 60_000L, later)
        )

        // Daily mute suppresses even past snooze
        val muted = UserPreferences(dailyLimitMinutes = 30, nudgesMutedDate = today)
        assertTrue(NudgePolicy.isSuppressed(muted, today, later))
        assertEquals(
            NudgeDecision.NONE,
            NudgePolicy.evaluateDailyLimitNudge(muted, today, 45 * 60_000L, later)
        )
    }

    @Test
    fun buildsEscalatingSupportiveCopy() {
        val first = NudgePolicy.buildOverLimitMessage(45 * 60_000L, 45, 1)
        val second = NudgePolicy.buildOverLimitMessage(55 * 60_000L, 45, 2)
        val third = NudgePolicy.buildOverLimitMessage(65 * 60_000L, 45, 3)

        assertTrue(first.title.contains("goal reached", ignoreCase = true))
        assertTrue(second.body.contains("#2"))
        assertTrue(third.body.contains("#3"))

        val break1 = NudgePolicy.buildContinuousMessage(TrackedApp.SHORTS, 15, 1)
        val break2 = NudgePolicy.buildContinuousMessage(TrackedApp.REELS, 15, 2)
        assertTrue(break1.body.contains("Shorts"))
        assertTrue(break2.body.contains("30 minutes"))
    }
}
