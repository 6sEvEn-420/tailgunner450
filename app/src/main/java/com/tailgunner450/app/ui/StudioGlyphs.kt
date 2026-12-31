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
 * Chrome Monolith brand mark for the header and About card: the liquid-chrome T-slash monogram
 * on an obsidian slate tile, drawn straight to Canvas so it stays crisp at every density and
 * carries no bitmap decode cost.
 */
private val CHROME_T_SILHOUETTE: Array<FloatArray> = arrayOf(
    floatArrayOf(
        73.65f, 36.93f, 73.83f, 43.86f, 73.38f, 44.78f, 71.47f, 45.51f, 59.42f, 45.47f, 58.7f, 46.17f,
        53.64f, 72.28f, 44.76f, 72.32f, 48.65f, 45.77f, 33.31f, 45.51f, 32.36f, 45.06f, 48.49f, 44.76f,
        47.27f, 44.41f, 31.51f, 44.72f, 30.28f, 42.45f, 29.96f, 40.44f, 30.06f, 38.13f, 30.66f, 36.73f,
        32.91f, 35.48f, 36.43f, 35.47f, 46.67f, 36.38f, 72.58f, 36.38f
    ),
    floatArrayOf(
        57.11f, 70.11f, 56.17f, 68.06f, 56.59f, 65.95f, 71.63f, 48.28f, 72.58f, 47.36f, 74.99f, 46.66f,
        77.2f, 47.43f, 78.04f, 48.88f, 77.62f, 50.99f, 61.38f, 70.37f, 60.53f, 70.91f
    )
)

@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    tile: Dp = 42.dp
) {
    val shape = RoundedCornerShape(percent = 27)
    Box(
        modifier = modifier
            .size(tile)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF1C2635),
                        Color(0xFF0B111B),
                        Color(0xFF04060A)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.15f), shape),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(tile)) {
            val w = size.width
            val h = size.height
            // Monochrome vector sits in a 108-unit viewport around (54, 54); lift it slightly for
            // the small tile so the chrome glyph fills the same proportion as the adaptive icon.
            val zoom = 1.22f
            fun x(v: Float) = (54f + (v - 54f) * zoom) / 108f * w
            fun y(v: Float) = (54f + (v - 54f) * zoom) / 108f * h
            val chrome = Brush.linearGradient(
                colors = listOf(
                    Color(0xFFF8FBFF),
                    Color(0xFFC9D5E4),
                    Color(0xFF7E8EA3),
                    Color(0xFFE4EDF8),
                    Color(0xFF9EADBF)
                ),
                start = Offset(x(30f), y(35f)),
                end = Offset(x(78f), y(72f))
            )
            for (pts in CHROME_T_SILHOUETTE) {
                val path = Path()
                for (i in pts.indices step 2) {
                    val px = x(pts[i])
                    val py = y(pts[i + 1])
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                drawPath(path, chrome)
                drawPath(path, Color.White.copy(alpha = 0.28f), style = Stroke(width = 0.6.dp.toPx()))
            }
        }
    }
}
