package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.EyeDTheme
import com.example.util.TimeFormatters

@Composable
fun ScrollProgressRing(
    totalMillis: Long,
    dailyLimitMinutes: Int,
    modifier: Modifier = Modifier
) {
    val ext = EyeDTheme.colors
    val limitMs = (dailyLimitMinutes.coerceAtLeast(1)) * 60_000L
    val rawRatio = totalMillis.toFloat() / limitMs.toFloat()
    val clampedRatio = rawRatio.coerceIn(0f, 1f)

    val animatedProgress by animateFloatAsState(
        targetValue = clampedRatio,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "ring_progress"
    )

    val targetColor: Color
    val statusContainer: Color
    val statusLabel: String
    val statusIcon = when {
        rawRatio >= 1f -> {
            targetColor = ext.limitOver
            statusContainer = ext.limitOverContainer
            statusLabel = "Limit reached"
            Icons.Rounded.WarningAmber
        }
        rawRatio >= 0.8f -> {
            targetColor = ext.limitNear
            statusContainer = ext.limitNearContainer
            statusLabel = "Near limit"
            Icons.Rounded.Info
        }
        else -> {
            targetColor = ext.limitUnder
            statusContainer = ext.limitUnderContainer
            statusLabel = "Within goal"
            Icons.Rounded.CheckCircle
        }
    }

    val ringColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = tween(durationMillis = 450),
        label = "ring_color"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val spokenDesc = "Scrolled ${TimeFormatters.formatDurationSpoken(totalMillis)} out of " +
        "$dailyLimitMinutes minutes daily goal. Status: $statusLabel."

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(8.dp)
            .semantics { contentDescription = spokenDesc },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = 18.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val diameter = size.minDimension - inset * 2f
            val topLeft = Offset(
                x = (size.width - diameter) / 2f,
                y = (size.height - diameter) / 2f
            )
            val arcSize = Size(diameter, diameter)

            // Soft ambient halo glow behind progress arc
            if (animatedProgress > 0.01f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringColor.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height / 2f),
                        radius = size.minDimension * 0.52f
                    )
                )
            }

            // Full track ring
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Subtle 80% marker tick so user sees threshold clearly
            val tickAngleRad = Math.toRadians((-90f + 360f * 0.8f).toDouble())
            val radius = diameter / 2f
            val cx = size.width / 2f
            val cy = size.height / 2f
            val tickInner = radius - strokePx * 0.72f
            val tickOuter = radius + strokePx * 0.72f
            drawLine(
                color = ext.secondaryText.copy(alpha = 0.45f),
                start = Offset(
                    cx + (tickInner * kotlin.math.cos(tickAngleRad)).toFloat(),
                    cy + (tickInner * kotlin.math.sin(tickAngleRad)).toFloat()
                ),
                end = Offset(
                    cx + (tickOuter * kotlin.math.cos(tickAngleRad)).toFloat(),
                    cy + (tickOuter * kotlin.math.sin(tickAngleRad)).toFloat()
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            // Animated progress sweep
            if (animatedProgress > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Text(
                text = "TODAY",
                style = MaterialTheme.typography.labelSmall,
                color = ext.secondaryText
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = TimeFormatters.formatDurationHero(totalMillis),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "of ${dailyLimitMinutes}m daily goal",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.secondaryText,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                color = statusContainer,
                shape = RoundedCornerShape(50),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = ringColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "$statusLabel · ${(rawRatio * 100).toInt()}%",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ringColor
                    )
                }
            }
        }
    }
}
