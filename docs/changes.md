# Changes to the frozen baseline

`docs/01-requirements.md` and `docs/02-ux/` (with `visual/` and the mockups) are a frozen
baseline (see `docs/process.md` §3). They are not edited when a later step changes something.
Each change is recorded here once instead.

**This file wins over the frozen documents.** Every step that reads them reads this file too,
and applies each entry that touches an ID it uses.

Each entry: an ID (`CHG-nn`, never reused), the date, what changed in a sentence or two, the
IDs it changes, replaces or retires, and the owner's approval. A re-baseline (the frozen
documents updated in one pass, only when the owner asks) folds the entries in and lists them as
"Folded in: CHG-…".

## Entries

### CHG-01: No continuous integration

- **Date.** 2026-12-12
- **Change.** The project has no CI. Builds, automated tests and installers run on the
  development machine only.
- **Retires.** REQ-NFR-PLAT-02 (builds on Windows in CI) and REQ-NFR-PLAT-09 (automated tests
  pass on Windows in CI), with nothing in their place.
- **Approved.** Owner, Step 4 review (2026-12-12).

### CHG-02: Performance is checked on the development machine, limited to 2 cores

- **Date.** 2026-12-15
- **Change.** The manual performance tests run on the owner's development machine, with
  Photopher limited to 2 physical CPU cores (their 4 logical processors where the machine has
  hyper-threading) through Windows processor affinity. This stands in for the reference computer
  (a mid-range laptop about 10 years old, 2 cores, 4 threads), which is no longer used. The
  targets themselves are unchanged. Pictures used for these tests are generated, not real photos.
- **Changes.** The reference computer in section 1.7 of `01-requirements.md`, wherever
  REQ-NFR-PERF-01 to 05 and REQ-NFR-DISK-01 test "on the reference computer".
- **Approved.** Owner, Step 4 review (2026-12-15).

### CHG-03: Not a photo, for an image shown among the photos

- **Date.** 2026-12-28
- **Change.** The filter lets some screenshots and icons through, and the baseline gives no way to
  take one out of My photos. The photo view (S-03) gains a **Not a photo** button, a quiet secondary
  one, for the photo being looked at:
  - it takes effect at once, with no "are you sure?", no scan lock and an **Undo**. The file is not
    touched;
  - the image leaves every group and joins **Images left out** (S-12) as an image waiting to be
    checked: counted, listed, and put back with **It's a photo**. So a wrong press can be put right
    after **Undo** has gone. This differs on purpose from **Not a photo** on a row in S-12, which
    takes the image off that list;
  - the choice wins over the filter, camera details included, and is remembered in the same way as
    her other choices about images (REQ-SCAN-31, REQ-SCAN-21).

  The button is not shown when the photo view was opened from an album.

  It is for one image at a time and is built in F09. Marking several selected photos at once is not
  part of this change; it is considered when F12 (selecting) is detailed.
- **Changes.** Adds to REQ-SCAN-07 (correcting the filter's mistakes), REQ-SCAN-20 (the list also
  holds images the user took out of My photos) and REQ-SCAN-25 (which also puts those back); S-03 and
  UX-08 (the button); UX-10 and S-12 (where the image goes).
- **Approved.** Owner, F08 review (2026-12-28).
