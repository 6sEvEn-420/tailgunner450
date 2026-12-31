package com.tailgunner450.app

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * On-device contract for [ThemeVideoDashDecoder] on real MediaCodec hardware.
 *
 * Exists because Robolectric has no H.264 decoder: run with
 * `adb shell am instrument -w -e class com.tailgunner450.app.ThemeVideoDeviceTest \
 *  com.tailgunner450.app.test/androidx.test.runner.AndroidJUnitRunner`.
 */
@RunWith(AndroidJUnit4::class)
class ThemeVideoDeviceTest {

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyThemeFilmDecodesIntoAReal526x300AnimatedFrame() {
        for (id in ThemeVideo.IDS) {
            val decoder = ThemeVideoDashDecoder(context, id)
            try {
                val first = decoder.frameAt(0.05f)
                assertNotNull("$id first film frame", first)
                assertEquals("$id width", 526, first!!.width)
                assertEquals("$id height", 300, first.height)
                val f0 = first.copy(Bitmap.Config.ARGB_8888, false)

                // 0.50 s later = 15 film frames; the returned reusable bitmap must have moved.
                val later = decoder.frameAt(0.55f)
                assertNotNull("$id later film frame", later)
                val f15 = later!!.copy(Bitmap.Config.ARGB_8888, false)
                val motion = meanAbsDiff(f0, f15)
                assertTrue("$id film should animate (MAD $motion)", motion > 0.3f)
                assertFalse("$id frame must not be recycled", first.isRecycled)
                assertTrue("$id frame must have visual detail", distinctSamples(f0) > 12)
            } finally {
                decoder.release()
            }
        }
    }

    @Test
    fun filmsRewindAtThe16SecondLoopWithoutFailing() {
        // Deep decode across the loop boundary for three contrasting encodings: heavy acidcanopy,
        // glass bluehour and chrome quicksilver. Step at 0.2 s (6 film frames) like the real
        // stream, so the decoder rewinds naturally at frame 480 instead of rebasing as a jump.
        val heavy = listOf("bluehour", "quicksilver", "acidcanopy")
        for (id in heavy) {
            val decoder = ThemeVideoDashDecoder(context, id)
            try {
                val anchor = 0.05f
                val first = decoder.frameAt(anchor)
                assertNotNull("$id first frame", first)
                val f0 = first!!.copy(Bitmap.Config.ARGB_8888, false)
                var beforeWrap: Bitmap? = null
                var afterWrap: Bitmap? = null
                // 83 * 0.2 s = 16.6 s, crossing the 16.0 s (480-frame) boundary around step 80.
                for (i in 0..83) {
                    val frame = decoder.frameAt(anchor + i * 0.2f)
                    if (frame == null) fail("$id frame $i missing") else {}
                    val copy = frame!!.copy(Bitmap.Config.ARGB_8888, false)
                    if (i == 3) beforeWrap = copy       // 0.65 s -> loop frame 18
                    if (i == 83) afterWrap = copy       // 16.65 s -> loop frame 18 of loop 2
                }
                assertNotNull("$id before-wrap frame", beforeWrap)
                assertNotNull("$id after-wrap frame", afterWrap)
                val repeatError = meanAbsDiff(beforeWrap!!, afterWrap!!)
                assertTrue("$id loop repeat must be deterministic (MAD $repeatError)", repeatError < 1.5f)
                val loopMotion = meanAbsDiff(f0, beforeWrap)
                assertTrue("$id keeps moving inside the loop (MAD $loopMotion)", loopMotion > 0.3f)
            } finally {
                decoder.release()
            }
        }
    }

    private fun meanAbsDiff(a: Bitmap, b: Bitmap): Float {
        var total = 0L
        var n = 0
        for (y in 0 until a.height step 3) {
            for (x in 0 until a.width step 3) {
                val p = a.getPixel(x, y)
                val q = b.getPixel(x, y)
                total += kotlin.math.abs(((p shr 16) and 0xFF) - ((q shr 16) and 0xFF))
                total += kotlin.math.abs(((p shr 8) and 0xFF) - ((q shr 8) and 0xFF))
                total += kotlin.math.abs((p and 0xFF) - (q and 0xFF))
                n += 3
            }
        }
        return if (n == 0) 0f else total.toFloat() / n
    }

    private fun distinctSamples(bmp: Bitmap): Int {
        val colors = HashSet<Int>()
        for (y in 0 until bmp.height step 17) {
            for (x in 0 until bmp.width step 17) colors += bmp.getPixel(x, y) and 0x00FFFFFF
        }
        return colors.size
    }
}
