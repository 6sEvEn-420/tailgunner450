package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap

/**
 * Compatibility wrapper for the eleven bundled theme films. The shared [DashVideoDecoder] also
 * powers rider-imported wallpaper videos; theme films keep their exact raw-resource source and
 * log tag.
 */
internal class ThemeVideoDashDecoder(
    context: Context,
    val themeId: String
) {
    private val decoder = DashVideoDecoder(
        source = DashVideoDecoder.VideoSource.Raw(context.applicationContext, ThemeVideo.rawRes(themeId)),
        tag = ThemeVideo.TAG
    )

    fun frameAt(phaseSeconds: Float): Bitmap? = decoder.frameAt(phaseSeconds)

    fun release() = decoder.release()
}
