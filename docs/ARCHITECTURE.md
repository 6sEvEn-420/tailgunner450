# Architecture and safety

## Firmware safety

The app only sends standard, read-only K1G control and video packets that the stock Tripper
companion app sends: greeting/handshake, navigation entry, route-card and projection keep-alives,
status heartbeat, caller/music widgets, button acknowledgements and the dash's zoom-label state
(`06 0C 30`). It contains no firmware flashing, no ECU, ride-mode, engine or vehicle-setting
writes, and the privileged helper exposes no arbitrary shell command method. Unknown packets from
the dash are ignored, never echoed.

Pacing rules, taken from riders' on-bike logs collected by the open dash projects and applied to
every send path here: at most **6 fps** of video, at least **2 ms between any two UDP datagrams**
to the dash (control and video share one pacer), and routine status/keep-alive packets held back
for a short **150 ms quiet gap after a keyframe burst** (bounded at 300 ms, so a lost end signal
cannot stall anything). Acknowledgements, button echoes and the handshake are paced but never wait
on a keyframe. The theme value the dash reports (`03 05`) is read only; nothing is sent back to
change it.

## Architecture

```
MainActivity / Compose UI  ──  AppSettings, WallpaperStore, Themes, MediaCenter, FakeDash stats
RideService (foreground, specialUse|location)
 ├─ DashLink         Wi-Fi join (WifiNetworkSpecifier), K1G handshake, session loops, watchdog,
 │                    theme report parsing (03 05), projection exit / re-entry
 ├─ TxPacing         2 ms shared datagram pacer (TxPacer) + post-keyframe quiet gap (KeyframeQuiet)
 ├─ DayNight         dash theme (Auto/Dark) → is it night here? (solar elevation, timezone stand-in)
 ├─ VideoRtp         Annex-B → RTP (PT 96), SPS normalised to 42 00 29 before every IDR, FU-A
 ├─ RtpSender         own thread + RtpFrameQueue: whole-frame queue, keyframe supersedes queued
 │                    frames, oldest predictive frame dropped if the link stalls; fires the
 │                    keyframe quiet-window callbacks at actual send time, so MediaCodec never waits
 ├─ DashEncoder      MediaCodec H.264 Baseline 4.1 CBR 526×300, surface input, keyframe on demand
 ├─ DashRenderer     Canvas drawing: home, Maps crop, turn card, volume pill, call pill, toast
 │                    (also preview); VolumePill.kt holds its pure timing, layout and geometry
 ├─ ThemeVideo       11 offline PC-HDR 16 s MP4 theme loops + lossless PNG posters (res/raw + resources)
 ├─ ThemeVideoDashDecoder  MediaCodec YUV_420_888 → 2×2 box-filtered 526×300 dash frames at ≤ 6 fps
 ├─ ThemeVideoBackdrop     Muted 30 fps TextureView loop for phone previews (auto-pauses on hide)
 ├─ WallpaperStore         local library: photos, imported MP4s, video posters, index.json
 ├─ WallpaperPlayback      pure playlist schedule shared by the phone preview and dash renderer
 ├─ DashVideoDecoder       MediaCodec clip decoder for theme films and imported wallpaper videos
 ├─ WallpaperBackdrop      live custom photo slideshow / muted TextureView video in previews
 ├─ MediaCenter      MediaSessionManager metadata + transport controls
 ├─ AmbientWeather   phone-local Open-Meteo outside temperature for the heartbeat temp byte
 │                    (15 min / 25 km refresh on a daemon thread, cached in prefs, 28 °C fallback;
 │                    place comes from GPS, network or the freshest saved location so it works
 │                    even before the first GPS fix)
 ├─ CallPolicy        call-card decision rules (telephony first, notification fallback only if < 15 s old)
 ├─ DashNotificationListener  Maps navigation notification + call-category notifications
 ├─ MapsLayersAccessibilityService  optional, Google Maps-only accessibility shortcut used for
 │                    the Traffic / Raised buildings check (IMapsLayersAutomation binder)
 └─ Shizuku helper (PrivilegedService, separate process): hidden trusted virtual display,
    Maps task move/start (fixed command), quick-launch app start (fixed `am start -n` on the
    chosen launcher activity; used by stick down and the phone row so Dual Apps / work-profile
    copies don't bring the system profile chooser), PiP app-op block/restore, panel power, key
    allow-list, compass tap, two-finger pinch zoom on the hidden display, phone night mode (reads
    the original, journals it in /data/local/tmp, restores on release / client death / next
    start), and the once-per-Maps-process Layers check on an already-open Maps window on the
    phone (Traffic + Raised buildings, journal in /data/local/tmp; the app's accessibility
    shortcut does the UI, the helper never launches Maps)
```

