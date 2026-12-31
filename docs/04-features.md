# Photopher: feature slices (Step 4)

> **What this document is.** The order in which Photopher is built, as vertical slices. Each
> slice gives the user (or, for F00 and F01, the owner) something they can see or use, and cuts
> through UI, services and storage. It is built from `docs/01-requirements.md`, `docs/02-ux/`
> (with `visual/`), `docs/changes.md` (CHG-01: no CI; CHG-02: performance checked on the owner's
> development machine limited to 2 cores; CHG-03 and CHG-04: **Not a photo** in the
> photo view and its message; CHG-05: the row of a folder inside another; CHG-06 to
> CHG-08: the full window explanation, and selecting; CHG-09: all photos in one list;
> CHG-10: the smallest photo in the photo view; CHG-12 to CHG-15: messages after a check, and
> **Look for new photos** while selecting; CHG-16: folders inside a stopped one) and
> `docs/03-hld.md`, with the ADRs it cites.
>
> **Two levels.** Section 2 lists **every** feature on one line, and section 3 maps every
> requirement to the features that deliver it. Section 5 holds the detailed sections: F00 (walking
> skeleton), F01 (performance baseline) and F02 to F16 and F35, all built and merged; and **the
> rest of this batch, F17 and F18**. Batches are detailed two or three at a time, just before they are built, using what the built
> ones showed (`docs/process.md` §5); this one has four, as F18 is small and rests on F15 and F16. The one-line list may
> be re-planned with each batch. Where a section relies on a feature not yet built, it says "check when
> Fnn is built".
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
5. Detailed features: F00 to F16 and F35 (built); F17 and F18 (the rest of this batch)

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
- **All photos in one list (F35) comes straight after F14**, although it is a Should: the owner asked for it after using F12,
  and all it builds on exists by then. IDs are never renumbered, so the order of the rows in section 2 is the
  build order, not the numbers.
