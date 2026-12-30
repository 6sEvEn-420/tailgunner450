# Liquid Chrome (`quicksilver`) procedural studio

Liquid Chrome's Full-mode artwork is generated entirely in code. There is no photographic bike
sprite or other third-party imagery: `LiquidChromeArt.kt` ships one AGSL `RuntimeShader` that
raymarches a liquid-chrome ring and two droplets on a mirror-black steel floor in front of a
brushed graphite wall, a machined porthole and an overhead linear LED. The slow ripples, LED
shimmer and drifting dust motes animate in the app.

## Files

- `preview.html` — standalone WebGL view of the same GLSL source. It renders the static frame by
  default; add `?live=1` to animate. Query parameters `w`, `h`, `t` and `yshift` render alternate
  crops (the app's 448x448 card uses `w=448&h=448&yshift=-0.16`).
- The baked renders the app ships (`liquidchrome_hero.png`, `liquidchrome_dash.png`,
  `liquidchrome_card.png` and the circular `liquidchrome_mark.png`) live in
  `app/src/main/resources/com/tailgunner450/app/`. They are copied from this shader and used as
  software/preview fallbacks; they are not duplicated here.

The live AGSL `RuntimeShader` in `LiquidChromeArt.kt` paints the hero, the dash preview and, when
`Animated wallpaper on the dash` is on, the dash's hardware encoder surface at 6 fps. Software
canvases and the explicit opt-out path use the baked PNGs above. These files are original procedural
output covered by the repository's MIT licence.
