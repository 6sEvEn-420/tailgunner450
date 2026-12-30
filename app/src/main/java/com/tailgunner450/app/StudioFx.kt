package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.util.Log
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import com.tailgunner450.app.ui.LocalReduceMotion
import kotlin.math.roundToInt

/**
 * Live AGSL FX layer for the baked studio themes and Blue Hour's Twilight Wing.
 *
 * Every theme starts from its crisp baked stage (1052x600 for the nine studios, 526x300 Blue Hour
 * frame or 1052x600 Blue Hour stage) and runs one cheap full-frame AGSL pass that samples the base
 * image (`uniform shader base`) and adds its own choreographed motion: molten flows, ember drift,
 * electric arcs, caustic/aurora shimmer, floating dust and light sweeps. Nothing here raymarches;
 * the heavy studio lighting stays baked, so the 6 fps dash encoder and the ~12 fps phone hero stay
 * well within budget. Software canvases, reduced motion and a missing/failed shader fall back to
 * the still image.
 */
object StudioFx {
    const val TAG = "StudioFx"
    const val STATIC_TIME = 2.4f

    /** UI hero/preview step: ~12 fps, matching Liquid Chrome. */
    const val FRAME_STEP_NANOS = 83_000_000L

    private const val PRELUDE = """uniform shader base;
uniform float2 iResolution;
uniform float2 uStageRes;
uniform float iTime;

const float PI = 3.14159265;
const float TAU = 6.28318530718;

float2x2 rot(float a) { float c = cos(a), s = sin(a); return float2x2(c, -s, s, c); }

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float vnoise(float2 p) {
    float2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(
        mix(hash21(i), hash21(i + float2(1.0, 0.0)), f.x),
        mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), f.x),
        f.y
    );
}

float fbm(float2 p) {
    float s = 0.0, a = 0.52;
    for (int i = 0; i < 4; i++) {
        s += a * vnoise(p);
        p = float2(p.x * 1.72 - p.y * 1.24, p.x * 1.24 + p.y * 1.72) + float2(3.1, 7.7);
        a *= 0.5;
    }
    return s;
}

float luma(float3 c) { return dot(c, float3(0.299, 0.587, 0.114)); }

float2 coverStage(float2 fc, float2 res) {
    float scale = max(res.x / uStageRes.x, res.y / uStageRes.y);
    float2 vis = res / scale;
    float2 off = (uStageRes - vis) * 0.5;
    return off + (fc / res) * vis;
}

float segDist(float2 p, float2 a, float2 b) {
    float2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / max(dot(ba, ba), 1e-5), 0.0, 1.0);
    return length(pa - ba * h);
}

float4 baseAt(float2 sp) {
    half4 hb = base.eval(clamp(sp, float2(0.0), uStageRes - float2(1.0)));
    return float4(float(hb.r), float(hb.g), float(hb.b), float(hb.a));
}

float2 zoomAbout(float2 sp, float zoom) {
    return (sp - 0.5 * uStageRes) * zoom + 0.5 * uStageRes;
}
"""

    // ------------------------------------------------------------------ theme bodies






