package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withClip
import androidx.core.graphics.withSave
import androidx.core.graphics.withScale
import androidx.core.graphics.withTranslation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Everything shown inside the 526x300 stream. Pure Canvas drawing so the exact same code paints
 * the hardware canvas going to the encoder and the bitmap preview on the phone.
 *
 * Geometry comes from a field-measured Tripper Dash reference: the round glass shows a circle
 * centred at (262, 263) with radius 264 inside the 526x300 frame. The dash's own turn disc
 * (centre 79,228 radius 68) is never drawn because the route card always suppresses the dash
 * bubble (glyph 0xFF); our turn card takes its place at the top centre.
 */
class DashRenderer {
    data class FrameState(
        val theme: DashTheme = DashThemes.all.first(),
        val wallpaper: Bitmap? = null,
        val focusX: Float = 0.5f,
        val focusY: Float = 0.5f,
        val zoom: Float = 1f,
        val clock24h: Boolean = true,
        val showDate: Boolean = true,
        val now: Long = System.currentTimeMillis(),
        val linkLabel: String = "Not connected",
        val linkLive: Boolean = false,
        val simulator: Boolean = false,
        val batteryPct: Int = -1,
        val charging: Boolean = false,
        val media: MediaInfo = MediaInfo(),
        /** Scaled cover art for [media] only; null when absent or still loading. */
        val albumArt: Bitmap? = null,
        /** True while Album art on the dash is on and a title-bearing media session exists. */
        val nowPlaying: Boolean = false,
        val nowPlayingStage: Bitmap? = null,
        val nowPlayingBackdrop: Bitmap? = null,
        val nowPlayingAccent: Int = 0,
        val nowPlayingPaused: Boolean = false,
        val nowPlayingProgress: Float = -1f,
        val nowPlayingTitle: String = "",
        val nowPlayingArtist: String = "",
        val nowPlayingTitleW: Float = 0f,
        val nowPlayingSepW: Float = 0f,
        val nowPlayingArtistW: Float = 0f,
        val call: CallInfo = CallInfo(),
        val navigating: Boolean = false,
        val nav: NavInfo = NavInfo(),
        val mapsFrame: Bitmap? = null,
        val mapsSrc: Rect? = null,
        val toast: String? = null,
        /** Ride safety state; LIVE keeps the normal frame, OFF_DASH is preview-only and also normal. */
        val health: RideHealthState = RideHealthState.LIVE,
        /** Home-screen presentation detail; navigation, calls and toasts are identical in every mode. */
        val mode: DashMode = DashMode.FULL,
        /** Play the theme's 16 s MP4 film in Full mode instead of its poster PNG (hardware canvas only). */
        val liveWallpaper: Boolean = false,
        /** Monotonic stream seconds; aligns the looping theme film with the 6 fps dash stream. */
        val livePhase: Float = 0f,
        /**
         * Full mode: leave the background transparent and draw only the overlay (clock, date,
         * media, status). The phone preview layers the theme film or poster underneath.
         */
        val transparentBackground: Boolean = false,
        /** Resolved volume-mode pill; null draws nothing. */
        val volumePill: VolumePillVisual? = null
    )

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val text = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dst = RectF(0f, 0f, W.toFloat(), H.toFloat())
    private val src = RectF()
    private val srcI = Rect()
    /** Application context for opening the bundled raw MP4 theme films on the hardware stream. */
    @Volatile
    private var videoContext: Context? = null
    /** Ride-thread decoder for the active theme film; never shared with the UI preview player. */
    private var videoDecoder: ThemeVideoDashDecoder? = null
    private var videoThemeId: String? = null
    private var videoAnnounced = false
    private var videoFallbackLogged = false
    private val tmpRect = RectF()
    private val tmpPath = Path()
    private val chipText = arrayOf("", "", "")
    private val chipColor = IntArray(3)
    // Volume pill: cached "level/max" readout so the render loop does not allocate every frame.
    private var volumeReadout = ""
    private var volumeReadoutLevel = Int.MIN_VALUE
    private var volumeReadoutMax = Int.MIN_VALUE


    // Now Playing's cover-accent underglow, rebuilt only when the track accent changes.
    private var nowPlayingAccent = 0
    private var nowPlayingGlow: RadialGradient? = null
    private val nowPlayingBars = floatArrayOf(46f, 82f, 62f, 96f, 72f, 52f)

    // Typeface.create() parses system font config on every call; keep the faces we use cached.
    private val boldFace = Typeface.create("sans-serif", Typeface.BOLD)
    private val normalFace = Typeface.create("sans-serif", Typeface.NORMAL)
    private val mediumFace = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    private val condensedFace = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val serifFace = Typeface.create("serif", Typeface.BOLD)
    private val monoFace = Typeface.create("monospace", Typeface.BOLD)
    private val blackFace = Typeface.create("sans-serif-black", Typeface.NORMAL)

    private fun clockFace(face: ThemeFace): Typeface = when (face) {
        ThemeFace.GROTESK -> boldFace
        ThemeFace.CONDENSED -> condensedFace
        ThemeFace.SERIF -> serifFace
        ThemeFace.MONO -> monoFace
        ThemeFace.BLACK -> blackFace
    }

