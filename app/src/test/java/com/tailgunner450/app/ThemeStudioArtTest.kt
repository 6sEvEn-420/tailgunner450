package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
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
 * Contract for the nine bespoke Guerrilla studio stages: original 1052x600 WebP resources within a
 * bounded size, one lazily decoded active colour at a time, no retained payloads, and stable
 * rendering shared between the hardware canvas and Compose. Blue Hour, Liquid Chrome (procedural)
 * and Heritage stay separate.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeStudioArtTest {

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis

    private val expectedIds = setOf(
        "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir"
    )

    private fun resourceBytes(path: String): ByteArray {
        val stream = requireNotNull(
            ThemeStudioArt::class.java.classLoader?.getResourceAsStream(path)
        ) { "Missing test resource $path" }
        return stream.use { it.readBytes() }
    }

    private fun ascii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    @Test
    fun supportsExactlyTheNineNonBlueHourStudioColours() {
        assertEquals(expectedIds, DashThemes.all.filter { ThemeStudioArt.supports(it.id) }.map { it.id }.toSet())
        for (id in listOf("bluehour", "quicksilver", "madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand", "unknown")) {
            assertFalse("$id must not take the studio path", ThemeStudioArt.supports(id))
        }
    }

    @Test
    fun eachStudioHasItsOwnChipsAndFocalPoint() {
        val allChips = mutableSetOf<String>()
        for (id in expectedIds) {
            val chips = ThemeStudioArt.chips(id)
            assertEquals("$id has four scene chips", 4, chips.size)
            assertEquals("$id chips must be unique", 4, chips.toSet().size)
            assertTrue("$id chips must be distinct across themes", chips.all { allChips.add(it) })
            val focus = ThemeStudioArt.focus(id)
            assertTrue("$id focus x in bounds", focus.x in 0.45f..0.80f)
            assertTrue("$id focus y in bounds", focus.y in 0.35f..0.70f)
        }
        assertTrue(ThemeStudioArt.chips("bluehour").isEmpty())
        assertEquals(ThemeStudioArt.Focus(0.5f, 0.5f), ThemeStudioArt.focus("unknown"))
    }

    @Test
    fun webpResourcesExistWithinBudgetAndDecodeAtTheStudioDimensions() {
        var totalBytes = 0
        for (id in expectedIds) {
            val bytes = resourceBytes("com/tailgunner450/app/${id}_stage.webp")
            totalBytes += bytes.size
            assertEquals("$id stage RIFF header", "RIFF", ascii(bytes, 0, 4))
            assertEquals("$id stage WEBP header", "WEBP", ascii(bytes, 8, 4))
            assertTrue("$id stage must not be empty", bytes.size > 4_000)

            val entry = ThemeStudioArt.entry(id)
            assertEquals(id, entry.id)
            assertEquals(id, ThemeStudioArt.cachedId)

            val stage = entry.stage
            assertEquals(ThemeStudioArt.STAGE_WIDTH, stage.width)
            assertEquals(ThemeStudioArt.STAGE_HEIGHT, stage.height)
            assertFalse(stage.isRecycled)
            assertEquals("$id stage is fully opaque", 255, stage.getPixel(0, 0) ushr 24)
            assertEquals("$id stage is opaque bottom-right", 255, stage.getPixel(stage.width - 1, stage.height - 1) ushr 24)
            assertEquals(ThemeStudioArt.STAGE_WIDTH * ThemeStudioArt.STAGE_HEIGHT * 4, stage.allocationByteCount)
            assertSame("$id stage image shares its decoded bitmap", stage, entry.stageImage.asAndroidBitmap())
        }
        assertTrue("Nine studio stages stay within 2.0 MB, was $totalBytes", totalBytes <= 2_000_000)
    }

    @Test
    fun onlyTheActiveColourStaysDecodedAndSharedByCanvasAndCompose() {
        val first = ThemeStudioArt.entry("cobaltcrest")
        assertSame(first, ThemeStudioArt.entry("cobaltcrest"))
        assertSame(first.stage, first.stageImage.asAndroidBitmap())

        val second = ThemeStudioArt.entry("apexnoir")
        assertNotSame("switching colours must replace the cached entry", first, second)
        assertEquals("apexnoir", ThemeStudioArt.cachedId)
        assertSame(second, ThemeStudioArt.entry("apexnoir"))

        val back = ThemeStudioArt.entry("cobaltcrest")
        assertNotSame("switching back decodes a fresh entry rather than retaining both", second, back)
        assertEquals("cobaltcrest", ThemeStudioArt.cachedId)
    }

    @Test
    fun unsupportedThemeNeverLoadsStudioArt() {
        val before = ThemeStudioArt.cachedId
        for (id in listOf("bluehour", "quicksilver", "madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand", "bogus")) {
            val result = runCatching { ThemeStudioArt.entry(id) }
            assertTrue("$id must be rejected by the studio cache", result.isFailure)
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }
        assertEquals("failed lookups must not disturb the active cache", before, ThemeStudioArt.cachedId)
    }

    @Test
    fun artObjectRetainsNoEncodedPayloads() {
        val offenders = ThemeStudioArt::class.java.declaredFields.mapNotNull { field ->
            field.isAccessible = true
            val offending = when (val value = field.get(ThemeStudioArt)) {
                is CharSequence -> value.length > 128
                is Collection<*>, is Map<*, *>, is Array<*>, is ByteArray -> true
                else -> false
            }
            if (offending) field.name else null
        }
        assertTrue("ThemeStudioArt must not retain Base64 or chunk payloads: $offenders", offenders.isEmpty())
    }

    private fun render(renderer: DashRenderer, theme: DashTheme): Bitmap {
        val frame = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        renderer.draw(
            Canvas(frame),
            DashRenderer.FrameState(
                theme = theme,
                now = fixedNow,
                linkLabel = "Simulator",
                linkLive = true,
                simulator = true,
                batteryPct = 78
            )
        )
        return frame
    }

    @Test
    fun liveWallpaperFlagFallsBackToTheExactStillOnSoftwareCanvases() {
        // Robolectric canvases are software; rides/tests must therefore see the identical baked frame
        // whether the animated wallpaper flag is on (hardware-only FX) or off.
        for (id in expectedIds + "bluehour") {
            val theme = DashThemes.byId(id)
            val still = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
            DashRenderer().draw(
                Canvas(still),
                DashRenderer.FrameState(
                    theme = theme, now = fixedNow, linkLabel = "Simulator", linkLive = true,
                    simulator = true, batteryPct = 78
                )
            )
            val live = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
            DashRenderer().draw(
                Canvas(live),
                DashRenderer.FrameState(
                    theme = theme, now = fixedNow, linkLabel = "Simulator", linkLive = true,
                    simulator = true, batteryPct = 78, liveWallpaper = true, livePhase = 47.3f
                )
            )
            assertTrue("$id software fallback must equal the baked still", still.sameAs(live))
        }
    }

    @Test
    fun everyStudioThemeRendersDeterministicArtworkAndLeavesBlueHourAndHeritageUnchanged() {
        val blank = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        val unchanged = DashThemes.all.filter { !ThemeStudioArt.supports(it.id) }
        val bases = unchanged.associateWith { render(DashRenderer(), it) }

        val shared = DashRenderer()
        val frames = mutableListOf<Bitmap>()
        for (id in expectedIds) {
            val theme = DashThemes.byId(id)
            val frame = render(shared, theme)
            assertFalse("$id must draw its bespoke studio, not a blank canvas", frame.sameAs(blank))
            assertTrue("$id must render identically on a warmed renderer", frame.sameAs(render(shared, theme)))
            assertTrue("$id must render identically on a fresh renderer", frame.sameAs(render(DashRenderer(), theme)))
            frames += frame
        }
        // Every colour is its own studio scene, not a shared fallback or recolour.
        for (i in frames.indices) {
            for (j in i + 1 until frames.size) {
                assertFalse("studio themes ${frames[i]}:${frames[j]} must differ", frames[i].sameAs(frames[j]))
            }
        }

        // Cycling every studio through one renderer must not alter Blue Hour or any Heritage theme.
        for ((theme, base) in bases) {
            assertTrue("${theme.id} stays pixel-identical after studio switches", base.sameAs(render(shared, theme)))
        }
    }
}
