<div align="center">
  <img src="assets/brand/banner.png" alt="TailGunner — the dash that has your back" width="100%">
</div>

# TailGunner

**The dash that has your back.**

TailGunner is an unofficial, local-first Android companion for the **2026 Royal Enfield Guerrilla 450**
with the round Tripper Dash. It projects Google Maps two-wheeler navigation onto the dash, adds media
and call controls, and dresses the round glass in 16 original studio themes — with a clean home screen
whenever navigation is off.

A *tail gunner* is the sweep rider who guards the back of the pack. TailGunner is the same idea for
the Tripper Dash: navigation, now playing, calls and link status in one calm place, built to be read
at a glance on a round glass in daylight.

[![Platform](https://img.shields.io/badge/platform-Android%2014%2B-3DDC84?logo=android&logoColor=white)](#requirements)
[![Kotlin](https://img.shields.io/badge/Kotlin-Compose-7F52FF?logo=kotlin&logoColor=white)](#stack)
[![Version](https://img.shields.io/badge/version-1.1.0-6D4AFF)](#project-status)
[![License](https://img.shields.io/badge/license-MIT-2EA043)](LICENSE)
[![Unofficial](https://img.shields.io/badge/Royal%20Enfield-unofficial-9A1B1B)](#disclaimer)

> **Unofficial project.** Not affiliated with, endorsed by, or supported by Royal Enfield, Google,
> Spotify, Nothing, or Shizuku. Built for personal sideloaded use. No prebuilt APKs are distributed
> here.

**Open source, placeholder art.** TailGunner is open source under the MIT licence. The themes and all
artwork in this repository are placeholders and may be changed or replaced at any time.

## Screenshots

| Blue Hour · Twilight Wing (dash, 526×300) | Liquid Chrome (dash, 526×300) | Ride tab (phone) |
|:---:|:---:|:---:|
| <img src="assets/screenshots/dash-blue-hour.png" alt="TailGunner dash home in Blue Hour Twilight Wing"> | <img src="assets/screenshots/dash-liquid-chrome.png" alt="TailGunner dash home in Liquid Chrome"> | <img src="assets/screenshots/phone-ride.png" alt="TailGunner Ride tab on a phone" width="250"> |

All three are real Robolectric renders / captures of the app, not mockups. More in
[`assets/screenshots/`](assets/screenshots/) and [`docs/THEMES.md`](docs/THEMES.md).

## What it does

- **Google Maps on the dash.** Google Maps two-wheeler navigation runs on a hidden, trusted virtual
  display (2400×1140 at 210 dpi, a 1.5× supersample of its 1600×760 dp layout). A 789×450 crop follows
  the rider arrow and is downscaled once on the GPU to the dash's 526×300 H.264 stream over RTP. Your
  Google account, starred places and voice stay inside Google Maps.
- **Live 3D heading-up view.** The projection stays in Google Maps' tilted guidance view; if Maps
  slips into 2D north-up, TailGunner taps its compass button back. **Traffic** and **Raised buildings**
  are checked once per Maps process and switched on automatically.
- **Turn-by-turn made for the round glass.** Maps notifications become a top-centre turn pill and a
  bottom ETA chip shaped to stay inside the visor. The icons are **TailGunner Line**, an original
  40-glyph set drawn on the Canvas for India's left-hand traffic, including numbered roundabouts 1–19.
- **16 studio themes.** Eleven palettes drawn from Guerrilla 450 colours and five Heritage editions,
  each with its own motif, lights, horizon, texture, rings and display face. Ten have bespoke
  procedural studio art, including **Blue Hour · Twilight Wing** (live AGSL FX) and **Liquid Chrome**
  (a live raymarched liquid-metal studio). Full, City and Minimal modes let you choose how much art
  the glass carries.
- **Media and calls.** Now-playing title, album, artist and cover art from any MediaSession app; a
  selectable quick-launch app on stick-down; and an incoming-call pill answered with stick up, ended
  with stick down. The stick also switches between Media and Volume control on the dash's own media
  screen.
- **Built for a ride.** Stick left/right zooms the map with a real two-finger pinch on the hidden
  display. **Ride Lock** turns the phone panel off while streaming continues. The thermal ladder steps
  frame rate and bitrate down as the battery warms, and the dash's light/dark theme can follow the
  phone's night mode automatically.
- **Real outside temperature.** The dash heartbeat carries phone-local Open-Meteo weather (refreshed
  every 15 minutes or 25 km), with the last cached reading or a clearly labelled 28 °C fallback when
  offline.
- **Simulator included.** A fake dash on loopback exercises the handshake, projection, RTP, stick
  codes, theme reports, calls and media with no motorcycle.

Layers are switched on through the optional, Google Maps-only **Maps Layers shortcut** accessibility
service in about 2 s, or the Shizuku helper's `uiautomator` routine in 11–17 s. Nothing in that check
touches the dash or motorcycle.

## Requirements

- Android 14 or newer phone (API 34+; built against API 36).
- 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash, for real rides.
- [Shizuku](https://shizuku.rikka.app/) running and TailGunner allowed (needed for the hidden display,
  Maps hand-off and Ride Lock). The app walks you through installing, starting and allowing it.
- Notification access for Maps turns and call alerts; while-in-use location for Wi-Fi scanning and the
  outside temperature; internet for the weather query only.
- Optional: phone-state and answer-call permissions for real call state, battery-optimisation
  exemption for long rides, and the Maps Layers shortcut accessibility service.

The simulator works without Shizuku, Maps, or the bike. Full setup steps are in
[`docs/SETUP.md`](docs/SETUP.md).

## Build and install

JDK 17+ (developed and tested with JDK 21) and Android SDK platform 36 are required. If Gradle reports
an invalid `JAVA_HOME`, set it for the shell first:

```powershell
$env:JAVA_HOME = 'C:\Users\<you>\.jdks\jbr-21.0.11'

.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

On macOS or Linux use `./gradlew` and forward slashes. The release APK
(`app/build/outputs/apk/release/app-release.apk`) is unminified and **debug-signed for personal
sideloading only** — it is not a Play Store build. Unit tests also render real frames for every theme
into `app/build/theme-sheet/` using Robolectric, with no phone attached.

## Documentation

| Start here | What is inside |
|---|---|
| [`docs/SETUP.md`](docs/SETUP.md) | Requirements, build, Shizuku setup, first-run checklist |
| [`docs/USAGE.md`](docs/USAGE.md) | Simulator, real ride, stick buttons |
| [`docs/VERIFICATION.md`](docs/VERIFICATION.md) | Staged first test on the bike, abort/recovery, what is still unverified |
| [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md) | Known symptoms, fixes and current limits |

| Reference | What is inside |
|---|---|
| [`docs/THEMES.md`](docs/THEMES.md) | All 16 palettes, studio art pipeline, Blue Hour and Liquid Chrome, DashMode |
| [`docs/ICONS.md`](docs/ICONS.md) | TailGunner Line glyph catalogue and instruction parser |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | Firmware safety, component map, reliability and pacing details |
| [`docs/PERF.md`](docs/PERF.md) | Measured performance and resource ledger |
| [`docs/RIDE_CHECKLIST.md`](docs/RIDE_CHECKLIST.md) | Real-ride validation checklist |
| [`docs/BRAND.md`](docs/BRAND.md) | Name, tagline, colours, Winged T Seal and usage notes |
| [`docs/DEV_LOG.md`](docs/DEV_LOG.md) | Dated engineering history and review notes |

| Project | What is inside |
|---|---|
| [`PRIVACY.md`](PRIVACY.md) | What stays on the phone and the one external weather request |
| [`SECURITY.md`](SECURITY.md) | Private vulnerability reporting and what never to post |
| [`CONTRIBUTING.md`](CONTRIBUTING.md) | PR rules, checks and behaviour that must not regress |
| [`CHANGELOG.md`](CHANGELOG.md) | Release history (Keep a Changelog) |
| [`NOTICE.md`](NOTICE.md) | Licence scope, original artwork and third-party credits |
| [`AGENTS.md`](AGENTS.md) | Practical map for AI coding agents working in this repo |

## Project status

- **Current version:** 1.1.0 (versionCode 2) — the TailGunner rename and the original **Winged T Seal**
  app icon, with the documentation split into focused guides.
- **Verified without the motorcycle:** on a Nothing Phone (A069P, Android 17 / Nothing OS) — Shizuku
  helper, real-mode and simulator rides, Google Maps projection, stick zoom/media/volume/back,
  quick launch, the any-app picker and the Liquid Glass Stick controls deck. Automated tests, lint
  and both APK builds are run locally and in GitHub Actions; see [`docs/PERF.md`](docs/PERF.md) for the
  latest pass and [`docs/VERIFICATION.md`](docs/VERIFICATION.md) for the staged on-bike plan.
- **Still needed:** a real Guerrilla 450 and Tripper Dash for the bike-only checks (dash Wi-Fi
  handshake, real decode/latency, physical stick codes, call key injection, daylight legibility,
  thermal and battery behaviour over a full ride). The full list is under
  [Still needs the motorcycle](docs/VERIFICATION.md#still-needs-the-motorcycle).
- **Not included yet:** built-in offline routing (the offline story is Google Maps' own offline maps
  plus the dash home screen, media and calls). See
  [`docs/TROUBLESHOOTING.md`](docs/TROUBLESHOOTING.md#not-yet-included).

## Stack

Kotlin and Jetpack Compose (Material 3), Shizuku 13.1.5, Android `MediaCodec`/`MediaSession`, AGSL
`RuntimeShader` for live studio FX and Liquid Chrome, JUnit 4 + Robolectric 4.18.1 for the off-device
render harness. `minSdk 34`, `targetSdk 36`, `compileSdk 36`.

## Safety and privacy

- **Firmware safety:** TailGunner sends only the standard K1G control and video packets the stock
  companion sends — handshake, navigation entry, keep-alives, heartbeat, caller/music widgets, button
  acknowledgements and the dash's zoom-label state. No firmware flashing, no ECU or vehicle-setting
  writes, and the privileged helper exposes no arbitrary shell command method. An ignition cycle always
  resets the dash.
- **Local-first:** no accounts, analytics, telemetry, ads or cloud backend. Theme selection, settings,
  wallpapers and the weather cache stay in app-private storage; `allowBackup="false"` and clearing app
  data removes them.
- **One external request:** the outside temperature comes from
  `https://api.open-meteo.com/v1/forecast?latitude=…&longitude=…&current=temperature_2m&timezone=auto`
  with coordinates rounded to two decimals (about 1 km), at most every 15 minutes or after 25 km. No
  API key, no account.
- **Local link:** the dash connection is the bike's `RE_*` Wi-Fi access point speaking K1G and RTP.
  Google Maps, Spotify and any other apps you use keep their own data handling.
- Details: [`PRIVACY.md`](PRIVACY.md), [`SECURITY.md`](SECURITY.md) and
  [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## Credits and licence

Original code, documentation and procedural artwork are released under the [MIT licence](LICENSE).
Third-party names, marks and libraries are **not** relicensed; see [`NOTICE.md`](NOTICE.md) for the
full scope, asset provenance and library licences.

Protocol behaviour was informed by the open community work of **better-dash** (Apache-2.0),
**TripperDashPlusPlus** (PolyForm Noncommercial 1.0.0, personal reference) and **dash-nav**
(behavioural reference only). No source files from those projects are included here.

## Disclaimer

Royal Enfield, Guerrilla 450, Tripper, Google Maps, Spotify, Android, Nothing and Shizuku are
trademarks of their respective owners. TailGunner is an independent personal project, not an official
Royal Enfield app or product. The name also appears in unrelated motorcycle products such as Tailgunner
Exhausts; this project is not connected to them. See [`docs/BRAND.md`](docs/BRAND.md).
