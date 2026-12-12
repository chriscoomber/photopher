# Photopher: visual design decision log (Step 2b)

> **What this document is.** The owner's record of how the visual design in `style-guide.md`
> was decided: revision notes from each review round, items that were withdrawn, and wording
> that showed what changed from one round to the next. **It is not an input to later steps.**
> The current design, with every rule, value and ID still in force, is in `style-guide.md`
> alone. IDs here (`V-Dnn`, `V-Tnn`, `V-Unn`) are the same IDs as in the guide.

---

## 1. Revision notes

Moved from the top of `style-guide.md`.

**Revision (Step 2b review, round 2).** Adds the photo view's **narrow layout** (owner
decision, ux.md S-03 and UX-08 "Narrow window"): its switch rule, sizes and scrolling are in
the new section 7.14, with decisions V-D22 to V-D28, trade-offs V-T17 and V-T18, and UX change
V-U03.

**Revision (round 3).** Applies the owner's decision "keep buttons in view" (ux.md UX-08):
in both photo view layouts the photo's height always leaves room for the button row under it,
and for the message bar, so the row is in view when the view opens and while a message shows
(7.14, V-D23, V-D28, V-T17, V-T18, V-U03).

**Revision (round 4).** Fixes from the final pre-review: the reason beside greyed-out photo view
buttons now has its own always-kept line, so the photo area never changes size (V-D30, V-U04);
the narrow photo area no longer has a 3:2 limit (V-D23, V-T18; V-U03 withdrawn); the photo sits
at the bottom of its area so the button row is always directly under it (V-D31); the accepted
jump in photo size at the layout switch (V-T19); the search box rule corrected (7.4); the
smallest window recorded (V-D29, now required by REQ-NFR-USE-12); a note on the photo view path (13).

**Revision (round 5).** Adds **full window mode** (owner decision; ux.md S-11, D-14, M-23,
UX-29, UX-30): the new section 7.15, the **Show in full window** button in the photo view
(7.14), the Full window section of Settings (7.12), the edge controls' slide (9), decisions
V-D32 to V-D41 and trade-offs V-T21 to V-T23. Adds the two pieces of **colour polish** the
owner chose from the round 4 ideas, A and D, both made stronger: a lavender side bar and a
blue-to-lavender glow behind the Welcome screen and empty states (2.3, 6.4; V-D42 to V-D44).
The ideas page is removed; ideas B, C and E were not chosen.

Round 5 made no new UX changes.

**Revision (Step 3 review).** Follows the owner's Step 3 changes to the requirements and UX.

- *Removed:* the preview quality setting (its Settings cards with their descriptions, **Change
  quality**, dialog D-09, the "preview quality" scan lock); the "N images left out" strip and the
  "No photos here" box on folder tiles, and the not-a-photo strip; the yellow note and grey note
  inside a folder, with their **Check them** / **See them** buttons; the D-05 / D-06 review list
  dialog (its rows moved to the new screen); the "changes noticed" scan lock; the coverage row for
  REQ-SETTINGS-01; the "Warning fill" uses for strips and notes.
- *Added:* the Images left out screen S-12 (new section 7.16; decisions V-D52 to V-D55, V-D58;
  the Aside colour for its Stretch panel); the owner's answer to Q-19, **None of these are
  photos** on each S-12 folder heading with one Undo (V-D57); the side bar's pinned group with
  **Look for new photos** (V-D45, the look-again icon) and the left-out entry showing the count
  (V-D46, V-D47); the "looking for new photos" and "can be reached again" lock wording; name
  boxes with the place, the pale example and the M-30 reason line (7.4, V-D48); D-07 and D-16 /
  D-17; D-08 with up to two yellow boxes (V-D51); dialogs whose top stays put and whose buttons
  stay in view (V-D49, V-D50); D-15 (V-D56); M-25 to M-32; trade-offs V-T24 to V-T27; UX changes
  V-U05 (40 letters shown grey) and V-U06 (one picture area for both lists in S-12).
- *Changed:* top-level tiles, the banner and messages use the folder's name in Photopher; the
  banner's new M-08 wording (no button on the Folders screen); the Folders screen's two top lines
  and **Change name**; the frozen dialog line "Please wait: Photopher is checking a folder." (also
  in V-U02's wording); the progress panel's second line now comes from ux.md section 6.
- *Mockups:* new `images-left-out.html`; `dialog-stop-using.html` rebuilt as "Dialogs over the
  Folders screen" with eleven variants; the side bar of every page rebuilt; the locked page's
  default stage is now Look for new photos, and the un-sourced "photos so far" tile line is gone.
- *Checks:* `measure-layout.html` adds four named checks (side bar, dialog buttons, name box,
  S-12 layout); new contrast pairs for the left-out entry's icon and the Aside panel.

**Revision (final round for the Step 3 gate).** Applies the new process rules (a one-line
"Retired:" list per spec; traceability runs upstream only). V-U03 and V-U04 rows, which pointed
to this log, are removed from the guide and listed as retired. V-U05 (the 40-letter reason line
in plain grey) and V-U06 (one picture area for both S-12 lists) were adopted by ux.md (M-30,
S-12), so they are no longer changes and are retired too. Their text as it stood:

- V-U05: "The reason line 'A name can't be longer than 40 letters.' (M-30, at 40 letters) is
  plain grey, like the empty-box line, not in the problem style, and the box keeps its normal
  edge." Superseded ux.md M-30 ("like M-21") and the `07b-add-folder.html#taken` note.
- V-U06: "In Images left out, one picture area serves both lists." Superseded
  `10-review-left-out.html#ignored`, which drew a second picture area.

The pointer to this log in the guide's header and the "owner decision on Q-19" wording (Q-19 is
retired) are removed. Added: the start-again box M-33 (V-D59), the online-only line M-34
(V-D60), the drive's name in a place line and the other-drive line in D-16 / D-07 (V-D61), the
singular "1 image marked as not a photo.", and the rule that None of these are photos shows only
while its folder has an image waiting. Mockup examples follow the UX's one data set: S-12 lists
12 images in 3 folders with the data set's file names (the marked row moved to `#marked`);
Scans › Family has 2,980 photos; the locked page shows Look for new photos inside Pictures
with Phone March 2025 filling in ("230 photos so far", as the wireframe shows; this restores
the tile wording removed in the previous round), the folder-added lock names Holidays, and the
first scan shows 9 images left out.

