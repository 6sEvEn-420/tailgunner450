package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * Hidden-display geometry for the 1.5x supersampled Google Maps projection. These checks pin the
 * relationships between the hidden display, the stream crop, the compass scan and the injected
 * pinch, so a future size or density change cannot silently leave the crop or a gesture pointing at
 * the wrong spot.
 */
class ProjectionGeometryTest {

    @Test
    fun hiddenDisplayKeepsTheMapsLogicalLayoutAtOneAndAHalfX() {
        // 1600x760 px at 140 dpi and 2400x1140 px at 210 dpi describe the same logical display:
        // Maps lays out identically, only its raster density is 1.5x higher.
        assertEquals(1.5f, ProjectionGeometry.SUPERSAMPLE, 0f)
        assertEquals(1600 * ProjectionGeometry.VDPI, ProjectionGeometry.VW * 140)
        assertEquals(760 * ProjectionGeometry.VDPI, ProjectionGeometry.VH * 140)
        assertEquals(2400, ProjectionGeometry.VW)
        assertEquals(1140, ProjectionGeometry.VH)
        assertEquals(210, ProjectionGeometry.VDPI)
        // The output stream stays exactly the dash's 526x300.
        assertEquals(526, ProjectionGeometry.STREAM_W)
        assertEquals(300, ProjectionGeometry.STREAM_H)
    }

    @Test
    fun cropIsOnePointFiveTimesTheStreamAndCentredOnTheArrow() {
        assertEquals(
            (ProjectionGeometry.STREAM_W * ProjectionGeometry.SUPERSAMPLE).roundToInt(),
            ProjectionGeometry.CROP_W
        )
        assertEquals(
            (ProjectionGeometry.STREAM_H * ProjectionGeometry.SUPERSAMPLE).roundToInt(),
            ProjectionGeometry.CROP_H
        )
        val expectedLeft = Math.round(ProjectionGeometry.VW * ProjectionGeometry.ARROW_X - ProjectionGeometry.CROP_W / 2f)
        val expectedTop = Math.round(ProjectionGeometry.VH * ProjectionGeometry.ARROW_Y - ProjectionGeometry.CROP_H * 0.85f)
        assertEquals(expectedLeft, ProjectionGeometry.CROP_LEFT)
        assertEquals(expectedTop, ProjectionGeometry.CROP_TOP)
        assertEquals(ProjectionGeometry.CROP_LEFT + ProjectionGeometry.CROP_W, ProjectionGeometry.CROP_RIGHT)
        assertEquals(ProjectionGeometry.CROP_TOP + ProjectionGeometry.CROP_H, ProjectionGeometry.CROP_BOTTOM)
        assertTrue(ProjectionGeometry.CROP_LEFT >= 0 && ProjectionGeometry.CROP_RIGHT <= ProjectionGeometry.VW)
        assertTrue(ProjectionGeometry.CROP_TOP >= 0 && ProjectionGeometry.CROP_BOTTOM <= ProjectionGeometry.VH)
        // After the downscale the rider arrow still lands at 50% across and 85% down the stream.
        val arrowInCropX = ProjectionGeometry.VW * ProjectionGeometry.ARROW_X - ProjectionGeometry.CROP_LEFT
        val arrowInCropY = ProjectionGeometry.VH * ProjectionGeometry.ARROW_Y - ProjectionGeometry.CROP_TOP
        assertEquals(0.50f, arrowInCropX / ProjectionGeometry.CROP_W, 0.002f)
        assertEquals(0.85f, arrowInCropY / ProjectionGeometry.CROP_H, 0.002f)
    }

