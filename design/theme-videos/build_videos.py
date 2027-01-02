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

# 4. COBALT CREST — Porcelain Ice Gerstner Ocean (exact periodic wave phase)
WORLDS["cobaltcrest"] = {
    "bloom": 0.20,
    "threshold": 1.05,
    "shutter_samples": 2,
    "body": r"""
float waveHeight(vec2 p, float u) {
    float ph = TAU * u;
    float h = 0.0;
    h += 0.30 * sin(dot(p, vec2(0.86, 0.51)) * 0.85 - ph * 3.0 + 0.65 * cos(dot(p, vec2(-0.5, 0.86)) * 0.6 + ph * 2.0));
    h += 0.19 * sin(dot(p, vec2(-0.62, 0.78)) * 1.38 - ph * 4.0);
    h += 0.11 * sin(dot(p, vec2(0.24, 0.97)) * 2.30 - ph * 5.0);
    h += 0.068 * sin(dot(p, vec2(0.95, -0.31)) * 3.65 - ph * 7.0);
    h += 0.036 * sin(dot(p, vec2(-0.45, -0.89)) * 5.90 + ph * 6.0);
    vec2 orb = vec2(cos(ph), sin(ph)) * 0.55;
    h += 0.018 * pfbm2(p * 0.75 + orb, vec2(8.0));
    return h;
}

vec3 waveNormal(vec2 p, float u, float dist) {
    float e = 0.020 + dist * 0.005;
    float h0 = waveHeight(p, u);
    return normalize(vec3(h0 - waveHeight(p + vec2(e, 0.0), u), e * 1.35, h0 - waveHeight(p + vec2(0.0, e), u)));
}

vec3 bravaSky(vec3 rd, vec3 sunDir) {
    float y = max(rd.y, 0.0);
    vec3 col = mix(vec3(0.042, 0.180, 0.45), vec3(0.004, 0.026, 0.105), smoothstep(0.0, 0.30, y));
    col = mix(col, vec3(0.001, 0.006, 0.034), smoothstep(0.24, 0.72, y));
    float s = max(dot(rd, sunDir), 0.0);
    col += vec3(0.58, 0.84, 1.0) * pow(s, 48.0) * 0.48;
    col += vec3(3.8, 4.0, 4.4) * pow(s, 420.0) * smoothstep(-0.01, 0.03, rd.y);
    return col;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec3 ro = vec3(0.45 * sin(ph), 1.46 + 0.14 * sin(ph * 2.0), 0.0);
    vec3 ta = vec3(0.22 * sin(ph + 0.5), 0.24, 8.5);
    mat3 cam = lookAt(ro, ta, 0.032 * sin(ph));
    vec3 rd = cam * normalize(vec3(uv, 1.38));
    vec3 sunDir = normalize(vec3(0.28 + 0.10 * sin(ph), 0.11, 0.95));

    vec3 col = bravaSky(rd, sunDir);
    if (rd.y < 0.08) {
        float d = 1.1;
        float hit = 0.0;
        for (int i = 0; i < 64; i++) {
            vec3 p = ro + rd * d;
            float diff = p.y - waveHeight(p.xz, u);
            if (diff < 0.010 * (1.0 + d * 0.04)) { hit = 1.0; break; }
            d += max(diff * 0.50, 0.055 + d * 0.015);
            if (d > 52.0) break;
        }
        if (hit > 0.5) {
            vec3 p = ro + rd * d;
            vec3 n = waveNormal(p.xz, u, d);
            vec3 v = -rd;
            float NoV = max(dot(n, v), 0.001);
            float fresnel = 0.02 + 0.98 * pow(max(1.0 - NoV, 0.0001), 4.6);
            float crest = smoothstep(0.14, 0.54, p.y);
            float sss = pow(max(dot(v, -sunDir + n * 0.65), 0.0), 3.4) * (0.22 + 0.78 * crest);
            vec3 waterCol = vec3(0.002, 0.014, 0.072) + vec3(0.035, 0.62, 1.05) * sss * 1.85;
            vec3 rDir = reflect(rd, n); rDir.y = max(rDir.y, 0.005);
            vec3 spec = pbrMultiScatter(n, v, sunDir, vec3(5.8, 6.0, 6.4), vec3(0.04), 0.0, 0.044, 0.0);
            col = mix(waterCol, bravaSky(rDir, sunDir), fresnel) + spec;

            float foamTex = pfbm2(p.xz * 1.5 + vec2(cos(ph), sin(ph)) * 0.4, vec2(12.0));
            float foam = smoothstep(0.30, 0.56, p.y + (foamTex - 0.5) * 0.36);
            col = mix(col, vec3(0.95, 0.98, 1.0) * (0.45 + 0.85 * max(dot(n, sunDir), 0.25)), foam * 0.90);
            col = mix(col, bravaSky(normalize(vec3(rd.x, 0.02, rd.z)), sunDir), 1.0 - exp(-d * 0.048));
        }
    }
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

# 8. BRONZE PATINA — Relic Bronze (Magnetic Interference — Liquid Bronze, Verdigris Nodes & Synth Traces)
WORLDS["bronzepatina"] = {
    "bloom": 0.34,
    "threshold": 0.70,
    "shutter_samples": 2,
    "body": r"""
// Pure underground techno LED-wall visual — ZERO rooms, ZERO corridors, ZERO objects!
// Asymmetric 5-wave Chladni/cymatic interference field warped by divergence-free curl flow,
// dual-material brushed bronze + oxidized verdigris nodes, and razor-sharp harmonic synth traces!
float bronzeWave(vec2 p, float u, out float nodeMask, out float crestMask) {
    float ph = TAU * u;
    vec2 orb1 = vec2(cos(ph), sin(ph)) * 0.72;
    vec2 orb2 = vec2(cos(-ph * 2.0 + 0.9), sin(-ph * 2.0 + 0.9)) * 0.55;

    // Divergence-free periodic curl domain warp so interference bands flow like molten liquid metal!
    vec2 q = vec2(
        pfbm2(p * 0.78 + orb1, vec2(6.0)),
        pfbm2(p * 0.78 + vec2(2.9, 4.3) + orb2, vec2(6.0))
    ) - 0.5;
    vec2 cq = vec2(-q.y, q.x);
    vec2 wp = p + cq * 0.68;

    // Asymmetric 5-source harmonic superposition (NO centered mandala/bullseye!)
    float w = 0.0;
    w += sin(dot(wp, vec2( 2.45,  1.15)) - ph * 2.0);
    w += sin(dot(wp, vec2(-1.82,  2.35)) + ph * 3.0);
    w += sin(dot(wp, vec2( 0.95, -3.05)) - ph * 4.0);
    vec2 sA = wp - vec2(-0.88 + 0.32 * cos(ph),  0.34 + 0.24 * sin(ph));
    vec2 sB = wp - vec2( 0.96 + 0.28 * sin(ph), -0.38 + 0.22 * cos(ph * 2.0));
    // Soft-core distance avoids pinch singularities -> 100% silky C-infinity normals!
    w += 0.92 * sin(sqrt(dot(sA, sA) + 0.065) * 5.6 - ph * 4.0);
    w += 0.88 * sin(sqrt(dot(sB, sB) + 0.065) * 6.2 - ph * 3.0);
    w *= 0.21;

    // High-contrast magnetic nodal lines (verdigris pools!) vs smooth molten-bronze ridges
    nodeMask = exp(-abs(w) * 9.5);
    crestMask = smoothstep(0.10, 0.72, abs(w));
    return w;
}

// Sharp anti-aliased analog oscilloscope / modular-synth trace ribbon
float synthTrace(vec2 uv, float freq, float amp, float yOff, float speed, float ph, float modF, float width) {
    float wave = sin(uv.x * freq - ph * speed) * amp * (0.55 + 0.45 * sin(uv.x * modF + ph * 2.0));
    float dist = abs(uv.y - yOff - wave);
    float core = exp(-dist * dist / max(width * width, 1e-6));
    float halo = exp(-dist * 24.0) * 0.28;
    return core + halo;
}

vec3 renderHDR(vec2 uv, float u) {
    float ph = TAU * u;
    vec2 p = uv * 1.62;
    p *= 1.0 + 0.05 * cos(ph * 2.0);

    // Analytic finite-difference normals for crisp Ward/GGX brushed liquid-bronze sheen
    float e = 0.0040;
    float n0, c0, n1, c1, n2, c2;
    float h0 = bronzeWave(p, u, n0, c0);
    float hx = bronzeWave(p + vec2(e, 0.0), u, n1, c1);
    float hy = bronzeWave(p + vec2(0.0, e), u, n2, c2);

    vec3 N = normalize(vec3((h0 - hx) / e * 0.38, (h0 - hy) / e * 0.38, 1.0));
    vec3 T = normalize(vec3(0.86, 0.51, 0.0));
    vec3 B = normalize(cross(N, T));
    vec3 V = normalize(vec3(-uv * 0.30, 1.0));
    float NoV = max(dot(N, V), 0.001);

    // Sweeping warehouse warm-amber & cool-jade studio strip lights
    float sweep = sin(ph * 2.0) * 1.25;
    vec3 Lamber = normalize(vec3(0.35 + sweep, 0.48 + 0.20 * cos(ph), 0.66));
    vec3 Ljade  = normalize(vec3(-0.78, -0.26 + 0.34 * sin(ph * 3.0), 0.52));

    // Sub-bass pulse locked to exact 120 BPM (16 pulses / 16s loop!)
    float kick = pow(max(0.5 + 0.5 * sin(ph * 16.0 - 0.5), 0.0), 6.0);
    float swell = 0.5 + 0.5 * sin(ph * 4.0);

    // Brushed dark cast-bronze metal vs glowing oxidized emerald-verdigris nodal bands
    float brush = pnoise2(vec2(dot(p, T.xy) * 28.0, dot(p, B.xy) * 180.0), vec2(64.0, 64.0));
    vec3 darkBronze = mix(vec3(0.032, 0.018, 0.008), vec3(0.78, 0.48, 0.16), smoothstep(0.18, 0.88, c0) * (0.65 + 0.35 * brush));
    vec3 verdigris  = vec3(0.055, 0.44, 0.36);
    vec3 albedo = mix(darkBronze, verdigris, n0 * 0.72);
    float metallic = mix(0.95, 0.18, n0);
    float rough = mix(0.11 + 0.09 * brush, 0.40, n0);

    vec3 col = pbrMultiScatter(N, V, Lamber, vec3(3.45, 2.08, 0.80) * (0.85 + 0.38 * kick), albedo, metallic, rough, 0.65);
    col += ggxAniso(N, T, B, V, Lamber, vec3(3.20, 1.85, 0.62), vec3(0.95, 0.66, 0.28), 0.065, 0.38) * c0 * (1.0 - n0 * 0.8);
    col += pbrMultiScatter(N, V, Ljade, vec3(0.24, 1.38, 1.08) * (0.85 + 0.30 * swell), albedo, metallic, rough, 0.45);

    // Razor-sharp molten gold specular ribbons dancing across moving bronze swells
    vec3 R = reflect(-V, N);
    float goldRib = exp(-pow(R.x - sweep * 0.52 - 0.10, 2.0) * 64.0);
    float jadeRib = exp(-pow(R.y + 0.18 - 0.28 * cos(ph * 3.0), 2.0) * 86.0);
    col += vec3(2.85, 1.62, 0.40) * goldRib * c0 * 0.92;
    col += vec3(0.18, 1.25, 0.96) * jadeRib * (0.20 + 0.80 * n0) * 0.76;

    // Anti-aliased glowing phase-boundary contours tracing the magnetic zero-crossings
    float iso = h0 * 10.5;
    float fw = max(fwidth(iso), 0.018);
    float isoLine = 1.0 - smoothstep(0.0, fw * 1.4, abs(fract(iso - 0.5) - 0.5));
    col += mix(vec3(0.16, 1.45, 1.12), vec3(2.95, 1.72, 0.38), smoothstep(0.2, 0.8, c0))
         * isoLine * (0.30 + 0.70 * smoothstep(-0.2, 0.9, sin(p.x * 2.1 - ph * 4.0))) * 0.68;

    // Four crisp analog oscilloscope / modular-synth phase ribbons drifting through the lower field
    float t1 = synthTrace(uv,  5.2, 0.14 + 0.04 * kick, -0.18,  4.0, ph, 1.8, 0.0042);
    float t2 = synthTrace(uv,  8.6, 0.09 + 0.03 * swell, -0.22, -6.0, ph, 2.4, 0.0032);
    float t3 = synthTrace(uv, 13.4, 0.055, -0.26, 8.0, ph, 3.2, 0.0024);
    float t4 = synthTrace(uv,  3.8, 0.11, -0.12, -3.0, ph, 1.2, 0.0036);
    float traceFade = smoothstep(-0.56, -0.34, uv.y) * smoothstep(0.24, -0.04, uv.y);
    col += vec3(3.15, 1.75, 0.34) * (t1 * 0.68 + t3 * 0.38) * traceFade;
    col += vec3(0.24, 1.75, 1.32) * (t2 * 0.58 + t4 * 0.34) * traceFade;

    // Subtle analog phosphor voltage ticks along outer flanks (modular synth rack aesthetic)
    float flank = smoothstep(0.68, 0.84, abs(uv.x));
    float ticks = smoothstep(0.05, 0.0, abs(fract(uv.y * 26.0 - u * 8.0) - 0.5))
                * step(0.42, sin(uv.y * 8.0 + ph * 4.0 + sign(uv.x) * 2.0));
    col += mix(vec3(2.8, 1.55, 0.34), vec3(0.22, 1.55, 1.18), step(0.0, uv.x))
         * flank * ticks * (0.35 + 0.65 * kick) * 0.52;

    // Calm dark smoked-obsidian pocket behind top-centre 09:41 serif clock numerals
    vec2 cu = (uv - vec2(0.0, 0.28)) / vec2(0.56, 0.25);
    col *= mix(0.22, 1.0, smoothstep(0.0, 1.0, dot(cu, cu)));
    col *= mix(0.65, 1.08, smoothstep(0.55, -0.45, uv.y));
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
