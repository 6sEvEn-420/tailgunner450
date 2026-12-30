# Third-party notices and asset scope

TailGunner is an unofficial personal project. It is not affiliated with, endorsed by, or
supported by Royal Enfield, Google, Nothing, Spotify, or Shizuku. The TailGunner name is also used by
unrelated motorcycle products (for example Tailgunner Exhausts); this project has no connection to
them.

**The themes and all artwork in this repository are placeholder art and may be changed or replaced at
any time.**

## What the MIT licence covers

The [MIT licence](LICENSE) covers the original source code, original documentation and original
artwork authored for TailGunner, including:

- all theme stage/card/mark WebP and PNG files under
  `app/src/main/resources/com/tailgunner450/app/` (the nine bespoke studio themes, Blue Hour's
  original Twilight Wing, and Liquid Chrome's baked renders);
- the original **Winged T Seal** launcher and splash icons (`ic_launcher_foreground.png`,
  `ic_splash_icon.png`, `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`), the master vector
  `design/icon/tailgunner-icon.svg`, `design/icon/build_icons.py` and its PNG exports under
  `design/icon/` — all original artwork drawn for TailGunner and not derived from a Royal Enfield
  logo or photograph;
- the procedural scene sources, shader previews, renders and design captures under `design/` and
  `docs/`;
- the live AGSL animation shaders (`StudioFx.kt`, `StudioFxDrafts.kt`, `LiquidChromeArt.kt`).

It does **not** cover third-party names, trademarks or logos (including Royal Enfield, Guerrilla
450, Tripper, Google Maps, Spotify, Android, Nothing, and Shizuku), or third-party libraries and
tools, which remain under their own licences.

## Original procedural theme artwork

All shipped theme artwork is original procedural work:

- **Nine bespoke studio themes** (`cobaltcrest`, `waspseason`, `playanoir`, `gildedember`,
  `bronzepatina`, `ashfall`, `acidcanopy`, `scarletapex`, `apexnoir`): WebGL fragment shaders in
  `design/theme-studios/<id>.html`, rendered offline and baked by `bake_assets.py` into
  `<id>_stage.webp` and `<id>_card.webp` (18 files).
- **Blue Hour** (`bluehour`): the former photographic pair (`bluehour_studio.webp`,
  `bluehour_atelier_backdrop.webp`) was removed. The shipped `bluehour_stage.webp`,
  `bluehour_card.webp` and `bluehour_mark.webp` are baked by `build_bluehour_stage.py` from the
  original `design/theme-studios/bluehour.html` Twilight Wing SDF-raymarched studio scene. No
  photographic Royal Enfield product imagery is included or redistributed.
- **Liquid Chrome** (`quicksilver`): the former `quicksilver_*.webp` assets were removed. Its
  `liquidchrome_*.png` renders come from the original AGSL raymarched studio in
  `LiquidChromeArt.kt` / `design/liquid-chrome/`.
- **Heritage editions** and the remaining UI/motif artwork are original drawn/vector works.

The earlier Royal Enfield product-photo-derived studio set is retained only in a private archive
outside this repository and is not distributed here.

## Community projects (behavioural reference only)

Protocol behaviour and general architecture were informed by these community projects, credited
in the app's About card:

- **better-dash** — Apache License 2.0
- **TripperDashPlusPlus** — PolyForm Noncommercial 1.0.0 (used for personal, noncommercial
  reference with attribution)
- **dash-nav** — behavioural reference only

No source files from those projects are included in this repository, and no code from them is
copied or adapted here. All application source code is original.

## Libraries and tools

Used under their respective licences; none of their code is relicensed by this project:

| Component | Licence |
| --- | --- |
| Kotlin, Kotlin Compose compiler plugin | Apache-2.0 |
| AndroidX Core KTX, Activity Compose, Lifecycle | Apache-2.0 |
| Jetpack Compose (UI, Foundation, Material 3, Material Icons) | Apache-2.0 |
| Shizuku API and provider 13.1.5 (`dev.rikka.shizuku`) | Apache-2.0 |
| Gradle wrapper | Apache-2.0 |
| JUnit 4.13.2 (test only) | Eclipse Public License 1.0 |
| Robolectric 4.18.1 (test only) | MIT |
| AndroidX Test Core / Ext JUnit, Compose UI Test (test only) | Apache-2.0 |
| Barlow and Barlow Condensed fonts (`design/brand/fonts/`, used only to render repository art) | SIL Open Font License 1.1 — see `design/brand/fonts/OFL.txt` |

Full licence texts for dependencies are available from their respective upstream projects.
