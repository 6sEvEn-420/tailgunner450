package com.tailgunner450.app

import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Contract for the compact card previews that let every studio Guerrilla theme card show its
 * bespoke 3D world at rest: nine lossless PNGs, lazily decoded once and kept for the process
 * lifetime. Liquid Chrome uses its own lossless card render.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeStudioCardArtTest {

    private val expectedIds = listOf(
        "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir"
    )

    private fun resourceBytes(path: String): ByteArray {
        val stream = requireNotNull(
            ThemeStudioCardArt::class.java.classLoader?.getResourceAsStream(path)
        ) { "Missing test resource $path" }
        return stream.use { it.readBytes() }
    }

    @Test
    fun cardPreviewsExistOnlyForTheNineStudioColours() {
        for (id in expectedIds) {
            assertTrue(id, ThemeStudioArt.supports(id))
            assertTrue(id, runCatching { ThemeStudioCardArt.image(id) }.isSuccess)
        }
        for (id in listOf("bluehour", "quicksilver", "madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand", "unknown")) {
            assertFalse("$id must not have a studio card preview", ThemeStudioArt.supports(id))
            assertTrue("$id must be rejected by the card preview cache", runCatching { ThemeStudioCardArt.image(id) }.isFailure)
        }
    }

    @Test
    fun previewsAreLosslessOpaquePngsWithinBudgetAndDecodeAtCardSize() {
        var totalBytes = 0
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        for (id in expectedIds) {
            val bytes = resourceBytes("com/tailgunner450/app/${id}_card.png")
            totalBytes += bytes.size
            assertTrue("$id card PNG magic", bytes.size > 8 && bytes.sliceArray(0 until 8).contentEquals(pngMagic))
            assertTrue("$id card preview must contain 3D detail", bytes.size > 10_000)

            val preview = ThemeStudioCardArt.image(id)
            val bitmap = preview.asAndroidBitmap()
            assertEquals(ThemeStudioCardArt.SIZE, bitmap.width)
            assertEquals(ThemeStudioCardArt.SIZE, bitmap.height)
            assertFalse(bitmap.isRecycled)
            assertEquals("$id card preview is opaque", 255, bitmap.getPixel(0, 0) ushr 24)
            assertEquals(255, bitmap.getPixel(ThemeStudioCardArt.SIZE - 1, ThemeStudioCardArt.SIZE - 1) ushr 24)
            assertEquals(ThemeStudioCardArt.SIZE * ThemeStudioCardArt.SIZE * 4, bitmap.allocationByteCount)
            assertSame("$id preview is cached after first decode", preview, ThemeStudioCardArt.image(id))
        }
        assertTrue("Nine lossless PNG card previews stay within 3.5 MB, was $totalBytes", totalBytes <= 3_500_000)
        // All nine remain available together; the Dash tab composes every card at once.
        for (id in expectedIds) {
            assertSame("$id stays cached after other previews decode", ThemeStudioCardArt.image(id), ThemeStudioCardArt.image(id))
        }
    }

    @Test
    fun heroStyleStudioThemesDoNotAcceptUnknownCardIds() {
        for (id in listOf("bluehour", "dropzone", "bogus")) {
            val result = runCatching { ThemeStudioCardArt.image(id) }
            assertTrue("$id must be rejected by the card preview cache", result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }
    }

    @Test
    fun releaseFreesPreviewsAndTheyReloadLazily() {
        val first = ThemeStudioCardArt.image("ashfall")
        assertSame("already decoded", first, ThemeStudioCardArt.peek("ashfall"))
        assertNull("unknown ids never peek", ThemeStudioCardArt.peek("bluehour"))
        ThemeStudioCardArt.release()
        assertNull("released preview", ThemeStudioCardArt.peek("ashfall"))
        assertEquals("no previews retained after release", 0, ThemeStudioCardArt.decodedCount)
        val second = ThemeStudioCardArt.image("ashfall")
        assertNotSame("release really dropped the bitmap", first, second)
        assertEquals("only the requested preview reloads", 1, ThemeStudioCardArt.decodedCount)
        assertSame(second, ThemeStudioCardArt.peek("ashfall"))
    }

    @Test
    fun cardArtDoesNotRetainEncodedPayloads() {
        val offenders = ThemeStudioCardArt::class.java.declaredFields.mapNotNull { field ->
            field.isAccessible = true
            val offending = when (val value = field.get(ThemeStudioCardArt)) {
                is CharSequence -> value.length > 128
                is ByteArray, is Map<*, *> -> true
                else -> false
            }
            if (offending) field.name else null
        }
        assertTrue("ThemeStudioCardArt must not retain encoded payloads: $offenders", offenders.isEmpty())
    }
}
