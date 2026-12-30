package com.tailgunner450.app

/**
 * Round visor mask for the in-app Dash preview. The 526x300 stream frame is clipped to the
 * largest circle that fits inside it: centre (263, 263), radius 263, tangent to the top, left and
 * right frame edges. Nothing overhangs the left edge, so the preview never shows a straight
 * vertical cut; the lower arc is bounded by the frame bottom exactly like the stream frame.
 */
internal object PreviewGlass {
    const val FRAME_W = 526f
    const val FRAME_H = 300f
    const val CX = 263f
    const val CY = 263f
    const val R = 263f
}
