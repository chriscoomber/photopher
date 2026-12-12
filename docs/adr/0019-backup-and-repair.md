# ADR 0019: App data backup at clean start and automatic repair

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
If Photopher's own data (its list of photos, albums, filter corrections and settings) is found to
be damaged, it must be restored automatically from a backup made when the app last started cleanly
("a start where the app finds its data undamaged"), losing at most what changed since then
(REQ-NFR-REL-02). Backups stay with the app data (REQ-NFR-DISK-02). The user is told afterwards in
plain words (M-29). Damage found while running closes the app (D-15) and is repaired at the next
start (UX-31 C, D). With no usable backup, the app starts afresh as on first use and says so in
plain words (REQ-NFR-REL-02, UX-31 D5). Any wait at startup is covered by the usual startup busy
sign and panel (UX-31 D1).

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
- **No usable backup** (damage found, and no backup or a damaged one): the damaged files are set
  aside, an empty catalog and default settings are created, and the app starts as on first use
  with UX-31 D5's notice (`NoUsableBackup`).
- **The window opens first**, showing the startup busy sign and panel; the checks, backup, any
  repair and migrations run behind it, followed by the startup check under the same lock.
- **Retention:** one backup.

## Alternatives considered
- **Copy the database file directly:** may copy a file mid-write (WAL); `VACUUM INTO` gives a
  consistent copy and is smaller.
- **SQLite online backup API through the JDBC driver:** works, but less direct than `VACUUM INTO`
  in plain SQL.
- **Backup on every change, or periodically:** loses less, but the requirement defines the backup
  point as the last clean start, and frequent backups cost disk writes during scans.
- **Backing up previews:** large (about 1 GB at 50,000 photos) and fully rebuildable.
- **Keeping several backup generations:** not needed; with no usable backup the app starts afresh
  (REQ-NFR-REL-02).

## Consequences
- Extra disk use about the size of the compact catalog:
  - about 5 MB at 10,000 photos;
  - about 25 MB at 50,000;
  - plus about 0.5 KB for each remembered missing photo (ADR 0007).
- Startup does an integrity check and one compacting copy before the startup check. Estimated on
  the reference computer (2 cores, SSD): at 50,000 photos (catalog 25 to 50 MB), `quick_check`
  about 0.5 to 1 s and `VACUUM INTO` about 1 to 3 s, so about 1.5 to 4 s in all; under 1 s at
  10,000. To be confirmed in the walking skeleton. The user sees it as part of the startup busy
  sign and panel.
- After a repair, new rows may get IDs that rows made since the backup also used. Previews and
  embeddings store the location key and fingerprint beside the photo ID, so the stale ones can be
  found.
- A repair brings back the catalog as at the last clean start:
  - photos that went missing since then may show again until the startup check marks them missing;
  - photos forgotten since then (for example by stopping tracking) may come back, as M-29 warns.
