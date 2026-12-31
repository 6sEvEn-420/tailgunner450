# Brand

Reference guide for TailGunner's name, icon, palette, and repository visuals. This is an
open-source, unofficial project. **Themes and artwork in this repository are placeholders and may
change.**

## Name

- **Display name:** `TailGunner` (one word, capital T and G).
- **Tagline:** *The dash that has your back.*
- **Application ID / package:** `com.tailgunner450.app`
- **Repository:** [`6sEvEn-420/tailgunner450`](https://github.com/6sEvEn-420/tailgunner450)
- **Scope:** personal companion for the 2026 Royal Enfield Guerrilla 450 and its round Tripper Dash.
  Not affiliated with, endorsed by, or supported by Royal Enfield. Unrelated to Tailgunner Exhausts.

The name comes from the sweep rider who rides at the back of a pack, watches everyone's line, and
keeps things moving.

## Voice

Direct, technical, and honest. State real numbers, exact behaviour, and what still needs hardware
testing. Skip hype, vague adjectives, and exaggerated claims.

## Chrome Monolith (app icon)

Original offline HDR studio render built around a liquid-chrome **T-slash monogram** on a cool
obsidian-slate plate:

- Machined chrome top bar and angled stem with a detached diagonal trailing slash, sharp cool
  highlights and subtle warm rim reflections
- Dark slate plate with a soft upper-left studio sheen so the monogram stays legible at 48 px
- Source masters in `design/icon/`:
  - `tailgunner-icon-1024.png` — full-bleed 1024×1024 studio master
  - `tailgunner-icon-foreground-1024.png` — transparent cut-out of the T-slash and bloom
  - `tailgunner-icon-squircle-1024.png` — squircle-masked launcher preview from the master render
- Rendered by `python design/icon/build_icons.py` into `tailgunner-icon-512.png`,
  `preview-192.png`, `preview-96.png`, `preview-48.png`, `preview-adaptive.png`,
  `assets/brand/icon-192.png`, and the Android drawables `ic_launcher_foreground.png` (432×432
  transparent, 66 dp safe) and `ic_splash_icon.png` (432×432 transparent)
- Android adaptive layers: `app/src/main/res/drawable/ic_launcher_background.xml` (obsidian radial
  slate) and `app/src/main/res/drawable/ic_launcher_monochrome.xml` (single-colour T-slash for
  Android 13+ themed icons)
- The in-app header mark (`BrandMark` in `ui/StudioGlyphs.kt`) redraws the same monogram in Canvas
  with a chrome gradient, so it needs no bitmap asset at small sizes

Do not hand-edit generated PNGs, recolour the mark into official Royal Enfield branding, or add RE
logos.

## Repository art system — Chrome Monolith

Repository headers, social previews, and the architecture schematic use a cool metallic telemetry
look drawn from the icon: obsidian slate ground, silver-chrome metal, and one ice highlight.

| Token | Hex | Use |
| --- | --- | --- |
| Obsidian | `#05070B` | Primary background |
| Graphite Slate | `#0E141E` | Panels, bezels and diagram frames |
| Brushed Steel | `#B9C6D8` | Secondary metal and borders |
| Liquid Chrome | `#E7EEF7` | Wordmark, metallic plate, primary ink |
| Ice Highlight | `#8CC2FF` | Single accent: dots, active rules, links |
| Slate Muted | `#8B99AC` | Secondary copy and specs |
| Titanium Ink | `#F4F7FB` | High-contrast labels |

- **Type:** `Archivo Black` (display wordmark and metrics) and `Archivo` (variable body/UI),
  self-hosted in `design/brand/fonts/` under SIL OFL 1.1 (`OFL-Archivo.txt`, `OFL-ArchivoBlack.txt`).
- **Sources:**
  - `design/brand/banner.html` → `assets/brand/banner.png` (`1280×420`)
  - `design/brand/social-preview.html` → `assets/brand/social-preview.png` (`1280×640`)
  - `design/brand/how-it-works.html` → `assets/brand/how-it-works.png` (`1600×900`)
- **Dash navigation demo:** `design/brand/nav-map.html` draws the Google-Maps-style simulated crop
  (`nav-map-789.png`, 789×450); `NavigationDemoRenderTest` renders the real `nav-stream-526x300.png`
  frame through `DashRenderer` with the turn card (`120 m · Residency Rd`)
  and ETA pill (`09:47 · 6 min · 2.4 km`); `design/brand/nav-cluster.html` places that 526×300
  stream in the top 300 px of a 526 px round glass (top arc clip) over a 226 px reproduction of the
  stock Tripper Dash native cluster (heading ribbon, speed, gear, fuel, clock, temperature, ODO,
  bezel mark) built from the Royal Enfield owner's manual navigation-view page and public owner
  review photos. Outputs: `design/brand/tripper-dash-navigation.png` (1400×1400 transparent round
  cluster, also used as the README banner's right-hand dial) and `assets/brand/navigation-demo.png`
  (1600×1080 demo plate). Rebuild after the test: `python design/brand/build_navigation_demo.py`.
  The map artwork is an original simulation and the bottom cluster is redrawn, not copied from
  Royal Enfield artwork. The plate notes the dash-synced light/dark map: Dash Dark switches night
  mode on; Dash Auto follows sunrise/sunset at the rider's location (pair Google Maps → Navigation
  → Color scheme Automatic with Auto, Night with Dark).
- **Rebuild:** `python design/brand/render_assets.py` (uses headless Chrome/Edge + Pillow).
- **Live showcase loops:** `LiveRenderSheetTest` renders transparent 526×300 `live-overlay-<id>.png`
  frames with the real DashRenderer clock/media/status overlay; `python design/brand/build_live_showcase.py`
  composites them over the 16 s theme films (`design/theme-videos/pack/`) with the matching legibility
  scrims. It writes `assets/screenshots/dash-{blue-hour,moss-ash,molten-gilt,liquid-chrome}-live.webp`
  (native 526×300 animated WebP, 30 fps, 16 s loop, README order) and matching 526×300 `dash-*.png`
  posters. Animated WebP autoplays in GitHub Markdown while keeping gradients crisp and text legible;
  these four are inspired by real Guerrilla 450 colours: Twilight Blue, Shadow Ash Green, Gold Dip
  and Smoke Silver.
- **Social preview upload:** GitHub Settings → General → Social preview →
  `assets/brand/social-preview.png`.

## Public-facing rules

- Always include "unofficial" in repo descriptions and store copy.
- Keep third-party marks (Royal Enfield, Guerrilla 450, Tripper, Google Maps, Spotify, Android,
  Nothing, Shizuku) descriptive only.
- Review trademarks and Play policies before any store publication — see
  [`PLAY_STORE.md`](PLAY_STORE.md).
