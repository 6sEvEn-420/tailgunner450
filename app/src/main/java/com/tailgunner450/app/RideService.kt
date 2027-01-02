package com.tailgunner450.app

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.PixelFormat
import android.graphics.Rect
import android.hardware.HardwareBuffer
import android.hardware.display.DisplayManager
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.media.Image
import android.media.ImageReader
import android.os.BatteryManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.telecom.TelecomManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import android.view.Display
import androidx.core.content.ContextCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import rikka.shizuku.Shizuku
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Foreground service that runs one ride:
 *
 *  - binds the Shizuku helper (hidden display, Maps hand-off, panel power, key injection)
 *  - renders the 526x300 frame (home screen, Google Maps projection, turn card, media, calls)
 *  - encodes H.264 and feeds the RTP packetizer
 *  - runs the K1G link to the Tripper Dash
 *  - follows Google Maps navigation, hands it back when navigation ends
 *  - steps frame rate / bitrate down with battery temperature and dash back-pressure
 *
 * Firmware safety: everything sent to the motorcycle is a standard, read-only K1G control or video
 * packet. No ECU, ride mode, engine, vehicle-setting or firmware traffic exists in this app.
 */
class RideService : Service() {

    companion object {
        private const val TAG = "RideService"
        private const val TOAST_MEDIA_MODE = "Media: Up=Play/Pause, Down=Volume"
        const val ACTION_START = "com.tailgunner450.app.action.START"
        const val ACTION_STOP = "com.tailgunner450.app.action.STOP"
        const val ACTION_ANSWER = "com.tailgunner450.app.action.ANSWER"
        const val ACTION_END_CALL = "com.tailgunner450.app.action.END_CALL"
        const val ACTION_PROJECT = "com.tailgunner450.app.action.PROJECT"
        const val ACTION_GIVEBACK = "com.tailgunner450.app.action.GIVEBACK"
        /** Opens the rider's quick-launch app through the running ride's Shizuku helper. */
        const val ACTION_QUICK_LAUNCH = "com.tailgunner450.app.action.QUICK_LAUNCH"
        /** Debug builds only: exercises the Ride Lock panel path without waiting for a live dash. */
        const val ACTION_TEST_LOCK = "com.tailgunner450.app.action.TEST_LOCK"
        /** Debug builds only: pretend the dash reported a theme ("auto" / "dark" / anything else clears). */
        const val ACTION_DEBUG_THEME = "com.tailgunner450.app.action.DEBUG_THEME"
        /** Debug builds only: feed a stick code into the running ride as if the dash had sent it. */
        const val ACTION_DEBUG_BUTTON = "com.tailgunner450.app.action.DEBUG_BUTTON"
        const val EXTRA_SIMULATOR = "simulator"
        private const val CHANNEL_RIDE = "ride"
        private const val NOTIF_ID = 41

        private const val W = DashMessages.FRAME_WIDTH
        private const val H = DashMessages.FRAME_HEIGHT

        // Hidden display, crop and Maps control geometry live in ProjectionGeometry (unit-tested).
        // Maps renders at 1.5x size and density (2400x1140 @ 210 dpi, the same 1600x760 dp layout);
        // the 789x450 crop centred on the rider arrow is downscaled once to the 526x300 stream, so
        // map labels and lines arrive anti-aliased instead of as a harder-edged 1:1 render.
        private const val VW = ProjectionGeometry.VW
        private const val VH = ProjectionGeometry.VH
        private const val VDPI = ProjectionGeometry.VDPI
        private const val CROP_W = ProjectionGeometry.CROP_W
        private const val CROP_H = ProjectionGeometry.CROP_H
        /** Supersampled crop on the hidden frame, drawn down to 526x300 by [DashRenderer.paintMaps]. */
        val CROP: Rect = Rect(
            ProjectionGeometry.CROP_LEFT, ProjectionGeometry.CROP_TOP,
            ProjectionGeometry.CROP_RIGHT, ProjectionGeometry.CROP_BOTTOM
        )
        /** Source rect used when a frame is already cut down to the crop (phone preview). */
        private val CROP_LOCAL: Rect = Rect(0, 0, CROP_W, CROP_H)

        // Google Maps' compass button inside the scan window on the hidden display (see
        // ProjectionGeometry): a white disc near (2337, 708) whose rim probes and dark-"N" scan
        // distinguish 2D north-up from 3D heading-up live view.
        private const val COMPASS_X = ProjectionGeometry.COMPASS_X
        private const val COMPASS_Y = ProjectionGeometry.COMPASS_Y
        private const val COMPASS_SCAN_W = ProjectionGeometry.COMPASS_SCAN_W
        private const val COMPASS_SCAN_H = ProjectionGeometry.COMPASS_SCAN_H
        private val COMPASS_RIM_TILE = ProjectionGeometry.COMPASS_RIM_TILE

        // Stick button codes and the screen/mode rules live in StickPolicy (pure, unit-tested).

        fun start(context: Context, simulator: Boolean) {
            val i = Intent(context, RideService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SIMULATOR, simulator)
            ContextCompat.startForegroundService(context, i)
        }

        fun stop(context: Context) {
            val i = Intent(context, RideService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(i) }
                .onFailure { runCatching { context.stopService(Intent(context, RideService::class.java)) } }
        }

        fun sendAnswer(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_ANSWER)) }
        }

        fun sendEndCall(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_END_CALL)) }
        }

        /** Manual override for when automatic Maps projection is switched off. */
        fun projectMaps(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_PROJECT)) }
        }

        /** Hand Google Maps back to the phone for the rest of the current navigation session. */
        fun returnMaps(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_GIVEBACK)) }
        }

        /**
         * Opens the rider's quick-launch app from the phone UI while a ride is running. The ride's
         * Shizuku helper does the launch (see [ShizukuBridge.launchComponent] for why a plain
         * startActivity is not enough on phones with a Dual Apps / work copy of the app).
         */
        fun launchQuickApp(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_QUICK_LAUNCH)) }
        }

        /** Debug-only entry point that asks the helper to put the panel to sleep now. */
        fun testRideLock(context: Context) {
            runCatching { context.startService(Intent(context, RideService::class.java).setAction(ACTION_TEST_LOCK)) }
        }

        /** Debug-only: pretend the dash reported a theme so Maps light/dark sync can be tested without the bike. */
        fun debugTheme(context: Context, theme: String?) {
            if (!BuildConfig.DEBUG) return
            val i = Intent(context, RideService::class.java)
                .setAction(ACTION_DEBUG_THEME)
                .putExtra("theme", theme)
            runCatching { context.startService(i) }
        }

        /** Debug-only: feed a stick code into the running ride as if the dash had sent it. */
        fun debugButton(context: Context, code: Int) {
            if (!BuildConfig.DEBUG) return
            val i = Intent(context, RideService::class.java)
                .setAction(ACTION_DEBUG_BUTTON)
                .putExtra("code", code)
            runCatching { context.startService(i) }
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val renderer = DashRenderer()

    @Volatile private var running = false
    @Volatile private var starting = false
    @Volatile private var finished = true
    /** Bumped for every new ride so a slow teardown of an old ride never touches a new one. */
    @Volatile private var rideGen = 0
    /** True while a previous ride's teardown thread is still releasing resources. */
    @Volatile private var teardownRunning = false
    /**
     * True from the moment a stop is requested until that ride's teardown finishes. The engine
     * can take a frame or two to notice the stop before it calls finishRide(), and that stretch
     * is part of the same teardown window as far as a new Start is concerned.
     */
    @Volatile private var stopping = false
    /** Main thread only: simulator flag of a Start tapped while the previous teardown was running. */
    private var pendingStart: Boolean? = null
    private val notifLock = Any()
    private var lastNotifText: String? = null
    @Volatile private var simulatorMode = false
    @Volatile private var phaseText = "Starting…"

    private var wake: PowerManager.WakeLock? = null
    @Volatile private var helper: IDashPrivileged? = null
    @Volatile private var helperConn: ServiceConnection? = null
    @Volatile private var shizukuArgs: Shizuku.UserServiceArgs? = null

    // engine / pipeline. Work is kept off the main thread; fields read across threads are volatile.
    @Volatile private var engineThread: Thread? = null
    @Volatile private var renderThread: Thread? = null
    @Volatile private var renderActive = false
    @Volatile private var renderFps = 6
    @Volatile private var baseFps = 6
    @Volatile private var baseBitrate = 320_000
    @Volatile private var currentBitrate = 260_000
    @Volatile private var ackPenalty = 0
    @Volatile private var thermalLevel = "Cool"
    @Volatile private var link: DashLink? = null
    @Volatile private var encoder: DashEncoder? = null
    @Volatile private var videoRtp: VideoRtp? = null
    @Volatile private var rtpSender: RtpSender? = null
    @Volatile private var reader: ImageReader? = null
    /** Serialised stick / call / media actions, so the link receive thread never blocks on helper calls. */
    @Volatile private var controlExecutor: ScheduledExecutorService? = null
    /** Serialised Maps hand-back and zoom gestures against the monitor thread's hand-over. */
    @Volatile private var mapsExecutor: ExecutorService? = null
    private val etaFormat = SimpleDateFormat("HHmm", Locale.US)
    @Volatile private var displayId = -1
    @Volatile private var mapsOnDash = false
    @Volatile private var mapsOnDashAt = 0L
    @Volatile private var movingMaps = false
    @Volatile private var manualProject = false
    @Volatile private var manualReturn = false
    /**
     * True once Google Maps has been seen in the phone's foreground during this ride. Automatic
     * projection is armed only after that: a leftover navigation notification at Start ride can
     * never move Maps onto the hidden display (or open Maps on the phone) on its own.
     */
    @Volatile private var riderOpenedMaps = false
    /** Set once the once-per-ride Layers check reached a final answer; cleared at ride start. */
    @Volatile private var layersCheckDone = false
    private var lastPhoneMapsProbe = 0L
    /** First syncMaps tick of this ride and the nav state it saw, for fresh-navigation arming. */
    private var monitorStartedAt = 0L
    private var navActivePrev = false
    /** Tracks whether a real Maps redraw request has produced a genuinely new hidden-display frame. */
    private val mapFreshness = MapFreshnessCore()
    @Volatile private var lastMapsProbe = 0L
    private var lastTaskCheck = 0L
    /** Earliest time the next take-over may retry after a failed hand-off (monitor reads, worker writes). */
    @Volatile private var mapsRetryAt = 0L
    @Volatile private var mapsMoveFailures = 0
    /** When guidance first went missing while Maps is on the dash; 0 while live. Monitor thread only. */
    private var navInactiveSince = 0L
    private var navSeenActive = false

    // live view watchdog (render thread detects 2D north-up, engine thread taps Maps' compass)
    @Volatile private var liveViewTapRequest = false
    @Volatile private var liveViewTapAt = 0L
    /** Stick down (0x15): render thread checks the frame at once and taps the compass if Maps is 2D. */
    @Volatile private var recentreRequest = false

    // stick: which dash screen we are on + the media/volume mode (StickPolicy, only touched on the
    // single control thread); pinch zoom on the hidden display
    private val stickPolicy = StickPolicy()
    @Volatile private var lastZoomAt = 0L
    private val zoomBusy = AtomicBoolean(false)

    // Maps light/dark sync: the dash's theme (03 05) decides the phone's night mode while riding
    @Volatile private var lastLat = Double.NaN
    @Volatile private var lastLng = Double.NaN
    @Volatile private var themeNightApplied: Boolean? = null
    @Volatile private var themeNightOriginal = -1
    @Volatile private var debugDashTheme: DashThemeSetting? = null
    /** Debug builds only: the debug theme hook said "day/light", so Auto counts as daylight. */
    @Volatile private var debugForceDay = false

    // companion data
    private var mediaCenter: MediaCenter? = null
    private var ambientWeather: AmbientWeather? = null
    private var locationManager: LocationManager? = null
    private var locationListener: LocationListener? = null
    private var networkLocationListener: LocationListener? = null
    private var telephonyCallback: TelephonyCallback? = null
    private var telephonyRegistered = false
    @Volatile private var telephonyCallState = 0
    @Volatile private var telephonyAt = 0L
    @Volatile private var gpsFix = false
    @Volatile private var lastLocationAt = 0L
    @Volatile private var heading = 0
    @Volatile private var batteryPct = -1
    @Volatile private var charging = false
    @Volatile private var batteryTempC = 0f
    @Volatile private var callInfo = CallInfo()
    @Volatile private var toastText: String? = null
    @Volatile private var toastUntil = 0L
    // Volume-mode pill snapshot: control thread writes a new copy, render thread reads it.
    @Volatile private var volumePill = VolumePillState()
    private var displayListener: DisplayManager.DisplayListener? = null
    private var screenReceiver: BroadcastReceiver? = null

    // ride lock
    @Volatile private var panelOff = false
    @Volatile private var riderDark = false
    @Volatile private var autoLockAt = 0L
    @Volatile private var lastPowerAt = 0L
    /** When we last commanded the panel ourselves; display events right after are echoes. */
    @Volatile private var lastPanelCmdAt = 0L

    // wallpaper library + video decoder (render thread only)
    private var wpItems: List<WallpaperItem> = emptyList()
    private var wpIndexStamp = -1L
    private var wpIndexCheckedAt = 0L
    private var wpBitmap: Bitmap? = null
    private var wpBitmapId: String? = null
    private var wpVideo: DashVideoDecoder? = null
    private var wpVideoId: String? = null
    private var wpVideoFailedId: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                pendingStart = null
                stopRide()
                return START_NOT_STICKY
            }
            ACTION_ANSWER -> {
                // Helper key injection can take a moment: never run it on the main thread.
                if (running) onControlThread { answerCall() } else stopSelf()
                return START_NOT_STICKY
            }
            ACTION_END_CALL -> {
                if (running) onControlThread { endCall() } else stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PROJECT -> {
                if (running) {
                    manualReturn = false // an explicit "Project Maps now" overrides an earlier "Return Maps to phone"
                    manualProject = true
                    // An explicit rider request tries at once instead of waiting out a failure backoff.
                    mapsRetryAt = 0L
                    mapsMoveFailures = 0
                    lastMapsProbe = 0L
                }
                return START_NOT_STICKY
            }
            ACTION_GIVEBACK -> {
                if (running) manualReturn = true
                return START_NOT_STICKY
            }
            ACTION_QUICK_LAUNCH -> {
                if (running) onControlThread {
                    val quick = AppSettings.current
                    launchQuickMusic(quick.quickLaunchPackage, quick.quickLaunchLabel)
                }
                return START_NOT_STICKY
            }
            ACTION_TEST_LOCK -> {
                // Debug builds only: lock the phone now instead of waiting for the dash to stream.
                if (BuildConfig.DEBUG && running && helper != null) {
                    onControlThread {
                        if (callInfo.phase == CallPhase.IDLE) {
                            Log.i(TAG, "test ride lock")
                            autoLockAt = SystemClock.elapsedRealtime() + AppSettings.current.rideLockDelaySec * 1000L
                            riderDark = true
                            updatePhoneScreen()
                        }
                    }
                }
                return START_NOT_STICKY
            }
            ACTION_DEBUG_THEME -> {
                // Debug builds only: stand in for the dash's own 03 05 theme report while testing.
                if (BuildConfig.DEBUG) {
                    val raw = intent.getStringExtra("theme")
                    when (raw) {
                        "auto" -> debugDashTheme = DashThemeSetting.AUTO
                        "dark" -> debugDashTheme = DashThemeSetting.DARK
                        // Testing only: Auto as if it were daylight here, to exercise the night-off path.
                        "day", "light" -> debugDashTheme = DashThemeSetting.AUTO
                        else -> debugDashTheme = null
                    }
                    debugForceDay = raw == "day" || raw == "light"
                    Log.i(TAG, "debug dash theme set to ${debugDashTheme?.name ?: "none (use the real dash report)"}${if (debugForceDay) " (forced daylight)" else ""}")
                }
                return START_NOT_STICKY
            }
            ACTION_DEBUG_BUTTON -> {
                // Debug builds only: a stick code from adb, handled exactly like one from the dash.
                val code = intent.getIntExtra("code", -1)
                if (BuildConfig.DEBUG && running && code in 0..255) dispatchButton(code)
                return START_NOT_STICKY
            }
            ACTION_START -> {
                if (running || starting) return START_NOT_STICKY
                val fgsType = if (hasLocationPermission()) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
                } else {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                }
                startForeground(NOTIF_ID, buildNotification("Starting…"), fgsType)
                val sim = intent.getBooleanExtra(EXTRA_SIMULATOR, AppSettings.current.simulator)
                if (teardownRunning || stopping) {
                    // The previous ride is still unwinding or releasing its helper, codecs and wake
                    // lock. Start once that teardown is done instead of letting two rides overlap.
                    pendingStart = sim
                    Log.i(TAG, "start queued until the previous teardown finishes")
                } else {
                    beginRide(sim)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        pendingStart = null
        if (running || starting || engineThread != null) stopRide(force = true)
        super.onDestroy()
    }

    // ================================================================== lifecycle

    private fun beginRide(simulator: Boolean) {
        AppSettings.init(applicationContext)
        AppSettings.refresh()
        renderer.attachVideoContext(applicationContext)
        rideGen++
        finished = false
        stopping = false
        starting = true
        running = true
        simulatorMode = simulator
        autoLockAt = 0L
        lastMapsProbe = 0L
        lastTaskCheck = 0L
        mapsRetryAt = 0L
        mapsMoveFailures = 0
        navInactiveSince = 0L
        navSeenActive = false
        mapsOnDash = false
        mapsOnDashAt = 0L
        mapFreshness.invalidate()
        liveViewTapRequest = false
        liveViewTapAt = 0L
        recentreRequest = false
        stickPolicy.reset()
        volumePill = VolumePillState()
        lastZoomAt = 0L
        zoomBusy.set(false)
        lastLat = Double.NaN
        lastLng = Double.NaN
        themeNightApplied = null
        themeNightOriginal = -1
        debugDashTheme = null
        debugForceDay = false
        manualProject = false
        manualReturn = false
        riderOpenedMaps = false
        layersCheckDone = false
        lastPhoneMapsProbe = 0L
        monitorStartedAt = 0L
        navActivePrev = false
        panelOff = false
        riderDark = false
        telephonyRegistered = false
        telephonyCallState = 0
        telephonyAt = 0L
        callInfo = CallInfo()
        toastText = null
        toastUntil = 0L
        ackPenalty = 0
        thermalLevel = "Cool"
        resetWallpaperRuntime()
        phaseText = "Starting…"
        // startForeground() already posted "Starting…"; don't re-notify the identical text.
        synchronized(notifLock) { lastNotifText = "Starting…" }
        RideSession.update {
            RideState(running = true, phase = "Starting…", detail = "")
        }
        try {
            // PARTIAL_WAKE_LOCK keeps the CPU (and therefore the hidden display's frame pipeline)
            // awake while the phone panel is allowed to sleep normally. A screen wake lock would
            // force the panel on for the whole ride, wasting battery and heating the phone.
            wake = (getSystemService(PowerManager::class.java)).newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "tailgunner450:ride"
            ).apply {
                setReferenceCounted(false)
                acquire(12 * 60 * 60 * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "wake lock: ${e.message}")
        }
        controlExecutor = Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "ride-control").apply { isDaemon = true }
        }
        mapsExecutor = Executors.newSingleThreadExecutor { r ->
            Thread(r, "ride-maps-actions").apply { isDaemon = true }
        }
        mediaCenter = MediaCenter(this)
        ambientWeather = AmbientWeather(applicationContext)
        startCompanions()
        if (simulator) {
            // Simulator keeps its fake dash helper-free, but binds Shizuku when it is ready so the
            // stick's quick-launch action behaves exactly like a real ride.
            if (ShizukuBridge.ready()) bindHelper(optional = true)
            launchEngine(null, true)
        } else {
            if (!ShizukuBridge.ready()) {
                failRide("Shizuku isn't running or TailGunner isn't allowed yet")
                return
            }
            bindHelper()
        }
    }

    private fun bindHelper(optional: Boolean = false) {
        val args = Shizuku.UserServiceArgs(ComponentName(packageName, PrivilegedService::class.java.name))
            .daemon(false)
            .processNameSuffix("helper")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
        val conn = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                val h = if (service != null) IDashPrivileged.Stub.asInterface(service) else null
                if (!running) {
                    // The ride was stopped while the helper was still starting; never start an engine
                    // for it or leave the helper alive with the phone changed. release() runs shell
                    // commands, so keep it off the main thread.
                    Thread({
                        if (h != null) runCatching { h.release() }
                        runCatching { Shizuku.unbindUserService(args, this, true) }
                    }, "helper-release").apply { isDaemon = true; start() }
                    return
                }
                if (h == null) {
                    failRide("The Shizuku helper didn't return an interface")
                    return
                }
                helper = h
                runCatching { h.setClient(Binder()) }
                if (!optional) {
                    // No Maps work at Start ride: the helper never opens Google Maps on the phone.
                    // The monitor arms projection once the rider opens Maps themselves, and the
                    // Layers check runs only on that already-open window.
                    launchEngine(h, false)
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                Log.w(TAG, "helper disconnected")
                helper = null
                val gen = rideGen
                if (running && !simulatorMode) {
                    main.post {
                        // The rider may have ended this ride (or a new one may have begun) before
                        // this post runs; never turn an intentional stop into a ride error.
                        if (running && !stopping && gen == rideGen) failRide("The Shizuku helper stopped")
                    }
                }
            }
        }
        helperConn = conn
        shizukuArgs = args
        try {
            Shizuku.bindUserService(args, conn)
            if (!optional) {
                // If the helper dies while starting (or Shizuku never launches it) no callback arrives,
                // so the ride would sit on "Starting…" forever. Time it out and say what to check.
                main.postDelayed({
                    if (running && helper == null && shizukuArgs === args) {
                        Log.w(TAG, "helper didn't connect within 10 s")
                        failRide("The Shizuku helper didn't start. Make sure Shizuku is running, then try again.")
                    }
                }, 10_000)
            }
        } catch (e: Exception) {
            if (optional) {
                Log.w(TAG, "optional simulator helper bind failed", e)
            } else {
                failRide("Couldn't start the Shizuku helper: ${e.message}")
            }
        }
    }

    private fun launchEngine(h: IDashPrivileged?, simulator: Boolean) {
        if (!running) return
        starting = false
        val t = Thread({ engineMain(h, simulator) }, "ride-engine").apply { isDaemon = true }
        engineThread = t
        t.start()
    }

    private fun failRide(message: String) {
        Log.w(TAG, "ride failed: $message")
        running = false
        starting = false
        RideSession.update { it.copy(error = message, detail = message) }
        finishRide()
    }

    private fun stopRide(force: Boolean = false) {
        val wasActive = running || starting || engineThread != null
        running = false
        starting = false
        if (!wasActive) {
            finishRide()
            return
        }
        stopping = true
        val t = engineThread
        val gen = rideGen
        if (t != null && t.isAlive && !force) {
            // The engine notices `running == false` within ~0.5 s and calls finishRide() itself.
            main.postDelayed({
                val still = engineThread
                if (gen == rideGen && still != null && still.isAlive && !finished) {
                    still.interrupt()
                    finishRide()
                }
            }, 3500)
        } else {
            if (t != null && force) t.interrupt()
            finishRide()
        }
    }

    /**
     * Starts final teardown. Called from the main thread but does no blocking work itself: joins,
     * MediaCodec release and the helper's shell commands all run on a teardown thread so the UI
     * can never ANR at the end of a ride. Safe to call twice.
     */
    private fun finishRide() {
        synchronized(this) {
            if (finished) return
            finished = true
        }
        running = false
        starting = false
        renderActive = false
        synchronized(notifLock) { lastNotifText = null }
        val et = engineThread
        val rt = renderThread
        val gen = rideGen
        if (rt != null && rt !== Thread.currentThread()) rt.interrupt()
        if (et != null && et !== Thread.currentThread()) et.interrupt()
        teardownRunning = true
        Thread({
            try {
                teardownRide(et, rt, gen)
            } finally {
                main.post {
                    teardownRunning = false
                    stopping = false
                    // A Start tapped while this teardown was running starts only now, so it can
                    // never race the old ride's helper, codecs, executors or wake lock.
                    val next = pendingStart
                    pendingStart = null
                    if (next != null && !running && !starting) beginRide(next)
                }
            }
        }, "ride-teardown").apply { isDaemon = true; start() }
    }

    private fun teardownRide(et: Thread?, rt: Thread?, gen: Int) {
        // Let the engine thread unwind and release its own codec/link first. Bounded joins keep a
        // stuck binder call from holding teardown forever; the helper's client-death hook and
        // journals still restore the phone if this process goes away.
        if (et != null && et !== Thread.currentThread()) runCatching { et.join(2500) }
        if (rt != null && rt !== Thread.currentThread()) {
            rt.interrupt()
            runCatching { rt.join(1000) }
        }
        // If a new ride began while the old engine was unwinding, that ride owns every field now.
        if (gen != rideGen) return

        val l = link
        link = null
        runCatching { l?.stop() }
        val enc = encoder
        encoder = null
        runCatching { enc?.release() }
        val sender = rtpSender
        rtpSender = null
        runCatching { sender?.stop() }
        // The hidden display's output surface stays open until the helper has released the display
        // further down; closing it first would leave SurfaceFlinger composing into a dead surface.
        val r = reader
        reader = null
        videoRtp = null
        engineThread = null
        renderThread = null
        displayId = -1
        mapsOnDash = false
        mapsOnDashAt = 0L
        mapsRetryAt = 0L
        mapsMoveFailures = 0
        navInactiveSince = 0L
        navSeenActive = false
        mapFreshness.invalidate()
        liveViewTapRequest = false
        liveViewTapAt = 0L
        recentreRequest = false
        stickPolicy.reset()
        volumePill = VolumePillState()
        lastZoomAt = 0L
        zoomBusy.set(false)

        val ctl = controlExecutor
        controlExecutor = null
        runCatching { ctl?.shutdownNow() }
        val maps = mapsExecutor
        mapsExecutor = null
        runCatching { maps?.shutdownNow() }

        val h = helper
        helper = null
        if (h != null) {
            // Put the phone's night mode back before releasing the helper, and clear the journal.
            restoreTrackedNightMode(h)
            runCatching { h.release() }
            // release() stopped any Layers check and waited for it; a ride started immediately
            // afterwards is a fresh session and must not inherit the old cancel grace window.
            MapsLayersAccessibilityService.clearCancelGrace()
        }
        val conn = helperConn
        val args = shizukuArgs
        helperConn = null
        shizukuArgs = null
        if (conn != null && args != null) runCatching { Shizuku.unbindUserService(args, conn, true) }
        // The helper released the hidden display (or there never was one): now its ImageReader
        // output surface can go too.
        runCatching { r?.close() }

        runCatching { stopCompanions() }
        runCatching { FakeDash.stop() }
        val mc = mediaCenter
        mediaCenter = null
        runCatching { mc?.close() }
        val weather = ambientWeather
        ambientWeather = null
        runCatching { weather?.close() }

        panelOff = false
        riderDark = false
        autoLockAt = 0L
        themeNightApplied = null
        themeNightOriginal = -1
        debugDashTheme = null
        debugForceDay = false
        try {
            wake?.let { if (it.isHeld) it.release() }
        } catch (e: Exception) {
        }
        wake = null
        callInfo = CallInfo()
        CompanionBus.call.value = CallInfo()
        CompanionBus.clearTransient()
        main.post {
            if (gen != rideGen) return@post
            RideSession.setPreview(null)
            // A queued Start keeps the foreground service alive; beginRide() owns it from here.
            if (pendingStart != null) return@post
            val err = RideSession.state.value.error
            RideSession.update {
                RideState(running = false, phase = err ?: "Stopped", detail = err ?: "", error = err)
            }
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
            runCatching { stopSelf() }
        }
    }

    // ================================================================== engine

    private fun engineMain(h: IDashPrivileged?, simulator: Boolean) {
        // This engine instance owns its own objects in local variables, so a teardown that timed out
        // (or a newer ride that has already claimed the service fields) can never make it stop or
        // null another ride's link, encoder or sender.
        val myGen = rideGen
        var l: DashLink? = null
        var sender: RtpSender? = null
        var enc: DashEncoder? = null
        var rr: ImageReader? = null
        var rt: Thread? = null
        try {
            if (simulator) FakeDash.start()
            val settings = AppSettings.current
            // Hard 6 fps ceiling on every path: riders' logs show the dash stops accepting streams
            // above 6 fps, and the other open dash projects cap at 6 fps for the same reason.
            baseFps = settings.streamMode.fps.coerceIn(2, 6)
            baseBitrate = settings.streamMode.bitrate
            renderFps = baseFps
            currentBitrate = baseBitrate

            val dl = DashLink(
                applicationContext,
                DashLink.Config().apply {
                    testMode = simulator
                    phoneName = settings.phoneName
                    passphrase = settings.passphrase
                    knownSsid = if (settings.knownSsid.startsWith(DashMessages.SSID_PREFIX)) settings.knownSsid else ""
                    knownBssid = settings.knownBssid
                },
                { navFields() },
                // Every callback is gated on this engine still owning the current ride, so a
                // link from an older ride can never overwrite the newer ride's state or stop it.
                object : DashLink.Listener {
                    override fun onState(state: DashLink.State, detail: String) {
                        if (myGen == rideGen) onLinkState(state, detail)
                    }

                    override fun onButton(code: Int) {
                        if (myGen == rideGen) dispatchButton(code)
                    }

                    override fun onUserCancelled() {
                        main.post { if (myGen == rideGen) stopRide() }
                    }

                    override fun onDashLearned(ssid: String, bssid: String) {
                        if (myGen == rideGen) AppSettings.setKnownDash(ssid, bssid)
                    }
                }
            )
            l = dl
            link = dl
            // Seed the heartbeat with the saved/last outside reading before the monitor loop ticks.
            dl.setAmbientTemp(ambientWeather?.tempC ?: AmbientWeatherCore.FALLBACK_C)
            // Packetise on the encoder thread, send from a dedicated thread: a slow Wi-Fi send or
            // pacer slot never stalls MediaCodec. Keyframe quiet-window callbacks fire at actual
            // send time inside RtpSender.
            val rtp = VideoRtp()
            videoRtp = rtp
            val s = RtpSender(
                rtp = rtp,
                sendPacket = { pkt -> dl.sendRtp(pkt) },
                onKeyframeStart = { dl.noteKeyframeStart() },
                onKeyframeEnd = { dl.noteKeyframeEnd() }
            )
            sender = s
            rtpSender = s

            val e = DashEncoder(
                onFrame = { data, at -> s.offer(data, at) },
                onError = { msg -> main.post { if (running && myGen == rideGen) failRide("Video encoder: $msg") } }
            )
            enc = e
            e.start(frameRateHint = baseFps, bitrate = baseBitrate)
            encoder = e

            var irLocal: ImageReader? = null
            if (h != null) {
                val ir = ImageReader.newInstance(
                    VW, VH, PixelFormat.RGBA_8888, 3,
                    HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
                )
                irLocal = ir
                rr = ir
                reader = ir
                val id = h.createDisplay(ir.surface, VW, VH, VDPI, settings.streamMode.displayHz)
                if (id < 0) throw IllegalStateException("Couldn't create the hidden display")
                displayId = id
            }

            renderActive = true
            val readerForLoop = irLocal
            val t = Thread({ renderLoop(e, readerForLoop, myGen) }, "ride-render").apply { isDaemon = true }
            rt = t
            renderThread = t
            t.start()

            // The encoder and renderer are ready before the link can ask for the first keyframe.
            dl.start()
            runMonitor(h, simulator)
        } catch (t: Throwable) {
            Log.e(TAG, "engine", t)
            val msg = t.message ?: t.javaClass.simpleName
            // Capture this now: the finally block below clears `running` before main handles the post.
            // A throw caused by an intentional stop is not reported as a failure.
            val report = running && !Thread.currentThread().isInterrupted
            main.post { if (report && myGen == rideGen && !finished) failRide(msg) }
        } finally {
            val current = myGen == rideGen
            if (current) {
                renderActive = false
                val r = rt
                if (r != null && r !== Thread.currentThread()) {
                    r.interrupt()
                    runCatching { r.join(900) }
                }
                renderThread = null
                renderer.releaseVideo()
                releaseWallpaperDecoder()
                running = false
            } else {
                // A newer ride owns the service now: only stop our own renderer thread.
                val r = rt
                if (r != null && r !== Thread.currentThread()) r.interrupt()
            }
            runCatching { l?.stop() }
            runCatching { enc?.release() }
            runCatching { sender?.stop() }
            if (current) {
                // Only clear fields that still point at our objects. `reader` stays set: it is the
                // hidden display's output surface, so teardown closes it only after the helper has
                // released the display (closing the surface first leaves SurfaceFlinger composing
                // the virtual display into an abandoned buffer queue).
                if (link === l) link = null
                if (encoder === enc) encoder = null
                if (rtpSender === sender) rtpSender = null
                videoRtp = null
                main.post { if (myGen == rideGen) finishRide() }
            } else {
                // A newer ride owns the service fields; our reader is not referenced anywhere else.
                runCatching { rr?.close() }
            }
        }
    }

    // ------------------------------------------------------------------ render

    private fun renderLoop(enc: DashEncoder, readerRef: ImageReader?, myGen: Int) {
        val surface = enc.surface
        if (surface == null) {
            if (running && myGen == rideGen) reportRenderFailure(IllegalStateException("Encoder surface not ready"), myGen)
            return
        }
        var held: Image? = null
        var heldBmp: Bitmap? = null
        var lastPreviewAt = 0L
        var lastDumpCheck = 0L
        var lastLiveCheck = 0L
        var northUpStreak = 0
        var readerNote = ""
        // Render-thread helpers for reading pixels out of the hidden display's frames. Reused every
        // frame so the steady state allocates nothing for the compass check or the phone preview.
        val framePixels = FramePixels()
        val compassPx = IntArray(COMPASS_SCAN_W * COMPASS_SCAN_H)
        var cropPx: IntArray? = null
        var cropSrcBmp: Bitmap? = null
        try {
            while (renderActive && running && !Thread.currentThread().isInterrupted) {
                val t0 = SystemClock.elapsedRealtime()
                val navMode = mapsOnDash && CompanionBus.nav.value.active

                if (readerRef != null) {
                    var img: Image? = null
                    var readErr: Throwable? = null
                    try {
                        img = readerRef.acquireLatestImage()
                    } catch (t: Throwable) {
                        readErr = t
                    }
                    if (img == null) {
                        // No new frame simply means the hidden display has not repainted since the last one.
                        if (readErr != null) {
                            val note = "reader: ${readErr.javaClass.simpleName}: ${readErr.message}"
                            if (note != readerNote) {
                                readerNote = note
                                Log.w(TAG, note)
                            }
                        }
                    } else {
                        val hb = img.hardwareBuffer
                        val bmp = if (hb != null) runCatching { Bitmap.wrapHardwareBuffer(hb, null) }.getOrNull() else null
                        runCatching { hb?.close() }
                        if (bmp != null) {
                            if (readerNote != "ok") {
                                readerNote = "ok"
                                Log.i(TAG, "reader: hidden frame ${img.width}x${img.height}")
                            }
                            runCatching { held?.close() }
                            held = img
                            heldBmp = bmp
                            // Only a genuinely new Image (never the held/reused bitmap) reports a
                            // frame; Image.timestamp is CLOCK_MONOTONIC ns, mapped to elapsedRealtime.
                            mapFreshness.onFrame(
                                mapFrameElapsedMs(
                                    img.timestamp,
                                    SystemClock.elapsedRealtimeNanos(),
                                    System.nanoTime()
                                )
                            )
                        } else {
                            runCatching { img.close() }
                            val note = "reader: wrap failed (hb=${hb != null})"
                            if (note != readerNote) {
                                readerNote = note
                                Log.w(TAG, note)
                            }
                        }
                    }
                }

                // Debug builds only: adb can ask for one full 2400x1140 hidden-display frame (for
                // checking crop geometry and what Maps actually draws). Triggered by a flag file.
                if (BuildConfig.DEBUG && heldBmp != null && t0 - lastDumpCheck > 1000) {
                    lastDumpCheck = t0
                    val dir = getExternalFilesDir(null)
                    val flag = dir?.let { java.io.File(it, "dump-frame.flag") }
                    if (flag != null && flag.exists()) {
                        runCatching {
                            flag.delete()
                            val full = heldBmp.copy(Bitmap.Config.ARGB_8888, false)
                            if (full != null) {
                                java.io.File(dir, "hidden-frame.png").outputStream().use {
                                    full.compress(Bitmap.CompressFormat.PNG, 100, it)
                                }
                                full.recycle()
                                Log.i(TAG, "hidden frame dumped")
                            }
                        }
                    }
                }

                // Stick down (0x15): the rider asked to re-centre / return to the live view. Check the
                // hidden frame right away and tap Maps' compass only if it really shows 2D north-up.
                if (navMode && heldBmp != null && recentreRequest) {
                    if (t0 - mapsOnDashAt > 1200) {
                        recentreRequest = false
                        if (compassShowsNorthUp(heldBmp, held, framePixels, compassPx)) {
                            if (!liveViewTapRequest) {
                                northUpStreak = 0
                                liveViewTapRequest = true
                                Log.i(TAG, "recentre: Maps is in 2D north-up; asking helper to tap compass")
                            }
                        } else {
                            Log.i(TAG, "recentre: Maps is already in 3D heading-up live view")
                        }
                    }
                } else if (!navMode) {
                    recentreRequest = false
                }

                // Live view watchdog: Google Maps normally opens navigation in 3D heading-up guidance,
                // but it can slip into its 2D north-up / route-overview view (compass shows "N").
                // Notice that on the hidden frame and ask the helper to tap the compass button back.
                // Skipped while Maps settles after take-over, after our own tap, and for a few seconds
                // after a pinch zoom (the fingers can cover the compass or the map is mid-gesture).
                if (navMode && heldBmp != null && AppSettings.current.liveView) {
                    if (t0 - lastLiveCheck >= 1200) {
                        lastLiveCheck = t0
                        if (t0 - mapsOnDashAt > 3500 && t0 - liveViewTapAt > 4500 && t0 - lastZoomAt > 5000) {
                            if (compassShowsNorthUp(heldBmp, held, framePixels, compassPx)) {
                                northUpStreak++
                                if (northUpStreak >= 2 && !liveViewTapRequest) {
                                    northUpStreak = 0
                                    liveViewTapRequest = true
                                    Log.i(TAG, "live view: Maps is north-up/2D; asking helper to tap compass")
                                }
                            } else {
                                northUpStreak = 0
                            }
                        } else {
                            northUpStreak = 0
                        }
                    }
                } else {
                    northUpStreak = 0
                }

                val mapsBmp = if (navMode) heldBmp else null
                val state = buildFrameState(mapsBmp, navMode)
                var canvas: Canvas? = null
                try {
                    canvas = surface.lockHardwareCanvas()
                } catch (e: Exception) {
                    Log.w(TAG, "lockHardwareCanvas: ${e.message}")
                }
                if (canvas != null) {
                    try {
                        renderer.draw(canvas, state)
                    } catch (e: Exception) {
                        Log.w(TAG, "draw: ${e.message}")
                    } finally {
                        runCatching { surface.unlockCanvasAndPost(canvas) }
                    }
                }

                val now = SystemClock.elapsedRealtime()
                if (RideSession.uiVisible.get() && now - lastPreviewAt >= 800) {
                    lastPreviewAt = now
                    var pst = state
                    var temp: Bitmap? = null
                    if (state.navigating && mapsBmp != null) {
                        // Preferred: read just the 789x450 supersampled crop from the frame's
                        // CPU-mapped plane into reusable buffers (no 2400x1140 GPU readback, no
                        // per-preview garbage), then let the renderer downscale it to the 526x300
                        // preview exactly as the stream does. Only runs for the ~1.25 Hz preview.
                        val px = cropPx ?: IntArray(CROP_W * CROP_H).also { cropPx = it }
                        if (cropSrcBmp == null) {
                            cropSrcBmp = runCatching { createBitmap(CROP_W, CROP_H, Bitmap.Config.ARGB_8888) }.getOrNull()
                        }
                        val sb = cropSrcBmp
                        if (sb != null && framePixels.read(mapsBmp, held, CROP.left, CROP.top, CROP_W, CROP_H, px)) {
                            sb.setPixels(px, 0, CROP_W, 0, 0, CROP_W, CROP_H)
                            pst = state.copy(mapsFrame = sb, mapsSrc = CROP_LOCAL)
                        } else {
                            // Fallback: full software copy of the hardware frame, as before.
                            val copy = runCatching { mapsBmp.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull()
                            if (copy != null) {
                                temp = copy
                                pst = state.copy(mapsFrame = copy)
                            } else {
                                pst = state.copy(mapsFrame = null)
                            }
                        }
                    }
                    publishPreview(pst, temp)
                }

                val target = renderFps.coerceIn(2, 6)
                val budget = 1000L / target
                val spent = SystemClock.elapsedRealtime() - t0
                if (spent < budget) SystemClock.sleep(budget - spent)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "render loop ended: ${t.message}")
            // A dead render loop would otherwise leave the ride looking live with no frames.
            if (running && renderActive && myGen == rideGen && !Thread.currentThread().isInterrupted) {
                reportRenderFailure(t, myGen)
            }
        } finally {
            runCatching { held?.close() }
            runCatching { cropSrcBmp?.recycle() }
        }
    }

    private fun reportRenderFailure(t: Throwable, gen: Int) {
        val msg = t.message ?: t.javaClass.simpleName
        Log.e(TAG, "render pipeline failed: $msg", t)
        main.post { if (running && gen == rideGen) failRide("Display pipeline stopped: $msg") }
    }

    /**
     * Render-thread pixel reader for the hidden display's frames. Frames arrive as hardware
     * bitmaps (wrapped HardwareBuffers): neither pixel reads nor software canvases can touch them,
     * so the only built-in way to get pixels is a full 2400x1140 GPU readback (`Bitmap.copy`). The
     * same frame's Image also exposes a CPU-mapped RGBA_8888 plane; when the device lets us read
     * it, [read] pulls just the requested window from there, allocation-free. A one-time probe
     * compares the plane with one reference copy to rule out other layouts or R/B order, and any
     * failure simply takes the old copy path, so behaviour stays correct on every device.
     */
    private class FramePixels {
        /** 0 = not probed yet, 1 = plane is R,G,B,A, 2 = plane is B,G,R,A, -1 = copy only. */
        private var mode = 0
        private var rowBytes = ByteArray(0)

        /** Fills [dst] (row-major) with the ARGB pixels of the [w]x[h] window at ([x0], [y0]). */
        fun read(frame: Bitmap, img: Image?, x0: Int, y0: Int, w: Int, h: Int, dst: IntArray): Boolean {
            if (w <= 0 || h <= 0 || dst.size < w * h) return false
            if (mode > 0 && readPlane(img, x0, y0, w, h, dst)) return true
            val sw = runCatching { frame.copy(Bitmap.Config.ARGB_8888, false) }.getOrNull() ?: return false
            try {
                if (mode == 0 && img != null) {
                    mode = probe(img, sw)
                    when (mode) {
                        1, 2 -> {
                            Log.i(TAG, "frame pixels: reading Image plane (${if (mode == 1) "RGBA" else "BGRA"}); no frame copies")
                            if (readPlane(img, x0, y0, w, h, dst)) return true
                        }
                        -1 -> Log.i(TAG, "frame pixels: Image plane not readable; using software frame copies")
                        else -> Unit // grey/black frame can't tell byte orders apart; probe again next time
                    }
                }
                if (x0 < 0 || y0 < 0 || x0 + w > sw.width || y0 + h > sw.height) return false
                sw.getPixels(dst, 0, w, x0, y0, w, h)
                return true
            } catch (t: Throwable) {
                return false
            } finally {
                sw.recycle()
            }
        }

        /** Copies the window out of the frame's plane bytes; false when the plane can't be read. */
        private fun readPlane(img: Image?, x0: Int, y0: Int, w: Int, h: Int, dst: IntArray): Boolean {
            if (img == null) return false
            val plane = runCatching { img.planes[0] }.getOrNull() ?: return false
            val buf = plane.buffer ?: return false
            val rowStride = plane.rowStride
            if (plane.pixelStride != 4 || rowStride < w * 4) return false
            val rowLen = w * 4
            if (rowBytes.size < rowLen) rowBytes = ByteArray(rowLen)
            val rb = rowBytes
            val swap = mode == 2
            return try {
                var o = 0
                for (y in 0 until h) {
                    val off = (y0 + y) * rowStride + x0 * 4
                    if (off < 0 || off + rowLen > buf.limit()) return false
                    buf.position(off)
                    buf.get(rb, 0, rowLen)
                    var i = 0
                    for (x in 0 until w) {
                        val b0 = rb[i].toInt() and 0xFF
                        val b1 = rb[i + 1].toInt() and 0xFF
                        val b2 = rb[i + 2].toInt() and 0xFF
                        val a = rb[i + 3].toInt() and 0xFF
                        dst[o++] = if (swap) (a shl 24) or (b2 shl 16) or (b1 shl 8) or b0
                                   else (a shl 24) or (b0 shl 16) or (b1 shl 8) or b2
                        i += 4
                    }
                }
                true
            } catch (t: Throwable) {
                false
            }
        }

        /**
         * One-time check of the plane layout against a software copy: returns 1 for R,G,B,A byte
         * order, 2 for B,G,R,A, -1 when the plane can't be read at all, 0 when every sample was
         * neutral grey (which can't tell the two byte orders apart, so the next frame re-probes).
         */
        private fun probe(img: Image, sw: Bitmap): Int {
            val plane = runCatching { img.planes[0] }.getOrNull() ?: return -1
            val buf = plane.buffer ?: return -1
            val rowStride = plane.rowStride
            if (plane.pixelStride != 4 || rowStride < sw.width * 4) return -1
            var rgba = true
            var bgra = true
            for (j in 0 until 6) {
                for (i in 0 until 6) {
                    val x = ((i * 2 + 1) * sw.width) / 12
                    val y = ((j * 2 + 1) * sw.height) / 12
                    val off = y * rowStride + x * 4
                    if (off < 0 || off + 4 > buf.limit()) return -1
                    val b0 = buf.get(off).toInt() and 0xFF
                    val b1 = buf.get(off + 1).toInt() and 0xFF
                    val b2 = buf.get(off + 2).toInt() and 0xFF
                    val a = buf.get(off + 3).toInt() and 0xFF
                    val ref = sw[x, y]
                    if (((a shl 24) or (b0 shl 16) or (b1 shl 8) or b2) != ref) rgba = false
                    if (((a shl 24) or (b2 shl 16) or (b1 shl 8) or b0) != ref) bgra = false
                }
            }
            return when {
                rgba && bgra -> 0
                rgba -> 1
                bgra -> 2
                else -> -1
            }
        }
    }

    /**
     * True when the hidden display's compass button shows Google Maps' north-up "N" instead of the
     * heading-up needle. Only fires when the white button disc is really there, so a black or
     * mid-transition frame is never mistaken for 2D.
     */
    private fun compassShowsNorthUp(frame: Bitmap, img: Image?, pixels: FramePixels, px: IntArray): Boolean {
        if (!pixels.read(frame, img, ProjectionGeometry.COMPASS_SCAN_X, ProjectionGeometry.COMPASS_SCAN_Y, COMPASS_SCAN_W, COMPASS_SCAN_H, px)) return false
        // Confirm the compass button is drawn: a few points just inside its rim should be white.
        var white = 0
        for (i in COMPASS_RIM_TILE.indices step 2) {
            val c = px[COMPASS_RIM_TILE[i + 1] * COMPASS_SCAN_W + COMPASS_RIM_TILE[i]]
            val r = (c shr 16) and 0xFF
            val g = (c shr 8) and 0xFF
            val b = c and 0xFF
            val mx = maxOf(r, g, b)
            val mn = minOf(r, g, b)
            if (mx - mn < 26 && (r * 3 + g * 6 + b) / 10 > 220) white++
        }
        if (white < 4) return false
        // North-up draws a dark neutral "N" in the lower half of the disc (heading-up shows only
        // the red/grey needle, which is either coloured or lighter than this threshold). The scan
        // region and the count are the old 1600x760 values scaled with the 1.5x display.
        var dark = 0
        for (y in ProjectionGeometry.COMPASS_N_TOP..ProjectionGeometry.COMPASS_N_BOTTOM) {
            val row = y * COMPASS_SCAN_W
            for (x in ProjectionGeometry.COMPASS_N_LEFT..ProjectionGeometry.COMPASS_N_RIGHT) {
                val c = px[row + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val mx = maxOf(r, g, b)
                val mn = minOf(r, g, b)
                if (mx - mn < 35 && (r * 3 + g * 6 + b) / 10 < 140) dark++
            }
        }
        return dark >= ProjectionGeometry.COMPASS_DARK_N
    }

    /**
     * Renders one software frame for the phone's live preview and hands it to the UI. [temp] is
     * the temporary full-frame copy the fallback path references from [st]; it is recycled once
     * the preview has been drawn.
     */
    /**
     * Publishes the phone-side preview (about 1.25 Hz). When a live backdrop is active (a theme
     * film, or the rider's own photo slideshow / video wallpaper in Full mode with motion on) the
     * preview bitmap carries only the clock/media/status overlay on a transparent canvas and
     * [RideSession.previewLiveBackdrop] tells the UI to play that backdrop underneath; the phone
     * preview moves just like the dash stream.
     */
    private fun publishPreview(st: DashRenderer.FrameState, temp: Bitmap?) {
        try {
            val bmp = createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val customLive = WallpaperPlayback.livePreview(
                wpItems, st.liveWallpaper, st.mode, st.nowPlaying, st.navigating
            )
            val themeLive = ThemeVideo.supports(st.theme.id) &&
                st.liveWallpaper && st.mode == DashMode.FULL && st.wallpaper == null &&
                !st.nowPlaying && !st.navigating
            val liveBackdrop = customLive || themeLive
            try {
                if (liveBackdrop) {
                    renderer.draw(Canvas(bmp), st.copy(liveWallpaper = false, transparentBackground = true))
                } else {
                    renderer.draw(Canvas(bmp), st)
                }
            } catch (e: Exception) {
                bmp.recycle()
                throw e
            }
            if (themeLive && ThemeStudioArt.supports(st.theme.id)) {
                // Keep the active studio stage decoded so the UI can compose the live FX backdrop
                // behind this overlay-only preview even after a service/process restart.
                runCatching { ThemeStudioArt.entry(st.theme.id) }
            }
            RideSession.setPreview(bmp, liveBackdrop = liveBackdrop)
        } catch (e: Exception) {
            Log.d(TAG, "preview: ${e.message}")
        } finally {
            runCatching { temp?.recycle() }
        }
    }

    private fun buildFrameState(mapsBmp: Bitmap?, navMode: Boolean): DashRenderer.FrameState {
        val s = AppSettings.current
        val nowElapsed = SystemClock.elapsedRealtime()
        val linkState = link?.state()
        val projectionOn = link?.projectionActive() == true
        val live = linkState == DashLink.State.STREAMING && projectionOn
        val label = when (linkState) {
            DashLink.State.STREAMING -> when {
                !projectionOn -> "Dash connected"
                mapsOnDash -> "Google Maps · live"
                else -> "TailGunner · live"
            }
            DashLink.State.READY -> "Dash ready"
            DashLink.State.AUTH -> "Securing link…"
            DashLink.State.CONNECTING -> "Talking to the dash…"
            DashLink.State.WIFI -> "Waiting for dash Wi-Fi…"
            DashLink.State.ERROR -> "Reconnecting…"
            DashLink.State.IDLE, null -> "Not connected"
        }
        val nav = CompanionBus.nav.value
        val media = CompanionBus.media.value
        val art = CompanionBus.albumArt.value
        // OFF_DASH is only for frames where Maps is not meant to be on the dash; while navigating
        // the dash, a down link or stale map/guidance surfaces as their specific safety state.
        val health = RideHealth.state(
            projecting = navMode,
            linkUp = linkState == DashLink.State.STREAMING && projectionOn,
            mapFreshness = mapFreshness.state(nowElapsed),
            guidanceStale = CompanionBus.guidanceStaleAt(nowElapsed)
        )
        val nowMs = System.currentTimeMillis()
        val nowPlaying = NowPlayingState.snapshot(media, art, s.albumArtOnDash, nowMs)
        // Maps and the album-art takeover cover the background, so skip decoding a custom video
        // or re-scheduling wallpapers while either is in front.
        val wp = if (navMode || nowPlaying.active) null else wallpaperVisual(s, nowElapsed)
        return DashRenderer.FrameState(
            theme = DashThemes.byId(s.themeId),
            wallpaper = wp?.bitmap,
            focusX = wp?.focusX ?: s.wallpaperFocusX,
            focusY = wp?.focusY ?: s.wallpaperFocusY,
            zoom = wp?.zoom ?: s.wallpaperZoom,
            clock24h = s.clock24h, showDate = s.showDate,
            now = nowMs,
            linkLabel = label, linkLive = live, simulator = simulatorMode,
            batteryPct = batteryPct, charging = charging,
            media = media,
            albumArt = if (AlbumArtPolicy.matches(art.trackKey, art.bitmap != null, media)) art.bitmap else null,
            nowPlaying = nowPlaying.active,
            nowPlayingStage = nowPlaying.stage,
            nowPlayingBackdrop = nowPlaying.backdrop,
            nowPlayingAccent = nowPlaying.accent,
            nowPlayingPaused = nowPlaying.paused,
            nowPlayingProgress = nowPlaying.progress,
            nowPlayingTitle = nowPlaying.caption.title,
            nowPlayingArtist = nowPlaying.caption.artist,
            nowPlayingTitleW = nowPlaying.caption.titleW,
            nowPlayingSepW = nowPlaying.caption.sepW,
            nowPlayingArtistW = nowPlaying.caption.artistW,
            call = callInfo,
            navigating = navMode,
            nav = nav,
            mapsFrame = mapsBmp,
            mapsSrc = if (mapsBmp != null) CROP else null,
            toast = if (toastText != null && nowElapsed < toastUntil) toastText else null,
            health = health,
            mode = s.dashMode,
            liveWallpaper = s.liveDashWallpaper,
            livePhase = ThemeVideo.continuousSecondsMillis(SystemClock.elapsedRealtime() - worldClockOriginMs),
            volumePill = VolumePillCore.visual(volumePill, nowMs)
        )
    }

    private val worldClockOriginMs: Long = SystemClock.elapsedRealtime()

    private data class WallpaperVisual(
        val bitmap: Bitmap,
        val focusX: Float,
        val focusY: Float,
        val zoom: Float
    )

    /**
     * Picks the wallpaper frame for this render tick. In Full mode a custom library plays as one
     * looping playlist (photos for the rider's interval, videos decoded at <= 6 fps); with motion
     * off the first entry is shown as a still. City/Minimal ignore wallpapers entirely, and an
     * empty library returns null so the theme's film or sky draws instead.
     */
    private fun wallpaperVisual(s: SettingsSnapshot, nowElapsed: Long): WallpaperVisual? {
        if (s.dashMode != DashMode.FULL) return null
        refreshWallpaperItems(nowElapsed)
        val items = wpItems
        if (items.isEmpty()) return null
        val live = s.liveDashWallpaper
        val slot = if (live) WallpaperPlayback.locate(items, nowElapsed - worldClockOriginMs, s.wallpaperIntervalSec) else null
        val item = items.getOrNull(slot?.index ?: 0) ?: return null
        if (item.kind == WallpaperKind.VIDEO && live) {
            val frame = videoFrame(item, (slot?.elapsedMs ?: 0L) / 1000f)
            if (frame != null) return WallpaperVisual(frame, 0.5f, 0.5f, 1f)
            // Decoder failure or unsupported codec: fall through to the stored poster still.
        }
        val still = stillBitmap(item) ?: return null
        val photo = item.kind == WallpaperKind.PHOTO
        return WallpaperVisual(
            still,
            if (photo) s.wallpaperFocusX else 0.5f,
            if (photo) s.wallpaperFocusY else 0.5f,
            if (photo) s.wallpaperZoom else 1f
        )
    }

    private fun refreshWallpaperItems(nowElapsed: Long) {
        if (wpIndexStamp >= 0L && wpIndexCheckedAt > 0L && nowElapsed - wpIndexCheckedAt in 0..2500L) return
        wpIndexCheckedAt = nowElapsed
        val stamp = WallpaperStore.indexStamp(applicationContext)
        if (stamp == wpIndexStamp) return
        wpIndexStamp = stamp
        val library = runCatching { WallpaperStore.library(applicationContext) }.getOrDefault(emptyList())
        wpItems = library
        val video = wpVideoId
        if (video != null && library.none { it.id == video && it.kind == WallpaperKind.VIDEO }) {
            wpVideo?.release()
            wpVideo = null
            wpVideoId = null
            wpVideoFailedId = null
        }
        val bmpId = wpBitmapId
        if (bmpId != null && library.none { it.id == bmpId }) {
            wpBitmap = null
            wpBitmapId = null
        }
    }

    private fun stillBitmap(item: WallpaperItem): Bitmap? {
        if (wpBitmapId == item.id && wpBitmap != null) return wpBitmap
        val f = WallpaperStore.stillFile(applicationContext, item)
        if (!f.exists()) return null
        val bmp = runCatching { android.graphics.BitmapFactory.decodeFile(f.absolutePath) }.getOrNull() ?: return null
        wpBitmap = bmp
        wpBitmapId = item.id
        return bmp
    }

    private fun videoFrame(item: WallpaperItem, elapsedSeconds: Float): Bitmap? {
        if (wpVideoFailedId == item.id) return null
        var decoder = wpVideo
        if (decoder == null || wpVideoId != item.id) {
            decoder?.release()
            val file = WallpaperStore.fileFor(applicationContext, item)
            if (!file.exists()) {
                wpVideoFailedId = item.id
                return null
            }
            decoder = DashVideoDecoder(
                DashVideoDecoder.VideoSource.File(file.absolutePath),
                tag = TAG
            )
            wpVideo = decoder
            wpVideoId = item.id
            wpVideoFailedId = null
        }
        val frame = decoder.frameAt(elapsedSeconds)
        if (frame == null) {
            wpVideoFailedId = item.id
            Log.w(TAG, "custom wallpaper video decode failed for ${item.id}; using its poster")
        }
        return frame
    }

    private fun releaseWallpaperDecoder() {
        wpVideo?.release()
        wpVideo = null
        wpVideoId = null
        wpVideoFailedId = null
    }

    private fun resetWallpaperRuntime() {
        releaseWallpaperDecoder()
        wpItems = emptyList()
        wpIndexStamp = -1L
        wpIndexCheckedAt = 0L
        wpBitmap = null
        wpBitmapId = null
    }

    // ------------------------------------------------------------------ monitor loop

    private fun runMonitor(h: IDashPrivileged?, simulator: Boolean) {
        var lastBattery = 0L
        var lastMediaPoll = 0L
        var lastThermal = 0L
        var lastStats = 0L
        var lastAckWindow = 0L
        var lastNotif = 0L
        var lastMapsCheck = 0L
        var windowSent = 0L
        var windowAck = 0L
        var lastBytes = 0L
        var measured = 0

        // If a previous ride/helper was killed while the phone's night mode was changed, put the
        // rider's original value back before this ride touches anything.
        if (h != null) settlePendingNightMode(h)
        // Maps is left alone until the rider opens it on the phone; syncMaps() watches for that.

        while (running && !Thread.currentThread().isInterrupted) {
            val now = SystemClock.elapsedRealtime()

            if (now - lastBattery >= 2000) {
                lastBattery = now
                refreshBattery()
            }
            // MediaSessionManager.getActiveSessions() is a binder call; controller callbacks push
            // changes immediately, so a slower safety-net poll is enough.
            if (now - lastMediaPoll >= 1500) {
                lastMediaPoll = now
                mediaCenter?.refresh()
            }
            syncMedia()
            syncCalls()
            link?.setGps(if (hasLocationPermission()) gpsFix && now - lastLocationAt < 15_000 else true, heading)
            // Real outside temperature for the heartbeat: non-blocking tick (background fetch when
            // due) and push the current reading; falls back to the saved value or 28 °C.
            val weather = ambientWeather
            if (weather != null) {
                weather.tick(lastLat, lastLng)
                link?.setAmbientTemp(weather.tempC)
            }

            if (h != null && now - lastMapsCheck >= 500) {
                lastMapsCheck = now
                syncMaps(h)
                syncDashTheme(h)
                // Live view watchdog request from the render thread: tap Maps' compass button on the
                // hidden display. Runs here, off the render loop, so the stream does not stall.
                if (liveViewTapRequest) {
                    liveViewTapRequest = false
                    liveViewTapAt = now
                    val ok = runCatching { h.tap(displayId, COMPASS_X, COMPASS_Y) }.getOrDefault(false)
                    if (ok) {
                        expectMapRedraw()
                        Log.i(TAG, "live view: compass tapped on display $displayId -> back to 3D heading-up")
                    } else {
                        Log.w(TAG, "live view: compass tap failed")
                    }
                }
            }
            if (now - lastThermal >= 2000) {
                lastThermal = now
                applyThermal()
            }

            val rtp = videoRtp
            val l = link
            if (rtp != null && l != null && now - lastStats >= 1000) {
                if (lastStats > 0) {
                    val dt = (now - lastStats) / 1000.0
                    if (dt > 0.2) {
                        val db = rtp.bytes.get() - lastBytes
                        measured = (db * 8 / dt / 1000).toInt().coerceAtLeast(0)
                    }
                }
                lastBytes = rtp.bytes.get()
                lastStats = now

                if (now - lastAckWindow >= 6000) {
                    val sent = rtp.frames.get()
                    val acked = l.acksKey + l.acksFrame
                    val ds = sent - windowSent
                    val da = acked - windowAck
                    if (lastAckWindow > 0 && ds >= 6 && l.streaming()) {
                        val ratio = da.toDouble() / ds
                        ackPenalty = if (ratio < 0.70) 1 else 0
                    }
                    windowSent = sent
                    windowAck = acked
                    lastAckWindow = now
                }
                publishStats(rtp, l, measured)
            }

            maybeAutoLock(now)

            if (now - lastNotif >= 1500) {
                lastNotif = now
                updateNotification()
            }
            SystemClock.sleep(500)
        }
    }

    private fun publishStats(rtp: VideoRtp, l: DashLink, measured: Int) {
        val weather = ambientWeather
        RideSession.update {
            it.copy(
                running = true,
                fps = renderFps,
                bitrateKbps = currentBitrate / 1000,
                measuredKbps = measured,
                thermalC = batteryTempC,
                thermalLevel = thermalLevel,
                outsideC = weather?.tempC ?: AmbientWeatherCore.FALLBACK_C,
                outsideSource = weather?.source ?: AmbientWeatherCore.SOURCE_FALLBACK,
                outsideUpdatedAtMs = weather?.fetchedAtMs ?: 0L,
                // Frames actually transmitted to the dash (0 until the link is streaming), not the
                // encoder's local frame count.
                framesSent = l.rtpFramesSent.get(),
                dashKeyAcks = l.acksKey,
                dashFrameAcks = l.acksFrame,
                streaming = l.streaming(),
                projectionActive = l.projectionActive(),
                mapsOnDash = mapsOnDash,
                locked = panelOff,
                phase = phaseText
            )
        }
    }

    private fun refreshBattery() {
        runCatching {
            val b = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            if (b != null) {
                val level = b.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = b.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
                if (level >= 0) batteryPct = (level * 100 / scale).coerceIn(0, 100)
                charging = b.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
                batteryTempC = b.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) / 10f
                link?.setBattery(batteryPct, charging)
            }
        }
    }

    private fun applyThermal() {
        val settings = AppSettings.current
        val temp = batteryTempC
        var level = "Cool"
        var fps = baseFps
        var bitrate = baseBitrate
        if (settings.adaptiveThermal) {
            when {
                temp >= 46f -> {
                    level = "Hot"; fps = minOf(baseFps, 3); bitrate = minOf(baseBitrate, 130_000)
                }
                temp >= 42f -> {
                    level = "Warm"; fps = minOf(baseFps, 4); bitrate = minOf(baseBitrate, 170_000)
                }
                temp >= 38f -> {
                    level = "Mild"; fps = minOf(baseFps, 5); bitrate = (baseBitrate * 0.8).toInt()
                }
            }
        }
        val effFps = (fps - ackPenalty).coerceIn(2, 6)
        if (effFps != renderFps) renderFps = effFps
        if (bitrate != currentBitrate) {
            currentBitrate = bitrate
            encoder?.setBitrate(bitrate)
        }
        thermalLevel = level
    }

    // ================================================================== link callbacks

    private fun onLinkState(state: DashLink.State, detail: String) {
        val l = link
        val streaming = state == DashLink.State.STREAMING
        RideSession.update {
            it.copy(
                linkState = state.name, linkDetail = detail, streaming = streaming,
                projectionActive = streaming && (l?.projectionActive() == true),
                detail = detail, phase = phaseText
            )
        }
        when (state) {
            DashLink.State.STREAMING -> {
                // Wait for a fresh IDR before anything else is queued for the dash.
                videoRtp?.waitForKeyframe()
                rtpSender?.clear()
                encoder?.requestKeyframe()
                setPhase("On the dash")
                if (autoLockAt == 0L) {
                    autoLockAt = SystemClock.elapsedRealtime() + AppSettings.current.rideLockDelaySec * 1000L
                }
            }
            DashLink.State.READY -> setPhase("Dash ready")
            DashLink.State.AUTH, DashLink.State.CONNECTING -> setPhase("Connecting to the dash")
            DashLink.State.WIFI -> setPhase("Waiting for the dash Wi-Fi")
            DashLink.State.ERROR -> setPhase("Link problem — retrying")
            DashLink.State.IDLE -> if (running) setPhase("Waiting for the dash")
        }
        updateNotification()
    }

    private fun setPhase(text: String) {
        phaseText = text
        RideSession.update { it.copy(phase = text) }
    }

    /** Runs a short control action on the single control thread (stick keys, helper calls, volume). */
    private fun onControlThread(block: () -> Unit) {
        val ex = controlExecutor ?: return
        if (ex.isShutdown) return
        runCatching { ex.execute { if (running) block() } }
    }

    /** Stick codes arrive on the link's receive thread (or main for debug hooks); serialise them. */
    private fun dispatchButton(code: Int) {
        if (!running) return
        onControlThread { if (running) handleButton(code) }
    }

    private fun navFields(): DashMessages.NavFields {
        val nav = CompanionBus.nav.value
        val nowElapsed = SystemClock.elapsedRealtime()
        val linkState = link?.state()
        // A route card must never assert guidance the screen has already declared unsafe.
        val health = RideHealth.state(
            projecting = mapsOnDash && nav.active,
            linkUp = linkState == DashLink.State.STREAMING && link?.projectionActive() == true,
            mapFreshness = mapFreshness.state(nowElapsed),
            guidanceStale = CompanionBus.guidanceStaleAt(nowElapsed)
        )
        // navFields() is called from the link's session thread only; keep one formatter and follow
        // the phone's current time zone.
        return buildNavFieldsFor(nav, health, mapsOnDash, System.currentTimeMillis(), etaFormat)
    }

    /** Maps was just asked to redraw (take-over/resume, zoom or compass); wait for a new frame. */
    private fun expectMapRedraw() {
        mapFreshness.expect(SystemClock.elapsedRealtime())
    }

    // ================================================================== Google Maps hand-off

    /**
     * All Maps hand-off work (take-over, give-back) runs on one dedicated executor thread. The
     * monitor loop only schedules it, and [movingMaps] keeps a second hand-off from being queued
     * while one is in flight, so a stick "exit" can never race a monitor take-over.
     */
    private fun scheduleMapsMove(action: () -> Unit) {
        if (movingMaps) return
        val ex = mapsExecutor ?: return
        if (ex.isShutdown) return
        movingMaps = true
        val accepted = runCatching {
            ex.execute {
                try {
                    if (running) action()
                } catch (t: Throwable) {
                    Log.w(TAG, "maps hand-off: ${t.message}")
                } finally {
                    movingMaps = false
                }
            }
        }.isSuccess
        if (!accepted) movingMaps = false
    }

    /**
     * Makes sure Google Maps' "Traffic" and "Raised buildings" layers are on, but only on a Maps
     * window the rider already has in front on the phone: the helper never launches Maps. The
     * check runs on the maps executor, off the render and monitor loops. If navigation is already
     * running when it gets its turn, Maps has no Layers menu to use, so it is left alone. Never
     * blocks or fails the ride.
     */
    private fun prepareMapsLayers(h: IDashPrivileged) {
        if (!running) return
        if (CompanionBus.nav.value.active) {
            Log.i(TAG, "maps layers: navigation is already running; leaving Google Maps unchanged")
            return
        }
        // Only the rider-enabled Maps Layers accessibility shortcut may touch Maps' UI. Without
        // it the app leaves Google Maps completely alone: no coordinate taps on a screen the
        // rider is using, and never opening Maps. The Live view note explains the manual toggle.
        val shortcut = MapsLayersAccessibilityService.automationBinder()
        if (shortcut == null) {
            Log.i(TAG, "maps layers: shortcut is off; leaving Google Maps untouched")
            layersCheckDone = true
            return
        }
        runCatching { h.setLayersAutomation(shortcut) }
            .onFailure { Log.w(TAG, "maps layers: could not register accessibility shortcut: ${it.message}") }
        val r = runCatching { h.ensureMapsLayers() }.getOrElse { "error: ${it.message}" }
        if (r.startsWith("error")) Log.w(TAG, "maps layers: $r") else Log.i(TAG, "maps layers: $r")
        // "not in front" means the rider left Maps before the check started: try again next time
        // they open it. Any other answer (including "not browsing") is final for this ride.
        if (r != "not in front" && r != "cancelled" && r != "busy") layersCheckDone = true
    }

    private fun syncMaps(h: IDashPrivileged) {
        if (movingMaps) return
        val nav = CompanionBus.nav.value
        val now = SystemClock.elapsedRealtime()

        // A navigation notification that becomes active during the ride (after the settle
        // window) is a navigation the rider started themselves; arm projection even if they
        // locked the screen before the foreground probe below could see Maps. A notification
        // already active at Start ride, or delivered as the listener connects, never counts.
        if (monitorStartedAt == 0L) {
            monitorStartedAt = now
            navActivePrev = nav.active
        } else {
            if (!riderOpenedMaps &&
                MapsHandoff.freshNavArmsProjection(nav.active, navActivePrev, now - monitorStartedAt)
            ) {
                riderOpenedMaps = true
                Log.i(TAG, "maps hand-off: navigation started during the ride; auto-projection armed")
            }
            navActivePrev = nav.active
        }

        // Rider-opened gate: automatic projection arms only after Google Maps has been seen in the
        // phone's foreground during this ride, and the Layers check runs only on that already-open
        // window. Until both are settled this polls the helper slowly (2 s) while the screen is on;
        // afterwards, or with the screen off, it stops. So a ride with Maps on the dash, Maps
        // untouched, or Ride Lock holding the panel off does no repeated Maps probing.
        val interactive = runCatching { getSystemService(PowerManager::class.java).isInteractive }.getOrDefault(true)
        if (!simulatorMode && !mapsOnDash && interactive && (!riderOpenedMaps || !layersCheckDone) &&
            now - lastPhoneMapsProbe >= MapsHandoff.PHONE_PROBE_INTERVAL_MS
        ) {
            lastPhoneMapsProbe = now
            val foreground = runCatching { h.mapsOnPhoneForeground() }.getOrDefault(false)
            if (foreground) {
                if (!riderOpenedMaps) {
                    riderOpenedMaps = true
                    Log.i(TAG, "maps hand-off: rider opened Google Maps on the phone; auto-projection armed")
                }
                if (MapsHandoff.mayCheckLayers(foreground, nav.active, mapsOnDash, layersCheckDone)) {
                    scheduleMapsMove { prepareMapsLayers(h) }
                }
            }
        }

        if (nav.active) {
            navSeenActive = true
            navInactiveSince = 0L
        } else if (navInactiveSince == 0L) {
            navInactiveSince = now
        }
        if (!nav.active && MapsHandoff.giveBackDue(navInactiveSince, now)) {
            // Guidance has really gone away (not just a re-post blip): release the manual-return
            // latch and start the next navigation with a fresh retry budget.
            manualReturn = false
            if (navSeenActive) {
                navSeenActive = false
                mapsMoveFailures = 0
                mapsRetryAt = 0L
            }
        }
        when {
            nav.active && !mapsOnDash -> {
                val mayProject = MapsHandoff.mayProject(
                    autoProject = AppSettings.current.autoProject,
                    manualProject = manualProject,
                    manualReturn = manualReturn,
                    riderOpenedMaps = riderOpenedMaps
                )
                if (!mayProject) return
                if (!MapsHandoff.autoRetriesLeft(mapsMoveFailures)) return
                if (now < mapsRetryAt) return
                if (now - lastMapsProbe < 1200) return
                lastMapsProbe = now
                scheduleMapsMove { takeOver(h) }
            }
            mapsOnDash && manualReturn -> {
                scheduleMapsMove { giveBack(h) }
            }
            mapsOnDash && !nav.active -> {
                // Maps briefly drops and re-posts its live-guidance notification while rerouting or
                // when its screen state changes. Wait out a short gap before handing Maps back to
                // the phone, otherwise the phone and dash flip between Maps and the app.
                if (MapsHandoff.giveBackDue(navInactiveSince, now)) {
                    scheduleMapsMove { giveBack(h) }
                }
            }
            mapsOnDash && now - lastTaskCheck > MapsHandoff.TASK_CHECK_INTERVAL_MS -> {
                lastTaskCheck = now
                val task = mapsTask(h)
                if (task != null && task.second != displayId) {
                    Log.i(TAG, "Maps is no longer on the hidden display (task ${task.first} on display ${task.second})")
                    mapsOnDash = false
                    mapsOnDashAt = 0L
                    mapFreshness.invalidate()
                    liveViewTapRequest = false
                    setPhase(if (link?.streaming() == true) "On the dash" else "Waiting for the dash")
                    encoder?.requestKeyframe()
                    // Pause briefly before retrying so a just-moved task cannot flash the dash
                    // between the theme home and the map on consecutive monitor ticks.
                    mapsRetryAt = now + 1500
                }
            }
        }
    }

    /**
     * Makes the phone's night mode (and with it Google Maps' app / browsing theme, when Maps is on
     * "Same as device theme") follow the dash's theme while riding.
     *
     * The dash reports only its theme setting in `03 05`: Dark (AA) or Auto (55). For Dark the
     * phone's system night mode goes on. For Auto it follows the sun where the rider is (night once
     * the sun is below -0.833°), falling back to the time zone's meridian before the first GPS fix.
     *
     * Tested on the phone: Google Maps' *navigation* colours do NOT follow the phone's night mode.
     * They follow Maps' own Settings → Navigation → Color scheme (Automatic = local sunset/sunrise).
     * So the pairing that matches on the bike is Dash Auto ↔ Maps Automatic, or Dash Dark ↔ Night.
     *
     * The helper remembers the rider's original ui_night_mode and puts it back on release or when
     * this sync is switched off; nothing is changed unless the dash has actually reported a theme.
     */
    private fun syncDashTheme(h: IDashPrivileged) {
        if (!AppSettings.current.mapThemeSync) {
            if (themeNightApplied != null || themeNightOriginal in 0..4 || AppSettings.pendingNightOriginal() in 0..4) {
                restoreTrackedNightMode(h)
                Log.i(TAG, "maps theme: sync is off, phone night mode restored")
            }
            return
        }
        val dash = debugDashTheme ?: link?.dashTheme ?: return
        val now = System.currentTimeMillis()
        val night = when {
            debugForceDay -> false
            dash == DashThemeSetting.DARK -> true
            // TimeZone.getOffset(long) returns the offset in milliseconds as an Int; widen it.
            else -> DayNight.isNight(now, placeOrNull(), TimeZone.getDefault().getOffset(now).toLong())
        }
        if (themeNightApplied == night) return
        if (!running) return
        // Read the rider's original setting once, before our first change, and remember it in both
        // the helper journal and app prefs so even a dead helper/app cannot leave the phone changed.
        val original = themeNightOriginal.takeIf { it in 0..4 }
            ?: AppSettings.pendingNightOriginal().takeIf { it in 0..4 }
            ?: runCatching { h.currentNightMode() }.getOrDefault(-1)
        if (original !in 0..4) {
            Log.w(TAG, "maps theme: can't read the phone's current night mode ($original); leaving it alone")
            return
        }
        if (themeNightOriginal != original) {
            themeNightOriginal = original
            AppSettings.setPendingNightOriginal(original)
        }
        val ok = runCatching { h.setNightMode(night, original) }.getOrDefault(false)
        if (!ok) {
            Log.w(TAG, "maps theme: helper could not change the phone night mode")
            return
        }
        if (!running) {
            // The ride ended while the helper call was in flight; don't leave the phone changed.
            restoreTrackedNightMode(h)
            return
        }
        themeNightApplied = night
        val why = when {
            debugForceDay -> "dash theme Auto, debug daylight override"
            dash == DashThemeSetting.DARK -> "dash theme Dark"
            night -> "dash theme Auto, after sunset here"
            else -> "dash theme Auto, daylight here"
        }
        Log.i(TAG, "maps theme: $why -> phone night mode ${if (night) "ON" else "OFF"} (original $original)")
    }

    /**
     * Puts the rider's original phone night mode back (using the value remembered in app prefs if
     * this process no longer has it in memory) and clears the pending marker once the helper accepts.
     */
    private fun restoreTrackedNightMode(h: IDashPrivileged) {
        val original = themeNightOriginal.takeIf { it in 0..4 }
            ?: AppSettings.pendingNightOriginal().takeIf { it in 0..4 }
        themeNightApplied = null
        if (original == null) {
            themeNightOriginal = -1
            return
        }
        val ok = runCatching { h.restoreNightMode(original) }.getOrDefault(false)
        if (ok) {
            AppSettings.clearPendingNightOriginal()
            themeNightOriginal = -1
            Log.i(TAG, "maps theme: phone night mode restored to $original")
        } else {
            Log.w(TAG, "maps theme: could not restore phone night mode to $original; will retry")
        }
    }

    /** A previous ride/helper may have died while the phone's night mode was changed: undo it first. */
    private fun settlePendingNightMode(h: IDashPrivileged) {
        if (AppSettings.pendingNightOriginal() !in 0..4) return
        restoreTrackedNightMode(h)
    }

    private fun placeOrNull(): DayNight.Place? {
        val lat = lastLat
        val lng = lastLng
        if (!lat.isFinite() || !lng.isFinite()) return null
        if (lat == 0.0 && lng == 0.0) return null // no real fix sits exactly on Null Island
        return DayNight.Place(lat, lng)
    }

    /** Google Maps' task id and display id, or null when the task list is unavailable or unexpected. */
    private fun mapsTask(h: IDashPrivileged): Pair<Int, Int>? {
        val t = runCatching { h.mapsTask() }.getOrDefault("").trim().split(" ").filter { it.isNotEmpty() }
        if (t.size != 2) return null
        val id = t[0].toIntOrNull() ?: return null
        val disp = t[1].toIntOrNull() ?: return null
        return id to disp
    }

    private fun takeOver(h: IDashPrivileged) {
        try {
            val task = mapsTask(h)
            if (task == null) {
                Log.i(TAG, "maps hand-off: Google Maps task is not listed; will retry")
                return
            }
            if (task.second == displayId) {
                mapsMoveFailures = 0
                mapsRetryAt = 0L
                markMapsOnDash()
                return
            }
            if (task.second != 0) {
                failMapsTakeOver("Google Maps task ${task.first} is on display ${task.second}, not the phone or $displayId")
                return
            }
            // Never bring Maps to the phone's foreground here: the rider is where they chose to be
            // (TailGunner or the launcher), and taking Maps over must not flash it on the phone.
            // Move the task as it is; resumeMaps() then starts it on the hidden display, which is
            // also what makes a task that was in the background draw there.
            if (!moveMapsTask(h, task.first, displayId)) {
                failMapsTakeOver("Google Maps task ${task.first} did not move to hidden display $displayId")
                return
            }
            mapsMoveFailures = 0
            mapsRetryAt = 0L
            markMapsOnDash()
            Log.i(TAG, "Google Maps task ${task.first} moved to hidden display $displayId")
            SystemClock.sleep(400)
            resumeMaps(h)
            encoder?.requestKeyframe()
            setPhase("Navigating on the dash")
            lastTaskCheck = SystemClock.elapsedRealtime()
        } catch (e: Exception) {
            failMapsTakeOver("takeOver: ${e.message}")
        }
    }

    /**
     * Runs `am display move-stack` through the helper and confirms the result in the task list.
     * A command that prints an error, or silently leaves the task where it was, is a failed move.
     */
    private fun moveMapsTask(h: IDashPrivileged, taskId: Int, targetDisplay: Int): Boolean {
        val r = runCatching { h.moveTask(taskId, targetDisplay) }
            .getOrElse { "error: ${it.message}" }
        if (MapsHandoff.moveFailed(r)) {
            Log.w(TAG, "maps hand-off: move-stack $taskId -> $targetDisplay said: ${r.lineSequence().firstOrNull()?.trim()?.take(120)}")
        }
        val deadline = SystemClock.elapsedRealtime() + MapsHandoff.MOVE_VERIFY_TIMEOUT_MS
        while (true) {
            SystemClock.sleep(MapsHandoff.MOVE_VERIFY_POLL_MS)
            if (!running) return false
            val t = mapsTask(h)
            if (t != null && t.first == taskId && t.second == targetDisplay) return true
            if (SystemClock.elapsedRealtime() >= deadline) return false
        }
    }

    /**
     * A failed take-over must not leave [mapsOnDash] true (the dash flashed to Maps and back) and
     * must not be retried every few seconds (each attempt holds the Maps executor for the move
     * timeout and keeps the dash cycling). Drop to the theme home and wait with growing backoff;
     * the monitor loop retries after [mapsRetryAt] while navigation guidance is still active.
     */
    private fun failMapsTakeOver(why: String) {
        mapsMoveFailures = (mapsMoveFailures + 1).coerceAtMost(MapsHandoff.MAX_AUTO_ATTEMPTS)
        val delay = MapsHandoff.retryDelayMs(mapsMoveFailures)
        mapsRetryAt = SystemClock.elapsedRealtime() + delay
        val next = if (MapsHandoff.autoRetriesLeft(mapsMoveFailures)) "next attempt in ${delay / 1000}s"
        else "automatic retries paused until navigation restarts or Project Maps now is pressed"
        Log.w(TAG, "maps hand-off: $why; $next")
        if (mapsOnDash) {
            mapsOnDash = false
            mapsOnDashAt = 0L
            mapFreshness.invalidate()
            liveViewTapRequest = false
            encoder?.requestKeyframe()
            setPhase(if (link?.streaming() == true) "On the dash" else "Waiting for the dash")
        }
    }

    private fun markMapsOnDash() {
        mapsOnDash = true
        mapsOnDashAt = SystemClock.elapsedRealtime()
        liveViewTapRequest = false
        recentreRequest = false
        // If the rider had exited navigation from the dash's own box, putting Maps on the dash
        // again re-enters navigation on the link.
        link?.resumeProjection()
        expectMapRedraw()
    }

    private fun resumeMaps(h: IDashPrivileged) {
        val ok = runCatching { h.launchMaps(displayId) }.getOrDefault(false)
        if (ok) expectMapRedraw()
    }

    private fun giveBack(h: IDashPrivileged) {
        try {
            val task = mapsTask(h)
            if (task != null && task.second == displayId) {
                var moved = moveMapsTask(h, task.first, 0)
                if (!moved && running) {
                    SystemClock.sleep(300)
                    if (running) moved = moveMapsTask(h, task.first, 0)
                }
                if (!moved) Log.w(TAG, "maps hand-off: Google Maps task ${task.first} did not move back to the phone")
            }
            mapsOnDash = false
            mapsOnDashAt = 0L
            mapsRetryAt = 0L
            mapFreshness.invalidate()
            liveViewTapRequest = false
            recentreRequest = false
            encoder?.requestKeyframe()
            setPhase(if (link?.projectionActive() == true) "On the dash" else "Waiting for the dash")
            Log.i(TAG, "Google Maps returned to the phone")
        } catch (e: Exception) {
            Log.w(TAG, "giveBack: ${e.message}")
        }
    }

    // ================================================================== calls

    private fun syncCalls() {
        val notice = CompanionBus.callNotice.value
        val now = System.currentTimeMillis()
        // A real call's notification can linger after the call ends, so trust it only briefly
        // (CallPolicy, unit-tested). Simulated calls are driven by TestCalls and stay live until
        // answered, declined or cleared. The same freshness rule applies with or without telephony.
        val phase = CallPolicy.resolvePhase(
            telephonyRegistered, telephonyCallState, telephonyAt, notice, now
        )
        if (phase == CallPhase.IDLE) {
            if (callInfo.phase != CallPhase.IDLE) {
                val prev = callInfo.phase
                callInfo = CallInfo()
                CompanionBus.call.value = callInfo
                link?.setCaller(null)
                updatePhoneScreen()
                showToast(if (prev == CallPhase.RINGING) "Call declined" else "Call ended", 2200)
            }
            return
        }
        val current = callInfo
        val startedAt = if (current.phase == CallPhase.IDLE || current.startedAt == 0L) now else current.startedAt
        val caller = notice.caller.ifBlank { "Unknown caller" }
        val updated = CallInfo(phase, caller.take(24), startedAt)
        if (updated != current || CompanionBus.call.value != updated) {
            callInfo = updated
            CompanionBus.call.value = updated
            link?.setCaller(if (phase == CallPhase.RINGING) caller.take(20) else null)
            if (phase != current.phase) {
                updatePhoneScreen()
                when {
                    phase == CallPhase.RINGING -> showToast("Incoming call", 2500)
                    phase == CallPhase.ACTIVE && current.phase == CallPhase.RINGING -> showToast("Call answered", 2200)
                }
            }
        }
    }

    private fun answerCall() {
        if (callInfo.phase == CallPhase.RINGING && CompanionBus.callNotice.value.fromSelf) {
            TestCalls.ongoing(this, callInfo.caller.ifBlank { TestCalls.DEFAULT_CALLER })
            showToast("Answered")
            return
        }
        val h = helper
        if (h != null && runCatching { h.key(79) }.getOrDefault(false)) {
            showToast("Answered")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
            runCatching { getSystemService(TelecomManager::class.java)?.acceptRingingCall() }
        }
        showToast("Answering…")
    }

    private fun endCall() {
        val ringing = callInfo.phase == CallPhase.RINGING
        if (CompanionBus.callNotice.value.fromSelf) {
            TestCalls.clear(this)
            showToast(if (ringing) "Call declined" else "Call ended")
            return
        }
        val h = helper
        if (h != null && runCatching { h.key(6) }.getOrDefault(false)) {
            showToast(if (ringing) "Call declined" else "Call ended")
            return
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
            runCatching { getSystemService(TelecomManager::class.java)?.endCall() }
        }
        showToast(if (ringing) "Declining…" else "Ending call…")
    }

    // ================================================================== media

    private fun syncMedia() {
        val m = CompanionBus.media.value
        link?.setMedia(if (m.available) DashMessages.Media(m.title, m.album, m.artist, m.playing) else null)
    }

    // ================================================================== stick buttons

    // Only touched on the single control thread (see dispatchButton / onControlThread).
    private var lastDir = -1
    private var lastDirAt = 0L

    private fun handleButton(code: Int) {
        val now = SystemClock.elapsedRealtime()
        // Map-screen direction codes (0x13/0x14/0x15) are the only ones the bike's stick sends with
        // a ghost direction. Drop those here so the state machine never sees them.
        val isDir = code == StickPolicy.MAP_RIGHT || code == StickPolicy.MAP_LEFT || code == StickPolicy.MAP_DOWN
        if (isDir) {
            if (lastDir != -1 && code != lastDir && now - lastDirAt < 300) {
                Log.d(TAG, "ignored ghost direction 0x%02X".format(code))
                return
            }
            lastDir = code
            lastDirAt = now
        }
        // One pure state machine, calls first (StickPolicy, unit-tested): it decides the action and
        // tracks which dash screen (map or native media) and which media/volume mode we are in.
        val action = stickPolicy.onButton(code, callInfo.phase)
        when (action) {
            StickAction.AnswerCall -> answerCall()
            StickAction.EndCall -> endCall()
            StickAction.PreviousTrack -> {
                mediaCenter?.previous(); showToast("Previous track")
            }
            StickAction.NextTrack -> {
                mediaCenter?.next(); showToast("Next track")
            }
            StickAction.PlayPause -> {
                // Only Up (0x06) in Media mode maps here; pressed-in (0x05) never plays or pauses.
                mediaCenter?.playPause(); showToast("Play / pause")
                Log.i(TAG, "stick: play/pause")
            }
            StickAction.ZoomIn -> requestZoom(true)
            StickAction.ZoomOut -> requestZoom(false)
            StickAction.Recentre -> {
                // Stick down on the dash map screen. When quick launch is enabled this opens the
                // chosen music app (a setting the rider can turn off); otherwise it keeps the old
                // Maps recentre attempt.
                val quick = AppSettings.current
                if (quick.quickLaunchEnabled) {
                    launchQuickMusic(quick.quickLaunchPackage, quick.quickLaunchLabel)
                } else if (mapsOnDash) {
                    recentreRequest = true
                    showToast("Re-centre / live view", 1200)
                    Log.i(TAG, "recentre requested (stick down)")
                } else {
                    showToast("Maps is not on the dash")
                }
            }
            StickAction.EnterMediaScreen -> {
                // A single press-in on the dash's own map screen: the dash itself switches to its
                // native media screen (no hold anywhere). We start in the media mode. Refreshing
                // only reads the active MediaSessions for metadata; it sends no transport command,
                // so opening the media screen never pauses the song.
                mediaCenter?.refresh()
                showToast(TOAST_MEDIA_MODE, 2400)
                Log.i(TAG, "stick: media screen, media mode")
            }
            StickAction.EnterVolume -> {
                // Down on the media screen: the next Left/Right presses adjust volume. The pill
                // opens with the hint, then settles to its resting capsule with the live level.
                val (cur, max) = mediaVolumeLevel()
                volumePill = VolumePillCore.enter(volumePill, System.currentTimeMillis(), cur, max)
                Log.i(TAG, "stick: volume mode")
            }
            StickAction.ExitVolume -> {
                volumePill = VolumePillCore.exit(volumePill, System.currentTimeMillis())
                showToast(TOAST_MEDIA_MODE, 1800)
                Log.i(TAG, "stick: media mode")
            }
            StickAction.VolumeUp -> mediaVolume(true)
            StickAction.VolumeDown -> mediaVolume(false)
            // Pressed-in in Media mode is inert (it never plays or pauses: Up is the only
            // play/pause control). The press that opens the dash's own media screen can arrive as
            // its centre code 0x05 too, so on the glass nothing changes; our own frame only hints.
            StickAction.PlayPauseHint -> {
                showToast("Play/pause: press stick Up", 1400)
                Log.i(TAG, "stick: pressed in ignored (play/pause is Up)")
            }
            // Down / pressed-in again in Volume mode: one quiet pulse on the pill, no toast.
            StickAction.VolumeHint -> volumePill = VolumePillCore.hint(volumePill, System.currentTimeMillis())
            StickAction.BackToMapScreen -> {
                // The dash's own Back (0x12) returned it to its map/home screen; the app cannot
                // switch the dash's screen itself.
                showToast("Dash map mode")
                Log.i(TAG, "stick: map screen")
            }
            StickAction.ExitNavigation -> {
                val h = helper
                if (h != null && mapsOnDash) {
                    // Map screen: the rider just confirmed the dash's own "Exit navigation?" box.
                    manualReturn = true
                    link?.exitProjection()
                    // Drop queued video and make the next projection wait for a fresh keyframe.
                    videoRtp?.waitForKeyframe()
                    rtpSender?.clear()
                    showToast("Maps back on phone")
                    // Queued with the monitor's hand-offs; if a take-over is still in flight,
                    // the monitor loop hands Maps back as soon as it finishes (manualReturn).
                    scheduleMapsMove { giveBack(h) }
                } else {
                    showToast("Not projecting Maps")
                }
            }
            StickAction.Waypoint -> showToast("Edit stops in Google Maps")
            is StickAction.Unknown -> showToast(buttonName(code))
        }
        // Any action that leaves Volume mode other than ExitVolume (Back, a map-screen code, or a
        // stray press-in that resets to Media) fades the pill out too.
        if (stickPolicy.mode != StickMode.VOLUME && volumePill.active) {
            volumePill = VolumePillCore.exit(volumePill, System.currentTimeMillis())
        }
    }

    /**
     * Dash stick-down quick launch. The Shizuku helper starts the allow-listed app via a fixed
     * `am start` as the shell user so it works while the phone panel is off/backgrounded; if the
     * helper is unavailable (simulator) it falls back to a normal foreground-service start.
     */
    private fun launchQuickMusic(packageName: String, label: String) {
        val app = QuickLaunchApps.resolve(this, packageName, label)
        if (app == null) {
            showToast("$label is not installed", 1600)
            Log.w(TAG, "stick quick launch: $packageName is not installed")
            return
        }
        val component = QuickLaunchApps.componentFor(this, app.packageName)
        val viaHelper = component != null && helper?.let { h ->
            runCatching { h.launchActivity(component) }.getOrDefault(false)
        } == true
        val direct = QuickLaunchApps.intentFor(this, app.packageName)
        val opened = viaHelper || QuickLaunchApps.open(this, app.packageName)
        showToast(if (opened) "Opening ${app.label}" else "Could not open ${app.label}", 1400)
        Log.i(
            TAG,
            "stick quick launch: ${app.packageName} component=$component " +
                "intent=${direct?.component?.flattenToShortString()} flags=${direct?.flags} " +
                "viaHelper=$viaHelper opened=$opened"
        )
    }

    /**
     * Stick left/right in the dash's map mode: a real two-finger pinch on the hidden display's
     * Google Maps (left spreads the fingers = zoom in, right brings them together = zoom out).
     * The helper checks the display id and bounds; rapid repeats while a pinch is running are
     * dropped so gestures never overlap.
     */
    private fun requestZoom(zoomIn: Boolean) {
        if (!mapsOnDash) {
            showToast("Maps is not on the dash")
            return
        }
        val h = helper
        val id = displayId
        if (h == null || id < 0) {
            showToast("Zoom needs the helper")
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (zoomBusy.get() || now - lastZoomAt < 160) return
        if (!zoomBusy.compareAndSet(false, true)) return
        lastZoomAt = now
        showToast(if (zoomIn) "Zoom in" else "Zoom out", 900)
        // Runs on the control thread (the stick handler's thread), so gestures stay strictly
        // serialised and no throwaway thread is created per press.
        try {
            val ok = runCatching { h.zoom(id, zoomIn) }.getOrDefault(false)
            if (ok) {
                expectMapRedraw()
                Log.i(TAG, "zoom ${if (zoomIn) "in" else "out"} on display $id (stick ${if (zoomIn) "left" else "right"})")
            } else {
                Log.w(TAG, "zoom ${if (zoomIn) "in" else "out"} failed on display $id")
                showToast("Zoom didn't work")
            }
        } finally {
            lastZoomAt = SystemClock.elapsedRealtime()
            zoomBusy.set(false)
        }
    }

    /** Phone media volume (STREAM_MUSIC): current and max, or 0/0 when unavailable/fixed. */
    private fun mediaVolumeLevel(): Pair<Int, Int> = try {
        val am = getSystemService(AudioManager::class.java)
        if (am == null || am.isVolumeFixed) {
            Pair(0, 0)
        } else {
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            if (max > 0) Pair(cur.coerceIn(0, max), max) else Pair(0, 0)
        }
    } catch (e: Exception) {
        Log.w(TAG, "media volume read: ${e.message}")
        Pair(0, 0)
    }

    /**
     * Stick left/right in the media screen's volume mode: adjusts the phone's media volume (not
     * ring/alarm). Success shows "level/max" on the volume pill (no toast); failures keep their
     * toasts and leave the pill at its resting state with the last known real level.
     */
    private fun mediaVolume(up: Boolean) {
        val nowMs = System.currentTimeMillis()
        try {
            val am = getSystemService(AudioManager::class.java)
            if (am == null) {
                showToast("Media volume unavailable")
                volumePill = VolumePillCore.adjust(volumePill, nowMs, false, 0, 0)
                return
            }
            if (am.isVolumeFixed) {
                showToast("Media volume is fixed")
                volumePill = VolumePillCore.adjust(volumePill, nowMs, false, 0, 0)
                return
            }
            val dir = if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, 0)
            val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            volumePill = VolumePillCore.adjust(volumePill, nowMs, true, cur, max)
            Log.i(TAG, "media volume $cur/$max (volume mode ${if (up) "right" else "left"})")
        } catch (e: Exception) {
            Log.w(TAG, "media volume: ${e.message}")
            showToast("Media volume failed")
            volumePill = VolumePillCore.adjust(volumePill, nowMs, false, 0, 0)
        }
    }

    private fun buttonName(code: Int): String = when (code) {
        StickPolicy.PLAY_PAUSE -> "PLAY / PAUSE"  // handled in every mode (pressed-in is inert / a hint)
        StickPolicy.MEDIA_UP -> "UP (MEDIA)"      // play/pause in media mode; back to media in volume mode
        StickPolicy.MEDIA_DOWN -> "DOWN (MEDIA)"  // volume mode in media mode, hint in volume mode
        StickPolicy.NEXT_TRACK -> "NEXT"
        StickPolicy.PREV_TRACK -> "PREVIOUS"
        StickPolicy.BACK -> "BACK"
        StickPolicy.MAP_RIGHT -> "ZOOM OUT"
        StickPolicy.MAP_LEFT -> "ZOOM IN"
        StickPolicy.MAP_DOWN -> "RECENTRE"
        StickPolicy.CLICK -> "STICK IN"
        StickPolicy.WAYPOINT -> "WAYPOINT"
        else -> "BUTTON 0x%02X".format(code)
    }

    private fun showToast(text: String, durationMs: Long = 1800) {
        toastText = text
        toastUntil = SystemClock.elapsedRealtime() + durationMs
    }

    // ================================================================== ride lock + phone panel

    private fun setPanel(on: Boolean) {
        val h = helper ?: return
        // Any display event that follows shortly is the result of this command, not a power-button press.
        lastPanelCmdAt = SystemClock.elapsedRealtime()
        val ok = runCatching { h.setPanel(on) }.getOrDefault(false)
        Log.i(TAG, "panel -> ${if (on) "on" else "off"} (helper ${if (ok) "ok" else "refused"})")
        if (ok) panelOff = !on
        RideSession.update { it.copy(locked = panelOff) }
    }

    /** Keep Maps drawing while the rider wants the phone dark. A call lights the panel like a normal phone. */
    private fun updatePhoneScreen() {
        val dark = running && riderDark && callInfo.phase == CallPhase.IDLE
        if (dark != panelOff) setPanel(!dark)
    }

    private fun maybeAutoLock(now: Long) {
        if (!AppSettings.current.rideLock) {
            // Ride Lock was switched off while the panel was dark: bring it back.
            if (riderDark) {
                riderDark = false
                updatePhoneScreen()
            }
            return
        }
        if (helper == null) return
        val at = autoLockAt
        if (at == 0L || now < at) return
        if (riderDark) return
        // Only darken the phone while something is really being projected to the dash.
        if (link?.projectionActive() != true) return
        riderDark = true
        updatePhoneScreen()
    }

    /**
     * The phone panel just went dark. If we did it ourselves the event is ignored; otherwise it was the
     * rider's power press (or a screen timeout) and the panel should stay dark while the dash keeps going.
     */
    private fun onPanelDark() {
        if (!running || helper == null) return
        val now = SystemClock.elapsedRealtime()
        // Ignore every event for a moment after our own key event. On Nothing OS the sleep key first
        // enters always-on display (panel still lit) before the panel really goes dark seconds later.
        if (now - lastPanelCmdAt < 1800) return
        if (riderDark) {
            // Already in ride lock and the panel is physically off (e.g. the rider darkened it during a call).
            if (!panelOff) {
                panelOff = true
                Log.i(TAG, "panel dark during ride lock")
                RideSession.update { it.copy(locked = true) }
            }
            return
        }
        if (!AppSettings.current.rideLock) return
        if (link?.projectionActive() != true && !mapsOnDash) return
        if (now - lastPowerAt < 1500) return
        lastPowerAt = now
        riderDark = true
        // The panel is already dark (screen timeout or the rider's power press). Record that Ride
        // Lock is in force without commanding the panel again, so teardown never lights a phone the
        // rider had put to sleep on purpose.
        panelOff = true
        Log.i(TAG, "panel dark: ride lock armed")
        RideSession.update { it.copy(locked = true) }
    }

    /** The phone panel just lit up. A power press while Ride Lock is on hands the phone back for a while. */
    private fun onPanelLit() {
        if (!running || helper == null) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPanelCmdAt < 1800) return
        // Nothing OS reports the panel as "on" while it is in always-on display (dozing). Only a real
        // interactive wake-up should release Ride Lock.
        if (getSystemService(PowerManager::class.java)?.isInteractive != true) return
        if (now - lastPowerAt < 1500) return
        if (!riderDark && !panelOff) return
        // Ride Lock is still armed and the panel is on only because a call woke it. The wake key can
        // take several seconds to reach the display (Doze), so do not mistake it for a rider override:
        // once the call ends the panel must go dark again.
        if (riderDark && !panelOff) return
        lastPowerAt = now
        riderDark = false
        panelOff = false
        // Re-arm the timer so the panel does not snap dark again the instant the rider wakes it.
        autoLockAt = now + AppSettings.current.rideLockDelaySec * 1000L
        Log.i(TAG, "panel lit: ride lock released, next lock in ${AppSettings.current.rideLockDelaySec}s")
        RideSession.update { it.copy(locked = false) }
    }

    // ================================================================== companions

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun startCompanions() {
        // Phone panel state listener + screen-off broadcast drive the power-button hand-off.
        val dm = getSystemService(DisplayManager::class.java)
        val dl = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = Unit
            override fun onDisplayRemoved(displayId: Int) = Unit
            override fun onDisplayChanged(displayId: Int) {
                if (displayId != Display.DEFAULT_DISPLAY) return
                val d = dm?.getDisplay(Display.DEFAULT_DISPLAY) ?: return
                when (d.state) {
                    Display.STATE_OFF, Display.STATE_DOZE, Display.STATE_DOZE_SUSPEND -> onPanelDark()
                    Display.STATE_ON -> onPanelLit()
                }
            }
        }
        runCatching { dm?.registerDisplayListener(dl, main) }
        displayListener = dl
        val sr = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> onPanelDark()
                    Intent.ACTION_SCREEN_ON -> onPanelLit()
                }
            }
        }
        runCatching {
            ContextCompat.registerReceiver(
                this, sr, IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                }, ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
        screenReceiver = sr

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                val lm = getSystemService(LocationManager::class.java)
                val ll = LocationListener { loc ->
                    val nowElapsed = SystemClock.elapsedRealtime()
                    lastLocationAt = nowElapsed
                    gpsFix = true
                    lastLat = loc.latitude
                    lastLng = loc.longitude
                    if (loc.hasBearing() && loc.hasSpeed() && loc.speed > 1.5f) heading = loc.bearing.roundToInt()
                    // Existing GPS callback only: offered as optional motion evidence for guidance
                    // freshness. Missing accuracy/speed stays NaN so it never counts as evidence.
                    val fixNs = loc.elapsedRealtimeNanos
                    CompanionBus.noteFix(
                        if (fixNs > 0L) fixNs / 1_000_000L else nowElapsed,
                        if (loc.hasAccuracy()) loc.accuracy else Float.NaN,
                        if (loc.hasSpeed()) loc.speed else Float.NaN
                    )
                }
                lm?.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, ll, Looper.getMainLooper())
                locationManager = lm
                locationListener = ll
                // A fix isn't guaranteed straight away (indoors, weak sky view), so also keep a
                // coarse place from the network provider and the freshest saved location. This
                // only feeds place-dependent helpers (outside temperature, day/night); gpsFix
                // and heading still come from GPS alone.
                val nl = LocationListener { loc ->
                    lastLat = loc.latitude
                    lastLng = loc.longitude
                }
                runCatching {
                    lm?.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 60_000L, 0f, nl, Looper.getMainLooper()
                    )
                    networkLocationListener = nl
                }
                val providers = listOf(
                    LocationManager.GPS_PROVIDER,
                    LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER,
                    LocationManager.FUSED_PROVIDER
                )
                val seeded = providers
                    .mapNotNull { p -> runCatching { lm?.getLastKnownLocation(p) }.getOrNull() }
                    .filter { it.latitude.isFinite() && it.longitude.isFinite() }
                    .maxByOrNull { it.elapsedRealtimeNanos }
                if (seeded != null) {
                    lastLat = seeded.latitude
                    lastLng = seeded.longitude
                }
            }
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED) {
            runCatching {
                val tm = getSystemService(TelephonyManager::class.java)
                if (tm != null) {
                    val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                        override fun onCallStateChanged(state: Int) {
                            telephonyCallState = state
                            telephonyAt = System.currentTimeMillis()
                        }
                    }
                    tm.registerTelephonyCallback(mainExecutor, cb)
                    telephonyCallback = cb
                    telephonyRegistered = true
                    telephonyCallState = tm.callState
                }
            }
        }
    }

    private fun stopCompanions() {
        displayListener?.let { l -> runCatching { getSystemService(DisplayManager::class.java)?.unregisterDisplayListener(l) } }
        displayListener = null
        screenReceiver?.let { r -> runCatching { unregisterReceiver(r) } }
        screenReceiver = null
        val lm = locationManager
        val ll = locationListener
        if (lm != null && ll != null) runCatching { lm.removeUpdates(ll) }
        val nl = networkLocationListener
        if (lm != null && nl != null) runCatching { lm.removeUpdates(nl) }
        locationManager = null
        locationListener = null
        networkLocationListener = null
        val tm = getSystemService(TelephonyManager::class.java)
        val cb = telephonyCallback
        if (tm != null && cb != null) runCatching { tm.unregisterTelephonyCallback(cb) }
        telephonyCallback = null
        telephonyRegistered = false
    }

    // ================================================================== notification

    private fun buildNotification(text: String): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, RideService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return Notification.Builder(this, CHANNEL_RIDE)
            .setSmallIcon(R.drawable.ic_stat_dash)
            .setContentTitle("TailGunner")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop ride", stop).build())
            .build()
    }

    private fun updateNotification() {
        val text = buildString {
            append(phaseText)
            if (link?.streaming() == true) {
                append(" · ").append(renderFps).append(" fps")
                if (batteryTempC > 0f) append(" · ").append(batteryTempC.roundToInt()).append("°C")
            }
        }
        // Posting the same notification text every monitor tick is pure churn; the cache is
        // cleared at ride start/end so the next ride's first update always posts.
        synchronized(notifLock) {
            if (text == lastNotifText) return
            runCatching {
                getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(text))
            }.onSuccess { lastNotifText = text }
        }
    }
}

