# TailGunner — live theme FX drafts (AGSL / RuntimeShader)

Three self-contained single-pass AGSL programs that wrap the baked 1052x600 studio stage
(`uniform shader base`) and output the fully composed frame (alpha 1.0).

| File | Theme | Camera breathing | Runtime states |
| --- | --- | --- | --- |
| `waspseason.agsl` | Hornet Voltage | 24 s, zoom 1.000 → 1.008 | loops at 3600 s |
| `gildedember.agsl` | Molten Gilt | 30 s, zoom 1.000 → 1.008 | loops at 3600 s |
| `bronzepatina.agsl` | Relic Bronze | 30 s, zoom 1.000 → 1.007 | loops at 3600 s |

## Shared interface and coordinate assumptions

- Uniforms: `shader base`, `float2 iResolution`, `float2 uStageRes` (1052, 600), `float iTime`.
- Cover-crop mapping: `scale = max(iResolution.x / 1052, iResolution.y / 600)`,
  `zoom = 1 + amp * (0.5 - 0.5*cos(TAU * t / P))`,
  `q = (fragCoord - 0.5 * iResolution) / (scale * zoom) + 0.5 * uStageRes`.
  The same `q` is used to sample `base` and to evaluate all FX, so overlays zoom with the stage.
- `px = 1 / (scale * zoom)` is stage units per output pixel (~2.0 at 526x300, 1.0 at 1052x600).
  Spark/dust core radii and bolt cores are sized in `px`, so particles stay crisp and stable at 526x300.
- Stage coordinates: x right, y down, origin top-left, 1052x600 stage pixels. All anchors below are in that space.
- Left copy zone: every overlay is weighted by `ui = smoothstep(0.36, 0.49, q.x / uStageRes.x)`
  (zero for x < ~379, fully on by x ≈ 515) plus explicit region boxes; the left third is untouched.
- All periodic terms use periods that divide 3600 s, or `sin/cos(TAU * t / P)` / `floor(t / P + offset)`
  with P dividing 3600. Sweeps wrap only while their band is decayed to zero; bolt seeds only change
  where the strike envelope is zero.
- Helpers (`hash11`, `hash21`, `vnoise`, `fbm`, `rot`, `sq`, `motes`/`strike`/`bolt`, etc.) are duplicated
  in each file on purpose; no `#define`, no `texture()`, constant loop bounds only (`fbm` 4 iterations).

## waspseason.agsl — Hornet Voltage

Technique names: fbm domain-warped iso-filament plasma (rotating field, streaming pulse), specular sweep bands
on derived enamel mask, segmented procedural lightning (per-cycle hash seed + envelope flicker), emissive
ellipse neon trim with two-lobe angular chase, spatial-hash cell motes, lens breathing, violet halation corona.

- Masks from base color: `yel` (wasp yellow enamel / hazard slashes), `art` box (x 505–965, y 80–500),
  `vio` (plinth violet), `dark` (backdrop). Plasma is dimmed 42% over yellow surfaces.
- Camera: 24 s period, zoom 1.000→1.008 centred on stage.
- Enamel specular sweeps: 8 s (diag `0.90x + 0.44y`) and 12 s (counter-diag `0.52x - 0.86y`), widths in stage-space.
- Plasma ribbons: swirl 48 s (field rotates), streaming pulse 3 s, iso-levels 0.47 / 0.575 around centre (692, 300),
  elliptical band rr 92–250, cut below y 440–472 and right of x 860–910.
- Bolts (stage-px anchors, bend, strike period / offset):
  A (560,108)→(652,122) -16, 3 s / 0.05 · B (606,236)→(540,302) +14, 4 s / 0.42 ·
  C (804,318)→(857,282) -12, 3 s / 0.55 · D (592,452)→(742,494) +14, 4 s / 0.20 ·
  E (800,352)→(841,360) -8, 5 s / 0.66. Flicker is a function of cycle phase only.
- Plinth neon trim: ellipse centre (660, 480), radii (124, 30); pulse 4 s, angular chase 6 s, bloom 6 s.
- Corona breathing: 12 s. Sparks/dust: drift 24 s / 18 s, twinkle 6 s, grid cells 58 / 88 stage px.

## gildedember.agsl — Molten Gilt

Technique names: flow-mapped molten sheen (polar flow mapping around crescent centre), refraction-wobble
base resample (second `base.eval` offset only on gold), moving clearcoat glint with sphere mask, halation
halo breathing, spatial-hash warm dust motes, lens breathing.

- Two-tap sampling: `pre = base.eval(q)`, `g0 = goldMask(pre)`, then
  `src = base.eval(q + wobble(q, t) * 2.0 * g0)`. Non-gold pixels get offset 0. Wobble time periods: 9 s and 6 s.
- Masks from base color: `goldMask` (g/r 0.46–0.58 band, b/r suppressed, r ramp 0.28–0.50; excludes crimson),
  `redMask` (saturated crimson), `dark`.
