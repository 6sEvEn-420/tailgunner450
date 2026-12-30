package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/**
 * Palette catalogue guards: the retired legacy palettes stay gone, Blue Hour (Twilight Blue) is
 * the flagship and default, the ten other Guerrilla finishes and five Heritage editions are all
 * present, every palette carries the layered studio sky, its own studio signature (motif, lights,
 * horizon, texture, rings, typeface), a colour-and-vibe name, and stays readable on every surface
 * the renderer paints.
 */
class ThemesTest {

    private val guerrillaIds = setOf(
        "bluehour", "cobaltcrest", "waspseason", "playanoir", "gildedember", "quicksilver",
        "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir"
    )
    private val heritageIds = setOf("madraschrome", "hypershift", "dropzone", "tonupcherry", "onethousand")

    private val expectedNames = mapOf(
        "bluehour" to "Blue Hour",
        "cobaltcrest" to "Porcelain Ice",
        "waspseason" to "Hornet Voltage",
        "playanoir" to "Ember Noir",
        "gildedember" to "Molten Gilt",
        "quicksilver" to "Liquid Chrome",
        "bronzepatina" to "Relic Bronze",
        "ashfall" to "Moss & Ash",
        "acidcanopy" to "Acid Bloom",
        "scarletapex" to "Redline Heat",
        "apexnoir" to "Graphite Pulse",
        "madraschrome" to "Gilded Madras",
        "hypershift" to "Kaleido Rush",
        "dropzone" to "Olive Squadron",
        "tonupcherry" to "Cherry Chrome",
        "onethousand" to "Tricolour Blitz"
    )

    private fun channel(c: Int) = c / 255.0
    private fun lin(c: Int): Double {
        val s = channel(c)
        return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
    }

    private fun luminance(argb: Int): Double =
        0.2126 * lin((argb shr 16) and 0xFF) +
            0.7152 * lin((argb shr 8) and 0xFF) +
            0.0722 * lin(argb and 0xFF)

