#!/usr/bin/env python3
"""Build TailGunner launcher, splash, store and preview assets from the Chrome Monolith masters.

Run from anywhere:

    python design/icon/build_icons.py

Sources (design/icon/):
  tailgunner-icon-1024.png            1024x1024 opaque studio master (obsidian slate + chrome T-slash)
  tailgunner-icon-foreground-1024.png 1024x1024 transparent cut-out of the chrome T-slash + bloom
  tailgunner-icon-squircle-1024.png   squircle-masked studio preview exported from the same render

Outputs:
  design/icon/tailgunner-icon-512.png, preview-192.png, preview-96.png, preview-48.png
  design/icon/preview-adaptive.png    (circle-masked adaptive composite on the real background gradient)
  assets/brand/icon-192.png           (README / social-preview icon)
  app/src/main/res/drawable-nodpi/ic_launcher_foreground.png  (432x432 RGBA, 66dp-safe)
  app/src/main/res/drawable-nodpi/ic_splash_icon.png          (432x432 RGBA, Android 12+ splash)

The adaptive background lives in app/src/main/res/drawable/ic_launcher_background.xml; the themed
icon silhouette lives in app/src/main/res/drawable/ic_launcher_monochrome.xml. No third-party logos
or photographs are used.
"""
from __future__ import annotations

import math
from pathlib import Path

from PIL import Image, ImageChops, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
MASTER = HERE / "tailgunner-icon-1024.png"
FOREGROUND = HERE / "tailgunner-icon-foreground-1024.png"
RES_NODPI = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
BRAND_ICON = ROOT / "assets" / "brand" / "icon-192.png"

# Adaptive layers are 108dp (432px at xxxhdpi). The visible mask is ~72dp and the guaranteed safe
# zone 66dp; scaling the foreground master by 1.18 puts the T-slash about 233px wide inside 432px.
ADAPTIVE_CANVAS = 432
ADAPTIVE_SCALE = 1.18
SPLASH_CANVAS = 432
SPLASH_SCALE = 1.52

# Must match app/src/main/res/drawable/ic_launcher_background.xml (108dp viewport, radial).
BG_CENTER = (24.0 / 108.0, 18.0 / 108.0)
BG_RADIUS = 78.0 / 108.0
BG_STOPS = ((0.0, (28, 38, 54)), (0.55, (10, 15, 24)), (1.0, (3, 5, 8)))


