package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Whole-frame queue policy + the sender thread in front of the RTP socket. */
class RtpSenderTest {

    private val sc = byteArrayOf(0, 0, 0, 1)
    private val sps = byteArrayOf(0x67, 0x42, 0xC0.toByte(), 0x29, 0x1F, 0x2C)
    private val pps = byteArrayOf(0x68, 0xCE.toByte(), 0x3C, 0x80.toByte())
    private val idr = ByteArray(5000) { i -> if (i == 0) 0x65 else if (i == 1) 0x88.toByte() else (i * 31).toByte() }

    private fun annexB(vararg nals: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        for (n in nals) {
            out.write(sc)
            out.write(n)
        }
        return out.toByteArray()
    }

    private fun keyframeAu() = annexB(sps, pps, idr)

    /** A predictive access unit whose single RTP payload carries [tag] in its second byte. */
    private fun pFrameAu(tag: Int) = annexB(byteArrayOf(0x41, tag.toByte(), 0x01, 0x02, 0x03))

    private fun frame(key: Boolean, vararg packets: Byte): VideoRtp.Frame =
        VideoRtp.Frame(packets.map { byteArrayOf(it) }, key)

    private fun marker(p: ByteArray): Boolean = (p[1].toInt() and 0x80) != 0

    // ------------------------------------------------------------------ queue

    @Test
    fun queueDropsOldestPredictiveFramesWhenFull() {
        val q = RtpFrameQueue(maxFrames = 3)
        assertTrue(q.offer(frame(false, 1)))
        assertTrue(q.offer(frame(false, 2)))
        assertTrue(q.offer(frame(false, 3)))
        assertEquals(3, q.size)
        assertTrue(q.offer(frame(false, 4)))
        assertEquals(3, q.size)
        assertEquals(2, q.poll()!!.packets[0][0].toInt())
        assertEquals(3, q.poll()!!.packets[0][0].toInt())
        assertEquals(4, q.poll()!!.packets[0][0].toInt())
        assertNull(q.poll())
    }

    @Test
    fun queueKeyframeSupersedesQueuedFrames() {
        val q = RtpFrameQueue(maxFrames = 8)
        q.offer(frame(false, 1))
        q.offer(frame(false, 2))
        assertTrue(q.offer(frame(true, 9)))
        assertEquals(1, q.size)
        assertTrue(q.poll()!!.keyframe)
        assertNull(q.poll())
    }

    @Test
    fun queueNeverDiscardsAQueuedKeyframeForAPredictiveFrame() {
        val q = RtpFrameQueue(maxFrames = 1)
        assertTrue(q.offer(frame(true, 9)))
        assertFalse("predictive frame must be refused while the keyframe is still queued", q.offer(frame(false, 1)))
        assertEquals(1, q.size)
        assertTrue(q.poll()!!.keyframe)
        // Once the keyframe has been taken, predictive frames flow again.
        assertTrue(q.offer(frame(false, 2)))
        assertEquals(2, q.poll()!!.packets[0][0].toInt())
    }

    @Test
    fun queueClearDropsEverything() {
        val q = RtpFrameQueue(maxFrames = 4)
        q.offer(frame(false, 1))
        q.offer(frame(false, 2))
        q.clear()
        assertEquals(0, q.size)
        assertNull(q.poll())
    }

    // ------------------------------------------------------------------ sender thread

    private fun awaitTrue(timeoutMs: Long = 3000, cond: () -> Boolean): Boolean {
        val end = System.nanoTime() + timeoutMs * 1_000_000
        while (System.nanoTime() < end) {
            if (cond()) return true
            Thread.sleep(5)
        }
        return cond()
    }

