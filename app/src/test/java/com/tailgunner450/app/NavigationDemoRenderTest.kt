package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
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
 * Renders one simulated Google Maps guidance frame through the real [DashRenderer] for repository
 * art (`design/brand/nav-cluster.html` and the README dash demo). The map raster is the hand-built
 * `design/brand/nav-map-789.png` Google-Maps-style crop; the route, rider chevron, turn card and
 * ETA pill are composited by the production renderer exactly as they are during a ride.
 *
 * Output: `app/build/theme-sheet/nav-stream-526x300.png`. Copy it to
 * `design/brand/navigation-stream-526x300.png` for the HTML demo build.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NavigationDemoRenderTest {
    @Test
    fun rendersSimulatedNavigationFrameThroughDashRenderer() {
        val mapFile = listOf(
            File("../design/brand/nav-map-789.png"),
            File("design/brand/nav-map-789.png")
        ).firstOrNull { it.exists() }
        assertNotNull("design/brand/nav-map-789.png is missing", mapFile)
        val map = BitmapFactory.decodeFile(mapFile!!.absolutePath)
        assertNotNull("could not decode the navigation map", map)
        assertEquals(789, map!!.width)
        assertEquals(450, map.height)

        val now = GregorianCalendar(2026, Calendar.DECEMBER, 31, 9, 41, 0).apply {
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val nav = NavInfo(
            active = true,
            instruction = "Turn right onto Residency Rd",
            road = "Residency Rd",
            kind = "right",
            glyph = 0x15,
            turnMeters = 120,
            remainingMeters = 2400,
            etaEpochMs = now + 6 * 60_000L
        )

        val frame = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        DashRenderer().draw(
            Canvas(frame),
            DashRenderer.FrameState(
                theme = DashThemes.byId("bluehour"),
                now = now,
                linkLabel = "Google Maps · live",
                linkLive = true,
                navigating = true,
                nav = nav,
                mapsFrame = map,
                mapsSrc = null,
                health = RideHealthState.LIVE,
                mode = DashMode.FULL
            )
        )

        // The map reaches the corners; the turn card and ETA chip ink sit on top of it.
        val corner = frame.getPixel(8, 8)
        assertTrue("map should paint the frame corner", (corner and 0x00FFFFFF) > 0x202020)
        var darkInk = 0
        for (y in 40 until 96 step 2) {
            for (x in 130 until 400 step 2) {
                if ((frame.getPixel(x, y) and 0x00FFFFFF) < 0x303030) darkInk++
            }
        }
        assertTrue("turn card should be drawn over the map: $darkInk", darkInk > 200)

        val dir = File("build/theme-sheet").apply { mkdirs() }
        FileOutputStream(File(dir, "nav-stream-526x300.png")).use {
            frame.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        frame.recycle()
        map.recycle()
    }
}
