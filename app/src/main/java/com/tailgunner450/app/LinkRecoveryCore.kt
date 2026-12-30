package com.tailgunner450.app

/**
 * Video confirmation state from the dash's decode acknowledgements (unit tests in
 * LinkRecoveryCoreTest).
 *
 *  - [OFF]        projection is not active (never started, or intentionally exited on the dash).
 *  - [OK]         under 2 s since the last valid decode ack, or since projection started if the
 *                 first ack has not arrived yet.
 *  - [ATTENTION]  at 2 s without a valid decode ack: the video is late, keep watching.
 *  - [RECOVERY]   at 4 s without a valid decode ack: recover the link / projection.
 */
enum class DecodeAckState { OFF, OK, ATTENTION, RECOVERY }

/**
 * Pure decode-ack recovery rules for the projected video. The caller reports what it received and
 * the monotonic time; this core decides.
 *
 * Only a valid keyframe or frame decode acknowledgement from the dash confirms video:
 *  - keyframe decode ack: K1G TLV type 0x09, sub 0x06, first value byte 0x55
 *  - frame decode ack:    K1G TLV type 0x09, sub 0x04, first value byte 0x55
 *
 * Any other traffic - stick buttons, theme reports, heartbeats, wrong values, malformed acks - is
 * generic RX and never restarts the clock or confirms video. Each accepted decode ack restarts
 * the clock. Before the first ack the clock runs from [startProjection], so the first ack must
 * also arrive inside the same 2 s / 4 s deadlines.
 *
 * An intentional projection exit ([exitProjection], the rider confirming the dash's exit box)
 * disables recovery: the state is [DecodeAckState.OFF] regardless of time, and acks arriving
 * while off are ignored. A new [startProjection] (deliberate resume) starts a fresh first-ack
 * window.
 *
 * Tiny fixed state, no allocation, safe to call from receive and control threads.
 */
class DecodeAckRecoveryCore {
    private var active = false
    private var anchorAtMs = 0L

    /** Projection started or resumed at [nowMs]; starts (or restarts) the first-ack deadline. */
    @Synchronized
    fun startProjection(nowMs: Long) {
        active = true
        anchorAtMs = nowMs
    }

    /** Intentional projection exit: disables recovery until a later [startProjection]. */
    @Synchronized
    fun exitProjection() {
        active = false
    }

    /**
     * Reports one received K1G TLV: [type], [sub] and its first value byte [value] (-1 if the
     * value is empty), received at [nowMs]. Returns true only when it is a valid keyframe/frame
     * decode ack while projection is active; that confirms video and restarts the 2 s / 4 s
     * deadlines. Generic RX, invalid acks and acks received while off return false and change
     * nothing. When this returns true the caller may reset its [ReconnectBackoff].
     */
    @Synchronized
    fun onRx(type: Int, sub: Int, value: Int, nowMs: Long): Boolean {
        if (!active) return false
        if (!isDecodeAck(type, sub, value)) return false
        anchorAtMs = nowMs
        return true
    }

    /**
     * State at [nowMs]: [DecodeAckState.OFF] when disabled, otherwise [DecodeAckState.OK] under
     * 2 s, [DecodeAckState.ATTENTION] at 2 s and [DecodeAckState.RECOVERY] at 4 s since the last
     * valid decode ack or, before the first ack, since [startProjection].
     */
    @Synchronized
    fun state(nowMs: Long): DecodeAckState {
        if (!active) return DecodeAckState.OFF
        val waited = nowMs - anchorAtMs
        return when {
            waited >= RECOVERY_AFTER_MS -> DecodeAckState.RECOVERY
            waited >= ATTENTION_AFTER_MS -> DecodeAckState.ATTENTION
            else -> DecodeAckState.OK
        }
    }