    private const val ACID_BODY = """
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float2 uv0 = stage / uStageRes;
    float t = iTime;
    float zoom = 1.010 + 0.0040 * sin(t * TAU / 24.0);
    float2 sp = zoomAbout(stage, zoom);
    // swaying projected leaf shadows on the glasshouse wall
    sp.x += sin(t * TAU / 12.0 + uv0.y * 7.0) * 1.5 * smoothstep(0.42, 0.62, uv0.x);
    float4 src = baseAt(sp);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;

    float lime = smoothstep(0.56, 0.86, c.g) * smoothstep(0.46, 0.80, c.r) * (1.0 - smoothstep(0.22, 0.46, c.b));
    float leaf = smoothstep(0.10, 0.34, c.g - c.r) * smoothstep(0.16, 0.42, c.g);
    float blue = smoothstep(0.10, 0.34, c.b - c.g * 0.8) * smoothstep(0.22, 0.52, c.b);

    // lime blade carries a moving energy pulse
    float along = uv.x - uv.y * 0.9;
    float pulse = pow(0.5 + 0.5 * sin(along * 13.0 - t * TAU / 2.4), 5.0);
    float breathe = 0.78 + 0.22 * sin(t * TAU / 4.0);
    c += lime * float3(0.68, 1.0, 0.34) * (0.32 + 0.70 * pulse) * breathe;
    c += lime * float3(0.95, 1.0, 0.76) * pow(pulse, 2.0) * 0.55;

    // travelling halo packet along the slash segment
    float sd = segDist(uv * float2(1.753, 1.0), float2(0.575, 0.625) * float2(1.753, 1.0), float2(0.795, 0.325) * float2(1.753, 1.0));
    float halo = exp(-sd * sd / 0.0016);
    float packet = exp(-pow((along - (0.16 + 0.50 * fract(t / 3.6))) / 0.080, 2.0));
    c += float3(0.55, 1.0, 0.25) * halo * (0.18 + 0.55 * packet) * breathe;

    // cool caustics sliding over the blown emerald fronds
    float caustN = fbm(float2(uv.x * 7.0 + t * 0.11, uv.y * 6.0 - t * 0.085) + float2(5.0, 2.0));
    float caust = pow(0.5 + 0.5 * sin(uv.x * 13.0 + uv.y * 10.0 + t * TAU / 4.8 + caustN * 4.0), 6.0);
    c += leaf * float3(0.22, 0.70, 0.32) * caust * 0.50;
    c += leaf * float3(0.35, 0.95, 0.55) * pow(caust, 2.0) * 0.18;

    // cobalt crystal base breathes
    float bp = 0.55 + 0.45 * sin(t * TAU / 3.6 + uv.y * 14.0);
    c += blue * float3(0.14, 0.44, 1.0) * bp * 0.48;
    c += blue * float3(0.45, 0.72, 1.0) * pow(bp, 3.0) * 0.22;

    // greenhouse wall mist
    float wall = smoothstep(0.40, 0.55, uv.x) * (1.0 - smoothstep(0.10, 0.34, c.g - c.r));
    float hazeN = fbm(float2(uv.x * 2.6 - t * 0.05, uv.y * 2.2 + t * 0.03) + 7.0);
    c += float3(0.06, 0.20, 0.12) * smoothstep(0.45, 0.82, hazeN) * wall * 0.35 * (0.75 + 0.25 * sin(t * TAU / 8.0));

    // floating glowing spores
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float sx = 0.44 + 0.48 * hash21(float2(fi, 2.1));
        float ph = fract(hash21(float2(fi, 6.7)) + t / 24.0);
        float sy = 0.88 - 0.74 * ph;
        float2 dp = (uv - float2(sx + 0.03 * sin(t * TAU / 8.0 + fi * 2.2), sy)) * float2(1.753, 1.0);
        float rr = 0.0028 + 0.0042 * hash21(float2(fi, 4.6));
        float glow = exp(-dot(dp, dp) / (rr * rr * 2.0));
        float tw = 0.45 + 0.55 * sin(t * (1.6 + hash21(float2(fi, 3.5)) * 2.4) + fi * 3.1);
        float3 tint = mix(float3(0.62, 1.0, 0.30), float3(0.25, 0.62, 1.0), step(0.55, hash21(float2(fi, 1.1))));
        c += tint * glow * smoothstep(0.0, 0.12, ph) * smoothstep(1.0, 0.84, ph) * tw * 0.55;
    }
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private const val SCARLET_BODY = """
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float2 uv0 = stage / uStageRes;
    float t = iTime;
    float zoom = 1.010 + 0.0040 * sin(t * TAU / 20.0);
    float2 sp = zoomAbout(stage, zoom);
    // heat shimmer over the right half / below the wing
    float heat = smoothstep(0.38, 0.58, uv0.x) * smoothstep(0.24, 0.50, uv0.y) * (1.0 - smoothstep(0.86, 0.98, uv0.x));
    float wob = sin(uv0.y * 96.0 - t * TAU / 1.8 + uv0.x * 34.0) * 1.35 * heat;
    sp.x += wob;
    sp.y += sin(uv0.x * 62.0 + t * TAU / 2.4) * 0.70 * heat * smoothstep(0.36, 0.85, uv0.y);
    float4 src = baseAt(sp);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;

    float redMask = smoothstep(0.18, 0.48, c.r - max(c.g * 0.86, c.b * 0.90)) * smoothstep(0.18, 0.52, c.r);
    // diagonal redline streak: passes ~(0.238,0.667) -> (0.950,0.300)
    float ly = 0.667 - 0.515 * (uv.x - 0.238);
    float ld = abs(uv.y - ly);
    float lineMask = exp(-ld * ld / 0.00042) * smoothstep(0.20, 0.30, uv.x) * (1.0 - smoothstep(0.94, 1.02, uv.x));

    // a hot red pulse runs left to right along the line every 6 s
    float tt = fract(t / 6.0);
    float px = mix(0.24, 1.04, tt);
    float packet = exp(-pow((uv.x - px) / 0.065, 2.0));
    float packetSharp = exp(-pow((uv.x - px) / 0.024, 2.0));
    c += (redMask * 0.78 + lineMask * 0.55) * float3(1.0, 0.24, 0.11) * packet * 0.72;
    c += lineMask * float3(1.0, 0.82, 0.70) * packetSharp * 1.15;
    c += redMask * float3(1.0, 0.22, 0.12) * (0.16 + 0.15 * sin(t * TAU / 4.0));

    // specular sweep across the carbon aero vane and titanium lip
    float sweepPos = 0.50 + 0.26 * sin(t * TAU / 12.0);
    float coord = uv.x * 0.9 - uv.y * 0.7;
    float sweep = exp(-pow((coord - (sweepPos * 0.9 - 0.35 * 0.7)) / 0.13, 2.0));
    float wingRegion = smoothstep(0.44, 0.54, uv.x) * smoothstep(0.20, 0.30, uv.y) * (1.0 - smoothstep(0.62, 0.74, uv.y));
    float bright = smoothstep(0.16, 0.62, luma(c));
    c += bright * wingRegion * float3(0.86, 0.93, 1.0) * sweep * 0.38;

