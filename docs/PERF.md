# TailGunner performance and resource ledger

This file records measured resource behaviour and optimization decisions. Keep measurements tied to
device, app build and workload. Do not claim battery or real-ride performance from desktop tests.

## TailGunner 1.1.0 ? rename, Winged T Seal, docs (30 Dec 2026)

- **Rename:** applicationId and namespace `com.tailgunner450.app`; app label and root project
  TailGunner; theme `Theme.TailGunner`; versionCode 2, versionName 1.1.0; preferences
  `tailgunner450_settings`; journals `/data/local/tmp/tailgunner450.*`; weather User-Agent
  `TailGunner/1.1`. Motorcycle references (Royal Enfield Guerrilla 450) and the bike name were kept.
- **Icon:** original **Winged T Seal** in `design/icon/tailgunner-icon.svg`;
  `design/icon/build_icons.py` renders it through headless Chrome and Pillow. Launcher foreground
  432x432 RGBA transparent, badge bbox (90,90)-(342,342) inside the adaptive safe zone; splash icon
  432x432, bbox (2,2)-(430,430); `ic_launcher_background.xml` radial charcoal gradient
  (#242428 -> #0D0D10 -> #040405); `ic_launcher_monochrome.xml` single-colour seal. Exports:
  `tailgunner-icon-1024.png` 504,800 B, `tailgunner-icon-512.png` 168,124 B, `preview-96.png`
  12,814 B, `preview-48.png` 4,036 B. The old `design/theme-studios/build_bluehour_icons.py` wing
  crop generator was removed; the launcher/splash icons no longer derive from Blue Hour art.
- **Copy fix:** `AppSettings` Blue Hour Full-mode description now says **Twilight Wing** (was
  "Atelier"); `ThemeStudioArt` keeps its separate "Atelier Light" chip for Molten Gilt.
- **Docs and repo polish:** README reduced from 983 lines to a short front door with an explicit
  documentation map; guides extracted/rewritten under `docs/` (THEMES, ICONS, ARCHITECTURE, SETUP,
  USAGE, TROUBLESHOOTING, VERIFICATION); `PERF.md` and `RIDE_CHECKLIST.md` moved into `docs/`; added
  PRIVACY, CHANGELOG, AGENTS, CODE_OF_CONDUCT, SUPPORT, `docs/BRAND.md`, issue forms, PR template and
  Dependabot. Updated GitHub Actions action majors to `checkout@v7`, `setup-java@v6`,
  `setup-android@v4`, `setup-gradle@v6`.
- **Repository visuals (Roadside Seal):** rebuilt repository art around the product's own world —
  oxblood and ivory fields split by twin gold pinstripes, Barlow Condensed italic wordmark, and twin
  round gauges cut from the real 526x300 dash renders in machined bezels. Sources
  `design/brand/{brand.css,banner.html,social-preview.html,how-it-works.html}` with self-hosted
  Barlow / Barlow Condensed fonts (`design/brand/fonts/`, SIL OFL 1.1) and renderer
  `design/brand/render_assets.py`. Outputs: `assets/brand/banner.png` 1280x420 (473,356 B),
  `assets/brand/social-preview.png` 1280x640 (628,279 B), `assets/brand/how-it-works.png` 1600x900
  (789,510 B), `assets/brand/icon-192.png` (38,766 B). README now uses a centred icon/wordmark header,
  side-by-side real dash renders, the signal-path plate and feature/requirements/tested tables, plus
  new `docs/POSITIONING.md` and `docs/PRESS-KIT.md`. All three images are under the 1 MB budget.
- **Rapid theme-switch fix:** `DashTab.chooseTheme` now guards the single-entry theme art cache with
  a `Mutex` and `AtomicInteger` request token, so a slower earlier decode cannot overwrite the
  newest choice's artwork. `ThemeSwitchTest.rapidThemeTapsCommitOnlyTheLatestChoiceAndItsArt`
  passed on a targeted rerun and in the full pass below.
- **Verification (30 Dec 2026, final pass after visual polish and theme-switch fix):**
  `testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain` passed on Windows with
  JDK 21 (JBR 21.0.11) and Android SDK 36 in 2m 52s: **338 tests in 48 suites, 0 failures, 0 errors,
  0 skipped; Lint "No issues found."** Debug APK 27,891,279 B SHA-256
  `454D97E205C6F11C35B9E3E59AE0A20897A7ED7D615F9B78D464BA8818D44E01`; release APK 21,106,051 B
  SHA-256 `B43EA38453A7F713264FEB130936367F139F94818EA010AED90A982BE37AAF2D`. An earlier
  pre-polish build of the same version reported debug APK 26,087,540 B and release APK 21,106,051 B;
  release packaging is not byte-reproducible across runs. The 1.1.0 build has not yet been installed
  on the phone; on-device results elsewhere in this ledger belong to the 1.0.0 build until repeated.

## Standing budgets

- Keep the exact 526x300 H.264 stream, 6 fps ceiling, shared TxPacer and K1G packet behaviour.
- No new persistent service/process, fast polling loop, analytics, cloud sync or location database.
- Decode photographic artwork once; never decode or allocate full-size bitmaps per frame.
- Load heavy artwork only for the active theme; no all-theme bitmap cache.
- Active-theme decoded artwork target: at most 8 MiB, with any increase justified by a visual win.
- New diagnostic history must be bounded (target at most 64 KiB) and contain no location history.
- New ride-state work must be event-driven or run inside the existing render/callback paths.
- Compare changes against the same workload; keep only improvements larger than measurement noise.

## Baseline — 28 Dec 2026

Device: Nothing Phone A069P, Android 17, arm64-v8a, 1260x2800 at 480 dpi, attached over USB.
Build: release SHA-256 `5F2A0FA2070BEB91B5B084D815F832AA52E879244CFE3963FC6DE8DBB965011F`.
Method: `dumpsys meminfo`, `dumpsys activity services`, and five one-second `top` samples. These are
short phone measurements, not battery-life or real-bike validation.

| State | Total PSS | Total RSS | Bitmap malloc + non-malloc | Services |
| --- | ---: | ---: | ---: | --- |
| Dash/Blue Hour UI | 60,807 KiB | 150,336 KiB | 5,328 KiB | MapsLayersAccessibilityService |
| Simulator ride/stream | 60,588 KiB | 166,620 KiB | 6,254 KiB | RideService + MapsLayersAccessibilityService |

- Sampled CPU on the Dash UI: 0% in all three samples.
- Sampled CPU during the simulator ride: 0, 3, 2, 2 and 4% in five one-second samples.
- SQL memory reported zero. TailGunner's external files directory was empty.
- Cumulative `gfxinfo` history was not used as a clean baseline because it included earlier sessions.
- Starting the simulator ride did not materially increase PSS; native/Dalvik distribution changed,
  which is normal and not evidence of a leak by itself.

Raw outputs are held in the local temporary `tailgunner-perf` measurement directory, outside the app.

## Stage 2 — artwork cleanup (28 Dec 2026)

Accepted after code review, 182 unit tests in 20 suites, byte-identical render sheets and an on-device
Blue Hour runtime check. Base64 payload/chunk strings were replaced by two streamed classpath WebP
resources; public Canvas/Compose APIs and the 4,476,800-byte decoded bitmap pair are unchanged.
Three tiny Blue Hour radial shaders are cached per renderer/accent, removing nine short-lived arrays
or native gradient objects per Blue Hour frame. A 526x300 composite cache was rejected because it
would add 631,200 bytes while the phone still needs both full-resolution images.

Release APK fell from 19,175,677 to 19,132,615 bytes (-43,062); final Stage 2 SHA-256 is
`05DEE257C89A46E97EA4192837A32DE489B5BB047033F020EDFF0C51D2EC5AB1`.
On-device bitmap allocation remained about 5.0 MiB and sampled CPU was 0–1%. Fresh-process PSS was
not compared with the warm baseline: swap/code-page state differed too much to claim a PSS win.
The proven retained-memory saving is removal of approximately 364,848 encoded chars plus chunk
objects, not an unmeasured change in total process PSS.

## Stage 3 — bounded freshness and safe navigation states (28 Dec 2026)

Accepted after source review, native render review and the combined 240-test / 25-suite run. Map
expectations use fixed primitives and existing takeover/zoom/compass callbacks; only a genuinely
new ImageReader image can satisfy one. CLOCK_MONOTONIC image timestamps are converted to
elapsedRealtime ms, replays are rejected and no timer/location listener was added. Guidance
freshness is kept outside `NavInfo` equality and uses only existing notification/GPS callbacks.
LINK_DOWN, MAP_STALE and GUIDANCE_STALE suppress unsafe turn/ETA presentation and native route-card
fields; UPDATING keeps live content with a small chip. Calls and toasts retain precedence. Safety
sheets were reviewed at 526x300 for glass bounds and clipping. Task-loss detection keeps the
existing 5 s cadence; ImageReader behaviour and false-positive behaviour on a static real map still
require real-ride validation.

## Stage 4 — conservative decode-driven recovery (28 Dec 2026)

Accepted after source review and 64 focused protocol/recovery tests. Generic RX no longer refreshes
video health: only valid `09 06 55` keyframe and `09 04 55` frame decode acknowledgements arm and
refresh the watchdog. The existing 6 s threshold and first-ack-disarmed behaviour are preserved;
the pure 2 s / 4 s states remain diagnostics and do not force reconnect churn. Reconnect delay now
uses 0, 1, 2, 4, 8 s capped at 8 s and resets only on accepted decode evidence, not on `STREAMING`.
The socket/session loop, 250 ms routine cadence, packet builders/order, shared TxPacer and keyframe
quiet windows are unchanged. No new threads, timers, probes or first-ack timeout were added.
Real-dash validation must confirm that decode ack cadence remains healthy during ordinary riding.

## Stage 5 — low-cost presentation modes (28 Dec 2026)

*(Superseded for the ten studio Guerrilla themes by “Matched-colour studios and mode re-layering” below; Blue Hour and Heritage keep this exact behaviour.)*

Accepted after source review, mode-sheet review and the final full build. `DashMode` adds FULL (default),
CITY and MINIMAL to the existing lightweight settings snapshot; missing or unknown saved values fall
back to FULL. FULL stays pixel-identical. Home-only CITY draws the plain vertical sky gradient and keeps
clock/date/media/hint/status; home-only MINIMAL draws flat `bgBottom` plus the clock. Navigation, maps,
turn overlays, safety states, call pill and toast are pixel-identical across all three modes and retain
their precedence. No new service, timer, sensor, database, animation, resource or artwork was added, and
the existing dash/Maps day-night sync in `DayNight.kt` was left unchanged; no second automatic palette
system was introduced. The 64 pre-change theme/safety render sheets stayed byte-identical. Final build:
249 tests in 27 suites, 0 failures/errors/skips, Lint "No issues found."; release APK 19,165,383 bytes,
SHA-256 `5A6EFC60DC191C31A555C622294115EE1B1FF25D8D848056D3E182B6E451B2A6`; debug APK 24,535,453 bytes,
SHA-256 `1270087E2DCEC73F9887B3C48086F0493CCC6ABEC3EF59558B91982F32894FC8`.

## Blue Hour bike placement tune (28 Dec 2026)

The Dash Preview (the same 526x300 home frame sent to the bike) had the Blue Hour motorcycle
sitting too close to the right rim. `BlueHourStudioLayout` in `DashRenderer.kt` now draws the
unchanged 800x610 photographic sprite at origin `(278.0, 96.35)` and scale `0.316` instead of
`(277.0, 88.0)` at `0.335`: about 5.7% smaller, moving the opaque bike bounds from roughly
x=306.5..519.9 to x=305.8..507.1. That leaves about 18.9 px of right-rim clearance and still keeps
about 3.8 px between the tail and the media card (right edge 302). No artwork, palette, background,
clock, media card, status row, Compose hero/card mark or other theme changed. The lamp bloom/core,
grille bars, floor pool and tail ember are derived from the same transform and scaled by
`0.316/0.335`, so the existing studio effects stay locked to the photographed bike; the three cached
radial shaders remain the only steady-state gradients and the render path stays allocation-free.
`BlueHourStudioLayoutTest` pins the mapping, clearances and effect anchors. Only `DashRenderer.kt`
changed plus the new test. Final build: 252 tests in 28 suites, 0 failures/errors/skips, Lint
"No issues found."; release APK 19,165,383 bytes, SHA-256
`6750E526F777AA816CB338B8CD5328FE6496B5B88B7EAF760F867F5B11A63392`; debug APK 24,539,289 bytes,
SHA-256 `D4E8DF7558698317FAC4950C06D6AB817F0C6E1A818CBD496BE368413D6B5419`. Release check: 0 debug
manifest mentions and no `DebugManeuverGallery` / `DebugActions` / `DebugShizukuPreview` strings in
the dex; `PrivilegedService` count 644, `MapsLayersAccessibilityService` 1319, `UiPalette` 694,
`ThemeArtKt` 3913; retired theme names 0. On the attached phone the release installed over USB at
15:27; the Ride tab's Dash Preview and the Dash tab's home frame showed the smaller, left-shifted
bike with clear space at the right rim and no overlap with the clock, media card or status row,
the Blue Hour hero/card remained intact, and Full was still the selected home detail. Both
accessibility services are enabled, `stay_on_while_plugged_in` is 0, Android night mode is the
owner's default (`cmd uimode night yes`), no crash/ANR appeared, and `/sdcard` temp files were
removed. The app was left on the Dash tab with Blue Hour and Full selected.

## Phone check and measurement caveat — 28 Dec 2026

Release installed over USB at 15:01 on the attached Nothing Phone. Full, City and Minimal were exercised
through their UI bounds and the simulator was run and stopped cleanly. The final state is the Dash tab
with Blue Hour and Full selected. Both accessibility services are enabled, `stay_on_while_plugged_in` is
0; Android night mode was restored to the owner's normal dark-mode default (`cmd uimode night yes`)
after testing, no crash/ANR appeared in logcat, and temporary `/sdcard` files were removed.

Short foreground measurements were taken warm, with the screen on and the app visible:

| State | Total PSS | Total RSS | Bitmap malloc + non-malloc | CPU samples (one-second `top`) |
| --- | ---: | ---: | ---: | --- |
| Idle Dash/Blue Hour foreground | 115,860 KiB | 248,344 KiB | 6,258 KiB | 0, 0, 0, 2, 0% |
| Simulator ride, ~8 s after start | 117,495 KiB | 235,984 KiB | 13,035 + 162 KiB | 7.6, 4.0, 9.0, 8.0, 8.0% |
| Simulator ride, ~43 s after start | 139,880 KiB | 261,388 KiB | 30,899 KiB | 7.4, 6.0, 8.0, 5.0, 6.0% |
| Six seconds after End ride | 111,790 KiB | 231,420 KiB | 11,787 KiB | 3.7, 0, 0, 0, 0% |

The `RideService` service stopped when the ride ended. Bitmap allocation rose during streaming and fell
after stopping; a later idle sample reclaimed to about 6.2 MiB bitmap in an earlier pass, so this is
unreclaimed frame garbage rather than proof of a persistent leak over a 43-second run.

These numbers are **not directly comparable with the Stage 1 baseline**: the baseline process reported
only 692 KiB EGL/graphics while this installed build reports 28,176 KiB EGL even at idle, meaning the
screen/surface state differed. The foreground simulator sample also shows more CPU than the baseline
2–4% samples. Do not present these as a measured PSS/CPU win or regression. Before using memory/CPU as
a release gate, re-capture the baseline and current build in the same awake, foreground/background and
screen-on/off states, and keep the empty/cold, warm-idle and post-ride states separate. Real-ride battery,
thermal and sustained stability checks remain in `RIDE_CHECKLIST.md`.

## Matched-colour studios and mode re-layering (28 Dec 2026)

Owner-requested scope: the ten Guerrilla themes other than Blue Hour receive matched-colour real-bike
studios in Full, and their City/Minimal layers shift down one step (Full studio → City = previous Full
sky → Minimal = previous City with full info); Blue Hour and the five Heritage themes keep every asset
and render path unchanged.

Memory and work bounds:

- 30 new WebP resources, 1,480,052 bytes total on disk/APK (32 files / 1,616,870 bytes including
  Blue Hour's untouched 136,818-byte pair): 20 full studio files (stages 27,402–38,238 bytes,
  sprites 96,876–111,234 bytes; 1,398,674 bytes) plus 10 compact card previews (`_card.webp`,
  6,600–9,382 bytes each, 81,378 bytes total). No Base64, no retained encoded bytes, no new service,
  thread, timer, database, sensor or collection field; `ThemeStudioArt` holds one volatile `Entry?`
  with the active theme id, two `Bitmap`s and two lazily created `ImageBitmap` wrappers.
- One decoded full pair per theme: 800x610 ARGB sprite (1,952,000 B) + 1052x600 ARGB stage
  (2,524,800 B) = **4,476,800 B**, the same decoded footprint as Blue Hour's pair, and only for the
  active theme. Switching decodes the new pair before dropping the old reference, so the transient
  peak is two pairs (~8.95 MB); at rest the previous theme is released. `ThemeStudioArtTest` verifies
  lazy identity, replacement on switch, no long-lived payloads and exact dimensions/allocation
  within a 1.6 MB total-budget guard instead of per-file byte pins.
- Steady-state drawing adds two `drawBitmap` calls per Full frame (stage, then sprite at the shared
  `(278, 96.35)` / `0.316` placement, aliased from `BlueHourStudioLayout`) using the renderer's
  existing scratch `Rect`/`RectF`/`Paint`; no gradients, shader rebuilds, allocations or decodes are
  added per frame. City and Minimal never touch `ThemeStudioArt` at all — they reuse the pre-existing
  `paintSky`/`paintHorizon`/`paintRings` or `paintSkyGradient` paths.
- **Cards (post-review fix):** the first pass only drew the studio on the selected card, which made
  cards change artwork on tap. All ten Guerrilla cards now draw a baked 448x448 preview from
  `ThemeStudioCardArt` (lazy, cached once per id, opaque ARGB 802,816 B each = **8,028,160 B** for
  all ten) plus the existing Compose scrim; no separate motif draw happens for studio cards. Opening
  the Dash tab therefore holds the ten previews (7.66 MiB) plus the active theme's full pair for the
  hero (4.27 MiB) = **11.93 MiB**, plus Blue Hour's lazy pair (4.27 MiB) once its card is composed =
  16.2 MiB; the worst-case mid-switch peak is about 20.5 MiB. That replaces the rejected alternative
  of caching ten full pairs (42.7 MiB) or an LRU that re-decodes on scroll. Non-studio cards (Blue
  Hour Atelier, five Heritage) keep their exact previous paths.
- Cleanup in the same pass: removed the now-unreachable traced Guerrilla vector art (~2,300 lines:
  `DashRenderer.paintGuerrilla`/`drawGuerrilla450`/`drawBikeWheel`/`drawBikeCaliper`/`trailStratum`
  and the `ThemeMotif.GUERRILLA` branch of `ui/ThemeArt.drawMotifMark`, which every shipped theme
  bypassed via the Blue Hour or studio path), removed the `studioScene` flag, duplication of photo
  anchors, stale chips/tags (`STUDIO`, `Mark Studio bike`), wrong `DashMode` blurbs and unused
  imports; tests dropped 20 encoder-byte pins, tautologies, a duplicate supports test and a bogus
  comparison, and added `ThemeStudioCardArtTest` + `ThemeCardStudioRenderTest` (selected vs
  unselected studio card interiors pixel-identical).
- Assets were generated offline with Python/PIL (`tailgunner-studio/make_studios.py`,
  `make_cards.py` and cutout scripts under the session temp folder, not shipped in the repo).
  Scripts use only the listed tools; no runtime image generation, network call or new dependency was
  added to the app.

Verification: 267 tests in 31 suites, 0 failures/errors/skips, Lint "No issues found."; release APK
20,519,265 bytes, SHA-256 `ABAAE008D8F03D5809D433A4BDB74BEE94483153C22674885968B985B633B3F1`; debug APK
25,361,889 bytes, SHA-256 `35CDF4DBB61A863B7250E9813B35AF549B5F3F087DF4EC204CC2AEDE2C61CC04`.
32 resource files total (1,616,870 B): Blue Hour's 136,818 B pair unchanged + 1,480,052 B for the ten
studio themes. Release dex/manifest checks: 0 debug mentions/gates, retired names 0, `PrivilegedService`
644, `MapsLayersAccessibilityService` 1319, `paintGuerrilla`/`drawGuerrilla450`/`drawBikeWheel` 0
(removed), `ThemeArtKt` 161 (was 3933). Off-device sheets reviewed at 526x300 and phone width for all
ten themes in Full, City and Minimal and for the phone hero/card (selected and unselected), plus Blue
Hour/Heritage invariance.

Phone check: release installed over USB (`adb install -r` success, 20,519,265 B); both TailGunner
services (MapsLayers accessibility + Dash notification listener) stayed enabled, `stay_on_while_plugged_in`
is 0, night mode is `yes`. The handset re-locked on its short screen timeout before the on-device
screenshot walk-through, so visual confirmation of the Dash-tab cards on the phone is pending an
owner unlock. No fresh PSS/CPU/thermal measurement was taken for this asset pass; the earlier phone
measurements above still apply to the pre-studio build. Treat on-device memory, first-open decode
latency of the ten card previews and Dash-tab scroll smoothness as pending verification after the
unlock. No new photographic theme beyond the owner-requested scope was added; step 7 of the
implementation order still stands for any further theme work.

## Implementation order

1. Capture the baseline above.
2. Remove retained artwork encoding overhead and avoid per-frame static-scene work where proven useful.
3. Add bounded Ride Health and stale-state handling inside existing service/render paths.
4. Add event-driven recovery with conservative backoff; no new packets or polling service.
5. Validate low-cost presentation modes and existing Auto day/night behaviour without sensor polling.
6. Repeat the same phone measurements, then profile a real ride with the owner.
7. Do not add another photographic theme until steps 1–6 are satisfactory.

## Maps hand-off stability (28 Dec 2026)

To stop the phone/dash alternating between Google Maps and the app: take-overs are verified in the
system task list before `mapsOnDash` is set, notification loss is debounced 2.5 s before a
give-back, and failed moves drop to the theme home with one bounded retry (5 s) before automatic
retries pause until the next navigation or **Project Maps now**. Give-backs verify their move with
one quick retry. The retry/grace rules live in pure `MapsHandoff` and are pinned by
`MapsHandoffTest`. No new service, thread or timer is added beyond the existing `ride-maps-actions`
executor; the monitor still runs on its existing 500 ms tick, and a move attempt on that executor takes
at most ~3 s only when it has to verify a move. The steady task-list watchdog is 30 s (was 5 s), so
confirming Maps is still on the hidden display spawns `am stack list` twice a minute instead of twelve
times; notification loss still hands back in 2.5 s and stale maps are flagged by the 2 s frame
watchdog. Build (with the decode/memory tuning below): 271 tests in 32 suites, 0 failures, Lint
"No issues found."; release APK 20,519,265 bytes, SHA-256
`E144E396C531775A9C4F3395459045341708D4004566802D65AFE8142B4A1C23`; debug APK 25,361,889 bytes,
SHA-256 `FF96A9D487060EECC9DC709C41BE6208310A39954352284696892F3EEA6DC281`. The build was installed on the
phone at 20:06:30 on 28 Dec and ran cleanly, but the live hand-off has not yet been exercised with a
real navigation start/end; watch `RideService`/`TailGunnerPrivileged` logcat for a single
`moved to hidden display` per navigation start and no repeating `maps hand-off:` warnings.

## Decode, memory and background-cost tuning (28 Dec 2026)

An independent read-only review of the new studio/hand-off code found the steady-state draw path lean
(two cached `drawBitmap`s per Full frame, volatile lock-free cache fast paths, no per-frame bitmap
allocations or decodes, event-driven notification listener) and three real cost items, all fixed here:

- **No bitmap decoding on the UI thread.** `ActiveThemeHero` and `ThemeCard` now fetch the studio pair
  or card preview through `produceState` + `withContext(Dispatchers.IO)` while drawing only
  already-decoded artwork (`ThemeStudioArt.peek` / `ThemeStudioCardArt.peek`); until it arrives the
  cheap palette scene fills the card/hero (normally a frame or two, invisible once cached). The
  Dash canvas already decoded on the render/service thread, and the active pair is pre-warmed by the
  hero after a theme tap. No new thread pool, service or timer: this uses the app's existing coroutine
  dispatchers. `ThemeStudioCardArtTest` covers `peek`, `release` and lazy reload; the card render
  regression test still requires selected/unselected interiors pixel-identical.
- **Card preview RAM is released while hidden.** `ThemeStudioCardArt.release()` clears the ten
  448x448 previews (8,028,160 B / 7.66 MiB) on Activity `ON_STOP` (for example while Maps or the dash
  is in front of a ride) and the cards reload lazily on return. While the app is foreground on the
  Dash tab the bounded footprint is unchanged: 7.66 MiB previews + 4.27 MiB active studio pair +
  4.27 MiB Blue Hour pair if visited = ~16.2 MiB worst case, transient ~20.5 MiB during a studio
  switch; in the background only the active pair(s) remain for the dash renderer. ARGB_8888 is kept
  deliberately for both opaque sets (no RGB_565 banding on dark studio gradients). `release()` is
  guarded by the same monitor and clears in place; `ThemeStudioCardArtTest` covers `peek`,
  `release` and lazy reload.
- **Faster steady watch on Maps.** The `am stack list` process spawn during projection is now once
  every 30 s (`MapsHandoff.TASK_CHECK_INTERVAL_MS`, pinned in `MapsHandoffTest`) instead of every 5 s:
  2 process spawns/min instead of 12. Hand-off verification polls remain bounded (250 ms, 1.5 s cap)
  and only run during a take-over/give-back, with at most two automatic take-over attempts.
- **Cleanup:** removed the ten unreachable studio vector motif branches left in `ui/ThemeArt.drawMotifMark`
  (~7 KB of dead drawing code; `DashRenderer.paintMotif` keeps them because City mode uses them),
  dropped unused locals, made `ThemeStudioCardArt.supports` unnecessary (the cache validates ids in
  `image()`), refreshed the studio docs and corrected the PERF resource total wording (30 new WebPs
  1,480,052 B; 32 files / 1,616,870 B including Blue Hour's pair).

Unchanged and verified: 32 WebP resources stored as-is in the APK (1,616,870 B, ~7.9% of the
20,519,265 B release APK; no PNG fallbacks, Base64 or unused assets), no new SharedPreferences keys,
databases, files, services, timers or runtime image generation; release dex/manifest checks still show
0 debug gates/retired names and `paintGuerrilla`/`drawGuerrilla450`/`drawBikeWheel` 0. The remaining
18.36 MB of the APK is the deliberately unshrunk release dex (`PrivilegedService`), untouched by this
pass. Build: **271 tests in 32 suites, 0 failures/errors/skips, Lint "No issues found."** Reviewed
sheets regenerated (all 10 studio themes in Full/City/Minimal and the phone hero/card sheets; the
unselected card now matches the selected one pixel-for-pixel). On the attached phone on 28 Dec at
20:06–20:09 (release installed over USB, process stable, crash buffer empty) the Dash tab showed every
Guerrilla card with its matching bike studio. Short warm idle spot checks gave PSS 127,792 KiB
(RSS 239,996 KiB, graphics 35,044 KiB) with Acid Bloom active; 115,423 KiB PSS after switching to
Blue Hour with CPU 0.0/1.0/0.0/0.0% over four one-second samples; battery 34.0 °C, thermal status 0.
Leaving the app (HOME/ON_STOP) dropped PSS to 74,616 KiB and graphics from 35,096 to 1,972 KiB;
returning raised them to 81,280 KiB / 9,152 KiB as lazy loading resumed. These are idle spot checks on
a warm, charging phone, not a controlled before/after or a sustained ride measurement; the earlier
controlled-baseline caveat still stands. The Maps hand-off fix is installed but awaits a real
navigation hand-off log check.

## Relic Bronze studio rework (28 Dec 2026)

Owner-directed artwork-only pass on the `bronzepatina` (Relic Bronze / Peix Bronze) studio. After
rejecting the teal verdigris vault, the warm bronze arch, the cast-bronze plate wall with stripes
and the masked hero-relight previews (over-warm paint), the owner chose the plain **Relic Monolith**
key art. Only three classpath resources changed, regenerated offline with Python/PIL
(`tailgunner-studio/make_studios.py`, `make_cards.py`, `review_studios.py`; scripts stay in the
session temp folder, not in the repo):

- `bronzepatina_stage.webp` 57,318 B (was 34,896 before the rework and 49,742 in the rejected
  intermediate), `bronzepatina_studio.webp` 103,132 B (unchanged from the sprite used in the
  monolith previews; 100,582 before the rework), `bronzepatina_card.webp` 10,620 B (was 7,824).
  Current resource totals: 32 WebP files / 1,644,638 B (Blue Hour pair 136,818 B untouched; the
  other 29 studio files untouched); ten card previews 84,174 B. Net APK growth vs the pre-rework
  build is 27,768 B (~0.14% of 20.55 MB). Resource totals quoted in the sections above are from
  their respective earlier builds; these are the current figures.
- **No runtime cost added.** No Kotlin/Java source, manifest, service, layout or dependency changed;
  asset dimensions are identical, so the decoded footprints are unchanged: stage 1052x600 ARGB
  (2,524,800 B), sprite 800x610 ARGB (1,952,000 B, active theme only via the single-entry
  `ThemeStudioArt` cache), card preview 448x448 ARGB (802,816 B each in `ThemeStudioCardArt`). The
  renderer still issues exactly two cached `drawBitmap` calls per Full frame (stage + sprite at the
  shared `(278, 96.35)` / `0.316` placement), with no per-frame allocations, shader rebuilds, extra
  decodes, new files, preferences, threads, timers or background work; first-frame decode in the UI
  stays off the main thread as before. The new background is a single pre-baked WebP (no extra
  gradient/shape draw calls).
- **Verification:** `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed with **271 tests
  in 32 suites, 0 failures/errors/skips, Lint "No issues found."** (asset budget tests remain green:
  studio resources under the 1.6 MB cap, cards 84,174 B under the 120,000 B cap, all 448x448 opaque).
  Debug APK 25,419,285 B, SHA-256 `E5DA3A8A75183E0F754EAF7D250B016CDF6CB825260196277667F54BFAE0CCAE`;
  release APK 20,547,037 B, SHA-256 `958BB09D6F02E6B50C8611026137C4EA5C770FE56B4E5F67923C52E64F631641`.
  This is an asset-only change; the release dex/manifest gate counts are unchanged from the
  previous release (0 debug mentions/gates, retired names 0, `paintGuerrilla` / `drawGuerrilla450` /
  `drawBikeWheel` 0, `PrivilegedService` 644, `MapsLayersAccessibilityService` 1319,
  `AmbientWeather` 279, `UiPalette` 703, `ThemeArtKt` 166).
- Off-device sheets regenerated and reviewed: `mock-guide-bronzepatina.png`, card preview,
  `mode-sheet-bronzepatina.png` (Full shows the monolith stelae and the plain Peix Bronze bike;
  City and Minimal unchanged), `phone-bronzepatina.png` (hero and selected card show the monolith
  stage with the plain bike; adjacent cards unchanged). The rejected intermediate files remain
  backed up in `tailgunner-studio/backup-bronzepatina-rework/`; the pre-rework teal files are no
  longer in the app.
- Phone check: installed over USB on 28 Dec at 21:07 (`lastUpdateTime=2026-12-28 21:07:31`, process
  stable, no crash). The Ride tab's Dash Preview on the handset showed the new Relic Bronze monolith
  stage and plain bike at round-dash size (21:08 clock, live media card, `Ready to connect` / 90%
  status); the Dash tab card screenshot was blocked by the phone's short display timeout locking the
  screen, so the card was verified off-device (`phone-bronzepatina.png`, `bronzepatina_card.webp`).
  Night mode yes, `stay_on_while_plugged_in=0`, both services still enabled, no `/sdcard/gd_*` temp
  files; owner preferences were not reset. No new PSS/CPU/thermal measurement was needed for an
  artwork-only change; the earlier measurements apply (same decoded sizes and same per-frame draw
  calls). No K1G, stream, encoder, crop, pacing, firmware-safety, service or manifest code changed.

## Phone UX polish pass (28 Dec 2026)

Design polish for the phone shell only (header, tabs, buttons, chips, cards, round-dash preview).
No change to `DashRenderer.kt` drawing, stream invariants, K1G, crop, pacing, themes, templates,
classpath assets, services, manifest or dependencies.

- **What changed.** New `ui/StudioGlyphs.kt` draws four 22 dp Canvas tab glyphs (road, Tripper dial,
  notes, faders) and a 38 dp `BrandMark` dial tile; `AppHeader` uses the emblem plus an animated
  outline status pill; `BottomTabs` is a gradient glass capsule with an accent-tinted active pill,
  animated icon/label colours and `selectable` + `Role.Tab` merged semantics; `PrimaryButton` and
  `GhostButton` add a 90 ms press-scale, top highlight and soft accent shadow / glass fill; `Chip`
  gets a 42 dp minimum touch height and animated colours; `ThemeCard` animates its selected border;
  `RoundDash` adds a cached accent halo and a machined glass rim with top sheen; the active theme
  hero eyebrow is shortened to one line for Guerrilla; toasts get a tinted icon disc.
- **Runtime cost.** All animation is finite and user-triggered (`animateColorAsState` 160-220 ms,
  press scale 90 ms) with no infinite transitions, shaders rebuilt per frame, or idle work. The
  round-dash halo and rim use `drawWithCache`/static `Canvas` draws; the glyphs are small vector
  paths (no bitmaps, fonts or libraries); no new files, preferences, permissions, services, timers or
  background threads. The only new code-size cost is a few KB of Kotlin/Canvas paths: release APK
  20,579,805 B vs 20,547,037 B (+32,768 B, ~0.16%), resources unchanged at 32 WebP / 1,644,638 B.
  On-phone warm spot check on Dash/Relic Bronze: PSS 114,221 KiB, RSS 234,856 KiB, graphics
  34,100 KiB, battery 36.0 C - within the earlier 115-128 MB idle range.
- **Verification.** `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed with
  **273 tests in 33 suites, 0 failures/errors/skips, Lint "No issues found."** (new
  `PhoneChromeRenderTest`: 2 tests covering tab selection/semantics and Ride chrome review sheets
  `chrome-ride-{bluehour,bronzepatina,cobaltcrest}.png`). Debug APK 26,585,147 B, SHA-256
  `A42EED2E3D5B18460C8516812E956EEF6D17B5BA55100FDE3CB32768FDAEB685`; release APK 20,579,805 B,
  SHA-256 `7A14F65DAB10EA875AD3C5CC7FB84D339644241A2D11A0F82C63D5DDB4478A24`. Release dex hunt:
  debug test hooks 0, `paintGuerrilla` / `drawGuerrilla450` / `drawBikeWheel` 0.
- **On the phone.** Installed over USB 28 Dec 21:21 (`lastUpdateTime=2026-12-28 21:21:23`, process
  stable, no crash). Checked all four tabs on the handset: Ride showed the branded header, glass-rim
  round-dash preview with the live Relic Bronze monolith bike and the new tab glyphs; Dash showed the
  one-line hero eyebrow and studio cards; Media and Setup showed the updated chips and controls
  legibly. Left on the Dash tab (owner's Relic Bronze / Full selection), night mode yes,
  `stay_on_while_plugged_in=0`, both services enabled, no `/sdcard/gd_*` temp files. The same
  real-ride checks listed below remain pending; this pass adds no behaviour to exercise there.

## Dashboard layout fixes (28 Dec 2026)

Two follow-up layout corrections after the UX polish pass, both artwork/layout only:

- **Idle hint centred.** `DashRenderer.paintHome` used `hintX = 228` for Blue Hour (a legacy
  offset to clear the old drawn motif) and `263` for the other themes, leaving the hint off-axis on
  Blue Hour and overlapping the photographic bike tail on the studio themes. The accent rule and
  `Ready when you are` are now fixed at `x = 263` (clock axis) for every theme, with the rule at
  `y = 120.4..123` and baseline `y = 138` in the empty band between the date and the bike. The same
  draw path feeds the app home preview, the Wallpaper preview and the real dash stream.
- **Preview rim clipped.** `RoundDash`'s glass rim outlines the full visor circle, whose lower arc
  escaped the 526x300 preview box and crossed the Wallpaper card's helper text and button (and the
  Ride card status line). `Modifier.clipToBounds()` on the preview layer now clips the halo and rim
  to the frame; nothing else changed. New `PhoneChromeRenderTest.roundDashRimStaysInsideItsFrame`
  renders the preview on white and asserts zero non-white pixels below and beside the frame.
- **Verification.** `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **274 tests in 33
  suites, 0 failures, Lint "No issues found."** Debug APK 26,585,159 B, SHA-256
  `0A27AEAD7D7A79E3373A008E245AC3F297E1A5E28FC38DE6F7664F9D0384E96E`; release APK 20,579,805 B,
  SHA-256 `0F890D03CB8E6773F0E7B2902E74E12A9C785F1AF6E2A66D95E0B388B1EFE718`. Installed over USB
  at 21:33 (`lastUpdateTime=2026-12-28 21:33:47`); the screen had locked by then so final visual
  confirmation is from the regenerated `mode-full-*-idle.png` / `chrome-ride-*.png` sheets and the
  pixel guard. No new runtime cost (one static text/rule draw, one existing clip).

## Main-screen hint alignment (28 Dec 2026)

Small layout follow-up on the Ride (home) card: the status dot under the round preview was inside
the text column, so `Ready when you are` started 13 dp right of the detail line. The dot now sits
in its own top-aligned gutter (6 dp dot + 10 dp gap) and both text lines share one left edge; the
running phase and fps/kbps readout use the same row. No runtime cost; no other screen changed.
`testDebugUnitTest assembleDebug assembleRelease lintDebug`: **274 tests in 33 suites, 0 failures,
Lint "No issues found."** Debug APK 26,585,767 B, SHA-256
`A4C7729EB03EFFDA5764E4C121BF0B33953920988E2D1F7248B1FD5054E711FB`; release APK 20,579,805 B,
SHA-256 `A0E776E601D8AC2B597FC60F020DBB027245956462AFE331D122EE571ED4F305`. Installed over USB at
21:40 (`lastUpdateTime=2026-12-28 21:40:01`); the phone was locked at install time, so the row was
confirmed in the regenerated `chrome-ride-*.png` sheets.

## Theme consistency pass (28 Dec 2026)

Phone-UI-only consistency pass; the dash renderer's per-theme clock faces, dash themes and
classpath assets are unchanged.

- **One phone type system.** `TailGunnerTheme` now passes the single immutable `PhoneTypography`
  (Roboto Sans weight ladder) to MaterialTheme instead of building a type scale from `theme.face`.
  Serif and Mono themes no longer restyle the app's font family; hero/card names no longer apply a
  per-theme family; hero names are single-line ellipsis guarded.
- **Uniform wording.** Blue Hour now uses the same five studio chips and `STUDIO` card tag as the
  other ten photo themes. All 16 blurbs are <=45 characters and fit two card lines without
  ellipses, keeping the paint names. Heritage keeps its five drawn-sky descriptors.
- **Legible Heritage heroes.** A cached horizontal scrim (0.74 -> 0.34 -> transparent over 80% of
  the width) sits under the existing bottom gradient in every `ActiveThemeHero`, so heritage scene
  lines no longer cross titles.
- **Runtime cost.** One shared `Typography` replaces per-theme construction; one static gradient
  rect is drawn per hero. No new fonts, assets, dependencies, threads, timers or preferences;
  resources unchanged at 32 WebP / 1,644,638 B.
- **Verification.** `testDebugUnitTest assembleDebug assembleRelease lintDebug`: **277 tests in 34
  suites, 0 failures, Lint "No issues found."** New `PhoneTypographyTest` (3 tests) locks all ten
  text styles to the unified sans family/weight ladder, bounds card blurbs at 46 chars, and checks
  the dash still exercises all five theme faces. Debug APK 26,583,891 B, SHA-256
  `EDF525D3DCA95EDFBDDEC3B99D56EE69177812CF361891736143B1A89444CAB2`; release APK 20,579,805 B,
  SHA-256 `E5D2432384934F9D0B15D8C0F7446E26D48E9055502F0C0A9A8B42645DD954C9`. Installed over USB at
  21:48 (`lastUpdateTime=2026-12-28 21:48:09`); the phone had locked by then, so the pass was
  reviewed in regenerated `phone-{id}.png` sheets (Blue Hour, Relic Bronze, Graphite Pulse, Gilded
  Madras: identical sans type, clean two-line card blurbs, heritage heroes no longer struck through).

## Smooth theme switching (28 Dec 2026)

Fixes the horizon-line flash when selecting a studio theme on the Dash tab.

- **Cause:** the hero decoded the next studio WebP off-thread, but the theme committed
  immediately; for a frame or two the empty entry fell back to the palette scene, which drew a
  horizon line before the studio stage arrived.
- **Fix:** `DashTab.chooseTheme` now pre-decodes the theme's studio pair on `Dispatchers.IO` (or
  pre-warms Blue Hour's lazy pair) and commits `AppSettings.setTheme` only after the art is cached,
  guarded by a monotonic request token so rapid taps commit only the latest theme. Heritage themes
  commit immediately. `ThemeArt.drawThemeCardScene`'s studio fallback is now a calm palette wash
  with no horizon line. `ActiveThemeHero` reveals each committed theme with a 220 ms fade + 8 dp
  lift (`Animatable`, FastOutSlowInEasing); existing tab/chip/card colour animations are unchanged.
  The shortened blurbs were also corrected to real em dashes and a real multiplication sign, with
  test guards.
- **Cost:** one extra background decode on the existing IO dispatcher per uncached switch (the
  single-entry cache still holds one theme pair), one 220 ms compositor-only reveal per switch, no
  new thread pools, services, timers, assets, preferences or idle work. Release APK stays
  20,579,805 B; resources unchanged (32 WebP / 1,644,638 B).
- **Tests:** new `ThemeSwitchTest` (3 tests): studio selection decodes/caches before commit; rapid
  taps commit only the latest choice with matching cached art; studio fallback has no
  horizon-line row jump. `testDebugUnitTest assembleDebug assembleRelease lintDebug`:
  **280 tests in 35 suites, 0 failures, Lint "No issues found."** Debug APK 26,594,823 B, SHA-256
  `1E45332F3823265E7BB6B1C7B3A2963F65EEA934A07A05284A341EE37803A879`; release APK 20,579,805 B,
  SHA-256 `2FFDA7190361BD7A79CE6373418295406010EFD8BCCAE5097C4C4F8BF65FB835`.
- **On the phone:** installed 28 Dec 22:01 (`lastUpdateTime=2026-12-28 22:01:38`), phone unlocked.
  Switched from the owner's Olive Squadron to Porcelain Ice on the Dash tab and back: the hero
  arrived with full studio art, no horizon flash, consistent type and real em dashes; the
  Wallpaper preview showed the clipped rim and aligned hint rows. Phone left on the Dash tab with
  Olive Squadron selected, night mode yes, `stay_on_while_plugged_in=0`, both services enabled, no
  `/sdcard` temp files.

## Theme-switch scroll stability (28 Dec 2026)

Fixes the "snap scroll" when selecting a theme on the Dash tab.

- **Cause:** the entire Dash tab scrolls as one Column, and `ActiveThemeHero` changed height per
  theme: one-line vs two-line blurbs (+17 dp) and 2-row vs 3-row chip FlowRow (+29 dp). Changing a
  theme near the top resized the content above the tapped card and shifted everything below it;
  the 8 dp reveal lift added to the perceived movement.
- **Fix:** hero blurb is pinned to two lines (`minLines = 2, maxLines = 2`); the chip FlowRow gets
  `heightIn(min = 3 * (13.sp.toDp() + 10.dp) + 12.dp)` measured against the live font scale so
  every theme occupies the same three-row chip slot; card blurbs keep a two-line block too. The
  hero reveal is an opacity-only 220 ms fade (no translation). Scroll state and behaviour are
  untouched; every card stays 166 dp.
- **Verification:** new `ThemeLayoutStabilityTest` composes the real `ActiveThemeHero` for all 16
  themes at 360 dp and 412 dp and asserts identical measured heights (0.01 px tolerance) - it
  fails against the old layout. `testDebugUnitTest assembleDebug assembleRelease lintDebug`:
  **281 tests in 36 suites, 0 failures, Lint "No issues found."** Debug APK 26,596,375 B, SHA-256
  `9B6F8E700E652001818A2CCB8FD044B3E131FAA52E36039C42F6BAA7EBB87CC9`; release APK 20,579,805 B,
  SHA-256 `6276F63E04CA6AB8D96336769B6CB68AA3E65284347F6297E4708DC5B1B60019`. Installed over USB at
  22:16 (`lastUpdateTime=2026-12-28 22:16:43`); the phone's notification shade was open and in use,
  so it was left untouched after install; night mode yes, `stay_on_while_plugged_in=0`, both
  services enabled, no `/sdcard` temp files. No runtime cost: one min-height constraint and a
  compositor-only alpha animation.

## Album art on the dash (28 Dec 2026)

New automatic Now Playing home mode, off-switchable in Media tab ("Album art on the dash", default
on, key `album_art_on_dash`).

- **Rendering:** `DashRenderer.paintHome` returns early through `paintNowPlaying` when
  `FrameState.nowPlaying` is true: stretched 64x36 cover wash (or theme wash placeholder), bottom
  scrim, cached radial accent underglow, 218x218 square sleeve, washed backdrop/sleeve shadow,
  frosted capsule with fitted `Title ? Artist` (precomputed widths via `NowPlayingText.fit`),
  2 px accent progress hairline (no knob) or live dot when duration is unknown, paused dim + glass
  pause badge, and an equaliser placeholder tile when art is absent/stale. No clock or status row.
  Navigation still wins, calls/toasts are still last; toggle-off frames are pixel-identical to the
  previous renderer.
- **Data:** `MediaInfo` adds `positionMs/durationMs/playbackSpeed/positionAtWallMs` from
  `PlaybackState` + metadata `METADATA_KEY_DURATION`; `CompanionBus.albumArt` adds `stage` (560x560),
  `backdrop` (64x36) and `accent`. `AlbumArtStore` decodes the stage/backdrop/accent only when
  `stageWanted` and keeps a separate access-order stage LRU capped at 2 (older stages dropped from
  RAM when replaced); `dropStages()` clears them when the toggle is turned off or the UI stops
  while no ride is running; `reset(evictCache=true)` clears on media end. No new threads/executors:
  the existing single `album-art` worker does the extra work.
- **Cost:** when the toggle is off: zero extra decodes, zero stage memory and the old draw path
  unchanged. When on: one stage decode per track (~1.2 MB + 9 KB wash + accent ints; <= ~2.4 MB
  for the two-entry LRU), one text-fit computation per metadata change, 5-7 cached drawBitmap/
  drawRoundRect calls per frame, no per-frame allocations, blur or text measuring. A 1 Hz preview
  tick runs only while music is actively playing, album mode is on and no ride is running; the
  real dash stream already evaluates frames at <= 6 fps. Exact 526x300 frame, 6 fps ceiling, K1G,
  RTP pacing and firmware rules are untouched.
- **Tests/build:** `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed with **289
  tests in 37 suites, 0 failures/errors/skips, Lint "No issues found."**; new `NowPlayingTest`
  (8 tests: accent extraction/fallback, caption fitting, progress extrapolation/pause/unknown
  duration, snapshot gating, store stage gating/drop, renderer takeover across modes, paused/
  placeholder differences, call/toast precedence, review sheets `nowplaying-*.png`). Debug APK
  26,644,943 B, SHA-256 `4984242331A1E7F054DD15EAB279C3E36492D4AA112BE1090D24F5BFB63D4C47`;
  release APK 20,628,957 B, SHA-256
  `C98ACFAE29CCBD5A20D96A6D69BC2B764881E46E0A21E55775020318B6876013`. Phone reconnected at 23:47; release APK installed over USB
  (`lastUpdateTime=2026-12-28 23:47:40`, process launched). The handset was locked
  (`mDreamingLockscreen=true`), so on-device multi-track visual verification is pending unlock;
  night mode yes, `stay_on_while_plugged_in=0`, both services enabled, no `/sdcard` temp files.

## Studio finish: launcher icon, splash and About (29 Dec 2026)

Presentation-only pass; no runtime, service or protocol changes.

- **App icon:** the first dial/gauge adaptive icon was rejected by the owner; replaced with the real
  Blue Hour dash. `drawable-nodpi/ic_launcher_foreground.png` (432x432, 81,454 B, transparent) shows
  the 09:41 clock above the actual Twilight Blue bike sprite, kept inside Android's 66 dp safe zone;
  `ic_launcher_background.xml` gives the radial navy studio ground. `ic_launcher_monochrome.xml` is
  a single-colour bike + clock line mark for Android 13 themed icons. The unused `icon_bg` colour
  was removed.
- **Splash:** `drawable-nodpi/ic_splash_icon.png` (432x432, 94,657 B) is the matching circular navy
  plinth with clock + bike; wired through the existing `windowSplashScreenAnimatedIcon` attr over
  the `ink_black` window background.
- **About:** compact Setup card (BrandMark emblem, `TailGunner`, `Tripper companion ? 1.0.0`,
  `Local only` pill, local-only tagline, credits for TripperDash++ PolyForm Noncommercial 1.0.0,
  better-dash Apache-2.0, Kotlin, AndroidX, Material 3, Shizuku, Robolectric tests, non-affiliation
  note) ahead of Safety & scope.
- **Cost:** two small PNG drawables (~176 KB total) plus vectors; no new code paths, libraries,
  permissions, services or background work.
- **Verification:** `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed with **289
  tests in 37 suites, 0 failures/errors/skips, Lint "No issues found."** Debug APK 26,652,225 B,
  SHA-256 `09826301F4838D382944EA5F7C1FD8D828FE53BE5974A2051D20AC6C90B0D68D`; release APK
  20,804,081 B, SHA-256 `D889AC39D008335A71C09593532B74ECD978525AC8E98D3C5F30A5943A376751`.
  Icon masks and splash reviewed in `studio-finish/app-icon-preview.png`. Installed over USB on
  29 Dec 00:33 (`lastUpdateTime=2026-12-29 00:33:11`); phone was locked, so on-device visual check
  of the launcher icon, splash and About card is pending unlock. Night mode yes,
  `stay_on_while_plugged_in=0`, both services enabled, no `/sdcard/gd_*` temp files.

## Visual sprint (29 Dec 2026)

UI-only polish pass on the phone app; DashRenderer, stream, K1G, RTP, assets and services untouched.

- **Ride tab:** 2-gate readiness ring (Shizuku + notification access; simulator shows 2/2) in the
  Dash preview header, `N OF 2` until complete, ellipsised label / non-wrapping pill, full-width
  Start ride with a compact 54 dp `SquareIconButton` (internal size, Role.Button, haptic), calm
  green `Allowed` labels for granted permissions, and a glass-tile `Nothing playing` empty state
  in Media.
- **Dash tab:** active-theme hero is standalone above the Themes card; shorter Themes subtitle.
  Theme switching still pre-decodes art off-thread before committing (no fallback/horizon flash)
  and fades the new hero in over 220 ms.
- **Chrome:** cards gain a 1 px top highlight; PrimaryButton, BottomTabs selection and ThemeCard
  taps emit KEYBOARD_TAP haptics through LocalView (system-respecting, no permission).
- **Cost:** one small Canvas ring, one vector glyph and static gradients; no new threads, timers,
  services, permissions, preferences, files or assets; no per-frame allocation. Resources
  unchanged; release APK 20,820,465 B (+16,384 B vs previous release).
- **Verification:** `testDebugUnitTest assembleDebug assembleRelease lintDebug` passed - **289 tests
  in 37 suites, 0 failures/errors/skips, Lint "No issues found."** Debug APK 26,663,041 B, SHA-256
  `804C33F57BD038BCE11D8E57DFE74E065742D8A5CF5E3E57C64A886EEF7FC932`; release APK 20,820,465 B,
  SHA-256 `CC9E940A6F6FC21A28C808569C320858BEFA6DBB35B53FE4AAF7F02F5F66968F`. Regenerated
  `PhoneChromeRenderTest`/`PhoneUiRenderTest` sheets reviewed. Installed over USB on phone
  <phone-serial> (phone locked at install, on-device screenshot pending unlock). Fresh-eyes
  read-only subagent review found no blockers and five polish issues, all fixed before the final
  build (2-gate readiness, `N OF 2` label, font-scale overflow guards, SquareIconButton sizing and
  role, unused import). Final release installed over USB at 2026-12-29 01:11:57, phone locked.

## Visual sprint II - hero, motion and media (29 Dec 2026)

Second UI-only polish pass completing the phone visual toolkit. `DashRenderer.kt`, stream, K1G,
RTP, assets, services, permissions and preferences are unchanged.

- **Motion system:** new `ui/Motion.kt` defines shared tokens (90 ms press, 180 ms state, 260 ms
  entrance, 280 ms tab slide, 26 ms stagger capped at 236 ms) and a `LocalReduceMotion` flag read
  from the system animator scale and refreshed on `ON_RESUME`. Press scales, chip/border/status
  colour tweens, tab slide, crossfades, stagger, equaliser and chrome hide all collapse to zero
  duration when animations are removed.
- **Chrome and navigation:** BottomTabs now uses a sliding active pill measured from the four tab
  bounds; it snaps on first layout/rotation and only slides on selection changes. Each tab keeps
  its own scroll state inside the Crossfade (fixing a first-frame jump to the incoming tab's
  offset), and the 74 dp glass bar overlays the content, hiding after an 18 dp scroll down and
  returning on a scroll up, near the top, or on tab change. Content keeps a 108 dp bottom gutter.
- **Ride hero:** `RidePreviewHero` puts the round visor edge-to-edge inside a 24 dp card, with a
  slim 16 dp readiness ring and a floating opaque theme-glass strip over the lower edge. While
  riding the strip carries 42 dp FPS and kbps arcs. The On the dash card replaces StatTiles with
  three 58 dp weighted arcs (FPS / target kbps / live kbps), a thermometer glyph plus thermal
  headroom bar, tiny horizontal bars for sent / key acks / frame acks, an Outside row and a Ride
  lock state. No layout change outside the card.
- **Dash tab:** the long Themes subtitle moved behind a 48 dp info control with
  `stateDescription` Expanded/Collapsed. Theme cards stagger once on the first visit per launch
  (`entranceReveal`); later visits skip the replay. Hero swatches and chips follow the 220 ms
  fade at +30 ms / +60 ms. A dashed-arch + plus empty state appears when no wallpaper is saved.
- **Media tab:** the old Now Playing card is replaced by a full-bleed 338 dp album-art header
  with adaptive accent sampled off the UI thread (24x24 downscale + single `getPixels` into the
  existing `NowPlayingAccent`), top/bottom scrims, track-change Crossfade, a progress hairline
  with `ProgressBarRangeInfo` semantics (1 Hz tick only while playing and resumed), and a compact
  glass transport capsule with 44 dp previous/next buttons and a 56 dp play/pause button with a
  press-scale haptic. The empty state has a frosted panel with a six-bar equaliser that pauses
  when not resumed or when motion is reduced, plus one primary `Open music app` action.
- **Micro-details and accessibility:** CardBox accepts a `Modifier` and paints a 1 px inner top
  highlight; ThemedBackdrop adds 520 faint film-grain dots; header status words shortened
  (`Sim`, `Linking`) so the headline never truncates on 360 dp; permission rows keep a fixed
  92 dp / 42 dp confirmation slot and emit a CONFIRM haptic when a permission flips to Allowed;
  chips and theme cards expose selected state to TalkBack; InfoDot has a 48 dp target; live stats
  use tabular numerals and non-wrapping labels.
- **Cost:** two small Kotlin source files (`Motion.kt`, `Instruments.kt`); no new dependencies,
  assets, resources, permissions, services, threads (accent uses `Dispatchers.Default`), or
  preferences. The equaliser and progress tick only run while the Media tab is resumed; the
  backdrop grain runs once per theme draw; accent sampling allocates one 24x24 bitmap off-thread.
  Release APK 20,935,153 B (+115,688 B vs the previous visual sprint).
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed:
  **296 tests in 39 suites, 0 failures/errors/skips, Lint "No issues found."** Added
  `MotionTest` (3 tests: thresholds, reset/top, stagger bounds) and `PhoneVisualRenderTest`
  (4 tests: empty Now Playing + Open music action, playing cover/progress/transport toggles,
  no-cover accent fallback, ride hero idle + live arcs), writing `media-*.png` and
  `ride-hero-*.png` sheets. A fresh-eyes read-only subagent review and a second follow-up review
  found no blockers; their majors/minors were fixed before the final build (reduce-motion
  refresh, per-tab scroll inside Crossfade, fixed-width permission slot, selected/expanded
  semantics, off-thread accent sampling, indicator first-layout snap, equaliser pause, 18 dp
  density-aware hide threshold, thermometer glyph, InfoDot 48 dp target).
  Debug APK 26,761,013 B, SHA-256
  `86FCE56C3C178CD7417A5C9CB0AC8A170B8388CCA7BC536FD322FB7EC66FE13D`; release APK 20,935,153 B,
  SHA-256 `0AE470CCF22901093B944B76ABE1F11ED9BDE0DB0D2DF7A1BCECAFD96D7C12FB`. Installed over USB
  on the unlocked phone at 2026-12-29 01:40:36; on-device checks confirmed the full headline,
  Ride hero strip, slider tab bar, scroll-hide on Setup, empty Media state, simulator live ride
  (ON DASH pill, FPS/KBPS arcs, live simulator stats) and End ride; simulator mode restored off
  and no `/sdcard/gd*.png` temp files left behind.

## Visual toolkit closeout (29 Dec 2026)

Presentation-only closeout of the remaining phone-UX toolkit items; DashRenderer, stream, K1G,
RTP, services, assets and preferences untouched.

- **Three-gate readiness:** the Ride hero meter now shows three segmented arcs and `N OF 3` /
  `3/3 READY` for Shizuku, notification access and battery exemption (simulator counts as 3/3).
  It sits in the floating strip while idle, keeping the clock and rim clear; live arcs replace it
  while streaming.
- **Editorial hero moment:** `ActiveThemeHero` gains a ghosted 118 sp `450` watermark behind the
  live stage, and the theme-open reveal now pairs the 220 ms fade with a 0.985→1.0 scale; swatches
  and chips keep their 30/60 ms stagger. Hero height stays theme-invariant (tested).
- **Material feedback:** `ThemeCard` gains a 90 ms press scale and `Role.Button` with its existing
  haptic; the active tab pill uses a slightly brighter gradient/rim (the temporary shadow layer
  was removed after it rendered a rectangular patch on the device); the Ride hero top labels sit
  in quiet glass chips.
- **Hold to end:** a running ride replaces the plain End button with `HoldToEndButton` — hold
  0.8 s while the ring and fill progress, CONFIRM haptic, early release cancels; TalkBack's click
  action ends immediately and reduce-motion skips the animation. Verified on the phone: a tap
  left `RideService` running, a 1.1 s hold stopped it cleanly.
- **Tests/docs:** `MotionTest` (3) and `PhoneVisualRenderTest` (6, including segmented labels and
  hold-control semantics/tap-cancel) bring the suite to **298 tests in 39 suites, 0 failures,
  0 skips**; Lint **"No issues found."** Debug APK 26,786,749 B, SHA-256
  `DEC5E0E6DBD8D0345481D0435C0C7034333E0D31B634D493255266DE47CB1A9C`; release APK 20,951,537 B,
  SHA-256 `C779825F7CC48F87E6AB96356540702DEE840263CE9749E18AAE3A56265C8133`. Installed on phone
  <phone-serial> at 2026-12-29 01:54:42; on-device portrait checks covered the clean Ride hero
  (3/3 strip, Start ride), Dash hero watermark/info dot, simulator live arcs, hold-to-end
  tap-vs-hold behavior and restored simulator off. Auto-rotate was temporarily paused for
  portrait captures and restored to 1; `/sdcard` temp files cleared.

## Dash preview purity fix (29 Dec 2026)

Correction after the Ride hero overlays hid the very frame they were previewing.

- **Pure visor:** `RoundDash` now draws only the raw 526×300 frame clipped to the field-measured
  hardware glass circle (centre 262,263, radius 264 from `PreviewGlass`, matching `DashRenderer`'s
  reference; the frame clips the 2 px left / 1 px top overhang exactly as on the bike). Removed the
  accent halo, glass rim gradient, top highlight, fake placeholder scene, `DASH PREVIEW` chip,
  `PREVIEW`/`LIVE` pill, floating strip, readiness ring and FPS/KBPS arcs from the visor area.
- **Info below:** `RidePreviewHero` keeps the visor as its own edge-to-edge `CardBox(padding=0)`
  with no children other than `RoundDash`; readiness, phase, detail and live arcs moved to a
  separate card underneath.
- **1:1 source:** while riding, the preview uses only `ride.preview`, the service's actual latest
  published frame (no idle fallback while waiting); idle still renders through the same
  `DashRenderer` at 526×300. `Image` uses `ContentScale.FillBounds` and the pure clip only.
- **Tests:** `PreviewGlassTest` rewritten for 262/263/264; `PhoneVisualRenderTest` adds a
  no-overlay bounds test (all info labels must start below the visor) and a four-quadrant pixel
  test (inside-glass quadrants match the source untinted; top frame corners/outside frame stay
  white). `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed: **300 tests in 39
  suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,773,729 B, SHA-256
  `917C05DED21EF540FCB1BFC6F5062323C8C8A7DE49C69BBBBF8D7ECA8315158F`; release APK 20,935,153 B,
  SHA-256 `E8693F74E4ED98D9558CEDA6C64B31EB32B0D161898FAD88EEC60A21806DFBCD`. Installed over USB
  on phone <phone-serial> at 2026-12-29 02:08:14. On-device checks: idle visor showed only the
  raw frame with the info card below (3/3 ready, Standing by); simulator live showed the
  service's actual frame with live arcs below (`gd8-live.png`); hold-to-end stopped the service
  and simulator mode was restored off; `/sdcard` screenshots cleared.

## HD album art, liquid glass and fitted visor (29 Dec 2026)

Presentation-only phone pass; dash renderer, stream, crop constants and services untouched.

- **Fitted dash preview:** `RidePreviewHero` now places `RoundDash` 14 dp inside its 24 dp glass
  card (`rideVisorCard` / `rideVisor` tags), keeping the exact 526x300 aspect ratio and hardware
  glass crop (`PreviewGlass` centre 262,263 radius 264). Nothing is zoomed or cropped differently;
  the visor simply sits completely inside the rounded rectangle with margin all round. The info
  panel stays below.
- **HD Now Playing art:** `NowPlayingLayout.STAGE_PX` 560 -> 1080 (1080x1080 ARGB_8888, about
  4.4 MB per cached stage, LRU 2) and `AlbumArtStore.request` now always requests the stage
  (`stageWanted = true`), decoupled from the dash album-art toggle so the Media tab stays HD even
  when dash art is off. `visibleStage` feeds `MediaTab`; 128 px tiles remain for the dash
  renderer and are no longer stretched full-bleed. The dash toggle no longer calls `dropStages`;
  ON_STOP still releases stages when not riding and reloads on resume.
- **Liquid-glass transport:** the Now Playing capsule is a 92 dp rounded glass slab that repeats
  the header art behind itself, blurred (`Modifier.blur(22.dp)`), tinted with theme/accent
  gradients and edged with a specular white gradient plus top highlight. Previous/next are white
  glass controls (`RoundIconButton(onGlass = true)`), play stays accent, and the progress hairline
  is white-to-accent2. Crossfade, haptics, semantics (`Album art`, `Playback progress`,
  `Pause`/`Play`, `Previous`/`Next`) and reduce-motion handling are preserved.
- **Tests:** `testDebugUnitTest lintDebug` - **301 tests in 39 suites, 0 failures/errors/skips,
  Lint "No issues found."** Added `rideVisorIsInsetInsideItsCardWithoutDistortion` (visor 768 px
  wide at xhdpi inside an 824 px card with 56 px total vertical padding) alongside the pure-visor
  no-overlay and quadrant pixel tests; `NowPlayingTest` stage-size checks follow `STAGE_PX`.
  Sheets `media-playing-*.png` and `ride-hero-visor-clear-*.png` regenerated.
- **Build + device:** debug APK 26,778,281 B SHA-256
  `CB89D3367E1228F31AFCCC72B958FF9C2CE3865EBDCD1D12449CD05614B75FBE`; release APK 20,935,153 B
  SHA-256 `DC09ADC9F231603E89BF555E7183CA299F110AF1173BFE35A2ED417FF15F5599`; installed over USB
  2026-12-29 02:25:42 on `<phone-serial>`. On-device verified idle Ride with the inset visor, a
  real Spotify track (`Still Wiz`, Wiz Khalifa) as a crisp 1080 px header with liquid-glass
  capsule on Media, no RideService left running, simulator off and `/sdcard` temp cleared.

## Individual liquid-glass controls and uncut visor (29 Dec 2026)

Follow-up correcting two issues on the 02:25 build; presentation only.

- **Uncut visor:** `PreviewGlass` returned to the inscribed circle centre 263,263 radius 263
  (tangent to the top, left and right edges; bottom bounded by the 526x300 frame). The earlier
  262/264 reference overhung the left frame edge by 2 px, which the frame clipped into a straight
  vertical chord down the lower-left of the preview. The same 526x300 frame is clipped with no
  zoom or extra crop, now without any vertical cut. `PreviewGlassTest` covers 263/263/263 and
  asserts every scanline stays inside the side edges; inset, no-overlay and pure-frame pixel
  tests pass unchanged.
- **Liquid glass only on the controls:** removed the 92 dp enclosing capsule. The progress
  hairline now sits bare over the header scrim, and Previous, Next and Play/Pause are three
  independent circular glass buttons (`LiquidGlassButton`: 48/62/48 dp). Each button clips a
  blurred copy of the exact album art region beneath it, with a light tint and specular sweep rim;
  play keeps the accent tint. `RoundIconButton` and `TransportPlayButton` were removed as dead
  code. Semantics (`Previous`, `Next`, `Pause`/`Play`), haptics, press scale, crossfade and
  reduce-motion behaviour are preserved.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **301
  tests in 39 suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,772,773 B SHA-256
  `A7063698175C75000C113584FB73EBD67641DBCE2283562E48EEAD68CAFABAD0`; release APK 20,935,153 B
  SHA-256 `F3FA9850D232B9FDACF1ADDAEBC56C3F08514D78A49E9A02EF0037121154D57B`; installed over USB
  2026-12-29 02:39:25 on phone <phone-serial>. On-device Ride preview showed the smooth uncut
  arc and the Media tab showed HD album art with the three individual glass buttons; simulator
  mode off, no RideService running, `/sdcard` temp cleared.

## Dial ranges, Maps projection and glass/wallpaper reverts (29 Dec 2026)

Phone UI follow-up; stream, encoder, K1G and wallpaper crop maths are untouched.

- **UI-only dial maxima (`GaugeScale`):** the FPS dial now fills across 0-6 fps (dash firmware
  ceiling from `StreamMode`), TARGET/LIVE bitrate dials across 0-400 kbps (REau's reference
  ceiling, above Smooth's 380 kbps), and the thermal bar across 0-55 °C. These constants live in
  `ui/Instruments.kt` with a comment and `GaugeScaleTest` stating they are display scales only:
  never sent over K1G/RTP, never used to configure streaming. The old made-up 60 fps / 4000 kbps
  scales were removed from both the Ride info strip and the On the dash card.
- **Maps projection control:** the On the dash card now leads with a `MapsProjectionControl`
  (Guerrilla dash / This phone) showing live `ON DASH` / `ON PHONE` state and calling the existing
  `RideService.projectMaps` / `returnMaps` actions. It is enabled only for a real ride with
  Shizuku ready and active navigation (or Maps on the dash), and explains what is needed otherwise.
  Replaces the old conditional buttons that disappeared in simulator or when automatic projection
  was off; `autoProject` in Setup is unchanged.
- **Visor badge swap:** the Preview/Live pill now sits on the visor card's top-right corner;
  3/3 READY sits at the right of the info panel row.
- **Liquid glass and wallpaper reverted:** per owner request the attempted glass upgrade (drop
  shadows, caustic/glint layers, enlarged 50/64 dp buttons) went back to the previous individual
  buttons (48/62/48 dp, blurred cover behind each circle, light tint, sweep rim). The wallpaper
  experiment (`WallpaperPreview`, the shared `wallpaperCrop()` helper and `WallpaperCropTest`)
  was also removed completely; the Dash tab Wallpaper card again shows `RoundDash(preview, theme)`
  with the dashed-arch empty state when no wallpaper is saved, and `DashRenderer.drawWallpaper`
  keeps its original inline crop maths.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **305
  tests in 40 suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,785,461 B SHA-256
  `ACD4D154DD4973FB4BBE0EF98280DE135DA15289A138F879F31F7F9CD37850DB`; release APK 20,951,537 B
  SHA-256 `A6E9D9884FD23E06D23B95A2CFC0516333D5D392370C65A5820BAB5025FFF99C`. Robolectric sheets
  reviewed for the badge swap, gauges, projection control and reverted glass buttons. Installed
  over USB on phone <phone-serial> at 09:51:51 and smoke-checked on device: pure visor preview
  (clock and live media card, no overlays), PREVIEW/LIVE pill on the card corner, `3/3 READY` in
  the info panel, reverted individual glass buttons with real Spotify HD art, restored Wallpaper
  card (`RoundDash` preview plus dashed-arch empty state), and a simulator ride showing the Maps
  projection control (disabled with hint) and the 6 fps / 400 kbps / 55 °C dials. Ride ended,
  simulator back off, no RideService running, temp `/sdcard` files removed.

## Swipeable tabs, hold wipe and UI polish (29 Dec 2026)

Phone UI follow-up; stream, encoder, K1G and wallpaper renderer untouched.

- **Progressive tab pager:** the four tabs now live in a `HorizontalPager`
  (`beyondViewportPageCount = 1`) replacing the Crossfade. Each page keeps its own remembered
  scroll state. Swiping drags both pages 1:1 with the finger and snaps by distance or velocity;
  tab taps call `animateScrollToPage` (instant `scrollToPage` under Remove animations). The
  settled page syncs back to the saved `tab` state. `TabPagerTest` drags a pager halfway and proves
  `currentPage + currentPageOffsetFraction` tracks continuous position before settling on the
  next/previous tab.
- **Bottom tabs:** the active pill follows the pager continuously during drags; standalone
  `BottomTabs` keeps its previous animated path for tests.
- **Hold to end:** the fill wipe now grows from the left edge (was centred) inside the same
  rounded 54 dp shape, linear 0.8 s hold, fast ease-out cancel, keeps the `Ending…` state once
  completed and resets on a fresh press; accessibility click unchanged.
- **Dash preview card height:** the info row always reserves the two trailing 42 dp gauge slots
  so idle and live states have identical height; FPS/KBPS arcs no longer make the card grow when
  a ride starts. `MetricArc` now scales with font scale up to 1.35x (capped so three dials plus
  Ride lock fit a 360 dp row) and ellipsizes labels; `GaugeScaleTest` covers the scale helper.
- **Theme palette line:** `AccentRule` accepts an explicit `UiPalette`, and `ThemeCard` passes its
  own palette so each card's colour rule reflects its theme (Blue Hour blue-gold, Porcelain Ice
  blue-white, etc.). `ThemeCard` now uses `selectable` with `Role.RadioButton` for selected
  semantics.
- **Maps projection:** replaced the two always-visible destination chips with the live state pill
  (`On dash` / `On phone`) plus one contextual action button (`Move maps to the dash` / `Return
  maps to phone`) enabled only when the action is possible, with the same explanatory hint.
  `GhostButton` gained an `enabled` state. Tests updated.
- **Now Playing hairline:** while playing and resumed, the progress hairline advances every 33 ms
  from the extrapolated wall-clock position, read only inside the Canvas draw lambda so the card
  does not recompose; semantics keep the coarse 1 s progress. Accent still travels inside the
  track crossfade.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **308
  tests in 41 suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,794,089 B SHA-256
  `263F2DC12A5AB8150F7C3071BDA19BD6BD9B98EAA345776845AF9C445EB4403`; release APK 20,951,537 B
  SHA-256 `57666CB4BEF2A20178DA4F404C2266BEEB5FF67DDC6824E1A95359398A0D178A`; installed over USB
  on phone <phone-serial> at 10:38:35. Robolectric sheets reviewed for distinct theme palette
  lines and identical idle/live Dash preview card heights. On-device smoke check was blocked by
  the phone's lock bouncer. No RideService started; temp files removed.

## Compact Dash tab, landscape two-pane and accessibility closeout (29 Dec 2026)

Phone UI follow-up; stream, encoder, K1G, wallpaper renderer and dash canvas untouched.

- **Dash tab:** theme shelves are now accordion headers collapsed by default (one open at a
  time). Expanded grids are real `LazyColumn` rows (`columns = 3` wide, 2 normal, 1 under
  360 dp), so cards and their studio preview decodes happen only as rows approach the viewport;
  `ThemeStudioCardArt` keeps its per-process cache and still releases on ON_STOP. `DashTab` now
  owns a `LazyListState`; ChromeAutoHide derives its scroll signal from that list. `ThemeCard`
  height scales with font scale up to 1.35x. Film grain in `ThemeArt` is rendered once into a
  256 px repeating shader tile instead of 520 circles per backdrop redraw.
- **Landscape / large screens:** at >= 600 dp wide the app uses a vertical `SideTabs` rail, a
  compact `AppHeader` and width-capped pages (Ride two-pane 840 dp, Dash 900 dp with 3 columns,
  Media 620 dp, Setup 760 dp). The Ride tab becomes two independently scrolling panes: visor,
  status and Start/Hold-to-end + Setup on the left; setup warnings, simulator and live On the
  dash diagnostics on the right. The bottom bar (and its auto-hide) is replaced by the rail,
  which keeps role Tab + selected semantics and haptics. `WideLayoutTest` verifies it in a
  933x420 dp landscape config and writes `wide-ride-landscape.png`.
- **Reduced motion + accessibility:** pager fling uses a zero-duration snap when Remove animations
  is on (tab taps already jump); a light `CLOCK_TICK` haptic fires when a swipe settles on a new
  tab (not on tab taps). Pager pages expose `paneTitle`; shelf headers are Buttons with
  Expanded/Collapsed state; ThemeCards stay RadioButton-selectable. At >140% font the header
  stacks the title on its own full-width row, RidePreviewHero moves its gauges to their own fixed
  row so status text stays readable and the card height stays identical idle/live,
  NowPlayingCard grows to 1.25x, ThemeCard to 1.35x, and tab labels ellipsize.
  `AccessibilityAuditTest` renders core chrome + Now Playing at 320 dp/200% font
  (`a11y-320dp-2x-font.png`, `a11y-nowplaying-2x.png`).
- **Theme accent line pixel test:** `ThemePaletteLineTest` renders a Blue Hour card under the
  active Porcelain Ice theme and asserts its capsule contains Blue Hour blue + gold and not the
  active accent. `ThemeSwitchTest` now expands shelves first, checks Expanded/Collapsed
  semantics, and writes `dash-compact-collapsed.png` / `dash-compact-expanded.png`.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **314
  tests in 44 suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,894,889 B SHA-256
  `CB46B8ADB335095AF40493C76E31AB8EADB6A7A11C937D1354642C2169BC5674`; release APK 21,017,073 B
  SHA-256 `B5D2F55FB3E8291EB91BC1299D606F3800741B4FBC6AD4765EB26962CB4073F0`; installed over USB
  on phone <phone-serial> at 11:40:20. Robolectric sheets reviewed (dash compact
  collapsed/expanded, wide ride landscape, 320 dp/2x chrome and Now Playing). On-device smoke
  check: portrait swipe Ride→Dash moved the bottom pill and settled; the compact Themes card
  stayed collapsed until tapped, then expanded with distinct palette lines per card; landscape
  rotation showed the SideTabs rail, compact header and two-pane Ride (visor left, Start ride +
  Simulator/On the dash right); a real ride start showed the live state waiting for dash Wi-Fi,
  and holding Hold to end stopped RideService. Simulator off, rotation restored to automatic
  portrait, no RideService running, temp `/sdcard` files removed.

## Media and Setup two-pane landscape (29 Dec 2026)

Phone UI follow-up; stream, encoder, K1G and wallpaper renderer untouched.

- **Media landscape:** `MediaTab` is now wide-capable. At >=600 dp it renders two independently
  scrolling panes: Now Playing card on the left; On the dash (album art toggle), Calls on the dash
  and Stick controls on the right. Portrait stacking is unchanged. The wide Media page is
  width-capped at 960 dp.
- **Setup landscape:** `SetupTab` renders two panes: Shizuku helper, Permissions and Streaming on
  the left; Bike & link, About and Safety & scope on the right. Portrait order is unchanged; the
  wide Setup page is width-capped at 960 dp.
- **App shell:** Media and Setup page wrappers now choose the wide layout (filled pane row, no
  outer scroll) or the portrait scroll column with its 108 dp bottom spacer, matching Ride; a
  toast sits above the pane row in wide mode.
- **Tests/sheets:** `WideLayoutTest` adds `landscapeMediaUsesTwoPaneLayout` and
  `landscapeSetupUsesTwoPaneLayout` at 933x420 dp, asserting `mediaWideLayout` / `setupWideLayout`,
  visible Now playing / On the dash / Calls on the dash and Permissions / Bike & link, and writing
  `wide-media-landscape.png` and `wide-setup-landscape.png`.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **316
  tests in 44 suites, 0 failures/skips; Lint "No issues found."** Debug APK 26,932,081 B SHA-256
  `B34D71720870FB85C9C6EB695489A68031C8DF6E13A4D5493148D12AB5CD9090`; release APK 21,049,841 B
  SHA-256 `5F26EDCC8FCE3E363D8CBF4DAA0D9CECA721332235F6EA54A32C768822919673`. Robolectric sheets
  reviewed (`wide-media-landscape.png`, `wide-setup-landscape.png`). The phone disconnected from
  ADB during the build, so this release is not installed yet; the previous 11:40:20 build remains
  on the phone.

## Single quick-launch row, any-app picker and stick quick launch (29 Dec 2026)

- **Default & visibility:** Spotify (`com.spotify.music`) is the default quick-launch app. The
  manifest `<queries>` declares Spotify, YouTube Music, Apple Music and Amazon Music packages plus a
  launcher-app MAIN/LAUNCHER intent query and an https VIEW intent, so installed apps (Spotify
  included) are visible on Android 17 without `QUERY_ALL_PACKAGES`. `QuickLaunchApps` replaces the
  fixed `MusicApp` helpers with package validation, launcher-activity resolution
  (`queryIntentActivities` filtered to this package, avoiding a work-profile chooser), label lookup,
  real app-icon loading and the sorted list of every launchable app.
- **Empty Now Playing:** the equalizer and big-four grid are gone. It is now a compact glass-note
  idle card: a glass circle with a music note, `Nothing playing`, a short explanation and
  `Open music app` (opens the chosen quick-launch app when available, else the system music picker).
- **Media → On the dash:** quick launch is integrated directly under `Album art on the dash` inside
  the existing `On the dash` card. It adds a `Quick-launch from the stick` toggle; when on, a
  liquid-glass `QuickLaunchGlassRow` shows the chosen app's real icon, name,
  `Quick launch · tap to open` and an inline `Change ›` pill. Tapping the main area opens the app;
  `Change` opens the picker. When off, the row is hidden and stick down keeps the old re-centre
  path. The separate Dash quick launch card and all big-four tile components were removed.
- **Any-app picker:** `QuickLaunchAppPickerSheet` is a full-screen in-activity overlay above the
  app chrome (not a separate Dialog window) with the blue glass bottom sheet, drag handle,
  title/description, glass search field and a lazy list of every installed launchable app (real
  icons, name, selected check; TailGunner excluded). Search matches label or package. It uses
  the activity's `imePadding()` so the sheet and filtered results stay above the keyboard.
  `AppSettings` stores `quickLaunchEnabled`, `quickLaunchPackage` and `quickLaunchLabel`; invalid
  package names are rejected.
- **Stick integration:** map-screen stick down (`0x15` → `StickAction.Recentre`) calls
  `RideService.launchQuickMusic(package, label)` when enabled. `PrivilegedService.launchActivity`
  (AIDL method 16) validates a component (`pkg/activity`, max 300 chars) and runs
  `am start -n <component> -f 0x10200000` as the shell user, bypassing the dual-profile chooser
  while the app is backgrounded. The simulator ride now optionally binds the Shizuku helper when
  ready so its `Down (15)` chip exercises the same path; if no helper is available it falls back to
  the explicit own-profile launch Intent. Missing app shows a `... is not installed` toast. The
  Media Stick controls card shows `Quick launch <label>` (or `app not installed`); the simulator
  chip is `Down (15)`.
- **Tests/sheets:** `MusicAppsTest` covers Spotify default, package validation and persisted
  settings with invalid-id rejection. `MusicQuickLaunchUiTest` covers installed app discovery,
  explicit own-profile component resolution, the glass row open/change + not-installed state,
  picker search and selection, and the MediaTab `On the dash` integration + picker state update.
  Sheets reviewed: `media-quicklaunch-bluehour.png`, `media-empty-bluehour.png`. Concept-only
  render tests were deleted.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **323 tests
  in 46 suites, 0 failures/skips; Lint "No issues found."** Final debug APK 27,032,501 B SHA-256
  `23041045D1D194065C2952064B2806FBD1D3C96CAC0ED102C172EF7E8FCAD2EB`; release APK 21,099,161 B
  SHA-256 `17CC3D3F26159DEC617F9A54F174474F8A7BFE80D0558B897D76076968C3558B`. On-device checks on
  the debug build over wireless ADB (<phone-ip>:<adb-port>, Nothing A069P, Android 17): Spotify row
  showed the real icon; picker opened all launchable apps, filtered `spot` to Spotify with the
  keyboard open and the sheet above it, picking Spotify updated the row; a simulator ride with the
  helper bound logged `stick quick launch: com.spotify.music ... viaHelper=true opened=true` and
  opened Spotify's MainActivity directly with no Personal/Work chooser; Hold to end stopped the
  ride. The final release APK was installed over wireless ADB on the phone at 14:29:11 the same day
  (same signing certificate; package flags show the non-debuggable release build) and the final
  state was checked on it: Simulator mode switched OFF (header `READY`, "526 × 300 stream cropped
  to the round glass"), Media → On the dash showed Album art ON, Quick-launch from the stick ON
  and the Spotify glass row with its real icon, no `RideService` running, rotation auto portrait
  (`user_rotation=0`), no working files left on `/sdcard`, and local temp captures removed.

## Stick controls rebuilt as Liquid Glass four-mode guide (29 Dec 2026)

- **Chosen direction:** after a nine-direction design exploration (all rendered sheets archived in
  `design/stick-controls/`, gallery in `index.html`), Media → Stick controls now uses the
  **01 Liquid Glass** deck in `app/src/main/java/com/tailgunner450/app/StickControls.kt`. The
  concept-only test composables and harness were removed after porting.
- **Structure:** the old five-section, 18-row KeyValue table is gone. Inside the existing
  `CardBox`/`SectionHead`, a glass mode rail switches between **Map · Media · Volume · Calls**;
  only the selected screen's gestures are shown (4 / 3 / 2 / 2 rows). Each row has a
  Compose-drawn gesture glyph badge, a micro caption and the action; hint-only behaviour lives
  in one muted footnote per mode.
- **Mode rail:** 48 dp minimum tab targets in a recessed glass track, selectable semantics
  (`Role.Tab` inside a `selectableGroup`) plus haptic tap. Selected pill colours animate with
  `GdMotion.STATE_MS` and go to 0 ms under reduce motion. At `fontScale > 1.15` or content width
  below 300 dp the rail wraps to a 2×2 grid so labels never truncate. Mode content crossfades
  with the same reduce-motion-aware duration.
- **Live Map → Down row:** resolves the live quick-launch choice — real 19 dp app icon + labels
  from `QuickLaunchApps`, `Re-centre · 3D live view` when quick launch is disabled, or
  `Quick launch · app not installed` when the package is missing. Updates when Change/picker
  picks another app. Selection survives configuration changes via `rememberSaveable`.
- **Theming:** no Blue Hour constants; surfaces, borders, selected pill, glyph badge and footnote
  all derive from `LocalUiPalette` / MaterialTheme tokens so the card follows every palette.
- **Tests:** new `StickControlsUiTest` (3 Robolectric tests) covers all four mode switches with
  selected semantics and row/footnote swaps, the three live Map → Down states (enabled + icon,
  disabled, not installed), and 2× font at 320 dp using the 2×2 rail with every mode reachable.
  `WideLayoutTest` now also asserts the Stick controls card and Map tab in landscape Media.
  Production review sheets: `stick-controls-bluehour-map.png`,
  `stick-controls-bluehour-media.png`, `stick-controls-2x-320dp-calls.png`.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **326 tests
  in 47 suites, 0 failures/skips; Lint "No issues found."** Debug APK 27,091,721 B SHA-256
  `601A523EB6695A34DA90E1CBCC11AF5503E259F0579D09B41F819D7DB1C11A81`; release APK 21,131,929 B
  SHA-256 `1D0E07B88C011025D78602AB71A61632F83E168D95D62E2D675912AC58DC0AE6`. The release APK
  was installed over wireless ADB on the phone (`<phone-ip>:<adb-port>`, Nothing A069P, Android 17)
  at 16:23:19 the same day; package flags show the non-debuggable release build. On-device checks
  on the release: Media → Stick controls rendered in Blue Hour with the glass mode rail; Map
  showed the real Spotify icon with `Quick launch · Spotify`; tapping Media, Volume and Calls
  moved the selected glass pill and swapped each mode's rows and footnote; tapping Map returned
  to the four-row Map stage; header showed `READY` with Simulator mode off at the time of the
  check; auto-rotation on with `user_rotation=0`; no `RideService` running; no temp files left on
  `/sdcard`.
- **Pre-publication cleanup (29 Dec, after the phone pass):** fresh-eyes cleanup pass: shared
  `rememberPressScale` in `UiKit.kt`, unified 1/2-row Stick controls rail with nullable live-row
  action, `parseStreamMode` removing a `!!`, `File` import, plus removal of unused constants, test
  hooks, fully-qualified names and unused imports. No user-facing behaviour changed. Rebuilt:
  **326 tests in 47 suites, 0 failures; Lint "No issues found."** Debug APK 27,088,129 B SHA-256
  `CA0075C35736F5CC134F2FBCC15328C196850A5309E00390FADA0DD1EC00D0AD`; release APK 21,131,929 B
  SHA-256 `FEBD5A4BA3D76F0256314ADE8BA22EAD58E76822D94FD325EBD884C3D7FF1CD6`. The on-device
  check above was on the pre-cleanup binary; the cleanup is behaviour-preserving and covered by
  the unit/UI/render suites.

## Liquid Chrome procedural studio and exact baked wallpapers (29 Dec 2026)

- **Original procedural art:** `quicksilver` (Liquid Chrome) no longer ships any photographic bike
  asset. `quicksilver_studio.webp`, `quicksilver_stage.webp` and `quicksilver_card.webp` were
  deleted (remaining photographic WebPs: 29; `ThemeStudioArt` now covers nine colours and
  `ThemeStudioCardArt` nine previews). `LiquidChromeArt.kt` holds one original AGSL
  `RuntimeShader` raymarching a liquid-chrome ring and two mercury droplets on a mirror-black steel
  floor in front of a brushed graphite wall, machined porthole with ten bolts and specular arcs,
  and an overhead linear LED. No third-party imagery or hand-drawn vector stand-in is used.
- **Live rendering:** `LiquidChromeBackdrop` compiles one `RuntimeShader` per UI thread, draws in a
  half-resolution layer scaled by the GPU at ~12 fps (83 ms step) and animates `iTime` for slow
  ripples, LED shimmer and drifting dust. Reduced motion holds `STATIC_TIME = 2.4f`; software
  canvases and tests show the baked PNG. `LiquidChromeArt.LiveShaders.draw` only accepts
  hardware-accelerated canvases and returns false otherwise.
- **Exact baked PNGs:** four original renders generated from the same shader are bundled in
  `app/src/main/resources/com/tailgunner450/app/`: `liquidchrome_dash.png` (526x300),
  `liquidchrome_hero.png` (1052x600), `liquidchrome_card.png` (448x448, shifted up for card copy)
  and `liquidchrome_mark.png` (192x192 circular crop). `DashRenderer.paintLiquidChrome` now blits
  `liquidchrome_dash.png` directly (no Compose rasteriser or vector scene); cards use
  `liquidchrome_card.png` and the hero/software fallback uses `liquidchrome_hero.png`.
- **Optional live dash wallpaper:** new `AppSettings.liveDashWallpaper` (default `true`) and toggle
  `Animated wallpaper on the dash` under Dash -> Home detail -> Full. `FrameState.liveWallpaper` +
  `livePhase` (seconds since boot modulo 600) feed `DashRenderer.paintLiquidChrome`: on the ride's
  hardware-accelerated encoder surface the single studio shader is painted directly at the normal
  6 fps cadence; on software canvases/tests, when toggled off, or if compilation/draw fails, the
  exact 526x300 PNG is streamed instead. Memory cost is one compiled shader (no extra bitmaps).
- **Live phone preview:** `DashRenderer.FrameState.transparentBackground` leaves the 526x300 preview
  canvas transparent for Full-mode Liquid Chrome, drawing only the clock/date/media/status overlay.
  `RideSession.previewLiveBackdrop` carries whether a published preview is overlay-only, and
  `RoundDash(liveBackdrop = true)` paints `LiquidChromeBackdrop` underneath in both the Ride tab's
  `RidePreviewHero` and the Dash tab's wallpaper preview. Idle previews use the same path via
  `liveProceduralBackdrop` in `renderIdleFrame`; a ride preview switches automatically to opaque
  PNG frames for navigation/maps, Now Playing takeovers, custom wallpapers, other themes or when the
  toggle is off. So the phone's dash preview now moves just like the stream.
- **Cards/hero:** `ThemeCard` shows the baked card with tag `LIVE`, no signature mark (it already
  carries the art). The hero chips read `Live Chrome`, `Raymarched Studio`, `Liquid Surface`,
  `Mirror Floor`, `Type Condensed`; the hero keeps its circular shader-crop mark. A 3D procedural
  bike prototype was evaluated during the sprint and rejected by the owner as off-style; all bike
  code/passes were removed, so the shipped studio has no bike and no floor overlay pass.
- **Artifacts:** `design/liquid-chrome/preview.html` (add `?live=1` to animate), `studio-hero.png`,
  `studio-dash.png`, `studio-card.png`, `device-hero.png`, `device-live-preview.png`, `README.md`.
  Off-device review sheets: `app/build/theme-sheet/phone-quicksilver.png`,
  `liquid-chrome-phone.png`, `liquid-chrome-card.png`, `liquid-chrome-dash.png`,
  `liquid-chrome-live-preview.png`, `mode-sheet-quicksilver.png`.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **334 tests
  in 48 suites, 0 failures/skips; Lint "No issues found."** Final debug APK 29,522,463 B SHA-256
  `BCD03697AF9C9B3372237DD58E8F1CEF2CAD7A4D8FE47B1948BC4F78D9454744`; release APK 22,180,251 B
  SHA-256 `E1264F63EBD5201AA915428CF148CF95AEF38E6DA015F80CD45D5D3F374F07F2`. The final release
  was installed on the Nothing A069P (Android 17) over USB at 22:10:17 (`lastUpdateTime`) and
  verified on device:
  - Liquid Chrome studio hero rendered via the live AGSL shader (`LIVE CHROME` chips, clean chrome
    ring + droplets + porthole + LED, no bike). Two captures 1.3 s apart showed 1,572 changed
    samples in the hero art region (slow ripple / shimmer live), with no `LiquidChrome` warnings.
  - Ride tab standing by (Simulator mode OFF, badge `READY`): the dash preview is now live as well
    - two captures 1.4 s apart showed 4,069 changed samples out of 31,850 in the preview region,
    with no `LiquidChrome` warnings. Dash -> Home detail shows the updated Full blurb and
    `Animated wallpaper on the dash` (checked, default on).
  - Simulator ride started at 6 fps in the earlier installed build: logcat showed
    `LiquidChrome: live dash wallpaper active: studio shader at 526x300, 6 fps` from the ride
    render thread (hardware encoder surface), while the software-preview copy logged the expected
    PNG fallback before the live-preview change. Stream reached 405+ video frames / 6 fps /
    278 kbps; Hold to end stopped `RideService` cleanly.
  - Final state: auto-rotation enabled, `/sdcard` + `/data/local/tmp` temp files removed, Gradle
    daemon stopped. The physical motorcycle dash was not available for a live dash-side check; the
    encoded 6 fps stream + render-loop log are the strongest on-device evidence off-bike.

## Nine bespoke procedural studio themes (29 Dec 2026)

- **What changed:** the nine Guerrilla 450 colours other than Blue Hour and Liquid Chrome
  (`cobaltcrest`, `waspseason`, `playanoir`, `gildedember`, `bronzepatina`, `ashfall`,
  `acidcanopy`, `scarletapex`, `apexnoir`) no longer share one recoloured official product-shot bike
  studio. Each colour now has its own original editorial studio still-life, authored as a
  self-contained WebGL1 fragment shader in `design/theme-studios/<id>.html` and baked offline:
  Porcelain Ice (porcelain flutes + cobalt glass ring), Hornet Voltage (yellow/carbon coil + violet
  arc), Ember Noir (obsidian shards + ember fissures), Molten Gilt (liquid-gold crescent + crimson
  lacquer sphere), Relic Bronze (bronze armillary + verdigris), Moss & Ash (basalt cairn + moss),
  Acid Bloom (emerald glass fronds + lime slash + cobalt shards), Redline Heat (carbon-red aero
  vane + heat-blued lip) and Graphite Pulse (graphite monolith + red ECG pulse). Blue Hour,
  Heritage and Liquid Chrome are untouched.
- **Pipeline:** `design/theme-studios/render.ps1` renders each shader through headless Chrome to
  `raw/<id>.png` at 1052x600 (2–27 s per scene); `bake_assets.py` bakes
  `{id}_stage.webp` (1052x600 RGB, quality 84) and `{id}_card.webp` (448x448 focal crop, quality 86)
  into `app/src/main/resources/com/tailgunner450/app/`. Source, review renders, contact sheet and
  device capture live under `design/theme-studios/`; all original under the MIT licence. The
  official bike sprites (`<id>_studio.webp`, nine files) and old stages/cards were removed.
- **App integration:** `ThemeStudioArt` is simplified to a single stage bitmap per theme
  (2,524,800 B decoded vs 4,476,800 B for the old stage + 800x610 sprite pair; single-entry cache
  drops the previous theme on switch). Each theme carries four unique hero chips and a focal point
  used for the circular hero roundel and card crop. `DashRenderer.paintThemeStudio` draws the
  single stage with soft top/bottom legibility scrims; `ThemeArt` cover-draws the stage for the
  hero, crops the focus for the mark and draws baked 448x448 card previews. Blue Hour, Liquid
  Chrome and Heritage paths are unchanged and still pinned by tests.
- **Resources / size:** `app/src/main/resources/com/tailgunner450/app/` now holds 20 WebPs /
  419,450 B total: Blue Hour pair 136,818 B untouched + 18 new studio files / 282,632 B (nine
  stages 166,682 B, nine cards 115,950 B). The replaced themes' 27 files were ~1,363,360 B, saving
  1,080,728 B on disk; clockwork card budget stays within 120 KB (115,950 B). Release APK fell from
  22,180,251 B to **21,098,030 B** (-1,082,221 B).
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed -
  **335 tests in 48 suites, 0 failures/skips; Lint "No issues found."** Final debug APK
  27,803,481 B SHA-256 `7ADE941C0031DA6BC3E288041B4442481A20F73F9D98E920F07029C7689C987D`;
  release APK 21,098,030 B SHA-256
  `E8FF9CD453022FA9FEA815015CFE43A3F15CE32BAFCA58755DAC025C10B04082`. Off-device review sheets
  `phone-<id>.png`, `mode-full-<id>-idle.png` and raw contact sheet confirmed nine distinct
  compositions and legible overlays. Final release installed over USB on the Nothing A069P
  (Android 17) at 23:16:23; on device the Themes grid expanded to show the new cards, selecting
  Relic Bronze switched the app palette/hero/preview, and selecting Liquid Chrome restored the live
  chrome theme; screen left on the expanded Dash grid with Liquid Chrome active, Simulator mode
  off, auto-rotation on. Device captures: `design/theme-studios/device-cards.png`.

## Live AGSL studio FX, reworked Porcelain/Ember, Blue Hour live atelier (30 Dec 2026)

- **What changed:** every animated theme now runs a hardware-only AGSL `RuntimeShader` FX pass over
  its crisp baked stage (`StudioFx.kt`): the nine studio themes plus Blue Hour. Ten single-pass
  programs sample the baked image (`uniform shader base;`) and add choreographed motion at 6 fps on
  the ride encoder canvas and ~12 fps (half-res, 83 ms step) in Compose hero/Ride/Dash previews:
  - Porcelain Ice — rebuilt art: a 270° spiral cobalt-glass wave curls over suspended faceted
    porcelain shards, ice bead and porcelain droplet above a frosted dark-glass disc. Live FX:
    refraction-wobble resampling in glass, UV-scrolled caustic bands, drifting specular sweep on
    porcelain, baked-flare twinkle, breathing glacial halo, plinth rim chase, aurora haze, frost/ice
    dust. `cobaltcrest.html`/raw/card rebuilt; chips updated.
  - Hornet Voltage — subagent AGSL: lens breathing, plasma ribbons around the arch, five segmented
    lightning strikes, enamel sweeps, plinth neon chase, sparks.
  - Ember Noir — rebuilt art: thick polished obsidian blades with Voronoi ember fissures on a
    two-tier basalt drum, smoke and ember practical. Subagent AGSL: 4-tap fissure bloom, travelling
    emissive pulse, rising embers, curling smoke, heat-haze shimmer, cool specular sweep.
  - Molten Gilt — subagent AGSL: two-tap refraction wobble only on gold, polar flow-mapped molten
    sheen/hot glints, orbiting clearcoat glint on the crimson sphere, halo breathing, gold dust.
  - Relic Bronze — subagent AGSL: rotating ring glints locked to metal, equator-bar glint,
    verdigris breathing, teal air haze/panel sheen, 24 s spotlight sweep, beam-lit dust.
  - Moss & Ash — subagent AGSL: three-layer cylindrical drifting mist, soft moving shafts, falling
    ash flakes + floating Lissajous motes, moss glimmer/dew.
  - Acid Bloom — emerald/blade pulse + travelling halo packet, leaf caustics, cobalt crystal breath,
    greenhouse wall mist, floating spores, swaying leaf shadows.
  - Redline Heat — heat-shimmer resampling, 6 s red pulse travelling the diagonal streak, carbon
    specular sweep, bay glow breathing, streak sparks.
  - Graphite Pulse — travelling ECG packet, 1.2 s double-thump glow, dial running lights, descending
    scan line, blueprint telemetry blips, cold-strip breathing.
  - Blue Hour — existing atelier rendered once to a cached 526x300 base on hardware then passed
    through the Blue Hour AGSL pass (breathing warm lamp/floor pool, drifting midnight haze, floor
    ripple resampling, paint sweep, cool/warm motes, star glints). Compose hero/previews now show
    the real Midnight Atelier via composed `bluehour_stage.webp` (1052x600) and `bluehour_card.webp`
    (448x448) built by `design/theme-studios/build_bluehour_stage.py`; Blue Hour cards show the
    bike photo instead of only a mark.
- **Wiring:** `DashRenderer.paintThemeStudio`/`paintBlueHour` draw the live pass when
  `liveWallpaper` is on and the canvas is hardware-accelerated; software canvases/tests/toggle-off
  fall back to the exact still (new unit test pins `liveWallpaper=true` == static for all ten).
  `LiveStudioBackdrop` powers the active hero, and previews go overlay-only
  (`transparentBackground`) with the live backdrop underneath, covering studio themes and Blue Hour
  as well as Liquid Chrome. Cold-start previews explicitly decode the active studio stage so
  `RoundDash` can composite it. The Home detail toggle subtitle now covers all live themes. `livePhase`
  in `RideService` wraps at 3600 s so every FX period divides the loop seamlessly.
- **Hero chips:** each studio theme carries four scene chips + one live-FX chip
  (`StudioFx.motionLabel`: Aurora Caustics, Live Arc Flicker, Ember Drift, Molten Flow, Rotary
  Glints, Mist Drift, Spore Bloom, Heat Shimmer, Pulse Sweep, Midnight Haze).
- **Private archive of retired photo themes:** the 27 original Royal-Enfield-photo-derived studio
  WebPs for the nine themes plus the two Blue Hour source WebPs (29 files, 1,500,178 B) were
  extracted from git commit 1128925 into
  `App Builds\TailGunner-PrivateArchive\royal-enfield-bike-studios\themes\` with `README.md`,
  `SHA256SUMS.txt` and `royal-enfield-bike-studios.zip` (1,504,096 B). Kept outside the public repo;
  do not publish (see `NOTICE.md`).
- **Resources / size:** 22 WebPs / 475,848 B in `app/src/main/resources/com/tailgunner450/app/`:
  9 studio stages 174,136 B + 9 studio cards 122,786 B (card budget 130 KB) = 296,922 B, plus Blue
  Hour 4 files 178,926 B (`bluehour_studio` 131,226 + `bluehour_atelier_backdrop` 5,592 untouched,
  `bluehour_stage` 23,608 + `bluehour_card` 18,500). Release APK 21,236,663 B (vs 21,098,030 B
  before FX; +138,633 B for AGSL code + Blue Hour live assets).
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **341 tests
  in 49 suites, 0 failures/skips; Lint "No issues found."** Debug APK 27,803,654 B SHA-256
  `5D40DC10002F298E4CA00EF0F7941EBBC6E98A2E12BC39772A4DA0FF79E9D229`; release APK 21,236,663 B
  SHA-256 `2F0A24E8EA21AA5FC80A2D5DF75C6299B96D8ED25298846FEE46F24F8E606AE1`. Device checks on the
  Nothing A069P (Android 17):
  - All ten FX programs compiled and rendered on-device without a `StudioFx` warning (hero switch
    across all ten themes; drafts plus our five plus Blue Hour).
  - Hardware simulator ride logs: `StudioFx: live studio FX active: apexnoir at 526x300, 6 fps`
    (preview changed 1,712/31,850 samples over 1.3 s, 209 kbps) and
    `StudioFx: live studio FX active: waspseason at 526x300, 6 fps` (preview changed 5,154/31,850
    samples, 254 kbps); Blue Hour hardware pass also logged active earlier. Hold to end stopped the
    service cleanly.
  - Live Compose motion: Porcelain Ice hero changed 13,534/43,195 samples over 1.3 s on the final
    release; Blue Hour idle preview changed 6,445/31,850 samples; all hero previews captured from
    the device in `design/theme-studios/device-live-heroes.png`.
  - Final release installed over USB at 00:36:01; left on Dash tab with the reworked Porcelain Ice
    selected, live wallpaper ON, Simulator mode OFF (`READY`), auto-rotation ON; `device-cards.png`
    refreshed from the final release grid.
  - AGSL child-sampler programs cannot compile under Robolectric (robolectric#9691); unit tests pin
    the uniform interface, uniqueness and software fallback, while device logs verify actual AGSL
    compilation.

## Blue Hour flagship rework — original Twilight Wing (30 Dec 2026)

- **What changed:** the last official Royal Enfield photo pair was removed. `bluehour_studio.webp`
  (131,226 B) and `bluehour_atelier_backdrop.webp` (5,592 B) are gone from the app; Blue Hour is now
  a fully original scene like the other studios, with its own mark and regenerated launcher/splash
  icons. `BlueHourStudioLayout`, the old Blue Hour radial-shader/paint path in `DashRenderer`, and
  `BlueHourStudioLayoutTest` were deleted; `paintThemeStudio` and `paintBlueHourStage` now share one
  `paintStageWithFx` live-FX path.
- **Original art:** `design/theme-studios/bluehour.html` is the flagship SDF-raymarched WebGL studio
  scene **Twilight Wing** (chosen by the owner over the interim Cobalt Halo scene): a cantilevered
  Twilight Blue lacquer wing with icy strip reflections, champagne-gold coachlines and two gold tail
  strakes, rising on a forged-carbon swan-neck keel from a machined gunmetal plinth with a lathe-
  turned grooved top and gold inlay ring. A warm golden projector optic sits in a bronze barrel with
  a gold bezel and tapered gold orbit crescent, casting amber onto the prow lacquer, plinth top and
  wet mirror floor pool. Behind it: a deep blue-hour cyclorama with leaning light shafts, a
  cobalt/teal dusk band, soft bokeh, mist and fine grain; the left ~42% stays dark for UI copy.
  `build_bluehour_stage.py` bakes it to `bluehour_stage.webp` (1052x600, 22,840 B),
  `bluehour_card.webp` (448x448, 16,006 B) and `bluehour_mark.webp` (192x192 circular alpha,
  8,682 B). Total Blue Hour art fell from 178,926 B (4 photo files) to 47,528 B (3 files).
  `raw/bluehour.png` is the 1052x600 621,596 B render; `bluehour-preview.png` is the overview
  composite (stage + card + mark + launcher icon).
- **Flagship live FX:** `StudioFx.BLUEHOUR_BODY` rewritten for Wing anchors (optic uv 0.593,0.587;
  wing centroid ~0.76,0.42; plinth 0.650,0.805; floor pool ~0.62,0.90): micro-refraction over the
  wet floor and lacquer clearcoat, flowing Twilight Blue lacquer pigments, a travelling clearcoat
  band, sub-cell metallic-flake sparkles aligned to the wing diagonal, breathing golden optic with
  warm bloom / lens streak / prow bounce, gold-masked bezel/orbit/strake glints with a travelling
  tail runner, floor ripples with warm/cool pools and an expanding pedestal ring pulse, drifting
  mist + volumetric shafts, cool/gold dust motes, sparse sparkles and exposure breath. All periods
  divide 3600 s. First Wing FX draft painted whole flake cells as a diamond lattice; fixed to
  Gaussian sub-cell sparkles (`exp(-dot(ff,ff)*16.0)`, high-power twinkle) before the final build.
- **Icons/docs:** `build_bluehour_icons.py` derives `ic_launcher_foreground.png` (135,333 B) and
  `ic_splash_icon.png` (105,070 B) from the Twilight Wing stage; no photo-derived icons remain.
  (Superseded in 1.1.0 by the Winged T Seal; that script was removed ? see the 1.1.0 section.)
  `BlueHourStudioArt.kt` exposes original `stageBitmap/cardBitmap/markBitmap` + Compose images;
  hero chips read Cobalt Lacquer, Gold Optic, Aero Strakes, Obsidian Plinth, Midnight Sheen,
  Type Grotesk. `README.md`, `NOTICE.md`, `design/theme-studios/README.md` updated: all shipped
  theme art, icons and design captures are original MIT-licensed work; the retired photo set stays
  only in the private archive outside the repo. Stale Halo device captures were removed.
- **Tests:** `BlueHourStudioArtTest` keeps the contract (original stage/card/mark dimensions,
  opacity, alpha roundel, file budgets, single decode/caching, old resources absent, deterministic
  Full render and software live-fallback); `BlueHourStudioLayoutTest` stays deleted;
  `ThemeStudioArtTest`, `DashModeRenderTest`, `StudioFxTest`, `ThemeStudioCardArtTest` pass.
- **Verification:** `testDebugUnitTest lintDebug assembleDebug assembleRelease` passed - **338 tests
  in 48 suites, 0 failures/skips; Lint "No issues found."** Final debug APK 27,803,554 B SHA-256
  `A2C773DC8510CD54BA21387AD95997231B8D42E726BB03857C21817D085F88FA`; release APK 21,146,627 B
  SHA-256 `2FA7FE465F9A2F078ABF0219E9DBEF16F48BCD046BBCB3460F69EE41D973B787`. An interim Wing
  build (before the flake-lattice fix) was installed over USB at 01:50:34 and verified the new art
  and copy on the Nothing A069P: hero showed Twilight Wing, chips read COBALT LACQUER / GOLD OPTIC /
  AERO STRAKES / OBSIDIAN PLINTH / MIDNIGHT SHEEN, and the live FX pass compiled and ran (12,327 /
  44,550 hero samples changed over 1.4 s, no `StudioFx` warnings) - that capture also exposed the
  diamond-lattice flake bug, fixed in the final build above. After USB reconnect the final fixed
  release was installed over USB at 02:08:25 and verified on the Nothing A069P: the Blue Hour hero
  renders Twilight Wing cleanly with no flake lattice, chips read COBALT LACQUER / GOLD OPTIC / AERO
  STRAKES / OBSIDIAN PLINTH / MIDNIGHT SHEEN, the live FX pass changes 10,643 / 44,550 sampled hero
  pixels over 1.4 s, and logcat shows no `StudioFx` warnings. Final hero capture saved as
  `design/theme-studios/device-bluehour.png`; Simulator mode OFF (`READY`), Blue Hour active.
  Fresh Wing simulator-ride capture remains optional/future.

## Real-ride validation still required

The attached phone cannot prove dash Wi-Fi recovery, moving-map freshness, thermal behaviour on the
bike, sunlight legibility, calls near a manoeuvre, stick handling or long-ride battery use. Record
those separately before treating the programme as complete.
