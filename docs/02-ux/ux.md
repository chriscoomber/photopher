# Photopher: UX design (Step 2)

> **What this document is.** The screens, user flows, navigation, wording and trade-offs for
> Photopher, designed from `docs/01-requirements.md` and the product principles in `CLAUDE.md`.
> It says what the user sees and does. It does not say how anything is built.
>
> The clickable wireframes are in `docs/02-ux/mockups/`. Start at `mockups/index.html`. They are
> low fidelity on purpose: grey boxes stand in for photos, and blue dashed boxes marked
> "Mockup note" are notes for the reader, not part of the app.
>
> Requirements marked **Stretch** or **Should** are designed here so the layout leaves room for
> them, but each is clearly labelled. The first release can leave them out without changing any
> other screen.
>
> Files stored only online are mentioned in one place only: one plain line on that folder's row
> on the Folders screen (S-06, REQ-SCAN-30). Nothing is shown about photos that are no longer
> there (REQ-SCAN-32): they simply aren't shown.
>
> **Retired:** D-05, D-06, D-09, UX-22, T-17, Q-01 to Q-19.
>
> **Folder names.** Every folder the user chooses has a **name in Photopher** (the
> requirements' "friendly name", REQ-SCAN-33). In examples, `C:\Users\Mum\Pictures` keeps the
> filled-in name "Pictures", and `D:\Photos`, a USB drive, has been named "Holiday snaps".

## Contents

1. Design principles used
2. Screen inventory: 2.1 Screens (S-01 to S-12) · 2.2 Dialogs (D-01 to D-17) · 2.3 Messages
   and banners (M-01 to M-34)
3. The main window in detail: 3.1 Top bar and what each view shows · 3.2 Content area in My
   photos · 3.3 Selecting · 3.4 Busy sign and progress panel (scan lock) · 3.5 Several messages
   at once
4. Navigation model: 4.1 "Up" and "Back" · 4.2 Other rules
5. User flows (UX-01 to UX-33)
   - First run, scanning and folders: UX-01 to UX-05, UX-32 (change a folder's name)
   - Browsing and looking at photos: UX-06 to UX-11 (UX-10, UX-11: images left out)
   - Albums: UX-12 to UX-17
   - Changes and problems: UX-18 (look for new photos) to UX-21, UX-33 (a photo's file has
     gone)
   - Settings: UX-23
   - Search and editing (Stretch): UX-24 to UX-27
   - Empty states: UX-28
   - Full window mode: UX-29, UX-30
   - When Photopher itself goes wrong: UX-31
6. Progress panel headings (scan lock kinds)
7. Wording guide
8. Trade-offs (clarity over polish; T-01 to T-20)
9. Requirement coverage
10. Open questions

---

## 1. Design principles used

1. **One main window, one way of moving.** The user is always in the main window. Everything
   else is either a full view inside it (a photo, an album, a search, editing) or a dialog with
   obvious buttons. There are no floating windows, tabs or panels to manage.
2. **Few modes.** There are only four modes the user can be in, and each one says so on screen:
   **selecting photos**, **editing a photo** (Stretch), **please wait** (a scan lock), and
   **full window** (the **Leave full window** control is always on screen).
3. **Big, labelled buttons.** Every action is a button with words on it. Icons are only used
   next to words. Nothing depends on hover, right-click, long-click or keyboard shortcuts alone.
   Shortcuts and long-click exist as extras.
4. **Say what happened, and how to undo it.** After an action, a message bar at the bottom of
   the window says in plain words what happened. Where the action can be undone, the message has
   an **Undo** button. Actions that cannot be undone and that lose something the user made
   (deleting an album, stopping using a folder, changing an original) ask first.
5. **Originals are sacred, and the app says so.** The welcome screen, the album dialogs and the
   folder dialogs all repeat, in plain words, that the user's photos on the computer are never
   moved, changed or deleted.
6. **Waiting is visible.** Whenever browsing is locked, a busy sign appears at once, and if the
   wait lasts more than about a second, a large progress panel says what the app is doing, how
   far it has got, and that the user can look around once it has finished.

---

## 2. Screen inventory

The main window has a fixed frame:

- **Side bar** (left): **My photos**, then the **Albums** list (A to Z) with **New album**, then
  at the bottom, always in view however long the albums list is, from top to bottom:
  - **Look for new photos**, a button (an action, not a place to go; UX-18);
  - the way into **Images left out** (S-12), whose label is the count itself: "**12 images left
    out**", "**1 image left out**", or "**No images left out**" (UX-10);
  - **Folders** and **Settings**.

  The side bar is shown on every screen of the main window except full window mode (S-11), so
  **Look for new photos** and the left-out count can be seen wherever the user is browsing.
- **Top bar** (above the content, in the browsing views only: My photos, an album, search
  results): **Show by** (My photos only), the AI edition's **Search** box, **Select**, and
  **+ Add a folder**. Section 3.1 says exactly which views show what.
- **Content area**: whichever view is current.
- **Message bar** (bottom, appears when needed): plain-words messages, with **OK** and, where
  possible, **Undo**.
- **Busy sign and progress panel** (during a scan lock only): see S-10 and section 3.4.

### 2.1 Screens (views)

| ID | Screen | Purpose | Requirements served | Mockup |
|---|---|---|---|---|
| S-01 | **Welcome** (first run, or when Photopher has had to start again: UX-31 D) | Explain the app in two sentences, show the suggested folders (each with its name filled in), and let the user tick the ones to use, choose another folder (naming it), or skip. After starting again, M-33 sits at the top. | REQ-SCAN-01, 02, 16, 17, 33, REQ-NFR-USE-02, REQ-NFR-REL-02 | `01-welcome.html`, `#fresh` |
| S-02 | **My photos** (the group browser) | Show the current level of the current grouping: group tiles first, then photos. Includes **Show by**, the "where am I" path and the **Up** button. Showing by Folder, top-level tiles are named by the folders' names in Photopher. | REQ-BROWSE-01, 03, 05, REQ-GROUP-01 to 09, 11, 12, 13, REQ-SCAN-05, 23, 33, REQ-ALBUM-11 | `03-browse-folders.html`, `04-browse-inside-folder.html`, `05-browse-date.html`, `05b-browse-camera.html` |
| S-03 | **Photo view** | One photo as large as the space allows, with **Previous** / **Next**, **Copy picture** (**Copy video** for a video), **Add to album…**, **Take out of this album** (only when opened from an album), **Edit** (Stretch, photos only), **Show in full window** (last in the button row), a details panel, "photo N of M", and the reason line (M-24) under the button row when buttons are greyed out. Normally Previous and Next sit either side of the photo with the details panel beside it; in a narrow window they move below the photo (UX-08, "Narrow window"). | REQ-BROWSE-02, 06, 07, 08, 10, REQ-SHARE-01, REQ-ALBUM-03, 04, REQ-SCAN-23 | `06-photo-view.html`, `#narrow` |
| S-04 | **Album** | The photos in one album, newest taken first, with **Select**, **Rename album**, **Delete album**. | REQ-ALBUM-04, 05, 09, 10, 11 | `09-album.html` |
| S-05 | **Albums list** (part of the side bar) | Every album by name, A to Z. With no albums, a short line "No albums yet." under **New album**. | REQ-ALBUM-01, 05 | `09-album.html`, `15-empty-states.html#noalbums` |
| S-06 | **Folders** | The folders Photopher looks in, A to Z by their names in Photopher. Each row: the name (large), its full place on the computer (small grey text; when two folders in the list have the same place on different drives, each adds the drive's own name: "`D:\Photos` · on the drive *Foo*", UX-04, unless the drives' names are the same or missing), its photo count ("0 photos" for a folder with none: it is still listed, though it is not a group in My photos), and whether it can be reached. Each row has **Change name** (UX-32) and **Stop using this folder**. Two lines at the top: Photopher looks in all the folders inside them, except hidden folders and the computer's own system folders; and "Photopher checks these folders each time it starts. If you add, change or delete photos while Photopher is open, press **Look for new photos**." (T-19). **+ Add a folder**, and a note about anything skipped in the last check. Rows never mention left-out images: those are counted only in the side bar and S-12. **Files stored only online:** when a folder holds any, or is itself kept only online, its row has one plain line (M-34): "Some or all of its photos are kept only online, so Photopher can't show them." No count, no list, no button. A chosen folder that is itself kept only online shows its name, its place and this line only: no photo count and no "can't be reached". It is brought up to date at each check and goes away when there are none. A folder inside another folder in the list has its own line when it holds such files; the outer folder's line covers them too. Photopher copies (Stretch) never has one. This is the only place in the app that mentions such files. | REQ-SCAN-01, 03, 09, 12, 19, 21, 23, 29, 30, 33, REQ-SHARE-05 | `11-folders.html` |
| S-07 | **Settings** | Text size (Normal / Larger), High contrast (Off / On), **Full window** (with **Show the explanation again** after the user chose "don't show again"; UX-30), and a short "About" that says the app never uses the internet. Text size and High contrast start from, and follow, the computer's own settings until the user changes them here (UX-23). There is no preview quality choice: previews have one fixed quality (REQ-NFR-DISK-01). | REQ-SETTINGS-02, 04, REQ-NFR-USE-07, 08, 11, REQ-NFR-OFF-01 | `12-settings.html`, `#fwoff`, `#fwagain` |
| S-08 | **Search results** (AI edition, Stretch) | Photos that are a good match for what the user typed, best first, with **Select** and **Back**. | REQ-AI-04, 05, REQ-ALBUM-07, 11 | `13-search.html` |
| S-09 | **Edit photo** (Stretch) | Turn left/right, crop, **Undo changes**, **Save as a copy**, **Change the original…** (only for kinds of file where that is safe), **Back to photo**. | REQ-EDIT-01 to 06, REQ-SHARE-03, 06, REQ-NFR-USE-05 | `14-edit.html` |
| S-10 | **Please wait** (scan lock state of any screen) | Not a separate screen: whatever screen is showing stays visible with its controls greyed out. A busy sign appears at once in the middle; after about a second it is replaced by the progress panel. New photos appear as they are found. | REQ-SCAN-08, 09 (looking for new photos), 23 (check when a folder can be reached again), 26, REQ-NFR-USE-06, REQ-EDIT-05, 06 | `02-scanning.html` (both stages), `12-settings.html#locked`, `16-full-window.html#locked` |
| S-11 | **Full window mode** (entered from the photo view) | The photo (or video, Stretch) as large as the app's window allows, the whole photo, the right way up, on a plain background. Nothing else, except: **Leave full window** (always at the top right), the explanation D-14 on entry, **‹ Previous** / **Next ›** sliding in when the pointer nears the left or right edge, and the first/last notice M-23. Fills the app's window only: the window's own frame and the computer's taskbar stay visible, and the window's size does not change. The side bar, top bar, details, buttons and message bar are hidden. | REQ-BROWSE-10, 11, 12, 13, REQ-BROWSE-06, REQ-BROWSE-08 (Stretch), REQ-SCAN-26 | `16-full-window.html` |
| S-12 | **Images left out** (the requirements' "left-out images review"; reached from the side bar entry "12 images left out") | The one place where every image the app left out is listed, by folder, so the user can look at any of them and say **It's a photo** or **Not a photo**, or say **None of these are photos** for a whole folder, each with **Undo**. With the Stretch part, the images the user said are not photos can be shown too, in their own section, each with **It's a photo**. Its layout is in UX-10. | REQ-SCAN-07, 20, 25, 28 (Stretch), 29 | `10-review-left-out.html`, `#none`, `#ignored` |

### 2.2 Dialogs

All dialogs sit in the middle of the window over a dimmed background. Each has at most two or
three buttons. The safe choice is always on the left and named in words ("Cancel", "Keep
editing"), never just "No". Every button says what it does.

**Emphasis in the risky confirmation dialogs.** In the four
dialogs that confirm something that can't be undone or loses the user's work, **D-04 Delete
album?**, **D-08 Stop using this folder?** (all variants), **D-11 Leave without saving?** (and
its "Close Photopher without saving?" variant) and **D-12 Change your original photo?**, the
**safe choice** (**Cancel**, or **Keep editing** in D-11) is the **emphasised** button, and the
action button (**Delete album**, **Stop using this folder**, **Leave and lose changes** /
**Close and lose changes**, **Change my original**) is shown **as a caution**, not as the main
choice. *Reason:* the dialog should steer towards the choice that loses nothing. Button wording,
order and placement are as given in each flow. How "emphasised" and "caution" look is for the
visual design. In every other dialog, emphasis in the wireframes is a placeholder.

| ID | Dialog | Opens from | Requirements served | Mockup |
|---|---|---|---|---|
| D-01 | **Add to album** | Selection bar **Add to album…**; photo view **Add to album…** | REQ-ALBUM-03, 08, 01 | `08-add-to-album.html` |
| D-02 | **New album** (type a name) | Side bar **New album**; D-01 **New album…** | REQ-ALBUM-01 | `08-add-to-album.html#new`, `#dup` |
| D-03 | **Rename album** | Album screen **Rename album** | REQ-ALBUM-09 | `09-album.html#rename` |
| D-04 | **Delete album?** | Album screen **Delete album** | REQ-ALBUM-10 | `09-album.html#delete` |
| D-07 | **This is a whole drive** (warning, and naming the drive: the whole-drive form of D-16; with D-16's extra line when another folder in the list has the same place on a different drive, UX-04) | After picking a folder that is the top of a drive | REQ-SCAN-24, 29, 33, REQ-SCAN-01, 23 | `07b-add-folder.html#drive`, `#nolabel` |
| D-08 | **Stop using this folder?** (variants: photos go; with a box if some are in albums; with a box if the user made photo / not-a-photo choices; a folder that can't be reached; nothing changes because the folder is inside another one) | Folders screen | REQ-SCAN-21, 12, 27, 33 | `11-folders.html#stop`, `#stopaway`, `#stopnested` |
| D-10 | **Some items were skipped** (list) | Message M-05 or Folders screen **See which** | REQ-SCAN-19 | `11-folders.html#skipped` |
| D-11 | **Leave without saving?** (Stretch), and its variant **Close Photopher without saving?** | Any way out of Edit with unsaved changes; closing the window with unsaved changes | REQ-EDIT-03 | `14-edit.html#leave`, `#close` |
| D-12 | **Change your original photo?** (Stretch) | Edit **Change the original…** | REQ-EDIT-05, REQ-NFR-USE-05 | `14-edit.html#apply` |
| D-13 | **Already in Photopher** (information) | After picking a folder that is already in the list | REQ-SCAN-01, 12, 33 | `07b-add-folder.html#already` |
| D-14 | **Full window explanation** (a box in the middle of S-11, over the photo; not a dimmed-background dialog, and not blocking: see UX-29) | Entering full window mode, unless the user chose **Don't show this again** | REQ-BROWSE-11, REQ-SETTINGS-02, 04 | `16-full-window.html` (shown on opening) |
| D-15 | **Photopher has to close** (one button, **Close Photopher**; an ordinary dialog like D-13) | Something goes wrong inside Photopher that it can't carry on from while open, where it is still able to say so (UX-31). Opens over anything, including a scan lock and full window mode | REQ-NFR-REL-01 | none (an ordinary dialog; wording in UX-31) |
| D-16 | **Name this folder** (a name box filled in for the user, like D-02's; with an extra line when another folder in the list has the same place on a different drive, UX-04) | After picking a folder that is not the top of a drive: from **+ Add a folder**, or **Choose a different folder…** on the Welcome screen | REQ-SCAN-01, 03, 33 | `07b-add-folder.html#name`, `#taken`, `#insidename`, `#otherdrive` |
| D-17 | **Change name** (same name box and rules as D-16) | Folders screen **Change name** | REQ-SCAN-33 | `11-folders.html#rename` |
| — | **Folder picker** | **+ Add a folder** anywhere | REQ-SCAN-01, 03 | the computer's own folder picker (no mockup) |

### 2.3 Messages and banners

Messages appear in the message bar unless the table says otherwise.

| ID | Where | Text (draft) | Buttons | Requirements |
|---|---|---|---|---|
| M-01 | Message bar | "Copied. You can now paste it into an email or a document." / (video, Stretch) "Copied. You can now paste the video into an email or a chat." | OK | REQ-SHARE-01 |
| M-02 | Message bar | "Added 12 photos to *Holiday*." / "Added 9 photos to *Holiday*. 3 were already in it." / (one photo) "Added to *Holiday*." | Undo, OK | REQ-ALBUM-03, 08 |
| M-03 | Message bar | "Taken out of *Holiday*. The photo is still on your computer and in My photos." | Undo, OK | REQ-ALBUM-04 |
| M-04 | **Row or folder-heading status inside S-12** (not the message bar) | Row: "Marked as a photo. It is now in My photos." / "Marked as not a photo." · Folder heading, after **None of these are photos**: "4 images marked as not photos." / "1 image marked as not a photo." (one Undo for all of them; their rows say "Marked as not a photo." with no Undo of their own) | Undo (on the row or heading, until the user leaves S-12) | REQ-SCAN-20, 25, 28 |
| M-05 | Message bar (after a lock) | "Finished. Some files or folders could not be read, so they are not shown." | See which, OK | REQ-SCAN-19 |
| M-06 | Message bar (after a lock) | "The photo you were looking at, *IMG_1234.jpg*, has been removed, moved or replaced by another program, so Photopher no longer shows it." (+ "Your unsaved changes to it are gone." if it was being edited; + "It is no longer shown in your album *Holiday* either." if opened from an album) | OK | REQ-SCAN-26, 31, REQ-BROWSE-02, REQ-EDIT-03 |
| M-07 | Message bar (after a lock) | "2 of the photos you had selected have been removed, moved or replaced by another program, so they are no longer selected." | OK | REQ-SCAN-26, 31, REQ-ALBUM-07 |
| M-08 | Banner at the top of My photos and Folders | "*Holiday snaps* can't be reached right now. Its photos are shown faded. If it's on a drive, plug that drive in." The same words whatever the reason (unplugged, a different drive in its place, the folder deleted or renamed). On the Folders screen it adds "If you no longer have it, you can stop using it below." · Several folders: one line each. Always the folder's name in Photopher, never a place or drive letter. | Go to Folders | REQ-SCAN-23, 33 |
| M-09 | In the photo view, in place of the photo | "This photo can't be reached right now. It is in *Holiday snaps*, which can't be reached. If it's on a drive, plug that drive in to see it." | — | REQ-SCAN-23, 33 |
| M-10 | In the photo view, in place of the photo | "This photo can't be shown. The file may be damaged." | — | REQ-SCAN-11, 19 |
| M-11 | Message bar (only after Ctrl+C; the Copy button itself is greyed out with the reason in M-24) | "This photo can't be copied right now." + the reason from M-09 or M-10 | OK | REQ-SCAN-23, REQ-SHARE-01 |
| M-12 | Message bar (Stretch) | "A copy with your changes has been saved. You'll find it in *Photopher copies* when showing by Folder. It is in the same albums as the original." | OK | REQ-EDIT-06, REQ-SHARE-06 |
| M-13 | Message bar (Stretch) | "Your original photo has been changed." | OK | REQ-EDIT-05 |
| M-14 | Message bar (Stretch) | "Your original photo could not be changed, so it has been left exactly as it was." + a plain reason where one is known, for example "There isn't enough space on the disk." or "Another program may be using it." Your changes are still here, so you can try again or **Save as a copy**. | OK | REQ-EDIT-05, REQ-NFR-SAFE-03 |
| M-15 | Message bar | "Album *Holiday* deleted. The photos that were in it are still on your computer and in My photos." | OK | REQ-ALBUM-10 |
| M-16 | Message bar | "You stopped using *Downloads*. Nothing on your computer was changed." (the folder's name in Photopher) | OK | REQ-SCAN-21, 33 |
| M-17 | Message bar | "No longer selecting." (after **Stop selecting** with photos selected) | Undo, OK | REQ-ALBUM-07 |
| M-18 | Message bar (after a lock, or with M-32 when the photo that went was the last in its group) | "The group you were looking at is now empty, because its photos were removed or moved by another program." | OK | REQ-SCAN-26 |
| M-19 | Message bar (after an added folder's lock; every *name* here is the folder's name in Photopher) | "Finished looking in *Holidays*. 340 photos found." / (only left-out images) "Finished looking in *Downloads*. No photos were found, but 4 images were left out because they don't look like photos." / (nothing) "Finished looking in *Empty folder*. No photos or images were found in it." / (inside a folder already added) "*Holidays* has been added. Its photos were already in Photopher, inside *Pictures*." | Show them / Check them (opens S-12) / —, OK (see UX-04) | REQ-SCAN-01, 20 |
| M-20 | Message bar (Stretch, after the startup check) | "Last time, Photopher was closed while it was changing *IMG_1234.JPG*. Your original photo has been left exactly as it was. The changes you made were not saved." | OK | REQ-EDIT-05, REQ-NFR-SAFE-03 |
| M-21 | **Inside D-02 / D-03, under the name box** (not the message bar) | "You can't make two albums with the same name. You already have an album called *Holiday*." | — (the main button stays greyed out) | REQ-ALBUM-01, 09 |
| M-22 | Message bar (after a lock) | "The folder *Old scans* is no longer there, because it was deleted or moved by another program." | OK | REQ-SCAN-26 |
| M-23 | **First/last notice, in full window mode only** (S-11; not the message bar, which is hidden there) | "This is the first photo." / "This is the last photo." / (a set with one photo) "This is the only photo here." | OK (also goes on any other key press or any click; see UX-29) | REQ-BROWSE-13 |
| M-24 | **Reason line in the photo view**, on its own line under the button row (not the message bar), shown when **Copy picture** / **Copy video** and **Edit** are greyed out | Can't reach: "Can't reach this photo right now." · Damaged: "Can't show this photo. The file may be damaged." (for a video, "this video") | — | REQ-SCAN-23, REQ-SCAN-11, REQ-SHARE-01 |
| M-25 | Message bar (notice; after a lock that it stopped, or as soon as it happens) | **The disk is full.** Work stopped: "Photopher had to stop looking through your folders because the disk *C:* is full. Some photos may be missing or out of date until it can finish. Free up some space on *C:*, for example by emptying the Recycle Bin, then close Photopher and open it again." · No work stopped: "The disk *C:* is full, so Photopher can't save changes such as new albums. Free up some space on *C:*, for example by emptying the Recycle Bin." (The same words for every kind of lock; UX-31.) | OK | REQ-NFR-REL-01 |
| M-26 | Message bar (action message, straight after the user's action) | **A change couldn't be saved because the disk is full.** "Photopher couldn't save your change because the disk *C:* is full, so nothing was changed. Free up some space on *C:*, for example by emptying the Recycle Bin, then try again." · Save as a copy (Stretch): "Photopher couldn't save the copy because the disk *C:* is full. Your changes are still here, so you can try again once you have freed up some space." | OK | REQ-NFR-REL-01 |
| M-27 | Message bar (notice, after a lock that it stopped) | **Something unexpected stopped the work.** "Photopher had to stop looking through your folders because something went wrong. Some photos may be missing or out of date. Close Photopher and open it again to finish. Nothing on your computer was changed." (The same words for every kind of lock; UX-31.) | OK | REQ-NFR-REL-01 |
| M-28 | Message bar (notice, after the startup check) | **Photopher stopped unexpectedly last time.** "Last time you used it, Photopher had to close because something went wrong inside it. Your photos on your computer have not been affected. Anything you did just before it closed may not have been saved, so you may want to check it. You can carry on as normal." | OK | REQ-NFR-REL-01 |
| M-29 | Message bar (notice, after the startup check) | **Photopher repaired its own information.** "Photopher found a problem with its own information about your photos, and has repaired it. Some changes you made the last time you used Photopher may have been lost, for example a new album, photos added to an album, a folder you added or a setting you changed. Your photos on your computer have not been affected. If something is missing, you can do it again." | OK | REQ-NFR-REL-01, REQ-NFR-REL-02 |
| M-30 | **Reason line inside D-16 / D-17 / D-07, under the name box** (not the message bar), like M-21 | Empty (plain grey text, not the problem style): "Type a name for this folder to carry on." ("this drive" in D-07) · Already used (problem style): "You already have a folder called *Photos* in Photopher. Please type a different name." · At 40 letters (plain grey text, because the main button still works): "A name can't be longer than 40 letters." · Stretch (problem style), the copies group's name: "*Photopher copies* is the name Photopher uses for the copies you make. Please type a different name." | — (the main button stays greyed out, except at 40 letters) | REQ-SCAN-33 |
| M-31 | Message bar (notice, after a **Look for new photos** lock; UX-18). The count is of new photos only: photos Photopher didn't know before, including a different file now at a place it knew (REQ-SCAN-31). A photo that comes back (for example from the Recycle Bin) is shown again but not counted, and never mentioned (REQ-SCAN-32) | "Finished looking for new photos. 23 new photos found." / (one) "… 1 new photo found." / (none) "Finished looking for new photos. No new photos were found." · Added when it applies: "8 images were left out because they don't look like photos." · "*Holiday snaps* can't be reached right now, so Photopher couldn't look in it." (several: "*Holiday snaps* and *Old phone* can't be reached right now, so Photopher couldn't look in them.") · None of the folders could be reached: "Photopher couldn't look for new photos, because none of your folders can be reached right now. If they're on a drive, plug it in." (on its own) | OK | REQ-SCAN-09, 23 |
| M-32 | Message bar (notice, straight away, with no lock; UX-33) | "Photopher couldn't open *IMG_1234.jpg*, because it has been removed or moved by another program since Photopher last looked. It is no longer shown." ("couldn't show" when stepping to it with Previous / Next or in full window mode, "couldn't copy" for Copy, "couldn't edit" for Edit, "couldn't save your changes to" for Save as a copy / Change the original) · + "Your unsaved changes to it are gone." if it was being edited · + "It is no longer selected." if it was selected · + "It is no longer shown in your album *Holiday* either." if opened from an album | OK | REQ-SCAN-09, 26, 30, 32, REQ-EDIT-03 |
| M-33 | **Box at the top of the Welcome screen** (S-01), only after Photopher has had to start again because its information about the photos was damaged with no usable copy (UX-31 D5); never when only the settings were damaged (those reset with no message); not the message bar | **Photopher had to start again.** "Photopher found a problem with its own information about your photos and couldn't repair it, so it has had to start again, as if it were new. Your photos on your computer are safe: nothing has been moved, changed or deleted. Please choose your folders again below. Your albums, and the names you gave your folders, couldn't be kept." | — (it goes when the user leaves the Welcome screen) | REQ-NFR-REL-01, REQ-NFR-REL-02 |
| M-34 | **Line on a Folders row** (S-06; not the message bar) | "Some or all of its photos are kept only online, so Photopher can't show them." The same words when the folder holds such files (or a folder inside it is kept only online) and when the chosen folder is itself kept only online. | — | REQ-SCAN-30, REQ-SCAN-01 |

Messages never fade away on a timer (see Trade-offs T-04). How long each one stays, and what
happens when several are due at once, is in section 3.5.

---

## 3. The main window in detail

### 3.1 Top bar and what each view shows

| View | Up / Back button | Path | Show by | Search (AI) | Select | + Add a folder |
|---|---|---|---|---|---|---|
| My photos, top level | — | "My photos" | yes | yes | yes | yes |
| My photos, inside a group | **‹ Up to *parent*** | yes | yes | yes | yes | yes |
| Album | — | "Album: *Holiday*" heading | — | yes | yes | yes |
| Search results (AI) | **‹ Back to *where you were*** | "Photos of "cat"" heading | — | yes | yes | yes |
| Photo view | **‹ Back to *group / album / search results*** | group path, "photo N of M" | — | — | — | — |
| Edit (Stretch) | **‹ Back to photo** | "Editing *file name*" | — | — | — | — |
| Full window mode (S-11) | no top bar at all; only **Leave full window** at the top right | — | — | — | — | — |
| Folders | — | "Folders" heading | — | — | — | yes (in the screen) |
| Settings | — | "Settings" heading | — | — | — | — |
| Images left out (S-12) | — | "Images left out" heading | — | — | — | — |
| While selecting | as for the view underneath (in the path row) | yes (path row) | yes, moved to the right end of the path row | yes (in the selection bar) | replaced by the selection bar | yes (in the selection bar) |

So **+ Add a folder** is always one click away in every browsing view, while selecting, and on
the Folders screen (REQ-SCAN-03: "any time" except during a lock), but not inside the photo
view, Edit, Settings or Images left out, which the user leaves with one click.

**Look for new photos** and the **Images left out** entry are in the side bar, not the top bar,
so that they are in view on every screen the user browses from, the photo view included, not
just where the top bar is (REQ-SCAN-09, REQ-SCAN-20).

Parts of the top bar in My photos, from left to right:

1. **‹ Up to *parent*** button (hidden at the top level). See section 4 for Up versus Back.
2. **Where am I** path: "My photos › Pictures › Holidays". Every part is a button that goes
   straight there. Showing by Folder, the part after "My photos" is the folder's **name in
   Photopher** ("My photos › Holiday snaps › 2018"); every later part is a real folder name. A combined folder chain (REQ-GROUP-11) is one part: "Scans › Family" is
   shown as a single button, in one box, so the user can see it is one step. This is the same at
   the top level: "My photos › Phone backup › DCIM › Camera", with "Phone backup › DCIM ›
   Camera" as one part (UX-06).
3. **Show by:** four large side-by-side buttons: **Folder**, **Date taken**, **Camera**,
   **Country** (Should). The current one is filled in.
4. **Search** box (AI edition only): a text box with the hint "Search, for example: cat, beach,
   birthday cake" and a **Search** button.
5. **Select**.
6. **+ Add a folder**.

### 3.2 Content area in My photos

- **Group tiles first.** Each tile is about 180 × 180 pixels: a 2 × 2 mini-collage of photos from
  that group, the group name in large text below, and the number of photos underneath.
  - **The photo count ("124 photos") counts every photo in the group, including those in its
    sub-groups**, the same set the collage is drawn from. Unavailable photos are counted.
    Photos that are no longer there are not counted, and nothing says they are gone
    (REQ-SCAN-32, REQ-GROUP-07).
- **Folder tile names** (Show by Folder): at the top level, each tile is named by the folder's
  **name in Photopher** (REQ-SCAN-33), for example "Holiday snaps" for `D:\Photos`. For a combined
  chain at the top level, only the first part is that name: "Phone backup › DCIM › Camera".
  Inside a folder, every tile uses the real folder name, including a folder the user also
  chose separately (it keeps its real name in the groups; its own name in Photopher appears only
  on the Folders screen and in messages about it). **The exception:** a folder the user chose
  that sits inside a hidden or system folder of another chosen folder (for example
  `Pictures\Private\Wedding`, where *Private* is hidden) is not found inside the outer one, so it
  is a **top-level tile of its own**, under its name in Photopher ("Wedding"), like any other
  chosen folder (REQ-SCAN-27, 29, REQ-GROUP-04).
- **Folder groups depend only on photos** (REQ-GROUP-01, 04, 05, 11). A folder is a tile only if
  it holds photos, directly or deeper inside. Tiles, notes and headings in My photos say nothing
  about left-out images, or images the user said are not photos: those are counted in the side
  bar and listed in S-12 (UX-10). A folder the user chose that holds no photos has no tile, but
  is still on the Folders screen, with "0 photos".
- **Folder tiles are in A to Z order of the name on the tile, including "Photopher copies"** (Stretch, REQ-GROUP-09,
  REQ-GROUP-12). Its tile has a white strip "Copies you made by editing" so it stands out, but
  it is sorted like any other folder.
- **Hover text** on folder tiles shows the full place on the computer, for example
  `C:\Users\Mum\Pictures` (Should, REQ-GROUP-13). For a combined chain tile, at any level, it is
  the place of the last folder in the chain, the one the tile opens. Hover always shows the real
  place on the computer, never the name in Photopher. Inside a folder, the same full place is also
  written in small text under the path, so nobody needs hover to find it (see T-06).
- **Photos second**, under a thin heading:
  - inside a group: "Photos taken in December 2019" / "Photos in this folder" / "Photos taken
    with a Canon EOS 450D";
  - loose photos at the top level, with a heading and one-line reason:
    - Date taken: **"Date not known"**: "These photos don't have the date they were taken saved
      in them."
    - Camera: **"Camera not known"**: "These photos don't have the camera saved in them."
    - Inside a camera make: **"Model not known"**: "These photos were taken with a Canon, but
      the camera model isn't saved in them."
    - Country: **"Place not known"**: "These photos don't have the place they were taken saved
      in them."
- **Photo tiles** are about 120 × 120 pixels, square-cropped previews, the right way up.
  Unavailable photos are faded with a small label "Can't reach" in the corner (REQ-SCAN-23).
  Videos (Stretch) show a play symbol and the word "Video" (REQ-BROWSE-09).
  A preview may be out of date if another program changed the photo since Photopher last
  looked; it is brought up to date at the next check (UX-18, UX-33).

### 3.3 Selecting

When selecting, the top bar is replaced by a dark **selection bar** so the mode is obvious:

> **Selecting photos** · **12 photos selected** · [Search box, AI edition] ·
> [**Add to album…**] · [**Stop selecting**] · [**+ Add a folder**]
> · "Click photos to select or unselect them. You can go into other groups and albums and keep
> selecting."

Below it, the **path row** stays as normal (**Up** / **Back**, the "where am I" path), and in My
photos **Show by** moves to the right end of the path row, because the selection bar has taken
the top bar's place.

Rules while selecting:

1. **Clicking a photo ticks or unticks it.** It does not open the photo view.
2. **Moving around still works**: the path, **Up**, **Show by**, **My photos** and every album
   in the side bar, and (AI edition) **Search**, which stays in the selection bar so the user
   can search and keep selecting from the results (REQ-ALBUM-07). The selection bar, with the
   count, is shown in every one of these views.
3. **+ Add a folder stays available** in the selection bar (REQ-SCAN-03). It
   starts a scan lock as usual; the selection survives the lock (REQ-SCAN-26).
4. **Folders, Settings, New album and the Images left out entry in the side bar are greyed
   out**, with the small line "Not available while selecting" under them. The Images left out
   entry still shows its count. In an album, **Rename album** and **Delete album** are hidden.
   **Look for new photos stays available**, like **+ Add a folder**: it starts a scan lock as
   usual and the selection survives it (REQ-SCAN-26). This keeps the count always visible and means nothing the user does
   while selecting can quietly change the selection (for example stopping using a folder). To
   make a new album for the selection, the user uses **New album…** inside **Add to album…**
   (D-01).
5. **Add to album…** is greyed out while nothing is selected. It is the only action offered for
   a selection (REQ-ALBUM-08).
6. **After Add to album…** selecting stops and M-02 is shown. Its **Undo** takes out of the
   album only the photos this action added (photos that were already in it stay), **and brings
   the selection back** exactly as it was, so the user is selecting again.
7. **Stop selecting** (or Escape) ends selecting at once. If photos were selected, M-17 offers
   **Undo**, which brings the same selection back.
8. **Long-click** on a photo starts selecting with that photo already selected.

Each photo tile shows a large tick box in its corner while selecting; selected photos have a
thick border and a tick.

### 3.4 Busy sign and progress panel (scan lock)

**As soon as** a scan lock starts:

- every control in the window is greyed out and does nothing, including the side bar, the top
  bar, the selection bar, the photo view's buttons and the Edit buttons;
- **keyboard shortcuts, long-click and the mouse's back button also do nothing**;
- a **busy sign** (a small spinning circle with "Please wait") appears in the middle of the
  content area.

**Once the lock has lasted about a second**, the busy sign is replaced by the **progress panel**,
fixed at the top of the content area:

> **Please wait: Photopher is looking for photos** (or one of the other headings in section 6)
> [■■■■■■■■□□□□□□□□] **3,214 of about 8,000**
> "Finding photos and making small previews of them. You can look around once this is finished."

A lock that ends within about a second shows only the busy sign, so very short locks (one new
photo) do not flash a panel.

During the lock:

- **The view does not change.** The lock is shown over whatever screen the user is on (My
  photos at any level, an album, search results, the photo view, full window mode, Edit,
  Folders, Settings or Images left out). Photos that belong in that view appear as they are
  found. On the Folders screen the photo counts go up instead. On Settings only the panel
  changes. On Images left out, newly found left-out images appear in their places in the list,
  and images that are no longer there drop out of it, with nothing said.
- **The side bar's left-out count** follows the images as they are found, so it is right when
  the lock ends.
- **In full window mode** (S-11) the user stays in full window mode (UX-29, "A scan lock"). The
  busy sign shows in the middle of the window and the progress panel at the top, left of
  **Leave full window**, which stays visible but greyed out. The arrow keys do nothing, and
  Previous and Next don't slide in. If the explanation (D-14) is showing, it is frozen like a
  dialog (below); the first/last notice (M-23) goes away.
- **The window's own close button still works**, with no warning (the next startup check
  carries on).
- **The one exception: unsaved edits** (Stretch). If the window is closed during a lock while
  an edit has unsaved changes, D-11's "Close Photopher without saving?" dialog appears over the
  lock. **Keep editing** closes the dialog and the lock carries on; **Close and lose changes**
  closes Photopher (UX-25).
- **The other exception: D-15 "Photopher has to close"** (UX-31) can also open over a lock.
  These two are the **only dialogs that can open during a lock**.
- **Search results** (AI edition) are kept up to date like any view: photos that the change
  removes drop out, and new or changed photos that are a good match appear in their place in
  the order, as they are found and their contents are worked out.

**A dialog that is already open when a lock starts** (in practice, a plug-in check, which
starts by itself when a drive comes back, UX-19; every other lock is started by the user, from
a button that is not inside a dialog) is **frozen, not closed**:

- The dialog stays where it is, greyed out, with everything the user had done in it kept
  exactly: a half-typed album or folder name (D-02, D-03, D-16, D-17, D-07), the choice still
  waiting in D-08, D-04 or **D-12**. A line at the top of the dialog says "Please wait:
  Photopher is checking a folder. You can carry on in a moment." Nothing in it can be pressed,
  so **no confirmation can be given by accident during a lock**, and **nothing is written to an
  original** while frozen.
- When the lock ends, the dialog works again exactly as it was. Its content is brought up to
  date first:
  - D-08: the numbers (photos, photos in albums) are recounted, and the boxes come and go to
    match; its first line follows whether the folder can now be reached.
  - D-16 / D-17 / D-07: unchanged, with what the user had typed kept (no folder's name can
    change during a lock).
  - D-12 (change the original), D-01, D-04 and the rest: unchanged.
  - **If the change removed the thing the dialog is about** (the photo in D-12 or D-01), the
    dialog closes and the after-lock message explains why (M-06).
- **The computer's own folder picker** can't be frozen by Photopher. It stays usable. If the
  user picks a folder while a lock is running, Photopher remembers the choice and, as soon as
  the lock ends, opens D-16 to name it (or D-07 or D-13 if they apply).

*Reason:* freezing keeps the user's work and stops anything being confirmed during a lock,
without making the plug-in check wait for the user to finish with the dialog.

When the lock ends, the busy sign or panel goes away, every control works again, and the user
is exactly where they were (with the exceptions in UX-18).

**A lock that is stopped by a problem in Photopher itself** (the disk is full, or something
unexpected goes wrong) ends in the same way: the busy sign or panel goes away, every control
works, the user is where they were, and photos found so far stay shown. A notice says what
happened and what to do (M-25 or M-27, UX-31).

### 3.5 Several messages at once

Messages come in two kinds:

- **Action messages** say what the user's own last action did: M-01 to M-03, M-11 to M-17, and
  M-26 (the change couldn't be saved); M-21 aside (it lives in its dialog). **Only one is shown at a time**: a new action message replaces
  the previous one, and **Undo always undoes the action named in the message on screen**.
  *Reason:* with one Undo visible there is never any doubt about what it will undo.
  Navigating (moving between groups, albums, views) does **not** remove an action message; only
  OK or the next action message does.
- **Notices** tell the user about something they didn't cause, or the result of work that
  took a while, after a lock, at startup, or (M-32) when a photo's file turns out to have gone:
  M-05, M-06, M-07, M-18, M-19, M-20, M-22, M-25, M-27, M-28, M-29, M-31, M-32. **They stay until the user
  presses OK on each one.** Nothing else removes them. The same notice is never shown twice at
  once: if it is already showing, it is not added again.

When several notices are due at the same moment, they are **stacked in the message area, one row
each**, each with its own buttons, in this fixed order (top to bottom):

1. problems in Photopher itself: M-29 (information repaired), M-28 (stopped unexpectedly last
   time), M-25 (disk full), M-27 (work stopped). *Reason:* they can explain everything below
   them, for example why some photos are missing;
2. what happened to what the user was doing: M-06 (open photo removed), M-32 (a photo's file
   had gone), M-18 / M-22 (group or folder gone), M-07 (selection changed);
3. what the user asked for: M-19 (folder added), M-31 (looked for new photos);
4. problems found in the user's files: M-05 (items skipped), M-20 (original not changed last
   time).

An action message, if any, sits below the notices. *Reason:* stacking shows everything at once
with no hidden queue to find, and these coincidences are rare enough that the stack stays
short.

**In full window mode** the message bar is hidden (REQ-BROWSE-10). Notices that become due
there (for example M-05 after a plug-in check) wait, and appear in the message bar, in
the order above, as soon as the user leaves full window mode. An action message that was showing
when the user entered full window mode is shown again on leaving. No action messages arise in
full window mode, because it offers no actions. The exceptions are M-06 (the shown photo was
removed by a lock) and M-32 (the user stepped to a photo whose file had gone): the user is
taken out of full window mode at once, so they show straight away (UX-29, UX-33).

---

## 4. Navigation model

```
            first run only
 ┌──────────────┐
 │ S-01 Welcome │──(Look for photos / Not now)──┐
 └──────────────┘                               ▼
                       ┌──────────────── Main window ─────────────────────┐
                       │ Side bar:  My photos | Albums… | Look for new     │
                       │   photos | N images left out | Folders | Settings │
                       │                                                   │
   Look for new photos ─► scan lock, same view ─► M-31                     │
   + Add a folder ─► folder picker ─► (D-07 / D-13) ─► scan lock, same view│
   Search (AI) ──► S-08 Search results ─(Back)─► where the user was        │
                       │                                                   │
   S-02 My photos (top level = "My photos")                                │
      └─ click tile ─► S-02 level 1 ─► … level n   (Up / path parts)       │
            └─ click photo ─► S-03 Photo view ─(Back)─► same level, same    │
                                   │                   scroll position      │
                                   ├─ Previous / Next (same set of photos)  │
                                   ├─ Show in full window ─► S-11 Full window│
                                   │    mode ─(Leave full window)─► S-03     │
                                   └─ Edit ─► S-09 Edit ─(Back)─► S-03       │
   Albums ─ click album ─► S-04 Album ─ click photo ─► S-03 (Back ─► S-04)  │
   Folders ─► S-06      Settings ─► S-07    N images left out ─► S-12       │
                       └───────────────────────────────────────────────────┘
```

### 4.1 "Up" and "Back" are different buttons with different words

- **Up** is used only **inside My photos**. **‹ Up to *parent*** always goes to the group one
  level above the one on screen, whichever way the user got there (by clicking tiles, by
  clicking a part of the path, or by coming back from an album via the side bar). "Up" is a
  word the user already knows from folders (requirements section 1.2). It is hidden at the top
  level.
- **Back** is used only in views the user *enters from somewhere else*, and always **returns to
  that place**, at the same scroll position. Its label names the place:
  - **Photo view**: "‹ Back to December" / "‹ Back to Holiday" (an album) / "‹ Back to search
    results".
  - **Search results**: "‹ Back to *where you were*" (for example "‹ Back to Pictures" or
    "‹ Back to Holiday").
  - **Edit**: "‹ Back to photo".
- Albums, Folders, Settings and Images left out have **neither**: they are reached from the
  side bar, which is always there.

### 4.2 Other rules

1. **The side bar is the top-level switch.** Clicking **My photos**, an album, the **Images
   left out** entry, **Folders** or **Settings** always works (outside a scan lock, while not
   editing, and with the selecting exceptions in 3.3). The current item is filled in. **Look for
   new photos** is the one side-bar button that goes nowhere: it starts a check over the screen
   the user is on (UX-18).
2. **My photos remembers where you were.** Going to an album, Folders, Settings or Images left
   out and then
   clicking **My photos** returns to the same group and scroll position.
3. **The path goes anywhere up.** Every part of the "where am I" path is a button. **My photos**
   at the start of the path is the top level.
4. **Changing Show by** goes to the top level of the new grouping. The choice is remembered
   between uses (REQ-SETTINGS-02).
5. **Search results are left** with **Back**, or by clicking something in the side bar. A new
   search replaces the results; Back still returns to where the user was before the first
   search.
6. **The photo view** is entered from any photo tile (in My photos, an album or search results)
   and is left with **Back**. **Previous** / **Next** step through the same set of photos the
   user opened it from, in the order shown (REQ-BROWSE-06):
   - inside a group: the group's own photos only, not those in its sub-groups;
   - **loose photos at the top level** ("Date not known", "Camera not known", "Place not
     known"): the loose photos only;
   - **"Model not known" photos inside a camera make**: those photos only;
   - an album: the album's photos; search results: the results.
   At the first photo **Previous** is greyed out; at the last, **Next** is greyed out.
   **Full window mode** (S-11, UX-29) is entered only from the photo view, with **Show in full
   window**, and left with **Leave full window**, Escape or the mouse's back button, always back
   to the photo view, showing the photo the user had reached. It steps through the same set.
7. **Edit** (Stretch) is entered only from the photo view. While editing, the **side bar is
   greyed out** with "Finish editing first". The only ways out are **‹ Back to photo**, Escape
   and the mouse's back button, and each one shows D-11 first if there are unsaved changes.
   Closing the window with unsaved changes shows D-11's "Close Photopher" variant (UX-25).
8. **During a scan lock nothing navigates** (3.4). After it, the user is exactly where they were,
   except where the exceptions in UX-18 apply.
9. **Keyboard and mouse extras** (never the only way):
   - Left/Right arrow = Previous/Next in the photo view (REQ-BROWSE-06). At the first or last
     photo the arrow that would step past it does nothing, with no notice.
   - In full window mode, Left/Right arrow = Previous/Next too; there, the arrow that would step
     past the first or last photo shows the notice M-23 (UX-29). The arrows are the only
     keyboard way to move between photos in full window mode (REQ-BROWSE-12).
   - Ctrl+C in the photo view = Copy (see UX-09 for a photo that can't be copied). It does
     nothing in full window mode.
   - **Escape**, checked in this order:
     1. a dialog is open: Escape closes it as its safe button does (**Cancel**, **Keep
        editing**, **OK**). The
        full window explanation D-14 counts as a dialog here: Escape = **OK**. The one
        exception is D-15 "Photopher has to close", which has no safe choice: Escape does
        nothing there, so Photopher is never closed by a stray key;
     2. else, while selecting: Escape is **Stop selecting** (M-17 offers Undo);
     3. else, in full window mode: **Leave full window** (the notice M-23, if showing, goes with
        it);
     4. else: Up (in My photos) or Back (photo view, search results, Edit). On screens with
        neither (an album, Folders, Settings, Images left out) Escape does nothing.
     *Reason:* Escape always "backs out of the innermost thing", which is the common habit; the
     one step that loses something (stopping selecting) can be undone.
   - **The mouse's back button** does the same as Escape, except while selecting, where it only
     moves (Up or Back) and never stops selecting. *Reason:* it is a "go back" button, and
     people press it to move around while picking photos.
   - **Long-click** on a photo starts selecting **with that photo already selected** (count
     1) (REQ-ALBUM-07). *Reason:* the user long-clicked it because they wanted it.
   - During a scan lock none of these do anything (3.4), except Escape in D-11 (= Keep
     editing).
10. **D-15 "Photopher has to close"** (UX-31) can appear over any screen, mode or lock. Its only
    way on is **Close Photopher**.

---

## 5. User flows

Each flow lists its steps, then its variations (empty states, errors, long-running work).

### UX-01: First run: welcome and choosing folders

1. The user opens Photopher for the first time. The **Welcome** screen (S-01) shows:
   - "Welcome to Photopher. Photopher shows you the photos that are already on your computer.
     It never moves, changes or deletes them."
   - "Where are your photos? We found these folders on your computer. Tick the ones you'd like
     Photopher to look in."
   - One large row per suggested folder that exists (Pictures, Desktop, Downloads, in that
     order), each with a big tick box, the folder's name ("Pictures"), which is also its name
     in Photopher, and its full place in small grey text (`C:\Users\Mum\Pictures`). The user
     types nothing: ticking a suggestion accepts it with that name (REQ-SCAN-33). There is no
     way to change names here; the user can change them later on the Folders screen (UX-32).
     **No box is ticked to begin with**: the user says yes to each suggestion by ticking it.
     Nothing else is ever suggested: no phone-backup folders, and not the OneDrive folder itself
     (REQ-SCAN-02). Pictures, Desktop and Downloads are suggested as usual even when they sit
     inside OneDrive, with their real place in the grey text.
   - **Choose a different folder…** opens the folder picker, then D-16 "Name this folder" (UX-04)
     with its main button reading **Add to the list**. The folder is then added to the list as a
     new, ticked row under the name given, because the user chose it. Here D-16 checks the name
     against every row in the list, ticked or not, so a later tick can't cause a clash.
   - The main button: **Look for photos in 2 folders** (the number follows the ticks). It is
     greyed out while nothing is ticked.
   - A smaller button: **Not now**.
2. The user ticks some folders and presses **Look for photos in 2 folders**.
3. The main window opens in **My photos**, shown by **Folder**, and the first scan starts
   (UX-02).

Variations:
- **None of the suggested folders exist.** The list is replaced by "Choose a folder where your
  photos are", with a large **Choose a folder…** button, and **Not now**.
- **A picked folder is the top of a drive** (for example `C:\`): D-07 appears, with its name box
  (UX-04). Its main button keeps its words; here it adds the drive to the list as a ticked
  row.
- **The user presses Not now.** The main window opens with the **no folders** empty state:
  "No photos yet. Tell Photopher which folder your photos are in." and a large **+ Add a
  folder** button. The welcome screen is not shown again. The first folder added later starts
  the first scan.
- **The user closes the window on the welcome screen.** Nothing is tracked. The welcome screen
  shows again next time.
- **After Photopher has had to start again** (UX-31 D5): the same screen, with M-33 at the top.

### UX-02: The first scan (please wait)

1. The busy sign appears at once; within a second the progress panel replaces it: "**Please
   wait: Photopher is looking for your photos.** Finding photos and making small previews of
   them. You can look around once this is finished." The bar shows "**1,250 of about
   8,000**".
2. Folder tiles appear in My photos as photos are found, with their mini-collages filling in.
3. All controls are greyed out (3.4).
4. When it finishes, the panel goes away and every control works. If anything was skipped, M-05
   appears (UX-20). If nothing was found, the **no photos found** empty state shows (below).
   Hidden folders and the computer's own system folders inside the chosen folders are skipped
   on purpose; they are not "skipped items" and are never mentioned in M-05 (REQ-SCAN-29).

Variations:
- **AI edition:** the panel's second line reads "Finding photos, making small previews and
  working out what is in them." Tagging is not a separate step the user sees (REQ-AI-02).
- **No photos found** in any tracked folder: "We didn't find any photos in your folders." plus
  "Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots." and
  **+ Add another folder**. If images were left out, a third line says "4 images were left out
  because they don't look like photos. You can check them." with **Check them**, which opens
  S-12 (UX-28). The side bar's count says the same.
- **The user closes the window during the scan.** The window closes, with no warning. Next
  start, the startup check (UX-03) carries on.
- **Very long scans** (for example a whole drive): the same panel. The number keeps going up so
  the user can see it is not stuck.
- **The scan is stopped by a problem in Photopher itself** (the disk is full, or something
  unexpected): the lock ends, the photos found so far stay, and M-25 or M-27 says what to do
  (UX-31).

### UX-03: Starting the app again (startup check)

1. The user opens Photopher. The main window opens on **My photos**, at the top level, shown by
   the grouping the user last chose.
2. The busy sign, then the panel: "**Please wait: Photopher is checking your folders for
   changes.** You can look around once this is finished."
3. New photos appear, deleted ones disappear, changed ones update, in every folder that can be
   reached. A photo that is put back unchanged in its old place (for example from the Recycle
   Bin) comes back in its albums, with nothing said about it. The side bar's left-out count is
   brought up to date too. No message says the check has finished (unlike M-31 after **Look
   for new photos**): the user didn't ask for it, and the panel going away shows it.
4. The panel goes away. Any skipped items: M-05. Any unreachable folders: banner M-08 (UX-19).
   If an apply-in-place was interrupted last time (Stretch): M-20 (UX-27). If Photopher stopped
   unexpectedly last time: M-28. If Photopher found its own information damaged and repaired
   it before the check: M-29 (UX-31). If more than one notice is due (for example M-05 and
   M-20), they are stacked in the order in 3.5, each with its own OK. The Folders screen's
   lines about files stored only online (M-34) are brought up to date.

Variations:
- **Photopher is already open** and the user opens it again (for example from the Start menu):
  no second window opens. The window that is already open comes to the front, exactly as it
  was (including a scan lock or full window mode), with no message. If it was minimised, it is
  shown again. *Reason:* one window, one set of photos; a message would only interrupt.
- **Photopher's own information can't be repaired:** if only the settings were damaged, they
  go back to first-use settings with no message and the check runs as usual; if its
  information about the photos was damaged, it starts again as on first use (UX-31 D5).

### UX-04: Add a folder (at any time)

1. From a browsing view, the selection bar, or the Folders screen, the user presses **+ Add a
   folder** (or **+ Add a folder** on an empty state).
2. The computer's own folder picker opens. The user picks a folder and confirms.
3. **D-16 "Name this folder"** opens (REQ-SCAN-33):
   > **Name this folder**
   > What would you like to call this folder in Photopher?
   > [ Holidays ] ← name box, filled in with the folder's own name, already selected
   > `C:\Users\Mum\Pictures\Holidays` (small grey text)
   > This is only the name Photopher shows. The folder on your computer keeps its own name. You
   > can change it later.
   > [**Cancel**] [**Add folder**]
   - **Name rules**, checked as the user types, with the reason on a line under the box (M-30),
     the same pattern as album names (M-21):
     - **Empty**, or only spaces: **Add folder** is greyed out; the line says "Type a name for
       this folder to carry on." in plain (not warning) text.
     - **Already used** by another folder in Photopher, ignoring capitals and spaces at the
       start and end ("Holidays" and " holidays " are the same): **Add folder** is greyed out;
       "You already have a folder called *Photos* in Photopher. Please type a different name."
       If the filled-in name is already used, this shows as soon as the dialog opens.
     - **40 letters**: the box takes no more (a longer pasted name is cut to 40), and the line
       says "A name can't be longer than 40 letters." in plain (not warning) text, because
       **Add folder** still works. A folder whose
       own name is longer than 40 letters is filled in with its first 40.
     - **Stretch:** the name of the copies group, "Photopher copies": greyed out, with "*Photopher
       copies* is the name Photopher uses for the copies you make. Please type a different name."
     - Spaces at the start and end are dropped without comment.
   - **Cancel** (or Escape) tracks nothing.
   - **Enter** presses **Add folder** when it is not greyed out.
4. A scan lock starts **on the same screen** (3.4): "**Please wait: Photopher is looking for
   photos in *Holidays*.**" (the name just given). If the user is at the top of My photos shown
   by Folder, the new folder's tile appears, under its name, and fills in. On the Folders
   screen, the new row appears and its photo count goes up.
5. When finished, the user is still on the same screen. M-19 says "Finished looking in
   *Holidays*. 340 photos found." with **Show them**, which goes to My photos, shown by Folder,
   at that folder's group. **Show them switches Show by to Folder on purpose**: the new folder
   is only a group when showing by Folder. The switch is visible in the Show by buttons and is
   remembered like any other Show by choice (REQ-SETTINGS-02), because the user chose to go
   there.

Variations:
- **The folder holds no photos, only left-out images:** M-19 says "Finished looking in
  *Downloads*. No photos were found, but 4 images were left out because they don't look like
  photos." with **Check them** (opens S-12, UX-10) and **OK**. The folder has no tile in My
  photos (it holds no photos), but it is on the Folders screen with "0 photos".
- **The folder holds nothing Photopher can show** (no photos and no left-out images): M-19 says
  "Finished looking in *Empty folder*. No photos or images were found in it." with **OK** only.
  The folder stays in the Folders list, so photos added to it later appear the next time
  Photopher looks (when it starts, or when the user presses **Look for new photos**).
- **The folder holds photos and left-out images:** M-19 counts only the photos ("340 photos
  found."). The side bar's left-out count goes up; the images are in S-12.
- **While selecting:** works the same; the selection is kept through the lock
  (REQ-SCAN-26). **Show them** keeps selecting, like any other move.
- **The user cancels the picker.** Nothing happens.
- **The folder is the top of a drive** (for example `C:\` or `E:\`): instead of D-16, D-07
  opens. It warns **and** asks for the name, in one dialog, so the user has one step, not two:
  > **This is a whole drive**
  > You picked a whole drive. Looking through a whole drive can take a long time, sometimes
  > hours, and may find a lot of images.
  > What would you like to call this drive in Photopher?
  > [ Holiday SSD ] ← filled in with the drive's own name
  > `E:\` (small grey text)
  > Photopher skips hidden folders and the computer's own system folders, such as the Recycle
  > Bin. Nothing on the drive will be moved, changed or deleted. (smaller text)
  > [**Cancel**] [**Yes, look through the whole drive**]
  - The box is filled in with the drive's own name (its label, as the computer's file browser
    shows it). The drive letter is never filled in.
  - **The drive has no name of its own:** the box starts empty, with a pale example inside it,
    "For example: Holiday photos drive", which goes as soon as the user types. The line under
    the box says "Type a name for this drive to carry on." and the main button is greyed out
    until there is a name.
  - The same name rules and reason line as D-16 (M-30), including when the drive's own name is
    already used by another folder in Photopher.
  - Cancel tracks nothing. Once tracked, the drive's hidden and system folders are skipped like
    any others (REQ-SCAN-24, 29).
  - The warning does not name the drive: until the user has named it, it has no name in
    Photopher, and its place (`E:\`) is shown only as small grey text, as everywhere.
- **The folder is already in the list:** D-13 "This folder is already one of the folders
  Photopher looks in, as *Holiday snaps*. There is nothing more to do." (its name in Photopher),
  with its place in small grey text, and **OK**. No naming and no lock.
- **The same place, but on a different drive** from a folder already in the list (REQ-SCAN-01,
  23). For example, *Holiday snaps* is `D:\Photos` on the USB drive "Foo", which is unplugged,
  and the user plugs in another drive, "Bar", which also shows up as `D:` and has a *Photos*
  folder, and picks it:
  - It is a **new, separate folder**, not "already in the list" (no D-13). D-16 opens as usual,
    filled in with "Photos", with one extra line under the place: "Photopher already looks in a
    folder at this place on another drive: *Holiday snaps*, which can't be reached right now.
    This one will be a separate folder, with its own name." *Reason:* the two look the same in the
    file browser, so the user needs to know why Photopher isn't saying "already added".
  - The usual name rules apply, so the two folders always have different names.
  - On the Folders screen, both rows show `D:\Photos` in the grey text, so each adds its drive's
    own name: "`D:\Photos` · on the drive *Foo*" and "`D:\Photos` · on the drive *Bar*".
    If the two drives have the **same name** (for example both are the computer's default "USB
    Drive") or no name of their own, nothing is added: the drive letter is the same for both, so
    it wouldn't help either. The rows are then told apart by their names in Photopher, which
    always differ, and by which one can be reached. (The drive's own name appears only here, in
    small grey text; the folder is always called by its name in Photopher.)
  - Whichever drive is plugged in, that folder can be reached and the other shows M-08 as
    usual. Plugging one in starts the plug-in check for its folder only (UX-19).
  - The same holds for the top of a drive (D-07 gets the same extra line).
- **The folder is inside a hidden or system folder of a folder already in the list** (for
  example `Pictures\Private\Wedding`, where *Private* is hidden): Photopher doesn't look inside
  *Private* when it looks through *Pictures*, so this folder's photos are not yet in Photopher.
  It is added like any new folder, with the normal M-19 ("Finished looking in *Wedding*. 85
  photos found." with **Show them**), and it becomes a **top-level group of its own**, under
  its name in Photopher (REQ-SCAN-27, 29, REQ-GROUP-04). Hidden and system folders inside it are
  skipped as usual.
- **The folder is inside a folder already in the list** (Pictures\Holidays when Pictures is
  there, and not inside a hidden or system folder of it): it is named in D-16 like any other, and added to the Folders list under that name. **This is a scan lock like any added folder**
  (REQ-SCAN-26), normally short, so often only the busy sign shows. The groups do not change.
  M-19 instead says: "*Holidays* has been added. Its photos were already in Photopher, inside
  *Pictures*." with **OK** only (REQ-SCAN-12, 27). Both are names in Photopher. In the groups,
  Holidays still appears under its real folder name, inside Pictures.
- **The folder holds folders already in the list:** they stay in the list. The new folder
  becomes the top-level group (combined with a chain of single folders below it, if it holds
  only such a chain: UX-06).
- **The folder holds hidden folders or the computer's own system folders:** they and everything
  inside them are skipped, without any message (REQ-SCAN-29). They never become groups, are not
  counted, and are not listed as left out or as skipped items.
- **The user picks a hidden or system folder itself:** it is looked in as usual, because the
  user chose it. Hidden and system folders *inside* it are still skipped (REQ-SCAN-29).
- **The folder holds files or folders stored only online** (for example Pictures inside
  OneDrive): such files are never opened, and such folders never looked inside; none of them
  is shown, counted or listed anywhere, and M-19 doesn't mention them. The folder's row on the
  Folders screen gets the line M-34, "Some or all of its photos are kept only online, so
  Photopher can't show them." (REQ-SCAN-30).
- **The picked folder is itself kept only online:** it is named and added as usual (D-16), but
  Photopher doesn't look inside it, so M-19 says the usual "Finished looking in *Name*. No
  photos were found." and it has no tile in My photos. Its Folders row shows only its name, its
  place and the M-34 line: no photo count and no "can't be reached". If it later comes onto the
  computer, the next check finds its photos and the line goes (REQ-SCAN-30).
- **During a scan lock:** **+ Add a folder** is greyed out (REQ-SCAN-03, 26). If the folder
  picker was already open when a lock started, D-16 (or D-07, D-13) opens for the chosen folder
  once the lock ends (3.4). If D-16 or D-07 is open when a lock starts, it is frozen with the
  typed name kept (3.4).
- **The folder can't be opened** (no permission), or some files in it can't be read: the scan
  carries on and finishes; M-05 tells the user (UX-20), stacked below M-19 (3.5).
- **Photopher can't save the new folder, or the scan is stopped** by the disk being full or by
  something unexpected: M-26, M-25 or M-27 (UX-31). A folder that was saved stays in the list;
  closing and reopening Photopher finishes looking in it.

### UX-05: Stop using a folder

1. The user opens **Folders** in the side bar.
2. Next to *Downloads*, the user presses **Stop using this folder**.
3. D-08 asks: "**Stop using *Downloads*?** Its photos will no longer be shown in Photopher.
   Nothing on your computer will be moved, changed or deleted." (The folder's name in
   Photopher.) Buttons: **Cancel**, **Stop using this folder**.
   - If any photos that would disappear are in albums, the dialog adds, in a yellow box:
     "**37 of its photos are in your albums** (*Holiday*, *Family*). They will be taken out of
     those albums for good. If you add this folder again later, they won't go back in."
     The count is only photos the user can see in Photopher, including ones that can't be
     reached right now; the albums listed are those they are in.
   - If the user has said any of the folder's images are photos, or are not photos (in Images
     left out, S-12), a second yellow box: "Photopher will also forget which of its images you said are
     photos or not photos."
   - With neither, the dialog has only its first lines.
   *Reason:* both boxes say what the user loses that they made themselves; nothing else is lost
   that the user could notice (REQ-SCAN-21).
4. The user confirms. The folder leaves the list, its photos disappear (unless they are inside
   another folder in the list), and M-16 is shown. Photopher forgets everything about the
   folder. If the user adds it again later, it is like adding it for the first time: it is named
   again (D-16), its photos are in no albums, and every image is judged afresh. Its left-out
   images leave S-12 and the side bar's count goes down.

Variations:
- **Cancel:** nothing changes.
- **A folder inside it is also in the list** (Pictures and Pictures\Holidays, stopping
  Pictures): the dialog adds: "Photos in *Holidays* will stay, because you also chose that
  folder." Holidays becomes a top-level group, under its name in Photopher (combined with a
  chain of single folders below it, if it holds only such a chain: UX-06).
- **The folder is inside another folder in the list** (stopping Holidays while Pictures is
  there): D-08's nested variant: "**Stop using *Holidays*?** Its photos will still be shown,
  because *Holidays* is inside *Pictures*, which Photopher also looks in. Nothing in My photos
  or your albums will change, and nothing on your computer will be changed." Buttons:
  **Cancel**, **Stop using this folder**. No album or forgetting box, because no photo
  disappears and nothing about its photos is forgotten (REQ-SCAN-12, 21, 27).
- **A folder inside a hidden or system folder of another one** (*Wedding* in
  `Pictures\Private\Wedding`): it is its own top-level group, so the nested variant doesn't
  apply. Stopping *Wedding* uses the normal D-08 (its photos go), and stopping *Pictures* doesn't
  mention *Wedding*, whose photos are not affected.
- **The folder can't be reached right now** (UX-19): the user can still stop using it. D-08's
  first line becomes "*Holiday snaps* can't be reached right now, but you can still stop using
  it. Its photos will no longer be shown in Photopher. Nothing on your computer will be moved,
  changed or deleted." The boxes follow the same rules; its faded photos in albums are counted.
- **Photopher copies** (Stretch) is shown in the list as "Always included" with no button
  (REQ-SHARE-05, REQ-SCAN-21).
- **During a scan lock or while selecting:** the screen's buttons are greyed out, or the screen
  can't be reached (3.3).

### UX-06: Browse into groups and back up

1. In My photos, shown by Folder, the user sees tiles A to Z, each named by the folder's name
   in Photopher: *Desktop*, *Holiday snaps* (the user's name for `D:\Photos`), *Phone backup ›
   DCIM › Camera*, *Photopher copies* (Stretch), *Pictures*. (*Downloads* is also a folder
   Photopher looks in, but it holds no photos, so it has no tile.)
2. The user clicks *Pictures*. The path reads "My photos › Pictures". The content shows the
   sub-folder tiles (*Christmas 2019*, *Holidays*, *Scans › Family*), then "Photos in this
   folder". *Pictures* also holds *WhatsApp › Sent*, but every image in it was left out, so it
   has no tile (see "A folder with only left-out images" below).
3. The user clicks *Holidays*, then a photo, then **‹ Back to Holidays**: they are in
   *Holidays* at the same scroll position.
4. **‹ Up to Pictures** goes up one level. **My photos** in the path goes straight to the top.

Variations:
- **Combined chain:** *Scans* holds no photos of its own and only one folder with photos in it,
  *Family*. Clicking *Scans › Family* goes straight into *Family*. The path shows "My photos ›
  Pictures › Scans › Family" with "Scans › Family" as one button. **Up** from there goes to
  *Pictures*. Left-out images in *Scans* make no difference: it is skipped all the same
  (REQ-GROUP-05).
- **Combined chain at the top level** (REQ-GROUP-04, 05, 11): the user also chose the folder
  *Phone backup*, which holds nothing but *DCIM*, which holds nothing but *Camera*, and kept
  the filled-in name "Phone backup". The top level shows one tile, *Phone backup › DCIM ›
  Camera*, in its A to Z place by its full name (under P). The first part is the name in
  Photopher; *DCIM* and *Camera* are the real folder names. Had the user named it "Old phone",
  the tile would read *Old phone › DCIM › Camera*. Clicking it goes straight into *Camera*; the
  path shows "My photos › Phone backup › DCIM › Camera" with the chain as one button, and **Up**
  goes to the top level. Hover shows the real place of *Camera*. The Folders screen lists the
  folder the user chose by its name in Photopher, *Phone backup*. M-19's **Show them** for
  *Phone backup* goes to this combined group. If photos are
  later added directly to *Phone backup* or *DCIM*, the chain splits by itself and the tiles
  follow the folders again.
- **Hidden folders and the computer's own system folders** are never shown as groups, and
  photos in them never appear (REQ-SCAN-29).
- **The user changes a folder's name** (UX-32): its top-level tile, its place in the A to Z
  order and the first part of the path change at once. Nothing else changes.
- **A folder with only left-out images** (REQ-GROUP-04's example): in *Pictures › WhatsApp ›
  Sent*, only *Sent* holds images, and all of them were left out. Neither *WhatsApp* nor *Sent*
  has a tile. Its images are listed in Images left out under "Pictures › WhatsApp › Sent"
  (UX-10). The same at the top level: a folder the user chose that holds no photos (for
  example *Downloads*, with only left-out images) has no tile, but is on the Folders screen.
- **A chosen folder inside a hidden or system folder of another** (*Wedding* in
  `Pictures\Private\Wedding`): its own top-level tile, *Wedding*, in its A to Z place; the path
  inside it starts "My photos › Wedding". Inside *Pictures* there is no *Private* tile (hidden
  folders are skipped). Changing its name (UX-32) changes its tile, like any top-level folder.
- **A group with only sub-groups:** no "Photos in…" heading is shown.

### UX-07: Change what photos are shown by

1. In My photos, the user presses **Date taken** in **Show by**.
2. The content goes to the top level: one tile per year, newest first, then the heading
   "**Date not known**" with its reason and the undated photos.
3. Clicking *2019* shows month tiles (*December*, *November*, …), newest first. The path reads
   "My photos › 2019". Clicking *December* shows its photos. The path reads
   "My photos › 2019 › December".

Variations:
- **Camera:** make tiles A to Z (*Apple*, *Canon*), then "Camera not known". Inside *Canon*:
  model tiles, then "Model not known" photos. Inside a model: its photos.
- **Country** (Should): country tiles A to Z, then "Place not known". Inside a country: photos
  only.
- **No photo has the detail** (for example no photo has a place saved): no tiles, only the
  "Place not known" heading and all the photos. No extra message is needed because the heading
  explains it.
- **While selecting:** the selection is kept.
- **Next start:** the same Show by choice is used.

### UX-08: Look at a photo large

1. The user clicks a photo tile. The photo view (S-03) fills the content area: the photo as large
   as fits, the whole photo, the right way up. "As large as fits" always leaves room for the row
   of buttons under the photo (step 4), so that row is in view without scrolling, however short
   the window (the same rule as the narrow layout below). *Reason:* the main actions must never
   be scrolled out of sight.
2. Next to it, the **details panel** (always shown) lists: **Date taken** "Wednesday 25
   December 2019, 10:41" (or "Not known"), **Folder** "Pictures › Christmas 2019" with the full
   place in small text (real folder names from the chosen folder down, never the folder's name
   in Photopher: REQ-SCAN-33 says a photo's details use real names), **Camera** "Canon EOS 450D" (or "Not known"), **File name**
   "IMG_1234.JPG".
3. Large **‹ Previous** and **Next ›** buttons sit at the left and right edges, stepping through
   the set described in 4.2 rule 6.
4. A row of buttons under the photo: **Copy picture**, **Add to album…**, **Edit** (Stretch).
   When opened from an album, also **Take out of this album**. Last in the row, set a little
   apart from the others, **Show in full window** (UX-29). It is in every variant below
   (unavailable, damaged, video, loading, album) and in the narrow layout. *Reason:* that row is
   always in view; last, so no other button moves; apart, because it changes the view rather
   than acting on the photo. When buttons are greyed out, the reason line (M-24) sits on its own
   line under the row, not beside the buttons, so it can come and go without shifting the
   buttons or the photo.
5. **‹ Back to December** (named after the group, album or search the photo was opened from)
   returns to where the user was. Next to it, "photo 2 of 212" shows where the user is in that
   set.

Variations:
- **Unavailable photo:** in place of the photo, a grey box with M-09. **Previous** / **Next**,
  the details and **Add to album…** still work. **Copy picture** and **Edit** are greyed out,
  and the reason line under the button row (M-24) says "Can't reach this photo right now."
- **Damaged file:** a grey box with M-10. **Copy picture** and **Edit** are greyed out, and the
  reason line under the button row (M-24) says "Can't show this photo. The file may be
  damaged." This happens only when the photo's preview was made during the scan but the full photo can't be
  read now (for example the file was damaged after it was found). A file that can't be read at
  all during a scan never becomes a photo tile: it is skipped and listed in D-10 (UX-20).
- **Video** (Stretch): the picture area becomes a video player with a large **Play** / **Pause**
  button. The copy button reads **Copy video** and puts the video file itself on the clipboard
  (UX-09). **Edit** is not shown for videos.
- **The photo is still loading:** a grey box with "Loading…".
- **Another program changed the photo since Photopher last looked** (the file is still there):
  the photo view shows the file as it is now, with nothing said. Its preview, its details and
  whether it is still the same photo (REQ-SCAN-31) are brought up to date at the next check
  (UX-03, UX-18, UX-19).
- **The photo's file has gone since Photopher last looked:** see UX-33.

**Narrow window.** In a narrow window the normal layout leaves
the photo very small, because the side bar, the details panel (always shown, T-02) and the tall
Previous and Next buttons take most of the width. So the photo view has a second layout
(`06-photo-view.html#narrow`):

- **When:** the app uses it by itself whenever the photo would otherwise be narrower than about
  half the content area, and goes back to the normal layout when the window is made wider. There
  is no button or setting for it. The exact width is for the visual design.
- **Top bar:** unchanged and always in view: **‹ Back to …**, the path and "photo N of M".
- **Photo:** directly under the top bar, as wide as the content area, so it is as large as the
  width allows. Its height is limited so that the whole photo **and the row of buttons under it**
  fit in the window below the top bar: when the photo view opens, the buttons are always in view
  without scrolling, however short the window. The photo area
  stays the same size from one photo to the next, so the buttons below it don't move as the user
  steps through.
- **Under the photo:** first the same row of buttons as in the normal layout (**Copy picture** /
  **Copy video**, **Add to album…**, **Take out of this album** when opened from an album,
  **Edit**, **Show in full window**) and its reason line (M-24) when needed, then one row with, left to right, **‹ Previous**, the details panel and **Next ›**.
  Previous and Next become ordinary-height buttons at the two ends of that row.
- **Scrolling:** everything under the top bar (photo, buttons, Previous / details / Next) scrolls
  together when the window is too short to show it all. The photo view opens scrolled to the top,
  with the photo and its button row in view; only the Previous / details / Next row may need
  scrolling to.
  **Previous** and **Next** keep the scroll position, so the user can keep clicking the same
  button.
- **Unchanged:** every button, word, greyed-out rule and variation above (unavailable, damaged,
  video, loading), and the keyboard: Left/Right arrows, Ctrl+C, Escape and the mouse's back
  button work exactly as in the normal layout.

**Arrow keys.** Left and right arrow keys step to the previous and next photo, in both layouts.
At the first photo the left arrow does nothing; at the last, the right arrow does nothing. No
notice is shown here: the greyed-out **Previous** or **Next** already says so (REQ-BROWSE-06).
The notice M-23 is for full window mode only.

### UX-09: Copy a photo to paste somewhere

1. In the photo view, the user presses **Copy picture** (or **Copy video**, Stretch).
2. M-01: "Copied. You can now paste it into an email or a document."
3. The user goes to their email and pastes.

Variations:
- **Video** (Stretch, with REQ-SCAN-15): the button reads **Copy video**. It puts the **video
  file itself** on the clipboard, not a picture, so pasting it into an email or chat sends the
  video (REQ-SHARE-01). The message reads: "Copied. You can now paste the video into an email or
  a chat."
- **Unavailable or damaged file:** the **Copy** button is greyed out, with the reason written
  on its own line under the button row (M-24): "Can't reach this photo right now." or "Can't
  show this photo. The file may be damaged." (for a video, "this video"). So pressing it is not possible and needs no message. **Ctrl+C** in that
  state shows M-11 ("This photo can't be copied right now." / "This video can't be copied right
  now." + the reason) and nothing is copied. *Reason:* a greyed button explains itself; a key
  press with no visible result needs a message.
- **The photo's file has gone since Photopher last looked:** nothing is copied; see UX-33.

### UX-10: Check the images that were left out

**The way in.** Near the bottom of the side bar, on every screen except full window mode, the
entry's label is the count itself: "**12 images left out**" (REQ-SCAN-20). So the user can see
that images were left out without going anywhere.
- One image: "**1 image left out**". None: "**No images left out**"; the entry is still there
  and still opens S-12.
- The count is the images still waiting to be checked: not those the user has said are photos
  or not photos. It changes at once when the user marks an image, and follows scans as they go.
- It is greyed out, still showing its count, during a scan lock (REQ-SCAN-26), while selecting
  (3.3) and while editing (4.2 rule 7). There is no hover text or right-click to it.

1. The user clicks "**12 images left out**". The side bar entry is filled in, and S-12 shows:
   - the heading "**Images left out**";
   - the line: "Photopher left these images out of My photos because they don't look like
     photos, for example icons, pictures saved from websites, or screenshots. If one of them is
     a photo, press **It's a photo** and it will be shown with your photos. If not, press **Not
     a photo** and Photopher won't list it here again.";
   - "12 images, in 3 folders";
   - on the left, the **list**; on the right, the **picture area**, which starts with "Press
     **Show** next to an image to see it here."
2. **The list, by folder** (REQ-SCAN-20). Each folder that directly holds left-out images has a
   heading: the name in Photopher of the chosen folder whose top-level group it belongs to
   (usually the outermost chosen folder; for *Wedding* inside a hidden folder of *Pictures*, it
   is *Wedding*: "**Wedding › Reception**"), then the real folder names below it, in the same
   style as the path: "**Pictures › WhatsApp › Sent**", with its
   full place in small grey text underneath (`C:\Users\Mum\Pictures\WhatsApp\Sent`). Images
   directly in a chosen folder are under its name alone ("**Downloads**"). Folders are in A to Z
   order of these headings; under each heading, the images are in A to Z order of file name.
   Each image is one row: its **file name**, **Show**, **It's a photo**, **Not a photo**. There
   are no previews in the list (REQ-SCAN-20: an image is shown only when asked for).
3. **Show** shows that image in the picture area, as large as fits, with its file name under it.
   Its row is marked as the one being shown. Pressing **Show** on another row replaces it. In a
   narrow window the picture area sits under the row being shown instead of beside the list.
4. **It's a photo**: the image becomes a photo straight away (REQ-SCAN-25). Its row changes to
   "Marked as a photo. It is now in My photos." with **Undo** on the row (M-04), and the side
   bar's count goes down by one at once. The photo appears in all its groups with a preview,
   made like any other (REQ-NFR-PERF-02). **There is no scan lock.** If its folder had no photos
   before, that folder now has a tile in My photos.
5. **Not a photo**: no "are you sure?" (REQ-SCAN-20). The row changes to "Marked as not a
   photo." with **Undo**, and the count goes down at once.
6. **Undo** on a row puts the image back exactly as it was before the mark: waiting to be
   checked, counted again, and (after **It's a photo**) out of My photos. Undo is there until
   the user leaves S-12. (The user can't put the new photo in an album without leaving S-12, so
   Undo never has to take it out of one.)
7. **A whole folder at once.** Each folder heading with at least one image still waiting has a
   button at its right: **None of these are photos**. Pressing it, with no "are you sure?" (like
   **Not a photo**):
   - marks every image in that folder that is still waiting as not a photo, at once, with no
     scan lock. It is exactly the same as pressing **Not a photo** on each of them. Images the
     user already marked in that folder keep their marks (and their own **Undo**), and images in
     its sub-folders are untouched: they are under their own headings;
   - each of those rows changes to "Marked as not a photo." without an **Undo** of its own;
   - the button is replaced by the line "4 images marked as not photos." ("1 image marked as
     not a photo." for one) with **Undo** on the heading (M-04);
   - the side bar's count and the count line go down by that number at once.
   **Undo** on the heading puts exactly those images back to waiting, counted again, and brings
   the button back. It is there until the user leaves S-12. *Reason:* one action, one Undo, in
   the place where the action was; per-row Undo on those rows could leave the heading's Undo
   meaning something different.
   When no image in the folder is still waiting (all marked one by one), the button is not
   shown; the heading stays.
8. **Leaving S-12** (by anything in the side bar) is the only way out. The rows the user marked
   are not listed next time. Rows the user didn't touch stay, still counted.

Variations:
- **No images left out:** the side bar says "**No images left out**". S-12 shows its heading and
  "There are no images waiting to be checked. When Photopher leaves out an image because it
  doesn't look like a photo, you'll find it here." (With the Stretch part, the button to show
  the images the user said are not photos is still offered, UX-11.)
- **The user marks the last image:** the list keeps its marked rows (with **Undo**) until the
  user leaves; the count line reads "No images left to check" and the side bar says "**No images
  left out**".
- **Screenshots** are in this list like other left-out images (REQ-SCAN-07).
- **The image can't be shown** (damaged): the picture area says "This image can't be shown. The
  file may be damaged." The buttons still work.
- **The image's folder can't be reached right now** (UX-19): the folder's heading adds "(can't
  be reached right now)". **Show** says in the picture area "This image can't be reached right
  now. It is in *Holiday snaps*, which can't be reached. If it's on a drive, plug that drive
  in." Both buttons still work; an image marked as a photo is shown faded with "Can't reach"
  until the folder is back, like any other photo there.
- **The image's file has gone since Photopher last looked** (found when the user presses
  **Show**): the row goes, the count goes down, and the picture area says "*icon.png* has been
  removed or moved by another program since Photopher last looked, so it is no longer listed."
  No lock, and no other image is checked (the same rule as for photos, UX-33).
- **A long list** (for example after adding a whole drive): one list to scroll, with the folder
  headings as signposts. A folder full of program pictures can be dealt with in one press of
  **None of these are photos** (step 7).
- **Disk full** on **None of these are photos** or its **Undo**: nothing changes and M-26 says
  so (UX-31).
- **A scan lock while on S-12** (for example a plug-in check): the screen is greyed out like any
  other (3.4); rows with **Undo** keep it; new left-out images appear in their places; images
  no longer there drop out with nothing said.
- **Disk full** when marking: the mark is not made, the row stays as it was, and M-26 says so
  (UX-31).
- **The user stops using a folder** (UX-05): its images leave S-12 and the count.

### UX-11: See images I said are not photos (Stretch)

1. At the bottom of S-12, under the list, a button: **Show images you said are not photos (5)**.
   It is there whenever there are any, even when nothing is waiting to be checked.
2. Pressing it adds a second section under the first, with its own heading, "**Images you said
   are not photos**", and the line "Photopher doesn't count these or list them above. If one of
   them is a photo after all, press **It's a photo**." The button becomes **Hide images you said
   are not photos**. Each time S-12 is opened, this section starts hidden.
3. The images are listed by folder and file name exactly as in UX-10, with the same headings,
   but each row has only **Show** and **It's a photo**, and the headings have no **None of
   these are photos**. **Show** uses the same, single picture area as the first list: there is
   one picture area on S-12, whichever list the shown image is in. The section is set apart by its heading
   and by a grey background, so the two lists can't be confused (REQ-SCAN-28: "clearly told
   apart"; how they look is for the visual design).
4. **It's a photo** works exactly as in UX-10, with **Undo** on the row. Rows left alone stay
   as they are. These images are never in the side bar's count.
5. An image the user marks **Not a photo** in the first list while this section is showing
   moves to this section only next time S-12 is opened; until then it stays in its row with
   **Undo**.

### UX-12: Make an album

1. The user presses **New album** in the side bar.
2. D-02 asks: "**New album.** What would you like to call it?" with a text box and **Cancel**,
   **Make album**.
   - **Make album** is greyed out while the box is empty (or holds only spaces).
   - If the name is the same as an existing album's, **Make album** is greyed out and M-21 shows
     under the box: "You already have an album called *Holiday*."
3. The album appears in the side bar straight away, in its A to Z place, and the app opens it,
   showing the empty album state: "**This album is empty.** To add photos: go to My photos,
   press **Select**, click the photos you want, then press **Add to album…**. Or, while looking
   at one photo, press **Add to album…**."

### UX-13: Add one photo to an album

1. In the photo view, the user presses **Add to album…**.
2. D-01 lists every album A to Z as a large button (with a tick next to albums the photo is
   already in), plus **New album…** at the top and **Cancel**.
3. The user clicks *Holiday*. The dialog closes. M-02: "Added to *Holiday*." with **Undo**,
   which takes it out again.

Variations:
- **No albums yet:** D-01 says "You don't have any albums yet." with **New album…**, which opens
  D-02. After naming, the photo goes straight into the new album.
- **Already in that album:** the album shows a tick and "Already in this album" and can't be
  clicked.

### UX-14: Select several photos from different places and add them to an album

1. In any browsing view, the user presses **Select** (or long-clicks a photo, which starts
   selecting with that photo already selected: "1 photo selected").
2. The selection bar replaces the top bar: "**Selecting photos** · 0 photos selected ·
   **Add to album…** (greyed out) · **Stop selecting** · **+ Add a folder**". Show by moves to
   the path row. Folders, Settings and New album in the side bar grey out (3.3).
3. The user clicks photos. Each gets a tick and a thick border. The count goes up. Clicking a
   ticked photo unticks it.
4. The user clicks **‹ Up to 2019**, goes into *July*, and clicks more photos. The count keeps
   all of them. They can also go into an album or search results and keep selecting.
5. The user presses **Add to album…**. D-01 opens: "Add **12 photos** to which album?"
6. The user picks *Holiday*. Selecting stops. M-02: "Added 12 photos to
   *Holiday*." with **Undo** (3.3 rule 6).

Variations:
- **Stop selecting** (or Escape) with photos selected: selecting stops and M-17 appears with **Undo**, which
  brings the same selection back.
- **Some of the photos are already in the album:** they are not added twice. M-02 says "Added 9
  photos to *Holiday*. 3 were already in it." **Undo** takes out only the 9.
- **New album for the selection:** **New album…** in D-01, then D-02; the photos go straight into
  the new album.
- **A scan lock starts while selecting:** the selection bar stays but is greyed out. After the
  lock the selection is unchanged, except photos that were removed (M-07).
- **Only "Add to album…" is offered** for a selection (REQ-ALBUM-08).

### UX-15: Look inside an album, and take a photo out

1. The user clicks *Holiday* in the side bar. S-04 shows "Album: *Holiday*" with "24 photos",
   **Select**, **Rename album**, **Delete album**, and the photos, newest taken first.
2. The user clicks a photo. The photo view opens. **Previous** / **Next** step through the
   album's photos only. The back button reads "‹ Back to Holiday".
3. The user presses **Take out of this album**. The view moves to the next photo in the album
   (or the previous one if it was the last, or back to the album if it was the only one). M-03
   with **Undo**.

Photos are taken out of an album **one at a time**, from the photo view. There is no "take out"
for a selection, because adding to an album is the only action for a selection (REQ-ALBUM-08,
requirements section 4).

Variations:
- **Empty album:** the empty album state (UX-12), with "0 photos".
- **Unavailable photos** stay in the album, faded with "Can't reach".
- **Photos deleted from the computer** simply disappear from the album, with nothing said
  about them. If such a photo is put back unchanged in the same place (for example from the
  Recycle Bin), it shows in the album again, also with nothing said (REQ-SCAN-32, REQ-ALBUM-06).
  The heading's count counts only what is shown.
- **A photo replaced by a different file** with the same name in the same place (REQ-SCAN-31):
  the old photo disappears from the album; the new file is a new photo, in no album.

### UX-16: Rename an album

1. In the album, **Rename album** opens D-03 with the current name in a text box.
2. **Cancel** or **Rename**. The same name rules as D-02 apply (not empty, not the same as
   another album; M-21). The new name shows in the side bar (in its new A to Z place), the album
   heading and the "Add to album" list.

### UX-17: Delete an album

1. In the album, **Delete album** opens D-04: "**Delete the album *Holiday*?** The 24 photos in
   it will **not** be deleted. They stay on your computer and in My photos. Only the album goes."
   Buttons: **Cancel**, **Delete album**.
2. On **Delete album**, the album leaves the side bar, the user is taken to My photos (to where
   they last were), and M-15 is shown.

### UX-18: Look for new photos (photos changed while Photopher is open)

Photopher does not notice by itself when another program adds, changes or deletes photos while
it is open (REQ-SCAN-09). It takes such changes in only when it starts (UX-03), when a folder
can be reached again (UX-19), and when the user asks, as here. Two places tell the user so:
the Folders screen's top line (S-06) and the empty state "We didn't find any photos" (UX-28).

1. While Photopher is open, the user copies 500 photos from their phone into *Pictures*. Nothing
   changes on screen.
2. The user presses **Look for new photos** in the side bar. It is there on every screen except
   full window mode, and works whenever the user can browse, including while selecting (3.3).
   There is no "are you sure?": it changes nothing the user made, and it shows its progress.
3. A scan lock starts **over whatever screen the user is on** (3.4). The busy sign appears at
   once; after about a second the panel replaces it: "**Please wait: Photopher is looking for
   new photos.** Checking your folders for photos that were added, changed or deleted. You can
   look around once this is finished." with "**1,250 of about 8,000**" (section 6).
4. Photopher checks **every folder in the list that can be reached**, fully, as the startup
   check does. Folders that can't be reached right now are left as they are (still faded,
   UX-19). The screen stays as it is (including a photo open large and a selection) and updates
   as photos are found: new ones appear, deleted ones disappear, changed ones update. The side
   bar's left-out count follows.
5. When it finishes, the user is exactly where they were, with the same photo open and the same
   selection, and M-31 says what was found: "Finished looking for new photos. 500 new photos
   found." There is no **Show them** button: new photos can be in any group, and the user knows
   where they put them.

Variations:
- **Nothing has changed:** the lock is usually short (often only the busy sign shows), and M-31
  says "Finished looking for new photos. No new photos were found." *Reason:* the user asked,
  so they get an answer, even when it is "nothing" (T-20).
- **Photos were only deleted or changed, none added:** M-31 says "No new photos were found."
  The deleted photos have simply gone, with nothing said about them (REQ-SCAN-32). A photo
  changed so much that it counts as a different photo (REQ-SCAN-31) is a new photo, and is
  counted.
- **A photo came back** (for example restored from the Recycle Bin): it reappears in its groups
  and albums, but it isn't new, so it is not counted. If nothing else changed, M-31 says "No new
  photos were found.", which is true; the photo itself is visible again where it was.
- **Some new images were left out:** M-31 adds "8 images were left out because they don't look
  like photos." and the side bar's count goes up.
- **Some folders can't be reached:** M-31 adds "*Holiday snaps* can't be reached right now, so
  Photopher couldn't look in it." The banner M-08 is there as usual.
- **No folder can be reached:** the lock is very short; M-31 says only "Photopher couldn't look
  for new photos, because none of your folders can be reached right now. If they're on a drive,
  plug it in."
- **No folders in the list:** **Look for new photos** is greyed out, with the small line "Add a
  folder first" under it. The empty states offer **+ Add a folder** (UX-28).
- **During a scan lock, or while editing:** greyed out like the rest of the side bar (3.4, 4.2
  rule 7).
- **The check is stopped** by the disk being full or by something unexpected: M-25 or M-27 as for
  any lock (UX-31). No M-31.
- **Time:** like the startup check, it is meant to take under 5 minutes for a library with few
  changes (REQ-NFR-PERF-03); the panel shows how far it has got.
- **Changes Photopher makes itself** (Stretch: applying an edit, saving a copy) are taken in
  straight away, without the user pressing anything, under the heading "**Please wait:
  Photopher is saving your changes.**" (UX-26, UX-27).

Exceptions after a lock that takes in changes (this one, the startup check, the plug-in check in
UX-19, or saving an edit):
- **The photo open large was removed** (deleted, moved away, or replaced by a different file
  in the same place; REQ-SCAN-26, 31): the user is taken back to **where the photo was opened
  from**, which is where its Back button would have gone: its group in My photos, the album
  (the photo is no longer shown there either), or the search results (it has dropped out of
  them). A different file that took its place is a new photo: it is not opened instead.
  M-06 is shown (with "Your unsaved changes to it are gone." if it was being edited).
  *Reason:* for the user, "the group the photo was in" (REQ-SCAN-26) is the set they opened
  it from.
- **Several things at once** (for example M-06, M-07 and M-18 together): the notices are
  stacked in the order given in 3.5, each with its own OK.
- **Selected photos were removed** (or replaced by a different file): they leave the selection
  and M-07 is shown. A different file in their place is not selected.
- **A photo comes back unchanged** to its old place (for example restored from the Recycle Bin):
  it is shown again in its groups and albums, with nothing said, and is not selected again even
  if it was selected before it went (REQ-SCAN-26, 32).
- **A changed photo:** if another program changed a photo but its date taken and camera are
  unchanged (for example it was turned), it is the same photo, updated in place: still open,
  still selected, still in its albums. If the date taken or camera changed, it counts as
  replaced (above). (REQ-SCAN-31.)
- **The group the user was in no longer exists** (for example all photos in a month were
  deleted): the user is taken up to the nearest level that still exists, and M-18 is shown.
  The same applies to the group a removed open photo belonged to.
- **An unsaved edit** (Stretch) survives the lock unchanged, unless the photo being edited was
  removed (above). (**Look for new photos** can't be pressed while editing, but a plug-in check
  can start then.)

### UX-19: A folder can't be reached (drive unplugged, or folder gone)

1. The user unplugs a USB drive holding *D:\Photos*, named *Holiday snaps* in Photopher.
2. Its photos stay where they were in groups and albums, faded, each with "Can't reach".
3. Banner M-08 appears at the top of My photos and the Folders screen: "*Holiday snaps* can't be
   reached right now. Its photos are shown faded. If it's on a drive, plug that drive in." It
   always uses the folder's name in Photopher, never a place or drive letter (REQ-SCAN-23, 33).
4. In the Folders screen, the folder's row says "**Can't be reached right now**" in bold.
5. Opening one of its photos shows M-09 in place of the photo (UX-08). **Copy picture** is
   greyed out with "Can't reach this photo right now." on the line under the button row (M-24);
   Ctrl+C shows M-11 (UX-09).
6. **The plug-in check.** When the user plugs the drive back in (or the folder can be reached
   again for any other reason), Photopher checks that folder by itself, as a scan lock, with no
   question (REQ-SCAN-23, 26):
   - The busy sign appears over whatever screen the user is on, then the panel: "**Please wait:
     Photopher is checking *Holiday snaps*.** It can be reached again. You can look around once
     this is finished." It is a lock like any other (3.4): the user stays where they are, in
     full window mode too; open dialogs are frozen; the selection and any unsaved edit are kept.
     It starts by itself, without the user pressing anything, because noticing that a folder
     can be reached again is not watching it for changes (REQ-SCAN-23).
   - As the check goes, the folder's photos stop being faded and anything changed on the drive
     while it was away is taken in: new photos appear, deleted ones go, changed ones update.
   - An open photo from that folder that was showing M-09 now shows the photo, if it is still
     there.
   - When the check ends, the banner goes (or loses that folder's line, if others still can't
     be reached), the Folders row shows its new count, and albums are as before, apart from
     photos that were deleted or replaced while the drive was away. No message says the check
     has finished: the banner going away shows it. The usual after-lock notices apply (M-05,
     M-06, M-07, M-18; UX-18). Left-out images in the folder are counted and listed again in
     S-12 as the check finds them.
   - Several drives plugged in at once: one lock; the heading names the first and then says
     "and 1 other folder" ("and 2 other folders").

Variations:
- **A different drive is plugged in where the folder's drive was** (for example the USB stick
  "Foo" was `E:` yesterday and the drive "Bar" is `E:` today): the folder **stays** "can't be
  reached", exactly as if its drive were unplugged. No check runs for it, nothing from the other
  drive is shown as its photos, and nothing about its photos is forgotten. M-08 uses its usual
  words; it doesn't say a different drive is there (REQ-SCAN-23). The user may add the folder
  at that place on the other drive as a separate folder (UX-04, "The same place, but on a
  different drive"). If the folder's own drive later comes back under a different letter, it
  may still show as "can't be reached"; the user can add it again and stop using the old one
  (UX-04, UX-05).
- **The folder was deleted or renamed, not unplugged:** this is treated the same way
  (REQ-SCAN-10, REQ-SCAN-23): it stays "can't be reached", with the same words. On the Folders
  screen, M-08 always adds "If you no longer have it, you can stop using it below.", whatever
  the reason, and the user can press **Stop using this folder** (UX-05), which works while the
  folder can't be reached.
- **The app starts while the drive is unplugged:** same as above, after the startup check.
- **The drive is plugged in while Photopher is closed:** the startup check covers it (UX-03).
- **The drive stays plugged in and the user copies photos onto it** while Photopher is open:
  the same as for any folder (UX-18). Nothing changes on screen until the user presses **Look
  for new photos**, the drive is next plugged in, or Photopher next starts (REQ-SCAN-09).

### UX-20: Some files or folders could not be read

1. A scan finishes having skipped a damaged file and a folder it was not allowed to open.
2. M-05: "Finished. Some files or folders could not be read, so they are not shown." **See
   which**, **OK**.
3. **See which** opens D-10, "**Some items were skipped**". Each row shows the **file or folder
   name** in normal text, **where it is** in small grey text underneath, and the reason. "Where
   it is" starts with the folder's name in Photopher, then the real folder names below it, as in
   the "where am I" path (REQ-SCAN-33):
   - **scan-01.jpg** · "in Pictures › Old" · "This file seems to be damaged."
   - **Private** · "in Pictures" · "Photopher isn't allowed to open this folder."
   - and at the end: "Nothing has been changed. If you fix these, Photopher will find them next
     time it checks your folders."
4. The same **See which** link stays on the Folders screen, as "Some items were skipped the
   last time Photopher checked your folders", until a check finds nothing to skip.

Not listed here: hidden folders and the computer's own system folders, which are skipped on
purpose (REQ-SCAN-29), and the hidden working file Photopher may briefly keep while changing an
original (UX-27). Problems in Photopher itself, rather than in the user's files, are UX-31.

**Rule for damaged files:** a file that can't be read when it is scanned is **skipped** (not
shown, listed here). A photo whose preview was made but whose full picture can't be read later
stays as a tile and shows M-10 when opened (UX-08, UX-21).

### UX-21: A photo can't be opened or copied

Covered in UX-08 and UX-09: a photo that was found but can't be read now shows M-10 in the photo
view; its Copy button is greyed out with the reason on the line under the button row (M-24),
and Ctrl+C shows M-11. The app
does not crash and the rest of the app keeps working
(REQ-SCAN-11). A photo whose file is no longer there at all is a different case: UX-33.

### UX-23: Larger text and high contrast

1. In Settings, **Text size** has two large choices: **Normal** and **Larger**. The change takes effect straight away across the whole app.
2. **High contrast** is an **Off** / **On** choice, also immediate.
3. Both are remembered. Both are greyed out during a scan lock.

**Following the computer's own settings** (REQ-NFR-USE-11). Text size and High contrast are
handled separately; nothing that happens to one changes the other.

- **First start.** If the computer's high-contrast setting is on, Photopher opens (including
  the Welcome screen) in high contrast, and Settings shows **High contrast: On**. If the
  computer is set to show text larger than its standard size, Photopher opens with larger text
  and Settings shows **Text size: Larger**. Otherwise each starts **Off** / **Normal**.
- **While Photopher is open.** If the user changes the matching setting on the computer, the
  app changes to follow it straight away, wherever the user is, with no restart and no
  message. If Settings is open, the chosen button changes with it. This also happens during a
  scan lock, though the Settings controls are greyed out then: it is not a user action, and it
  changes only how things look. No message, because the user made the change on the computer
  themselves, so it is not a surprise.
- **Between runs.** If the computer's setting changed while Photopher was closed, the app
  follows the new setting when it next opens.
- **The user's own choice wins.** Once the user has pressed a different choice for Text size
  (or for High contrast) in Settings, that choice stays as set, including after closing and
  reopening Photopher, and later changes on the computer no longer affect it. The other choice
  carries on following the computer until the user changes that one too.
- **What Settings says.** Under each heading, one short line: "This starts the same as your
  computer's own setting. If you change it here, Photopher keeps your choice." It is shown
  only where the computer has the matching setting. Where it has none, the choice starts
  **Off** / **Normal** and only the user's choice applies. *Reason:* the line explains why a
  choice may already be on, and why later changes on the computer stop affecting it.
- There is no button to go back to following the computer. *Reason:* REQ-NFR-USE-11 says the
  user's own choice stays; a reset would add to the requirement and add a control.

### UX-24: Search for photos by what is in them (AI edition, Stretch)

1. The user types "cat" in the search box and presses **Search** (or Enter).
2. The content shows S-08: "**Photos of "cat"**" with the number found, best matches first,
   **Select**, and **‹ Back to *where the user was***.
3. Only photos that are a **good match** are shown (a fixed level, the same for every search).
4. Clicking a result opens the photo view, with **Previous** / **Next** stepping through the
   results.
5. The user can select results and add them to an album (UX-14).

Variations:
- **Nothing is a good match:** "No photos found for "unicorn". Try a different word, like
  "dog" or "beach"." (REQ-AI-04).
- **Empty search box:** **Search** is greyed out.
- **Photopher without AI:** there is no search box at all.

### UX-25: Edit a photo: rotate and crop (Stretch)

1. In the photo view (photos only, not videos), the user presses **Edit**. S-09 shows the photo
   with a row of large buttons: **Turn left**, **Turn right**, **Crop**, **Undo changes**, and on
   the right **Save as a copy** and, for kinds of file where it is safe, **Change the
   original…**. A line says "Your original photo is not changed unless you press **Change the
   original**." The side bar is greyed out with "Finish editing first".
2. **Turn left** / **Turn right** turn the photo a quarter turn straight away.
3. **Crop** shows a frame with corner handles on the photo, and **Use this crop** / **Cancel
   crop**. The user drags the corners, then presses **Use this crop**.
4. **Undo changes** puts the photo back exactly as it is on the computer.
5. **Leaving Edit.** **‹ Back to photo**, Escape and the mouse's back button are the only ways
   out (the side bar is greyed out). With unsaved changes, each of them shows D-11: "**Leave
   without saving?** Your changes to this photo will be lost. Your original photo has not been
   changed." **Keep editing**, **Leave and lose changes**. Without changes, they just go back to
   the photo view.
6. **Closing the window with unsaved changes** shows D-11's variant: "**Close Photopher without
   saving?** Your changes to this photo will be lost. Your original photo has not been
   changed." **Keep editing**, **Close and lose changes** (REQ-EDIT-03: unsaved changes don't
   need to survive closing, but the user is warned first). This dialog also appears if the
   window is closed during a scan lock; with D-15 (UX-31), it is one of only two dialogs
   allowed during a lock (3.4).

### UX-26: Save an edited copy (Stretch)

1. In Edit, the user presses **Save as a copy**.
2. The lock runs ("Please wait: Photopher is saving your changes."), usually briefly.
3. M-12 explains where the copy is and that it is in the same albums as the original. The copy
   is in the top-level group **Photopher copies** when shown by Folder. The user goes back to
   the photo view of the original, with no changes pending.

Variation:
- **The copy can't be saved because the disk is full:** no copy is made, the user stays in
  Edit with their changes, and M-26 says "Photopher couldn't save the copy because the disk
  *C:* is full. Your changes are still here, so you can try again once you have freed up some
  space." (UX-31).

### UX-27: Change the original (Stretch)

1. In Edit, the user presses **Change the original…**. This button **is not shown at all** for
   kinds of file where changing the original can't be done safely; then only **Save as a copy**
   is offered (REQ-EDIT-05).
2. D-12: "**Change your original photo?** This will change the photo file *IMG_1234.JPG* on your
   computer, in *Pictures › Christmas 2019*. This can't be undone in Photopher. If you'd rather
   keep the original as it is, press Cancel and choose **Save as a copy**." Buttons: **Cancel**,
   **Change my original**. The folder is given by its real folder names, as in the photo's
   details (UX-08).
3. The lock runs ("Please wait: Photopher is saving your changes."). Then the photo view shows
   the photo as it now is, with M-13.

Variations:
- **Writing fails** (for example the disk is full): the original is left exactly as it was, M-14
  says so with a plain reason where one is known, and the user stays in Edit with their changes,
  so they can try again or **Save as a copy**.
- **The app is closed while the original is being changed** (closing is allowed during a lock):
  the original stays exactly as it was (REQ-NFR-SAFE-03). On the next start, after the startup
  check, M-20 tells the user: "Last time, Photopher was closed while it was changing
  *IMG_1234.JPG*. Your original photo has been left exactly as it was. The changes you made were
  not saved." (REQ-EDIT-05: the user is told in plain words.) If Photopher stopped
  unexpectedly rather than being closed, M-28 is shown as well, above M-20 (3.5).

**The hidden working file.** While the original is being changed, Photopher may keep one hidden
working file in the photo's own folder, so the change is all or nothing (REQ-EDIT-05). The
user is never told about it and never sees it in Photopher: it is not a photo, not a left-out
image, not a skipped item (D-10), and it doesn't start a lock of its own. It
is gone when the change finishes or fails, or, if Photopher was closed part-way, after the next
start. D-12 does not mention it. *Reason:* it is not something the user can see or act on, and
it never outlives the action.

### UX-28: Empty states (catalogue)

| Where | When | What the user sees |
|---|---|---|
| My photos | No folders chosen | "No photos yet. Tell Photopher which folder your photos are in." **+ Add a folder** |
| My photos | Folders chosen, nothing found | "We didn't find any photos in your folders." "Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots." "If you add photos to your folders while Photopher is open, press **Look for new photos**." **+ Add another folder** |
| My photos | Folders chosen, no photos, but images left out | As above, plus "4 images were left out because they don't look like photos. You can check them." with **Check them** (opens S-12) |
| Images left out (S-12) | Nothing waiting to be checked | "There are no images waiting to be checked. When Photopher leaves out an image because it doesn't look like a photo, you'll find it here." The side bar says "No images left out". |
| Side bar | No albums | "No albums yet." under **New album** |
| Album | Empty | "This album is empty." plus how to add photos; heading says "0 photos" |
| Search | No good matches | "No photos found for "…"." plus a hint |
| Folders | No folders chosen | "Photopher isn't looking in any folders yet." **+ Add a folder** |
| Add to album dialog | No albums | "You don't have any albums yet." **New album…** |

### UX-29: Look at photos in full window mode

1. In the photo view (UX-08), the user presses **Show in full window**, the last button in the
   row under the photo.
2. **Full window mode** (S-11) fills the app's window: the photo as large as the window allows,
   the whole photo, the right way up, on a plain background. The window keeps its size and its
   own frame, and the computer's taskbar stays visible. The side bar, top bar, details panel,
   buttons and message bar are hidden. **Leave full window** is at the top right, and stays
   there all the time, whatever the pointer does. It is in words, with no "×", and never says
   "Close". *Reason:* the window's own close button is just above it, so "Close" or "×" there
   could make the user think they are closing Photopher, or make them do so.
3. **The explanation** (D-14) appears in the middle, over the photo, unless the user chose
   "don't show again" before:

   > **Full window**
   > The photo now fills the window. Everything else is hidden until you leave.
   > - **To see the next photo**, press the right arrow key (→) on your keyboard. **For the one
   >   before**, press the left arrow key (←). Or move the mouse to the right or left edge of
   >   the window and click **Next** or **Previous**.
   > - **To leave**, click **Leave full window** at the top right, or press the Esc key.
   >
   > [**Don't show this again**] [**OK**]

   Two buttons, not a tick box plus **OK**: each button says what it does, and there is no tick
   that could be quietly lost by closing the explanation another way.

   - **OK** closes it. It appears again the next time the user enters full window mode, but not
     while they move between photos in this visit.
   - **Don't show this again** closes it and it no longer appears when entering full window
     mode, including after Photopher is closed and reopened, until the user undoes it in
     Settings (UX-30).
   - **Escape** (or the mouse's back button) closes it as **OK** does.
   - **The left or right arrow key** closes it as **OK** does, **and steps** (step 4). The
     explanation tells the user to try the arrows, so trying them works at once.
   - **Clicking a slid-in Previous or Next** closes it as **OK** does, and steps.
   - **Leave full window** leaves straight away; the explanation counts as closed with **OK**.
   - Clicking anywhere else, or pressing any other key, does nothing to it, so it is not lost
     before it has been read.
4. **Moving between photos.** The right arrow key shows the next photo and the left arrow key
   the previous one, in the same order and within the same group, album or search results as
   in the photo view (4.2 rule 6). The user stays in full window mode.
5. **Previous and Next at the edges.** When the pointer moves to the strip along the **left**
   edge of the window, **‹ Previous** slides in there; at the **right** edge, **Next ›** slides
   in. Only the control on the side the pointer is near appears. When the pointer moves back
   towards the middle (or out of the window), it slides away. Clicking it steps, as the arrow
   keys do. The pointer itself is never hidden. How the controls look and move is for the
   visual design.
6. **At the first or last photo.**
   - Pressing the **left arrow at the first photo** shows the notice M-23 "This is the first
     photo." with **OK**, near the bottom middle of the window. Pressing the **right arrow at
     the last photo** shows "This is the last photo." The photo does not change. If the set has
     only one photo, either arrow shows "This is the only photo here."
   - The notice goes away when the user presses **OK**, presses any other key, or clicks
     anywhere. It never fades on a timer (T-04, T-15).
   - **The key or click that dismisses it also does its normal job:** the other arrow steps;
     clicking **Leave full window** leaves; Escape leaves. Clicking **OK** or the photo only
     dismisses it. *Reason:* the notice is a passing remark, not a dialog, so one press gives one
     result; needing two presses would feel broken.
   - **Pressing (or holding) the same arrow again** keeps the notice showing. It is not "another
     key": the user is still trying to go past the end.
   - The slid-in controls follow the photo view: at the first photo **‹ Previous** is greyed
     out, at the last **Next ›** is greyed out (both, for a set of one). Clicking a greyed-out
     control does nothing and shows no notice (any click still dismisses a notice already
     showing).
7. **Leaving.** **Leave full window**, Escape or the mouse's back button returns to the normal
   photo view, showing **the photo the user had reached** (with its "photo N of M"), not
   necessarily the one they started on. **‹ Back to …** then returns to the group, album or
   search results as usual.

Variations:
- **Unavailable or damaged photo:** in place of the photo, the same grey box and words as in the
  photo view (M-09 or M-10). Stepping, the edge controls and leaving all work as usual.
- **The photo is still loading:** a grey box with "Loading…".
- **Video (Stretch, with REQ-SCAN-15):** shown in the same way, filling the window. The only
  extra is one large **Play** / **Pause** button at the bottom middle (REQ-BROWSE-08). The
  explanation's words are the same ("photo" covers videos, section 7).
- **Other keys and shortcuts** (for example Ctrl+C) do nothing in full window mode, except that
  any key other than the same arrow dismisses the notice.
- **Narrow window or resizing:** full window mode is the same at any window size; if the window
  is resized, the photo is refitted. Leaving returns to whichever photo view layout fits
  (UX-08).
- **Edits not yet saved (Stretch):** **Show in full window** is in the photo view only, not in
  Edit (S-09). Unsaved changes only exist in Edit, which asks before it is left (D-11), so full
  window mode always shows the photo as it is on the computer.
- **Closing the window** in full window mode closes Photopher as usual. Next time Photopher
  opens normally (UX-03), not in full window mode.
- **A scan lock starts** (in full window mode this can only be a plug-in check, UX-19, because
  the side bar with **Look for new photos** is hidden): the user **stays in full window mode**,
  on the same photo (3.4).
  - The busy sign appears at once in the middle of the window; after about a second the
    progress panel replaces it at the top of the window, left of **Leave full window**, so it
    never covers it.
  - **Leave full window** stays visible but is greyed out, like every control in a lock. The
    arrow keys, Escape and the mouse's back button do nothing, and Previous and Next don't slide
    in.
  - If the explanation is showing, it is frozen, greyed out, like any open dialog (3.4), and
    works again after the lock. A notice that was showing goes away.
  - When the lock ends, the user is still in full window mode on the same photo, and stepping
    follows the set as it now is. Notices due from the lock (for example M-05) wait and appear
    in the message bar when the user leaves full window mode (3.5).
  - **If the lock removed the photo being shown**, the user is taken out of full window mode,
    straight back to where the photo was opened from (its group, album or search results), with
    M-06, exactly as in UX-18. If that group no longer exists either, UX-18's M-18 rule applies.
  - REQ-BROWSE-10 allows the busy sign and panel in full window mode. *Reason for staying:*
    the user didn't start the lock (it starts when a drive is plugged in); being thrown out of
    full window mode by it would be a surprise.
- **Stepping to a photo whose file has gone** since Photopher last looked: the user is taken
  out of full window mode at once, back to where the photo view was opened from, and M-32
  shows straight away (UX-33).

### UX-30: Have the full window explanation shown again

1. Some time after choosing **Don't show this again** (UX-29), the user opens **Settings**.
2. The **Full window** section says: "You chose not to see the explanation when you use full
   window." with the button **Show the explanation again**.
3. The user presses it. The button is replaced by the line "Done. The explanation will be shown
   the next time you use full window." No dialog, no message bar.
4. The next time, and every time after, that the user enters full window mode, the explanation
   appears (UX-29 step 3), until they choose **Don't show this again** once more. The choice is
   remembered after closing and reopening Photopher (REQ-SETTINGS-02).

Variations:
- **The user never chose "don't show again"** (or has already undone it): the section shows
  only "Photopher shows a short explanation each time you use full window." with no button.
- **During a scan lock:** the button is greyed out like every setting (3.4).
- **While selecting or editing:** Settings can't be opened (3.3, 4.2 rule 7).

### UX-31: When Photopher itself goes wrong

These are problems in Photopher, not in the user's files (damaged photos and folders Photopher
may not open are UX-20). For each one the user is told, in plain words, what happened and what
they can do (REQ-NFR-REL-01); no original is ever affected, and the messages say so where it
would otherwise be a worry (section 7, style rules). No codes and no
technical detail are ever shown, nothing about the problem is sent anywhere (REQ-NFR-OFF-01),
and there is no "report a problem" button. Everything uses existing patterns: notices in the
message bar, which stay until **OK** and stack in the order in 3.5, the action message M-26,
and one ordinary dialog, D-15. There is no new screen.

**Naming the disk.** In M-25 and M-26, *C:* stands for the disk where Photopher keeps its own
information (for **Save as a copy**, the disk the copies go to). It is named as the computer's
own file browser names it: on Windows, its letter ("*C:*"). Likewise "the Recycle Bin" (here and
in D-07) is the Windows name; elsewhere the computer's own name for it is used.

**A. The disk is full**

1. **During a scan lock** (any kind): the lock stops (3.4). The photos found so far stay shown,
   and everything else works. M-25 says so, with the same words for every kind of lock (first
   scan, startup check, folder added, looking for new photos, plug-in check, edit saved
   (Stretch)): "Photopher had to stop looking through your folders because the disk *C:* is
   full. Some photos may be missing or out of date until it can finish. Free up some space on
   *C:*, for example by emptying the Recycle Bin, then close Photopher and open it again." The
   startup check then finishes the work.
2. **When the user does something that has to be saved** (make, rename or delete an album; add
   to or take out of an album, including **Undo**; mark an image as a photo or not a photo in
   S-12, or a whole folder with **None of these are photos**, including **Undo**; change a setting; add a folder or stop using one; **Don't show this again**): the change is **not
   made**, and the screen shows things as they were before. Any dialog the action came from
   closes as it normally would. M-26 says "Photopher couldn't save your change because the disk
   *C:* is full, so nothing was changed. Free up some space on *C:*, for example by emptying the
   Recycle Bin, then try again." For **Save as a copy** (Stretch), see UX-26. (Changing an
   original that fails for lack of space is M-14, UX-27: that is the photo's own disk.)
3. **When Photopher can't save something it does by itself, outside a lock** (for example the
   preview of an image just marked as a photo, or its usual safety copy of its information
   when it starts): M-25's "no work stopped" wording: "The disk *C:* is full, so Photopher
   can't save changes such as new albums. Free up some space on *C:*, for example by emptying
   the Recycle Bin."
4. **Only one disk-full notice at a time.** While M-25 is showing, it is not added again. Once
   the user has pressed **OK**, it is shown again only the next time something can't be saved.
   Photopher does not watch for space coming back and does not try again by itself; the user
   tries again, or closes and reopens Photopher.

**B. Something unexpected stops a scan**

1. The lock stops (3.4). The photos found so far stay shown, and everything else works.
2. M-27 says: "Photopher had to stop looking through your folders because something went
   wrong. Some photos may be missing or out of date. Close Photopher and open it again to
   finish. Nothing on your computer was changed." The same words for every kind of lock.
3. On the next start, the startup check (UX-03) does the work again.
4. If the cause was a full disk, M-25 is shown instead, never both.

**C. Something unexpected stops Photopher**

1. **Where Photopher can still say so**, D-15 opens over whatever is on screen, including a
   scan lock, full window mode and any open dialog:
   > **Photopher has to close**
   > Something went wrong inside Photopher, and it needs to close. Your photos on your computer
   > have not been affected. Open Photopher again to carry on. It will check your folders as
   > usual when it opens.
   >
   > [**Close Photopher**]

   - While editing with unsaved changes (Stretch), it adds: "Your unsaved changes to
     *IMG_1234.JPG* will be lost." (D-11 can't be offered here.)
   - **Close Photopher** is the only button. The window's own close button does the same.
     Escape and the mouse's back button do nothing (4.2 rule 9).
   - This also covers Photopher finding its own information damaged while it is open: it closes
     this way, and repairs the information when it next starts (D).
2. **Where it can't** (Photopher simply disappears), nothing is shown at the time.
3. **Either way, on the next start**, Photopher opens as usual (UX-03), and after the startup
   check M-28 says: "Last time you used it, Photopher had to close because something went wrong
   inside it. Your photos on your computer have not been affected. Anything you did just before
   it closed may not have been saved, so you may want to check it. You can carry on as normal."
   If it had to repair its information as well, M-29 is shown **instead of** M-28 (it covers
   both). If it was changing an original at the time (Stretch), M-20 is shown too, below M-28.
4. Closing Photopher in the normal way, including during a lock, is not "unexpected": no M-28.

**D. Photopher's own information is damaged (found when it starts)**

1. Photopher opens as usual. It repairs its information by itself, with no question and no
   extra screen (REQ-NFR-REL-02). Any wait is covered by the usual startup busy sign and panel,
   under the usual heading.
2. The startup check runs as normal (UX-03), using the repaired information. Show by, folders,
   albums and settings are as they were at the start of the last use of Photopher.
3. After the check, M-29: "Photopher found a problem with its own information about your
   photos, and has repaired it. Some changes you made the last time you used Photopher may have
   been lost, for example a new album, photos added to an album, a folder you added or a setting
   you changed. Your photos on your computer have not been affected. If something is missing,
   you can do it again."
4. Photopher does not list exactly what was lost. *Reason:* it can't reliably know, and a
   partial list would mislead.
5. **No usable copy to repair from** (for example the copy is damaged too). Only the damaged
   part is reset (REQ-NFR-REL-02):
   - **Only the settings are damaged:** they go back to how they were on first use (Show by
     Folder, Text size and High contrast following the computer, the full window explanation
     shown again), **with no message**. Folders, their names in Photopher, albums and the
     user's choices about images are kept, and Photopher starts as usual (UX-03). No M-29 or
     M-33.
   - **Photopher's information about the photos is damaged** (folders, their names, albums,
     choices about images), with or without the settings: Photopher **starts again as if it
     were new**, as below. This is the only case for M-33.

   Starting again:
   - It opens on the **Welcome** screen (S-01, UX-01), exactly as on first use, with the
     suggested folders, none ticked. At the top, above "Welcome to Photopher", sits the box M-33:
     > **Photopher had to start again.**
     > Photopher found a problem with its own information about your photos and couldn't repair
     > it, so it has had to start again, as if it were new. Your photos on your computer are
     > safe: nothing has been moved, changed or deleted. Please choose your folders again below.
     > Your albums, and the names you gave your folders, couldn't be kept.
   - The box has no button of its own: the user carries on with the Welcome screen as usual
     (tick folders and **Look for photos in N folders**, **Choose a different folder…**, or
     **Not now**), and the box goes with the Welcome screen. If the user closes the window
     without choosing, the Welcome screen and the box show again next time.
   - Everything else starts as new: no albums, Show by Folder, the full window explanation shown
     again, Text size and High contrast following the computer (UX-23). The photos on the
     computer are untouched; Photopher finds them again when the user chooses the folders.
   - No M-28 or M-29 is shown as well: M-33 says everything.
   - *Reason:* the Welcome screen is the one place that already explains how to choose folders,
     so the message sits right where the user has to act, and there is nothing new to learn.

### UX-32: Change a folder's name

1. The user opens **Folders** in the side bar. Each row shows the folder's name in Photopher,
   with **Change name** beside **Stop using this folder**.
2. The user presses **Change name** next to *Holiday snaps*. D-17 opens:
   > **Change name**
   > What would you like to call this folder in Photopher?
   > [ Holiday snaps ] ← the current name, already selected
   > `D:\Photos` (small grey text)
   > This changes only the name Photopher shows. The folder on your computer keeps its own name.
   > [**Cancel**] [**Change name**]
3. The same name rules and reason line as D-16 apply (M-30), except that the folder's own
   current name doesn't count as "already used". Pressing **Change name** with the name
   unchanged, or changed only in capitals or end spaces, just saves it as typed and closes.
4. **Change name** closes the dialog. The new name shows straight away everywhere the folder's
   name is used: its row (in its new A to Z place), its top-level tile in My photos (in its new
   A to Z place), the first part of the path, the banner M-08, and later messages. No message,
   no scan lock (REQ-SCAN-33). *Reason:* the change is visible where the user is looking, as
   with renaming an album (UX-16).

Variations:
- **Cancel** or Escape: nothing changes.
- **The folder can't be reached right now:** its name can still be changed.
- **The folder is inside another folder in the list** (Holidays inside Pictures): its name
  changes on the Folders screen and in messages about it. In My photos it is still shown under
  its real folder name, inside Pictures, so nothing there changes.
- **Photopher copies** (Stretch) has no **Change name** button: its name is fixed.
- **During a scan lock:** **Change name** is greyed out like every button (REQ-SCAN-26). If D-17
  is open when a lock starts, it is frozen with the typed name kept (3.4).
- **While selecting:** the Folders screen can't be opened (3.3).
- **The disk is full:** the name doesn't change and M-26 says so (UX-31).

---

### UX-33: A photo's file has gone since Photopher last looked

Because Photopher doesn't watch folders while it is open (UX-18), a photo it shows may have been
deleted or moved by another program since it last looked. Photopher finds this out only when
the user does something that needs the photo's file: opening it large, stepping to it with
**Previous** / **Next** (or the arrow keys, also in full window mode), **Copy picture** /
**Copy video** (or Ctrl+C), **Edit**, or (Stretch) **Save as a copy** / **Change the
original**. (A file that is now stored only online counts as gone, and nothing says so:
REQ-SCAN-30.) Showing previews in the groups doesn't need the file, so nothing is checked
then.

1. In *Christmas 2019*, the user clicks the tile of *IMG_1234.jpg*, which another program
   deleted an hour ago.
2. Photopher finds the file is gone. Straight away, with **no scan lock** and without checking
   any other photo (REQ-SCAN-09):
   - the photo stops being shown everywhere (groups, albums, search results); it is remembered,
     with nothing said, in case it comes back (REQ-SCAN-32);
   - the user stays in (or, from the photo view, is taken back to) **where the photo was opened
     from**: the group, album or search results, as after a lock (UX-18);
   - M-32 says: "Photopher couldn't open *IMG_1234.jpg*, because it has been removed or moved by
     another program since Photopher last looked. It is no longer shown."
3. The tile is gone; the rest of the group is as it was.

Variations:
- **From the photo view, with Previous / Next or the arrow keys:** the photo view closes, the
  user is back in the set it was opened from, and M-32 says "Photopher couldn't show …".
  *Reason:* REQ-SCAN-26 returns the user to the group; skipping silently to the next photo would
  hide what happened.
- **In full window mode:** as above, and full window mode is left too (UX-29).
- **Copy picture or Ctrl+C:** nothing is copied; the user is taken back to the set; "Photopher
  couldn't copy …".
- **Edit:** Edit doesn't open; the user is taken back to the set; "Photopher couldn't edit …".
- **Save as a copy or Change the original** (Stretch), with unsaved changes: nothing is saved
  and nothing is written. The pending edit is dropped, the user is taken back to the set, and
  M-32 says "Photopher couldn't save your changes to *IMG_1234.jpg*, because it has been removed
  or moved by another program since Photopher last looked. It is no longer shown. Your unsaved
  changes to it are gone."
- **Opened from an album:** M-32 adds "It is no longer shown in your album *Holiday* either."
- **The photo was selected:** it leaves the selection and M-32 adds "It is no longer selected."
- **It was the last photo in its group:** the user is taken up to the nearest level that still
  exists, and M-18 is shown with M-32 (3.5 order).
- **The photo's whole folder can't be reached:** this is not a gone file. The photo stays,
  faded, with M-09 (UX-19).
- **The file is there but has changed:** it opens as it now is (UX-08); nothing is said.
- **During a scan lock** none of these actions can be taken, so this doesn't happen then.

## 6. Progress panel headings (scan lock kinds)

| Kind of lock | Heading | Second line |
|---|---|---|
| First scan | Please wait: Photopher is looking for your photos. | Finding photos and making small previews of them. You can look around once this is finished. |
| Startup check | Please wait: Photopher is checking your folders for changes. | You can look around once this is finished. |
| Folder added | Please wait: Photopher is looking for photos in *Holidays*. | You can look around once this is finished. |
| Looking for new photos (the user pressed **Look for new photos**) | Please wait: Photopher is looking for new photos. | Checking your folders for photos that were added, changed or deleted. You can look around once this is finished. |
| Folder can be reached again (drive plugged in) | Please wait: Photopher is checking *Holiday snaps*. (several: "… checking *Holiday snaps* and 1 other folder.") | It can be reached again. You can look around once this is finished. ("They can be reached again." for several) |
| Edit saved (Stretch) | Please wait: Photopher is saving your changes. | You can look around once this is finished. |

These are all the kinds of lock. Changes made by other programs while Photopher is open start
no lock of their own: Photopher doesn't notice them until one of the checks above (UX-18).

The panel always shows a number as well as the bar, written as "**1,250 of about 8,000**", so the
user can see it moving even when the bar moves slowly. ("About", because the total may still be
growing while folders are being looked through.)

Before the panel appears (the first second or so), only the busy sign shows: a small spinning
circle with the words "Please wait", in the middle of the content area.

---

## 7. Wording guide

| Use | Don't use | Notes |
|---|---|---|
| folder | directory, path, location (as a noun on its own) | |
| place on your computer / "in *C:\Users\Mum\Pictures*" | path, file path | Full places are shown in small grey text, never as the only label. A folder the user chose is always called by its name in Photopher; its place is only the small grey text under it (Folders rows, D-16, D-17, D-07, D-13) or the hover text. |
| photo | image file, asset, item, media | "Photo" also covers videos, except where "video" is clearer ("Copy video"). |
| image | | Only for things that are *not* (yet) counted as photos: "images left out". |
| left out | filtered, excluded, hidden | "12 images left out" (the side bar entry), "Images left out" (S-12's heading). The requirements' "left-out images review" is called **Images left out** on screen. |
| It's a photo / Not a photo | include / ignore / whitelist | Button labels in S-12. The requirement word "ignored" appears to the user as "images you said are not photos". |
| Look for new photos | refresh, rescan, sync, reload, update, check for changes | The side bar button (UX-18). "New" because that is what the user is usually hoping for; the panel's second line says it also checks for changed and deleted photos. |
| since Photopher last looked | since the last scan, stale, out of date, not found on disk | M-32 and UX-10 (a file that has gone). |
| preview | thumbnail, cache | "making small previews". |
| Show by | group by, sort by, view | "Show by: Folder / Date taken / Camera / Country". |
| Up to … | parent, go up a level | Inside My photos only. |
| Back to … | return, previous screen | Photo view, search results and Edit only. |
| group | category, bucket | Used sparingly; tiles mostly speak for themselves. |
| Date taken / Date not known | EXIF date, timestamp, metadata | |
| Camera / Camera not known / Model not known | make, EXIF camera | |
| Place not known | GPS, location data, geotag | Country grouping only. |
| saved in them ("the date isn't saved in these photos") | metadata, recorded in EXIF | |
| album | collection, playlist, tag | |
| Select / Stop selecting / selected | multi-select, mark | |
| Add to album… / Take out of this album | link, associate, remove | "Remove" is avoided because it sounds like deleting. |
| Copy picture / Copy video | copy to clipboard | Then "paste it into an email or a document". "Copy video" copies the video file itself. |
| Stop using this folder | track, untrack, watch, index | "Photopher looks in these folders." Photopher never says it "watches" folders: it doesn't. |
| Folders (side bar) | Tracked folders, Sources, Library | |
| can't be reached right now / Can't reach | unavailable, offline, missing | |
| kept only online | stored only online, cloud-only, online-only, placeholder, not downloaded | M-34, the one line on a Folders row. Said nowhere else. |
| start again (as if it were new) | reset, reinitialise, factory reset, new database | M-33. |
| the folder's name in Photopher / Name this folder / Change name | friendly name, alias, label, display name, nickname, rename | D-16, D-17, D-07. "Rename" is avoided: it could suggest the folder on the computer is renamed. The dialogs say the folder on the computer keeps its own name. |
| the drive's own name | volume label, label, drive letter | Only in the docs; on screen the name simply appears in the box. |
| can be reached again / checking *name* | remounted, reconnected, rescanning | Plug-in check heading. |
| removed, moved or replaced by another program | missing, orphaned, stale, deleted from the index, stored only online | M-06, M-07, M-18; "removed or moved" in M-32, where the file is simply not there. The user is never told that a photo is "missing", or that a particular photo is online: such photos simply aren't shown. |
| hidden folders and the computer's own system folders, such as the Recycle Bin | system directories, dot-folders, $RECYCLE.BIN, excluded paths | Folders screen line, D-07. |
| the disk *C:* is full / free up some space on *C:* | storage, volume, quota, out of space, write error | M-25, M-26, M-14. "Disk" is for space; "drive" is for something plugged in, or a whole drive (D-07). |
| Photopher's own information (about your photos) | database, data, app data, catalogue, index, settings file | M-29. |
| something went wrong (inside Photopher) | error, crash, exception, bug, failure, fault | M-27, M-28, D-15. |
| had to close / had to stop | crashed, terminated, quit unexpectedly, aborted | M-27, M-28, D-15. |
| repaired | restored from backup, recovered, corrupt, rolled back | M-29. "Backup" is not said to the user. |
| damaged | corrupt, invalid, unreadable | "This file seems to be damaged." |
| isn't allowed to open | permission denied, access denied | |
| Please wait: Photopher is looking for … | scanning, indexing, processing | "Look" and "check" are used instead of "scan". |
| Larger text / High contrast | accessibility, scaling, theme | |
| your computer's own setting | system setting, OS setting, accessibility setting | Settings line under Text size and High contrast. |
| Normal | Default | The normal text size. |
| Turn left / Turn right | rotate 90°, CCW/CW | Stretch. |
| Crop | trim, cut | Stretch. |
| Save as a copy / Change the original | export, apply in place, write back, overwrite | Stretch. |
| Photopher copies | copies folder, output folder | Stretch. Name of the top-level group. |
| Search | query, find by tag | AI edition. Tags are never named to the user. |
| JPEG, PNG | HEIC, WebP, RAW, CR2, codec | Other formats are "some other kinds of photo". |
| Undo | revert, roll back | |
| full window / Show in full window | full screen, fullscreen, immersive, slideshow, maximise | It fills the app's window, not the screen, so "full screen" would be wrong. |
| Leave full window | Close full window, Exit, ×, Escape | "Close" next to the window's own close button could be taken as closing Photopher. |
| right arrow key (→) / left arrow key (←) | cursor keys, arrow buttons | The explanation names the key and shows the arrow. |
| the Esc key | Escape, Esc button | As printed on most keyboards. |
| This is the first photo / This is the last photo | Start of list, End of collection, no more items | Notice M-23. |
| Can't show this photo. The file may be damaged. | corrupt, unreadable, error | Reason line M-24. |

Style rules:
- Sentences, not fragments, in messages. Say **what happened** and **what the user can do**.
- Name the thing: "Delete the album *Holiday*?", not "Delete this item?".
- Button labels say the action: **Delete album**, not **OK** / **Yes**.
- Numbers use separators: "8,000".
- Never blame the user, never show codes.
- When something goes wrong inside Photopher (it stops work, has to close or repairs itself),
  say that the user's photos on the computer are not affected or not changed (M-27, M-28, M-29,
  M-33, D-15). Disk-full messages instead say what was or wasn't saved (M-25, M-26).

---

## 8. Trade-offs (clarity over polish)

| ID | Choice | Polish given up | Why |
|---|---|---|---|
| T-01 | A permanent side bar with words ("My photos", album names, "Folders", "Settings") | More room for photos; a cleaner, photo-first look | The user always sees where they are and how to get to albums. Hidden menus and icon-only rails are easy to miss. |
| T-02 | The photo details panel is always shown beside the large photo, with no hide button | The photo could be a little larger; fewer controls on screen | One fewer mode and one fewer button. Details are part of "finding" (the date, the folder). |
| T-03 | Two differently named buttons, **Up to …** (inside My photos) and **Back to …** (photo view, search, Edit), each saying where it goes | A single, shorter, consistent "Back" | One word, one meaning: the user always knows what pressing it will do. |
| T-04 | Messages stay until the user presses OK or does something else; they never fade on a timer | A tidier screen; fewer clicks | A slow reader never misses a message or its Undo. |
| T-05 | Group tiles show a photo count ("124 photos"), and photos inside groups have a heading ("Photos in this folder") | A cleaner grid | Makes it clear what is a group and what is a photo, and that nothing is lost. |
| T-06 | Inside a folder, the full place on the computer is written in small text under the path, as well as on hover | Less text on screen | Hover is hard to discover. The requirement only asks for hover (REQ-GROUP-13); this adds a visible copy. |
| T-07 | Locks longer than a second show a large wordy panel, not just a small spinner | A calmer, less heavy look | The user must understand why nothing responds. |
| T-08 | Selecting turns the top bar into a dark bar saying "Selecting photos" (which still offers Search and + Add a folder), moves Show by to the path row, and greys out Folders, Settings and New album | A subtle in-place mode with everything available | Makes the mode impossible to miss, keeps the count always visible, and keeps adding a folder possible at any time (REQ-SCAN-03). |
| T-09 | Stopping using a folder always asks first, even when no photos are in albums | One extra click | It removes photos from view and the user could think photos were deleted. The dialog says nothing on the computer changes. |
| T-10 | "Show by" is four always-visible buttons, not a drop-down | Compact top bar | All choices are visible; a drop-down hides them. |
| T-11 | Large buttons with words everywhere, icons only next to words | Visual elegance, density | Required by the principles; recorded so the owner sees the cost in space. |
| T-12 | Every lock, however short, greys out the window and shows a busy sign at once; the panel follows after about a second | A completely seamless feel for one-photo changes | Required by REQ-NFR-USE-06. The busy sign is small, so short locks don't flash a large panel. |
| T-13 | The side bar is greyed out while editing ("Finish editing first") | Free movement while editing | Fewer ways to leave Edit means fewer places to lose unsaved changes; every remaining way out asks first. |
| T-14 | In full window mode, **Leave full window** is always on screen, in words | A completely clean, photo-only screen | Required (REQ-BROWSE-10); recorded so the owner sees the cost. The way out is never hidden. |
| T-15 | The first/last notice has an **OK** button and never fades on a timer | A lighter notice that vanishes by itself | Same rule as every message (T-04); a slow reader still sees it, and OK shows how to get rid of it. |
| T-16 | After a full disk or an unexpected problem stops a scan, the notice tells the user to close and reopen Photopher; there is no **Try again** button (UX-31) | A one-click retry | No new control and no new kind of lock to learn; the startup check the user already knows does the work. |
| T-18 | The whole-drive warning and naming the drive are one dialog (D-07), and the folder's place is shown in small grey text in every naming dialog | Two simpler, single-purpose dialogs | One step instead of two for an uncommon action, and the user can see which folder or drive they are naming. |
| T-19 | The side bar carries two extra entries at all times, **Look for new photos** and the left-out count ("12 images left out"), and the Folders screen and the "nothing found" empty state each carry a line saying Photopher only checks when it starts or when asked | A shorter, calmer side bar with navigation only; less text | Photos copied in while Photopher is open don't appear by themselves; without a visible button and a line saying so, that would look like a fault. The count lets the user find out about left-out images without going anywhere (REQ-SCAN-20). |
| T-20 | **Look for new photos** always ends with a message (M-31), even "No new photos were found." | Silence when there is nothing to say | The user asked a question and waited; without an answer they can't tell whether it worked. |

---

## 9. Requirement coverage

Every requirement in `docs/01-requirements.md`, with the flows and screens that satisfy it.
Requirements the requirements list as retired have no row. "Not user-facing" means the requirement has no screen or flow of its own; its effect is
covered elsewhere or it is about the build, code or tests.

| Requirement | Flows | Screens / dialogs |
|---|---|---|
| REQ-SCAN-01 (including naming each folder; the list says when a folder holds files kept only online; the same place on a different drive is a separate folder) | UX-01, UX-04 (including "The same place, but on a different drive") | S-01, S-06 (M-34 line; drive's own name when two places match), D-16 (extra line), D-07, D-13, M-19 |
| REQ-SCAN-02 (Pictures, Desktop, Downloads only, with their names filled in, also when inside OneDrive; the OneDrive folder itself not suggested) | UX-01 | S-01 |
| REQ-SCAN-03 | UX-04 | Top bar (3.1), S-06 |
| REQ-SCAN-04 | UX-01, UX-04 (no whole-computer option exists anywhere) | S-01 |
| REQ-SCAN-05 | UX-06, UX-04 (hidden and system folders skipped) | S-02, S-06 |
| REQ-SCAN-06 | UX-02, UX-08 (wording: "JPEG, PNG and some other kinds") | S-02, S-03 |
| REQ-SCAN-07 | UX-02, UX-10 | S-02, S-12 |
| REQ-SCAN-08 | UX-03 | S-10 |
| REQ-SCAN-09 (no live watching; look for new photos when asked; a file gone since the last check; Photopher's own changes straight away) | UX-18 (the button, its lock, M-31 including "nothing new"), UX-03, UX-19 (plug-in check and last variation), UX-33 (file gone when opened, copied or edited), UX-08 (changed file opens as it is), UX-26, UX-27; sections 2, 3.1, 6 | Side bar, S-06 (top line), S-10, M-31, M-32 |
| REQ-SCAN-10 | UX-18, UX-15, UX-19, UX-33 | S-02, S-04, M-06, M-32 |
| REQ-SCAN-11 | UX-20, UX-21, UX-29 (Photopher's own failures: UX-31) | D-10, M-10, M-24 |
| REQ-SCAN-12 | UX-04, UX-05, UX-32 (nested folder named on the Folders screen only) | S-06, D-08 (nested variant), D-13 |
| REQ-SCAN-13 | Not user-facing (no action offers it); UX-05 wording | — |
| REQ-SCAN-14 (Stretch) | UX-02, UX-08 (RAW photos behave as photos) | S-02, S-03 |
| REQ-SCAN-15 (Stretch) | UX-08, UX-09 | S-02, S-03 |
| REQ-SCAN-16 | UX-01 | S-01 |
| REQ-SCAN-17 | Not user-facing | — |
| REQ-SCAN-18 | UX-19 (no "find it" action exists) | — |
| REQ-SCAN-19 | UX-20 (hidden and system folders are not reported; places start with the folder's name in Photopher) | M-05, D-10, S-06 |
| REQ-SCAN-20 (one place, always reachable, count in plain words, by folder labelled with the name of the chosen folder whose top-level group it belongs to, A to Z; undo a single mark; ignore a whole folder at once, with undo) | UX-10 (way in, count, list and headings (step 2), marks with Undo on the row until leaving S-12 (step 6), **None of these are photos** on every heading with an image waiting, with one Undo on the heading (step 7), no lock), UX-06 (folders with only left-out images have no tile), UX-02, UX-04 (M-19 **Check them**), UX-28; sections 2, 3.2, 3.3 | Side bar entry, S-12, M-04, M-19 |
| REQ-SCAN-21 (forgets the folder: albums for good, choices forgotten; folder that can't be reached can be stopped) | UX-05 | S-06, D-08 (all variants), M-16 |
| REQ-SCAN-23 (named by its name in Photopher; one wording whatever the reason; different drive in its place; the folder there may be added separately; check when reachable again) | UX-19 (step 6 the plug-in check; different-drive variation), UX-04 (same place, different drive), UX-08, UX-09, UX-29; section 6 | M-08, M-09, M-24, S-06, S-10 |
| REQ-SCAN-24 | UX-04 (D-07 warns and names the drive; says hidden and system folders are skipped) | D-07, M-30 |
| REQ-SCAN-25 | UX-10 | S-12 |
| REQ-SCAN-26 | UX-02, UX-03, UX-04, UX-18 (looking for new photos; including a photo replaced by a different file, and a photo that comes back), UX-19 (plug-in check), UX-26, UX-27, UX-29 (lock in full window mode), UX-32 (no name change during a lock), UX-10 (no review during a lock), UX-33 (removed-photo rules without a lock); section 3.4 | S-10, S-11, M-06, M-07, M-32 |
| REQ-SCAN-27 (including a chosen folder inside a hidden or system folder of another: its own top-level group) | UX-04, UX-05, UX-06 (including a chain at the top level, and *Wedding*); section 3.2 | S-02, D-08 |
| REQ-SCAN-28 (Stretch) | UX-11 | S-12 (second section) |
| REQ-SCAN-29 (a chosen folder is always scanned, even inside a hidden or system folder of another) | UX-02, UX-04 (including *Wedding*), UX-06, UX-20 | S-06 (intro line), D-07 |
| REQ-SCAN-30 (files and folders stored only online; one plain line on the Folders list, nothing anywhere else) | UX-04 (folder holding such files or folders; a picked folder that is itself kept only online), UX-03 (line brought up to date at each check); such files are never shown, counted or listed; a photo that becomes one simply stops being shown (UX-18 treats it as removed if it was open or selected; UX-33 treats it as gone when the user tries to use it; M-06, M-07 and M-32 don't mention why) | S-06, M-34 |
| REQ-SCAN-31 | UX-18 (changed photo: same if date taken and camera match, otherwise replaced), UX-15 | M-06, M-07 |
| REQ-SCAN-32 | Nothing is shown about photos that are no longer there: UX-03, UX-15, UX-18 (they come back in their albums with nothing said; M-31 counts only new photos), UX-33 (a gone file is remembered, with nothing said); section 3.2 (not counted) | — |
| REQ-SCAN-33 | UX-01 (suggestion names, picked folder named), UX-04 (D-16, D-07 with drive name or example), UX-32 (change name), UX-05, UX-06 (including a chosen folder inside a hidden folder, shown by its name in Photopher), UX-10 (headings), UX-19, UX-20 (where used); sections 3.1, 3.2, 6, 7 | S-01, S-02, S-06, D-07, D-08, D-13, D-16, D-17, M-08, M-09, M-16, M-19, M-30 |
| REQ-BROWSE-01 | UX-06, UX-07 | S-02 |
| REQ-BROWSE-02 | UX-08, UX-29 (removed photo in full window mode) | S-03 |
| REQ-BROWSE-03 | UX-07 | S-02 |
| REQ-BROWSE-04 | UX-07, UX-08 ("Date not known") | S-02, S-03 |
| REQ-BROWSE-05 | UX-07 | S-02 |
| REQ-BROWSE-06 (including arrow keys) | UX-08 ("Arrow keys"), UX-15, UX-24, UX-29; 4.2 rules 6 and 9 | S-03, S-11 |
| REQ-BROWSE-07 | UX-08 | S-03 |
| REQ-BROWSE-08 (Stretch) | UX-08, UX-29 (play/pause in full window mode) | S-03, S-11 |
| REQ-BROWSE-09 (Stretch) | UX-06 | S-02 |
| REQ-BROWSE-10 | UX-08 (Show in full window), UX-29; section 3.1; 4.2 rule 6 | S-03, S-11 |
| REQ-BROWSE-11 | UX-29 step 3, UX-30 | D-14 |
| REQ-BROWSE-12 | UX-29 steps 4 and 5; 4.2 rule 9 | S-11 |
| REQ-BROWSE-13 | UX-29 step 6 | M-23 |
| REQ-GROUP-01 (tiles say nothing about left-out images) | UX-06; section 3.2 | S-02 |
| REQ-GROUP-02 | UX-06; section 4.1 | S-02 |
| REQ-GROUP-03 | UX-07 | S-02 |
| REQ-GROUP-04 | UX-06 (top-level tiles by name in Photopher; "Combined chain at the top level"; hidden folders never shown; folders with only left-out images have no tile, the WhatsApp example; a chosen folder with no photos has no tile but stays on Folders; a chosen folder inside a hidden or system folder of another is its own top-level tile); section 3.2 | S-02, S-06 |
| REQ-GROUP-05 | UX-06 (at the top level too; left-out images make no difference to skipping) | S-02 |
| REQ-GROUP-06 | UX-07 | S-02 |
| REQ-GROUP-07 | UX-07; section 3.2 (counts include photos that can't be reached, not ones no longer there) | S-02 |
| REQ-GROUP-08 (Should) | UX-07 | S-02 |
| REQ-GROUP-09 | UX-07, UX-06 (copies tile in A to Z order) | S-02 |
| REQ-GROUP-11 | UX-06 (below and at the top level; *Scans › Family*); section 3.1 (path) | S-02 |
| REQ-GROUP-12 (Stretch) | UX-06, UX-26 | S-02 |
| REQ-GROUP-13 (Should) | UX-06; section 3.2 (combined chain shows its last folder's place) | S-02 |
| REQ-ALBUM-01 | UX-12, UX-13 | D-02, S-05, M-21 |
| REQ-ALBUM-02 | UX-12 (no way to nest exists) | S-05 |
| REQ-ALBUM-03 | UX-13 | D-01 |
| REQ-ALBUM-04 | UX-15 | S-03, M-03 |
| REQ-ALBUM-05 | UX-15 | S-04, S-05 |
| REQ-ALBUM-06 | Not user-facing (albums are simply still there); UX-15 (photos no longer there are hidden, and come back if put back unchanged; replaced photos leave), UX-19 (unavailable photos stay, faded); UX-31 D (after a repair, recent changes may be lost) | S-04, M-29 |
| REQ-ALBUM-07 | UX-14; section 3.3 | Selection bar |
| REQ-ALBUM-08 | UX-14 | D-01 |
| REQ-ALBUM-09 | UX-16 | D-03 |
| REQ-ALBUM-10 | UX-17 | D-04 |
| REQ-ALBUM-11 | UX-14 | S-02, S-04, S-08 |
| REQ-SHARE-01 | UX-09 (photos; videos copy the video file, Stretch) | S-03 (Copy picture / Copy video), M-01, M-11 |
| REQ-SHARE-03 (Stretch) | UX-26 | M-12 |
| REQ-SHARE-05 (Stretch) | UX-05, UX-26 | S-06 |
| REQ-SHARE-06 (Stretch) | UX-26 | M-12 |
| REQ-EDIT-01 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-02 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-03 (Stretch) | UX-25, UX-18 | S-09, D-11 |
| REQ-EDIT-04 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-05 (Stretch) | UX-27 (including "The hidden working file", never shown) | D-12, M-13, M-14, M-20 |
| REQ-EDIT-06 (Stretch) | UX-26 (disk full: M-26) | S-09, M-12, M-26 |
| REQ-AI-01 (Stretch) | UX-24 (no search box without AI) | Top bar |
| REQ-AI-02 (Stretch) | UX-02, UX-24 | S-10, S-08 |
| REQ-AI-03 (Stretch) | Not user-facing | — |
| REQ-AI-04 (Stretch) | UX-24 | S-08 |
| REQ-AI-05 (Stretch) | UX-24 | S-08 |
| REQ-SETTINGS-02 | UX-03, UX-07, UX-23, UX-29 (don't show again kept), UX-30, UX-32 (folder names kept) | S-07, D-14, S-06 |
| REQ-SETTINGS-04 | UX-30 | S-07 (Full window section) |
| REQ-NFR-PERF-01 to 05 | Not user-facing (targets); UX-02, UX-03, UX-18 show progress during the slow parts; UX-10 (preview of an image marked as a photo, made like any other); UX-18 (looking for new photos has the startup check's 5-minute target, PERF-03; there is no time limit for changes Photopher isn't asked to look for, PERF-02) | S-10 |
| REQ-NFR-DISK-01 | Not user-facing: one fixed preview quality, so Settings has no choice about it (S-07) | — |
| REQ-NFR-DISK-02 | Not user-facing | — |
| REQ-NFR-OFF-01 | No flow uses the internet; Settings "About" says so; nothing about a failure is sent (UX-31) | S-07 |
| REQ-NFR-OFF-02 | Not user-facing | — |
| REQ-NFR-PLAT-01 to 10 | Not user-facing | — |
| REQ-NFR-USE-01 | All flows; section 7 | All |
| REQ-NFR-USE-02 | UX-01, UX-04, UX-07, UX-08, UX-09, UX-12, UX-13, UX-14, UX-29 (Show in full window and Leave full window always visible; the arrow keys, told about in D-14, are the keyboard way between photos, per REQ-BROWSE-12) | All |
| REQ-NFR-USE-03 | UX-05, UX-17, UX-27 (one hidden working file, never shown); UX-31 (Photopher's own failures told in plain words); section 2.2 (safe choice emphasised) | D-04, D-08, D-12, D-15, M-25 to M-29 |
| REQ-NFR-USE-04 | Section 8 | — |
| REQ-NFR-USE-05 (Stretch) | UX-27 | D-12 |
| REQ-NFR-USE-06 | UX-02, UX-03, UX-18 (looking for new photos), UX-19 (plug-in check), UX-26, UX-27, UX-29 (lock in full window mode); sections 3.4, 6 | S-10, S-11 |
| REQ-NFR-USE-07 (starts and follows per REQ-NFR-USE-11) | UX-23 | S-07 |
| REQ-NFR-USE-08 (starts and follows per REQ-NFR-USE-11) | UX-23 | S-07 |
| REQ-NFR-USE-09 | Section 7 | All |
| REQ-NFR-USE-10 | Not user-facing | — |
| REQ-NFR-USE-11 | UX-23 (following the computer's own settings) | S-07, and every screen's appearance |
| REQ-NFR-USE-12 | UX-08 ("Narrow window": second layout, button row always in view, only the area under the top bar scrolls); UX-29 (full window mode fits any window size, photo refitted on resize). Scrolling is allowed in content areas (group, album, search, Folders, Settings, Images left out; UX-10 says where S-12's picture goes in a narrow window) and in the photo view below its top bar; the top bar, selection bar and full window controls do not scroll. No size in `ux.md` needs more than 1024 × 640; how the top bar and selection bar fit at that size is for the visual design | S-02 to S-12, all dialogs |
| REQ-NFR-SAFE-01 | UX-05, UX-17, UX-27 (wording reassures) | — |
| REQ-NFR-SAFE-02 | Not user-facing; UX-27 ("The hidden working file" is never shown in Photopher) | — |
| REQ-NFR-SAFE-03 (Stretch) | UX-27 | M-14, M-20 |
| REQ-NFR-REL-01 | UX-31 (A: disk full; B: a scan stopped; C: Photopher stopped, told at once where possible and always at the next start; D: information damaged, D5: started again); UX-02, UX-03, UX-04, UX-26 variations; sections 3.4, 3.5 | M-25, M-26, M-27, M-28, M-29, M-33, D-15 |
| REQ-NFR-REL-02 (including no usable backup: only the damaged part reset; settings alone reset silently; damaged catalog starts again as on first use) | UX-31 D (D5: settings reset with no message; start again on the Welcome screen with M-33), UX-03 step 4 and variation, UX-01 variation | M-29, M-33, S-01 |

---

## 10. Open questions

None. Nothing in this document is waiting for an answer. (Question IDs used so far are in the
Retired list at the top.)
