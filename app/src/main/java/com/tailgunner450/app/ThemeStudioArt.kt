package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Lossless 1052x600 PNG poster frames for the nine non-Blue-Hour Guerrilla 450 theme films.
 * Each PNG is the matching still from the 16-second H.264 loop in `design/theme-videos/`; turning
 * "Animated wallpaper on the dash" off streams this crisp poster instead of decoding the film.
 * Blue Hour, Liquid Chrome and Heritage editions keep their separate art paths.
 *
 * Only the active colour stays decoded: [entry] holds a single theme and replaces the previous
 * entry on a switch. RideService's canvas and Compose's ImageBitmap share the decoded bitmap.
 */
object ThemeStudioArt {
    const val STAGE_WIDTH = 1052
    const val STAGE_HEIGHT = 600

    /** Focal point (0..1 of the stage) used for the small hero mark and baked card crops. */
    data class Focus(val x: Float, val y: Float)

    fun supports(id: String): Boolean = when (id) {
        "cobaltcrest", "waspseason", "playanoir", "gildedember",
        "bronzepatina", "ashfall", "acidcanopy", "scarletapex", "apexnoir" -> true
        else -> false
    }

    /** Per-theme cinema world descriptors shown as chips in the active theme hero. */
    fun chips(id: String): List<String> = when (id) {
        "cobaltcrest" -> listOf("Gerstner Ocean", "Porcelain Foam", "Cobalt SSS", "Dawn Glints")
        "waspseason" -> listOf("Turbine Array", "Forged Carbon", "Hazard Gold", "Anodized Edge")
        "playanoir" -> listOf("Obsidian Sand", "Thin-Film Sheen", "Caldera Glow", "Glass Tide")
        "gildedember" -> listOf("Anisotropic Gold", "Curl Lacquer", "Crimson Rim", "AgX Studio")
        "bronzepatina" -> listOf("Cymatic Field", "Liquid Bronze", "Verdigris Node", "Synth Traces")
        "ashfall" -> listOf("Layered Ridges", "Valley Mist", "Sage Canopy", "Overcast Sun")
        "acidcanopy" -> listOf("Hyperbolic Vault", "Warp Plasma", "Iridescent Prism", "Acid Lime")
        "scarletapex" -> listOf("GP Rumble Kerb", "Rain Asphalt", "Brake Ribbons", "Floodlight Mist")
        "apexnoir" -> listOf("Carbon Weave", "Stealth Facets", "Anamorphic Red", "Titanium Edge")
        else -> emptyList()
    }

    /** Focal point inside the 1052x600 stage (synced with render_worlds.py). */
    fun focus(id: String): Focus = when (id) {
        "cobaltcrest" -> Focus(0.52f, 0.62f)
        "waspseason" -> Focus(0.50f, 0.54f)
        "playanoir" -> Focus(0.50f, 0.62f)
        "gildedember" -> Focus(0.52f, 0.55f)
        "bronzepatina" -> Focus(0.50f, 0.52f)
        "ashfall" -> Focus(0.50f, 0.56f)
        "acidcanopy" -> Focus(0.50f, 0.50f)
        "scarletapex" -> Focus(0.50f, 0.62f)
        "apexnoir" -> Focus(0.50f, 0.54f)
        else -> Focus(0.5f, 0.5f)
    }

    class Entry internal constructor(
        val id: String,
        val stage: Bitmap
    ) {
        val stageImage: ImageBitmap by lazy { stage.asImageBitmap() }
    }

    @Volatile
    private var current: Entry? = null

    private fun decode(resource: String, label: String): Bitmap {
        val stream = ThemeStudioArt::class.java.classLoader?.getResourceAsStream(resource)
            ?: error("$label resource is missing: $resource")
        val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = stream.use { BitmapFactory.decodeStream(it, null, options) }
        return requireNotNull(bitmap) { "$label could not be decoded" }
    }

    /** Lock-free lookup of the already-decoded active stage; null when this id still needs [entry]. */
    internal fun peek(id: String): Entry? = current?.let { if (it.id == id) it else null }

    /**
     * Returns the active 3D world artwork for [id], decoding it on first use and releasing the
     * previous colour's bitmap on a switch. Compose callers must call this off the main thread.
     */
    fun entry(id: String): Entry {
        require(supports(id)) { "No studio artwork for theme: $id" }
        current?.let { if (it.id == id) return it }
        synchronized(this) {
            current?.let { if (it.id == id) return it }
            val decoded = Entry(
                id = id,
                stage = decode("com/tailgunner450/app/${id}_stage.png", "$id studio stage")
            )
            current = decoded
            return decoded
        }
    }

    /** Active theme id (test hook). */
    internal val cachedId: String? get() = current?.id
}
