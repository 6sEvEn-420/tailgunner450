package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Landscape / large-screen guard: the Ride tab lays out as a real two-pane screen (visor and
 * ride controls left, status/simulator/live diagnostics right) next to a vertical side rail.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w933dp-h420dp-land-xhdpi")
class WideLayoutTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun landscapeUsesSideRailAndTwoPaneRide() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setTheme("bluehour")
        val theme = DashThemes.byId("bluehour")
        var selected by mutableStateOf(Tab.RIDE)
        compose.setContent {
            val ride by RideSession.state.collectAsState()
            val nav by CompanionBus.nav.collectAsState()
            val media by CompanionBus.media.collectAsState()
            val call by CompanionBus.call.collectAsState()
            val simStats by FakeDash.stats.collectAsState()
            TailGunnerTheme(theme) {
                Row(Modifier.fillMaxSize().background(Color(theme.bgBottom))) {
                    SideTabs(
                        selected = selected,
                        onSelect = { selected = it },
                        modifier = Modifier
                            .width(84.dp)
                            .fillMaxHeight()
                            .padding(start = 12.dp, top = 4.dp, bottom = 12.dp)
                    )
                    Box(Modifier.weight(1f).fillMaxHeight().padding(horizontal = 18.dp)) {
                        RideTab(
                            settings = AppSettings.current,
                            theme = theme,
                            ride = ride,
                            nav = nav,
                            media = media,
                            call = call,
                            preview = null,
                            simStats = simStats,
                            shizukuStep = ShizukuStep.READY,
                            shizukuDenied = false,
                            notifAccess = true,
                            batteryExempt = true,
                            onShizukuAction = {},
                            onOpenShizuku = {},
                            onStart = {},
                            onStop = {},
                            onSimulator = {},
                            onSetup = {},
                            onSimButton = {},
                            onSimTheme = {},
                            onRing = {},
                            onTestEnd = {},
                            onPlayPause = {},
                            onNext = {},
                            onPrev = {},
                            onProjectMaps = {},
                            onReturnMaps = {},
                            onTestLock = {},
                            modifier = Modifier.fillMaxSize(),
                            wide = true
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("sideTab-RIDE").assertIsSelected()
        compose.onNodeWithTag("rideWideLayout").assertIsDisplayed()
        // Left pane: visor card. Right pane: ride action + simulator controls, both visible without scrolling.
        compose.onNodeWithText("DASH PREVIEW").assertIsDisplayed()
        compose.onNodeWithText("Start ride").assertIsDisplayed()
        compose.onNodeWithText("Simulator mode").assertIsDisplayed()
        compose.onNodeWithTag("sideTab-DASH").performClick()
        compose.waitForIdle()
        compose.runOnIdle { assertEquals(Tab.DASH, selected) }
        compose.onNodeWithTag("sideTab-DASH").assertIsSelected()
        compose.runOnIdle { selected = Tab.RIDE }
        compose.waitForIdle()
        saveSheet("wide-ride-landscape.png")
    }

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(1866, 840)
            view.layout(0, 0, 1866, 840)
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
    fun landscapeMediaUsesTwoPaneLayout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setTheme("bluehour")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            val media by CompanionBus.media.collectAsState()
            val call by CompanionBus.call.collectAsState()
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxSize().background(Color(theme.bgBottom)).padding(18.dp)) {
                    MediaTab(
                        media = media,
                        albumArt = null,
                        theme = theme,
                        call = call,
                        notifAccess = true,
                        phoneState = true,
                        answerCalls = true,
                        albumArtOnDash = true,
                        onAlbumArtOnDash = {},
                        onPlayPause = {},
                        onNext = {},
                        onPrev = {},
                        onOpenMusic = {},
                        onOpenNotificationAccess = {},
                        onRequestPhoneState = {},
                        onRequestAnswerCalls = {},
                        onRing = {},
                        onAnswer = {},
                        onTestEnd = {},
                        onAnswerReal = {},
                        onEndReal = {},
                        quickLaunchEnabled = true,
                        quickLaunchPackage = QuickLaunchApps.DEFAULT_PACKAGE,
                        quickLaunchLabel = QuickLaunchApps.DEFAULT_LABEL,
                        onQuickLaunchEnabled = {},
                        onQuickLaunchApp = { _, _ -> },
                        onOpenQuickLaunchPicker = {},
                        onOpenQuickLaunch = {},
                        modifier = Modifier.fillMaxSize(),
                        wide = true
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("mediaWideLayout").assertIsDisplayed()
        compose.onNodeWithText("Now playing").assertIsDisplayed()
        compose.onNodeWithText("On the dash").assertIsDisplayed()
        compose.onNodeWithText("Quick-launch from the stick").assertIsDisplayed()
        compose.onNodeWithText("Calls on the dash").assertExists()
        compose.onNodeWithText("Stick controls").assertExists()
        compose.onNodeWithTag("stickTab-MAP").assertExists()
        saveSheet("wide-media-landscape.png")
    }

    @Test
    fun landscapeSetupUsesTwoPaneLayout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setTheme("bluehour")
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxSize().background(Color(theme.bgBottom)).padding(18.dp)) {
                    SetupTab(
                        settings = AppSettings.current,
                        shizukuStep = ShizukuStep.READY,
                        shizukuDenied = false,
                        notifAccess = true,
                        fineLocation = true,
                        postNotifications = true,
                        phoneState = true,
                        answerCalls = true,
                        batteryExempt = true,
                        mapsLayersAccess = true,
                        onShizukuAction = {},
                        onOpenShizuku = {},
                        onRefreshShizuku = {},
                        onOpenNotificationAccess = {},
                        onOpenAccessibility = {},
                        onRequestLocation = {},
                        onRequestNotifications = {},
                        onRequestPhoneState = {},
                        onRequestAnswerCalls = {},
                        onBattery = {},
                        onForgetDash = {},
                        modifier = Modifier.fillMaxSize(),
                        wide = true
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("setupWideLayout").assertIsDisplayed()
        compose.onNodeWithText("Permissions").assertIsDisplayed()
        compose.onNodeWithText("Bike & link").assertIsDisplayed()
        compose.onNodeWithText("Accessibility").assertExists()
        compose.onNodeWithText("Haptic feedback").assertExists()
        saveSheet("wide-setup-landscape.png")
    }
}
