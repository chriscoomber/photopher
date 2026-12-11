# ADR 0012: Scan lock as a serial work queue with an immutable library snapshot

- **Status:** Proposed
- **Date:** 2026-12-11

## Context
The requirements make the **scan lock** central (REQ-SCAN-26): five kinds of work (first scan,
startup rescan, a folder added, changes noticed including Photopher's own edits, remaking
previews) lock the whole UI, show a busy sign at once and a progress bar after about a second,
let photos appear as they are found, freeze any open dialog, and afterwards return the user to
where they were, except for things the change removed. Changes can arrive during a lock. Closing
the window is allowed at any time. A lock can also be stopped by a full disk or an unexpected
failure (REQ-NFR-REL-01).

## Decision
- **One work queue** (C-WorkQueue) takes lock jobs from **one lock-job channel** and runs them
  **one at a time**: FirstScan, StartupCheck, FolderAdded, ChangesNoticed, ReachableAgain (a kind
  of "changes noticed"), RemakePreviews and (Stretch) EditSaved. ChangesNoticed jobs that queue up
  are merged.
- The queue does no work itself: each job kind is run by a **`JobRunner`** (scanner, preview
  maker, Stretch edit saver). Before a job that scans folders, it calls **`WatchControl`** so the
  roots are watched first (ADR 0008). Components that start jobs only send to the channel, so the
  queue depends on none of them and there are no cycles.
- It publishes a **`LockState`** (`Idle` / `Locked(kind, done, aboutTotal, startedAt)`). The UI
  reads it to gate input, show the busy sign and panel, and freeze dialogs. The lock is a
  published state, not a mutex.
- At the end of each job it emits a **`LockOutcome`** (removed photos and folders, skipped items,
  folder-added summary, or `JobStopped(DiskFull | Unexpected)`), applied to the UI by C-AfterLock
  and C-Failures.
- The UI groups from an **immutable `LibrarySnapshot`**. The only update path is: the catalog's
  single writer emits a change set after each committed transaction (scans, albums, verdicts,
  stopping a folder, reachability); C-Library applies it and republishes, at most every 300 ms
  during a lock and at once otherwise.
- Jobs are **idempotent and resumable**: a stopped job leaves the catalog consistent, and the next
  startup check completes the work.

## Alternatives considered
- **Lock by a mutex around the catalog:** UI code would block or check a lock before every read.
- **Concurrent lock jobs:** progress and outcomes would be ambiguous; the requirements describe one
  lock at a time.
- **Database-backed live queries for the UI:** a query per view per change; one in-memory snapshot
  is cheaper at 50,000 photos with frequent republishing.

## Consequences
- New locking work is one more `LockJob` subtype and `JobRunner`.
- The UI can't observe a half-applied change.
- Memory holds one snapshot (20 to 30 MB at 50,000 photos) plus the one being built.
