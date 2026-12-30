package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.UiPalette
import com.tailgunner450.app.ui.drawThemeCardScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

/**
 * Guards the theme-switch experience on the Dash tab: the next theme's artwork is decoded off
 * the UI thread and cached before its selection commits (so the hero never shows a fallback frame
 * with a horizon line), rapid taps commit only the latest choice, and the studio fallback scene
 * itself no longer draws a horizon line.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class ThemeSwitchTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun resetSettings(themeId: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setTheme(themeId)
    }

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(824, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1640, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 824, 1640)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(AndroidCanvas(bmp))
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bmp.recycle()
    }

    @Test
    fun renderCompactDashSheetsForReview() {
        resetSettings("bluehour")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color(theme.bgBottom))) {
                    DashTab(AppSettings.current, theme, null, {}, {})
                }
            }
        }
        compose.waitForIdle()
        saveSheet("dash-compact-collapsed.png")
        compose.onNodeWithTag("themeShelf-GUERRILLA").performClick()
        compose.waitForIdle()
        saveSheet("dash-compact-expanded.png")
    }

    @Test
    fun choosingAStudioThemeDecodesItsArtBeforeCommitting() {
        resetSettings("bluehour")
        // Park the single-entry cache on another colour so cobaltcrest really needs decoding.
        ThemeStudioArt.entry("acidcanopy")
        assertEquals("acidcanopy", ThemeStudioArt.cachedId)
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color(theme.bgBottom))) {
                    DashTab(AppSettings.current, theme, null, {}, {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("themeShelf-GUERRILLA").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Porcelain Ice").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { AppSettings.current.themeId == "cobaltcrest" }
        compose.waitForIdle()
        // The selection was committed only after the matching artwork was in the cache.
        assertEquals("cobaltcrest", ThemeStudioArt.cachedId)
        assertEquals("cobaltcrest", ThemeStudioArt.peek("cobaltcrest")?.id)
    }

    @Test
    fun rapidThemeTapsCommitOnlyTheLatestChoiceAndItsArt() {
        resetSettings("bluehour")
        ThemeStudioArt.entry("cobaltcrest")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color(theme.bgBottom))) {
                    DashTab(AppSettings.current, theme, null, {}, {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("themeShelf-GUERRILLA").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Hornet Voltage").performClick()
        compose.onNodeWithText("Ember Noir").performClick()
        try {
            compose.waitUntil(timeoutMillis = 5_000) { AppSettings.current.themeId == "playanoir" }
        } catch (e: Throwable) {
            throw AssertionError(
                "theme=${AppSettings.current.themeId} cache=${ThemeStudioArt.cachedId} " +
                    "peekEmber=${ThemeStudioArt.peek("playanoir")?.id}",
                e
            )
        }
        compose.waitForIdle()
        Thread.sleep(150)
        compose.waitForIdle()
        assertEquals("the stale first tap must never overwrite the last tap", "playanoir", AppSettings.current.themeId)
        assertEquals("playanoir", ThemeStudioArt.cachedId)
    }

    @Test
    fun themeShelvesStartCollapsedAndOpenOneAtATime() {
        resetSettings("bluehour")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color(theme.bgBottom))) {
                    DashTab(AppSettings.current, theme, null, {}, {})
                }
            }
        }
        compose.waitForIdle()
        // Collapsed by default: no card grid is composed until a shelf is opened.
        compose.onNodeWithText("Porcelain Ice").assertDoesNotExist()
        compose.onNodeWithTag("themeShelf-GUERRILLA")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Collapsed"))
        compose.onNodeWithTag("themeShelf-GUERRILLA").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Porcelain Ice").assertIsDisplayed()
        compose.onNodeWithTag("themeShelf-GUERRILLA")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        // Opening the other shelf closes the first (one shelf at a time keeps the tab compact).
        compose.onNodeWithTag("themeShelf-HERITAGE").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Porcelain Ice").assertDoesNotExist()
        compose.onNodeWithTag("themeShelf-HERITAGE")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Expanded"))
        compose.onNodeWithTag("themeShelf-HERITAGE").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Porcelain Ice").assertDoesNotExist()
    }

    @Test
    fun studioFallbackSceneHasNoHorizonLine() {
        val theme = DashThemes.byId("cobaltcrest")
        val palette = UiPalette.from(theme)
        compose.setContent {
            TailGunnerTheme(theme) {
                Canvas(Modifier.size(360.dp, 200.dp)) {
                    drawThemeCardScene(theme, palette, studioEntry = null)
                }
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(824, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1640, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 824, 1640)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(AndroidCanvas(bmp))
        // 360 x 200 dp at density 2 -> 720 x 400 px in the top-left corner. Average luminance per
        // row over the centre; a drawn horizon line makes its row jump sharply against neighbours.
        val lum = DoubleArray(400)
        for (y in 0 until 400) {
            var sum = 0.0
            for (x in 60 until 660) {
                val c = bmp.getPixel(x, y)
                sum += 0.2126 * ((c shr 16) and 255) + 0.7152 * ((c shr 8) and 255) + 0.0722 * (c and 255)
            }
            lum[y] = sum / 600.0
        }
        bmp.recycle()
        var maxJump = 0.0
        for (y in 121 until 200) {
            maxJump = maxOf(maxJump, abs(lum[y] - lum[y - 1]))
        }
        assertTrue("studio fallback drew a horizon-like line (row jump $maxJump)", maxJump < 8.0)
    }
}
