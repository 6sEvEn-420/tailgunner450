package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.core.graphics.createBitmap
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.min

/**
 * Local-only wallpaper library. Photos are downscaled once on import; videos are copied with a
 * hard size limit and paired with a 1052x600 poster frame. Everything lives under
 * `files/wallpapers/` plus a small `index.json`; nothing is uploaded or shared.
 */
object WallpaperStore {
    private const val DIR = "wallpapers"
    private const val INDEX = "index.json"
    private const val LEGACY = "dash_wallpaper.jpg"
    private const val TARGET_W = 1052
    private const val TARGET_H = 600
    private const val MAX_VIDEO_BYTES = 80L * 1024L * 1024L
    private val ID_PATTERN = Regex("wp_[0-9a-f]{10}")

    /** Guards only short index reads/writes; long copies and decodes run outside this lock so the
     * ride-render thread never waits on a wallpaper import. */
    private val INDEX_LOCK = Any()

    private data class VideoImport(val durationMs: Long, val aspect: Float, val poster: Bitmap)

    fun libraryDir(context: Context): File = File(context.filesDir, DIR)

    fun legacyFile(context: Context): File = File(context.filesDir, LEGACY)

    fun indexFile(context: Context): File = File(libraryDir(context), INDEX)

    fun fileFor(context: Context, item: WallpaperItem): File = File(libraryDir(context), item.fileName)

    /** Poster for a video, or the photo itself for a still. */
    fun posterFile(context: Context, item: WallpaperItem): File =
        if (item.kind == WallpaperKind.PHOTO) fileFor(context, item)
        else File(libraryDir(context), "${item.id}.jpg")

    /** File drawn when the wallpaper is shown as a still (photo file or video poster). */
    fun stillFile(context: Context, item: WallpaperItem): File = posterFile(context, item)

    /** Cheap change token for the background renderer, which polls it every few seconds. */
    fun indexStamp(context: Context): Long {
        val f = indexFile(context)
        return if (f.exists()) f.lastModified() * 31L + f.length() else 0L
    }

    fun library(context: Context): List<WallpaperItem> = synchronized(INDEX_LOCK) { libraryLocked(context) }

    private fun libraryLocked(context: Context): List<WallpaperItem> {
        val dir = libraryDir(context).apply { mkdirs() }
        migrateLegacyLocked(context, dir)
        val raw = readIndex(context)
        val valid = raw.filter { item ->
            isCanonical(item) && fileFor(context, item).exists() &&
                (item.kind == WallpaperKind.PHOTO || posterFile(context, item).exists())
        }
        if (valid.size != raw.size) writeIndex(context, valid)
        return valid
    }

    /**
     * Only entries created by [WallpaperStore] itself may be displayed. Generated ids are
     * `wp_` plus ten lowercase hex characters and file names are derived from the id, so stray
     * files dropped into `files/wallpapers/` or hand-edited index entries can never take over the
     * dash home screen; [libraryLocked] drops them from the index on the next read.
     */
    private fun isCanonical(item: WallpaperItem): Boolean {
        if (!ID_PATTERN.matches(item.id)) return false
        val expected = if (item.kind == WallpaperKind.PHOTO) "${item.id}.jpg" else "${item.id}.mp4"
        return item.fileName == expected
    }

    fun hasWallpaper(context: Context): Boolean = library(context).isNotEmpty()

    /**
     * Imports one or more photos from the system picker. Returns how many were added. Photos that
     * fail to decode are skipped; the call fails only when none could be imported.
     */
    fun importPhotos(context: Context, uris: List<Uri>): Result<Int> = runCatching {
        if (uris.isEmpty()) return@runCatching 0
        val dir = libraryDir(context).apply { mkdirs() }
        var added = 0
        var lastError: Throwable? = null
        val resolver = context.contentResolver
        for (uri in uris) {
            if (synchronized(INDEX_LOCK) { libraryLocked(context).size } >= WallpaperPlayback.MAX_ITEMS) {
                lastError = IllegalStateException("Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items max)")
                break
            }
            val item = runCatching { decodePhoto(resolver, uri, dir) }.getOrElse {
                lastError = it
                null
            } ?: continue
            val committed = synchronized(INDEX_LOCK) {
                val items = libraryLocked(context).toMutableList()
                if (items.size >= WallpaperPlayback.MAX_ITEMS) {
                    false
                } else {
                    items.add(item)
                    writeIndex(context, items)
                    true
                }
            }
            if (!committed) {
                fileFor(context, item).delete()
                lastError = IllegalStateException("Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items max)")
                break
            }
            added++
        }
        if (added == 0) throw lastError ?: IllegalStateException("Could not read that photo")
        added
    }

