package com.tailgunner450.app

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Outline
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.util.Log
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.tailgunner450.app.ui.LocalReduceMotion
import kotlin.math.roundToInt

/** Outline applied to the embedded SurfaceTexture player so the film is clipped like a Compose layer. */
internal sealed interface ThemeVideoClip {
    data object None : ThemeVideoClip
    data class Rounded(val radiusPx: Float) : ThemeVideoClip
    data object RoundVisor : ThemeVideoClip
}

/**
 * Full-bleed looping film backdrop for one of the eleven Guerrilla 450 themes.
 *
 * Hardware-accelerated screens play the theme's 16-second 1052x600 MP4 loop (muted, 30 fps) in a
 * centre-cropped [TextureView] that pauses when the window is hidden. Software canvases,
 * Robolectric tests, inspection mode, reduced motion, and `live = false` (Animated wallpaper off,
 * Home detail City/Minimal, custom wallpaper, Album art mode) draw the matching lossless poster
 * [stageImage] instead. No GPU shader is compiled or run.
 */
@Composable
internal fun ThemeVideoBackdrop(
    themeId: String,
    stageImage: ImageBitmap,
    modifier: Modifier = Modifier,
    live: Boolean = true,
    clip: ThemeVideoClip = ThemeVideoClip.None
) {
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val inspection = LocalInspectionMode.current
    val rawId = remember(themeId) { ThemeVideo.rawRes(themeId) }
    var failed by remember(themeId) { mutableStateOf(false) }
    val playing = live && !reduce && !inspection && view.isHardwareAccelerated && rawId != 0 && !failed
    if (!playing) {
        ComposeCanvas(modifier) { drawCoverImage(stageImage) }
        return
    }
    val context = LocalContext.current
    Box(modifier) {
        // Show the poster until the first decoded frame arrives, and if the player ever errors.
        ComposeCanvas(Modifier.matchParentSize()) { drawCoverImage(stageImage) }
        key(themeId) {
            AndroidView(
                modifier = Modifier.matchParentSize(),
                factory = { ctx -> LoopVideoView(ctx, LoopVideoSource.Raw(rawId), ThemeVideo.ASPECT, clip) { failed = true } }
            )
        }
    }
}

/** Video input for [LoopVideoView]: a bundled raw resource or a rider-imported MP4 file. */
internal sealed interface LoopVideoSource {
    data class Raw(val resId: Int) : LoopVideoSource
    data class FilePath(val path: String) : LoopVideoSource
}

/**
 * Centre-cropping host for one [TextureView]. The texture is laid out at the clip's displayed
 * aspect ratio and centred beyond the host bounds; Android clips the overflow, so the film fills
 * any preview shape without distortion, including the round Tripper visor.
 */
