# Positioning

A short reference keeping TailGunner's product story consistent across the README, release notes,
and store listing drafts.

## One-line pitch

Google Maps on the round Tripper Dash with your phone screen off, album art mode, handlebar stick
controls, eleven seamless 16-second HDR video themes, and your own live photo and video wallpapers.

## Core framing

- **Alternatives:** the stock Royal Enfield app and Tripper screens, Android Auto bridging
  (`REau`), community maps and companions (`TripperDash++` on iOS, `Dash Nav`, `OpenDash`,
  `Cow Tripper Dash`, `better-dash`), a handlebar phone mount, or no dash maps. Full notes in
  [`ECOSYSTEM.md`](ECOSYSTEM.md).
- **What sets TailGunner apart:**
  - Drives Google Maps on a hidden `2400 × 1140 @ 210 dpi` virtual display with the Royal Enfield
    app closed.
  - **Ride Lock** turns the phone panel off while the stream keeps running; navigation keeps
    going when the phone locks or sleeps in a pocket.
  - **Maps follows the dash's light/dark theme.** Dash Dark switches night mode on; Dash Auto tracks
    sunrise and sunset where you ride (pair Google Maps Color scheme: Automatic with Auto, Night
    with Dark).
  - **Album art mode** switches the idle home screen to a full-bleed record sleeve when music plays.
  - Purpose-built for the `526 × 300` stream framed inside a `263 px` circular visor.
  - **TailGunner Line:** 40 original Canvas manoeuvre glyphs tuned for left-hand traffic.
  - **16 themes:** 11 Guerrilla 450 factory finishes backed by offline-rendered 16 s HDR MP4
    loops plus lossless PNG posters, and 5 Heritage palettes.
  - **Your own live wallpapers:** a private library of up to eight photos and short MP4 videos in
    **Dash → Wallpaper**. Photos hold for 10/20/40/60 s with focus and zoom framing; videos play
    their full length (up to 30 s, 1080p) at ≤ 6 fps on the dash. The playlist replaces the theme
    film in Full mode under the scrims; motion off keeps the first entry as a still.
  - Local-first (zero accounts, analytics, ads, or cloud backend), loopback simulator, and MIT
    source.
- **Best fit:** 2026 Royal Enfield Guerrilla 450 riders on Android 14+ comfortable with Shizuku and
  sideloading until the future Play Store edition ships.

## Comparing with the stock app

Royal Enfield's Tripper Dash FAQ requires the RE app to project turn-by-turn or full-map
navigation. A March 2026 update began rolling out locked-screen navigation on Android, with uneven
availability across models according to riders.

Use accurate wording:
- Say **"does not need the Royal Enfield app"** and **"screen-off navigation"**.
- Do not claim TailGunner works with the phone powered off or force-stopped.
- Do not claim the official app "can't" do screen-off navigation.

Full dated notes and sources live in [`COMPARISON.md`](COMPARISON.md).

## Comparing with other Tripper projects

REau brings Android Auto (and the Tripper Pod) to the dash; TripperDash++ is an iOS app with its
own 3D map, routing and voice guidance; Dash Nav streams hidden Google Maps with fewer extras;
OpenDash adds garage, expenses, ride history, and GIF wallpapers; Cow Tripper Dash and better-dash
build their own OSM/Python navigation. TailGunner stays focused on Google Maps with the phone
asleep, Ride Lock, album art mode, film themes and a live photo/video wallpaper library under MIT.
See [`ECOSYSTEM.md`](ECOSYSTEM.md) for the dated feature table and gaps.

## Who it is for

- 2026 Royal Enfield Guerrilla 450 owners with the round Tripper Dash.
- Riders who want Google Maps guidance, music, and calls without keeping their phone screen lit.
- Builders who want readable, local-first Kotlin/Compose source under MIT.

## Who it is not for

- Motorcycles without the round Tripper Dash, or iOS / Android below 14.
- Anyone expecting an official Royal Enfield product or a finished Play Store download today.
- Riders needing built-in offline routing without Google Maps offline maps.

## Voice

Direct, technical, and honest. Short sentences, exact units (`526 × 300`, `≤ 6 fps`, `16.0 s`,
`2400 × 1140`), and clear splits between what is verified on a phone and what still needs the bike.
Skip hype words like *revolutionary*, *game-changing*, *best-in-class*, or *supercharge*.

## Visual assets

- **Chrome Monolith:** original liquid-chrome T-slash monogram on an obsidian slate plate
  (`design/icon/`), also redrawn as the in-app header BrandMark.
- **Chrome Monolith repo art:** `#05070B` obsidian ground, graphite panels, liquid-chrome plates,
  ice highlight `#8CC2FF`, `Archivo Black` + `Archivo` type, circular bezel dash frames
  (`design/brand/`).
- **Theme film pack:** 11 seamless `1052 × 600 @ 30 fps` HDR MP4 loops (`design/theme-videos/`),
  led by **Blue Hour · Optical Gyroid**, **Hornet Voltage**, **Acid Bloom**, and **Liquid Chrome**.
- **Architecture plate:** `assets/brand/how-it-works.png` showing Phone → Hidden Display →
  `789 × 450` crop → `526 × 300` H.264 → Round Glass.

The name **TailGunner** has not had formal trademark clearance and is unrelated to Tailgunner
Exhausts. See [`BRAND.md`](BRAND.md) and [`PLAY_STORE.md`](PLAY_STORE.md).