    /** Numeral paint for numbered roundabout exits; [ManeuverIcons.draw] sets colour and size itself. */
    private val iconText = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = boldFace
        textAlign = Paint.Align.CENTER
    }

    private val timeFormat24 = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val timeFormat12 = SimpleDateFormat("h:mm", Locale.getDefault())
    private val dateFormat = SimpleDateFormat("EEE, d MMM", Locale.getDefault())

    fun draw(canvas: Canvas, s: FrameState) {
        if (s.navigating) {
            when (s.health) {
                // The link is gone: never present the held map or turn guidance as live.
                RideHealthState.LINK_DOWN -> paintLinkDownSlate(canvas, s)
                // Maps stopped repainting after a redraw request: darken the last frame and warn
                // instead of showing turn/road/ETA as if it were current.
                RideHealthState.MAP_STALE -> paintMapStale(canvas, s)
                // The map itself is fresh but guidance has fallen behind motion: keep the map,
                // drop the stale turn card and ETA chip.
                RideHealthState.GUIDANCE_STALE -> paintMaps(canvas, s)
                // A redraw is in flight inside the 2 s window: keep current content, add a chip.
                RideHealthState.UPDATING -> {
                    paintMaps(canvas, s)
                    if (s.nav.active) paintNavOverlay(canvas, s)
                    paintUpdatingMapChip(canvas, s)
                }
                // LIVE is the normal live frame. OFF_DASH is preview-only and leaves the normal
                // rendering path untouched.
                RideHealthState.LIVE, RideHealthState.OFF_DASH -> {
                    paintMaps(canvas, s)
                    if (s.nav.active) paintNavOverlay(canvas, s)
                }
            }
        } else {
            paintHome(canvas, s)
        }
        // The volume pill docks on the lowest clear band of the screen underneath.
        s.volumePill?.let { paintVolumePill(canvas, s, it) }
        // Calls and toasts are last so they keep precedence over every safety state.
        if (s.call.phase != CallPhase.IDLE) paintCallPill(canvas, s)
        s.toast?.let { paintToast(canvas, s, it) }
    }

    // ------------------------------------------------------------------ home

    private fun paintHome(c: Canvas, s: FrameState) {
        val th = s.theme
        if (s.nowPlaying) { paintNowPlaying(c, s); return }
        // The nine bespoke studio themes and procedural Liquid Chrome re-layer the three home modes:
        // Minimal keeps the old City sky gradient and full info layer, City keeps the old Full
        // sky/motif/horizon/rings, and Full shows the artwork. Blue Hour and Heritage keep the
        // original modes.
        val studio = ThemeStudioArt.supports(th.id)
        val procedural = LiquidChromeArt.isTheme(th.id)
        val artTheme = studio || procedural
        if (s.mode == DashMode.MINIMAL) {
            if (!artTheme) {
                // Cheapest home: flat theme background and the clock only; no date, media, hint or status.
                c.drawColor(th.bgBottom)
                if (s.call.phase == CallPhase.IDLE) paintClock(c, s, showDate = false)
                return
            }
            // Studio colours: the previous City layer, with the full info layer below.
            paintSkyGradient(c, th)
        } else if (s.mode == DashMode.CITY) {
            if (artTheme) {
                // Studio-like colours: the previous Full sky, motif, horizon and rings, ignoring wallpaper.
                paintSky(c, th)
                paintHorizon(c, th)
                paintRings(c, th)
            } else {
                // Cheaper home: vertical sky gradient only (no wallpaper, glow, pattern, motif, horizon or rings).
                paintSkyGradient(c, th)
            }
        } else if (!s.transparentBackground) {
            c.drawColor(Color.BLACK)
            val wp = s.wallpaper
            if (wp != null && !wp.isRecycled) {
                drawWallpaper(c, wp, s.focusX, s.focusY, s.zoom)
                // Legibility scrims at the top (clock) and the bottom (status row).
                fill.shader = LinearGradient(0f, 0f, 0f, H * 0.50f, withAlpha(th.scrim, 0xB3), withAlpha(th.scrim, 0x00), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, W.toFloat(), H * 0.50f, fill)
                fill.shader = LinearGradient(0f, H * 0.62f, 0f, H.toFloat(), withAlpha(th.scrim, 0x00), withAlpha(th.scrim, 0xCC), Shader.TileMode.CLAMP)
                c.drawRect(0f, H * 0.62f, W.toFloat(), H.toFloat(), fill)
                fill.shader = null
            } else if (ThemeVideo.supports(th.id)) {
                paintThemeVideo(c, th, s)
            } else {
                paintSky(c, th)
                paintHorizon(c, th)
                paintRings(c, th)
            }
        }

        // Clock + date, or the call pill in the same top slot.
        if (s.call.phase == CallPhase.IDLE) paintClock(c, s, showDate = s.showDate)

        val hasCall = s.call.phase != CallPhase.IDLE
        // Media card on the left (kept below the clock and clear of the rim).
        if (!hasCall) {
            if (s.media.available) {
                paintMediaCard(c, s)
            } else {
                // Quiet hint for the first ride: small gradient accent rule + tagline. It sits on
                // the same 263 axis as the clock for every theme, in the clear band between the
                // date and the studio bike, so it reads as centred rather than hugging the tail.
                val hintX = 263f
                fill.shader = LinearGradient(
                    hintX - 21f, 0f, hintX + 21f, 0f,
                    intArrayOf(withAlpha(th.accent, 0), withAlpha(th.accent, 230), withAlpha(th.accent2, 230), withAlpha(th.accent2, 0)),
                    floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRoundRect(hintX - 21f, 120.4f, hintX + 21f, 123f, 1.3f, 1.3f, fill)
                fill.shader = null
                text.typeface = mediumFace
                text.textSize = 14f
                text.textAlign = Paint.Align.CENTER
                text.color = blend(th.ink, th.bgBottom, 0.35f)
                c.drawText("Ready when you are", hintX, 138f, text)
            }
        }

        paintStatusRow(c, s)
    }

    /** Cached accent underglow for the Now Playing sleeve; rebuilt only when the cover accent changes. */
    private fun nowPlayingGlow(accent: Int): RadialGradient? {
        val rgb = accent and 0x00FFFFFF
        if (rgb == 0) return null
        if (nowPlayingGlow == null || nowPlayingAccent != rgb) {
            nowPlayingGlow = RadialGradient(
                263f, 214f, 190f,
                intArrayOf(withAlpha(rgb, 92), withAlpha(rgb, 26), withAlpha(rgb, 0)),
                floatArrayOf(0f, 0.52f, 1f), Shader.TileMode.CLAMP
            )
            nowPlayingAccent = rgb
        }
        return nowPlayingGlow
    }

    /**
     * Album-art takeover for the dash home: cover wash, full square sleeve, frosted capsule with
     * fitted title and artist, and an accent hairline with no knob. No clock or status row.
     * Every draw uses pre-sized bitmaps and scratch rects; nothing is measured, blurred or allocated
     * per frame beyond small Paint state writes (the glow shader is cached per accent).
     */
    private fun paintNowPlaying(c: Canvas, s: FrameState) {
        val L = NowPlayingLayout
        val th = s.theme
        val stage = s.nowPlayingStage?.takeIf { !it.isRecycled && it.width > 0 }
        val backdrop = s.nowPlayingBackdrop?.takeIf { !it.isRecycled && it.width > 0 }
        val accentColor = if (stage != null) s.nowPlayingAccent else th.accent

        // 1. Ambient wash from the cover, or a quiet theme wash while the cover decodes.
        if (backdrop != null) {
            srcI.set(0, 0, backdrop.width, backdrop.height)
            bitmapPaint.alpha = 255
            c.drawBitmap(backdrop, srcI, dst, bitmapPaint)
        } else {
            c.drawColor(blend(th.bgTop, th.bgBottom, 0.55f))
            fill.shader = RadialGradient(
                263f, 180f, 260f,
                intArrayOf(withAlpha(th.glow, 190), withAlpha(th.glow, 0)),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(dst, fill)
            fill.shader = null
        }
        // Soft bottom scrim so the capsule sits on glass, not on busy cover detail.
        fill.shader = LinearGradient(
            0f, 196f, 0f, H.toFloat(),
            intArrayOf(0x00000000, 0x99000000.toInt()), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 196f, W.toFloat(), H.toFloat(), fill)
        fill.shader = null

        // 2. Accent underglow behind the sleeve (real art with accent); theme glow for placeholder.
        if (stage != null) {
            val glow = nowPlayingGlow(accentColor)
            if (glow != null) {
                fill.shader = glow
                c.drawRect(dst, fill)
                fill.shader = null
            }
        } else {
            fill.shader = RadialGradient(
                263f, 200f, 185f,
                intArrayOf(withAlpha(th.accent, 72), withAlpha(th.accent, 0)),
                null, Shader.TileMode.CLAMP
            )
            c.drawRect(dst, fill)
            fill.shader = null
        }

        val sx0 = L.SLEEVE_X
        val sy0 = L.SLEEVE_Y
        val sx1 = sx0 + L.SLEEVE_SIZE
        val sy1 = sy0 + L.SLEEVE_SIZE

        // 3. Layered shadow under the square sleeve (no blur pass).
        fill.color = 0x34000000
        c.drawRoundRect(sx0 - 9f, sy0 + 12f, sx1 + 9f, sy1 + 14f, 18f, 18f, fill)
        fill.color = 0x4A000000
        c.drawRoundRect(sx0 - 4f, sy0 + 7f, sx1 + 4f, sy1 + 9f, 12f, 12f, fill)

        // 4. Full square sleeve (no corners, no border) or the equaliser placeholder tile.
        if (stage != null) {
            srcI.set(0, 0, stage.width, stage.height)
            bitmapPaint.alpha = 255
            tmpRect.set(sx0, sy0, sx1, sy1)
            c.drawBitmap(stage, srcI, tmpRect, bitmapPaint)
        } else {
            fill.color = withAlpha(th.accent, 30)
            c.drawRect(sx0, sy0, sx1, sy1, fill)
            stroke.color = withAlpha(th.accent, 76)
            stroke.strokeWidth = 1.2f
            c.drawRect(sx0 + 0.6f, sy0 + 0.6f, sx1 - 0.6f, sy1 - 0.6f, stroke)
            val bars = nowPlayingBars
            val bw = 12f
            val stepB = 23f
            val groupW = (bars.size - 1) * stepB + bw
            val bx = 263f - groupW / 2f
            val baseY = sy0 + L.SLEEVE_SIZE * 0.68f
            for (i in bars.indices) {
                val h = if (s.media.playing) {
                    bars[i] * (0.62f + 0.38f * sin(s.now / 220.0 + i * 0.9).toFloat())
                } else {
                    bars[i] * 0.66f
                }
                fill.color = if (i == 3) (th.horizon ?: th.accent2) else th.accent
                c.drawRoundRect(bx + i * stepB, baseY - h, bx + i * stepB + bw, baseY, bw / 2f, bw / 2f, fill)
            }
        }

        // 5. Paused: dimmed sleeve + centred glass pause badge (no pulse, no spinner).
        if (s.nowPlayingPaused) {
            fill.color = 0x8E000000.toInt()
            c.drawRect(sx0, sy0, sx1, sy1, fill)
            val pcx = 263f
            val pcy = sy0 + L.SLEEVE_SIZE / 2f
            fill.color = 0xCC0A0C11.toInt()
            c.drawCircle(pcx, pcy, 28f, fill)
            stroke.color = withAlpha(blend(accentColor, Color.WHITE, 0.55f), 150)
            stroke.strokeWidth = 1.2f
            c.drawCircle(pcx, pcy, 28f, stroke)
            fill.color = 0xFFFFFFFF.toInt()
            c.drawRoundRect(pcx - 8.5f, pcy - 11f, pcx - 2.5f, pcy + 11f, 2f, 2f, fill)
            c.drawRoundRect(pcx + 2.5f, pcy - 11f, pcx + 8.5f, pcy + 11f, 2f, 2f, fill)
        }

        // 6. Frosted dark-glass capsule with a cover-tinted hairline.
        fill.color = 0xB4080A0F.toInt()
        c.drawRoundRect(L.CAPSULE_X, L.CAPSULE_Y, L.CAPSULE_X + L.CAPSULE_W, L.CAPSULE_Y + L.CAPSULE_H, L.CAPSULE_RADIUS, L.CAPSULE_RADIUS, fill)
        stroke.color = withAlpha(blend(accentColor, Color.WHITE, 0.55f), 92)
        stroke.strokeWidth = 0.9f
        c.drawRoundRect(L.CAPSULE_X, L.CAPSULE_Y, L.CAPSULE_X + L.CAPSULE_W, L.CAPSULE_Y + L.CAPSULE_H, L.CAPSULE_RADIUS, L.CAPSULE_RADIUS, stroke)
        fill.shader = LinearGradient(
            L.CAPSULE_X + L.CAPSULE_RADIUS, 0f, L.CAPSULE_X + L.CAPSULE_W - L.CAPSULE_RADIUS, 0f,
            intArrayOf(0x00FFFFFF, 0x22FFFFFF, 0x00FFFFFF), null, Shader.TileMode.CLAMP
        )
        c.drawRect(
            L.CAPSULE_X + L.CAPSULE_RADIUS, L.CAPSULE_Y + 0.8f,
            L.CAPSULE_X + L.CAPSULE_W - L.CAPSULE_RADIUS, L.CAPSULE_Y + 1.8f, fill
        )
        fill.shader = null

        // 7. Single-line caption: title [· artist], the whole group centred inside the capsule.
        val hasArtist = s.nowPlayingArtist.isNotEmpty()
        val total = s.nowPlayingTitleW + (if (hasArtist) s.nowPlayingSepW + s.nowPlayingArtistW else 0f)
        var tx = L.TEXT_CX - total / 2f
        text.textAlign = Paint.Align.LEFT
        text.letterSpacing = 0f
        text.fontFeatureSettings = ""
        text.typeface = mediumFace
        text.textSize = L.TITLE_SIZE
        text.color = 0xF2FFFFFF.toInt()
        if (s.nowPlayingTitle.isNotEmpty()) c.drawText(s.nowPlayingTitle, tx, L.TEXT_BASELINE, text)
        if (hasArtist) {
            tx += s.nowPlayingTitleW
            text.typeface = normalFace
            text.textSize = L.ARTIST_SIZE
            text.color = 0x99FFFFFF.toInt()
            c.drawText(L.SEPARATOR, tx, L.TEXT_BASELINE, text)
            tx += s.nowPlayingSepW
            text.color = 0xFFB8BDC8.toInt()
            c.drawText(s.nowPlayingArtist, tx, L.TEXT_BASELINE, text)
        }

        // 8. Accent hairline inside the capsule bottom; no knob or dot. Unknown duration (live)
        // hides the hairline and shows one quiet live dot while playing.
        if (s.nowPlayingProgress >= 0f) {
            fill.color = 0x2EFFFFFF
            c.drawRoundRect(
                L.PROGRESS_X0, L.PROGRESS_TOP, L.PROGRESS_X1, L.PROGRESS_TOP + L.PROGRESS_H,
                L.PROGRESS_H / 2f, L.PROGRESS_H / 2f, fill
            )
            val px1 = L.PROGRESS_X0 + (L.PROGRESS_X1 - L.PROGRESS_X0) * s.nowPlayingProgress.coerceIn(0f, 1f)
            if (px1 > L.PROGRESS_X0 + 0.5f) {
                fill.color = withAlpha(accentColor, if (s.nowPlayingPaused) 150 else 240)
                c.drawRoundRect(
                    L.PROGRESS_X0, L.PROGRESS_TOP, px1, L.PROGRESS_TOP + L.PROGRESS_H,
                    L.PROGRESS_H / 2f, L.PROGRESS_H / 2f, fill
                )
            }
        } else if (!s.nowPlayingPaused) {
            fill.color = 0xFFFF5A4F.toInt()
            c.drawCircle(L.PROGRESS_X1 - 3f, L.PROGRESS_TOP + 1f, 2.4f, fill)
        }
    }

    /** Clock and optional date in the top-centre slot, shared by all home presentation modes. */
    private fun paintClock(c: Canvas, s: FrameState, showDate: Boolean) {
        val th = s.theme
        val now = Date(s.now)
        val time = (if (s.clock24h) timeFormat24 else timeFormat12).format(now)
        text.typeface = clockFace(th.face)
        text.textSize = 68f
        text.color = th.ink
        text.textAlign = Paint.Align.CENTER
        text.letterSpacing = -0.02f
        text.fontFeatureSettings = "tnum"
        c.drawText(time, 263f, 88f, text)
        if (showDate) {
            text.typeface = mediumFace
            text.textSize = 15f
            text.color = th.subInk ?: blend(th.accent, th.ink, 0.25f)
            text.letterSpacing = 0.14f
            text.fontFeatureSettings = ""
            val d = dateFormat.format(now).uppercase(Locale.getDefault())
            c.drawText(d, 263f, 113f, text)
        }
        text.letterSpacing = 0f
    }

    /**
     * Home-screen sky. Palettes without [DashTheme.bgMid] or [DashTheme.glow2] run the original
     * path byte-for-byte: a vertical two-stop gradient overpainted by one opaque radial pool
     * (glow to bgBottom). Layered palettes keep the vertical gradient visible (three stops when
     * bgMid is set) and lay a translucent key light and a second pool at the positions the theme
     * chooses, then the theme's texture ([paintPattern]) and signature artwork ([paintMotif]).
     */
    private fun paintSky(c: Canvas, th: DashTheme) {
        paintSkyGradient(c, th)
        val g2 = th.glow2
        if (th.bgMid == null && g2 == null) {
            fill.shader = RadialGradient(263f, 70f, 300f, intArrayOf(th.glow, th.bgBottom), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            c.drawRect(dst, fill)
        } else {
            fill.shader = RadialGradient(
                th.keyX, th.keyY, th.keyR,
                intArrayOf(withAlpha(th.glow, 255), withAlpha(th.glow, 0)),
                floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
            )
            c.drawRect(dst, fill)
            if (g2 != null) {
                fill.shader = RadialGradient(
                    th.poolX, th.poolY, th.poolR,
                    intArrayOf(withAlpha(g2, 230), withAlpha(g2, 0)),
                    floatArrayOf(0f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRect(dst, fill)
            }
            fill.shader = null
            paintPattern(c, th)
            paintMotif(c, th)
        }
        fill.shader = null
    }

    /** The sky gradient alone, also used behind a missing map frame in navigation. */
    private fun paintSkyGradient(c: Canvas, th: DashTheme) {
        val mid = th.bgMid
        fill.shader = if (mid != null) {
            LinearGradient(
                0f, 0f, 0f, H.toFloat(),
                intArrayOf(th.bgTop, mid, th.bgBottom),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
            )
        } else {
            LinearGradient(0f, 0f, 0f, H.toFloat(), th.bgTop, th.bgBottom, Shader.TileMode.CLAMP)
        }
        c.drawRect(dst, fill)
        fill.shader = null
    }

    /** Subtle sky texture under the motif. Alpha stays low so every text layer keeps its contrast. */
    private fun paintPattern(c: Canvas, th: DashTheme) {
        val acc = th.accent
        when (th.pattern) {
            SkyPattern.NONE -> Unit
            SkyPattern.GRID -> {
                fill.color = withAlpha(acc, 12)
                var x = 0f
                while (x <= W.toFloat()) {
                    c.drawRect(x, 0f, x + 1f, H.toFloat(), fill)
                    x += 43.8f
                }
                var y = 0f
                while (y <= H.toFloat()) {
                    c.drawRect(0f, y, W.toFloat(), y + 1f, fill)
                    y += 42.8f
                }
            }
            SkyPattern.DOTS -> {
                fill.color = withAlpha(th.muted, 40)
                var row = 0
                var y = 20f
                while (y < H) {
                    var x = if (row % 2 == 0) 20f else 39f
                    while (x < W) {
                        c.drawCircle(x, y, 1.5f, fill)
                        x += 38f
                    }
                    y += 38f
                    row++
                }
            }
            SkyPattern.SCANLINE -> {
                fill.color = withAlpha(acc, 10)
                var y = 0f
                while (y < H.toFloat()) {
                    c.drawRect(0f, y, W.toFloat(), y + 1f, fill)
                    y += 6f
                }
            }
            SkyPattern.DIAGONAL -> {
                stroke.color = withAlpha(acc, 15)
                stroke.strokeWidth = 1.2f
                var x0 = -180f
                while (x0 < W) {
                    c.drawLine(x0, 0f, x0 + 150f, H.toFloat(), stroke)
                    x0 += 46f
                }
            }
            SkyPattern.CONTOUR -> {
                stroke.strokeWidth = 1.2f
                stroke.color = withAlpha(acc, 18)
                for (r in CONTOUR_A) c.drawCircle(0f, H.toFloat(), r, stroke)
                stroke.color = withAlpha(th.accent2, 14)
                for (r in CONTOUR_B) c.drawCircle(W.toFloat(), 0f, r, stroke)
            }
            SkyPattern.WEAVE -> {
                stroke.strokeWidth = 1.1f
                stroke.color = withAlpha(acc, 11)
                var x0 = -300f
                while (x0 < W) {
                    c.drawLine(x0, 0f, x0 + H.toFloat(), H.toFloat(), stroke)
                    x0 += 58f
                }
                x0 = 0f
                while (x0 < W + H) {
                    c.drawLine(x0, 0f, x0 - H.toFloat(), H.toFloat(), stroke)
                    x0 += 58f
                }
            }
            SkyPattern.STARS -> {
                for (i in STAR_X.indices) {
                    fill.color = withAlpha(if (i % 3 == 0) th.ink else th.accent2, if (i % 3 == 0) 86 else 120)
                    c.drawCircle(STAR_X[i], STAR_Y[i], STAR_R[i], fill)
                }
            }
        }
    }

    /**
     * Signature artwork for each palette, drawn in the clear corner zones around the clock and
     * media card (top-left, top-right and the right flank) so it never fights the readouts.
     */
    private fun paintMotif(c: Canvas, th: DashTheme) {
        val acc = th.accent
        val acc2 = th.accent2
        val hz = th.horizon ?: acc
        val sub = th.subInk ?: acc2
        when (th.motif) {
            // Blue Hour is drawn above by its Optical Gyroid world.
            ThemeMotif.GUERRILLA -> Unit
            ThemeMotif.PRISM -> {
                // Porcelain shards refracting through the top-right corner.
                tmpPath.reset()
                tmpPath.moveTo(388f, 18f); tmpPath.lineTo(420f, 18f); tmpPath.lineTo(500f, 104f); tmpPath.lineTo(468f, 104f); tmpPath.close()
                fill.color = withAlpha(acc, 44); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(432f, 10f); tmpPath.lineTo(445f, 10f); tmpPath.lineTo(516f, 88f); tmpPath.lineTo(503f, 88f); tmpPath.close()
                fill.color = withAlpha(acc2, 84); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(412f, 108f); tmpPath.lineTo(434f, 108f); tmpPath.lineTo(488f, 166f); tmpPath.lineTo(466f, 166f); tmpPath.close()
                fill.color = withAlpha(hz, 40); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(34f, 34f); tmpPath.lineTo(58f, 34f); tmpPath.lineTo(34f, 64f); tmpPath.close()
                fill.color = withAlpha(hz, 46); c.drawPath(tmpPath, fill)
                stroke.color = withAlpha(acc2, 70)
                stroke.strokeWidth = 1.6f
                c.drawLine(34f, 86f, 118f, 86f, stroke)
                c.drawLine(34f, 94f, 92f, 94f, stroke)
            }
            ThemeMotif.HORNET -> {
                // Wasp stripes in both top corners and a small violet sting.
                for (i in 0 until 4) {
                    val x0 = 26f + i * 16f
                    tmpPath.reset()
                    tmpPath.moveTo(x0, 26f); tmpPath.lineTo(x0 + 7f, 26f); tmpPath.lineTo(x0 + 49f, 84f); tmpPath.lineTo(x0 + 42f, 84f); tmpPath.close()
                    fill.color = withAlpha(if (i % 2 == 0) acc else acc2, if (i % 2 == 0) 76 else 66)
                    c.drawPath(tmpPath, fill)
                    val xr = 404f + i * 16f
                    tmpPath.reset()
                    tmpPath.moveTo(xr + 42f, 26f); tmpPath.lineTo(xr + 50f, 26f); tmpPath.lineTo(xr + 8f, 84f); tmpPath.lineTo(xr, 84f); tmpPath.close()
                    fill.color = withAlpha(if (i % 2 == 0) acc2 else acc, if (i % 2 == 0) 62 else 72)
                    c.drawPath(tmpPath, fill)
                }
                stroke.color = withAlpha(acc2, 210)
                stroke.strokeWidth = 2.4f
                tmpPath.reset()
                tmpPath.moveTo(448f, 102f); tmpPath.lineTo(462f, 110f); tmpPath.lineTo(448f, 118f)
                c.drawPath(tmpPath, stroke)
            }
            ThemeMotif.FLARE -> {
                // Ember sunburst top-right plus drifting sparks top-left.
                val cx = 438f
                val cy = 60f
                stroke.strokeWidth = 2.2f
                for (i in 0 until 12) {
                    val a = Math.toRadians((i * 30.0 + 8.0))
                    val ca = cos(a).toFloat()
                    val sa = sin(a).toFloat()
                    val long = i % 2 == 0
                    val r1 = 16f
                    val r2 = if (long) 44f else 30f
                    stroke.color = withAlpha(if (long) acc else acc2, if (long) 150 else 120)
                    c.drawLine(cx + ca * r1, cy + sa * r1, cx + ca * r2, cy + sa * r2, stroke)
                }
                stroke.color = withAlpha(acc, 130)
                stroke.strokeWidth = 1.8f
                c.drawCircle(cx, cy, 13f, stroke)
                stroke.color = withAlpha(acc2, 70)
                c.drawCircle(cx, cy, 23f, stroke)
                fill.color = withAlpha(acc2, 190)
                c.drawCircle(cx, cy, 4f, fill)
                fill.color = withAlpha(acc, 130)
                c.drawCircle(66f, 54f, 2.2f, fill)
                c.drawCircle(86f, 88f, 1.6f, fill)
                fill.color = withAlpha(acc2, 120)
                c.drawCircle(52f, 102f, 1.8f, fill)
            }
            ThemeMotif.GILD -> {
                // Liquid-gold swashes sweeping out of the top-left corner, gilt beads on the right.
                stroke.strokeWidth = 2.4f
                for (i in 0 until 3) {
                    val r = 78f + i * 24f
                    stroke.color = withAlpha(if (i == 1) acc2 else acc, 78 - i * 22)
                    stroke.strokeWidth = 2.6f - i * 0.4f
                    c.drawArc(34f - r, 34f - r, 34f + r, 34f + r, 8f, 82f, false, stroke)
                }
                fill.color = withAlpha(acc2, 170)
                c.drawCircle(466f, 58f, 2.6f, fill)
                c.drawCircle(486f, 78f, 1.9f, fill)
                c.drawCircle(452f, 86f, 1.5f, fill)
                fill.color = withAlpha(acc, 150)
                c.drawCircle(474f, 104f, 1.3f, fill)
            }
            ThemeMotif.CHROME -> {
                // Brushed-metal bars in both top corners and a diagonal specular glint.
                var x = 28f
                while (x <= 126f) {
                    stroke.color = withAlpha(th.ink, 22 + (x.toInt() % 4) * 9)
                    stroke.strokeWidth = 1.8f
                    c.drawLine(x, 30f + (x.toInt() % 3) * 8f, x, 104f - (x.toInt() % 5) * 5f, stroke)
                    x += 8f
                }
                x = 404f
                while (x <= 500f) {
                    stroke.color = withAlpha(th.ink, 22 + (x.toInt() % 4) * 9)
                    stroke.strokeWidth = 1.8f
                    c.drawLine(x, 30f + (x.toInt() % 3) * 8f, x, 104f - (x.toInt() % 5) * 5f, stroke)
                    x += 8f
                }
                stroke.color = withAlpha(th.ink, 84)
                stroke.strokeWidth = 2f
                c.drawLine(424f, 28f, 492f, 96f, stroke)
                stroke.color = withAlpha(acc2, 70)
                c.drawLine(418f, 36f, 482f, 100f, stroke)
            }
            ThemeMotif.PATINA -> {
                // Verdigris patina rings on the top-left, warm bronze rings on the top-right.
                for (i in 0 until 4) {
                    stroke.color = withAlpha(if (i % 2 == 0) acc2 else acc, 104 - i * 22)
                    stroke.strokeWidth = 2.4f - i * 0.2f
                    c.drawCircle(82f, 70f, 16f + i * 12f, stroke)
                }
                fill.color = withAlpha(acc2, 70)
                c.drawCircle(90f, 76f, 7f, fill)
                for (i in 0 until 3) {
                    stroke.color = withAlpha(if (i == 0) acc else acc2, 72 - i * 18)
                    stroke.strokeWidth = 2f
                    c.drawCircle(452f, 66f, 12f + i * 10f, stroke)
                }
                fill.color = withAlpha(sub, 160)
                c.drawCircle(130f, 42f, 2.2f, fill)
                c.drawCircle(42f, 112f, 1.6f, fill)
            }
            ThemeMotif.ASH -> {
                // Soft ash drifts and scattered motes.
                fill.shader = RadialGradient(86f, 68f, 74f, intArrayOf(withAlpha(acc2, 46), withAlpha(acc2, 0)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(86f, 68f, 74f, fill)
                fill.shader = RadialGradient(446f, 92f, 86f, intArrayOf(withAlpha(acc, 40), withAlpha(acc, 0)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(446f, 92f, 86f, fill)
                fill.shader = RadialGradient(414f, 38f, 54f, intArrayOf(withAlpha(hz, 34), withAlpha(hz, 0)), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                c.drawCircle(414f, 38f, 54f, fill)
                fill.shader = null
                for (i in MOTE_X.indices) {
                    fill.color = withAlpha(if (i % 2 == 0) hz else th.ink, if (i % 2 == 0) 110 else 86)
                    c.drawCircle(MOTE_X[i], MOTE_Y[i], MOTE_R[i], fill)
                }
                stroke.color = withAlpha(acc, 72)
                stroke.strokeWidth = 1.6f
                tmpPath.reset()
                tmpPath.moveTo(40f, 110f); tmpPath.quadTo(82f, 94f, 136f, 104f)
                c.drawPath(tmpPath, stroke)
            }
            ThemeMotif.SLASH -> {
                // Acid-lime diagonal slash with a blue echo, clear of the clock.
                tmpPath.reset()
                tmpPath.moveTo(446f, 16f); tmpPath.lineTo(492f, 16f); tmpPath.lineTo(398f, 118f); tmpPath.lineTo(352f, 118f); tmpPath.close()
                fill.color = withAlpha(acc, 50); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(462f, 16f); tmpPath.lineTo(476f, 16f); tmpPath.lineTo(382f, 122f); tmpPath.lineTo(368f, 122f); tmpPath.close()
                fill.color = withAlpha(acc2, 46); c.drawPath(tmpPath, fill)
                stroke.color = withAlpha(acc, 160)
                stroke.strokeWidth = 2.2f
                c.drawLine(408f, 132f, 466f, 132f, stroke)
                c.drawLine(426f, 140f, 466f, 140f, stroke)
            }
            ThemeMotif.APEX -> {
                // Racing chevrons top-left, speed bars top-right.
                stroke.strokeWidth = 5f
                for (i in 0 until 3) {
                    val x0 = 46f + i * 22f
                    stroke.color = withAlpha(if (i == 0) acc else acc2, 170 - i * 42)
                    tmpPath.reset()
                    tmpPath.moveTo(x0, 34f); tmpPath.lineTo(x0 + 30f, 68f); tmpPath.lineTo(x0, 102f)
                    c.drawPath(tmpPath, stroke)
                }
                for (i in 0 until 4) {
                    val y = 44f + i * 16f
                    stroke.color = withAlpha(if (i == 0) acc else acc2, 140 - i * 26)
                    stroke.strokeWidth = 3f
                    c.drawLine(410f + i * 10f, y, 496f, y, stroke)
                }
            }
            ThemeMotif.PULSE -> {
                // Redline ECG pulse top-left, a quieter echo top-right.
                tmpPath.reset()
                tmpPath.moveTo(32f, 72f); tmpPath.lineTo(50f, 72f); tmpPath.lineTo(60f, 52f); tmpPath.lineTo(70f, 94f)
                tmpPath.lineTo(80f, 64f); tmpPath.lineTo(88f, 72f); tmpPath.lineTo(136f, 72f)
                stroke.color = withAlpha(acc, 205)
                stroke.strokeWidth = 2.4f
                c.drawPath(tmpPath, stroke)
                fill.color = withAlpha(acc2, 210)
                c.drawCircle(70f, 94f, 2.8f, fill)
                tmpPath.reset()
                tmpPath.moveTo(404f, 74f); tmpPath.lineTo(422f, 74f); tmpPath.lineTo(432f, 56f); tmpPath.lineTo(442f, 96f)
                tmpPath.lineTo(452f, 66f); tmpPath.lineTo(460f, 74f); tmpPath.lineTo(498f, 74f)
                stroke.color = withAlpha(acc2, 160)
                stroke.strokeWidth = 2.2f
                c.drawPath(tmpPath, stroke)
            }
            ThemeMotif.MADRAS -> {
                // Hand-painted Madras pinstripe lattice clipped into both top corners.
                c.withSave {
                    c.clipRect(32f, 28f, 132f, 112f)
                    var k = -5
                    while (k <= 5) {
                        val x = 82f + k * 24f
                        stroke.color = withAlpha(if (k % 2 == 0) acc else acc2, if (k % 2 == 0) 150 else 112)
                        stroke.strokeWidth = if (k % 2 == 0) 1.8f else 1.4f
                        c.drawLine(x, 28f, x + 84f, 112f, stroke)
                        c.drawLine(x, 28f, x - 84f, 112f, stroke)
                        k++
                    }
                }
                c.withSave {
                    c.clipRect(394f, 28f, 494f, 112f)
                    var k = -5
                    while (k <= 5) {
                        val x = 444f + k * 24f
                        stroke.color = withAlpha(if (k % 2 == 0) acc2 else acc, if (k % 2 == 0) 128 else 130)
                        stroke.strokeWidth = if (k % 2 == 0) 1.4f else 1.8f
                        c.drawLine(x, 28f, x + 84f, 112f, stroke)
                        c.drawLine(x, 28f, x - 84f, 112f, stroke)
                        k++
                    }
                }
            }
            ThemeMotif.SHIFT -> {
                // Three-tone colour-shift fan (red, gold, green) anchored on the right edge.
                tmpPath.reset()
                tmpPath.moveTo(522f, 26f); tmpPath.lineTo(386f, 20f); tmpPath.lineTo(430f, 78f); tmpPath.close()
                fill.color = withAlpha(acc, 64); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(522f, 26f); tmpPath.lineTo(408f, 62f); tmpPath.lineTo(458f, 104f); tmpPath.close()
                fill.color = withAlpha(acc2, 58); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(522f, 26f); tmpPath.lineTo(456f, 88f); tmpPath.lineTo(498f, 118f); tmpPath.close()
                fill.color = withAlpha(0xFF6FD08C.toInt(), 54); c.drawPath(tmpPath, fill)
                stroke.color = withAlpha(th.ink, 84)
                stroke.strokeWidth = 1.4f
                c.drawLine(522f, 26f, 390f, 22f, stroke)
                stroke.color = withAlpha(acc2, 90)
                stroke.strokeWidth = 2f
                c.drawArc(38f, 34f, 122f, 118f, 280f, 100f, false, stroke)
            }
            ThemeMotif.SQUADRON -> {
                // Khaki stencil star in a ring top-left, stencil bars and a pennant top-right.
                stroke.color = withAlpha(acc, 210)
                stroke.strokeWidth = 3f
                drawStar(c, 76f, 68f, 28f, 11.5f, filled = false, paint = stroke)
                stroke.color = withAlpha(acc, 84)
                stroke.strokeWidth = 1.6f
                c.drawCircle(76f, 68f, 38f, stroke)
                fill.color = withAlpha(acc, 132)
                c.drawRect(406f, 42f, 492f, 49f, fill)
                fill.color = withAlpha(acc, 94)
                c.drawRect(406f, 58f, 472f, 65f, fill)
                fill.color = withAlpha(acc, 62)
                c.drawRect(406f, 74f, 450f, 81f, fill)
                stroke.color = withAlpha(sub, 170)
                stroke.strokeWidth = 2.4f
                tmpPath.reset()
                tmpPath.moveTo(468f, 98f); tmpPath.lineTo(494f, 110f); tmpPath.lineTo(468f, 122f)
                c.drawPath(tmpPath, stroke)
            }
            ThemeMotif.TONUP -> {
                // Ton-up cockpit: a big chrome speedometer top-left and a smaller tach top-right,
                // both with sweep ticks, a cherry redline arc and a cherry needle on a chrome hub.
                drawCockpitGauge(c, 80f, 68f, 34f, 322.0, th.ink, acc2, 1f)
                drawCockpitGauge(c, 454f, 68f, 26f, 388.0, th.ink, acc2, 0.84f)
            }
            ThemeMotif.TRICOLOUR -> {
                // Red, white and blue racing ribbons top-left, a red star and gold beads top-right.
                tmpPath.reset()
                tmpPath.moveTo(34f, 28f); tmpPath.lineTo(52f, 28f); tmpPath.lineTo(98f, 102f); tmpPath.lineTo(80f, 102f); tmpPath.close()
                fill.color = withAlpha(acc2, 150); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(58f, 28f); tmpPath.lineTo(70f, 28f); tmpPath.lineTo(116f, 102f); tmpPath.lineTo(104f, 102f); tmpPath.close()
                fill.color = withAlpha(th.ink, 128); c.drawPath(tmpPath, fill)
                tmpPath.reset()
                tmpPath.moveTo(76f, 28f); tmpPath.lineTo(94f, 28f); tmpPath.lineTo(140f, 102f); tmpPath.lineTo(122f, 102f); tmpPath.close()
                fill.color = withAlpha(0xFF4E9BFF.toInt(), 160); c.drawPath(tmpPath, fill)
                fill.color = withAlpha(acc2, 200)
                drawStar(c, 452f, 66f, 28f, 11.5f, filled = true, paint = fill)
                fill.color = withAlpha(acc, 165)
                drawStar(c, 486f, 102f, 10f, 4.2f, filled = true, paint = fill)
                fill.color = withAlpha(th.etaInk ?: acc2, 190)
                c.drawCircle(408f, 44f, 2.2f, fill)
                c.drawCircle(416f, 94f, 1.7f, fill)
                c.drawCircle(476f, 28f, 1.9f, fill)
            }
        }
        fill.shader = null
    }

    /** Attach the application context used to open bundled theme films on hardware ride canvases. */
    fun attachVideoContext(context: Context) {
        videoContext = context.applicationContext
    }

    /** Release the ride-thread video decoder; safe to call after every ride or teardown. */
    fun releaseVideo() {
        videoDecoder?.release()
        videoDecoder = null
        videoThemeId = null
        videoAnnounced = false
        videoFallbackLogged = false
    }

    /**
     * Full-mode theme home: one of the eleven Guerrilla 450 films plays at the stream's <= 6 fps
     * when "Animated wallpaper on the dash" is on and the ride canvas is hardware accelerated.
     * Otherwise the matching 1052x600 poster PNG is drawn (still frame, software canvas, or a
     * decoder failure). City, Minimal, custom wallpapers, Album art and navigation keep their
     * existing paths above.
     */
    private fun paintThemeVideo(c: Canvas, th: DashTheme, s: FrameState) {
        var liveDrawn = false
        if (s.liveWallpaper && c.isHardwareAccelerated) {
            val context = videoContext
            if (context != null) {
                var decoder = videoDecoder
                if (videoThemeId != th.id || decoder == null) {
                    decoder?.release()
                    decoder = ThemeVideoDashDecoder(context, th.id)
                    videoDecoder = decoder
                    videoThemeId = th.id
                    videoAnnounced = false
                    videoFallbackLogged = false
                }
                val frame = decoder.frameAt(s.livePhase)
                if (frame != null && !frame.isRecycled) {
                    liveDrawn = true
                    bitmapPaint.alpha = 255
                    c.drawBitmap(frame, null, dst, bitmapPaint)
                    if (!videoAnnounced) {
                        videoAnnounced = true
                        android.util.Log.i(
                            ThemeVideo.TAG,
                            "live theme film active: ${th.id} at ${W}x$H, 6 fps"
                        )
                    }
                } else if (!videoFallbackLogged) {
                    videoFallbackLogged = true
                    android.util.Log.i(
                        ThemeVideo.TAG,
                        "theme film unavailable for ${th.id}; streaming still PNG"
                    )
                }
            }
        }
        if (!liveDrawn) {
            val stage = ThemeVideo.dashStillBitmap(th.id)
            srcI.set(0, 0, stage.width, stage.height)
            dst.set(0f, 0f, W.toFloat(), H.toFloat())
            bitmapPaint.alpha = 255
            c.drawBitmap(stage, srcI, dst, bitmapPaint)
        }
        // Soft legibility scrims for the white clock/date/hint and status row; the art on
        // the right stays clear while bright film frames can never swallow the small copy.
        fill.shader = LinearGradient(
            0f, 0f, 0f, H * 0.50f, withAlpha(th.scrim, 0x8C), withAlpha(th.scrim, 0x00), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, W.toFloat(), H * 0.50f, fill)
        fill.shader = LinearGradient(
            0f, H * 0.60f, 0f, H.toFloat(), withAlpha(th.scrim, 0x00), withAlpha(th.scrim, 0x7A), Shader.TileMode.CLAMP
        )
        c.drawRect(0f, H * 0.60f, W.toFloat(), H.toFloat(), fill)
        fill.shader = null
    }

    /** A chrome-bezelled cockpit gauge with sweep ticks, a cherry redline and a cherry needle. */
    private fun drawCockpitGauge(
        c: Canvas, cx: Float, cy: Float, r: Float, needleDeg: Double,
        chrome: Int, cherry: Int, dim: Float
    ) {
        stroke.strokeWidth = (r * 0.075f).coerceAtLeast(1.4f)
        stroke.color = withAlpha(chrome, (200 * dim).toInt())
        c.drawCircle(cx, cy, r, stroke)
        stroke.strokeWidth = 1.2f
        stroke.color = withAlpha(chrome, (72 * dim).toInt())
        c.drawCircle(cx, cy, r * 0.80f, stroke)
        // Sweep 135° -> 405°: 19 ticks, every third major, the last three in the cherry redline.
        for (i in 0..18) {
            val a = Math.toRadians(135.0 + i * 15.0)
            val ca = cos(a).toFloat()
            val sa = sin(a).toFloat()
            val major = i % 3 == 0
            val red = i >= 15
            val r1 = r * 0.92f
            val r2 = r * if (major) 0.66f else 0.76f
            stroke.strokeWidth = if (major) (r * 0.058f).coerceAtLeast(1.2f) else 1.15f
            stroke.color = when {
                red -> withAlpha(cherry, (225 * dim).toInt())
                major -> withAlpha(chrome, (190 * dim).toInt())
                else -> withAlpha(chrome, (105 * dim).toInt())
            }
            c.drawLine(cx + r1 * ca, cy + r1 * sa, cx + r2 * ca, cy + r2 * sa, stroke)
        }
        // Redline arc along the last 30° of the sweep (15°..45° in canvas degrees).
        val rr = r * 0.87f
        stroke.strokeWidth = (r * 0.06f).coerceAtLeast(1.4f)
        stroke.color = withAlpha(cherry, (230 * dim).toInt())
        c.drawArc(cx - rr, cy - rr, cx + rr, cy + rr, 15f, 30f, false, stroke)
        // Cherry needle with counterweight, chrome hub and cherry pivot.
        val na = Math.toRadians(needleDeg)
        val nca = cos(na).toFloat()
        val nsa = sin(na).toFloat()
        stroke.strokeWidth = (r * 0.09f).coerceAtLeast(1.6f)
        stroke.color = withAlpha(cherry, (245 * dim).toInt())
        c.drawLine(cx - nca * r * 0.20f, cy - nsa * r * 0.20f, cx + nca * r * 0.68f, cy + nsa * r * 0.68f, stroke)
        fill.color = withAlpha(chrome, (240 * dim).toInt())
        c.drawCircle(cx, cy, (r * 0.12f).coerceAtLeast(1.8f), fill)
        fill.color = withAlpha(cherry, (245 * dim).toInt())
        c.drawCircle(cx, cy, (r * 0.055f).coerceAtLeast(0.9f), fill)
    }

    /** Filled or outlined star centred on (cx, cy); uses [tmpPath], never allocates. */
    private fun drawStar(c: Canvas, cx: Float, cy: Float, outer: Float, inner: Float, filled: Boolean, paint: Paint) {
        tmpPath.reset()
        val steps = 10
        for (i in 0 until steps) {
            val r = if (i % 2 == 0) outer else inner
            val a = Math.toRadians(-90.0 + i * 36.0)
            val x = cx + (r * cos(a)).toFloat()
            val y = cy + (r * sin(a)).toFloat()
            if (i == 0) tmpPath.moveTo(x, y) else tmpPath.lineTo(x, y)
        }
        tmpPath.close()
        // Callers pass a fill-style paint for filled stars and a stroke-style paint for outlines.
        c.drawPath(tmpPath, paint)
    }

    /**
     * Soft afterglow on the horizon plus the theme's horizon line ([DashTheme.horizonStyle]) at
     * [DashTheme.horizonY], between the media card and the status row. When [DashTheme.horizon2]
     * is also set the line sweeps from horizon on the left to horizon2 on the right.
     */
    private fun paintHorizon(c: Canvas, th: DashTheme) {
        val hc = th.horizon ?: return
        val hc2 = th.horizon2 ?: hc
        val cy = th.horizonY
        // Elliptical glow: draw a circular radial gradient on a canvas scaled around its centre.
        c.withScale(1f, 46f / 262f, 263f, cy) {
            fill.shader = RadialGradient(
                263f, cy, 262f,
                intArrayOf(withAlpha(hc, 90), withAlpha(hc, 30), withAlpha(hc, 0)),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
            c.drawCircle(263f, cy, 262f, fill)
        }
        fill.shader = null
        when (th.horizonStyle) {
            HorizonStyle.SWEEP -> {
                fill.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 220), withAlpha(hc2, 220), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRect(0f, cy - 0.75f, W.toFloat(), cy + 0.75f, fill)
                fill.shader = null
            }
            HorizonStyle.BEAM -> {
                fill.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 58), withAlpha(hc2, 58), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRect(0f, cy - 5f, W.toFloat(), cy + 5f, fill)
                fill.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 255), withAlpha(hc2, 255), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRect(0f, cy - 0.9f, W.toFloat(), cy + 0.9f, fill)
                fill.shader = null
            }
            HorizonStyle.DOUBLE -> {
                fill.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 210), withAlpha(hc, 210), withAlpha(hc, 0)),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRoundRect(18f, cy - 5f, 508f, cy - 3.2f, 0.9f, 0.9f, fill)
                fill.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc2, 0), withAlpha(hc2, 210), withAlpha(hc2, 210), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.28f, 0.72f, 1f), Shader.TileMode.CLAMP
                )
                c.drawRoundRect(18f, cy + 3.2f, 508f, cy + 5f, 0.9f, 0.9f, fill)
                fill.shader = null
            }
            HorizonStyle.DASH -> {
                val segs = 16
                val span = 488f
                val gap = 10f
                val segW = (span - gap * (segs - 1)) / segs
                for (i in 0 until segs) {
                    val t = i / (segs - 1f)
                    val env = sin(Math.PI * t).toFloat().coerceIn(0f, 1f)
                    val alpha = (235f * env * env).toInt().coerceIn(0, 255)
                    if (alpha < 8) continue
                    fill.color = withAlpha(blend(hc, hc2, t), alpha)
                    val x0 = 19f + i * (segW + gap)
                    c.drawRoundRect(x0, cy - 1.3f, x0 + segW, cy + 1.3f, 1.3f, 1.3f, fill)
                }
            }
            HorizonStyle.WAVE -> {
                tmpPath.reset()
                tmpPath.moveTo(0f, cy)
                tmpPath.cubicTo(65f, cy - 12f, 198f, cy - 12f, 263f, cy)
                tmpPath.cubicTo(328f, cy + 12f, 461f, cy + 12f, W.toFloat(), cy)
                stroke.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 230), withAlpha(hc2, 230), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.26f, 0.74f, 1f), Shader.TileMode.CLAMP
                )
                stroke.color = hc
                stroke.strokeWidth = 2.4f
                c.drawPath(tmpPath, stroke)
                stroke.shader = null
            }
            HorizonStyle.ARCH -> {
                tmpPath.reset()
                tmpPath.moveTo(0f, cy + 5f)
                tmpPath.quadTo(263f, cy - 16f, W.toFloat(), cy + 5f)
                stroke.shader = LinearGradient(
                    0f, cy, W.toFloat(), cy,
                    intArrayOf(withAlpha(hc, 0), withAlpha(hc, 230), withAlpha(hc2, 230), withAlpha(hc2, 0)),
                    floatArrayOf(0f, 0.26f, 0.74f, 1f), Shader.TileMode.CLAMP
                )
                stroke.color = hc
                stroke.strokeWidth = 2.4f
                c.drawPath(tmpPath, stroke)
                stroke.shader = null
            }
        }
    }

    private fun paintRings(c: Canvas, th: DashTheme) {
        // Instrument-style dial furniture rising from the bottom of the round glass, tinted with
        // the theme. Each palette picks its own ring language ([DashTheme.rings]).
        val signature = th.horizon != null
        val cx = 263f
        val cy = 310f
        when (th.rings) {
            RingStyle.NONE -> Unit
            RingStyle.MINIMAL -> {
                stroke.color = withAlpha(th.accent, 46)
                stroke.strokeWidth = 1.6f
                c.drawArc(cx - 284f, cy - 284f, cx + 284f, cy + 284f, 222f, 96f, false, stroke)
                stroke.color = withAlpha(th.accent2, 60)
                stroke.strokeWidth = 1.4f
                c.drawArc(cx - 252f, cy - 252f, cx + 252f, cy + 252f, 248f, 44f, false, stroke)
            }
            RingStyle.ORBIT -> {
                stroke.color = withAlpha(th.accent, 44)
                stroke.strokeWidth = 1.5f
                c.drawArc(cx - 284f, cy - 284f, cx + 284f, cy + 284f, 205f, 130f, false, stroke)
                stroke.color = withAlpha(th.accent2, 86)
                stroke.strokeWidth = 2.6f
                stroke.pathEffect = android.graphics.DashPathEffect(floatArrayOf(2.5f, 9f), 0f)
                c.drawArc(cx - 252f, cy - 252f, cx + 252f, cy + 252f, 208f, 124f, false, stroke)
                stroke.color = withAlpha(th.accent, 74)
                c.drawArc(cx - 212f, cy - 212f, cx + 212f, cy + 212f, 214f, 112f, false, stroke)
                stroke.pathEffect = null
                // Three orbit nodes on the outer arc.
                fill.color = withAlpha(th.accent2, 170)
                for (deg in ORBIT_NODES) {
                    val a = Math.toRadians(deg.toDouble())
                    val x = cx + (284f * cos(a)).toFloat()
                    val y = cy + (284f * sin(a)).toFloat()
                    if (hypot(x - 262f, y - 263f) < 250f) c.drawCircle(x, y, 2.2f, fill)
                }
            }
            RingStyle.DIAL -> {
                stroke.color = withAlpha(th.accent, 30)
                stroke.strokeWidth = 1.4f
                c.drawArc(cx - 252f, cy - 252f, cx + 252f, cy + 252f, 208f, 124f, false, stroke)
                stroke.color = withAlpha(th.accent, 96)
                for (i in 0..24) {
                    val a = Math.toRadians(210.0 + i * 5.0)
                    val major = i % 4 == 0
                    val r1 = 284f
                    val r2 = if (major) 270f else 278f
                    val x1 = cx + (r1 * cos(a)).toFloat()
                    val y1 = cy + (r1 * sin(a)).toFloat()
                    val x2 = cx + (r2 * cos(a)).toFloat()
                    val y2 = cy + (r2 * sin(a)).toFloat()
                    if (hypot(x1 - 262f, y1 - 263f) < 250f) {
                        stroke.strokeWidth = if (major) 2.4f else 1.5f
                        stroke.color = withAlpha(if (major) th.accent else th.accent2, if (major) 130 else 82)
                        c.drawLine(x1, y1, x2, y2, stroke)
                    }
                }
            }
            RingStyle.TACHO -> {
                stroke.color = withAlpha(th.accent, if (signature) 38 else 26)
                stroke.strokeWidth = 1.5f
                for (r in RING_RADII) {
                    c.drawArc(cx - r, cy - r, cx + r, cy + r, 205f, 130f, false, stroke)
                }
                // Small tick marks along the outer arc, like a tachometer sweep.
                stroke.color = withAlpha(th.accent, if (signature) 90 else 70)
                stroke.strokeWidth = 2.2f
                for (i in 0..12) {
                    val a = Math.toRadians((212.0 + i * 9.6))
                    val r1 = 284f
                    val r2 = if (i % 3 == 0) 274f else 279f
                    val x1 = cx + (r1 * cos(a)).toFloat()
                    val y1 = cy + (r1 * sin(a)).toFloat()
                    val x2 = cx + (r2 * cos(a)).toFloat()
                    val y2 = cy + (r2 * sin(a)).toFloat()
                    if (hypot(x1 - 262f, y1 - 263f) < 250f) c.drawLine(x1, y1, x2, y2, stroke)
                }
            }
        }
        if (signature) {
            // One crown tick at 12 o'clock in the horizon colour, clear of the clock digits.
            stroke.color = th.horizon!!
            stroke.strokeWidth = 2.6f
            c.drawLine(263f, 26f, 263f, 36f, stroke)
        }
    }

    /** Thin glass sheen along the top inner edge of a rounded panel, accent sweeping to accent2. */
    private fun paintSheen(c: Canvas, left: Float, top: Float, right: Float, inset: Float, th: DashTheme) {
        val x0 = left + inset
        val x1 = right - inset
        fill.shader = LinearGradient(
            x0, 0f, x1, 0f,
            intArrayOf(withAlpha(th.accent, 0), withAlpha(th.accent, 120), withAlpha(th.accent2, 100), withAlpha(th.accent2, 0)),
            floatArrayOf(0f, 0.3f, 0.7f, 1f), Shader.TileMode.CLAMP
        )
        c.drawRect(x0, top + 0.9f, x1, top + 2.1f, fill)
        fill.shader = null
    }

    private fun paintMediaCard(c: Canvas, s: FrameState) {
        val L = MediaCardLayout
        val th = s.theme
        val m = s.media
        // Glass card with a slim top sheen in the theme's accent pair.
        fill.color = th.glass
        c.drawRoundRect(L.CARD_X, L.CARD_Y, L.CARD_X + L.CARD_W, L.CARD_Y + L.CARD_H, L.CARD_RADIUS, L.CARD_RADIUS, fill)
        stroke.color = th.hairline ?: withAlpha(th.accent, 70)
        stroke.strokeWidth = 1.2f
        c.drawRoundRect(L.CARD_X, L.CARD_Y, L.CARD_X + L.CARD_W, L.CARD_Y + L.CARD_H, L.CARD_RADIUS, L.CARD_RADIUS, stroke)
        paintSheen(c, L.CARD_X, L.CARD_Y, L.CARD_X + L.CARD_W, L.CARD_RADIUS, th)

        // Left tile: the cover art when the player shares it, otherwise a tinted glass tile with
        // the equaliser. Same 54 px tile either way, so the card never reflows when art arrives.
        val art = s.albumArt
        if (art != null && !art.isRecycled && art.width > 0 && art.height > 0) {
            srcI.set(0, 0, art.width, art.height)
            src.set(L.ART_X, L.ART_Y, L.ART_RIGHT, L.ART_BOTTOM)
            c.drawBitmap(art, srcI, src, bitmapPaint)
        } else {
            fill.color = withAlpha(th.accent, 26)
            c.drawRoundRect(L.ART_X, L.ART_Y, L.ART_RIGHT, L.ART_BOTTOM, L.ART_RADIUS, L.ART_RADIUS, fill)
            stroke.color = withAlpha(th.accent, 60)
            stroke.strokeWidth = 1f
            c.drawRoundRect(L.ART_X, L.ART_Y, L.ART_RIGHT, L.ART_BOTTOM, L.ART_RADIUS, L.ART_RADIUS, stroke)
            paintEqBars(
                c, s, th,
                cx = L.EQ_CX, groupW = L.EQ_GROUP_W, barW = L.EQ_BAR_W, step = L.EQ_BAR_STEP,
                baseY = L.EQ_BASE_Y, playingHeights = EQ_PLAYING, pausedHeights = EQ_PAUSED,
                maxH = L.EQ_BAR_MAX_H, peakIndex = 3
            )
        }

        val tx = L.TEXT_X
        val maxW = L.TEXT_MAX_W
        text.textAlign = Paint.Align.LEFT
        text.letterSpacing = 0f
        text.typeface = boldFace
        text.textSize = 19f
        text.color = th.ink
        c.drawText(ellipsize(m.title, text, maxW), tx, L.TITLE_BASELINE, text)
        text.typeface = normalFace
        text.textSize = 14f
        text.color = th.muted
        val sub = when {
            m.artist.isNotBlank() && m.album.isNotBlank() -> m.artist + " · " + m.album
            m.artist.isNotBlank() -> m.artist
            else -> m.album
        }
        c.drawText(ellipsize(sub.ifBlank { if (m.playing) "Now playing" else "Paused" }, text, maxW), tx, L.SUB_BASELINE, text)
        // Thin accent-to-highlight gradient underline.
        fill.shader = LinearGradient(
            tx, 0f, tx + L.UNDERLINE_W, 0f,
            intArrayOf(withAlpha(th.accent, 210), withAlpha(th.horizon ?: th.accent2, 210)),
            null, Shader.TileMode.CLAMP
        )
        c.drawRoundRect(tx, L.UNDERLINE_TOP, tx + L.UNDERLINE_W, L.UNDERLINE_BOTTOM, 1.5f, 1.5f, fill)
        fill.shader = null
    }

    /**
     * Equaliser bars (accent, with the [peakIndex] bar in the theme's second accent when it has
     * one); animated while playing and static while paused. Kept in reusable arrays so drawing a
     * frame allocates nothing.
     */
    private fun paintEqBars(
        c: Canvas, s: FrameState, th: DashTheme,
        cx: Float, groupW: Float, barW: Float, step: Float, baseY: Float,
        playingHeights: FloatArray, pausedHeights: FloatArray, maxH: Float, peakIndex: Int
    ) {
        val bx = cx - groupW / 2f
        val peakColor = th.horizon ?: th.accent
        for (i in playingHeights.indices) {
            val h = (if (s.media.playing) {
                playingHeights[i] * (0.65f + 0.35f * sin(s.now / 220.0 + i * 0.9).toFloat())
            } else {
                pausedHeights[i]
            }).coerceAtMost(maxH)
            fill.color = if (i == peakIndex) peakColor else th.accent
            c.drawRoundRect(bx + i * step, baseY - h, bx + i * step + barW, baseY, barW / 2f, barW / 2f, fill)
        }
    }

    private fun paintStatusRow(c: Canvas, s: FrameState) {
        val th = s.theme
        val y = 283f
        // Left: link dot + label.
        val dotX = 44f
        val dotColor = if (s.linkLive) th.accent else blend(th.muted, Color.BLACK, 0.2f)
        fill.color = withAlpha(dotColor, if (s.linkLive) 255 else 160)
        c.drawCircle(dotX, y - 4.5f, 4f, fill)
        if (s.linkLive) {
            fill.color = withAlpha(dotColor, 55)
            c.drawCircle(dotX, y - 4.5f, 8f, fill)
        }
        text.textAlign = Paint.Align.LEFT
        text.typeface = mediumFace
        text.textSize = 13.5f
        text.letterSpacing = 0.02f
        text.color = if (s.linkLive) blend(th.ink, th.muted, 0.3f) else th.muted
        // Keep the link label clear of the volume pill when it is on screen.
        val pillShowing = s.volumePill != null
        val labelMax = if (pillShowing) {
            (VolumePillLayout.CX - VolumePillLayout.restWidth(0f) / 2f - 6f) - (dotX + 14f)
        } else {
            250f
        }
        c.drawText(ellipsize(s.linkLabel, text, labelMax), dotX + 14f, y, text)

        // Right: battery percent (and charge bolt).
        if (s.batteryPct in 0..100) {
            val label = "${s.batteryPct}%"
            text.textAlign = Paint.Align.RIGHT
            text.typeface = mediumFace
            text.fontFeatureSettings = "tnum"
            text.color = if (s.batteryPct <= 15) 0xFFFF6B5E.toInt() else th.muted
            val right = 482f
            c.drawText(label, right, y, text)
            // Battery outline.
            val bw = 24f
            val bh = 11f
            val bx = right - text.measureText(label) - 12f - bw
            val by = y - 10.5f
            stroke.color = text.color
            stroke.strokeWidth = 1.4f
            tmpRect.set(bx, by, bx + bw, by + bh)
            c.drawRoundRect(tmpRect, 2.5f, 2.5f, stroke)
            fill.color = text.color
            c.drawRoundRect(bx + bw + 1.5f, by + 3f, bx + bw + 3.8f, by + bh - 3f, 1f, 1f, fill)
            val innerW = (bw - 4f) * (s.batteryPct / 100f)
            if (innerW > 0.8f) c.drawRoundRect(bx + 2f, by + 2f, bx + 2f + innerW, by + bh - 2f, 1.2f, 1.2f, fill)
            if (s.charging) {
                text.color = th.accent
                c.drawText("⚡", bx - 5f, y, text)
            }
            text.fontFeatureSettings = ""
        }
        if (s.simulator && !pillShowing) {
            // Small SIM tag centred, only when the fake dash is in use and the pill is not there.
            text.textAlign = Paint.Align.CENTER
            text.typeface = mediumFace
            text.textSize = 11f
            text.letterSpacing = 0.12f
            text.color = th.accent
            c.drawText("SIMULATOR", 263f, y, text)
            text.letterSpacing = 0f
        }
    }

    private fun drawWallpaper(c: Canvas, bmp: Bitmap, fx: Float, fy: Float, zoom: Float) {
        val w = bmp.width.toFloat()
        val h = bmp.height.toFloat()
        if (w < 1f || h < 1f) return
        val aspect = W / H.toFloat()
        var cw = w
        var ch = cw / aspect
        if (ch > h) {
            ch = h
            cw = ch * aspect
        }
        cw /= zoom.coerceIn(1f, 2.2f)
        ch /= zoom.coerceIn(1f, 2.2f)
        val left = (fx.coerceIn(0f, 1f) * w - cw / 2f).coerceIn(0f, w - cw)
        val top = (fy.coerceIn(0f, 1f) * h - ch / 2f).coerceIn(0f, h - ch)
        srcI.set(
            left.roundToInt().coerceAtLeast(0),
            top.roundToInt().coerceAtLeast(0),
            (left + cw).roundToInt().coerceAtMost(bmp.width),
            (top + ch).roundToInt().coerceAtMost(bmp.height)
        )
        if (srcI.width() > 0 && srcI.height() > 0) c.drawBitmap(bmp, srcI, dst, bitmapPaint)
    }

    // ------------------------------------------------------------------ maps projection

    private fun paintMaps(c: Canvas, s: FrameState) {
        val bmp = s.mapsFrame
        if (bmp != null && !bmp.isRecycled) {
            // mapsFrame is the supersampled hidden frame and mapsSrc its 789x450 (1.5x) crop; the
            // filtered draw into the 526x300 dst is the single downscale to stream size. On the
            // encoder's hardware canvas this is a GPU bilinear sample of the hardware bitmap, so the
            // stream path needs no CPU resample and no extra bitmap.
            val sr = s.mapsSrc
            if (sr != null) c.drawBitmap(bmp, sr, dst, bitmapPaint)
            else c.drawBitmap(bmp, null, dst, bitmapPaint)
        } else {
            paintSkyGradient(c, s.theme)
        }
    }

    private fun paintNavOverlay(c: Canvas, s: FrameState) {
        val th = s.theme
        val nav = s.nav
        // ---- turn card: pill at top centre, shaped to stay inside the round glass ----
        val left = 118f
        val top = 30f
        val right = 408f
        val bottom = 96f
        fill.color = th.panel
        c.drawRoundRect(left, top, right, bottom, 33f, 33f, fill)
        stroke.color = th.hairline ?: withAlpha(th.accent, 150)
        stroke.strokeWidth = 1.6f
        c.drawRoundRect(left, top, right, bottom, 33f, 33f, stroke)
        paintSheen(c, left, top, right, 34f, th)
        // Accent pip under the glyph, like a lit instrument telltale.
        fill.color = withAlpha(th.accent2, 190)
        c.drawRoundRect(148f, bottom - 6f, 164f, bottom - 4f, 1f, 1f, fill)

        ManeuverIcons.draw(c, nav.kind, 156f, 63f, 52f, th.accent, 5.2f, iconPaint, iconText, tmpPath)

        val dist = formatDistance(nav.turnMeters)
        text.textAlign = Paint.Align.LEFT
        text.letterSpacing = 0f
        text.typeface = boldFace
        text.fontFeatureSettings = "tnum"
        text.textSize = 27f
        text.color = th.ink
        val distText = if (dist.isNotEmpty()) dist else shortInstruction(nav)
        c.drawText(ellipsize(distText, text, 205f), 192f, 64f, text)
        val road = nav.road.ifBlank { shortInstruction(nav) }
        text.typeface = normalFace
        text.fontFeatureSettings = ""
        text.textSize = 15f
        text.color = blend(th.ink, th.muted, 0.35f)
        c.drawText(ellipsize(road, text, 205f), 192f, 84f, text)

        // ---- ETA chip bottom-left: arrival · time left · distance left ----
        val now = s.now
        val eta = nav.etaEpochMs
        val etaText = eta?.let { (if (s.clock24h) timeFormat24 else timeFormat12).format(Date(it)) } ?: ""
        val leftMin = nav.remainingMeters?.let { meters ->
            if (meters >= 10_000) "${(meters / 1000.0).roundToInt()} km" else km1(meters / 1000.0)
        } ?: ""
        val minText = NavParser.minutesLeft(eta, now)

        // Up to three non-blank chips, kept in reusable arrays so drawing a frame allocates nothing.
        var chipCount = 0
        if (etaText.isNotBlank()) { chipText[chipCount] = etaText; chipColor[chipCount] = th.etaInk ?: th.accent; chipCount++ }
        if (minText.isNotBlank()) { chipText[chipCount] = minText; chipColor[chipCount] = blend(th.ink, Color.WHITE, 0.2f); chipCount++ }
        if (leftMin.isNotBlank()) { chipText[chipCount] = leftMin; chipColor[chipCount] = th.muted; chipCount++ }
        if (chipCount == 0) return
        text.typeface = mediumFace
        text.fontFeatureSettings = "tnum"
        text.textSize = 15.5f
        val dotSize = 16f
        var total = 0f
        for (i in 0 until chipCount) {
            total += text.measureText(chipText[i])
            if (i < chipCount - 1) total += 14f + dotSize
        }
        val padH = 17f
        val chipLeft = 24f
        val chipRight = chipLeft + total + padH * 2
        val chipTop = 244f
        val chipBottom = 282f
        fill.color = th.panel
        c.drawRoundRect(chipLeft, chipTop, chipRight, chipBottom, 19f, 19f, fill)
        stroke.color = th.hairline ?: withAlpha(th.ink, 34)
        stroke.strokeWidth = 1f
        c.drawRoundRect(chipLeft, chipTop, chipRight, chipBottom, 19f, 19f, stroke)
        paintSheen(c, chipLeft, chipTop, chipRight, 19f, th)
        var x = chipLeft + padH
        text.textAlign = Paint.Align.LEFT
        for (i in 0 until chipCount) {
            text.color = chipColor[i]
            c.drawText(chipText[i], x, chipTop + 24.5f, text)
            x += text.measureText(chipText[i])
            if (i < chipCount - 1) {
                x += 7f
                fill.color = withAlpha(th.muted, 150)
                c.drawCircle(x + dotSize / 2f, chipTop + 19.5f, 1.8f, fill)
                x += dotSize + 7f
            }
        }
        text.fontFeatureSettings = ""
    }

    // ------------------------------------------------------------------ safety states

    /** Safe reconnecting slate: dark themed backdrop + card, no held map or navigation data. */
    private fun paintLinkDownSlate(c: Canvas, s: FrameState) {
        val th = s.theme
        c.drawColor(Color.BLACK)
        fill.shader = null
        fill.style = Paint.Style.FILL
        fill.color = withAlpha(th.bgBottom, 0xB0)
        c.drawRect(dst, fill)
        paintSafetyCard(c, th, SAFETY_RECONNECTING, SAFETY_LINK_DOWN, SAFETY_GUIDANCE_PAUSED)
    }

    /** Dark scrim over the held map plus the MAP NOT UPDATING warning; no turn/road/ETA. */
    private fun paintMapStale(c: Canvas, s: FrameState) {
        paintMaps(c, s)
        fill.shader = null
        fill.style = Paint.Style.FILL
        fill.color = withAlpha(s.theme.scrim, 0xC8)
        c.drawRect(dst, fill)
        paintSafetyCard(
            c, s.theme,
            SAFETY_MAP_NOT_UPDATING, SAFETY_GUIDANCE_HIDDEN, SAFETY_WAITING_REDRAW
        )
    }

    /** Centred warning card shared by LINK_DOWN and MAP_STALE, wholly inside the round glass. */
    private fun paintSafetyCard(c: Canvas, th: DashTheme, kicker: String, headline: String, detail: String) {
        val left = SAFETY_CARD_LEFT
        val top = SAFETY_CARD_TOP
        val right = SAFETY_CARD_RIGHT
        val bottom = SAFETY_CARD_BOTTOM
        fill.shader = null
        fill.style = Paint.Style.FILL
        fill.color = th.panelStrong
        c.drawRoundRect(left, top, right, bottom, 28f, 28f, fill)
        stroke.shader = null
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1.6f
        stroke.color = th.hairline ?: withAlpha(th.accent2, 170)
        c.drawRoundRect(left, top, right, bottom, 28f, 28f, stroke)

        val cx = 263f
        text.textAlign = Paint.Align.CENTER
        text.fontFeatureSettings = ""
        text.typeface = mediumFace
        text.textSize = 12f
        text.letterSpacing = 0.14f
        text.color = th.accent2
        c.drawText(kicker, cx, top + 22f, text)
        text.letterSpacing = 0f
        text.typeface = boldFace
        text.textSize = 22f
        text.color = th.ink
        c.drawText(headline, cx, top + 49f, text)
        text.typeface = normalFace
        text.textSize = 13f
        text.color = th.muted
        c.drawText(detail, cx, top + 71f, text)
        text.letterSpacing = 0f
    }

    /** Small bottom-right chip shown while a redraw expectation is still inside its 2 s window. */
    private fun paintUpdatingMapChip(c: Canvas, s: FrameState) {
        val th = s.theme
        val left = UPDATING_CHIP_LEFT
        val top = UPDATING_CHIP_TOP
        val right = UPDATING_CHIP_RIGHT
        val bottom = UPDATING_CHIP_BOTTOM
        fill.shader = null
        fill.style = Paint.Style.FILL
        fill.color = th.panel
        c.drawRoundRect(left, top, right, bottom, 12f, 12f, fill)
        stroke.shader = null
        stroke.style = Paint.Style.STROKE
        stroke.strokeWidth = 1f
        stroke.color = th.hairline ?: withAlpha(th.accent, 120)
        c.drawRoundRect(left, top, right, bottom, 12f, 12f, stroke)
        fill.color = th.accent
        c.drawCircle(left + 13f, top + 12f, 2.6f, fill)
        text.textAlign = Paint.Align.LEFT
        text.typeface = mediumFace
        text.textSize = 11.5f
        text.letterSpacing = 0f
        text.fontFeatureSettings = ""
        text.color = th.ink
        c.drawText(SAFETY_UPDATING_MAP, left + 21f, top + 16.2f, text)
    }

    // ------------------------------------------------------------------ call pill

    private fun paintCallPill(c: Canvas, s: FrameState) {
        val th = s.theme
        val call = s.call
        val left = 118f
        val top = 22f
        val right = 408f
        val bottom = 102f
        fill.color = th.panelStrong
        c.drawRoundRect(left, top, right, bottom, 40f, 40f, fill)
        stroke.color = if (call.phase == CallPhase.RINGING) th.accent else withAlpha(th.accent2, 190)
        stroke.strokeWidth = 1.8f
        c.drawRoundRect(left, top, right, bottom, 40f, 40f, stroke)
        paintSheen(c, left, top, right, 42f, th)

        // Phone glyph in a tinted disc.
        fill.color = withAlpha(th.accent, 44)
        c.drawCircle(154f, 62f, 21f, fill)
        drawPhoneIcon(c, 154f, 62f, 20f, th.accent)

        val tx = 188f
        val maxW = right - tx - 16f
        text.textAlign = Paint.Align.LEFT
        text.letterSpacing = 0.06f
        text.typeface = mediumFace
        text.textSize = 11.5f
        text.color = th.accent
        val elapsed = ((s.now - call.startedAt) / 1000L).coerceAtLeast(0)
        val label = when (call.phase) {
            CallPhase.RINGING -> "INCOMING CALL"
            CallPhase.ACTIVE -> "ON CALL  " + (elapsed / 60).toString().padStart(2, '0') + ":" +
                (elapsed % 60).toString().padStart(2, '0')
            CallPhase.IDLE -> ""
        }
        c.drawText(label, tx, 45f, text)
        text.letterSpacing = 0f
        text.typeface = boldFace
        text.textSize = 21f
        text.color = th.ink
        c.drawText(ellipsize(call.caller.ifBlank { "Unknown caller" }, text, maxW), tx, 69f, text)
        text.typeface = normalFace
        text.textSize = 12.5f
        text.color = th.muted
        val hint = if (call.phase == CallPhase.RINGING) "Up to answer · Down to decline" else "Down to end call"
        c.drawText(ellipsize(hint, text, maxW), tx, 88f, text)
    }

    private fun drawPhoneIcon(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        // Simple handset: a thick curved stroke with rounded ends.
        iconPaint.color = color
        iconPaint.strokeWidth = 2.8f
        val r = size / 2f
        tmpPath.reset()
        tmpPath.moveTo(cx - r * 0.55f, cy - r * 0.55f)
        tmpPath.quadTo(cx - r * 0.1f, cy, cx + r * 0.55f, cy + r * 0.55f)
        tmpPath.moveTo(cx - r * 0.62f, cy - r * 0.30f)
        tmpPath.lineTo(cx - r * 0.55f, cy - r * 0.55f)
        tmpPath.lineTo(cx - r * 0.30f, cy - r * 0.62f)
        tmpPath.moveTo(cx + r * 0.30f, cy + r * 0.62f)
        tmpPath.lineTo(cx + r * 0.55f, cy + r * 0.55f)
        tmpPath.lineTo(cx + r * 0.62f, cy + r * 0.30f)
        c.drawPath(tmpPath, iconPaint)
    }

    // ------------------------------------------------------------------ volume pill

    /**
     * Volume-mode pill (see [VolumePillCore]): dark glass capsule with the speaker glyph, the
     * tracked VOLUME label (or the "level/max" readout while adjusting) and the level bar. The
     * entry hint widens the capsule with the left/right/up arrows and "Media"; it contracts back
     * to the resting width with an ease while the hint fades. Drawn in the active theme's colours.
     */
    private fun paintVolumePill(c: Canvas, s: FrameState, v: VolumePillVisual) {
        val alpha = v.alpha.coerceIn(0f, 1f)
        if (alpha <= 0.01f) return
        val th = s.theme
        val L = VolumePillLayout

        // Measure the tracked word and the hint label with the medium face.
        text.fontFeatureSettings = ""
        text.typeface = mediumFace
        text.textAlign = Paint.Align.LEFT
        text.letterSpacing = L.LABEL_TRACKING
        text.textSize = L.LABEL_SIZE
        val wordW = text.measureText(VOLUME_WORD)
        text.letterSpacing = 0f
        text.textSize = L.HINT_SIZE
        val mediaW = text.measureText(MEDIA_WORD)
        val hintW = HINT_FIXED_W + mediaW

        val contraction = v.contraction.coerceIn(0f, 1f)
        val w = L.width(contraction, wordW, hintW)
        val bottom = when {
            s.navigating -> L.NAV_BOTTOM
            s.nowPlaying -> L.NOW_PLAYING_BOTTOM
            else -> L.HOME_BOTTOM
        }
        val top = bottom - L.HEIGHT
        val left = L.CX - w / 2f
        val right = left + w
        val cy = top + L.HEIGHT / 2f
        val r = L.RADIUS

        // Soft drop shadow: layered round rects instead of a blur pass (hardware canvas).
        fill.style = Paint.Style.FILL
        fill.shader = null
        for (i in SHADOW_EXPAND.indices) {
            val e = SHADOW_EXPAND[i]
            fill.color = Color.argb((SHADOW_ALPHA[i] * alpha).roundToInt(), 0, 0, 0)
            c.drawRoundRect(left - e, top - e + 2f, right + e, bottom + e + 2f, r + e, r + e, fill)
        }

        // Glass fill (slightly lighter than a toast), hairline accent and top sheen.
        fill.color = withAlpha(th.toast, (Color.alpha(th.toast) * 0.86f * alpha).roundToInt())
        c.drawRoundRect(left, top, right, bottom, r, r, fill)
        stroke.color = withAlpha(th.accent, (255f * (0.30f + 0.55f * v.pulse) * alpha).roundToInt())
        stroke.strokeWidth = 1f
        c.drawRoundRect(left + 0.5f, top + 0.5f, right - 0.5f, bottom - 0.5f, r - 0.5f, r - 0.5f, stroke)
        val sheenInset = r * 0.6f
        fill.color = Color.argb((26f * alpha).roundToInt(), 255, 255, 255)
        c.drawRoundRect(left + sheenInset, top + 0.9f, right - sheenInset, top + 1.9f, 0.5f, 0.5f, fill)

        // Speaker glyph, 14x14 box at the left padding.
        val gx = left + L.PAD_L
        val gy = cy - L.GLYPH / 2f
        stroke.color = withAlpha(
            blend(th.accent, th.ink, 0.05f),
            (255f * (0.92f + 0.08f * v.pulse) * alpha).roundToInt()
        )
        stroke.strokeWidth = 1.55f
        tmpPath.reset()
        tmpPath.moveTo(gx + 1.2f, gy + 5.2f)
        tmpPath.lineTo(gx + 3.6f, gy + 5.2f)
        tmpPath.lineTo(gx + 8.0f, gy + 1.8f)
        tmpPath.lineTo(gx + 8.0f, gy + 12.2f)
        tmpPath.lineTo(gx + 3.6f, gy + 8.8f)
        tmpPath.lineTo(gx + 1.2f, gy + 8.8f)
        tmpPath.close()
        c.drawPath(tmpPath, stroke)
        for (rad in SOUND_ARCS) {
            tmpPath.reset()
            tmpRect.set(gx + 9f - rad, gy + 7f - rad, gx + 9f + rad, gy + 7f + rad)
            tmpPath.addArc(tmpRect, -42f, 84f)
            c.drawPath(tmpPath, stroke)
        }

        // Label slot: tracked VOLUME word, or the "level/max" readout while adjusting.
        val lx = gx + L.GLYPH + L.GAP_GLYPH
        val slot = maxOf(L.LABEL_SLOT, wordW)
        text.textAlign = Paint.Align.LEFT
        if (v.readout) {
            text.typeface = mediumFace
            text.textSize = L.NUM_SIZE
            text.letterSpacing = 0f
            text.color = withAlpha(blend(th.accent, th.ink, 0.35f), (255f * alpha).roundToInt())
            c.drawText(volumeReadoutText(v.level, v.max), lx, baselineFor(text, cy), text)
        } else {
            text.typeface = mediumFace
            text.textSize = L.LABEL_SIZE
            text.letterSpacing = L.LABEL_TRACKING
            text.color = withAlpha(th.ink, (232f * alpha).roundToInt())
            c.drawText(VOLUME_WORD, lx, baselineFor(text, cy), text)
            text.letterSpacing = 0f
        }

        // Level bar: fades in as the entry hint contracts away.
        val barFade = when {
            v.readout || contraction >= 1f -> 1f
            contraction <= 0.02f -> 0f
            else -> contraction * contraction
        }
        if (barFade > 0.01f) {
            val bx = lx + slot + L.GAP_BAR
            val by = cy - L.BAR_H / 2f
            fill.color = withAlpha(th.ink, (54f * alpha * barFade).roundToInt())
            c.drawRoundRect(bx, by, bx + L.BAR_W, by + L.BAR_H, L.BAR_H / 2f, L.BAR_H / 2f, fill)
            if (v.level > 0 && v.max > 0) {
                val frac = (v.level.toFloat() / v.max).coerceIn(0f, 1f)
                val fw = maxOf(L.BAR_H, L.BAR_W * frac)
                fill.color = withAlpha(
                    th.accent,
                    (255f * (0.90f + 0.10f * v.pulse) * alpha * barFade).roundToInt()
                )
                c.drawRoundRect(bx, by, bx + fw, by + L.BAR_H, L.BAR_H / 2f, L.BAR_H / 2f, fill)
            }
        }

        // Entry hint: left/right/up triangles, "-", "+" and "Media"; fades out while contracting.
        if (!v.readout && contraction < 0.99f) {
            val hintFade = (1f - contraction) * (1f - contraction) * alpha
            if (hintFade > 0.01f) {
                c.withClip(left, top, right, bottom) {
                    val hx = lx + wordW + L.HINT_GAP
                    fill.color = withAlpha(th.accent, (255f * hintFade).roundToInt())
                    volumeTriangle(c, hx + 3.2f, cy, 0)
                    text.typeface = mediumFace
                    text.letterSpacing = 0f
                    text.textSize = L.HINT_MINUS_SIZE
                    text.color = withAlpha(th.ink, (200f * hintFade).roundToInt())
                    c.drawText(MINUS_SIGN, hx + 5.5f, baselineFor(text, cy), text)
                    val hx2 = hx + 25f
                    volumeTriangle(c, hx2 + 3.2f, cy, 1)
                    c.drawText(PLUS_SIGN, hx2 + 5.5f, baselineFor(text, cy), text)
                    val hx3 = hx2 + 21f
                    volumeTriangle(c, hx3 + 4f, cy - 0.5f, 2)
                    text.textSize = L.HINT_SIZE
                    c.drawText(MEDIA_WORD, hx3 + 9.5f, baselineFor(text, cy), text)
                }
            }
        }
        text.letterSpacing = 0f
    }

    private fun volumeTriangle(c: Canvas, cx: Float, cy: Float, dir: Int) {
        val h = 5.4f
        tmpPath.reset()
        when (dir) {
            0 -> { // left
                tmpPath.moveTo(cx - h * 0.55f, cy)
                tmpPath.lineTo(cx + h * 0.55f, cy - h * 0.6f)
                tmpPath.lineTo(cx + h * 0.55f, cy + h * 0.6f)
            }
            1 -> { // right
                tmpPath.moveTo(cx + h * 0.55f, cy)
                tmpPath.lineTo(cx - h * 0.55f, cy - h * 0.6f)
                tmpPath.lineTo(cx - h * 0.55f, cy + h * 0.6f)
            }
            else -> { // up
                tmpPath.moveTo(cx, cy - h * 0.55f)
                tmpPath.lineTo(cx - h * 0.6f, cy + h * 0.5f)
                tmpPath.lineTo(cx + h * 0.6f, cy + h * 0.5f)
            }
        }
        tmpPath.close()
        c.drawPath(tmpPath, fill)
    }

    private fun baselineFor(paint: TextPaint, cy: Float): Float {
        val fm = paint.fontMetrics
        return cy - (fm.ascent + fm.descent) / 2f
    }

    private fun volumeReadoutText(level: Int, max: Int): String {
        if (level != volumeReadoutLevel || max != volumeReadoutMax) {
            volumeReadoutLevel = level
            volumeReadoutMax = max
            volumeReadout = if (max > 0) "$level/$max" else level.toString()
        }
        return volumeReadout
    }

    // ------------------------------------------------------------------ toast

    private fun paintToast(c: Canvas, s: FrameState, msg: String) {
        val th = s.theme
        text.typeface = mediumFace
        text.textSize = 14f
        text.letterSpacing = 0f
        val tw = min(text.measureText(msg), 330f)
        val w = tw + 36f
        val left = 263f - w / 2f
        val top = 176f
        val bottom = 208f
        fill.color = th.toast
        c.drawRoundRect(left, top, left + w, bottom, 16f, 16f, fill)
        stroke.color = withAlpha(th.accent, 120)
        stroke.strokeWidth = 1.2f
        c.drawRoundRect(left, top, left + w, bottom, 16f, 16f, stroke)
        paintSheen(c, left, top, left + w, 18f, th)
        text.textAlign = Paint.Align.CENTER
        text.color = th.ink
        c.drawText(ellipsize(msg, text, 330f), 263f, top + 21.5f, text)
    }

    // ------------------------------------------------------------------ small helpers

    private fun ellipsize(value: String, paint: TextPaint, maxWidth: Float): String {
        if (maxWidth <= 8f) return ""
        return TextUtils.ellipsize(value, paint, maxWidth, TextUtils.TruncateAt.END).toString()
    }

    private fun shortInstruction(nav: NavInfo): String {
        val cleaned = NavParser.clean(nav.instruction)
        return cleaned.ifBlank { nav.kind.replace('_', ' ').replaceFirstChar { it.uppercase() } }
    }

    private fun formatDistance(m: Int): String {
        if (m <= 0) return ""
        return when {
            m < 1000 -> "$m m"
            m < 10_000 -> km1(m / 1000.0)
            else -> "${(m / 1000.0).roundToInt()} km"
        }
    }

    /** "12.3 km" without String.format's per-call allocations. */
    private fun km1(km: Double): String {
        val tenths = (km * 10.0).roundToInt()
        return "${tenths / 10}.${tenths % 10} km"
    }

    companion object {
        const val W = DashMessages.FRAME_WIDTH
        const val H = DashMessages.FRAME_HEIGHT

        // Safety card / chip geometry (fixed primitives, all corners inside the round glass).
        internal const val SAFETY_CARD_LEFT = 118f
        internal const val SAFETY_CARD_TOP = 96f
        internal const val SAFETY_CARD_RIGHT = 408f
        internal const val SAFETY_CARD_BOTTOM = 184f
        internal const val UPDATING_CHIP_LEFT = 396f
        internal const val UPDATING_CHIP_TOP = 256f
        internal const val UPDATING_CHIP_RIGHT = 500f
        internal const val UPDATING_CHIP_BOTTOM = 280f

        // Fixed safety copy, reused every frame without allocating.
        private const val SAFETY_RECONNECTING = "RECONNECTING"
        private const val SAFETY_MAP_NOT_UPDATING = "MAP NOT UPDATING"
        private const val SAFETY_LINK_DOWN = "Dash link lost"
        private const val SAFETY_GUIDANCE_PAUSED = "Guidance paused"
        private const val SAFETY_GUIDANCE_HIDDEN = "Guidance hidden"
        private const val SAFETY_WAITING_REDRAW = "Waiting for Maps to redraw"
        private const val SAFETY_UPDATING_MAP = "Updating map"

        // Volume pill copy and geometry (fixed strings, reused every frame).
        private const val VOLUME_WORD = "VOLUME"
        private const val MEDIA_WORD = "Media"
        private const val MINUS_SIGN = "\u2212"
        private const val PLUS_SIGN = "+"
        /** Mock hint width without the "Media" label: 8+5+4+12+5+4+12+7 = 57. */
        private const val HINT_FIXED_W = 57f
        private val SOUND_ARCS = floatArrayOf(2.9f, 5.2f)
        // Layered drop shadow approximations (sum = 110, like the mock's 3 px blur at alpha 110).
        private val SHADOW_EXPAND = floatArrayOf(3.4f, 2.6f, 1.8f, 1.0f, 0.3f)
        private val SHADOW_ALPHA = intArrayOf(14, 18, 22, 26, 30)

        private val RING_RADII = intArrayOf(212, 248, 284)
        private val EQ_PLAYING = floatArrayOf(8f, 18f, 12f, 22f, 9f)
        private val EQ_PAUSED = floatArrayOf(6f, 6f, 6f, 6f, 6f)
        private val CONTOUR_A = floatArrayOf(150f, 190f, 230f, 270f, 310f)
        private val CONTOUR_B = floatArrayOf(120f, 160f, 200f, 240f)
        private val ORBIT_NODES = intArrayOf(232, 270, 304)
        // Fixed star field kept out of the clock digits and media card.
        private val STAR_X = floatArrayOf(40f, 68f, 96f, 124f, 398f, 424f, 452f, 480f, 502f, 332f, 368f, 348f, 60f, 470f)
        private val STAR_Y = floatArrayOf(42f, 82f, 108f, 50f, 40f, 86f, 112f, 52f, 96f, 154f, 172f, 194f, 116f, 132f)
        private val STAR_R = floatArrayOf(1.6f, 1.1f, 1.4f, 1.0f, 1.8f, 1.2f, 1.5f, 1.0f, 1.3f, 1.6f, 1.1f, 1.4f, 1.2f, 1.0f)
        // Ash motes for the Moss & Ash motif.
        private val MOTE_X = floatArrayOf(60f, 118f, 90f, 134f, 430f, 470f, 400f, 490f, 452f, 344f)
        private val MOTE_Y = floatArrayOf(42f, 56f, 104f, 80f, 52f, 112f, 86f, 64f, 150f, 168f)
        private val MOTE_R = floatArrayOf(1.8f, 1.3f, 1.5f, 1.1f, 1.6f, 1.3f, 1.2f, 1.5f, 1.2f, 1.1f)
        fun blend(a: Int, b: Int, t: Float): Int {
            val k = t.coerceIn(0f, 1f)
            val ar = (a shr 16) and 0xFF
            val ag = (a shr 8) and 0xFF
            val ab = a and 0xFF
            val br = (b shr 16) and 0xFF
            val bg = (b shr 8) and 0xFF
            val bb = b and 0xFF
            val r = (ar + (br - ar) * k).roundToInt()
            val g = (ag + (bg - ag) * k).roundToInt()
            val bl = (ab + (bb - ab) * k).roundToInt()
            return Color.argb(255, r, g, bl)
        }

        fun withAlpha(color: Int, alpha: Int): Int = (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)
    }
}

