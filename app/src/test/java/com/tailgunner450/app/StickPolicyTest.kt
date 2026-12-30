package com.tailgunner450.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The stick's dash-screen and media/volume state machine (StickPolicy):
 * - dash map screen: zoom/re-centre unchanged, single press-in enters the dash's media screen;
 * - dash media screen: MEDIA (left/right prev/next, up play/pause, pressed-in only hints, down ->
 *   VOLUME) and VOLUME (left/right volume, up -> MEDIA, pressed-in and down only hint);
 * - pressed-in 0x05 never plays or pauses, and entering the media screen never yields PlayPause;
 * - calls first, unchanged; dash Back returns to the map screen; a fresh entry starts in MEDIA.
 */
class StickPolicyTest {
    private val policy = StickPolicy()

    private fun press(code: Int, call: CallPhase = CallPhase.IDLE): StickAction =
        policy.onButton(code, call)

    private fun assertState(screen: StickScreen, mode: StickMode, hint: String = "") {
        assertEquals("screen $hint", screen, policy.screen)
        assertEquals("mode $hint", mode, policy.mode)
    }

    @Test
    fun connectionStartsOnMapScreenInMediaMode() {
        assertState(StickScreen.MAP, StickMode.MEDIA)
    }

    @Test
    fun mapScreenKeepsZoomAndRecentre() {
        assertEquals(StickAction.ZoomIn, press(StickPolicy.MAP_LEFT))
        assertEquals(StickAction.ZoomOut, press(StickPolicy.MAP_RIGHT))
        assertEquals(StickAction.Recentre, press(StickPolicy.MAP_DOWN))
        assertState(StickScreen.MAP, StickMode.MEDIA)
    }

    @Test
    fun onePressInEntersTheDashMediaScreenInMediaMode() {
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
    }

