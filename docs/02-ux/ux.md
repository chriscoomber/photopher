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
> **Revision.** Updated through rounds 1 to 3 of the Step 2 review. It includes the owner's
> decisions on the open questions (section 10), the reviewer's findings, and the requirements
> amended during the review (REQ-SCAN-26, REQ-NFR-USE-06, REQ-SHARE-01, REQ-SCAN-21). UX choices
> made in round 3 are listed in section 3.6 with their reasons.
>
> **Revision (Step 2b review).** Adds REQ-NFR-USE-11 (follow the computer's own text size and
> contrast settings) to S-07 and UX-23, and the owner's decision on button emphasis in the risky
> confirmation dialogs (section 2.2), and the owner's decision on a narrow-window layout for the
> photo view (S-03, UX-08). The UX choices these needed are in section 3.7.
>
> **Revision (Step 2b review, full window mode).** Adds full window mode (REQ-BROWSE-10 to 13):
> screen S-11, the explanation D-14, the first/last notice M-23, flows UX-29 and UX-30, the
> **Show in full window** button in the photo view, the Settings control for REQ-SETTINGS-04,
> and the arrow-key rule in REQ-BROWSE-06. The UX choices these needed are in section 3.7.
> Q-18 (busy sign and video play/pause in full window mode) was answered by the owner; see
> section 10.2.

## Contents

1. Design principles used
2. Screen inventory: 2.1 Screens (S-01 to S-11) · 2.2 Dialogs (D-01 to D-14) · 2.3 Messages
   and banners (M-01 to M-24)
3. The main window in detail: 3.1 Top bar and what each view shows · 3.2 Content area in My
   photos · 3.3 Selecting · 3.4 Busy sign and progress panel (scan lock) · 3.5 Several messages
   at once · 3.6 UX decisions made in round 3 · 3.7 UX decisions made in the Step 2b review
4. Navigation model: 4.1 "Up" and "Back" · 4.2 Other rules
5. User flows (UX-01 to UX-30)
   - First run, scanning and folders: UX-01 to UX-05
   - Browsing and looking at photos: UX-06 to UX-11
   - Albums: UX-12 to UX-17
   - Changes and problems: UX-18 to UX-21
   - Settings: UX-22, UX-23
   - Search and editing (Stretch): UX-24 to UX-27
   - Empty states: UX-28
   - Full window mode: UX-29, UX-30
6. Progress panel headings (scan lock kinds)
7. Wording guide
8. Trade-offs (clarity over polish; T-01 to T-15)
9. Requirement coverage
10. Open questions (Q-01 to Q-18): 10.1 Closed in the Step 2 review · 10.2 Closed in the Step
    2b review · 10.3 Still open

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
  at the bottom **Folders** and **Settings**.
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
| S-01 | **Welcome** (first run only) | Explain the app in two sentences, show the suggested folders, and let the user tick the ones to use, choose another folder, or skip. | REQ-SCAN-01, 02, 16, 17, REQ-NFR-USE-02 | `01-welcome.html` |
| S-02 | **My photos** (the group browser) | Show the current level of the current grouping: group tiles first, then photos. Includes **Show by**, the "where am I" path and the **Up** button. | REQ-BROWSE-01, 03, 05, REQ-GROUP-01 to 09, 11, 12, 13, REQ-SCAN-05, 20, 23, REQ-ALBUM-11 | `03-browse-folders.html`, `04-browse-inside-folder.html`, `05-browse-date.html`, `05b-browse-camera.html` |
| S-03 | **Photo view** | One photo as large as the space allows, with **Previous** / **Next**, **Copy picture** (**Copy video** for a video), **Add to album…**, **Take out of this album** (only when opened from an album), **Edit** (Stretch, photos only), **Show in full window** (last in the button row), a details panel, "photo N of M", and the reason line (M-24) under the button row when buttons are greyed out. Normally Previous and Next sit either side of the photo with the details panel beside it; in a narrow window they move below the photo (UX-08, "Narrow window"). | REQ-BROWSE-02, 06, 07, 08, 10, REQ-SHARE-01, REQ-ALBUM-03, 04, REQ-SCAN-23 | `06-photo-view.html`, `#narrow` |
| S-04 | **Album** | The photos in one album, newest taken first, with **Select**, **Rename album**, **Delete album**. | REQ-ALBUM-04, 05, 09, 10, 11 | `09-album.html` |
| S-05 | **Albums list** (part of the side bar) | Every album by name, A to Z. With no albums, a short line "No albums yet." under **New album**. | REQ-ALBUM-01, 05 | `09-album.html`, `15-empty-states.html#noalbums` |
| S-06 | **Folders** | The folders Photopher looks in, A to Z, each with its full place on the computer, its photo count, and whether it can be reached. **+ Add a folder**, **Stop using this folder**, a note about files stored only online, and a note about anything skipped in the last check. | REQ-SCAN-01, 03, 12, 19, 21, 22, 23, REQ-SHARE-05 | `11-folders.html` |
| S-07 | **Settings** | Preview quality (three choices), Text size (Normal / Larger), High contrast (Off / On), **Full window** (with **Show the explanation again** after the user chose "don't show again"; UX-30), and a short "About" that says the app never uses the internet. Text size and High contrast start from, and follow, the computer's own settings until the user changes them here (UX-23). | REQ-SETTINGS-01, 02, 03, 04, REQ-NFR-USE-07, 08, 11, REQ-NFR-OFF-01 | `12-settings.html`, `#fwoff`, `#fwagain` |
| S-08 | **Search results** (AI edition, Stretch) | Photos that are a good match for what the user typed, best first, with **Select** and **Back**. | REQ-AI-04, 05, REQ-ALBUM-07, 11 | `13-search.html` |
| S-09 | **Edit photo** (Stretch) | Turn left/right, crop, **Undo changes**, **Save as a copy**, **Change the original…** (only for kinds of file where that is safe), **Back to photo**. | REQ-EDIT-01 to 06, REQ-SHARE-03, 06, REQ-NFR-USE-05 | `14-edit.html` |
| S-10 | **Please wait** (scan lock state of any screen) | Not a separate screen: whatever screen is showing stays visible with its controls greyed out. A busy sign appears at once in the middle; after about a second it is replaced by the progress panel. New photos appear as they are found. | REQ-SCAN-08, 09, 26, REQ-NFR-USE-06, REQ-SETTINGS-01, REQ-EDIT-05, 06 | `02-scanning.html` (both stages), `12-settings.html#locked`, `16-full-window.html#locked` |
| S-11 | **Full window mode** (entered from the photo view) | The photo (or video, Stretch) as large as the app's window allows, the whole photo, the right way up, on a plain background. Nothing else, except: **Leave full window** (always at the top right), the explanation D-14 on entry, **‹ Previous** / **Next ›** sliding in when the pointer nears the left or right edge, and the first/last notice M-23. Fills the app's window only: the window's own frame and the computer's taskbar stay visible, and the window's size does not change. The side bar, top bar, details, buttons and message bar are hidden. | REQ-BROWSE-10, 11, 12, 13, REQ-BROWSE-06, REQ-BROWSE-08 (Stretch), REQ-SCAN-26 | `16-full-window.html` |

### 2.2 Dialogs

