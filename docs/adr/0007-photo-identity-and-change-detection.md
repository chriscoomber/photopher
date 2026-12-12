# ADR 0007: Photo identity: location plus file, a surrogate ID, presence, and two fingerprints

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
A photo is **its location plus its file** (REQ-SCAN-31):
- the same file at another location is a new photo;
- a different file at the same location is a new photo;
- a file changed by another program stays the same photo only if its recorded date taken, camera
  make and camera model all match what was recorded before;
- a photo with no recorded date counts as a different photo whenever its file changes;
- an unchanged file is the same photo, with or without a date;
- Photopher's own "change the original" (Stretch) always keeps the photo.

A photo that is deleted, moved away or becomes stored only online is a **missing photo**
(REQ-SCAN-32, REQ-SCAN-30):
- it is hidden everywhere but keeps its albums, choices and tags, with no time limit;
- it comes back as the same photo if the same file returns.

Stopping tracking a folder forgets everything about its photos, except photos still inside another
tracked folder (REQ-SCAN-21). A tracked folder belongs to its drive (REQ-SCAN-23, ADR 0008). Each
file appears once however tracked folders overlap (REQ-SCAN-12). File dates may be used to spot
changes but never to date a photo (REQ-BROWSE-04). The startup check must be fast
(REQ-NFR-PERF-03). Keeping a photo's identity when it moves is not required, but must not be ruled
out.

## Decision
- **One row per image, with a surrogate ID.** Every supported image in a tracked folder (photo,
  left-out or ignored) is one `image_file` row with a `PhotoId` (`AUTOINCREMENT`, never reused).
  All user-made data hangs off that ID:
  - album membership;
  - the user's photo / not-a-photo choice;
  - derived data: the preview (ADR 0006) and, in the AI edition, the embedding (ADR 0015).
- **The location is unique.** A location is a folder row plus a file name key, unique together.
  - A folder row is keyed by its **drive** and its **path key** (ADR 0005, ADR 0008), so a location
    is tied to its drive.
  - Nested tracked folders on the same drive share folder and image rows.
  - The path key is computed in Kotlin. On Windows each UTF-16 unit is upper-cased with
    `Character.toUpperCase(char)` (simple case mapping, as NTFS compares names), with no Unicode
    normalisation. On case-sensitive platforms the path is used unchanged. SQLite's `NOCASE` is not
    used, because it folds only ASCII.
- **Two fingerprints, two roles.**
  - **Staleness fingerprint:** file size and modified time. "Has the file changed since we last
    looked?" Derived data records the fingerprint it was made from, and is remade when the two
    differ.
  - **Identity fingerprint:** date taken, camera make and camera model, as recorded in the photo
    and stored on the row. "Is a changed file still the same photo?"
- **The rule at a check**, for each location inside a reachable tracked folder:

  | What the check finds | Result |
  |---|---|
  | A file and no row | New photo: new row. |
  | A row and a file with the same staleness fingerprint | Same photo, not opened. A missing row becomes present again, with its albums and choice. |
  | A row and a file with a different staleness fingerprint | The file is opened and its details read. **Same photo, edited** if: the date taken is recorded both before and now and is equal, the make is equal, and the model is equal (where unrecorded equals unrecorded). Its details, preview and embedding are refreshed. Where the user made no choice, the classifier judges it again. **Any other result** means a different file: the old row is deleted (with its albums, choice, preview and embedding) and a new row is made. |
  | A row and no file, or a file stored only online | **Missing**: presence set to `MISSING`. The row, albums and choice stay. The preview and embedding are deleted, and remade if the photo comes back. |
  | Photopher's own "change the original" (Stretch) | Same photo always: fingerprint and details refreshed, derived data remade. |

- **Presence** is stored as `PRESENT` or `MISSING`, so the snapshot loaded at startup already hides
  missing photos.
  - **Unavailable** is not stored. It is a present row whose tracked folder can't be reached right
    now (ADR 0008).
  - Rows under an unreachable tracked folder are never changed by a check.
- **A row is deleted only when:**
  - a different file takes its location; or
  - its folder stops being tracked and no remaining tracked folder covers it.

  There is no time limit.
- **Missing photos are not in the library snapshot.** They are not shown, counted or searched.
- **Unchanged files are never opened** during a check. Only changed files are opened, to compare
  their identity.
- **Moves are not followed.** The surrogate ID leaves room for a later rule that re-points an
  existing row to a new location, instead of deleting it and making a new one.
- **Covered.** A tracked folder covers a row on the same drive when the row's folder path key
  equals its path key or starts with it followed by a separator (so `C:\PICS` does not cover
  `C:\PICSOLD`), and its walk reaches the row without passing through a hidden or system folder.
  A walk marks missing only rows it covers: rows of a tracked folder inside a hidden or system
  folder of this one belong to that folder's own walk, so they never flip between missing and
  present.
- **Links, junctions and cloud files and folders.** Symbolic links and junctions are not followed.
  They are told apart by reparse tag (`IO_REPARSE_TAG_SYMLINK`, `IO_REPARSE_TAG_MOUNT_POINT`, the
  only tags excluded), not by NIO's `isRegularFile` / `isOther`, because cloud files **and
  folders** (for example OneDrive) are also reparse points. A cloud-tagged file whose contents are
  on the computer is an ordinary file with an identity like any other; a cloud-tagged directory is
  walked as a directory. A directory stored only online (`FILE_ATTRIBUTE_RECALL_ON_DATA_ACCESS`)
  is never listed, even when it is the tracked folder itself (REQ-SCAN-30): its known rows become
  missing, and come back as the same photos once it is local and walked again. Every attribute
  read comes from the directory listing or uses `NOFOLLOW_LINKS`, so reading a fingerprint never
  opens a file.
- **A read that finds the file gone** (or newly stored only online) between listing and reading
  makes the row missing, not a skipped item.

## Alternatives considered
- **Identity by path (the location alone):**
  - can't tell a different file at the same location from the same file;
  - keyed choices by path, so they survived stopping tracking. This is against REQ-SCAN-21 and 31.
- **Content hash as identity:**
  - reads every file at every check;
  - makes a moved file the same photo;
  - makes an edited file a different photo.
- **OS file ID:**
  - follows moves;
  - changes when an editor saves by writing a new file and renaming it, which many do, so edits
    would look like new photos;
  - not portable.
- **Keeping previews and embeddings of missing photos:**
  - grows without limit, because missing photos have no time limit;
  - previews of hidden photos would count against the preview budget (REQ-NFR-DISK-01).
  - Remaking them when a photo returns costs one preview's time.
- **Forgetting missing photos after a time:** the owner chose no time limit.

## Consequences
- **Accepted limit (REQ-SCAN-31):** two different photos with the same recorded date taken and
  camera, one replacing the other at the same location, count as the same photo, edited.
- A program that rewrites a file but keeps its size and modified time is not noticed.
- **Catalog growth.** Each missing photo keeps its row, at about 0.5 KB with indexes and album
  links. For example, 10,000 missing photos add about 5 MB to the catalog and its backup. Stopping
  tracking the folder reclaims it.
- Renaming or moving a folder inside a tracked folder makes its photos new photos at the new place.
  The old ones become missing, and come back if the folder is put back.
- The UI holds photo IDs across locks and prunes the ones that went (removed, replaced or missing).
