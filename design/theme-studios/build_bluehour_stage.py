"""Bake Blue Hour's original Twilight Wing artwork into Android resources.

Raw render: design/theme-studios/raw/bluehour.png (1052x600, original WebGL render).
Writes:
  bluehour_stage.webp  1052x600 RGB   - Full-mode stage and live AGSL base
  bluehour_card.webp   448x448 RGB    - focal card crop
  bluehour_mark.webp   192x192 RGBA   - circular hero/app roundel crop

Run from the TailGunner repo root:
  python design/theme-studios/build_bluehour_stage.py
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
RAW = ROOT / "design" / "theme-studios" / "raw"
RES = ROOT / "app" / "src" / "main" / "resources" / "com" / "tailgunner450" / "app"

STAGE_W, STAGE_H = 1052, 600
CARD_SIZE = 448
CARD_SIDE = 540.0
MARK_SIZE = 192
MARK_SIDE = 400.0
# Keep in sync with Blue Hour's focal crop in the Compose mark.
FOCUS_X, FOCUS_Y = 0.72, 0.48


def crop_square(im: Image.Image, side: float) -> Image.Image:
    cx = FOCUS_X * STAGE_W
    cy = FOCUS_Y * STAGE_H
    half = side / 2.0
    left = min(max(cx - half, 0.0), STAGE_W - side)
    top = min(max(cy - half, 0.0), STAGE_H - side)
    return im.crop((round(left), round(top), round(left + side), round(top + side)))


def main() -> int:
    src_path = RAW / "bluehour.png"
    if not src_path.exists():
        raise SystemExit(f"missing raw render: {src_path}")
    with Image.open(src_path) as src:
        stage = src.convert("RGB")
        if stage.size != (STAGE_W, STAGE_H):
            stage = stage.resize((STAGE_W, STAGE_H), Image.Resampling.LANCZOS)
        stage_path = RES / "bluehour_stage.webp"
        stage.save(stage_path, "WEBP", quality=85, method=6)

        card = crop_square(stage, CARD_SIDE).resize((CARD_SIZE, CARD_SIZE), Image.Resampling.LANCZOS)
        card_path = RES / "bluehour_card.webp"
        card.save(card_path, "WEBP", quality=87, method=6)

        # Supersampled circular alpha mask so the roundel edge is clean on dark and light backdrops.
        ss = 4
        mark = crop_square(stage, MARK_SIDE).resize((MARK_SIZE * ss, MARK_SIZE * ss), Image.Resampling.LANCZOS).convert("RGBA")
        mask = Image.new("L", (MARK_SIZE * ss, MARK_SIZE * ss), 0)
        ImageDraw.Draw(mask).ellipse((0, 0, MARK_SIZE * ss - 1, MARK_SIZE * ss - 1), fill=255)
        mark.putalpha(mask)
        mark = mark.resize((MARK_SIZE, MARK_SIZE), Image.Resampling.LANCZOS)
        mark_path = RES / "bluehour_mark.webp"
        mark.save(mark_path, "WEBP", quality=90, method=6, exact=True)

    print(f"bluehour     stage {stage_path.stat().st_size} B  card {card_path.stat().st_size} B  "
          f"mark {mark_path.stat().st_size} B")
    return 0


if __name__ == "__main__":
    sys.exit(main())
