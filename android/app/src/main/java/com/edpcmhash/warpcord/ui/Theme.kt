package com.edpcmhash.warpcord.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object Palette {
    val BgTop = Color(0xFF080A12)
    val BgBottom = Color(0xFF161C33)
    val Panel = Color(0xFF11162A)
    val PanelEdge = Color(0x1FFFFFFF)
    val Text = Color(0xFFE8ECF8)
    val Dim = Color(0xFF9AA3BE)
    val Faint = Color(0xFF5E6784)
    val Cyan = Color(0xFF22D3EE)
    val Violet = Color(0xFFA78BFA)
    val Blue = Color(0xFF60A5FA)
    val Green = Color(0xFF34D399)
    val Amber = Color(0xFFFBBF24)
    val Red = Color(0xFFF87171)

    val accent = Brush.linearGradient(listOf(Cyan, Violet))
    val accentWarm = Brush.linearGradient(listOf(Violet, Color(0xFFF472B6)))
    val success = Brush.linearGradient(listOf(Green, Cyan))
    val background = Brush.verticalGradient(listOf(BgTop, BgBottom, BgTop))
    val ring = Brush.sweepGradient(listOf(Cyan, Violet, Blue, Cyan))
}

private val scheme = darkColorScheme(
    primary = Palette.Cyan,
    secondary = Palette.Violet,
    tertiary = Palette.Green,
    background = Palette.BgTop,
    surface = Palette.Panel,
    onPrimary = Color(0xFF08111A),
    onBackground = Palette.Text,
    onSurface = Palette.Text,
    error = Palette.Red
)

@Composable
fun WarpCordTheme(content: @Composable () -> Unit) {
    @Suppress("UNUSED_EXPRESSION")
    isSystemInDarkTheme()
    MaterialTheme(colorScheme = scheme, content = content)
}
