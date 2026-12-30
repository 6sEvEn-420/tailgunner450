package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Decisions behind the Google Maps Layers accessibility shortcut (no Android UI needed). */
class MapsLayersPlanTest {

    @Test
    fun labelsMatchEitherFieldTrimmedAndCaseInsensitive() {
        assertTrue(LayersLabels.matches(" Layers ", null, LayersLabels.LAYERS))
        assertTrue(LayersLabels.matches(null, "traffic", LayersLabels.TRAFFIC))
        assertTrue(LayersLabels.matches("", "  Raised Buildings ", LayersLabels.BUILDINGS))
        assertTrue(LayersLabels.matches("Close menu", "Close", LayersLabels.CLOSE_MENU))
        assertFalse(LayersLabels.matches("Map layers", "Layers of the map", LayersLabels.LAYERS))
        assertFalse(LayersLabels.matches("Traffic layer", null, LayersLabels.TRAFFIC))
        assertFalse(LayersLabels.matches(null, null, LayersLabels.BUILDINGS))
    }

    @Test
    fun menuOpenIsTrueForAnyMenuNodeAndBothTogglesNeedBothNodes() {
        assertFalse(LayersSnapshot().menuOpen)
        assertFalse(LayersSnapshot(layersButton = true).menuOpen)
        assertTrue(LayersSnapshot(closeMenu = true).menuOpen)
        assertTrue(LayersSnapshot(traffic = true).menuOpen)
        assertTrue(LayersSnapshot(buildings = false).menuOpen)

        assertFalse(LayersSnapshot(traffic = true).togglesPresent)
        assertFalse(LayersSnapshot(buildings = true, closeMenu = true).togglesPresent)
        assertTrue(LayersSnapshot(traffic = false, buildings = true).togglesPresent)
    }

    @Test
    fun browseScreenOpensMenuAndAnythingElseWaits() {
        assertEquals(LayersStep.OPEN_MENU, LayersPlan.choose(LayersSnapshot(layersButton = true)))
        assertEquals(LayersStep.WAIT, LayersPlan.choose(LayersSnapshot()))
        assertEquals(LayersStep.WAIT, LayersPlan.choose(LayersSnapshot(mapsVisible = true, hasContent = true)))
    }

    @Test
    fun bothTogglesOnClosesTheMenu() {
        val s = LayersSnapshot(traffic = true, buildings = true, closeMenu = true)
        assertEquals(LayersStep.CLOSE_MENU, LayersPlan.choose(s))
    }

    @Test
    fun trafficIsSwitchedBeforeRaisedBuildings() {
        val bothOff = LayersSnapshot(traffic = false, buildings = false, closeMenu = true)
        assertEquals(LayersStep.TAP_TRAFFIC, LayersPlan.choose(bothOff))

        val trafficOn = LayersSnapshot(traffic = true, buildings = false, closeMenu = true)
        assertEquals(LayersStep.TAP_BUILDINGS, LayersPlan.choose(trafficOn))

        val buildingsOn = LayersSnapshot(traffic = false, buildings = true, closeMenu = true)
        assertEquals(LayersStep.TAP_TRAFFIC, LayersPlan.choose(buildingsOn))
    }

    @Test
    fun menuOpenTakesPrecedenceAndCloseButtonIsNotRequiredToFinish() {
        // Both check-boxes readable and on: close even if "Close menu" has not been found yet
        // (the service falls back to Back), and never re-open the menu while it is already up.
        val open = LayersSnapshot(layersButton = true, traffic = true, buildings = true)
        assertEquals(LayersStep.CLOSE_MENU, LayersPlan.choose(open))

        // One toggle missing: fail without tapping the one that is present.
        val partial = LayersSnapshot(layersButton = true, traffic = false, closeMenu = true)
        assertEquals(LayersStep.FAIL_MISSING_TOGGLES, LayersPlan.choose(partial))
    }

    @Test
    fun unexpectedMenuLayoutIsNeverTappedBlindly() {
        val closeOnly = LayersSnapshot(closeMenu = true)
        assertEquals(LayersStep.FAIL_MISSING_TOGGLES, LayersPlan.choose(closeOnly))

        val onlyTraffic = LayersSnapshot(traffic = false, closeMenu = true)
        assertEquals(LayersStep.FAIL_MISSING_TOGGLES, LayersPlan.choose(onlyTraffic))

        val onlyBuildings = LayersSnapshot(buildings = true, closeMenu = true)
        assertEquals(LayersStep.FAIL_MISSING_TOGGLES, LayersPlan.choose(onlyBuildings))
    }

    @Test
    fun successMessageSaysWhatWasChangedAndWhatWasAlreadyOn() {
        assertEquals(
            "Traffic switched on, Raised buildings switched on",
            LayersPlan.successMessage(trafficWasOn = false, buildingsWasOn = false)
        )
        assertEquals(
            "Traffic already on, Raised buildings switched on",
            LayersPlan.successMessage(trafficWasOn = true, buildingsWasOn = false)
        )
        assertEquals(
            "Traffic switched on, Raised buildings already on",
            LayersPlan.successMessage(trafficWasOn = false, buildingsWasOn = true)
        )
        assertEquals(
            "Traffic already on, Raised buildings already on",
            LayersPlan.successMessage(trafficWasOn = true, buildingsWasOn = true)
        )
    }

    @Test
    fun resultProtocolRoundTripsAndOnlyOkIsSuccess() {
        val message = LayersPlan.successMessage(trafficWasOn = false, buildingsWasOn = true)
        val raw = LayersResult.ok(message)
        assertTrue(raw.startsWith("ok:"))
        assertTrue(LayersResult.isOk(raw))
        assertEquals(message, LayersResult.message(raw))

        assertFalse(LayersResult.isOk(LayersResult.UNAVAILABLE))
        assertFalse(LayersResult.isOk(LayersResult.BUSY))
        assertFalse(LayersResult.isOk(LayersResult.CANCELLED))
        assertFalse(LayersResult.isOk(LayersResult.NOT_BROWSING))
        assertFalse(LayersResult.isOk("error: could not confirm both layers"))
        assertFalse(LayersResult.isOk(null))
        assertEquals(
            "error: could not confirm both layers",
            LayersResult.message("error: could not confirm both layers")
        )
    }

    @Test
    fun nonOkStatusesAreDistinct() {
        val statuses = listOf(
            LayersResult.UNAVAILABLE,
            LayersResult.BUSY,
            LayersResult.CANCELLED,
            LayersResult.NOT_BROWSING
        )
        assertEquals(statuses.size, statuses.toSet().size)
        for (s in statuses) {
            assertNotEquals(LayersResult.OK_PREFIX, s)
            assertFalse(s.startsWith(LayersResult.OK_PREFIX))
        }
    }
}
