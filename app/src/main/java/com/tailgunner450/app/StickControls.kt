package com.tailgunner450.app

import android.view.HapticFeedbackConstants
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tailgunner450.app.ui.CardBox
import com.tailgunner450.app.ui.GdMotion
import com.tailgunner450.app.ui.InkText
import com.tailgunner450.app.ui.LocalReduceMotion
import com.tailgunner450.app.ui.LocalUiPalette
import com.tailgunner450.app.ui.Muted
import com.tailgunner450.app.ui.SectionHead

/** The four screens the Tripper joystick can drive, as shown in Media → Stick controls. */
internal enum class StickGuideMode(val title: String) {
    MAP("Map"),
    MEDIA("Media"),
    VOLUME("Volume"),
    CALLS("Calls")
}

private enum class StickGlyph { LR, UP, DOWN, PRESS, BACK, UP_IN }

private data class StickGuideRow(
    val glyph: StickGlyph,
    val gesture: String,
    /** Null renders the live quick-launch choice instead of a fixed action. */
    val action: String?
)

private fun rowsFor(mode: StickGuideMode): List<StickGuideRow> = when (mode) {
    StickGuideMode.MAP -> listOf(
        StickGuideRow(StickGlyph.LR, "Left / right", "Zoom the map in / out"),
        StickGuideRow(StickGlyph.DOWN, "Down", null),
        StickGuideRow(StickGlyph.PRESS, "Press in", "Open the dash media screen"),
        StickGuideRow(StickGlyph.BACK, "Back", "Exit prompt · Yes opens Maps on your phone")
    )
    StickGuideMode.MEDIA -> listOf(
        StickGuideRow(StickGlyph.LR, "Left / right", "Previous / next track"),
        StickGuideRow(StickGlyph.UP, "Up", "Play / pause"),
        StickGuideRow(StickGlyph.DOWN, "Down", "Switch to Volume")
    )
    StickGuideMode.VOLUME -> listOf(
        StickGuideRow(StickGlyph.LR, "Left / right", "Volume down / up"),
        StickGuideRow(StickGlyph.UP, "Up", "Back to Media")
    )
    StickGuideMode.CALLS -> listOf(
        StickGuideRow(StickGlyph.UP_IN, "Up or press in", "Answer incoming call"),
        StickGuideRow(StickGlyph.DOWN, "Down", "End or decline call")
    )
}

private fun footnoteFor(mode: StickGuideMode): String = when (mode) {
    StickGuideMode.MAP -> "Zoom is a real two-finger pinch inside Google Maps."
    StickGuideMode.MEDIA -> "Press in shows a hint on the dash — it never pauses. Back returns to the map."
    StickGuideMode.VOLUME -> "Entering shows the pill hint: ◀ − · ▶ + · ▲ Media. Press in or down pulses it; Back returns to the map."
    StickGuideMode.CALLS -> "Back returns to the map."
}

/**
 * Liquid-glass stick-controls deck for Media → On the dash. One screen's gestures at a time,
 * switched by a glass mode rail; the Map → Down row always reflects the live quick-launch choice.
 */
@Composable
internal fun StickControlsCard(
    quickLaunchEnabled: Boolean,
    quickTarget: LaunchableApp?,
    quickIcon: ImageBitmap?,
    modifier: Modifier = Modifier
) {
    var mode by rememberSaveable { mutableStateOf(StickGuideMode.MAP) }
    CardBox(modifier = modifier.testTag("stickControls")) {
        SectionHead("Stick controls", "What the Tripper joystick does while a ride is running")
        Spacer(Modifier.height(14.dp))
        StickModeRail(selected = mode, onSelect = { mode = it })
        Spacer(Modifier.height(12.dp))
        val reduce = LocalReduceMotion.current
        Crossfade(
            targetState = mode,
            animationSpec = tween(durationMillis = if (reduce) 0 else GdMotion.STATE_MS),
            label = "stickGuideStage"
        ) { shown ->
            StickGuideStage(
                mode = shown,
                quickLaunchEnabled = quickLaunchEnabled,
                quickTarget = quickTarget,
                quickIcon = quickIcon
            )
        }
    }
}

