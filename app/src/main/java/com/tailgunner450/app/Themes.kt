package com.tailgunner450.app

/** Which shelf a palette sits on in the Dash tab. Purely local presentation metadata. */
enum class ThemeCollection(val label: String, val note: String) {
    GUERRILLA("Guerrilla 450 colours", "Every factory finish, translated into light"),
    HERITAGE("Heritage editions", "Five limited editions that made history")
}

/**
 * Signature artwork drawn on the dash home sky (behind the clock and media card, in the clear
 * corner zones), on the theme cards and on the phone's themed backdrop. One motif per palette so
 * no two themes share the same artwork, not just the same colours.
 */
enum class ThemeMotif(val label: String) {
    GUERRILLA("Guerrilla 450"),
    PRISM("Prism"),
    HORNET("Hornet"),
    FLARE("Flare"),
    GILD("Gilt"),
    CHROME("Chrome"),
    PATINA("Patina"),
    ASH("Ash"),
    SLASH("Slash"),
    APEX("Apex"),
    PULSE("Pulse"),
    MADRAS("Madras"),
    SHIFT("Shift"),
    SQUADRON("Stencil"),
    TONUP("Ton-Up"),
    TRICOLOUR("Tricolour")
}

/** How the horizon motif line is drawn across the dash home screen. */
enum class HorizonStyle(val label: String) {
    SWEEP("Sweep"),
    BEAM("Beam"),
    DASH("Dash"),
    WAVE("Wave"),
    ARCH("Arch"),
    DOUBLE("Double")
}

/** Subtle texture laid over the sky gradient before the lights and motif go on. */
enum class SkyPattern(val label: String) {
    NONE("Clean"),
    GRID("Grid"),
    DOTS("Dots"),
    SCANLINE("Scan"),
    DIAGONAL("Slant"),
    CONTOUR("Contour"),
    WEAVE("Weave"),
    STARS("Stars")
}

/** Instrument rings rising from the bottom of the round glass. */
enum class RingStyle(val label: String) {
    TACHO("Tacho"),
    ORBIT("Orbit"),
    DIAL("Dial"),
    MINIMAL("Minimal"),
    NONE("None")
}

/** Clock and display typeface flavour, shared with the phone's headline typography. */
enum class ThemeFace(val label: String) {
    GROTESK("Grotesk"),
    CONDENSED("Condensed"),
    SERIF("Serif"),
    MONO("Mono"),
    BLACK("Black")
}

/**
 * Studio palettes shared by the phone UI and the 526x300 dash canvas. Beyond the core colours,
 * each theme carries its own light placement, sky texture, horizon treatment, instrument rings,
 * signature motif and display face, so switching themes changes the whole instrument's character
 * and not only its two accent colours.
 */
