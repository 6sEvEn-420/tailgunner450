package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Liquid Chrome (`quicksilver`): live procedural studio, exact baked PNGs and AGSL source. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xhdpi")
class LiquidChromeArtTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val dir = File("build/theme-sheet").apply { mkdirs() }

    @Test
    fun quicksilverIsProceduralNotAPhotographicStudio() {
        assertTrue(LiquidChromeArt.isTheme("quicksilver"))
        assertFalse(LiquidChromeArt.isTheme("cobaltcrest"))
        assertFalse(ThemeStudioArt.supports("quicksilver"))
        assertTrue(runCatching { ThemeStudioArt.entry("quicksilver") }.isFailure)
        assertTrue(runCatching { ThemeStudioCardArt.image("quicksilver") }.isFailure)
    }

    @Test
    fun agslProgramCompilesAndAcceptsUniforms() {
        val shader = LiquidChromeArt.compileForTest()
        assertNotNull(shader)
        shader.setFloatUniform("iResolution", 526f, 300f)
        shader.setFloatUniform("iTime", 2.4f)
        shader.setFloatUniform("uYShift", 0f)
    }

    @Test
    fun liveShadersRefuseSoftwareCanvasSoCallersUseTheBakedPng() {
        val live = LiquidChromeArt.newLiveShaders()
        assertNotNull(live)
        val software = Bitmap.createBitmap(64, 40, Bitmap.Config.ARGB_8888)
        assertFalse(live!!.draw(AndroidCanvas(software), 64, 40, 1.5f))
        software.recycle()
    }

    @Test
    fun bakedArtIsExactCachedAndDetailed() {
        LiquidChromeArt.clearImagesForTest()
        val dash = LiquidChromeArt.dashBitmap
        assertEquals(526, dash.width)
        assertEquals(300, dash.height)
        assertSame("warm dash lookup reuses the decoded exact PNG", dash, LiquidChromeArt.dashBitmap)

        val hero = LiquidChromeArt.heroImage
        assertEquals(1052, hero.width)
        assertEquals(600, hero.height)
        val card = LiquidChromeArt.cardImage
        assertEquals(448, card.width)
        assertEquals(448, card.height)
        val mark = LiquidChromeArt.markImage
        assertEquals(192, mark.width)
        assertEquals(192, mark.height)
        assertEquals("mark PNG is circularly clipped", 0, mark.asAndroidBitmap().getPixel(2, 2) ushr 24)
        assertEquals(255, mark.asAndroidBitmap().getPixel(96, 96) ushr 24)

        // Opaque, not blank, broad luminance range (dark graphite wall through white chrome),
        // and a visible icy-blue accent from the rim light and floor reflections.
        var minLum = 255
        var maxLum = 0
        var bright = 0
        var cool = 0
        for (y in 0 until dash.height step 2) {
            for (x in 0 until dash.width step 2) {
                val c = dash.getPixel(x, y)
                assertEquals("opaque frame", 255, c ushr 24)
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = (r * 30 + g * 59 + b * 11) / 100
                if (lum < minLum) minLum = lum
                if (lum > maxLum) maxLum = lum
                if (lum > 200) bright++
                if (b - r > 20 && b > 60) cool++
            }
        }
        assertTrue("graphite shadows present (min lum $minLum)", minLum < 40)
        assertTrue("chrome highlights present (max lum $maxLum)", maxLum > 225)
        assertTrue("enough bright chrome pixels: $bright", bright > 120)
        assertTrue("icy blue accents present: $cool", cool > 400)

        FileOutputStream(File(dir, "liquid-chrome-dash.png")).use {
            dash.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        FileOutputStream(File(dir, "liquid-chrome-card.png")).use {
            card.asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun animatedDashWallpaperSettingPersists() {
        val before = AppSettings.current.liveDashWallpaper
        try {
            AppSettings.setLiveDashWallpaper(false)
            assertFalse(AppSettings.current.liveDashWallpaper)
            AppSettings.setLiveDashWallpaper(true)
            assertTrue(AppSettings.current.liveDashWallpaper)
        } finally {
            AppSettings.setLiveDashWallpaper(before)
        }
    }

    @Test
    fun animatedDashWallpaperUsesExactPngOnSoftwareCanvas() {
        val theme = DashThemes.byId(LiquidChromeArt.THEME_ID)
        val now = java.util.GregorianCalendar(
            2026, java.util.Calendar.DECEMBER, 29, 9, 41, 0
        ).timeInMillis
        fun draw(live: Boolean, phase: Float): Bitmap {
            val frame = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
            DashRenderer().draw(
                AndroidCanvas(frame),
                DashRenderer.FrameState(
                    theme = theme,
                    now = now,
                    linkLabel = "Simulator",
                    linkLive = true,
                    simulator = true,
                    batteryPct = 78,
                    mode = DashMode.FULL,
                    liveWallpaper = live,
                    livePhase = phase
                )
            )
            return frame
        }
        val blank = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        val baked = draw(live = false, phase = 0f)
        assertFalse("procedural Full-mode frame must not be blank", baked.sameAs(blank))
        assertTrue("static mode renders the exact baked PNG path", draw(live = true, phase = 0f).sameAs(baked))
        assertTrue("software canvas falls back to the same PNG regardless of live phase", draw(live = true, phase = 12.5f).sameAs(baked))
        val bitmap = LiquidChromeArt.dashBitmap
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, "mode-full-quicksilver.png")).use {
            baked.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        assertEquals(LiquidChromeArt.DASH_WIDTH, bitmap.width)
    }

    @Test
    fun liveDashPreviewPaintsOverlayOverTheLiveStudioBackdrop() {
        val theme = DashThemes.byId(LiquidChromeArt.THEME_ID)
        val now = java.util.GregorianCalendar(
            2026, java.util.Calendar.DECEMBER, 29, 9, 41, 0
        ).timeInMillis
        val overlay = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        DashRenderer().draw(
            AndroidCanvas(overlay),
            DashRenderer.FrameState(
                theme = theme,
                now = now,
                linkLabel = "Simulator ready",
                simulator = true,
                batteryPct = 78,
                mode = DashMode.FULL,
                transparentBackground = true
            )
        )
        assertEquals("Full overlay leaves the studio background transparent", 0, overlay.getPixel(5, 5) ushr 24)
        var inkPixels = 0
        for (y in 0 until overlay.height step 3) {
            for (x in 0 until overlay.width step 3) {
                if (overlay.getPixel(x, y) ushr 24 > 160) inkPixels++
            }
        }
        assertTrue("clock/status overlay must still be drawn: $inkPixels", inkPixels > 60)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .padding(14.dp)
                ) {
                    RoundDash(overlay, theme, Modifier.testTag("liveDashPreview"), liveBackdrop = true)
                }
            }
        }
        compose.waitForIdle()
        saveSheet("liquid-chrome-live-preview.png")
    }

    @Test
    fun heroAndCardRenderTheProceduralTheme() {
        val theme = DashThemes.byId(LiquidChromeArt.THEME_ID)
        val other = DashThemes.byId("cobaltcrest")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(theme.bgBottom))
                        .padding(14.dp)
                ) {
                    Column {
                        ActiveThemeHero(theme)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
                            ThemeCard(theme, selected = true, onClick = {}, modifier = Modifier.weight(1f))
                            ThemeCard(other, selected = false, onClick = {}, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onAllNodesWithText("Liquid Chrome").assertCountEquals(2)
        compose.onNodeWithText("LIVE CHROME").assertIsDisplayed()
        compose.onNodeWithText("RAYMARCHED STUDIO").assertIsDisplayed()
        compose.onNodeWithText("LIVE").assertIsDisplayed()
        saveSheet("liquid-chrome-phone.png")
    }

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(824, 1800)
            view.layout(0, 0, 824, 1800)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(AndroidCanvas(bmp))
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }
}
