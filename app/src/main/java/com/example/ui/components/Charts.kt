package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.repository.HistoryBarBucket
import com.example.data.repository.HourlyBucket
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters

@Composable
fun HourlyBarChart(
    buckets: List<HourlyBucket>,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val maxVal = remember(buckets) { buckets.maxOfOrNull { it.totalMillis }?.coerceAtLeast(60_000L) ?: 60_000L }
    var selectedHour by remember { mutableStateOf<Int?>(null) }
    val selectedBucket = selectedHour?.let { h -> buckets.firstOrNull { it.hour == h } }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "When you scrolled",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selectedBucket != null && selectedBucket.totalMillis > 0L) {
                Text(
                    text = "${selectedBucket.hour}:00 · ${TimeFormatters.formatDurationShort(selectedBucket.totalMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    LegendDot(color = ext.reels, label = "Reels")
                    LegendDot(color = ext.shorts, label = "Shorts")
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val reelsColor = ext.reels
        val shortsColor = ext.shorts

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            buckets.forEach { bucket ->
                val targetRatio = (bucket.totalMillis.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(550, easing = FastOutSlowInEasing),
                    label = "hour_${bucket.hour}"
                )
                val reelsFraction = if (bucket.totalMillis > 0L) {
                    bucket.reelsMillis.toFloat() / bucket.totalMillis.toFloat()
                } else 0f
                val isSelected = selectedHour == bucket.hour

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable {
                            selectedHour = if (isSelected) null else bucket.hour
                        }
                        .semantics {
                            contentDescription = "${bucket.hour}:00, ${TimeFormatters.formatDurationSpoken(bucket.totalMillis)}"
                        },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val barW = size.width.coerceAtLeast(3.dp.toPx())
                        val maxH = size.height
                        // Subtle baseline slot
                        drawRoundRect(
                            color = if (isSelected) trackColor else trackColor.copy(alpha = 0.45f),
                            topLeft = Offset(0f, maxH - 3.dp.toPx()),
                            size = Size(barW, 3.dp.toPx()),
                            cornerRadius = CornerRadius(3.dp.toPx())
                        )
                        if (animatedRatio > 0.01f) {
                            val totalH = (maxH * animatedRatio).coerceAtLeast(6.dp.toPx())
                            val reelsH = totalH * reelsFraction
                            val shortsH = totalH - reelsH
                            val topY = maxH - totalH

                            if (shortsH > 0f) {
                                drawRoundRect(
                                    color = if (selectedHour == null || isSelected) shortsColor else shortsColor.copy(alpha = 0.35f),
                                    topLeft = Offset(0f, topY),
                                    size = Size(barW, shortsH),
                                    cornerRadius = CornerRadius(3.dp.toPx())
                                )
                            }
                            if (reelsH > 0f) {
                                drawRoundRect(
                                    color = if (selectedHour == null || isSelected) reelsColor else reelsColor.copy(alpha = 0.35f),
                                    topLeft = Offset(0f, topY + shortsH),
                                    size = Size(barW, reelsH),
                                    cornerRadius = CornerRadius(3.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            listOf("12a", "6a", "12p", "6p", "11p").forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.secondaryText
                )
            }
        }
    }
}

@Composable
fun StackedHistoryChart(
    bars: List<HistoryBarBucket>,
    selectedBarId: String?,
    onBarClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val haptics = LocalHapticFeedback.current
    val maxVal = remember(bars) { bars.maxOfOrNull { it.totalMillis }?.coerceAtLeast(60_000L) ?: 60_000L }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedBarId != null) "Tap selected bar to clear filter" else "Tap a bar to filter sessions",
                style = MaterialTheme.typography.labelMedium,
                color = ext.secondaryText
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                LegendDot(color = ext.reels, label = "Reels")
                LegendDot(color = ext.shorts, label = "Shorts")
            }
        }
        Spacer(Modifier.height(14.dp))

        val reelsColor = ext.reels
        val shortsColor = ext.shorts
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        val maxMinutesLabel = TimeFormatters.formatDurationShort(maxVal)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Text(
                text = "peak $maxMinutesLabel",
                style = MaterialTheme.typography.labelSmall,
                color = ext.secondaryText.copy(alpha = 0.8f)
            )
        }
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            bars.forEach { bar ->
                val isSelected = selectedBarId == bar.id
                val dimmed = selectedBarId != null && !isSelected
                val targetRatio = (bar.totalMillis.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(550, easing = FastOutSlowInEasing),
                    label = "hist_${bar.id}"
                )
                val reelsFraction = if (bar.totalMillis > 0L) {
                    bar.reelsMillis.toFloat() / bar.totalMillis.toFloat()
                } else 0f

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.surfaceVariant else androidx.compose.ui.graphics.Color.Transparent)
                        .clickable {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onBarClick(bar.id)
                        }
                        .padding(horizontal = 4.dp, vertical = 4.dp)
                        .semantics {
                            contentDescription = "${bar.accessibilityLabel}: " +
                                "${TimeFormatters.formatDurationSpoken(bar.totalMillis)}, " +
                                "Reels ${TimeFormatters.formatDurationSpoken(bar.reelsMillis)}, " +
                                "Shorts ${TimeFormatters.formatDurationSpoken(bar.shortsMillis)}."
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom
                ) {
                    if (bar.totalMillis > 0L) {
                        Text(
                            text = TimeFormatters.formatDurationShort(bar.totalMillis),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (dimmed) ext.secondaryText.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(Modifier.height(4.dp))
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(0.74f),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val barW = size.width
                            val maxH = size.height
                            // Calm background pill track
                            drawRoundRect(
                                color = trackColor.copy(alpha = if (dimmed) 0.25f else 0.45f),
                                topLeft = Offset(0f, 0f),
                                size = Size(barW, maxH),
                                cornerRadius = CornerRadius(8.dp.toPx())
                            )
                            if (animatedRatio > 0.01f) {
                                val totalH = (maxH * animatedRatio).coerceAtLeast(8.dp.toPx())
                                val reelsH = totalH * reelsFraction
                                val shortsH = totalH - reelsH
                                val topY = maxH - totalH

                                if (shortsH > 0f) {
                                    drawRoundRect(
                                        color = if (dimmed) shortsColor.copy(alpha = 0.3f) else shortsColor,
                                        topLeft = Offset(0f, topY),
                                        size = Size(barW, shortsH),
                                        cornerRadius = CornerRadius(8.dp.toPx())
                                    )
                                }
                                if (reelsH > 0f) {
                                    drawRoundRect(
                                        color = if (dimmed) reelsColor.copy(alpha = 0.3f) else reelsColor,
                                        topLeft = Offset(0f, topY + shortsH),
                                        size = Size(barW, reelsH),
                                        cornerRadius = CornerRadius(8.dp.toPx())
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = bar.label,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else ext.secondaryText,
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: androidx.compose.ui.graphics.Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = EyeDTheme.colors.secondaryText
        )
    }
}