@Composable
private fun StickModeRail(selected: StickGuideMode, onSelect: (StickGuideMode) -> Unit) {
    val pal = LocalUiPalette.current
    val trackShape = RoundedCornerShape(18.dp)
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(trackShape)
            .background(pal.backdropBottom.copy(alpha = 0.58f))
            .border(1.dp, Color.White.copy(alpha = 0.10f), trackShape)
            .selectableGroup()
            .padding(3.dp)
    ) {
        // At large font scales or on narrow cards, give every label two columns of room.
        val twoRows = LocalDensity.current.fontScale > 1.15f || maxWidth < 300.dp
        val rows = if (twoRows) StickGuideMode.entries.chunked(2) else listOf(StickGuideMode.entries)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { m ->
                        StickModeTab(m, selected, onSelect, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StickModeTab(
    mode: StickGuideMode,
    selectedMode: StickGuideMode,
    onSelect: (StickGuideMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val sel = mode == selectedMode
    val primary = MaterialTheme.colorScheme.primary
    val ink = InkText
    val muted = Muted
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val stateMs = if (reduce) 0 else GdMotion.STATE_MS
    val bgTop by animateColorAsState(
        if (sel) primary.copy(alpha = 0.34f) else Color.Transparent,
        tween(stateMs),
        label = "stickTabTop"
    )
    val bgBottom by animateColorAsState(
        if (sel) primary.copy(alpha = 0.12f) else Color.Transparent,
        tween(stateMs),
        label = "stickTabBottom"
    )
    val borderColor by animateColorAsState(
        if (sel) primary.copy(alpha = 0.55f) else Color.Transparent,
        tween(stateMs),
        label = "stickTabBorder"
    )
    val labelColor by animateColorAsState(
        if (sel) ink else muted,
        tween(stateMs),
        label = "stickTabLabel"
    )
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .border(1.dp, borderColor, shape)
            .testTag("stickTab-${mode.name}")
            .selectable(
                selected = sel,
                role = Role.Tab,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                    onSelect(mode)
                }
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            mode.title,
            style = TextStyle(
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Medium,
                letterSpacing = 0.1.sp
            ),
            color = labelColor,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

@Composable
private fun StickGuideStage(
    mode: StickGuideMode,
    quickLaunchEnabled: Boolean,
    quickTarget: LaunchableApp?,
    quickIcon: ImageBitmap?
) {
    val pal = LocalUiPalette.current
    val primary = MaterialTheme.colorScheme.primary
    val ink = InkText
    val muted = Muted
    val stageShape = RoundedCornerShape(19.dp)

    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(stageShape)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.045f), pal.backdropBottom.copy(alpha = 0.42f))
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.08f), stageShape)
                .padding(horizontal = 12.dp, vertical = 3.dp)
        ) {
            rowsFor(mode).forEachIndexed { index, row ->
                if (index > 0) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.075f), thickness = 1.dp)
                }
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StickGlyphBadge(row.glyph)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.gesture.uppercase(),
                            style = TextStyle(
                                fontSize = 9.sp,
                                lineHeight = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.25.sp
                            ),
                            color = muted
                        )
                        Spacer(Modifier.height(2.dp))
                        val action = row.action
                        if (action == null) {
                            MapDownAction(quickLaunchEnabled, quickTarget, quickIcon, ink)
                        } else {
                            Text(
                                action,
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = ink
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(11.dp))
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier
                    .padding(top = 6.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(primary)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                footnoteFor(mode),
                style = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
                color = muted
            )
        }
    }
}

