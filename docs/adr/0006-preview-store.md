# ADR 0006: Previews as square JPEGs in their own SQLite file

- **Status:** Proposed
- **Date:** 2026-12-11

## Context
Every photo needs a preview (REQ-BROWSE-01) shown as a square crop in 120 px tiles and 79 px
collage cells (style guide 5.2), on displays typically scaled 100% to 150%. Average disk use per
photo must stay under 10.5 / 21 / 63 KB for the three quality choices (REQ-NFR-DISK-01), and the
choices should look meaningfully different. Previews must appear within 5 seconds of coming into
view, and all are remade when the quality changes (REQ-SETTINGS-01). Left-out images never get
previews (REQ-SCAN-20).

## Decision
- One preview per photo: decoded, turned the right way up, **centre-cropped to a square**, and
  encoded as **JPEG** with Skia.
- **Edge follows the display scale** *s* of the window when the preview is made, with a cap per
  step so the budget holds at any scale; the JPEG quality also rises per step:
  Smaller 120 × *s* (cap 160), quality 70; Normal 180 × *s* (cap 240), quality 82; Sharper
  240 × *s* (cap 360), quality 90. A later display-scale change does not remake previews.
- Stored in **`previews.db`**, a separate SQLite file accessed through **SQLDelight**:
  `(image_id, path_key, fingerprint, quality, bytes)`. A preview is stale when its fingerprint
  or quality differs; it is an orphan when its `(image_id, path_key)` matches no catalog row
  (pruned at startup and after a repair).
- The UI keeps a byte-bounded LRU of decoded previews in memory.
- `previews.db` is vacuumed after a quality change. It is not backed up: if damaged it is
  recreated and the startup check remakes it.

## Alternatives considered
- **One file per preview:** 50,000 small files waste disk (cluster slack alone can exceed the
  Smaller budget), are slow to delete and back up, and antivirus scanners touch each one.
- **Previews inside `catalog.db`:** see ADR 0005.
- **Fixed edges regardless of display scale:** either too soft at 150% or wasted bytes at 100%,
  and the steps differ less.
- **Keep the photo's shape:** more bytes, and nothing in the UX shows previews in their own shape.
- **WebP previews:** smaller, but adds an encoder for a gain the budget doesn't need.

## Consequences
- The photo view always decodes the original (C-PhotoAccess).
- An automated test checks average preview size against the budget at scale 1.5 (where the caps
  apply). How sharp the steps look is not tested.
- Losing `previews.db` only costs time.