- **The other Should and the Stretch features last**, each its own low-priority feature: country (Should), seeing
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
| **F06** | Add a folder at any time | She adds another folder from My photos or the Welcome screen, names it, and its photos appear. (M-19's "only left-out images" wording and **Check them** can't occur until F08 adds the filter; F08 adds them. Picking the top of a drive adds nothing until F20 adds D-07.) | REQ-SCAN-01 (p), 03 (p), 12 (p), 26 (p), 27 (p), 29 (p), 33 (p); REQ-GROUP-04 (p); REQ-NFR-PERF-03 (p); REQ-NFR-USE-02 (p), 06 (p); REQ-NFR-SAFE-01 (p), 02 (p); REQ-NFR-PLAT-05 (p), 07 (p) | F03, F05 | Must |
| **F07** | Show by date taken and camera | She switches between Folder, Date taken and Camera, and the choice is remembered. (M-19's **Show them** switching Show by to Folder comes here.) | REQ-BROWSE-03 (p), 04 (p), 05 (p), 06 (p); REQ-GROUP-01 (p), 02 (p), 03, 06, 07 (p), 09 (p); REQ-SETTINGS-02 (p); REQ-NFR-PERF-02 (p); REQ-NFR-USE-02 (p) | F04, F06 | Must |
| **F08** | Leave out images that aren't photos | Icons and screenshots no longer clutter her photos; the side bar says how many were left out, and she can look at them. (Correcting a mistake comes with F09.) | REQ-SCAN-07 (p), 20 (p), 29 (p), 30 (p), 31 (p); REQ-BROWSE-01 (p); REQ-GROUP-01 (p), 04 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F07 | Must |
| F09 | Check the images left out | She marks a left-out image as a photo, or not a photo, one at a time or a whole folder, and can undo. From the photo view, she takes out an image that isn't a photo (CHG-03). | REQ-SCAN-07 (p), 20 (p), 25, 31 (p), 32 (p); REQ-GROUP-04 (p); REQ-NFR-PERF-02 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F08 | Must |
| F10 | Make albums and add a photo | She makes an album, adds the photo she is looking at, and looks inside her albums. | REQ-ALBUM-01, 02, 03, 05, 06 (p); REQ-SCAN-03 (p), 32 (p); REQ-BROWSE-06 (p); REQ-NFR-USE-02 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F09 | Must |
| F11 | Take photos out of albums, rename and delete albums | She tidies her albums without any risk to her photos. | REQ-ALBUM-04, 09, 10; REQ-NFR-SAFE-01 (p), 02 (p) | F10 | Must |
| F12 | Select several photos and add them to an album | She selects photos across groups and albums and adds them all to an album at once. (**Not a photo** for several at once, CHG-03, is left out for now: CHG-04.) | REQ-ALBUM-07 (p), 08, 11 (p); REQ-NFR-USE-02 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F07, F11 | Must |
| F13 | Full window mode | She looks at photos filling the window, steps with the arrow keys, and is told how it works. | REQ-BROWSE-10 (p), 11, 12, 13; REQ-SETTINGS-02 (p), 04 | F04, F07, F12 | Must |
| F14 | The Folders screen and changing a folder's name | She sees the folders Photopher looks in, with their photo counts, and can change how Photopher names them. | REQ-SCAN-01 (p), 03 (p), 33 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F06, F12 | Must |
| F35 | All photos in one list | She scrolls through all her photos in one list, newest first, with a heading for each month (CHG-09). | REQ-BROWSE-03 (p), 05 (p), 06 (p); REQ-GROUP-07 (p), 09 (p); REQ-ALBUM-07 (p), 11 (p); REQ-SETTINGS-02 (p); REQ-NFR-PERF-02 (p) | F07, F12, F13 | Should |
| F15 | Stop using a folder | She stops using a folder, warned first about albums and choices she would lose. | REQ-SCAN-12 (p), 21, 27 (p); REQ-ALBUM-06 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F09, F10, F14 | Must |
| F16 | Look for new photos | She presses **Look for new photos** after copying photos in, and is told what was found; an open photo stays open, or she is told why it has gone. | REQ-SCAN-09 (p), 10 (p), 26 (p); REQ-BROWSE-02 (p); REQ-NFR-PERF-03 (p); REQ-NFR-USE-06 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F05, F12, F14 | Must |
| F17 | A photo's file has gone | A photo deleted by another program since Photopher last looked disappears with a plain explanation when she tries to use it. | REQ-SCAN-09 (p), 26 (p), 32 (p); REQ-NFR-SAFE-01 (p), 02 (p) | F16 | Must |
| F18 | Files and folders that couldn't be read | She is told, in plain words, when something couldn't be read, and can see what. | REQ-SCAN-11 (p), 19; REQ-NFR-SAFE-01 (p), 02 (p) | F05, F14, F15, F16 | Must |
| F19 | Folders that can't be reached | Photos on an unplugged drive stay, faded, and come back by themselves when it is plugged in; another drive in its place is never mistaken for it. **From F13:** full window mode takes the place of the whole screen, so a lock starting there shows nothing yet, though input is held back. F19 draws the veil and panel over it. **From F15 to F18:** its plug-in check is the only lock that can start while selecting, so it takes the photos that have gone out of the selection and builds M-07 (CHG-13). It also builds D-08's words for a folder that can't be reached, and its recount after a lock; and M-09 in place of the damaged box for a photo in such a folder. **From F16:** only the button is kept from starting a look under a dialog, so the plug-in check needs its own rule for that. | REQ-SCAN-09 (p), 23 (p), 26 (p); REQ-GROUP-04 (p); REQ-ALBUM-06 (p), 07 (p); REQ-BROWSE-10 (p); REQ-NFR-PLAT-07 (p) | F13, F14, F15, F16, F17 | Must |
| F20 | Whole drives and the same place on another drive | She can add a whole drive after a warning, and two drives with the same folder are told apart. | REQ-SCAN-01 (p), 04 (p), 23 (p), 24, 33 (p) | F19 | Must |
| F21 | Files kept only online | Photos kept only online are never downloaded or shown, and the Folders screen says so in one plain line. **From F14:** a row has room for one line under its count today, so this feature makes room for a second: M-34 goes below "Inside *Pictures*, …" when both apply. (F18's note is on the page, not in a row.) | REQ-SCAN-01 (p), 30 (p), 32 (p) | F14, F17 | Must |
| F22 | Larger text and high contrast | She makes the text larger or the colours stronger, and Photopher follows her computer's own settings. **Owner check carried from F03:** with Windows high contrast on, a folder tile's hover text is a white box with black words and a black outline (style guide 7.13). | REQ-NFR-USE-07 (p), 08 (p), 11; REQ-SETTINGS-02 (p) | F13 | Must |
| F23 | When Photopher itself goes wrong | A full disk, a stopped scan or a crash is explained in plain words, and nothing of hers is affected. **From F15, to settle when detailed:** if Photopher can't work out what stopping a folder would lose, **Stop using this folder** does nothing and says nothing. Give that a message too (needs a `CHG-…`). **From F16:** a look that stops early says nothing yet, though the last look's message has gone by then. | REQ-NFR-REL-01; REQ-NFR-USE-03 (p) | F16 | Must |
| F24 | Backup and automatic repair | If Photopher's own information is damaged, it repairs itself from a backup, or starts again safely. | REQ-NFR-REL-02 | F23 | Must |
| F25 | Show by country | She groups photos by the country they were taken in. **To settle when detailed:** it makes five choices in Show by, before **All photos** (CHG-09). The style guide allows for four. **From F35:** four take about 600 of the 720 px there are at 1024 wide with larger text, and Country needs roughly 115 more, so look at that layout first. | REQ-GROUP-07 (p), 08, 09 (p); REQ-BROWSE-03 (p), 05 (p); REQ-NFR-OFF-02 (p) | F07 | Should |
| F26 | See images she said are not photos | She finds an image she wrongly said is not a photo and marks it as a photo after all. | REQ-SCAN-28 | F09 | Stretch |
| F27 | RAW camera files | Her Canon, Nikon and Sony RAW files appear as photos. | REQ-SCAN-14 | F04 | Stretch |
| F28 | Videos | Her MP4 videos appear among her photos, marked as videos, and she can play and copy them. **From F13, to settle when detailed:** controls in full window mode take no keyboard focus, and Space and Enter do nothing there, so decide how the play controls work with the keyboard. | REQ-SCAN-15; REQ-BROWSE-08, 09, 10 (p); REQ-SHARE-01 (p) | F13 | Stretch |
| F29 | Edit: turn, crop and save a copy | She turns or crops a photo and saves the result as a copy, which appears in **Photopher copies** and in the original's albums. **From F14:** the Folders screen lists every tracked folder with **Change name** and **Stop using this folder**, so the copies folder needs a row of its own kind. Settle too what happens to copies whose originals are forgotten with a stopped folder. **From F16:** **Look for new photos** is greyed out while editing, and an open photo changed by another program is read again after a check, so settle what that does to an unsaved edit. | REQ-EDIT-01, 02, 03, 04, 06; REQ-SHARE-03, 05, 06; REQ-GROUP-12; REQ-SCAN-07 (p), 09 (p) | F10, F16 | Stretch |
| F30 | Change the original | She applies an edit to her original after confirming, safely even if interrupted. | REQ-EDIT-05; REQ-NFR-USE-05; REQ-NFR-SAFE-03 | F29 | Stretch |
| F31 | AI edition: work out what is in each photo | In the AI edition, each photo's contents are worked out during the scan, offline. | REQ-AI-01 (p), 02, 03; REQ-NFR-OFF-02 (p) | F05 | Stretch |
| F32 | AI edition: search by what is in photos | She types "cat" and sees her photos of cats. | REQ-AI-04, 05; REQ-BROWSE-06 (p); REQ-SCAN-03 (p); REQ-ALBUM-07 (p), 11 (p) | F12, F31 | Stretch |
| F33 | A library of 50,000 photos | Photopher stays quick with 50,000 photos. **From F35:** the list of all photos looks through every changed list once on the window's thread; measure that on 2 cores. | REQ-NFR-PERF-04, 05 | F24 | Stretch |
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
| REQ-SCAN-03 | Must | F06, F10 (from an album), F14 (from Folders), F32 (search results, Stretch part) |
| REQ-SCAN-04 | Must | F02 (no whole-drive option), F20 (user-picked drive top) |
| REQ-SCAN-05 | Must | F02 (found at any depth), F03 (browsed) |
| REQ-SCAN-06 | Must | F00 (decoding), F02 |
| REQ-SCAN-07 | Must | F08 (the filter, reviewing), F09 (correcting mistakes, also from the photo view, CHG-03), F29 (copies never left out, Stretch part) |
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
| REQ-SCAN-20 | Must | F08 (the count, the list, looking at an image), F09 (marking, whole folder, undo, images she took out of My photos, CHG-03) |
| REQ-SCAN-21 | Must | F15 |
| REQ-SCAN-23 | Must | F19, F20 |
| REQ-SCAN-24 | Must | F20 |
| REQ-SCAN-25 | Must | F09 |
| REQ-SCAN-26 | Must | F02 (first scan lock), F05 (startup check lock), F06 (folder-added lock), F16 (looking for new photos; an open photo and a group after a lock), F17 (without a lock), F19 (frozen dialogs, plug-in check, a selection after a lock) |
| REQ-SCAN-27 | Must | F03, F06, F15 |
| REQ-SCAN-28 | Stretch | F26 |
| REQ-SCAN-29 | Must | F02, F06, F08 (never counted or listed as left out) |
| REQ-SCAN-30 | Must | F02 (never opened or listed), F05 (a known photo that became stored only online goes missing and comes back), F08 (never counted or listed as left out), F21 |
| REQ-SCAN-31 | Must | F05 (the identity rule at every check), F08 (a changed image with no choice judged afresh), F09 (choices follow identity) |
| REQ-SCAN-32 | Must | F05, F09 (choices kept while missing), F10 (albums kept while missing), F17, F21 |
| REQ-SCAN-33 | Must | F02, F03, F06, F14, F20 |
| REQ-BROWSE-01 | Must | F00, F02, F03, F08 (no previews made for left-out images) |
| REQ-BROWSE-02 | Must | F04, F16 (removed after a lock) |
| REQ-BROWSE-03 | Must | F07, F35 (all photos, CHG-09, Should part), F25 (country choice, Should part) |
| REQ-BROWSE-04 | Must | F00, F02, F04 (details in the photo view), F07 |
| REQ-BROWSE-05 | Must | F03, F07, F35 (all photos, no groups, CHG-09, Should part), F25 (country, Should part) |
| REQ-BROWSE-06 | Must | F04, F07 (date and camera groups, loose photos), F10 (album sets), F35 (the list of all photos, Should part), F32 (search results, Stretch part) |
| REQ-BROWSE-07 | Must | F04 |
| REQ-BROWSE-08 | Stretch | F28 |
| REQ-BROWSE-09 | Stretch | F28 |
| REQ-BROWSE-10 | Must | F13, F19 (a lock in full window mode), F28 (video part, Stretch) |
| REQ-BROWSE-11 | Must | F13 |
| REQ-BROWSE-12 | Must | F13 |
| REQ-BROWSE-13 | Must | F13 |
| REQ-GROUP-01 | Must | F02, F03, F07 (date and camera tiles), F08 (tiles say nothing about left-out images) |
| REQ-GROUP-02 | Must | F03, F07 |
| REQ-GROUP-03 | Must | F07 |
| REQ-GROUP-04 | Must | F02, F03, F06 (nested tracked folders), F08 (left-out images), F09 (images she said are not photos), F19 (unreachable folders) |
| REQ-GROUP-05 | Must | F03 |
| REQ-GROUP-06 | Must | F07 |
| REQ-GROUP-07 | Must | F07, F35 (undated photos in the list of all photos, Should part), F25 (place not known, Should part) |
| REQ-GROUP-08 | Should | F25 |
| REQ-GROUP-09 | Must | F03, F07, F35 (the list of all photos, Should part), F25 (country, Should part) |
| REQ-GROUP-11 | Must | F03 |
| REQ-GROUP-12 | Stretch | F29 |
| REQ-GROUP-13 | Should | F03 |
| REQ-ALBUM-01 | Must | F10 |
| REQ-ALBUM-02 | Must | F10 |
| REQ-ALBUM-03 | Must | F10 |
| REQ-ALBUM-04 | Must | F11 |
| REQ-ALBUM-05 | Must | F10 |
| REQ-ALBUM-06 | Must | F05 (missing rows keep memberships), F10, F15 (leaving albums when a folder is stopped), F19 (unavailable stay shown) |
| REQ-ALBUM-07 | Must | F12, F35 (in the list of all photos, Should part), F19 (a selected photo removed, explained), F32 (search results, Stretch part) |
| REQ-ALBUM-08 | Must | F12 |
| REQ-ALBUM-09 | Must | F11 |
| REQ-ALBUM-10 | Must | F11 |
| REQ-ALBUM-11 | Must | F12, F35 (in the list of all photos, Should part), F32 (search results, Stretch part) |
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
| REQ-SETTINGS-02 | Must | F02 (tracked folders and names), F07 (Show by), F13 ("don't show again"), F35 (All photos remembered, Should part), F22 (text size, high contrast) |
| REQ-SETTINGS-04 | Must | F13 |
| REQ-NFR-PERF-01 | Must | F01 (measured), F02 (first scan) |
| REQ-NFR-PERF-02 | Must | F01 (measured), F03 (browsing, previews), F04 (photo open), F07 (changing Show by), F09 (the preview of an image marked as a photo), F35 (scrolling through all photos, Should part) |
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
12. **What she asked to save is saved, even if she closes the window straight after.** A new service the window saves
    through is wrapped as the others are (HLD 4.12). A check of her folders is not such a save: closing stops it.
13. **A new dialog says when it is under way**, so that no look for new photos starts under it (`DialogFlow`, HLD 4.3).

---

## 5. Detailed features

F00 to F16 and F35 are built and merged; their sections are kept as built. F17 and F18 are the rest of this
batch, in build order.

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

---

### F07 Show by date taken and camera

**Goal.** She chooses to see her photos by folder, by the date they were taken or by camera, goes
into a year and a month to find the photos she wants, and finds the same choice in force the next
time she opens Photopher.

**Scope: in.**
- **Show by** in My photos' top bar, at every level and on My photos' empty states: "Show by:" and
  three joined buttons, **Folder**, **Date taken**, **Camera**, with the current one in the chosen
  look. It is the top bar's first group, at the left, so **+ Add a folder** stays where it is.
  **Interim:** ux.md 3.1 lists four buttons; **Country** is not shown until F25.
- **Changing Show by** goes to the top level of the new grouping (ux.md 4.2 rule 4), wherever she
  was. There is no way "back" to the group she left: **Up**, Escape and the mouse's back button move
  only within the grouping on screen (ux.md 4.1), and do nothing at its top level.
- **By date taken** (C-Grouping). REQ-GROUP-03, quoted: "The top level lists one tile for each year
  that has photos." "Going into a year lists one tile for each month in that year that has photos."
  "Going into a month shows its photos. There are no smaller date groups." So a year with one month
  still shows that month's tile: combining chains is a rule for folders only. The year and month are
  those recorded in the photo, as the catalog stores them, with no time zone worked out.
  REQ-BROWSE-04, quoted: "The date a file was created or last changed on disk is never used as a
  photo's date."
- **By camera** (C-Grouping). REQ-GROUP-06, quoted: "The top level shows one group per camera make
  (for example "Canon", "Apple")." "Going into a make shows one sub-group per camera model of that
  make." "Each group is named as recorded in the photos." "A photo with a recorded camera make but
  no recorded model sits **loose inside its make group**, after the model sub-groups". "A photo
  with no recorded make sits loose at the top level", even if a model is recorded.
- **Loose photos.** REQ-GROUP-07, quoted: photos missing the detail "are **not** put in a group of
  their own. They sit **loose at the top level**, shown **after** all the top-level group tiles".
  Each set has its heading and one-line reason from ux.md 3.2: "Date not known", "Camera not known",
  and inside a make "Model not known". If no photo has the detail, there are no tiles, only the
  heading, its reason and every photo (UX-07).
- **Order.** REQ-GROUP-09, quoted: "Dates run **newest first**: the most recent year first, and
  within a year the most recent month first." Makes, and models within a make, are in A to Z order
  by the name order F03 built (`NameOrder`, HLD 2.3). "**The same photo order applies everywhere**":
  F03's photo order, loose photos included.
- **Headings** over a group's own photos: "Photos taken in December 2019" and "Photos taken with a
  Canon EOS 450D" (ux.md 3.2). Tiles have their collage and count as in Folder, and the same "so far"
  count during a lock.
- **The path row**: "My photos › 2019 › December", "My photos › Canon › Canon EOS 450D", with
  **‹ Up to …** and every earlier part a button. The full place under the path and the hover text on
  tiles are for Folder only (REQ-GROUP-13, quoted: "This applies only when grouping by folder
  location.").
- **The photo view from the new groupings.** **Previous**, **Next** and the arrow keys step only
  through the set she opened the photo from (ux.md 4.2 rule 6): the month's photos; the model's
  photos; the "Date not known" or "Camera not known" photos only; or one make's "Model not known"
  photos only. "Photo N of M" counts that set. **‹ Back to …**, Escape and the mouse's back button
  return to the same level at the same scroll position, as in F04.
- **What is remembered between runs: the Show by choice, and nothing else.** REQ-BROWSE-03, quoted:
  "The default grouping is **folder location**. It is used the first time the app is used." "After
  that, the grouping the user last chose is remembered between uses". She starts at the top level
  (UX-03 step 1), not in the group she was last in.
- **The settings file** (C-SettingsFile, C-Prefs; HLD 6.4, ADR 0005), which arrive here with Show by
  as their one setting; later features add theirs. C-Root reads it before the window opens, so My
  photos never shows one grouping and then another. The choice is saved first and then shown: HLD
  6.4 says "A setting that can't be saved (disk full) is not changed on screen"; M-26 comes with
  F23 (section 4 rule 8). **Interim until F24 (repair):** a settings file that can't be understood
  gives the defaults, with nothing said, and is replaced when a setting is next saved. The kotlinx
  serialization library goes through the licence check.
- **M-19's Show them** (UX-04 step 5) now switches Show by to Folder, whatever it was, and saves that
  like any other choice, then goes to the folder's top-level group as F06 built it. The notice stays
  until **OK**. If the choice can't be saved, nothing changes and she stays where she is.
- **During a lock**, Show by looks unavailable and does nothing. Under the startup check or a folder
  being added, new photos appear in the years, makes or loose photos on screen as they are found. If
  the level she is on no longer exists after a change, the nearest existing level shows (F03's rule,
  now for every grouping; M-18 is F16).
- **HLD.** The builder records the date and camera keys and levels, the loose sets as photo view
  sources, the settings read at start and the damaged-settings interim.

**Scope: out.**
- **Country** and "Place not known" (F25). The **Search** box (F32).
- **Select**, keeping a selection across Show by, and Show by moving to the path row while selecting
  (F12).
- The other settings and the Settings screen (F13, F22). Backing up and repairing the settings file
  (F24).
- Left-out images (F08): until then icons and screenshots are photos here too, most of them under
  "Date not known" and "Camera not known".
- Faded tiles and photos, and M-08 (F19).
- Remembering her place in each grouping: ux.md 4.2 rule 4 always goes to the top level.

**Requirements covered.**
- REQ-BROWSE-03 (p: folder, date taken and camera, the default, remembered; country is F25).
- REQ-BROWSE-04 (p: photos grouped by the date and camera recorded in them).
- REQ-BROWSE-05 (p: date and camera; country is F25).
- REQ-BROWSE-06 (p: date and camera groups and loose photos).
- REQ-GROUP-01 (p: year, month, make and model tiles), REQ-GROUP-02 (p: date and camera, with loose
  photos at the top level), REQ-GROUP-03, REQ-GROUP-06, REQ-GROUP-07 (p: date, camera and
  model not known; "Place not known" is F25), REQ-GROUP-09 (p: dates, cameras and loose photos;
  country F25).
- REQ-SETTINGS-02 (p: the grouping kept after closing and reopening).
- REQ-NFR-PERF-02 (p: "changing the grouping" shows "no lag the owner can notice").
- REQ-NFR-USE-02 (p: "find the photos from a given month and year").

**UX items covered.**
- **UX-07**: steps 1 to 3; variations "Camera", "No photo has the detail" (date and camera) and
  "Next start". Not: "Country" (F25), "While selecting" (F12).
- **UX-03**: step 1's "shown by the grouping the user last chose".
- **UX-01**: step 3's "shown by **Folder**", as the default on first use.
- **UX-04**: step 5, **Show them** switching Show by to Folder.
- **UX-08**: steps 3 and 5 for a photo opened from a date or camera group or from loose photos.
- **S-02** My photos (p): Show by, and every level by Date taken and Camera; ux.md 3.1 column "Show
  by" for My photos and "Parts of the top bar" item 3 (without Country); 3.2 "Group tiles first" and
  "Photos second" (the month and model headings; the three loose headings with their reasons; not
  Country).
- **S-03** Photo view (p): its source sets and **‹ Back to …** for the new groupings.
- **S-10** Please wait (p): Show by greyed out; ux.md 3.4 "The view does not change", for My photos
  in the new groupings.
- **M-19** (p: **Show them** with the switch).
- **ux.md 4.1** (Up and Back in the new groupings); **4.2** rules 3, 4 and 9 (Escape and the mouse's
  back button), and rule 6 (month and model groups, "Date not known", "Camera not known" and "Model
  not known"; not "Place not known").
- **T-10**; **T-03** and **T-05** for the new groupings.
- **Visual items**: style guide 7.3 (Show by), 7.7 (top bar groups and wrapping, path row, section
  headings with a reason line), 7.6 (group tiles), 7.1 (chosen, and chosen while greyed out), 7.11
  (the "so far" count); section 9 (changing Show by is never animated); V-D01, V-D03, V-D18; V-T03,
  V-T06, V-T10.

**Components touched.** C-Grouping (p: date and camera levels, loose photos, sequences), C-Domain
(p: `ShowBy`, `GroupKey`, settings), C-Nav (p: changing Show by, loose sets as photo sources),
C-BrowseUi (p), C-PhotoUi (p: set, path and Back label), C-AfterChange (p: **Show them**), C-Prefs
(p: Show by), C-SettingsFile, C-Root (p: settings at start), C-Shell (p: top bar), C-Kit (p: joined
choices, heading with a reason), C-KeyRouting, C-Strings (month names, headings), C-Licences (p:
kotlinx serialization).

**Acceptance criteria.**
1. Show by shows in My photos at every level and on the empty states, with **Folder** chosen on a
   first start. It is not in the photo view.
2. From inside any group, pressing another choice shows the top level of that grouping and marks it
   as chosen.
3. By Date taken: a tile per year with photos, newest first, then "Date not known" with its reason
   and the undated photos. In a year: a tile per month with photos, newest first, and no "Photos
   taken in…" heading. In a month: "Photos taken in December 2019" and its photos. A year with one
   month still shows the month tile. A photo with no recorded date is under "Date not known"
   whatever its file dates.
4. By Camera: makes A to Z, then "Camera not known". In a make: models A to Z, then "Model not known"
   with its reason naming the make. In a model: its heading and its photos. A photo with a model but
   no make is under "Camera not known".
5. A heading and reason show only when there are photos under them. With no photo dated, Date taken
   shows no tiles, only "Date not known" and every photo.
6. For each of the three groupings, a unit test on a mixed library finds that every photo in the
   snapshot is reached exactly once, and that the tile counts plus the loose photos equal the total.
7. Photos everywhere are newest taken first, equal times by full path A to Z, undated last by full
   path.
8. The path, **Up**, Escape, the mouse's back button and the scroll position when going back up work
   in the new groupings as they do in Folder. No full place under the path and no hover text show
   there.
9. A photo opened from a month, a model, or each kind of loose set steps only within that set, with
   "photo N of M" and greyed-out ends to match, and Back returns to the same level and scroll
   position.
10. After closing and reopening, My photos opens at the top level of the grouping last chosen, the
    startup check's lock included, and Folder never shows first. (End-to-end test for each choice.)
11. Settings tests: a round trip through the real file; a missing file gives Folder; a file that
    can't be understood gives Folder with nothing said, and the next choice is saved; a failed save
    leaves the grouping on screen and the file as they were.
12. With Show by on Date taken or Camera, adding a folder and pressing **Show them** on M-19 shows
    Folder as chosen, at that folder's group; the notice stays until **OK**; the next start opens by
    Folder.
13. While a folder is added with Show by on Date taken, its photos appear in their years, and Show by
    looks unavailable and does nothing.
14. The top bar with Show by, a level of each new kind, and each loose heading fit at 1024 × 640 in
    all four appearance combinations, with a long make and model name.
15. The build, all automated tests and the build checks pass on the development machine.
16. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02), with the
    generated 10,000-photo library added through **+ Add a folder**: changing Show by back and forth,
    and going in and out of years, months, makes and models, show no lag the owner can notice.
17. **Owner check** in the running app, with a few real photos in a tracked folder: find the photos
    from a month and year you know; open one and step through the month; close and reopen
    Photopher, and it is still by Date taken.

**Depends on.** F04, F06 (the top bar, M-19 and **Show them**; through it F05, the start-up).

**Priority.** Must.

**Deferred questions** (for the feature builder).
1. **"a" or "an" before a camera name.** ux.md 3.2 gives "Photos taken with **a** Canon EOS 450D" and
   "These photos were taken with **a** Canon, but…", which read wrongly for names such as "Apple".
   Suggested: "an" when the name starts with a, e, i, o or u, otherwise "a", as two string resources
   each (a few names, such as "HTC", will still read slightly wrongly). Wording with no "a" at all
   would need a `CHG-…`.
2. **How a model is written in its heading.** The UX example has a model recorded as "Canon EOS
   450D", which already holds the make. A model recorded as "iPhone 12" does not. Suggested: the tile
   and path use the model as recorded (REQ-GROUP-06), and the heading uses the same make-and-model
   text as the photo view's **Camera** line. **Known flaw in that text:** the current code
   (`Formats.kt`) drops the make only when the model starts with the whole make, so "NIKON
   CORPORATION" with "NIKON D750" (both in the generated library) reads "NIKON CORPORATION NIKON
   D750". Suggested: also drop the make when the model starts with the make's first word, in both
   places.
3. **Makes or models that differ only in capitals** ("SAMSUNG" and "samsung"). One group or two?
   (Spaces at the ends are already trimmed when the details are read.) REQ-GROUP-06 says only "Each
   group is named as recorded in the photos." Suggested: one group per name as recorded; the name order
   puts such groups side by side. Look at it again if real photos show it often.
4. **What Back says for loose photos.** UX-08 names **‹ Back to …** after the group the photo was
   opened from, but loose photos are in no group. Suggested: the level they sit in, "‹ Back to My
   photos" or "‹ Back to Canon", with the path in the photo view reading the same.
5. **Two details of changing Show by.** The UX doesn't say what pressing the choice already in force
   does, or where the new top level is scrolled to. Suggested: pressing it does nothing, since
   nothing is changed; the new top level always starts at the top of the list.

---

### F08 Leave out images that aren't photos

**Goal.** Icons, screenshots and other images that clearly aren't photos no longer sit among her
photos; the side bar says how many were left out, and she can look at any of them.

**Where F08 stops and F09 starts.** F08 leaves images out, counts them, lists them and shows them. F09
lets her say **It's a photo** or **Not a photo**. **Interim until F09:** a photo left out by mistake
can be seen in Images left out but not put back among her photos. That is acceptable only because
nothing ships before the Musts are complete, and it is a reason to build F09 straight after F08.

**Scope: in.**
- **The filter** (C-Classifier, with the facts C-Metadata gives it), run by the scanner in every
  check on each new or changed image. REQ-SCAN-07, quoted: "The filter is **best effort** for now. It
  will be refined after user testing." "An image whose own recorded details show it was taken by a
  camera or phone is shown as a photo." "Typical icons and interface graphics are left out."
  "Screenshots are left out like other non-photo images." **The rule, in order** (owner decision,
  Step 4 review):
  1. camera details recorded in the image: always a photo;
  2. otherwise, left out only on a **clear sign** that it is an icon, an interface graphic or a
     screenshot;
  3. **when in doubt, show it as a photo.** So photos from messaging apps, scans and edited pictures
     with no camera details stay among her photos.

  The owner accepts that some screenshots will therefore appear among the photos: for example, iPhone
  screenshots are full-size PNGs named like photos (`IMG_nnnn.PNG`), and Windows names screenshots in
  the computer's own language. The builder chooses the exact signs and thresholds on the fixtures, and
  reports them at the gate with what they get wrong.
- **What happens to a left-out image.** It has a catalog row, and is in no group, collage or count of
  photos in any Show by. It gets no preview (REQ-BROWSE-01, quoted: "No thumbnails are made for
  filtered-out images.") and, in the AI edition, no analysis. The details are read before the picture
  is decoded, so a left-out image is not decoded in a scan. The one exception (owner decision, F08
  review): a small image that would be left out only because its header allows transparency is decoded
  to check that it really has see-through parts. If it is solid, it is a photo.
- **Later checks** (C-Scanner):
  - **an unchanged left-out image is not opened again.** Today the walker reads again any file with
    no preview (HLD 2.3, 4.2). A left-out image never has one, so the rule must become "unchanged,
    and has a preview if it is a photo", or every startup check would read them all;
  - a changed image that is still the same (F05's identity rule) is judged afresh. REQ-SCAN-31,
    quoted: "Where the user has made no choice about an image, the filter judges a changed file
    afresh". From photo to left out, it leaves the groups and its preview is deleted; from left out
    to photo, it appears with a new preview. It keeps its row either way;
  - a different file in its place is a new image, judged as new;
  - a left-out image that goes missing leaves the count and the list. If its file returns, it is read
    and judged like any other returned file.
- **Libraries scanned by earlier builds.** Every row they hold is marked as a photo, and unchanged
  files are not opened, so the filter would never see them. **The owner chose to reset the development
  library once** (Step 4 review), rather than have the scanner read again every row with an older
  `details_version`. So F08 raises the catalog's development generation, though no table changes. ADR
  0020 and HLD 3.6 raise it only when a schema changes, so the builder amends both to allow it also,
  before the first release, when stored judgements must be made again. **What the owner sees once:**
  the old catalog is replaced by an empty one, Welcome shows again, the folders have to be chosen and
  named again, and the first scan judges every image. The Show by choice is kept, because it is in the settings file.
  Only development data is affected.
- **Folder groups depend only on photos.** REQ-GROUP-04, quoted: "A folder is shown as a group only
  if it holds photos, directly or at any depth inside it. Left-out and ignored images make no
  difference to which folder groups are shown, skipped or combined". A folder with only left-out
  images has no tile, and one is ignored when chains are combined. Tiles and headings say nothing
  about left-out images.
- **The side bar entry** (UX-10 "The way in"): "12 images left out", "1 image left out" or "No images
  left out", pinned at the bottom of the side bar, always there and always clickable except during a
  lock. It shows the warning triangle while there are any. The count is in the library snapshot: every
  present left-out image, each once, however tracked folders overlap. During a lock it is greyed out
  and keeps counting as images are found.
- **Images left out** (S-12; C-Review, C-ReviewUi), opened by that entry:
  - the heading, the explanation, "12 images, in 3 folders", and the list, read from the catalog each
    time S-12 opens;
  - **the list by folder.** REQ-SCAN-20, quoted: "Images are listed under the folder that directly
    holds them. Each folder is shown by the friendly name of the tracked folder whose top-level group
    it belongs to […], followed by the real folder names below it, for example "Pictures › WhatsApp ›
    Sent". Folders are in alphabetical order of these names, and the images in each folder by file
    name, A to Z." Both use F03's name order. Each heading has the full place under it. A folder
    inside a hidden folder of another tracked folder starts with its own name;
  - **each row:** the file name and **Show**. No previews are in the list. A long list loads only the
    rows in view;
  - **Show** puts the image in the picture area, as large as fits and the right way up, with its file
    name. It is read at that moment through C-Files' guard (HLD 4.9), so a file now stored only online
    is never opened (REQ-SCAN-30), and the picture is never stored. "Loading…" shows meanwhile.
    Showing another row replaces it. Nothing is being shown when S-12 opens;
  - both layouts: the picture beside the list, or under its row in a narrow window (style guide 7.16);
  - with nothing left out, the "There are no images waiting to be checked…" text (UX-28).
- **Interim wording.** The explanation's last two sentences are about buttons that come with F09, so
  until then it is only: "Photopher left these images out of My photos because they don't look like
  photos, for example icons, pictures saved from websites, or screenshots."
- **Moving between My photos and S-12.** S-12 is the second place in the side bar, so the side bar now
  switches. ux.md 4.2 rule 2: clicking **My photos** "returns to the same group and scroll position".
  The entry can also be used from the photo view; **My photos** then returns to the group, not to the
  open photo. In S-12 there is no **Up** or **Back**, and Escape and the mouse's back button do
  nothing. The message bar stays as it is when she moves.
- **M-19's left-out wording** (UX-04): when an added folder has left-out images and no photos,
  "Finished looking in *Downloads*. No photos were found, but 4 images were left out because they
  don't look like photos." with **Check them**, which opens S-12, and **OK**. Like **Show them**,
  **Check them** leaves the notice in place. For a folder with both, M-19 counts only the photos and
  doesn't mention the rest. The "already in Photopher" wording is unchanged.
- **The empty state with left-out images** (UX-02, UX-28): "We didn't find any photos in your
  folders." gains "4 images were left out because they don't look like photos. You can check them."
  with **Check them**.
- **perfReport** (C-PerfReport): the first scan now runs the filter, so the note that non-photos get
  previews goes, here and in HLD 6.5. From the library's manifest it also prints how many photos were
  left out and how many non-photos were shown as photos.
- **The safety-of-originals hash test** is extended to opening S-12 and showing images.
- **New photos are counted as photos only** (C-Scanner). Before F08, `ScanResult.newPhotos` counts
  every inserted row; HLD 4.2 counts "new rows judged photos". F08 makes it count only those.
- **HLD.** The builder records the filter's rules and facts, the walker's changed "unchanged" rule,
  the verdict changes and left-out count in the change sets and snapshot, and the wider rule for
  raising the generation (HLD 3.6 and ADR 0020, above).

**Scope: out.**
- **It's a photo**, **Not a photo**, **None of these are photos**, **Undo**, M-04, the marked rows, "No
  images left to check", the rest of the explanation, and the rule that her choice wins over the
  filter (F09). Images she said are not photos (F26).
- S-12 while a lock runs: until F16, no lock can start while she is on it. **Look for new photos** and
  M-31's left-out line (F16).
- An image whose file has gone, or is now stored only online, when she presses **Show** (F17), and one
  whose folder can't be reached, with its heading's "(can't be reached right now)" (F19). **Interim
  until then:** all of these show "This image can't be shown. The file may be damaged.", and the row
  stays.
- The entry greyed out while selecting (F12) and while editing (F29). Its images leaving when a folder
  is stopped (F15). M-26 (F23).
- Copies are never left out (F29). RAW files and videos (F27, F28).
- Judging unchanged images again after the filter's rules change later (deferred question 1).

**Requirements covered.**
- REQ-SCAN-07 (p: the filter, and reviewing what was left out; correcting mistakes is F09, copies
  F29).
- REQ-SCAN-20 (p: always reachable, the count in words, listed by folder and file name, screenshots
  among them, the image shown only on request, no stored previews. Marking, ignoring, a whole folder
  and undo are F09).
- REQ-SCAN-29 (p) and REQ-SCAN-30 (p): images in hidden or system folders, and files stored only
  online, are never counted or listed as left out.
- REQ-SCAN-31 (p: a changed image with no choice is judged afresh).
- REQ-BROWSE-01 (p: no previews made for left-out images).
- REQ-GROUP-01 (p: "Group tiles say nothing about left-out images"), REQ-GROUP-04 (p: folder groups
  depend only on photos).
- REQ-NFR-SAFE-01 (p), 02 (p): the hash test extended.

**UX items covered.**
- **UX-10**: "The way in" (greyed out during a lock only); steps 1 (with the interim explanation), 2
  (rows with **Show** only) and 3; step 8's first sentence. Variations: "No images left out" (without
  the Stretch button), "Screenshots", "The image can't be shown", "A long list" (scrolling only). Not:
  steps 4 to 7 and the rest of 8, "The user marks the last image" and both "Disk full" variations
  (F09, with M-26 in F23), "The image's folder can't be reached right now" (F19), "The image's file
  has gone" (F17), "A scan lock while on S-12" (F16), "The user stops using a folder" (F15).
- **UX-02**: variation "No photos found", its third line with **Check them**, and the side bar's count.
- **UX-03**: step 3's "The side bar's left-out count is brought up to date too."
- **UX-04**: variations "The folder holds no photos, only left-out images" (its Folders row is F14)
  and "The folder holds photos and left-out images".
- **UX-06**: variation "A folder with only left-out images", and the left-out part of "Combined
  chain".
- **UX-28**: rows "Folders chosen, no photos, but images left out" and "Images left out (S-12)".
- **S-12** Images left out (p: everything but marking, undo and the Stretch part).
- **S-02** My photos (p): ux.md 3.2 "Folder groups depend only on photos", the left-out part; the
  empty state's third line.
- **S-10** Please wait (p): ux.md 3.4 "The side bar's left-out count".
- **M-19** (p: the left-out wording and **Check them**; with F06 and F07 this completes it).
- **ux.md section 2** (the side bar's left-out entry); **3.1** row "Images left out (S-12)"; **4.1**
  last bullet; **4.2** rules 1 and 2 (My photos and Images left out) and 9 (Escape does nothing in
  S-12).
- **T-01**; **T-19** (p: the count).
- **Visual items**: style guide 7.5 (place items, current item, pinned group, the left-out entry),
  7.16 (page, both layouts, folder headings without a button, rows normal and being shown, picture
  area, no images waiting), 7.12 (empty states), 7.10 (message bar with **Check them**; dashed message
  box), 7.6 (tiles say nothing about left-out images); section 9 (nothing in S-12 is animated);
  V-D46, V-D47, V-D52, V-D53 (not marked rows), V-D55, V-D58; V-T25.

**Components touched.** C-Classifier, C-Metadata (p: classifier facts), C-Scanner (p: judging,
unchanged left-out images, M-19's left-out count), C-CatalogDb (p: verdict changes in change sets,
the left-out list, development generation), C-Library (p: left-out count), C-ThumbStore (p: follows
"no longer a photo"), C-Grouping (p: S-12 headings; tests that left-out images change nothing),
C-Review (p: list and show), C-ReviewUi (p), C-Decoder, C-Files, C-Nav (p: side bar sections), C-Shell
(p: the entry), C-BrowseUi (p: empty state), C-AfterChange (p: M-19), C-Messages (p: M-19's third
row), C-KeyRouting (p), C-Kit (p: place item with icon, review rows, picture area), C-Strings, C-Domain
(p), C-Root, C-PerfReport (p).

**Acceptance criteria.**
1. Classifier unit tests cover the rule's three steps and each chosen sign.
   - **Fixtures that must pass:** images with camera details are photos, in every format, whatever
     their name or size; typical icons, typical interface graphics and clearly marked screenshots
     (those carrying one of the chosen signs) are left out.
   - **Fixtures that are only reported:** messaging-app photos, scans and edited pictures with no
     camera details, and screenshots with no clear sign. The gate report lists the signs and
     thresholds, and what the filter decided for each of these.
2. After a first scan of a mixed temp folder, left-out images are in no tile, collage, count, heading
   or loose set in any of the three groupings, and have no stored preview. The entry's count equals
   the number left out.
3. A folder with only left-out images has no tile at any level; a chain with left-out images in one of
   its upper folders is still combined.
4. With a recording `FileSystemPort` and a folder holding photos and left-out images but no damaged
   files (those are read again at every check, F05), a second check with no changes opens no file.
5. Scanner tests: a changed image with the same date and camera is judged again and keeps its ID, both
   from photo to left out (it leaves the snapshot and its preview is deleted) and back (it returns
   with a preview); an undated changed image is a new one; a left-out image that is deleted leaves the
   count, and one put back unchanged is judged again and returns to it. The result's new-photo count
   leaves out new left-out images.
6. Images in hidden or system folders, and files the fake probe marks as stored only online, are
   neither counted nor listed. An image under two overlapping tracked folders is counted and listed
   once. Pressing **Show** on a listed image that the fake probe now marks as stored only online never
   opens the file and shows the interim wording.
7. A scan's change sets give the same snapshot, left-out count included, as loading the catalog
   afterwards.
8. A catalog made by the build before F08 opens empty, Welcome shows, and after choosing the folders
   its images are judged; the Show by choice is kept.
9. The entry reads "No images left out", "1 image left out" and "1,250 images left out", with the
   triangle only when there are any. During a lock it is greyed out, does nothing, and its count
   follows the images found.
10. S-12 shows the heading, the interim explanation, the count line, and folders and files in order
    under the right headings, including a folder inside a hidden folder of another. No image is opened
    until **Show** is pressed.
11. **Show** shows the image the right way up beside or under its row and marks the row; another
    **Show** replaces it; a damaged image shows "This image can't be shown. The file may be damaged."
    Nothing is written to the preview store.
12. From a group scrolled part-way, going to S-12 and pressing **My photos** returns to the same group
    and scroll position, in each Show by. From the photo view, it returns to the photo's group. Escape
    and the mouse's back button do nothing in S-12.
13. After adding a folder with only left-out images, M-19 has the left-out wording with **Check them**
    and **OK**; **Check them** opens S-12 and the notice stays. A folder with both counts only its
    photos.
14. With folders tracked and only left-out images in them, My photos shows the empty state with its
    third line and **Check them**, in every Show by.
15. The hash test passes with S-12 opened and every image shown.
16. The side bar with the entry, S-12 (with a long file name, a long heading, an image shown and
    nothing left out), M-19's new wording and the empty state fit at 1024 × 640 in all four appearance
    combinations; S-12's wide layout is checked at the narrowest width that shows it.
17. The build, all automated tests and the build checks pass on the development machine.
18. **Owner check** in the running app, on a temp app-data copy: put real photos, some photos saved
    from a messaging app, a few screenshots and a few icons in a folder and add it. The icons and
    clearly marked screenshots are in Images left out, not among the photos; **Show** shows each one;
    no real photo was left out; and the owner judges whether too many screenshots got through.
19. **Owner check** on the owner's development machine, limited to 2 cores (CHG-02): `perfReport` in
    both editions. The first scan and the rescans are no slower than before F08, beyond ordinary
    variation, and the counts of photos left out and non-photos shown go in the gate report.

**Depends on.** F07 (the three groupings and the settings file; through it F04's message box and
picture loading, F05's checks and F06's M-19 and notices).

**Priority.** Must.

**Deferred questions** (for the feature builder).
1. **Judging unchanged images again when the rules improve.** REQ-SCAN-07 says the filter "will be
   refined after user testing", but unchanged files are never opened, so new rules would reach only
   new and changed images. Until the first release, raising the development generation does it. After
   it, that would lose albums and choices, and no feature plans another way. A candidate is to read
   again, at the next check, every row with an older `details_version` (HLD 3.2 has the column, with no
   rule written for it). Suggested: nothing in F08; the HLD settles it before the first release.
2. **Wording for one image.** M-19 and the empty state give only the plural ("4 images were left out
   because they don't look like photos"). Suggested: "1 image was left out because it doesn't look
   like a photo.", with "You can check it." in the empty state, as F06 did with "1 photo found."
3. **What M-19 counts as left out.** Suggested, to match F06's answer for photos: every left-out image
   now in the folder, including any Photopher already knew.

---

### F09 Check the images left out

**Goal.** She puts right what the filter got wrong: in Images left out she says which images are photos
and which are not, one at a time or a whole folder, and in the photo view she takes out an image that
isn't a photo. Every mark can be undone.

**Scope: in.**
- **Her choice about an image, and the three states it gives** (C-CatalogDb). The HLD's `user_verdict`
  (`PHOTO`, `NOT_PHOTO` or null) can't tell CHG-03's image, which waits to be checked, from one marked
  in S-12, which doesn't. So it gains a third value, here called `LEFT_OUT`:

  | Her choice | Set by | The image is |
  |---|---|---|
  | none | – | what the filter says: a photo, or waiting |
  | `PHOTO` | **It's a photo** | a photo |
  | `LEFT_OUT` (new) | **Not a photo** in the photo view | waiting: counted and listed in S-12 |
  | `NOT_PHOTO` | **Not a photo** on a row, **None of these are photos** | neither shown, counted nor listed |

  - Her choice always wins over the filter, camera details included. The filter still judges every file a
    check reads, and its verdict is stored as now (HLD 2.3); her choice overrides it.
  - **Whether an image gets a preview follows the result, her choice included.** Today the scanner
    decides that from the filter's verdict alone.
  - **Every count and list of left-out images means waiting ones only**: the side bar, S-12, M-19 and
    the empty state. The two reads behind the side bar's count and S-12's list take only images with no
    choice, so they must also take those whose choice is `LEFT_OUT`. The photo reads and M-19's counts
    already use the effective verdict.
  - Neither `NOT_PHOTO` nor waiting images have a preview, a place in any group or any effect on which
    folder groups are shown. REQ-GROUP-04, quoted: "Left-out and ignored images make no difference to
    which folder groups are shown, skipped or combined".
  - **Earlier development libraries are reset once.** The column's `CHECK` allows only `PHOTO` and
    `NOT_PHOTO`, so it is widened and the catalog's development generation goes from 3 to 4 (ADR 0020).
    The owner sees Welcome again and chooses the folders again; Show by is kept, as it is in the
    settings file. The Kotlin `Verdict` type already has all three values.
- **It's a photo** (UX-10 step 4). The choice is saved, the row shows M-04, the count goes down, and the
  image is in all its groups at once, placed by the details the scan recorded. No lock.
  - **Its preview** is made in the background straight after the save, from the file, through C-Files'
    guard. Until it is stored the tile is the usual grey block. REQ-NFR-PERF-02, quoted: "Thumbnails
    appear within **5 seconds** of coming into view."
  - **If the preview can't be made** (damaged, gone or stored only online, disk full), the choice stands:
    UX-10 says of a damaged image "The buttons still work." The tile stays grey, and opening it shows
    M-10 as for any unreadable photo. The next check reads the file again, because a photo without a
    preview is not "unchanged" (F08). The same finishes the work if Photopher is closed first.
  - A preview that finishes after the image has stopped being a photo, through **Undo** or any later
    mark, must not be left in the store.
- **Not a photo** on a row (UX-10 step 5), and **None of these are photos** on a heading (step 7). The
  folder's mark is one write and one change set, covering only the images waiting directly in that
  folder. Rows she already marked keep their marks and their own **Undo**.
- **What S-12 shows while marks are made.**
  - Marked rows stay in place with M-04 until she leaves S-12, then are not listed again.
  - The count line counts waiting images and the folders that hold them. At none it reads "No images
    left to check", and the marked rows stay.
  - An image being shown stays in the picture area when its row is marked, so nothing jumps.
  - **When the list is read again** (HLD 4.9 does so when a change set touches images), rows she marked
    during this visit stay in their places with their status and Undo, though the catalog no longer
    lists them. Unmarked rows follow the catalog. A heading left with no rows goes. If the image being
    shown loses its row, the picture area goes back to its start line. If no rows are left at all,
    S-12 shows its text for nothing waiting.
  - The explanation gets its last two sentences (UX-10 step 1), replacing F08's interim wording.
- **Not a photo in the photo view** (CHG-03), in both layouts:
  - CHG-03, quoted: "it takes effect at once, with no "are you sure?", no scan lock and an **Undo**. The
    file is not touched";
  - an ordinary **Secondary** button (style guide 7.2; no new kind of button), last of the buttons that
    act on the photo. Today that is after **Copy picture**. **Add to album…** (F10) and **Edit** (F29) will go
    before it, and **Show in full window** (F13) after it, set apart (V-D32);
  - it needs only the catalog, so it also works while the photo is loading or shows M-10. During a lock
    it is greyed out like everything else;
  - **what she sees next** follows **Take out of this album** (UX-15 step 3): the next photo in the set,
    or the previous one if it was the last. If it was the only one, she goes back to the group or, if
    that has gone too, to the nearest level that still exists. M-18 is not shown, because it blames
    another program;
  - an action message (ux.md 3.5) says where the image went: M-35 (CHG-04), with **Undo** and **OK**.
    It is the first message with an **Undo**, so C-Messages and the message bar gain it;
  - **a double-click marks one image, not two.** The view moves on under the pointer, so the second
    click would take out the next photo. The builder chooses how to prevent it.
- **Undo** puts each image back **exactly as it was before that mark, her earlier choice included**. The
  HLD clears the choice, which would be wrong for an image she took out of My photos and then marked in
  S-12: with no choice, the filter would make it a photo again.

  | Mark | Undo gives | Undo lasts until |
  |---|---|---|
  | A row in S-12 | waiting again, out of My photos | she leaves S-12 |
  | A whole folder | exactly those images waiting again, and the button back | she leaves S-12 |
  | **Not a photo** in the photo view | a photo again in all its groups, its preview remade as above | **OK**, or the next action message (another **Not a photo**, or a copy) |

  - Moving around doesn't remove the photo view's message (ux.md 3.5), and it stays through a lock with
    its buttons greyed out. If she meanwhile marks that same image in S-12, alone or with its folder, the
    message goes. This departs on purpose from ux.md 3.5, where only **OK** or the next action message
    removes one: an **Undo** left there would silently do nothing.
  - If she presses its **Undo** while in S-12, the image's row goes and the count drops, by the rules
    above for reading the list again.
  - An Undo changes only images that are still there and still have the choice that mark gave them.
    The message goes either way.
  - Once the photo view's Undo has gone, **It's a photo** in S-12 puts the image right. Once a
    **Not a photo** in S-12 can no longer be undone, only F26 (Stretch) can.
- **Choices follow the image's identity** (C-Scanner). REQ-SCAN-31, quoted: "left-out and ignored images
  keep or lose the user's choices about them […] in the same way." For all three choices:

  | At a later check | Her choice |
  |---|---|
  | Unchanged | Kept. The file is opened only if it is a photo without a preview. |
  | Changed, same date taken and camera | Kept. Details are refreshed, and the preview too if it is a photo. |
  | A different file in its place, or a changed file with no date taken (as many screenshots are) | Gone. It is a new image, and the filter judges it. |
  | Missing, then the same file back | Kept, and applied when it returns. |
  | Moved to another tracked place | Not passed on. It is a new image there. |
  | A folder added inside or around its folder | Kept. It is one image with one choice. |
- **A save that fails** because the disk is full changes nothing on screen, for a mark or an Undo, and is
  logged (section 4 rule 8). In the photo view she stays on the photo. M-26 comes with F23.
- **The safety-of-originals hash test** is extended to every mark and its Undo.
- **HLD.** The builder records: the third choice, the three states and what the left-out count means
  (3.2, 4.9, C-Library, change sets); in 4.2, the filter judging every file read and her choice then
  winning (its diagram skips the filter where she has chosen); Undo restoring the earlier choice (2.3
  C-Review, 4.9); the photo view's mark, its message and the move to the next photo (2.3, 3.5, 4.10).

**Scope: out.**
- Seeing the images she said are not photos (F26, Stretch). That list holds `NOT_PHOTO` images only;
  those taken out in the photo view are already in S-12.
- **Albums** (F10): **Not a photo** is not shown when the photo view was opened from an album, and what
  happens to a photo that is in an album when it is taken out from My photos.
- Several photos at once, and S-12's entry greyed out while selecting (F12). Full window mode has no such
  button (F13).
- Forgetting choices when a folder is stopped, and D-08's box about them, which must count all three
  choices (F15).
- S-12 while a lock runs, with its marked rows (F16): no lock can start there until then. As built, a row
  marked during this visit stays listed even if its file has gone. UX-10 says such a row goes, so F16 and
  F17 must settle it.
- **Files gone or stored only online** (F17), and **folders that can't be reached** (F19). **Interim:**
  every mark works, as it needs only the catalog. An image marked as a photo gets a grey tile that opens
  to M-10. If its file is gone or online-only, the next check makes it missing; if its folder can't be
  reached, it stays as it is. F17 settles what happens when the file is found gone while its
  preview is being made; F19 shows the photo faded with "Can't reach".
- M-26, and M-25 when the disk is full as a preview is saved in the background (F23). The button for
  edited copies (F29: HLD 3.2 puts the copies folder before her choice, so there the button would do
  nothing) and for videos (F28).

**Requirements covered.**
- REQ-SCAN-07 (p: correcting mistakes, as amended by CHG-03; with F08 this completes its Must part).
- REQ-SCAN-20 (p: marking, a whole folder, undo, the count going down at once, and images she took out of
  My photos listed too, CHG-03; with F08 this completes it, apart from its Stretch pointer to F26).
- REQ-SCAN-25 (all, as amended by CHG-03; forgetting on stopping a folder is F15).
- REQ-SCAN-31 (p) and REQ-SCAN-32 (p): choices follow identity, and are kept while an image is missing.
- REQ-GROUP-04 (p: ignored images make no difference to folder groups).
- REQ-NFR-PERF-02 (p: the preview of an image marked as a photo).
- REQ-NFR-SAFE-01 (p), 02 (p): the hash test extended.

**UX items covered.**
- **CHG-03**: all but the album rule (F10).
- **UX-10**: step 1's full explanation; step 2's **It's a photo** and **Not a photo**; steps 4 to 7; the
  rest of step 8. Variations: "The user marks the last image"; "The image can't be shown", its last
  sentence; both "Disk full" variations (nothing changes; M-26 is F23). Not: "The image's folder can't be
  reached right now" (F19), "The image's file has gone" (F17), "A scan lock while on S-12" (F16), "The
  user stops using a folder" (F15).
- **UX-08** (p: the **Not a photo** button, both layouts, CHG-03).
- **UX-15** step 3, only as the pattern for what is shown next (the step itself is F11).
- **S-12** (p: marking and Undo; the Stretch part is F26). **S-03** (p: the new button).
- **M-04** (all). **M-35** (p: CHG-04; the sentence about albums is F10).
- **ux.md 3.5** (p: action messages with **Undo**).
- **Visual items**: style guide 7.16 (heading button and status, marked rows, the count line at none),
  7.2 (Secondary), 7.10 (message bar with two buttons; M-04), 7.14 (button row, both layouts), section 9
  (marking is never animated); V-D28, V-D53 (marked rows), V-D57.

**Components touched.** C-CatalogDb (p: choices, undo, reads by state, change sets), C-Domain (p),
C-Scanner (p: choices win and follow identity), C-Library (p: waiting count), C-Review (p: marks, undo,
previews), C-ReviewUi (p), C-ThumbMaker (p: from a path), C-ThumbStore (p), C-ThumbCache, C-PhotoUi (p),
C-Nav (p: the next photo after a mark), C-Messages (p: **Undo**), C-Shell (p: message bar), C-Kit (p: row
and heading status, heading button), C-Strings, C-Root.

**Acceptance criteria.**
1. **It's a photo** on a row shows "Marked as a photo. It is now in My photos." with **Undo**. The count
   drops by one at once with no lock, and the photo is in its folder, date and camera groups. A folder
   that had no photos gains a tile. Its preview is stored soon after and fills the grey tile.
2. **Not a photo** on a row shows "Marked as not a photo." with **Undo**, asks nothing, and lowers the
   count. The image is in no group, and is neither counted nor listed when S-12 is next opened or after a
   restart.
3. **None of these are photos** marks exactly the images waiting directly in that folder, in one catalog
   write and one change set. Rows already marked, and sub-folders, are untouched. The heading reads "4
   images marked as not photos." or "1 image marked as not a photo." with one **Undo**, and the rows have
   none. Its Undo restores exactly those images and the button. The button is not shown once every row
   was marked one by one.
4. After the last image is marked, the count line reads "No images left to check", the side bar "No
   images left out", and the marked rows keep their **Undo**. After leaving and coming back they are gone,
   and S-12 shows its text for nothing waiting.
5. In the photo view, **Not a photo** on an image **with camera details** opens no dialog, starts no lock
   and at once takes it out of every group in all three groupings, deletes its preview, and lists and
   counts it in S-12. It is still there after a restart and another check. **It's a photo** there puts
   it back.
6. After **Not a photo** the photo view shows the next photo; after the last, the previous one; after the
   only one, the group or the nearest level that still exists, or the empty state if there are no photos
   left, never with M-18. This holds in a folder, a month, a camera model and a loose set. A double-click
   marks one image.
7. The photo view's **Undo** makes the image a photo again in its old place, with a preview. The message
   survives moving to a group and to S-12, and goes on **OK**, on another action message, and when that
   image is marked in S-12. A second **Not a photo** replaces it, and its Undo affects only the second
   image. Pressed in S-12 with other rows marked, it removes only its own row (and a heading left empty),
   the marked rows keep their Undo, and a picture whose row went is replaced by the start line.
8. Undo restores the earlier choice: an image taken out in the photo view, then marked **It's a photo**,
   **Not a photo** or with its whole folder in S-12, is waiting again after Undo, not a photo.
9. Scanner tests cover every row of the identity table for all three choices. With a recording
   `FileSystemPort`, an unchanged image marked not a photo or taken out is never opened by a check. After
   a check of a changed file that is still the same image, one marked as a photo has a fresh preview,
   whatever the filter says, and the next check doesn't open it; the other two choices have none, even
   with camera details in the file.
10. A damaged image marked as a photo stays a photo with a grey tile and opens to M-10, before and after
    the next check. One the fake probe marks as stored only online is never opened. If Photopher is closed
    before a preview is stored, the next check makes it. An Undo, or a **Not a photo** in the photo view,
    while the preview is being made leaves none stored.
11. After any mix of marks and Undos, the snapshot from change sets, count included, equals one loaded
    from the catalog. M-19 and the empty state count waiting images only, and a folder holding only
    images marked as not photos has no tile.
12. With a save that reports a full disk, no mark, folder mark or Undo changes the screen or the catalog.
13. **Not a photo** works while a photo is loading or damaged, and does nothing during a lock.
14. A catalog made by the F08 build opens empty and Welcome shows; the Show by choice is kept.
15. The hash test passes with every kind of mark and Undo.
16. S-12 with normal, marked and folder-marked rows (long names included), and S-03 in both layouts with
    the new button and its message, fit at 1024 × 640 in all four appearance combinations, with the photo
    view's button row in view. The wide layouts are checked at the narrowest width that shows them.
17. The build, all automated tests and the build checks pass on the development machine.
18. **Owner check** in the running app, on a temp app-data copy, with a folder of photos, some
    screenshots and a sub-folder of a few hundred small icons:
    - mark one image each way in Images left out and undo each; mark the icons' folder in one press, with
      no wait the owner can notice, and undo it;
    - mark an image as a photo and find it, with its preview within 5 seconds, in all three groupings;
    - open a photo, press **Not a photo**, undo it, press it again, and put it back from Images left out;
    - close and reopen Photopher: every choice still holds.

No `perfReport` run is needed: a scan does no new work for images without a choice.

**Depends on.** F08 (through it F04's photo view and message bar, F05's identity rule and F07's groupings).

**Priority.** Must.

**Deferred questions** (for the feature builder).
1. **The photo view's message.** Settled by the owner: M-35 (CHG-04).
2. **Where the photo view's Undo leaves her.** Settled by the owner: back on that photo if she hasn't moved since, else where she is.
3. **Words that no longer fit every image.** S-12's explanation and the empty state say Photopher left
   images out "because they don't look like photos", which isn't true of one she took out herself.
   Suggested: keep the words; a second wording would make the screen harder to read for little gain.
4. **M-19 for a folder whose only images she said are not photos** (possible when a folder is added around
   one she already uses). It would say "No photos or images were found in it." Suggested: accept it, as it
   is rare and harmless.

---

### F10 Make albums and add a photo

**Goal.** She makes an album, adds the photo she is looking at to it, and looks through the photos in any
of her albums.

**Scope: in.**
- **Albums in the catalog** (C-CatalogDb, C-Albums): F10 adds the tables `ALBUM` and `ALBUM_PHOTO` as in
  HLD 3.2, and raises the catalog's development generation from 4 to 5. Development data is reset, so
  the owner sees Welcome and chooses the folders again. The snapshot (C-Library) carries the albums and
  their present photos, kept up to date by change sets.
- **The side bar's album list** (S-05), between **My photos** and the pinned group: "Albums", every album A
  to Z (F03's name order), **+ New album**, or "No albums yet." It scrolls by itself when long (V-D47).
- **New album** (UX-12): D-02, with **Make album** greyed out while the name is empty or already used
  (M-21, in the table's full wording), and the 40-letter limit (deferred question 1). C-NameRules checks
  only folder names so far, so F10 adds its album name check. The new album appears in the list and
  opens.
- **The album screen** (S-04): "Album: *Holiday*", "24 photos" and the photos in the same order as
  everywhere ("newest taken first", undated last). Its top bar has only **+ Add a folder**, which F06
  passed on. An album opens at its top; going to another place and back to **My photos** returns to where
  she was, as with S-12.
- **An empty album** (UX-12 step 3). **Interim until F12**, which adds **Select**: "**This album is empty.**
  To add photos: go to My photos, click a photo, then press **Add to album…**" (as built, with no full stop
  after the dots: together they read as four).
- **Add to album…** in the photo view (UX-13), between **Copy picture** and **Not a photo**. It needs only
  the catalog, so it also works while the photo is loading or can't be shown.
  - D-01, "**Add this photo to which album?**": **+ New album…** first, then every album with its photo
    count. One that already holds the photo is greyed out: "Already in this album".
  - Choosing one closes the dialog and shows M-02, "Added to *Holiday*.", with **Undo** and **OK**. Its
    **Undo** works as M-35's does: a double-click counts once, and if it can't be saved the message stays.
  - **New album…** leads to D-02. Making the album and adding the photo is one save; she stays on the
    photo and sees M-02. **Undo** takes the photo out and leaves the new album, empty.
- **Photos opened from an album** (UX-15 step 2): the path reads "Albums › Holiday", **‹ Back to Holiday**
  returns to the same scroll position, and **Previous**, **Next** and the arrow keys stay within the album.
  If the open photo leaves the album some other way (M-02's **Undo**), the view closes to the album.
- **CHG-03 and CHG-04 in albums:**
  - when the photo is in any album, M-35 adds "It is no longer shown in your albums either.";
  - **Not a photo** is not shown when the photo view was opened from an album;
  - **a photo that is in albums and stops being a photo** (marked from My photos, or judged again by the
    filter) keeps its places in them but is not shown or counted there. If it becomes a photo again
    (**Undo**, **It's a photo**), it is back in them. The change sets carry no albums with a
    photo: one made a photo again by a mark or an Undo is listed as added, and one a check judges a photo
    again as changed or returned. F10 must bring its album places back in each case. REQ-ALBUM-06 allows
    a photo to leave its albums in no other way, quoted: "Photos
    leave their albums only when: their folder stops being tracked […]; or a different file takes their
    place at the same location".
- **Albums are kept** (REQ-ALBUM-06). Restarts change nothing. A missing photo stays in its albums, unseen,
  and is back when the same file returns. A photo edited by another program stays if it is still the same
  photo (F05's rule). A different file in its place, or the photo moved elsewhere, is in no album.
- **A save that fails** changes nothing on screen (section 4 rule 8; M-26 is F23).
- **The hash test** is extended to making albums, adding and Undo. **HLD:** the builder records what it
  builds of C-Albums, C-AlbumUi, the snapshot's albums and the album as a side bar place and photo set.

**Scope: out.**
- Taking a photo out, renaming, deleting (F11). **Select**, long-click and adding several photos (F12).
- An open photo removed by a lock, with M-06 (F16). Gone files and "It is no longer shown in your album"
  in M-32 (F17). Faded photos in albums, and dialogs frozen by a lock (F19).
- Albums lost when a folder is stopped (F15). Copies joining their original's albums (F29).

**Requirements covered.** REQ-ALBUM-01, 02, 03 and 05; REQ-ALBUM-06 (p: all but unavailable photos, F19, and
stopping a folder, F15); REQ-SCAN-03 (p: from an album); REQ-SCAN-32 (p: albums kept while a photo is
missing); REQ-BROWSE-06 (p: album sets); REQ-NFR-USE-02 (p: "make an album and add a photo to it");
REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-12** (the empty state's **Select** sentence is F12). **UX-13**. **UX-15** steps 1 (without **Select**,
  F12, or **Rename album** and **Delete album**, F11) and 2, and variations "Empty album", "Photos deleted from
  the computer", "A photo replaced by a different file" (not "Unavailable photos", F19).
- **UX-08** step 4 (p: **Add to album…**), step 5 for an album. **UX-28** rows "Side bar", "Album" and "Add to
  album dialog". **CHG-03**'s album rule; **M-35** (p: the sentence about albums, CHG-04).
- **S-05**; **S-04** (p); **S-03** (p: the button, album sets); **D-01** (p: one photo); **D-02**; **M-02** (p: one
  photo); **M-21** (p: D-02).
- **ux.md 3.1** row "Album" (p: **+ Add a folder**); **4.1** and **4.2** rules 1, 2, 6 and 9 for albums; **T-01**.
- **Visual items**: style guide 7.3 (D-01 album list), 7.4 (name boxes), 7.5 (albums part), 7.9, 7.10, 7.12
  (Album, empty states), 7.14 (button row); V-D28, V-D47, V-D48.

**Components touched.** C-Albums (p), C-AlbumUi (p), C-CatalogDb (p), C-Library (p), C-NameRules (p: album
names), C-Nav (p), C-PhotoUi (p), C-Grouping (p: photo order), C-Shell (p), C-Dialogs (p), C-Messages (p),
C-Kit (p), C-Strings, C-Domain (p), C-Root.

**Acceptance criteria.**
1. **New album** opens D-02. An empty or spaces-only name, and one already used (ignoring capitals and end
   spaces, with M-21), can't be made. A good name makes the album, lists it in its A to Z place and opens it
   with "0 photos" and the interim text.
2. In the photo view, **Add to album…** lists the albums with their counts, and greys out those that already
   hold the photo. Choosing one adds it and shows M-02. The photo is still in all its groups and in its other
   albums. **Undo** takes it out of that album only, also after she has moved elsewhere. **Cancel** and
   Escape in D-01 add nothing and show no message.
3. With no albums, D-01 says "You don't have any albums yet."; **New album…** makes one and adds the photo in
   one catalog write.
4. An album shows exactly its present photos, in the usual order. Opened from there, a photo steps within
   the album, "photo N of M" counts it, and Back returns to the same scroll position. When M-02's **Undo**
   takes the open photo out of the album it was opened from, the photo view closes to the album. After
   visiting an album, **My photos** returns to the same group and scroll position.
5. **Not a photo** shows for a photo opened from My photos and not for one opened from an album.
6. A photo in two albums that is marked **Not a photo** from My photos leaves both and their counts; **Undo**
   and **It's a photo** each bring it back to both, also after a restart. M-35 has the sentence about albums
   then, and not for a photo in no album.
7. After a restart, albums and photos are as left. After startup checks: a deleted photo has gone from its
   album and is back when restored unchanged; one edited with the same date and camera stays; one replaced
   by a different file, or moved, is in none.
8. The snapshot from change sets equals one loaded from the catalog, albums included. A full disk changes
   nothing.
9. During a lock every album control is greyed out and does nothing. A folder can be added from an album;
   the album stays on screen, and **Show them** goes to My photos.
10. The hash test passes for the actions in scope.
11. The side bar with 30 albums (the pinned group in view), D-01 with a long list and with none, D-02 with each
    reason, S-04 full and empty, and S-03 with its three buttons fit at 1024 × 640 in all four appearance
    combinations, with 40-letter names.
12. The build, all automated tests and the build checks pass on the development machine.
13. **Owner check** in the running app: make an album, add three photos from different folders, undo one, and
    step through the album. Delete one of its photos on the computer and restart: it has gone. Restore it from
    the Recycle Bin and restart: it is back in the album.

**Depends on.** F09 (messages with **Undo**, **Not a photo**; through it F07's sets and F08's side bar places).
Checked against F09 as built: the message bar takes an **Undo**, for M-35 only so far; one double-click
guard serves the whole window, for marks and Undos but not **OK** (owner decision); the photo view's button
row wraps when it is too wide.

**Priority.** Must.

**Deferred questions.**
1. **Album names over 40 letters.** The HLD limits both kinds of name to 40, but the UX gives a reason line only
   for folder names. Suggested: the box stops at 40, with M-30's words "A name can't be longer than 40 letters."
2. **Cancel in D-02 when it was opened from D-01.** The UX doesn't say. Suggested: it closes both, and nothing is
   added; it is the simplest, and **Add to album…** is one press away.
3. **Telling her a photo also leaves her albums.** Settled by the owner: M-35's extra sentence (CHG-04).

---

### F11 Take photos out of albums, rename and delete albums

**Goal.** She takes a photo out of an album, gives an album another name, or deletes it, without any risk to her
photos.

**Scope: in.**
- **Take out of this album** (UX-15 step 3), in the photo view when it was opened from an album, after **Add to
  album…**. No "are you sure?". The view moves to the next photo, or the previous one after the last, or back
  to the album if it was the only one, by the rule F09 built. A double-click takes out one photo, not two.
- **M-03** with **Undo** and **OK**. **Undo** puts the photo back in that album, and follows the rule F09
  built for M-35 (owner decision): if she is still on the photo the view moved her to, she goes back to the
  one put back; anywhere else, and after the album's only photo, she stays where she is. As with M-35's, a
  double-click on it counts once, and if it can't be saved the message stays.
- **"You can change the name later."** joins D-02, which F10 built without it because renaming comes here.
- **Rename album** (UX-16) in the album's top bar: D-03 with the current name filled in and selected, under
  D-02's rules (M-21 in the table's full wording), except that the album's own name is not "already used". So a
  change of capitals alone works. The new name shows at once in the side bar, in its new place, and in the heading. There is no message, and
  one already showing keeps the old name (its **Undo** still works).
- **Delete album** (UX-17): D-04, a risky dialog (**Cancel** emphasised, **Delete album** as a caution, ux.md 2.2).
  After deleting, she is in My photos where she last was, and sees M-15. It has no **Undo**, which is why
  D-04 asks first. M-15 replaces any M-02 or M-03 showing, so no **Undo** is left for an album that has gone.
- **D-04 opens with the focus on Cancel**, so a stray Enter only cancels. As in every dialog since F10 (owner
  decision), Enter presses the button with the focus: it deletes the album only once she has moved to **Delete
  album** herself. The later risky dialogs (F15, F29, F30) follow the same rule.
- **Change sets** can't yet say that an album was renamed or deleted. F11 adds both, and the snapshot follows them.
- **What deleting removes:** the album and its list of photos, including those not shown now (missing, or marked
  not a photo). The photos stay in their groups and other albums. D-04 counts only what is shown (UX-15).
- **A save that fails** changes nothing on screen (section 4 rule 8). **The hash test** is extended to all three
  actions. **HLD:** the builder records what it builds of C-Albums and C-AlbumUi.

**Scope: out.** Taking out several photos at once: ux.md has no such action (UX-15). Hiding **Rename album** and
**Delete album** while selecting (F12). Dialogs frozen by a lock (F19). M-26 (F23).

**Requirements covered.** REQ-ALBUM-04, 09 and 10; REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.** **D-02** (p: "You can change the name later.", which only its mockup has); **UX-15** step 1
(**Rename album**, **Delete album**) and step 3; **UX-16**; **UX-17**; **UX-08**
step 4 (p: **Take out of this album**); **S-04** (p); **S-03** (p); **D-03**; **D-04**; **M-03**; **M-15**; **M-21** (p: D-03).
**Visual items**: style guide 7.2 (Caution), 7.4, 7.9 (risky dialogs), 7.12 (Album), 7.14 (the album's button row,
which wraps at some widths); V-D04, V-T05.

**Components touched.** C-Albums (p), C-AlbumUi (p), C-CatalogDb (p), C-Library (p), C-NameRules (p), C-Nav (p),
C-PhotoUi (p), C-Dialogs (p), C-Messages (p), C-Shell (p), C-Kit (p:
Caution button), C-Strings.

**Acceptance criteria.**
1. **Take out of this album** shows only for a photo opened from an album. It takes the photo out of that album
   only, shows M-03, and moves on as described: from the first, a middle, the last and the only photo. A
   double-click takes out one.
2. M-03's **Undo** puts the photo back in its place in the album, also after she has moved elsewhere. Pressed on
   the photo the view moved her to, it returns her to the one put back; pressed anywhere else, or after taking
   out the only photo, it leaves her where she is. A second
   take-out replaces the message, and its Undo affects only the second photo.
3. D-02 says "You can change the name later." D-03 refuses an empty name and another album's name (M-21), and accepts the same name in other capitals.
   After renaming, the side bar, the heading, D-01 and the photo view's Back button show the new name, and the
   photos are the same.
4. D-04's emphasised button is **Cancel**. Escape cancels, and so does Enter as the dialog opens; Enter deletes only
   when **Delete album** has the focus. Deleting
   removes the album from the side bar and D-01, shows My photos at the group and scroll position she left, and shows M-15. Every photo is still in its
   groups and other albums. An album made later with the same name is empty.
5. After a restart, all three changes hold. The snapshot from change sets equals one loaded from the catalog. With a
   full disk nothing changes.
6. The hash test passes for the three actions.
7. S-04 with its buttons, S-03 opened from an album in both layouts, D-03 and D-04 fit at 1024 × 640 in all four
   appearance combinations, with 40-letter names and the photo view's button row in view.
8. The build, all automated tests and the build checks pass on the development machine.
9. **Owner check** in the running app: take a photo out and undo it; rename an album so that it moves in the
   list; delete an album and find its photos still in their folders.

**Depends on.** F10. Checked against F10 as built.

**Priority.** Must.

**Deferred questions.**
1. **D-04 for an album with one photo or none.** The UX gives only "The 24 photos in it will **not** be deleted."
   Suggested: "The photo in it will **not** be deleted. It stays on your computer and in My photos. Only the
   album goes."; and for none, "There are no photos in it." M-15 for none: "Album *Holiday* deleted."

---

### F12 Select several photos and add them to an album

**Goal.** She picks photos from as many groups and albums as she likes, sees how many she has, and adds them all to
an album at once.

**Scope: in.**
- **Starting** (UX-14 step 1): **Select** in the top bar of My photos and of albums, or a long-click on a photo,
  which starts with that photo ticked.
- **The selection bar** (ux.md 3.3) in place of the top bar: the count, **Add to album…** (greyed out at 0), **Stop
  selecting** and the helper line. **+ Add a folder** is hidden (CHG-07). In My photos, Show by moves to the path row.
- **How many are selected in each group** (CHG-08): a group tile holding selected photos says "3 of 120 selected" in place of
  its photo count.
- **While selecting** (C-Selection), by ux.md 3.3's rules:
  - clicking a photo, or Enter or Space on it, ticks or unticks it. Group tiles still open;
  - the selection is kept through groups, **Up**, Show by and albums. A photo is ticked wherever it is shown;
  - **New album**, the left-out entry, **Folders** and **Settings** are greyed out, with "Not available while
    selecting" (the last two arrive with F14 and F13, and follow the same rule then). **Rename album** and
    **Delete album** are hidden;
  - Escape is **Stop selecting**. The mouse's back button only moves (ux.md 4.2 rule 9).
- **Quick ticking loses no click.** Since F11, a mouse press on the photos is ignored for half a second after any press
  the double-click guard counted. So neither ticking nor **Select** may start that half second, or ticks would be lost.
- **A double-click on a photo or a group tile counts once while selecting** (owner decision). A second click at the same
  spot within half a second is ignored, also when a group has opened under it, so the photo stays ticked and nothing is
  ticked unseen. Clicks on two different spots always count.
- **A double-click on Select or Stop selecting counts once.** The bar that appears under the pointer ignores the second
  click. It needs a way of its own to do so, not the hold that covers the photos. Otherwise a double-click on **Select**
  could press a button of the selection bar, and one on **Stop selecting** could press **Select** again.
- **Add to album…** (UX-14 steps 5 and 6): D-01, "**Add 12 photos to which album?**". An album is greyed out as
  "Already in this album" only when it holds every selected photo. The add is one catalog write. Selecting stops,
  and M-02 says how many were added and how many were already there. **New album…** works as in F10.
- **M-02's Undo** takes out only the photos this action added, wherever she is, and does nothing else. **Stop selecting** has
  no message and no Undo (CHG-07, which retires M-17).
- **No lock can start while selecting** for now, as **+ Add a folder** is hidden. F16 greys out **Look for new photos** too (CHG-13).
- **The empty album's full text** (UX-12 step 3), replacing F10's interim. As there, no full stop follows the dots
  of **Add to album…**, in either sentence.
- **Starting and stopping never move the photos she sees.** The bars above the grid change then, and F10 found that
  this can shift the scroll position.
- **The hash test** is extended to adding a selection and its Undo. **HLD:** the builder records what it builds of
  C-Selection, the selection bar and the input rules.

**Scope: out.**
- **Not a photo for several photos at once** (CHG-03 left it to be considered here). **Left out for now**
  (owner decision, CHG-04).
- M-07 (F19), and **Look for new photos** while selecting (F16). "It is no longer
  selected." in M-32 (can't happen, see F17). Selecting faded photos (F19). Search results (F32).
- "Select all" and selecting a range: nothing asks for them.

**Requirements covered.** REQ-ALBUM-07 (p: all but search results, F32; what a lock does to a selection is
F19's), REQ-ALBUM-08, REQ-ALBUM-11 (p: groups and albums; search results F32); REQ-NFR-USE-02 (p: "select several photos from different
groups and add them to an album"); REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-14**, except M-07 (F19) and search (F32). **UX-12** step 3's **Select** sentence. **UX-15** step 1's **Select**.
  **UX-07**, variation "While selecting". **UX-10** "The way in", greyed out while selecting.
- **ux.md 3.3** (all but search and **Look for new photos**); **3.1** column "Select" and row "While selecting"; **4.2** rule 9
  (Escape step 2, the mouse's back button, long-click).
- **S-02** and **S-04** (p: selecting); **D-01** (p: several photos); **M-02** (p: several); **T-08**. All as changed by CHG-07 and CHG-08.
- **Visual items**: style guide 7.8, 7.6 (photo tile while selecting, selected), 7.5 (while selecting), 7.3, 7.7; section
  9 (never animated); V-D07, V-D08, V-D18; V-T12.

**Components touched.** C-Selection, C-Shell (p), C-BrowseUi (p), C-AlbumUi (p), C-Albums (p: several), C-CatalogDb (p),
C-Nav (p), C-KeyRouting (p), C-Messages (p), C-Dialogs (p), C-Kit (p), C-Strings.

**Acceptance criteria.**
1. **Select** is in view in My photos at every level and in albums. It starts with "0 photos selected"; a long-click
   on a photo starts with 1 and doesn't open it.
2. Ticks made in a folder, a month and an album are all counted, once each, and still show after moving between
   them and changing Show by. Clicking a ticked photo unticks it. No click opens the photo view.
   Clicking several photos quickly one after another ticks every one, also straight after **Select**. A double-click on
   **Select** starts selecting and presses nothing else; one on **Stop selecting** stops and doesn't start again.
   A double-click on a photo leaves it ticked (or unticked, if it was ticked), and one on a group tile opens the group and
   ticks nothing.
3. The greyed-out and hidden controls are as listed. Escape stops selecting; the mouse's back button goes up in My
   photos, does nothing in an album (ux.md 4.2 rule 9), and keeps the selection. Starting and stopping keep the
   scroll position, in My photos and in an album.
4. Adding 12 photos of which 3 are already in the album says "Added 9 photos to *Holiday*. 3 were already in it.",
   in one catalog write. **Undo** takes out the 9 and leaves the 3. She stays where she is, and isn't selecting.
5. **New album…** puts the selection straight into the new album. Cancelling D-01 keeps the selection.
6. **Stop selecting** and Escape stop at once, with no message, however many photos are ticked.
7. **+ Add a folder** is nowhere to be seen while selecting, and is back afterwards. Group tiles say how many of their photos
   are selected, sub-groups included, and the numbers follow every tick.
8. With a full disk, nothing is added, and she is still selecting.
9. The hash test passes for the actions in scope.
10. The selection bar, Show by in the path row, selected tiles, the side bar's extra line and D-01 for several
    photos fit at 1024 × 640 in all four appearance combinations.
11. The build, all automated tests and the build checks pass on the development machine.
12. **Owner check**, limited to 2 cores (CHG-02), with the generated 10,000-photo library: select photos from several
    folders and months, with no lag the owner can notice when ticking or moving; add them to an album, undo, and
    add them again.

**Depends on.** F07, F11 (through it F10). Checked against F10 and F11 as built: adding to an album, D-01, M-02
and its **Undo** handle one photo each so far. **Rename album** and **Delete album** are in the top bar, where Show by is
in My photos.

**Priority.** Must.

**Deferred questions.**
1. **Not a photo for several at once.** Settled by the owner: not for now (CHG-04). If taking out runs of
   screenshots one by one proves slow on real photos, it would be a small feature of its own, with a `CHG-…`.
2. **An old Undo and a new selection.** Settled by CHG-07: no Undo touches a selection.
3. **Check them on M-19 while selecting.** It opens Images left out, which can't be used while selecting. Suggested:
   it is greyed out until she stops; **Show them** works, as moving around does.
4. **M-02 for one photo of a selection.** The UX gives only plurals for a selection. Suggested: "Added 1 photo to
   *Holiday*." and "1 was already in it.", each half singular or plural on its own ("Added 1 photo to *Holiday*. 3
   were already in it."). A selection of one that isn't in the album yet uses "Added to *Holiday*.", as in F10.
5. **A double-click while selecting.** Settled by the owner: it counts once, on a photo and on a group tile.

---

### F13 Full window mode

**Goal.** She sees a photo as large as Photopher's window allows with nothing else around it, steps through the photos
there, and is told how it works.

**Scope: in.**
- **Show in full window** (UX-29 step 1), last in the photo view's button row and 24 from the others (V-D32), however the
  photo was opened, also while it is loading or damaged.
- **‹ Back to …** with a long album name (40 letters, larger text) wraps to two cramped lines, since F10. F13 works on this
  screen, so it fixes that: one line where the window has room for it, else two lines with normal line spacing and padding. So that a message never covers
  the buttons, the photo may shrink to 112 tall there (CHG-10).
- **Full window mode** (S-11, C-FullWindowUi): the whole photo on the dark Stage, edge to edge, and **Leave full window**
  always at the top right. REQ-BROWSE-10, quoted: "Full window mode fills only the app's window. It does not cover the
  rest of the screen". Everything else is hidden. Loading and damaged photos show the photo view's boxes.
- **Stepping** (UX-29 steps 4 and 5): the arrow keys, and **‹ Previous** or **Next ›** sliding in when the pointer is
  near that edge, within the set the photo was opened from. Sizes and timings are in style guide 7.15.
- **The explanation** (D-14) on every entry unless she chose **Don't show this again**, which is saved in the settings
  file (C-Prefs). Each key and click does what UX-29 step 3 says. Two things differ from the other
  dialogs: the left and right arrows step instead of moving between its buttons, and **Leave full window**,
  **Previous** and **Next** behind it can be clicked. The rest is as in every dialog (CHG-06): it opens
  with the focus on **OK**, Tab moves between its two buttons, and Enter or Space presses
  the one with the focus. If the choice can't be saved, D-14 closes as with
  **OK** and shows again next time.
- **The mouse's back button in every dialog** does the same as Escape (ux.md 4.2 rule 9), so it presses the safe
  button, D-14's **OK** included. While selecting too, it closes the dialog and the selection stays. The dialogs
  built before F13, Welcome's included, ignore the button today; F13 changes that. (D-15, a later dialog, has no safe button and
  ignores both.)
- **The first and last notice** (M-23), going as UX-29 step 6 says.
- **Leaving**: the button, Escape or the mouse's back button returns to the photo view at the photo she had reached.
- **Messages wait** (ux.md 3.5). A message showing on entry, or raised meanwhile (a copy that finishes), shows again
  on leaving. F06 passed this rule to C-Messages here.
- **Settings** (S-07), its first version, opened by **Settings** at the bottom of the side bar. It has the **Full
  window** section (UX-30), with **Show the explanation again** when she has turned it off, and "About Photopher":
  "Photopher works entirely on your computer. It never uses the internet." Text size and High contrast come with
  F22. The entry is greyed out while selecting (F12). M-02's **Undo**, pressed here, takes the photos out
  of the album and stays in Settings (CHG-07).
- **HLD:** the builder records what it builds of C-FullWindowUi, C-SettingsUi, C-Nav and the waiting messages, and
  corrects C-KeyRouting's rule for an open dialog: the back button now works there, on Welcome too.

**Scope: out.**
- **A lock in full window mode**, with its veil, panel and frozen D-14 (F19): only a plug-in check can start one there.
- Photos that can't be reached, M-09 (F19). A gone file taking her out of the mode, M-32 (F17); **interim:** the
  damaged box. Videos (F28).
- Following the computer's "fewer animations" setting: it comes with C-SystemLook (F22). **Interim:** the edge
  controls always slide.
- **Not a photo**, copying and every other action: the mode has none (UX-29).

**Requirements covered.** REQ-BROWSE-10 (p: photos; videos F28; the lock F19), REQ-BROWSE-11, 12 and 13; REQ-SETTINGS-02 (p:
the "don't show again" choice), REQ-SETTINGS-04.

**UX items covered.**
- **UX-29** steps 1 to 7; variations "Unavailable or damaged photo" (damaged only), "The photo is still loading", "Other
  keys and shortcuts", "Narrow window or resizing", "Closing the window". Not: "Video" (F28), "Edits not yet saved" (F29),
  "A scan lock starts" (F19), "Stepping to a photo whose file has gone" (F17).
- **UX-30**, except editing (F29). **UX-08** step 4 (p: **Show in full window**).
- **S-11** (p); **S-07** (p); **D-14**; **M-23**; **ux.md 3.1** rows "Full window mode" and "Settings"; **3.5** "In full window
  mode" (p); **4.2** rules 1, 6 and 9 for S-11 and Settings, and rule 9's back button for every dialog; **CHG-06**; **CHG-10**; **T-14**, **T-15**.
- **Visual items**: style guide 7.15 (all but video, the lock and M-09), 7.12 (Settings page, Full window section), 7.14
  (**Show in full window**), section 9; V-D32 to V-D39; V-T21, V-T22.

**Components touched.** C-FullWindowUi, C-SettingsUi (p), C-Prefs (p), C-SettingsFile (p), C-Nav (p), C-KeyRouting (p),
C-Messages (p), C-PhotoUi (p), C-PhotoAccess, C-Shell (p), C-Kit (p), C-Theme (p: Stage), C-Strings.

**Acceptance criteria.**
1. **Show in full window** fills the window's content with the photo: whole, upright, centred, touching two edges. The
   window's size and frame don't change, and only the listed controls are on screen. Resizing refits the photo.
2. D-14 appears on every entry until **Don't show this again**, and after that not at all, also after a restart. It
   doesn't come back while stepping in one visit. **OK**, Escape, the back button, the arrows (which also step),
   **Previous** / **Next** and **Leave full window** each do as UX-29 step 3 says; Enter, Space and Tab work as
   CHG-06 says, and it opens with the focus on **OK**; other keys and clicks do nothing to it.
3. The arrow keys step through the same set in the same order as the photo view, from a folder, a month, a loose set
   and an album.
4. With the pointer in an edge strip only that side's control slides in, and it goes 300 ms after the pointer leaves
   (virtual time). It is greyed out at that end of the set, and clicking it then does nothing.
5. The arrow past an end shows the right M-23 wording, also for a set of one, and doesn't change the photo. The same
   arrow again keeps it; another key or a click removes it and also does its own job; it never goes by itself.
6. Leaving by each way shows the photo view at the photo reached, with its "photo N of M"; **‹ Back to …** still
   returns to the same scroll position.
7. A message showing on entry is hidden and shows again on leaving; one raised during the mode waits.
8. A damaged photo and one still loading show their boxes, and stepping and leaving still work.
9. **Settings** shows the right Full window text for each choice. **Show the explanation again** is replaced by its "Done."
   line, and D-14 appears from the next entry on, also after a restart. An older settings file still loads.
   M-02's **Undo**, pressed in Settings after adding a selection, takes those photos out and stays in Settings.
10. S-11 with D-14, M-23 and both edge controls, S-07, and the photo view's button row (from My photos and from an album, the album
    with a 40-letter name, whose **‹ Back to …** is laid out as in the scope) fit at 1024 × 640 in all four appearance combinations. **Leave full window** is never covered.
11. The build, all automated tests and the build checks pass on the development machine.
12. In every dialog, on Welcome too, the mouse's back button does what Escape does, and does nothing during a lock.
    With D-01 open while selecting, it closes D-01 and keeps the selection.
13. **Owner check** in the running app: enter full window mode from a folder and from an album, step with the keys and the
    edge controls, on light and dark photos; the taskbar stays visible. Turn the explanation off, restart, and turn
    it back on in Settings.

**Depends on.** F04, F07 (the settings file), F12 (the side bar while selecting; through it F10's album sets). Checked
against F12 as built.

**Priority.** Must.

**Deferred questions.**
1. **Enter, Space and Tab in D-14.** Settled by the owner: as in every other dialog (CHG-06).
2. **The mouse's back button in the other dialogs.** Settled by the owner: F13 makes it the same as Escape in all of
   them, as ux.md 4.2 rule 9 says.

---

### F14 The Folders screen and changing a folder's name

**Goal.** She sees every folder Photopher looks in, with how many photos each holds, and can change what Photopher calls
them.

**Scope: in.**
- **Folders** (S-06, C-FoldersUi), opened by **Folders** in the side bar, above **Settings**. The entry is greyed out while
  selecting (F12). M-02's **Undo**, pressed here, takes the photos out of the album and stays in Folders (CHG-07).
- **One row per chosen folder**, A to Z by its name in Photopher: the name, its full place, and "6,920 photos", "1 photo"
  or "0 photos". The count is what the folder covers in the snapshot: photos only, with its sub-folders, and without
  those of a chosen folder inside a hidden folder of it, which has its own row. A folder inside another has a row
  too: its count, then "Inside *Pictures*, so its photos are already shown there." (CHG-05), but
  only the count when it is inside a hidden folder of the other. Rows never mention left-out images (ux.md S-06).
- **The two lines at the top.** **Interim until F16:** the second is only "Photopher checks these folders each time it
  starts." The rest names **Look for new photos**, which F16 adds.
- **+ Add a folder** on the screen, and in its empty state: "Photopher isn't looking in any folders yet." F06 passed both
  on. The lock runs over this screen: the new row appears and its count goes up as photos are found, then M-19.
- **Change name** (UX-32): D-17, with D-16's rules and M-30, except that the folder's own name is not "already used".
  REQ-SCAN-33, quoted: "Changing it changes nothing else: the same photos, albums and choices, and no scan lock." The
  new name shows at once in the row, the top-level tile, the path, S-12's headings and later messages. A message
  already showing keeps the old name. Photo details keep the real folder name.
- **A save that fails** changes nothing (section 4 rule 8). **The hash test** is extended to changing a name. **HLD:** the
  builder records what it builds of C-FoldersUi and `C-Tracking.rename`.

**Scope: out.**
- **Stop using this folder** and D-08 (F15). The skipped-items note and **See which** (F18).
- "Can't be reached right now", the banner M-08 and its **Go to Folders**, and D-17 frozen by a lock (F19).
- The drive's name on two rows with the same place (F20). The online-only line M-34 (F21). M-26 (F23). The Photopher
  copies row (F29).

**Requirements covered.** REQ-SCAN-01 (p: the list of folders by name; the online-only line is F21), REQ-SCAN-03 (p: from
Folders), REQ-SCAN-33 (p: changing the name, and the name in the list); REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-32**; not "The folder can't be reached right now" (F19), "Photopher copies" (F29), the frozen dialog (F19), M-26 (F23).
- **UX-04**: the Folders rows of its variations, and adding from the Folders screen. **UX-06**: the sentence on changing the
  name in "A chosen folder inside a hidden or system folder of another". **UX-28** row "Folders".
- **S-06** (p); **S-10** (p: ux.md 3.4, counts going up on Folders); **D-17**; **M-30** (p: D-17); **ux.md 3.1** row "Folders"; **4.2**
  rules 1 and 9 for Folders; **T-19** (p: the Folders line).
- **Visual items**: style guide 7.12 (Folders), 7.4 (name boxes), 7.5, 7.9; V-D48, V-D49.

**Components touched.** C-FoldersUi (p), C-Tracking (p: `rename`), C-NameRules (p), C-CatalogDb (p), C-Library (p), C-Nav (p),
C-KeyRouting (p), C-Shell (p), C-BrowseUi (p: the add-a-folder flow used from here), C-Dialogs (p), C-Kit (p: row card), C-Strings.

**Acceptance criteria.**
1. **Folders** lists every chosen folder A to Z by its name in Photopher, with its place and count. The count equals its
   tile's for a top-level folder. A folder with no photos, or only left-out images, says "0 photos".
2. A folder inside another, and one inside a hidden folder of another, each have a row with their own count.
   Only the first also says "Inside *Pictures*, so its photos are already shown there."
3. With no folders, the empty state shows. **+ Add a folder** there and on the screen works as in My photos; its row
   appears during the lock, its count goes up, and the screen stays. M-19's **Show them** goes to My photos.
4. D-17 opens with the current name selected and the place under it, and follows M-30 for an empty name, one used by
   another folder, and 40 letters. The unchanged name, or one changed only in capitals or end spaces, saves and closes.
   **Cancel**, Escape and the mouse's back button (F13) change nothing. A double-click on **Change name**, or on a button of D-17, counts
   once: its second click presses nothing in the dialog or on the screen behind it.
5. After a change, the row and the top-level tile are in their new A to Z places, and the path, **Up**, a combined chain's
   first part and S-12's headings use the new name, with no lock and no message. For a folder inside another, My
   photos doesn't change. Photos, albums and choices are the same, and the name holds after a restart.
6. A photo's details still show the real folder name, and the folder on the computer keeps its name (hash test).
7. With a full disk the name doesn't change. During a lock nothing here can be used, and while selecting the screen
   can't be opened. M-02's **Undo**, pressed in Folders after adding a selection, takes those photos out and stays in Folders.
8. S-06 (long names and places, and empty), D-17 with each reason line, and the side bar with its new entry (also with several albums, and
   while selecting) fit at 1024 × 640 in all four appearance
   combinations.
9. The build, all automated tests and the build checks pass on the development machine.
10. **Owner check** in the running app: the counts match the tiles in My photos; add a folder from this screen; change a
    folder's name and see it change in My photos.

**Depends on.** F06, F12 (the side bar while selecting; through it F09's choices and F10's albums, which a new name must
leave alone). Checked against F12 and F13 as built: **Settings** is in the side bar, and **Folders** goes in above it.

**Priority.** Must.

**Deferred questions.**
1. **The row of a folder inside another.** Settled by the owner: the count, then the sentence (CHG-05).

---

### F35 All photos in one list

**Goal.** She scrolls through all her photos in one long list, newest first, with a heading where each month starts.

**Scope: in.**
- **All photos** in Show by (CHG-09), the last choice, after **Camera**. Choosing it starts at the top of the list. Pressing it
  when it is already chosen does nothing, as with the other choices. Like them, it is saved first and then shown, and used again at the next start (F07). REQ-BROWSE-03, quoted: "The
  default grouping is **folder location**. It is used the first time the app is used."
- **The list**: every photo My photos shows, once each, in the photo order used everywhere. No group tiles. REQ-GROUP-09,
  quoted: "Photos are ordered by their exact date and time taken, newest first." "If two photos have exactly the same date and
  time, they are ordered by full file path, A to Z."
- **Headings.** "December 2019" before the first photo of each month that has photos. A month's photos start on a new row under
  it. Headings scroll away with the photos and can't be clicked. Photos with no date come last, under "Date not known" and its
  reason, as when showing by Date taken.
- **One level.** The path says "My photos". There is no **Up**, and Escape and the mouse's back button do nothing in the list.
- **The photo view and full window mode** step through the whole list, across months and into the undated photos. The count,
  "photo N of M", is of every photo. **‹ Back to My photos** returns to the same scroll position, as from any top level.
- **Selecting** works as in every grid (F12). The headings don't change and show no counts.
- **Photos arriving while she looks** (a folder being added, the startup check). At the top of the list she stays at the top and sees
  newer photos appear there. Further down, what she is looking at stays put.
- **Scrolling a very long list. Unproven until built, so tried first:** dragging the scroll bar from end to end of 10,000
  photos with headings between them. The bar must stay under the pointer during a drag and
  reach both ends; small changes in its size are fine. If the standard grid and scroll bar can't do it, the builder stops and reports.
  **As built:** the standard bar's sums could not, so the list has its own (owner decision; HLD 2.3).
- **HLD:** the builder records the new Show by value and its key, and that a level can now say where headings go among
  its photos (HLD 2.3 gives a level one list of photos under one heading). This change to C-Grouping's output is expected.

**Scope: out.**
- Sort choices, a second way of sorting, and headings by folder or camera: only if the owner still misses them.
- Headings that stay in view while scrolling (deferred question 1), selecting a whole month, and jumping to a date: **Date taken**
  is the way to a known month.
- **Country**, which will go before **All photos** (F25). Faded photos (F19). What a lock does to an open photo (F16). 50,000
  photos (F33).

**Requirements covered.** As changed by CHG-09: REQ-BROWSE-03 (p: the All photos choice), REQ-BROWSE-05 (p: this choice), REQ-BROWSE-06 (p:
the list as one set); REQ-GROUP-07 (p: undated photos in the list), REQ-GROUP-09 (p: the list's order); REQ-ALBUM-07 (p) and 11
(p: selecting in the list); REQ-SETTINGS-02 (p: the choice remembered); REQ-NFR-PERF-02 (p: scrolling through all photos).

**UX items covered.** All as changed by CHG-09.
- **UX-07** (p: the new choice; "While selecting" and "Next start" for it). **UX-08** steps 3 and 5, and **UX-29** steps 4 to 6, for a photo
  opened from the list. **UX-14** (p: selecting in the list).
- **S-02** (p: the list); **S-03** and **S-11** (p: the list as the set); **S-10** (p: ux.md 3.4 "The view does not change", for the list).
- **ux.md 3.1** "Parts of the top bar" item 3; **3.2** "Photos second" (month headings, "Date not known"); **4.2** rules 2, 4, 6 and
  9; section 7, row "Show by"; **T-10**.
- **Visual items**: style guide 7.3 (Show by), 7.7 (top bar wrapping, section headings), 7.8 (Show by in the path row), 7.6 (photo
  tile), 7.13 (scroll bars); V-D18; V-T07, V-T08.

**Components touched.** C-Domain (p: Show by value, key), C-Grouping (p), C-Prefs (p), C-SettingsFile (p), C-Nav (p), C-BrowseUi (p),
C-PhotoUi (p), C-Selection, C-ThumbCache, C-Kit (p), C-Strings. C-FullWindowUi needs tests only.

**Acceptance criteria.**
1. Show by has **All photos** last, at every level and on the empty states. A first start still shows Folder. Pressing **All
   photos** from inside any group shows the top of the list and marks it as chosen. Pressing it again does nothing. The path says
   "My photos", there is no **Up**, Escape and the mouse's back button do nothing in the list, and headings don't react to clicks.
2. On a mixed library, the list holds every photo exactly once, in the fixed order. Each month with photos has one heading,
   newest first, and no other month has one. The same month in two years has two headings.
3. Undated photos are last, under "Date not known" and its reason, whatever their file dates. With no undated photo that heading
   doesn't show; with no dated photo it is the only one.
4. A photo opened from the list steps across a month's end and into the undated photos, in the photo view and in full window mode.
   **Previous** is greyed out only at the list's first photo, **Next** only at its last. The count "photo N of M" is of all photos.
5. **‹ Back to My photos** returns to the same scroll position, also deep in the list. So does going to an album, Folders or
   Settings and back to **My photos**. If photos were added or removed while she was away, the list may come back at another
   place, as every grid does today: the place is kept as a count of items from the top.
6. After closing and reopening, the list shows from the top, the startup check's lock included, and Folder never shows
   first. M-19's **Show them** switches to Folder.
7. While a folder is being added, its photos appear in their places, with new headings where needed: at the top of the list she
   stays at the top, and further down what she is looking at stays put. **Not a photo** on a month's
   only photo takes its heading away too.
8. Photos ticked in the list are ticked in their folder, month and album, and the other way round. Starting and stopping keep
   the scroll position. Quick ticks and double-clicks work as in F12.
9. The top bar with four choices, the path row with them while selecting, and the list with month headings and "Date not known" fit
   at 1024 × 640 in all four appearance combinations.
10. The build, all automated tests and the build checks pass on the development machine.
11. **Owner check**, limited to 2 cores (CHG-02), with the generated 10,000-photo library: switch to **All photos** and back, scroll
    with the wheel and drag the scroll bar from end to end, with no lag the owner can notice and a scroll bar that is easy
    to grab. Previews appear within 5 seconds of
    coming into view (REQ-NFR-PERF-02). Open a photo deep in the list, step, and go back. Select photos from several months.

**Depends on.** F07 (Show by, the settings file), F12 (selecting), F13 (full window mode). Checked against F13 and
F14 as built: full window mode steps through the photo view's set, end notices included, so the list needs nothing special there, and
going to Folders and back keeps the place in My photos.

**Priority.** Should: the owner asked for it, but the first release would be acceptable without it.

**Deferred questions.**
1. **Should the month stay in view while scrolling?** Settled by the owner at the F35 review: no. As suggested then: no, headings scroll with the photos, which is the simplest build. The
   owner judges at the F35 review, with the 10,000-photo library. If she loses track of where she is in a long month, the
   heading of the month on screen could stay at the top (a `CHG-…`).

---

### F15 Stop using a folder

**Goal.** She tells Photopher to stop looking in a folder, after being told what she would lose. Nothing on her computer changes.

**Scope: in.**
- **Stop using this folder** on every row of the Folders screen (UX-05), after **Change name**. Style guide 7.12: both Secondary, 12
  apart, on the right, wrapping under the text as a pair. Whether they wrap depends on the page's width and the text size, not on the
  name, so every row looks the same. The row card has room for one button today.
- **D-08**, a risky dialog (**Cancel** emphasised, **Stop using this folder** as a caution). It opens with the focus on **Cancel**, as
  D-04 does. Its parts, each shown only when it applies, in this order:
  - the first lines of UX-05 step 3;
  - the yellow box about albums: how many of the photos that would go are in albums, and those albums A to Z;
  - the yellow box about choices, when she has said that any image that would go is, or is not, a photo. An image she took out with
    **Not a photo** in the photo view (CHG-03) counts;
  - the line about chosen folders inside it that stay.

  Only what she can see is counted. REQ-SCAN-21, quoted: "Missing photos (REQ-SCAN-32), including photos stored only online
  (REQ-SCAN-30), are not counted or mentioned. They leave their albums without being mentioned."
- **The nested variant** of D-08 for a folder whose photos are already shown inside another. Stopping it changes only the list.
- **A folder inside a hidden folder of another** is on its own: stopping it uses the normal D-08 and its photos go; stopping the outer one
  doesn't mention it, and its photos stay.
- **Forgetting** (HLD 4.8), in one catalog write. REQ-SCAN-21, quoted: "**The app forgets the folder completely.** Everything it knew about
  the photos and other images in it, including missing photos (REQ-SCAN-32), is gone". "The only exception is photos still inside
  another tracked folder. They keep everything." Three traps:
  - "still inside" means that the other folder's look reaches it, not only that its place is inside. HLD 4.8 says "covers"; the builder
    makes that exact;
  - a chosen folder inside the stopped one may now lie inside a third. That one reaches it only if it reached the stopped folder and
    the stopped folder reached it. No file needs reading for this;
  - folders that stay must no longer hang under folder rows that go, or their tiles are lost.
- **It is not a lock**, so it needs no heading: no folder is looked at, and UX section 6 lists no such lock. **Unproven until built, so tried
  first:** stopping a folder of 10,000 photos with the row gone within about a second. If it takes clearly longer, the builder stops and reports.
- **Afterwards** she stays on Folders. The row has gone and M-16 shows, with **OK** only. As an action message it replaces any M-02, M-03 or
  M-35, so no **Undo** about a photo that has gone is left. A message that names it about adding a folder (M-19) goes too, as its
  **Show them** would lead nowhere (CHG-12).
- **The keyboard focus** goes to the window when the row goes. The dialog first gives it back to the row's button, which then
  disappears; without this no key would arrive any more.
- **D-08 joins the double-click rule for folder dialogs** (HLD 2.3, "What the Folders screen builds"): a double-click on the row's button or on a button of D-08 counts once.
- **A save that fails** changes nothing (section 4 rule 8). **The hash test** is extended to stopping. **HLD:** the builder records what it
  builds of `C-Tracking`'s stopping and the change set's new parts, and corrects 4.8.

**What needs no work, only tests.** She is on Folders, so no album or photo is on screen; going there closed any open photo.
- An album that lost photos shows the rest, or "This album is empty." Albums are never deleted.
- **My photos** comes back at the nearest group that still exists, with no message: she did this herself.
- The left-out images of the folder leave Images left out and the count.
- With no folder left, Folders and My photos show their empty states. Welcome doesn't come back.

**Scope: out.**
- D-08's first line for a folder that can't be reached, and D-08 frozen and recounted by a lock (F19). **Interim:** such a folder can already be
  stopped, with the normal words.
- The Photopher copies row, which has no such button (F29). M-26 (F23). An **Undo**: D-08 asks first instead.

**Requirements covered.** REQ-SCAN-21; REQ-SCAN-12 (p: the photos of a stopped folder still inside another) and 27 (p: stopping a folder inside
another changes no groups); REQ-ALBUM-06 (p: photos leave albums when their folder is stopped); REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-05**, except "The folder can't be reached right now" (F19) and "Photopher copies" (F29). **UX-10**, variation "The user stops using
  a folder". **UX-28** rows "No folders chosen", reached by stopping the last one.
- **S-06** (p: **Stop using this folder**); **D-08** (p: all but the can't-be-reached variant, F19); **M-16**; **M-19** (p: CHG-12);
  **ux.md 2.2** (risky dialogs); **3.5** (action messages); **4.2** rule 9 for D-08; **T-09**. **CHG-12**.
- **Visual items**: style guide 7.2 (Caution), 7.9 (risky dialogs, yellow boxes, long dialogs), 7.10 (yellow box), 7.12 (Folders); V-D04,
  V-D50, V-D51; V-T05.

**Components touched.** C-FoldersUi (p), C-Tracking (p: impact, stopping), C-CatalogDb (p), C-Library (p), C-Grouping (p), C-ThumbStore, C-Files
(p: the allowed places lose the folder), C-Messages (p), C-Dialogs (p), C-Shell (p), C-Kit (p: row with two buttons, yellow box), C-Strings.

**Acceptance criteria.**
1. Every row has **Change name** and **Stop using this folder**. **Cancel**, Escape, the mouse's back button, and Enter as D-08 opens change
   nothing.
2. D-08's boxes and lines come and go as in the scope: no albums, one album, several; choices or none; both; a chosen folder inside. Missing
   photos, and choices about missing images, change neither the numbers nor the boxes.
3. After confirming, the row, the tiles, the photos in every Show by and album, the left-out images and their count have gone, and
   M-16 names the folder. All of this holds after a restart, and the snapshot from change sets equals one loaded from the catalog.
4. Adding the folder again asks for its name again. Its photos are in no album, and every image is judged afresh.
5. With *Pictures* and *Pictures\Holidays* chosen: stopping *Holidays* shows the nested variant and changes nothing in My photos, the albums
   or the choices. Stopping *Pictures* makes *Holidays* a top-level tile under its name in Photopher, with its photos, albums, choices and
   missing photos kept. Also with three folders inside each other, stopping each one.
6. With *Wedding* inside a hidden folder of *Pictures*, stopping either one leaves the other's photos, albums and choices alone.
7. A message with an **Undo** showing before is replaced by M-16. M-19 naming the stopped folder has gone, also as the folder another one is
   inside; one about other folders stays.
8. After stopping, Tab and Escape work at once. A double-click on the row's button only opens D-08, and one on **Cancel** or **Stop using this
   folder** presses nothing behind it.
9. A folder whose place no longer exists can be stopped. Stopping reads no user file or folder, and nothing in the stopped folder can be read
   afterwards unless it is inside another chosen folder.
10. With a full disk nothing changes. The hash test passes.
11. S-06 with both buttons (names of 40 letters and long places) and D-08 with both boxes, the line about folders inside and several
    long album names fit at 1024 × 640 in all four appearance combinations. D-08's buttons are always in view.
12. The build, all automated tests and the build checks pass on the development machine.
13. **Owner check** in the running app: with the 10,000-photo library, limited to 2 cores (CHG-02), put some photos in an album, stop
    using the folder, and see them go while the files stay on the computer. Add the folder again.

**Depends on.** F09 (choices), F10 (albums), F14. Checked against F14 and F35 as built: the
list of all photos loses the photos and any emptied month headings by itself.

**Priority.** Must.

**Deferred questions.**
1. **D-08's words for one photo.** The UX gives only plurals. Settled by the owner as suggested: "**1 of its photos is in your albums** (*Holiday*). It will be taken
   out of those albums for good. If you add this folder again later, it won't go back in."
2. **D-08's line for several folders inside.** Settled by the owner, with new words for one folder too: CHG-16.

---

### F16 Look for new photos

**Goal.** After copying photos onto the computer, she presses one button to have them appear, and is told what was found.

**Scope: in.**
- **Look for new photos** in the side bar, first in the pinned part, with its look-again icon (style guide 7.5). It is there on every screen but
  full window mode, and starts at once, with no question. With no folders it is greyed out, with "Add a folder first" under it.
- **While selecting it is greyed out** (CHG-13), like **Folders** and **Settings** below it, whose line "Not available while selecting"
  covers it. So still no lock can start while selecting. M-07, and taking photos out of a selection, are needed only for the plug-in check and
  move to F19.
- **The lock**: every chosen folder that can be reached is checked as at startup, under its own heading and second line (ux.md section 6).
  REQ-NFR-PERF-03's limit of 5 minutes applies; the startup check took about 10 seconds for 10,000 photos (F06).
- **M-31** always says how it ended: how many new photos, how many new images were left out, and which folders couldn't be reached. The
  scan's result has the new photos and the folders; it doesn't count new left-out images yet. A folder that went away during the look counts as not reached.
  Pressing the button takes away the M-31 of an earlier look, so the one showing is always the answer to her last press (CHG-12).
- **After any lock**, not only this one (UX-18, "Exceptions after a lock"):
  - **The open photo has gone:** she is back at the group, album or list she opened it from, and M-06 says so, with its sentence about the
    album when it applies. A different file in its place is not opened. The photo view already closes by itself when its photo leaves the
    library, perhaps before the lock ends, and that may stay so; M-06 comes when the lock ends.
  - **The group on screen has gone**, or the one a removed open photo was in: she is at the nearest level that still exists, as today, and
    M-18 says why. The same words serve when the folder itself has gone (CHG-14 retires M-22).
    M-18 comes only when the group holds no photos at any depth any more. A folder that lost its own photos can become part of a combined chain:
    then she is at the nearest level too, but its photos still exist, so there is no message.
  - **No M-18** when the group only got a new path or became part of a chain, for an album that became empty, or when she was elsewhere (Folders, Settings, Images
    left out, an album).
  - **The open photo's file has changed but it is the same photo:** it stays open and is shown as it is now. The photo view reads a
    picture only when another photo opens, so it must read it again after a lock, keeping the old picture until the new one is ready.
- **Two traps.** The work's outcome can arrive before the last snapshot does, so what has gone is judged only on a library that has all of the
  look's changes. M-06 needs the file's name, which the catalog has lost when a different file took its place, so it is kept from before.
- **No look while a folder is on its way in or out.** Until now nothing on screen could start a lock at such a moment. A press does nothing while a folder is being
  picked, checked, added or stopped, or while a dialog is open or about to open. Otherwise D-16 could open under the lock, or a look could be
  reading a folder as it is being forgotten.
- **A lock over the photo view, Settings and Images left out** is new: so far one could only start in My photos, an album or Folders. S-12
  keeps the rows she marked, with their **Undo**.
- **The words that name the button**: the second line on the Folders screen in full, replacing F14's interim, and the line in the "We didn't
  find any photos" empty state (UX-28).
- **HLD:** the builder records what it builds of C-AfterChange and corrects 4.3 and C-Selection (nothing is pruned yet). M-22 is
  taken out of the code's list of notices and of the HLD (CHG-14).

**Scope: out.**
- M-07, and a lock while selecting, in full window mode or under an open dialog (F19): only a plug-in check can start one there.
- The banner M-08 and faded photos (F19). **Interim:** a folder that can't be reached looks as before, and only M-31 says so.
- M-05 (F18). M-32 (F17). M-25 and M-27 (F23). **Interim:** a look that stops early says nothing on screen. An unsaved edit, and greying out while editing (F29).

**Requirements covered.** REQ-SCAN-09 (p: looking for new photos), REQ-SCAN-10 (p: deleted photos go at a look), REQ-SCAN-26 (p: this lock, and an open photo and
a group after any lock); REQ-BROWSE-02 (p: the open photo stays open, or its removal is explained); REQ-NFR-PERF-03 (p: looking
when asked); REQ-NFR-USE-06 (p: this lock's heading); REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-18**; not M-07 (F19), M-08 (F19), an unsaved edit (F29), or a stopped check (F23). **UX-28** row "nothing found" (p: the third sentence).
- **S-05**'s side bar: **ux.md 2** (**Look for new photos**), **3.3** rule 4 (as changed by CHG-13), **4.2** rules 1 and 8. **S-06** (p: the second line).
  **S-10** (p: this lock over every screen but full window mode; ux.md 3.4). **3.5** (order of M-06, M-18 and M-31).
- **M-06** (p: all but an unsaved edit, F29); **M-18** (p: after a lock; with M-32, F17); **M-31**; **ux.md section 6** row "Looking for new photos";
  **T-19**, **T-20**. **CHG-12**, **CHG-13**, **CHG-14**.
- **Visual items**: style guide 7.5, 7.11, 7.12 (Folders, the second line), section 8 (look again); V-D45, V-D47.

**Components touched.** C-Shell (p), C-WorkQueue (p), C-Scanner (p), C-AfterChange (p), C-Messages (p), C-Nav (p), C-PhotoUi (p), C-PhotoAccess, C-Library (p),
C-ReviewUi, C-BrowseUi (p), C-FoldersUi (p), C-Kit (p), C-Strings.

**Acceptance criteria.**
1. **Look for new photos** is in view on every screen but full window mode. It is greyed out with no folders, with "Add a folder first" under
   it, and while selecting. It never looks chosen.
2. Pressing it starts the lock over the screen she is on, with its heading, second line and count. She is on the same screen afterwards, at
   the same place. A double-click ends with one M-31.
3. A photo copied in appears in its groups, one deleted goes, one changed shows its new preview. A folder inside another is not looked in twice.
4. M-31 has the right words for none, one and several new photos; one and several left-out images; one, two and three folders
   that couldn't be reached; and none that could. A returned photo is not counted; a different file at a known place is.
5. Pressing it again with nothing new shows one M-31, for the last look, also when the one before said the same.
6. With a photo open, from a group, an album and the list of all photos: deleted, or replaced by a different file, it brings her back there at the same scroll position (a count of items
   from the top, so photos that came or went above move it, as accepted for F35) with M-06, and with the album's sentence for an album. Not touched, or turned by another program, it stays open; turned, it is shown turned without going
   through "Loading…".
7. When a month's, camera's or folder's last photo goes while she is in it, she is at the nearest level left, with M-18. If one of its photos was
   open, M-06 and M-18 both show, in that order. No M-18 comes in the other cases of the scope, among them a folder that has become part of a chain.
8. The same rules hold after the lock of an added folder. Pressing the button just after the folder picker closes, or just after confirming D-08,
   never leaves a dialog open under a lock, and nothing of a stopped folder comes back.
9. In Images left out, marked rows keep their **Undo**, new left-out images are listed and gone ones drop out. In Settings and Folders nothing but the counts and the panel changes.
10. After the lock Escape and the arrow keys work at once, wherever she was.
11. The Folders screen's second line and the empty state have their full words, with **Look for new photos** in bold.
12. The side bar with several albums (also while selecting, and with no folders), with larger text, keeps the whole pinned part in view and at least one album; M-06, M-18 and
    M-31 together, and the panel over the photo view, fit. All at 1024 × 640 in all four appearance combinations.
13. The hash test passes. The build, all automated tests and the build checks pass on the development machine.
14. **Owner check**, limited to 2 cores (CHG-02), with the 10,000-photo library: copy some photos in, delete one, and press the button; well
    under 5 minutes, with the right numbers. Rename a chosen folder on the computer, press it again, and read M-31.

**Depends on.** F05 (the check), F12 (the side bar while selecting), F14 (the Folders line), and through them F06's notices. Checked against F14, F15 and F35 as
built: the list of all photos is a top level like any other, so it never brings M-18.

**Priority.** Must.

**Deferred questions.**
1. **M-31's singular and joined forms.** Settled by the owner as suggested: "1 image was left out because it doesn't look like a photo." and "*A*, *B* and *C* can't be
   reached right now, so Photopher couldn't look in them."
2. **An open photo that the filter leaves out after a change to its file.** Rare. Settled by the owner as suggested: treat it as removed, with M-06, though the image is
   then in Images left out.

---

### F17 A photo's file has gone

**Goal.** When she opens or copies a photo that another program has deleted, she is told so in plain words and it disappears, instead of
looking damaged.

**Scope: in.**
- **Found out only when she uses the photo** (UX-33): opening it, stepping to it, also in full window mode, and copying it. Never for a tile, and
  never for the next and previous photos, which are read ahead: those count only once she steps to them.
- **What counts as gone:** the file isn't there, or is now stored only online, while its chosen folder can be reached. REQ-SCAN-09, quoted: "it
  becomes a missing photo and drops out of view (REQ-SCAN-32)"; "this does not start a scan lock, and no other photo is checked." It keeps its
  albums and choices, and comes back with them if the file does. "Online" is never mentioned (REQ-SCAN-30).
- **What she sees:** she is back where she opened it from, at the same scroll position, out of full window mode too, and M-32 says why. The
  photo view opens for a moment ("Loading…") before it closes: checking the file first would slow down every opening.
  - **The words**: "couldn't open" from a tile, "couldn't show" for a step, "couldn't copy" for **Copy picture** and Ctrl+C.
    Opened from an album, M-32 adds its sentence.
  - The last photo of its group: M-18 (F16) shows with it, below it.
  - A copy that finds the file gone after she has stepped on: the photo goes, and M-32 says so, but she stays on the photo she is on.
  - **A new M-32 replaces the one showing** (CHG-12). Several photos deleted together would otherwise fill the window with messages.
- **One explanation per photo.** A photo can be found gone just as a look starts, or when the open photo is read again after one (F16). She gets M-06 or M-32
  for it, never both, and M-18 at most once.
- **A double-click on the tile** must not open the photo that moves into the gap: the view opens and closes so fast that the second click lands in the grid.
- **In Images left out**, **Show** on an image whose file has gone (UX-10): the row goes, the count goes down, and the picture area says so
  in the words of UX-10. No M-32.
- **What it replaces of F04's interim**, where every photo that couldn't be read looked damaged: only the gone and the online-only file. The damaged
  box (M-10) stays for a damaged file and one Photopher isn't allowed to read, and until F19 also for a photo whose whole chosen folder can't be reached.
- **HLD:** the builder records C-GoneFile and the new results of C-PhotoAccess and C-Share, and corrects 4.10's note on the interim.

**Scope: out.**
- "It is no longer selected.": not built, as no photo can be opened, stepped to or copied while selecting.
- M-09, M-24's "Can't reach this photo right now." and M-11's reason for it (F19). Edit, **Save as a copy** and **Change the original**
  (F29, F30). A video (F28). Checking the photos around the gone one: **Look for new photos** does that.

**Requirements covered.** REQ-SCAN-09 (p: a photo whose file has gone), REQ-SCAN-26 (p: the removed-photo rules without a lock), REQ-SCAN-32 (p: remembered when found gone on
use); REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-33**; not editing (F29, F30), "The photo was selected" (can't happen), or "The photo's whole folder can't be reached" (F19).
- **UX-08** and **UX-09**, variation "The photo's file has gone since Photopher last looked". **UX-29**, variation "Stepping to a photo whose file has gone". **UX-10**,
  variation "The image's file has gone since Photopher last looked".
- **S-03**, **S-11** and **S-12** (p: those variations); **M-32** (p: open, show, copy, and the album's sentence); **M-18** (p: with M-32); **ux.md 3.5** (order;
  full window mode). **CHG-12**.
- **Visual items**: style guide 7.10 (message bar), 7.16 (picture area).

**Components touched.** C-GoneFile, C-PhotoAccess (p), C-Share (p), C-Reachability (the probe), C-CatalogDb (p), C-Library, C-AfterChange (p), C-PhotoUi (p),
C-Nav (p), C-Review (p), C-ReviewUi (p), C-Messages (p), C-Strings. C-FullWindowUi needs tests only.

**Acceptance criteria.**
1. Clicking the tile of a photo deleted by another program leaves her in the group at the same scroll position, with M-32 "couldn't open" and the tile gone. The
   same from a month, an album (with its sentence) and the list of all photos. No lock starts, and no other photo is marked.
2. Stepping to one, by button and by arrow, in the photo view and in full window mode, brings her back to the set with "couldn't show". Being beside one
   without stepping to it changes nothing.
3. **Copy picture** and Ctrl+C on a photo deleted while open copy nothing, and the clipboard keeps what it had; "couldn't copy". When she has stepped on in between,
   she stays there.
4. The last photo of a month: she is at the nearest level left, with M-32 above M-18.
5. Opening three gone photos one after another leaves one M-32, about the last. A double-click on a gone photo's tile opens nothing else.
6. The file put back unchanged, then **Look for new photos** or a restart: the photo is back in its groups and albums, with nothing said about it.
7. A file now stored only online (faked in the tests) behaves the same, and is never opened. A changed file opens as it is. A damaged file, and one that may not be read, show M-10 as before.
8. With the whole chosen folder gone, nothing is marked missing, and the photo shows M-10 until F19.
9. **Show** in Images left out, on an image whose file has gone, takes the row away, lowers the count, and shows UX-10's words in the picture area
   until another image is shown.
10. A photo found gone as a look starts, or in the reading after it, brings one message about it, not two. With a full disk the photo stays, shown as damaged. After M-32 Escape and the arrow keys work at once.
11. M-32 with a long file name and a 40-letter album name, together with M-18, fits at 1024 × 640 in all four appearance combinations.
12. The hash test passes. The build, all automated tests and the build checks pass on the development machine.
13. **Owner check** in the running app: with Photopher open, delete three photos in Explorer. Click one, step to one in full window mode, and copy one
    that is already open. Restore them from the Recycle Bin, and find them back after **Look for new photos**.

**Depends on.** F16 (M-18, the way back, the button). Checked against F14 as built: full window mode already ends at the group when its photo leaves the library,
which is what UX-29 asks. Checked against F35 as built: the list of all photos is a place to go back to like any other.
Checked against F15 as built: since a folder can be stopped, a photo may be gone from the catalog altogether, so marking it missing must cope with finding nothing.
Checked against F16 as built: its rule for M-18 (did her group lose its last photo?), its memory of where she was, and the file name it keeps serve here too. That rule
is asked only when a lock ends, so F17 asks it without one.

**Priority.** Must.

**Deferred questions.** None.

---

### F18 Files and folders that couldn't be read

**Goal.** She is told, in plain words, when Photopher couldn't read a file or folder, and can see which.

**Scope: in.**
- **M-05** after any lock, with **See which** and **OK**, below M-19 or M-31. It shows only when the check skipped something that was not on the list before
  (CHG-15): a damaged file is skipped at every start, and would otherwise bring the same message every time.
- **M-05 is never lost at startup.** How a check ended is told only to whoever is listening at that moment, and a very short startup check can end before the
  window listens. Until now nothing depended on it; M-05 does. **The builder settles this first.**
- **The note on the Folders screen**: "Some items were skipped the last time Photopher checked your folders." with **See which**, a grey note
  under the last row, as in the mockup. It shows while anything is on the list, and goes by itself when nothing is.
  A check that changes only this list brings no new library snapshot today, so the note needs its own way to hear of it.
- **D-10**, opened by either **See which**: what was skipped, each with its name, where it is, and the reason. "Where" starts with the name in Photopher of the chosen
  folder whose top-level group it is in, then the real folder names ("in Pictures › Old"). By place, then name, A to Z. At the end, UX-20's last
  sentences. One button, **OK**, with the focus. As in the mockup, it starts with "Photopher couldn't read these, so they are not shown:", and a folder's
  name is followed by "(folder)".
- **Two reasons only** (CHG-15): "This file seems to be damaged.", or "Photopher couldn't open this file." / "… this folder." for anything else. What is stored
  doesn't tell a permission from another failure, such as a file another program is using.
- **The names come from the item's place**, not from folder rows as in S-12: a folder that couldn't be opened may have none.
- **The list is kept already.** Every check since F02 stores what it skipped, folder by folder; F18 reads and shows it. Folders that
  couldn't be reached keep their items from the last check that did reach them. Stopping a folder already removes its items (F15).
- **M-05 never leads to an empty list**: it goes when nothing is left on it (CHG-15).
- **D-10 joins the double-click rule for folder dialogs** (HLD 2.3). **HLD:** the builder records what it builds, and corrects C-FoldersUi: the note is on the
  page, not in a row.

**Scope: out.**
- Trying again from D-10: her next check does it. Opening the file or its folder.
- Files stored only online, hidden and system folders, links and files that aren't pictures: never listed. REQ-SCAN-30, quoted: they are
  not "reported as an item that could not be read". M-34 is F21's.
- Problems in Photopher itself (F23). M-05 waiting in full window mode: the messages wait there already (F13), but no lock can start there before F19.

**Requirements covered.** REQ-SCAN-11 (p: she is told), REQ-SCAN-19; REQ-NFR-SAFE-01 (p), 02 (p).

**UX items covered.**
- **UX-20**, as changed by CHG-15. **UX-02** step 4, **UX-03** step 4 and **UX-04** (p: M-05 in each).
- **S-06** (p: the note); **D-10**; **M-05**; **ux.md 3.5** (order); **4.2** rule 9 for D-10.
- **Visual items**: style guide 7.9 (D-10, long dialogs), 7.10 (grey note, message bar), 7.12 (Folders); V-D49, V-D50.

**Components touched.** C-Scanner (p: what is newly skipped), C-CatalogDb (p: reading the list), C-Library (p), C-Grouping (p), C-AfterChange (p), C-Messages (p),
C-FoldersUi (p), C-Dialogs (p), C-Kit (p: grey note), C-Shell (p), C-Strings.

**Acceptance criteria.**
1. After a first scan, an added folder, a look for new photos and a startup check that skip a damaged file and a folder Photopher may not open, M-05 shows once,
   in its place in the stack, and all other photos are there. That includes a startup check that ends before the window is ready.
2. The next check with the same two items shows no M-05, and the note stays. With one more damaged file M-05 shows, and D-10 lists all three.
3. **See which**, on M-05 from any screen and on the note, opens D-10 with the right names, places and reasons, in order. That includes an item in a chosen folder
   inside another, in one inside a hidden folder, and one directly in a chosen folder.
4. Items repaired or deleted leave the list at the next check. When the list is empty, the note and any M-05 showing have gone. The same after stopping the
   folder that held them.
5. The note and the list hold after a restart. An unreachable folder's items stay.
6. A folder's changed name (F14) is the one D-10 shows.
7. Hidden and system folders, files stored only online and other kinds of file are never listed.
8. D-10 opens at once with 1,000 items, and scrolls. **OK**, Escape, Enter and the mouse's back button close it, and its text can be scrolled with the
   keyboard. A double-click on **See which** only opens it. During a lock neither **See which** works.
9. D-10 with long names and places, the note, and M-19, M-31 and M-05 together fit at 1024 × 640 in all four appearance combinations.
10. The hash test passes. The build, all automated tests and the build checks pass on the development machine.
11. **Owner check** in the running app: rename a text file to `broken.jpg` in a chosen folder, press **Look for new photos**, and see which was
    skipped. Press it again: no M-05. Delete the file and press once more: the note has gone.

**Depends on.** F05, F14, F15 (stopping removes items), F16 (M-31's place in the stack, and the after-lock step). Checked against F14, F15 and F16 as
built: what is left to do after a stop is taking down the note and any M-05 when the list is empty.

**Priority.** Must.

**Deferred questions.**
1. **A file Photopher isn't allowed to read.** Settled by CHG-15: "Photopher couldn't open this file."
2. **A chosen folder that itself can't be opened** has nothing above it to name. Suggested: its name in Photopher, with its full place on the grey line.
3. **A photo already shown that can't be read at a later check** (for example, another program is using it) keeps its tile, yet is listed under "so they are
   not shown". Suggested: accept it; it is rare, and right again at the next check.
