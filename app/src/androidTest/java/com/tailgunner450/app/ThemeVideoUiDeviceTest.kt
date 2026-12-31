package com.tailgunner450.app

import android.content.Intent
import android.graphics.Bitmap
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * Real-GPU check for [ThemeVideoBackdrop]: opens [VideoBackdropTestActivity] and captures two
 * frames 1.8 s apart. The saved PNGs live under the target app's external files dir
 * (`Android/data/com.tailgunner450.app/files/`) for visual inspection with adb.
 */
@RunWith(AndroidJUnit4::class)
class ThemeVideoUiDeviceTest {

    @Test
    fun heroFilmPlaysThroughMediaPlayerAndTextureView() {
        val instr = InstrumentationRegistry.getInstrumentation()
        val testContext = instr.context
        // The host Activity is debug-only and lives in the target app APK, so it runs in-process.
        val intent = Intent(instr.targetContext, VideoBackdropTestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val activity = instr.startActivitySync(intent)
        try {
            instr.waitForIdleSync()
            SystemClock.sleep(2800)
            instr.waitForIdleSync()
            val shotA = instr.uiAutomation.takeScreenshot()
            assertNotNull("first screen capture", shotA)
            SystemClock.sleep(1900)
            val shotB = instr.uiAutomation.takeScreenshot()
            assertNotNull("second screen capture", shotB)

            // Internal app storage is always available even while the phone is locked; pull with
            // `adb exec-out run-as com.tailgunner450.app cat files/video-test/hero-bluehour-a.png`.
            val dir = File(instr.targetContext.filesDir, "video-test").apply { mkdirs() }
            save(shotA!!, File(dir, "hero-bluehour-a.png"))
            save(shotB!!, File(dir, "hero-bluehour-b.png"))

            val mad = meanAbsDiff(shotA, shotB)
            assertTrue("hero film should animate between captures (MAD $mad)", mad > 0.2f)
        } finally {
            activity.finish()
        }
    }

    private fun save(bmp: Bitmap, file: File) {
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun meanAbsDiff(a: Bitmap, b: Bitmap): Float {
        var total = 0L
        var n = 0
        val step = 8
        for (y in 0 until minOf(a.height, b.height) step step) {
            for (x in 0 until minOf(a.width, b.width) step step) {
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
}
