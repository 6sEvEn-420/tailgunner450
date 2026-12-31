package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Blue Hour's "Optical Gyroid" still artwork from the theme film's lossless poster:
 * `bluehour_stage.png` (1052x600), `bluehour_card.png` (448x448) and
 * `bluehour_mark.png` (192x192 circular roundel). The 16-second film is `theme_bluehour.mp4`
 * (see [ThemeVideo]); these PNGs are the non-animated / poster path.
 */
object BlueHourStudioArt {
    const val STAGE_WIDTH = 1052
    const val STAGE_HEIGHT = 600
    const val CARD_SIZE = 448
    const val MARK_SIZE = 192

    private const val RES_PREFIX = "com/tailgunner450/app/"
    private const val STAGE_RESOURCE = RES_PREFIX + "bluehour_stage.png"
    private const val CARD_RESOURCE = RES_PREFIX + "bluehour_card.png"
    private const val MARK_RESOURCE = RES_PREFIX + "bluehour_mark.png"

    private fun decode(resource: String, label: String): Bitmap {
        val stream = BlueHourStudioArt::class.java.classLoader?.getResourceAsStream(resource)
            ?: error("$label resource is missing: $resource")
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = stream.use { BitmapFactory.decodeStream(it, null, options) }
        return requireNotNull(bitmap) { "$label could not be decoded" }
    }

    val stageBitmap: Bitmap by lazy { decode(STAGE_RESOURCE, "Blue Hour stage") }
    val cardBitmap: Bitmap by lazy { decode(CARD_RESOURCE, "Blue Hour card") }
    val markBitmap: Bitmap by lazy { decode(MARK_RESOURCE, "Blue Hour mark") }

    val stageImage: ImageBitmap by lazy { stageBitmap.asImageBitmap() }
    val cardImage: ImageBitmap by lazy { cardBitmap.asImageBitmap() }
    val markImage: ImageBitmap by lazy { markBitmap.asImageBitmap() }
}
