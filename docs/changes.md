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
