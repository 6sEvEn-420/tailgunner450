package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure ride health rules:
 * - map expectations: LIVE with nothing pending, UPDATING under 2 s, MAP_STALE at 2 s; a genuinely
 *   new frame clears the expectation (with a 750 ms in-flight race allowance), repeated
 *   expectations never push the deadline out, and task loss drops it;
 * - guidance: stale only when more than 10 s have passed AND accepted accurate-fix evidence shows
 *   at least 60 m of motion; no evidence is supplied, so none is ever requested;
 * - overall safety precedence: intentional OFF_DASH first, then LINK_DOWN, MAP_STALE,
 *   GUIDANCE_STALE, UPDATING, LIVE.
 */
class RideHealthTest {
    private val t0 = 1_000_000L

    // ------------------------------------------------------------------ map freshness

    @Test
    fun mapWithoutExpectationIsLive() {
        val map = MapFreshnessCore()
        assertEquals(MapFreshness.LIVE, map.state(t0))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 60_000))
        assertFalse(map.isExpecting)
    }

    @Test
    fun expectationIsUpdatingUnderTwoSecondsAndStaleAtTwoSeconds() {
        val map = MapFreshnessCore()
        map.expect(t0)
        assertTrue(map.isExpecting)
        assertEquals(MapFreshness.UPDATING, map.state(t0))
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 1_000))
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 1_999))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_000))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_001))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 60_000))
    }

    @Test
    fun actualNewFrameClearsExpectation() {
        val map = MapFreshnessCore()
        map.expect(t0)
        assertTrue(map.onFrame(t0 + 400))
        assertFalse(map.isExpecting)
        assertEquals(MapFreshness.LIVE, map.state(t0 + 401))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 10_000))

        // A frame stamped exactly at the expectation instant is new too.
        map.expect(t0 + 20_000)
        assertTrue(map.onFrame(t0 + 20_000))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 20_000))
    }

    @Test
    fun frameProducedUpTo750msBeforeExpectationStillClearsIt() {
        val map = MapFreshnessCore()
        map.expect(t0)

        // Frame was produced 750 ms before the redraw was asked for: inside the race allowance.
        assertTrue(map.onFrame(t0 - MapFreshnessCore.RACE_ALLOWANCE_MS))
        assertFalse(map.isExpecting)
        assertEquals(MapFreshness.LIVE, map.state(t0))
    }

    @Test
    fun frameOlderThan750msBeforeExpectationDoesNotClearIt() {
        val map = MapFreshnessCore()
        map.expect(t0)

        assertFalse(map.onFrame(t0 - MapFreshnessCore.RACE_ALLOWANCE_MS - 1))
        assertTrue(map.isExpecting)
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 1_999))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_000))

        // A genuinely newer frame still clears it.
        assertTrue(map.onFrame(t0 + 2_000))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 2_001))
    }

    @Test
    fun repeatedExpectationsDoNotExtendTheDeadline() {
        val map = MapFreshnessCore()
        map.expect(t0)
        map.expect(t0 + 1_500)
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 1_999))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_000))
        // The second expectation did not create a fresh window ending at t0 + 3_500.
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_500))

        // Even another expectation after it is already stale must not restart the grace period.
        map.expect(t0 + 3_000)
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 3_001))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 4_999))
    }

    @Test
    fun taskLossInvalidatesPendingExpectation() {
        val map = MapFreshnessCore()
        map.expect(t0)
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 500))

        map.invalidate()
        assertFalse(map.isExpecting)
        assertEquals(MapFreshness.LIVE, map.state(t0 + 1_000))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 60_000))

        // A later expectation starts its own full deadline.
        map.expect(t0 + 70_000)
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 71_999))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 72_000))
    }

    @Test
    fun sameOldFrameCannotClearAnotherExpectation() {
        val map = MapFreshnessCore()
        map.expect(t0)
        assertTrue(map.onFrame(t0 + 100))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 100))

        // New expectation 200 ms after that frame. Replaying the same frame is inside the 750 ms
        // window by timestamp, but it was already consumed and is not an actual new frame.
        map.expect(t0 + 300)
        assertFalse(map.onFrame(t0 + 100))
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 300))
        assertEquals(MapFreshness.MAP_STALE, map.state(t0 + 2_300))

        // Only a frame with a newer timestamp qualifies.
        assertTrue(map.onFrame(t0 + 301))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 301))
    }

    @Test
    fun frameAlreadyDeliveredBeforeExpectationCannotConfirmIt() {
        val map = MapFreshnessCore()
        assertFalse(map.onFrame(t0))
        map.expect(t0 + 500)

        // The same frame was already seen, even though its timestamp is within the race window.
        assertFalse(map.onFrame(t0))
        assertTrue(map.isExpecting)
        assertEquals(MapFreshness.UPDATING, map.state(t0 + 1_000))

        assertTrue(map.onFrame(t0 + 1_000))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 1_000))
    }

    @Test
    fun framesWithoutExpectationKeepMapLive() {
        val map = MapFreshnessCore()
        assertFalse(map.onFrame(t0))
        assertEquals(MapFreshness.LIVE, map.state(t0 + 50_000))
    }

    // ------------------------------------------------------------------ guidance freshness

    /** One accurate fix per second for [seconds]; returns the last fix timestamp. */
    private fun move(
        g: GuidanceFreshnessCore,
        fromMs: Long,
        seconds: Int,
        speedMps: Float,
        accuracyM: Float = 5f
    ): Long {
        var at = fromMs
        repeat(seconds) {
            at += 1_000L
            g.onFix(at, accuracyM, speedMps)
        }
        return at
    }

    @Test
    fun guidanceWithoutAnyFixEvidenceNeverTurnsStale() {
        val g = GuidanceFreshnessCore()
        // Even motion data without a guidance reference proves nothing about guidance age.
        move(g, t0, seconds = 12, speedMps = 10f)
        assertFalse(g.isStale(t0 + 60_000))

        val started = GuidanceFreshnessCore()
        started.onGuidance(t0)
        // Time alone, with no accurate-fix evidence supplied, never declares guidance stale.
        assertFalse(started.isStale(t0 + GuidanceFreshnessCore.STALE_AFTER_MS + 1))
        assertFalse(started.isStale(t0 + 600_000))
    }

    @Test
    fun guidanceTurnsStaleOnlyAfterTenSecondsWithSixtyMetresOfMotion() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        // 10 m/s for 6 s = exactly 60 m of accepted motion.
        val lastFix = move(g, t0, seconds = 6, speedMps = 10f)
        assertEquals(t0 + 6_000, lastFix)

        // At 10 s the time condition is not met yet ("after 10 s", not "at 10 s").
        assertFalse(g.isStale(t0 + 9_999))
        assertFalse(g.isStale(t0 + 10_000))
        assertTrue(g.isStale(t0 + 10_001))
        // Once both conditions hold it stays stale until fresh guidance arrives.
        assertTrue(g.isStale(t0 + 60_000))
    }

    @Test
    fun motionBelowSixtyMetresNeverTurnsStale() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        // 4.99 m/s for 12 s = 59.88 m: more than 10 s have passed, but under 60 m.
        move(g, t0, seconds = 12, speedMps = 4.99f)
        assertFalse(g.isStale(t0 + 12_000))
        assertFalse(g.isStale(t0 + 600_000))

        // Crossing 60 m (64.87 m) while already past 10 s turns it stale.
        g.onFix(t0 + 13_000, 5f, 4.99f)
        assertTrue(g.isStale(t0 + 13_000))
    }

    @Test
    fun standingStillKeepsGuidanceFresh() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        // Stationary fixes every second for a minute: plenty of time, no motion.
        move(g, t0, seconds = 60, speedMps = 0f)
        assertFalse(g.isStale(t0 + 60_000))
        assertFalse(g.isStale(t0 + 600_000))
    }

    @Test
    fun newGuidanceResetsBothTheTimerAndTheMotionCount() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        move(g, t0, seconds = 6, speedMps = 10f)
        assertTrue(g.isStale(t0 + 10_001))

        val updatedAt = t0 + 11_000
        g.onGuidance(updatedAt)
        assertFalse(g.isStale(updatedAt))
        assertFalse(g.isStale(updatedAt + 10_000))
        // The earlier 60 m was cleared: time alone after the update is not enough.
        assertFalse(g.isStale(updatedAt + 60_000))

        // New motion counts from the guidance update, not from before it.
        g.onFix(updatedAt + 6_000, 5f, 10f)
        assertFalse(g.isStale(updatedAt + 10_000))
        assertTrue(g.isStale(updatedAt + 10_001))
    }

    @Test
    fun inaccurateFixesAreNotEvidence() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        // 10 m/s for 12 s would be 120 m, but every fix is just beyond the accuracy limit.
        move(
            g, t0, seconds = 12, speedMps = 10f,
            accuracyM = GuidanceFreshnessCore.ACCURATE_FIX_MAX_M + 0.01f
        )
        assertFalse(g.isStale(t0 + 12_000))
        assertFalse(g.isStale(t0 + 60_000))
    }

    @Test
    fun fixAtTheAccuracyLimitStillCounts() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        move(
            g, t0, seconds = 6, speedMps = 10f,
            accuracyM = GuidanceFreshnessCore.ACCURATE_FIX_MAX_M
        )
        assertTrue(g.isStale(t0 + 10_001))
    }

    @Test
    fun fixesWithoutAValidSpeedAreNotEvidence() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        var at = t0
        repeat(12) {
            at += 1_000L
            g.onFix(at, 5f, Float.NaN) // no speed reported
        }
        g.onFix(at + 1_000, 5f, -10f) // negative speed
        g.onFix(at + 2_000, 5f, Float.POSITIVE_INFINITY) // non-finite speed
        g.onFix(at + 3_000, -1f, 10f) // negative accuracy is invalid
        g.onFix(at + 4_000, Float.NaN, 10f) // missing accuracy
        assertFalse(g.isStale(at + 60_000))
    }

    @Test
    fun duplicateAndOutOfOrderFixesAddNoMotion() {
        val g = GuidanceFreshnessCore()
        g.onGuidance(t0)
        g.onFix(t0 + 5_000, 5f, 10f) // 50 m since guidance
        g.onFix(t0 + 5_000, 5f, 10f) // duplicate
        g.onFix(t0 + 4_999, 5f, 10f) // out of order
        assertFalse(g.isStale(t0 + 10_001)) // still 50 m

        g.onFix(t0 + 6_000, 5f, 10f) // +10 m = 60 m
        assertTrue(g.isStale(t0 + 10_001))
    }

    // ------------------------------------------------------------------ overall safety precedence

    private fun health(
        projecting: Boolean = true,
        linkUp: Boolean = true,
        map: MapFreshness = MapFreshness.LIVE,
        guidanceStale: Boolean = false
    ): RideHealthState = RideHealth.state(projecting, linkUp, map, guidanceStale)

    @Test
    fun healthyRideIsLive() {
        assertEquals(RideHealthState.LIVE, health())
    }

    @Test
    fun intentionalOffDashWinsOverEveryFault() {
        assertEquals(RideHealthState.OFF_DASH, health(projecting = false))
        assertEquals(
            RideHealthState.OFF_DASH,
            health(projecting = false, linkUp = false, map = MapFreshness.MAP_STALE, guidanceStale = true)
        )
        assertEquals(
            RideHealthState.OFF_DASH,
            health(projecting = false, linkUp = false, map = MapFreshness.UPDATING, guidanceStale = true)
        )
    }

    @Test
    fun linkDownIsTheHighestFault() {
        assertEquals(RideHealthState.LINK_DOWN, health(linkUp = false))
        assertEquals(
            RideHealthState.LINK_DOWN,
            health(linkUp = false, map = MapFreshness.MAP_STALE, guidanceStale = true)
        )
        assertEquals(
            RideHealthState.LINK_DOWN,
            health(linkUp = false, map = MapFreshness.UPDATING, guidanceStale = true)
        )
        assertEquals(
            RideHealthState.LINK_DOWN,
            health(linkUp = false, map = MapFreshness.UPDATING, guidanceStale = false)
        )
    }

    @Test
    fun mapStaleOutranksGuidanceStaleAndUpdating() {
        assertEquals(RideHealthState.MAP_STALE, health(map = MapFreshness.MAP_STALE))
        assertEquals(
            RideHealthState.MAP_STALE,
            health(map = MapFreshness.MAP_STALE, guidanceStale = true)
        )
        assertEquals(
            RideHealthState.MAP_STALE,
            health(map = MapFreshness.MAP_STALE, guidanceStale = false)
        )
    }

    @Test
    fun guidanceStaleOutranksUpdating() {
        assertEquals(
            RideHealthState.GUIDANCE_STALE,
            health(map = MapFreshness.LIVE, guidanceStale = true)
        )
        assertEquals(
            RideHealthState.GUIDANCE_STALE,
            health(map = MapFreshness.UPDATING, guidanceStale = true)
        )
    }

    @Test
    fun updatingBeatsLiveOnlyWhenNothingIsStale() {
        assertEquals(RideHealthState.UPDATING, health(map = MapFreshness.UPDATING))
    }
}
