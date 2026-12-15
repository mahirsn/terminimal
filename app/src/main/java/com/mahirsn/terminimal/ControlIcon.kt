package com.mahirsn.terminimal

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection

internal enum class Glyph { Appearance, Rename, Duplicate, Grid, Back, Forward, Prompt, Close, Add, Keyboard, Hide, Left, Down, Up, Right, Lock, Check, Gear, Stack, Trash, Search, Server, Download }

@Composable
internal fun ControlIcon(glyph: Glyph, tint: Color, modifier: Modifier) {
    Canvas(modifier) {
        scale(size.minDimension / 24f, pivot = Offset.Zero) {
            fun line(x: Float, y: Float, endX: Float, endY: Float) =
                drawLine(tint, Offset(x, y), Offset(endX, endY), 1.8f, StrokeCap.Round)

            when (glyph) {
                Glyph.Appearance -> {
                    drawCircle(tint, 8.5f, Offset(12f, 12f), style = Stroke(1.8f))
                    drawArc(tint, 90f, 180f, true, Offset(6f, 6f), Size(12f, 12f))
                }
                Glyph.Duplicate -> {
                    drawRoundRect(tint, Offset(8f, 8f), Size(12.5f, 13f), CornerRadius(2.5f), style = Stroke(1.8f))
                    line(3.5f, 15f, 3.5f, 5f)
                    line(3.5f, 5f, 5f, 3.5f)
                    line(5f, 3.5f, 15f, 3.5f)
                }
                Glyph.Rename -> {
                    line(4f, 15f, 15.5f, 3.5f)
                    line(15.5f, 3.5f, 20.5f, 8.5f)
                    line(20.5f, 8.5f, 9f, 20f)
                    line(9f, 20f, 3.5f, 20.5f)
                    line(3.5f, 20.5f, 4f, 15f)
                    line(13f, 6f, 18f, 11f)
                }
                Glyph.Grid -> {
                    for (x in listOf(3f, 13.5f)) for (y in listOf(3f, 13.5f)) {
                        drawRoundRect(tint, Offset(x, y), Size(7.5f, 7.5f), CornerRadius(1.6f), style = Stroke(1.9f))
                    }
                }
                Glyph.Back, Glyph.Forward -> {
                    val tip = if ((layoutDirection == LayoutDirection.Ltr) == (glyph == Glyph.Back)) 8f else 16f
                    line(24f - tip, 4f, tip, 12f)
                    line(tip, 12f, 24f - tip, 20f)
                }
                Glyph.Prompt -> {
                    line(4f, 5.5f, 10.5f, 12f)
                    line(10.5f, 12f, 4f, 18.5f)
                    line(13f, 18.5f, 20f, 18.5f)
                }
                Glyph.Close -> {
                    line(6f, 6f, 18f, 18f)
                    line(6f, 18f, 18f, 6f)
                }
                Glyph.Add -> {
                    line(4f, 12f, 20f, 12f)
                    line(12f, 4f, 12f, 20f)
                }
                Glyph.Keyboard -> {
                    drawRoundRect(tint, Offset(2f, 5f), Size(20f, 14f), CornerRadius(2.5f), style = Stroke(1.7f))
                    for (x in 6..18 step 4) {
                        drawCircle(tint, .95f, Offset(x.toFloat(), 9f))
                        drawCircle(tint, .95f, Offset(x.toFloat(), 12.3f))
                    }
                    line(8.5f, 15.5f, 15.5f, 15.5f)
                }
                Glyph.Hide -> {
                    line(5f, 9f, 12f, 16f)
                    line(12f, 16f, 19f, 9f)
                }
                Glyph.Lock -> {
                    drawRoundRect(tint, Offset(4f, 10f), Size(16f, 12f), CornerRadius(3f))
                    drawArc(tint, 180f, 180f, false, Offset(7f, 2f), Size(10f, 12f), style = Stroke(2.7f))
                    line(7f, 8f, 7f, 11f)
                    line(17f, 8f, 17f, 11f)
                }
                Glyph.Gear -> {
                    drawCircle(tint, 3.2f, Offset(12f, 12f), style = Stroke(1.8f))
                    drawCircle(tint, 7.2f, Offset(12f, 12f), style = Stroke(1.8f))
                    for (i in 0 until 8) rotate(i * 45f, Offset(12f, 12f)) { line(12f, 2.6f, 12f, 4.8f) }
                }
                Glyph.Stack -> {
                    val top = androidx.compose.ui.graphics.Path().apply {
                        moveTo(12f, 3.5f); lineTo(21f, 8f); lineTo(12f, 12.5f); lineTo(3f, 8f); close()
                    }
                    drawPath(top, tint, style = Stroke(1.8f, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                    line(3f, 12.5f, 12f, 17f); line(12f, 17f, 21f, 12.5f)
                    line(3f, 16.5f, 12f, 21f); line(12f, 21f, 21f, 16.5f)
                }
                Glyph.Trash -> {
                    line(4f, 6.5f, 20f, 6.5f)
                    line(9.5f, 6.5f, 10f, 3.8f); line(10f, 3.8f, 14f, 3.8f); line(14f, 3.8f, 14.5f, 6.5f)
                    drawRoundRect(tint, Offset(6f, 6.5f), Size(12f, 14f), CornerRadius(2f), style = Stroke(1.8f))
                    line(10f, 10.5f, 10f, 16.5f); line(14f, 10.5f, 14f, 16.5f)
                }
                Glyph.Search -> {
                    drawCircle(tint, 6.5f, Offset(10.5f, 10.5f), style = Stroke(2f))
                    drawLine(tint, Offset(15.5f, 15.5f), Offset(20.5f, 20.5f), 2.4f, StrokeCap.Round)
                }
                Glyph.Server -> {
                    for (y in listOf(3.5f, 13f)) {
                        drawRoundRect(tint, Offset(3f, y), Size(18f, 7.5f), CornerRadius(2f))
                        drawCircle(Color.Black.copy(alpha = .55f), 1.2f, Offset(16.8f, y + 3.75f))
                        drawRect(Color.Black.copy(alpha = .55f), Offset(6f, y + 2.5f), Size(1.4f, 2.5f))
                        drawRect(Color.Black.copy(alpha = .55f), Offset(8.6f, y + 2.5f), Size(1.4f, 2.5f))
                    }
                }
                Glyph.Download -> {
                    line(12f, 3.5f, 12f, 14.5f)
                    line(7.5f, 10f, 12f, 14.5f)
                    line(16.5f, 10f, 12f, 14.5f)
                    line(4f, 15f, 4f, 20f); line(4f, 20f, 20f, 20f); line(20f, 20f, 20f, 15f)
                }
                Glyph.Check -> {
                    line(4.5f, 12.5f, 9.5f, 17.5f)
                    line(9.5f, 17.5f, 20f, 6.5f)
                }
                else -> {
                    val degrees = when (glyph) {
                        Glyph.Left -> 180f
                        Glyph.Up -> -90f
                        Glyph.Down -> 90f
                        else -> 0f
                    }
                    rotate(degrees, Offset(12f, 12f)) {
                        line(5f, 12f, 19f, 12f)
                        line(13.8f, 7f, 19f, 12f)
                        line(13.8f, 17f, 19f, 12f)
                    }
                }
            }
        }
    }
}