    // red bay glow breathes behind the wing
    float2 hp = (uv - float2(0.84, 0.64)) * float2(1.20, 1.0);
    float halo = exp(-dot(hp, hp) * 3.2);
    c += float3(0.54, 0.05, 0.05) * halo * (0.07 + 0.08 * sin(t * TAU / 6.0));
    c *= 1.0 + 0.03 * sin(t * TAU / 6.0) * smoothstep(0.35, 0.95, uv.x);

    // sparks trailing off the hot streak
    for (int i = 0; i < 10; i++) {
        float fi = float(i);
        float bx = 0.34 + 0.56 * hash21(float2(fi, 2.9));
        float ph = fract(hash21(float2(fi, 6.1)) + t / 18.0);
        float sx = bx + 0.06 * (ph - 0.5) + 0.02 * sin(t * TAU / 7.0 + fi * 2.0);
        float sy = 0.667 - 0.515 * (bx - 0.238) - 0.10 * ph - 0.02 * sin(fi * 3.0);
        float2 dp = (uv - float2(sx, sy)) * float2(1.753, 1.0);
        float rr = 0.0024 + 0.0034 * hash21(float2(fi, 4.2));
        float glow = exp(-dot(dp, dp) / (rr * rr * 2.0));
        float tw = 0.45 + 0.55 * sin(t * (1.5 + hash21(float2(fi, 3.1)) * 2.0) + fi * 3.4);
        c += mix(float3(1.0, 0.30, 0.18), float3(1.0, 0.78, 0.62), hash21(float2(fi, 8.8)))
           * glow * smoothstep(0.0, 0.12, ph) * smoothstep(1.0, 0.80, ph) * tw * 0.52;
    }
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private const val GRAPHITE_BODY = """
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float t = iTime;
    float zoom = 1.008 + 0.0030 * sin(t * TAU / 30.0);
    float2 sp = zoomAbout(stage, zoom);
    float4 src = baseAt(sp);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;

    float redMask = smoothstep(0.08, 0.34, c.r - max(c.g, c.b)) * smoothstep(0.12, 0.40, c.r);

    // travelling ECG packet moves across the monolith every 7.2 s
    float prog = fract(t / 7.2);
    float centerX = 0.50 + 0.32 * prog;
    float packet = exp(-pow((uv.x - centerX) / 0.055, 2.0));
    float corePack = exp(-pow((uv.x - centerX) / 0.020, 2.0));
    c += redMask * float3(1.0, 0.16, 0.12) * (0.26 + 0.85 * packet);
    c += redMask * float3(1.0, 0.82, 0.78) * corePack * 0.95;

    // double-thump heartbeat glow across all red geometry
    float beatPhase = fract(t / 1.2);
    float beat = exp(-pow((beatPhase - 0.12) / 0.045, 2.0)) + 0.62 * exp(-pow((beatPhase - 0.30) / 0.052, 2.0));
    c += redMask * float3(1.0, 0.20, 0.15) * beat * 0.34;

    // dial running lights around the machined centre
    float2 dp = (uv - float2(0.677, 0.525)) * float2(1.753, 1.0);
    float rad = length(dp);
    float ang = atan(dp.y, dp.x);
    float dial = exp(-pow((rad - 0.088) / 0.030, 2.0));
    float dialLights = pow(0.5 + 0.5 * sin(ang * 2.0 - t * TAU / 4.0), 6.0) * dial;
    c += float3(1.0, 0.20, 0.15) * dialLights * 0.48;
    c += float3(1.0, 0.62, 0.55) * pow(dialLights, 3.0) * 0.35;

    // faint red scanner descending over the graphite block
    float monMask = smoothstep(0.545, 0.575, uv.x) * (1.0 - smoothstep(0.745, 0.775, uv.x))
                  * smoothstep(0.24, 0.30, uv.y) * (1.0 - smoothstep(0.90, 0.94, uv.y));
    float scanY = 0.29 + 0.58 * fract(t / 12.0);
    float scan = exp(-pow((uv.y - scanY) / 0.006, 2.0));
    c += monMask * float3(1.0, 0.24, 0.18) * scan * 0.11;

    // sparse telemetry blips blinking on the blueprint grid
    float2 gc = floor(uv * float2(14.0, 8.0));
    float2 gf = fract(uv * float2(14.0, 8.0));
    float pick = step(0.80, hash21(gc + 3.7));
    float ph = hash21(gc + 11.3);
    float tw = pow(0.5 + 0.5 * sin(t * TAU / 3.6 + ph * TAU), 10.0);
    float point = exp(-dot(gf - 0.5, gf - 0.5) * 900.0);
    float wall = smoothstep(0.40, 0.52, uv.x) * (1.0 - monMask);
    c += float3(1.0, 0.28, 0.20) * pick * tw * point * wall * 0.40;

    // cold light strips breathe softly
    float cool = smoothstep(0.30, 0.70, luma(c)) * (1.0 - smoothstep(0.04, 0.22, c.r - c.b));
    c += float3(0.40, 0.62, 1.0) * cool * (0.035 + 0.035 * sin(t * TAU / 6.0));
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    // Blue Hour — original Twilight Wing stage: glossy twilight-blue lacquer wing on a gunmetal
    // plinth, warm golden projector optic, carbon keel, gold strakes and a wet mirror floor.
    // Flagship live overlay shared by the 1052x600 stage (hero/preview) and the 526x300 6 fps dash
    // stream. Anchors (u,v top-down): optic (0.593, 0.587), wing centroid ~(0.76, 0.42),
    // plinth (0.650, 0.805), floor pool ~(0.62, 0.90).
    private const val BLUEHOUR_BODY = """
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float2 uv0 = stage / uStageRes;
    float t = iTime;
    float zoom = 1.006 + 0.0038 * sin(t * TAU / 28.0);
    float2 sp = zoomAbout(stage, zoom);

