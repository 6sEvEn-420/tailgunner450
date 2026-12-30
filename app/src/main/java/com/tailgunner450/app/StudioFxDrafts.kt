package com.tailgunner450.app

// Drafts authored by the AGSL FX subagent; original MIT project code.
internal object StudioFxDrafts {
    const val FX_WASPSEASON = """// waspseason.agsl - Hornet Voltage live FX for TailGunner (single AGSL RuntimeShader pass).
// Samples the baked 1052x600 stage through `base` (cover-crop, centred) and composes animated FX.
// Stages coordinates below are stage pixels (1052 x 600, y down). Every time period divides 3600,
// so the program loops seamlessly when iTime wraps.

uniform shader base;
uniform float2 iResolution;   // output pixel resolution
uniform float2 uStageRes;     // 1052.0, 600.0
uniform float iTime;          // seconds, wraps at 3600

const float PI  = 3.14159265359;
const float TAU = 6.28318530718;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}
float hash21(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += float3(dot(p3, p3.yzx + 33.33));
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s;
}
float2 rot(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}

float sq(float x) { return x * x; }

// Travelling sheen band (wraps while at zero, so it stays seamless).
float sweepBand(float s, float t, float period, float offset) {
    float u = fract(s - t / period + offset);
    return exp(-sq((u - 0.5) * 6.0));
}
// Strike cycle: x = envelope (zero at cycle boundaries), y = per-strike seed, z = cycle phase.
float3 strike(float t, float period, float offset) {
    float u = t / period + offset;
    float ph = fract(u);
    float cyc = floor(u);
    float e = smoothstep(0.0, 0.045, ph) * (1.0 - smoothstep(0.09, 0.20, ph));
    e += 0.6 * smoothstep(0.28, 0.32, ph) * (1.0 - smoothstep(0.36, 0.50, ph));
    return float3(e, hash11(cyc * 1.37 + period * 7.1 + offset * 37.0), ph);
}
// Jagged electric bolt a->b: returns (core, halo) strengths.
float2 bolt(float2 p, float2 a, float2 b, float bend, float seed, float px) {
    float2 ba = b - a;
    float2 pa = p - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0), 0.0, 1.0);
    float2 nrm = normalize(float2(-ba.y, ba.x));
    float env = sin(h * PI);
    float j = vnoise(float2(h * 11.0 + seed * 17.0, seed * 23.0)) - 0.5;
    float off = env * (bend * sin(h * PI) + 24.0 * j + 5.0 * sin(h * 37.0 + seed * 41.0));
    float d = length(p - (a + ba * h + nrm * off));
    float core = 1.0 - smoothstep(0.0, 1.25 * px, d);
    float halo = exp(-d * d * 0.026);
    return float2(core, halo);
}
// Crisp drifting spark / dust mote, one per grid cell (radius scales with output px).
float3 motes(float2 p, float t, float px, float cs, float seed) {
    float2 g = p / cs + float2(seed * 13.7, seed * 5.3);
    float2 id = floor(g);
    float2 f = fract(g);
    float r1 = hash21(id + seed * 7.1);
    float r2 = hash21(id + seed * 3.3 + 19.7);
    float r3 = hash21(id + seed * 5.7 + 43.1);
    if (r3 < 0.48) {
        return float3(0.0);
    }
    float ph = r1 * TAU;
    float2 c = float2(0.5) + 0.30 * float2(sin(TAU * t / 24.0 + ph), cos(TAU * t / 18.0 + ph * 1.7 + r2 * 5.0));
    float2 d = (f - c) * cs;
    float tw = 0.55 + 0.45 * sin(TAU * t / 6.0 + r2 * 17.0 + ph);
    float rad = (0.75 + 0.95 * r2 * r2) * px;
    float q2 = dot(d, d) / (rad * rad);
    float core = exp(-q2 * 1.8);
    float halo = exp(-q2 * 0.32) * 0.22;
    float3 tint = mix(float3(0.62, 0.38, 1.0), float3(1.0, 0.86, 0.42), step(0.74, r1));
    return tint * (core + halo) * tw;
}

half4 main(float2 fragCoord) {
    float2 res = iResolution;
    float t = iTime;
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);

    // Slow camera breathing: 24 s period, zoom 1.000 -> 1.008, centred.
    float zoom = 1.0 + 0.008 * (0.5 - 0.5 * cos(TAU * t / 24.0));
    float2 q = (fragCoord - 0.5 * res) / (scale * zoom) + 0.5 * uStageRes;
    float px = 1.0 / (scale * zoom);   // stage units per output pixel

    float4 src = float4(base.eval(q));
    float3 b = src.rgb;
    float3 col = b;

    // Left copy zone stays untouched until x >= ~380 and is fully active by x ~515.
    float ui = smoothstep(0.36, 0.49, q.x / uStageRes.x);
    float dark = 1.0 - smoothstep(0.10, 0.30, max(b.r, max(b.g, b.b)));
    float yel = smoothstep(0.10, 0.24, b.r - b.b) * smoothstep(0.05, 0.16, b.g - b.b) * smoothstep(0.30, 0.55, b.r);
    float art = smoothstep(505.0, 535.0, q.x) * (1.0 - smoothstep(900.0, 965.0, q.x))
              * smoothstep(80.0, 112.0, q.y) * (1.0 - smoothstep(460.0, 500.0, q.y));
    float yelA = yel * art;
    float vio = smoothstep(0.06, 0.20, b.b - b.g) * smoothstep(0.16, 0.34, b.b);

    // 1) Travelling specular sweeps along the wasp-yellow enamel (8 s and 12 s).
    float s1 = (q.x * 0.90 + q.y * 0.44) / 560.0;
    float w1 = sweepBand(s1, t, 8.0, 0.10);
    float h1 = w1 * w1; h1 = h1 * h1 * w1;
    col += float3(1.0, 0.94, 0.74) * yelA * (0.15 * w1 + 0.34 * h1);
    float s2 = (q.x * 0.52 - q.y * 0.86) / 470.0 + 0.55;
    float w2 = sweepBand(s2, t, 12.0, 0.0);
    float h2 = w2 * w2; h2 = h2 * h2 * w2;
    col += float3(1.0, 0.90, 0.66) * yelA * (0.10 * w2 + 0.22 * h2);

    // 2) Violet plasma ribbons swirling around the hornet arch (48 s swirl, 3 s streaming).
    float2 dc = q - float2(692.0, 300.0);
    float2 d1 = rot(dc, TAU * t / 48.0);
    float fld = fbm(d1 * 0.0125 + float2(3.1, 7.7));
    float rr = length(dc * float2(1.0, 0.92));
    float band = smoothstep(92.0, 124.0, rr) * (1.0 - smoothstep(200.0, 250.0, rr));
    band *= (1.0 - smoothstep(440.0, 472.0, q.y)) * (1.0 - smoothstep(860.0, 910.0, q.x));
    float a1 = abs(fld - 0.47);
    float c1 = 1.0 - smoothstep(0.0, 0.013, a1);
    float g1 = 1.0 - smoothstep(0.0, 0.050, a1);
    float a2 = abs(fld - 0.575);
    float c2 = 1.0 - smoothstep(0.0, 0.010, a2);
    float g2 = 1.0 - smoothstep(0.0, 0.036, a2);
    float stream = 0.62 + 0.38 * sin(TAU * t / 3.0 - (d1.x + d1.y * 0.6) * 0.050);
    float plasma = (c1 * 0.80 + g1 * 0.20 + c2 * 0.55 + g2 * 0.13) * stream * band * (1.0 - 0.42 * yel);
    float3 pc = mix(float3(0.50, 0.24, 1.0), float3(0.92, 0.84, 1.0), c1 * 0.75 + c2 * 0.45);
    col += pc * (plasma * 0.46 * ui);

    // Soft breathing violet corona in the air around the hornet (12 s).
    float cor = exp(-rr * rr * 0.000024) * (0.45 + 0.55 * dark) * ui;
    col += float3(0.30, 0.14, 0.62) * cor * (0.050 + 0.035 * sin(TAU * t / 12.0));

    // 3) Lightning bolts bridging arc / coil / ring / plinth (3 s, 4 s and 5 s cycles).
    float3 kA = strike(t, 3.0, 0.05); float3 kC = strike(t, 3.0, 0.55);
    float3 kB = strike(t, 4.0, 0.42); float3 kD = strike(t, 4.0, 0.20);
    float3 kE = strike(t, 5.0, 0.66);
    float2 bA = bolt(q, float2(560.0, 108.0), float2(652.0, 122.0), -16.0, kA.y, px);
    float2 bB = bolt(q, float2(606.0, 236.0), float2(540.0, 302.0), 14.0, kB.y, px);
    float2 bC = bolt(q, float2(804.0, 318.0), float2(857.0, 282.0), -12.0, kC.y, px);
    float2 bD = bolt(q, float2(592.0, 452.0), float2(742.0, 494.0), 14.0, kD.y, px);
    float2 bE = bolt(q, float2(800.0, 352.0), float2(841.0, 360.0), -8.0, kE.y, px);
    float fA = kA.x * (0.72 + 0.28 * sin(kA.z * 150.0 + kA.y * 40.0));
    float fB = kB.x * (0.72 + 0.28 * sin(kB.z * 150.0 + kB.y * 40.0));
    float fC = kC.x * (0.72 + 0.28 * sin(kC.z * 150.0 + kC.y * 40.0));
    float fD = kD.x * (0.72 + 0.28 * sin(kD.z * 150.0 + kD.y * 40.0));
    float fE = kE.x * (0.72 + 0.28 * sin(kE.z * 150.0 + kE.y * 40.0));
    float bCore = bA.x * fA + bB.x * fB + bC.x * fC + bD.x * fD + bE.x * fE;
    float bHalo = bA.y * fA + bB.y * fB + bC.y * fC + bD.y * fD + bE.y * fE;
    col += float3(0.88, 0.80, 1.0) * (bCore * 0.82) + float3(0.46, 0.21, 1.0) * (bHalo * 0.30);

    // 4) Pulsing violet neon trim on the plinth (4 s pulse, 6 s chase).
    float2 e = (q - float2(660.0, 480.0)) / float2(124.0, 30.0);
    float er = length(e);
    float ea = atan(e.y, e.x);
    float ring = exp(-sq((er - 1.0) / 0.085));
    float bloom = exp(-sq((er - 1.0) / 0.34));
    float pulse = 0.60 + 0.40 * sin(TAU * t / 4.0 - 1.2);
    float chase = 0.62 + 0.38 * sin(ea * 2.0 - TAU * t / 6.0);
    col += float3(0.72, 0.36, 1.0) * (ring * pulse * chase) * (0.16 + 0.42 * vio);
    col += float3(0.50, 0.24, 0.95) * (bloom * (1.0 - 0.6 * yel) * (0.055 + 0.045 * sin(TAU * t / 6.0)));

    // 5) Drifting sparks and dust (crisp px-scaled cores).
    float box = smoothstep(425.0, 505.0, q.x) * smoothstep(30.0, 80.0, q.y) * (1.0 - smoothstep(560.0, 600.0, q.y));
    float3 mt = motes(q, t, px, 58.0, 1.0) + 0.62 * motes(q, t, px, 88.0, 4.3);
    col += mt * box * (0.35 + 0.65 * ui) * (0.40 + 0.70 * dark) * 0.46;

    col = clamp(col, 0.0, 1.0);
    return half4(col.r, col.g, col.b, 1.0);
}
"""

