# TailGunner press and link kit

Everything needed to describe TailGunner accurately in a post, listing or community reply. Last
updated for **v1.1.0** (30 December 2026).

## Boilerplate

**Tagline:** The dash that has your back.

**One sentence:** TailGunner is an unofficial, open-source Android companion that puts Google Maps,
album art, media and calls on the round Tripper Dash of the 2026 Royal Enfield Guerrilla 450 — with
the phone screen off and without the Royal Enfield app.

**Short (about 40 words):**
TailGunner is an open-source Android companion for the 2026 Royal Enfield Guerrilla 450 and its round
Tripper Dash. It streams Google Maps with the phone screen off, turns the dash into album art when
music plays, and adds sixteen studio themes.

**Medium (about 90 words):**
TailGunner is a local-first Android app for the 2026 Royal Enfield Guerrilla 450 with the round
Tripper Dash. It runs Google Maps two-wheeler navigation on a hidden virtual display — no Royal
Enfield app needed — and can switch the phone panel off while the map keeps streaming (Ride Lock).
When music plays, the dash home can become full-bleed album art. Turn prompts use the original
40-glyph TailGunner Line set; media, cover art and calls share the same round layout. Sixteen procedural studio
themes — or a custom wallpaper — dress the home screen. Open source under MIT; the bike checks are still pending. More features
are coming.

## Quick facts

