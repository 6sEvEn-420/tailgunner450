package com.tailgunner450.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.util.Log
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.tailgunner450.app.ui.LocalReduceMotion
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Liquid Chrome (`quicksilver`) procedural studio.
 *
 * The whole scene is one AGSL RuntimeShader: a brushed graphite wall, machined porthole, overhead
 * linear LED, a raymarched liquid-chrome ring with two mercury droplets and a mirror-black steel
 * floor. Its slow ripples, LED shimmer and drifting dust motes run live at ~12 fps in a
 * half-resolution layer on hardware-accelerated screens (and on the optional live dash wallpaper).
 *
 * Everywhere a static frame is needed (the 526x300 dash stream fallback, cards, software previews
 * and tests) the app uses exact PNG renders of the same shader, baked at native sizes:
 * `liquidchrome_dash.png` (526x300), `liquidchrome_hero.png` (1052x600),
 * `liquidchrome_card.png` (448x448) and `liquidchrome_mark.png` (192x192 circular crop).
 * No bitmap assets from third parties are used for this theme.
 */
object LiquidChromeArt {
    const val THEME_ID = "quicksilver"
    const val STATIC_TIME = 2.4f
    const val DASH_WIDTH = 526
    const val DASH_HEIGHT = 300
    internal const val FRAME_STEP_NANOS = 83_000_000L // ~12 fps for the slow studio motion

    private const val TAG = "LiquidChrome"
    private const val RES_PREFIX = "com/tailgunner450/app/"
    const val ASSET_DASH = "liquidchrome_dash"
    const val ASSET_HERO = "liquidchrome_hero"
    const val ASSET_CARD = "liquidchrome_card"
    const val ASSET_MARK = "liquidchrome_mark"

    fun isTheme(id: String): Boolean = id == THEME_ID

    /** One compiled studio shader bound to a hardware canvas (never shared across threads). */
    class LiveShaders internal constructor(private val studio: RuntimeShader) {
        private val paint = Paint().apply { isAntiAlias = false }

        /**
         * Paints the live studio into [canvas] at [width] x [height] pixels. Returns false for a
         * software canvas or when the shader fails, so callers can use the baked PNG instead.
         */
        @Synchronized
        fun draw(canvas: Canvas, width: Int, height: Int, time: Float, yShift: Float = 0f): Boolean {
            if (!canvas.isHardwareAccelerated) return false
            return runCatching {
                studio.setFloatUniform("iResolution", width.toFloat(), height.toFloat())
                studio.setFloatUniform("iTime", time)
                studio.setFloatUniform("uYShift", yShift)
                paint.shader = studio
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                true
            }.getOrElse { error ->
                Log.w(TAG, "live studio pass failed; falling back to baked art", error)
                false
            }
        }
    }

    private fun compileShaders(): LiveShaders? =
        runCatching { LiveShaders(RuntimeShader(STUDIO_AGSL)) }
            .onFailure { Log.w(TAG, "procedural studio unavailable; using baked art", it) }
            .getOrNull()

    /** UI-thread shader used by the live hero (compiled at most once per process). */
    internal val uiShaders: LiveShaders? by lazy { compileShaders() }

    /** Fresh shader for the ride render thread, so uniforms are never shared with the UI. */
    fun newLiveShaders(): LiveShaders? = compileShaders()

    /** Test hook: validates the AGSL program in the current runtime. */
    internal fun compileForTest(): RuntimeShader = RuntimeShader(STUDIO_AGSL)

    // ------------------------------------------------------------- baked exact PNG renders

    private val images = HashMap<String, ImageBitmap>()

    @Synchronized
    private fun image(name: String): ImageBitmap {
        images[name]?.let { return it }
        val stream = LiquidChromeArt::class.java.classLoader?.getResourceAsStream("$RES_PREFIX$name.png")
            ?: error("Missing Liquid Chrome artwork: $RES_PREFIX$name.png")
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val bitmap = stream.use { BitmapFactory.decodeStream(it, null, opts) }
        val image = requireNotNull(bitmap) { "Could not decode $name.png" }.asImageBitmap()
        images[name] = image
        return image
    }

    val heroImage: ImageBitmap get() = image(ASSET_HERO)
    val cardImage: ImageBitmap get() = image(ASSET_CARD)
    val markImage: ImageBitmap get() = image(ASSET_MARK)