    const val FX_PLAYANOIR = """// playanoir.agsl - Ember Noir live FX for TailGunner (single AGSL RuntimeShader pass).
// Samples the baked 1052x600 stage through `base` (cover-crop, centred) and composes animated FX.
// Stage coordinates are stage pixels (1052 x 600, y down). Every time period divides 3600,
// so the program loops seamlessly when iTime wraps.

uniform shader base;
uniform float2 iResolution;   // output pixel resolution
uniform float2 uStageRes;     // 1052.0, 600.0
uniform float iTime;          // seconds, wraps at 3600

const float PI  = 3.14159265359;
const float TAU = 6.28318530718;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}
float hash21(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += float3(dot(p3, p3.yzx + 33.33));
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s;
}
float2 rot(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}
float sq(float x) { return x * x; }

// Travelling sheen band (wraps while decayed to zero, stays seamless).
float sweepBand(float s, float t, float period, float offset) {
    float u = fract(s - t / period + offset);
    return exp(-sq((u - 0.5) * 7.0));
}

// Hot ember / fissure pixels in the baked frame: strong red over blue, warm mid/high red, not the white-hot flare.
float emberMask(float3 c) {
    return smoothstep(0.20, 0.40, c.r - c.b) * smoothstep(0.34, 0.58, c.r) * (1.0 - smoothstep(0.55, 0.78, c.g));
}

// Rising ember sparks: two per column cell, each rises yBot -> yTop once per `dur`.
float3 riseSparks(float2 p, float t, float px, float cs, float seed, float yTop, float yBot, float dur) {
    float cx = p.x / cs + seed * 9.1;
    float id = floor(cx);
    float3 acc = float3(0.0);
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        float r1 = hash21(float2(id + seed * 3.7 + fk * 17.3, seed * 2.1 + fk * 5.3));
        float r2 = hash21(float2(id * 1.3 + fk * 7.7, seed + fk * 3.1 + 11.0));
        float r3 = hash21(float2(id + 41.0 + fk * 5.0, seed * 2.3 + fk + 0.7));
        float lane = 0.25 + 0.50 * hash21(float2(id * 0.7 + fk * 3.0 + 13.1, seed + 4.4));
        float life = fract(t / dur + r1);
        float y = mix(yBot, yTop, life);
        float x = (id - seed * 9.1 + lane) * cs + 8.0 * sin(TAU * t / 6.0 + r2 * 6.2832 + life * 3.0) * (0.35 + 0.65 * life);
        float env = smoothstep(0.0, 0.10, life) * (1.0 - smoothstep(0.68, 1.0, life));
        float tw = 0.65 + 0.35 * sin(TAU * t / 4.0 + r3 * 19.0);
        float rad = (0.70 + 0.85 * r3 * r3) * px;
        float2 d = p - float2(x, y);
        float q2 = (d.x * d.x * 1.5 + d.y * d.y * 0.62) / (rad * rad);
        float core = exp(-q2 * 1.7);
        float halo = exp(-q2 * 0.30) * 0.24;
        float3 tint = mix(float3(1.0, 0.40, 0.10), float3(1.0, 0.72, 0.32), r2);
        acc += tint * ((core + halo) * env * tw);
    }
    return acc;
}

half4 main(float2 fragCoord) {
    float2 res = iResolution;
    float t = iTime;
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);

    // Slow camera breathing: 24 s period, zoom 1.000 -> 1.008, centred.
    float zoom = 1.0 + 0.008 * (0.5 - 0.5 * cos(TAU * t / 24.0));
    float2 q = (fragCoord - 0.5 * res) / (scale * zoom) + 0.5 * uStageRes;
    float px = 1.0 / (scale * zoom);   // stage units per output pixel

    // Heat shimmer over the cluster: two-tap resample, rising ripple (3 s / 2 s).
    float heat = smoothstep(575.0, 620.0, q.x) * (1.0 - smoothstep(835.0, 885.0, q.x))
               * smoothstep(85.0, 150.0, q.y) * (1.0 - smoothstep(450.0, 495.0, q.y));
    float hx = sin(q.y * 0.085 - TAU * t / 3.0 + q.x * 0.012) + 0.5 * sin(q.y * 0.16 + TAU * t / 2.0 + 1.0);
    float hy = 0.6 * cos(q.y * 0.070 - TAU * t / 3.0 + 0.8);
    float4 src = float4(base.eval(q + float2(hx, hy) * (2.0 * heat)));
    float3 b = src.rgb;
    float3 col = b;

    // Left copy zone stays untouched until x >= ~380 and is fully active by x ~515.
    float ui = smoothstep(0.36, 0.49, q.x / uStageRes.x);

    // 1) Molten fissures: travelling pulse + slow breath, with cheap 4-tap emissive bloom.
    float em = emberMask(b);
    float4 t1 = float4(base.eval(q + float2(11.0, 7.0)));
    float4 t2 = float4(base.eval(q + float2(-11.0, 7.0)));
    float4 t3 = float4(base.eval(q + float2(11.0, -7.0)));
    float4 t4 = float4(base.eval(q + float2(-11.0, -7.0)));
    float bl = em + 0.8 * (emberMask(t1.rgb) + emberMask(t2.rgb) + emberMask(t3.rgb) + emberMask(t4.rgb));
    float fz = 1.0 - smoothstep(830.0, 880.0, q.x);
    float bloom = clamp(bl * 0.22, 0.0, 1.0) * fz;
    float pulse = 0.58 + 0.22 * sin(TAU * t / 6.0 - q.y * 0.030 + q.x * 0.008) + 0.20 * sin(TAU * t / 12.0 + 1.3);
    col += float3(1.0, 0.46, 0.14) * (bloom * pulse * 0.52);
    col += float3(1.0, 0.72, 0.36) * (em * fz * pulse * 0.24);

    // 2) Rising ember sparks (9 s / 8 s rise, 6 s sway, 4 s twinkle).
    float3 sp = riseSparks(q, t, px, 44.0, 1.0, 70.0, 500.0, 9.0)
              + 0.7 * riseSparks(q, t, px, 33.0, 4.7, 95.0, 480.0, 8.0);
    float sb = smoothstep(545.0, 600.0, q.x) * (1.0 - smoothstep(845.0, 895.0, q.x))
             * smoothstep(45.0, 90.0, q.y) * (1.0 - smoothstep(505.0, 545.0, q.y));
    col += sp * (sb * ui * 0.62);

    // 3) Soft cold specular sweep on the obsidian blades and drum (15 s).
    float lum = dot(b, float3(0.299, 0.587, 0.114));
    float obs = smoothstep(0.10, 0.22, lum) * (1.0 - smoothstep(0.55, 0.80, lum)) * (1.0 - 0.85 * em);
    float obox = smoothstep(555.0, 580.0, q.x) * (1.0 - smoothstep(845.0, 870.0, q.x))
               * smoothstep(100.0, 135.0, q.y) * (1.0 - smoothstep(505.0, 535.0, q.y));
    float s1 = (q.x * 0.86 + q.y * 0.50) / 560.0;
    float w = sweepBand(s1, t, 15.0, 0.25);
    float hw = w * w; hw = hw * hw * w;
    col += float3(0.62, 0.74, 0.95) * (obs * obox * (0.10 * w + 0.22 * hw));

    // 4) Slow curling smoke veils on the right, swirling around the flare (60 s / 90 s).
    float2 sd = q - float2(985.0, 305.0);
    float sl = length(sd);
    float2 sr1 = rot(sd, TAU * t / 60.0 + sl * 0.010);
    float2 sr2 = rot(sd, -TAU * t / 90.0 + 2.0 + sl * 0.008);
    float sn1 = fbm(sr1 * 0.0085 + float2(1.3, 4.7));
    float sn2 = fbm(sr2 * 0.0130 + float2(7.1, 2.3));
    float veil = smoothstep(0.42, 0.70, sn1) * 0.62 + smoothstep(0.46, 0.74, sn2) * 0.38;
    float2 qd = q - float2(998.0, 250.0);
    float sreg = exp(-(qd.x * qd.x / 5184.0 + qd.y * qd.y / 55225.0));
    float wsm = smoothstep(0.10, 0.26, b.r) * (1.0 - smoothstep(0.80, 0.98, b.r));
    col += float3(0.95, 0.50, 0.24) * (veil * sreg * (0.22 + 0.78 * wsm) * 0.090);

    // 5) Practical flare breathing: 8 s breath with 2.5 s inner flicker.
    float2 fd = q - float2(990.0, 322.0);
    float fr = 0.66 + 0.24 * sin(TAU * t / 8.0) + 0.10 * sin(TAU * t / 2.5 + 1.1);
    float fcore = exp(-(fd.x * fd.x * 0.010 + fd.y * fd.y * 0.16));
    float fstreak = exp(-(fd.x * fd.x * 0.00060 + fd.y * fd.y * 0.090));
    float fhalo = exp(-(fd.x * fd.x + fd.y * fd.y) * 0.00022);
    float fwide = exp(-(fd.x * fd.x + fd.y * fd.y) * 0.000055);
    col += float3(1.0, 0.58, 0.26) * (fr * (0.060 * fstreak + 0.065 * fhalo + 0.040 * fwide));
    col += float3(1.0, 0.86, 0.62) * (fr * 0.20 * fcore);

    col = clamp(col, 0.0, 1.0);
    return half4(col.r, col.g, col.b, 1.0);
}
"""

