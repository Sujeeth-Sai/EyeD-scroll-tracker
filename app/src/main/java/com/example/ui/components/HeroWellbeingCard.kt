package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.RemoveRedEye
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.StackedBarChart
import androidx.compose.material.icons.rounded.Timelapse
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.repository.DaySummary
import com.example.data.repository.HourlyBucket
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Editorial layered hero card inspired by calm minimalist wellbeing design:
 * - Warm terracotta/peach top atmospheric gradient with faint honeycomb texture
 * - Precision radial tick-mark dial ring with mixed-weight time typography
 * - Organic double-crest Bezier wave nested panel in frosted lilac-rose
 * - Linear percentage ruler with sliding capsule badge
 * - Symmetrical dot-matrix rhythm waveform derived from today's real hourly buckets
 * - Inline metric legend & overlapping floating dark pill CTA
 */
@Composable
fun HeroWellbeingCard(
    summary: DaySummary,
    dailyLimitMinutes: Int,
    averageDailyMillis: Long?,
    onSeeFullStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val haptics = LocalHapticFeedback.current
    val limitMs = (dailyLimitMinutes.coerceAtLeast(1)) * 60_000L
    val rawRatio = (summary.totalMillis.toFloat() / limitMs.toFloat()).coerceAtLeast(0f)
    val clampedRatio = rawRatio.coerceIn(0f, 1f)
    val percentInt = (rawRatio * 100f).toInt().coerceAtLeast(0)

    val animatedRatio by animateFloatAsState(
        targetValue = clampedRatio,
        animationSpec = tween(durationMillis = 850, easing = FastOutSlowInEasing),
        label = "hero_dial_ratio"
    )

    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }

    val remainingMs = (limitMs - summary.totalMillis).coerceAtLeast(0L)
    val statusLine = when {
        summary.totalMillis == 0L -> "Quiet start today · ${dailyLimitMinutes}m goal ready"
        rawRatio < 0.8f -> "Calm pace today · ${TimeFormatters.formatDurationShort(remainingMs)} left of goal"
        rawRatio < 1.0f -> "Near your ${dailyLimitMinutes}m goal · ${TimeFormatters.formatDurationShort(remainingMs)} remaining"
        else -> "Daily ${dailyLimitMinutes}m goal reached · pause when ready"
    }

    val spokenDesc = "Scrolled ${TimeFormatters.formatDurationSpoken(summary.totalMillis)} " +
        "out of $dailyLimitMinutes minutes daily goal ($percentInt percent). $statusLine"

    val ringTint = when {
        rawRatio >= 1f -> Color(0xFFFFD1CC)
        rawRatio >= 0.8f -> Color(0xFFFFE4B5)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 26.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Main ultra-rounded atmospheric card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(34.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(ext.heroTopStart, ext.heroTopMid, ext.heroTopEnd),
                        start = Offset(0f, 0f),
                        end = Offset(900f, 1100f)
                    )
                )
                .semantics { contentDescription = spokenDesc }
        ) {
            // Subtle upper-left honeycomb / dot-ring decorative texture + organic wave backdrop
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height

                // Faint soft dot lattice in top portion for tactile editorial depth
                val spacing = 24.dp.toPx()
                val rows = 9
                val cols = (w / spacing).toInt() + 2
                for (r in 0 until rows) {
                    val y = r * spacing * 0.88f + 10.dp.toPx()
                    val rowOffset = if (r % 2 == 0) 0f else spacing * 0.5f
                    val alpha = (0.09f * (1f - r.toFloat() / rows.toFloat())).coerceAtLeast(0.015f)
                    for (c in 0 until cols) {
                        val x = c * spacing + rowOffset
                        drawCircle(
                            color = Color.White.copy(alpha = alpha),
                            radius = 9.dp.toPx(),
                            center = Offset(x, y),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }

                // Soft glowing top halo behind dial
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.22f), Color.Transparent),
                        center = Offset(w / 2f, 128.dp.toPx()),
                        radius = 155.dp.toPx()
                    ),
                    radius = 155.dp.toPx(),
                    center = Offset(w / 2f, 128.dp.toPx())
                )

                // Organic double-crest Bezier wave nested lower card
                val waveBaseY = h * 0.455f
                val crestLift = 24.dp.toPx()
                val wavePath = Path().apply {
                    moveTo(0f, waveBaseY + 12.dp.toPx())
                    cubicTo(
                        w * 0.14f, waveBaseY - crestLift,
                        w * 0.28f, waveBaseY - crestLift * 0.85f,
                        w * 0.44f, waveBaseY + 4.dp.toPx()
                    )
                    cubicTo(
                        w * 0.58f, waveBaseY + 18.dp.toPx(),
                        w * 0.72f, waveBaseY - crestLift * 1.1f,
                        w * 0.86f, waveBaseY - crestLift * 0.65f
                    )
                    cubicTo(
                        w * 0.94f, waveBaseY - crestLift * 0.35f,
                        w * 0.98f, waveBaseY + 2.dp.toPx(),
                        w, waveBaseY + 10.dp.toPx()
                    )
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(
                    path = wavePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ext.heroWaveStart.copy(alpha = 0.92f),
                            ext.heroWaveMid.copy(alpha = 0.94f),
                            ext.heroWaveEnd.copy(alpha = 0.96f)
                        ),
                        startY = waveBaseY - crestLift,
                        endY = h
                    )
                )
            }

            // Foreground content stack
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 24.dp, bottom = 46.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Precision Radial Tick Dial Ring
                RadialTickDial(
                    totalMillis = summary.totalMillis,
                    progress = animatedRatio,
                    ringTint = ringTint
                )

                Spacer(Modifier.height(40.dp))

                // Greeting + calm status subtitle inside wavy panel
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 23.sp
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = Color.White.copy(alpha = 0.84f),
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Linear Goal Ruler with sliding frosted percentage pill
                GoalRulerBar(
                    todayPercent = percentInt,
                    averageMillis = averageDailyMillis,
                    todayMillis = summary.totalMillis,
                    dailyLimitMinutes = dailyLimitMinutes
                )

                Spacer(Modifier.height(18.dp))

                // Symmetrical Dot-Matrix Hourly Rhythm Visualizer
                DotMatrixWaveform(
                    buckets = summary.hourlyBuckets,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                )

                Spacer(Modifier.height(12.dp))

                // Inline compact icon legend row (mirrors Awake · Light · REM · Deep row)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroLegendChip(Icons.Rounded.PlayCircle, "Reels", TimeFormatters.formatDurationShort(summary.reelsMillis))
                    HeroLegendChip(Icons.Rounded.SmartDisplay, "Shorts", TimeFormatters.formatDurationShort(summary.shortsMillis))
                    HeroLegendChip(Icons.Rounded.StackedBarChart, "Sessions", summary.sessionCount.toString())
                    HeroLegendChip(Icons.Rounded.Timelapse, "Videos", summary.totalVideos.toString())
                }
            }
        }

        // Overlapping floating pill CTA button straddling bottom edge
        Surface(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSeeFullStats()
            },
            shape = RoundedCornerShape(50),
            color = ext.ctaPill,
            modifier = Modifier
                .offset(y = 22.dp)
                .shadow(elevation = 10.dp, shape = RoundedCornerShape(50), spotColor = Color.Black.copy(alpha = 0.28f))
                .testTag("hero_see_stats_cta")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "See your full stats",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = ext.ctaPillText
                )
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = ext.ctaPillText,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun RadialTickDial(
    totalMillis: Long,
    progress: Float,
    ringTint: Color
) {
    val totalSeconds = (totalMillis.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L

    val timeAnnotated = buildAnnotatedString {
        if (hours > 0L) {
            withStyle(SpanStyle(fontSize = 36.sp, fontWeight = FontWeight.SemiBold)) { append("$hours") }
            withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal)) { append("hr ") }
            withStyle(SpanStyle(fontSize = 36.sp, fontWeight = FontWeight.SemiBold)) { append("$minutes") }
            withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal)) { append("min") }
        } else if (minutes > 0L) {
            withStyle(SpanStyle(fontSize = 38.sp, fontWeight = FontWeight.SemiBold)) { append("$minutes") }
            withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal)) { append("min ") }
            withStyle(SpanStyle(fontSize = 26.sp, fontWeight = FontWeight.Medium)) { append(String.format("%02d", seconds)) }
            withStyle(SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal)) { append("s") }
        } else {
            withStyle(SpanStyle(fontSize = 40.sp, fontWeight = FontWeight.SemiBold)) { append("$seconds") }
            withStyle(SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Normal)) { append("s") }
        }
    }

    Box(
        modifier = Modifier
            .size(204.dp)
            .testTag("today_progress_ring"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height / 2f
            val outerR = size.minDimension / 2f - 4.dp.toPx()
            val tickInnerR = outerR - 8.dp.toPx()
            val arcR = tickInnerR - 6.dp.toPx()

            // 96 precision radial tick marks around the dial perimeter
            val tickCount = 96
            for (i in 0 until tickCount) {
                val frac = i.toFloat() / tickCount.toFloat()
                val angleRad = (-90.0 + frac * 360.0) * PI / 180.0
                val isLit = frac <= progress && progress > 0f
                val isMajor = i % 12 == 0
                val inner = if (isMajor) tickInnerR - 2.dp.toPx() else tickInnerR
                val start = Offset(cx + (inner * cos(angleRad)).toFloat(), cy + (inner * sin(angleRad)).toFloat())
                val end = Offset(cx + (outerR * cos(angleRad)).toFloat(), cy + (outerR * sin(angleRad)).toFloat())
                drawLine(
                    color = if (isLit) ringTint.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.28f),
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Hairline full circular track
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = arcR,
                center = Offset(cx, cy),
                style = Stroke(width = 1.5.dp.toPx())
            )

            // Crisp luminous progress arc
            if (progress > 0.005f) {
                drawArc(
                    color = ringTint,
                    startAngle = -90f,
                    sweepAngle = 360f * progress,
                    useCenter = false,
                    topLeft = Offset(cx - arcR, cy - arcR),
                    size = Size(arcR * 2f, arcR * 2f),
                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            EyeDLogoMark(
                size = 34.dp,
                onLightSurface = false
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = timeAnnotated,
                fontFamily = DisplayFontFamily,
                color = Color.White,
                maxLines = 1
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Your scroll time",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.80f)
            )
        }
    }
}

@Composable
private fun GoalRulerBar(
    todayPercent: Int,
    averageMillis: Long?,
    todayMillis: Long,
    dailyLimitMinutes: Int
) {
    val rulerRatio = (todayPercent.coerceIn(0, 100)) / 100f
    val animatedRuler by animateFloatAsState(
        targetValue = rulerRatio,
        animationSpec = tween(700, easing = FastOutSlowInEasing),
        label = "goal_ruler"
    )
    val leftTop = if (averageMillis != null && averageMillis > 0L) {
        TimeFormatters.formatDurationShort(averageMillis)
    } else "0m"
    val leftSub = if (averageMillis != null && averageMillis > 0L) "Avg/day" else "Start"

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.Start, modifier = Modifier.width(48.dp)) {
            Text(
                text = leftTop,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Text(
                text = leftSub,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }

        Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val y = size.height / 2f
                    // Base hairline track
                    drawLine(
                        color = Color.White.copy(alpha = 0.35f),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Active white track
                    if (animatedRuler > 0.01f) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.9f),
                            start = Offset(0f, y),
                            end = Offset(size.width * animatedRuler, y),
                            strokeWidth = 2.6.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // End caps
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(0f, y - 5.dp.toPx()),
                        end = Offset(0f, y + 5.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color.White.copy(alpha = 0.65f),
                        start = Offset(size.width, y - 5.dp.toPx()),
                        end = Offset(size.width, y + 5.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Sliding frosted capsule indicator showing today's %
                Row(modifier = Modifier.fillMaxWidth()) {
                    val leadWeight = animatedRuler.coerceIn(0.001f, 0.999f)
                    if (animatedRuler > 0.08f) {
                        Spacer(Modifier.weight(leadWeight))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.28f))
                            .border(1.dp, Color.White.copy(alpha = 0.72f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${todayPercent.coerceAtMost(999)}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                    }
                    if (animatedRuler < 0.92f) {
                        Spacer(Modifier.weight((1f - leadWeight).coerceAtLeast(0.001f)))
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                listOf("0", "25", "50", "75", "100").forEach { tick ->
                    Text(
                        text = tick,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.62f)
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(48.dp)) {
            Text(
                text = if (todayMillis > 0L) TimeFormatters.formatDurationShort(todayMillis) else "${dailyLimitMinutes}m",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Text(
                text = if (todayMillis > 0L) "Today" else "Goal",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.72f)
            )
        }
    }
}

/**
 * Symmetrical dot-matrix waveform representing the day's 24-hour Reels & Shorts intensity.
 * Renders a calm, ultra-low flat resting line when no scrolling has been recorded today.
 */
@Composable
private fun DotMatrixWaveform(
    buckets: List<HourlyBucket>,
    modifier: Modifier = Modifier
) {
    val maxVal = buckets.maxOfOrNull { it.totalMillis } ?: 0L
    Canvas(modifier = modifier) {
        val totalCols = 48
        val maxDotsHalf = 5
        val colStep = size.width / (totalCols - 1).coerceAtLeast(1)
        val midY = size.height / 2f
        val rowStep = 5.4.dp.toPx()
        val dotRadius = 1.65.dp.toPx()

        for (col in 0 until totalCols) {
            val hourIdx = (col * 24 / totalCols).coerceIn(0, (buckets.size - 1).coerceAtLeast(0))
            val bucket = buckets.getOrNull(hourIdx)
            val x = col * colStep

            val normalized = if (maxVal > 0L && bucket != null && bucket.totalMillis > 0L) {
                (bucket.totalMillis.toFloat() / maxVal.toFloat()).coerceIn(0.18f, 1f)
            } else {
                0f
            }

            // Gentle harmonic envelope on active columns or subtle 1-dot flat resting baseline
            val halfHeightDots = if (normalized > 0f) {
                val flutter = if (col % 2 == 0) 1f else 0.76f
                (normalized * flutter * maxDotsHalf).toInt().coerceIn(1, maxDotsHalf)
            } else {
                0
            }

            // Center dot always drawn for serene rhythm
            drawCircle(
                color = Color.White.copy(alpha = if (normalized > 0f) 0.9f else 0.34f),
                radius = dotRadius,
                center = Offset(x, midY)
            )

            for (row in 1..halfHeightDots) {
                val alpha = (0.85f - row * 0.11f).coerceAtLeast(0.28f)
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = dotRadius,
                    center = Offset(x, midY - row * rowStep)
                )
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = dotRadius,
                    center = Offset(x, midY + row * rowStep)
                )
            }
        }
    }
}

@Composable
private fun HeroLegendChip(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = "$label $value",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = Color.White.copy(alpha = 0.88f),
            maxLines = 1
        )
    }
}
