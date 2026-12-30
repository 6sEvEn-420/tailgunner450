package com.tailgunner450.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Stage 5 settings: presentation mode defaults and falls back to FULL, stored in existing prefs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DashModeSettingsTest {

    @Test
    fun dashModeDefaultsToFullAndParsesUnknownValuesAsFull() {
        assertEquals(DashMode.FULL, SettingsSnapshot().dashMode)
        assertEquals(DashMode.FULL, parseDashMode(null))
        assertEquals(DashMode.FULL, parseDashMode(""))
        assertEquals(DashMode.FULL, parseDashMode("BOGUS"))
        assertEquals(DashMode.FULL, parseDashMode("city"))
        assertEquals(DashMode.FULL, parseDashMode("Minimal"))
        for (mode in DashMode.entries) {
            assertEquals(mode, parseDashMode(mode.name))
        }
    }

    @Test
    fun dashModeRoundTripsThroughPreferencesAndCorruptValuesFallBackToFull() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("tailgunner450_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        AppSettings.init(context)
        AppSettings.refresh()
        assertEquals("Fresh preferences default to FULL", DashMode.FULL, AppSettings.current.dashMode)

        AppSettings.setDashMode(DashMode.CITY)
        assertEquals(DashMode.CITY, AppSettings.current.dashMode)
        assertEquals("CITY", prefs.getString("dashMode", null))

        AppSettings.setDashMode(DashMode.MINIMAL)
        assertEquals(DashMode.MINIMAL, AppSettings.current.dashMode)
        assertEquals("MINIMAL", prefs.getString("dashMode", null))

        // A bad or legacy stored value can never leave the dashboard in an unknown mode.
        prefs.edit().putString("dashMode", "TURBO").commit()
        AppSettings.refresh()
        assertEquals("Unknown stored mode falls back to FULL", DashMode.FULL, AppSettings.current.dashMode)

        // A missing preference (existing installs before Stage 5) also lands on FULL.
        prefs.edit().remove("dashMode").commit()
        AppSettings.refresh()
        assertEquals("Missing stored mode falls back to FULL", DashMode.FULL, AppSettings.current.dashMode)

        AppSettings.setDashMode(DashMode.FULL)
        assertEquals(DashMode.FULL, AppSettings.current.dashMode)
        assertEquals("FULL", prefs.getString("dashMode", null))
    }
}
