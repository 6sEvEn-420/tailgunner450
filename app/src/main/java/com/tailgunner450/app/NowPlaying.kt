package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Paint as AndroidPaint
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/** Fixed geometry for the full-frame Now Playing takeover (526x300 stream coordinates). */
internal object NowPlayingLayout {
    const val FRAME_W = 526f
    const val FRAME_H = 300f
    const val SLEEVE_X = 154f
    const val SLEEVE_Y = 34f
    const val SLEEVE_SIZE = 218f
    const val CAPSULE_X = 94f
    const val CAPSULE_Y = 259f
    const val CAPSULE_W = 338f
    const val CAPSULE_H = 31f
    const val CAPSULE_RADIUS = 15.5f
    const val TEXT_MAX_W = 304f
    const val TEXT_MIN_ARTIST = 75f
    const val TEXT_CX = 263f
    const val TITLE_SIZE = 13.5f
    const val ARTIST_SIZE = 11.5f
    const val TEXT_BASELINE = 279f
    const val SEPARATOR = " \u00b7 "
    const val PROGRESS_TOP = 282f
    const val PROGRESS_H = 2f
    const val PROGRESS_X0 = CAPSULE_X + 17f
    const val PROGRESS_X1 = CAPSULE_X + CAPSULE_W - 17f
    /** HD square stage: sharp on the full-bleed phone header and still bounded in memory. */
    const val STAGE_PX = 1080
    const val BACKDROP_W = 64
    const val BACKDROP_H = 36
    const val ACCENT_PX = 48
}

/** Fitted single-line caption pieces and their measured widths in stream pixels. */
internal data class FittedCaption(
    val title: String,
    val artist: String,
    val titleW: Float,
    val sepW: Float,
    val artistW: Float
) {
    val hasArtist: Boolean get() = artist.isNotEmpty()
    val totalW: Float get() = titleW + if (hasArtist) sepW + artistW else 0f
}

/**
 * Smart caption fitting for the Now Playing capsule: no wrapping, no shrinking, no marquee.
 * Pure and unit-tested; the renderer calls it only when title/artist changes.
 */
internal object NowPlayingText {
    fun fit(
        titleRaw: String,
        artistRaw: String,
        measure: (String, Boolean) -> Float,
        ellipsize: (String, Float, Boolean) -> String,
        maxWidth: Float = NowPlayingLayout.TEXT_MAX_W,
        minArtist: Float = NowPlayingLayout.TEXT_MIN_ARTIST,
        separator: String = NowPlayingLayout.SEPARATOR
    ): FittedCaption {
        val title = titleRaw.trim()
        val artist = artistRaw.trim()
        var titleW = measure(title, true)
        if (titleW > maxWidth) {
            val cut = ellipsize(title, maxWidth, true)
            return FittedCaption(cut, "", measure(cut, true), 0f, 0f)
        }
        if (artist.isEmpty()) return FittedCaption(title, "", titleW, 0f, 0f)
        val sepW = measure(separator, false)
        val remaining = maxWidth - titleW - sepW
        if (remaining < minArtist) return FittedCaption(title, "", titleW, 0f, 0f)
        val cutArtist = ellipsize(artist, remaining, false).trim()
        if (cutArtist.isEmpty()) return FittedCaption(title, "", titleW, 0f, 0f)
        val artistW = measure(cutArtist, false)
        if (artistW > remaining + 0.5f) {
            // Defensive: a custom ellipsizer that ignores the budget falls back to title only.
            return FittedCaption(title, "", titleW, 0f, 0f)
        }
        return FittedCaption(title, cutArtist, titleW, sepW, artistW)
    }
}

/**
 * Progress extrapolation for the capsule hairline. Position/duration come from the media
 * session's PlaybackState; the anchor is a wall-clock millisecond stamp. Returns -1 when the
 * duration is unknown (live streams) so the renderer hides the whole hairline.
 */
internal object NowPlayingProgress {
    fun fraction(media: MediaInfo, nowMs: Long): Float {
        if (!media.available) return -1f
        val duration = media.durationMs
        if (duration <= 0L) return -1f
        var pos = media.positionMs.coerceAtLeast(0L)
        if (media.playing && media.positionAtWallMs > 0L) {
            val elapsed = (nowMs - media.positionAtWallMs).coerceAtLeast(0L)
            val speed = if (media.playbackSpeed > 0f) media.playbackSpeed else 1f
            pos += (elapsed * speed).toLong()
        }
        return (pos.toDouble() / duration.toDouble()).toFloat().coerceIn(0f, 1f)
    }
}

/**
 * Dominant cover accent: score pixels (48x48 sample) by saturation and brightness, average the
 * top 8% (min 12), lift saturation/value, and fall back to a brightened neutral average for
 * monochrome covers. Pure math so it is testable on the JVM.
 */
