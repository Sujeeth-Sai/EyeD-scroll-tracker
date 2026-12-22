package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.EyeDTheme

/**
 * Crisp Compose vector rendering of the user's EyeD clock + play triangle logo mark.
 * Adapts subtly to light and dark surfaces for strong contrast while preserving the
 * signature lavender-to-warm-gold palette.
 */
@Composable
fun EyeDLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    onLightSurface: Boolean = !EyeDTheme.colors.isDark
) {
    val arcBrush = if (onLightSurface) {
        Brush.linearGradient(
            colors = listOf(Color(0xFF9C84C9), Color(0xFF7B6AA6), Color(0xFFD3945E)),
            start = Offset(0f, 0f),
            end = Offset(size.value * 2f, size.value * 2.5f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFE6DCF7), Color(0xFFB19FD6), Color(0xFFE2B184)),
            start = Offset(0f, 0f),
            end = Offset(size.value * 2f, size.value * 2.5f)
        )
    }

    val goldBrush = if (onLightSurface) {
        Brush.linearGradient(
            colors = listOf(Color(0xFFE2B078), Color(0xFFCA8C4C))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xFFFFF3DC), Color(0xFFE8B276))
        )
    }

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val strokeW = w * 0.095f
        val cx = w * 0.45f
        val cy = h * 0.48f
        val r = w * 0.355f

        // Open clock arc leaving clean breathing room at bottom-right
        drawArc(
            brush = arcBrush,
            startAngle = 80f,
            sweepAngle = 272f,
            useCenter = false,
            topLeft = Offset(cx - r, cy - r),
            size = Size(r * 2f, r * 2f),
            style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Clock hands (12 o'clock & ~4 o'clock)
        val hands = Path().apply {
            moveTo(cx, cy - r * 0.48f)
            lineTo(cx, cy + r * 0.04f)
            lineTo(cx + r * 0.33f, cy + r * 0.28f)
        }
        drawPath(
            path = hands,
            brush = goldBrush,
            style = Stroke(width = strokeW * 0.92f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Rounded play triangle tucked neatly into bottom-right opening
        val px = cx + r * 0.56f
        val py = cy + r * 0.56f
        val pSize = r * 0.62f
        val playPath = Path().apply {
            moveTo(px - pSize * 0.35f, py - pSize * 0.52f)
            lineTo(px + pSize * 0.58f, py)
            lineTo(px - pSize * 0.35f, py + pSize * 0.52f)
            close()
        }
        drawPath(path = playPath, brush = goldBrush)
        drawPath(
            path = playPath,
            brush = goldBrush,
            style = Stroke(width = strokeW * 0.45f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }
}

/**
 * EyeD wordmark pairing the user's clock-play logo mark with soft "Eye" + warm gold "D".
 */
@Composable
fun EyeDWordmark(modifier: Modifier = Modifier) {
    val ext = EyeDTheme.colors
    val eyeColor = MaterialTheme.colorScheme.onBackground
    val dColor = if (ext.isDark) Color(0xFFEAC289) else Color(0xFFCC9153)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        EyeDLogoMark(size = 32.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = eyeColor)) { append("Eye") }
                withStyle(SpanStyle(color = dColor)) { append("D") }
            },
            fontFamily = DisplayFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            letterSpacing = (-0.6).sp
        )
    }
}

/**
 * Compact rounded-square squircle action button used in the top header bar.
 */
@Composable
fun SquircleHeaderButton(
    icon: ImageVector,
    contentDescriptionText: String,
    badgeColor: Color? = null,
    testTag: String? = null,
    onClick: () -> Unit
) {
    val ext = EyeDTheme.colors
    Box(contentAlignment = Alignment.TopEnd) {
        Surface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, ext.cardBorder.copy(alpha = 0.7f)),
            modifier = Modifier
                .size(48.dp)
                .let { if (testTag != null) it.testTag(testTag) else it }
                .semantics { contentDescription = contentDescriptionText }
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (badgeColor != null) {
            Box(
                modifier = Modifier
                    .offset(x = (-3).dp, y = 3.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(1.5.dp)
                    .clip(CircleShape)
                    .background(badgeColor)
            )
        }
    }
}
