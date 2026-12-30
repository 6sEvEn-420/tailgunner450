package com.tailgunner450.app

import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Calendar

/** K1G control messages for the Tripper Dash (firmware 11.61+ family, incl. Guerrilla 450). */
object DashMessages {
    const val DASH_IP = "192.168.1.1"
    const val BROADCAST = "192.168.1.255"
    const val CTRL_PORT = 2000
    const val RX_PORT = 2002
    const val RTP_PORT = 5000
    const val SSID_PREFIX = "RE_"
    const val DEFAULT_PASSPHRASE = "12345678"
    const val FRAME_WIDTH = 526
    const val FRAME_HEIGHT = 300

    const val UNIT_KM_TENTHS = 0x10
    const val UNIT_METERS = 0x30
    const val GLYPH_NONE = 0xFF

    // ---------------------------------------------------------------- handshake

    /** Ask the dash for its RSA public key (type 08 = phone -> dash session). */
    fun authRequest(): ByteArray = K1g.hexToBytes("0016000200000000020100054b314720000804000101")

    /** Name shown on the dash. 0021 packet, no K1G sequence slot. */
    fun phoneName(name: String): ByteArray {
        val raw = DashSafe.ascii(name).take(90).toByteArray(StandardCharsets.US_ASCII)
        val out = ByteArrayOutputStream()
        out.write(K1g.hexToBytes("0021000200000000020100054b314720"))
        out.write(0x01); out.write(0x06); out.write(0x0B); out.write(0x00)
        out.write(raw.size + 1)
        out.write(raw)
        out.write(0)
        return K1g.fixLength(out.toByteArray())
    }

