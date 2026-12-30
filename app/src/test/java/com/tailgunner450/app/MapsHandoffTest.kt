package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure timing/result rules for the Maps hand-off: no flicker on blips, no tight retry loop. */
class MapsHandoffTest {

    @Test fun missingGuidanceIsToleratedForTheGraceWindowOnly() {
        val t0 = 10_000L
        assertFalse("no loss yet", MapsHandoff.giveBackDue(0L, t0))
        assertFalse(MapsHandoff.giveBackDue(t0, t0))
        assertFalse(MapsHandoff.giveBackDue(t0, t0 + MapsHandoff.NAV_LOSS_GRACE_MS - 1))
        assertTrue(MapsHandoff.giveBackDue(t0, t0 + MapsHandoff.NAV_LOSS_GRACE_MS))
        assertTrue(MapsHandoff.giveBackDue(t0, t0 + 60_000))
    }

    @Test fun failedTakeOversGetOneBoundedRetryThenStopUntilReset() {
        assertEquals("first failure waits 5 s", 5_000L, MapsHandoff.retryDelayMs(1))
        assertTrue("first failure still has a retry", MapsHandoff.autoRetriesLeft(1))
        assertTrue("second failure waits longer", MapsHandoff.retryDelayMs(2) > MapsHandoff.retryDelayMs(1))
        assertFalse("second failure stops automatic retries", MapsHandoff.autoRetriesLeft(2))
        assertFalse("no automatic retries beyond the cap", MapsHandoff.autoRetriesLeft(3))
        assertTrue("a fresh navigation or Project Maps now resets the counter", MapsHandoff.autoRetriesLeft(0))
        assertTrue(
            "the steady task-list watchdog stays infrequent (one am process per check)",
            MapsHandoff.TASK_CHECK_INTERVAL_MS >= 30_000L
        )
    }

    @Test fun onlyHelperOrShellRefusalsCountAsMoveFailures() {
        assertFalse(MapsHandoff.moveFailed(""))
        assertFalse(MapsHandoff.moveFailed("Success"))
        assertFalse(MapsHandoff.moveFailed("task moved"))
        assertTrue(MapsHandoff.moveFailed("error: display not allowed"))
        assertTrue(MapsHandoff.moveFailed("Error: Activity not started"))
        assertTrue(MapsHandoff.moveFailed("Exception occurred while executing 'move-stack'"))
        assertTrue(MapsHandoff.moveFailed("Permission Denial: not allowed"))
        assertTrue(MapsHandoff.moveFailed("error: timed out: am"))
    }
}
