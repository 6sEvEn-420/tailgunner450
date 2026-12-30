package com.tailgunner450.app

/**
 * Freshness of projected map content, as far as the app can prove it (unit tests in RideHealthTest).
 *
 *  - [LIVE]       nothing is pending: the last map frame is trusted.
 *  - [UPDATING]   Maps was asked for a redraw and less than 2 s have passed.
 *  - [MAP_STALE]  Maps was asked for a redraw and 2 s have passed without an actual new frame.
 */
enum class MapFreshness { LIVE, UPDATING, MAP_STALE }

/**
 * Pure map expectation / freshness rules. No Android or Map imports; the caller supplies the
 * monotonic timestamps it already has.
 *
 * The hidden Maps display's ImageReader keeps handing back its last frame forever, so a frame
 * exists does not mean the map repainted. Whenever something asks Maps to redraw (a compass tap,
 * a zoom, a new route), call [expect]. The next actual frame - one whose own image timestamp is
 * newer than every frame reported so far - clears the expectation via [onFrame].
 *
 * Why the race allowance: the frame may have been produced just before the redraw was requested
 * and only reach the render loop just after [expect]. A frame stamped up to
 * [RACE_ALLOWANCE_MS] before the expectation therefore still counts. A frame already handed to
 * [onFrame] before the expectation, or an old frame older than the allowance, never counts.
 *
 * Repeated [expect] calls while one is outstanding (including once it is already [MAP_STALE]) do
 * not move the deadline: the UI must not be able to look fresh by asking again. Only a qualifying
 * new frame clears the expectation; [invalidate] drops it when the Maps task is lost or a redraw
 * is no longer expected, so it falls back to [MapFreshness.LIVE] instead of becoming stale.
 *
 * Tiny fixed state, no allocation in steady state, safe to call from different threads.
 */
class MapFreshnessCore {
    private var hasExpectation = false
    private var expectedAtMs = 0L
    private var lastFrameAtMs = Long.MIN_VALUE

    /** True while an expectation is waiting for an actual new frame. */
    val isExpecting: Boolean
        @Synchronized get() = hasExpectation

    /**
     * Maps was asked to redraw at [nowMs] (same monotonic clock as [state] and [onFrame]).
     * Ignored while an expectation is already outstanding, so the original deadline stands.
     */
    @Synchronized
    fun expect(nowMs: Long) {
        if (hasExpectation) return
        hasExpectation = true
        expectedAtMs = nowMs
    }

    /**
     * Reports a map frame stamped [frameAtMs] (the frame/image timestamp, not the poll time;
     * same monotonic clock as [expect]). Returns true only when this frame is an actual new frame
     * that clears a pending expectation.
     *
     * Frames with a timestamp not newer than the last frame already reported (replays, duplicates,
     * out-of-order) are ignored. A new frame clears the expectation when its timestamp is at or
     * after `expectedAtMs - RACE_ALLOWANCE_MS`; an older frame still advances the seen timestamp
     * but leaves the expectation pending.
     */
    @Synchronized
    fun onFrame(frameAtMs: Long): Boolean {
        if (frameAtMs <= lastFrameAtMs) return false
        lastFrameAtMs = frameAtMs
        if (!hasExpectation || frameAtMs < expectedAtMs - RACE_ALLOWANCE_MS) return false
        hasExpectation = false
        return true
    }

    /** Task loss or abandoned redraw: drop any pending expectation without marking it stale. */
    @Synchronized
    fun invalidate() {
        hasExpectation = false
    }

    /**
     * Freshness at [nowMs]. With nothing pending this is [MapFreshness.LIVE]; otherwise
     * [MapFreshness.UPDATING] under 2 s and [MapFreshness.MAP_STALE] at 2 s or more.
     */
    @Synchronized
    fun state(nowMs: Long): MapFreshness {
        if (!hasExpectation) return MapFreshness.LIVE
        return if (nowMs - expectedAtMs < STALE_AFTER_MS) {
            MapFreshness.UPDATING
        } else {
            MapFreshness.MAP_STALE
        }
    }

    companion object {
        /** Waiting this long for the expected new frame marks the map stale. */
        const val STALE_AFTER_MS = 2_000L

        /** An in-flight frame produced this long before the expectation still counts as new. */
        const val RACE_ALLOWANCE_MS = 750L
    }
}

