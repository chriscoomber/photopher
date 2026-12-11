# ADR 0007: Photo identity by path; absent files; change detection by size and modified time

- **Status:** Proposed
- **Date:** 2026-12-11

## Context
The requirements define identity precisely (REQ-SCAN-10): a file changed in place is the same
photo and keeps its albums; a moved file, even within the tracked folders, is a new photo; each
file appears once however folders overlap (REQ-SCAN-12). File dates may be used to spot changes
but never to date a photo (REQ-BROWSE-04). A file stored only online must never be opened and is
treated as if it were not there (REQ-SCAN-30); hidden and system folders inside a tracked folder
are skipped (REQ-SCAN-29). The startup check must be fast (REQ-NFR-PERF-03).

## Decision
- **A photo's identity is its path**, matched by a **path key** computed in Kotlin: on Windows,
  each UTF-16 unit upper-cased with `Character.toUpperCase(char)` (simple case mapping, as NTFS
  compares names), with no Unicode normalisation; on case-sensitive platforms, the path itself.
  SQLite's `NOCASE` is not used (it folds only ASCII). A unique index on the key gives one row per
  file. Image IDs use `AUTOINCREMENT` so they are not reused.
- **A file has changed when its size or modified time differs** from the stored fingerprint. It
  keeps its row and albums; details are re-read and the preview remade.
- **Unchanged files are not opened** during a check.
- **Absent files have no row.** A file that is gone, is stored only online (from its attributes,
  read for every listed file on every walk, never by opening it), or lies inside a hidden or system
  folder below a tracked root is absent. A known row for an absent file is removed at the next
  check of its folder, with its album links (cascade), exactly as for a deleted file. If an
  online-only file's contents come back, it is a new photo.
- Rows of an **unreachable** tracked root are kept unchanged.
- **User choices about photos** are keyed by path key in their own table and survive untracking
  (REQ-SCAN-21).
- Symbolic links and junctions are not followed.

## Alternatives considered
- **Content hash as identity:** makes a moved file the same photo (against REQ-SCAN-10) and reads
  every file at every check.
- **OS file ID:** survives moves (against REQ-SCAN-10) and is not portable.
- **Hash for change detection:** reads every file at every check.

## Consequences
- A program that rewrites a file keeping its size and modified time is not noticed; accepted.
- Renaming a folder within the tracked folders takes its photos out of albums, as required.
- The UI can hold photo IDs across locks and prune the ones that went.
