package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.media.MediaMetadata
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.net.toUri
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The currently playing track's cover art: a small pre-rounded tile for the legacy media card,
 * plus an HD square Now Playing stage (always decoded for the full-bleed phone header and the
 * dash alongside it), a tiny wash backdrop and the dominant accent. Phone-local only: never sent
 * to the dash, never written to disk.
 */
data class AlbumArt(
    val trackKey: String = "",
    val bitmap: Bitmap? = null,
    val stage: Bitmap? = null,
    val backdrop: Bitmap? = null,
    val accent: Int = 0
)

/** The Now Playing visual bundle derived once from a track's cover. */
data class AlbumArtStage(val stage: Bitmap, val backdrop: Bitmap, val accent: Int)

/** Pure album-art decisions, unit-tested on the JVM. */
internal object AlbumArtPolicy {
    fun trackKey(packageName: String, title: String, artist: String, album: String): String =
        packageName + "\u0000" + title + "\u0000" + artist + "\u0000" + album

    /** True only when [artKey] belongs to this exact, available track and a bitmap is present. */
    fun matches(artKey: String, hasBitmap: Boolean, media: MediaInfo): Boolean =
        hasBitmap && media.available && media.title.isNotBlank() && artKey.isNotEmpty() &&
            artKey == trackKey(media.packageName, media.title, media.artist, media.album)

    /**
     * Power-of-two `inSampleSize` so the decoded short side stays at or above [target] but below
     * 2x [target]: a 1000 px cover decodes at 250 px for a 128 px tile, never at full size.
     */
    fun sampleSizeFor(shortSide: Int, target: Int): Int {
        if (shortSide <= 0 || target <= 0) return 1
        var sample = 1
        while (sample * 2 > 0 && shortSide / (sample * 2) >= target) sample *= 2
        return sample
    }

    /** Returns [left, top, side] of the centred square crop, or null for an empty image. */
    fun centerCrop(width: Int, height: Int): IntArray? {
        if (width <= 0 || height <= 0) return null
        val side = min(width, height)
        return intArrayOf((width - side) / 2, (height - side) / 2, side)
    }
}

/**
 * Single process-wide loader and small in-memory cache for album art. Requests are cheap (lock +
 * cache check + one queue submit); all I/O, decoding, scaling and accent extraction happen on the
 * one background thread. Tiles keep the existing 6-entry LRU; large Now Playing stages keep a
 * separate 2-entry LRU and are only ever built when Album art on the dash is enabled.
 */
object AlbumArtStore {
    private const val TAG = "AlbumArt"
    private const val CACHE_MAX = 6
    internal const val STAGE_MAX = 2

