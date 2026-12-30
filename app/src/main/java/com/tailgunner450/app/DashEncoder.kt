package com.tailgunner450.app

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer

/**
 * H.264 encoder fed by a Surface. The renderer draws into [surface]; output access units
 * (Annex-B) are handed to [onFrame] on the encoder's own thread.
 *
 * Shape the Tripper Dash accepts: Baseline profile, level 4.1, CBR, a keyframe every second,
 * 526x300. Every configuration buffer (SPS/PPS) is forwarded so VideoRtp can normalise and
 * re-send it in front of every IDR.
 */
class DashEncoder(
    private val width: Int = DashMessages.FRAME_WIDTH,
    private val height: Int = DashMessages.FRAME_HEIGHT,
    private val onFrame: (ByteArray, Long) -> Unit,
    private val onError: (String) -> Unit = {}
) {
    @Volatile private var codec: MediaCodec? = null
    private var thread: HandlerThread? = null

    @Volatile var surface: Surface? = null
        private set

    @Volatile private var released = false
    /** Guards codec/thread hand-over between start(), release() and the monitor thread's setters. */
    private val lock = Any()

    fun start(frameRateHint: Int = 10, bitrate: Int = 260_000) {
        val t = HandlerThread("dash-encoder").also { it.start() }
        thread = t
        var mc: MediaCodec? = null
        var inputSurface: Surface? = null
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_BITRATE_MODE, MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR)
                setInteger(MediaFormat.KEY_FRAME_RATE, frameRateHint.coerceIn(1, 30))
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline)
                setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel41)
                setInteger(MediaFormat.KEY_PRIORITY, 0)
                setInteger(MediaFormat.KEY_LATENCY, 1)
            }
            mc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            mc.setCallback(callback(), Handler(t.looper))
            try {
                mc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            } catch (e: Exception) {
                // A few vendor encoders reject CBR / latency / explicit profile hints: retry with the basics.
                Log.w(TAG, "encoder rejected full format (${e.message}); retrying with basics")
                runCatching { mc.release() }
                mc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
                mc.setCallback(callback(), Handler(t.looper))
                for (k in listOf(
                    MediaFormat.KEY_BITRATE_MODE, MediaFormat.KEY_LATENCY, MediaFormat.KEY_PRIORITY,
                    MediaFormat.KEY_PROFILE, MediaFormat.KEY_LEVEL
                )) format.removeKey(k)
                mc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            inputSurface = mc.createInputSurface()
            mc.start()
            synchronized(lock) {
                codec = mc
                surface = inputSurface
            }
        } catch (t2: Throwable) {
            // Release everything created so far: a failed start must not leak a codec, its input
            // surface or the callback thread/looper.
            runCatching { inputSurface?.release() }
            runCatching { mc?.release() }
            synchronized(lock) {
                codec = null
                surface = null
                thread = null
            }
            runCatching { t.quitSafely() }
            throw t2
        }
    }

    /** Change target bitrate while running (thermal ladder / adaptive quality). */
    fun setBitrate(bitrate: Int) {
        setParameter(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE, bitrate.coerceIn(80_000, 800_000))
    }

    /** Ask for an IDR right now: used when the dash starts or resumes showing our stream. */
    fun requestKeyframe() {
        setParameter(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME, 0)
    }

    private fun setParameter(key: String, value: Int) {
        val c = synchronized(lock) { if (released) null else codec } ?: return
        runCatching {
            val b = Bundle()
            b.putInt(key, value)
            c.setParameters(b)
        }
    }

    /** Idempotent: safe to call twice or after a failed start(), from any thread. */
    fun release() {
        val c: MediaCodec?
        val t: HandlerThread?
        synchronized(lock) {
            if (released) return
            released = true
            c = codec
            codec = null
            surface = null
            t = thread
            thread = null
        }
        if (c != null) {
            runCatching { c.stop() }
            runCatching { c.release() }
        }
        runCatching { t?.quitSafely() }
    }

    private fun callback(): MediaCodec.Callback = object : MediaCodec.Callback() {
        override fun onInputBufferAvailable(codec: MediaCodec, index: Int) = Unit

        override fun onOutputBufferAvailable(codec: MediaCodec, index: Int, info: MediaCodec.BufferInfo) {
            try {
                if (!released && info.size > 0) {
                    val buf: ByteBuffer? = codec.getOutputBuffer(index)
                    if (buf != null) {
                        val data = ByteArray(info.size)
                        buf.position(info.offset)
                        buf.get(data, 0, info.size)
                        onFrame(data, SystemClock.elapsedRealtime())
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "encoder output: ${e.message}")
            } finally {
                runCatching { codec.releaseOutputBuffer(index, false) }
            }
        }

        override fun onOutputFormatChanged(codec: MediaCodec, format: MediaFormat) {
            Log.i(TAG, "encoder format: $format")
        }

        override fun onError(codec: MediaCodec, e: MediaCodec.CodecException) {
            Log.e(TAG, "encoder error", e)
            if (!released) onError(e.message ?: "Encoder error")
        }
    }

    companion object {
        private const val TAG = "DashEncoder"
    }
}
