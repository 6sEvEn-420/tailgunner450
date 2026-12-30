package com.tailgunner450.app

/**
 * Pure pieces of the Google Maps Layers shortcut: label matching, what to do from one screen
 * snapshot, and the tiny result protocol shared with the Shizuku helper. Keeping these free of
 * Android types lets the JVM tests cover the decisions without a UI.
 */
object LayersLabels {
    const val MAPS_PACKAGE = "com.google.android.apps.maps"
    const val LAYERS = "Layers"
    const val TRAFFIC = "Traffic"
    const val BUILDINGS = "Raised buildings"
    const val CLOSE_MENU = "Close menu"

    /** Same label rule as the helper's uiautomator parser: exact, trimmed, case-insensitive. */
    fun matches(desc: String?, text: String?, label: String): Boolean {
        val d = desc?.trim().orEmpty()
        val t = text?.trim().orEmpty()
        return label.equals(d, ignoreCase = true) || label.equals(t, ignoreCase = true)
    }
}

/**
 * One scan of Google Maps' active window. A null toggle means that checkable node was not found;
 * [menuOpen] is true when any Layers-menu node (either toggle or the Close button) is present.
 */
data class LayersSnapshot(
    val mapsVisible: Boolean = false,
    val hasContent: Boolean = false,
    val layersButton: Boolean = false,
    val traffic: Boolean? = null,
    val buildings: Boolean? = null,
    val closeMenu: Boolean = false
) {
    val menuOpen: Boolean get() = traffic != null || buildings != null || closeMenu
    val togglesPresent: Boolean get() = traffic != null && buildings != null
}

enum class LayersStep {
    WAIT,
    OPEN_MENU,
    TAP_TRAFFIC,
    TAP_BUILDINGS,
    CLOSE_MENU,
    FAIL_MISSING_TOGGLES
}

object LayersPlan {
    /**
     * What to do from one snapshot. The menu is only acted on when both toggles are readable, so
     * an unexpected layout is never tapped blindly. Traffic is checked before Raised buildings.
     */
    fun choose(s: LayersSnapshot): LayersStep {
        if (s.menuOpen) {
            if (!s.togglesPresent) return LayersStep.FAIL_MISSING_TOGGLES
            return when {
                s.traffic == false -> LayersStep.TAP_TRAFFIC
                s.buildings == false -> LayersStep.TAP_BUILDINGS
                else -> LayersStep.CLOSE_MENU
            }
        }
        if (s.layersButton) return LayersStep.OPEN_MENU
        return LayersStep.WAIT
    }

    fun successMessage(trafficWasOn: Boolean, buildingsWasOn: Boolean): String {
        val traffic = if (trafficWasOn) "already on" else "switched on"
        val buildings = if (buildingsWasOn) "already on" else "switched on"
        return "Traffic $traffic, Raised buildings $buildings"
    }
}

/** Result strings returned by the accessibility binder and parsed by the Shizuku helper. */
object LayersResult {
    const val OK_PREFIX = "ok:"
    const val UNAVAILABLE = "unavailable"
    const val BUSY = "busy"
    const val CANCELLED = "cancelled"
    const val NOT_BROWSING = "not browsing"

    fun ok(message: String): String = OK_PREFIX + message
    fun isOk(raw: String?): Boolean = raw != null && raw.startsWith(OK_PREFIX)
    fun message(raw: String): String = if (raw.startsWith(OK_PREFIX)) raw.substring(OK_PREFIX.length) else raw
}
