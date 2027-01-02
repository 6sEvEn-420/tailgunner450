# Riding

## Simulator (no bike needed)

1. On the **Ride** tab switch **Simulator** on and press **Start ride**.
2. The built-in fake dash completes the handshake and the dash preview goes live; tiles show
   frames, keyframes, RTP packets, SPS check, route cards, decode acks.
3. Use the simulator buttons on the Ride tab to inject stick presses the way the dash sends them:
   - **Zoom in / Zoom out / Down (15) / Stick in** — the dash's map-screen codes (`14`, `13`, `15`,
     `18`). **Stick in** enters the dash's media screen and starts in Media mode (no hold).
     Without the helper (no hidden display) zoom just says "Maps is not on the dash".
   - **Centre (05) / Next / Prev / Back** — the media-screen codes (`05`, `09`, `0A`) and Back
     (`12`). In Media mode Next/Prev skip, Back returns to the map screen, and Centre is inert
     (toast "Play/pause: press stick Up" — it never pauses the song).
   - **Up=Play (06) / Down (07) / Waypoint** — media-screen Up/Down and `20`. Up is play/pause in
     Media mode and returns from Volume mode to Media mode; Down enters Volume mode, where
     Next/Prev become volume + / − and both Down and Centre only pulse the volume pill (no text).
     Up in Media mode is a media-screen code, so the dash stays on its media screen and only its
     own Back leaves it.
   - **Auto (55) / Dark (AA)** — makes the fake dash report that theme in `03 05` (it also sends
     Auto after each handshake). In a real-mode ride the phone's night mode follows it; the
     simulator logs the report but does not touch the phone's night mode.

   **Test call** / **End test call** exercise the call pill and up-to-answer / down-to-decline. Ride
   Lock needs the Shizuku helper, so it only engages on a real-mode ride with the dash connected.

## Real ride

1. Turn the ignition on (dash Wi-Fi `RE_…` powers up), start Shizuku, open TailGunner, tap
   **Start ride**. The first time Android shows its Wi-Fi picker for the dash AP — pick it. The
   dash's SSID/BSSID are remembered for instant reconnects; **Forget dash Wi-Fi** in Setup clears it.
2. The dash shows the home screen (clock, now playing, phone battery, link state) once streaming.
3. **Start ride leaves Google Maps alone.** TailGunner never opens, launches or brings up Maps on
   the phone. When you are ready, open Google Maps yourself and start **two-wheeler** navigation.
   Automatic projection is armed only once Maps has actually been in front on the phone during
   this ride, so a leftover navigation notification from an earlier trip does nothing when you
   tap **Start ride** — the app stays on TailGunner and the dash stays on its home screen.
   Starting guidance on the phone during the ride (after the first few seconds) arms it too, even
   if you lock the screen straight away.
