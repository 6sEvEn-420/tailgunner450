package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Focused pure tests for Stage 3 wiring helpers:
 * - Image.timestamp (CLOCK_MONOTONIC ns) -> elapsedRealtime ms conversion and invalid fallback;
 * - guidance evidence kept beside NavInfo without changing its equality;
 * - native route-card field fallback for MAP_STALE / GUIDANCE_STALE / LINK_DOWN.
 */
class StaleNavigationPureTest {

    // ------------------------------------------------------------------ frame timestamp conversion

    @Test
    fun imageTimestampMapsMonotonicNsOntoElapsedRealtimeMs() {
        // Imagine the phone slept 200 s since boot: elapsedRealtime is 200 s ahead of nanoTime.
        val monoNowNs = 1_000_000_000_000_000L
        val elapsedNowNs = 1_200_000_000_000_000L
        val frameTsNs = monoNowNs - 50_000_000L // frame produced 50 ms before now

        val converted = mapFrameElapsedMs(frameTsNs, elapsedNowNs, monoNowNs)

        assertEquals(1_199_999_950L, converted)
        // Not a naive timestampNs / 1e6 (which would be 200,000,000 ms off here).
        assertFalse(converted == frameTsNs / 1_000_000L)
    }

    @Test
    fun imageTimestampAtNowIsCurrentElapsedRealtime() {
        val monoNowNs = 2_500_000_000_000L
        val elapsedNowNs = 3_000_000_000_000L
        assertEquals(elapsedNowNs / 1_000_000L, mapFrameElapsedMs(monoNowNs, elapsedNowNs, monoNowNs))
    }

    @Test
    fun zeroNegativeAndFutureImageTimestampsFallBackToNow() {
        val monoNowNs = 1_000_000_000_000_000L
        val elapsedNowNs = 1_200_000_000_000_000L
        val nowMs = elapsedNowNs / 1_000_000L
        assertEquals(nowMs, mapFrameElapsedMs(0L, elapsedNowNs, monoNowNs))
        assertEquals(nowMs, mapFrameElapsedMs(-123L, elapsedNowNs, monoNowNs))
        assertEquals(nowMs, mapFrameElapsedMs(monoNowNs + 1L, elapsedNowNs, monoNowNs))
    }

    @Test
    fun convertedNewFrameClearsMapExpectationOnTheElapsedClock() {
        val monoNowNs = 1_000_000_000_000_000L
        val elapsedNowNs = 1_200_000_000_000_000L
        val map = MapFreshnessCore()
        val expectedAtMs = 1_199_999_900L // expectation created 100 ms before now
        map.expect(expectedAtMs)
        assertEquals(MapFreshness.UPDATING, map.state(expectedAtMs + 1_500))

        val frameAtMs = mapFrameElapsedMs(monoNowNs - 20_000_000L, elapsedNowNs, monoNowNs)
        assertTrue(map.onFrame(frameAtMs))
        assertEquals(MapFreshness.LIVE, map.state(expectedAtMs + 1_500))

        // A held/replayed frame (same timestamp) never clears another expectation.
        map.expect(expectedAtMs + 2_000)
        assertFalse(map.onFrame(frameAtMs))
        assertEquals(MapFreshness.UPDATING, map.state(expectedAtMs + 2_500))
    }

    // ------------------------------------------------------------------ guidance timestamp beside NavInfo

    @Test
    fun acceptedGuidanceUpdatesFreshnessWithoutChangingNavInfoEquality() {
        val t0 = 5_000_000L
        try {
            CompanionBus.clearGuidanceFreshness()
            val nav = NavInfo(active = true, instruction = "Turn right onto Main Rd", road = "Main Rd")
            CompanionBus.nav.value = nav
            val before = CompanionBus.nav.value

            CompanionBus.noteGuidance(t0)
            assertEquals(before, CompanionBus.nav.value)
            assertEquals(nav, CompanionBus.nav.value)

            // Time alone, and stationary fixes, never turn guidance stale.
            assertFalse(CompanionBus.guidanceStaleAt(t0 + 600_000))
            for (i in 1..6) CompanionBus.noteFix(t0 + i * 1_000L, 5f, 0f)
            assertFalse(CompanionBus.guidanceStaleAt(t0 + 10_001))

            // Fresh notification, then 10 m/s for 6 s = 60 m of accepted motion; stale only
            // after strictly more than 10 s since that accepted notification.
            val movedFrom = t0 + 11_000L
            CompanionBus.noteGuidance(movedFrom)
            for (i in 1..6) CompanionBus.noteFix(movedFrom + i * 1_000L, 5f, 10f)
            assertFalse(CompanionBus.guidanceStaleAt(movedFrom + 10_000))
            assertTrue(CompanionBus.guidanceStaleAt(movedFrom + 10_001))

            // A fresh accepted notification resets both the timer and the motion count.
            CompanionBus.noteGuidance(movedFrom + 11_000)
            assertFalse(CompanionBus.guidanceStaleAt(movedFrom + 11_001))
            assertFalse(CompanionBus.guidanceStaleAt(movedFrom + 60_000))

            CompanionBus.clearGuidanceFreshness()
            assertFalse(CompanionBus.guidanceStaleAt(t0 + 120_000))
        } finally {
            CompanionBus.nav.value = NavInfo()
            CompanionBus.clearGuidanceFreshness()
        }
    }

