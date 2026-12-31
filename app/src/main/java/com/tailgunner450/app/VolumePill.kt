package com.tailgunner450.app

/**
 * Volume-mode pill: the quiet glass tag drawn in our 526x300 frame while the handlebar stick is
 * steering the phone's media volume (`StickMode.VOLUME`), plus the pure timing that drives it.
 *
 * The dash's native media screen is drawn by the firmware, so the pill lives in our own frame
 * (phone Dash preview, simulator, and any time our frame is on the glass). It replaces the old
 * volume text toasts:
 *
 *  - [VolumePillCore.enter]   Down in Media mode: an expanded hint (speaker, VOLUME and the
 *                             left/right/up arrows with Media) shows for [VolumePillCore.HINT_MS],
 *                             then the capsule eases back to its resting width over
 *                             [VolumePillCore.CONTRACT_MS].
 *  - [VolumePillCore.adjust]  Left/Right steps the phone's media volume: for
 *                             [VolumePillCore.ADJUST_MS] the label slot reads "level/max" (any
 *                             hint still on screen ends at once) while the level bar fills and the
 *                             pill gets a gentle emphasis.
 *  - [VolumePillCore.hint]    Down / pressed-in again in Volume mode: one [VolumePillCore.PULSE_MS]
 *                             emphasis pulse, no text and no toast.
 *  - [VolumePillCore.exit]    Up, Back or any map-screen press: fades out over
 *                             [VolumePillCore.FADE_MS].
 *
 * [VolumePillState] is the small immutable snapshot RideService keeps (control thread writes a new
 * copy, render thread reads it). [VolumePillCore.visual] resolves it to what the renderer paints
 * at a given wall-clock time (the same clock as [DashRenderer.FrameState.now]).
 */
data class VolumePillState(
    /** True while StickPolicy is in StickMode.VOLUME. */
    val active: Boolean = false,
    /** Wall-clock ms until which the expanded entry hint is shown. */
    val hintUntilMs: Long = 0L,
    /** Wall-clock ms until which the label slot reads "level/max" and the pill stays emphasised. */
    val adjustUntilMs: Long = 0L,
    /** Wall-clock ms of the last hint pulse (0 = none). */
    val pulseAtMs: Long = 0L,
    /** Wall-clock ms when volume mode was left; drives the fade-out (0 = not left). */
    val exitedAtMs: Long = 0L,
    val level: Int = 0,
    val max: Int = 0
)

/** Resolved pill appearance for one frame; null from [VolumePillCore.visual] means draw nothing. */
data class VolumePillVisual(
    /** 0 = expanded entry hint, 1 = resting width; values between are the contraction ease. */
    val contraction: Float = 1f,
    /** 0..1 emphasis on the hairline, glyph and level fill (hint pulse or adjust glow). */
    val pulse: Float = 0f,
    /** 0..1 overall opacity; below 1 only during the exit fade. */
    val alpha: Float = 1f,
    /** True while "level/max" replaces the VOLUME word. */
    val readout: Boolean = false,
    val level: Int = 0,
    val max: Int = 0
)

/** Geometry of the pill in 526x300 stream pixels (shared by [DashRenderer] and the tests). */
object VolumePillLayout {
    const val CX = 263f
    const val HEIGHT = 26f
    const val RADIUS = 13f
    const val PAD_L = 11f
    const val PAD_R = 12f
    /** Speaker glyph box (square). */
    const val GLYPH = 14f
    const val GAP_GLYPH = 7f
    const val LABEL_SIZE = 10.5f
    /** Letter spacing of the tracked VOLUME label, in em. */
    const val LABEL_TRACKING = 0.14f
    /** Fixed label slot; the resting pill never reflows while the readout swaps in. */
    const val LABEL_SLOT = 52f
    const val GAP_BAR = 10f
    const val BAR_W = 46f
    const val BAR_H = 4f
    const val NUM_SIZE = 11f
    const val HINT_SIZE = 10.5f
    const val HINT_MINUS_SIZE = 12f
    /** Gap between the VOLUME word and the expanded hint group. */
    const val HINT_GAP = 14f

    /** Resting width: padL + glyph + gap + label slot + gap + bar + padR (= 152 px for VOLUME). */
    fun restWidth(wordW: Float): Float =
        PAD_L + GLYPH + GAP_GLYPH + maxOf(LABEL_SLOT, wordW) + GAP_BAR + BAR_W + PAD_R

    /** Expanded width: padL + glyph + gap + word + gap + hint group + padR. */
    fun hintWidth(wordW: Float, hintW: Float): Float =
        PAD_L + GLYPH + GAP_GLYPH + wordW + HINT_GAP + hintW + PAD_R

    /** Width at a resolved [contraction] (0 = expanded hint, 1 = resting pill). */
    fun width(contraction: Float, wordW: Float, hintW: Float): Float {
        val rest = restWidth(wordW)
        return rest + (hintWidth(wordW, hintW) - rest) * (1f - contraction.coerceIn(0f, 1f))
    }

    // Vertical anchors (pill bottom edge): the lowest clear centre band on each screen.
    /** Home: between the media card (ends y 220) and the status row (baseline y 283). */
    const val HOME_BOTTOM = 284f
    /** Navigation: lifted above the ETA chip (top 244) and the Updating map chip (top 256). */
    const val NAV_BOTTOM = 238f
    /** Now Playing: docked on the album sleeve's bottom edge (252), 7 px above the caption (259). */
    const val NOW_PLAYING_BOTTOM = 252f
}

