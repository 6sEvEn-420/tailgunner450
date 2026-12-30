package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ambient weather guards: Open-Meteo parsing works without Android/org.json, readings are clamped
 * to the K1G heartbeat range, the cache refreshes every 15 minutes or after moving 25 km, and
 * the UI labels say honestly whether the number is live, saved or a fallback.
 */
class WeatherTest {

    private val sample = """
        {"latitude":12.97,"longitude":77.59,"generationtime_ms":0.08,
        "utc_offset_seconds":19800,"timezone":"Asia/Kolkata","timezone_abbreviation":"GMT+5:30",
        "elevation":920.0,
        "current_units":{"time":"iso8601","interval":"seconds","temperature_2m":"°C"},
        "current":{"time":"2026-12-27T14:00","interval":900,"temperature_2m":24.3}}
    """.trimIndent()

    @Test fun parsesCurrentTemperatureFromOpenMeteo() {
        assertEquals(24.3, AmbientWeatherCore.parseTemperature(sample)!!, 1e-9)
        assertEquals(
            -3.5,
            AmbientWeatherCore.parseTemperature("""{"current":{"temperature_2m":-3.5}}""")!!,
            1e-9
        )
        assertEquals(
            31.0,
            AmbientWeatherCore.parseTemperature("""{"current":{"temperature_2m": 31 }}""")!!,
            1e-9
        )
        // The units entry is a quoted string; only the numeric "current" value matches.
        assertEquals(
            19.0,
            AmbientWeatherCore.parseTemperature(
                """{"current_units":{"temperature_2m":"°C"},"current":{"temperature_2m":19}}"""
            )!!,
            1e-9
        )
    }

    @Test fun rejectsMissingOrImplausibleReadings() {
        assertNull(AmbientWeatherCore.parseTemperature(""))
        assertNull(AmbientWeatherCore.parseTemperature("""{"current_units":{"temperature_2m":"°C"}}"""))
        assertNull(AmbientWeatherCore.parseTemperature("""{"current":{"temperature_2m":null}}"""))
        assertNull(AmbientWeatherCore.parseTemperature("""{"current":{"temperature_2m":95.0}}"""))
        assertNull(AmbientWeatherCore.parseTemperature("""{"current":{"temperature_2m":-120.0}}"""))
        assertNull(AmbientWeatherCore.parseTemperature("<html>gateway error</html>"))
    }

    @Test fun buildUrlRoundsCoordinatesAndAsksForCurrentTemperature() {
        val url = AmbientWeatherCore.buildUrl(12.971599, 77.594566)
        assertTrue(url.startsWith("https://api.open-meteo.com/v1/forecast?"))
        assertTrue(url.contains("latitude=12.97"))
        assertTrue(url.contains("longitude=77.59"))
        assertTrue(url.contains("current=temperature_2m"))
        assertTrue(url.contains("timezone=auto"))
        // Always dot decimals, never a comma from a non-English default locale.
        assertFalse(url.contains(","))
    }

    @Test fun clampsToTheHeartbeatRange() {
        assertEquals(23, AmbientWeatherCore.clampTemp(23.4))
        assertEquals(24, AmbientWeatherCore.clampTemp(23.5))
        assertEquals(24, AmbientWeatherCore.clampTemp(24.3))
        assertEquals(-20, AmbientWeatherCore.clampTemp(-35.0))
        assertEquals(80, AmbientWeatherCore.clampTemp(120.0))
        assertEquals(AmbientWeatherCore.FALLBACK_C, AmbientWeatherCore.clampTemp(Double.NaN))
        assertEquals(AmbientWeatherCore.FALLBACK_C, AmbientWeatherCore.clampTemp(Double.POSITIVE_INFINITY))
        assertEquals(28, AmbientWeatherCore.FALLBACK_C)
    }

    @Test fun heartbeatByteForOutsideTemperatureUsesTheRealReading() {
        // The 0x06 0x10 byte is tempC + 40; verify the real reading flows through unchanged.
        val reading = AmbientWeatherCore.clampTemp(AmbientWeatherCore.parseTemperature(sample)!!)
        assertEquals(24, reading)
        val p = DashMessages.heartbeat(
            batteryPct = 80, charging = false, signal = true, gps = true,
            tempC = reading, headingDeg = 90
        )
        val at = K1g.indexOf(p, byteArrayOf(0x06, 0x10))!!
        assertEquals(24 + 40, p[at + 4].toInt() and 0xFF)
    }

