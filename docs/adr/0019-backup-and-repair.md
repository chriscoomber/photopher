# ADR 0019: App data backup at clean start and automatic repair

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
If Photopher's own data (its list of photos, albums, filter corrections and settings) is found to
be damaged, it must be restored automatically from a backup made when the app last started cleanly
("a start where the app finds its data undamaged"), losing at most what changed since then
(REQ-NFR-REL-02). Backups stay with the app data (REQ-NFR-DISK-02). The user is told afterwards in
plain words (M-29). Damage found while running closes the app (D-15) and is repaired at the next
start (UX-31 C, D). What happens with no usable backup is open (OQ-44).

## Decision
- **What is backed up:** `catalog.db` and `settings.json`. Previews and embeddings are derived;
  if damaged they are recreated and rebuilt by the startup check.
- **Where:** `backup\` in the app data folder.
- **When:** at startup, after the checks pass (catalog opens, SQLite `quick_check` is "ok",
  `settings.json` parses or is absent) and **before** migrations or any change this session.
- **How:** `VACUUM INTO` a temporary file in `backup\` (a compact, consistent copy), then an atomic
  rename over the previous backup; settings copied the same way. The previous backup is replaced
  only once the new one is complete. A full disk keeps the previous backup and gives M-25's
  "no work stopped" notice.
- **Damage detection:** at start, the checks above fail, or a `repair.requested` marker (written
  when `SQLITE_CORRUPT` or `SQLITE_NOTADB` is met while running) is present.
- **Restore:** damaged files are moved aside, the backup is copied into place, migrations run, and
  startup continues with the usual startup check. Previews and embeddings whose photo ID,
  location key and fingerprint no longer match a catalog row are pruned. Then M-29.
- **Unexpected stop:** a `session.open` marker is created at start and removed on a normal close;
  if present at the next start, M-28 is due (M-29 replaces it when a repair also happened).
- **Retention:** one backup. C-Backup's interface already returns "the latest usable backup", so
  keeping several generations (OQ-44 option b) changes only its retention count; starting afresh
  (option a) is the `NoUsableBackup` outcome.

## Alternatives considered
- **Copy the database file directly:** may copy a file mid-write (WAL); `VACUUM INTO` gives a
  consistent copy and is smaller.
- **SQLite online backup API through the JDBC driver:** works, but less direct than `VACUUM INTO`
  in plain SQL.
- **Backup on every change, or periodically:** loses less, but the requirement defines the backup
  point as the last clean start, and frequent backups cost disk writes during scans.
- **Backing up previews:** large (up to 3 GB) and fully rebuildable.

## Consequences
- Extra disk use about the size of the compact catalog:
  - about 5 MB at 10,000 photos;
  - about 25 MB at 50,000;
  - plus about 0.5 KB for each remembered missing photo (ADR 0007).
- Startup does one extra copy, a fraction of a second at these sizes.
- After a repair, new rows may get IDs that rows made since the backup also used. Previews and
  embeddings store the location key and fingerprint beside the photo ID, so the stale ones can be
  found.
- A repair brings back the catalog as at the last clean start:
  - photos that went missing since then may show again until the startup check marks them missing;
  - photos forgotten since then (for example by stopping tracking) may come back, as M-29 warns.
