# Changelog

All notable changes to TailGunner are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and this project uses
[Semantic Versioning](https://semver.org/).

## [1.1.0] - 2026-12-30

### Added

- **Winged T Seal** app icon: original oxblood, gold and ivory roundel with a slab **T**, three
  swept feathers each side, twin pinstripes and a small `450`. Master vector, render script, adaptive
  launcher foreground, splash icon, monochrome vector and export previews live in `design/icon/`.
- `docs/BRAND.md`, `docs/POSITIONING.md`, `docs/PRESS-KIT.md`, `docs/PRIVACY.md`, `ROADMAP.md`,
  `GOVERNANCE.md`, `CONTRIBUTORS.md`, `docs/README.md`, `AGENTS.md` and `CHANGELOG.md`.
- `docs/COMPARISON.md` ? dated, sourced notes on screen-off navigation and the stock Royal Enfield
  app.
- One-command build-and-install helpers: `scripts/install.ps1` and `scripts/install.sh`.
- `.github/CODEOWNERS`, an **Access request** issue form and `.editorconfig`.
- `assets/screenshots/dash-album-art.png` showing the album art home mode.
- Issue forms, pull-request template and Dependabot configuration under `.github/`.
- Repository art in the **Roadside Seal** direction: README icon, oxblood-and-ivory banner, GitHub
  social preview, a 1600×900 **How the signal travels** plate and real in-app screenshots under
  `assets/`. Self-hosted Barlow and Barlow Condensed fonts live under `design/brand/fonts/`
  (SIL OFL 1.1).

### Changed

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
- README and docs now lead with what the app is actually for: Google Maps navigation with the phone
  panel off (**Ride Lock**), no Royal Enfield app needed, **album art on the dash**, sixteen studio
  themes and the honest limits. Added highlights, a stock-app comparison, the roadmap (more features
  are coming), contributor access policy and the placeholder-art note throughout.
- Updated GitHub Actions to current major versions (`checkout@v7`, `setup-java@v6`,
  `setup-android@v4`, `setup-gradle@v6`).
- Corrected the Blue Hour Full-mode description in settings from "Atelier" to **Twilight Wing**.
- Bumped version to 1.1.0 (versionCode 2).
- Noted in README and `docs/BRAND.md` that TailGunner is open source and that the themes and all
  artwork are placeholders that may change at any time.
- Rebuilt repository presentation from the product's own world (the round glass, oxblood enamel,
  gold pinstripes): a Barlow Condensed italic wordmark on oxblood and ivory fields, twin round gauges
  cut from the real dash renders, an Audriva-style centred README header, a how-it-works signal
  plate, and tables for features, requirements and what has actually been tested. Replaced the
  earlier dark serif-and-gold card. Added `docs/POSITIONING.md` and `docs/PRESS-KIT.md`.

### Fixed

- Serialised theme artwork loads so rapid theme taps cannot let an older decode evict the newest
  theme's art; stabilised the rapid-tap theme switch test.

### Removed

- The obsolete Blue Hour launcher-icon generator (`design/theme-studios/build_bluehour_icons.py`);
  the launcher and splash icons no longer derive from Blue Hour theme art.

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
