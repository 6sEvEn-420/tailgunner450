package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.media.Image
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import androidx.core.graphics.createBitmap
import java.nio.ByteBuffer
import kotlin.math.floor

/**
 * Turns a short video clip (bundled theme film or a rider's imported MP4) into exact 526x300 dash
 * frames on demand for the <= 6 fps Tripper Dash stream. Runs only on the ride-render thread.
 *
 * The clip is decoded forward through MediaCodec and only the frame matching the requested phase
 * is converted to RGB, at most six times a second. The 1052x600 theme films use the fast exact
 * 2x2 luma box filter; any other size or rotation uses a filtered cover-crop resampler so custom
 * portrait or landscape videos fill the round visor without distortion. The clip loops by
 * seeking back to frame 0, and any failure returns null so callers fall back to a poster still.
 */
internal class DashVideoDecoder(
    private val source: VideoSource,
    private val tag: String = ThemeVideo.TAG
) {
    sealed interface VideoSource {
        data class Raw(val context: Context, val rawRes: Int) : VideoSource
        data class File(val path: String) : VideoSource
    }

    private val outW = ThemeVideo.STREAM_WIDTH
    private val outH = ThemeVideo.STREAM_HEIGHT
    private val pixels = IntArray(outW * outH)
    private val info = MediaCodec.BufferInfo()

    private var extractor: MediaExtractor? = null
    private var codec: MediaCodec? = null
    private var sourceW = 0
    private var sourceH = 0
    private var rotation = 0
    private var loopFrames = 1L
    private var effectiveFps = 30f
    private var inputDone = false
    private var prepared = false
    private var failed = false
    private var outBitmap: Bitmap? = null

    private var anchorPhase = Float.NaN
    private var nextAbsFrame = 0L
    private var lastDeliveredFrame = -1L

    /** Returns the reusable 526x300 frame for [phaseSeconds], or null if decoding failed. */
    @Synchronized
    fun frameAt(phaseSeconds: Float): Bitmap? {
        if (failed) return null
        if (!prepared && !prepare()) {
            failed = true
            return null
        }
        val bmp = outBitmap ?: runCatching {
            createBitmap(outW, outH)
        }.getOrNull()?.also { outBitmap = it } ?: run {
            failed = true
            return null
        }

        if (anchorPhase.isNaN()) {
            anchorPhase = phaseSeconds
            nextAbsFrame = 0L
            lastDeliveredFrame = -1L
        }
        var target = floor((phaseSeconds - anchorPhase).toDouble() * effectiveFps).toLong()
        if (target < 0L || target - nextAbsFrame > 90L || target < nextAbsFrame) {
            // Phase jump or a clock wrap: restart cleanly from frame 0 instead of decoding
            // hundreds of skipped frames or falling behind.
            if (!rewindLoop()) return null
            anchorPhase = phaseSeconds
            target = 0L
            nextAbsFrame = 0L
            lastDeliveredFrame = -1L
        }
        if (target == lastDeliveredFrame) return bmp

        var delivered = false
        var guard = 0
        while (nextAbsFrame <= target && guard < 600) {
            guard++
            if (nextAbsFrame > 0L && nextAbsFrame % loopFrames == 0L) {
                if (!rewindLoop()) return null
            }
            val wantFrame = nextAbsFrame == target
            if (!decodeOne(wantFrame)) {
                failed = true
                release()
                return null
            }
            if (wantFrame) delivered = true
            nextAbsFrame++
        }
        if (!delivered) return null
        lastDeliveredFrame = target
        return bmp
    }

    private fun openExtractor(): MediaExtractor {
        val ex = MediaExtractor()
        when (val s = source) {
            is VideoSource.Raw -> {
                val afd = s.context.resources.openRawResourceFd(s.rawRes)
                    ?: throw IllegalStateException("raw video resource unavailable")
                afd.use { ex.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
            }
            is VideoSource.File -> ex.setDataSource(s.path)
        }
        return ex
    }

    private fun prepare(): Boolean {
        if (source is VideoSource.Raw && source.rawRes == 0) return false
        var ex: MediaExtractor? = null
        var mc: MediaCodec? = null
        return try {
            ex = openExtractor()
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until ex.trackCount) {
                val f = ex.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true) {
                    track = i
                    format = f
                    break
                }
            }
            if (track < 0 || format == null) {
                Log.w(tag, "video clip has no video track")
                ex.release()
                return false
            }
            ex.selectTrack(track)
            sourceW = format.getInteger(MediaFormat.KEY_WIDTH)
            sourceH = format.getInteger(MediaFormat.KEY_HEIGHT)
            if (sourceW <= 0 || sourceH <= 0) {
                Log.w(tag, "video clip has invalid size ${sourceW}x$sourceH")
                ex.release()
                return false
            }
            rotation = normalizeRotation(
                if (format.containsKey(MediaFormat.KEY_ROTATION)) {
                    runCatching { format.getInteger(MediaFormat.KEY_ROTATION) }.getOrDefault(0)
                } else 0
            )
            if (rotation % 90 != 0) rotation = 0

            // Count real video samples so the loop point matches the clip exactly, even when the
            // container duration metadata is slightly short or long.
            ex.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            var frames = 0L
            var lastUs = 0L
            while (ex.sampleTime >= 0L && frames < 100_000L) {
                lastUs = ex.sampleTime
                frames++
                ex.advance()
            }
            if (frames <= 0L) {
                Log.w(tag, "video clip has no frames")
                ex.release()
                return false
            }
            ex.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            loopFrames = frames
            val metaDurationUs = if (format.containsKey(MediaFormat.KEY_DURATION)) {
                runCatching { format.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L)
            } else 0L
            val durationUs = maxOf(lastUs, metaDurationUs)
            val metaFps = if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }.getOrDefault(30f)
            } else 30f
            effectiveFps = if (durationUs > 0L) {
                (frames * 1_000_000.0 / durationUs.toDouble()).toFloat().coerceIn(1f, 120f)
            } else {
                metaFps.takeIf { it in 1f..120f } ?: 30f
            }

            val mime = format.getString(MediaFormat.KEY_MIME) ?: "video/avc"
            mc = MediaCodec.createDecoderByType(mime)
            mc.configure(format, null, null, 0)
            mc.start()
            extractor = ex
            codec = mc
            prepared = true
            inputDone = false
            true
        } catch (t: Throwable) {
            Log.w(tag, "video clip decoder unavailable", t)
            runCatching { mc?.release() }
            runCatching { ex?.release() }
            false
        }
    }

    /** Decodes forward until one real frame is produced. Converts it only when [convert] is true. */
    private fun decodeOne(convert: Boolean): Boolean {
        val c = codec ?: return false
        val e = extractor ?: return false
        var idle = 0
        while (idle < 160) {
            if (!inputDone) {
                val inIdx = c.dequeueInputBuffer(2_000L)
                if (inIdx >= 0) {
                    val buf = c.getInputBuffer(inIdx)
                    if (buf == null) {
                        Log.w(tag, "video clip input buffer unavailable")
                        return false
                    }
                    val size = e.readSampleData(buf, 0)
                    if (size < 0) {
                        c.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inputDone = true
                    } else {
                        c.queueInputBuffer(inIdx, 0, size, e.sampleTime, 0)
                        e.advance()
                    }
                }
            }
            val outIdx = c.dequeueOutputBuffer(info, 4_000L)
            when {
                outIdx >= 0 -> {
                    val config = (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                    val isFrame = info.size > 0 && !config
                    if (isFrame) {
                        val ok = if (convert) convertOutput(c, outIdx) else true
                        c.releaseOutputBuffer(outIdx, false)
                        return ok
                    }
                    c.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        if (!rewindLoop()) return false
                    }
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> Unit
                else -> idle++
            }
        }
        Log.w(tag, "video clip decoder stalled")
        return false
    }

    private fun rewindLoop(): Boolean {
        val e = extractor ?: return false
        val c = codec ?: return false
        return runCatching {
            e.seekTo(0L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            c.flush()
            inputDone = false
            true
        }.getOrElse { t ->
            Log.w(tag, "video clip rewind failed", t)
            false
        }
    }

    private fun convertOutput(c: MediaCodec, outIdx: Int): Boolean {
        val image: Image = c.getOutputImage(outIdx) ?: return false
        return try {
            convertImage(image)
        } catch (t: Throwable) {
            Log.w(tag, "video clip frame conversion failed", t)
            false
        }
    }

    private fun convertImage(image: Image): Boolean {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer
        val yRow = yPlane.rowStride
        val uRow = uPlane.rowStride
        val vRow = vPlane.rowStride
        val yPix = yPlane.pixelStride
        val uPix = uPlane.pixelStride
        val vPix = vPlane.pixelStride
        val crop = image.cropRect

        if (rotation == 0 && image.width == 2 * outW && image.height == 2 * outH &&
            crop.left == 0 && crop.top == 0 && crop.width() == 2 * outW && crop.height() == 2 * outH
        ) {
            // 1052x600 -> 526x300: 2x2 luma box filter + one chroma sample per output pixel.
            var p = 0
            for (y in 0 until outH) {
                val sy = y * 2
                val y0 = sy * yRow
                val y1 = y0 + yRow
                val uBase = y * uRow
                val vBase = y * vRow
                for (x in 0 until outW) {
                    val sx = x * 2
                    val l00 = u8(yBuf, y0 + sx * yPix)
                    val l01 = u8(yBuf, y0 + (sx + 1) * yPix)
                    val l10 = u8(yBuf, y1 + sx * yPix)
                    val l11 = u8(yBuf, y1 + (sx + 1) * yPix)
                    val luma = (l00 + l01 + l10 + l11 + 2) shr 2
                    val u = u8(uBuf, uBase + x * uPix)
                    val v = u8(vBuf, vBase + x * vPix)
                    pixels[p++] = yuvToArgb(luma, u, v)
                }
            }
            outBitmap!!.setPixels(pixels, 0, outW, 0, 0, outW, outH)
            return true
        }

        convertGeneric(image, yBuf, uBuf, vBuf, yRow, uRow, vRow, yPix, uPix, vPix)
        outBitmap!!.setPixels(pixels, 0, outW, 0, 0, outW, outH)
        return true
    }

    /**
     * Arbitrary size / rotation path: maps each output pixel back into the source (cover crop)
     * and averages four filtered luma taps around the pixel footprint plus one chroma sample.
     * Handles portrait phone videos with a rotation matrix and non-1052x600 clips without
     * distorting the round visor framing.
     */
    /**
     * Arbitrary size / rotation path: maps each output pixel back into the source (cover crop)
     * and averages four point samples across the pixel footprint for luma, with one chroma sample.
     * Integer plane reads and no per-pixel allocations keep imported 1080p videos cheap at 6 fps.
     */
    private fun convertGeneric(
        image: Image,
        yBuf: ByteBuffer,
        uBuf: ByteBuffer,
        vBuf: ByteBuffer,
        yRow: Int,
        uRow: Int,
        vRow: Int,
        yPix: Int,
        uPix: Int,
        vPix: Int
    ) {
        val crop = image.cropRect
        val cw = crop.width().coerceAtLeast(1)
        val ch = crop.height().coerceAtLeast(1)
        val cr = crop.left
        val ct = crop.top
        val swap = rotation == 90 || rotation == 270
        val dispW = if (swap) ch else cw
        val dispH = if (swap) cw else ch
        val scale = maxOf(outW.toFloat() / dispW, outH.toFloat() / dispH)
        val cropDispW = outW / scale
        val cropDispH = outH / scale
        val originX = (dispW - cropDispW) * 0.5f
        val originY = (dispH - cropDispH) * 0.5f
        val stepX = cropDispW / outW
        val stepY = cropDispH / outH
        val invDispW = 1f / dispW
        val invDispH = 1f / dispH
        val cwF = cw.toFloat()
        val chF = ch.toFloat()
        val crF = cr.toFloat()
        val ctF = ct.toFloat()
        val yMaxX = image.width - 1
        val yMaxY = image.height - 1
        val uvMaxX = ((image.width - 1) / 2).coerceAtLeast(0)
        val uvMaxY = ((image.height - 1) / 2).coerceAtLeast(0)
        val tapX = stepX * 0.30f
        val tapY = stepY * 0.30f

        var p = 0
        for (y in 0 until outH) {
            val dy = originY + (y + 0.5f) * stepY
            val vT = ((dy - tapY) * invDispH).coerceIn(0f, 1f)
            val vB = ((dy + tapY) * invDispH).coerceIn(0f, 1f)
            val vC = (dy * invDispH).coerceIn(0f, 1f)
            for (x in 0 until outW) {
                val dx = originX + (x + 0.5f) * stepX
                val uL = ((dx - tapX) * invDispW).coerceIn(0f, 1f)
                val uR = ((dx + tapX) * invDispW).coerceIn(0f, 1f)
                val uC = (dx * invDispW).coerceIn(0f, 1f)

                // Four luma taps: x-ish source axis from {uL, uR} or {vT, vB} by rotation; same
                // for source y. Mapping formulas mirror a clockwise display rotation.
                val sxA: Float
                val sxB: Float
                val syA: Float
                val syB: Float
                when (rotation) {
                    90 -> {
                        sxA = crF + vT * cwF
                        sxB = crF + vB * cwF
                        syA = ctF + (1f - uR) * chF
                        syB = ctF + (1f - uL) * chF
                    }
                    180 -> {
                        sxA = crF + (1f - uR) * cwF
                        sxB = crF + (1f - uL) * cwF
                        syA = ctF + (1f - vB) * chF
                        syB = ctF + (1f - vT) * chF
                    }
                    270 -> {
                        sxA = crF + (1f - vB) * cwF
                        sxB = crF + (1f - vT) * cwF
                        syA = ctF + uL * chF
                        syB = ctF + uR * chF
                    }
                    else -> {
                        sxA = crF + uL * cwF
                        sxB = crF + uR * cwF
                        syA = ctF + vT * chF
                        syB = ctF + vB * chF
                    }
                }
                val ix0 = floor(sxA).toInt().coerceIn(0, yMaxX)
                val ix1 = floor(sxB).toInt().coerceIn(0, yMaxX)
                val iy0 = floor(syA).toInt().coerceIn(0, yMaxY)
                val iy1 = floor(syB).toInt().coerceIn(0, yMaxY)
                val row0 = iy0 * yRow
                val row1 = iy1 * yRow
                val luma = (
                    u8(yBuf, row0 + ix0 * yPix) + u8(yBuf, row0 + ix1 * yPix) +
                        u8(yBuf, row1 + ix0 * yPix) + u8(yBuf, row1 + ix1 * yPix) + 2
                    ) shr 2

                // One chroma sample at the centre, mapped through the same rotation.
                val cx: Float
                val cy: Float
                when (rotation) {
                    90 -> {
                        cx = crF + vC * cwF
                        cy = ctF + (1f - uC) * chF
                    }
                    180 -> {
                        cx = crF + (1f - uC) * cwF
                        cy = ctF + (1f - vC) * chF
                    }
                    270 -> {
                        cx = crF + (1f - vC) * cwF
                        cy = ctF + uC * chF
                    }
                    else -> {
                        cx = crF + uC * cwF
                        cy = ctF + vC * chF
                    }
                }
                val ux = floor(cx * 0.5f).toInt().coerceIn(0, uvMaxX)
                val uy = floor(cy * 0.5f).toInt().coerceIn(0, uvMaxY)
                val u = u8(uBuf, uy * uRow + ux * uPix)
                val v = u8(vBuf, uy * vRow + ux * vPix)
                pixels[p++] = yuvToArgb(luma, u, v)
            }
        }
    }

    private fun u8(buf: ByteBuffer, index: Int): Int =
        if (index in 0 until buf.limit()) java.lang.Byte.toUnsignedInt(buf.get(index)) else 0

    private fun yuvToArgb(y: Int, u: Int, v: Int): Int {
        // BT.709 limited range (the film pack and phone MP4 exports are yuv420p bt709).
        val yf = (y - 16) * 1.164f
        val uf = u - 128
        val vf = v - 128
        val r = (yf + 1.7927f * vf + 0.5f).toInt().coerceIn(0, 255)
        val g = (yf - 0.2132f * uf - 0.5329f * vf + 0.5f).toInt().coerceIn(0, 255)
        val b = (yf + 2.1124f * uf + 0.5f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun normalizeRotation(deg: Int): Int = ((deg % 360) + 360) % 360

    /** Idempotent; releases the codec, extractor and reusable bitmap. */
    @Synchronized
    fun release() {
        prepared = false
        val c = codec
        val e = extractor
        codec = null
        extractor = null
        runCatching { c?.stop() }
        runCatching { c?.release() }
        runCatching { e?.release() }
        val bmp = outBitmap
        outBitmap = null
        runCatching { bmp?.recycle() }
    }
}
