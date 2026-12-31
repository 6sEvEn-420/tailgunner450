package com.tailgunner450.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.media.MediaMetadata
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Album Art dash mode: pure fitting/progress/accent math, store gating and renderer takeover. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class NowPlayingTest {

    // ------------------------------------------------------------ pure helpers

    @Test
    fun accentPicksTheVividColourAndFallsBackForMonochrome() {
        val pixels = IntArray(100) { i -> if (i < 90) Color.rgb(60, 64, 70) else Color.rgb(255, 120, 20) }
        val accent = NowPlayingAccent.fromPixels(pixels)
        assertEquals(0xFF, accent ushr 24)
        assertTrue("warm accent should stay warm", Color.red(accent) > Color.blue(accent) + 90)
        assertTrue("vivid pick should be lifted", Color.red(accent) >= 200)

        val grey = NowPlayingAccent.fromPixels(IntArray(64) { Color.rgb(128, 128, 128) })
        assertEquals(200, Color.red(grey))
        assertEquals(200, Color.green(grey))
        assertEquals(200, Color.blue(grey))
        val black = NowPlayingAccent.fromPixels(IntArray(16) { Color.BLACK })
        assertEquals(0xFFC7C7C8.toInt(), black)
    }

    @Test
    fun captionFitNeverOverflowsAndDropsArtistWhenItCannotFit() {
        val measure: (String, Boolean) -> Float = { s, _ -> s.length * 8f }
        val ellipsize: (String, Float, Boolean) -> String = { s, max, _ ->
            val n = (max / 8f).toInt().coerceAtLeast(0)
            if (s.length <= n) s else if (n <= 1) "\u2026" else s.substring(0, n - 1) + "\u2026"
        }
        // Both fit comfortably.
        val both = NowPlayingText.fit("Coastline", "The Tide", measure, ellipsize)
        assertEquals("Coastline", both.title)
        assertEquals("The Tide", both.artist)
        assertTrue(both.hasArtist)
        assertTrue(both.totalW <= NowPlayingLayout.TEXT_MAX_W)

        // Long artist is shortened, never dropped while it still has room.
        val shortened = NowPlayingText.fit("Coastline", "An Extremely Long Artist Name That Keeps Going", measure, ellipsize)
        assertTrue(shortened.hasArtist)
        assertTrue(shortened.artist.endsWith("\u2026"))
        assertTrue(shortened.totalW <= NowPlayingLayout.TEXT_MAX_W)

        // Only a sliver left: drop the artist and centre the title alone.
        val dropped = NowPlayingText.fit("A Very Very Very Long Track Title", "Artist", measure, ellipsize)
        assertFalse(dropped.hasArtist)
        assertEquals("", dropped.artist)

        // Long title is ellipsized to the capsule width, no artist.
        val longTitle = NowPlayingText.fit("A Track Title That Is Much Much Longer Than The Capsule Width", "Artist", measure, ellipsize)
        assertFalse(longTitle.hasArtist)
        assertTrue(longTitle.title.endsWith("\u2026"))
        assertTrue(longTitle.titleW <= NowPlayingLayout.TEXT_MAX_W)

        // Blank artist leaves no dangling separator.
        val solo = NowPlayingText.fit("Monolith", "   ", measure, ellipsize)
        assertFalse(solo.hasArtist)
        assertEquals("Monolith", solo.title)
    }

    @Test
    fun progressExtrapolatesOnlyWhilePlayingAndHidesWithoutDuration() {
        val base = MediaInfo(title = "T", playing = true, available = true, positionMs = 30_000, durationMs = 120_000, playbackSpeed = 1f, positionAtWallMs = 1_000)
        assertEquals(0.75f, NowPlayingProgress.fraction(base, 61_000), 0.001f)
        assertEquals(0.25f, NowPlayingProgress.fraction(base.copy(playing = false, playbackSpeed = 0f), 999_000), 0.001f)
        assertEquals(-1f, NowPlayingProgress.fraction(base.copy(durationMs = 0L), 61_000), 0.001f)
        assertEquals(1f, NowPlayingProgress.fraction(base.copy(positionMs = 119_000), 1_000_000), 0.001f)
    }

    @Test
    fun snapshotRequiresToggleTitleAndMatchingStage() {
        val media = MediaInfo(title = "Coastline", artist = "The Tide", playing = true, available = true, positionMs = 10_000, durationMs = 40_000, playbackSpeed = 1f, positionAtWallMs = 5_000)
        val key = AlbumArtPolicy.trackKey(media.packageName, media.title, media.artist, media.album)
        val stage = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        val backdrop = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val art = AlbumArt(key, null, stage, backdrop, 0xFF4080C0.toInt())
        val on = NowPlayingState.snapshot(media, art, enabled = true, nowMs = 15_000)
        assertTrue(on.active)
        assertEquals(stage, on.stage)
        assertEquals(backdrop, on.backdrop)
        assertEquals(0xFF4080C0.toInt(), on.accent)
        assertFalse(on.paused)
        assertEquals(0.5f, on.progress, 0.001f)

        // Toggle off means no takeover even with matching art.
        assertFalse(NowPlayingState.snapshot(media, art, enabled = false, nowMs = 15_000).active)
        // Paused media stays active (dimmed art) as long as title and toggle exist.
        assertTrue(NowPlayingState.snapshot(media.copy(playing = false), art, enabled = true, nowMs = 15_000).paused)
        // Another track's stage must never be shown.
        val stale = NowPlayingState.snapshot(media, art.copy(trackKey = "other"), enabled = true, nowMs = 15_000)
        assertTrue(stale.active)
        assertNull(stale.stage)
        assertNull(stale.backdrop)
        assertEquals(0, stale.accent)
        // No media metadata means the theme home returns.
        assertFalse(NowPlayingState.snapshot(MediaInfo(), art, enabled = true, nowMs = 15_000).active)
    }

    // ------------------------------------------------------------ store gating

    @Test
    fun storeDecodesStageOnlyWhenWantedAndDropsItWhenOff() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AlbumArtStore.reset(evictCache = true)
        val cover = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        cover.eraseColor(Color.rgb(230, 120, 40))
        val md = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, "Stage Test")
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Tester")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, 100_000L)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, cover)
            .build()
        val media = MediaInfo(title = "Stage Test", artist = "Tester", playing = true, available = true)
        AlbumArtStore.request(context, media, md, "", "embedded:stage-test", stageWanted = true)
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline && CompanionBus.albumArt.value.stage == null) Thread.sleep(20)
        val art = CompanionBus.albumArt.value
        assertNotNull("stage must decode when the toggle is on", art.stage)
        assertEquals(NowPlayingLayout.STAGE_PX, art.stage!!.width)
        assertEquals(NowPlayingLayout.STAGE_PX, art.stage!!.height)
        assertNotNull(art.backdrop)
        assertEquals(NowPlayingLayout.BACKDROP_W, art.backdrop!!.width)
        assertEquals(NowPlayingLayout.BACKDROP_H, art.backdrop!!.height)
        assertTrue("accent must come from the cover", art.accent != 0)
        assertEquals(1, AlbumArtStore.stagedTrackCount())

        AlbumArtStore.dropStages()
        assertNull("toggle off must release stage memory", CompanionBus.albumArt.value.stage)
        assertEquals(0, AlbumArtStore.stagedTrackCount())
        AlbumArtStore.reset(evictCache = true)
    }

    // ------------------------------------------------------------ renderer

    private fun render(
        mode: DashMode = DashMode.FULL,
        nowPlaying: Boolean = false,
        stage: Bitmap? = null,
        backdrop: Bitmap? = null,
        accent: Int = 0,
        paused: Boolean = false,
        progress: Float = 0.4f,
        title: String = "Coastline",
        artist: String = "The Tide",
        call: CallInfo = CallInfo(),
        toast: String? = null
    ): Bitmap {
        val bmp = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
        val media = MediaInfo(
            title = title, artist = artist, album = "Album", playing = !paused,
            packageName = "com.example.music", available = true,
            positionMs = 40_000, durationMs = 100_000, playbackSpeed = 1f, positionAtWallMs = 0L
        )
        DashRenderer().draw(
            Canvas(bmp),
            DashRenderer.FrameState(
                theme = DashThemes.byId("bluehour"),
                now = 2_000_000L,
                media = media,
                nowPlaying = nowPlaying,
                nowPlayingStage = stage,
                nowPlayingBackdrop = backdrop,
                nowPlayingAccent = accent,
                nowPlayingPaused = paused,
                nowPlayingProgress = progress,
                nowPlayingTitle = title,
                nowPlayingArtist = artist,
                nowPlayingTitleW = title.length * 7f,
                nowPlayingSepW = 8f,
                nowPlayingArtistW = artist.length * 6f,
                call = call,
                toast = toast,
                mode = mode
            )
        )
        return bmp
    }

    private fun diff(a: Bitmap, b: Bitmap): Int {
        var n = 0
        for (y in 0 until a.height) for (x in 0 until a.width) if (a.getPixel(x, y) != b.getPixel(x, y)) n++
        return n
    }

    @Test
    fun takeoverOverridesEveryModeOnlyWhenEnabled() {
        val stage = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(30, 120, 190)) }
        val backdrop = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(20, 40, 70)) }
        val accent = Color.rgb(230, 120, 60)
        val off = render(nowPlaying = false, mode = DashMode.FULL)
        // Even if stage fields are supplied, nowPlaying=false leaves the old frame pixel-identical.
        val suppliedButOff = render(nowPlaying = false, stage = stage, backdrop = backdrop, accent = accent)
        assertEquals("disabled mode must be byte-for-byte unchanged", 0, diff(off, suppliedButOff))

        val full = render(nowPlaying = true, stage = stage, backdrop = backdrop, accent = accent, mode = DashMode.FULL)
        val city = render(nowPlaying = true, stage = stage, backdrop = backdrop, accent = accent, mode = DashMode.CITY)
        val minimal = render(nowPlaying = true, stage = stage, backdrop = backdrop, accent = accent, mode = DashMode.MINIMAL)
        assertTrue("album art must replace Full", diff(full, off) > 100_000)
        assertEquals("album art takes over in City too", 0, diff(full, city))
        assertEquals("album art takes over in Minimal too", 0, diff(full, minimal))

        val placeholder = render(nowPlaying = true, stage = null, backdrop = null, accent = 0)
        assertTrue("placeholder must differ from real art", diff(full, placeholder) > 50_000)
        val paused = render(nowPlaying = true, stage = stage, backdrop = backdrop, accent = accent, paused = true)
        assertTrue("paused art must dim and show the pause badge", diff(full, paused) > 20_000)
    }

    @Test
    fun renderNowPlayingReviewSheets() {
        val S = NowPlayingLayout.STAGE_PX.toFloat()
        val stage = Bitmap.createBitmap(NowPlayingLayout.STAGE_PX, NowPlayingLayout.STAGE_PX, Bitmap.Config.ARGB_8888)
        val sc = Canvas(stage)
        sc.save()
        sc.scale(S / 560f, S / 560f)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(14, 30, 62); sc.drawRect(0f, 0f, 560f, 560f, p)
        // Rich studio twilight sleeve gradient + skyline bands for the review render.
        p.shader = android.graphics.LinearGradient(
            0f, 0f, 0f, 560f,
            intArrayOf(Color.rgb(12, 24, 52), Color.rgb(28, 48, 86), Color.rgb(16, 18, 26)),
            floatArrayOf(0f, 0.62f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        sc.drawRect(0f, 0f, 560f, 560f, p)
        p.shader = null
        p.color = Color.rgb(235, 146, 68); sc.drawCircle(356f, 214f, 188f, p)
        p.color = Color.rgb(245, 216, 152); sc.drawCircle(152f, 412f, 110f, p)
        p.color = Color.rgb(16, 18, 24); sc.drawRect(0f, 428f, 560f, 560f, p)
        sc.restore()
        val media = MediaInfo(title = "Empire State Of Mind", artist = "JAY-Z, Alicia Keys", album = "The Blueprint 3", playing = true, packageName = "com.spotify.music", available = true, positionMs = 41_000, durationMs = 100_000, playbackSpeed = 1f, positionAtWallMs = 0L)
        val key = AlbumArtPolicy.trackKey(media.packageName, media.title, media.artist, media.album)
        // Derive the wash and accent from the stage exactly as the store worker does.
        val backdrop = Bitmap.createBitmap(NowPlayingLayout.BACKDROP_W, NowPlayingLayout.BACKDROP_H, Bitmap.Config.ARGB_8888)
        Canvas(backdrop).drawBitmap(
            stage,
            android.graphics.Rect(0, 0, stage.width, stage.height),
            android.graphics.Rect(0, 0, backdrop.width, backdrop.height),
            android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)
        )
        val accentStep = (NowPlayingLayout.STAGE_PX / 48).coerceAtLeast(1)
        val accent = NowPlayingAccent.fromPixels(
            IntArray(48 * 48) { i ->
                stage.getPixel(((i % 48) * accentStep).coerceAtMost(stage.width - 1), ((i / 48) * accentStep).coerceAtMost(stage.height - 1))
            }
        )
        val art = AlbumArt(key, null, stage, backdrop, accent)
        val np = NowPlayingState.snapshot(media, art, enabled = true, nowMs = 0L)
        assertTrue("review snapshot must be active", np.active)
        val dir = java.io.File("build/theme-sheet").apply { mkdirs() }
        for ((name, snap, mode) in listOf(
            Triple("live", np, DashMode.FULL),
            Triple("paused", NowPlayingState.snapshot(media.copy(playing = false), art, true, 0L), DashMode.MINIMAL),
            Triple("placeholder", NowPlayingState.snapshot(media.copy(title = "Live Radio Stream", artist = "BBC Radio 6", durationMs = 0L), AlbumArt(trackKey = "other"), true, 0L), DashMode.CITY)
        )) {
            val bmp = Bitmap.createBitmap(DashRenderer.W, DashRenderer.H, Bitmap.Config.ARGB_8888)
            DashRenderer().draw(
                Canvas(bmp),
                DashRenderer.FrameState(
                    theme = DashThemes.byId("bluehour"),
                    media = media.copy(playing = name != "paused"),
                    now = 2_000_000L,
                    nowPlaying = snap.active,
                    nowPlayingStage = snap.stage,
                    nowPlayingBackdrop = snap.backdrop,
                    nowPlayingAccent = snap.accent,
                    nowPlayingPaused = snap.paused,
                    nowPlayingProgress = snap.progress,
                    nowPlayingTitle = snap.caption.title,
                    nowPlayingArtist = snap.caption.artist,
                    nowPlayingTitleW = snap.caption.titleW,
                    nowPlayingSepW = snap.caption.sepW,
                    nowPlayingArtistW = snap.caption.artistW,
                    mode = mode
                )
            )
            java.io.FileOutputStream(java.io.File(dir, "nowplaying-$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test
    fun callAndToastStillDrawAboveAlbumArt() {
        val accent = Color.rgb(230, 120, 60)
        val base = render(nowPlaying = true, accent = accent)
        val withToast = render(nowPlaying = true, accent = accent, toast = "Wallpaper saved")
        assertTrue(diff(base, withToast) > 500)
        val ringing = CallInfo(CallPhase.RINGING, "Rider", 1_000L)
        val withCall = render(nowPlaying = true, accent = accent, call = ringing)
        assertTrue("call pill must stay on top of album art", diff(base, withCall) > 500)
    }
}
