package com.edpcmhash.warpcord.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color

/**
 * 9x9 pixel "W" with a thin tear, drawn with rectangles so it stays crisp at any
 * size and needs no drawable. Mirrors the desktop logo.
 */
@Composable
fun PixelLogo(modifier: Modifier = Modifier, ink: Color = Palette.Text, dim: Color = Palette.Faint) {
    val glyph = listOf(
        "W.......W",
        "W.......W",
        "W...W...W",
        "W...W...W",
        "W.W.W.W.W",
        "W.W.W.W.W",
        "WW.WWW.WW",
        "W.......W",
        "W.......W"
    )
    Canvas(modifier = modifier) {
        val cols = 9
        val rows = 9
        val cell = minOf(size.width / (cols + 2f), size.height / (rows + 2f))
        val ox = (size.width - cell * cols) / 2f
        val oy = (size.height - cell * rows) / 2f

        // corner ticks
        val tick = cell * 0.6f
        val corners = listOf(
            Offset(ox - tick, oy - tick), Offset(ox + cell * cols, oy - tick),
            Offset(ox - tick, oy + cell * rows), Offset(ox + cell * cols, oy + cell * rows)
        )
        corners.forEach { c ->
            drawRect(dim, topLeft = c, size = Size(tick, 1f))
            drawRect(dim, topLeft = c, size = Size(1f, tick))
        }

        for (row in 0 until rows) {
            for (col in 0 until cols) {
                if (glyph[row][col] != 'W') continue
                drawRect(
                    color = ink,
                    topLeft = Offset(ox + col * cell, oy + row * cell),
                    size = Size(cell, cell)
                )
            }
        }

        // glitch: shift a one-pixel slice sideways and cut a notch
        val tearY = oy + cell * 5f
        drawRect(Palette.Bg, topLeft = Offset(0f, tearY), size = Size(size.width, cell * 0.22f))
        drawRect(ink, topLeft = Offset(ox + cell * 0.45f, tearY), size = Size(cell * 9f, cell * 0.22f))
        drawRect(Palette.Bg, topLeft = Offset(ox + cell * 8f, oy + cell * 3f), size = Size(cell, cell * 0.4f))
    }
}

/** CRT scanlines: a dark line every three pixels. */
@Composable
fun Scanlines(modifier: Modifier = Modifier, alpha: Float = 0.10f) {
    Canvas(modifier = modifier) {
        val step = 3f
        var y = 0f
        while (y < size.height) {
            drawRect(Color.Black.copy(alpha = alpha), topLeft = Offset(0f, y), size = Size(size.width, 1f))
            y += step
        }
    }
}
