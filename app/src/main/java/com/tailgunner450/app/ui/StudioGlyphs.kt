package com.tailgunner450.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * The phone UI's own line-icon set, drawn straight to Canvas so it stays crisp at any density
 * without shipping icon fonts, vector assets or extra libraries. Each glyph is 22 dp at 1.75 dp
 * stroke and reads like the rest of the Tripper instrument language.
 */
enum class AppGlyph { RIDE, DASH, MEDIA, SETUP }

@Composable
fun TabGlyph(glyph: AppGlyph, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val strokeWidth = 1.75.dp.toPx()
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            AppGlyph.RIDE -> {
                // A winding road running to the vanishing point, with a broken centre line.
                val left = Path().apply {
                    moveTo(w * 0.18f, h * 0.93f)
                    cubicTo(w * 0.34f, h * 0.68f, w * 0.20f, h * 0.48f, w * 0.43f, h * 0.10f)
                }
                val right = Path().apply {
                    moveTo(w * 0.82f, h * 0.93f)
                    cubicTo(w * 0.66f, h * 0.68f, w * 0.80f, h * 0.48f, w * 0.57f, h * 0.10f)
                }
                drawPath(left, tint, style = stroke)
                drawPath(right, tint, style = stroke)
                drawLine(tint, Offset(w * 0.50f, h * 0.92f), Offset(w * 0.50f, h * 0.72f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.58f), Offset(w * 0.50f, h * 0.43f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.30f), Offset(w * 0.50f, h * 0.15f), strokeWidth, StrokeCap.Round)
            }
            AppGlyph.DASH -> {
                // The round Tripper dial: a 240-degree sweep, dial ticks, needle and hub.
                val cx = w * 0.50f
                val cy = h * 0.55f
                val r = w * 0.39f
                drawArc(
                    color = tint,
                    startAngle = 150f,
                    sweepAngle = 240f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = stroke
                )
                for (angle in floatArrayOf(168f, 214f, 270f, 326f, 372f)) {
                    val rad = Math.toRadians(angle.toDouble())
                    val dx = cos(rad).toFloat()
                    val dy = sin(rad).toFloat()
                    drawLine(
                        tint,
                        Offset(cx + dx * w * 0.27f, cy + dy * w * 0.27f),
                        Offset(cx + dx * w * 0.33f, cy + dy * w * 0.33f),
                        strokeWidth * 0.82f,
                        StrokeCap.Round
                    )
                }
                drawLine(
                    tint,
                    Offset(cx, cy),
                    Offset(cx + w * 0.17f, cy - w * 0.23f),
                    strokeWidth * 1.12f,
                    StrokeCap.Round
                )
                drawCircle(tint, radius = w * 0.075f, center = Offset(cx, cy))
            }
            AppGlyph.MEDIA -> {
                // Paired eighth notes, the universal "now playing" cue.
                drawLine(tint, Offset(w * 0.36f, h * 0.24f), Offset(w * 0.36f, h * 0.72f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.78f, h * 0.15f), Offset(w * 0.78f, h * 0.63f), strokeWidth, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.36f, h * 0.24f), Offset(w * 0.78f, h * 0.15f), strokeWidth * 1.5f, StrokeCap.Round)
                drawCircle(tint, radius = w * 0.13f, center = Offset(w * 0.24f, h * 0.75f))
                drawCircle(tint, radius = w * 0.13f, center = Offset(w * 0.66f, h * 0.66f))
            }
            AppGlyph.SETUP -> {
                // Three faders, knobs staggered so the glyph reads as tuning/controls.
                val rows = arrayOf(h * 0.25f to w * 0.64f, h * 0.50f to w * 0.36f, h * 0.75f to w * 0.70f)
                for ((y, kx) in rows) {
                    drawLine(
                        tint.copy(alpha = 0.72f),
                        Offset(w * 0.14f, y),
                        Offset(w * 0.86f, y),
                        1.55.dp.toPx(),
                        StrokeCap.Round
                    )
                    drawCircle(tint, radius = w * 0.11f, center = Offset(kx, y))
                }
            }
        }
    }
}

/**
 * Small instrument emblem for the header: a glass tile holding a Tripper-style dial arc with a
 * warm needle. Drawn in Canvas, so it costs nothing beyond its two gradients on recomposition.
 */
@Composable
fun BrandMark(
    accent: Color,
    accent2: Color,
    modifier: Modifier = Modifier,
    tile: Dp = 42.dp
) {
    val shape = RoundedCornerShape(13.dp)
    Box(
        modifier = modifier
            .size(tile)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.15f),
                        accent.copy(alpha = 0.17f),
                        Color.Black.copy(alpha = 0.32f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(tile * 0.62f)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.50f
            val cy = h * 0.55f
            val r = w * 0.41f
            drawArc(
                color = accent.copy(alpha = 0.92f),
                startAngle = 150f,
                sweepAngle = 240f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = 1.9.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = accent2,
                startAngle = 196f,
                sweepAngle = 118f,
                useCenter = false,
                topLeft = Offset(cx - r * 0.66f, cy - r * 0.66f),
                size = Size(r * 1.32f, r * 1.32f),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
            drawLine(
                accent2,
                Offset(cx, cy),
                Offset(cx + w * 0.19f, cy - w * 0.23f),
                strokeWidth = 2.0.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(accent, radius = w * 0.075f, center = Offset(cx, cy))
            drawCircle(Color.White, radius = w * 0.032f, center = Offset(cx, cy))
        }
    }
}
