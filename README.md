<p align="center">
  <img src="assets/brand/banner.png" width="100%" alt="TailGunner — unofficial Android companion for the 2026 Royal Enfield Guerrilla 450 and its round Tripper Dash" />
</p>

<p align="center">
  <a href="https://github.com/6sEvEn-420/tailgunner450/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/6sEvEn-420/tailgunner450/actions/workflows/android.yml/badge.svg?branch=main" /></a>
  <a href="CHANGELOG.md"><img alt="Version 1.1.0" src="https://img.shields.io/badge/version-1.1.0-5EA2FF?style=flat-square" /></a>
  <a href="#requirements"><img alt="Android 14+" src="https://img.shields.io/badge/Android-14%2B-3DDC84?style=flat-square" /></a>
  <a href="#stack"><img alt="Kotlin and Compose" src="https://img.shields.io/badge/Kotlin-Compose-7F52FF?style=flat-square" /></a>
  <a href="LICENSE"><img alt="MIT License" src="https://img.shields.io/badge/license-MIT-8CC2FF?style=flat-square" /></a>
  <a href="#disclaimer"><img alt="Unofficial" src="https://img.shields.io/badge/Royal%20Enfield-unofficial-24292F?style=flat-square" /></a>
</p>

<p align="center">
  <strong>Google Maps on the round Tripper Dash with your phone screen off — and asleep in your pocket.</strong><br />
  Album art mode, on-dash media and call controls with the handlebar stick, sixteen themes inspired by
  Royal Enfield's available and Heritage colours, and your own custom live photo or video wallpapers —
  eleven themes backed by seamless 16-second HDR video loops rendered offline.
</p>

<p align="center">
  <sub><a href="docs/SETUP.md"><strong>Setup</strong></a> &nbsp;·&nbsp; <a href="docs/USAGE.md">Usage</a> &nbsp;·&nbsp; <a href="docs/THEMES.md">Themes</a> &nbsp;·&nbsp; <a href="docs/ARCHITECTURE.md">Architecture</a> &nbsp;·&nbsp; <a href="docs/PLAY_STORE.md">Play Store plan</a> &nbsp;·&nbsp; <a href="ROADMAP.md">Roadmap</a> &nbsp;·&nbsp; <a href="CHANGELOG.md">Changelog</a></sub>
</p>

<p align="center">
  <img src="assets/screenshots/dash-blue-hour-live.webp" width="49%" alt="Blue Hour live dash render on the 526 x 300 dash frame" />
  <img src="assets/screenshots/dash-moss-ash-live.webp" width="49%" alt="Moss and Ash live dash render on the 526 x 300 dash frame" />
</p>
<p align="center">
  <img src="assets/screenshots/dash-molten-gilt-live.webp" width="49%" alt="Molten Gilt live dash render on the 526 x 300 dash frame" />
  <img src="assets/screenshots/dash-liquid-chrome-live.webp" width="49%" alt="Liquid Chrome live dash render on the 526 x 300 dash frame" />
</p>

<p align="center"><sub>Live 30 fps <strong>526 × 300</strong> render loops: <strong>1. Blue Hour</strong>, <strong>2. Moss &amp; Ash</strong>, <strong>3. Molten Gilt</strong>, <strong>4. Liquid Chrome</strong> — inspired by the real colours the Guerrilla 450 comes in (Twilight Blue, Shadow Ash Green, Gold Dip and Smoke Silver). Full gallery in <a href="docs/THEMES.md">docs/THEMES.md</a>.</sub></p>

> **Unofficial open-source project.** TailGunner is built for the 2026 Royal Enfield Guerrilla 450
> and its round Tripper Dash. It is not affiliated with, endorsed by, or supported by Royal Enfield,
> Google, Spotify, Nothing, or Shizuku. Prebuilt APKs are not published here yet — build from source
> or use the install helper. All theme films and artwork are placeholders and may change.

---

## What it does

