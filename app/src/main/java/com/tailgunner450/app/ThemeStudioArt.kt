package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/**
 * Bespoke procedural studio artwork for the nine non-Blue-Hour Guerrilla 450 colours. Every
 * colour is its own full-frame editorial studio still-life (`{id}_stage.webp`, 1052x600) baked
 * from an original WebGL scene in `design/theme-studios/`; nothing is a recolour of a shared
 * template and no third-party imagery is used. Blue Hour, Liquid Chrome and the five Heritage
 * editions keep their separate art paths.
 *
 * The WebP files ship as Android classpath resources and are streamed into BitmapFactory on first
 * use. Only the active colour stays decoded: [entry] keeps a single theme and replaces the
 * previous entry on a switch, so nine studios never decode at once; the superseded bitmap becomes
 * collectable as soon as no frame is drawing it. RideService's hardware canvas and Compose's
 * ImageBitmap share the same decoded bitmap.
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

    /** Per-theme studio descriptors shown as chips in the active theme hero. */
    fun chips(id: String): List<String> = when (id) {
        "cobaltcrest" -> listOf("Cobalt Glass Wave", "Shattered Porcelain", "Frosted Plinth", "Ice Dust")
        "waspseason" -> listOf("Wasp Enamel", "Hornet Coil", "Violet Arc", "Carbon Ribbon")
        "playanoir" -> listOf("Obsidian Shard", "Ember Fissure", "Smoke Veil", "Wet Slate")
        "gildedember" -> listOf("Molten Pour", "Crimson Lacquer", "Gold Droplets", "Atelier Light")
        "bronzepatina" -> listOf("Bronze Relic", "Verdigris Vein", "Vault Light", "Stone Plinth")
        "ashfall" -> listOf("Basalt Stack", "Living Moss", "Ash Mist", "Wabi Light")
        "acidcanopy" -> listOf("Emerald Frond", "Lime Slash", "Cobalt Root", "Greenhouse Shadow")
        "scarletapex" -> listOf("Aero Vane", "Carbon Weave", "Blued Titanium", "Redline Rim")
        "apexnoir" -> listOf("Graphite Monolith", "ECG Pulse", "Machined Groove", "Mono Grid")
        else -> emptyList()
    }

    /** Focal point of the sculpture inside the 1052x600 stage, used for cards and marks. */
    fun focus(id: String): Focus = when (id) {
        "cobaltcrest" -> Focus(0.70f, 0.48f)
        "waspseason" -> Focus(0.65f, 0.50f)
        "playanoir" -> Focus(0.67f, 0.51f)
        "gildedember" -> Focus(0.68f, 0.54f)
        "bronzepatina" -> Focus(0.66f, 0.50f)
        "ashfall" -> Focus(0.66f, 0.52f)
        "acidcanopy" -> Focus(0.67f, 0.52f)
        "scarletapex" -> Focus(0.68f, 0.50f)
        "apexnoir" -> Focus(0.66f, 0.52f)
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
     * Returns the active studio artwork for [id], decoding it on first use and releasing the
     * previous colour's bitmap on a switch. Synchronised only on a cache miss, so steady-state
     * frames take the volatile fast path without locking or allocating. Compose callers must call
     * this off the main thread and draw only [peek] results so first-use decoding never janks.
     */
    fun entry(id: String): Entry {
        require(supports(id)) { "No studio artwork for theme: $id" }
        current?.let { if (it.id == id) return it }
        synchronized(this) {
            current?.let { if (it.id == id) return it }
            val decoded = Entry(
                id = id,
                stage = decode("com/tailgunner450/app/${id}_stage.webp", "$id studio stage")
            )
            current = decoded
            return decoded
        }
    }

    /** Active theme id (test hook; the steady-state check is the volatile [current] fast path). */
    internal val cachedId: String? get() = current?.id
}
