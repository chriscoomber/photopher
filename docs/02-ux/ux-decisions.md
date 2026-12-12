# Photopher: UX decision log (Step 2, Step 2b and Step 3 reviews)

> **What this document is.** The owner's record of how the UX was decided: revision notes,
> the decisions listed round by round for the owner to check, the closed open questions, and
> remarks about what changed between rounds.
>
> **This is not an input to any later step.** The current UX design is `docs/02-ux/ux.md`
> (with the wireframes in `docs/02-ux/mockups/`). Every rule recorded here that still applies
> is stated there. Where this log and `ux.md` differ, `ux.md` is right.

---

## 1. Revision notes (formerly at the top of `ux.md`)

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

> **Revision (Step 3 review requirement changes).** Adds UX-31 (Photopher's own failures,
> REQ-NFR-REL-01 and 02) with messages M-25 to M-29 and dialog D-15; hidden and system folders
> skipped (REQ-SCAN-29) in UX-02, UX-04, UX-06, UX-20, D-07 and the Folders screen; folder
> chains combined at the top level (REQ-GROUP-04, 05, 11) in UX-06 and section 3.1; the hidden
> working file while changing an original (REQ-EDIT-05) in UX-27; OneDrive no longer suggested
> (REQ-SCAN-02) in UX-01 and `01-welcome.html`. The "stored only online" design is kept but
> marked "Not used: REQ-SCAN-22 withdrawn". New trade-off T-16. The UX choices these needed are
> in section 6.

