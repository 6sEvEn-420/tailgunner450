# Themes

TailGunner includes **16 themes** split across two shelves in the Dash tab: **Guerrilla 450
colours (11)** and **Heritage editions (5)**. Theme selection stays strictly on the phone — nothing
about your chosen theme is sent to or written on the motorcycle's dash. The dash's own theme byte
(`03 05`) is read only.

**All themes and rendered media in this repository are placeholders and may change.**

## Guerrilla 450 video themes (11)

Every factory finish ships as an **offline PC-rendered 16.0-second seamless MP4 loop**
(`1052×600 @ 30 fps`, 480 frames, H.264 `yuv420p` `bt709`, `+faststart`, uncompressed in
`app/src/main/res/raw/theme_*.mp4`) paired with a **lossless `1052×600` PNG poster** and a
**`448×448` card crop** under `app/src/main/resources/com/tailgunner450/app/`.

Films are produced from `design/theme-videos/build_videos.py` and `render_videos.py` using
4-pass linear HDR (`RGBA16F`), 4× stratified RGSS, SDF raymarching with 1-bounce glossy
reflections, thin-film iridescence, chromatic dispersion, 2-iteration separable Gaussian bloom,
optional shutter motion blur, and AgX filmic tone mapping. Every temporal frequency and camera
path completes an exact integer cycle over `16.0 s`, so frame 480 wraps seamlessly to frame 0 with
no crossfade blur or jump.

- **Phone UI previews** (`ThemeVideoBackdrop.kt`): play the muted 30 fps loop inside a
  centre-cropped `TextureView` that pauses automatically when the window hides.
- **Tripper Dash stream** (`ThemeVideoDashDecoder.kt`): decodes the exact same MP4 forward on the
  ride render thread (`YUV_420_888`), applying a 2×2 luma box filter down to `526×300` at ≤ 6 fps.
  No live GPU shader runs on the phone.
- **Still fallback:** reduced motion, software canvases, tests, City/Minimal mode, custom
  wallpapers, and Full mode with **Animated wallpaper on the dash** turned off draw the matching
  lossless PNG poster instead.

| Theme | Factory finish | Film / scene | Motion chip | MP4 size |
| --- | --- | --- | --- | ---: |
| **Blue Hour** *(default)* | Twilight Blue (2026 Dash) | Optical Gyroid — smoked-sapphire minimal-surface glass vault with champagne-gold rim | Infinite Glass | `2.30 MB` |
| **Porcelain Ice** | Brava Blue (Flash) | Brutalist cryo-concrete hall, cobalt LED slits, volumetric dry-ice laser curtains | Infinite Haze | `2.73 MB` |
| **Hornet Voltage** | Yellow Ribbon (Flash) | Stealth Carbon Turbine Array — faceted octagonal stators, hazard-gold bevels | Infinite Torque | `4.14 MB` |
| **Ember Noir** | Playa Black (Dash) | Obsidian volcanic beach, caldera horizon glow, drifting embers | Infinite Tide | `1.08 MB` |
| **Molten Gilt** | Gold Dip (Dash) | Curl-warped liquid gold over deep oxblood clearcoat lacquer | Infinite Gold | `5.81 MB` |
| **Liquid Chrome** | Smoke Silver (Analogue) | CNC brushed-titanium airfoil louvers with sweeping studio reflections | Infinite Chrome | `5.05 MB` |
| **Relic Bronze** | Peix Bronze | Cast-bronze foundry hall, sodium-amber strobe slits, verdigris gutter lights, smoke beams | Infinite Foundry | `2.79 MB` |
| **Moss & Ash** | Shadow Ash Green | Layered parallax monsoon ridges veiled in drifting mist | Infinite Mist | `0.71 MB` |
| **Acid Bloom** | Apex Green (2026 Apex) | Hyperbolic emerald crystal cathedral — 6-fold mirrored dual-gyroid + iridescent plasma | Infinite Trip | `13.79 MB` |
| **Redline Heat** | Apex Red (2026 Apex) | Midnight GP rumble kerb, rain-slick asphalt, brake-light ribbons | Infinite Apex | `1.38 MB` |
| **Graphite Pulse** | Apex Black (2026 Apex) | Diagonal 2×2 twill stealth carbon matrix with sweeping crimson laser scan | Infinite Scan | `6.40 MB` |