    // 1. First tap: lacquer wing, gold trim and floor masks.
    float4 s0 = baseAt(sp);
    float2 uvG = sp / uStageRes;
    float wingRegion = smoothstep(0.47, 0.58, uvG.x) * smoothstep(1.00, 0.90, uvG.x) *
                       smoothstep(0.03, 0.12, uvG.y) * smoothstep(0.80, 0.66, uvG.y);
    float paint = smoothstep(0.06, 0.24, s0.b - max(s0.r, s0.g) * 0.55) * wingRegion;
    float gold = smoothstep(0.12, 0.34, s0.r - s0.b * 0.45) *
                 smoothstep(0.28, 0.55, luma(s0.rgb)) * smoothstep(0.44, 0.52, uvG.x);
    float floorMask = smoothstep(0.74, 0.83, uvG.y) * smoothstep(0.36, 0.50, uvG.x) *
                      smoothstep(1.00, 0.90, uvG.x);
    float2 op = (uvG - float2(0.593, 0.587)) * float2(1.753, 1.0);
    float opd = dot(op, op);

    // 2. Micro-refraction: wet-floor ripples, lacquer clearcoat wobble.
    float2 ripple = float2(
        sin(uv0.y * 150.0 - t * TAU / 3.4 + uv0.x * 36.0),
        cos(uv0.x * 56.0 + t * TAU / 4.2 - uv0.y * 84.0)
    );
    float2 gw = float2(
        sin(uv0.y * 52.0 + t * TAU / 5.0 + uv0.x * 24.0),
        cos(uv0.x * 40.0 - t * TAU / 6.2 + uv0.y * 30.0)
    );
    float2 wobble = ripple * floorMask * 1.15 + gw * paint * 0.55;
    float4 src = baseAt(sp + wobble);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;

    // 3. Twilight Blue lacquer: flowing pigment currents, travelling clearcoat band and metallic
    //    flake sparkles aligned along the wing diagonal from prow (lower-left) to tip (upper-right).
    float2 wingBase = uv - float2(0.64, 0.60);
    float along = dot(wingBase, float2(0.72, -0.69));
    float across = dot(wingBase, float2(0.69, 0.72));
    float flow1 = fbm(float2(along * 7.0 - t * 0.11, across * 8.0 + t * 0.07) + float2(1.7, 4.1));
    float flow2 = fbm(float2(along * 14.0 + t * 0.09, across * 13.0 - t * 0.06) + float2(6.3, 2.2));
    float sheen = 0.5 + 0.5 * sin(along * 26.0 - t * TAU / 7.0 + flow1 * 5.0);
    sheen = sheen * sheen * sheen * sheen;
    c += paint * float3(0.10, 0.34, 0.95) * (0.10 + 0.22 * flow1) * (0.35 + 0.65 * flow2);
    c += paint * float3(0.24, 0.58, 1.00) * sheen *
         (0.20 + 0.20 * smoothstep(0.40, 0.82, luma(c)));
    float bandPos = 0.08 + 0.42 * (0.5 + 0.5 * sin(t * TAU / 18.0));
    float band = exp(-((along - bandPos) / 0.040) * ((along - bandPos) / 0.040));
    c += paint * band * float3(0.34, 0.68, 1.00) * 0.26;
    float2 fgrid = float2(along, across) * 78.0;
    float2 fcell = floor(fgrid);
    float2 ff = fract(fgrid) - 0.5;
    float tw = 0.5 + 0.5 * sin(t * TAU / 6.0 + hash21(fcell + float2(3.1, 1.7)) * TAU);
    tw = tw * tw * tw * tw * tw * tw * tw * tw * tw * tw;
    float flake = step(0.90, hash21(fcell + float2(8.3, 4.3))) * exp(-dot(ff, ff) * 16.0) * tw;
    c += paint * float3(0.62, 0.82, 1.00) * flake * 0.42;

