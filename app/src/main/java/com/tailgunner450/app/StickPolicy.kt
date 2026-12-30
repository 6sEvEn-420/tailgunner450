package com.tailgunner450.app

/** The dash screen the stick codes say we are on. Every connection starts on the dash's map screen. */
enum class StickScreen { MAP, MEDIA }

/** On the dash's native media screen: steering the song or steering the volume. */
enum class StickMode { MEDIA, VOLUME }

/** What one stick press does. Calls are checked first, then the screen and media-mode rules. */
sealed interface StickAction {
    data object AnswerCall : StickAction
    data object EndCall : StickAction
    data object ZoomIn : StickAction
    data object ZoomOut : StickAction
    data object Recentre : StickAction
    data object EnterMediaScreen : StickAction
    data object BackToMapScreen : StickAction
    data object PreviousTrack : StickAction
    data object NextTrack : StickAction
    data object PlayPause : StickAction
    data object EnterVolume : StickAction
    data object ExitVolume : StickAction
    data object VolumeDown : StickAction
    data object VolumeUp : StickAction
    data object PlayPauseHint : StickAction
    data object VolumeHint : StickAction
    data object ExitNavigation : StickAction
    data object Waypoint : StickAction
    data class Unknown(val code: Int) : StickAction
}

/**
 * Handlebar stick controls as a pure state machine (unit tests in StickPolicyTest).
 *
 * The dash firmware owns which screen the stick is on and which codes it sends:
 *  - Dash map screen (our projected map/home): Left 0x14, Right 0x13, Down 0x15 and pressed-in 0x18
 *    reach the app. Up never does: the dash shows its own "Exit navigation?" box and sends Back
 *    0x12 only when the rider confirms YES. Pressed-in is the dash's own one-tap switch to its
 *    native media screen; no hold is needed or used anywhere.
 *  - Dash native media screen: Left 0x0A, Right 0x09, pressed-in 0x05, Up 0x06 and Down 0x07 reach
 *    the app. Back 0x12 is the dash returning to its map/home screen; the app cannot switch the
 *    dash's screen itself, it only follows the codes.
 *
 * Map screen keeps zoom (left/right) and re-centre (down). On the dash's media screen there are
 * two modes:
 *  - [StickMode.MEDIA] (always the start after entering): Left previous, Right next, Up
 *    play/pause, Down -> [StickMode.VOLUME]. Pressed-in (0x05) never plays or pauses: the press
 *    that opens the dash's native media screen can arrive as its centre code 0x05 (before or
 *    after 0x18), so pressed-in in media mode is inert and only returns
 *    [StickAction.PlayPauseHint]; opening the media screen never pauses the song either. Up is
 *    the only play/pause control. Up (0x06) is a media-screen code and cannot make the firmware
 *    leave its media screen, so the state deliberately stays on [StickScreen.MEDIA]: a following
 *    Back (0x12) is still the dash's back, never the map screen's "Exit navigation?" YES.
 *  - [StickMode.VOLUME]: Left volume down, Right volume up, Up -> back to [StickMode.MEDIA].
 *    Pressed-in never plays or pauses and Down stays in volume; both only return
 *    [StickAction.VolumeHint].
 *
 * Calls always win as actions, exactly as before: while ringing Up (0x06) or pressed-in (0x18 on
 * the map screen) answers; on a ringing or active call Down (0x07 or 0x15) declines or ends it.
 * The screen is still observed first (the dash firmware has already switched or is on that screen
 * before it sends the code), so answering with pressed-in on the map screen — which switches the
 * dash to its media screen — leaves the state on the media screen and the next Back is a media
 * Back, not the map screen's "Exit navigation?" YES. A call action does not otherwise change the
 * mode.
 *
 * Screen tracking: any map-only code puts the state on the map screen, any media-only code on
 * the media screen, the map screen's press-in (0x18) enters the media screen, and Back in the
 * media screen returns to the map screen. A fresh media-screen entry always starts in
 * [StickMode.MEDIA]. 0x18 is the map screen's press-in only; if a stray one ever arrives on the
 * media screen, the state stays there (never resets to map, so the next Back is still the media
 * Back, not "Exit navigation?"). Not thread-safe: RideService calls this only from its single
 * control thread.
 */
