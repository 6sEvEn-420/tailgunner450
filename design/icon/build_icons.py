#!/usr/bin/env python3
"""Build TailGunner launcher and splash icon assets from the master Winged T SVG.

Requires Google Chrome/Chromium + Pillow. Run from anywhere:

    python design/icon/build_icons.py

The master vector is design/icon/tailgunner-icon.svg. Chrome renders it at exact
pixel sizes; Pillow verifies dimensions and trims the outputs. No third-party
brand logos or photographs are used.
"""
from __future__ import annotations

import os
import re
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
MASTER = HERE / "tailgunner-icon.svg"
RES_NODPI = ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"

BADGE_RADIUS = 439.0  # outer edge of the gold bezel (r=432 + half 14px stroke)
ADAPTIVE_DIAMETER_PX = 252  # 63dp on the 432px (108dp) adaptive foreground canvas
SPLASH_DIAMETER_PX = 428  # fills the 432px splash tile with a 2px safety margin


def find_chrome() -> str:
    env = os.environ.get("CHROME_PATH")
    candidates = [
        env,
        r"C:\Program Files\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Google\Chrome\Application\chrome.exe",
        r"C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe",
        r"C:\Program Files\Microsoft\Edge\Application\msedge.exe",
        shutil.which("google-chrome"),
        shutil.which("google-chrome-stable"),
        shutil.which("chromium"),
        shutil.which("chromium-browser"),
        "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    ]
    for c in candidates:
        if c and Path(c).exists():
            return str(c)
    sys.exit("Chrome/Chromium not found. Set CHROME_PATH or install Chrome.")


def load_parts() -> tuple[str, str]:
    src = MASTER.read_text(encoding="utf-8")
    defs = re.search(r"<defs>.*?</defs>", src, re.S)
    badge = re.search(r"<!-- BADGE_START -->(.*?)<!-- BADGE_END -->", src, re.S)
    if not defs or not badge:
        sys.exit("Master SVG is missing <defs> or BADGE_START/BADGE_END markers.")
    return defs.group(0), badge.group(1)


def render(chrome: str, profile: Path, tmp: Path, defs: str, body: str, size: int, out: Path) -> None:
    html = tmp / f"render-{size}.html"
    html.write_text(
        "<!doctype html><html><head><meta charset='utf-8'><style>"
        "html,body{margin:0;padding:0;background:transparent;overflow:hidden}"
        f"svg{{display:block;width:{size}px;height:{size}px}}"
        "</style></head><body>"
        f"<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 1024 1024' width='{size}' height='{size}'>"
        f"{defs}{body}</svg></body></html>",
        encoding="utf-8",
    )
    shot = tmp / f"shot-{size}.png"
    if shot.exists():
        shot.unlink()
    cmd = [
        chrome,
        "--headless=new",
        "--disable-gpu",
        "--hide-scrollbars",
        "--force-device-scale-factor=1",
        "--default-background-color=00000000",
        f"--user-data-dir={profile}",
        f"--window-size={size},{size}",
        f"--screenshot={shot}",
        html.as_uri(),
    ]
    subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=90)
    if not shot.exists():
        sys.exit(f"Chrome did not write {shot} (size {size}).")
    img = Image.open(shot).convert("RGBA")
    if img.size != (size, size):
        img = img.resize((size, size), Image.LANCZOS)
    out.parent.mkdir(parents=True, exist_ok=True)
    img.save(out, "PNG", optimize=True)
    print(f"wrote {out.relative_to(ROOT)}  {img.size[0]}x{img.size[1]}  {out.stat().st_size / 1024:.0f} KB")


def badge_svg(badge: str, canvas: int, diameter: int) -> str:
    # Map source 1024-unit badge to a transparent canvas of `canvas` px, badge diameter `diameter` px.
    # SVG user unit = canvas/1024 output px. Desired badge radius in user units = (diameter/2) * (1024/canvas).
    scale = (diameter / 2.0) / BADGE_RADIUS * (1024.0 / canvas)
    cx = 512.0
    return (
        f"<g transform='translate({cx} {cx}) scale({scale:.8f}) translate(-512 -512)'>"
        f"{badge}</g>"
    )


def main() -> None:
    chrome = find_chrome()
    defs, badge = load_parts()
    full = MASTER.read_text(encoding="utf-8")
    # Full master body = everything inside <svg> except defs, without markers.
    body = re.sub(r"<defs>.*?</defs>", "", full, flags=re.S)
    body = body.split("<svg", 1)[1].split(">", 1)[1].rsplit("</svg>", 1)[0]
    body = body.replace("<!-- BADGE_START -->", "").replace("<!-- BADGE_END -->", "")

    with tempfile.TemporaryDirectory(prefix="tailgunner-icons-") as td:
        tmp = Path(td)
        profile = tmp / "chrome-profile"
        # Full-bleed master icon: 1024, 512, and README preview sizes.
        render(chrome, profile, tmp, defs, body, 1024, HERE / "tailgunner-icon-1024.png")
        render(chrome, profile, tmp, defs, body, 512, HERE / "tailgunner-icon-512.png")
        render(chrome, profile, tmp, defs, body, 192, HERE / "preview-192.png")
        render(chrome, profile, tmp, defs, body, 96, HERE / "preview-96.png")
        render(chrome, profile, tmp, defs, body, 48, HERE / "preview-48.png")
        # Adaptive foreground: 432x432 transparent, badge inside the 66dp safe zone.
        fg = badge_svg(badge, 432, ADAPTIVE_DIAMETER_PX)
        render(chrome, profile, tmp, defs, fg, 432, RES_NODPI / "ic_launcher_foreground.png")
        # Splash icon: 432x432 transparent, badge nearly full tile like the previous splash.
        sp = badge_svg(badge, 432, SPLASH_DIAMETER_PX)
        render(chrome, profile, tmp, defs, sp, 432, RES_NODPI / "ic_splash_icon.png")

    # Sanity checks
    fg_img = Image.open(RES_NODPI / "ic_launcher_foreground.png")
    bbox = fg_img.getbbox()
    print("foreground bbox:", bbox, "size:", fg_img.size)
    if fg_img.size != (432, 432) or not fg_img.mode == "RGBA":
        sys.exit("Foreground icon has the wrong size or mode.")
    if bbox is None:
        sys.exit("Foreground icon is empty.")


if __name__ == "__main__":
    main()
