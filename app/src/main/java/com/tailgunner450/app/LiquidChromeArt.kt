package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Liquid Chrome (`quicksilver`) still artwork from the bundled theme film's lossless poster:
 * `liquidchrome_hero.png` (1052x600), `liquidchrome_dash.png` (526x300),
 * `liquidchrome_card.png` (448x448) and `liquidchrome_mark.png` (192x192 circular crop).
 *
 * The animated version is the `theme_quicksilver` MP4 film (see [ThemeVideo]); this object only
 * owns the decoded stills shared by the hero, cards, marks and the non-animated dash stream.
 */
object LiquidChromeArt {
    const val THEME_ID = "quicksilver"
    const val DASH_WIDTH = 526
    const val DASH_HEIGHT = 300

    private const val RES_PREFIX = "com/tailgunner450/app/"
    const val ASSET_DASH = "liquidchrome_dash"
    const val ASSET_HERO = "liquidchrome_hero"
    const val ASSET_CARD = "liquidchrome_card"
    const val ASSET_MARK = "liquidchrome_mark"

    fun isTheme(id: String): Boolean = id == THEME_ID

    private val images = HashMap<String, ImageBitmap>()

    @Synchronized
    private fun image(name: String): ImageBitmap {
        images[name]?.let { return it }
        val stream = LiquidChromeArt::class.java.classLoader?.getResourceAsStream("$RES_PREFIX$name.png")
            ?: error("Missing Liquid Chrome artwork: $RES_PREFIX$name.png")
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = stream.use { BitmapFactory.decodeStream(it, null, opts) }
        val image = requireNotNull(bitmap) { "Could not decode $name.png" }.asImageBitmap()
        images[name] = image
        return image
    }

    val heroImage: ImageBitmap get() = image(ASSET_HERO)
    val cardImage: ImageBitmap get() = image(ASSET_CARD)
    val markImage: ImageBitmap get() = image(ASSET_MARK)

    /** Exact 526x300 poster frame blitted into the dash stream when the film is not playing. */
    val dashBitmap: Bitmap get() = image(ASSET_DASH).asAndroidBitmap()

    internal fun clearImagesForTest() {
        synchronized(this) { images.clear() }
    }
}

// ------------------------------------------------------------------ Compose drawing helpers

/** Centre-crops [image] to fill the current draw bounds. */
internal fun DrawScope.drawImageCover(image: ImageBitmap) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val scale = max(w / image.width, h / image.height)
    val srcW = (w / scale).roundToInt().coerceIn(1, image.width)
    val srcH = (h / scale).roundToInt().coerceIn(1, image.height)
    val srcX = ((image.width - srcW) / 2f).roundToInt()
    val srcY = ((image.height - srcH) / 2f).roundToInt()
    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}

/** Draws the exact Liquid Chrome card still, centre-cropped. */
internal fun DrawScope.drawLiquidChromeCard() {
    drawImageCover(LiquidChromeArt.cardImage)
}

/** Draws the circular Liquid Chrome mark from the lossless crop. */
internal fun DrawScope.drawLiquidChromeMark(cx: Float, cy: Float, span: Float) {
    val image = LiquidChromeArt.markImage
    val half = span * 0.5f
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()),
        dstSize = IntSize(span.roundToInt().coerceAtLeast(1), span.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}
