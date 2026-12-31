#!/usr/bin/env python3
"""Render the TailGunner README banner and GitHub social preview from local HTML.

Requires Chrome/Chromium (or Edge on Windows) and Pillow. Run from anywhere:

    python design/brand/render_assets.py

Sources: design/brand/banner.html and design/brand/social-preview.html.
Outputs: assets/brand/banner.png (1280x420), assets/brand/social-preview.png (1280x640) and
assets/brand/how-it-works.png (1600x900).
No remote fonts, trackers or generated art: the pages reuse the real Chrome Monolith icon and real
Robolectric dash renders from assets/screenshots/ with the self-hosted Archivo fonts in fonts/.
"""
from __future__ import annotations

import os
import shutil
import subprocess
import sys
import tempfile
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
HERE = Path(__file__).resolve().parent
OUT = ROOT / "assets" / "brand"
JOBS = [
    ("banner.html", "banner.png", 1280, 420),
    ("social-preview.html", "social-preview.png", 1280, 640),
    ("how-it-works.html", "how-it-works.png", 1600, 900),
]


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


def main() -> None:
    chrome = find_chrome()
    OUT.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix="tailgunner-brand-") as td:
        profile = Path(td) / "chrome-profile"
        for src, dst, width, height in JOBS:
            page = HERE / src
            out = OUT / dst
            if out.exists():
                out.unlink()
            cmd = [
                chrome,
                "--headless=new",
                "--disable-gpu",
                "--hide-scrollbars",
                "--force-device-scale-factor=1",
                "--allow-file-access-from-files",
                f"--user-data-dir={profile}",
                f"--window-size={width},{height}",
                f"--screenshot={out}",
                page.as_uri(),
            ]
            subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=90)
            if not out.exists():
                sys.exit(f"Chrome did not write {out}")
            img = Image.open(out)
            if img.size != (width, height):
                sys.exit(f"{dst}: expected {width}x{height}, got {img.size}")
            if out.stat().st_size > 1_000_000:
                sys.exit(f"{dst}: {out.stat().st_size} bytes exceeds the 1 MB social-image budget")
            print(f"wrote {out.relative_to(ROOT)}  {width}x{height}  {out.stat().st_size / 1024:.0f} KB")


if __name__ == "__main__":
    main()