class StickPolicy {
    var screen: StickScreen = StickScreen.MAP
        private set
    var mode: StickMode = StickMode.MEDIA
        private set

    /** New dash connection or ride: the dash starts in its map screen. */
    fun reset() {
        screen = StickScreen.MAP
        mode = StickMode.MEDIA
    }

    fun onButton(code: Int, callPhase: CallPhase = CallPhase.IDLE): StickAction {
        // Observe the dash screen the code came from first: the dash firmware has already
        // switched (or is on) that screen, even when the press ends up handling a call.
        when (code) {
            MAP_LEFT, MAP_RIGHT, MAP_DOWN -> toMap()
            in MEDIA_CODES -> if (screen != StickScreen.MEDIA) enterMedia()
            CLICK -> enterMedia()
        }
        // Calls first as actions, unchanged. A call action does not change the mode.
        if (callPhase == CallPhase.RINGING && (code == MEDIA_UP || code == CLICK)) {
            return StickAction.AnswerCall
        }
        if (callPhase != CallPhase.IDLE && (code == MEDIA_DOWN || code == MAP_DOWN)) {
            return StickAction.EndCall
        }
        return when (code) {
            MAP_LEFT -> StickAction.ZoomIn
            MAP_RIGHT -> StickAction.ZoomOut
            MAP_DOWN -> StickAction.Recentre
            CLICK -> StickAction.EnterMediaScreen
            BACK -> if (screen == StickScreen.MEDIA) {
                toMap()
                StickAction.BackToMapScreen
            } else {
                StickAction.ExitNavigation
            }
            in MEDIA_CODES -> onMediaButton(code)
            WAYPOINT -> StickAction.Waypoint
            else -> StickAction.Unknown(code)
        }
    }

    private fun onMediaButton(code: Int): StickAction {
        return when (mode) {
            StickMode.MEDIA -> when (code) {
                PREV_TRACK -> StickAction.PreviousTrack
                NEXT_TRACK -> StickAction.NextTrack
                MEDIA_UP -> StickAction.PlayPause
                MEDIA_DOWN -> { mode = StickMode.VOLUME; StickAction.EnterVolume }
                PLAY_PAUSE -> StickAction.PlayPauseHint
                else -> StickAction.Unknown(code)
            }
            StickMode.VOLUME -> when (code) {
                PREV_TRACK -> StickAction.VolumeDown
                NEXT_TRACK -> StickAction.VolumeUp
                MEDIA_UP -> { mode = StickMode.MEDIA; StickAction.ExitVolume }
                MEDIA_DOWN, PLAY_PAUSE -> StickAction.VolumeHint
                else -> StickAction.Unknown(code)
            }
        }
    }

    private fun enterMedia() {
        screen = StickScreen.MEDIA
        mode = StickMode.MEDIA
    }

    private fun toMap() {
        screen = StickScreen.MAP
        mode = StickMode.MEDIA
    }

    companion object {
        // Stick codes measured on the bike (cross-checked against REau and better-dash). 0x0B and
        // 0x22 are connection noise / unconfirmed and do nothing.
        const val PLAY_PAUSE = 0x05   // media screen: stick pressed in (inert; never play/pause)
        const val MEDIA_UP = 0x06     // media screen: stick up = play/pause (media) / exit volume
        const val MEDIA_DOWN = 0x07   // media screen: stick down
        const val NEXT_TRACK = 0x09   // media screen: stick right = next track
        const val PREV_TRACK = 0x0A   // media screen: stick left = previous track
        const val BACK = 0x12         // media screen: dash back to map; map screen: YES to Exit navigation?
        const val MAP_RIGHT = 0x13    // map screen: stick right = zoom out
        const val MAP_LEFT = 0x14     // map screen: stick left = zoom in
        const val MAP_DOWN = 0x15     // map screen: stick down = recentre / live view
        const val CLICK = 0x18        // map screen: stick pressed in = dash's media screen
        const val WAYPOINT = 0x20

        private val MEDIA_CODES = setOf(PLAY_PAUSE, MEDIA_UP, MEDIA_DOWN, NEXT_TRACK, PREV_TRACK)
    }
}
