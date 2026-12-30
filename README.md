<p align="center">
  <img src="assets/brand/icon-192.png" width="96" height="96" alt="TailGunner Winged T Seal" />
</p>

<h1 align="center">TailGunner</h1>

<p align="center">
  <strong>The dash that has your back.</strong><br />
  Unofficial open-source Android companion for the 2026 Royal Enfield Guerrilla 450 and its round Tripper Dash.<br />
  Google Maps with the phone screen off, album art on the glass, media, calls and sixteen studio themes.
</p>

<p align="center">
  <sub>No Royal Enfield app needed &nbsp;·&nbsp; Maps with the phone screen off &nbsp;·&nbsp; No accounts &nbsp;·&nbsp; No telemetry &nbsp;·&nbsp; Placeholder artwork</sub>
</p>

<p align="center">
  <a href="https://github.com/6sEvEn-420/tailgunner450/actions/workflows/android.yml"><img alt="Android CI" src="https://github.com/6sEvEn-420/tailgunner450/actions/workflows/android.yml/badge.svg?branch=main" /></a>
  <a href="CHANGELOG.md"><img alt="Version 1.1.0" src="https://img.shields.io/badge/version-1.1.0-58a6ff" /></a>
  <a href="#requirements"><img alt="Platform: Android 14+ (API 34+)" src="https://img.shields.io/badge/platform-Android%2014%2B-3DDC84" /></a>
  <a href="#stack"><img alt="Framework: Kotlin + Jetpack Compose" src="https://img.shields.io/badge/framework-Kotlin%20%2B%20Compose-7F52FF" /></a>
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/badge/license-MIT-3fb950" /></a>
  <a href="#disclaimer"><img alt="Royal Enfield: unofficial" src="https://img.shields.io/badge/Royal%20Enfield-unofficial-9A1B1B" /></a>
</p>

<p align="center">
  <sub><a href="docs/SETUP.md"><strong>Setup</strong></a> &nbsp;·&nbsp; <a href="docs/USAGE.md">Usage</a> &nbsp;·&nbsp; <a href="ROADMAP.md">Roadmap</a> &nbsp;·&nbsp; <a href="docs/COMPARISON.md">Stock app notes</a> &nbsp;·&nbsp; <a href="docs/PRESS-KIT.md">Press kit</a> &nbsp;·&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;·&nbsp; <a href=".github/CONTRIBUTING.md">Contributing</a></sub>
</p>

<p align="center">
  <img src="assets/screenshots/dash-blue-hour.png" width="49%" alt="TailGunner dash home in Blue Hour Twilight Wing" />
  <img src="assets/screenshots/dash-liquid-chrome.png" width="49%" alt="TailGunner dash home in Liquid Chrome" />
</p>

<p align="center"><sub>Real 526 × 300 dash renders: <strong>Blue Hour · Twilight Wing</strong> and <strong>Liquid Chrome</strong>. Every palette is in <a href="docs/THEMES.md">docs/THEMES.md</a>.</sub></p>

<p align="center">
  <img src="assets/screenshots/phone-ride.png" width="300" alt="TailGunner Ride tab on a phone" />
</p>

<p align="center"><sub>The Ride tab on a phone: round-glass preview, dash readiness, Start ride and Simulator mode.</sub></p>

> **Unofficial project.** Not affiliated with, endorsed by, or supported by Royal Enfield, Google,
> Spotify, Nothing, or Shizuku. Built for personal sideloaded use. No prebuilt APKs are distributed
> here — build from source or use the install helper.
>
> **Open source, placeholder art.** TailGunner is open source under the MIT licence. The themes and
> all artwork in this repository are placeholders and may be changed or replaced at any time.

---

## Contents

