package com.tailgunner450.app

import android.content.Context
import android.util.Log
import androidx.core.content.edit
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin weather rules, kept free of Android types so the JVM unit tests can exercise them.
 *
 * The dash heartbeat carries an outside temperature byte (0x06 0x10, tempC + 40, clamped to
 * -20..80 by [DashMessages.heartbeat]). It used to be hardcoded to 28 °C, which is why the dash
 * showed a fixed number regardless of the weather. [AmbientWeather] now fills that byte from
 * Open-Meteo (no API key, phone-local only) and this object holds the parsing, clamping, cache
 * and refresh decisions.
 */
object AmbientWeatherCore {
    /** Last-resort reading when no weather has ever been fetched (matches the old fixed byte). */
    const val FALLBACK_C = 28

    /** Protocol range accepted by [DashMessages.heartbeat] for the 0x06 0x10 temperature byte. */
    const val MIN_PROTOCOL_C = -20
    const val MAX_PROTOCOL_C = 80

    /** Outside temperature moves slowly: refresh every 15 minutes, or after riding ~25 km. */
    const val REFRESH_MS = 15 * 60 * 1000L
    const val MOVE_REFRESH_KM = 25.0

    /** Failed fetches back off so an offline ride never retries every monitor tick. */
    const val RETRY_FAILED_MS = 2 * 60 * 1000L

    const val API_URL = "https://api.open-meteo.com/v1/forecast"

    const val SOURCE_LIVE = "live"
    const val SOURCE_CACHED = "cached"
    const val SOURCE_FALLBACK = "fallback"

    private const val EARTH_RADIUS_KM = 6371.0

    // The response has "temperature_2m":"°C" in current_units and then the numeric value in
    // "current"; the unit entry is a quoted string, so only the numeric value matches.
    private val TEMP_RE = Regex("\"temperature_2m\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?)")

    /** Open-Meteo current-temperature URL; coordinates are rounded to 2 decimal places (~1 km). */
    fun buildUrl(lat: Double, lng: Double): String = String.format(
        Locale.US,
        "%s?latitude=%.2f&longitude=%.2f&current=temperature_2m&timezone=auto",
        API_URL, lat, lng
    )

    /**
     * Extracts the current `temperature_2m` value in °C from an Open-Meteo response. Returns null
     * for any response without a plausible reading (-90..60 °C), so callers keep their cached value.
     */
    fun parseTemperature(json: String): Double? {
        val match = TEMP_RE.find(json) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        if (!value.isFinite() || value < -90.0 || value > 60.0) return null
        return value
    }

    /** Rounds to whole degrees and clamps to the range the K1G heartbeat can carry. */
    fun clampTemp(c: Double): Int {
        if (!c.isFinite()) return FALLBACK_C
        return c.roundToInt().coerceIn(MIN_PROTOCOL_C, MAX_PROTOCOL_C)
    }

    fun validCoords(lat: Double, lng: Double): Boolean {
        if (!lat.isFinite() || !lng.isFinite()) return false
        if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return false
        // No real fix sits exactly on Null Island.
        return !(lat == 0.0 && lng == 0.0)
    }

    /** Great-circle distance in kilometres between two coordinates. */
    fun distanceKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
        return 2 * EARTH_RADIUS_KM * asin(min(1.0, sqrt(a)))
    }

    /**
     * Whether the cached reading should be refreshed: never fetched, older than [REFRESH_MS],
     * cache timestamp in the future (clock moved back), or the rider moved [MOVE_REFRESH_KM]
     * away from where the reading was taken. Without a current fix the cached place is reused.
     */
    fun shouldRefresh(
        nowMs: Long,
        fetchedAtMs: Long,
        targetLat: Double?,
        targetLng: Double?,
        cachedLat: Double?,
        cachedLng: Double?
    ): Boolean {
        if (fetchedAtMs <= 0L) return true
        if (nowMs < fetchedAtMs) return true
        if (nowMs - fetchedAtMs >= REFRESH_MS) return true
        if (targetLat == null || targetLng == null || !validCoords(targetLat, targetLng)) return false
        if (cachedLat == null || cachedLng == null || !validCoords(cachedLat, cachedLng)) return true
        return distanceKm(targetLat, targetLng, cachedLat, cachedLng) >= MOVE_REFRESH_KM
    }

    /** Compact age of a reading: "just now", "7m ago", "3h ago", "2d ago". */
    fun ageLabel(nowMs: Long, updatedAtMs: Long): String {
        if (updatedAtMs <= 0L) return ""
        val dt = nowMs - updatedAtMs
        if (dt <= 0L) return "just now"
        val minutes = dt / 60_000L
        if (minutes < 1L) return "just now"
        if (minutes < 60L) return "${minutes}m ago"
        val hours = minutes / 60L
        if (hours < 24L) return "${hours}h ago"
        return "${hours / 24L}d ago"
    }

    /** Honest hint for the Ride tab: says whether the number is live, saved, or the fallback. */
    fun sourceDetail(source: String, updatedAtMs: Long, nowMs: Long): String = when (source) {
        SOURCE_LIVE, SOURCE_CACHED -> {
            val age = ageLabel(nowMs, updatedAtMs)
            if (age.isBlank() || age == "just now") "Open-Meteo · just now" else "Open-Meteo · $age"
        }
        else -> "Offline fallback · not live weather"
    }
}

