package com.tailgunner450.app

import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.locks.LockSupport

/**
 * Keeps at least [gapNs] between any two UDP datagrams sent to the dash. The control channel and
 * the video RTP stream leave through the same radio, so they share one pacer.
 *
 * Why: riders' logs collected by REau showed some dashes restarting about a minute after an app
 * began transmitting, while the apps that stay up space their sends 1.5–2 ms apart; REau added a
 * 2 ms shared pacer and validated it on the bike. This is our own small implementation of the
 * same rule: reserve the next free slot of one shared timeline atomically, wait for it outside
 * any lock, then send.
 */
class TxPacer(
    private val gapNs: Long = GAP_NS,
    private val nanoTime: () -> Long = System::nanoTime,
    private val parkUntil: (Long) -> Unit = ::parkUntil
) {
    private val lastSlotNs = AtomicLong(NONE)

    /** Wait for this packet's slot. Never holds a lock while waiting. */
    fun awaitSlot() {
        val now = nanoTime()
        val slot = reserve(now)
        if (slot > now) parkUntil(slot)
    }

    /**
     * The time ([nanoTime] scale) this packet may leave: [nowNs] when the gap has already passed,
     * otherwise the previous slot plus [gapNs]. Concurrent callers always get distinct slots.
     */
    fun reserve(nowNs: Long): Long {
        while (true) {
            val last = lastSlotNs.get()
            val slot = if (last == NONE) nowNs else maxOf(nowNs, last + gapNs)
            if (lastSlotNs.compareAndSet(last, slot)) return slot
        }
    }

    companion object {
        /** The least time between two datagrams to the dash. */
        const val GAP_NS = 2_000_000L
        private const val NONE = Long.MIN_VALUE

        private fun parkUntil(deadlineNs: Long) {
            while (!Thread.currentThread().isInterrupted) {
                val left = deadlineNs - System.nanoTime()
                if (left <= 0L) return
                LockSupport.parkNanos(left)
            }
        }
    }
}

/**
 * Keeps routine sends (the 4 Hz projection keep-alive, 1 Hz route card, heartbeat, clock, media
 * and call-card refresh) away from a keyframe burst: right after a keyframe the dash's Wi-Fi link
 * is at its busiest (REau's ride log: the link hung 0.1 s after a 14 KB keyframe in 11 RTP
 * packets). Acknowledgements, button echoes and the handshake do not use this.
 *
 * The wait is short and bounded, so a keyframe whose end is never reported cannot stall anything.
 */
class KeyframeQuiet {
    private var startedAt = NONE
    private var endedAt = NONE

    /** A keyframe starts going out at [nowMs]. */
    @Synchronized
    fun keyframeStarted(nowMs: Long) {
        startedAt = nowMs
    }

    /** The keyframe that was going out finished at [nowMs]. */
    @Synchronized
    fun keyframeEnded(nowMs: Long) {
        startedAt = NONE
        endedAt = nowMs
    }

    /** How long a routine send at [nowMs] should still wait (0 = send now). */
    @Synchronized
    fun waitMs(nowMs: Long): Long {
        if (startedAt != NONE) {
            val age = (nowMs - startedAt).coerceAtLeast(0L)
            return if (age >= MAX_WAIT_MS) 0L else QUIET_MS
        }
        if (endedAt == NONE) return 0L
        return (endedAt + QUIET_MS - nowMs).coerceIn(0L, QUIET_MS)
    }

    companion object {
        /** How far after the end of a keyframe a routine send is held back. */
        const val QUIET_MS = 150L

        /** The longest one routine send is ever held, even if a keyframe never reports its end. */
        const val MAX_WAIT_MS = 300L
        private const val NONE = -1L
    }
}
