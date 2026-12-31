#!/usr/bin/env python3
"""Build the Tripper Dash navigation demo plates from the real DashRenderer capture.

Pipeline (run from anywhere, repo root discovered from this file):

    # 1. Render the simulated Google Maps crop through the real app renderer
    ./gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.NavigationDemoRenderTest"
    #    -> app/build/theme-sheet/nav-stream-526x300.png

    # 2. Build the transparent round dash cluster, the 1600x1080 demo plate, and refresh the map
    python design/brand/build_navigation_demo.py

Outputs:
    design/brand/nav-map-789.png                 789x450 Google-Maps-style map crop (from nav-map.html)
    design/brand/navigation-stream-526x300.png   copy of the actual DashRenderer navigation frame
    design/brand/tripper-dash-navigation.png     1400x1400 transparent round Tripper Dash cluster
    assets/brand/navigation-demo.png             1600x1080 repository demo plate

The top of the cluster is the actual 526x300 stream clipped to the top arc of the 526px glass; the
lower 226px reproduces the stock Tripper Dash native cluster (speed, gear, fuel, clock, temperature,
odometer, heading ribbon) from owner-manual and review references in docs/BRAND.md.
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
BUILD_STREAM = ROOT / "app" / "build" / "theme-sheet" / "nav-stream-526x300.png"
STREAM = HERE / "navigation-stream-526x300.png"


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


def render(chrome: str, page: Path, out: Path, width: int, height: int, dsf: int = 1, transparent: bool = False) -> None:
    if out.exists():
        out.unlink()
    with tempfile.TemporaryDirectory(prefix="tailgunner-demo-") as td:
        cmd = [
            chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars",
            f"--force-device-scale-factor={dsf}",
            "--allow-file-access-from-files",
            f"--user-data-dir={Path(td) / 'profile'}",
            f"--window-size={width},{height}",
            f"--screenshot={out}",
        ]
        if transparent:
            cmd.append("--default-background-color=00000000")
        cmd.append(page.as_uri())
        subprocess.run(cmd, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=120)
    if not out.exists():
        sys.exit(f"Chrome did not write {out}")


def main() -> int:
    chrome = find_chrome()
    OUT.mkdir(parents=True, exist_ok=True)
    if BUILD_STREAM.exists() and BUILD_STREAM.stat().st_size > 0:
        shutil.copyfile(BUILD_STREAM, STREAM)
    if not STREAM.exists():
        sys.exit(
            "navigation-stream-526x300.png missing. Run:\n"
            '  ./gradlew.bat testDebugUnitTest --tests "com.tailgunner450.app.NavigationDemoRenderTest"'
        )

    # 1. Simulated Google-Maps-style crop at 2x then downsample to the 789x450 projection crop.
    with tempfile.TemporaryDirectory(prefix="tailgunner-map-") as td:
        map2x = Path(td) / "nav-map-2x.png"
        render(chrome, HERE / "nav-map.html", map2x, 789, 450, dsf=2)
        im = Image.open(map2x).convert("RGB")
        if im.size != (1578, 900):
            sys.exit(f"nav-map.html rendered {im.size}, expected (1578, 900)")
        im.resize((789, 450), Image.Resampling.LANCZOS).save(HERE / "nav-map-789.png", optimize=True)
        print("wrote design/brand/nav-map-789.png  789x450")

    # 2. Transparent round Tripper Dash cluster (2x).
    cluster = HERE / "tripper-dash-navigation.png"
    render(chrome, HERE / "nav-cluster.html", cluster, 700, 700, dsf=2, transparent=True)
    img = Image.open(cluster)
    if img.size != (1400, 1400):
        sys.exit(f"nav-cluster.html rendered {img.size}, expected (1400, 1400)")
    if img.mode != "RGBA":
        sys.exit(f"nav-cluster.html must render RGBA transparent, got {img.mode}")
    print(f"wrote design/brand/tripper-dash-navigation.png  {img.size[0]}x{img.size[1]}  {cluster.stat().st_size / 1024:.0f} KB")

    # 3. 1600x1080 demo plate.
    demo = OUT / "navigation-demo.png"
    render(chrome, HERE / "navigation-demo.html", demo, 1600, 1080, dsf=1)
    img = Image.open(demo)
    if img.size != (1600, 1080):
        sys.exit(f"navigation-demo.html rendered {img.size}, expected (1600, 1080)")
    print(f"wrote assets/brand/navigation-demo.png  1600x1080  {demo.stat().st_size / 1024:.0f} KB")
    return 0


if __name__ == "__main__":
    sys.exit(main())
