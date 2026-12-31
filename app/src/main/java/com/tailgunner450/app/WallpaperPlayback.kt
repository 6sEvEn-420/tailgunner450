package com.tailgunner450.app

/** A rider-supplied wallpaper: a still photo or a short muted MP4 loop. */
enum class WallpaperKind { PHOTO, VIDEO }

/**
 * One entry in the local wallpaper library. Photos are downscaled JPEGs stored under
 * `files/wallpapers/`; videos keep their original MP4 plus a 1052x600 poster JPEG used for the
 * still frame and as the fallback when a decoder is unavailable.
 */
data class WallpaperItem(
    val id: String,
    val kind: WallpaperKind,
    val fileName: String,
    val durationMs: Long = 0L,
    val aspect: Float = 1.7533333f,
    val addedAt: Long = 0L
)

/**
 * Pure playback schedule shared by the dash renderer, the phone preview and the unit tests.
 *
 * A library plays in import order as one looping playlist: each photo holds for the rider's
 * photo interval, and each video plays its full length (at most 30 seconds). With motion off, only
 * the first entry is shown as a still. The same schedule feeds the 526x300 dash stream at <= 6 fps
 * and the live phone preview, so both agree on what should be on the glass.
 */
object WallpaperPlayback {
    const val MAX_ITEMS = 8
    const val DEFAULT_INTERVAL_SEC = 20
    const val MIN_INTERVAL_SEC = 10
    const val MAX_INTERVAL_SEC = 60
    const val MIN_VIDEO_MS = 400L
    const val MAX_VIDEO_MS = 30_000L
    const val DEFAULT_VIDEO_MS = 10_000L
    val INTERVAL_OPTIONS = listOf(10, 20, 40, 60)

    data class Slot(
        val index: Int,
        val elapsedMs: Long,
        val slotMs: Long,
        val cycleMs: Long
    )

    fun normalizeInterval(sec: Int): Int = sec.coerceIn(MIN_INTERVAL_SEC, MAX_INTERVAL_SEC)

    fun slotMs(item: WallpaperItem, intervalSec: Int): Long =
        if (item.kind == WallpaperKind.PHOTO) normalizeInterval(intervalSec) * 1000L
        else item.durationMs.coerceIn(MIN_VIDEO_MS, MAX_VIDEO_MS)

    fun cycleMs(items: List<WallpaperItem>, intervalSec: Int): Long =
        items.sumOf { slotMs(it, intervalSec) }

    /** Where [phaseMs] falls in the playlist, or null when the library is empty. */
    fun locate(items: List<WallpaperItem>, phaseMs: Long, intervalSec: Int): Slot? {
        if (items.isEmpty()) return null
        val cycle = cycleMs(items, intervalSec)
        if (cycle <= 0L) return null
        var t = Math.floorMod(phaseMs, cycle)
        for (i in items.indices) {
            val slot = slotMs(items[i], intervalSec)
            if (t < slot) return Slot(index = i, elapsedMs = t, slotMs = slot, cycleMs = cycle)
            t -= slot
        }
        return Slot(index = 0, elapsedMs = 0L, slotMs = slotMs(items.first(), intervalSec), cycleMs = cycle)
    }

    /**
     * True when a custom library actually changes over time: more than one entry (a slideshow)
     * or at least one video. A single photo is a still even with motion enabled.
     */
    fun hasMotion(items: List<WallpaperItem>): Boolean =
        items.size > 1 || items.any { it.kind == WallpaperKind.VIDEO }

    /**
     * The phone preview draws the live wallpaper backdrop under its overlay only when motion is
     * enabled for Full mode and the custom library has something to animate.
     */
    fun livePreview(
        items: List<WallpaperItem>,
        liveDashWallpaper: Boolean,
        dashMode: DashMode,
        nowPlaying: Boolean,
        navigating: Boolean
    ): Boolean = liveDashWallpaper && dashMode == DashMode.FULL && !nowPlaying && !navigating &&
        items.isNotEmpty() && hasMotion(items)

    /** Compact duration label for the library strip, e.g. "0:16". */
    fun clock(durationMs: Long): String {
        val total = (durationMs.coerceAtLeast(0L) + 500L) / 1000L
        return "%d:%02d".format(total / 60L, total % 60L)
    }
}
