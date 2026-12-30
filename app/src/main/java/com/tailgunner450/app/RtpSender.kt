package com.tailgunner450.app

import android.util.Log

/**
 * Sends packetised video on its own thread so the MediaCodec output callback is never parked by
 * the shared 2 ms pacer or by a slow Wi-Fi socket. The encoder hands over a complete access unit
 * and returns immediately; a bounded whole-frame queue absorbs short stalls and drops oldest
 * predictive frames instead of growing latency (see [RtpFrameQueue]).
 *
 * Keyframe quiet-window callbacks are fired here, when the keyframe actually starts and finishes
 * going out, rather than when it was encoded.
 */
class RtpSender(
    private val rtp: VideoRtp,
    private val sendPacket: (ByteArray) -> Unit,
    private val onKeyframeStart: () -> Unit = {},
    private val onKeyframeEnd: () -> Unit = {},
    maxQueuedFrames: Int = 8
) {
    private val lock = Object()
    private val queue = RtpFrameQueue(maxQueuedFrames)

    @Volatile private var running = true
    private val thread = Thread({ loop() }, "rtp-sender").apply {
        isDaemon = true
        start()
    }

    /** Called from the encoder callback thread. Never blocks on the network. */
    fun offer(annexB: ByteArray, wallClockMs: Long) {
        if (!running) return
        val frame = rtp.packetize(annexB, wallClockMs) ?: return
        synchronized(lock) {
            if (!running) return
            queue.offer(frame)
            lock.notifyAll()
        }
    }

    /** Drop queued frames (e.g. while waiting for a fresh keyframe after reconnect/resume). */
    fun clear() {
        synchronized(lock) { queue.clear() }
    }

    fun stop() {
        synchronized(lock) {
            if (!running) return
            running = false
            queue.clear()
            lock.notifyAll()
        }
        thread.interrupt()
        if (thread !== Thread.currentThread()) runCatching { thread.join(500) }
    }

    private fun loop() {
        while (true) {
            val frame = synchronized(lock) {
                while (running && queue.size == 0) {
                    try {
                        lock.wait()
                    } catch (e: InterruptedException) {
                        Thread.currentThread().interrupt()
                        return
                    }
                }
                if (!running) return
                queue.poll()
            } ?: continue

            var keyframeStarted = false
            try {
                if (frame.keyframe) {
                    onKeyframeStart()
                    keyframeStarted = true
                }
                // Always finish the frame that is already on the wire. Breaking on stop() would leave
                // the dash with a partial access unit (and a missing marker bit); the remaining
                // packets of one frame are bounded and become quick no-ops once the link is closed.
                for (p in frame.packets) {
                    sendPacket(p)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "send: ${t.message}")
            } finally {
                if (keyframeStarted) runCatching { onKeyframeEnd() }
            }
        }
    }

    companion object {
        private const val TAG = "RtpSender"
    }
}
