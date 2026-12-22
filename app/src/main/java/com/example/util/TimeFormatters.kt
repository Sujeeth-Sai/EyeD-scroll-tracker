package com.example.util

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeFormatters {

    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val DATE_SHORT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.getDefault())

    /**
     * Format duration concisely for cards and hero ring:
     * - < 60s: "42s"
     * - < 60m: "18m" or "18m 24s" when [showSecondsBelowHour] is true
     * - >= 60m: "1h 12m"
     */
    fun formatDurationShort(millis: Long, showSecondsBelowTenMin: Boolean = false): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            hours > 0L && minutes > 0L -> "${hours}h ${minutes}m"
            hours > 0L -> "${hours}h"
            minutes >= 10L -> "${minutes}m"
            minutes > 0L && showSecondsBelowTenMin && seconds > 0L -> "${minutes}m ${seconds}s"
            minutes > 0L -> "${minutes}m"
            seconds > 0L -> "${seconds}s"
            else -> "0m"
        }
    }

    /**
     * Format duration for hero ring centerpiece with crisp clarity (e.g. "24:10", "1h 08m").
     */
    fun formatDurationHero(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L

        return when {
            hours > 0L -> String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
            minutes > 0L -> String.format(Locale.getDefault(), "%dm %02ds", minutes, seconds)
            seconds > 0L -> "${seconds}s"
            else -> "0m"
        }
    }

    fun formatDurationSpoken(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return buildString {
            if (hours > 0) append("$hours ${if (hours == 1L) "hour" else "hours"} ")
            if (minutes > 0) append("$minutes ${if (minutes == 1L) "minute" else "minutes"} ")
            if (hours == 0L && minutes == 0L) append("$seconds ${if (seconds == 1L) "second" else "seconds"}")
        }.trim()
    }

    fun formatStartTime(epochMillis: Long, zoneId: String? = null): String {
        val zone = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zone)
        return zdt.format(TIME_FMT)
    }

    fun formatDateLabel(epochMillis: Long, zoneId: String? = null): String {
        val zone = zoneId?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zone)
        return zdt.format(DATE_SHORT_FMT)
    }
}
