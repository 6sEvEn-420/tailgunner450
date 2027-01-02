package com.tailgunner450.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Accessibility: the haptic feedback toggle defaults on and round-trips through preferences. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HapticsSettingsTest {

    @Test
    fun hapticsDefaultOnAndRoundTripThroughPreferences() {
        assertTrue("fresh settings keep haptics on", SettingsSnapshot().haptics)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("tailgunner450_settings", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        AppSettings.init(context)
        AppSettings.refresh()
        assertTrue("missing preference defaults to on", AppSettings.current.haptics)

        AppSettings.setHaptics(false)
        assertFalse("toggle off applies immediately", AppSettings.current.haptics)
        assertFalse("stored as a plain boolean", prefs.getBoolean("haptics", true))

        AppSettings.setHaptics(true)
        assertTrue("toggle back on applies immediately", AppSettings.current.haptics)
        assertTrue(prefs.getBoolean("haptics", false))
    }
}
