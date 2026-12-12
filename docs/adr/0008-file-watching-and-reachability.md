# ADR 0008: No file watching; changes taken in by full checks; reachability by polling with drive identity

- **Status:** Accepted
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
  - Drives are rows in the catalog's `drive` table (ADR 0005), with the identity and the last seen
    label (recorded on add, refreshed whenever the drive is seen), so the Folders screen can name
    a folder's drive while it is unplugged. Tracked folders and folders reference them.
- **Reachability by polling.** Every 3 seconds, C-Reachability probes each tracked folder. It is
  **reachable** only if the folder exists and the drive there has the recorded identity.
  Otherwise it is **unreachable**, whatever the reason: the UX has one "can't be reached" wording
  (REQ-SCAN-23, M-08), so the state has only these two values.
  - Changes are runtime state, not stored. C-Reachability publishes them as a state flow, which
    C-Library takes as a second input beside the catalog's change sets. No lock.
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
- **Volume GUID path as drive identity:** also works on Windows, but it is assigned by each
  computer's mount manager, so its meaning is tied to this computer's records and it has no
  portable counterpart. The volume serial is chosen on its own merits:
  - it is written into the file system when the drive is formatted, so it travels with the drive
    between computers and letters, and changes on reformatting, which REQ-SCAN-23 allows;
  - it is readable without administrator rights, from the same documented call that gives the
    label, so one call serves both needs;
  - every file system Windows mounts for a user's drives (NTFS, exFAT, FAT32) has one;
  - its one weakness, cloned drives sharing a serial, is rare and accepted below.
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
- The same place on a different drive can be a separate tracked folder (REQ-SCAN-01, 23).
  Tracked folders are unique by drive plus path, so this needs no extra rule.
- On macOS and Linux, drive identity would be the volume UUID (HLD 6.12).
