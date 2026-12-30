# AGENTS.md

Practical guide for AI coding agents working in this repository. Humans are welcome to read it too.
Keep it short: this file should stay under 200 lines.

## First reads

1. [`README.md`](README.md) — what TailGunner is and where everything lives.
2. [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) — component map, firmware safety and reliability
   rules.
3. [`docs/PRIVACY.md`](docs/PRIVACY.md) and [`NOTICE.md`](NOTICE.md) — data-flow and asset/licence boundaries.
4. [`.github/CONTRIBUTING.md`](.github/CONTRIBUTING.md) — checks and PR expectations.
5. [`GOVERNANCE.md`](GOVERNANCE.md), [`ROADMAP.md`](ROADMAP.md) and [`docs/COMPARISON.md`](docs/COMPARISON.md) ? access policy, direction and dated stock-app wording.

## Commands

Use JDK 17+ (tested with JDK 21) and Android SDK platform 36. On Windows, point `JAVA_HOME` at a
working JDK if Gradle reports an invalid one:

```powershell
$env:JAVA_HOME = 'C:\Users\<you>\.jdks\jbr-21.0.11'
.\gradlew.bat testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain
```

Useful subsets (same on macOS/Linux with `./gradlew`):

```powershell
.\gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.ThemeRenderTest" --console=plain
.\gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.PhoneUiRenderTest" --console=plain
.\gradlew.bat lintDebug --console=plain
.\gradlew.bat assembleDebug --console=plain
```

- Unit tests also write rendered PNG sheets to `app/build/theme-sheet/`; inspect them when touching UI,
  themes, typography or icons.
- For a local build + sideload, `scripts/install.ps1` (Windows) and `scripts/install.sh` wrap
  `assembleDebug` and `adb install -r`; `-CheckOnly` / `--check` just reports tools and devices.
- Brand/README art is rebuilt by `python design/brand/render_assets.py` from `design/brand/`.
- There is no emulator or device requirement for the JVM/Robolectric suite. Real-ride checks need a
  phone, Shizuku and the motorcycle (see `docs/VERIFICATION.md`).
- If you change the icon, edit `design/icon/tailgunner-icon.svg` and run
  `python design/icon/build_icons.py`; do not hand-edit the generated PNGs.

## Repository map

| Path | Purpose |
|---|---|
| `app/src/main/java/com/tailgunner450/app/` | App code: `RideService`, `DashLink`, `RideSession`, `DashRenderer`, `DashEncoder`, `VideoRtp`, `RtpSender`, `TxPacing`, `ShizukuBridge`, `PrivilegedService.java`, `Themes.kt`, `StudioFx.kt`, `LiquidChromeArt.kt`, `Weather.kt`, `MainActivity.kt`, `ui/` |
| `app/src/main/aidl/com/tailgunner450/app/` | `IDashPrivileged.aidl`, `IMapsLayersAutomation.aidl` |
| `app/src/debug/` | Debug-only broadcast receiver, debug gallery, debug manifest |
| `app/src/test/java/com/tailgunner450/app/` | JUnit/Robolectric tests and render sheets |
| `app/src/main/res/` and `app/src/main/resources/com/tailgunner450/app/` | Manifest resources, strings, drawables, adaptive icon XML, baked theme assets |
| `design/icon/` | Winged T Seal vector master, build script and PNG previews |
| `design/theme-studios/`, `design/liquid-chrome/`, `design/stick-controls/` | Original art/shader sources and design captures |
| `docs/` | User and engineering guides, indexed in `docs/README.md`; `DEV_LOG.md` and `PERF.md` are dated records |
| `scripts/` | `install.ps1` / `install.sh` build-and-sideload helpers |
| `assets/` | Repository images: `brand/` (banner, social preview, signal plate) and `screenshots/` |
| `.github/` | CI, issue forms, PR template, Dependabot, CODEOWNERS and community files (CONTRIBUTING, SECURITY, SUPPORT, CODE_OF_CONDUCT) |
| Root community docs | `README.md`, `CHANGELOG.md`, `ROADMAP.md`, `GOVERNANCE.md`, `CONTRIBUTORS.md`, `NOTICE.md`, `LICENSE` |

Key runtime flow: `MainActivity` → `RideService` → `ShizukuBridge`/`PrivilegedService` (hidden display,
Maps hand-off, Layers check) and `DashLink` (Wi-Fi + K1G) → `DashRenderer`/`DashEncoder` → `VideoRtp` →
`RtpSender` → dash. `FakeDash` mirrors the dash on loopback for the simulator. `DashRenderer` is the
single source for both the dash frame and the phone preview.

## Invariants — do not break

