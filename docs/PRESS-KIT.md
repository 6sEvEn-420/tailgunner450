# Press and link kit

Accurate facts, short descriptions, and reusable assets for **TailGunner v1.1.0** (30 December 2026).

## Boilerplate

**Tagline:** The dash that has your back.

**One line:** Unofficial open-source Android companion that streams Google Maps, album art, media,
and calls to the round Tripper Dash of the 2026 Royal Enfield Guerrilla 450 with the phone screen
off.

**Short (40 words):**
TailGunner is an open-source Android companion for the 2026 Royal Enfield Guerrilla 450 and its
round Tripper Dash. It streams Google Maps with the phone screen off, adds full-bleed album art mode,
ships 16 themes — eleven backed by seamless 16 s HDR video loops — and plays your own photos and
short videos as live dash wallpapers.

## Quick facts

| | |
| --- | --- |
| Name | TailGunner (working name; no formal trademark clearance) |
| Category | Unofficial Android companion for the Royal Enfield Tripper Dash |
| Platform | Android 14+ (`minSdk 34`, `targetSdk 36`, `compileSdk 36`) |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with round Tripper Dash |
| Version | v1.1.0 (`versionCode 2`), 30 December 2026 |
| Licence | MIT (source, docs, icons, and rendered theme media) |
| Themes | 16 total: 11 Guerrilla 450 factory colours with seamless 16 s `1052 × 600` HDR MP4 loops + lossless PNG posters (`47.74 MB` + `5.19 MB`), plus 5 Heritage palettes and a live custom wallpaper library (up to 8 photos and short MP4 videos) |
| Source | <https://github.com/6sEvEn-420/tailgunner450> |
| Issues | <https://github.com/6sEvEn-420/tailgunner450/issues> |
| Packaging | Source build (`scripts/install.ps1` / `install.sh`). No Play Store listing yet — see [`PLAY_STORE.md`](PLAY_STORE.md) |
| Helper | Shizuku for the hidden virtual display, Maps hand-off, and Ride Lock |

## Key features

- **Screen-off Google Maps.** Hidden `2400 × 1140 @ 210 dpi` display (`1.5×` supersampled),
  `789 × 450` rider-arrow crop, single-pass GPU downscale to `526 × 300` H.264 over RTP.
- **Dash-synced light/dark map.** Follow the dash's theme report: **Dash Dark** puts the phone in
  night mode, **Dash Auto** tracks sunrise/sunset where you ride, and your original night mode
  returns at ride end. Pair Google Maps → Navigation → **Color scheme**: **Automatic** with Auto,
  **Night** with Dark, so the map's navigation colours match the cluster.
- **Eleven seamless 16 s HDR video loops.** Rendered offline with WebGL2 (`RGBA16F`, 4× RGSS,
  Gaussian bloom, AgX tone mapping) and encoded via `ffmpeg` (`libx264`). Decoded on-device via
  `MediaCodec` at ≤ 6 fps for the dash stream and looped muted at 30 fps in phone previews.
- **Album art mode.** Full-bleed cover art, blurred cover wash, *Title · Artist* capsule, accent
  progress bar, and pause badge while music plays without active navigation.
- **TailGunner Line.** 40 original Canvas manoeuvre glyphs for left-hand traffic, including
  numbered roundabout exits `1–19`.
- **Handlebar stick and calls.** Pinch-zoom map, Media/Volume toggle, quick-launch app picker, and
  incoming call answer/end.
- **Live custom wallpapers.** A local playlist of up to eight photos (multi-select, resized to
  `1.5×` dash size, focus and `1.0–2.2×` zoom framing) and MP4 videos (up to 1080p, 30 s, 80 MB).
  Photos hold for 10/20/40/60 s, videos play their full length; motion follows **Animated wallpaper
  on the dash**, off shows the first entry as a still. Nothing leaves the phone.
- **Loopback simulator.** Tests handshake, H.264 RTP, stick codes, theme reports, calls, and media
  with no motorcycle attached.

## Known limits