All dialogs sit in the middle of the window over a dimmed background. Each has at most two or
three buttons. The safe choice is always on the left and named in words ("Cancel", "Keep
editing"), never just "No". Every button says what it does.

**Emphasis in the risky confirmation dialogs (owner decision, Step 2b review).** In the four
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
| D-05 | **Images left out** (review) | Folder note **Check them** | REQ-SCAN-20, 25 | `10-review-left-out.html` |
| D-06 | **Images you said are not photos** (Stretch) | Folder note **See them** | REQ-SCAN-28 | `10-review-left-out.html#ignored` |
| D-07 | **This is a whole drive** (warning) | After picking a folder that is the top of a drive | REQ-SCAN-24 | `07b-add-folder.html#drive` |
| D-08 | **Stop using this folder?** (three variants: photos go; photos go and some are in albums; nothing changes because the folder is inside another one) | Folders screen | REQ-SCAN-21, 12, 27 | `11-folders.html#stop`, `#stopnested` |
| D-09 | **Change preview quality?** | Settings, choosing a different quality | REQ-SETTINGS-03 | `12-settings.html#quality` |
| D-10 | **Some items were skipped** (list) | Message M-05 or Folders screen **See which** | REQ-SCAN-19 | `11-folders.html#skipped` |
| D-11 | **Leave without saving?** (Stretch), and its variant **Close Photopher without saving?** | Any way out of Edit with unsaved changes; closing the window with unsaved changes | REQ-EDIT-03 | `14-edit.html#leave`, `#close` |
| D-12 | **Change your original photo?** (Stretch) | Edit **Change the original…** | REQ-EDIT-05, REQ-NFR-USE-05 | `14-edit.html#apply` |
| D-13 | **Already in Photopher** (information) | After picking a folder that is already in the list | REQ-SCAN-01, 12 | `07b-add-folder.html#already` |
| D-14 | **Full window explanation** (a box in the middle of S-11, over the photo; not a dimmed-background dialog, and not blocking: see UX-29) | Entering full window mode, unless the user chose **Don't show this again** | REQ-BROWSE-11, REQ-SETTINGS-02, 04 | `16-full-window.html` (shown on opening) |
| — | **Folder picker** | **+ Add a folder** anywhere | REQ-SCAN-01, 03 | the computer's own folder picker (no mockup) |

### 2.3 Messages and banners

Messages appear in the message bar unless the table says otherwise.

| ID | Where | Text (draft) | Buttons | Requirements |
|---|---|---|---|---|
| M-01 | Message bar | "Copied. You can now paste it into an email or a document." / (video, Stretch) "Copied. You can now paste the video into an email or a chat." | OK | REQ-SHARE-01 |
| M-02 | Message bar | "Added 12 photos to *Holiday*." / "Added 9 photos to *Holiday*. 3 were already in it." / (one photo) "Added to *Holiday*." | Undo, OK | REQ-ALBUM-03, 08 |
| M-03 | Message bar | "Taken out of *Holiday*. The photo is still on your computer and in My photos." | Undo, OK | REQ-ALBUM-04 |
| M-04 | **Row status inside D-05 / D-06** (not the message bar) | "Marked as a photo" / "Marked as not a photo" | Undo (on the row, until the dialog closes) | REQ-SCAN-20, 25 |
| M-05 | Message bar (after a lock) | "Finished. Some files or folders could not be read, so they are not shown." | See which, OK | REQ-SCAN-19 |
| M-06 | Message bar (after a lock) | "The photo you were looking at, *IMG_1234.jpg*, has been deleted or moved by another program, so it is no longer in Photopher." (+ "Your unsaved changes to it are gone." if it was being edited; + "It has also gone from your album *Holiday*." if opened from an album) | OK | REQ-SCAN-26, REQ-BROWSE-02, REQ-EDIT-03 |
| M-07 | Message bar (after a lock) | "2 of the photos you had selected have been deleted or moved by another program, so they are no longer selected." | OK | REQ-SCAN-26, REQ-ALBUM-07 |
| M-08 | Banner at the top of My photos and Folders | "The folder *Photos* (D:\Photos) can't be reached right now. Its photos are shown faded. If it is on a drive that is unplugged, plug it back in." | Go to Folders | REQ-SCAN-23 |
| M-09 | In the photo view, in place of the photo | "This photo can't be reached right now. It is in *D:\Photos*, which isn't connected. Plug the drive back in to see it." | — | REQ-SCAN-23 |
| M-10 | In the photo view, in place of the photo | "This photo can't be shown. The file may be damaged." | — | REQ-SCAN-11, 19 |
| M-11 | Message bar (only after Ctrl+C; the Copy button itself is greyed out with the reason in M-24) | "This photo can't be copied right now." + the reason from M-09 or M-10 | OK | REQ-SCAN-23, REQ-SHARE-01 |
| M-12 | Message bar (Stretch) | "A copy with your changes has been saved. You'll find it in *Photopher copies* when showing by Folder. It is in the same albums as the original." | OK | REQ-EDIT-06, REQ-SHARE-06 |
| M-13 | Message bar (Stretch) | "Your original photo has been changed." | OK | REQ-EDIT-05 |
| M-14 | Message bar (Stretch) | "Your original photo could not be changed, so it has been left exactly as it was." + a plain reason where one is known, for example "There isn't enough space on the disk." or "Another program may be using it." Your changes are still here, so you can try again or **Save as a copy**. | OK | REQ-EDIT-05, REQ-NFR-SAFE-03 |
| M-15 | Message bar | "Album *Holiday* deleted. The photos that were in it are still on your computer and in My photos." | OK | REQ-ALBUM-10 |
| M-16 | Message bar | "You stopped using *Downloads*. Nothing on your computer was changed." | OK | REQ-SCAN-21 |
| M-17 | Message bar | "No longer selecting." (after **Stop selecting** with photos selected) | Undo, OK | REQ-ALBUM-07 |
| M-18 | Message bar (after a lock) | "The group you were looking at is now empty, because its photos were deleted or moved by another program." | OK | REQ-SCAN-26 |
| M-19 | Message bar (after an added folder's lock) | "Finished looking in *Holidays*. 340 photos found." / (only left-out images) "Finished looking in *Downloads*. No photos were found, but 31 images were left out because they don't look like photos." / (nothing) "Finished looking in *Empty folder*. No photos or images were found in it." / (inside a folder already added) "*Holidays* has been added. Its photos were already in Photopher, inside *Pictures*." | Show them / Show the folder / —, OK (see UX-04) | REQ-SCAN-01 |
| M-20 | Message bar (Stretch, after the startup check) | "Last time, Photopher was closed while it was changing *IMG_1234.JPG*. Your original photo has been left exactly as it was. The changes you made were not saved." | OK | REQ-EDIT-05, REQ-NFR-SAFE-03 |
| M-21 | **Inside D-02 / D-03, under the name box** (not the message bar) | "You can't make two albums with the same name. You already have an album called *Holiday*." | — (the main button stays greyed out) | REQ-ALBUM-01, 09 |
| M-22 | Message bar (after a lock) | "The folder *Old scans* is no longer there, because it was deleted or moved by another program." (closes D-05 / D-06 if they were open for it) | OK | REQ-SCAN-26 |
| M-23 | **First/last notice, in full window mode only** (S-11; not the message bar, which is hidden there) | "This is the first photo." / "This is the last photo." / (a set with one photo) "This is the only photo here." | OK (also goes on any other key press or any click; see UX-29) | REQ-BROWSE-13 |
| M-24 | **Reason line in the photo view**, on its own line under the button row (not the message bar), shown when **Copy picture** / **Copy video** and **Edit** are greyed out | Can't reach: "Can't reach this photo right now." · Damaged: "Can't show this photo. The file may be damaged." (for a video, "this video") | — | REQ-SCAN-23, REQ-SCAN-11, REQ-SHARE-01 |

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
| While selecting | as for the view underneath (in the path row) | yes (path row) | yes, moved to the right end of the path row | yes (in the selection bar) | replaced by the selection bar | yes (in the selection bar) |

So **+ Add a folder** is always one click away in every browsing view, while selecting, and on
the Folders screen (REQ-SCAN-03: "any time" except during a lock), but not inside the photo
view, Edit or Settings, which the user leaves with one click.

Parts of the top bar in My photos, from left to right:

1. **‹ Up to *parent*** button (hidden at the top level). See section 4 for Up versus Back.
2. **Where am I** path: "My photos › Pictures › Holidays". Every part is a button that goes
   straight there. A combined folder chain (REQ-GROUP-11) is one part: "WhatsApp › Sent" is
   shown as a single button, in one box, so the user can see it is one step.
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
- **Folder tiles** (Show by Folder) can also have a yellow strip at the bottom: "12 images left
  out". This is only a label. To act on it the user goes into the folder (see UX-10).
  - **The left-out count counts only the images directly in that folder**, not in its
    sub-folders (REQ-SCAN-20 "directly holds"). Each sub-folder with left-out images has its
    own strip.
- **Left-out-only folder tile:** no collage. A grey dashed box with the words "No photos here"
  and the yellow strip "12 images left out".
- **Not-a-photo-only folder tile** (Stretch, REQ-SCAN-28): a grey dashed box with "No photos
  here" and a grey strip "5 images you said are not photos".
- **Folder tiles are in A to Z order, including "Photopher copies"** (Stretch, REQ-GROUP-09,
  REQ-GROUP-12). Its tile has a white strip "Copies you made by editing" so it stands out, but
  it is sorted like any other folder.
- **Hover text** on folder tiles shows the full place on the computer, for example
  `C:\Users\Mum\Pictures` (Should, REQ-GROUP-13). Inside a folder, the same full place is also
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
- **Inside a folder that directly holds left-out images**, a yellow note sits at the top of the
  content: "12 images in this folder were left out because they don't look like photos (for
  example icons or screenshots). **Check them**".
- **Inside a folder that directly holds images the user said are not photos** (Stretch), a grey
  note: "You said 5 images in this folder are not photos. **See them**".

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
3. **+ Add a folder stays available** in the selection bar (owner decision, REQ-SCAN-03). It
   starts a scan lock as usual; the selection survives the lock (REQ-SCAN-26).
4. **Folders, Settings and New album in the side bar are greyed out**, with the small line
   "Not available while selecting" under them. In an album, **Rename album** and **Delete
   album** are hidden. This keeps the count always visible and means nothing the user does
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
  Folders or Settings). Photos that belong in that view appear as they are found. On the
  Folders screen the photo counts go up instead. On Settings only the panel changes.
- **In full window mode** (S-11) the user stays in full window mode (UX-29, "A scan lock"). The
  busy sign shows in the middle of the window and the progress panel at the top, left of
  **Leave full window**, which stays visible but greyed out. The arrow keys do nothing, and
  Previous and Next don't slide in. If the explanation (D-14) is showing, it is frozen like a
  dialog (below); the first/last notice (M-23) goes away.
- **The window's own close button still works**, with no warning (the next startup check
  carries on).
