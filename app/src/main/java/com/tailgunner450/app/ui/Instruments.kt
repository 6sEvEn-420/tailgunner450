package com.tailgunner450.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tailgunner450.app.gdHaptic

/**
 * UI-ONLY gauge ranges. These are display scales for the instrument dials, derived from the
 * dash's documented limits (6 fps ceiling in [com.tailgunner450.app.StreamMode]; 400 kbps highest
 * reference rate, just above the 380 kbps Smooth preset; 55 C thermal ceiling). They never leave
 * the phone UI, are never sent over K1G/RTP and must never be used to configure streaming or
 * pacing. Keeping them here makes every dial fill 0-100% across the real range instead of a
 * made-up 60 fps / 4000 kbps scale.
 */
internal object GaugeScale {
    const val FPS_MAX = 6f
    const val BITRATE_MAX_KBPS = 400f
    const val THERMAL_MAX_C = 55f

    fun fraction(value: Float, max: Float): Float =
        if (max <= 0f || value.isNaN()) 0f else (value / max).coerceIn(0f, 1f)
}

/**
 * Gauge diameter grows with the system font scale so the value and label inside the open arc
 * never clip, capped at 1.35x so three dials plus the ride-lock readout still fit a 360 dp row.
 */
internal fun metricArcDiameterDp(base: Dp, fontScale: Float): Dp =
    base * fontScale.coerceIn(1f, 1.35f)

@Composable
internal fun metricArcDiameter(base: Dp): Dp =
    metricArcDiameterDp(base, LocalDensity.current.fontScale)

/** Small open arc gauge for live stream numbers (fps, bitrate). */
@Composable
fun MetricArc(
    label: String,
    value: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 46.dp
) {
    val f = fraction.coerceIn(0f, 1f)
    val diameter = metricArcDiameter(size)
    Box(modifier.size(diameter), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(diameter)) {
            val stroke = 3.dp.toPx()
            val pad = stroke
            val topLeft = Offset(pad, pad)
            val arcSize = Size(this.size.width - pad * 2, this.size.height - pad * 2)
            drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            if (f > 0f) {
                drawArc(
                    color = color,
                    startAngle = 140f,
                    sweepAngle = 260f * f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                value,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = InkText,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = Muted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Diagnostic progress: label + tabular value above a tiny horizontal bar. */
@Composable
fun ThinBarStat(
    label: String,
    value: String,
    fraction: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary
) {
    val f = fraction.coerceIn(0f, 1f)
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = Muted,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                value,
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = InkText,
                maxLines = 1
            )
        }
        Spacer(Modifier.height(6.dp))
        Canvas(Modifier.fillMaxWidth().height(5.dp)) {
            val r = size.height / 2f
            drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
            if (f > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.72f))),
                    size = Size(size.width * f, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                )
            }
        }
    }
}

