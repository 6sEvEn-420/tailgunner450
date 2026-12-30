package com.tailgunner450.app

import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

data class SimStats(
    val handshake: Boolean = false,
    val projectionOn: Boolean = false,
    val rtpPackets: Long = 0,
    val videoFrames: Long = 0,
    val videoKeyframes: Long = 0,
    val spsOk: Boolean = false,
    val spsHex: String = "",
    /** The theme this fake dash reported in `03 05`: true = Dark (AA), false = Auto (55), null = not yet. */
    val themeDark: Boolean? = null,
    val lastError: String = ""
)

/**
 * A fake Tripper Dash on the loopback interface. It speaks just enough K1G to take the app through a
 * full session (RSA key exchange, navigation entry, projection keep-alive, RTP ingest, decode notices
 * and joystick injection) so the real link, renderer and encoder can be exercised without a bike.
 * It never touches the Wi-Fi radio or the 2000/2002/5000 ports.
 */
object FakeDash {
    private const val TAG = "FakeDash"
    private const val REPLY_HOST = "127.0.0.1"

    private val _stats = MutableStateFlow(SimStats())
    val stats: StateFlow<SimStats> = _stats

    @Volatile private var running = false
    @Volatile private var ctrl: DatagramSocket? = null
    @Volatile private var video: DatagramSocket? = null
    @Volatile private var rxAddr: InetSocketAddress? = null
    private var modulus: ByteArray = ByteArray(0)
    private var exponent: ByteArray = byteArrayOf(0x01, 0x00, 0x01)

    private val rtpPackets = AtomicLong()
    private val videoFrames = AtomicLong()
    private val videoKeyframes = AtomicLong()

    @Volatile private var handshake = false
    @Volatile private var projectionOn = false
    @Volatile private var spsOk = false
    @Volatile private var spsHex = ""
    @Volatile private var lastError = ""
    @Volatile private var themeDark: Boolean? = null
    @Volatile private var startLatch: CountDownLatch? = null

