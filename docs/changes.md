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
