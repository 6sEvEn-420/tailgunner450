package com.tailgunner450.app

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.regex.Pattern

/**
 * Pure-text parsing of Google Maps navigation notifications. Kept Android-free so the
 * rules are covered by JVM unit tests. Tested titles include:
 *   "Head toward Main Rd"
 *   "120 m → Turn right onto Main Rd"
 *   "At the roundabout, take the 2nd exit onto Highway 48"
 *   "Your destination is on the left"
 */
object NavParser {
    private val PAREN = Pattern.compile("\\s*\\([^)]*\\)")
    private val DIST_START = Pattern.compile(
        "^\\s*(\\d+(?:[.,]\\d+)?)\\s?(m|km|ft|mi)\\b\\s*[\\u2192>\\-–—]?\\s*",
        Pattern.CASE_INSENSITIVE
    )
    private val DIST_ANY = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s?(m|km|ft|mi)\\b", Pattern.CASE_INSENSITIVE)
    private val ONTO = Pattern.compile(".*\\bonto\\s+(.+)$", Pattern.CASE_INSENSITIVE)
    private val TOWARD = Pattern.compile(".*\\btowards?\\s+(.+)$", Pattern.CASE_INSENSITIVE)
    private val ON = Pattern.compile(
        "^(?:continue|stay|keep going|go straight|head \\w+)\\s+(?:on|along)\\s+(.+)$",
        Pattern.CASE_INSENSITIVE
    )
    private val LANDMARK = Pattern.compile("\\s+(?:after|past|before|at|near|by)\\s+.*$", Pattern.CASE_INSENSITIVE)
    private val ETA = Pattern.compile("(\\d{1,2}):(\\d{2})\\s*([ap])?\\.?m?\\.?", Pattern.CASE_INSENSITIVE)
    private val FOR_DIST = Pattern.compile("\\s+for\\s+\\d+(?:[.,]\\d+)?\\s?(?:m|km|ft|mi)\\b.*$", Pattern.CASE_INSENSITIVE)
    private val MANOEUVRE = Pattern.compile(
        "^(head|turn|continue|keep|slight|sharp|bear|merge|take|exit|fork|make|go|stay|at the|enter|leave|arriv|your destination|you have|board|use)\\b.*",
        Pattern.CASE_INSENSITIVE
    )
    private val WHITESPACE = Pattern.compile("\\s+")
    private val STREET_THEN = Pattern.compile("(?i),?\\s+(?:and\\s+)?then\\b.*$")
    private val STREET_TAIL = Pattern.compile("[\\s,.;]+$")
    private val ONTO_OR_TOWARD_TAIL = Pattern.compile("\\b(onto|toward|towards)\\b.*$")

