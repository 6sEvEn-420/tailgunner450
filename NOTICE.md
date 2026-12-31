# Third-party notices and asset scope

TailGunner is an unofficial open-source project. It is not affiliated with, endorsed by, or
supported by Royal Enfield, Google, Nothing, Spotify, or Shizuku. The TailGunner name is also used by
unrelated motorcycle products (for example Tailgunner Exhausts); this project has no connection to
them.

**All themes and artwork in this repository are placeholder art and may be changed or replaced at
any time.**

## What the MIT licence covers

The [MIT licence](LICENSE) covers the original source code, documentation, and artwork authored for
TailGunner, including:

- the eleven bundled `1052×600` looping MP4 theme films under `app/src/main/res/raw/theme_*.mp4`
  and their matching lossless PNG posters/cards/marks under
  `app/src/main/resources/com/tailgunner450/app/`;
- the offline PC-HDR video pipeline under `design/theme-videos/` (`build_videos.py`,
  `render_videos.py`, generated WebGL2 pages, and pack manifest);
- the original **Chrome Monolith** icon artwork: studio masters `design/icon/tailgunner-icon-1024.png`,
  `tailgunner-icon-foreground-1024.png` and `tailgunner-icon-squircle-1024.png`, `design/icon/build_icons.py`,
  and the Android launcher/splash resources (`ic_launcher_foreground.png`, `ic_splash_icon.png`,
  `ic_launcher_background.xml`, `ic_launcher_monochrome.xml`);
- the repository brand plates and scripts under `design/brand/` and `assets/`.

It does **not** cover third-party names, trademarks, or logos (Royal Enfield, Guerrilla 450,
Tripper, Google Maps, Spotify, Android, Nothing, Shizuku), or third-party libraries and tools, which
remain under their own licences.

## Original theme media

All shipped theme videos and PNGs are original procedural renders produced offline:

- **Eleven Guerrilla 450 factory colour films** (`bluehour`, `cobaltcrest`, `waspseason`,
  `playanoir`, `gildedember`, `quicksilver`, `bronzepatina`, `ashfall`, `acidcanopy`, `scarletapex`,
  `apexnoir`): rendered from `design/theme-videos/build_videos.py` in linear HDR WebGL2
  (`RGBA16F`, 4× RGSS, bloom, AgX tone mapping) and encoded via `ffmpeg` (`libx264`) into exact
  16.0-second seamless MP4 loops plus lossless `1052×600` PNG posters, `448×448` card crops, and
  circular marks (`bluehour_mark.png`, `liquidchrome_mark.png`).
- **Heritage editions** (5 themes) and manoeuvre icons (**TailGunner Line**) are drawn directly in
  Kotlin/Canvas code.
- No official Royal Enfield photography, logos, or product imagery is included or redistributed.

## Community references (behavioural only)

Protocol behaviour and general architecture were informed by community documentation and open
projects credited in the app's About card:

- **better-dash** — Apache License 2.0
- **TripperDashPlusPlus** — PolyForm Noncommercial 1.0.0 (personal, noncommercial reference)
- **dash-nav** — behavioural reference only

No source files from those projects are copied or included in this repository.

## Libraries and tools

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
| Archivo and Archivo Black fonts (`design/brand/fonts/`, used only to render repo art) | SIL OFL 1.1 (`OFL-Archivo.txt`, `OFL-ArchivoBlack.txt`) |
| `imageio-ffmpeg` / `ffmpeg` (offline theme-video encoding only; not bundled in APK) | LGPL/GPL upstream build |

Full licence texts for dependencies are available from their respective upstream projects.