internal object NowPlayingAccent {
    fun fromPixels(pixels: IntArray): Int {
        if (pixels.isEmpty()) return 0xFFC7C7C8.toInt()
        val n = pixels.size
        val scores = FloatArray(n)
        val hsv = FloatArray(3)
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        for (i in pixels.indices) {
            val c = pixels[i]
            val r = ((c shr 16) and 0xFF) / 255f
            val g = ((c shr 8) and 0xFF) / 255f
            val b = (c and 0xFF) / 255f
            sumR += r; sumG += g; sumB += b
            rgbToHsv(r, g, b, hsv)
            scores[i] = hsv[1] * (0.25f + 0.75f * hsv[2])
        }
        val order = IntArray(n) { it }
        val sorted = order.sortedByDescending { scores[it] }
        val take = max(12, ceil(n * 0.08).toInt()).coerceAtMost(n)
        var topScore = 0.0
        var tr = 0.0; var tg = 0.0; var tb = 0.0
        for (k in 0 until take) {
            val idx = sorted[k]
            topScore += scores[idx]
            val c = pixels[idx]
            tr += ((c shr 16) and 0xFF) / 255.0
            tg += ((c shr 8) and 0xFF) / 255.0
            tb += (c and 0xFF) / 255.0
        }
        val meanScore = (topScore / take).toFloat()
        if (meanScore < 0.18f) {
            val ar = (sumR / n).toFloat()
            val ag = (sumG / n).toFloat()
            val ab = (sumB / n).toFloat()
            val m = max(ar, max(ag, ab))
            if (m <= 0.001f) return 0xFFC7C7C8.toInt()
            val k = 200f / 255f / m
            return argb(min(1f, ar * k), min(1f, ag * k), min(1f, ab * k))
        }
        rgbToHsv((tr / take).toFloat(), (tg / take).toFloat(), (tb / take).toFloat(), hsv)
        val h = hsv[0]
        val s = min(1f, hsv[1] * 1.08f)
        val v = max(hsv[2], 0.86f)
        val out = floatArrayOf(0f, 0f, 0f)
        hsvToRgb(h, s, v, out)
        return argb(out[0], out[1], out[2])
    }

    private fun argb(r: Float, g: Float, b: Float): Int =
        (0xFF shl 24) or
            ((r * 255f + 0.5f).toInt().coerceIn(0, 255) shl 16) or
            ((g * 255f + 0.5f).toInt().coerceIn(0, 255) shl 8) or
            (b * 255f + 0.5f).toInt().coerceIn(0, 255)

    private fun rgbToHsv(r: Float, g: Float, b: Float, out: FloatArray) {
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val d = mx - mn
        val h = when {
            d <= 0.00001f -> 0f
            mx == r -> ((g - b) / d).let { it - kotlin.math.floor(it / 6f) * 6f } * 60f
            mx == g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
        out[0] = h
        out[1] = if (mx <= 0.00001f) 0f else d / mx
        out[2] = mx
    }

    private fun hsvToRgb(h: Float, s: Float, v: Float, out: FloatArray) {
        val c = v * s
        val hp = ((h % 360f) + 360f) % 360f / 60f
        val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
        val m = v - c
        val r: Float; val g: Float; val b: Float
        when {
            hp < 1f -> { r = c; g = x; b = 0f }
            hp < 2f -> { r = x; g = c; b = 0f }
            hp < 3f -> { r = 0f; g = c; b = x }
            hp < 4f -> { r = 0f; g = x; b = c }
            hp < 5f -> { r = x; g = 0f; b = c }
            else -> { r = c; g = 0f; b = x }
        }
        out[0] = (r + m).coerceIn(0f, 1f)
        out[1] = (g + m).coerceIn(0f, 1f)
        out[2] = (b + m).coerceIn(0f, 1f)
    }
}

/**
 * One reusable text measurer for the Now Playing capsule. Fitting runs only when the frame's
 * metadata changes (in the frame builders), never per rendered frame; the paints are shared and
 * read synchronously, matching the renderer's own sans-serif title/artist faces.
 */
internal object NowPlayingFit {
    private val titlePaint = TextPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textSize = NowPlayingLayout.TITLE_SIZE
        letterSpacing = 0f
    }
    private val artistPaint = TextPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        textSize = NowPlayingLayout.ARTIST_SIZE
        letterSpacing = 0f
    }

    private fun measure(str: String, title: Boolean): Float =
        (if (title) titlePaint else artistPaint).measureText(str)

    private fun ellipsize(str: String, maxWidth: Float, title: Boolean): String {
        val paint = if (title) titlePaint else artistPaint
        if (paint.measureText(str) <= maxWidth) return str
        return TextUtils.ellipsize(str, paint, maxWidth.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
    }

    fun fit(media: MediaInfo): FittedCaption =
        NowPlayingText.fit(media.title, media.artist, ::measure, ::ellipsize)
}

/** Precomputed Now Playing frame inputs, filled once per frame build from current state. */
internal data class NowPlayingSnapshot(
    val active: Boolean = false,
    val stage: Bitmap? = null,
    val backdrop: Bitmap? = null,
    val accent: Int = 0,
    val paused: Boolean = false,
    val progress: Float = -1f,
    val caption: FittedCaption = FittedCaption("", "", 0f, 0f, 0f)
)

internal object NowPlayingState {
    /**
     * Now Playing takes over the dash home whenever the toggle is on and a media session with a
     * title exists (playing or paused). A stage is attached only when its track key still matches
     * the current metadata; otherwise the renderer draws the placeholder while the cover decodes.
     */
    fun snapshot(media: MediaInfo, art: AlbumArt, enabled: Boolean, nowMs: Long): NowPlayingSnapshot {
        if (!enabled || !media.available || media.title.isBlank()) return NowPlayingSnapshot()
        val caption = NowPlayingFit.fit(media)
        val stageOk = AlbumArtPolicy.matches(art.trackKey, art.stage != null, media)
        val stage = art.stage?.takeIf { stageOk && !it.isRecycled }
        val backdrop = art.backdrop?.takeIf { stageOk && stage != null && !it.isRecycled }
        return NowPlayingSnapshot(
            active = true,
            stage = stage,
            backdrop = backdrop,
            accent = if (stage != null) art.accent else 0,
            paused = !media.playing,
            progress = NowPlayingProgress.fraction(media, nowMs),
            caption = caption
        )
    }
}
