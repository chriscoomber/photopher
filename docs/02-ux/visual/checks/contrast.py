"""Computes the WCAG 2.x contrast ratio of every colour pair in pairs.txt.

Run from the project root:  python docs/02-ux/visual/checks/contrast.py [pairs-file]
Prints one line per pair (ratio rounded DOWN to two decimals, as the style guide states them)
and writes the same to build/visual-checks/contrast.txt. Exits with 1 if any pair misses its need.
"""
import math
import pathlib
import sys

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[3]
OUT = ROOT / "build" / "visual-checks" / "contrast.txt"
NEED = {"text": 4.5, "edge": 3.0, "info": 0.0}


def channel(c):
    c = c / 255
    return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4


def luminance(hex_colour):
    h = hex_colour.lstrip("#")
    r, g, b = (int(h[i:i + 2], 16) for i in (0, 2, 4))
    return 0.2126 * channel(r) + 0.7152 * channel(g) + 0.0722 * channel(b)


def ratio(a, b):
    hi, lo = sorted((luminance(a), luminance(b)), reverse=True)
    return (hi + 0.05) / (lo + 0.05)


def main():
    pairs_file = pathlib.Path(sys.argv[1]) if len(sys.argv) > 1 else HERE / "pairs.txt"
    # Another pairs file writes its own output, e.g. polish-pairs.txt -> contrast-polish-pairs.txt
    out = OUT if pairs_file.name == "pairs.txt" else OUT.with_name(f"contrast-{pairs_file.stem}.txt")
    lines, failures = [], 0
    for raw in pairs_file.read_text(encoding="utf-8").splitlines():
        # A comment line starts with "# " (hash then space); a colour starts with "#" then a hex digit.
        if not raw.strip() or raw.startswith("# "):
            continue
        fg, bg, need, label = raw.split(maxsplit=3)
        r = math.floor(ratio(fg, bg) * 100) / 100
        ok = r >= NEED[need]
        failures += not ok
        verdict = "info" if need == "info" else ("ok" if ok else "FAIL")
        lines.append(f"{r:6.2f}:1  {verdict:4}  {need:4}  {fg} on {bg}  {label}")
    lines.append(f"{len(lines)} pairs, {failures} below their need")
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))
    print(f"(written to {out.relative_to(ROOT).as_posix()})")
    return 1 if failures else 0


if __name__ == "__main__":
    sys.exit(main())
