package com.edpcmhash.warpcord.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Same identity as the desktop client: black paper, paper-white ink, three greys
 * and one muted red. Everything is monospace so the UI reads like a terminal.
 */
object Palette {
    val Bg = Color(0xFF050505)
    val Panel = Color(0xFF0B0B0B)
    val PanelHi = Color(0xFF141414)
    val Stroke = Color(0xFF232323)
    val StrokeHi = Color(0xFF3A3A3A)

    val Text = Color(0xFFF2F2F2)
    val Dim = Color(0xFFA8A8A8)
    val Faint = Color(0xFF6B6B6B)

    val Cyan = Color(0xFFF2F2F2)
    val Violet = Color(0xFFC9C9C9)
    val Blue = Color(0xFFD9D9D9)
    val Green = Color(0xFFEAEAEA)
    val Amber = Color(0xFFB4B4B4)
    val Red = Color(0xFFFF5555)

    val accent = Brush.linearGradient(listOf(Color(0xFFF2F2F2), Color(0xFFD6D6D6)))
    val danger = Brush.linearGradient(listOf(Color(0xFFFF5555), Color(0xFFB03A3A)))
    val background = Brush.verticalGradient(listOf(Color(0xFF030303), Color(0xFF0A0A0A), Color(0xFF030303)))
}

private fun mono(size: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontSize = size.sp,
    fontWeight = weight,
    letterSpacing = 0.sp
)

val TerminalTypography = Typography(
    displayLarge = mono(34, FontWeight.Bold),
    displayMedium = mono(28, FontWeight.Bold),
    displaySmall = mono(22, FontWeight.Bold),
    headlineMedium = mono(18, FontWeight.Bold),
    titleLarge = mono(15, FontWeight.SemiBold),
    titleMedium = mono(13, FontWeight.SemiBold),
    bodyLarge = mono(13),
    bodyMedium = mono(12),
    bodySmall = mono(11),
    labelLarge = mono(12, FontWeight.SemiBold),
    labelMedium = mono(10),
    labelSmall = mono(9)
)

private val scheme = darkColorScheme(
    primary = Palette.Text,
    secondary = Palette.Dim,
    tertiary = Palette.Green,
    background = Palette.Bg,
    surface = Palette.Panel,
    onPrimary = Palette.Bg,
    onBackground = Palette.Text,
    onSurface = Palette.Text,
    error = Palette.Red
)

@Composable
fun WarpCordTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = TerminalTypography, content = content)
}
