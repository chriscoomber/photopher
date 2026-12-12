# Requirements decision log

> **What this document is.** A record of how the requirements in `docs/01-requirements.md`
> were decided: the open questions asked during Step 1, the options offered, the owner's
> answers in each Step 1 review round (all on 2026-12-10), readings that were later replaced,
> and the requirement changes made in later reviews (Step 2, Step 2b and Step 3, the last
> sections).
>
> **This is not an input to later steps.** `docs/01-requirements.md` stands on its own and
> states every decision. Where the two differ, the requirements document is correct. This log
> is kept only so the owner can see why a requirement says what it says.
>
> Short tags such as "Owner decision (OQ-16)" in the requirements point to the entries below.
> Tags such as "Owner decision, Step 1 review" (with no OQ number) point to section 3. Tags such
> as "Owner decision, Step 2 review", "Owner decision, Step 2b review" or "Owner decision,
> Step 3 review" point to the last sections.

---

## 1. Assumptions about the user

These were stated as assumptions in the first draft and confirmed by the owner. The
requirements document now states them as plain facts in §1.2.

- **A-1 (Confirmed, owner's Step 1 review answers, 2026-12-10 (second round)).** The user can
  do everyday computer tasks: open an app, click, scroll, type a short name, and paste a picture
  into an email or document.
- **A-2 (Confirmed, with details, owner's Step 1 review answers, 2026-12-10).** The user does
  not know most technical terms, such as metadata. However, they **do** understand basic folder
  navigation (a folder's name, going "up" a level). They know that different files come in
  different formats, and they recognise **PNG** and **JPEG**.

---

## 2. What each review round changed

| Source | Requirements |
|---|---|
| Owner's Step 1 review decision, 2026-12-10 (platforms) | REQ-NFR-PLAT-02, 06 to 10 |
| Owner's Step 1 review answers, 2026-12-10 | Every requirement whose source line cites them. New: REQ-SCAN-20 to 27, REQ-BROWSE-06 to 09, REQ-GROUP-11, 12, REQ-ALBUM-07 to 10, REQ-SHARE-05, 06, REQ-AI-04, 05, REQ-NFR-PERF-05, REQ-NFR-USE-07 to 10. |
| Owner's Step 1 review answers, 2026-12-10 (second round) | New: REQ-GROUP-13, REQ-SETTINGS-03. Withdrawn: REQ-SHARE-04. Changed: REQ-SCAN-01, 03, 07, 08, 09, 10, 14 (OQ-31 a), 20, 25, 26, 27; REQ-BROWSE-03, 04, 06; REQ-GROUP-02, 04, 05, 06, 07, 09, 11; REQ-ALBUM-06, 07; REQ-EDIT-05; REQ-AI-02, 04, 05; REQ-SETTINGS-01; REQ-NFR-PERF-01, 02, 03, 05; REQ-NFR-DISK-01; REQ-NFR-USE-06. |
| Owner's Step 1 review answers, 2026-12-10 (third round) | New: REQ-SCAN-28 (OQ-40 b, Stretch), REQ-ALBUM-11 (OQ-42 b, Should). Changed: REQ-SCAN-09, 20, 26; REQ-BROWSE-02, 03; REQ-GROUP-02, 03, 07, 09; REQ-ALBUM-07; REQ-EDIT-03, 05, 06; REQ-SETTINGS-03; REQ-NFR-PERF-01, 02; REQ-NFR-USE-02; glossary ("Group", "Scan lock"); section 4. |
| Owner's Step 1 review answers, 2026-12-10 (fourth round) | OQ-43 (1a, 2a); REQ-ALBUM-11 raised to Must; right-click no longer required; reviewer proposals 1 to 5 accepted (section 3 below). Changed: REQ-SCAN-07, 26, 28; REQ-BROWSE-02, 03; REQ-GROUP-04, 05, 06, 07, 09, 11; REQ-ALBUM-07, 11; REQ-SHARE-05; REQ-EDIT-03; REQ-SETTINGS-02; REQ-NFR-USE-02. |
| Owner decision (Step 3 review, 2026-12-11) | New: REQ-SCAN-29, 30, 31, 32, 33, REQ-NFR-REL-01, 02, OQ-44, OQ-45, OQ-46 (all three since closed). Stub entries for retired IDs removed (item 29). Withdrawn: REQ-SCAN-22. Changed: REQ-SCAN-01, 02, 05, 08, 09, 10, 11, 12, 20, 21, 22 (note only), 23, 24, 25, 26, 27; REQ-GROUP-04, 05, 07, 11; REQ-ALBUM-06; REQ-EDIT-05; REQ-AI-02; REQ-NFR-PERF-01, 02, 05; REQ-NFR-DISK-01, 02; REQ-NFR-OFF-01; REQ-NFR-PLAT-05, 06, 07, 08, 10; REQ-NFR-USE-01, 03, 06; REQ-NFR-SAFE-01, 02, 03; REQ-SCAN-28; REQ-GROUP-01; REQ-EDIT-06; REQ-NFR-PERF-03; REQ-SETTINGS-02; withdrawn later in the round: REQ-SETTINGS-01, 03; sections 1.1, 1.2, 1.5, 1.7, 3.1, 4, 5, 5.1, 6. See the last section. |

---

## 3. Fourth-round decisions outside the open questions

The owner's words, verbatim: "Select button vs "no hidden gestures": (a) make the Select button
a Must. Select button: Right click is no longer required at all. The Select button replaces the
need for it it. New points from the reviewer: I agree with your proposals."

The reviewer proposals the owner accepted:

1. **Ignored images stay reachable.** Once REQ-SCAN-28 exists, a folder that directly holds
   ignored images stays visible as a group (REQ-GROUP-04, 05, 11; REQ-SCAN-28).
2. **The open photo is removed.** If a change removes the photo that is open large, the user is
   returned to its group, the photo leaves the selection, any pending edit on it is dropped, and
   the app explains this in plain words (REQ-SCAN-26, REQ-BROWSE-02, REQ-ALBUM-07,
   REQ-EDIT-03). In the requirements this was widened, without changing behaviour, so that any
   removed photo leaves the selection.
3. **Copies are never filtered** (REQ-SHARE-05, REQ-SCAN-07; Stretch with EDIT).
4. **Make but no model.** Such a photo sits loose inside its make group (REQ-GROUP-06, 07).
5. **Grouping remembered** between uses (REQ-SETTINGS-02, REQ-BROWSE-03).

Long-click to start selecting was confirmed by the owner in the second round. The fourth round
removed only right-click, so long-click remains in REQ-ALBUM-07.

---

## 4. Open questions and answers

Questions OQ-01 to OQ-05 came from the brief (§3). The rest were found while writing the
requirements. The owner answered them in the Step 1 review on 2026-12-10. OQ-35 to OQ-43 were
added later. They came from conflicts between answers, or from gaps found in review. OQ-36 was
merged into OQ-16. The owner answered the remaining questions in a second, third and fourth
round on the same day.

**Still open:** none. OQ-44, OQ-45 and OQ-46 were raised and closed in the Step 3 review round
(entries after OQ-43). **Proposals waiting for the owner to confirm:** none.

### OQ-01: Can a photo be in one album or in many? — **Answered**
- **Answer.** Many albums (b).
- **Now affects.** REQ-ALBUM-03, REQ-ALBUM-04, REQ-SHARE-06. *(Brief §3 Q1.)*
- *Was:* (a) one album per photo, (b) many albums per photo.

### OQ-02: Is the copies folder in a fixed place, or can the user choose it? — **Answered**
- **Answer.** Fixed place (a). The copies folder is always tracked, separately from the user's
  tracked folders, even if it sits inside one. When grouping by folder it is a special group,
  never a sub-group of another group.
- **Now affects.** REQ-SHARE-03, REQ-SHARE-05, REQ-GROUP-12, REQ-NFR-SAFE-02,
  REQ-NFR-DISK-02. *(Brief §3 Q2.)*
- *Was:* (a) fixed, (b) fixed by default but changeable, (c) ask the first time; and whether
  it may sit inside a tracked folder.

### OQ-03: Do screenshots count as photos? What else counts as a non-photo image? How accurate must the filter be? — **Answered**
- **Answer.** Screenshots are not photos. Accuracy is best effort for now (for example,
  using recorded details that show a camera took the photo), to be refined after user testing.
- **Second round: (b) Hidden.** Screenshots are left out like icons, and listed for review with
  the other left-out images. (The other option was (c): shown in a separate "Screenshots"
  group.)
- **Now affects.** Section 1.1, section 1.3 (item 2), REQ-SCAN-07, REQ-SCAN-20. *(Brief §3 Q3.)*

### OQ-04: Is losing a little quality acceptable when a crop is applied in place to a JPEG? — **Answered**
- **Answer.** Acceptable, with no special warning (b).
- **Now affects.** REQ-EDIT-05. *(Brief §3 Q4.)*

### OQ-05: How should the app behave while the first (long) scan is still running? — **Answered**
- **Answer.** Photos appear as they are found, and a progress bar shows the scan is working
  (a). Browsing is locked until the scan is complete. The same applies to the rescan at startup.
  Thumbnails and AI tagging are part of the same scan (OQ-25 d).
- **Second round** (options as offered, chosen one in bold):
  1. Folder added later, does browsing lock while it is scanned? **(a) Yes, with the progress
     bar.** (b) No, its photos appear while the user keeps browsing.
  2. Changes noticed while running, does browsing lock while they are processed? **(a) Yes,
     with the progress bar.** (b) No, they are taken in without interrupting the user.
  3. What stays allowed during the lock? For each of these, allowed or not allowed: changing
     thumbnail quality; turning larger text on or off; turning high contrast on or off; adding
     a folder. Answer: **all not allowed**.
  4. Meaning of "first scan" (the scan of the first tracked folders the first time the app is
     used, or of the first folder added later if every suggestion is declined): **(a) Agree.**
     (b) Different meaning.
- See OQ-41 for what a lock does to the user's work in progress.
- **Owner's double-check answer.** The startup lockout is acceptable: "I can't see a better
  solution, and I don't expect it to take this long typically."
- **Now affects.** Section 1.5 ("First scan", "Scan lock"), REQ-SCAN-01, REQ-SCAN-03,
  REQ-SCAN-08, REQ-SCAN-09, REQ-SCAN-26, REQ-NFR-USE-06. *(Brief §3 Q5.)*

### OQ-06: Can the user correct the photo filter? — **Answered**
- **Answer.** No thumbnails for non-photos. When grouping by folder, each folder shows how
  many images were left out, with a way to review them. The review lists file names. Each entry
  can be previewed, ignored, or marked as a photo.
- **Second round** (options as offered, chosen one in bold):
  1. What does "Ignore" do? **(a) It confirms the image is not a photo. The image is no longer
     counted or listed for review, and this is remembered across scans.** (b) It only hides the
     image from the list until the next scan. (c) Something else.
  2. Is "Mark as photo" remembered across scans? **(a) Yes, later scans never filter that image
     out again.** (b) No.
- **Now affects.** REQ-SCAN-20, REQ-SCAN-25, REQ-BROWSE-01. See also OQ-40.

### OQ-07: Can the user stop tracking a folder? — **Answered**
- **Answer.** Yes, with a warning if any of its photos are in albums (b).
- **Now affects.** REQ-SCAN-21, REQ-ALBUM-06.

### OQ-08: What happens if the user picks the top of a whole drive? — **Answered**
- **Answer.** Allow it after a warning (c). This overrides brief §2.3 and §2.10 for this case.
- **Now affects.** REQ-SCAN-04, REQ-SCAN-24.

### OQ-09: What happens when a tracked folder is only temporarily unavailable? — **Answered**
- **Answer.** Keep showing the photos, marked as unavailable (c).
- **Now affects.** REQ-SCAN-23, REQ-SCAN-10, REQ-ALBUM-06.

### OQ-10: Does a photo keep its albums when it moves within the tracked folders, or when it is changed by another program? — **Answered**
- **Answer.** A photo moved within the tracked folders is treated as a new photo (a). It does
  not keep its albums. (Pending edits are no longer kept, so they are no longer part of this
  question.)
- **Second round: (b).** A photo **changed in place** (not moved), whether by another program
  or by Photopher's own apply in place, keeps its albums. (The other option was (a): changed
  photos lose their albums.)
- **Now affects.** REQ-SCAN-08, REQ-SCAN-09, REQ-SCAN-10, REQ-EDIT-05, REQ-ALBUM-06.
- **Refined in the Step 3 review (item 12 there).** "Changed in place" now means the recorded
  date taken and camera still match; otherwise it is a different photo (REQ-SCAN-31).

### OQ-11: How should "online-only" cloud files be treated? — **Answered**
- **Answer.** Skip them (a).
- **Now affects.** REQ-SCAN-22, REQ-SCAN-02, REQ-NFR-OFF-01.

### OQ-12: Which other photo details can the user group by, and how do they group? — **Answered**
- **Answer.** For now, only camera: make, then model as a sub-group, in alphabetical order.
  Dates come only from the photo's own recorded details. File creation and modification dates
  are never used to date a photo. (Second round: they may be used for other purposes, such as
  spotting changed files during a rescan.)
- **Now affects.** REQ-BROWSE-03, REQ-BROWSE-04, REQ-GROUP-06, REQ-GROUP-07, REQ-GROUP-09.
  See also OQ-35.

### OQ-13: What date is used when a photo has no recorded "date taken"? — **Answered**
- **Answer.** "OQ-13: b", that is, put them in an "unknown date" group. (In the answer to
  OQ-12, the owner also wrote: "If there's no photo metadata saying date taken, then the photo
  has an unknown date.")
- **Third round.** The "unknown date" group is replaced: photos with no date taken are not in a
  named group. When grouping by date, they sit loose at the top level, after all the year groups
  (OQ-16, third round). They still have an unknown date, never a file date.
- **Now affects.** REQ-BROWSE-04, REQ-GROUP-03, REQ-GROUP-07. See also OQ-16.
- *Was:* (a) Use the file's date. (b) Put them in an "unknown date" group. (c) Use the file's
  date but mark it as a guess.

### OQ-14: Which levels come below month when grouping by date? — **Answered**
- **Answer.** None. A month shows its photos directly (a).
- **Now affects.** REQ-GROUP-03.

### OQ-15: What makes a subfolder "interesting" for automatic skipping? — **Answered**
- **Answer.** (a) If a folder has exactly one child, and that child is a sub-group (not photos),
  the two are treated as a single group, "foo/bar". This can repeat down a chain.
- **Now affects.** REQ-GROUP-05, REQ-GROUP-11.

### OQ-16: Order of groups and photos, sort direction, the "unknown" group, and an ungrouped list — **Answered (third round)**
- **Answered.**
  - The direction is fixed (a). The user cannot reverse it.
  - Folder, camera and country groups are in alphabetical order (a).
  - The unknown group comes last (a). *Superseded in the third round: there is no named unknown
    group. Photos with no group sit loose at the top level, after all the top-level groups.*
  - Photos in a group are ordered by the chosen detail, then by date (b).
- *Superseded in the third round:* photos missing the detail are collected in a **named group**
  (for example "Date unknown"), placed **last**. This replaced OQ-36. Now they sit loose at the
  top level instead (see the third round below).
- **Second round** (options as offered, chosen one in bold):
  1. Date direction: **(a) Newest first.** (b) Oldest first.
  2. What does "Ungrouped: b, and positioned same as unknown group" add, on top of the named
     unknown group placed last? (a) A separate "No grouping" choice, alongside date, folder and
     camera, that shows every photo in one long list. **(b) Nothing more. It describes the same
     named unknown group, placed last.** (c) Something else.
  3. Inside a group that is not a date group, where do photos with no date taken go? **(a)
     After all the dated photos** ("treat them as oldest"). (b) Before all the dated photos.
  4. How are photos with the same date taken (or no date taken) ordered among themselves?
     **(a) By file name, A to Z.** (b) Any order, as long as it is the same every time. (c)
     Something else. *Superseded in the third and fourth rounds (OQ-43).*
- **Point 5, as asked in the second round:**
  - **The ungrouped list was dropped.** In the first round you chose "Ungrouped list: (b) also
    offered". In the second round, answer 2b means there is **no** separate "no grouping"
    choice. So the ungrouped list you first asked for is gone (section 4 now lists it as out of
    scope). Did you mean to drop it?
    - (a) Yes, drop it. There is no "no grouping" list.
    - (b) No, keep it: a separate "No grouping" choice that shows every photo in one long list,
      newest first. *If (b), please give a priority (Must, Should or Stretch).*
  - **Folder tie-break (proposal in REQ-GROUP-09).** When grouping by date, two photos can have
    the same date and the same file name but be in different folders. Proposal: order them by
    folder, A to Z. (a) Agree. (b) Something else (please say).
- **Third round: (a), with clarifications.** The owner's words: "there must be no choice to not
  group by any column. (The default grouping is by folder location, if you need a default.)
  Secondly, when grouping by a particular column (e.g. date), any photos which aren't part of
  any group (date unknown) are effectively at the top level, shown after all the top-level
  groups. When tie-breaking by date, use the exact time stamp to order within the "month"
  group. If time-stamps are equal, order by full file path, alphabetically."
  - There is no "no grouping" choice. The default grouping is folder location (REQ-BROWSE-03).
  - Photos with no group are **loose at the top level**, after all the top-level groups. There
    is **no** named "unknown" group. This replaces the second-round reading of point 2 and the
    working reading above (REQ-GROUP-07).
  - Inside a month: exact date and time taken, then full file path A to Z. This replaces the
    file-name tie-break (point 4) and the folder tie-break proposal (REQ-GROUP-09).
  - Whether the same tie-break applies in other groups, and how undated photos are ordered, was
    asked in OQ-43.
- **Now affects.** REQ-BROWSE-03, REQ-GROUP-02, REQ-GROUP-03, REQ-GROUP-07, REQ-GROUP-09,
  REQ-AI-05, section 1.5 ("Group"), section 4.
- *Was:* direction (a) fixed, for example newest first, or (b) the user can reverse it. Order of
  folder, camera and country groups: (a) alphabetical, (b) by number of photos, (c) by most
  recent photo. Unknown group: (a) last, (b) first, (c) in its sorted place. Photos inside a
  group: (a) by date taken, (b) by the chosen detail then date, (c) by file name. Ungrouped
  list: (a) none, (b) also offered.

### OQ-17: Country grouping: priority and details — **Answered**
- **Answer.** Should. Country names in English. A location outside every country goes to the
  closest country.
- **Now affects.** REQ-GROUP-08, REQ-BROWSE-03, REQ-NFR-USE-09.

### OQ-18: What exactly goes on the clipboard? — **Answered**
- **Answer.** The picture (a). Tested manually by the owner, not by automated tests.
- **Now affects.** REQ-SHARE-01.

### OQ-19: Can the user act on several photos at once? — **Answered**
- **Answer.** Yes, for adding to albums (b). The selection carries across navigation. The owner
  suggests a long-click to start selecting, and a bar showing the count with one action, "Add to
  album…".
- **Owner's double-check answer.** Long-click is confirmed. The UX step must also provide a more
  accessible way, for example right-click. *Fourth round: the more accessible way is the visible
  "Select" button (REQ-ALBUM-11, Must). Right-click is no longer required (OQ-42).*
- **Now affects.** REQ-ALBUM-07, REQ-ALBUM-08, REQ-NFR-USE-02.

### OQ-20: Do copies include pending edits, and are copies shown in the app? — **Answered**
- **Answer.** Copies are completely separate photos, shown in the app. They start in the same
  albums as the original. A copy made from an edit has the edit applied. Sharing by making a
  copy is removed. The only way to share is the clipboard.
- **Now affects.** REQ-SHARE-01, REQ-SHARE-02 (withdrawn), REQ-SHARE-03, REQ-SHARE-05,
  REQ-SHARE-06, REQ-EDIT-06.

### OQ-21: Can albums be renamed and deleted? — **Answered**
- **Answer.** Both (a). Deleting an album never deletes photos.
- **Now affects.** REQ-ALBUM-09, REQ-ALBUM-10.

### OQ-22: When a photo is open large, can the user step to the next or previous one, and see its details? — **Answered**
- **Answer.** Both (c). Stepping stays inside the group. Next and previous are greyed out when
  there is no next or previous photo.
- **Second round** (options as offered, chosen one in bold): inside a group that has both
  sub-groups and photos of its own, which photos does stepping cover? **(a) Only the photos
  directly in the group.** (b) Also the photos in all its sub-groups.
- **Now affects.** REQ-BROWSE-06, REQ-BROWSE-07.

### OQ-23: Is there a search? — **Answered**
- **Answer.** Search by tag only.
- **Now affects.** REQ-AI-04, REQ-AI-01.

### OQ-24: Which formats can edits be applied in place to? — **Answered**
- **Answer.** Only formats where it can be done safely. Saving an edited copy is offered for the
  rest (b).
- **Now affects.** REQ-EDIT-05, REQ-EDIT-06.

### OQ-25: How do AI tags work for the user? — **Answered**
- **Answered.**
  - (b) Tags are used for search only, for now. Results are ordered by relevance. If the design
    finds relevance can't be provided, they are ordered by date taken instead (REQ-AI-05). The
    user can then select results and add them to an album.
  - (c) The user cannot change tags.
  - (d) Tagging happens as part of the scan.
- **Second round, (a) which tags exist: option (b).** The user can search for **any word or
  short phrase**, with no fixed list. (The other option was (a): a fixed built-in list of a few
  hundred everyday words.)
- **Now affects.** REQ-AI-02, REQ-AI-04, REQ-AI-05, REQ-SCAN-26.

### OQ-26: What are the performance targets, and on what computer? — **Answered (third round)**
- **Answered.**
  - Tests are manual only.
  - Reference computer: a mid-range laptop about 10 years old, with an SSD.
  - Limits:
    - first scan of 50,000 photos under 1 hour, **changed to under 2 hours in the second round**
      ("Happy to bump up to 2 hours");
    - startup rescan with few changes under 5 minutes;
    - no noticeable lag when navigating;
    - thumbnails within 5 seconds;
    - opening a photo large within 10 seconds.

  These are targets to aim for and check by hand. Whether they are achievable is for the
  high-level design to assess.
- **Second round.**
  1. Live changes: shown within **10 seconds**.
  2. First scan at 10,000 photos: **(b)**, written as "Under 12 minutes (the same rate as 50,000
     in 1 hour)".
  The full options were: (a) also under 1 hour; **(b) under 12 minutes (the same rate as 50,000
  in 1 hour)**; (c) no limit, just aim for it; (d) another number.
- **Asked in the second round: please confirm 24 minutes.** You also raised the 50,000-photo
  limit to 2 hours. At the same rate, the 10,000-photo limit becomes **24 minutes**. (a) Confirm
  24 minutes. (b) Keep 12 minutes.
- **Third round: (a).** 24 minutes is confirmed (REQ-NFR-PERF-01).
- **Now affects.** REQ-NFR-PERF-01 to 05, REQ-SCAN-09.

### OQ-27: Thumbnail quality: how many choices, which default, and how much disk space? — **Answered (third round)**
- **Superseded in the Step 3 review (item 20 there).** There is no longer a quality setting;
  one fixed quality uses the former default budget.
- **Answered.** Three choices: low, default and high. Default should use under 1 GB for 50,000
  photos. This is written as about 20 KB per photo on average, so it can be checked with
  10,000 photos too (REQ-NFR-DISK-01).
- **Second round** (options as offered, chosen one in bold):
  1. Limits for low and high: **(a) low about 10 KB per photo (0.5 GB for 50,000) and high
     about 60 KB per photo (3 GB for 50,000).** (b) Other numbers. (c) No limits, just "less
     than default" and "more than default". (Written as exact maximums of 10.5 KB and 63 KB per
     photo in REQ-NFR-DISK-01, from the totals.)
  2. Does a change apply to all photos? **(a) Yes. After a change, every thumbnail is remade at
     the new quality.** (b) No. Only thumbnails made from then on use the new quality. Added by
     the owner: warn the user that this will take a while (Must, REQ-SETTINGS-03).
  3. While every thumbnail is remade: **(a) lock browsing with the progress bar, like a
     scan.** (b) Keep browsing, and show the old thumbnails until the new ones are ready.
     (c) Remake thumbnails only at the next startup rescan.
- **Point 4, asked in the second round.** The warning in REQ-SETTINGS-03 is proposed to let
  the user cancel. (a) Yes, the user can go ahead or cancel. (b) No, the warning is information
  only and the change always goes ahead.
- **Third round: (a).** The user can go ahead or cancel (REQ-SETTINGS-03).
- **Now affects.** REQ-SETTINGS-01, REQ-SETTINGS-03, REQ-NFR-DISK-01, REQ-SCAN-26,
  REQ-NFR-USE-06.

### OQ-28: Which operating system versions are supported? — **Answered**
- **Answer.** Windows 11 only. Windows 10 is not needed. No particular macOS or Linux versions
  for now. (The platform priorities were set by the owner's Step 1 review decision on the same
  date.)
- **Now affects.** REQ-NFR-PLAT-01, REQ-NFR-PLAT-02, REQ-NFR-PLAT-06, REQ-NFR-PLAT-08,
  REQ-NFR-PLAT-09, REQ-NFR-PLAT-10.

### OQ-29: Accessibility beyond plain words and clear controls — **Answered**
- **Answer.** Also a larger-text option and high contrast (b).
- **Now affects.** REQ-NFR-USE-07, REQ-NFR-USE-08.

### OQ-30: Which language(s) is the app in? — **Answered**
- **Answer.** English first, built so other languages can be added (b).
- **Now affects.** REQ-NFR-USE-09, REQ-NFR-USE-10, REQ-GROUP-08, REQ-AI-02.

### OQ-31: Which RAW and video types, and what can be done with videos? — **Answered**
- **Answer.** The three most common RAW types. Videos: MP4 only for now. They play when opened
  large. Their thumbnail looks like a photo's, with a video symbol on top.
- **Second round: (a).** The three RAW types are Canon CR2, Nikon NEF and Sony ARW.
- **Now affects.** REQ-SCAN-14, REQ-SCAN-15, REQ-BROWSE-08, REQ-BROWSE-09.

### OQ-32: Which phone-backup locations should be suggested? — **Answered**
- **Answer.** None beyond the other suggested folders (b). This overrides brief §2.3.
- **Now affects.** REQ-SCAN-02.

### OQ-33: How firm is the 50,000-photo target compared with the 10,000 minimum? — **Answered**
- **Answer.** 50,000 is a stretch goal (c).
- **Now affects.** REQ-NFR-PERF-01, REQ-NFR-PERF-04, REQ-NFR-PERF-05.

### OQ-34: How is a tracked folder inside another tracked folder shown when grouping by folder? — **Answered**
- **Answer.** Tracking only controls which folders are scanned, not how photos are grouped.
  Groups always follow the real folders on disk. If `foo` is tracked, tracking `foo\bar` as well
  is allowed but changes nothing. If `foo` is later untracked, `foo\bar` stays tracked.
- **Now affects.** REQ-SCAN-12, REQ-SCAN-21, REQ-SCAN-27, REQ-GROUP-04. See also OQ-38 (the
  top level of the folder grouping).

### OQ-35: Does camera grouping have sub-groups? — **Answered**
- **Why it was asked.** The owner's comment on REQ-GROUP-02 gave "camera model" as an example
  of a grouping with no sub-groups, but the answer to OQ-12 said make, then model.
- **Answer (second round): (a).** Make, then model. The top level shows makes, and each make
  holds its models. (The other option was (b): one level of models only.)
- **Now affects.** REQ-GROUP-06, REQ-GROUP-02.

### OQ-36: Are photos with an unknown detail in a named group, or loose at the top level? — **Merged into OQ-16**
- **Status.** Merged into OQ-16 (working reading, and point 2). In the third round of OQ-16 the
  answer became **loose at the top level**, after all the top-level groups (REQ-GROUP-07).

### OQ-37: Where do counts of left-out images appear for folders that are not shown as groups? — **Answered**
- **Superseded in the Step 3 review (item 21 there).** Left-out images are now reviewed in one
  central place, and folder groups depend only on photos.
- **Why it was asked.** Some folders are never shown as a group of their own: a folder whose
  images were all left out, and a level that is skipped or combined into a chain. Their
  left-out images could otherwise never be reviewed.
- **Answer (second round): (a).** Show the folder as a group anyway if it holds any left-out
  images, even with no photos in it. Such a folder is never skipped or combined. No priority
  was given, so it follows REQ-SCAN-20 (Must). (The other option was (b): add the count to the
  nearest shown group.)
- **Now affects.** REQ-SCAN-20, REQ-GROUP-01, REQ-GROUP-04, REQ-GROUP-05, section 1.3 (item 2).

### OQ-38: What are the top-level tiles when grouping by folder? — **Answered**
- **Why it was asked.** With tracked folders far apart on disk (for example
  `C:\Users\Mum\Pictures` and `D:\Photos`), the top level of the folder grouping was not
  obvious.
- **Answer (second round): (c).** The top level shows each tracked folder by its own name
  ("Pictures", "Photos"), with the real folder structure below. If one tracked folder is inside
  another, only the outer one is a top-level group. Hovering over a folder group shows its full
  path (new requirement REQ-GROUP-13, Should). (The other options were drive tiles, or combined
  chains starting from the drive.)
- **Owner's double-check answer.** Long combined folder names are accepted for now: "We can
  live with this for now" (REQ-GROUP-11).
- **Now affects.** REQ-GROUP-04, REQ-GROUP-11, REQ-GROUP-13, REQ-SCAN-27, section 1.5
  ("Tracked folder").

### OQ-39: Should the user be able to open the copies folder from the app? — **Answered**
- **Answer (second round): (b).** No. REQ-SHARE-04 is withdrawn: "REQ-SHARE-05 is sufficient."
- **Now affects.** REQ-SHARE-04 (withdrawn).

### OQ-40: Can an ignored image be brought back for review? — **Answered (third round)**
- **Why it matters.** "Ignore" confirms an image is not a photo, and it is no longer counted or
  listed, even after later scans (OQ-06 1a). If the user ignores a real photo by mistake, there
  would be no way to get it back into the app. The non-technical user would see it as a lost
  photo.
- **Options** (more than one could be chosen):
  - (a) **No way back.** An ignored image stays ignored.
  - (b) **A way to see ignored images again** for a folder, and mark any of them as a photo.
  - (c) **Confirm before ignoring.** The app asks the user, in plain words, to confirm before an
    image is ignored.
- **Answer (third round): (b), Stretch.** "A way to see ignored images again for a folder, and
  mark any of them as a photo. Stretch." New requirement REQ-SCAN-28. Options (a) and (c) were
  not chosen, so there is no extra confirmation before ignoring.
- **Fourth round.** Folders that directly hold ignored images stay visible as groups once
  REQ-SCAN-28 exists (section 3, proposal 1).
- **Now affects.** REQ-SCAN-20, REQ-SCAN-25, REQ-SCAN-28, REQ-GROUP-04, 05, 11.

### OQ-41: What does a scan lock do to the user's work in progress? — **Answered (third round)**
- **Why it matters.** A scan lock (REQ-SCAN-26) can start at any time, not only at startup.
  Triggers include changes noticed while running, remaking thumbnails, and possibly Photopher's
  own apply in place and saved copies. The user may be in the middle of something when it
  starts.
- **Points asked.**
  1. **Work in progress.** When a lock starts, what happens to (i) a photo open large, (ii) a
     selection being built (REQ-ALBUM-07), and (iii) a pending edit (REQ-EDIT-03)?
     - (a) **All three survive.** After the lock, the user is back where they were, with the
       same photo open, the same selection, and the same pending edit. A pending edit is never
       lost because of a lock. *(Proposed.)*
     - (b) The photo and the selection survive, but a pending edit may be lost, after a warning.
     - (c) Something else (please say).
  2. **Photopher's own changes.** Should Photopher's own file changes (applying an edit in
     place, REQ-EDIT-05; saving an edited copy, REQ-EDIT-06) start a lock?
     - (a) Yes, like any other change.
     - (b) No. The app takes in its own changes without locking.
  3. **The 10-second limit** (REQ-SCAN-09, REQ-NFR-PERF-02). Does it apply only to a single new
     or changed photo? And what applies to a large batch, such as 500 photos copied from a
     phone?
     - (a) 10 seconds per photo, so a batch may take longer, with the progress bar showing how
       far it has got.
     - (b) 10 seconds for the whole batch, whatever its size.
     - (c) 10 seconds for one photo, and another limit for batches (please give it).
- **Answer (third round).**
  1. **(a)** All three survive (REQ-SCAN-26, REQ-BROWSE-02, REQ-ALBUM-07, REQ-EDIT-03).
  2. **(a)** Yes, like any other change. The owner added: "I expect the lockout duration to be
     tiny." (REQ-SCAN-26, REQ-EDIT-05, REQ-EDIT-06, section 1.5 "Scan lock".)
  3. **(a)** 10 seconds per photo, so a batch may take longer, with the progress bar showing how
     far it has got (REQ-SCAN-09, REQ-NFR-PERF-02).
- **Fourth round.** Exception added for a photo removed by the change (section 3, proposal 2).
- **Now affects.** REQ-SCAN-09, REQ-SCAN-26, REQ-BROWSE-02, REQ-ALBUM-07, REQ-EDIT-03,
  REQ-EDIT-05, REQ-EDIT-06, REQ-NFR-PERF-02, section 1.5.

### OQ-42: Is long-click plus right-click enough to start selecting? — **Answered (fourth round)**
- **Why it mattered.** The owner confirmed long-click to start selecting, with a more accessible
  way such as right-click (REQ-ALBUM-07). REQ-NFR-USE-02 says the main tasks must not depend on
  hidden gestures, right-click menus or keyboard shortcuts alone. That wording is the
  requirements' reading of CLAUDE.md ("big obvious controls"). Both long-click and right-click
  are hidden, so the two could conflict.
- **Options.**
  - (a) **Long-click plus right-click is enough.** REQ-NFR-USE-02 is relaxed for selecting.
  - (b) **There must also be a visible "Select" button.**
- **Answer (third round): (b), Should.** New requirement REQ-ALBUM-11. Long-click and
  right-click still start selecting as well (REQ-ALBUM-07).
- **Fourth round.** Asked whether a Should button could satisfy the Must REQ-NFR-USE-02, the
  owner chose "(a) make the Select button a Must", and added: "Right click is no longer
  required at all. The Select button replaces the need for it." REQ-ALBUM-11 is now Must, and
  right-click is no longer required anywhere. Long-click, confirmed in the second round, still
  starts selecting.
- **Now affects.** REQ-ALBUM-07, REQ-ALBUM-11, REQ-NFR-USE-02.

### OQ-43: How are photos ordered where the "exact time, then full path" rule does not obviously apply? — **Answered (fourth round)**
- **Why it mattered.** In the third round the owner said: "When tie-breaking by date, use the
  exact time stamp to order within the "month" group. If time-stamps are equal, order by full
  file path, alphabetically." That settled month groups. It did not say whether the same rule
  applies elsewhere, and photos with no date taken have no time stamp to order by. The second
  round's answer (OQ-16 point 4) was "by file name, A to Z", for photos with the same date or
  no date.
- **Points asked.**
  1. **Inside folder, camera and country groups**, photos are ordered by date taken, newest
     first. How are ties broken?
     - (a) The same as month groups: exact date and time taken, then full file path, A to Z.
     - (b) Exact date and time taken, then file name, A to Z (the second-round answer).
     - (c) Something else (please say).
  2. **Photos with no date taken**, among themselves. This covers loose photos at the top level
     when grouping by date, and undated photos after the dated ones in other groups.
     - (a) By full file path, A to Z.
     - (b) By file name, A to Z (the second-round answer).
     - (c) Something else (please say).
- **Answer (fourth round).** 1: **(a)** the same as month groups. 2: **(a)** by full file path,
  A to Z. The photo order is now the same everywhere (REQ-GROUP-09).
- **Now affects.** REQ-GROUP-09, REQ-GROUP-07.

### OQ-45: When stopping tracking a folder, does the warning count photos stored only online? — **Closed (Step 3 review)**
- **Raised in.** The Step 3 review round (item 11 below), when photos stored only online started
  keeping their albums while hidden.
- **Options offered.** (a) The warning considers only photos really on the computer; photos
  stored only online leave their albums silently. (b) The warning counts them too, without
  saying they are stored only online. (c) Something else.
- **Answer.** (a), settled by the owner's decision on what a photo is (item 14 below): stopping
  tracking forgets everything regardless, so the warning only needs to count photos the user can
  see. The analyst agreed it was settled and closed it. The analyst also decided that photos
  marked as unavailable (REQ-SCAN-23) count, because the user can see them in their albums;
  all missing photos (REQ-SCAN-32), not just those stored only online, are left out.
- **Now affects.** REQ-SCAN-21, REQ-SCAN-30.

### OQ-44: What happens if the app's data is damaged and no usable backup exists? — **Answered (Step 3 review)**
- **Raised in.** The Step 3 review round (item 5 below), with REQ-NFR-REL-02.
- **Why it mattered.** There may be no usable backup (for example, the backup is damaged too).
  The app's data includes the tracked folders, albums, filter corrections and settings, so
  starting afresh would lose all of them.
- **Options offered.** (a) Start afresh, as on first use, and tell the user in plain words.
  (b) Keep more than one backup. (c) Something else.
- **Answer.** (a). The app starts afresh as on first use, with a plain-words message that it
  couldn't repair its information and had to start again, that the user's photos are safe, and
  that the folders need adding again.
- **Now affects.** REQ-NFR-REL-02.

### OQ-46: Can the user track a folder in the same place as a tracked folder on another drive? — **Answered (Step 3 review)**
- **Raised in.** The Step 3 review round (item 15 below).
- **Why it mattered.** With `E:\Photos` tracked from drive "Foo", and drive "Bar" now `E:`, the
  user might pick `E:\Photos` on "Bar": two tracked folders at the same location on different
  drives, only one reachable at a time. The same arises after reformatting a drive.
- **Options offered.** (a) Allow it, as separate tracked folders. (b) Refuse, and tell the user
  to stop tracking the old one first. (c) Something else.
- **Answer.** (a). They are separate tracked folders (with different friendly names).
- **Now affects.** REQ-SCAN-01, REQ-SCAN-23.

## Step 2 review changes

### Short scan locks — **Owner decision (Step 2 review)**
- **Why it mattered.** The UX step proposed not showing the progress panel for locks shorter
  than about a second, to avoid a flash. That broke REQ-NFR-USE-06, which required a progress
  bar during every lock.
- **Answer.** "If a pause is very short, we will still be taking away control from the user, so
  we need some visual cue. … for the first second we just show a small spinner in the middle of
  the screen, plus any greying out of interactive elements … After that first second, the
  spinner is replaced by the progress panel."
- **Now affects.** REQ-NFR-USE-06, REQ-SCAN-26.

### Copying a video — **Owner decision (Step 2 review)**
- **Why it mattered.** REQ-SHARE-01 said a photo is copied "as a picture", and "photo" also
  covers videos. The UX step asked what copying a video should put on the clipboard: (a) the
  video file itself, labelled "Copy video", or (b) a still picture from the video.
- **Answer.** (a): "The video file itself, labelled "Copy video"", so that pasting into an
  email or chat sends the video.
- **Now affects.** REQ-SHARE-01.

### Tracking a folder again after stopping — **Owner decision (Step 2 review)**
- **Why it mattered.** REQ-SCAN-21 said photos leave their albums when a folder stops being
  tracked, but not what happens if the folder is tracked again. The UX step asked whether the
  user's photo / not-a-photo choices are remembered (its Q-06), and its "Stop using" dialog
  promised that photos would not go back into their albums.
- **Answer.** Photo / not-a-photo choices are remembered (first round). Photos do not go back
  into their albums, as the dialog says (final round: "Yes, both").
- **Now affects.** REQ-SCAN-21.
- **Partly reversed in the Step 3 review (item 14 there).** Choices are no longer remembered:
  stopping tracking forgets the folder completely. Photos still do not go back into their albums.

## Later reviews (Step 2 and Step 2b)

During the history clean-up of `01-requirements.md` (process rule "Specs say what is true now"),
the history below was moved out of the requirements. The requirements themselves did not
change; their source lines were shortened to "Owner decision (OQ-nn)" and "Owner decision,
Step n review".

### Requirements intro
- The requirements were described as coming from "the owner's Step 1 review decisions
  (2026-12-10), with later owner decisions added since". "Owner decision (OQ-nn)" meant a
  decision made in the Step 1 review; later decisions named their review, for example "Owner
  decision, Step 2b review" (2026-12-11).

### Which part of a requirement each later decision added
The source lines used to say which part of each requirement came from which decision. Step 1
review items with no OQ number are the fourth-round reviewer proposals in section 3.

| Requirement | Part, and where it came from |
|---|---|
| REQ-SCAN-21 | Tracking a folder again later: Owner decision, Step 2 review. |
| REQ-SCAN-26 | The open photo is removed: Owner decision, Step 1 review (section 3, proposal 2). |
| REQ-BROWSE-03 | Grouping remembered: Owner decision, Step 1 review (section 3, proposal 5). |
| REQ-BROWSE-06 | Arrow keys: Owner decision, Step 2b review. Arrow keys do nothing at the first or last photo, with no notice: confirmed by the owner, Step 2b review. |
| REQ-BROWSE-10, 11, 12 | Full window mode, Owner decision, Step 2b review (2026-12-11). In REQ-BROWSE-12, "no other keyboard access to the Previous and Next controls is needed" was the owner's decision in that review. |
| REQ-BROWSE-13 | Full window mode (2026-12-11). The notice is for full window mode only, not the normal photo view: confirmed by the owner, Step 2b review. |
| REQ-GROUP-04, 05, 11 | Ignored images: Owner decision, Step 1 review (section 3, proposal 1). |
| REQ-GROUP-06, 07 | Make but no model: Owner decision, Step 1 review (section 3, proposal 4). |
| REQ-ALBUM-07 | Removed photos leave the selection: Owner decision, Step 1 review (section 3, proposal 2). |
| REQ-SHARE-01 | OQ-20: the clipboard is the only way to share. Videos: Owner decision, Step 2 review. |
| REQ-SHARE-05 | Copies never filtered: Owner decision, Step 1 review (section 3, proposal 3). |
| REQ-EDIT-03 | Removed photos: Owner decision, Step 1 review (section 3, proposal 2). |
| REQ-SETTINGS-02 | Grouping remembered, Step 1 review (section 3, proposal 5). |
| REQ-SETTINGS-04 | Full window mode, Step 2b review (2026-12-11). |
| REQ-NFR-USE-06 | Short locks: Owner decision, Step 2 review. |
| REQ-NFR-USE-11 | Following the computer's settings, Step 2b review. |
| REQ-NFR-USE-12 | Smallest window, Step 2b review (2026-12-11). |

### Traceability note on Step 2b
- For REQ-BROWSE-06 and REQ-BROWSE-13, the owner confirmed in the Step 2b review that the arrow
  keys do nothing at the first or last photo in the normal photo view, and that the first/last
  notice is for full window mode only.

## Step 3 review changes

### Owner decisions at the high-level design gate — **Owner decision (Step 3 review, 2026-12-11)**

Source for every item below: Owner decision (Step 3 review, 2026-12-11). In the requirements
these are cited as "Owner decision, Step 3 review".

1. **Local folders only.** Photopher no longer needs to recognise files stored only online
   (for example OneDrive files not on this computer). Folders kept in sync with an online
   service are not supported, and no new behaviour is added for them. The owner does not want
   the UX or visual designs changed for this.
   - *Was:* REQ-SCAN-22 (Must, from OQ-11 (a) "skip them"): leave out files stored only
     online, and never cause them to be downloaded. OneDrive was among the suggested folders
     (REQ-SCAN-02), and REQ-NFR-OFF-01 and REQ-NFR-PLAT-07 mentioned online-only files.
   - *Now:* REQ-SCAN-22 withdrawn. The OneDrive suggestion is removed from REQ-SCAN-02 (the
     analyst's call, under "local folders only"; it overrides brief §2.3 "OneDrive", added to
     section 5.1). Online-only wording removed from REQ-NFR-OFF-01, REQ-NFR-PLAT-07, sections
     1.2, 4 and 5. A plain statement added to section 1.1 and section 4.
2. **Hidden and system folders are skipped.** New REQ-SCAN-29 (Must). REQ-SCAN-05, REQ-SCAN-24,
   REQ-GROUP-04 and the "Tracked folder" term point to it. The analyst decided that a folder
   the user picks to track is always scanned even if hidden (the rule is about folders found
   inside it), and that skipped folders are not reported as unreadable (REQ-SCAN-19).
3. **Folder chains combine at the top level too.** Resolved the conflict between REQ-GROUP-04
   (top-level group named by the tracked folder's own name) and REQ-GROUP-05 / REQ-GROUP-11
   (a chain of single folders is one group). Tracking `Phone backup` that holds only
   `DCIM › Camera` shows one top-level group, "Phone backup › DCIM › Camera". REQ-GROUP-04, 05,
   11 and REQ-SCAN-27 now agree.
4. **"Change the original" may use one temporary file.** While the user's confirmed apply in
   place runs, the app may create one hidden temporary file in the photo's folder so the change
   is all-or-nothing. It is removed when the change completes, or at the next startup if the
   app stopped part-way. REQ-EDIT-05, REQ-NFR-SAFE-02, 03, REQ-NFR-DISK-02 and REQ-NFR-USE-03
   updated. The analyst added that the file never appears in the app as a photo or left-out
   image.
   - *Was:* no file at all was created in tracked folders outside the copies folder.
5. **The app's own failures are told to the user in plain words.** New REQ-NFR-REL-01 (notice
   for a full disk, damaged app data, a scan or the app stopped by something unexpected) and
   REQ-NFR-REL-02 (damaged app data restored automatically from a backup made at each clean
   start). Both Must; the owner gave no priority, so they follow REQ-NFR-USE-03 and
   REQ-ALBUM-06 / REQ-SETTINGS-02. New open question OQ-44: what happens if no usable backup
   exists.
6. **Reference computer: 2 CPU cores (4 threads).** Sections 1.7 and 3.1.
   - *Was:* "a mid-range laptop about 10 years old, with an SSD" (OQ-26).
7. **AI edition first-scan limits doubled.** REQ-NFR-PERF-01: under 48 minutes for 10,000
   photos in the AI edition. REQ-NFR-PERF-05: under 4 hours for 50,000. The Photopher edition
   keeps 24 minutes and 2 hours.
   - *Was:* the same limits for both editions, including tagging.
8. **Allowed licences widened.** ADR 0003 and CLAUDE.md now also allow other permissive
   licences, public domain and GPL with the Classpath Exception. REQ-NFR-PLAT-05 now defers to
   the list in ADR 0003.
   - *Was:* "Every third-party part is under MIT, Apache-2.0, BSD, EPL or LGPL".
9. **macOS and Linux are not tested.** The owner has no way to test them. REQ-NFR-PLAT-07 stays
   Must. REQ-NFR-PLAT-06, 08 and 10 stay Stretch, each with a note that they cannot be tested
   with current equipment. Section 5.1 says CI is not required to run on macOS or Linux.
10. **Never open a file stored only online (safety net).** Raised after item 1: on many Windows
    11 computers Pictures and Desktop are themselves kept in sync with OneDrive, so a first scan
    of Pictures could make OneDrive download every online-only photo. New REQ-SCAN-30 (Must):
    the app never opens a file the operating system marks as stored only online, and treats it
    as if it were not there (not shown, opened, counted or reported), both when found in a scan
    and when a known photo later becomes online-only (it drops out at the next check). Nothing
    is shown to the user about it. "Local folders only" (item 1) is unchanged: this is a safety
    net, not support for synced folders. A new ID was used so that REQ-SCAN-22 stays withdrawn
    and its unused UX stays apart. REQ-NFR-OFF-01, REQ-NFR-PLAT-07, sections 1.1, 4, 5 and 5.1
    link to it; section 1.5 gains the term "File stored only online".
    - *Was:* after item 1, the app did not recognise files stored only online at all.
    - The analyst decided: until the next check the app still never opens the file; the rule
      also covers the copies folder; a file whose contents are on the computer is treated
      normally. (The analyst's first reading, that a photo which drops out behaves exactly as a
      deleted photo, was replaced by item 11.)
    - Read as: "no UX" means nothing that mentions files stored only online. The general
      handling of any photo that disappears still applies, including REQ-SCAN-26's plain-words
      explanation when an open or selected photo is removed. Flagged for the owner to confirm.
11. **A photo stored only online keeps its albums.** Raised by the analyst after item 10.
    While a photo is stored only online it is still not shown, opened, counted or reported,
    including in its albums, which show only photos really on the computer. When its contents
    come back to the computer at the same path it is the same photo again and reappears in the
    albums it was in, as an unplugged drive's photos do. The user's choices about whether it is
    a photo (REQ-SCAN-25, 28) are kept. REQ-SCAN-30 changed; REQ-SCAN-10, REQ-SCAN-23,
    REQ-ALBUM-06 and the "File stored only online" term gained a pointer to it. REQ-SCAN-21
    (stop tracking: photos leave their albums, with a warning) and REQ-SCAN-10 (deleted or
    moved: leaves its albums) are unchanged.
    - *Was:* (analyst's reading under item 10) a photo that became stored only online dropped
      out exactly as a deleted photo, leaving its albums, and came back as a new photo.
    - The analyst decided: dropping out of view counts as a removal for REQ-SCAN-26 (open photo
      and selection), and the photo is not reselected when it comes back; a file deleted or
      moved while stored only online is handled by REQ-SCAN-10 once noticed; stopping tracking
      its folder is handled by REQ-SCAN-21.
    - New open question OQ-45: whether REQ-SCAN-21's warning takes photos stored only online
      into account.
12. **A photo is its location plus its file.** New REQ-SCAN-31 (Must). The same file at another
    location was already a different photo (OQ-10). New: a different file at the same location
    is also a different photo, and the old photo's albums, choices and tags do not pass to it.
    When a file at a known location has changed, the app compares the recorded date taken and
    camera with what it had before: if they match it is the same photo, edited (keeps albums and
    choices; preview and details refreshed); if not, a different photo. A photo with no recorded
    date taken counts as different whenever its file changes. Photopher's own "change the
    original" always keeps identity. Keeping identity across a move is not required, not ruled
    out. REQ-SCAN-08, 09, 10, 20, 25, 26, REQ-ALBUM-06, REQ-EDIT-05 and the "Photo" term
    updated.
    - *Was:* any photo changed in place (not moved) was the same photo and kept its albums
      (OQ-10, second round (b)).
    - The analyst decided: "camera" means make and model; "match" includes both being
      unrecorded; a file that has not changed since last seen is the same photo even with no
      date (so a photo restored unchanged from the Recycle Bin comes back); the rules apply to
      every supported image, so choices on left-out and ignored images follow them too; where the
      user made no choice, a changed file is judged afresh by the filter; a photo replaced by a
      different file counts as removed for REQ-SCAN-26 (open photo, selection), and the new one
      is not opened or selected in its place. Stated as an accepted limit: two different photos
      with the same date taken and camera (for example a burst) replacing one another count as
      the same photo, edited.
13. **Missing photos are remembered while their folder is tracked.** New REQ-SCAN-32 (Must) and
    the term "Missing photo". A deleted, moved-away or stored-only-online photo disappears from
    view, including from albums, but keeps its albums, choices and tags. If the same photo comes
    back it reappears in its albums with its choices. REQ-SCAN-10 keeps "simply disappears from
    view" but no longer says it leaves its albums; a moved photo's new location is still a new
    photo. REQ-SCAN-30 now points to REQ-SCAN-32 instead of having its own "kept" rule; a file
    deleted while stored only online simply stays missing. REQ-ALBUM-06 rewritten: photos leave
    albums only when their folder stops being tracked or a different file takes their place.
    - *Was:* a deleted photo left its albums for good (REQ-SCAN-10); only photos stored only
      online were kept (item 11).
    - The analyst decided: once a different file appears at a missing photo's location, the old
      photo is forgotten; nothing is shown about missing photos; REQ-GROUP-07's count is of
      photos the app shows (including unavailable, not missing); REQ-NFR-DISK-01's per-photo
      average is over photos the app shows, with anything kept for missing photos counting within
      the same limit.
    - **Conflict flagged for the owner.** The owner's wording listed "unavailable (REQ-SCAN-23)"
      among photos that disappear from view. REQ-SCAN-23 (OQ-09) keeps unavailable photos shown,
      marked as unavailable, and the owner's item on drives refers to that behaviour. The
      requirements keep REQ-SCAN-23 as it was, pending the owner's confirmation.
14. **Stopping tracking forgets the folder completely.** REQ-SCAN-21: albums, choices about
    which images are photos and tags are all forgotten, except for photos still inside another
    tracked folder. Tracking it again is like the first time. The warning says photos leave
    their albums and won't come back, and that choices are forgotten. OQ-45 closed as (a).
    - *Was:* "earlier choices are remembered" if the folder was tracked again (Step 2 review).
    - The analyst decided: the warning is still triggered only by photos in albums; it mentions
      forgotten choices only where there are any; it does not mention tags (the user never sees
      them as such, and they are worked out again); unavailable photos count in the warning; the
      user can stop tracking a folder that cannot be reached (implied by the owner's reformatted
      drive case).
15. **A different drive in the same place is not the tracked folder.** REQ-SCAN-23: a tracked
    folder belongs to the drive it was on. A different drive under the same drive letter makes
    the folder unavailable, exactly as if unplugged; nothing is forgotten and nothing on the
    other drive is taken in. Finding the drive under a different letter is not required. A
    reformatted drive may not be recognised; the user can stop tracking and add again. Section 4
    and the "Tracked folder" and "Unavailable photo" terms updated.
    - The analyst added REQ-NFR-PLAT-07's list of platform-specific places: telling which drive
      a tracked folder is on.
    - New open question OQ-46: tracking a folder in the same place as a tracked folder on
      another drive.
16. **Tags belong to the photo's identity.** REQ-AI-02: kept while the photo is missing, worked
    out again whenever its file changes (including apply in place), forgotten when its folder
    stops being tracked.
17. **Every tracked folder has a friendly name.** New REQ-SCAN-33 (Must, priority follows
    REQ-SCAN-01) and the term "Friendly name". The user gives a name when adding a folder,
    filled in with the folder's own name and changeable; for the top of a drive it is not filled
    in. Names are unique among tracked folders. The app uses the name instead of a path or drive
    letter wherever it refers to the tracked folder, including saying it can't be reached, its
    top-level group and the list of tracked folders. REQ-SCAN-01, 02, 12, 23, 24, 26,
    REQ-GROUP-04 and REQ-SETTINGS-02 updated.
    - *Was:* top-level groups were named by the folder's own name (REQ-GROUP-04).
    - The analyst decided: unique ignoring letter case and spaces at the start and end; not
      empty (spaces only counts as empty); at most 40 characters; a filled-in name that is
      already taken must be changed before the folder is tracked; the name can be changed later,
      under the same rules, at any time the user can browse, with no scan lock and no other
      effect; suggested folders come named "Pictures", "Desktop", "Downloads", and accepting
      accepts the name; a tracked folder inside another tracked folder has a friendly name, used
      only where it is referred to as a tracked folder (the list, messages), while in the groups
      it keeps its real folder name; below the top level, and after the first part of a combined
      top-level chain, groups use real folder names; a photo's details give its folder's real
      name; the copies folder's group name is fixed by the app and cannot be changed, and no
      friendly name may equal it; the full path stays available on hover (REQ-GROUP-13); whether
      the folder list also shows paths is left to the UX step; stopping tracking forgets the
      name.
    - The rule for the top of a drive was later replaced by item 18.
18. **Drive names are filled in from the drive's own label.** REQ-SCAN-33 and REQ-SCAN-24: for
    the top of a drive, the friendly name is filled in with the drive's label (for example
    "Holiday SSD") if it has one. It is left empty only when the drive has no label, and then
    an example hint is shown (wording left to the UX step). A label already taken must be
    changed, under the usual rules. The "Friendly name" term updated.
    - *Was:* (item 17) the top of a drive had no name filled in.
    - The analyst decided: the drive letter is never filled in as a name; telling a drive's
      label is listed among the platform-specific places in REQ-NFR-PLAT-07.
19. **Removable drives are not watched live.** For tracked folders on a removable drive (USB
    stick, memory card, external drive) the app does not notice changes while it is running and
    the drive stays plugged in. It checks such folders fully when the drive is plugged in or
    becomes reachable again, and at startup. Reason given by the owner: watching a removable
    drive live can stop Windows ejecting it safely, and avoiding that needs intricate
    Windows-only code. REQ-SCAN-09 (statement and criteria), REQ-SCAN-23 (a folder becoming
    reachable again is checked), REQ-SCAN-26 and the "Scan lock" term (that check is a scan
    lock), REQ-NFR-PERF-02 (the 10-seconds-per-photo limit does not apply), REQ-NFR-PLAT-07,
    section 4, and a new term "Removable drive".
    - *Was:* every tracked folder was watched while the app ran (REQ-SCAN-09), and nothing
      special happened when an unplugged drive came back other than its photos becoming normal.
    - The analyst decided: the check when a drive comes back applies to every tracked folder
      that becomes reachable again, not only on removable drives, and it is a scan lock like the
      startup rescan; changes Photopher itself makes on a removable drive (apply in place,
      Stretch) are still shown straight away; telling whether a drive is removable, and when one
      is plugged in, are platform-specific places (REQ-NFR-PLAT-07).
    - The removable-drive special case was later replaced by item 22.

Items 20 to 22 are **simplifications**: the owner chose them to cut complexity with little loss
for the user.

20. **No thumbnail quality setting.** REQ-SETTINGS-01 and REQ-SETTINGS-03 withdrawn; this
    overrides brief §2.5 "Offer the user a setting for thumbnail quality" (added to section 5.1).
    Thumbnails have one fixed quality, chosen at design time to stay within REQ-NFR-DISK-01's
    budget while looking sharp on the reference computer. Remaking thumbnails after a quality
    change removed from the scan locks (REQ-SCAN-26, REQ-NFR-USE-06, "Scan lock" term).
    REQ-SETTINGS-02 and REQ-NFR-DISK-01 updated; section 4 lists the setting as out of scope.
    - *Was:* three choices, low / default / high, with a warning before a change and a scan lock
      while thumbnails were remade (OQ-27).
    - The analyst decided: the fixed budget is the former "default" limit, **21 KB per photo** on
      average (under 1 GB for 50,000); REQ-SETTINGS-02 now gives larger text and high contrast as
      its examples of kept settings.
21. **Left-out images are reviewed in one central place.** REQ-SCAN-20 rewritten: one place,
    the left-out images review, lists every left-out image by folder (the outermost tracked
    folder's friendly name, then the real folder names), with the same actions: see the image
    on request, mark it as a photo, or ignore it; no stored thumbnails. Folder groups depend only
    on photos: REQ-GROUP-01, 04, 05 and 11 lose their left-out and ignored-image exceptions.
    REQ-SCAN-28 (Stretch) now shows ignored images in the same place. New term "Left-out images
    review"; "Filtered-out image" term, REQ-SCAN-33 and section 4 updated.
    - *Was:* each folder group said "N images left out" with a way to review them, and folders
      holding only left-out (or ignored) images were always shown as groups and never skipped
      (OQ-37; Step 1 review proposal 1).
    - The analyst decided how plainly the user finds out: the way into the review can be seen
      from the normal browsing state wherever the user is, without hovering, right-clicking or
      going into settings, and the number of images waiting is shown next to it in plain words
      ("12 images left out"); with none, it says so and stays reachable. Also: folders listed in
      alphabetical order of their shown names, images by file name A to Z; the count goes down
      at once after marking or ignoring; ignored images (REQ-SCAN-28) are clearly told apart from
      those waiting; a tracked folder with no photos is not shown as a group but stays in the
      list of tracked folders; REQ-SCAN-07 needed no change.
22. **No live watching of folders.** REQ-SCAN-09 rewritten ("Look for new photos when asked");
    this overrides brief §2.3 "watch tracked folders live" (added to section 5.1). Changes made
    by other programs are taken in at the startup rescan, when a folder becomes reachable again
    (REQ-SCAN-23, unchanged), and when the user uses a plain, always-available action to look
    for new photos, which checks every reachable tracked folder as a scan lock with the startup
    rescan's time limit (REQ-NFR-PERF-03). Changes Photopher makes itself (REQ-EDIT-05, 06) are
    still taken in straight away. REQ-NFR-PERF-02 drops "within 10 seconds per photo".
    REQ-SCAN-26, REQ-SCAN-30, REQ-EDIT-05, 06, REQ-NFR-USE-06, REQ-NFR-SAFE-01, REQ-NFR-PLAT-07,
    the "Scan lock" term, a new term "Looking for new photos", and sections 4 and 5 updated. The
    removable-drive special case (item 19) and the term "Removable drive" are removed, as the
    general rule covers them.
    - *Was:* every tracked folder (latest: every one not on a removable drive) was watched while
      the app ran, with each change shown within 10 seconds per photo.
    - The analyst decided:
      - **A photo whose file has gone since the last check.** If the user tries to open, copy
        or edit a photo and its file is no longer there (or is now stored only online), the app
        treats it as removed at once: it becomes a missing photo, and REQ-SCAN-26's
        removed-photo rules apply (back to its group, out of the selection, pending edit
        dropped, plain-words explanation). No scan lock, and no other photo is checked. If the
        whole folder cannot be reached, REQ-SCAN-23 applies instead.
      - A photo whose file has changed (not gone) since the last check is shown as it now is
        when opened large; its identity, preview and details are brought up to date at the next
        check.
      - Noticing that a folder has become unreachable or reachable again is not "watching" and
        still happens on its own.
      - The action to look for new photos cannot be used during a scan lock.
23. **Ignore a whole folder at once.** REQ-SCAN-20: in the left-out images review, each folder
    has an action that marks all of its images still waiting for review as not photos in one go,
    the same as ignoring each one. Reason given by the owner: after adding a big folder or a
    whole drive there may be hundreds of images to mark one at a time. Like single marks it takes
    effect at once with no scan lock, and the user can undo it. Wording and undo design are left
    to the UX step. The "Left-out images review" term and section 5 updated.
    - The analyst decided: it affects only the folder's own waiting images, not images already
      marked as photos and not sub-folders (each listed as its own folder); undo puts exactly
      those images back to waiting; the undo is part of REQ-SCAN-20 (Must) and does not rely on
      REQ-SCAN-28 (Stretch).
    - **Consistency fix (no new owner decision).** The analyst noted that a single mark had no
      undo of its own in the Must requirements (only through REQ-SCAN-28, Stretch), so the bulk
      action was easier to undo than a single ignore. The UX already gives every single mark
      ("It's a photo" / "Not a photo") an Undo until the user leaves the review, so REQ-SCAN-20
      now says a single mark can be undone straight away, at least until the user leaves the
      left-out images review.
24. **A plain note about files stored only online.** Partly reverses "nothing is shown" in
    REQ-SCAN-30 (items 10 and 11). Reason given by the owner: on many Windows 11 computers,
    OneDrive folder backup moves Pictures and Desktop into OneDrive, so most of the user's photos
    may be online only and silently missing, which breaks "no surprises". When a tracked folder
    holds files stored only online, the list of tracked folders shows one plain line for that
    folder saying some of its photos are kept only online, so Photopher can't show them. No
    counts, no file list, no other mention. Everything else in REQ-SCAN-30 stands; local folders
    only stands; Pictures, Desktop and Downloads are still suggested inside OneDrive. REQ-SCAN-01,
    02, 30, 32, 33, section 1.1, the "File stored only online" term, section 4 and section 5.1
    updated.
    - *Was:* no message, label, count or suggestion about such files anywhere.
    - The analyst decided: the note appears when the folder holds any supported image file
      stored only online (the app can't tell whether it is a photo without opening it), in the
      folder or any scanned sub-folder; it is brought up to date at each check and goes away when
      there are none; a tracked folder inside another gets its own note, and the outer folder's
      note covers it too; the copies folder has no note (it is not in the list).
25. **A tracked folder inside a hidden or system folder** of another tracked folder (for example
    `Pictures\Private\Holidays`, where `Private` is hidden and `Pictures` is also tracked) is its
    own top-level group, under its friendly name. REQ-SCAN-27, REQ-SCAN-29, REQ-GROUP-04,
    REQ-SCAN-20 (how its left-out images are labelled), REQ-SCAN-33 and the "Tracked folder" term
    updated.
    - *Was:* not covered; a tracked folder inside another was never a top-level group.
26. **OQ-44 answered (a).** If the app's data is damaged and there is no usable backup, it starts
    afresh as on first use, with a plain-words message. REQ-NFR-REL-02 updated. OQ-44 closed.
27. **OQ-46 answered (a).** The user may track a folder at the same place on a different drive;
    they are separate tracked folders. REQ-SCAN-01 and REQ-SCAN-23 updated (the reformatted-drive
    case now says the user can add the folder again as a new tracked folder, and can stop
    tracking the old one). OQ-46 closed.
28. **No separate "a different drive is in its place" wording.** A different drive under the
    same letter makes the folder count as can't be reached, with the same message as an
    unplugged drive. REQ-SCAN-23 and REQ-SCAN-33 updated.
    - *Was:* REQ-SCAN-33 listed "a different drive is in its place" as a reason the message could
      name.
29. **Tidy-up under the new process rules** (`docs/process.md` §3: retired IDs; traceability runs
    upstream).
    - The stub entries for REQ-SCAN-22, REQ-GROUP-10, REQ-SHARE-02, REQ-SHARE-04,
      REQ-SETTINGS-01 and REQ-SETTINGS-03 were removed from the requirements, with every
      reference to them. A one-line "Retired:" list below the contents now names them and OQ-01
      to OQ-46. Current facts the stubs carried were kept elsewhere: the clipboard as the only way
      to share (REQ-SHARE-01 source line, section 2.5 intro, section 4), opening the copies folder
      (section 4), one fixed thumbnail quality and its brief override (REQ-NFR-DISK-01, section
      5.1).
    - Section 6 now says there are no open questions; the closed OQ-44, 45 and 46 text moved here.
    - Section 5's long "Owner decisions in later reviews" row was trimmed to what traceability
      needs (source lines name the review; section 5.1 lists overrides; the requirements that
      come only from later reviews). The per-decision history is in this log.
    - "Withdrawn", "merged", "closed" and "former" wording was removed from the requirements.
    - No downstream IDs (UX-…, S-…, D-…, M-…) were cited in the requirements; none needed
      removing.
30. **Folders stored only online.** On OneDrive a whole folder can be stored only online, and
    listing it would make the computer download it. Photopher never lists or looks inside such
    a folder, as it never opens an online-only file. Its tracked folder shows the same line in
    the list of tracked folders as for online-only files, since it very likely holds photos.
    REQ-SCAN-30 (title, statement, criteria), REQ-SCAN-29 and the "File stored only online" term
    updated.
    - The analyst decided: this holds even for the folder the user picked to track (it then
      shows no photos, only the note); such a folder is not a folder group and not reported as
      unreadable; if its contents come back, it is scanned at the next check.
31. **Reset only what is damaged** (REQ-NFR-REL-02). With no usable backup: if only the settings
    are damaged, they go back to their defaults with no message, and tracked folders, albums and
    choices are kept; if the catalog (tracked folders, albums, choices) is damaged, the app
    starts afresh with the plain-words message, as in item 26.
    - *Was:* (item 26) any damaged data with no usable backup made the app start afresh.
    - The analyst decided: "settings" are the grouping last chosen, larger text, high contrast
      and the full window mode "don't show again" choice; friendly names belong to the catalog;
      undamaged settings are kept when the catalog starts afresh; REQ-NFR-REL-01 notes the one
      no-message case.
32. **No pointers to this log from the requirements.** For consistency with the style guide, the
    requirements' intro and section 6 no longer point to `01-requirements-decisions.md`.