- Camera: 30 s period, zoom 1.000→1.008.
- Molten flow: centre (670, 322); 2-lobe flow 24 s (`cos(2a - TAU t/24 + 0.030 r)`), sheen = flow^4, hot = flow^12;
  counter-ripple 5 lobes 18 s (`cos(5a + TAU t/18 - 0.045 r)`). Applied only via `gold` mask.
- Clearcoat glint: sphere centre (665, 313), radius mask 88–100; centre orbits
  `sc + (44 cos(ga) - 14, -44 + 26 sin(ga))`, `ga = TAU t / 12`; elongated gaussian kernel (36, 11) stage px.
- Warm halo breathing: 15 s, centred (668, 305). Dust motes: drift 36 s / 24 s, twinkle 9 s, cells 54 / 84 px.

## bronzepatina.agsl — Relic Bronze

Technique names: angular lobe glints locked to derived metal mask (implies ring rotation), sliding segment
glint on the equator bar, breathing verdigris emissive glow, volumetric warm spotlight beam + plinth pool,
spatial-hash dust motes lit by the beam, teal panel sheen, lens breathing.

- Masks from base color: `patina` (g - r > 0.03 teal), `bronze` (warm r > g > b), `metal = max(...)`, `dark`.
- Camera: 30 s period, zoom 1.000→1.007.
- Ring glints around centre (690, 262): outer r=141 (2 lobes, pattern 24 s → 48 s/rev), r=108
  (3 lobes, pattern 20 s), r=80 (2 lobes, pattern 30 s). Radial gaussian bands 6 / 5 / 4.5 px; multiplied by
  0.25 + 0.75 * metal so glints only sit on actual metal.
- Equator bar glint: segment (552, 205)→(800, 282), perpendicular gaussian exp(-d²·0.045), along-segment
  gaussian σ 0.15, centre `0.5 + 0.42 sin(TAU t/36 + 2)` (36 s ping-pong).
- Verdigris: patina glow 12 s; teal air haze 12 s (radius from centre, dark & ui weighted); right teal panel
  (x 915→960 ramp) sheen 18 s with slow vertical wave.
- Spotlight: 24 s sweep, `bx = 640 + 190 sin(TAU t/24)`, tilted beam `sx = x + 0.36(y - 290)` σ 100 px,
  vertical σ 240 px; plinth pool at (bx, 462) radii σ 130 / 95. Weighted `(0.22 + 0.78 ui)` and
  `(0.35 + 0.65 dark)` so it barely touches the left copy zone.
- Dust motes: drift 36 s / 24 s, twinkle 12 s, cells 60 / 92 px, brightness boosted inside beam + pool.

## Verification and uncertainties

- No AGSL device/runtime was available here. Logic and look were checked with a CPU NumPy mirror of the
  exact formulas at 526x300 and 1052x600 over several timestamps (left-third delta ≤ 0.003, peak additive
  deltas ≈ 0.45–0.8, no blown-out regions). The AGSL text was then audited manually for SkSL syntax
  (explicit float literals, no `pow` on negative bases — squares use `sq()`, constant loop bounds).
- Not runtime-tested on Android: the usual first-run risks are minor SkSL compiler strictness issues
  (e.g. multi-variable declarations like `float h1 = ...; h1 = ...;` are valid, but if a device compiler
  objects, split them) and mask-threshold fit if the baked WebP differs slightly from `raw/*.png`.
- Anchor coordinates were measured from `design/theme-studios/raw/{waspseason,gildedember,bronzepatina}.png`;
  if the baked assets are re-framed, re-measure the anchors listed above.
- The exact peak brightness and mote counts were tuned by eye on the CPU mirror and may want ±15% trim on device.

---

# Addendum (2026-12-30) — playanoir.agsl & ashfall.agsl

| File | Theme | Camera breathing | Runtime states |
| --- | --- | --- | --- |
| `playanoir.agsl` | Ember Noir | 24 s, zoom 1.000 → 1.008 | loops at 3600 s |
| `ashfall.agsl` | Moss & Ash | 30 s, zoom 1.000 → 1.0065 | loops at 3600 s |

Same interface and discipline as above: cover-crop `q` in stage pixels, `px = 1/(scale*zoom)`,
`ui = smoothstep(0.36, 0.49, q.x / uStageRes.x)` (left copy zone untouched), all periods divide 3600,
explicit float literals, constant loop bounds (`fbm` 4 iters, particle helpers 2 iters), no `#define`/`texture()`.
Coordinates were measured against the current `raw/playanoir.png` (post-redesign) and `raw/ashfall.png`.

## playanoir.agsl — Ember Noir

Techniques: two-tap heat-haze resample over the cluster, base-derived ember mask with a 4-tap emissive bloom,
hash-per-column rising ember sparks, cylindrical-swirl fbm smoke veils around the practical, anamorphic flare
breathing, luminance-masked cold specular sweep on the obsidian.