Total theme pack: **`46.19 MB`** across 11 MP4 loops + **`5.21 MB`** across 11 poster PNGs (plus
card crops and circular marks for `bluehour` and `quicksilver`). See
[`design/theme-videos/pack/manifest.json`](../design/theme-videos/pack/manifest.json) for SHA-256
hashes and seam verification metrics, and [`PLAY_STORE.md`](PLAY_STORE.md) for asset-delivery options.

## Heritage editions (5)

Original Canvas/vector themes drawn directly in code (`Themes.kt`):

| Theme | Inspiration | Signature |
| --- | --- | --- |
| **Gilded Madras** | 2021 120th Anniversary Twins | Black Chrome, brass Madras pinstripes, weave texture, serif clock |
| **Kaleido Rush** | 2026 Classic 650 125th Anniversary | Colour-shift fan, clean sky, wave horizon, heavy black clock |
| **Olive Squadron** | 1940–45 WD/RE "Flying Flea" 125 | Olive drab, stencilled star roundel, dotted sky, mono clock |
| **Cherry Chrome** | 1965–67 Continental GT 250 | Twin chrome-bezelled gauges, cherry redline arcs, engineering grid |
| **Tricolour Blitz** | 2025 Shotgun 650 × ICON | Tri-tone ribbons, starlit navy sky, beam horizon, condensed clock |

## Home modes (`DashMode`)

| Mode | Guerrilla 450 film themes (11) | Heritage editions (5) |
| --- | --- | --- |
| **Full** *(default)* | Seamless 16 s MP4 film (or lossless PNG poster if motion is off) + full info layer; the custom wallpaper playlist overrides the backdrop under legibility scrims | Vector signature sky + full info layer; custom wallpaper playlist override |
| **City** | Layered vector sky (gradient, lights, texture, motif, horizon, rings) + full info layer; ignores wallpaper | Plain vertical sky gradient + full info layer |
| **Minimal** | Plain vertical sky gradient + full info layer | Flat `bgBottom` + clock only |

**Album art mode** is a separate takeover: when **Media → On the dash → Album art on the dash** is
on (default) and a titled track plays with no active navigation, the home frame becomes the cover
sleeve with blurred wash, *Title · Artist* capsule, accent progress line, and pause badge.
Navigation, calls, safety states, toasts and the volume-mode pill draw above the album sleeve.

**Custom wallpapers.** The **Dash → Wallpaper** card manages a local playlist of up to eight
photos and MP4 videos under `files/wallpapers/` (`index.json` plus each photo, video and video
poster). **Add photos** downscales images to at most `1.5×` dash size (`1578×900`);
**Add video** accepts up to 1080p, 30 s and 80 MB and generates a `1052×600` poster. Photos hold
for the **Photo hold** interval (`10`, `20`, `40` or `60` s) and videos play their full length, then
the playlist loops. **Horizontal focus**, **Vertical focus**, and **Zoom** (`1.0–2.2×`) frame
photos; videos are centre-cropped. `WallpaperPlayback` is the single schedule used by the dash
renderer (`DashVideoDecoder` decodes imported clips at ≤ 6 fps) and by the phone preview
(`WallpaperBackdrop` plays videos in a clipped `TextureView`). With **Animated wallpaper on the
dash** off, only the first entry is shown as a still. City and Minimal ignore custom wallpapers.

## Rebuild theme films

```powershell
python -u design/theme-videos/build_videos.py
python -u design/theme-videos/render_videos.py
# Or a single theme:
python -u design/theme-videos/render_videos.py --only bluehour
```

`ThemeVideoTest`, `ThemeStudioArtTest`, `ThemeStudioCardArtTest`, `BlueHourStudioArtTest`,
`LiquidChromeArtTest`, `ThemesTest`, and `DashModeRenderTest` verify MP4 headers, posters, cache
bounds, contrast ratios (WCAG AA/AAA), and mode precedence.