    /** Exact baked 526x300 studio frame, blitted into the dash stream when live shaders are off. */
    val dashBitmap: Bitmap get() = image(ASSET_DASH).asAndroidBitmap()

    internal fun clearImagesForTest() {
        synchronized(this) { images.clear() }
    }

    // ------------------------------------------------------------- studio shader (AGSL)

    internal const val STUDIO_AGSL = """uniform float2 iResolution;
uniform float iTime;
uniform float uYShift;
float2x2 rot(float a) { float c = cos(a), s = sin(a); return float2x2(c, -s, s, c); }

float hash21(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}
float vnoise(float2 p) {
    float2 i = floor(p), f = fract(p);
    float2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + float2(1.0, 0.0)), u.x),
               mix(hash21(i + float2(0.0, 1.0)), hash21(i + float2(1.0, 1.0)), u.x), u.y);
}
float fbm(float2 p) {
    float s = 0.0, a = 0.55;
    for (int i = 0; i < 4; i++) { s += a * vnoise(p); p = p * 2.03 + float2(13.1, 7.7); a *= 0.5; }
    return s;
}



// ------------------------------------------------------------------ sculpture SDF
float sdTorusY(float3 p, float2 t) { return length(float2(length(p.xy) - t.x, p.z)) - t.y; }

float map(float3 p, float t) {
    // Standing liquid-chrome ring (plane XY, axis Z), tilted in the studio.
    float3 q = p - float3(0.18, 0.96, 0.0);
    q.xz = rot(-0.62) * q.xz;
    q.xy = rot(0.20) * q.xy;
    q.yz = rot(0.09) * q.yz;
    float ring = sdTorusY(q, float2(0.72, 0.235));
    float w1 = sin(q.x * 5.2 + q.y * 4.1 + t * 0.95) * sin(q.y * 5.4 - q.z * 3.8 - t * 0.72);
    float w2 = sin(q.x * 8.6 - q.y * 6.8 + q.z * 5.6 + t * 1.15);
    ring += 0.018 * w1 + 0.0085 * w2;

    // Main chrome droplet resting on the floor, front-left of the ring.
    float3 dq = p - float3(-0.90, 0.250, 0.68);
    dq.xz = rot(0.35) * dq.xz;
    dq /= float3(1.04, 0.96, 1.0);
    dq.y += 0.013 * sin(t * 0.8 + 1.2) * (0.6 + 0.4 * dq.x);
    float drop = (length(dq) - 0.262) * 0.94;

    // Tiny satellite bead.
    float bead = length(p - float3(-1.28, 0.085, 1.12)) - 0.085;

    return min(ring, min(drop, bead));
}

float3 calcNormal(float3 p, float t) {
    float2 e = float2(0.0015, -0.0015);
    return normalize(e.xyy * map(p + e.xyy, t) + e.yyx * map(p + e.yyx, t) +
                     e.yxy * map(p + e.yxy, t) + e.xxx * map(p + e.xxx, t));
}

float softShadow(float3 ro, float3 rd, float t, float k) {
    float res = 1.0, s = 0.015;
    for (int i = 0; i < 28; i++) {
        float3 p = ro + rd * s;
        if (p.y < 0.0) break;
        float h = map(p, t);
        res = min(res, k * h / s);
        s += clamp(h, 0.018, 0.24);
        if (res < 0.003 || s > 6.5) break;
    }
    return clamp(res, 0.0, 1.0);
}

float calcAO(float3 p, float3 n, float t) {
    float occ = 0.0, sca = 1.0;
    for (int i = 0; i < 5; i++) {
        float h = 0.018 + 0.075 * float(i);
        float d = map(p + n * h, t);
        occ += (h - d) * sca;
        sca *= 0.72;
    }
    return clamp(1.0 - 2.1 * occ, 0.0, 1.0);
}

// ------------------------------------------------------------------ studio environment (for chrome reflections)
float softBox(float3 d, float3 dir, float sx, float sy, float soft) {
    dir = normalize(dir);
    float dz = dot(d, dir);
    if (dz <= 0.0) return 0.0;
    float3 u = normalize(cross(float3(0.0, 1.0, 0.0), dir));
    float3 v = cross(dir, u);
    float x = abs(dot(d, u) / dz);
    float y = abs(dot(d, v) / dz);
    return (1.0 - smoothstep(sx - soft, sx + soft, x)) * (1.0 - smoothstep(sy - soft, sy + soft, y));
}

float3 envMap(float3 d, float t) {
    d = normalize(d);
    // Studio graphite shell.
    float3 col = mix(float3(0.085, 0.105, 0.135), float3(0.430, 0.490, 0.570), smoothstep(-0.35, 0.55, d.y));
    col = mix(col, float3(0.130, 0.160, 0.200), smoothstep(0.55, 1.0, d.y));
    col += float3(0.210, 0.260, 0.330) * smoothstep(-0.05, 0.85, d.y) * 0.72;
    // Soft frontal studio wrap (the "white room" behind the camera).
    col += float3(0.250, 0.300, 0.370) * smoothstep(-0.05, 0.95, d.z) * 0.85;
    if (d.y < 0.0) col = mix(col, float3(0.010, 0.013, 0.018), smoothstep(0.0, -0.25, d.y));

    // Cool horizon haze + thin machined horizon line.
    col += float3(0.120, 0.165, 0.220) * exp(-abs(d.y - 0.015) * 14.0);
    col += float3(0.62, 0.76, 0.92) * exp(-abs(d.y - 0.02) * 170.0) * 0.32;

    // Big cool key softbox, upper-left-front.
    float key = softBox(d, float3(-0.58, 0.62, 0.58), 0.90, 0.44, 0.11);
    col += float3(0.88, 0.95, 1.00) * key * 3.75;
    // Icy blue vertical strip, right-front.
    float strip = softBox(d, float3(0.86, 0.22, 0.42), 0.11, 1.15, 0.085);
    col += float3(0.50, 0.72, 1.00) * strip * 2.85;
    // Thin porcelain-white strip, left-front, for a second crisp chrome highlight.
    float strip2 = softBox(d, float3(-0.84, 0.30, 0.46), 0.075, 0.90, 0.060);
    col += float3(0.90, 0.95, 1.00) * strip2 * 1.85;
    // Overhead linear LED bar.
    float led = softBox(d, float3(0.10, 0.96, -0.18), 0.98, 0.042, 0.028);
    col += float3(0.90, 0.96, 1.0) * led * 4.2;
    // Faint bounce along the ceiling lip.
    float lip = softBox(d, float3(0.10, 0.96, -0.18), 1.08, 0.16, 0.18);
    col += float3(0.18, 0.24, 0.32) * lip * 0.65;
    // Low fill card, front-left, so the underside of the chrome picks up a soft sheen.
    float fill = softBox(d, float3(-0.60, 0.02, 0.80), 0.52, 0.20, 0.12);
    col += float3(0.46, 0.56, 0.72) * fill * 1.05;
    // Low icy kicker, right-front, for a liquid blue edge under the ring.
    float kicker = softBox(d, float3(0.66, -0.06, 0.74), 0.36, 0.10, 0.085);
    col += float3(0.46, 0.66, 0.96) * kicker * 1.05;
    // Back-left rim, cold silver-blue.
    float back = softBox(d, float3(-0.80, 0.26, -0.54), 0.30, 0.085, 0.065);
    col += float3(0.42, 0.58, 0.82) * back * 1.35;
    return col;
}

// ------------------------------------------------------------------ wall, machined porthole, LED
float sdSeg(float2 p, float2 a, float2 b) {
    float2 pa = p - a, ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

float3 wall(float2 p, float2 uv, float t) {
    // Base graphite gradient with a cool key wash around the porthole.
    float3 col = mix(float3(0.026, 0.034, 0.047), float3(0.105, 0.126, 0.158), smoothstep(-0.08, 0.50, uv.y));
    float2 hc = uv - float2(0.005, 0.165);
    float hr = length(hc);
    col += float3(0.115, 0.155, 0.205) * exp(-hr * 3.2) * 0.95;

    // Anisotropic brushed-graphite streaks.
    float grain = vnoise(float2(uv.x * 6.0, uv.y * 820.0)) - 0.5;
    float grain2 = vnoise(float2(uv.x * 34.0 + 11.0, uv.y * 230.0)) - 0.5;
    col += (grain * 0.060 + grain2 * 0.028) * float3(0.72, 0.82, 0.96);

    // Machined panel seams: two verticals and one horizontal shadow gap.
    float seam = 100.0;
    seam = min(seam, abs(uv.x + 0.66));
    seam = min(seam, abs(uv.x - 0.68));
    float seamLine = smoothstep(0.0048, 0.0016, seam);
    col *= 1.0 - 0.58 * clamp(seamLine, 0.0, 1.0);
    float seamHi = smoothstep(0.0040, 0.0, abs(seam - 0.0065));
    col += float3(0.13, 0.17, 0.22) * clamp(seamHi, 0.0, 1.0) * 0.75;

    // Machined porthole ring behind the sculpture.
    float ringOuter = 0.272, ringInner = 0.220;
    float ringMask = smoothstep(ringInner - 0.0015, ringInner + 0.0020, hr) *
                     (1.0 - smoothstep(ringOuter - 0.0020, ringOuter + 0.0015, hr));
    // Soft shadow just outside the ring (down-right).
    float2 hcs = uv - float2(0.014, 0.155);
    float shadow = exp(-pow((length(hcs) - (ringOuter + 0.010)) / 0.013, 2.0));
    col *= 1.0 - 0.45 * shadow * step(ringOuter, length(hcs));

    // Inner porthole: a colder glass well so the chrome ring has something to read against.
    float well = 1.0 - smoothstep(ringInner - 0.020, ringInner + 0.004, hr);
    float3 wellCol = mix(float3(0.018, 0.028, 0.044), float3(0.095, 0.140, 0.195), smoothstep(ringInner, 0.0, hr));
    wellCol += float3(0.10, 0.16, 0.24) * exp(-abs(hr - ringInner * 0.72) * 42.0) * 0.55; // inner lip glow
    col = mix(col, wellCol, well);

    // Ring metal: conic brushed grooves, specular arcs, dark bevels and bolts.
    if (ringMask > 0.001) {
        float ang = atan(hc.y, hc.x);
        float radial = (hr - ringInner) / (ringOuter - ringInner);
        float grooves = 0.5 + 0.5 * sin(radial * 62.0);
        float conic = 0.5 + 0.5 * sin(ang * 2.0 + 0.85);
        float metal = 0.16 + 0.16 * conic + 0.07 * sin(ang * 5.0 - 0.6) + 0.035 * grooves;
        float3 ringCol = float3(0.80, 0.88, 1.0) * metal;
        // Machined chrome arcs: brightest upper-left and a thin knife edge lower-right.
        float arc1 = pow(max(0.0, cos(ang - 2.35)), 14.0);
        float arc2 = pow(max(0.0, cos(ang + 0.55)), 24.0);
        ringCol += float3(0.86, 0.94, 1.0) * arc1 * 0.95;
        ringCol += float3(0.42, 0.62, 0.90) * arc2 * 0.50;
        // Bevel highlights at the inner and outer edges.
        float edge = smoothstep(0.10, 0.0, radial) + smoothstep(0.90, 1.0, radial);
        ringCol += float3(0.22, 0.27, 0.34) * edge * 0.55;
        ringCol *= 0.60 + 0.40 * smoothstep(0.0, 0.12, radial) * smoothstep(1.0, 0.88, radial);
        // Ten recessed bolts around the ring.
        float na = 6.2831853 / 10.0;
        float a2 = floor(ang / na + 0.5) * na;
        float2 bp = float2(cos(a2), sin(a2)) * 0.2460;
        float bd = length(hc - bp);
        float boltHole = smoothstep(0.0088, 0.0072, bd);
        float boltCap = smoothstep(0.0058, 0.0046, length(hc - bp - float2(-0.0015, 0.0018)));
        ringCol = mix(ringCol, float3(0.015, 0.020, 0.028), boltHole);
        ringCol = mix(ringCol, float3(0.44, 0.52, 0.63), boltCap * 0.85);
        ringCol += float3(0.55, 0.62, 0.72) * boltCap * 0.22;
        col = mix(col, ringCol, ringMask);
    }

    // Overhead linear LED fixture, upper right of the porthole.
    float2 la = float2(0.025, 0.446), lb = float2(0.44, 0.446);
    float ld = sdSeg(uv, la, lb);
    float ledCore = smoothstep(0.0052, 0.0012, ld);
    float ledGlow = exp(-ld * 52.0) * 0.42 + exp(-ld * 11.0) * 0.13;
    col += float3(0.83, 0.92, 1.0) * (ledCore * 2.4 + ledGlow);
    // Fixture housing shadow and soft wash thrown downward.
    float housing = smoothstep(0.011, 0.006, ld) * (1.0 - ledCore);
    col = mix(col, float3(0.016, 0.020, 0.026), housing * 0.82);
    float wash = exp(-abs(uv.y - 0.395) * 9.5) * smoothstep(0.55, 0.10, abs(uv.x - 0.225));
    col += float3(0.070, 0.092, 0.120) * wash;
    // Little end brackets.
    float capA = smoothstep(0.012, 0.008, length(uv - (la + float2(-0.012, 0.0))));
    float capB = smoothstep(0.012, 0.008, length(uv - (lb + float2(0.012, 0.0))));
    col = mix(col, float3(0.020, 0.025, 0.032), max(capA, capB) * 0.90);

    // Studio haze near the bottom edge of the wall.
    col += float3(0.040, 0.054, 0.072) * exp(-max(uv.y - 0.07, 0.0) * 6.0) * 0.55;

    // Slow LED shimmer.
    col *= 0.985 + 0.015 * sin(t * 0.8 + uv.x * 5.0);
    return col;
}



// ------------------------------------------------------------------ shades
float3 shadeChrome(float3 p, float3 n, float3 rd, float t) {
    float3 R = reflect(rd, n);
    float ndv = clamp(dot(n, -rd), 0.0, 1.0);
    float F = 0.80 + 0.20 * pow(1.0 - ndv, 5.0);
    float3 col = envMap(R, t) * F * float3(0.93, 0.96, 1.0);
    float ao = calcAO(p, n, t);
    col *= 0.76 + 0.24 * ao;
    // Hot pinpoint glints from the overhead LED.
    float3 ledDir = normalize(float3(0.10, 0.96, -0.18));
    float glint = pow(max(dot(R, ledDir), 0.0), 260.0);
    col += float3(0.9, 0.96, 1.0) * glint * 2.2;
    // Cool edge fill.
    float rim = pow(1.0 - ndv, 2.2);
    col += float3(0.14, 0.20, 0.28) * rim * 0.55;
    return col;
}

float3 traceReflection(float3 ro, float3 rd, float t) {
    float tt = 0.02;
    for (int i = 0; i < 44; i++) {
        float3 p = ro + rd * tt;
        if (p.y < 0.002) break;
        float d = map(p, t);
        if (d < 0.0025) {
            float3 n = calcNormal(p, t);
            return shadeChrome(p, n, rd, t);
        }
        tt += d;
        if (tt > 9.0) break;
    }
    return envMap(rd, t);
}

float3 shadeFloor(float3 pf, float3 rd, float t) {
    float3 nf = float3(0.0, 1.0, 0.0);
    float3 rr = reflect(rd, nf);
    float3 rcol = traceReflection(pf + float3(0.0, 0.003, 0.0), rr, t);
    float ndv = clamp(dot(-rd, nf), 0.0, 1.0);
    float fres = 0.045 + 0.955 * pow(1.0 - ndv, 5.0);
    float sh = softShadow(pf + float3(0.0, 0.004, 0.0), normalize(float3(-0.58, 0.62, 0.58)), t, 7.0);

    // Smoked brushed-steel floor.
    float brush = vnoise(float2(pf.x * 90.0, pf.z * 7.0)) - 0.5;
    float broad = fbm(pf.xz * 2.1 + 3.0) - 0.5;
    float3 base = float3(0.038, 0.047, 0.062) * (0.86 + 0.20 * broad + 0.12 * brush);
    // Machined floor panel seams.
    float seamX = min(abs(fract(pf.x * 0.62 + 0.5) - 0.5), 1.0);
    float lineX = smoothstep(0.012, 0.002, abs(fract(pf.x * 0.62 + 0.5) - 0.5));
    float lineZ = smoothstep(0.016, 0.003, abs(fract(pf.z * 0.70 + 0.5) - 0.5));
    float seams = clamp(lineX + lineZ, 0.0, 1.0) * smoothstep(4.5, 1.0, abs(pf.z));
    base *= 1.0 - 0.45 * seams;

    float3 col = base * (0.50 + 0.80 * sh);
    // Reflection rises at grazing angles; shadows pull the mirror down near contacts.
    float reflAmt = mix(0.20, 0.92, fres);
    col += rcol * reflAmt * (0.55 + 0.45 * sh) * (1.0 - 0.35 * seams);
    // Cool pool under the sculpture.
    float pool = exp(-length(pf.xz - float2(-0.15, 0.35)) * 2.3);
    col += float3(0.012, 0.018, 0.028) * pool;
    // Depth haze into the wall.
    float dist = length(pf - float3(0.0, 1.08, 3.85));
    float fog = 1.0 - exp(-max(dist - 2.8, 0.0) * 0.42);
    col = mix(col, float3(0.045, 0.057, 0.075), clamp(fog, 0.0, 1.0));
    return col;
}

float dust(float2 p, float2 org, float r, float phase) {
    float d = length(p - org);
    float tw = 0.55 + 0.45 * sin(phase);
    return smoothstep(r, 0.0, d) * tw;
}

float3 tonemap(float3 c) {
    // Soft shoulder keeps the LED and chrome glints clean without flattening the graphite.
    c = max(c, 0.0);
    c = c / (1.0 + c * 0.42);
    c = pow(c, float3(0.92));
    return c;
}

half4 main(float2 fragCoord) {
    float2 frag = fragCoord;
    float2 p = float2(frag.x - 0.5 * iResolution.x, 0.5 * iResolution.y - frag.y) / iResolution.y;
    p.y += uYShift;
    float aspect = iResolution.x / iResolution.y;
    float shift = clamp((aspect - 0.86) * 0.25, 0.0, 0.21);
    float2 uv = p - float2(shift, 0.0);

    // Camera.
    float3 ro = float3(0.0, 1.08, 3.85);
    float3 ta = float3(0.08, 0.82, 0.0);
    float3 fw = normalize(ta - ro);
    float3 rt = float3(1.0, 0.0, 0.0);
    float3 up = normalize(cross(rt, fw));
    float3 rd = normalize(uv.x * rt + uv.y * up + 1.05 * fw);

    // Analytic floor.
    float tFloor = rd.y < -0.0001 ? -ro.y / rd.y : 1e5;

    // Raymarch the sculpture, bounded by the floor.
    float tObj = 0.06;
    bool hit = false;
    float tmax = min(tFloor, 12.0);
    for (int i = 0; i < 88; i++) {
        float d = map(ro + rd * tObj, iTime);
        if (d < 0.0016) { hit = true; break; }
        tObj += d;
        if (tObj > tmax) break;
    }

    float3 col;
    if (hit) {
        float3 pos = ro + rd * tObj;
        float3 n = calcNormal(pos, iTime);
        col = shadeChrome(pos, n, rd, iTime);
    } else if (tFloor < 1e4) {
        float3 pf = ro + rd * tFloor;
        col = shadeFloor(pf, rd, iTime);
    } else {
        col = wall(p, uv, iTime);
    }

    // Floating cool dust motes catch the LED light in the air.
    float motes = 0.0;
    motes += dust(p, float2(shift + 0.43 + 0.02 * sin(iTime * 0.23), 0.19 + 0.02 * sin(iTime * 0.31 + 1.0)), 0.0040, iTime * 0.9 + 0.4);
    motes += dust(p, float2(shift - 0.47 + 0.02 * sin(iTime * 0.19 + 2.0), 0.30 + 0.03 * sin(iTime * 0.27)), 0.0028, iTime * 0.7 + 2.1);
    motes += dust(p, float2(shift + 0.27 + 0.03 * sin(iTime * 0.21 + 1.3), 0.36 + 0.02 * sin(iTime * 0.35 + 0.5)), 0.0024, iTime * 0.8 + 4.0);
    motes += dust(p, float2(shift - 0.34 + 0.02 * sin(iTime * 0.17 + 0.8), 0.10 + 0.02 * sin(iTime * 0.25 + 3.0)), 0.0022, iTime * 0.6 + 1.0);
    motes += dust(p, float2(shift + 0.58 + 0.02 * sin(iTime * 0.29 + 2.6), 0.07 + 0.02 * sin(iTime * 0.33)), 0.0030, iTime * 0.75 + 3.3);
    col += float3(0.55, 0.66, 0.82) * motes * 0.55;

    // Tone, vignette, fine film grain.
    col = tonemap(col);
    float vig = 1.0 - 0.36 * pow(clamp(length(p * float2(0.82, 1.04)) * 1.32, 0.0, 1.0), 2.4);
    col *= vig;
    float g = hash21(frag + fract(iTime) * 61.7) - 0.5;
    col += g * 0.016;
    col = clamp(col, 0.0, 1.0);
    return half4(col.x, col.y, col.z, 1.0);
}"""
}

