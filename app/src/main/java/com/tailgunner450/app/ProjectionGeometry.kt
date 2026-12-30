package com.tailgunner450.app

/**
 * Hidden-display, crop and gesture geometry for the Google Maps projection.
 *
 * Google Maps lays its landscape navigation UI out in 1600x760 dp at 140 dpi. The hidden display
 * renders that same logical layout at [SUPERSAMPLE]x size and density: 2400x1140 px at 210 dpi.
 * Maps draws the identical layout with 1.5x the pixels, the crop taken for the stream is 1.5x the
 * dash's 526x300 stream (789x450), and the renderer downscales that crop once to 526x300 with
 * bilinear filtering. The stream therefore carries a supersampled render instead of a harder-edged
 * 1:1 raster, which reads cleaner on the round glass.
 *
 * 1.5x was chosen over 2x/3x on purpose: 2.25x the pixels of the old 1600x760 display keeps the
 * hidden display's GPU/RAM/heat cost modest, and the downscale happens on the existing hardware
 * canvas draw so the stream path needs no extra CPU pass or buffers.
 *
 * Every constant that is also read by the Java helper (pinch geometry) is a compile-time `const`,
 * so the helper has no runtime dependency on this class.
 */
object ProjectionGeometry {
    /** Hidden-display render scale relative to the 1600x760 base layout and the 526x300 stream. */
    const val SUPERSAMPLE = 1.5f

    const val STREAM_W = DashMessages.FRAME_WIDTH
    const val STREAM_H = DashMessages.FRAME_HEIGHT

    // Hidden display: the 1600x760 @ 140 dpi Maps layout at 1.5x size and density. VW/VDPI and
    // VH/VDPI equal 1600/140 and 760/140, so Maps sees the same logical display it always did.
    const val VW = 2400
    const val VH = 1140
    const val VDPI = 210

    // Rider arrow position in the hidden frame (Maps' own landscape navigation layout), used to
    // place the crop. It sits at 50% across and 85% down the crop: the field-validated placement
    // with the arrow above the glass centre and the road ahead visible.
    const val ARROW_X = 0.7225f
    const val ARROW_Y = 0.93f

    // Stream crop on the hidden frame: 526x300 x 1.5 = 789x450, centred on the arrow
    // (round(2400*0.7225 - 789/2) = 1340, round(1140*0.93 - 450*0.85) = 678, clamped inside the
    // display). Maps' own ETA / Ask sheet stays in the bottom-left of the hidden display and never
    // enters the crop.
    const val CROP_W = 789
    const val CROP_H = 450
    const val CROP_LEFT = 1340
    const val CROP_TOP = 678
    const val CROP_RIGHT = CROP_LEFT + CROP_W
    const val CROP_BOTTOM = CROP_TOP + CROP_H

    // Google Maps' right-hand button column: the top button is the compass, a white disc centred
    // near (1558, 472) at 1600x760 -> (2337, 708) here. In 3D heading-up live view it draws the
    // red/grey needle; in 2D north-up / route overview it draws a dark "N" below the pointer.
    const val COMPASS_X = 2337
    const val COMPASS_Y = 708
    // 49x55 window around the compass button (the old 33x37 window x 1.5): covers the rim probes
    // and the "N" scan below.
    const val COMPASS_SCAN_HALF_W = 24
    const val COMPASS_SCAN_HALF_H = 27
    const val COMPASS_SCAN_X = COMPASS_X - COMPASS_SCAN_HALF_W
    const val COMPASS_SCAN_Y = COMPASS_Y - COMPASS_SCAN_HALF_H
    const val COMPASS_SCAN_W = 49
    const val COMPASS_SCAN_H = 55
    // The dark-"N" scan inside the window: the old 1600x760 region x 4..28, y 18..34 relative to
    // the 33x37 window, x 1.5 and re-based on the scaled window origin.
    const val COMPASS_N_LEFT = 6
    const val COMPASS_N_TOP = 27
    const val COMPASS_N_RIGHT = 42
    const val COMPASS_N_BOTTOM = 51
    // Dark neutral pixels needed to call the compass "N" (20 at 1600x760, scaled with the scan
    // window area so a heading-up needle cannot trip it).
    const val COMPASS_DARK_N = 45

    // Rim probes relative to (COMPASS_SCAN_X, COMPASS_SCAN_Y): the six points checked for a white
    // disc, as (x, y) pairs. Old 1600x760 tile (0,10, 32,10, 0,26, 32,26, 16,0, 16,36) x 1.5,
    // sitting on the rim of the scaled compass button.
    val COMPASS_RIM_TILE = intArrayOf(0, 15, 48, 15, 0, 39, 48, 39, 24, 0, 24, 54)

    // Fixed two-finger pinch on the hidden display for stick zoom: the old (1156, 590) spot with
    // 60..150 finger travel x 1.5. It sits on the cropped map area and both fingers stay clear of
    // the display edges (885 -/+ 225 is inside 0..1140).
    const val ZOOM_X = 1734
    const val ZOOM_Y = 885
    const val ZOOM_NEAR = 90
    const val ZOOM_FAR = 225
}