> **Revision (Step 3 review, second round: folder names, photo identity, drives).** Adds folder
> names (REQ-SCAN-33): D-16 "Name this folder", D-07 now also names the drive, D-17 "Change
> name", reason line M-30, flow UX-32, and names used in tiles, the path, M-08, M-09, M-16,
> M-19, D-08, D-10, D-13 and progress headings. Updates the "Stop using" dialog D-08 for
> REQ-SCAN-21 (forgets everything; folder that can't be reached). Adds the plug-in check
> (REQ-SCAN-23) to UX-19 and section 6, and the different-drive case. Removable drives are not
> watched live (REQ-SCAN-09): UX-18, UX-04, UX-19 and a line on Folders rows. M-06, M-07, M-18
> reworded for replaced photos (REQ-SCAN-31) without mentioning why a photo went; nothing is
> shown about photos that are no longer there (REQ-SCAN-30, 32). New trade-offs T-17, T-18.
> Mockups `01-welcome`, `03-browse-folders`, `06-photo-view`, `07b-add-folder`, `11-folders`,
> `15-empty-states` updated and moved onto `mockups.css`. The UX choices are in section 7.

> **Revision (Step 3 review, third round: three simplifications).** (1) No preview quality
> setting (REQ-SETTINGS-01, 03 withdrawn): the choice leaves S-07; D-09 and UX-22 are not used;
> the "remaking previews" lock heading and the preview variants of M-25 and M-27 are gone.
> (2) Left-out images are reviewed in one place (REQ-SCAN-20, 28 rewritten; REQ-GROUP-01, 04,
> 05, 11): new screen S-12 "Images left out", reached from a side bar entry that is the count
> itself ("12 images left out"); D-05 and D-06 are not used (replaced by S-12); the yellow
> strips, left-out-only tiles and folder notes are gone; M-04, M-19, UX-02, UX-04, UX-05, UX-06,
> UX-10, UX-11, UX-28 reworked; the WhatsApp example now shows a folder with no tile, and the
> chain example became *Scans › Family*. Open question Q-19 (mark a whole folder at once).
> (3) No live watching (REQ-SCAN-09 rewritten): the side bar button **Look for new photos**
> (UX-18 rewritten, its own lock heading, M-31 after it, including "No new photos were
> found."); the "changes noticed" lock is gone; the drive-you-can-unplug line and T-17 are not
> used, replaced by one line on the Folders screen (T-19); a photo whose file has gone is
> treated as removed when the user tries to open, copy or edit it (UX-33, M-32). New trade-offs
> T-19, T-20. Mockups `02`, `03`, `04`, `10` (rewritten as S-12), `11`, `12`, `15`, `16`
> updated, and every side bar gained the two entries; `02`, `04`, `05`, `05b`, `07`, `09`,
> `10`, `12`, `13`, `14`, `16` moved onto `mockups.css`. The UX choices are in section 8.
>
> **Step 3 review, final UX round.** Retired designs deleted from `ux.md` and the wireframes,
> their IDs kept in one "Retired:" line at the top of `ux.md`: D-05, D-06 (replaced by S-12),
> D-09 and UX-22 (preview quality), T-17 (drive line), the earlier online-only note, and the
> closed question stubs Q-01 to Q-19. §10 now says there are no open questions. New: M-33
> (Photopher had to start again, a box on the Welcome screen; UX-31 D5, REQ-NFR-REL-02 with
> OQ-44 settled) and M-34 (one line on a Folders row for files kept only online; REQ-SCAN-30).
> Changed: UX-04 designs the same place on a different drive (REQ-SCAN-01, 23, OQ-46 settled)
> and a chosen folder inside a hidden or system folder of another (its own top-level group;
> REQ-SCAN-27, 29, REQ-GROUP-04, REQ-SCAN-33), and UX-05, UX-06 and UX-10 step 2 follow; M-08
> has one wording whatever the reason (REQ-SCAN-23), and UX-19 lost its different-drive
> wording; **None of these are photos** is on every heading with at least one image waiting,
> with the singular "1 image marked as not a photo."; M-30's 40-letter line is plain text;
> S-12 has one picture area for both lists; UX-03 says what happens when Photopher is started
> while already open; UX-01 suggests Pictures, Desktop and Downloads inside OneDrive. Coverage
> rows for retired requirements removed. Mockups `01` (`#fresh`), `02`, `07b` (`#otherdrive`),
> `10`, `11`, `15` and `index` updated; `index` now lists the one example data set and moved
> onto `mockups.css`. The UX choices are in section 9.

(Section numbers in these notes refer to `ux.md` as it was then. Sections 3.6, 3.7, 10.1 and
10.2 of `ux.md` now live in sections 2, 3 and 4 of this log.)

---

## 2. UX decisions made in round 3 of the Step 2 review (formerly `ux.md` §3.6)

Each is described in place in `ux.md`; listed here so they were easy to review.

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

---

## 3. UX decisions made in the Step 2b review (formerly `ux.md` §3.7)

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

## 4. Closed open questions (formerly `ux.md` §10.1 and §10.2)

### 4.1 Closed in the Step 2 review (round 1)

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

### 4.2 Closed in the Step 2b review

| ID | Requirement | Question | Outcome |
|---|---|---|---|
| Q-18 | REQ-BROWSE-10, REQ-SCAN-26, REQ-NFR-USE-06, REQ-BROWSE-08 | REQ-BROWSE-10 listed the only things that can be on screen in full window mode, without (a) the busy sign and progress panel that every scan lock needs, or (b) a video's **Play** / **Pause** control (Stretch). Can these also appear in full window mode? | **Owner decision (Step 2b review), REQ-BROWSE-10 amended:** yes to both. During a scan lock the user stays in full window mode with the busy sign and progress panel shown; a video (Stretch) has a play/pause control. The design already matched (UX-29, 3.4). |

---

## 5. Provenance remarks taken out of the body of `ux.md`

When the history was moved out, these "who decided it, and when" remarks were removed from the
body of `ux.md`. The rules they were attached to are unchanged.

| Where in `ux.md` | Remark removed |
|---|---|
| §2.2, emphasis in the risky confirmation dialogs | heading said "(owner decision, Step 2b review)" |
| §3.3 rule 3 (+ Add a folder while selecting) | "(owner decision, REQ-SCAN-03)", now "(REQ-SCAN-03)" |
| UX-01 step 1 (nothing ticked) | "(owner decision, Q-01)" |
| UX-02 (closing during the scan) | "(owner decision, Q-08)" |
| UX-04 (while selecting) | "(owner decision; REQ-SCAN-26)", now "(REQ-SCAN-26)" |
| UX-04 (files stored only online) | "(owner decision, Q-05)" |
| UX-08 step 1 | "(owner decision, Step 2b review; …)" |
| UX-08, "Narrow window" heading and the Photo bullet | "(owner decision, Step 2b review)" (twice) |
| UX-10 step 5 | "; Q-14" in "(requirements section 1.5; Q-14)" |
| UX-12 (same album name) | "(owner decision, Q-04)" |
| UX-14 step 6 (selecting stops) | "(owner decision, Q-11)" |
| UX-15 step 1 (newest taken first) | "(owner decision, Q-03)" |
| UX-18 (group no longer exists) | "(owner decision, Q-07)" |
| UX-23 step 1 (Normal / Larger) | "(owner decision, Q-15)" |
| UX-23, no button to follow the computer again | "(section 3.7)", replaced by the reason |
| UX-24 step 3 (good match level) | "owner decision, Q-02" |
| UX-29, video variation | "Owner decision (Q-18)." |
| UX-29, scan lock variation | "Owner decision (Q-18): REQ-BROWSE-10 allows the busy sign and panel in full window mode.", replaced by the reason from the full window decisions table |
| UX-30, while selecting or editing | ", as before" |
| §7 Wording guide | "Approved by the owner in the Step 2 review (Q-13)." |
| §8 T-12 | "Required by the amended REQ-NFR-USE-06. The busy sign is small, so short locks no longer flash a large panel." now "Required by REQ-NFR-USE-06. The busy sign is small, so short locks don't flash a large panel." |
| §9 coverage, REQ-SCAN-21, REQ-BROWSE-06, REQ-NFR-USE-07, REQ-NFR-USE-08 | "amended:" in the requirement column (REQ-BROWSE-06 now reads "including arrow keys") |
| §10 Open questions | the closed-question tables (now section 4 of this log), replaced by one "Q-nn: closed, see ux-decisions.md" line each; "Still open" moved first |
| §9 coverage, REQ-NFR-USE-11 and REQ-NFR-USE-12 | references to "section 3.7", now to UX-23 / UX-08 |
| `mockups/01-welcome.html` note | "(owner decision)" after "No box is ticked to begin with" |
| `mockups/11-folders.html` note | "The OneDrive line appears only for folders with files stored only online (owner decision)", replaced by the "Not used: REQ-SCAN-22 withdrawn" note |

---

## 6. UX decisions made for the Step 3 review requirement changes

Each is described in place in `ux.md`. "Owner may want to check" marks the ones closest to the
edge of the UX remit.

| Decision | Where | Reason (one line) |
|---|---|---|
| Photopher's own failures reuse the message bar (notices that stay until OK) and one ordinary dialog; no new screen, banner or style | UX-31, 2.3, 2.2 | Familiar patterns; the visual style guide needs no change. |
| Five messages: M-25 disk full (notice), M-26 a user's change not saved (action message), M-27 work stopped, M-28 stopped last time, M-29 repaired | 2.3, UX-31 | One message per situation the user must act on differently. |
| A disk-full or unexpected stop of a scan ends the lock normally, keeps what was found, and tells the user to close and reopen Photopher; no **Try again** button (T-16) | 3.4, UX-31 A and B | The startup check already finishes the job; no new control or kind of lock. **Owner may want to check.** |
| A user action that can't be saved because the disk is full is not made at all, and the screen shows things as before (M-26) | UX-31 A2 | Half-saved changes would be a surprise; "nothing was changed" is easy to understand. |
| When D-05 / D-06 marks can't be saved, the dialog closes as usual and the marks are lost; the user marks again | UX-31 A2 | Rare; keeping a dialog open with an error inside it would add a new state. |
| M-25 is shown at most once at a time; Photopher does not watch for space coming back | UX-31 A4 | Avoids a stack of identical notices; no background behaviour the user can't see. |
| Disk named as the computer's file browser names it ("C:") | UX-31 | The user can find that disk on the computer to free space. |
| M-25 and M-26 suggest emptying the Recycle Bin as the example of freeing space | 2.3 | A safe, familiar step that doesn't ask the user to choose files to delete. |
| D-15 "Photopher has to close", one button **Close Photopher**, shown where Photopher can still say so, over anything including locks and full window mode; Escape does nothing in it | UX-31 C, 3.4, 4.2 | Disappearing without a word would be a surprise; no stray key closes the app. **Owner may want to check**: the requirement only asks for a notice at the next start, and whether D-15 can be shown is for the design. |
| Damaged information found while open is handled by D-15, then repaired at the next start | UX-31 C1 | REQ-NFR-REL-02 repairs at start; this joins the two without a new flow. |
| M-28 is shown at the next start after any unexpected stop, including after D-15 | UX-31 C3 | REQ-NFR-REL-01 asks for it; one wording fits both cases. |
| M-29 replaces M-28 when both apply; M-20 is shown with M-28 when an original was being changed | UX-31 C3 | M-29 already says something went wrong; M-20 adds what is specific to the photo. |
| Normal closing, even during a lock, is never "unexpected" | UX-31 C4 | Closing during a lock is allowed with no warning (UX-02). |
| The repair happens with no question and no extra screen; the wait is under the usual startup heading; M-29 shows after the check | UX-31 D | Nothing for the user to decide; told once, when they can act. |
| M-29 gives examples of what may be lost but no exact list, and never says "backup" | UX-31 D4, 7 | Photopher can't reliably know exactly; "backup" is not needed to understand it. |
| New first group in the notice stacking order: Photopher's own problems | 3.5 | They can explain the notices below them, such as missing photos. |
| Messages about something going wrong inside Photopher (M-27, M-28, M-29, D-15) say the user's photos on the computer are not affected; disk-full messages say what was or wasn't saved instead | 2.3, 7 | REQ-NFR-REL-01 says originals are never affected; saying so prevents worry, while for a full disk the useful news is what was saved. |
| D-07 and the Folders screen say hidden folders and the computer's own system folders (such as the Recycle Bin) are skipped; nothing else mentions it | UX-04, S-06 | Reassures where the user would wonder (a whole drive); elsewhere it is deliberate and needs no message (REQ-SCAN-29). |
| A hidden or system folder the user picks is looked in as usual; folders like it inside are skipped | UX-04 | REQ-SCAN-29 applies only to folders found inside. |
| A top-level combined chain sorts A to Z by its full name, and the Folders screen keeps the chosen folder's own name | UX-06 | The tile shows the full name, so that is the name to sort by; the Folders list is about the folder the user chose. |
| The hidden working file used while changing an original is never mentioned to the user, including in D-12 | UX-27 | Not something the user can see or act on, and it never outlives the action. |
| Save as a copy failing for lack of space uses M-26's copy wording and keeps the user in Edit | UX-26 | Same as M-14 for changing the original: the changes are kept so they can try again. |
| The "stored only online" design is kept, marked "Not used: REQ-SCAN-22 withdrawn"; the Folders mockup keeps the row, faded and dashed | UX-04, S-06, 7, 9, `11-folders.html` | Owner asked to keep it in case the feature returns, without it being built. |
| Wireframes changed in this round (`01-welcome`, `07b-add-folder`, `11-folders`) now use the new shared `mockups/mockups.css` | mockups | Agent rule: move wireframes onto the shared stylesheet when they are next changed. |

---

## 7. UX decisions made for the Step 3 review, second round (folder names, photo identity, drives)

| Decision | Where | Reason (one line) |
|---|---|---|
| On screen the friendly name is "the folder's name in Photopher"; the buttons say **Name this folder** and **Change name**, never "Rename" or "friendly name" | 7, D-16, D-17 | "Rename" could suggest the real folder is renamed; the dialogs say it keeps its own name. |
| Naming is a dialog (D-16) straight after the folder picker, reusing the album name box pattern; main button **Add folder** | UX-04 | Same pattern the user already knows from albums; the picker can't be extended. |
| The filled-in name is selected, so typing replaces it; Enter adds the folder | UX-04 | Accepting the name is one click or one key; changing it needs no deleting. |
| The whole-drive warning and naming are one dialog (D-07); the warning doesn't name the drive (T-18) | UX-04 | One step instead of two; before naming there is no name in Photopher to use. **Owner may want to check.** |
| The folder's place is shown in small grey text in D-16, D-17, D-07 and D-13 | UX-04, UX-32 | The user can see which folder they are naming; the name stays the main label. |
| Drive with no name: empty box with the pale example "For example: Holiday photos drive", and "Type a name for this drive to carry on." | UX-04 | REQ-SCAN-33 asks for an example hint; the line says why the button is greyed out. |
| Reason line (M-30) under the box, like M-21: empty is said in plain grey text, other problems in the warning style; the button is greyed out except at 40 letters | UX-04, M-30 | An empty box at the start isn't a mistake; REQ-SCAN-33 asks the app to say why a name can't be used. |
| At 40 letters the box takes no more (pasted names are cut) and says why; a folder name longer than 40 is filled in with its first 40 | UX-04 | Simplest way to keep to the limit without an error to fix. |
| A filled-in name that is already used is not changed automatically (no "Photos 2"); the reason line shows at once | UX-04 | REQ-SCAN-33 says the user must change it; an invented name could confuse. |
| Welcome screen: names are not editable there; picked folders are named in D-16 with the button **Add to the list**, checked against every row in the list | UX-01 | Nothing to type on first run; names can be changed later (UX-32); avoids a clash when ticking later. **Owner may want to check.** |
| Folders screen rows: name large, place small and grey, **Change name** beside **Stop using this folder**; A to Z by name | S-06 | REQ-SCAN-33 makes the name the main label; the place helps tell folders apart. |
| Changing a name shows no message and no Undo, like renaming an album | UX-32 | The new name is visible at once where the user is looking. |
| A photo's details and D-12 give the folder by real folder names from the chosen folder down | UX-08, UX-27 | REQ-SCAN-33: a photo's details use real names. |
| D-10 gives where a skipped item is as "in *name* › real folders" | UX-20 | REQ-SCAN-33 lists "where skipped items were"; matches the "where am I" path. |
| D-13 names the existing folder by its name in Photopher and shows its place | UX-04 | The user may have given it a different name and need to recognise it. |
| D-08: two separate yellow boxes, one for albums ("for good"), one for forgotten choices; neither when they don't apply; no general "starts afresh" line | UX-05 | Says exactly what the user loses that they made; no extra worry otherwise. |
| D-08 for a folder that can't be reached starts "*name* can't be reached right now, but you can still stop using it." | UX-05 | Reassures that stopping is allowed while the drive is away. |
| Plug-in check heading "Please wait: Photopher is checking *name*." with "It can be reached again."; several folders in one lock, "and 1 other folder" | UX-19, 6 | Says why the window locked without the user doing anything. |
| The plug-in check behaves like a "changes noticed" lock (stay put, dialogs frozen, full window kept) and shows no "finished" message | UX-19, 3.4 | The user didn't start it; the banner going away shows it is done. |
| Different drive in the folder's place: M-08 says so "where Photopher can tell", otherwise the normal can't-be-reached words | UX-19, M-08 | REQ-SCAN-23 names this case; whether the app can tell is for the design. |
| Folders rows for a folder on a drive you can unplug carry "On a drive you can unplug. Photopher checks it when the drive is plugged in and when Photopher starts." (T-17) | S-06, UX-04, UX-19 | Explains why photos copied onto a plugged-in stick don't appear; no other place says so. **Owner may want to check.** |
| M-06, M-07, M-18 say "removed, moved or replaced by another program" and never why | 2.3, UX-18 | Covers replaced files (REQ-SCAN-31) and files that became stored only online, which must not be mentioned (REQ-SCAN-30). |
| M-06's album line now reads "It is no longer shown in your album *Holiday* either." | 2.3 | The photo isn't forgotten from the album (REQ-SCAN-32); "gone" would be untrue if it comes back. |
| Photos that come back unchanged reappear with no message | UX-03, UX-15, UX-18 | REQ-SCAN-32: nothing is shown about missing photos. |
| The "stored only online" design stays kept and marked "Not used", even though the coordinator asked that nothing in the UX mention online-only files | UX-04, S-06, `11-folders.html` | The owner asked earlier to keep it, unused; it is clearly marked so nothing is built. **Owner may want to check** whether to delete it now. |
| `03-browse-folders`, `06-photo-view` and `15-empty-states` moved onto `mockups.css` when their wording changed | mockups | Agent rule; page rules kept as overrides so they look the same. |

---

## 8. UX decisions made for the Step 3 review, third round (three simplifications)

| Decision | Where | Reason (one line) |
|---|---|---|
| The left-out images review is a full screen, S-12 "Images left out", not a dialog | 2.1, UX-10 | It may hold many folders and images; a screen scrolls naturally and works like Folders and Settings. |
| The way in is a side bar entry whose label is the count: "12 images left out" / "1 image left out" / "No images left out" | 2, UX-10 | REQ-SCAN-20 wants the number next to the way in; making the count the label needs no extra badge and reads as plain words. **Owner may want to check.** |
| The entry sits near the bottom of the side bar, above Folders, always in view however long the albums list is | 2 | The side bar is on every screen except full window, so it meets "wherever the user is" without hover or settings. |
| The entry is greyed out (count still shown) while selecting and editing, like Folders and Settings | 3.3, UX-10 | Leaving for S-12 mid-selection or mid-edit could lose work; the count stays visible. **Owner may want to check.** |
| Marks take effect at once (count goes down at once) with Undo on the row until the user leaves S-12; no Close button | UX-10 | REQ-SCAN-20 asks for the count to go down at once; per-row Undo keeps the no-confirmation rule safe. |
| One list with folder headings ("Pictures › WhatsApp › Sent") and the place in small grey text; images directly in a chosen folder are under its name alone | UX-10 | Matches the path the user knows; the place lets them find the folder on the computer. |
| The picture area sits beside the list (under the row in a narrow window); no buttons repeated under the picture | UX-10 | One place to act on each image; the picture is only for looking. |
| Images in a folder that can't be reached are still listed and can be marked; Show explains they can't be reached | UX-10 | REQ-SCAN-20 lists every left-out image; marking needs no file. |
| An image whose file has gone, found on Show, drops out with a line in the picture area | UX-10 | Same rule as for photos (REQ-SCAN-09), without a message-bar notice for a minor case. |
| Stretch: images said not to be photos are a second, grey section under the list, shown with **Show images you said are not photos (5)**, hidden again each visit | UX-11 | Same place, clearly told apart (REQ-SCAN-28), and out of the way unless asked for. |
| No "all of these" button per folder; raised as Q-19 | UX-10, 10 | Marking many at once would add to REQ-SCAN-20. (Superseded below: Q-19 agreed.) |
| **Q-19 closed, agreed** (REQ-SCAN-20 now asks for it): **None of these are photos** on each folder heading with two or more images waiting; no "are you sure?"; no lock; affected rows say "Marked as not a photo." with no Undo of their own; the heading says "4 images marked as not photos." with one **Undo** that puts exactly those back, until the user leaves S-12 | UX-10 step 7, M-04, `10-review-left-out.html` | One action, one Undo, where the action was; with one image, the row's own button does the same. (Changed in section 9: on every heading with at least one image waiting.) |
| M-31 counts only new photos, including a different file now at a known place; a photo that comes back is shown again but not counted, so "No new photos were found." stays true | M-31, UX-18 | Matches REQ-SCAN-31 and 32; a returning photo isn't new and is never mentioned. |
| M-19 for a folder with only left-out images offers **Check them** (opens S-12) instead of **Show the folder** | UX-04 | The folder has no tile any more. |
| The "nothing found" empty state adds a left-out line with **Check them** when images were left out | UX-02, UX-28 | Without tiles for such folders, the user needs another visible way to them at that moment. |
| The below-top-level chain example is now *Scans › Family*; *WhatsApp › Sent* shows REQ-GROUP-04's "no tile" case | 3.1, UX-06, mockup 04 | Keeps one example per rule and matches the requirements' WhatsApp example. |
| **Look for new photos** is a side bar button, above the left-out entry, shown differently from the places (how is for the visual design) | 2, 3.1, 4.2 | The side bar is the only bar on every browsing screen, the photo view included; the top bar isn't. **Owner may want to check.** |
| Wording "Look for new photos"; lock heading "Please wait: Photopher is looking for new photos." with "Checking your folders for photos that were added, changed or deleted." | UX-18, 6, 7 | "New" is what the user hopes for; the second line says it also catches changes and deletions. |
| No "are you sure?" before Look for new photos | UX-18 | It changes nothing the user made and shows its progress. |
| It stays available while selecting (selection kept), is greyed out while editing and during a lock, and greyed out with "Add a folder first" when there are no folders | 3.3, UX-18 | Same rules as + Add a folder; nothing to look in with no folders. |
| After it, M-31 always says what was found, including "No new photos were found."; it counts only new photos, adds left-out images, and names folders that couldn't be reached; no **Show them** | UX-18, M-31, T-20 | The user asked and waited; deleted photos are never mentioned (REQ-SCAN-32); new photos can be anywhere. |
| The startup check and plug-in check still end without a message | UX-03, UX-19 | The user didn't ask; the panel or banner going away shows it. |
| One line at the top of the Folders screen and one in the "nothing found" empty state explain that Photopher checks when it starts or when asked; the per-row drive line (T-17) is not used | S-06, UX-28, T-19 | All folders now behave the same, so one general explanation replaces the drive-only line. |
| A file found gone on open, Previous/Next, Copy, Edit or saving an edit: the photo goes at once, the user is in (or back to) the set it was opened from, M-32 is a notice with the action named ("couldn't open / show / copy / edit / save your changes to") | UX-33, M-32 | REQ-SCAN-09 and 26 rules; naming the action says what didn't happen. |
| Previous / Next onto a gone photo closes the photo view (and full window) rather than skipping to the next photo | UX-33 | REQ-SCAN-26 returns the user to the group; a silent skip would hide what happened. **Owner may want to check.** |
| M-32 says "removed or moved by another program since Photopher last looked", never why | M-32, 7 | Covers files now stored only online without saying so (REQ-SCAN-30). |
| A changed (not gone) file opens as it is, with nothing said; its preview may be out of date until the next check | UX-08, 3.2 | REQ-SCAN-09: brought up to date at the next check. |
| Frozen dialogs now only arise from the plug-in check; their line reads "Please wait: Photopher is checking a folder. You can carry on in a moment." | 3.4 | It is the only lock that starts by itself. |
| M-25 and M-27 use the same words for every kind of lock | UX-31 | The preview-quality lock is gone, so no variant is needed. |
| `02`, `04`, `05`, `05b`, `07`, `09`, `10`, `12`, `13`, `14`, `16` moved onto `mockups.css` when their side bars changed; `.side a.act` added for the action button | mockups | Agent rule; page rules kept as overrides. |

---

## 9. UX decisions made for the Step 3 review, final UX round

Owner decisions adopted as given (not UX choices): the heading button on every folder with at
least one image waiting, with a singular wording; starting Photopher while it is open brings the
open window to the front with no message; retired designs deleted; M-30's 40-letter line plain;
one picture area on S-12.

| Decision | Where | Reason (one line) |
|---|---|---|
| Retired IDs are listed in one line at the top of `ux.md`; §10 says "None" and points there | header, 10 | Process rule: no "was …" text and no copy of the old design in the spec. |
| M-34 wording: "Some of its photos are kept only online, so Photopher can't show them."; plain grey line under the count, no button | S-06, M-34 | Says what and why in everyday words; "kept" avoids "stored", "synced" and "cloud". |
| M-34 is the only place such files are mentioned (no word in M-19, M-31, the empty states or S-12) | UX-04, 7 | REQ-SCAN-30 asks for one line and nothing elsewhere. |
| The start-again message M-33 is a box at the top of the Welcome screen, not a message-bar notice | S-01, UX-31 D5, M-33 | The user must choose folders again, and Welcome is where that is explained; the message sits where they act. |
| M-33 has no button; it goes when the user leaves Welcome, and shows again if the window is closed on Welcome | UX-31 D5 | Leaving Welcome is the acknowledgement; closing early means the user hasn't acted yet. |
| M-33 says albums and folder names couldn't be kept, and no M-28 or M-29 is shown with it | UX-31 D5 | One message, and the user isn't surprised later by missing albums. **Owner may want to check** that naming the loss of albums is wanted. |
| After starting again, every setting is back to new (Show by Folder, full window explanation shown again, text size and contrast following the computer) | UX-31 D5 | REQ-NFR-REL-02 says "as on first use"; half-kept settings would be confusing. |
| Same place on a different drive: not D-13; D-16 opens with an extra line naming the other folder and saying this one is separate | UX-04, D-16, `07b-add-folder.html#otherdrive` | The two look identical in the file browser, so the user needs to know why there's no "already added". |
| When two folders share a place, each Folders row adds "· on the drive *Foo*" after the place; a drive with no name adds nothing | S-06, UX-04 | The only way to tell the two rows apart besides their names; kept small and grey. **Owner may want to check.** |
| M-08 on the Folders screen always adds "If you no longer have it, you can stop using it below." | M-08, UX-19 | One wording whatever the reason (REQ-SCAN-23) means the hint can't depend on the reason. |
| A chosen folder inside a hidden or system folder of another is added like any new folder: normal M-19 with **Show them**, normal D-08, its own top-level tile that changes with its name | UX-04, UX-05, UX-06 | Its photos weren't in Photopher before, so nothing about it is "nested". |
| S-12 heading for such a folder starts with its own name ("Wedding › Reception") | UX-10 step 2 | REQ-SCAN-20 and 33: label by the tracked folder whose top-level group it belongs to. |
| The heading button goes once every image under it has been marked one by one; the heading stays | UX-10 step 7 | Nothing left for it to do; the heading keeps the marked rows in place. |
| Stretch section headings have no **None of these are photos** | UX-11 | Those images are already marked not photos. |
| When Photopher is started while open, a minimised window is restored as well as brought to the front | UX-03 | Bringing a minimised window "to the front" would otherwise show nothing. |
| `index.html` lists the one example data set; scanning page counts aligned to it (Holidays 3,410; 9 left out during the first scan; Downloads 4) | mockups | Agent rule: one data set, numbers change in one place. |
| `index.html` moved onto `mockups.css` | mockups | Agent rule; its notes now carry the "Mockup note:" prefix. |
| Gate fixes: M-34 now reads "Some or all of its photos are kept only online, so Photopher can't show them." | M-34, S-06, UX-04 | One wording true both when a folder holds such files and when the chosen folder is itself kept only online (REQ-SCAN-30). |
| A chosen folder that is itself kept only online is named and added as usual; M-19 says "No photos were found."; its Folders row shows only name, place and M-34 (no count, no "can't be reached") | UX-04, S-06 | REQ-SCAN-30 allows no other mention; "can't be reached" would send the user looking for a drive. **Owner may want to check.** |
| Two folders at the same place on drives with the same name (or none) add no drive suffix; their names in Photopher and reachability tell them apart | UX-04, S-06 | The drive letter is the same by definition, so adding it wouldn't help; names always differ. |
| With no usable backup, damaged settings alone reset to first-use settings with no message; M-33 and the start-again Welcome are only for damaged information about the photos | UX-31 D5, UX-03, M-33 | REQ-NFR-REL-02 as revised. |
| D-07's row lists its other-drive line; the header no longer points to this log | ux.md | Matches UX-04, and the requirements and style guide. |
