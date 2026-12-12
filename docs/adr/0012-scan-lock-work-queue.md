# ADR 0012: Scan lock as a serial work queue with an immutable library snapshot

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
The requirements make the **scan lock** central (REQ-SCAN-26). There are six kinds of locking
work:
- the first scan;
- the startup check;
- a folder added;
- **Look for new photos**;
- a folder reachable again;
- (Stretch) an edit saved.

During a lock:
- the whole UI is locked;
- a busy sign shows at once, and a progress bar after about a second;
- photos appear as they are found;
- any open dialog freezes.

Afterwards the user is back where they were, except for things the change removed. Closing the
window is allowed at any time. A lock can also be stopped by a full disk or an unexpected failure
(REQ-NFR-REL-01).

Two kinds of change happen with no lock:
- some user actions change what is shown: marking a left-out image, renaming a tracked folder,
  albums, stopping tracking;
- a photo whose file is found gone on use becomes missing (REQ-SCAN-09).

## Decision
- **One work queue** (C-WorkQueue) takes lock jobs from **one lock-job channel** and runs them
  **one at a time**: FirstScan, StartupCheck, FolderAdded, LookForNewPhotos, ReachableAgain and
  (Stretch) EditSaved. ReachableAgain jobs that queue up are merged into one, so several drives
  plugged in at once give one lock (UX-19).
- **The queue does no work itself.**
  - Each job kind is run by a **`JobRunner`**: the scanner for the first five, the Stretch edit
    saver for EditSaved.
  - Components that start jobs only send to the channel, through a `LockJobs` port: C-Root,
    C-Tracking, C-Reachability, the side bar's Look for new photos, and C-Edit. So the queue depends
    on none of them, and there are no cycles.
- **Lock state.** The queue publishes a **`LockState`**: `Idle`, or
  `Locked(kind, done, aboutTotal, startedAt)`. The UI reads it to gate input, show the busy sign and
  panel, and freeze dialogs. The lock is a published state, not a mutex.
- **Lock outcome.** At the end of each job the queue emits a **`LockOutcome`**, applied to the UI by
  C-AfterChange and C-Failures. It carries:
  - the photos and folders removed, made missing or replaced;
  - skipped items;
  - the folder-added summary (M-19);
  - the look-for-new-photos summary (M-31: photos that appeared, images left out, folders that
    couldn't be reached);
  - or `JobStopped(DiskFull | Unexpected)`.
- **The snapshot.** The UI groups from an **immutable `LibrarySnapshot`**. There is one update
  path, used by locks and by changes with no lock alike:
  - the catalog's single writer emits a change set after each committed transaction;
  - C-Library applies it and republishes, at most every 300 ms during a lock and at once otherwise.
- **Jobs are idempotent and resumable.** A stopped job leaves the catalog consistent, and the next
  startup check completes the work.

## Alternatives considered
- **Lock by a mutex around the catalog:** UI code would block, or check a lock before every read.
- **Concurrent lock jobs:** progress and outcomes would be ambiguous. The requirements describe one
  lock at a time.
- **Database-backed live queries for the UI:** a query per view per change. One in-memory snapshot
  is cheaper at 50,000 photos with frequent republishing.

## Consequences
- New locking work is one more `LockJob` subtype and `JobRunner`.
- The UI can't observe a half-applied change.
- Memory holds one snapshot (20 to 30 MB at 50,000 photos) plus the one being built. Missing photos
  are not in it.
