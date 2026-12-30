package com.tailgunner450.app.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/** Shared motion tokens for the phone chrome. One language: short, no overshoot. */
object GdMotion {
    const val PRESS_MS = 90
    const val STATE_MS = 180
    const val ENTRANCE_MS = 260
    const val TAB_SLIDE_MS = 280
    const val STAGGER_MS = 26
    const val STAGGER_MAX_MS = 236
    val Easing = FastOutSlowInEasing
}

/** System "Remove animations" / animator scale 0 is honoured everywhere on the phone UI. */
val LocalReduceMotion = compositionLocalOf { false }

private fun readReduceMotion(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
}.getOrDefault(false)

@Composable
fun rememberSystemReduceMotion(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var reduce by remember(context) { mutableStateOf(readReduceMotion(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) reduce = readReduceMotion(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return reduce
}

/** Wraps [content] with the reduce-motion flag derived from the system animation scale. */
@Composable
fun ProvideReduceMotion(content: @Composable () -> Unit) {
    val reduce = rememberSystemReduceMotion()
    CompositionLocalProvider(LocalReduceMotion provides reduce, content = content)
}

/** Delay for a staggered list entrance; capped so long lists never feel slow. */
internal fun staggerDelayMs(index: Int, step: Int = GdMotion.STAGGER_MS, max: Int = GdMotion.STAGGER_MAX_MS): Int =
    (index.coerceAtLeast(0) * step).coerceAtMost(max)

/**
 * Pure scroll-direction state for the auto-hiding tab bar. Hides on a decisive scroll down and
 * reveals on the first decisive scroll up; small jitter under [threshold] is ignored.
 */
class ChromeAutoHide(private val threshold: Float = 16f) {
    private var anchor = 0f
    private var started = false
    var hidden: Boolean = false
        private set

    fun reset(atOffset: Float = 0f) {
        anchor = atOffset
        started = true
        hidden = false
    }

    fun onScroll(offset: Float, maxOffset: Float = Float.MAX_VALUE): Boolean {
        if (!started) reset(offset)
        if (offset <= 2f) {
            anchor = offset
            hidden = false
            return false
        }
        if (offset >= maxOffset - 2f && maxOffset > 0f) {
            anchor = offset
            return hidden
        }
        val delta = offset - anchor
        if (delta > threshold) {
            hidden = true
            anchor = offset
        } else if (delta < -threshold) {
            hidden = false
            anchor = offset
        }
        return hidden
    }
}

/**
 * Content entrance: a short fade and 8 dp rise, staggered by list position. Layout is unaffected
 * (graphics layer only) so measuring and scroll extents never jump mid-animation.
 */
@Composable
fun Modifier.entranceReveal(index: Int = 0, key: Any? = Unit, animate: Boolean = true): Modifier {
    // Freeze the first-visit decision for this key so a later "already seen" flag cannot cut an
    // in-flight stagger short; a fresh composition on a later visit reads the latest flag.
    val allow = remember(key) { animate }
    val reduce = LocalReduceMotion.current || !allow
    var shown by remember(key) { mutableStateOf(reduce) }
    LaunchedEffect(key) { shown = true }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (reduce) 0 else GdMotion.ENTRANCE_MS,
            delayMillis = if (reduce) 0 else staggerDelayMs(index),
            easing = GdMotion.Easing
        ),
        label = "entrance"
    )
    return this.graphicsLayer {
        alpha = progress
        translationY = (1f - progress) * 8.dp.toPx()
    }
}
