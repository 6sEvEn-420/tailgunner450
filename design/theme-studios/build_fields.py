#!/usr/bin/env python3
"""Generate the nine TailGunner colour-field studio scenes.

Each non-Blue-Hour Guerrilla 450 colour gets a self-contained WebGL fragment shader in
design/theme-studios/<id>.html. The scenes are abstract, code-drawn light fields in each
colour's palette -- no photographed or rendered props. Render them with render.ps1, then bake
with bake_assets.py.

Run from anywhere:
    python design/theme-studios/build_fields.py
"""
from __future__ import annotations

from pathlib import Path

HERE = Path(__file__).resolve().parent

PRELUDE = r"""
precision highp float;
uniform vec2 res;
uniform float t;

const float ASP = 1.753;

float hash21(vec2 p) {
  p = fract(p * vec2(123.34, 456.21));
  p += dot(p, p + 45.32);
  return fract(p.x * p.y);
}

float vnoise(vec2 p) {
  vec2 i = floor(p), f = fract(p);
  f = f * f * (3.0 - 2.0 * f);
  return mix(
    mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
    mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x),
    f.y
  );
}

float fbm(vec2 p) {
  float s = 0.0, a = 0.5;
  for (int i = 0; i < 5; i++) {
    s += a * vnoise(p);
    p = mat2(1.6, 1.2, -1.2, 1.6) * p + vec2(3.1, 7.7);
    a *= 0.5;
  }
  return s;
}

float fbm3(vec2 p) {
  float s = 0.0, a = 0.5;
  for (int i = 0; i < 3; i++) {
    s += a * vnoise(p);
    p = mat2(1.6, 1.2, -1.2, 1.6) * p + vec2(3.1, 7.7);
    a *= 0.5;
  }
  return s;
}

float band(float x, float c, float w) {
  float d = (x - c) / w;
  return exp(-d * d);
}

float seg(vec2 p, vec2 a, vec2 b) {
  vec2 pa = p - a, ba = b - a;
  float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
  return length(pa - ba * h);
}

float segA(vec2 uv, vec2 a, vec2 b) {
  return seg(uv * vec2(ASP, 1.0), a * vec2(ASP, 1.0), b * vec2(ASP, 1.0));
}

// Shared finish: gentle vignette, quiet-left shield for the UI copy, and fine grain/dither.
vec3 finish(vec3 c, vec2 uv) {
  vec2 q = (uv - 0.5) * vec2(ASP, 1.0);
  c *= mix(0.66, 1.0, smoothstep(1.02, 0.28, length(q) * 1.10));
  c *= mix(0.74, 1.0, smoothstep(0.0, 0.44, uv.x));
  // Keep the top-centre clock / date / hint zone calm.
  vec2 tp = (uv - vec2(0.50, 0.215)) * vec2(1.05, 2.15);
  c *= 1.0 - 0.62 * exp(-dot(tp, tp) * 5.2);
  c += (hash21(gl_FragCoord.xy * 0.73) - 0.5) * 0.011;
  return clamp(c, 0.0, 1.0);
}
"""

