package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure timing and geometry for the volume-mode pill (VolumePillCore / VolumePillLayout):
 * - Enter opens the expanded hint for HINT_MS, eases back to the resting width over CONTRACT_MS
 *   and then stays visible for as long as Volume mode is active;
 * - Adjust ends any hint at once, reads "level/max" for ADJUST_MS with a gentle pulse;
 * - Hint pulses once for PULSE_MS; Exit fades over FADE_MS and then draws nothing;
 * - clock jumps backwards never throw, divide by zero or hide a fresh state;
 * - widths are content driven from the tracked VOLUME word, not a hardcoded rest width.
 */
class VolumePillTest {
    private val t0 = 1_796_000_000_000L

    @Test
    fun enterOpensExpandedHintThenContractsToRest() {
        val s = VolumePillCore.enter(VolumePillState(), t0, 7, 16)
        assertTrue(s.active)
        assertEquals(7, s.level)
        assertEquals(16, s.max)
        assertEquals(0L, s.exitedAtMs)

        val open = VolumePillCore.visual(s, t0)!!
        assertEquals(0f, open.contraction, 0.0001f)
        assertEquals(0f, open.pulse, 0.0001f)
        assertEquals(1f, open.alpha, 0.0001f)
        assertFalse(open.readout)

        // Still fully expanded right up to the last CONTRACT_MS of the hint...
        val stillOpen = VolumePillCore.visual(s, t0 + VolumePillCore.HINT_MS - VolumePillCore.CONTRACT_MS)!!
        assertEquals(0f, stillOpen.contraction, 0.0001f)
        // ...eases halfway at the midpoint (easeOutCubic(0.5) = 0.875)...
        val mid = VolumePillCore.visual(s, t0 + VolumePillCore.HINT_MS - VolumePillCore.CONTRACT_MS / 2)!!
        assertEquals(0.875f, mid.contraction, 0.0001f)
        // ...and rests from HINT_MS on, staying visible.
        val rest = VolumePillCore.visual(s, t0 + VolumePillCore.HINT_MS)!!
        assertEquals(1f, rest.contraction, 0.0001f)
        assertNotNull(VolumePillCore.visual(s, t0 + 60_000L))
    }

