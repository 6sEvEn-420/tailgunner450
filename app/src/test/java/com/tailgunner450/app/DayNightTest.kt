package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class DayNightTest {

    private val delhi = DayNight.Place(28.6139, 77.2090)
    private val delhiOffsetMs = 5 * 3_600_000L + 30 * 60_000L
    private val utcOffsetMs = 0L

    private fun utc(y: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(y, month - 1, day, hour, minute, 0)
        }.timeInMillis

    // ------------------------------------------------------------------ dash theme code

    @Test
    fun dashThemeCodesMatchTheSettingFrame() {
        assertEquals(DashThemeSetting.AUTO, dashThemeFrom(0x55))
        assertEquals(DashThemeSetting.DARK, dashThemeFrom(0xAA))
        assertNull(dashThemeFrom(0x00))
        assertNull(dashThemeFrom(0xFF))
        // Signed bytes from the socket pass through the same mask.
        assertEquals(DashThemeSetting.DARK, dashThemeFrom(0xAA.toByte().toInt()))
        assertEquals(DashThemeSetting.AUTO, dashThemeFrom(0x155))
    }

    @Test
    fun themeSettingFramesFromTheDashDecodeThroughK1g() {
        // Dash -> phone: 8-byte envelope, TLV 03 05 length 1, then 55 (Auto) or AA (Dark).
        val auto = K1g.hexToBytes("000d0002000000000305000155")
        val autoTlv = K1g.parse(auto).single()
        assertEquals(0x03 to 0x05, autoTlv.type to autoTlv.sub)
        assertEquals(DashThemeSetting.AUTO, dashThemeFrom(autoTlv.u8()))

        val dark = K1g.hexToBytes("000d00020000000003050001aa")
        val darkTlv = K1g.parse(dark).single()
        assertEquals(0x03 to 0x05, darkTlv.type to darkTlv.sub)
        assertEquals(DashThemeSetting.DARK, dashThemeFrom(darkTlv.u8()))

        // An unknown value in the same slot must be ignored, not guessed.
        val other = K1g.hexToBytes("000d0002000000000305000177")
        assertNull(dashThemeFrom(K1g.parse(other).single().u8()))
    }

    // ------------------------------------------------------------------ sun position

    @Test
    fun sunIsHighAtNoonInDelhiOnTheLongestDay() {
        // Solar noon in Delhi on 21 June 2026 is about 12:23 IST (06:53 UTC); the maximum elevation
        // is 90 - 28.61 + 23.44 = 84.83 degrees.
        val solarNoon = utc(2026, 6, 21, 6, 53)
        val elev = DayNight.sunElevationDeg(solarNoon, delhi.lat, delhi.lng)
        assertTrue("solar noon elevation was $elev", elev > 84.5 && elev < 85.0)
        assertFalse(DayNight.isNight(solarNoon, delhi, delhiOffsetMs))

        // 12:00 IST (06:30 UTC) is 23 minutes before solar noon, so a little lower but still high.
        val noonIst = utc(2026, 6, 21, 6, 30)
        val earlier = DayNight.sunElevationDeg(noonIst, delhi.lat, delhi.lng)
        assertTrue("12:00 IST elevation was $earlier", earlier > 82.0 && earlier < 84.0)
        assertFalse(DayNight.isNight(noonIst, delhi, delhiOffsetMs))
    }

    @Test
    fun sunIsFarBelowAtMidnightInDelhiOnTheLongestDay() {
        // 00:00 IST on 21 June 2026 = 18:30 UTC on 20 June.
        val midnightIst = utc(2026, 6, 20, 18, 30)
        val elev = DayNight.sunElevationDeg(midnightIst, delhi.lat, delhi.lng)
        assertTrue("midnight elevation was $elev", elev < -35.0 && elev > -40.0)
        assertTrue(DayNight.isNight(midnightIst, delhi, delhiOffsetMs))
    }

    @Test
    fun sunIsNearOverheadAtTheEquatorAtNoonOnTheEquinox() {
        val equinoxNoon = utc(2026, 3, 20, 12, 0)
        val elev = DayNight.sunElevationDeg(equinoxNoon, 0.0, 0.0)
        assertTrue("equinox noon elevation was $elev", elev > 85.0)
        assertFalse(DayNight.isNight(equinoxNoon, DayNight.Place(0.0, 0.0), utcOffsetMs))
    }

    @Test
    fun deltaAtEquinoxNoonIsGreaterThanDeltaAtDelhiNoon() {
        // Sanity: the equator at equinox noon is higher than Delhi at its summer-solstice noon.
        val eq = DayNight.sunElevationDeg(utc(2026, 3, 20, 12, 0), 0.0, 0.0)
        val delhiNoon = DayNight.sunElevationDeg(utc(2026, 6, 21, 6, 53), delhi.lat, delhi.lng)
        assertTrue(eq > delhiNoon)
    }

    // ------------------------------------------------------------------ Auto = by the sun

    @Test
    fun delhiWinterAfternoonTurnsToNightAfterSunset() {
        // Sunset in Delhi on 23 December is around 17:26 IST.
        assertFalse(DayNight.isNight(utc(2026, 12, 23, 11, 30), delhi, delhiOffsetMs)) // 17:00 IST
        assertTrue(DayNight.isNight(utc(2026, 12, 23, 12, 30), delhi, delhiOffsetMs))  // 18:00 IST
        assertFalse(DayNight.isNight(utc(2026, 12, 23, 6, 30), delhi, delhiOffsetMs))  // 12:00 IST
        assertTrue(DayNight.isNight(utc(2026, 12, 22, 19, 0), delhi, delhiOffsetMs))   // 00:30 IST
    }

    @Test
    fun delhiSummerEveningStaysLightUntilAfterSunset() {
        // Sunset in Delhi on 21 June is around 19:22 IST.
        assertFalse(DayNight.isNight(utc(2026, 6, 21, 13, 30), delhi, delhiOffsetMs)) // 19:00 IST
        assertTrue(DayNight.isNight(utc(2026, 6, 21, 14, 30), delhi, delhiOffsetMs))  // 20:00 IST
        assertFalse(DayNight.isNight(utc(2026, 6, 21, 0, 30), delhi, delhiOffsetMs))  // 06:00 IST
    }

    // ------------------------------------------------------------------ before a GPS fix: time-zone stand-in

    @Test
    fun standInIsTheEquatorAtTheZonesMeridian() {
        val zero = DayNight.standIn(0L)
        assertEquals(0.0, zero.lat, 1e-9)
        assertEquals(0.0, zero.lng, 1e-9)

        val india = DayNight.standIn(delhiOffsetMs)
        assertEquals(0.0, india.lat, 1e-9)
        assertEquals(82.5, india.lng, 1e-9)

        val behind = DayNight.standIn(-5 * 3_600_000L)
        assertEquals(-75.0, behind.lng, 1e-9)
    }

    @Test
    fun standInGoesByThePhoneClockBeforeALocationFix() {
        // No place: 12:00 UTC is noon on the UTC meridian (day), 00:00 UTC is midnight (night).
        assertFalse(DayNight.isNight(utc(2026, 3, 20, 12, 0), null, utcOffsetMs))
        assertTrue(DayNight.isNight(utc(2026, 3, 20, 0, 0), null, utcOffsetMs))
        assertTrue(DayNight.isNight(utc(2026, 3, 20, 18, 30), null, utcOffsetMs)) // 18:30 UTC, past sunset
        assertFalse(DayNight.isNight(utc(2026, 3, 20, 17, 0), null, utcOffsetMs))

        // Same instant, different zone: 01:00 UTC is 06:30 in India (day) but night at UTC.
        val t = utc(2026, 3, 20, 1, 0)
        assertTrue(DayNight.isNight(t, null, utcOffsetMs))
        assertFalse(DayNight.isNight(t, null, delhiOffsetMs))

        // 15:00 UTC is 20:30 in India: well after sunset there.
        assertTrue(DayNight.isNight(utc(2026, 3, 20, 15, 0), null, delhiOffsetMs))
    }

    @Test
    fun aRealLocationOverridesTheTimeZoneStandIn() {
        // 19:00 IST on 21 June: still light in Delhi (sunset ~19:22), but the +5:30 stand-in
        // sits on the equator at 82.5 E where the sun set around 18:10 local time.
        val t = utc(2026, 6, 21, 13, 30)
        assertFalse(DayNight.isNight(t, delhi, delhiOffsetMs))
        assertTrue(DayNight.isNight(t, null, delhiOffsetMs))
    }

    @Test
    fun nightIsDecidedByTheElevationThresholdItself() {
        // Direct check on the sunset definition: -0.833 degrees, not the geometric horizon.
        assertEquals(-0.833, DayNight.SUNSET_ELEVATION_DEG, 0.0)
    }
}
