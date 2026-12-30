package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure link recovery rules:
 * - decode-ack recovery: only valid keyframe (09 06 55) or frame (09 04 55) decode acks confirm
 *   video; generic RX does not. Attention at 2 s, recovery at 4 s, measured from the last valid
 *   ack or, before the first ack, from projection start. An intentional projection exit disables
 *   recovery until the next projection start;
 * - reconnect backoff: first attempt immediate, then 1, 2, 4, 8 s capped at 8 s, reset only by a
 *   valid decode ack.
 */
class LinkRecoveryCoreTest {
    private val t0 = 1_000_000L

    private fun DecodeAckRecoveryCore.keyAck(nowMs: Long): Boolean =
        onRx(0x09, 0x06, 0x55, nowMs)

    private fun DecodeAckRecoveryCore.frameAck(nowMs: Long): Boolean =
        onRx(0x09, 0x04, 0x55, nowMs)

    // ------------------------------------------------------------------ decode-ack recovery

    @Test
    fun recoveryIsOffUntilProjectionStarts() {
        val core = DecodeAckRecoveryCore()
        assertEquals(DecodeAckState.OFF, core.state(t0))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 10_000))
        // A valid ack while off neither confirms video nor arms recovery.
        assertFalse(core.keyAck(t0 + 1_000))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 1_000))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 4_000))
    }

    @Test
    fun firstAckIsExpectedWithinTwoSecondsAndRequiredByFour() {
        val core = DecodeAckRecoveryCore()
        core.startProjection(t0)
        assertEquals(DecodeAckState.OK, core.state(t0))
        assertEquals(DecodeAckState.OK, core.state(t0 + 1_999))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 2_000))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 3_999))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 4_000))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 60_000))
    }

    @Test
    fun validKeyAndFrameAcksRestartTheDeadline() {
        val core = DecodeAckRecoveryCore()
        core.startProjection(t0)

        assertTrue(core.keyAck(t0 + 1_500))
        assertEquals(DecodeAckState.OK, core.state(t0 + 1_500))
        assertEquals(DecodeAckState.OK, core.state(t0 + 3_499))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 3_500))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 5_499))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 5_500))

        assertTrue(core.frameAck(t0 + 5_500))
        assertEquals(DecodeAckState.OK, core.state(t0 + 5_500))
        assertEquals(DecodeAckState.OK, core.state(t0 + 7_499))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 7_500))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 9_499))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 9_500))
    }

    @Test
    fun validAckInAttentionOrRecoveryConfirmsVideoAgain() {
        val core = DecodeAckRecoveryCore()
        core.startProjection(t0)

        // Ack exactly at the attention boundary is still accepted and resets the clock.
        assertTrue(core.keyAck(t0 + 2_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 2_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 3_999))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 4_000))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 6_000))

        // Ack while already in recovery brings video back to OK.
        assertTrue(core.frameAck(t0 + 6_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 6_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 7_999))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 8_000))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 9_999))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 10_000))
    }

    @Test
    fun genericReceiveTrafficIsNotDecodeAckEvidence() {
        val core = DecodeAckRecoveryCore()
        core.startProjection(t0)

        // Stick button echo, dash theme, wrong ack values, empty value, wrong sub-type/type.
        assertFalse(core.onRx(0x09, 0x00, 0x55, t0 + 500))
        assertFalse(core.onRx(0x03, 0x05, 0x55, t0 + 600))
        assertFalse(core.onRx(0x09, 0x06, 0xAA, t0 + 700))
        assertFalse(core.onRx(0x09, 0x06, -1, t0 + 700))
        assertFalse(core.onRx(0x09, 0x04, 0x54, t0 + 800))
        assertFalse(core.onRx(0x09, 0x05, 0x55, t0 + 900))
        assertFalse(core.onRx(0x06, 0x06, 0x55, t0 + 950))

        // None of it confirmed video: the first-ack deadline from startProjection still applies.
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 2_000))
        assertFalse(core.onRx(0x09, 0x00, 0x55, t0 + 2_500))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 2_500))
        assertFalse(core.onRx(0x03, 0x05, 0x55, t0 + 3_000))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 4_000))
        assertFalse(core.onRx(0x09, 0x04, 0xAA, t0 + 4_500))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 4_500))

        // Only a real key/frame decode ack restores OK.
        assertTrue(core.keyAck(t0 + 5_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 5_000))
    }

    @Test
    fun validAckSubtypesAreTheOnlyAcceptedOnes() {
        // Exact protocol values: type 09, sub 06 (key) or 04 (frame), first value byte 55.
        assertTrue(DecodeAckRecoveryCore.isDecodeAck(0x09, 0x06, 0x55))
        assertTrue(DecodeAckRecoveryCore.isDecodeAck(0x09, 0x04, 0x55))
        assertFalse(DecodeAckRecoveryCore.isDecodeAck(0x09, 0x06, 0x54))
        assertFalse(DecodeAckRecoveryCore.isDecodeAck(0x09, 0x04, -1))
        assertFalse(DecodeAckRecoveryCore.isDecodeAck(0x09, 0x00, 0x55))
        assertFalse(DecodeAckRecoveryCore.isDecodeAck(0x08, 0x06, 0x55))
        assertFalse(DecodeAckRecoveryCore.isDecodeAck(0x06, 0x04, 0x55))
    }

    @Test
    fun intentionalProjectionExitDisablesRecovery() {
        val core = DecodeAckRecoveryCore()
        core.startProjection(t0)
        assertEquals(DecodeAckState.OK, core.state(t0 + 500))

        core.exitProjection()
        assertEquals(DecodeAckState.OFF, core.state(t0 + 500))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 2_000))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 60_000))

        // Acks after an intentional exit do not re-enable or confirm anything.
        assertFalse(core.keyAck(t0 + 61_000))
        assertFalse(core.frameAck(t0 + 62_000))
        assertEquals(DecodeAckState.OFF, core.state(t0 + 62_000))

        // A deliberate new projection starts a fresh first-ack window.
        core.startProjection(t0 + 100_000)
        assertEquals(DecodeAckState.OK, core.state(t0 + 100_000))
        assertEquals(DecodeAckState.OK, core.state(t0 + 101_999))
        assertEquals(DecodeAckState.ATTENTION, core.state(t0 + 102_000))
        assertEquals(DecodeAckState.RECOVERY, core.state(t0 + 104_000))
    }

    // ------------------------------------------------------------------ reconnect backoff

    @Test
    fun backoffIsImmediateThenOneTwoFourEightAndCappedAtEight() {
        val backoff = ReconnectBackoff()
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())
        assertEquals(2_000L, backoff.nextDelayMs())
        assertEquals(4_000L, backoff.nextDelayMs())
        assertEquals(8_000L, backoff.nextDelayMs())
        assertEquals(8_000L, backoff.nextDelayMs())
        assertEquals(8_000L, backoff.nextDelayMs())
    }

    @Test
    fun validDecodeAckResetsBackoffToImmediate() {
        val backoff = ReconnectBackoff()
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())
        assertEquals(2_000L, backoff.nextDelayMs())

        backoff.onValidDecodeAck()
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())
    }

    @Test
    fun backoffResetFromTheCapStartsOver() {
        val backoff = ReconnectBackoff()
        repeat(6) { backoff.nextDelayMs() } // now capped at 8 s
        backoff.onValidDecodeAck()
        backoff.onValidDecodeAck() // repeated valid acks are harmless
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())
        assertEquals(2_000L, backoff.nextDelayMs())
    }

    @Test
    fun onlyAnAcceptedDecodeAckResetsTheBackoff() {
        val decode = DecodeAckRecoveryCore()
        val backoff = ReconnectBackoff()
        decode.startProjection(t0)

        // First reconnect is immediate; failed attempts grow the delay.
        assertEquals(0L, backoff.nextDelayMs())
        assertEquals(1_000L, backoff.nextDelayMs())

        // Generic RX and malformed acks do not reset the backoff.
        assertFalse(decode.onRx(0x09, 0x00, 0x55, t0 + 500))
        assertFalse(decode.onRx(0x09, 0x06, 0xAA, t0 + 600))
        assertFalse(decode.onRx(0x03, 0x05, 0x55, t0 + 700))
        assertEquals(2_000L, backoff.nextDelayMs())

        // After an intentional exit even a valid-looking ack is not accepted, so no reset.
        decode.exitProjection()
        assertFalse(decode.onRx(0x09, 0x06, 0x55, t0 + 800))
        assertEquals(4_000L, backoff.nextDelayMs())

        // Only a valid key/frame decode ack while projecting returns true and resets the backoff.
        decode.startProjection(t0 + 900)
        assertTrue(decode.onRx(0x09, 0x04, 0x55, t0 + 1_000))
        backoff.onValidDecodeAck()
        assertEquals(0L, backoff.nextDelayMs())
    }
}
