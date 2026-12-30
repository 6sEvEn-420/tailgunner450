package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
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
 * Off-device render harness for the studio themes: paints the real [DashRenderer] frames for
 * every catalogue palette on the JVM using Robolectric's native (Skia) graphics and writes them
 * to `app/build/theme-sheet/` as 526x300 PNGs, so palettes can be reviewed without a phone.
 * Not a golden-image assertion: the output is a preview sheet for the theme pass.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ThemeRenderTest {

    private val fixedNow = GregorianCalendar(2026, Calendar.DECEMBER, 27, 9, 41, 0).timeInMillis

    private val sampleMedia = MediaInfo(
        title = "Twilight Run",
        artist = "Guerrilla Sessions",
        album = "Monsoon EP",
        playing = true,
        packageName = "com.example.music",
        available = true
    )

    private fun renderDash(theme: DashTheme, media: MediaInfo, name: String) {
        val bmp = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        DashRenderer().draw(
            canvas,
            DashRenderer.FrameState(
                theme = theme,
                now = fixedNow,
                linkLabel = "Simulator",
                linkLive = true,
                simulator = true,
                batteryPct = 78,
                media = media
            )
        )
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }

    @Test
    fun renderEveryPaletteHomeFrame() {
        for (theme in DashThemes.all) {
            renderDash(theme, sampleMedia, "${theme.id}.png")
            renderDash(theme, MediaInfo(), "idle-${theme.id}.png")
        }
    }
}
