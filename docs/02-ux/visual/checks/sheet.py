"""Puts screenshots side by side (two per row) at a smaller scale, for a quick look at many at once.

Run from the project root, after render.sh:
  python docs/02-ux/visual/checks/sheet.py <name-filter> [scale]
e.g.  python docs/02-ux/visual/checks/sheet.py "photo-view*1024" 0.5   ("*" matches anything)
Reads build/visual-checks/shots/*<filter>*.png; writes build/visual-checks/sheets/<filter>.png.
Needs the Pillow imaging package (already present on the machine these checks were written on).
"""
import pathlib
import sys

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[4]
SHOTS = ROOT / "build" / "visual-checks" / "shots"
SHEETS = ROOT / "build" / "visual-checks" / "sheets"


def main():
    name_filter = sys.argv[1] if len(sys.argv) > 1 else ""
    scale = float(sys.argv[2]) if len(sys.argv) > 2 else 0.5
    files = sorted(SHOTS.glob(f"*{name_filter}*.png"))
    if not files:
        print(f"No screenshots match '{name_filter}' in {SHOTS}")
        return 1
    images = [Image.open(f) for f in files]
    images = [i.resize((int(i.width * scale), int(i.height * scale))) for i in images]
    w = max(i.width for i in images)
    h = max(i.height for i in images)
    rows = (len(images) + 1) // 2
    sheet = Image.new("RGB", (w * 2 + 8, h * rows + 8 * (rows - 1)), "red")
    for k, image in enumerate(images):
        sheet.paste(image, ((k % 2) * (w + 8), (k // 2) * (h + 8)))
    SHEETS.mkdir(parents=True, exist_ok=True)
    # The filter may hold "*" (a pattern); file names can't, so it becomes "~".
    out = SHEETS / (f"{name_filter or 'all'}".replace("*", "~").replace("#", "_").replace("&", "+") + ".png")
    sheet.save(out)
    print(f"{len(files)} screenshots -> {out.relative_to(ROOT).as_posix()}")
    for f in files:
        print("  " + f.name)
    return 0


if __name__ == "__main__":
    sys.exit(main())