- **The one exception: unsaved edits** (Stretch). If the window is closed during a lock while
  an edit has unsaved changes, D-11's "Close Photopher without saving?" dialog appears over the
  lock. **It is the only dialog that can open during a lock.** **Keep editing** closes the
  dialog and the lock carries on; **Close and lose changes** closes Photopher (UX-25).
- **Search results** (AI edition) are kept up to date like any view: photos that the change
  removes drop out, and new or changed photos that are a good match appear in their place in
  the order, as they are found and their contents are worked out.

**A dialog that is already open when a lock starts** (most often a "changes noticed" lock, which
the user did not start) is **frozen, not closed**:

- The dialog stays where it is, greyed out, with everything the user had done in it kept
  exactly: a half-typed album name (D-02, D-03), the marks already made in D-05 / D-06 (not yet
  applied, not lost), the choice still waiting in D-08, D-09, D-04 or **D-12**. A line at the
  top of the dialog says "Please wait: Photopher is taking in changes. You can carry on in a
  moment." Nothing in it can be pressed, so **no confirmation can be given by accident during a
  lock**, and **nothing is written to an original** while frozen.
- When the lock ends, the dialog works again exactly as it was. Its content is brought up to
  date first:
  - D-05 / D-06: rows for images that the change removed disappear, with the line "Some images
    in this list are no longer in the folder." Marks on the remaining rows are kept and are
    applied when the user presses **Close**, as usual.
  - D-08: the numbers (photos, photos in albums) are recounted.
  - D-12 (change the original), D-01, D-04 and the rest: unchanged.
  - **If the change removed the thing the dialog is about** (the photo in D-12 or D-01, the
    folder in D-05 / D-06), the dialog closes and the after-lock message explains why (M-06 or
    M-22).
- **The computer's own folder picker** can't be frozen by Photopher. It stays usable. If the
  user picks a folder while a lock is running, Photopher remembers the choice and starts
  adding the folder (with D-07 or D-13 if they apply) as soon as the lock ends.

