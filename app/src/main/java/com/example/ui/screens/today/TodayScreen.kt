package com.example.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.repository.DayLimitStatus
import com.example.data.repository.DaySummary
import com.example.data.repository.StreakDayDot
import com.example.data.repository.StreakSummary
import com.example.tracking.TrackedApp
import com.example.ui.components.EyeDCard
import com.example.ui.components.EyeDWordmark
import com.example.ui.components.HeroWellbeingCard
import com.example.ui.components.HourlyBarChart
import com.example.ui.components.ServiceWarningBanner
import com.example.ui.components.SquircleHeaderButton
import com.example.ui.components.StatTile
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters

@Composable
fun TodayScreen(
    summary: DaySummary,
    streakSummary: StreakSummary,
    dailyLimitMinutes: Int,
    averageDailyMillis: Long?,
    isTrackingActive: Boolean,
    isAccessibilityEnabled: Boolean,
    wasTrackingPreviouslyEnabled: Boolean,
    trackReelsEnabled: Boolean,
    trackShortsEnabled: Boolean,
    nudgesSnoozedUntilMs: Long,
    nudgesMutedToday: Boolean,
    onResumeNudges: () -> Unit,
    onOpenFixPermissions: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenHistoryFiltered: (TrackedApp) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val haptics = LocalHapticFeedback.current
    val nowMs = System.currentTimeMillis()
    val isSnoozed = nudgesSnoozedUntilMs > nowMs

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("today_screen_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 10.dp,
                bottom = 112.dp // Generous clearance for floating pill dock
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Header: EyeD wordmark on left, 2 squircle buttons on right
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EyeDWordmark()
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SquircleHeaderButton(
                            icon = Icons.Rounded.CalendarMonth,
                            contentDescriptionText = "Open History",
                            testTag = "header_history_button",
                            onClick = onOpenHistory
                        )
                        SquircleHeaderButton(
                            icon = Icons.Rounded.Shield,
                            contentDescriptionText = if (isTrackingActive) "Tracking active" else "Tracking off, tap to fix",
                            badgeColor = if (isTrackingActive) ext.limitUnder else ext.limitNear,
                            testTag = "tracking_status_chip",
                            onClick = onOpenFixPermissions
                        )
                    }
                }
            }

            // Compact warning banner if accessibility tracking is off or paused
            if (!isAccessibilityEnabled) {
                item {
                    val title = if (wasTrackingPreviouslyEnabled) {
                        "Tracking paused by Android"
                    } else {
                        "Tracking is turned off"
                    }
                    val message = if (wasTrackingPreviouslyEnabled) {
                        "Re-enable EyeD's accessibility service to keep counting Reels and Shorts."
                    } else {
                        "Enable Accessibility so EyeD can track Reels and Shorts privately on-device."
                    }
                    ServiceWarningBanner(
                        title = title,
                        message = message,
                        actionLabel = "Fix",
                        onFixClick = onOpenFixPermissions
                    )
                }
            }

            // Subtle snoozed / muted nudges indicator with one-tap resume
            if (nudgesMutedToday || isSnoozed) {
                item {
                    val subtitle = if (nudgesMutedToday) {
                        "Limit & break nudges are muted for today"
                    } else {
                        "Nudges snoozed until ${TimeFormatters.formatStartTime(nudgesSnoozedUntilMs)}"
                    }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("nudges_paused_banner"),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = ext.secondaryText,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onResumeNudges()
                                },
                                modifier = Modifier.testTag("resume_nudges_button")
                            ) {
                                Text("Resume", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Showstopper layered wavy gradient hero card + overlapping CTA pill
            item {
                HeroWellbeingCard(
                    summary = summary,
                    dailyLimitMinutes = dailyLimitMinutes,
                    averageDailyMillis = averageDailyMillis,
                    onSeeFullStats = onOpenHistory
                )
            }

            // Section header with "View all" link matching reference
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Breakdown",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenHistory) {
                        Text(
                            text = "View all",
                            style = MaterialTheme.typography.labelMedium.copy(
                                textDecoration = TextDecoration.Underline
                            ),
                            color = ext.secondaryText
                        )
                    }
                }
            }

            // Dreamy soft-tinted side-by-side Reels & Shorts cards (tappable to filter History)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    TintedPlatformCard(
                        title = "Reels",
                        accent = ext.reels,
                        tintStart = ext.reelsContainer,
                        tintEnd = MaterialTheme.colorScheme.surface,
                        icon = Icons.Rounded.PlayCircle,
                        durationMillis = summary.reelsMillis,
                        videoCount = summary.reelsVideos,
                        sharePercent = if (summary.totalMillis > 0L) {
                            ((summary.reelsMillis * 100L) / summary.totalMillis).toInt()
                        } else 0,
                        isPaused = !trackReelsEnabled,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenHistoryFiltered(TrackedApp.REELS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("today_reels_card")
                    )
                    TintedPlatformCard(
                        title = "Shorts",
                        accent = ext.shorts,
                        tintStart = ext.shortsContainer,
                        tintEnd = MaterialTheme.colorScheme.surface,
                        icon = Icons.Rounded.SmartDisplay,
                        durationMillis = summary.shortsMillis,
                        videoCount = summary.shortsVideos,
                        sharePercent = if (summary.totalMillis > 0L) {
                            ((summary.shortsMillis * 100L) / summary.totalMillis).toInt()
                        } else 0,
                        isPaused = !trackShortsEnabled,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenHistoryFiltered(TrackedApp.SHORTS)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("today_shorts_card")
                    )
                }
            }

            // Under-limit streak & gentle milestones card
            item {
                StreakMilestoneCard(streak = streakSummary)
            }

            // Compact stat row: sessions, longest session, average per video
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(
                        label = "Sessions",
                        value = summary.sessionCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Longest",
                        value = TimeFormatters.formatDurationShort(summary.longestSessionMillis),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Avg / video",
                        value = if (summary.totalVideos > 0) {
                            TimeFormatters.formatDurationShort(summary.avgMillisPerVideo)
                        } else "0s",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Hourly distribution card when user has scrolled today
            if (summary.totalMillis > 0L) {
                item {
                    EyeDCard {
                        HourlyBarChart(buckets = summary.hourlyBuckets)
                    }
                }
            }
        }
    }
}