| | |
| --- | --- |
| Name | TailGunner (working name; no formal trademark clearance) |
| Category | Unofficial Android companion for the Royal Enfield Tripper Dash |
| Platform | Android 14 or newer (API 34+; built against API 36) |
| Motorcycle | 2026 Royal Enfield Guerrilla 450 with the round Tripper Dash |
| Version | v1.1.0 (versionCode 2), 30 December 2026 |
| Price and licence | Free, MIT licence; open source; themes and artwork are placeholders that may change |
| Themes and wallpaper | 16 studio themes (11 Guerrilla 450 colours + 5 Heritage); nine colour-field studios, Blue Hour · Twilight Wing, Liquid Chrome; custom wallpapers in Full mode; all artwork placeholder art |
| Source | <https://github.com/6sEvEn-420/tailgunner450> |
| Issues and test reports | <https://github.com/6sEvEn-420/tailgunner450/issues> |
| Builder | Independent personal project by [@6sEvEn-420](https://github.com/6sEvEn-420); contributors welcome |
| Governance | Open contributions; write access is owner-approved only — [GOVERNANCE.md](../GOVERNANCE.md) |
| Packaging | No prebuilt APKs are published yet. Build from source or use `scripts/install.ps1` / `install.sh`; the release APK is debug-signed for personal sideloading, not a Play Store build. |
| Helper | Shizuku is required for the hidden display, Google Maps hand-off and Ride Lock |

## What it does

- **Maps with the screen off.** Projects Google Maps two-wheeler navigation onto the round Tripper
  Dash from a hidden 2400 × 1140 virtual display at 210 dpi, using a 789 × 450 crop that follows the
  rider arrow and one GPU downscale to 526 × 300 H.264 over RTP. **Ride Lock** switches the phone
  panel off while streaming continues; the phone can also sleep normally. Google account data stays
  in Google Maps, and the **Royal Enfield app is not used**.
- **Album art on the dash.** When music or a podcast plays with no navigation, the dash home becomes
  a full-bleed sleeve: square cover art over a blurred cover wash, a frosted *Title · Artist*
  capsule, an accent progress line and a pause badge. Toggle it under **Media → On the dash** (on by
  default). Navigation, calls and toasts always take priority.
- Keeps Maps in its tilted heading-up view and switches on the Traffic and Raised buildings layers
  once per Maps process.
- Draws turn-by-turn prompts with **TailGunner Line**: 40 original glyphs for left-hand traffic,
  including roundabout exits 1–19, plus a top-centre turn pill and a bottom ETA chip shaped for the
  round visor.
- Shows now-playing title, album, artist and cover art from any MediaSession app, a selectable
  quick-launch app, and incoming-call alerts answered or ended from the bike's stick.
- Offers 16 studio themes — eleven from Guerrilla 450 colours and five Heritage editions. All eleven
  colour themes carry procedural art: nine code-drawn colour-field studios, Blue Hour · Twilight
  Wing with live AGSL FX and Liquid Chrome's live raymarched studio. Full, City and Minimal
  modes set how much art the glass carries.
- **Custom wallpapers.** Choose any photo under **Setup → Wallpaper**; it is downscaled to about
  1.5× dash size, kept in private app storage and cropped to the round glass. Horizontal focus,
  vertical focus and zoom (1.0–2.2×) sliders frame it. In Full mode it overrides the theme
  background under the same scrims; City and Minimal keep their drawn sky.
- Zooms the map with the stick through a real two-finger pinch on the hidden display; the thermal
  ladder steps frame rate and bitrate down as the battery warms; dash light/dark can follow the
  phone's night mode.
- Adds an outside temperature from Open-Meteo (rounded coordinates, refreshed every 15 minutes or
  25 km, cached, labelled 28 °C fallback offline).
- Includes a loopback **simulator** that exercises handshake, projection, RTP, stick codes, theme
  reports, calls and media with no motorcycle.

## Known limits (please keep these in reviews)

- **The bike checks are still pending.** TailGunner has been tested on one phone without the
  motorcycle (Nothing Phone A069P, Android 17 / Nothing OS, v1.0.0 build). The v1.1.0 build has not
  yet been installed on the phone. Dash handshake, real decode, stick codes, call keys, album art on
  the real round glass, daylight legibility and a full ride with Ride Lock need a real Guerrilla 450
  and Tripper Dash; see [VERIFICATION.md](VERIFICATION.md#still-needs-the-motorcycle).
- **It works with the screen off, not the phone off.** TailGunner must stay running as a foreground
  service with Shizuku's hidden display alive; the phone must be on and connected to the dash Wi-Fi.
  A force-stopped app or powered-off phone cannot stream.
- **Shizuku is required** for the hidden display, Google Maps hand-off and Ride Lock.
- **No built-in offline routing.** The offline story is Google Maps offline maps plus TailGunner's
  home screen, themes, album art, media and calls.
- **No prebuilt APK and no Play listing yet.** Source build only; the release APK is unminified and
  debug-signed for personal sideloading.
- **One external request:** the Open-Meteo temperature lookup. No accounts, analytics, telemetry, ads
  or cloud sync.
- **The stock app is changing.** Royal Enfield's app requires the RE app for navigation projection,
  and an update began rolling out locked-screen navigation on Android in March 2026. This is not a
  "stock can't" claim; the dated wording and sources are in [COMPARISON.md](COMPARISON.md).
- **Placeholder art.** The themes and all artwork in the repository are placeholders and may change
  at any time. TailGunner Line is an original 40-glyph icon set, not a copy of Google Maps artwork.
- **Unofficial.** Not affiliated with, endorsed by or supported by Royal Enfield, Google, Spotify,
  Nothing or Shizuku. Tailgunner Exhausts is an unrelated company.

## What's new in 1.1.0

- New **TailGunner** identity, with the original **Winged T Seal** icon.
- **Album art on the dash** (default on) and **Ride Lock** screen-off streaming, alongside Maps
  projection, TailGunner Line, media, calls and 16 studio themes.
- Nine procedural colour-field studios and a compact live AGSL pass replace the old 3D studio
  scenes; custom wallpapers are highlighted as a flagship feature.
- Expanded documentation, a dated [stock-app comparison](COMPARISON.md), a [roadmap](../ROADMAP.md),
  governance with owner-approved access, and install helpers in `scripts/`.

## Story angles

- **Maps without the Royal Enfield app.** TailGunner drives Google Maps itself on a hidden display;
  the RE app can stay closed. Royal Enfield's FAQ still says the RE app is required to project
  navigation.
- **The screen goes dark, the map keeps moving.** Ride Lock switches the phone panel off while the
  foreground service keeps streaming to the dash.
- **Album art on the round glass.** A 526 × 300 canvas seen through a 263 px circle is an unusual
  place for a record sleeve — cover art, cover wash, fitted caption, progress hairline and pause
  state all share it with navigation, calls and toasts.
- **Designing for a circle.** Turn pills, ETA chips, media and calls all have to stay inside the
  visor.
- **One crop, one GPU pass.** Google Maps is supersampled on a hidden 2400 × 1140 display, cropped
  around the rider arrow and downscaled once to 526 × 300 H.264.
- **A theme studio, not a colour toggle.** Sixteen palettes with their own motifs, horizons, rings
  and display faces — including nine code-drawn colour-field studios, a live AGSL Blue Hour and a
  raymarched Liquid Chrome theme. All artwork is placeholder art for now.
- **Your photo on the round glass.** Custom wallpapers replace the theme background in Full mode,
  framed live with focus and 1.0–2.2× zoom and stored only on the phone.
- **Local-first, honest limits.** No accounts or cloud; one Open-Meteo request; a staged on-bike
  verification plan that names what is not yet tested.
- **Open source, just the start.** MIT; contributions welcome; write access is owner-approved only.

## Assets

All images live in this repository. You may reuse them and the TailGunner name for coverage and
listings of TailGunner. Do not edit screenshots to imply features that are not there, and do not use
the name or icon to suggest endorsement. Theme and artwork files are placeholders and may change.

| Asset | Size | File | Notes |
| --- | --- | --- | --- |
| App icon (vector master) | 1024 × 1024 SVG | [../design/icon/tailgunner-icon.svg](../design/icon/tailgunner-icon.svg) | Original Winged T Seal |
| App icon | 1024 × 1024 PNG | [../design/icon/tailgunner-icon-1024.png](../design/icon/tailgunner-icon-1024.png) | Exported from the master |
| README icon | 192 × 192 PNG | [../assets/brand/icon-192.png](../assets/brand/icon-192.png) | Small centred README mark |
| Banner | 1280 × 420 PNG | [../assets/brand/banner.png](../assets/brand/banner.png) | Ink on bone paper, signal red, flat Blue Hour dash frame |
| Social card | 1280 × 640 PNG | [../assets/brand/social-preview.png](../assets/brand/social-preview.png) | GitHub social preview; ink band with repo URL |
| How it works | 1600 × 900 PNG | [../assets/brand/how-it-works.png](../assets/brand/how-it-works.png) | Flat signal-path plate: phone → hidden display → 526 × 300 → round glass |
| Dash render, Blue Hour | 526 × 300 PNG | [../assets/screenshots/dash-blue-hour.png](../assets/screenshots/dash-blue-hour.png) | Real Robolectric render |
| Dash render, Liquid Chrome | 526 × 300 PNG | [../assets/screenshots/dash-liquid-chrome.png](../assets/screenshots/dash-liquid-chrome.png) | Real Robolectric render |
| Dash render, album art mode | 526 × 300 PNG | [../assets/screenshots/dash-album-art.png](../assets/screenshots/dash-album-art.png) | Robolectric test render with sample media |
| Phone, Ride tab | 824 × 1688 PNG | [../assets/screenshots/phone-ride.png](../assets/screenshots/phone-ride.png) | Real Robolectric render |

Suggested captions:

- *"How TailGunner moves the picture: a phone feeds a hidden display, a 789 × 450 crop follows the
  rider arrow, and a 526 × 300 stream reaches the round Tripper Dash."*
- *"Blue Hour · Twilight Wing on the 526 × 300 dash frame."*
- *"Album art mode: the dash home becomes a full-bleed sleeve when music plays."*

## Brand notes

- **Palette (repository art):** bone paper `#F2EFE6`, ink `#111111`, signal red `#E1261C`. App
  themes and the Winged T Seal have their own palettes.
- **Repository type:** Archivo Black (wordmark, display numerals) and Archivo (text), both under the
  SIL Open Font License 1.1; files and licences live in `design/brand/fonts/`.
- **Icon:** the Winged T Seal — oxblood roundel, machined gold bezel, ivory slab T, three red feathers
  per side, twin gold pinstripes and a small `450`. Do not recolour or stretch it.
- **Voice:** calm, specific and honest. Say what is tested and what is not; avoid hype. Themes and
  all artwork are placeholder art and may change.
- Full notes: [BRAND.md](BRAND.md).

## How to link

- **Repository:** <https://github.com/6sEvEn-420/tailgunner450>
- **Setup:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/SETUP.md>
- **Architecture and safety:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/ARCHITECTURE.md>
- **Stock app comparison:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/COMPARISON.md>
- **Verification / bike checks:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/VERIFICATION.md>
- **Roadmap:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/ROADMAP.md>
- **Governance and access:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/GOVERNANCE.md>
- **Contributing:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/.github/CONTRIBUTING.md>
- **Brand:** <https://github.com/6sEvEn-420/tailgunner450/blob/main/docs/BRAND.md>
- **Issues:** <https://github.com/6sEvEn-420/tailgunner450/issues>

## Contact

- Questions, corrections and bug reports: open an issue at
  <https://github.com/6sEvEn-420/tailgunner450/issues>.
- Security reports: follow [SECURITY.md](../.github/SECURITY.md), not the public issue tracker.
- Collaborator access: open an **Access request** issue; the owner decides personally.
- There is no press email; GitHub issues are the quickest route.