*Reason:* freezing keeps the user's work and stops anything being confirmed during a lock,
without making the lock wait (which could delay showing changes beyond REQ-SCAN-09's limit).

When the lock ends, the busy sign or panel goes away, every control works again, and the user
is exactly where they were (with the exceptions in UX-18).

### 3.5 Several messages at once

Messages come in two kinds:

- **Action messages** say what the user's own last action did: M-01 to M-03, M-11 to M-17, M-21
  aside (it lives in its dialog). **Only one is shown at a time**: a new action message replaces
  the previous one, and **Undo always undoes the action named in the message on screen**.
  *Reason:* with one Undo visible there is never any doubt about what it will undo.
  Navigating (moving between groups, albums, views) does **not** remove an action message; only
  OK or the next action message does.
- **Notices** tell the user about something they didn't cause, after a lock or at startup:
  M-05, M-06, M-07, M-18, M-19, M-20, M-22. **They stay until the user presses OK on each one.**
  Nothing else removes them.

When several notices are due at the same moment, they are **stacked in the message area, one row
each**, each with its own buttons, in this fixed order (top to bottom):

1. what happened to what the user was doing: M-06 (open photo removed), M-18 / M-22 (group or
   folder gone), M-07 (selection changed);
2. what the user asked for: M-19 (folder added);
3. problems found: M-05 (items skipped), M-20 (original not changed last time).

An action message, if any, sits below the notices. *Reason:* stacking shows everything at once
with no hidden queue to find, and these coincidences are rare enough that the stack stays
short.

**In full window mode** the message bar is hidden (REQ-BROWSE-10). Notices that become due
there (for example M-05 after a "changes noticed" lock) wait, and appear in the message bar, in
the order above, as soon as the user leaves full window mode. An action message that was showing
when the user entered full window mode is shown again on leaving. No action messages arise in
full window mode, because it offers no actions. The one exception is M-06 (the shown photo was
removed): the user is taken out of full window mode at once, so it shows straight away (UX-29).

### 3.6 UX decisions made in round 3 (for the owner to check)

Each is described in place; listed here so they are easy to review.

| Decision | Where | Reason (one line) |
|---|---|---|
| Open dialogs are frozen, not closed, during a lock; the folder picker's choice waits for the lock to end | 3.4 | Keeps the user's work and prevents accidental confirmations, especially D-12. |
| If the open photo is removed and it was opened from an album or search, the user returns to that album or search results | UX-18 | "The group the photo was in" is, from the user's point of view, the set they opened it from (where Back goes). |
| Search results update during a lock: removed photos drop out, new good matches appear | 3.4 | Same rule as every other view. |
| Action messages one at a time; notices stacked in a fixed order until OK | 3.5 | One Undo, no doubt what it undoes; nothing the user didn't cause is lost. |
| Copy is greyed out (with the reason on the line under the button row, M-24) for unavailable or damaged photos; Ctrl+C there shows M-11 | UX-08, UX-09 | A greyed button needs no message; a key press with no visible result does. |
| M-19 variants for a folder with only left-out images or nothing; Show them switches Show by to Folder | UX-04 | The folder is only a group under Folder; the switch is visible and remembered like any user choice. |
| Escape order: dialog, then selecting, then Up/Back; mouse back button never stops selecting | 4.2 rule 9 | Escape backs out of the innermost thing; stopping selecting can be undone. |
| Long-click selects the long-clicked photo | 3.3, UX-14 | The user long-clicked it because they wanted it. |

### 3.7 UX decisions made in the Step 2b review (for the owner to check)

| Decision | Where | Reason (one line) |
|---|---|---|
| Settings shows one short line under Text size and under High contrast: "This starts the same as your computer's own setting. If you change it here, Photopher keeps your choice." | S-07, UX-23 | Explains why a choice may already be on, and why later changes on the computer stop affecting it once the user has chosen. |
| That line is shown only where the computer has the matching setting | UX-23 | Otherwise it would describe something that doesn't happen. |
| No "follow my computer again" button | UX-23 | REQ-NFR-USE-11 says the user's own choice stays; a reset would add to the requirement and add a control. |
| Following the computer happens even during a scan lock, though the Settings controls are greyed out | UX-23 | It is not a user action, and REQ-NFR-USE-11 asks for it to follow while running; it changes only how things look. |
| Following the computer shows no message | UX-23 | The user made the change themselves on the computer, so it is expected, not a surprise. |
| In the four risky confirmation dialogs the safe choice is emphasised and the action shown as a caution | 2.2 | Owner decision; recorded here so it is easy to find. |
| In a narrow window the photo view puts Previous, the details panel and Next below the photo | S-03, UX-08 | Owner decision; recorded here so it is easy to find. |
| Narrow layout switches on by itself when the photo would be narrower than about half the content area, and off when the window widens; no button | UX-08 | No extra mode or control for the user; the exact width is left to the visual design. |
| Below the photo: Previous, details, Next in one row, left to right | UX-08 | Keeps the owner's order and the familiar "Previous on the left, Next on the right". |
| The action buttons (Copy, Add to album…, Take out of this album, Edit) stay in their row directly under the photo, above Previous / details / Next; Back and "photo N of M" stay in the top bar | UX-08 | Same places as the normal layout, so nothing has to be relearnt; the most-used actions stay near the photo. |
| Only the area under the top bar scrolls; Back and "photo N of M" stay in view | UX-08 | The way out and "where am I" are never scrolled away. |
| The photo fills the content width; its height is limited so the whole photo and the button row under it (Copy, Add to album…, Take out of this album, Edit) fit the window, so that row is always in view when the photo view opens; only Previous / details / Next may need scrolling. Its area keeps the same size from photo to photo | UX-08 | Owner decision (Step 2b review): the main actions must never be scrolled out of sight. Otherwise as large as the width allows, and the buttons don't jump about. |
| The normal (wide) layout follows the same rule: the photo's size always leaves room for the button row under it | UX-08 | Owner decision applied to both layouts, so a short, wide window never hides the buttons either. |
| Opens scrolled to the top; Previous / Next keep the scroll position | UX-08 | The photo is seen first; repeated clicking stays on the same button. |
| Keyboard and mouse extras unchanged in the narrow layout | UX-08, 4.2 rule 9 | One set of rules whatever the window size. |
| Damaged photo reason: "Can't show this photo. The file may be damaged." ("this video" for a video) | UX-08, UX-09, M-24 | Same shape as "Can't reach this photo right now." and the same words as M-10, so the two places agree. |
| The reason for greyed-out Copy / Edit goes on its own line under the button row, not beside the buttons | UX-08, UX-09, M-24 | Raised during the Step 2b review (so nothing moves between photos); adopted for the UX. On its own line, the reason can come and go without shifting the buttons or the photo. |

**Full window mode (owner decision, Step 2b review).** The owner left these to the UX step.

| Decision | Where | Reason (one line) |
|---|---|---|
| The photo view's button is **Show in full window**, last in the button row under the photo, set a little apart from the others, in both layouts and every variant | S-03, UX-08, UX-29 | That row is always in view (the "buttons in view" rule); last, so no existing button moves; apart, because it changes the view rather than acting on the photo. |
| The leaving control reads **Leave full window**, in words, with no "×" | S-11, UX-29 | The window's own close button sits just above it; "Close" or an "×" there could make the user think, or cause them, to close Photopher. |
| Explanation D-14 has two buttons, **Don't show this again** and **OK**, not a tick box plus OK | D-14, UX-29 | Each button says what it does, and there is no tick that is quietly lost by dismissing another way. |
| Escape, explanation showing: closes the explanation as **OK** does; Escape again leaves | 4.2 rule 9, UX-29 | Same "innermost first" rule as dialogs. |
| Escape, notice showing (or nothing showing): leaves full window mode at once; the notice goes with it | 4.2 rule 9, UX-29 | The notice is a passing remark, not a dialog; making Escape need two presses there would feel broken. |
| The mouse's back button does the same as Escape in full window mode | 4.2 rule 9 | Same rule as everywhere else. |
| Arrow keys while the explanation is showing: close it (as **OK**, not "don't show again") and step as usual | UX-29 | The explanation tells the user to press the arrows; trying it should work at once. |
| Clicking a slid-in Previous or Next while the explanation is showing also closes it and steps; other clicks on the photo do nothing to it | UX-29 | Same as the arrow keys; a stray click won't hide it before it has been read. |
| **Leave full window** works while the explanation is showing; the explanation counts as dismissed without "don't show again" | UX-29 | The way out is never blocked. |
| At the first or last photo the slid-in Previous / Next is greyed out; clicking it shows no notice | UX-29, M-23 | Same as the normal photo view; a greyed button explains itself, and the requirement ties the notice to the arrow keys. |
| The key or click that dismisses the notice also does its normal job (the other arrow steps; **Leave full window** leaves) | UX-29 | One press, one result; the user doesn't have to press twice. |
| Pressing (or holding) the same arrow again at the end keeps the notice showing; it is not "any other key" | UX-29 | The user is still trying to go past the end, so the notice is still true; it would flicker otherwise. |
| The notice has an **OK** button and no timer | M-23, T-15 | Visible way to dismiss; never fades on a timer (T-04). |
| One photo in the set: both arrows show "This is the only photo here."; both edge controls are greyed out | UX-29, M-23 | "First" or "last" alone would be confusing. |
| Nearing one edge shows only that side's control; the zones are strips along the left and right edges | UX-29 | The photo stays uncovered, and the control appears where the pointer is. The size of the strips and the motion are for the visual design. |
| The pointer is never hidden | UX-29 | No surprises: the user always sees where the mouse is. |
| An unreachable or damaged photo shows M-09 or M-10 in place of the photo, as in the photo view; stepping still works | UX-29 | Same words in both views; the user can step past it. |
| Scan lock: the user stays in full window mode; busy sign in the middle, panel at the top; **Leave full window** greyed out but visible; arrows and edges do nothing | 3.4, UX-29 | Most locks are "changes noticed" locks the user didn't start; throwing them out of full window each time would be a surprise. Confirmed by the owner (Q-18). |
| If the lock removed the photo being shown, the user leaves full window mode and returns to where the photo was opened from, with M-06 | UX-29 | REQ-BROWSE-02 and UX-18 ask for this, and M-06 needs the message bar. |
| Other after-lock notices wait until the user leaves full window mode | 3.5 | The message bar can't show in full window mode; notices stay until OK anyway. |
| Video (Stretch): one **Play** / **Pause** button at the bottom middle; nothing else | UX-29 | REQ-BROWSE-08 needs play and pause; this is the least that does it. Confirmed by the owner (Q-18). |
| Ctrl+C and other shortcuts do nothing in full window mode (any key except the arrows dismisses the notice) | UX-29, 4.2 rule 9 | No actions are offered there, and M-01 couldn't show. |
| Unsaved edits (Stretch): **Show in full window** is not offered in Edit; full window mode always shows the photo as it is on the computer | UX-29 | Unsaved changes only exist in Edit, which already asks before leaving. |
| Settings always has a **Full window** section; the **Show the explanation again** button appears only after "don't show again"; pressing it replaces the button with a "Done" line | S-07, UX-30 | The setting is always in the same place; a button for something already on would be confusing. |

---

## 4. Navigation model

```
            first run only
 ┌──────────────┐
 │ S-01 Welcome │──(Look for photos / Not now)──┐
 └──────────────┘                               ▼
                       ┌──────────────── Main window ─────────────────────┐
                       │ Side bar:  My photos | Albums… | Folders | Settings│
                       │                                                   │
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
   Folders ─► S-06      Settings ─► S-07                                    │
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
- Albums, Folders and Settings have **neither**: they are reached from the side bar, which is
  always there.

### 4.2 Other rules

1. **The side bar is the top-level switch.** Clicking **My photos**, an album, **Folders** or
   **Settings** always works (outside a scan lock, while not editing, and with the selecting
   exceptions in 3.3). The current item is filled in.
2. **My photos remembers where you were.** Going to an album, Folders or Settings and then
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
        editing**, **OK**; in D-05 / D-06 it is **Close**, which keeps the marks made). The
        full window explanation D-14 counts as a dialog here: Escape = **OK**;
     2. else, while selecting: Escape is **Stop selecting** (M-17 offers Undo);
     3. else, in full window mode: **Leave full window** (the notice M-23, if showing, goes with
        it);
     4. else: Up (in My photos) or Back (photo view, search results, Edit).
     *Reason:* Escape always "backs out of the innermost thing", which is the common habit; the
     one step that loses something (stopping selecting) can be undone.
   - **The mouse's back button** does the same as Escape, except while selecting, where it only
     moves (Up or Back) and never stops selecting. *Reason:* it is a "go back" button, and
     people press it to move around while picking photos.
   - **Long-click** on a photo starts selecting **with that photo already selected** (count
     1) (REQ-ALBUM-07). *Reason:* the user long-clicked it because they wanted it.
   - During a scan lock none of these do anything (3.4), except Escape in D-11 (= Keep
     editing).

---

## 5. User flows

Each flow lists its steps, then its variations (empty states, errors, long-running work).

### UX-01: First run: welcome and choosing folders

1. The user opens Photopher for the first time. The **Welcome** screen (S-01) shows:
   - "Welcome to Photopher. Photopher shows you the photos that are already on your computer.
     It never moves, changes or deletes them."
   - "Where are your photos? We found these folders on your computer. Tick the ones you'd like
     Photopher to look in."
   - One large row per suggested folder that exists (Pictures, Desktop, Downloads, OneDrive),
     each with a big tick box, the folder name, and its full place in small grey text
     (`C:\Users\Mum\Pictures`). **No box is ticked to begin with**: the user says yes to each
     suggestion by ticking it (owner decision, Q-01).
   - **Choose a different folder…** (opens the folder picker; the picked folder is added to the
     list as a new, ticked row, because the user chose it).
   - The main button: **Look for photos in 2 folders** (the number follows the ticks). It is
     greyed out while nothing is ticked.
   - A smaller button: **Not now**.
2. The user ticks some folders and presses **Look for photos in 2 folders**.
3. The main window opens in **My photos**, shown by **Folder**, and the first scan starts
   (UX-02).

Variations:
- **None of the suggested folders exist.** The list is replaced by "Choose a folder where your
  photos are", with a large **Choose a folder…** button, and **Not now**.
- **A picked folder is the top of a drive** (for example `C:\`): D-07 appears (UX-04).
- **The user presses Not now.** The main window opens with the **no folders** empty state:
  "No photos yet. Tell Photopher which folder your photos are in." and a large **+ Add a
  folder** button. The welcome screen is not shown again. The first folder added later starts
  the first scan.
- **The user closes the window on the welcome screen.** Nothing is tracked. The welcome screen
  shows again next time.

### UX-02: The first scan (please wait)

1. The busy sign appears at once; within a second the progress panel replaces it: "**Please
   wait: Photopher is looking for your photos.** Finding photos and making small previews of
   them. You can look around once this is finished." The bar shows "**1,250 of about
   8,000**".
2. Folder tiles appear in My photos as photos are found, with their mini-collages filling in.
3. All controls are greyed out (3.4).
4. When it finishes, the panel goes away and every control works. If anything was skipped, M-05
   appears (UX-20). If nothing was found, the **no photos found** empty state shows (below).

Variations:
- **AI edition:** the panel's second line reads "Finding photos, making small previews and
  working out what is in them." Tagging is not a separate step the user sees (REQ-AI-02).
- **No photos found** in any tracked folder: "We didn't find any photos in your folders." plus
  "Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots." and
  **+ Add another folder**. If images were left out, the folder tiles with "N images left out"
  are still shown, so this message only appears when there is nothing at all to show.
- **The user closes the window during the scan.** The window closes, with no warning. Next
  start, the startup check (UX-03) carries on (owner decision, Q-08).
- **Very long scans** (for example a whole drive): the same panel. The number keeps going up so
  the user can see it is not stuck.

### UX-03: Starting the app again (startup check)

1. The user opens Photopher. The main window opens on **My photos**, at the top level, shown by
   the grouping the user last chose.
2. The busy sign, then the panel: "**Please wait: Photopher is checking your folders for
   changes.** You can look around once this is finished."
3. New photos appear, deleted ones disappear, changed ones update.
4. The panel goes away. Any skipped items: M-05. Any unreachable folders: banner M-08 (UX-19).
   If an apply-in-place was interrupted last time (Stretch): M-20 (UX-27). If more than one
   notice is due (for example M-05 and M-20), they are stacked in the order in 3.5, each with
   its own OK.

### UX-04: Add a folder (at any time)

1. From a browsing view, the selection bar, or the Folders screen, the user presses **+ Add a
   folder** (or **+ Add a folder** on an empty state).
2. The computer's own folder picker opens. The user picks a folder and confirms.
3. A scan lock starts **on the same screen** (3.4): "**Please wait: Photopher is looking for
   photos in *Holidays*.**" If the user is at the top of My photos shown by Folder, the new
   folder's tile appears and fills in. On the Folders screen, the new row appears and its photo
   count goes up.
4. When finished, the user is still on the same screen. M-19 says "Finished looking in
   *Holidays*. 340 photos found." with **Show them**, which goes to My photos, shown by Folder,
   at that folder's group. **Show them switches Show by to Folder on purpose**: the new folder
   is only a group when showing by Folder. The switch is visible in the Show by buttons and is
   remembered like any other Show by choice (REQ-SETTINGS-02), because the user chose to go
   there.

Variations:
- **The folder holds no photos, only left-out images:** M-19 says "Finished looking in
  *Downloads*. No photos were found, but 31 images were left out because they don't look like
  photos." with **Show the folder** (goes to the folder's group, shown by Folder, where the
  yellow note's **Check them** is) and **OK**.
- **The folder holds nothing Photopher can show** (no photos and no left-out images): M-19 says
  "Finished looking in *Empty folder*. No photos or images were found in it." with **OK** only.
  The folder stays in the Folders list, so photos added to it later appear.
- **While selecting:** works the same; the selection is kept through the lock (owner decision;
  REQ-SCAN-26). **Show them** keeps selecting, like any other move.
- **The user cancels the picker.** Nothing happens.
- **The folder is the top of a drive** (for example `C:\` or `E:\`): D-07 "**This is a whole
  drive.** Looking through a whole drive can take a long time, sometimes hours, and may find
  a lot of images. Do you want Photopher to look through all of *E:\*?" Buttons: **Cancel**,
  **Yes, look through the whole drive**. Cancel tracks nothing.
- **The folder is already in the list:** D-13 "*Holidays* is already one of the folders
  Photopher looks in." **OK**. No lock.
- **The folder is inside a folder already in the list** (Pictures\Holidays when Pictures is
  there): it is added to the Folders list. **This is a scan lock like any added folder**
  (REQ-SCAN-26), normally short, so often only the busy sign shows. The groups do not change.
  M-19 instead says: "*Holidays* has been added. Its photos were already in Photopher, inside
  *Pictures*." with **OK** only (REQ-SCAN-12, 27).
- **The folder holds folders already in the list:** they stay in the list. The new folder
  becomes the top-level group.
- **Files stored only online** (OneDrive): they are left out (REQ-SCAN-22). The Folders screen
  shows, next to such a folder: "Some photos in OneDrive are only stored online, so Photopher
  doesn't show them." (owner decision, Q-05).
- **During a scan lock:** **+ Add a folder** is greyed out (REQ-SCAN-03, 26). If the folder
  picker was already open when a lock started, the chosen folder is added once the lock ends
  (3.4).
- **The folder can't be opened** (no permission), or some files in it can't be read: the scan
  carries on and finishes; M-05 tells the user (UX-20), stacked below M-19 (3.5).

### UX-05: Stop using a folder

1. The user opens **Folders** in the side bar.
2. Next to *Downloads*, the user presses **Stop using this folder**.
3. D-08 asks: "**Stop using *Downloads*?** Its photos will no longer be shown in Photopher.
   Nothing on your computer will be moved, changed or deleted. If you add it again later,
   Photopher will remember which images you said are photos or not photos." Buttons:
   **Cancel**, **Stop using this folder**.
   - If any photos that would disappear are in albums, the dialog adds, in a yellow box:
     "**37 of its photos are in your albums** (*Holiday*, *Family*). They will be taken out of
     those albums, and won't go back in if you add the folder again." (REQ-SCAN-21).
4. The user confirms. The folder leaves the list, its photos disappear (unless they are inside
   another folder in the list), and M-16 is shown.

Variations:
- **Cancel:** nothing changes.
- **A folder inside it is also in the list** (Pictures and Pictures\Holidays, stopping
  Pictures): the dialog adds: "Photos in *Holidays* will stay, because you also chose that
  folder." Holidays becomes a top-level group.
- **The folder is inside another folder in the list** (stopping Holidays while Pictures is
  there): D-08's nested variant: "**Stop using *Holidays*?** Its photos will still be shown,
  because *Holidays* is inside *Pictures*, which Photopher also looks in. Nothing in My photos
  or your albums will change, and nothing on your computer will be changed." Buttons:
  **Cancel**, **Stop using this folder**. No album warning, because no photo disappears
  (REQ-SCAN-12, 27).
- **Photopher copies** (Stretch) is shown in the list as "Always included" with no button
  (REQ-SHARE-05, REQ-SCAN-21).
- **During a scan lock or while selecting:** the screen's buttons are greyed out, or the screen
  can't be reached (3.3).

### UX-06: Browse into groups and back up

1. In My photos, shown by Folder, the user sees tiles A to Z: *Desktop*, *Downloads*,
   *Photopher copies* (Stretch), *Photos*, *Pictures*.
2. The user clicks *Pictures*. The path reads "My photos › Pictures". The content shows the
   sub-folder tiles (*Christmas 2019*, *Holidays*, *Phone backup › DCIM › Camera*,
   *WhatsApp › Sent*), then "Photos in this folder".
3. The user clicks *Holidays*, then a photo, then **‹ Back to Holidays**: they are in
   *Holidays* at the same scroll position.
4. **‹ Up to Pictures** goes up one level. **My photos** in the path goes straight to the top.

Variations:
- **Combined chain:** clicking *WhatsApp › Sent* goes straight into *Sent*. The path shows
  "My photos › Pictures › WhatsApp › Sent" with "WhatsApp › Sent" as one button. **Up** from
  there goes to *Pictures*.
- **A folder with only left-out images:** its tile says "No photos here" and "12 images left
  out". Inside, the yellow note with **Check them** and the line "There are no photos in this
  folder." (UX-10).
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
   the window (owner decision, Step 2b review; the same rule as the narrow layout below).
2. Next to it, the **details panel** (always shown) lists: **Date taken** "Wednesday 25
   December 2019, 10:41" (or "Not known"), **Folder** "Pictures › Christmas 2019" with the full
   place in small text, **Camera** "Canon EOS 450D" (or "Not known"), **File name**
   "IMG_1234.JPG".
3. Large **‹ Previous** and **Next ›** buttons sit at the left and right edges, stepping through
   the set described in 4.2 rule 6.
4. A row of buttons under the photo: **Copy picture**, **Add to album…**, **Edit** (Stretch).
   When opened from an album, also **Take out of this album**. Last in the row, set a little
   apart from the others, **Show in full window** (UX-29). It is in every variant below
   (unavailable, damaged, video, loading, album) and in the narrow layout. When buttons are
   greyed out, the reason line (M-24) sits on its own line under the row.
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

**Narrow window (owner decision, Step 2b review).** In a narrow window the normal layout leaves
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
  without scrolling, however short the window (owner decision, Step 2b review). The photo area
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

### UX-10: Check the images that were left out

1. In My photos, shown by Folder, a folder tile says "12 images left out". The user goes into it.
2. The yellow note says: "12 images in this folder were left out because they don't look like
   photos (for example icons or screenshots). **Check them**". The user presses **Check them**.
3. D-05 opens: "**Images left out of *Downloads***". A list, one row per image: the file name,
   **Show**, **It's a photo**, **Not a photo**.
4. **Show** opens the image in the right half of the dialog (no previews are shown until the
   user asks).
5. **It's a photo**: the row's status changes to "Marked as a photo" with **Undo** on the row
   (M-04). Once the dialog is closed, the image is in the app like any other photo, with a
   preview, in all its groups. **There is no scan lock**; its preview appears within the time
   in REQ-NFR-PERF-02 (requirements section 1.5; Q-14).
6. **Not a photo**: the row changes to "Marked as not a photo" with **Undo**. There is no "are
   you sure?" (REQ-SCAN-20). Once closed, it is no longer counted.
7. **Close** closes the dialog. The note's number goes down. If no left-out images remain, the
   note disappears.

Variations:
- **Rows the user does not touch** stay left out and still counted.
- **The image can't be shown** (damaged): the preview area says "This image can't be shown. The
  file may be damaged." The buttons still work.
- **Screenshots** are in this list like other left-out images.
- **The folder only had left-out images** and the user marks one as a photo: after closing, the
  tile shows a collage again.

### UX-11: See images I said are not photos (Stretch)

1. Inside a folder with such images, a grey note: "You said 5 images in this folder are not
   photos. **See them**".
2. D-06 opens: "**Images you said are not photos, in *Downloads***". Same list as D-05, but each
   row has only **Show** and **It's a photo**.
3. **It's a photo** works exactly as in UX-10. Rows left alone stay as they are.

### UX-12: Make an album

1. The user presses **New album** in the side bar.
2. D-02 asks: "**New album.** What would you like to call it?" with a text box and **Cancel**,
   **Make album**.
   - **Make album** is greyed out while the box is empty (or holds only spaces).
   - If the name is the same as an existing album's, **Make album** is greyed out and M-21 shows
     under the box: "You already have an album called *Holiday*." (owner decision, Q-04).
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
6. The user picks *Holiday*. Selecting stops (owner decision, Q-11). M-02: "Added 12 photos to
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
   **Select**, **Rename album**, **Delete album**, and the photos, newest taken first (owner
   decision, Q-03).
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
- **Photos deleted from the computer** simply disappear from the album.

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

### UX-18: Photos change while Photopher is open

1. Another program adds, changes or deletes photos in a folder Photopher uses (for example, the
   user copies 500 photos from a phone).
2. The busy sign appears over whatever screen the user is on. If it lasts more than about a
   second, the panel replaces it: "**Please wait: Photopher is updating for photos that were
   added or changed.** 120 of about 500".
3. All controls are greyed out (3.4). The screen stays as it is (including a photo open large, a
   selection, or an edit in progress) and updates as photos are found.
4. When it finishes, the user is exactly where they were, with the same photo open, the same
   selection and the same unsaved edit.

Exceptions after the lock:
- **The photo open large was removed:** the user is taken back to **where the photo was opened
  from**, which is where its Back button would have gone: its group in My photos, the album
  (the photo has left the album too), or the search results (it has dropped out of them).
  M-06 is shown (with "Your unsaved changes to it are gone." if it was being edited).
  *Reason:* for the user, "the group the photo was in" (REQ-SCAN-26) is the set they opened
  it from.
- **Several things at once** (for example M-06, M-07 and M-18 together): the notices are
  stacked in the order given in 3.5, each with its own OK.
- **Selected photos were removed:** they leave the selection and M-07 is shown.
- **The group the user was in no longer exists** (for example all photos in a month were
  deleted): the user is taken up to the nearest level that still exists, and M-18 is shown
  (owner decision, Q-07). The same applies to the group a removed open photo belonged to.
- **Changes Photopher makes itself** (applying an edit, saving a copy, Stretch) show the same
  busy sign and panel with "**Please wait: Photopher is saving your changes.**"

### UX-19: A folder can't be reached (drive unplugged, or folder gone)

1. The user unplugs a USB drive holding *Photos*.
2. Its photos stay where they were in groups and albums, faded, each with "Can't reach".
3. Banner M-08 appears at the top of My photos and the Folders screen.
4. In the Folders screen, the folder's row says "**Can't be reached right now**" in bold.
5. Opening one of its photos shows M-09 in place of the photo (UX-08). **Copy picture** is
   greyed out with "Can't reach this photo right now." on the line under the button row (M-24);
   Ctrl+C shows M-11 (UX-09).
6. When the user plugs the drive back in, the photos go back to normal and the banner goes away.
   Albums are unchanged.

Variations:
- **The folder was deleted or renamed, not unplugged:** this is treated the same way
  (REQ-SCAN-10, REQ-SCAN-23): it stays "can't be reached". The Folders screen's banner adds
  "If you no longer have it, you can stop using it below." and the user can press **Stop using
  this folder** (UX-05).
- **The app starts while the drive is unplugged:** same as above, after the startup check.

### UX-20: Some files or folders could not be read

1. A scan finishes having skipped a damaged file and a folder it was not allowed to open.
2. M-05: "Finished. Some files or folders could not be read, so they are not shown." **See
   which**, **OK**.
3. **See which** opens D-10, "**Some items were skipped**". Each row shows the **file or folder
   name** in normal text, its **place** in small grey text underneath, and the reason:
   - **scan-01.jpg** · *C:\Users\Mum\Pictures\Old* · "This file seems to be damaged."
   - **Private** · *C:\Users\Mum\Pictures* · "Photopher isn't allowed to open this folder."
   - and at the end: "Nothing has been changed. If you fix these, Photopher will find them next
     time it checks your folders."
4. The same **See which** link stays on the Folders screen, as "Some items were skipped the
   last time Photopher checked your folders", until a check finds nothing to skip.

**Rule for damaged files:** a file that can't be read when it is scanned is **skipped** (not
shown, listed here). A photo whose preview was made but whose full picture can't be read later
stays as a tile and shows M-10 when opened (UX-08, UX-21).

### UX-21: A photo can't be opened or copied

Covered in UX-08 and UX-09: a photo that was found but can't be read now shows M-10 in the photo
view; its Copy button is greyed out with the reason on the line under the button row (M-24),
and Ctrl+C shows M-11. The app
does not crash and the rest of the app keeps working
(REQ-SCAN-11).

### UX-22: Change preview quality

1. In Settings, **Preview quality** shows three large choices:
   - **Smaller**: "Uses less space on your computer. Previews look a little less sharp."
   - **Normal (recommended)**: "A good balance." Selected the first time.
   - **Sharper**: "Previews look sharper. Uses more space on your computer."
2. The user clicks **Sharper**. D-09 asks: "**Change preview quality?** Photopher will remake
   the small previews of all your photos. This can take a while, and you won't be able to look
   at your photos until it has finished." Buttons: **Cancel**, **Change quality**.
3. **Change quality** starts the lock **on the Settings screen** (3.4): "**Please wait:
   Photopher is remaking your previews.**" The Settings screen stays visible, greyed out, with
   **Sharper** now chosen.
4. When it finishes, the user is still on Settings, and every control works again.
5. **Cancel** leaves the quality as it was.

### UX-23: Larger text and high contrast

1. In Settings, **Text size** has two large choices: **Normal** and **Larger** (owner decision,
   Q-15). The change takes effect straight away across the whole app.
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
  scan lock.
- **Between runs.** If the computer's setting changed while Photopher was closed, the app
  follows the new setting when it next opens.
- **The user's own choice wins.** Once the user has pressed a different choice for Text size
  (or for High contrast) in Settings, that choice stays as set, including after closing and
  reopening Photopher, and later changes on the computer no longer affect it. The other choice
  carries on following the computer until the user changes that one too.
- **What Settings says.** Under each heading, one short line: "This starts the same as your
  computer's own setting. If you change it here, Photopher keeps your choice." It is shown
  only where the computer has the matching setting. Where it has none, the choice starts
  **Off** / **Normal** and only the user's choice applies.
- There is no button to go back to following the computer (section 3.7).

### UX-24: Search for photos by what is in them (AI edition, Stretch)

1. The user types "cat" in the search box and presses **Search** (or Enter).
2. The content shows S-08: "**Photos of "cat"**" with the number found, best matches first,
   **Select**, and **‹ Back to *where the user was***.
3. Only photos that are a **good match** are shown (a fixed level, the same for every search;
   owner decision, Q-02).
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
   window is closed during a scan lock; it is the only dialog allowed during a lock (3.4).

### UX-26: Save an edited copy (Stretch)

1. In Edit, the user presses **Save as a copy**.
2. The lock runs ("Please wait: Photopher is saving your changes."), usually briefly.
3. M-12 explains where the copy is and that it is in the same albums as the original. The copy
   is in the top-level group **Photopher copies** when shown by Folder. The user goes back to
   the photo view of the original, with no changes pending.

### UX-27: Change the original (Stretch)

1. In Edit, the user presses **Change the original…**. This button **is not shown at all** for
   kinds of file where changing the original can't be done safely; then only **Save as a copy**
   is offered (REQ-EDIT-05).
2. D-12: "**Change your original photo?** This will change the photo file *IMG_1234.JPG* on your
   computer, in *Pictures › Christmas 2019*. This can't be undone in Photopher. If you'd rather
   keep the original as it is, press Cancel and choose **Save as a copy**." Buttons: **Cancel**,
   **Change my original**.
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
  not saved." (REQ-EDIT-05: the user is told in plain words.)

### UX-28: Empty states (catalogue)

| Where | When | What the user sees |
|---|---|---|
| My photos | No folders chosen | "No photos yet. Tell Photopher which folder your photos are in." **+ Add a folder** |
| My photos | Folders chosen, nothing found | "We didn't find any photos in your folders…" **+ Add another folder** |
| Inside a folder | Only left-out images | Yellow note with **Check them**, then "There are no photos in this folder." |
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
   there all the time, whatever the pointer does.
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
     dismisses it.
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
  explanation's words are the same ("photo" covers videos, section 7). Owner decision (Q-18).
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
- **A scan lock starts** (for example another program adds photos): the user **stays in full
  window mode**, on the same photo (3.4).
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
  - Owner decision (Q-18): REQ-BROWSE-10 allows the busy sign and panel in full window mode.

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
- **While selecting or editing:** Settings can't be opened (3.3, 4.2 rule 7), as before.

---

## 6. Progress panel headings (scan lock kinds)

| Kind of lock | Heading | Second line |
|---|---|---|
| First scan | Please wait: Photopher is looking for your photos. | Finding photos and making small previews of them. You can look around once this is finished. |
| Startup check | Please wait: Photopher is checking your folders for changes. | You can look around once this is finished. |
| Folder added | Please wait: Photopher is looking for photos in *Holidays*. | You can look around once this is finished. |
| Changes noticed | Please wait: Photopher is updating for photos that were added or changed. | You can look around once this is finished. |
| Edit saved (Stretch) | Please wait: Photopher is saving your changes. | You can look around once this is finished. |
| Preview quality change | Please wait: Photopher is remaking your previews. | You can look around once this is finished. |

The panel always shows a number as well as the bar, written as "**1,250 of about 8,000**", so the
user can see it moving even when the bar moves slowly. ("About", because the total may still be
growing while folders are being looked through.)

Before the panel appears (the first second or so), only the busy sign shows: a small spinning
circle with the words "Please wait", in the middle of the content area.

---

## 7. Wording guide

Approved by the owner in the Step 2 review (Q-13).

| Use | Don't use | Notes |
|---|---|---|
| folder | directory, path, location (as a noun on its own) | |
| place on your computer / "in *C:\Users\Mum\Pictures*" | path, file path | Full places are shown in small grey text, never as the only label. |
| photo | image file, asset, item, media | "Photo" also covers videos, except where "video" is clearer ("Copy video"). |
| image | | Only for things that are *not* (yet) counted as photos: "images left out". |
| left out | filtered, excluded, hidden | "12 images left out". |
| It's a photo / Not a photo | include / ignore / whitelist | Button labels in the review dialog. The requirement word "ignored" appears to the user as "images you said are not photos". |
| preview | thumbnail, cache | "Preview quality", "making small previews". |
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
| Stop using this folder | track, untrack, watch, index | "Photopher looks in these folders." |
| Folders (side bar) | Tracked folders, Sources, Library | |
| can't be reached right now / Can't reach | unavailable, offline, missing | |
| stored only online | cloud-only, online-only, placeholder | OneDrive note. |
| damaged | corrupt, invalid, unreadable | "This file seems to be damaged." |
| isn't allowed to open | permission denied, access denied | |
| Please wait: Photopher is looking for … | scanning, indexing, processing | "Look" and "check" are used instead of "scan". |
| Larger text / High contrast | accessibility, scaling, theme | |
| your computer's own setting | system setting, OS setting, accessibility setting | Settings line under Text size and High contrast. |
| Normal | Default | The middle preview quality and the normal text size. |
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
| T-12 | Every lock, however short, greys out the window and shows a busy sign at once; the panel follows after about a second | A completely seamless feel for one-photo changes | Required by the amended REQ-NFR-USE-06. The busy sign is small, so short locks no longer flash a large panel. |
| T-13 | The side bar is greyed out while editing ("Finish editing first") | Free movement while editing | Fewer ways to leave Edit means fewer places to lose unsaved changes; every remaining way out asks first. |
| T-14 | In full window mode, **Leave full window** is always on screen, in words | A completely clean, photo-only screen | Required (REQ-BROWSE-10); recorded so the owner sees the cost. The way out is never hidden. |
| T-15 | The first/last notice has an **OK** button and never fades on a timer | A lighter notice that vanishes by itself | Same rule as every message (T-04); a slow reader still sees it, and OK shows how to get rid of it. |

---

## 9. Requirement coverage

Every requirement in `docs/01-requirements.md`, with the flows and screens that satisfy it.
"Not user-facing" means the requirement has no screen or flow of its own; its effect is
covered elsewhere or it is about the build, code or tests.

| Requirement | Flows | Screens / dialogs |
|---|---|---|
| REQ-SCAN-01 | UX-01, UX-04 | S-01, S-06, D-13, M-19 |
| REQ-SCAN-02 | UX-01 | S-01 |
| REQ-SCAN-03 | UX-04 | Top bar (3.1), S-06 |
| REQ-SCAN-04 | UX-01, UX-04 (no whole-computer option exists anywhere) | S-01 |
| REQ-SCAN-05 | UX-06 | S-02 |
| REQ-SCAN-06 | UX-02, UX-08 (wording: "JPEG, PNG and some other kinds") | S-02, S-03 |
| REQ-SCAN-07 | UX-02, UX-10 | S-02, D-05 |
| REQ-SCAN-08 | UX-03 | S-10 |
| REQ-SCAN-09 | UX-18 | S-10 |
| REQ-SCAN-10 | UX-18, UX-15, UX-19 | S-02, S-04 |
| REQ-SCAN-11 | UX-20, UX-21, UX-29 | D-10, M-10, M-24 |
| REQ-SCAN-12 | UX-04, UX-05 | S-06, D-08 (nested variant), D-13 |
| REQ-SCAN-13 | Not user-facing (no action offers it); UX-05 wording | — |
| REQ-SCAN-14 (Stretch) | UX-02, UX-08 (RAW photos behave as photos) | S-02, S-03 |
| REQ-SCAN-15 (Stretch) | UX-08, UX-09 | S-02, S-03 |
| REQ-SCAN-16 | UX-01 | S-01 |
| REQ-SCAN-17 | Not user-facing | — |
| REQ-SCAN-18 | UX-19 (no "find it" action exists) | — |
| REQ-SCAN-19 | UX-20 | M-05, D-10, S-06 |
| REQ-SCAN-20 | UX-10, UX-06 | S-02, D-05 |
| REQ-SCAN-21 (amended: albums not restored, photo choices remembered on re-adding) | UX-05 | S-06, D-08, M-16 |
| REQ-SCAN-22 | UX-04 (OneDrive note) | S-06 |
| REQ-SCAN-23 | UX-19, UX-08, UX-09, UX-29 | M-08, M-09, M-24, S-06 |
| REQ-SCAN-24 | UX-04 | D-07 |
| REQ-SCAN-25 | UX-10 | D-05 |
| REQ-SCAN-26 | UX-02, UX-03, UX-04, UX-18, UX-22, UX-26, UX-27, UX-29 (lock in full window mode); section 3.4 | S-10, S-11 |
| REQ-SCAN-27 | UX-04, UX-05, UX-06 | S-02, D-08 |
| REQ-SCAN-28 (Stretch) | UX-11 | D-06 |
| REQ-BROWSE-01 | UX-06, UX-07 | S-02 |
| REQ-BROWSE-02 | UX-08, UX-29 (removed photo in full window mode) | S-03 |
| REQ-BROWSE-03 | UX-07 | S-02 |
| REQ-BROWSE-04 | UX-07, UX-08 ("Date not known") | S-02, S-03 |
| REQ-BROWSE-05 | UX-07 | S-02 |
| REQ-BROWSE-06 (amended: arrow keys) | UX-08 ("Arrow keys"), UX-15, UX-24, UX-29; 4.2 rules 6 and 9 | S-03, S-11 |
| REQ-BROWSE-07 | UX-08 | S-03 |
| REQ-BROWSE-08 (Stretch) | UX-08, UX-29 (play/pause in full window mode) | S-03, S-11 |
| REQ-BROWSE-09 (Stretch) | UX-06 | S-02 |
| REQ-BROWSE-10 | UX-08 (Show in full window), UX-29; section 3.1; 4.2 rule 6 | S-03, S-11 |
| REQ-BROWSE-11 | UX-29 step 3, UX-30 | D-14 |
| REQ-BROWSE-12 | UX-29 steps 4 and 5; 4.2 rule 9 | S-11 |
| REQ-BROWSE-13 | UX-29 step 6 | M-23 |
| REQ-GROUP-01 | UX-06; section 3.2 | S-02 |
| REQ-GROUP-02 | UX-06; section 4.1 | S-02 |
| REQ-GROUP-03 | UX-07 | S-02 |
| REQ-GROUP-04 | UX-06 | S-02 |
| REQ-GROUP-05 | UX-06 | S-02 |
| REQ-GROUP-06 | UX-07 | S-02 |
| REQ-GROUP-07 | UX-07 | S-02 |
| REQ-GROUP-08 (Should) | UX-07 | S-02 |
| REQ-GROUP-09 | UX-07, UX-06 (copies tile in A to Z order) | S-02 |
| REQ-GROUP-10 | Merged into REQ-GROUP-08 | — |
| REQ-GROUP-11 | UX-06 | S-02 |
| REQ-GROUP-12 (Stretch) | UX-06, UX-26 | S-02 |
| REQ-GROUP-13 (Should) | UX-06 | S-02 |
| REQ-ALBUM-01 | UX-12, UX-13 | D-02, S-05, M-21 |
| REQ-ALBUM-02 | UX-12 (no way to nest exists) | S-05 |
| REQ-ALBUM-03 | UX-13 | D-01 |
| REQ-ALBUM-04 | UX-15 | S-03, M-03 |
| REQ-ALBUM-05 | UX-15 | S-04, S-05 |
| REQ-ALBUM-06 | Not user-facing (albums are simply still there); UX-19 | S-04 |
| REQ-ALBUM-07 | UX-14; section 3.3 | Selection bar |
| REQ-ALBUM-08 | UX-14 | D-01 |
| REQ-ALBUM-09 | UX-16 | D-03 |
| REQ-ALBUM-10 | UX-17 | D-04 |
| REQ-ALBUM-11 | UX-14 | S-02, S-04, S-08 |
| REQ-SHARE-01 | UX-09 (photos; videos copy the video file, Stretch) | S-03 (Copy picture / Copy video), M-01, M-11 |
| REQ-SHARE-02 | Withdrawn | — |
| REQ-SHARE-03 (Stretch) | UX-26 | M-12 |
| REQ-SHARE-04 | Withdrawn | — |
| REQ-SHARE-05 (Stretch) | UX-05, UX-26 | S-06 |
| REQ-SHARE-06 (Stretch) | UX-26 | M-12 |
| REQ-EDIT-01 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-02 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-03 (Stretch) | UX-25, UX-18 | S-09, D-11 |
| REQ-EDIT-04 (Stretch) | UX-25 | S-09 |
| REQ-EDIT-05 (Stretch) | UX-27 | D-12, M-13, M-14, M-20 |
| REQ-EDIT-06 (Stretch) | UX-26 | S-09, M-12 |
| REQ-AI-01 (Stretch) | UX-24 (no search box without AI) | Top bar |
| REQ-AI-02 (Stretch) | UX-02, UX-24 | S-10, S-08 |
| REQ-AI-03 (Stretch) | Not user-facing | — |
| REQ-AI-04 (Stretch) | UX-24 | S-08 |
| REQ-AI-05 (Stretch) | UX-24 | S-08 |
| REQ-SETTINGS-01 | UX-22 | S-07 |
| REQ-SETTINGS-02 | UX-03, UX-07, UX-23, UX-29 (don't show again kept), UX-30 | S-07, D-14 |
| REQ-SETTINGS-03 | UX-22 | D-09 |
| REQ-SETTINGS-04 | UX-30 | S-07 (Full window section) |
| REQ-NFR-PERF-01 to 05 | Not user-facing (targets); UX-02, UX-03 show progress during the slow parts; UX-10 (preview time) | S-10 |
| REQ-NFR-DISK-01 | UX-22 (quality choice wording) | S-07 |
| REQ-NFR-DISK-02 | Not user-facing | — |
| REQ-NFR-OFF-01 | No flow uses the internet; Settings "About" says so | S-07 |
| REQ-NFR-OFF-02 | Not user-facing | — |
| REQ-NFR-PLAT-01 to 10 | Not user-facing | — |
| REQ-NFR-USE-01 | All flows; section 7 | All |
| REQ-NFR-USE-02 | UX-01, UX-04, UX-07, UX-08, UX-09, UX-12, UX-13, UX-14, UX-29 (Show in full window and Leave full window always visible; the arrow keys, told about in D-14, are the keyboard way between photos, per REQ-BROWSE-12) | All |
| REQ-NFR-USE-03 | UX-05, UX-17, UX-27; section 2.2 (safe choice emphasised) | D-04, D-08, D-12 |
| REQ-NFR-USE-04 | Section 8 | — |
| REQ-NFR-USE-05 (Stretch) | UX-27 | D-12 |
| REQ-NFR-USE-06 | UX-02, UX-03, UX-18, UX-22, UX-29 (lock in full window mode); section 3.4 | S-10, S-11 |
| REQ-NFR-USE-07 (amended: starts and follows per REQ-NFR-USE-11) | UX-23 | S-07 |
| REQ-NFR-USE-08 (amended: starts and follows per REQ-NFR-USE-11) | UX-23 | S-07 |
| REQ-NFR-USE-09 | Section 7 | All |
| REQ-NFR-USE-10 | Not user-facing | — |
| REQ-NFR-USE-11 | UX-23 (following the computer's own settings); section 3.7 | S-07, and every screen's appearance |
| REQ-NFR-USE-12 | UX-08 ("Narrow window": second layout, button row always in view, only the area under the top bar scrolls); UX-29 (full window mode fits any window size, photo refitted on resize); section 3.7 (narrow layout decisions). Scrolling is allowed in content areas (group, album, search, Folders, Settings) and in the photo view below its top bar; the top bar, selection bar and full window controls do not scroll. No size in `ux.md` needs more than 1024 × 640; how the top bar and selection bar fit at that size is for the visual design | S-02 to S-11, all dialogs |
| REQ-NFR-SAFE-01 | UX-05, UX-17, UX-27 (wording reassures) | — |
| REQ-NFR-SAFE-02 | Not user-facing | — |
| REQ-NFR-SAFE-03 (Stretch) | UX-27 | M-14, M-20 |

---

## 10. Open questions

### 10.1 Closed in the Step 2 review (round 1)

| ID | Requirement | Question | Outcome |
|---|---|---|---|
| Q-01 | REQ-SCAN-16, 02 | Can suggestions start ticked? | **Owner decision:** nothing ticked; the user says yes to each suggestion. (UX-01) |
| Q-02 | REQ-AI-04, 05 | What counts as "nothing matches"? | **Owner decision:** only matches above a fixed "good match" level are shown; when none, say nothing matched. (UX-24) |
| Q-03 | REQ-ALBUM-05, REQ-GROUP-09 | Order of photos in an album, and of albums | **Owner decision:** photos newest taken first (as everywhere, REQ-GROUP-09); albums A to Z. (UX-12, UX-15) |
| Q-04 | REQ-ALBUM-01, 09 | Album name rules | **Owner decision:** names can't be empty or the same as another album's. (UX-12, UX-16, M-21) |
| Q-05 | REQ-SCAN-22 | Tell the user about files stored only online? | **Owner decision:** yes, a short note on the Folders screen. (UX-04, S-06) |
| Q-06 | REQ-SCAN-21, 20, 25 | Are photo / not-a-photo choices remembered after stopping and re-adding a folder? | **Owner decision, now in REQ-SCAN-21 (amended):** yes, the choices are remembered; photos do not go back into their albums; D-08 says both. (UX-05) |
| Q-07 | REQ-SCAN-26 | The group being viewed is emptied during a lock | **Owner decision:** go up to the nearest level that still exists and explain why. (UX-18, M-18) |
| Q-08 | REQ-SCAN-26, 08 | Closing during a lock | **Owner decision:** allowed, no warning; the next startup check carries on. (UX-02, 3.4) |
| Q-09 | REQ-SCAN-26, REQ-NFR-USE-06 | Short locks flashing the panel | **Withdrawn:** replaced by the amended requirements (busy sign at once, panel after about a second). (3.4, T-12) |
| Q-10 | REQ-SCAN-23 | A deleted tracked folder | **Answered by the requirements** (REQ-SCAN-10, 23): it stays "can't be reached". (UX-19) |
| Q-11 | REQ-ALBUM-07, 08 | Does selecting stop after Add to album? | **Owner decision:** yes, with Undo (which also brings the selection back). (UX-14, 3.3) |
| Q-12 | REQ-ALBUM-04, 08 | Taking photos out of an album only one at a time | **Answered by the requirements** (REQ-ALBUM-08 and section 4): adding is the only action on a selection; taking out is one at a time. (UX-15) |
| Q-13 | REQ-NFR-USE-01 | Word list | **Owner decision:** approved as is. (Section 7) |
| Q-14 | REQ-SCAN-25 | Is marking an image as a photo a scan lock? | **Answered by the requirements** (section 1.5): no lock; the preview must appear within REQ-NFR-PERF-02's time. (UX-10) |
| Q-15 | REQ-NFR-USE-07 | How many larger text sizes? | **Owner decision:** one: "Normal" and "Larger". (UX-23) |
| Q-16 | REQ-EDIT-03, REQ-SCAN-26 | Closing the window during a lock with unsaved edits | **UX decision, accepted by the owner's reviewer (Step 2 review, round 2):** the "Close Photopher without saving?" dialog (D-11 variant) still appears, as the only dialog allowed during a lock. (3.4, UX-25) |
| Q-17 | REQ-SHARE-01, REQ-SCAN-15 | What does "Copy video" put on the clipboard? | **Owner decision (Step 2 review, round 2), REQ-SHARE-01 amended:** the video file itself, not a picture, so pasting it into an email or chat sends the video. The button reads "Copy video". (UX-09, S-03) |

### 10.2 Closed in the Step 2b review

| ID | Requirement | Question | Outcome |
|---|---|---|---|
| Q-18 | REQ-BROWSE-10, REQ-SCAN-26, REQ-NFR-USE-06, REQ-BROWSE-08 | REQ-BROWSE-10 listed the only things that can be on screen in full window mode, without (a) the busy sign and progress panel that every scan lock needs, or (b) a video's **Play** / **Pause** control (Stretch). Can these also appear in full window mode? | **Owner decision (Step 2b review), REQ-BROWSE-10 amended:** yes to both. During a scan lock the user stays in full window mode with the busy sign and progress panel shown; a video (Stretch) has a play/pause control. The design already matched (UX-29, 3.4). |

### 10.3 Still open

None.