Source layout: `app/src/main/java/com/tailgunner450/app/` (Kotlin + `PrivilegedService.java`),
`app/src/main/aidl/com/tailgunner450/app/` (`IDashPrivileged.aidl`, `IMapsLayersAutomation.aidl`),
`app/src/main/res/xml/maps_layers_accessibility.xml`, debug-only helpers in
`app/src/debug/`, unit tests in `app/src/test/java/com/tailgunner450/app/` (`K1gTest`,
`DashMessagesTest`, `VideoRtpTest`, `NavParserTest`, `ManeuverSpecTest`, `TxPacingTest`,
`DayNightTest`, `CallPolicyTest`, `StickPolicyTest`, `VolumePillTest`, `RtpSenderTest`, `ThemesTest`,
`AlbumArtTest`, `PreviewGlassTest`, `ProjectionGeometryTest`, `ShizukuGuideTest`,
`MapsLayersPlanTest`, `WeatherTest`, `ThemeRenderTest`, `PhoneUiRenderTest`).

Manoeuvre vocabulary lives in `ManeuverSpec.kt` (canonical kinds, groups, roundabout bearings and
trigger phrases), instruction parsing in `NavParser.kt`, glyph drawing in `ManeuverIcons`
(`DashRenderer.kt`), and the debug preview page in `app/src/debug/.../DebugManeuverGallery.kt`.

### Reliability details worth knowing

- **Traffic and Raised buildings once per Maps process** — Google Maps remembers *Traffic* across
  restarts, but *Raised buildings* goes back to off whenever its process restarts, and neither
  toggle is reachable while navigating. The app never opens or launches Google Maps; it only
  watches for a Maps window the rider brought to the phone's foreground during the ride (a slow
  `dumpsys window displays` probe on display 0 while the screen is on, until the first sighting
  and the Layers attempt). When that happens and Maps is not already navigating, `RideService`
  asks the helper's `ensureMapsLayers()` to check them, but only when the rider has enabled the
  optional **Maps Layers shortcut** (`MapsLayersAccessibilityService`); without the shortcut the
  app leaves Maps completely untouched and the rider switches the layers on once in Maps' own
  Layers menu. The helper identifies the Maps process by `pid:startSeq` from
  `dumpsys activity processes com.google.android.apps.maps` and keeps the last prepared token in
  `/data/local/tmp/tailgunner450.layers`; a matching token returns `already on` at once without
  touching the screen. Otherwise, if Maps is still the focused window on the phone, it hands the
  UI part to the app-process **Maps Layers shortcut**:
  - **Shortcut (`MapsLayersAccessibilityService`)**: an optional Android `AccessibilityService`
    declared for `com.google.android.apps.maps` only, so Android delivers no other app's events or
    windows to it and the code also checks every window's package before reading it. It contains
    no service binding, protocol or dash code. While a check is running (bounded to 9 s) it scans
    Google Maps' window for the **Layers** button, the checkable **Traffic** and **Raised
    buildings** rows, and **Close menu**. The active window is used whenever it belongs to Maps;
    the `flagRetrieveInteractiveWindows` flag lets it find Maps' own application window when the
    active-window lookup is transiently empty (window transition) and lets a close/abort click the
    sheet's **Close menu** node on a visible Maps window even when another window has come to the
    front — Back and touch gestures are only ever used while Maps is the window in front. It opens
    Layers with one single-finger tap at the node's centre (the overlay's accessibility click is
    accepted but has no effect), taps only a toggle that reads unchecked through its
    accessibility action with a centre-tap retry if the state has not changed, and never taps a
    toggle unless both are present and readable. It then closes the menu and reports
    `ok:<message>`; only after the helper sees `ok:` does it write the journal. The menu is closed
    before any other status is returned; a snapshot with neither Layers nor both toggles is left
    untouched (`not browsing` / `error: …`) and the helper does not fall back or double-drive Maps
    on a real error. If no Maps window is seen for 3.5 s the job ends untouched with the timeout
    result and the helper leaves Maps as it is (the shortcut is the only UI path when enabled); if
    the job cannot be confirmed finished it reports `error: shortcut stopped responding` and the
    helper does not fall back.
    Node changes are followed through accessibility events (50 ms notification timeout) with a
    35 ms poll as backstop, so no fixed multi-second sleep is involved.
  - **Fallback (no accessibility service)**: only exists for a direct `ensureMapsLayers()` call
    without the shortcut; the app does not make that call, so no coordinate taps ever run during
    a normal ride. It would read the phone screen with `uiautomator` and tap **Layers**,
    **Traffic**, **Raised buildings** and the menu's close control, writing the journal only
    after reading both toggles back as on.
  - **Bounds and cancellation**: every wait in both paths is bounded and pause loops stop in
    ≤ 100 ms slices (an in-flight `uiautomator` dump is capped at 4 s); the check runs on the rides'
    Maps executor and never blocks the link, encoder or monitor and never fails the ride. Ending
    the ride cancels an in-flight shortcut check too: it stops where it is and closes a Layers menu
    it opened with **Close menu** or Back (`cancelled`), and the helper waits briefly for it
    before cleaning up. If Android interrupts the shortcut's binder wait during teardown, that is
    treated as the same cancel (never as a timeout or error). If Maps' layout or labels are
    unexpected, it logs `maps layers: …` and leaves Maps alone rather than tapping blindly.
  - This is phone-side UI automation of Google Maps' own settings only — no packet, protocol or
    dash interaction is involved, and nothing is written to the motorcycle or dash.
