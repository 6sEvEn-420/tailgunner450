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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import com.tailgunner450.app.ui.ThemedBackdrop
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Off-device render harness for the theme-reactive phone UI: composes the real [ActiveThemeHero]
 * and [ThemeCard] inside [TailGunnerTheme] on a 412 dp-wide canvas (Robolectric native graphics)
 * and draws the activity's view tree into `app/build/theme-sheet/phone-*.png`. Preview sheet
 * only, not a golden test.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class PhoneUiRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun renderThemeHeroAndCards() {
        // Preload the lazy assets so the synchronous Robolectric sheet capture includes every
        // studio hero and card preview (the app decodes these off the UI thread on first draw).
        for (theme in DashThemes.all) {
            if (ThemeStudioArt.supports(theme.id)) {
                ThemeStudioCardArt.image(theme.id)
                ThemeStudioArt.entry(theme.id)
            }
        }
        var current by mutableStateOf(DashThemes.all.first())
        compose.setContent {
            val theme = current
            TailGunnerTheme(theme) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(Color(theme.bgBottom))
                ) {
                    ThemedBackdrop(theme, Modifier.matchParentSize())
                    Column(Modifier.padding(14.dp)) {
                        ActiveThemeHero(theme)
                        Spacer(Modifier.height(16.dp))
                        ThemeShelfHead(ThemeCollection.GUERRILLA, 11)
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            val next = DashThemes.all[(DashThemes.all.indexOf(theme) + 1) % DashThemes.all.size]
                            ThemeCard(theme, selected = true, onClick = {}, modifier = Modifier.weight(1f))
                            ThemeCard(next, selected = false, onClick = {}, modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        val dir = File("build/theme-sheet").apply { mkdirs() }
        for (theme in DashThemes.all) {
            // The single-entry studio cache keeps only the active stage; preload it so the hero
            // draws it on the next waitForIdle without depending on background dispatch timing.
            if (ThemeStudioArt.supports(theme.id)) ThemeStudioArt.entry(theme.id)
            compose.runOnIdle { current = theme }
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
            FileOutputStream(File(dir, "phone-${theme.id}.png")).use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            bmp.recycle()
        }
    }
}
