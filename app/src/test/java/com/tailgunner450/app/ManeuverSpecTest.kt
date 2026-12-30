package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ManeuverSpecTest {

    @Test
    fun catalogueKindsAreUniqueAndCoverEveryGroup() {
        val kinds = ManeuverSpec.all.map { it.kind }
        assertEquals(kinds.size, kinds.toSet().size)
        assertEquals(ManeuverSpec.Group.entries.toSet(), ManeuverSpec.all.map { it.group }.toSet())
        assertTrue(ManeuverSpec.all.all { e -> e.label.isNotBlank() && e.triggers.isNotEmpty() && e.triggers.all { it.isNotBlank() } })
        assertTrue(ManeuverSpec.all.all { ManeuverSpec.isKnown(it.kind) })
        assertFalse(ManeuverSpec.isKnown("fork_left"))
    }

    @Test
    fun everyCatalogueTriggerClassifiesToItsKindThroughKindAndParse() {
        val now = 1_760_000_000_000L
        val utc = TimeZone.getTimeZone("UTC")
        for (entry in ManeuverSpec.all) {
            for (trigger in entry.triggers) {
                assertEquals("kind('$trigger')", entry.kind, NavParser.kind(trigger))
                val nav = NavParser.parse(trigger, null, null, null, -1, 0, now, utc)
                assertTrue("parse('$trigger') active", nav.active)
                assertEquals("parse kind ('$trigger')", entry.kind, nav.kind)
                assertEquals("parse glyph ('$trigger')", NavParser.glyphFor(entry.kind, trigger), nav.glyph)
            }
        }
    }

    @Test
    fun everyCatalogueKindMapsToAValidK1gGlyphCode() {
        for (entry in ManeuverSpec.all) {
            for (leftHandTraffic in listOf(true, false)) {
                val glyph = NavParser.glyphFor(entry.kind, entry.triggers.first(), leftHandTraffic)
                assertTrue("${entry.kind} glyph $glyph", glyph in 0x00..0xFF)
            }
        }
        // The exact field-verified roundabout catalog: clockwise (LHT) exit N, and the RHT mirror.
        for (n in 1..ManeuverSpec.MAX_ROUNDABOUT_EXIT) {
            val kind = ManeuverSpec.roundaboutExitKind(n)
            val lht = if (n <= 9) 0x31 + n else 0x46 + (n - 10)
            assertEquals("LHT exit $n", lht, NavParser.glyphFor(kind, "", leftHandTraffic = true))
            val rht = if (n <= 9) 0x0A + n else 0x50 + (n - 10)
            assertEquals("RHT exit $n", rht, NavParser.glyphFor(kind, "", leftHandTraffic = false))
        }
    }

    @Test
    fun roundaboutExitKindsRoundTripAndClamp() {
        assertEquals(0, ManeuverSpec.roundaboutExit("roundabout"))
        assertEquals(0, ManeuverSpec.roundaboutExit("roundabout_exit_0"))
        assertEquals(0, ManeuverSpec.roundaboutExit("roundabout_exit_20"))
        assertEquals(0, ManeuverSpec.roundaboutExit("roundabout_exit_"))
        assertEquals(0, ManeuverSpec.roundaboutExit("roundabout_exit_x"))
        assertEquals(0, ManeuverSpec.roundaboutExit("left"))
        for (n in 1..ManeuverSpec.MAX_ROUNDABOUT_EXIT) {
            val kind = ManeuverSpec.roundaboutExitKind(n)
            assertEquals("roundabout_exit_$n", kind)
            assertEquals(n, ManeuverSpec.roundaboutExit(kind))
        }
        assertEquals("roundabout_exit_1", ManeuverSpec.roundaboutExitKind(0))
        assertEquals("roundabout_exit_1", ManeuverSpec.roundaboutExitKind(-3))
        assertEquals("roundabout_exit_19", ManeuverSpec.roundaboutExitKind(99))
    }

    @Test
    fun roundaboutBearingsFollowClockwiseIndiaLayout() {
        // Left-hand traffic, clockwise from the 6 o'clock entry: 1 = 9 o'clock, 2 = 12, 3 = 3, rest 4:30.
        assertEquals(180f, ManeuverSpec.roundaboutBearing(1))
        assertEquals(270f, ManeuverSpec.roundaboutBearing(2))
        assertEquals(0f, ManeuverSpec.roundaboutBearing(3))
        for (n in 4..ManeuverSpec.MAX_ROUNDABOUT_EXIT) assertEquals(45f, ManeuverSpec.roundaboutBearing(n))
    }

    @Test
    fun catalogueIsManoeuvresOnlyWithNoSpeedLimitSign() {
        // Scope decision: manoeuvres only; there is deliberately no speed-limit sign in the pack.
        assertFalse(ManeuverSpec.all.any { it.kind.contains("speed") || it.kind.contains("limit") || it.kind.contains("sign") })
        assertEquals(40, ManeuverSpec.all.size)
    }

    @Test
    fun everyCatalogueKindDrawsItsOwnGlyphKey() {
        // If a kind is added to ManeuverSpec without a drawn glyph, glyphKey falls back to
        // "straight" and this fails (the single "straight" entry legitimately maps to itself).
        for (entry in ManeuverSpec.all) {
            assertEquals("glyph key for ${entry.kind}", entry.kind, ManeuverIcons.glyphKey(entry.kind))
        }
        // Legacy aliases, out-of-range roundabout exits and unknown kinds fall back safely.
        assertEquals("keep_left", ManeuverIcons.glyphKey("fork_left"))
        assertEquals("keep_right", ManeuverIcons.glyphKey("fork_right"))
        assertEquals("roundabout", ManeuverIcons.glyphKey("roundabout_exit_0"))
        assertEquals("roundabout", ManeuverIcons.glyphKey("roundabout_exit_25"))
        assertEquals("roundabout", ManeuverIcons.glyphKey("roundabout_exit_x"))
        assertEquals("straight", ManeuverIcons.glyphKey("some_future_manoeuvre"))
        assertEquals("straight", ManeuverIcons.glyphKey(""))
    }

    @Test
    fun ordinalFormatsEnglishSuffixes() {
        assertEquals("1st", ManeuverSpec.ordinal(1))
        assertEquals("2nd", ManeuverSpec.ordinal(2))
        assertEquals("3rd", ManeuverSpec.ordinal(3))
        assertEquals("4th", ManeuverSpec.ordinal(4))
        assertEquals("11th", ManeuverSpec.ordinal(11))
        assertEquals("12th", ManeuverSpec.ordinal(12))
        assertEquals("13th", ManeuverSpec.ordinal(13))
        assertEquals("19th", ManeuverSpec.ordinal(19))
        assertEquals("21st", ManeuverSpec.ordinal(21))
    }
}