    @Test fun refreshRulesEveryFifteenMinutesOrAfterTwentyFiveKilometres() {
        val t0 = 1_800_000_000_000L
        val lat = 12.9716
        val lng = 77.5946
        // Never fetched -> fetch.
        assertTrue(AmbientWeatherCore.shouldRefresh(t0, 0L, lat, lng, null, null))
        // Fresh at the same place -> keep the cached reading.
        assertFalse(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, lat, lng, lat, lng))
        assertFalse(AmbientWeatherCore.shouldRefresh(t0 + AmbientWeatherCore.REFRESH_MS - 1L, t0, lat, lng, lat, lng))
        // Fifteen minutes old -> refresh.
        assertTrue(AmbientWeatherCore.shouldRefresh(t0 + AmbientWeatherCore.REFRESH_MS, t0, lat, lng, lat, lng))
        // Clock moved backwards -> refresh rather than trust the future timestamp.
        assertTrue(AmbientWeatherCore.shouldRefresh(t0 - 1L, t0, lat, lng, lat, lng))
        // Moved about 0.25 degrees north (~27.8 km) -> refresh; 0.05 degrees (~5.6 km) -> keep.
        assertTrue(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, lat + 0.25, lng, lat, lng))
        assertFalse(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, lat + 0.05, lng, lat, lng))
        // No fix yet but a cached place -> decide from the cache; no place at all -> wait.
        assertFalse(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, null, null, lat, lng))
        assertTrue(AmbientWeatherCore.shouldRefresh(t0 + AmbientWeatherCore.REFRESH_MS, t0, null, null, lat, lng))
        assertTrue(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, lat, lng, null, null))
        assertFalse(AmbientWeatherCore.shouldRefresh(t0 + 60_000L, t0, null, null, null, null))
    }

    @Test fun distanceAndCoordinateGuards() {
        // Bengaluru to Chennai is roughly 290 km.
        val d = AmbientWeatherCore.distanceKm(12.9716, 77.5946, 13.0827, 80.2707)
        assertTrue("distance was $d", d in 270.0..310.0)
        assertEquals(0.0, AmbientWeatherCore.distanceKm(12.9716, 77.5946, 12.9716, 77.5946), 1e-6)
        assertTrue(AmbientWeatherCore.validCoords(12.97, 77.59))
        assertFalse(AmbientWeatherCore.validCoords(0.0, 0.0)) // Null Island
        assertFalse(AmbientWeatherCore.validCoords(Double.NaN, 77.59))
        assertFalse(AmbientWeatherCore.validCoords(91.0, 0.0))
        assertFalse(AmbientWeatherCore.validCoords(12.97, 181.0))
    }

    @Test fun ageAndSourceLabelsAreHonest() {
        val now = 1_800_000_000_000L
        assertEquals("", AmbientWeatherCore.ageLabel(now, 0L))
        assertEquals("just now", AmbientWeatherCore.ageLabel(now, now))
        assertEquals("just now", AmbientWeatherCore.ageLabel(now, now - 30_000L))
        assertEquals("7m ago", AmbientWeatherCore.ageLabel(now, now - 7 * 60_000L))
        assertEquals("3h ago", AmbientWeatherCore.ageLabel(now, now - 3 * 3_600_000L))
        assertEquals("2d ago", AmbientWeatherCore.ageLabel(now, now - 2 * 86_400_000L))
        // Future timestamp (clock moved back) never shows a negative age.
        assertEquals("just now", AmbientWeatherCore.ageLabel(now, now + 5_000L))

        assertEquals(
            "Open-Meteo · just now",
            AmbientWeatherCore.sourceDetail(AmbientWeatherCore.SOURCE_LIVE, now - 20_000L, now)
        )
        assertEquals(
            "Open-Meteo · 12m ago",
            AmbientWeatherCore.sourceDetail(AmbientWeatherCore.SOURCE_CACHED, now - 12 * 60_000L, now)
        )
        assertEquals(
            "Offline fallback · not live weather",
            AmbientWeatherCore.sourceDetail(AmbientWeatherCore.SOURCE_FALLBACK, 0L, now)
        )
    }
}
