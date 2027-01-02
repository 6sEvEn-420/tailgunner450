# Verification and on-bike test plan

## First test on the actual Guerrilla

Do this over a few short sessions, not on a ride. Nothing here writes firmware, ECU or vehicle
settings; worst case the dash ignores packets or shows its loading screen, and the ignition cycle
resets it. Close any other dash projection app (REau, TripperDash++ etc.) first — only one app
should talk to the dash at a time.

### Stage 0 — before the bike

1. Install the debug APK, finish the Setup checklist, and in Google Maps set **Color scheme →
   Automatic** (or **Night** if you keep the dash on Dark). Leave the Layers toggles at their
   defaults — with the Maps Layers shortcut enabled under Permissions they are switched on the
   first time you open Maps on the phone (see Real ride step 3); without the shortcut turn them
   on once in Maps' own Layers menu.
2. Shizuku must show *Running* and TailGunner *Allowed* (restart Shizuku after every reboot).
   In TailGunner the **Set up Shizuku** card on the Ride tab should be gone and Setup's
   **Shizuku helper** card should show **Ready**.
3. Do a **Simulator** ride to confirm the build: preview goes live, SPS `42 00 29` shows green,
   panel shows fps ≤ 6 and bitrate, stick chips produce the expected toasts / volume pill,
   Auto/Dark chips switch the fake dash theme.

### Stage 1 — phone only, bike off (already done on this phone, repeat if unsure)

With the phone on Wi-Fi/mobile data, start a **real-mode** ride — TailGunner must stay in front
and must not open Google Maps — then open Google Maps yourself. With the Maps Layers shortcut
enabled, the first ride of a Maps process runs its check while Maps' browse screen is open (the
menu closes itself). Start Google Maps two-wheeler navigation to a nearby point. Maps moves to
the hidden display and the app preview shows the live 3D map. Check:

- Stick down / recentre brings back 3D if you force 2D (tap the hidden display's compass).
- Zoom in/out (only meaningful on the real dash) — the helper log shows `hidden pinch … ok`.
- `adb shell am broadcast -a com.tailgunner450.app.debug.THEME --es theme dark --es token <token> -n com.tailgunner450.app/.DebugActions`
  (debug builds only; read the token with `adb shell run-as com.tailgunner450.app cat files/debug.token`)
  turns phone night mode on (`cmd uimode night` flips); `--es theme auto` follows
  sunrise/sunset; `--es theme day` forces the daylight branch. This changes the phone and Maps'
  app / browsing theme, not Maps' navigation colours (those follow Maps' own Color scheme
  setting); the phone's original night mode comes back when the ride ends.
- End ride hands Maps back to the phone.

### Stage 2 — first contact with the dash (ignition on, engine off, phone mounted where you can see both)

1. Start the ride **before** starting navigation, so the dash shows TailGunner's own home
   screen first. Pick the `RE_…` Wi-Fi network once if Android asks.
2. Watch for **Handshake ✓**, **Projection**, **SPS 42 00 29 ✓** in the app and the dash leaving
   its loading screen within a few seconds. Let it sit for **3–5 minutes** and confirm the dash
   stays on our screen and keeps acknowledging frames (app: Keyframes and frame acks rising; the
   logcat lines `TailGunnerLink` show no repeated reconnects).
3. Check the dash's own clock/status icons behave, and that the dash is responsive to its normal
   buttons. If the dash reboots, freezes or drops Wi-Fi: **turn the ignition off for about 20 s**
   and back on. Do not flash or "fix" anything on the dash. Note what you saw and stop for today.

### Stage 3 — navigation on the dash (still stationary, engine off)

1. Open Google Maps on the phone and start two-wheeler navigation. The map should appear on the
   dash glass within a few seconds; the preview on the phone mirrors it, and Traffic / Raised
   buildings show when they are on (shortcut or turned on manually).
2. Check the crop on the round glass: the rider arrow should sit slightly above centre, road
   ahead visible, turn pill legible, ETA chip inside the visor. Compare the phone preview with
   the glass.
