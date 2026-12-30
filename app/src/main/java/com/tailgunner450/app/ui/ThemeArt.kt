package com.tailgunner450.app.ui

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.BlueHourStudioArt
import com.tailgunner450.app.DashTheme
import com.tailgunner450.app.HorizonStyle
import com.tailgunner450.app.SkyPattern
import com.tailgunner450.app.ThemeMotif
import com.tailgunner450.app.LiquidChromeArt
import com.tailgunner450.app.ThemeStudioArt
import com.tailgunner450.app.drawLiquidChromeMark
import com.tailgunner450.app.drawLiquidChromeCard
import com.tailgunner450.app.ThemeStudioCardArt
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Themed phone artwork: the full-screen backdrop, the theme card scene and the signature marks.
 * Blue Hour and the nine bespoke studio colours use their baked studio scenes and 448x448 card
 * previews; the five Heritage palettes and the City-mode cards mirror the dash renderer's studio
 * layers (lights, texture, horizon, motif) through Compose drawing.
 */

// Fixed star field, same normalised positions as DashRenderer.STAR_X / STAR_Y.
private val STAR_NX = floatArrayOf(0.076f, 0.129f, 0.182f, 0.236f, 0.757f, 0.806f, 0.859f, 0.912f, 0.954f, 0.631f, 0.700f, 0.662f, 0.114f, 0.894f)
private val STAR_NY = floatArrayOf(0.14f, 0.27f, 0.36f, 0.17f, 0.13f, 0.29f, 0.37f, 0.17f, 0.32f, 0.51f, 0.57f, 0.65f, 0.39f, 0.44f)
private val STAR_NR = floatArrayOf(1.8f, 1.2f, 1.6f, 1.1f, 2.0f, 1.3f, 1.7f, 1.1f, 1.4f, 1.8f, 1.2f, 1.5f, 1.3f, 1.1f)

@Composable
fun ThemedBackdrop(theme: DashTheme, modifier: Modifier = Modifier) {
    val palette = remember(theme) { UiPalette.from(theme) }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (theme.id == "bluehour") {
            drawBlueHourBackdrop(w, h)
            drawFilmGrain(w, h)
            return@Canvas
        }
        drawRect(Brush.verticalGradient(listOf(palette.backdropTop, palette.backdropMid, palette.backdropBottom)))
        // Key light: placed from the theme's dash coordinates so every palette lights its own corner.
        val keyCenter = Offset(w * (palette.keyX / 526f), w * (palette.keyY / 300f) * 0.85f + 70f)
        val keyRadius = w * (palette.keyR / 526f) * 1.15f
        drawCircle(glowBrush(palette.glow, keyCenter, keyRadius, 0.9f), keyRadius, keyCenter)
        palette.glow2?.let { g2 ->
            val poolCenter = Offset(w * (palette.poolX / 526f), h * 0.80f)
            val poolRadius = w * (palette.poolR / 526f) * 1.3f
            drawCircle(glowBrush(g2, poolCenter, poolRadius, 0.8f), poolRadius, poolCenter)
        }
        drawPattern(palette, w, h)
        // Horizon strip near the bottom, behind the tab bar.
        val hy = h * 0.90f
        val hz = palette.horizon
        val hz2 = palette.horizon2 ?: hz
        drawOval(
            brush = glowBrush(hz, Offset(w * 0.5f, hy), w * 0.52f, 0.12f),
            topLeft = Offset(0f, hy - 80f),
            size = Size(w, 160f)
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, hz.copy(alpha = 0.34f), hz2.copy(alpha = 0.34f), Color.Transparent),
                startX = 0f, endX = w
            ),
            start = Offset(0f, hy), end = Offset(w, hy), strokeWidth = 1.4f
        )
        drawFilmGrain(w, h)
    }
}

/**
 * 2-3% static film grain over large gradients so the canvas never bands on tall phones.
 * The speckle field is rendered once into a small repeating tile (about the original density)
 * and reused as a shader, so the backdrop no longer loops over 520 circles on each redraw.
 */
