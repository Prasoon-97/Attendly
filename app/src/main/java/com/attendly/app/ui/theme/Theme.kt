package com.attendly.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AppColors {
    val Bg = Color(0xFF04060C)
    val BgTop = Color(0xFF0A1122)

    val Text = Color(0xF2FFFFFF)
    val TextSecondary = Color(0xA3FFFFFF)
    val TextTertiary = Color(0x66FFFFFF)

    val Accent = Color(0xFF3B82F6)
    val AccentLight = Color(0xFF8AB4FF)
    val AccentDeep = Color(0xFF1D4ED8)

    val Danger = Color(0xFFFF453A)
    val DangerLight = Color(0xFFFF7A72)

    /** Dark smoked-glass base for floating surfaces (dialogs, sheets, bubbles). */
    val DialogBase = Color(0xE00D1322)

    val EventPalette = listOf(
        Color(0xFF4F8BFF), // blue
        Color(0xFF22D3EE), // cyan
        Color(0xFFA78BFA), // violet
        Color(0xFFF472B6), // pink
        Color(0xFFFB923C), // orange
        Color(0xFF34D399), // green
        Color(0xFFFACC15), // amber
    )

    fun eventColor(index: Int): Color = EventPalette[index.mod(EventPalette.size)]
}

val EventEmojis = listOf(
    "🏊", "🏋️", "🧘", "🏃", "🚴", "⚽", "🏸", "🎾",
    "🥋", "🏏", "🎵", "🎨", "💃", "📚", "🧗", "✨",
)

private val scheme = darkColorScheme(
    primary = AppColors.Accent,
    onPrimary = Color.White,
    secondary = AppColors.AccentLight,
    background = AppColors.Bg,
    onBackground = AppColors.Text,
    surface = Color(0xFF111726),
    onSurface = AppColors.Text,
    surfaceVariant = Color(0xFF1A2133),
    onSurfaceVariant = AppColors.TextSecondary,
    surfaceContainer = Color(0xFF161D2E),
    error = AppColors.Danger,
)

private val typography = Typography(
    displaySmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.9).sp),
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp, letterSpacing = (-0.5).sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 22.sp, letterSpacing = (-0.2).sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 13.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.4.sp),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
)

@Composable
fun AttendlyTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, shapes = shapes) {
        CompositionLocalProvider(LocalContentColor provides AppColors.Text, content = content)
    }
}