3. Leave it running 5–10 minutes; check the phone's battery temperature in the Ride tab (should
   stay near "Cool"/"Mild" in a stationary test; if it climbs, use Eco or Balanced).
4. Try **live view**: stick **down** should return to 3D heading-up if the view ever slips to 2D.

### Stage 4 — stick, zoom, theme, media and calls (stationary, engine off, helmet optional)

1. **Zoom**: stick left zooms in, right zooms out; the map should visibly change zoom after each
   nudge. If the toast says "Zoom didn't work", the ROM refused the injected pinch — the rest
   still works, tell me and I'll switch to a crop-zoom fallback.
2. **Stick in** (one press, no hold): the dash switches to its own media screen and the song
   must keep playing — opening the media screen never pauses it (a centre code `05` from the same
   press is inert). Left/right = previous/next, **Up** = play/pause (the only play/pause control;
   pressed in only shows "Play/pause: press stick Up" in our preview and never pauses). **Down**
   enters Volume mode: left = volume down, right = volume up; **Up** returns to Media mode (where
   it is play/pause again). Pressed in never plays or pauses in either mode. In Volume mode our
   preview shows the **volume pill** (speaker + VOLUME + media-level bar): Down opens it with the
   expanded hint (`◀ − ▶ + ▲ Media`) for about 2.4 s, Left/Right show `n/max` for about 1 s while
   the bar changes, pressed in or Down again gives one pulse, and Up fades it out with the
   "Media: Up=Play/Pause, Down=Volume" toast. Check the lower centre of the preview on home
   (the SIMULATOR tag hides), navigation (above the ETA chip) and Now Playing (on the sleeve
   edge). Watch the phone preview or `adb logcat` for the pill/`stick:` lines (`stick: play/pause`,
   `stick: volume mode`, `stick: media mode`, `media volume n/16 (volume mode left/right)`) — the
   dash's own media screen is drawn by the firmware and does not show the pill or toasts. Back
   returns the dash to its map screen and fades the pill out; the next entry starts in Media mode
   again.
3. **Back on the map screen**: the dash should ask "Exit navigation?" first; confirming with the
   stick matches `0x12`, the app returns Maps to the phone and the dash stops showing the map.
   Projecting again (Start navigation) should put the map back on the dash.