    // ---- manoeuvre classification (see ManeuverSpec for the vocabulary and examples) ----
    /**
     * "Use any lane to …", "Use the left 2 lanes to …", "In 200 m, use the right lane to …".
     * A lane hint says which lane to pick, not which way the road goes, so it is dropped before
     * the side is read ("Use the left 2 lanes to turn right" is a right turn).
     */
    private val LANE_PREFIX = Pattern.compile(
        "^(?:in\\s+\\d+(?:[.,]\\d+)?\\s?(?:m|km|ft|mi)\\s*,?\\s*)?use\\s+(?:the\\s+|any\\s+|either\\s+)?" +
            "(?:(?:far\\s+)?(?:left|right|middle|center)(?:most)?\\s+)?\\d*\\s*lane(?:s)?\\s+to\\s+"
    )
    private val SIDE = Pattern.compile("\\b(left|right)\\b")
    private val MERGE_WORD = Pattern.compile("\\bmerge\\b")
    private val EXIT_WORD = Pattern.compile("\\bexit\\b")
    private val RAMP_WORD = Pattern.compile("\\bramp\\b")
    /** "the fork" as a junction; a road called "Fork Road" / "Fork Street" in a landmark tail is not one. */
    private val FORK = Pattern.compile(
        "\\bfork\\b(?!\\s+(?:road|rd|street|st|lane|ln|highway|hwy|avenue|ave|marg|path|way|drive|dr|circle)\\b)"
    )
    private val KEEP_WORD = Pattern.compile("\\b(?:keep|stay)\\b")
    private val SLIGHT_WORD = Pattern.compile("\\b(?:slight|slightly|bear)\\b")
    private val SHARP_WORD = Pattern.compile("\\b(?:sharp|sharply)\\b")
    private val FERRY = Pattern.compile("\\bferry\\b")
    private val UTURN = Pattern.compile("\\bu[\\s\\-–]?turn\\b|\\bturn around\\b")
    private val ROUNDABOUT_WORD = Pattern.compile("\\b(?:roundabout|rotary|traffic circle)\\b")
    private val EXIT_BEFORE_NUM = Pattern.compile("\\b(\\d{1,2})(?:st|nd|rd|th)?\\s+exit\\b")
    private val EXIT_AFTER_NUM = Pattern.compile("\\bexit\\s+(\\d{1,2})\\b")
    private val ORDINAL_WORDS = listOf(
        "first", "second", "third", "fourth", "fifth", "sixth", "seventh", "eighth", "ninth", "tenth",
        "eleventh", "twelfth", "thirteenth", "fourteenth", "fifteenth", "sixteenth", "seventeenth",
        "eighteenth", "nineteenth"
    )
    private val EXIT_BEFORE_WORD = Pattern.compile("\\b(" + ORDINAL_WORDS.joinToString("|") + ")\\s+exit\\b")
    /** "Take the 3rd exit" / "Take the first exit" names a roundabout even without the word roundabout. */
    private val TAKE_ORDINAL_EXIT = Pattern.compile(
        "\\btake the\\s+(?:\\d{1,2}(?:st|nd|rd|th)?|" + ORDINAL_WORDS.joinToString("|") + ")\\s+exit\\b"
    )
    private val ROUNDABOUT_DIRECTION = Pattern.compile(
        "\\b(?:turn|keep|bear|go|head|continue|stay|slight|slightly|sharp|sharply)\\s+" +
            "(?:to\\s+the\\s+|slightly\\s+|sharply\\s+|sharp\\s+)?(left|right|straight)\\b"
    )
    private val ROUNDABOUT_SIDE_EXIT = Pattern.compile("\\b(left|right)\\s+exit\\b")

    fun spaces(s: String?): String =
        WHITESPACE.matcher(
            (s ?: "").replace('\u00A0', ' ').replace('\u202F', ' ').replace('\u2007', ' ')
        ).replaceAll(" ").trim()

    fun looksLikeNavigation(
        pkg: String,
        category: String?,
        channelId: String?,
        groupKey: String?,
        actionTitles: List<String>,
        title: String?
    ): Boolean {
        if (pkg != MAPS) return false
        val hay = listOfNotNull(category, channelId, groupKey).joinToString(" ").lowercase(Locale.ROOT)
        val marker = hay.contains("navigation") ||
            actionTitles.any { it.contains("exit navigation", ignoreCase = true) }
        return marker && !title.isNullOrBlank()
    }

    /**
     * Build a NavInfo from a Maps navigation notification. `progress` / `progressMax` come from
     * the progress-style notification; the latter is total route metres on current Maps builds.
     */
    fun parse(
        title: String?,
        text: String?,
        bigText: String?,
        subText: String?,
        progress: Int,
        progressMax: Int,
        nowMs: Long = System.currentTimeMillis(),
        zone: TimeZone = TimeZone.getDefault()
    ): NavInfo {
        val t = spaces(title)
        val body = spaces(listOfNotNull(text, bigText).joinToString(" ").ifBlank { null })
        val instruction = t.ifBlank { body }
        if (instruction.isBlank()) return NavInfo()
        val combinedTitleBody = "$t $body".trim()
        val turnMeters = turnDistanceMeters(t).takeIf { it > 0 } ?: turnDistanceMeters(combinedTitleBody)
        val cleaned = clean(instruction)
        var road = street(cleaned)
        if (road.isBlank()) road = place(cleaned, body)
        val kind = kind(cleaned)
        val eta = parseEta(subText, nowMs, zone)
        val remaining = if (progressMax >= 100 && progress >= 0) (progressMax - progress).coerceAtLeast(0) else null
        return NavInfo(
            active = true,
            instruction = instruction,
            road = road,
            kind = kind,
            glyph = glyphFor(kind, cleaned),
            turnMeters = turnMeters,
            remainingMeters = remaining,
            etaEpochMs = eta
        )
    }