    @Test
    fun adjustShowsReadoutEndsHintImmediatelyAndExpires() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 6, 16)
        val adjusted = VolumePillCore.adjust(entered, t0 + 100L, true, 7, 16)
        val atPress = VolumePillCore.visual(adjusted, t0 + 100L)!!
        assertTrue(atPress.readout)
        assertEquals(7, atPress.level)
        assertEquals(16, atPress.max)
        assertEquals(1f, atPress.contraction, 0.0001f) // entry hint ends at once
        assertEquals(VolumePillCore.PULSE_ADJUST, atPress.pulse, 0.0001f)

        val halfway = VolumePillCore.visual(adjusted, t0 + 100L + VolumePillCore.ADJUST_MS / 2)!!
        assertTrue(halfway.readout)
        assertEquals(VolumePillCore.PULSE_ADJUST / 2f, halfway.pulse, 0.0001f)

        val expired = VolumePillCore.visual(adjusted, t0 + 100L + VolumePillCore.ADJUST_MS)!!
        assertFalse(expired.readout)
        assertEquals(0f, expired.pulse, 0.0001f)
        assertEquals(7, expired.level)
    }

    @Test
    fun adjustOutsideVolumeModeIsIgnored() {
        val idle = VolumePillState()
        assertSame(idle, VolumePillCore.adjust(idle, t0, true, 9, 16))
        assertSame(idle, VolumePillCore.hint(idle, t0))
        assertSame(idle, VolumePillCore.exit(idle, t0))
        assertNull(VolumePillCore.visual(idle, t0))
    }

    @Test
    fun failedAdjustEndsHintAndKeepsTheRealLevel() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 6, 16)
        val fromHint = VolumePillCore.adjust(entered, t0 + 200L, false, 0, 0)
        val v = VolumePillCore.visual(fromHint, t0 + 200L)!!
        assertFalse(v.readout)
        assertEquals(1f, v.contraction, 0.0001f)
        assertEquals(0f, v.pulse, 0.0001f)
        assertEquals(6, v.level)
        assertEquals(16, v.max)

        // A failed step with a valid fresh reading keeps the new reading instead of 0/0.
        val reading = VolumePillCore.adjust(entered, t0 + 300L, false, 5, 16)
        assertEquals(5, reading.level)
        assertEquals(16, reading.max)

        // Failure during a visible readout drops the readout and keeps the last level.
        val adjusted = VolumePillCore.adjust(entered, t0 + 400L, true, 8, 16)
        val failed = VolumePillCore.adjust(adjusted, t0 + 500L, false, 0, 0)
        val after = VolumePillCore.visual(failed, t0 + 500L)!!
        assertFalse(after.readout)
        assertEquals(8, after.level)
    }

    @Test
    fun hintPulsesOnceAndDecays() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 7, 16)
        val hinted = VolumePillCore.hint(entered, t0 + 500L)
        val start = VolumePillCore.visual(hinted, t0 + 500L)!!
        assertEquals(VolumePillCore.PULSE_HINT, start.pulse, 0.0001f)
        assertEquals(0f, start.contraction, 0.0001f) // still expanded, hint untouched
        val half = VolumePillCore.visual(hinted, t0 + 500L + VolumePillCore.PULSE_MS / 2)!!
        assertEquals(VolumePillCore.PULSE_HINT / 2f, half.pulse, 0.0001f)
        val done = VolumePillCore.visual(hinted, t0 + 500L + VolumePillCore.PULSE_MS)!!
        assertEquals(0f, done.pulse, 0.0001f)
        assertEquals(0f, done.contraction, 0.0001f)
    }

    @Test
    fun exitFadesOutThenDrawsNothing() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 7, 16)
        val exited = VolumePillCore.exit(entered, t0 + 1_000L)
        assertFalse(exited.active)
        val start = VolumePillCore.visual(exited, t0 + 1_000L)!!
        assertEquals(1f, start.alpha, 0.0001f)
        // The entry hint is still open at t0+1000, so the pill fades at its expanded width.
        assertEquals(0f, start.contraction, 0.0001f)
        assertFalse(start.readout)
        assertEquals(0f, start.pulse, 0.0001f)
        val half = VolumePillCore.visual(exited, t0 + 1_000L + VolumePillCore.FADE_MS / 2)!!
        assertEquals(0.5f, half.alpha, 0.0001f)
        assertEquals(0f, half.contraction, 0.0001f)
        assertNull(VolumePillCore.visual(exited, t0 + 1_000L + VolumePillCore.FADE_MS))
        // Exiting again does not restart the fade.
        assertSame(exited, VolumePillCore.exit(exited, t0 + 1_050L))

        // After the hint has ended, the exit fade starts from the resting width.
        val restExit = VolumePillCore.exit(entered, t0 + VolumePillCore.HINT_MS + 100L)
        assertEquals(1f, VolumePillCore.visual(restExit, t0 + VolumePillCore.HINT_MS + 100L)!!.contraction, 0.0001f)

        // Exiting mid-contraction keeps easing (or holding) that width while it fades.
        val exitingMid = VolumePillCore.exit(entered, t0 + VolumePillCore.HINT_MS - VolumePillCore.CONTRACT_MS / 2)
        val mid = VolumePillCore.visual(exitingMid, t0 + VolumePillCore.HINT_MS - VolumePillCore.CONTRACT_MS / 2)!!
        assertEquals(0.875f, mid.contraction, 0.0001f)
    }

    @Test
    fun exitFromAdjustDropsReadoutAndPulse() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 7, 16)
        val adjusted = VolumePillCore.adjust(entered, t0 + 100L, true, 8, 16)
        val exited = VolumePillCore.exit(adjusted, t0 + 200L)
        val v = VolumePillCore.visual(exited, t0 + 200L)!!
        assertFalse(v.readout)
        assertEquals(0f, v.pulse, 0.0001f)
        assertEquals(8, v.level)
    }

    @Test
    fun clockJumpingBackwardsStaysSane() {
        val entered = VolumePillCore.enter(VolumePillState(), t0, 7, 16)
        val backBeforeEnter = VolumePillCore.visual(entered, t0 - 5_000L)
        assertNotNull(backBeforeEnter)
        assertEquals(0f, backBeforeEnter!!.contraction, 0.0001f)

        val hinted = VolumePillCore.hint(entered, t0)
        assertEquals(VolumePillCore.PULSE_HINT, VolumePillCore.visual(hinted, t0 - 1_000L)!!.pulse, 0.0001f)

        val adjusted = VolumePillCore.adjust(entered, t0, true, 8, 16)
        val past = VolumePillCore.visual(adjusted, t0 - 1_000L)!!
        assertTrue(past.readout)
        assertEquals(VolumePillCore.PULSE_ADJUST, past.pulse, 0.0001f)

        val exited = VolumePillCore.exit(entered, t0)
        val notYet = VolumePillCore.visual(exited, t0 - 500L)
        assertNotNull(notYet)
        assertEquals(1f, notYet!!.alpha, 0.0001f)
    }

    @Test
    fun widthsAreContentDrivenFromTheTrackedWord() {
        // 11 + 14 + 7 + max(52, word) + 10 + 46 + 12
        assertEquals(152f, VolumePillLayout.restWidth(47f), 0.001f)
        assertEquals(160f, VolumePillLayout.restWidth(60f), 0.001f)
        // 11 + 14 + 7 + 47 + 14 + 87 + 12
        val expanded = VolumePillLayout.hintWidth(47f, 87f)
        assertEquals(192f, expanded, 0.001f)
        assertEquals(expanded, VolumePillLayout.width(0f, 47f, 87f), 0.001f)
        assertEquals(152f, VolumePillLayout.width(1f, 47f, 87f), 0.001f)
        assertEquals(172f, VolumePillLayout.width(0.5f, 47f, 87f), 0.001f)
        // Out-of-range contractions clamp (0 = expanded, 1 = rest).
        assertEquals(expanded, VolumePillLayout.width(-2f, 47f, 87f), 0.001f)
        assertEquals(152f, VolumePillLayout.width(2f, 47f, 87f), 0.001f)
        assertTrue(VolumePillLayout.NAV_BOTTOM < VolumePillLayout.NOW_PLAYING_BOTTOM)
        assertTrue(VolumePillLayout.NOW_PLAYING_BOTTOM < VolumePillLayout.HOME_BOTTOM)
    }
}
