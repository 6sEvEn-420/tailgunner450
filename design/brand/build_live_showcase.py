#!/usr/bin/env python3
"""Build the four animated README showcase loops and their 526x300 poster stills.

The overlays come from `LiveRenderSheetTest` (the real DashRenderer clock, date, media card and
status row, drawn on a transparent canvas):

    ./gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.LiveRenderSheetTest"

This script then decodes the real 16 s theme films from `design/theme-videos/pack/`, applies the
same top/bottom legibility scrims the dash stream draws, composites the live overlay, and writes:

    assets/screenshots/dash-blue-hour-live.webp       (Blue Hour / Twilight Blue)
    assets/screenshots/dash-moss-ash-live.webp        (Moss & Ash / Shadow Ash Green)
    assets/screenshots/dash-molten-gilt-live.webp     (Molten Gilt / Gold Dip)
    assets/screenshots/dash-liquid-chrome-live.webp   (Liquid Chrome / Smoke Silver)

plus matching `dash-*.png` poster frames. Animated WebP keeps the dash gradients clean and renders
as an autoplaying loop in GitHub Markdown. Requires Pillow with WebP support and an ffmpeg binary
(uses `imageio_ffmpeg.get_ffmpeg_exe()` when installed, otherwise ffmpeg on PATH).
"""
from __future__ import annotations

import shutil
import subprocess
import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PACK = ROOT / "design" / "theme-videos" / "pack"
OVERLAYS = ROOT / "app" / "build" / "theme-sheet"
OUT = ROOT / "assets" / "screenshots"

W, H = 526, 300
# Native dash resolution and source frame rate: crisp 30 fps live loops, not downscaled previews.
LOOP_W, LOOP_H = 526, 300
FPS = 30
WEBP_METHOD = 4

# (theme id, output slug, scrim RGB from Themes.kt, WebP quality) in README order:
# 1 Blue Hour, 2 Moss & Ash, 3 Molten Gilt, 4 Liquid Chrome.
# Keep minimize_size=False: Pillow/libwebp's animated size minimiser visibly blocks smooth skies
# and chrome at README sizes. Quality is tuned per theme instead so gradients stay clean while the
# 30 fps native 526x300 loops stay as compact as possible.
SHOWCASE = [
    ("bluehour", "dash-blue-hour", (3, 10, 28), 84),
    ("ashfall", "dash-moss-ash", (5, 8, 7), 88),
    ("gildedember", "dash-molten-gilt", (11, 6, 3), 82),
    ("quicksilver", "dash-liquid-chrome", (7, 9, 12), 82),
]


def ffmpeg_exe() -> str:
    try:
        import imageio_ffmpeg  # type: ignore

        return imageio_ffmpeg.get_ffmpeg_exe()
    except Exception:
        exe = shutil.which("ffmpeg")
        if exe:
            return exe
        raise SystemExit("ffmpeg is required (pip install imageio-ffmpeg or install ffmpeg).")


def scrim_layer(rgb: tuple[int, int, int]) -> Image.Image:
    """Match DashRenderer.paintThemeVideo: top 50% fade from 0x8C, bottom 60%-100% to 0x7A."""
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    r, g, b = rgb
    half = int(H * 0.50)
    for y in range(half):
        alpha = round(0x8C * (1.0 - y / half))
        if alpha > 0:
            draw.line([(0, y), (W - 1, y)], fill=(r, g, b, alpha))
    start = int(H * 0.60)
    span = H - start
    for y in range(start, H):
        alpha = round(0x7A * ((y - start) / span))
        if alpha > 0:
            draw.line([(0, y), (W - 1, y)], fill=(r, g, b, alpha))
    return layer


def foreground(scrim: Image.Image, overlay: Image.Image, size: tuple[int, int]) -> Image.Image:
    base = Image.alpha_composite(scrim, overlay.convert("RGBA"))
    return base if base.size == size else base.resize(size, Image.Resampling.LANCZOS)


def compose_frame(frame: Image.Image, fg: Image.Image) -> Image.Image:
    return Image.alpha_composite(frame.convert("RGBA"), fg).convert("RGB")


def build_static(theme_id: str, slug: str, scrim: Image.Image, overlay: Image.Image) -> None:
    poster = Image.open(PACK / f"{theme_id}.png").convert("RGB").resize((W, H), Image.Resampling.LANCZOS)
    img = compose_frame(poster, foreground(scrim, overlay, (W, H)))
    out = OUT / f"{slug}.png"
    img.save(out, "PNG", optimize=True)
    print(f"wrote {out.relative_to(ROOT)}  {out.stat().st_size / 1024:.0f} KB")


def decode_frames(ff: str, theme_id: str) -> list[bytes]:
    mp4 = PACK / f"{theme_id}.mp4"
    cmd = [
        ff, "-v", "error", "-i", str(mp4),
        "-vf", f"fps={FPS},scale={LOOP_W}:{LOOP_H}:flags=lanczos",
        "-f", "rawvideo", "-pix_fmt", "rgb24", "-",
    ]
    raw = subprocess.run(cmd, capture_output=True, check=True).stdout
    stride = LOOP_W * LOOP_H * 3
    frames = [raw[i * stride:(i + 1) * stride] for i in range(len(raw) // stride)]
    if len(frames) < 2:
        raise SystemExit(f"{theme_id}: expected video frames, got {len(frames)}")
    return frames


def build_loop(
    ff: str, theme_id: str, slug: str, scrim: Image.Image, overlay: Image.Image, quality: int
) -> None:
    fg = foreground(scrim, overlay, (LOOP_W, LOOP_H))
    frames: list[Image.Image] = []
    for raw in decode_frames(ff, theme_id):
        frame = Image.frombytes("RGB", (LOOP_W, LOOP_H), raw)
        frames.append(compose_frame(frame, fg))
    out = OUT / f"{slug}-live.webp"
    frames[0].save(
        out,
        "WEBP",
        save_all=True,
        append_images=frames[1:],
        duration=round(1000 / FPS),
        loop=0,
        quality=quality,
        method=WEBP_METHOD,
    )
    print(
        f"wrote {out.relative_to(ROOT)}  {len(frames)} frames @ {FPS} fps, q{quality}  "
        f"{out.stat().st_size / 1024:.0f} KB"
    )


def main() -> int:
    ff = ffmpeg_exe()
    OUT.mkdir(parents=True, exist_ok=True)
    for theme_id, slug, rgb, quality in SHOWCASE:
        overlay_path = OVERLAYS / f"live-overlay-{theme_id}.png"
        if not overlay_path.exists():
            raise SystemExit(
                f"missing {overlay_path}; run LiveRenderSheetTest first:\n"
                '  ./gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.LiveRenderSheetTest"'
            )
        if not (PACK / f"{theme_id}.mp4").exists():
            raise SystemExit(f"missing theme film {theme_id}.mp4")
        overlay = Image.open(overlay_path).convert("RGBA")
        if overlay.size != (W, H):
            raise SystemExit(f"{overlay_path} is {overlay.size}, expected {(W, H)}")
        scrim = scrim_layer(rgb)
        build_static(theme_id, slug, scrim, overlay)
        build_loop(ff, theme_id, slug, scrim, overlay, quality)
    return 0


if __name__ == "__main__":
    sys.exit(main())
