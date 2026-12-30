package com.tailgunner450.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Pins the progressive tab swipe: pages track the finger and snap to the nearest page. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w412dp-h820dp-xhdpi")
class TabPagerTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun pagerTracksAroundHalfwayAndSnapsToTheNextTab() {
        lateinit var state: PagerState
        compose.setContent {
            val pager = rememberPagerState(initialPage = 0, pageCount = { Tab.entries.size })
            SideEffect { state = pager }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("tabPager")) { page ->
                Text(Tab.entries[page].label)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tabPager").performTouchInput {
            down(center)
            // Hold the finger past halfway between Ride (0) and Dash (1) without lifting.
            moveBy(Offset(-500f, 0f))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            val continuous = state.currentPage + state.currentPageOffsetFraction
            assertTrue(
                "expected mid-swipe between tabs, got page=${state.currentPage} offset=${state.currentPageOffsetFraction}",
                continuous > 0.45f && continuous < 0.95f
            )
            }
        compose.onNodeWithTag("tabPager").performTouchInput { up() }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, state.settledPage)
        }
    }

    @Test
    fun pagerCanSwipeBackToThePreviousTab() {
        lateinit var state: PagerState
        compose.setContent {
            val pager = rememberPagerState(initialPage = 2, pageCount = { Tab.entries.size })
            SideEffect { state = pager }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize().testTag("tabPager")) { page ->
                Text(Tab.entries[page].label)
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("tabPager").performTouchInput {
            down(center)
            moveBy(Offset(500f, 0f))
        }
        compose.waitForIdle()
        compose.runOnIdle {
            val continuous = state.currentPage + state.currentPageOffsetFraction
            assertTrue(
                "expected mid-swipe toward previous tab, got page=${state.currentPage} offset=${state.currentPageOffsetFraction}",
                continuous > 1.05f && continuous < 1.55f
            )
        }
        compose.onNodeWithTag("tabPager").performTouchInput { up() }
        compose.waitForIdle()
        compose.runOnIdle {
            assertEquals(1, state.settledPage)
        }
    }
}