    @Test
    fun mediaModeControlsTheSong() {
        press(StickPolicy.CLICK)
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK))
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP))
        assertEquals(StickAction.PlayPauseHint, press(StickPolicy.PLAY_PAUSE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
    }

    @Test
    fun enteringTheMediaScreenNeverPlaysOrPauses() {
        // Press-in on the map screen only opens the dash's media screen.
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        // If the same physical press also arrives as the media screen's centre code 0x05, it is
        // inert: it must not pause the song that is playing.
        assertEquals(StickAction.PlayPauseHint, press(StickPolicy.PLAY_PAUSE))
        assertEquals(StickAction.PlayPauseHint, press(StickPolicy.PLAY_PAUSE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        // Even if the dashboard reports entry only as 0x05 (no 0x18 at all), the screen syncs to
        // the media screen and the press is inert instead of pausing the song.
        val entryViaCentre = StickPolicy()
        assertEquals(StickAction.PlayPauseHint, entryViaCentre.onButton(StickPolicy.PLAY_PAUSE))
        assertEquals(StickScreen.MEDIA, entryViaCentre.screen)
        assertEquals(StickMode.MEDIA, entryViaCentre.mode)

        // Reverse order (0x05 before 0x18): still never a play/pause action.
        val reverseOrder = StickPolicy()
        assertEquals(StickAction.PlayPauseHint, reverseOrder.onButton(StickPolicy.PLAY_PAUSE))
        assertEquals(StickAction.EnterMediaScreen, reverseOrder.onButton(StickPolicy.CLICK))
        assertEquals(StickScreen.MEDIA, reverseOrder.screen)
        assertEquals(StickMode.MEDIA, reverseOrder.mode)
    }

    @Test
    fun upIsTheOnlyPlayPauseControlInMediaMode() {
        val codes = listOf(
            StickPolicy.PLAY_PAUSE, StickPolicy.MEDIA_UP, StickPolicy.MEDIA_DOWN,
            StickPolicy.NEXT_TRACK, StickPolicy.PREV_TRACK
        )
        for (code in codes) {
            val p = StickPolicy()
            assertEquals(StickAction.EnterMediaScreen, p.onButton(StickPolicy.CLICK))
            val action = p.onButton(code)
            if (code == StickPolicy.MEDIA_UP) {
                assertEquals("code 0x%02X must play/pause".format(code), StickAction.PlayPause, action)
            } else {
                assertNotEquals(
                    "code 0x%02X must not play/pause".format(code),
                    StickAction.PlayPause, action
                )
            }
            assertEquals(StickScreen.MEDIA, p.screen)
            assertEquals(
                if (code == StickPolicy.MEDIA_DOWN) StickMode.VOLUME else StickMode.MEDIA,
                p.mode
            )
        }

        // Volume mode has no play/pause control at all: Up only returns to Media mode, and the
        // pressed-in / Down codes only hint.
        for (code in codes) {
            val p = StickPolicy()
            p.onButton(StickPolicy.CLICK)
            assertEquals(StickAction.EnterVolume, p.onButton(StickPolicy.MEDIA_DOWN))
            val action = p.onButton(code)
            assertNotEquals(
                "volume-mode code 0x%02X must not play/pause".format(code),
                StickAction.PlayPause, action
            )
            assertEquals(StickScreen.MEDIA, p.screen)
            assertEquals(
                if (code == StickPolicy.MEDIA_UP) StickMode.MEDIA else StickMode.VOLUME,
                p.mode
            )
        }
    }

    @Test
    fun downInMediaModeEntersVolumeAndLeftRightAdjustIt() {
        press(StickPolicy.CLICK)
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)

        // The down press itself changes no volume: left/right do.
        assertEquals(StickAction.VolumeDown, press(StickPolicy.PREV_TRACK))
        assertEquals(StickAction.VolumeUp, press(StickPolicy.NEXT_TRACK))
        assertEquals(StickAction.VolumeUp, press(StickPolicy.NEXT_TRACK))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun upInVolumeModeReturnsToMediaMode() {
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertEquals(StickAction.ExitVolume, press(StickPolicy.MEDIA_UP))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        // Back in media mode: left/right are the song again, not the volume, and up is now
        // play/pause.
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK))
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
    }

    @Test
    fun pressedInMediaModeAndDownInVolumeModeOnlyGiveAHint() {
        press(StickPolicy.CLICK)
        assertEquals(StickAction.PlayPauseHint, press(StickPolicy.PLAY_PAUSE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        // The pressed-in press is inert; media controls still work afterwards.
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertEquals(StickAction.VolumeHint, press(StickPolicy.MEDIA_DOWN))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        assertEquals(StickAction.VolumeHint, press(StickPolicy.PLAY_PAUSE))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        // Still volume mode: next right is still volume up.
        assertEquals(StickAction.VolumeUp, press(StickPolicy.NEXT_TRACK))
    }

    @Test
    fun upInMediaModeNeverTurnsBackIntoMapExitNavigation() {
        // Up (0x06) only arrives on the dash's media screen and does not switch that screen. Even
        // if the rider presses Up expecting to go back, the dash is still in its media screen, so
        // its next Back (0x12) is the dash's own back to map/home, never the map screen's YES to
        // "Exit navigation?" (which would drop the projection).
        press(StickPolicy.CLICK)
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP))
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        assertEquals(StickAction.BackToMapScreen, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)
        // Only now, from the map screen, is Back the exit confirmation.
        assertEquals(StickAction.ExitNavigation, press(StickPolicy.BACK))
    }

    @Test
    fun roundTripMediaToVolumeToMediaAndBack() {
        press(StickPolicy.CLICK)
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK))
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertEquals(StickAction.VolumeDown, press(StickPolicy.PREV_TRACK))
        assertEquals(StickAction.ExitVolume, press(StickPolicy.MEDIA_UP))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        // Back in media mode, Up is play/pause and pressed-in stays inert.
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP))
        assertEquals(StickAction.PlayPauseHint, press(StickPolicy.PLAY_PAUSE))
        // A second down enters volume again, and up returns again.
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertEquals(StickAction.ExitVolume, press(StickPolicy.MEDIA_UP))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
    }

    @Test
    fun backFromTheMediaScreenReturnsToMapAndResetsTheMode() {
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertState(StickScreen.MEDIA, StickMode.VOLUME)

        assertEquals(StickAction.BackToMapScreen, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        // Back on the map screen, Back is again the YES to the dash's "Exit navigation?" box.
        assertEquals(StickAction.ExitNavigation, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)
    }

    @Test
    fun backOnTheMapScreenExitsNavigation() {
        assertEquals(StickAction.ExitNavigation, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)
    }

    @Test
    fun aStrayPressInOnTheMediaScreenKeepsTheMediaScreen() {
        // 0x18 is the map screen's press-in only (the media screen's centre sends 0x05). A stray
        // 0x18 on the media screen must not reset the state to the map screen: the dash would
        // still be on its media screen, so the next Back would be misread as "Exit navigation?".
        press(StickPolicy.CLICK)
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK))

        press(StickPolicy.MEDIA_DOWN)
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        assertEquals(StickAction.BackToMapScreen, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)
        // Only now, on the real map screen, is Back the exit confirmation.
        assertEquals(StickAction.ExitNavigation, press(StickPolicy.BACK))
    }

    @Test
    fun freshMediaEntryAlwaysStartsInMediaModeNotVolume() {
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        press(StickPolicy.BACK)
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
    }

    @Test
    fun aMediaCodeWithoutThePressInStillSyncsToTheMediaScreen() {
        // e.g. the press-in was swallowed while the phone was ringing: the first media code must
        // not leave the policy thinking it is on the map screen.
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertEquals(StickAction.VolumeUp, press(StickPolicy.NEXT_TRACK))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun aMediaCodeWithoutPressInStartsFromMediaMode() {
        // First code is the media screen's Down: a fresh entry starts in media mode, so Down
        // enters volume mode rather than doing nothing.
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun aMapCodeWhileInVolumeSyncsBackAndResetsTheMode() {
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertEquals(StickAction.ZoomIn, press(StickPolicy.MAP_LEFT))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        // Re-entering starts in media mode: left is previous track, not volume down.
        press(StickPolicy.CLICK)
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
    }

    @Test
    fun callsWinWhileRingingAndTheDashScreenIsStillObserved() {
        // Map screen: pressed-in answers (as before). Pressed-in on the map screen also makes the
        // dash switch itself to its media screen, so the state follows it there: the next Back
        // is the media Back, not the map screen's "Exit navigation?" YES.
        assertEquals(StickAction.AnswerCall, press(StickPolicy.CLICK, CallPhase.RINGING))
        assertState(StickScreen.MEDIA, StickMode.MEDIA, "after pressed-in answered")
        assertEquals(StickAction.BackToMapScreen, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        // Map screen: down declines and stays on the map screen.
        assertEquals(StickAction.EndCall, press(StickPolicy.MAP_DOWN, CallPhase.RINGING))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        // Media screen, media mode: up answers instead of play/pause, down declines instead of
        // entering volume; both keep the mode.
        press(StickPolicy.CLICK)
        assertEquals(StickAction.AnswerCall, press(StickPolicy.MEDIA_UP, CallPhase.RINGING))
        assertEquals(StickAction.EndCall, press(StickPolicy.MEDIA_DOWN, CallPhase.RINGING))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        // Media screen, volume mode: up answers instead of returning to media; down declines.
        press(StickPolicy.MEDIA_DOWN)
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        assertEquals(StickAction.AnswerCall, press(StickPolicy.MEDIA_UP, CallPhase.RINGING))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        assertEquals(StickAction.EndCall, press(StickPolicy.MEDIA_DOWN, CallPhase.RINGING))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun aMediaCodeArrivingDuringARingingOrActiveCallStillSyncsToTheMediaScreen() {
        // The app missed the press-in (or it was swallowed by the call UI), so a media code is
        // the first sign of the dash's media screen. Answering/ending through it must leave the
        // state on the media screen, in Media mode, so Back is a media Back.
        assertEquals(StickAction.EndCall, press(StickPolicy.MEDIA_DOWN, CallPhase.RINGING))
        assertState(StickScreen.MEDIA, StickMode.MEDIA, "ringing down")
        assertEquals(StickAction.BackToMapScreen, press(StickPolicy.BACK))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        // Active call: a song code works as usual and syncs the screen in the same press.
        assertEquals(StickAction.NextTrack, press(StickPolicy.NEXT_TRACK, CallPhase.ACTIVE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA, "active next")
        assertEquals(StickAction.EnterVolume, press(StickPolicy.MEDIA_DOWN))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun aMapCodeDuringACallSyncsBackToTheMapScreenAndResetsTheMode() {
        // Ringing on the media screen in Volume mode: stick down (0x15 is the map-screen down,
        // but 0x07 is the media down) — a map direction code means the dash is back on its map
        // screen, so the mode resets before the call handling.
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertEquals(StickAction.EndCall, press(StickPolicy.MAP_DOWN, CallPhase.RINGING))
        assertState(StickScreen.MAP, StickMode.MEDIA, "map down while ringing")
        // A fresh entry starts in Media mode: left is previous track, not volume down.
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK))
        assertEquals(StickAction.PreviousTrack, press(StickPolicy.PREV_TRACK))
    }

    @Test
    fun callsWinDuringAnActiveCallWithoutChangingTheMode() {
        // Map screen: down ends, press-in is still the dash's media switch (as before).
        assertEquals(StickAction.EndCall, press(StickPolicy.MAP_DOWN, CallPhase.ACTIVE))
        assertEquals(StickAction.EnterMediaScreen, press(StickPolicy.CLICK, CallPhase.ACTIVE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)

        // Media screen, volume mode: down ends; left/right adjust volume, pressed-in only hints,
        // and up exits to Media mode where Up is play/pause.
        press(StickPolicy.MEDIA_DOWN)
        assertEquals(StickAction.EndCall, press(StickPolicy.MEDIA_DOWN, CallPhase.ACTIVE))
        assertEquals(StickAction.VolumeHint, press(StickPolicy.PLAY_PAUSE, CallPhase.ACTIVE))
        assertEquals(StickAction.VolumeDown, press(StickPolicy.PREV_TRACK, CallPhase.ACTIVE))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
        assertEquals(StickAction.ExitVolume, press(StickPolicy.MEDIA_UP, CallPhase.ACTIVE))
        assertEquals(StickAction.PlayPause, press(StickPolicy.MEDIA_UP, CallPhase.ACTIVE))
        assertState(StickScreen.MEDIA, StickMode.MEDIA)
    }

    @Test
    fun waypointAndUnknownCodesDoNotChangeTheState() {
        assertEquals(StickAction.Waypoint, press(StickPolicy.WAYPOINT))
        assertEquals(StickAction.Unknown(0x0B), press(0x0B))
        assertEquals(StickAction.Unknown(0x22), press(0x22))
        assertState(StickScreen.MAP, StickMode.MEDIA)

        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertEquals(StickAction.Waypoint, press(StickPolicy.WAYPOINT))
        assertEquals(StickAction.Unknown(0x0B), press(0x0B))
        assertState(StickScreen.MEDIA, StickMode.VOLUME)
    }

    @Test
    fun resetReturnsToMapScreenAndMediaModeFromAnyState() {
        press(StickPolicy.CLICK)
        press(StickPolicy.MEDIA_DOWN)
        assertState(StickScreen.MEDIA, StickMode.VOLUME)

        policy.reset()
        assertState(StickScreen.MAP, StickMode.MEDIA)
        assertEquals(StickAction.ExitNavigation, press(StickPolicy.BACK))
        assertEquals(StickAction.ZoomIn, press(StickPolicy.MAP_LEFT))
    }
}
