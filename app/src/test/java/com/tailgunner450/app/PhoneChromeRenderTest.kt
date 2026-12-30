package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.CardBox
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.InkText
import com.tailgunner450.app.ui.AppGlyph
import com.tailgunner450.app.ui.PrimaryButton
import com.tailgunner450.app.ui.SquareIconButton
import com.tailgunner450.app.ui.TabGlyph
import com.tailgunner450.app.ui.ThemedBackdrop
import com.tailgunner450.app.ui.ToggleRow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import java.util.GregorianCalendar

/**
 * Off-device render + interaction guard for the phone chrome: the branded header, the animated
 * glass bottom bar and the glass-rimmed round-dash preview. Mirrors the real Ride tab layout at
 * 412 dp width (Robolectric native graphics) and writes review sheets to
 * `app/build/theme-sheet/chrome-ride-*.png`. Preview only, not a pixel golden.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class PhoneChromeRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun dashFrame(theme: DashTheme): Bitmap {
        val bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888)
        val now = GregorianCalendar(2026, Calendar.DECEMBER, 28, 21, 8, 0).timeInMillis
        DashRenderer().draw(
            Canvas(bitmap),
            DashRenderer.FrameState(
                theme = theme,
                clock24h = true,
                showDate = true,
                now = now,
                linkLabel = "Ready to connect",
                batteryPct = 90,
                media = MediaInfo(
                    title = "Off The Ground",
                    artist = "Sub Focus",
                    album = "Evolve",
                    playing = true,
                    packageName = "com.example.music",
                    available = true
                )
            )
        )
        return bitmap
    }

    @Test
    fun renderRideChromeForReview() {
        val blueHour = DashThemes.byId("bluehour")
        val bronze = DashThemes.byId("bronzepatina")
        val cobalt = DashThemes.byId("cobaltcrest")
        for (t in listOf(blueHour, bronze, cobalt)) {
            if (ThemeStudioArt.supports(t.id)) ThemeStudioArt.entry(t.id)
        }
        var theme by mutableStateOf(blueHour)
        var frame by mutableStateOf(dashFrame(blueHour))
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxWidth().height(820.dp).background(Color(theme.bgBottom))) {
                    ThemedBackdrop(theme, Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth().height(820.dp)) {
                        AppHeader(running = false, projectionActive = false, simulator = false, shizukuReady = true)
                        Column(
                            Modifier
                                .weight(1f)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 18.dp)
                        ) {
                            Spacer(Modifier.height(2.dp))
                            RidePreviewHero(
                                preview = frame,
                                theme = theme,
                                readyGates = 3,
                                running = false,
                                phase = "",
                                detail = "",
                                simulator = false,
                                fps = 0,
                                measuredKbps = 0
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                PrimaryButton("Start ride", {}, Modifier.weight(1f))
                                SquareIconButton(
                                    onClick = {},
                                    contentDescription = "Setup"
                                ) { TabGlyph(AppGlyph.SETUP, tint = InkText) }
                            }
                            Spacer(Modifier.height(14.dp))
                            CardBox {
                                ToggleRow(
                                    title = "Simulator mode",
                                    subtitle = "A fake dash on loopback: exercises the link, video and stick buttons with no bike",
                                    checked = false,
                                    onCheckedChange = {}
                                )
                            }
                            Spacer(Modifier.height(22.dp))
                        }
                        BottomTabs(
                            selected = Tab.RIDE,
                            onSelect = {},
                            modifier = Modifier
                                .padding(horizontal = 18.dp)
                                .padding(top = 8.dp, bottom = 10.dp)
                        )
                    }
                }
            }
        }
        val dir = File("build/theme-sheet").apply { mkdirs() }
        for (t in listOf(blueHour, bronze, cobalt)) {
            compose.runOnIdle {
                theme = t
                frame = dashFrame(t)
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
            view.draw(Canvas(bmp))
            FileOutputStream(File(dir, "chrome-ride-${t.id}.png")).use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
        }
    }

    @Test
    fun roundDashRimStaysInsideItsFrame() {
        val theme = DashThemes.byId("bluehour")
        val frame = dashFrame(theme)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.size(412.dp, 300.dp).background(Color.White)) {
                    RoundDash(
                        bitmap = frame,
                        theme = theme,
                        modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp)
                    )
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
        view.draw(Canvas(bmp))
        // 20 dp padding + 372 dp wide * 300/526 aspect = ~212.2 dp tall at density 2 -> bottom ~465 px.
        // The rim follows the full visor circle, so without a frame clip it would paint below 465 px.
        var paintedBelow = 0
        for (y in 480 until 560) {
            for (x in 40 until 784) {
                val c = bmp.getPixel(x, y)
                if ((c and 0x00FFFFFF) != 0x00FFFFFF) paintedBelow++
            }
        }
        // The halo also stays inside the frame instead of leaking into the card behind it.
        var paintedLeft = 0
        for (y in 40 until 460) {
            for (x in 0 until 30) {
                val c = bmp.getPixel(x, y)
                if ((c and 0x00FFFFFF) != 0x00FFFFFF) paintedLeft++
            }
        }
        bmp.recycle()
        assertEquals("glass rim or halo painted below the preview frame", 0, paintedBelow)
        assertEquals("glass halo painted outside the preview frame", 0, paintedLeft)
    }

    @Test
    fun bottomTabsSelectTabsAndReportSelection() {
        val theme = DashThemes.all.first()
        var selected by mutableStateOf(Tab.RIDE)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color(theme.bgBottom))) {
                    BottomTabs(selected = selected, onSelect = { selected = it })
                }
            }
        }
        compose.onNodeWithText("Ride").assertIsSelected()
        compose.onNodeWithText("Dash").performClick()
        compose.runOnIdle { assertEquals(Tab.DASH, selected) }
        compose.onNodeWithText("Dash").assertIsSelected()
        compose.onNodeWithText("Media").performClick()
        compose.runOnIdle { assertEquals(Tab.MEDIA, selected) }
        compose.onNodeWithText("Media").assertIsSelected()
        compose.onNodeWithText("Setup").performClick()
        compose.runOnIdle { assertEquals(Tab.SETUP, selected) }
        compose.onNodeWithText("Ride").performClick()
        compose.runOnIdle { assertEquals(Tab.RIDE, selected) }
        compose.onNodeWithText("Ride").assertIsSelected()
    }
}
