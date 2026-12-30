package com.tailgunner450.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.util.Calendar
import java.util.TimeZone

class DashMessagesTest {

    private fun tlvs(packet: ByteArray): List<K1g.Tlv> = K1g.parse(packet)

    private fun find(packet: ByteArray, type: Int, sub: Int): K1g.Tlv? =
        tlvs(packet).firstOrNull { it.type == type && it.sub == sub }

    private fun assertEnvelope(packet: ByteArray) {
        val declared = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
        assertEquals("length prefix must match packet size", packet.size, declared)
        assertEquals("K1G ", String(packet, 12, 4, StandardCharsets.US_ASCII))
    }

    @Test
    fun authRequestMatchesCapturedBytes() {
        val expected = K1g.hexToBytes("0016000200000000020100054b314720000804000101")
        assertArrayEquals(expected, DashMessages.authRequest())
    }

    @Test
    fun authKeyCarries128ByteRsaBlock() {
        val block = ByteArray(128) { (it * 7 + 3).toByte() }
        val packet = DashMessages.authKey(block)
        assertEquals(0x95, packet.size)
        assertEquals(0x95, packet[1].toInt() and 0xFF)
        assertEnvelope(packet)
        val tlv = tlvs(packet).single()
        assertEquals(0x08, tlv.type)
        assertEquals(0x00, tlv.sub)
        assertArrayEquals(block, tlv.value)
    }

    @Test(expected = IllegalArgumentException::class)
    fun authKeyRejectsWrongBlockSize() {
        DashMessages.authKey(ByteArray(127))
    }

    @Test
    fun phoneNameIsAsciiFoldedAndNulTerminated() {
        val packet = DashMessages.phoneName("Guerrilla Café → Dash")
        assertEnvelope(packet)
        // 0x0021 packet captured from the stock app: a 0x01 pad byte at offset 16, then 06 0B len name NUL.
        assertEquals(0x01, packet[16].toInt() and 0xFF)
        assertEquals(0x06, packet[17].toInt() and 0xFF)
        assertEquals(0x0B, packet[18].toInt() and 0xFF)
        val len = ((packet[19].toInt() and 0xFF) shl 8) or (packet[20].toInt() and 0xFF)
        val value = packet.copyOfRange(21, 21 + len)
        assertEquals(0, value.last().toInt())
        assertEquals("Guerrilla Cafe -> Dash", String(value, 0, value.size - 1, StandardCharsets.US_ASCII))
    }

