package com.tailgunner450.app

/**
 * The Tripper Dash's theme setting as the dash reports it in its settings frame `03 05`:
 * `55` = Auto (light by day, dark at night) and `AA` = always dark. The dash has no
 * light-only choice and does not broadcast which of the two Auto looks it is showing.
 *
 * (Named *Setting* to stay apart from [DashTheme], this app's own colour palette for the dash.)
 */
enum class DashThemeSetting { AUTO, DARK }

/** Decode the single value byte of `03 05`; null for anything else. */
fun dashThemeFrom(code: Int): DashThemeSetting? = when (code and 0xFF) {
    0x55 -> DashThemeSetting.AUTO
    0xAA -> DashThemeSetting.DARK
    else -> null
}

/**
 * Whether the dash's Auto theme is in its night look right now, so Google Maps can follow it.
 *
 * Since the dash only says "Auto", we go by the sun where the phone is: night once the sun's
 * centre is more than 0.833° below the horizon (the standard sunset definition). Before a
 * location fix is available, the time zone's meridian at the equator stands in, which puts
 * sunset near 18:00 and sunrise near 06:00 local time.
 */
object DayNight {
    data class Place(val lat: Double, val lng: Double)

    const val SUNSET_ELEVATION_DEG = -0.833

    fun isNight(epochMs: Long, place: Place?, utcOffsetMs: Long): Boolean {
        val where = place ?: standIn(utcOffsetMs)
        return sunElevationDeg(epochMs, where.lat, where.lng) < SUNSET_ELEVATION_DEG
    }

    /** The place a UTC offset stands for: the equator at the meridian that gives that zone's clock. */
    fun standIn(utcOffsetMs: Long): Place = Place(0.0, utcOffsetMs / 3_600_000.0 * 15.0)

    /**
     * Solar elevation in degrees for the given instant and place (NOAA low-precision formulas;
     * a few hundredths of a degree of error, far more than enough for sunrise/sunset).
     */
    fun sunElevationDeg(epochMs: Long, lat: Double, lng: Double): Double {
        val jd = epochMs / 86_400_000.0 + 2440587.5
        val t = (jd - 2451545.0) / 36525.0

        val l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)) % 360.0
        val m = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val mr = Math.toRadians(m)
        val c = Math.sin(mr) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            Math.sin(2 * mr) * (0.019993 - 0.000101 * t) +
            Math.sin(3 * mr) * 0.000289
        val trueLong = l0 + c
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLong - 0.00569 - 0.00478 * Math.sin(Math.toRadians(omega))

        val eps0 = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val eps = eps0 + 0.00256 * Math.cos(Math.toRadians(omega))
        val decl = Math.asin(Math.sin(Math.toRadians(eps)) * Math.sin(Math.toRadians(lambda)))

        // Equation of time, minutes.
        val y = Math.tan(Math.toRadians(eps / 2.0))
        val y2 = y * y
        val l0r = Math.toRadians(l0)
        val eqTimeMin = 4.0 * Math.toDegrees(
            y2 * Math.sin(2 * l0r) - 2 * e * Math.sin(mr) + 4 * e * y2 * Math.sin(mr) * Math.cos(2 * l0r) -
                0.5 * y2 * y2 * Math.sin(4 * l0r) - 1.25 * e * e * Math.sin(2 * mr)
        )

        val dayMs = ((epochMs % 86_400_000L) + 86_400_000L) % 86_400_000L
        val utcMinutes = dayMs / 60_000.0
        val trueSolarMinutes = ((utcMinutes + eqTimeMin + 4.0 * lng) % 1440.0 + 1440.0) % 1440.0
        val hourAngle = Math.toRadians(trueSolarMinutes / 4.0 - 180.0)

        val latR = Math.toRadians(lat)
        val sinElev = Math.sin(latR) * Math.sin(decl) + Math.cos(latR) * Math.cos(decl) * Math.cos(hourAngle)
        return Math.toDegrees(Math.asin(sinElev.coerceIn(-1.0, 1.0)))
    }
}