/**
 * TailGunner Line: the manoeuvre glyphs drawn on the Canvas. No font or bitmap dependency; only
 * numbered roundabout exits set a digit inside the ring. `kind` uses the canonical names from
 * [ManeuverSpec], one glyph per kind.
 *
 * Every glyph lives on a 48-unit grid and is drawn with one round-capped, round-joined stroke in
 * the theme accent, so the same code paints the 52 px turn card and the debug gallery at any size.
 * Angles are screen degrees (0 = 3 o'clock, 90 = 6 o'clock, 270 = 12 o'clock). The `*_left`
 * variants are the right-hand geometry mirrored around x = 24, because India rides on the left:
 * U-turns hook to the right, unnamed exits and ramps peel off to the left, and numbered
 * roundabouts leave at the bearing [ManeuverSpec.roundaboutBearing] gives for their exit count.
 */
object ManeuverIcons {
    private const val GRID = 48f
    private val RAD = (Math.PI / 180.0).toFloat()
    private val EXIT_TEXT = Array(ManeuverSpec.MAX_ROUNDABOUT_EXIT + 1) { it.toString() }

    /** Canonical kinds with their own drawing; "straight" is the fallback for anything else. */
    private val DRAWN = setOf(
        "arrive", "ferry", "recalculating", "roundabout", "uturn", "left", "right", "slight_left",
        "slight_right", "sharp_left", "sharp_right", "keep_left", "keep_right", "merge", "merge_left",
        "merge_right", "ramp_left", "ramp_right", "exit_left", "exit_right", "straight"
    )

