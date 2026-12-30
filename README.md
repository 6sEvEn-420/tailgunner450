<p align="center">
  <img src="assets/brand/icon-192.png" width="96" height="96" alt="TailGunner Winged T Seal" />
</p>

<h1 align="center">TailGunner</h1>

<p align="center">
  <strong>The dash that has your back.</strong><br />
  Unofficial Android companion for the 2026 Royal Enfield Guerrilla 450 and its round Tripper Dash.<br />
  Google Maps navigation, media and calls on the round glass, finished in sixteen original studio themes.
</p>

<p align="center">
  <sub>Android 14+ &nbsp;·&nbsp; Kotlin / Jetpack Compose &nbsp;·&nbsp; MIT licence &nbsp;·&nbsp; Open source, placeholder artwork</sub>
</p>

<p align="center">
  <sub><a href="docs/SETUP.md"><strong>Setup</strong></a> &nbsp;·&nbsp; <a href="docs/USAGE.md">Usage</a> &nbsp;·&nbsp; <a href="docs/VERIFICATION.md#still-needs-the-motorcycle">Bike checks pending</a> &nbsp;·&nbsp; <a href="docs/PRESS-KIT.md">Press kit</a> &nbsp;·&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;·&nbsp; <a href="docs/POSITIONING.md">Positioning</a></sub>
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
> here.
>
> **Open source, placeholder art.** TailGunner is open source under the MIT licence. The themes and
> all artwork in this repository are placeholders and may be changed or replaced at any time.

---

## Contents

