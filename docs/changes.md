# Changes to the frozen baseline

`docs/01-requirements.md` and `docs/02-ux/` (with `visual/` and the mockups) are a frozen
baseline (see `docs/process.md` §3). They are not edited when a later step changes something.
Each change is recorded here once instead.

**This file wins over the frozen documents.** Every step that reads them reads this file too,
and applies each entry that touches an ID it uses.

Each entry: an ID (`CHG-nn`, never reused), the date, what changed in a sentence or two, the
IDs it changes, replaces or retires, and the owner's approval. An entry that adds a control also
gives the words of any message it shows and what the user sees after pressing it, or says "left to
the feature planner". A re-baseline (the frozen
documents updated in one pass, only when the owner asks) folds the entries in and lists them as
"Folded in: CHG-…".

## Entries

CHG-11 was reserved and never used.

### CHG-01: No continuous integration

- **Date.** 2026-12-12
- **Change.** The project has no CI. Builds, automated tests and installers run on the
  development machine only.
- **Retires.** REQ-NFR-PLAT-02 (builds on Windows in CI) and REQ-NFR-PLAT-09 (automated tests
  pass on Windows in CI), with nothing in their place.
- **Approved.** Owner, Step 4 review (2026-12-12).

### CHG-02: Performance is checked on the development machine, limited to 2 cores

- **Date.** 2026-12-15
- **Change.** The manual performance tests run on the owner's development machine, with
  Photopher limited to 2 physical CPU cores (their 4 logical processors where the machine has
  hyper-threading) through Windows processor affinity. This stands in for the reference computer
  (a mid-range laptop about 10 years old, 2 cores, 4 threads), which is no longer used. The
  targets themselves are unchanged. Pictures used for these tests are generated, not real photos.
- **Changes.** The reference computer in section 1.7 of `01-requirements.md`, wherever
  REQ-NFR-PERF-01 to 05 and REQ-NFR-DISK-01 test "on the reference computer".
- **Approved.** Owner, Step 4 review (2026-12-15).

### CHG-03: Not a photo, for an image shown among the photos

- **Date.** 2026-12-28
- **Change.** The filter lets some screenshots and icons through, and the baseline gives no way to
  take one out of My photos. The photo view (S-03) gains a **Not a photo** button, a quiet secondary
  one, for the photo being looked at:
  - it takes effect at once, with no "are you sure?", no scan lock and an **Undo**. The file is not
    touched;
  - the image leaves every group and joins **Images left out** (S-12) as an image waiting to be
    checked: counted, listed, and put back with **It's a photo**. So a wrong press can be put right
    after **Undo** has gone. This differs on purpose from **Not a photo** on a row in S-12, which
    takes the image off that list;
  - the choice wins over the filter, camera details included, and is remembered in the same way as
    her other choices about images (REQ-SCAN-31, REQ-SCAN-21).

  The button is not shown when the photo view was opened from an album.

  It is for one image at a time and is built in F09. Marking several selected photos at once is not
  part of this change; it is considered when F12 (selecting) is detailed.
- **Changes.** Adds to REQ-SCAN-07 (correcting the filter's mistakes), REQ-SCAN-20 (the list also
  holds images the user took out of My photos) and REQ-SCAN-25 (which also puts those back); S-03 and
  UX-08 (the button); UX-10 and S-12 (where the image goes).
- **Approved.** Owner, F08 review (2026-12-28).

### CHG-04: The message after Not a photo in the photo view

- **Date.** 2026-12-28
- **Change.** Pressing **Not a photo** in the photo view (CHG-03) shows a new action message, **M-35**,
  in the message bar: "*IMG_1234.PNG* has been taken out of My photos. It is now in Images left out, and
  is still on your computer.", with **Undo** and **OK**. When the photo is in any album, it adds: "It is no
  longer shown in your albums either."

  Marking several selected photos at once, which CHG-03 left open, is not added for now.
- **Changes.** Adds M-35 to the messages of `ux.md` (3.5, and S-03 and UX-08 where it is shown).
  Completes CHG-03.
- **Approved.** Owner, Step 4 batch 4 review (2026-12-28).

### CHG-05: The Folders row of a folder inside another

- **Date.** 2026-12-28
- **Change.** On the Folders screen, the row of a chosen folder that is inside another chosen folder shows
  its photo count, as `ux.md` says, and then the wireframe's sentence: "Inside *Pictures*, so its photos
  are already shown there." The sentence is not shown for a folder inside a hidden or system folder of
  the other, because that one has its own tile in My photos.
