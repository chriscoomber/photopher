# ADR 0008: File watching by change intake and dirty-folder reconcile, and reachability

- **Status:** Proposed
- **Date:** 2026-12-11

## Context
While running, Photopher must notice photos added, changed or removed and show each within 10
seconds per photo (REQ-SCAN-09), as a "changes noticed" scan lock. It must notice a tracked folder
becoming unreachable and reachable again (REQ-SCAN-23). OS notifications can be incomplete,
reordered or overflow; changes can happen while a scan is running; and a whole-drive root
(REQ-SCAN-24) produces constant activity from non-image files, which must not lock the window
again and again.

## Decision
- **Raw events** come from the JDK **`WatchService`** (C-Watcher, in `platform`). On Windows each
  tracked root is registered once, recursively (`FILE_TREE`).
- **One services component, C-ChangeIntake, owns change handling and reachability.** It:
  - starts watching a root **before** any job that scans it (the work queue asks it through a
    `WatchControl` port), and buffers events at all times, including during a lock, so nothing
    that happens during a scan is missed;
  - ignores events for files that are not a supported image type, and for anything inside hidden
    or system folders (REQ-SCAN-29); marks the parent folder of each remaining event **dirty**;
    overflow marks the whole root dirty;
  - after 1 second with no new events (at most 3 seconds), and once no lock is running, runs the
    scanner's **read-only diff** of the dirty folders against the catalog, and submits a
    `ChangesNoticed` job **only if something really changed**;
  - owns reachability: C-Reach checks root existence every 3 seconds (and at once on a device
    notice); C-ChangeIntake records the change through the catalog writer (photos shown faded or
    normal, no lock) and submits `ReachableAgain` when a root returns.
- The job **reconciles** each dirty folder by listing it, so the result is right whatever the
  events said.
- **Removable drives:** a recursive watch holds a handle on the drive, which can stop Windows'
  "Safely remove". C-Watcher registers each root on a removable drive for device-handle
  notifications (on a message-only window on its own thread, via FFM) and, on "query remove",
  closes that root's watch so the eject goes ahead; the root then shows as unreachable.

## Alternatives considered
- **Apply events directly:** wrong whenever events are lost, merged or reordered.
- **Periodic full rescans:** far over the 10-second target on large libraries.
- **Lock on every event burst:** a busy whole-drive root would lock the window repeatedly for
  nothing.
- **A third-party watcher library:** useful on macOS later; Windows is served by the JDK.

## Consequences
- The reconcile is the same code as the startup check, tested once and used everywhere.
- **Residual noise risk:** on a whole-drive root, frequent changes to supported image files outside
  hidden and system folders (for example a program writing PNGs into a visible folder) would still
  cause locks. REQ-SCAN-29 removes the main sources (Recycle Bin, program data folders); the diff
  stops the rest from locking unless an image really changed.
- The device-notification code is the one intricate Windows-specific part of watching; "Safely
  remove while Photopher runs" is a manual release check.
- macOS would need a native watcher (the JDK polls there); Linux would register each folder.
