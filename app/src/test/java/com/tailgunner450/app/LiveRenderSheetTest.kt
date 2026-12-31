package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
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
 * Renders transparent DashRenderer overlays for the four live-render showcase loops in the README
 * (Blue Hour, Moss & Ash, Molten Gilt, Liquid Chrome). `design/brand/build_live_showcase.py`
 * composites these overlays over the real 16 s theme MP4 frames and builds the animated WebP
 * loops and static 526x300 review frames under `assets/screenshots/`. Local review artifacts only;
 * no golden pixels are asserted beyond the transparent background and visible overlay ink.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LiveRenderSheetTest {
    private val showcase = listOf(
        "bluehour" to "dash-blue-hour",
        "ashfall" to "dash-moss-ash",
        "gildedember" to "dash-molten-gilt",
        "quicksilver" to "dash-liquid-chrome"
    )

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis

    private val sampleMedia = MediaInfo(
        title = "Highway Run",
        artist = "Guerrilla Sessions",
        album = "Monsoon EP",
        playing = true,
        packageName = "com.example.music",
        available = true
    )

    @Test
    fun rendersTransparentOverlaysForLiveShowcase() {
        val dir = File("build/theme-sheet").apply { mkdirs() }
        for ((id, _) in showcase) {
            val theme = DashThemes.byId(id)
            val bmp = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
            DashRenderer().draw(
                Canvas(bmp),
                DashRenderer.FrameState(
                    theme = theme,
                    clock24h = true,
                    showDate = true,
                    now = fixedNow,
                    linkLabel = "Not connected",
                    linkLive = false,
                    batteryPct = -1,
                    media = sampleMedia,
                    mode = DashMode.FULL,
                    transparentBackground = true
                )
            )
            assertEquals("$id overlay must leave the background transparent", 0, bmp.getPixel(4, 4) ushr 24)
            var ink = 0
            for (y in 0 until DashRenderer.H step 3) {
                for (x in 0 until DashRenderer.W step 3) {
                    if ((bmp.getPixel(x, y) ushr 24) > 160) ink++
                }
            }
            assertTrue("$id overlay must draw clock/media/status ink: $ink", ink > 80)
            FileOutputStream(File(dir, "live-overlay-$id.png")).use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
        }
    }
}
