package com.tailgunner450.app

import java.security.SecureRandom
import java.util.concurrent.atomic.AtomicLong

/**
 * H.264 Annex-B (MediaCodec output) -> RTP packets accepted by the Tripper Dash.
 *
 *  - SPS/PPS are cached and placed before every IDR.
 *  - An SPS with profile 0x42 and level 0x29 is normalised to 42 00 29, the exact
 *    signature the dash waits for before leaving its loading screen.
 *  - SEI (6) and AUD (9) are dropped.
 *  - NAL units larger than one RTP payload use FU-A; marker bit is set on the
 *    last packet of an access unit. Payload type 96, 90 kHz timestamp.
 */
class VideoRtp {
    /** One access unit, already packetised, ready for the sender thread. */
    class Frame(val packets: List<ByteArray>, val keyframe: Boolean) {}
    private val random = SecureRandom()
    private var seq = random.nextInt(0x10000)
    private val ssrc = random.nextInt()
    private val tsBase = random.nextInt().toLong() and 0xFFFFFFFFL
    private var sps: ByteArray? = null
    private var pps: ByteArray? = null

    @Volatile private var waitKey = true

    val frames = AtomicLong()
    val keyframes = AtomicLong()
    val packets = AtomicLong()
    val bytes = AtomicLong()

    fun waitForKeyframe() {
        waitKey = true
    }

    /**
     * Turn one access unit into RTP packets without sending them. Used by [RtpSender] so encoding
     * never waits on the network. Counters count frames/packets prepared for transmission.
     */
    fun packetize(annexB: ByteArray, wallClockMs: Long): Frame? {
        val out = ArrayList<ByteArray>(4)
        var idr = false
        for (nal in split(annexB)) {
            if (nal.isEmpty()) continue
            when (val type = nal[0].toInt() and 0x1F) {
                7 -> sps = normaliseSps(nal)
                8 -> pps = nal
                5 -> {
                    // Config goes out as its own NAL units so each one is packetised normally.
                    sps?.let { out.add(it) }
                    pps?.let { out.add(it) }
                    out.add(nal)
                    keyframes.incrementAndGet()
                    idr = true
                }
                6, 9 -> Unit
                in 1..4, in 10..12 -> out.add(nal)
                else -> Unit
            }
        }
        if (out.isEmpty()) return null
        if (waitKey) {
            if (!idr) return null
            waitKey = false
        }
        val ts = (tsBase + wallClockMs * 90L) and 0xFFFFFFFFL
        val packets = ArrayList<ByteArray>(8)
        for (i in out.indices) addPackets(out[i], i == out.lastIndex, ts, packets)
        frames.incrementAndGet()
        return Frame(packets, idr)
    }

    private fun addPackets(nal: ByteArray, endOfFrame: Boolean, ts: Long, out: MutableList<ByteArray>) {
        if (nal.size <= MAX_PAYLOAD) {
            out.add(buildPacket(nal, 0, nal.size, null, endOfFrame, ts))
            return
        }
        val type = nal[0].toInt() and 0x1F
        val indicator = ((nal[0].toInt() and 0xE0) or 28).toByte()
        var off = 1
        var first = true
        while (off < nal.size) {
            val len = minOf(MAX_PAYLOAD - 2, nal.size - off)
            val last = off + len >= nal.size
            val header = (((if (first) 0x80 else 0) or (if (last) 0x40 else 0) or type)).toByte()
            out.add(buildPacket(nal, off, len, byteArrayOf(indicator, header), last && endOfFrame, ts))
            off += len
            first = false
        }
    }

    private fun buildPacket(src: ByteArray, off: Int, len: Int, fuHeader: ByteArray?, marker: Boolean, ts: Long): ByteArray {
        val headerExtra = fuHeader?.size ?: 0
        val p = ByteArray(12 + headerExtra + len)
        p[0] = 0x80.toByte()
        p[1] = ((if (marker) 0x80 else 0) or PT).toByte()
        p[2] = ((seq shr 8) and 0xFF).toByte(); p[3] = (seq and 0xFF).toByte()
        p[4] = ((ts shr 24) and 0xFF).toByte(); p[5] = ((ts shr 16) and 0xFF).toByte()
        p[6] = ((ts shr 8) and 0xFF).toByte(); p[7] = (ts and 0xFF).toByte()
        p[8] = ((ssrc shr 24) and 0xFF).toByte(); p[9] = ((ssrc shr 16) and 0xFF).toByte()
        p[10] = ((ssrc shr 8) and 0xFF).toByte(); p[11] = (ssrc and 0xFF).toByte()
        if (fuHeader != null) {
            p[12] = fuHeader[0]; p[13] = fuHeader[1]
            System.arraycopy(src, off, p, 14, len)
        } else {
            System.arraycopy(src, off, p, 12, len)
        }
        seq = (seq + 1) and 0xFFFF
        packets.incrementAndGet(); bytes.addAndGet(p.size.toLong())
        return p
    }

    companion object {
        private const val MAX_PAYLOAD = 1380
        private const val PT = 96

        fun normaliseSps(s: ByteArray): ByteArray {
            // Phones pick a level that matches the small 526x300 frame (e.g. 0x15 / level 2.1),
            // but the dash waits for the exact 42 00 29 signature before it leaves its loading
            // screen. A decoder that handles level 4.1 handles a level 2.1 stream fine, so the
            // level byte is rewritten while profile/resolution/VUI bytes stay untouched.
            if (s.size >= 4 && (s[0].toInt() and 0x1F) == 7 && s[1] == 0x42.toByte()) {
                val copy = s.copyOf()
                copy[2] = 0
                copy[3] = 0x29
                return copy
            }
            return s
        }

        /** Split on 4- or 3-byte Annex-B start codes. */
        fun split(data: ByteArray): List<ByteArray> {
            val nals = ArrayList<ByteArray>()
            var start = -1
            var i = 0
            while (i < data.size) {
                val sc4 = i + 3 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                    data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()
                val sc3 = !sc4 && i + 2 < data.size && data[i] == 0.toByte() && data[i + 1] == 0.toByte() &&
                    data[i + 2] == 1.toByte()
                if (sc4 || sc3) {
                    if (start >= 0) nals.add(data.copyOfRange(start, i))
                    i += if (sc4) 4 else 3
                    start = i
                } else i++
            }
            if (start in 0 until data.size) nals.add(data.copyOfRange(start, data.size))
            return nals
        }
    }
}
