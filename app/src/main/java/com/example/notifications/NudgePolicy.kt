package com.example.notifications

import com.example.data.prefs.UserPreferences
import com.example.tracking.TrackedApp
import com.example.util.TimeFormatters

enum class NudgeDecision {
    NONE,
    WARNING_80,
    LIMIT_100,
    OVER_LIMIT_ESCALATION
}

data class NudgeMessage(
    val title: String,
    val body: String
)

/**
 * Pure policy engine for smart escalating nudges and snooze/mute suppression.
 * Kept Android-free so every branch is cleanly unit-testable.
 */
object NudgePolicy {
    const val OVER_LIMIT_ESCALATION_INTERVAL_MS = 10L * 60_000L
    const val SNOOZE_SHORT_MINUTES = 10
    const val SNOOZE_LONG_MINUTES = 30

    fun isSuppressed(prefs: UserPreferences, todayKey: String, nowMs: Long): Boolean {
        if (prefs.nudgesMutedDate == todayKey) return true
        if (prefs.nudgesSnoozedUntilMs > nowMs) return true
        return false
    }

    fun evaluateDailyLimitNudge(
        prefs: UserPreferences,
        todayKey: String,
        totalTodayMillis: Long,
        nowMs: Long
    ): NudgeDecision {
        if (isSuppressed(prefs, todayKey, nowMs)) return NudgeDecision.NONE
        val limitMs = prefs.dailyLimitMinutes * 60_000L
        if (limitMs <= 0L) return NudgeDecision.NONE

        val ratio = totalTodayMillis.toDouble() / limitMs.toDouble()
        return when {
            ratio >= 1.0 && prefs.limit100NotifiedDate != todayKey -> {
                NudgeDecision.LIMIT_100
            }
            ratio >= 1.0 && prefs.escalatingNudgesEnabled -> {
                val lastAt = if (prefs.overLimitNudgeDate == todayKey) prefs.lastOverLimitNudgeMs else 0L
                if (nowMs - lastAt >= OVER_LIMIT_ESCALATION_INTERVAL_MS) {
                    NudgeDecision.OVER_LIMIT_ESCALATION
                } else {
                    NudgeDecision.NONE
                }
            }
            ratio >= 0.8 && prefs.limit80NotifiedDate != todayKey && prefs.limit100NotifiedDate != todayKey -> {
                NudgeDecision.WARNING_80
            }
            else -> NudgeDecision.NONE
        }
    }

    fun buildOverLimitMessage(
        totalMillis: Long,
        limitMinutes: Int,
        nudgeCount: Int
    ): NudgeMessage {
        val used = TimeFormatters.formatDurationShort(totalMillis)
        val overMs = (totalMillis - limitMinutes * 60_000L).coerceAtLeast(0L)
        val overText = TimeFormatters.formatDurationShort(overMs)
        return when {
            nudgeCount <= 1 -> NudgeMessage(
                title = "Daily scrolling goal reached",
                body = "You've spent $used on Reels & Shorts today (goal: ${limitMinutes}m). Ready to pause, or snooze if you need a few more minutes?"
            )
            nudgeCount == 2 -> NudgeMessage(
                title = "Still scrolling — $overText over goal",
                body = "Gentle check-in #2: you're at $used today. Wrapping up after this video helps keep your streak alive."
            )
            else -> NudgeMessage(
                title = "Time to step away? ($overText over)",
                body = "Check-in #$nudgeCount: $used watched today. Putting the phone down for a quick reset usually feels much better than one more clip."
            )
        }
    }

    fun buildContinuousMessage(
        app: TrackedApp,
        continuousMinutes: Int,
        streakCount: Int
    ): NudgeMessage {
        return when {
            streakCount <= 1 -> NudgeMessage(
                title = "Quick breather?",
                body = "You've been scrolling ${app.displayName} for about $continuousMinutes minutes straight. Stretch your eyes or take a short pause."
            )
            streakCount == 2 -> NudgeMessage(
                title = "Still in ${app.displayName}",
                body = "That's around ${continuousMinutes * 2} minutes without a real break. Blink, look away for 20 seconds, or close the app."
            )
            else -> NudgeMessage(
                title = "Long session check-in",
                body = "You've been scrolling ${app.displayName} through $streakCount reminders. Need to snooze alerts, or call it a session?"
            )
        }
    }
}