    private fun contrast(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /** Source-over composite of a translucent [fg] on an opaque [bg]. */
    private fun over(fg: Int, bg: Int): Int {
        val a = ((fg ushr 24) and 0xFF) / 255.0
        fun mix(shift: Int): Int {
            val f = (fg shr shift) and 0xFF
            val b = (bg shr shift) and 0xFF
            return (f * a + b * (1.0 - a) + 0.5).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun withAlpha(color: Int, alpha: Int): Int = (alpha shl 24) or (color and 0xFFFFFF)

    /** Same maths as DashRenderer.blend, kept local so the JVM test never touches android.graphics. */
    private fun blend(a: Int, b: Int, t: Float): Int {
        fun mix(shift: Int): Int {
            val av = (a shr shift) and 0xFF
            val bv = (b shr shift) and 0xFF
            return (av + (bv - av) * t + 0.5f).toInt().coerceIn(0, 255)
        }
        return (0xFF shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    private fun assertContrast(label: String, fg: Int, bg: Int, min: Double) {
        val ratio = contrast(fg, bg)
        assertTrue("$label contrast %.2f < %.1f".format(ratio, min), ratio >= min)
    }

    private fun assertColor(label: String, expected: Int, actual: Int) {
        assertEquals("$label should be #%08X".format(expected), expected, actual)
    }

    @Test fun catalogueHasTwoShelvesAndUniqueIdsAndNames() {
        val ids = DashThemes.all.map { it.id }
        val names = DashThemes.all.map { it.name }
        assertEquals("theme ids must be unique", ids.size, ids.toSet().size)
        assertEquals("theme names must be unique", names.size, names.toSet().size)
        for (t in DashThemes.all) {
            assertTrue(t.id.isNotBlank())
            assertTrue(t.name.isNotBlank())
            assertTrue(t.blurb.isNotBlank())
        }
        assertEquals("Blue Hour (Twilight Blue) is the flagship at index 0", "bluehour", DashThemes.all.first().id)
        assertEquals("bluehour", DashThemes.DEFAULT_ID)
        assertEquals(16, DashThemes.all.size)
        // Every palette carries a colour-and-vibe name; "Blue Hour" belongs to the Twilight Blue flagship alone.
        assertEquals(expectedNames, DashThemes.all.associate { it.id to it.name })
        assertEquals(listOf("bluehour"), DashThemes.all.filter { it.name == "Blue Hour" }.map { it.id })
        for (t in DashThemes.all) {
            assertTrue("${t.id} blurb should be a full phrase", t.blurb.length >= 24)
        }
        assertEquals(setOf(ThemeCollection.GUERRILLA, ThemeCollection.HERITAGE), ThemeCollection.entries.toSet())
        assertEquals(11, DashThemes.inCollection(ThemeCollection.GUERRILLA).size)
        assertEquals(5, DashThemes.inCollection(ThemeCollection.HERITAGE).size)
        for (c in ThemeCollection.entries) {
            assertEquals(DashThemes.all.filter { it.collection == c }, DashThemes.inCollection(c))
        }
    }

    @Test fun byIdFallsBackToBlueHour() {
        val flagship = DashThemes.all.first()
        assertEquals("Blue Hour", flagship.name)
        assertEquals("bluehour", flagship.id)
        assertEquals(flagship, DashThemes.byId("bluehour"))
        assertEquals(flagship, DashThemes.byId("does-not-exist"))
        // A stored id from the retired legacy set resolves to the flagship instead of crashing.
        assertEquals(flagship, DashThemes.byId("carbon"))
        assertEquals(flagship, DashThemes.byId("heritage"))
    }

    @Test fun retiredLegacyPalettesAreGone() {
        val retiredIds = setOf("carbon", "midnight", "ridge", "monsoon", "dusk", "heritage")
        val retiredNames = setOf(
            "Carbon Amber", "Midnight Lime", "Ridge Copper", "Monsoon Teal", "Dusk Violet", "Heritage Brass"
        )
        for (t in DashThemes.all) {
            assertFalse("${t.id} was retired", t.id in retiredIds)
            assertFalse("${t.name} was retired", t.name in retiredNames)
        }
    }

    @Test fun blueHourIsTheLayeredTwilightBlueFlagship() {
        val blue = DashThemes.byId("bluehour")
        assertEquals("Blue Hour", blue.name)
        assertTrue("blurb should name the paint", blue.blurb.contains("Twilight Blue"))
        assertEquals(ThemeCollection.GUERRILLA, blue.collection)
        assertColor("bgTop", 0xFF07162E.toInt(), blue.bgTop)
        assertColor("bgMid", 0xFF061227.toInt(), blue.bgMid!!)
        assertColor("bgBottom", 0xFF01030A.toInt(), blue.bgBottom)
        assertColor("accent", 0xFF82B6FF.toInt(), blue.accent)
        assertColor("accent2", 0xFFF5C45A.toInt(), blue.accent2)
        assertColor("glow", 0xFF123D74.toInt(), blue.glow)
        assertColor("glow2", 0xFF151B44.toInt(), blue.glow2!!)
        assertColor("ink", 0xFFF4F7FF.toInt(), blue.ink)
        assertColor("muted", 0xFFA6BBDF.toInt(), blue.muted)
        assertColor("subInk", 0xFFF2D28E.toInt(), blue.subInk!!)
        assertColor("etaInk", 0xFFF5C45A.toInt(), blue.etaInk!!)
        assertColor("glass", 0xCC071633.toInt(), blue.glass)
        assertColor("panel", 0xEB071633.toInt(), blue.panel)
        assertColor("panelStrong", 0xF5071633.toInt(), blue.panelStrong)
        assertColor("toast", 0xEB071633.toInt(), blue.toast)
        assertColor("hairline", 0x6682B6FF.toInt(), blue.hairline!!)
        assertColor("scrim", 0xFF030A1C.toInt(), blue.scrim)
        // Gold tank graphic sweeping into the ice-azure instrument light.
        assertColor("horizon", 0xFFF5C45A.toInt(), blue.horizon!!)
        assertColor("horizon2", 0xFF82B6FF.toInt(), blue.horizon2!!)
        assertTrue("glass should stay mostly opaque", ((blue.glass ushr 24) and 0xFF) >= 0xC0)
        assertTrue("panel should stay mostly opaque", ((blue.panel ushr 24) and 0xFF) >= 0xE0)
        assertTrue("call pill should stay mostly opaque", ((blue.panelStrong ushr 24) and 0xFF) >= 0xE0)
        assertTrue("toast should stay mostly opaque", ((blue.toast ushr 24) and 0xFF) >= 0xC0)
        // Studio signature of the flagship: the Guerrilla 450 in profile with its headlamp lit
        // over a gold-to-ice sweep, star field, orbit rings and the grotesk clock.
        assertEquals(ThemeMotif.GUERRILLA, blue.motif)
        assertEquals("Guerrilla 450", blue.motif.label)
        assertEquals(HorizonStyle.SWEEP, blue.horizonStyle)
        assertEquals(SkyPattern.STARS, blue.pattern)
        assertEquals(RingStyle.ORBIT, blue.rings)
        assertEquals(ThemeFace.GROTESK, blue.face)
        assertEquals(232f, blue.horizonY)
        assertEquals(430f, blue.keyX)
        assertEquals(88f, blue.keyY)
        assertEquals(280f, blue.keyR)
        assertEquals(70f, blue.poolX)
        assertEquals(270f, blue.poolY)
        assertEquals(300f, blue.poolR)
    }

    @Test fun everyThemeHasItsOwnStudioSignature() {
        // One distinct motif per palette: switching themes changes the artwork, not only colours.
        val motifs = DashThemes.all.map { it.motif }
        assertEquals("every motif should be used exactly once", ThemeMotif.entries.toSet(), motifs.toSet())
        assertEquals(ThemeMotif.entries.size, motifs.size)
        // The studio vocabulary is fully exercised across the catalogue.
        assertEquals(HorizonStyle.entries.toSet(), DashThemes.all.map { it.horizonStyle }.toSet())
        assertEquals(SkyPattern.entries.toSet(), DashThemes.all.map { it.pattern }.toSet())
        assertEquals(ThemeFace.entries.toSet(), DashThemes.all.map { it.face }.toSet())
        assertEquals(
            "tacho, orbit, dial and minimal rings should all appear",
            setOf(RingStyle.TACHO, RingStyle.ORBIT, RingStyle.DIAL, RingStyle.MINIMAL),
            DashThemes.all.map { it.rings }.toSet()
        )
        // Geometry stays inside the 526x300 frame and the horizon sits between the media card
        // (bottom 220) and the status row (~262+), so no theme can collide with readouts.
        for (t in DashThemes.all) {
            assertTrue("${t.id} horizonY ${t.horizonY} is outside 226..244", t.horizonY in 226f..244f)
            assertTrue("${t.id} keyX outside frame", t.keyX in 0f..526f)
            assertTrue("${t.id} keyY outside frame", t.keyY in 0f..150f)
            assertTrue("${t.id} keyR too small", t.keyR in 200f..360f)
            assertTrue("${t.id} poolX outside frame", t.poolX in 0f..526f)
            assertTrue("${t.id} poolY outside frame", t.poolY in 230f..300f)
            assertTrue("${t.id} poolR too small", t.poolR in 200f..360f)
        }
    }

    @Test fun cherryChromeCarriesTheTonUpCockpitSignature() {
        val cherry = DashThemes.byId("tonupcherry")
        assertEquals("Cherry Chrome", cherry.name)
        assertEquals(ThemeCollection.HERITAGE, cherry.collection)
        assertTrue("blurb should name the Continental GT 250", cherry.blurb.contains("Continental GT 250"))
        assertEquals(ThemeMotif.TONUP, cherry.motif)
        assertEquals(HorizonStyle.DOUBLE, cherry.horizonStyle)
        assertEquals(SkyPattern.GRID, cherry.pattern)
        assertEquals(RingStyle.TACHO, cherry.rings)
        assertEquals(ThemeFace.SERIF, cherry.face)
        assertColor("accent chrome", 0xFFEDF2F7.toInt(), cherry.accent)
        assertColor("accent2 cherry", 0xFFFF4656.toInt(), cherry.accent2)
        assertColor("horizon cherry", 0xFFFF4656.toInt(), cherry.horizon!!)
        assertColor("horizon2 chrome", 0xFFE3ECF5.toInt(), cherry.horizon2!!)
    }

    @Test fun guerrillaShelfCoversEveryFactoryFinishOnce() {
        assertEquals(guerrillaIds, DashThemes.inCollection(ThemeCollection.GUERRILLA).map { it.id }.toSet())
        // Blue Hour, the Twilight Blue flagship, leads the shelf; the other ten follow.
        assertEquals("bluehour", DashThemes.inCollection(ThemeCollection.GUERRILLA).first().id)
    }

    @Test fun heritageShelfHasTheFiveSpecialEditions() {
        assertEquals(heritageIds, DashThemes.inCollection(ThemeCollection.HERITAGE).map { it.id }.toSet())
        assertEquals(heritageIds, DashThemes.all.drop(11).map { it.id }.toSet())
        for (t in DashThemes.inCollection(ThemeCollection.HERITAGE)) {
            assertEquals(ThemeCollection.HERITAGE, t.collection)
        }
    }

    @Test fun everyThemeCarriesTheStudioLayers() {
        for (t in DashThemes.all) {
            assertNotNull("${t.id} needs a mid sky stop", t.bgMid)
            assertNotNull("${t.id} needs a second light pool", t.glow2)
            assertNotNull("${t.id} needs a horizon", t.horizon)
            assertNotNull("${t.id} needs a duotone horizon", t.horizon2)
            assertTrue("${t.id} horizon sweep should use two different colours", t.horizon != t.horizon2)
            assertNotNull("${t.id} needs a date ink", t.subInk)
            assertNotNull("${t.id} needs an ETA ink", t.etaInk)
            assertNotNull("${t.id} needs a hairline", t.hairline)
            assertTrue("${t.id} glass should stay mostly opaque", ((t.glass ushr 24) and 0xFF) >= 0xC0)
            assertTrue("${t.id} panel should stay mostly opaque", ((t.panel ushr 24) and 0xFF) >= 0xE0)
            assertTrue("${t.id} call pill should stay mostly opaque", ((t.panelStrong ushr 24) and 0xFF) >= 0xE0)
            assertTrue("${t.id} toast should stay mostly opaque", ((t.toast ushr 24) and 0xFF) >= 0xC0)
        }
        // A secondary horizon colour is only meaningful with a primary horizon.
        for (t in DashThemes.all) {
            if (t.horizon2 != null) assertNotNull("${t.id} horizon2 without horizon", t.horizon)
        }
    }

    @Test fun everyThemeMeetsReadabilityFloors() {
        for (t in DashThemes.all) {
            val skies = listOfNotNull(t.bgTop, t.bgMid, t.bgBottom)
            for (bg in skies) {
                assertContrast("${t.id} ink on sky", t.ink, bg, 7.0)
                assertContrast("${t.id} muted on sky", t.muted, bg, 4.5)
                assertContrast("${t.id} accent on sky (button text)", t.accent, bg, 4.5)
                val sub = t.subInk ?: blend(t.accent, t.ink, 0.25f)
                assertContrast("${t.id} date/subInk on sky", sub, bg, 4.5)
                t.horizon?.let { assertContrast("${t.id} horizon on sky (motif)", it, bg, 3.0) }
                t.horizon2?.let { assertContrast("${t.id} horizon2 on sky (motif)", it, bg, 3.0) }
            }

            // Every palette paints translucent light pools over the sky: the clock and date sit in
            // the key light, the status row in glow2's pool.
            val sub = t.subInk ?: blend(t.accent, t.ink, 0.25f)
            assertContrast("${t.id} ink on key light", t.ink, t.glow, 7.0)
            assertContrast("${t.id} muted on key light", t.muted, t.glow, 4.5)
            assertContrast("${t.id} date/subInk on key light", sub, t.glow, 4.5)
            t.glow2?.let { g2 ->
                // glow2's peak over the bottom of the sky where the status row sits (alpha 0xCC).
                val pool = over(withAlpha(g2, 0xCC), t.bgBottom)
                assertContrast("${t.id} ink on second light pool", t.ink, pool, 7.0)
                assertContrast("${t.id} muted on second light pool", t.muted, pool, 4.5)
                assertContrast(
                    "${t.id} status label on second light pool",
                    blend(t.ink, t.muted, 0.3f), pool, 4.5
                )
            }

            val panelOnTop = over(t.panel, t.bgTop)
            val panelOnBottom = over(t.panel, t.bgBottom)
            assertContrast("${t.id} ink on panel", t.ink, panelOnTop, 4.5)
            assertContrast("${t.id} ink on panel over bottom sky", t.ink, panelOnBottom, 4.5)
            assertContrast("${t.id} muted on panel", t.muted, panelOnBottom, 4.5)
            assertContrast("${t.id} etaInk on panel", t.etaInk ?: t.accent, panelOnTop, 4.5)
            assertContrast("${t.id} accent glyph on panel", t.accent, panelOnTop, 3.0)
            assertContrast("${t.id} accent2 highlight on panel", t.accent2, panelOnTop, 3.0)

            val glassOnBottom = over(t.glass, t.bgBottom)
            assertContrast("${t.id} ink on media glass", t.ink, glassOnBottom, 7.0)
            assertContrast("${t.id} muted on media glass", t.muted, glassOnBottom, 4.5)

            val strongOnTop = over(t.panelStrong, t.bgTop)
            assertContrast("${t.id} ink on call pill", t.ink, strongOnTop, 4.5)
            assertContrast("${t.id} muted on call pill", t.muted, strongOnTop, 4.5)

            val toastOnTop = over(t.toast, t.bgTop)
            assertContrast("${t.id} ink on toast", t.ink, toastOnTop, 4.5)
        }
    }
}
