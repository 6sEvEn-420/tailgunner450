package com.tailgunner450.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Contract for the eleven bundled Guerrilla 450 theme films ([ThemeVideo]).
 *
 * Every factory colour ships a 16.0-second, 30 fps, 480-frame H.264 MP4 in res/raw plus a matching
 * 1052x600 lossless poster PNG. The films are played as looping video; no AGSL shader is shipped.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeVideoTest {

    private val factoryIds = listOf(
        "bluehour", "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "quicksilver", "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir"
    )

    @Test
    fun supportsAllElevenFactoryColoursOnly() {
        assertEquals(factoryIds.toSet(), ThemeVideo.IDS.toSet())
        for (id in factoryIds) {
            assertTrue(id, ThemeVideo.supports(id))
            assertTrue("$id needs a raw film", ThemeVideo.rawRes(id) != 0)
            assertEquals("theme_$id", ThemeVideo.rawName(id))
            assertTrue("$id needs a distinct motion chip", ThemeVideo.motionLabel(id).contains("Infinite"))
        }
        for (id in listOf("madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand", "unknown", "")) {
            assertFalse("$id must not use a theme film", ThemeVideo.supports(id))
            assertEquals(0, ThemeVideo.rawRes(id))
            assertEquals("Still", ThemeVideo.motionLabel(id))
        }
        val labels = factoryIds.map { ThemeVideo.motionLabel(it) }
        assertEquals("each theme needs its own motion chip", factoryIds.size, labels.toSet().size)
    }

    @Test
    fun packFormatMatchesTheFilmsWeShip() {
        assertEquals(16_000L, ThemeVideo.DURATION_MS)
        assertEquals(16.0f, ThemeVideo.DURATION_SECONDS, 0.0001f)
        assertEquals(30, ThemeVideo.FPS)
        assertEquals(480, ThemeVideo.FRAME_COUNT)
        assertEquals(1052, ThemeVideo.WIDTH)
        assertEquals(600, ThemeVideo.HEIGHT)
        assertEquals(526, ThemeVideo.STREAM_WIDTH)
        assertEquals(300, ThemeVideo.STREAM_HEIGHT)
        assertEquals(ThemeVideo.DURATION_MS * ThemeVideo.FPS / 1000L, ThemeVideo.FRAME_COUNT.toLong())
    }

    @Test
    fun everyThemeShipsAnMp4FilmAndItsMatchingPoster() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val loader = ThemeVideo::class.java.classLoader
        for (id in factoryIds) {
            val raw = ThemeVideo.rawRes(id)
            val entry = context.resources.getResourceEntryName(raw)
            assertEquals("theme_$id", entry)
            // H.264 MP4 begins with an ISO-BMFF ftyp box at byte 4; reading the first 16 bytes also
            // proves the uncompressed raw resource is present in the packaged resource table.
            val head = context.resources.openRawResource(raw).use { it.readNBytes(16) }
            assertTrue("$id raw film too short", head.size >= 12)
            assertEquals("$id MP4 ftyp box", "ftyp", String(head, 4, 4, Charsets.US_ASCII))
            val afd = context.resources.openRawResourceFd(raw)
            afd.use {
                assertTrue("$id film length ${it.length}", it.length > 600_000L)
            }

            val poster = when (id) {
                "bluehour" -> "bluehour_stage.png"
                "quicksilver" -> "liquidchrome_hero.png"
                else -> "${id}_stage.png"
            }
            val bytes = loader?.getResourceAsStream("com/tailgunner450/app/$poster")?.use { it.readBytes() }
            assertTrue("$id poster $poster must exist", bytes != null && bytes.size > 30_000)
            val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            assertTrue("$id poster must be a PNG", bytes!!.size > 8 && bytes.sliceArray(0 until 8).contentEquals(pngMagic))
        }
    }

    @Test
    fun everyThemeStillDecodesAtFilmResolution() {
        for (id in factoryIds) {
            val image = ThemeVideo.heroImage(id)
            assertEquals("$id still width", 1052, image.width)
            assertEquals("$id still height", 600, image.height)
            assertTrue("$id still accessible for preview", ThemeVideo.peekHeroImage(id) != null)
            val dash = ThemeVideo.dashStillBitmap(id)
            assertTrue("$id dashed still must be usable", dash.width > 0 && dash.height > 0 && !dash.isRecycled)
        }
    }

    @Test
    fun continuousClockStaysAccurateWithoutShortLoopWrap() {
        // The stream clock is monotonic; only the film itself loops (every 16 s inside the decoder).
        assertEquals(0.0f, ThemeVideo.continuousSecondsMillis(0L), 0.0005f)
        assertEquals(12.3f, ThemeVideo.continuousSecondsMillis(12_300L), 0.0005f)
        assertEquals(37.7f, ThemeVideo.continuousSecondsMillis(37_700L), 0.0005f)
        assertEquals(83.4f, ThemeVideo.continuousSecondsMillis(83_400L), 0.0005f)
        val dayMs = 86_400_000L
        assertEquals(5.0f, ThemeVideo.continuousSecondsMillis(dayMs * 10L + 5_000L), 0.0005f)
        assertEquals(5.016f, ThemeVideo.continuousSecondsNanos((dayMs * 10L + 5_016L) * 1_000_000L), 0.0005f)
    }
}
