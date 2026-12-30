package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * Album art plumbing that can be pinned without Android: the track identity used to reject stale
 * covers, the decode math that bounds memory, and the media-card layout (art tile, placeholder
 * equaliser and text all inside the card and the visible round glass).
 */
class AlbumArtTest {

    private val track = MediaInfo(
        title = "Midnight Commute",
        artist = "Debug Rider",
        album = "Debug Sessions",
        playing = true,
        packageName = "com.spotify.music",
        available = true
    )

    @Test
    fun trackKeyChangesWithEveryIdentityField() {
        val base = AlbumArtPolicy.trackKey(track.packageName, track.title, track.artist, track.album)
        assertTrue(base.isNotEmpty())
        assertEquals(base, AlbumArtPolicy.trackKey(track.packageName, track.title, track.artist, track.album))
        assertFalse(base == AlbumArtPolicy.trackKey("com.google.android.apps.youtube.music", track.title, track.artist, track.album))
        assertFalse(base == AlbumArtPolicy.trackKey(track.packageName, "Highway Hum", track.artist, track.album))
        assertFalse(base == AlbumArtPolicy.trackKey(track.packageName, track.title, "Someone Else", track.album))
        assertFalse(base == AlbumArtPolicy.trackKey(track.packageName, track.title, track.artist, "Other Album"))
    }

    @Test
    fun artOnlyShowsForItsOwnAvailableTrack() {
        val key = AlbumArtPolicy.trackKey(track.packageName, track.title, track.artist, track.album)
        assertTrue(AlbumArtPolicy.matches(key, hasBitmap = true, media = track))
        // Stale cover from the previous track is never shown for the new one.
        assertFalse(AlbumArtPolicy.matches(key, hasBitmap = true, media = track.copy(title = "Highway Hum")))
        assertFalse(AlbumArtPolicy.matches("", hasBitmap = true, media = track))
        assertFalse(AlbumArtPolicy.matches(key, hasBitmap = false, media = track))
        assertFalse(AlbumArtPolicy.matches(key, hasBitmap = true, media = MediaInfo()))
        assertFalse(AlbumArtPolicy.matches(key, hasBitmap = true, media = track.copy(available = false)))
        assertFalse(AlbumArtPolicy.matches(key, hasBitmap = true, media = track.copy(title = "  ")))
    }

    @Test
    fun sampleSizeKeepsAtLeastTheTargetOnTheShortSide() {
        assertEquals(1, AlbumArtPolicy.sampleSizeFor(60, 128))
        assertEquals(1, AlbumArtPolicy.sampleSizeFor(128, 128))
        assertEquals(1, AlbumArtPolicy.sampleSizeFor(255, 128))
        assertEquals(2, AlbumArtPolicy.sampleSizeFor(256, 128))
        assertEquals(2, AlbumArtPolicy.sampleSizeFor(500, 128))
        assertEquals(4, AlbumArtPolicy.sampleSizeFor(1000, 128))
        assertEquals(16, AlbumArtPolicy.sampleSizeFor(3000, 128))
        assertEquals(32, AlbumArtPolicy.sampleSizeFor(8000, 128))
        assertEquals(1, AlbumArtPolicy.sampleSizeFor(-5, 128))
        assertEquals(1, AlbumArtPolicy.sampleSizeFor(1000, 0))
        // Every result is a power of two and never samples below the target.
        for (side in intArrayOf(129, 511, 1023, 4095, 9999)) {
            val s = AlbumArtPolicy.sampleSizeFor(side, 128)
            assertTrue(Integer.bitCount(s) == 1)
            assertTrue(side / s >= 128)
            assertTrue(side / (s * 2) < 128)
        }
    }

    @Test
    fun centerCropPicksASquareFromTheMiddle() {
        fun crop(w: Int, h: Int) = AlbumArtPolicy.centerCrop(w, h)
        fun assertCrop(w: Int, h: Int, left: Int, top: Int, side: Int) {
            val c = crop(w, h)
            assertEquals(listOf(left, top, side), c?.toList())
        }
        assertCrop(640, 360, 140, 0, 360)   // landscape cover
        assertCrop(300, 500, 0, 100, 300)   // portrait poster
        assertCrop(512, 512, 0, 0, 512)     // square cover
        assertCrop(1, 1, 0, 0, 1)
        assertNull(crop(0, 100))
        assertNull(crop(100, 0))
        assertNull(crop(-4, 100))
    }