    /** Distance to the next manoeuvre in whole metres, or 0 if the notification had none. */
    fun turnDistanceMeters(text: String): Int {
        val s = spaces(text)
        val m = DIST_START.matcher(s)
        val d = if (m.find()) m else DIST_ANY.matcher(s).takeIf { it.find() }
        if (d == null) return 0
        val value = d.group(1)!!.replace(',', '.').toDoubleOrNull() ?: return 0
        val meters = when (d.group(2)!!.lowercase(Locale.ROOT)) {
            "km" -> value * 1000.0
            "ft" -> value * 0.3048
            "mi" -> value * 1609.344
            else -> value
        }
        return meters.coerceIn(0.0, 0xFFFF.toDouble()).toInt()
    }

    fun clean(instruction: String): String {
        val s = spaces(instruction)
        val withoutDistance = DIST_START.matcher(s).replaceFirst("")
        return PAREN.matcher(withoutDistance).replaceAll("").trim()
    }

    fun street(instruction: String): String {
        val s = clean(instruction)
        for (p in listOf(ONTO, TOWARD, ON)) {
            val m = p.matcher(s)
            if (m.matches()) return trimStreet(m.group(1)!!)
        }
        return ""
    }

    private fun trimStreet(s: String): String {
        val noDistance = FOR_DIST.matcher(s).replaceFirst("")
        val noLandmark = LANDMARK.matcher(noDistance).replaceFirst("")
        val noTail = STREET_THEN.matcher(noLandmark).replaceFirst("")
        return STREET_TAIL.matcher(noTail).replaceFirst("").trim()
    }

    fun place(instruction: String, body: String): String {
        val c = clean(instruction)
        val t = PAREN.matcher(spaces(body)).replaceAll("").trim()
        if (t.startsWith("at ", ignoreCase = true)) {
            var rest = t.substring(3).trim()
            if (rest.startsWith("the ", ignoreCase = true)) rest = rest.substring(4).trim()
            return rest
        }
        if (c.isNotEmpty() && !MANOEUVRE.matcher(c).matches()) return c
        return ""
    }