    @Test
    fun startBurstHasNinePacketsWithExpectedTlvs() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.MARCH, 14, 15, 9, 26)
        }
        val burst = DashMessages.startBurst("Test Phone", cal)
        assertEquals(9, burst.size)
        burst.forEach { assertEnvelope(it) }

        assertEquals(0x08 to 0x04, tlvs(burst[0]).single().let { it.type to it.sub })
        val name = tlvs(burst[1]).single()
        assertEquals(0x06 to 0x0B, name.type to name.sub)
        assertEquals("Test Phone", String(name.value, 0, name.value.size - 1, StandardCharsets.US_ASCII))
        val time = tlvs(burst[2]).single()
        assertEquals(0x06 to 0x06, time.type to time.sub)
        assertArrayEquals(byteArrayOf(15, 9, 26), time.value)
        // Projection stop / music off / nav off inside the greeting burst.
        assertEquals(0xAA, find(burst[4], 0x05, 0x56)!!.u8())
        assertEquals(0xAA, find(burst[5], 0x06, 0x05)!!.u8())
        assertEquals(0xAA, find(burst[6], 0x05, 0x17)!!.u8())
    }

    @Test
    fun navLifecyclePacketsAreWellFormed() {
        assertEquals(0x1E, find(DashMessages.navContext(), 0x05, 0x2E)!!.u8())
        val lists = tlvs(DashMessages.emptyLists())
        assertEquals(listOf(0x2F, 0x30, 0x31, 0x32, 0x33), lists.map { it.sub })
        assertTrue(lists.all { it.type == 0x05 && it.value.size == 1 && it.u8() == 0 })
        assertEquals(0x0B, find(DashMessages.navStart(), 0x06, 0x80)!!.u8())
        val placeholder = tlvs(DashMessages.navPlaceholder())
        assertEquals(1, placeholder.size)
        assertTrue(placeholder.all { it.type == 0x06 && it.sub == 0x0A })
        assertEquals(2, placeholder[0].value.size)
        assertTrue(placeholder[0].value.all { it.toInt() == 0 })
    }

    @Test
    fun projectionPacketsUseDocumentedBytes() {
        assertEquals(0x55, find(DashMessages.projectionFrame(), 0x05, 0x56)!!.u8())
        assertEquals(0xAA, find(DashMessages.projectionStop(), 0x05, 0x56)!!.u8())
        assertEquals(0xAA, find(DashMessages.projectionOff(), 0x06, 0x05)!!.u8())
        assertEquals(0x55, find(DashMessages.ackKeyframe(), 0x06, 0x11)!!.u8())
        assertEquals(0x55, find(DashMessages.ackFrame(), 0x06, 0x12)!!.u8())
        assertEquals(0x18, find(DashMessages.buttonAck(0x18), 0x06, 0x80)!!.u8())
    }

    @Test
    fun zoomIconsIsTheSixZeroCThirtyPacket() {
        val p = DashMessages.zoomIcons()
        assertEnvelope(p)
        val tlv = tlvs(p).single()
        assertEquals(0x06, tlv.type)
        assertEquals(0x0C, tlv.sub)
        assertArrayEquals(byteArrayOf(0x30), tlv.value)
        // Same bytes as the captured 16-byte packet form: 06 0C len 1 value 30 after the 17-byte header.
        assertTrue(K1g.hex(p).endsWith("06 0C 00 01 30"))
        assertEquals(22, p.size)
    }

    @Test
    fun routeCardPatchesTitleGlyphUnitsAndEta() {
        val f = DashMessages.NavFields().apply {
            title = "MG Road"
            glyph = 0x15
            turnUnit = DashMessages.UNIT_METERS
            totalDist = 0x1234
            totalUnit = DashMessages.UNIT_KM_TENTHS
            etaHHMM = "1852"
        }
        val card = DashMessages.routeCard(f, projectionOn = true)
        assertEnvelope(card)
        assertEquals(0x0011, ((card[2].toInt() and 0xFF) shl 8) or (card[3].toInt() and 0xFF))
        val title = find(card, 0x05, 0x01)!!
        assertEquals("MG Road", String(title.value, 0, title.value.size - 1, StandardCharsets.US_ASCII))
        assertEquals(0, title.value.last().toInt())
        assertEquals(0x15, find(card, 0x05, 0x02)!!.u8())
        assertEquals(0xFF, find(card, 0x05, 0x03)!!.u8())
        assertEquals(0x30, find(card, 0x05, 0x06)!!.u8())
        assertArrayEquals(byteArrayOf(0x12, 0x34), find(card, 0x05, 0x09)!!.value)
        assertEquals(0x10, find(card, 0x05, 0x46)!!.u8())
        assertEquals(0x55, find(card, 0x06, 0x05)!!.u8())
        assertEquals("1852", String(find(card, 0x05, 0x08)!!.value, StandardCharsets.US_ASCII))

        val idle = DashMessages.routeCard(f, projectionOn = false)
        assertEquals(0xAA, find(idle, 0x06, 0x05)!!.u8())
    }

    @Test
    fun routeCardFoldsNonAsciiTitlesAndKeepsLengthValid() {
        val f = DashMessages.NavFields().apply {
            title = "Champs-Élysées → Café — 日本"
            etaHHMM = "07:05"
        }
        val card = DashMessages.routeCard(f, projectionOn = true)
        assertEnvelope(card)
        val title = String(find(card, 0x05, 0x01)!!.value, StandardCharsets.US_ASCII)
        assertEquals("Champs-Elysees -> Cafe", title.trimEnd('\u0000'))
        // 7:05 was not four digits, so the captured default stays untouched.
        assertEquals("0303", String(find(card, 0x05, 0x08)!!.value, StandardCharsets.US_ASCII))
    }

    @Test
    fun routeCardIgnoresInvalidEta() {
        val f = DashMessages.NavFields().apply { etaHHMM = "25:99" }
        val card = DashMessages.routeCard(f, projectionOn = true)
        assertEquals("0303", String(find(card, 0x05, 0x08)!!.value, StandardCharsets.US_ASCII))
    }

    @Test
    fun heartbeatPatchesBatteryChargingGpsTemperatureAndHeading() {
        val p = DashMessages.heartbeat(batteryPct = 87, charging = true, signal = true, gps = false, tempC = 41, headingDeg = 271)
        assertEquals(0x49, p.size)
        assertEquals(87 + 100, find(p, 0x06, 0x04)!!.u8())
        assertEquals(41 + 40, find(p, 0x06, 0x10)!!.u8())
        assertEquals(0x55, find(p, 0x06, 0x0F)!!.u8())
        assertEquals(0xAA, find(p, 0x06, 0x03)!!.u8())
        assertEquals(0x01, find(p, 0x06, 0x01)!!.u8())
        assertArrayEquals(byteArrayOf(0x01, 0x0F), find(p, 0x05, 0x2D)!!.value)
        // Clamping: 150% -> 100 (+100), negative heading wraps, cold temperature clamps.
        val edge = DashMessages.heartbeat(150, charging = false, signal = false, gps = true, tempC = -50, headingDeg = -90)
        assertEquals(200, find(edge, 0x06, 0x04)!!.u8())
        assertEquals(0xAA, find(edge, 0x06, 0x0F)!!.u8())
        assertEquals(20, find(edge, 0x06, 0x10)!!.u8())
        assertArrayEquals(byteArrayOf(0x01, 0x0E), find(edge, 0x05, 0x2D)!!.value) // 270
    }

    @Test
    fun callerCardIsTruncatedAndNulTerminated() {
        val tlv = tlvs(DashMessages.callNotify("Dr. A. P. J. Abdul Kalam Jr.")).single()
        assertEquals(0x05 to 0x22, tlv.type to tlv.sub)
        assertEquals(21, tlv.value.size)
        assertEquals(0, tlv.value.last().toInt())
        assertEquals("Dr. A. P. J. Abdul K", String(tlv.value, 0, 20, StandardCharsets.US_ASCII))

        val blank = tlvs(DashMessages.callNotify("   ")).single()
        assertEquals("Unknown caller", String(blank.value, 0, blank.value.size - 1, StandardCharsets.US_ASCII))

        val clear = tlvs(DashMessages.callClear()).single()
        assertEquals(0x05 to 0x22, clear.type to clear.sub)
        assertArrayEquals(byteArrayOf(0), clear.value)
    }

    @Test
    fun musicMessagesFollowDashLayout() {
        assertEquals(0x55, tlvs(DashMessages.musicActive(true)).single().u8())
        assertEquals(0xAA, tlvs(DashMessages.musicActive(false)).single().u8())
        assertEquals(0x55, tlvs(DashMessages.musicPlaying(true)).single().u8())
        assertEquals(0xAA, tlvs(DashMessages.musicPlaying(false)).single().u8())

        val m = DashMessages.Media(
            title = "Midnight City With A Very Long Title",
            album = "Hurry Up, We're Dreaming",
            artist = "M83",
            playing = true
        )
        val tlv = tlvs(DashMessages.nowPlaying(m)).single()
        assertEquals(0x05 to 0x0D, tlv.type to tlv.sub)
        val fields = String(tlv.value, StandardCharsets.US_ASCII).split('\u0000')
        assertEquals("Midnight City With", fields[0])
        assertEquals("Hurry Up, We're Dre", fields[1])
        assertEquals("M83", fields[2])
        assertEquals(18, fields[0].length)
        assertEquals(19, fields[1].length)
        assertTrue(m.key().endsWith("\u0000true"))
        assertTrue(m.key().contains("M83"))
    }

    @Test
    fun dashSafeAsciiFoldsTypography() {
        assertEquals("Rs 1,200 - 3 km ... 'quoted'", DashSafe.ascii("Rs 1,200 – 3 km … 'quoted'"))
        assertEquals("Cafe", DashSafe.ascii("Café"))
        assertEquals("", DashSafe.ascii(""))
        assertEquals("a b", DashSafe.ascii("  a \n b  "))
    }
}
