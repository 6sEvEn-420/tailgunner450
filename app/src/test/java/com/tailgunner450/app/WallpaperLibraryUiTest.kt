package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.tailgunner450.app.ui.TailGunnerTheme
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Render + interaction guard for the custom wallpaper library card: two photos and a video
 * populate the library strip, the photo-hold chips show up, and removing a tile reports its id.
 * The tall qualifier lets the whole Dash tab compose and writes `wallpaper-library.png`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h2400dp-xhdpi")
class WallpaperLibraryUiTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        WallpaperStore.clear(context)
        AppSettings.init(context)
        val dir = WallpaperStore.libraryDir(context).apply { mkdirs() }
        fun jpg(name: String, color: Int) {
            val bmp = Bitmap.createBitmap(320, 180, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(color)
            FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            bmp.recycle()
        }
        jpg("wp_aaaaaaaaaa.jpg", 0xFF1E4E8C.toInt())
        jpg("wp_bbbbbbbbbb.jpg", 0xFF8C1E1E.toInt())
        jpg("wp_cccccccccc.jpg", 0xFF2E6E3A.toInt())
        File(dir, "wp_cccccccccc.mp4").writeBytes(ByteArray(64))
        val index = JSONArray()
            .put(JSONObject().put("id", "wp_aaaaaaaaaa").put("kind", "photo").put("file", "wp_aaaaaaaaaa.jpg").put("addedAt", 1L))
            .put(JSONObject().put("id", "wp_bbbbbbbbbb").put("kind", "photo").put("file", "wp_bbbbbbbbbb.jpg").put("addedAt", 2L))
            .put(
                JSONObject().put("id", "wp_cccccccccc").put("kind", "video").put("file", "wp_cccccccccc.mp4")
                    .put("durationMs", 16_000L).put("aspect", 1.7533333).put("addedAt", 3L)
            )
        File(dir, "index.json").writeText(index.toString(), Charsets.UTF_8)
        AppSettings.setDashMode(DashMode.FULL)
        AppSettings.setLiveDashWallpaper(true)
        AppSettings.setWallpaperInterval(20)
    }

    @After
    fun tearDown() {
        WallpaperStore.clear(context)
        AppSettings.refresh()
    }

    @Test
    fun wallpaperLibraryCardShowsPlaylistControlsAndRemovesById() {
        val library = WallpaperStore.library(context)
        assertEquals(3, library.size)
        var removed: String? = null
        var pickedPhotos = 0
        var pickedVideo = 0
        compose.setContent {
            val theme = DashThemes.byId("bluehour")
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxSize().background(Color(theme.bgBottom))) {
                    DashTab(
                        settings = AppSettings.current,
                        theme = theme,
                        preview = null,
                        onPickWallpaper = { pickedPhotos++ },
                        onClearWallpaper = {},
                        wallpaperItems = library,
                        onPickVideo = { pickedVideo++ },
                        onRemoveWallpaper = { removed = it },
                        previewLive = false
                    )
                }
            }
        }
        compose.waitForIdle()
        val list = compose.onNode(hasScrollToIndexAction())
        list.performScrollToNode(hasText("3 SAVED"))
        compose.onNodeWithText("3 SAVED").assertIsDisplayed()
        compose.onNodeWithText("Add photos").assertIsDisplayed()
        compose.onNodeWithText("Add video").assertIsDisplayed()
        list.performScrollToNode(hasText("PHOTO HOLD"))
        compose.onNodeWithText("PHOTO HOLD").assertIsDisplayed()
        compose.onNodeWithText("VIDEO · 0:16").assertIsDisplayed()
        compose.onNodeWithTag("removeWallpaper-wp_aaaaaaaaaa").assertIsDisplayed()

        compose.onNodeWithTag("removeWallpaper-wp_aaaaaaaaaa").performClick()
        compose.waitForIdle()
        assertEquals("wp_aaaaaaaaaa", removed)

        list.performScrollToNode(hasText("Add photos"))
        compose.onNodeWithText("Add photos").performClick()
        compose.onNodeWithText("Add video").performClick()
        compose.waitForIdle()
        assertEquals(1, pickedPhotos)
        assertEquals(1, pickedVideo)

        // Review render (not a pixel golden).
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(824, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(4800, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 824, 4800)
        }
        val sheet = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(sheet))
        val out = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(out, "wallpaper-library.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet.recycle()
    }

    @Test
    fun livePreviewDrawsTheCustomSlideshowWithLegibilityScrims() {
        val library = WallpaperStore.library(context)
        val settings = AppSettings.current
        compose.setContent {
            val theme = DashThemes.byId("bluehour")
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxSize().background(Color(theme.bgBottom))) {
                    RoundDash(
                        bitmap = null,
                        theme = theme,
                        liveBackdrop = true,
                        settings = settings,
                        wallpaperItems = library
                    )
                }
            }
        }
        compose.waitForIdle()
        // Let the async still decode and first schedule tick land.
        compose.mainClock.advanceTimeBy(200)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Tripper Dash preview").assertDoesNotExist()
        // The preview is drawn live even without a service overlay bitmap; capture it for review.
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(824, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1500, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 824, 1500)
        }
        val sheet = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(sheet))
        val out = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(out, "wallpaper-live-preview.png")).use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        sheet.recycle()
    }
}
