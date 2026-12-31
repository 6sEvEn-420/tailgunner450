package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Crisp 448x448 lossless PNG card previews for the nine Guerrilla 450 theme films. Each PNG is a
 * focal crop of that theme's lossless poster frame, decoded lazily once when its card scrolls
 * near the viewport and released when the app is hidden.
 */
object ThemeStudioCardArt {
    const val SIZE = 448

    private const val RESOURCE_PREFIX = "com/tailgunner450/app/"

    private fun indexOf(id: String): Int = when (id) {
        "cobaltcrest" -> 0
        "waspseason" -> 1
        "playanoir" -> 2
        "gildedember" -> 3
        "bronzepatina" -> 4
        "ashfall" -> 5
        "acidcanopy" -> 6
        "scarletapex" -> 7
        "apexnoir" -> 8
        else -> -1
    }

    private val previews = arrayOfNulls<ImageBitmap>(9)

    @Volatile
    private var readyMask = 0

    internal val decodedCount: Int get() = Integer.bitCount(readyMask)

    fun peek(id: String): ImageBitmap? {
        val index = indexOf(id)
        if (index < 0 || (readyMask shr index) and 1 == 0) return null
        return previews[index]
    }

    fun release() {
        synchronized(this) {
            previews.fill(null)
            readyMask = 0
        }
    }

    fun image(id: String): ImageBitmap {
        val index = indexOf(id)
        require(index >= 0) { "No studio card preview for theme: $id" }
        if ((readyMask shr index) and 1 != 0) {
            previews[index]?.let { return it }
        }
        synchronized(this) {
            previews[index]?.let { return it }
            val resource = "$RESOURCE_PREFIX${id}_card.png"
            val stream = ThemeStudioCardArt::class.java.classLoader?.getResourceAsStream(resource)
                ?: error("$id card preview resource is missing: $resource")
            val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val bitmap = stream.use { BitmapFactory.decodeStream(it, null, options) }
            val preview = requireNotNull(bitmap) { "$id card preview could not be decoded" }.asImageBitmap()
            previews[index] = preview
            readyMask = readyMask or (1 shl index)
            return preview
        }
    }
}
