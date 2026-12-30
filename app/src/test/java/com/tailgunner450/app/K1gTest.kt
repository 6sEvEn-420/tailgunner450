package com.tailgunner450.app

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class K1gTest {

    @Test
    fun buildWritesLengthSegmentsHeaderAndTlvs() {
        val packet = K1g.build(
            K1g.tlv(0x05, 0x22, 0x41, 0x00),
            K1g.u16(0x05, 0x09, 0x1234)
        )
        // 17-byte fixed header + (4+2) + (4+2)
        assertEquals(29, packet.size)
        assertEquals(0, packet[0].toInt() and 0xFF)
        assertEquals(29, packet[1].toInt() and 0xFF)
        // segment count = 1 fixed + 2 TLVs
        assertEquals(0, packet[2].toInt() and 0xFF)
        assertEquals(3, packet[3].toInt() and 0xFF)
        assertArrayEquals(byteArrayOf(2, 1, 0, 5), packet.copyOfRange(8, 12))
        assertEquals("K1G ", String(packet, 12, 4, Charsets.US_ASCII))
        assertEquals(0, packet[16].toInt())
        // first TLV
        assertEquals(0x05, packet[17].toInt() and 0xFF)
        assertEquals(0x22, packet[18].toInt() and 0xFF)
        assertEquals(2, packet[20].toInt() and 0xFF)
        assertEquals(0x41, packet[21].toInt() and 0xFF)
        // second TLV (big-endian u16)
        assertEquals(0x05, packet[23].toInt() and 0xFF)
        assertEquals(0x09, packet[24].toInt() and 0xFF)
        assertEquals(0x12, packet[27].toInt() and 0xFF)
        assertEquals(0x34, packet[28].toInt() and 0xFF)
    }

    @Test
    fun withSeqSetsRollingByteAndFixesLength() {
        val base = K1g.build(K1g.tlv(0x06, 0x05, 0x55))
        val a = K1g.withSeq(base, 7)
        val b = K1g.withSeq(base, 0x1FE)
        assertEquals(7, a[16].toInt())
        assertEquals(0xFE, b[16].toInt() and 0xFF)
        assertEquals(a.size, ((a[0].toInt() and 0xFF) shl 8) or (a[1].toInt() and 0xFF))
        // base packet was not mutated
        assertEquals(0, base[16].toInt())
    }

    @Test
    fun parseReadsOwnOutboundPackets() {
        val packet = K1g.withSeq(
            K1g.build(K1g.tlv(0x05, 0x56, 0x55), K1g.tlv(0x06, 0x80, 0x18)),
            42
        )
        val tlvs = K1g.parse(packet)
        assertEquals(2, tlvs.size)
        assertEquals(0x05, tlvs[0].type)
        assertEquals(0x56, tlvs[0].sub)
        assertEquals(0x55, tlvs[0].u8())
        assertEquals(0x06, tlvs[1].type)
        assertEquals(0x80, tlvs[1].sub)
        assertEquals(0x18, tlvs[1].u8())
    }

    @Test
    fun parseReadsDashRepliesAtOffsetEight() {
        // Dash -> phone: length, segment count, four ignored bytes, TLVs at offset 8.
        val modulus = ByteArray(128) { (it + 1).toByte() }
        val tlv = ByteArray(4 + modulus.size)
        tlv[0] = 0x07; tlv[1] = 0x00
        tlv[2] = ((modulus.size shr 8) and 0xFF).toByte()
        tlv[3] = (modulus.size and 0xFF).toByte()
        System.arraycopy(modulus, 0, tlv, 4, modulus.size)
        val out = ByteArrayOutputStream()
        out.write(0); out.write(0); out.write(0); out.write(2)
        out.write(byteArrayOf(0x11, 0x22, 0x33, 0x44))
        out.write(tlv)
        val packet = out.toByteArray()
        packet[0] = ((packet.size shr 8) and 0xFF).toByte()
        packet[1] = (packet.size and 0xFF).toByte()

        val tlvs = K1g.parse(packet)
        assertEquals(1, tlvs.size)
        assertEquals(0x07, tlvs[0].type)
        assertEquals(0x00, tlvs[0].sub)
        assertArrayEquals(modulus, tlvs[0].value)
    }

    @Test
    fun parseReadsRepliesThatRepeatTheOutboundHeader() {
        val built = K1g.withSeq(K1g.build(K1g.tlv(0x07, 0x01, 0x01)), 3)
        val tlvs = K1g.parse(built)
        assertEquals(1, tlvs.size)
        assertEquals(0x07, tlvs[0].type)
        assertEquals(0x01, tlvs[0].sub)
        assertEquals(0x01, tlvs[0].u8())
    }

    @Test
    fun parseClampsTruncatedPacketsInsteadOfThrowing() {
        // A TLV claiming 500 bytes but only 3 present is clamped to the packet length.
        val packet = byteArrayOf(0, 20, 0, 2, 0, 0, 0, 0, 0x05, 0x01, 0x01, 0xF4.toByte(), 0x41, 0x42, 0x43)
        val tlvs = K1g.parse(packet)
        assertEquals(1, tlvs.size)
        assertArrayEquals(byteArrayOf(0x41, 0x42, 0x43), tlvs[0].value)
    }

    @Test
    fun parseIgnoresRuntPackets() {
        assertTrue(K1g.parse(ByteArray(0)).isEmpty())
        assertTrue(K1g.parse(byteArrayOf(1, 2, 3, 4, 5, 6, 7)).isEmpty())
    }

    @Test
    fun hexHelpersRoundTrip() {
        val bytes = K1g.hexToBytes("00 16 0A ff")
        assertArrayEquals(byteArrayOf(0, 0x16, 0x0A, 0xFF.toByte()), bytes)
        assertEquals("00 16 0A FF", K1g.hex(bytes))
        assertTrue(K1g.hex(ByteArray(5) { 0x2A }, 2).endsWith("..."))
        assertFalse(K1g.hex(ByteArray(5) { 0x2A }, 5).contains("..."))
    }

    @Test
    fun indexOfFindsFirstAndLastOccurrence() {
        val hay = byteArrayOf(1, 2, 3, 1, 2, 3, 1, 2)
        val needle = byteArrayOf(1, 2, 3)
        assertEquals(0, K1g.indexOf(hay, needle))
        assertEquals(3, K1g.indexOf(hay, needle, fromEnd = true))
        assertEquals(-1, K1g.indexOf(hay, byteArrayOf(9)))
    }
}