- [Overview](#overview)
- [Features](#features)
- [Requirements](#requirements)
- [Tested on this repository](#tested-on-this-repository)
- [Build and install](#build-and-install)
- [Themes and manoeuvre icons](#themes-and-manoeuvre-icons)
- [Documentation](#documentation)
- [Project status](#project-status)
- [Stack](#stack)
- [Safety and privacy](#safety-and-privacy)
- [Credits and licence](#credits-and-licence)
- [Disclaimer](#disclaimer)

---

## Overview

TailGunner runs Google Maps two-wheeler navigation on a hidden, trusted virtual display and sends one
clean, round-glass-friendly feed to the dash. The bike keeps its own buttons; the phone does the
thinking.

<p align="center">
  <img src="assets/brand/how-it-works.png" width="100%" alt="TailGunner signal path: a phone running Google Maps, media and calls feeds a hidden 2400 × 1140 virtual display; a 789 × 450 crop follows the rider arrow, is downscaled once on the GPU to a 526 × 300 H.264 stream, and reaches the round Tripper Dash over local Wi-Fi." />
</p>

<p align="center"><sub>Phone → hidden display → 789 × 450 crop → GPU downscale → 526 × 300 H.264 over RTP → the round glass.</sub></p>

The phone opens a hidden display with Shizuku, keeps Google Maps in its tilted guidance view and
follows the rider arrow with a 789 × 450 crop. One GPU pass turns that crop into the 526 × 300 H.264
stream the dash expects, sent over the bike's own Wi-Fi access point. TailGunner also draws the round
home screen, the turn pill and ETA chip, media, calls and every theme from a single renderer, so what
you preview on the phone is what the glass shows.

A few things it does not do:

- No built-in offline routing. Offline navigation is Google Maps' own offline maps; TailGunner still
  provides the home screen, themes, media and calls off-network.
- No accounts, telemetry, analytics, ads or cloud sync.
- Not a Play Store build. The release APK is unminified and debug-signed for personal sideloading.
- No firmware writes, no ECU changes and no vehicle-setting edits. See [Safety and privacy](#safety-and-privacy).

---

## Features

| Area | Details |
| --- | --- |
| Maps on the round glass | Projects Google Maps two-wheeler navigation onto a hidden 2400 × 1140 display at 210 dpi (a 1.5× supersample of Maps' 1600 × 760 dp layout). A 789 × 450 crop follows the rider arrow and is downscaled once on the GPU to 526 × 300 H.264 over RTP. Your Google account, starred places and voice stay inside Google Maps. |
| Live 3D guidance | Stays in Maps' tilted heading-up view; if Maps slips into 2D north-up, TailGunner taps its compass button back. **Traffic** and **Raised buildings** are switched on once per Maps process. |
| Turn-by-turn for a circle | Maps notifications become a top-centre turn pill and a bottom ETA chip shaped to stay inside the visor. The icons are **TailGunner Line**, an original 40-glyph set drawn on Canvas for left-hand traffic, including numbered roundabouts 1–19. |
| 16 studio themes | Eleven palettes drawn from Guerrilla 450 colours and five Heritage editions, each with its own motif, lights, horizon, texture, rings and display face. Ten have bespoke procedural studio art, including **Blue Hour · Twilight Wing** (live AGSL FX) and **Liquid Chrome** (a live raymarched liquid-metal studio). Full, City and Minimal modes control how much art the glass carries. |
| Media and calls | Now-playing title, album, artist and cover art from any MediaSession app; a selectable quick-launch app on stick-down; an incoming-call pill answered with stick up and ended with stick down. The stick also switches the dash's own media screen between Media and Volume control. |
| Ride controls | Stick left/right zooms the map with a real two-finger pinch on the hidden display. **Ride Lock** turns the phone panel off while streaming continues. The thermal ladder steps frame rate and bitrate down as the battery warms, and the dash light/dark theme can follow the phone's night mode. |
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
| Helper | [Shizuku](https://shizuku.rikka.app/) running, with TailGunner allowed — needed for the hidden display, Maps hand-off and Ride Lock |
| Notifications | Notification access for Maps turns and call alerts |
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
launch, the any-app picker and the Liquid Glass Stick controls deck. See
[`docs/VERIFICATION.md`](docs/VERIFICATION.md) for the staged on-bike plan and the honest list under
[Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).

---

## Build and install

JDK 17+ (developed and tested with JDK 21) and Android SDK platform 36 are required. If Gradle reports
an invalid `JAVA_HOME`, set it for the shell first:

```powershell
$env:JAVA_HOME = 'C:\Users\<you>\.jdks\jbr-21.0.11'

.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

On macOS or Linux use `./gradlew` and forward slashes. The release APK
(`app/build/outputs/apk/release/app-release.apk`) is debug-signed for personal sideloading only.
Unit tests also render real frames for every theme into `app/build/theme-sheet/` using Robolectric,
with no phone attached.

Upgrading from the earlier Guerrilla Dash build uses a new application ID
(`com.tailgunner450.app`), so install TailGunner fresh and remove the old app afterwards.

---

## Themes and manoeuvre icons

- **[Themes](docs/THEMES.md)** — all 16 palettes, the procedural studio art, Blue Hour · Twilight
  Wing, Liquid Chrome and dash display modes.
- **[TailGunner Line](docs/ICONS.md)** — the 40-glyph manoeuvre set, roundabout exits 1–19, the
  instruction parser and the debug gallery.

The Winged T Seal icon lives in [`design/icon/`](design/icon/) with its vector master, build script
and exports. The themes and all artwork are placeholders and may change at any time; see
[`docs/BRAND.md`](docs/BRAND.md).

---

## Documentation

- **Use it** — [Setup](docs/SETUP.md) · [Usage](docs/USAGE.md) · [Troubleshooting](docs/TROUBLESHOOTING.md) · [First test on the bike](docs/VERIFICATION.md) · [Ride checklist](docs/RIDE_CHECKLIST.md)
- **Under the glass** — [Architecture and safety](docs/ARCHITECTURE.md) · [TailGunner Line icons](docs/ICONS.md) · [Themes](docs/THEMES.md) · [Performance ledger](docs/PERF.md) · [Engineering log](docs/DEV_LOG.md)
- **Project** — [Positioning](docs/POSITIONING.md) · [Press kit](docs/PRESS-KIT.md) · [Brand](docs/BRAND.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md) · [Contributing](CONTRIBUTING.md) · [Support](SUPPORT.md) · [Code of conduct](CODE_OF_CONDUCT.md) · [Changelog](CHANGELOG.md) · [Notice](NOTICE.md) · [Agents](AGENTS.md)

---

## Project status

- **Current version:** 1.1.0 (versionCode 2) — the TailGunner rename, the original **Winged T Seal**
  icon and the documentation split into focused guides.
- **Verified without the motorcycle:** on a Nothing Phone (A069P, Android 17 / Nothing OS) on the
  v1.0.0 build — see [Tested on this repository](#tested-on-this-repository).
- **Still needed:** a real Guerrilla 450 and Tripper Dash for the bike-only checks (dash Wi-Fi
  handshake, real decode and latency, physical stick codes, call key injection, daylight legibility,
  thermal and battery behaviour over a full ride). The full list is under
  [Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).
- **Not included yet:** built-in offline routing. See
  [`docs/TROUBLESHOOTING.md#not-yet-included`](docs/TROUBLESHOOTING.md#not-yet-included).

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
  wallpapers and the weather cache stay in app-private storage; `allowBackup="false"` and clearing app
  data removes them.
- **One external request:** the outside temperature comes from
  `https://api.open-meteo.com/v1/forecast?latitude=…&longitude=…&current=temperature_2m&timezone=auto`
  with coordinates rounded to two decimals (about 1 km), at most every 15 minutes or after 25 km. No
  API key, no account.
- **Local link:** the dash connection is the bike's `RE_*` Wi-Fi access point speaking K1G and RTP.
  Google Maps, Spotify and any other apps you use keep their own data handling.

Details: [`PRIVACY.md`](PRIVACY.md), [`SECURITY.md`](SECURITY.md) and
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
Exhausts; this project is not connected to them. See [`docs/BRAND.md`](docs/BRAND.md).
