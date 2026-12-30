package com.tailgunner450.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class VideoRtpTest {

    private val sc = byteArrayOf(0, 0, 0, 1)
    private val sps = byteArrayOf(0x67, 0x42, 0xC0.toByte(), 0x29, 0x1F, 0x2C)
    private val pps = byteArrayOf(0x68, 0xCE.toByte(), 0x3C, 0x80.toByte())
    private val idr = ByteArray(5000) { i -> if (i == 0) 0x65 else if (i == 1) 0x88.toByte() else (i * 31).toByte() }
    private val idr2 = ByteArray(2400) { i -> if (i == 0) 0x65 else (i * 17).toByte() }
    private val pFrame = byteArrayOf(0x41, 0x9A.toByte(), 0x01, 0x02, 0x03)
    private val pFrame2 = byteArrayOf(0x41, 0x9A.toByte(), 0x04, 0x05)

    private fun annexB(vararg nals: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (n in nals) {
            out.write(sc)
            out.write(n)
        }
        return out.toByteArray()
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        var n = 0
        for (p in parts) n += p.size
        val out = ByteArray(n)
        var k = 0
        for (p in parts) { System.arraycopy(p, 0, out, k, p.size); k += p.size }
        return out
    }

    /** Packetises one access unit and appends its RTP packets to [out]. */
    private fun VideoRtp.feed(out: MutableList<ByteArray>, annexB: ByteArray, at: Long) {
        packetize(annexB, at)?.let { out.addAll(it.packets) }
    }

    private fun seq(p: ByteArray): Int = ((p[2].toInt() and 0xFF) shl 8) or (p[3].toInt() and 0xFF)
    private fun ts(p: ByteArray): Long =
        ((p[4].toLong() and 0xFF) shl 24) or ((p[5].toLong() and 0xFF) shl 16) or
            ((p[6].toLong() and 0xFF) shl 8) or (p[7].toLong() and 0xFF)
    private fun marker(p: ByteArray): Boolean = (p[1].toInt() and 0x80) != 0
    private fun payload(p: ByteArray, offset: Int = 12): ByteArray = p.copyOfRange(offset, p.size)

    @Test
    fun normaliseSpsForces42_00_29ForAnyBaselineLevel() {
        val out = VideoRtp.normaliseSps(sps)
        assertArrayEquals(byteArrayOf(0x67, 0x42, 0x00, 0x29, 0x1F, 0x2C), out)
        // input is left untouched
        assertEquals(0xC0, sps[2].toInt() and 0xFF)

        // Real phones encode 526x300 at a low level (e.g. 0x15 = level 2.1); the dash still
        // wants 42 00 29, so any baseline level is rewritten.
        val phoneLevel = byteArrayOf(0x67, 0x42, 0x80.toByte(), 0x15, 0x1F)
        assertArrayEquals(byteArrayOf(0x67, 0x42, 0x00, 0x29, 0x1F), VideoRtp.normaliseSps(phoneLevel))
        assertEquals(0x80, phoneLevel[2].toInt() and 0xFF)
        assertEquals(0x15, phoneLevel[3].toInt() and 0xFF)

        val wrongLevel = byteArrayOf(0x67, 0x42, 0xC0.toByte(), 0x28, 0x1F)
        assertArrayEquals(byteArrayOf(0x67, 0x42, 0x00, 0x29, 0x1F), VideoRtp.normaliseSps(wrongLevel))

        val wrongProfile = byteArrayOf(0x67, 0x4D, 0xC0.toByte(), 0x29, 0x1F)
        assertArrayEquals(wrongProfile, VideoRtp.normaliseSps(wrongProfile))
        assertEquals(0xC0, VideoRtp.normaliseSps(wrongProfile)[2].toInt() and 0xFF)

        val tiny = byteArrayOf(0x67, 0x42)
        assertArrayEquals(tiny, VideoRtp.normaliseSps(tiny))
    }

    @Test
    fun splitHandlesThreeAndFourByteStartCodes() {
        val data = concat(
            sc, byteArrayOf(0x67, 1, 2),
            byteArrayOf(0, 0, 1), byteArrayOf(0x68, 3),
            sc, byteArrayOf(0x65, 4, 5, 6)
        )
        val nals = VideoRtp.split(data)
        assertEquals(3, nals.size)
        assertArrayEquals(byteArrayOf(0x67, 1, 2), nals[0])
        assertArrayEquals(byteArrayOf(0x68, 3), nals[1])
        assertArrayEquals(byteArrayOf(0x65, 4, 5, 6), nals[2])
    }

    @Test
    fun splitIgnoresDataWithoutStartCodes() {
        assertTrue(VideoRtp.split(byteArrayOf(1, 2, 3, 4)).isEmpty())
        assertTrue(VideoRtp.split(ByteArray(0)).isEmpty())
    }

    @Test
    fun idrIsPrefixedWithNormalisedSpsAndPpsAndFragmentedAsFuA() {
        val packets = ArrayList<ByteArray>()
        val rtp = VideoRtp()
        rtp.feed(packets,annexB(sps, pps, idr), 1000L)

        // SPS + PPS + ceil(4999 / 1378) = 4 fragments
        assertEquals(6, packets.size)
        assertEquals(1L, rtp.frames.get())
        assertEquals(1L, rtp.keyframes.get())
        assertEquals(6L, rtp.packets.get())
        var totalBytes = 0L
        for (p in packets) totalBytes += p.size
        assertEquals(totalBytes, rtp.bytes.get())

        // RTP header basics
        for (p in packets) {
            assertEquals(0x80, p[0].toInt() and 0xFF)
            assertEquals(96, p[1].toInt() and 0x7F)
            assertEquals(ts(packets[0]), ts(p))
        }
        // SPS normalised to 42 00 29
        val spsPayload = payload(packets[0])
        assertEquals(0x67, spsPayload[0].toInt() and 0xFF)
        assertEquals(0x42, spsPayload[1].toInt() and 0xFF)
        assertEquals(0x00, spsPayload[2].toInt() and 0xFF)
        assertEquals(0x29, spsPayload[3].toInt() and 0xFF)
        assertArrayEquals(pps, payload(packets[1]))

        // Marker only on the last packet of the access unit
        for (i in 0 until packets.size - 1) assertTrue(!marker(packets[i]))
        assertTrue(marker(packets.last()))

        // Sequence numbers are consecutive modulo 65536
        for (i in 0 until packets.size - 1) {
            assertEquals((seq(packets[i]) + 1) and 0xFFFF, seq(packets[i + 1]))
        }

        // FU-A reassembly
        val fragments = packets.drop(2)
        assertEquals(4, fragments.size)
        for (f in fragments) {
            assertEquals(0x7C, f[12].toInt() and 0xFF) // (0x65 & 0xE0) | 28
            assertTrue(f.size - 14 <= 1378)
            assertTrue(f.size <= 1392)
        }
        assertEquals(0x85, fragments.first()[13].toInt() and 0xFF)
        assertEquals(0x45, fragments.last()[13].toInt() and 0xFF)
        for (f in fragments.subList(1, fragments.size - 1)) {
            assertEquals(0x05, f[13].toInt() and 0xFF)
        }
        val rebuilt = ByteArrayOutputStream()
        rebuilt.write(idr[0].toInt())
        for (f in fragments) rebuilt.write(f, 14, f.size - 14)
        assertArrayEquals(idr, rebuilt.toByteArray())
    }

    @Test
    fun smallNalIsSentAsSinglePacketWithMarker() {
        val packets = ArrayList<ByteArray>()
        val rtp = VideoRtp()
        rtp.feed(packets,annexB(sps, pps, idr), 1000L)
        val firstTs = ts(packets[0])
        packets.clear()
        rtp.feed(packets,annexB(pFrame), 1040L)
        assertEquals(1, packets.size)
        assertTrue(marker(packets[0]))
        assertArrayEquals(pFrame, payload(packets[0]))
        assertEquals(2L, rtp.frames.get())
        // 40 ms later -> 3600 ticks at 90 kHz
        assertEquals(3600L, (ts(packets[0]) - firstTs) and 0xFFFFFFFFL)
    }

    @Test
    fun waitForKeyframeDropsPredictiveFramesUntilNextIdr() {
        val packets = ArrayList<ByteArray>()
        val rtp = VideoRtp()
        rtp.feed(packets,annexB(sps, pps, idr), 1000L)
        rtp.feed(packets,annexB(pFrame), 1040L)
        assertEquals(2L, rtp.frames.get())
        val sentBeforeWait = packets.size

        rtp.waitForKeyframe()
        rtp.feed(packets,annexB(pFrame2), 1080L)
        rtp.feed(packets,annexB(pFrame), 1120L)
        assertEquals("predictive frames must be dropped while waiting for a keyframe", sentBeforeWait, packets.size)
        assertEquals(2L, rtp.frames.get())

        // Next IDR arrives without inline SPS/PPS: the cached, normalised config is re-sent in front of it.
        rtp.feed(packets,annexB(idr2), 1160L)
        assertEquals(3L, rtp.frames.get())
        assertEquals(2L, rtp.keyframes.get())
        assertTrue(packets.size > sentBeforeWait)
        val firstNew = packets[sentBeforeWait]
        assertEquals(0x67, firstNew[12].toInt() and 0xFF)
        assertEquals(0x42, firstNew[13].toInt() and 0xFF)
        assertEquals(0x00, firstNew[14].toInt() and 0xFF)
        assertEquals(0x29, firstNew[15].toInt() and 0xFF)
        assertEquals(0x68, packets[sentBeforeWait + 1][12].toInt() and 0xFF)
        // marker set on the final fragment of the resumed keyframe
        assertTrue(marker(packets.last()))
    }

    @Test
    fun seiAndAudAreDroppedAndConfigOnlyBuffersSendNothing() {
        val packets = ArrayList<ByteArray>()
        val rtp = VideoRtp()
        val sei = byteArrayOf(0x06, 0x05, 0x01, 0xAA.toByte())
        val aud = byteArrayOf(0x09, 0xF0.toByte())

        // Config-only buffer: cached, nothing sent.
        rtp.feed(packets,annexB(sps, pps), 0L)
        assertTrue(packets.isEmpty())
        assertEquals(0L, rtp.frames.get())

        // Predictive frame before the first keyframe: dropped.
        rtp.feed(packets,annexB(pFrame), 20L)
        assertTrue(packets.isEmpty())

        // SEI + AUD + IDR: only SPS, PPS and IDR fragments go out.
        rtp.feed(packets,annexB(sei, aud, idr), 40L)
        assertEquals(6, packets.size)
        for (p in packets) {
            val nalType = p[12].toInt() and 0x1F
            assertTrue("unexpected NAL type $nalType", nalType == 7 || nalType == 8 || nalType == 28)
        }
        assertEquals(1L, rtp.frames.get())
    }

    @Test
    fun timestampsAdvanceAtNinetyKilohertz() {
        val packets = ArrayList<ByteArray>()
        val rtp = VideoRtp()
        rtp.feed(packets,annexB(sps, pps, idr), 10_000L)
        val t0 = ts(packets[0])
        packets.clear()
        rtp.feed(packets,annexB(pFrame), 10_040L)
        val t1 = ts(packets[0])
        assertEquals(3600L, (t1 - t0) and 0xFFFFFFFFL)
    }
}