/** Thermal thermometer glyph plus headroom bar for the live ride card. */
@Composable
fun BatteryThermalMeter(
    label: String,
    value: String,
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val f = fraction.coerceIn(0f, 1f)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        // Thermometer glyph: the bar shows thermal headroom (the value beside it is °C).
        Canvas(Modifier.size(24.dp)) {
            val stroke = 1.75.dp.toPx()
            val cx = size.width * 0.45f
            val tubeTop = size.height * 0.08f
            val bulbCy = size.height * 0.72f
            val bulbR = size.width * 0.19f
            val tubeW = size.width * 0.20f
            drawRoundRect(
                color = color,
                topLeft = Offset(cx - tubeW / 2f, tubeTop),
                size = Size(tubeW, bulbCy - tubeTop),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(tubeW / 2f, tubeW / 2f),
                style = Stroke(stroke)
            )
            drawCircle(color, radius = bulbR, center = Offset(cx, bulbCy), style = Stroke(stroke))
            // Mercury fill: bulb plus a column rising with the fraction.
            drawCircle(color, radius = bulbR * 0.52f, center = Offset(cx, bulbCy))
            val fillTop = bulbCy - (bulbCy - tubeTop) * f.coerceIn(0f, 1f)
            if (f > 0.02f) {
                drawLine(
                    color,
                    Offset(cx, bulbCy - bulbR * 0.4f),
                    Offset(cx, fillTop),
                    strokeWidth = tubeW * 0.48f,
                    cap = StrokeCap.Round
                )
            }
            // Small tick marks on the right edge of the tube.
            for (i in 0..2) {
                val y = tubeTop + (bulbCy - tubeTop) * (0.16f + i * 0.25f)
                drawLine(
                    color.copy(alpha = 0.55f),
                    Offset(cx + tubeW * 0.85f, y),
                    Offset(size.width * 0.93f, y),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    value,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = InkText,
                    maxLines = 1
                )
            }
            Spacer(Modifier.height(6.dp))
            Canvas(Modifier.fillMaxWidth().height(5.dp)) {
                val r = size.height / 2f
                drawRoundRect(Color.White.copy(alpha = 0.12f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                if (f > 0f) {
                    drawRoundRect(
                        color = color,
                        size = Size(size.width * f, size.height),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                    )
                }
            }
        }
    }
}

/** Dashed arch + plus for the no-wallpaper empty state. */
@Composable
fun DashedArchPlus(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = 1.75.dp.toPx()
        val dashed = Stroke(
            width = stroke,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()), 0f)
        )
        val arch = Path().apply {
            moveTo(w * 0.24f, h * 0.86f)
            lineTo(w * 0.24f, h * 0.46f)
            cubicTo(w * 0.24f, h * 0.18f, w * 0.76f, h * 0.18f, w * 0.76f, h * 0.46f)
            lineTo(w * 0.76f, h * 0.86f)
        }
        drawPath(arch, tint, style = dashed)
        val cx = w * 0.50f
        val cy = h * 0.50f
        drawLine(tint, Offset(cx - w * 0.09f, cy), Offset(cx + w * 0.09f, cy), stroke, StrokeCap.Round)
        drawLine(tint, Offset(cx, cy - w * 0.09f), Offset(cx, cy + w * 0.09f), stroke, StrokeCap.Round)
    }
}

/** Small info affordance for progressive disclosure in section heads. */
@Composable
fun InfoDot(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, description: String = "More info") {
    val pal = LocalUiPalette.current
    val view = LocalView.current
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button) {
                view.gdHaptic(HapticFeedbackConstants.KEYBOARD_TAP)
                onClick()
            }
            .semantics {
                contentDescription = description
                stateDescription = if (expanded) "Expanded" else "Collapsed"
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(if (expanded) pal.accent.copy(alpha = 0.18f) else pal.surfaceElevated.copy(alpha = 0.72f))
                .border(1.dp, if (expanded) pal.accent.copy(alpha = 0.5f) else pal.line, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "i",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp),
                color = if (expanded) pal.accent else Muted
            )
        }
    }
}

/** Crisp play/pause glyph so the transport does not depend on an extended icon pack. */
@Composable
fun PlayPauseGlyph(playing: Boolean, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) {
        if (playing) {
            val barW = size.width * 0.24f
            val gap = size.width * 0.16f
            val x0 = (size.width - (barW * 2 + gap)) / 2f
            drawRoundRect(
                tint,
                topLeft = Offset(x0, size.height * 0.16f),
                size = Size(barW, size.height * 0.68f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW * 0.28f, barW * 0.28f)
            )
            drawRoundRect(
                tint,
                topLeft = Offset(x0 + barW + gap, size.height * 0.16f),
                size = Size(barW, size.height * 0.68f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barW * 0.28f, barW * 0.28f)
            )
        } else {
            val p = Path().apply {
                moveTo(size.width * 0.27f, size.height * 0.16f)
                lineTo(size.width * 0.82f, size.height * 0.50f)
                lineTo(size.width * 0.27f, size.height * 0.84f)
                close()
            }
            drawPath(p, tint)
        }
    }
}