    // 4. Golden projector optic: breathing amber filament, warm bloom, lens streak, prow bounce.
    float pulse = 0.80 + 0.14 * sin(t * TAU / 4.6) + 0.06 * sin(t * TAU / 1.55 + 0.6);
    c += float3(1.00, 0.62, 0.22) * exp(-opd * 140.0) * 0.16 * pulse;
    c += float3(1.00, 0.80, 0.46) * exp(-opd * 760.0) * 0.28 * pulse;
    float streak = exp(-(op.y / 0.011) * (op.y / 0.011)) * exp(-abs(op.x) * 4.8);
    c += float3(1.00, 0.60, 0.24) * streak * 0.14 * (0.68 + 0.32 * pulse);
    c += float3(1.00, 0.42, 0.10) * exp(-opd * 14.0) * (0.030 + 0.022 * pulse) *
         smoothstep(0.42, 0.56, uv.x);
    c += float3(1.00, 0.48, 0.16) * exp(-opd * 22.0) * paint * 0.10 * pulse;

    // 5. Champagne-gold bezel, orbit crescent, strakes and inlay: travelling specular glints.
    float gAng = atan(op.y, op.x);
    float glint1 = 0.5 + 0.5 * sin(gAng * 2.0 - t * TAU / 14.0);
    glint1 = glint1 * glint1 * glint1 * glint1 * glint1 * glint1 * glint1 * glint1;
    float glint2 = 0.5 + 0.5 * sin(gAng * 3.0 + t * TAU / 9.5 + 1.3);
    glint2 = glint2 * glint2 * glint2 * glint2 * glint2 * glint2 * glint2 * glint2 * glint2 * glint2;
    c += gold * float3(1.00, 0.82, 0.50) * (glint1 * 0.42 + glint2 * 0.22);
    float runPos = 0.26 + 0.22 * (0.5 + 0.5 * sin(t * TAU / 11.0));
    float tailGlint = exp(-((along - runPos) / 0.055) * ((along - runPos) / 0.055));
    c += gold * tailGlint * smoothstep(0.18, 0.32, across) * float3(1.00, 0.86, 0.56) * 0.34;

    // 6. Wet mirror floor + plinth: shivering warm pool, cool dusk band, expanding ring pulse.
    float2 fp = (uv - float2(0.62, 0.90)) * float2(1.25, 1.0);
    float pool = exp(-dot(fp, fp) * 10.0);
    float poolWave = 0.60 + 0.40 * sin(uv.x * 38.0 - t * TAU / 4.6 +
                                            sin(uv.y * 30.0 + t * 0.7) * 1.4);
    c += float3(1.00, 0.48, 0.16) * pool * floorMask * (0.05 + 0.075 * poolWave);
    float coolWave = 0.5 + 0.5 * sin(uv.x * 22.0 + t * TAU / 7.0 + uv.y * 16.0);
    c += float3(0.04, 0.16, 0.58) * floorMask * (0.028 + 0.026 * coolWave) *
         smoothstep(0.45, 0.82, uv.x);
    float2 pp = (uv - float2(0.650, 0.805)) * float2(1.753, 1.0);
    float pr = length(pp);
    float ringPhase = fract(t / 12.0);
    float ringR = 0.06 + 0.30 * ringPhase;
    float ring = exp(-((pr - ringR) / 0.018) * ((pr - ringR) / 0.018));
    c += floorMask * float3(0.42, 0.66, 1.00) * ring * (1.0 - ringPhase) * 0.10;

    // 7. Blue-hour cyclorama: drifting mist + slow volumetric light shafts from above.
    float m1 = fbm(float2(uv.x * 2.4 - t * 0.020, uv.y * 3.4 + t * 0.013) + float2(2.6, 5.1));
    float m2 = fbm(float2(uv.x * 5.2 + t * 0.030, uv.y * 4.8 - t * 0.018) + float2(8.3, 1.9));
    float mist = smoothstep(0.46, 0.86, m1 * 0.66 + m2 * 0.34);
    float mistBand = exp(-((uv.y - 0.72) / 0.12) * ((uv.y - 0.72) / 0.12)) +
                     0.42 * exp(-((uv.y - 0.36) / 0.16) * ((uv.y - 0.36) / 0.16));
    c += float3(0.03, 0.10, 0.30) * mist * mistBand * 0.16 * smoothstep(0.38, 0.68, uv.x);
    float2 kd = (uv - float2(0.78, 1.05)) * float2(1.753, 1.0);
    float kang = atan(kd.x, -kd.y);
    float kfall = exp(-length(kd) * 2.6);
    float rays = 0.5 + 0.5 * sin(kang * 19.0 + 0.6 + 1.5 * fbm(float2(kang * 3.0, t * 0.03)));
    rays = rays * rays * rays * rays * rays * rays;
    c += float3(0.025, 0.07, 0.19) * rays * kfall * 0.18 * smoothstep(0.38, 0.70, uv.x);