data class DashTheme(
    val id: String,
    val name: String,
    val blurb: String,
    val bgTop: Int,
    val bgBottom: Int,
    val accent: Int,
    val accent2: Int,
    val glow: Int,
    val collection: ThemeCollection = ThemeCollection.GUERRILLA,
    val ink: Int = 0xFFF5F1E8.toInt(),
    val muted: Int = 0xFFA9A69C.toInt(),
    // Studio layers. Every catalogue palette sets them; the defaults keep the renderer's original
    // two-stop, single opaque-pool look for any palette that leaves them unset.
    /** Middle stop for the three-stop vertical sky; null keeps the original two stops. */
    val bgMid: Int? = null,
    /** Second light pool; null draws none (and selects the legacy sky path). */
    val glow2: Int? = null,
    /** Date line under the clock; null keeps the original accent/ink blend. */
    val subInk: Int? = null,
    /** Arrival time in the navigation ETA chip; null keeps the accent colour. */
    val etaInk: Int? = null,
    /** Glass fill for the home-screen media card. */
    val glass: Int = 0x99101317.toInt(),
    /** Fill for the turn card, ETA chip and other standard panels. */
    val panel: Int = 0xE6121518.toInt(),
    /** Fill for the incoming/active call pill. */
    val panelStrong: Int = 0xF0121518.toInt(),
    /** Fill for the transient toast. */
    val toast: Int = 0xE6000000.toInt(),
    /** Border colour for cards and chips; null keeps each element's original accent/ink tint. */
    val hairline: Int? = null,
    /** Opaque wallpaper scrim colour (alpha is applied by the renderer). */
    val scrim: Int = 0xFF000000.toInt(),
    /** When set, enables the theme's horizon motif and its crown tick at 12 o'clock. */
    val horizon: Int? = null,
    /** Second sweep colour for a duotone horizon (left [horizon], right [horizon2]); needs [horizon]. */
    val horizon2: Int? = null,
    // ---- character layers (motif, lights, texture, rings, typeface) ----
    /** Signature artwork drawn in the clear corners of the home sky. */
    val motif: ThemeMotif = ThemeMotif.GUERRILLA,
    /** How the horizon line is drawn. */
    val horizonStyle: HorizonStyle = HorizonStyle.SWEEP,
    /** Vertical position of the horizon line in dash pixels (must stay below the media card). */
    val horizonY: Float = 232f,
    /** Subtle sky texture laid under the motif. */
    val pattern: SkyPattern = SkyPattern.NONE,
    /** Instrument rings rising from the bottom of the dial. */
    val rings: RingStyle = RingStyle.TACHO,
    /** Display face for the dash clock and the phone's headlines. */
    val face: ThemeFace = ThemeFace.GROTESK,
    /** Key light centre and radius, in 526x300 dash pixels. */
    val keyX: Float = 263f,
    val keyY: Float = 70f,
    val keyR: Float = 300f,
    /** Second pool centre and radius, in 526x300 dash pixels. */
    val poolX: Float = 40f,
    val poolY: Float = 292f,
    val poolR: Float = 290f
)

object DashThemes {
    /** The flagship palette, used on first install and whenever a stored id no longer exists. */
    const val DEFAULT_ID = "bluehour"

