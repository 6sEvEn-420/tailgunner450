# Positioning

This page keeps the product story consistent across the README, repository description, release notes
and posts. It follows April Dunford's positioning method and is meant to be reused, not rewritten for
every update.

## One-line pitch

Google Maps navigation, media and calls on the round Tripper Dash, finished in sixteen original studio
themes. Unofficial, local-first and open source.

## Positioning

- **Competitive alternatives:** the stock Tripper Dash screens and Royal Enfield's Tripper app, other
  community Tripper companions (better-dash, TripperDashPlusPlus, dash-nav), a phone mount or generic
  Android Auto / CarPlay display, or simply not having maps on the dash at all.
- **Unique attributes:** a renderer built for a 526 × 300 stream seen through a 263 px circle; Google
  Maps projected from a hidden 2400 × 1140 virtual display with a 789 × 450 crop that follows the
  rider arrow; the original 40-glyph **TailGunner Line** manoeuvre set; sixteen bespoke studio themes
  including live AGSL / raymarched art; media, cover art and calls drawn on the glass; Ride Lock,
  thermal ladder and stick zoom; a simulator that runs with no motorcycle; MIT source with no accounts
  or telemetry.
- **Value:** the rider gets Google Maps, now playing and calls in one calm place on the round glass,
  in a look they chose, without a second screen or a cloud account.
- **Best-fit users:** owners of a 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash who
  already use Android 14+, Shizuku, Google Maps and a personal sideload setup.
- **Market category:** unofficial Android companion for the Royal Enfield Tripper Dash.

### Points of parity, difference and proof

- **Points of parity:** shows navigation prompts and ETA, now-playing media and incoming calls on the
  dash, and responds to the bike's own stick buttons.
- **Points of difference:** built for the round glass rather than cropped from a rectangle; a real
  procedural theme studio instead of a colour toggle; local-first with one weather request; a loopback
  simulator; open source under MIT; explicit firmware-safety limits.
- **Reason to believe:** public source, 48 test suites / 338 tests, lint clean, GitHub Actions CI,
  Robolectric render sheets for every theme and state, a documented architecture and a staged on-bike
  verification plan with the unverified parts named.

## Wedge and category entry points

Lead with one job:

> When I ride my Guerrilla 450, I want Google Maps, my music and calls on the round Tripper Dash —
> and I want the screen to look like something I chose.

Phrases to answer directly in docs, issues and posts (use one per asset, not all at once):

- Google Maps on Tripper Dash
- Royal Enfield Guerrilla 450 navigation companion
- Tripper Dash media and calls
- round dash themes
- unofficial Tripper Dash app

## Who it is for, and who it is not for

TailGunner is for:

- 2026 Royal Enfield Guerrilla 450 owners with the round Tripper Dash.
- Android 14+ phone owners comfortable with Shizuku and sideloading.
- Riders who want Google Maps two-wheeler navigation, not a rebuilt map engine.
- People who value local-only behaviour and readable source.

It is not for:

- Bikes without the round Tripper Dash, or other dash hardware.
- Anyone expecting a Play Store download; there are no prebuilt APKs in the repository.
- Offline routing without Google Maps offline maps.
- iOS, Android below 14, or a multi-phone / multi-dash setup.
- Anyone who needs an official Royal Enfield product.

## Voice

- Plain, precise and quietly confident. Short sentences, active voice, second person in user docs.
- Say what was verified on a phone, what needs the bike and what is not included.
- Use real terms: Tripper Dash, 526 × 300, the round glass, TailGunner Line, Blue Hour · Twilight Wing,
  Ride Lock, simulator.
- Avoid seamless, revolutionary, unlock, supercharge, game-changing and best-in-class.
- Never use Royal Enfield campaign lines as our own, and never imply endorsement.

## Distinctive brand assets

Keep these consistent across the README, social preview, press kit and posts:

- The original **Winged T Seal** app icon (oxblood roundel, gold bezel, ivory T, red feathers, `450`).
- **Oxblood and ivory** fields with champagne gold and signal red accents; the app's own themes are
  separate and live in `Themes.kt` / [THEMES.md](THEMES.md).
- **Barlow Condensed** italic for the wordmark and headings, **Barlow** for text.
- **Twin round gauges** cut from real dash renders inside machined gold bezels — the round glass is the
  hero object.
- **The dash that has your back.** — the sweep rider who guards the back of the pack.
- The **How the signal travels** plate: phone → hidden display → 789 × 450 crop → GPU downscale →
  526 × 300 H.264 → round glass.
- Quiet, honest status copy such as `Ready when you are`, `Not connected` and `Standing by`.

The name **TailGunner** has not had formal trademark clearance. Unrelated motorcycle products use
similar names (for example Tailgunner Exhausts); TailGunner is not connected to them. See
[BRAND.md](BRAND.md).