    // 8. Floating dust motes (icy blue + champagne gold) and sparse product sparkles right of copy.
    for (int i = 0; i < 16; i++) {
        float fi = float(i);
        float sx = 0.48 + 0.46 * hash21(float2(fi, 2.3));
        float ph = fract(hash21(float2(fi, 6.7)) + t / 52.0);
        float sy = 0.86 - 0.70 * ph;
        float2 dp = (uv - float2(sx + 0.020 * sin(t * TAU / 13.0 + fi * 2.1), sy)) *
                    float2(1.753, 1.0);
        float rr = 0.0017 + 0.0024 * hash21(float2(fi, 4.2));
        float glow = exp(-dot(dp, dp) / (rr * rr * 2.0));
        float twk = 0.38 + 0.62 * sin(t * (0.85 + hash21(float2(fi, 3.7)) * 2.0) + fi * 2.7);
        float3 tint = mix(float3(0.34, 0.66, 1.0), float3(1.0, 0.72, 0.36),
                          step(0.68, hash21(float2(fi, 1.4))));
        c += tint * glow * smoothstep(0.0, 0.10, ph) * smoothstep(1.0, 0.86, ph) * twk * 0.34;
    }
    for (int i = 0; i < 7; i++) {
        float fi = float(i);
        float sx = 0.58 + 0.36 * hash21(float2(fi, 9.1));
        float sy = 0.08 + 0.32 * hash21(float2(fi, 5.3));
        float2 dp = (uv - float2(sx, sy)) * float2(1.753, 1.0);
        float tws = 0.5 + 0.5 * sin(t * TAU / 12.0 + hash21(float2(fi, 2.7)) * TAU);
        tws = tws * tws * tws * tws * tws * tws * tws * tws * tws * tws;
        c += float3(0.58, 0.74, 1.0) * exp(-dot(dp, dp) * 4200.0) * tws * 0.30;
    }

