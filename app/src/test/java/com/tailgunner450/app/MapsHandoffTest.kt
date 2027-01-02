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

    @Test fun automaticProjectionNeedsTheRiderToHaveOpenedMapsThisRide() {
        // Fresh ride with auto-project on and a leftover navigation notification: not armed yet.
        assertFalse(
            "auto-project cannot move Maps the rider has not opened this ride",
            MapsHandoff.mayProject(autoProject = true, manualProject = false, manualReturn = false, riderOpenedMaps = false)
        )
        // Once the rider has opened Maps on the phone, auto-project may move it.
        assertTrue(
            MapsHandoff.mayProject(autoProject = true, manualProject = false, manualReturn = false, riderOpenedMaps = true)
        )
        // Auto-project off: only the explicit Project Maps button works, rider-opened or not.
        assertFalse(
            MapsHandoff.mayProject(autoProject = false, manualProject = false, manualReturn = false, riderOpenedMaps = true)
        )
        assertTrue(
            MapsHandoff.mayProject(autoProject = false, manualProject = true, manualReturn = false, riderOpenedMaps = false)
        )
        // After the rider hands Maps back, nothing moves again automatically.
        assertFalse(
            MapsHandoff.mayProject(autoProject = true, manualProject = false, manualReturn = true, riderOpenedMaps = true)
        )
        assertFalse(
            MapsHandoff.mayProject(autoProject = true, manualProject = true, manualReturn = true, riderOpenedMaps = true)
        )
    }

    @Test fun aNavigationStartedAfterTheSettleWindowArmsProjection() {
        assertFalse(
            "a leftover navigation already active at Start ride never arms",
            MapsHandoff.freshNavArmsProjection(navActive = true, prevNavActive = true, sinceMonitorStartMs = 500)
        )
        assertFalse(
            "a notification delivered during the settle window is treated as a leftover",
            MapsHandoff.freshNavArmsProjection(navActive = true, prevNavActive = false, sinceMonitorStartMs = 1_000)
        )
        assertTrue(
            "a fresh navigation after the settle window arms even if the screen locked before a probe",
            MapsHandoff.freshNavArmsProjection(
                navActive = true, prevNavActive = false, sinceMonitorStartMs = MapsHandoff.NAV_START_SETTLE_MS
            )
        )
        assertFalse(
            "staying active is not a fresh start",
            MapsHandoff.freshNavArmsProjection(navActive = true, prevNavActive = true, sinceMonitorStartMs = 60_000)
        )
        assertFalse(
            "guidance ending is not a start",
            MapsHandoff.freshNavArmsProjection(navActive = false, prevNavActive = true, sinceMonitorStartMs = 60_000)
        )
    }

    @Test fun layersCheckOnlyRunsOnAnAlreadyOpenNonNavigatingMaps() {
        assertTrue(MapsHandoff.mayCheckLayers(phoneForeground = true, navActive = false, mapsOnDash = false, visitChecked = false))
        assertFalse("Maps is not in the phone foreground", MapsHandoff.mayCheckLayers(false, false, false, false))
        assertFalse("Maps is navigating", MapsHandoff.mayCheckLayers(true, true, false, false))
        assertFalse("Maps is already on the dash", MapsHandoff.mayCheckLayers(true, false, true, false))
        assertFalse("already checked this visit", MapsHandoff.mayCheckLayers(true, false, false, true))
        assertTrue(
            "foreground probing stays slow (one helper dumpsys each)",
            MapsHandoff.PHONE_PROBE_INTERVAL_MS >= 1_000L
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
