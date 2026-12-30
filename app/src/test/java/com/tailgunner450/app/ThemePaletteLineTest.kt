package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/**
 * Regression guard for the ThemeCard accent line: the card under test must draw its own
 * palette's capsule, not the currently selected theme's accent.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class ThemePaletteLineTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun channelDistance(a: Int, b: Int): Int {
        val dr = abs(((a shr 16) and 0xFF) - ((b shr 16) and 0xFF))
        val dg = abs(((a shr 8) and 0xFF) - ((b shr 8) and 0xFF))
        val db = abs((a and 0xFF) - (b and 0xFF))
        return dr + dg + db
    }

    @Test
    fun themeCardAccentRuleUsesItsOwnPaletteNotTheActiveTheme() {
        val active = DashThemes.byId("cobaltcrest")
        val card = DashThemes.byId("bluehour")
        compose.setContent {
            TailGunnerTheme(active) {
                Box(
                    Modifier
                        .size(220.dp)
                        .height(166.dp)
                        .background(Color.Black)
                ) {
                    ThemeCard(card, selected = false, onClick = {})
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
        var ownAccent = 999
        var ownAccent2 = 999
        var activeAccent = 999
        // Card is 440 x 332 px at xhdpi; the capsule sits at the bottom-left inside 24 px padding.
        for (y in 140 until 332) {
            for (x in 18 until 100) {
                val c = bmp.getPixel(x, y)
                ownAccent = minOf(ownAccent, channelDistance(c, card.accent))
                ownAccent2 = minOf(ownAccent2, channelDistance(c, card.accent2))
                activeAccent = minOf(activeAccent, channelDistance(c, active.accent))
            }
        }
        bmp.recycle()
        assertTrue("Blue Hour's own accent (blue) was not drawn: best=$ownAccent", ownAccent <= 28)
        assertTrue("Blue Hour's own accent2 (gold) was not drawn: best=$ownAccent2", ownAccent2 <= 40)
        assertTrue(
            "accent line looks like the active Porcelain Ice accent instead: own=$ownAccent active=$activeAccent",
            ownAccent < activeAccent
        )
    }
}
