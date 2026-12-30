package com.tailgunner450.app

import java.io.ByteArrayOutputStream

/**
 * K1G framing used by the Royal Enfield Tripper Dash.
 *
 * Outbound envelope (big-endian):
 *   [0..1] total length including these bytes
 *   [2..3] segment count = 1 + number of TLVs
 *   [4..7] zero
 *   [8..11] 02 01 00 05
 *   [12..15] "K1G "
 *   [16] rolling sequence byte
 *   [17..] TLV: type(1) sub(1) length(2) value
 *
 * Inbound packets normally start their TLVs at byte 8 without the magic header.
 * Parsing is deliberately tolerant: it walks the payload and never trusts a
 * suspicious segment count.
 */
object K1g {
    internal val MAGIC = byteArrayOf(0x4B, 0x31, 0x47, 0x20)
    private val HEADER = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x02, 0x01, 0x00, 0x05)

    class Tlv(val type: Int, val sub: Int, val value: ByteArray) {
        fun u8(): Int = if (value.isNotEmpty()) value[0].toInt() and 0xFF else -1
    }

    fun tlv(type: Int, sub: Int, vararg bytes: Int): Tlv =
        Tlv(type and 0xFF, sub and 0xFF, ByteArray(bytes.size) { bytes[it].toByte() })

    fun tlv(type: Int, sub: Int, value: ByteArray): Tlv = Tlv(type and 0xFF, sub and 0xFF, value)

    fun u16(type: Int, sub: Int, value: Int): Tlv =
        tlv(type, sub, (value shr 8) and 0xFF, value and 0xFF)

    fun build(vararg tlvs: Tlv): ByteArray {
        val out = ByteArrayOutputStream()
        val segments = 1 + tlvs.size
        out.write(0); out.write(0)
        out.write((segments shr 8) and 0xFF); out.write(segments and 0xFF)
        out.write(HEADER)
        out.write(MAGIC)
        out.write(0)
        for (t in tlvs) {
            out.write(t.type); out.write(t.sub)
            out.write((t.value.size shr 8) and 0xFF); out.write(t.value.size and 0xFF)
            out.write(t.value)
        }
        return fixLength(out.toByteArray())
    }

    fun fixLength(packet: ByteArray): ByteArray {
        packet[0] = ((packet.size shr 8) and 0xFF).toByte()
        packet[1] = (packet.size and 0xFF).toByte()
        return packet
    }

    /** Return a copy with the rolling sequence byte (right after "K1G ") set. */
    fun withSeq(packet: ByteArray, seq: Int): ByteArray {
        val out = packet.copyOf()
        val at = indexOf(out, MAGIC)
        if (at >= 0 && at + 4 < out.size) out[at + 4] = (seq and 0xFF).toByte()
        return fixLength(out)
    }

    /** Parse a dash -> phone packet into TLVs. */
    fun parse(data: ByteArray, length: Int = data.size): List<Tlv> {
        if (length < 8) return emptyList()
        val outer = ((data[0].toInt() and 0xFF) shl 8) or (data[1].toInt() and 0xFF)
        val limit = if (outer in 8..length) outer else length
        val segs = ((data[2].toInt() and 0xFF) shl 8) or (data[3].toInt() and 0xFF)
        var off = 8
        // Some firmware/captures include the outbound header marker + magic in replies.
        if (limit >= 17 && data[8] == 0x02.toByte() && data[9] == 0x01.toByte() &&
            data[10] == 0x00.toByte() && data[11] == 0x05.toByte() &&
            data[12] == 0x4B.toByte() && data[13] == 0x31.toByte() &&
            data[14] == 0x47.toByte() && data[15] == 0x20.toByte()
        ) {
            off = 17
        }
        val out = ArrayList<Tlv>(segs.coerceAtMost(16))
        // A dash packet normally carries a handful of TLVs; the field is not reliable.
        while (off + 4 <= limit && out.size < 64) {
            val type = data[off].toInt() and 0xFF
            val sub = data[off + 1].toInt() and 0xFF
            val len = ((data[off + 2].toInt() and 0xFF) shl 8) or (data[off + 3].toInt() and 0xFF)
            off += 4
            val end = minOf(off + len, limit)
            out.add(Tlv(type, sub, data.copyOfRange(off, end)))
            off = end
        }
        return out
    }

    fun hexToBytes(hex: String): ByteArray {
        val clean = hex.filter { !it.isWhitespace() }
        require(clean.length % 2 == 0) { "odd hex length" }
        return ByteArray(clean.length / 2) { i ->
            clean.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    private val HEX = "0123456789ABCDEF".toCharArray()

    fun hex(bytes: ByteArray, max: Int = bytes.size): String {
        val count = minOf(bytes.size, max)
        val sb = StringBuilder(count * 3)
        for (i in 0 until count) {
            if (i > 0) sb.append(' ')
            val v = bytes[i].toInt() and 0xFF
            sb.append(HEX[v shr 4]).append(HEX[v and 0x0F])
        }
        if (bytes.size > max) sb.append(" ...")
        return sb.toString()
    }

    fun indexOf(haystack: ByteArray, needle: ByteArray, fromEnd: Boolean = false): Int {
        val last = haystack.size - needle.size
        if (last < 0) return -1
        for (n in 0..last) {
            val start = if (fromEnd) last - n else n
            var ok = true
            for (j in needle.indices) {
                if (haystack[start + j] != needle[j]) { ok = false; break }
            }
            if (ok) return start
        }
        return -1
    }
}