- **Firmware safety:** only standard read-only K1G control and video packets. No firmware flashing, ECU
  or vehicle-setting writes, and no arbitrary shell-command method on the privileged binder. Unknown
  packets from the dash are ignored, never echoed. The dash theme report (`03 05`) is read-only.
- **Pacing:** ≤ 6 fps video, ≥ 2 ms between any two UDP datagrams, routine status/keep-alive held for a
  ~150 ms quiet gap after a keyframe burst (bounded at 300 ms). Keep `TxPacing`/`RtpSender` tests green.
- **Stream geometry:** 526×300 H.264 stream, cropped to a 263 px circle on the dash; hidden display
  2400×1140 @ 210 dpi; crop 789×450 at (1340, 678); rider arrow at 72.25% / 93%. Nav, calls, safety
  states and toasts must stay inside the round visor and keep their precedence over home content,
  including the album-art home mode.
- **Screen-off streaming:** Ride Lock and normal screen sleep must keep the stream alive; do not add
  wake locks or work that breaks Ride Lock's power-button timer or the thermal ladder.
- **Local-first privacy:** no accounts, analytics, telemetry, ads, cloud sync or new network calls. The
  only external request is the Open-Meteo weather fetch in `Weather.kt` (rounded coordinates, 15 min /
  25 km, cached, 28 °C labelled fallback). Do not log ride history, locations, notifications or tokens.
- **Asset boundary:** do not add official Royal Enfield photos, logos or other third-party brand
  artwork. Theme art and icons are original procedural/vector work; see `NOTICE.md`. Keep historical
  photo-derived material out of the repo and its git history. Themes and all artwork are placeholder
  art: keep that stated in README, brand and press docs.
- **Access and governance:** this is open source; anyone can contribute via issues and pull requests.
  Write access is owner-approved only (@6sEvEn-420). Never add collaborators, grant permissions or
  change repository settings, topics, visibility, releases or licences on your own; point access
  requests to the owner per `GOVERNANCE.md`.
- **Claims about the stock app:** use the dated, sourced wording in `docs/COMPARISON.md`. Do not say
  TailGunner works with the phone powered off or force-stopped, and do not say the official app
  "can't" do screen-off navigation (the March 2026 update began adding it). See also "NoRoyalApp"
  claims: say "does not need the Royal Enfield app" rather than claiming the stock app never works.
- **Package and naming:** production code lives in `com.tailgunner450.app`; display name **TailGunner**;
  the bike model is written *Royal Enfield Guerrilla 450* / *Guerrilla 450*. Do not rename the bike.
- **Release signing:** the release build type is intentionally unminified and debug-signed for personal
  sideloading. Do not add a Play signing config or publishable keys.
- **Honesty:** no fabricated stats, invented benchmarks or unverified on-bike claims. Say what was
  tested on a phone, in the simulator, or not at all. Album art mode and Ride Lock are phone/simulator
  verified; the real-dash ride is still pending.

## Change checklist

- [ ] Scope is focused; no unrelated reformatting or drive-by refactors.
- [ ] New behaviour has a focused unit/Robolectric test, or the PR says why not.
- [ ] `./gradlew testDebugUnitTest lintDebug assembleDebug assembleRelease --console=plain` passes (or
      the relevant subset for docs-only changes; CI runs tests, lint and debug assemble).
- [ ] Rendered sheets under `app/build/theme-sheet/` inspected for visual changes.
- [ ] Docs updated in the right guide (README stays a front door; `docs/README.md` lists every
      guide); user-facing changes recorded in `CHANGELOG.md`.
- [ ] No collaborator, access or repository-setting changes made on your own (owner only, see
      `GOVERNANCE.md`).
- [ ] No secrets, signing material, `local.properties`, APKs, build outputs, device serials, personal
      IPs/coordinates, notifications or ride logs in the diff.
- [ ] `NOTICE.md` / asset credits updated if new third-party material is introduced (prefer not to).

## Notes for agents

- `docs/DEV_LOG.md` and `docs/PERF.md` are append-only historical records in large part. Add a new
  dated section instead of rewriting old measurements; leave old history truthful.
- `docs/VERIFICATION.md` separates what was verified on a phone from what still needs the motorcycle.
  Keep that split honest. `ROADMAP.md` is direction without dates or promises.
- Never print or commit credentials. `local.properties` is ignored. Debug broadcast tests need the
  per-install token from a debuggable build only (`adb shell run-as com.tailgunner450.app cat
  files/debug.token`); never paste it into a public issue.
- The old name "Guerrilla Dash" appears only in the CHANGELOG rename note, a few historical ledger
  entries and the private archive outside the repo; do not reintroduce it in current UI, package
  names, docs, README or repository metadata. The bike model "Guerrilla 450" stays.