@Composable
private fun MapDownAction(
    quickLaunchEnabled: Boolean,
    quickTarget: LaunchableApp?,
    quickIcon: ImageBitmap?,
    ink: Color
) {
    val style = TextStyle(fontSize = 14.sp, lineHeight = 19.sp, fontWeight = FontWeight.Medium)
    val strongStyle = style.copy(fontWeight = FontWeight.SemiBold)
    when {
        !quickLaunchEnabled -> Text("Re-centre · 3D live view", style = strongStyle, color = ink)
        quickTarget != null -> Row(verticalAlignment = Alignment.CenterVertically) {
            StickLaunchIcon(quickTarget.label, quickIcon, 19.dp)
            Spacer(Modifier.width(6.dp))
            Text(
                "Quick launch · ${quickTarget.label}",
                style = strongStyle,
                color = ink,
                modifier = Modifier.weight(1f)
            )
        }
        else -> Text("Quick launch · app not installed", style = style, color = ink)
    }
}

/** Small circular app icon for the Map → Down row, with an initial fallback when no bitmap exists. */
@Composable
private fun StickLaunchIcon(label: String, icon: ImageBitmap?, size: Dp) {
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
        )
    } else {
        Box(
            Modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                label.trim().take(1).uppercase().ifBlank { "?" },
                style = TextStyle(fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.Bold),
                color = InkText,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StickGlyphBadge(glyph: StickGlyph) {
    val primary = MaterialTheme.colorScheme.primary
    val shape = RoundedCornerShape(12.dp)
    Box(
        Modifier
            .size(38.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(primary.copy(alpha = 0.24f), primary.copy(alpha = 0.10f))))
            .border(1.dp, primary.copy(alpha = 0.34f), shape),
        contentAlignment = Alignment.Center
    ) {
        StickGestureGlyph(glyph, lerp(primary, Color.White, 0.40f), Modifier.size(18.dp))
    }
}

/** Joystick gesture marks drawn in a 16-unit box so they stay crisp at any density. */
@Composable
private fun StickGestureGlyph(glyph: StickGlyph, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val s = minOf(w, h)
        val stroke = Stroke(width = s * 0.125f, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun p(x: Float, y: Float) = Offset((x / 16f) * w, (y / 16f) * h)
        fun poly(vararg pts: Pair<Float, Float>): Path = Path().apply {
            pts.forEachIndexed { index, pair ->
                val o = p(pair.first, pair.second)
                if (index == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y)
            }
        }

        when (glyph) {
            StickGlyph.LR -> {
                drawPath(poly(6.2f to 3.6f, 2.4f to 8f, 6.2f to 12.4f), tint, style = stroke)
                drawPath(poly(9.8f to 3.6f, 13.6f to 8f, 9.8f to 12.4f), tint, style = stroke)
                drawCircle(tint, radius = s * 0.05f, center = p(8f, 8f))
            }
            StickGlyph.UP -> drawPath(poly(3.6f to 10.2f, 8f to 5.4f, 12.4f to 10.2f), tint, style = stroke)
            StickGlyph.DOWN -> drawPath(poly(3.6f to 5.8f, 8f to 10.6f, 12.4f to 5.8f), tint, style = stroke)
            StickGlyph.PRESS -> {
                drawCircle(tint, radius = s * 0.32f, center = p(8f, 8f), style = stroke)
                drawCircle(tint, radius = s * 0.115f, center = p(8f, 8f))
            }
            StickGlyph.UP_IN -> {
                drawPath(poly(3.6f to 7.8f, 8f to 3.6f, 12.4f to 7.8f), tint, style = stroke)
                drawCircle(tint, radius = s * 0.11f, center = p(8f, 11.8f))
            }
            StickGlyph.BACK -> {
                val curve = Path().apply {
                    val a = p(12.4f, 4.8f)
                    val c = p(7.6f, 4.8f)
                    val d = p(4.8f, 7.8f)
                    val e = p(4.8f, 11.4f)
                    moveTo(a.x, a.y)
                    quadraticTo(c.x, c.y, d.x, d.y)
                    lineTo(e.x, e.y)
                }
                drawPath(curve, tint, style = stroke)
                drawPath(poly(2.8f to 9.2f, 4.9f to 11.6f, 7.1f to 9.2f), tint, style = stroke)
            }
        }
    }
}