SCENES: dict[str, tuple[str, str]] = {
    # ------------------------------------------------------------------ Porcelain Ice
    "cobaltcrest": (
        "Porcelain Ice — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.4 + vec2(1.7, 3.2));
  float n2 = fbm(q * 4.2 - vec2(2.1, 0.6));

  vec3 deep = vec3(0.006, 0.018, 0.050);
  vec3 navy = vec3(0.018, 0.070, 0.220);
  vec3 cobalt = vec3(0.070, 0.250, 0.700);
  vec3 glacier = vec3(0.420, 0.700, 1.000);
  vec3 porcelain = vec3(0.930, 0.970, 1.000);

  vec3 col = deep;
  vec2 gp = (uv - vec2(0.74, 0.46)) * vec2(ASP, 1.0);
  col += cobalt * 0.42 * exp(-dot(gp, gp) * 5.0);
  col = mix(col, navy, smoothstep(0.30, 0.95, uv.x) * 0.55);

  // Flowing ice-silk ribbons.
  float flow = uv.y * 1.04 - uv.x * 0.52 + 0.16 * sin((uv.x - 0.15) * 5.0) + (n - 0.5) * 0.34;
  float wav = (n2 - 0.5) * 0.07;
  float reg = smoothstep(0.30, 0.66, uv.x) * (0.55 + 0.45 * smoothstep(0.05, 0.45, uv.y));
  reg *= smoothstep(0.56, 0.94, uv.x + 0.42 * uv.y);
  float rA = band(flow + wav, 0.115, 0.075);
  float rAc = band(flow + wav, 0.115, 0.030);
  float rB = band(flow + wav, 0.295, 0.045);
  float rC = band(flow + wav, -0.075, 0.050);
  float rD = band(flow + wav, 0.455, 0.030);

  col += cobalt * (rA * 0.95 + rC * 0.55) * reg;
  col += glacier * (rA * 0.65 + rB * 0.50 + rD * 0.35) * reg;
  col += porcelain * rAc * reg * 0.62;
  col += vec3(0.30, 0.52, 0.90) * 0.10 * exp(-pow((flow - 0.115) / 0.24, 2.0)) * reg;

  // A few ice specks.
  for (int i = 0; i < 7; i++) {
    float fi = float(i);
    vec2 sp = vec2(0.44 + 0.52 * hash21(vec2(fi, 3.1)), 0.10 + 0.80 * hash21(vec2(fi, 7.3)));
    float s = band(length((uv - sp) * vec2(ASP, 1.0)), 0.0, 0.0028);
    col += vec3(0.72, 0.88, 1.0) * s * 0.32 * smoothstep(0.38, 0.58, sp.x);
  }
  return col * (0.94 + 0.06 * smoothstep(0.45, 0.75, n));
}
""",
    ),
    # ------------------------------------------------------------------ Hornet Voltage
    "waspseason": (
        "Hornet Voltage — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.6 + vec2(0.4, 2.2));

  vec3 carbon = vec3(0.028, 0.020, 0.050);
  vec3 plum = vec3(0.090, 0.030, 0.220);
  vec3 violet = vec3(0.420, 0.220, 0.950);
  vec3 yellow = vec3(1.000, 0.800, 0.070);
  vec3 cream = vec3(1.000, 0.960, 0.760);

  vec2 gp = (uv - vec2(0.70, 0.50)) * vec2(ASP, 1.0);
  vec3 col = carbon + plum * 0.55 * smoothstep(0.25, 0.80, uv.x);
  col += violet * 0.38 * exp(-dot(gp, gp) * 3.6);

  // Diagonal hazard bands.
  float d = uv.y + uv.x * 0.58;
  float wav = (n - 0.5) * 0.035;
  float mask = smoothstep(0.26, 0.50, uv.x) * (1.0 - smoothstep(0.93, 1.02, d)) * smoothstep(0.0, 0.10, d);
  mask *= smoothstep(0.58, 0.93, uv.x + 0.36 * uv.y);
  float y1 = band(d + wav, 0.775, 0.052);
  float y1c = band(d + wav, 0.775, 0.016);
  float y2 = band(d + wav, 0.895, 0.017);
  float y3 = band(d + wav, 0.690, 0.024);

  col += violet * (y1 * 0.22 + y3 * 0.32) * mask;
  col += yellow * (y1 * 1.10 + y2 * 0.85 + y3 * 0.62) * mask;
  col += vec3(1.000, 0.880, 0.160) * y1c * mask * 0.56;

  // Chromatic fringes on the bright ribbon.
  float f1 = band(d + wav, 0.755, 0.012) - band(d + wav, 0.747, 0.012);
  col += vec3(1.0, 0.16, 0.10) * max(f1, 0.0) * mask * 0.28;
  col += vec3(0.20, 0.65, 1.0) * band(d + wav, 0.797, 0.010) * mask * 0.22;
  col += yellow * band(d + wav * 2.0, 0.610, 0.006) * mask * 0.30;
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Ember Noir
    "playanoir": (
        "Ember Noir — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.3 + vec2(1.1, 0.8));

  vec3 ink = vec3(0.012, 0.010, 0.010);
  vec3 umber = vec3(0.080, 0.035, 0.022);
  vec3 ember = vec3(0.960, 0.230, 0.070);
  vec3 amber = vec3(1.000, 0.640, 0.260);
  vec3 gold = vec3(1.000, 0.900, 0.700);

  vec2 gp = (uv - vec2(0.72, 0.56)) * vec2(ASP, 1.0);
  vec3 col = ink + umber * (0.55 + 0.45 * smoothstep(0.3, 0.9, uv.x));
  col += ember * 0.26 * exp(-dot(gp, gp) * 4.2);

  // Velvet smoke.
  col += vec3(0.16, 0.060, 0.030) * smoothstep(0.42, 0.86, n) * smoothstep(0.2, 0.75, uv.x) * 0.55;

  // Glowing ember veins from ridged noise.
  float ridge = 1.0 - abs(2.0 * fbm(q * 2.7 + vec2(0.2, 1.1)) - 1.0);
  float veins = pow(clamp(ridge, 0.0, 1.0), 16.0);
  float fineRidge = 1.0 - abs(2.0 * fbm(q * 5.1 + vec2(1.4, 0.3)) - 1.0);
  float fine = pow(clamp(fineRidge, 0.0, 1.0), 22.0);
  float reg = smoothstep(0.42, 0.74, uv.x) * (0.35 + 0.65 * exp(-dot(gp, gp) * 2.0));
  reg *= smoothstep(0.60, 0.94, uv.x + 0.32 * uv.y);

  col += ember * veins * reg * 0.82;
  col += amber * fine * reg * 0.34;
  col += gold * pow(veins, 3.0) * reg * 0.42;

  // Drift sparks.
  for (int i = 0; i < 9; i++) {
    float fi = float(i);
    vec2 sp = vec2(0.46 + 0.50 * hash21(vec2(fi, 1.9)), 0.16 + 0.68 * hash21(vec2(fi, 5.2)));
    float tw = exp(-pow(length((uv - sp) * vec2(ASP, 1.0)) / 0.0032, 2.0));
    col += amber * tw * 0.45 * smoothstep(0.45, 0.65, sp.x);
  }
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Molten Gilt
    "gildedember": (
        "Molten Gilt — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.2 + vec2(2.4, 1.3));
  float flow = uv.y * 1.02 - uv.x * 0.36 + 0.18 * sin((uv.x - 0.2) * 4.2 + 0.7) + (n - 0.5) * 0.28;

  vec3 ox = vec3(0.050, 0.008, 0.012);
  vec3 crimson = vec3(0.320, 0.035, 0.040);
  vec3 amber = vec3(0.760, 0.360, 0.070);
  vec3 gold = vec3(1.000, 0.740, 0.260);
  vec3 cream = vec3(1.000, 0.930, 0.720);

  vec2 gp = (uv - vec2(0.72, 0.52)) * vec2(ASP, 1.0);
  vec3 col = ox + crimson * (0.40 + 0.60 * smoothstep(0.30, 0.86, uv.x));
  col += vec3(0.30, 0.05, 0.03) * 0.50 * exp(-dot(gp, gp) * 3.8);

  float reg = smoothstep(0.30, 0.64, uv.x) * smoothstep(0.60, 0.94, uv.x + 0.32 * uv.y);
  float rMain = band(flow, 0.295, 0.115);
  float rCore = band(flow, 0.295, 0.036);
  float rHi = band(flow, 0.295, 0.011);
  float rTop = band(flow, 0.545, 0.050);
  float rLow = band(flow, 0.060, 0.044);

  col += amber * (rMain * 0.95 + rTop * 0.60 + rLow * 0.45) * reg;
  col += gold * (rMain * 0.50 + rCore * 0.86 + rTop * 0.38) * reg;
  col += cream * rHi * reg * 0.85;
  col += vec3(0.55, 0.18, 0.04) * 0.16 * exp(-pow((flow - 0.30) / 0.26, 2.0)) * reg;

  // Soft gold bokeh droplets.
  for (int i = 0; i < 5; i++) {
    float fi = float(i);
    vec2 sp = vec2(0.56 + 0.36 * hash21(vec2(fi, 2.7)), 0.20 + 0.58 * hash21(vec2(fi, 8.1)));
    vec2 dq = (uv - sp) * vec2(ASP, 1.0);
    float r = 0.004 + 0.007 * hash21(vec2(fi, 0.9));
    col += gold * 0.42 * exp(-dot(dq, dq) / (r * r * 2.2)) * smoothstep(0.42, 0.62, sp.x);
  }
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Relic Bronze
    "bronzepatina": (
        "Relic Bronze — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n1 = fbm(q * 1.9 + vec2(0.6, 2.3));
  float n2 = fbm(q * 3.1 - vec2(1.2, 0.4));
  float n3 = fbm(q * 4.6 + vec2(2.4, 1.1));

  vec3 ink = vec3(0.020, 0.027, 0.024);
  vec3 bronze = vec3(0.470, 0.265, 0.110);
  vec3 copper = vec3(0.860, 0.510, 0.230);
  vec3 patina = vec3(0.090, 0.480, 0.420);
  vec3 mint = vec3(0.560, 0.880, 0.780);

  vec2 gp = (uv - vec2(0.74, 0.47)) * vec2(ASP, 1.0);

  // Verdigris slab flowing in from the quiet left.
  float pf = uv.y * 0.92 + uv.x * 0.46 + 0.20 * sin((uv.x - 0.1) * 4.4) + (n1 - 0.5) * 0.36;
  float patinaMask = band(pf, 0.700, 0.190) * (1.0 - 0.60 * smoothstep(0.48, 0.86, uv.x));
  patinaMask *= 0.62 + 0.38 * smoothstep(0.30, 0.75, n2);

  // Warm bronze field on the right.
  vec3 col = ink;
  col += bronze * smoothstep(0.34, 0.95, uv.x) * (0.64 + 0.34 * n1);
  col += copper * 0.46 * exp(-dot(gp, gp) * 3.6) * (0.72 + 0.28 * n3);

  // Layer the patina over the bronze.
  col = mix(col, patina * (0.52 + 0.46 * n2), patinaMask * 0.72);
  col += mint * 0.16 * patinaMask * smoothstep(0.55, 0.86, n2 + 0.18 * uv.y);

  // Brushed strata lines across the metal.
  float strata = 0.5 + 0.5 * sin(uv.y * 95.0 + 4.0 * fbm(q * 2.2) + vnoise(q * 14.0) * 1.6);
  col += copper * pow(strata, 4.0) * 0.07 * smoothstep(0.42, 0.95, uv.x);
  col += mint * pow(strata, 5.0) * 0.035 * patinaMask;

  // A soft diagonal museum light on the bronze.
  float shaft = band(uv.y - 0.34 + uv.x * 0.34, 0.0, 0.16);
  col += copper * shaft * 0.10 * smoothstep(0.45, 0.9, uv.x);
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Moss & Ash
    "ashfall": (
        "Moss & Ash — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 1.8 + vec2(0.4, 2.0));
  float n2 = fbm(q * 3.4 - vec2(1.6, 0.9));

  vec3 charcoal = vec3(0.024, 0.032, 0.029);
  vec3 slate = vec3(0.095, 0.130, 0.118);
  vec3 sage = vec3(0.330, 0.480, 0.330);
  vec3 moss = vec3(0.560, 0.690, 0.460);
  vec3 ash = vec3(0.780, 0.780, 0.720);

  // Base: charcoal ground fading into slate mist toward the right.
  vec3 col = mix(charcoal, slate, smoothstep(0.12, 0.95, uv.y * 0.55 + uv.x * 0.55));
  col += slate * 0.42 * smoothstep(0.25, 0.90, uv.x);

  // Low sage glow behind the focal area.
  vec2 gp = (uv - vec2(0.72, 0.58)) * vec2(1.45, 1.0);
  col += sage * 0.40 * exp(-dot(gp, gp) * 3.6) * (0.62 + 0.38 * n2);
  col += moss * 0.10 * exp(-dot(gp, gp) * 8.0) * smoothstep(0.45, 0.80, n);

  // Two drifting fog veils.
  float veilA = band(uv.y + 0.065 * sin(uv.x * 4.6 + 0.8) + (n2 - 0.5) * 0.30, 0.610, 0.095);
  float veilB = band(uv.y + 0.080 * sin(uv.x * 3.2 + 2.4) + (n - 0.5) * 0.34, 0.410, 0.060);
  float right = smoothstep(0.20, 0.78, uv.x);
  col += vec3(0.60, 0.66, 0.58) * veilA * 0.115 * right;
  col += slate * veilB * 0.85 * right * (0.45 + 0.55 * n2);

  // Soft moss-green floor glow, low right.
  vec2 fp = (uv - vec2(0.78, 0.86)) * vec2(1.35, 1.0);
  col += sage * 0.24 * exp(-dot(fp, fp) * 6.0);

  // A faint diagonal light shaft crossing the fog.
  float shaft = band(uv.y - 0.16 - uv.x * 0.42 + (n2 - 0.5) * 0.08, 0.0, 0.15);
  col += vec3(0.46, 0.56, 0.44) * shaft * 0.12 * smoothstep(0.28, 0.78, uv.x);

  // Sparse pale ash flecks.
  for (int i = 0; i < 12; i++) {
    float fi = float(i);
    vec2 sp = vec2(0.38 + 0.58 * hash21(vec2(fi, 4.1)), 0.08 + 0.84 * hash21(vec2(fi, 9.2)));
    vec2 dq = (uv - sp) * vec2(ASP, 1.0);
    float tw = 0.55 + 0.45 * sin(fi * 2.3 + sp.x * 14.0);
    col += ash * exp(-dot(dq, dq) * 24000.0) * 0.26 * tw * smoothstep(0.34, 0.58, sp.x);
  }
  return col * (0.92 + 0.12 * n2);
}
""",
    ),
    # ------------------------------------------------------------------ Acid Bloom
    "acidcanopy": (
        "Acid Bloom — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.2 + vec2(0.7, 2.9));
  float leaf = fbm(q * 4.4 + vec2(1.9, 0.4));

  vec3 deep = vec3(0.006, 0.035, 0.022);
  vec3 emerald = vec3(0.020, 0.220, 0.120);
  vec3 lime = vec3(0.760, 1.000, 0.220);
  vec3 acid = vec3(0.900, 1.000, 0.550);
  vec3 cyan = vec3(0.240, 0.760, 0.880);

  // Dappled canopy shadow.
  float dapple = smoothstep(0.32, 0.72, fbm(q * 3.1 + 0.7 * vec2(n, leaf)));
  vec3 col = deep + emerald * (0.42 + 0.52 * smoothstep(0.28, 0.85, uv.x)) * (0.68 + 0.36 * dapple);
  col *= 0.74 + 0.38 * smoothstep(0.28, 0.78, leaf);

  // Single acid-lime light blade with a cyan fringe.
  float d = uv.y + uv.x * 0.56;
  float wav = (n - 0.5) * 0.03;
  float mask = smoothstep(0.30, 0.52, uv.x) * (1.0 - smoothstep(0.9, 1.02, d));
  mask *= smoothstep(0.58, 0.92, uv.x + 0.30 * uv.y);
  float core = band(d + wav, 0.875, 0.0075);
  float halo = band(d + wav, 0.875, 0.060);
  float mid = band(d + wav, 0.875, 0.024);

  col += emerald * halo * 0.65 * mask;
  col += lime * (halo * 0.55 + mid * 0.75) * mask;
  col += acid * core * mask * 1.05;
  col += cyan * band(d + wav + 0.022, 0.875, 0.011) * mask * 0.58;
  col += lime * band(d + wav, 0.700, 0.010) * mask * 0.35;

  // Luminous spore dust.
  for (int i = 0; i < 8; i++) {
    float fi = float(i);
    vec2 sp = vec2(0.48 + 0.48 * hash21(vec2(fi, 2.2)), 0.12 + 0.74 * hash21(vec2(fi, 6.6)));
    float s = band(length((uv - sp) * vec2(ASP, 1.0)), 0.0, 0.0024);
    col += lime * s * 0.28 * smoothstep(0.4, 0.6, sp.x);
  }
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Redline Heat
    "scarletapex": (
        "Redline Heat — light field",
        r"""
vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.6 + vec2(0.4, 1.7));

  vec3 black = vec3(0.020, 0.020, 0.024);
  vec3 graphite = vec3(0.085, 0.087, 0.098);
  vec3 carbon = vec3(0.150, 0.150, 0.165);
  vec3 red = vec3(0.820, 0.070, 0.080);
  vec3 hot = vec3(1.000, 0.270, 0.130);
  vec3 white = vec3(1.000, 0.840, 0.700);

  vec3 col = mix(black, graphite, smoothstep(0.20, 0.92, uv.x));

  // Subtle carbon weave.
  float weave = 0.5 + 0.5 * sin((uv.x * 0.86 + uv.y) * 950.0 + n * 4.0);
  col += carbon * weave * 0.045 * smoothstep(0.30, 0.9, uv.x);

  // Redline light sweep with parallel speed streaks.
  float s = uv.y + uv.x * 0.44;
  float wav = (n - 0.5) * 0.04;
  float mask = smoothstep(0.26, 0.55, uv.x) * (1.0 - smoothstep(0.80, 0.98, uv.x)) * smoothstep(0.05, 0.25, uv.y);
  mask *= smoothstep(0.64, 0.98, uv.x + 0.34 * uv.y);

  col += red * band(s + wav, 0.765, 0.145) * 0.46 * mask;
  vec2 gp = (uv - vec2(0.75, 0.52)) * vec2(ASP, 1.0);
  col += red * 0.20 * exp(-dot(gp, gp) * 4.2) * mask;
  col += red * band(s + wav, 0.765, 0.038) * 0.95 * mask;
  col += hot * band(s + wav, 0.765, 0.013) * 1.05 * mask;
  col += white * band(s + wav, 0.765, 0.0045) * 1.0 * mask;
  col += hot * band(s + wav, 0.690, 0.006) * 0.36 * mask;
  col += red * band(s + wav, 0.835, 0.008) * 0.46 * mask;
  col += red * band(s + wav, 0.630, 0.004) * 0.26 * mask;

  // Graphite sheen.
  float sheen = band(uv.y - 0.22 + uv.x * 0.30, 0.0, 0.14);
  col += vec3(0.30, 0.32, 0.38) * sheen * 0.07 * smoothstep(0.3, 0.8, uv.x);
  return col;
}
""",
    ),
    # ------------------------------------------------------------------ Graphite Pulse
    "apexnoir": (
        "Graphite Pulse — light field",
        r"""
float trace(vec2 uv) {
  float d = 1.0;
  d = min(d, segA(uv, vec2(0.42, 0.540), vec2(0.585, 0.540)));
  d = min(d, segA(uv, vec2(0.585, 0.540), vec2(0.605, 0.552)));
  d = min(d, segA(uv, vec2(0.605, 0.552), vec2(0.622, 0.515)));
  d = min(d, segA(uv, vec2(0.622, 0.515), vec2(0.642, 0.545)));
  d = min(d, segA(uv, vec2(0.642, 0.545), vec2(0.662, 0.435)));
  d = min(d, segA(uv, vec2(0.662, 0.435), vec2(0.684, 0.625)));
  d = min(d, segA(uv, vec2(0.684, 0.625), vec2(0.702, 0.505)));
  d = min(d, segA(uv, vec2(0.702, 0.505), vec2(0.722, 0.545)));
  d = min(d, segA(uv, vec2(0.722, 0.545), vec2(0.752, 0.540)));
  d = min(d, segA(uv, vec2(0.752, 0.540), vec2(0.990, 0.540)));
  return d;
}

vec3 scene(vec2 uv) {
  vec2 q = uv * vec2(ASP, 1.0);
  float n = fbm(q * 2.4 + vec2(1.2, 0.6));
  float brush = vnoise(vec2(q.x * 22.0, q.y * 140.0)) * 0.5 + vnoise(vec2(q.x * 60.0, q.y * 260.0)) * 0.5;

  vec3 black = vec3(0.015, 0.016, 0.018);
  vec3 graphite = vec3(0.070, 0.074, 0.082);
  vec3 steel = vec3(0.240, 0.250, 0.270);
  vec3 red = vec3(1.000, 0.140, 0.090);
  vec3 hot = vec3(1.000, 0.780, 0.620);

  vec3 col = mix(black, graphite, smoothstep(0.20, 0.95, uv.x) * (0.72 + 0.28 * n));
  col += steel * brush * 0.035 * smoothstep(0.30, 0.9, uv.x);

  // Soft steel diagonal sheen.
  float sheen = band(uv.y - 0.10 - uv.x * 0.22 + (n - 0.5) * 0.08, 0.30, 0.22);
  col += steel * sheen * 0.055;

  // ECG pulse line across the right half.
  float d = trace(uv);
  float fade = smoothstep(0.42, 0.52, uv.x);
  float core = exp(-pow(d / 0.0022, 2.0));
  float line = exp(-d / 0.012);
  float halo = exp(-d / 0.060);
  col += red * (line * 0.85 + halo * 0.18) * fade;
  col += hot * core * 0.95 * fade;

  // Red ambient bloom around the tall spike.
  vec2 sp = (uv - vec2(0.674, 0.540)) * vec2(ASP, 1.0);
  col += red * 0.12 * exp(-dot(sp, sp) * 34.0);

  // Faint echo line.
  float echo = segA(uv, vec2(0.50, 0.605), vec2(0.960, 0.605));
  col += red * exp(-echo / 0.004) * 0.18 * smoothstep(0.46, 0.56, uv.x);
  return col;
}
""",
    ),
}