    /** 06 06: wall clock (hour, minute, second as binary bytes). */
    fun setTime(calendar: Calendar = Calendar.getInstance()): ByteArray = K1g.build(
        K1g.tlv(0x06, 0x06, calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE), calendar.get(Calendar.SECOND))
    )

    /** RSA-encrypted SSID||AES-256 key block (always 128 bytes). */
    fun authKey(cipher128: ByteArray): ByteArray {
        require(cipher128.size == 128) { "expected 128-byte RSA block" }
        val head = K1g.hexToBytes("0095000200000000020100054B3147200008000080")
        return K1g.fixLength(head + cipher128)
    }

    /**
     * Nine-packet greeting burst captured from the stock app. The rolling sequence
     * byte is replaced by the link before each datagram is sent.
     */
    fun startBurst(phoneName: String, now: Calendar = Calendar.getInstance()): List<ByteArray> = listOf(
        authRequest(),
        phoneName(phoneName),
        setTime(now),
        K1g.hexToBytes("0016000200000000020100054b314720030557000155"),
        K1g.hexToBytes("0016000200000000020100054b3147200405560001aa"),
        K1g.hexToBytes("0016000200000000020100054b3147200506050001aa"),
        K1g.hexToBytes("0016000200000000020100054b3147200605170001aa"),
        K1g.hexToBytes("001d000200000000020100054b314720080a020008aa55000000000000"),
        K1g.hexToBytes(
            "0044000a00000000020100054b3147200906080001ff060300015506040001a2" +
                "060f0001aa0601000101054c000113052d00020000051b0001190521000132054d000132"
        )
    )

    // ---------------------------------------------------------------- navigation lifecycle

    fun navContext(): ByteArray = K1g.hexToBytes("0016000200000000020100054B31472000052E00011E")
    fun emptyLists(): ByteArray =
        K1g.hexToBytes("002A000600000000020100054B31472000052F0001000530000100053100010005320001000533000100")
    fun navStart(): ByteArray = K1g.hexToBytes("0016000200000000020100054B31472000068000010B")
    fun navPlaceholder(): ByteArray = K1g.build(K1g.tlv(0x06, 0x0A, 0x00, 0x00))

    // ---------------------------------------------------------------- projection

    fun projectionFrame(): ByteArray = K1g.hexToBytes("0016000200000000020100054B314720000556000155")
    fun projectionStop(): ByteArray = K1g.hexToBytes("0016000200000000020100054B3147200005560001AA")
    fun projectionOff(): ByteArray = K1g.hexToBytes("0016000200000000020100054B3147200006050001AA")
    fun ackKeyframe(): ByteArray = K1g.hexToBytes("0016000200000000020100054B314720000611000155")
    fun ackFrame(): ByteArray = K1g.hexToBytes("0016000200000000020100054B314720000612000155")
    fun buttonAck(code: Int): ByteArray = K1g.build(K1g.tlv(0x06, 0x80, code and 0xFF))

    /**
     * Zoom state for the dash's own "ZOOM −/+" label: 06 0C = 0x30 shows both icons. Sent at the
     * start of a route and after each zoom or recentre code (0x13/0x14/0x15), as REau does.
     */
    fun zoomIcons(): ByteArray = K1g.build(K1g.tlv(0x06, 0x0C, 0x30))

    // ---------------------------------------------------------------- 1 Hz status heartbeat

    private val HEARTBEAT = K1g.hexToBytes(
        "0049000b00000000020100054b3147200006080001050610000139060300015506040001a2060f0001aa" +
            "0601000101054c000113052d00020000051b0001190521000132054d000132"
    )

    fun heartbeat(
        batteryPct: Int,
        charging: Boolean,
        signal: Boolean,
        gps: Boolean,
        tempC: Int,
        headingDeg: Int
    ): ByteArray {
        val p = HEARTBEAT.copyOf()
        put1(p, 0x06, 0x04, batteryPct.coerceIn(0, 100) + 100)
        put1(p, 0x06, 0x0F, if (charging) 0x55 else 0xAA)
        put1(p, 0x06, 0x01, if (signal) 0x01 else 0x00)
        put1(p, 0x06, 0x03, if (gps) 0x55 else 0xAA)
        put1(p, 0x06, 0x10, tempC.coerceIn(-20, 80) + 40)
        val d = ((headingDeg % 360) + 360) % 360
        val at = K1g.indexOf(p, byteArrayOf(0x05, 0x2D, 0x00, 0x02))
        if (at >= 0 && at + 5 < p.size) {
            p[at + 4] = ((d shr 8) and 0xFF).toByte()
            p[at + 5] = (d and 0xFF).toByte()
        }
        return p
    }

    // ---------------------------------------------------------------- route card

    class NavFields {
        var title: String = "TailGunner"
        var glyph: Int = GLYPH_NONE
        var turnUnit: Int = UNIT_METERS
        var totalDist: Int = 0
        var totalUnit: Int = UNIT_KM_TENTHS
        /** Four ASCII digits HHMM, or null. */
        var etaHHMM: String? = null
    }

    private val CARD = K1g.hexToBytes(
        "007e001100000000020100054b31472025050100145461696c6c65206465204d617320647520477200" +
            "050200013c050300013405050002000a05060001300507000130050800043033303305540001300509" +
            "0002004f0546000110050a000155050c000104050b0006303031303030055500012006050001aa060d0001aa"
    )
    private val CARD_PREFIX: ByteArray
    private val CARD_SUFFIX: ByteArray

    init {
        val magic = K1g.indexOf(CARD, K1g.MAGIC)
        val seq = magic + 4
        val titleLen = ((CARD[seq + 3].toInt() and 0xFF) shl 8) or (CARD[seq + 4].toInt() and 0xFF)
        CARD_PREFIX = CARD.copyOfRange(0, seq)
        CARD_SUFFIX = CARD.copyOfRange(seq + 5 + titleLen, CARD.size)
    }

    /**
     * 0x007E route card. Sent four times before nav-start, then once a second as
     * the dash's destination watchdog. Without the 1 Hz refresh the dash tears
     * down its decoder after roughly 15-20 seconds.
     */
    fun routeCard(f: NavFields, projectionOn: Boolean): ByteArray {
        val title = DashSafe.ascii(f.title).trimEnd(' ', '-', '|', ',', ';', ':').take(60)
            .toByteArray(StandardCharsets.US_ASCII)
        val out = ByteArrayOutputStream()
        out.write(CARD_PREFIX)
        out.write(0); out.write(0x05); out.write(0x01)
        out.write(0); out.write(title.size + 1)
        out.write(title); out.write(0)
        out.write(CARD_SUFFIX)
        val b = out.toByteArray()
        put1End(b, 0x06, 0x05, if (projectionOn) 0x55 else 0xAA)
        put1End(b, 0x05, 0x02, f.glyph)
        put1End(b, 0x05, 0x06, f.turnUnit)
        put1End(b, 0x05, 0x03, GLYPH_NONE)
        put2End(b, 0x05, 0x05, 0)
        put2End(b, 0x05, 0x09, f.totalDist.coerceIn(0, 0xFFFF))
        put1End(b, 0x05, 0x46, f.totalUnit)
        val eta = f.etaHHMM
        if (eta != null && eta.length == 4 && eta.all { it in '0'..'9' }) {
            val m = K1g.indexOf(b, byteArrayOf(0x05, 0x08, 0x00, 0x04), fromEnd = true)
            if (m >= 0) for (i in 0..3) b[m + 4 + i] = eta[i].code.toByte()
        }
        return K1g.fixLength(b)
    }

    // ---------------------------------------------------------------- caller + music

    /** Incoming-call card (05 22): caller label, NUL terminated. Re-sent at ~1 Hz while ringing. */
    fun callNotify(caller: String): ByteArray {
        val raw = DashSafe.ascii(caller).ifEmpty { "Unknown caller" }.take(20)
            .toByteArray(StandardCharsets.US_ASCII)
        val payload = raw.copyOf(raw.size + 1)
        return K1g.build(K1g.tlv(0x05, 0x22, payload))
    }

    /** Call over: empty caller card. */
    fun callClear(): ByteArray = K1g.build(K1g.tlv(0x05, 0x22, 0x00))

    class Media(val title: String, val album: String, val artist: String, val playing: Boolean) {
        fun key(): String = "$title\u0000$album\u0000$artist\u0000$playing"
    }

    fun musicActive(on: Boolean): ByteArray = K1g.build(K1g.tlv(0x05, 0x17, if (on) 0x55 else 0xAA))
    fun musicPlaying(playing: Boolean): ByteArray = K1g.build(K1g.tlv(0x05, 0x19, if (playing) 0x55 else 0xAA))

    /** Now playing (05 0D): title \0 album \0 artist, each field at most 19 ASCII chars. */
    fun nowPlaying(m: Media): ByteArray {
        val out = ByteArrayOutputStream()
        val t = mediaField(m.title)
        val a = mediaField(m.album)
        val r = mediaField(m.artist)
        out.write(t); out.write(0); out.write(a); out.write(0); out.write(r)
        return K1g.build(K1g.tlv(0x05, 0x0D, out.toByteArray()))
    }

    // ---------------------------------------------------------------- helpers

    private fun mediaField(s: String): ByteArray =
        DashSafe.ascii(s).take(19).trimEnd().toByteArray(StandardCharsets.US_ASCII)

    private fun put1(p: ByteArray, t: Int, s: Int, v: Int) {
        val at = K1g.indexOf(p, byteArrayOf(t.toByte(), s.toByte(), 0, 1))
        if (at >= 0 && at + 4 < p.size) p[at + 4] = (v and 0xFF).toByte()
    }

    private fun put1End(p: ByteArray, t: Int, s: Int, v: Int) {
        val at = K1g.indexOf(p, byteArrayOf(t.toByte(), s.toByte(), 0, 1), fromEnd = true)
        if (at >= 0 && at + 4 < p.size) p[at + 4] = (v and 0xFF).toByte()
    }

    private fun put2End(p: ByteArray, t: Int, s: Int, v: Int) {
        val at = K1g.indexOf(p, byteArrayOf(t.toByte(), s.toByte(), 0, 2), fromEnd = true)
        if (at >= 0 && at + 5 < p.size) {
            p[at + 4] = ((v shr 8) and 0xFF).toByte()
            p[at + 5] = (v and 0xFF).toByte()
        }
    }
}

/** ASCII folding for the dash's single-byte font. */
object DashSafe {
    private val SPACES = Regex("\\s+")
    private val replacements = mapOf(
        '\u2192' to "->", '\u2190' to "<-", '\u2013' to "-", '\u2014' to "-", '\u00B7' to "|",
        '\u2022' to "|", '\u2018' to "'", '\u2019' to "'", '\u201C' to "\"", '\u201D' to "\"",
        '\u2026' to "...", '\u00A0' to " ", '\u202F' to " ", '\u2007' to " "
    )

    fun ascii(input: String?): String {
        if (input.isNullOrEmpty()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val rep = replacements[ch]
            if (rep != null) { sb.append(rep); continue }
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> sb.append(' ')
                ch.code in 0x20..0x7E -> sb.append(ch)
                else -> {
                    val nfd = java.text.Normalizer.normalize(ch.toString(), java.text.Normalizer.Form.NFD)
                    for (c in nfd) if (c.code in 0x20..0x7E) sb.append(c)
                }
            }
        }
        return sb.toString().replace(SPACES, " ").trim()
    }
}