    fun start(rxPort: Int = SimulatorPorts.RX) {
        if (running) return
        running = true
        resetCounters()
        val latch = CountDownLatch(1)
        startLatch = latch
        rxAddr = InetSocketAddress(REPLY_HOST, rxPort)
        Thread({
            try {
                val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(1024) }.generateKeyPair()
                val pub = kp.public as RSAPublicKey
                modulus = stripLeadingZeros(pub.modulus.toByteArray())
                exponent = stripLeadingZeros(pub.publicExponent.toByteArray())
                val c = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(REPLY_HOST, SimulatorPorts.CTRL))
                    soTimeout = 500
                }
                ctrl = c
                val v = DatagramSocket(null).apply {
                    reuseAddress = true
                    bind(InetSocketAddress(REPLY_HOST, SimulatorPorts.RTP))
                    soTimeout = 500
                }
                video = v
                publish()
                latch.countDown()
                Thread({ controlLoop(c) }, "fake-dash-ctrl").apply { isDaemon = true; start() }
                Thread({ videoLoop(v) }, "fake-dash-rtp").apply { isDaemon = true; start() }
            } catch (e: Exception) {
                lastError = e.message ?: e.javaClass.simpleName
                Log.e(TAG, "start failed", e)
                runCatching { ctrl?.close() }
                runCatching { video?.close() }
                ctrl = null
                video = null
                running = false
                latch.countDown()
                publish()
            }
        }, "fake-dash-start").apply { isDaemon = true; start() }
        // The link's first greeting burst must not race the fake dash's socket setup.
        runCatching { latch.await(2000, TimeUnit.MILLISECONDS) }
    }

    fun stop() {
        running = false
        runCatching { startLatch?.countDown() }
        startLatch = null
        runCatching { ctrl?.close() }
        runCatching { video?.close() }
        ctrl = null
        video = null
        publish(force = true)
    }

    /**
     * Inject a joystick button as the real dash would: map screen RIGHT 13, LEFT 14, DOWN 15,
     * CLICK 18; native media screen CENTRE 05 (inert), UP 06 (play/pause in media mode, back to
     * media from volume), DOWN 07, NEXT 09, PREV 0A; BACK 12.
     */
    fun sendButton(code: Int) {
        val target = rxAddr
        val sock = ctrl
        if (target == null || sock == null || sock.isClosed) {
            Log.w(TAG, "sendButton 0x%02X dropped: fake dash not running".format(code))
            return
        }
        val pkt = dashPacket(rawTlv(0x09, 0x00, byteArrayOf(code.toByte())))
        // send() is a network call: on the UI thread Android throws NetworkOnMainThreadException.
        Thread({
            runCatching { sock.send(DatagramPacket(pkt, pkt.size, target)) }
                .onFailure { Log.w(TAG, "sendButton 0x%02X: ${it.javaClass.simpleName}: ${it.message}".format(code)) }
        }, "fake-dash-btn").apply { isDaemon = true; start() }
    }

    /**
     * Pretend the rider changed the Dash's theme setting: the dashboard reports it as `03 05`
     * (`55` = Auto, `AA` = always Dark). Re-sent on every new handshake, like the real dash does.
     */
    fun sendTheme(dark: Boolean) {
        themeDark = dark
        val sock = ctrl
        val target = rxAddr
        if (sock == null || target == null || sock.isClosed) {
            publish()
            return
        }
        val pkt = dashPacket(rawTlv(0x03, 0x05, byteArrayOf(if (dark) 0xAA.toByte() else 0x55)))
        Thread({
            runCatching { sock.send(DatagramPacket(pkt, pkt.size, target)) }
                .onFailure { Log.w(TAG, "sendTheme: ${it.javaClass.simpleName}: ${it.message}") }
        }, "fake-dash-theme").apply { isDaemon = true; start() }
        publish()
    }

    private fun resetCounters() {
        rtpPackets.set(0); videoFrames.set(0); videoKeyframes.set(0)
        handshake = false; projectionOn = false; spsOk = false; spsHex = ""; lastError = ""; themeDark = null
    }

    private fun controlLoop(sock: DatagramSocket) {
        val buf = ByteArray(65535)
        while (running && !sock.isClosed) {
            try {
                val p = DatagramPacket(buf, buf.size)
                sock.receive(p)
                handleControl(p.data, p.length)
            } catch (e: SocketTimeoutException) {
                // keep polling `running`
            } catch (e: Exception) {
                if (running && !sock.isClosed) Log.w(TAG, "ctrl: ${e.message}")
                return
            }
        }
    }

    private fun handleControl(data: ByteArray, length: Int) {
        for (t in K1g.parse(data, length)) {
            when {
                t.type == 0x08 && t.sub == 0x04 -> {
                    reply(rawTlv(0x07, 0x00, modulus))
                    reply(rawTlv(0x07, 0x03, exponent))
                }
                t.type == 0x08 && t.sub == 0x00 -> {
                    if (t.value.size == 128) {
                        handshake = true
                        reply(rawTlv(0x07, 0x01, byteArrayOf(0x01)))
                        // The real dash reports its settings right after the handshake; 03 05 is its
                        // theme (55 = Auto, AA = always Dark). Default to Auto like a fresh dash.
                        if (themeDark == null) themeDark = false
                        reply(rawTlv(0x03, 0x05, byteArrayOf(if (themeDark == true) 0xAA.toByte() else 0x55)))
                    }
                }
                t.type == 0x05 && t.sub == 0x56 -> projectionOn = t.u8() == 0x55
                t.type == 0x06 && t.sub == 0x05 -> projectionOn = t.u8() == 0x55
            }
        }
        publish()
    }

    private fun videoLoop(sock: DatagramSocket) {
        val buf = ByteArray(2048)
        var auIsIdr = false
        while (running && !sock.isClosed) {
            try {
                val p = DatagramPacket(buf, buf.size)
                sock.receive(p)
                val len = p.length
                if (len < 13) continue
                rtpPackets.incrementAndGet()
                val b1 = buf[1].toInt() and 0xFF
                val marker = (b1 and 0x80) != 0
                val pt = b1 and 0x7F
                if (pt != 96) continue
                val b0 = buf[0].toInt() and 0xFF
                var off = 12
                if ((b0 and 0x0F) != 0) continue // no CSRC expected
                if ((b0 and 0x10) != 0) off += 4
                if (off >= len) continue
                val nalType = buf[off].toInt() and 0x1F
                when (nalType) {
                    7 -> {
                        val n = minOf(len - off, 16)
                        val header = buf.copyOfRange(off, off + n)
                        if (header.size >= 4) {
                            spsHex = K1g.hex(header.copyOfRange(0, 4))
                            spsOk = header[1] == 0x42.toByte() && header[2] == 0x00.toByte() && header[3] == 0x29.toByte()
                        }
                    }
                    5 -> auIsIdr = true
                    28 -> {
                        if (off + 1 < len) {
                            val fu = buf[off + 1].toInt() and 0xFF
                            val fused = fu and 0x1F
                            if ((fu and 0x80) != 0 && fused == 5) auIsIdr = true
                        }
                    }
                }
                if (marker) {
                    videoFrames.incrementAndGet()
                    if (auIsIdr) {
                        videoKeyframes.incrementAndGet()
                        // Dash says "keyframe decoded" (09 06 55); the phone must ACK with 06 11 55.
                        reply(rawTlv(0x09, 0x06, byteArrayOf(0x55)))
                    } else {
                        reply(rawTlv(0x09, 0x04, byteArrayOf(0x55)))
                    }
                    auIsIdr = false
                    publish()
                }
            } catch (e: SocketTimeoutException) {
                // keep polling
            } catch (e: Exception) {
                if (running && !sock.isClosed) Log.w(TAG, "rtp: ${e.message}")
                return
            }
        }
    }

    private var lastPublish = 0L

    private fun publish(force: Boolean = false) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastPublish < 120) return
        lastPublish = now
        _stats.value = SimStats(
            handshake = handshake,
            projectionOn = projectionOn,
            rtpPackets = rtpPackets.get(),
            videoFrames = videoFrames.get(),
            videoKeyframes = videoKeyframes.get(),
            spsOk = spsOk,
            spsHex = spsHex,
            themeDark = themeDark,
            lastError = lastError
        )
    }

    private fun reply(tlv: ByteArray) {
        val sock = ctrl ?: return
        val target = rxAddr ?: return
        val packet = dashPacket(tlv)
        runCatching { sock.send(DatagramPacket(packet, packet.size, target)) }
    }

    private fun rawTlv(type: Int, sub: Int, value: ByteArray): ByteArray {
        val out = ByteArray(4 + value.size)
        out[0] = type.toByte()
        out[1] = sub.toByte()
        out[2] = ((value.size shr 8) and 0xFF).toByte()
        out[3] = (value.size and 0xFF).toByte()
        System.arraycopy(value, 0, out, 4, value.size)
        return out
    }

    /**
     * Dash -> phone envelope: length, segment count (1 fixed + TLVs), four ignored bytes,
     * then the TLV list at offset 8. The real dash never includes the phone's K1G header here.
     */
    private fun dashPacket(tlv: ByteArray): ByteArray {
        val out = ByteArray(8 + tlv.size)
        out[0] = (((8 + tlv.size) shr 8) and 0xFF).toByte()
        out[1] = ((8 + tlv.size) and 0xFF).toByte()
        out[2] = (2 shr 8).toByte()
        out[3] = 2.toByte()
        System.arraycopy(tlv, 0, out, 8, tlv.size)
        return out
    }

    private fun stripLeadingZeros(b: ByteArray): ByteArray {
        var i = 0
        while (i < b.size - 1 && b[i] == 0.toByte()) i++
        return b.copyOfRange(i, b.size)
    }
}