    /**
     * Canonical TailGunner Line manoeuvre kind for a Maps instruction (see [ManeuverSpec]).
     * Rules run in order: arrival, recalculation, roundabout, ferry, U-turn, then the road-side
     * manoeuvres (merge, exit, ramp, fork/keep, slight/bear, sharp, plain turn) and finally
     * straight for anything without a side.
     */
    fun kind(instruction: String): String {
        val l = clean(instruction).lowercase(Locale.ROOT)
        if (l.isBlank()) return "straight"
        if (l.startsWith("arriv") || l.contains("destination") || l.startsWith("you have arrived")) return "arrive"
        if (l.contains("recalculat") || l.contains("rerout")) return "recalculating"
        // Work on the manoeuvre clause only: drop lane-picking prefixes and everything from
        // "onto"/"toward" on, which names the road rather than the action.
        val phrase = ONTO_OR_TOWARD_TAIL.matcher(LANE_PREFIX.matcher(l).replaceFirst("")).replaceFirst("")
        // Landmark tails ("after the signal", "at the fork") never carry the manoeuvre side, but the
        // fork keyword is itself a trigger ("Keep left at the fork"). "At the roundabout" at the very
        // start of an instruction is not a tail because no leading whitespace precedes it.
        val head = LANDMARK.matcher(phrase).replaceFirst("")
        // Roundabout, ferry and U-turn words always count in the head, so "Roundabout Road" or
        // "Ferry Road" after "onto" cannot hijack the glyph and "At the roundabout, make a U-turn"
        // stays a roundabout. Inside a landmark tail ("Turn left after the roundabout", "Take the
        // exit after the ferry") they only count when the head names no manoeuvre of its own.
        val headHasAction = SIDE.matcher(head).find() || MERGE_WORD.matcher(head).find() ||
            EXIT_WORD.matcher(head).find() || RAMP_WORD.matcher(head).find() || FORK.matcher(head).find() ||
            KEEP_WORD.matcher(head).find() || SLIGHT_WORD.matcher(head).find() || SHARP_WORD.matcher(head).find() ||
            UTURN.matcher(head).find()
        fun names(pattern: Pattern): Boolean =
            pattern.matcher(head).find() || (!headHasAction && pattern.matcher(phrase).find())
        if (names(ROUNDABOUT_WORD) || TAKE_ORDINAL_EXIT.matcher(head).find()) {
            return roundaboutKind(phrase)
        }
        if (names(FERRY)) return "ferry"
        if (names(UTURN)) return "uturn"
        val sideMatch = SIDE.matcher(head)
        val hasSide = sideMatch.find()
        val side = if (hasSide) sideMatch.group(1) else null
        val sideAt = if (hasSide) sideMatch.start() else Int.MAX_VALUE
        val merge = MERGE_WORD.matcher(head)
        // "Merge right" is a merge; "Turn right to merge onto …" is a turn; "Keep right to merge …" is a keep.
        if (merge.find() && merge.start() < sideAt) return if (side == null) "merge" else "merge_$side"
        // India rides on the left: an exit or ramp with no stated side defaults to the left.
        if (EXIT_WORD.matcher(head).find()) return "exit_${side ?: "left"}"
        if (RAMP_WORD.matcher(head).find()) return "ramp_${side ?: "left"}"
        if (FORK.matcher(phrase).find()) return if (side == null) "straight" else "keep_$side"
        if (KEEP_WORD.matcher(head).find()) return if (side == null) "straight" else "keep_$side"
        if (SLIGHT_WORD.matcher(head).find()) return if (side == null) "straight" else "slight_$side"
        if (SHARP_WORD.matcher(head).find()) return if (side == null) "straight" else "sharp_$side"
        return side ?: "straight"
    }

    private fun roundaboutKind(lower: String): String {
        val exit = roundaboutExitNumber(lower)
        return if (exit in 1..ManeuverSpec.MAX_ROUNDABOUT_EXIT) ManeuverSpec.roundaboutExitKind(exit) else ManeuverSpec.ROUNDABOUT
    }

    /**
     * Exit count named by a roundabout instruction, or 0 when it only names a direction or nothing.
     * India is clockwise, so a plain "turn left" is exit 1, "go straight" exit 2, "turn right" exit 3
     * and a U-turn exit 4.
     */
    private fun roundaboutExitNumber(lower: String): Int {
        EXIT_BEFORE_NUM.matcher(lower).let { if (it.find()) return it.group(1)!!.toInt() }
        EXIT_BEFORE_WORD.matcher(lower).let { if (it.find()) return ORDINAL_WORDS.indexOf(it.group(1).orEmpty()) + 1 }
        EXIT_AFTER_NUM.matcher(lower).let { if (it.find()) return it.group(1)!!.toInt() }
        if (UTURN.matcher(lower).find()) return 4
        ROUNDABOUT_DIRECTION.matcher(lower).let {
            if (it.find()) {
                return when (it.group(1)) {
                    "left" -> 1
                    "right" -> 3
                    else -> 2
                }
            }
        }
        ROUNDABOUT_SIDE_EXIT.matcher(lower).let {
            if (it.find()) return if (it.group(1) == "left") 1 else 3
        }
        return 0
    }

