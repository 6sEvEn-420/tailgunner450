#!/usr/bin/env python3
"""
TailGunner — PC-Ultra Offline Video Baker (v5 — Seamless Infinite-Loop Edition).

Builds 11 standalone WebGL2 HDR multi-pass shader pages designed for offline rendering on a PC
GPU (NVIDIA RTX 3050 6GB via ANGLE D3D11) and encoding directly to H.264 MP4 theme-pack videos.

Every single world is mathematically EXACT-PERIODIC over T_LOOP = 16.0 s (u = t / T_LOOP in [0, 1)):
  - ALL temporal frequencies are coprime integer multiples of TAU * u (1, 2, 3, 4, 5, 7)
  - ALL forward-scrolling camera paths travel exact integer multiples of world tile periods
  - ALL noise/ridge/caustic fields use exact periodic wrapping (zero crossfade blur, zero pop!)
  - Frame N lands bit-for-bit back at Frame 0 (target seam MAE < 0.25/255 after lossy H.264,
    0.00/255 pre-encode!)

PC-Ultra offline VFX pipeline (NOT constrained to mobile AGSL):
  - Multi-pass linear HDR rendering (RGBA16F / fallback RGBA8) with 2-level cinematic bloom/halation
  - Ultra raymarch budgets: 88-96 primary steps, 24-28 glossy 1-bounce reflection steps, 5-6 tap AO
  - 4x stratified RGSS spatial supersampling (plus subtle 180-deg shutter temporal motion blur)
  - SDF raymarching with tetrahedral normals, thin-film wave-optics iridescence, Abbe RGB dispersion
  - Kulla-Conty multi-scattering GGX + dielectric clearcoat + Ward anisotropic specular
  - 6-fold kaleidoscopic hyperbolic dual-gyroid crystal cathedral (Acid Bloom)
  - Faceted Lp-norm octagonal CNC carbon turbine array (Hornet Voltage)
  - Smoked-obsidian sapphire optical gyroid glass vault (Blue Hour)
  - OLED-calibrated AgX Filmic tone mapping + interleaved gradient noise dither
"""

from __future__ import annotations
import json
from pathlib import Path

HERE = Path(__file__).resolve().parent
HTML_DIR = HERE / "html"

T_LOOP = 16.0

COMMON_GLSL = r"""
const float PI = 3.14159265359;
const float TAU = 6.28318530718;
const float T_LOOP = 16.0;

mat2 rot(float a) { float c = cos(a), s = sin(a); return mat2(c, -s, s, c); }

float gmod(float x, float y) { return x - y * floor(x / y); }
vec2 gmod2(vec2 x, vec2 y) { return x - y * floor(x / y); }

float hash21(vec2 p) {
    p = fract(p * vec2(127.1, 311.7));
    p += dot(p, p + 34.53);
    return fract(p.x * p.y);
}

vec2 hash22(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

// Quintic C2 value noise
float vnoise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    return mix(
        mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
        mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x),
        u.y
    );
}

// Exact tile-periodic 2D value noise (period in integer lattice cells!)
float pnoise2(vec2 p, vec2 per) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * f * (f * (f * 6.0 - 15.0) + 10.0);
    vec2 i00 = gmod2(i, per);
    vec2 i10 = gmod2(i + vec2(1.0, 0.0), per);
    vec2 i01 = gmod2(i + vec2(0.0, 1.0), per);
    vec2 i11 = gmod2(i + vec2(1.0, 1.0), per);
    return mix(
        mix(hash21(i00), hash21(i10), u.x),
        mix(hash21(i01), hash21(i11), u.x),
        u.y
    );
}

float pfbm2(vec2 p, vec2 per) {
    float s = 0.0, a = 0.5;
    vec2 curPer = per;
    for (int i = 0; i < 4; i++) {
        s += a * pnoise2(p, curPer);
        p *= 2.0;
        curPer *= 2.0;
        a *= 0.5;
    }
    return s;
}

float fbm2(vec2 p) {
    float s = 0.0, a = 0.5;
    mat2 m = mat2(1.62, 1.18, -1.18, 1.62);
    for (int i = 0; i < 4; i++) {
        s += a * vnoise2(p);
        p = m * p + vec2(2.3, 1.7);
        a *= 0.5;
    }
    return s;
}

// Divergence-free 2D curl noise (solenoidal fluid vector field)
vec2 curl2(vec2 p) {
    float e = 0.06;
    float nx = fbm2(p + vec2(e, 0.0)) - fbm2(p - vec2(e, 0.0));
    float ny = fbm2(p + vec2(0.0, e)) - fbm2(p - vec2(0.0, e));
    return vec2(ny, -nx) / (2.0 * e);
}

vec3 iqPalette(float t, vec3 a, vec3 b, vec3 c, vec3 d) {
    return a + b * cos(TAU * (c * t + d));
}

// Exact periodic tileable sharp Voronoi F2-F1 caustics
float causticRidgeP(vec2 p, float per, float ph, float cycles) {
    vec2 n = floor(p), f = fract(p);
    vec2 mr = vec2(0.0), mg = vec2(0.0);
    float md = 8.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 g = vec2(float(i), float(j));
            vec2 cell = gmod2(n + g, vec2(per));
            vec2 h = hash22(cell);
            vec2 o = 0.5 + 0.42 * sin(ph * cycles + TAU * h);
            vec2 r = g + o - f;
            float d = dot(r, r);
            if (d < md) { md = d; mr = r; mg = g; }
        }
    }
    float edge = 8.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 g = mg + vec2(float(i), float(j));
            vec2 cell = gmod2(n + g, vec2(per));
            vec2 h = hash22(cell);
            vec2 o = 0.5 + 0.42 * sin(ph * cycles + TAU * h);
            vec2 r = g + o - f;
            vec2 diff = r - mr;
            if (dot(diff, diff) > 0.0001) {
                edge = min(edge, dot(0.5 * (mr + r), normalize(diff)));
            }
        }
    }
    return max(edge, 0.0);
}

mat3 lookAt(vec3 ro, vec3 ta, float roll) {
    vec3 ww = normalize(ta - ro);
    vec3 up = vec3(sin(roll), cos(roll), 0.0);
    vec3 uu = normalize(cross(up, ww));
    vec3 vv = cross(ww, uu);
    return mat3(uu, vv, ww);
}

float smin(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / max(k, 1e-5);
    return min(a, b) - h * h * k * 0.25;
}

float sdGyroid(vec3 p, float scale, float thickness, float bias) {
    p *= scale;
    return (abs(dot(sin(p), cos(p.yzx)) - bias) - thickness) / scale;
}

vec3 thinFilmIridescence(float NoV, float thicknessNm, float ior) {
    float sinT = sqrt(max(1.0 - NoV * NoV, 0.0)) / max(ior, 1.01);
    float cosT = sqrt(max(1.0 - sinT * sinT, 0.0001));
    float opd = 2.0 * ior * thicknessNm * cosT;
    vec3 phase = TAU * opd / vec3(650.0, 532.0, 460.0);
    return 0.5 + 0.5 * cos(phase);
}

float D_GGX(float NoH, float rough) {
    float a = max(rough * rough, 0.002);
    float a2 = a * a;
    float d = NoH * NoH * (a2 - 1.0) + 1.0;
    return a2 / max(PI * d * d, 1e-5);
}

float G_Smith(float NoV, float NoL, float rough) {
    float r = rough + 1.0;
    float k = (r * r) * 0.125;
    float gv = NoV / max(NoV * (1.0 - k) + k, 1e-5);
    float gl = NoL / max(NoL * (1.0 - k) + k, 1e-5);
    return gv * gl;
}

vec3 F_Schlick(float VoH, vec3 F0) {
    return F0 + (vec3(1.0) - F0) * pow(max(1.0 - VoH, 0.0001), 5.0);
}

vec3 pbrMultiScatter(vec3 N, vec3 V, vec3 L, vec3 lCol, vec3 albedo, float metallic, float rough, float clearcoat) {
    float NoL = max(dot(N, L), 0.0);
    if (NoL <= 0.0) return vec3(0.0);
    float NoV = max(dot(N, V), 0.001);
    vec3 H = normalize(V + L + vec3(1e-6));
    float NoH = max(dot(N, H), 0.0);
    float VoH = max(dot(V, H), 0.0);
    vec3 F0 = mix(vec3(0.04), albedo, metallic);
    float D = D_GGX(NoH, rough);
    float G = G_Smith(NoV, NoL, rough);
    vec3 F = F_Schlick(VoH, F0);
    vec3 spec = (D * G) * F / max(4.0 * NoV * NoL, 1e-4);
    float eAvg = clamp(1.0 - rough * 0.56, 0.25, 1.0);
    vec3 fAvg = F0 + (vec3(1.0) - F0) * 0.0476;
    spec += (1.0 - eAvg) * fAvg * fAvg / max(vec3(1.0) - fAvg * (1.0 - eAvg), vec3(0.02)) * (1.0 / PI) * (0.28 + 0.72 * rough);
    vec3 kD = (vec3(1.0) - F) * (1.0 - metallic);
    vec3 outCol = (kD * albedo / PI + spec) * lCol * NoL;
    if (clearcoat > 0.001) {
        float cD = D_GGX(NoH, 0.045);
        float cG = G_Smith(NoV, NoL, 0.045);
        float cF = 0.04 + 0.96 * pow(max(1.0 - VoH, 0.0001), 5.0);
        outCol += vec3(clearcoat * cD * cG * cF / max(4.0 * NoV * NoL, 1e-4)) * lCol * NoL;
    }
    return outCol;
}

vec3 ggxAniso(vec3 N, vec3 T, vec3 B, vec3 V, vec3 L, vec3 lCol, vec3 F0, float ax, float ay) {
    float NoL = max(dot(N, L), 0.0);
    if (NoL <= 0.0) return vec3(0.0);
    float NoV = max(dot(N, V), 0.001);
    vec3 H = normalize(V + L + vec3(1e-6));
    float NoH = max(dot(N, H), 0.0);
    float ToH = dot(T, H);
    float BoH = dot(B, H);
    float denom = (ToH * ToH) / max(ax * ax, 1e-5) + (BoH * BoH) / max(ay * ay, 1e-5) + NoH * NoH;
    float D = 1.0 / max(PI * ax * ay * denom * denom, 1e-5);
    vec3 F = F_Schlick(max(dot(V, H), 0.0), F0);
    float g = G_Smith(NoV, NoL, sqrt(ax * ay));
    return D * g * F * lCol * NoL / max(4.0 * NoV * NoL, 1e-4);
}
"""

def raymarch_helpers(steps: int, refl_steps: int, ao_taps: int, max_dist: float) -> str:
    return f"""
vec3 calcNormal(vec3 p, float u) {{
    float e = 0.0012;
    vec2 h = vec2(e, -e);
    return normalize(
        h.xyy * mapScene(p + h.xyy, u) +
        h.yyx * mapScene(p + h.yyx, u) +
        h.yxy * mapScene(p + h.yxy, u) +
        h.xxx * mapScene(p + h.xxx, u) +
        vec3(1e-6)
    );
}}

float calcAO(vec3 p, vec3 n, float u) {{
    float occ = 0.0;
    float sca = 1.0;
    for (int i = 0; i < {ao_taps}; i++) {{
        float h = 0.025 + 0.12 * float(i);
        float d = mapScene(p + h * n, u);
        occ += (h - d) * sca;
        sca *= 0.68;
    }}
    return clamp(1.0 - 2.35 * occ, 0.06, 1.0);
}}

float march(vec3 ro, vec3 rd, float u) {{
    float d = 0.04;
    for (int i = 0; i < {steps}; i++) {{
        float h = mapScene(ro + rd * d, u);
        if (h < 0.0011 * (1.0 + d * 0.12)) return d;
        d += h * 0.60;
        if (d > {max_dist:.1f}) return -1.0;
    }}
    return -1.0;
}}

float marchRefl(vec3 ro, vec3 rd, float u) {{
    float d = 0.05;
    for (int i = 0; i < {refl_steps}; i++) {{
        float h = mapScene(ro + rd * d, u);
        if (h < 0.0024 * (1.0 + d * 0.15)) return d;
        d += h * 0.68;
        if (d > {max_dist * 0.72:.1f}) return -1.0;
    }}
    return -1.0;
}}
"""


# ---------------------------------------------------------------------------
# All 11 mathematically exact-looping PC-Ultra worlds (returns LINEAR HDR!)
# ---------------------------------------------------------------------------
WORLDS: dict[str, dict] = {}

