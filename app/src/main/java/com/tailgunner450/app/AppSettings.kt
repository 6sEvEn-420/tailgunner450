package com.tailgunner450.app

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Stream presets. 6 fps is the hard ceiling in every mode: REau found on the bike that the dash
 * fails above 6 fps (and froze at a faster pace), and the other open dash projects top out at
 * 6 fps / 4 fps for the same reason. SMOOTH trades bitrate, not frame rate.
 */
enum class StreamMode(val label: String, val blurb: String, val fps: Int, val bitrate: Int, val displayHz: Float) {
    AUTO("Auto", "Starts at crisp 320 kbps and lowers itself when the phone gets warm", 6, 320_000, 15f),
    ECO("Eco", "4 fps, lowest bitrate. Coolest and quietest, best for long summer rides", 4, 170_000, 10f),
    BALANCED("Balanced", "6 fps at 320 kbps. Crisp map text with moderate battery use", 6, 320_000, 15f),
    SMOOTH("Smooth", "Same safe 6 fps ceiling with the highest picture detail (380 kbps, closest to REau's proven 400 kbps). Warmest option", 6, 380_000, 15f)
}

/**
 * Presentation detail for the dash home frame only; navigation, calls and toasts are unaffected.
 * For the nine studio colour themes and Liquid Chrome each mode steps down one layer: FULL is
 * the looping 16-second theme film (or its poster PNG when Animated wallpaper is off), CITY the
 * previous layered sky (lights, texture, motif, horizon, rings) and MINIMAL the plain sky
 * gradient, all with the full info layer. Blue Hour and the Heritage palettes keep the earlier
 * cheaper steps: plain gradient with info in CITY and flat theme colour with only the clock in
 * MINIMAL. Stored as its enum name in the same lightweight preferences as every other rider
 * setting; unknown values fall back to [FULL].
 */
enum class DashMode(val label: String, val blurb: String) {
    FULL("Full", "Theme home: your wallpaper playlist (photos or video), a looping 16s film for all eleven Guerrilla 450 colours, or a Heritage sky"),
    CITY("City", "The ten studio themes keep their layered sky; Blue Hour and Heritage show a plain gradient. Info layer always on"),
    MINIMAL("Minimal", "The ten studio themes keep the plain sky gradient with full info; Blue Hour and Heritage show only the clock")
}

internal fun parseDashMode(raw: String?): DashMode =
    runCatching { DashMode.valueOf(raw.orEmpty()) }.getOrDefault(DashMode.FULL)

private fun parseStreamMode(raw: String?): StreamMode =
    runCatching { StreamMode.valueOf(raw.orEmpty()) }.getOrDefault(StreamMode.AUTO)

data class SettingsSnapshot(
    val simulator: Boolean = false,
    val phoneName: String = "TailGunner",
    val knownSsid: String = "",
    val knownBssid: String = "",
    val passphrase: String = DashMessages.DEFAULT_PASSPHRASE,
    val autoProject: Boolean = true,
    /** Keep Google Maps in its 3D heading-up "live view" while it is projected to the dash. */
    val liveView: Boolean = true,
    /** Make Google Maps' light/dark look follow the dash's theme (Auto = by the sun, Dark = dark). */
    val mapThemeSync: Boolean = true,
    val rideLock: Boolean = false,
    val rideLockDelaySec: Int = 15,
    val streamMode: StreamMode = StreamMode.AUTO,
    val adaptiveThermal: Boolean = true,
    val themeId: String = DashThemes.DEFAULT_ID,
    val clock24h: Boolean = true,
    val showDate: Boolean = true,
    /** Accessibility: vibrate on taps, toggles, tabs and hold-to-confirm. On by default. */
    val haptics: Boolean = true,
    val wallpaperFocusX: Float = 0.5f,
    val wallpaperFocusY: Float = 0.5f,
    val wallpaperZoom: Float = 1f,
    val hasWallpaper: Boolean = false,
    /** How long each photo holds in a custom wallpaper slideshow. Videos play their full length. */
    val wallpaperIntervalSec: Int = WallpaperPlayback.DEFAULT_INTERVAL_SEC,
    val dashMode: DashMode = DashMode.FULL,
    /** Play theme films and custom video/slideshow wallpapers at <= 6 fps in Full mode (off = still frame). */
    val liveDashWallpaper: Boolean = true,
    /** Show the full-frame Now Playing takeover while a media session is active. */
    val albumArtOnDash: Boolean = true,
    /** Stick down on the dash's map screen opens the quick-launch app instead of recentring. */
    val quickLaunchEnabled: Boolean = true,
    /** Package the stick-down press opens; Spotify is the documented default. */
    val quickLaunchPackage: String = QuickLaunchApps.DEFAULT_PACKAGE,
    /** Cached label so the row and service toast still name an uninstalled choice. */
    val quickLaunchLabel: String = QuickLaunchApps.DEFAULT_LABEL
)