    @Test
    fun sendsWholeFramesInOrderAndBracketsKeyframe() {
        val rtp = VideoRtp()
        val events = Collections.synchronizedList(ArrayList<String>())
        val packets = Collections.synchronizedList(ArrayList<ByteArray>())
        val sender = RtpSender(
            rtp = rtp,
            sendPacket = { p ->
                events.add("pkt")
                packets.add(p)
            },
            onKeyframeStart = { events.add("kf-start") },
            onKeyframeEnd = { events.add("kf-end") }
        )
        try {
            sender.offer(keyframeAu(), 1000L)
            sender.offer(pFrameAu(0x11), 1040L)
            sender.offer(pFrameAu(0x12), 1080L)
            // SPS + PPS + ceil(4999/1378) = 6 packets for the keyframe, 1 for each P frame.
            assertTrue("expected 8 packets, got ${packets.size}", awaitTrue { packets.size >= 8 })
            assertEquals(8, packets.size)

            // kf-start first, then the 6 keyframe packets, then kf-end, then the two P packets.
            assertEquals("kf-start", events[0])
            assertEquals("kf-end", events[7])
            for (i in 1..6) assertEquals("pkt", events[i])
            assertEquals("pkt", events[8])
            assertEquals("pkt", events[9])

            // Marker bit only on the last packet of each access unit: indices 5, 6 and 7.
            for (i in packets.indices) assertEquals(i == 5 || i == 6 || i == 7, marker(packets[i]))
            assertEquals(0x11, packets[6][13].toInt() and 0xFF)
            assertEquals(0x12, packets[7][13].toInt() and 0xFF)
            assertEquals(3L, rtp.frames.get())
        } finally {
            sender.stop()
        }
    }

    @Test
    fun keyframeEndFiresOnlyAfterTheLastPacketWasSent() {
        val rtp = VideoRtp()
        val events = Collections.synchronizedList(ArrayList<String>())
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val sender = RtpSender(
            rtp = rtp,
            sendPacket = { p ->
                events.add("pkt")
                // Stall the sender inside the keyframe's first packet.
                entered.countDown()
                release.await(3, TimeUnit.SECONDS)
            },
            onKeyframeStart = { events.add("kf-start") },
            onKeyframeEnd = { events.add("kf-end") }
        )
        try {
            sender.offer(keyframeAu(), 1000L)
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            // The keyframe is still going out: its start fired, its end must not have.
            assertTrue(events.contains("kf-start"))
            assertFalse(events.contains("kf-end"))

            // Offering more frames while the sender is stalled must not block the caller.
            val t0 = System.nanoTime()
            for (i in 0 until 20) sender.offer(pFrameAu(0x20 + i), 1040L + i * 40L)
            val offerMs = (System.nanoTime() - t0) / 1_000_000
            assertTrue("offer() blocked the encoder for ${offerMs}ms", offerMs < 500)

            release.countDown()
            assertTrue(awaitTrue { events.count { it == "pkt" } >= 8 })
            assertTrue(events.contains("kf-end"))
            // kf-end comes after every keyframe packet that was sent before it.
            val endIdx = events.indexOf("kf-end")
            val packetsBeforeEnd = events.subList(0, endIdx).count { it == "pkt" }
            assertEquals(6, packetsBeforeEnd)
        } finally {
            release.countDown()
            sender.stop()
        }
    }

    @Test
    fun stalledSenderKeepsKeyframeAndOnlyNewestPredictiveFrames() {
        val rtp = VideoRtp()
        val frames = Collections.synchronizedList(ArrayList<String>())
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val sender = RtpSender(
            rtp = rtp,
            sendPacket = { p ->
                entered.countDown()
                release.await(3, TimeUnit.SECONDS)
                if (marker(p)) {
                    // Last packet of an access unit: the keyframe ends in an FU-A fragment (type 28),
                    // a predictive frame is one small NAL packet with the tag in its second byte.
                    val tag = if ((p[12].toInt() and 0x1F) == 28) "key" else (p[13].toInt() and 0xFF).toString()
                    frames.add(tag)
                }
            },
            maxQueuedFrames = 4
        )
        try {
            sender.offer(keyframeAu(), 1000L)
            assertTrue(entered.await(3, TimeUnit.SECONDS))
            // 20 predictive frames while the sender is busy: queue holds at most 4, newest kept.
            for (i in 0 until 20) sender.offer(pFrameAu(0x20 + i), 1040L + i * 40L)
            release.countDown()
            assertTrue(awaitTrue { frames.size >= 5 })
            Thread.sleep(60)
            assertEquals(5, frames.size)
            assertEquals("key", frames[0])
            assertEquals(listOf("48", "49", "50", "51"), frames.drop(1))
        } finally {
            release.countDown()
            sender.stop()
        }
    }
}
