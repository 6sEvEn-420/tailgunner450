"""Build a 3x3 review contact sheet from the raw studio renders.

Run: python design/theme-studios/contact_sheet.py
Writes design/theme-studios/contact-sheet.png
"""
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
RAW = Path(__file__).resolve().parent / "raw"
OUT = Path(__file__).resolve().parent / "contact-sheet.png"
IDS = [
    "cobaltcrest", "waspseason", "playanoir",
    "gildedember", "bronzepatina", "ashfall",
    "acidcanopy", "scarletapex", "apexnoir",
]
TILE_W, TILE_H = 526, 300
PAD = 14
LABEL_H = 22


def main() -> None:
    cols, rows = 3, 3
    sheet = Image.new(
        "RGB",
        (cols * TILE_W + (cols + 1) * PAD, rows * (TILE_H + LABEL_H) + (rows + 1) * PAD),
        (8, 10, 14),
    )
    draw = ImageDraw.Draw(sheet)
    try:
        font = ImageFont.truetype("segoeui.ttf", 15)
    except OSError:
        font = ImageFont.load_default()
    for i, theme_id in enumerate(IDS):
        path = RAW / f"{theme_id}.png"
        if not path.exists():
            continue
        col, row = i % cols, i // cols
        x = PAD + col * (TILE_W + PAD)
        y = PAD + row * (TILE_H + LABEL_H + PAD)
        with Image.open(path) as im:
            tile = im.convert("RGB").resize((TILE_W, TILE_H), Image.Resampling.LANCZOS)
        sheet.paste(tile, (x, y))
        draw.text((x + 2, y + TILE_H + 4), theme_id, fill=(230, 236, 244), font=font)
    sheet.save(OUT)
    print(f"wrote {OUT} ({sheet.width}x{sheet.height})")


if __name__ == "__main__":
    main()
