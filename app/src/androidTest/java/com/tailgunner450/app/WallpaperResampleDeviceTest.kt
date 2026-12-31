package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.abs

/**
 * On-device proof for the generic (non-1052x600) DashVideoDecoder path: a tiny 640x360 H.264
 * clip with four colour quadrants is cover-cropped to 526x300, and the same clip with a 90-degree
 * rotation display matrix is rotated upright instead of arriving sideways. Fixtures are 4 KB each
 * and live in app/src/androidTest/assets/.
 */
@RunWith(AndroidJUnit4::class)
class WallpaperResampleDeviceTest {
    private val RED = intArrayOf(254, 0, 0)
    private val GREEN = intArrayOf(0, 255, 0)
    private val BLUE = intArrayOf(0, 0, 254)
    private val YELLOW = intArrayOf(254, 255, 0)

    private fun copyAsset(name: String, target: Context): File {
        val testContext = InstrumentationRegistry.getInstrumentation().context
        val out = File(target.cacheDir, name)
        testContext.assets.open(name).use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        return out
    }

    private fun assertQuadrants(bmp: Bitmap, tl: IntArray, tr: IntArray, bl: IntArray, br: IntArray, label: String) {
        expectNear(bmp, 100, 70, tl, "$label top-left")
        expectNear(bmp, 430, 70, tr, "$label top-right")
        expectNear(bmp, 100, 230, bl, "$label bottom-left")
        expectNear(bmp, 430, 230, br, "$label bottom-right")
    }

    private fun expectNear(bmp: Bitmap, x: Int, y: Int, expected: IntArray, label: String) {
        val c = bmp.getPixel(x, y)
        val r = Color.red(c)
        val g = Color.green(c)
        val b = Color.blue(c)
        val ok = abs(r - expected[0]) < 75 && abs(g - expected[1]) < 75 && abs(b - expected[2]) < 75
        assertTrue("$label expected RGB ${expected.toList()} but got ($r,$g,$b)", ok)
    }

    @Test
    fun landscapeClipIsCoverCroppedTo526x300() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = copyAsset("wallpaper_quadrants.mp4", context)
        val decoder = DashVideoDecoder(DashVideoDecoder.VideoSource.File(file.absolutePath), tag = "ResampleTest")
        try {
            val frame = decoder.frameAt(0.0f)
            assertNotNull("decoded 640x360 clip", frame)
            assertSize(frame!!)
            assertQuadrants(frame, RED, GREEN, BLUE, YELLOW, "landscape")
        } finally {
            decoder.release()
            file.delete()
        }
    }

    @Test
    fun rotationMetadataIsAppliedUpright() {
        // The test clip carries a 90-degree counter-clockwise display matrix. Displayed portrait
        // quadrants are green/yellow over red/blue; centre-cropping to 526x300 keeps that order.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = copyAsset("wallpaper_quadrants_rot90.mp4", context)
        val decoder = DashVideoDecoder(DashVideoDecoder.VideoSource.File(file.absolutePath), tag = "ResampleTest")
        try {
            val frame = decoder.frameAt(0.0f)
            assertNotNull("decoded rotated clip", frame)
            assertSize(frame!!)
            assertQuadrants(frame, GREEN, YELLOW, RED, BLUE, "rotated")
        } finally {
            decoder.release()
            file.delete()
        }
    }

    private fun assertSize(frame: Bitmap) {
        assertTrue("526x300 frame", frame.width == 526 && frame.height == 300)
    }
}