---

## 2. Colour polish (round 5)

Moved from `style-guide.md` 2.1, 2.3 and 12.

- **How it was chosen.** The owner asked for "some colourful polish … subtle gradients, using
  relaxing blues and purples" that doesn't get in the way of clarity. Of the five ideas shown
  in round 4 the owner chose **A** and **D**, both stronger than first shown, and not B, C or E.
  Idea **A** is the **side bar tint**; idea **D** is the **glow**. The guide's palette rows,
  section 2.3 table and contrast table were labelled "(A)" / "(D)" and "colour polish A / D".
- **Glow strength.** The glow's value was described as "twice the tint of the round 4 sample".
- **Section 2.3 heading** was "Colour polish: the side bar tint and the glow (owner's choice)".
- **Side bar item edge (7.5).** "Before round 5 the resting edge was Edge; on the tint it would
  vanish, 1.28:1, so it is now a control edge."
- **V-D42** reason as first written: "The owner chose idea A, stronger, so the lavender is plain
  next to the grey content area." Decision text: "Side bar tint (polish A): …".
- **V-D43** reason as first written: "The owner chose idea D at about twice its first strength;
  this is exactly twice the first sample's tint." Decision text: "Glow (polish D): …".
- **V-D44** reason as first written: "At the lavender ends Border falls below 3:1 (2.96:1 on the
  side bar tint, 2.78:1 on the glow): the brief was to adjust the pair, not the tint."
- **V-T23** as first written: polish given up "The softer look of the old light item edges; a
  fully outlined greyed-out item"; why "The owner's chosen tint; every control edge keeps 3:1,
  and greyed-out controls are exempt as everywhere (their words keep 4.64:1)."
- **Coverage row (11)** was titled "Owner's request for colourful polish (Step 2b review)".

---

## 3. Withdrawn and superseded items

### V-U03 (withdrawn in round 4)

Added in round 2 and kept in round 3: the narrow layout's photo area had a **fixed 3:2 shape**,
a minor change from ux.md's own rule for the area. Withdrawn in round 4 (the final pre-review):
the narrow photo area no longer has a 3:2 limit, and follows ux.md's own rule (V-D23, V-T18).
The guide's row read: "*Withdrawn in round 4.* (It was a fixed 3:2 photo area in the narrow
layout; the area now follows ux.md's own rule, V-D23.)"

**V-D23** reason as first written after the withdrawal: "The height rule alone keeps the area
the same for every photo; a fixed 3:2 shape only made upright photos smaller."

### V-U04 (adopted into the UX)

Full text as it stood in the guide, before ux.md and `06-photo-view.html` adopted it:

| # | Change | Supersedes | Why |
|---|---|---|---|
| V-U04 | In the photo view, the reason for greyed-out buttons ("Can't reach this photo right now.") is on its own line **under** the button row, not beside the buttons. | ux.md UX-08 "Unavailable photo", "greyed out with the words … beside them", UX-09 "the reason written beside it", and `06-photo-view.html` (reason after the buttons). | Keeps the photo area, Previous and Next the same from photo to photo (V-D30): beside the buttons, the reason would sometimes wrap and push everything up. The words and their meaning are unchanged; they sit directly under the buttons they explain. |

Note that followed it: "V-U04 is now also how ux.md and `06-photo-view.html` describe the reason
line (the UX adopted it), so it no longer differs from the UX."

### V-D21

The decision read "Stacked-message divider (Ink line) **raised** to `#747E8A`" (reason: "Meets
3:1 against Ink"). The earlier value was not recorded in the guide.

---

## 4. Owner-facing framing removed from the guide

- Section 12 was titled "Visual decisions for the owner to check".
- Section 10 began: "Each of these gives up some polish for clarity (REQ-NFR-USE-04). The owner
  can reverse any of them."
- **V-T19** reason began "Owner decision (option a): one simple switch rule; …" (the owner chose
  option a, keeping one switch rule and accepting the jump in photo size at the switch).
- **V-D29** reason began "Required by **REQ-NFR-USE-12** (owner decision, Step 2b review)."
- **Photo view path (13, "Conflict in the inputs")** ended: "If the owner wants the parts to be
  buttons here too, they would take the Path part look from 7.2, with no other change."
- **Full window during a scan lock (7.15)** and coverage row REQ-BROWSE-10 cited "REQ-BROWSE-10
  as amended by the owner's Q-18 decision" / "as amended by Q-18". The guide now cites
  REQ-BROWSE-10 and the owner decision Q-18 without the "amended" history.