    val all: List<DashTheme> = listOf(
        // ---------------------------------------------------------------- Guerrilla 450 factory colours
        // 2026 Dash, Twilight Blue - the flagship. The dedicated Twilight Wing path replaces
        // the usual horizon, texture and ring layers with an ink-black cyclorama, negative fill,
        // overhead haze and a reflective studio floor around the real photographic motorcycle.
        // A warm headlamp practical and the paint's cobalt reflections provide the only colour.
        DashTheme(
            "bluehour", "Blue Hour", "Twilight Blue — cobalt dusk, lit in profile",
            bgTop = 0xFF07162E.toInt(), bgBottom = 0xFF01030A.toInt(),
            accent = 0xFF82B6FF.toInt(), accent2 = 0xFFF5C45A.toInt(), glow = 0xFF123D74.toInt(),
            collection = ThemeCollection.GUERRILLA,
            bgMid = 0xFF061227.toInt(), glow2 = 0xFF151B44.toInt(),
            ink = 0xFFF4F7FF.toInt(), muted = 0xFFA6BBDF.toInt(),
            subInk = 0xFFF2D28E.toInt(), etaInk = 0xFFF5C45A.toInt(),
            glass = 0xCC071633.toInt(), panel = 0xEB071633.toInt(), panelStrong = 0xF5071633.toInt(),
            toast = 0xEB071633.toInt(), hairline = 0x6682B6FF.toInt(),
            scrim = 0xFF030A1C.toInt(), horizon = 0xFFF5C45A.toInt(), horizon2 = 0xFF82B6FF.toInt(),
            motif = ThemeMotif.GUERRILLA, horizonStyle = HorizonStyle.SWEEP, horizonY = 232f,
            pattern = SkyPattern.STARS, rings = RingStyle.ORBIT, face = ThemeFace.GROTESK,
            keyX = 430f, keyY = 88f, keyR = 280f, poolX = 70f, poolY = 270f, poolR = 300f
        ),
        // Flash, Brava Blue: porcelain-white tank and tail, cobalt graphics, blue rims. Bright,
        // crisp and glacial: a top-right porcelain key light, slanted shards and an arched horizon.
        DashTheme(
            "cobaltcrest", "Porcelain Ice", "Brava Blue — porcelain white and cobalt ice",
            bgTop = 0xFF102A4C.toInt(), bgBottom = 0xFF030812.toInt(),
            accent = 0xFF8FD3FF.toInt(), accent2 = 0xFFEAF2FA.toInt(), glow = 0xFF1C4A8A.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF7FAFF.toInt(), muted = 0xFFACBFD9.toInt(),
            bgMid = 0xFF08172E.toInt(), glow2 = 0xFF0E3A66.toInt(),
            subInk = 0xFFD9E9FA.toInt(), etaInk = 0xFFEAF2FA.toInt(),
            glass = 0xCC081A34.toInt(), panel = 0xEB081A34.toInt(), panelStrong = 0xF5081A34.toInt(),
            toast = 0xEB081A34.toInt(), hairline = 0x668FD3FF.toInt(),
            scrim = 0xFF040D1C.toInt(), horizon = 0xFFEAF2FA.toInt(), horizon2 = 0xFF4E9EFF.toInt(),
            motif = ThemeMotif.PRISM, horizonStyle = HorizonStyle.ARCH, horizonY = 230f,
            pattern = SkyPattern.DIAGONAL, rings = RingStyle.DIAL, face = ThemeFace.CONDENSED,
            keyX = 410f, keyY = 48f, keyR = 250f, poolX = 468f, poolY = 268f, poolR = 270f
        ),
        // Flash, Yellow Ribbon: blacked-out tri-tone with a wasp-yellow tank and purple tail and
        // rims. High-voltage: warm key light left, violet pool right, hornet stripes and a beam.
        DashTheme(
            "waspseason", "Hornet Voltage", "Yellow Ribbon — wasp yellow, violet sting",
            bgTop = 0xFF1B1608.toInt(), bgBottom = 0xFF060409.toInt(),
            accent = 0xFFFFD23F.toInt(), accent2 = 0xFFB58CFF.toInt(), glow = 0xFF4A3A0C.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFFFF9E8.toInt(), muted = 0xFFBDB39E.toInt(),
            bgMid = 0xFF120B18.toInt(), glow2 = 0xFF2B1445.toInt(),
            subInk = 0xFFF2E3A8.toInt(), etaInk = 0xFFFFD23F.toInt(),
            glass = 0xCC140F06.toInt(), panel = 0xEB120D06.toInt(), panelStrong = 0xF5120D06.toInt(),
            toast = 0xEB120D06.toInt(), hairline = 0x66FFD23F.toInt(),
            scrim = 0xFF0B0710.toInt(), horizon = 0xFFFFD23F.toInt(), horizon2 = 0xFFA57BFF.toInt(),
            motif = ThemeMotif.HORNET, horizonStyle = HorizonStyle.BEAM, horizonY = 236f,
            pattern = SkyPattern.SCANLINE, rings = RingStyle.TACHO, face = ThemeFace.BLACK,
            keyX = 96f, keyY = 92f, keyR = 270f, poolX = 478f, poolY = 258f, poolR = 280f
        ),
        // Dash, Playa Black: all-black bike with a red and golden flash along the tank. Smouldering
        // midnight: a red-gold flare top-right, a quiet serif clock and minimal arcs.
        DashTheme(
            "playanoir", "Ember Noir", "Playa Black — midnight paint, red-gold flare",
            bgTop = 0xFF171110.toInt(), bgBottom = 0xFF040303.toInt(),
            accent = 0xFFFF6B57.toInt(), accent2 = 0xFFF6C453.toInt(), glow = 0xFF3A1510.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFFFF5EE.toInt(), muted = 0xFFBFAEA6.toInt(),
            bgMid = 0xFF0D0908.toInt(), glow2 = 0xFF2B2008.toInt(),
            subInk = 0xFFF2C98B.toInt(), etaInk = 0xFFF6C453.toInt(),
            glass = 0xCC140D0C.toInt(), panel = 0xEB140D0C.toInt(), panelStrong = 0xF5140D0C.toInt(),
            toast = 0xEB140D0C.toInt(), hairline = 0x66FF6B57.toInt(),
            scrim = 0xFF070404.toInt(), horizon = 0xFFFF6B57.toInt(), horizon2 = 0xFFF6C453.toInt(),
            motif = ThemeMotif.FLARE, horizonStyle = HorizonStyle.BEAM, horizonY = 234f,
            pattern = SkyPattern.SCANLINE, rings = RingStyle.MINIMAL, face = ThemeFace.SERIF,
            keyX = 263f, keyY = 84f, keyR = 280f, poolX = 86f, poolY = 280f, poolR = 270f
        ),
        // Dash, Gold Dip: liquid gold tank and tail against a crimson nose and front mudguard.
        // Opulent and molten: nested gilt swashes top-left over a double horizon and a serif clock.
        DashTheme(
            "gildedember", "Molten Gilt", "Gold Dip — liquid gold and crimson over steel",
            bgTop = 0xFF241708.toInt(), bgBottom = 0xFF070403.toInt(),
            accent = 0xFFF7C948.toInt(), accent2 = 0xFFFF5E4D.toInt(), glow = 0xFF5A3A0E.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFFFF7E6.toInt(), muted = 0xFFC8B28E.toInt(),
            bgMid = 0xFF160D06.toInt(), glow2 = 0xFF4A1010.toInt(),
            subInk = 0xFFF5D58A.toInt(), etaInk = 0xFFFFD36B.toInt(),
            glass = 0xCC1A1006.toInt(), panel = 0xEB1A1006.toInt(), panelStrong = 0xF51A1006.toInt(),
            toast = 0xEB1A1006.toInt(), hairline = 0x66F7C948.toInt(),
            scrim = 0xFF0B0603.toInt(), horizon = 0xFFFFD05A.toInt(), horizon2 = 0xFFFF5A4A.toInt(),
            motif = ThemeMotif.GILD, horizonStyle = HorizonStyle.DOUBLE, horizonY = 236f,
            pattern = SkyPattern.CONTOUR, rings = RingStyle.DIAL, face = ThemeFace.SERIF,
            keyX = 200f, keyY = 66f, keyR = 300f, poolX = 440f, poolY = 294f, poolR = 280f
        ),
        // Analogue, Smoke Silver: silver-grey tank and panels over a blacked-out frame. Cool,
        // precise liquid metal: a top-centre specular key, brushed bars, grid and orbiting arcs.
        DashTheme(
            "quicksilver", "Liquid Chrome", "Smoke Silver — liquid metal over black steel",
            bgTop = 0xFF1D2127.toInt(), bgBottom = 0xFF050608.toInt(),
            accent = 0xFFE6ECF2.toInt(), accent2 = 0xFF9CC8F0.toInt(), glow = 0xFF3A4350.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF7F9FB.toInt(), muted = 0xFFAAB3BF.toInt(),
            bgMid = 0xFF101318.toInt(), glow2 = 0xFF232A33.toInt(),
            subInk = 0xFFD6DEE8.toInt(), etaInk = 0xFFE6ECF2.toInt(),
            glass = 0xCC11151A.toInt(), panel = 0xEB11151A.toInt(), panelStrong = 0xF511151A.toInt(),
            toast = 0xEB11151A.toInt(), hairline = 0x66E6ECF2.toInt(),
            scrim = 0xFF07090C.toInt(), horizon = 0xFFE6ECF2.toInt(), horizon2 = 0xFF8FA6BF.toInt(),
            motif = ThemeMotif.CHROME, horizonStyle = HorizonStyle.SWEEP, horizonY = 230f,
            pattern = SkyPattern.GRID, rings = RingStyle.ORBIT, face = ThemeFace.CONDENSED,
            keyX = 263f, keyY = 58f, keyR = 300f, poolX = 450f, poolY = 286f, poolR = 260f
        ),
        // Peix Bronze: stealthy bronze bodywork; the second light is the cool verdigris of aged
        // bronze. Old-soul metal: patina rings top-left, a wavy horizon and a warm serif clock.
        DashTheme(
            "bronzepatina", "Relic Bronze", "Peix Bronze — stealthy bronze and verdigris",
            bgTop = 0xFF1A1710.toInt(), bgBottom = 0xFF060504.toInt(),
            accent = 0xFFD9A86C.toInt(), accent2 = 0xFF8FB8A8.toInt(), glow = 0xFF3B2A14.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF6F0E4.toInt(), muted = 0xFFB3AA96.toInt(),
            bgMid = 0xFF100E0A.toInt(), glow2 = 0xFF16302A.toInt(),
            subInk = 0xFFDCC49B.toInt(), etaInk = 0xFFE7C08A.toInt(),
            glass = 0xCC130F0A.toInt(), panel = 0xEB130F0A.toInt(), panelStrong = 0xF5130F0A.toInt(),
            toast = 0xEB130F0A.toInt(), hairline = 0x66D9A86C.toInt(),
            scrim = 0xFF080604.toInt(), horizon = 0xFFD9A86C.toInt(), horizon2 = 0xFF8FB8A8.toInt(),
            motif = ThemeMotif.PATINA, horizonStyle = HorizonStyle.WAVE, horizonY = 234f,
            pattern = SkyPattern.CONTOUR, rings = RingStyle.ORBIT, face = ThemeFace.SERIF,
            keyX = 120f, keyY = 80f, keyR = 280f, poolX = 430f, poolY = 282f, poolR = 280f
        ),
        // Shadow Ash Green: a charcoal-green tank; sage instrument light over ash-grey mist.
        // Smoky and still: soft ash drifts top-centre, low dots and one quiet arc.
        DashTheme(
            "ashfall", "Moss & Ash", "Shadow Ash Green — charcoal ash over moss",
            bgTop = 0xFF1B211D.toInt(), bgBottom = 0xFF060807.toInt(),
            accent = 0xFF9FD4B6.toInt(), accent2 = 0xFFD9C7A3.toInt(), glow = 0xFF2C3A32.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF1F5EF.toInt(), muted = 0xFFA6B5AB.toInt(),
            bgMid = 0xFF101412.toInt(), glow2 = 0xFF1C2622.toInt(),
            subInk = 0xFFC7DCCB.toInt(), etaInk = 0xFFD9C7A3.toInt(),
            glass = 0xCC0E1411.toInt(), panel = 0xEB0E1411.toInt(), panelStrong = 0xF50E1411.toInt(),
            toast = 0xEB0E1411.toInt(), hairline = 0x669FD4B6.toInt(),
            scrim = 0xFF050807.toInt(), horizon = 0xFF9FD4B6.toInt(), horizon2 = 0xFFD9C7A3.toInt(),
            motif = ThemeMotif.ASH, horizonStyle = HorizonStyle.WAVE, horizonY = 238f,
            pattern = SkyPattern.DOTS, rings = RingStyle.MINIMAL, face = ThemeFace.SERIF,
            keyX = 263f, keyY = 96f, keyR = 290f, poolX = 60f, poolY = 292f, poolR = 280f
        ),
        // 2026 Apex Green: deep green-teal bodywork, a fluoro-lime tank slash and blue tail.
        // Feral and electric: a lime lightning slash across the top-right, acid scanlines, black clock.
        DashTheme(
            "acidcanopy", "Acid Bloom", "Apex Green — deep canopy slashed with lime",
            bgTop = 0xFF0A2622.toInt(), bgBottom = 0xFF020608.toInt(),
            accent = 0xFFC8F65A.toInt(), accent2 = 0xFF4DA3FF.toInt(), glow = 0xFF0F4A3A.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF4FBEF.toInt(), muted = 0xFF9BB8AD.toInt(),
            bgMid = 0xFF06171A.toInt(), glow2 = 0xFF16324F.toInt(),
            subInk = 0xFFD7F29A.toInt(), etaInk = 0xFFC8F65A.toInt(),
            glass = 0xCC051715.toInt(), panel = 0xEB051715.toInt(), panelStrong = 0xF5051715.toInt(),
            toast = 0xEB051715.toInt(), hairline = 0x66C8F65A.toInt(),
            scrim = 0xFF020708.toInt(), horizon = 0xFFC8F65A.toInt(), horizon2 = 0xFF3F8CFF.toInt(),
            motif = ThemeMotif.SLASH, horizonStyle = HorizonStyle.BEAM, horizonY = 232f,
            pattern = SkyPattern.SCANLINE, rings = RingStyle.ORBIT, face = ThemeFace.BLACK,
            keyX = 120f, keyY = 70f, keyR = 280f, poolX = 470f, poolY = 300f, poolR = 280f
        ),
        // 2026 Apex Red: race-red tank, dark graphite graphics and red rim tape. Pure pace: racing
        // chevrons top-left, slanted graphite, tacho sweep and a heavy black clock.
        DashTheme(
            "scarletapex", "Redline Heat", "Apex Red — race red cut with graphite",
            bgTop = 0xFF1F1418.toInt(), bgBottom = 0xFF060406.toInt(),
            accent = 0xFFFF5A5F.toInt(), accent2 = 0xFFC9CDD4.toInt(), glow = 0xFF4A1118.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFFFF5F4.toInt(), muted = 0xFFC4ADB0.toInt(),
            bgMid = 0xFF120C0F.toInt(), glow2 = 0xFF282B31.toInt(),
            subInk = 0xFFF5C2BE.toInt(), etaInk = 0xFFFFD9D4.toInt(),
            glass = 0xCC140B0E.toInt(), panel = 0xEB140B0E.toInt(), panelStrong = 0xF5140B0E.toInt(),
            toast = 0xEB140B0E.toInt(), hairline = 0x66FF5A5F.toInt(),
            scrim = 0xFF080406.toInt(), horizon = 0xFFFF5A5F.toInt(), horizon2 = 0xFFC9CDD4.toInt(),
            motif = ThemeMotif.APEX, horizonStyle = HorizonStyle.SWEEP, horizonY = 236f,
            pattern = SkyPattern.DIAGONAL, rings = RingStyle.TACHO, face = ThemeFace.BLACK,
            keyX = 400f, keyY = 66f, keyR = 290f, poolX = 60f, poolY = 290f, poolR = 270f
        ),
        // 2026 Apex Black: graphite tank and side panels, red Royal Enfield graphics and red rim
        // tape. Taut and nocturnal: an ECG redline pulse, dashed horizon, dial ticks and a mono clock.
        DashTheme(
            "apexnoir", "Graphite Pulse", "Apex Black — graphite stealth, redline pulse",
            bgTop = 0xFF17181C.toInt(), bgBottom = 0xFF050506.toInt(),
            accent = 0xFFFF4D57.toInt(), accent2 = 0xFFAEB6C2.toInt(), glow = 0xFF343844.toInt(),
            collection = ThemeCollection.GUERRILLA,
            ink = 0xFFF6F7F9.toInt(), muted = 0xFFA9AEB8.toInt(),
            bgMid = 0xFF0E0F12.toInt(), glow2 = 0xFF3A1016.toInt(),
            subInk = 0xFFE3A7AA.toInt(), etaInk = 0xFFFF8A8F.toInt(),
            glass = 0xCC0C0D10.toInt(), panel = 0xEB0C0D10.toInt(), panelStrong = 0xF50C0D10.toInt(),
            toast = 0xEB0C0D10.toInt(), hairline = 0x66FF4D57.toInt(),
            scrim = 0xFF060607.toInt(), horizon = 0xFFFF4D57.toInt(), horizon2 = 0xFFAEB6C2.toInt(),
            motif = ThemeMotif.PULSE, horizonStyle = HorizonStyle.DASH, horizonY = 232f,
            pattern = SkyPattern.GRID, rings = RingStyle.DIAL, face = ThemeFace.MONO,
            keyX = 263f, keyY = 60f, keyR = 300f, poolX = 460f, poolY = 280f, poolR = 260f
        ),

        // ---------------------------------------------------------------- heritage editions
        // 2021 120th Anniversary Twins (Interceptor & Continental GT 650): Black Chrome tank,
        // hand-painted gold Madras pinstripes, handcrafted brass badge and a rich brown seat.
        // Regal craft: a Madras pinstripe lattice in the corners, woven texture and a serif clock.
        DashTheme(
            "madraschrome", "Gilded Madras", "120th Twins — black chrome and gold Madras",
            bgTop = 0xFF1A1B1E.toInt(), bgBottom = 0xFF050607.toInt(),
            accent = 0xFFF0C775.toInt(), accent2 = 0xFFC07A4E.toInt(), glow = 0xFF3A2E18.toInt(),
            collection = ThemeCollection.HERITAGE,
            ink = 0xFFFBF6EA.toInt(), muted = 0xFFC0B199.toInt(),
            bgMid = 0xFF101114.toInt(), glow2 = 0xFF3A2118.toInt(),
            subInk = 0xFFE8C98A.toInt(), etaInk = 0xFFF0C775.toInt(),
            glass = 0xCC111215.toInt(), panel = 0xEB111215.toInt(), panelStrong = 0xF5111215.toInt(),
            toast = 0xEB111215.toInt(), hairline = 0x66F0C775.toInt(),
            scrim = 0xFF070708.toInt(), horizon = 0xFFF0C775.toInt(), horizon2 = 0xFFC07A4E.toInt(),
            motif = ThemeMotif.MADRAS, horizonStyle = HorizonStyle.DOUBLE, horizonY = 230f,
            pattern = SkyPattern.WEAVE, rings = RingStyle.DIAL, face = ThemeFace.SERIF,
            keyX = 263f, keyY = 64f, keyR = 290f, poolX = 90f, poolY = 292f, poolR = 280f
        ),
        // 2026 Classic 650 125th Anniversary "Hypershift": paint that shifts red to gold with a
        // green flash at the edge, gold 125 crest, quilted brown leather seat, blacked-out engine.
        // Flamboyant rush: a three-tone colour-shift fan top-right, a wave horizon and heavy black clock.
        DashTheme(
            "hypershift", "Kaleido Rush", "Classic 650 Hypershift — red, gold, green",
            bgTop = 0xFF2A0D0A.toInt(), bgBottom = 0xFF070303.toInt(),
            accent = 0xFFFF5C4D.toInt(), accent2 = 0xFFF4C15A.toInt(), glow = 0xFF5A1B0A.toInt(),
            collection = ThemeCollection.HERITAGE,
            ink = 0xFFFFF4E6.toInt(), muted = 0xFFCBA895.toInt(),
            bgMid = 0xFF170806.toInt(), glow2 = 0xFF234427.toInt(),
            subInk = 0xFFF0C27A.toInt(), etaInk = 0xFFFFCB6B.toInt(),
            glass = 0xCC1B0806.toInt(), panel = 0xEB1B0806.toInt(), panelStrong = 0xF51B0806.toInt(),
            toast = 0xEB1B0806.toInt(), hairline = 0x66F4C15A.toInt(),
            scrim = 0xFF0B0403.toInt(), horizon = 0xFFFF5C4D.toInt(), horizon2 = 0xFFF4C15A.toInt(),
            motif = ThemeMotif.SHIFT, horizonStyle = HorizonStyle.WAVE, horizonY = 236f,
            pattern = SkyPattern.NONE, rings = RingStyle.ORBIT, face = ThemeFace.BLACK,
            keyX = 160f, keyY = 80f, keyR = 290f, poolX = 400f, poolY = 260f, poolR = 300f
        ),
        // 1940–45 WD/RE Flying Flea 125: olive drab (SCC 15) and service brown (SCC 2) with khaki
        // stencil markings, built to be dropped by parachute behind enemy lines.
        // Field-built: a khaki stencil star, dotted drab sky, a dashed horizon and a mono field clock.
        DashTheme(
            "dropzone", "Olive Squadron", "Flying Flea 125 — olive drab, service brown",
            bgTop = 0xFF1D2415.toInt(), bgBottom = 0xFF070905.toInt(),
            accent = 0xFFD8C48A.toInt(), accent2 = 0xFFB07A4A.toInt(), glow = 0xFF34401F.toInt(),
            collection = ThemeCollection.HERITAGE,
            ink = 0xFFF5F0DF.toInt(), muted = 0xFFADA98F.toInt(),
            bgMid = 0xFF12170D.toInt(), glow2 = 0xFF3A2617.toInt(),
            subInk = 0xFFDCCB9C.toInt(), etaInk = 0xFFE8CE8C.toInt(),
            glass = 0xCC12170C.toInt(), panel = 0xEB12170C.toInt(), panelStrong = 0xF512170C.toInt(),
            toast = 0xEB12170C.toInt(), hairline = 0x66D8C48A.toInt(),
            scrim = 0xFF070905.toInt(), horizon = 0xFFD8C48A.toInt(), horizon2 = 0xFFB07A4A.toInt(),
            motif = ThemeMotif.SQUADRON, horizonStyle = HorizonStyle.DASH, horizonY = 238f,
            pattern = SkyPattern.DOTS, rings = RingStyle.TACHO, face = ThemeFace.MONO,
            keyX = 110f, keyY = 92f, keyR = 280f, poolX = 430f, poolY = 286f, poolR = 270f
        ),
        // 1965–67 Continental GT 250: bright cherry-red glassfibre tank, polychrome-silver frame
        // and chrome against a black-cherry night; instrument light is chrome, cherries are the accent.
        // Ton-up swagger: twin chrome cockpit gauges with cherry needles and redlines, a
        // cherry-to-chrome double horizon, a steel-blue engineering grid, tacho ticks and a serif clock.
        DashTheme(
            "tonupcherry", "Cherry Chrome", "Continental GT 250 — cherry red, chrome",
            bgTop = 0xFF240A10.toInt(), bgBottom = 0xFF050203.toInt(),
            accent = 0xFFEDF2F7.toInt(), accent2 = 0xFFFF4656.toInt(), glow = 0xFF5A111B.toInt(),
            collection = ThemeCollection.HERITAGE,
            ink = 0xFFFCF7F4.toInt(), muted = 0xFFC7B6B9.toInt(),
            bgMid = 0xFF120608.toInt(), glow2 = 0xFF223040.toInt(),
            subInk = 0xFFF2CDD0.toInt(), etaInk = 0xFFFF8A94.toInt(),
            glass = 0xCC19090D.toInt(), panel = 0xEB19090D.toInt(), panelStrong = 0xF519090D.toInt(),
            toast = 0xEB19090D.toInt(), hairline = 0x66EDF2F7.toInt(),
            scrim = 0xFF080405.toInt(), horizon = 0xFFFF4656.toInt(), horizon2 = 0xFFE3ECF5.toInt(),
            motif = ThemeMotif.TONUP, horizonStyle = HorizonStyle.DOUBLE, horizonY = 232f,
            pattern = SkyPattern.GRID, rings = RingStyle.TACHO, face = ThemeFace.SERIF,
            keyX = 263f, keyY = 72f, keyR = 290f, poolX = 86f, poolY = 288f, poolR = 280f
        ),
        // 2025 Shotgun 650 × ICON Motorsports Edition: red, white and blue tri-tone livery, gold
        // contrast-cut rims, blue shock springs, red seat, blacked-out engine and frame.
        // Loud and proud: three tricolour ribbons top-left, a star top-right, starlit sky and condensed clock.
        DashTheme(
            "onethousand", "Tricolour Blitz", "Shotgun 650 × ICON — red, white and blue",
            bgTop = 0xFF0B1A36.toInt(), bgBottom = 0xFF03050B.toInt(),
            accent = 0xFFF5F7FA.toInt(), accent2 = 0xFFFF5A5F.toInt(), glow = 0xFF1B3D7A.toInt(),
            collection = ThemeCollection.HERITAGE,
            ink = 0xFFFAFBFD.toInt(), muted = 0xFFA7B4CC.toInt(),
            bgMid = 0xFF071022.toInt(), glow2 = 0xFF3A1420.toInt(),
            subInk = 0xFFF0D7A0.toInt(), etaInk = 0xFFF5C65C.toInt(),
            glass = 0xCC071227.toInt(), panel = 0xEB071227.toInt(), panelStrong = 0xF5071227.toInt(),
            toast = 0xEB071227.toInt(), hairline = 0x66F5F7FA.toInt(),
            scrim = 0xFF03060D.toInt(), horizon = 0xFF4E9BFF.toInt(), horizon2 = 0xFFFF5A5F.toInt(),
            motif = ThemeMotif.TRICOLOUR, horizonStyle = HorizonStyle.BEAM, horizonY = 234f,
            pattern = SkyPattern.STARS, rings = RingStyle.TACHO, face = ThemeFace.CONDENSED,
            keyX = 400f, keyY = 70f, keyR = 290f, poolX = 90f, poolY = 286f, poolR = 280f
        )
    )

    fun byId(id: String): DashTheme =
        all.firstOrNull { it.id == id } ?: all.firstOrNull { it.id == DEFAULT_ID } ?: all.first()

    fun inCollection(collection: ThemeCollection): List<DashTheme> = all.filter { it.collection == collection }
}
