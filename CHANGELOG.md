# Changelog

All notable changes to TailGunner are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and this project uses
[Semantic Versioning](https://semver.org/).

## [Unreleased]

### Added

- **Tripper Dash navigation demo:** `assets/brand/navigation-demo.png` (1600×1080) and the README
  "What navigation looks like on the dash" plate show the actual `DashRenderer` navigation frame
  streamed into the top 300 px of the 526 px round Tripper Dash glass, above a redrawn native RE
  cluster (heading ribbon, speed, gear, fuel, clock, temperature, odometer, bezel mark) based on
  the owner's manual navigation view and public review photos. The README banner now uses the
  transparent round dash cluster (`design/brand/tripper-dash-navigation.png`). Built by
  `NavigationDemoRenderTest`, `design/brand/nav-map.html`, `nav-cluster.html`,
  `navigation-demo.html` and `design/brand/build_navigation_demo.py`.
- **Volume-mode pill:** while the stick is in Volume mode (Down in Media mode) our 526×300 frame
  shows a glass capsule with a speaker glyph, `VOLUME` and the phone's media-level bar. Entering
  expands a short hint (`◀ − ▶ + ▲ Media`) that settles to rest after about 2.4 s; Left/Right step
  the volume and swap the label for `n/max` for about a second; Down or pressed-in again gives one
  pulse; Up or Back fades it out. It sits above the status row on home (hiding the SIMULATOR tag),
  above the ETA chip in navigation and on the album sleeve's bottom edge in Now Playing, in every
  theme. `VolumePill.kt` (`VolumePillCore` timing, `VolumePillLayout` geometry),
  `DashRenderer.paintVolumePill`, `RideService` wiring; covered by `VolumePillTest` and
  `VolumePillRenderTest`.
- **Custom live wallpapers**: the **Dash → Wallpaper** card is now a local library of up to eight
  photos and short MP4 videos. **Add photos** supports multi-select; **Add video** imports up to
  1080p, 30 s and 80 MB with a generated poster still. In Full mode the library replaces the theme
  film and loops as a playlist — photos hold for 10/20/40/60 s and videos play their full length —
  with focus and zoom for photos. Motion follows **Animated wallpaper on the dash**; off shows the
  first entry as a still. The old single `dash_wallpaper.jpg` migrates into the library
  automatically. The library stays in app-private storage and is never uploaded.
- In-app **"Screen off? Navigation keeps going."** card on the Ride tab explains that Maps keeps
  streaming while the phone locks or sleeps and that Ride Lock turns the panel off after its delay.
- `WallpaperPlayback`, `DashVideoDecoder` (shared by theme films and imported videos, including
  rotated/portrait and arbitrary-size cover-crop resampling), `WallpaperBackdrop`, and
  `WallpaperStore` library/migration logic. New tests: `WallpaperPlaybackTest`,
  `WallpaperStoreTest`, `WallpaperLibraryUiTest`, and on-device `WallpaperVideoDeviceTest`.
- **Accessibility: haptic feedback toggle** in **Setup → Accessibility**. It switches off every
  in-app vibration at once — buttons, chips, tabs, sliders, the hold-to-confirm ring and the
  permission-granted confirmation — and defaults to on. `Haptics.kt` (`View.gdHaptic`),
  `AppSettings.haptics`, `HapticsSettingsTest`.

### Changed

- **Start ride no longer opens Google Maps, and Maps moves to the dash only after you open it
  yourself.** The helper can no longer launch Maps on the phone (`launchMaps` refuses display 0),
  the start-time Layers check is gone, and `takeOver` moves the existing Maps task without a
  phone-side relaunch. Automatic projection is armed only once Maps has been in the phone's
  foreground during the ride (`RideService.riderOpenedMaps`, `MapsHandoff.mayProject`), so a
  leftover navigation notification at Start ride does nothing (nor does one delivered while the
  notification listener connects during the first 3 s); a navigation that starts later in the
  ride arms it even if the screen locks before the next foreground probe. **Move maps to the dash**
  still works on demand. The first-in-process Traffic / Raised buildings check now runs only when the
  rider has enabled the Maps Layers accessibility shortcut, only on the already-open Maps browse
  screen while not navigating, and never falls back to coordinate taps; without the shortcut
  Google Maps is left untouched. Ride-tab hint and Setup copy explain the new flow.
- **Porcelain Ice** (`cobaltcrest`) and **Relic Bronze** (`bronzepatina`) got new films, posters
  and card crops: a Gerstner ocean swell with porcelain foam and cobalt subsurface light, and a
  cymatic wave-interference field with liquid bronze, verdigris nodes and synth traces. The other
  nine films are unchanged; the hero chips, focus points and motion labels follow the new art.
- Stick volume-mode feedback moved from text toasts to the volume-mode pill (the old Enter, step
  readout and hint toasts are gone). `Media: Up=Play/Pause, Down=Volume`, the Media-mode
  "Play/pause: press stick Up" hint and the "Media volume unavailable / fixed / failed" toasts are
  unchanged. Like the toasts, the pill lives in our own frame (phone preview, simulator, anywhere
  our frame is on the glass) and does not appear on the dash's firmware-drawn media screen.
- The README hero grid now shows four live 16-second render loops — **Blue Hour**, **Moss & Ash**,
  **Molten Gilt** and **Liquid Chrome** — as native 526×300, 30 fps animated WebP files built from
  the real theme films plus the DashRenderer overlay (`design/brand/build_live_showcase.py`,
  `LiveRenderSheetTest`). Caption notes they are inspired by the real colours the Guerrilla 450
  comes in (Twilight Blue, Shadow Ash Green, Gold Dip, Smoke Silver).
- README, the navigation demo plate, press kit and brand notes call out the dash-synced
  light/dark map: Dash Dark switches Maps to night mode, Dash Auto follows local sunrise/sunset
  (with the Google Maps Color scheme pairing: Automatic for Auto, Night for Dark).
- Banner and social-preview copy mention live photo/video wallpapers; phone-ride screenshot
  replaced with a real device capture showing the screen-off note.
- Docs, themes, ecosystem notes, privacy, press kit and positioning describe the custom wallpaper
  library, phone preview and the exact storage path accurately.

### Fixed

- Start ride flashing Google Maps then TailGunner (and retrying in a loop) when a navigation
  notification was still active: the old start-time Layers check and the take-over both launched
  Maps on the phone. Neither does now; a ride starts on the dash home screen and stays there until
  the rider opens Maps.
- **Hidden-display teardown order:** the helper now releases the hidden virtual display (after a
  200 ms settle) before `RideService` closes its `ImageReader` output surface; previously the
  surface closed first and SurfaceFlinger could be left presenting a virtual display into an
  abandoned surface. The helper also writes a create/release breadcrumb to
  `/data/local/tmp/tailgunner450.display` for future system-crash triage.
- **Quick launch on Dual Apps / work-profile phones:** when the quick-launch app (Spotify here)
  also exists in a Dual Apps or work-profile copy, a direct `startActivity` opened Android's
  Personal/Work chooser instead of the app. Quick launch now goes through the Shizuku helper's
  `am start -n` (the running ride's helper, or a short-lived one when no ride is on) and only
  falls back to a direct start when Shizuku isn't ready. `MusicApps.kt`,
  `ShizukuBridge.launchComponent`, `RideService.ACTION_QUICK_LAUNCH`.
- Wallpaper library integrity: only entries created by `WallpaperStore` are accepted (canonical
  `wp_` + 10 hex id and matching `.jpg`/`.mp4` file names). Stray or hand-edited files in
  `files/wallpapers/` are dropped from the index on the next read, so they can never replace the
  selected theme film on the dash.

## [1.1.0] - 2026-12-30

### Added

- **Chrome Monolith** app icon and in-app BrandMark: liquid-chrome T-slash monogram on an
  obsidian slate plate, exported as adaptive foreground, obsidian background, themed monochrome
  silhouette, splash icon, store/preview PNGs and `assets/brand/icon-192.png` under `design/icon/`.
- `docs/BRAND.md`, `docs/POSITIONING.md`, `docs/PRESS-KIT.md`, `docs/PRIVACY.md`, `docs/PLAY_STORE.md`,
  `ROADMAP.md`, `GOVERNANCE.md`, `CONTRIBUTORS.md`, `docs/README.md` and `CHANGELOG.md`.
- `docs/COMPARISON.md` — dated, sourced notes on screen-off navigation and the stock Royal Enfield
  app.
- `docs/ECOSYSTEM.md`: dated survey of community Tripper Dash projects (REau, TripperDash++, Dash Nav, OpenDash, Cow Tripper Dash, better-dash), their features and TailGunner's current gaps.
- One-command build-and-install helpers: `scripts/install.ps1` and `scripts/install.sh`.
- `.github/CODEOWNERS`, an **Access request** issue form and `.editorconfig`.
- `assets/screenshots/dash-album-art.png` showing the album art home mode.
- Issue forms, pull-request template and Dependabot configuration under `.github/`.
- Repository art in the **Chrome Monolith** direction: obsidian slate ground, liquid-chrome plates,
  ice highlight, Archivo Black and Archivo type, real circular bezel dash frames. Ships the README
  banner, 1280×640 social preview and 1600×900 **How the signal travels** plate under
  `assets/brand/`; self-hosted Archivo fonts live under `design/brand/fonts/` (SIL OFL 1.1).

### Changed

- Sample media text in renders and repository art now reads **Highway Run** (was *Twilight Run*); README and docs spell out screen-off/sleep navigation and custom photo wallpapers accurately.
- Renamed the project from **Guerrilla Dash** to **TailGunner** (tagline: *The dash that has your
  back.*). Application ID and package are now `com.tailgunner450.app`; launcher label, theme, service
  identifiers, preference and journal names follow. References to the motorcycle model
  (Guerrilla 450) and Royal Enfield are unchanged.
- Restructured the single long README into a short front door plus focused guides in `docs/`:
  setup, usage, themes, icons, architecture, troubleshooting, verification, performance and
  ride checklist. `docs/README.md` is now the index, and the GitHub community health files moved into
  `.github/` (`CONTRIBUTING`, `SECURITY`, `SUPPORT`, `CODE_OF_CONDUCT`); privacy moved to
  `docs/PRIVACY.md`.
- Repository cleanup: moved internal development logs, the performance ledger, design capture
  archives and unused screenshots out of the public tree (kept in the private project archive);
  removed stale debug gallery captures; corrected stale code comments and doc cross-references.
- README header now carries a six-badge row in the style used on Audriva: live Android CI
  status, version `1.1.0`, platform `Android 14+`, framework `Kotlin + Compose`, license `MIT`
  and `Royal Enfield: unofficial`, over a short product specification line.
- Replaced the legacy theme-studio shaders with **eleven offline PC-HDR 16.0-second seamless looping
  MP4 theme films** (`design/theme-videos/`, bundled uncompressed in `app/src/main/res/raw/`) paired
  with lossless `1052×600` PNG posters and card crops. Added `ThemeVideo`, `ThemeVideoBackdrop`,
  and `ThemeVideoDashDecoder` to play muted 30 fps loops in phone previews and sample ≤ 6 fps frames
  straight into the Tripper Dash stream without running real-time GPU shaders.
- Rebuilt repository brand art in the **Chrome Monolith** system (`#05070B` obsidian ground,
  graphite panels, liquid-chrome plates, `#8CC2FF` ice highlight, Archivo Black + Archivo, real
  circular bezel renders of the new themes) around the new icon.
- Fixed the `NowPlayingTest` review-sheet helper (proper `Canvas(backdrop)` draw instead of scaling
  the foreground canvas; corrected `"JAY-Z"` spelling) and regenerated `assets/screenshots/dash-album-art.png`.
- Added `app/proguard-rules.pro` and `docs/PLAY_STORE.md` documenting the dual-flavor Play Store
  plan, restricted-permission status, Data Safety mapping, signing, and asset-delivery options.
- Removed obsolete `design/theme-studios/` and `design/liquid-chrome/` prototypes along with
  internal agent-guide clutter from the public tree.
- Highlighted **custom wallpapers** as a flagship Full-mode feature across README, positioning,
  press kit, themes and usage docs.
- README and docs now lead with what the app is actually for: Google Maps navigation with the phone
  panel off (**Ride Lock**), no Royal Enfield app needed, **album art on the dash**, sixteen studio
  themes and the honest limits. Added highlights, a stock-app comparison, the roadmap (more features
  are coming), contributor access policy and the placeholder-art note throughout.
- Updated GitHub Actions to current major versions (`checkout@v7`, `setup-java@v6`,
  `setup-android@v4`, `setup-gradle@v6`).
- Corrected the Blue Hour description in settings to **Optical Gyroid**.
- Bumped version to 1.1.0 (versionCode 2).
- Noted in README and `docs/BRAND.md` that TailGunner is open source and that the themes and all
  artwork are placeholders that may change at any time.
- Removed earlier wing-seal and cream-paper presentation notes in favour of the Chrome Monolith
  system in `docs/BRAND.md`.

### Fixed

- Serialised theme artwork loads so rapid theme taps cannot let an older decode evict the newest
  theme's art; stabilised the rapid-tap theme switch test.

### Removed

- The obsolete Blue Hour launcher-icon generator (`design/theme-studios/build_bluehour_icons.py`);
  the launcher and splash icons no longer derive from Blue Hour theme art.
- The old AGSL FX authoring drafts (`design/theme-studios/fx-drafts/`) and `StudioFxDrafts.kt`,
  replaced by the parametrised colour-field live-FX pass (archived privately).

## [1.0.0] - 2026-12-30

### Added

- Initial public source release: Android companion for the 2026 Royal Enfield Guerrilla 450 with the
  round Tripper Dash.
- Google Maps two-wheeler projection over a hidden Shizuku virtual display, 1.5× supersampled
  526×300 H.264 RTP stream with K1G control packets and pacing rules.
- Live 3D heading-up view, automatic Traffic / Raised buildings layers check, **TailGunner Line**
  40-glyph manoeuvre pack and round-safe turn card and ETA chip.
- Sixteen studio themes: eleven Guerrilla 450 colours and five Heritage editions, bespoke procedural
  studio art, **Blue Hour · Twilight Wing** with live AGSL FX, live raymarched **Liquid Chrome**, and
  Full / City / Minimal home modes.
- Media session metadata and cover art, quick-launch app picker, stick controls for Media / Volume /
  Calls, incoming-call pill, Ride Lock, thermal ladder and real Open-Meteo outside temperature.
- Loopback dash simulator, Robolectric render harness, unit tests, CI and the first contributor and
  security documents. Verified on a Nothing Phone (A069P, Android 17) without the motorcycle.
