package com.tailgunner450.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Any-app quick launch: installed app discovery, glass row, picker and On the dash integration. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class MusicQuickLaunchUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun installApp(context: Context, pkg: String, label: String) {
        val shadow = Shadows.shadowOf(context.packageManager)
        val activity = ActivityInfo().apply {
            packageName = pkg
            name = "$pkg.MainActivity"
            nonLocalizedLabel = label
            exported = true
            enabled = true
        }
        shadow.addOrUpdateActivity(activity)
        val component = ComponentName(pkg, activity.name)
        shadow.addIntentFilterForActivity(
            component,
            IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) }
        )
    }

    private fun saveSheet(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(824, 1640)
            view.layout(0, 0, 824, 1640)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(AndroidCanvas(bmp))
        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
    }

    @Test
    fun installedAppsAreDiscoveredAndSpotifyResolvesByDefault() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installApp(context, "com.spotify.music", "Spotify")
        installApp(context, "com.google.android.apps.youtube.music", "YouTube Music")
        installApp(context, "com.whatsapp", "WhatsApp")

        val apps = QuickLaunchApps.launchables(context)
        assertTrue(apps.contains(LaunchableApp("com.spotify.music", "Spotify")))
        assertTrue(apps.contains(LaunchableApp("com.google.android.apps.youtube.music", "YouTube Music")))
        assertTrue(apps.contains(LaunchableApp("com.whatsapp", "WhatsApp")))
        assertFalse(apps.any { it.packageName == context.packageName })

        assertTrue(QuickLaunchApps.isInstalled(context, "com.spotify.music"))
        val spotifyIntent = QuickLaunchApps.intentFor(context, "com.spotify.music")
        assertNotNull(spotifyIntent)
        // Plain explicit component start (no ACTION_MAIN / CATEGORY_LAUNCHER). The quick-launch
        // paths still send this through the Shizuku helper because on a phone with a Dual Apps /
        // work-profile copy the system can show the Personal/Work chooser for a direct start too.
        assertEquals("com.spotify.music", spotifyIntent?.component?.packageName)
        assertEquals("com.spotify.music.MainActivity", spotifyIntent?.component?.className)
        assertNull(spotifyIntent?.action)
        assertNull(spotifyIntent?.categories)
        val wantedFlags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        assertEquals(wantedFlags, spotifyIntent?.flags?.and(wantedFlags))
        val spotify = QuickLaunchApps.resolve(context, QuickLaunchApps.DEFAULT_PACKAGE, QuickLaunchApps.DEFAULT_LABEL)
        assertEquals("Spotify", spotify?.label)
        assertFalse(QuickLaunchApps.isInstalled(context, "com.example.missing"))
        assertNull(QuickLaunchApps.resolve(context, "com.example.missing", "Cached label"))
    }

    @Test
    fun glassRowOpensAppAndChangeFires() {
        var opened = 0
        var changed = 0
        var installed by mutableStateOf(true)
        compose.setContent {
            TailGunnerTheme(DashThemes.byId("bluehour")) {
                Box(Modifier.width(360.dp).padding(16.dp).background(Color.Black)) {
                    QuickLaunchGlassRow(
                        label = "Spotify",
                        installed = installed,
                        icon = null,
                        onClick = { opened++ },
                        onChange = { changed++ }
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Spotify").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · tap to open").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open Spotify").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithContentDescription("Change quick-launch app").performClick()
        compose.runOnIdle { assertEquals(1, changed) }

        compose.runOnIdle { installed = false }
        compose.waitForIdle()
        compose.onNodeWithText("Not installed · tap Change").assertIsDisplayed()
        compose.onNodeWithContentDescription("Spotify, not installed").assertIsDisplayed()
    }

    @Test
    fun pickerSearchesAnyInstalledAppAndReturnsChoice() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        installApp(context, "com.spotify.music", "Spotify")
        installApp(context, "com.google.android.apps.youtube.music", "YouTube Music")
        installApp(context, "com.whatsapp", "WhatsApp")
        var picked: Pair<String, String>? = null
        compose.setContent {
            TailGunnerTheme(DashThemes.byId("bluehour")) {
                QuickLaunchAppPickerSheet(
                    currentPackage = "com.spotify.music",
                    onPick = { pkg, label -> picked = pkg to label },
                    onDismiss = {}
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Choose quick-launch app").assertIsDisplayed()
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
        compose.onNode(hasSetTextAction()).performTextInput("whats")
        compose.waitForIdle()
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
        compose.onNodeWithText("Spotify").assertDoesNotExist()
        compose.onNodeWithText("WhatsApp").performClick()
        compose.runOnIdle { assertEquals("com.whatsapp" to "WhatsApp", picked) }
    }

    @Test
    fun onTheDashTileHoldsQuickLaunchUnderAlbumArtAndChangesApp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        installApp(context, "com.spotify.music", "Spotify")
        installApp(context, "com.google.android.apps.youtube.music", "YouTube Music")
        installApp(context, "com.whatsapp", "WhatsApp")
        var pkg by mutableStateOf(QuickLaunchApps.DEFAULT_PACKAGE)
        var label by mutableStateOf(QuickLaunchApps.DEFAULT_LABEL)
        var opened by mutableStateOf(0)
        val theme = DashThemes.byId("bluehour")
        compose.setContent {
            val call by CompanionBus.call.collectAsState()
            var pickerOpen by remember { mutableStateOf(false) }
            TailGunnerTheme(theme) {
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.width(412.dp).padding(18.dp).background(Color.Black)) {
                        MediaTab(
                            media = MediaInfo(),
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
                            quickLaunchPackage = pkg,
                            quickLaunchLabel = label,
                            onQuickLaunchEnabled = {},
                            onQuickLaunchApp = { p, l -> pkg = p; label = l },
                            onOpenQuickLaunchPicker = { pickerOpen = true },
                            onOpenQuickLaunch = { opened++ }
                        )
                    }
                    if (pickerOpen) {
                        QuickLaunchAppPickerSheet(
                            currentPackage = pkg,
                            onPick = { p, l -> pkg = p; label = l; pickerOpen = false },
                            onDismiss = { pickerOpen = false }
                        )
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("On the dash").assertIsDisplayed()
        compose.onNodeWithText("Album art on the dash").assertIsDisplayed()
        compose.onNodeWithText("Quick-launch from the stick").assertIsDisplayed()
        compose.onNodeWithText("Spotify").assertIsDisplayed()
        compose.onNodeWithText("Quick launch · tap to open").assertIsDisplayed()
        saveSheet("media-quicklaunch-bluehour.png")

        compose.onNodeWithContentDescription("Open Spotify").performClick()
        compose.runOnIdle { assertEquals(1, opened) }
        compose.onNodeWithContentDescription("Change quick-launch app").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Choose quick-launch app").assertIsDisplayed()
        compose.onNodeWithText("WhatsApp").performClick()
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals("com.whatsapp", pkg)
            assertEquals("WhatsApp", label)
        }
        compose.onNodeWithText("WhatsApp").assertIsDisplayed()
    }
}
