package com.tailgunner450.app

/**
 * TailGunner Line: the manoeuvre vocabulary drawn on the dash turn card.
 *
 * One canonical [NavInfo.kind] per glyph. The pack is India-only (right-hand drive, left-hand
 * traffic): U-turns hook to the right, roundabouts run clockwise from the 6 o'clock entry, and
 * unnamed ramps and exits default to the left side. Every Google Maps manoeuvre class folds into
 * this vocabulary:
 *
 *  - TURN_* / STRAIGHT / DEPART / NAME_CHANGE -> straight, left, right, slight_*, sharp_*
 *  - TURN_KEEP_* / FORK_* -> keep_left, keep_right (split-road fork glyph)
 *  - TURN_U_TURN_* -> uturn
 *  - MERGE_* -> merge, merge_left, merge_right
 *  - ON_RAMP_* / OFF_RAMP_* -> ramp_* (ramp text) or exit_* (exit text)
 *  - ROUNDABOUT_* -> roundabout (generic enter) or roundabout_exit_1..19
 *  - FERRY_BOAT / FERRY_TRAIN -> ferry, DESTINATION* -> arrive, recalculation -> recalculating
 *
 * [Entry.triggers] are real Google Maps instruction forms; the unit tests require each one to
 * classify to its entry's kind, and the debug gallery shows them under the glyphs.
 */
object ManeuverSpec {
    enum class Group(val title: String) {
        TURNS("Turns"),
        FORKS_MERGES("Forks & merges"),
        RAMPS_EXITS("Ramps & exits"),
        ROUNDABOUTS("Roundabouts"),
        OTHER("Other")
    }

    data class Entry(
        val kind: String,
        val label: String,
        val group: Group,
        val triggers: List<String>
    )

    const val ROUNDABOUT = "roundabout"
    const val ROUNDABOUT_EXIT_PREFIX = "roundabout_exit_"

    /** Highest numbered exit the K1G dash glyph catalog defines (and so the highest TailGunner Line draws). */
    const val MAX_ROUNDABOUT_EXIT = 19

    /**
     * Screen bearing in degrees (0 = right/3 o'clock, 90 = down/6 o'clock, 180 = left, 270 = up)
     * of the exit branch inside the numbered roundabout glyph.
     *
     * India rides on the left, so a roundabout is entered at 6 o'clock and taken clockwise:
     * exit 1 leaves at 9 o'clock, exit 2 straight ahead at 12, exit 3 at 3. From exit 4 on, the
     * compass position stops being meaningful (and bearings near 6 o'clock would crowd the entry
     * stem), so the branch sits at 4:30 and the numeral inside the ring carries the count.
     */
    fun roundaboutBearing(exit: Int): Float = when (exit) {
        1 -> 180f
        2 -> 270f
        3 -> 0f
        else -> 45f
    }

    fun roundaboutExitKind(exit: Int): String = ROUNDABOUT_EXIT_PREFIX + exit.coerceIn(1, MAX_ROUNDABOUT_EXIT)

    /** Exit number in 1..[MAX_ROUNDABOUT_EXIT] for a numbered roundabout kind, or 0 otherwise. */
    fun roundaboutExit(kind: String): Int {
        if (!kind.startsWith(ROUNDABOUT_EXIT_PREFIX)) return 0
        val n = kind.substring(ROUNDABOUT_EXIT_PREFIX.length).toIntOrNull() ?: return 0
        return if (n in 1..MAX_ROUNDABOUT_EXIT) n else 0
    }

