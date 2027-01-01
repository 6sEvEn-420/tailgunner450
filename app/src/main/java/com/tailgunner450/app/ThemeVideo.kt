package com.tailgunner450.app

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap

/**
 * The eleven Guerrilla 450 theme films and their still frames.
 *
 * Each of the eleven factory colours ships as a 1052x600, 30 fps, 16.0-second H.264 MP4 loop
 * (exactly 480 frames) rendered offline from the PC-HDR pipeline in `design/theme-videos/`.
 * The matching lossless 1052x600 PNG is the poster frame used whenever the film is not playing:
 * Home detail City/Minimal, custom wallpapers, Album art mode, reduced motion, software/test
 * canvases, and Full mode with "Animated wallpaper on the dash" switched off.
 *
 * The bike's Tripper Dash stream is 526x300 at <= 6 fps, so [ThemeVideoDashDecoder] samples the
 * same film into the native dash frame instead of asking the phone GPU to run a live shader.
 */
object ThemeVideo {
    const val TAG = "ThemeVideo"
    const val DURATION_MS = 16_000L
    const val DURATION_SECONDS = 16.0f
    const val FPS = 30
    const val FRAME_COUNT = 480
    const val WIDTH = 1052
    const val HEIGHT = 600
    const val ASPECT = WIDTH.toFloat() / HEIGHT.toFloat()
    const val STREAM_WIDTH = DashRenderer.W
    const val STREAM_HEIGHT = DashRenderer.H

    /** Safe 24-hour Float32 precision horizon for the monotonic stream clock. */
    internal const val HORIZON_MILLIS = 86_400_000L

    val IDS: List<String> = listOf(
        "bluehour", "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "quicksilver", "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir"
    )
    private val ID_SET = IDS.toSet()

    /** True for the eleven factory colour themes that ship a film + poster. */
    fun supports(themeId: String): Boolean = themeId in ID_SET

    /** Raw resource for the theme's 16-second MP4 loop, or 0 for Heritage/unknown themes. */
    fun rawRes(themeId: String): Int = when (themeId) {
        "bluehour" -> R.raw.theme_bluehour
        "cobaltcrest" -> R.raw.theme_cobaltcrest
        "waspseason" -> R.raw.theme_waspseason
        "playanoir" -> R.raw.theme_playanoir
        "gildedember" -> R.raw.theme_gildedember
        "quicksilver" -> R.raw.theme_quicksilver
        "bronzepatina" -> R.raw.theme_bronzepatina
        "ashfall" -> R.raw.theme_ashfall
        "acidcanopy" -> R.raw.theme_acidcanopy
        "scarletapex" -> R.raw.theme_scarletapex
        "apexnoir" -> R.raw.theme_apexnoir
        else -> 0
    }

    /** Resource entry name for [themeId], for logs/tests. */
    fun rawName(themeId: String): String? = when (themeId) {
        "bluehour", "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "quicksilver", "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir" ->
            "theme_$themeId"
        else -> null
    }

    val motionLabels: Map<String, String> = mapOf(
        "bluehour" to "Infinite Glass",
        "cobaltcrest" to "Infinite Haze",
        "waspseason" to "Infinite Torque",
        "playanoir" to "Infinite Tide",
        "gildedember" to "Infinite Gold",
        "quicksilver" to "Infinite Chrome",
        "bronzepatina" to "Infinite Foundry",
        "ashfall" to "Infinite Mist",
        "acidcanopy" to "Infinite Trip",
        "scarletapex" to "Infinite Apex",
        "apexnoir" to "Infinite Scan",
    )

    fun motionLabel(themeId: String): String = motionLabels[themeId] ?: "Still"

    /**
     * Monotonic seconds for the film clock. Uses a 24-hour horizon so Float32 stays accurate to
     * ~8 ms and never introduces a short local wrap; the film itself loops seamlessly every 16 s.
     */
    fun continuousSecondsMillis(elapsedMillis: Long): Float =
        Math.floorMod(elapsedMillis, HORIZON_MILLIS) / 1000f

    fun continuousSecondsNanos(elapsedNanos: Long): Float =
        continuousSecondsMillis(elapsedNanos / 1_000_000L)

    /** Full-resolution still for the phone hero / preview when the film is not playing. */
    fun heroImage(themeId: String): ImageBitmap = when (themeId) {
        "bluehour" -> BlueHourStudioArt.stageImage
        "quicksilver" -> LiquidChromeArt.heroImage
        else -> ThemeStudioArt.entry(themeId).stageImage
    }

    /**
     * Already-decoded still for Compose overlays; null if a studio theme has not been preloaded
     * yet (callers preload on IO before setting the theme, never on the UI thread here).
     */
    fun peekHeroImage(themeId: String): ImageBitmap? = when (themeId) {
        "bluehour" -> BlueHourStudioArt.stageImage
        "quicksilver" -> LiquidChromeArt.heroImage
        else -> ThemeStudioArt.peek(themeId)?.stageImage
    }

    /** Static poster bitmap drawn into the 526x300 dash stream when the film is not playing. */
    fun dashStillBitmap(themeId: String): Bitmap = when (themeId) {
        "bluehour" -> BlueHourStudioArt.stageBitmap
        "quicksilver" -> LiquidChromeArt.dashBitmap
        else -> ThemeStudioArt.entry(themeId).stage
    }
}