    const val FX_GILDEDEMBER = """// gildedember.agsl - Molten Gilt live FX for TailGunner (single AGSL RuntimeShader pass).
// Samples the baked 1052x600 stage through `base` (cover-crop, centred) and composes animated FX.
// Stage coordinates are stage pixels (1052 x 600, y down). Every time period divides 3600,
// so the program loops seamlessly when iTime wraps.

uniform shader base;
uniform float2 iResolution;   // output pixel resolution
uniform float2 uStageRes;     // 1052.0, 600.0
uniform float iTime;          // seconds, wraps at 3600

const float PI  = 3.14159265359;
const float TAU = 6.28318530718;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}

float hash21(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += float3(dot(p3, p3.yzx + 33.33));
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s;
}

float2 rot(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}

float sq(float x) { return x * x; }

// Liquid gold: warm mid/high luminance, g/r in a narrow band, blue suppressed (the crimson sphere fails g/r).
float goldMask(float3 c) {
    float r = c.r + 0.001;
    return smoothstep(0.46, 0.58, c.g / r) * (1.0 - smoothstep(0.36, 0.50, c.b / r)) * smoothstep(0.28, 0.50, c.r);
}

// Crimson lacquer sphere (saturated red, blue suppressed).
float redMask(float3 c) {
    return smoothstep(0.16, 0.34, c.r - c.g) * smoothstep(0.14, 0.30, c.r - c.b) * smoothstep(0.25, 0.45, c.r);
}

// Crisp drifting gold-dust mote, one per grid cell (radius scales with output px).
float3 motes(float2 p, float t, float px, float cs, float seed) {
    float2 g = p / cs + float2(seed * 13.7, seed * 5.3);
    float2 id = floor(g);
    float2 f = fract(g);
    float r1 = hash21(id + seed * 7.1);
    float r2 = hash21(id + seed * 3.3 + 19.7);
    float r3 = hash21(id + seed * 5.7 + 43.1);
    if (r3 < 0.50) {
        return float3(0.0);
    }
    float ph = r1 * TAU;
    float2 c = float2(0.5) + 0.30 * float2(sin(TAU * t / 36.0 + ph), cos(TAU * t / 24.0 + ph * 1.7 + r2 * 5.0));
    float2 d = (f - c) * cs;
    float tw = 0.55 + 0.45 * sin(TAU * t / 9.0 + r2 * 17.0 + ph);
    float rad = (0.75 + 0.95 * r2 * r2) * px;
    float q2 = dot(d, d) / (rad * rad);
    float core = exp(-q2 * 1.8);
    float halo = exp(-q2 * 0.32) * 0.22;
    float3 tint = mix(float3(1.0, 0.70, 0.32), float3(1.0, 0.90, 0.68), step(0.70, r1));
    return tint * (core + halo) * tw;
}

half4 main(float2 fragCoord) {
    float2 res = iResolution;
    float t = iTime;
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);

    // Slow camera breathing: 30 s period, zoom 1.000 -> 1.008, centred.
    float zoom = 1.0 + 0.008 * (0.5 - 0.5 * cos(TAU * t / 30.0));
    float2 q = (fragCoord - 0.5 * res) / (scale * zoom) + 0.5 * uStageRes;
    float px = 1.0 / (scale * zoom);   // stage units per output pixel

    // Subtle refraction wobble on gold: resample `base` with a small looping ripple, gold pixels only.
    float4 pre = float4(base.eval(q));
    float g0 = goldMask(pre.rgb);
    float wobX = sin(q.y * 0.055 + TAU * t / 9.0) + 0.45 * sin(q.x * 0.085 - TAU * t / 6.0 + 1.7);
    float wobY = cos(q.x * 0.050 - TAU * t / 9.0) + 0.45 * sin(q.y * 0.075 + TAU * t / 6.0 + 0.6);
    float4 src = float4(base.eval(q + float2(wobX, wobY) * (2.0 * g0)));

    float3 b = src.rgb;
    float3 col = b;

    // Left copy zone stays untouched until x >= ~380 and is fully active by x ~515.
    float ui = smoothstep(0.36, 0.49, q.x / uStageRes.x);
    float dark = 1.0 - smoothstep(0.10, 0.26, max(b.r, max(b.g, b.b)));
    float gold = goldMask(b);
    float red = redMask(b);

    // 1) Syrupy molten flow and travelling highlights around the gold crescent (24 s / 18 s).
    float2 dc = q - float2(670.0, 322.0);
    float ar = length(dc);
    float ang = atan(dc.y, dc.x);
    float flow = 0.5 + 0.5 * cos(2.0 * ang - TAU * t / 24.0 + ar * 0.030);
    float sheen = flow * flow * flow * flow;
    float hot = sheen * sheen * sheen;
    float ripple = 0.5 + 0.5 * cos(5.0 * ang + TAU * t / 18.0 - ar * 0.045);
    col += float3(1.0, 0.74, 0.34) * gold * (0.10 * sheen + 0.05 * ripple);
    col += float3(1.0, 0.88, 0.62) * gold * (0.28 * hot);

    // 2) Moving clearcoat glint on the crimson sphere (12 s loop).
    float2 sc = float2(665.0, 313.0);
    float sr = length(q - sc);
    float onSphere = red * (1.0 - smoothstep(88.0, 100.0, sr));
    float ga = TAU * t / 12.0;
    float2 gc = sc + float2(44.0 * cos(ga) - 14.0, -44.0 + 26.0 * sin(ga));
    float2 gd = (q - gc) / float2(36.0, 11.0);
    float glint = exp(-dot(gd, gd) * 1.15);
    col += float3(1.0, 0.86, 0.76) * onSphere * (0.22 * glint + 0.30 * glint * glint * glint);

    // 3) Gentle warm halo breathing (15 s).
    float r2 = length(q - float2(668.0, 305.0));
    float halo = exp(-r2 * r2 * 0.000021);
    float hb = 0.5 + 0.5 * cos(TAU * t / 15.0);
    col += float3(1.0, 0.52, 0.24) * halo * (0.042 + 0.040 * hb) * (0.30 + 0.70 * dark) * (0.25 + 0.75 * ui);

    // 4) Warm gold-dust motes drifting through the light (36 s / 24 s drift, 9 s twinkle).
    float box = smoothstep(425.0, 505.0, q.x) * smoothstep(30.0, 80.0, q.y) * (1.0 - smoothstep(555.0, 598.0, q.y));
    float3 dust = motes(q, t, px, 54.0, 2.0) + 0.60 * motes(q, t, px, 84.0, 7.7);
    col += dust * box * (0.38 + 0.72 * dark) * (0.40 + 0.60 * ui) * 0.50;

    col = clamp(col, 0.0, 1.0);
    return half4(col.r, col.g, col.b, 1.0);
}
"""