@SuppressLint("ViewConstructor")
internal class LoopVideoView(
    context: Context,
    private val source: LoopVideoSource,
    private val aspect: Float,
    private val clip: ThemeVideoClip,
    private val onFailed: () -> Unit
) : FrameLayout(context) {
    private val texture = TextureView(context)
    private var player: MediaPlayer? = null
    private var playerSurface: Surface? = null
    private var prepared = false
    private var windowVisible = true

    init {
        clipChildren = true
        clipToPadding = true
        setWillNotDraw(true)
        if (clip != ThemeVideoClip.None) {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val w = view.width
                    val h = view.height
                    if (w <= 0 || h <= 0) return
                    when (val shape = clip) {
                        ThemeVideoClip.None -> outline.setRect(0, 0, w, h)
                        is ThemeVideoClip.Rounded -> outline.setRoundRect(0, 0, w, h, shape.radiusPx)
                        ThemeVideoClip.RoundVisor -> {
                            val cx = w * (PreviewGlass.CX / PreviewGlass.FRAME_W)
                            val cy = h * (PreviewGlass.CY / PreviewGlass.FRAME_H)
                            val r = w * (PreviewGlass.R / PreviewGlass.FRAME_W)
                            outline.setOval(
                                (cx - r).roundToInt(),
                                (cy - r).roundToInt(),
                                (cx + r).roundToInt(),
                                (cy + r).roundToInt()
                            )
                        }
                    }
                }
            }
        }
        texture.isOpaque = false
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                startPlayer(surfaceTexture)
            }

            override fun onSurfaceTextureSizeChanged(surfaceTexture: SurfaceTexture, width: Int, height: Int) = Unit

            override fun onSurfaceTextureDestroyed(surfaceTexture: SurfaceTexture): Boolean {
                releasePlayer()
                return true
            }

            override fun onSurfaceTextureUpdated(surfaceTexture: SurfaceTexture) = Unit
        }
        addView(texture, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        invalidateOutline()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        if (w <= 0 || h <= 0) return
        val viewAspect = w.toFloat() / h.toFloat()
        val cw: Int
        val ch: Int
        if (viewAspect > aspect) {
            cw = w
            ch = (w / aspect).roundToInt().coerceAtLeast(h)
        } else {
            ch = h
            cw = (h * aspect).roundToInt().coerceAtLeast(w)
        }
        texture.measure(
            MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY),
            MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY)
        )
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = right - left
        val h = bottom - top
        val cw = texture.measuredWidth
        val ch = texture.measuredHeight
        val x = (w - cw) / 2
        val y = (h - ch) / 2
        texture.layout(x, y, x + cw, y + ch)
    }

    private fun startPlayer(surfaceTexture: SurfaceTexture) {
        releasePlayer()
        runCatching {
            val surface = Surface(surfaceTexture)
            playerSurface = surface
            val mp = MediaPlayer()
            player = mp
            mp.setSurface(surface)
            mp.setVolume(0f, 0f)
            mp.isLooping = true
            when (val s = source) {
                is LoopVideoSource.Raw -> {
                    val afd = context.resources.openRawResourceFd(s.resId)
                    afd.use { mp.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                }
                is LoopVideoSource.FilePath -> mp.setDataSource(s.path)
            }
            mp.setOnPreparedListener { p ->
                if (player !== p) return@setOnPreparedListener
                p.isLooping = true
                prepared = true
                if (windowVisible) runCatching { p.start() }
            }
            mp.setOnErrorListener { p, what, extra ->
                Log.w(ThemeVideo.TAG, "theme film playback error ($what/$extra); using still")
                if (player === p) {
                    releasePlayer()
                    post { onFailed() }
                }
                true
            }
            mp.prepareAsync()
        }.onFailure { error ->
            Log.w(ThemeVideo.TAG, "theme film player failed; using still", error)
            releasePlayer()
            post { onFailed() }
        }
    }

    private fun releasePlayer() {
        prepared = false
        val p = player
        player = null
        if (p != null) {
            runCatching { if (p.isPlaying) p.stop() }
            runCatching { p.release() }
        }
        runCatching { playerSurface?.release() }
        playerSurface = null
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        windowVisible = visibility == View.VISIBLE
        val p = player ?: return
        if (!prepared) return
        runCatching {
            if (windowVisible) {
                if (!p.isPlaying) p.start()
            } else if (p.isPlaying) {
                p.pause()
            }
        }
    }

    override fun onDetachedFromWindow() {
        releasePlayer()
        super.onDetachedFromWindow()
    }
}

/** Centre-cropped cover draw for a still poster (matches the film's framing exactly). */
internal fun DrawScope.drawCoverImage(image: ImageBitmap) {
    val iw = image.width
    val ih = image.height
    if (iw <= 0 || ih <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / iw, size.height / ih)
    val srcW = (size.width / scale).coerceAtMost(iw.toFloat())
    val srcH = (size.height / scale).coerceAtMost(ih.toFloat())
    val sx = ((iw - srcW) * 0.5f).roundToInt().coerceAtLeast(0)
    val sy = ((ih - srcH) * 0.5f).roundToInt().coerceAtLeast(0)
    drawImage(
        image = image,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(srcW.roundToInt().coerceAtLeast(1), srcH.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}