// ------------------------------------------------------------------ Compose drawing helpers

/** Centre-crops [image] to fill the current draw bounds. */
internal fun DrawScope.drawImageCover(image: ImageBitmap) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val scale = max(w / image.width, h / image.height)
    val srcW = (w / scale).roundToInt().coerceIn(1, image.width)
    val srcH = (h / scale).roundToInt().coerceIn(1, image.height)
    val srcX = ((image.width - srcW) / 2f).roundToInt()
    val srcY = ((image.height - srcH) / 2f).roundToInt()
    drawImage(
        image = image,
        srcOffset = IntOffset(srcX, srcY),
        srcSize = IntSize(srcW, srcH),
        dstOffset = IntOffset.Zero,
        dstSize = IntSize(w.roundToInt().coerceAtLeast(1), h.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium
    )
}

/** Draws the exact baked Liquid Chrome card render, centre-cropped. */
internal fun DrawScope.drawLiquidChromeCard() {
    drawImageCover(LiquidChromeArt.cardImage)
}

/** Draws the circular liquid-chrome mark cropped from the exact shader render. */
internal fun DrawScope.drawLiquidChromeMark(cx: Float, cy: Float, span: Float) {
    val image = LiquidChromeArt.markImage
    val half = span * 0.5f
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset((cx - half).roundToInt(), (cy - half).roundToInt()),
        dstSize = IntSize(span.roundToInt().coerceAtLeast(1), span.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium
    )
}