- **Changes.** S-06 (both the text in `ux.md` and the `11-folders.html` wireframe).
- **Approved.** Owner, Step 4 batch 4 review (2026-12-28).

### CHG-06: The keyboard in the full window explanation

- **Date.** 2026-12-28
- **Change.** The explanation shown on entering full window mode (D-14) follows the same keyboard rule as every
  other dialog. It opens with the focus on **OK**, Tab and Shift+Tab move between **Don't show this again** and
  **OK**, and
  Enter or Space presses the button with the focus. `ux.md` says that any other key does nothing to it; that
  still holds for all keys not named here or in UX-29 step 3. A stray Enter closes it as **OK** does, so it
  shows again the next time.
- **Changes.** UX-29 step 3 (its last point) and D-14.
- **Approved.** Owner, plan check after F10 (2026-12-28).

### CHG-07: Selecting is simpler to leave and to undo

- **Date.** 2026-12-29
- **Change.**
  - **+ Add a folder** is hidden while selecting, wherever it is shown. Selecting is a short task; she can add a
    folder as soon as she stops.
  - **Stop selecting** (or Escape) ends selecting at once, with no message and no **Undo**.
  - M-02's **Undo**, for a selection, takes out of the album only the photos this action added, and does nothing else. It
    doesn't bring the selection back and doesn't leave the screen she is on.