    /** Imports one short muted MP4 at up to 1080p and 30 seconds, with a poster still. */
    fun importVideo(context: Context, uri: Uri): Result<WallpaperItem> = runCatching {
        if (synchronized(INDEX_LOCK) { libraryLocked(context).size } >= WallpaperPlayback.MAX_ITEMS) {
            error("Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items max)")
        }
        val dir = libraryDir(context).apply { mkdirs() }
        val id = newId()
        val tmp = File(dir, "$id.tmp")
        val posterTmp = File(dir, "$id.poster.tmp")
        val poster = File(dir, "$id.jpg")
        val video = File(dir, "$id.mp4")
        try {
            var total = 0L
            val input = context.contentResolver.openInputStream(uri) ?: error("Could not open that video")
            input.use { source ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(256 * 1024)
                    while (true) {
                        val n = source.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_VIDEO_BYTES) error("Video is larger than 80 MB")
                        out.write(buf, 0, n)
                    }
                }
            }
            if (total <= 0L) error("The video is empty")
            val meta = probeVideo(tmp)
            try {
                FileOutputStream(posterTmp).use { out ->
                    if (!meta.poster.compress(Bitmap.CompressFormat.JPEG, 90, out)) error("Could not save the video poster")
                }
            } finally {
                meta.poster.recycle()
            }
            if (!posterTmp.renameTo(poster)) {
                posterTmp.copyTo(poster, overwrite = true)
                posterTmp.delete()
            }
            if (!tmp.renameTo(video)) {
                tmp.copyTo(video, overwrite = true)
                tmp.delete()
            }
            val item = WallpaperItem(
                id = id,
                kind = WallpaperKind.VIDEO,
                fileName = video.name,
                durationMs = meta.durationMs,
                aspect = meta.aspect,
                addedAt = System.currentTimeMillis()
            )
            synchronized(INDEX_LOCK) {
                val items = libraryLocked(context).toMutableList()
                if (items.size >= WallpaperPlayback.MAX_ITEMS) {
                    error("Wallpaper library is full (${WallpaperPlayback.MAX_ITEMS} items max)")
                }
                items.add(item)
                writeIndex(context, items)
            }
            item
        } catch (t: Throwable) {
            tmp.delete()
            posterTmp.delete()
            poster.delete()
            video.delete()
            throw t
        }
    }

    /** Removes one library entry and its files. Returns true when it existed. */
    fun remove(context: Context, id: String): Boolean = synchronized(INDEX_LOCK) {
        val items = libraryLocked(context)
        val target = items.firstOrNull { it.id == id } ?: return@synchronized false
        fileFor(context, target).delete()
        if (target.kind == WallpaperKind.VIDEO) posterFile(context, target).delete()
        writeIndex(context, items.filterNot { it.id == id })
        true
    }

    /** Removes every custom wallpaper and the legacy single-file wallpaper, if any. */
    fun clear(context: Context) {
        synchronized(INDEX_LOCK) {
            val dir = libraryDir(context)
            dir.listFiles()?.forEach { it.delete() }
            legacyFile(context).delete()
        }
    }

    /** Decodes the still frame for [item] at its stored resolution. */
    fun loadStill(context: Context, item: WallpaperItem): Bitmap? {
        val file = stillFile(context, item)
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
    }

    /** Small decoded copy for the library strip. */
    fun loadThumb(context: Context, item: WallpaperItem, targetPx: Int = 240): Bitmap? {
        val file = stillFile(context, item)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / (sample * 2) >= targetPx && bounds.outHeight / (sample * 2) >= targetPx * 9 / 16) {
                sample *= 2
            }
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }

    // ------------------------------------------------------------------ internals

    private fun newId(): String = "wp_" + UUID.randomUUID().toString().replace("-", "").take(10)

    private fun decodePhoto(resolver: android.content.ContentResolver, uri: Uri, dir: File): WallpaperItem {
        val source = ImageDecoder.createSource(resolver, uri)
        val bitmap: Bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width.coerceAtLeast(1)
            val h = info.size.height.coerceAtLeast(1)
            // Keep enough pixels for zooming up to 2.2x at dash size, without storing a 12 MP photo.
            val scale = min(1f, min((TARGET_W * 1.5f) / w, (TARGET_H * 1.5f) / h))
            decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
        }
        val id = newId()
        val name = "$id.jpg"
        val tmp = File(dir, "$id.tmp")
        val dest = File(dir, name)
        try {
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) error("Could not save image")
            }
        } catch (t: Throwable) {
            tmp.delete()
            dest.delete()
            throw t
        } finally {
            bitmap.recycle()
        }
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        return WallpaperItem(id, WallpaperKind.PHOTO, dest.name, addedAt = System.currentTimeMillis())
    }

    private fun probeVideo(file: File): VideoImport {
        checkVideoTrack(file)
        val mmr = MediaMetadataRetriever()
        try {
            mmr.setDataSource(file.absolutePath)
            val w = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val durationMs = mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val rotation = normalizeRotation(mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0)
            if (w <= 0 || h <= 0) error("No video track found in that file")
            if (durationMs !in WallpaperPlayback.MIN_VIDEO_MS..WallpaperPlayback.MAX_VIDEO_MS) {
                error("Choose a video up to 30 seconds long")
            }
            if (w > 1920 || h > 1920 || w.toLong() * h.toLong() > 1920L * 1080L) {
                error("Choose a video up to 1080p")
            }
            val portrait = rotation == 90 || rotation == 270
            val aspect = if (portrait) h.toFloat() / w.toFloat() else w.toFloat() / h.toFloat()
            var frame = runCatching { mmr.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
                ?: runCatching { mmr.getFrameAtTime() }.getOrNull()
                ?: error("Could not read a frame from that video")
            // Most Android builds rotate metadata frames for us; if this one did not, the frame
            // still matches the raw track size. Rotate it before center-cropping the poster.
            if (portrait && frame.width == w && frame.height == h && w != h) {
                val rotated = rotateBitmap(frame, rotation)
                if (rotated !== frame) frame.recycle()
                frame = rotated
            }
            val poster = centerCropPoster(frame)
            frame.recycle()
            return VideoImport(durationMs, aspect, poster)
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun checkVideoTrack(file: File) {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            var format: android.media.MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(android.media.MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    format = f
                    break
                }
            }
            if (format == null) error("No video track found in that file")
            val codec = runCatching {
                MediaCodecList(MediaCodecList.REGULAR_CODECS).findDecoderForFormat(format)
            }.getOrNull()
            if (codec.isNullOrBlank()) error("This phone cannot decode that video. Use H.264 or HEVC.")
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun normalizeRotation(deg: Int): Int = ((deg % 360) + 360) % 360

    private fun rotateBitmap(src: Bitmap, degrees: Int): Bitmap {
        if (degrees == 0) return src
        val matrix = Matrix().apply { postRotate(degrees.toFloat()) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    private fun centerCropPoster(src: Bitmap): Bitmap {
        val dst = createBitmap(TARGET_W, TARGET_H)
        val canvas = Canvas(dst)
        val scale = maxOf(TARGET_W / src.width.toFloat(), TARGET_H / src.height.toFloat())
        val dw = src.width * scale
        val dh = src.height * scale
        val left = (TARGET_W - dw) * 0.5f
        val top = (TARGET_H - dh) * 0.5f
        canvas.drawBitmap(src, null, RectF(left, top, left + dw, top + dh), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return dst
    }

    private fun migrateLegacyLocked(context: Context, dir: File) {
        val legacy = legacyFile(context)
        if (!legacy.exists()) return
        val existing = readIndex(context).filter { it.fileName.isNotBlank() && fileFor(context, it).exists() }
        if (existing.isEmpty() && legacy.length() > 0L) {
            val id = newId()
            val dest = File(dir, "$id.jpg")
            if (!legacy.renameTo(dest)) {
                runCatching { legacy.copyTo(dest, overwrite = true) }
                if (dest.exists()) legacy.delete()
            }
            if (dest.exists() && dest.length() > 0L) {
                writeIndex(
                    context,
                    listOf(WallpaperItem(id, WallpaperKind.PHOTO, dest.name, addedAt = System.currentTimeMillis()))
                )
            }
        } else {
            legacy.delete()
        }
    }

    private fun readIndex(context: Context): List<WallpaperItem> {
        val file = indexFile(context)
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText(Charsets.UTF_8))
            val out = ArrayList<WallpaperItem>(array.length())
            for (i in 0 until array.length()) {
                val o = array.optJSONObject(i) ?: continue
                val kind = when (o.optString("kind")) {
                    "video" -> WallpaperKind.VIDEO
                    "photo" -> WallpaperKind.PHOTO
                    else -> continue
                }
                val id = o.optString("id")
                val name = o.optString("file")
                if (id.isBlank() || name.isBlank()) continue
                out.add(
                    WallpaperItem(
                        id = id,
                        kind = kind,
                        fileName = name,
                        durationMs = o.optLong("durationMs", 0L),
                        aspect = o.optDouble("aspect", 1.7533333).toFloat().takeIf { it.isFinite() && it > 0f } ?: 1.7533333f,
                        addedAt = o.optLong("addedAt", 0L)
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    private fun writeIndex(context: Context, items: List<WallpaperItem>) {
        val dir = libraryDir(context).apply { mkdirs() }
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("kind", if (item.kind == WallpaperKind.VIDEO) "video" else "photo")
                    .put("file", item.fileName)
                    .put("durationMs", item.durationMs)
                    .put("aspect", item.aspect.toDouble())
                    .put("addedAt", item.addedAt)
            )
        }
        val target = indexFile(context)
        val tmp = File(dir, "$INDEX.tmp")
        FileOutputStream(tmp).use { out ->
            out.write(array.toString().toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.copyTo(target, overwrite = true)
            tmp.delete()
        }
    }
}
