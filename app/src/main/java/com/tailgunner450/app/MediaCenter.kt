package com.tailgunner450.app

import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.KeyEvent

/**
 * Now-playing metadata and transport controls for every media app that publishes a MediaSession
 * (Spotify, YouTube Music, local players, podcast apps, browser players, …). Uses the notification
 * listener permission we already need for Google Maps navigation; falls back to media key events
 * when no session is exposed.
 */
class MediaCenter(context: Context) {
    private val app = context.applicationContext
    private val msm = app.getSystemService(MediaSessionManager::class.java)
    private val audio = app.getSystemService(AudioManager::class.java)
    private val component = ComponentName(app, DashNotificationListener::class.java)
    private val main = Handler(Looper.getMainLooper())

    @Volatile private var controller: MediaController? = null
    private var token: MediaSession.Token? = null
    @Volatile private var cached = MediaInfo()
    /** Set by [close]: late callbacks or posts must never re-bind a controller or publish again. */
    @Volatile private var closed = false
    /** True when this instance was the last one to publish to [CompanionBus.media]. */
    private var published = false

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = refreshLater()
        override fun onMetadataChanged(metadata: MediaMetadata?) = refreshLater()
        override fun onSessionDestroyed() = refreshLater()
    }

    private fun refreshLater() {
        if (closed) return
        main.post { if (!closed) refresh() }
    }

    @Synchronized
    fun refresh(): MediaInfo {
        if (closed || msm == null) return cached
        val sessions = try {
            msm.getActiveSessions(component)
        } catch (e: Exception) {
            Log.d(TAG, "getActiveSessions: ${e.message}")
            return cached
        }
        if (sessions.isEmpty()) {
            unbind()
            cached = MediaInfo()
            CompanionBus.media.value = cached
            AlbumArtStore.reset(evictCache = true)
            published = true
            return cached
        }
        val playing = sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        val bound = token?.let { t -> sessions.firstOrNull { it.sessionToken == t } }
        val chosen = playing
            ?: bound?.takeIf { it.metadata != null }
            ?: sessions.firstOrNull { it.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.isNotBlank() == true }
            ?: sessions.first()
        if (chosen.sessionToken != token) bind(chosen)

        val md: MediaMetadata? = chosen.metadata
        val ps: PlaybackState? = chosen.playbackState
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)?.trim().orEmpty()
        val artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.trim()
            ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)?.trim().orEmpty()
        val album = md?.getString(MediaMetadata.METADATA_KEY_ALBUM)?.trim().orEmpty()
        val isPlaying = ps?.state == PlaybackState.STATE_PLAYING
        val duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.takeIf { it > 0L } ?: 0L
        val rawPos = ps?.position?.coerceAtLeast(0L) ?: 0L
        val info = MediaInfo(
            title = title,
            artist = artist,
            album = album,
            playing = isPlaying,
            packageName = chosen.packageName ?: "",
            available = title.isNotBlank(),
            positionMs = if (duration > 0L) minOf(rawPos, duration) else rawPos,
            durationMs = duration,
            playbackSpeed = if (isPlaying) ps?.playbackSpeed?.takeIf { it > 0f } ?: 1f else 0f,
            positionAtWallMs = if (isPlaying) System.currentTimeMillis() else 0L
        )
        cached = info
        val prior = CompanionBus.media.value
        if (prior != info) CompanionBus.media.value = info
        updateArt(md, info)
        published = true
        return info
    }

    /**
     * Hands the playing track's artwork source to [AlbumArtStore]. The signature is stable across
     * controller instances (the UI and the ride service each hold one): URI when advertised, else
     * a fixed "embedded" tag plus the media id. Only a new track, newly appearing artwork or a new
     * media id triggers a decode; repeated 1.5 s polls are a no-op inside the store.
     */
    private fun updateArt(md: MediaMetadata?, info: MediaInfo) {
        if (md == null || !info.available) {
            AlbumArtStore.reset(evictCache = false)
            return
        }
        val uri = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI)?.trim()?.takeIf { it.isNotEmpty() }
            ?: md.getString(MediaMetadata.METADATA_KEY_ART_URI)?.trim()?.takeIf { it.isNotEmpty() }
        val embedded = md.containsKey(MediaMetadata.METADATA_KEY_ALBUM_ART) ||
            md.containsKey(MediaMetadata.METADATA_KEY_ART) ||
            md.containsKey(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val embeddedSig = if (embedded) {
            "embedded:" + md.getString(MediaMetadata.METADATA_KEY_MEDIA_ID)?.trim().orEmpty()
        } else {
            ""
        }
        val signature = when {
            uri != null && embedded -> "uri:$uri|$embeddedSig"
            uri != null -> "uri:$uri"
            embedded -> embeddedSig
            else -> ""
        }
        AlbumArtStore.request(app, info, md, uri, signature, stageWanted = true)
    }

    private fun unbind() {
        try {
            controller?.unregisterCallback(callback)
        } catch (e: Exception) {
            // controller may already be gone
        }
        controller = null
        token = null
    }

    private fun bind(mc: MediaController) {
        unbind()
        controller = mc
        token = mc.sessionToken
        try {
            mc.registerCallback(callback, main)
        } catch (e: Exception) {
            Log.d(TAG, "registerCallback: ${e.message}")
        }
    }

    fun playPause() = control(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { mc ->
        if (mc.playbackState?.state == PlaybackState.STATE_PLAYING) mc.transportControls.pause()
        else mc.transportControls.play()
    }

    fun next() = control(KeyEvent.KEYCODE_MEDIA_NEXT) { it.transportControls.skipToNext() }

    fun previous() = control(KeyEvent.KEYCODE_MEDIA_PREVIOUS) { it.transportControls.skipToPrevious() }

    /** Runs [action] on the bound controller, falling back to a media key event if it is missing or fails. */
    private fun control(keyCode: Int, action: (MediaController) -> Unit) {
        val mc = controller
        if (mc != null) {
            runCatching { action(mc) }.onFailure { mediaKey(keyCode) }
        } else {
            mediaKey(keyCode)
        }
        refreshLater()
    }

    private fun mediaKey(keyCode: Int) {
        val am = audio ?: return
        runCatching {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
        }
    }

    @Synchronized
    fun close() {
        if (closed) return
        closed = true
        main.removeCallbacksAndMessages(null)
        unbind()
        cached = MediaInfo()
        if (published) {
            published = false
            // While a ride is running the service owns CompanionBus.media; closing the UI's own
            // instance (e.g. leaving the app mid-ride) must not blank the dash's now-playing card.
            if (!RideSession.state.value.running) {
                CompanionBus.media.value = MediaInfo()
                AlbumArtStore.reset(evictCache = true)
            }
        }
    }

    companion object {
        private const val TAG = "MediaCenter"
    }
}
