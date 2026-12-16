# ADR 0006: Previews as fixed-size square JPEGs in their own SQLite file

- **Status:** Accepted
- **Date:** 2026-12-12

## Context
Every photo needs a preview (REQ-BROWSE-01). Previews are shown as square crops:
- in 120 px photo tiles, which do not grow with larger text;
- in 79 px collage cells (style guide 5.2).

Previews have **one fixed quality**, which the user can't change (REQ-NFR-DISK-01). It is chosen
to:
- average at most **21 KB per photo** (REQ-NFR-DISK-01);
- look sharp on the reference computer.

Anything kept for missing photos counts within the same limit. Previews must appear within 5
seconds of coming into view (REQ-NFR-PERF-02). Left-out images never get previews (REQ-SCAN-20).

## Decision
- **Making a preview.** Each photo's preview is:
  - decoded at reduced size;
  - turned the right way up;
  - **centre-cropped to a square of 240 × 240 pixels**;
  - encoded as **JPEG** with Skia at one fixed quality.
- **Why 240 pixels.** It is twice the 120 px tile, so tiles stay sharp up to a 200% display scale,
  which covers the reference laptop's likely 100% to 150%. There is no per-scale sizing and no
  remaking when the display scale changes.
- **The JPEG quality starts at 80.** It is fixed once in the performance baseline (amended
  2026-12-12: the walking skeleton was split, and the measurement moved to the performance
  baseline slice), at the highest value
  that keeps the generated library's average (amended 2026-12-15: generated pictures with
  photo-like texture replace the realistic fixture set, HLD 7.4) at or under **19 KB** (a 10%
  margin under 21 KB).
  It never changes at runtime.
- **Storage.** Previews are stored in **`previews.db`**, a separate SQLite file accessed through
  **SQLDelight**. Each row holds:
  - the photo ID;
  - the location key;
  - the staleness fingerprint (size and modified time) of the file it was made from;
  - the bytes.
- **When a preview changes or goes.**
  - A preview is **stale** when its fingerprint differs from the photo's, and is remade.
  - A preview is deleted when its photo becomes **missing** or is forgotten (ADR 0007), so previews
    exist only for photos that are shown.
  - A preview is an **orphan** when its photo ID, location key and fingerprint match no catalog row.
    Orphans are pruned at startup after a repair (ADR 0019).
- **In memory.** The UI keeps a byte-bounded LRU of decoded previews.
- **No backup.** `previews.db` is not backed up. If damaged, it is recreated, and the startup check
  remakes it.

## Alternatives considered
- **One file per preview:**
  - 50,000 small files waste disk on cluster slack;
  - they are slow to delete;
  - antivirus scanners touch each one.
- **Previews inside `catalog.db`:** see ADR 0005.
- **Edge following the display scale:** sharper per byte, but needs remaking or mixed sizes when
  the scale changes. It is no longer needed without a quality setting.
- **Keep the photo's shape:** more bytes, and nothing in the UX shows previews in their own shape.
- **WebP previews:** smaller, but adds an encoder for a gain the budget doesn't need.

## Consequences
- The photo view always decodes the original (C-PhotoAccess).
- The average preview size on the generated library is checked against 19 KB in the performance
  baseline, from `perfReport`; how sharp previews look is checked by the owner on the development
  machine (amended 2026-12-15, HLD 6.6 and 7.5). Generated pictures may compress differently from
  real photos; the owner accepts this.
- At 50,000 photos `previews.db` is expected to be 0.6 to 0.9 GB, under the 1 GB the budget allows.
  (Superseded by the amendment below: the measured size is above this range, and whether it is
  within the budget depends on HLD open question HQ-11.)
- Losing `previews.db` only costs time.

## Amended (2026-12-16, measured in the performance baseline)
- **The quality is 89.** It is the highest quality whose average stays at or under 19 KB on the
  generated library, measured with scaled JPEG decoding in use (scaled decoding gives slightly
  smaller previews, so the decoding route is settled before the quality; HLD 6.6). The average
  stored preview is 18.4 KB.
- **Size at 50,000 photos.** The previews' own bytes come to about 0.92 GB, above the 0.6 to
  0.9 GB expected in the Consequences. With SQLite's page slack the file is worked out at roughly
  1.0 GB (about 20.4 KB a photo), not measured. The previews' bytes are within the 21 KB a photo
  the budget allows; whether the file's size is too is HLD open question HQ-11.
