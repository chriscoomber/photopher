# Photopher: feature slices (Step 4)

> **What this document is.** The order in which Photopher is built, as vertical slices. Each
> slice gives the user (or, for F00 and F01, the owner) something they can see or use, and cuts
> through UI, services and storage. It is built from `docs/01-requirements.md`, `docs/02-ux/`
> (with `visual/`), `docs/changes.md` (CHG-01: no CI; CHG-02: performance checked on the owner's
> development machine limited to 2 cores) and `docs/03-hld.md`, with the ADRs it cites.
>
> **Two levels.** Section 2 lists **every** feature on one line, and section 3 maps every
> requirement to the features that deliver it. Section 5 holds the detailed sections: the first
> batch, F00 (walking skeleton), F01 (performance baseline) and F02 to F04 (built and merged), and
> **this batch, F05 and F06**. Later batches are detailed two or three at a time, just before they
> are built, using what the built ones showed (`docs/process.md` §5). The one-line list may be
> re-planned then.
>
> **Who reads a section.** From F03 on there are no LLDs: one feature builder builds each feature
> from its section, the HLD sections it needs and the UX items it cites (`docs/process.md` §1). The
> F00 to F02 sections still say "for the LLD" in places; that is history.
>
> **IDs.** Features are `Fnn`. Everything else is cited by its own ID: `REQ-…`, `CHG-…`, `UX-nn`,
> `S-nn`, `D-nn`, `M-nn`, `T-nn`, `V-…`, `C-…`, ADRs. No new kind of ID is introduced. Deferred
> questions are numbered within their feature ("F00 deferred question 2").
>
> **"Partial" (p).** A feature that delivers only part of a requirement or UX item marks it (p),
> in its row and in its detailed section alike, and says which part. The rest is delivered by the
> features named in the coverage table.

## Contents

1. How the slices are cut
2. Feature list
3. Requirement coverage
4. Rules every feature follows
5. Detailed features: F00 to F04 (built); F05, F06 (this batch)

---

## 1. How the slices are cut

- **Skeleton first, then real numbers.** F00 proves the toolchain on the development machine
  (window, databases, metadata, decoding including HEIC, both installers with their build
  checks). F01 measures real timings for 10,000 photos in both editions before anything relies on
  the HLD's estimates (`docs/process.md` §5). There is no CI (CHG-01).
- **The core journey next.** F02 to F04 follow the owner's mum through her first use: tick the
  suggested folders, wait while they are looked through, see her folders, go into them, open a
  photo and copy it into an email. Each step is one slice.
- **Then keeping the library right** (startup check, F05), **adding folders** (F06), the other
  ways of showing photos (F07), **leaving out non-photos** (F08, F09), **albums and selecting**
  (F10 to F12) and **full window mode** (F13): the rest of what the user does every day.
- **Then the less common paths**: the Folders screen and stopping a folder, looking for new
  photos, gone files, skipped items, unreachable and swapped drives, files kept only online,
  larger text and high contrast, and Photopher's own failures and repair (F14 to F24).
- **Should and Stretch last**, each its own low-priority feature: country (Should), seeing
  ignored images again, RAW, video, editing, AI, 50,000 photos and macOS/Linux.
- **Small slices.** A slice is meant to be reviewable in one sitting. Where a UX flow is large, it
  is split by variation, and each part names the feature that finishes it.
- **Interim behaviour is stated, never hidden.** Where an early slice can't yet do what a later
  slice adds (for example, a photo whose file has gone before F17), the early slice says what the
  user sees in the meantime. Nothing ships to users until the Musts are complete.

---

## 2. Feature list

Priority follows the requirements' meaning (section 1.6 of `01-requirements.md`). "Depends on"
lists only direct dependencies.

