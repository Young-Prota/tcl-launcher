"""Make the launcher's timed wallpapers from the photos in references/.

The file name is the schedule, for example "5amto9am.jpg" or "5to7pm.jpg". The photos are only read. Each one is
cropped to 16:9 with both axes scaled alike, never stretched, and saved with a pre-blurred copy for the glass.
Run from anywhere: python3 tools/make_wallpapers.py   (requires Pillow)
"""
import re
from pathlib import Path
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
OUT = RES / "drawable-nodpi"
NAME = re.compile(r"(\d{1,2})(am|pm)?to(\d{1,2})(am|pm)\s*", re.I)
# Share of the surplus height cut from the top; the rest comes off the bottom. Keeps every summit clear of the edge.
CUT_TOP = {5: 0.5, 9: 0.6, 17: 0.4, 19: 0.1}


def hour(number, half):
    return int(number) % 12 + (12 if half.lower() == "pm" else 0)


periods = []
for path in (ROOT / "references").glob("*.jpg"):
    if match := NAME.fullmatch(path.stem):
        start, half, end, end_half = match.groups()
        periods.append((hour(start, half or end_half), hour(end, end_half), path))
periods.sort()
for (_, end, path), (start, _, _) in zip(periods, periods[1:] + periods[:1]):
    assert end == start, f"{path.name} ends at {end}:00 but the next photo starts at {start}:00"

for old in OUT.glob("wallpaper*.webp"):
    old.unlink()
for start, _, path in periods:
    photo = Image.open(path).convert("RGB")
    height = round(photo.width * 9 / 16)
    top = round((photo.height - height) * CUT_TOP.get(start, 0.5))
    photo = photo.crop((0, top, photo.width, top + height)).resize((1920, 1080), Image.LANCZOS)
    photo.save(OUT / f"wallpaper_{start:02}.webp", quality=95, method=6)
    photo.filter(ImageFilter.GaussianBlur(24)).resize((480, 270), Image.BOX).save(
        OUT / f"wallpaper_{start:02}_blurred.webp", lossless=True)

rows = lambda text: "".join(f"        <item>{text.format(start)}</item>\n" for start, _, _ in periods)
(RES / "values/wallpapers.xml").write_text(f"""<!-- Made by tools/make_wallpapers.py from the file names in references/. -->
<resources>
    <integer-array name="wallpaper_hours">
{rows("{}")}    </integer-array>
    <array name="wallpapers">
{rows("@drawable/wallpaper_{:02}")}    </array>
    <array name="wallpapers_blurred">
{rows("@drawable/wallpaper_{:02}_blurred")}    </array>
</resources>
""")
print([(start, end, path.name) for start, end, path in periods])
