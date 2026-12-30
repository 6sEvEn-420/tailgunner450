package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Call-card decision rules: telephony state wins when available, a notification notice is a
 * fallback only while fresh (15 s), and app-generated test calls stay valid until cleared.
 */
class CallPolicyTest {
    private val t0 = 1_000_000L

    @Test
    fun freshRingingNoticeIsAcceptedWithoutTelephonyPermission() {
        val notice = CallNotice(ringing = true, caller = "Asha", at = t0)
        assertEquals(CallPhase.RINGING, CallPolicy.resolvePhase(false, 0, 0L, notice, t0 + 5_000))
    }

    @Test
    fun staleRingingNoticeIsRejectedWithoutTelephonyPermission() {
        // Regression: the no-READ_PHONE_STATE branch used to ignore freshness and kept a lingering
        // call notification on screen forever.
        val notice = CallNotice(ringing = true, caller = "Asha", at = t0)
        assertEquals(CallPhase.IDLE, CallPolicy.resolvePhase(false, 0, 0L, notice, t0 + 15_001))
    }

    @Test
    fun staleOngoingNoticeIsRejectedWithoutTelephonyPermission() {
        val notice = CallNotice(ongoing = true, caller = "Asha", at = t0)
        assertEquals(CallPhase.IDLE, CallPolicy.resolvePhase(false, 0, 0L, notice, t0 + 60_000))
        assertEquals(CallPhase.ACTIVE, CallPolicy.resolvePhase(false, 0, 0L, notice, t0 + 14_999))
    }

    @Test
    fun noticeIsFreshForLessThanFifteenSeconds() {
        val notice = CallNotice(ringing = true, at = t0)
        assertTrue(CallPolicy.isFresh(notice, t0 + 14_999))
        assertFalse(CallPolicy.isFresh(notice, t0 + 15_000))
        assertTrue(CallPolicy.isFresh(notice, t0))
        assertFalse(CallPolicy.isFresh(CallNotice(ringing = true, at = 0L), t0))
    }

    @Test
    fun simulatedCallStaysValidUntilCleared() {
        val notice = CallNotice(ringing = true, caller = "Test Rider", fromSelf = true, at = t0)
        assertTrue(CallPolicy.isFresh(notice, t0 + 10_000_000))
        assertEquals(CallPhase.RINGING, CallPolicy.resolvePhase(false, 0, 0L, notice, t0 + 10_000_000))
        assertEquals(CallPhase.ACTIVE, CallPolicy.resolvePhase(true, 2, t0 + 10_000_000, notice, t0 + 10_000_000))
    }

    @Test
    fun telephonyStateWinsOverNotice() {
        val stale = CallNotice(ringing = true, caller = "Asha", at = t0)
        assertEquals(CallPhase.RINGING, CallPolicy.resolvePhase(true, 1, t0 + 1, stale, t0 + 60_000))
        assertEquals(CallPhase.ACTIVE, CallPolicy.resolvePhase(true, 2, t0 + 1, stale, t0 + 60_000))
        // Telephony says idle and the notice is stale -> idle.
        assertEquals(CallPhase.IDLE, CallPolicy.resolvePhase(true, 0, t0 + 1, stale, t0 + 60_000))
    }

    @Test
    fun freshNoticeNewerThanTelephonyFillsTheGap() {
        val notice = CallNotice(ringing = true, caller = "Asha", at = t0 + 2_000)
        // Telephony callback has not reported the new call yet (last update older than the notice).
        assertEquals(CallPhase.RINGING, CallPolicy.resolvePhase(true, 0, t0, notice, t0 + 5_000))
        val ongoing = CallNotice(ongoing = true, caller = "Asha", at = t0 + 2_000)
        assertEquals(CallPhase.ACTIVE, CallPolicy.resolvePhase(true, 0, t0, ongoing, t0 + 5_000))
        // A telephony update after the notice is authoritative again.
        assertEquals(CallPhase.IDLE, CallPolicy.resolvePhase(true, 0, t0 + 3_000, notice, t0 + 5_000))
    }
}