- **No Maps launch, rider-opened projection** — the app never opens Google Maps on the phone:
  the helper's `launchMaps` refuses display 0 and only resumes Maps on the hidden display after
  a task move. A navigation notification alone never projects Maps; automatic projection is
  armed only after Google Maps has been seen in the phone's foreground during this ride, or a
  navigation notification turns active during the ride after a 3 s settle window (so one already
  active at Start ride, or delivered as the notification listener connects, is ignored)
  (`RideService.riderOpenedMaps`, guarded by `MapsHandoff.mayProject` and
  `freshNavArmsProjection`). Start ride therefore
  leaves the phone exactly where it is; opening Maps yourself and starting guidance moves it to
  the dash, and handing it back or ending guidance returns it. An explicit **Move maps to the
  dash** still works without opening Maps first. `takeOver` moves the existing Maps task
  directly (no phone-side relaunch) and then resumes it on the hidden display.
- **Ride ownership** — every ride gets a generation number. Link callbacks, render/encoder failures
  and teardown all check it, so a link or render thread left over from a previous ride can never
  overwrite the current ride's state, stop it or release its resources. A Start tapped while the
  previous ride is still winding down or tearing down (from the End tap until the old ride's
  teardown has fully finished) is queued and begins only after that teardown completes; a second
  End tap cancels the queued start.
- **Leaving projection** — exiting projection (dash *Exit navigation?* confirmed, or End ride)
  shares a lock with the final check-and-send of each video RTP packet, so video can never be sent
  after the projection-stop control packets. Queued video is dropped and the next projection waits
  for a fresh keyframe.
- **Video sender stop** — when a ride ends, the `RtpSender` finishes the frame already on the wire
  (so the dash never receives a half access unit) and then exits; remaining packets are quick
  no-ops once the link is closed.
- **Hidden display while the phone is locked** — on Android 17 the helper creates the hidden
  display as a **private**, trusted, own-focus virtual display in the default display group (no
  `PUBLIC` bit, no `OWN_DISPLAY_GROUP`). A private non-mirror display in the default group is
  never-blank in `VirtualDisplayAdapter`, so `DisplayManagerService` leaves it out of the phone's
  display-group power request: when the phone dozes or locks, the hidden display stays `ON`,
  WindowManager keeps Maps focused on it, Maps keeps drawing and injected stick gestures
  (pinch zoom, compass tap) still arrive. Earlier builds used a public display, which sits in the
  phone's display group and receives the phone's `DOZE`/`SCREEN_OFF` policy — SurfaceFlinger froze
  its frames (the live map visibly stopped while the rest of the app kept running) and the window
  lost focus. `OWN_DISPLAY_GROUP` must not be set: Android's separate-timeout logic folds such a
  display back into the primary group, which also drops never-blank.
