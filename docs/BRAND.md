# Brand

Short brand reference for TailGunner. It is a personal, open-source, unofficial project, not a
commercial brand guideline. **The themes and all artwork in this repository are placeholders and may
be changed or replaced at any time.**

## Name and meaning

**TailGunner** takes its name from the tail gunner — the **sweep rider** who rides last, guards the
back of the pack and helps a rider who breaks down. For a dash companion that is the job: navigation,
now playing, call alerts and link status in one calm place, with the awkward checks handled quietly so
the rider can stay on the road.

- **Display name:** `TailGunner` (one word, capital T and G; never `Tail Gunner` in product UI, never
  `Tailgunner` in the wordmark).
- **Tagline:** *The dash that has your back.*
- **Rider line:** *Your sweep rider on the Tripper Dash.*
- **Repository / package:** `com.tailgunner450.app`; GitHub repo
  [`6sEvEn-420/tailgunner450`](https://github.com/6sEvEn-420/tailgunner450).
- **Relationship to the bike:** a personal companion for the 2026 Royal Enfield Guerrilla 450 with the
  round Tripper Dash. Not affiliated with, endorsed by or supported by Royal Enfield.

The name was chosen for the rider-culture meaning and how it sounds, not to claim official status.
There are unrelated products in the motorcycle world with similar names (for example Tailgunner
Exhausts); TailGunner is not connected to them and should never be styled or described to suggest a
partnership.

## Voice

Plain, precise and quietly confident. Prefer short sentences, real units and exact behaviour over
hype. Say what is verified on a phone, what needs the bike and what is not included. Never invent
counts, ratings, benchmarks or testimonials. Avoid exclamation marks in UI copy and do not use official
Royal Enfield campaign lines as our own.

## Winged T Seal

The app icon is an original mark drawn for this project. It was chosen after the earlier wing-crop
icon (now removed) felt too tied to one theme and a roadster illustration felt off-key.

- **Form:** a machined champagne-gold circular bezel around an oxblood-to-black roundel. In the centre
  sits an ivory slab-serif **T** flanked by three swept red feathers on each side, outlined in gold.
  Two hand-drawn gold pinstripes sit beneath it with a small ivory `450`.
- **Why it fits:** the winged badge and twin hand-painted tank pinstripes echo Royal Enfield's visual
  heritage without reproducing any official logo, wordmark, roundel or typeface. It is a badge for a
  roadster, not a copy of one.
- **Sources:** `design/icon/tailgunner-icon.svg` is the vector master. `design/icon/build_icons.py`
  renders it through headless Chrome and Pillow into the launcher foreground, splash icon, previews and
  exports. Do not hand-edit generated PNGs.
- **Exports:** `tailgunner-icon-1024.png`, `tailgunner-icon-512.png`, `preview-192.png`,
  `preview-96.png`, `preview-48.png`.
- **App resources:** `app/src/main/res/drawable-nodpi/ic_launcher_foreground.png` (432×432, safe-zone
  badge), `ic_splash_icon.png` (432×432), `drawable/ic_launcher_background.xml` (radial charcoal),
  `drawable/ic_launcher_monochrome.xml` (single-colour seal for Android 13+ themed icons).

Use the mark intact, with clear space around the bezel. Do not recolour it into official Royal Enfield
colours, overlay an RE wordmark, stretch it, or use it as a pattern.

## Palette

Core tokens sampled from the icon master; theme palettes are separate and live in `Themes.kt` and
[`THEMES.md`](THEMES.md).

| Token | Hex | Use |
|---|---|---|
| Midnight | `#0D0D10` | Backgrounds, banners, body fields |
| Charcoal | `#242428` | Elevated surfaces, top of the background radial |
| Oxblood | `#7C1414` | Roundel depth, warm accent shadows |
| Signal Red | `#C22A21` | Feathers and hot accents |
| Champagne Gold | `#E2BC72` | Bezel, pinstripes, primary accent |
| Deep Gold | `#A87732` | Bezel shadow and metallic contrast |
| Ivory | `#F0E3CA` | The `T`, the `450`, primary text on dark fields |
| Ivory paper | `#F3E8D2` | Repository art: page fields, text on oxblood |

Use gold and ivory as accents rather than filling large areas. Text on Midnight should meet WCAG AA;
muted text on dark uses at least 4.5:1. The app's own themes have their own contrast tests and must not
be changed just to match this sheet.

## Repository visuals

Repository art follows one direction, **Roadside Seal**, taken from the product's own world: oxblood
enamel and ivory paper split by hand-painted pinstripes, Barlow Condensed italic type, and the round
glass shown as twin gauges cut from the real dash renders.

- **Composition:** two fields like a tank — oxblood on one side, ivory paper on the other, joined by a
  pair of thin gold pinstripes. The Blue Hour and Liquid Chrome dash frames are cropped into circles
  inside machined champagne bezels with a soft glass reflection. The pixels inside the gauges are the
  Robolectric 526 × 300 renders, not mockups.
- **Type:** Barlow Condensed ExtraBold Italic for the wordmark and tagline; Barlow for body text and
  captions. Files are self-hosted in `design/brand/fonts/` under SIL OFL 1.1 (`OFL.txt`) and loaded by
  `design/brand/brand.css`. No mono capitals, numbered specimen plates, gradient text or dark-card
  template.
- **Art colours:** oxblood `#6C1513` → `#4A0D0C`, ivory `#F3E8D2` → paper `#F0E2C7`, champagne
  `#D7AE66` / `#F1D59C`, signal red `#C8271E`, ink `#23140F`. Keep these in the art layer; do not
  pull them into the app's own themes.
- **Sources and outputs:** `design/brand/banner.html` → `assets/brand/banner.png` (1280×420);
  `social-preview.html` → `assets/brand/social-preview.png` (1280×640, GitHub social preview);
  `how-it-works.html` → `assets/brand/how-it-works.png` (1600×900). Render all three with
  `python design/brand/render_assets.py`; do not hand-edit the PNGs. `assets/brand/icon-192.png` is a
  copy of `design/icon/preview-192.png`.
- **How it works plate:** four stages — Phone, Hidden display, Encode, Round glass — on a paper field
  with an oxblood footer band and three verified notes (read-only K1G control, bench simulator,
  local-first). Use it in the README Overview.
- **README:** centred icon, wordmark, tagline and a short specification line; a six-badge row
  in GitHub's flat badge style — live Android CI status, version `1.1.0`, platform `Android 14+`,
  framework `Kotlin + Compose`, license `MIT` and `Royal Enfield: unofficial`; then real dash
  renders at 49 % width side by side and the phone render; tables for features, requirements,
  what has been tested on this repository, and the documented limits. Badges describe real
  project facts only (no invented numbers or fake counters). Keep it a front door; details live
  in `docs/`.
- **Social preview:** GitHub has no API for this image. Upload `assets/brand/social-preview.png`
  manually under repository Settings → General → Social preview.

## Naming and assets in public

- Use "unofficial" in the repository description and About card; include the disclaimer in README,
  NOTICE and PRIVACY.
- Put the bike and platform words (Royal Enfield, Guerrilla 450, Tripper Dash, Google Maps, Shizuku,
  Android) in repository topics/descriptions for discoverability, not in place of the TailGunner name.
- Never ship official product photography, logos or campaign art. `NOTICE.md` lists what the MIT
  licence covers and what it does not.
- Do not publish to an app store under this name without a fresh trademark and store-listing review;
  the current release is debug-signed for personal sideloading only.
