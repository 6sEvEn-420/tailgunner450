# TailGunner press and link kit

Everything needed to describe TailGunner accurately in a post, listing or community reply. Last
updated for **v1.1.0** (30 December 2026).

## Boilerplate

**Tagline:** The dash that has your back.

**One sentence:** TailGunner is an unofficial Android companion that puts Google Maps, media and calls
on the round Tripper Dash of the 2026 Royal Enfield Guerrilla 450.

**Short (about 40 words):**
TailGunner is an open-source Android companion for the 2026 Royal Enfield Guerrilla 450 and its round
Tripper Dash. It projects Google Maps navigation onto the glass and adds now playing, call alerts and
sixteen original studio themes.

**Medium (about 90 words):**
TailGunner is a local-first Android app for the 2026 Royal Enfield Guerrilla 450 with the round
Tripper Dash. It runs Google Maps two-wheeler navigation on a hidden virtual display, crops it around
the rider arrow and sends a 526 × 300 stream to the glass over the bike's Wi-Fi. Turn-by-turn prompts
use the original 40-glyph TailGunner Line set; media, cover art and calls share the same round layout.
Sixteen studio themes — including Blue Hour · Twilight Wing and the live Liquid Chrome — dress the
home screen. Open source under MIT. The motorcycle checks are still pending.

## Quick facts