def lerp(a: tuple[int, int, int], b: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return tuple(round(a[i] + (b[i] - a[i]) * t) for i in range(3))  # type: ignore[return-value]


def gradient_background(size: int) -> Image.Image:
    """Approximate the XML radial gradient for previews."""
    img = Image.new("RGB", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            dx = x / size - BG_CENTER[0]
            dy = y / size - BG_CENTER[1]
            t = min(1.0, math.hypot(dx, dy) / BG_RADIUS)
            if t <= BG_STOPS[1][0]:
                u = t / BG_STOPS[1][0]
                c = lerp(BG_STOPS[0][1], BG_STOPS[1][1], u)
            else:
                u = (t - BG_STOPS[1][0]) / (1.0 - BG_STOPS[1][0])
                c = lerp(BG_STOPS[1][1], BG_STOPS[2][1], u)
            px[x, y] = c
    return img


def scaled_layer(source: Image.Image, canvas: int, scale: float) -> Image.Image:
    size = round(canvas * scale)
    layer = source.resize((size, size), Image.Resampling.LANCZOS)
    out = Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    off = (canvas - size) // 2
    out.paste(layer, (off, off), layer)
    return out


def circular_mask(size: int) -> Image.Image:
    mask = Image.new("L", (size * 4, size * 4), 0)
    ImageDraw.Draw(mask).ellipse((0, 0, size * 4 - 1, size * 4 - 1), fill=255)
    return mask.resize((size, size), Image.Resampling.LANCZOS)


def main() -> None:
    if not MASTER.exists() or not FOREGROUND.exists():
        raise SystemExit("Missing Chrome Monolith master files in design/icon/.")

    master = Image.open(MASTER).convert("RGB")
    fg_master = Image.open(FOREGROUND).convert("RGBA")
    if master.size != (1024, 1024) or fg_master.size != (1024, 1024):
        raise SystemExit("Chrome Monolith masters must be 1024x1024.")

    # Preview + store PNGs from the full-bleed studio master.
    for name, size in [
        ("tailgunner-icon-512.png", 512),
        ("preview-192.png", 192),
        ("preview-96.png", 96),
        ("preview-48.png", 48),
    ]:
        out = HERE / name
        master.resize((size, size), Image.Resampling.LANCZOS).save(out, "PNG", optimize=True)
        print(f"wrote {out.relative_to(ROOT)}  {size}x{size}  {out.stat().st_size / 1024:.0f} KB")
    BRAND_ICON.parent.mkdir(parents=True, exist_ok=True)
    BRAND_ICON.write_bytes((HERE / "preview-192.png").read_bytes())
    print(f"wrote {BRAND_ICON.relative_to(ROOT)}  192x192")

    # Adaptive foreground (432x432 transparent, safe-zone scaled).
    RES_NODPI.mkdir(parents=True, exist_ok=True)
    fg = scaled_layer(fg_master, ADAPTIVE_CANVAS, ADAPTIVE_SCALE)
    fg_path = RES_NODPI / "ic_launcher_foreground.png"
    fg.save(fg_path, "PNG", optimize=True)
    bbox = fg.getbbox()
    print(f"wrote {fg_path.relative_to(ROOT)}  {fg.size[0]}x{fg.size[1]}  alpha bbox={bbox}  {fg_path.stat().st_size / 1024:.0f} KB")
    if bbox is None or bbox[0] < 8 or bbox[1] < 8 or bbox[2] > ADAPTIVE_CANVAS - 8 or bbox[3] > ADAPTIVE_CANVAS - 8:
        raise SystemExit("Adaptive foreground touches the 72dp mask edge; lower ADAPTIVE_SCALE.")

    # Splash icon (432x432 transparent, larger T-slash for the splash circle).
    splash = scaled_layer(fg_master, SPLASH_CANVAS, SPLASH_SCALE)
    sp_path = RES_NODPI / "ic_splash_icon.png"
    splash.save(sp_path, "PNG", optimize=True)
    sb = splash.getbbox()
    print(f"wrote {sp_path.relative_to(ROOT)}  {splash.size[0]}x{splash.size[1]}  alpha bbox={sb}  {sp_path.stat().st_size / 1024:.0f} KB")
    if sb is None or sb[0] < 0 or sb[1] < 0 or sb[2] > SPLASH_CANVAS or sb[3] > SPLASH_CANVAS:
        raise SystemExit("Splash foreground is clipped.")

    # Adaptive preview (real gradient + foreground + circular launcher mask).
    bg = gradient_background(ADAPTIVE_CANVAS).convert("RGBA")
    comp = Image.alpha_composite(bg, fg)
    comp = comp.resize((512, 512), Image.Resampling.LANCZOS)
    mask = circular_mask(512)
    # Soft studio drop shadow on a dark swatch page.
    page = Image.new("RGB", (640, 640), (7, 9, 14))
    shadow = Image.new("RGBA", (560, 560), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).ellipse((40, 54, 520, 534), fill=(0, 0, 0, 120))
    shadow = shadow.resize((640, 640), Image.Resampling.LANCZOS)
    page.paste(shadow, (0, 0), shadow)
    comp.putalpha(mask)
    page.paste(comp, (64, 58), comp)
    preview_path = HERE / "preview-adaptive.png"
    page.save(preview_path, "PNG", optimize=True)
    print(f"wrote {preview_path.relative_to(ROOT)}  640x640")


if __name__ == "__main__":
    main()
