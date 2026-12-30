package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

/**
 * Geometry of the round visor mask drawn over the in-app Dash preview. The circle must be
 * inscribed in the 526x300 stream frame (centre 263, 263, radius 263) so it touches the top,
 * left and right edges without overhanging and creating a clipped vertical edge.
 */
class PreviewGlassTest {

    @Test
    fun visorCircleIsInscribedInTheStreamFrame() {
        val cx = PreviewGlass.CX
        val cy = PreviewGlass.CY
        val r = PreviewGlass.R
        assertEquals(263f, cx, 0f)
        assertEquals(263f, cy, 0f)
        assertEquals(263f, r, 0f)
        assertEquals(526f, PreviewGlass.FRAME_W, 0f)
        assertEquals(300f, PreviewGlass.FRAME_H, 0f)
        // Tangent to left, right and top edges; no side is clipped into a straight chord.
        assertEquals(0f, cx - r, 0f)
        assertEquals(PreviewGlass.FRAME_W, cx + r, 0f)
        assertEquals(0f, cy - r, 0f)
        assertTrue(cy + r > PreviewGlass.FRAME_H)
    }

    @Test
    fun clippedMaskNeverOverhangsTheSideEdges() {
        val cx = PreviewGlass.CX
        val cy = PreviewGlass.CY
        val r = PreviewGlass.R
        val w = PreviewGlass.FRAME_W
        val h = PreviewGlass.FRAME_H
        // Full frame width is visible at the centre row.
        assertEquals(0f, cx - r, 0f)
        assertEquals(w, cx + r, 0f)
        // Every scanline below the top tangent stays inside the frame horizontally: no clipped
        // left/right chord exists. (The top row y=0 is the single tangent point.)
        for (y in 5..300 step 5) {
            val dy = y - cy
            val inside = r * r - dy * dy
            assertTrue("scanline $y must cross the glass", inside >= -0.01f)
            if (inside < 0f) continue
            val dx = sqrt(inside)
            assertTrue("scanline $y must not overhang the left edge", cx - dx >= -0.01f)
            assertTrue("scanline $y must not overhang the right edge", cx + dx <= w + 0.01f)
            assertTrue("scanline $y chord must be positive", (cx + dx) - (cx - dx) > 0f)
        }
        // The bottom row is almost full width (only the small bottom corners fall outside).
        val dyBottom = h - cy
        val dxBottom = sqrt(r * r - dyBottom * dyBottom)
        assertTrue((cx + dxBottom) - (cx - dxBottom) > w * 0.98f)
    }
}
