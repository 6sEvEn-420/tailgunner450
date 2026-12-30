package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Contract for Blue Hour's original Twilight Wing artwork: the baked stage, card and mark are
 * compact original renders, decode once into ARGB_8888 bitmaps shared by Canvas and Compose, and
 * keep the live-FX software fallback byte-identical to the still stage. The old photographic
 * Royal Enfield Blue Hour resources must never ship again.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BlueHourStudioArtTest {

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 30, 0, 45, 0).timeInMillis

    private fun resourceBytes(path: String): ByteArray {
        val stream = requireNotNull(
            BlueHourStudioArt::class.java.classLoader?.getResourceAsStream(path)
        ) { "Missing test resource $path" }
        return stream.use { it.readBytes() }
    }

    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    private fun assertOpaqueArtwork(bitmap: Bitmap, label: String) {
        assertFalse("$label recycled", bitmap.isRecycled)
        assertTrue("$label must contain painted detail", bitmap.width > 0 && bitmap.height > 0)
        for (pt in listOf(0 to 0, bitmap.width / 2 to bitmap.height / 2, bitmap.width - 1 to bitmap.height - 1)) {
            assertEquals("$label pixel ${pt.first}x${pt.second} must be opaque", 255, bitmap.getPixel(pt.first, pt.second) ushr 24)
        }
        val samples = HashSet<Int>()
        for (y in 0 until bitmap.height step (bitmap.height / 12).coerceAtLeast(1)) {
            for (x in 0 until bitmap.width step (bitmap.width / 12).coerceAtLeast(1)) {
                samples += bitmap.getPixel(x, y)
            }
        }
        assertTrue("$label must not be a flat colour", samples.size > 20)
    }

    @Test
    fun originalStageCardAndMarkAreCompactAndDecodeAtExpectedSizes() {
        for (name in listOf("bluehour_stage.webp", "bluehour_card.webp", "bluehour_mark.webp")) {
            val bytes = resourceBytes("com/tailgunner450/app/$name")
            assertEquals("RIFF header for $name", "RIFF", ascii(bytes, 0, 4))
            assertEquals("WEBP header for $name", "WEBP", ascii(bytes, 8, 4))
        }
        val stageBytes = resourceBytes("com/tailgunner450/app/bluehour_stage.webp")
        val cardBytes = resourceBytes("com/tailgunner450/app/bluehour_card.webp")
        val markBytes = resourceBytes("com/tailgunner450/app/bluehour_mark.webp")
        assertTrue("stage compact: ${stageBytes.size} B", stageBytes.size < 90_000)
        assertTrue("card compact: ${cardBytes.size} B", cardBytes.size < 35_000)
        assertTrue("mark compact: ${markBytes.size} B", markBytes.size < 30_000)

        val stage = BlueHourStudioArt.stageBitmap
        assertEquals(1052, stage.width)
        assertEquals(600, stage.height)
        assertEquals(1052 * 600 * 4, stage.allocationByteCount)
        assertOpaqueArtwork(stage, "stage")

        val card = BlueHourStudioArt.cardBitmap
        assertEquals(448, card.width)
        assertEquals(448, card.height)
        assertEquals(448 * 448 * 4, card.allocationByteCount)
        assertOpaqueArtwork(card, "card")

        val mark = BlueHourStudioArt.markBitmap
        assertEquals(192, mark.width)
        assertEquals(192, mark.height)
        assertEquals(192 * 192 * 4, mark.allocationByteCount)
        assertEquals("roundel corners are transparent", 0, mark.getPixel(0, 0) ushr 24)
        assertEquals("roundel centre is opaque", 255, mark.getPixel(mark.width / 2, mark.height / 2) ushr 24)
    }

    @Test
    fun oldPhotographicBlueHourResourcesAreGone() {
        val loader = BlueHourStudioArt::class.java.classLoader
        assertNull(loader?.getResourceAsStream("com/tailgunner450/app/bluehour_studio.webp"))
        assertNull(loader?.getResourceAsStream("com/tailgunner450/app/bluehour_atelier_backdrop.webp"))
    }

    @Test
    fun artworksAreDecodedOnceAndSharedByCanvasAndCompose() {
        val stage = BlueHourStudioArt.stageBitmap
        val card = BlueHourStudioArt.cardBitmap
        val mark = BlueHourStudioArt.markBitmap
        assertSame(stage, BlueHourStudioArt.stageBitmap)
        assertSame(card, BlueHourStudioArt.cardBitmap)
        assertSame(mark, BlueHourStudioArt.markBitmap)
        assertSame(stage, BlueHourStudioArt.stageImage.asAndroidBitmap())
        assertSame(card, BlueHourStudioArt.cardImage.asAndroidBitmap())
        assertSame(mark, BlueHourStudioArt.markImage.asAndroidBitmap())
        assertSame(BlueHourStudioArt.stageImage, BlueHourStudioArt.stageImage)
        assertSame(BlueHourStudioArt.cardImage, BlueHourStudioArt.cardImage)
        assertSame(BlueHourStudioArt.markImage, BlueHourStudioArt.markImage)
    }

    @Test
    fun artObjectRetainsNoEncodedPayloadOrChunkCollections() {
        val offenders = BlueHourStudioArt::class.java.declaredFields.mapNotNull { field ->
            field.isAccessible = true
            val offending = when (val value = field.get(BlueHourStudioArt)) {
                is CharSequence -> value.length > 128
                is Collection<*>, is Map<*, *>, is Array<*>, is ByteArray -> true
                else -> false
            }
            if (offending) field.name else null
        }
        assertTrue(
            "BlueHourStudioArt must not retain Base64 payloads or chunk collections: $offenders",
            offenders.isEmpty()
        )
    }

    private fun render(
        renderer: DashRenderer,
        theme: DashTheme,
        mode: DashMode = DashMode.FULL,
        liveWallpaper: Boolean = false
    ): Bitmap {
        val frame = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        renderer.draw(
            Canvas(frame),
            DashRenderer.FrameState(
                theme = theme,
                now = fixedNow,
                linkLabel = "Simulator",
                linkLive = true,
                simulator = true,
                batteryPct = 78,
                mode = mode,
                liveWallpaper = liveWallpaper
            )
        )
        return frame
    }

    @Test
    fun blueHourFullStageRendersDeterministicallyAndFallsBackToExactStill() {
        val blueHour = DashThemes.byId("bluehour")
        val other = DashThemes.all.first { it.id != "bluehour" && !LiquidChromeArt.isTheme(it.id) }
        val renderer = DashRenderer()

        val first = render(renderer, blueHour)
        assertNotNull(first)
        assertFalse(
            "Blue Hour Full must paint its stage, not a blank canvas",
            first.sameAs(Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888))
        )

        // Switching away and back reuses the renderer without leaking the other theme.
        val otherFrame = render(renderer, other)
        assertFalse(first.sameAs(otherFrame))
        assertTrue(first.sameAs(render(renderer, blueHour)))

        // A fresh renderer paints exactly the same pixels.
        assertTrue(first.sameAs(render(DashRenderer(), blueHour)))

        // On a software canvas the live option must fall back to the exact still stage.
        assertTrue(first.sameAs(render(renderer, blueHour, liveWallpaper = true)))
        assertEquals(255, first.getPixel(0, 0) ushr 24)
    }
}
