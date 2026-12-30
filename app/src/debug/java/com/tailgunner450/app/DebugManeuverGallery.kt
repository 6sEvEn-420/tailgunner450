package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Bundle
import android.text.TextPaint
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.Ink
import com.tailgunner450.app.ui.InkText
import com.tailgunner450.app.ui.Muted
import com.tailgunner450.app.ui.SectionHead
import com.tailgunner450.app.ui.Surface1
import java.util.Locale

/**
 * Debug builds only: one scrolling page with every TailGunner Line manoeuvre in [ManeuverSpec],
 * its trigger phrase, the roundabout exit ring (generic + exits 1..19), full 526x300 turn-card
 * samples rendered through [DashRenderer], and each theme's accent on its panel colour. Never
 * included in release builds.
 */
class DebugManeuverGallery : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent { Gallery() }
    }
}

@Composable
private fun Gallery() {
    val theme = DashThemes.byId("bluehour")
    TailGunnerTheme(theme) {
        Column(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(ComposeColor(0xFF101216), Ink, Ink)))
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SectionHead("TailGunner Line preview", "Debug builds only — every manoeuvre glyph, trigger phrase and theme accent")
            Text(
                "48-unit grid · one accent stroke with round caps and joins · 5.2 px stroke in the 52 px " +
                    "turn-card box · India only, right-hand drive and left-hand traffic: U-turns hook right, " +
                    "roundabouts run clockwise from the 6 o'clock entry, unnamed ramps and exits default left.",
                style = MaterialTheme.typography.bodySmall,
                color = Muted
            )

            SectionHead("Turn card on the dash", "526×300 stream frame drawn by DashRenderer at 2× for inspection")
            for (sample in TURN_SAMPLES) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("${sample.nav.kind} — “${sample.caption}”", style = MaterialTheme.typography.labelMedium, color = Muted)
                    DashFrame(theme, sample.nav)
                }
            }

            SectionHead("Turns", "TURN_*, STRAIGHT, DEPART and NAME_CHANGE fold into these")
            SectionCard {
                ManeuverSpec.entries(ManeuverSpec.Group.TURNS).forEach { EntryRow(it, theme.accent) }
            }

            SectionHead("Forks & merges", "“Keep…” and anything “at the fork” get the split-road fork glyph; “slight/bear” stays a gentle curve")
            SectionCard {
                ManeuverSpec.entries(ManeuverSpec.Group.FORKS_MERGES).forEach { EntryRow(it, theme.accent) }
            }

            SectionHead("Ramps & exits", "Unnamed ramps and exits default to the left for India; an explicit “on the right” switches the side")
            SectionCard {
                ManeuverSpec.entries(ManeuverSpec.Group.RAMPS_EXITS).forEach { EntryRow(it, theme.accent) }
            }

            SectionHead("Roundabouts", "Generic enter + exits 1–19; the exit count lives in the kind and, from exit 4 on, as a numeral in the ring")
            RoundaboutGrid(theme.accent)
            RoundaboutNotes()

            SectionHead("Other manoeuvres", "Ferry, arrival and recalculation")
            SectionCard {
                ManeuverSpec.entries(ManeuverSpec.Group.OTHER).forEach { EntryRow(it, theme.accent) }
            }

            SectionHead("Theme accents", "The same 52 px glyphs in every theme's accent on its turn-card panel")
            for (t in DashThemes.all) ThemePanel(t)
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ---------------------------------------------------------------- full turn-card frames

private data class TurnSample(val caption: String, val nav: NavInfo)

private const val PREVIEW_SCALE = 2
private const val NOW_MS = 1_760_000_000_000L

private fun sampleNav(
    kind: String,
    instruction: String,
    road: String,
    turnMeters: Int,
    remainingMeters: Int,
    etaMinutes: Int
): NavInfo = NavInfo(
    active = true,
    instruction = instruction,
    road = road,
    kind = kind,
    glyph = NavParser.glyphFor(kind, instruction),
    turnMeters = turnMeters,
    remainingMeters = remainingMeters,
    etaEpochMs = NOW_MS + etaMinutes * 60_000L
)

private val TURN_SAMPLES = listOf(
    TurnSample(
        "Turn left onto MG Road",
        sampleNav("left", "Turn left onto MG Road", "MG Road", 120, 8400, 18)
    ),
    TurnSample(
        "Keep left onto NH 48",
        sampleNav("keep_left", "Keep left onto NH 48", "NH 48", 300, 21400, 31)
    ),
    TurnSample(
        "Take the exit on the right",
        sampleNav("exit_right", "Take the exit on the right", "Service Rd", 500, 12600, 22)
    ),
    TurnSample(
        "At the roundabout, take the 2nd exit onto NH 48",
        sampleNav("roundabout_exit_2", "At the roundabout, take the 2nd exit onto NH 48", "NH 48", 80, 5300, 11)
    ),
    TurnSample(
        "At the roundabout, take the 12th exit onto Outer Ring Road",
        sampleNav("roundabout_exit_12", "At the roundabout, take the 12th exit onto Outer Ring Road", "Outer Ring Road", 200, 18700, 27)
    ),
    TurnSample(
        "Take the ferry to the island",
        sampleNav("ferry", "Take the ferry to the island", "", 600, 3200, 9)
    ),
    TurnSample(
        "Your destination is on the left",
        sampleNav("arrive", "Your destination is on the left", "", 40, 40, 1)
    )
)

