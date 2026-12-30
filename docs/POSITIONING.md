# Positioning

This page keeps the product story consistent across the README, repository description, release notes
and posts. It follows April Dunford's positioning method and is meant to be reused, not rewritten for
every update.

## One-line pitch

Google Maps navigation with the phone screen off, album art on the dash and sixteen studio themes.
An unofficial, local-first Android companion for the round Tripper Dash.

## Positioning

- **Competitive alternatives:** the stock Royal Enfield app and Tripper Dash screens, other community
  Tripper companions (better-dash, TripperDashPlusPlus, dash-nav), a phone mount or generic Android
  Auto / CarPlay display, or simply not having maps on the dash.
- **Unique attributes:** TailGunner drives Google Maps itself on a hidden 2400 × 1140 virtual display
  and does not need the Royal Enfield app; **Ride Lock** switches the phone panel off while the stream
  keeps running; **album art on the dash** turns the home screen into a full-bleed record sleeve when
  music plays; a renderer built for a 526 × 300 stream seen through a 263 px circle; the original
  40-glyph **TailGunner Line** manoeuvre set; sixteen studio themes with live AGSL and raymarched art, including nine code-drawn
  colour-field studios, plus custom wallpapers for the home screen;
  media, cover art and calls on the glass; stick zoom, thermal ladder, a loopback simulator that needs
  no motorcycle; MIT source with no accounts or telemetry.
- **Value:** the rider gets Google Maps, now playing and calls in one place on the round glass,
  in a look they chose (a procedural studio or their own photo), without keeping the phone
  screen lit or the Royal Enfield app open.
- **Best-fit users:** owners of a 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash who use
  Android 14+, Shizuku, Google Maps and personal sideloading.
- **Market category:** unofficial Android companion for the Royal Enfield Tripper Dash.

### Points of parity, difference and proof

- **Points of parity:** shows navigation prompts and ETA, now-playing media and incoming calls on
  the dash, and responds to the bike's own stick buttons.
- **Points of difference:** no Royal Enfield app in the loop; screen-off streaming with Ride Lock;
  album art home mode; built for the round glass rather than cropped from a rectangle; a real
  procedural theme studio; local-first with one weather request; a loopback simulator; open source
  under MIT with documented firmware limits.
- **Reason to believe:** public source, 48 test suites / 338 tests, lint clean, GitHub Actions CI,
  Robolectric render sheets for every theme and state, a dated sourced comparison page, and a staged
  on-bike verification plan that names what is still unverified.

The project is at v1.1.0 and **this is just the start**: more features across navigation, media and
themes are coming. [`ROADMAP.md`](../ROADMAP.md) lists the direction without dates or promises.

## Stock app compared

The official Royal Enfield app still requires the RE app to project turn-by-turn or full-map
navigation (Royal Enfield's Tripper Dash FAQ), and owners spent years asking for the phone screen to
stay off. A March 2026 app update began adding locked-screen navigation on Android, with an uneven
rollout by model according to owners.

TailGunner does not use the Royal Enfield app at all, and Ride Lock lets the phone panel go dark
while navigation keeps streaming. Say "no Royal Enfield app needed" and "screen-off navigation" —
not "works with the phone switched off" (nothing does) and not "the official app can't" (it began
to in 2026). Full wording, table and sources: [`COMPARISON.md`](COMPARISON.md).

## Wedge and category entry points

Lead with one job:

> When I ride my Guerrilla 450, I want Google Maps, my music and calls on the round Tripper Dash —
> with the phone screen off, without the Royal Enfield app, and in a look I chose.

Phrases to answer directly in docs, issues and posts (use one per asset, not all at once):

- Google Maps on Tripper Dash with the screen off
- Tripper Dash without the Royal Enfield app
- album art on Tripper Dash
- Royal Enfield Guerrilla 450 navigation companion
- round dash themes

## Who it is for, and who it is not for

TailGunner is for:

- 2026 Royal Enfield Guerrilla 450 owners with the round Tripper Dash.
- Android 14+ phone owners comfortable with Shizuku and sideloading.
- Riders who want Google Maps two-wheeler navigation, not a rebuilt map engine.
- People who value local-only behaviour and readable source.

It is not for:

- Bikes without the round Tripper Dash, or other dash hardware.
- Anyone expecting a Play Store download; there are no prebuilt APKs in the repository yet.
- Offline routing without Google Maps offline maps.
- iOS, Android below 14, or a multi-phone / multi-dash setup.
- Anyone who needs an official Royal Enfield product.

## Voice

- Plain, precise and direct. Short sentences, active voice, second person in user docs.
- Say what was verified on a phone, what needs the bike and what is not included.
- Use real terms: Tripper Dash, 526 × 300, the round glass, TailGunner Line, Ride Lock, Blue Hour ·
  Twilight Wing, album art mode, simulator.
- Avoid seamless, revolutionary, unlock, supercharge, game-changing and best-in-class.
- Never use Royal Enfield campaign lines as our own, and never imply endorsement.
- The themes and all artwork are placeholder art; say so when presenting them.

## Distinctive brand assets

Keep these consistent across the README, social preview, press kit and posts:

- The original **Winged T Seal** app icon (oxblood roundel, gold bezel, ivory T, red feathers, `450`).
- The **Broadside** repository art: ink on bone paper, one signal red, Archivo Black and Archivo
  type, flat real dash frames with a hard red offset block.
- **Colour-field studios:** nine code-drawn light fields for the Guerrilla 450 colours beside the
  Twilight Wing and Liquid Chrome flagships; plus **custom wallpapers** so the rider can put their
  own photo behind the glass in Full mode.
- **Blue Hour · Twilight Wing** and **Liquid Chrome**, the two procedural studio flagships, and the
  full-bleed album art home mode.
- **The dash that has your back.** — the sweep rider who guards the back of the pack.
- The **How the signal travels** plate: phone → hidden display → 789 × 450 crop → GPU downscale →
  526 × 300 H.264 → round glass.

The name **TailGunner** has not had formal trademark clearance. Unrelated motorcycle products use
similar names (for example Tailgunner Exhausts); TailGunner is not connected to them. See
[BRAND.md](BRAND.md).
