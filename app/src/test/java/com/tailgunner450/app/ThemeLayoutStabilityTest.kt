package com.tailgunner450.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.tailgunner450.app.ui.TailGunnerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The Dash tab is one vertical scroll column, so any theme-dependent change in the hero's height
 * moves the cards under the rider's finger. Every theme must lay the hero out at the exact same
 * height (same blurb lines, same chip-slot height) at both common phone widths.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class ThemeLayoutStabilityTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun heroHeightIsIdenticalForEveryThemeAt360dpAnd412dp() {
        var width by mutableStateOf(360.dp)
        var theme by mutableStateOf(DashThemes.all.first())
        compose.setContent {
            TailGunnerTheme(theme) {
                Box(Modifier.width(width).testTag("heroWrap")) {
                    ActiveThemeHero(theme)
                }
            }
        }
        val heights = mutableMapOf<String, Float>()
        for (w: Dp in listOf(360.dp, 412.dp)) {
            compose.runOnIdle { width = w }
            compose.waitForIdle()
            heights.clear()
            for (t in DashThemes.all) {
                compose.runOnIdle { theme = t }
                compose.waitForIdle()
                val bounds = compose.onNodeWithTag("heroWrap", useUnmergedTree = true)
                    .fetchSemanticsNode().boundsInRoot
                assertEquals("hero must fill the requested width", w.value * 2f, bounds.width, 0.5f)
                heights[t.id] = bounds.height
            }
            val min = heights.values.min()
            val max = heights.values.max()
            assertEquals(
                "hero height varies across themes at ${w.value}dp: " +
                    heights.entries.joinToString { "${it.key}=${it.value}" },
                min, max, 0.01f
            )
            assertTrue("hero should be a real measured card at ${w.value}dp", max > 200f)
        }
    }
}
