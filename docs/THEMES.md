# Themes

A theme is a full studio palette for the app's **own drawing**: the dash home screen (clock, date,
rings, sky, motif, media card, equaliser, battery, toasts, status pills) and the whole phone app
(backdrop, glass cards, hairlines, buttons, pills, toggles, check marks, typography and theme
cards). It is purely local: nothing about the selected theme is ever sent to, or stored on, the
dash. The dash's own theme setting is only read (`03 05`), never written. **Themes and all artwork in
this repository are placeholder art and may be changed or replaced at any time.**

There are **16 palettes**, shown on two shelves in the Dash tab: **Guerrilla 450 colours (11)** and
**Heritage editions (5)**. Each palette is named for its **colour and vibe**, and carries its own
studio signature so switching themes changes the instrument's whole character, not just two accent
colours:

- **Motif** — one signature artwork (`ThemeMotif`), all 16 different, drawn in the clear sky
  corners of the dash home screen and on the phone's backdrop and theme cards.
- **Lights** — key-light and second-pool centre/radius (`keyX/keyY/keyR`, `poolX/poolY/poolR` in
  526×300 dash pixels), so every palette lights its own corner of the sky.
- **Horizon** — six treatments (`SWEEP`, `BEAM`, `DASH`, `WAVE`, `ARCH`, `DOUBLE`), its own
  height (`horizonY`, kept clear of the media card and status row) and a duotone colour pair.
- **Texture** — eight subtle sky patterns (`NONE` clean, `GRID`, `DOTS`, `SCANLINE`, `DIAGONAL`,
  `CONTOUR`, `WEAVE`, `STARS`) laid under the lights and motif.
- **Rings** — five instrument ring styles (`TACHO`, `ORBIT`, `DIAL`, `MINIMAL`, `NONE`).
- **Face** — five display typefaces (`GROTESK`, `CONDENSED`, `SERIF`, `MONO`, `BLACK`) applied to
  the dash clock and the phone's headline typography.

The dash canvas draws each one at the exact 526×300 stream geometry; the phone theme cards preview
the same sky, lights, texture, horizon and motif mark, the Dash tab opens with a hero panel for the
active palette, and selecting a card re-themes the whole app.

