# Photopher: Requirements (Step 1)

> **What this document is.** The requirements for Photopher, taken from the owner's brief
> (`docs/00-brief.md`), the product principles in `CLAUDE.md`, and the owner's review
> decisions. It says **what** the app must do. It does not say **how**. Every requirement gives
> its source. "Owner decision (OQ-nn)" means the owner's answer to open question OQ-nn; the
> question and answer are in the decision log (see below). Other owner decisions name the review
> they were made in, for example "Owner decision, Step 2b review".
>
> Where an owner decision differs from the brief, **the owner decision wins**. Each such
> requirement says so in its source line, and section 5.1 lists every override.
>
> This document is complete on its own. How each decision was reached is recorded separately in
> `docs/01-requirements-decisions.md`, which later steps do not need to read.
>
> IDs are stable. Withdrawn or merged requirements keep their ID and say so.

## Contents

| Section | Requirement IDs |
|---|---|
| 1. Purpose and users (1.1–1.7, including 1.5 Terms) | none |
| 2.1 SCAN: choosing folders, finding photos, keeping up to date | REQ-SCAN-01 to 33 (22 withdrawn) |
| 2.2 BROWSE: seeing and choosing how to sort | REQ-BROWSE-01 to 13 |
| 2.3 GROUP: groups and moving through them | REQ-GROUP-01 to 13 |
| 2.4 ALBUM: user-made collections | REQ-ALBUM-01 to 11 |
| 2.5 SHARE: the clipboard and the copies folder | REQ-SHARE-01 to 06 |
| 2.6 EDIT: rotate and crop (stretch) | REQ-EDIT-01 to 06 |
| 2.7 AI: offline tagging and search (stretch) | REQ-AI-01 to 05 |
| 2.8 SETTINGS | REQ-SETTINGS-01 to 04 (01 and 03 withdrawn) |
| 3.1 Performance and scale | REQ-NFR-PERF-01 to 05 |
| 3.2 Disk use | REQ-NFR-DISK-01 to 02 |
| 3.3 Offline | REQ-NFR-OFF-01 to 02 |
| 3.4 Platforms and distribution | REQ-NFR-PLAT-01 to 10 |
| 3.5 Ease of use for a non-technical user | REQ-NFR-USE-01 to 12 |
| 3.6 Safety of originals | REQ-NFR-SAFE-01 to 03 |
| 3.7 When the app itself goes wrong | REQ-NFR-REL-01 to 02 |
| 4. Out of scope | none |
| 5. Traceability summary (5.1 owner overrides of the brief) | none |
| 6. Open questions | OQ-44, OQ-46 (OQ-45 closed) |

---

## 1. Purpose and users

### 1.1 Purpose

Photopher is a desktop app that lets a person **quickly find, browse and sort the photos that
are already on their computer**. It finds photos in the folders the user chooses. It tells real
photos apart from other images such as icons and screenshots. It groups photos by date, folder,
camera and country, lets the user collect photos into albums, and lets them copy a photo to the
clipboard to paste it somewhere else. In the AI edition, the user can also search photos by
what is in them (for example "cat").

Photopher **tracks photos where they are**. It never moves or reorganises the user's files. It
works **entirely offline**. The user downloads it once, and it never needs the internet again.

Photopher works with **local folders only**: folders on this computer, or on a drive plugged
into it. Folders kept in sync with an online service (for example OneDrive) are **not
supported** (Owner decision, Step 3 review). As a safety net only, the app never opens a file
stored only online, and treats such a file as if it were not there (REQ-SCAN-30), so it never
causes a download.

### 1.2 The user

- **Non-technical**, for example the owner's mother (brief §2.1).
- Can do everyday computer tasks: open an app, click, scroll, type a short name, and paste a
  picture into an email or document.
- Does not know most technical terms, such as metadata. **Does** understand basic folder
  navigation (a folder's name, going "up" a level). Knows that different files come in
  different formats, and recognises **PNG** and **JPEG**.
- Has photos **already on their computer**. The app must handle at least **10,000** of them,
  and 50,000 is a stretch goal (brief §1, §2.5; Owner decision (OQ-33)).
- Keeps them in places such as Pictures, Desktop and Downloads, where they sit among **other
  image files** that are not photos (brief §1 item 1, §2.3).
- Uses **Windows 11** (brief §1 item 7, §2.2; Owner decision (OQ-28)). macOS and Linux are a
  stretch goal (Owner decision, platforms).

### 1.3 What success looks like for the user

1. She can start using the app **without help**: it suggests where her photos probably are,
   and she says yes or no.
2. She sees **her photos, not clutter**: icons, screenshots and other non-photo images are left
   out, and she can check what was left out if she wants to.
3. She can **find a photo** (for example, "the ones from Christmas 2019" or "the ones in the
   Holidays folder") in a few clicks by going into groups. In the AI edition she can also
   search, for example for "cat".
4. She can **put photos into albums**, several at a time, and **copy a photo to the clipboard**
   to paste it somewhere, without worrying about breaking anything.
5. **Nothing of hers is ever lost or changed** unless she clearly asks for it and confirms.
6. The app **never needs the internet** and never surprises her.

### 1.4 Editions

There are two builds of the same app (brief §2.9):

- **Photopher**: no AI.
- **Photopher with AI**: the same app, plus offline AI tagging and search by tag.

Unless a requirement says otherwise, it applies to **both** editions.

### 1.5 Terms used in this document

| Term | Meaning |
|---|---|
| **Tracked folder** | A local folder the user has chosen for Photopher to look in, including all its subfolders except hidden and system folders (REQ-SCAN-29). Each has a friendly name the user gives it (REQ-SCAN-33). When grouping by folder, the outermost tracked folders are the top-level groups, shown by their friendly names. Below them, groups follow the real folders on disk (see REQ-SCAN-27). A tracked folder belongs to the drive it was on: a different drive in the same place is not that folder (REQ-SCAN-23). |
| **Friendly name** | The name the user gives a tracked folder, filled in at first with the folder's own name, or for the top of a drive with the drive's own name (its label), if it has one. The app uses it instead of a path or drive letter wherever it refers to that tracked folder (REQ-SCAN-33). It never renames anything on disk. |
| **Photo** | A supported image file inside a tracked folder that the app judges to be a photograph (REQ-SCAN-07), or that the user has marked as a photo (REQ-SCAN-25). Where a requirement says "photo", it also covers videos once the video stretch feature exists, unless it says otherwise. A photo is **its location plus its file**: the same file at another location, or a different file at the same location, is a different photo. A file edited by another program stays the same photo if its recorded date taken and camera are unchanged (REQ-SCAN-31). |
| **Missing photo** | A photo the app remembers that is not there any more, inside a tracked folder that can be reached: it was deleted, moved away, or became stored only online. It is not shown anywhere, but keeps its albums, choices and tags in case it comes back (REQ-SCAN-32). Different from an unavailable photo. |
| **Non-photo image** | An image file that is not a photograph, such as an icon, a piece of app or web graphics, or a screenshot. |
| **Filtered-out image** | A supported image file in a tracked folder that the app has judged to be a non-photo image. Also called a "left-out image". Left-out images are not shown in the groups; the user reviews them all in one place, the left-out images review (REQ-SCAN-20). |
| **Left-out images review** | The one place in the app where the user can see how many images were left out, review them all, listed by folder, and mark any as a photo or ignore it, one at a time or a whole folder at once (REQ-SCAN-20). Its name and look are left to the UX step. |
| **Ignored image** | A filtered-out image that the user has confirmed is not a photo (REQ-SCAN-20). |
| **Original** | The user's own file on disk, in the place it already was. |
| **Group** | A set of photos that share a value of the detail the user is grouping by (for example "2019", one folder, or one camera make). A group can contain its own photos and smaller groups (sub-groups). The top level of any grouping is the **root** group. Photos that belong to no group for the current grouping (for example, unknown date) sit loose at the top level, after all the top-level groups (REQ-GROUP-07). |
| **Album** | A named, user-made collection of photos. Albums are flat (no albums inside albums). A photo can be in many albums. |
| **Copies folder** | A folder in a fixed place, managed by Photopher, where every copy it makes is saved. Copies are made only by editing, so the copies folder exists only once the EDIT stretch feature does. It is always tracked, separately from the user's tracked folders. |
| **First scan** | The scan of the user's first tracked folders, the first time the app is used. If the user declines every suggestion, the first scan is the scan of the first folder they add later. |
| **Scan lock** | The time during which browsing is locked and a progress bar is shown (REQ-SCAN-26): the first scan, the startup rescan, scanning a folder added later, looking for new photos when the user asks (REQ-SCAN-09), checking a folder that has become reachable again (REQ-SCAN-23), and taking in changes Photopher makes itself, such as applying an edit or saving an edited copy. |
| **Looking for new photos** | The plain, always-available action with which the user asks the app to check every reachable tracked folder for added, changed and removed photos (REQ-SCAN-09). The app does not notice such changes on its own while it is running. Its wording is left to the UX step. |
| **Copy** | A new file that Photopher made in the copies folder from an edited photo. Once made, it is a separate photo in its own right. |
| **Pending edit** | A rotate or crop the user has made in Photopher that has not been written to any file yet. Pending edits do not need to last beyond the editing session. |
| **Apply in place** | Writing a pending edit into the original file, after the user confirms. |
| **Thumbnail** | A small preview picture of a photo that the app keeps so it can show many photos quickly. |
| **Unavailable photo** | A photo in a tracked folder that cannot be reached right now (for example, its USB drive is unplugged, or a different drive is plugged in under the same drive letter). It is still shown, marked as unavailable. See REQ-SCAN-23. |
| **File stored only online** | A file that the computer's operating system marks as kept only with an online service (for example OneDrive), with no copy of its contents on this computer. Opening it would make the computer download it. Photopher treats such a file as if it were not there (REQ-SCAN-30). A photo that becomes stored only online is a missing photo (REQ-SCAN-32): hidden but not forgotten. |
| **Selection** | A set of photos the user has picked to act on together. See REQ-ALBUM-07. |
| **Tag** | In the AI edition, what the app has worked out about what is in a photo, so that the photo can be found by searching for a word or short phrase (for example "cat"). There is no fixed list of tag words. |

### 1.6 Priorities

| Priority | Meaning |
|---|---|
| **Must** | Part of the core product the owner asked for. The app is not acceptable without it. |
| **Should** | Expected, but could follow the first release if necessary. |
| **Stretch** | The owner has explicitly marked it as a stretch goal. Each one is a separate, lower-priority feature. |

Where an owner decision brought in new behaviour without giving it a priority, the requirement
takes the priority of the feature it belongs to, and says "priority follows REQ-…".

### 1.7 How some requirements are tested

- **Performance** (REQ-NFR-PERF-*) and **pasting from the clipboard** (REQ-SHARE-01) are
  **tested manually by the owner**, not by automated tests (Owner decision (OQ-18, OQ-26)).
- The **reference computer** for manual performance tests is a **mid-range laptop about 10 years
  old, with 2 CPU cores (4 threads) and an SSD**, running Windows 11 (Owner decision (OQ-26);
  Owner decision, Step 3 review).

---

## 2. Functional requirements

### 2.1 SCAN: choosing folders, finding photos, keeping up to date

#### REQ-SCAN-01: Choose folders to track
- **Statement.** The app shall let the user choose which folders it tracks.
- **Priority.** Must · **Source.** Brief §1 item 1, §2.3; Owner decision (OQ-05)
- **Acceptance criteria.**
  - The user can add a folder by picking it, without typing a folder path.
  - After a folder is added, the photos in it appear in the app without restarting.
  - The app does not look at any folder the user has not chosen, apart from checking whether
    the suggested folders in REQ-SCAN-02 exist, and (once the EDIT stretch feature exists) the
    copies folder (REQ-SHARE-05).
  - The user gives each folder a friendly name when adding it (REQ-SCAN-33).
  - The user can see a list of the folders that are currently tracked, by their friendly names
    (REQ-SCAN-33).
  - While a newly added folder is being scanned, browsing is locked and progress is shown
    (REQ-SCAN-26).

#### REQ-SCAN-02: Suggest likely photo folders
- **Statement.** The app shall suggest folders that are likely to contain the user's photos.
- **Priority.** Must · **Source.** Brief §2.3; Owner decision (OQ-32: no phone-backup
  suggestions, which **overrides** brief §2.3 "phone-backup folders"); Owner decision, Step 3
  review (local folders only: no OneDrive suggestion, which **overrides** brief §2.3
  "OneDrive")
- **Acceptance criteria.**
  - Suggestions are drawn from the user's Pictures, Desktop and Downloads folders, where they
    exist on this computer.
  - No phone-backup folders are suggested beyond these, and the OneDrive folder is not
    suggested (section 1.1).
  - A folder that does not exist on this computer is never suggested.
  - Suggestions are offered when the app is first used. The user does not need to have read any
    instructions to understand them.
  - Each suggestion comes with its friendly name filled in (REQ-SCAN-33).
- **See also.** REQ-SCAN-16 (the user decides on each suggestion).

#### REQ-SCAN-03: Adding a folder is easy at any time
- **Statement.** The app shall let the user add another folder to track at any time, not only
  the first time the app is used.
- **Priority.** Must · **Source.** Brief §2.3 ("Adding a new folder must be easy"); Owner
  decision (OQ-05)
- **Acceptance criteria.**
  - From the app's normal browsing state, the user can start adding a folder directly, without
    first going into an advanced or settings area.
  - A non-technical tester can add a folder on their first try, without help.
  - "Any time" means any time the user can browse. The user cannot add a folder during a scan
    lock (REQ-SCAN-26).

#### REQ-SCAN-04: Never scan whole drives by the app's own choice
- **Statement.** The app shall never scan a whole drive by its own choice.
- **Priority.** Must · **Source.** Brief §2.3, §2.10; Owner decision (OQ-08)
- **Acceptance criteria.**
  - The app never offers "scan the whole computer" or "scan this drive" as an option.
  - The app never starts scanning any drive or folder the user has not chosen.
  - If the user picks the top of a drive themselves, REQ-SCAN-24 applies.
  - See also REQ-SCAN-17 (no reading outside tracked folders).

#### REQ-SCAN-05: Subfolders are included
- **Statement.** The app shall include photos in all subfolders of a tracked folder, except
  hidden and system folders.
- **Priority.** Must · **Source.** Brief §2.6 (browsing by "the folder hierarchy"); Owner
  decision, Step 3 review (hidden and system folders)
- **Acceptance criteria.**
  - A photo several levels down inside a tracked folder appears in the app.
  - Hidden and system folders, and everything inside them, are skipped (REQ-SCAN-29).

#### REQ-SCAN-06: Supported file types
- **Statement.** The app shall recognise JPEG, PNG, HEIC and WebP image files.
- **Priority.** Must · **Source.** Brief §2.3
- **Acceptance criteria.**
  - A sample photo in each of the four formats appears in the app and can be viewed.
  - Files are recognised whatever the letter case of their file name ending (for example
    `.jpg` and `.JPG`).
  - Files of other types (other than the stretch formats in REQ-SCAN-14 and REQ-SCAN-15, once
    those are built) do not appear.

#### REQ-SCAN-07: Tell photos apart from other images
- **Statement.** The app shall show photographs and leave out non-photo images such as icons,
  user-interface graphics and screenshots.
- **Priority.** Must · **Source.** Brief §1 item 1, §2.3; Owner decision (OQ-03)
- **Acceptance criteria.**
  - The filter is **best effort** for now. It will be refined after user testing.
  - An image whose own recorded details show it was taken by a camera or phone is shown as a
    photo.
  - Typical icons and interface graphics are left out.
  - Screenshots are left out like other non-photo images. They never appear among photos, and
    are counted and listed for review with the other left-out images (REQ-SCAN-20).
  - The user can review what was left out and correct mistakes (REQ-SCAN-20, REQ-SCAN-25).
  - Copies made by Photopher are never left out by the filter (REQ-SHARE-05, Stretch as part
    of EDIT).

#### REQ-SCAN-08: Rescan when the app starts
- **Statement.** The app shall rescan all tracked folders each time it starts.
- **Priority.** Must · **Source.** Brief §2.3; Owner decision (OQ-10)
- **Acceptance criteria.**
  - A photo added to a tracked folder while the app was closed appears after the app starts.
  - A photo deleted while the app was closed no longer appears after the app starts.
  - A photo changed while the app was closed (for example, rotated by another program) is
    shown in its changed form after the app starts.
  - While the startup rescan runs, browsing is locked and progress is shown (REQ-SCAN-26,
    REQ-NFR-USE-06).
  - A photo changed in place while the app was closed is the same photo, keeping its albums,
    or a different photo, as REQ-SCAN-31 says.
  - A photo deleted while the app was closed is remembered as a missing photo (REQ-SCAN-32).

#### REQ-SCAN-09: Look for new photos when asked
- **Statement.** While running, the app shall take in photos added to, changed in or removed
  from tracked folders only at set times: when the user asks it to look for new photos, and when
  a tracked folder becomes reachable again. It shall not notice such changes on its own.
- **Priority.** Must · **Source.** Brief §2.3; Owner decision (OQ-05, OQ-10, OQ-26, OQ-41);
  Owner decision, Step 3 review (no live watching of folders), which **overrides** brief §2.3
  "watch tracked folders live"
- **Acceptance criteria.**
  - **No live watching.** While the app is running, a change another program makes in a tracked
    folder (a photo copied in, changed or deleted) is **not** shown on its own. It is shown after
    the next of:
    - the user asking the app to look for new photos (below);
    - the folder becoming reachable again, for example its drive being plugged in
      (REQ-SCAN-23);
    - the next start of the app (REQ-SCAN-08).
  - **Looking for new photos.** The user can ask the app to look for new photos at any time they
    can browse. The action is visible, in plain words, and always available, without going into
    a settings or advanced area (wording left to the UX step).
  - It checks every tracked folder that can be reached, fully, as the startup rescan does. After
    it:
    - a photo copied into a tracked folder appears;
    - a photo changed by another program is shown in its changed form, and is the same photo or
      a different one, as REQ-SCAN-31 says;
    - a photo deleted or moved away disappears and is remembered as a missing photo
      (REQ-SCAN-10, REQ-SCAN-32).
  - Looking for new photos is a scan lock (REQ-SCAN-26), with the same time limit as the startup
    rescan (REQ-NFR-PERF-03).
  - **Changes Photopher makes itself** (applying an edit in place, REQ-EDIT-05, and saving an
    edited copy, REQ-EDIT-06; Stretch) are still taken in straight away, without the user
    asking.
  - **A photo whose file has gone since the last check.** If the user tries something that needs
    a photo's file (for example opening it large, copying it to the clipboard or editing it) and
    the file is no longer there, or is now stored only online (REQ-SCAN-30), the app treats that
    photo as removed straight away, without waiting for the next check:
    - it becomes a missing photo and drops out of view (REQ-SCAN-32);
    - the removed-photo rules of REQ-SCAN-26 apply: the user is returned to the group it was
      in, it leaves the selection, any pending edit on it is dropped, and the app explains what
      happened in plain words;
    - this does not start a scan lock, and no other photo is checked.
  - If the photo's whole folder cannot be reached, REQ-SCAN-23 applies instead (the photo is
    marked as unavailable).
  - A photo whose file has changed since the last check is shown as the file now is when opened
    large. Whether it is still the same photo (REQ-SCAN-31), and its preview and details, are
    brought up to date at the next check.

#### REQ-SCAN-10: Missing photos simply disappear
- **Statement.** When a photo is deleted, or moved outside all tracked folders, the app shall
  stop showing it.
- **Priority.** Must · **Source.** Brief §2.4; Owner decision (OQ-10); Owner decision, Step 3
  review (what a photo is)
- **Acceptance criteria.**
  - A deleted photo disappears from every view in the app, including groups and albums.
  - A photo moved outside the tracked folders disappears in the same way.
  - Disappearing from view is not being forgotten. While its folder stays tracked, the photo is
    remembered as a missing photo and keeps its albums and choices (REQ-SCAN-32). If the same
    photo comes back to the same location (for example, restored from the Recycle Bin), it
    reappears in its albums with its choices.
  - A photo moved from one place to another inside the tracked folders appears at its new
    location **as a new photo** (REQ-SCAN-31). It is not in any of the albums the old one was
    in. The photo at the old location is remembered as missing, like a deleted one.
  - Whether a photo changed in place (not moved) is the same photo or a different one is decided
    by REQ-SCAN-31. Photopher's own apply in place (REQ-EDIT-05) always keeps the same photo.
  - If a whole tracked folder cannot be reached, REQ-SCAN-23 applies instead: its photos stay
    shown, marked as unavailable.
  - A photo that becomes stored only online is not deleted or moved, but it drops out of view
    and is remembered in the same way (REQ-SCAN-30, REQ-SCAN-32).
  - See also REQ-SCAN-18 (no attempt to find it).

#### REQ-SCAN-11: Bad files do not stop the scan
- **Statement.** The app shall carry on scanning when it meets a file it cannot read or a
  folder it is not allowed to open.
- **Priority.** Must · **Source.** Brief §2.1 (non-technical user); CLAUDE.md "no surprises"
- **Acceptance criteria.**
  - With a damaged image file in a tracked folder, all the other photos still appear.
  - With a subfolder the user has no permission to open, all photos in the other folders still
    appear.
  - The app does not crash or stop responding in either case.
  - See also REQ-SCAN-19 (telling the user), and REQ-NFR-REL-01 for failures in the app itself
    rather than in the user's files.

#### REQ-SCAN-12: Each photo appears once
- **Statement.** The app shall show each original file once, however the tracked folders
  overlap.
- **Priority.** Must · **Source.** Brief §1 item 3 ("the app just tracks where they are");
  Owner decision (OQ-34)
- **Acceptance criteria.**
  - Tracking both `Pictures` and `Pictures\Holidays` shows each photo in `Holidays` once, not
    twice.
  - Tracking `Pictures\Holidays` while `Pictures` is already tracked is allowed. It changes
    nothing that the user sees in the groups, and `Holidays` appears in the list of tracked
    folders, under the friendly name the user gave it (REQ-SCAN-33).
- **See also.** REQ-SCAN-27 (tracking does not decide grouping).

#### REQ-SCAN-13: Scanning never touches originals
- **Statement.** Scanning and tracking shall never move, rename, change or delete any file.
- **Priority.** Must · **Source.** Brief §1 item 3, §2.3
- **Acceptance criteria.** See REQ-NFR-SAFE-01 and REQ-NFR-SAFE-02.

#### REQ-SCAN-14: RAW camera files (stretch)
- **Statement.** The app shall recognise Canon CR2, Nikon NEF and Sony ARW RAW camera files as
  photos.
- **Priority.** Stretch (separate, low-priority feature) · **Source.** Brief §2.3; Owner
  decision (OQ-31)
- **Acceptance criteria.**
  - A sample RAW file of each of the three types (**Canon CR2**, **Nikon NEF**, **Sony ARW**)
    appears in the app and can be viewed.
  - Other RAW types (for example CR3 or DNG) do not appear.

#### REQ-SCAN-15: Videos (stretch)
- **Statement.** The app shall recognise MP4 video files in tracked folders and include them
  alongside photos.
- **Priority.** Stretch (separate, low-priority feature) · **Source.** Brief §2.3; Owner
  decision (OQ-31)
- **Acceptance criteria.**
  - A sample MP4 video appears in the app in groups and albums, like a photo.
  - Other video types do not appear.
  - Videos can be played (REQ-BROWSE-08) and are marked as videos (REQ-BROWSE-09).

#### REQ-SCAN-16: The user decides on each suggestion
- **Statement.** The app shall not track a suggested folder until the user accepts that
  suggestion.
- **Priority.** Must · **Source.** Brief §2.3 ("The user picks folders to track")
- **Acceptance criteria.**
  - No suggested folder is tracked until the user accepts it.
  - The user can accept some suggestions and decline others.

#### REQ-SCAN-17: No reading outside tracked folders
- **Statement.** The app shall not read files outside the tracked folders, its own storage and
  (once the EDIT stretch feature exists) the copies folder, except to check whether suggested
  folders exist.
- **Priority.** Must · **Source.** Brief §2.3 ("Never scan whole drives"), §2.10
- **Acceptance criteria.**
  - With file access monitored, the app opens no file outside the tracked folders, its own
    storage and the copies folder, apart from checking that suggested folders exist.

#### REQ-SCAN-18: No attempt to find missing photos
- **Statement.** The app shall not try to find where a missing photo went.
- **Priority.** Must · **Source.** Brief §2.4, §2.10
- **Acceptance criteria.**
  - The app does not ask the user to locate a missing file and does not search for it.

#### REQ-SCAN-19: Tell the user about skipped items
- **Statement.** The app shall tell the user, in plain words, when some files or folders could
  not be read.
- **Priority.** Must · **Source.** Brief §2.1 (non-technical user); CLAUDE.md "no surprises"
- **Acceptance criteria.**
  - After a scan that skipped a damaged file or a folder it was not allowed to open, the user
    can find out that some items were skipped.
  - The message uses plain words, with no technical error codes.

#### REQ-SCAN-20: Review left-out images in one place
- **Statement.** The app shall offer one place, the left-out images review (section 1.5), where
  the user can review every image in the tracked folders that the filter left out.
- **Priority.** Must (priority follows REQ-SCAN-07) · **Source.** Owner decision (OQ-03,
  OQ-06, OQ-37); Owner decision, Step 3 review (one central place; ignore a whole folder at
  once)
- **Acceptance criteria.**
  - **Always reachable.** The way into the left-out images review can be seen from the app's
    normal browsing state, whatever the grouping and wherever the user is, without hovering,
    right-clicking or going into a settings or advanced area. Like everything else, it cannot be
    used during a scan lock (REQ-SCAN-26).
  - **Says how many.** Next to the way in, the app says in plain words how many images are
    waiting for review (for example "12 images left out"), so the user can find out that images
    were left out without going in. When there are none, it says so in plain words, and the
    review stays reachable.
  - Every left-out image in a tracked folder is listed there. Left-out images never appear in
    the groups, and folder groups depend only on photos (REQ-GROUP-04).
  - **Listed by folder.** Images are listed under the folder that directly holds them. Each
    folder is shown by the friendly name of its outermost tracked folder (REQ-SCAN-33), followed
    by the real folder names below it, for example "Pictures › WhatsApp › Sent". Folders are in
    alphabetical order of these names, and the images in each folder by file name, A to Z.
  - Screenshots are among the images listed here (REQ-SCAN-07).
  - Each image is listed by file name.
  - For each image in the list, the user can see the image itself on request.
  - The app does not store thumbnails for filtered-out images. An image is only shown when
    the user asks to see it.
  - Each image in the list can be marked as a photo (REQ-SCAN-25) or ignored.
  - "Ignore" confirms the image is not a photo. It is no longer counted or listed for review,
    and this is remembered across scans. There is no extra confirmation step before ignoring.
  - Like every choice about an image, "ignore" stays with that image only while it keeps its
    identity (REQ-SCAN-31) and its folder stays tracked (REQ-SCAN-21).
  - After an image is marked as a photo or ignored, the count of images waiting for review goes
    down at once.
  - **Undo a single mark.** The user can undo marking an image as a photo or ignoring it
    straight away, at least until they leave the left-out images review. Undoing puts the image
    back to waiting for review, as if it had never been marked. How undo is offered is left to
    the UX step.
  - **Ignore a whole folder at once.** For each folder in the list, the user can mark all of
    that folder's images still waiting for review as not photos in one action. (After adding a
    big folder or a whole drive there may be hundreds of them.)
    - The result is exactly the same as ignoring each of those images one by one. Images in the
      folder that the user has already marked as photos are not affected, and neither are
      images in its sub-folders, which are listed as folders of their own.
    - Like single marks, it takes effect at once, with no scan lock, and the count goes down at
      once.
    - The user can undo it, which puts exactly those images back to waiting for review. This
      undo is part of this requirement (Must) and does not depend on REQ-SCAN-28 (Stretch).
    - The wording, and how undo is offered, are left to the UX step.
  - Ignored images can be seen again in the same place and marked as a photo (REQ-SCAN-28,
    Stretch).