/** Single source of truth for preferences, mirrored into a StateFlow for Compose and the service. */
object AppSettings {
    private const val PREFS = "tailgunner450_settings"
    private lateinit var prefs: SharedPreferences

    private val _flow = MutableStateFlow(SettingsSnapshot())
    val flow: StateFlow<SettingsSnapshot> = _flow

    val current: SettingsSnapshot get() = _flow.value

    private lateinit var appContext: Context

    fun init(context: Context) {
        val app = context.applicationContext
        if (::appContext.isInitialized && appContext === app) return
        appContext = app
        prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _flow.value = load()
    }

    private fun load(): SettingsSnapshot {
        val mode = parseStreamMode(prefs.getString("streamMode", StreamMode.AUTO.name))
        return SettingsSnapshot(
            simulator = prefs.getBoolean("simulator", false),
            phoneName = prefs.getString("phoneName", "TailGunner") ?: "TailGunner",
            knownSsid = prefs.getString("knownSsid", "") ?: "",
            knownBssid = prefs.getString("knownBssid", "") ?: "",
            passphrase = prefs.getString("passphrase", DashMessages.DEFAULT_PASSPHRASE) ?: DashMessages.DEFAULT_PASSPHRASE,
            autoProject = prefs.getBoolean("autoProject", true),
            liveView = prefs.getBoolean("liveView", true),
            mapThemeSync = prefs.getBoolean("mapThemeSync", true),
            rideLock = prefs.getBoolean("rideLock", false),
            rideLockDelaySec = prefs.getInt("rideLockDelaySec", 15).coerceIn(5, 120),
            streamMode = mode,
            adaptiveThermal = prefs.getBoolean("adaptiveThermal", true),
            themeId = prefs.getString("themeId", DashThemes.DEFAULT_ID)
                ?.takeIf { id -> DashThemes.all.any { it.id == id } } ?: DashThemes.DEFAULT_ID,
            clock24h = prefs.getBoolean("clock24h", true),
            showDate = prefs.getBoolean("showDate", true),
            haptics = prefs.getBoolean("haptics", true),
            wallpaperFocusX = prefs.getFloat("wallpaperFocusX", 0.5f),
            wallpaperFocusY = prefs.getFloat("wallpaperFocusY", 0.5f),
            wallpaperZoom = prefs.getFloat("wallpaperZoom", 1f).coerceIn(1f, 2.2f),
            hasWallpaper = WallpaperStore.hasWallpaper(appContext),
            wallpaperIntervalSec = WallpaperPlayback.normalizeInterval(
                prefs.getInt("wallpaperIntervalSec", WallpaperPlayback.DEFAULT_INTERVAL_SEC)
            ),
            dashMode = parseDashMode(prefs.getString("dashMode", DashMode.FULL.name)),
            liveDashWallpaper = prefs.getBoolean("liveDashWallpaper", true),
            albumArtOnDash = prefs.getBoolean("album_art_on_dash", true),
            quickLaunchEnabled = prefs.getBoolean("quickLaunchEnabled", true),
            quickLaunchPackage = prefs.getString("quickLaunchPackage", null)
                ?.takeIf { QuickLaunchApps.validPackage(it) }
                ?: QuickLaunchApps.DEFAULT_PACKAGE,
            quickLaunchLabel = prefs.getString("quickLaunchLabel", null)
                ?.takeIf { it.isNotBlank() }
                ?: QuickLaunchApps.DEFAULT_LABEL
        )
    }