| | |
| --- | --- |
| Name | TailGunner (working name; no formal trademark clearance) |
| Category | Unofficial Android companion for the Royal Enfield Tripper Dash |
| Platform | Android 14 or newer (API 34+; built against API 36) |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash |
| Version | v1.1.0 (versionCode 2), 30 December 2026 |
| Price and licence | Free, MIT licence; open source; themes and artwork are placeholders that may change |
| Source | <https://github.com/6sEvEn-420/tailgunner450> |
| Issues and test reports | <https://github.com/6sEvEn-420/tailgunner450/issues> |
| Builder | Independent personal project by [@6sEvEn-420](https://github.com/6sEvEn-420) |
| Packaging | No prebuilt APKs are distributed. Build from source; the release APK is debug-signed for personal sideloading, not a Play Store build. |
| Helper | Shizuku is required for the hidden display, Google Maps hand-off and Ride Lock |

## What it does

- Projects Google Maps two-wheeler navigation onto the round Tripper Dash from a hidden 2400 × 1140
  virtual display at 210 dpi, using a 789 × 450 crop that follows the rider arrow and one GPU downscale
  to 526 × 300 H.264 over RTP. Google account data stays in Google Maps.
- Keeps Maps in its tilted heading-up view and switches on the Traffic and Raised buildings layers
  once per Maps process.
- Draws turn-by-turn prompts with **TailGunner Line**: 40 original glyphs for left-hand traffic,
  including roundabout exits 1–19, plus a top-centre turn pill and a bottom ETA chip shaped for the
  round visor.
- Shows now-playing title, album, artist and cover art from any MediaSession app, a selectable
  quick-launch app, and incoming-call alerts answered or ended from the bike's stick.
- Offers 16 studio themes — eleven from Guerrilla 450 colours and five Heritage editions — with
  bespoke procedural art in ten, including live AGSL FX in Blue Hour · Twilight Wing and a live
  raymarched Liquid Chrome. Full, City and Minimal modes set how much art the glass carries.
- Zooms the map with the stick through a real two-finger pinch on the hidden display, keeps streaming
  with the phone panel off (**Ride Lock**), steps frame rate and bitrate down as the battery warms,
  and can follow the phone's night mode for dash light/dark.
- Adds an outside temperature from Open-Meteo (rounded coordinates, refreshed every 15 minutes or
  25 km, cached, labelled 28 °C fallback offline).
- Includes a loopback **simulator** that exercises handshake, projection, RTP, stick codes, theme
  reports, calls and media with no motorcycle.

## Known limits (please keep these in reviews)

- **The bike checks are still pending.** TailGunner has been tested on one phone without the
  motorcycle (Nothing Phone A069P, Android 17 / Nothing OS, v1.0.0 build). The v1.1.0 build has not
  yet been installed on the phone. Dash handshake, real decode, stick codes, call keys, daylight
  legibility and ride thermals need a real Guerrilla 450 and Tripper Dash; see
  [VERIFICATION.md](VERIFICATION.md#still-needs-the-motorcycle).
- **Shizuku is required** for the hidden display, Google Maps hand-off and Ride Lock.
- **No built-in offline routing.** The offline story is Google Maps offline maps plus TailGunner's
  home screen, themes, media and calls.
- **No prebuilt APK and no Play listing.** Source build only; the release APK is unminified and
  debug-signed for personal sideloading.
- **One external request:** the Open-Meteo temperature lookup. No accounts, analytics, telemetry, ads
  or cloud sync.
- **Placeholder art.** The themes and all artwork in the repository are placeholders and may change.
- **TailGunner Line** is an original icon set with 40 glyphs; it is not a copy of Google Maps artwork.
- **Unofficial.** Not affiliated with, endorsed by or supported by Royal Enfield, Google, Spotify,
  Nothing or Shizuku. Tailgunner Exhausts is an unrelated company.

## Story angles

- **Designing for a circle.** A 526 × 300 frame seen through a 263 px circle is an unusual canvas;
  turn pills, ETA chips, media and calls all have to stay inside the visor.
- **One crop, one GPU pass.** Google Maps is supersampled on a hidden 2400 × 1140 display, cropped
  around the rider arrow and downscaled once to 526 × 300 for the dash's H.264 stream.
- **A theme studio, not a colour toggle.** Sixteen palettes with their own motifs, horizons, rings and
  display faces — including a live AGSL Blue Hour scene and a raymarched Liquid Chrome theme.
- **A simulator for the bench.** A fake dash on loopback lets the whole link be exercised without the
  motorcycle.
- **Quiet firmware safety.** Only standard K1G control and video packets, bounded pacing (≤ 6 fps,
  spaced datagrams) and a privileged helper with no arbitrary shell method.
- **Local-first by default.** No accounts or cloud; a single Open-Meteo request for the outside
  temperature.

## Assets

All images live in this repository. You may reuse them and the TailGunner name for coverage and
listings of TailGunner. Do not edit screenshots to imply features that are not there, and do not use
the name or icon to suggest endorsement. Theme and artwork files are placeholders and may change.

| Asset | Size | File | Notes |
| --- | --- | --- | --- |
| App icon (vector master) | 1024 × 1024 SVG | [../design/icon/tailgunner-icon.svg](../design/icon/tailgunner-icon.svg) | Original Winged T Seal |
| App icon | 1024 × 1024 PNG | [../design/icon/tailgunner-icon-1024.png](../design/icon/tailgunner-icon-1024.png) | Exported from the master |
| App icon | 512 × 512 PNG | [../design/icon/tailgunner-icon-512.png](../design/icon/tailgunner-icon-512.png) | Exported from the master |
| README icon | 192 × 192 PNG | [../assets/brand/icon-192.png](../assets/brand/icon-192.png) | Small centred README mark |
| Banner | 1280 × 420 PNG | [../assets/brand/banner.png](../assets/brand/banner.png) | Oxblood and ivory fields, twin round gauges |
| Social card | 1280 × 640 PNG | [../assets/brand/social-preview.png](../assets/brand/social-preview.png) | GitHub social preview |
| How it works | 1600 × 900 PNG | [../assets/brand/how-it-works.png](../assets/brand/how-it-works.png) | Signal-path plate: phone → hidden display → 526 × 300 → round glass |
| Dash render, Blue Hour | 526 × 300 PNG | [../assets/screenshots/dash-blue-hour.png](../assets/screenshots/dash-blue-hour.png) | Real Robolectric render |
| Dash render, Liquid Chrome | 526 × 300 PNG | [../assets/screenshots/dash-liquid-chrome.png](../assets/screenshots/dash-liquid-chrome.png) | Real Robolectric render |
| Phone, Ride tab | 824 × 1688 PNG | [../assets/screenshots/phone-ride.png](../assets/screenshots/phone-ride.png) | Real Robolectric render |

Suggested captions:

- *"TailGunner's how-it-works plate: phone audio… no — phone video: a hidden display is cropped around
  the rider arrow and sent to the round Tripper Dash as a 526 × 300 stream."*
- *"Blue Hour · Twilight Wing on the 526 × 300 dash frame."*
- *"The Ride tab on a phone: round-glass preview, dash readiness, Start ride and Simulator mode."*

## Brand notes

- **Palette:** oxblood `#6C1513` and ivory `#F3E8D2` fields, champagne gold `#D7AE66` / `#F1D59C`,
  signal red `#C8271E`, ink `#23140F`. App themes have their own palettes.
- **Repository type:** Barlow Condensed italic (wordmark, headings) and Barlow (text), both under the
  SIL Open Font License 1.1; files live in `design/brand/fonts/`.
- **Icon:** the Winged T Seal — oxblood roundel, machined gold bezel, ivory slab T, three red feathers
  per side, twin gold pinstripes and a small `450`. Do not recolour or stretch it.
- **Voice:** calm, specific and honest. Say what is tested and what is not; avoid hype.
- Full notes: [BRAND.md](BRAND.md).

## How to link

- **Repository:** <https://github.com/6sEvEn-420/tailgunner450>
- **Setup:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/SETUP.md>
- **Architecture and safety:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/ARCHITECTURE.md>
- **Verification / bike checks:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/VERIFICATION.md>
- **Brand:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/BRAND.md>
- **Issues:** <https://github.com/6sEvEn-420/tailgunner450/issues>

## Contact

- Questions, corrections and bug reports: open an issue at
  <https://github.com/6sEvEn-420/tailgunner450/issues>.
- Security reports: follow [SECURITY.md](../SECURITY.md), not the public issue tracker.
- There is no press email; GitHub issues are the quickest route.
