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
- `studio-hero.png` — exact 1052x600 render of the studio (hero / wide fallback).
- `studio-dash.png` — exact 526x300 render streamed in Full mode when the live shader is off or
  unavailable.
- `studio-card.png` — exact 448x448 render, shifted up so the ring sits above the card copy.
- `device-hero.png` — on-device capture of the live hero from the final release build on the
  Nothing phone (animated AGSL studio, no bike).
- `device-live-preview.png` — on-device capture of the Ride tab's dash preview, where the live
  studio shader runs underneath the clock/status overlay.

The same three renders (plus a circular 192x192 crop used as the hero mark) are bundled in
`app/src/main/resources/com/tailgunner450/app/liquidchrome_*.png`. The app uses the live AGSL
shader in the hero and, optionally, straight on the dash's hardware encoder surface at 6 fps
(`Animated wallpaper on the dash`, default on); software canvases and the explicit opt-out path
use the baked PNGs above. These files are original procedural output covered by the repository's
MIT licence.
