package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import kotlin.math.hypot

/**
 * Focused Robolectric native-graphics tests for Stage 3 safety rendering:
 * LINK_DOWN slate, MAP_STALE scrim + warning, GUIDANCE_STALE suppressed guidance, UPDATING chip,
 * OFF_DASH preview neutrality, call/toast precedence and round-glass bounds. Also writes
 * `app/build/theme-sheet/safety-*.png` and `safety-sheet.png` for visual review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SafetyRenderTest {

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis
    private val theme = DashThemes.byId(DashThemes.DEFAULT_ID)
    private val mapColor = 0xFF20C040.toInt()
    private val map: Bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888).apply {
        eraseColor(mapColor)
    }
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
    private val ringingCall = CallInfo(CallPhase.RINGING, "Rider", fixedNow - 4_000L)

    private fun render(
        health: RideHealthState = RideHealthState.LIVE,
        navigating: Boolean = true,
        mapsFrame: Bitmap? = map,
        nav: NavInfo = sampleNav,
        call: CallInfo = CallInfo(),
        toast: String? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888)
        DashRenderer().draw(
            Canvas(bmp),
            DashRenderer.FrameState(
                theme = theme,
                now = fixedNow,
                linkLabel = "Google Maps · live",
                linkLive = true,
                batteryPct = 78,
                call = call,
                navigating = navigating,
                nav = nav,
                mapsFrame = mapsFrame,
                mapsSrc = null,
                toast = toast,
                health = health
            )
        )
        return bmp
    }

    private fun pixels(b: Bitmap): IntArray {
        val a = IntArray(b.width * b.height)
        b.getPixels(a, 0, b.width, 0, 0, b.width, b.height)
        return a
    }

    private fun assertSamePixels(msg: String, a: Bitmap, b: Bitmap) {
        assertTrue(msg, pixels(a).contentEquals(pixels(b)))
    }

    private fun diffCount(a: Bitmap, b: Bitmap, rect: IntArray? = null): Int {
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

    private fun brightCount(a: Bitmap, rect: IntArray? = null): Int {
        val pa = pixels(a)
        var n = 0
        for (y in 0 until 300) {
            for (x in 0 until 526) {
                if (rect != null && (x < rect[0] || x >= rect[2] || y < rect[1] || y >= rect[3])) continue
                if (luminance(pa[y * 526 + x]) > 130) n++
            }
        }
        return n
    }

    private fun luminance(c: Int): Int {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        return (r * 3 + g * 6 + b) / 10
    }

    private fun insideGlass(x: Float, y: Float): Boolean =
        hypot(x - 262f, y - 263f) < 264f

    private fun assertRectInsideGlass(name: String, rect: FloatArray) {
        val xs = floatArrayOf(rect[0], rect[2])
        val ys = floatArrayOf(rect[1], rect[3])
        for (x in xs) for (y in ys) {
            assertTrue("$name corner ($x,$y) must stay inside round glass", insideGlass(x, y))
        }
    }

    // ------------------------------------------------------------------ states

    @Test
    fun offDashIsNeutralAndHomeIgnoresHealth() {
        val live = render(RideHealthState.LIVE)
        val offDash = render(RideHealthState.OFF_DASH)
        assertSamePixels("OFF_DASH must not alter normal live navigation", live, offDash)

        val homeLive = render(health = RideHealthState.LIVE, navigating = false, mapsFrame = null)
        for (health in RideHealthState.values()) {
            val home = render(health = health, navigating = false, mapsFrame = null)
            assertSamePixels("$health must not alter home rendering", homeLive, home)
        }
    }

    @Test
    fun guidanceStaleKeepsFreshMapButSuppressesStaleGuidanceAndEta() {
        val mapOnly = render(health = RideHealthState.LIVE, nav = NavInfo())
        val stale = render(health = RideHealthState.GUIDANCE_STALE)
        assertSamePixels("GUIDANCE_STALE must keep the map without turn/road/ETA", mapOnly, stale)

        val live = render(health = RideHealthState.LIVE)
        assertTrue("LIVE navigation draws guidance", diffCount(live, stale) > 500)
    }

    @Test
    fun mapStaleScrimsMapAndWarningSuppressesTurnRoadAndEta() {
        val stale = render(health = RideHealthState.MAP_STALE)
        val staleEmpty = render(health = RideHealthState.MAP_STALE, nav = NavInfo())
        assertSamePixels("MAP_STALE must not draw turn/road/ETA", stale, staleEmpty)

        val mapOnly = render(health = RideHealthState.LIVE, nav = NavInfo())
        assertTrue("MAP_STALE visibly differs from a clean map", diffCount(stale, mapOnly) > 2_000)

        // Map pixel away from the warning card is darkened by the scrim.
        val stalePx = pixels(stale)
        val mapPx = pixels(mapOnly)
        val probe = 270 * 526 + 263
        assertTrue("map is scrimmed", luminance(stalePx[probe]) < luminance(mapPx[probe]) * 0.6f)

        // Warning card carries bright warning copy, and the card sits inside the round glass.
        val card = intArrayOf(
            DashRenderer.SAFETY_CARD_LEFT.toInt(), DashRenderer.SAFETY_CARD_TOP.toInt(),
            DashRenderer.SAFETY_CARD_RIGHT.toInt(), DashRenderer.SAFETY_CARD_BOTTOM.toInt()
        )
        assertTrue("MAP NOT UPDATING warning is visible", brightCount(stale, card) > 80)
        assertEquals("no bright content outside the warning card", 0, brightCount(stale) - brightCount(stale, card))
    }

    @Test
    fun linkDownShowsSafeSlateInsteadOfHeldMapAndGuidance() {
        val withMapAndNav = render(health = RideHealthState.LINK_DOWN)
        val bare = render(health = RideHealthState.LINK_DOWN, mapsFrame = null, nav = NavInfo())
        assertSamePixels("LINK_DOWN must ignore held map and turn guidance", withMapAndNav, bare)

        val live = render(health = RideHealthState.LIVE)
        assertTrue("LINK_DOWN replaces the live map", diffCount(withMapAndNav, live) > 10_000)

        val px = pixels(withMapAndNav)
        assertEquals("held map colour must not appear in the slate", 0, px.count { it == mapColor })

        val card = intArrayOf(
            DashRenderer.SAFETY_CARD_LEFT.toInt(), DashRenderer.SAFETY_CARD_TOP.toInt(),
            DashRenderer.SAFETY_CARD_RIGHT.toInt(), DashRenderer.SAFETY_CARD_BOTTOM.toInt()
        )
        assertTrue("reconnecting card text is visible", brightCount(withMapAndNav, card) > 80)
        assertEquals("no bright content outside the card", 0, brightCount(withMapAndNav) - brightCount(withMapAndNav, card))

        // Every rendered bright pixel (text/border) sits inside the round glass.
        for (y in 0 until 300) for (x in 0 until 526) {
            if (luminance(px[y * 526 + x]) > 100) {
                assertTrue("bright pixel ($x,$y) must be inside round glass", insideGlass(x.toFloat(), y.toFloat()))
            }
        }
    }

    @Test
    fun updatingKeepsCurrentContentAndAddsOnlySmallChip() {
        val chip = intArrayOf(
            DashRenderer.UPDATING_CHIP_LEFT.toInt(), DashRenderer.UPDATING_CHIP_TOP.toInt(),
            DashRenderer.UPDATING_CHIP_RIGHT.toInt(), DashRenderer.UPDATING_CHIP_BOTTOM.toInt()
        )
        // Allow 2 px for the anti-aliased rounded stroke around the chip bounds.
        val chipBounds = intArrayOf(chip[0] - 2, chip[1] - 2, chip[2] + 2, chip[3] + 2)
        val live = render(health = RideHealthState.LIVE)
        val updating = render(health = RideHealthState.UPDATING)
        assertEquals("only the chip area changes", diffCount(live, updating, chipBounds), diffCount(live, updating))
        assertTrue("Updating map chip is drawn", diffCount(live, updating, chip) > 200)

        val liveEmpty = render(health = RideHealthState.LIVE, nav = NavInfo())
        val updatingEmpty = render(health = RideHealthState.UPDATING, nav = NavInfo())
        assertEquals("map itself is unchanged", diffCount(liveEmpty, updatingEmpty, chipBounds), diffCount(liveEmpty, updatingEmpty))
        assertTrue("chip appears even without active nav", diffCount(liveEmpty, updatingEmpty, chip) > 200)
    }

    @Test
    fun callAndToastKeepPrecedenceInEverySafetyState() {
        // 2 px margin for the anti-aliased rounded panel strokes.
        val callRect = intArrayOf(116, 20, 410, 104)
        val toastRect = intArrayOf(58, 174, 468, 212)
        for (health in RideHealthState.values()) {
            val base = render(health = health)
            val withCall = render(health = health, call = ringingCall)
            val withToast = render(health = health, toast = "Maps back on phone")
            val withBoth = render(health = health, call = ringingCall, toast = "Maps back on phone")

            assertTrue("$health: call pill is drawn", diffCount(base, withCall, callRect) > 500)
            assertEquals("$health: call pill stays inside its pill area", 0, diffCount(base, withCall) - diffCount(base, withCall, callRect))

            assertTrue("$health: toast is drawn", diffCount(base, withToast, toastRect) > 500)
            assertEquals("$health: toast stays inside its toast area", 0, diffCount(base, withToast) - diffCount(base, withToast, toastRect))

            assertTrue("$health: call stays on top with toast", diffCount(withToast, withBoth, callRect) > 500)
            assertTrue("$health: toast stays on top with call", diffCount(withCall, withBoth, toastRect) > 500)
        }
    }

    @Test
    fun safetyCardAndChipGeometryStayInsideRoundGlass() {
        assertRectInsideGlass(
            "safety card",
            floatArrayOf(
                DashRenderer.SAFETY_CARD_LEFT, DashRenderer.SAFETY_CARD_TOP,
                DashRenderer.SAFETY_CARD_RIGHT, DashRenderer.SAFETY_CARD_BOTTOM
            )
        )
        assertRectInsideGlass(
            "updating chip",
            floatArrayOf(
                DashRenderer.UPDATING_CHIP_LEFT, DashRenderer.UPDATING_CHIP_TOP,
                DashRenderer.UPDATING_CHIP_RIGHT, DashRenderer.UPDATING_CHIP_BOTTOM
            )
        )
    }

    // ------------------------------------------------------------------ render sheet

    @Test
    fun renderSafetySheets() {
        val dir = File("build/theme-sheet").apply { mkdirs() }
        fun save(bmp: Bitmap, name: String) {
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        val live = render(RideHealthState.LIVE)
        val updating = render(RideHealthState.UPDATING)
        val guidance = render(RideHealthState.GUIDANCE_STALE)
        val stale = render(RideHealthState.MAP_STALE)
        val linkDown = render(RideHealthState.LINK_DOWN)
        val linkDownCall = render(RideHealthState.LINK_DOWN, call = ringingCall, toast = "Maps back on phone")
        save(live, "safety-live.png")
        save(updating, "safety-updating.png")
        save(guidance, "safety-guidance-stale.png")
        save(stale, "safety-map-stale.png")
        save(linkDown, "safety-link-down.png")
        save(linkDownCall, "safety-link-down-call-toast.png")
        save(render(RideHealthState.MAP_STALE, toast = "Maps back on phone"), "safety-map-stale-toast.png")

        // Contact sheet: 2 columns x 3 rows of the safety frames.
        val frames = listOf(live, updating, guidance, stale, linkDown, linkDownCall)
        val sheet = Bitmap.createBitmap(526 * 2, 300 * 3, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        for ((i, frame) in frames.withIndex()) {
            canvas.drawBitmap(frame, ((i % 2) * 526).toFloat(), ((i / 2) * 300).toFloat(), null)
        }
        save(sheet, "safety-sheet.png")
        assertTrue(File(dir, "safety-sheet.png").isFile)
        assertFalse(frames.isEmpty())
    }
}