    const val FX_BRONZEPATINA = """// bronzepatina.agsl - Relic Bronze live FX for TailGunner (single AGSL RuntimeShader pass).
// Samples the baked 1052x600 stage through `base` (cover-crop, centred) and composes animated FX.
// Stage coordinates are stage pixels (1052 x 600, y down). Every time period divides 3600,
// so the program loops seamlessly when iTime wraps.

uniform shader base;
uniform float2 iResolution;   // output pixel resolution
uniform float2 uStageRes;     // 1052.0, 600.0
uniform float iTime;          // seconds, wraps at 3600

const float PI  = 3.14159265359;
const float TAU = 6.28318530718;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}

float hash21(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += float3(dot(p3, p3.yzx + 33.33));
    return fract((p3.x + p3.y) * p3.z);
}

float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s;
}

float2 rot(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}

float sq(float x) { return x * x; }

// Crisp drifting museum-dust mote, one per grid cell (radius scales with output px).
float3 motes(float2 p, float t, float px, float cs, float seed) {
    float2 g = p / cs + float2(seed * 13.7, seed * 5.3);
    float2 id = floor(g);
    float2 f = fract(g);
    float r1 = hash21(id + seed * 7.1);
    float r2 = hash21(id + seed * 3.3 + 19.7);
    float r3 = hash21(id + seed * 5.7 + 43.1);
    if (r3 < 0.52) {
        return float3(0.0);
    }
    float ph = r1 * TAU;
    float2 c = float2(0.5) + 0.30 * float2(sin(TAU * t / 36.0 + ph), cos(TAU * t / 24.0 + ph * 1.7 + r2 * 5.0));
    float2 d = (f - c) * cs;
    float tw = 0.55 + 0.45 * sin(TAU * t / 12.0 + r2 * 17.0 + ph);
    float rad = (0.75 + 0.95 * r2 * r2) * px;
    float q2 = dot(d, d) / (rad * rad);
    float core = exp(-q2 * 1.8);
    float halo = exp(-q2 * 0.32) * 0.22;
    float3 tint = mix(float3(1.0, 0.74, 0.44), float3(1.0, 0.89, 0.68), step(0.70, r1));
    return tint * (core + halo) * tw;
}

half4 main(float2 fragCoord) {
    float2 res = iResolution;
    float t = iTime;
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);

    // Slow camera breathing: 30 s period, zoom 1.000 -> 1.007, centred.
    float zoom = 1.0 + 0.007 * (0.5 - 0.5 * cos(TAU * t / 30.0));
    float2 q = (fragCoord - 0.5 * res) / (scale * zoom) + 0.5 * uStageRes;
    float px = 1.0 / (scale * zoom);   // stage units per output pixel

    float4 src = float4(base.eval(q));
    float3 b = src.rgb;
    float3 col = b;

    // Left copy zone stays untouched until x >= ~380 and is fully active by x ~515.
    float ui = smoothstep(0.36, 0.49, q.x / uStageRes.x);
    float dark = 1.0 - smoothstep(0.10, 0.30, max(b.r, max(b.g, b.b)));

    // Base-derived material masks: verdigris teal and warm bronze.
    float patina = smoothstep(0.03, 0.14, b.g - b.r) * smoothstep(0.16, 0.30, b.g);
    float bronze = smoothstep(0.06, 0.16, b.r - b.b) * smoothstep(0.03, 0.09, b.g - b.b) * smoothstep(0.24, 0.44, b.r);
    float metal = max(patina, bronze);

    // 1) Slow rotating glints around the armillary rings; motion implies rotation.
    //    Outer ring 48 s/rev (2 lobes), middle ring 3 lobes / 20 s pattern, inner ring 30 s pattern.
    float2 dA = q - float2(690.0, 262.0);
    float rr = length(dA);
    float ang = atan(dA.y, dA.x);
    float l1 = 0.5 + 0.5 * cos(2.0 * ang - TAU * t / 24.0 + 0.6);
    float l2 = 0.5 + 0.5 * cos(3.0 * ang + TAU * t / 20.0 + 1.7);
    float l3 = 0.5 + 0.5 * cos(2.0 * ang - TAU * t / 30.0 + 4.1);
    float q1 = l1 * l1;
    float q3 = l3 * l3;
    float g1 = exp(-sq((rr - 141.0) / 6.0)) * q1 * q1 * q1 * q1;
    float g2 = exp(-sq((rr - 108.0) / 5.0)) * pow(l2, 10.0);
    float g3 = exp(-sq((rr - 80.0) / 4.5)) * q3 * q3 * q3 * q3;
    // Equator band (diagonal bar) glint sliding end to end (36 s, ping-pong).
    float2 e0 = float2(552.0, 205.0);
    float2 e1 = float2(800.0, 282.0);
    float2 eb = e1 - e0;
    float eh = clamp(dot(q - e0, eb) / dot(eb, eb), 0.0, 1.0);
    float2 ep = q - (e0 + eb * eh);
    float eh0 = 0.5 + 0.42 * sin(TAU * t / 36.0 + 2.0);
    float g4 = exp(-dot(ep, ep) * 0.045) * exp(-sq((eh - eh0) / 0.15));
    float glint = (g1 + 0.85 * g2 + 0.75 * g3 + 0.90 * g4) * (0.25 + 0.75 * metal);
    col += float3(1.0, 0.84, 0.58) * (glint * 0.55);

    // Soft wide bloom hugging the lit metal.
    float gs = exp(-sq((rr - 141.0) / 12.0)) * l1 * l1 + 0.7 * exp(-sq((rr - 108.0) / 10.0)) * l2 * l2;
    col += float3(1.0, 0.78, 0.50) * (gs * metal * 0.09);

    // 2) Breathing verdigris glow (12 s), teal haze and right-hand panel sheen (18 s).
    float vp = 0.5 + 0.5 * sin(TAU * t / 12.0);
    col += float3(0.24, 0.84, 0.70) * patina * (0.035 + 0.075 * vp);
    float aura = exp(-rr * rr * 0.000060) * dark * ui;
    col += float3(0.16, 0.70, 0.62) * aura * (0.040 + 0.035 * sin(TAU * t / 12.0 - 0.9));
    float panel = smoothstep(915.0, 960.0, q.x);
    float psheen = 0.5 + 0.5 * sin(TAU * t / 18.0 + q.y * 0.012 - 1.0);
    col += float3(0.20, 0.78, 0.70) * panel * (0.030 + 0.045 * psheen);

    // 3) Slow sweeping warm museum spotlight (24 s) with a soft pool over the plinth.
    float bx = 640.0 + 190.0 * sin(TAU * t / 24.0);
    float sx = q.x + (q.y - 290.0) * 0.36;
    float beam = exp(-sq((sx - bx) / 100.0)) * exp(-sq((q.y - 280.0) / 240.0));
    float pool = exp(-sq((q.x - bx) / 130.0)) * exp(-sq((q.y - 462.0) / 95.0));
    float lit = clamp(beam + pool * 0.8, 0.0, 1.0);
    col += float3(1.0, 0.70, 0.40) * (beam * 0.090 + pool * 0.060) * (0.22 + 0.78 * ui) * (0.35 + 0.65 * dark);

    // 4) Drifting museum dust motes catching the warm light (36 s / 24 s drift, 12 s twinkle).
    float box = smoothstep(425.0, 500.0, q.x) * smoothstep(25.0, 75.0, q.y) * (1.0 - smoothstep(565.0, 600.0, q.y));
    float3 dust = motes(q, t, px, 60.0, 2.0) + 0.60 * motes(q, t, px, 92.0, 6.1);
    col += dust * box * (0.45 + 0.55 * lit) * (0.45 + 0.65 * dark) * (0.40 + 0.60 * ui) * 0.50;

    col = clamp(col, 0.0, 1.0);
    return half4(col.r, col.g, col.b, 1.0);
}
"""