/**
 * Builds the native K1G route-card fields without changing the packet builder or cadence.
 * While Maps navigation is on the dash, MAP_STALE / GUIDANCE_STALE / LINK_DOWN must not assert
 * stale guidance, so they fall back to the existing non-navigation values. LIVE and UPDATING keep
 * the navigation values. [fmt] is the caller's reused formatter; its zone follows the phone.
 */
internal fun buildNavFieldsFor(
    nav: NavInfo,
    health: RideHealthState,
    mapOnDash: Boolean,
    nowMs: Long,
    fmt: SimpleDateFormat
): DashMessages.NavFields {
    val f = DashMessages.NavFields()
    fmt.timeZone = TimeZone.getDefault()
    val guidanceTrusted = health != RideHealthState.MAP_STALE &&
        health != RideHealthState.GUIDANCE_STALE &&
        health != RideHealthState.LINK_DOWN
    if (mapOnDash && nav.active && guidanceTrusted) {
        f.title = nav.road.ifBlank { NavParser.clean(nav.instruction) }.ifBlank { "Navigating" }
        // The dash's own turn bubble stays hidden (glyph 0xFF); our video overlay draws the turn card.
        f.glyph = DashMessages.GLYPH_NONE
        f.turnUnit = DashMessages.UNIT_METERS
        val left = nav.remainingMeters
        if (left != null) {
            if (left >= 1000) {
                f.totalDist = (left / 100.0).roundToInt().coerceIn(0, 0xFFFF)
                f.totalUnit = DashMessages.UNIT_KM_TENTHS
            } else {
                f.totalDist = left.coerceIn(0, 0xFFFF)
                f.totalUnit = DashMessages.UNIT_METERS
            }
        } else {
            f.totalDist = 0
            f.totalUnit = DashMessages.UNIT_KM_TENTHS
        }
        f.etaHHMM = nav.etaEpochMs?.let { fmt.format(Date(it)) } ?: fmt.format(Date(nowMs))
    } else {
        f.title = "TailGunner"
        f.glyph = DashMessages.GLYPH_NONE
        f.totalDist = 0
        f.totalUnit = DashMessages.UNIT_KM_TENTHS
        f.etaHHMM = fmt.format(Date(nowMs))
    }
    return f
}

/**
 * Converts an [Image.getTimestamp] value (nanoseconds on the CLOCK_MONOTONIC / [System.nanoTime]
 * time base) to the elapsedRealtime milliseconds clock used by freshness cores. Only call this for
 * a genuinely new image; a zero/negative/future timestamp falls back to the current elapsedRealtime.
 */
internal fun mapFrameElapsedMs(timestampNs: Long, elapsedNowNs: Long, monoNowNs: Long): Long =
    if (timestampNs > 0L && timestampNs <= monoNowNs) {
        (elapsedNowNs - (monoNowNs - timestampNs)) / 1_000_000L
    } else {
        elapsedNowNs / 1_000_000L
    }