- **Changes.** REQ-SCAN-03 ("any time" is not while selecting); `ux.md` 3.1 (row "While selecting" and the sentence under
  the table), 3.3 (the bar, rules 3, 6 and 7), 4.2 rule 9 (Escape while selecting, and its reason), UX-04 ("While
  selecting"), UX-14 (step 2 and **Stop selecting**), M-02, T-08; style guide 7.8.
- **Retires.** M-17.
- **Approved.** Owner, F12 review (2026-12-29).

### CHG-08: How many photos in a group are selected

- **Date.** 2026-12-29
- **Change.** While selecting, a group tile that holds selected photos shows "**3 of 120 selected**" in place of its photo
  count "120 photos". It counts what the photo count counts: every photo in the group, sub-groups included. A tile with none
  selected keeps its photo count.
- **Changes.** Adds to `ux.md` 3.2 (group tiles), 3.3 and UX-14; style guide 7.6 (group tile).
- **Approved.** Owner, F12 review (2026-12-29).

### CHG-09: All photos in one list

- **Date.** 2026-12-29
- **Change.** Show by gains a choice, **All photos**, always the last one (after **Country**, once that is built). It shows
  every photo in one scrollable list, with no group tiles:
  - the photos are in the usual order, newest taken first, under a heading for each month that has photos: "**December 2019**".
    The headings scroll with the photos and can't be clicked;
  - photos with no date taken come last, under the usual "**Date not known**" heading and its reason;
  - the list is one level: the path says "My photos", and there is no **Up**;
  - a photo opened from it steps through the whole list, across months and into the undated photos. The count, "photo 2 of 10,000",
    is of them all, and **‹ Back to My photos** returns to the same scroll position.

  It shows no new message. Choosing it starts at the top of the list; pressing it when it is already chosen does
  nothing. Like the other choices, it is remembered between uses.

  **Unchanged:** Folder is the choice on first use. The photo order is fixed, and there are no sort choices. The other
  choices, albums and M-19's **Show them** (which switches to Folder) work as before.
- **Changes.** REQ-BROWSE-03 (one more choice) and REQ-BROWSE-05 (this choice makes no groups); REQ-BROWSE-06 (the
  list counts as one group for stepping); REQ-GROUP-02, 07 and 09 (no tiles before the photos; the photo order is the same);
  REQ-SETTINGS-02 (the choice is remembered). `ux.md` 3.1 (item 3), 3.2 (no group tiles; month headings), 4.2 rules 4 and 6, S-02, UX-07, UX-08
  (steps 3 and 5), T-10 and the "Show by" row of section 7; style guide 7.3 and 7.7 (one more button in Show by; month
  headings look like the other section headings).
- **Retires.** The criterion "There is never a choice to not group at all" of REQ-BROWSE-03, and the out-of-scope bullet "A 'no
  grouping' choice or list of all photos" (`01-requirements.md`).
- **Approved.** Owner, plan check after F12 (2026-12-29).

### CHG-10: The smallest photo in the photo view

- **Date.** 2026-12-29
- **Change.** In the photo view's narrow layout the photo area may shrink to 112 tall, not 160, so that the main buttons, now with
  **Show in full window**, are never behind a message. This only happens in a small window with larger text and a very long
  album name. In an area under 160 tall the box in a photo's place has 16 above and below its words, not 32. While a tall message
  shows there, the reason line under the buttons may have to be scrolled to.
- **Changes.** Style guide 7.3 (row "Photo view, narrow layout: photo area", and the smallest window) and 7.14 (the 160 minimum, and
  the box's padding).
- **Approved.** Owner, F13 review (2026-12-29).

### CHG-12: Messages that give way

- **Date.** 2026-12-29
- **Change.** `ux.md` 3.5 says that only **OK** removes a notice. Three notices now also go by themselves, when they would mislead or pile up (CHG-15 adds M-05 to them):
  - a message about adding a folder (M-19) goes when she stops using a folder it names, because its **Show them** would lead nowhere;
  - the answer to an earlier **Look for new photos** (M-31) goes when she presses it again, so the one showing is always about the last look;
  - "Photopher couldn't open *IMG_1234.jpg*…" (M-32) gives way to the next message of the same kind. Opening several deleted photos one after
    another shows one message, about the last.

  No words change.
- **Changes.** `ux.md` 3.5 (notices), M-19, M-31, M-32, UX-05 step 4, UX-18, UX-33.
- **Approved.** Owner, Step 4 review of F15 to F18 (2026-12-29).

### CHG-13: Look for new photos while selecting

- **Date.** 2026-12-29
- **Change.** **Look for new photos** is greyed out while selecting, like **Folders** and **Settings** below it, and the line "Not available while
  selecting" covers it too. It works again as soon as she stops. So no check that she starts herself can change a selection. A drive plugged in while she is selecting still
  can: M-07 stays for that.
- **Changes.** REQ-SCAN-09 ("at any time they can browse" and "always available" are not while selecting), and the same words in section 1.5; `ux.md` 3.3 rule 4, 4.2 rule 1, UX-18 step 2, its steps 4 and 5 (a selection) and its variation "During a scan lock, or
  while editing"; style guide 7.5; the mockups `07-selecting.html` and `my-photos-selecting.html`, which show the button working.
- **Approved.** Owner, Step 4 review of F15 to F18 (2026-12-29).

### CHG-14: One message for a group that has gone

- **Date.** 2026-12-29
- **Change.** When the group she was in has gone after a check, M-18 is shown whatever the reason: "The group you were looking at is now empty, because its photos
  were removed or moved by another program." There is no separate message when the folder itself was deleted or moved.
- **Changes.** M-18; `ux.md` 3.5 (the order).
- **Retires.** M-22.
- **Approved.** Owner, Step 4 review of F15 to F18 (2026-12-29).

### CHG-15: Skipped items are announced once, with plainer reasons

- **Date.** 2026-12-29
- **Change.** "Finished. Some files or folders could not be read, so they are not shown." (M-05) is shown only when a check skipped something that was not already on the
  list. Otherwise one damaged file would bring the same message every time Photopher starts. The Folders screen's "Some items were skipped the last time Photopher
  checked your folders." with **See which** stays as long as anything is on the list. M-05 goes by itself when the list becomes empty, so **See which** never opens an empty one.

  In the list (D-10), anything that couldn't be read and isn't damaged says "Photopher couldn't open this file." or "Photopher couldn't open this
  folder.", not "isn't allowed to open". Photopher can't always tell a permission from another problem, such as a file another program is using, and
  a wrong reason would send her looking for the wrong thing.
- **Changes.** UX-20 steps 1 to 4, D-10, UX-19 step 6, UX-02 step 4, UX-03 step 4, UX-04, M-05, `ux.md` 3.5 (notices).
- **Approved.** Owner, Step 4 review of F15 to F18 (2026-12-29).

### CHG-16: Why the photos of folders inside a stopped one stay

- **Date.** 2026-12-31
- **Change.** When she stops using a folder that has other chosen folders inside it, D-08 gives the reason in plainer words: "Photos in *Holidays*
  will stay, because you've also added that folder separately." The baseline said "because you also chose that folder", which doesn't say how.
  For several folders: "Photos in *Holidays* and *Scans* will stay, because you've also added those folders separately."
- **Changes.** UX-05 (the variation with a chosen folder inside), D-08, the mockups `11-folders.html` and `visual/mockups/dialog-stop-using.html`.
- **Approved.** Owner, F15 review (2026-12-31).