#### REQ-SCAN-21: Stop tracking a folder
- **Statement.** The app shall let the user stop tracking a folder.
- **Priority.** Must (priority follows REQ-SCAN-01) · **Source.** Owner decision (OQ-07,
  OQ-34); Owner decision, Step 2 review; Owner decision, Step 3 review (stopping tracking
  forgets the folder; OQ-45 settled)
- **Acceptance criteria.**
  - After the user stops tracking a folder, its photos disappear from the app, unless they are
    still inside another tracked folder.
  - **The app forgets the folder completely.** Everything it knew about the photos and other
    images in it, including missing photos (REQ-SCAN-32), is gone: their albums, the user's
    choices about which images are photos and which are not (REQ-SCAN-20, REQ-SCAN-25,
    REQ-SCAN-28) and, in the AI edition, their tags.
  - The only exception is photos still inside another tracked folder. They keep everything.
  - **Tracking the folder again later is like tracking it for the first time.** Its photos are
    new photos: they are not in any albums, earlier choices are not applied, and the filter
    judges every image afresh (REQ-SCAN-07).
  - If any photo that would disappear is in an album, the app warns the user in plain words
    before going ahead. If the user cancels, nothing changes.
  - The warning counts only photos the user can see in the app: photos really on the computer,
    and photos marked as unavailable (REQ-SCAN-23). Missing photos (REQ-SCAN-32), including
    photos stored only online (REQ-SCAN-30), are not counted or mentioned. They leave their
    albums without being mentioned.
  - The warning says, in plain words, that the photos will leave their albums and will **not**
    go back into them if the folder is tracked again. Where the user has made choices about
    which of the folder's images are photos (REQ-SCAN-20, REQ-SCAN-25, REQ-SCAN-28), it also
    says that those choices will be forgotten.
  - The user can stop tracking a folder even while it cannot be reached (REQ-SCAN-23).
  - If both `foo` and `foo\bar` are tracked and the user stops tracking `foo`, `foo\bar` stays
    tracked and its photos stay in the app with everything the app knew about them.
  - No original file is moved, changed or deleted (REQ-NFR-SAFE-01).
  - The copies folder cannot be removed this way (REQ-SHARE-05).

#### REQ-SCAN-22: Leave out files stored only online *(Withdrawn)*
- **Status.** Withdrawn (Owner decision, Step 3 review). Photopher works with local folders
  only. Folders kept in sync with an online service (for example OneDrive) are not supported,
  so the leaving-out behaviour and the messages once described under this ID are not used
  (section 1.1, section 4). This ID is kept so earlier references still make sense.
- **See also.** REQ-SCAN-30, a separate, minimal safety net with nothing shown to the user: the
  app never opens a file stored only online.

#### REQ-SCAN-23: Folders that cannot be reached right now
- **Statement.** When a tracked folder cannot be reached (for example, its USB drive is
  unplugged), the app shall keep showing its photos, marked as unavailable.
- **Priority.** Must · **Source.** Owner decision (OQ-09); Owner decision, Step 3 review (a
  different drive in the same place is not the tracked folder; a folder is checked when it
  becomes reachable again)
- **Acceptance criteria.**
  - After unplugging a USB drive that holds a tracked folder, that folder's photos stay in
    their groups and albums, each clearly marked as unavailable.
  - **Checking when it comes back.** Whenever a tracked folder's drive is plugged in, or the
    folder otherwise becomes reachable again, the app checks that folder fully, as it does at
    startup (REQ-SCAN-08), without the user asking. This check is a scan lock (REQ-SCAN-26). It is
    one of the set times at which changes are taken in (REQ-SCAN-09).
  - Noticing that a folder has become unreachable or reachable again is not watching the folder
    for changes; the app does it without the user asking.
  - Plugging the drive back in makes the photos normal again, still in the same albums. A photo
    that was changed, deleted or moved while the drive was away is then handled as REQ-SCAN-10,
    REQ-SCAN-31 and REQ-SCAN-32 say.
  - **A tracked folder belongs to the drive it was on.** If a different drive is later plugged
    in under the same drive letter (for example, USB stick "Foo" was `E:` yesterday and SSD
    "Bar" is `E:` today), the tracked folder counts as cannot be reached, exactly as if its own
    drive were unplugged:
    - its photos stay shown, marked as unavailable, and nothing about them is forgotten;
    - nothing on the other drive is taken in as that folder's photos: no photo or left-out image
      from it is shown, counted or listed for that folder.
  - Finding the folder's own drive when it comes back under a different drive letter is not
    required (though not ruled out). Until then, the folder stays unavailable.
  - If the drive is reformatted, the app may no longer recognise it, and the folder then stays
    unavailable. The user can stop tracking the folder (REQ-SCAN-21) and add it again.
  - When the user tries something that needs the original file (for example opening it large
    or copying it to the clipboard), the app says in plain words that the photo can't be
    reached right now.
  - Wherever the app says that a tracked folder, or a photo in it, can't be reached, it names
    the tracked folder by its friendly name (REQ-SCAN-33), never by a path or drive letter. For
    example: "Holiday snaps can't be reached. Is its drive plugged in?" (exact wording is left
    to the UX step).
  - This is different from a missing photo inside a reachable folder: deleted, moved away or
    stored only online (REQ-SCAN-10, REQ-SCAN-30, REQ-SCAN-32). A missing photo likewise keeps
    its albums and can come back as the same photo, but while it is missing it is not shown at
    all, not even marked as unavailable.

#### REQ-SCAN-24: Warn before tracking a whole drive
- **Statement.** If the user picks the top of a drive to track, the app shall warn them before
  tracking it.
- **Priority.** Must · **Source.** Owner decision (OQ-08: allow after a warning), which
  **overrides** brief §2.3 "Never scan whole drives" and §2.10 "Whole-drive scanning" for this
  case