    /**
     * The glyph key [draw] actually renders for [kind]: [ManeuverSpec] kinds pass through, legacy
     * "fork_left/right" aliases draw the keep glyphs, a numbered roundabout whose exit is outside
     * 1..[ManeuverSpec.MAX_ROUNDABOUT_EXIT] draws the generic roundabout, and anything unrecognised
     * falls back to the straight arrow. Unit-tested so every [ManeuverSpec] entry keeps its own glyph.
     */
    fun glyphKey(kind: String): String = when {
        kind == "fork_left" -> "keep_left"
        kind == "fork_right" -> "keep_right"
        kind.startsWith(ManeuverSpec.ROUNDABOUT_EXIT_PREFIX) ->
            if (ManeuverSpec.roundaboutExit(kind) > 0) kind else ManeuverSpec.ROUNDABOUT
        kind in DRAWN -> kind
        else -> "straight"
    }

    /**
     * Draw one glyph centred on ([cx], [cy]) in a [box]-sized square. [width] is the stroke width
     * in pixels for that box (the turn card uses 52 px and 5.2 px), [paint] is a reusable stroke
     * paint, [label] a reusable text paint for roundabout numerals and [scratch] a reusable path.
     */
    fun draw(
        c: Canvas,
        kind: String,
        cx: Float,
        cy: Float,
        box: Float,
        color: Int,
        width: Float,
        paint: Paint,
        label: TextPaint,
        scratch: Path = Path()
    ) {
        if (box <= 0f || width <= 0f) return
        paint.color = color
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = width * GRID / box // width is in px at `box`; the canvas is scaled to the grid
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        val p = scratch
        val key = glyphKey(kind)
        val exit = ManeuverSpec.roundaboutExit(key)
        c.withTranslation(cx - box / 2f, cy - box / 2f) {
            withScale(box / GRID, box / GRID) {
                if (exit > 0) {
                    drawRoundaboutExit(exit, p, paint, label, color)
                } else when (key) {
                    "arrive" -> drawArrive(p, paint)
                    "ferry" -> drawFerry(p, paint)
                    "recalculating" -> drawRecalculating(p, paint)
                    "roundabout" -> drawRoundaboutEnter(p, paint)
                    "uturn" -> drawUTurn(p, paint)
                    "left" -> mirrorIf { drawTurn(p, paint) }
                    "right" -> drawTurn(p, paint)
                    "slight_left" -> mirrorIf { drawSlight(p, paint) }
                    "slight_right" -> drawSlight(p, paint)
                    "sharp_left" -> mirrorIf { drawSharp(p, paint) }
                    "sharp_right" -> drawSharp(p, paint)
                    "keep_left" -> mirrorIf { drawKeep(p, paint) }
                    "keep_right" -> drawKeep(p, paint)
                    "merge" -> drawMerge(p, paint)
                    "merge_left" -> mirrorIf { drawMergeSide(p, paint) }
                    "merge_right" -> drawMergeSide(p, paint)
                    "ramp_left" -> mirrorIf { drawRamp(p, paint) }
                    "ramp_right" -> drawRamp(p, paint)
                    "exit_left" -> mirrorIf { drawExit(p, paint) }
                    "exit_right" -> drawExit(p, paint)
                    else -> drawStraight(p, paint)
                }
            }
        }
    }