    // 9. Restrained exposure breath; everything stays in display-referred range.
    c *= 1.0 + 0.020 * sin(t * TAU / 28.0);
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    // Porcelain Ice body (written after the scene rework; placeholder uses color-driven icy shimmer)
    private const val COBALT_BODY = """
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float t = iTime;
    float zoom = 1.010 + 0.0040 * sin(t * TAU / 24.0);
    float2 sp = zoomAbout(stage, zoom);
    float2 uv0 = sp / uStageRes;

    // first tap derives the cobalt-glass mask; glass pixels are then resampled with a gentle
    // animated refraction wobble so the frozen wave feels liquid without softening porcelain.
    float4 s0 = baseAt(sp);
    float blue0 = smoothstep(0.06, 0.26, s0.b - s0.g * 0.45) * smoothstep(0.16, 0.42, s0.b);
    float2 wc = (uv0 - float2(0.70, 0.46)) * float2(1.753, 1.0);
    float waveRegion = smoothstep(0.47, 0.56, uv0.x) * exp(-dot(wc, wc) * 4.6);
    float2 wobble = float2(
        sin(uv0.y * 42.0 - t * TAU / 4.0 + uv0.x * 18.0),
        cos(uv0.x * 36.0 + t * TAU / 5.0 - uv0.y * 22.0)
    ) * 1.25 * blue0 * waveRegion;
    float4 src = baseAt(sp + wobble);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;

    float blue = smoothstep(0.06, 0.26, c.b - c.g * 0.45) * smoothstep(0.16, 0.42, c.b);
    float white = smoothstep(0.42, 0.80, luma(c));
    float2 cc = (uv - float2(0.69, 0.47)) * float2(1.753, 1.0);
    float cluster = exp(-dot(cc, cc) * 9.0);

    // flowing UV-scrolled caustics sliding around the cobalt spiral wave
    float flow = fbm(float2(uv.x * 4.8 + t * 0.14, uv.y * 5.6 - t * 0.11) + float2(2.3, 1.1));
    float band = pow(0.5 + 0.5 * sin(uv.x * 10.0 + uv.y * 7.0 - t * TAU / 3.6 + flow * 4.5), 5.0);
    float band2 = pow(0.5 + 0.5 * sin(uv.y * 9.0 - uv.x * 5.0 + t * TAU / 4.8 + flow * 3.0), 8.0);
    c += blue * float3(0.32, 0.70, 1.0) * band * 0.52;
    c += blue * float3(0.72, 0.92, 1.0) * pow(band, 3.0) * 0.34;
    c += blue * float3(0.50, 0.84, 1.0) * band2 * 0.34;

    // drifting specular sweep across the suspended porcelain shards
    float sweepPos = 0.50 + 0.24 * sin(t * TAU / 10.0);
    float sweep = exp(-pow((uv.x * 0.8 - uv.y * 0.6 - (sweepPos * 0.8 - 0.35 * 0.6)) / 0.14, 2.0));
    c += white * (0.35 + 0.65 * cluster) * float3(0.86, 0.95, 1.0) * sweep * 0.38;

    // breathe the two baked ice flares gently instead of stacking new flares on them
    float2 f1p = (uv - float2(0.612, 0.198)) * float2(1.753, 1.0);
    float2 f2p = (uv - float2(0.634, 0.302)) * float2(1.753, 1.0);
    float tw1 = 0.5 + 0.5 * sin(t * TAU / 4.0);
    float tw2 = 0.5 + 0.5 * sin(t * TAU / 3.0 + 1.7);
    c += float3(0.70, 0.90, 1.0) * (exp(-dot(f1p, f1p) * 4200.0) * tw1 + exp(-dot(f2p, f2p) * 4200.0) * tw2) * 0.75;

    // glacial halo breathes behind the curl
    float2 hp = (uv - float2(0.69, 0.44)) * float2(1.35, 1.0);
    float halo = exp(-dot(hp, hp) * 4.5);
    c *= 1.0 + 0.055 * sin(t * TAU / 8.0) * halo;
    c += float3(0.05, 0.21, 0.46) * halo * (0.055 + 0.045 * sin(t * TAU / 8.0 + 1.0));

    // icy rim-light chasing around the plinth's frosted ring
    float2 ep = (uv - float2(0.735, 0.725)) * float2(1.753, 1.0);
    float2 en = ep / float2(0.205, 0.082);
    float er = length(en);
    float ea = atan(en.y, en.x);
    float rim = exp(-pow((er - 1.0) / 0.075, 2.0));
    float chase = pow(0.5 + 0.5 * sin(ea * 2.0 - t * TAU / 4.0), 6.0);
    c += blue * rim * float3(0.42, 0.76, 1.0) * (0.20 + 0.50 * chase) * 0.55;

    // cold aurora haze drifting behind the wave on the right
    float aur = fbm(float2(uv.x * 2.7 + t * 0.055, uv.y * 4.2 - t * 0.08) + float2(5.0, 2.0));
    c += float3(0.014, 0.070, 0.165) * smoothstep(0.52, 0.84, aur)
       * smoothstep(0.38, 0.62, uv.x) * (0.55 + 0.45 * sin(t * TAU / 12.0 + aur * 3.0));

    // drifting frost / ice dust, some rising, some falling slowly
    for (int i = 0; i < 18; i++) {
        float fi = float(i);
        float seed = hash21(float2(fi, 7.1));
        float sx = 0.42 + 0.55 * hash21(float2(fi, 2.3));
        float ph = fract(hash21(float2(fi, 6.4)) + t / 30.0);
        float sy = hash21(float2(fi, 4.1)) > 0.35 ? 0.94 - 0.90 * ph : 0.06 + 0.88 * ph;
        float2 dp = (uv - float2(sx + 0.032 * sin(t * TAU / 10.0 + fi * 2.0), sy)) * float2(1.753, 1.0);
        float rr = 0.0022 + 0.0034 * hash21(float2(fi, 4.8));
        float glow = exp(-dot(dp, dp) / (rr * rr * 2.0));
        float tw = 0.45 + 0.55 * sin(t * (1.3 + hash21(float2(fi, 3.2)) * 2.2) + fi * 2.9);
        c += float3(0.68, 0.86, 1.0) * glow * smoothstep(0.0, 0.12, ph) * smoothstep(1.0, 0.86, ph) * tw * 0.5;
    }
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

    private val bodies: Map<String, String> by lazy {
        linkedMapOf(
            "cobaltcrest" to COBALT_BODY,
            "acidcanopy" to ACID_BODY,
            "scarletapex" to SCARLET_BODY,
            "apexnoir" to GRAPHITE_BODY,
            "bluehour" to BLUEHOUR_BODY
        )
    }

    fun supports(themeId: String): Boolean =
        themeId in bodies || themeId == "waspseason" || themeId == "playanoir" ||
            themeId == "gildedember" || themeId == "bronzepatina" || themeId == "ashfall"

    /** One-line motion descriptor shown as the live-FX chip on the hero. */
    fun motionLabel(themeId: String): String = when (themeId) {
        "cobaltcrest" -> "Aurora Caustics"
        "waspseason" -> "Live Arc Flicker"
        "playanoir" -> "Ember Drift"
        "gildedember" -> "Molten Flow"
        "bronzepatina" -> "Rotary Glints"
        "ashfall" -> "Mist Drift"
        "acidcanopy" -> "Spore Bloom"
        "scarletapex" -> "Heat Shimmer"
        "apexnoir" -> "Pulse Sweep"
        "bluehour" -> "Midnight Sheen"
        else -> "Still"
    }

    internal fun programFor(themeId: String): String {
        // These three have full bespoke AGSL programs drafted by the FX subagent; they carry their
        // own prelude and use the same uniform interface as StudioFx.
        val full = when (themeId) {
            "waspseason" -> StudioFxDrafts.FX_WASPSEASON
            "playanoir" -> StudioFxDrafts.FX_PLAYANOIR
            "gildedember" -> StudioFxDrafts.FX_GILDEDEMBER
            "bronzepatina" -> StudioFxDrafts.FX_BRONZEPATINA
            "ashfall" -> StudioFxDrafts.FX_ASHFALL
            else -> null
        }
        if (full != null) return full
        val body = bodies[themeId] ?: error("No Studio FX program for theme: $themeId")
        return PRELUDE + body
    }

    /**
     * One compiled Studio FX pass. Callers on the ride render thread own their own instance so
     * uniforms and input shaders are never shared with Compose.
     */
    class LiveShaders internal constructor(
        val themeId: String,
        private val shader: RuntimeShader
    ) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { isAntiAlias = false }
        private var baseBitmap: Bitmap? = null
        private var baseShader: BitmapShader? = null
        private var failed = false

        @Synchronized
        fun draw(canvas: Canvas, base: Bitmap, width: Int, height: Int, time: Float): Boolean {
            if (failed || !canvas.isHardwareAccelerated) return false
            return runCatching {
                if (base !== baseBitmap) {
                    val bs = BitmapShader(base, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                    shader.setInputShader("base", bs)
                    baseShader = bs
                    baseBitmap = base
                }
                shader.setFloatUniform("iResolution", width.toFloat(), height.toFloat())
                shader.setFloatUniform("uStageRes", base.width.toFloat(), base.height.toFloat())
                shader.setFloatUniform("iTime", time)
                paint.shader = shader
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                true
            }.getOrElse { error ->
                failed = true
                Log.w(TAG, "live FX pass failed for $themeId; using baked stage", error)
                false
            }
        }
    }

    private fun compile(themeId: String): LiveShaders? =
        runCatching { LiveShaders(themeId, RuntimeShader(programFor(themeId))) }
            .onFailure { Log.w(TAG, "studio FX unavailable for $themeId; using baked stage", it) }
            .getOrNull()

    private val uiCache = HashMap<String, LiveShaders?>()

    /** Compile-once UI-thread shader for [themeId] (null when AGSL rejects the program). */
    @Synchronized
    internal fun uiShaders(themeId: String): LiveShaders? {
        if (!supports(themeId)) return null
        return uiCache.getOrPut(themeId) { compile(themeId) }
    }

    /** Fresh shader for the ride render thread (never shared with Compose). */
    fun newLiveShaders(themeId: String): LiveShaders? =
        if (supports(themeId)) compile(themeId) else null

    internal fun clearUiCacheForTest() {
        synchronized(this) { uiCache.clear() }
    }
}

/**
 * Live studio backdrop for Compose (hero, Ride/Dash previews). Hardware-accelerated screens run
 * the theme's AGSL FX pass at half resolution and ~12 fps; software canvases, inspection mode,
 * reduced motion or a failed pass draw the baked [stageImage] cover with no compromise.
 */
@Composable
internal fun LiveStudioBackdrop(
    themeId: String,
    stageImage: ImageBitmap,
    modifier: Modifier = Modifier,
    live: Boolean = true
) {
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val inspection = LocalInspectionMode.current
    val shaders = remember(themeId, view.isHardwareAccelerated, inspection) {
        if (view.isHardwareAccelerated && !inspection) StudioFx.uiShaders(themeId) else null
    }
    val baseBitmap = remember(stageImage) { stageImage.asAndroidBitmap() }
    var phase by remember(themeId) { mutableFloatStateOf(StudioFx.STATIC_TIME) }
    if (shaders != null && live && !reduce) {
        LaunchedEffect(shaders) {
            var last = 0L
            while (true) {
                withInfiniteAnimationFrameNanos { frame ->
                    if (last == 0L || frame - last >= StudioFx.FRAME_STEP_NANOS) {
                        last = frame
                        phase = (frame / 1_000_000_000f) % 3600f
                    }
                }
            }
        }
    }
    Box(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (shaders != null) {
                ComposeCanvas(
                    Modifier
                        .requiredSize(maxWidth * 0.5f, maxHeight * 0.5f)
                        .graphicsLayer {
                            scaleX = 2f
                            scaleY = 2f
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    val t = if (live && !reduce) phase else StudioFx.STATIC_TIME
                    val w = size.width.roundToInt().coerceAtLeast(1)
                    val h = size.height.roundToInt().coerceAtLeast(1)
                    var drawn = false
                    runCatching {
                        drawIntoCanvas { canvas ->
                            drawn = shaders.draw(canvas.nativeCanvas, baseBitmap, w, h, t)
                        }
                    }
                    if (!drawn) drawCoverImage(stageImage)
                }
            } else {
                ComposeCanvas(Modifier.fillMaxSize()) { drawCoverImage(stageImage) }
            }
        }
    }
}

/** Centre-cropped cover draw for a stage image (matches the baked studio scenes' framing). */
internal fun DrawScope.drawCoverImage(image: ImageBitmap) {
    val iw = image.width
    val ih = image.height
    if (iw <= 0 || ih <= 0 || size.width <= 0f || size.height <= 0f) return
    val scale = maxOf(size.width / iw, size.height / ih)
    val srcW = (size.width / scale).coerceAtMost(iw.toFloat())
    val srcH = (size.height / scale).coerceAtMost(ih.toFloat())
    val sx = ((iw - srcW) * 0.5f).roundToInt().coerceAtLeast(0)
    val sy = ((ih - srcH) * 0.5f).roundToInt().coerceAtLeast(0)
    drawImage(
        image = image,
        srcOffset = IntOffset(sx, sy),
        srcSize = IntSize(srcW.roundToInt().coerceAtLeast(1), srcH.roundToInt().coerceAtLeast(1)),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(size.width.roundToInt().coerceAtLeast(1), size.height.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.High
    )
}
