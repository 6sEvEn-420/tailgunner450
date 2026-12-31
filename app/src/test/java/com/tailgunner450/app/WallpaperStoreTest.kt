package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class WallpaperStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WallpaperStore.clear(context)
        WallpaperStore.legacyFile(context).delete()
    }

    @After
    fun tearDown() {
        WallpaperStore.clear(context)
        WallpaperStore.legacyFile(context).delete()
    }

    private fun writeJpeg(file: File, w: Int = 64, h: Int = 36) {
        file.parentFile?.mkdirs()
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
    }

    @Test
    fun legacySinglePhotoMigratesIntoTheLibraryOnce() {
        val legacy = WallpaperStore.legacyFile(context)
        writeJpeg(legacy, 80, 45)
        assertTrue(legacy.exists())

        val library = WallpaperStore.library(context)
        assertEquals(1, library.size)
        assertEquals(WallpaperKind.PHOTO, library.first().kind)
        assertTrue(WallpaperStore.fileFor(context, library.first()).exists())
        assertFalse(legacy.exists())
        assertTrue(WallpaperStore.hasWallpaper(context))
        assertTrue(WallpaperStore.indexStamp(context) > 0L)

        // A second call is idempotent and does not duplicate the entry.
        assertEquals(1, WallpaperStore.library(context).size)
    }

    @Test
    fun clearRemovesEntriesFilesAndLegacy() {
        writeJpeg(WallpaperStore.legacyFile(context))
        assertEquals(1, WallpaperStore.library(context).size)
        WallpaperStore.clear(context)
        assertTrue(WallpaperStore.library(context).isEmpty())
        assertFalse(WallpaperStore.hasWallpaper(context))
        assertFalse(WallpaperStore.legacyFile(context).exists())
    }

    @Test
    fun importedPhotosAppearInOrderAndCanBeRemoved() {
        val temp = File(context.cacheDir, "wallpaper-source.png")
        val bmp = Bitmap.createBitmap(96, 54, Bitmap.Config.ARGB_8888)
        FileOutputStream(temp).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()

        val imported = WallpaperStore.importPhotos(context, listOf(Uri.fromFile(temp)))
        assertTrue(imported.isSuccess)
        assertEquals(1, imported.getOrThrow())

        val one = WallpaperStore.library(context)
        assertEquals(1, one.size)
        assertEquals(WallpaperKind.PHOTO, one.first().kind)
        assertTrue(WallpaperStore.fileFor(context, one.first()).exists())
        assertNotNull(WallpaperStore.loadStill(context, one.first()))

        val second = WallpaperStore.importPhotos(context, listOf(Uri.fromFile(temp)))
        assertEquals(1, second.getOrThrow())
        val two = WallpaperStore.library(context)
        assertEquals(2, two.size)
        assertTrue(two[1].addedAt >= two[0].addedAt)

        assertTrue(WallpaperStore.remove(context, two.first().id))
        val remaining = WallpaperStore.library(context)
        assertEquals(1, remaining.size)
        assertEquals(two[1].id, remaining.first().id)
        assertFalse(WallpaperStore.fileFor(context, two.first()).exists())

        WallpaperStore.clear(context)
        assertTrue(WallpaperStore.library(context).isEmpty())
    }

    @Test
    fun strayOrHandEditedEntriesAreRejectedAndRemovedFromTheIndex() {
        val dir = WallpaperStore.libraryDir(context).apply { mkdirs() }
        // Files like the verification fixtures that caused a brand diagram to appear on the dash:
        // non-canonical ids/file names, even though the files themselves exist and decode.
        writeJpeg(File(dir, "wp_b.png"), 160, 90)
        File(dir, "wp_c.mp4").writeBytes(ByteArray(32))
        writeJpeg(File(dir, "wp_c.jpg"), 1052, 600)
        writeJpeg(File(dir, "wp_0123456789.png"), 64, 36)
        val stray = JSONArray()
            .put(JSONObject().put("id", "wp_b").put("kind", "photo").put("file", "wp_b.png"))
            .put(JSONObject().put("id", "wp_c").put("kind", "video").put("file", "wp_c.mp4").put("durationMs", 16_000L))
            .put(JSONObject().put("id", "wp_0123456789").put("kind", "photo").put("file", "wp_0123456789.png"))
        WallpaperStore.indexFile(context).writeText(stray.toString(), Charsets.UTF_8)

        assertTrue(WallpaperStore.library(context).isEmpty())
        assertFalse(WallpaperStore.hasWallpaper(context))
        assertEquals("[]", WallpaperStore.indexFile(context).readText(Charsets.UTF_8))

        // A canonical entry made by the store itself is still accepted next to stray files.
        val validId = "wp_0123456789"
        writeJpeg(File(dir, "$validId.jpg"), 64, 36)
        val valid = JSONArray().put(
            JSONObject().put("id", validId).put("kind", "photo").put("file", "$validId.jpg")
        )
        WallpaperStore.indexFile(context).writeText(valid.toString(), Charsets.UTF_8)
        val library = WallpaperStore.library(context)
        assertEquals(1, library.size)
        assertEquals(validId, library.first().id)
    }
}
