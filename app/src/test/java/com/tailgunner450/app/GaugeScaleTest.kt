package com.tailgunner450.app

import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.GaugeScale
import com.tailgunner450.app.ui.metricArcDiameterDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The instrument dials must fill across the dash's real hardware range, not a fake one. */
class GaugeScaleTest {

    @Test
    fun gaugesUseTheDocumentedUiOnlyHardwareRanges() {
        assertEquals(6f, GaugeScale.FPS_MAX, 0f)
        assertEquals(400f, GaugeScale.BITRATE_MAX_KBPS, 0f)
        assertEquals(55f, GaugeScale.THERMAL_MAX_C, 0f)
        assertEquals(0f, GaugeScale.fraction(0f, GaugeScale.FPS_MAX), 0f)
        assertEquals(2f / 3f, GaugeScale.fraction(4f, GaugeScale.FPS_MAX), 0.0001f)
        assertEquals(1f, GaugeScale.fraction(6f, GaugeScale.FPS_MAX), 0f)
        assertEquals(0.8f, GaugeScale.fraction(320f, GaugeScale.BITRATE_MAX_KBPS), 0.0001f)
        assertEquals(0.95f, GaugeScale.fraction(380f, GaugeScale.BITRATE_MAX_KBPS), 0.0001f)
        assertEquals(1f, GaugeScale.fraction(400f, GaugeScale.BITRATE_MAX_KBPS), 0f)
        // Live readings can overshoot briefly; a dial never exceeds a full ring.
        assertEquals(1f, GaugeScale.fraction(9999f, GaugeScale.BITRATE_MAX_KBPS), 0f)
        assertEquals(0f, GaugeScale.fraction(-3f, GaugeScale.FPS_MAX), 0f)
        assertEquals(0f, GaugeScale.fraction(10f, 0f), 0f)
        assertEquals(0f, GaugeScale.fraction(Float.NaN, 6f), 0f)
    }

    @Test
    fun arcDiameterGrowsWithFontScaleWithinASafeCap() {
        assertEquals(42f, metricArcDiameterDp(42.dp, 0.8f).value, 0.001f)
        assertEquals(42f, metricArcDiameterDp(42.dp, 1f).value, 0.001f)
        assertEquals(50.4f, metricArcDiameterDp(42.dp, 1.2f).value, 0.001f)
        assertEquals(56.7f, metricArcDiameterDp(42.dp, 1.35f).value, 0.001f)
        assertEquals(56.7f, metricArcDiameterDp(42.dp, 2f).value, 0.001f)
    }

    @Test
    fun everyConfiguredStreamPresetFitsInsideTheGaugeScales() {
        for (mode in StreamMode.entries) {
            assertTrue("${mode.name} fps exceeds UI gauge max", mode.fps <= GaugeScale.FPS_MAX)
            assertTrue(
                "${mode.name} bitrate exceeds UI gauge max",
                mode.bitrate / 1000f <= GaugeScale.BITRATE_MAX_KBPS
            )
        }
    }
}