@Composable
private fun TintedPlatformCard(
    title: String,
    accent: Color,
    tintStart: Color,
    tintEnd: Color,
    icon: ImageVector,
    durationMillis: Long,
    videoCount: Int,
    sharePercent: Int,
    isPaused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val spoken = if (isPaused) {
        "$title tracking is paused. Tap to view $title history."
    } else {
        "$title, ${TimeFormatters.formatDurationSpoken(durationMillis)}, $videoCount videos. Tap to filter History."
    }
    Surface(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = spoken },
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isPaused) 0.08f else 0.16f)),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            if (isPaused) MaterialTheme.colorScheme.surfaceVariant else tintStart,
                            tintEnd
                        )
                    )
                )
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isPaused) ext.secondaryText else accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (isPaused) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = "Paused",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = ext.secondaryText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                } else if (sharePercent > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "$sharePercent%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = ext.secondaryText
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = ext.secondaryText.copy(alpha = 0.7f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = TimeFormatters.formatDurationShort(durationMillis, showSecondsBelowTenMin = true),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "$videoCount ${if (videoCount == 1) "video" else "videos"}",
                style = MaterialTheme.typography.bodySmall,
                color = ext.secondaryText
            )
        }
    }
}

@Composable
private fun StreakMilestoneCard(streak: StreakSummary) {
    val ext = EyeDTheme.colors
    val milestones = listOf(1, 3, 7, 14, 30)

    EyeDCard(modifier = Modifier.testTag("today_streak_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (streak.currentStreakDays > 0) ext.limitUnderContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (streak.currentStreakDays > 0) {
                            Icons.Rounded.LocalFireDepartment
                        } else {
                            Icons.Rounded.EmojiEvents
                        },
                        contentDescription = null,
                        tint = if (streak.currentStreakDays > 0) ext.limitUnder else ext.secondaryText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = streak.headline,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = streak.encouragement,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.secondaryText
                    )
                }
            }
            if (streak.bestStreakDays > 0) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "Best ${streak.bestStreakDays}d",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // 7-day calm rhythm strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            streak.last7Days.forEach { dot ->
                DayStatusDotCell(dot = dot)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Gentle milestones strip (1d / 3d / 7d / 14d / 30d)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            milestones.forEach { target ->
                val unlocked = target in streak.unlockedMilestones
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(50),
                    color = if (unlocked) ext.limitUnderContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    border = BorderStroke(
                        1.dp,
                        if (unlocked) ext.limitUnder.copy(alpha = 0.4f) else ext.cardBorder.copy(alpha = 0.4f)
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${target}d",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (unlocked) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (unlocked) ext.limitUnder else ext.secondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayStatusDotCell(dot: StreakDayDot) {
    val ext = EyeDTheme.colors
    val (bg, symbol, spokenState) = when (dot.status) {
        DayLimitStatus.UNDER -> Triple(ext.limitUnder, "✓", "under limit")
        DayLimitStatus.NEAR -> Triple(ext.limitNear, "•", "near limit")
        DayLimitStatus.OVER -> Triple(ext.limitOver, "!", "over limit")
        DayLimitStatus.NO_DATA -> Triple(MaterialTheme.colorScheme.surfaceVariant, "", "no data")
    }
    val textColor = if (dot.status == DayLimitStatus.NO_DATA) ext.secondaryText else Color.White

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.semantics {
            contentDescription = "${dot.shortLabel}: $spokenState"
        }
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(bg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = symbol,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = dot.shortLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (dot.isToday) FontWeight.Bold else FontWeight.Normal
            ),
            color = if (dot.isToday) MaterialTheme.colorScheme.onSurface else ext.secondaryText
        )
    }
}