private object FilmGrain {
    private const val TILE = 256
    private const val DOTS = 14

    val brush: ShaderBrush by lazy {
        val bitmap = createBitmap(TILE, TILE)
        val canvas = AndroidCanvas(bitmap)
        val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG)
        var seed = 0x5EED1234
        repeat(DOTS) {
            seed = seed * 1664525 + 1013904223
            val rx = ((seed ushr 8) and 0xFFFF) / 65535f
            seed = seed * 1664525 + 1013904223
            val ry = ((seed ushr 8) and 0xFFFF) / 65535f
            seed = seed * 1664525 + 1013904223
            val light = (seed and 1) == 0
            val radius = 0.75f + ((seed ushr 8) and 0xFF) / 255f * 0.8f
            paint.color = if (light) {
                android.graphics.Color.argb(5, 255, 255, 255)
            } else {
                android.graphics.Color.argb(7, 0, 0, 0)
            }
            canvas.drawCircle(rx * TILE, ry * TILE, radius, paint)
        }
        ShaderBrush(ImageShader(bitmap.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

private fun DrawScope.drawFilmGrain(w: Float, h: Float) {
    drawRect(brush = FilmGrain.brush, topLeft = Offset.Zero, size = Size(w, h))
}

/** Subtle sky texture for the phone backdrop and theme cards. Alpha stays very low. */
private fun DrawScope.drawPattern(palette: UiPalette, w: Float, h: Float) {
    val acc = palette.accent
    val acc2 = palette.accent2
    when (palette.pattern) {
        SkyPattern.NONE -> Unit
        SkyPattern.GRID -> {
            val step = w / 7f
            var x = step * 0.5f
            while (x < w) {
                drawLine(acc.copy(alpha = 0.055f), Offset(x, 0f), Offset(x, h), 1.dp.toPx())
                x += step
            }
            var y = step * 0.5f
            while (y < h) {
                drawLine(acc.copy(alpha = 0.045f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
                y += step
            }
        }
        SkyPattern.DOTS -> {
            val step = 32.dp.toPx()
            var row = 0
            var y = step * 0.5f
            while (y < h) {
                var x = if (row % 2 == 0) step * 0.5f else step
                while (x < w) {
                    drawCircle(palette.muted.copy(alpha = 0.14f), 1.4.dp.toPx(), Offset(x, y))
                    x += step
                }
                y += step * 0.86f
                row++
            }
        }
        SkyPattern.SCANLINE -> {
            val step = 5.dp.toPx()
            var y = 0f
            while (y < h) {
                drawLine(acc.copy(alpha = 0.04f), Offset(0f, y), Offset(w, y), 1.dp.toPx())
                y += step
            }
        }
        SkyPattern.DIAGONAL -> {
            val step = w / 6.5f
            var x = -h
            while (x < w) {
                drawLine(acc.copy(alpha = 0.06f), Offset(x, 0f), Offset(x + h * 0.55f, h), 1.1.dp.toPx())
                x += step
            }
        }
        SkyPattern.CONTOUR -> {
            for (i in 1..5) {
                val r = w * 0.16f * i
                drawCircle(acc.copy(alpha = 0.06f), r, Offset(-w * 0.08f, h * 0.96f), style = Stroke(1.1.dp.toPx()))
                if (i <= 4) {
                    drawCircle(acc2.copy(alpha = 0.05f), r, Offset(w * 1.06f, h * 0.06f), style = Stroke(1.1.dp.toPx()))
                }
            }
        }
        SkyPattern.WEAVE -> {
            val step = w / 6.5f
            var x = -h
            while (x < w + h) {
                drawLine(acc.copy(alpha = 0.04f), Offset(x, 0f), Offset(x - h, h), 1.dp.toPx())
                drawLine(acc2.copy(alpha = 0.035f), Offset(x, 0f), Offset(x + h, h), 1.dp.toPx())
                x += step
            }
        }
        SkyPattern.STARS -> {
            for (i in STAR_NX.indices) {
                val c = if (i % 3 == 0) palette.inkText else acc2
                drawCircle(
                    c.copy(alpha = if (i % 3 == 0) 0.34f else 0.46f),
                    STAR_NR[i].dp.toPx() * 0.9f,
                    Offset(w * STAR_NX[i], h * STAR_NY[i])
                )
            }
        }
    }
}

/**
 * Hero/wide card scene: layered sky, lights, texture and the theme's horizon style above the text
 * zone, or the baked studio scene for Blue Hour and the nine bespoke studio colours. The
 * studio stage is drawn only when [studioEntry] is already decoded; until then the cheap palette
 * scene keeps the frame filled, so Compose never decodes artwork on the UI thread.
 */
fun DrawScope.drawThemeCardScene(
    theme: DashTheme,
    palette: UiPalette,
    studioEntry: ThemeStudioArt.Entry? = null
) {
    val w = size.width
    val h = size.height
    if (LiquidChromeArt.isTheme(theme.id)) {
        drawLiquidChromeCard()
        return
    }
    if (theme.id == "bluehour") {
        drawStudioCardScene(w, h, BlueHourStudioArt.stageImage)
        return
    }
    if (ThemeStudioArt.supports(theme.id)) {
        if (studioEntry != null) drawStudioCardScene(w, h, studioEntry.stageImage)
        else drawPaletteCardScene(palette, horizon = false)
        return
    }
    drawPaletteCardScene(palette)
}

/** Cheap vector card sky shared by Heritage cards and studio cards waiting for their stage decode. */
private fun DrawScope.drawPaletteCardScene(palette: UiPalette, horizon: Boolean = true) {
    val w = size.width
    val h = size.height
    drawRect(Brush.verticalGradient(listOf(palette.backdropTop, palette.backdropMid, palette.backdropBottom)))
    val keyCenter = Offset(
        w * (palette.keyX / 526f),
        h * (0.10f + (palette.keyY / 300f) * 0.50f)
    )
    val keyRadius = w * (palette.keyR / 526f) * 0.70f
    drawCircle(glowBrush(palette.glow, keyCenter, keyRadius, 0.95f), keyRadius, keyCenter)
    palette.glow2?.let { g2 ->
        val poolCenter = Offset(w * (palette.poolX / 526f), h * (0.42f + (palette.poolY / 300f) * 0.42f))
        val poolRadius = w * (palette.poolR / 526f) * 0.82f
        drawCircle(glowBrush(g2, poolCenter, poolRadius, 0.9f), poolRadius, poolCenter)
    }
    drawPattern(palette, w, h)
    // Studio themes wait for their baked stage on a calm palette wash: a drawn horizon
    // line here would flash for a frame before the stage arrives.
    if (horizon) drawCardHorizon(palette, h * 0.40f, w)
}

private fun DrawScope.drawCardHorizon(palette: UiPalette, y: Float, w: Float) {
    val hz = palette.horizon
    val hz2 = palette.horizon2 ?: hz
    val lineBrush = Brush.horizontalGradient(
        colors = listOf(Color.Transparent, hz.copy(alpha = 0.92f), hz2.copy(alpha = 0.92f), Color.Transparent),
        startX = 0f, endX = w
    )
    drawOval(
        brush = glowBrush(hz, Offset(w * 0.5f, y), w * 0.55f, 0.30f),
        topLeft = Offset(0f, y - 34f),
        size = Size(w, 68f)
    )
    val thin = 1.2.dp.toPx()
    when (palette.horizonStyle) {
        HorizonStyle.SWEEP -> drawLine(lineBrush, Offset(w * 0.06f, y), Offset(w * 0.94f, y), thin, StrokeCap.Round)
        HorizonStyle.BEAM -> {
            drawRect(
                Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, hz.copy(alpha = 0.24f), hz2.copy(alpha = 0.24f), Color.Transparent),
                    startX = 0f, endX = w
                ),
                topLeft = Offset(0f, y - 5.dp.toPx()), size = Size(w, 10.dp.toPx())
            )
            drawLine(lineBrush, Offset(w * 0.04f, y), Offset(w * 0.96f, y), 1.8.dp.toPx(), StrokeCap.Round)
        }
        HorizonStyle.DOUBLE -> {
            val upper = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, hz.copy(alpha = 0.9f), hz.copy(alpha = 0.9f), Color.Transparent),
                startX = 0f, endX = w
            )
            val lower = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, hz2.copy(alpha = 0.9f), hz2.copy(alpha = 0.9f), Color.Transparent),
                startX = 0f, endX = w
            )
            drawLine(upper, Offset(w * 0.08f, y - 4.dp.toPx()), Offset(w * 0.92f, y - 4.dp.toPx()), thin, StrokeCap.Round)
            drawLine(lower, Offset(w * 0.08f, y + 4.dp.toPx()), Offset(w * 0.92f, y + 4.dp.toPx()), thin, StrokeCap.Round)
        }
        HorizonStyle.DASH -> {
            val segs = 10
            val gap = w * 0.022f
            val segW = (w * 0.88f - gap * (segs - 1)) / segs
            for (i in 0 until segs) {
                val t = i / (segs - 1f)
                val env = sin(Math.PI * t).toFloat().coerceIn(0f, 1f)
                val c = lerp(hz, hz2, t).copy(alpha = (0.9f * env * env).coerceIn(0f, 1f))
                val x0 = w * 0.06f + i * (segW + gap)
                drawLine(c, Offset(x0, y), Offset(x0 + segW, y), 2.2.dp.toPx(), StrokeCap.Round)
            }
        }
        HorizonStyle.WAVE -> {
            val p = Path().apply {
                moveTo(0f, y)
                cubicTo(w * 0.12f, y - 12f, w * 0.38f, y - 12f, w * 0.5f, y)
                cubicTo(w * 0.62f, y + 12f, w * 0.88f, y + 12f, w, y)
            }
            drawPath(p, lineBrush, style = Stroke(2.0.dp.toPx(), cap = StrokeCap.Round))
        }
        HorizonStyle.ARCH -> {
            val p = Path().apply {
                moveTo(0f, y + 5f)
                quadraticTo(w * 0.5f, y - 16f, w, y + 5f)
            }
            drawPath(p, lineBrush, style = Stroke(2.0.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

/** Blue Hour only: negative space and one quiet key light, never a decorative dashboard sky. */
private fun DrawScope.drawBlueHourBackdrop(w: Float, h: Float) {
    drawRect(
        Brush.verticalGradient(
            0f to Color(0xFF040910), 0.45f to Color(0xFF050D17), 1f to Color(0xFF010204)
        )
    )
    val key = Offset(w * 0.82f, h * 0.18f)
    drawCircle(
        Brush.radialGradient(
            0f to Color(0xFF29465F).copy(alpha = 0.20f),
            0.52f to Color(0xFF12283D).copy(alpha = 0.10f), 1f to Color.Transparent,
            center = key, radius = w * 0.72f
        ), w * 0.72f, key
    )
    // A soft pool under the active scene suggests the same studio floor without drawing a line.
    val floor = Offset(w * 0.72f, h * 0.43f)
    drawOval(
        Brush.radialGradient(
            0f to Color(0xFF6D724F).copy(alpha = 0.08f), 1f to Color.Transparent,
            center = floor, radius = w * 0.48f
        ),
        topLeft = Offset(w * 0.24f, h * 0.39f), size = Size(w * 0.96f, h * 0.08f)
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF010204).copy(alpha = 0.42f))),
        topLeft = Offset(0f, h * 0.62f), size = Size(w, h * 0.38f)
    )
}

private fun DrawScope.drawStudioCardScene(w: Float, h: Float, stage: ImageBitmap) {
    val scale = maxOf(w / ThemeStudioArt.STAGE_WIDTH, h / ThemeStudioArt.STAGE_HEIGHT)
    val visW = w / scale
    val visH = h / scale
    val srcX = ((ThemeStudioArt.STAGE_WIDTH - visW) * 0.5f).coerceAtLeast(0f)
    val srcY = ((ThemeStudioArt.STAGE_HEIGHT - visH) * 0.5f).coerceAtLeast(0f)
    drawImage(
        image = stage,
        srcOffset = IntOffset(srcX.roundToInt(), srcY.roundToInt()),
        srcSize = IntSize(visW.roundToInt().coerceAtLeast(1), visH.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
    drawRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color(0xFF010204).copy(alpha = 0.35f))),
        topLeft = Offset(0f, h * 0.55f), size = Size(w, h * 0.45f)
    )
}