/**
 * Phone-local outside temperature for the dash heartbeat. Reads the last saved reading from
 * SharedPreferences immediately (so the heartbeat never waits on the network), refreshes from
 * Open-Meteo on a daemon thread at most every [AmbientWeatherCore.REFRESH_MS] (or after moving
 * [AmbientWeatherCore.MOVE_REFRESH_KM]), and falls back to the last saved value or
 * [AmbientWeatherCore.FALLBACK_C]. Nothing leaves the phone except the coordinate-only weather
 * query; the reading is app-local and is never written to the dash's own storage.
 */
class AmbientWeather(
    context: Context,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Volatile var tempC: Int = prefs.getInt(KEY_TEMP, AmbientWeatherCore.FALLBACK_C)
        private set
    @Volatile var fetchedAtMs: Long = prefs.getLong(KEY_FETCHED, 0L)
        private set

    /** "live" (fetched this session), "cached" (saved reading) or "fallback". */
    @Volatile var source: String = if (fetchedAtMs > 0L) AmbientWeatherCore.SOURCE_CACHED else AmbientWeatherCore.SOURCE_FALLBACK
        private set

    @Volatile private var cachedLat: Double = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: Double.NaN
    @Volatile private var cachedLng: Double = prefs.getString(KEY_LNG, null)?.toDoubleOrNull() ?: Double.NaN
    @Volatile private var fetching = false
    @Volatile private var retryAfterMs = 0L
    @Volatile private var closed = false

    /**
     * Called from the ride monitor loop. Never blocks: when a refresh is due (or the rider has
     * moved far enough) it starts one background fetch; concurrent ticks see [fetching] and skip.
     */
    fun tick(lat: Double, lng: Double) {
        if (closed || fetching) return
        val now = clock()
        if (now < retryAfterMs) return
        val hasFix = AmbientWeatherCore.validCoords(lat, lng)
        val targetLat = if (hasFix) lat else cachedLat
        val targetLng = if (hasFix) lng else cachedLng
        if (!AmbientWeatherCore.validCoords(targetLat, targetLng)) return
        val prevLat = if (AmbientWeatherCore.validCoords(cachedLat, cachedLng)) cachedLat else null
        val prevLng = if (prevLat != null) cachedLng else null
        if (!AmbientWeatherCore.shouldRefresh(now, fetchedAtMs, targetLat, targetLng, prevLat, prevLng)) return
        fetching = true
        Thread({
            var ok = false
            try {
                val body = httpGet(AmbientWeatherCore.buildUrl(targetLat, targetLng))
                val parsed = body?.let { AmbientWeatherCore.parseTemperature(it) }
                if (parsed != null) {
                    if (!closed) {
                        val value = AmbientWeatherCore.clampTemp(parsed)
                        val at = clock()
                        tempC = value
                        fetchedAtMs = at
                        source = AmbientWeatherCore.SOURCE_LIVE
                        cachedLat = targetLat
                        cachedLng = targetLng
                        prefs.edit {
                            putInt(KEY_TEMP, value)
                            putLong(KEY_FETCHED, at)
                            putString(KEY_LAT, targetLat.toString())
                            putString(KEY_LNG, targetLng.toString())
                        }
                    }
                    ok = true
                } else if (!closed) {
                    if (fetchedAtMs > 0L) source = AmbientWeatherCore.SOURCE_CACHED
                    Log.w(TAG, "weather: ${lastError ?: "unreadable response"}")
                }
            } catch (e: Exception) {
                if (!closed) {
                    if (fetchedAtMs > 0L) source = AmbientWeatherCore.SOURCE_CACHED
                    Log.w(TAG, "weather: ${e.message}")
                }
            } finally {
                if (!ok) retryAfterMs = clock() + AmbientWeatherCore.RETRY_FAILED_MS
                fetching = false
            }
        }, "ambient-weather").apply { isDaemon = true; start() }
    }

    /** Marks the helper closed so an in-flight fetch does not write after the ride ends. */
    fun close() {
        closed = true
    }

    @Volatile private var lastError: String? = null

    private fun httpGet(url: String): String? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 4000
            readTimeout = 5000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "TailGunner/1.1")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                lastError = "HTTP $code"
                return null
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val sb = StringBuilder()
                val buf = CharArray(4096)
                while (sb.length < MAX_BODY_CHARS) {
                    val n = reader.read(buf)
                    if (n < 0) break
                    sb.append(buf, 0, n)
                }
                sb.toString()
            }
            lastError = null
            return text
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    private companion object {
        const val TAG = "AmbientWeather"
        const val PREFS = "ambient_weather"
        const val KEY_TEMP = "temp_c"
        const val KEY_FETCHED = "fetched_at"
        const val KEY_LAT = "lat"
        const val KEY_LNG = "lng"
        const val MAX_BODY_CHARS = 64 * 1024
    }
}
