package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class EyeDExtendedColors(
    val isDark: Boolean,
    val reels: Color,
    val reelsContainer: Color,
    val shorts: Color,
    val shortsContainer: Color,
    val limitUnder: Color,
    val limitUnderContainer: Color,
    val limitNear: Color,
    val limitNearContainer: Color,
    val limitOver: Color,
    val limitOverContainer: Color,
    val secondaryText: Color,
    val cardBorder: Color,
    val heroTopStart: Color,
    val heroTopMid: Color,
    val heroTopEnd: Color,
    val heroWaveStart: Color,
    val heroWaveMid: Color,
    val heroWaveEnd: Color,
    val ctaPill: Color,
    val ctaPillText: Color,
    val dockBg: Color,
    val dockActivePill: Color,
    val dockActiveContent: Color,
    val dockInactiveContent: Color
)

private val DarkExtendedColors = EyeDExtendedColors(
    isDark = true,
    reels = ReelsAccent,
    reelsContainer = ReelsContainerDark,
    shorts = ShortsAccent,
    shortsContainer = ShortsContainerDark,
    limitUnder = LimitUnder,
    limitUnderContainer = LimitUnderContainerDark,
    limitNear = LimitNear,
    limitNearContainer = LimitNearContainerDark,
    limitOver = LimitOver,
    limitOverContainer = LimitOverContainerDark,
    secondaryText = DarkTextSecondary,
    cardBorder = DarkOutline,
    heroTopStart = DarkHeroTopStart,
    heroTopMid = DarkHeroTopMid,
    heroTopEnd = DarkHeroTopEnd,
    heroWaveStart = DarkHeroWaveStart,
    heroWaveMid = DarkHeroWaveMid,
    heroWaveEnd = DarkHeroWaveEnd,
    ctaPill = CtaPillDark,
    ctaPillText = CtaPillTextDark,
    dockBg = DockBgDark,
    dockActivePill = DockActivePillDark,
    dockActiveContent = DockActiveContentDark,
    dockInactiveContent = DockInactiveContentDark
)

private val LightExtendedColors = EyeDExtendedColors(
    isDark = false,
    reels = Color(0xFFC83471),
    reelsContainer = ReelsContainerLight,
    shorts = Color(0xFFD9443A),
    shortsContainer = ShortsContainerLight,
    limitUnder = Color(0xFF1A9E62),
    limitUnderContainer = LimitUnderContainerLight,
    limitNear = Color(0xFFB8740A),
    limitNearContainer = LimitNearContainerLight,
    limitOver = Color(0xFFD9443A),
    limitOverContainer = LimitOverContainerLight,
    secondaryText = LightTextSecondary,
    cardBorder = LightOutline,
    heroTopStart = LightHeroTopStart,
    heroTopMid = LightHeroTopMid,
    heroTopEnd = LightHeroTopEnd,
    heroWaveStart = LightHeroWaveStart,
    heroWaveMid = LightHeroWaveMid,
    heroWaveEnd = LightHeroWaveEnd,
    ctaPill = CtaPillLight,
    ctaPillText = CtaPillTextLight,
    dockBg = DockBgLight,
    dockActivePill = DockActivePillLight,
    dockActiveContent = DockActiveContentLight,
    dockInactiveContent = DockInactiveContentLight
)

val LocalEyeDColors = staticCompositionLocalOf { LightExtendedColors }

private val EyeDDarkColorScheme = darkColorScheme(
    primary = Color(0xFFD8A8C8),
    onPrimary = Color(0xFF231826),
    primaryContainer = Color(0xFF43304A),
    onPrimaryContainer = Color(0xFFF3DEF5),
    secondary = ReelsAccent,
    onSecondary = Color.White,
    secondaryContainer = ReelsContainerDark,
    onSecondaryContainer = ReelsAccent,
    tertiary = ShortsAccent,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkCard,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkCardElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkOutline,
    outlineVariant = DarkOutline.copy(alpha = 0.6f),
    error = LimitOver,
    onError = Color.White,
    errorContainer = LimitOverContainerDark,
    onErrorContainer = LimitOver
)

private val EyeDLightColorScheme = lightColorScheme(
    primary = Color(0xFF9C5E8A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF2E2F1),
    onPrimaryContainer = Color(0xFF3E2239),
    secondary = Color(0xFFC83471),
    onSecondary = Color.White,
    secondaryContainer = ReelsContainerLight,
    onSecondaryContainer = Color(0xFF7B1A43),
    tertiary = Color(0xFFD9443A),
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightCard,
    onSurface = LightTextPrimary,
    surfaceVariant = LightCardElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = LightOutline.copy(alpha = 0.7f),
    error = Color(0xFFD9443A),
    onError = Color.White,
    errorContainer = LimitOverContainerLight,
    onErrorContainer = Color(0xFF7A1D16)
)

val EyeDShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

object EyeDTheme {
    val colors: EyeDExtendedColors
        @Composable get() = LocalEyeDColors.current
}

@Composable
fun EyeDAppTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EyeDDarkColorScheme else EyeDLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalEyeDColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = EyeDTypography,
            shapes = EyeDShapes,
            content = content
        )
    }
}
