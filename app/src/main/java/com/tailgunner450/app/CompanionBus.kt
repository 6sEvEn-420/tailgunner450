package com.tailgunner450.app

import kotlinx.coroutines.flow.MutableStateFlow

/** What Google Maps is telling us through its navigation notification. */
data class NavInfo(
    val active: Boolean = false,
    val instruction: String = "",
    val road: String = "",
    /** Canonical TailGunner Line manoeuvre name from [ManeuverSpec], e.g. "left", "keep_right", "roundabout_exit_3". */
    val kind: String = "straight",
    /** K1G catalog approximation of [kind] for bookkeeping/tests; never sent (the wire card always uses 0xFF). */
    val glyph: Int = 0x09,
    val turnMeters: Int = 0,
    val remainingMeters: Int? = null,
    val etaEpochMs: Long? = null
)

data class MediaInfo(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val playing: Boolean = false,
    val packageName: String = "",
    val available: Boolean = false,
    /** Latest PlaybackState position in ms, valid at [positionAtWallMs] while playing. */
    val positionMs: Long = 0L,
    /** Track length in ms; 0 means unknown (live stream) and hides the progress hairline. */
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val positionAtWallMs: Long = 0L
)

enum class CallPhase { IDLE, RINGING, ACTIVE }

data class CallInfo(
    val phase: CallPhase = CallPhase.IDLE,
    val caller: String = "",
    val startedAt: Long = 0L
)

/** Summary of call-category notifications, used for caller names and as a no-permission fallback. */
data class CallNotice(
    val ringing: Boolean = false,
    val ongoing: Boolean = false,
    val caller: String = "",
    val fromSelf: Boolean = false,
    val at: Long = 0L
)

/**
 * In-process event bus shared by the notification listener, the ride service and Compose.
 * Nothing here is persisted or uploaded; caller names and media metadata stay in memory.
 */
object CompanionBus {
    val nav = MutableStateFlow(NavInfo())
    val media = MutableStateFlow(MediaInfo())
    /** Cover art for the current track; only [AlbumArtStore] writes this. */
    val albumArt = MutableStateFlow(AlbumArt())
    val call = MutableStateFlow(CallInfo())
    val callNotice = MutableStateFlow(CallNotice())

    /**
     * Guidance liveness evidence shared by the notification listener (accepted Maps navigation
     * notifications), the ride service (existing location callbacks) and the renderer/route card
     * (staleness check). Kept outside [NavInfo] so guidance timestamps never change its equality
     * or cause extra Compose recompositions. Replaced on [clearTransient] so a new ride starts with
     * no evidence.
     */
    @Volatile private var guidanceFreshness = GuidanceFreshnessCore()

    /** A Maps navigation notification was accepted at [nowElapsedMs] (elapsedRealtime clock). */
    fun noteGuidance(nowElapsedMs: Long) {
        guidanceFreshness.onGuidance(nowElapsedMs)
    }

    /** An already-obtained fix is offered as motion evidence (no location is ever requested here). */
    fun noteFix(atMs: Long, accuracyM: Float, speedMps: Float) {
        guidanceFreshness.onFix(atMs, accuracyM, speedMps)
    }

    /** True only when accepted evidence proves guidance is both old and left behind by motion. */
    fun guidanceStaleAt(nowElapsedMs: Long): Boolean = guidanceFreshness.isStale(nowElapsedMs)

    /** Drop all guidance evidence (disconnect, navigation removal, ride teardown). */
    fun clearGuidanceFreshness() {
        guidanceFreshness = GuidanceFreshnessCore()
    }

    fun clearTransient() {
        nav.value = NavInfo()
        media.value = MediaInfo()
        // Clear through the store so its in-flight decode and cached current key reset with the flow.
        AlbumArtStore.reset(evictCache = true)
        call.value = CallInfo()
        callNotice.value = CallNotice()
        clearGuidanceFreshness()
    }
}