    @Test
    fun compassScanIsTheScaledCompassButtonInsideTheDisplay() {
        // Old 1600x760 landmark (1558, 472) x 1.5.
        assertEquals(2337, ProjectionGeometry.COMPASS_X)
        assertEquals(708, ProjectionGeometry.COMPASS_Y)
        assertEquals(ProjectionGeometry.COMPASS_SCAN_W / 2, ProjectionGeometry.COMPASS_SCAN_HALF_W)
        assertEquals(ProjectionGeometry.COMPASS_SCAN_H / 2, ProjectionGeometry.COMPASS_SCAN_HALF_H)
        // Scan window is centred on the compass button and inside the hidden display.
        assertEquals(ProjectionGeometry.COMPASS_X - ProjectionGeometry.COMPASS_SCAN_HALF_W, ProjectionGeometry.COMPASS_SCAN_X)
        assertEquals(ProjectionGeometry.COMPASS_Y - ProjectionGeometry.COMPASS_SCAN_HALF_H, ProjectionGeometry.COMPASS_SCAN_Y)
        assertTrue(ProjectionGeometry.COMPASS_SCAN_X >= 0 && ProjectionGeometry.COMPASS_SCAN_Y >= 0)
        assertTrue(ProjectionGeometry.COMPASS_SCAN_X + ProjectionGeometry.COMPASS_SCAN_W <= ProjectionGeometry.VW)
        assertTrue(ProjectionGeometry.COMPASS_SCAN_Y + ProjectionGeometry.COMPASS_SCAN_H <= ProjectionGeometry.VH)
        // The old 33x37 window x 1.5 (rounded to whole pixels).
        assertEquals(50, Math.round(33 * ProjectionGeometry.SUPERSAMPLE))
        assertEquals(56, Math.round(37 * ProjectionGeometry.SUPERSAMPLE))
        assertTrue(ProjectionGeometry.COMPASS_SCAN_W in 49..50)
        assertTrue(ProjectionGeometry.COMPASS_SCAN_H in 55..56)
        // Six rim probes, all inside the window and on the scaled compass rim (~18 px * 1.5 = 27).
        val tile = ProjectionGeometry.COMPASS_RIM_TILE
        assertEquals(12, tile.size)
        for (i in tile.indices step 2) {
            val x = tile[i]
            val y = tile[i + 1]
            assertTrue("probe ($x,$y) outside scan window", x in 0 until ProjectionGeometry.COMPASS_SCAN_W && y in 0 until ProjectionGeometry.COMPASS_SCAN_H)
            val r = hypot((x - ProjectionGeometry.COMPASS_SCAN_HALF_W).toDouble(), (y - ProjectionGeometry.COMPASS_SCAN_HALF_H).toDouble())
            assertTrue("probe ($x,$y) radius $r off the scaled rim", r in 26.0..28.5)
        }
        // The dark-"N" scan region is the old 25x17 region inside the window x 1.5: x 4..28,
        // y 18..34 -> x 6..42, y 27..51, inside the window like the old one.
        assertEquals(6, ProjectionGeometry.COMPASS_N_LEFT)
        assertEquals(27, ProjectionGeometry.COMPASS_N_TOP)
        assertEquals(42, ProjectionGeometry.COMPASS_N_RIGHT)
        assertEquals(51, ProjectionGeometry.COMPASS_N_BOTTOM)
        assertTrue(ProjectionGeometry.COMPASS_N_LEFT >= 0 && ProjectionGeometry.COMPASS_N_RIGHT < ProjectionGeometry.COMPASS_SCAN_W)
        assertTrue(ProjectionGeometry.COMPASS_N_TOP >= 0 && ProjectionGeometry.COMPASS_N_BOTTOM < ProjectionGeometry.COMPASS_SCAN_H)
        assertTrue(ProjectionGeometry.COMPASS_N_TOP >= ProjectionGeometry.COMPASS_SCAN_HALF_H) // lower half only
        val nArea = (ProjectionGeometry.COMPASS_N_RIGHT - ProjectionGeometry.COMPASS_N_LEFT + 1) *
            (ProjectionGeometry.COMPASS_N_BOTTOM - ProjectionGeometry.COMPASS_N_TOP + 1)
        assertEquals(20 * 2.25, ProjectionGeometry.COMPASS_DARK_N.toDouble(), 3.0) // old threshold 20 scaled with the area
        assertTrue(nArea in 900..940) // old 25x17 = 425 px, x ~2.2
    }

    @Test
    fun pinchIsTheScaledSpotOnTheCropAndFitsInsideTheDisplay() {
        // Old 1600x760 pinch (1156, 590) and travel 60..150 x 1.5.
        assertEquals(1734, ProjectionGeometry.ZOOM_X)
        assertEquals(885, ProjectionGeometry.ZOOM_Y)
        assertEquals(90, ProjectionGeometry.ZOOM_NEAR)
        assertEquals(225, ProjectionGeometry.ZOOM_FAR)
        assertEquals(60, ProjectionGeometry.ZOOM_NEAR * 2 / 3)
        assertEquals(150, ProjectionGeometry.ZOOM_FAR * 2 / 3)
        // Same spot inside the crop as before (old offset 460, 138 on the 526x300 crop, x1.5).
        assertEquals(394.0, (ProjectionGeometry.ZOOM_X - ProjectionGeometry.CROP_LEFT).toDouble(), 1.0)
        assertEquals(207.0, (ProjectionGeometry.ZOOM_Y - ProjectionGeometry.CROP_TOP).toDouble(), 1.0)
        assertTrue(ProjectionGeometry.ZOOM_X in 0 until ProjectionGeometry.VW)
        assertTrue(ProjectionGeometry.ZOOM_Y - ProjectionGeometry.ZOOM_FAR >= 0)
        assertTrue(ProjectionGeometry.ZOOM_Y + ProjectionGeometry.ZOOM_FAR < ProjectionGeometry.VH)
    }
}
