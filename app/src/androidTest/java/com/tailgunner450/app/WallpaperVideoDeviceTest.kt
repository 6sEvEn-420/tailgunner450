package com.tailgunner450.app

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * On-device proof for rider-imported wallpaper videos: file-backed DashVideoDecoder frames,
 * looping, and WallpaperStore.importVideo metadata + poster generation against real MediaCodec
 * and MediaMetadataRetriever. Uses a bundled theme film as the source clip.
 */
@RunWith(AndroidJUnit4::class)
class WallpaperVideoDeviceTest {
    private fun copyRawToCache(context: Context): File {
        val out = File(context.cacheDir, "wallpaper-device-test.mp4")
        context.resources.openRawResource(R.raw.theme_bluehour).use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        return out
    }

    @Test
    fun fileBackedDecoderPlaysAndLoops() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = copyRawToCache(context)
        val decoder = DashVideoDecoder(DashVideoDecoder.VideoSource.File(file.absolutePath), tag = "WallpaperTest")
        try {
            val first = decoder.frameAt(0.0f)
            assertNotNull("first decoded frame", first)
            assertEquals(526, first!!.width)
            assertEquals(300, first.height)
            val firstCopy = first.copy(android.graphics.Bitmap.Config.ARGB_8888, false)

            val later = decoder.frameAt(0.5f)
            assertNotNull("later frame", later)
            assertFalse("the clip must actually animate", firstCopy.sameAs(later))

            val end = decoder.frameAt(15.9f)
            assertNotNull("near-end frame", end)
            // The wallpaper schedule restarts the local clip phase at 0 when a slot wraps.
            val wrapped = decoder.frameAt(0.0f)
            assertNotNull("looped frame", wrapped)
            val mad = meanAbsDiff(firstCopy, wrapped!!)
            assertTrue("loop returns to the opening frame (MAD $mad)", mad < 1.5f)
        } finally {
            decoder.release()
            file.delete()
        }
    }

    private fun meanAbsDiff(a: android.graphics.Bitmap, b: android.graphics.Bitmap): Float {
        if (a.width != b.width || a.height != b.height) return 255f
        val n = a.width * a.height
        val pa = IntArray(n)
        val pb = IntArray(n)
        a.getPixels(pa, 0, a.width, 0, 0, a.width, a.height)
        b.getPixels(pb, 0, b.width, 0, 0, b.width, b.height)
        var sum = 0L
        for (i in 0 until n) {
            val x = pa[i]
            val y = pb[i]
            sum += kotlin.math.abs(((x shr 16) and 0xFF) - ((y shr 16) and 0xFF)) +
                kotlin.math.abs(((x shr 8) and 0xFF) - ((y shr 8) and 0xFF)) +
                kotlin.math.abs((x and 0xFF) - (y and 0xFF))
        }
        return sum.toFloat() / (n * 3)
    }

    @Test
    fun importVideoStoresTheClipPosterAndMetadata() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val source = copyRawToCache(context)
        val before = WallpaperStore.library(context).map { it.id }.toSet()
        var importedId: String? = null
        try {
            val result = WallpaperStore.importVideo(context, Uri.fromFile(source))
            assertTrue("import failed: ${result.exceptionOrNull()}", result.isSuccess)
            val item = result.getOrThrow()
            importedId = item.id
            assertEquals(WallpaperKind.VIDEO, item.kind)
            assertTrue("duration ~16s", item.durationMs in 15_000L..17_000L)
            assertTrue("16:10 film aspect", item.aspect in 1.70f..1.80f)
            assertTrue(WallpaperStore.fileFor(context, item).exists())
            val poster = WallpaperStore.posterFile(context, item)
            assertTrue(poster.exists())
            assertNotNull(WallpaperStore.loadStill(context, item))

            val library = WallpaperStore.library(context)
            assertTrue(library.any { it.id == importedId })
            assertEquals(before.size + 1, library.size)
        } finally {
            if (importedId != null) WallpaperStore.remove(context, importedId)
            source.delete()
        }
    }
}
