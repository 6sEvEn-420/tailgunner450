package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.ReadinessMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
 * Off-device render + interaction checks for the sprint's hero pieces: the ride visor hero with
 * floating glass strip and live arcs, and the full-bleed Now Playing card (cover, empty state and
 * transport controls). Sheets land in `app/build/theme-sheet/`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class PhoneVisualRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun dashFrame(theme: DashTheme): Bitmap {
        val bitmap = Bitmap.createBitmap(526, 300, Bitmap.Config.ARGB_8888)
        val now = GregorianCalendar(2026, Calendar.DECEMBER, 29, 1, 14, 0).timeInMillis
        DashRenderer().draw(
            Canvas(bitmap),
            DashRenderer.FrameState(
                theme = theme,
                clock24h = true,
                showDate = true,
                now = now,
                linkLabel = "Ready to connect",
                batteryPct = 92,
                media = MediaInfo(
                    title = "Coastline",
                    artist = "The Tide",
                    album = "Low Tide",
                    playing = true,
                    packageName = "com.spotify.music",
                    available = true
                )
            )
        )
        return bitmap
    }

    private fun coverArt(): Bitmap {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint()
        paint.color = AndroidColor.rgb(16, 64, 92)
        c.drawRect(0f, 0f, 256f, 256f, paint)
        paint.color = AndroidColor.rgb(240, 154, 60)
        c.drawCircle(178f, 82f, 62f, paint)
        paint.color = AndroidColor.rgb(214, 82, 70)
        c.drawRect(0f, 172f, 256f, 256f, paint)
        paint.color = AndroidColor.rgb(244, 226, 190)
        c.drawRect(0f, 176f, 256f, 188f, paint)
        return bmp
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
        view.draw(Canvas(bmp))
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }

    @Test
    fun nowPlayingEmptyShowsCompactIdleAndOpensMusicApp() {
        var opened = 0
        compose.setContent {
            TailGunnerTheme(DashThemes.byId("bluehour")) {
                Box(Modifier.width(412.dp).padding(18.dp).background(Color.Black)) {
                    Column(Modifier.fillMaxWidth()) {
                        NowPlayingCard(
                            media = MediaInfo(),
                            albumArt = null,
                            theme = DashThemes.byId("bluehour"),
                            onPlayPause = {},
                            onNext = {},
                            onPrev = {},
                            onOpenMusic = { opened++ }
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Nothing playing").assertIsDisplayed()
        compose.onNodeWithText("Open music app").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        saveSheet("media-empty-bluehour.png")
    }

    @Test
    fun nowPlayingPlayingShowsCoverProgressAndTogglesTransport() {
        val theme = DashThemes.byId("bluehour")
        val art = coverArt()
        var playing by mutableStateOf(true)
        var pauses = 0
        var nexts = 0
        var prevs = 0
        compose.setContent {
            val media = MediaInfo(
                title = "Coastline",
                artist = "The Tide",
                album = "Low Tide",
                playing = playing,
                packageName = "com.spotify.music",
                available = true,
                positionMs = 30_000L,
                durationMs = 120_000L,
                playbackSpeed = 1f,
                positionAtWallMs = System.currentTimeMillis()
            )
            TailGunnerTheme(theme) {
                Box(Modifier.width(412.dp).padding(18.dp).background(Color.Black)) {
                    Column(Modifier.fillMaxWidth()) {
                        NowPlayingCard(
                            media = media,
                            albumArt = art,
                            theme = theme,
                            onPlayPause = {
                                pauses++
                                playing = !playing
                            },
                            onNext = { nexts++ },
                            onPrev = { prevs++ },
                            onOpenMusic = {}
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Coastline").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(1, pauses); assertFalse(playing) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Play").assertIsDisplayed()
        compose.onNodeWithContentDescription("Next").performClick()
        compose.onNodeWithContentDescription("Previous").performClick()
        compose.runOnIdle {
            assertEquals(1, nexts)
            assertEquals(1, prevs)
            assertTrue(pauses == 1)
        }
        saveSheet("media-playing-bluehour.png")
    }

    @Test
    fun nowPlayingWithoutCoverArtUsesAdaptiveAccentFallback() {
        val theme = DashThemes.byId("cobaltcrest")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(412.dp).padding(18.dp).background(Color.Black)) {
                    NowPlayingCard(
                        media = MediaInfo(
                            title = "Live Radio Stream",
                            artist = "BBC Radio 6",
                            album = "",
                            playing = true,
                            packageName = "com.spotify.music",
                            available = true,
                            durationMs = 0L
                        ),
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
        compose.waitForIdle()
        compose.onNodeWithText("Live Radio Stream").assertIsDisplayed()
        compose.onNodeWithContentDescription("Pause").assertIsDisplayed()
        saveSheet("media-playing-cobaltcrest.png")
    }

    @Test
    fun readinessMeterShowsThreeSegmentsAndLabels() {
        val theme = DashThemes.byId("bluehour")
        var gates by mutableStateOf(1)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(360.dp).background(Color.Black).padding(18.dp)) {
                    ReadinessMeter(ready = gates, total = 3)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("1 OF 3").assertIsDisplayed()
        saveSheet("readiness-1-of-3.png")
        compose.runOnIdle { gates = 2 }
        compose.waitForIdle()
        compose.onNodeWithText("2 OF 3").assertIsDisplayed()
        saveSheet("readiness-2-of-3.png")
        compose.runOnIdle { gates = 3 }
        compose.waitForIdle()
        compose.onNodeWithText("3/3 READY").assertIsDisplayed()
        saveSheet("readiness-3-of-3.png")
    }

    @Test
    fun holdToEndButtonKeepsCopyAndAccessibilityClick() {
        val theme = DashThemes.byId("bluehour")
        var ended = 0
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(360.dp).background(Color.Black).padding(18.dp)) {
                    HoldToEndButton(onEnd = { ended++ }, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Hold to end").assertIsDisplayed()
        val hold = compose.onNodeWithContentDescription("End ride, hold to confirm")
        // A quick tap only starts and cancels the hold; TalkBack's click action ends immediately.
        hold.performClick()
        compose.runOnIdle { assertEquals(0, ended) }
        hold.performSemanticsAction(SemanticsActions.OnClick)
        compose.runOnIdle { assertEquals(1, ended) }
        saveSheet("ride-hold-to-end.png")
    }

    @Test
    fun rideHeroShowsIdleThenLiveArcs() {
        val theme = DashThemes.byId("bluehour")
        val frame = dashFrame(theme)
        var running by mutableStateOf(false)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(412.dp).background(Color(theme.bgBottom)).padding(vertical = 12.dp)) {
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        RidePreviewHero(
                            preview = frame,
                            theme = theme,
                            readyGates = if (running) 3 else 2,
                            running = running,
                            phase = "Streaming to dash",
                            detail = "Google Maps is on the round glass",
                            simulator = false,
                            fps = if (running) 5 else 0,
                            measuredKbps = if (running) 124 else 0
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Standing by").assertIsDisplayed()
        saveSheet("ride-hero-idle-bluehour.png")
        compose.runOnIdle { running = true }
        compose.waitForIdle()
        compose.onNodeWithText("LIVE").assertIsDisplayed()
        compose.onNodeWithText("Streaming to dash").assertIsDisplayed()
        compose.onNodeWithText("5").assertIsDisplayed()
        compose.onNodeWithText("124").assertIsDisplayed()
        saveSheet("ride-hero-live-bluehour.png")
    }

    @Test
    fun ridePreviewInfoStaysOutsideTheVisor() {
        val theme = DashThemes.byId("bluehour")
        val frame = dashFrame(theme)
        var running by mutableStateOf(false)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(412.dp).background(Color(theme.bgBottom)).padding(vertical = 12.dp)) {
                    Column(Modifier.padding(horizontal = 18.dp)) {
                        RidePreviewHero(
                            preview = frame,
                            theme = theme,
                            readyGates = 3,
                            running = running,
                            phase = "Streaming to dash",
                            detail = "Google Maps is on the round glass",
                            simulator = false,
                            fps = if (running) 5 else 0,
                            measuredKbps = if (running) 124 else 0
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        fun assertBelowVisor(vararg labels: String) {
            val visor = compose.onNodeWithContentDescription("Tripper Dash preview")
                .fetchSemanticsNode().boundsInRoot
            for (label in labels) {
                val info = compose.onNodeWithText(label, substring = false).fetchSemanticsNode().boundsInRoot
                assertTrue(
                    "$label must sit below the visor, not on it: info=$info visor=$visor",
                    info.top >= visor.bottom - 0.5f
                )
            }
        }
        fun assertBadgeOnVisor(label: String) {
            val card = compose.onNodeWithTag("rideVisorCard").fetchSemanticsNode().boundsInRoot
            val badge = compose.onNodeWithText(label).fetchSemanticsNode().boundsInRoot
            assertTrue("$label badge should sit on the visor card: badge=$badge card=$card", badge.top >= card.top && badge.bottom <= card.bottom)
            assertTrue("$label badge should sit in the top-right corner", badge.left > card.left + (card.width * 0.5f))
        }
        assertBelowVisor("DASH PREVIEW", "3/3 READY", "Standing by")
        assertBadgeOnVisor("PREVIEW")
        saveSheet("ride-hero-visor-clear-idle.png")
        compose.runOnIdle { running = true }
        compose.waitForIdle()
        assertBelowVisor("Streaming to dash", "5", "124")
        assertBadgeOnVisor("LIVE")
        saveSheet("ride-hero-visor-clear-live.png")
    }

    @Test
    fun roundDashDrawsOnlyTheExactFrameInsideTheGlass() {
        val theme = DashThemes.byId("bluehour")
        val w = 526
        val h = 300
        val frame = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frame)
        val paint = Paint()
        val quadrants = intArrayOf(
            AndroidColor.RED, AndroidColor.GREEN,
            AndroidColor.BLUE, AndroidColor.YELLOW
        )
        for (i in quadrants.indices) {
            paint.color = quadrants[i]
            canvas.drawRect(
                (i % 2) * w / 2f,
                (i / 2) * h / 2f,
                ((i % 2) + 1) * w / 2f,
                ((i / 2) + 1) * h / 2f,
                paint
            )
        }
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.size(412.dp, 260.dp).background(Color.White)) {
                    RoundDash(frame, theme, Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp))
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
        val shot = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(shot))
        // xhdpi: 20 dp inset = 40 px, width = 372 dp = 744 px, height = 744 * 300 / 526.
        val left = 40f
        val top = 40f
        val fw = 744f
        val fh = fw * h / w
        fun assertNear(expected: Int, x: Float, y: Float, what: String) {
            val got = shot.getPixel(x.toInt(), y.toInt())
            val dr = kotlin.math.abs(((got shr 16) and 0xFF) - ((expected shr 16) and 0xFF))
            val dg = kotlin.math.abs(((got shr 8) and 0xFF) - ((expected shr 8) and 0xFF))
            val db = kotlin.math.abs((got and 0xFF) - (expected and 0xFF))
            assertTrue("$what at ($x,$y) got #${Integer.toHexString(got)} expected #${Integer.toHexString(expected)}", dr <= 8 && dg <= 8 && db <= 8)
        }
        // Four source quadrants land untinted and unfiltered inside the glass.
        assertNear(AndroidColor.RED, left + fw * 0.25f, top + fh * 0.30f, "top-left red quadrant")
        assertNear(AndroidColor.GREEN, left + fw * 0.75f, top + fh * 0.30f, "top-right green quadrant")
        assertNear(AndroidColor.BLUE, left + fw * 0.25f, top + fh * 0.75f, "bottom-left blue quadrant")
        assertNear(AndroidColor.YELLOW, left + fw * 0.75f, top + fh * 0.75f, "bottom-right yellow quadrant")
        // Top corners sit outside the hardware glass circle: the white parent shows through,
        // proving there is no halo, rim, scrim or placeholder art painted over the visor.
        assertNear(AndroidColor.WHITE, left + 8f, top + 8f, "top-left outside glass")
        assertNear(AndroidColor.WHITE, left + fw - 8f, top + 8f, "top-right outside glass")
        // The measured circle is shifted low and reaches the frame's bottom edge, so the
        // bottom corners are inside the glass and show the raw frame's lower quadrants.
        assertNear(AndroidColor.BLUE, left + 8f, top + fh - 8f, "bottom-left inside glass")
        assertNear(AndroidColor.YELLOW, left + fw - 8f, top + fh - 8f, "bottom-right inside glass")
        // Nothing is painted outside the frame either.
        assertNear(AndroidColor.WHITE, left - 12f, top + fh * 0.5f, "left of frame")
        assertNear(AndroidColor.WHITE, left + fw + 12f, top + fh * 0.5f, "right of frame")
        shot.recycle()
        frame.recycle()
    }

    @Test
    fun rideVisorIsInsetInsideItsCardWithoutDistortion() {
        val theme = DashThemes.byId("bluehour")
        val frame = dashFrame(theme)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(412.dp).background(Color(theme.bgBottom))) {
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
                }
            }
        }
        compose.waitForIdle()
        val card = compose.onNodeWithTag("rideVisorCard").fetchSemanticsNode().boundsInRoot
        val visor = compose.onNodeWithTag("rideVisor").fetchSemanticsNode().boundsInRoot
        assertTrue("visor left must sit inside the card: card=$card visor=$visor", visor.left >= card.left + 27f)
        assertTrue("visor right must sit inside the card: card=$card visor=$visor", visor.right <= card.right - 27f)
        assertTrue("visor top must sit inside the card: card=$card visor=$visor", visor.top >= card.top + 27f)
        // xhdpi: 412 dp card = 824 px; 14 dp padding each side leaves 768 px at the exact 526:300
        // frame ratio, so the glass is reduced without changing zoom or crop.
        assertEquals(768f, visor.width, 1f)
        assertEquals(768f * 300f / 526f, visor.height, 1f)
        assertEquals(56f, card.height - visor.height, 1f)
        compose.onNodeWithContentDescription("Tripper Dash preview").assertIsDisplayed()
    }

    @Test
    fun mapsProjectionControlSwitchesBetweenPhoneAndDash() {
        val theme = DashThemes.byId("bluehour")
        var mapsOnDash by mutableStateOf(false)
        var projectCalls = 0
        var returnCalls = 0
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(360.dp)) {
                    MapsProjectionControl(
                        mapsOnDash = mapsOnDash,
                        canProject = !mapsOnDash,
                        canReturn = mapsOnDash,
                        hint = "Navigation is on your phone.",
                        onProject = {
                            projectCalls++
                            mapsOnDash = true
                        },
                        onReturn = {
                            returnCalls++
                            mapsOnDash = false
                        }
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("ON PHONE").assertIsDisplayed()
        compose.onNodeWithText("Move maps to the dash").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(1, projectCalls)
            assertTrue(mapsOnDash)
        }
        compose.waitForIdle()
        compose.onNodeWithText("ON DASH").assertIsDisplayed()
        compose.onNodeWithText("Return maps to phone").assertIsEnabled().performClick()
        compose.runOnIdle {
            assertEquals(1, returnCalls)
            assertFalse(mapsOnDash)
        }
    }

    @Test
    fun mapsProjectionControlExplainsWhenUnavailable() {
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(360.dp)) {
                    MapsProjectionControl(
                        mapsOnDash = false,
                        canProject = false,
                        canReturn = false,
                        hint = "Set up Shizuku to move Google Maps onto the dash.",
                        onProject = {},
                        onReturn = {}
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Move maps to the dash").assertIsNotEnabled()
        compose.onNodeWithText("Set up Shizuku to move Google Maps onto the dash.").assertIsDisplayed()
    }
}