4. **Calls**: ring the phone from another phone (or use the app's test call). Answer with stick up
   (on the media screen) or pressed in (on the map screen), end with stick down. On the real dash
   the answer/end key injection is used.
5. **Dash theme**: change the dash's own theme between Auto and Dark in the dash's settings (or
   set it before starting). The app logcat line `dash theme: …` confirms what the dash reported;
   phone night mode (and Maps' app / browsing theme) should follow after a moment, and `cmd uimode
   night` should return to your own setting when you end the ride. Maps' navigation colours follow
   Maps' own **Color scheme** setting, so check the map with Maps set to match (Automatic with
   Dash Auto, Night with Dash Dark).

6. **Album art on the dash**: with the **Album art on the dash** toggle on (Media → On the dash,
   default on), play a track with cover art and no navigation. The dash home should become the
   full-bleed sleeve: square cover over a blurred cover wash, frosted *Title · Artist* capsule, accent
   progress line and a pause badge while paused. Turn the toggle off and confirm the chosen theme
   home returns. Start a Maps navigation while the song plays and confirm the map and turn prompts
   take priority; when navigation ends, the sleeve should return if the track is still playing.
   A track with no artwork should show the theme accent wash and equaliser tile, not a blank frame.

### Stage 5 — short ride (5–10 minutes, daytime, familiar road, phone mounted with Ride Lock off first)

1. Keep Ride Lock **off** for the first moving test so you can see the phone.
2. Ride normally; glance at the dash as you would at any instrument. Confirm the map tracks
   smoothly, turns stay legible, and the dash does not reset over 3–5 minutes of moving with
   keyframes flowing.
3. Afterwards check the phone temperature and battery in the app and the logcat for reconnects.
4. Only then turn on **Ride Lock**: once the dash is live, the phone panel should turn off after the
   chosen delay while the map keeps updating on the dash. Press the power button to wake the phone
   temporarily (the timer re-arms) and let it go dark again. Confirm a call wakes the panel, that it
   goes dark again when the call ends, and that **End ride** wakes it if Ride Lock had forced it off.
   Also try letting the phone sleep by timeout with Ride Lock off. If the stream stalls when the
   panel sleeps, note the phone, delay and logcat lines; the phone checks for Ride Lock passed on
   the Nothing Phone, but this moving ride is the real proof.
5. Continue with a longer ride if the shorter one is clean.

### Recovery / abort

- **End ride** in the app (or the notification action) stops streaming, sends the standard
  projection-stop packets, returns Maps to the phone, releases the hidden display and restores
  the phone's night mode and Maps' PiP permission.
- If the app is unresponsive: press **End ride** in the notification, or `adb shell am force-stop
  com.tailgunner450.app` (the Shizuku helper restores the panel, Maps and night mode when its
  client dies).
- If the dash seems stuck or unresponsive: **ignition off for about 20 seconds** (it reboots its
  dash), then back on. Nothing in this app writes to the dash, so an ignition cycle is always safe.
- If phone night mode is left changed after a force-stop mid-ride: Quick Settings dark theme
  toggle, or `adb shell cmd uimode night auto` (or `yes`/`no` to match your own setting).

## Debug build helpers

These exist only in debuggable builds. Release APKs have no debug receiver and no token file.

- **Token:** `adb shell run-as com.tailgunner450.app cat files/debug.token` (a random per-install
  token; never post it publicly).
- **Theme report:** `adb shell am broadcast -a com.tailgunner450.app.debug.THEME --es theme dark|auto|day --es token <token> -n com.tailgunner450.app/.DebugActions`
  drives the same theme path as the dash's report. The receiver also handles the ring, media,
  frame-dump and stick-code test actions used during development.
- **Manoeuvre gallery:** `adb shell am start -n com.tailgunner450.app/.DebugManeuverGallery` renders all
  40 TailGunner Line glyphs, roundabout exits 1–19 and the theme accents. See [ICONS.md](ICONS.md).

## Verification

The latest automated pass was run for **TailGunner 1.1.0 + theme update + no-launch Maps hand-off
+ haptics toggle** on 2 Jan 2027:

- **Build and tests:** `testDebugUnitTest`, `lintDebug`, `assembleDebug` and `assembleRelease`
  passed on Windows with JDK 21 and Android SDK 36: **372 tests in 56 suites, 0 failures, 0 errors,
  0 skipped; lint `No issues found.`** Debug APK: `92,245,307 B` (`87.97 MB`); release APK
  (unminified, debug-signed sideload): `82,211,442 B` (`78.40 MB`), including the 11 uncompressed
  `1052 × 600` MP4 theme loops under `res/raw/`; the 3 theme decode/UI device tests passed on the
  phone on 2 Jan 2027. Tests also write Robolectric native-graphics sheets for every palette, the
  three dash home modes, phone chrome, Media, Setup, landscape two-pane, 320 dp / 200% font
  accessibility, the Stick controls deck and the custom wallpaper library
  (`wallpaper-library.png`, `wallpaper-live-preview.png`) into `app/build/theme-sheet/`; the
  volume-pill review sheets are written to `app/build/volume-pill-sheet/`.
- **No-launch Maps hand-off and haptics coverage:** `MapsHandoffTest` covers the rider-opened
  automatic-projection gate (auto-project needs Maps opened this ride; explicit Move maps works
  without it; manual return locks it until guidance restarts), fresh-navigation arming after the
  3 s settle window and the Layers-check preconditions (Maps already in the phone foreground, not
  navigating, not on the dash, once per visit). `HapticsSettingsTest` covers the on-by-default
  haptic toggle round-trip; `WideLayoutTest` checks the Accessibility card and Haptic feedback row
  render in the two-pane Setup layout. Every in-app vibration goes through `View.gdHaptic` in
  `Haptics.kt`.
- **Volume-mode pill coverage:** `VolumePillTest` (9 pure timing/layout tests: entry hint with
  eased contraction, adjust readout and expiry, 0.85 hint pulse, exit fade that keeps the open
  hint's width, clock-jump robustness, content-driven widths) and `VolumePillRenderTest` (8
  native-graphics tests: pill bands on home, navigation and Now Playing in Blue Hour and Heritage,
  SIMULATOR tag hidden and status label shortened, ETA chip / Updating-map chip / caption capsule
  untouched, LINK_DOWN slate, level bar / readout / pulse / fade pixels).
- **New wallpaper coverage:** `WallpaperPlaybackTest` (playlist schedule, wraps, live-preview
  gating), `WallpaperStoreTest` (legacy `dash_wallpaper.jpg` migration, photo import, removal,
  clear, and canonical-ID validation that rejects stray/non-library entries such as the
  verification fixtures that once put a repo diagram on the dash), `WallpaperLibraryUiTest`
  (library strip, photo-hold chips, remove/add callbacks, live preview render), plus on-device
  `WallpaperVideoDeviceTest` (file-backed custom MP4 decode + loop, `importVideo` metadata/poster)
  and `WallpaperResampleDeviceTest` (640×360 colour-quadrant cover crop and rotation metadata).
  `NavigationDemoRenderTest` renders the simulated Google-Maps-style guidance frame through the
  production `DashRenderer` (turn card + ETA pill + rider chevron) for the repository navigation
  demo and banner cluster.
- **On the phone:** earlier v1.0.0 checks on a Nothing Phone (A069P, Android 17 / Nothing OS) without
  the motorcycle covered Shizuku helper and real/simulator rides, Google Maps projection, stick zoom /
  media / volume / back, quick launch, the any-app picker and the Liquid Glass Stick controls deck.
  On 31 Dec 2026 the final 1.1.0 debug build was installed; all four instrumented classes passed on
  device in 38.5 s (**7 tests**): `ThemeVideoDeviceTest`, `ThemeVideoUiDeviceTest` (MediaPlayer /
  TextureView backdrop + clipping), `WallpaperVideoDeviceTest` and `WallpaperResampleDeviceTest`.
  The stray manual test wallpaper library (`wp_a`, `wp_b`, `wp_c`) that briefly appeared on the dash
  was removed from app storage and the app relaunched clean: `files/wallpapers/` is empty and the
  Ride preview shows the selected **Blue Hour** theme film. **Still to check on the phone:** import
  a real 1080p phone video and watch a live custom wallpaper on the preview and in a simulator ride;
  check the Chrome Monolith launcher icon/splash and finish a full Stage 0 simulator walkthrough.
- **Volume-mode pill on the phone (31 Dec 2026):** the same debug build ran a simulator ride on the
  Nothing Phone (A069P, Android 17); stick codes were injected through the token-gated debug
  receiver (`18` → Media, `07` → Volume, `09` / `0A` steps, `05` pressed-in hint, `06` → Media,
  `12` → map). Logcat showed `stick: media screen, media mode`, `stick: volume mode`,
  `media volume 7/16 (volume mode right)`, `media volume 8/16 (volume mode right)`,
  `media volume 7/16 (volume mode left)`, `stick: media mode` and `stick: map screen`. The phone's
  media volume moved 6 → 7 → 8 → 7 (`cmd media_session volume --stream 3 --get`), and no
  "Media volume n/16" toast appeared. Screenshots of the live preview showed the expanded hint
  capsule after `07`, the resting capsule with the level bar, the `7/16` readout after `0A`, no
  toast after pressed-in `05`, and after `06` the pill gone with the
  "Media: Up=Play/Pause, Down=Volume" toast; no crashes or `FATAL EXCEPTION` lines. Review shots
  are kept with the design mock outside the repo. The dash's native media screen is firmware-drawn,
  so the pill there (like the old hint toasts) still needs the motorcycle / real dash check.
- **Quick launch on the phone (31 Dec 2026):** on the same Nothing Phone with Spotify also present
  in the Dual Apps user, a plain `startActivity` and a launcher-style explicit intent both opened
  Android's Personal/Work chooser instead of Spotify (old and new builds). The fixed debug build
  installed 20:47 opened `com.spotify.music/.MainActivity` directly in three checks: the **Open
  Spotify** row on the Media tab with no ride running (one-shot Shizuku helper), the same row
  during a simulator ride (`RideService` helper, logcat `stick quick launch: com.spotify.music
  component=com.spotify.music/com.spotify.music.MainActivity ... viaHelper=true opened=true`), and
  the simulator's stick **Down (15)** (`0x15` → same logcat line). No chooser, no crash. The real
  bike stick code still needs the motorcycle.
- **Still unverified:** the bike-only checks are listed under
  [Still needs the motorcycle](#still-needs-the-motorcycle). Imported 1080p video decode cost and
  thermal behaviour at ≤ 6 fps also need a real ride.

This page is the public record of what has been verified on the phone, what the simulator and
Robolectric suites cover, and what still needs the motorcycle. Keep it current when a check is
repeated.

## Still needs the motorcycle

1. Joining the real `RE_*` dash Wi-Fi access point and completing the K1G handshake with the dash
   firmware.
2. The dash accepting the H.264 stream and SPS (`42 00 29`), real decode acks, latency and picture
   quality on the Tripper Dash — including whether 320/380 kbps looks sharp on the round glass
   and stays within the dash's decode comfort zone (REau's proven reference is 400 kbps).
3. Crop alignment around the rider arrow on the round glass; turn pill and ETA chip inside the
   visor; the dash's own turn bubble suppression (`0xFF` glyph); how the TailGunner Line icons read
   on the round glass in daylight (all 40 glyphs checked in the on-phone debug gallery and at true
   52 px in the prototype sheet; what the round glass does to them at arm's length in daylight is
   untested).
4. Real stick-button codes from the physical joystick (the mapping has been exercised with the
   fake dash and with injected debug codes in a real-mode ride, not yet with the stick itself) and
   the dash's own music widget / call card rendering; the real `03 05` theme report (Auto / Dark),
   how the dash's Auto theme actually decides day vs night on the road (ambient light vs clock),
   and that the dash accepts the `06 0C 30` zoom-label reply.
5. Real incoming-call answer/end through the helper's HEADSETHOOK / ENDCALL keys.
6. Real third-party media apps on the dash (the debug MediaSession and Spotify's metadata/cover
   have been observed on the phone only; the dash's own music widget, its firmware media screen
   and how our album-art tile and the full-bleed album art home mode read on the real round glass at 320 kbps still need the bike).
7. Phone temperature, battery drain and link stability over a full ride; tune stream mode and the
   adaptive thermal ladder if needed. The hidden display's lock-proof behaviour is verified on the
   phone, but needs a real ride with the phone actually locking in a pocket/mount while streaming
   to the dash (including the phone locking itself by timeout rather than a power-key press, and with **Ride Lock** darkening the panel while a real route streams).
8. Pinch zoom seen on the real dash glass (the injected pinch already zooms Google Maps on the
   hidden display on this phone), and the dash's own settings/exit boxes during real use.
9. How Blue Hour and the other 15 studio palettes — their motifs, sky patterns, ring styles,
   display faces and horizon treatments — read on the real round glass in daylight and at night.
   All 16 are rendered off-device at 526×300 (`ThemeRenderTest`) and in the phone preview; the
   real round glass is untested.
10. The real-ride start routine on the bike: **Start ride** leaves Google Maps closed and the
    phone where it is; nothing moves until Google Maps is opened on the phone and guidance is
    active. With the Maps Layers shortcut enabled, the first ride in a fresh Google Maps process
    runs the Layers check on the open Maps browse screen before navigation starts (about 2 s;
    bench-phone only so far, nothing in it touches the dash or motorcycle). Check it on a mounted
    phone with the screen unlocked, then start navigation; later rides in the same Maps process
    skip it. A leftover navigation notification at Start ride must not move Maps or open it.
11. The dash's own temperature readout following the heartbeat's `06 10` byte from real local
    weather (fetched at ride start and refreshed every 15 min / 25 km), and that the phone's
    background weather refresh behaves on the move (switching networks, screen off). Offline or
    before the first fetch the old 28 °C fallback is shown, and the Ride tab says so.
