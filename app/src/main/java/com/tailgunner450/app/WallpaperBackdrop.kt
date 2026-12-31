package com.tailgunner450.app

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.tailgunner450.app.ui.LocalReduceMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Live custom wallpaper backdrop for the round phone previews, mirroring the playlist the dash
 * stream runs: photos hold for the rider's interval, videos loop muted through a clipped
 * [TextureView], and a failed/software canvas falls back to the stored still frame. Respects
 * system reduce-motion like [ThemeVideoBackdrop]. No network or GPU shader work is involved.
 */
@Composable
internal fun WallpaperBackdrop(
    items: List<WallpaperItem>,
    settings: SettingsSnapshot,
    live: Boolean,
    modifier: Modifier = Modifier,
    clip: ThemeVideoClip = ThemeVideoClip.None
) {
    if (items.isEmpty()) return
    val reduce = LocalReduceMotion.current
    val inspection = LocalInspectionMode.current
    val view = LocalView.current
    val animated = live && !reduce && WallpaperPlayback.hasMotion(items)
    if (!animated) {
        StillWallpaper(items.first(), settings, modifier)
        return
    }
    var phaseMs by remember(items) { mutableLongStateOf(0L) }
    LaunchedEffect(items, settings.wallpaperIntervalSec) {
        val origin = SystemClock.elapsedRealtime()
        while (true) {
            val elapsed = SystemClock.elapsedRealtime() - origin
            phaseMs = elapsed
            val slot = WallpaperPlayback.locate(items, elapsed, settings.wallpaperIntervalSec) ?: break
            delay((slot.slotMs - slot.elapsedMs).coerceAtLeast(16L))
        }
    }
    val slot = WallpaperPlayback.locate(items, phaseMs, settings.wallpaperIntervalSec) ?: return
    val item = items.getOrNull(slot.index) ?: return
    if (item.kind == WallpaperKind.VIDEO && view.isHardwareAccelerated && !inspection) {
        VideoWallpaper(item, settings, modifier, clip)
    } else {
        StillWallpaper(item, settings, modifier)
    }
}

/** Centre-cropped still with the rider's focus/zoom framing. */
@Composable
private fun StillWallpaper(
    item: WallpaperItem,
    settings: SettingsSnapshot,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, item.id) {
        value = withContext(Dispatchers.IO) {
            runCatching { WallpaperStore.loadStill(context.applicationContext, item) }.getOrNull()
        }
    }
    val bmp = bitmap
    if (bmp == null || bmp.isRecycled) {
        Box(modifier.background(Color.Black))
        return
    }
    val photo = item.kind == WallpaperKind.PHOTO
    val fx = if (photo) settings.wallpaperFocusX else 0.5f
    val fy = if (photo) settings.wallpaperFocusY else 0.5f
    val zoom = if (photo) settings.wallpaperZoom else 1f
    Canvas(modifier) {
        drawFramedWallpaper(bmp.asImageBitmap(), fx, fy, zoom)
    }
}

/** Muted looping video with the poster underneath until the first frame (or on any failure). */
@Composable
private fun VideoWallpaper(
    item: WallpaperItem,
    settings: SettingsSnapshot,
    modifier: Modifier = Modifier,
    clip: ThemeVideoClip = ThemeVideoClip.None
) {
    val context = LocalContext.current
    var failed by remember(item.id) { mutableStateOf(false) }
    if (failed) {
        StillWallpaper(item, settings, modifier)
        return
    }
    Box(modifier) {
        StillWallpaper(item, settings, Modifier.matchParentSize())
        key(item.id) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    val path = WallpaperStore.fileFor(ctx, item).absolutePath
                    LoopVideoView(ctx, LoopVideoSource.FilePath(path), item.aspect, clip) { failed = true }
                }
            )
        }
    }
}

/**
 * Legibility scrims that match [DashRenderer]'s Full-mode wallpaper home: a top wash under the
 * clock and a lower wash under the status row.
 */
internal fun DrawScope.drawWallpaperScrims(scrim: Color) {
    drawRect(
        Brush.verticalGradient(
            listOf(scrim.copy(alpha = 0xB3 / 255f), scrim.copy(alpha = 0f)),
            startY = 0f,
            endY = size.height * 0.50f
        ),
        size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.50f)
    )
    drawRect(
        Brush.verticalGradient(
            listOf(scrim.copy(alpha = 0f), scrim.copy(alpha = 0xCC / 255f)),
            startY = size.height * 0.62f,
            endY = size.height
        ),
        topLeft = androidx.compose.ui.geometry.Offset(0f, size.height * 0.62f),
        size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.38f)
    )
}

/** Same cover-crop and focus/zoom mapping as [DashRenderer.drawWallpaper]. */
internal fun DrawScope.drawFramedWallpaper(image: ImageBitmap, fx: Float, fy: Float, zoom: Float) {
    val iw = image.width
    val ih = image.height
    if (iw <= 0 || ih <= 0 || size.width <= 0f || size.height <= 0f) return
    val aspect = size.width / size.height
    var cw = iw.toFloat()
    var ch = cw / aspect
    if (ch > ih) {
        ch = ih.toFloat()
        cw = ch * aspect
    }
    val z = zoom.coerceIn(1f, 2.2f)
    cw /= z
    ch /= z
    val w = iw.toFloat()
    val h = ih.toFloat()
    val left = (fx.coerceIn(0f, 1f) * w - cw / 2f).coerceIn(0f, w - cw)
    val top = (fy.coerceIn(0f, 1f) * h - ch / 2f).coerceIn(0f, h - ch)
    drawImage(
        image = image,
        srcOffset = IntOffset(left.roundToInt().coerceAtLeast(0), top.roundToInt().coerceAtLeast(0)),
        srcSize = IntSize(cw.roundToInt().coerceAtLeast(1), ch.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}