    companion object {
        /** Without a valid decode ack this long, video needs attention. */
        const val ATTENTION_AFTER_MS = 2_000L

        /** Without a valid decode ack this long, video needs recovery. */
        const val RECOVERY_AFTER_MS = 4_000L

        /** True only for the dash's keyframe (09 06 55) or frame (09 04 55) decode ack. */
        fun isDecodeAck(type: Int, sub: Int, value: Int): Boolean =
            type == 0x09 && (sub == 0x06 || sub == 0x04) && value == 0x55
    }
}

/**
 * Pure reconnect delay schedule (unit tests in LinkRecoveryCoreTest).
 *
 * The first attempt is immediate (0 ms), then 1 s, 2 s, 4 s, 8 s, capped at 8 s. Call
 * [nextDelayMs] once before each attempt: each call returns the delay to wait and advances the
 * schedule. Only a valid keyframe/frame decode ack resets it ([onValidDecodeAck]); generic RX
 * traffic must not.
 */
class ReconnectBackoff {
    private var nextMs = FIRST_DELAY_MS

    /** Delay before the next reconnect attempt, advancing the schedule by one step. */
    @Synchronized
    fun nextDelayMs(): Long {
        val delay = nextMs
        nextMs = if (nextMs == FIRST_DELAY_MS) {
            RETRY_BASE_MS
        } else {
            (nextMs * 2).coerceAtMost(MAX_DELAY_MS)
        }
        return delay
    }

    /** A valid decode ack confirmed the link: the next attempt is immediate again. */
    @Synchronized
    fun onValidDecodeAck() {
        nextMs = FIRST_DELAY_MS
    }

    companion object {
        /** First reconnect attempt waits no time at all. */
        const val FIRST_DELAY_MS = 0L

        /** Delay before the second attempt; doubles from here. */
        const val RETRY_BASE_MS = 1_000L

        /** Longest delay between reconnect attempts. */
        const val MAX_DELAY_MS = 8_000L
    }
}

/**
 * DashLink-side health glue for the existing 6 s link watchdog (unit tests in
 * DashLinkRecoveryTest). Pure: the caller supplies monotonic time.
 *
 * Only a valid keyframe (09 06 55) or frame (09 04 55) decode ack accepted by
 * [DecodeAckRecoveryCore] while projection is active returns true from [onRx] and arms/refreshes
 * the watchdog. Generic RX returns false and never refreshes it. The watchdog stays disarmed
 * until the first accepted decode ack (no new first-ack timeout, matching the original link) and
 * keeps the original 6 s threshold; the core's 2 s / 4 s [state] remains available as health
 * evidence without forcing a faster reconnect.
 */
class DecodeAckLinkHealth {
    private val recovery = DecodeAckRecoveryCore()
    private var watchdogArmed = false
    private var lastConfirmedMs = 0L

    /** Projection started or resumed at [nowMs]; starts a fresh first-ack window and disarms the watchdog. */
    @Synchronized
    fun startProjection(nowMs: Long) {
        watchdogArmed = false
        lastConfirmedMs = 0L
        recovery.startProjection(nowMs)
    }

    /** Intentional projection exit or session reset: acks are ignored until [startProjection]. */
    @Synchronized
    fun exitProjection() {
        recovery.exitProjection()
        watchdogArmed = false
        lastConfirmedMs = 0L
    }

    /** True only for an accepted decode ack while projecting; such an ack arms/refreshes the watchdog. */
    @Synchronized
    fun onRx(type: Int, sub: Int, value: Int, nowMs: Long): Boolean {
        if (!recovery.onRx(type, sub, value, nowMs)) return false
        watchdogArmed = true
        lastConfirmedMs = nowMs
        return true
    }

    /** True once a valid decode ack confirmed video and none has arrived for over 6 s. */
    @Synchronized
    fun watchdogExpired(nowMs: Long): Boolean =
        watchdogArmed && nowMs - lastConfirmedMs > WATCHDOG_MS

    /** Current decode-ack recovery state (OFF / OK / ATTENTION / RECOVERY). */
    @Synchronized
    fun state(nowMs: Long): DecodeAckState = recovery.state(nowMs)

    companion object {
        /** Original conservative link watchdog window, preserved. */
        const val WATCHDOG_MS = 6_000L
    }
}
