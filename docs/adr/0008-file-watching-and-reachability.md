# ADR 0008: No file watching; changes taken in by full checks; reachability by polling with drive identity

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
While running, Photopher takes in changes made by other programs only at set times
(REQ-SCAN-09):
- at the startup check;
- when a tracked folder becomes reachable again (REQ-SCAN-23);
- when the user presses **Look for new photos**.

**Look for new photos** is a full check of every reachable tracked folder, as a scan lock, with the
startup check's 5-minute limit (REQ-NFR-PERF-03). Photopher's own edits are taken in at once. When
a user action finds that a photo's file has gone, the photo becomes missing at once, with no lock
and no other file checked.

Noticing that a folder became unreachable or reachable again is required, and is not watching.

A tracked folder belongs to its drive:
- a different drive under the same letter means the folder can't be reached, exactly as if its own
  drive were unplugged;
- finding the drive under a new letter is not required;
- a reformatted drive may not be recognised.

The drive's label fills in a drive top's friendly name (REQ-SCAN-33). Reading drive details is
platform-specific (REQ-NFR-PLAT-07).

## Decision
- **No OS file-change notifications are used.**
  - Every way of taking in changes is the same reconcile of whole tracked folders (ADR 0007), run
    as a lock job (ADR 0012): StartupCheck, FolderAdded, ReachableAgain, LookForNewPhotos and
    (Stretch) EditSaved.
- **A file found gone on use.** When opening, stepping to, copying or editing a photo (or showing a
  left-out image) finds its file not there, or stored only online, one small service (C-GoneFile)
  does this:
  - it probes the photo's tracked folder;
  - if the folder is reachable on its own drive, it marks that one row missing through the catalog
    writer, at once and with no lock;
  - otherwise the photo is unavailable (M-09).
- **Drive identity.**
  - When a folder is tracked, Photopher records the identity of the drive holding it.
  - On Windows this is the **volume serial number**, from `GetVolumeInformationW`, called through
    FFM. The same call gives the **volume label**, used to fill in a drive top's friendly name.
  - Drives are rows in the catalog's `drive` table (ADR 0005). Tracked folders and folders
    reference them.
- **Reachability by polling.** Every 3 seconds, C-Reachability probes each tracked folder. It is
  **reachable** only if the folder exists and the drive there has the recorded identity.
  Otherwise it is `Unreachable(NotThere)` or `Unreachable(OtherDrive)`; the second gives M-08's
  "a different drive is plugged in" wording.
  - Changes are runtime state, published through the catalog writer's change sets. No lock.
  - A change from unreachable to reachable sends a **ReachableAgain** lock job for that folder.
    Queued ReachableAgain jobs merge into one.
  - Scans probe each tracked folder before walking it, and again before marking anything missing.
    If a tracked folder goes away mid-scan, the scan leaves its rows as they are.
- **No search under other drive letters.** The drive table keeps the identity, so such a search
  could be added later without a data change.
- **No open handles are kept on any drive** between probes, so Windows' "Safely remove" is never
  blocked.

## Alternatives considered
- **Live watching with `WatchService`:**
  - removed by the owner;
  - needs event buffering during scans, debouncing, a diff before locking, overflow handling;
  - needs device notifications to release handles so drives can be ejected.
- **OS device-arrival notifications instead of polling:** quicker to notice a drive, but needs a
  Windows message window and its own thread. A 3-second poll is simple and fast enough.
- **Volume GUID path as drive identity:** also works on Windows. The serial is what the
  requirements name, and it comes from the same call as the label.
- **Disk hardware serial number:** needs WMI or administrator rights.
- **No drive identity, path only:** would take in another drive's files as the tracked folder's
  photos, against REQ-SCAN-23.

## Consequences
- Changes by other programs show only after the next check. The UX says so (S-06, UX-18).
- Two drives with the same volume serial (for example, a cloned disk) are taken as the same drive.
  This is accepted.
- Reformatting a drive gives it a new serial, so its folder stays unavailable until the user stops
  tracking it and adds it again (allowed by REQ-SCAN-23).
- The probe is a few cheap calls per tracked folder every 3 seconds. **To check in the walking
  skeleton:** whether probing keeps a sleeping external hard disk awake. If it does, the probe for
  such drives checks only that the drive letter is present and its identity, and leaves out the
  folder check until the drive is in use.
- OQ-46 (tracking the same place on another drive) fits either answer:
  - tracked folders are unique by drive plus path, so (a) "allow" needs no change;
  - (b) "don't allow" is one more add check.
- On macOS and Linux, drive identity would be the volume UUID (HLD 6.12).
