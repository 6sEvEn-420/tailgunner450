package com.tailgunner450.app

import com.tailgunner450.app.ui.ChromeAutoHide
import com.tailgunner450.app.ui.staggerDelayMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure motion helpers: scroll auto-hide thresholds and staggered entrance delays. */
class MotionTest {

    @Test
    fun autoHideIgnoresSmallJitterAndHidesOnDecisiveScrollDown() {
        val hide = ChromeAutoHide(threshold = 16f)
        hide.reset(0f)
        assertFalse(hide.onScroll(0f))
        assertFalse("10 px of finger jitter must keep the bar", hide.onScroll(10f))
        assertTrue("27 px down from the anchor hides the bar", hide.onScroll(27f))
        assertTrue("continued small jitter while hidden stays hidden", hide.onScroll(35f))
        assertFalse("a decisive scroll up reveals the bar again", hide.onScroll(10f))
        assertTrue(hide.onScroll(40f))
    }

    @Test
    fun autoHideResetsAtTheTopAndOnTabChange() {
        val hide = ChromeAutoHide()
        hide.reset(0f)
        assertTrue(hide.onScroll(220f))
        assertFalse("returning near the top always reveals chrome", hide.onScroll(1f))
        // A brand-new tab resets with the bar visible even when its remembered scroll is deep.
        hide.reset(500f)
        assertFalse(hide.onScroll(500f))
        assertFalse(hide.onScroll(505f))
        assertTrue(hide.onScroll(530f))
    }

    @Test
    fun staggerDelayIsBoundedAndLinear() {
        assertEquals(0, staggerDelayMs(0))
        assertEquals(26, staggerDelayMs(1))
        assertEquals(78, staggerDelayMs(3))
        assertEquals(234, staggerDelayMs(9))
        assertEquals(236, staggerDelayMs(10))
        assertEquals(236, staggerDelayMs(100))
        assertEquals(0, staggerDelayMs(-4))
    }
}
