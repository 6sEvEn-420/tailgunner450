package com.tailgunner450.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Quick-launch package validation, Spotify default and persisted app selection. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MusicAppsTest {

    @Test
    fun spotifyIsTheDefaultQuickLaunchApp() {
        assertEquals("com.spotify.music", QuickLaunchApps.DEFAULT_PACKAGE)
        assertEquals("Spotify", QuickLaunchApps.DEFAULT_LABEL)
        assertEquals("com.spotify.music", SettingsSnapshot().quickLaunchPackage)
        assertEquals("Spotify", SettingsSnapshot().quickLaunchLabel)
        assertTrue(SettingsSnapshot().quickLaunchEnabled)
    }

    @Test
    fun packageNamesAreValidatedBeforeStorageOrLaunch() {
        assertTrue(QuickLaunchApps.validPackage("com.spotify.music"))
        assertTrue(QuickLaunchApps.validPackage("com.google.android.apps.youtube.music"))
        assertFalse(QuickLaunchApps.validPackage(""))
        assertFalse(QuickLaunchApps.validPackage("spotify"))
        assertFalse(QuickLaunchApps.validPackage("com.spotify.music; rm -rf /"))
        assertFalse(QuickLaunchApps.validPackage("com.spotify music"))
        assertFalse(QuickLaunchApps.validPackage("com.spotify.music\n"))
        assertFalse(QuickLaunchApps.validPackage("a".repeat(256) + ".b"))
    }

    @Test
    fun quickLaunchSettingPersistsAndRejectsInvalidPackages() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppSettings.init(context)
        AppSettings.setQuickLaunchEnabled(true)
        AppSettings.setQuickLaunchApp("com.spotify.music", "Spotify")
        AppSettings.setQuickLaunchApp("com.whatsapp", "WhatsApp")
        assertTrue(AppSettings.current.quickLaunchEnabled)
        assertEquals("com.whatsapp", AppSettings.current.quickLaunchPackage)
        assertEquals("WhatsApp", AppSettings.current.quickLaunchLabel)

        AppSettings.setQuickLaunchEnabled(false)
        AppSettings.setQuickLaunchApp("not a package", "Nope")
        AppSettings.setQuickLaunchApp("singleword", "Nope")
        assertFalse(AppSettings.current.quickLaunchEnabled)
        assertEquals("com.whatsapp", AppSettings.current.quickLaunchPackage)
        assertEquals("WhatsApp", AppSettings.current.quickLaunchLabel)

        AppSettings.refresh()
        assertFalse(AppSettings.current.quickLaunchEnabled)
        assertEquals("com.whatsapp", AppSettings.current.quickLaunchPackage)

        // Restore the shared singleton defaults for later tests in this JVM.
        AppSettings.setQuickLaunchEnabled(true)
        AppSettings.setQuickLaunchApp(QuickLaunchApps.DEFAULT_PACKAGE, QuickLaunchApps.DEFAULT_LABEL)
    }
}
