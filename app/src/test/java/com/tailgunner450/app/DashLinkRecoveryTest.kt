package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused DashLink Stage 4 recovery tests through the pure health helper, real K1G parsing and
 * ReconnectBackoff:
 * - only parsed 09 06 55 keyframe and 09 04 55 frame decode acks confirm video; generic RX and
 *   malformed acks never arm or refresh the watchdog;
 * - the existing conservative 6 s watchdog is preserved (armed only after the first valid ack,
 *   not at the pure core's 2 s / 4 s states);
 * - reconnect backoff resets only on an accepted decode ack while projecting, never merely on
 *   starting projection / STREAMING, generic RX, or acks after an intentional exit.
 */
class DashLinkRecoveryTest {
    private val t0 = 2_000_000L

    private val keyAck = dashPacket(0x09, 0x06, 0x55)
    private val frameAck = dashPacket(0x09, 0x04, 0x55)

    /** Dash -> phone envelope: length, segment count, four ignored bytes, then one TLV at offset 8. */
    private fun dashPacket(type: Int, sub: Int, vararg value: Int): ByteArray {
        val total = 8 + 4 + value.size
        val out = ByteArray(total)
        out[0] = ((total shr 8) and 0xFF).toByte()
        out[1] = (total and 0xFF).toByte()
        out[2] = 0
        out[3] = 2
        out[8] = type.toByte()
        out[9] = sub.toByte()
        out[10] = ((value.size shr 8) and 0xFF).toByte()
        out[11] = (value.size and 0xFF).toByte()
        for (i in value.indices) out[12 + i] = value[i].toByte()
        return out
    }

    /** Feeds one parsed dash packet to the helper, exactly as DashLink.handle does. */
    private fun feed(health: DecodeAckLinkHealth, packet: ByteArray, nowMs: Long): Boolean {
        var accepted = false
        for (t in K1g.parse(packet)) {
            if (health.onRx(t.type, t.sub, t.u8(), nowMs)) accepted = true
        }
        return accepted
    }

    @Test
    fun parsedKeyAndFrameDecodeAcksConfirmVideoOnlyWhileProjecting() {
        val health = DecodeAckLinkHealth()
        assertEquals(DecodeAckState.OFF, health.state(t0))
        assertFalse("acks while projection is off are ignored", feed(health, keyAck, t0))
        assertFalse(health.watchdogExpired(t0 + 10_000))

        health.startProjection(t0)
        assertEquals(DecodeAckState.OK, health.state(t0))
        assertEquals(DecodeAckState.ATTENTION, health.state(t0 + 2_000))
        assertEquals(DecodeAckState.RECOVERY, health.state(t0 + 4_000))

        // Keyframe ack arms the watchdog and starts a fresh 6 s window.
        assertTrue(feed(health, keyAck, t0 + 4_100))
        assertEquals(DecodeAckState.OK, health.state(t0 + 4_100))
        assertFalse(health.watchdogExpired(t0 + 4_100 + 6_000))
        assertTrue(health.watchdogExpired(t0 + 4_100 + 6_001))

        // Frame ack also confirms video and refreshes the same window.
        assertTrue(feed(health, frameAck, t0 + 10_101))
        assertFalse(health.watchdogExpired(t0 + 16_101))
        assertTrue(health.watchdogExpired(t0 + 16_102))
    }

    @Test
    fun genericTrafficAndMalformedAcksNeverArmOrRefreshHealth() {
        val health = DecodeAckLinkHealth()
        health.startProjection(t0)

        // Button echo, theme report, wrong ack value, empty ack value, wrong sub-type/type, auth.
        assertFalse(feed(health, dashPacket(0x09, 0x00, 0x55), t0 + 500))
        assertFalse(feed(health, dashPacket(0x03, 0x05, 0x55), t0 + 600))
        assertFalse(feed(health, dashPacket(0x09, 0x06, 0xAA), t0 + 700))
        assertFalse(feed(health, dashPacket(0x09, 0x06), t0 + 750))
        assertFalse(feed(health, dashPacket(0x09, 0x04, 0x54), t0 + 800))
        assertFalse(feed(health, dashPacket(0x09, 0x05, 0x55), t0 + 900))
        assertFalse(feed(health, dashPacket(0x07, 0x01, 0x01), t0 + 950))

        assertEquals(DecodeAckState.ATTENTION, health.state(t0 + 2_000))
        assertEquals(DecodeAckState.RECOVERY, health.state(t0 + 4_000))
        // No valid decode ack yet: the watchdog stays disarmed (no new first-ack timeout).
        assertFalse(health.watchdogExpired(t0 + 60_000))

        // First valid decode ack arms it.
        assertTrue(feed(health, keyAck, t0 + 60_100))
        assertFalse(health.watchdogExpired(t0 + 66_100))

        // Generic RX after a valid ack must not refresh the watchdog.
        assertFalse(feed(health, dashPacket(0x09, 0x00, 0x55), t0 + 65_000))
        assertFalse(feed(health, dashPacket(0x03, 0x05, 0x55), t0 + 66_000))
        assertFalse(health.watchdogExpired(t0 + 66_100))
        assertTrue(health.watchdogExpired(t0 + 66_101))
    }

    @Test
    fun watchdogKeepsSixSecondThresholdEvenWhenCoreIsInRecovery() {
        val health = DecodeAckLinkHealth()
        health.startProjection(t0)
        assertTrue(feed(health, keyAck, t0 + 1_000))

        // The pure core reports RECOVERY at 4 s, but the link watchdog keeps its 6 s threshold.
        assertEquals(DecodeAckState.RECOVERY, health.state(t0 + 5_000))
        assertFalse(health.watchdogExpired(t0 + 5_000))
        assertFalse(health.watchdogExpired(t0 + 7_000))
        assertTrue(health.watchdogExpired(t0 + 7_001))
    }

    @Test
    fun projectionExitDisablesHealthAndFreshResumeStartsOver() {
        val health = DecodeAckLinkHealth()
        health.startProjection(t0)
        assertTrue(feed(health, keyAck, t0 + 1_000))

        health.exitProjection()
        assertEquals(DecodeAckState.OFF, health.state(t0 + 1_000))
        assertFalse(health.watchdogExpired(t0 + 60_000))
        assertFalse(feed(health, keyAck, t0 + 61_000))
        assertFalse(feed(health, frameAck, t0 + 62_000))
        assertEquals(DecodeAckState.OFF, health.state(t0 + 62_000))

        health.startProjection(t0 + 100_000)
        assertFalse("fresh projection waits for its own first decode ack", health.watchdogExpired(t0 + 160_000))
        assertTrue(feed(health, frameAck, t0 + 100_500))
        assertFalse(health.watchdogExpired(t0 + 106_500))
        assertTrue(health.watchdogExpired(t0 + 106_501))
    }

    @Test
    fun backoffResetsOnlyOnAcceptedDecodeAckNotOnProjectionStart() {
        val health = DecodeAckLinkHealth()
        val backoff = ReconnectBackoff()
        fun onPacket(packet: ByteArray, nowMs: Long): Boolean {
            val accepted = feed(health, packet, nowMs)
            if (accepted) backoff.onValidDecodeAck()
            return accepted
        }

        // First attempt is immediate; the failed attempt schedules 1 s next.
        assertEquals(0L, backoff.nextDelayMs())

        // Reaching STREAMING / starting projection is not decode confirmation.
        health.startProjection(t0)
        assertEquals(1_000L, backoff.nextDelayMs())

        // Generic RX and malformed acks do not reset the schedule.
        assertFalse(onPacket(dashPacket(0x09, 0x00, 0x55), t0 + 500))
        assertFalse(onPacket(dashPacket(0x03, 0x05, 0x55), t0 + 600))
        assertFalse(onPacket(dashPacket(0x09, 0x06, 0xAA), t0 + 700))
        assertEquals(2_000L, backoff.nextDelayMs())

        // A valid frame decode ack confirms the link and resets to immediate.
        assertTrue(onPacket(frameAck, t0 + 800))
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())

        // After an intentional exit a valid-looking key ack is ignored and does not reset.
        health.exitProjection()
        assertFalse(onPacket(keyAck, t0 + 900))
        assertEquals(2_000L, backoff.nextDelayMs())

        // A new projection starts a fresh window; its first valid key ack resets again.
        health.startProjection(t0 + 1_000)
        assertTrue(onPacket(keyAck, t0 + 1_100))
        assertEquals(0L, backoff.nextDelayMs())
    }
}
