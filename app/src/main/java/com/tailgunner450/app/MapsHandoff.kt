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

    fun retryDelayMs(failures: Int): Long = if (failures <= 1) 5_000L else 15_000L

    fun autoRetriesLeft(failures: Int): Boolean = failures < MAX_AUTO_ATTEMPTS

    /** True once guidance has stayed away past the grace window. [inactiveSinceMs] is 0 while live. */
    fun giveBackDue(inactiveSinceMs: Long, nowMs: Long): Boolean =
        inactiveSinceMs > 0L && nowMs - inactiveSinceMs >= NAV_LOSS_GRACE_MS

    /** True when `am display move-stack` / the helper reported a refusal instead of succeeding. */
    fun moveFailed(output: String): Boolean {
        val s = output.lowercase()
        return s.contains("error") || s.contains("exception") || s.contains("denied") || s.contains("not allowed")
    }
}
