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

    // ------------------------------------------------------------------ colour-field FX
    // The nine light-field studios share one compact AGSL pass. Each colour carries its own
    // palette, drift, band timing and mote field: a gentle breathing zoom, a travelling soft light
    // band and theme-tinted drifting motes. It stays cheap enough for the 6 fps dash encoder and
    // the ~12 fps UI hero; software canvases and reduced motion use the baked field.

    private data class FieldFx(
        val label: String,
        val c1: String,
        val c2: String,
        val zoomPeriod: String,
        val driftAmp: String,
        val driftPeriod: String,
        val driftFreq: String,
        val flowX: String,
        val flowY: String,
        val bandX: String,
        val bandY: String,
        val bandFreq: String,
        val bandSharp: String,
        val bandOffset: String,
        val bandPeriod: String,
        val bandWidth: String,
        val bandAmp: String,
        val sweepPeriod: String,
        val sweepAmp: String,
        val spotX: String,
        val spotY: String,
        val spotRad: String,
        val moteX0: String,
        val moteXR: String,
        val moteR0: String,
        val moteR1: String,
        val moteAmp: String,
        val motePeriod: String,
        val seed: String
    )

    private val FIELD_FX: Map<String, FieldFx> = linkedMapOf(
        "cobaltcrest" to FieldFx(
            "Ice Silk Drift", "float3(0.42, 0.68, 1.00)", "float3(0.78, 0.90, 1.00)",
            "26.0", "0.004", "24.0", "5.0", "2.2", "2.0", "0.48", "1.04",
            "7.0", "4.0", "0.115", "18.0", "0.090", "0.16", "9.0", "0.06",
            "0.72", "0.47", "14.0", "0.46", "0.50", "0.0018", "0.0024", "0.30", "44.0", "3.1"
        ),
        "waspseason" to FieldFx(
            "Arc Flicker", "float3(1.00, 0.80, 0.10)", "float3(0.58, 0.36, 1.00)",
            "28.0", "0.003", "16.0", "6.0", "2.6", "2.4", "0.58", "1.00",
            "9.0", "6.0", "0.775", "11.0", "0.070", "0.20", "6.0", "0.08",
            "0.70", "0.50", "12.0", "0.44", "0.48", "0.0018", "0.0026", "0.28", "30.0", "4.7"
        ),
        "playanoir" to FieldFx(
            "Ember Veins", "float3(1.00, 0.34, 0.10)", "float3(1.00, 0.66, 0.28)",
            "25.0", "0.005", "22.0", "4.5", "2.4", "2.2", "0.28", "1.00",
            "5.5", "5.0", "0.540", "21.0", "0.110", "0.10", "10.0", "0.05",
            "0.73", "0.56", "15.0", "0.46", "0.46", "0.0018", "0.0028", "0.34", "36.0", "1.9"
        ),
        "gildedember" to FieldFx(
            "Molten Flow", "float3(1.00, 0.74, 0.26)", "float3(1.00, 0.90, 0.66)",
            "24.0", "0.004", "21.0", "4.0", "2.1", "2.0", "0.36", "1.02",
            "6.2", "4.0", "0.300", "19.0", "0.120", "0.15", "8.5", "0.06",
            "0.72", "0.52", "13.0", "0.54", "0.36", "0.0018", "0.0026", "0.32", "40.0", "2.7"
        ),
        "bronzepatina" to FieldFx(
            "Patina Shimmer", "float3(0.86, 0.52, 0.24)", "float3(0.52, 0.82, 0.72)",
            "30.0", "0.003", "26.0", "3.5", "2.0", "1.9", "0.34", "0.90",
            "5.0", "5.0", "0.360", "24.0", "0.130", "0.10", "12.0", "0.045",
            "0.73", "0.48", "16.0", "0.40", "0.55", "0.0018", "0.0024", "0.16", "48.0", "6.4"
        ),
        "ashfall" to FieldFx(
            "Ash Fog Drift", "float3(0.42, 0.58, 0.40)", "float3(0.70, 0.72, 0.64)",
            "32.0", "0.007", "34.0", "2.6", "1.7", "1.5", "0.28", "0.90",
            "3.6", "3.0", "0.620", "28.0", "0.160", "0.09", "16.0", "0.035",
            "0.72", "0.60", "10.0", "0.40", "0.50", "0.0018", "0.0024", "0.20", "52.0", "8.3"
        ),
        "acidcanopy" to FieldFx(
            "Acid Pulse", "float3(0.74, 1.00, 0.28)", "float3(0.30, 0.86, 0.92)",
            "24.0", "0.003", "18.0", "5.0", "2.3", "2.1", "0.56", "1.00",
            "8.0", "7.0", "0.875", "12.0", "0.060", "0.16", "7.0", "0.06",
            "0.68", "0.52", "15.0", "0.48", "0.46", "0.0017", "0.0025", "0.30", "26.0", "2.2"
        ),
        "scarletapex" to FieldFx(
            "Redline Shimmer", "float3(1.00, 0.28, 0.12)", "float3(1.00, 0.72, 0.46)",
            "22.0", "0.004", "9.0", "6.0", "2.4", "2.2", "0.42", "1.00",
            "7.5", "6.0", "0.765", "7.5", "0.055", "0.15", "5.5", "0.06",
            "0.72", "0.53", "13.0", "0.46", "0.48", "0.0017", "0.0025", "0.26", "22.0", "7.1"
        ),
        "apexnoir" to FieldFx(
            "Pulse Glint", "float3(1.00, 0.20, 0.12)", "float3(1.00, 0.70, 0.56)",
            "26.0", "0.0015", "20.0", "3.0", "2.0", "2.0", "0.00", "1.00",
            "4.0", "5.0", "0.540", "10.0", "0.060", "0.05", "7.0", "0.05",
            "0.672", "0.540", "26.0", "0.54", "0.20", "0.0016", "0.0022", "0.12", "32.0", "9.4"
        )
    )

    private fun fieldBody(themeId: String, f: FieldFx): String = """
// TailGunner live FX — $themeId
half4 main(float2 fragCoord) {
    float2 stage = coverStage(fragCoord, iResolution);
    float t = iTime;
    float zoom = 1.010 + 0.004 * sin(t * TAU / ${f.zoomPeriod});
    float2 sp = zoomAbout(stage, zoom);
    float2 uv0 = sp / uStageRes;
    sp.x += ${f.driftAmp} * sin(t * TAU / ${f.driftPeriod} + uv0.y * ${f.driftFreq});
    sp.y += ${f.driftAmp} * 0.7 * cos(t * TAU / ${f.driftPeriod} + uv0.x * ${f.driftFreq});
    float4 src = baseAt(sp);
    float3 c = src.rgb;
    float2 uv = sp / uStageRes;
    float n1 = fbm(uv * float2(${f.flowX}, ${f.flowY}) + float2(t * 0.013, -t * 0.009));
    float n2 = fbm(uv * float2(${f.flowX} * 2.1, ${f.flowY} * 1.8) - float2(t * 0.017, t * 0.011));
    float along = uv.y * ${f.bandY} + uv.x * ${f.bandX} + 0.16 * (n1 - 0.5);
    float pos = ${f.bandOffset} + 0.16 * sin(t * TAU / ${f.bandPeriod});
    float band = exp(-pow((along - pos) / ${f.bandWidth}, 2.0));
    float sweep = 0.5 + 0.5 * sin(along * ${f.bandFreq} - t * TAU / ${f.sweepPeriod} + n2 * 2.0);
    sweep = pow(sweep, ${f.bandSharp});
    c += ${f.c1} * band * ${f.bandAmp} * (0.72 + 0.28 * sweep);
    float2 spot = (uv - float2(${f.spotX}, ${f.spotY})) * float2(1.753, 1.0);
    c += ${f.c2} * ${f.sweepAmp} * exp(-dot(spot, spot) * ${f.spotRad}) * (0.55 + 0.45 * sweep);
    for (int i = 0; i < 10; i++) {
        float fi = float(i);
        float sx = ${f.moteX0} + ${f.moteXR} * hash21(float2(fi, ${f.seed}));
        float ph = fract(hash21(float2(fi, ${f.seed} + 2.7)) + t / ${f.motePeriod});
        float sy = 0.08 + 0.84 * ph;
        float2 dp = (uv - float2(sx + 0.018 * sin(t * TAU / 11.0 + fi * 2.1), sy)) * float2(1.753, 1.0);
        float rr = ${f.moteR0} + ${f.moteR1} * hash21(float2(fi, ${f.seed} + 5.1));
        float tw = 0.45 + 0.55 * sin(t * (0.8 + hash21(float2(fi, ${f.seed} + 3.3)) * 1.8) + fi * 2.4);
        c += ${f.c2} * exp(-dot(dp, dp) / (rr * rr)) * tw * smoothstep(0.0, 0.10, ph) * smoothstep(1.0, 0.88, ph) * ${f.moteAmp};
    }
    return half4(clamp(c, 0.0, 1.0), 1.0);
}
"""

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

    fun supports(themeId: String): Boolean = themeId == "bluehour" || themeId in FIELD_FX

    /** One-line motion descriptor shown as the live-FX chip on the hero. */
    fun motionLabel(themeId: String): String = when (themeId) {
        "bluehour" -> "Midnight Sheen"
        else -> FIELD_FX[themeId]?.label ?: "Still"
    }

    internal fun programFor(themeId: String): String {
        if (themeId == "bluehour") return PRELUDE + BLUEHOUR_BODY
        val fx = FIELD_FX[themeId] ?: error("No Studio FX program for theme: $themeId")
        return PRELUDE + fieldBody(themeId, fx)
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
