package com.example.ui.screens.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingFlat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.db.SessionEntity
import com.example.data.repository.HistoryRange
import com.example.tracking.TrackedApp
import com.example.ui.HistoryUiState
import com.example.ui.components.AppBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.EyeDCard
import com.example.ui.components.StackedHistoryChart
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters
import kotlin.math.abs

@Composable
fun HistoryScreen(
    uiState: HistoryUiState,
    canShiftForward: Boolean,
    onSelectRange: (HistoryRange) -> Unit,
    onSelectAppFilter: (TrackedApp?) -> Unit,
    onShiftPeriod: (Int) -> Unit,
    onBarClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val haptics = LocalHapticFeedback.current
    val summary = uiState.summary

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .testTag("history_screen_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // Soft pill segmented toggle
            item {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_range_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HistoryRange.entries.forEach { range ->
                            val selected = uiState.range == range
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(50))
                                    .background(if (selected) ext.ctaPill else Color.Transparent)
                                    .clickable {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectRange(range)
                                    }
                                    .padding(vertical = 11.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = range.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = if (selected) ext.ctaPillText else ext.secondaryText
                                )
                            }
                        }
                    }
                }
            }

            // App filter pills (All / Reels / Shorts) synced with Today card taps
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_app_filter_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppFilterPill(
                        label = "All apps",
                        selected = uiState.selectedAppFilter == null,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAppFilter(null)
                        },
                        testTag = "history_filter_all"
                    )
                    AppFilterPill(
                        label = "Reels",
                        selected = uiState.selectedAppFilter == TrackedApp.REELS,
                        accent = ext.reels,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAppFilter(if (uiState.selectedAppFilter == TrackedApp.REELS) null else TrackedApp.REELS)
                        },
                        testTag = "history_filter_reels"
                    )
                    AppFilterPill(
                        label = "Shorts",
                        selected = uiState.selectedAppFilter == TrackedApp.SHORTS,
                        accent = ext.shorts,
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectAppFilter(if (uiState.selectedAppFilter == TrackedApp.SHORTS) null else TrackedApp.SHORTS)
                        },
                        testTag = "history_filter_shorts"
                    )
                }
            }

            // Atmospheric gradient summary card matching Today's editorial palette
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ext.heroTopStart, ext.heroWaveMid, ext.heroWaveStart),
                                start = Offset(0f, 0f),
                                end = Offset(900f, 700f)
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onShiftPeriod(-1) },
                                modifier = Modifier.testTag("history_prev_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                    contentDescription = "Previous ${uiState.range.label.lowercase()}",
                                    tint = Color.White
                                )
                            }
                            Text(
                                text = summary.periodTitle,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            IconButton(
                                onClick = { onShiftPeriod(1) },
                                enabled = canShiftForward,
                                modifier = Modifier.testTag("history_next_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = "Next ${uiState.range.label.lowercase()}",
                                    tint = if (canShiftForward) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = TimeFormatters.formatDurationShort(summary.totalMillis),
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = DisplayFontFamily),
                            color = Color.White
                        )
                        Spacer(Modifier.height(8.dp))

                        ComparisonGlassPill(
                            range = uiState.range,
                            percentChange = summary.percentChangeFromPrevious
                        )
                    }
                }
            }

            // Stacked chart card
            item {
                EyeDCard {
                    StackedHistoryChart(
                        bars = summary.bars,
                        selectedBarId = uiState.selectedBarId,
                        onBarClick = onBarClick
                    )
                }
            }

            // Sessions header + optional filter clear pill
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sessions (${uiState.filteredSessions.size})",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.selectedBarId != null) {
                        val selectedLabel = summary.bars.firstOrNull { it.id == uiState.selectedBarId }?.accessibilityLabel
                            ?: uiState.selectedBarId
                        Surface(
                            onClick = { onBarClick(uiState.selectedBarId) },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, ext.cardBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = selectedLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear filter",
                                    tint = ext.secondaryText,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.filteredSessions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarToday,
                        title = if (uiState.selectedBarId != null) {
                            "No sessions in this slot"
                        } else {
                            "No sessions recorded yet"
                        },
                        subtitle = "Scroll sessions will show up here as soon as EyeD detects time on Reels or Shorts."
                    )
                }
            } else {
                items(uiState.filteredSessions, key = { it.id }) { session ->
                    SessionRowCard(session = session)
                }
            }
        }
    }
}

@Composable
private fun ComparisonGlassPill(range: HistoryRange, percentChange: Int?) {
    val periodWord = when (range) {
        HistoryRange.DAY -> "yesterday"
        HistoryRange.WEEK -> "last week"
        HistoryRange.MONTH -> "last month"
    }

    val (icon, text) = when {
        percentChange == null -> Icons.Rounded.TrendingFlat to "No data from $periodWord to compare yet"
        percentChange < 0 -> Icons.Rounded.TrendingDown to "${abs(percentChange)}% less than $periodWord"
        percentChange > 0 -> Icons.Rounded.TrendingUp to "$percentChange% more than $periodWord"
        else -> Icons.Rounded.TrendingFlat to "About the same as $periodWord"
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = Color.White.copy(alpha = 0.22f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.36f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = Color.White
            )
        }
    }
}

@Composable
private fun SessionRowCard(session: SessionEntity) {
    val ext = EyeDTheme.colors
    val app = TrackedApp.fromName(session.app) ?: TrackedApp.REELS
    val timeText = TimeFormatters.formatStartTime(session.startTimeMillis, session.timezoneId)
    val dateText = TimeFormatters.formatDateLabel(session.startTimeMillis, session.timezoneId)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppBadge(app = app)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "$dateText · $timeText · ${session.videoCount} ${if (session.videoCount == 1) "video" else "videos"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.secondaryText
                )
            }
            Text(
                text = TimeFormatters.formatDurationShort(session.durationMillis, showSecondsBelowTenMin = true),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AppFilterPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = EyeDTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
        shape = RoundedCornerShape(50),
        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (selected) accent.copy(alpha = 0.5f) else ext.cardBorder.copy(alpha = 0.7f))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) accent else ext.secondaryText,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}