HTML = """<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{title}</title>
<style>
  html, body {{ margin: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }}
  canvas {{ display: block; width: 100vw; height: 100vh; }}
  #err {{ position: fixed; left: 8px; top: 8px; color: #ff8a8a; font: 12px/1.4 monospace; white-space: pre-wrap; }}
</style>
</head>
<body>
<canvas id="c"></canvas>
<div id="err"></div>
<script id="frag" type="x-shader/x-fragment">
{glsl}
vec3 renderAt(vec2 fc) {{
  vec2 uv = fc / res;
  return finish(scene(uv), uv);
}}
void main() {{
  vec3 col = 0.5 * (renderAt(gl_FragCoord.xy + vec2(0.25, 0.25)) +
                    renderAt(gl_FragCoord.xy + vec2(-0.25, -0.25)));
  gl_FragColor = vec4(col, 1.0);
}}
</script>
<script>
(() => {{
  const params = new URLSearchParams(location.search);
  const W = +(params.get('w') || 1052), H = +(params.get('h') || 600);
  const c = document.getElementById('c');
  c.width = W; c.height = H;
  const gl = c.getContext('webgl', {{ antialias: false, preserveDrawingBuffer: true }});
  const err = document.getElementById('err');
  function fail(msg) {{ err.textContent = msg; window.__shaderError = msg; }}
  if (!gl) {{ fail('WebGL unavailable'); return; }}
  function shader(type, src, name) {{
    const s = gl.createShader(type);
    gl.shaderSource(s, src); gl.compileShader(s);
    if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) {{
      const m = name + ': ' + gl.getShaderInfoLog(s);
      fail(m); throw new Error(m);
    }}
    return s;
  }}
  try {{
    const prog = gl.createProgram();
    gl.attachShader(prog, shader(gl.VERTEX_SHADER, 'attribute vec2 a;void main(){{gl_Position=vec4(a,0.0,1.0);}}', 'vs'));
    gl.attachShader(prog, shader(gl.FRAGMENT_SHADER, document.getElementById('frag').textContent, 'frag'));
    gl.linkProgram(prog);
    if (!gl.getProgramParameter(prog, gl.LINK_STATUS)) throw new Error(gl.getProgramInfoLog(prog));
    gl.useProgram(prog);
    const buf = gl.createBuffer();
    gl.bindBuffer(gl.ARRAY_BUFFER, buf);
    gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1, -1, 3, -1, -1, 3]), gl.STATIC_DRAW);
    const loc = gl.getAttribLocation(prog, 'a');
    gl.enableVertexAttribArray(loc);
    gl.vertexAttribPointer(loc, 2, gl.FLOAT, false, 0, 0);
    gl.viewport(0, 0, W, H);
    gl.uniform2f(gl.getUniformLocation(prog, 'res'), W, H);
    gl.uniform1f(gl.getUniformLocation(prog, 't'), +(params.get('t') || 0));
    gl.drawArrays(gl.TRIANGLES, 0, 3);
    gl.finish();
    window.__ready = true;
  }} catch (e) {{
    if (!window.__shaderError) fail(String(e));
  }}
}})();
</script>
</body>
</html>
"""


def main() -> int:
    for theme_id, (title, scene) in SCENES.items():
        html = HTML.format(title=title, glsl=PRELUDE + scene)
        (HERE / f"{theme_id}.html").write_text(html, encoding="utf-8")
        print(f"wrote design/theme-studios/{theme_id}.html")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