/**
 * Pure guidance freshness rules (unit tests in RideHealthTest).
 *
 * Guidance is stale only when both are true:
 *  - more than [STALE_AFTER_MS] (10 s) have passed since the last guidance update, and
 *  - the rider has moved at least [STALE_AFTER_METERS] (60 m) since that update.
 *
 * The motion half needs evidence. The caller feeds it optional, already-obtained accurate fixes
 * through [onFix]; this core never requests a location, registers a listener or logs coordinates.
 * Without accepted evidence it stays fresh however long the wait, so no permission or bad fix can
 * raise a false GUIDANCE_STALE. A stopped rider (zero speed) also stays fresh past 10 s.
 *
 * Fix evidence is accepted only when its horizontal accuracy is 0..[ACCURATE_FIX_MAX_M] metres and
 * its speed is finite and non-negative (NaN/negative when the fix has no speed). Each accepted
 * fix adds `speed * elapsed time` since the previous accepted anchor (or since the guidance update,
 * whichever is later). Inaccurate, speed-less, duplicate and out-of-order fixes are ignored.
 *
 * Tiny fixed state, no allocation in steady state, safe to call from different threads.
 */
class GuidanceFreshnessCore {
    private var guidanceAtMs = NO_TIME
    private var anchorAtMs = NO_TIME
    private var movedMeters = 0.0

    /**
     * A fresh guidance update arrived at [nowMs] (same monotonic clock as [onFix] and [isStale]).
     * Restarts the 10 s clock and clears the motion counted since the previous update. Motion
     * after this point is measured from here.
     */
    @Synchronized
    fun onGuidance(nowMs: Long) {
        guidanceAtMs = nowMs
        movedMeters = 0.0
        if (anchorAtMs == NO_TIME || anchorAtMs < nowMs) anchorAtMs = nowMs
    }

    /**
     * Optional accurate-fix evidence supplied by the caller: [atMs] when the fix was taken,
     * [accuracyM] its horizontal accuracy in metres, [speedMps] its ground speed in m/s (NaN when
     * unavailable). Inaccurate or incomplete fixes are ignored and add no motion.
     */
    @Synchronized
    fun onFix(atMs: Long, accuracyM: Float, speedMps: Float) {
        if (!(accuracyM >= 0f && accuracyM <= ACCURATE_FIX_MAX_M)) return
        if (!(speedMps.isFinite() && speedMps >= 0f)) return
        if (anchorAtMs == NO_TIME) {
            anchorAtMs = atMs
            return
        }
        val dtMs = atMs - anchorAtMs
        if (dtMs <= 0L) return
        movedMeters += speedMps.toDouble() * (dtMs / 1000.0)
        anchorAtMs = atMs
    }

    /**
     * True only when guidance was last updated strictly more than 10 s before [nowMs] and accepted
     * fix evidence shows at least 60 m of motion since that update. False before any guidance
     * update and whenever the motion evidence is missing.
     */
    @Synchronized
    fun isStale(nowMs: Long): Boolean {
        if (guidanceAtMs == NO_TIME) return false
        return nowMs - guidanceAtMs > STALE_AFTER_MS && movedMeters >= STALE_AFTER_METERS
    }

    companion object {
        /** Guidance must be older than this before it can be stale. */
        const val STALE_AFTER_MS = 10_000L

        /** Motion since the last guidance update needed before it can be stale. */
        const val STALE_AFTER_METERS = 60.0

        /** Fixes with horizontal accuracy worse than this are not evidence. */
        const val ACCURATE_FIX_MAX_M = 25f

        private const val NO_TIME = Long.MIN_VALUE
    }
}

/** Overall ride safety state, from the intentional off state and most urgent fault to healthy. */
enum class RideHealthState { OFF_DASH, LINK_DOWN, MAP_STALE, GUIDANCE_STALE, UPDATING, LIVE }

/**
 * Overall safety precedence for the ride screen (unit tests in RideHealthTest), pure and stateless.
 *
 *  - [RideHealthState.OFF_DASH] is intentional: Maps is not meant to be on the dash (rider confirmed
 *    the dash exit, or navigation is not projecting). It is chosen first so an intentional exit is
 *    never reported as a fault, even if the link, map or guidance is also down or stale.
 *  - While projecting, [RideHealthState.LINK_DOWN] is the highest fault: nothing else on the dash
 *    can be trusted if the link is not up.
 *  - Then [RideHealthState.MAP_STALE] (the map itself is not repainting), then
 *    [RideHealthState.GUIDANCE_STALE] (map is fine but guidance is not keeping up with motion),
 *    then [RideHealthState.UPDATING] (a redraw is in flight inside its 2 s window), then
 *    [RideHealthState.LIVE].
 */
object RideHealth {
    fun state(
        projecting: Boolean,
        linkUp: Boolean,
        mapFreshness: MapFreshness,
        guidanceStale: Boolean
    ): RideHealthState = when {
        !projecting -> RideHealthState.OFF_DASH
        !linkUp -> RideHealthState.LINK_DOWN
        mapFreshness == MapFreshness.MAP_STALE -> RideHealthState.MAP_STALE
        guidanceStale -> RideHealthState.GUIDANCE_STALE
        mapFreshness == MapFreshness.UPDATING -> RideHealthState.UPDATING
        else -> RideHealthState.LIVE
    }
}
