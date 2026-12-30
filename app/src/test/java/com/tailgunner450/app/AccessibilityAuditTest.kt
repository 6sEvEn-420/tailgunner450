package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * 320 dp width + 200% system font audit: the core phone chrome and Now Playing card stay
 * readable, inside the screen, and laid out without clipping. Also writes review sheets.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xhdpi")
class AccessibilityAuditTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(640, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(1280, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 640, 1280)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        bmp.recycle()
    }

    @Test
    fun coreChromeSurvivesTwoHundredPercentFontAt320dp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setTheme("bluehour")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                TailGunnerTheme(theme) {
                    Box(Modifier.fillMaxSize().background(Color(theme.bgBottom))) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp)
                        ) {
                            AppHeader(
                                running = false,
                                projectionActive = false,
                                simulator = false,
                                shizukuReady = true
                            )
                            Spacer(Modifier.height(8.dp))
                            RidePreviewHero(
                                preview = null,
                                theme = theme,
                                readyGates = 3,
                                running = false,
                                phase = "",
                                detail = "",
                                simulator = false,
                                fps = 0,
                                measuredKbps = 0
                            )
                            Spacer(Modifier.height(12.dp))
                            ThemeCard(theme, selected = true, onClick = {}, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(96.dp))
                        }
                        BottomTabs(
                            selected = Tab.RIDE,
                            onSelect = {},
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("DASH PREVIEW").assertIsDisplayed()
        compose.onNodeWithText("Standing by").assertIsDisplayed()
        for (label in listOf("Ride", "Dash", "Media", "Setup")) {
            val node = compose.onNodeWithText(label).assertIsDisplayed().fetchSemanticsNode()
            assertTrue("$label clipped past the 320 dp screen edge", node.boundsInRoot.right <= 640.5f)
        }
        saveSheet("a11y-320dp-2x-font.png")
    }

    @Test
    fun nowPlayingCardGrowsForTwoHundredPercentFontAt320dp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        val theme = DashThemes.byId("bluehour")
        val media = MediaInfo(
            title = "A Very Long Track Title That Wraps",
            artist = "Artist Name",
            album = "Album Name",
            playing = true,
            packageName = "com.spotify.music",
            available = true,
            durationMs = 240_000L,
            positionMs = 60_000L,
            positionAtWallMs = System.currentTimeMillis()
        )
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                TailGunnerTheme(theme) {
                    Box(Modifier.fillMaxSize().background(Color(theme.bgBottom)).padding(12.dp)) {
                        NowPlayingCard(
                            media = media,
                            albumArt = null,
                            theme = theme,
                            onPlayPause = {},
                            onNext = {},
                            onPrev = {},
                            onOpenMusic = {}
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("A Very Long Track Title That Wraps").assertIsDisplayed()
        compose.onNodeWithContentDescription("Playback progress").assertExists()
        saveSheet("a11y-nowplaying-2x.png")
    }
}