**Album art on the dash** is a separate home takeover, not a palette. With the toggle under **Media ?
On the dash ? Album art on the dash** on (the default) and a media session playing a titled track, the
dash home becomes the full-bleed sleeve described in [USAGE.md](USAGE.md#album-art-on-the-dash):
cover art, cover wash, fitted *Title ? Artist* capsule, accent progress line and a pause badge. It
sits above the theme's Full/City/Minimal home and below navigation, calls, safety states and toasts;
turning it off or stopping playback brings the chosen theme home straight back. `NowPlayingTest` and
`AlbumArtTest` cover the layout and fallbacks.

### Bespoke studio themes, Liquid Chrome and the Full → City → Minimal layers

Ten of the eleven Guerrilla 450 colours each have their own bespoke editorial studio still-life.
Nine use the shared studio list (`cobaltcrest`, `waspseason`, `playanoir`, `gildedember`,
`bronzepatina`, `ashfall`, `acidcanopy`, `scarletapex`, `apexnoir`), and the Blue Hour flagship
(`bluehour`) has its own three-asset pipeline. Every scene is an original procedural WebGL fragment
shader in `design/theme-studios/<id>.html`, rendered offline and baked by `bake_assets.py` into two
Android resources: `{id}_stage.webp` (1052x600, used for the Full-mode hero and 526x300 dash frame)
and `{id}_card.webp` (448x448 focal crop for the theme-card grid). No photographic imagery,
third-party artwork, shared template or recolour is used.

**Blue Hour — original Twilight Wing.** The former photographic Blue Hour pair
(`bluehour_studio.webp`, `bluehour_atelier_backdrop.webp`) is gone; no Royal Enfield photo assets
ship. `design/theme-studios/bluehour.html` is a flagship SDF-ray-marched WebGL studio scene: a
cantilevered Twilight Blue lacquer wing with icy strip reflections, champagne-gold coachlines and
two gold tail strakes rising on a forged-carbon swan-neck keel from a machined gunmetal plinth, a
warm golden projector optic in a bronze barrel with a gold bezel and orbit crescent, a wet mirror
floor with an amber pool, and a deep blue-hour cyclorama with leaning light shafts, dusk band,
mist and bokeh. `build_bluehour_stage.py` bakes `bluehour_stage.webp` (1052x600, 22,840 B),
`bluehour_card.webp` (448x448, 16,006 B) and `bluehour_mark.webp` (192x192 circular, 8,682 B);
The launcher and splash icons are a separate original **Winged T seal** (`design/icon/`), not a
crop of Blue Hour.

**Liquid Chrome (`quicksilver`) is fully procedural.** Its three bitmap assets
(`quicksilver_studio.webp`, `quicksilver_stage.webp`, `quicksilver_card.webp`) are removed. The
studio is one live AGSL `RuntimeShader` in `LiquidChromeArt.kt` that raymarches a liquid-chrome ring
and two mercury droplets on a mirror-black steel floor in front of a brushed graphite wall, a
machined porthole with ten bolts and specular arcs, and an overhead linear LED. Hardware-accelerated
screens run the hero live at half resolution and ~12 fps for the slow ripples, LED shimmer and
drifting dust motes (reduced motion holds the static frame). Exact PNG renders of that same shader
are shipped at native sizes — `liquidchrome_dash.png` (526x300), `liquidchrome_hero.png`
(1052x600), `liquidchrome_card.png` (448x448) and `liquidchrome_mark.png` (192x192 circular crop) —
and are used for the 526x300 dash frame, cards, software previews and tests, so there is no hand
drawn vector stand-in. In Full mode on a ride, `Animated wallpaper on the dash` (default on) paints
the live shader straight into the 6 fps hardware encoder surface; switched off, or whenever the
surface is software or the shader is unavailable, the exact baked PNG frame is streamed instead.
The phone's Ride and Dash previews also layer the live shader under an overlay-only clock/status
frame, so the preview moves too while standing by and during a ride. The hero chips read
`Live Chrome`, `Raymarched Studio`, `Liquid Surface`, `Mirror Floor`, `Type Condensed`; the card
tag reads `LIVE`.

| Theme | Studio scene in Full |
|---|---|
| **Blue Hour** | **Twilight Wing:** a cantilevered twilight-blue lacquer wing with icy strip reflections, gold coachlines and tail strakes on a forged-carbon swan-neck keel and machined gunmetal plinth, a warm golden projector optic in a bronze barrel, and a wet mirror floor with an amber pool under a deep blue-hour cyclorama with leaning shafts, mist and bokeh. |
| **Liquid Chrome** | **Live procedural studio:** a raymarched liquid-chrome ring and two mercury droplets on a mirror-black steel floor, a machined porthole with bolts and specular arcs, brushed graphite wall seams and an overhead linear LED with cool blue rim light: no bitmaps, real-time reflections. |
| **Porcelain Ice** | A 270° spiral cobalt-glass wave curls over a suspended cluster of faceted porcelain-white and cobalt-dipped shards, an ice bead and porcelain droplet above a frosted dark-glass disc, with frost filaments, ice dust and a wet mirror floor. |
| **Hornet Voltage** | A twisted wasp-yellow enamel and carbon-black hornet coil over a black mirror floor, cut by a violet arc and hazard-yellow light slashes. |
| **Ember Noir** | Thick swept blades of polished black obsidian with Voronoi ember fissures and gold-hot cores, growing from a two-tier basalt drum on wet slate with curling smoke and a warm ember flare. |
| **Molten Gilt** | A frozen pour of molten gold curling around a glossy crimson lacquer sphere, suspended droplets and warm atelier spotlight on oxblood. |
| **Relic Bronze** | An aged bronze armillary ring instrument with verdigris patina on dark travertine, lit like a museum-vault relic with a cool teal rim. |
| **Moss & Ash** | A balanced charcoal basalt cairn with living sage moss in the crevices, drifting pale ash veils and soft diffused top light. |
| **Acid Bloom** | Blown emerald glass fronds with a razor lime slash and cobalt dichroic shards in a black greenhouse with botanical shadows. |
| **Redline Heat** | A racing-red carbon-fibre aero vane with woven graphite and a heat-blued titanium lip on a graphite plinth, red rim light and heat haze. |
| **Graphite Pulse** | A machined graphite monolith with concentric grooves and a razor-thin glowing red ECG pulse across its face, cold white edge light on a black mirror floor. |

**Live studio FX.** Every studio theme and Blue Hour runs its own hardware-only AGSL
`RuntimeShader` pass (`StudioFx.kt` + `StudioFxDrafts.kt`, source drafts in
`design/theme-studios/fx-drafts/`) over the baked stage. The pass samples the crisp base
(`uniform shader base`) and adds theme-specific choreography — specular light sweeps,
flow-mapped molten sheen and refraction wobble, fbm domain-warped plasma ribbons with segmented
lightning, breathing ember fissures, rising embers, spatial-hash GPU dust/spore particles, drifting
multi-layer mist, heat-shimmer resampling, a travelling ECG pulse, rotary armillary glints, and for
Blue Hour: flowing lacquer pigments with a travelling clearcoat band and fine metallic-flake
sparkles, a breathing golden optic with an anamorphic streak, champagne bezel/strake glints,
wet-floor ripples/pools with a pedestal ring pulse, drifting mist, volumetric rays, and cool/warm
dust motes. All periodic terms use periods dividing 3600 s (seamless loop), overlays
stay off the left copy zone, Compose draws the pass at half resolution (~12 fps) for the hero and
Ride/Dash previews, and the ride encoder canvas runs it directly at the existing 6 fps in Full mode
when `Animated wallpaper on the dash` is on. LED/GPU-friendly one-pass shaders only: the heavy studio
lighting stays baked. Software canvases, reduced motion, the toggle off, or a failed compile fall
back to the exact baked stage. Each hero adds its own `StudioFx.motionLabel` live-FX chip, and the
phone previews layer the live backdrop under an overlay-only clock/status frame.

The same art is used in the 526x300 dash frame (and phone Dash Preview) and the Dash tab's
active-theme hero. For the nine studio themes the full-size stage stays in `ThemeStudioArt`, a
single-entry cache that decodes only the active theme (`{id}_stage.webp` 1052x600; the nine stages
total 174,136 bytes on disk); Blue Hour's own `BlueHourStudioArt` holds its stage (22,840 B), card
(16,006 B) and mark (8,682 B) — 47,528 B total; one active 1052x600 stage is about 2.4 MB decoded in memory instead
of the old 4.3 MB stage-plus-sprite pair, with no per-frame allocation or decode work. Compose loads
the stage on `Dispatchers.IO` and draws it only once ready, so tapping a theme never blocks the UI
thread on decoding. The 526x300 dash frame adds soft top and bottom legibility scrims over the stage
so white clock/date/hint and status text stay readable on bright props. Each theme also has four
scene-specific hero chips and a focal point that drives the circular hero roundel crop.

**Every Guerrilla card shows its studio, selected or not.** Each of the nine studio themes ships a
compact 448x448 opaque card preview (`{id}_card.webp`, 122,786 bytes across the nine; Blue Hour's
`bluehour_card.webp` adds 16,006 B) baked offline from the same stage as a focal square crop.
`ThemeStudioCardArt` decodes each preview lazily once off the UI thread when its card first appears
and keeps all nine while the app is visible (802,816 bytes each, 7.2 MB for the nine), so the Dash
tab never decodes full stages for the grid; only the border and check badge change when a card is
selected. When the app goes to the background (`ON_STOP`, e.g. during a ride in Maps) the nine
previews are released (`ThemeStudioCardArt.release()`) and reload lazily on return. Liquid Chrome's
card draws the exact baked studio PNG, tagged `LIVE`; Blue Hour and the nine studio cards read
`STUDIO`, each showing its own four scene chips plus a live-FX chip; the five Heritage cards keep
their vector scene and traced motif.

**Home presentation layers** (`DashMode`, stored as before under `dashMode`):

| Mode | Nine studio themes + Liquid Chrome | Blue Hour and the five Heritage editions |
|---|---|---|
| **Full** *(default)* | Bespoke editorial studio still-life with live AGSL FX (or Liquid Chrome's live procedural studio) + full info layer; a custom wallpaper still overrides the background with the same scrims. | Blue Hour's original Twilight Wing with live AGSL FX, or Heritage signature sky + horizon/rings; full info layer; wallpaper override. |
| **City** | The previous Full layered sky (gradient, key/second light pools, texture, motif, horizon, rings) + full info layer; ignores wallpaper. | Plain vertical sky gradient + full info layer; ignores wallpaper. |
| **Minimal** | The previous City plain vertical sky gradient + the full info layer (clock, date, media card or idle hint, status row). | Flat `bgBottom` + clock only; no date, media, hint or status. |

Navigation, maps, safety states, the call pill and toasts are pixel-identical across all modes.
Blue Hour's legacy City/Minimal rendering and all five Heritage themes keep their previous behaviour
exactly. `DashModeRenderTest` pins the re-layering for every studio theme, Liquid Chrome's mode sheet,
the legacy semantics for Blue Hour and Heritage, and calls/toasts precedence.
`ThemeStudioArtTest` covers the nine stage assets (WebP checks, dimensions, opacity, size budget,
unique chips/focus), lazy single-entry cache, warm/cold frame determinism and the software fallback
where `liveWallpaper = true` renders the exact baked still for all nine themes and Blue Hour;
`StudioFxTest` pins the ten AGSL programs' sampler interface, uniqueness and motion labels
(Robolectric cannot compile child-sampler AGSL, so program compilation is verified on-device via
`StudioFx` logcat and visual motion diffs); `ThemeStudioCardArtTest` covers the nine card previews
(size budget, opaque 448x448 decode, lazy cached decode, rejected ids); `BlueHourStudioArtTest`
pins the original `bluehour_stage.webp` (1052x600), `bluehour_card.webp` (448x448) and
`bluehour_mark.webp` (192x192) assets, confirms the old photographic Blue Hour resources are gone,
and checks deterministic Full rendering + software fallback; `LiquidChromeArtTest` compiles the AGSL
program, checks live shaders refuse software canvases, validates the exact baked PNGs (sizes,
opacity, colour range, circular mark), checks the live dash option falls back to the PNG on
software, and renders the procedural hero and cards; and `ThemeCardStudioRenderTest` renders a
studio card selected and unselected and asserts the interior is pixel-identical (the regression
guard for the card art bug). `ThemeRenderTest`, `DashModeRenderTest` and `PhoneUiRenderTest` write
the 526x300 Full/City/Minimal frames and phone sheets under `app/build/theme-sheet/` for review.

### Guerrilla 450 colours (11)

Every factory finish of the Guerrilla 450, translated into instrument light. The paint name is in
each blurb so the theme is easy to match to the bike in the garage.

| Theme | Guerrilla 450 finish | Studio signature | How the palette and layers read on the glass |
|---|---|---|---|
| **Blue Hour** *(default)* | **Twilight Blue** (2026 Dash) | Twilight Wing · Cobalt Lacquer · Gold Optic · Grotesk | The flagship, sampled from the paint and rebuilt as an original studio piece: a cantilevered twilight-blue lacquer wing with icy strip reflections, gold coachlines and tail strakes on a forged-carbon swan-neck keel and machined gunmetal plinth, a warm golden projector optic in a bronze barrel, and a wet mirror floor under a deep blue-hour cyclorama with leaning light shafts, mist and bokeh. Full mode runs its live AGSL FX pass; City and Minimal keep the legacy navy-cobalt layers, gold-to-ice horizon sweep, star field and grotesk clock. |
| **Porcelain Ice** | **Brava Blue** (Flash) | Prism shards · Arch · Slant · Dial · Condensed | Porcelain-white tank and tail, cobalt graphics and blue rims. Bright marine sky, a top-right porcelain key light, slanted shards, arched porcelain-to-cobalt horizon and dial ticks. |
| **Hornet Voltage** | **Yellow Ribbon** (Flash) | Hornet stripes · Beam · Scan · Tacho · Black | Wasp-yellow tank, blacked-out body, violet tail and rims. Warm left key light, violet right pool, hornet stripes, beam horizon, scanlines and a heavy black clock. |
| **Ember Noir** | **Playa Black** (Dash) | Flare burst · Beam · Scan · Minimal · Serif | All-black paint with the red and golden tank flash. Smouldering midnight: red-gold flare burst, signal-red-to-gold beam horizon, scanlines, minimal arcs and a serif clock. |
| **Molten Gilt** | **Gold Dip** (Dash) | Gilt swashes · Double · Contour · Dial · Serif | Liquid-gold tank and tail against the crimson nose and front mudguard. Molten top-left key, crimson low-right pool, nested gilt swashes, double horizon, contour lines and a serif clock. |
| **Liquid Chrome** | **Smoke Silver** (Analogue) | Live chrome · Raymarched · Mirror floor · Condensed | Silver-grey tank and panels over blacked-out steel. The Full scene is a live procedural studio: a raymarched liquid-chrome ring and droplets on black steel under a machined porthole and linear LED, with graphite palette, grid, orbit arcs and a condensed clock around it. |
| **Relic Bronze** | **Peix Bronze** | Patina rings · Wave · Contour · Orbit · Serif | Stealthy bronze bodywork with a cool verdigris second light. Patina rings, warm-to-verdigris wave horizon, contour lines, orbit arcs and a serif clock. |
| **Moss & Ash** | **Shadow Ash Green** | Ash drifts · Wave · Dots · Minimal · Serif | Charcoal-green tank. Soft top-centre sage key, dry-grass pool, ash drifts, low dots, sage-to-ash wave horizon and a quiet serif clock. |
| **Acid Bloom** | **Apex Green** (2026 Apex) | Lime slash · Beam · Scan · Orbit · Black | Deep green-teal body, fluoro-lime tank slash and blue tail. Acid-lime slash, lime-to-blue beam horizon, scanlines, blue tail pool, orbit arcs and a black clock. |
| **Redline Heat** | **Apex Red** (2026 Apex) | Racing chevrons · Sweep · Slant · Tacho · Black | Race-red tank, dark graphite graphics, red rim tape. Red key top-right, graphite pool low-left, racing chevrons, slanted texture, tacho sweep and a heavy black clock. |
| **Graphite Pulse** | **Apex Black** (2026 Apex) | Redline pulse · Dash · Grid · Dial · Mono | Graphite tank and side panels with red Royal Enfield graphics and red rim tape. ECG redline pulse, dashed horizon, grid, dial ticks and a mono clock. |

### Heritage editions (5)

| Theme | Limited edition | Studio signature | How the palette and layers read on the glass |
|---|---|---|---|
| **Gilded Madras** | 2021 **120th Anniversary Twins** (Interceptor & Continental GT 650) | Madras lattice · Double · Weave · Dial · Serif | Black Chrome tank, hand-painted gold Madras pinstripes, Kumbakonam brass badge and brown quilted seat. Brass-to-saddle double horizon, Madras pinstripe lattice, weave texture, warm low-left pool and a serif clock. |
| **Kaleido Rush** | 2026 **Classic 650 125th Anniversary "Hypershift"** | Colour-shift fan · Wave · Clean · Orbit · Black | Red-gold-green colour-shift paint over a brass base, gold 125 crest, brown leather seat. A red-to-gold-and-green colour-shift fan, clean sky, wave horizon, green pool, orbit arcs and a black clock. |
| **Olive Squadron** | 1940–45 **WD/RE "Flying Flea" 125** | Stencil star · Dash · Dots · Tacho · Mono | Olive drab (SCC 15) and service brown (SCC 2) with khaki stencil markings. Stencilled star and roundel, dotted drab sky, dashed horizon, service-brown pool and a mono field clock. |
| **Cherry Chrome** | 1965–67 **Continental GT 250** | Ton-Up gauges · Double · Grid · Tacho · Serif | Cherry-red glassfibre tank, polychrome-silver frame, chrome and clip-ons. Ton-up cockpit: twin chrome-bezelled gauges (big speedo top-left, tach top-right) with sweep ticks, cherry redline arcs and cherry needles, over a cherry-to-chrome double horizon, steel-blue engineering grid, tacho ticks and a serif clock. |
| **Tricolour Blitz** | 2025 **Shotgun 650 × ICON Motorsports Edition** | Tricolour ribbons · Beam · Stars · Tacho · Condensed | Red, white and blue tri-tone livery, gold contrast-cut rims, blue shock springs, red seat. Tricolour ribbons and stars, starlit navy sky, blue-to-red beam horizon, red pool and a condensed clock. |

**Blue Hour** (`bluehour`) is the Twilight Blue flagship and the app's default palette: it leads
the Guerrilla shelf, is used on first install, and is the fallback whenever a stored id no longer
exists. Its palette is rebuilt sample-by-sample from the paint — three-stop twilight sky, cobalt key
light, violet-indigo second pool, gold-to-ice-azure horizon, ice-azure accent, gold ETA and pale-gold
date. Full mode now shows the original **Twilight Wing**: a cantilevered twilight-blue lacquer
wing with icy strip reflections, gold coachlines and tail strakes on a forged-carbon swan-neck
keel and gunmetal plinth, a warm golden projector optic in a bronze barrel, and a wet mirror floor
with an amber pool under a blue-hour cyclorama with mist and volumetric shafts; its live AGSL pass
adds flowing lacquer pigments, a travelling clearcoat band and fine flake sparkles, a breathing
optic with anamorphic streak, gold glints, floor ripples, a pedestal ring pulse, rays and drifting
dust. The City and Minimal modes keep the legacy twilight sky, afterglow, orbit
rings and grotesk clock. The horizon glow and line show only while the home screen is showing
without a wallpaper.

The six earlier generic palettes (Carbon Amber, Midnight Lime, Ridge Copper, Monsoon Teal, Dusk
Violet and Heritage Brass) were retired when the catalogue was trimmed to the bike's own colours and
the heritage editions; a device that still had one of those ids stored simply lands on Blue Hour.
No other stored setting is affected, and nothing about the selected theme is ever sent to the dash.
All 16 ids are unchanged from the trimmed catalogue, so existing stored choices keep resolving to
the same colours under their new colour-and-vibe names.

All 16 palettes use the studio layers, driven by optional `DashTheme` fields: a **three-stop
vertical sky** (`bgMid`) that stays visible, a **translucent key light** (`glow` painted as a fading
pool instead of the legacy opaque one), a **second light pool** (`glow2`), a **duotone horizon**
(`horizon` sweeping into `horizon2`) with its crown tick, matching tinted glass, panels, call pill,
toast, hairline, wallpaper scrim, date ink and ETA ink, plus the character layers described above
(`motif`, `horizonStyle`, `horizonY`, `pattern`, `rings`, `face`, `keyX/keyY/keyR`,
`poolX/poolY/poolR`). The phone theme card, the active-theme hero panel and the idle preview mirror
the same sky, lights, texture, horizon and motif. Palettes that leave `bgMid`/`glow2` unset still
get the original two-stop, single opaque-pool renderer path, but no catalogue palette does.
`ThemesTest` checks unique ids and colour-and-vibe names on the two shelves, Blue Hour's flagship
values (palette and studio signature), Cherry Chrome's ton-up cockpit signature, that the six
retired palettes stay gone, that every palette
carries all the studio layers (one distinct motif each, every horizon/pattern/face style used,
geometry inside the 526×300 frame and the horizon in its safe band), and contrast on **every**
surface: `ink` ≥ 7:1 on each sky stop, the key light, the second light pool's peak and media glass,
`muted` ≥ 4.5:1 on each sky stop, both light pools, glass, panels, call pill and toast, the status
label on the second pool, `accent`/`etaInk`/`subInk` ≥ 4.5:1 where they carry text, and accent
glyphs, `accent2` and horizon motifs ≥ 3:1 on the turn-card panel and sky. Themes remain
phone-local; switching one never sends anything to the dash.