- Base taps: 6 per pixel (pre shimmer sample + 1 shimmered sample + 4 bloom ring taps at ±(11, 7) stage px).
- Heat shimmer: region x 575–885, y 85–495; ripple periods 3 s and 2 s; offset `(hx, hy) * 2.0 * heat`,
  `hx` ∈ [-1.5, 1.5], `hy` amplitude 0.6; the same ripple is visible above the cluster tips.
- Ember mask: r−b 0.20–0.40, r 0.34–0.58, g fade 0.55–0.78 (excludes the white-hot flare). Fissure terms fade
  out for x 830→880 so the right-hand smoke is not treated as ember. Pulse = 0.58 + 0.22·sin(TAU t/6 − 0.030y + 0.008x)
  + 0.20·sin(TAU t/12 + 1.3); additive bloom 0.52, direct ember 0.24.
- Rising sparks: 2 per column cell; column widths 44 / 33 px; rise 9 s / 8 s from y 500→70 / 480→95;
  sway 6 s (8 px), twinkle 4 s, second layer weight 0.7; region x 545–895, y 45–545; overall 0.62 · ui.
- Cold specular sweep: 15 s, `s = (0.86x + 0.50y)/560`, offset 0.25; mask lum 0.10–0.22 (in) and 0.55–0.80 (out),
  darkened ×(1 − 0.85·ember), box x 555–870, y 100–535; colour (0.62, 0.74, 0.95), `0.10·w + 0.22·w⁵`.
- Smoke veils: swirl about (985, 305) with +60 s and −90 s rotation plus spiral terms r·0.010 / r·0.008;
  fbm scales 0.0085 / 0.0130; gaussian envelope centred (998, 250), radii (72, 235); weighted
  (0.22 + 0.78·warm base) and 0.090. Rides on the existing warm plume of the baked stage.
- Practical flare: centre (990, 322); 8 s breath + 2.5 s inner flicker (`fr` ≈ 0.32–1.0); anamorphic streak,
  halo and wide glow plus a small warm-white core.
- Note: the pale warm haze column between the right blades and the smoke curls (~x 850–930, y 90–360) is part
  of the baked base image, not an FX artifact.

## ashfall.agsl — Moss & Ash

Techniques: cylindrical-coordinate fbm drift (exact seamless mist), sinusoidal "/" light shafts, luminance
air-vs-stone weighting, moss colour-mask glimmer + dew motes, column-fall ash plus Lissajous floating ash.

- Masks: `air = 1 − smoothstep(0.26, 0.50, lum)`; moss = smoothstep(0.035, 0.070, g−b) ·
  smoothstep(0.02, 0.05, g−r) · smoothstep(0.16, 0.26, g) · cairn box (x 545–840, y 85–495).
- Light shafts: `s = x + 0.80y`; bands `sin(0.015s − TAU t/60 + 0.4)` and `sin(0.025s + TAU t/90 + 2.0)`,
  cubic shaped 0.62 / 0.38; vertical envelope ramp y 20–150 then −55% by y 330–580; amplitude
  0.056 · (0.40 + 0.60·air) · ui.
- Mist layers (fbm on revolving cylinder, radius 0.62): m1 120 s, scale (0.010, 0.006), seed 1.0;
  m2 90 s, scale (0.017, 0.011), seed 4.3; m3 180 s, scale (0.007, 0.013), seed 7.9.
  Weights: 0.060 + 0.045·shaft (× y ramp 120–420), 0.040, and low ground fog 0.075
  (y 410–500 in, 545–600 out; x ramp 390–520). Mist layers × `ui` × (0.55 + 0.45·air) except low fog × `ui`.
- Moss glimmer: 15 s sine mixed with static `vnoise(q·0.035 + (3, 9))·6`; additive (0.56, 0.84, 0.46) ·
  (0.045 + 0.115·glim); dew/spore glints = motes(cell 27 px, seed 3.1) restricted to moss pixels, 0.52.
- Ash: falling flakes 2 per column, column widths 52 / 74 px (weight 0.65), fall 24 s / 30 s from y 20→560,
  sway 9 s (12 px), tumble 5 rad per life, twinkle 6 s; floating motes cells 66 / 96 px (Lissajous 60 s / 45 s,
  twinkle 18 s); particle region x 420–500 ramp, y 15–60 to 560–600; brightness factor 0.62 fall / 0.42 float,
  × light (0.55 + 0.45·shaft) × (0.55 + 0.45·air) × ui.

## Addendum verification and caveats

- CPU NumPy mirror of the exact formulas checked at 526x300 and 1052x600 over several timestamps:
  left-38% max additive delta 0.000 (playanoir) and ≤ 0.005 (ashfall, tail of the `ui` ramp at x ≈ 400);
  peak additive delta ≈ 0.68 (playanoir ember fissures) and ≈ 0.48 (ashfall moss/dew/flakes); no blown-out areas.
- Not compiled/run on an Android device, same SkSL strictness and WebP-threshold caveat as the first three files.
  If the baked `playanoir`/`ashfall` assets are re-framed, re-measure: flare (990, 322), drum (710, 470),
  cairn slab y ≈ 435–535, and the mask thresholds above.
