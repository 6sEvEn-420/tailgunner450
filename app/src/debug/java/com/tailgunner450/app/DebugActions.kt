package com.tailgunner450.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.graphics.createBitmap
import java.io.File
import java.io.FileOutputStream

/**
 * Debug-only adb hooks: drive the simulated-call flow (e.g. while Ride Lock has the panel off) and
 * publish a small fake MediaSession so media metadata + stick transport buttons can be exercised
 * without signing in to a music app. Never included in release builds.
 */
class DebugActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Debug builds export this receiver so `adb shell am broadcast` can reach it, which means any
        // app on the phone could also send to it. Broadcasts from `am` arrive without a sender
        // identity (sentFromUid is INVALID_UID, package null), so instead every broadcast from
        // outside our own uid must carry the random per-install token stored in app-private
        // files/debug.token: adb reads it with `run-as com.tailgunner450.app cat files/debug.token`,
        // which works only on a debuggable build, and other apps cannot read app-private files.
        val uid = sentFromUid
        if (uid != android.os.Process.myUid()) {
            val expected = ensureToken(context)
            val given = intent.getStringExtra(EXTRA_TOKEN)
            if (expected == null || given == null ||
                !java.security.MessageDigest.isEqual(
                    expected.toByteArray(Charsets.UTF_8), given.toByteArray(Charsets.UTF_8)
                )
            ) {
                Log.w(TAG, "ignored debug broadcast without a valid token (uid $uid, action ${intent.action})")
                return
            }
        }
        when (intent.action) {
            ACTION_RING -> {
                Log.i(TAG, "simulated incoming call")
                TestCalls.ringing(context)
            }
            ACTION_END_RING -> {
                Log.i(TAG, "clearing simulated call")
                TestCalls.clear(context)
            }
            ACTION_MEDIA_START -> startMedia(context.applicationContext)
            ACTION_MEDIA_STOP -> stopMedia()
            ACTION_DUMP_FRAME -> {
                // Only meaningful while a real ride's render loop is running.
                if (!RideSession.state.value.running) {
                    Log.w(TAG, "frame dump ignored: no active ride")
                    return
                }
                val f = java.io.File(context.getExternalFilesDir(null), "dump-frame.flag")
                f.writeText("1")
                Log.i(TAG, "frame dump requested")
            }
            ACTION_THEME -> {
                // Pretend the dash reported a theme in 03 05 ("auto" / "dark"; anything else clears).
                val theme = intent.getStringExtra("theme")
                Log.i(TAG, "debug dash theme -> ${theme ?: "none"}")
                RideService.debugTheme(context, theme)
            }
            ACTION_BUTTON -> {
                // Feed a stick code to the running ride as if it came from the dash ("code" = hex, e.g. 14).
                val raw = intent.getStringExtra("code").orEmpty().removePrefix("0x").removePrefix("0X")
                val code = raw.toIntOrNull(16)
                if (code == null) {
                    Log.w(TAG, "debug button: missing or bad hex 'code' extra")
                } else {
                    Log.i(TAG, "debug stick button 0x%02X".format(code))
                    RideService.debugButton(context, code)
                }
            }
        }
    }

    /**
     * Returns this install's debug token, creating it on first use. Returns null if the file cannot
     * be read or written (then every foreign broadcast is rejected).
     */
    private fun ensureToken(context: Context): String? {
        val f = java.io.File(context.filesDir, TOKEN_FILE)
        try {
            if (f.isFile) {
                val existing = f.readText(Charsets.UTF_8).trim()
                if (existing.length == TOKEN_LENGTH) return existing
            }
            val bytes = ByteArray(TOKEN_LENGTH / 2)
            java.security.SecureRandom().nextBytes(bytes)
            val token = bytes.joinToString("") { "%02x".format(it) }
            val tmp = java.io.File(context.filesDir, "$TOKEN_FILE.tmp")
            tmp.writeText(token, Charsets.UTF_8)
            if (!tmp.renameTo(f)) {
                f.writeText(token, Charsets.UTF_8)
                tmp.delete()
            }
            Log.i(TAG, "created debug token in files/$TOKEN_FILE")
            return token
        } catch (e: Exception) {
            Log.w(TAG, "debug token unavailable: ${e.message}")
            return null
        }
    }

    private fun startMedia(app: Context) {
        stopMedia()
        appContext = app
        trackIndex = 0
        val s = MediaSession(app, "TailGunnerDebug")
        s.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                Log.i(TAG, "session onPlay")
                publish(s, true)
            }

            override fun onPause() {
                Log.i(TAG, "session onPause")
                publish(s, false)
            }

            override fun onSkipToNext() {
                trackIndex = (trackIndex + 1) % tracks.size
                Log.i(TAG, "session onSkipToNext -> ${tracks[trackIndex].first}")
                publish(s, true)
            }

            override fun onSkipToPrevious() {
                trackIndex = (trackIndex + tracks.size - 1) % tracks.size
                Log.i(TAG, "session onSkipToPrevious -> ${tracks[trackIndex].first}")
                publish(s, true)
            }
        }, Handler(Looper.getMainLooper()))
        session = s
        publish(s, true)
        s.isActive = true
        Log.i(TAG, "debug media session started")
    }

    private fun publish(s: MediaSession, playing: Boolean) {
        val (title, artist) = tracks[trackIndex]
        val md = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "Debug Sessions")
        // Track 0: embedded square cover bitmap. Track 1: landscape file:// cover URI (exercises
        // the URI decode + centre-crop path). Track 2: no art (exercises the placeholder tile).
        // Track 3: long title + second embedded cover (ellipsis). Track 4: corrupt URI (placeholder,
        // no crash).
        when (trackIndex) {
            0 -> runCatching { debugArt(0, 512, 512) }.getOrNull()?.let {
                md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it)
            }
            1 -> debugArtUri()?.let {
                md.putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, it)
            }
            3 -> runCatching { debugArt(2, 512, 512) }.getOrNull()?.let {
                md.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it)
            }
            4 -> brokenArtUri()?.let {
                md.putString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, it)
            }
        }
        s.setMetadata(md.build())
        s.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS
                )
                .setState(
                    if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                    if (playing) 1f else 0f
                )
                .build()
        )
    }

    private fun stopMedia() {
        session?.let {
            it.isActive = false
            it.release()
        }
        session = null
        appContext?.let {
            runCatching { File(it.cacheDir, DEBUG_ART_FILE).delete() }
            runCatching { File(it.cacheDir, DEBUG_ART_BROKEN).delete() }
        }
        appContext = null
    }

    /** A file:// URI that exists but is not an image: decode must fail quietly to the placeholder. */
    private fun brokenArtUri(): String? {
        val app = appContext ?: return null
        return runCatching {
            val f = File(app.cacheDir, DEBUG_ART_BROKEN)
            f.writeBytes(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8))
            Uri.fromFile(f).toString()
        }.onFailure { Log.w(TAG, "broken art file: ${it.message}") }.getOrNull()
    }

    private fun debugArtUri(): String? {
        val app = appContext ?: return null
        return runCatching {
            val f = File(app.cacheDir, DEBUG_ART_FILE)
            val bmp = debugArt(1, 640, 360)
            try {
                FileOutputStream(f).use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
            } finally {
                bmp.recycle()
            }
            Uri.fromFile(f).toString()
        }.onFailure { Log.w(TAG, "debug art file: ${it.message}") }.getOrNull()
    }

    /** Bold geometric test covers so the scaled tile and centre-crop are easy to eyeball. */
    private fun debugArt(which: Int, w: Int, h: Int): Bitmap {
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        if (which == 2) {
            c.drawColor(Color.rgb(38, 14, 62))
            p.color = Color.rgb(150, 240, 120)
            c.drawCircle(w * 0.34f, h * 0.62f, w * 0.24f, p)
            p.color = Color.rgb(255, 110, 160)
            c.drawCircle(w * 0.68f, h * 0.34f, w * 0.16f, p)
            p.color = Color.rgb(250, 230, 170)
            c.drawRect(w * 0.08f, h * 0.12f, w * 0.92f, h * 0.17f, p)
        } else if (which == 0) {
            c.drawColor(Color.rgb(20, 30, 92))
            p.color = Color.rgb(255, 177, 59)
            c.drawCircle(w * 0.68f, h * 0.34f, w * 0.19f, p)
            p.color = Color.rgb(127, 178, 255)
            c.drawRect(0f, h * 0.62f, w.toFloat(), h * 0.74f, p)
            p.color = Color.rgb(240, 208, 138)
            c.drawRect(0f, h * 0.80f, w.toFloat(), h * 0.84f, p)
            p.color = Color.rgb(8, 14, 34)
            c.drawRect(0f, h * 0.88f, w.toFloat(), h.toFloat(), p)
        } else {
            c.drawColor(Color.rgb(8, 92, 96))
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = w * 0.045f
            p.color = Color.rgb(255, 138, 91)
            for (i in -2..6) {
                c.drawLine(i * w * 0.16f, 0f, i * w * 0.16f + h * 0.5f, h.toFloat(), p)
            }
            p.style = Paint.Style.FILL
            p.color = Color.rgb(255, 236, 200)
            c.drawCircle(w * 0.5f, h * 0.5f, h * 0.22f, p)
            p.color = Color.rgb(8, 14, 34)
            c.drawCircle(w * 0.5f, h * 0.5f, h * 0.10f, p)
        }
        return bmp
    }

    companion object {
        private const val TAG = "DebugActions"
        private const val TOKEN_FILE = "debug.token"
        private const val TOKEN_LENGTH = 24
        private const val DEBUG_ART_FILE = "debug-art-uri.png"
        private const val DEBUG_ART_BROKEN = "debug-art-broken.png"
        /** Extra every adb broadcast must carry: `--es token <contents of files/debug.token>`. */
        const val EXTRA_TOKEN = "token"
        const val ACTION_RING = "com.tailgunner450.app.debug.RING"
        const val ACTION_END_RING = "com.tailgunner450.app.debug.END_RING"
        const val ACTION_MEDIA_START = "com.tailgunner450.app.debug.MEDIA_START"
        const val ACTION_MEDIA_STOP = "com.tailgunner450.app.debug.MEDIA_STOP"
        const val ACTION_DUMP_FRAME = "com.tailgunner450.app.debug.DUMP_FRAME"
        /**
         * adb: --es theme dark|auto|day — stand in for the dash's 03 05 theme report.
         * ("day" is testing only: Auto as if it were daylight, to check the night-off path.)
         * Anything else clears the override.
         */
        const val ACTION_THEME = "com.tailgunner450.app.debug.THEME"
        /** adb: --es code 14 (hex) — feed a stick code into the running ride. */
        const val ACTION_BUTTON = "com.tailgunner450.app.debug.BUTTON"

        private val tracks = listOf(
            "Midnight Commute" to "Debug Rider",
            "Highway Hum" to "Debug Rider",
            "Ghat Road" to "Debug Rider",
            "A Long-Way Home Through The Western Ghats At Dusk" to "The Debug Riders & Friends",
            "Broken Art" to "Debug Rider"
        )
        private var session: MediaSession? = null
        private var trackIndex = 0
        private var appContext: Context? = null
    }
}