/**
 * Pure timing for the volume-mode pill. Every function takes the previous snapshot and the current
 * wall-clock time and returns a new snapshot; nothing here reads a clock, Android state or locks.
 * Clock jumps backwards are tolerated (envelopes clamp) so a time correction never throws or
 * divides by zero.
 */
object VolumePillCore {
    /** How long the expanded entry hint stays fully open before contracting. */
    const val HINT_MS = 2400L
    /** How long the contraction back to the resting width takes (eased). */
    const val CONTRACT_MS = 220L
    /** How long the "level/max" readout stays after a volume step. */
    const val ADJUST_MS = 1100L
    /** Duration of one hint pulse. */
    const val PULSE_MS = 180L
    /** Duration of the exit fade. */
    const val FADE_MS = 180L
    const val PULSE_HINT = 0.85f
    const val PULSE_ADJUST = 0.25f

    /** Down in Media mode: enter Volume mode with a fresh expanded entry hint. */
    fun enter(prev: VolumePillState, nowMs: Long, level: Int, max: Int): VolumePillState =
        VolumePillState(
            active = true,
            hintUntilMs = nowMs + HINT_MS,
            adjustUntilMs = 0L,
            pulseAtMs = 0L,
            exitedAtMs = 0L,
            level = level.coerceAtLeast(0),
            max = max.coerceAtLeast(0)
        )

    /**
     * Left/Right volume step. A successful step shows "level/max" for [ADJUST_MS] and ends any
     * entry hint at once; a failed step shows nothing new (the failure toast carries the reason),
     * ends any hint/readout and keeps the last known real level.
     */
    fun adjust(prev: VolumePillState, nowMs: Long, ok: Boolean, level: Int, max: Int): VolumePillState {
        if (!prev.active) return prev
        if (!ok) {
            val keep = max > 0 && max >= level
            return prev.copy(
                hintUntilMs = minOf(prev.hintUntilMs, nowMs),
                adjustUntilMs = 0L,
                level = if (keep) level.coerceAtLeast(0) else prev.level,
                max = if (keep) max else prev.max
            )
        }
        return prev.copy(
            hintUntilMs = minOf(prev.hintUntilMs, nowMs),
            adjustUntilMs = nowMs + ADJUST_MS,
            level = level.coerceAtLeast(0),
            max = max.coerceAtLeast(0)
        )
    }

    /** Down or pressed-in again in Volume mode: one emphasis pulse, nothing else changes. */
    fun hint(prev: VolumePillState, nowMs: Long): VolumePillState =
        if (prev.active) prev.copy(pulseAtMs = nowMs) else prev

    /**
     * Up, Back or any map-screen press: leave Volume mode and start the fade-out. An entry hint
     * that is still open keeps its width schedule while it fades, so the capsule never snaps.
     */
    fun exit(prev: VolumePillState, nowMs: Long): VolumePillState {
        if (!prev.active) return prev
        return prev.copy(
            active = false,
            adjustUntilMs = 0L,
            pulseAtMs = 0L,
            exitedAtMs = nowMs
        )
    }

    /** Resolve the snapshot to what one frame paints; null means the pill is not on screen. */
    fun visual(state: VolumePillState, nowMs: Long): VolumePillVisual? {
        val contraction = contractionOf(state, nowMs)
        if (!state.active) {
            val exitedAt = state.exitedAtMs
            if (exitedAt <= 0L) return null
            val elapsed = nowMs - exitedAt
            if (elapsed >= FADE_MS) return null
            val alpha = (1f - elapsed.toFloat() / FADE_MS).coerceIn(0f, 1f)
            return VolumePillVisual(
                contraction = contraction,
                pulse = 0f,
                alpha = alpha,
                readout = false,
                level = state.level.coerceAtLeast(0),
                max = state.max.coerceAtLeast(0)
            )
        }
        val pulse = maxOf(hintPulse(state, nowMs), adjustPulse(state, nowMs))
        return VolumePillVisual(
            contraction = contraction.coerceIn(0f, 1f),
            pulse = pulse.coerceIn(0f, 1f),
            alpha = 1f,
            readout = nowMs < state.adjustUntilMs,
            level = state.level.coerceAtLeast(0),
            max = state.max.coerceAtLeast(0)
        )
    }

    /** 0 = fully expanded entry hint, 1 = resting width; eases at the end of the hint. */
    private fun contractionOf(state: VolumePillState, nowMs: Long): Float {
        val hintRemaining = state.hintUntilMs - nowMs
        if (hintRemaining <= 0L) return 1f
        val p = 1f - (hintRemaining.toFloat() / CONTRACT_MS).coerceIn(0f, 1f)
        return easeOutCubic(p).coerceIn(0f, 1f)
    }

    private fun hintPulse(state: VolumePillState, nowMs: Long): Float {
        if (state.pulseAtMs <= 0L) return 0f
        val elapsed = (nowMs - state.pulseAtMs).coerceAtLeast(0L)
        if (elapsed >= PULSE_MS) return 0f
        return (1f - elapsed.toFloat() / PULSE_MS) * PULSE_HINT
    }

    private fun adjustPulse(state: VolumePillState, nowMs: Long): Float {
        val remaining = state.adjustUntilMs - nowMs
        if (remaining <= 0L) return 0f
        return (remaining.toFloat() / ADJUST_MS).coerceIn(0f, 1f) * PULSE_ADJUST
    }

    private fun easeOutCubic(p: Float): Float {
        val inv = 1f - p
        return 1f - inv * inv * inv
    }
}