- [Why TailGunner](#why-tailgunner)
- [Overview](#overview)
- [Features](#features)
- [Requirements](#requirements)
- [Tested on this repository](#tested-on-this-repository)
- [Install and build](#install-and-build)
- [Themes and manoeuvre icons](#themes-and-manoeuvre-icons)
- [Documentation](#documentation)
- [Project status and roadmap](#project-status-and-roadmap)
- [Contributing and access](#contributing-and-access)
- [Stack](#stack)
- [Safety and privacy](#safety-and-privacy)
- [Credits and licence](#credits-and-licence)
- [Disclaimer](#disclaimer)

---

## Why TailGunner

| | |
| --- | --- |
| **Maps with the screen off** | Once the dash is live, **Ride Lock** turns the phone panel off while the foreground service keeps streaming Google Maps to the round glass; the phone can also sleep normally. Verified on the test phone; the moving-ride check is on the [bike list](docs/VERIFICATION.md#still-needs-the-motorcycle). |
| **No Royal Enfield app needed** | TailGunner drives Google Maps itself on a hidden display, so the Royal Enfield app can stay closed. Royal Enfield's own FAQ says the RE app is still required to project turn-by-turn or full-map navigation. The sourced, dated notes are in [docs/COMPARISON.md](docs/COMPARISON.md). |
| **Album art mode** | When music or a podcast is playing and you are not navigating, the dash home becomes the sleeve: full-bleed cover art, a blurred cover wash, fitted title · artist and a thin accent progress line. Toggle it under **Media → On the dash** (on by default); navigation, calls and toasts always take priority. |
| **A theme studio, not a colour toggle** | Sixteen palettes built from the Guerrilla 450 colours and Royal Enfield heritage. All eleven colour themes carry procedural art — nine code-drawn colour fields, Blue Hour’s Twilight Wing and Liquid Chrome’s live raymarched studio — plus five Heritage skies. Artwork is placeholder art and may change. |
| **Your own wallpaper** | Pick any photo as the dash background. It is downscaled to about 1.5× dash size, kept in private app storage and cropped automatically to the round glass; horizontal focus, vertical focus and 1.0–2.2× zoom sliders fit it. In Full mode it replaces the theme background under the same legibility scrims. |
| **Open source, built in the open** | MIT code and original docs. Anyone can contribute via issues and pull requests; write access is owner-approved only. More features are coming — see the [roadmap](ROADMAP.md). |

<p align="center">
  <img src="assets/screenshots/dash-album-art.png" width="62%" alt="TailGunner album art mode on the 526 x 300 dash frame: square cover art, blurred cover wash, title and artist capsule, accent progress line" />
</p>

<p align="center"><sub><strong>Album art mode.</strong> The 526 × 300 dash frame with a cover, cover wash, <em>Title · Artist</em> capsule and accent progress line. Test render with sample media.</sub></p>

---

## Overview

TailGunner runs Google Maps two-wheeler navigation on a hidden, trusted virtual display and sends one
clean, round-glass-friendly feed to the dash. The bike keeps its own buttons; the phone does the
thinking, and it does not depend on the Royal Enfield app.

<p align="center">
  <img src="assets/brand/how-it-works.png" width="100%" alt="TailGunner signal path: a phone running Google Maps, media and calls feeds a hidden 2400 × 1140 virtual display; a 789 × 450 crop follows the rider arrow, is downscaled once on the GPU to a 526 × 300 H.264 stream, and reaches the round Tripper Dash over local Wi-Fi." />
</p>

<p align="center"><sub>Phone → hidden display → 789 × 450 crop → GPU downscale → 526 × 300 H.264 over RTP → the round glass.</sub></p>

The phone opens a hidden display with Shizuku, keeps Google Maps in its tilted guidance view and
follows the rider arrow with a 789 × 450 crop. One GPU pass turns that crop into the 526 × 300 H.264
stream the dash expects, sent over the bike's own Wi-Fi access point. TailGunner also draws the round
home screen, the turn pill and ETA chip, media, calls, the album-art home mode and every theme from a
single renderer, so what you preview on the phone is what the glass shows.

A few things it does not do:

- No built-in offline routing. Offline navigation is Google Maps' own offline maps; TailGunner still
  provides the home screen, themes, album art, media and calls off-network.
- No accounts, telemetry, analytics, ads or cloud sync.
- Not a Play Store build. The release APK is unminified and debug-signed for personal sideloading.
- It does not stream with the phone switched off or with TailGunner force-stopped; the phone must be
  on, connected to the dash Wi-Fi, with TailGunner's foreground service and Shizuku alive.
- No firmware writes, no ECU changes and no vehicle-setting edits. See [Safety and privacy](#safety-and-privacy).

---

## Features

| Area | Details |
| --- | --- |
| Maps on the round glass | Projects Google Maps two-wheeler navigation onto a hidden 2400 × 1140 display at 210 dpi (a 1.5× supersample of Maps' 1600 × 760 dp layout). A 789 × 450 crop follows the rider arrow and is downscaled once on the GPU to 526 × 300 H.264 over RTP. Your Google account, starred places, voice and offline maps stay in Google Maps; the Royal Enfield app is not used. |
| Screen-off streaming | **Ride Lock** powers the phone panel off 5–120 s after the dash goes live while streaming continues; the power button wakes the phone for a while and re-arms the timer. The phone can also sleep normally without Ride Lock. Calls wake the panel; it goes dark again after the call. |
| Album art mode | With media playing and no navigation, the dash home becomes a full-bleed sleeve: square cover art over a blurred cover wash, frosted **Title · Artist** capsule, accent progress line and a pause badge. Missing art falls back to a theme accent wash and equaliser tile. Toggle under **Media → On the dash → Album art on the dash** (default on). Navigation, calls and toasts take priority. |
| Live 3D guidance | Stays in Maps' tilted heading-up view; if Maps slips into 2D north-up, TailGunner taps its compass button back. **Traffic** and **Raised buildings** are switched on once per Maps process. |
| Turn-by-turn for a circle | Maps notifications become a top-centre turn pill and a bottom ETA chip shaped to stay inside the visor. The icons are **TailGunner Line**, an original 40-glyph set drawn on Canvas for left-hand traffic, including numbered roundabouts 1–19. |
| 16 studio themes | Eleven palettes drawn from Guerrilla 450 colours and five Heritage editions, each with its own motif, lights, horizon, texture, rings and display face. All eleven colour themes carry procedural art: nine code-drawn colour-field studios, **Blue Hour · Twilight Wing** (live AGSL FX) and **Liquid Chrome** (live raymarched liquid metal). Full, City and Minimal modes set how much art the glass carries. Theme art is placeholder art. |
| Custom wallpapers | Choose any photo on **Setup → Wallpaper**; it is downscaled to about 1.5× dash size and kept in private app storage. Horizontal focus, vertical focus and 1.0–2.2× zoom controls fit it to the round glass. In Full mode it overrides the background under the same scrims; City and Minimal keep their drawn sky. |
| Media and calls | Now-playing title, album, artist and cover art from any MediaSession app; a selectable quick-launch app on stick-down; an incoming-call pill answered with stick up and ended with stick down. The stick also switches the dash's own media screen between Media and Volume control. |
| Ride controls | Stick left/right zooms the map with a real two-finger pinch on the hidden display. The thermal ladder steps frame rate and bitrate down as the battery warms, and the dash light/dark theme can follow the phone's night mode. |
| Outside temperature | The dash heartbeat carries phone-local Open-Meteo weather, refreshed every 15 minutes or 25 km, with the last cached reading or a clearly labelled 28 °C fallback when offline. |
| Simulator | A fake dash on loopback exercises the handshake, projection, RTP, stick codes, theme reports, calls and media with no motorcycle. |

Layers are switched on through the optional, Google Maps-only **Maps Layers shortcut** accessibility
service in about 2 s, or the Shizuku helper's `uiautomator` routine in 11–17 s. Nothing in that check
touches the dash or motorcycle.

---

## Requirements

| | Requirement |
| --- | --- |
| Phone | Android 14 or newer (API 34+; built against API 36) |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash, for real rides |
| Helper | [Shizuku](https://shizuku.rikka.app/) running, with TailGunner allowed — needed for the hidden display, Google Maps hand-off and Ride Lock |
| Notifications | Notification access for Maps turns, call alerts and media sessions (album art mode, now playing) |
| Location | While-in-use location for Wi-Fi scanning and the outside temperature |
| Network | Internet for the weather query only; the dash link is the bike's `RE_*` Wi-Fi access point |
| Optional | Phone-state and answer-call permissions for real call state, battery-optimisation exemption for long rides, and the Maps Layers shortcut accessibility service |

The simulator works without Shizuku, Maps or the bike. Setup steps are in
[`docs/SETUP.md`](docs/SETUP.md).

---

## Tested on this repository

| | Tested on this repository |
| --- | --- |
| Phone | Nothing Phone (A069P), Android 17 / Nothing OS — v1.0.0 build, without the motorcycle |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with round Tripper Dash — not tested yet |
| Automated build | 48 test suites / 338 tests and lint clean locally; debug and release APKs built locally; tests, lint and debug build also run in GitHub Actions |

The v1.1.0 build has not been installed on the phone yet. Phone checks so far cover Shizuku helper,
real-mode and simulator rides, Google Maps projection, stick zoom / media / volume / back, quick
launch, the any-app picker and the Liquid Glass Stick controls deck. Album art mode and Ride Lock are
covered by the Robolectric render tests and on-phone simulator/preview checks; the real dash ride is
still pending. See [`docs/VERIFICATION.md`](docs/VERIFICATION.md) for the staged on-bike plan and the
honest list under
[Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).

---

## Install and build

You need JDK 17+ (developed and tested with JDK 21) and Android SDK platform 36 with platform-tools
(`adb`). If Gradle reports an invalid `JAVA_HOME`, point it at a working JDK.

**One command (builds the debug APK and installs it on the attached phone):**

```powershell
.\scripts\install.ps1          # Windows PowerShell; -Release, -SkipBuild, -CheckOnly
./scripts/install.sh           # macOS / Linux; --release, --skip-build, --check
```

**Or run Gradle directly:**

```powershell
$env:JAVA_HOME = 'C:\Users\<you>\.jdks\jbr-21.0.11'

.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

On macOS or Linux use `./gradlew` and forward slashes. The release APK
(`app/build/outputs/apk/release/app-release.apk`) is debug-signed for personal sideloading only.
Unit tests also render real frames for every theme into `app/build/theme-sheet/` using Robolectric,
with no phone attached.

No prebuilt APKs are published here yet. If you installed an earlier pre-rename build, TailGunner
uses a new application ID (`com.tailgunner450.app`): install fresh and remove the old app afterwards.
First-run steps (Shizuku, permissions, simulator) are in [`docs/SETUP.md`](docs/SETUP.md).

---

## Themes and manoeuvre icons

- **[Themes](docs/THEMES.md)** — all 16 palettes, the nine colour-field studios, Blue Hour · Twilight
  Wing, Liquid Chrome, custom wallpapers and dash display modes.
  Wing, Liquid Chrome and dash display modes.
- **[TailGunner Line](docs/ICONS.md)** — the 40-glyph manoeuvre set, roundabout exits 1–19, the
  instruction parser and the debug gallery.

The Winged T Seal icon lives in [`design/icon/`](design/icon/) with its vector master, build script
and exports. **Themes and all artwork in this repository are placeholder art and may change or be
replaced at any time.** See [`docs/BRAND.md`](docs/BRAND.md).

---

## Documentation

The full index is [`docs/README.md`](docs/README.md).

- **Use it** — [Setup](docs/SETUP.md) · [Usage](docs/USAGE.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [First test on the bike](docs/VERIFICATION.md) · [Ride checklist](docs/RIDE_CHECKLIST.md) · [Stock app notes](docs/COMPARISON.md)
- **Under the glass** — [Architecture and safety](docs/ARCHITECTURE.md) · [TailGunner Line icons](docs/ICONS.md) · [Themes](docs/THEMES.md)
- **Project** — [Roadmap](ROADMAP.md) · [Governance](GOVERNANCE.md) · [Contributors](CONTRIBUTORS.md) · [Positioning](docs/POSITIONING.md) · [Press kit](docs/PRESS-KIT.md) · [Brand](docs/BRAND.md) · [Privacy](docs/PRIVACY.md) · [Security](.github/SECURITY.md) · [Contributing](.github/CONTRIBUTING.md) · [Support](.github/SUPPORT.md) · [Code of conduct](.github/CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md) · [Notice](NOTICE.md) · [Agents](AGENTS.md)

---

## Project status and roadmap

- **Current version:** 1.1.0 (versionCode 2) — the TailGunner rename, the original **Winged T Seal**
  icon, album art mode, Ride Lock screen-off navigation and the documentation split into focused
  guides.
- **This is just the start.** More features are coming across navigation, media and themes. See
  [`ROADMAP.md`](ROADMAP.md) for what is next and what is being explored; there are no dates or
  promises.
- **Verified without the motorcycle:** on a Nothing Phone (A069P, Android 17 / Nothing OS) on the
  v1.0.0 build — see [Tested on this repository](#tested-on-this-repository).
- **Still needed:** a real Guerrilla 450 and Tripper Dash for the bike-only checks (dash Wi-Fi
  handshake, real decode and latency, physical stick codes, call key injection, album art on the
  round glass, daylight legibility, thermal and battery behaviour over a full ride with Ride Lock).
  The full list is under
  [Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).
- **Not included yet:** built-in offline routing. See
  [`docs/TROUBLESHOOTING.md#not-yet-included`](docs/TROUBLESHOOTING.md#not-yet-included).

---

## Contributing and access

TailGunner is open source and welcomes contributors: bug reports, bike-test results, documentation,
design, tests and code. You do not need write access to help — fork the repository, make a focused
branch and open a pull request.

Read [`.github/CONTRIBUTING.md`](.github/CONTRIBUTING.md) for checks, rules and the repository map,
and [`GOVERNANCE.md`](GOVERNANCE.md) for how decisions are made. The owner
([@6sEvEn-420](https://github.com/6sEvEn-420)) reviews every pull request and is the only person who
merges. **Write access is never automatic:** if you would like to become a collaborator, open an
**Access request** issue or contact the owner first; the owner reviews every request personally.
Contributors are listed in [`CONTRIBUTORS.md`](CONTRIBUTORS.md).

---

## Stack

Kotlin and Jetpack Compose (Material 3), Shizuku 13.1.5, Android `MediaCodec` / `MediaSession`, AGSL
`RuntimeShader` for live studio FX and Liquid Chrome, and JUnit 4 + Robolectric 4.18.1 for the
off-device render harness. `minSdk 34`, `targetSdk 36`, `compileSdk 36`.

---

## Safety and privacy

- **Firmware safety:** TailGunner sends only the standard K1G control and video packets the stock
  companion sends — handshake, navigation entry, keep-alives, heartbeat, caller/music widgets, button
  acknowledgements and the dash's zoom-label state. No firmware flashing, no ECU or vehicle-setting
  writes, and the privileged helper exposes no arbitrary shell command method. An ignition cycle
  always resets the dash.
- **Local-first:** no accounts, analytics, telemetry, ads or cloud backend. Theme selection, settings,
  wallpapers and the weather cache stay in app-private storage; album art stays in memory only;
  `allowBackup="false"` and clearing app data removes stored data.
- **One external request:** the outside temperature comes from
  `https://api.open-meteo.com/v1/forecast?latitude=…&longitude=…&current=temperature_2m&timezone=auto`
  with coordinates rounded to two decimals (about 1 km), at most every 15 minutes or after 25 km. No
  API key, no account.
- **Local link:** the dash connection is the bike's `RE_*` Wi-Fi access point speaking K1G and RTP.
  Google Maps, Spotify and any other apps you use keep their own data handling.

Details: [`docs/PRIVACY.md`](docs/PRIVACY.md), [`.github/SECURITY.md`](.github/SECURITY.md) and
[`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

---

## Credits and licence

Original code, documentation and procedural artwork are released under the [MIT licence](LICENSE).
Third-party names, marks and libraries are **not** relicensed; see [`NOTICE.md`](NOTICE.md) for the
full scope, asset provenance and library licences.

Protocol behaviour was informed by the open community work of **better-dash** (Apache-2.0),
**TripperDashPlusPlus** (PolyForm Noncommercial 1.0.0, personal reference) and **dash-nav**
(behavioural reference only). No source files from those projects are included here.

---

## Disclaimer

Royal Enfield, Guerrilla 450, Tripper, Google Maps, Spotify, Android, Nothing and Shizuku are
trademarks of their respective owners. TailGunner is an independent personal project, not an official
Royal Enfield app or product. The name also appears in unrelated motorcycle products such as Tailgunner
Exhausts; this project is not connected to them. The themes and all artwork in this repository are
placeholders and may change at any time. See [`docs/BRAND.md`](docs/BRAND.md).
