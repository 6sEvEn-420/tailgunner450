package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Liquid-glass Stick controls deck: mode rail, live rows and large-font behaviour. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h900dp-xhdpi")
class StickControlsUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val spotify = LaunchableApp(QuickLaunchApps.DEFAULT_PACKAGE, QuickLaunchApps.DEFAULT_LABEL)

    @Test
    fun liquidGlassGuideSwitchesModesAndUpdatesRows() {
        compose.setContent {
            TailGunnerTheme(DashThemes.byId("bluehour")) {
                Box(Modifier.fillMaxSize().background(Color(0xFF03050A)).padding(18.dp)) {
                    StickControlsCard(
                        quickLaunchEnabled = true,
                        quickTarget = spotify,
                        quickIcon = null
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithText("Stick controls").assertIsDisplayed()
        compose.onNodeWithText("What the Tripper joystick does while a ride is running").assertIsDisplayed()
        compose.onNodeWithTag("stickTab-MAP").assertIsSelected()
        compose.onNodeWithText("Zoom the map in / out").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · Spotify").assertIsDisplayed()
        compose.onNodeWithText("Open the dash media screen").assertIsDisplayed()
        compose.onNodeWithText("Exit prompt · Yes opens Maps on your phone").assertIsDisplayed()
        compose.onNodeWithText("Zoom is a real two-finger pinch inside Google Maps.").assertIsDisplayed()
        saveSheet("stick-controls-bluehour-map.png")

        compose.onNodeWithTag("stickTab-MEDIA").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-MEDIA").assertIsSelected()
        compose.onNodeWithText("Previous / next track").assertIsDisplayed()
        compose.onNodeWithText("Play / pause").assertIsDisplayed()
        compose.onNodeWithText("Switch to Volume").assertIsDisplayed()
        compose.onNodeWithText(
            "Press in shows a hint on the dash — it never pauses. Back returns to the map."
        ).assertIsDisplayed()
        compose.onNodeWithText("Quick launch · Spotify").assertDoesNotExist()
        compose.onNodeWithText("Zoom the map in / out").assertDoesNotExist()
        saveSheet("stick-controls-bluehour-media.png")

        compose.onNodeWithTag("stickTab-VOLUME").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-VOLUME").assertIsSelected()
        compose.onNodeWithText("Volume down / up").assertIsDisplayed()
        compose.onNodeWithText("Back to Media").assertIsDisplayed()
        compose.onNodeWithText(
            "Entering shows the pill hint: ◀ − · ▶ + · ▲ Media. Press in or down pulses it; Back returns to the map."
        ).assertIsDisplayed()
        compose.onNodeWithText("Play / pause").assertDoesNotExist()

        compose.onNodeWithTag("stickTab-CALLS").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-CALLS").assertIsSelected()
        compose.onNodeWithText("UP OR PRESS IN").assertIsDisplayed()
        compose.onNodeWithText("Answer incoming call").assertIsDisplayed()
        compose.onNodeWithText("End or decline call").assertIsDisplayed()
        compose.onNodeWithText("Back returns to the map.").assertIsDisplayed()
        compose.onNodeWithText("Volume down / up").assertDoesNotExist()

        compose.onNodeWithTag("stickTab-MAP").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-MAP").assertIsSelected()
        compose.onNodeWithText("Quick launch · Spotify").assertIsDisplayed()
    }

    @Test
    fun mapDownRowTracksQuickLaunchStateAndAppIcon() {
        val icon = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).asImageBitmap()
        var enabled by mutableStateOf(false)
        var target by mutableStateOf<LaunchableApp?>(spotify)
        compose.setContent {
            TailGunnerTheme(DashThemes.byId("bluehour")) {
                Box(Modifier.fillMaxSize().background(Color(0xFF03050A)).padding(18.dp)) {
                    StickControlsCard(
                        quickLaunchEnabled = enabled,
                        quickTarget = target,
                        quickIcon = if (enabled && target != null) icon else null
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Re-centre · 3D live view").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · Spotify").assertDoesNotExist()

        compose.runOnIdle { enabled = true }
        compose.waitForIdle()
        compose.onNodeWithText("Quick launch · Spotify").assertIsDisplayed()
        compose.onNodeWithText("Re-centre · 3D live view").assertDoesNotExist()

        compose.runOnIdle { target = null }
        compose.waitForIdle()
        compose.onNodeWithText("Quick launch · app not installed").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · Spotify").assertDoesNotExist()

        compose.runOnIdle {
            enabled = false
            target = spotify
        }
        compose.waitForIdle()
        compose.onNodeWithText("Re-centre · 3D live view").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · app not installed").assertDoesNotExist()
    }

    @Test
    fun largeFontUsesTwoRowRailAndEveryModeStaysReachable() {
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = 2f)) {
                TailGunnerTheme(DashThemes.byId("bluehour")) {
                    Box(Modifier.fillMaxSize().background(Color(0xFF03050A)).padding(12.dp)) {
                        Box(Modifier.width(320.dp)) {
                            StickControlsCard(
                                quickLaunchEnabled = true,
                                quickTarget = spotify,
                                quickIcon = null
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        for (m in StickGuideMode.entries) {
            compose.onNodeWithTag("stickTab-${m.name}").assertIsDisplayed()
        }
        compose.onNodeWithText("Zoom the map in / out").assertIsDisplayed()

        compose.onNodeWithTag("stickTab-CALLS").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-CALLS").assertIsSelected()
        compose.onNodeWithText("Answer incoming call").assertIsDisplayed()
        saveSheet("stick-controls-2x-320dp-calls.png")

        compose.onNodeWithTag("stickTab-MEDIA").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("stickTab-MEDIA").assertIsSelected()
        compose.onNodeWithText("Previous / next track").assertIsDisplayed()
        compose.onNodeWithText("Switch to Volume").assertIsDisplayed()
    }

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(824, 1800)
            view.layout(0, 0, 824, 1800)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(AndroidCanvas(bmp))
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }
}
