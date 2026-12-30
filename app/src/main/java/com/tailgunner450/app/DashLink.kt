package com.tailgunner450.app

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.MacAddress
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.net.wifi.WifiNetworkSpecifier
import android.os.Handler
import android.os.Looper
import android.os.PatternMatcher
import android.os.SystemClock
import android.util.Log
import java.math.BigInteger
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetSocketAddress
import java.net.SocketTimeoutException
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.PublicKey
import java.security.SecureRandom
import java.security.spec.RSAPublicKeySpec
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher

/**
 * The link to the Royal Enfield Tripper Dash.
 *
 *  Wi-Fi    the dash is an access point named "RE_…" (factory passphrase 12345678), dash at 192.168.1.1
 *  Control  UDP phone :2000 -> 192.168.1.255:2000, dash replies to phone :2002
 *  Video    RTP/H.264 -> 192.168.1.1:5000
 *  Session  greeting burst -> RSA public key (07 00 / 07 03) -> RSA(ssid + 32 random bytes)
 *           -> 07 01 01 accepted -> navigation entry -> 4 Hz projection keep-alive, 1 Hz route card,
 *           1 Hz heartbeat, answered decode notices and joystick codes.
 *
 * All of this is standard, read-only K1G control traffic. Nothing here writes vehicle settings,
 * ride modes, ECU data or firmware.
 */
