# Development log

Chronological build, review and on-device verification log moved out of the README to keep the
front page focused. Performance measurements and latest verification records live in
[../PERF.md](../PERF.md).

## What has been verified on the phone

Verified on a Nothing Phone (A069P, Android 17 / Nothing OS) without the motorcycle:

- **Build and unit tests**: after the final Traffic/Raised-buildings edits,
  `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed: 94 JVM tests in 9 suites
  (`K1gTest`, `DashMessagesTest`, `VideoRtpTest`, `NavParserTest`, `TxPacingTest`, `DayNightTest`,
  `CallPolicyTest`, `RtpSenderTest`, `ThemesTest`), 0 failures; Android Lint reports 0 errors
  (34 warnings, all advisory). `ThemesTest` locks the catalogue (unique ids, safe fallback, Blue
  Hour values, original material defaults for the six earlier palettes) and enforces WCAG contrast
  floors for every palette.
- **Traffic and Raised buildings on by default, checked on the phone** (debug APK, 24 Dec):
  - *Fresh Maps process*: with Maps force-stopped and the Layers journal removed, starting a
    real-mode ride with the helper opened Maps on the phone, waited for it to reach the front,
    tapped **Layers** (1158, 588), **Raised buildings** (1093, 2168 — the only unchecked toggle)
    and **Close menu** (1176, 1369), then logged
    `maps layers: Traffic already on, Raised buildings switched on (Maps session 4941:3653)`.
    A `uiautomator` dump of the open menu showed both `Traffic` and `Raised buildings` with
    `checked="true"`; `/data/local/tmp/tailgunner450.layers` held the same `pid:startSeq` token.
    An earlier build of this pass (before the final retry/abort edits) also switched both on from
    a cold process where both were off: `Traffic switched on, Raised buildings switched on
    (Maps session 26142:3593)`.
  - *Retry*: one cold Maps start logged `command timed out: uiautomator`; the helper's single
    retry dumped the screen successfully, switched Raised buildings on, closed the menu and wrote
    the journal, and the follow-up dump showed both checked.
  - *On the projected map*: starting two-wheeler navigation then moved the Maps task to the hidden
    display (`Google Maps task 8811/8813 moved to hidden display 27/28`); hidden-frame dumps
    showed Maps' live navigation screen with live traffic colours on the route, raised 3D
    buildings and the rider arrow at 50 % / 85 % of the 526×300 crop. A debug stick-left zoom-in
    logged `hidden pinch zoom-in on display 28: ok`, changed 50.9 % of hidden-frame pixels
    (earlier display 26: 48.9 %) and still showed raised 3D buildings; stick-down recentre stayed
    in 3D heading-up. Clean Stop logged `IDLE: Stopped`, returned Maps to the phone, removed the
    hidden display and left the journal in place.
  - *Already navigating, and same process again*: starting a ride while Maps was already
    navigating logged `maps layers: navigation is already running; leaving Google Maps unchanged`
    and then projected normally; starting a later ride on the same Maps process after exiting
    navigation logged `maps layers: already on for this Google Maps session (24184:3576)`, left
    the app in front and did not automate the screen.
  - *Abort mid-check*: sending Stop 1.0 s after the helper tapped **Layers** (menu opening, before
    its Close button had been read) logged `maps layers: ride ended while checking; stopped early`
    and `maps layers: cancelled`. The helper sent one Back; the phone screenshot and focus dump
    confirmed Maps' browse screen was in front with the Layers sheet closed, no hidden display or
    ride remained, no journal was written, and `mWakefulness=Awake` was unchanged. An earlier
    build left the Layers sheet open in this case; the Back fallback is the fix.
  - *Limits*: this is phone-side UI automation of Google Maps' own Layers menu, exercised only on
    the phone with the Maps version installed there (exact labels `Layers`, `Traffic`, `Raised
    buildings`, `Close menu`; tap coordinates are read from the live UI dump). It briefly drives
    the phone's display once per Maps process, so the first real ride with the phone mounted and
    Maps freshly restarted is still to be tried. If Maps is already navigating at Start, the check
    is skipped and Raised buildings can stay off for that navigation; if the Android Wi-Fi picker
    for a new dash is in front while the check runs, it logs `not in front`, leaves Maps unchanged
    and runs on the next ride. No packet, protocol or dash behaviour is involved.
- **Blue Hour theme and runtime hardening pass, re-checked on the phone** (debug APK, 24 Dec):
  - *Theme switching*: selecting Blue Hour updates the whole app accent (pill buttons, toggles,
    sliders, check marks, theme card with the horizon preview) and the Dash preview; the
    seven-palette grid scrolls and selects cleanly; rapid taps across all palettes end on the last
    one tapped (persisted as `bluehour`, no crash or ANR); Carbon Amber keeps its original
    dark/amber look and materials. On the idle home preview without a wallpaper, Blue Hour draws
    the cobalt gradient, gold horizon glow and line, gold 12 o'clock tick, pale-gold date and navy
    glass. With the debug media session and a simulated call active, the media card (navy glass,
    hairline, gold equaliser peak bar), call pill, "Incoming call" toast and "Maps is not on the
    dash" / media-mode toasts all render in the themed navy/ice-blue/gold style.
  - *Simulator ride*: K1G handshake → `STREAMING`; the Simulator card tracked `HANDSHAKE` /
    `PROJECTION` / `SPS 42 00 29`, 51–100 video frames, 9–17 keyframes and 239–476 RTP packets
    across the sampled rides; debug media, simulated call and stick `0x14` / `0x18` presses reached
    the service; End ride logged `IDLE: Stopped`, the foreground service was removed and the app
    process stayed alive with no ANR or crash.
  - *Queued start during teardown*: with a simulator ride streaming, End + Start ~80 ms apart
    logged `start queued until the previous teardown finishes`, the old link logged `IDLE: Stopped`
    and the new ride went `CONNECTING → READY → STREAMING` with no interruption. This test caught a
    gap in the first version of the fix: a Start arriving after `stopRide()` but before the engine
    called `finishRide()` bypassed the queue and overlapped the old ride (old teardown never ran,
    and the shared fake dash dropped the new session after 6 s). The `stopping` flag closes that
    window; a second End tap while a Start is queued cancels it cleanly (no new ride, service
    destroyed, UI back to idle).
  - *Real-mode ride without the bike (Shizuku helper)*: helper created the hidden display
    (1600×760 @ 15 Hz), the link retried the last `RE_*` dash (SENT 0), the preview held 6 fps, and
    `ui_night_mode` stayed at its original value. Starting Google Maps two-wheeler navigation on
    the phone made the service move Maps' task to the hidden display
    (`Google Maps task … moved to hidden display 2`); frames arrived (`reader: hidden frame
    1600x760`) and the new pixel reader logged `frame pixels: reading Image plane (RGBA); no frame
    copies`. The live preview showed the cropped Maps view with the turn card and ETA chip in
    correct colours (no red/blue swap), the live-view watchdog stayed quiet over ~40 s of 3D
    heading-up navigation, and debug stick-down (`0x15`) ran the compass check through the plane
    reader and logged `recentre: Maps is already in 3D heading-up live view`. End ride returned
    Maps to the phone, removed the hidden display and stopped the helper.
  - *Not exercised on the phone with the new reader*: the software-copy fallback branch (the plane
    probe chose RGBA on this device) and the north-up → tap-compass branch (only the 3D heading-up
    outcome was observed; the same compass check and tap-back passed on the pre-theme build with
    the old full-frame copy path). If a device's plane is unreadable the app logs
    `frame pixels: Image plane not readable; using software frame copies` and keeps the old path.
  - *Phone locked while projecting (lock-freeze fix), re-checked on the phone*: the hidden display
    was created as a private, trusted, own-focus display (`flags=0x4408`; `dumpsys display`:
    `FLAG_PRIVATE, FLAG_NEVER_BLANK, FLAG_OWN_CONTENT_ONLY, FLAG_TRUSTED, FLAG_OWN_FOCUS`,
    `state ON`, in the default display group). Maps moved to it (`displayId=14`, 1600×760) and
    navigation ran; pressing power made the phone `mWakefulness=Dozing`. While dozing the hidden
    display stayed `state ON`, WindowManager kept Maps as the focused window on display 14, two
    hidden frames taken 6 s apart differed across 8.3 % of pixels (the map drifted live), and a
    debug stick zoom-in logged `hidden pinch zoom-in on display 14: ok` and visibly enlarged the
    map on the hidden display (7.8 % of pixels changed; compass tap earlier also worked). The
    frozen public-display build gave 0 pixels changed and had dropped Maps' window and focus.
    InputManager's `Display not interactive` list still names the hidden display while the phone
    dozes; injected stick gestures and Maps' rendering were unaffected, and the list was empty
    again after waking. End ride logged `IDLE: Stopped`, returned Maps to the phone, removed the
    hidden display and stopped the service; Shizuku stayed up, Blue Hour / Auto / wallpaper and
    `simulator=false` were unchanged.
  - *1:1 map crop and sharper stream, re-checked on the phone*: the crop is now exactly 526×300 at
    (893, 452) on the hidden frame; the offline crop matched the live preview — rider arrow at
    centre / 85 % down, floor/turn geometry unchanged, Maps' own ETA/Ask sheet (bottom-left of the
    hidden display) outside the crop, turn pill and ETA chip in place. The live preview reported
    6 fps, configured bitrate 320 kbps (Auto/Balanced) and a measured ~234 kbps, up from 197 kbps
    on the old 260 kbps / 520×297 build; the stream path logged no errors and the frame-pixel
    plane reader kept allocating nothing per frame.
  - *Not exercised on the phone after this pass*: actual dash picture quality at 320/380 kbps
    (needs the motorcycle), a lock triggered by the phone's own screen timeout rather than the
    power key, locking for a long period, and locking before Maps has been moved to the hidden
    display.
  - *1.5× supersampling (Option A), re-checked on the phone*: `ProjectionGeometryTest` (4 new unit
    tests) pins the design — logical layout × density equals the old 1600×760 @ 140 dpi display,
    crop `(1340, 678, 789, 450)` puts the arrow at 50.06 % / 84.93 % (within 0.1 px of 50 % / 85 %),
    compass window/rim/dark-N threshold and pinch offsets/bounds all agree with the ×1.5 scale;
    full suite 98 tests in 10 suites pass, lint 0 errors / 34 warnings. On the phone (real-mode
    ride, bike off, Shizuku helper): the helper created the private hidden display as
    `2400x1140@15.0Hz flags=0x4408 dpi=210` (`dumpsys display`: 2400×1140, density 210, `state ON`,
    FLAG_PRIVATE / NEVER_BLANK / OWN_FOCUS / TRUSTED / OWN_CONTENT_ONLY); the fresh one-time Layers
    prep ran against the new build (one `command timed out: uiautomator` retry, then
    `maps layers: Traffic already on, Raised buildings switched on (Maps session 22395:4022)`,
    Maps back in browse mode); after starting two-wheeler navigation the service logged
    `reader: hidden frame 2400x1140` and `frame pixels: reading Image plane (RGBA); no frame copies`.
    `DUMP_FRAME` produced a 2400×1140 PNG; cropping `(1340,678,789,450)` offline and downscaling
    to 526×300 matched the live preview — rider arrow at 50 % / 85 %, turn pill and ETA chip
    inside, Maps' ETA/Ask sheet excluded — and text/road edges looked cleaner than the saved
    pre-change 1:1 crop (`tf_r3_crop.jpg`). Stick-left zoom-in logged
    `hidden pinch zoom-in on display 32: ok` and changed 52.2 % of hidden-frame pixels (visibly
    zoomed; the old build's comparable test was 50.9 %). Tapping the compass at `(2337, 708)` on
    display 32 (`am`/`input -d 32 tap`) forced Maps into 2D north-up; the watchdog detected it
    through the new 49×55 window (`live view: Maps is north-up/2D; asking helper to tap compass`),
    the helper tapped `2337,708 on display 32: ok`, and the view returned to 3D heading-up. Live
    preview held 6 fps and ~234 kbps (configured 320), battery 37 °C. Memory snapshot during the
    ride: app process `TOTAL PSS 140,354 KB` (Graphics 59,074; EGL mtrack 56,278), Maps
    `TOTAL PSS 476,500 KB`, system `MemAvailable 1,978,988 KB` of 7,422,412 KB — a budget check
    only, taken with other apps alive and without a matched measurement of the previous build under
    identical conditions. End ride logged `IDLE: Stopped`, returned Maps to the phone, removed the
    hidden display, and left Blue Hour / AUTO / `simulator=false` / wallpaper MD5
    `05c292b4ccf34211da2a5b1c84508428` / night mode yes unchanged (the per-Maps-process journal was
    kept as designed).
  - *Not exercised on the phone for 1.5× supersampling*: the real dash glass streaming the
    supersampled crop (needs the bike — H.264 at 320 kbps, dash decode and downscale, round-glass
    legibility), the encoder-surface `paintMaps` downscale path (the preview exercised the same
    filtered draw on the phone canvas, but no dash stream existed without the bike), long thermal
    soak (minutes of live navigation with the phone in a pocket), real pinch/compass taps coming
    from the dash stick over the bike link, and a controlled old-vs-new memory/heat comparison.
    The 2D north-up state above was induced via adb `input -d 32 tap` rather than by navigating
    the map into 2D overview; the detection and helper tap-back paths themselves were exercised.
  - *Dash preview round-visor mask (phone UI only), fixed on the phone*: the preview clipped the
    526×300 frame with the stream's field-measured glass circle taken literally (centre x 262,
    radius 264), which is 2 px wider than the frame on the left. The preview box cut that overflow
    into a flat vertical chord down the lower-left side while the right side stayed a smooth arc,
    so the preview looked misaligned/incomplete on its left. `PreviewGlass` now holds the symmetric
    circle that just fits the frame (centre 263, 263, radius 263: tangent to the left, right and
    top edges, at most 2 px from the stream reference, which — like `DashRenderer` and the stream —
    is unchanged); both the clip shape and the rim-highlight arc use it, and `PreviewGlassTest`
    pins the tangency and left/right mirror symmetry. Full suite 100 tests in 11 suites pass, lint
    0 errors / 34 warnings. On the phone (idle Dash preview with wallpaper): left and right arcs
    are mirror images — scanning the raw 1260×2800 screenshot, the dome's insets from the 1044 px
    preview box edge matched within 1 px on every row checked (e.g. 3 px left vs 4 px right at the
    bottom; previously the left was a straight cut at 0 px while the right curved in), with the
    clock, date, media card and status row in place. Nothing in the map crop, stream, encoder or
    dash packets changed.
  - *Album art on the home media card and Media tab (phone UI + in-ride preview), checked on the
    phone*: `AlbumArtTest` (7 new unit tests, 107 tests in 12 suites total) pins the track key that
    rejects a stale cover, the `inSampleSize` and centre-crop math, the 54 px art tile / 128×128
    pre-rounded bitmap size, and that the widened 258 px media card, art tile and placeholder
    equaliser stay inside both the card and the visible round glass. On the phone, with the
    debug media session's generated covers:
    - embedded square bitmap → cover shown in the dash home preview, the Ride tab live preview and
      the Media tab thumbnail (68 dp). (The old dark-glass playing/paused wave badge over the
      artwork's bottom-right corner was removed later on request; the cover is shown clean. See
      the badge-removal note further down.)
    - landscape 640×360 `file://` PNG → opened, bounds-decoded with `inSampleSize`, centre-cropped
      and scaled to the rounded tile (this test caught a real bug: the first build treated
      `decodeStream` returning null under `inJustDecodeBounds` as an open failure, so URI covers
      silently fell back to the placeholder; fixed and re-checked);
    - no-art track → themed equaliser placeholder in the same tile (no layout jump); corrupt
      `file://` image → placeholder with no crash or log spam; long two-line title → ellipsized in
      the card and wrapped/ellipsized in the Media tab; returning to an earlier track → cover comes
      back instantly from the in-memory cache; `MEDIA_STOP` removes the debug art files;
    - real third-party app: Spotify was playing on the phone during the check, and its real cover
      (and a live track change to the next song's cover) appeared in the Media tab, idle preview
      and in-ride preview, then updated again when the track changed mid-ride;
    - in-ride path (real-mode ride, bike off, Shizuku helper): the service's own `MediaCenter` fed
      the cover through `buildFrameState` into the encoder/software-preview state; the panel held
      6 fps, 288–305 kbps measured (320 configured), battery 33 °C, app `TOTAL PSS 110,890 KB`
      (Graphics 31,676; EGL mtrack 28,868) with Maps' hidden display alive; pressing Home mid-ride
      and returning left the cover on the preview (the UI's `MediaCenter.close()` during a ride does
      not clear the service's art). End ride logged `IDLE: Stopped`, removed the hidden display
      (1 display left), restored the helper, left Blue Hour / AUTO / `simulator=false` / focus
      0.5 / zoom 1.0 / night mode yes / battery 33 °C unchanged, and the app cache empty;
    - not exercised on the phone for album art: the **paused** badge animation state (since
      removed) with no other playing session (the user's Spotify was playing, so pausing the
      debug session correctly switched the card to Spotify), cover art on the dash's own
      firmware media screen or during
      Maps navigation (by design there is none), and the real dash glass streaming album art at
      320 kbps (needs the bike — legibility on the round glass and encoder look remain bike-only).
    Full suite 107 tests in 12 suites pass, lint 0 errors / 0 warnings, debug and release APKs
    built (Gradle 8.14.9, AGP 8.11.1, compileSdk 36).
  - *Lint warning cleanup (all 38 → 0), checked by build/tests only*:
    - 15 `UseKtx` sites now use the AndroidX KTX helpers (`toUri`, `createBitmap`, `edit { }`,
      `withScale`, `withTranslation`, `Bitmap[x, y]`), each a direct call to the same framework
      method the old code called; the two synchronous night-mode journal writes use
      `edit(commit = true)` so the on-disk ordering is unchanged.
    - 3 `DefaultLocale` lowercasing calls use `Locale.ROOT`; the `ObsoleteSdkInt` checks were
      removed (minSdk 34), including the dead pre-API-28 wallpaper decode branch; the
      `mipmap-anydpi-v26` folder is now `mipmap-anydpi` (same adaptive icons);
      `StatusPill`/`ToggleRow` take `modifier` as their first optional parameter with all call
      sites using named arguments; `res/xml/data_extraction_rules.xml` excludes every storage
      domain from cloud backup and device-to-device transfer alongside `allowBackup="false"`.
    - Deliberate, documented suppressions: `PrivateApi`/`DiscouragedPrivateApi` on the Shizuku
      helper's `shellContext()` hidden-API reflection, `BatteryLife` on the battery-exemption
      request (personal sideload), and `ExportedReceiver` on the token-guarded debug receiver.
    - Gradle wrapper bumped 8.14.8 → 8.14.9. The 6 `GradleDependency` notices are disabled in
      `app/build.gradle.kts` with a comment: the newest AndroidX releases (core-ktx 1.20,
      activity-compose 1.13, lifecycle 2.11, Compose BOM 2026.12) were tried and require AGP 9.1+
      and compileSdk 37; the app stays on the tested AGP 8.11.1 / compileSdk 36 toolchain.
    - **Re-checked on the phone** together with the stick build below (25 Dec, debug APK): the
      cleaned-up build installs, opens to the Blue Hour home preview without warnings, and runs
      the simulator ride and stick pass cleanly.
  - *Stick Media ⇄ Volume controls (`StickPolicy`), phone simulator pass done; bike-only checks
    remain*:
    - **What changed**: the stick's screen/mode logic moved out of `RideService.handleButton` into
      `StickPolicy` (a pure state machine in the same pattern as `CallPolicy`) so it can be
      unit-tested without a dash. No dash packet, code, timing or K1G behaviour changed — only what
      the app does when a code arrives.
    - **Rules** (`StickPolicyTest`, 23 new tests, 130 tests in 13 suites total): every connection
      and ride starts on the dash map screen in Media mode. Map screen unchanged: left `14` zoom
      in, right `13` zoom out, down `15` re-centre / live view, back `12` = YES to the dash's
      "Exit navigation?" box (Maps returns to the phone), press-in `18` enters the dash's media
      screen and starts Media mode. Media mode: left `0A` previous, right `09` next, press-in `05`
      play/pause, down `07` → Volume mode (the down press itself changes no volume), up `06` only
      shows "Map/home: press stick Back" and leaves the state on the media screen (the dash
      firmware owns that screen, `06` cannot leave it, and a following Back `12` must stay the
      dash's media Back rather than "Exit navigation?"). Volume mode: left `0A` volume down,
      right `09` volume up, up `06` → Media mode, down `07` only shows a hint, press-in `05`
      stays play/pause. Back `12` in the media screen returns to the map screen and resets to
      Media mode for the next entry. `18` is the map screen's press-in only; a stray `18` on the
      media screen keeps the media screen state (never resets to map, so Back stays a media Back,
      not "Exit navigation?"). A media code arriving without the press-in (e.g. while the app
      missed the press-in) syncs to the media screen and starts in Media mode. Map codes arriving
      while in a media mode sync back to the map screen. `0B` / `22` stay ignored; `20` stays the
      waypoint toast.
    - **Calls** still come first as actions, unchanged: ringing + up `06` or press-in `18`
      answers; non-idle + down `07` or `15` declines/ends. The screen is observed before the call
      action, as the firmware has already switched or is on that screen: press-in while ringing
      from the map screen answers **and** leaves the state on the media screen (Media mode),
      matching the dash's own switch, so the next Back is a media Back rather than the map
      screen's "Exit navigation?" YES — this also covers an edge the old `dashMode` tracking got
      wrong (it stayed on map after pressed-in answered a call, so the following Back could have
      ended projection). Media/map codes seen during a call sync the screen the same way; a call
      action itself does not change the Media/Volume mode. The 300 ms map-mode ghost-direction
      filter in `RideService.handleButton` is unchanged and runs before the state machine.
    - **Also updated**: mode toasts and logcat lines (`Media: Prev / Next / Play, Down=Volume`,
      `Volume: Left - / Right + / Up=Media`, `Map/home: press stick Back`, `stick: media mode` /
      `stick: volume mode` / `stick: map screen`), `buttonName` labels for the Ride tab's
      last-button card, the simulator
      chips (`Up (06)` / `Down (07)` now send `06` / `07`; the old `Vol +` / `Vol −` labels that
      implied up/down volume are gone), `FakeDash.sendButton` doc comment, and this README's
      "What it does", "Simulator", "Stick buttons" and stage 4 sections.
    - **Limits**: these toasts are drawn in our own frame, so on the real bike they appear on the
      phone preview (and logcat), not on the dash's native media screen, which the firmware draws
      itself — on the glass the rider sees the dash's own volume/music UI change. The app cannot
      switch the dash's screen; Back on the dash does that.
    - **Phone smoke test (25 Dec, debug APK installed over USB, simulator ride)**: the idle Blue
      Hour preview renders cleanly and the fake dash reaches `STREAMING` at 6 fps. Tapping the
      simulator chips in order confirmed the policy and logcat lines: Stick in `18` → `stick:
      media screen, media mode` (and the preview overlay `Media: Prev / Next / Play, Down=Volume`);
      Down `07` → `stick: volume mode`; right `09` then left `0A` → `media volume 5/16` and
      `4/16` (phone media volume restored to its starting 4/16); Up `06` → `stick: media mode`; Up
      again in Media mode → preview overlay `Map/home: press stick Back` with no state change; Back
      `12` → `stick: map screen` (a media Back, NOT `Exit navigation?`); Back again on the map
      screen in simulator shows "Not projecting Maps" without touching the link. A second Down in
      Volume mode stayed in volume (next right still stepped volume). Track controls against the
      debug MediaSession fired `onSkipToPrevious` / `onSkipToNext` / `onPause`; the debug session
      was stopped afterwards. Calls: ringing + Up on the media screen answered (`In call · Down
      ends`), the following Back logged `stick: map screen` (the edge fix held on the phone), and
      Stick in during the active call followed by Down on the media screen ended the call. After
      the pass the ride was ended, Simulator mode switched back off, the debug session stopped,
      volume and prefs restored (`simulator=false`, `streamMode=AUTO`, `themeId=bluehour`), and
      the phone left on its launcher. The map-screen ringing press-in edge remains unit-tested
      only on this pass.
    - **Still bike-only**: the real joystick codes on the dash's native media screen (including
      what the dash glass shows on each press and whether the dash firmware leaves its media screen
      on its own) and a real-mode ride with the bike.
    - **Fresh-eyes cleanup after the phone pass (reinstalled and simulator smoke-tested)**: dropped
      the speculative `0x18`-on-media-screen toggle back to map (it is not a media-screen code and
      resetting to map could risk misreading the next Back; a stray `18` now stays on the media
      screen, covered by `StickPolicyTest`), extracted the repeated media-mode toast text to one
      constant, simplified the play/pause branch shared by both media modes, and removed the
      pointless delayed `MediaCenter.refresh()` after a volume step (volume changes do not alter
      the MediaSession). No behaviour change otherwise. On the phone (25 Dec, simulator): Stick in
      → media, a second Stick in on the media screen logged `stick: media screen, media mode`
      again (not map), Back logged `stick: map screen`, then Stick in → Down → Up → Up hint → Back
      produced the expected logs; ride ended, Simulator mode off, prefs restored, phone left on the
      launcher.
    - **Playing/paused badge removed from album art (on request, phone-checked)**: the small
      dark-glass wave badge over the bottom-right corner of the cover on the dash home media card
      (playing = animated 3 bars, paused = 3 short bars) is gone, together with its geometry
      (`BADGE_*` in `MediaCardLayout`), `paintEqBadge` and its height arrays in `DashRenderer`,
      and the badge assertions in `AlbumArtTest`. The cover fills the tile clean; the no-art
      placeholder tile keeps its themed equaliser and all other card geometry, text, art
      decode/caching, stream and packet paths are unchanged. Debug APK installed over USB: with
      the debug media session (generated cover) in a simulator ride, the live dash preview showed
      the cover tile with no badge or wave; ride ended, debug session stopped, Simulator mode
      switched off, prefs restored (`simulator=false`, `streamMode=AUTO`, `themeId=bluehour`),
      phone left on the launcher.
    - **Whole-code fresh-eyes review (behaviour-, packet- and timing-preserving; phone smoke-tested)**:
      - `VideoRtp` lost its test-only constructor hooks and dead helpers (`primeCodecConfig`,
        `accessUnit`, `concat`, `SC`); `VideoRtpTest` now feeds bytes through the production
        `packetize` path with every assertion unchanged. `MediaCenter`'s `playPause` / `next` /
        `previous` share one `control` helper, `bind()` reuses `unbind()`, and the redundant
        blank-title check is gone. `DashRenderer` lost unused constants/imports and its home
        empty-media branch is the single "Ready when you are" path. `RideService` parses Google
        Maps' `"taskId displayId"` in one `mapsTask(h)` helper (four call sites) and uses one
        `"Unknown caller"` fallback; dead `CW` / `CH` / `MAPS_ACTIVITY` / `mapsLock` removed.
      - Dead state and API removed: `RideState` fields the UI never read (`keyframes`, `ssid`,
        `simulator`, `toast`, `shizukuReady`, `lastButton`, `startedAt`),
        `CompanionBus.notificationAccess` / `callPermission`, `ShizukuBridge`'s unused listener
        list and `PrivilegedHolder`, `NavParser.CATEGORY_NAVIGATION`, `AppSettings.firstRunDone`
        (field, load, setter), `DashEncoder.outputWidth` / `outputHeight`,
        `DashLink.connectedSsid()`, `UiKit.Pill`'s never-true `filled` parameter, and unused
        imports in nine files.
      - Untouched: `DashMessages`, `StickPolicy`, `CallPolicy`, K1G/control/video packet bytes and
        ordering, `TxPacing`, `RtpSender`, crop/geometry, themes. The only screen-visible code
        touched is the home preview's empty-media branch, re-checked below.
      - Build: 130 tests in 13 suites pass, lint 0 errors / 0 warnings, debug APK 25,190,790 bytes
        (25 Dec 10:56:39) and release APK 18,682,638 bytes (10:57:08) rebuilt.
      - Phone check (debug APK installed over USB): idle Blue Hour home preview renders the
        wallpaper, clock and the single "Ready when you are" line on the glass and card; a
        simulator ride reached `STREAMING` (`ON DASH` / `LIVE`, 6 fps, 229 kbps; fake dash showed
        29 video frames, 5 keyframes, 125 RTP packets); debug stick codes `18` then `12` logged
        `stick: media screen, media mode` then `stick: map screen`; ride ended, Simulator mode
        switched off, prefs restored (`simulator=false`, `streamMode=AUTO`, `themeId=bluehour`),
        only `DashNotificationListener` left registered, phone on its launcher, no crash-log
        entries.
    - Full suite 130 tests in 13 suites pass, lint 0 errors / 0 warnings, debug and release APKs
      built (Gradle 8.14.9, AGP 8.11.1, compileSdk 36, Kotlin 2.2.20).
- **Stage 1 real-mode ride re-verified on the cleaned-up build (bike off, debug APK, 25 Dec)**:
  - Idle Blue Hour home rendered; real-mode ride started and the helper created hidden display
    `id=37 2400x1140@15.0Hz flags=0x4408 dpi=210` (`dumpsys display`: `tailgunner-450`,
    `virtual:com.android.shell,2000,tailgunner-450,35`, PRIVATE / NEVER_BLANK / OWN_CONTENT_ONLY /
    TRUSTED / OWN_FOCUS, state ON, density 210).
  - Fresh Maps process Layers check ran on the phone (Layers tap was a no-op, Raised buildings
    switched on, Close menu) and logged
    `maps layers: Traffic already on, Raised buildings switched on (Maps session 13868:8793)` in
    ~11–17 s; later rides logged `navigation is already running; leaving Google Maps unchanged`.
    The journal `/data/local/tmp/tailgunner450.layers` held the 10-byte session token
    (`13868:8793`), which clears itself when the Maps process changes.
  - Two-wheeler navigation started with
    `am start -a android.intent.action.VIEW -d "google.navigation:q=Chakan%2C%20Maharashtra&mode=l"`
    (resolver → Maps option, two-wheeler); the app showed `Navigating on the dash` (route 12 km /
    32–34 min) and moved the task (`Google Maps task 8893 moved to hidden display 37`; later rides
    used displays 38–40). Logs: `reader: hidden frame 2400x1140`,
    `frame pixels: reading Image plane (RGBA); no frame copies`; the live preview showed the
    cropped 3D heading-up map with the arrow at ~50 % / 85 %, 6 fps, 137–307 kbps, `SENT 0` (no
    dash).
  - Debug media (`MEDIA_START`) rendered the media card with cover art on the live preview
    (`Midnight Comm…` / `Debug Rider`) at 330 kbps; the real Spotify session's cards also rendered
    (`Mistakes – Used`, `Closer – Bou, Slay`); `MEDIA_STOP` was sent before End ride.
  - Stick sequence `18,09,0A,05,07,0A,09,06,06,12` via debug `BUTTON`: `stick: media screen,
    media mode` → `onSkipToNext -> Highway Hum` → `onSkipToPrevious -> Midnight Commute` →
    `onPause` → `stick: volume mode` → `media volume 3/16` → `4/16` → `stick: media mode` →
    `stick: map screen`; phone media volume was put back to its starting 4/16.
  - Back behaviour on a fresh ride (Maps task `8893` → display 40): `18` → media screen, `12`
    (Media-mode Back) → `stick: map screen` with Maps **still on hidden display 40** (no hand-back,
    no re-takeover needed); map-mode `12` → `mapsOnDash=false`, `Google Maps returned to the
    phone`. (An earlier first-ride `12` handed Maps back only because navigation had already ended
    at that moment — `nav.active` was false — not because of the Back path; the clean
    reproduction confirmed the policy is right.)
  - Night-mode crash safety: debug `THEME day` switched the phone (`Night mode: no`,
    `ui_night_mode=1`), journal `/data/local/tmp/tailgunner450.night` = `2`, pref
    `pendingNightOriginal=2`. `am force-stop com.tailgunner450.app` mid-ride made the helper
    restore night mode to `yes`/`2`, return Maps to the phone, remove the hidden display and clear
    the journals. Relaunch + ride start settled the pending marker (`maps theme: phone night mode
    restored to 2`) and cleared the pref; End ride restored `2` again, destroyed `RideService` and
    disconnected the helper.
  - Cleanup verified: only the built-in screen display; Maps task on Display #0 (Maps force-stopped
    to end the test navigation); only `DashNotificationListener` registered; helper process gone;
    `shizuku_server` still running; prefs unchanged (`simulator=false`, `streamMode=AUTO`,
    `themeId=bluehour`, `wallpaperZoom=1.0`, focus 0.5/0.5, `rideLock=false`,
    `rideLockDelaySec=20`, known dash SSID/BSSID, no pending marker); night mode `yes`/`2`; crash
    buffer empty; app idle `READY`.
- **Release APK smoke check (25 Dec, release build 10:57)**:
  - `adb install -r app-release.apk` over the debug build succeeded. `dumpsys package`:
    versionName 1.0.0, versionCode 1, minSdk 34, targetSdk 36, `flags=0x0` (not debuggable);
    `run-as` fails with `package not debuggable`; the package has no `DebugActions` receiver
    (`am broadcast -n …/.DebugActions` → `Broadcast completed: result=0`, no receiver invoked).
  - APK contents: no `DebugActions` / debug classes (only coroutines' `DebugProbesKt.bin`).
  - Launch showed the same Home UI (`READY`, wallpaper preview, real Spotify media card);
    Simulator on + Start ride → `CONNECTING` / `AUTH` / `dash theme: AUTO (03 05 55)` / `READY` /
    `STREAMING`, UI `ON DASH` / `LIVE`, 5 fps, 299 kbps, chips HANDSHAKE / PROJECTION /
    SPS 42 00 29, counters 137 video frames / 23 keyframes / 710 RTP packets; End ride →
    `IDLE: Stopped`, `RideService` destroyed; Simulator off → idle `READY`, only
    `DashNotificationListener` left, no crash.
- **Guided Shizuku setup + updated stick-control tips (25 Dec, phone-checked; final build)**:
  - **What changed** — `ShizukuBridge` now exposes a four-state `ShizukuStep`
    (`NOT_INSTALLED` → `STOPPED` → `PERMISSION_NEEDED` → `READY`) plus `denied`, with pure
    `stepFor(installed, running, granted)` and `guide(step, denied)` returning the title, detail,
    button label and next `ShizukuAction` for that step. It detects the Shizuku package through
    `PackageManager` (the Shizuku provider's manifest already declares the needed `<queries>`
    entry), refreshes on binder received/dead, permission result, `ON_RESUME` and *Check again*;
    `TailGunnerApp` calls `ShizukuBridge.install(this)`. A shared `ShizukuCard` is used on the Ride
    tab (shown only while not ready in real mode, no *Check again*) and on Setup (with *Check
    again* and the simulator note): a 1 Install → 2 Start → 3 Allow progress track, a `Step n/3`
    or `READY` pill, and one primary action — **Get Shizuku** (opens the official download page),
    **Open Shizuku** (opens the Shizuku app), **Allow access** / **Try again** (Shizuku permission
    popup, with *Open Shizuku* beside it), nothing when ready. If the permission popup is
    declined the card says so and *Try again* retries. **Start ride** in real mode now runs that
    step's action and shows a matching toast instead of only toasting; `RideService`'s
    `ShizukuBridge.ready()` check is unchanged. Shizuku itself is **not** embedded or auto-started:
    its server must be started via ADB / wireless debugging or root once per reboot, which an app
    cannot do on its own; the card guides those three steps instead. On the Media tab the **Stick
    controls** card now matches `StickPolicy` — Dash map screen, Dash media screen — Media mode
    (starts here), Dash media screen — Volume mode, Back to the map, During a call, including the
    hint rows — and the empty-now-playing line now says the stick controls playback on the dash's
    media screen.
  - **Tests** — `ShizukuGuideTest` (9 new tests) pins the step order, state resolution for every
    installed/running/granted combination, the next action and non-blank copy at every step, that
    the Start step points at Shizuku's own Start button and Pairing, that a declined permission
    keeps the Allow action and offers *Try again* / *Open Shizuku*, and that Ready has nothing
    left to do. Full suite 139 tests in 14 suites, 0 failures; Android Lint "No issues found.".
  - **Phone check (debug APK)** — Real app: the Shizuku helper card on Setup shows all three
    ticks, **READY**, title "Shizuku helper" and the ready copy; the Ride tab shows `READY` and no
    setup card while Shizuku is ready; the rewritten Media tab "Stick controls" card was scrolled
    through in full and every section/row renders cleanly (one over-long label, "Stick back (media
    screen)", was shortened to "Stick back" to stop it crowding the value). The other card states
    cannot be reached on this phone without uninstalling Shizuku or stopping its running server,
    so a debug-only `DebugShizukuPreview` activity (`app/src/debug/`, absent from release) rendered
    all of them on the phone: Install (step 1/3, *Get Shizuku* + *Check again*), Start (2/3,
    *Open Shizuku*), Allow (3/3, *Allow access* + *Open Shizuku* + *Check again*), Permission
    declined (*Try again* + *Open Shizuku*), Ready, and the Ride-tab variant without *Check again*
    or the simulator note — progress track, pills, copy and buttons all laid out correctly.
  - **Not exercised on the phone for this change**: the live Install → Start transition after
    installing Shizuku, the permission popup's grant/decline round-trip and returning from the
    Shizuku app (the listeners and `ON_RESUME` refresh are wired for these, and the state/copy
    logic is unit-tested; the real permission grant itself was exercised in earlier builds via the
    same `Shizuku.requestPermission` call). The final real-mode ride was not re-run after this
    onboarding-only edit because a fresh Maps process would have triggered the ~11–17 s Layers
    screen automation while the phone was in active use; the Stage 1 ride above ran on the
    cleaned-up build one step earlier, and `RideService`/helper/`ready()` code is unchanged.
  - **Final build + final release smoke check** — 139 tests in 14 suites, 0 failures; lint "No
    issues found."; debug APK 26,053,426 bytes (25 Dec 12:25:08), release APK 18,699,022 bytes
    (12:26:44). The final release APK was installed over debug: `flags=0x0`, `run-as` refused,
    `am broadcast` to `.DebugActions` → `result=0`, `am start` `.DebugShizukuPreview` → `Error
    type 3` (not in the release package; the release dex has 0 debug-class strings, the debug dex
    16). Launch showed idle `READY` with the wallpaper preview and the real Spotify cover-art
    card (so Shizuku package + permission detection works in release). Simulator ride →
    `CONNECTING` / `AUTH` / `dash theme: AUTO (03 05 55)` / `READY` / `STREAMING` → `ON DASH` /
    `LIVE`, 5 fps, 300 kbps, HANDSHAKE / PROJECTION / SPS 42 00 29, 41 video frames / 7 keyframes /
    186 RTP packets; End ride destroyed `RideService` (only `DashNotificationListener` left),
    Simulator off, idle `READY`, crash buffer empty, no hidden display, `shizuku_server` still
    running; app left on the launcher and the temporary screenshots deleted.
  - **Final-build real-mode re-check (25 Dec 12:51–12:58, bike off, final debug APK then final
    release APK)** — the exact final build got the real-mode Stage 1 pass:
    - Started real-mode ride with simulator off from the `READY` idle screen; helper created
      hidden display `41` (`2400x1140@15.0Hz flags=0x4408 dpi=210`; `dumpsys display` shows the
      `tailgunner-450` virtual display private/never-blank/trusted). Fresh Maps process ran the
      Layers check by itself: `maps layers: tap 1158,594 (Layers)` → `1093,2168 (Raised
      buildings)` → `1176,1369 (Close menu)` → `Traffic already on, Raised buildings switched on
      (Maps session 25642:9869)` (journal `/data/local/tmp/tailgunner450.layers` = `25642:9869`).
    - Link retried `RE_VLF4_261031 (bike on?)` with `SENT 0` as expected; two-wheeler navigation
      (`google.navigation:q=Chakan%2C%20Maharashtra&mode=l`, chooser → Maps → Just once) moved the
      task (`Google Maps task 8899 moved to hidden display 41`); reader logged `hidden frame
      2400x1140` and `frame pixels: reading Image plane (RGBA); no frame copies`; live preview
      showed the cropped 3D heading-up map, arrow at ~50 % / 85 %, turn pill and ETA chip inside,
      6 fps, 216–427 kbps.
    - Stick sequence via debug `BUTTON` (`18,09,0A,05,07,0A,09,06,06`) logged `stick: media screen,
      media mode` → media next/prev/play-pause → `stick: volume mode` → `media volume 12/16` →
      `13/16` → `stick: media mode`; the Up-in-media-mode hint toast `Map/home: press stick Back`
      appeared on the preview. (Phone media volume went 13 → 12 → 13, net zero.)
    - Back behaviour on the final build: media-mode `12` → `stick: map screen` with Maps **still
      on hidden display 41** (preview still live); map-mode `12` → `Google Maps returned to the
      phone` (Maps top, in two-wheeler navigation). End ride → `RideService` destroyed, `helper
      disconnected`, only `DashNotificationListener` left, no hidden display, night mode `yes`/2,
      night journal cleared, crash buffer empty, prefs unchanged (`simulator=false`,
      `streamMode=AUTO`, `themeId=bluehour`, `wallpaperZoom=1.0`, focus 0.5/0.5, `rideLock=false`).
    - Maps force-stopped after the test navigation; final release APK reinstalled over the debug
      APK (`flags=0x0`, `run-as` refused), launched idle `READY` with the real Spotify card,
      left on the launcher, temp screenshots deleted.
  - **Stick play/pause fix — `0x05` never pauses, Up is the only play/pause (25 Dec 20:24–20:35,
    debug APK then release APK)** — `StickPolicy` now maps `06` (Up) to play/pause in Media mode
    and `05` (pressed in) only to `PlayPauseHint` in Media mode / `VolumeHint` in Volume mode;
    `EnterMediaScreen` only refreshes metadata. Build: 140 tests in 14 suites, 0 failures
    (`StickPolicyTest` 24 tests, including loops over every media code proving only `MEDIA_UP` in
    Media mode returns `PlayPause` and Volume mode never does, and `0x05` before/after/without
    `0x18`); Android Lint "No issues found."; debug APK 26,053,650 bytes (20:24:57), release APK
    18,699,022 bytes (20:25:52).
    - The stale 19:10 real-mode ride (link down since 19:42) ended when the debug APK was
      installed over release — process, helper and hidden display gone, night mode unchanged at
      `yes`/2 (the pending original marker `2` is the same value and is settled on the next real
      ride start).
    - Debug APK, simulator ride with the debug MediaSession playing: `18` → `stick: media screen,
      media mode`, no session callback; `05` → `stick: pressed in ignored (play/pause is Up)`, no
      session callback; `06` → `stick: play/pause` → `session onPause`, again → `session onPlay`;
      `07` → `stick: volume mode`; `0A`/`09` → `media volume 8/16` → `9/16` (net zero); `06` →
      `stick: media mode`; `0A`/`09` → `session onSkipToPrevious` / `onSkipToNext`; `12` →
      `stick: map screen`; `05` as the first code after the map screen → hint only, no callback,
      state synced to the media screen; `18` again, `12` back. Session callbacks over the whole
      run: one `onPause` (the deliberate `06` toggle), one `onPlay`, one skip each way — zero
      from any `05` or from entering the media screen.
    - Preview toasts `Media: Up=Play/Pause, Down=Volume` (entry) and `Play/pause: press stick Up`
      (pressed in) both render fully inside the glass; the simulator chips now read `Centre (05)`
      / `Up=Play (06)`; the Media tab's empty Now-playing copy and Stick controls card render the
      new mapping.
    - A real incoming call rang during the simulator ride (20:32:44); the injected `07` Down
      arrived while it was ringing, so the app declined it as designed (the preview drew "Call
      declined" and Truecaller reported a missed call). The following connected call showed the
      active-call pill, timer and "Down to end call" correctly, and `06` while it was active
      played/paused the debug session (answer only applies while ringing).
    - Simulator off, debug media session stopped, End ride → `RideService` destroyed, helper
      gone, only `DashNotificationListener` left, no hidden display, night mode still `yes`/2,
      prefs `simulator=false` / `streamMode=AUTO` / `themeId=bluehour`, crash buffer empty.
      Release APK reinstalled over debug (`flags=[ HAS_CODE ...]`, `run-as` refused), launched to
      idle `READY`; temp screenshots and the 194 MB logcat dump deleted.
    - Still needs the bike: whether the dash emits `0x05` around `0x18` on the real joystick and
      the real Up (`06`) play/pause on the dash's native media screen (bike off, link retrying).
- **PC-only whole-codebase review cleanup (26 Dec, phone not attached)** - removed dead code and
  duplicate helpers, tightened the fake dash RTP/CSRC guard and its failed-start socket cleanup,
  wired `AlbumArtPolicy.centerCrop` into production art, and made the helper's `key()` report
  `input keyevent` failures so the Telecom fallback runs. No wire format, pacing, firmware-safety
  or user-visible behaviour changed. Build: 139 tests in 14 suites, 0 failures; Android Lint
  "No issues found."; debug APK 25,105,361 bytes, release APK 18,666,061 bytes (not yet installed
  on the phone; the 25 Dec release build remains the installed one).
- **TailGunner Line direction pack (26 Dec, plus debug-gallery QA on the phone)** - replaced the
  old Canvas manoeuvre glyphs with the custom thin-line pack and widened the parser vocabulary.
  New `ManeuverSpec.kt` (canonical kinds, groups, roundabout bearings and trigger phrases);
  `NavParser.kind()` now yields `keep_left/right` (fork), `merge`, `merge_left/right`, `ramp_*`,
  `exit_*`, `ferry`, `roundabout` and `roundabout_exit_1..19`, strips lane-picking hints, reads
  only the action clause (so road names like "Roundabout Road" or "Ferry Road" cannot hijack the
  glyph), maps clockwise roundabout directions to exits 1–4, ignores a roundabout/ferry/U-turn
  named only in a landmark tail ("Turn left after the roundabout") and a "Fork Road" street, and
  defaults unnamed ramps/exits to the left. `ManeuverIcons` redraws every glyph on a 48-unit
  grid (5.2 px stroke at 52 px, round caps/joins, theme accent) with India-only left-hand-traffic
  orientation — right-hooking U-turn, clockwise roundabouts with the exit numeral inside the ring
  from exit 4 on, mirrored `*_left` variants — and resolves each kind through the tested
  `ManeuverIcons.glyphKey`. Added the debug-only `DebugManeuverGallery` screen and its
  debug-manifest entry. The first on-phone gallery pass caught one device-only bug: the numbered
  roundabout ring was missing because a full 360° `Path.arcTo` draws nothing on Skia; the ring is
  now a stroked `drawCircle`. `NavInfo.glyph` remains bookkeeping/tests only:
  `RideService.navFields()` still sends `GLYPH_NONE` (`0xFF`), and no K1G packet, pacing rule or
  protocol code changed. Build: 153 tests in 15 suites, 0 failures (new `ManeuverSpecTest`, 8
  tests — including every catalogue trigger phrase through `kind` and `parse` and a `glyphKey`
  check that each catalogue kind has its own drawn glyph; `NavParserTest`, 27 tests); Android Lint
  "No issues found."; debug APK 24,296,101 bytes SHA-256
  `0547FADF1755196D88098ED87F5A36D5B7FC762396AC66A09A4F54DBD08A4A18`, release APK 18,698,829
  bytes SHA-256 `FD29818384F7DB256E8D86908CF0815D5D858D6D7B6E0287C24CB755D3BF21C4`. Release
  APK check: the manifest has 0 debug-component entries and the release dex has 0
  `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` class strings (12,556 classes in
  total), while `PrivilegedService` and its inner classes are present unshrunk (6 classes); the
  debug dex contains `DebugManeuverGallery` (23 debug-component classes).
  On the phone (26 Dec): the debug APK was installed and `DebugManeuverGallery` launched; every
  section was screenshotted and reviewed after the ring fix — all 40 glyphs, roundabout exits 1–19,
  the seven 2× turn-card frames and all seven theme accents render cleanly (shots saved as
  `docs/gallery-*.png`); the geometry matches the Python prototype sheets (judged at 52 px) and
  reads clearly in the gallery. The release APK was then installed over debug (18:33): `run-as`
  refused ("package not debuggable"), `am start` to `.DebugManeuverGallery` → `Error type 3`
  (not in the release package), and the app launched to idle `READY` with the wallpaper preview;
  no app entries in the crash buffer. Real-glass legibility on the round visor in daylight is
  still untested (needs the bike).
- **Maps Layers accessibility shortcut (26 Dec, debug APK on the phone)** - added the optional
  Google Maps-only `MapsLayersAccessibilityService` and its pure `MapsLayersPlan` logic, the
  `IMapsLayersAutomation` binder (declared in `IDashPrivileged` as `setLayersAutomation`, method 15)
  and the helper hand-off, plus the **Maps Layers shortcut** row in Setup. The helper still
  launches Maps and owns the once-per-Maps-process journal; when the service is enabled the UI step
  runs in the app process, and when it is off or unavailable the original `uiautomator` routine
  runs unchanged. No K1G packet, protocol, crop, stream or firmware-safety code changed.
  - *Build*: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed: 163 JVM tests in
    16 suites (including 10 new `MapsLayersPlanTest` cases: exact label matching, plan selection
    both-off / one-off / both-on / missing toggles / not browsing, success messages and result
    encoding), 0 failures; Android Lint "No Issues Found." Debug APK 24,347,860 bytes SHA-256
    `069DAB9081646020C4465B6DD15B1C56DA92490485E847BDA383E9E7F808463A`; release APK 18,733,309
    bytes SHA-256 `B6EBE88C73CE27DE9B24F4A5F501BDF42D07332C27D946F1DB231154436E2F9A`. Release APK
    check: 12,582 classes, 0 `DebugActions` / `DebugManeuverGallery` / `DebugShizukuPreview`
    classes, `PrivilegedService` + inner classes present unshrunk (7 classes),
    `MapsLayersAccessibilityService` (15 classes) and `IMapsLayersAutomation` (4 classes) present;
    the release manifest declares the accessibility service with
    `flagDefault|flagIncludeNotImportantViews|flagRetrieveInteractiveWindows` and
    `packageNames="com.google.android.apps.maps"` only.
  - *Fast path matrix (all with both toggles driven from Google Maps' real UI, journal
    `/data/local/tmp/tailgunner450.layers` read back each time)*: both off on Explore → both
    switched on and journal written in **1236 ms / 1274 ms / 1308 ms** job time (earlier runs in
    the same session 1072 ms); Layers menu already open with both off → 1346 ms / 814 ms; journal
    already matching the Maps process (`7085:19446`) → `already on` in ~104 ms with no touch and
    Maps left in front; Maps showing Settings → `not browsing` in 2447 ms, journal unchanged; Maps
    showing a place card ("Shree Ram PG") → `not browsing` in 3028 ms, journal unchanged; with
    the accessibility service switched off in Android Settings, the helper logged `using
    uiautomator fallback` and completed in ~11 s, writing the journal as before. A freshly
    launched Maps often swallows the first Layers tap; the 550 ms retry opened the menu on the
    second tap and the job still finished in ~1.2–1.4 s. `uiautomator dump` was not run while the
    service was enabled (it unregisters accessibility services); the service was re-enabled
    between tests with the Settings toggle trick and logged `connected`.
  - *Cancellation and teardown*: cancel before the job starts (grace window) → `cancelled`,
    journal unchanged; cancel after the job started, triggered by bringing the app forward and
    tapping End while the shortcut was in the menu phase (20:20:27–30) → service logged
    `stopping: …`, finished `cancelled` in 1407 ms, helper logged `shortcut -> cancelled (1383 ms)`
    and `ride ended while checking; stopped early`, the journal stayed `1:1`, the next ride's check
    found both toggles off and switched both on (so the earlier Traffic tap was not left applied),
    Maps was back on Explore with the Layers menu closed, the app showed `READY` and there was no
    `ride failed`. A ride whose check completed (`ok:`, journal updated) just before End stopped
    cleanly with only `destroyService … RideService` + `helper disconnected`. Five consecutive
    clean stops produced no spurious `ride failed`. This pass fixed two teardown races found in
    earlier runs: an interrupted shortcut binder wait is now treated as a cancel (not reported as
    the timeout error), and `RideService.onServiceDisconnected` re-checks `running`, `stopping`
    and the ride generation on the main thread before showing "The Shizuku helper stopped".
  - *Hardening added after those runs*: `flagRetrieveInteractiveWindows` lets the service find
    Google Maps' own application window when `rootInActiveWindow` is transiently null/non-Maps,
    and lets a closing/aborting job click the Layers sheet's **Close menu** node on a visible Maps
    window even when another window has come to the front (Back and touch gestures are only used
    when Maps is the active window; every window is package-checked first); a diagnostic log fires
    when no Maps window has been seen for 1.2 s; if no Maps window is seen for 3.5 s the job ends
    untouched with the timeout result and the helper falls back to `uiautomator`; and a job that
    cannot be confirmed finished returns `error: shortcut stopped responding`, on which the helper
    does not fall back. Re-checked after these edits on the final debug build: both-off fresh
    check `ok:` in 1236 ms and 1274 ms (journal written), clean stop, app `READY`; the
    background-window Close path could not be isolated from the app-forward cancel test above,
    and the 3.5 s no-Maps timeout → legacy fallback branch has not been hit on the phone. The
    final release APK was then installed over debug (`flags=0x0`, versionName 1.0.0); the
    accessibility service stayed bound (`TailGunner · Maps layers`, capabilities 33), a fresh
    both-off ride on the release build logged `finish 'ok:Traffic switched on, Raised buildings
    switched on' in 1003 ms` and updated the journal to `7085:19446`, End ride stopped cleanly
    (`destroyService … RideService` + `helper disconnected`, no `ride failed`), the app showed
    `READY`, and Setup showed **Maps Layers shortcut** as Allowed (green check) beside Shizuku
    READY and the other permissions.
  - *Setup UI*: with the service enabled, Setup shows the **Maps Layers shortcut** row as Allowed
    (green check) with the restricted-settings note; disabling it in Android Settings returns the
    row to Enable on the next resume. This remains phone-side UI automation of Google Maps'
    Layers menu only; no packet, protocol or dash behaviour is involved.
- The bullets below were checked on the build **before** the Blue Hour theme and the hardening
  pass; where they overlap with the new-build checks above, the new-build checks are the current
  state.
- **Simulator ride**: K1G handshake reaches `STREAMING`; FakeDash accepts SPS `42 00 29`; video
  frames, keyframes, RTP packets and decode acks flow at the adaptive rate (SENT on the app tracked
  FakeDash's received video frames and keyframe acks tracked its keyframes within a frame or two at
  sampling time); route cards and navigation entry complete; stick presses reach the service. The
  encoder hands whole frames to the `RtpSender` thread, and End ride tears the ride down off the
  main thread with no ANR.
- **Real-mode ride without the bike (after the threading / helper refactor)**: the helper starts and
  creates the hidden display, the Wi-Fi link retries the last `RE_*` dash, SENT stays 0, the live
  preview holds 6 fps, and End ride releases the helper with no ANR and no change to
  `ui_night_mode` or Maps' PiP app-op.
- **Crash-safe night mode (debug theme hook, real-mode ride without the bike)**: original
  `ui_night_mode=1` → `THEME dark` switches the phone to 2, journals `1` in
  `/data/local/tmp/tailgunner450.night` and stores the pending original in app prefs; `THEME day`
  switches it back to 1; `am force-stop com.tailgunner450.app` mid-ride makes the helper restore `1`
  immediately and exit; the restarted app's next ride settles the pending marker, and End ride
  restores and clears both journal and marker.
- **Debug hooks**: adb broadcasts without the per-install token are ignored (including a wrong
  token), a valid token is accepted, and `DUMP_FRAME` is refused while no ride is running.
- **Stick buttons and media**: a debug MediaSession's now-playing card appears on the dash preview
  and the Ride tab, and the stick's Play/Next presses reach it through `MediaCenter` (its
  `onPause` / `onSkipToNext` callbacks fire and the card updates). A zoom press in simulator mode
  shows the "Maps is not on the dash" toast on the preview. The phone UI's own media buttons fall
  back to hardware media keys when the service owns the media controller.
- **Calls**: simulated ringing/ongoing calls show the call pill, Up answers, Down declines/ends.
- **Wallpaper and themes**: import through the system photo picker, focus/zoom sliders and the
  live dash preview at true geometry.
- **Real-mode projection (no bike)**: the Shizuku helper starts, creates the trusted hidden display
  (2400×1140 @ 210 dpi, 1.5× supersampled as of the Option A build), moves the Google Maps
  two-wheeler navigation task onto it and the preview shows the live cropped map with the turn pill
  and ETA chip. Maps' Picture-in-Picture app-op is
  ignored during projection and restored on hand-off, End ride, or if the app process is killed
  (the helper also returns Maps to the phone and wakes the panel on client death).
- **Live view / 3D**: Google Maps' two-wheeler navigation opens in tilted 3D heading-up guidance on
  the hidden display with raised buildings visible (turned on by hand in that pre-automation
  build; now the helper switches Traffic and Raised buildings on automatically at ride start —
  see the bullet above). Tapping
  the hidden display's compass to force 2D north-up is detected by the live-view watchdog (dark
  **N** on the compass) and the helper taps the compass back; the hidden frame returns to 3D
  heading-up. The crop keeps the rider arrow above the glass centre, matching Maps' own view.
- **Ride Lock on this ROM**: sleep key darkens the panel (after a brief always-on state) without
  any false release; a call wakes the panel, keeps Ride Lock armed and the panel goes dark again
  when the call ends; a manual power press releases Ride Lock and re-arms the timer; ending the
  ride wakes the panel only if Ride Lock had forced it off.
- **Helper diagnostics**: a helper that never connects produces a clear error after 10 s instead
  of staying on "Starting…".
- **Theme pack: 22 palettes on three shelves (26 Dec, PC only — phone not attached)** — added the
  ten further Guerrilla 450 factory-colour themes and five heritage special-edition themes beside
  the six Core palettes and Blue Hour, plus the optional layered sky in `DashRenderer` — `bgMid`
  (three-stop vertical sky that stays visible), a translucent top-centre key light and `glow2`
  (second light pool low on the left) — and `horizon2` (duotone horizon), mirrored in the theme
  card and idle `RoundDash` placeholder. Palettes without `bgMid`/`glow2` (the six Core palettes
  and Blue Hour) run the untouched original opaque-pool path. The Dash tab now groups cards under
  Core / Guerrilla 450 colours / Heritage editions headings. No theme id was renamed and Blue Hour
  and the six Core palettes are unchanged, so every stored `themeId` still resolves; nothing is
  sent to the dash and no K1G, stream, crop or firmware-safety code was touched. Local build:
  `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 167 tests in 16 suites, 0
  failures (`ThemesTest` 9 tests: unique ids/names on three shelves, Core colours and materials
  locked, Blue Hour locked, 15 new palettes carry the layered signature, contrast floors on every
  sky stop, key light, second light pool, glass, panel, call pill, toast, glyph, ETA and horizon);
  Android Lint "No issues found."; debug APK 24,365,236 bytes SHA-256
  `76741C53D69FDB9AF90AA64064666431D4EB69AF685EDA45DC853BFDCEC747DF`; release APK 18,749,693 bytes
  SHA-256 `D475D96A3CD55582FEA3A491EC54BD45052793DD23BB60266A40026A40CD9FBB`. Release check: the
  release manifest has 0 debug-component mentions, the release dex has no `DebugManeuverGallery` /
  `DebugActions` / `DebugShizukuPreview` strings, and `PrivilegedService` and
  `MapsLayersAccessibilityService` are present. The palettes were judged in a local Python
  reconstruction of the 526×300 renderer; the on-phone gallery and real round glass have not been
  re-checked with the new themes yet.
- **Catalogue trimmed to 16 and Blue Hour rebuilt as the Twilight Blue flagship (27 Dec, PC build
  + release install on the phone)** — the six earlier generic palettes (Carbon Amber, Midnight Lime, Ridge
  Copper, Monsoon Teal, Dusk Violet, Heritage Brass) were removed from `DashThemes.all` together
  with the Core shelf, and `ThemeCollection` now has two shelves: Guerrilla 450 colours (11) and
  Heritage editions (5). Blue Hour (`bluehour`, still the id) was rebuilt from scratch from colours
  sampled off the Twilight Blue studio photo: three-stop navy-to-cobalt sky (`#0B2552 → #071838 →
  #02050C`), cobalt key light (`#164886`), violet-indigo second light low-left (`#2A1B5C`),
  ice-azure accent (`#82B6FF`), gold accent2/ETA (`#F5C45A`), a gold-to-ice-azure duotone horizon
  (`#F5C45A → #82B6FF`), pale-gold date, deep-navy glass/panel/panelStrong/toast/scrim and an
  ice-blue hairline. It is now the default: `DashThemes.DEFAULT_ID = "bluehour"`, first in the
  catalogue and on the Guerrilla shelf, used by `AppSettings` for a fresh install and as the
  fallback for any stored id that no longer exists (so a device still holding `carbon` or another
  retired id lands on Blue Hour). The ten further Guerrilla themes and five Heritage themes are
  unchanged and all 16 now use the layered studio sky. Nothing is sent to the dash and no K1G,
  stream, crop or firmware-safety code was touched. Local build:
  `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 166 tests in 16 suites, 0
  failures (`ThemesTest` 8 tests: unique ids/names on two shelves, 16 palettes, retired legacy ids
  and names gone, `byId` fallback to Blue Hour including retired ids, Blue Hour's flagship values
  locked, every palette carries `bgMid`/`glow2`/duotone horizon/hairline/subInk/etaInk, WCAG floors
  on every sky stop, key light, second light pool, glass, panel, call pill, toast, glyph, ETA and
  horizon); Android Lint "No issues found."; debug APK 24,364,032 bytes SHA-256
  `1E4F783309E9DDD3CCBA5CDC4F8F111A16D1FD0BE8CE517AEFA9B60D539E38B2`; release APK 18,749,693 bytes
  SHA-256 `401265612FD318D9D7F6620AD122F774D07CCFC354026C3880F72C719AE3F2F1`. Release check: 0
  debug mentions in the release manifest, no `DebugManeuverGallery` / `DebugActions` /
  `DebugShizukuPreview` strings in the release dex, `PrivilegedService` and
  `MapsLayersAccessibilityService` present, and all 16 theme ids in both APKs. The rebuilt Blue Hour
  and the trimmed shelf layout were judged in the local Python 526×300 reconstruction.
  The final release APK was then installed on the phone over the previous release (`adb install -r`,
  27 Dec 08:24, settings and wallpaper kept): it opened with Blue Hour as the default (ice-blue
  app accent, wallpaper home preview with pale-gold date, navy glass and ice hairline), and the Dash
  tab showed the Themes card headed "16 palettes shared by this screen and the dash canvas" with
  "Guerrilla 450 colours · 11 palettes" (Blue Hour selected and ticked, then the ten other finishes)
  and "Heritage editions · 5 palettes" (all five cards rendering their layered sky, duotone horizon
  and second light, scrolling smoothly to the wallpaper card). No crash or ANR entries; the app was
  left on the Ride tab, `stay_on_while_plugged_in` stayed 0 and the accessibility services stayed
  enabled. Not yet checked on the phone: the non-wallpaper home preview with the rebuilt Blue Hour,
  the debug gallery, and anything on the dash or bike.
- **Studio themes, theme-reactive phone UI and live outside temperature (27 Dec, PC build)** — the
  catalogue keeps its 16 ids but every palette is renamed for colour and vibe (Blue Hour, Porcelain
  Ice, Hornet Voltage, Ember Noir, Molten Gilt, Liquid Chrome, Relic Bronze, Moss & Ash, Acid Bloom,
  Redline Heat, Graphite Pulse, Gilded Madras, Kaleido Rush, Olive Squadron, Cherry Chrome,
  Tricolour Blitz) and gains a studio signature: `ThemeMotif` (16 distinct artworks), `HorizonStyle`
  (6) and `horizonY`, `SkyPattern` (8), `RingStyle` (5), `ThemeFace` (5 display faces) and explicit
  key-light / second-pool geometry (`keyX/keyY/keyR`, `poolX/poolY/poolR`). `DashRenderer` paints
  the patterns, motifs, horizon treatments (sweep, beam, dash, wave, arch, double), ring styles and
  clock faces and adds a top-edge sheen to the media card, turn card, ETA chip, call pill and toast,
  a gradient underline under the media title and an accent pip on the nav icon; the idle frame is
  untouched and no K1G, stream, crop or firmware-safety code changed. `RideState`/`RideService`
  now draw the whole phone app (backdrop, glass cards, hairlines, buttons, pills, toggles, checks,
  typography) from the active palette via `UiPalette` in `UiKit.kt`, and the Dash tab shows an
  active-theme hero panel plus redesigned theme cards drawn by `ui/ThemeArt.kt` (sky, lights,
  texture, horizon and motif mark). New `Weather.kt` (`AmbientWeatherCore` pure rules +
  `AmbientWeather`) fetches Open-Meteo current temperature for the phone's location on a daemon
  thread (15 min / 25 km refresh, `ambient_weather` prefs, 2 min retry backoff after a failed
  fetch, 28 °C labelled fallback) and feeds `DashLink.setAmbientTemp()` into the existing heartbeat
  `06 10` byte — the packet format and clamping are unchanged. The Ride tab now has separate
  **Battery** (phone thermal sensor) and **Outside** (live weather, source and age) tiles. The
  accent-coloured hero, motif and backdrop are drawn on the phone; nothing theme- or weather-related
  is sent to the dash. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug`
  passed — 178 tests in 19 suites, 0 failures (`ThemesTest` 10 tests: names/blurbs (Blue Hour kept for
  the Twilight Blue flagship, which is still `bluehour`), Blue Hour values and Guerrilla 450 signature,
  Cherry Chrome's Ton-Up cockpit signature, retired ids gone, all 16 motifs used once, every
  horizon/pattern/face style used, geometry bands, contrast floors; new `WeatherTest` 8 tests: JSON parsing incl. the units trap, bad payloads, URL
  rounding/Locale.US dot decimal, clamping and NaN/Inf, heartbeat byte at `06 10` from the real
  reading, 15 min / 25 km / clock-back / no-fix refresh rules, haversine distance and coordinate
  guards, age/source labels; new off-device render harness `ThemeRenderTest` +
  `PhoneUiRenderTest`, which paint the real `DashRenderer` home frame for all 16 palettes at
  526×300 and the real `ActiveThemeHero` + `ThemeCard` inside `TailGunnerTheme` at 412 dp into
  `app\build\theme-sheet\` using Robolectric native graphics — no assertions, preview only);
  Android Lint "No issues found."; debug APK 24,476,027 bytes SHA-256
  `5B91EFB4B73181E07AF80B08BD705A66572C70D4BE5C2892E32ECE95BD6DBC3C`; release APK 18,929,917 bytes
  SHA-256 `01F80E5FA80B4CD8B1690781B6D89FA15583AC2E82A83F66A6EE8F18375598A1`. Release check: 0 debug
  mentions in the release manifest, no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview`
  strings in the release dex, `PrivilegedService` and `MapsLayersAccessibilityService` present,
  `AmbientWeather`, `UiPalette` and `ThemeArtKt` present, and all 16 theme ids and new names in the
  release dex. The off-device sheet shows all 16 dash home frames (the detailed Guerrilla 450 on the horizon, prism
  shards, hornet stripes, flare, gilt swashes, chrome bars, patina rings, ash drifts, lime slash,
  chevrons, redline pulse, Madras lattice, colour-shift fan, stencil star, ton-up cockpit gauges,
  tricolour ribbons) with their
  star/scan/grid/weave/contour/dots textures, ring styles and clock faces, the media card with its
  title underline and sheen, and the Blue Hour phone hero and cards. That render pass also caught and
  fixed a text-encoding slip (a UTF-8 middle dot written double-encoded) before it shipped.
  **On the phone (27 Dec, 12:37–12:54, release APK over USB)**: with the phone attached the release
  build was installed and checked on the Nothing Phone (A069P): the Blue Hour flagship hero and
  cards, both shelves with all 16 theme cards, switching to Kaleido Rush / Olive Squadron /
  Porcelain Ice and back to Blue Hour (hero, type chips, backdrop and bottom nav all recoloured),
  the Ride tab and round Dash preview in each theme, a simulator ride streaming live ("On the
  dash", Sent / Key acks / Frame acks, Bitrate / Battery / Ride lock tiles), and ending the ride
  back to READY. That pass caught one real bug: indoors with no GPS fix, `lastLat` / `lastLng`
  stayed NaN, so `AmbientWeather.tick` never fetched and the Outside tile read "28°C · Offline
  fallback · not live weather". Fixed in `RideService.startCompanions()` — it now also listens to
  the network provider for a coarse place and seeds `lastLat` / `lastLng` from the freshest saved
  location (GPS / network / passive / fused) without touching `gpsFix` or heading. Re-installed and
  re-checked: during a simulator ride the Outside tile showed "29°C · Open-Meteo · just now · sent
  to the dash". Also noted: updating the sideloaded APK dropped `MapsLayersAccessibilityService`
  from the enabled accessibility list (Android resets it on package update) and re-enabling it
  brought up the system "Accessibility button shortcut" dialog once; after OK both services are
  enabled again, `stay_on_while_plugged_in` is still 0, and there were no crashes or ANRs.

- **Guerrilla 450 flagship artwork (27 Dec, release APK rebuilt and re-installed)**: the Blue Hour
  motif is no longer a generic silhouette. `ThemeMotif.RIDER("Dusk Rider")` became
  `ThemeMotif.GUERRILLA("Guerrilla 450")` (enum ids, the 16-palette catalogue, the Blue Hour hex
  values and the Sweep / Stars / Orbit / Grotesk signature are unchanged; the blurb now reads
  "Twilight Blue — deep cobalt dusk, the Guerrilla 450 in profile with its headlamp lit").
  `DashRenderer.paintGuerrilla` + `drawGuerrilla450` + `drawBikeWheel` + `drawBikeCaliper` draw a
  detailed right-side illustration of the bike in an 800x501 reference space, scaled as one piece
  (0.31x, shifted to x 318-518 so the idle tagline stays clear) onto the gold-to-ice horizon:
  chunky tyres with tread blocks, Y-split alloys, drilled discs and gold calipers; tall round
  chrome mirror, handlebar, grip and lever, instrument pod and graphite headlamp cowl; round LED
  headlamp with gold-white lens, DRL ring and projector throwing a layered warm beam and halo;
  conventional forks with gaiters and a gold reflector, Twilight Blue front fender with gold
  pinline; deep Twilight Blue tank with gloss sweep, electric-blue swoosh, satin knee panel,
  filler cap and a crisp gold-outlined ROYAL ENFIELD badge (drawn 1.18x locally so both lines of
  lettering stay legible); stitched two-step saddle over a long Twilight Blue tail cowl with ice
  and gold pinstripes, sub-seat tail bodywork, tail tidy and lit tail lamp; GUERRILLA 450 side
  decal; bronze header into a brushed-steel muffler with gold clamp; finned engine with covers and
  bolts, radiator, swingarm, chain and monoshock. A soft cobalt rim-glow and tyre contact shadows
  separate the bodywork from the sky. The phone's `ui/ThemeArt.kt` GUERRILLA mark was rebuilt on
  the same reference coordinates so the 56 dp hero and 54 dp cards show the same bike (lamp beam,
  afterglow, tank badge, engine, muffler, wheels, mirror). Targeted render pass judged on the
  526x300 media and idle frames (media + idle sheets, 2x/4x/12x zoom crops) and on the phone
  hero/cards. Same pass: the bare `Canvas.save()/rotate()/scale()` blocks in the new art were
  converted to `withRotation`/`withScale` KTX helpers, so Android Lint is back to 0 issues. Local
  build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 178 tests in 19 suites, 0
  failures, Lint "No issues found."; debug APK 24,476,027 bytes SHA-256
  `5B91EFB4B73181E07AF80B08BD705A66572C70D4BE5C2892E32ECE95BD6DBC3C`; release APK 18,929,917 bytes
  SHA-256 `01F80E5FA80B4CD8B1690781B6D89FA15583AC2E82A83F66A6EE8F18375598A1`. Release check: 0 debug
  mentions in the release manifest, no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview`
  strings in the release dex; `Blue Hour` 1, `Guerrilla 450` 3, `Ton-Up` 1, `Twilight Blue` 1,
  `paintGuerrilla` 1, `drawGuerrilla450` 1, `drawBikeWheel` 1; `Dusk Rider` and `paintRider` 0;
  `Vesper` / `Aurora` / `Cobalt Dusk` 0; `PrivilegedService` 8,
  `MapsLayersAccessibilityService` 29, `AmbientWeather` 8, `UiPalette` 8, `ThemeArtKt` 37. On the
  phone (27 Dec, 14:04, release APK installed over USB): the Dash tab showed the new hero blurb and
  `MOTIF GUERRILLA 450` chip, the detailed bike in the 56 dp hero mark and on the Blue Hour card,
  with Porcelain Ice, Hornet Voltage and Ember Noir cards beside it; Android reset
  `MapsLayersAccessibilityService` out of the enabled accessibility list on the next app launch
  (same package-update behaviour as before) and it was restored over adb, so both services are
  enabled again; `stay_on_while_plugged_in` is still 0, no crashes or ANRs, and the app was left on
  the Dash tab. No K1G, stream, crop, weather or firmware-safety code changed.
- **Guerrilla 450 artwork: second fidelity pass + exhaust, radiator, seat and shock rework (28 Dec, release APK rebuilt and re-installed)**: after the first detailed pass the bike was retraced again against the official 800x501 press profile (`tb1.png`) and reworked where it still drifted. Every change is in `DashRenderer.drawGuerrilla450` (+ `drawBikeWheel`, `drawBikeCaliper`) and mirrored in the phone's Compose `ThemeMotif.GUERRILLA` mark in `ui/ThemeArt.kt`, which was rewritten on the same reference coordinates (small-size simplification only: fewer tread blocks and disc drills, badge and decal lettering kept as gold/ice bars). Exhaust: the thin muffler blade was replaced by a fat faceted brushed-steel canister traced from the profile — slanted rear end-cap facet (x 204-243, y 275-328), broad satin-to-shadow flank, raised bolted heat-shield plate, darker belly bevel with fold highlight, shouldered snout tapering into the header at (334,347); hanger bracket at the canister shoulder (311,306) and tip clamp bolt (330,358) replace the gold slash clamp, and the bronze header got a four-pass tone (9.6 body, 4.6 mid, 1.8 highlight), two weld clamp bands (x 430, 452) and the repainted heat-shield bracket. Radiator: lifted about 20 px and shortened — canted core x 513-540, y 232-289 at 12 deg (was y 250-334 at 11 deg) with a 15-fin grid, three vertical bars, brushed aluminium leading-edge tank, gold end rails and a silver filler cap peeking at (542,227) on the top tank. Rider seat: the saddle underside was lowered and thickened (330,224.8 at x 332-350) so the nose drops steeply into the tank seam, its leather gradient now ends at y 226; a black seat pan and a new dark airbox shoulder bridge the underside to the side panel, whose top edge was raised to y 217-229 under the saddle, closing the blue gap that made the seat look like it floated. Rear shock: confirmed inverted against the real bike and re-oriented to the true forward-raked "/" axis from the lower linkage (312,288) up to the subframe eye (352,254) (was (316,260) down to (349,286)); 8-loop spring around a visible damper body, piggyback reservoir canister at the lower left, top-eye and linkage bolts and the chrome frame pivot moved to (357,264.5); the dark inner-fender bay was reshaped so twilight sky shows through the frame triangle. Also landed in the same build: graphite Y-spoke wheels in three passes (front 89 r / 64 rim / 40 disc mid-radius with 13.2 band; rear 97 r / 72 rim / 39 disc with 11.4 band), drilled floating rotors with bobbins and carrier arms, graphite calipers with muted-gold pads (+27 deg front, -28 deg rear); airbox ribs, cylinder-head and cam cover blocks, twin downtubes with bolt; satin grey-blue tank-tail gradient stops, satin knee panel, dark under-seat tray, grey side insert and restrained 9.0/10.2 GUERRILLA 450 decal; fender nine-arc stack periwinkle to gold with matte rear flap; gaiter moved to (583.4,205)-(600.6,247) with five bellows; cooler mirror glass, tail lamp housing at x 124-148.5, front amber indicator removed; gold-ringed badge enlarged to x 447-526 with 10.8 lettering. The 16-theme catalogue, every palette hex, the Blue Hour signature (`SWEEP/STARS/ORBIT/GROTESK`, blurb unchanged) and every non-motif renderer are untouched. Off-device checks: `ThemeRenderTest` and `PhoneUiRenderTest` regenerated `bluehour.png`, `idle-bluehour.png` and the phone hero/card sheets, judged as reference-vs-render at 2x and at 10x-16x on the seat, shock, muffler and radiator; `ThemeArt.kt` stays ASCII-only. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 178 tests in 19 suites, 0 failures, 0 skipped, Lint "No issues found."; debug APK 24,501,315 bytes, SHA-256 `E6B865C86DB7C11707A20744B020C6563D52B731418BFD97C6B82F435C9E5424`; release APK 18,995,453 bytes, SHA-256 `30A8339A4BD0029E0CCD8C328B80FF082C0706371C70056EA8E47828BC7E79DF`. Release check: 0 debug mentions in the release manifest, no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the release dex; `Blue Hour` 1, `Guerrilla 450` 3, `Ton-Up` 1, `Twilight Blue` 1, `paintGuerrilla` 3, `drawGuerrilla450` 3, `drawBikeWheel` 4; `Dusk Rider` and `paintRider` 0; `Vesper` / `Aurora` / `Cobalt Dusk` 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 3881. On the phone (28 Dec 12:42-12:44, release APK installed over USB): both accessibility services stayed enabled after the package update, `stay_on_while_plugged_in` is 0, the Dash tab showed the Blue Hour hero with the updated blurb and `MOTIF GUERRILLA 450` chip and the reworked bike in the 56 dp hero mark and on the Blue Hour card beside Porcelain Ice, Hornet Voltage and Ember Noir; the phone's short screen timeout re-locks quickly, so the screenshot was taken right after PIN unlock and the app was left on the Dash tab with no crashes or ANRs. No K1G, stream, crop, weather or firmware-safety code changed.

- **Blue Hour photographic studio redesign (28 Dec, release APK rebuilt and re-installed)**: the flagship theme alone received a new art direction, with no changes to the other 15 themes, navigation, readouts, media/call precedence, crop, K1G packets, stream pacing or firmware-safety code. The hand-traced Guerrilla is retained as the fallback for the other GUERRILLA motifs, but Blue Hour now composites the real Twilight Blue motorcycle from the supplied official 800x501 product profile. `BlueHourStudioArt.kt` bundles a 106,580-byte WebP sprite (800x610 in the original reference coordinates): the white studio sweep and black/blue display plinth were removed locally, including negative spaces through the frame and wheels; the exact paint, badge, tyre texture, drilled rotors, engine, radiator, seat, shock and exhaust are photographic rather than approximated. A soft contact shadow and a short, blurred, fading floor reflection derived from the same cut-out sit below the tyres. On the dash the sprite is enlarged to 0.335 reference scale, positioned clear of the media card and the right rim, with a cool sculpting key, two faint afterglow gestures, quiet studio shafts, a warm relit LED/DRL practical and beam, a subtle tail ember and a fine gold-to-ice floor seam. Blue Hour's sky is now deeper midnight cobalt (`bgTop 07162E`, `bgMid 061227`, `bgBottom 01030A`, `glow 123D74`, `glow2 151B44`), with the key moved to `(430,88) r280` and the second pool to `(70,270) r300`; its name, blurb, ink/accent colours, SWEEP/STARS/ORBIT/GROTESK signature and 16-theme catalogue order are unchanged. The Compose phone backdrop and Blue Hour card scene mirror that midnight cyclorama, warm floor and restrained vignette. The photographic mark uses high-quality sampling in both places, and the Blue Hour-only phone artwork grows from 56 to 64 dp in the selected hero and from 54 to 72 dp on its theme card; the selection badge and two-line blurb remain clear. The other palettes continue through the original vector/card paths. The intentional palette-coordinate updates are pinned in `ThemesTest`; `ThemeRenderTest` and `PhoneUiRenderTest` regenerated the real 526x300 media/idle frames and phone sheet, which were reviewed at target size and then on the attached phone. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 178 tests in 19 suites, 0 failures, 0 errors, 0 skipped, Lint "No issues found."; debug APK 24,649,155 bytes, SHA-256 `17DAB628F23091319C8826C48284E7209905AA78F5C3F5FEAA488A85AA7C2C13`; release APK 19,142,909 bytes, SHA-256 `ECB47C5C5939886F0FBF1E9B26C89020352D3847344B24C7875E52E289F05E86`. Release check: 0 debug mentions in the manifest and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; `Blue Hour` 2, `Guerrilla 450` 3, `Twilight Blue` 1, `paintGuerrilla` 3, `drawGuerrilla450` 3, `drawBikeWheel` 4; retired names remain 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 713, `ThemeArtKt` 3910. On the attached phone at 13:04 the release installed successfully over USB; the Dash tab showed the new photographic hero and enlarged Blue Hour card art with no overlap or clipping, both accessibility services remained enabled, `stay_on_while_plugged_in` remained 0, and the app was left on Dash.

- **Blue Hour Midnight Atelier scene replacement (28 Dec, release APK rebuilt and re-installed)**: responding to the feedback that the first photographic pass still felt like the old background, Blue Hour now bypasses the generic theme decoration path entirely. The horizon sweep, stars, orbit rings, speed-line strata and broad coloured glow are gone from the actual scene; the phone's Blue Hour chips now truthfully read `Scene Atelier`, `Atmosphere Haze` and `Floor Reflective` instead of describing the retired treatment. A dedicated 1052x600 cyclorama backdrop supplies ink-black negative fill behind the clock and media card, one soft overhead shaft, cool atmospheric haze, an optical vignette and a dark reflective floor with overlapping cool/warm light pools. `DashRenderer.paintSky` takes this dedicated path only for `bluehour`, and `paintHome` skips `paintHorizon` / `paintRings` for it; every other palette follows the original renderer unchanged. The real Guerrilla cut-out remains mechanically untouched, but its sprite now has a faint directional rear rim, stronger photographic contact and a subtle 76 px fading floor reflection. Following the headlamp review, the hard triangular throw and synthetic oval lens were removed completely: the real lens now carries only compact warm optical bloom and a faint floor spill, with its photographed protective grille reinforced by a strong central bar and quiet upper/lower guards at output resolution. The small tail ember is the only other practical light, so the motorcycle emerges from darkness rather than sitting over a decorated dashboard. The Compose phone backdrop uses the same negative-space direction, and the Blue Hour hero/card draw the exact same cyclorama asset before the high-quality photographic mark; the enlarged 64/72 dp artwork and two-line blurb remain clear. The intentional visual change is isolated to Blue Hour: no other theme, navigation/readout layout, media/call precedence, crop, K1G packet, stream pacing or firmware-safety code changed. `ThemeRenderTest` and `PhoneUiRenderTest` regenerated the 526x300 media/idle frames and the phone sheet for target-size review. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 178 tests in 19 suites, 0 failures, 0 errors, 0 skipped, Lint "No issues found."; debug APK 24,693,103 bytes, SHA-256 `89032749F8D427FE7F3ABDBEB484C51429599E829B48BB2F29FE7A84EED88007`; release APK 19,192,061 bytes, SHA-256 `8F9214A7CF98F8D70682F6DB19F51D9DD2ECFEE23D7F907E5B4A2A4BCA23AF31`. Release check: 0 debug mentions in the manifest and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; `Blue Hour` 3, `Guerrilla 450` 3, `Twilight Blue` 1, `paintGuerrilla` 3, `drawGuerrilla450` 3, `drawBikeWheel` 4; retired names remain 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 3913. On the attached phone at 13:27 the release installed successfully over USB; the Dash tab showed the new atelier hero and card with no text/art overlap, the updated scene chips, and unchanged neighbouring palettes. Both accessibility services remained enabled, `stay_on_while_plugged_in` remained 0, and the app was left on Dash.

- **Blue Hour real-PNG photographic integration grade (28 Dec, release APK rebuilt and re-installed)**: the official `tb1.png` remains the only motorcycle source—no vector substitute, generated bike or replacement component artwork. This pass makes that real photograph and the Midnight Atelier read as one captured scene. Semi-transparent edge pixels are decontaminated from the original white matte; a neutral cinematic luminance grade gently lowers the black point, slightly desaturates and cools only the deepest shadows while preserving the Twilight Blue tank, badge and metal highlights. A directional, neutral-cool rear rim replaces the stronger blue halo. Broad floor shadows are supplemented by tight ambient-occlusion contact patches beneath both tyres. The 76 px satin reflection now uses three zones with progressive blur (0.65 / 1.8 / 3.8 px) and a smooth alpha falloff instead of a uniform flipped-image blur. The headlamp remains the real grille-covered lens with compact warm bloom and faint floor spill only—no visible cone, synthetic oval or cartoon throw. The background receives only a small cool separation/haze refinement, keeping negative fill behind the clock and media card. The same integrated sprite and cyclorama are used on the 526x300 dash and in the Compose phone hero/card, so their lighting and materials match. Target-size media/idle frames, the phone sheet, a subject/background composite and a 3x edge/reflection crop were reviewed; the neighbouring 15 palettes are unchanged. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 178 tests in 19 suites, 0 failures, 0 errors, 0 skipped, Lint "No issues found."; debug APK 24,690,535 bytes, SHA-256 `65CB72FCC49DD37153E3810B35D80B1E137E5C85885ADD15BC56769987800F9A`; release APK 19,175,677 bytes, SHA-256 `5F2A0FA2070BEB91B5B084D815F832AA52E879244CFE3963FC6DE8DBB965011F`. Release check: 0 debug mentions in the manifest and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; `Blue Hour` 3, `Guerrilla 450` 3, `Twilight Blue` 1, `paintGuerrilla` 3, `drawGuerrilla450` 3, `drawBikeWheel` 4; retired names remain 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 3913. On the attached phone at 13:39 the release installed successfully over USB; the Dash tab showed the integrated real-PNG hero and card with no edge fringe, text/art overlap or clipping. Both accessibility services remained enabled, `stay_on_while_plugged_in` remained 0, no crash or ANR appeared, and the app was left on Dash. No other theme, navigation/readout layout, media/call precedence, crop, K1G packet, stream pacing or firmware-safety code changed.

- **Roadworthy and Efficient programme, Stages 1–5 (28 Dec, release APK rebuilt and re-installed)**: a performance-first pass recorded in `PERF.md` and a real-ride validation checklist in `RIDE_CHECKLIST.md`. (1) Baseline captured on the attached phone (documented as short adb spot checks, not battery or real-ride proof). (2) Blue Hour artwork cleanup: the Base64-embedded sprite/chunk payload described in the photographic bullets above was removed and replaced by two lazy, streamed classpath WebP resources (`bluehour_studio.webp` 131,226 bytes, `bluehour_atelier_backdrop.webp` 5,592 bytes; same 4,476,800-byte decoded pair, APIs and rendered sheets unchanged), eliminating roughly 364,848 retained Base64 chars plus chunk objects and shrinking the release APK by 43,062 bytes; three tiny Blue Hour radial shaders are cached per renderer/accent. (3) Lightweight Ride Health: fixed-size pure cores track map expectations from existing takeover/zoom/compass callbacks, verify genuinely new ImageReader frame timestamps, keep guidance freshness outside `NavInfo` equality using existing notification/GPS callbacks, and render explicit `LINK_DOWN`, `MAP_STALE`, `GUIDANCE_STALE` and `UPDATING` safety states; stale turn/road/ETA values are suppressed in both video and native route-card fields while calls and toasts keep precedence. (4) Conservative event-driven recovery: only valid key/frame decode acknowledgements (`09 06 55` / `09 04 55`) arm and refresh the existing 6 s watchdog; generic RX no longer does; reconnect backoff is `0, 1, 2, 4, 8 s` capped at 8 s and resets only on accepted decode evidence while projecting. No new packet types, pollers, threads or services were added. (5) Full/City/Minimal presentation presets in the existing settings: Full stays pixel-identical; home-only City draws a plain sky gradient with clock/date/media/status; home-only Minimal draws flat `bgBottom` plus the clock; maps, navigation, turn overlays, safety states, call pill and toast are pixel-identical across modes. The existing dash/Maps day-night sync was left unchanged and no second automatic theme system, sensor, timer, database or artwork was added. No changes were made to `K1g.kt`, `DashMessages.kt`, `TxPacing.kt`, `RtpSender.kt`, `DashEncoder.kt`, `VideoRtp.kt`, `PrivilegedService.java`, the 526x300 H.264 stream, 6 fps ceiling, crop, theme catalogue or the other 15 palettes. Final build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 249 tests in 27 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 24,535,453 bytes, SHA-256 `1270087E2DCEC73F9887B3C48086F0493CCC6ABEC3EF59558B91982F32894FC8`; release APK 19,165,383 bytes, SHA-256 `5A6EFC60DC191C31A555C622294115EE1B1FF25D8D848056D3E182B6E451B2A6`. Release check: 0 debug mentions in the release manifest, no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; retired names remain 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 3913. All 64 pre-change theme/safety render sheets stayed byte-identical; new `mode-sheet.png` and `safety-sheet.png` were reviewed at glass size. On the attached phone at 15:01–15:15 the release installed successfully; Full/City/Minimal were switched through their actual UI bounds, the simulator ran to `LIVE` at 6 fps and stopped cleanly, and the app was left on the Dash tab with Blue Hour and Full selected (the earlier Acid Bloom/City state found during the check was corrected and re-verified by screenshot). Both accessibility services remained enabled, `stay_on_while_plugged_in` is 0, Android night mode was restored to the owner's normal dark-mode default (`cmd uimode night yes`) after testing, no crash/ANR appeared, and `/sdcard` temp files were removed. Short warm phone measurements are recorded in `PERF.md`; they are not directly comparable to the Stage 1 baseline because the baseline reported almost no EGL/graphics allocation, so no PSS/CPU win is claimed. Real-bike validation of decode-ack cadence, stale-map/guidance behaviour, calls near a manoeuvre, thermal/battery and the existing day/night sync is still required before adding another theme. The Base64-embedded artwork wording in the earlier photographic bullets above is superseded by the streamed classpath WebP resources described here.

- **Blue Hour bike placement tune (28 Dec, release APK rebuilt and re-installed)**: on the Dash Preview (the same 526x300 home frame streamed to the bike) the Blue Hour motorcycle sat too close to the right rim. `BlueHourStudioLayout` in `DashRenderer.kt` now draws the unchanged photographic sprite at `(278.0, 96.35)` with scale `0.316` instead of `(277.0, 88.0)` with `0.335` - about 5.7% smaller, moving the opaque bike bounds from roughly x=306.5..519.9 to x=305.8..507.1. That leaves about 18.9 px at the right rim while the tail still clears the media card by about 3.8 px. The lamp bloom/core, grille bars, floor pool and tail ember are derived from the same transform and scaled by `0.316/0.335`, so all existing studio lighting and the baked reflection stay locked to the bike; the cyclorama, palette, blurb, Compose hero/card marks, media card, clock, status row, crop, stream pacing and the other 15 palettes are unchanged. `BlueHourStudioLayoutTest` pins the mapping, clearances and effect anchors. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed - 252 tests in 28 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 24,539,289 bytes, SHA-256 `D4E8DF7558698317FAC4950C06D6AB817F0C6E1A818CBD496BE368413D6B5419`; release APK 19,165,383 bytes, SHA-256 `6750E526F777AA816CB338B8CD5328FE6496B5B88B7EAF760F867F5B11A63392`. Release check: 0 debug manifest mentions, no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; retired names remain 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 3913. On the attached phone at 15:27-15:30 the release installed over USB; the Ride tab's Dash Preview and the Dash tab's home frame showed the smaller, left-shifted bike with clear space at the right rim and no overlap with the clock, media card or status row, the Blue Hour hero/card stayed intact, and Full remained selected under Home detail. Both accessibility services remained enabled, `stay_on_while_plugged_in` is 0, Android night mode is the owner's default, no crash/ANR appeared, and `/sdcard` temp files were removed; the app was left on the Dash tab with Blue Hour and Full selected.

- **Matched-colour Guerrilla bike studios and re-layered home modes (28 Dec, release APK rebuilt and installed; superseded by the card-preview and optimization builds below)**: the ten Guerrilla 450 colours other than Blue Hour now each show the real motorcycle in that finish in a bespoke studio in Full, and the three home modes are re-layered for them only. **Scope guard respected**: Blue Hour's source path, shaders, layout and two WebP assets are untouched (byte sizes 131,226 and 5,592 confirmed unchanged), and all five Heritage themes and all six legacy semantics are pixel-unchanged (`blueHourAndHeritageKeepLegacyModeSemantics`). **Assets**: 20 new WebP classpath resources (1,398,674 bytes total) — for each of `cobaltcrest`, `waspseason`, `playanoir`, `gildedember`, `quicksilver`, `bronzepatina`, `ashfall`, `acidcanopy`, `scarletapex`, `apexnoir`: a 1052x600 stage (`{id}_stage.webp`, 27,402–38,238 bytes) and an 800x610 RGBA sprite (`{id}_studio.webp`, 96,876–111,234 bytes). Nine sprites come from the official 800x501 product shots with the display plinth removed by palette-specific ring/disc/connector flood, grey-theme ring arcs trimmed, shadow taper cleaned, colour bled into the transparent margin and alpha feathered 0.35 px; Gold Dip uses the clean 1920x1080 studio render with the H/D/A/S wordmark and baked floor shadow removed, wheel rims fitted and the bike aligned to the same 800x501 framing. Each stage is procedurally lit for its palette (porcelain cobalt fluted glass; amber/violet hornet beam; ember furnace halo; burgundy molten-gold ribbon; brushed graphite porthole; patina teal vault with patina confined behind the bike; moss/ash mist; teal acid-lime slash with contours; graphite/red race sweep; graphite ECG pulse wall). Each sprite adds a palette-tinted rim, studio shadow, tight AO under both tyre contacts, a 76 px progressively blurred satin reflection and a gentle midtone lift; bike pixels keep straight alpha from the product shots (no white-matte unmix), and the plinth ring is absent from every cutout. **Render/UI**: new `ThemeStudioArt.kt` exposes a synchronized single-entry lazy cache keyed by theme id — only the active theme's pair is decoded (4,476,800 bytes), the previous pair is released on switch, no collections or encoded payloads are retained, and `DashRenderer.paintThemeStudio` draws the stage at 0..526x0..300 plus the sprite at `(278, 96.35)` scale `0.316` (same placement contract as Blue Hour) using the existing scratch rects/paint. In `DashRenderer.paintHome`, for those ten ids only: FULL = studio (or wallpaper override) + full info layer; CITY = previous FULL sky (`paintSky` + `paintHorizon` + `paintRings`, wallpaper ignored) + full info layer; MINIMAL = previous CITY (`paintSkyGradient` only) + full info layer including clock, date, media-or-idle hint and status. Blue Hour and Heritage keep their previous Full/City/Minimal code paths verbatim (this supersedes the Stage 5 mode description for the ten studio themes only). `AppSettings.DashMode` labels/order/parsing are unchanged, with blurbs updated to describe the re-layering. Compose `ThemeArt`/`MainActivity`: the active-theme hero and selected card draw the studio stage cover-cropped and the real studio sprite as the mark (64/72 dp, same geometry as Blue Hour), chips read `Scene Studio`, `Atmosphere Haze`, `Floor Reflective` for the ten; the cards beyond the selected one stayed generic in that first pass so the single-entry cache never thrashed (superseded by the card-preview fix in the next change-log entry: every one of the ten Guerrilla cards now shows its own baked studio preview; Blue Hour's card keeps its Atelier and the five Heritage cards stay generic). **Tests/sheets**: `DashModeRenderTest` migrated its legacy assertions to Blue Hour + Heritage and added studio re-layer and full-info-layer tests for all ten; new `ThemeStudioArtTest` pins the exact asset bytes, dimensions, lazy single-entry eviction, zero retained payloads and that all ten themes render distinct deterministic frames while Blue Hour and a Heritage theme stay pixel-identical after cycling; 29 suites / 263 tests all pass. Off-device review: `mode-sheet-{id}.png` for all ten themes, 16 `phone-{id}.png` sheets, and the full 526x300 frame sheets were inspected at target size — bike clears the media card and right rim, clock/media/status text stays legible, studio art matches the paint, and Blue Hour/Heritage sheets are unchanged. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 263 tests in 29 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 25,361,009 bytes, SHA-256 `CF463F483035381F32D5CF7EF642133554B1CF2B372F5725B070E9B1AC4DA9C7`; release APK 20,567,349 bytes, SHA-256 `DE656B8C1513BC0B1C033D42EC4ABBE5DF335459F333F9CD8F712F90218BCAA7`. Release check: 0 debug mentions in the manifest and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in the dex; `Blue Hour` 5, `Guerrilla 450` 3, `Ton-Up` 1, `Twilight Blue` 1, `paintGuerrilla` 3, `drawGuerrilla450` 3, `drawBikeWheel` 4; retired names 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 698, `ThemeArtKt` 3933. **Phone install/verification is pending**: the phone was not enumerated on USB during this pass (`adb devices` empty; only Bluetooth PAN entries present), so the new release has not yet been installed or screenshotted on the handset and the phone was left exactly as previously (owner defaults: Dash tab, Blue Hour, Full, dark mode, both accessibility services on, `stay_on_while_plugged_in` 0, no `/sdcard` temp files). No K1G, stream, encoder, crop, pacing, firmware-safety, service or manifest code changed.

- **Guerrilla theme cards always show their studio bike + dead-art cleanup (28 Dec, release APK rebuilt and installed)**: the owner reported that a Guerrilla theme card only showed its real bike after being tapped, while unselected cards showed the old generic sky and traced vector motif. Root cause: `ThemeCard` gated the studio on `selected &&` (Blue Hour's card always showed its Atelier because its branch ignored the flag), so tapping a card swapped artwork style. Fix: every one of the ten studio cards now draws a compact baked 448x448 preview (`{id}_card.webp`, opaque RGB WebP, 6,600–9,382 bytes each, 81,378 bytes total; 10 new resources) composed offline from the same lit stage and real bike sprite in the card proportions (square stage cover-crop at 0.72 x-bias, sprite premultiplied-alpha downscale at the 72 dp mark position). `ThemeStudioCardArt` lazily decodes each preview once and keeps all ten (802,816 bytes each = 8,028,160 bytes; 7.66 MiB) — far below decoding ten full studio pairs (42.7 MiB) or an LRU that would re-decode on scroll. No separate motif draw happens on studio cards; `ThemeCard` resolves the preview inside `drawWithCache` so steady-state draws only `drawImage` + the existing scrim; hero and dash still use the single-entry full pair (`ThemeStudioArt`), and Blue Hour / all five Heritage cards keep their exact previous paths. Labels fixed to match the art: hero chips for the ten now read `Mark Studio bike`, `Scene Studio`, `Atmosphere Haze`, `Floor Reflective`; card tags read `STUDIO` (Blue Hour's `MOTIF GUERRILLA 450` / Heritage names untouched). Scope guard: Blue Hour's source path, shaders, layout and both WebP files are byte-unchanged (131,226 B and 5,592 B). Internal cleanup in the same pass: removed the now-unreachable traced Guerrilla vector art (~2,300 lines: `DashRenderer.paintGuerrilla`, `drawGuerrilla450`, `drawBikeWheel`, `drawBikeCaliper`, `trailStratum`, the `ThemeMotif.GUERRILLA` branch in `ui/ThemeArt.drawMotifMark`, plus unused imports — `DashRenderer.kt` 188 KB→97 KB, `ThemeArt.kt` 100 KB→33 KB, release `ThemeArtKt` refs 3933→161), removed the `studioScene` flag so studio themes can never fall back to the traced motif by a caller mistake, aliased duplicated photo-anchor constants to `BlueHourStudioLayout`, removed a duplicate paint alpha write, fixed the `DashMode` blurbs to say "the ten studio colours" vs Blue Hour/Heritage, and corrected the Themes subtitle. Tests: dropped 20 brittle encoder-byte pins, tautologies, a duplicated supports test and a bogus Full-vs-Minimal pixel comparison in `DashModeRenderTest`/`ThemeStudioArtTest` (now a 1.6 MB total budget + dimension/alpha checks, all six non-studio themes checked for invariance); added `ThemeStudioCardArtTest` (size budget ≤120 KB, 448x448 opaque decode, 802,816 B allocation, cached reuse, rejected ids) and `ThemeCardStudioRenderTest` (renders a studio card unselected vs selected and asserts 0 differing pixels in the interior away from border/badge — fails under the old bug). Off-device review: `phone-{id}.png` sheets show every unselected studio card with its own bike studio (e.g. Hornet Voltage beside Porcelain Ice, Relic Bronze beside Liquid Chrome), hero/card text clear; card-preview mock sheets reviewed at 412 dp and 360 dp card aspects. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 267 tests in 31 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 25,361,889 bytes, SHA-256 `35CDF4DBB61A863B7250E9813B35AF549B5F3F087DF4EC204CC2AEDE2C61CC04`; release APK 20,519,265 bytes, SHA-256 `ABAAE008D8F03D5809D433A4BDB74BEE94483153C22674885968B985B633B3F1`. Release check: 0 debug mentions in manifest and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in dex; retired names 0; `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319, `AmbientWeather` 279, `UiPalette` 694, `ThemeArtKt` 161, `paintGuerrilla` 0, `drawGuerrilla450` 0, `drawBikeWheel` 0. 32 resources total 1,616,870 bytes (Blue Hour pair 136,818 bytes unchanged + 20 studio files 1,398,674 bytes + 10 card previews 81,378 bytes). On the phone: release installed over USB; both TailGunner services remained enabled, `stay_on_while_plugged_in` 0, night mode `yes`; the handset re-locked on its short timeout before the on-device screenshot walk-through, so visual confirmation on the phone is pending an owner unlock (phone left untouched in its prior owner-default state). No K1G, stream, encoder, crop, pacing, firmware-safety, service or manifest code changed.

- **Maps hand-off anti-flicker fix (28 Dec, release APK rebuilt; phone install/verification pending USB)**: fixed the phone and dash flipping back and forth between Google Maps and the app around a Maps hand-off. Root causes: (1) `takeOver` trusted `moveTask` without checking whether the task actually reached the hidden display; it still set `mapsOnDash = true`, so the 5-second task check dropped it to the home screen, the monitor retried, and every retry called `launchMaps(0)` — pulling Maps to the phone's foreground — before failing again every ~6 s; (2) `onNotificationRemoved` cleared navigation the instant Maps dropped/re-posted its guidance notification, so `syncMaps` handed Maps back and then re-took it. `RideService.kt` now confirms every move in the task list (`moveMapsTask` polls for up to 1.5 s and logs `am display move-stack` refusals), only marks `mapsOnDash` after the task is seen on the hidden display, resets backoff on success, and on failure drops to the theme home and retries once after 5 s then stops until the next navigation session or **Project Maps now** (manual request resets the counter). Guidance loss is debounced by 2.5 s (`MapsHandoff.NAV_LOSS_GRACE_MS`) before `giveBack`, which also verifies its own move with one quick retry; the manual-return latch no longer resets on a notification blip. New pure `MapsHandoff` object + `MapsHandoffTest` (3 tests) cover the grace boundary, bounded retry policy and move-error parsing. `PrivilegedService.mapsTask()` now reads `displayId` from the same line as the task when present and ignores tasks whose display is unknown. No new services, threads, packets, permissions or firmware writes; K1G, video, crop, themes and UI are untouched. Local build: `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed — 270 tests in 32 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 25,361,889 bytes, SHA-256 `DD4B39514173E5B5FCC7F962C1F5B5FEDAEDBDB629E4FE84D5B762D6892C571A`; release APK 20,519,265 bytes, SHA-256 `C4AE553D7618A99CB16AEB4A92F770B84651CB2AA1DFE23535D6FC7E2FECE52E`. The phone was not attached on USB during this pass; the fix was installed later with the optimization build below and ran cleanly, but a real navigation start/end has not yet been exercised, so on the next ride capture `adb logcat -s RideService TailGunnerPrivileged` to confirm `Google Maps task … moved to hidden display …` appears once and `maps hand-off:` has no failures.

- **Optimization pass: off-thread art decoding, hidden-state RAM release and a lighter Maps watch (28 Dec, release APK rebuilt, installed and checked on the phone)**: an independent read-only runtime-cost audit of the studio-art and Maps hand-off passes confirmed the steady-state paths are lean (two cached drawBitmap calls per Full frame using scratch rects, no per-frame allocations or decodes, lock-free volatile cache lookups, event-driven notification listener, bounded hand-off loops) and flagged three real costs, all fixed here. (1) Compose no longer decodes artwork on the UI thread: ActiveThemeHero and ThemeCard use produceState + withContext(Dispatchers.IO) and draw only already-decoded art via ThemeStudioArt.peek / ThemeStudioCardArt.peek; the cheap palette scene fills the hero/card for the first frame or two until the background load completes (then instant from cache). No new thread pool, service or timer was added. (2) ThemeStudioCardArt.release() clears the ten decoded 448x448 card previews (8,028,160 B / 7.66 MiB) on Activity ON_STOP, so they do not sit in RAM while Maps or the dash is in front; cards reload lazily off-thread on return, and the regression test preloads the preview so the selected/unselected pixel-identity guard still exercises the studio card. Foreground Dash-tab worst case stays bounded at about 16.2 MiB artwork RAM (transient about 20.5 MiB while switching studio themes); ARGB_8888 is kept deliberately to avoid RGB_565 banding on dark gradients. (3) The steady Maps task watchdog now rereads the task list every 30 s (MapsHandoff.TASK_CHECK_INTERVAL_MS) instead of every 5 s, cutting am stack list process spawns during projection from 12/min to 2/min; notification loss still hands back within the 2.5 s grace, stale maps are still flagged by the 2 s frame watchdog, and hand-off verification/backoff still runs only at hand-over events. Cleanup in the same pass: removed the ten unreachable studio vector motif branches from ui/ThemeArt.drawMotifMark (~7 KB; the dash renderer keeps them for City mode), dropped unused locals, removed the test-only ThemeStudioCardArt.supports wrapper, corrected stale comments and the PERF resource totals, and switched the PERF Maps heading to a section. Verified: 32 WebP resources stored as-is in the APK (1,616,870 B total, 30 new = 1,480,052 B; no PNG fallbacks, Base64 or unused assets), no new SharedPreferences keys, databases, files, services, timers or runtime image generation; release dex/manifest checks show 0 debug gates/retired names and paintGuerrilla/drawGuerrilla450/drawBikeWheel 0. Local build: testDebugUnitTest assembleDebug assembleRelease lintDebug passed - 271 tests in 32 suites, 0 failures/errors/skips, Lint with no issues; debug APK 25,361,889 B, SHA-256 FF96A9D487060EECC9DC709C41BE6208310A39954352284696892F3EEA6DC281; release APK 20,519,265 B, SHA-256 E144E396C531775A9C4F3395459045341708D4004566802D65AFE8142B4A1C23. Regenerated sheets (mode-sheet-* and phone-*) reviewed. On the attached phone at 20:06–20:09 the release installed over USB (`lastUpdateTime=2026-12-28 20:06:30`, process stable since 20:06:31, crash buffer empty); the Dash tab showed all eleven Guerrilla cards — Blue Hour plus all ten matched-bike studios, selected and unselected — with their bikes, Heritage cards unchanged, and the Acid Bloom hero chips reading `MARK STUDIO BIKE`, `SCENE STUDIO`, `ATMOSPHERE HAZE`, `FLOOR REFLECTIVE`, `TYPE BLACK`. Home detail was already Full; the app was switched back to Blue Hour (hero chips `MOTIF GUERRILLA 450`, `SCENE ATELIER`, `ATMOSPHERE HAZE`, `FLOOR REFLECTIVE`, `TYPE GROTESK`). Warm idle spot checks on this release: Dash/Acid Bloom foreground PSS 127,792 KiB (RSS 239,996 KiB, graphics 35,044 KiB), battery 34.0 °C, thermal status 0; Blue Hour selected PSS 115,423 KiB, CPU samples 0.0/1.0/0.0/0.0%; after HOME (ON_STOP) PSS fell to 74,616 KiB with graphics 1,972 KiB, and returning to the app showed PSS 81,280 KiB with graphics 9,152 KiB as the visible art loaded again. These are short warm spot checks, not a controlled benchmark or a ride; the Maps hand-off fix is installed but still needs a real navigation start/end log check. Device left on the Dash tab with Blue Hour and Full selected, night mode yes, `stay_on_while_plugged_in=0`, MapsLayers accessibility service and Dash notification listener enabled, and `/sdcard` temp files removed.

- **Relic Bronze studio rework: final Relic Monolith key art (28 Dec, release APK rebuilt, installed and checked on the phone)**: the owner asked for the Relic Bronze (`bronzepatina`, Peix Bronze) studio to match the bike's bronze aesthetic; after rejected directions (teal/verdigris vault, warm bronze arch, cast-bronze plate wall with near-white stripes, and masked hero-relight passes that over-warmed the paint) the owner chose the plain **Relic Monolith** key art. Final `bronzepatina` studio only: 1052x600 stage `bronzepatina_stage.webp` (57,318 B) — deep umber night with a cool verdigris drift far left and warm bronze haze and glow behind three monumental tilted bronze stelae, a stepped ziggurat crown and bright chamfer on the hero stele, hammered-metal fbm texture, chiselled art-deco engravings (diamond crests, collar bands, stepped chevrons, flutes, rails) with dark cuts, warm lower-right lips and a trace of verdigris in the grooves, dusty shafts, ground mist swallowing the bases, bronze motes, and a polished dark stone floor with bronze pool, hot sheen, quiet verdigris glint and reflected light columns; negative fill keeps the clock, media and status zones dark. No circular medallion, no stripes, no plate wall. The 800x610 sprite `bronzepatina_studio.webp` (103,132 B) is the normal studio sprite the monolith previews used (warm rim (246,190,118) at 0.25, warm reflection tint (230,168,96), 1.07 midtone lift, light tungsten gain (1.045, 0.995, 0.925)); no hero grade and no new geometry. `bronzepatina_card.webp` was re-baked from stage + sprite at 10,620 B (448x448). Only these three classpath resources changed — the other nine studio themes, Blue Hour's pair, all Heritage themes, `Themes.kt` palettes, all Kotlin/Java code, services and manifests are untouched. Resources now 32 WebP files / 1,644,638 B; ten card previews total 84,174 B (budget 120,000 B). Off-device review at 526x300 and phone width (`mock-guide-bronzepatina.png`, card preview, `mode-sheet-bronzepatina.png`, `phone-bronzepatina.png`) shows the bronze bike standing against the lit stelae, clock/date/media/status legible, City and Minimal unchanged, adjacent cards unchanged. Local build (`testDebugUnitTest assembleDebug assembleRelease lintDebug`): 271 tests in 32 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 25,419,285 B, SHA-256 `E5DA3A8A75183E0F754EAF7D250B016CDF6CB825260196277667F54BFAE0CCAE`; release APK 20,547,037 B, SHA-256 `958BB09D6F02E6B50C8611026137C4EA5C770FE56B4E5F67923C52E64F631641`. On the attached phone at 21:07 the release installed over USB (`lastUpdateTime=2026-12-28 21:07:31`, process stable, no crash); launching MainActivity showed the Ride tab's Dash Preview with the new Relic Bronze monolith stage and the plain Peix Bronze bike behind the 21:08 clock, the current media card and the `Ready to connect` / 90% status row, with the stelae and floor reflection reading cleanly at round-dash size. The Dash tab was opened for a card screenshot but the phone's short display timeout locked the screen first, so the re-baked Relic Bronze card was confirmed off-device in `phone-bronzepatina.png` and `bronzepatina_card.webp` rather than on the handset. Device state checked after install: night mode yes, `stay_on_while_plugged_in=0`, MapsLayers accessibility service and Dash notification listener still enabled, no `/sdcard/gd_*` temp files; owner preferences were not reset (Relic Bronze was already the selected theme). No K1G, stream, encoder, crop, pacing, firmware-safety, service or manifest code changed.

- **Phone UX polish pass: bespoke studio chrome (28 Dec, release APK rebuilt, installed and checked on the phone)**: a design-led pass over the phone shell only; the dash renderer, stream, K1G, crop, pacing, themes, templates, assets, services and manifests are untouched. (1) New `ui/StudioGlyphs.kt`: four bespoke 22 dp Canvas line glyphs for the bottom tabs - a winding road for Ride, a Tripper dial sweep for Dash, paired notes for Media and three faders for Setup - replacing the mismatched Play/Star/Phone/Gear icons, plus a 38 dp glass `BrandMark` dial tile in the header. (2) Header: emblem + title block + animated glass status pill (`animateColorAsState`, 220 ms on state change only), tighter spacing and ellipsis guards on narrow screens. (3) Bottom bar: gradient glass capsule with active accent-tinted pill, animated icon/label/indicator colours (180 ms on selection only), and `selectable` + merged semantics with `Role.Tab` for TalkBack and keyboard/switch access. (4) Buttons and chips: `PrimaryButton` and `GhostButton` get a 90 ms press-scale, a machined 1 dp top highlight and soft accent shadow / glass fill; `Chip` gets a 42 dp minimum touch height, 14 dp corners and animated selection colours (160 ms); `ThemeCard` animates its selected border (180 ms). (5) Dash preview: `RoundDash` now has a soft cached accent halo (`drawWithCache`, no per-frame rebuild) and a machined glass rim with a top sheen; the Ride status line gains a small live-state dot. (6) Dash tab hero eyebrow shortened to `ON THE DASH ? GUERRILLA 450` (Heritage keeps its collection name) so it stays on one line, and toasts get a tinted icon disc. All motion is finite and user-triggered (no infinite loops, blinking or idle animation); no new dependencies, fonts, images, threads, timers, services, permissions, preferences or files. New `PhoneChromeRenderTest` (2 tests) verifies tab selection/semantics via Compose test APIs and renders full Ride chrome review sheets (`chrome-ride-{bluehour,bronzepatina,cobaltcrest}.png`). Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: 273 tests in 33 suites, 0 failures/errors/skips, Lint "No issues found."; debug APK 26,585,147 B, SHA-256 `A42EED2E3D5B18460C8516812E956EEF6D17B5BA55100FDE3CB32768FDAEB685`; release APK 20,579,805 B, SHA-256 `7A14F65DAB10EA875AD3C5CC7FB84D339644241A2D11A0F82C63D5DDB4478A24`. Resources unchanged: 32 WebP files / 1,644,638 B. Release gate hunts: debug test hooks 0, `paintGuerrilla` / `drawGuerrilla450` / `drawBikeWheel` 0. On the attached phone at 21:21 the release installed over USB (`lastUpdateTime=2026-12-28 21:21:23`, process stable, no crash) and was checked visually on all four tabs: Ride (new header emblem, glass-rim Dash preview showing the live Relic Bronze monolith bike, start/setup buttons, custom road/dial/note/fader tabs), Dash (one-line hero eyebrow, emblem, selected Relic Bronze card and studio cards), Media and Setup (new chip touch heights and animated fills, everything legible). Warm spot check on Dash/Relic Bronze: PSS 114,221 KiB, RSS 234,856 KiB, graphics 34,100 KiB, battery 36.0 C - in line with the earlier 115-128 MB idle range; no new allocations or background work were added, so the existing steady-state figures still apply. Phone left on the Dash tab with the owner's current Relic Bronze selection (Full), night mode yes, `stay_on_while_plugged_in=0`, MapsLayers accessibility and Dash notification listener enabled, no `/sdcard/gd_*` temp files.

- **Dashboard layout fixes: centred idle hint and clipped preview rim (28 Dec, release APK rebuilt and installed)**: the owner spotted the idle `Ready when you are` hint sitting off-centre and the new glass preview rim spilling onto the Wallpaper card's helper text. Root causes: (1) `DashRenderer.paintHome` still carried the old Blue Hour offset (`hintX = 228` vs the 263 clock axis) while the studio themes left the hint mid-frame where the photographic bike's tail crowded it; the accent rule and tagline now sit on the shared 263 axis in the clear band under the date (rule `y=120.4..123`, baseline `138`) for every theme, so the hint clears the bike on all 11 Guerrilla themes and Blue Hour. (2) `RoundDash`'s glass rim drew the full visor circle, whose lower arc escaped the preview box and looped through the hint text and Choose photo button below the Wallpaper preview (and the status line on the Ride card); the preview layer is now clipped with `clipToBounds()` so the halo and rim stop at the frame edge. An audit of other preview/hint placements found no further overflow (hover/short screens unaffected; all cards share the same `RoundDash`). New pixel guard `PhoneChromeRenderTest.roundDashRimStaysInsideItsFrame` fails if the rim or halo paints below or beside the preview frame. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **274 tests in 33 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,585,159 B, SHA-256 `0A27AEAD7D7A79E3373A008E245AC3F297E1A5E28FC38DE6F7664F9D0384E96E`; release APK 20,579,805 B, SHA-256 `0F890D03CB8E6773F0E7B2902E74E12A9C785F1AF6E2A66D95E0B388B1EFE718`; resources unchanged. Installed over USB at 21:33 (`lastUpdateTime=2026-12-28 21:33:47`, process stable); the phone had locked by the time of the on-device check, so the fix was verified with regenerated render sheets (`mode-full-*-idle.png`, `chrome-ride-*.png`) and the new pixel assertion; night mode, `stay_on_while_plugged_in=0`, both services enabled and no `/sdcard` temp files remain. Phone-side steady-state cost unchanged (one static hint draw and the existing preview clip). 

- **Main-screen hint alignment below the dash preview (28 Dec, release APK rebuilt and installed)**: the Ride (home) card's status row under the round preview had its dot inside the text column, so `Ready when you are` started 13 dp to the right of the detail line and read as slightly indented. The dot now sits in its own top-aligned gutter (6 dp dot + 10 dp gap) and the title and detail line share one clean left edge; the running phase and fps/kbps readout use the same row. No other layout or behaviour changed. Build: **274 tests in 33 suites, 0 failures, Lint "No issues found."**; debug APK 26,585,767 B, SHA-256 `A4C7729EB03EFFDA5764E4C121BF0B33953920988E2D1F7248B1FD5054E711FB`; release APK 20,579,805 B, SHA-256 `A0E776E601D8AC2B597FC60F020DBB027245956462AFE331D122EE571ED4F305`; resources unchanged. Installed over USB at 21:40 (`lastUpdateTime=2026-12-28 21:40:01`); the handset was locked at install time, so this row was verified in the regenerated `chrome-ride-*.png` review sheets (title and detail now left-aligned).

- **Theme consistency pass: one phone type system, uniform labels and tidy blurbs (28 Dec, release APK rebuilt and installed)**: phone themes now change colour and artwork only, never typography or layout. (1) `TailGunnerTheme` uses one `PhoneTypography` (Roboto Sans weight ladder: Black display/headline, Bold headings, SemiBold titles/labels with tuned tracking 1.2 sp, regular body) instead of rebuilding the Material type scale per `theme.face`; Serif/Mono no longer take over the phone app on Relic Bronze, Ember Noir, Graphite Pulse, Madras Chrome, Ton-Up Cherry or Olive Squadron (the per-theme `ThemeFace` still drives only the dash renderer's clock and the `TYPE` chip). (2) Hero and card names no longer override the font family; names are single-line ellipsis guarded. (3) Blue Hour's hero chips and card tag now use the same wording as the other ten photo studios (`MARK STUDIO BIKE`, `SCENE STUDIO`, `ATMOSPHERE HAZE`, `FLOOR REFLECTIVE`, `TYPE ...`; cards tagged `STUDIO`), and Heritage keeps its consistent five-draw descriptors. (4) All 16 theme blurbs were tightened to <=45 characters so both hero and two-line cards read cleanly with no mid-word ellipses; paint names are preserved (Twilight Blue, Brava Blue, Yellow Ribbon, Playa Black, Gold Dip, Smoke Silver, Peix Bronze, Shadow Ash Green, Apex Green, Apex Red, Apex Black, 120th Twins, Classic 650 Hypershift, Flying Flea 125, Continental GT 250, Shotgun 650 x ICON). (5) Every hero gets a soft left-to-right scrim under the existing bottom gradient so Heritage scene lines (Graphite Pulse ECG, Gilded Madras horizon, etc.) no longer strike through the title; studio heroes are unaffected visually. New `PhoneTypographyTest` (3 tests) locks all ten text styles to the single sans family and hierarchy, keeps card blurbs <=46 chars, and confirms the dash still exercises all five clock faces. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **277 tests in 34 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,583,891 B, SHA-256 `EDF525D3DCA95EDFBDDEC3B99D56EE69177812CF361891736143B1A89444CAB2`; release APK 20,579,805 B, SHA-256 `E5D2432384934F9D0B15D8C0F7446E26D48E9055502F0C0A9A8B42645DD954C9`; resources unchanged. Installed over USB at 21:48 (`lastUpdateTime=2026-12-28 21:48:09`); the phone had locked by then, so the pass was reviewed in regenerated `phone-{id}.png` sheets for Blue Hour, Relic Bronze, Graphite Pulse and Gilded Madras (identical sans typography, clean two-line card copy, readable heritage heroes). No runtime cost added: one shared immutable type scale replaces the per-theme rebuild, and the hero scrim is one cached static gradient draw.

- **Smooth theme switching and no horizon-line flash (28 Dec, release APK rebuilt, installed and checked on the phone)**: switching themes on the Dash tab used to show the generic vector fallback for a frame while the next studio WebP decoded off the UI thread; that fallback drew a horizon line, which popped up before the studio art. (1) `DashTab` now preloads the selected theme's artwork on `Dispatchers.IO` and commits `AppSettings.setTheme` only once it is ready, with a monotonic request token so rapid taps commit only the most recent choice; Blue Hour's lazy pair is pre-warmed off-thread the same way, Heritage themes still switch immediately. (2) `ThemeArt.drawThemeCardScene` draws a calm palette wash (no horizon line) if a studio entry is ever still absent, so no code path can flash a line. (3) `ActiveThemeHero` fades and lifts the new hero in over 220 ms with FastOutSlowInEasing, while the rest of the tab keeps its existing 160-220 ms colour transitions, so the switch reads as one deliberate transition; the reveal has no idle or looping work. (4) Fixed the 16 shortened blurbs to use a real em dash (`\u2014`) and `x` times sign (`\u00d7`) instead of `?`, and added guards in `PhoneTypographyTest`. New `ThemeSwitchTest` (3 tests): choosing a studio theme decodes and caches its art before the theme commits; rapid taps on two studio themes commit only the latest and leave its pair cached; the studio fallback scene has no horizon-line row jump. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **280 tests in 35 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,594,823 B, SHA-256 `1E45332F3823265E7BB6B1C7B3A2963F65EEA934A07A05284A341EE37803A879`; release APK 20,579,805 B, SHA-256 `2FFDA7190361BD7A79CE6373418295406010EFD8BCCAE5097C4C4F8BF65FB835`; resources unchanged. Installed over USB at 22:01 (`lastUpdateTime=2026-12-28 22:01:38`). On the attached phone the owner's Olive Squadron theme was restored, then Porcelain Ice was tapped on the Dash tab: the hero arrived fully rendered with its studio stage, selected card and clean blurbs, and switching back restored Olive Squadron; viewed on Ride, Dash, Wallpaper and Heritage sections with the glass rim clipped and hint rows aligned. No new threads, pools, files, assets or idle work: one extra `entry()` pre-decode on the existing IO dispatcher per uncached switch, one 220 ms reveal, one fewer fallback draw when preloaded.

- **No more scroll jump when changing themes (28 Dec, release APK rebuilt and installed)**: the Dash tab is one vertical scroll column and the active-theme hero used to change height per theme (blurbs could take one or two lines and the five FlowRow chips wrapped into two or three rows), so selecting a card shifted the list and felt like a snap scroll up or down. Fix: the hero blurb is always two lines (`minLines = 2, maxLines = 2`), the chip area reserves three chip rows for every theme using the live font scale (`13.sp.toDp() + 10.dp` per row x 3 + gaps) so shorter chip layouts do not shrink the hero, and card blurbs also keep a two-line block. The theme-switch reveal is now a pure 220 ms opacity fade with no vertical translation, so the hero itself never moves either. No scroll-state hacks, no suppression of recomposition, no behaviour change: the hero is simply the same measured height (and every card stays 166 dp). New `ThemeLayoutStabilityTest` composes `ActiveThemeHero` for all 16 themes at 360 dp and 412 dp widths and asserts the measured wrapper height is identical to 0.01 px for every theme at each width (it fails on the old variable-height layout). Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **281 tests in 36 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,596,375 B, SHA-256 `9B6F8E700E652001818A2CCB8FD044B3E131FAA52E36039C42F6BAA7EBB87CC9`; release APK 20,579,805 B, SHA-256 `6276F63E04CA6AB8D96336769B6CB68AA3E65284347F6297E4708DC5B1B60019`; resources unchanged. Installed over USB at 22:16 (`lastUpdateTime=2026-12-28 22:16:43`); the owner's notification shade was open/in use at that moment, so the phone was left untouched after install and the fix is verified by the layout test plus the regenerated `phone-{id}.png` sheets. No runtime cost added (one min-height constraint, one fillMaxWidth on FlowRow, alpha-only reveal).

- **Album art on the dash (28 Dec, release APK rebuilt; phone install pending USB)**: new automatic Now Playing takeover with a single toggle in the **Media tab -> On the dash -> Album art on the dash** (stored as `album_art_on_dash` in the existing preferences, default on). While ON and a media session has a title, the dash home (real stream, Ride preview, Dash preview, simulator) becomes the approved Concept C layout: full-square cover (218x218 centred, no corner rounding) over a darkened 64x36 cover wash with a cached accent underglow, bottom scrim, sleeve shadow, and a frosted capsule (x94..432, y259..290) showing a smart-fitted `Title ? Artist` line (title 13.5 px semibold, artist 11.5 px muted, no wrapping/marquee, pure `NowPlayingText.fit` with Android measurement/ellipsis) plus a 2 px accent progress hairline (no knob/dot; hidden with a small red live dot when duration is unknown). Paused media dims the sleeve with a glass pause badge and freezes the hairline; missing artwork shows a theme-accent wash, equaliser tile and the same caption/progress until art arrives; no clock or status row is drawn in Album mode. Full/City/Minimal remain the fallback when media ends or the toggle is OFF (OFF is pixel-identical to the old renderer, verified by test), and navigation/calls/toasts still take precedence. Data: `MediaInfo` gains `positionMs`, `durationMs`, `playbackSpeed`, `positionAtWallMs` (from PlaybackState + metadata duration, extrapolated for previews); `AlbumArt` gains `stage` (560x560), `backdrop` (64x36) and `accent`; `AlbumArtStore` decodes stage/backdrop/accent only when `stageWanted` (the toggle) and only when the 128 tile is already cached, keeps a separate 2-entry stage LRU, drops stages on toggle-off/ON_STOP when not riding, and publishes only for the current track. New `NowPlaying.kt`: `NowPlayingLayout`, `NowPlayingText.fit`, `NowPlayingProgress.fraction`, `NowPlayingAccent.fromPixels` (top 8% HSV scoring, monochrome fallback #C7C7C8), `NowPlayingFit`, `NowPlayingSnapshot`, `NowPlayingState.snapshot`; `DashRenderer` gains the FrameState now-playing fields, cached accent shader and `paintNowPlaying` (backdrop/stage/placeholder, pause badge, capsule sheen, fitted caption, hairline, 1 s playTick preview updates while playing, no per-frame allocations/measuring). `AppRoot`/`renderIdleFrame` and `RideService.buildFrameState` both feed the snapshot; toggling calls `mediaCenter.refresh()` and drops stages when switched off. New `NowPlayingTest` (8 tests) covers accent extraction + monochrome fallback, caption fit cases, progress extrapolation/pause/unknown duration, snapshot gating, store stage decode/gating/drop, renderer takeover across Full/City/Minimal, paused/placeholder differences, calls/toasts precedence, and writes review sheets `nowplaying-{live,paused,placeholder}.png`. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **289 tests in 37 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,644,943 B, SHA-256 `4984242331A1E7F054DD15EAB279C3E36492D4AA112BE1090D24F5BFB63D4C47`; release APK 20,628,957 B, SHA-256 `C98ACFAE29CCBD5A20D96A6D69BC2B764881E46E0A21E55775020318B6876013`. Phone reconnected at 23:47; release APK installed over USB (`lastUpdateTime=2026-12-28 23:47:40`, process launched). The handset was on its lock screen (`mDreamingLockscreen=true`), so on-device track-switch, paused and toggle checks are pending unlock; night mode yes, `stay_on_while_plugged_in=0`, MapsLayers accessibility and Dash notification listener enabled, no `/sdcard/gd_*` temp files. No new services, threads, timers, permissions, files or network work; the stage LRU is at most 2 x (560x560 + 64x36) bitmaps (~2.4 MB) while Album mode is on and 0 when off.

- **Studio finish: real Blue Hour app icon, matching splash and About card (29 Dec, release APK rebuilt and installed)**: replaced the earlier dial/gauge launcher icon (which the owner rejected) with the actual TailGunner Blue Hour scene. New `drawable-nodpi/ic_launcher_foreground.png` (432x432, 81,454 B, transparent) holds the 09:41 clock above the real Twilight Blue bike from `bluehour_studio.webp`, sized inside Android's adaptive-icon safe zone; `ic_launcher_background.xml` provides the Midnight Atelier radial navy ground; adaptive icon XMLs keep background/foreground/monochrome layers and `drawable/ic_launcher_monochrome.xml` is now a single-colour bike-with-clock mark instead of the old gauge. `drawable-nodpi/ic_splash_icon.png` (432x432, 94,657 B) is the matching circular navy plinth with the same clock + bike, wired to the existing `windowSplashScreenAnimatedIcon` theme attr so Android 12+ shows the app's own scene on launch over `ink_black`. The unused `icon_bg` colour was removed. Setup gained a compact **About** card before Safety & scope: the `BrandMark` emblem, app name, `Tripper companion ? 1.0.0`, a `Local only` pill, the tagline (no accounts/cloud/ads/telemetry), sources and credits (TripperDash++ PolyForm Noncommercial 1.0.0, better-dash Apache-2.0, Kotlin, AndroidX, Material 3, Shizuku, Robolectric for off-device tests) and a non-affiliation line; Safety & scope keeps its detailed prose. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **289 tests in 37 suites, 0 failures/errors/skips, Lint "No issues found."**; debug APK 26,652,225 B, SHA-256 `09826301F4838D382944EA5F7C1FD8D828FE53BE5974A2051D20AC6C90B0D68D`; release APK 20,804,081 B, SHA-256 `D889AC39D008335A71C09593532B74ECD978525AC8E98D3C5F30A5943A376751`. Installed over USB on 29 Dec at 00:33 (`lastUpdateTime=2026-12-29 00:33:11`); night mode yes, `stay_on_while_plugged_in=0`, MapsLayers accessibility service and Dash notification listener enabled, no `/sdcard/gd_*` temp files. The phone was locked at that moment, so live visual confirmation of the launcher icon, splash and About card is pending unlock; icon masks and splash were reviewed in `studio-finish/app-icon-preview.png` (circle, squircle, rounded and splash). No new libraries, services, permissions or runtime cost; only the two small PNG drawables (~176 KB total) and vector resources.

- **Visual sprint: readiness ring, gallery-first themes, tactile chrome and calm permissions (29 Dec, release APK rebuilt and installed; phone locked at install)**: a focused UI polish pass. Ride tab: the Dash preview header now shows a 2-gate `ReadinessMeter` (the gates Start ride actually enforces: Shizuku + notification access; simulator mode shows 2/2 ready) beside the Preview pill. Incomplete state reads `N OF 2` instead of `0/2 READY`; the label is weighted/ellipsised and the meter/pill never wrap. The Setup button is a compact `SquareIconButton` (54 dp internal size, Role.Button, haptic, Setup fader glyph) next to the full-width Start ride button. Permissions in Setup/Media now show a calm green dot + `Allowed` label when granted instead of a filled accent chip; ungranted actions remain chips. Dash tab: the active-theme hero now sits standalone above the Themes card, and the Themes subtitle is shortened to `16 palettes: eleven Guerrilla 450 factory colours and five Heritage editions`; theme switching keeps the decode-before-commit preload and pure 220 ms fade from the previous pass. Media tab: the `Nothing playing` state is now a 64 dp rounded glass tile with the custom Media glyph beside the text. Cards get a subtle 1 px top highlight. Tactile feedback: `PrimaryButton`, bottom-tab selection and theme-card taps perform `HapticFeedbackConstants.KEYBOARD_TAP` via `LocalView`. No layout constants, stream, renderer, services, permissions, assets or dependencies changed. Local build `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **289 tests in 37 suites, 0 failures/errors/skips, Lint \"No issues found.\"**; debug APK 26,663,041 B, SHA-256 `804C33F57BD038BCE11D8E57DFE74E065742D8A5CF5E3E57C64A886EEF7FC932`; release APK 20,820,465 B, SHA-256 `CC9E940A6F6FC21A28C808569C320858BEFA6DBB35B53FE4AAF7F02F5F66968F`. Review previews regenerated (`chrome-ride-{bluehour,bronzepatina,cobaltcrest}.png`, `phone-{id}.png`) and inspected for the new readiness ring, Setup glyph button and standalone hero. Installed over USB on phone <phone-serial>; the handset was locked at install time, so on-device screenshots are pending unlock. Fresh-eyes read-only subagent review found no blockers and five polish issues, all fixed before the final build: readiness counts only the two enforced gates (simulator 2/2), incomplete label reads `N OF 2`, header/Allowed text handle font-scale overflow, `SquareIconButton` owns its 54 dp size and button role, and the unused test import was removed. Final release installed over USB at 2026-12-29 01:11:57 (phone locked, on-device screenshots pending unlock). No new background work, allocations per frame, storage or battery cost.

Debug builds include extra test hooks that are excluded from release builds: a
"Debug: sleep phone now" button on the Ride tab, a `DebugShizukuPreview` screen (debug APK only:
`adb shell am start -n com.tailgunner450.app/.DebugShizukuPreview` renders every Shizuku setup
card state — Install, Start, Allow, permission declined, Ready and the Ride-tab variant — on one
page without touching the real Shizuku install), a `DebugManeuverGallery` screen (debug APK only:
`adb shell am start -n com.tailgunner450.app/.DebugManeuverGallery` shows every TailGunner Line
glyph, trigger phrase, roundabout exit and theme accent — see
[Manoeuvre icons](#manoeuvre-icons-tailgunner-line)) and a `DebugActions` receiver driven by adb.
Because the receiver is exported for `am broadcast` and the shell's broadcasts carry no sender
identity, **every broadcast must include the per-install token** stored in the app's private
`files/debug.token` (unless it comes from the app's own uid). The token is created by the first
broadcast (which is rejected) and can only be read over adb with `run-as` on a debuggable build;
other apps cannot read it or use the hooks:

```
TOKEN=$(adb shell run-as com.tailgunner450.app cat files/debug.token | tr -d '\r\n')
```

- `com.tailgunner450.app.debug.RING`, `.END_RING`, `.MEDIA_START`, `.MEDIA_STOP` — test call and
  debug media session. `.MEDIA_START` cycles five tracks: embedded square cover, landscape
  `file://` PNG cover, no art, a long title with a second embedded cover, and a corrupt
  `file://` cover (placeholder, no crash). `.MEDIA_STOP` also deletes the temporary art files.
- `com.tailgunner450.app.debug.DUMP_FRAME` — writes `hidden-frame.png` (the full 2400×1140
  hidden-display frame) into the app's external files directory; ignored unless a ride is running.
- `com.tailgunner450.app.debug.THEME --es theme dark|auto|day` — make a running real-mode ride
  treat the dash as reporting that theme (`day` is testing only: Auto as if it were daylight, to
  check the night-mode-off path). Anything else clears the override.
- `com.tailgunner450.app.debug.BUTTON --es code <hex>` — feed a stick code to a running ride
  exactly as if the dash had sent it (e.g. `14` zoom in, `13` zoom out, `15` re-centre, `18`
  press-in, `12` back).

Example for a running real-mode ride (PowerShell):

```
$adb = "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe"
$token = (& $adb shell run-as com.tailgunner450.app cat files/debug.token).Trim()
& $adb shell am broadcast -a com.tailgunner450.app.debug.BUTTON --es code 14 --es token $token -n com.tailgunner450.app/.DebugActions
& $adb shell am broadcast -a com.tailgunner450.app.debug.THEME --es theme day --es token $token -n com.tailgunner450.app/.DebugActions
```