    // ---- shared building blocks ----

    private fun cosd(deg: Float): Float = cos(deg * RAD)
    private fun sind(deg: Float): Float = sin(deg * RAD)

    /** Runs [block] mirrored around the grid's vertical centre line (x = 24) when [left]. */
    private inline fun Canvas.mirrorIf(left: Boolean = true, block: Canvas.() -> Unit) {
        if (left) withScale(-1f, 1f, 24f, 0f) { block() } else block()
    }

    /** Open arrowhead: a round-capped polyline from one barb through the tip to the other. */
    private fun Canvas.barbs(p: Path, paint: Paint, tipX: Float, tipY: Float, dirDeg: Float, length: Float = 10.4f, spread: Float = 38f) {
        val a1 = (dirDeg - spread) * RAD
        val a2 = (dirDeg + spread) * RAD
        p.reset()
        p.moveTo(tipX - length * cos(a1), tipY - length * sin(a1))
        p.lineTo(tipX, tipY)
        p.lineTo(tipX - length * cos(a2), tipY - length * sin(a2))
        drawPath(p, paint)
    }

    /** Arrowhead with a flat base ([halfWidth] each side of the travel direction); used on rings. */
    private fun Canvas.headFlat(p: Path, paint: Paint, tipX: Float, tipY: Float, dirDeg: Float, length: Float, halfWidth: Float) {
        val dx = cosd(dirDeg)
        val dy = sind(dirDeg)
        val nx = -dy
        val ny = dx
        val bx = tipX - length * dx
        val by = tipY - length * dy
        p.reset()
        p.moveTo(bx + halfWidth * nx, by + halfWidth * ny)
        p.lineTo(tipX, tipY)
        p.lineTo(bx - halfWidth * nx, by - halfWidth * ny)
        drawPath(p, paint)
    }