4. Once the navigation notification is active, the app moves Maps to the hidden display, resumes
   it there (never in front of you on the phone), and projects the crop around the rider arrow.
   When navigation ends, Maps is handed back to the phone. The hand-off is verified at every
   step: a take-over only counts once the system task list shows Maps on the hidden display, a
   brief missing-notification blip of up to 2.5 s is ignored before handing Maps back, and a
   failed move falls back to the theme home and pauses automatic retries after one short retry
   (until navigation restarts or **Move maps to the dash** is tapped) instead of relaunching
   Maps in a loop.
   - **Layers (optional shortcut):** with the **Maps Layers shortcut** enabled in Setup →
     Permissions, the first time you open Maps in a Maps process (while not navigating) the app
     quickly switches on **Traffic** and **Raised buildings**, confirms both, closes the menu and
     skips the check for the rest of that Maps process. It never opens Maps for this. Without the
     shortcut Google Maps is left untouched — turn those layers on once in Maps' own Layers menu
     (Layers → Traffic, and More → Map details → 3D). Maps has no Layers menu while navigating.
   - **Live view** is on by default: Maps is projected in its tilted 3D heading-up guidance. If it
     slips into 2D north-up / route overview, the app notices the dark **N** on Maps' compass
     button and taps the compass on the hidden display to return to 3D heading-up. Turn **Live
     view** off in Setup to leave Maps' view exactly as it is on the phone.
   - With **Project Maps automatically** switched off in Setup, nothing moves until you tap
     **Move maps to the dash** on the Ride tab (while Maps is navigating). Even with it on, that
     button works at once without opening Maps on the phone first. **Return maps to phone** (or
     the dash's own *Exit navigation?* box, confirmed with the stick) hands it back for the rest
     of that navigation session; projecting Maps again re-enters navigation on the dash.
   - On the dash's map screen, stick **left/right** zooms the projected map in/out and stick
     **down** quick-launches your chosen music app (on by default; turn it off under **Media → On the dash → Quick-launch from the stick** to restore the old re-centre attempt). With **Follow the
     dash's light/dark theme** on, the phone's night mode follows the dash (Dark = night mode on;
     Auto = by sunrise/sunset here; your own setting is restored when the ride ends). That drives
     Maps' app / browsing theme; Maps' *navigation* colours stay on Maps' own **Color scheme**
     setting, so pick Automatic with Dash Auto or Night with Dash Dark.
5. **Keep riding with the screen off.** You can keep using other apps on the phone, and the phone
   screen may sleep normally while navigation keeps streaming to the dash. With **Ride Lock** on
   (Setup), the phone panel turns off automatically after the chosen delay (5-120 s) once the dash
   is live. Press the power button to wake the phone temporarily (the timer re-arms), or turn Ride
   Lock off in the app. A call wakes the panel; Ride Lock stays armed and the panel goes dark again
   when the call ends. Ending the ride wakes the panel if Ride Lock had forced it off. TailGunner
   has to stay running as a foreground service, with Shizuku's hidden display alive, and the phone
   has to stay on and connected to the dash Wi-Fi - a powered-off phone or a force-stopped app
   cannot stream.
6. **End ride** in the app or the ride notification action returns Maps to the phone, releases the
   hidden display, restores Maps' Picture-in-Picture setting and puts the phone's night mode back.
   If the ride is ended during a Layers check (shortcut enabled), the check stops and closes the
   Layers menu (its Close button, or Back if it has not been read yet); the next ride re-checks.

## Accessibility and haptics

**Setup → Accessibility → Haptic feedback** switches every in-app vibration on or off (on by
default). It covers taps on buttons, chips, tabs and sliders, the hold-to-confirm ring on End ride
and the quiet confirmation when a permission is granted. Leaving it off keeps the phone still; the
ride itself, alerts on the dash and all other controls work exactly the same. Android's own
touch feedback for the keyboard and system switches is governed by the phone's system settings.

## Custom wallpapers

The wallpaper library lives in the **Dash** tab, in the **Wallpaper** card below Home detail.

- **Add photos** opens the system photo picker; choose one or several. **Add video** picks one short
  MP4. The library holds up to eight entries in total.
- Each photo is downscaled to at most about `1.5×` dash size (`1578×900`) and saved in app-private
  storage. Videos are copied to private storage at up to `1080p`, `30 s` and `80 MB`, together with a
  poster still used when motion is off or a decoder fails. Nothing is uploaded.
- The thumbnail strip shows playlist order from left to right. Tap the **×** on a tile to remove
  that entry, or **Remove all wallpapers** to clear the library. The old single-photo wallpaper from
  earlier versions migrates into the library automatically.
- In **Full** mode your library replaces the theme film. With **Animated wallpaper on the dash** on
  (Home detail), it runs as a live playlist: photos hold for the **Photo hold** interval (`10`, `20`,
  `40` or `60` s) and videos play their full length, then the playlist loops. With motion off, only
  the first entry is shown as a still. Video wallpapers decode continuously, so switch **Animated
  wallpaper on the dash** off to save battery and heat on long rides.
- Drag **Horizontal focus**, **Vertical focus** and **Zoom** (`1.0–2.2×`) to frame photos for the
  round glass. Videos are centre-cropped to fill the glass. City and Minimal ignore custom
  wallpapers.
- Album art mode, navigation, calls and toasts still take precedence over the home screen.

## Album art on the dash

When music or a podcast is playing and you are not navigating, the dash home can become a
full-screen record sleeve instead of the theme home.

- Turn it on or off under **Media -> On the dash -> Album art on the dash**. It is **on by default**.
- While a media session has a title, the dash home shows the cover art as a square sleeve over a
  dark blurred wash of the same art, with a frosted capsule reading *Title · Artist*, a thin accent
  progress line, and a pause badge while playback is paused. If the track has no artwork yet, the
  theme accent and an equaliser tile stand in with the same caption and progress line.
- Your chosen theme home (Full, City or Minimal) returns as soon as playback stops or the toggle is
  switched off.
- Navigation, incoming calls and toasts always take priority over album art. The takeover is the
  home screen for music-only rides; it never covers a turn prompt or a call.
- Cover art comes from the playing app's media session and is kept in memory only. Only the
  current track's art is decoded; larger stages are dropped when the toggle is off or the ride ends.

## Stick buttons

The stick's codes depend on which screen the **dash itself** is showing, and the dash firmware,
not this app, owns that switch. On its map screen (our projected map or dash home frame) the dash
sends `13` right, `14` left, `15` down and `18` pressed in. **Up never reaches the app there**:
the dash shows its own "Exit navigation?" box and sends `12` only when the rider confirms YES.
Pressing the stick in is a single tap — no hold is needed or used anywhere — and makes the dash
switch itself to its native media screen. Only on that screen does the dash send `05` (pressed
in), `06` (up), `07` (down), `09` (right) and `0A` (left); `12` there is the dash's own back to
the map/home screen. The app follows the codes (`StickPolicy`, unit-tested in
`StickPolicyTest`); it cannot force the dash's screen either way. The **Media** tab's **Stick
controls** card in the phone app is a four-mode liquid-glass guide (**Map · Media · Volume ·
Calls**) that mirrors this mapping: the glass mode rail switches the visible gestures, each row
has a gesture glyph badge, Map → Down shows the live quick-launch app icon and name (or
`Re-centre · 3D live view` / `app not installed`), and hint-only behaviour sits in one muted
footnote per mode instead of extra rows. Large font scales wrap the rail to 2×2 and the mode
switch crossfades, respecting reduced motion.

| Stick | Dash map screen (projected map/home) | Dash media screen — Media mode (start) | Dash media screen — Volume mode | During a call |
|---|---|---|---|---|
| Left | Zoom the projected map in (`14`) | Previous track (`0A`) | Volume down (`0A`) | — |
| Right | Zoom the projected map out (`13`) | Next track (`09`) | Volume up (`09`) | — |
| Down | Quick-launch chosen music app (`15`), or re-centre when disabled | Enter Volume mode (`07`); pill expands with the hint, then rests | Stays in Volume mode; pill pulses once (`07`) | Decline / end call (`07` or `15`) |
| Up | Nothing reaches the app — the dash shows its own "Exit navigation?" box | Play / pause — the only play/pause control (`06`); the dash stays on its media screen | Back to Media mode (`06`); pill fades out | Answer while ringing (`06`) |
| Pressed in | One tap opens the dash's own media screen; starts in Media mode (`18`) | Hint only "Play/pause: press stick Up" — never plays or pauses (`05`) | Pill pulses once (no text) — never plays or pauses (`05`) | Answer while ringing on the map screen (`18`) |
| Back | YES to the dash's "Exit navigation?" box → Maps returns to the phone (`12`) | Dash returns to its map/home screen; mode resets (`12`) | Same (`12`) | — |
| 0B / 22 | Ignored (connection noise / unconfirmed) | — | — | — |

- **Opening the media screen never pauses the song**: a single press-in on the map screen only
  opens the dash's native media screen (`18`), and the same physical press can also arrive as the
  media screen's centre code `05` (before or after `18`). `05` is inert in both media modes, so it
  can never pause or resume; `EnterMediaScreen` only refreshes now-playing metadata and sends no
  transport command.
- **Media ⇄ Volume**: every fresh entry into the dash's media screen starts in **Media mode**
  (left/right = previous/next, **up = play/pause**, down → Volume). **Volume mode** uses
  left/right for volume −/+ and up to return to Media; pressed in and down only pulse the volume
  pill, so there is no play/pause in Volume mode. Up is therefore the only play/pause control, and
  it only exists in Media mode. In **Media mode**, up does not switch the dash's screen and cannot
  send the rider back to navigation/home: the dash firmware draws and owns its native media
  screen, `06` only reaches the app, and no standard packet makes the dash leave that screen
  while staying connected. Only the dash's own **Back (`12`)** returns it to the map/home
  screen, and Up leaves the state on the media screen — Back stays a media Back, never "Exit
  navigation?".
- **Volume pill**: while Volume mode is active, our own frame shows a small glass capsule at the
  bottom centre — speaker glyph, `VOLUME` and the phone's media-volume bar. Entering Volume mode
  opens it with a short hint (`◀ −  ▶ +  ▲ Media`) that settles to the resting capsule after
  about 2.4 s. Left/Right swap `VOLUME` for `n/max` for about a second while the bar updates; Down
  or pressed-in again gives one quick pulse (no text); Up or Back fades it out. It sits in the
  lowest clear band of each screen: between the media card and status row on home (the SIMULATOR
  tag hides while it shows), above the ETA chip during navigation, and on the album sleeve's bottom
  edge in Now Playing. Toasts (`Media: Up=Play/Pause, Down=Volume`, `Play/pause: press stick Up`)
  and volume failure messages are unchanged.
- **Where the pill and toasts show**: they are drawn in our own 526×300 frame, so they appear in
  the phone preview and simulator (and wherever our frame is on the glass; logcat has
  `stick: play/pause` / `stick: pressed in ignored (play/pause is Up)` / `stick: media mode` /
  `stick: volume mode`). The dash's native media screen is drawn by the firmware, so the pill and
  toasts are not visible there. The app cannot switch the dash out of that screen: the dash's own
  Back does that, and the app resets to Media mode for the next entry.
- **Why not Up from the map screen**: the dash reserves Up in map mode for its own
  "Exit navigation?" dialog (confirmed by REau's reverse-engineering and the rider reports), so
  the entry is the single press-in instead. `18` belongs to the map screen's press-in only; a
  stray `18` on the media screen is not treated as a screen switch (the state stays on the media
  screen, so the next Back can never be misread as "Exit navigation?").
- **Calls are unchanged and come first**: while ringing, Up (`06`) or pressed-in (`18` on the
  map screen) answers — on the media screen this wins over Up's play/pause; Down (`07` or `15`)
  declines or ends an active call, on any screen. The dash screen is still observed before the
  call action, because the firmware has already switched or is on that screen: answering with
  pressed-in from the map screen also switches the dash to its media screen, so the app follows it
  there (Media mode) and a later Back is a media Back, not "Exit navigation?". Any media or map
  code seen during a call syncs the dash screen the same way; the call action itself leaves the
  Media/Volume mode as it was.

What each press sends back: the button acknowledgement for every code, plus the dash's zoom
label state (`06 0C 30`) after `13/14/15` and at route start. The phone-side media actions work
whenever the media app publishes a MediaSession (nothing to skip or pause if it is not playing);
volume works regardless. The dash's own music widget and incoming-call card are fed too (caller
name via `05 22`, now playing via `05 17 / 05 19 / 05 0D`).