/**
 * Live Liquid Chrome backdrop. Hardware-accelerated screens draw the AGSL studio in a
 * half-resolution layer scaled by the GPU; [live] animates the time uniform at ~12 fps and reduced
 * motion holds the static frame. Software canvases draw [staticImage] (the exact baked PNG).
 */
@Composable
internal fun LiquidChromeBackdrop(
    modifier: Modifier = Modifier,
    live: Boolean = true,
    staticImage: ImageBitmap? = null
) {
    val view = LocalView.current
    val reduce = LocalReduceMotion.current
    val inspection = LocalInspectionMode.current
    val shaders = remember(view.isHardwareAccelerated, inspection) {
        if (view.isHardwareAccelerated && !inspection) LiquidChromeArt.uiShaders else null
    }
    val fallback = staticImage ?: LiquidChromeArt.heroImage

    var phase by remember { mutableFloatStateOf(LiquidChromeArt.STATIC_TIME) }
    if (shaders != null && live && !reduce) {
        LaunchedEffect(shaders) {
            var last = 0L
            while (true) {
                withInfiniteAnimationFrameNanos { frame ->
                    if (last == 0L || frame - last >= LiquidChromeArt.FRAME_STEP_NANOS) {
                        last = frame
                        phase = (frame / 1_000_000_000f) % 600f
                    }
                }
            }
        }
    }

    Box(modifier) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (shaders != null) {
                // Half-resolution layer: soft studio light hides the upscale and raymarch cost
                // drops 4x.
                Canvas(
                    Modifier
                        .requiredSize(maxWidth * 0.5f, maxHeight * 0.5f)
                        .graphicsLayer {
                            scaleX = 2f
                            scaleY = 2f
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                ) {
                    val t = if (live && !reduce) phase else LiquidChromeArt.STATIC_TIME
                    val w = size.width.roundToInt().coerceAtLeast(1)
                    val h = size.height.roundToInt().coerceAtLeast(1)
                    var drawn = false
                    runCatching {
                        drawIntoCanvas { canvas -> drawn = shaders.draw(canvas.nativeCanvas, w, h, t, 0f) }
                    }
                    if (!drawn) drawImageCover(fallback)
                }
            } else {
                Canvas(Modifier.fillMaxSize()) { drawImageCover(fallback) }
            }
        }
    }
}