    /** Epoch millis for "Arrive 10:52 pm", or null. Rolls to tomorrow when the clock time has just passed. */
    fun parseEta(subText: String?, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Long? {
        val s = spaces(subText)
        if (s.isBlank()) return null
        val m = ETA.matcher(s)
        if (!m.find()) return null
        val rawHour = m.group(1)!!.toInt()
        val minute = m.group(2)!!.toInt()
        if (minute !in 0..59) return null
        val marker = m.group(3)?.lowercase(Locale.ROOT)
        val hour = when {
            marker == "a" -> if (rawHour == 12) 0 else rawHour
            marker == "p" -> if (rawHour < 12) rawHour + 12 else rawHour
            else -> rawHour
        }
        if (hour !in 0..23) return null
        // A 12-hour notification without its AM/PM marker, or the current hour, is inherently ambiguous.
        // Treat 1..7 with no marker as PM, matching how Maps displays an evening arrival without AM/PM.
        val adjustedHour = if (marker == null && rawHour in 1..7) rawHour + 12 else hour
        val cal = Calendar.getInstance(zone).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, adjustedHour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        var eta = cal.timeInMillis
        // If the stated arrival has passed by more than 12 hours, it is tomorrow's arrival.
        if (eta < nowMs - 12 * 60 * 60 * 1000L) eta += 24 * 60 * 60 * 1000L
        return eta
    }

    /**
     * Map our semantic manoeuvre kind to the dash's field-verified K1G glyph catalog. This is a
     * bookkeeping code only: the video overlay draws TailGunner Line from [kind], and the K1G route
     * card always goes out with glyph 0xFF (the dash's own turn bubble stays hidden).
     * India rides on the left, so roundabouts are clockwise and U-turns are to the right.
     * Kinds with no verified K1G glyph (ferry) fall back to straight (0x09); exits reuse the
     * verified ramp codes.
     */
    fun glyphFor(kind: String, instruction: String, leftHandTraffic: Boolean = true): Int {
        if (kind == ManeuverSpec.ROUNDABOUT || kind.startsWith(ManeuverSpec.ROUNDABOUT_EXIT_PREFIX)) {
            val fromKind = ManeuverSpec.roundaboutExit(kind)
            val exit = if (fromKind > 0) fromKind else roundaboutExitNumber(clean(instruction).lowercase(Locale.ROOT))
            return roundaboutGlyph(exit, leftHandTraffic)
        }
        return when (kind) {
            "arrive" -> 0x00
            "slight_left" -> 0x18
            "left" -> 0x14
            "sharp_left" -> 0x16
            "slight_right" -> 0x19
            "right" -> 0x15
            "sharp_right" -> 0x17
            "uturn" -> if (leftHandTraffic) 0x1A else 0x3D
            "merge_left" -> 0x03
            "merge_right", "merge" -> 0x04
            "keep_left", "fork_left" -> 0x06
            "keep_right", "fork_right" -> 0x05
            "ramp_left", "exit_left" -> 0x28
            "ramp_right", "exit_right" -> 0x27
            "recalculating" -> 0x1C
            else -> 0x09
        }
    }

    private fun roundaboutGlyph(exit: Int, leftHandTraffic: Boolean): Int {
        val e = exit.coerceIn(0, 19)
        val clockwise = leftHandTraffic
        return when {
            clockwise && e <= 9 -> 0x31 + e
            clockwise -> 0x46 + (e - 10)
            e <= 9 -> 0x0A + e
            else -> 0x50 + (e - 10)
        }
    }

    /** Countdown text for the phone preview and the dash ETA chip. */
    fun minutesLeft(etaEpochMs: Long?, nowMs: Long): String {
        if (etaEpochMs == null) return ""
        val mins = ((etaEpochMs - nowMs + 30_000L) / 60_000L).coerceAtLeast(0).toInt()
        return if (mins >= 60) "${mins / 60} h ${mins % 60} min" else "$mins min"
    }

    const val MAPS = "com.google.android.apps.maps"
}
