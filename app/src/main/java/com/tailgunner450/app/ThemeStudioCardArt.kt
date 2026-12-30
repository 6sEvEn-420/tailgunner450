package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Compact 448x448 card previews for the nine bespoke Guerrilla studio scenes. Each WebP is a
 * focal crop of that theme's original procedural studio render, baked at 448x448 so every card
 * shows its own editorial still-life without decoding the full-resolution stage or drawing a
 * separate mark. Liquid Chrome (`quicksilver`) draws a live procedural card instead.
 *
 * The nine previews are small opaque RGB WebPs and decode lazily once when their card scrolls near
 * the viewport, then stay cached until the app is hidden. The full-resolution stage in
 * [ThemeStudioArt] remains reserved for the active-theme hero and the dash canvas.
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

    /** Number of previews decoded so far (test hook; bounded at nine). */
    internal val decodedCount: Int get() = Integer.bitCount(readyMask)

    /**
     * Lock-free lookup for Compose draw calls: returns the already-decoded preview or null when
     * the card still needs its one lazy load. Never blocks the UI thread on a decode.
     */
    fun peek(id: String): ImageBitmap? {
        val index = indexOf(id)
        if (index < 0 || (readyMask shr index) and 1 == 0) return null
        return previews[index]
    }

    /** Frees the decoded previews when the app is hidden; the next visible card reloads lazily via IO. */
    fun release() {
        synchronized(this) {
            previews.fill(null)
            readyMask = 0
        }
    }

    /**
     * The card preview for studio theme [id], decoded on first use and then cached for the process
     * lifetime. Synchronised only on a cache miss, so steady-state draws take the volatile fast
     * path without locking or allocating. Call from a background dispatcher for first use.
     */
    fun image(id: String): ImageBitmap {
        val index = indexOf(id)
        require(index >= 0) { "No studio card preview for theme: $id" }
        if ((readyMask shr index) and 1 != 0) {
            previews[index]?.let { return it }
        }
        synchronized(this) {
            previews[index]?.let { return it }
            val resource = "$RESOURCE_PREFIX${id}_card.webp"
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