    const val FX_ASHFALL = """// ashfall.agsl - Moss & Ash live FX for TailGunner (single AGSL RuntimeShader pass).
// Samples the baked 1052x600 stage through `base` (cover-crop, centred) and composes animated FX.
// Stage coordinates are stage pixels (1052 x 600, y down). Every time period divides 3600,
// so the program loops seamlessly when iTime wraps.

uniform shader base;
uniform float2 iResolution;   // output pixel resolution
uniform float2 uStageRes;     // 1052.0, 600.0
uniform float iTime;          // seconds, wraps at 3600

const float PI  = 3.14159265359;
const float TAU = 6.28318530718;

float hash11(float n) {
    return fract(sin(n * 127.1 + 311.7) * 43758.5453123);
}
float hash21(float2 p) {
    float3 p3 = fract(p.xyx * 0.1031);
    p3 += float3(dot(p3, p3.yzx + 33.33));
    return fract((p3.x + p3.y) * p3.z);
}
float vnoise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + float2(1.0, 0.0));
    float c = hash21(i + float2(0.0, 1.0));
    float d = hash21(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}
float fbm(float2 p) {
    float s = 0.0;
    float a = 0.5;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(0.8 * p.x - 0.6 * p.y, 0.6 * p.x + 0.8 * p.y) * 2.03 + float2(17.1, 9.2);
        a *= 0.5;
    }
    return s;
}
float2 rot(float2 p, float a) {
    float c = cos(a);
    float s = sin(a);
    return float2(c * p.x - s * p.y, s * p.x + c * p.y);
}
float sq(float x) { return x * x; }

// Drifting mist: fbm sampled on a slowly revolving cylinder, so the time loop closes exactly (period divides 3600).
float mist(float2 q, float t, float period, float phase, float2 sc, float seed) {
    float th = TAU * t / period + phase + q.x * sc.x;
    float2 p = float2(cos(th) * 0.62 + seed * 2.7, sin(th) * 0.62 + q.y * sc.y + seed);
    return fbm(p);
}

// Floating ash mote, one per grid cell (px-scaled radius, slow Lissajous drift 60 s / 45 s, 18 s twinkle).
float3 motes(float2 p, float t, float px, float cs, float seed) {
    float2 g = p / cs + float2(seed * 13.7, seed * 5.3);
    float2 id = floor(g);
    float2 f = fract(g);
    float r1 = hash21(id + seed * 7.1);
    float r2 = hash21(id + seed * 3.3 + 19.7);
    float r3 = hash21(id + seed * 5.7 + 43.1);
    if (r3 < 0.58) {
        return float3(0.0);
    }
    float ph = r1 * TAU;
    float2 c = float2(0.5) + 0.30 * float2(sin(TAU * t / 60.0 + ph), cos(TAU * t / 45.0 + ph * 1.7 + r2 * 5.0));
    float2 d = (f - c) * cs;
    float tw = 0.55 + 0.45 * sin(TAU * t / 18.0 + r2 * 17.0 + ph);
    float rad = (0.60 + 0.80 * r2 * r2) * px;
    float q2 = dot(d, d) / (rad * rad);
    float core = exp(-q2 * 1.9);
    float halo = exp(-q2 * 0.34) * 0.20;
    float3 tint = mix(float3(0.72, 0.80, 0.78), float3(0.86, 0.90, 0.84), step(0.65, r1));
    return tint * ((core + halo) * tw);
}

// Falling ash flakes: two per column cell, each falls yTop -> yBot once per `dur`, swaying and tumbling.
float3 fallAsh(float2 p, float t, float px, float cs, float seed, float yTop, float yBot, float dur) {
    float cx = p.x / cs + seed * 7.3;
    float id = floor(cx);
    float3 acc = float3(0.0);
    for (int k = 0; k < 2; k++) {
        float fk = float(k);
        float r1 = hash21(float2(id + seed * 2.9 + fk * 13.7, seed + fk * 4.1 + 3.3));
        float r2 = hash21(float2(id * 1.7 + fk * 5.9, seed * 1.9 + fk + 17.0));
        float r3 = hash21(float2(id + 23.0 + fk * 8.1, seed * 3.1 + fk + 0.4));
        float lane = 0.22 + 0.56 * hash21(float2(id * 0.6 + fk * 2.7 + 9.1, seed + 6.2));
        float life = fract(t / dur + r1);
        float y = mix(yTop, yBot, life);
        float x = (id - seed * 7.3 + lane) * cs + 12.0 * sin(TAU * t / 9.0 + r2 * 6.2832 + life * 2.0) * (0.4 + 0.6 * life);
        float env = smoothstep(0.0, 0.12, life) * (1.0 - smoothstep(0.80, 1.0, life));
        float rad = (0.55 + 0.75 * r3 * r3) * px;
        float2 d = p - float2(x, y);
        float ca = cos(life * 5.0 + r2 * 6.2832);
        float sa = sin(life * 5.0 + r2 * 6.2832);
        float2 dr = float2(ca * d.x - sa * d.y, sa * d.x + ca * d.y);
        float q2 = (dr.x * dr.x * 1.25 + dr.y * dr.y * 0.72) / (rad * rad);
        float core = exp(-q2 * 1.9);
        float halo = exp(-q2 * 0.34) * 0.20;
        float tw = 0.70 + 0.30 * sin(TAU * t / 6.0 + r3 * 13.0);
        acc += float3(0.80, 0.86, 0.84) * ((core + halo) * env * tw * (0.55 + 0.45 * r2));
    }
    return acc;
}

half4 main(float2 fragCoord) {
    float2 res = iResolution;
    float t = iTime;
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);

    // Slow camera breathing: 30 s period, zoom 1.000 -> 1.0065, centred.
    float zoom = 1.0 + 0.0065 * (0.5 - 0.5 * cos(TAU * t / 30.0));
    float2 q = (fragCoord - 0.5 * res) / (scale * zoom) + 0.5 * uStageRes;
    float px = 1.0 / (scale * zoom);   // stage units per output pixel

    float4 src = float4(base.eval(q));
    float3 b = src.rgb;
    float3 col = b;

    // Left copy zone stays untouched until x >= ~380 and is fully active by x ~515.
    float ui = smoothstep(0.36, 0.49, q.x / uStageRes.x);
    float lum = dot(b, float3(0.299, 0.587, 0.114));
    float air = 1.0 - smoothstep(0.26, 0.50, lum);   // open misty air vs solid stone
    float cairn = smoothstep(545.0, 585.0, q.x) * (1.0 - smoothstep(800.0, 840.0, q.x))
                * smoothstep(85.0, 115.0, q.y) * (1.0 - smoothstep(465.0, 495.0, q.y));

    // 1) Soft moving light shafts: "/" bands drifting across the mist (60 s / 90 s).
    float s = q.x + q.y * 0.80;
    float b1 = 0.5 + 0.5 * sin(s * 0.015 - TAU * t / 60.0 + 0.4);
    float b2 = 0.5 + 0.5 * sin(s * 0.025 + TAU * t / 90.0 + 2.0);
    float shaft = b1 * b1 * b1 * 0.62 + b2 * b2 * b2 * 0.38;
    float sy = smoothstep(20.0, 150.0, q.y) * (1.0 - 0.55 * smoothstep(330.0, 580.0, q.y));
    float lightAir = (0.40 + 0.60 * air) * ui * sy;
    col += float3(0.82, 0.88, 0.78) * (shaft * lightAir * 0.056);

    // 2) Multi-layer drifting mist veils (120 s / 90 s / 180 s).
    float m1 = mist(q, t, 120.0, 0.0, float2(0.010, 0.006), 1.0);
    float m2 = mist(q, t, 90.0, 2.1, float2(0.017, 0.011), 4.3);
    float m3 = mist(q, t, 180.0, 4.4, float2(0.007, 0.013), 7.9);
    float v1 = smoothstep(0.44, 0.74, m1);
    float v2 = smoothstep(0.46, 0.76, m2);
    float v3 = smoothstep(0.42, 0.72, m3);
    float mistVis = (0.55 + 0.45 * air) * ui;
    col += float3(0.58, 0.68, 0.64) * (v1 * (0.060 + 0.045 * shaft) * mistVis * (0.55 + 0.45 * smoothstep(120.0, 420.0, q.y)));
    col += float3(0.66, 0.74, 0.70) * (v2 * 0.040 * mistVis);
    // low ground fog hugging the slate slab
    float low = smoothstep(410.0, 500.0, q.y) * (1.0 - smoothstep(545.0, 600.0, q.y)) * smoothstep(390.0, 520.0, q.x);
    col += float3(0.62, 0.72, 0.68) * (v3 * low * 0.075 * ui);

    // 3) Gentle moss glimmer (15 s shimmer) + tiny dew / spore glints on moss only.
    float moss = smoothstep(0.035, 0.070, b.g - b.b) * smoothstep(0.02, 0.05, b.g - b.r) * smoothstep(0.16, 0.26, b.g) * cairn;
    float mn = vnoise(q * 0.035 + float2(3.0, 9.0));
    float glim = smoothstep(0.25, 0.9, 0.5 + 0.5 * sin(TAU * t / 15.0 + mn * 6.0 - q.x * 0.010 - q.y * 0.014));
    col += float3(0.56, 0.84, 0.46) * (moss * (0.045 + 0.115 * glim));
    float3 dew = motes(q, t, px, 27.0, 3.1);
    col += dew * (moss * 0.52);

    // 4) Falling and floating ash flakes (fall 24 s / 30 s, sway 9 s; float 60 s / 45 s).
    float3 fall = fallAsh(q, t, px, 52.0, 1.0, 20.0, 560.0, 24.0) + 0.65 * fallAsh(q, t, px, 74.0, 3.4, 20.0, 560.0, 30.0);
    float3 flt = motes(q, t, px, 66.0, 5.2) + 0.6 * motes(q, t, px, 96.0, 8.8);
    float pbox = smoothstep(420.0, 500.0, q.x) * smoothstep(15.0, 60.0, q.y) * (1.0 - smoothstep(560.0, 600.0, q.y));
    float lit = 0.55 + 0.45 * shaft;
    col += (fall * 0.62 + flt * 0.42) * (pbox * ui * (0.55 + 0.45 * air) * lit);

    col = clamp(col, 0.0, 1.0);
    return half4(col.r, col.g, col.b, 1.0);
}
"""

}
