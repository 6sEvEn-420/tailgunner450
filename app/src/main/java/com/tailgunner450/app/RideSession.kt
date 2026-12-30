package com.tailgunner450.app

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicBoolean

/** Live, read-only view of what the ride service is doing, consumed by Compose. */
data class RideState(
    val running: Boolean = false,
    val phase: String = "Idle",
    val detail: String = "",
    val linkState: String = "IDLE",
    val linkDetail: String = "",
    val streaming: Boolean = false,
    /** True only while video is actually being projected (false after the rider exits nav on the dash). */
    val projectionActive: Boolean = false,
    val mapsOnDash: Boolean = false,
    val fps: Int = 0,
    val bitrateKbps: Int = 0,
    val measuredKbps: Int = 0,
    /** Phone battery temperature in °C (drives the adaptive thermal mode), not the weather. */
    val thermalC: Float = 0f,
    val thermalLevel: String = "Cool",
    /** Real outside temperature in °C sent to the dash in the heartbeat's 0x06 0x10 byte. */
    val outsideC: Int = AmbientWeatherCore.FALLBACK_C,
    /** "live", "cached" or "fallback". */
    val outsideSource: String = AmbientWeatherCore.SOURCE_FALLBACK,
    val outsideUpdatedAtMs: Long = 0L,
    val framesSent: Long = 0,
    val dashKeyAcks: Long = 0,
    val dashFrameAcks: Long = 0,
    val locked: Boolean = false,
    val preview: Bitmap? = null,
    /** True when [preview] is an overlay-only frame and the UI paints the live studio underneath. */
    val previewLiveBackdrop: Boolean = false,
    val error: String? = null
)

object RideSession {
    private val _state = MutableStateFlow(RideState())
    val state: StateFlow<RideState> = _state
    val uiVisible = AtomicBoolean(false)

    fun update(block: (RideState) -> RideState) {
        _state.update(block)
    }

    fun setPreview(bitmap: Bitmap?, liveBackdrop: Boolean = false) {
        _state.update { it.copy(preview = bitmap, previewLiveBackdrop = bitmap != null && liveBackdrop) }
    }
}