    // ------------------------------------------------------------------ route-card fallback

    private val etaEpochMs = 1_800_000_000_000L
    private val nowMs = 1_700_000_000_000L
    private val nav = NavInfo(
        active = true,
        instruction = "120 m → Turn right onto Main Rd",
        road = "Main Rd",
        kind = "right",
        glyph = 0x15,
        turnMeters = 120,
        remainingMeters = 5420,
        etaEpochMs = etaEpochMs
    )

    private fun fields(
        health: RideHealthState,
        navInfo: NavInfo = nav,
        mapOnDash: Boolean = true,
        fmt: SimpleDateFormat,
        now: Long = nowMs
    ): DashMessages.NavFields = buildNavFieldsFor(navInfo, health, mapOnDash, now, fmt)

    @Test
    fun liveAndUpdatingRouteCardsKeepNavigationValues() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val fmt = SimpleDateFormat("HHmm", Locale.US)
            val eta = fmt.format(Date(etaEpochMs))
            for (health in listOf(RideHealthState.LIVE, RideHealthState.UPDATING)) {
                val f = fields(health, fmt = fmt)
                assertEquals("Main Rd", f.title)
                assertEquals(DashMessages.GLYPH_NONE, f.glyph)
                assertEquals(DashMessages.UNIT_METERS, f.turnUnit)
                assertEquals(54, f.totalDist) // 5420 m -> 54.2 km rounded to tenths
                assertEquals(DashMessages.UNIT_KM_TENTHS, f.totalUnit)
                assertEquals(eta, f.etaHHMM)
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun staleMapGuidanceAndLinkDownFallBackToExistingNonNavigationValues() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val fmt = SimpleDateFormat("HHmm", Locale.US)
            val nowHHmm = fmt.format(Date(nowMs))
            for (health in listOf(
                RideHealthState.MAP_STALE,
                RideHealthState.GUIDANCE_STALE,
                RideHealthState.LINK_DOWN
            )) {
                val f = fields(health, fmt = fmt)
                assertEquals(health.name, "TailGunner", f.title)
                assertEquals(DashMessages.GLYPH_NONE, f.glyph)
                assertEquals(DashMessages.UNIT_METERS, f.turnUnit)
                assertEquals(0, f.totalDist)
                assertEquals(DashMessages.UNIT_KM_TENTHS, f.totalUnit)
                assertEquals(nowHHmm, f.etaHHMM)
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun routeCardFallsBackWhenNavigationIsNotBeingProjected() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val fmt = SimpleDateFormat("HHmm", Locale.US)
            val nowHHmm = fmt.format(Date(nowMs))
            val offDash = fields(RideHealthState.LIVE, mapOnDash = false, fmt = fmt)
            assertEquals("TailGunner", offDash.title)
            assertEquals(0, offDash.totalDist)
            assertEquals(nowHHmm, offDash.etaHHMM)

            val inactiveNav = fields(RideHealthState.LIVE, navInfo = NavInfo(), fmt = fmt)
            assertEquals("TailGunner", inactiveNav.title)
            assertEquals(0, inactiveNav.totalDist)
            assertEquals(nowHHmm, inactiveNav.etaHHMM)
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun routeCardKeepsExistingDistanceUnitsAndEtaFallback() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            val fmt = SimpleDateFormat("HHmm", Locale.US)
            val nowHHmm = fmt.format(Date(nowMs))

            val shortNav = fields(RideHealthState.LIVE, navInfo = nav.copy(remainingMeters = 450), fmt = fmt)
            assertEquals(450, shortNav.totalDist)
            assertEquals(DashMessages.UNIT_METERS, shortNav.totalUnit)

            val noEta = fields(RideHealthState.LIVE, navInfo = nav.copy(etaEpochMs = null), fmt = fmt)
            assertEquals(nowHHmm, noEta.etaHHMM)

            val noDistance = fields(RideHealthState.LIVE, navInfo = nav.copy(remainingMeters = null), fmt = fmt)
            assertEquals(0, noDistance.totalDist)
            assertEquals(DashMessages.UNIT_KM_TENTHS, noDistance.totalUnit)
        } finally {
            TimeZone.setDefault(original)
        }
    }
}
