package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperPlaybackTest {
    private fun photo(id: String) = WallpaperItem(id, WallpaperKind.PHOTO, "$id.jpg")
    private fun video(id: String, durationMs: Long) =
        WallpaperItem(id, WallpaperKind.VIDEO, "$id.mp4", durationMs = durationMs, aspect = 16f / 9f)

    @Test
    fun slideshowAndVideoPlayInImportOrderThenWrap() {
        val items = listOf(photo("a"), video("b", 16_000L), photo("c"))
        val interval = 20
        assertEquals(56_000L, WallpaperPlayback.cycleMs(items, interval))

        val first = WallpaperPlayback.locate(items, 0L, interval)!!
        assertEquals(0, first.index)
        assertEquals(0L, first.elapsedMs)
        assertEquals(20_000L, first.slotMs)
        assertEquals(56_000L, first.cycleMs)

        assertEquals(0, WallpaperPlayback.locate(items, 19_999L, interval)!!.index)

        val clip = WallpaperPlayback.locate(items, 20_000L, interval)!!
        assertEquals(1, clip.index)
        assertEquals(0L, clip.elapsedMs)
        assertEquals(16_000L, clip.slotMs)
        assertEquals(15_999L, WallpaperPlayback.locate(items, 35_999L, interval)!!.elapsedMs)

        val third = WallpaperPlayback.locate(items, 36_000L, interval)!!
        assertEquals(2, third.index)
        assertEquals(0L, third.elapsedMs)
        assertEquals(20_000L, third.slotMs)

        val wrapped = WallpaperPlayback.locate(items, 56_000L, interval)!!
        assertEquals(0, wrapped.index)
        assertEquals(0L, wrapped.elapsedMs)

        val negative = WallpaperPlayback.locate(items, -1L, interval)!!
        assertEquals(2, negative.index)
        assertEquals(19_999L, negative.elapsedMs)
    }

    @Test
    fun singleVideoLoopsAtItsExactLength() {
        val items = listOf(video("v", 16_000L))
        assertEquals(16_000L, WallpaperPlayback.cycleMs(items, 20))
        assertEquals(15_999L, WallpaperPlayback.locate(items, 15_999L, 20)!!.elapsedMs)
        val again = WallpaperPlayback.locate(items, 16_000L, 20)!!
        assertEquals(0, again.index)
        assertEquals(0L, again.elapsedMs)
        assertNull(WallpaperPlayback.locate(emptyList(), 0L, 20))
    }

    @Test
    fun intervalSettingClampsAndChangesPhotoSlotsOnly() {
        val items = listOf(photo("a"), video("v", 12_000L))
        assertEquals(10, WallpaperPlayback.normalizeInterval(2))
        assertEquals(60, WallpaperPlayback.normalizeInterval(600))
        assertEquals(20, WallpaperPlayback.normalizeInterval(20))
        assertEquals(10_000L, WallpaperPlayback.slotMs(items[0], 1))
        assertEquals(60_000L, WallpaperPlayback.slotMs(items[0], 999))
        assertEquals(12_000L, WallpaperPlayback.slotMs(items[1], 60))
    }

    @Test
    fun livePreviewRequiresMotionFullModeAndNoForegroundTakeover() {
        val onePhoto = listOf(photo("a"))
        val twoPhotos = listOf(photo("a"), photo("b"))
        val oneVideo = listOf(video("v", 16_000L))

        assertFalse(WallpaperPlayback.hasMotion(emptyList()))
        assertFalse(WallpaperPlayback.hasMotion(onePhoto))
        assertTrue(WallpaperPlayback.hasMotion(twoPhotos))
        assertTrue(WallpaperPlayback.hasMotion(oneVideo))

        assertTrue(WallpaperPlayback.livePreview(twoPhotos, true, DashMode.FULL, nowPlaying = false, navigating = false))
        assertTrue(WallpaperPlayback.livePreview(oneVideo, true, DashMode.FULL, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(onePhoto, true, DashMode.FULL, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(emptyList(), true, DashMode.FULL, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(twoPhotos, false, DashMode.FULL, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(twoPhotos, true, DashMode.CITY, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(twoPhotos, true, DashMode.MINIMAL, nowPlaying = false, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(twoPhotos, true, DashMode.FULL, nowPlaying = true, navigating = false))
        assertFalse(WallpaperPlayback.livePreview(twoPhotos, true, DashMode.FULL, nowPlaying = false, navigating = true))
    }

    @Test
    fun clockFormatsDurations() {
        assertEquals("0:16", WallpaperPlayback.clock(16_000L))
        assertEquals("0:30", WallpaperPlayback.clock(29_999L + 1L))
        assertEquals("0:00", WallpaperPlayback.clock(-5L))
    }
}
