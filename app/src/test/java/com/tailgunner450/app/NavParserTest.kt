package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class NavParserTest {

    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun utcTime(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(utc).apply {
            clear()
            set(year, month, day, hour, minute, 0)
        }.timeInMillis

    // ---------------------------------------------------------------- distance

    @Test
    fun turnDistanceHandlesMetricAndImperialUnits() {
        assertEquals(120, NavParser.turnDistanceMeters("120 m → Turn right onto Main Rd"))
        assertEquals(1200, NavParser.turnDistanceMeters("1.2 km → Turn left"))
        assertEquals(1500, NavParser.turnDistanceMeters("1,5 km bis zum Ziel"))
        assertEquals(152, NavParser.turnDistanceMeters("500 ft then turn right"))
        assertEquals(804, NavParser.turnDistanceMeters("0.5 mi to the exit"))
        assertEquals(200, NavParser.turnDistanceMeters("In 200 m, turn right"))
        assertEquals(0, NavParser.turnDistanceMeters("Turn right onto 5th Avenue"))
        assertEquals(0, NavParser.turnDistanceMeters("At the roundabout, take the 2nd exit"))
        assertEquals(0, NavParser.turnDistanceMeters(""))
    }

    @Test
    fun turnDistanceIsClampedToSixteenBitRange() {
        assertEquals(65535, NavParser.turnDistanceMeters("999 km → Turn right"))
    }

    // ---------------------------------------------------------------- cleaning and roads

    @Test
    fun cleanStripsDistancePrefixAndParentheticalHints() {
        assertEquals("Turn right onto Main Rd", NavParser.clean("120 m → Turn right onto Main Rd"))
        assertEquals("Turn left onto MG Road", NavParser.clean("Turn left onto MG Road (keep left)"))
        assertEquals("Head toward Main Rd", NavParser.clean("  Head   toward   Main Rd "))
        assertEquals("", NavParser.clean("400 m →"))
    }

    @Test
    fun streetExtractsRoadNamesFromCommonPhrases() {
        assertEquals("Main Rd", NavParser.street("120 m → Turn right onto Main Rd"))
        assertEquals("Main Rd", NavParser.street("Head toward Main Rd"))
        assertEquals("Main Rd", NavParser.street("Head north on Main Rd"))
        assertEquals("NH 48", NavParser.street("Continue on NH 48 for 2 km"))
        assertEquals("Highway 48", NavParser.street("At the roundabout, take the 2nd exit onto Highway 48"))
        assertEquals("MG Road", NavParser.street("Turn left onto MG Road after the signal"))
        assertEquals("Residency Road", NavParser.street("Turn right onto Residency Road, then continue"))
        assertEquals("", NavParser.street("Turn right"))
        assertEquals("", NavParser.street("Your destination is on the left"))
    }

    @Test
    fun placeFallsBackToNonManoeuvreTitlesAndAtClauses() {
        assertEquals("", NavParser.place("Turn right", ""))
        assertEquals("", NavParser.place("Head toward Main Rd", ""))
        assertEquals("corner of 5th Ave", NavParser.place("Turn right", "at the corner of 5th Ave"))
        assertEquals("Museum Road", NavParser.place("Museum Road", ""))
    }

    // ---------------------------------------------------------------- manoeuvre kinds

    @Test
    fun kindClassifiesTurnsByManoeuvreNotByRoadName() {
        assertEquals("right", NavParser.kind("Turn right onto Left Street"))
        assertEquals("left", NavParser.kind("Turn left onto Right Rd"))
        assertEquals("right", NavParser.kind("Turn right"))
        assertEquals("left", NavParser.kind("Turn left"))
        assertEquals("straight", NavParser.kind("Head north on Main Rd"))
        assertEquals("straight", NavParser.kind("Continue straight on Main Rd"))
    }

    @Test
    fun kindClassifiesSlightSharpAndBearTurns() {
        assertEquals("slight_right", NavParser.kind("Bear right toward the lake"))
        assertEquals("slight_right", NavParser.kind("Slight right toward the temple"))
        assertEquals("slight_left", NavParser.kind("Slightly left"))
        assertEquals("slight_left", NavParser.kind("Slight left at the signal"))
        assertEquals("sharp_right", NavParser.kind("Turn sharp right"))
        assertEquals("sharp_left", NavParser.kind("Sharp left onto Ghat Road"))
    }

    @Test
    fun kindSeparatesKeepAndForkFromSlightCurves() {
        // "Keep left/right" and anything "at the fork" get the split-road fork glyph; "Slight/Bear"
        // on their own stay gentle curves.
        assertEquals("keep_left", NavParser.kind("Keep left onto NH 48"))
        assertEquals("keep_right", NavParser.kind("Keep right"))
        assertEquals("keep_left", NavParser.kind("Keep left at the fork"))
        assertEquals("keep_right", NavParser.kind("Keep right at the fork"))
        assertEquals("keep_right", NavParser.kind("Keep right to stay on NH 48"))
        assertEquals("keep_left", NavParser.kind("Bear left at the fork"))
        assertEquals("keep_left", NavParser.kind("Fork left onto Old Highway"))
        assertEquals("keep_right", NavParser.kind("Fork right onto Old Highway"))
        assertEquals("keep_left", NavParser.kind("Take the left fork"))
        assertEquals("keep_right", NavParser.kind("Take the right fork onto Old Highway"))
        assertEquals("keep_left", NavParser.kind("At the fork, keep left"))
        assertEquals("straight", NavParser.kind("Continue straight at the fork"))
        assertEquals("keep_left", NavParser.kind("Turn left at the fork"))
        assertEquals("keep_right", NavParser.kind("At the fork, turn right onto NH 48"))
        // A street named "Fork Road" in a landmark tail is not a fork.
        assertEquals("left", NavParser.kind("Turn left at Fork Road"))
    }

    @Test
    fun kindClassifiesRoundaboutsUTurnsRampsMergesAndArrival() {
        assertEquals("roundabout_exit_2", NavParser.kind("At the roundabout, take the 2nd exit onto Highway 48"))
        assertEquals("roundabout", NavParser.kind("Go around the rotary"))
        assertEquals("uturn", NavParser.kind("Make a U-turn"))
        assertEquals("uturn", NavParser.kind("Make a u-turn onto Main Rd"))
        assertEquals("merge_right", NavParser.kind("Merge right"))
        assertEquals("merge", NavParser.kind("Merge"))
        assertEquals("merge_left", NavParser.kind("Merge left onto the expressway"))
        assertEquals("merge", NavParser.kind("Merge onto NH 48 via the ramp"))
        assertEquals("ramp_right", NavParser.kind("Take the ramp on the right"))
        assertEquals("ramp_left", NavParser.kind("Take the ramp"))
        assertEquals("exit_right", NavParser.kind("Exit right onto Service Rd"))
        assertEquals("exit_left", NavParser.kind("Take the exit"))
        assertEquals("arrive", NavParser.kind("Your destination is on the left"))
        assertEquals("arrive", NavParser.kind("You have arrived"))
        assertEquals("recalculating", NavParser.kind("Recalculating…"))
        assertEquals("recalculating", NavParser.kind("Rerouting…"))
        assertEquals("ferry", NavParser.kind("Take the ferry to the island"))
        assertEquals("ferry", NavParser.kind("Board the ferry"))
        assertEquals("ferry", NavParser.kind("Take the train ferry"))
    }

    @Test
    fun kindClassifiesNumberedSideStreetsAndLaneHints() {
        // "Take the 2nd right/left" counts side streets, not exits: it stays a plain turn.
        assertEquals("right", NavParser.kind("Take the 2nd right onto Church Street"))
        assertEquals("left", NavParser.kind("Take the 2nd left onto Residency Road"))
        assertEquals("left", NavParser.kind("Take the 3rd left onto Temple Road"))
        assertEquals("right", NavParser.kind("Take the 1st right"))
        // Lane-picking hints never override the direction of the manoeuvre.
        assertEquals("left", NavParser.kind("Use the left 2 lanes to turn left onto NH 48"))
        assertEquals("right", NavParser.kind("Use the right 2 lanes to turn right onto NH 48"))
        assertEquals("right", NavParser.kind("Use the left 2 lanes to turn right onto NH 48"))
        assertEquals("left", NavParser.kind("Use the rightmost lane to turn left"))
        assertEquals("right", NavParser.kind("Use the far right lane to turn right"))
        assertEquals("slight_left", NavParser.kind("Use any lane to turn slightly left onto the ramp to Mysuru"))
        assertEquals("merge", NavParser.kind("Use the right lane to merge onto NH 48"))
        assertEquals("left", NavParser.kind("In 200 m, use the right lane to turn left"))
    }

    @Test
    fun kindSeparatesMergesFromTurnsAndKeeps() {
        // "Merge right" merges; "Turn right to merge" turns; "Keep right to merge" keeps right.
        assertEquals("merge_right", NavParser.kind("Merge right onto NH 48"))
        assertEquals("right", NavParser.kind("Turn right to merge onto NH 48"))
        assertEquals("keep_right", NavParser.kind("Keep right to merge onto NH 48"))
    }

    @Test
    fun kindClassifiesExitsAndRampsWithIndiaDefaults() {
        assertEquals("exit_left", NavParser.kind("Take exit 13 toward Hwy 99"))
        assertEquals("exit_left", NavParser.kind("Keep left to take the exit"))
        assertEquals("exit_left", NavParser.kind("Take the exit toward MG Road"))
        assertEquals("exit_right", NavParser.kind("Take the exit on the right"))
        assertEquals("exit_right", NavParser.kind("Keep right to take the exit toward Hwy 99"))
        // A lane hint does not turn an unnamed exit into a right-hand exit in India.
        assertEquals("exit_left", NavParser.kind("Use the right 2 lanes to take exit 13 toward Hwy 99"))
        assertEquals("ramp_left", NavParser.kind("Take the ramp on the left"))
        assertEquals("ramp_left", NavParser.kind("Take the ramp onto NH 48"))
        assertEquals("ramp_right", NavParser.kind("Take the ramp on the right"))
        assertEquals("ramp_right", NavParser.kind("Keep right to take the ramp"))
    }

    @Test
    fun kindClassifiesRoundaboutDirectionsAndExitCounts() {
        assertEquals("roundabout", NavParser.kind("Enter the roundabout"))
        assertEquals("roundabout", NavParser.kind("At the roundabout, take the 25th exit"))
        // India is clockwise from the 6 o'clock entry: left = exit 1, straight = 2, right = 3, U-turn = 4.
        assertEquals("roundabout_exit_1", NavParser.kind("At the roundabout, turn left onto MG Road"))
        assertEquals("roundabout_exit_1", NavParser.kind("At the roundabout, take the first exit onto MG Road"))
        assertEquals("roundabout_exit_2", NavParser.kind("At the roundabout, go straight onto NH 48"))
        assertEquals("roundabout_exit_2", NavParser.kind("At the roundabout, continue straight onto NH 48"))
        assertEquals("roundabout_exit_3", NavParser.kind("At the roundabout, turn right onto Temple Road"))
        assertEquals("roundabout_exit_4", NavParser.kind("At the roundabout, make a U-turn"))
        assertEquals("roundabout_exit_4", NavParser.kind("At the roundabout, take the fourth exit"))
        assertEquals("roundabout_exit_1", NavParser.kind("At the roundabout, keep left"))
        assertEquals("roundabout_exit_3", NavParser.kind("At the roundabout, take exit 3 onto NH 48"))
        assertEquals("roundabout_exit_12", NavParser.kind("At the roundabout, take the 12th exit"))
        assertEquals("roundabout_exit_19", NavParser.kind("At the roundabout, take the nineteenth exit"))
        // "Take the 2nd exit" is a roundabout even when the word roundabout is missing …
        assertEquals("roundabout_exit_2", NavParser.kind("Take the 2nd exit onto Highway 48"))
        // … while a numbered highway exit is not.
        assertEquals("exit_left", NavParser.kind("Take exit 13 toward Hwy 99"))
    }

    @Test
    fun kindReadsTheManoeuvreFromTheActionClauseNotRoadNames() {
        assertEquals("right", NavParser.kind("Turn right onto Roundabout Road"))
        assertEquals("left", NavParser.kind("Turn left onto Ferry Road"))
        assertEquals("right", NavParser.kind("Turn right onto U-Turn Street"))
        assertEquals("right", NavParser.kind("Turn right onto Exit Road"))
        assertEquals("left", NavParser.kind("Turn left onto Fork Road"))
        assertEquals("straight", NavParser.kind("Continue onto Ramp Road"))
        // A roundabout, ferry or U-turn named only as a landmark does not override the turn.
        assertEquals("left", NavParser.kind("Turn left after the roundabout"))
        assertEquals("right", NavParser.kind("Turn right before the roundabout"))
        assertEquals("left", NavParser.kind("Turn left after the ferry"))
        assertEquals("exit_left", NavParser.kind("Take the exit after the ferry"))
        assertEquals("left", NavParser.kind("Turn left after the U-turn Street"))
        // …while a real roundabout action preceded by a timing clause is still a roundabout.
        assertEquals("roundabout_exit_3", NavParser.kind("Go straight, then at the roundabout, take the 3rd exit onto NH 48"))
        assertEquals("roundabout_exit_2", NavParser.kind("Take the 2nd exit at the roundabout"))
    }

    // ---------------------------------------------------------------- glyphs

    @Test
    fun glyphsFollowTheFieldVerifiedCatalogForLeftHandTraffic() {
        assertEquals(0x00, NavParser.glyphFor("arrive", "Your destination is on the left"))
        assertEquals(0x18, NavParser.glyphFor("slight_left", ""))
        assertEquals(0x14, NavParser.glyphFor("left", ""))
        assertEquals(0x16, NavParser.glyphFor("sharp_left", ""))
        assertEquals(0x19, NavParser.glyphFor("slight_right", ""))
        assertEquals(0x15, NavParser.glyphFor("right", ""))
        assertEquals(0x17, NavParser.glyphFor("sharp_right", ""))
        assertEquals(0x1A, NavParser.glyphFor("uturn", "", leftHandTraffic = true))
        assertEquals(0x3D, NavParser.glyphFor("uturn", "", leftHandTraffic = false))
        assertEquals(0x03, NavParser.glyphFor("merge_left", ""))
        assertEquals(0x04, NavParser.glyphFor("merge_right", ""))
        assertEquals(0x04, NavParser.glyphFor("merge", ""))
        assertEquals(0x06, NavParser.glyphFor("keep_left", ""))
        assertEquals(0x05, NavParser.glyphFor("keep_right", ""))
        assertEquals(0x06, NavParser.glyphFor("fork_left", ""))
        assertEquals(0x05, NavParser.glyphFor("fork_right", ""))
        assertEquals(0x28, NavParser.glyphFor("ramp_left", ""))
        assertEquals(0x27, NavParser.glyphFor("ramp_right", ""))
        assertEquals(0x28, NavParser.glyphFor("exit_left", ""))
        assertEquals(0x27, NavParser.glyphFor("exit_right", ""))
        assertEquals(0x09, NavParser.glyphFor("ferry", ""))
        assertEquals(0x1C, NavParser.glyphFor("recalculating", ""))
        assertEquals(0x09, NavParser.glyphFor("straight", ""))
    }

    @Test
    fun roundaboutGlyphsFollowExitNumberAndTrafficSide() {
        assertEquals(0x31, NavParser.glyphFor("roundabout", "At the roundabout"))
        assertEquals(0x33, NavParser.glyphFor("roundabout", "At the roundabout, take the 2nd exit onto Highway 48"))
        assertEquals(0x3A, NavParser.glyphFor("roundabout", "At the roundabout, take the 9th exit"))
        assertEquals(0x46, NavParser.glyphFor("roundabout", "At the roundabout, take the 10th exit"))
        assertEquals(0x48, NavParser.glyphFor("roundabout", "At the roundabout, take the 12th exit"))
        assertEquals(0x32, NavParser.glyphFor("roundabout", "At the roundabout, turn left onto MG Road"))
        // A numbered roundabout kind carries its exit count on its own
        assertEquals(0x33, NavParser.glyphFor("roundabout_exit_2", ""))
        assertEquals(0x34, NavParser.glyphFor("roundabout_exit_3", ""))
        assertEquals(0x48, NavParser.glyphFor("roundabout_exit_12", ""))
        assertEquals(0x4F, NavParser.glyphFor("roundabout_exit_19", ""))
        assertEquals(0x31, NavParser.glyphFor("roundabout_exit_25", ""))
        assertEquals(0x31, NavParser.glyphFor("roundabout_exit_x", ""))
        // Right-hand traffic variants
        assertEquals(0x0C, NavParser.glyphFor("roundabout", "At the roundabout, take the 2nd exit", leftHandTraffic = false))
        assertEquals(0x0C, NavParser.glyphFor("roundabout_exit_2", "", leftHandTraffic = false))
        assertEquals(0x50, NavParser.glyphFor("roundabout", "At the roundabout, take the 10th exit", leftHandTraffic = false))
        assertEquals(0x52, NavParser.glyphFor("roundabout", "At the roundabout, take the 12th exit", leftHandTraffic = false))
        // Absurd exit numbers clamp instead of overflowing into other glyphs
        val clamped = NavParser.glyphFor("roundabout", "At the roundabout, take the 99th exit")
        assertTrue(clamped in 0x00..0xFF)
        assertEquals(0x4F, clamped)
    }

    // ---------------------------------------------------------------- ETA

    @Test
    fun parseEtaReadsTwelveHourTimes() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 21, 0)
        val eta = NavParser.parseEta("Arrive 10:52 pm", now, utc)
        assertNotNull(eta)
        val c = Calendar.getInstance(utc).apply { timeInMillis = eta!! }
        assertEquals(2026, c.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, c.get(Calendar.MONTH))
        assertEquals(10, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(22, c.get(Calendar.HOUR_OF_DAY))
        assertEquals(52, c.get(Calendar.MINUTE))
        assertEquals(0, c.get(Calendar.SECOND))
    }

    @Test
    fun parseEtaRollsMidnightArrivalToTomorrow() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 23, 30)
        val eta = NavParser.parseEta("Arrive 12:15 am", now, utc)
        assertNotNull(eta)
        val c = Calendar.getInstance(utc).apply { timeInMillis = eta!! }
        assertEquals(11, c.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, c.get(Calendar.HOUR_OF_DAY))
        assertEquals(15, c.get(Calendar.MINUTE))
        assertTrue(eta!! > now)
    }

    @Test
    fun parseEtaTreatsMarkerlessEarlyHoursAsEvening() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 18, 0)
        val eta = NavParser.parseEta("Arrive 7:45", now, utc)
        assertNotNull(eta)
        val c = Calendar.getInstance(utc).apply { timeInMillis = eta!! }
        assertEquals(19, c.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, c.get(Calendar.MINUTE))
    }

    @Test
    fun parseEtaRejectsGarbage() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 18, 0)
        assertNull(NavParser.parseEta(null, now, utc))
        assertNull(NavParser.parseEta("   ", now, utc))
        assertNull(NavParser.parseEta("4.4 km · 18 min", now, utc))
        assertNull(NavParser.parseEta("Arrive 25:99", now, utc))
        assertNull(NavParser.parseEta("Arrive 10:75 pm", now, utc))
    }

    // ---------------------------------------------------------------- full parse

    @Test
    fun parseBuildsCompleteNavInfoFromMapsNotification() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 21, 0)
        val nav = NavParser.parse(
            title = "120 m → Turn right onto Main Rd",
            text = "then keep left",
            bigText = null,
            subText = "Arrive 10:52 pm · 4.4 km",
            progress = 1000,
            progressMax = 5400,
            nowMs = now,
            zone = utc
        )
        assertTrue(nav.active)
        assertEquals("120 m → Turn right onto Main Rd", nav.instruction)
        assertEquals("Main Rd", nav.road)
        assertEquals("right", nav.kind)
        assertEquals(0x15, nav.glyph)
        assertEquals(120, nav.turnMeters)
        assertEquals(4400, nav.remainingMeters)
        assertEquals(utcTime(2026, Calendar.JANUARY, 10, 22, 52), nav.etaEpochMs)
    }

    @Test
    fun parseHandlesRoundaboutAndDestination() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 21, 0)
        val round = NavParser.parse(
            title = "At the roundabout, take the 2nd exit onto Highway 48",
            text = null, bigText = null, subText = null, progress = -1, progressMax = 0,
            nowMs = now, zone = utc
        )
        assertTrue(round.active)
        assertEquals("roundabout_exit_2", round.kind)
        assertEquals(0x33, round.glyph)
        assertEquals("Highway 48", round.road)
        assertNull(round.remainingMeters)
        assertNull(round.etaEpochMs)

        val arrive = NavParser.parse(
            title = "Your destination is on the left",
            text = null, bigText = null, subText = "Arrive 10:52 pm", progress = 5400, progressMax = 5400,
            nowMs = now, zone = utc
        )
        assertEquals("arrive", arrive.kind)
        assertEquals(0x00, arrive.glyph)
        assertEquals(0, arrive.remainingMeters)
    }

    @Test
    fun parseFallsBackToBodyWhenTitleIsBlankAndHandlesEmptyInput() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 21, 0)
        val bodyOnly = NavParser.parse(
            title = null, text = "200 m → Turn left onto Residency Road", bigText = null, subText = null,
            progress = -1, progressMax = 0, nowMs = now, zone = utc
        )
        assertTrue(bodyOnly.active)
        assertEquals("200 m → Turn left onto Residency Road", bodyOnly.instruction)
        assertEquals("left", bodyOnly.kind)
        assertEquals(200, bodyOnly.turnMeters)
        assertEquals("Residency Road", bodyOnly.road)

        assertFalse(NavParser.parse(null, null, null, null, -1, 0, now, utc).active)
        assertFalse(NavParser.parse("   ", "  ", null, null, -1, 0, now, utc).active)
    }

    @Test
    fun progressShorterThanHundredIsNotTreatedAsMetres() {
        val now = utcTime(2026, Calendar.JANUARY, 10, 21, 0)
        val nav = NavParser.parse(
            "Head toward Main Rd", null, null, null, progress = 3, progressMax = 9, nowMs = now, zone = utc
        )
        assertNull(nav.remainingMeters)
        val nav2 = NavParser.parse(
            "Head toward Main Rd", null, null, null, progress = 150, progressMax = 100, nowMs = now, zone = utc
        )
        assertEquals(0, nav2.remainingMeters)
    }

    // ---------------------------------------------------------------- notification filter

    @Test
    fun onlyMapsNavigationNotificationsAreAccepted() {
        assertTrue(NavParser.looksLikeNavigation(NavParser.MAPS, null, "navigation", null, emptyList(), "Turn right"))
        assertTrue(NavParser.looksLikeNavigation(NavParser.MAPS, "navigation", "other", null, emptyList(), "Turn right"))
        assertTrue(NavParser.looksLikeNavigation(NavParser.MAPS, null, "maps", "group:navigation", emptyList(), "Turn right"))
        assertTrue(NavParser.looksLikeNavigation(NavParser.MAPS, "promo", "promo", null, listOf("Exit navigation"), "Turn right"))
        assertFalse(NavParser.looksLikeNavigation("com.example.maps", null, "navigation", null, emptyList(), "Turn right"))
        assertFalse(NavParser.looksLikeNavigation(NavParser.MAPS, "promo", "promo", "group:promo", listOf("Open", "Share"), "Try a new place"))
        assertFalse(NavParser.looksLikeNavigation(NavParser.MAPS, "navigation", null, null, emptyList(), null))
    }

    // ---------------------------------------------------------------- misc

    @Test
    fun minutesLeftFormatsDurations() {
        val now = 1_000_000L
        assertEquals("", NavParser.minutesLeft(null, now))
        assertEquals("0 min", NavParser.minutesLeft(now - 60_000, now))
        assertEquals("2 min", NavParser.minutesLeft(now + 90_000, now))
        assertEquals("1 h 30 min", NavParser.minutesLeft(now + 90 * 60_000L, now))
        assertEquals("2 h 0 min", NavParser.minutesLeft(now + 120 * 60_000L - 20_000, now))
    }

    @Test
    fun spacesNormalisesUnicodeWhitespace() {
        assertEquals("Turn right onto Main Rd", NavParser.spaces(" Turn\u00A0right\u202Fonto   Main\tRd "))
        assertEquals("", NavParser.spaces(null))
    }
}
