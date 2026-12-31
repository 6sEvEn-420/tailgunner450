package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Stage 5 native-graphics tests for the volume-mode pill (DashRenderer.paintVolumePill):
 * - a null/zero-alpha visual leaves the frame pixel-identical; the resting pill paints only in
 *   its clear band (home 258..284, navigation 212..238, Now Playing 226..252, plus a soft shadow);
 * - the centre SIMULATOR tag is hidden and the link label is shortened while the pill shows;
 * - navigation keeps the pill above the ETA chip (top 244) and the Updating map chip (x 396+);
 * - Now Playing docks the pill on the sleeve bottom (252) without touching the caption capsule;
 * - the expanded entry hint widens both ways around cx 263; the level bar and readout render.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class VolumePillRenderTest {
    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis
    private val blueHour = DashThemes.byId("bluehour")

    private val sampleMedia = MediaInfo(
        title = "Coastline", artist = "The Tide", album = "Album", playing = true,
        packageName = "com.example.music", available = true,
        positionMs = 40_000, durationMs = 100_000, playbackSpeed = 1f, positionAtWallMs = 0L
    )
    private val sampleNav = NavInfo(
        active = true,
        instruction = "120 m → Turn right onto Main Rd",
        road = "Main Rd",
        kind = "right",
        glyph = 0x15,
        turnMeters = 120,
        remainingMeters = 5420,
        etaEpochMs = fixedNow + 12 * 60_000L
    )
    private val map: Bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888).apply {
        eraseColor(0xFF20C040.toInt())
    }
    private val stage: Bitmap = Bitmap.createBitmap(218, 218, Bitmap.Config.ARGB_8888).apply {
        eraseColor(0xFF1E78BE.toInt())
    }

    private val rest = VolumePillVisual(contraction = 1f, pulse = 0f, alpha = 1f, readout = false, level = 7, max = 16)
    private val expanded = rest.copy(contraction = 0f)

    private fun render(
        theme: DashTheme = blueHour,
        volumePill: VolumePillVisual? = null,
        simulator: Boolean = false,
        linkLabel: String = "Not connected",
        linkLive: Boolean = false,
        batteryPct: Int = -1,
        navigating: Boolean = false,
        nav: NavInfo = NavInfo(),
        mapsFrame: Bitmap? = null,
        health: RideHealthState = RideHealthState.LIVE,
        nowPlaying: Boolean = false,
        call: CallInfo = CallInfo(),
        toast: String? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        DashRenderer().draw(
            Canvas(bmp),
            DashRenderer.FrameState(
                theme = theme,
                now = fixedNow,
                linkLabel = linkLabel,
                linkLive = linkLive,
                simulator = simulator,
                batteryPct = batteryPct,
                media = if (nowPlaying) sampleMedia else MediaInfo(),
                nowPlaying = nowPlaying,
                nowPlayingStage = if (nowPlaying) stage else null,
                nowPlayingBackdrop = if (nowPlaying) stage else null,
                nowPlayingAccent = if (nowPlaying) 0xFFE6783C.toInt() else 0,
                nowPlayingPaused = false,
                nowPlayingProgress = 0.4f,
                nowPlayingTitle = "Coastline",
                nowPlayingArtist = "The Tide",
                nowPlayingTitleW = 63f,
                nowPlayingSepW = 8f,
                nowPlayingArtistW = 48f,
                call = call,
                navigating = navigating,
                nav = nav,
                mapsFrame = mapsFrame,
                health = health,
                toast = toast,
                volumePill = volumePill
            )
        )
        return bmp
    }

    private fun pixels(b: Bitmap): IntArray {
        val a = IntArray(b.width * b.height)
        b.getPixels(a, 0, b.width, 0, 0, b.width, b.height)
        return a
    }

    private fun diff(a: Bitmap, b: Bitmap, rect: IntArray? = null): Int {
        val pa = pixels(a)
        val pb = pixels(b)
        var n = 0
        for (y in 0 until 300) {
            for (x in 0 until 526) {
                if (rect != null && (x < rect[0] || x >= rect[2] || y < rect[1] || y >= rect[3])) continue
                if (pa[y * 526 + x] != pb[y * 526 + x]) n++
            }
        }
        return n
    }

    private fun assertSameOutside(msg: String, withPill: Bitmap, without: Bitmap, rect: IntArray) {
        val pa = pixels(withPill)
        val pb = pixels(without)
        var outside = 0
        var fx = -1
        var fy = -1
        for (y in 0 until 300) {
            for (x in 0 until 526) {
                if (x >= rect[0] && x < rect[2] && y >= rect[1] && y < rect[3]) continue
                if (pa[y * 526 + x] != pb[y * 526 + x]) {
                    outside++
                    if (fx < 0) { fx = x; fy = y }
                }
            }
        }
        assertEquals("$msg: $outside px changed outside the pill band (first $fx,$fy)", 0, outside)
    }

    @Test
    fun nullOrZeroAlphaPillLeavesTheFramePixelIdentical() {
        val plain = render()
        assertEquals(0, diff(plain, render(volumePill = null)))
        assertEquals("fully faded pill must draw nothing", 0, diff(plain, render(volumePill = rest.copy(alpha = 0f))))
        assertEquals("rounded-down alpha draws nothing", 0, diff(plain, render(volumePill = rest.copy(alpha = 0.01f))))
    }

    @Test
    fun restPillPaintsOnlyInTheHomeBandOnEveryTheme() {
        val plain = render()
        val homeRect = intArrayOf(178, 252, 350, 292)
        for (theme in DashThemes.all) {
            val withPill = render(theme = theme, volumePill = rest)
            val base = render(theme = theme)
            assertTrue("${theme.id}: pill must be visible", diff(withPill, base, homeRect) > 1000)
            assertSameOutside("${theme.id}: home pill band", withPill, base, homeRect)
        }
        // Same band as the default theme comparison, and the pill covers its centre.
        assertTrue(diff(render(volumePill = rest), plain, homeRect) > 1000)
        assertSameOutside("home pill band", render(volumePill = rest), plain, homeRect)
        assertTrue("pill centre must differ from the plain home", plain.getPixel(263, 271) != render(volumePill = rest).getPixel(263, 271))
        // The bounding-box corner stays untouched (rounded ends and shadow, not a square card).
        assertEquals(plain.getPixel(187, 258), render(volumePill = rest).getPixel(187, 258))
    }

    @Test
    fun simulatorTagAndLongLinkLabelStayClearOfThePill() {
        val simWithPill = render(simulator = true, linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, volumePill = rest)
        val noSimWithPill = render(simulator = false, linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, volumePill = rest)
        assertEquals("SIMULATOR tag must be hidden while the pill is up", 0, diff(simWithPill, noSimWithPill))
        assertTrue("without the pill the SIMULATOR tag still draws", diff(render(simulator = true), render(simulator = false)) > 30)

        // A long link label is ellipsized left of the resting pill, never under it.
        val longLabel = render(linkLabel = "Google Maps · live" + " navigation".repeat(6), linkLive = true, volumePill = rest)
        val shortLabel = render(linkLabel = "", linkLive = true, volumePill = rest)
        val pillBox = intArrayOf(180, 252, 350, 292)
        assertEquals("label text must not change any pixel under the pill", 0, diff(longLabel, shortLabel, pillBox))
        assertTrue("the label still draws on the left", diff(longLabel, shortLabel, intArrayOf(50, 270, 180, 292)) > 20)
    }

    @Test
    fun navigationPillSitsAboveEtaAndUpdatingChips() {
        fun frame(pill: VolumePillVisual?): Bitmap = render(
            navigating = true, nav = sampleNav, mapsFrame = map, health = RideHealthState.UPDATING, volumePill = pill
        )
        val restRect = intArrayOf(178, 204, 350, 244)
        val restPill = frame(rest)
        val bare = frame(null)
        assertTrue("nav pill must be visible", diff(restPill, bare, restRect) > 1000)
        assertSameOutside("nav rest pill band", restPill, bare, restRect)

        val expRect = intArrayOf(156, 204, 370, 244)
        val expPill = frame(expanded)
        assertTrue("expanded nav pill must be visible", diff(expPill, bare, expRect) > 1500)
        assertSameOutside("nav expanded pill band", expPill, bare, expRect)

        // Pinpoint checks: ETA chip (top 244) and Updating map chip (x 396..500) are untouched.
        assertEquals(0, diff(restPill, bare, intArrayOf(0, 244, 526, 300)))
        assertEquals(0, diff(restPill, bare, intArrayOf(0, 0, 526, 204)))
        assertEquals(0, diff(restPill, bare, intArrayOf(350, 0, 526, 300)))
        assertEquals(0, diff(expPill, bare, intArrayOf(0, 244, 526, 300)))
        assertEquals(0, diff(expPill, bare, intArrayOf(0, 0, 526, 204)))
        assertEquals(0, diff(expPill, bare, intArrayOf(370, 0, 526, 300)))
        // The expanded capsule reaches further left than the resting one around cx 263.
        assertEquals("rest pill must not reach x=172", bare.getPixel(172, 225), restPill.getPixel(172, 225))
        assertTrue("expanded pill must reach x=172", bare.getPixel(172, 225) != expPill.getPixel(172, 225))
        assertEquals("expanded pill must mirror on the right", bare.getPixel(354, 225), restPill.getPixel(354, 225))
        assertTrue("expanded pill must mirror on the right", bare.getPixel(354, 225) != expPill.getPixel(354, 225))
    }

    @Test
    fun nowPlayingPillDocksOnTheSleeveAboveTheCaption() {
        val plain = render(nowPlaying = true)
        val withPill = render(nowPlaying = true, volumePill = rest)
        val band = intArrayOf(178, 219, 350, 258)
        assertTrue("now playing pill must be visible", diff(withPill, plain, band) > 1000)
        assertSameOutside("now playing pill band", withPill, plain, band)
        // Caption capsule starts at y 259; nothing below it changes.
        assertEquals(0, diff(withPill, plain, intArrayOf(0, 258, 526, 300)))
    }

    @Test
    fun pillStillDrawsOnTheSafetySlateButToastStaysOwnSlot() {
        val slate = render(navigating = true, nav = sampleNav, health = RideHealthState.LINK_DOWN)
        val slatePill = render(navigating = true, nav = sampleNav, health = RideHealthState.LINK_DOWN, volumePill = rest)
        val band = intArrayOf(178, 204, 350, 244)
        assertTrue("pill must draw over the link-down slate", diff(slatePill, slate, band) > 1000)
        assertSameOutside("link-down pill band", slatePill, slate, band)

        val toastOnly = render(navigating = true, nav = sampleNav, mapsFrame = map, toast = "Wallpaper saved")
        val both = render(navigating = true, nav = sampleNav, mapsFrame = map, toast = "Wallpaper saved", volumePill = rest)
        assertEquals("toast pill area stays untouched by the volume pill", 0, diff(both, toastOnly, intArrayOf(56, 174, 470, 208)))
        assertTrue("volume pill still draws under the toast", diff(both, toastOnly, band) > 1000)
    }

    @Test
    fun renderVolumePillReviewSheets() {
        val dir = File("build/volume-pill-sheet").apply { mkdirs() }
        fun save(name: String, bmp: Bitmap) {
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        save("home-rest.png", render(linkLabel = "TailGunner · live", linkLive = true, batteryPct = 78, volumePill = rest))
        save("home-enter.png", render(linkLabel = "TailGunner · live", linkLive = true, batteryPct = 78, volumePill = expanded))
        save("home-adjust.png", render(linkLabel = "TailGunner · live", linkLive = true, batteryPct = 78, volumePill = rest.copy(readout = true, level = 8, pulse = 0.25f)))
        save("home-pulse.png", render(linkLabel = "TailGunner · live", linkLive = true, batteryPct = 78, volumePill = rest.copy(pulse = 0.85f)))
        save("nav-rest.png", render(navigating = true, nav = sampleNav, mapsFrame = map, linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, volumePill = rest))
        save("nav-enter.png", render(navigating = true, nav = sampleNav, mapsFrame = map, linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, volumePill = expanded))
        save("np-rest.png", render(nowPlaying = true, linkLabel = "TailGunner · live", linkLive = true, batteryPct = 78, volumePill = rest))
        save("nav-rest-madraschrome.png", render(theme = DashThemes.byId("madraschrome"), navigating = true, nav = sampleNav, mapsFrame = map, linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, volumePill = rest))
        assertTrue(File(dir, "home-rest.png").isFile && File(dir, "nav-rest.png").length() > 1000)
    }

    @Test
    fun levelBarReadoutAndPulseRespond() {
        val bare = render(navigating = true, nav = sampleNav, mapsFrame = map)
        val empty = render(navigating = true, nav = sampleNav, mapsFrame = map, volumePill = rest.copy(level = 0))
        val full = render(navigating = true, nav = sampleNav, mapsFrame = map, volumePill = rest.copy(level = 16))
        val barRect = intArrayOf(278, 222, 330, 228)
        assertTrue("bar fill must grow with the level", diff(empty, full, barRect) > 20)
        // A level readout swaps the label and still draws inside the capsule.
        val readout = render(navigating = true, nav = sampleNav, mapsFrame = map, volumePill = rest.copy(readout = true))
        assertTrue("readout must change the label slot", diff(readout, full, intArrayOf(210, 214, 280, 236)) > 20)
        // Pulse strengthens hairline, glyph and fill.
        val pulsed = render(navigating = true, nav = sampleNav, mapsFrame = map, volumePill = rest.copy(pulse = 1f))
        assertTrue("pulse must brighten the pill", diff(pulsed, full, null) > 50)
        // Fade alpha dims the whole pill (exit fade).
        val half = render(navigating = true, nav = sampleNav, mapsFrame = map, volumePill = rest.copy(alpha = 0.5f))
        assertTrue("fading pill differs from resting", diff(half, full, null) > 1000)
        assertEquals("nothing changes outside the pill band while fading",
            0, diff(half, bare, null) - diff(half, bare, intArrayOf(178, 204, 350, 244)))
    }
}