    // ---- turns ----

    private fun Canvas.drawStraight(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(24f, 42.5f)
        p.lineTo(24f, 9.6f)
        drawPath(p, paint)
        barbs(p, paint, 24f, 6.4f, 270f)
    }

    /** Right turn: stem up the left, rounded 90-degree elbow, arrow to the right. */
    private fun Canvas.drawTurn(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(16.5f, 42.5f)
        p.lineTo(16.5f, 20f)
        p.arcTo(16.5f, 13f, 30.5f, 27f, 180f, 90f, false)
        p.lineTo(36.5f, 13f)
        drawPath(p, paint)
        barbs(p, paint, 41f, 13f, 0f)
    }

    /** Slight / bear right: a gentle bend from a straight stem to a diagonal arrow. */
    private fun Canvas.drawSlight(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(21f, 42.5f)
        p.lineTo(21f, 30f)
        p.cubicTo(21f, 21.5f, 27.5f, 18f, 35f, 12.5f)
        drawPath(p, paint)
        barbs(p, paint, 37.5f, 10.5f, 322f)
    }

    /** Sharp right: a tight elbow over the top with the arrow descending diagonally. */
    private fun Canvas.drawSharp(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(17f, 42.5f)
        p.lineTo(17f, 22f)
        p.arcTo(17f, 15.5f, 30f, 28.5f, 180f, 90f, false)
        p.lineTo(26.5f, 15.5f)
        p.lineTo(35f, 24f)
        drawPath(p, paint)
        barbs(p, paint, 39.4f, 28.8f, 47f, length = 8.6f, spread = 36f)
    }