    private fun update(block: (SharedPreferences.Editor) -> Unit) {
        prefs.edit { block(this) }
        _flow.value = load()
    }

    fun setSimulator(value: Boolean) = update { it.putBoolean("simulator", value) }
    fun setPhoneName(value: String) = update { it.putString("phoneName", value.take(32).ifBlank { "TailGunner" }) }
    fun setKnownDash(ssid: String, bssid: String) = update {
        it.putString("knownSsid", ssid).putString("knownBssid", bssid)
    }
    fun forgetDash() = update { it.putString("knownSsid", "").putString("knownBssid", "") }
    fun setPassphrase(value: String) = update {
        val v = value.trim()
        it.putString("passphrase", if (v.length in 8..63) v else DashMessages.DEFAULT_PASSPHRASE)
    }
    fun setAutoProject(value: Boolean) = update { it.putBoolean("autoProject", value) }
    fun setLiveView(value: Boolean) = update { it.putBoolean("liveView", value) }
    fun setMapThemeSync(value: Boolean) = update { it.putBoolean("mapThemeSync", value) }
    fun setRideLock(value: Boolean) = update { it.putBoolean("rideLock", value) }
    fun setRideLockDelay(value: Int) = update { it.putInt("rideLockDelaySec", value.coerceIn(5, 120)) }
    fun setStreamMode(value: StreamMode) = update { it.putString("streamMode", value.name) }
    fun setAdaptiveThermal(value: Boolean) = update { it.putBoolean("adaptiveThermal", value) }
    fun setTheme(id: String) {
        // Ignore unknown ids so a bad write can never leave the stored palette invalid.
        if (DashThemes.all.none { it.id == id }) return
        update { it.putString("themeId", id) }
    }
    fun setClock24h(value: Boolean) = update { it.putBoolean("clock24h", value) }
    fun setShowDate(value: Boolean) = update { it.putBoolean("showDate", value) }
    fun setHaptics(value: Boolean) = update { it.putBoolean("haptics", value) }
    fun setWallpaperTransform(focusX: Float, focusY: Float, zoom: Float) = update {
        it.putFloat("wallpaperFocusX", focusX.coerceIn(0f, 1f))
            .putFloat("wallpaperFocusY", focusY.coerceIn(0f, 1f))
            .putFloat("wallpaperZoom", zoom.coerceIn(1f, 2.2f))
    }
    fun setDashMode(value: DashMode) = update { it.putString("dashMode", value.name) }
    fun setWallpaperInterval(value: Int) = update {
        it.putInt("wallpaperIntervalSec", WallpaperPlayback.normalizeInterval(value))
    }
    fun setLiveDashWallpaper(value: Boolean) = update { it.putBoolean("liveDashWallpaper", value) }
    fun setAlbumArtOnDash(value: Boolean) = update { it.putBoolean("album_art_on_dash", value) }
    fun setQuickLaunchEnabled(value: Boolean) = update { it.putBoolean("quickLaunchEnabled", value) }
    fun setQuickLaunchApp(packageName: String, label: String) {
        if (!QuickLaunchApps.validPackage(packageName)) return
        update {
            it.putString("quickLaunchPackage", packageName)
                .putString("quickLaunchLabel", label.trim().take(64).ifBlank { packageName })
        }
    }
    fun refresh() { _flow.value = load() }

    // Crash-safe memory of the rider's original system night mode while a ride temporarily
    // changes it. The helper journals the same value; this copy is for the service teardown that
    // runs after the helper has gone or was restarted.
    fun pendingNightOriginal(): Int =
        if (::prefs.isInitialized) prefs.getInt(KEY_PENDING_NIGHT, -1) else -1

    fun setPendingNightOriginal(value: Int) {
        // commit = true on purpose: this journal marker must be on disk before the night mode
        // changes, so a crash mid-ride still knows the rider's original setting.
        if (::prefs.isInitialized) prefs.edit(commit = true) { putInt(KEY_PENDING_NIGHT, value) }
    }

    fun clearPendingNightOriginal() {
        if (::prefs.isInitialized) prefs.edit(commit = true) { remove(KEY_PENDING_NIGHT) }
    }

    private const val KEY_PENDING_NIGHT = "pendingNightOriginal"
}