class DashLink(
    context: Context,
    private val config: Config,
    private val nav: () -> DashMessages.NavFields,
    private val listener: Listener
) {
    enum class State { IDLE, WIFI, CONNECTING, AUTH, READY, STREAMING, ERROR }

    interface Listener {
        fun onState(state: State, detail: String)
        fun onButton(code: Int)
        fun onUserCancelled() {}
        fun onDashLearned(ssid: String, bssid: String) {}
    }

    class Config {
        /** Talk to a loopback fake dash (no bike, no Wi-Fi join). */
        var testMode: Boolean = false
        var ssidPrefix: String = DashMessages.SSID_PREFIX
        var passphrase: String = DashMessages.DEFAULT_PASSPHRASE
        var testHost: String = "127.0.0.1"
        var testSsid: String = "RE_SIM_000000"
        var testTxPort: Int = SimulatorPorts.TX
        var testRxPort: Int = SimulatorPorts.RX
        var testCtrlPort: Int = SimulatorPorts.CTRL
        var testRtpPort: Int = SimulatorPorts.RTP
        var phoneName: String = "TailGunner"
        /** Last dash joined (approved by the rider), for instant reconnects without the system picker. */
        var knownSsid: String = ""
        var knownBssid: String = ""
    }

    private val ctx: Context = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val seq = AtomicInteger(0)
    private val sockLock = Any()
    /** Serialises control sends so K1G sequence bytes go out in the same order they are paced. */
    private val ctrlLock = Any()
    /**
     * Serialises leaving projection (and sending its stop packets) with the final check-and-send
     * of a video RTP packet, so video can never slip out after the projection stop.
     */
    private val rtpGate = Any()
    private val rnd = SecureRandom()
    private val pacer = TxPacer()
    private val quiet = KeyframeQuiet()

    /** The dash's theme setting as last reported by it (`03 05`); null until it has said. */
    @Volatile var dashTheme: DashThemeSetting? = null
        private set

    /** True while navigation projection is live; false after the rider confirmed the dash's exit box. */
    @Volatile private var projecting = false
    @Volatile private var projectionRequested = false
    /** Session-owned projection stop: the session thread sends the stop packets after any in-flight send. */
    @Volatile private var stopRequested = false
    @Volatile private var batteryLevel = 50
    @Volatile private var batteryCharging = false

    @Volatile private var state = State.IDLE
    @Volatile private var wanted = false
    private val sessionGen = AtomicInteger(0)
    /** Guards start()/stop() state hand-over; stop() may run on a teardown thread. */
    private val lifecycleLock = Any()
    private var stopEpoch = 0
    @Volatile private var network: Network? = null
    @Volatile private var ssid: String = ""

    @Volatile private var wifiCb: ConnectivityManager.NetworkCallback? = null
    private var attempt = 0
    private var lastScanAt = 0L

    // Volatile so other threads (encoder, receive loop, main) see open/close promptly.
    @Volatile private var tx: DatagramSocket? = null
    @Volatile private var rx: DatagramSocket? = null
    @Volatile private var rtp: DatagramSocket? = null
    @Volatile private var ctrlDest: InetSocketAddress? = null
    @Volatile private var rtpDest: InetSocketAddress? = null

    // handshake
    @Volatile private var modulus: BigInteger? = null
    @Volatile private var exponent: BigInteger? = null
    @Volatile private var keySent = false
    @Volatile private var authed = false
    /** Atomic: the session thread resets it while the receive thread counts failed attempts. */
    private val authAttempts = AtomicInteger(0)

    // health / diagnostics
    /** Any datagram from the dash: handshake diagnostics only, never video health. */
    @Volatile private var lastRxMs = 0L
    /** Decode-ack evidence for the watchdog; only 09 06 55 / 09 04 55 confirm video. */
    private val decodeHealth = DecodeAckLinkHealth()
    /** Current session loop's reconnect schedule; reset only by an accepted decode ack. */
    @Volatile private var sessionBackoff: ReconnectBackoff? = null
    @Volatile var acksKey = 0L; private set
    @Volatile var acksFrame = 0L; private set
    /**
     * Video frames really put on the wire: counted only after the socket accepts the last RTP
     * packet of a frame (marker bit). Stays 0 while the link is not streaming, unlike the
     * encoder's frame count, which also covers the local preview.
     */
    val rtpFramesSent = AtomicLong()
    @Volatile private var netBlocked = false

    // companion data pushed by the ride service
    @Volatile private var caller: String? = null
    @Volatile private var media: DashMessages.Media? = null
    @Volatile private var gpsFix = true
    @Volatile private var headingDeg = 0
    /** Real outside temperature in °C for the heartbeat's 0x06 0x10 byte; replaced 28 °C. */
    @Volatile private var ambientTempC = AmbientWeatherCore.FALLBACK_C
    private var callShown = false
    private var mediaKey: String? = null
    private var mediaSentAt = 0L

    fun state(): State = state
    fun streaming(): Boolean = state == State.STREAMING
    /** True only while this session is actually projecting Maps to the dash (not after an exit). */
    fun projectionActive(): Boolean = state == State.STREAMING && projecting

    fun start() {
        val epoch = synchronized(lifecycleLock) { stopEpoch }
        main.post {
            val go = synchronized(lifecycleLock) {
                if (wanted || epoch != stopEpoch) {
                    false
                } else {
                    wanted = true
                    attempt = 0
                    seq.set(0)
                    true
                }
            }
            if (!go) return@post
            if (config.testMode) {
                ssid = config.testSsid
                startSession()
            } else {
                joinWifi()
            }
        }
    }

    /**
     * Stops the link and tells the dash projection is over. Runs synchronously on the caller's
     * thread (never the UI thread in the ride flow: teardown calls it from its worker thread) so
     * the stop packets go out before the sockets close and don't depend on the main looper.
     */
    fun stop() {
        synchronized(lifecycleLock) {
            stopEpoch++
            wanted = false
        }
        synchronized(rtpGate) {
            projecting = false
            projectionRequested = false
            decodeHealth.exitProjection()
        }
        // Tell the dash to leave projection cleanly before the sockets disappear.
        sendProjectionStop()
        stopRequested = false
        sessionGen.incrementAndGet()
        closeSockets()
        val cb = wifiCb
        wifiCb = null
        if (cb != null) runCatching { cm().unregisterNetworkCallback(cb) }
        network = null
        main.removeCallbacksAndMessages(null)
        set(State.IDLE, "Stopped")
    }

    // ------------------------------------------------------------------ Wi-Fi

    private fun cm(): ConnectivityManager = ctx.getSystemService(ConnectivityManager::class.java)

    @SuppressLint("MissingPermission")
    private fun joinWifi() {
        if (!wanted || wifiCb != null) return
        val wm = ctx.getSystemService(WifiManager::class.java)
        if (wm == null || !wm.isWifiEnabled) {
            set(State.WIFI, "Turn on Wi-Fi to reach the dash")
            main.postDelayed({ if (wanted && network == null) joinWifi() }, 2000)
            return
        }
        val known = config.knownSsid.isNotEmpty()
        if (!known && dashInRange() == false) {
            set(State.WIFI, "Waiting for the bike — turn the ignition on")
            main.postDelayed({ if (wanted && network == null) joinWifi() }, 3000)
            return
        }
        attempt++
        val sb = WifiNetworkSpecifier.Builder()
        try {
            sb.setWpa2Passphrase(config.passphrase)
        } catch (e: IllegalArgumentException) {
            // Never let a bad saved passphrase throw on the main looper.
            set(State.ERROR, "Dash passphrase must be 8–63 characters (factory default is 12345678)")
            return
        }
        if (known) {
            sb.setSsid(config.knownSsid)
            if (attempt % 3 != 0 && config.knownBssid.isNotEmpty()) {
                runCatching { sb.setBssid(MacAddress.fromString(config.knownBssid)) }
            }
            set(State.WIFI, "Connecting to ${config.knownSsid}…")
        } else {
            sb.setSsidPattern(PatternMatcher(config.ssidPrefix, PatternMatcher.PATTERN_PREFIX))
            set(State.WIFI, "Connecting to the dash Wi-Fi…")
        }
        val timeout = if (known) 10_000 else 30_000
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .setNetworkSpecifier(sb.build())
            .build()
        val requestedAt = SystemClock.elapsedRealtime()
        val cb = object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
            override fun onCapabilitiesChanged(n: Network, caps: NetworkCapabilities) {
                if (wifiCb !== this) return
                val wi = caps.transportInfo as? WifiInfo ?: return
                var s = wi.ssid ?: return
                s = s.replace("\"", "")
                if (s.isEmpty() || s == "<unknown ssid>") return
                val fresh = network == null || s != ssid
                network = n
                ssid = s
                if (fresh) {
                    Log.i(TAG, "dash Wi-Fi joined: $s after ${SystemClock.elapsedRealtime() - requestedAt} ms")
                    val bssid = wi.bssid
                    if (!config.testMode && bssid != null && bssid != "02:00:00:00:00:00") {
                        config.knownSsid = s
                        config.knownBssid = bssid
                        runCatching { listener.onDashLearned(s, bssid) }
                    }
                    startSession()
                }
            }

            override fun onLost(n: Network) {
                if (wifiCb !== this) return
                if (network != null && network != n) return
                Log.w(TAG, "dash Wi-Fi lost")
                network = null
                sessionGen.incrementAndGet()
                closeSockets()
                if (!wanted) return
                set(State.WIFI, "Dash Wi-Fi lost (bike off?) — reconnecting…")
                wifiCb = null
                runCatching { cm().unregisterNetworkCallback(this) }
                main.postDelayed({ if (wanted && network == null) joinWifi() }, 1000)
            }

            override fun onUnavailable() {
                if (wifiCb !== this) return
                val took = SystemClock.elapsedRealtime() - requestedAt
                wifiCb = null
                if (!wanted) return
                if (took < timeout - 1500) {
                    // The request ended well before its timeout: the rider cancelled Android's Wi-Fi picker.
                    Log.i(TAG, "rider cancelled the Wi-Fi prompt")
                    wanted = false
                    set(State.IDLE, "Cancelled")
                    runCatching { listener.onUserCancelled() }
                    return
                }
                set(State.WIFI, if (known) "Looking for ${config.knownSsid} (bike on?)" else "The dash Wi-Fi didn't answer — trying again")
                main.postDelayed({ if (wanted) joinWifi() }, if (known) 500 else 3000)
            }
        }
        wifiCb = cb
        try {
            cm().requestNetwork(request, cb, timeout)
        } catch (e: SecurityException) {
            wifiCb = null
            set(State.ERROR, "Wi-Fi permission missing — allow Nearby devices and Location")
        } catch (e: Exception) {
            wifiCb = null
            set(State.WIFI, "Wi-Fi request failed — retrying")
            main.postDelayed({ if (wanted) joinWifi() }, 3000)
        }
    }

    /** Latest scan: true if a dash AP is in range, false if not, null when Android won't tell us. */
    private fun dashInRange(): Boolean? {
        return try {
            val lm = ctx.getSystemService(android.location.LocationManager::class.java)
            if (lm != null && !lm.isLocationEnabled) return null
            val wm = ctx.getSystemService(WifiManager::class.java) ?: return null
            if (SystemClock.elapsedRealtime() - lastScanAt > 30_000) {
                lastScanAt = SystemClock.elapsedRealtime()
                runCatching { wm.startScan() }
            }
            val now = SystemClock.elapsedRealtime() * 1000L // ScanResult.timestamp is µs since boot
            val results: List<android.net.wifi.ScanResult> = wm.scanResults
            for (r in results) {
                if (r.SSID != null && r.SSID.startsWith(config.ssidPrefix) && now - r.timestamp < 180_000_000L) return true
            }
            false
        } catch (e: SecurityException) {
            null
        } catch (e: Exception) {
            null
        }
    }

    // ------------------------------------------------------------------ session

    private fun startSession() {
        val gen = sessionGen.incrementAndGet()
        closeSockets()
        Thread({ session(gen) }, "dash-session").apply { isDaemon = true; start() }
    }

    private fun openSockets(gen: Int): Boolean = synchronized(sockLock) {
        if (gen != sessionGen.get() || !wanted) return false
        closeSocketsLocked()
        val n = network
        val txS = DatagramSocket(null)
        val rxS = DatagramSocket(null)
        val rtpS = DatagramSocket(null)
        try {
            txS.reuseAddress = true
            txS.broadcast = true
            rxS.reuseAddress = true
            rxS.soTimeout = 500
            rtpS.reuseAddress = true
            if (n != null) {
                n.bindSocket(txS)
                n.bindSocket(rxS)
                n.bindSocket(rtpS)
            }
            if (config.testMode) {
                txS.bind(InetSocketAddress("127.0.0.1", config.testTxPort))
                rxS.bind(InetSocketAddress("127.0.0.1", config.testRxPort))
                ctrlDest = InetSocketAddress(config.testHost, config.testCtrlPort)
                rtpDest = InetSocketAddress(config.testHost, config.testRtpPort)
            } else {
                txS.bind(InetSocketAddress(DashMessages.CTRL_PORT))
                rxS.bind(InetSocketAddress(DashMessages.RX_PORT))
                ctrlDest = InetSocketAddress(DashMessages.BROADCAST, DashMessages.CTRL_PORT)
                rtpDest = InetSocketAddress(DashMessages.DASH_IP, DashMessages.RTP_PORT)
            }
            rtpS.bind(InetSocketAddress(0))
        } catch (e: Exception) {
            runCatching { txS.close() }
            runCatching { rxS.close() }
            runCatching { rtpS.close() }
            throw e
        }
        seq.set(0)
        tx = txS
        rx = rxS
        rtp = rtpS
        true
    }

    private fun closeSocketsLocked() {
        for (s in arrayOf(tx, rx, rtp)) runCatching { s?.close() }
        tx = null
        rx = null
        rtp = null
    }

    private fun closeSockets() = synchronized(sockLock) { closeSocketsLocked() }

    private fun session(gen: Int) {
        val backoff = ReconnectBackoff()
        sessionBackoff = backoff
        try {
            while (wanted && gen == sessionGen.get() && !Thread.currentThread().isInterrupted) {
                val delayMs = backoff.nextDelayMs()
                if (delayMs > 0) {
                    sleep(delayMs)
                    if (!wanted || gen != sessionGen.get() || Thread.currentThread().isInterrupted) return
                }
                try {
                    if (!openSockets(gen)) return
                    set(State.CONNECTING, "Talking to the dash")
                    modulus = null
                    exponent = null
                    keySent = false
                    authed = false
                    authAttempts.set(0)
                    lastRxMs = 0
                    decodeHealth.exitProjection()
                    acksKey = 0
                    acksFrame = 0
                    rtpFramesSent.set(0)
                    callShown = false
                    mediaKey = null
                    dashTheme = null
                    synchronized(rtpGate) {
                        projecting = false
                        projectionRequested = false
                        stopRequested = false
                    }
                    Thread({ receiveLoop(gen) }, "dash-rx").apply { isDaemon = true; start() }

                    set(State.AUTH, "Secure handshake")
                    val burst = DashMessages.startBurst(config.phoneName)
                    for (p in burst) {
                        send(p)
                        sleep(20)
                    }
                    val deadline = SystemClock.elapsedRealtime() + AUTH_TIMEOUT_MS
                    var lastBurst = SystemClock.elapsedRealtime()
                    while (!authed && SystemClock.elapsedRealtime() < deadline && wanted && gen == sessionGen.get()) {
                        sleep(100)
                        // A dash that is still booting (ignition just turned on) ignores early packets: ask again.
                        if (modulus == null && SystemClock.elapsedRealtime() - lastBurst > 3000) {
                            for (p in burst) {
                                send(p)
                                sleep(20)
                            }
                            lastBurst = SystemClock.elapsedRealtime()
                        }
                        if (authAttempts.get() > 5) break
                    }
                    if (!authed) {
                        throw IllegalStateException(
                            if (lastRxMs == 0L) "No answer from the dash (is the bike on?)"
                            else "The dash didn't accept the handshake"
                        )
                    }

                    enterNav()
                    send(DashMessages.projectionFrame())
                    sleep(60)
                    synchronized(rtpGate) {
                        projecting = true
                        projectionRequested = false
                    }
                    decodeHealth.startProjection(SystemClock.elapsedRealtime())
                    set(State.STREAMING, "Streaming to the dash")
                    var n = 0
                    while (wanted && gen == sessionGen.get() && !Thread.currentThread().isInterrupted) {
                        if (!projecting) {
                            if (stopRequested) {
                                // The rider confirmed the dash's exit/back box: any in-flight routine send
                                // above has finished, so the stop packets can no longer be overtaken.
                                stopRequested = false
                                decodeHealth.exitProjection()
                                sendProjectionStop()
                                Log.i(TAG, "projection stopped on dash")
                            }
                            if (projectionRequested) {
                                // Maps is being projected again after an exit the rider confirmed on the dash.
                                projectionRequested = false
                                enterNav()
                                send(DashMessages.projectionFrame())
                                sleep(60)
                                synchronized(rtpGate) { projecting = true }
                                decodeHealth.startProjection(SystemClock.elapsedRealtime())
                                set(State.STREAMING, "Streaming to the dash")
                            }
                        }
                        if (projecting && !stopRequested) {
                            sendRoutine(DashMessages.projectionFrame())
                            if (n % 4 == 0) {
                                val f = nav()
                                sendRoutine(DashMessages.routeCard(f, true))
                                sendRoutine(status())
                                if (n % 120 == 0) sendRoutine(DashMessages.setTime())
                                val who = caller
                                if (who != null) {
                                    sendRoutine(DashMessages.callNotify(who))
                                    callShown = true
                                } else if (callShown) {
                                    sendRoutine(DashMessages.callClear())
                                    callShown = false
                                }
                                sendMedia()
                            }
                            if (decodeHealth.watchdogExpired(SystemClock.elapsedRealtime())) {
                                throw IllegalStateException("The dash stopped answering")
                            }
                        }
                        n++
                        sleep(250)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "session: ${e.message}")
                    if (gen != sessionGen.get()) return
                    decodeHealth.exitProjection()
                    closeSockets()
                    if (!wanted) return
                    set(State.ERROR, (if (netBlocked) NET_BLOCKED else "${e.message ?: "Link error"} — retrying"))
                }
            }
        } finally {
            if (sessionBackoff === backoff) sessionBackoff = null
        }
    }

    /** Music widget: on change, and every 5 s as a refresh. */
    private fun sendMedia() {
        val m = media
        val now = SystemClock.elapsedRealtime()
        if (m == null) {
            if (mediaKey != null) {
                sendRoutine(DashMessages.musicActive(false))
                mediaKey = null
            }
            return
        }
        if (m.key() == mediaKey && now - mediaSentAt < 5000) return
        sendRoutine(DashMessages.musicActive(true))
        sendRoutine(DashMessages.musicPlaying(m.playing))
        sendRoutine(DashMessages.nowPlaying(m))
        mediaKey = m.key()
        mediaSentAt = now
    }

    private fun enterNav() {
        val f = nav()
        send(DashMessages.navContext())
        sleep(40)
        send(DashMessages.emptyLists())
        sleep(40)
        for (i in 0 until 4) {
            send(DashMessages.routeCard(f, false))
            sleep(if (i < 1) 100 else 500)
        }
        send(DashMessages.projectionFrame())
        sleep(60)
        send(DashMessages.navPlaceholder())
        sleep(10)
        send(DashMessages.navStart())
        sleep(40)
        send(DashMessages.routeCard(f, true))
        // Tell the dash its own "ZOOM −/+" label is live (both icons) for this route.
        send(DashMessages.zoomIcons())
        set(State.READY, "Dash ready")
    }

    /**
     * The rider confirmed the dash's own "Exit navigation?" box (0x12 in map mode): stop video and
     * navigation keep-alives and tell the dash projection is over, using the same stop packets as
     * the stock app. The session itself stays up (no reconnect loop) until the ride ends or Maps is
     * projected again through [resumeProjection].
     */
    fun exitProjection() {
        synchronized(rtpGate) {
            decodeHealth.exitProjection()
            if (!projecting) return
            projecting = false
            projectionRequested = false
            stopRequested = true
        }
        Log.i(TAG, "exit confirmed on dash: leaving projection")
    }

    /** Maps is being put on the dash again after an exit; the session re-enters navigation. */
    fun resumeProjection() {
        synchronized(rtpGate) {
            if (!projecting) projectionRequested = true
        }
    }

    private fun sendProjectionStop() {
        // rtpGate: once these return, sendRtp sees projecting == false and sends nothing more, so the
        // stop packets can never be overtaken by a video packet that was already waiting on the pacer.
        synchronized(rtpGate) {
            runCatching {
                if (tx != null) {
                    send(DashMessages.projectionStop())
                    send(DashMessages.projectionOff())
                }
            }
        }
    }

    private fun status(): ByteArray = DashMessages.heartbeat(
        batteryLevel, batteryCharging, signal = true, gps = gpsFix, tempC = ambientTempC, headingDeg = headingDeg
    )

    /** Latest battery snapshot from the ride service, so the 1 Hz heartbeat never registers a receiver. */
    fun setBattery(levelPct: Int, charging: Boolean) {
        if (levelPct in 0..100) batteryLevel = levelPct
        batteryCharging = charging
    }

    /** Latest outside temperature from [AmbientWeather]; only changes the heartbeat's temp argument. */
    fun setAmbientTemp(c: Int) {
        ambientTempC = if (c in AmbientWeatherCore.MIN_PROTOCOL_C..AmbientWeatherCore.MAX_PROTOCOL_C) c else AmbientWeatherCore.FALLBACK_C
    }

    // ------------------------------------------------------------------ receive

    private fun receiveLoop(gen: Int) {
        val buf = ByteArray(65535)
        val sock = rx ?: return
        while (wanted && gen == sessionGen.get() && !sock.isClosed) {
            try {
                val p = DatagramPacket(buf, buf.size)
                sock.receive(p)
                lastRxMs = SystemClock.elapsedRealtime()
                for (t in K1g.parse(p.data, p.length)) handle(t)
            } catch (e: SocketTimeoutException) {
                // normal: lets the loop notice stop / session changes
            } catch (e: Exception) {
                if (wanted && gen == sessionGen.get() && !sock.isClosed) Log.w(TAG, "rx: ${e.message}")
                return
            }
        }
    }

    /**
     * A valid keyframe (09 06 55) or frame (09 04 55) decode ack confirms video only while
     * projection is active; only then does it refresh health and reset the session backoff.
     */
    private fun confirmDecodeAck(t: K1g.Tlv) {
        val nowMs = SystemClock.elapsedRealtime()
        if (decodeHealth.onRx(t.type, t.sub, t.u8(), nowMs)) {
            sessionBackoff?.onValidDecodeAck()
        }
    }

    private fun handle(t: K1g.Tlv) {
        when {
            t.type == 0x07 -> {
                when (t.sub) {
                    0x00 -> modulus = BigInteger(1, t.value)
                    0x03 -> exponent = BigInteger(1, t.value)
                    0x01 -> {
                        if (t.u8() == 0x01) {
                            authed = true
                        } else {
                            authAttempts.incrementAndGet()
                            modulus = null
                            exponent = null
                            keySent = false
                            send(DashMessages.authRequest())
                        }
                        return
                    }
                }
                if (!keySent && modulus != null && exponent != null) {
                    keySent = true
                    send(keyPacket())
                }
            }
            t.type == 0x09 && t.sub == 0x06 && t.u8() == 0x55 -> {
                acksKey++
                confirmDecodeAck(t)
                send(DashMessages.ackKeyframe())
            }
            t.type == 0x09 && t.sub == 0x04 && t.u8() == 0x55 -> {
                acksFrame++
                confirmDecodeAck(t)
                send(DashMessages.ackFrame())
            }
            t.type == 0x03 && t.sub == 0x05 && t.value.isNotEmpty() -> {
                // The dash reports its own settings on every connection; 03 05 is its theme
                // setting (55 = Auto, AA = always dark). Read-only: we never send settings back.
                val theme = dashThemeFrom(t.value[t.value.size - 1].toInt())
                if (theme != null) {
                    dashTheme = theme
                    Log.i(TAG, "dash theme: ${theme.name} (03 05 ${K1g.hex(t.value)})")
                }
            }
            t.type == 0x09 && t.sub == 0x00 && t.value.isNotEmpty() -> {
                val code = t.value[t.value.size - 1].toInt() and 0xFF
                send(DashMessages.buttonAck(code))
                // Zoom (0x13 right = out, 0x14 left = in) and recentre (0x15) get the dash's zoom label.
                if (code == 0x13 || code == 0x14 || code == 0x15) send(DashMessages.zoomIcons())
                runCatching { listener.onButton(code) }
            }
            else -> {
                // Unrecognised dash messages are ignored on purpose: never echo unknown writes.
            }
        }
    }

    private fun keyPacket(): ByteArray {
        try {
            val aes = ByteArray(32)
            rnd.nextBytes(aes)
            val name = ssid.toByteArray(StandardCharsets.UTF_8)
            val payload = ByteArray(name.size + 32)
            System.arraycopy(name, 0, payload, 0, name.size)
            System.arraycopy(aes, 0, payload, name.size, 32)
            val pk: PublicKey = KeyFactory.getInstance("RSA")
                .generatePublic(RSAPublicKeySpec(modulus, exponent))
            val cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding")
            cipher.init(Cipher.ENCRYPT_MODE, pk)
            val enc = cipher.doFinal(payload)
            require(enc.size == 128) { "unexpected RSA block size ${enc.size}" }
            return DashMessages.authKey(enc)
        } catch (e: Exception) {
            throw IllegalStateException("Handshake crypto failed: ${e.message}")
        }
    }

    // ------------------------------------------------------------------ send

    private fun send(pkt: ByteArray) {
        synchronized(ctrlLock) { sendLocked(pkt) }
    }

    private fun sendLocked(pkt: ByteArray) {
        val s: DatagramSocket
        val d: InetSocketAddress
        synchronized(sockLock) {
            s = tx ?: return
            d = ctrlDest ?: return
        }
        val p = K1g.withSeq(pkt, seq.getAndIncrement())
        pacer.awaitSlot()
        try {
            s.send(DatagramPacket(p, p.size, d))
            netBlocked = false
        } catch (e: Exception) {
            Log.d(TAG, "tx: ${e.message}")
            if (e.message?.contains("EPERM") == true && !netBlocked) {
                netBlocked = true
                set(State.ERROR, NET_BLOCKED)
            }
        }
    }

    /**
     * Routine status / keep-alive send: waits out a short quiet gap after a keyframe burst so the
     * Wi-Fi link can catch up. Acknowledgements, button echoes and the handshake use [send] directly.
     */
    private fun sendRoutine(pkt: ByteArray) {
        var waited = 0L
        while (wanted && waited < KeyframeQuiet.MAX_WAIT_MS) {
            val w = minOf(quiet.waitMs(SystemClock.elapsedRealtime()), KeyframeQuiet.MAX_WAIT_MS - waited)
            if (w <= 0L) break
            sleep(w)
            waited += w
        }
        synchronized(ctrlLock) {
            // A routine frame that lost the race with stop() must never go out after the stop packets.
            if (!wanted) return
            sendLocked(pkt)
        }
    }

    /** The encoder is about to hand a keyframe's RTP packets to the socket. */
    fun noteKeyframeStart() {
        quiet.keyframeStarted(SystemClock.elapsedRealtime())
    }

    /** The last RTP packet of a keyframe has been sent. */
    fun noteKeyframeEnd() {
        quiet.keyframeEnded(SystemClock.elapsedRealtime())
    }

    /** Video path (called from the RTP sender thread). */
    fun sendRtp(pkt: ByteArray) {
        val s: DatagramSocket?
        val d: InetSocketAddress?
        synchronized(sockLock) {
            s = rtp
            d = rtpDest
        }
        if (s == null || d == null) return
        if (state() != State.STREAMING || !projecting) return
        pacer.awaitSlot()
        // Projection may have been exited while waiting for the pacer slot; never emit video after
        // stop. The final check and the send share rtpGate with exit/stop, so the stop packets can
        // never be overtaken by a packet that passed the check just before the exit.
        synchronized(rtpGate) {
            if (state() != State.STREAMING || !projecting) return
            try {
                s.send(DatagramPacket(pkt, pkt.size, d))
                // Marker bit (0x80 in the RTP payload-type byte) marks the last packet of a frame.
                if (pkt.size >= 2 && (pkt[1].toInt() and 0x80) != 0) rtpFramesSent.incrementAndGet()
            } catch (e: Exception) {
                Log.d(TAG, "rtp: ${e.message}")
            }
        }
    }

    // ------------------------------------------------------------------ companion data

    fun setCaller(name: String?) {
        caller = name?.takeIf { it.isNotBlank() }
    }

    fun setMedia(m: DashMessages.Media?) {
        media = m
    }

    fun setGps(fix: Boolean, heading: Int) {
        gpsFix = fix
        headingDeg = heading
    }

    private fun set(s: State, detail: String) {
        state = s
        Log.i(TAG, "$s: $detail")
        runCatching { listener.onState(s, detail) }
    }

    private fun sleep(ms: Long) {
        try {
            Thread.sleep(ms)
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
        }
    }

    companion object {
        private const val TAG = "TailGunnerLink"
        private const val AUTH_TIMEOUT_MS = 15_000L
        const val NET_BLOCKED = "Android is blocking TailGunner's network. App info → Mobile data & Wi-Fi → allow network access"
    }
}

/** Loopback ports used by the built-in fake dash (deliberately not the real 2000/2002/5000). */
object SimulatorPorts {
    const val TX = 22000
    const val RX = 22002
    const val CTRL = 22100
    const val RTP = 25100
}