- **Motorcycle testing is still pending.** Verified on a Nothing Phone (A069P, Android 17) without
  the bike; real-ride checks are listed in [`VERIFICATION.md`](VERIFICATION.md#still-needs-the-motorcycle).
- **Screen off, not phone off.** The foreground service, Wi-Fi link, and Shizuku helper must stay
  alive.
- **No built-in offline routing.** Offline routing relies on Google Maps offline maps.
- **No Play listing yet.** The current release APK is debug-signed for personal sideloading while
  Shizuku/restricted-API flavor decisions in [`PLAY_STORE.md`](PLAY_STORE.md) are finalized.
- **One external call:** rounded Open-Meteo ambient temperature lookup. Zero accounts, telemetry,
  analytics, ads, or cloud sync.
- **Unofficial.** Not affiliated with Royal Enfield, Google, Spotify, Nothing, Shizuku, or
  Tailgunner Exhausts.

## Assets

| Asset | Size | File |
| --- | --- | --- |
| App icon master | 1024 × 1024 PNG | [../design/icon/tailgunner-icon-1024.png](../design/icon/tailgunner-icon-1024.png) |
| App icon (store / README) | 512 × 512 PNG | [../design/icon/tailgunner-icon-512.png](../design/icon/tailgunner-icon-512.png) |
| Banner | 1280 × 420 PNG | [../assets/brand/banner.png](../assets/brand/banner.png) |
| Social preview | 1280 × 640 PNG | [../assets/brand/social-preview.png](../assets/brand/social-preview.png) |
| Architecture plate | 1600 × 900 PNG | [../assets/brand/how-it-works.png](../assets/brand/how-it-works.png) |
| Navigation demo plate | 1600 × 1080 PNG | [../assets/brand/navigation-demo.png](../assets/brand/navigation-demo.png) |
| Tripper Dash navigation cluster | 1400 × 1400 transparent PNG | [../design/brand/tripper-dash-navigation.png](../design/brand/tripper-dash-navigation.png) |
| Navigation stream frame | 526 × 300 PNG | [../design/brand/navigation-stream-526x300.png](../design/brand/navigation-stream-526x300.png) |
| Dash — Blue Hour live loop | 526 × 300 @ 30 fps animated WebP | [../assets/screenshots/dash-blue-hour-live.webp](../assets/screenshots/dash-blue-hour-live.webp) |
| Dash — Moss & Ash live loop | 526 × 300 @ 30 fps animated WebP | [../assets/screenshots/dash-moss-ash-live.webp](../assets/screenshots/dash-moss-ash-live.webp) |
| Dash — Molten Gilt live loop | 526 × 300 @ 30 fps animated WebP | [../assets/screenshots/dash-molten-gilt-live.webp](../assets/screenshots/dash-molten-gilt-live.webp) |
| Dash — Liquid Chrome live loop | 526 × 300 @ 30 fps animated WebP | [../assets/screenshots/dash-liquid-chrome-live.webp](../assets/screenshots/dash-liquid-chrome-live.webp) |
| Dash — Blue Hour poster | 526 × 300 PNG | [../assets/screenshots/dash-blue-hour.png](../assets/screenshots/dash-blue-hour.png) |
| Dash — Moss & Ash poster | 526 × 300 PNG | [../assets/screenshots/dash-moss-ash.png](../assets/screenshots/dash-moss-ash.png) |
| Dash — Molten Gilt poster | 526 × 300 PNG | [../assets/screenshots/dash-molten-gilt.png](../assets/screenshots/dash-molten-gilt.png) |
| Dash — Liquid Chrome poster | 526 × 300 PNG | [../assets/screenshots/dash-liquid-chrome.png](../assets/screenshots/dash-liquid-chrome.png) |
| Dash — Acid Bloom poster | 526 × 300 PNG | [../assets/screenshots/dash-acidcanopy.png](../assets/screenshots/dash-acidcanopy.png) |
| Dash — Hornet Voltage poster | 526 × 300 PNG | [../assets/screenshots/dash-waspseason.png](../assets/screenshots/dash-waspseason.png) |
| Dash — Album art mode | 526 × 300 PNG | [../assets/screenshots/dash-album-art.png](../assets/screenshots/dash-album-art.png) |
| Theme pack grid | 1200 px wide PNG | [../assets/screenshots/themes-grid.png](../assets/screenshots/themes-grid.png) |
| Phone — Ride tab | 824 × 1691 PNG | [../assets/screenshots/phone-ride.png](../assets/screenshots/phone-ride.png) |

## Brand notes

- **Palette (repo art ? Chrome Monolith):** Obsidian `#05070B`, Graphite Slate `#0E141E`,
  Brushed Steel `#B9C6D8`, Liquid Chrome `#E7EEF7`, Ice Highlight `#8CC2FF`, Titanium Ink `#F4F7FB`,
  Slate Muted `#8B99AC`.
- **Type:** `Archivo Black` and `Archivo` (SIL OFL 1.1, `design/brand/fonts/`).
- **Icon:** Chrome Monolith (`design/icon/tailgunner-icon-1024.png`). Keep the liquid-chrome T-slash
  on its obsidian slate plate intact; do not recolour or add Royal Enfield marks.
- Full reference: [`BRAND.md`](BRAND.md).

## Contact

- Bugs, feedback, and test reports: <https://github.com/6sEvEn-420/tailgunner450/issues>
- Security reports: see [`.github/SECURITY.md`](../.github/SECURITY.md)
- Collaborator requests: open an **Access request** issue
