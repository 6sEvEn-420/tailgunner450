package com.tailgunner450.app

/**
 * Bounded whole-frame queue in front of the RTP socket. Frames are always sent whole in order
 * (never a half frame), and a queued keyframe supersedes any older queued frames because the
 * decoder only needs the newest IDR plus the frames after it.
 *
 * If the sender falls [maxFrames] behind:
 *  - an old predictive frame at the head is dropped (keeps latency bounded; the next IDR repairs it);
 *  - if the head is a keyframe, that keyframe is important, so it is kept and new predictive
 *    frames are refused until the sender has taken it (the next IDR will supersede it if needed).
 */
class RtpFrameQueue(private val maxFrames: Int) {
    private val frames = ArrayDeque<VideoRtp.Frame>()

    val size: Int get() = frames.size

    /** Returns true when [frame] was queued (a keyframe always is, replacing older queued frames). */
    fun offer(frame: VideoRtp.Frame): Boolean {
        if (frame.keyframe) {
            frames.clear()
            frames.addLast(frame)
            return true
        }
        if (frames.size >= maxFrames) {
            // Never discard a queued keyframe to make room for a predictive frame.
            if (frames.first().keyframe) return false
            frames.removeFirst()
        }
        frames.addLast(frame)
        return true
    }

    fun poll(): VideoRtp.Frame? = frames.removeFirstOrNull()

    fun clear() = frames.clear()
}
