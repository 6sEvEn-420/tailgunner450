# Guerrilla studio themes — original procedural studio scenes + live AGSL FX

Ten of the eleven Guerrilla 450 colour themes have their own bespoke editorial studio still-life here:
the nine studio colours (`cobaltcrest`, `waspseason`, `playanoir`, `gildedember`, `bronzepatina`,
`ashfall`, `acidcanopy`, `scarletapex`, `apexnoir`) and the Blue Hour flagship (`bluehour`). Each is
authored as a self-contained WebGL fragment shader in this folder and rendered offline with
`render.ps1`. No photographic imagery, third-party artwork, text or logos are used — the shaders,
their baked outputs, icons and live AGSL FX passes are original MIT-licensed project assets.

Heritage and Liquid Chrome (`quicksilver`) are separate: Heritage keeps its drawn skies; Liquid
Chrome keeps its live AGSL raymarched studio in `LiquidChromeArt.kt` / `design/liquid-chrome/`.

## Art direction

| Theme | Palette | Studio scene |
| --- | --- | --- |
| `bluehour` — Blue Hour (flagship) | Twilight Blue, cobalt, champagne gold | **Twilight Wing:** a cantilevered twilight-blue lacquer wing with icy strip reflections, champagne coachlines and two gold tail strakes on a forged-carbon swan-neck keel and machined gunmetal plinth, a warm golden projector optic in a bronze barrel with a gold bezel and orbit crescent, a wet mirror floor with an amber pool and a deep blue-hour cyclorama with leaning light shafts, mist and bokeh. |
| `cobaltcrest` — Porcelain Ice | porcelain white, cobalt, glacier blue | A 270° spiral cobalt-glass wave curling over a suspended cluster of faceted porcelain-white and cobalt-dipped shards, ice bead and porcelain droplet above a frosted dark-glass disc, frost filaments and wet mirror floor. |
| `waspseason` — Hornet Voltage | wasp yellow, violet, carbon black | Twisted glossy wasp-yellow enamel and carbon-black hornet coil over black mirror, violet arc light and hazard slashes. |
| `playanoir` — Ember Noir | obsidian black, ember red, gold | Thick swept polished black-obsidian blades with Voronoi ember fissures and gold-hot cores growing from a two-tier basalt drum on wet slate, curling smoke and a warm ember practical. |
| `gildedember` — Molten Gilt | molten gold, oxblood crimson | Frozen liquid-gold crescent curling around a lacquered crimson sphere, suspended droplets and atelier spotlight. |
| `bronzepatina` — Relic Bronze | aged bronze, verdigris | Ancient bronze armillary ring instrument with verdigris patina on dark travertine in a museum vault. |
| `ashfall` — Moss & Ash | charcoal basalt, sage moss, ash | Balanced charcoal basalt cairn with living moss in the crevices, drifting pale ash veils. |
| `acidcanopy` — Acid Bloom | deep emerald, acid lime, cobalt | Blown emerald glass fronds with a fluorescent lime slash and cobalt dichroic shards in a black greenhouse. |
| `scarletapex` — Redline Heat | race red, graphite carbon | Carbon-red aero vane / turbine blade with woven graphite and heat-blued titanium edge on graphite. |
| `apexnoir` — Graphite Pulse | graphite, signal red | Machined graphite monolith with concentric grooves and a razor-thin glowing red ECG pulse. |

Every scene is composed for the app: the sculpture sits in the right ~60% of the 1052x600 stage
while the left ~38% stays dark and atmospheric for the hero title/blurb/chips and the glass media
card. Each scene has its own geometry, materials, lighting, backdrop and silhouette.

## Live AGSL FX (Android 13+ RuntimeShader)

- **Compose FX (`StudioFx.kt`)**: one single-pass AGSL program per animated theme (nine studios +
  `bluehour`) samples the baked stage with `uniform shader base;` and adds choreographed motion.
  `StudioFxDrafts.kt` embeds the five full AGSL drafts from `fx-drafts/` (`waspseason`,
  `playanoir`, `gildedember`, `bronzepatina`, `ashfall`); `cobaltcrest`, `acidcanopy`,
  `scarletapex`, `apexnoir` and `bluehour` live in `StudioFx.kt`. All use the same interface:
  `base` (stage shader), `iResolution`, `uStageRes`, `iTime` (seconds mod 3600).
- **Techniques**: lens breathing (zoom 1.000→1.008), UV-scrolled fbm caustics/plasma ribbons,
  flow-mapped molten sheen and refraction-wobble resampling, travelling specular sweeps, segmented
  procedural lightning with flicker + halo, breathing emissive fissures, heat-haze shimmer,
  spatial-hash GPU dust/ember/spore/ash flakes, multi-layer drifting mist, ECG pulse packet
  travelling across the monolith, rotary armillary glints, and for Blue Hour: flowing lacquer
  pigments with a travelling clearcoat band, fine metallic-flake sparkles and micro-refraction, a
  breathing golden optic with hot-core rolloff and anamorphic streak, gold-masked bezel/strake
  glints, floor ripple + warm/cool pools with a pedestal ring pulse, drifting mist and volumetric
  rays, and blue/gold dust motes. Every periodic term divides 3600 s; overlays fade out over the
  left copy zone; particles are `px`-scaled so they stay crisp at 526x300.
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

- `<id>.html` — self-contained WebGL1 fragment shader scene (source of truth, original MIT code).
- `render.ps1` — renders one scene through headless Chrome to `raw/<id>.png` at 1052x600:
  `powershell -NoProfile -ExecutionPolicy Bypass -File design/theme-studios/render.ps1 -Id bluehour`
- `bake_assets.py` — turns `raw/<id>.png` into the Android resources for the nine studio themes:
  - `app/src/main/resources/com/tailgunner450/app/<id>_stage.webp` (1052x600 RGB)
  - `app/src/main/resources/com/tailgunner450/app/<id>_card.webp` (448x448 RGB focal crop)
  Run with `python design/theme-studios/bake_assets.py` (or `--only <id>`).
- `build_bluehour_stage.py` — bakes Blue Hour from `raw/bluehour.png` into
  `bluehour_stage.webp` (1052x600), `bluehour_card.webp` (448x448) and `bluehour_mark.webp`
  (192x192 circular alpha).
- App icons are not built here: the launcher and splash icons are the original **Winged T Seal** in
  [`design/icon/`](../icon/) (`tailgunner-icon.svg`, `build_icons.py`). The old Blue Hour icon
  generator was removed in 1.1.0.
- `contact_sheet.py` — builds `contact-sheet.png` from the nine studio raw renders.
- `fx-drafts/*.agsl` + `NOTES.md` — the AGSL FX authoring drafts and coordinate/period notes
  (embedded into `StudioFxDrafts.kt` at build time).
- `raw/<id>.png` — full-resolution review renders (not packaged in the APK; `raw/bluehour.png` is
  1052x600).
- `contact-sheet.png` — nine-studio overview.
- `bluehour-preview.png` — Blue Hour overview composite: the 1052x600 `raw/bluehour.png` stage,
  baked card, circular mark and launcher icon.
- `device-bluehour.png` — on-device capture of the final Twilight Wing hero with live FX.

## Note on the retired photographic set

The earlier official Royal Enfield product-shot-derived bike studios and Blue Hour's photo pair are
intentionally not in this repository; they live only in a private archive outside the repo. All
shipped theme art, icons and docs captures are original procedural work under the MIT licence.