    /** U-turn: always hooks to the right (India, left-hand traffic). */
    private fun Canvas.drawUTurn(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(14f, 42.5f)
        p.lineTo(14f, 21.5f)
        p.cubicTo(14f, 8f, 34f, 8f, 34f, 21.5f)
        p.lineTo(34f, 29f)
        drawPath(p, paint)
        barbs(p, paint, 34f, 37f, 90f)
    }

    // ---- forks, keeps, merges ----

    /** Keep / fork right: split road, the chosen right branch carries the arrow, the left stays a stub. */
    private fun Canvas.drawKeep(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(24f, 42.5f)
        p.lineTo(24f, 28f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(24f, 28f)
        p.cubicTo(24f, 20.5f, 28.5f, 17.5f, 35f, 11.5f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(24f, 28f)
        p.cubicTo(24f, 20.5f, 19.5f, 17.5f, 13f, 11.5f)
        drawPath(p, paint)
        barbs(p, paint, 37.8f, 9f, 320f, length = 10f, spread = 38f)
    }

    /** Merge (side-neutral): main road straight ahead with traffic joining from both sides. */
    private fun Canvas.drawMerge(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(24f, 42.5f)
        p.lineTo(24f, 12f)
        drawPath(p, paint)
        barbs(p, paint, 24f, 6.8f, 270f, length = 10.2f, spread = 38f)
        p.reset()
        p.moveTo(8.5f, 42.5f)
        p.cubicTo(8.5f, 33f, 15f, 29.5f, 24f, 28.5f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(39.5f, 42.5f)
        p.cubicTo(39.5f, 33f, 33f, 29.5f, 24f, 28.5f)
        drawPath(p, paint)
    }

    /** Merge right: main road on the right with its arrow, a side road joining it from the left. */
    private fun Canvas.drawMergeSide(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(30.5f, 42.5f)
        p.lineTo(30.5f, 11f)
        drawPath(p, paint)
        barbs(p, paint, 30.5f, 6.6f, 270f)
        p.reset()
        p.moveTo(10f, 42.5f)
        p.cubicTo(10f, 33f, 16.5f, 28.5f, 25f, 27.5f)
        p.cubicTo(28.4f, 27.1f, 30.5f, 25f, 30.5f, 21.5f)
        drawPath(p, paint)
    }

    // ---- ramps and exits ----

    /** Ramp right: leaves the road sideways after a short vertical stem. */
    private fun Canvas.drawRamp(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(17.5f, 42.5f)
        p.lineTo(17.5f, 30.5f)
        p.cubicTo(17.5f, 24.5f, 21.5f, 21.5f, 27f, 20f)
        p.lineTo(36.5f, 14.8f)
        drawPath(p, paint)
        barbs(p, paint, 40.4f, 12.6f, 334f, length = 9.4f, spread = 36f)
    }

    /** Exit right: the main road carries straight on while an arrowed exit branch peels off right. */
    private fun Canvas.drawExit(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(14f, 42.5f)
        p.lineTo(14f, 7f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(14f, 33f)
        p.lineTo(14f, 27.5f)
        p.cubicTo(14f, 22f, 19.5f, 20f, 27f, 18f)
        p.lineTo(35f, 11.8f)
        drawPath(p, paint)
        barbs(p, paint, 39.2f, 8.6f, 322f)
    }

    // ---- roundabouts ----

    /** Generic roundabout: entry stem and a clockwise ring ending in an open arrowhead (India). */
    private fun Canvas.drawRoundaboutEnter(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(24f, 42.5f)
        p.lineTo(24f, 35f)
        drawPath(p, paint)
        p.reset()
        p.arcTo(12.5f, 12f, 35.5f, 35f, 90f, 250f, true)
        drawPath(p, paint)
        val endA = 340f
        val tDeg = endA + 90f // tangent in the clockwise direction of travel
        val tipX = 24f + 11.5f * cosd(endA) + 4.2f * cosd(tDeg)
        val tipY = 23.5f + 11.5f * sind(endA) + 4.2f * sind(tDeg)
        headFlat(p, paint, tipX, tipY, tDeg, length = 7.6f, halfWidth = 4.1f)
    }

    /** Numbered roundabout exit: ring, radial exit arrow at the exit bearing, numeral in the ring. */
    private fun Canvas.drawRoundaboutExit(exit: Int, p: Path, paint: Paint, label: TextPaint, color: Int) {
        val bearing = ManeuverSpec.roundaboutBearing(exit)
        val ringCx = 24f
        val ringCy = 23.5f
        val ringR = 11.5f
        val tipR = 21f
        p.reset()
        p.moveTo(ringCx, 42.5f)
        p.lineTo(ringCx, ringCy + ringR)
        drawPath(p, paint)
        // A full 360° Path.arcTo draws nothing on the device, so the closed ring is a stroked circle.
        drawCircle(ringCx, ringCy, ringR, paint)
        val cosB = cosd(bearing)
        val sinB = sind(bearing)
        p.reset()
        p.moveTo(ringCx + ringR * cosB, ringCy + ringR * sinB)
        p.lineTo(ringCx + (tipR - 7.4f) * cosB, ringCy + (tipR - 7.4f) * sinB)
        drawPath(p, paint)
        headFlat(p, paint, ringCx + tipR * cosB, ringCy + tipR * sinB, bearing, length = 7.4f, halfWidth = 4.0f)
        // Numeral centred in the ring (two digits drop a size to keep clear of the stroke).
        label.color = color
        label.style = Paint.Style.FILL
        label.textAlign = Paint.Align.CENTER
        label.textSize = if (exit >= 10) 12.8f else 16f
        val baseline = ringCy - (label.ascent() + label.descent()) / 2f
        drawText(EXIT_TEXT[exit], ringCx, baseline, label)
    }

    // ---- other manoeuvres ----

    /** Recalculating: an almost-closed clockwise ring with an arrowhead on its open end. */
    private fun Canvas.drawRecalculating(p: Path, paint: Paint) {
        p.reset()
        p.arcTo(11.5f, 11.5f, 36.5f, 36.5f, 300f, 280f, true)
        drawPath(p, paint)
        val endA = 220f
        val tDeg = endA + 90f
        val tipX = 24f + 12.5f * cosd(endA) + 3.6f * cosd(tDeg)
        val tipY = 24f + 12.5f * sind(endA) + 3.6f * sind(tDeg)
        headFlat(p, paint, tipX, tipY, tDeg, length = 8.4f, halfWidth = 4.4f)
    }

    /** Arrive: destination pin with a dot in its head. */
    private fun Canvas.drawArrive(p: Path, paint: Paint) {
        val pinCx = 24f
        val pinCy = 17.5f
        val pinR = 11.5f
        p.reset()
        p.arcTo(pinCx - pinR, pinCy - pinR, pinCx + pinR, pinCy + pinR, 140f, 260f, true)
        drawPath(p, paint)
        // Short lead curves from the circle's lower flanks down to the pin tip.
        val lx = pinCx + pinR * cosd(140f)
        val ly = pinCy + pinR * sind(140f)
        val rx = pinCx + pinR * cosd(40f)
        val ry = pinCy + pinR * sind(40f)
        p.reset()
        p.moveTo(lx, ly)
        p.cubicTo(lx - 0.5f, ly + 7.5f, 20.5f, 39.5f, 24f, 43f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(rx, ry)
        p.cubicTo(rx + 0.5f, ry + 7.5f, 27.5f, 39.5f, 24f, 43f)
        drawPath(p, paint)
        paint.style = Paint.Style.FILL
        drawCircle(pinCx, pinCy, 3.3f, paint)
        paint.style = Paint.Style.STROKE
    }

    /** Ferry: boat with hull, cabin, funnel and a single wave line. */
    private fun Canvas.drawFerry(p: Path, paint: Paint) {
        p.reset()
        p.moveTo(8.5f, 27f)
        p.lineTo(39.5f, 27f)
        p.lineTo(34.5f, 35.5f)
        p.lineTo(13.5f, 35.5f)
        p.close()
        drawPath(p, paint)
        p.reset()
        p.moveTo(17.5f, 27f)
        p.lineTo(17.5f, 19.5f)
        p.lineTo(30.5f, 19.5f)
        p.lineTo(30.5f, 27f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(26f, 19.5f)
        p.lineTo(26f, 13.5f)
        p.lineTo(30f, 13.5f)
        drawPath(p, paint)
        p.reset()
        p.moveTo(7f, 41.5f)
        for (i in 0 until 4) {
            val x0 = 7f + i * 8.5f
            p.cubicTo(x0 + 2.2f, 38.2f, x0 + 6.3f, 44.8f, x0 + 8.5f, 41.5f)
        }
        drawPath(p, paint)
    }
}
