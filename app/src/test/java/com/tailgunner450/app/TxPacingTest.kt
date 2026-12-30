package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class TxPacingTest {

    // ------------------------------------------------------------------ TxPacer

    @Test
    fun firstPacketLeavesImmediately() {
        val waits = ArrayList<Long>()
        val pacer = TxPacer(nanoTime = { 1_000L }, parkUntil = { waits.add(it) })
        pacer.awaitSlot()
        assertTrue("the very first packet never waits", waits.isEmpty())
    }

    @Test
    fun packetsArrivingTogetherAreSpacedByTwoMilliseconds() {
        // Fake clock that does not move: every awaitSlot sees the same "now".
        val now = 5_000_000L
        val waits = ArrayList<Long>()
        val pacer = TxPacer(nanoTime = { now }, parkUntil = { waits.add(it) })
        pacer.awaitSlot()
        pacer.awaitSlot()
        pacer.awaitSlot()
        assertEquals(listOf(now + TxPacer.GAP_NS, now + 2 * TxPacer.GAP_NS), waits)
    }

    @Test
    fun aLatePacketLeavesAtOnceAndTheGapIsMeasuredFromIt() {
        var now = 0L
        val waits = ArrayList<Long>()
        val pacer = TxPacer(nanoTime = { now }, parkUntil = { waits.add(it) })
        pacer.awaitSlot()                 // t = 0
        now = 10_000_000L                 // 10 ms later: the gap has long passed
        pacer.awaitSlot()                 // t = 10 ms, no wait
        pacer.awaitSlot()                 // t = 12 ms, waits
        assertEquals(listOf(12_000_000L), waits)
    }

    @Test
    fun concurrentSendersAlwaysGetDistinctSpacedSlots() {
        val threads = 8
        val perThread = 250
        val pacer = TxPacer()
        val pool = Executors.newFixedThreadPool(threads)
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val slots = ConcurrentLinkedQueue<Long>()
        repeat(threads) {
            pool.execute {
                start.await()
                repeat(perThread) { slots.add(pacer.reserve(System.nanoTime())) }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue("senders did not finish in time", done.await(15, TimeUnit.SECONDS))
        pool.shutdownNow()
        val sorted = slots.sorted()
        assertEquals(threads * perThread, sorted.size)
        for (i in 1 until sorted.size) {
            val gap = sorted[i] - sorted[i - 1]
            assertTrue("slots ${sorted[i - 1]} and ${sorted[i]} are $gap ns apart", gap >= TxPacer.GAP_NS)
        }
    }

    // ------------------------------------------------------------------ KeyframeQuiet

    @Test
    fun routineSendWaitsForNothingBeforeAnyKeyframe() {
        val q = KeyframeQuiet()
        assertEquals(0L, q.waitMs(1000L))
    }

    @Test
    fun routineSendWaitsTheQuietGapAfterAKeyframeEnds() {
        val q = KeyframeQuiet()
        q.keyframeStarted(1000L)
        q.keyframeEnded(1012L)
        // The keyframe ended at 1012; quiet until 1012 + 150 = 1162.
        assertEquals(150L, q.waitMs(1012L))
        assertEquals(62L, q.waitMs(1100L))
        assertEquals(1L, q.waitMs(1161L))
        assertEquals(0L, q.waitMs(1162L))
        assertEquals(0L, q.waitMs(5000L))
    }

    @Test
    fun routineSendWaitsWhileAKeyframeIsStillGoingOut() {
        val q = KeyframeQuiet()
        q.keyframeStarted(5000L)
        assertEquals(150L, q.waitMs(5000L))
        assertEquals(150L, q.waitMs(5100L))
    }

    @Test
    fun aKeyframeThatNeverReportsItsEndIsBoundedByTheMaxWait() {
        val q = KeyframeQuiet()
        q.keyframeStarted(5000L)
        // Held for at most MAX_WAIT_MS from the keyframe start, then routine traffic goes ahead.
        assertEquals(150L, q.waitMs(5000L + KeyframeQuiet.MAX_WAIT_MS - 1))
        assertEquals(0L, q.waitMs(5000L + KeyframeQuiet.MAX_WAIT_MS))
        assertEquals(0L, q.waitMs(9000L))
    }

    @Test
    fun aNewKeyframeReplacesThePreviousEndTime() {
        val q = KeyframeQuiet()
        q.keyframeStarted(100L)
        q.keyframeEnded(200L)
        q.keyframeStarted(210L)
        // Inside the new keyframe the old end time no longer counts.
        assertEquals(150L, q.waitMs(300L))
        q.keyframeEnded(260L)
        assertEquals(150L, q.waitMs(260L))
        assertEquals(50L, q.waitMs(360L))
        assertEquals(0L, q.waitMs(410L))
    }
}
