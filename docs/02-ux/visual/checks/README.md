# Visual checks

Scripts that check the style guide and the polished mockups. Run them **from the project root**.
They write only to `build/visual-checks/` (ignored by git); nothing here needs a network or an
install. They use what is already on the computer: Python 3 (with the Pillow imaging package for
`sheet.py` only), a POSIX shell (Git Bash on Windows), and Chrome or Edge in headless mode. If the
browser isn't found, set `BROWSER=/path/to/chrome-or-edge`.

| Script | What it checks | Run | Output |
|---|---|---|---|
| `contrast.py` (+ `pairs.txt`) | WCAG contrast ratio of every colour pair the guide relies on, rounded down to two decimals; each pair is marked `text` (needs 4.5:1), `edge` (needs 3:1) or `info` (reported only). Exits with 1 if any pair misses. | `python docs/02-ux/visual/checks/contrast.py` (another pairs file can be given as an argument) | printed, and `build/visual-checks/contrast.txt` (or `contrast-<pairs file name>.txt`) |
| `render.sh` | Screenshots every mockup page and variant at the app content sizes the guide supports, **1024 × 700 and 1440 × 900**, in normal, high contrast, Larger text and both. The mockup strip is hidden (`?shot`), so the picture is exactly the app's own area. Optional filter: only pages whose name contains it. Other sizes: `SIZES="1280,800 1366,768" sh …`. | `sh docs/02-ux/visual/checks/render.sh [photo-view]` | `build/visual-checks/shots/<page>[_variant]-<version>-<w>x<h>.png` |
| `sheet.py` | Puts screenshots side by side, two per row, scaled down, to look at many at once. The filter may hold `*`. Run after `render.sh`. | `python docs/02-ux/visual/checks/sheet.py "photo-view*1024" 0.5` | `build/visual-checks/sheets/<filter>.png` |
| `measure.sh` (+ `measure.html`, `measure-photo-view.html`, `measure-layout.html`) | Measures in a real browser what sizes are derived from: the search hint's width (7.4), the Previous / Next labels (7.14), the Images left out button labels and the side bar labels (5.2, 7.16); and, for the photo view at ten window sizes in normal and Larger text, which layout it picks and the size of the photo area, the photo, Previous, Next and the details panel (7.14). Two pass/fail checks: **buttons in view** (the button row and its reason line are visible when the view opens, with no message, one message, two stacked messages, and from an album) and **same size from photo to photo** (photo area, Previous and Next identical for an ordinary, an unreachable and a damaged photo). Then four more named pass/fail checks from `measure-layout.html`: **side bar** (on every My photos page at 1024 × 640 and up, normal and Larger, selecting and locked: the pinned group, Look for new photos to Settings, is wholly in view and Look for new photos is 16 above the left-out entry); **dialog buttons** (every dialog variant of `dialog-stop-using.html` at 1024 × 640 and 1440 × 900 in both text sizes: title and button row in view, only the text between scrolls); **name box** (D-16 while typing a name, an empty box, a used name, 40 letters and a name again: the box's top never moves and the buttons stay in view); **S-12 layout** (Images left out on both sides of the switch, 1259 / 1260 and 1457 / 1458: the layout chosen, wide: buttons beside the name and the picture area at least 320 (360) wide and in view at the top and at the end of the list; narrow: after **Show**, the row 16 below the top and the row and the whole picture in view together). | `sh docs/02-ux/visual/checks/measure.sh` | printed, and `build/visual-checks/measure.txt` |
| `browser.sh` | Shared by `render.sh` and `measure.sh`: finds the browser and the folders. Not run on its own. | — | — |

After a run, look at the screenshots: every page at both sizes and in all four versions.

Notes:

- A headless browser's own window is a little smaller than the size asked for, so `measure.sh`
  loads the photo view in frames of the exact size instead. Screenshots are taken at the exact
  size.
- The browser uses a throwaway profile in `build/visual-checks/profile`, never the user's own.