    /** Roman-style ordinal used in the example instructions ("2nd", "13th"). */
    fun ordinal(n: Int): String {
        val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    private val turnEntries = listOf(
        Entry("straight", "Straight / depart", Group.TURNS, listOf(
            "Head east on MG Road",
            "Continue straight on NH 48",
            "Continue to follow NH 48"
        )),
        Entry("left", "Left turn", Group.TURNS, listOf(
            "Turn left onto MG Road",
            "Take the 2nd left onto Residency Road",
            "Use the left 2 lanes to turn left onto NH 48"
        )),
        Entry("right", "Right turn", Group.TURNS, listOf(
            "Turn right onto Residency Road",
            "Take the 2nd right onto Church Street"
        )),
        Entry("slight_left", "Slight left", Group.TURNS, listOf(
            "Slight left toward the temple",
            "Bear left onto Old NH 48",
            "Use any lane to turn slightly left onto the ramp to Mysuru"
        )),
        Entry("slight_right", "Slight right", Group.TURNS, listOf(
            "Slight right at Cross Hwy",
            "Turn slightly right",
            "Bear right toward the lake"
        )),
        Entry("sharp_left", "Sharp left", Group.TURNS, listOf(
            "Turn sharp left",
            "Sharp left onto Ghat Road"
        )),
        Entry("sharp_right", "Sharp right", Group.TURNS, listOf(
            "Turn sharp right",
            "Sharp right onto Ghat Road"
        )),
        Entry("uturn", "U-turn (right hook)", Group.TURNS, listOf(
            "Make a U-turn",
            "Make a U-turn onto Main Rd"
        ))
    )

    private val forkEntries = listOf(
        Entry("keep_left", "Keep / fork left", Group.FORKS_MERGES, listOf(
            "Keep left onto NH 48",
            "Keep left at the fork",
            "Take the left fork",
            "Fork left onto Old Highway"
        )),
        Entry("keep_right", "Keep / fork right", Group.FORKS_MERGES, listOf(
            "Keep right to stay on NH 48",
            "Keep right at the fork",
            "Take the right fork",
            "Fork right onto Old Highway"
        )),
        Entry("merge", "Merge", Group.FORKS_MERGES, listOf(
            "Merge onto NH 48",
            "Merge onto NH 48 via the ramp",
            "Use the right lane to merge onto NH 48"
        )),
        Entry("merge_left", "Merge left", Group.FORKS_MERGES, listOf(
            "Merge left onto the expressway"
        )),
        Entry("merge_right", "Merge right", Group.FORKS_MERGES, listOf(
            "Merge right",
            "Merge right onto NH 48"
        ))
    )

    private val rampEntries = listOf(
        Entry("ramp_left", "Ramp left", Group.RAMPS_EXITS, listOf(
            "Take the ramp on the left",
            "Take the ramp",
            "Take the ramp toward the service road"
        )),
        Entry("ramp_right", "Ramp right", Group.RAMPS_EXITS, listOf(
            "Take the ramp on the right"
        )),
        Entry("exit_left", "Exit left", Group.RAMPS_EXITS, listOf(
            "Take the exit",
            "Take exit 13 toward Hwy 99",
            "Keep left to take the exit"
        )),
        Entry("exit_right", "Exit right", Group.RAMPS_EXITS, listOf(
            "Take the exit on the right",
            "Exit right onto Service Rd",
            "Keep right to take the exit toward Hwy 99"
        ))
    )

    private fun roundaboutEntries(): List<Entry> = buildList {
        add(Entry(ROUNDABOUT, "Roundabout (enter)", Group.ROUNDABOUTS, listOf(
            "Enter the roundabout",
            "Go around the rotary"
        )))
        for (n in 1..MAX_ROUNDABOUT_EXIT) {
            val triggers = mutableListOf("At the roundabout, take the ${ordinal(n)} exit onto NH 48")
            when (n) {
                1 -> triggers += "At the roundabout, turn left onto MG Road"
                2 -> triggers += "At the roundabout, go straight onto NH 48"
                3 -> triggers += "At the roundabout, turn right onto Temple Road"
                4 -> triggers += "At the roundabout, make a U-turn"
            }
            add(Entry(roundaboutExitKind(n), "Roundabout exit $n", Group.ROUNDABOUTS, triggers))
        }
    }

    private val otherEntries = listOf(
        Entry("ferry", "Ferry", Group.OTHER, listOf(
            "Take the ferry to the island",
            "Board the ferry",
            "Take the train ferry"
        )),
        Entry("arrive", "Arrive", Group.OTHER, listOf(
            "Your destination is on the left",
            "You have arrived at your destination"
        )),
        Entry("recalculating", "Recalculating", Group.OTHER, listOf(
            "Recalculating…",
            "Rerouting…"
        ))
    )

    val all: List<Entry> = turnEntries + forkEntries + rampEntries + roundaboutEntries() + otherEntries

    fun entries(group: Group): List<Entry> = all.filter { it.group == group }

    private val kindsSet: Set<String> = all.mapTo(HashSet()) { it.kind }

    fun isKnown(kind: String): Boolean = kind in kindsSet
}
