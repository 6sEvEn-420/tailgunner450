package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Blue Hour's original "Twilight Blue - Twilight Wing" artwork. Replaces the earlier
 * photographic Twilight Blue source assets with a bespoke procedural editorial studio render
 * (`bluehour_stage.webp`, 1052x600), a focal 448x448 card crop (`bluehour_card.webp`) and a
 * circular 192x192 hero/app roundel (`bluehour_mark.webp`). All three are original renders from
 * `design/theme-studios/bluehour.html` and covered by the MIT licence.
 *
 * The WebP files ship as Android classpath resources and are streamed into BitmapFactory on first
 * use: one decode per bitmap, shared between the ride canvas and Compose.
 */
object BlueHourStudioArt {
    const val STAGE_WIDTH = 1052
    const val STAGE_HEIGHT = 600
    const val CARD_SIZE = 448
    const val MARK_SIZE = 192

    private const val RES_PREFIX = "com/tailgunner450/app/"
    private const val STAGE_RESOURCE = RES_PREFIX + "bluehour_stage.webp"
    private const val CARD_RESOURCE = RES_PREFIX + "bluehour_card.webp"
    private const val MARK_RESOURCE = RES_PREFIX + "bluehour_mark.webp"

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
