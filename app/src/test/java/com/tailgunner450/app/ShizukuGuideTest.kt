package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The four-step Shizuku setup: install -> start -> allow -> ready. The UI card uses the enum
 * order for its 1-2-3 progress track and [ShizukuBridge.guide] for the copy and next action.
 */
class ShizukuGuideTest {

    @Test
    fun stepsAreInSetupOrder() {
        assertEquals(
            listOf(
                ShizukuStep.NOT_INSTALLED,
                ShizukuStep.STOPPED,
                ShizukuStep.PERMISSION_NEEDED,
                ShizukuStep.READY
            ),
            ShizukuStep.entries.toList()
        )
    }

    @Test
    fun notInstalledWinsEvenIfABinderIsOddlyAlive() {
        assertEquals(ShizukuStep.NOT_INSTALLED, ShizukuBridge.stepFor(installed = false, running = false, granted = false))
        assertEquals(ShizukuStep.NOT_INSTALLED, ShizukuBridge.stepFor(installed = false, running = true, granted = true))
    }

    @Test
    fun stoppedWhenInstalledButBinderIsDead() {
        assertEquals(ShizukuStep.STOPPED, ShizukuBridge.stepFor(installed = true, running = false, granted = false))
        assertEquals(ShizukuStep.STOPPED, ShizukuBridge.stepFor(installed = true, running = false, granted = true))
    }

    @Test
    fun permissionNeededOnlyWhileRunningWithoutGrant() {
        assertEquals(ShizukuStep.PERMISSION_NEEDED, ShizukuBridge.stepFor(installed = true, running = true, granted = false))
        assertEquals(ShizukuStep.READY, ShizukuBridge.stepFor(installed = true, running = true, granted = true))
    }

    @Test
    fun guideAsksForTheRightNextActionAtEachStep() {
        assertEquals(ShizukuAction.GET_SHIZUKU, ShizukuBridge.guide(ShizukuStep.NOT_INSTALLED).action)
        assertEquals(ShizukuAction.OPEN_SHIZUKU, ShizukuBridge.guide(ShizukuStep.STOPPED).action)
        assertEquals(ShizukuAction.ALLOW, ShizukuBridge.guide(ShizukuStep.PERMISSION_NEEDED).action)
        assertEquals(ShizukuAction.NONE, ShizukuBridge.guide(ShizukuStep.READY).action)
    }

    @Test
    fun everyStepHasAClearTitleDetailAndActionLabel() {
        for (step in ShizukuStep.entries) {
            val g = ShizukuBridge.guide(step)
            assertTrue("$step title", g.title.isNotBlank())
            assertTrue("$step detail", g.detail.isNotBlank())
            assertTrue("$step action label", g.actionLabel.isNotBlank())
        }
    }

    @Test
    fun startingShizukuPointsAtTheShizukuApp() {
        val g = ShizukuBridge.guide(ShizukuStep.STOPPED)
        assertTrue(g.title.contains("Start Shizuku"))
        assertEquals("Open Shizuku", g.actionLabel)
        assertTrue("mentions the Start button", g.detail.contains("Start"))
        assertTrue("mentions the one-time pairing", g.detail.contains("Pairing"))
    }

    @Test
    fun declinedPermissionKeepsAllowActionAndExplainsTheWayBack() {
        val first = ShizukuBridge.guide(ShizukuStep.PERMISSION_NEEDED, denied = false)
        val denied = ShizukuBridge.guide(ShizukuStep.PERMISSION_NEEDED, denied = true)
        assertEquals(ShizukuAction.ALLOW, denied.action)
        assertNotEquals(denied.title, first.title)
        assertNotEquals(denied.actionLabel, first.actionLabel)
        assertNotEquals(denied.detail, first.detail)
        assertTrue("denied copy tells the rider to open Shizuku", denied.detail.contains("open Shizuku"))
    }

    @Test
    fun readyStepHasNothingLeftToDo() {
        val g = ShizukuBridge.guide(ShizukuStep.READY)
        assertEquals("Shizuku is ready", g.title)
        assertEquals(ShizukuAction.NONE, g.action)
        assertFalse("ready copy needs no denied hint", g.detail.contains("Try again"))
    }
}
