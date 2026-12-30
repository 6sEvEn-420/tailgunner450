package com.tailgunner450.app

/**
 * How many schedule call cards should be based on the notification / telephony signals we have.
 *
 * Kept Android-free so the stale-notice rule is unit-tested:
 *  - A call-category notification can linger after the call ends, so a notice from another app is
 *    trusted for 15 s unless the live telephony callback confirms the call.
 *  - App-generated test calls (`fromSelf`) stay valid until TestCalls clears them.
 *  - Without READ_PHONE_STATE the notification fallback obeys the same freshness rule.
 */
object CallPolicy {
    const val NOTICE_FRESH_MS = 15_000L

    fun isFresh(notice: CallNotice, nowMs: Long): Boolean =
        notice.at > 0L && (notice.fromSelf || nowMs - notice.at < NOTICE_FRESH_MS)

    fun resolvePhase(
        telephonyRegistered: Boolean,
        telephonyState: Int,
        telephonyAt: Long,
        notice: CallNotice,
        nowMs: Long
    ): CallPhase {
        val fresh = isFresh(notice, nowMs)
        return if (telephonyRegistered) {
            when {
                telephonyState == 1 -> CallPhase.RINGING
                telephonyState == 2 -> CallPhase.ACTIVE
                fresh && notice.at > telephonyAt && notice.ringing -> CallPhase.RINGING
                fresh && notice.at > telephonyAt && notice.ongoing -> CallPhase.ACTIVE
                else -> CallPhase.IDLE
            }
        } else {
            when {
                fresh && notice.ringing -> CallPhase.RINGING
                fresh && notice.ongoing -> CallPhase.ACTIVE
                else -> CallPhase.IDLE
            }
        }
    }
}