- **Google Maps navigation with the phone screen off — and asleep.** Runs two-wheeler guidance on
  a hidden `2400 × 1140 @ 210 dpi` virtual display (`1.5×` supersampled), follows the rider arrow with
  a `789 × 450` crop, and scales once on the GPU into the `526 × 300` H.264 stream the round
  Tripper Dash expects. Once live, **Ride Lock** can turn the phone panel off automatically; the
  phone can lock or go to sleep in a pocket and a foreground service keeps the map streaming to the
  dash. The Royal Enfield app stays closed. (The phone itself must stay powered on.)
- **Maps light/dark follows the dash.** With **Follow the dash's light/dark theme** on (the
  default), **Dash Dark** switches the phone into night mode and **Dash Auto** follows sunrise and
  sunset where you are riding; your own night mode comes back when the ride ends. Set Google Maps'
  **Color scheme** to match: **Automatic** with Dash Auto, **Night** with Dash Dark (Maps' navigation
  colours use its own setting, not the phone's night mode).
- **No surprise Maps launches.** **Start ride** leaves Google Maps closed and the phone where it
  is. Open Maps on the phone and start two-wheeler guidance: TailGunner moves it to the dash only
  then, never before, and hands it back when guidance ends. A leftover navigation notification
  from an earlier trip moves nothing. **Move maps to the dash** on the Ride tab still projects it
  on demand.
- **Eleven seamless 16 s HDR video themes + five Heritage palettes.** Every Guerrilla 450 factory
  colour ships as a `1052 × 600 @ 30 fps` H.264 MP4 loop (480 frames, exact periodic wrap, linear
  HDR bloom, AgX tone mapping) paired with a lossless poster PNG for static/reduced-motion mode.
  `ThemeVideoDashDecoder` samples the same film at ≤ 6 fps directly into the dash stream — zero
  real-time shader load on the phone GPU.
- **Album art mode.** When music or a podcast plays and you are not navigating, the home screen
  switches to a full-bleed sleeve with cover wash, fitted *Title · Artist* capsule, accent progress
  line, and pause badge. Navigation, calls, toasts and the volume-mode pill always take priority.
- **Your own live wallpapers.** The **Dash → Wallpaper** card builds a private playlist of up to
  eight photos (multi-select) and short muted MP4 videos. Photos hold for `10`, `20`, `40` or `60`
  seconds and can be framed with horizontal/vertical focus and `1.0–2.2×` zoom; videos play up to
  `30 s` at up to `1080p`. In Full mode with **Animated wallpaper on the dash** the playlist runs
  behind the clock, media and status scrims; with motion off the first entry stays as a still.
  Everything is stored in app-private storage and never uploaded.
- **Handlebar stick and calls.** Zoom the map with real two-finger pinch injection, switch between
  Media and Volume control with an on-frame volume pill (expanded hint, level bar and `n/max`
  readout), launch a chosen app on stick-down, and answer/end incoming calls from the pill.
- **TailGunner Line icons.** 40 original Canvas manoeuvre glyphs tuned for left-hand traffic and a
  circular visor, including numbered roundabout exits `1–19`.
- **Loopback bench simulator.** Exercises handshake, projection, H.264 RTP, stick codes, theme
  reports, calls, and media without a motorcycle nearby.

<p align="center">
  <img src="assets/screenshots/dash-album-art.png" width="54%" alt="Album art mode on the 526 x 300 dash frame" />
  <img src="assets/screenshots/phone-ride.png" width="24%" alt="TailGunner Ride tab on an Android phone" />
</p>
<p align="center"><sub>Left: <strong>Album art mode</strong> (sample media render). Right: <strong>Ride tab</strong> on a Nothing Phone (Android 17) showing the live Blue Hour round-glass preview, standing-by panel and screen-off note.</sub></p>

## Signal path

<p align="center">
  <img src="assets/brand/how-it-works.png" width="100%" alt="TailGunner signal path from phone and hidden virtual display to the 526 x 300 round Tripper Dash" />
</p>

The phone creates a private trusted virtual display through Shizuku, keeps Maps in tilted
heading-up guidance (tapping the compass back if Maps slips to 2D), and encodes one `526 × 300`
H.264 feed sent over the bike's `RE_*` Wi-Fi network. Both the dash stream and the in-app preview
come from `DashRenderer`, so what you see on the phone matches the round glass.

### What navigation looks like on the dash

<p align="center">
  <img src="assets/brand/navigation-demo.png" width="100%" alt="TailGunner navigation on the Tripper Dash: the streamed Google Maps frame, turn card and ETA pill in the top of the round glass, above the native speed, gear and fuel cluster" />
</p>

**TailGunner streams the top of the Tripper Dash glass; the bottom stays Royal Enfield's own
cluster.** The upper 526 × 300 frame carries Google Maps, the rider chevron, a top-centre turn card
(“120 m — Residency Rd”) and the bottom-left ETA pill (**09:47 · 6 min · 2.4 km**). Below the
stream, the bike draws its own heading ribbon, speed, gear, fuel, clock, temperature, odometer and
bezel mark. The map's light or dark look follows the dash too: **Dash Dark** goes night mode,
**Dash Auto** tracks local sunrise and sunset (pair Maps → Navigation → **Color scheme** to
**Automatic** for Auto, **Night** for Dark). The streamed frame is a real `DashRenderer` render
over a Google-Maps-style simulated map; the native cluster follows the stock Tripper Dash layout.
See [`docs/BRAND.md`](docs/BRAND.md) for the build pipeline.

### Limits

- No built-in offline routing engine (offline maps come from Google Maps itself).
- No GIF wallpapers; the custom library takes photos and MP4 video (H.264/HEVC up to 1080p).
- No accounts, telemetry, analytics, ads, or cloud backend.
- Cannot stream if the phone is powered off or force-stopped; the foreground service, Wi-Fi link,
  and Shizuku helper must stay alive.
- No firmware writes, ECU access, or vehicle-setting changes.
- Not on the Play Store yet — see [`docs/PLAY_STORE.md`](docs/PLAY_STORE.md) for the exact policy
  plan and signing requirements.

## Theme pack

All eleven Guerrilla 450 factory colour loops are built offline from [`design/theme-videos/`](design/theme-videos/)
(`51.93 MB` across 11 MP4s, `5.30 MB` across 11 lossless poster PNGs, stored uncompressed in
`app/src/main/res/raw/`).

<p align="center">
  <img src="assets/screenshots/themes-grid.png" width="100%" alt="All eleven Guerrilla 450 seamless HDR theme films" />
</p>

Details for every palette, Heritage edition, and Home mode (`Full`, `City`, `Minimal`) live in
[`docs/THEMES.md`](docs/THEMES.md).

## Requirements

| | Requirement |
| --- | --- |
| Phone | Android 14 or newer (`minSdk 34`, `targetSdk 36`, `compileSdk 36`) |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with round Tripper Dash (for real rides) |
| Helper | [Shizuku](https://shizuku.rikka.app/) running with TailGunner granted |
| Permissions | Notification access (turns, calls, media), while-in-use location (Wi-Fi scan + weather) |
| Network | Local `RE_*` Wi-Fi for the dash; Open-Meteo HTTPS for outside temperature only |
| Optional | Phone-state / answer-call permissions, battery-optimisation exemption, Maps Layers shortcut accessibility service |

The simulator runs without Shizuku, Google Maps, or the motorcycle. Full setup is in
[`docs/SETUP.md`](docs/SETUP.md).

## Build and install

Requires JDK 17+ (tested on JDK 21) and Android SDK platform 36 with `adb`.

```powershell
# Windows — build debug APK and install to attached phone
.\scripts\install.ps1          # flags: -Release, -SkipBuild, -CheckOnly

# macOS / Linux
./scripts/install.sh           # flags: --release, --skip-build, --check
```

Direct Gradle commands:

```powershell
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

The current release APK is unminified and debug-signed for personal sideloading while Shizuku and
Play Store packaging decisions are finalized. Unit tests run on the JVM with Robolectric (no phone
required) and write rendered frames to `app/build/theme-sheet/`.

## Tested status

| Surface | Status |
| --- | --- |
| Phone (no bike) | Nothing Phone (A069P), Android 17 — earlier v1.0.0 pass covered Shizuku, Maps projection, stick controls, Ride Lock and a simulator ride; 31 Dec 2026 v1.1.0 debug build passed 7 instrumented tests (theme film decode/preview, custom-video decode/import, resample + rotation). Clean app relaunch verified on the Blue Hour theme film; later debug QA covered the volume pill and quick launch (the Media tab row and stick Down open Spotify directly even with the Dual Apps copy installed). |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 Tripper Dash — **pending real-ride pass** |
| Automated checks | 372 JUnit/Robolectric tests in 56 suites, 0 failures; Android Lint `No issues found.`; debug, release and androidTest APKs build |

See [`docs/VERIFICATION.md`](docs/VERIFICATION.md) for the staged on-bike checklist,
[`docs/COMPARISON.md`](docs/COMPARISON.md) for dated notes comparing screen-off navigation with the
official app, and [`docs/ECOSYSTEM.md`](docs/ECOSYSTEM.md) for other community Tripper Dash projects.

## Documentation

Full index: [`docs/README.md`](docs/README.md)

- **Riding & setup:** [Setup](docs/SETUP.md) · [Usage](docs/USAGE.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [Verification](docs/VERIFICATION.md) · [Ride checklist](docs/RIDE_CHECKLIST.md) · [Stock app notes](docs/COMPARISON.md) · [Other Tripper projects](docs/ECOSYSTEM.md)
- **Engineering:** [Architecture](docs/ARCHITECTURE.md) · [Themes](docs/THEMES.md) · [Icons](docs/ICONS.md) · [Play Store plan](docs/PLAY_STORE.md)
- **Project:** [Roadmap](ROADMAP.md) · [Governance](GOVERNANCE.md) · [Contributors](CONTRIBUTORS.md) · [Privacy](docs/PRIVACY.md) · [Security](.github/SECURITY.md) · [Contributing](.github/CONTRIBUTING.md) · [Support](.github/SUPPORT.md) · [Code of conduct](.github/CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md) · [Notice](NOTICE.md)

## Stack

Kotlin, Jetpack Compose (Material 3), Shizuku 13.1.5, Android `MediaCodec` / `MediaExtractor` /
`MediaPlayer` / `MediaSession`, JUnit 4, and Robolectric 4.18.1. Offline theme films are rendered
with multi-pass WebGL2 (`RGBA16F` linear HDR, bloom, AgX tone mapping) and encoded via `ffmpeg`
(`libx264`).

## Safety and privacy

- **Read-only K1G protocol:** standard handshake, keep-alives, heartbeat, media/call widgets, and
  button acknowledgements only. Unknown dash packets are ignored. The dash theme byte (`03 05`) is
  read only.
- **Pacing invariants:** ≤ 6 fps video, ≥ 2 ms between UDP datagrams, ~150 ms quiet gap after
  keyframe bursts (capped at 300 ms).
- **Local-first storage:** zero accounts, analytics, ads, or cloud sync. `allowBackup="false"`;
  wallpapers stay in private app storage; album art stays in memory only.
- **One external call:** `api.open-meteo.com` with coordinates rounded to two decimals (~1 km), at
  most every 15 minutes or 25 km, with a labelled `28 °C` fallback when offline.

Details: [`docs/PRIVACY.md`](docs/PRIVACY.md) and [`.github/SECURITY.md`](.github/SECURITY.md).

## Contributing

Fork the repo, make a focused branch, run the Gradle checks, and open a pull request. Read
[`.github/CONTRIBUTING.md`](.github/CONTRIBUTING.md) and [`GOVERNANCE.md`](GOVERNANCE.md) first.
The owner ([@6sEvEn-420](https://github.com/6sEvEn-420)) reviews and merges every PR; write access
is invite-only via an **Access request** issue.

## Licence and disclaimer

Original code, docs, icons, and rendered theme media are MIT-licensed ([`LICENSE`](LICENSE)).
Third-party libraries and behavioural references are listed in [`NOTICE.md`](NOTICE.md).

Royal Enfield, Guerrilla 450, Tripper, Google Maps, Spotify, Android, Nothing, and Shizuku belong to
their respective owners. TailGunner is an independent project and is unrelated to Tailgunner
Exhausts or any Royal Enfield product.