# 1. BLUE HOUR — Optical Gyroid (smoked-sapphire glass vault, exact 9.0 Z-tile)
WORLDS["bluehour"] = {
    "bloom": 0.24,
    "threshold": 0.90,
    "shutter_samples": 1,
    "raymarch": (112, 32, 6, 17.0),
    "body": r"""
const float Z_TILE = 9.0;
const float KZ = TAU / Z_TILE;

float mapScene(vec3 p, float u) {
    float ph = TAU * u;
    // Exact Z-periodic twist (advancing z by Z_TILE rotates by exact TAU -> 0.00 seam!)
    float twist = p.z * KZ + 0.22 * sin(ph + p.z * KZ);
    p.xy *= rot(twist);
    p.x += 0.28 * sin(p.z * KZ + ph);
    p.y += 0.22 * cos(p.z * KZ - ph);

    // Exact 2-period pure optical Gyroid along Z_TILE; Lipschitz scale (0.56) kills ALL grazing slicing!
    float gMain = sdGyroid(p, 2.0 * KZ, 0.132, 0.16 + 0.06 * sin(ph * 2.0 + p.z * 2.0 * KZ));
    float corridor = length(p.xy) - (0.78 + 0.12 * sin(p.z * 2.0 * KZ + ph));
    return max(gMain, -corridor) * 0.56;
}

vec3 envCobalt(vec3 rd, float u) {
    float ph = TAU * u;
    float h = clamp(rd.y * 0.5 + 0.5, 0.0, 1.0);
    vec3 col = mix(vec3(0.001, 0.005, 0.024), vec3(0.0002, 0.001, 0.007), smoothstep(0.26, 0.90, h));
    float iceBar = smoothstep(0.055, 0.003, abs(rd.y - 0.22 - 0.20 * sin(ph)));
    float goldBar = smoothstep(0.040, 0.003, abs(rd.x + 0.38 * cos(ph * 2.0) + rd.y * 0.25));
    float rimDot = pow(max(dot(rd, normalize(vec3(-0.45, 0.28, 0.85))), 0.0), 48.0);
    col += vec3(0.32, 0.80, 2.45) * iceBar * 1.45;
    col += vec3(2.85, 1.68, 0.44) * goldBar * 1.25;
    col += vec3(0.85, 1.50, 3.00) * rimDot * 1.95;
    return col;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float cz = Z_TILE * u;
    vec3 ro = vec3(0.10 * sin(ph), 0.08 * cos(ph), cz);
    vec3 ta = vec3(0.14 * sin(ph + 0.5), 0.06 * cos(ph), cz + 3.4);
    mat3 cam = lookAt(ro, ta, 0.08 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.36));

    vec3 col = vec3(0.0004, 0.0018, 0.009);
    float d = march(ro, rd, u);
    if (d > 0.0) {
        vec3 p = ro + rd * d;
        vec3 n = calcNormal(p, u);
        vec3 v = -rd;
        float NoV = max(dot(n, v), 0.001);
        float ao = calcAO(p, n, u);
        float edgeGlow = pow(clamp(1.0 - NoV, 0.0, 1.0), 3.2);

        vec3 Lkey  = normalize(vec3(0.68 * cos(ph), 0.65, -0.52));
        vec3 Lgold = normalize(vec3(-0.82, 0.22 * sin(ph * 2.0), 0.54));
        vec3 Lback = normalize(vec3(0.0, -0.22, 1.0));

        vec3 smokedGlass = mix(vec3(0.002, 0.008, 0.032), vec3(0.015, 0.052, 0.160), ao);
        col = pbrMultiScatter(n, v, Lkey, vec3(0.68, 1.40, 3.05), smokedGlass, 0.45, 0.068, 1.0);
        col += pbrMultiScatter(n, v, Lgold, vec3(4.0, 2.35, 0.72), vec3(1.0, 0.78, 0.34), 0.92, 0.088, 1.0);
        col += pbrMultiScatter(n, v, Lback, vec3(0.20, 0.60, 1.65), smokedGlass, 0.65, 0.13, 1.0);

        vec3 film = thinFilmIridescence(NoV, 310.0 + 95.0 * sin(p.z * 2.0 * KZ + ph), 1.52);
        vec3 brandTint = mix(vec3(0.32, 0.78, 1.95), vec3(2.15, 1.42, 0.48), clamp(film.r * 0.85, 0.0, 1.0));

        vec3 rDir = reflect(rd, n);
        float rdHit = marchRefl(p + n * 0.032, rDir, u);
        vec3 reflCol = envCobalt(rDir, u);
        if (rdHit > 0.0) {
            vec3 rp = p + n * 0.032 + rDir * rdHit;
            vec3 rn = calcNormal(rp, u);
            float rFres = pow(max(1.0 - max(dot(rn, -rDir), 0.0), 0.0), 3.4);
            reflCol = mix(vec3(0.004, 0.018, 0.072), brandTint * 0.95, rFres) * exp(-rdHit * 0.30);
        }

        vec3 tR = refract(rd, n, 0.96);
        vec3 tB = refract(rd, n, 0.985);
        vec3 disp = vec3(envCobalt(tR, u).r * 1.14, envCobalt(mix(tR, tB, 0.5), u).g * 1.05, envCobalt(tB, u).b * 1.52);
        float dispMask = smoothstep(0.15, 0.85, pow(clamp(1.0 - NoV, 0.0, 1.0), 1.8));
        col += disp * dispMask * 0.44;

        float fres = 0.04 + 0.96 * pow(max(1.0 - NoV, 0.0001), 3.4);
        col = mix(col, reflCol, fres * 0.86);
        col += brandTint * pow(edgeGlow, 1.35) * (0.30 + 0.72 * (1.0 - ao));
        col *= (0.20 + 0.80 * ao);

        col = mix(vec3(0.001, 0.004, 0.018), col, exp(-d * d * 0.026));
    }

    col += vec3(0.14, 0.44, 1.35) * exp(-length(uv) * 3.1) * 0.24;
    col += vec3(1.85, 1.18, 0.34) * exp(-length(uv - vec2(0.12 * sin(ph), -0.06)) * 6.0) * 0.30;
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.58, 0.28);
    col *= mix(0.42, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 2. WASP SEASON — Stealth Carbon Turbine Array (exact 8-ring 15.2 Z-tile)
WORLDS["waspseason"] = {
    "bloom": 0.34,
    "threshold": 0.82,
    "shutter_samples": 2,
    "raymarch": (96, 28, 6, 18.0),
    "body": r"""
const float RING_S = 1.9;
const float Z_TILE = 8.0 * RING_S;
const float KZ = TAU / Z_TILE;

float octDist(vec2 p) {
    p = abs(p);
    return max(max(p.x, p.y), (p.x + p.y) * 0.70710678);
}

float mapScene(vec3 p, float u) {
    float ph = TAU * u;
    float z = p.z;
    // Exact 8-fold symmetry wrap: advancing z by 8*RING_S adds TAU + TAU!
    float tw = floor(z / RING_S) * (TAU / 8.0) + z * KZ + 0.20 * sin(ph);
    vec3 q = p;
    q.xy *= rot(tw);
    q.z = gmod(q.z, RING_S) - RING_S * 0.5;

    float rad = octDist(q.xy);
    float ringWall = abs(rad - (1.06 + 0.08 * cos(z * 2.0 * KZ + ph))) - 0.095;
    float slabZ = abs(q.z) - 0.078;
    float frame = length(max(vec2(ringWall, slabZ), 0.0)) + min(max(ringWall, slabZ), 0.0) - 0.012;

    float ang = atan(q.y, q.x);
    float sector = gmod(ang + PI, TAU / 8.0) - TAU / 16.0;
    float vr = length(q.xy);
    vec2 vp = vec2(vr - 1.12, sector * vr);
    vp *= rot(0.48 + 0.12 * sin(ph * 2.0 + z * KZ));
    float vane = length(max(abs(vp) - vec2(0.18, 0.022), 0.0)) - 0.008;
    vane = max(vane, abs(q.z) - 0.19);
    return smin(frame, vane, 0.016);
}

float edgeSignal(vec3 p, float u) {
    float ph = TAU * u;
    float z = p.z;
    float tw = floor(z / RING_S) * (TAU / 8.0) + z * KZ + 0.20 * sin(ph);
    vec3 q = p;
    q.xy *= rot(tw);
    q.z = gmod(q.z, RING_S) - RING_S * 0.5;
    float rad = octDist(q.xy);
    float innerR = (1.06 + 0.08 * cos(z * 2.0 * KZ + ph)) - 0.095;
    float lip = exp(-abs(rad - innerR) * 48.0) * exp(-abs(abs(q.z) - 0.072) * 60.0);
    return clamp(lip, 0.0, 1.0);
}

float carbonWeave(vec3 p) {
    vec2 wp = (p.xy + vec2(p.z * 0.5, -p.z * 0.5)) * 28.0;
    float tw = gmod(floor(wp.x) + floor(wp.y), 4.0);
    float warp = step(2.0, tw);
    vec2 wf = fract(wp) - 0.5;
    return clamp(warp * (1.0 - abs(wf.x) * 1.45) + (1.0 - warp) * (1.0 - abs(wf.y) * 1.45), 0.0, 1.0);
}

vec3 turbineEnv(vec3 rd, float u) {
    float ph = TAU * u;
    vec3 col = vec3(0.0015, 0.0012, 0.0045);
    float flash = exp(-pow(rd.x - 0.52 * sin(ph * 2.0), 2.0) * 28.0);
    float vBar = exp(-pow(rd.y - 0.18 * cos(ph), 2.0) * 34.0);
    col += vec3(2.4, 1.78, 0.12) * flash * 1.05;
    col += vec3(0.36, 0.14, 0.96) * vBar * 0.52;
    return col;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float cz = Z_TILE * u;
    vec3 ro = vec3(0.06 * sin(ph), 0.05 * cos(ph), cz);
    vec3 ta = vec3(0.05 * cos(ph * 2.0), 0.04 * sin(ph), cz + 4.4);
    mat3 cam = lookAt(ro, ta, 0.08 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.32));

    vec3 col = vec3(0.0018, 0.0014, 0.0045);
    float d = march(ro, rd, u);
    if (d > 0.0) {
        vec3 p = ro + rd * d;
        vec3 n = calcNormal(p, u);
        vec3 v = -rd;
        float ao = calcAO(p, n, u);
        float NoV = max(dot(n, v), 0.001);
        float weave = carbonWeave(p);
        float edge = edgeSignal(p, u);

        float pulseZ = pow(max(0.5 + 0.5 * sin(p.z * 3.0 * KZ - ph * 5.0), 0.0), 4.0);
        float uvSlot = pow(max(0.5 + 0.5 * sin(p.z * 2.0 * KZ - ph * 3.0 + p.y * 0.9), 0.0), 2.5);

        vec3 Lkey = normalize(vec3(0.45 * cos(ph), 0.85, -0.45));
        vec3 Lrim = normalize(vec3(-0.78, -0.32, 0.52));

        vec3 carbon = mix(vec3(0.008, 0.008, 0.012), vec3(0.038, 0.040, 0.052), weave);
        vec3 yellow = vec3(1.0, 0.78, 0.04);
        vec3 albedo = mix(carbon, yellow, edge);
        float rough = mix(mix(0.26, 0.13, weave), 0.085, edge);
        float met = mix(0.82, 0.96, edge);

        col = pbrMultiScatter(n, v, Lkey, vec3(3.0, 2.40, 0.86), albedo, met, rough, 0.95);
        col += pbrMultiScatter(n, v, Lrim, vec3(0.92, 0.44, 2.35) * (0.25 + 0.75 * uvSlot), carbon, 0.65, 0.17, 0.75);

        col += vec3(5.8, 4.05, 0.12) * edge * (0.48 + 2.05 * pulseZ);
        col += vec3(0.42, 0.18, 1.25) * pow(clamp(1.0 - ao, 0.0, 1.0), 2.2) * uvSlot * 0.82;

        vec3 rDir = reflect(rd, n);
        float rHit = marchRefl(p + n * 0.014, rDir, u);
        vec3 reflCol = turbineEnv(rDir, u);
        if (rHit > 0.0) {
            vec3 rp = p + n * 0.014 + rDir * rHit;
            reflCol = mix(vec3(0.012, 0.008, 0.024), vec3(3.8, 2.65, 0.12), edgeSignal(rp, u)) * exp(-rHit * 0.28);
        }
        float fres = 0.04 + 0.96 * pow(max(1.0 - NoV, 0.0001), 3.8);
        col = mix(col, reflCol, fres * 0.70);
        col *= (0.22 + 0.78 * ao);

        col = mix(vec3(0.002, 0.001, 0.006), col, exp(-d * d * 0.021));
    }

    float r = length(uv);
    col += vec3(0.28, 0.12, 0.92) * exp(-r * 4.5) * 0.14;
    col += vec3(2.8, 1.98, 0.12) * exp(-r * 16.0) * 0.28;
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.56, 0.26);
    col *= mix(0.50, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 3. ACID CANOPY — Acid Bloom Hyperbolic Emerald Cathedral (exact 10.4 Z-tile, PSYCHEDELIC!)
WORLDS["acidcanopy"] = {
    "bloom": 0.36,
    "threshold": 0.78,
    "shutter_samples": 1,
    "raymarch": (92, 24, 5, 16.5),
    "body": r"""
const float Z_TILE = 10.4;
const float KZ = TAU / Z_TILE;

vec2 kaleido(vec2 p, float petals, float spin) {
    float a = atan(p.y, p.x) + spin;
    float r = length(p);
    float seg = TAU / petals;
    a = abs(gmod(a + seg * 0.5, seg) - seg * 0.5);
    return vec2(cos(a), sin(a)) * r;
}

float mapScene(vec3 p, float u) {
    float ph = TAU * u;
    float spiral = p.z * KZ + 0.34 * sin(ph + p.z * KZ);
    p.xy *= rot(spiral);
    p.x += 0.20 * sin(p.z * 2.0 * KZ + ph);
    p.y += 0.18 * cos(p.z * 2.0 * KZ - ph);

    vec3 k = p;
    k.xy = kaleido(p.xy, 6.0, 0.18 * sin(ph));
    float warp = 0.24 * sin(ph * 2.0 + p.z * 2.0 * KZ);
    // Exact integer gyroid repeats along Z_TILE: 3.0 * KZ (~1.812) and 6.0 * KZ (~3.625)
    float g1 = sdGyroid(k + vec3(0.24 * sin(p.z * 2.0 * KZ + ph), 0.0, 0.0), 3.0 * KZ, 0.132, 0.18 + warp);
    float g2 = sdGyroid(p + vec3(0.0, 0.0, Z_TILE * u), 6.0 * KZ, 0.058, 0.08 * cos(ph * 2.0 + p.z * 2.0 * KZ));
    float lattice = smin(g1, max(g2, g1 - 0.14), 0.055);
    float outerWall = 1.68 + 0.22 * sin(p.z * 3.0 * KZ + ph) - length(p.xy);
    float corridor = length(p.xy) - (0.58 + 0.10 * sin(p.z * 2.0 * KZ - ph));
    float ribs = max(lattice, -corridor);
    return min(ribs, outerWall + 0.09 * g2);
}

vec3 psyVeins(vec3 p, float u, float ao) {
    float ph = TAU * u;
    vec3 w = vec3(p.x * 1.55, p.y * 1.55, p.z * 2.0 * KZ) + vec3(0.0, 0.0, -ph * 2.0);
    w += 0.64 * sin(w.yzx * 2.0 + vec3(ph, -ph * 2.0, ph * 3.0));
    w += 0.36 * cos(w.zxy * 3.0 - vec3(ph * 2.0, ph, -ph * 3.0));
    float field = sin(w.x * 2.0) + cos(w.y * 2.0) + sin(w.z * 2.0);
    float phase = field * 0.30 + p.z * (KZ / TAU) * 2.0 - u * 2.0 + (1.0 - ao) * 0.60;

    vec3 pal = iqPalette(
        phase,
        vec3(0.16, 0.46, 0.34),
        vec3(0.48, 0.60, 0.54),
        vec3(1.0, 1.0, 1.0),
        vec3(0.22, 0.04, 0.58)
    );
    float vein = pow(clamp(sin(phase * TAU * 2.0) * 0.5 + 0.5, 0.0, 1.0), 5.0);
    float cyanSpark = pow(clamp(cos(phase * TAU * 2.0 + 1.1) * 0.5 + 0.5, 0.0, 1.0), 7.0);
    float violetHit = pow(clamp(sin(phase * TAU - 1.8) * 0.5 + 0.5, 0.0, 1.0), 9.0);
    vec3 outCol = pal * 0.14;
    outCol += vec3(1.25, 2.45, 0.12) * vein * 1.12;
    outCol += vec3(0.08, 1.25, 2.75) * cyanSpark * 0.85;
    outCol += vec3(0.84, 0.18, 2.25) * violetHit * 0.68;
    return outCol;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float cz = Z_TILE * u;
    vec3 ro = vec3(0.05 * sin(ph), 0.05 * cos(ph), cz);
    vec3 ta = vec3(0.10 * sin(ph * 2.0), 0.10 * cos(ph), cz + 3.2);
    mat3 cam = lookAt(ro, ta, ph * 1.0 * 0.0 + 0.16 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.20));

    vec3 col = vec3(0.001, 0.010, 0.014);
    float d = march(ro, rd, u);
    if (d > 0.0) {
        vec3 p = ro + rd * d;
        vec3 n = calcNormal(p, u);
        vec3 v = -rd;
        float NoV = max(dot(n, v), 0.001);
        float ao = calcAO(p, n, u);

        vec3 vein = psyVeins(p, u, ao);
        vec3 albedo = mix(vec3(0.001, 0.009, 0.011), vein, 0.50);

        vec3 Lkey  = normalize(vec3(0.55 * cos(ph), 0.78, -0.45));
        vec3 Lblue = normalize(vec3(-0.72, -0.35, 0.58));
        col = pbrMultiScatter(n, v, Lkey, vec3(1.05, 2.15, 0.36), albedo, 0.58, 0.085, 1.0);
        col += pbrMultiScatter(n, v, Lblue, vec3(0.20, 0.88, 2.45), albedo, 0.68, 0.10, 1.0);

        float fres = 0.05 + 0.95 * pow(max(1.0 - NoV, 0.0001), 3.0);
        vec3 film = thinFilmIridescence(NoV, 380.0 + 230.0 * sin(p.z * 3.0 * KZ - ph * 2.0), 1.56);
        vec3 rDir = reflect(rd, n);
        float rHit = marchRefl(p + n * 0.016, rDir, u);
        vec3 reflCol = mix(vec3(0.003, 0.028, 0.092), vec3(0.48, 1.25, 0.14), 0.5 + 0.5 * rDir.y);
        if (rHit > 0.0) {
            vec3 rp = p + n * 0.016 + rDir * rHit;
            reflCol = psyVeins(rp, u, ao) * exp(-rHit * 0.28) * 1.22;
        }
        col = mix(col, reflCol * mix(vec3(1.0), film * 1.40, 0.68), fres * 0.78);

        vec3 disp = vec3(
            sin(p.z * 4.0 * KZ - ph * 3.0 + NoV * 5.6) * 0.5 + 0.5,
            sin(p.z * 4.0 * KZ - ph * 3.0 + NoV * 5.6 + 2.09) * 0.5 + 0.5,
            sin(p.z * 4.0 * KZ - ph * 3.0 + NoV * 5.6 + 4.18) * 0.5 + 0.5
        );
        col += disp * vec3(0.48, 1.12, 1.22) * fres * (0.30 + 0.78 * (1.0 - ao));

        float seam = pow(clamp(1.0 - ao, 0.0, 1.0), 2.1);
        float pulse = 0.62 + 0.38 * sin(p.z * 4.0 * KZ - ph * 4.0);
        col += mix(vec3(1.25, 2.75, 0.12), vec3(0.14, 1.25, 2.95), 0.5 + 0.5 * sin(p.z * 2.0 * KZ + ph)) * seam * pulse * 1.55;
        col += vein * 0.22 * (0.25 + 0.75 * ao);
        col *= (0.14 + 0.86 * ao);

        vec3 fogCol = mix(vec3(0.001, 0.010, 0.016), vec3(0.003, 0.024, 0.068), smoothstep(-0.35, 0.35, uv.x));
        col = mix(fogCol, col, exp(-d * d * 0.030));
    }

    float cr = length(uv);
    float ang = atan(uv.y, uv.x);
    float mandala = 0.5 + 0.5 * sin(ang * 6.0 - ph * 2.0 + cr * 14.0);
    // Smooth core aperture so the center reads as infinite depth rather than a hard pinwheel apex
    float iris = smoothstep(0.012, 0.085, cr);
    vec3 coreCol = iqPalette(u * 2.0 - cr * 0.55 + mandala * 0.18, vec3(0.18, 0.44, 0.32), vec3(0.46, 0.52, 0.50), vec3(1.0), vec3(0.18, 0.02, 0.56));
    col += coreCol * exp(-cr * 4.2) * (0.28 + 0.36 * mandala * iris);
    col += vec3(0.16, 1.35, 2.45) * exp(-cr * 18.0) * 0.32;
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.58, 0.28);
    col *= mix(0.36, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 4. COBALT CREST — Porcelain Ice (Underground Cryo-Brutalist Hall — Volumetric Cobalt Lasers & Ice Haze)
WORLDS["cobaltcrest"] = {
    "bloom": 0.34,
    "threshold": 0.78,
    "shutter_samples": 1,
    "raymarch": (96, 24, 5, 28.0),
    "body": r"""
const float BAY_L = 3.2;
const float Z_TILE = 4.0 * BAY_L;
const float KZ = TAU / Z_TILE;

float sdBoxC(vec3 p, vec3 b) {
    vec3 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0);
}

// Underground brutalist porcelain-concrete warehouse hall with clean angled monolith fins,
// recessed vertical cryo-white/cobalt LED slits, and thick overhead structural trusses.
// Zero hero objects, zero rings, zero mandalas, zero clipping intersections!
float mapCryoHall(vec3 p, float u, out int matId, out float slitEnergy) {
    float ph = TAU * u;
    float z = gmod(p.z, Z_TILE);
    float bayId = floor(z / BAY_L);
    float zc = gmod(z, BAY_L) - BAY_L * 0.5;
    float ax = abs(p.x);

    float dFloor = p.y + 1.06;
    float dCeil  = 1.42 - p.y;
    float dWall  = 2.65 - ax;
    float dShell = min(min(dFloor, dCeil), dWall);

    // Clean angled monolithic porcelain-white concrete baffles flanking both walls
    vec3 qb = vec3(ax - 1.98, p.y - 0.14, zc);
    qb.xy *= rot(0.14);
    float dBaffle = sdBoxC(qb, vec3(0.20, 1.38, 0.42)) - 0.024;

    // Deep overhead brutalist ceiling cross-beam aligned to every bay
    float dBeam = sdBoxC(vec3(p.x, p.y - 1.24, zc), vec3(2.85, 0.18, 0.28)) - 0.018;

    // Recessed acoustic wall ribs cleanly behind baffles (half-bay offset, zero overlap!)
    float zcMid = gmod(z + BAY_L * 0.5, BAY_L) - BAY_L * 0.5;
    float dWallRib = sdBoxC(vec3(ax - 2.46, p.y - 0.12, zcMid), vec3(0.16, 1.28, 0.14)) - 0.014;

    // Razor-sharp recessed cold-white/cobalt LED vertical slit tucked beside each baffle
    vec3 ql = vec3(ax - 1.72, p.y - 0.08, zc + 0.46);
    ql.xy *= rot(0.14);
    float dSlitV = sdBoxC(ql, vec3(0.026, 1.06, 0.026));

    // Recessed overhead horizontal strobe bar
    float dSlitH = sdBoxC(vec3(p.x, p.y - 1.05, zc - 0.34), vec3(1.56, 0.020, 0.026));

    // Subtle icy-blue floor-edge guide strip running beside wall gutters
    float dSlitG = sdBoxC(vec3(ax - 2.26, p.y + 0.94, zcMid), vec3(0.022, 0.026, 0.95));
    float dSlit = min(dSlitV, dSlitH);

    // Exact 4-bay traveling techno sub-bass light wave (exact periodic over Z_TILE -> 0.000 wrap!)
    float waveA = 0.5 + 0.5 * sin(z * KZ * 2.0 - ph * 4.0);
    float waveB = 0.5 + 0.5 * sin(bayId * (TAU / 4.0) - ph * 2.0);
    slitEnergy = 0.34 + 1.50 * pow(waveA, 3.0) + 0.80 * pow(waveB, 2.0);

    float dSolid = min(dShell, min(min(dBaffle, dBeam), dWallRib));
    if (dSlit < dSolid && dSlit < dSlitG) { matId = 3; return dSlit; }
    if (dSlitG < dSolid) { matId = 5; return dSlitG; }
    matId = (dFloor < min(dCeil, min(dWall, min(min(dBaffle, dBeam), dWallRib)))) ? 4 : 1;
    return dSolid;
}

float mapScene(vec3 p, float u) {
    int m; float se;
    return mapCryoHall(p, u, m, se);
}

// Smooth exact-periodic cryo dry-ice haze density
float cryoFogDensity(vec3 p, float u) {
    float ph = TAU * u;
    float z = gmod(p.z, Z_TILE);
    float f1 = pfbm2(vec2(p.x * 0.42 + 0.16 * cos(ph), z * (4.0 / Z_TILE) - u * 4.0), vec2(4.0, 4.0));
    float f2 = pfbm2(vec2(p.y * 0.52 - 0.14 * sin(ph), z * (4.0 / Z_TILE) + u * 4.0), vec2(4.0, 4.0));
    float lowLayer = exp(-max(p.y + 0.90, 0.0) * 1.18);
    return (0.14 + 0.86 * f1 * f2) * (0.38 + 0.92 * lowLayer);
}

// Silky 32-step volumetric laser planes & sub-bass cryo curtains (IGN jitter -> zero grain!)
vec3 evalCryoVolumetrics(vec3 ro, vec3 rd, float maxD, float u) {
    float ph = TAU * u;
    vec3 acc = vec3(0.0);
    float dMax = min(maxD, 22.0);
    float stepD = dMax / 32.0;
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = 0.25 + stepD * ign;
    float trans = 1.0;

    for (int i = 0; i < 32; i++) {
        vec3 p = ro + rd * t;
        float fog = cryoFogDensity(p, u);
        float zPh = gmod(p.z, Z_TILE) * KZ;

        // Crisp sweeping diagonal electric-cobalt & ice-white laser curtains
        float fan1 = abs(p.x - (0.86 * sin(ph * 2.0 + zPh) + (p.y - 0.96) * (0.62 * sin(ph))));
        float sheet1 = exp(-fan1 * fan1 * 26.0) * (0.35 + 0.65 * pow(max(sin(zPh * 2.0 - ph * 4.0), 0.0), 2.0));

        float fan2 = abs(p.x + (0.76 * cos(ph + zPh * 2.0) + (p.y - 0.92) * (-0.50 * cos(ph * 2.0))));
        float sheet2 = exp(-fan2 * fan2 * 34.0) * (0.30 + 0.70 * pow(max(cos(zPh * 2.0 - ph * 3.0), 0.0), 2.0));

        // Travelling overhead LED bay glow spilling cleanly down through haze
        float zc = gmod(p.z, BAY_L) - BAY_L * 0.5;
        float bayGlow = exp(-pow(zc + 0.34, 2.0) * 3.6) * exp(-max(1.05 - p.y, 0.0) * 1.65);
        float bayPulse = 0.20 + 1.30 * pow(0.5 + 0.5 * sin(zPh * 2.0 - ph * 4.0), 4.0);

        vec3 beamCol = vec3(0.08, 0.54, 1.95) * sheet1 * 1.15
                     + vec3(0.88, 1.32, 2.05) * sheet2 * 0.85
                     + mix(vec3(0.06, 0.34, 1.12), vec3(0.72, 0.88, 1.18), bayPulse * 0.50) * bayGlow * bayPulse * 0.56;

        float ext = fog * 0.082 * stepD;
        acc += trans * beamCol * fog * stepD * 0.28;
        trans *= exp(-ext);
        t += stepD;
    }
    return acc;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float cz = Z_TILE * u;
    vec3 ro = vec3(0.28 * sin(ph) + 0.22, -0.18 + 0.08 * cos(ph * 2.0), cz);
    vec3 ta = vec3(-0.34 + 0.16 * sin(ph + 0.8), 0.08 + 0.06 * cos(ph), cz + 6.8);
    mat3 cam = lookAt(ro, ta, 0.028 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.32));

    vec3 fogBase = vec3(0.004, 0.016, 0.052);
    vec3 col = fogBase;
    float d = march(ro, rd, u);
    int matId = 0; float slitE = 0.0;
    // Analytic infinite floor plane fallback -> ZERO square horizon cutoff ever!
    if (d < 0.0 && rd.y < -0.002) {
        float dPlane = (-1.06 - ro.y) / rd.y;
        if (dPlane > 0.0) { d = dPlane; matId = 4; }
    }
    float volMax = (d > 0.0) ? d : 22.0;

    if (d > 0.0) {
        vec3 p = ro + rd * d;
        float zMod = gmod(p.z, Z_TILE);
        vec3 n = vec3(0.0, 1.0, 0.0);
        if (matId == 0) {
            mapCryoHall(p, u, matId, slitE);
            n = calcNormal(p, u);
        }
        vec3 v = -rd;
        float NoV = max(dot(n, v), 0.001);
        float ao = (d < 20.0) ? calcAO(p, n, u) : 1.0;

        float zPulse = 0.32 + 1.35 * pow(0.5 + 0.5 * sin(zMod * KZ * 2.0 - ph * 4.0), 3.0);
        vec3 Lkey = normalize(vec3(0.45 * sin(ph), 0.85, -0.25));
        vec3 Lrim = normalize(vec3(-0.65, 0.15, 0.74));

        if (matId == 3) {
            col = mix(vec3(0.22, 0.90, 2.90), vec3(2.90, 3.20, 3.70), smoothstep(0.6, 1.9, slitE)) * (0.95 + 0.62 * slitE);

        } else if (matId == 5) {
            col = vec3(0.18, 1.05, 2.65) * (0.75 + 0.55 * (0.5 + 0.5 * cos(zMod * KZ * 2.0 + ph * 3.0)));

        } else if (matId == 4) {
            // Sleek wet dark-slate industrial concrete floor with smooth soft puddle reflections
            float puddle = pfbm2(vec2(p.x * 0.85, zMod * (4.0 / Z_TILE)), vec2(8.0, 4.0));
            float rough = mix(0.10, 0.36, smoothstep(0.25, 0.75, puddle));
            vec3 floorCol = vec3(0.006, 0.014, 0.034);
            col = pbrMultiScatter(n, v, Lkey, vec3(0.75, 1.15, 1.95) * zPulse, floorCol, 0.22, rough, 0.82);
            col += pbrMultiScatter(n, v, Lrim, vec3(0.16, 0.68, 1.75), floorCol, 0.20, rough, 0.78);

            // Smooth soft reflection of the light curtains & nearby LED slits (no binary cutoff edge!)
            float rZ = gmod(p.z, Z_TILE) * KZ;
            float m1 = exp(-pow(p.x - 0.86 * sin(ph * 2.0 + rZ), 2.0) * 6.5);
            float m2 = exp(-pow(p.x + 0.76 * cos(ph + rZ * 2.0), 2.0) * 8.0);
            float rZc = gmod(p.z, BAY_L) - BAY_L * 0.5;
            float mBar = exp(-pow(rZc + 0.34, 2.0) * 6.0) * smoothstep(2.1, 0.5, abs(p.x));
            vec3 reflCol = vec3(0.006, 0.020, 0.062)
                         + vec3(0.16, 0.78, 2.15) * m1 * 0.55
                         + vec3(0.65, 1.05, 1.65) * m2 * 0.38
                         + vec3(0.24, 0.72, 1.85) * mBar * zPulse * 0.42;
            float fres = mix(0.14, 0.78, pow(1.0 - NoV, 2.8)) * (1.0 - rough * 1.15);
            col = mix(col, reflCol, clamp(fres, 0.0, 0.76));
            col *= (0.30 + 0.70 * ao);

        } else {
            // Raw vitrified porcelain-white brutalist concrete baffles w/ subtle vertical formwork grain
            float form = pfbm2(vec2(p.y * 2.6 + p.x * 1.2, zMod * (8.0 / Z_TILE)), vec2(12.0, 8.0));
            float fine = pnoise2(vec2(p.y * 24.0, zMod * (32.0 / Z_TILE)), vec2(24.0, 32.0));
            vec3 wallCol = mix(vec3(0.12, 0.19, 0.30), vec3(0.72, 0.82, 0.94), smoothstep(0.20, 0.80, form * 0.72 + fine * 0.28));
            float rough = mix(0.22, 0.56, form);
            col = pbrMultiScatter(n, v, Lkey, vec3(1.15, 1.38, 1.72) * (0.42 + 0.88 * zPulse), wallCol, 0.06, rough, 0.45);
            col += pbrMultiScatter(n, v, Lrim, vec3(0.14, 0.72, 1.92), wallCol, 0.08, rough, 0.32);
            col += vec3(0.24, 0.76, 1.85) * pow(1.0 - NoV, 3.2) * (1.0 - ao) * 0.65;
            col *= (0.12 + 0.88 * ao);
        }

        // Smooth exponential atmospheric haze dissolve into deep midnight cobalt
        float fog = 1.0 - exp(-d * d * 0.0115);
        col = mix(col, fogBase, fog);
    }

    col += evalCryoVolumetrics(ro, rd, volMax, u);

    // Subtle crisp anamorphic horizontal cryo lens flare
    float flare = exp(-abs(uv.y - 0.03 * sin(ph)) * 20.0) * exp(-abs(uv.x) * 1.9);
    col += vec3(0.12, 0.50, 1.45) * flare * (0.14 + 0.18 * pow(0.5 + 0.5 * sin(ph * 4.0), 3.0));

    // Calm dark midnight-sapphire pocket behind top-centre 09:41 clock numerals
    vec2 cu = (uv - vec2(0.0, 0.30)) / vec2(0.56, 0.26);
    col *= mix(0.32, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 5. PLAYA NOIR — Ember Noir Obsidian Volcanic Tide (fast periodic caldera smoke!)
WORLDS["playanoir"] = {
    "bloom": 0.30,
    "threshold": 0.88,
    "shutter_samples": 1,
    "body": r"""
float beachHeight(vec2 p) {
    return -0.34 - 0.055 * p.y + 0.028 * sin(p.y * 4.4 + 0.75 * sin(p.x * 1.6)) + 0.11 * pfbm2(p * 0.42, vec2(8.0));
}

float waterPlane(vec2 p, float u) {
    float ph = TAU * u;
    float surge = 0.16 * sin(ph * 2.0) + 0.06 * sin(ph * 3.0 + 0.8);
    float chop = 0.024 * sin(p.y * 3.0 - ph * 4.0 + 0.6 * cos(p.x * 2.1 + ph * 2.0))
               + 0.012 * sin(p.x * 4.8 + p.y * 2.2 + ph * 5.0);
    return -0.25 + surge * 0.42 + chop;
}

vec3 calderaSky(vec3 rd, vec3 glowDir, float u) {
    float ph = TAU * u;
    float y = max(rd.y, 0.0);
    vec3 col = mix(vec3(0.014, 0.002, 0.002), vec3(0.0008, 0.0008, 0.0012), smoothstep(0.0, 0.18, y));
    float caldera = pow(max(dot(rd, glowDir), 0.0), 14.0);
    col += mix(vec3(1.25, 0.10, 0.02), vec3(3.6, 0.96, 0.08), caldera * 0.80)
         * exp(-abs(rd.y - 0.008) * 34.0) * (0.25 + 0.98 * caldera);
    vec2 sp = vec2(rd.x * 3.0 + 0.4 * cos(ph), rd.y * 4.6 + 0.35 * sin(ph));
    float smoke = pfbm2(sp, vec2(8.0));
    col += vec3(0.18, 0.022, 0.009) * smoke * smoothstep(0.24, 0.0, rd.y) * (0.22 + caldera);
    return col;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec3 ro = vec3(0.26 * sin(ph), 0.62 + 0.04 * cos(ph * 2.0), -3.2);
    vec3 ta = vec3(0.12 * sin(ph), 0.02, 5.5);
    mat3 cam = lookAt(ro, ta, 0.018 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.38));
    vec3 glowDir = normalize(vec3(0.18 + 0.14 * sin(ph), 0.022, 0.98));

    vec3 col = calderaSky(rd, glowDir, u);
    if (rd.y < 0.08) {
        float d = 0.5;
        float hit = 0.0;
        int isWater = 0;
        for (int i = 0; i < 64; i++) {
            vec3 p = ro + rd * d;
            float hb = beachHeight(p.xz);
            float hw = waterPlane(p.xz, u);
            float h = max(hb, hw);
            if (p.y - h < 0.010 * (1.0 + d * 0.03)) {
                hit = 1.0; isWater = (hw >= hb) ? 1 : 0; break;
            }
            d += max((p.y - h) * 0.48, 0.045 + d * 0.015);
            if (d > 42.0) break;
        }
        if (hit > 0.5) {
            vec3 p = ro + rd * d;
            float e = 0.022 + d * 0.005;
            vec3 n; float rough; vec3 albedo; float coat;
            if (isWater == 1) {
                float h0 = waterPlane(p.xz, u);
                n = normalize(vec3(h0 - waterPlane(p.xz + vec2(e, 0.0), u), e * 1.55, h0 - waterPlane(p.xz + vec2(0.0, e), u)));
                rough = 0.030; albedo = vec3(0.001, 0.001, 0.002); coat = 1.0;
            } else {
                float h0 = beachHeight(p.xz);
                n = normalize(vec3(h0 - beachHeight(p.xz + vec2(e, 0.0)), e * 1.25, h0 - beachHeight(p.xz + vec2(0.0, e))));
                float spark = hash21(floor(p.xz * 82.0));
                rough = mix(0.24, 0.046, smoothstep(0.02, -0.32, p.y));
                albedo = vec3(0.002, 0.002, 0.003) + vec3(0.10, 0.030, 0.010) * step(0.968, spark);
                coat = smoothstep(0.05, -0.28, p.y) * 0.96;
            }
            vec3 v = -rd;
            float NoV = max(dot(n, v), 0.001);
            vec3 film = thinFilmIridescence(NoV, 390.0 + 180.0 * sin(p.x * 1.7 + p.z * 0.9 + ph), 1.44);
            vec3 refl = calderaSky(reflect(rd, n), glowDir, u);
            float f = 0.04 + 0.96 * pow(max(1.0 - NoV, 0.0001), 4.0);
            col = pbrMultiScatter(n, v, glowDir, vec3(3.8, 0.58, 0.12), albedo, 0.30, rough, coat);
            col = mix(col, refl * mix(vec3(1.0), film * 1.38, 0.36), f * (isWater == 1 ? 0.96 : 0.72));
            float gap = abs(beachHeight(p.xz) - waterPlane(p.xz, u));
            float foam = exp(-gap * 48.0) * (0.5 + 0.5 * pnoise2(p.xz * 4.0 + vec2(cos(ph), sin(ph)), vec2(16.0)));
            col += vec3(3.8, 0.78, 0.16) * foam * 0.56;
            col = mix(col, calderaSky(normalize(vec3(rd.x, 0.015, rd.z)), glowDir, u), 1.0 - exp(-d * 0.056));
        }
    }

    // Exact rising ember particles looping seamlessly over 2 vertical tiles!
    vec2 euv = uv * vec2(11.0, 7.0) + vec2(0.18 * sin(ph), -u * 7.0);
    vec2 eid = gmod2(floor(euv), vec2(24.0, 7.0));
    float eh = hash21(eid);
    if (eh > 0.922) {
        vec2 ef = fract(euv) - 0.5 - 0.22 * vec2(sin(ph * 2.0 + eh * 40.0), 0.0);
        float em = exp(-length(ef) * 14.0) * (0.5 + 0.5 * sin(ph * 3.0 + eh * 60.0));
        col += mix(vec3(3.6, 0.48, 0.08), vec3(4.2, 2.0, 0.34), fract(eh * 9.3)) * em * 0.72;
    }
    return col;
}
"""
}

# 6. GILDED EMBER — Molten Gilt Curl-Warped Liquid Gold & Oxblood Lacquer
WORLDS["gildedember"] = {
    "bloom": 0.26,
    "threshold": 0.92,
    "shutter_samples": 1,
    "body": r"""
float silkHeight(vec2 p, float u) {
    float ph = TAU * u;
    vec2 flow = vec2(cos(ph), sin(ph)) * 0.68 + vec2(sin(ph * 2.0), cos(ph * 3.0)) * 0.24;
    vec2 w1 = curl2(p * 0.62 + flow) * 0.36;
    vec2 q = p + w1 + vec2(sin(ph) * 0.42, cos(ph) * 0.22);
    float u1 = q.x * 0.92 + q.y * 0.40;
    float v1 = -q.x * 0.40 + q.y * 0.92;
    float pleats = abs(sin((u1 + 0.24 * sin(v1 * 1.4 - ph * 2.0)) * 2.85 + ph * 3.0));
    return pow(max(pleats, 0.001), 0.56) * 0.44 + 0.08 * sin(v1 * 3.1 - u1 * 1.4 - ph * 2.0);
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec2 p = uv * 1.72;
    float e = 0.0028;
    float h0 = silkHeight(p, u);
    float hx = silkHeight(p + vec2(e, 0.0), u);
    float hy = silkHeight(p + vec2(0.0, e), u);
    vec3 N = normalize(vec3((h0 - hx) / e * 0.58, (h0 - hy) / e * 0.58, 1.0));
    vec3 T = normalize(vec3(0.40, 0.92, 0.0));
    vec3 B = normalize(cross(N, T));
    vec3 V = normalize(vec3(-uv * 0.28, 1.0));

    float sweep = sin(ph) * 0.92;
    vec3 Lgold = normalize(vec3(0.45 + sweep, 0.52 + 0.18 * cos(ph * 2.0), 0.72));
    vec3 Lcrim = normalize(vec3(-0.78, -0.45, 0.38));

    float crest = smoothstep(0.14, 0.44, h0);
    vec3 gold = vec3(1.0, 0.78, 0.22);
    vec3 oxblood = vec3(0.055, 0.003, 0.003);
    vec3 albedo = mix(oxblood, gold, crest * 0.88);
    float metallic = mix(0.28, 0.98, crest);

    vec3 col = pbrMultiScatter(N, V, Lgold, vec3(3.6, 2.68, 1.20), albedo, metallic, 0.10, 1.0);
    col += ggxAniso(N, T, B, V, Lgold, vec3(3.3, 2.3, 0.86), gold, 0.045, 0.34) * crest;
    col += pbrMultiScatter(N, V, Lcrim, vec3(3.5, 0.18, 0.12), mix(oxblood, vec3(0.88, 0.12, 0.06), 0.36), 0.60, 0.14, 1.0);

    vec3 R = reflect(-V, N);
    float rib1 = exp(-pow(R.x - sweep * 0.55 - 0.18, 2.0) * 32.0);
    float rib2 = exp(-pow(R.y + 0.22 - 0.18 * cos(ph * 2.0), 2.0) * 44.0);
    col += vec3(3.1, 2.18, 0.78) * rib1 * crest * 1.02;
    col += vec3(2.3, 0.18, 0.10) * rib2 * (1.0 - crest * 0.5) * 0.82;
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.56, 0.26);
    col *= mix(0.70, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 7. QUICKSILVER — Liquid Chrome Brushed-Titanium Louvers (exact 4-fin glide!)
WORLDS["quicksilver"] = {
    "bloom": 0.22,
    "threshold": 0.98,
    "shutter_samples": 2,
    "body": r"""
float finProfile(vec2 p, float u, out float finId, out float edge) {
    float ph = TAU * u;
    float bend = 0.26 * sin(p.y * 1.45 - ph * 2.0) + 0.14 * sin(p.x * 0.95 + ph);
    // Exact 4-fin continuous glide per loop -> 0.00 seam!
    float coord = (p.x * 0.88 - p.y * 0.46) * 4.4 + bend * 2.2 - u * 4.0;
    finId = floor(coord);
    float v = fract(coord) - 0.5;
    float wave = 0.5 + 0.5 * sin(finId * (TAU / 4.0) - ph * 3.0);
    float prof = smoothstep(-0.48, -0.18, v) * (1.0 - smoothstep(0.18, 0.48, v));
    edge = smoothstep(0.32, 0.47, abs(v));
    return prof * (0.28 + 0.12 * wave) + 0.03 * cos(v * PI * 2.0);
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec2 p = uv * 1.42;
    float id0, edge0, id1, e1, id2, e2;
    float e = 0.0035;
    float h0 = finProfile(p, u, id0, edge0);
    float hx = finProfile(p + vec2(e, 0.0), u, id1, e1);
    float hy = finProfile(p + vec2(0.0, e), u, id2, e2);

    vec3 N = normalize(vec3((h0 - hx) / e * 0.52, (h0 - hy) / e * 0.52, 1.0));
    vec3 T = normalize(vec3(0.46, 0.88, 0.0));
    vec3 B = normalize(cross(N, T));
    vec3 V = normalize(vec3(-uv * 0.28, 1.0));

    float brush = vnoise2(vec2(dot(p, T.xy) * 18.0, dot(p, B.xy) * 260.0));
    float rough = mix(0.15, 0.26, brush);
    vec3 silver = mix(vec3(0.24, 0.27, 0.34), vec3(0.84, 0.88, 0.94), smoothstep(0.0, 0.35, h0));
    float cavity = smoothstep(0.02, 0.22, h0);
    vec3 albedo = mix(vec3(0.006, 0.008, 0.012), silver, cavity);

    float sweepX = sin(ph * 2.0) * 1.35;
    vec3 Lsweep = normalize(vec3(sweepX - uv.x * 0.9, 0.38 + 0.16 * cos(ph), 0.65));
    vec3 Lcool = normalize(vec3(-0.75, 0.55, 0.55));
    vec3 Lwarm = normalize(vec3(0.85, -0.45, 0.35));

    vec3 col = pbrMultiScatter(N, V, Lsweep, vec3(3.3, 3.45, 3.75), albedo, 0.96, rough, 0.40);
    col += ggxAniso(N, T, B, V, Lsweep, vec3(3.0, 3.2, 3.7), silver, 0.080, 0.40) * cavity;
    col += pbrMultiScatter(N, V, Lcool, vec3(0.46, 0.76, 1.40), albedo, 0.92, rough + 0.05, 0.25);
    col += pbrMultiScatter(N, V, Lwarm, vec3(0.38, 0.40, 0.48), albedo, 0.90, rough + 0.08, 0.0);

    float glint = exp(-pow(uv.x - sweepX * 0.68, 2.0) * 6.0);
    col += vec3(1.38, 1.68, 2.35) * edge0 * (0.24 + 1.65 * glint) * cavity * 0.82;
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.58, 0.26);
    col *= mix(0.64, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 8. BRONZE PATINA — Relic Bronze (Underground Foundry Hall — Volumetric Amber Beams & Verdigris Steel)
WORLDS["bronzepatina"] = {
    "bloom": 0.34,
    "threshold": 0.78,
    "shutter_samples": 1,
    "raymarch": (96, 24, 5, 28.0),
    "body": r"""
const float BAY_B = 3.2;
const float Z_TILE = 4.0 * BAY_B;
const float KZ = TAU / Z_TILE;

float sdBoxB(vec3 p, vec3 b) {
    vec3 q = abs(p) - b;
    return length(max(q, 0.0)) + min(max(q.x, max(q.y, q.z)), 0.0);
}

// Underground industrial foundry hall — brutalist cast-bronze H-beam columns, heavy steel ceiling
// trusses, oxidized verdigris slit leaks, and molten-amber horizontal sodium strobe bars.
// Exact modulo wrapping guarantees pre_wrap_mae ≈ 0.000!
float mapFoundry(vec3 p, float u, out int matId, out float strobeE) {
    float ph = TAU * u;
    float z = gmod(p.z, Z_TILE);
    float bayId = floor(z / BAY_B);
    float zc = gmod(z, BAY_B) - BAY_B * 0.5;
    float ax = abs(p.x);

    float dFloor = p.y + 1.06;
    float dCeil  = 1.44 - p.y;
    float dWall  = 2.65 - ax;
    float dShell = min(min(dFloor, dCeil), dWall);

    float dColWeb = sdBoxB(vec3(ax - 2.02, p.y - 0.18, zc), vec3(0.32, 1.42, 0.18));
    float dColFlange = sdBoxB(vec3(ax - 1.70, p.y - 0.18, zc), vec3(0.08, 1.42, 0.30));
    float dCol = min(dColWeb, dColFlange) - 0.018;

    float dGirder = sdBoxB(vec3(p.x, p.y - 1.24, zc), vec3(2.80, 0.20, 0.22)) - 0.016;

    float zcLouv = gmod(z, BAY_B * 0.25) - BAY_B * 0.125;
    float dLouv = sdBoxB(vec3(ax - 2.46, p.y - 0.12, zcLouv), vec3(0.16, 1.24, 0.07)) - 0.008;

    float dAmberBar = sdBoxB(vec3(ax - 1.88, p.y - 0.06, zc + 0.34), vec3(0.026, 1.06, 0.028));
    float dJadeBar = sdBoxB(vec3(ax - 2.18, p.y + 0.90, zc), vec3(0.030, 0.030, 0.96));
    float dCeilAmber = sdBoxB(vec3(p.x, p.y - 1.04, zc - 0.36), vec3(1.42, 0.022, 0.028));

    float waveA = 0.5 + 0.5 * sin(z * KZ * 2.0 - ph * 4.0);
    float waveB = 0.5 + 0.5 * sin(bayId * (TAU / 4.0) + ph * 2.0);
    strobeE = 0.32 + 1.50 * pow(waveA, 3.0) + 0.78 * pow(waveB, 2.0);

    float dSolid = min(dShell, min(min(dCol, dGirder), dLouv));
    if (dAmberBar < dSolid && dAmberBar < dJadeBar && dAmberBar < dCeilAmber) { matId = 3; return dAmberBar; }
    if (dCeilAmber < dSolid && dCeilAmber < dJadeBar) { matId = 3; return dCeilAmber; }
    if (dJadeBar < dSolid) { matId = 5; return dJadeBar; }
    matId = (dFloor < min(dCeil, min(dWall, min(min(dCol, dGirder), dLouv)))) ? 4 : 1;
    return dSolid;
}

float mapScene(vec3 p, float u) {
    int m; float se;
    return mapFoundry(p, u, m, se);
}

float smokeDensity(vec3 p, float u) {
    float ph = TAU * u;
    float z = gmod(p.z, Z_TILE);
    float f1 = pfbm2(vec2(p.x * 0.42 - 0.18 * sin(ph), z * (4.0 / Z_TILE) - u * 4.0), vec2(4.0, 4.0));
    float f2 = pfbm2(vec2(p.y * 0.52 + 0.14 * cos(ph), z * (4.0 / Z_TILE) + u * 4.0), vec2(4.0, 4.0));
    float lowPool = exp(-max(p.y + 0.92, 0.0) * 1.15);
    return (0.14 + 0.86 * f1 * f2) * (0.36 + 0.92 * lowPool);
}

// Silky 32-step volumetric sodium-amber & verdigris smoke shafts (IGN jitter -> zero grain!)
vec3 evalFoundryVolumetrics(vec3 ro, vec3 rd, float maxD, float u) {
    float ph = TAU * u;
    vec3 acc = vec3(0.0);
    float dMax = min(maxD, 22.0);
    float stepD = dMax / 32.0;
    float ign = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float t = 0.25 + stepD * ign;
    float trans = 1.0;

    for (int i = 0; i < 32; i++) {
        vec3 p = ro + rd * t;
        float fog = smokeDensity(p, u);
        float zPh = gmod(p.z, Z_TILE) * KZ;

        float b1 = abs(p.x - (0.92 * sin(ph + zPh) + (p.y - 1.02) * (0.62 * cos(ph))));
        float shaft1 = exp(-b1 * b1 * 24.0) * (0.35 + 0.65 * pow(max(sin(zPh * 2.0 - ph * 4.0), 0.0), 2.0));

        float b2 = abs(p.x + (0.82 * cos(ph * 2.0 + zPh) + (p.y - 0.88) * (-0.48 * sin(ph))));
        float shaft2 = exp(-b2 * b2 * 32.0) * (0.28 + 0.72 * pow(max(cos(zPh * 2.0 - ph * 3.0), 0.0), 2.0));

        float zc = gmod(p.z, BAY_B) - BAY_B * 0.5;
        float bayGlow = exp(-pow(zc - 0.36, 2.0) * 3.8) * exp(-max(1.04 - p.y, 0.0) * 1.65);
        float bayPulse = 0.20 + 1.35 * pow(0.5 + 0.5 * sin(zPh * 2.0 - ph * 4.0), 4.0);

        float gutterMist = exp(-pow(abs(p.x) - 2.15, 2.0) * 3.4) * exp(-max(p.y + 0.85, 0.0) * 2.2);

        vec3 beamCol = vec3(2.35, 1.18, 0.20) * shaft1 * 1.02
                     + vec3(0.16, 1.42, 1.06) * shaft2 * 0.98
                     + vec3(1.95, 0.96, 0.16) * bayGlow * bayPulse * 0.48
                     + vec3(0.10, 0.82, 0.62) * gutterMist * 0.72;

        float ext = fog * 0.095 * stepD;
        acc += trans * beamCol * fog * stepD * 0.25;
        trans *= exp(-ext);
        t += stepD;
    }
    return acc;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float cz = Z_TILE * u;
    vec3 ro = vec3(-0.30 * cos(ph) - 0.24, -0.16 + 0.09 * sin(ph * 2.0), cz);
    vec3 ta = vec3(0.32 + 0.18 * cos(ph + 0.7), 0.08 + 0.05 * sin(ph), cz + 6.8);
    mat3 cam = lookAt(ro, ta, -0.026 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.32));

    vec3 fogBase = vec3(0.008, 0.007, 0.005);
    vec3 col = fogBase;
    float d = march(ro, rd, u);
    int matId = 0; float strobeE = 0.0;
    // Analytic infinite floor fallback -> ZERO square horizon cutoff ever!
    if (d < 0.0 && rd.y < -0.002) {
        float dPlane = (-1.06 - ro.y) / rd.y;
        if (dPlane > 0.0) { d = dPlane; matId = 4; }
    }
    float volMax = (d > 0.0) ? d : 22.0;

    if (d > 0.0) {
        vec3 p = ro + rd * d;
        float zMod = gmod(p.z, Z_TILE);
        vec3 n = vec3(0.0, 1.0, 0.0);
        if (matId == 0) {
            mapFoundry(p, u, matId, strobeE);
            n = calcNormal(p, u);
        }
        vec3 v = -rd;
        float NoV = max(dot(n, v), 0.001);
        float ao = (d < 20.0) ? calcAO(p, n, u) : 1.0;

        float zPulse = 0.34 + 1.35 * pow(0.5 + 0.5 * sin(zMod * KZ * 2.0 - ph * 4.0), 3.0);
        vec3 Lgold = normalize(vec3(0.52 * cos(ph), 0.82, -0.24));
        vec3 Ljade = normalize(vec3(-0.68, 0.16, 0.72));

        if (matId == 3) {
            col = vec3(3.85, 2.05, 0.36) * (0.95 + 0.70 * strobeE);

        } else if (matId == 5) {
            col = vec3(0.24, 2.35, 1.75) * (0.80 + 0.62 * (0.5 + 0.5 * cos(zMod * KZ * 2.0 + ph * 3.0)));

        } else if (matId == 4) {
            // Wet dark-oil concrete floor w/ smooth reflected amber & jade light ribbons
            float slick = pfbm2(vec2(p.x * 0.9, zMod * (4.0 / Z_TILE)), vec2(8.0, 4.0));
            float rough = mix(0.10, 0.36, smoothstep(0.25, 0.75, slick));
            vec3 floorBase = vec3(0.010, 0.008, 0.006);
            col = pbrMultiScatter(n, v, Lgold, vec3(1.55, 0.90, 0.28) * zPulse, floorBase, 0.28, rough, 0.85);
            col += pbrMultiScatter(n, v, Ljade, vec3(0.14, 0.72, 0.56), floorBase, 0.24, rough, 0.78);

            float rZ = zMod * KZ;
            float m1 = exp(-pow(p.x - 0.92 * sin(ph + rZ), 2.0) * 6.5);
            float m2 = exp(-pow(p.x + 0.82 * cos(ph * 2.0 + rZ), 2.0) * 8.0);
            float rZc = gmod(zMod, BAY_B) - BAY_B * 0.5;
            float mBar = exp(-pow(rZc - 0.36, 2.0) * 6.0) * smoothstep(2.1, 0.5, abs(p.x));
            float mGut = exp(-pow(abs(p.x) - 2.15, 2.0) * 4.5);
            vec3 reflCol = vec3(0.008, 0.006, 0.004)
                         + vec3(1.85, 0.98, 0.18) * m1 * 0.58
                         + vec3(0.16, 1.15, 0.86) * m2 * 0.42
                         + vec3(1.65, 0.86, 0.16) * mBar * zPulse * 0.44
                         + vec3(0.14, 0.95, 0.72) * mGut * 0.48;
            float fres = mix(0.14, 0.78, pow(1.0 - NoV, 2.8)) * (1.0 - rough * 1.15);
            col = mix(col, reflCol, clamp(fres, 0.0, 0.76));
            col *= (0.28 + 0.72 * ao);

        } else {
            // Weathered dark cast-bronze H-columns w/ machined grain & AO-pooled verdigris crust
            float grain = pfbm2(vec2(p.y * 2.6 + p.x * 1.4, zMod * (8.0 / Z_TILE)), vec2(12.0, 8.0));
            float fine = pnoise2(vec2(p.y * 22.0, zMod * (32.0 / Z_TILE)), vec2(22.0, 32.0));
            float patina = smoothstep(0.48, 0.86, (1.0 - ao) * 1.38 + (grain - 0.52) * 0.48);
            vec3 bronzeMetal = mix(vec3(0.08, 0.048, 0.022), vec3(0.54, 0.32, 0.12), grain * 0.75 + fine * 0.25);
            vec3 verdigris = mix(vec3(0.025, 0.16, 0.12), vec3(0.14, 0.46, 0.36), grain);
            vec3 albedo = mix(bronzeMetal, verdigris, patina * 0.85);
            float metallic = mix(0.92, 0.06, patina);
            float rough = mix(0.24, 0.74, patina);

            vec3 T = normalize(cross(n, vec3(0.0, 0.0, 1.0)) + vec3(1e-4, 0.0, 0.0));
            vec3 B = normalize(cross(n, T));
            col = pbrMultiScatter(n, v, Lgold, vec3(2.25, 1.38, 0.54) * (0.40 + 0.88 * zPulse), albedo, metallic, rough, 0.28);
            col += ggxAniso(n, T, B, v, Lgold, vec3(2.3, 1.38, 0.48), bronzeMetal, 0.075, 0.42) * (1.0 - patina);
            col += pbrMultiScatter(n, v, Ljade, vec3(0.18, 1.02, 0.82), albedo, metallic, rough, 0.15);
            col += vec3(1.85, 1.05, 0.24) * pow(1.0 - NoV, 3.2) * (1.0 - ao) * 0.58;
            col *= (0.12 + 0.88 * ao);
        }

        float fog = 1.0 - exp(-d * d * 0.012);
        col = mix(col, fogBase, fog);
    }

    col += evalFoundryVolumetrics(ro, rd, volMax, u);

    float flare = exp(-abs(uv.y + 0.03 * cos(ph)) * 20.0) * exp(-abs(uv.x) * 1.9);
    col += vec3(1.40, 0.68, 0.12) * flare * (0.14 + 0.20 * pow(0.5 + 0.5 * sin(ph * 4.0), 3.0));

    // Fine rising hot foundry ash/ember sparks (exact periodic vertical loop!)
    vec2 muv = uv * vec2(11.0, 5.0) + vec2(0.18 * sin(ph), -u * 5.0);
    vec2 mid = gmod2(floor(muv), vec2(22.0, 5.0));
    float mh = hash21(mid);
    if (mh > 0.946) {
        vec2 mf = fract(muv) - 0.5 - 0.18 * vec2(cos(ph + mh * 40.0), sin(ph * 2.0 + mh * 24.0));
        float sp = exp(-length(mf) * 16.0) * (0.35 + 0.65 * sin(ph * 2.0 + mh * 60.0));
        col += mix(vec3(3.2, 1.75, 0.36), vec3(0.32, 1.85, 1.40), step(0.80, fract(mh * 13.7))) * sp * 0.44;
    }

    // Calm dark smoked-charcoal pocket behind top-centre 09:41 clock numerals
    vec2 cu = (uv - vec2(0.0, 0.30)) / vec2(0.56, 0.26);
    col *= mix(0.32, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    return col;
}
"""
}

# 9. ASHFALL — Moss & Ash Endless Monsoon Ghats (exact periodic parallax ridges!)
WORLDS["ashfall"] = {
    "bloom": 0.16,
    "threshold": 0.85,
    "shutter_samples": 1,
    "body": r"""
float ridgeCurveP(float x, float seed, float freq) {
    // Base lattice period = 4.0; shifting x*freq by any integer multiple of 4.0 gives EXACT 0.000 wrap!
    float y = 0.0;
    y += 0.50 * (pnoise2(vec2(x * freq + seed, seed * 3.1), vec2(4.0, 32.0)) - 0.5);
    y += 0.24 * (pnoise2(vec2(x * freq * 2.0 + seed * 1.7, seed * 5.2), vec2(8.0, 32.0)) - 0.5);
    y += 0.12 * (pnoise2(vec2(x * freq * 4.0 + seed * 2.9, seed * 7.8), vec2(16.0, 32.0)) - 0.5);
    y += 0.05 * (pnoise2(vec2(x * freq * 8.0 + seed * 4.1, seed * 1.3), vec2(32.0, 32.0)) - 0.5);
    return y;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec3 skyTop = vec3(0.007, 0.014, 0.011);
    vec3 skyMid = vec3(0.032, 0.056, 0.044);
    vec3 skyHor = vec3(0.16, 0.22, 0.175);
    vec3 col = mix(skyHor, skyMid, smoothstep(-0.06, 0.22, uv.y));
    col = mix(col, skyTop, smoothstep(0.16, 0.56, uv.y));

    vec2 sunPos = vec2(0.28 * sin(ph), 0.13 + 0.025 * cos(ph * 2.0));
    float sDist = length(uv - sunPos);
    col += vec3(0.95, 0.98, 0.68) * exp(-sDist * 5.0) * 0.92;
    col += vec3(0.28, 0.44, 0.34) * exp(-sDist * 1.8) * 0.38;
    float shaft = pow(max(sin((uv.x - sunPos.x) * 9.0 + uv.y * 4.5 + ph * 2.0) * 0.5 + 0.5, 0.0), 8.0);
    col += vec3(0.48, 0.60, 0.42) * shaft * exp(-abs(uv.x - sunPos.x) * 1.6) * smoothstep(-0.25, 0.35, uv.y) * 0.30;

    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float depth = fi / 5.0;
        float freq = 1.0 + floor(depth * 2.0);
        // Exact integer cycle counts (1, 1, 2, 2, 3, 4) -> silky foreground parallax + 0.000 seam!
        float cycles = (i <= 1) ? 1.0 : ((i <= 3) ? 2.0 : fi - 1.0);
        float xShift = (cycles * 4.0) / freq;
        float x = uv.x + u * xShift;
        float baseH = 0.11 - depth * 0.46;
        float rh = baseH + ridgeCurveP(x, 2.3 + fi * 4.7, freq) * (0.28 + depth * 0.22);

        float mask = smoothstep(rh + 0.0020, rh - 0.0020, uv.y);
        float rim = exp(-max(rh - uv.y, 0.0) * (20.0 - depth * 7.0));
        float tex = pnoise2(vec2(uv.x * 16.0 + u * cycles * 16.0, uv.y * 26.0), vec2(16.0, 64.0));
        vec3 nearCol = vec3(0.004, 0.008, 0.006) * (0.7 + 0.5 * tex);
        vec3 farCol = vec3(0.068, 0.118, 0.094);
        vec3 mCol = mix(farCol, nearCol, pow(depth, 0.72));
        mCol += mix(vec3(0.46, 0.62, 0.42), vec3(0.22, 0.50, 0.34), depth) * rim * (0.66 - 0.14 * depth);
        col = mix(col, mCol, mask);

        float mistY = rh - 0.07 - 0.025 * depth;
        float mistTex = pfbm2(vec2(uv.x * 2.0 + u * cycles * 4.0, uv.y * 4.0 + fi), vec2(4.0, 16.0));
        float mistBand = exp(-pow(uv.y - mistY, 2.0) / (0.010 + 0.006 * (1.0 - depth))) * (0.35 + 0.65 * mistTex);
        vec3 mistCol = mix(vec3(0.14, 0.23, 0.18), vec3(0.36, 0.40, 0.30), 0.38);
        col = mix(col, mistCol, mistBand * (0.62 - 0.12 * depth));
    }
    return col;
}
"""
}

# 10. SCARLET APEX — Redline Heat GP Rumble Kerb (exact 40.0 m looping S-curve!)
WORLDS["scarletapex"] = {
    "bloom": 0.34,
    "threshold": 0.86,
    "shutter_samples": 2,
    "body": r"""
const float TRACK_L = 40.0;
const float KZ = TAU / TRACK_L;

float trackCenter(float z) { return 1.35 * sin(z * KZ) + 0.55 * sin(z * 2.0 * KZ); }

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    float camZ = TRACK_L * u;
    vec3 ro = vec3(trackCenter(camZ) - 0.55, 0.48 + 0.02 * sin(ph * 3.0), camZ);
    vec3 ta = vec3(trackCenter(camZ + 6.5) + 0.12, 0.18, camZ + 6.5);
    float lean = -0.095 * cos(camZ * KZ) - 0.035 * cos(camZ * 2.0 * KZ);
    mat3 cam = lookAt(ro, ta, lean);
    vec3 rd = cam * normalize(vec3(uv, 1.35));

    vec3 col = mix(vec3(0.018, 0.003, 0.005), vec3(0.001, 0.001, 0.002), smoothstep(-0.02, 0.28, rd.y));
    float mistGlow = pow(max(dot(rd, normalize(vec3(0.08, 0.04, 0.99))), 0.0), 10.0);
    col += vec3(0.40, 0.032, 0.042) * mistGlow * 0.62;
    for (int i = 0; i < 4; i++) {
        float fi = float(i);
        float lx = -0.32 + fi * 0.24 + 0.08 * sin(ph + fi);
        float ly = 0.055 + 0.025 * cos(fi * 2.1);
        float ld = length((uv - vec2(lx, ly)) * vec2(1.0, 1.4));
        col += mix(vec3(1.25, 0.18, 0.14), vec3(1.1, 0.96, 0.88), gmod(fi, 2.0)) * exp(-ld * 26.0) * 0.38;
    }

    if (rd.y < -0.002) {
        float d = -ro.y / rd.y;
        if (d > 0.0 && d < 50.0) {
            vec3 p = ro + rd * d;
            float rx = p.x - trackCenter(p.z);
            float grain = pnoise2(vec2(p.x * 16.0, p.z * 2.0), vec2(64.0, 80.0));
            float puddle = smoothstep(0.45, 0.68, pfbm2(vec2(p.x * 0.8, p.z * 0.2), vec2(16.0, 8.0)));
            vec3 n = normalize(vec3((grain - 0.5) * (0.08 - 0.055 * puddle), 1.0, (grain - 0.5) * 0.065));
            vec3 T = vec3(1.0, 0.0, 0.0);
            vec3 B = vec3(0.0, 0.0, 1.0);

            float onKerb = smoothstep(0.14, 0.17, rx) * (1.0 - smoothstep(0.90, 0.94, rx));
            float block = step(0.5, fract(p.z / 2.0));
            vec3 kerbCol = mix(vec3(0.075, 0.08, 0.10), vec3(1.18, 0.07, 0.08), block);
            float whiteLine = exp(-pow(rx - 0.10, 2.0) * 1900.0);
            float rubber = exp(-pow(rx + 0.85, 2.0) * 1.4);
            vec3 asphalt = vec3(0.010, 0.010, 0.013) * (0.72 + 0.45 * grain) * (1.0 - 0.38 * rubber);
            vec3 albedo = mix(mix(asphalt, kerbCol, onKerb), vec3(0.76, 0.78, 0.80), whiteLine * 0.85);

            float roughZ = mix(0.22, 0.042, puddle);
            col = albedo * 0.62;
            col += ggxAniso(n, T, B, -rd, normalize(vec3(0.28, 0.62, 0.72)), vec3(2.05, 2.10, 2.3), vec3(0.09), 0.14, roughZ) * (0.5 + 1.0 * puddle);
            col += ggxAniso(n, T, B, -rd, normalize(vec3(0.45, 0.18, 0.88)), vec3(4.2, 0.22, 0.12), vec3(0.12), 0.13, roughZ) * 1.02;
            col += vec3(1.30, 0.08, 0.08) * onKerb * block * 0.56;
            col = mix(col, vec3(0.014, 0.003, 0.005), 1.0 - exp(-d * 0.055));
        }
    }

    float xOff = uv.x + 0.08;
    float r1 = exp(-abs(uv.y + 0.10 + 0.22 * xOff * xOff - 0.025 * sin(uv.x * 2.8 - ph * 3.0)) * 130.0) * smoothstep(-0.78, -0.02, uv.x);
    float r2 = exp(-abs(uv.y + 0.145 + 0.20 * xOff * xOff - 0.025 * sin(uv.x * 2.8 - ph * 3.0 + 0.35)) * 160.0) * smoothstep(-0.78, -0.02, uv.x);
    col += vec3(4.8, 0.24, 0.14) * (r1 * 0.82 + r2 * 0.48) * smoothstep(0.68, 0.02, abs(uv.x - 0.12 * sin(ph * 2.0)));
    return col;
}
"""
}

# 11. APEX NOIR — Graphite Pulse Stealth Carbon & Crimson Laser Blade
WORLDS["apexnoir"] = {
    "bloom": 0.34,
    "threshold": 0.84,
    "shutter_samples": 2,
    "body": r"""
float stealthPanel(vec2 p, float u, out float bevelEdge, out float weaveVal) {
    float ph = TAU * u;
    vec2 q = p * 2.25;
    vec2 cell = gmod2(floor(q), vec2(9.0, 9.0));
    vec2 f = fract(q) - 0.5;
    float diag = f.x + f.y;
    float side = step(0.0, diag);
    vec2 tid = cell * 2.0 + vec2(side, 0.0);
    float hRand = hash21(tid);
    float pulse = 0.5 + 0.5 * sin(ph * (1.0 + floor(hRand * 3.0)) + hRand * TAU);
    float minEdge = min(min(abs(f.x - 0.5), abs(f.x + 0.5)), min(abs(f.y - 0.5), abs(f.y + 0.5)));
    minEdge = min(minEdge, abs(diag) * 0.7071);
    bevelEdge = smoothstep(0.024, 0.004, minEdge);
    float face = smoothstep(0.004, 0.024, minEdge);
    vec2 wp = p * 68.0;
    float tw = gmod(floor(wp.x) + floor(wp.y), 4.0);
    float warp = step(2.0, tw);
    vec2 wf = fract(wp) - 0.5;
    weaveVal = clamp(warp * (1.0 - abs(wf.x) * 1.45) + (1.0 - warp) * (1.0 - abs(wf.y) * 1.45), 0.0, 1.0);
    return face * (0.16 + 0.14 * hRand + 0.08 * pulse) + weaveVal * 0.018;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec2 p = uv * 1.25;
    p.xy *= rot(0.14 + 0.04 * sin(ph));
    float e = 0.0028;
    float bev0, w0, b1, w1, b2, w2;
    float h0 = stealthPanel(p, u, bev0, w0);
    float hx = stealthPanel(p + vec2(e, 0.0), u, b1, w1);
    float hy = stealthPanel(p + vec2(0.0, e), u, b2, w2);

    vec3 N = normalize(vec3((h0 - hx) / e * 0.45, (h0 - hy) / e * 0.45, 1.0));
    vec3 V = normalize(vec3(-uv * 0.30, 1.0));
    float bladeX = cos(ph) * 0.98 + 0.16 * sin(ph * 3.0);
    vec3 Lsteel = normalize(vec3(-0.62, 0.58, 0.68));
    vec3 Llaser = normalize(vec3(bladeX - uv.x * 0.55, 0.25 * sin(ph), 0.35));

    vec3 carbon = mix(vec3(0.009, 0.010, 0.014), vec3(0.056, 0.060, 0.072), w0);
    float rough = mix(0.26, 0.12, w0);
    vec3 col = pbrMultiScatter(N, V, Lsteel, vec3(1.05, 1.15, 1.40), carbon, 0.72, rough, 0.90);
    col += pbrMultiScatter(N, V, Llaser, vec3(4.6, 0.22, 0.28), carbon, 0.84, 0.14, 0.98);

    float scanDist = abs(uv.x - bladeX * 0.68 + uv.y * 0.26);
    float laserCore = exp(-scanDist * scanDist * 420.0);
    float laserGlow = exp(-scanDist * 6.5);
    col += vec3(4.4, 0.16, 0.22) * (laserCore * 0.84 + bev0 * laserGlow * 1.95);
    col += vec3(0.58, 0.66, 0.80) * bev0 * 0.095;
    return col;
}
"""
}


def assemble_scene_frag(spec: dict) -> str:
    body = spec["body"]
    if "raymarch" in spec:
        steps, refl_steps, ao_taps, max_dist = spec["raymarch"]
        helpers = raymarch_helpers(steps, refl_steps, ao_taps, max_dist)
        idx = body.index("\nvec3 ", body.index("mapScene("))
        body = body[:idx] + helpers + body[idx:]

    shutter = spec.get("shutter_samples", 1)
    if shutter == 2:
        sample_block = """
vec3 evalSample(vec2 px, float u) {
    vec2 uv = (px - 0.5 * iResolution) / iResolution.y;
    vec3 c0 = renderHDR(uv, u);
    vec3 c1 = renderHDR(uv, fract(u + iDt * 0.28));
    return 0.5 * (c0 + c1);
}
"""
    else:
        sample_block = """
vec3 evalSample(vec2 px, float u) {
    vec2 uv = (px - 0.5 * iResolution) / iResolution.y;
    return renderHDR(uv, u);
}
"""
    return """#version 300 es
precision highp float;
uniform vec2 iResolution;
uniform float iU;
uniform float iDt;
out vec4 fragColor;
""" + COMMON_GLSL + body + sample_block + """
void main() {
    vec2 base = gl_FragCoord.xy;
    // 4x Stratified RGSS spatial supersampling in LINEAR HDR space!
    vec2 offs[4] = vec2[4](
        vec2(-0.375, -0.125),
        vec2( 0.125, -0.375),
        vec2( 0.375,  0.125),
        vec2(-0.125,  0.375)
    );
    vec3 acc = vec3(0.0);
    for (int s = 0; s < 4; s++) {
        acc += evalSample(base + offs[s], iU);
    }
    fragColor = vec4(clamp(acc * 0.25, 0.0, 12.0), 1.0);
}
"""


BRIGHT_FRAG = """#version 300 es
precision highp float;
uniform sampler2D uTex;
uniform float uThresh;
in vec2 vUv;
out vec4 fragColor;
void main() {
    vec3 c = texture(uTex, vUv).rgb;
    float lum = dot(c, vec3(0.2126, 0.7152, 0.0722));
    float soft = clamp((lum - uThresh + 0.35) / 0.70, 0.0, 1.0);
    float contrib = max(lum - uThresh, 0.0) + soft * soft * 0.18;
    fragColor = vec4(c * (contrib / max(lum, 1e-4)), 1.0);
}
"""

BLUR_FRAG = """#version 300 es
precision highp float;
uniform sampler2D uTex;
uniform vec2 uDir;
in vec2 vUv;
out vec4 fragColor;
void main() {
    vec3 s = texture(uTex, vUv).rgb * 0.19648255;
    s += texture(uTex, vUv + uDir * 1.41176).rgb * 0.29690696;
    s += texture(uTex, vUv - uDir * 1.41176).rgb * 0.29690696;
    s += texture(uTex, vUv + uDir * 3.29412).rgb * 0.09447039;
    s += texture(uTex, vUv - uDir * 3.29412).rgb * 0.09447039;
    s += texture(uTex, vUv + uDir * 5.17647).rgb * 0.01038136;
    s += texture(uTex, vUv - uDir * 5.17647).rgb * 0.01038136;
    fragColor = vec4(s, 1.0);
}
"""

COMP_FRAG = """#version 300 es
precision highp float;
uniform sampler2D uScene;
uniform sampler2D uBloom;
uniform vec2 iResolution;
uniform float uBloomStrength;
in vec2 vUv;
out vec4 fragColor;

vec3 agxCurve(vec3 x) {
    vec3 x2 = x * x;
    vec3 x4 = x2 * x2;
    return max(
        + 15.5     * x4 * x2
        - 40.14    * x4 * x
        + 31.96    * x4
        - 6.868    * x2 * x
        + 0.4298   * x2
        + 0.1191   * x
        - 0.00232,
        vec3(0.0)
    );
}

vec3 agxToneMap(vec3 col) {
    col = max(col, vec3(0.0));
    mat3 agxInset = mat3(
        0.84247906, 0.04232824, 0.04237565,
        0.07843360, 0.87846864, 0.07843360,
        0.07922375, 0.07916613, 0.87914297
    );
    mat3 agxOutset = mat3(
        1.19687901, -0.05289685, -0.05297164,
        -0.09802088, 1.15190313, -0.09804345,
        -0.09902974, -0.09896118, 1.15107367
    );
    col = agxInset * col;
    col = clamp((log2(max(col, vec3(1e-6))) + 11.2) / 15.4, 0.0, 1.0);
    col = agxCurve(col);
    col = agxOutset * col;
    col = pow(max(col, vec3(0.0)), vec3(2.2));
    float lw = dot(col, vec3(0.2126, 0.7152, 0.0722));
    col = max(mix(vec3(lw), col, 1.28), vec3(0.0));
    col = col * col / (col + 0.014);
    col = pow(clamp(col, 0.0, 1.0), vec3(1.0 / 2.2));
    return col;
}

void main() {
    vec2 fc = gl_FragCoord.xy;
    vec2 uv = (fc - 0.5 * iResolution) / iResolution.y;
    vec3 hdr = texture(uScene, vUv).rgb + texture(uBloom, vUv).rgb * uBloomStrength;
    float vig = 1.0 - 0.36 * dot(uv * vec2(0.76, 0.96), uv * vec2(0.76, 0.96));
    hdr *= clamp(vig, 0.48, 1.0);
    vec3 srgb = agxToneMap(hdr);
    float dither = fract(52.9829189 * fract(dot(fc, vec2(0.06711056, 0.00583715))));
    // WebGL readPixels is bottom-up; flip Y during output copy inside Python!
    fragColor = vec4(clamp(srgb + (dither - 0.5) / 255.0, 0.0, 1.0), 1.0);
}
"""


def make_html_page(theme_id: str, spec: dict) -> str:
    scene_frag = assemble_scene_frag(spec)
    bloom_str = spec["bloom"]
    thresh = spec["threshold"]
    return f"""<!doctype html>
<html><head><meta charset="utf-8"><title>{theme_id} — PC Ultra Video Baker</title>
<style>html,body{{margin:0;padding:0;background:#000;overflow:hidden;}}canvas{{display:block;}}</style>
</head><body><canvas id="c"></canvas>
<script>
const SCENE_FRAG = {json.dumps(scene_frag)};
const BRIGHT_FRAG = {json.dumps(BRIGHT_FRAG)};
const BLUR_FRAG = {json.dumps(BLUR_FRAG)};
const COMP_FRAG = {json.dumps(COMP_FRAG)};
const BLOOM_STRENGTH = {bloom_str};
const BLOOM_THRESH = {thresh};

function compile(gl, type, src, tag) {{
  const s = gl.createShader(type);
  gl.shaderSource(s, src);
  gl.compileShader(s);
  if (!gl.getShaderParameter(s, gl.COMPILE_STATUS)) throw new Error(tag + ': ' + gl.getShaderInfoLog(s));
  return s;
}}
function link(gl, fsSrc, tag) {{
  const vs = compile(gl, gl.VERTEX_SHADER, `#version 300 es
in vec2 p; out vec2 vUv; void main() {{ vUv = p * 0.5 + 0.5; gl_Position = vec4(p, 0.0, 1.0); }}`, tag + '_vs');
  const fs = compile(gl, gl.FRAGMENT_SHADER, fsSrc, tag + '_fs');
  const pr = gl.createProgram();
  gl.attachShader(pr, vs); gl.attachShader(pr, fs); gl.linkProgram(pr);
  if (!gl.getProgramParameter(pr, gl.LINK_STATUS)) throw new Error(tag + '_link: ' + gl.getProgramInfoLog(pr));
  return pr;
}}
function makeFBO(gl, w, h, internalFmt, type) {{
  const tex = gl.createTexture();
  gl.bindTexture(gl.TEXTURE_2D, tex);
  gl.texImage2D(gl.TEXTURE_2D, 0, internalFmt, w, h, 0, gl.RGBA, type, null);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MIN_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_MAG_FILTER, gl.LINEAR);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_S, gl.CLAMP_TO_EDGE);
  gl.texParameteri(gl.TEXTURE_2D, gl.TEXTURE_WRAP_T, gl.CLAMP_TO_EDGE);
  const fbo = gl.createFramebuffer();
  gl.bindFramebuffer(gl.FRAMEBUFFER, fbo);
  gl.framebufferTexture2D(gl.FRAMEBUFFER, gl.COLOR_ATTACHMENT0, gl.TEXTURE_2D, tex, 0);
  if (gl.checkFramebufferStatus(gl.FRAMEBUFFER) !== gl.FRAMEBUFFER_COMPLETE) {{
    throw new Error('FBO incomplete');
  }}
  return {{fbo, tex, w, h}};
}}

let S = null;
window.__init = function(w, h) {{
  const c = document.getElementById('c');
  c.width = w; c.height = h;
  const gl = c.getContext('webgl2', {{antialias:false, preserveDrawingBuffer:true, depth:false, alpha:false}});
  if (!gl) throw new Error('NO_WEBGL2');
  const hasFloat = !!gl.getExtension('EXT_color_buffer_float');
  const hasHalf = !!gl.getExtension('EXT_color_buffer_half_float');
  const extLin = hasFloat ? gl.getExtension('OES_texture_float_linear') : true;
  const ifmt = hasFloat ? gl.RGBA16F : gl.RGBA8;
  const ttype = hasFloat ? gl.HALF_FLOAT : gl.UNSIGNED_BYTE;
  const bw = Math.max(1, w >> 1), bh = Math.max(1, h >> 1);
  const buf = gl.createBuffer();
  gl.bindBuffer(gl.ARRAY_BUFFER, buf);
  gl.bufferData(gl.ARRAY_BUFFER, new Float32Array([-1,-1, 3,-1, -1,3]), gl.STATIC_DRAW);

  const pScene = link(gl, SCENE_FRAG, 'scene');
  const pBright = link(gl, BRIGHT_FRAG, 'bright');
  const pBlur = link(gl, BLUR_FRAG, 'blur');
  const pComp = link(gl, COMP_FRAG, 'comp');

  S = {{
    gl, w, h, bw, bh, buf,
    fScene: makeFBO(gl, w, h, ifmt, ttype),
    fBloomA: makeFBO(gl, bw, bh, ifmt, ttype),
    fBloomB: makeFBO(gl, bw, bh, ifmt, ttype),
    pScene, pBright, pBlur, pComp,
    uSceneRes: gl.getUniformLocation(pScene, 'iResolution'),
    uSceneU: gl.getUniformLocation(pScene, 'iU'),
    uSceneDt: gl.getUniformLocation(pScene, 'iDt'),
    uBrightTex: gl.getUniformLocation(pBright, 'uTex'),
    uBrightTh: gl.getUniformLocation(pBright, 'uThresh'),
    uBlurTex: gl.getUniformLocation(pBlur, 'uTex'),
    uBlurDir: gl.getUniformLocation(pBlur, 'uDir'),
    uCompScene: gl.getUniformLocation(pComp, 'uScene'),
    uCompBloom: gl.getUniformLocation(pComp, 'uBloom'),
    uCompRes: gl.getUniformLocation(pComp, 'iResolution'),
    uCompStr: gl.getUniformLocation(pComp, 'uBloomStrength'),
    pixels: new Uint8Array(w * h * 4),
    hdr: hasFloat ? 'RGBA16F' : 'RGBA8'
  }};
  return S.hdr;
}};

function drawQuad(gl, prog) {{
  gl.useProgram(prog);
  const loc = gl.getAttribLocation(prog, 'p');
  gl.enableVertexAttribArray(loc);
  gl.vertexAttribPointer(loc, 2, gl.FLOAT, false, 0, 0);
  gl.drawArrays(gl.TRIANGLES, 0, 3);
}}

window.__renderToUrl = function(postUrl, startIdx, count, totalFrames) {{
  const {{gl, w, h, bw, bh}} = S;
  const dt = 1.0 / totalFrames;
  let chain = Promise.resolve();
  for (let k = 0; k < count; k++) {{
    const idx = startIdx + k;
    const u = idx / totalFrames;
    // Pass 1: HDR scene
    gl.bindFramebuffer(gl.FRAMEBUFFER, S.fScene.fbo);
    gl.viewport(0, 0, w, h);
    gl.useProgram(S.pScene);
    gl.uniform2f(S.uSceneRes, w, h);
    gl.uniform1f(S.uSceneU, u);
    gl.uniform1f(S.uSceneDt, dt);
    drawQuad(gl, S.pScene);
    // Pass 2: Bright extract
    gl.bindFramebuffer(gl.FRAMEBUFFER, S.fBloomA.fbo);
    gl.viewport(0, 0, bw, bh);
    gl.useProgram(S.pBright);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, S.fScene.tex);
    gl.uniform1i(S.uBrightTex, 0);
    gl.uniform1f(S.uBrightTh, BLOOM_THRESH);
    drawQuad(gl, S.pBright);
    // Pass 3: 2-iteration separable Gaussian bloom/halation
    for (let it = 0; it < 2; it++) {{
      const spread = 1.0 + it * 1.6;
      gl.bindFramebuffer(gl.FRAMEBUFFER, S.fBloomB.fbo);
      gl.useProgram(S.pBlur);
      gl.activeTexture(gl.TEXTURE0);
      gl.bindTexture(gl.TEXTURE_2D, S.fBloomA.tex);
      gl.uniform1i(S.uBlurTex, 0);
      gl.uniform2f(S.uBlurDir, spread / bw, 0.0);
      drawQuad(gl, S.pBlur);

      gl.bindFramebuffer(gl.FRAMEBUFFER, S.fBloomA.fbo);
      gl.activeTexture(gl.TEXTURE0);
      gl.bindTexture(gl.TEXTURE_2D, S.fBloomB.tex);
      gl.uniform2f(S.uBlurDir, 0.0, spread / bh);
      drawQuad(gl, S.pBlur);
    }}
    // Pass 4: Composite + AgX + dither
    gl.bindFramebuffer(gl.FRAMEBUFFER, null);
    gl.viewport(0, 0, w, h);
    gl.useProgram(S.pComp);
    gl.activeTexture(gl.TEXTURE0);
    gl.bindTexture(gl.TEXTURE_2D, S.fScene.tex);
    gl.uniform1i(S.uCompScene, 0);
    gl.activeTexture(gl.TEXTURE1);
    gl.bindTexture(gl.TEXTURE_2D, S.fBloomA.tex);
    gl.uniform1i(S.uCompBloom, 1);
    gl.uniform2f(S.uCompRes, w, h);
    gl.uniform1f(S.uCompStr, BLOOM_STRENGTH);
    drawQuad(gl, S.pComp);

    gl.readPixels(0, 0, w, h, gl.RGBA, gl.UNSIGNED_BYTE, S.pixels);
    const copy = S.pixels.slice();
    chain = chain.then(async () => {{
      for (let attempt = 0; attempt < 3; attempt++) {{
        try {{
          const r = await fetch(postUrl + '?i=' + idx, {{
            method: 'POST', body: copy, headers: {{'Content-Type': 'application/octet-stream'}}
          }});
          if (!r.ok) throw new Error('POST ' + r.status);
          return;
        }} catch (err) {{
          if (attempt === 2) throw err;
          await new Promise(res => setTimeout(res, 60 * (attempt + 1)));
        }}
      }}
    }});
  }}
  return chain.then(() => count);
}};
</script></body></html>
"""


def main() -> None:
    HTML_DIR.mkdir(parents=True, exist_ok=True)
    for tid, spec in WORLDS.items():
        (HTML_DIR / f"{tid}.html").write_text(make_html_page(tid, spec), encoding="utf-8", newline="\n")
    print(f"Generated {len(WORLDS)} PC-Ultra HDR WebGL2 bakers -> {HTML_DIR}")


if __name__ == "__main__":
    main()