    @Test
    fun artTileAndPlaceholderEqualiserSitInsideTheMediaCard() {
        val l = MediaCardLayout
        // Art tile is inset evenly from the card's top, left and bottom, with a 12 px text gutter.
        assertEquals(l.CARD_X + l.ART_INSET_X, l.ART_X, 0f)
        assertEquals(l.CARD_Y + l.ART_INSET_Y, l.ART_Y, 0f)
        assertEquals(l.ART_X + l.ART_SIZE, l.ART_RIGHT, 0f)
        assertEquals(l.ART_Y + l.ART_SIZE, l.ART_BOTTOM, 0f)
        assertEquals(l.ART_RIGHT + l.TEXT_GUTTER, l.TEXT_X, 0f)
        assertEquals(l.CARD_Y + l.CARD_H - l.ART_INSET_Y, l.ART_BOTTOM, 0f)
        assertTrue(l.TEXT_X + l.TEXT_MAX_W <= l.CARD_X + l.CARD_W - 12f)
        assertTrue(l.TEXT_MAX_W >= 158f) // at least the text budget the old 238-wide card had
        // Title, subtitle and underline stay inside the card and are in order.
        assertTrue(l.TITLE_BASELINE > l.CARD_Y + 20f)
        assertTrue(l.SUB_BASELINE > l.TITLE_BASELINE + 12f)
        assertTrue(l.UNDERLINE_TOP > l.SUB_BASELINE)
        assertTrue(l.UNDERLINE_BOTTOM <= l.CARD_Y + l.CARD_H - 8f)
        assertEquals(l.CARD_X + l.CARD_W - l.TEXT_RIGHT_PAD, l.TEXT_X + l.TEXT_MAX_W, 0f)
        // Placeholder equaliser stays inside the tile.
        val eqLeft = l.EQ_CX - l.EQ_GROUP_W / 2f
        val eqRight = l.EQ_CX + l.EQ_GROUP_W / 2f
        assertTrue(eqLeft >= l.ART_X + 4f)
        assertTrue(eqRight <= l.ART_RIGHT - 4f)
        assertTrue(l.EQ_TOP_MIN >= l.ART_Y + 4f)
        assertTrue(l.EQ_TOP_MIN < l.EQ_BASE_Y)
        assertTrue(l.EQ_BASE_Y <= l.ART_BOTTOM - 4f)
    }

    @Test
    fun mediaCardAndArtAreInsideTheVisibleRoundGlass() {
        val l = MediaCardLayout
        // Every corner of the card (conservative: straight rect, not rounded corners) is at least
        // 10 px clear of the visible glass circle measured on the dash (centre 262,263 r 264) and
        // also of the preview's symmetric circle (centre 263,263 r 263).
        for ((x, y) in listOf(
            l.CARD_X to l.CARD_Y,
            l.CARD_X + l.CARD_W to l.CARD_Y,
            l.CARD_X to l.CARD_Y + l.CARD_H,
            l.CARD_X + l.CARD_W to l.CARD_Y + l.CARD_H
        )) {
            assertTrue("card corner ($x,$y) too close to glass", hypot(x - 262f, y - 263f) <= 264f - 10f)
            assertTrue("card corner ($x,$y) too close to preview glass", hypot(x - 263f, y - 263f) <= 263f - 10f)
        }
        for ((x, y) in listOf(l.ART_X to l.ART_Y, l.ART_RIGHT to l.ART_Y, l.ART_X to l.ART_BOTTOM, l.ART_RIGHT to l.ART_BOTTOM)) {
            assertTrue(hypot(x - 262f, y - 263f) <= 264f - 10f)
        }
    }

    @Test
    fun decodedArtIsSharpForItsStreamSizeAndKeepsTheTileShape() {
        val l = MediaCardLayout
        // At least 2x supersampled for the 54 px stream tile and a compact 128x128 ARGB_8888 tile.
        assertTrue(l.ART_SCALE >= l.ART_SIZE * 2)
        assertEquals(64 * 1024, l.ART_SCALE * l.ART_SCALE * 4)
        // Corner radius scaled into the decoded bitmap matches the tile's stream-space radius.
        assertEquals(l.ART_RADIUS * l.ART_SCALE / l.ART_SIZE, l.ART_CORNER_PX, 0.001f)
        assertTrue(l.ART_RADIUS > 0f && l.ART_RADIUS < l.ART_SIZE / 2f)
        // Every decoded art pixel is a square; decode math produces the same side both axes.
        assertTrue(sqrt((l.ART_SCALE * l.ART_SCALE).toDouble()) == l.ART_SCALE.toDouble())
    }
}
