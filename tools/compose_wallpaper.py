"""Build the final 16:9 wallpaper and its drafts from the untouched original.

Run from the project root: python3 tools/compose_wallpaper.py
Requires Pillow. The original in references/ is only ever read.
"""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
SOURCE = ROOT / "references/pexels-eberhardgross-2098427.jpg"
OUT = ROOT / "design/wallpaper/drafts"
FINAL = ROOT / "design/wallpaper/wallpaper-3840x2160.jpg"
BASE = (0x03, 0x04, 0x05)
SIZE = (3840, 2160)
CROP_TOP = 2030        # A: first source row of the full-width crop
PANEL_TOP = 1450       # B: first source row of the native-scale crop
FADE = 1100            # B: width in px of the fade into BASE
LOW_CROP_TOP = 2440    # C: first source row of the lower full-width crop
OVERLAY = (0.10, 0.32) # C: overlay opacity at the top and at the bottom
OVERLAY_START = 0.55   # C: height at which the overlay starts to deepen


def full_bleed(photo, top=CROP_TOP):
    """A: full photo width, cropped to 16:9 and scaled uniformly."""
    height = photo.width * 9 / 16
    box = (0, top, photo.width, top + height)
    return photo.resize(SIZE, Image.LANCZOS, box=box)


def right_weighted(photo):
    """B: photo at native scale on the right, left edge fading into BASE."""
    part = photo.crop((0, PANEL_TOP, photo.width, PANEL_TOP + SIZE[1]))
    ramp = [min(x / FADE, 1) for x in range(part.width)]
    row = Image.new("L", (part.width, 1))
    row.putdata([round(255 * t * t * (3 - 2 * t)) for t in ramp])
    canvas = Image.new("RGB", SIZE, BASE)
    canvas.paste(part, (SIZE[0] - part.width, 0), row.resize(part.size))
    return canvas


def low_crop(photo):
    """C: lower full-width crop under a subtle overlay of BASE."""
    image = full_bleed(photo, LOW_CROP_TOP)
    light, deep = OVERLAY
    column = Image.new("L", (1, SIZE[1]))
    values = []
    for y in range(SIZE[1]):
        t = max(0, (y / (SIZE[1] - 1) - OVERLAY_START) / (1 - OVERLAY_START))
        values.append(round(255 * (light + (deep - light) * t * t * (3 - 2 * t))))
    column.putdata(values)
    image.paste(BASE, (0, 0, *SIZE), column.resize(SIZE))
    return image


def main():
    photo = Image.open(SOURCE).convert("RGB")
    OUT.mkdir(parents=True, exist_ok=True)
    for name, image in (("a-full-bleed", full_bleed(photo)),
                        ("b-right-weighted", right_weighted(photo)),
                        ("c-low-crop", low_crop(photo))):
        image.save(OUT / f"wallpaper-{name}-3840x2160.jpg",
                   quality=95, subsampling=0)
    # C is the approved composition.
    low_crop(photo).save(FINAL, quality=95, subsampling=0)


if __name__ == "__main__":
    main()
