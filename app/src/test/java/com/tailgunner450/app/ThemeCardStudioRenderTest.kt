package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/**
 * Regression guard for the live card bug: an unselected studio card must show the same studio
 * preview as when selected. Selection may change only the border and the check badge.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class ThemeCardStudioRenderTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun drawCard(): Bitmap {
        val view = compose.activity.window.decorView
        if (view.width == 0 || view.height == 0) {
            view.measure(
                android.view.View.MeasureSpec.makeMeasureSpec(824, android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(820, android.view.View.MeasureSpec.EXACTLY)
            )
            view.layout(0, 0, 824, 820)
        }
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        return bmp
    }

    @Test
    fun unselectedStudioCardShowsTheSameStudioPreviewAsSelected() {
        val theme = DashThemes.byId("cobaltcrest")
        // Preload the cached preview so the synchronous Robolectric capture sees the studio card
        // without waiting on the background decode that the real app starts in produceState.
        ThemeStudioCardArt.image(theme.id)
        var selected by mutableStateOf(false)
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.background(Color.Black).padding(16.dp)) {
                    ThemeCard(theme, selected = selected, onClick = {}, modifier = Modifier.width(220.dp))
                }
            }
        }
        compose.waitForIdle()
        val unselected = drawCard()
        compose.runOnIdle { selected = true }
        compose.waitForIdle()
        val chosen = drawCard()

        // At xhdpi the card sits at (32,32) with 220x166 dp = 440x332 px. Compare the interior away
        // from the rounded 20 dp border and the top-right selected badge.
        val left = 32 + 20
        val top = 32 + 20
        val right = 32 + 440 - 20
        val bottom = 32 + 332 - 20
        val badgeLeft = 32 + 440 - 80
        val badgeBottom = 32 + 80
        var compared = 0
        var differing = 0
        for (y in top until bottom) {
            for (x in left until right) {
                if (x >= badgeLeft && y < badgeBottom) continue
                compared++
                if (unselected.getPixel(x, y) != chosen.getPixel(x, y)) differing++
            }
        }
        assertTrue("sanity: card interior compared ($compared px)", compared > 100_000)
        // Under the old bug the unselected card showed a different generic sky and vector motif, so
        // nearly every interior pixel differed (tens of thousands). Only the badge/border may differ.
        assertTrue(
            "unselected studio card must match the selected studio preview (differing px: $differing of $compared)",
            differing == 0
        )
        unselected.recycle()
        chosen.recycle()
    }
}
