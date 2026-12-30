package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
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
 * Stage 5 focused native-graphics tests for the three dash home presentation modes. Full stays the
 * exact default renderer; for Blue Hour and the Heritage editions, City keeps only the sky gradient
 * behind the normal home content and Minimal keeps only the clock on a flat theme background.
 * The nine bespoke studio Guerrilla colours instead layer Full = studio still-life scene, City = the old
 * Full signature sky (lights, pattern, motif, horizon, rings) plus the info layer, and Minimal =
 * the old City gradient plus the full info layer. Navigation/maps/turns/calls/toasts are identical
 * in every mode. Also writes `app/build/theme-sheet/mode-*.png` review frames.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class DashModeRenderTest {

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis
    private val blueHour = DashThemes.byId("bluehour")
    private val heritage = DashThemes.byId("madraschrome")
    private val studioThemes = DashThemes.all.filter { ThemeStudioArt.supports(it.id) }

    private val sampleMedia = MediaInfo(
        title = "Twilight Run",
        artist = "Guerrilla Sessions",
        album = "Monsoon EP",
        playing = true,
        packageName = "com.example.music",
        available = true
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

    private val ringingCall = CallInfo(CallPhase.RINGING, "Rider", fixedNow - 4_000L)
    private val mapColor = 0xFF20C040.toInt()
    private val map: Bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888).apply {
        eraseColor(mapColor)
    }
    private val wallpaper: Bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888).apply {
        eraseColor(0xFFFF00FF.toInt())
    }

    // Generous content boxes (dash pixels): clock, date, media card, idle hint and status row.
    private val clockRect = intArrayOf(100, 15, 426, 100)
    private val dateRect = intArrayOf(130, 99, 396, 121)
    private val mediaRect = intArrayOf(40, 138, 306, 224)
    private val hintRect = intArrayOf(150, 130, 310, 168)
    private val statusRect = intArrayOf(25, 266, 500, 295)

    private fun render(
        mode: DashMode = DashMode.FULL,
        theme: DashTheme = blueHour,
        wallpaper: Bitmap? = null,
        focusX: Float = 0.5f,
        focusY: Float = 0.5f,
        zoom: Float = 1f,
        media: MediaInfo = MediaInfo(),
        showDate: Boolean = true,
        clock24h: Boolean = true,
        now: Long = fixedNow,
        linkLabel: String = "Not connected",
        linkLive: Boolean = false,
        batteryPct: Int = -1,
        simulator: Boolean = false,
        call: CallInfo = CallInfo(),
        toast: String? = null,
        navigating: Boolean = false,
        nav: NavInfo = NavInfo(),
        mapsFrame: Bitmap? = null,
        health: RideHealthState = RideHealthState.LIVE,
        includeMode: Boolean = true
    ): Bitmap {
        val bmp = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888)
        val state = DashRenderer.FrameState(
            theme = theme,
            wallpaper = wallpaper,
            focusX = focusX,
            focusY = focusY,
            zoom = zoom,
            clock24h = clock24h,
            showDate = showDate,
            now = now,
            linkLabel = linkLabel,
            linkLive = linkLive,
            simulator = simulator,
            batteryPct = batteryPct,
            media = media,
            call = call,
            navigating = navigating,
            nav = nav,
            mapsFrame = mapsFrame,
            toast = toast,
            health = health
        )
        DashRenderer().draw(Canvas(bmp), if (includeMode) state.copy(mode = mode) else state)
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

    private fun luminance(c: Int): Int {
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        return (r * 3 + g * 6 + b) / 10
    }

    private fun assertRectColor(msg: String, b: Bitmap, rect: IntArray, color: Int) {
        val px = pixels(b)
        for (y in rect[1] until rect[3]) {
            for (x in rect[0] until rect[2]) {
                assertEquals("$msg at ($x,$y)", color, px[y * 526 + x])
            }
        }
    }

    // ------------------------------------------------------------------ FULL

    @Test
    fun fullIsTheDefaultAndExplicitFullMatchesItPixelForPixel() {
        assertEquals(DashMode.FULL, DashMode.entries.first())
        assertEquals(DashMode.FULL, SettingsSnapshot().dashMode)
        assertEquals(DashMode.FULL, DashRenderer.FrameState().mode)

        for (theme in DashThemes.all) {
            val defaulted = render(
                theme = theme,
                media = sampleMedia,
                linkLabel = "Simulator",
                linkLive = true,
                batteryPct = 78,
                simulator = true,
                includeMode = false
            )
            val explicitFull = render(
                theme = theme,
                mode = DashMode.FULL,
                media = sampleMedia,
                linkLabel = "Simulator",
                linkLive = true,
                batteryPct = 78,
                simulator = true
            )
            assertSamePixels("FULL default must match explicit FULL for ${theme.id}", defaulted, explicitFull)
        }

        val defaultWallpaper = render(
            wallpaper = wallpaper,
            media = sampleMedia,
            includeMode = false
        )
        val explicitWallpaper = render(
            mode = DashMode.FULL,
            wallpaper = wallpaper,
            media = sampleMedia
        )
        assertSamePixels("FULL wallpaper frame must match explicit FULL", defaultWallpaper, explicitWallpaper)
    }

    // ------------------------------------------------------------------ CITY

    @Test
    fun cityHomeDrawsOnlyTheSkyGradientAndIgnoresWallpaperAndDecoration() {
        for (theme in listOf(blueHour)) {
            val city = render(mode = DashMode.CITY, theme = theme)
            val px = pixels(city)

            // A paintSkyGradient canvas has a colour that depends only on y; these right-side
            // regions hold artwork, horizon or rings in FULL, so row-constant pixels prove none drew.
            val backgroundRects = listOf(
                intArrayOf(420, 0, 520, 120),
                intArrayOf(380, 105, 520, 135),
                intArrayOf(495, 150, 525, 265)
            )
            for (rect in backgroundRects) {
                for (y in rect[1] until rect[3]) {
                    val rowColor = px[y * 526 + rect[0]]
                    for (x in rect[0] + 1 until rect[2]) {
                        assertEquals(
                            "CITY background must be a pure vertical gradient at ($x,$y) on ${theme.id}",
                            rowColor,
                            px[y * 526 + x]
                        )
                    }
                }
            }
            assertNotEquals("CITY gradient still runs from bgTop to bgBottom", px[2 * 526 + 500], px[250 * 526 + 500])

            assertSamePixels(
                "CITY must ignore a wallpaper on ${theme.id}",
                city,
                render(mode = DashMode.CITY, theme = theme, wallpaper = wallpaper)
            )
            assertSamePixels(
                "CITY must ignore wallpaper focus/zoom on ${theme.id}",
                city,
                render(
                    mode = DashMode.CITY,
                    theme = theme,
                    wallpaper = wallpaper,
                    focusX = 0.15f,
                    focusY = 0.85f,
                    zoom = 2.2f
                )
            )
            val full = render(mode = DashMode.FULL, theme = theme)
            assertTrue(
                "CITY must drop FULL studio artwork on ${theme.id}",
                diffCount(city, full) > 10_000
            )
        }
    }

    @Test
    fun cityHomeKeepsClockDateMediaHintAndStatus() {
        val city = render(mode = DashMode.CITY)

        val city12 = render(mode = DashMode.CITY, clock24h = false)
        assertTrue("CITY draws the clock", diffCount(city, city12, clockRect) > 100)
        assertEquals("CITY clock changes stay in the clock area", 0, diffCount(city, city12) - diffCount(city, city12, clockRect))

        val noDate = render(mode = DashMode.CITY, showDate = false)
        assertTrue("CITY draws the date", diffCount(city, noDate, dateRect) > 100)
        assertEquals("CITY date toggle stays in the date area", 0, diffCount(city, noDate) - diffCount(city, noDate, dateRect))

        val mediaA = render(mode = DashMode.CITY, media = sampleMedia)
        val mediaB = render(mode = DashMode.CITY, media = sampleMedia.copy(title = "Monsoon Run", artist = "Other Rider"))
        assertTrue("CITY draws the media card", diffCount(mediaA, mediaB, mediaRect) > 100)
        assertEquals("CITY media changes stay on the card", 0, diffCount(mediaA, mediaB) - diffCount(mediaA, mediaB, mediaRect))

        // Idle CITY still paints the gradient rule and "Ready when you are" hint.
        val idlePx = pixels(city)
        var hintPixels = 0
        for (y in hintRect[1] until hintRect[3]) {
            val rowBackground = idlePx[y * 526 + 10]
            for (x in hintRect[0] until hintRect[2]) {
                if (idlePx[y * 526 + x] != rowBackground) hintPixels++
            }
        }
        assertTrue("CITY idle home keeps its hint", hintPixels > 100)

        val withStatus = render(
            mode = DashMode.CITY,
            linkLabel = "Google Maps · live",
            linkLive = true,
            batteryPct = 78,
            simulator = true
        )
        assertTrue("CITY draws the status row", diffCount(city, withStatus, statusRect) > 100)
        assertEquals("CITY status changes stay on the status row", 0, diffCount(city, withStatus) - diffCount(city, withStatus, statusRect))
    }

    // ------------------------------------------------------------------ MINIMAL

    @Test
    fun minimalHomeIsPlainBgBottomWithOnlyTheClock() {
        val bg = blueHour.bgBottom
        val featureful = render(
            mode = DashMode.MINIMAL,
            media = sampleMedia,
            showDate = true,
            linkLabel = "Google Maps · live",
            linkLive = true,
            batteryPct = 78,
            simulator = true,
            wallpaper = wallpaper
        )
        val bare = render(
            mode = DashMode.MINIMAL,
            media = MediaInfo(),
            showDate = false,
            linkLive = false,
            batteryPct = -1,
            simulator = false
        )
        assertSamePixels("MINIMAL ignores date, media, hint, status and wallpaper", featureful, bare)

        val px = pixels(bare)
        var outsideClockNotBg = 0
        var clockPixels = 0
        var brightClockPixels = 0
        for (y in 0 until 300) {
            for (x in 0 until 526) {
                val c = px[y * 526 + x]
                val inClock = x >= clockRect[0] && x < clockRect[2] && y >= clockRect[1] && y < clockRect[3]
                if (!inClock) {
                    if (c != bg) outsideClockNotBg++
                } else if (c != bg) {
                    clockPixels++
                    if (luminance(c) > 130) brightClockPixels++
                }
            }
        }
        assertEquals("MINIMAL must leave every pixel outside the clock at plain bgBottom", 0, outsideClockNotBg)
        assertTrue("MINIMAL still draws the clock", clockPixels > 500)
        assertTrue("MINIMAL clock ink stays bright", brightClockPixels > 200)

        assertRectColor("MINIMAL date area must be plain background", bare, dateRect, bg)
        assertRectColor("MINIMAL media area must be plain background", bare, mediaRect, bg)
        assertRectColor("MINIMAL hint area must be plain background", bare, hintRect, bg)
        assertRectColor("MINIMAL status area must be plain background", bare, statusRect, bg)

        val minimal12 = render(mode = DashMode.MINIMAL, clock24h = false)
        assertTrue("MINIMAL keeps the 12/24 h clock choice", diffCount(bare, minimal12, clockRect) > 100)
        assertEquals("MINIMAL clock changes stay in the clock area", 0, diffCount(bare, minimal12) - diffCount(bare, minimal12, clockRect))

        // The plain background follows the active theme's bgBottom.
        val heritageMinimal = render(mode = DashMode.MINIMAL, theme = heritage)
        val heritagePx = pixels(heritageMinimal)
        assertEquals("MINIMAL uses the theme's bgBottom", heritage.bgBottom, heritagePx[5 * 526 + 5])
        assertNotEquals("different theme gives a different plain background", bg, heritagePx[5 * 526 + 5])
    }

    // ------------------------------------------------------------------ studio re-layering

    @Test
    fun blueHourAndHeritageKeepLegacyModeSemantics() {
        for (theme in DashThemes.all.filter { !ThemeStudioArt.supports(it.id) && !LiquidChromeArt.isTheme(it.id) }) {
            // Legacy City: a pure vertical gradient, with no motif, pattern, horizon or rings.
            val city = render(mode = DashMode.CITY, theme = theme)
            val px = pixels(city)
            for (rect in listOf(
                intArrayOf(420, 0, 520, 120),
                intArrayOf(380, 105, 520, 135),
                intArrayOf(495, 150, 525, 265)
            )) {
                for (y in rect[1] until rect[3]) {
                    for (x in rect[0] + 1 until rect[2]) {
                        assertEquals(
                            "Legacy CITY must stay a pure gradient at ($x,$y) on ${theme.id}",
                            px[y * 526 + rect[0]],
                            px[y * 526 + x]
                        )
                    }
                }
            }
            assertSamePixels(
                "Legacy CITY ignores wallpaper on ${theme.id}",
                city,
                render(mode = DashMode.CITY, theme = theme, wallpaper = wallpaper)
            )
            assertTrue(
                "Legacy CITY drops FULL artwork on ${theme.id}",
                diffCount(city, render(mode = DashMode.FULL, theme = theme)) > 10_000
            )

            // Legacy Minimal: exact flat bgBottom outside the clock, keeping only the clock.
            val minimal = render(
                mode = DashMode.MINIMAL,
                theme = theme,
                media = sampleMedia,
                showDate = true,
                linkLabel = "Google Maps · live",
                linkLive = true,
                batteryPct = 78,
                wallpaper = wallpaper
            )
            val mp = pixels(minimal)
            var outsideClock = 0
            var clockPixels = 0
            for (y in 0 until 300) {
                for (x in 0 until 526) {
                    val c = mp[y * 526 + x]
                    val inClock = x >= clockRect[0] && x < clockRect[2] &&
                        y >= clockRect[1] && y < clockRect[3]
                    if (!inClock && c != theme.bgBottom) outsideClock++
                    if (inClock && c != theme.bgBottom) clockPixels++
                }
            }
            assertEquals("Legacy MINIMAL stays flat outside clock on ${theme.id}", 0, outsideClock)
            assertTrue("Legacy MINIMAL still draws the clock on ${theme.id}", clockPixels > 500)
        }
    }

    @Test
    fun studioThemesLayerFullAsBikeStudioCityAsOldFullAndMinimalAsOldCity() {
        for (theme in studioThemes) {
            val full = render(mode = DashMode.FULL, theme = theme)
            val city = render(mode = DashMode.CITY, theme = theme)
            val minimal = render(mode = DashMode.MINIMAL, theme = theme)
            val cityPx = pixels(city)
            val minPx = pixels(minimal)

            // FULL is the new bespoke studio still-life scene, clearly different from both lower layers.
            assertTrue("Studio FULL drops City sky on ${theme.id}", diffCount(full, city) > 10_000)
            assertTrue("Studio FULL drops Minimal layer on ${theme.id}", diffCount(full, minimal) > 10_000)
            // CITY is the old FULL signature sky: decorated, not the plain gradient Minimal uses.
            var cityArtPixels = 0
            for (rect in listOf(
                intArrayOf(420, 0, 520, 120),
                intArrayOf(380, 105, 520, 135),
                intArrayOf(495, 150, 525, 265)
            )) {
                for (y in rect[1] until rect[3]) {
                    val rowColor = cityPx[y * 526 + rect[0]]
                    for (x in rect[0] + 1 until rect[2]) {
                        if (cityPx[y * 526 + x] != rowColor) cityArtPixels++
                    }
                }
            }
            assertTrue("Studio CITY keeps old FULL signature artwork on ${theme.id}", cityArtPixels > 15_000)
            assertTrue("Studio CITY is not just the Minimal gradient on ${theme.id}", diffCount(city, minimal) > 8_000)
            // CITY and MINIMAL both ignore a wallpaper; FULL lets a wallpaper override the studio.
            assertSamePixels(
                "Studio CITY ignores wallpaper on ${theme.id}",
                city,
                render(mode = DashMode.CITY, theme = theme, wallpaper = wallpaper)
            )
            assertSamePixels(
                "Studio CITY ignores wallpaper focus/zoom on ${theme.id}",
                city,
                render(
                    mode = DashMode.CITY, theme = theme, wallpaper = wallpaper,
                    focusX = 0.15f, focusY = 0.85f, zoom = 2.2f
                )
            )
            assertSamePixels(
                "Studio MINIMAL ignores wallpaper on ${theme.id}",
                minimal,
                render(mode = DashMode.MINIMAL, theme = theme, wallpaper = wallpaper)
            )
            assertTrue(
                "Studio FULL lets the rider's wallpaper override the studio on ${theme.id}",
                diffCount(full, render(mode = DashMode.FULL, theme = theme, wallpaper = wallpaper)) > 10_000
            )

            // MINIMAL keeps the vertical sky gradient, not the old flat bgBottom.
            assertNotEquals(
                "Studio MINIMAL is no longer flat bgBottom on ${theme.id}",
                theme.bgBottom,
                minPx[5 * 526 + 5]
            )
            for (y in 0 until 130) {
                assertEquals(
                    "Studio MINIMAL background stays a vertical gradient on ${theme.id} at y=$y",
                    minPx[y * 526 + 500],
                    minPx[y * 526 + 520]
                )
            }
            assertNotEquals(
                "Studio MINIMAL gradient runs top to bottom on ${theme.id}",
                minPx[2 * 526 + 500],
                minPx[250 * 526 + 500]
            )
        }
    }

    @Test
    fun studioMinimalKeepsTheFullInfoLayerIncludingDateMediaHintAndStatus() {
        for (theme in studioThemes) {
            val base = render(mode = DashMode.MINIMAL, theme = theme)

            val clock12 = render(mode = DashMode.MINIMAL, theme = theme, clock24h = false)
            assertTrue("Studio MINIMAL draws the clock on ${theme.id}", diffCount(base, clock12, clockRect) > 100)
            assertEquals(
                "Studio MINIMAL clock stays in its area on ${theme.id}",
                0, diffCount(base, clock12) - diffCount(base, clock12, clockRect)
            )

            val noDate = render(mode = DashMode.MINIMAL, theme = theme, showDate = false)
            assertTrue("Studio MINIMAL draws the date on ${theme.id}", diffCount(base, noDate, dateRect) > 100)
            assertEquals(
                "Studio MINIMAL date stays in its area on ${theme.id}",
                0, diffCount(base, noDate) - diffCount(base, noDate, dateRect)
            )

            val mediaA = render(mode = DashMode.MINIMAL, theme = theme, media = sampleMedia)
            val mediaB = render(mode = DashMode.MINIMAL, theme = theme, media = sampleMedia.copy(title = "Monsoon Run"))
            assertTrue("Studio MINIMAL draws the media card on ${theme.id}", diffCount(mediaA, mediaB, mediaRect) > 100)
            assertEquals(
                "Studio MINIMAL media stays on its card on ${theme.id}",
                0, diffCount(mediaA, mediaB) - diffCount(mediaA, mediaB, mediaRect)
            )

            var hintPixels = 0
            val px = pixels(base)
            for (y in hintRect[1] until hintRect[3]) {
                val rowBg = px[y * 526 + 10]
                for (x in hintRect[0] until hintRect[2]) {
                    if (px[y * 526 + x] != rowBg) hintPixels++
                }
            }
            assertTrue("Studio MINIMAL idle home keeps its hint on ${theme.id}", hintPixels > 100)

            val withStatus = render(
                mode = DashMode.MINIMAL, theme = theme,
                linkLabel = "Google Maps · live", linkLive = true, batteryPct = 78, simulator = true
            )
            assertTrue("Studio MINIMAL draws the status row on ${theme.id}", diffCount(base, withStatus, statusRect) > 100)
            assertEquals(
                "Studio MINIMAL status stays on its row on ${theme.id}",
                0, diffCount(base, withStatus) - diffCount(base, withStatus, statusRect)
            )
        }
    }

    // ------------------------------------------------------------------ navigation + precedence

    @Test
    fun navigationMapsOverlayCallsAndToastsAreIdenticalAcrossModes() {
        for (health in RideHealthState.values()) {
            val full = render(
                mode = DashMode.FULL,
                navigating = true,
                mapsFrame = map,
                nav = sampleNav,
                health = health,
                call = ringingCall,
                toast = "Maps back on phone",
                media = sampleMedia,
                wallpaper = wallpaper
            )
            val fullNoMap = render(
                mode = DashMode.FULL,
                navigating = true,
                mapsFrame = null,
                nav = sampleNav,
                health = health,
                call = ringingCall,
                toast = "Maps back on phone"
            )
            for (mode in listOf(DashMode.CITY, DashMode.MINIMAL)) {
                val other = render(
                    mode = mode,
                    navigating = true,
                    mapsFrame = map,
                    nav = sampleNav,
                    health = health,
                    call = ringingCall,
                    toast = "Maps back on phone",
                    media = sampleMedia,
                    wallpaper = wallpaper
                )
                assertSamePixels("$health navigation must ignore $mode", full, other)

                val otherNoMap = render(
                    mode = mode,
                    navigating = true,
                    mapsFrame = null,
                    nav = sampleNav,
                    health = health,
                    call = ringingCall,
                    toast = "Maps back on phone"
                )
                assertSamePixels("$health navigation without a map frame must ignore $mode", fullNoMap, otherNoMap)
            }
        }

        // Live navigation without call/toast also ignores the home mode.
        val live = render(mode = DashMode.FULL, navigating = true, mapsFrame = map, nav = sampleNav)
        for (mode in listOf(DashMode.CITY, DashMode.MINIMAL)) {
            val other = render(mode = mode, navigating = true, mapsFrame = map, nav = sampleNav)
            assertSamePixels("LIVE navigation must ignore $mode", live, other)
        }
    }

    @Test
    fun callPillAndToastKeepPrecedenceOnHomeInEveryMode() {
        val callRect = intArrayOf(116, 20, 410, 104)
        val toastRect = intArrayOf(56, 172, 470, 214)
        val toast = "Maps back on phone"

        for (mode in DashMode.entries) {
            val base = render(mode = mode)
            val withCall = render(mode = mode, call = ringingCall)
            val withToast = render(mode = mode, toast = toast)
            val withBoth = render(mode = mode, call = ringingCall, toast = toast)

            assertTrue("$mode: call pill is drawn", diffCount(base, withCall, callRect) > 500)
            assertTrue("$mode: toast is drawn", diffCount(base, withToast, toastRect) > 500)
            assertEquals(
                "$mode: toast stays inside its pill area",
                0,
                diffCount(base, withToast) - diffCount(base, withToast, toastRect)
            )
            assertTrue("$mode: call pill stays on top with toast", diffCount(withToast, withBoth, callRect) > 500)
            assertTrue("$mode: toast stays on top with call", diffCount(withCall, withBoth, toastRect) > 500)
            assertEquals(
                "$mode: toast with call stays inside its pill area",
                0,
                diffCount(withCall, withBoth) - diffCount(withCall, withBoth, toastRect)
            )
        }

        // Blue Hour MINIMAL has no media/hint to hide under a call, so the pill touches only its own area.
        val minimalBase = render(mode = DashMode.MINIMAL)
        val minimalCall = render(mode = DashMode.MINIMAL, call = ringingCall)
        assertEquals(
            "MINIMAL: call pill changes only its own area",
            0,
            diffCount(minimalBase, minimalCall) - diffCount(minimalBase, minimalCall, callRect)
        )
    }

    // ------------------------------------------------------------------ review sheet

    @Test
    fun renderBlueHourModeReviewImages() {
        val dir = File("build/theme-sheet").apply { mkdirs() }
        fun save(bmp: Bitmap, name: String) {
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val fullMedia = render(mode = DashMode.FULL, media = sampleMedia)
        val cityMedia = render(mode = DashMode.CITY, media = sampleMedia)
        val minimalMedia = render(mode = DashMode.MINIMAL, media = sampleMedia)
        val fullIdle = render(mode = DashMode.FULL)
        val cityIdle = render(mode = DashMode.CITY)
        val minimalIdle = render(mode = DashMode.MINIMAL)

        save(fullMedia, "mode-full-bluehour.png")
        save(cityMedia, "mode-city-bluehour.png")
        save(minimalMedia, "mode-minimal-bluehour.png")
        save(fullIdle, "mode-full-bluehour-idle.png")
        save(cityIdle, "mode-city-bluehour-idle.png")
        save(minimalIdle, "mode-minimal-bluehour-idle.png")

        val frames = listOf(fullMedia, cityMedia, minimalMedia, fullIdle, cityIdle, minimalIdle)
        val sheet = Bitmap.createBitmap(526 * 3, 300 * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        for ((i, frame) in frames.withIndex()) {
            canvas.drawBitmap(frame, ((i % 3) * 526).toFloat(), ((i / 3) * 300).toFloat(), null)
        }
        save(sheet, "mode-sheet.png")
        assertTrue(File(dir, "mode-sheet.png").isFile)
    }

    @Test
    fun renderStudioThemeModeReviewImages() {
        val dir = File("build/theme-sheet").apply { mkdirs() }
        fun save(bmp: Bitmap, name: String) {
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        val reviewThemes = DashThemes.all.filter {
            ThemeStudioArt.supports(it.id) || LiquidChromeArt.isTheme(it.id)
        }
        for (theme in reviewThemes) {
            val full = render(mode = DashMode.FULL, theme = theme, media = sampleMedia)
            val city = render(mode = DashMode.CITY, theme = theme, media = sampleMedia)
            val minimal = render(mode = DashMode.MINIMAL, theme = theme, media = sampleMedia)
            val fullIdle = render(mode = DashMode.FULL, theme = theme)

            save(full, "mode-full-${theme.id}.png")
            save(city, "mode-city-${theme.id}.png")
            save(minimal, "mode-minimal-${theme.id}.png")
            save(fullIdle, "mode-full-${theme.id}-idle.png")

            val sheet = Bitmap.createBitmap(526 * 3, 300, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(sheet)
            for ((i, frame) in listOf(full, city, minimal).withIndex()) {
                canvas.drawBitmap(frame, (i * 526).toFloat(), 0f, null)
            }
            save(sheet, "mode-sheet-${theme.id}.png")
        }
        assertTrue(File(dir, "mode-sheet-cobaltcrest.png").isFile)
        assertTrue(File(dir, "mode-sheet-apexnoir.png").isFile)
    }
}