| ID | Name | Goal | Requirements | Depends on | Priority |
|---|---|---|---|---|---|
| **F00** | Walking skeleton | The owner installs either edition and sees a window with a JPEG and a HEIC preview and their details. | REQ-NFR-PLAT-01 (p), 03 (p), 04, 05 (p), 07 (p); REQ-NFR-OFF-01 (p), 02 (p); REQ-NFR-DISK-02; REQ-SCAN-06 (p); REQ-BROWSE-01 (p), 04 (p); REQ-AI-01 (p, Stretch part) | — | Must |
| **F01** | Performance baseline | The owner has real timings for 10,000 generated JPEG and HEIC photos (first scan, startup rescan, previews) in both editions, and the preview quality is fixed. | REQ-NFR-PERF-01 (p), 02 (p), 03 (p) (measured); REQ-NFR-DISK-01 (p); REQ-NFR-PLAT-07 (p) | F00 | Must |
| **F02** | First run: find the photos in the suggested folders | She ticks the folders Photopher suggests, sees it working, and then sees a tile for each folder with her photos. Includes the owner's first HEIC timing. | REQ-SCAN-01 (p), 02, 04 (p), 05 (p), 06, 11 (p), 13, 16, 17, 26 (p), 29 (p), 30 (p), 33 (p); REQ-BROWSE-01 (p), 04 (p); REQ-GROUP-01 (p), 04 (p); REQ-SETTINGS-02 (p); REQ-NFR-PERF-01 (p); REQ-NFR-DISK-01 (p); REQ-NFR-USE-01 (p), 02 (p), 03 (p), 06 (p), 07 (p), 08 (p), 09 (p), 10, 12 (p); REQ-NFR-SAFE-01 (p), 02 (p); REQ-NFR-PLAT-07 (p) | F01 | Must |
| **F03** | Browse by folder | She goes into her folders and back out, and sees the photos in each as previews. | REQ-GROUP-01 (p), 02 (p), 04 (p), 05, 09 (p), 11, 13; REQ-BROWSE-01 (p), 05 (p); REQ-SCAN-05 (p), 27 (p), 33 (p); REQ-NFR-PERF-02 (p); REQ-NFR-USE-02 (p) | F02 | Must |
| **F04** | Look at a photo large and copy it | She opens a photo large, steps through its folder, sees its details, and copies it to paste into an email. | REQ-BROWSE-02 (p), 04 (p), 06 (p), 07; REQ-SHARE-01 (p); REQ-SCAN-09 (p), 11 (p); REQ-NFR-PERF-02 (p); REQ-NFR-USE-02 (p), 12 (p) | F03 | Must |
| **F05** | Startup check | Photos added, changed or deleted while Photopher was closed are taken in each time it starts, and opening it twice never gives two windows. | REQ-SCAN-08, 10 (p), 18, 26 (p), 30 (p), 31 (p), 32 (p); REQ-ALBUM-06 (p); REQ-NFR-PERF-03 (p); REQ-NFR-USE-06 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F02 | Must |
| **F06** | Add a folder at any time | She adds another folder from My photos or the Welcome screen, names it, and its photos appear. (M-19's "only left-out images" wording and **Check them** can't occur until F08 adds the filter; F08 adds them. Picking the top of a drive adds nothing until F20 adds D-07.) | REQ-SCAN-01 (p), 03, 12 (p), 26 (p), 27 (p), 29 (p), 33 (p); REQ-GROUP-04 (p); REQ-NFR-PERF-03 (p); REQ-NFR-USE-02 (p), 06 (p); REQ-NFR-SAFE-01 (p), 02 (p); REQ-NFR-PLAT-05 (p), 07 (p) | F03, F05 | Must |
| F07 | Show by date taken and camera | She switches between Folder, Date taken and Camera, and the choice is remembered. (M-19's **Show them** switching Show by to Folder comes here.) | REQ-BROWSE-03 (p), 04 (p), 05 (p); REQ-GROUP-02 (p), 03, 06, 07, 09 (p); REQ-SETTINGS-02 (p); REQ-NFR-USE-02 (p) | F04 | Must |
| F08 | Leave out images that aren't photos | Icons and screenshots no longer clutter her photos; the side bar says how many were left out, and she can look at them. | REQ-SCAN-07, 20 (p), 31 (p); REQ-GROUP-04 (p) | F03 | Must |
| F09 | Check the images left out | She marks a left-out image as a photo, or not a photo, one at a time or a whole folder, and can undo. | REQ-SCAN-20 (p), 25, 31 (p) | F08 | Must |
| F10 | Make albums and add a photo | She makes an album, adds the photo she is looking at, and looks inside her albums. | REQ-ALBUM-01, 02, 03, 05, 06 (p); REQ-BROWSE-06 (p); REQ-NFR-USE-02 (p) | F04 | Must |
| F11 | Take photos out of albums, rename and delete albums | She tidies her albums without any risk to her photos. | REQ-ALBUM-04, 09, 10 | F10 | Must |
| F12 | Select several photos and add them to an album | She selects photos across groups and albums and adds them all to an album at once. | REQ-ALBUM-07, 08, 11; REQ-SCAN-26 (p); REQ-NFR-USE-02 (p) | F07, F10 | Must |
| F13 | Full window mode | She looks at photos filling the window, steps with the arrow keys, and is told how it works. | REQ-BROWSE-10 (p), 11, 12, 13; REQ-SETTINGS-02 (p), 04 | F04 | Must |
| F14 | The Folders screen and changing a folder's name | She sees the folders Photopher looks in, with their photo counts, and can change how Photopher names them. | REQ-SCAN-01 (p), 33 (p) | F06 | Must |
| F15 | Stop using a folder | She stops using a folder, warned first about albums and choices she would lose. | REQ-SCAN-12 (p), 21, 27 (p) | F09, F10, F14 | Must |
| F16 | Look for new photos | She presses **Look for new photos** after copying photos in, and is told what was found; what she was doing survives. | REQ-SCAN-09 (p), 10 (p), 26 (p); REQ-BROWSE-02 (p); REQ-NFR-PERF-03 (p) | F05, F12 | Must |
| F17 | A photo's file has gone | A photo deleted by another program since Photopher last looked disappears with a plain explanation when she tries to use it. | REQ-SCAN-09 (p), 26 (p), 32 (p) | F16 | Must |
| F18 | Files and folders that couldn't be read | She is told, in plain words, when something couldn't be read, and can see what. | REQ-SCAN-11 (p), 19 | F05, F14 | Must |
| F19 | Folders that can't be reached | Photos on an unplugged drive stay, faded, and come back by themselves when it is plugged in; another drive in its place is never mistaken for it. | REQ-SCAN-09 (p), 23 (p), 26 (p); REQ-GROUP-04 (p); REQ-ALBUM-06 (p); REQ-NFR-PLAT-07 (p) | F14, F16 | Must |
| F20 | Whole drives and the same place on another drive | She can add a whole drive after a warning, and two drives with the same folder are told apart. | REQ-SCAN-01 (p), 04 (p), 23 (p), 24, 33 (p) | F19 | Must |
| F21 | Files kept only online | Photos kept only online are never downloaded or shown, and the Folders screen says so in one plain line. | REQ-SCAN-01 (p), 30 (p), 32 (p) | F14, F17 | Must |
| F22 | Larger text and high contrast | She makes the text larger or the colours stronger, and Photopher follows her computer's own settings. **Owner check carried from F03:** with Windows high contrast on, a folder tile's hover text is a white box with black words and a black outline (style guide 7.13). | REQ-NFR-USE-07 (p), 08 (p), 11; REQ-SETTINGS-02 (p) | F13 | Must |
| F23 | When Photopher itself goes wrong | A full disk, a stopped scan or a crash is explained in plain words, and nothing of hers is affected. | REQ-NFR-REL-01; REQ-NFR-USE-03 (p) | F16 | Must |
| F24 | Backup and automatic repair | If Photopher's own information is damaged, it repairs itself from a backup, or starts again safely. | REQ-NFR-REL-02 | F23 | Must |
| F25 | Show by country | She groups photos by the country they were taken in. | REQ-GROUP-08; REQ-BROWSE-03 (p); REQ-NFR-OFF-02 (p) | F07 | Should |
| F26 | See images she said are not photos | She finds an image she wrongly said is not a photo and marks it as a photo after all. | REQ-SCAN-28 | F09 | Stretch |
| F27 | RAW camera files | Her Canon, Nikon and Sony RAW files appear as photos. | REQ-SCAN-14 | F04 | Stretch |
| F28 | Videos | Her MP4 videos appear among her photos, marked as videos, and she can play and copy them. | REQ-SCAN-15; REQ-BROWSE-08, 09, 10 (p); REQ-SHARE-01 (p) | F13 | Stretch |
| F29 | Edit: turn, crop and save a copy | She turns or crops a photo and saves the result as a copy, which appears in **Photopher copies** and in the original's albums. | REQ-EDIT-01, 02, 03, 04, 06; REQ-SHARE-03, 05, 06; REQ-GROUP-12; REQ-SCAN-09 (p) | F10, F16 | Stretch |
| F30 | Change the original | She applies an edit to her original after confirming, safely even if interrupted. | REQ-EDIT-05; REQ-NFR-USE-05; REQ-NFR-SAFE-03 | F29 | Stretch |
| F31 | AI edition: work out what is in each photo | In the AI edition, each photo's contents are worked out during the scan, offline. | REQ-AI-01 (p), 02, 03; REQ-NFR-OFF-02 (p) | F05 | Stretch |
| F32 | AI edition: search by what is in photos | She types "cat" and sees her photos of cats. | REQ-AI-04, 05; REQ-BROWSE-06 (p) | F12, F31 | Stretch |
| F33 | A library of 50,000 photos | Photopher stays quick with 50,000 photos. | REQ-NFR-PERF-04, 05 | F24 | Stretch |
| F34 | macOS and Linux | Photopher builds, passes its tests and installs on macOS and Linux. **Cannot be built or tested with the project's current equipment** (REQ-NFR-PLAT-06 note). | REQ-NFR-PLAT-06, 08, 10 | F24 | Stretch |

---

## 3. Requirement coverage

Every current requirement in `01-requirements.md`, as amended by `changes.md`, with the features
that deliver it. Where several features share one, the last listed completes it. **No current
requirement is left without a feature.** Flagged:
- REQ-NFR-PLAT-02 and 09 are **retired by CHG-01** (no CI) and map to nothing.
- REQ-NFR-PLAT-06, 08 and 10 map to F34, which **cannot be built or tested with the current
  equipment**.
- REQ-AI-01 (Stretch) is **partly delivered inside a Must feature**, F00 (the two editions and
  their contents), because the walking skeleton builds both installers; F31 completes it.

| Requirement | Priority | Features |
|---|---|---|
| REQ-SCAN-01 | Must | F02 (suggested folders), F06 (added folders, naming), F14 (the list), F20 (same place on another drive), F21 (online-only line) |
| REQ-SCAN-02 | Must | F02 |
| REQ-SCAN-03 | Must | F06 |
| REQ-SCAN-04 | Must | F02 (no whole-drive option), F20 (user-picked drive top) |
| REQ-SCAN-05 | Must | F02 (found at any depth), F03 (browsed) |
| REQ-SCAN-06 | Must | F00 (decoding), F02 |
| REQ-SCAN-07 | Must | F08 |
| REQ-SCAN-08 | Must | F05 |
| REQ-SCAN-09 | Must | F04 (changed file opens as it is), F16 (looking for new photos), F17 (gone file), F19 (reachable again), F29 (own changes, Stretch part) |
| REQ-SCAN-10 | Must | F05, F16 |
| REQ-SCAN-11 | Must | F02 (scan carries on), F04 (damaged photo in the view), F18 |
| REQ-SCAN-12 | Must | F06, F15 |
| REQ-SCAN-13 | Must | F02 |
| REQ-SCAN-14 | Stretch | F27 |
| REQ-SCAN-15 | Stretch | F28 |
| REQ-SCAN-16 | Must | F02 |
| REQ-SCAN-17 | Must | F02 |
| REQ-SCAN-18 | Must | F05 |
| REQ-SCAN-19 | Must | F18 |
| REQ-SCAN-20 | Must | F08, F09 |
| REQ-SCAN-21 | Must | F15 |
| REQ-SCAN-23 | Must | F19, F20 |
| REQ-SCAN-24 | Must | F20 |
| REQ-SCAN-25 | Must | F09 |
| REQ-SCAN-26 | Must | F02 (first scan lock), F05 (startup check lock), F06 (folder-added lock), F12 (selection survives), F16 (after-lock rules), F17 (without a lock), F19 (frozen dialogs, plug-in check) |
| REQ-SCAN-27 | Must | F03, F06, F15 |
| REQ-SCAN-28 | Stretch | F26 |
| REQ-SCAN-29 | Must | F02, F06 |
| REQ-SCAN-30 | Must | F02 (never opened or listed), F05 (a known photo that became stored only online goes missing and comes back), F21 |
| REQ-SCAN-31 | Must | F05 (the identity rule at every check), F08 (a changed image with no choice judged afresh), F09 (choices follow identity) |
| REQ-SCAN-32 | Must | F05, F17, F21 |
| REQ-SCAN-33 | Must | F02, F03, F06, F14, F20 |
| REQ-BROWSE-01 | Must | F00, F02, F03 |
| REQ-BROWSE-02 | Must | F04, F16 (removed after a lock) |
| REQ-BROWSE-03 | Must | F07, F25 (country choice) |
| REQ-BROWSE-04 | Must | F00, F02, F04 (details in the photo view), F07 |
| REQ-BROWSE-05 | Must | F03, F07 |
| REQ-BROWSE-06 | Must | F04, F10 (album sets), F32 (search results, Stretch part) |
| REQ-BROWSE-07 | Must | F04 |
| REQ-BROWSE-08 | Stretch | F28 |
| REQ-BROWSE-09 | Stretch | F28 |
| REQ-BROWSE-10 | Must | F13, F28 (video part, Stretch) |
| REQ-BROWSE-11 | Must | F13 |
| REQ-BROWSE-12 | Must | F13 |
| REQ-BROWSE-13 | Must | F13 |
| REQ-GROUP-01 | Must | F02, F03 |
| REQ-GROUP-02 | Must | F03, F07 |
| REQ-GROUP-03 | Must | F07 |
| REQ-GROUP-04 | Must | F02, F03, F06 (nested tracked folders), F08 (left-out images), F19 (unreachable folders) |
| REQ-GROUP-05 | Must | F03 |
| REQ-GROUP-06 | Must | F07 |
| REQ-GROUP-07 | Must | F07 |
| REQ-GROUP-08 | Should | F25 |
| REQ-GROUP-09 | Must | F03, F07 |
| REQ-GROUP-11 | Must | F03 |
| REQ-GROUP-12 | Stretch | F29 |
| REQ-GROUP-13 | Should | F03 |
| REQ-ALBUM-01 | Must | F10 |
| REQ-ALBUM-02 | Must | F10 |
| REQ-ALBUM-03 | Must | F10 |
| REQ-ALBUM-04 | Must | F11 |
| REQ-ALBUM-05 | Must | F10 |
| REQ-ALBUM-06 | Must | F05 (missing rows keep memberships), F10, F19 (unavailable stay shown) |
| REQ-ALBUM-07 | Must | F12 |
| REQ-ALBUM-08 | Must | F12 |
| REQ-ALBUM-09 | Must | F11 |
| REQ-ALBUM-10 | Must | F11 |
| REQ-ALBUM-11 | Must | F12 |
| REQ-SHARE-01 | Must | F04, F28 (video part, Stretch) |
| REQ-SHARE-03 | Stretch | F29 |
| REQ-SHARE-05 | Stretch | F29 |
| REQ-SHARE-06 | Stretch | F29 |
| REQ-EDIT-01 | Stretch | F29 |
| REQ-EDIT-02 | Stretch | F29 |
| REQ-EDIT-03 | Stretch | F29 |
| REQ-EDIT-04 | Stretch | F29 |
| REQ-EDIT-05 | Stretch | F30 |
| REQ-EDIT-06 | Stretch | F29 |
| REQ-AI-01 | Stretch | F00 (two editions; the standard one has no AI parts; **Stretch part inside a Must feature**), F31 |
| REQ-AI-02 | Stretch | F31 |
| REQ-AI-03 | Stretch | F31 |
| REQ-AI-04 | Stretch | F32 |
| REQ-AI-05 | Stretch | F32 |
| REQ-SETTINGS-02 | Must | F02 (tracked folders and names), F07 (Show by), F13 ("don't show again"), F22 (text size, high contrast) |
| REQ-SETTINGS-04 | Must | F13 |
| REQ-NFR-PERF-01 | Must | F01 (measured), F02 (first scan) |
| REQ-NFR-PERF-02 | Must | F01 (measured), F03 (browsing, previews), F04 (photo open) |
| REQ-NFR-PERF-03 | Must | F01 (measured), F05 (startup check, warm file cache), F06 (owner's cold-cache startup check on the generated library), F16 (look for new photos) |
| REQ-NFR-PERF-04 | Stretch | F33 |
| REQ-NFR-PERF-05 | Stretch | F33 |
| REQ-NFR-DISK-01 | Must | F01 (quality fixed so `perfReport`'s average stored preview is at most 19 KB), F02 |
| REQ-NFR-DISK-02 | Must | F00 |
| REQ-NFR-OFF-01 | Must | F00 (source rule), every feature (section 4) |
| REQ-NFR-OFF-02 | Must | F00, F25 (country data), F31 (model) |
| REQ-NFR-PLAT-01 | Must | F00, every feature |
| REQ-NFR-PLAT-02 | — | **Retired by CHG-01** (no CI) |
| REQ-NFR-PLAT-03 | Must | F00, every feature (the installer still builds) |
| REQ-NFR-PLAT-04 | Must | F00 |
| REQ-NFR-PLAT-05 | Must | F00, every feature adding a dependency (section 4) |
| REQ-NFR-PLAT-06 | Stretch | F34 (**cannot be built or tested with current equipment**) |
| REQ-NFR-PLAT-07 | Must | F00 (modules, ports), F01 (listing behind its port), F02, F19, every feature with a platform part |
| REQ-NFR-PLAT-08 | Stretch | F34 (**cannot be built or tested with current equipment**) |
| REQ-NFR-PLAT-09 | — | **Retired by CHG-01** (no CI) |
| REQ-NFR-PLAT-10 | Stretch | F34 (**cannot be built or tested with current equipment**) |
| REQ-NFR-USE-01 | Must | F02, every UI feature |
| REQ-NFR-USE-02 | Must | F02, F03, F04, F06, F07, F10, F12 (one task each) |
| REQ-NFR-USE-03 | Must | F02 (scanning creates and changes nothing), F23 |
| REQ-NFR-USE-04 | Must | Every UI feature (section 4: trade-offs recorded) |
| REQ-NFR-USE-05 | Must (once EDIT exists) | F30 |
| REQ-NFR-USE-06 | Must | F02, then each feature that adds a kind of lock brings its heading (section 4 rule 10) |
| REQ-NFR-USE-07 | Must | F02 (tokens; every layout checked with larger text), F22 |
| REQ-NFR-USE-08 | Must | F02 (tokens; every layout checked in high contrast), F22 |
| REQ-NFR-USE-09 | Must | F02, every UI feature |
| REQ-NFR-USE-10 | Must | F02 |
| REQ-NFR-USE-11 | Must | F22 |
| REQ-NFR-USE-12 | Must | F02, F04 (narrow photo view), every UI feature |
| REQ-NFR-SAFE-01 | Must | F02 (hash test), every feature |
| REQ-NFR-SAFE-02 | Must | F02, every feature |
| REQ-NFR-SAFE-03 | Stretch | F30 |
| REQ-NFR-REL-01 | Must | F23 |
| REQ-NFR-REL-02 | Must | F24 |

---

## 4. Rules every feature follows

These apply to every feature, so they are not repeated in each section.

1. **Tests run on the development machine.** There is no CI (CHG-01). Every class with logic has
   unit tests; the levels in HLD 7.1 to 7.3 apply as each component arrives. A feature is ready
   for review when its build, all automated tests and the build checks pass on the development
   machine (Windows 11).
2. **Layout fit.** Every UI feature adds UI tests for its UX items, including layout fit at
   1024 × 640 in all four appearance combinations (normal and larger text, normal and high
   contrast), from F02 onwards (REQ-NFR-USE-07, 08, 12; V-D29).
3. **Originals are sacred.** The before-and-after hash test (HLD 7.2, "Safety of originals"),
   introduced in F02, is extended by every feature that touches user files to cover its own
   actions (REQ-NFR-SAFE-01, 02, REQ-NFR-DISK-02).
4. **Offline.** No networking, enforced by the source-rule test from F00 (REQ-NFR-OFF-01).
5. **Words.** Every user-facing string is in C-Strings' resources and follows ux.md section 7
   (REQ-NFR-USE-01, 09, 10). Exact strings come from `docs/02-ux/`: the feature builder takes them
   from the UX items its section cites, with the `CHG-…` entries that touch them.
6. **New dependencies** need an ADR and a licence on ADR 0003's list; C-Licences checks it
   (REQ-NFR-PLAT-05).
7. **Platform-specific code** stays behind a `platform` port with a portable stub
   (REQ-NFR-PLAT-07).
8. **Disk full is a value from the start.** Every catalog or settings write returns its
   `SaveResult` (HLD 6.1) from the feature that adds it. Until F23, a `DiskFull` result leaves
   things unchanged and is logged; F23 connects every such result to M-25 / M-26 / M-27.
9. **Clarity over polish.** The feature builder lists, in its report, any clarity-versus-polish
   trade-off it makes, for the owner (REQ-NFR-USE-04).
10. **Each lock kind brings its own heading** (ux.md section 6) and its own after-lock notices,
    in the feature that adds the lock.
11. **Side bar entries appear with their feature.** The side bar shows only entries that work:
    **My photos** (F02), the albums list and **New album** (F10), **12 images left out** (F08),
    **Folders** (F14), **Settings** (F13), **Look for new photos** (F16). Their order and place
    are always those of ux.md section 2 and V-D47, so nothing moves when a later entry arrives.

---

## 5. Detailed features

F00 to F04 are built and merged; their sections are kept as built. F05 and F06 are this batch.

### F00 Walking skeleton

**Goal.** The owner can install either edition from its installer and see a window showing a
JPEG preview and a HEIC preview, each with its date taken and camera.

**Scope: in.**
- **Gradle build** with the module layout of HLD 2.1 (`core`, `services`, `data`, `media`,
  `platform`, `ui`, `ai`, `app-shared`, `app-standard`, `app-ai`, `tools:perf-dataset`). Modules
  with nothing in them yet may be empty. The standard edition's module graph has no `ai`
  (ADR 0004).
- **JDK 25** as build and bundled runtime, FFM enabled (ADR 0010).
- **A window**, titled from C-Strings' resources, opened by C-Root in `app-shared` and launched by
  each edition's `main`.
- **App data** in `%LOCALAPPDATA%\Photopher\` (C-AppDirs, ADR 0005).
- **Databases**: `catalog.db` and `previews.db` created through SQLDelight with sqlite-jdbc, with
  the catalog tables of HLD 3.2 that the skeleton and F01 need (`DRIVE`, `TRACKED_FOLDER`,
  `FOLDER`, `IMAGE_FILE`) and the preview table (C-ThumbStore, ADR 0006). Other tables arrive with
  their features.
- **Reading one photo's details**: C-Metadata reads date taken, camera make and model, and
  orientation from bytes, never using file dates.
- **Making and showing a preview**: C-Decoder (Skia for JPEG, PNG and WebP; C-Heif for HEIC via
  bundled decode-only libheif and libde265 through FFM, ADR 0009), C-ThumbMaker (240 × 240
  centre-cropped JPEG, the right way up, at HLD 6.6's starting quality until F01 fixes it), stored
  in `previews.db`, read back and shown.
- **The skeleton window's content**: two sample photos bundled with the app (one JPEG, one HEIC;
  at least one of them rotated by its own recorded orientation). On start the app reads their
  details from their bytes, writes a catalog row each, makes and stores their previews, then shows
  each preview read back from `previews.db` with its date taken and camera read back from
  `catalog.db`. This screen is temporary: it is not a UX screen, and F02 replaces it.
- **AI edition packaging**: `app-ai` bundles ONNX Runtime and the CLIP image encoder (ADR 0015),
  unused until F01's timing harness. No AI feature is visible.
- **Installers**: one `.msi` per edition, each with its own upgrade code, bundling the runtime and
  every native library in the install folder's `natives\`, so nothing is unpacked to `%TEMP%` at
  run time (HLD 6.12, ADR 0016). Built by a Gradle task on the development machine. Unsigned
  (ADR 0016).
- **Build checks** (C-Licences): the licence report, failing on a licence outside ADR 0003; the
  exact native file set; the standard edition contains no ONNX Runtime and no model file; the
  project's own `LICENSE` is MIT.
- **Source-rule tests** (HLD 7.2, "Source rules"), first two: no `java.net` networking types in
  first-party code; no requirement, UX or feature IDs in code or test names. (The file-opening
  rule comes with C-Files in F01; the theme rules with the theme in F02.)

**Scope: out.** Timings, the dataset generator, C-Files and the preview quality (F01). Every UX
screen, dialog and message, the theme and kit (F02 onwards). Tracking folders, the scan lock,
classification, identity and presence, reachability, the library snapshot and grouping (F02
onwards). Settings, logging, backup and repair, single instance (later features). Any AI feature
the user can see (F31, F32). CI (CHG-01).

**Requirements covered.**
- REQ-NFR-PLAT-01 (p: runs on Windows 11), 03 (p: an installer per edition that needs no other
  software; the real app comes with later features), 04, 05 (p: the licence check; each later
  dependency is checked as it arrives), 07 (p: modules and ports in place).
- REQ-NFR-OFF-01 (p: source rule, no network code), REQ-NFR-OFF-02 (p: everything bundled in the
  installer).
- REQ-NFR-DISK-02 (app data outside any user folder).
- REQ-SCAN-06 (p: all four formats decode, whatever the extension's case).
- REQ-BROWSE-01 (p: previews the right way up), REQ-BROWSE-04 (p: details only from the photo).
- REQ-AI-01 (p, Stretch part: two editions; the standard one contains no AI model or runtime).

**UX items covered.** None. The skeleton window is temporary and not a UX screen.

**Components touched.** C-Root (p), C-Build, C-Licences, C-AppDirs, C-CatalogDb (p),
C-ThumbStore (p), C-Domain (p), C-Metadata, C-Decoder, C-Heif, C-ThumbMaker, C-Strings (p).

**Acceptance criteria.**
1. On Windows 11, a clean checkout builds both editions with one Gradle command. The standard
   edition's runtime classpath contains no `ai` module, ONNX Runtime or model file.
2. Each edition, started from Gradle, opens a window titled "Photopher" showing the two sample
   previews, each the right way up, with its date taken and camera make and model. The values
   shown are read back from `catalog.db` and the previews from `previews.db`, both in
   `%LOCALAPPDATA%\Photopher\`.
3. A Gradle task builds one `.msi` per edition on the development machine.
4. **Owner check:** each `.msi` installs, starts (showing the window in criterion 2) and
   uninstalls on a clean Windows 11 standard user account with no other software installed. The
   installers are unsigned, so Windows shows its SmartScreen warning; that is accepted for now
   (ADR 0016).
5. **Owner check:** while the installed app runs, nothing is unpacked to `%TEMP%` (Process
   Monitor): sqlite-jdbc, libheif, libde265, Skiko and (AI edition) ONNX Runtime load from the
   install folder.
6. Integration tests decode one fixture of each of JPEG, PNG, WebP and HEIC (upper- and
   lower-case extensions), all 8 EXIF orientations, and HEIC with rotation in its container
   (applied once). Damaged fixtures give a `Damaged` result, not an exception. A photo with no
   recorded date reads as "no date", whatever its file dates.
7. The licence check lists every bundled part with its licence and fails the build on one outside
   ADR 0003; the native file set check fails on any missing or extra native file; the edition
   check fails if the standard edition contains AI parts.
8. The source-rule tests fail on a `java.net` socket, URL connection or HTTP client type in
   first-party code, and on a requirement, UX or feature ID in code or a test name.
9. The build, all automated tests and all build checks pass on the development machine.

**Depends on.** Nothing.

**Priority.** Must.

**Deferred questions** (for the F00 LLD).
1. **The sample photos and the HEIC template.** The skeleton needs one JPEG and one HEIC sample
   (and the fixtures of HLD 7.4). The owner provides no photos, so they must be made or found
   under a licence on ADR 0003's list. Where do they come from? The committed HEIC template the
   generator copies (HLD 7.4, F01) is one possible source for the skeleton's HEIC sample too.
2. **Schema before the first release.** HLD 7.2 tests every migration from every earlier schema.
   May the schema instead be reset, rather than migrated, until the first release, since F00 to
   the Musts will keep adding to it?

---

### F01 Performance baseline

**Goal.** The owner sees real timings for a 10,000-photo library (first scan, startup rescan,
previews) in both editions, measured with the code the app will use, and the preview quality is
fixed within the disk budget.

**Scope: in.**
- **The performance dataset generator** (C-PerfData): `generatePerfLibrary --count 10000 --target
  <dir> --seed n`, with the folder tree and mix of HLD 7.4, including HEIC (copies of one committed
  phone-sized HEIC template, each with its Exif date, make and model patched in place, so every file
  is unique and decodes at real cost), and `--mutate`. Everything it makes is generated when a
  run needs it, in a folder outside the repository, and is never committed; only the generator and
  its one HEIC template file are committed.
- **C-Files, the listing and guarded reads**: the directory listing with per-entry size, modified
  time and hidden, system and reparse attributes from the listing's own data (on Windows
  `FindFirstFileExW` / `FindNextFileW` via FFM, HLD 2.3), behind `FileSystemPort`, with a portable
  stub; reads through C-Files only. The full guard (allowed places, online-only) comes in F02.
- **The scan pipeline**, as the first part of C-Scanner: walker → processors → single writer,
  joined by bounded queues, with 8 IO and 3 CPU workers and batched catalog transactions
  (HLD 5). It adds new files and updates changed ones in place, skipping unchanged files by
  fingerprint, and applies no rules (no classification, identity, presence, hidden or system
  skipping, or guards). F02 completes C-Scanner on top of it; nothing in it is
  thrown away.
- **The timing harness** (C-PerfReport in `tools:perf-report`, run on demand through each
  edition's `perfReport` task), using the same
  listing, metadata, decoding and preview code and the scan pipeline the app will use. On the
  generated 10,000-photo library, in
  each edition, it measures:
  - **first scan**: walk, read details, make previews (and, in the AI edition, the CLIP image
    embedding through C-ClipModel and ONNX Runtime), write the catalog; wall time, average per
    photo, and peak heap;
  - **startup rescan**: walk and comparison (fingerprint, and a preview made for it) with no changes, and again after `--mutate`
    with a small share of changes (changed files opened once);
  - **previews**: time to load one screenful of previews from `previews.db`, cold and warm, and
    the average stored preview size (the disk budget check, HLD 7.2);
  - **photo open**: decode of a JPEG and a HEIC at a typical view size;
  - **startup safety work**: SQLite `quick_check` and `VACUUM INTO` on the resulting catalog
    (HLD 4.1, 6.2);
  - **scaled decoding**: whether Skiko exposes libjpeg-turbo's scaled decoding, and the difference
    it makes (HLD 6.5).

  JPEG and HEIC are reported separately as well as together, so each format's per-photo cost can
  be compared with its HLD 6.5 estimate. Each number is printed beside the HLD 6.5 target or
  estimate it checks, with plain words where a target looks at risk.
- **The preview JPEG quality is fixed** at the highest value for which `perfReport` reports an
  average stored preview of at most 19 KB (HLD 6.6, 7.2) on the generated library's pictures,
  which have photo-like texture (HLD 7.4). This is checked once, here; it is not an automated
  test.
- **Source-rule test**: no file opening outside C-Files.

**Scope: out.**
- Everything the user sees, tracking, the scan lock, classification, identity, presence and
  reachability (F02 onwards). The 50,000-photo run (F33). CI (CHG-01).

**Requirements covered.**
- REQ-NFR-PERF-01 (p), 02 (p), 03 (p): measured only, for JPEG and HEIC; real numbers for the
  owner, not yet met by the app.
- REQ-NFR-DISK-01 (p: fixed preview size and quality, checked against the budget by
  `perfReport`).
- REQ-NFR-PLAT-07 (p: the listing behind `FileSystemPort`, with a portable stub).

**UX items covered.** None.

**Components touched.** C-PerfData, C-PerfReport, C-Files (p), C-Scanner (p: the pipeline),
C-Metadata, C-Decoder, C-Heif, C-ThumbMaker, C-ThumbStore, C-CatalogDb (p), C-ClipModel (p: image
encoder, timing only), C-Embedder (p: analysis without storage), C-Root (p: scan wiring),
C-SourceRules (p), C-Domain (p).

**Acceptance criteria.**
1. `generatePerfLibrary --count 10000 --seed n` makes a library with the HLD 7.4 mix (JPEG and HEIC
   photos with varied details, every file unique, non-photos, undated, damaged, hidden folders,
   chains, a few huge folders); the same seed gives the same library; `--mutate` changes, deletes,
   replaces and restores the share asked for.
2. Generated files are made at run time, only in the target folder given, which is outside the
   repository; nothing generated is committed. The repository holds only the generator and its
   one HEIC template file (checked by `.gitignore` and by the generator refusing a target inside
   the repository).
3. The generated library's life cycle: a run reuses an existing library made with the same seed
   and count instead of making it again; the generator refuses to write into a folder that holds
   anything other than a library it made, or into a folder kept in sync with an online service
   (such as OneDrive); and the owner deletes the library when finished (it is
   about 20 to 40 GB at 10,000 photos), as the run's instructions say.
4. Integration tests on temp folders: the listing gives each entry's size, modified time and
   hidden and system flags without opening the file (a recording fake confirms no open); links
   are reported by their reparse tag, for the cases settled in deferred question 2.
5. `perfReport` on that library prints, for each edition, every measurement listed in scope next
   to the HLD 6.5 target or estimate it checks, with JPEG and HEIC shown separately, under a
   header giving the run conditions (HLD 6.5), including whether the target is left out of
   antivirus scanning and search indexing.
6. `perfReport` reports an average stored preview of at most 19 KB, and the preview JPEG quality
   is fixed at the highest value that meets it (HLD 6.6).
7. The source-rule test fails on file opening outside C-Files.
8. The build, all automated tests and all build checks pass on the development machine.
9. **Owner check:** `perfReport` is run on the owner's development machine in both editions, with
   Photopher limited to 2 cores (HLD 6.5, CHG-02; how the limit is applied is deferred question
   1), and its output is in the F01 gate report, so the owner sees real numbers before F05 onwards
   is detailed.

**Depends on.** F00.

**Priority.** Must.

**Deferred questions** (for the F01 LLD).
1. **Limiting Photopher to 2 cores** (CHG-02).
   - Which cores? The development machine may have a hybrid CPU with performance and efficiency
     cores; two performance cores (with their logical processors where hyper-threading is on) are
     preferred, because the targets assume ordinary full-speed cores.
   - How does the timing run apply the limit: does `perfReport` set the processor affinity
     itself, or is it started under a limit set from outside?
   - How does the owner start the app itself limited to 2 cores, for the owner checks in F02 to
     F04? A documented way is needed, for example a launcher script or a Gradle task.
2. **Testing links and reparse points on Windows.** Making a symbolic link needs Developer Mode or
   administrator rights; a junction needs neither; a reparse-point file that is not a link is hard
   to make in a temp folder. For each case: create it for real where the development machine
   allows, skip the test (saying so) where it can't be created, or test with a fake that records
   reparse tags? The answer also applies to F02 criterion 7.
3. **Another JPEG decoding route** (HLD HQ-10, for the F01 gate). If Skiko offers no scaled JPEG
   decoding and the measured first scan of 24 to 48 MP photos puts the target at risk, is another
   route wanted (for example libjpeg-turbo through FFM, which needs an ADR)?

---

### F02 First run: find the photos in the suggested folders

**Goal.** The first time she opens Photopher, she ticks the folders it suggests, sees that it is
working while it looks through them, and then sees a tile for each folder with a mini-collage of
her photos.

**Scope: in.**
- **The Welcome screen** (S-01) with the suggested folders (Pictures, Desktop, Downloads, where
  they exist, including when redirected inside OneDrive; never the OneDrive folder itself), each
  with its name in Photopher filled in, none ticked; the main button that counts the ticks; **Not
  now**; the Welcome screen not shown again once completed (`APP_STATE.welcome_completed`).
- **Tracking** the ticked folders with their filled-in names, the drive's identity and label
  (C-Tracking `suggestions()` and `add`, C-KnownFolders, C-Drives, C-NameRules for the name key).
- **The first scan as a scan lock**: C-WorkQueue running the FirstScan job; the busy sign at once
  and the progress panel after about a second, with the first-scan heading and "N of about M";
  every control greyed out and all input ignored (C-InputGate); the window's close button still
  works.
- **The scanner, for new files only** (C-Scanner), completing it on top of F01's listing and
  scan pipeline (the first part of C-Scanner): walks
  each tracked folder at any depth; finds JPEG, PNG, HEIC and WebP whatever the extension's case;
  skips hidden and system folders below the root and everything in them, without reporting them;
  always scans the picked root even if hidden; never follows symbolic links or junctions; never
  opens a file stored only online and never lists a folder stored only online (C-OnlineOnlyProbe,
  and C-Files' full guard on every open: allowed places and online-only); reads details; makes
  previews; writes rows in batches. A damaged file or a folder it may not open doesn't stop the
  scan: it is recorded as a skipped item (shown to the user in F18).
- **Every supported image is treated as a photo** until F08 adds the classifier.
- **The library snapshot** (C-Library) built from the catalog and kept up to date from change
  sets, republished at most every 300 ms during the lock, so tiles appear and fill in as photos
  are found.
- **The main window frame** (C-Shell): the side bar with **My photos** only (section 4 rule 11),
  the content area and the lock overlay.
- **My photos at the top level, shown by Folder** (C-BrowseUi, C-Grouping, C-ThumbCache): one
  group tile per tracked folder that holds photos, named by its name in Photopher, in A to Z
  order, with its 2 × 2 collage and photo count (including sub-folders). The path row shows "My
  photos". Tiles can't be opened yet (F03).
- **Empty states**: no folders chosen (after **Not now**), and folders chosen but no photos
  found (the parts listed under UX items).
- **The theme and kit** (C-Theme, C-Kit): the full token set from the style guide, in all four
  combinations (normal and larger text, normal and high contrast), and the kit controls this
  feature uses. The appearance in force is the default (normal, normal) until F22; the other
  three exist so that layout-fit tests run in all four from now on.
- **Strings** in resources with plurals and number formats, and the pseudo-language run
  (HLD 7.3, "Wording").
- **Source-rule tests** for the theme: colours, font sizes or text styles outside the theme
  package, and literal sizes outside the theme and kit (HLD 6.8).
- **The safety-of-originals hash test**, first version: a first scan of a temp library leaves
  every file's content, name, place and modified time unchanged and adds no file.
- **Restarting**: the tracked folders, their names and their photos are shown again from the
  catalog (no rescan until F05).

**Scope: out.**
- **Choose a different folder…** on S-01, the "none of the suggested folders exist" variation's
  **Choose a folder…** button, the folder picker and naming (F06). Until F06, if no suggested
  folder exists, S-01 shows its two opening sentences and **Not now** only.
- A picked drive top (D-07, F20); M-33 on S-01 (F24).
- **+ Add a folder** on the empty states (F06), so after **Not now** the user has no way to add
  a folder until F06 (interim; nothing ships before the Musts are complete).
- Going into tiles, the path's parts as buttons, **Up**, photo tiles (F03). Show by buttons (F07;
  until then only Folder exists, so the buttons are not shown). **Select** (F12).
- Classification and the left-out count (F08); folder chains and the hide rule beyond "a tracked
  folder with no photos has no tile" (F03: until then a tracked folder holding only one chain of
  sub-folders shows under its own name rather than as a combined chain).
- The startup check, missing photos and identity (F05). Closing during the first scan leaves what
  was found so far; F05 finishes the work at the next start.
- Reachability, unavailable photos (F19); skipped-item messages (F18); the online-only note
  (F21); AI tagging and the AI panel line (F31); Photopher's own failures (F23); switching the
  appearance and following the computer (F22).

**Requirements covered.**
- REQ-SCAN-01 (p: suggested folders tracked; photos appear without restarting; a lock while
  scanning; the name comes with the suggestion), REQ-SCAN-02, REQ-SCAN-04 (p: no option to scan
  a drive or the computer), REQ-SCAN-05 (p: found at any depth), REQ-SCAN-06, REQ-SCAN-11 (p: the
  scan carries on and doesn't crash; telling the user is F18), REQ-SCAN-13, REQ-SCAN-16,
  REQ-SCAN-17 (allowed-places guard), REQ-SCAN-26 (p: the first scan's lock, busy sign, panel and
  photos appearing as found), REQ-SCAN-29 (p: below the root; a tracked folder inside another's
  hidden folder is F06), REQ-SCAN-30 (p: never opened, listed, shown or counted; the note and
  missing photos are F21), REQ-SCAN-33 (p: names filled in for suggestions, used on top-level
  tiles).
- REQ-BROWSE-01 (p: previews made at scan time, shown in collages), REQ-BROWSE-04 (p: details
  read at scan time; shown in F04 and used for grouping in F07).
- REQ-GROUP-01 (p: top-level tiles), REQ-GROUP-04 (p: top level, friendly names, tracked folders
  with no photos have no tile).
- REQ-SETTINGS-02 (p: tracked folders and their names kept between uses).
- REQ-NFR-PERF-01 (p: the first scan of 10,000 photos in under 24 minutes, standard edition),
  REQ-NFR-DISK-01 (p: previews made at the fixed size and quality).
- REQ-NFR-USE-01 (p: this feature's screens), 02 (p: "start the app and accept suggested
  folders"), 03 (p: scanning creates and changes no file), 06 (p: the first scan), 07 (p: larger
  text tokens, every layout checked with them), 08 (p: high-contrast tokens, every layout checked
  with them), 09 (p: this feature's screens), 10, 12 (p: this feature's screens).
- REQ-NFR-SAFE-01 (p), 02 (p).
- REQ-NFR-PLAT-07 (p: known folders, drive details, hidden and system bits and the online-only
  probe behind `platform` ports with portable stubs).

**UX items covered.**
- **UX-01**: steps 1 to 3 except **Choose a different folder…**; variations "The user presses Not
  now" (the empty state without its button) and "The user closes the window on the welcome
  screen". Not: "None of the suggested folders exist" (F06), "A picked folder is the top of a
  drive" (F20), "After Photopher has had to start again" (F24).
- **UX-02**: steps 1 to 4 except M-05 (F18); variations "No photos found" (first two lines only:
  **+ Add another folder** is F06, the left-out line F08), "The user closes the window during the
  scan" (the window closes with no warning; finishing at the next start is F05), "Very long
  scans". Not: the AI edition line (F31), "stopped by a problem in Photopher itself" (F23).
- **UX-28**: row "My photos / No folders chosen" (text only; **+ Add a folder** is F06); row "My
  photos / Folders chosen, nothing found" (first two sentences; the **Look for new photos**
  sentence is F16, **+ Add another folder** F06).
- **S-01** Welcome: everything except **Choose a different folder…** and the M-33 box.
- **S-02** My photos (p): top level, shown by Folder; group tiles with collage, name and count
  (ux.md 3.2 "Group tiles first", "Folder tile names" at the top level); the path row reads "My
  photos". No Show by, Select, **+ Add a folder**, Up or photo tiles yet.
- **S-10** Please wait (p): the busy sign and progress panel over My photos (ux.md 3.4, first part
  up to "During the lock", and its "The view does not change" bullet for My photos); section 6,
  row "First scan". Not: frozen dialogs, full window mode, the left-out count.
- **The main window frame** (ux.md section 2, side bar with **My photos** only; content area).
- **T-07, T-11, T-12** (UX trade-offs this feature implements).
- **Visual items** (style guide), as they apply to this feature's screens and to the theme and
  kit it builds:
  - the theme's tokens: palettes (sections 2, 3), type (4), spacing and sizes (5, including the
    1024 × 640 row), shapes and depth (6), states (7.1);
  - V-D01 to V-D06 (colour meaning, bordered buttons, ticks, risky-dialog emphasis in the kit,
    focus ring, disabled words), V-D09 (left bars), V-D10 (high-contrast signals), V-D11 (spinner
    only for locks), V-D12 (names in Semibold), V-D14 (larger text ×1.25), V-D15 (Segoe UI, two
    weights), V-D19 (progress panel above everything), V-D29 (designed and checked down to
    1024 × 640), V-D42 and V-D44 (side bar tint and edges on it), V-D43 (glow on the Welcome
    window and empty states), V-D47 (side bar in three parts; only My photos for now);
  - 7.5 (side bar), 7.6 (group tile), 7.11 (busy sign and progress panel);
  - V-T01 to V-T03, V-T06, V-T07, V-T09, V-T10, V-T13, V-T14, V-T23 (visual trade-offs this
    feature implements).

**Components touched.** C-Root, C-Shell (p), C-InputGate (p), C-WelcomeUi (p), C-BrowseUi (p),
C-ThumbCache, C-Theme, C-Kit (p), C-Strings, C-Tracking (p), C-NameRules (p: name keys),
C-KnownFolders, C-Drives (p: identity and label), C-WorkQueue (p: FirstScan), C-Scanner (p: new
files), C-Files, C-OnlineOnlyProbe, C-Metadata, C-Decoder, C-Heif, C-ThumbMaker, C-ThumbStore,
C-CatalogDb (p: tracked folders, folders, images, skipped items, app state), C-Library (p),
C-Grouping (p: folder top level), C-Domain (p), C-AppDirs.

**Acceptance criteria.**
1. On a first start with no app data, S-01 shows its wording (UX-01), one row for each of
   Pictures, Desktop and Downloads that exists, in that order, each with its name and its place
   in small grey text, none ticked. With a fake `KnownFolders`: a folder that doesn't exist is
   not shown; Pictures redirected into OneDrive is shown with its real place; the OneDrive folder
   itself is never shown.
2. The main button reads "Look for photos in N folders" (with the right plural) and is greyed out
   while nothing is ticked. **Not now** opens My photos with the "No photos yet…" empty state.
   After either button, the next start skips S-01. Closing the window on S-01 tracks nothing and
   S-01 shows again next time.
3. Pressing the main button tracks exactly the ticked folders, each with its filled-in name, its
   drive's identity and label, and starts the first scan.
4. A lock shorter than about a second shows only the busy sign; a longer one replaces it with the
   panel: the first-scan heading and second line from ux.md section 6 and a count "1,250 of about
   8,000" (with separators) that keeps moving. During the lock, every control looks unavailable
   and no click, key, long-click or mouse back button does anything; the window's close button
   closes Photopher. Timing is tested in virtual time.
5. During the scan, top-level tiles appear and their collages fill in as photos are found.
6. After the scan: one tile per tracked folder holding photos, A to Z by its name in Photopher,
   with a 2 × 2 collage of its own photos, its name and "N photos" counting sub-folders. A tracked
   folder with no photos has no tile. With no photos at all, the "We didn't find any photos…"
   empty state shows.
7. Scanner tests on temp trees: photos at any depth in all four formats, any extension case, are
   found; other file types are not; hidden and system folders and everything under them are
   skipped and not recorded as skipped items; a hidden picked root is scanned; a symbolic link and
   a junction are not followed; a non-link reparse-point file is scanned; a file the fake probe
   marks as online-only is never opened and not shown; a folder it marks as online-only is never
   listed; a damaged file and a folder without read permission are recorded as skipped items and
   every other photo is found. (How the link and reparse-point cases are made on Windows is F01
   deferred question 2.)
8. With a recording `FileSystemPort`, no file outside the tracked folders and app data is opened,
   apart from existence checks of the suggested folders.
9. The hash test passes: after a first scan, every original is unchanged and no file was added in
   any tracked folder.
10. After a restart, S-01 is not shown and the same tiles show from the catalog.
11. The theme holds all four combinations; the contrast test recomputes the style guide's ratios
    from the tokens; the theme source-rule tests pass and fail as HLD 6.8 says. S-01, S-02 (top
    level, with and without tiles, and both empty states) and S-10 fit at 1024 × 640 in all four
    combinations, with no clipped text. The pseudo-language run passes.
12. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02): the first
    scan of the generated 10,000-photo library (JPEG and HEIC) finishes in under 24 minutes in the
    standard edition (REQ-NFR-PERF-01).

**Depends on.** F01.

**Priority.** Must.

**Deferred questions** (for the F02 LLD).
1. **Opening size and a hard minimum.** The style guide (5.2, V-D29) designs and checks the layout
   down to 1024 × 640, and says nothing is cut off or hidden below it. What size does the window
   open at the first time, and should it refuse to be made smaller than 1024 × 640?
2. **The panel before anything is found.** ux.md section 6 says the "about" total may still grow
   while folders are looked through. What does the panel show in the moment before the walker has
   found any file (for example, the bar empty and no count)?

---

### F03 Browse by folder

**Goal.** She goes into her folders and back out again, one level at a time or straight to the
top, and sees the photos in each folder as previews, newest first.

**Scope: in.**
- **Going into a folder tile** and seeing its sub-folder tiles first, then its own photos under
  "Photos in this folder", at every level.
- **The folder rules of C-Grouping** in full, for Show by Folder: which tracked folders are
  top-level groups (outer folders only); groups below follow the real folders; the hide rule
  (a folder is a group only if it holds photos at any depth); chain combining at every level,
  including the top ("Phone backup › DCIM › Camera"); names (name in Photopher at the top level
  and the first path part, real folder names below); A to Z order of folder groups; the fixed
  photo order (newest taken first, ties by full path A to Z, undated last by full path); counts
  including sub-folders; collages.
- **The path row**: **‹ Up to *parent*** (hidden at the top level), the "where am I" path with
  every part a button and a combined chain as one part, and the folder's full place in small
  text under the path (T-06).
- **Hover text** on folder tiles with the folder's full place (the last folder of a chain)
  (REQ-GROUP-13, Should, included because it is one hover on the same tile).
- **Photo tiles**: 120 × 120 square previews, the right way up, in a lazy grid, loaded through
  C-ThumbCache; loads cancelled for tiles scrolled out of view; a grey block while a preview
  loads.
- **Scroll positions** remembered per level, so going back up returns to where she was (and, from
  F04, coming back from the photo view).
- **Keys**: Escape and the mouse's back button go Up in My photos (ux.md 4.2 rule 9, last step).
- **The view follows the snapshot**: if a level changes (for example a chain splits after photos
  appear directly in its first folder), the level is recomputed; if the place no longer exists,
  the nearest existing level is shown (C-Grouping `nearestExisting`; the message M-18 comes in
  F16).

**Scope: out.** Clicking a photo tile (F04). Show by other than Folder (F07). Nested tracked
folders and a tracked folder inside a hidden or system folder of another (F06: until then they
can't be added). Left-out images (F08: until then there are none, so the "only left-out images"
variation can't happen). Unavailable photos, faded tiles and M-08 (F19). The copies group (F29).
Selecting (F12). Changing a folder's name (F14). "My photos remembers where you were" across side
bar sections (each section arrives with its feature, which keeps My photos' place).

**Requirements covered.**
- REQ-GROUP-01 (p: completes it for Folder; other groupings in F07), REQ-GROUP-02 (p: Folder),
  REQ-GROUP-04 (p: all but nested and hidden-nested tracked folders, left-out images, unreachable
  folders and the copies folder), REQ-GROUP-05, REQ-GROUP-09 (p: folder groups and photo order),
  REQ-GROUP-11, REQ-GROUP-13 (Should).
- REQ-BROWSE-01 (p: photo tiles in folder groups), REQ-BROWSE-05 (p: Folder).
- REQ-SCAN-05 (p: browsed), REQ-SCAN-27 (p: top-level groups from tracked folders; groups below
  follow disk), REQ-SCAN-33 (p: top-level tiles and the first path part).
- REQ-NFR-PERF-02 (p: no noticeable lag going in and out and scrolling; previews within 5 s).
- REQ-NFR-USE-02 (p: groundwork for "find the photos from a given month and year", finished in
  F07).

**UX items covered.**
- **UX-06**: steps 1, 2 and 4, and step 3's "same scroll position" part (opening a photo and
  **‹ Back to …** are F04). Variations: "Combined chain", "Combined chain at the top level"
  (except its mentions of the Folders screen, F14, and M-19's **Show them**, F06), "Hidden folders
  and the computer's own system folders", "A group with only sub-groups". Not: "The user changes
  a folder's name" (F14), "A folder with only left-out images" (F08), "A chosen folder inside a
  hidden or system folder of another" (F06).
- **S-02** My photos (p): every level shown by Folder; ux.md 3.1 rows "My photos, top level" and
  "My photos, inside a group" for the Up and Path columns; 3.1 "Parts of the top bar" items 1 and
  2; 3.2 bullets "Group tiles first", "Folder tile names" (except the hidden-nested exception,
  F06), "Folder groups depend only on photos" (photos part), "Folder tiles are in A to Z order"
  (except the copies tile), "Hover text", "Photos second" (the "Photos in this folder" heading
  only), "Photo tiles" (except unavailable and video). Not: Show by, Search, Select, **+ Add a
  folder**, M-08.
- **ux.md 4.1** (Up), **4.2** rules 3 and 9 (Escape and the mouse back button as Up in My photos).
- **T-03, T-05, T-06** (UX trade-offs this feature implements).
- **Visual items**: style guide 7.6 (group tile and photo tile: normal, preview not ready,
  hovered, focused, during a scan lock), 7.7 (top bar, path row and headings, as far as Up, the
  path and the "Photos in this folder" heading), 7.13 (hover text, scroll bars); V-T06 (no
  animation moving between groups), V-T07 (grey block while a preview loads), V-T08 (scroll bars
  always visible), V-T10 (tiles keep their width and names wrap with larger text).

**Components touched.** C-Grouping (p: Folder), C-Nav (p), C-BrowseUi (p), C-ThumbCache,
C-Library, C-KeyRouting (p), C-Shell (p), C-Kit (p), C-Strings.

**Acceptance criteria.**
1. Clicking a top-level tile shows that folder's sub-folder tiles, then "Photos in this folder"
   with its own photos. The path reads "My photos › Pictures" and **‹ Up to My photos** shows.
2. Sub-folder tiles are in A to Z order of their real names; photos are newest taken first, equal
   times by full path A to Z, undated photos last, by full path A to Z. Each tile's count includes
   its sub-folders; its collage uses only photos in that group.
3. A folder holding no photos at any depth is never a tile. A folder with no photos of its own
   and exactly one sub-group is combined with it into one tile named for the chain ("Scans ›
   Family"), at every level including the top ("Phone backup › DCIM › Camera", first part the name
   in Photopher). Clicking it goes into the last folder; the path shows the chain as one button;
   **Up** goes to the level above the chain. When photos appear directly in a folder of the chain,
   the chain splits at the next snapshot.
4. Every path part goes straight to its level; **My photos** goes to the top. **Up**, Escape and the
   mouse's back button go up one level. At the top level **Up** is hidden and Escape does nothing.
5. Under the path, the folder's full place shows in small text. Hovering over a folder tile for
   about half a second shows its full place (a chain: its last folder).
6. Going into a level and back up returns to the same scroll position.
7. A group with only sub-groups shows no "Photos in…" heading.
8. C-Grouping unit tests cover ordering, the hide rule, chains at every level, names (friendly at
   the top level and in the first path part only), counts, collages, `nearestExisting` and photo
   sequences. Previews appear in a folder of several thousand photos as it is scrolled, with
   loads for tiles scrolled away cancelled.
9. S-02 at a level with tiles and photos, with a long chain name and with a long path, fits at
   1024 × 640 in all four appearance combinations.
10. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02): with the
    generated 10,000-photo library, going in and out and scrolling show no noticeable lag, and
    previews appear within 5 seconds of coming into view (REQ-NFR-PERF-02).

**Depends on.** F02.

**Priority.** Must.

**Deferred questions** (for the F03 LLD).
1. **Which photos make a collage.** REQ-GROUP-01, ux.md 3.2 and the style guide (7.6) say a 2 × 2
   collage of photos from the group, but not which ones. The obvious choice is the first four in
   the group's fixed photo order (newest first), taken across its sub-groups. Is that right, and
   what does a group with fewer than four photos show in the empty cells?
2. **What "alphabetical order" means for names.** REQ-GROUP-09 says folder groups are in
   alphabetical order of their names. Is it case-insensitive, and are numbers in names ordered by
   value ("Trip 2" before "Trip 10") or character by character? The same answer will apply to
   friendly names, camera makes and models (F07) and albums (F10).

---

### F04 Look at a photo large and copy it

**Goal.** She opens a photo to see it as large as the window allows, steps to the next and
previous photos in the same folder, sees when and with what it was taken, and copies it to paste
into an email or a document.

**Scope: in.**
- **The photo view** (S-03), opened from any photo tile in My photos: the photo as large as fits,
  the whole photo, the right way up, always leaving the button row in view; the **details panel**
  (date taken, folder by real names with its full place in small text, camera, file name);
  **‹ Back to *group*** returning to the same level and scroll position; "photo N of M".
- **Previous and Next**: large buttons at the left and right edges, stepping through the group's
  own photos (not its sub-groups) in the order shown; greyed out at the first and last photo; the
  left and right arrow keys do the same, and do nothing at the ends, with no notice.
- **The narrow layout**, chosen by itself at the switch point of V-D22 (UX-08 "Narrow window").
- **Loading the picture** (C-PhotoAccess): decoded from the file as it is now, scaled to the
  view, the right way up, with the previous and next photos prefetched; a grey "Loading…" box
  meanwhile; a file that can't be decoded shows M-10.
- **Copy picture** (C-Share, C-Clipboard): puts the photo on the clipboard as a picture, the right
  way up, at most 24 megapixels; then M-01. Ctrl+C does the same. With a damaged photo the button
  is greyed out with the reason line M-24, and Ctrl+C shows M-11.
- **The message bar** (C-Messages), first version: action messages, one at a time, each staying
  until **OK** or the next action message; navigating doesn't remove it.
- **Keys**: Escape and the mouse's back button are **Back** in the photo view; Ctrl+C is Copy
  (ux.md 4.2 rule 9).

**Scope: out.**
- **Add to album…** (F10), **Take out of this album** (F11), **Show in full window** (F13, last in
  the row and set apart, V-D32, so adding it moves nothing), **Edit** (F29).
- Unavailable photos, M-09 and the "can't reach" reason (F19). Videos (F28).
- A photo whose file has gone since Photopher last looked (F17). **Interim:** until F17 (gone) and
  F19 (unreachable), a photo whose file can't be read for either reason shows the damaged box M-10
  and its Copy button is greyed out with M-24's damaged wording. F17 and F19 replace this.
- Photo sets other than a folder group (loose photos F07, albums F10, search F32).
- Notices and their stacking (F06, with its notice M-19; F05 raises none); the removed-open-photo
  rules after a lock (F16).

**Requirements covered.**
- REQ-BROWSE-02 (p: open any photo from a folder group and go back exactly where she was; the
  removed-after-lock exception is F16), REQ-BROWSE-06 (p: folder groups; arrow keys),
  REQ-BROWSE-07, REQ-BROWSE-04 (p: details shown in the photo view).
- REQ-SHARE-01 (p: photos; videos are F28; pasting checked manually by the owner).
- REQ-SCAN-09 (p: a file changed since the last check opens as it is now), REQ-SCAN-11 (p: a photo
  that can't be read now shows a plain message and the app keeps working).
- REQ-NFR-PERF-02 (p: a photo opens within 10 seconds).
- REQ-NFR-USE-02 (p: "open a photo large", "copy a photo and paste it into another program"),
  REQ-NFR-USE-12 (p: the narrow layout).

**UX items covered.**
- **UX-08**: steps 1 to 5, with the button row holding **Copy picture** only (the other buttons
  come with F10, F11, F13 and F29). Variations: "Damaged file", "The photo is still loading",
  "Another program changed the photo since Photopher last looked", "Narrow window", "Arrow keys".
  Not: "Unavailable photo" (F19), "Video" (F28), "The photo's file has gone" (F17).
- **UX-09**: steps 1 to 3 (photos); variation "Unavailable or damaged file", damaged part only.
  Not: "Video" (F28), "unavailable" (F19), "The photo's file has gone" (F17).
- **UX-21** (damaged part; the unreachable part is F19).
- **S-03** Photo view (p): both layouts; Previous and Next; details panel; "photo N of M";
  **‹ Back to …**; **Copy picture**; the reason line. Not: **Copy video**, **Add to album…**,
  **Take out of this album**, **Edit**, **Show in full window**.
- **M-01** (photo wording; the video wording is F28).
- **M-10**.
- **M-11** (p: with M-10's reason; M-09's reason is F19).
- **M-24** (p: the damaged wording; the can't-reach wording is F19).
- **ux.md 3.1** row "Photo view"; **3.5** action messages (one at a time, **OK**; M-01 has no
  **Undo**), not notices; **4.1** Back; **4.2** rule 6 (inside a group only; loose photos, albums
  and search come later) and rule 9 (arrows, Ctrl+C, Escape as Back, the mouse's back button).
- **T-02, T-04** (UX trade-offs this feature implements).
- **Visual items**: style guide 7.14 (photo view, normal and narrow layouts) and 7.10 (message
  bar); V-D22 (narrow switch point), V-D23 (narrow photo area), V-D24 (narrow Previous / Next),
  V-D25 (narrow details columns), V-D26 (line under the path row), V-D27 (chevrons), V-D28 (photo
  sized from the button row and message room), V-D30 (reason line always kept), V-D31 (photo at
  the bottom of its area); V-T07 ("Loading…", no spinner), V-T12 (dark message bar), V-T18 (one
  fixed photo area), V-T19 (switch rule), V-T20 (reason line kept); the conflict note in style
  guide 13 (the photo view's path is plain text, not buttons).

**Components touched.** C-PhotoUi (p), C-PhotoAccess (p: Loaded, Damaged), C-Share (p),
C-Clipboard (p: picture), C-Messages (p: action messages), C-Nav (p: the photo view's source set
and position), C-Grouping (p: `photoSequence` for folder groups), C-KeyRouting (p), C-Decoder,
C-Heif, C-Files, C-Library, C-Shell (p: message area), C-Kit (p), C-Strings.

**Acceptance criteria.**
1. Clicking a photo tile opens S-03: the whole photo, the right way up (all 8 orientations and a
   rotated HEIC), as large as fits while the button row stays in view, at any window height.
2. The details panel shows **Date taken** as "Wednesday 25 December 2019, 10:41" or "Not known",
   **Folder** as real folder names from the tracked folder down (never the name in Photopher) with
   the full place in small text, **Camera** as make and model or "Not known", and **File name**.
3. "photo N of M" counts the group's own photos. **‹ Back to *group name*** (and Escape, and the
   mouse's back button) returns to the same level at the same scroll position.
4. **Previous** and **Next** step through the group's own photos in the order shown, never into
   sub-groups; **Previous** is greyed out at the first photo and **Next** at the last. The left and
   right arrow keys step the same way and do nothing at the ends, with no notice.
5. While the picture loads, a grey "Loading…" box shows. A photo whose preview exists but whose
   file can't now be decoded shows M-10 in place of the photo; **Copy picture** is greyed out with
   M-24 ("Can't show this photo. The file may be damaged.") on its own line under the button row,
   without moving the buttons or the photo; Ctrl+C then shows M-11 and copies nothing.
6. At the V-D22 switch point the narrow layout is used (photo under the top bar, button row under
   it, then **‹ Previous**, details, **Next ›**), and the normal layout returns when the window is
   widened. Previous and Next keep the scroll position in the narrow layout.
7. **Copy picture** and Ctrl+C put the picture on the clipboard the right way up, scaled down to at
   most 24 megapixels if larger, and show M-01 with **OK**. The original is unchanged (hash test
   extended). A new action message replaces the one showing; moving between views doesn't remove
   it.
8. A file changed by another program since the last check opens as it is now, with nothing said.
9. S-03 in both layouts, with the reason line, and the message bar with M-01, fit at a window
   height of 640 in all four appearance combinations, with the button row in view: the narrow
   layout at 1024 wide, the normal layout at the narrowest width that uses it (V-T19).
10. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02): a JPEG and a
    HEIC photo from the generated library each open within 10 seconds (REQ-NFR-PERF-02).
11. **Owner check:** a copied photo pastes as a picture into Outlook (or Mail), Word and a chat app
    (REQ-SHARE-01, HLD 7.5).

**Depends on.** F03.

**Priority.** Must.

**Deferred questions** (for the F04 LLD).
1. **Pasting into everyday programs.** HLD 4.11 puts the picture on the clipboard through the AWT
   clipboard. If the owner's check finds that Outlook, Word or a chat app don't accept the picture
   as AWT offers it, what is the fallback? (Any extra library would need an ADR.)
2. **The interim for unreadable files.** Until F17 and F19, a gone or unreachable file shows the
   damaged wording (scope, above). Is that acceptable for internal builds, or should F17's
   gone-file handling move earlier?

---

### F05 Startup check

**Goal.** Each time she opens Photopher, the photos added, changed or deleted while it was closed
are taken in while she waits, and opening Photopher a second time just brings its window to the
front.

**Scope: in.**
- **The startup check as a scan lock** (a StartupCheck lock job on C-WorkQueue, run by C-Scanner).
  C-Root sends it after the snapshot is loaded and the work queue has started, whenever at least
  one folder is tracked, so the lock is already on when the window first shows and no input gets
  in before it. Its scope is every tracked folder; one that can't be reached is left exactly as it
  is (HLD 4.2). With no tracked folder (Welcome not completed, or after **Not now**) there is no
  check and no lock. The window opens as it does now, after the stores open and the snapshot
  loads; opening it first in a "starting" state belongs with repair (F24, HLD 4.1).
- **What she sees.** My photos at the top level (shown by Folder until F07), the busy sign at once
  and, after about a second, the progress panel with the startup-check heading and second line
  (ux.md section 6) and "N of about M". New photos appear as they are found, changed ones update,
  and deleted ones disappear when their folder's check ends. Nothing is said when it ends (UX-03
  step 3). The window's close button works throughout, and the next start's check carries on.
- **The scanner's identity and presence rules** (C-Scanner and the new C-IdentityRule; HLD 2.3
  "Completing the scanner, in steps", 3.2, 3.3, 4.2; ADR 0007). They apply to every check from now
  on, the first scan included:
  - the walker's full decision for each file: new; unchanged (not opened); changed; a missing row
    whose file is back with the same fingerprint (present again, preview remade);
  - a changed file is read once and judged by C-IdentityRule. REQ-SCAN-31, quoted: "**If they all
    match**, it is the same photo, edited. It keeps its albums and choices, and its preview and
    details are brought up to date." "**If any of them differ**, it is a different photo."
    "'Match' includes a camera make or model that was not recorded before and is still not
    recorded." "**A photo with no recorded date taken** (for example, many screenshots) counts as
    a different photo whenever its file changes, whether the date was missing before, now, or
    both." Same: the row is updated in place and keeps its ID. Different: the old row is deleted
    and a new one inserted in one transaction, with a "replaced" change set;
  - **missing marking**, after the tracked folder is probed again and is still reachable on its
    own drive: every row it covers that the walk did not find becomes `MISSING`, except rows under
    a tracked folder this walk does not reach (`reached_by_outer` false). A folder that went during
    the check marks nothing missing;
  - a file stored only online, a folder stored only online, and a read that returns `Absent` make
    known rows missing, never skipped items; they come back as the same photos once local and
    unchanged;
  - **a known file the check can't read now** (damaged, locked by another program, not allowed,
    or in a folder the check can't list) is **not** marked missing (owner decision, Step 4 review):
    its row stays present and shown, unchanged, and the check records it as a skipped item (UX-20's
    list, shown from F18). Opening it shows F04's damaged box (M-10). `MISSING` keeps meaning gone
    or stored only online (HLD 3.2, 2.3 unchanged). So the walker must tell "not found" from "found
    but not readable", including for every known row under a folder that can't be listed. When the
    file reads fine again, a later check simply treats it as a changed or unchanged file by the
    rules above.
- **Change sets and the stores that follow them** (HLD 2.3 C-CatalogDb): made missing, returned,
  replaced and removed, each carrying what the snapshot needs. C-Library takes missing, replaced
  and removed photos out of the snapshot and puts returned ones back; C-ThumbStore deletes their
  previews. **C-ThumbCache** also drops or reloads a decoded preview it holds when C-ThumbStore's
  `stored` names that photo again, so a photo edited while Photopher was closed shows its new
  preview even if the old one was drawn during the check (HLD 2.3 covers only cells found empty;
  the builder extends the rule and the HLD).
- **Work a stopped lock left is finished at the next start.** The startup check is the same
  reconcile, so a first scan closed part-way (F02) is completed: every file gets one row and one
  preview, and nothing already done is read again. This is F02's "F05 finishes the work at the next
  start".
- **Single instance** (C-Instance, ADR 0016; UX-03 variation "Photopher is already open"): an
  exclusive lock on `instance.lock` in app data, taken as soon as the app data folder is found and
  before any store is opened (HLD 4.1, first step). A second launch touches
  `wake` and exits without opening a window or any store. The running Photopher checks the wake
  file's modified time once a second and brings its window to the front, shown again if minimised,
  exactly as it was (a lock included), with no message. Both editions share the app data (ADR
  0005), so the lock also keeps the two editions from running at once: starting one while the
  other runs brings the running one forward. No sockets (ADR 0016). C-Instance joins the
  file-opening rule's named list of owners of the app's own files (HLD 7.2).
- **perfReport's rescans now mark missing and replace** (C-PerfReport). This closes the first gap
  the performance runs noted: the rescan after `--mutate` now pays for its 25 deleted and 25
  replaced files. The report's note that rescans mark nothing missing goes, and HLD 6.5's "What the
  baseline's scan leaves out" is updated.
- **The safety-of-originals hash test** is extended: startup checks after files are added, changed
  in place, replaced by another file, deleted, restored and moved leave every original unchanged
  and add no file.
- **HLD.** The builder adds the startup check's part of 4.1 (as 4.16 does for the first run), the
  change-set kinds, the C-ThumbCache rule and the unreadable-known-file rule above. Putting the
  startup check's lock on before the window first shows is a **deliberate change to HLD 4.1's
  sequence** (where the window opens first in a starting state and the check is sent later); the
  builder records it in 4.1, and F24 revisits it when the window-first starting state arrives.

**Scope: out.**
- **Notices after the check**: M-05 (F18), M-08 and faded photos (F19), M-28 and M-29 (F23, F24),
  M-20 (Stretch, F30), and M-34 with the scanner's online-only flag (F21). So F05 raises no notice;
  notices and their stacking arrive with F06's M-19. **Interim:** until F19, the photos of a tracked
  folder that can't be reached at start stay shown as before, not faded and with no banner, and
  opening one shows F04's damaged box.
- Repair, the backup, the session marker and the window opening first in a starting state (F23,
  F24).
- Look for new photos (F16). A file found gone on use (F17): until then F04's interim stands for a
  file deleted since the last check. The after-lock rules for an open photo, the selection and an
  emptied group (F16): they can't arise after the startup check, which starts before she can open
  anything.
- Show by as last chosen (F07). The left-out count (F08). Albums (F10) and choices (F09): F05 keeps
  missing rows and their IDs, so memberships and choices stay with them once those exist; F09 and
  F10 test that.
- Keeping `reached_by_outer` up to date during walks (F06, which adds folders inside folders).
- **Damaged files are still read again at every check** (the second gap the performance runs
  noted). A damaged file has no catalog row (HLD 2.3), so nothing tells the walker it was found
  damaged before. The cost grows only with the number of damaged files, the measured rescans
  already include it, no requirement asks for it, and reading again is what finds a repaired file
  (UX-20: "If you fix these, Photopher will find them next time it checks your folders"). No feature
  plans it; F33 may revisit it if the 50,000-photo run shows a cost.
- Keeping a moved photo's identity (not required; HLD section 9). AI embeddings kept or remade
  (F31).

**Requirements covered.**
- REQ-SCAN-08 (every criterion; UX-03's "shown by the grouping the user last chose" is F07).
- REQ-SCAN-10 (p: a deleted or moved-away photo disappears from groups, collages and counts at the
  startup check; a photo moved inside the tracked folders is a new photo there and missing at its
  old place; a photo that became stored only online drops out. Albums are F10; Look for new photos
  F16).
- REQ-SCAN-18.
- REQ-SCAN-26 (p: the startup check's lock: busy sign, panel, photos appearing as found, nothing
  else allowed).
- REQ-SCAN-30 (p: a known photo whose file, or folder, became stored only online becomes missing
  at the check without being opened, and comes back when local).
- REQ-SCAN-31 (p: the identity rule at every check. Choices following identity are seen with F09,
  a changed image judged afresh with F08, tags with F31, Photopher's own edits with F30).
- REQ-SCAN-32 (p: missing rows remembered with their IDs, hidden, previews deleted, coming back as
  the same photos. Albums F10, choices F09, found gone on use F17, the online-only note F21).
- REQ-ALBUM-06 (p: missing rows keep their IDs, so memberships survive; albums arrive in F10).
- REQ-NFR-PERF-03 (p: the startup check, timed by `perfReport` with a warm file cache; Look for new
  photos F16; the cold-cache check in the running app F06).
- REQ-NFR-USE-06 (p: the startup check's heading).
- REQ-NFR-SAFE-01 (p), 02 (p): the hash test extended.

**UX items covered.**
- **UX-03**: steps 1 to 3 (step 1 shown by Folder until F07; step 3 without albums, F10, and the
  left-out count, F08); step 4's panel going away only (M-05 F18, M-08 F19, M-20 F30, M-28 F23,
  M-29 F24, the M-34 lines F21). Variation "Photopher is already open". Not: "Photopher's own
  information can't be repaired" (F24).
- **UX-02**: variation "The user closes the window during the scan", the next start's part.
- **UX-31**: A1's last sentence and B3 (the startup check finishing work a stopped lock left), the
  check only; M-25 and M-27 are F23.
- **S-10** Please wait (p): section 6 row "Startup check"; ux.md 3.4 "The view does not change"
  for My photos (photos appear, update and disappear as found) and "The window's own close button
  still works".
- **S-02** My photos (p): the top level under the startup check; ux.md 3.2's count bullet (photos
  no longer there are not counted, and nothing says they are gone) and "Photo tiles" last sentence
  (a preview brought up to date at the next check).
- **T-12** (applies to the new lock).
- **Visual items**: style guide 7.11 for the new heading; nothing else new.

**Components touched.** C-Scanner (p: identity, presence, missing marking, replacement),
C-IdentityRule, C-CatalogDb (p: presence and replacement writes, change-set kinds), C-Library (p),
C-ThumbStore (p: follows missing, replaced and removed), C-ThumbCache (p: refresh on `stored`),
C-WorkQueue (p: StartupCheck), C-Reachability (p: the probe before missing marking), C-Root (p:
instance first, StartupCheck sent), C-Instance, C-Shell (p: the heading by lock kind), C-Strings,
C-Domain (p), C-PerfReport (p), C-SourceRules (p: C-Instance in the named list).

**Acceptance criteria.**
1. With folders tracked, starting Photopher shows My photos at the top level with the busy sign at
   once and, for a check longer than about a second, the panel reading "Please wait: Photopher is
   checking your folders for changes." with "You can look around once this is finished." and a
   moving count. The lock is on before the window first shows; every control looks unavailable and
   does nothing; the window's close button closes Photopher. With no folder tracked there is no
   lock. (UI tests with a fake lock state, timing in virtual time.)
2. End-to-end on a temp library (wired app, temp app data): after a first run and a close, a photo
   added appears after the next start; a deleted one has gone from its tile, count and collage; one
   changed in place with the same date taken and camera keeps its photo ID and shows its new
   preview; one whose date taken changed is a new photo and the old row is gone; one moved to
   another folder is a new photo there and the old one is missing; one moved out of the tracked
   folders is missing.
3. Scanner unit tests (HLD 7.2, "identity and missing" and "other cases"): a replaced file is
   forgotten; a file restored unchanged returns with its ID; an edited file whose date and camera
   match keeps its ID; an undated changed file becomes a new photo; an unchanged undated file stays
   the same; missing photos have no preview; a file or folder the fake probe marks as stored only
   online makes its rows missing without being opened or listed, and they return as the same photos
   when it is local again; a read that returns `Absent` makes the row missing, not a skipped item;
   an unreachable tracked folder is untouched; a folder that disappears mid-check has nothing marked
   missing; the covered rule stops at folder boundaries (`C:\PICS` does not cover `C:\PICSOLD`); a
   tracked folder inside a hidden folder of another keeps its rows present through two checks of
   the outer one, and its own check marks them missing when they go.
4. A known file that is now damaged or can't be opened, and every known file in a folder that can
   no longer be listed, keeps its row present, unchanged and shown after the check, and is recorded
   as a skipped item (the folder as one skipped item); opening such a photo shows M-10. Once
   readable again, the next check treats it as a changed or unchanged file.
5. With a recording `FileSystemPort`, a check opens no unchanged file and opens each changed file
   once; nothing outside the tracked folders is opened.
6. Closing during a first scan, at each cut point (before a batch's catalog transaction, between the
   catalog and preview transactions, after both): the next start's check leaves every file with
   exactly one row and one preview, and reads no file whose row and preview were both committed.
7. A scan's change sets give the same snapshot as loading the catalog afterwards, with missing,
   returned, replaced and removed photos among them; the preview store holds no preview for a
   missing, replaced or removed photo.
8. A preview drawn during the check is replaced by the new one when the check remakes that photo's
   preview (C-ThumbCache test).
9. Single instance (unit tests on temp app data, virtual time): with the lock held, a second start
   touches the wake file and exits without opening a window or a store; the running instance asks
   for its window to come to the front within about a second of the wake file changing, also
   during a lock; nothing uses a socket.
10. The hash test passes for the startup-check scenarios in scope.
11. S-10 with the startup-check heading, over My photos with and without tiles, fits at 1024 × 640
    in all four appearance combinations.
12. The build, all automated tests and the build checks pass on the development machine.
13. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02): `perfReport` in
    both editions; the rescan with no changes and the rescan after `--mutate` (now marking missing
    and replacing) each finish well under REQ-NFR-PERF-03's limit, quoted: "A startup rescan of a
    library with few changes since last time finishes in **under 5 minutes**", at 10,000 photos and
    as worked out for 50,000. The output goes in the gate report.
14. **Owner check** in the running app, on a temp app-data copy, with a few photos in a tracked
    suggested folder: close Photopher, add one photo, delete one and turn one in another program;
    start Photopher: the startup panel shows (or only the busy sign, if it is quick), then the new
    photo is there, the deleted one gone and the turned one turned. Closing during a first scan and
    starting again finishes it.
15. **Owner check:** starting Photopher while it is already open (from Gradle or the installed app,
    including the other edition) opens no second window and brings the open one to the front,
    shown again if minimised, with no message, also during the startup check (deferred question 1).

**Depends on.** F02.

**Priority.** Must.

**Deferred questions** (for the feature builder).
1. **Bringing the window to the front.** Windows only lets a process take the foreground in certain
   conditions; the running Photopher is not the process the user just started, so a plain "bring to
   front" may only flash its taskbar button. **Unproven until built.** If it only flashes, is that
   acceptable, or should the second launch hand over its right to the foreground before it exits
   (Windows `AllowSetForegroundWindow`, through FFM behind a `platform` port with a portable stub)?

---

### F06 Add a folder at any time

**Goal.** From My photos or the Welcome screen, she adds another folder by picking it in the
computer's own folder picker and naming it, and its photos appear while she waits.

**Scope: in.**
- **+ Add a folder** in My photos' top bar at every level, and on the empty states: **+ Add a
  folder** on "No folders chosen" and **+ Add another folder** on "Folders chosen, nothing found"
  (UX-28). Until F07, F12 and F32 add theirs, it is the top bar's only item; it sits where style
  guide 7.7 puts it (right-aligned, last in the second group), so nothing moves when they arrive.
- **The folder picker** (C-FolderPicker, FileKit, ADR 0011) behind the `FolderPicker` port, with a
  portable stub where FileKit has no picker. **Unproven until built, so tried first:** FileKit's
  Windows folder picker opening from the Compose window, modal to it, and returning the folder;
  JNA's native part loading from the install folder's `natives\` with nothing unpacked
  (`jna.nounpack`); the licence check and the exact native file set taking in FileKit and JNA (ADR
  0003, 0016). If FileKit can't be used as its documentation shows, the builder stops and reports
  (ADR 0011 names the fallback).
- **C-Tracking's `checkAdd` and `add`** (HLD 2.3, 4.7): already tracked gives D-13 with no lock; the
  top of a drive gives the interim below; anything else gives D-16. `add` records the name, the
  drive's identity and label, and `reached_by_outer` for the new folder and for any tracked folder
  inside it; updates the allowed places before any job is sent; and sends FolderAdded.
- **D-16 Name this folder** with M-30's rules (C-NameRules `checkFolderName`) and **D-13 Already in
  Photopher**. These are the first dialogs, so **C-Dialogs** arrives: one dialog at a time over a
  scrim; its top stays where it opened (V-D49); a long dialog scrolls between its title and buttons
  (V-D50); Escape is its safe button (ux.md 4.2 rule 9, Escape step 1) and Enter is **Add folder**
  when it isn't greyed out.
- **The folder-added lock** (FolderAdded, with C-Scanner as its runner) on the same screen, headed
  "Please wait: Photopher is looking for photos in *Holidays*." with the name just given (ux.md
  section 6). At the top level the new folder's tile appears and fills in.
- **M-19 after the lock** (C-AfterChange, its first part): "Finished looking in *Holidays*. 340
  photos found." with **Show them**, which goes to My photos at that folder's group (a combined
  chain's group included), and **OK**; "No photos or images were found in it." with **OK** only;
  and "*Holidays* has been added. Its photos were already in Photopher, inside *Pictures*." with
  **OK** only, for a folder inside a tracked folder whose walk reaches it.
- **Notices in the message area** (C-Messages). M-19 is the first notice, so the notice rules
  arrive: a notice stays until **OK**, the same notice is never shown twice at once, and notices due
  together stack in ux.md 3.5's fixed order with the action message below them. The order is built
  in full now (it is one rule), though most notices come with later features. Holding notices back
  in full window mode is F13. This takes on F04's "Notices and their stacking"; F05 raises none.
- **Folders inside and around tracked folders** (C-Tracking, C-Grouping, C-Scanner):
  - a folder inside a tracked folder, whose walk reaches it, shares its rows and changes no group;
  - a folder inside a hidden or system folder of a tracked folder is its own top-level group under
    its name, and the outer folder's checks never mark its rows missing (F05's rule);
  - a folder that holds tracked folders becomes the top-level group, and the inner ones stay tracked
    and leave the top level (unless they sit inside a hidden or system folder of it);
  - each walk of an outer tracked folder keeps its inner folders' `reached_by_outer` up to date
    (HLD 3.2).

  C-Grouping's top-level rule for these cases (HLD 2.3), left out of F03, comes here.
- **Welcome's other folder** (UX-01): **Choose a different folder…** opens the picker, then D-16
  with its main button **Add to the list**, checking the name against every row, ticked or not;
  the folder becomes a new, ticked row. The variation "None of the suggested folders exist":
  "Choose a folder where your photos are", **Choose a folder…** and **Not now**. UX-01 doesn't say
  what follows a pick there; **assumption (planner's, for the builder to confirm, deferred question
  4):** the chosen folder shows as a ticked row with the main button, as step 1 says of a folder
  chosen with **Choose a different folder…**.
- **Interim for the top of a drive** (D-07 is F20). REQ-SCAN-24, quoted: "If the user picks the top
  of a drive to track, the app shall warn them before tracking it." Until F20, a picked drive top is
  not added: the picker closes and nothing happens, with no message, from **+ Add a folder** and on
  Welcome alike. This is a **deliberate interim the owner accepted** (Step 4 review), so a drive is
  never tracked without its warning; nothing is shipped to users before the Musts are complete.
- **The safety-of-originals hash test** is extended to adding folders: inside a tracked folder,
  around tracked folders, and inside a hidden folder of one.
- **HLD.** The builder records the dialog host, the notice rules, the picker's results and the
  drive-top interim. F06 needs C-Drives' `isDriveTop` for that interim, so the builder also
  updates HLD 2.3's sentence that the drive top check "comes with the whole-drive feature".

**Scope: out.**
- D-07 and the whole-drive warning, and D-16's other-drive line (F20).
- M-19's left-out wording with **Check them**, and its count when a folder holds photos and
  left-out images (F08).
- **+ Add a folder** in an album's top bar (F10), the selection bar (F12), search results (F32),
  and the Folders screen and its empty state (F14). REQ-SCAN-03's "A non-technical tester can add a
  folder on their first try" is checked in the release checks (HLD 7.5, check 8).
- A folder picked while a lock is on, and dialogs frozen by a lock (F19). Until plug-in checks exist
  no lock can start while the picker or a dialog is open: every other lock starts from a control
  that isn't inside a dialog (ux.md 3.4), and the startup check starts before any input.
- M-05 after a folder with skipped items (F18); M-25, M-26 and M-27 (F23; until then section 4
  rule 8); the Folders row, its photo count and M-34 (F14, F21).
- **Show them** switching Show by to Folder (F07, when Show by exists).

**Requirements covered.**
- REQ-SCAN-01 (p: a folder added by picking it, without typing a path; its photos appear without
  restarting; it is named when added; browsing is locked while it is scanned; nothing outside the
  chosen folders is read. The list of tracked folders is F14, the same place on another drive F20,
  the online-only line F21).
- REQ-SCAN-03 (from My photos and the empty states, and not during a lock; the album, selection,
  search and Folders places come with those screens).
- REQ-SCAN-12 (p: overlapping tracked folders show each photo once; stopping one is F15).
- REQ-SCAN-26 (p: the folder-added lock).
- REQ-SCAN-27 (p: a folder inside or around tracked folders changes no group below the top; one
  inside a hidden or system folder of another is a top-level group of its own).
- REQ-SCAN-29 (p: a tracked folder inside a hidden or system folder of another is scanned in its
  own right; a picked hidden folder is scanned).
- REQ-SCAN-33 (p: naming when adding, with its rules; the name used in the lock heading, M-19, D-13
  and the top-level tile. A drive top's label is F20; changing the name F14).
- REQ-GROUP-04 (p: nested tracked folders).
- REQ-NFR-PERF-03 (p: the owner's startup check with a cold file cache, on the generated library,
  which can only be added to the running app from now on).
- REQ-NFR-USE-02 (p: "add another folder"), REQ-NFR-USE-06 (p: the folder-added heading).
- REQ-NFR-PLAT-05 (p: FileKit and JNA through the licence check), REQ-NFR-PLAT-07 (p: the picker
  behind a port).
- REQ-NFR-SAFE-01 (p), 02 (p): the hash test extended.

**UX items covered.**
- **UX-04**: steps 1 to 5, from My photos and the empty states (**Show them** without a Show by
  switch until F07). Variations: "The folder holds nothing Photopher can show"; "The user cancels
  the picker"; "The folder is already in the list"; "The folder is inside a hidden or system folder
  of a folder already in the list"; "The folder is inside a folder already in the list"; "The folder
  holds folders already in the list"; "The folder holds hidden folders or the computer's own system
  folders"; "The user picks a hidden or system folder itself"; "The folder holds files or folders
  stored only online" (never opened, listed or mentioned; M-34 is F21); "The picked folder is
  itself kept only online" (its M-19, wording per deferred question 5, and no tile; its Folders
  row is F14, F21); "During a scan lock"
  (**+ Add a folder** greyed out; the picker and frozen dialogs are F19); "The folder can't be
  opened" (the scan carries on; M-05 is F18); "Photopher can't save the new folder, or the scan is
  stopped" (only "closing and reopening Photopher finishes looking in it", through F05; the
  messages are F23). Not: "only left-out images" and "photos and left-out images" (F08), "While
  selecting" (F12), "The folder is the top of a drive" (F20; interim above), "The same place, but on
  a different drive" (F20).
- **UX-01**: step 1's **Choose a different folder…**; variation "None of the suggested folders
  exist". Not: "A picked folder is the top of a drive" (F20).
- **UX-02**: variation "No photos found", its **+ Add another folder**.
- **UX-28**: rows "My photos / No folders chosen" (**+ Add a folder**) and "My photos / Folders
  chosen, nothing found" (**+ Add another folder**; the **Look for new photos** sentence is F16).
- **UX-06**: variation "A chosen folder inside a hidden or system folder of another" (except its
  sentence on changing the name, F14); "Combined chain at the top level", the part about M-19's
  **Show them**.
- **S-01** Welcome: **Choose a different folder…** and the none-exist variation.
- **S-02** My photos (p): **+ Add a folder** (ux.md 3.1 column "+ Add a folder" for My photos;
  "Parts of the top bar" item 6); 3.2 "Folder tile names", its exception for a folder inside a
  hidden or system folder of another.
- **S-10** Please wait (p): section 6 row "Folder added".
- **D-16** (p: not the other-drive line, F20, or the Stretch copies-name rule, F29), **D-13**.
- **M-19** (p: the three wordings above; not the left-out wording or **Check them**, F08).
- **M-30** (p: empty, already used, 40 letters; not the Stretch copies name).
- **ux.md 2.2** dialog rules (safe choice on the left, named in words); **3.5** notices, stacking
  and the action message below them; **4.2** rule 9, Escape step 1 (a dialog open).
- **Visual items**: style guide 7.4 (name boxes: place, reason line, explanation; the box opening
  with its name selected), 7.7 (top bar), 7.9 (dialogs: scrim, placement, long dialogs, ordinary
  dialogs), 7.10 (message bar with stacked notices); V-D18 (top bar wrap groups), V-D21 (stacked
  divider), V-D48 (reason line looks), V-D49, V-D50; V-T26.

**Components touched.** C-Tracking (p: `pick`, `checkAdd`, `add`, `reached_by_outer` on add),
C-FolderPicker, C-NameRules (p: folder names), C-Drives (p: `isDriveTop`), C-Welcome (p: picked
rows), C-WelcomeUi (p), C-BrowseUi (p: top bar, empty-state buttons), C-Shell (p: top bar, notice
rows), C-Dialogs (p: host, D-16, D-13), C-Messages (p: notices and stacking), C-AfterChange (p:
M-19 and **Show them**), C-Nav (p: **Show them**), C-KeyRouting (p: Escape and Enter in a dialog),
C-WorkQueue (p: FolderAdded), C-Scanner (p: FolderAdded, M-19's counts, `reached_by_outer` kept up
to date), C-Grouping (p: top-level groups with nested tracked folders), C-Library, C-CatalogDb (p:
tracked-folder add), C-Kit (p: dialog, name box, top bar, notice rows), C-Strings, C-Root,
C-Licences (p: FileKit, JNA, native file set), C-Build (p: JNA's native part bundled).

**Acceptance criteria.**
1. **+ Add a folder** shows in My photos' top bar at every level, and **+ Add a folder** / **+ Add
   another folder** on the two empty states; each opens the folder picker (a fake `FolderPicker` in
   tests). Cancelling the picker changes nothing.
2. D-16 opens with the folder's own name filled in (its first 40 letters) and selected, and its
   place in small grey text. As she types, M-30's reason line follows the rules: empty (plain grey,
   **Add folder** greyed out); already used, ignoring capitals and end spaces (problem look, greyed
   out, shown at once if the filled-in name is taken); 40 letters (plain grey, **Add folder** still
   works; a longer paste is cut to 40). End spaces are dropped. Enter adds when allowed; **Cancel**
   and Escape track nothing.
3. **Add folder** tracks the folder with its name, drive identity and label, and starts the lock on
   the same screen with the heading naming it; at the top level the new tile appears and fills in.
   With a recording `FileSystemPort`, nothing outside the tracked folders is opened or listed. The
   only reads outside them are attribute reads, which open nothing: for example, of the folders
   between an outer tracked folder and the new one, to work out `reached_by_outer`.
4. After the lock, M-19 shows the right wording: photos found, with **Show them** going to the
   folder's group (a combined chain's group included) and **OK**; nothing found, **OK** only, and no
   tile; inside a tracked folder whose walk reaches it, the "already in Photopher" wording, **OK**
   only, with the groups unchanged and each photo shown once.
5. Picking a folder already tracked shows D-13 with its name in Photopher and its place, **OK**, and
   no lock.
6. A folder inside a hidden folder of a tracked folder gets the normal M-19 and its own top-level
   tile under its name; its photos never show inside the outer folder, and the outer folder's next
   check leaves its rows present.
7. A folder added around tracked folders becomes the top-level tile, the inner ones leave the top
   level, and no photo appears twice; the inner folders' `reached_by_outer` is set on add, and an
   outer walk updates it when a folder between them becomes hidden or visible again.
8. A picked hidden folder is scanned; hidden and system folders inside it are skipped.
9. Picking the top of a drive (a fake `DriveInfo`) tracks nothing and opens no dialog.
10. On Welcome, **Choose a different folder…** leads to D-16 with **Add to the list**, whose name
    check covers every row; the folder becomes a ticked row under that name, and the main button
    counts it. With no suggested folder, the none-exist variation shows; what follows a pick there
    is as settled for deferred question 4.
11. Notices (C-Messages unit tests, with every notice of ux.md 3.5, including those later features
    raise): each stays until **OK**; the same notice is never added twice at once; notices due
    together stack in the fixed order; the action message sits below them.
12. Closing Photopher during an added folder's lock leaves the folder tracked; the next start's
    check finishes looking in it.
13. During a lock **+ Add a folder** looks unavailable and does nothing, and Escape and Enter do
    nothing.
14. The hash test passes for the adding scenarios in scope.
15. The licence check lists FileKit and JNA with allowed licences, and the exact native file set
    includes JNA's native part.
16. The top bar, D-16 (each reason line, a long place), D-13, Welcome with a picked row and the
    none-exist variation, and the message bar with M-19 stacked above an action message fit at
    1024 × 640 in all four appearance combinations.
17. The build, all automated tests and the build checks pass on the development machine.
18. **Owner check:** the picker is the computer's own folder picker; adding a folder on the system
    drive, a folder on a USB drive and a folder inside another tracked folder each behave as above.
    In the installed app, Process Monitor shows JNA loading from the install folder and nothing
    unpacked to `%TEMP%` when the picker opens.
19. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02), on a temp
    app-data copy: add the generated 10,000-photo library with **+ Add a folder**; its photos appear.
    Then make the file cache cold: restart the computer (a restart, not shut down and start, which
    Windows' fast start-up may treat as a resume), and don't open the library folder or run
    anything that reads it before Photopher. Start Photopher limited to 2 cores. Time the startup check
    with a stopwatch, from starting Photopher until the startup check's panel goes away (owner
    decision, Step 4 review: no logging is set up for this; C-Logging comes with its own feature).
    It finishes in
    under 5 minutes (REQ-NFR-PERF-03, quoted under F05 criterion 13). The gate report notes whether
    the library is excluded from antivirus scanning and indexing, as `perfReport` does. This is the
    first measurement of a cold-cache check (HLD 6.5 estimates 15 to 45 s at 50,000).

**Depends on.** F03, F05 (missing marking for folders inside a hidden folder of another, and
finishing an added folder's scan at the next start).

**Priority.** Must.

**Deferred questions** (for the feature builder).
1. **The first folder added after Not now.** UX-01 says "The first folder added later starts the
   first scan", and section 1.5 of the requirements defines that scan as the first scan, but UX-04
   gives an added folder its own heading and M-19. Which heading and ending does it get? Suggested:
   UX-04's (folder-added heading, then M-19 with **Show them**), since she is in the add-a-folder
   flow; the first-scan definition matters only for REQ-NFR-PERF-01's time limit.
2. **M-19's count for a folder around known photos.** When the added folder holds tracked folders,
   some of its photos were already in Photopher. Does "340 photos found" count every photo now in
   it, or only photos that are new? Suggested: every photo in it, the number its tile shows, since
   "found in *Holidays*" reads as "in it".
3. **Welcome: picking a folder already in the list.** If **Choose a different folder…** picks a
   suggested folder, or one picked before, what happens? Suggested: that row is ticked, no new row
   and no dialog.
4. **Welcome with no suggested folders: what follows a pick.** UX-01's variation gives only
   "Choose a folder where your photos are", **Choose a folder…** and **Not now**. Planner's
   assumption: the chosen folder shows as a ticked row with the main button ("Look for photos in 1
   folder"), as step 1 says of a folder chosen with **Choose a different folder…**, so she can still
   add another or start. Confirm with the running build.
5. **The nothing-found wording (a UX source inconsistency).** UX-04's variation "The picked folder
   is itself kept only online" quotes M-19 as "Finished looking in *Name*. No photos were found.",
   but the M-19 table's nothing-found wording is "Finished looking in *Empty folder*. No photos or
   images were found in it." Suggested: use the M-19 table's wording, since that is the message's
   own definition and a folder kept only online shows no images either; the owner may record a
   `CHG-…` if the other is wanted.