    private val lock = Any()
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "album-art").apply { isDaemon = true }
    }

    private data class Entry(val signature: String, val bitmap: Bitmap?)
    private data class Loaded(val tile: Bitmap?, val stage: AlbumArtStage?)

    // Access-order LRUs, guarded by [lock].
    private val cache = object : LinkedHashMap<String, Entry>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > CACHE_MAX
    }
    private val stages = object : LinkedHashMap<String, AlbumArtStage>(4, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AlbumArtStage>?): Boolean =
            size > STAGE_MAX
    }

    /** Bumped whenever the desired track/source/stage mode changes, so late decodes are dropped. */
    private var generation = 0
    private var currentKey = ""
    private var currentSig = ""
    private var currentStageWanted = false

    private fun stageKey(key: String, signature: String): String = key + "\u0000" + signature

    /**
     * Tells the store what is playing now. [sourceUri] is the local artwork URI advertised in the
     * session metadata (or null); [signature] is a stable description of the art source or "" when
     * the track has no artwork; [stageWanted] asks for the HD square Now Playing bundle as well.
     * No-op while the same track, source and stage mode stay current with the needed bitmaps.
     */
    fun request(
        context: Context,
        media: MediaInfo,
        metadata: MediaMetadata?,
        sourceUri: String?,
        signature: String,
        stageWanted: Boolean = false
    ) {
        if (!media.available || media.title.isBlank() || metadata == null) {
            reset(evictCache = false)
            return
        }
        val key = AlbumArtPolicy.trackKey(media.packageName, media.title, media.artist, media.album)
        val app = context.applicationContext
        synchronized(lock) {
            val sKey = stageKey(key, signature)
            val sameTrack = key == currentKey && signature == currentSig
            if (sameTrack && stageWanted == currentStageWanted && (!stageWanted || stages[sKey] != null)) return

            generation++
            currentKey = key
            currentSig = signature
            currentStageWanted = stageWanted
            if (!stageWanted) stages.clear()

            val cached = cache[key]?.takeIf { it.signature == signature }
            val cachedTile = cached?.bitmap
            val cachedStage = if (stageWanted) stages[sKey] else null

            if (signature.isEmpty()) {
                cache[key] = Entry(signature, null)
                publishLocked(AlbumArt(key, null))
                return
            }

            // Never leave another track's cover up while this one loads. A cached tile can show at
            // once while a newly requested stage decodes; the stage is gated to the exact track.
            publishLocked(
                AlbumArt(
                    trackKey = key,
                    bitmap = cachedTile,
                    stage = cachedStage?.stage,
                    backdrop = cachedStage?.backdrop,
                    accent = cachedStage?.accent ?: 0
                )
            )
            val needTile = cachedTile == null
            if (!needTile && (!stageWanted || cachedStage != null)) return

            val gen = generation
            try {
                worker.execute {
                    // A newer track/source/mode was requested while this job waited in the queue.
                    if (!isCurrent(gen, key)) return@execute
                    val loaded = try {
                        load(app, metadata, sourceUri, needTile, stageWanted, cachedTile)
                    } catch (e: Throwable) {
                        Log.w(TAG, "album art load failed: ${e.message}")
                        Loaded(cachedTile, null)
                    }
                    finish(gen, key, signature, loaded.tile, loaded.stage)
                }
            } catch (e: Exception) {
                Log.w(TAG, "album art queue failed: ${e.message}")
            }
        }
    }

    /** Clears the visible art and invalidates any in-flight decode; optionally drops both caches. */
    fun reset(evictCache: Boolean) {
        synchronized(lock) {
            generation++
            currentKey = ""
            currentSig = ""
            currentStageWanted = false
            if (evictCache) {
                cache.clear()
                stages.clear()
            }
            publishLocked(AlbumArt())
        }
    }

    /**
     * Releases the large HD Now Playing stages while keeping the tiny tile cache. Used when the UI
     * goes away with no ride running; the next request re-decodes the stage for the Media header.
     */
    fun dropStages() {
        synchronized(lock) {
            stages.clear()
            if (currentKey.isNotEmpty()) {
                val tile = cache[currentKey]?.takeIf { it.signature == currentSig }?.bitmap
                publishLocked(AlbumArt(currentKey, tile))
            }
        }
    }

    internal fun stagedTrackCount(): Int = synchronized(lock) { stages.size }

    private fun isCurrent(gen: Int, key: String): Boolean = synchronized(lock) {
        gen == generation && key == currentKey
    }

    private fun finish(gen: Int, key: String, signature: String, bitmap: Bitmap?, stage: AlbumArtStage?) {
        synchronized(lock) {
            if (gen != generation || key != currentKey || signature != currentSig) {
                return // superseded; let the bitmaps be GC'd
            }
            cache[key] = Entry(signature, bitmap)
            if (currentStageWanted && stage != null) {
                stages[stageKey(key, signature)] = stage
            }
            val live = if (currentStageWanted) stages[stageKey(key, signature)] else null
            publishLocked(
                AlbumArt(
                    trackKey = key,
                    bitmap = bitmap,
                    stage = live?.stage,
                    backdrop = live?.backdrop,
                    accent = live?.accent ?: 0
                )
            )
        }
    }

    private fun publishLocked(art: AlbumArt) {
        if (CompanionBus.albumArt.value != art) CompanionBus.albumArt.value = art
    }

    // ------------------------------------------------------------------ worker side

    private fun load(
        context: Context,
        md: MediaMetadata,
        sourceUri: String?,
        needTile: Boolean,
        wantStage: Boolean,
        cachedTile: Bitmap?
    ): Loaded {
        val target = if (wantStage) NowPlayingLayout.STAGE_PX else MediaCardLayout.ART_SCALE
        val source = findSource(context, md, sourceUri, target) ?: return Loaded(cachedTile, null)
        try {
            val tile = if (needTile && cachedTile == null) squareArt(source) else cachedTile
            val stage = if (wantStage) buildStage(source) else null
            return Loaded(tile, stage)
        } finally {
            source.recycle()
        }
    }

    private fun findSource(context: Context, md: MediaMetadata, sourceUri: String?, target: Int): Bitmap? {
        // Best source first: dedicated cover bitmap, then the advertised local URI, then general
        // artwork, then the session's display icon as a last resort. Nothing is fetched remotely.
        embeddedRaw(md, MediaMetadata.METADATA_KEY_ALBUM_ART)?.let { return it }
        if (sourceUri != null) decodeUriSource(context, sourceUri, target)?.let { return it }
        embeddedRaw(md, MediaMetadata.METADATA_KEY_ART)?.let { return it }
        embeddedRaw(md, MediaMetadata.METADATA_KEY_DISPLAY_ICON)?.let { return it }
        return null
    }

    private fun embeddedRaw(md: MediaMetadata, key: String): Bitmap? {
        val src = try {
            md.getBitmap(key)
        } catch (e: Throwable) {
            Log.d(TAG, "embedded art unavailable: ${e.message}")
            null
        } ?: return null
        if (src.isRecycled || src.width <= 0 || src.height <= 0) return null
        return src
    }

    private fun decodeUriSource(context: Context, raw: String, target: Int): Bitmap? {
        val uri = try {
            raw.toUri()
        } catch (e: Exception) {
            null
        } ?: return null
        when (uri.scheme?.lowercase(Locale.ROOT)) {
            "content", "file", "android.resource" -> Unit
            else -> return null // http(s) and anything else: never fetch artwork over the network
        }
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val boundsStream = try {
            resolver.openInputStream(uri)
        } catch (e: Exception) {
            Log.d(TAG, "art uri open failed: ${e.message}")
            null
        } ?: return null
        try {
            // decodeStream returns null when inJustDecodeBounds is set; it only fills the bounds.
            boundsStream.use { BitmapFactory.decodeStream(it, null, bounds) }
        } catch (e: Exception) {
            Log.d(TAG, "art uri bounds failed: ${e.message}")
            return null
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = AlbumArtPolicy.sampleSizeFor(min(bounds.outWidth, bounds.outHeight), target)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return try {
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (e: Exception) {
            Log.d(TAG, "art uri decode failed: ${e.message}")
            null
        }
    }

    private fun buildStage(source: Bitmap): AlbumArtStage? {
        val stage = squareStage(source, NowPlayingLayout.STAGE_PX) ?: return null
        val backdrop = makeBackdrop(stage)
        val accent = extractAccent(stage)
        return AlbumArtStage(stage, backdrop, accent)
    }

    /**
     * Centre-crops [source] to a square, halves it with filtered draws until it is at most 2x the
     * target, then makes the final 128x128 tile with anti-aliased rounded corners baked in. Baking
     * the corners means the encoder's hardware canvas and the idle preview's software canvas only
     * ever need a plain filtered `drawBitmap` — no clip path on either.
     */
    private fun squareArt(source: Bitmap): Bitmap? {
        val crop = AlbumArtPolicy.centerCrop(source.width, source.height) ?: return null
        val side = crop[2]
        var left = crop[0]
        var top = crop[1]
        var cur = source
        var curSide = side
        var owned: Bitmap? = null
        val dst = MediaCardLayout.ART_SCALE
        try {
            val srcRect = Rect()
            val dstRect = RectF()
            val scalePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            while (curSide > dst * 2) {
                val nextSide = curSide / 2
                val next = createBitmap(nextSide, nextSide, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(next)
                srcRect.set(left, top, left + curSide, top + curSide)
                dstRect.set(0f, 0f, nextSide.toFloat(), nextSide.toFloat())
                canvas.drawBitmap(cur, srcRect, dstRect, scalePaint)
                owned?.recycle()
                owned = next
                cur = next
                curSide = nextSide
                left = 0
                top = 0
            }
            val out = createBitmap(dst, dst, Bitmap.Config.ARGB_8888)
            val shader = BitmapShader(cur, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val scale = dst / curSide.toFloat()
            val matrix = Matrix()
            matrix.setScale(scale, scale)
            matrix.postTranslate(-left * scale, -top * scale)
            shader.setLocalMatrix(matrix)
            val shaderPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            shaderPaint.shader = shader
            Canvas(out).drawRoundRect(
                0f, 0f,
                dst.toFloat(), dst.toFloat(),
                MediaCardLayout.ART_CORNER_PX, MediaCardLayout.ART_CORNER_PX,
                shaderPaint
            )
            return out
        } finally {
            owned?.recycle()
        }
    }

    /** Centre-crops [source] to a square and scales it with filtered draws to [dst]x[dst]. */
    private fun squareStage(source: Bitmap, dst: Int): Bitmap? {
        val crop = AlbumArtPolicy.centerCrop(source.width, source.height) ?: return null
        var left = crop[0]
        var top = crop[1]
        var cur = source
        var curSide = crop[2]
        var owned: Bitmap? = null
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        try {
            while (curSide > dst * 2) {
                val nextSide = curSide / 2
                val next = createBitmap(nextSide, nextSide, Bitmap.Config.ARGB_8888)
                Canvas(next).drawBitmap(
                    cur,
                    Rect(left, top, left + curSide, top + curSide),
                    RectF(0f, 0f, nextSide.toFloat(), nextSide.toFloat()),
                    paint
                )
                owned?.recycle()
                owned = next
                cur = next
                curSide = nextSide
                left = 0
                top = 0
            }
            val out = createBitmap(dst, dst, Bitmap.Config.ARGB_8888)
            Canvas(out).drawBitmap(
                cur,
                Rect(left, top, left + curSide, top + curSide),
                RectF(0f, 0f, dst.toFloat(), dst.toFloat()),
                paint
            )
            return out
        } finally {
            owned?.recycle()
        }
    }

    /** Tiny 64x36 ambient wash: the cover squeezed small, then darkened with a soft vignette. */
    private fun makeBackdrop(stage: Bitmap): Bitmap {
        val w = NowPlayingLayout.BACKDROP_W
        val h = NowPlayingLayout.BACKDROP_H
        val out = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawBitmap(stage, Rect(0, 0, stage.width, stage.height), RectF(0f, 0f, w.toFloat(), h.toFloat()), Paint(Paint.FILTER_BITMAP_FLAG))
        val px = IntArray(w * h)
        out.getPixels(px, 0, w, 0, 0, w, h)
        for (y in 0 until h) {
            val t = y / (h - 1f)
            val fy = 0.70f - 0.34f * t
            for (x in 0 until w) {
                val edge = 0.86f + 0.14f * sin(PI * x / (w - 1f)).toFloat()
                val f = fy * edge
                val c = px[y * w + x]
                val r = ((c shr 16) and 0xFF) * f
                val g = ((c shr 8) and 0xFF) * f
                val b = (c and 0xFF) * f
                px[y * w + x] = (0xFF shl 24) or
                    (r.toInt().coerceIn(0, 255) shl 16) or
                    (g.toInt().coerceIn(0, 255) shl 8) or
                    b.toInt().coerceIn(0, 255)
            }
        }
        out.setPixels(px, 0, w, 0, 0, w, h)
        return out
    }

    private fun extractAccent(stage: Bitmap): Int {
        val n = NowPlayingLayout.ACCENT_PX
        val small = try {
            stage.scale(n, n)
        } catch (e: Throwable) {
            Log.d(TAG, "accent sample failed: ${e.message}")
            null
        } ?: return NowPlayingAccent.fromPixels(IntArray(0))
        return try {
            val px = IntArray(n * n)
            small.getPixels(px, 0, n, 0, 0, n, n)
            NowPlayingAccent.fromPixels(px)
        } finally {
            if (small !== stage) small.recycle()
        }
    }
}