- **Hidden-display teardown order and breadcrumb** — the helper releases the virtual display
  (after a 200 ms settle for SurfaceFlinger's offloaded GPU composition) before `RideService`
  closes the `ImageReader` surface that was its output; closing the surface first left
  SurfaceFlinger presenting a virtual display into an abandoned buffer queue and invited a
  compositor crash. The helper logs `hidden display created/released: id=…` and keeps the last
  create/release (display id + wall-clock time) in `/data/local/tmp/tailgunner450.display`, so a
  later SurfaceFlinger tombstone can be matched to our display.
- **Crop and picture sharpness (1.5× supersampling)** — the hidden display is 2400×1140 at
  210 dpi instead of 1600×760 at 140 dpi: the same 1600×760 dp layout (Maps draws the same UI
  geometry at the same positions), but with 1.5× as many pixels on each axis, so Maps' own
  anti-aliased text, route lines and building edges have more detail to give. `CROP` is 789×450
  at `(1340, 678)` on that frame: the rider arrow sits at `(72.25 %, 93 %)` of the frame, so a crop
  of 1.5× the stream size centred on it keeps the arrow at 50 % across and 85 % down, with Maps'
  own ETA/Ask sheet (bottom-left of the hidden display) still outside the crop. The single draw
  into the 526×300 stream (`DashRenderer.paintMaps`, filtered `drawBitmap` onto the encoder's
  hardware canvas, and the same draw for the phone preview) downscales the crop on the GPU — this
  is the one resample, and it is what gives the stream smoother edges than the old 1:1 crop
  rendered at phone-panel density. 1.5× was chosen over 2×/3× as the balanced crispness gain:
  2.25× the pixels keeps hidden-display RAM, GPU and encoder/HAL load modest, and no extra bitmap
  is allocated for the downscale. Every stream mode's bitrate and the 6 fps cap are unchanged
  (Auto/Balanced 320 kbps, Smooth 380, Eco 170 at 4 fps). Compass scan, compass tap and pinch
  geometry are the 1.5×-scaled copies of the previously measured 1600×760 coordinates, defined
  once in `ProjectionGeometry.kt` for the service, the helper (compile-time constants) and the
  unit tests. The in-app preview is the 526×300 dash frame enlarged to phone width, so it is
  slightly softer on the phone screen than the stream the dash receives.
- **Frame pixels for the preview and live-view check** — hidden-display frames are hardware
  bitmaps, which the CPU cannot read directly. Instead of copying the whole 2400×1140 frame on
  every check, the render thread reads just the needed window (the 49×55 compass area, or the
  789×450 map crop for the phone preview) from the frame's CPU-mapped RGBA plane into reusable
  buffers, then draws the preview directly from the crop (same 1.5× downscale to 526×300). A
  one-time probe compares the plane against a software copy; if a device doesn't allow plane
  reads, the app falls back to the original full-frame copy path, which still maps into the same
  526×300 draw. On devices where the plane works, the steady-state preview and compass checks
  reuse the same buffers and allocate no map-sized bitmaps after the first pass.
- **Notification / media polling** — the ride notification is only re-posted when its text changes,
  and the MediaSession binder poll runs every 1.5 s (controller callbacks still push changes
  immediately). A closed `MediaCenter` never re-binds or publishes again, and leaving the app
  mid-ride does not blank the dash's now-playing card.
- **Theme ids** — unknown theme ids are ignored on write and fall back to Blue Hour (Twilight Blue, `bluehour`) on load.
- **Outside temperature** — `AmbientWeatherCore` holds the pure rules (Open-Meteo JSON parsing without `org.json`, sanity range, rounding/clamping to the heartbeat's −20..80 °C, URL building, haversine distance, 15-minute / 25-km refresh decision, failed-fetch retry backoff, honest age/source labels); `AmbientWeather` is the Android wrapper that keeps the reading and last fetched place in the private `ambient_weather` preferences and fetches on a single daemon thread. The monitor loop calls `tick()` (never blocks) and `DashLink.setAmbientTemp()`; `DashMessages.heartbeat` and the packet format are untouched — only the value passed for `tempC` changed from the old hardcoded 28.
