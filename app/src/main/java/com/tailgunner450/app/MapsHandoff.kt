package com.tailgunner450.app

/**
 * Pure timing rules for moving Google Maps between the phone panel and the hidden dash display.
 * Kept separate from [RideService] so the anti-flicker window and failure backoff can be unit
 * tested without Android services. No state, no allocation on the hot path.
 */
internal object MapsHandoff {
    /**
     * How long a missing Maps navigation notification is tolerated before Maps is handed back to
     * the phone. Maps briefly removes and re-posts its live-guidance notification while rerouting
     * or changing screen state; a hand-back on that blip makes the phone jump to Maps and back.
     */
    const val NAV_LOSS_GRACE_MS = 2_500L

    /** How long to wait for `am display move-stack` to show up in the task list. */
    const val MOVE_VERIFY_TIMEOUT_MS = 1_500L
    const val MOVE_VERIFY_POLL_MS = 250L

    /**
     * How often a projected ride re-reads the task list to confirm Maps is still on the hidden
     * display. Each read spawns `am stack list`, so this is deliberately slow: notification loss
     * still hands back within [NAV_LOSS_GRACE_MS], and stale maps are flagged by the frame watchdog.
     */
    const val TASK_CHECK_INTERVAL_MS = 30_000L

    /** After this many failed take-overs, stop automatic retries until a new navigation or manual request. */
    const val MAX_AUTO_ATTEMPTS = 2

    /**
     * How often the monitor asks the helper whether Google Maps is the focused window on the
     * phone's own display, until the rider has opened Maps this ride and the Layers check has had
     * its attempt. Each probe is a `dumpsys window` in the helper, so it stays deliberately slow.
     */
    const val PHONE_PROBE_INTERVAL_MS = 2_000L

    /**
     * How long after the monitor starts a navigation notification must appear before it counts as
     * a navigation the rider just started: notifications already posted at Start ride (or
     * re-delivered when the listener connects a moment later) are leftovers, not a fresh start.
     */
    const val NAV_START_SETTLE_MS = 3_000L

    /**
     * A new navigation (notification inactive, then active) seen after the settle window arms
     * automatic projection even if the rider locked the screen before a foreground probe ran.
     */
    fun freshNavArmsProjection(navActive: Boolean, prevNavActive: Boolean, sinceMonitorStartMs: Long): Boolean =
        navActive && !prevNavActive && sinceMonitorStartMs >= NAV_START_SETTLE_MS

    fun retryDelayMs(failures: Int): Long = if (failures <= 1) 5_000L else 15_000L

    fun autoRetriesLeft(failures: Int): Boolean = failures < MAX_AUTO_ATTEMPTS

    /**
     * Whether navigation running on the phone may be moved to the hidden display now.
     *
     * Automatic projection needs both the rider's Auto-project setting and a Google Maps the
     * rider brought to the phone's foreground during this ride: a leftover navigation
     * notification after Start ride can never pull Maps onto the dash on its own. An explicit
     * "Project Maps now" works without either, until the rider hands Maps back ([manualReturn]).
     */
    fun mayProject(
        autoProject: Boolean,
        manualProject: Boolean,
        manualReturn: Boolean,
        riderOpenedMaps: Boolean
    ): Boolean {
        if (manualReturn) return false
        if (manualProject) return true
        return autoProject && riderOpenedMaps
    }

    /**
     * The once-per-Maps-process Layers check only runs while Maps is already the focused window
     * on the phone (the rider opened it) and is not navigating, once per foreground visit. It
     * never opens Maps by itself.
     */
    fun mayCheckLayers(
        phoneForeground: Boolean,
        navActive: Boolean,
        mapsOnDash: Boolean,
        visitChecked: Boolean
    ): Boolean = phoneForeground && !navActive && !mapsOnDash && !visitChecked

    /** True once guidance has stayed away past the grace window. [inactiveSinceMs] is 0 while live. */
    fun giveBackDue(inactiveSinceMs: Long, nowMs: Long): Boolean =
        inactiveSinceMs > 0L && nowMs - inactiveSinceMs >= NAV_LOSS_GRACE_MS

    /** True when `am display move-stack` / the helper reported a refusal instead of succeeding. */
    fun moveFailed(output: String): Boolean {
        val s = output.lowercase()
        return s.contains("error") || s.contains("exception") || s.contains("denied") || s.contains("not allowed")
    }
}