- **Acceptance criteria.**
  - Picking `C:\` or the top of a USB drive shows a plain-words warning (for example that it
    may take a long time and find many images).
  - If the user confirms, the drive is tracked like any other folder. If they cancel, nothing
    is tracked.
  - Its friendly name is filled in from the drive's own label if it has one; otherwise the user
    types one (REQ-SCAN-33).
  - Once the drive is tracked, its hidden and system folders (for example the Recycle Bin) are
    skipped like those in any other tracked folder (REQ-SCAN-29).

#### REQ-SCAN-25: Mark a filtered-out image as a photo
- **Statement.** The app shall let the user mark a filtered-out image as a photo.
- **Priority.** Must (priority follows REQ-SCAN-07) · **Source.** Owner decision (OQ-06)
- **Acceptance criteria.**
  - After marking, the image appears in the app as a photo, with a thumbnail, in all its
    groups.
  - The choice is remembered, so later scans do not filter that image out again. It stays with
    that image only while it keeps its identity (REQ-SCAN-31) and its folder stays tracked
    (REQ-SCAN-21).
  - The original file is not changed.

#### REQ-SCAN-26: Browsing waits during a scan lock
- **Statement.** While a scan lock is in progress, the app shall not let the user browse.
- **Priority.** Must · **Source.** Brief §3 Q5; Owner decision (OQ-05, OQ-25, OQ-27, OQ-41);
  Owner decision, Step 1 review
- **Acceptance criteria.**
  - A scan lock happens during each of these (section 1.5):
    - the first scan (as defined in section 1.5);
    - the startup rescan;
    - scanning a folder the user adds later;
    - looking for new photos when the user asks (REQ-SCAN-09);
    - checking a tracked folder whose drive has been plugged in or has become reachable again
      (REQ-SCAN-23);
    - taking in **changes Photopher makes itself**: applying an edit in place (REQ-EDIT-05) and
      saving an edited copy (REQ-EDIT-06).
  - During a scan lock, photos appear on screen as they are found, and the app shows that it is
    busy: at once with a busy sign, then after about a second with a progress bar showing how
    far the work has got (REQ-NFR-USE-06).
  - During a scan lock, **nothing else is allowed**. The user cannot:
    - go into groups, open photos, change the grouping, select photos or use albums;
    - copy to the clipboard;
    - add or remove a folder, or change a folder's friendly name (REQ-SCAN-33);
    - review left-out images (REQ-SCAN-20) or look for new photos (REQ-SCAN-09);
    - change any setting, including larger text and high contrast.
  - The scan includes everything the app needs to do for the photos it finds: bringing its list
    of photos up to date, making thumbnails, and (in the AI edition) working out tags.
  - When the work finishes, the progress bar goes away and all browsing works.
  - The time limits are in REQ-NFR-PERF-01 (first scan of 10,000 photos), REQ-NFR-PERF-03
    (startup rescan, and looking for new photos when asked) and REQ-NFR-PERF-05 (first scan of
    50,000 photos).
  - Locking browsing during the startup rescan (up to 5 minutes) is acceptable.
  - **Work in progress survives a lock.** After a lock ends, the user is back where they were,
    with all three of these as they were:
    - a photo that was open large is still open;
    - a selection being built (REQ-ALBUM-07) is unchanged;
    - a pending edit (REQ-EDIT-03) is unchanged. A pending edit is never lost because of a
      lock.
  - **Exception: the open photo is removed.** If the change taken in removes the photo that is
    open large (for example, another program deletes it, or moves it out of the tracked
    folders), then after the lock:
    - the user is returned to the group the photo was in;
    - any pending edit on it is dropped;
    - the app explains what happened, in plain words.
  - More generally, **any** photo that the change removes is no longer in the selection, and
    the app explains this in plain words. The open photo above is one example (REQ-ALBUM-07).
  - A photo replaced by a different file at the same location (REQ-SCAN-31) counts as removed
    here. The different file is a new photo: it is not opened in its place and not selected.
  - A missing photo that comes back (REQ-SCAN-32) is not selected again.
  - The same removed-photo rules apply, without a scan lock, when the app finds that a photo's
    file has gone as the user tries to open, copy or edit it (REQ-SCAN-09).

#### REQ-SCAN-27: Tracking decides only the top folder groups
- **Statement.** The app shall let the choice of tracked folders decide which photos are found
  and which top-level folder groups exist, and never how photos are grouped below them.
- **Priority.** Must · **Source.** Owner decision (OQ-34, OQ-38)
- **Acceptance criteria.**
  - Which folders are tracked controls which photos the app finds and, when grouping by
    folder, which folders are top-level groups (REQ-GROUP-04).
  - Below each top-level group, groups always follow the real folders on disk.
  - A top-level group may be combined with a chain of single sub-folders below it, as any other
    folder group can (REQ-GROUP-04, REQ-GROUP-11).
  - The copies folder is the exception: it is its own top-level group (REQ-GROUP-12).
  - With `Pictures` tracked, adding or removing `Pictures\Holidays` as a tracked folder makes
    no difference to the groups. Only the outer tracked folder is a top-level group.

#### REQ-SCAN-28: See ignored images again
- **Statement.** The app shall let the user see again, in the left-out images review
  (REQ-SCAN-20), the images they have ignored, and mark any of them as a photo.
- **Priority.** Stretch · **Source.** Owner decision (OQ-40); Owner decision, Step 3 review
  (one central place)
- **Acceptance criteria.**
  - In the left-out images review, the user can ask to see the images they have ignored as well.
  - Ignored images are listed by folder and by file name in the same way as left-out images
    (REQ-SCAN-20), and are clearly told apart from images still waiting for review. The user can
    see each image itself on request.
  - Every ignored image in a tracked folder can be reached this way.
  - Any ignored image can be marked as a photo. It then behaves exactly as in REQ-SCAN-25.
  - Images the user leaves alone stay ignored.
  - Ignored images do not count towards the number of images waiting for review
    (REQ-SCAN-20).
  - Folder groups do not depend on ignored images (REQ-GROUP-04).

#### REQ-SCAN-29: Hidden and system folders are skipped
- **Statement.** When scanning a tracked folder, the app shall skip the hidden and system
  folders inside it, and everything inside those folders.
- **Priority.** Must · **Source.** Owner decision, Step 3 review
- **Acceptance criteria.**
  - A photo inside a hidden folder within a tracked folder does not appear in the app, and is
    not counted or listed as a left-out image (REQ-SCAN-20).
  - The same holds for a photo inside a system folder, for example the Recycle Bin or a folder
    where programs keep their own working files.
  - On macOS and Linux, a folder whose name starts with a dot counts as hidden.
  - Folders inside a skipped folder are skipped too, whether or not they are hidden themselves.
  - A skipped folder is never shown as a folder group (REQ-GROUP-04).
  - Skipping these folders is deliberate, not a problem. They are not reported as items that
    could not be read (REQ-SCAN-19).
  - This applies to folders found inside a tracked folder. A folder the user has picked to
    track is always scanned.
  - Tracking the top of a whole drive skips that drive's hidden and system folders in the same
    way (REQ-SCAN-24).

#### REQ-SCAN-30: Never open a file stored only online
- **Statement.** The app shall never open a file stored only online (section 1.5), and shall
  treat such a file as if it were not there.
- **Priority.** Must · **Source.** Owner decision, Step 3 review (safety net so the app never
  causes a download; REQ-NFR-OFF-01)
- **Acceptance criteria.**
  - With a file stored only online in a tracked folder, after any scan that file is still stored
    only online: the app has not caused it to be downloaded.
  - Such a file is not shown, opened, counted or reported. It does not appear as a photo, is not
    counted or listed as a left-out image (REQ-SCAN-20), and is not reported as an item that
    could not be read (REQ-SCAN-19). For folder groups, a folder counts only what is really on
    the computer.
  - This holds whenever the app finds such a file, whether during the first scan, the startup
    rescan, scanning a folder added later, looking for new photos when asked (REQ-SCAN-09), or
    checking a folder that has become reachable again (REQ-SCAN-23).
  - A photo the app already knows that later becomes stored only online drops **out of view** at
    the next check of its folder, or as soon as the user tries something that needs its file
    (REQ-SCAN-09): from every group, album, count and search result, as a deleted photo would.
    Until then, the app still never opens that file, whatever the user does
    with the photo.
  - **It is not forgotten, though.** Like a deleted photo, it becomes a missing photo
    (REQ-SCAN-32): it keeps its albums, choices and tags. Albums show only photos that are
    really on the computer, so while the photo is stored only online it is not shown or counted
    in them either.
  - If the file's contents come back to the computer at the same location, and it is the same
    file (REQ-SCAN-31), it is the same photo again. It reappears in every album it was in, and
    the user's choices about whether that image is a photo (REQ-SCAN-25, REQ-SCAN-28) apply
    again. If a different file comes back there, it is a new photo.
  - Dropping out of view counts as a change that removes a photo for REQ-SCAN-26: if it was open
    large or selected, the open photo and selection are handled as that requirement says. When
    it comes back, it is not selected again.
  - If, while stored only online, the file is deleted, nothing changes for the user: it stays a
    missing photo. If it is moved within the tracked folders, the file at its new location is a
    new photo (REQ-SCAN-10), shown once its contents are on the computer.
  - If the user stops tracking its folder, REQ-SCAN-21 applies: it is forgotten. The warning in
    REQ-SCAN-21 does not count or mention it.
  - **Nothing is shown about it.** There is no message, label, count or suggestion about files
    stored only online. The user simply sees the photos that are really on the computer.
  - A file whose contents are on the computer is treated like any other file, even if an online
    service also keeps it.
  - This is a safety net, not support for folders kept in sync with an online service. Those
    stay unsupported (section 1.1, section 4).
  - The same holds in the copies folder (REQ-SHARE-05, Stretch as part of EDIT).
  - Telling whether a file is stored only online is Windows-specific behaviour, kept to a
    clearly identified place (REQ-NFR-PLAT-07).
- **See also.** REQ-SCAN-22 (withdrawn: the earlier, fuller handling of these files, not used).

#### REQ-SCAN-31: A photo is its location plus its file
- **Statement.** The app shall treat a photo as its location together with its file, so that
  the same file at a different location, or a different file at the same location, is a
  different photo.
- **Priority.** Must · **Source.** Brief §2.4; Owner decision (OQ-10); Owner decision, Step 3
  review (what a photo is)
- **Acceptance criteria.**
  - **Same file, different location.** A photo moved within the tracked folders is a new photo
    at its new location (REQ-SCAN-10). It is not in the old photo's albums, and the user's
    choices about the old one do not apply to it.
  - **Different file, same location.** A different file that appears where a known photo was
    (for example, a new `IMG_0001.jpg` imported into the folder where an earlier, deleted
    `IMG_0001.jpg` was) is a new photo. The old photo's albums, choices and tags do not pass to
    it.
  - **Telling a different file from the same file edited by another program.** When the file at
    a known location has changed since the app last saw it, the app compares the date taken and
    the camera (make and model) recorded in the photo itself (REQ-BROWSE-04) with what was
    recorded before:
    - **If they all match**, it is the same photo, edited. It keeps its albums and choices, and
      its preview and details are brought up to date. (For example: another program rotates the
      photo.)
    - **If any of them differ**, it is a different photo, as above. (For example: another
      program changes the photo's recorded date taken.)
    - "Match" includes a camera make or model that was not recorded before and is still not
      recorded.
    - **A photo with no recorded date taken** (for example, many screenshots) counts as a
      different photo whenever its file changes, whether the date was missing before, now, or
      both.
  - A file that has **not** changed since the app last saw it is the same photo, with or
    without a recorded date taken (for example, a photo restored unchanged from the Recycle Bin,
    REQ-SCAN-32).
  - **Photopher's own "change the original"** (REQ-EDIT-05, Stretch) always keeps the photo the
    same photo, whatever it does to the photo's recorded details.
  - The same rules apply to every supported image in a tracked folder, not only to photos:
    left-out and ignored images keep or lose the user's choices about them (REQ-SCAN-20,
    REQ-SCAN-25, REQ-SCAN-28) in the same way. Where the user has made no choice about an image,
    the filter judges a changed file afresh (REQ-SCAN-07).
  - In the AI edition, tags follow the same identity (REQ-AI-02).
  - **Accepted limit.** Two different photos with the same recorded date taken and camera (for
    example, two taken in the same second on the same phone), one replacing the other at the
    same location, count as the same photo, edited.
  - Keeping a photo's identity when it is moved is not required (though not ruled out).
- **See also.** REQ-SCAN-26 (a photo replaced by a different file counts as removed),
  REQ-SCAN-32 (photos that are not there are remembered).

#### REQ-SCAN-32: Missing photos are remembered while their folder is tracked
- **Statement.** The app shall remember a photo that is no longer there, with its albums,
  choices and tags, for as long as the folder it was in stays tracked.
- **Priority.** Must · **Source.** Owner decision, Step 3 review (what a photo is: the app can't
  know whether a missing photo will come back)
- **Acceptance criteria.**
  - A photo that is deleted, moved away from its location, or becomes stored only online
    (REQ-SCAN-30), inside a tracked folder that can be reached, is a **missing photo**.
  - A missing photo is not shown anywhere: not in groups, albums, collages, counts or search
    results (REQ-SCAN-10). Nothing is shown about missing photos, and the app does not try to
    find them (REQ-SCAN-18).
  - Its albums, the user's choices about it (REQ-SCAN-20, REQ-SCAN-25, REQ-SCAN-28) and, in the
    AI edition, its tags are kept.
  - If the same photo comes back to the same location (same location and same file, as
    REQ-SCAN-31 says), it reappears in every album it was in, with its choices. For example, a
    photo deleted and then restored from the Recycle Bin is back in its albums. It is not
    selected again (REQ-SCAN-26).
  - If a different file appears at that location, it is a new photo (REQ-SCAN-31), and from
    then on the old photo is forgotten.
  - Stopping tracking the folder forgets its missing photos along with everything else
    (REQ-SCAN-21).
  - A missing photo is different from an unavailable photo (REQ-SCAN-23), which stays shown,
    marked as unavailable.

#### REQ-SCAN-33: Every tracked folder has a friendly name
- **Statement.** The app shall give every tracked folder a friendly name chosen by the user,
  and use it, instead of a path or drive letter, wherever it refers to that tracked folder in
  plain words.
- **Priority.** Must (priority follows REQ-SCAN-01) · **Source.** Owner decision, Step 3 review
  (friendly names; drive names filled in from the drive's label)
- **Acceptance criteria.**
  - **Naming when adding.** When the user adds a folder to track (REQ-SCAN-01, REQ-SCAN-03), they
    give it a friendly name before it is tracked. The name is filled in for them with the
    folder's own name on the computer (for example "Holidays" for `D:\Photos\Holidays`), and they
    can change it. If they cancel, nothing is tracked.
  - **The top of a drive** (for example `E:\`, REQ-SCAN-24) has the drive's own name on the
    computer (its label, for example "Holiday SSD") filled in, if the drive has one. The user can
    change it. Only if the drive has no label is the name left empty, with an example hint
    showing the kind of name to type (wording left to the UX step). The drive letter is never
    filled in as the name.
  - A filled-in drive label follows the same rules as any other name below: if it is already
    taken by another tracked folder, the user must change it.
  - **Suggested folders** (REQ-SCAN-02, REQ-SCAN-16) come with their own names filled in
    ("Pictures", "Desktop", "Downloads"). Accepting a suggestion accepts that name; the user can
    change it, but does not have to type anything to get started.
  - **Rules for a name.**
    - It cannot be empty. A name made only of spaces counts as empty. Spaces at the start and
      end are dropped.
    - It is at most **40 characters** long.
    - It is **unique among tracked folders**, ignoring letter case and spaces at the start and
      end: "Holidays" and " holidays " count as the same name.
    - Once the EDIT stretch feature exists, it cannot be the same, compared the same way, as the
      name of the copies folder's group (REQ-GROUP-12), so no two top-level groups share a name.
    - If a name breaks a rule (including a filled-in name already used by another tracked
      folder), the app says why in plain words and the folder is not tracked until the user
      gives a name that follows the rules.
  - **Changing the name later.** The user can change a tracked folder's friendly name at any time
    they can browse, under the same rules. Changing it changes nothing else: the same photos,
    albums and choices, and no scan lock. It cannot be done during a scan lock (REQ-SCAN-26).
  - The name is kept between uses (REQ-SETTINGS-02). Stopping tracking the folder forgets it
    (REQ-SCAN-21); adding the folder again asks for a name again.
  - **Where the friendly name is used.** Wherever the app refers to a tracked folder as a whole:
    - the list of tracked folders (REQ-SCAN-01), including a tracked folder inside another
      tracked folder (REQ-SCAN-12);
    - the folder's top-level group when grouping by folder, including the first part of a
      combined chain at the top level, for example "Phone backup › DCIM › Camera"
      (REQ-GROUP-04, REQ-GROUP-11), and the "where am I" display (REQ-GROUP-02);
    - the first part of each folder's name in the left-out images review (REQ-SCAN-20);
    - saying that a folder cannot be reached, for example because its drive is not plugged in
      or a different drive is in its place (REQ-SCAN-23);
    - the warnings about stopping tracking a folder (REQ-SCAN-21) and tracking a whole drive
      (REQ-SCAN-24, once named);
    - any other message about a tracked folder as a whole, such as which folder is being scanned
      or where skipped items were (REQ-SCAN-19, REQ-NFR-USE-06).
  - **Where it is not used.** Groups below the top level, and the later parts of a combined
    chain, keep the real folder names on disk (REQ-GROUP-04). A tracked folder inside another
    tracked folder is not a top-level group (REQ-SCAN-27), so its friendly name appears only
    where it is referred to as a tracked folder (the list of tracked folders and messages about
    it); in the groups it appears under its real folder name. A photo's details (REQ-BROWSE-07)
    give the folder it is in by its real name.
  - The full path stays available as hover text on folder groups (REQ-GROUP-13). Whether the
    list of tracked folders also shows paths is left to the UX step, but the friendly name is the
    main way each folder is named there.
  - The copies folder is not a user's tracked folder. Its group's name is fixed by the app
    (REQ-GROUP-12) and cannot be changed.
  - The friendly name is the app's own. The real folder on disk is never renamed
    (REQ-NFR-SAFE-01).

### 2.2 BROWSE: seeing and choosing how to sort

#### REQ-BROWSE-01: See photos as small previews
- **Statement.** The app shall show photos as small preview pictures (thumbnails) so the user
  can see many at once.
- **Priority.** Must · **Source.** Brief §1 item 2, §2.5; Owner decision (OQ-06)
- **Acceptance criteria.**
  - Every photo shown in a group, album or search result is shown as a recognisable preview of
    that photo.
  - Previews show the photo the right way up (taking into account the orientation recorded in
    the photo's own details).
  - No thumbnails are made for filtered-out images.
  - Previews appear within the time in REQ-NFR-PERF-02.

#### REQ-BROWSE-02: View one photo large
- **Statement.** The app shall let the user open any photo to see it large.
- **Priority.** Must · **Source.** Brief §1 item 2 ("view photos"); Owner decision (OQ-41)
- **Acceptance criteria.**
  - From any preview, the user can open that photo and see it as large as the space allows,
    showing the whole photo, the right way up.
  - The user can go back to exactly where they were before opening it.
  - The photo appears within the time in REQ-NFR-PERF-02.
  - See also REQ-BROWSE-06 (next and previous), REQ-BROWSE-07 (details) and REQ-BROWSE-10
    (full window mode).
  - A photo open large is still open after a scan lock ends (REQ-SCAN-26).
  - Exception: if the change removed that photo (for example, another program deleted it), the
    user is returned to its group and the app explains why in plain words (REQ-SCAN-26).

#### REQ-BROWSE-03: Choose what to sort and group by
- **Statement.** The app shall let the user choose which detail of the photos to sort and
  group by.
- **Priority.** Must · **Source.** Brief §1 item 2, §2.6 ("choose a column to sort by, with
  reasonable groupings"); Owner decision (OQ-12, OQ-16, OQ-17, OQ-25); Owner decision, Step 1
  review
- **Acceptance criteria.**
  - The user can choose: **date taken**, **folder location** and **camera** (make, then model).
  - Once country grouping (REQ-GROUP-08, priority Should) is built, **country** is also a
    choice.
  - AI tags are **not** a grouping choice. They are used for search only (REQ-AI-04).
  - The choices are named in plain words (for example "Date taken", "Folder", "Camera").
  - The sort direction is fixed. The user cannot reverse it (REQ-GROUP-09).
  - There is never a choice to not group at all.
  - The default grouping is **folder location**. It is used the first time the app is used.
  - After that, the grouping the user last chose is remembered between uses (REQ-SETTINGS-02).
- **See also.** REQ-BROWSE-05 (grouping by the chosen detail).

#### REQ-BROWSE-04: Details come from the photos themselves
- **Statement.** The app shall get each photo's details (such as date taken and camera) only
  from the information recorded inside the photo.
- **Priority.** Must · **Source.** Brief §1 item 2; Owner decision (OQ-12, OQ-13: never use
  file creation or modification dates to date a photo), which **overrides** brief §1 item 2
  "extracted from the file metadata" for dating photos only
- **Acceptance criteria.**
  - A sample photo with a recorded date taken and camera is grouped under that date and that
    camera.
  - The date a file was created or last changed on disk is never used as a photo's date. A
    photo with no recorded date taken has an unknown date (REQ-GROUP-07).
  - File dates on disk **may** be used for other purposes, for example spotting files that
    have changed since the last scan.
  - A photo's folder is the folder its file is in on disk.
  - Reading these details never changes the file (REQ-NFR-SAFE-01).

#### REQ-BROWSE-05: Group by the chosen detail
- **Statement.** The app shall group all tracked photos by the detail the user has chosen.
- **Priority.** Must · **Source.** Brief §2.6
- **Acceptance criteria.**
  - Changing the choice in REQ-BROWSE-03 regroups all tracked photos by the new detail.
  - The groups for each detail follow REQ-GROUP-02 to REQ-GROUP-09, REQ-GROUP-11 and
    REQ-GROUP-12.

#### REQ-BROWSE-06: Step to the next or previous photo
- **Statement.** When a photo is open large, the app shall let the user step to the next or
  previous photo in the same group.
- **Priority.** Must (priority follows REQ-BROWSE-02) · **Source.** Owner decision (OQ-22);
  Owner decision, Step 2b review
- **Acceptance criteria.**
  - Next and previous follow the order the photos are shown in.
  - Stepping never leaves the current group. In an album or search result, it stays within
    that album or result.
  - Stepping covers only the photos directly in the group, not those in its sub-groups.
  - At the first photo, "previous" is visibly unavailable (greyed out). At the last photo,
    "next" is visibly unavailable.
  - The left and right arrow keys step to the previous and next photo, in the same way. At the
    first or last photo, the arrow key that would step past
    it does nothing, and no notice is shown (the notice in REQ-BROWSE-13 is for full window mode
    only).

#### REQ-BROWSE-07: See a photo's details
- **Statement.** When a photo is open large, the app shall let the user see its details.
- **Priority.** Must (priority follows REQ-BROWSE-02) · **Source.** Owner decision (OQ-22)
- **Acceptance criteria.**
  - The details include at least the date taken (or that it is unknown), the folder it is in,
    and the camera make and model where recorded.
  - Details are in plain words (REQ-NFR-USE-01).

#### REQ-BROWSE-08: Play videos (stretch)
- **Statement.** When a video is open large, the app shall let the user play it.
- **Priority.** Stretch (part of REQ-SCAN-15) · **Source.** Owner decision (OQ-31)
- **Acceptance criteria.**
  - A sample MP4 video plays with picture and sound when opened large.
  - The user can pause and play it again.

#### REQ-BROWSE-09: Videos are marked as videos (stretch)
- **Statement.** The app shall mark the thumbnail of every video with a video symbol.
- **Priority.** Stretch (part of REQ-SCAN-15) · **Source.** Owner decision (OQ-31)
- **Acceptance criteria.**
  - A video's thumbnail looks like a photo's thumbnail (a picture from the video), with a
    video symbol on top so it can be told apart.
  - Photos never show the video symbol.

#### REQ-BROWSE-10: Full window mode
- **Statement.** When a photo is open large, the app shall let the user switch to a full window
  mode that shows the photo as large as it can, with almost nothing else on screen, and switch
  back again.
- **Priority.** Must · **Source.** Owner decision, Step 2b review
- **Acceptance criteria.**
  - Wherever a photo is open large (REQ-BROWSE-02), a visible button switches to full window
    mode. The button can be seen without hovering, long-clicking or right-clicking.
  - In full window mode the photo takes up as much of the app's window as it can, showing the
    whole photo, the right way up.
  - Full window mode fills only the app's window. It does not cover the rest of the screen: the
    computer's taskbar and the window's own frame stay visible.
  - The only other things that can be on screen are:
    - the explanation (REQ-BROWSE-11);
    - the control for leaving full window mode (below);
    - the Previous and Next controls, when the pointer is near the edges (REQ-BROWSE-12);
    - the first/last notice (REQ-BROWSE-13);
    - during a scan lock, the busy sign and then the progress bar (REQ-SCAN-26,
      REQ-NFR-USE-06). The user stays in full window mode while the lock lasts;
    - for a video, a play/pause control (REQ-BROWSE-08). This item's priority follows video's
      own (Stretch, with REQ-SCAN-15).
  - Everything else, such as the photo's details (REQ-BROWSE-07) and the way back to the
    group, is hidden while in full window mode.
  - A control for leaving full window mode is **always visible at the top right**, whatever the
    pointer is doing. Its wording is in plain words and is left to the UX step (for example
    "Close full window mode").
  - Leaving full window mode returns the user to the normal photo view, showing the photo they
    were looking at when they left (not necessarily the one they started on).
  - **Videos (stretch, with REQ-SCAN-15):** a video can be shown in full window mode in the
    same way. This part's priority follows REQ-SCAN-15 (Stretch).
- **See also.** REQ-BROWSE-11 to 13.

#### REQ-BROWSE-11: Full window mode explains itself
- **Statement.** Each time the user enters full window mode, the app shall show a short
  explanation of how full window mode works, which the user can dismiss.
- **Priority.** Must (priority follows REQ-BROWSE-10) · **Source.** Owner decision, Step 2b
  review
- **Acceptance criteria.**
  - The explanation appears every time full window mode is entered, unless the user has chosen
    "don't show again".
  - It says, in plain words, that the arrow keys (as well as the Previous and Next controls)
    move between photos, and how to leave full window mode (REQ-NFR-USE-01). The exact wording
    is left to the UX step.
  - The user can dismiss it.
  - It offers a "don't show again" choice (or plain words with the same meaning). Once chosen,
    the explanation no longer appears when entering full window mode, including after
    Photopher is closed and reopened (REQ-SETTINGS-02).
  - The user can have the explanation shown again from the settings (REQ-SETTINGS-04).
  - Once dismissed, it does not appear again while the user moves between photos in that same
    visit to full window mode. It appears again the next time full window mode is entered
    (unless "don't show again" was chosen).

#### REQ-BROWSE-12: Move between photos in full window mode
- **Statement.** In full window mode, the app shall let the user step to the next or previous
  photo, by the arrow keys and by Previous and Next controls that appear when the pointer
  nears the edges of the app's window.
- **Priority.** Must (priority follows REQ-BROWSE-10) · **Source.** Owner decision, Step 2b
  review
- **Acceptance criteria.**
  - The left and right arrow keys step to the previous and next photo, behaving as they do in
    the normal photo view.
  - Stepping follows the same order and stays within the same group, album or search result as
    in REQ-BROWSE-06. The user stays in full window mode.
  - When the pointer moves to the edges of the app's window, Previous and Next controls appear.
    When the pointer moves back towards the centre, they go away. (The owner describes them
    sliding in and out; how they look and move is left to the UX and visual design steps.)
  - Clicking Previous or Next steps as the arrow keys do.
  - **The arrow keys are the way to move between photos without a mouse.** No other keyboard
    access to the Previous and Next controls is needed. The explanation tells the user about the arrow keys (REQ-BROWSE-11). This is deliberate, and is
    not a gap against REQ-NFR-USE-02: moving between photos in full window mode does not rely
    on a hidden control alone.
  - The control for leaving full window mode stays visible throughout (REQ-BROWSE-10).

#### REQ-BROWSE-13: Notice at the first or last photo in full window mode
- **Statement.** In full window mode, when the user tries to step past the first or last photo
  with the arrow keys, the app shall show a notice saying they are at the first or last photo.
- **Priority.** Must (priority follows REQ-BROWSE-10) · **Source.** Owner decision, Step 2b
  review
- **Acceptance criteria.**
  - At the first photo, pressing the left arrow key shows a notice saying, in plain words, that
    this is the first photo (for example "At first photo"). At the last photo, pressing the right
    arrow key shows a notice that this is the last photo.
  - The photo shown does not change.
  - The user can dismiss the notice.
  - The notice also goes away by itself on any other key press or any click.
  - This notice is for full window mode only. The normal photo view shows no such notice; there,
    "previous" and "next" are greyed out at the first and last photo instead (REQ-BROWSE-06).

### 2.3 GROUP: groups and moving through them

#### REQ-GROUP-01: Groups are shown as tiles with a mini-collage
- **Statement.** The app shall show each group as a tile with the group's name and a
  mini-collage of photos from that group.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-37); Owner decision, Step 3
  review (left-out images reviewed in one place)
- **Acceptance criteria.**
  - Every group tile shows a name in plain words (for example "2019", "March", "Holidays",
    "Canon").
  - Every group holds at least one photo (directly or in its sub-groups), and its tile shows a
    small collage made from photos that are in that group.
  - A group's collage never includes a photo that is not in that group.
  - Group tiles say nothing about left-out images; those are reviewed in one place
    (REQ-SCAN-20).

#### REQ-GROUP-02: Go into a group, and back out
- **Statement.** The app shall let the user go into a group by clicking it, and go back out
  again.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-16, OQ-35)
- **Acceptance criteria.**
  - Clicking a group tile shows what is inside it. A group can contain its own photos, smaller
    groups (sub-groups), or both.
  - Inside a group, sub-group tiles always come first, and the group's own photos come below
    them.
  - The top level (root group) works the same way. Top-level group tiles come first. Below them
    are any loose photos that belong to no group for the current grouping (REQ-GROUP-07).
  - Some groupings have no sub-groups at all (for example, country). Their groups contain only
    photos. Camera grouping does have sub-groups: make, then model (REQ-GROUP-06).
  - The user can go back up one level at a time, and straight back to the top level.
  - The user can always see where they are (for example "2019 › March").

#### REQ-GROUP-03: Group by date taken
- **Statement.** When grouping by date taken, the app shall show years, then the months
  within a year, then the photos.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-14)
- **Acceptance criteria.**
  - The top level lists one tile for each year that has photos.
  - Going into a year lists one tile for each month in that year that has photos.
  - Going into a month shows its photos. There are no smaller date groups.
  - Years and months with no photos are not shown.
  - Photos with no recorded date taken sit loose at the top level, after all the year groups
    (REQ-GROUP-07).

#### REQ-GROUP-04: Group by folder location
- **Statement.** When grouping by folder location, the app shall show folders as groups,
  following the real folder structure on disk.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-34, OQ-37, OQ-38); Owner
  decision, Step 1 review; Owner decision, Step 3 review (chains at the top level; friendly
  names; left-out images reviewed in one place)
- **Acceptance criteria.**
  - **Top level:** one group per tracked folder, named by its friendly name (REQ-SCAN-33). With
    the filled-in names left unchanged, `C:\Users\Mum\Pictures` and `D:\Photos` give "Pictures"
    and "Photos"; if the user named `D:\Photos` "Holiday snaps", its group is "Holiday snaps".
    If one tracked
    folder is inside another, only the outer one is a top-level group (REQ-SCAN-27). The copies
    folder is also a top-level group (REQ-GROUP-12).
  - **Chains at the top level.** If a tracked folder's only content is a chain of single
    sub-folders, its top-level group is combined with that chain and named for the whole chain
    (REQ-GROUP-05, REQ-GROUP-11). For example, tracking `Phone backup`, which holds only
    `DCIM › Camera`, gives one top-level group, "Phone backup › DCIM › Camera". The first part
    is the friendly name; the rest are the real folder names.
  - **Group names below the top level** are the real folder names on disk, never friendly
    names, including a tracked folder inside another tracked folder (REQ-SCAN-33).
  - **Below the top level**, groups follow the real folders on disk. If only `Pictures` is
    tracked, photos in `Pictures\Holidays` are in a `Holidays` group, which is a sub-group of
    `Pictures`. (This works the same way as February 2016 being a sub-group of 2016, separate
    from February 2017.)
  - Tracking `Pictures\Holidays` as well as `Pictures` changes nothing in the groups
    (REQ-SCAN-27).
  - Going into a folder group shows its sub-folders that are shown under the rule below, as
    group tiles, and then the photos directly in it (REQ-GROUP-02).
  - **Folder groups depend only on photos.** A folder is shown as a group only if it holds
    photos, directly or at any depth inside it. Left-out and ignored images make no difference
    to which folder groups are shown, skipped or combined; they are reviewed in one place
    (REQ-SCAN-20, REQ-SCAN-28).
  - Example: in `Pictures\WhatsApp\Sent`, only `Sent` holds images, and all of them were left
    out. Neither `WhatsApp` nor `Sent` is shown as a group. Its images are listed in the
    left-out images review under "Pictures › WhatsApp › Sent" (REQ-SCAN-20).
  - The same holds at the top level: a tracked folder that holds no photos is not shown as a
    group, though it is still in the list of tracked folders (REQ-SCAN-01). A tracked folder
    that cannot be reached still shows its photos, marked as unavailable (REQ-SCAN-23).
  - Hidden and system folders are skipped when scanning (REQ-SCAN-29), so they are never shown
    as groups.
  - Below the top level, group names are the folder names as the user would see them in their
    own file browser.
  - Long chains of single folders are shown as one group, at the top level and below it
    (REQ-GROUP-05, REQ-GROUP-11).
  - The copies folder is shown as a special group (REQ-GROUP-12).

#### REQ-GROUP-05: Skip boring folder levels
- **Statement.** When grouping by folder location, the app shall not show a folder level on
  its own when that folder directly holds no photos and has exactly one sub-group.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-15, OQ-37); Owner decision,
  Step 1 review; Owner decision, Step 3 review (chains at the top level; left-out images
  reviewed in one place)
- **Acceptance criteria.**
  - Given `Phone backup › DCIM › Camera`, where only `Camera` holds photos and each level has
    only one sub-folder with photos in it, the user never sees a `Phone backup` group or a
    `DCIM` group on their own. They see one group for the whole chain (REQ-GROUP-11).
  - This applies at the top level too. If `Phone backup` is itself the tracked folder, the
    top-level group is "Phone backup › DCIM › Camera" (REQ-GROUP-04).
  - A folder that holds photos of its own is never skipped, even if it has only one sub-group.
  - A folder with two or more sub-groups is never skipped.
  - Here a "sub-group" is any sub-folder that is shown under REQ-GROUP-04: one that holds photos
    at any depth.
  - Left-out and ignored images make no difference to skipping (REQ-GROUP-04). A folder that
    holds only left-out images and one sub-group is skipped like an empty one.

#### REQ-GROUP-06: Group by camera
- **Statement.** When grouping by camera, the app shall group photos by camera make, then by
  camera model within each make.
- **Priority.** Must · **Source.** Brief §2.6 ("e.g. camera model"); Owner decision (OQ-12,
  OQ-35); Owner decision, Step 1 review
- **Acceptance criteria.**
  - The top level shows one group per camera make (for example "Canon", "Apple").
  - Going into a make shows one sub-group per camera model of that make.
  - Makes, and models within a make, are in alphabetical order (REQ-GROUP-09).
  - Each group is named as recorded in the photos.
  - A photo with a recorded camera make but no recorded model sits **loose inside its make
    group**, after the model sub-groups (REQ-GROUP-02, REQ-GROUP-07).
  - A photo with no recorded make sits loose at the top level (REQ-GROUP-07).

#### REQ-GROUP-07: No photo is left out of the groups
- **Statement.** Whatever the user groups by, the app shall never silently drop a photo that
  does not have the detail being grouped by.
- **Priority.** Must · **Source.** Brief §2.6; CLAUDE.md "no surprises"; Owner decision
  (OQ-12, OQ-13, OQ-16); Owner decision, Step 1 review
- **Acceptance criteria.**
  - The number of photos reachable under any grouping equals the total number of tracked
    photos the app shows (including unavailable photos, REQ-SCAN-23, but not missing photos,
    REQ-SCAN-32).
  - A photo with no recorded date taken has an **unknown date**. It is never dated from the
    file's dates on disk (REQ-BROWSE-04).
  - Photos missing the detail being grouped by (unknown date, no camera recorded, no location
    recorded) are **not** put in a group of their own. They sit **loose at the top level**,
    shown **after** all the top-level group tiles (REQ-GROUP-02).
  - The same applies one level down for camera grouping: a photo with a make but no model sits
    loose inside its make group, after the model sub-groups (REQ-GROUP-06).
  - When grouping by folder there are no such photos, because every photo is in a folder.
  - Loose photos are **clearly labelled in plain words** as having an unknown detail (for
    example, a heading such as "Date not known" above them when grouping by date). A tester can
    tell, without help, why these photos are not in a group (REQ-NFR-USE-01). Only how the
    label looks is left to the UX step.
  - Their order is in REQ-GROUP-09.

#### REQ-GROUP-08: Group by country
- **Statement.** The app shall let the user group photos by the country they were taken in,
  worked out offline from the location recorded in each photo.
- **Priority.** Should · **Source.** Brief §2.6; Owner decision (OQ-17; REQ-GROUP-10 merged
  into this requirement)
- **Acceptance criteria.**
  - A sample photo with a recorded location in France is grouped under "France".
  - Country names are in English.
  - A photo whose recorded location is not inside any country (for example at sea) is put
    under the closest country.
  - Working out the country uses no network connection (REQ-NFR-OFF-01).
  - Photos with no recorded location are handled as in REQ-GROUP-07.
  - Country groups have no sub-groups.
  - The app shows no map (brief §2.10).

#### REQ-GROUP-09: Groups appear in a fixed, sensible order
- **Statement.** The app shall order groups, and the photos inside them, in a fixed order based
  on the detail being grouped by.
- **Priority.** Must · **Source.** Brief §2.6 ("choose a column to sort by"); Owner decision
  (OQ-16, OQ-43)
- **Acceptance criteria.**
  - Dates run **newest first**: the most recent year first, and within a year the most recent
    month first.
  - Folder, camera and country groups are in alphabetical order of their names.
  - Loose photos with no group come after all the group tiles (REQ-GROUP-07).
  - **The same photo order applies everywhere**: inside month, folder, camera and country
    groups, and to loose photos.
    - Photos are ordered by their exact date and time taken, newest first.
    - If two photos have exactly the same date and time, they are ordered by full file path,
      A to Z.
    - Photos with no date taken are treated as the oldest, so they come after all the dated
      photos.
    - Photos with no date taken are ordered among themselves by full file path, A to Z. This
      includes the loose photos at the top level when grouping by date.
  - The user cannot reverse the order.

#### REQ-GROUP-10: Group by country *(Merged into REQ-GROUP-08)*
- **Status.** Merged into REQ-GROUP-08. This ID is kept so earlier references still make sense.
  Do not use it for new work.

#### REQ-GROUP-11: A chain of single folders is shown as one group
- **Statement.** When grouping by folder location, the app shall show a chain of skipped folder
  levels and the folder they lead to as a single group.
- **Priority.** Must (priority follows REQ-GROUP-05) · **Source.** Owner decision (OQ-15,
  OQ-38); Owner decision, Step 1 review; Owner decision, Step 3 review (chains at the top level;
  left-out images reviewed in one place)
- **Acceptance criteria.**
  - Given `foo › bar`, where `foo` holds no photos directly and its only sub-group is `bar`,
    the user sees one group named for the whole chain (for example "foo › bar").
  - The chain may start at a tracked folder. Tracking `Phone backup`, which holds only
    `DCIM › Camera`, shows one top-level group, "Phone backup › DCIM › Camera" (REQ-GROUP-04).
  - This repeats down the chain. `foo › bar › baz › bat` is one group if each level above `bat`
    holds no photos directly and has exactly one sub-group (REQ-GROUP-05).
  - Left-out and ignored images make no difference to chains: the last folder in a chain always
    holds photos, directly or in sub-groups (REQ-GROUP-04).
  - Going into the combined group shows the contents of its last folder (`bat`).
  - The "where am I" display (REQ-GROUP-02) shows the combined name.
  - Long combined names are acceptable. The full folder path is also available on hover
    (REQ-GROUP-13).

#### REQ-GROUP-12: The copies folder is a special group
- **Statement.** When grouping by folder location, the app shall always show the copies folder
  as its own group at the top level, never as a sub-group of another group.
- **Priority.** Stretch (part of the EDIT feature, because copies are only made by editing)
  · **Source.** Owner decision (OQ-02)
- **Acceptance criteria.**
  - The copies folder's group is at the top level, even if the copies folder is inside a
    tracked folder on disk.
  - Its name makes clear, in plain words, that it holds the copies Photopher has made.
  - Its photos do not also appear inside any other folder group.
  - When there are no copies yet, the group is not shown: the copies folder holds nothing to
    show, so it is hidden under the hide rule in REQ-GROUP-04.

#### REQ-GROUP-13: Hover shows a folder group's full path
- **Statement.** When the user hovers the pointer over a folder group, the app shall show the
  folder's full path as hover text.
- **Priority.** Should · **Source.** Owner decision (OQ-38)
- **Acceptance criteria.**
  - Hovering over the "Pictures" top-level group shows its full path, for example
    `C:\Users\Mum\Pictures`.
  - Hovering over a sub-group or a combined chain group (REQ-GROUP-11) shows the full path of
    the folder it opens.
  - This applies only when grouping by folder location.

### 2.4 ALBUM: user-made collections

#### REQ-ALBUM-01: Create an album
- **Statement.** The app shall let the user create an album and give it a name.
- **Priority.** Must · **Source.** Brief §2.6
- **Acceptance criteria.**
  - The user can create a new, empty album with a name they type.
  - The new album is immediately listed among the user's albums.
  - Renaming and deleting are covered by REQ-ALBUM-09 and REQ-ALBUM-10.

#### REQ-ALBUM-02: Albums are flat
- **Statement.** The app shall not allow albums inside albums.
- **Priority.** Must · **Source.** Brief §2.6
- **Acceptance criteria.**
  - There is no way to put an album inside another album.

#### REQ-ALBUM-03: Add photos to an album
- **Statement.** The app shall let the user add a photo to an album.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-01)
- **Acceptance criteria.**
  - After adding a photo to an album, the photo appears when the user looks inside that
    album.
  - A photo can be in **many** albums at once. Adding it to a second album does not take it
    out of the first.
  - The photo still appears in all its normal groups as before.
  - The original file is not moved, copied or changed (REQ-NFR-SAFE-01).
  - Adding several photos at once is covered by REQ-ALBUM-08.

#### REQ-ALBUM-04: Remove a photo from an album
- **Statement.** The app shall let the user take a photo out of an album without affecting the
  photo itself.
- **Priority.** Must · **Source.** Brief §2.6 ("the user can associate photos with albums").
  Taking a photo out is treated as part of managing that link.
- **Acceptance criteria.**
  - After removal, the photo no longer appears in that album, and is still in any other albums
    it was in.
  - The photo still appears in its normal groups, and the original file is unchanged.

#### REQ-ALBUM-05: Look inside an album
- **Statement.** The app shall let the user see the list of their albums and the photos in any
  album.
- **Priority.** Must · **Source.** Brief §2.6
- **Acceptance criteria.**
  - The user can see all their albums by name.
  - Opening an album shows every photo in it, and each can be opened large (REQ-BROWSE-02).

#### REQ-ALBUM-06: Albums are kept
- **Statement.** The app shall remember albums and their photos between uses.
- **Priority.** Must · **Source.** Brief §2.6; Owner decision (OQ-07, OQ-09, OQ-10); Owner
  decision, Step 3 review (what a photo is)
- **Acceptance criteria.**
  - After closing and reopening the app, every album and its photos are as the user left them.
  - Photos that are unavailable stay in their albums, shown and marked as unavailable
    (REQ-SCAN-23).
  - Missing photos (deleted, moved away or stored only online) stay in their albums but are not
    shown in them. If the same photo comes back, it is shown in them again (REQ-SCAN-32).
  - Photos edited in place stay in their albums when they are still the same photo
    (REQ-SCAN-31), which is always the case for Photopher's own apply in place (REQ-EDIT-05).
  - Photos leave their albums only when:
    - their folder stops being tracked (REQ-SCAN-21); or
    - a different file takes their place at the same location (REQ-SCAN-31), which is a new
      photo and not in those albums.
  - A photo moved within the tracked folders shows up at its new location as a new photo, not in
    any album (REQ-SCAN-10).

#### REQ-ALBUM-07: Select several photos, across groups
- **Statement.** The app shall let the user select several photos, and keep the selection while
  they move between groups, albums and search results.
- **Priority.** Must (priority follows REQ-ALBUM-03) · **Source.** Owner decision (OQ-19,
  OQ-25, OQ-41, OQ-42); Owner decision, Step 1 review
- **Acceptance criteria.**
  - The user can start selecting, then add photos to the selection one by one.
  - The user can leave one group, go into another (or into an album or search result), and add
    more photos to the same selection.
  - While selecting, the number of photos selected is always visible.
  - The user can take a photo back out of the selection, and can stop selecting (clearing the
    selection).
  - A visible "Select" button starts selecting (REQ-ALBUM-11). This is the accessible way to
    start selecting.
  - Long-clicking a photo also starts selecting.
  - Right-click is not required to start selecting.
  - A selection being built is unchanged after a scan lock ends (REQ-SCAN-26).
  - Exception: a photo that the change removed (for example, the photo open large, deleted by
    another program) is no longer in the selection, and the app explains why in plain words
    (REQ-SCAN-26).
  - Suggestion for the UX step, from the owner: once selecting, click photos to add them, with a
    bar at the top showing the count and offering "Add to album…".

#### REQ-ALBUM-08: Add a selection to an album
- **Statement.** The app shall let the user add all the selected photos to an album in one
  action.
- **Priority.** Must (priority follows REQ-ALBUM-03) · **Source.** Owner decision (OQ-19)
- **Acceptance criteria.**
  - After choosing an album, every selected photo is in that album (REQ-ALBUM-03).
  - Adding to an album is the only action offered for a selection.
  - The original files are not changed.

#### REQ-ALBUM-09: Rename an album
- **Statement.** The app shall let the user rename an album.
- **Priority.** Must (priority follows REQ-ALBUM-01) · **Source.** Owner decision (OQ-21)
- **Acceptance criteria.**
  - After renaming, the album shows its new name everywhere, and holds the same photos.

#### REQ-ALBUM-10: Delete an album
- **Statement.** The app shall let the user delete an album without deleting any photos.
- **Priority.** Must (priority follows REQ-ALBUM-01) · **Source.** Owner decision (OQ-21)
- **Acceptance criteria.**
  - After deleting, the album is gone from the list of albums.
  - Every photo that was in it is still in the app, in its groups and any other albums.
  - No original file is moved, changed or deleted (REQ-NFR-SAFE-01).

#### REQ-ALBUM-11: A visible "Select" button
- **Statement.** The app shall offer a visible "Select" button that starts selecting photos.
- **Priority.** Must · **Source.** Owner decision (OQ-42)
- **Acceptance criteria.**
  - Wherever photos are shown (groups, albums, search results), a button labelled "Select" (or
    a plain-words label with the same meaning) can be seen without hovering, long-clicking or
    right-clicking.
  - Pressing it starts selecting, exactly as in REQ-ALBUM-07.

### 2.5 SHARE: the clipboard and the copies folder

Copies are only made by editing (REQ-EDIT-06), which is a stretch feature. So every
copies-folder requirement here (REQ-SHARE-03, 05 and 06) is Stretch, part of the EDIT feature.
REQ-SHARE-02 and REQ-SHARE-04 are withdrawn.

#### REQ-SHARE-01: Copy a photo to the clipboard
- **Statement.** The app shall let the user copy a photo to the clipboard as a picture, so they
  can paste it into another program.
- **Priority.** Must · **Source.** Brief §1 item 4, §2.7; Owner decision (OQ-18, OQ-20); Owner
  decision, Step 2 review
- **Acceptance criteria.**
  - After copying a photo, the user can paste it as a picture into a common everyday program
    on the same computer (for example an email or a document), and the photo appears.
  - The original file is not changed.
  - **Videos (stretch, with REQ-SCAN-15):** copying a video puts the video file itself on the
    clipboard, not a picture, so that pasting it into an email or chat sends the video. The
    control says it copies a video.
  - **Tested manually by the owner**, not by automated tests (section 1.7).

#### REQ-SHARE-02: Make a copy of a photo *(Withdrawn)*
- **Status.** Withdrawn (Owner decision (OQ-20)). This **overrides** brief §1 item 4 "make
  copy" and §2.7 "Make a copy of a photo". The only way to share is the clipboard
  (REQ-SHARE-01). Copies are made only by editing (REQ-EDIT-06). This ID is kept so earlier
  references still make sense.

#### REQ-SHARE-03: The copies folder
- **Statement.** The app shall keep every copy it makes in a single copies folder, in a fixed
  place that the app chooses.
- **Priority.** Stretch (part of the EDIT feature, because copies are only made by editing,
  REQ-EDIT-06) · **Source.** Brief §2.7, §2.8; Owner decision (OQ-02)
- **Acceptance criteria.**
  - Every copy the app makes (only from editing, REQ-EDIT-06) is in the copies folder.
  - The user cannot change where the copies folder is.
  - A copy is never saved in the user's own folders, next to the photo it was made from.
  - Making a copy never overwrites an existing file in the copies folder. Two copies of the same
    photo both survive.
- **See also.** REQ-SHARE-05 (tracking it, so copies appear in the app).

#### REQ-SHARE-04: Get to the copies folder *(Withdrawn)*
- **Status.** Withdrawn (Owner decision (OQ-39)). Copies already appear in the app as photos
  (REQ-SHARE-05). This ID is kept so earlier references still make sense.

#### REQ-SHARE-05: The copies folder is tracked separately
- **Statement.** The app shall always track the copies folder, separately from the folders the
  user has chosen to track.
- **Priority.** Stretch (part of the EDIT feature) · **Source.** Owner decision (OQ-02, OQ-20);
  Owner decision, Step 1 review
- **Acceptance criteria.**
  - Copies appear in the app as photos, like any other photo (REQ-GROUP-12 for how they are
    grouped by folder).
  - The copies folder is tracked even if the user tracks no folders at all, and even if it sits
    inside one of the user's tracked folders.
  - Adding or removing the user's tracked folders never stops the copies folder being tracked.
  - Each copy appears once (REQ-SCAN-12).
  - Copies are **always** treated as photos. The filter that leaves out non-photo images
    (REQ-SCAN-07) never leaves out a copy, so a copy never appears among the left-out images.

#### REQ-SHARE-06: Copies start in their original's albums
- **Statement.** When the app makes a copy, it shall put the copy in every album the original
  is in at that moment.
- **Priority.** Stretch (part of the EDIT feature) · **Source.** Owner decision (OQ-20)
- **Acceptance criteria.**
  - A copy made from a photo in albums "Holiday" and "Family" is in both albums straight away.
  - After that, the copy and the original are completely separate. Adding either one to an
    album, taking it out of one, or editing it does not affect the other.
  - The copy shows the edits it was made with (REQ-EDIT-06).

### 2.6 EDIT: rotate and crop (stretch)

All EDIT requirements are part of one stretch feature (brief §1 item 5, §2.8).

#### REQ-EDIT-01: Rotate a photo
- **Statement.** The app shall let the user rotate a photo by a quarter turn to the left or
  right.
- **Priority.** Stretch · **Source.** Brief §2.8
- **Acceptance criteria.**
  - After rotating, the app shows the photo in its new orientation while the user is editing.
  - Four quarter turns in the same direction bring the photo back to how it started.
  - The original file is not changed by rotating (see REQ-EDIT-03).

#### REQ-EDIT-02: Crop a photo
- **Statement.** The app shall let the user crop a photo to a rectangular area they choose.
- **Priority.** Stretch · **Source.** Brief §2.8
- **Acceptance criteria.**
  - After cropping, the app shows only the chosen area of the photo while the user is editing.
  - The original file is not changed by cropping (see REQ-EDIT-03).

#### REQ-EDIT-03: Edits are kept separately from the original
- **Statement.** The app shall keep rotate and crop edits separately from the original file
  until the user applies them or saves an edited copy.
- **Priority.** Stretch · **Source.** Brief §2.8 ("stored non-destructively"); Owner decision
  (OQ-41); Owner decision, Step 1 review
- **Acceptance criteria.**
  - After an edit, the original file is unchanged (same content, same date modified).
  - Edit information is not stored in, or next to, the original file.
  - Pending edits do **not** need to survive closing the app.
  - Pending edits may be thrown away when the user leaves editing. If so, the app first warns
    the user in plain words that their changes will be lost, and lets them stay and keep
    editing.
  - A pending edit is never lost because of a scan lock. After the lock ends it is unchanged
    (REQ-SCAN-26).
  - Exception: if the change taken in removed the photo being edited (for example, another
    program deleted it), the pending edit is dropped, the user is returned to the photo's group,
    and the app explains why in plain words (REQ-SCAN-26).

#### REQ-EDIT-04: Undo a pending edit
- **Statement.** The app shall let the user throw away a pending edit and go back to the
  photo as it is on disk.
- **Priority.** Stretch · **Source.** Brief §2.8 (non-destructive editing)
- **Acceptance criteria.**
  - After throwing away the edit, the app shows the photo exactly as its original file.

#### REQ-EDIT-05: Apply an edit to the original, with confirmation
- **Statement.** The app shall let the user apply a pending edit to the original file, only
  after the user has confirmed that the original will be changed.
- **Priority.** Stretch · **Source.** Brief §2.8; CLAUDE.md "Originals are sacred"; Owner
  decision (OQ-04, OQ-10, OQ-24, OQ-41); Owner decision, Step 3 review (temporary file)
- **Acceptance criteria.**
  - Before anything is written, the app asks the user to confirm, saying in plain words that
    their original photo will be changed.
  - If the user cancels, the original file is unchanged.
  - Applying in place is offered **only for formats where it can be done safely**. For other
    formats, only saving an edited copy (REQ-EDIT-06) is offered. Which formats are safe is
    decided at design time.
  - Applying a rotation may change only the orientation recorded in the photo's details,
    without recompressing the picture (brief §2.8: changing the orientation flag is
    sufficient).
  - Applying a crop to a JPEG in place is allowed even though it slightly lowers quality. No
    special warning about quality is needed.
  - After applying, the app shows the photo as it now is on disk, and there is no pending edit
    left to apply a second time.
  - If writing fails or is interrupted (for example, the disk is full or the app is closed),
    the original file stays exactly as it was, and the user is told in plain words. The original
    is changed only by a write that fully completes (REQ-NFR-SAFE-03).
  - **The one temporary file.** So that the change is all-or-nothing, while this confirmed
    action runs the app may create **one hidden temporary file in the photo's own folder**. It
    is removed when the change completes or fails. If the app stopped part-way, it is removed
    the next time the app starts. It never appears in the app as a photo or as a left-out
    image. This is the only file the app ever creates in a tracked folder outside the copies
    folder (REQ-NFR-SAFE-02).
  - After applying, it is still the same photo, whatever the change did to its recorded
    details: it keeps its albums and the user's choices (REQ-SCAN-31).
  - Applying in place is taken in straight away, without the user asking to look for new photos
    (REQ-SCAN-09), and starts a scan lock (REQ-SCAN-26).

#### REQ-EDIT-06: Save an edited copy
- **Statement.** The app shall let the user save a copy of a photo with its pending edit
  applied, into the copies folder.
- **Priority.** Stretch · **Source.** Brief §2.8; Owner decision (OQ-20, OQ-24, OQ-41)
- **Acceptance criteria.**
  - Saving an edited copy is offered for every supported format.
  - The copy shows the edit (rotated and/or cropped).
  - The original file is unchanged.
  - The copy follows REQ-SHARE-03 (where it goes) and REQ-SHARE-06 (it starts in the
    original's albums).
  - After saving, the app tells the user in plain words that the copy has been made and that it
    is in the copies group (REQ-GROUP-12).
  - The copy is taken in straight away, without the user asking to look for new photos
    (REQ-SCAN-09), and saving it starts a scan lock (REQ-SCAN-26).

### 2.7 AI: offline tagging and search (stretch)

All AI requirements are part of one stretch feature (brief §1 item 6, §2.9). They apply only to
the **Photopher with AI** edition, except REQ-AI-01.

#### REQ-AI-01: Two editions
- **Statement.** The project shall produce two editions: Photopher, with no AI, and
  Photopher with AI, which includes the AI tagging.
- **Priority.** Stretch · **Source.** Brief §2.9; Owner decision (OQ-23)
- **Acceptance criteria.**
  - The Photopher edition contains no AI model, offers no AI features, and has no search.
  - Apart from AI tagging and search by tag, both editions behave identically.
  - The AI edition's installer may be larger (brief §2.9).

#### REQ-AI-02: Work out what is in each photo
- **Statement.** In the AI edition, the app shall work out what is in each photo (for example
  a cat, or a holiday scene) using an AI model that runs entirely on the user's computer, so
  that photos can be found by search (REQ-AI-04).
- **Priority.** Stretch · **Source.** Brief §1 item 6, §2.9; Owner decision (OQ-25); Owner
  decision, Step 3 review (tags belong to the photo's identity)
- **Acceptance criteria.**
  - A search for "cat" finds a sample photo of a cat.
  - There is **no fixed list** of tag words. The user may search for any word or short phrase
    (REQ-AI-04).
  - Tagging uses no network connection (REQ-NFR-OFF-01).
  - Tagging works with the model that comes with the app. The user cannot supply or choose a
    different model (brief §2.9, §2.10).
  - Tagging is part of the scan (REQ-SCAN-26). It is not a separate step the user sees or
    starts.
  - The user cannot add, remove or change tags.
  - Tags are used for search (REQ-AI-04). They are not a grouping choice (REQ-BROWSE-03).
  - A photo's tags belong to that photo's identity (REQ-SCAN-31). They are kept while it is
    missing (REQ-SCAN-32) and still apply if it comes back unchanged. Whenever its file changes,
    including by Photopher's own apply in place (REQ-EDIT-05), its tags are worked out again.
    A different photo at the same location gets its own tags. Stopping tracking the folder
    forgets them (REQ-SCAN-21).

#### REQ-AI-03: Tagging never touches originals
- **Statement.** Tagging shall not write anything into, or next to, the original files.
- **Priority.** Stretch · **Source.** Brief §2.3; CLAUDE.md "Originals are sacred"
- **Acceptance criteria.**
  - After tagging, every original file is unchanged and no new files exist in tracked folders.

#### REQ-AI-04: Search by tag
- **Statement.** In the AI edition, the app shall let the user search for photos by typing any
  word or short phrase describing what is in them.
- **Priority.** Stretch (priority follows REQ-AI-02) · **Source.** Owner decision (OQ-23,
  OQ-25)
- **Acceptance criteria.**
  - Searching for "cat" shows the photos with cats in them.
  - The user can type any word or short phrase in English (REQ-NFR-USE-09). There is no fixed
    list of allowed words.
  - When nothing matches, the app says so in plain words.
  - Each result can be opened large (REQ-BROWSE-02) and stepped through (REQ-BROWSE-06).
  - The user can select photos from the results and add them to an album (REQ-ALBUM-07,
    REQ-ALBUM-08).
  - There is no search by file name or folder name.

#### REQ-AI-05: Search results order
- **Statement.** The app shall order search results by relevance, most relevant first.
- **Priority.** Stretch (priority follows REQ-AI-04) · **Source.** Owner decision (OQ-25)
- **Acceptance criteria.**
  - Photos that match the search more strongly come before photos that match it less strongly.
  - If the design finds that relevance can't be provided, results are ordered by date taken
    instead, newest first, like date grouping (REQ-GROUP-09). This is decided once, at design
    time. It is not a fallback chosen search by search.

### 2.8 SETTINGS

#### REQ-SETTINGS-01: Thumbnail quality *(Withdrawn)*
- **Status.** Withdrawn (Owner decision, Step 3 review), which **overrides** brief §2.5 "Offer
  the user a setting for thumbnail quality". Thumbnails have one fixed quality, chosen at design
  time to stay within the disk budget in REQ-NFR-DISK-01 while looking sharp on the reference
  computer (section 1.7). The user cannot change it. REQ-SETTINGS-03 (the warning before a
  quality change) is withdrawn with it. This ID is kept so earlier references still make sense.

#### REQ-SETTINGS-02: Tracked folders and settings are kept
- **Statement.** The app shall remember the user's tracked folders and settings between uses.
- **Priority.** Must · **Source.** Brief §2.3; Owner decision, Step 1 review; Owner decision,
  Step 2b review; Owner decision, Step 3 review (friendly names; no thumbnail quality setting)
- **Acceptance criteria.**
  - After closing and reopening the app, the same folders are tracked, with the same friendly
    names (REQ-SCAN-33), with no need to set them up again.
  - After closing and reopening the app, larger text and high contrast are as the user set them
    (REQ-NFR-USE-07, 08, 11).
  - After closing and reopening the app, the photos are grouped by the same detail the user
    last chose (for example, date taken) (REQ-BROWSE-03).
  - After closing and reopening the app, a "don't show again" choice for the full window mode
    explanation is still in effect (REQ-BROWSE-11), until the user undoes it (REQ-SETTINGS-04).
  - Removing a tracked folder is covered by REQ-SCAN-21.

#### REQ-SETTINGS-03: Warn that a quality change takes a while *(Withdrawn)*
- **Status.** Withdrawn (Owner decision, Step 3 review), together with REQ-SETTINGS-01: there is
  no thumbnail quality setting, so there is nothing to warn about. This ID is kept so earlier
  references still make sense.

#### REQ-SETTINGS-04: Show the full window mode explanation again
- **Statement.** The app shall let the user, from the settings, have the full window mode
  explanation shown again after they chose "don't show again".
- **Priority.** Must (priority follows REQ-BROWSE-11) · **Source.** Owner decision, Step 2b
  review
- **Acceptance criteria.**
  - After the user has chosen "don't show again" (REQ-BROWSE-11), the settings offer a way, in
    plain words, to show the explanation again.
  - Once the user uses it, the explanation appears the next time full window mode is entered,
    and every time after that, until the user chooses "don't show again" once more.
  - The choice is remembered between uses (REQ-SETTINGS-02).

---

## 3. Non-functional requirements

### 3.1 Performance and scale

All performance requirements are **tested manually by the owner** on the reference computer
(a mid-range laptop about 10 years old, with 2 CPU cores (4 threads) and an SSD, running
Windows 11). There are no automated performance tests (Owner decision (OQ-26); Owner decision,
Step 3 review).

The owner gave the time and disk limits below as **targets to aim for and check by hand**.
Whether each one is achievable on the reference computer is for the high-level design to
assess and report back to the owner.

#### REQ-NFR-PERF-01: Minimum library size
- **Statement.** The app shall handle a library of at least 10,000 photos.
- **Priority.** Must (brief: "10,000 is the minimum acceptable") · **Source.** Brief §2.5;
  Owner decision (OQ-26, OQ-33); Owner decision, Step 3 review (AI edition time limit)
- **Acceptance criteria.**
  - With a test library of 10,000 photos across many folders, every Must requirement in
    section 2 passes on the reference computer.
  - The limits in REQ-NFR-PERF-02 and REQ-NFR-PERF-03 are met.
  - The app does not run out of memory or become unusable with 10,000 photos.
  - The first scan of 10,000 photos finishes in **under 24 minutes** in the Photopher edition:
    the same rate as the 50,000-photo target of 2 hours (REQ-NFR-PERF-05).
  - In the Photopher with AI edition, the limit is twice that: **under 48 minutes**, including
    tagging.

#### REQ-NFR-PERF-02: Quick to browse
- **Statement.** The app shall let the user browse groups and photos without noticeable
  waiting.
- **Priority.** Must · **Source.** Brief §1 ("quickly find and sort"); Owner decision (OQ-26,
  OQ-41); Owner decision, Step 3 review (no live watching of folders)
- **Acceptance criteria** (manual, on the reference computer):
  - Going into a group, going back, changing the grouping, and scrolling through photos show
    no lag the owner can notice.
  - Thumbnails appear within **5 seconds** of coming into view.
  - Opening a photo large shows it within **10 seconds**.
  - There is no time limit for showing changes made by other programs, because the app does not
    notice them on its own (REQ-SCAN-09). Looking for new photos when asked has the startup
    rescan's time limit (REQ-NFR-PERF-03).

#### REQ-NFR-PERF-03: Startup rescan time
- **Statement.** The app shall finish a startup rescan, or looking for new photos when asked, of
  a library with few changes in under 5 minutes.
- **Priority.** Must · **Source.** Brief §2.3, §2.5; Owner decision (OQ-05, OQ-26); Owner
  decision, Step 3 review (looking for new photos has the same time limit)
- **Acceptance criteria** (manual, on the reference computer):
  - A startup rescan of a library with few changes since last time finishes in **under 5
    minutes**, at the library size being tested (REQ-NFR-PERF-01, REQ-NFR-PERF-04).
  - The same limit applies when the user asks the app to look for new photos (REQ-SCAN-09).
  - Browsing is locked for this time (REQ-SCAN-26).

#### REQ-NFR-PERF-04: Target library size
- **Statement.** The app shall handle a library of 50,000 photos.
- **Priority.** Stretch · **Source.** Brief §2.5; Owner decision (OQ-33)
- **Acceptance criteria.**
  - With a test library of 50,000 photos across many folders, every Must requirement in
    section 2 passes on the reference computer, and the limits in REQ-NFR-PERF-02,
    REQ-NFR-PERF-03 and REQ-NFR-PERF-05 are met.
  - The app does not run out of memory or become unusable with 50,000 photos.

#### REQ-NFR-PERF-05: First scan of 50,000 photos
- **Statement.** The app shall finish the first scan of 50,000 photos in under 2 hours, or
  under 4 hours in the AI edition.
- **Priority.** Stretch (part of REQ-NFR-PERF-04) · **Source.** Owner decision (OQ-26, OQ-33);
  Owner decision, Step 3 review (AI edition time limit)
- **Acceptance criteria** (manual, on the reference computer):
  - In the Photopher edition, the first scan of a library of 50,000 photos finishes in **under
    2 hours**, including making thumbnails (REQ-SCAN-26).
  - In the Photopher with AI edition, it finishes in **under 4 hours**, including making
    thumbnails and tagging.

### 3.2 Disk use

#### REQ-NFR-DISK-01: Thumbnail storage stays within a budget
- **Statement.** The disk space used by the app's thumbnails shall stay within a fixed limit.
- **Priority.** Must · **Source.** Brief §2.5 ("the cost the owner cares about is the thumbnail
  cache's disk use"); Owner decision (OQ-27); Owner decision, Step 3 review (missing photos are
  remembered; one fixed thumbnail quality)
- **Acceptance criteria.**
  - Thumbnails have one fixed quality (REQ-SETTINGS-01, withdrawn), chosen at design time to
    stay within this limit while looking sharp on the reference computer (section 1.7).
  - The limit is an average per photo, so that it can be checked with 10,000 photos as well as
    50,000: at most **21 KB per photo** on average (under 1 GB for 50,000, taking 1 GB as
    1,024 MB). This is the limit the owner set for the former "default" quality.
  - The average is taken over the photos the app shows. Anything kept for missing photos
    (REQ-SCAN-32) counts within the same limit.

#### REQ-NFR-DISK-02: App data is kept out of the user's folders
- **Statement.** The app shall keep everything it stores (thumbnails, its list of photos,
  albums, filter corrections, settings) outside the tracked folders.
- **Priority.** Must · **Source.** Brief §2.7; CLAUDE.md "Copies go to the app-managed folder,
  never next to the original"; Owner decision, Step 3 review (temporary file)
- **Acceptance criteria.**
  - After scanning, browsing, making albums, editing and tagging, no new files or folders exist
    in any tracked folder. The only exception, once the EDIT stretch feature exists, is the
    copies folder (REQ-NFR-SAFE-02).
  - Backups of the app's own data (REQ-NFR-REL-02) are kept with the app's data, never in a
    tracked folder.
  - The one temporary file allowed while "change the original" runs (REQ-EDIT-05) is not app
    data. It exists only while that action runs, and is covered by REQ-NFR-SAFE-02.

### 3.3 Offline

#### REQ-NFR-OFF-01: No network, ever
- **Statement.** The app shall make no network connection of any kind while running.
- **Priority.** Must · **Source.** Brief §1 item 9, §2.2; CLAUDE.md "Offline, always"
- **Acceptance criteria.**
  - With network activity monitored, using every feature in both editions makes zero network
    connections.
  - Every feature works on a computer with no network connection at all.
  - There is no telemetry, no crash reporting over the network, no update check and no
    download of any kind.
  - The app never causes the computer to download a file stored only online, because it never
    opens one (REQ-SCAN-30).

#### REQ-NFR-OFF-02: Download once and done
- **Statement.** Everything the app needs shall come in its installer.
- **Priority.** Must · **Source.** Brief §1 item 9, §2.2
- **Acceptance criteria.**
  - After installing, the app (including the country lookup and, in the AI edition, the AI
    model) works fully without installing or downloading anything else.

### 3.4 Platforms and distribution

#### REQ-NFR-PLAT-01: Windows 11
- **Statement.** The app shall run on Windows 11, as the primary platform.
- **Priority.** Must · **Source.** Brief §1 item 7, §2.2; Owner decision (OQ-28)
- **Acceptance criteria.**
  - Every Must requirement passes on Windows 11.
  - Windows 10 does not need to be supported.

#### REQ-NFR-PLAT-02: Builds on Windows in CI
- **Statement.** The app shall build on Windows in continuous integration (CI).
- **Priority.** Must · **Source.** Brief §2.2 ("CI builds and tests all three", which still
  stands for Windows); Owner decision (platforms)
- **Acceptance criteria.**
  - Every change is built on Windows in CI, and the build succeeds.
  - Building on macOS and Linux is covered separately by REQ-NFR-PLAT-08 (Stretch).
- **See also.** REQ-NFR-PLAT-09 (tests pass on Windows in CI).

#### REQ-NFR-PLAT-03: Simple installer
- **Statement.** Each platform the app is released on shall have a normal installer for that
  platform that includes everything needed to run the app.
- **Priority.** Must (for Windows; macOS and Linux installers are REQ-NFR-PLAT-06, Stretch)
  · **Source.** Brief §2.2
- **Acceptance criteria.**
  - A non-technical user can install the app by running one installer, with no separate
    software to install first.

#### REQ-NFR-PLAT-04: Open source licence
- **Statement.** The app shall be published as open source under the MIT licence.
- **Priority.** Must · **Source.** Brief §2.2
- **Acceptance criteria.**
  - The app's own code is MIT-licensed.

#### REQ-NFR-PLAT-05: Allowed third-party licences
- **Statement.** The app shall only include third-party parts whose licences are allowed by
  the project.
- **Priority.** Must · **Source.** Brief §2.2 (LGPL acceptable); CLAUDE.md (allowed licences);
  ADR 0003; Owner decision, Step 3 review (the list lives in ADR 0003)
- **Acceptance criteria.**
  - Every third-party part is under a licence on the allowed list in ADR 0003, unless the owner
    has explicitly approved otherwise.

#### REQ-NFR-PLAT-06: macOS and Linux releases
- **Statement.** The project shall release installers for macOS and Linux.
- **Priority.** Stretch · **Source.** Brief §1 item 8, §2.2; Owner decision (platforms, OQ-28)
- **Acceptance criteria.**
  - A macOS installer and a Linux installer exist, each meeting REQ-NFR-PLAT-03, and every Must
    requirement passes on each platform.
  - Depends on REQ-NFR-PLAT-08 and REQ-NFR-PLAT-10 (building and testing on macOS and Linux).
  - No particular macOS versions or Linux distributions are required for now.
- **Note.** This cannot be tested with the project's current equipment (Owner decision, Step 3
  review).

#### REQ-NFR-PLAT-07: Nothing rules out macOS and Linux
- **Statement.** Every architecture and library choice shall work on Windows, macOS and Linux,
  so that the design and code do not rule out macOS and Linux.
- **Priority.** Must · **Source.** Brief §2.2 ("macOS and Linux come from the same codebase");
  Owner decision (platforms)
- **Acceptance criteria.**
  - Every library used by the parts of the app shared across platforms is available for, and
    documented as supported on, Windows, macOS and Linux. (Libraries used only inside a
    platform-specific part, which may be a stub on macOS and Linux, are exempt.)
  - Wherever any part is implemented differently per platform, the high-level design gives a
    short sentence explaining how it could in principle be done on macOS and Linux.
  - In the code, a stub for macOS and Linux is enough for each such part.
  - Windows-only behaviour (for example, suggesting Windows-specific folders, telling which
    folders are hidden or system folders, REQ-SCAN-29, telling which files are stored only
    online, REQ-SCAN-30, telling which drive a tracked folder is on and its label, REQ-SCAN-23
    and REQ-SCAN-33, or telling when a tracked folder's drive is plugged in or a folder becomes
    reachable again, REQ-SCAN-23) is kept to
    clearly identified places,
    and is never assumed by the rest of the app.
  - This stays a Must even though macOS and Linux cannot be tested with the project's current
    equipment (Owner decision, Step 3 review).

#### REQ-NFR-PLAT-08: Builds on macOS and Linux
- **Statement.** The app shall build on macOS and Linux from the same code as the Windows app.
- **Priority.** Stretch · **Source.** Owner decision (platforms), which overrides brief §2.2
  "CI builds and tests all three" for macOS and Linux
- **Acceptance criteria.**
  - On each of macOS and Linux, a build from the same code as the Windows app succeeds.
- **Note.** This cannot be tested with the project's current equipment (Owner decision, Step 3
  review).
- **See also.** REQ-NFR-PLAT-10 (tests pass on macOS and Linux).

#### REQ-NFR-PLAT-09: Automated tests pass on Windows in CI
- **Statement.** The app's automated tests shall pass on Windows in continuous integration.
- **Priority.** Must · **Source.** Brief §2.2 ("CI builds and tests all three", which still
  stands for Windows); Owner decision (platforms)
- **Acceptance criteria.**
  - Every change runs all automated tests on Windows in CI, and they all pass.

#### REQ-NFR-PLAT-10: Automated tests pass on macOS and Linux
- **Statement.** The app's automated tests shall pass on macOS and Linux.
- **Priority.** Stretch · **Source.** Owner decision (platforms), which overrides brief §2.2
  "CI builds and tests all three" for macOS and Linux
- **Acceptance criteria.**
  - On each of macOS and Linux, all automated tests pass.
- **Note.** This cannot be tested with the project's current equipment (Owner decision, Step 3
  review).

### 3.5 Ease of use for a non-technical user

#### REQ-NFR-USE-01: Plain words
- **Statement.** Everything the app says to the user shall be in plain, everyday words, with
  no technical jargon.
- **Priority.** Must · **Source.** Brief §2.1; CLAUDE.md "Plain words"; section 1.2
- **Acceptance criteria.**
  - No user-facing text uses technical terms such as EXIF, metadata, cache, directory, index,
    HEIC, codec, CLIP or model. (The owner approves the final word list.)
  - The app may use folder names, the idea of going "up" a folder, and the format names JPEG
    and PNG, because the user knows these (section 1.2).
  - Error messages say what happened and what the user can do, without codes or technical
    detail. This includes messages about the app's own failures (REQ-NFR-REL-01).

#### REQ-NFR-USE-02: Obvious to use
- **Statement.** The main tasks shall be easy for a non-technical person to do without help.
- **Priority.** Must · **Source.** Brief §2.1; CLAUDE.md "big obvious controls"; Owner
  decision (OQ-42)
- **Acceptance criteria.**
  - A non-technical tester, with no instructions, can do all of these:
    - start the app and accept suggested folders;
    - add another folder;
    - find the photos from a given month and year;
    - open a photo large;
    - copy a photo and paste it into another program;
    - make an album and add a photo to it;
    - select several photos from different groups and add them to an album.
  - The controls for these tasks are large and clearly labelled, and do not depend on hidden
    gestures, right-click menus or keyboard shortcuts alone.
  - For starting a selection, the visible control is the "Select" button (REQ-ALBUM-11).

#### REQ-NFR-USE-03: No surprises
- **Statement.** The app shall never do anything to the user's files that the user did not ask
  for.
- **Priority.** Must · **Source.** Brief §2.1; CLAUDE.md "no surprises", "Originals are sacred"
- **Acceptance criteria.**
  - The only action that changes an original file is applying an edit in place
    (REQ-EDIT-05).
  - Every file the app creates is one the user asked for (an edited copy), the app's own data
    (REQ-NFR-DISK-02), or the one temporary file used while a confirmed "change the original"
    action runs (REQ-EDIT-05).
  - When the app itself goes wrong, the user is told in plain words (REQ-NFR-REL-01).

#### REQ-NFR-USE-04: Clarity before polish
- **Statement.** Where clarity and visual polish pull in different directions, the app shall
  choose clarity.
- **Priority.** Must · **Source.** Brief §2.1
- **Acceptance criteria.**
  - Each such trade-off is written down and shown to the owner at the review for that step.

#### REQ-NFR-USE-05: Confirm before changing an original
- **Statement.** The app shall ask the user to confirm before it changes an original file.
- **Priority.** Must (applies once the EDIT feature exists) · **Source.** Brief §2.8;
  CLAUDE.md "Originals are sacred"
- **Acceptance criteria.**
  - Every action that would change an original asks for confirmation first, in plain words
    (REQ-EDIT-05).
  - Cancelling the confirmation leaves the original unchanged.

#### REQ-NFR-USE-06: The user can tell when the app is busy
- **Statement.** During every scan lock (section 1.5, REQ-SCAN-26), the app shall show that it
  is busy straight away, and, once the lock has lasted about a second, a progress bar saying how
  far the work has got.
- **Priority.** Must · **Source.** Brief §2.1 (non-technical user); CLAUDE.md "no surprises";
  Owner decision (OQ-05, OQ-27); Owner decision, Step 2 review
- **Acceptance criteria.**
  - As soon as any scan lock starts, a small busy sign (a spinner) appears in the middle of the
    screen, and the controls that are locked look unavailable.
  - Once the lock has lasted about a second, the busy sign is replaced by the progress bar. A
    lock that ends sooner shows only the busy sign, so very short locks do not flash a panel.
  - During each kind of scan lock (first scan, startup rescan, a folder added later, looking for
    new photos when asked, a folder reachable again, changes Photopher makes itself) that lasts
    longer than about a second, a progress bar is visible and moves forward as the work goes on.
  - Next to it, plain words say that browsing will be available when the work finishes.
  - When the work finishes, the progress bar goes away.

#### REQ-NFR-USE-07: Larger text
- **Statement.** The app shall let the user make its text larger.
- **Priority.** Must (priority follows REQ-NFR-USE-02) · **Source.** Owner decision (OQ-29)
- **Acceptance criteria.**
  - The user can choose a larger text size, and all text in the app gets larger.
  - With larger text, no text is cut off or overlaps, and every task in REQ-NFR-USE-02 can
    still be done.
  - Where the computer has its own text size setting, larger text also starts and follows as
    REQ-NFR-USE-11 says.
  - This also holds in the smallest window size (REQ-NFR-USE-12).

#### REQ-NFR-USE-08: High contrast
- **Statement.** The app shall offer a high-contrast appearance.
- **Priority.** Must (priority follows REQ-NFR-USE-02) · **Source.** Owner decision (OQ-29)
- **Acceptance criteria.**
  - The user can switch to a high-contrast appearance, in which text and controls stand out
    clearly from their background.
  - Every task in REQ-NFR-USE-02 can still be done in high contrast.
  - Where the computer has its own high-contrast setting, the high-contrast appearance also
    starts and follows as REQ-NFR-USE-11 says.

#### REQ-NFR-USE-09: English
- **Statement.** The app shall be in English.
- **Priority.** Must · **Source.** Owner decision (OQ-30)
- **Acceptance criteria.**
  - All user-facing text, country names (REQ-GROUP-08) and tags (REQ-AI-02) are in English.

#### REQ-NFR-USE-10: Other languages can be added later
- **Statement.** The app shall allow other languages to be added later without changing how it
  behaves.
- **Priority.** Must · **Source.** Owner decision (OQ-30)
- **Acceptance criteria.**
  - Adding a test language only needs translated text to be supplied. After that, all
    user-facing text appears in the test language, and the app behaves the same.

#### REQ-NFR-USE-11: Follow the computer's own text size and contrast settings
- **Statement.** For larger text (REQ-NFR-USE-07) and high contrast (REQ-NFR-USE-08), the app
  shall follow the computer's own matching accessibility setting, unless the user has changed
  that same choice inside the app.
- **Priority.** Must (priority follows REQ-NFR-USE-07 and 08) · **Source.** Owner decision,
  Step 2b review
- **Acceptance criteria.**
  - The two choices are handled separately: what happens to one never changes the other.
  - **At first start.** If the computer's high-contrast setting is on, the app starts in high
    contrast. If the computer is set to show text larger than its standard size, the app starts
    with larger text. Otherwise each starts off.
  - **While the app is running.** When the computer's setting changes, the app's matching
    choice changes to follow it, without the app being restarted.
  - **Between runs.** If the computer's setting changed while the app was closed, the app
    follows the new setting when it next starts.
  - **The user's own choice wins.** Once the user has changed a choice inside the app, that
    choice stays as the user set it: later changes to the computer's setting do not change it,
    whether the app is running or closed at the time. This holds after closing and reopening
    the app (REQ-SETTINGS-02).
  - Changing one choice inside the app does not stop the other from following the computer.
  - **Where the computer has no such setting.** On a supported platform that has no matching
    setting, that choice starts off and only the user's own choice in the app applies.

#### REQ-NFR-USE-12: Works fully in a small window
- **Statement.** The app shall work fully in a window as small as 1024 × 640, in both normal and
  larger text.
- **Priority.** Must · **Source.** Owner decision, Step 2b review
- **Acceptance criteria.**
  - With the app's window at 1024 × 640, every task the app offers can be done, including every
    task in REQ-NFR-USE-02.
  - At that size, no text or control is cut off, and nothing overlaps.
  - Both hold with normal text and with larger text (REQ-NFR-USE-07).
  - Scrolling to reach something is acceptable where the UX step allows it.
  - The same holds at any window size larger than 1024 × 640. No largest window size is set.

### 3.6 Safety of originals

#### REQ-NFR-SAFE-01: Originals are never changed without confirmation
- **Statement.** The app shall never move, rename, change or delete an original file, except
  when the user applies an edit in place and confirms it.
- **Priority.** Must · **Source.** Brief §1 item 3, §2.3, §2.8; CLAUDE.md "Originals are
  sacred"
- **Acceptance criteria.**
  - Every original file has exactly the same content, name, location and date modified as
    before, after any of these:
    - scanning, including looking for new photos when asked;
    - browsing and grouping;
    - album changes;
    - copying to the clipboard;
    - stopping tracking a folder;
    - marking a filtered-out image as a photo;
    - editing (without applying) and saving an edited copy;
    - tagging.
  - The app offers no way to delete, move or rename an original.

#### REQ-NFR-SAFE-02: Nothing is written next to originals
- **Statement.** The app shall never create files in the tracked folders, except inside the
  copies folder and the one temporary file allowed while the user's confirmed "change the
  original" action runs.
- **Priority.** Must · **Source.** Brief §2.7, §2.8; CLAUDE.md; Owner decision (OQ-02); Owner
  decision, Step 3 review (temporary file)
- **Acceptance criteria.**
  - Edited copies go only to the copies folder.
  - The app's own data goes only to its own storage (REQ-NFR-DISK-02).
  - After any use of the app, the list of files in every tracked folder is unchanged, apart
    from changes made by other programs. The only exception, once the EDIT stretch feature
    exists, is new copies in the copies folder, if the user has tracked a folder that contains
    it.
  - **Exactly one exception while an action runs** (EDIT stretch feature): while the user's
    confirmed "change the original" action runs (REQ-EDIT-05), the app may create one hidden
    temporary file in that photo's folder, so that the change is all-or-nothing. Once the
    action completes or fails, the file is gone. If the app stopped part-way, it is gone after
    the app next starts (REQ-NFR-SAFE-03).

#### REQ-NFR-SAFE-03: Applying in place is safe if interrupted
- **Statement.** If applying an edit in place fails or is interrupted, the original file shall
  stay exactly as it was.
- **Priority.** Stretch (part of the EDIT feature) · **Source.** Brief §2.8; CLAUDE.md
  "Originals are sacred"; Owner decision, Step 3 review (temporary file)
- **Acceptance criteria.**
  - Simulating a failure part-way through writing (for example, a full disk or the app being
    closed) leaves the original exactly as it was before: same content, same date modified.
  - The original is changed only by a write that fully completes.
  - The one hidden temporary file that may be made in the photo's folder (REQ-EDIT-05,
    REQ-NFR-SAFE-02) is removed when the change completes or fails. After a simulated stop
    part-way, it is removed the next time the app starts, and the original is still exactly as
    it was.

### 3.7 When the app itself goes wrong

These cover Photopher's own failures. Problems with the user's files (a damaged photo, a folder
the app may not open) are covered by REQ-SCAN-11 and REQ-SCAN-19.

#### REQ-NFR-REL-01: The app's own failures are explained in plain words
- **Statement.** When something goes wrong in the app itself, the app shall tell the user, in
  plain words, what happened and what they can do.
- **Priority.** Must (priority follows REQ-NFR-USE-03) · **Source.** Owner decision, Step 3
  review; Brief §2.1; CLAUDE.md "no surprises"
- **Acceptance criteria.**
  - The failures covered include at least:
    - the disk holding the app's own data is full;
    - the app's own data is found to be damaged (see REQ-NFR-REL-02);
    - something unexpected stops a scan before it finishes;
    - something unexpected stops the app.
  - For each, the user sees a notice that says what happened and what they can do (for
    example, free up space on the disk, or close and reopen the app).
  - If the app stopped unexpectedly, the notice is shown the next time it starts.
  - Notices follow REQ-NFR-USE-01: plain words, no error codes, no technical detail.
  - No original file is affected by any of these failures (REQ-NFR-SAFE-01).
  - Nothing is sent over the network about the failure (REQ-NFR-OFF-01).
  - How and where the notice is shown is left to the UX step.

#### REQ-NFR-REL-02: Damaged app data is restored automatically
- **Statement.** If the app's own data (its list of photos, albums, filter corrections and
  settings, REQ-NFR-DISK-02) is found to be damaged, the app shall restore it automatically from
  a backup made when the app last started cleanly.
- **Priority.** Must (priority follows REQ-ALBUM-06 and REQ-SETTINGS-02) · **Source.** Owner
  decision, Step 3 review
- **Acceptance criteria.**
  - Each time the app starts and finds its own data undamaged, it keeps a backup of that data.
  - When the app finds its data damaged, it restores the backup without the user having to do
    anything, then carries on starting up as normal, including the startup rescan
    (REQ-SCAN-08).
  - At most, the user loses what changed since the last clean start (for example, an album
    made or a photo marked since then). Everything from before that start is back as it was.
  - The user is told in plain words that the app repaired itself and that recent changes may
    have been lost (REQ-NFR-REL-01).
  - Backups are kept with the app's own data, never in a tracked folder (REQ-NFR-DISK-02).
  - What happens if no usable backup exists is an open question (OQ-44).

---

## 4. Out of scope

Carried over from the brief (§2.10), plus what the brief and the owner decisions rule out
elsewhere:

- **Duplicate detection.** A possible future feature: find duplicates, offer to stop tracking or
  delete one.
- **Map view.** (Country grouping, REQ-GROUP-08, is not a map.)
- **User-supplied or alternative AI models.**
- **Whole-drive scanning started by the app.** The user may still pick the top of a drive
  themselves, after a warning (REQ-SCAN-24).
- **Relocating moved files.** A photo moved outside the tracked folders simply disappears. A
  photo moved within them is treated as a new photo (REQ-SCAN-10). Keeping a photo's identity
  when it moves is not required, though not ruled out (REQ-SCAN-31).
- **Watching tracked folders for changes while the app is running.** Changes made by other
  programs are taken in at startup, when a folder becomes reachable again, and when the user
  asks the app to look for new photos (REQ-SCAN-09).
- **A thumbnail quality setting.** Thumbnails have one fixed quality (REQ-SETTINGS-01 and 03,
  withdrawn; REQ-NFR-DISK-01).
- **Left-out images in the groups.** No "N images left out" note on folder groups, and no
  folder group just for left-out or ignored images. They are reviewed in one place
  (REQ-SCAN-20, REQ-GROUP-04).
- **Finding a tracked folder's drive under a different drive letter.** Not required, though not
  ruled out. Until its own drive is back in the same place, the folder is unavailable
  (REQ-SCAN-23).
- **Moving, renaming, reorganising or deleting the user's files** (brief §1 item 3, §2.3).
- **Any network feature**: online sync, cloud upload, sharing to online services, updates,
  telemetry (brief §1 item 9, §2.2; REQ-NFR-OFF-01).
- **Folders kept in sync with an online service** (for example OneDrive). Photopher works with
  local folders only, and these folders are not supported (section 1.1; REQ-SCAN-22,
  withdrawn). The OneDrive folder is not suggested (REQ-SCAN-02). The only related behaviour is
  a safety net with nothing shown to the user: files stored only online are never opened and are
  treated as if they were not there (REQ-SCAN-30).
- **Hidden and system folders** inside a tracked folder (REQ-SCAN-29).
- **Editing beyond rotate and crop** (brief §2.8 lists only these).
- **Sharing by making a plain copy** of a photo (REQ-SHARE-02, withdrawn). The only way to
  share is the clipboard.
- **Pending edits that survive closing the app** (REQ-EDIT-03).
- **Suggesting phone-backup folders** (REQ-SCAN-02).
- **Grouping by AI tags, and editing tags.** Tags are for search only (REQ-AI-02, REQ-AI-04).
- **Search by file or folder name** (REQ-AI-04).
- **Acting on a selection other than adding it to an album** (REQ-ALBUM-08).
- **Video types other than MP4, and editing videos** (REQ-SCAN-15).
- **Windows 10** (REQ-NFR-PLAT-01).
- **Automated performance tests** (section 3.1).
- **A "no grouping" choice or list of all photos.** There is always a grouping; the default is
  folder location (REQ-BROWSE-03).
- **A separate group for photos with an unknown detail.** Such photos sit loose at the top
  level instead (REQ-GROUP-07).
- **Opening the copies folder from the app** (REQ-SHARE-04, withdrawn).
- **A fixed list of search words.** Any word or short phrase can be searched (REQ-AI-04).
- **Using the app while a scan lock is in progress** (REQ-SCAN-26).

---

## 5. Traceability summary

| Source | Requirements |
|---|---|
| Brief §1 item 1: Scan device, filter photos | REQ-SCAN-01 to 33 (22 withdrawn; 29 to 33 from owner decisions, Step 3 review) |
| Brief §1 item 2: Sort, categorise, view; metadata | REQ-BROWSE-01 to 13 (10 to 13 from an owner decision, Step 2b review), REQ-GROUP-01 to 13 (10 merged into 08). **Override:** file dates are never used to date a photo (REQ-BROWSE-04). |
| Brief §1 item 3: Files stay where they are | REQ-SCAN-10, 12, 13, 18, 31, REQ-NFR-SAFE-01, 02 |
| Brief §1 item 4: Share (clipboard, copy) | REQ-SHARE-01 (Must); REQ-SHARE-03, 05, 06 (copies folder, Stretch as part of EDIT). **Override:** "make copy" for sharing withdrawn (REQ-SHARE-02). REQ-SHARE-04 withdrawn. |
| Brief §1 item 5: Rotate and crop (stretch) | REQ-EDIT-01 to 06, REQ-NFR-SAFE-03, REQ-NFR-USE-05; and, because copies come only from editing, REQ-SHARE-03, 05, 06 and REQ-GROUP-12 |
| Brief §1 item 6: AI tags (stretch) | REQ-AI-01 to 05 |
| Brief §1 item 7: Windows | REQ-NFR-PLAT-01, 02, 03, 09 |
| Brief §1 item 8: Mac and Linux (stretch) | REQ-NFR-PLAT-06 (installers, Stretch), REQ-NFR-PLAT-07 (nothing rules them out, Must), REQ-NFR-PLAT-08 (build, Stretch), REQ-NFR-PLAT-10 (tests, Stretch) |
| Brief §1 item 9: Offline, download once | REQ-NFR-OFF-01, 02, REQ-SCAN-30 (never causes a download of a file stored only online) |
| Brief §1 "Conditions on the code" | Covered by CLAUDE.md (coding and testing rules). These are rules for how the code is written, not product requirements, so there are no REQ IDs for them. |
| Brief §2.1 Non-technical user, clarity | REQ-NFR-USE-01 to 12, REQ-SCAN-19, REQ-NFR-REL-01, 02 |
| Brief §2.2 Platform, distribution, licence | REQ-NFR-PLAT-01 to 10, REQ-NFR-OFF-01. CI build and test on Windows still stands (REQ-NFR-PLAT-02, 09). **Override:** CI for macOS and Linux (see 5.1). |
| Brief §2.3 Scanning and tracking | REQ-SCAN-01 to 33 (22 withdrawn). **Overrides:** phone-backup and OneDrive suggestions (REQ-SCAN-02), whole drives (REQ-SCAN-24), no live watching (REQ-SCAN-09). |
| Brief §2.4 Missing files | REQ-SCAN-10, 18, 23, 31, 32 |
| Brief §2.5 Scale, thumbnail quality | REQ-NFR-PERF-01 to 05, REQ-NFR-DISK-01. **Override:** no thumbnail quality setting (REQ-SETTINGS-01 and 03, withdrawn). |
| Brief §2.6 Browsing, grouping, albums, country | REQ-BROWSE-*, REQ-GROUP-*, REQ-ALBUM-* |
| Brief §2.7 Sharing, copies folder | REQ-SHARE-*, REQ-NFR-SAFE-02 |
| Brief §2.8 Editing | REQ-EDIT-*, REQ-NFR-SAFE-03 |
| Brief §2.9 AI tagging, two builds | REQ-AI-* |
| Brief §2.10 Out of scope | Section 4. **Override:** whole-drive scanning when the user picks a drive (REQ-SCAN-24). |
| Brief §3 Open questions 1 to 5 | All decided: REQ-ALBUM-03 (Q1), REQ-SHARE-03 (Q2), REQ-SCAN-07 (Q3), REQ-EDIT-05 (Q4), REQ-SCAN-26 (Q5). |
| Owner decisions in the Step 1 review | Every requirement whose source says "Owner decision (OQ-nn)", "Owner decision (platforms)" or "Owner decision, Step 1 review". |
| Owner decisions in later reviews | Requirements whose source names the review, e.g. "Owner decision, Step 2 review". Where an owner decision from a later review overrides the brief, section 5.1 lists it. Step 2 review: REQ-SCAN-21, REQ-SHARE-01, REQ-NFR-USE-06. Step 2b review: follow the computer's own high-contrast and text size settings unless the user has changed that choice in the app (REQ-NFR-USE-07, 08, 11); full window mode for the photo view (REQ-BROWSE-10 to 13, REQ-SETTINGS-02, 04), and arrow keys in the photo view (REQ-BROWSE-06); the app works fully in a window as small as 1024 × 640, in normal and larger text (REQ-NFR-USE-12). Step 3 review: local folders only, and folders kept in sync with an online service are not supported (REQ-SCAN-22 withdrawn; REQ-SCAN-02, REQ-NFR-OFF-01, REQ-NFR-PLAT-07, sections 1.1, 1.2 and 4); as a safety net with nothing shown to the user, files stored only online are never opened and are treated as if they were not there (REQ-SCAN-30, REQ-NFR-OFF-01, REQ-NFR-PLAT-07, sections 1.1, 1.5 and 4); hidden and system folders are skipped (REQ-SCAN-29, REQ-SCAN-05, 24, REQ-GROUP-04); folder chains combine at the top level too (REQ-GROUP-04, 05, 11, REQ-SCAN-27); one temporary file while changing an original (REQ-EDIT-05, REQ-NFR-SAFE-02, 03, REQ-NFR-DISK-02, REQ-NFR-USE-03); the app's own failures and damaged app data (REQ-NFR-REL-01, 02); reference computer has 2 CPU cores (sections 1.7, 3.1); AI edition first-scan limits doubled (REQ-NFR-PERF-01, 05); allowed licences listed in ADR 0003 (REQ-NFR-PLAT-05); macOS and Linux cannot be tested with current equipment (REQ-NFR-PLAT-06, 07, 08, 10); what a photo is: its location plus its file, told apart from an edit by its recorded date taken and camera (REQ-SCAN-31; REQ-SCAN-08, 09, 10, 20, 25, 26, REQ-ALBUM-06, REQ-EDIT-05, section 1.5); missing photos remembered while their folder is tracked (REQ-SCAN-32; REQ-SCAN-10, 30, REQ-GROUP-07, REQ-ALBUM-06, REQ-NFR-DISK-01, section 1.5); stopping tracking forgets the folder completely, and its warning counts only photos the user can see (REQ-SCAN-21, 30; OQ-45 closed); a different drive in the same place is not the tracked folder (REQ-SCAN-23, REQ-NFR-PLAT-07, sections 1.5 and 4); tags belong to the photo's identity (REQ-AI-02); every tracked folder has a friendly name, used instead of a path or drive letter wherever the app refers to that folder (REQ-SCAN-33; REQ-SCAN-01, 02, 12, 23, 24, 26, REQ-GROUP-04, REQ-SETTINGS-02, section 1.5), filled in from the drive's label for the top of a drive (REQ-SCAN-33, 24); a folder is checked when it becomes reachable again (REQ-SCAN-23, 26, REQ-NFR-PLAT-07); no live watching of folders: changes are taken in at startup, when a folder becomes reachable again, and when the user asks to look for new photos, and a photo found gone when used is removed at once (REQ-SCAN-09, 26, 30, REQ-EDIT-05, 06, REQ-NFR-PERF-02, 03, REQ-NFR-USE-06, REQ-NFR-SAFE-01, sections 1.5, 4 and 5.1); no thumbnail quality setting (REQ-SETTINGS-01 and 03 withdrawn; REQ-SCAN-26, REQ-SETTINGS-02, REQ-NFR-DISK-01, sections 1.5, 4 and 5.1); left-out images reviewed in one place, with a way to ignore all of a folder's waiting images at once (undoable), and folder groups depend only on photos (REQ-SCAN-20, 28, REQ-GROUP-01, 04, 05, 11, sections 1.5 and 4). |

### 5.1 Where owner decisions override the brief

| Brief says | Owner decision | Requirements |
|---|---|---|
| §1 item 4, §2.7: share by "make copy" | Removed. Copies are made only by editing. Share by clipboard only. | REQ-SHARE-02 (withdrawn), REQ-SHARE-01, REQ-EDIT-06 |
| §1 item 2: details "extracted from the file metadata or image metadata" | Never use file creation or modification dates **to date a photo**. Use only what is recorded in the photo. File dates may be used for other purposes, such as spotting changed files. | REQ-BROWSE-04, REQ-GROUP-07 |
| §2.3: suggest "phone-backup folders" | No phone-backup suggestions. | REQ-SCAN-02 |
| §2.3: suggest "OneDrive" | Local folders only. OneDrive is not suggested, and folders kept in sync with an online service are not supported. As a safety net only, the app never opens a file stored only online and treats it as if it were not there, with nothing shown to the user. | REQ-SCAN-02, REQ-SCAN-22 (withdrawn), REQ-SCAN-30, section 1.1, section 4 |
| §2.3 "Never scan whole drives", §2.10 "Whole-drive scanning" | The user may pick a drive's top folder, after a warning. The app still never does so by itself. | REQ-SCAN-04, REQ-SCAN-24 |
| §2.2 "CI builds and tests all three" | Still Must for Windows. Building and testing on macOS and Linux is Stretch, and CI is not required to run on them: they cannot be tested with the project's current equipment. | REQ-NFR-PLAT-02, 09 (Windows, Must); REQ-NFR-PLAT-07; REQ-NFR-PLAT-08, 10 (macOS and Linux, Stretch) |
| §2.3 "While running: watch tracked folders live for added, changed and removed files" | No live watching. Changes are taken in at startup, when a folder becomes reachable again, and when the user asks the app to look for new photos. Changes Photopher makes itself are taken in straight away. | REQ-SCAN-09, REQ-NFR-PERF-02, 03 |
| §2.5 "Offer the user a setting for thumbnail quality" | No setting. Thumbnails have one fixed quality within the disk budget. | REQ-SETTINGS-01, 03 (withdrawn), REQ-NFR-DISK-01 |
| §2.5 "Target: 50,000 photos" | 50,000 is a stretch goal. 10,000 stays the minimum. | REQ-NFR-PERF-01, 04, 05 |

---

## 6. Open questions

The history of the questions already answered, and how each was decided, is in
`docs/01-requirements-decisions.md`. None of the questions below blocks the UX or design
steps.

### OQ-44: What happens if the app's data is damaged and no usable backup exists?
- **Why it matters.** REQ-NFR-REL-02 restores damaged app data from the backup made at the last
  clean start. There may be no usable backup, for example on the very first start, or if the
  backup is damaged too. The app's data includes the tracked folders, albums, filter
  corrections and settings, so starting afresh would lose all of them.
- **Options.**
  - (a) Start afresh, as on first use, and tell the user in plain words that their albums and
    choices could not be recovered.
  - (b) Keep more than one backup, so that an older one can be used.
  - (c) Something else (please say).
- **Affects.** REQ-NFR-REL-01, REQ-NFR-REL-02.

OQ-45 (whether the stop-tracking warning counts photos stored only online) is closed: the
warning counts only photos the user can see (REQ-SCAN-21).

### OQ-46: Can the user track a folder in the same place as a tracked folder on another drive?
- **Why it matters.** A tracked folder belongs to the drive it was on (REQ-SCAN-23). Say
  `E:\Photos` is tracked from USB stick "Foo". Today SSD "Bar" is plugged in as `E:`, so the
  tracked `E:\Photos` is unavailable. If the user now picks `E:\Photos` (on "Bar") to track,
  there would be two tracked folders with the same location, on different drives, with only one
  reachable at a time. The same happens after reformatting a drive, unless the user first stops
  tracking the old folder. Something similar happens if "Foo" comes back as `F:` and the user
  tracks `F:\Photos`: its photos appear as new photos, while the old `E:\Photos` photos are
  still shown, marked as unavailable.
- **Options.**
  - (a) Allow it. Both are tracked; whichever drive is plugged in is reachable, the other is
    unavailable. Both appear as top-level groups, each under its own friendly name.
  - (b) Don't allow it. The app says, in plain words, that a folder in that place is already
    tracked from a different drive, and that the user can stop tracking that one first
    (REQ-SCAN-21).
  - (c) Something else (please say).
  - Either way, the two would need different friendly names (REQ-SCAN-33), so they could be
    told apart.
- **Affects.** REQ-SCAN-01, REQ-SCAN-03, REQ-SCAN-21, REQ-SCAN-23, REQ-SCAN-33, REQ-GROUP-04.
