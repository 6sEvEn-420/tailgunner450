"""Bake the bespoke WebGL studio renders into Android theme resources.

Raw renders live in design/theme-studios/raw/<id>.png (1052x600). This writes:
  app/src/main/resources/com/tailgunner450/app/<id>_stage.webp  (1052x600 RGB)
  app/src/main/resources/com/tailgunner450/app/<id>_card.webp   (448x448 RGB, focal crop)

Run from the TailGunner repo root:
  python design/theme-studios/bake_assets.py [--only <id>]
"""
from __future__ import annotations

import argparse
import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parents[2]
RAW = ROOT / "design" / "theme-studios" / "raw"
RES = ROOT / "app" / "src" / "main" / "resources" / "com" / "tailgunner450" / "app"

STAGE_W, STAGE_H = 1052, 600
CARD_SIZE = 448
CARD_SIDE = 540.0

# Focal points (normalised) — keep in sync with ThemeStudioArt.focus in Kotlin.
FOCUS = {
    "cobaltcrest": (0.70, 0.48),
    "waspseason": (0.65, 0.50),
    "playanoir": (0.67, 0.51),
    "gildedember": (0.68, 0.54),
    "bronzepatina": (0.66, 0.50),
    "ashfall": (0.66, 0.52),
    "acidcanopy": (0.67, 0.52),
    "scarletapex": (0.68, 0.50),
    "apexnoir": (0.66, 0.52),
}


def bake(theme_id: str) -> tuple[int, int]:
    src_path = RAW / f"{theme_id}.png"
    if not src_path.exists():
        raise SystemExit(f"missing raw render: {src_path}")
    fx, fy = FOCUS[theme_id]
    with Image.open(src_path) as im:
        im = im.convert("RGB")
        if im.size != (STAGE_W, STAGE_H):
            im = im.resize((STAGE_W, STAGE_H), Image.Resampling.LANCZOS)
        stage_path = RES / f"{theme_id}_stage.webp"
        im.save(stage_path, "WEBP", quality=84, method=6)
        stage_bytes = stage_path.stat().st_size

        cx = fx * STAGE_W
        cy = fy * STAGE_H
        half = CARD_SIDE / 2.0
        left = min(max(cx - half, 0.0), STAGE_W - CARD_SIDE)
        top = min(max(cy - half, 0.0), STAGE_H - CARD_SIDE)
        card = im.crop((round(left), round(top), round(left + CARD_SIDE), round(top + CARD_SIDE)))
        card = card.resize((CARD_SIZE, CARD_SIZE), Image.Resampling.LANCZOS)
        card_path = RES / f"{theme_id}_card.webp"
        card.save(card_path, "WEBP", quality=86, method=6)
        card_bytes = card_path.stat().st_size
    return stage_bytes, card_bytes


def main(argv: list[str]) -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--only", action="append", default=None)
    args = parser.parse_args(argv)
    ids = args.only if args.only else list(FOCUS)
    total = 0
    for theme_id in ids:
        if theme_id not in FOCUS:
            raise SystemExit(f"unknown theme id: {theme_id}")
        sb, cb = bake(theme_id)
        total += sb + cb
        print(f"{theme_id:12s} stage {sb:7d} B  card {cb:6d} B")
    print(f"total {total} B across {len(ids)} theme(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