/** Renders one exact 526x300 dash frame in software, scaled by [PREVIEW_SCALE] so vectors stay crisp on the phone. */
private fun renderFrame(theme: DashTheme, nav: NavInfo): Bitmap {
    val bmp = createBitmap(DashRenderer.W * PREVIEW_SCALE, DashRenderer.H * PREVIEW_SCALE, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    canvas.scale(PREVIEW_SCALE.toFloat(), PREVIEW_SCALE.toFloat())
    DashRenderer().draw(
        canvas,
        DashRenderer.FrameState(
            theme = theme,
            navigating = true,
            nav = nav,
            now = NOW_MS,
            clock24h = true
        )
    )
    return bmp
}

@Composable
private fun DashFrame(theme: DashTheme, nav: NavInfo) {
    val bitmap = remember(theme.id, nav) { renderFrame(theme, nav) }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = nav.kind,
        contentScale = ContentScale.FillWidth,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(DashRenderer.W.toFloat() / DashRenderer.H.toFloat())
            .clip(RoundedCornerShape(18.dp))
    )
}

// ---------------------------------------------------------------- glyphs

private class GlyphPaints {
    val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
    val label = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val path = Path()
}

/** One TailGunner Line glyph at [box] with the turn card's 52 px : 5.2 px stroke proportion. */
@Composable
private fun Glyph(kind: String, color: Int, box: Dp = 52.dp) {
    val paints = remember { GlyphPaints() }
    Canvas(Modifier.size(box)) {
        val side = size.minDimension
        ManeuverIcons.draw(
            c = drawContext.canvas.nativeCanvas,
            kind = kind,
            cx = size.width / 2f,
            cy = size.height / 2f,
            box = side,
            color = color,
            width = side * (5.2f / 52f),
            paint = paints.stroke,
            label = paints.label,
            scratch = paints.path
        )
    }
}

@Composable
private fun SectionCard(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Surface1)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        content()
    }
}

@Composable
private fun EntryRow(entry: ManeuverSpec.Entry, accent: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Glyph(entry.kind, accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.label, style = MaterialTheme.typography.titleMedium, color = InkText)
                Spacer(Modifier.width(8.dp))
                Text(entry.kind, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Text("“${entry.triggers.first()}”", style = MaterialTheme.typography.bodySmall, color = Muted)
        }
    }
}

@Composable
private fun RoundaboutGrid(accent: Int) {
    val entries = ManeuverSpec.entries(ManeuverSpec.Group.ROUNDABOUTS)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { entry ->
                    val exit = ManeuverSpec.roundaboutExit(entry.kind)
                    Column(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Surface1)
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Glyph(entry.kind, accent)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (exit > 0) "Exit $exit" else entry.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkText,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                        Text(
                            entry.kind,
                            style = MaterialTheme.typography.labelSmall,
                            color = Muted,
                            textAlign = TextAlign.Center,
                            maxLines = 1
                        )
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RoundaboutNotes() {
    SectionCard {
        val lines = listOf(
            "Enter the roundabout → roundabout",
            "turn left → roundabout_exit_1 · go straight → 2 · turn right → 3 · U-turn → 4",
            "“Take the 2nd exit onto Highway 48” → roundabout_exit_2 (no roundabout word needed)",
            "No exit named, or a count outside 1..19 → generic roundabout"
        )
        lines.forEach {
            Text(it, style = MaterialTheme.typography.bodySmall, color = Muted, modifier = Modifier.padding(vertical = 2.dp))
        }
    }
}

// ---------------------------------------------------------------- theme accents

@Composable
private fun ThemePanel(theme: DashTheme) {
    val panel = ComposeColor(theme.panel)
    val edge = theme.hairline?.let { ComposeColor(it) } ?: ComposeColor(theme.accent).copy(alpha = 0.55f)
    val hex = "#" + Integer.toHexString(theme.accent and 0xFFFFFF).uppercase(Locale.ROOT).padStart(6, '0')
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(panel)
            .border(1.dp, edge, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(theme.name, style = MaterialTheme.typography.titleMedium, color = ComposeColor(theme.ink))
            Spacer(Modifier.width(8.dp))
            Text("$hex · ${theme.id}", style = MaterialTheme.typography.labelSmall, color = ComposeColor(theme.muted))
        }
        val firstRow = listOf("straight", "left", "keep_left", "merge", "exit_left")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            firstRow.forEach { Glyph(it, theme.accent) }
        }
        val secondRow = listOf("roundabout_exit_2", "roundabout_exit_7", "roundabout_exit_12", "ferry", "arrive")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            secondRow.forEach { Glyph(it, theme.accent) }
        }
    }
}