/**
 * Baked 448x448 preview for a studio theme card: a focal square crop of that theme's procedural
 * colour field, so every Guerrilla card shows its field without decoding the full-resolution
 * stage. Cover-cropped around the centre to the card's aspect.
 */
internal fun DrawScope.drawStudioCardPreview(image: ImageBitmap, w: Float, h: Float) {
    if (w <= 0f || h <= 0f) return
    val size = ThemeStudioCardArt.SIZE.toFloat()
    val scale = maxOf(w / size, h / size)
    val visW = w / scale
    val visH = h / scale
    val srcX = ((size - visW) * 0.5f).coerceAtLeast(0f)
    val srcY = ((size - visH) * 0.5f).coerceAtLeast(0f)
    drawImage(
        image = image,
        srcOffset = IntOffset(srcX.roundToInt(), srcY.roundToInt()),
        srcSize = IntSize(visW.roundToInt().coerceAtLeast(1), visH.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}

/** Blue Hour's circular editorial roundel: a close crop of its original Twilight Wing mark. */
private fun DrawScope.drawBlueHourStudioMark(cx: Float, cy: Float, span: Float, gold: Color) {
    val r = span * 0.42f
    val clip = Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) }
    clipPath(clip) {
        drawImage(
            image = BlueHourStudioArt.markImage,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(BlueHourStudioArt.MARK_SIZE, BlueHourStudioArt.MARK_SIZE),
            dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
            dstSize = IntSize((r * 2f).roundToInt(), (r * 2f).roundToInt()),
            alpha = 1f,
            filterQuality = FilterQuality.High
        )
    }
    drawCircle(gold.copy(alpha = 0.42f), radius = r, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
}

/**
 * Circular editorial mark for a studio theme: a close crop of the colour field inside the stage,
 * keeping the small hero roundel crisp and readable instead of shrinking the whole 1052x600 scene.
 */
private fun DrawScope.drawStudioThemeMark(
    stage: ImageBitmap,
    cx: Float,
    cy: Float,
    span: Float,
    accent: Color,
    focus: ThemeStudioArt.Focus
) {
    val r = span * 0.42f
    val side = ThemeStudioArt.STAGE_HEIGHT * 0.52f
    val half = side * 0.5f
    val fx = (focus.x * ThemeStudioArt.STAGE_WIDTH).coerceIn(half, ThemeStudioArt.STAGE_WIDTH - half)
    val fy = (focus.y * ThemeStudioArt.STAGE_HEIGHT).coerceIn(half, ThemeStudioArt.STAGE_HEIGHT - half)
    val clip = Path().apply { addOval(Rect(cx - r, cy - r, cx + r, cy + r)) }
    clipPath(clip) {
        drawImage(
            image = stage,
            srcOffset = IntOffset((fx - half).roundToInt(), (fy - half).roundToInt()),
            srcSize = IntSize(side.roundToInt(), side.roundToInt()),
            dstOffset = IntOffset((cx - r).roundToInt(), (cy - r).roundToInt()),
            dstSize = IntSize((r * 2f).roundToInt(), (r * 2f).roundToInt()),
            alpha = 1f,
            filterQuality = FilterQuality.High
        )
    }
    drawCircle(accent.copy(alpha = 0.38f), radius = r, center = Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
}

/**
 * Compact signature mark for [theme.motif], centred on ([cx], [cy]) within a square of side [span].
 * Blue Hour and the nine bespoke studio colours draw a circular crop of their own original studio
 * art, and Heritage palettes keep their traced motif artwork.
 */
fun DrawScope.drawMotifMark(
    theme: DashTheme,
    cx: Float,
    cy: Float,
    span: Float,
    studioEntry: ThemeStudioArt.Entry? = null
) {
    val acc = Color(theme.accent)
    val acc2 = Color(theme.accent2)
    if (LiquidChromeArt.isTheme(theme.id)) {
        drawLiquidChromeMark(cx, cy, span)
        return
    }
    if (theme.id == "bluehour") {
        drawBlueHourStudioMark(cx, cy, span, acc2)
        return
    }
    if (ThemeStudioArt.supports(theme.id)) {
        if (studioEntry != null) drawStudioThemeMark(studioEntry.stageImage, cx, cy, span, acc, ThemeStudioArt.focus(theme.id))
        return
    }
    val hz = Color(theme.horizon ?: theme.accent)
    val hz2 = Color(theme.horizon2 ?: theme.accent2)
    val ink = Color(theme.ink)
    val s = span * 0.5f
    val sw = (span * 0.042f).coerceAtLeast(1.2.dp.toPx())
    when (theme.motif) {
        // Blue Hour and the nine bespoke studio colours return above before any vector drawing.
        ThemeMotif.GUERRILLA, ThemeMotif.PRISM, ThemeMotif.HORNET, ThemeMotif.FLARE, ThemeMotif.GILD,
        ThemeMotif.CHROME, ThemeMotif.PATINA, ThemeMotif.ASH, ThemeMotif.SLASH, ThemeMotif.APEX,
        ThemeMotif.PULSE -> Unit
        ThemeMotif.MADRAS -> {
            clipRect(cx - s, cy - s, cx + s, cy + s) {
                for (k in -3..3) {
                    val off = k * s * 0.5f
                    val c = if (k % 2 == 0) acc else acc2
                    val a = if (k % 2 == 0) 0.9f else 0.68f
                    drawLine(c.copy(alpha = a), Offset(cx + off - s, cy - s), Offset(cx + off + s, cy + s), sw * 0.55f)
                    drawLine(c.copy(alpha = a), Offset(cx + off - s, cy + s), Offset(cx + off + s, cy - s), sw * 0.55f)
                }
            }
        }
        ThemeMotif.SHIFT -> {
            fun wedge(x1: Float, y1: Float, x2: Float, y2: Float, color: Color) {
                val p = Path().apply {
                    moveTo(cx + s * 0.95f, cy - s * 0.65f)
                    lineTo(cx + x1, cy + y1)
                    lineTo(cx + x2, cy + y2)
                    close()
                }
                drawPath(p, color)
            }
            wedge(-s * 0.9f, -s * 0.75f, -s * 0.25f, s * 0.1f, acc.copy(alpha = 0.78f))
            wedge(-s * 0.6f, s * 0.05f, s * 0.05f, s * 0.62f, acc2.copy(alpha = 0.78f))
            wedge(-s * 0.15f, s * 0.35f, s * 0.35f, s * 0.9f, Color(0xFF6FD08C).copy(alpha = 0.76f))
        }
        ThemeMotif.SQUADRON -> {
            drawStar(cx - s * 0.25f, cy - s * 0.08f, s * 0.62f, s * 0.25f, acc.copy(alpha = 0.95f), filled = false, strokeW = sw * 0.9f)
            drawCircle(acc.copy(alpha = 0.4f), s * 0.82f, Offset(cx - s * 0.25f, cy - s * 0.08f), style = Stroke(sw * 0.6f))
            drawLine(acc.copy(alpha = 0.85f), Offset(cx + s * 0.28f, cy - s * 0.55f), Offset(cx + s * 0.95f, cy - s * 0.55f), sw * 0.8f, StrokeCap.Round)
            drawLine(acc.copy(alpha = 0.58f), Offset(cx + s * 0.28f, cy - s * 0.25f), Offset(cx + s * 0.78f, cy - s * 0.25f), sw * 0.8f, StrokeCap.Round)
            drawLine(acc.copy(alpha = 0.36f), Offset(cx + s * 0.28f, cy + s * 0.05f), Offset(cx + s * 0.62f, cy + s * 0.05f), sw * 0.8f, StrokeCap.Round)
        }
        ThemeMotif.TONUP -> {
            // Ton-up cockpit gauge: chrome bezel and sweep ticks, cherry redline arc, cherry
            // needle over a chrome hub.
            drawGaugeMark(cx, cy, s * 0.90f, sw, ink, acc2)
        }
        ThemeMotif.TRICOLOUR -> {
            fun ribbon(x: Float, color: Color) {
                val p = Path().apply {
                    moveTo(cx + x, cy - s * 0.8f)
                    lineTo(cx + x + s * 0.22f, cy - s * 0.8f)
                    lineTo(cx + x + s * 1.02f, cy + s * 0.45f)
                    lineTo(cx + x + s * 0.8f, cy + s * 0.45f)
                    close()
                }
                drawPath(p, color)
            }
            ribbon(-s * 0.95f, acc2.copy(alpha = 0.92f))
            ribbon(-s * 0.62f, ink.copy(alpha = 0.82f))
            ribbon(-s * 0.29f, Color(0xFF4E9BFF).copy(alpha = 0.95f))
            drawStar(cx + s * 0.45f, cy + s * 0.42f, s * 0.38f, s * 0.16f, acc2.copy(alpha = 0.95f), filled = true, strokeW = 0f)
            drawStar(cx + s * 0.72f, cy - s * 0.42f, s * 0.16f, s * 0.07f, acc.copy(alpha = 0.9f), filled = true, strokeW = 0f)
        }
    }
}

/** Compact chrome cockpit gauge with sweep ticks, cherry redline and cherry needle. */
private fun DrawScope.drawGaugeMark(
    cx: Float, cy: Float, r: Float, sw: Float, chrome: Color, cherry: Color
) {
    drawCircle(chrome.copy(alpha = 0.92f), r, Offset(cx, cy), style = Stroke(sw * 0.85f))
    drawCircle(chrome.copy(alpha = 0.30f), r * 0.80f, Offset(cx, cy), style = Stroke(sw * 0.45f))
    for (i in 0..18) {
        val a = Math.toRadians(135.0 + i * 15.0)
        val ca = cos(a).toFloat()
        val sa = sin(a).toFloat()
        val major = i % 3 == 0
        val red = i >= 15
        val r1 = r * 0.92f
        val r2 = r * if (major) 0.66f else 0.76f
        drawLine(
            color = when {
                red -> cherry.copy(alpha = 0.95f)
                major -> chrome.copy(alpha = 0.85f)
                else -> chrome.copy(alpha = 0.48f)
            },
            start = Offset(cx + ca * r1, cy + sa * r1),
            end = Offset(cx + ca * r2, cy + sa * r2),
            strokeWidth = if (major) (sw * 0.9f).coerceAtLeast(1.1f) else sw * 0.55f,
            cap = StrokeCap.Round
        )
    }
    val rr = r * 0.87f
    drawArc(
        cherry.copy(alpha = 0.95f), 15f, 30f, false,
        topLeft = Offset(cx - rr, cy - rr), size = Size(rr * 2f, rr * 2f),
        style = Stroke(sw * 0.8f, cap = StrokeCap.Round)
    )
    val na = Math.toRadians(322.0)
    val nca = cos(na).toFloat()
    val nsa = sin(na).toFloat()
    drawLine(
        cherry, Offset(cx - nca * r * 0.20f, cy - nsa * r * 0.20f),
        Offset(cx + nca * r * 0.68f, cy + nsa * r * 0.68f), sw * 1.2f, StrokeCap.Round
    )
    drawCircle(chrome, (r * 0.12f).coerceAtLeast(sw * 1.1f), Offset(cx, cy))
    drawCircle(cherry, (r * 0.055f).coerceAtLeast(sw * 0.55f), Offset(cx, cy))
}

private fun DrawScope.drawStar(
    cx: Float, cy: Float, outer: Float, inner: Float, color: Color, filled: Boolean, strokeW: Float
) {
    val p = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = Math.toRadians(-90.0 + i * 36.0)
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    if (filled) drawPath(p, color)
    else drawPath(p, color, style = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round))
}
