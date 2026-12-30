# TailGunner studio themes — procedural colour fields, Twilight Wing and live AGSL

Ten of the eleven Guerrilla 450 colour themes have their own procedural artwork here: the nine
studio colours (`cobaltcrest`, `waspseason`, `playanoir`, `gildedember`, `bronzepatina`, `ashfall`,
`acidcanopy`, `scarletapex`, `apexnoir`) and the Blue Hour flagship (`bluehour`). Each is a
self-contained WebGL fragment shader in this folder, rendered offline with `render.ps1`. No
photographic imagery, third-party artwork, text or logos are used — the shaders, their baked
outputs, icons and live AGSL FX passes are original MIT-licensed project assets.

Heritage and Liquid Chrome (`quicksilver`) are separate: Heritage keeps its drawn skies; Liquid
Chrome keeps its live AGSL raymarched studio in `LiquidChromeArt.kt` / `design/liquid-chrome/`.

## Art direction

The nine studio colours are **colour fields**: abstract, code-drawn light scenes built from ribbons,
sweeps, ember veining, stratified patina, fog or pulse lines in each paint's palette. There are no
rendered props or photographic objects; every field keeps the top-centre clock/date zone calm, the
left copy zone quiet, and the focal interest in the right half.

| Theme | Palette | Colour field in Full |
| --- | --- | --- |
| `bluehour` — Blue Hour (flagship) | Twilight Blue, cobalt, champagne gold | **Twilight Wing:** a cantilevered twilight-blue lacquer wing with icy strip reflections, champagne coachlines and two gold tail strakes on a forged-carbon swan-neck keel and machined gunmetal plinth, a warm golden projector optic in a bronze barrel with a gold bezel and orbit crescent, a wet mirror floor with an amber pool and a deep blue-hour cyclorama with leaning light shafts, mist and bokeh. |
| `cobaltcrest` — Porcelain Ice | porcelain white, cobalt, glacier blue | Ice-silk ribbons of cobalt and porcelain white sweep over deep navy with a frost bloom and a few ice specks. |
| `waspseason` — Hornet Voltage | wasp yellow, violet, carbon black | Wasp-yellow hazard bands slice diagonally across a deep violet field, edged with red and cyan fringes. |
| `playanoir` — Ember Noir | obsidian black, ember red, gold | Glowing ember veins branch through velvet smoke over a dark umber ground, with gold sparks. |
| `gildedember` — Molten Gilt | molten gold, oxblood crimson | Liquid gold ribbons flow across a crimson-to-oxblood field with a bright gold core and soft bokeh. |
| `bronzepatina` — Relic Bronze | aged bronze, verdigris | Brushed bronze strata meet a verdigris patina slab, picked out by a soft museum light. |
| `ashfall` — Moss & Ash | charcoal basalt, sage moss, ash | Sage-lit fog drifts over charcoal slate with two low mist veils and sparse pale ash flecks. |
| `acidcanopy` — Acid Bloom | deep emerald, acid lime, cobalt | A single acid-lime light blade, fringed in cyan, cuts through dappled emerald canopy shadows. |
| `scarletapex` — Redline Heat | race red, graphite carbon | A race-red light sweep with parallel speed streaks and a white-hot core crosses dark graphite weave. |
| `apexnoir` — Graphite Pulse | graphite, signal red | A red ECG-style pulse line and faint echo run across a graphite field with a soft steel sheen. |

Each colour's field is written for the app: the interest sits in the right half of the 1052x600
stage, the top-centre clock/date/hint zone is kept calm, and the left ~40% stays quiet for the hero
title, blurb and chips. Focus points for card crops live in `bake_assets.py` and must stay in sync
with `ThemeStudioArt.focus` in Kotlin.

## Live AGSL FX (Android 13+ RuntimeShader)

- **StudioFx.kt** runs one single-pass AGSL program per animated theme (nine fields + `bluehour`),
  sampling the baked stage with `uniform shader base;`. The nine fields share one compact,
  parametrised pass: gentle breathing zoom and drift, a travelling soft light band in the theme's
  accent colours, and theme-tinted drifting motes. Blue Hour keeps its own bespoke choreography
  (flowing lacquer pigments, a clearcoat band, flake sparkles, a breathing golden optic with an
  anamorphic streak, bezel/strake glints, floor ripples and pools, mist, rays and dust motes).
  All use the same interface: `base`, `iResolution`, `uStageRes`, `iTime` (seconds mod 3600).
- **Dash stream**: `DashRenderer.paintThemeStudio` / `paintBlueHourStage` share
  `paintStageWithFx`, running the same pass on the hardware encoder canvas at 6 fps when
  `liveDashWallpaper` is on (`Animated wallpaper on the dash`). Software canvases, tests, toggle
  off or compile failure stream the exact baked stage. Blue Hour's legacy City/Minimal modes are
  unchanged.
- **Phone previews/hero**: `LiveStudioBackdrop` runs the pass at half resolution (~12 fps, 83 ms
  step) in the active hero, Ride preview and Dash preview; reduced motion and software canvases
  draw the still. Ride previews are overlay-only (`transparentBackground`) and layer the live
  backdrop underneath.

## Files

- `build_fields.py` — generates the nine `<id>.html` colour-field shaders (shared GLSL prelude +
  one scene function per colour). Edit this and run it rather than editing generated HTML by hand.
- `<id>.html` — self-contained WebGL1 fragment shader scenes (source of truth for rendering).
- `render.ps1` — renders one scene through headless Chrome to `raw/<id>.png` at 1052x600:
  `powershell -NoProfile -ExecutionPolicy Bypass -File design/theme-studios/render.ps1 -Id cobaltcrest`
- `bake_assets.py` — turns `raw/<id>.png` into the Android resources for the nine fields:
  - `app/src/main/resources/com/tailgunner450/app/<id>_stage.webp` (1052x600 RGB)
  - `app/src/main/resources/com/tailgunner450/app/<id>_card.webp` (448x448 RGB focal crop)
  Run with `python design/theme-studios/bake_assets.py` (or `--only <id>`).
- `build_bluehour_stage.py` — bakes Blue Hour from `raw/bluehour.png` into
  `bluehour_stage.webp` (1052x600), `bluehour_card.webp` (448x448) and `bluehour_mark.webp`
  (192x192 circular alpha).
- App icons are not built here: the launcher and splash icons are the original **Winged T Seal** in
  [`design/icon/`](../icon/) (`tailgunner-icon.svg`, `build_icons.py`). The old Blue Hour icon
  generator was removed in 1.1.0.
- `raw/<id>.png` — full-resolution review renders (1052x600; not packaged in the APK).
- `_template.html` — blank WebGL harness for trying a new scene.

## Note on the retired photographic set

The earlier official Royal Enfield product-shot-derived bike studios and Blue Hour's photo pair are
intentionally not in this repository; they live only in a private archive outside the repo. All
shipped theme art, icons and docs captures are original procedural work under the MIT licence.
