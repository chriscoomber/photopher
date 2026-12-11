# Visual checks

Scripts that check the style guide and the polished mockups. Run them **from the project root**.
They write only to `build/visual-checks/` (ignored by git); nothing here needs a network or an
install. They use what is already on the computer: Python 3 (with the Pillow imaging package for
`sheet.py` only), a POSIX shell (Git Bash on Windows), and Chrome or Edge in headless mode. If the
browser isn't found, set `BROWSER=/path/to/chrome-or-edge`.

| Script | What it checks | Run | Output |
|---|---|---|---|
| `contrast.py` (+ `pairs.txt`) | WCAG contrast ratio of every colour pair the guide relies on, rounded down to two decimals; each pair is marked `text` (needs 4.5:1), `edge` (needs 3:1) or `info` (reported only). Exits with 1 if any pair misses. | `python docs/02-ux/visual/checks/contrast.py` (style guide pairs); `python docs/02-ux/visual/checks/contrast.py docs/02-ux/visual/checks/polish-pairs.txt` (colour polish ideas, worst point of each gradient) | printed, and `build/visual-checks/contrast.txt` (or `contrast-polish-pairs.txt`) |
| `render.sh` | Screenshots every mockup page and variant (and the long `polish-ideas` page once, at 1600 × 3500) at the app content sizes the guide supports, **1024 × 700 and 1440 × 900**, in normal, high contrast, Larger text and both. The mockup strip is hidden (`?shot`), so the picture is exactly the app's own area. Optional filter: only pages whose name contains it. Other sizes: `SIZES="1280,800 1366,768" sh …`. | `sh docs/02-ux/visual/checks/render.sh [photo-view]` | `build/visual-checks/shots/<page>[_variant]-<version>-<w>x<h>.png` |
| `sheet.py` | Puts screenshots side by side, two per row, scaled down, to look at many at once. The filter may hold `*`. Run after `render.sh`. | `python docs/02-ux/visual/checks/sheet.py "photo-view*1024" 0.5` | `build/visual-checks/sheets/<filter>.png` |
| `measure.sh` (+ `measure.html`, `measure-photo-view.html`) | Measures in a real browser what sizes are derived from: the search hint's width (7.4) and the Previous / Next labels (7.14); and, for the photo view at ten window sizes in normal and Larger text, which layout it picks and the size of the photo area, the photo, Previous, Next and the details panel (7.14). Two pass/fail checks: **buttons in view** (the button row and its reason line are visible when the view opens, with no message, one message, two stacked messages, and from an album) and **same size from photo to photo** (photo area, Previous and Next identical for an ordinary, an unreachable and a damaged photo). | `sh docs/02-ux/visual/checks/measure.sh` | printed, and `build/visual-checks/measure.txt` |
| `browser.sh` | Shared by `render.sh` and `measure.sh`: finds the browser and the folders. Not run on its own. | — | — |

After a run, look at the screenshots: every page at both sizes and in all four versions.

Notes:

- A headless browser's own window is a little smaller than the size asked for, so `measure.sh`
  loads the photo view in frames of the exact size instead. Screenshots are taken at the exact
  size.
- The browser uses a throwaway profile in `build/visual-checks/profile`, never the user's own.
