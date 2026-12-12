# Photopher: visual style guide (Step 2b)

> **What this document is.** How Photopher looks: colours, type, sizes, shapes, and how every
> control looks in every state. It is built on the screens, flows and wording in
> `docs/02-ux/ux.md` and its wireframes. The very few places where the look needed a small
> change to them are listed in section 13. It gives plain values only.
>
> **Polished mockups** that use this guide exactly are in `docs/02-ux/visual/mockups/`. Start at
> `mockups/index.html`. `mockups/components.html` shows every control in every state, in normal
> and high contrast, side by side.
>
> **Units.** Sizes are in pixels at 100% display scaling. They grow with the computer's own
> display scaling (for example, at 125% a 44 px button is drawn 55 px tall). Colours are sRGB
> hex values. Contrast ratios are WCAG 2.x ratios, **computed by script** from the hex values
> and **rounded down** to two decimals.
>
> **IDs.** Visual decisions are `V-Dnn` (section 12), trade-offs `V-Tnn` (section 10) and minor
> UX changes `V-Unn` (section 13), so they don't clash with the UX's `D-nn` dialogs or `T-nn`
> trade-offs. IDs are never reused. This guide cites only requirement and UX IDs, and its own.
>
> **Retired:** V-U03, V-U04, V-U05, V-U06.
>
> **Checks.** The contrast ratios, text widths and photo view sizes in this guide were computed,
> and every mockup page was rendered and looked at, with the scripts in
> `docs/02-ux/visual/checks/` (see its `README.md`). Anyone can re-run them from the project root.
>
> This guide states the current design only.

## Contents

1. Look in one paragraph
2. Colours
3. High-contrast palette
4. Type
5. Spacing and size
6. Shapes and depth
7. Controls and states
8. Icons
9. Motion
10. Trade-offs (clarity over polish)
11. Requirement coverage
12. Visual decisions
13. UX changes

---

## 1. Look in one paragraph

Photopher should feel like a **calm, well-lit, tidy room**: a light, neutral grey background,
white cards and bars, near-black text, and one strong blue that always means "this is the one
that is on or chosen". Everything that can be clicked looks like a button, with a visible edge
and words on it. Nothing relies on colour alone, a hover, or a faint shade to show what it is or
what state it is in. Colour is kept for meaning: **blue** for chosen and selected, **yellow** for
"have a look at this" (images left out, and what stopping using a folder loses), **red** for "something is wrong or can't be undone",
and **dark** bars for the two things the user must never miss (the selection bar and messages).
The photos themselves bring the colour; the only other colour is a soft blue-to-lavender
tint in two quiet places, the side bar and the Welcome and empty screens, which makes the app
feel gentle without touching anything the user reads or clicks. This suits a non-technical, possibly older user: it is
quiet enough not to distract from the photos, high-contrast enough to read without effort, and
predictable, so the same look always means the same thing.

---

## 2. Colours

### 2.1 Palette (normal)

| Name | Value | Used for |
|---|---|---|
| **Background** | `#F4F5F7` | The window behind everything: content area, path row, photo view stage, side bar item fill. |
| **Surface** | `#FFFFFF` | Things that sit on the background: top bar, group tiles, details panel, dialogs, cards, progress panel, secondary buttons, text boxes. |
| **Text** | `#1A1D21` | All normal text, icons next to words, the keyboard focus ring, the edge of an empty tick box. |
| **Muted text** | `#50565E` | Secondary text only: full places on the computer (also the place under a name box in dialogs), photo counts, "photo 2 of 212", reasons under headings, explanations and the "your computer's own setting" line in Settings, field names in the details panel, hint text in text boxes (including the pale example in an empty name box), the plain grey reason line under a name box (M-30), the explanation under a name box, the picture area's start line in Images left out. Never for anything the user must read to act. |
| **Accent** | `#1A56B8` | Primary button fill, the edge of chosen choices, the current side bar item's bar, progress bar fill, busy sign arc, progress panel edge, focused text box edge. |
| Accent hover | `#164A9E` | Primary button when hovered. |
| Accent pressed | `#123D82` | Primary button while pressed. |
| **Chosen** | `#DCE8FB` | Fill of a chosen choice (Show by, Settings choices, current side bar item, a ticked Welcome row, the row being shown in Images left out). |
| Hover | `#E8EEF7` | Fill of a secondary button, side bar item or tile when hovered. |
| Pressed | `#D5DFEE` | Fill of a secondary button or side bar item while pressed. |
| **Border** | `#7A828C` | The 2 px edge of every control (buttons, text boxes, progress bar track, the Images left out grey panel), and the hover ring on photos. Meets 3:1 so controls can be found. |
| Edge | `#C3C8CF` | Card and bar edges that are not controls on their own: tile edges, side bar and top bar dividers, details panel, spinner track. (Side bar items' edges are Border on tint, 7.5.) |
| **Warning** fill | `#FFF3C4` | "Have a look at this": the yellow boxes in D-08 (up to two in one dialog). |
| Warning edge | `#8A6100` | Edge and left bar of warning fills, warning icon (in yellow boxes, and on the side bar's left-out entry while images are waiting). |
| **Error** | `#B42318` | Caution buttons (words and edge), the left bar of the "can't be reached" banner and Folders row, the reason line under a name box when the name can't be used (M-21, M-30), alert icon. |
| Error fill | `#FDECEA` | The "can't be reached" banner (M-08); caution button hover. |
| Error pressed | `#F9D3CF` | Caution button while pressed. |
| **Selection** | `#1A56B8` | The frame and filled tick of a selected photo. The same blue as Accent on purpose: one colour means "chosen" everywhere. |
| **Disabled** fill | `#ECEEF1` | Fill of any greyed-out control (and of a photo tile whose preview isn't ready yet). |
| Disabled text | `#646B73` | Words on greyed-out controls. Kept readable on purpose (see trade-off V-T02). |
| Disabled edge | `#C4C9CF` | Edge of greyed-out controls. |
| **Ink** | `#1F2733` | The two "can't miss" bars: the selection bar and the message bar. Also the video chip, the frozen band in dialogs and hover text. |
| On ink | `#FFFFFF` | Text and button edges on Ink. |
| Ink muted | `#C9D1DB` | The helper line in the selection bar. |
| Ink hover | `#36404D` | Button fill on Ink when hovered or pressed. |
| Ink line | `#747E8A` | Divider between stacked messages; edge of a greyed-out button on Ink; track of the small spinner on Ink. |
| Ink disabled text | `#A9B2BD` | Words on a greyed-out button on Ink. |
| "Can't reach" chip | fill `#FFFFFF`, words and 1 px edge Text `#1A1D21` | The chip on a faded photo. Fixed colours, because it sits on a photo, not on the interface. |
| Veil | Background at 60% | Laid over the window during a scan lock, under the busy sign and progress panel. |
| Scrim | Text at 50% | Dims the window behind a dialog. |
| **Border on tint** | `#6E7480` | The 2 px edge of controls that sit on one of the two tints (2.3): side bar items, and the buttons, Welcome rows and text boxes on the Welcome screen and in empty states. Border would fall to 2.96:1 at the side bar's lavender end and 2.78:1 at the glow's; this keeps 3:1 everywhere. |
| **Aside** | `#E5E8ED` | Fill of the Stretch panel "Images you said are not photos" in Images left out (7.16), with a 2 px Border edge and a 6 px Border left bar. Used nowhere else, and never on a control, so it can't be mistaken for greyed out. |
| **Stage** | `#16191D` | The plain background around the photo in full window mode (7.15). |
| Side bar tint | gradient, see 2.3 | The side bar's fill. |
| Glow | gradient, see 2.3 | Behind the Welcome screen and inside empty-state blocks. |

Photo placeholders in the mockups are flat blocks of muted colours (`#9DB4C0`, `#C9B79C`,
`#8FA98F`, `#D4A5A5`, `#7E8C9E`, `#B8A1C9`, `#A3B18A`, `#E0C097`). They stand in for real photos
and are not part of the palette.

### 2.2 Contrast (normal)

Text pairs (WCAG AA needs 4.5:1 for normal text, 3:1 for large text). Every pair passes AA for
normal-size text.

| Text | On | Ratio | Where |
|---|---|---|---|
| Text `#1A1D21` | Surface `#FFFFFF` | 16.91:1 | Most text; "Can't reach" chip |
| Text | Background `#F4F5F7` | 15.50:1 | Path row, headings in content |
| Text | Chosen `#DCE8FB` | 13.67:1 | Chosen choices, current side bar item |
| Text | Hover `#E8EEF7` | 14.50:1 | Hovered buttons |
| Text | Pressed `#D5DFEE` | 12.57:1 | Pressed buttons |
| Text | Warning fill `#FFF3C4` | 15.19:1 | Yellow boxes in D-08 |
| Text | Error fill `#FDECEA` | 14.78:1 | "Can't be reached" banner |
| Muted `#50565E` | Surface | 7.41:1 | Counts, places on tiles, in panels and under name boxes, hint text in text boxes, the grey reason line (M-30), the S-12 start line |
| Muted | Background | 6.79:1 | Place under the path, reasons, "photo 2 of 212", Settings explanations and the "your computer's own setting" line |
| Muted | Warning fill | 6.65:1 | (allowed, not used today) |
| White | Accent `#1A56B8` | 6.84:1 | Primary buttons, tick in selected photo |
| White | Accent hover `#164A9E` | 8.37:1 | Primary hover |
| White | Accent pressed `#123D82` | 10.41:1 | Primary pressed |
| Accent | Surface | 6.84:1 | (allowed for text, not used for text today) |
| Error `#B42318` | Surface | 6.57:1 | Caution buttons, the M-21 / M-30 problem line |
| Error | Error fill | 5.74:1 | Caution button hover |
| Error | Error pressed `#F9D3CF` | 4.77:1 | Caution button pressed |
| Disabled text `#646B73` | Disabled fill `#ECEEF1` | 4.64:1 | Every greyed-out control: buttons, side bar items, text boxes, choices |
| Disabled text | Surface | 5.39:1 | (allowed, not used today: every greyed-out control has the Disabled fill) |
| White | Ink `#1F2733` | 15.04:1 | Selection bar, message bar, video chip, hover text, frozen band |
| Ink | White | 15.04:1 | Count chip and "Add to album…" on the selection bar, OK on messages |
| Ink muted `#C9D1DB` | Ink | 9.75:1 | Selection bar helper line |
| White | Ink hover `#36404D` | 10.51:1 | Hovered and pressed buttons on Ink |
| Text | Aside `#E5E8ED` | 13.76:1 | Heading, explanation and folder headings in the S-12 grey panel |
| Muted | Aside | 6.03:1 | Places under folder headings in the grey panel |
| Ink disabled text `#A9B2BD` | Ink | 7.01:1 | Greyed-out "Add to album…" at 0 selected; buttons on Ink during a lock |

Edges and shapes that identify a control or a state (WCAG 1.4.11 needs 3:1):

| Edge | Against | Ratio |
|---|---|---|
| Border `#7A828C` | Surface / Background | 3.88:1 / 3.56:1 |
| Accent edge | Chosen fill | 5.53:1 |
| Selection frame | Background / Surface | 6.27:1 / 6.84:1 |
| Warning edge `#8A6100` | Warning fill / Surface | 4.97:1 / 5.54:1 |
| Error | Error fill / Surface / Background | 5.74:1 / 6.57:1 / 6.02:1 |
| Focus ring (Text) | Surface / Background | 16.91:1 / 15.50:1 |
| Focus ring on Ink (white) | Ink | 15.04:1 |
| Ink line `#747E8A` | Ink | 3.64:1 |
| Border (grey panel edge and left bar) | Aside / Background | 3.16:1 / 3.56:1 |
| Warning edge (left-out entry's warning icon) | Background / Chosen / Hover / Pressed | 5.07:1 / 4.47:1 / 4.74:1 / 4.12:1 |

Edge `#C3C8CF` is below 3:1 on purpose (1.68:1 on Surface, 1.54:1 on Background): it only
outlines cards whose content (a collage, a name) already identifies them. Every *control* uses
Border. Disabled edge is not required to reach 3:1 (WCAG exempts greyed-out controls); the
Disabled fill and Regular-weight words are what show "greyed out".

Full window mode (7.15): the controls over the photo are white with a 2 px Text edge, so one of
the two always stands out, whatever the photo:

| Edge | Against | Ratio |
|---|---|---|
| Control fill (Surface) | Stage `#16191D` / a dark photo | 17.63:1 against Stage |
| Control edge (Text) | a white photo | 16.91:1 |
| Greyed-out control fill (Disabled fill) | Stage | 15.17:1 |
| Focus ring (white, with a Text halo, 7.15) | Stage / a white photo | 17.63:1 / 16.91:1 (halo) |

### 2.3 Colour polish: the side bar tint and the glow

Two soft blue-to-lavender tints give the app some calm colour (the owner's request for subtle
gradients in relaxing blues and purples) without getting in the way of clarity. They are the
only gradients in the app (6.4).

| Name | Value | Used on | Not used on |
|---|---|---|---|
| **Side bar tint** | A straight top-to-bottom blend from `#ECEFFC` (light blue-lavender) at the top to `#E4DDF7` (lavender) at the bottom, spread over the side bar's full height. It does not move when the side bar's album list scrolls. | The side bar's fill, on every screen that has the side bar (My photos, albums, photo view, Folders, Settings, search, Edit). | The top bar, path row, content area, tiles, items in the side bar (they keep their Background fill), dialogs. |
| **Glow** | A diagonal blend, top left to bottom right, from `#D3E1FB` (soft blue) to `#E1D5F7` (soft lavender). | The **whole window** of the Welcome screen (S-01), behind its centred column; and each **empty-state block** in the content area (UX-28: My photos with no folders or nothing found, "There are no photos in this folder.", an empty album, no search matches, Folders with no folders), as the block's own fill, radius 12, 32 / 40 padding, no edge. | The side bar's "No albums yet." (it is already on the side bar tint); the Add to album dialog's "You don't have any albums yet." (dialogs stay plain Surface); anything that is not an empty state. |

Rules for both:

- **Nothing on them changes except control edges.** Text, Muted text, buttons and their states
  look exactly as elsewhere. The 2 px edge of a control on a tint uses **Border on tint**
  (`#6E7480`) instead of Border, so it keeps 3:1 against every point of the blend.
- **High contrast: flat.** Both become plain black (the side bar keeps its 2 px white edge; an
  empty-state block gets a 2 px white edge so it still reads as one block).
- **Larger text** changes nothing about them.
- They never move, fade or shift, and never mark a state: a tint is never hover, chosen or
  greyed out.

Contrast, at the **worst end** of each blend (every pair checked at both ends by
`checks/contrast.py`):

| Pair | Side bar tint | Glow |
|---|---|---|
| Text on it | 12.87:1 | 12.13:1 |
| Muted on it ("Albums", "No albums yet.", "Not available while selecting"; empty-state hints) | 5.64:1 | 5.31:1 |
| Border on tint (control edges) | 3.57:1 | 3.36:1 |
| Accent (current item's edge and bar; Primary button fill) | 5.21:1 | 4.91:1 |
| Focus ring (Text) | 12.87:1 | 12.13:1 |
| Disabled edge (greyed-out items; exempt, as everywhere) | 1.26:1 | 1.15:1 to 1.24:1 (greyed-out buttons on the Welcome screen or an empty state during a scan lock; exempt, the words keep 4.64:1 on their own fill) |

Side bar items keep their Background fill (1.20:1 against the tint): their **Border on tint**
edge (3.57:1, and 4.30:1 against their own fill) is what outlines them, as Border does
elsewhere. A greyed-out side bar item keeps the Disabled look; its words stay at 4.64:1 on their
own fill (trade-off V-T23).

---

## 3. High-contrast palette

Same names, high-contrast values. High contrast is a different set of values, not a filter:
shadows and tints are removed and every edge becomes 2 px white. Every value below is also the
value in `mockups/style.css`.

| Name | Value | Notes |
|---|---|---|
| **Background** | `#000000` | |
| **Surface** | `#000000` | Cards and bars are told apart by 2 px white edges, not by fill. |
| **Text** | `#FFFFFF` | |
| **Muted text** | `#D9D9D9` | Still very strong; it only shows a little hierarchy. |
| **Accent** | `#3FF0FF` (cyan) | Progress panel edge and bar fill, busy sign arc, focused text box edge. |
| Primary button | fill and edge `#FFFFFF`, words `#000000` | Primary is white, so it is never confused with a chosen (cyan) choice. |
| Primary hover / pressed | fill and edge `#3FF0FF`, words `#000000` | Pressed looks the same as hovered in high contrast: a darker cyan would lose contrast, and pressed lasts only while the button is held. |
| **Chosen** | fill `#3FF0FF`, edge `#3FF0FF`, words `#000000` | Also the tick icon stays. |
| Hover (secondary, side bar item, tile, choice) | fill `#000000`, edge and words `#3FF0FF` | |
| Pressed (secondary) | fill `#3FF0FF`, words `#000000` | |
| **Border** / Edge | `#FFFFFF` | All edges and dividers 2 px. |
| **Warning** | fill `#FFE600`, edge `#FFE600`, words `#000000` | |
| Button in a yellow note | fill `#000000`, edge `#000000`, words `#FFFFFF`; hover fill `#3FF0FF`, words `#000000` | A white edge would vanish on yellow. Buttons in a grey note are ordinary secondary buttons. |
| Warning icon in a yellow note | `#000000` | The yellow edge colour would vanish on the yellow fill. |
| **Error** | `#FF7B7B` (edges, left bars, caution words, error text, alert icon) | |
| Error fill | `#000000` | The banner is black with a `#FF7B7B` edge and left bar. |
| Caution hover | fill `#000000`, 3 px `#FF7B7B` edge, words `#FF7B7B` | |
| Caution pressed (Error pressed) | fill `#FF7B7B`, 3 px `#FF7B7B` edge, words `#000000` | |
| **Selection** | `#3FF0FF` frame, `#000000` inner line, `#000000` tick on `#3FF0FF` | |
| Tick box | fill `#000000`, 2 px `#FFFFFF` edge; ticked: fill `#3FF0FF`, 2 px `#000000` edge, `#000000` tick | |
| **Disabled** | fill `#000000`, words and **dashed** edge `#A6A6A6` | The dashed edge is the non-colour sign of "greyed out" in high contrast. |
| **Ink** | `#FFFFFF`, words `#000000` | The selection bar and message bar invert: white bars with black words. |
| On ink | `#000000` | Words and 2 px button edges on the white bars. |
| Ink muted | `#000000` | The selection bar helper line is black like the rest. |
| Ink hover | fill `#3FF0FF`, words `#000000`, edge `#000000` | Hovered or pressed button on the white bars. |
| Ink line | `#000000` | Divider between stacked messages. |
| On Ink, main ("Add to album…", OK) | fill `#000000`, words `#FFFFFF` | |
| Count chip on the selection bar | fill `#000000`, words `#FFFFFF` | |
| Search box on the selection bar | fill `#000000`, words `#FFFFFF`, hint `#D9D9D9`, 2 px `#000000` edge | |
| Ink disabled | words and dashed edge `#595959` | |
| Small spinner on the white frozen band | track `#A6A6A6`, arc `#000000` | The black Ink line would hide the black arc. |
| Message bar edge | 3 px `#FFFFFF` edge with a 3 px `#000000` outline | Stands clear of black content and of white cards behind it. |
| **Focus ring** | `#FF7BFF` (magenta), 3 px; `#000000` on the white bars | A colour used nowhere else, so focus is never confused with chosen or hover. |
| Veil | Black at 60% | |
| Scrim | Black at 75%; dialogs get a 3 px white edge | |
| Faded unavailable photos | 35% strength (normal: 40%) | |
| Photo whose preview isn't ready | Black with a 2 px dashed `#A6A6A6` edge | Otherwise it would vanish into the black background. |
| Hover text | White box, black words, 2 px black outline | Follows the inverted Ink. |
| "Can't reach" chip | fill `#FFFFFF`, words and 1 px edge `#000000` | |
| Aside (S-12 grey panel) | `#000000`, 2 px `#FFFFFF` edge and 6 px `#FFFFFF` left bar | The edge and bar, with the panel's heading, set it apart. |
| Left-out entry's warning icon | `#FFE600` on black; black when the entry is current (on cyan); cyan when hovered | |
| Side bar tint, Glow | `#000000` (flat) | No gradients in high contrast (2.3). Empty-state blocks get a 2 px white edge. |
| Border on tint | `#FFFFFF` | Same as Border. |
| Stage (full window) | `#000000` | |
| Controls over the photo (full window) | fill `#000000`, 2 px `#FFFFFF` edge, words `#FFFFFF`, with a 2 px `#000000` outline outside the edge | The black outline keeps the white edge clear on a white photo; the white edge keeps it clear on a dark one (7.15). |

Photos, collages and the video chip keep their own colours: they are content, not interface.

### 3.1 Contrast (high contrast)

| Pair | Ratio |
|---|---|
| White on black (text, edges) / black on white (primary, Ink bars, "Can't reach" chip) | 21.00:1 |
| Muted `#D9D9D9` on black | 14.87:1 |
| Black on cyan `#3FF0FF` (chosen, pressed, Ink hover, selected tick) / cyan on black (hover words and edges, selection frame, progress fill) | 15.11:1 |
| Black on yellow `#FFE600` (warning) / yellow edge on black | 16.57:1 |
| Error `#FF7B7B` on black / black on Error (caution pressed) | 8.37:1 |
| Disabled `#A6A6A6` on black | 8.62:1 |
| Ink disabled `#595959` on white | 7.00:1 |
| Focus `#FF7BFF` on black | 9.52:1 |

---

## 4. Type

### 4.1 Family

**Segoe UI** (on Windows 11 its newer cut, **Segoe UI Variable**, where present), which every
Windows 11 computer already has. On macOS and Linux (Stretch), the system's own interface font is
used instead (San Francisco on macOS; on Linux the desktop's default sans-serif, such as Cantarell,
Noto Sans or DejaVu Sans), then Arial. Nothing is bundled or downloaded.
*Reason:* it is the font the user already reads every day on Windows, it is very legible at small
sizes, and it has clear figures.

Only two weights are used: **Regular (400)** and **Semibold (600)**. No italics anywhere (see
decision V-D12). No capitals-only text. Numbers that count up (the progress number, photo counts
on the Folders screen while scanning) use **equal-width digits** so they don't jiggle.

**Names** (of folders, albums and files) inside running text are **Semibold**: in messages,
dialog text, notes and banners, for example "Added 12 photos to **Holiday**." or "(**Holiday**,
**Family**)". Where the UX writes a name in italics (*Holidays*), it is shown Semibold, never
italic. In text that is already Semibold (titles, headings, the progress panel heading, the
M-21 / M-30 problem line, labels), the name takes no extra mark: the whole line is already Semibold.

**Words the UX marks bold** in running text are Semibold too: button names quoted in a sentence
("press **It's a photo**", "press **Look for new photos**"), the first clause of a yellow box,
and reassurance sentences.

### 4.2 Scale

Line heights are fixed values, not multiples, so a developer can match them exactly.

| Step | Normal: size / line / weight | **Larger text**: size / line / weight | Used for |
|---|---|---|---|
| **Display** | 32 / 40 / 600 | 40 / 50 / 600 | Welcome title only. |
| **Title** | 24 / 32 / 600 | 30 / 40 / 600 | Screen headings ("Settings", "Folders", "Album: Holiday", "Photos of "cat""), dialog titles, empty-state headings. |
| **Heading** | 20 / 28 / 600 | 25 / 34 / 600 | The "where am I" path (also in the photo view), section headings ("Photos in this folder", "Date not known", Settings sections, "Images you said are not photos"), the progress panel heading, "Selecting photos" and the count in the selection bar, folder names on the Folders screen, "Please wait" in the busy sign, the first sentence of the photo view's message box, "Editing IMG_1234.JPG". |
| **Tile name** | 18 / 24 / 600 | 22 / 30 / 600 | Group tile names; album names in D-01; folder names in Welcome rows; folder headings in Images left out. |
| **Body** | 16 / 24 / 400 | 20 / 30 / 400 | All other text: messages, notes, banners, dialog text, details panel values, Settings explanations and choice descriptions, the progress panel's other lines, side bar items (in 600). |
| **Label** | 16 / 20 / 600 | 20 / 26 / 600 | Words on buttons and choices. Greyed-out buttons drop to 400. |
| **Small** | 14 / 20 / 400 (600 where marked) | 18 / 26 / 400 | Full places on the computer, photo counts on tiles, the copies strip on its tile, the place under a name box in dialogs, the smaller last paragraph of D-07, "Can't reach" and "Video" chips (600), details panel field names (600), "Albums" heading in the side bar (600), "Not available while selecting" and "Add a folder first" in the side bar, selection bar helper line, hover text. Nothing in the app is smaller than this. |

**Larger text** multiplies every step by about 1.25 (owner decision: one larger size). It
applies to all text in the app at once, including dialogs, messages and the Welcome screen.
It is the **same single size** whether the user chose it in Settings or Photopher turned it on
because the computer is set to show text larger than standard (REQ-NFR-USE-11). The computer's
own text-size percentage only decides whether Larger is on; it does not make the text grow
further (decision V-D16). The computer's *display scaling* still enlarges everything, as for
every app.

Rules so that nothing is cut off or overlaps (REQ-NFR-USE-07):

- Text always **wraps**; it is never cut off with "…" and never shrunk to fit. This includes
  group tile names, album names in the side bar, path parts and button labels.
- Buttons grow to fit their words. A row of buttons that no longer fits **wraps onto the next
  line**, keeping its order.
- Text boxes are never narrower than their hint (7.4), so a hint is never cut off.
- The top bar and the selection bar wrap as described in 7.7 and 7.8.
- Group tiles keep their width; a long name wraps and the tile grows taller. All tiles in a
  row take the height of the tallest.

---

## 5. Spacing and size

### 5.1 Spacing scale

| Name | Value | Typical use |
|---|---|---|
| S1 | 4 | Gap between a tile name and its count; chip padding; gap between a Settings explanation and the line under it. |
| S2 | 8 | Gap between photos in a grid; gap between icon and words; between side bar items; between a search box and its button. |
| S3 | 12 | Gap between buttons in a row; padding inside notes, banners and messages (vertical); space above Settings choice cards. |
| S4 | 16 | Page padding; gap between group tiles; padding inside cards and messages (horizontal). |
| S5 | 24 | Dialog padding; space above section headings; space above a dialog's buttons. |
| S6 | 32 | Space around the busy sign's contents; empty states' inner padding. |
| S7 | 48 | Space above empty-state blocks. |

Spacing does **not** change with Larger text; controls and text grow instead.

### 5.2 Sizes

| Thing | Normal | Larger text |
|---|---|---|
| **Minimum click target** (any button, side bar item, choice, tick row) | 44 × 44 | 52 × 52 |
| Button padding (left / right) | 16 | 20 |
| Icon next to words | 20 × 20 | 24 × 24 |
| Tick box (Welcome rows, photo tiles while selecting) | 28 × 28 (the whole row or photo is the click target) | 32 × 32 |
| **Group tile** | 180 wide: 8 padding, a 160 × 160 collage (2 × 2, 2 px gaps, each cell 79 × 79), then name and count. Height follows the text. | Same width; text wraps, tile grows taller. |
| **Photo tile** | 120 × 120, square crop | 120 × 120 (photos don't grow with text) |
| Gap between group tiles / between photos | 16 / 8 | 16 / 8 |
| **Side bar** | 232 wide, full window height | 272 wide |
| **Top bar** | at least 64 tall (44 controls + 10 above and below); wraps to more rows as 7.7 says | at least 76 |
| Selection bar | at least 64 tall for the controls row, plus the helper line; wraps as 7.8 says | grows with text |
| Side bar: pinned group (7.5) | Look for new photos (at least 44, padding 8 left and right), 16, the left-out entry, Folders, Settings, 8 apart | at least 52 each |
| Path row | at least 56 tall | grows with text |
| Text boxes | 44 tall | 52 tall |
| **Search box** | **360 wide**: never narrower than its whole hint (see 7.4 for the rule) | **440 wide** |
| **Photo view layout switch** (7.14) | Narrow layout when the content area is narrower than **1048** (window narrower than **1280**) | narrower than **1192** (window narrower than **1464**) |
| **Photo view**, normal layout: Previous / Next | 88 wide, as tall as the photo area (at least 160) | 104 wide |
| Photo view, normal layout: details panel | 280 wide | 320 wide |
| **Photo view**, narrow layout: Previous / Next | **128 × 44** | **160 × 52** |
| Photo view, narrow layout: photo area | width: content width − 32 − scroll bar (12). Height: the height under the path row − 52 − the button row with its reason line − the message bar's room (68, or the bar's real height if taller); never under 160 (7.14) | same rule; scroll bar 14, message bar room 76 |
| Photo view, both layouts: reason line under the button row | one Body line, 24 tall, 8 under the buttons; always kept, even when empty (V-D30) | 30 tall |
| Photo view, both layouts: room kept for the message bar | one bar row, 68, + 16 below it + 12 above it | 76 + 16 + 12 |
| Photo view, narrow layout: details panel | fills the space between Previous and Next (12 from each); two columns when each can be at least 240 wide | two columns when each can be at least 300 wide |
| Message bar | at least 68 tall per row; 16 from the content area's left, right and bottom edges; never covers the side bar | grows with text |
| Dialog | 560 wide (shrinks to fit a small window, never below 360); at most 90% of the window's height, then the text between its title and its buttons scrolls (7.9) | 680 wide |
| Progress bar | 24 tall, full width of the panel | 28 tall |
| Busy sign | spinner 40 × 40 with a 5 px ring, "Please wait" under it, in a card with 20 / 32 padding | same spinner, larger words |
| **Images left out (7.16)**: layout switch | Wide layout (list beside the picture area) when the content area is at least **1028** wide (window at least **1260**); narrow layout below | at least **1186** (window at least **1458**) |
| Images left out: list column (wide layout) | **624** wide | **740** wide |
| Images left out: picture area (wide layout) | the rest of the width, at least **320**; 24 from the list | at least **360** |
| Images left out: row | at least 56 tall (44 buttons + 6 above and below), 12 left / right padding | at least 64 |
| Settings choice card | at least 200 wide (at most 280) and 64 tall | grows with text |
| Scroll bars | 12 wide, always shown while something can scroll | 14 wide |
| Photo view: **Show in full window** | Secondary, last in the button row, **24** from the button before it (other buttons are 12 apart) | same |
| **Full window**: Leave full window | Secondary over the photo, 16 from the top and right of the app's window | same, larger words |
| Full window: edge strips (where Previous / Next slide in) | **120** wide, full height of the window below the top **76** (so the strips never overlap Leave full window) | **136** wide, below the top **84** |
| Full window: Previous / Next | **88 × 160** (as the photo view's big steps), vertically centred, 16 from the window's edge when in | **104 × 184** |
| Full window: explanation (D-14) | 560 wide, never wider than the window less both edge strips; at most the window's height less 2 × 76, then its text scrolls | 680 wide; less 2 × 84 |
| Full window: first / last notice (M-23) | up to 560 wide, 24 above the window's bottom edge; 12 / 16 padding | grows with text |
| Full window: progress panel during a lock | 16 from the top and left, up to 720 wide, always ending 16 left of Leave full window | same |
| Smallest window the layout must work fully in (**REQ-NFR-USE-12**, normal and Larger text, no largest size; V-D29) | 1024 × 640 (at that size the top bar wraps, and the photo view uses its narrow layout, 7.14). Below it nothing is cut off or hidden: rows keep wrapping, the content area scrolls, and the photo view's photo area stops at 160 tall, after which the area under the path row scrolls; but the layout is not designed or checked there (REQ-NFR-USE-12 sets nothing below 1024 × 640). | same |

---

## 6. Shapes and depth

### 6.1 Corner rounding

| Radius | Used on | Not used on |
|---|---|---|
| 12 | Dialogs, the busy sign card | |
| 8 | Group tiles, progress panel, details panel, Folders rows, message bar, cards, Welcome rows, Settings choice cards, the Images left out row cards, picture area and grey panel | |
| 6 | Buttons, side bar items, text boxes, notes, banners, the count chip | Joined Show by buttons: only the outer corners of the group are rounded |
| 4 | Photo tiles, collages, tick boxes, chips on photos, strips on tiles, progress bar, hover text | |
| 0 | The side bar, top bar and selection bar (they run edge to edge) | |

No fully round ("pill") buttons. *Reason:* square-ish buttons read as buttons on Windows; pills
read as tags.

### 6.2 Borders

| Width / style | Where |
|---|---|
| 2 px Border, solid | Every control: buttons, text boxes, Welcome rows, Settings choice cards, progress bar track. |
| 2 px Text, solid | Empty tick boxes. |
| 2 px Edge | Group tiles, details panel, Folders rows, busy sign card. |
| 2 px Border on tint, solid | Side bar items at rest; controls on the Welcome screen and in empty states (2.3). |
| 1 px Edge (2 px in high contrast) | Dividers: side bar's right edge, top bar's bottom edge, lines between Images left out rows and D-10 items. |
| 2 px Edge | The Images left out row cards and picture area. |
| 2 px Border **plus a 6 px left bar** | The Images left out grey panel (Aside fill). |
| 1 px coloured edge **plus a 6 px left bar** in the same colour | Notes (Warning), grey notes (Border), banners (Error), the "can't be reached" Folders row (Error, left bar only), the current side bar item (Accent, left bar inside the chosen fill). The thick left bar is how the eye finds them. |
| 2 px **dashed** Border | The photo view's message box, and the same box in the Images left out picture area ("This photo can't be reached right now", "Loading…"). Dashed means "there is no picture here", never "you can click this". |
| 2 px dashed Disabled edge | Greyed-out controls in **high contrast only**. |

### 6.3 Shadows

| Level | Value | Where | Not used |
|---|---|---|---|
| 1 | 0 1 2 at 12% Text | Group tiles at rest | Photos (they sit flat) |
| 2 | 0 2 6 at 16% Text | Hovered group tiles, progress panel, message bar | Buttons (edges show them already) |
| 3 | 0 8 24 at 24% Text | Dialogs, busy sign | |

High contrast: **no shadows at all**. Edges do the job.

### 6.4 Gradients

**Only the two colour-polish tints** (2.3): the side bar tint and the glow. *Reason:* a gradient
on a button or bar can look like a pressed or hover state, and makes text contrast vary across
the control, so gradients are kept to two large, quiet areas that are never controls and never
change. No gradient on any button, tile, bar (top bar, selection bar, message bar), dialog,
panel, photo view or full window mode. None in high contrast.

---

## 7. Controls and states

### 7.1 States that apply everywhere

| State | Rule |
|---|---|
| **Normal** | As described per control. |
| **Hovered** | Fill changes (Hover, or Accent hover for primary) and the edge darkens to Text. The pointer becomes a hand over anything clickable. Hover never reveals a control that isn't already visible. |
| **Pressed** | Fill one step darker (Pressed, or Accent pressed). No movement or shrinking. |
| **Focused (keyboard)** | A **3 px Focus ring** (Text colour; white on Ink bars; magenta in high contrast, black on the white bars) drawn **2 px outside** the control's edge, following its corner radius. Shown only when the user moves with the keyboard, never on mouse click. Focus and hover can show together. |
| **Chosen** (one of a set is on) | Chosen fill + 2 px Accent edge + a **tick icon before the words**. Words stay Semibold. |
| **Selected** (photos while selecting) | See 7.6. |
| **Greyed out** | Disabled fill, Disabled edge, Disabled text, words drop to Regular, icons Disabled text colour. No hover, press or hand pointer. **The words are still readable** (4.64:1). In high contrast the edge is dashed. A chosen choice that is greyed out keeps its tick icon but takes the Disabled look. Where the UX gives a reason ("Can't reach this photo right now", "Not available while selecting", "Add a folder first", "Finish editing first"), it sits beside or under the greyed-out control in Muted text, not inside it. |
| **During a scan lock** | Every control in the window takes the greyed-out look at once (side bar, top bar or selection bar, path row, tiles' click response, photo view and Edit buttons, Settings choices, open dialogs' buttons and text boxes, Images left out's buttons). The side bar's left-out entry keeps showing its count, greyed out. A **Veil** (Background at 60%) covers the side bar and the main column. Only the busy sign or progress panel sits above the veil, at full strength. New tiles and photos still appear under the veil as they are found, so the user sees progress. The window's own close button is untouched (it belongs to the system). |

### 7.2 Buttons

All buttons: at least 44 tall (52 larger), 16 left/right padding (20), 2 px edge, radius 6,
Label type, an optional icon 20 px (24) left of the words with 8 between. Words are centred.

| Kind | Normal | Hovered | Pressed | Where |
|---|---|---|---|---|
| **Primary** | Accent fill, Accent edge, white words | Accent hover fill and edge | Accent pressed fill and edge | The single main action of a screen part: **+ Add a folder** (top bar, Folders screen, empty states), **Look for photos in N folders**, **Copy picture / Copy video**, **Save as a copy** (Stretch), the main button in ordinary dialogs (**Make album**, **Rename**, **Add folder** / **Add to the list** (D-16), **Change name** (D-17), **Yes, look through the whole drive** (D-07), **Close Photopher** (D-15), **OK** in D-10/D-13/D-14 and on the first / last notice M-23,
**Play** / **Pause**), and the **safe** button in risky dialogs (see Caution). At most one primary per bar, panel or dialog. |
| **Secondary** | Surface fill, Border edge, Text words | Hover fill, Text edge | Pressed fill, Text edge | Everything else: **Select**, **Search**, Show by choices, **‹ Up to …**, **‹ Back to …**, path parts, **Previous** / **Next**, **Add to album…** (photo view), **Take out of this album**, **Edit**, **Show in full window**, **Leave full window** and the
full-window **Previous** / **Next** (with the over-the-photo treatment, 7.15), **Don't show this
again** (D-14), **Show the explanation again** (Settings), **Rename album**, **Delete album** (album screen), **Go to Folders**, **Change name** and **Stop using this folder** on the Folders screen, **Show** / **It's a photo** / **Not a photo** / **Undo** in Images left out rows, **None of these are photos** on its folder headings, **Show images you said are not photos (5)** / **Hide images you said are not photos**, **Look for new photos** (with the side bar treatment, 7.5), **Cancel** in ordinary dialogs, **Not now**, **Choose a different folder…**. |
| **Caution** | Surface fill, 2 px Error edge, Error words | Error fill, 3 px Error edge, Error words | Error pressed fill, 3 px Error edge, Error words | Only for the action button in the four risky confirmation dialogs, as ux.md §2.2 says (owner decision): **Delete album** (D-04), **Stop using this folder** (D-08), **Leave and lose changes** / **Close and lose changes** (D-11, Stretch), **Change my original** (D-12, Stretch). In these dialogs the safe button (**Cancel** / **Keep editing**) is the **Primary** one. Order stays as in the UX: safe on the left. |
| **On Ink** (selection bar, message bar) | Transparent fill, 2 px white edge, white words | Ink hover fill | Ink hover fill | **Stop selecting**, **+ Add a folder** and **Search** on the selection bar; **Undo**, **See which**, **Show them**, **Check them** on messages. |
| **On Ink, main** | White fill and edge, Ink words | Ink hover fill, white edge and words | same as hovered | **Add to album…** on the selection bar; **OK** on messages. |
| **Big step** (Previous / Next in the photo view) | Secondary, 88 wide (104), as tall as the photo area, chevron icon **above** the word | as Secondary | as Secondary | Photo view, normal layout only. At the first or last photo, greyed out (REQ-BROWSE-06). In the **narrow layout** (7.14) they are ordinary-height Secondary buttons, 128 × 44 (160 × 52), chevron **before** "Previous" and **after** "Next". |
| **Path part** | Secondary with Heading-size words and 12 padding | as Secondary | as Secondary | Every earlier part of the "where am I" path in My photos. A combined chain ("WhatsApp › Sent") is one button, so it reads as one step (REQ-GROUP-11). The **current** part is plain Heading text with no edge: it is not a button. Separators "›" are Muted. |

There are **no text-only links** in the app: everything clickable has an edge (decision V-D02).

Greyed-out, focused and scan-lock states follow 7.1 for every kind. A greyed-out **Primary**
or **Caution** button looks the same as any greyed-out button (it loses its blue or red), so the
eye is not drawn to it. On Ink, a greyed-out button is transparent with an Ink line edge and Ink
disabled words.

### 7.3 Choices ("toggles")

Photopher has no on/off switches: every choice is a set of labelled buttons (UX 3.1, S-07).

| Control | Look |
|---|---|
| **Show by** | "Show by:" in Body Semibold, then the four choices joined in one row (shared edges, only the outer corners rounded). The chosen one: Chosen look (fill, Accent edge, tick icon). While selecting, the same group sits at the right end of the path row. |
| **Settings choices** (Text size, High contrast) | Each choice is a card-button at least 200 wide (at most 280) and 64 tall, Surface fill, 2 px Border edge, radius 8, 12 / 16 padding, side by side, 12 apart, wrapping if needed. The cards hold only the title. Chosen look as above (tick before the title). The **Larger** choice's word is shown in Larger-text Label size (20 / 26) so the user can see what it does. |
| **Welcome rows** (tick a folder) | A full-width row, at least 64 tall, Surface fill, 2 px Border edge, radius 8: tick box on the left, folder name in Tile-name type, its place in Small Muted under it. Ticked row: Chosen fill and Accent edge, tick box filled, place in Text. The whole row is the click target. |
| **Tick box** | 28 × 28 (32), radius 4, Surface fill, 2 px Text edge. Ticked: Accent fill and edge, white tick icon. Focus ring goes around the **whole row** (or photo), not the box. |
| **D-01 album list** | Each album is a full-width Secondary button at least 56 tall, name (Tile name) on the left and "8 photos" (Small) on the right. "Already in this album": greyed out, with a tick icon before "Already in this album". **+ New album…** comes first with a plus icon. |

### 7.4 Text boxes

44 tall (52), Surface fill, 2 px Border edge, radius 6, Body text, 12 left/right padding. Hint
text in Muted. **Focused:** Accent edge plus the focus ring. **Problem** (album name already
used, M-21): Error edge, and the message under the box in Error, Semibold, with the alert icon
(the name in it needs no extra mark, see 4.1). **Greyed out / scan lock:** Disabled look
(dashed edge in high contrast); a half-typed name stays visible in Disabled text.

**The search box** ("Search, for example: cat, beach, birthday cake", AI edition) is **never
narrower than its whole hint**: its width is the hint's width in the font in use, plus 12
padding and 2 edge on each side, plus at least 8 spare, rounded up to a multiple of 8. In Segoe UI
(hint measured at 320.2 Body and 400.3 Larger) that is 320.2 + 24 + 4 + 8 = 356.2, so **360**
(Body), and 400.3 + 24 + 4 + 8 = 436.3, so **440** (Larger). In the Arial fallback it is 368 and
456. The hint is never cut off or shortened, and the box never
shrinks below this width; if a row is too narrow, things wrap instead (7.7). The **Search**
button sits 8 to its right and wraps under the box only if the row is narrower than both
(which can't happen at 1024 wide or more). The same box, with the same hint, is used in the top
bar and in the selection bar.

**Name boxes** (D-02, D-03 album names; D-16, D-17 folder names; D-07 drive name). The box is
the full width of the dialog. Under it, in this order:

- **The place** (D-16, D-17, D-07 only): the folder's full place on the computer, in **Small
  Muted**, 4 below the box, breaking after a "\" where it must.
- **The reason line** (M-21, M-30), 8 below the place (or the box). It is there only when there
  is a reason; when it comes or goes the dialog grows or shrinks **downwards** (its top stays put,
  7.9), so the box never moves under the user's typing. Two looks (decision V-D48):
  - **Plain grey**, for guidance that doesn't mean anything is wrong: "Type a name for this
    folder to carry on." (empty box) and "A name can't be longer than 40 letters." (at 40
    letters): **Body Muted**, no icon, and the box keeps its normal edge (ux.md M-30).
  - **Problem**, when the name can't be used: "You already have a folder called **Photos** in
    Photopher…", the Photopher copies name, and M-21: **Body Semibold in Error** with the alert
    icon, and the box takes the **Error** edge.
  The main button is greyed out exactly when the UX says (empty, already used, copies name), not
  at 40 letters.
- **The other-drive line** (D-16 and D-07, only when another folder in the list has the same
  place on a different drive; ux.md UX-04): "Photopher already looks in a folder at this place
  on another drive: **Holiday snaps**, …" in **Body, Text colour**, no icon and no box, 8 below
  the reason line (or the place when there is no reason line), the folder's name in Semibold
  (decision V-D61). It is information, not a warning: nothing is wrong, so no yellow.
- **The explanation** ("This is only the name Photopher shows…") in **Body Muted**, 12 below; in
  D-07, the last paragraph ("Photopher skips hidden folders…") in **Small**, Text colour, as the
  UX marks it smaller.

**The pale example** in an empty name box ("For example: Holiday photos drive", D-07 for a
drive with no name of its own) is ordinary hint text: **Body, Muted**, not italic. It goes as
soon as the user types. It is kept readable (7.41:1) rather than very pale (trade-off V-T24);
the words "For example:", the grey reason line under the box and the greyed-out main button show
that nothing has been typed yet.

The box opens with its filled-in name selected (the selection uses the computer's own selection
colour), so typing replaces it.

On the selection bar the search box keeps its Surface fill with a white edge (black fill and
black edge in high contrast).

### 7.5 Side bar

- **Side bar tint** fill (2.3; flat black in high contrast), 1 px Edge on its right (2 px white
  in high contrast), 16 / 12 padding.
- **Three parts, top to bottom** (decision V-D47): **My photos**; then the **albums** ("Albums"
  heading, the albums A to Z, **+ New album**, or "No albums yet."), which scroll inside the
  side bar when there are too many; then the **pinned group** at the bottom, always in view
  however long the album list is: **Look for new photos**, 16 gap, **the left-out entry**
  ("12 images left out"), **Folders**, **Settings**, 8 apart, and any small line under them. The
  album part shrinks first; only if the window is too short even for My photos and the pinned
  group does the whole side bar scroll (never at 1024 × 640 or more; checked by `measure.sh`,
  "side bar").
- **Place items** (My photos, albums, the left-out entry, Folders, Settings): full width, at
  least 44 tall, Background fill, **2 px Border on tint** edge, radius 6, Body Semibold words,
  left-aligned, 16 left padding. **+ New album** has a plus icon. (The resting edge is a control
  edge, not Edge, because Edge would vanish on the tint, 1.28:1.) Their words wrap; nothing is
  cut off.
- **Current item** ("filled in", UX 4.2): Chosen fill, 2 px Accent edge, and a 6 px Accent bar
  on its inside left.
- **Look for new photos** (decision V-D45) is an action, not a place, so it looks like a
  **Secondary button**, not like a place item: **Surface (white) fill**, 2 px Border on tint
  edge, radius 6, **Label** type, words **centred**, 8 left and right padding, with the
  **look-again icon** (a circular arrow, section 8) before the words. It is never "current" and
  never filled in: pressing it starts a scan lock over the screen the user is on. Hover,
  pressed and focus as 7.1. Greyed out (Disabled look) during a lock and while editing; with no
  folders at all, greyed out with **"Add a folder first"** in Small Muted directly under it. It
  **stays available while selecting**.
- **The left-out entry** (decision V-D46) is a place item whose label is the count itself, with
  equal-width digits: "12 images left out", "1 image left out". While any images are waiting, a
  **warning triangle** (20 px, Warning edge colour; yellow in high contrast) sits before the
  words: the same "have a look at this" yellow as elsewhere, without changing the item's fill,
  so it still reads as one of the places. "**No images left out**" has no icon. When it is
  current (on Images left out), it takes the Chosen look and keeps its icon. **Greyed out**
  during a scan lock, while selecting and while editing, it takes the Disabled look but **keeps
  its count** in Disabled text (4.64:1, still readable), with the icon in Disabled text colour.
  No hover text.
- Hover / pressed / focus: as 7.1.
- "Albums" heading: Small Semibold, Muted, 16 above it. "No albums yet.": Small, Muted.
- **While selecting:** New album, the left-out entry, Folders and Settings are greyed out, with
  "Not available while selecting" in Small Muted under Settings; **Look for new photos** stays
  as normal. **While editing (Stretch):** every item greyed out, Look for new photos too, with
  "Finish editing first" in Small **Semibold Text** at the bottom.
- **During a scan lock:** every item greyed out under the Veil; the left-out entry's count goes
  on following the images found.

### 7.6 Tiles

**Group tile** (180 wide): Surface fill, 2 px Edge, radius 8, shadow 1, 8 padding; collage
160 × 160 (radius 4, 2 px gaps between the four photos); name in Tile name; count ("124
photos") in Small Muted.

| State | Look |
|---|---|
| Hovered | Edge becomes Text, shadow 2. Hover text (folder's full place) appears after about half a second (7.13). |
| Pressed | Hover fill. |
| Focused | Focus ring around the tile. |
| **Some photos can't be reached** (whole folder unplugged) | Collage at 40% strength; the count line reads "880 photos · **Can't reach**" with "Can't reach" in Small Semibold Text. |
| **Photopher copies** (Stretch) | Normal tile, with a strip under the count: Surface fill, 1 px Border edge, radius 4, 4 / 8 padding, Small Regular Text: "Copies you made by editing". A label, not a button: it has no hover of its own (the whole tile is the button). |
| During a scan lock | Under the Veil; no hover; collages fill in as photos are found. |

Tiles say nothing about left-out images (ux.md 3.2): every group tile has photos, so every tile
has a collage. **Names on tiles:** at the top level, shown by Folder, a tile carries the folder's
name in Photopher ("Holiday snaps"); a combined chain's first part is that name ("Phone backup ›
DCIM › Camera"). The look is the same for every name; names wrap.

**Photo tile** (120 × 120, radius 4, no edge, no shadow: the photo itself is the tile).

| State | Look |
|---|---|
| Normal | The square preview. |
| Preview not ready yet | Disabled fill, nothing else (no spinner: see 9). |
| Hovered | 3 px Border ring, 2 px outside the photo. |
| Focused | 3 px Focus ring, 2 px outside the photo (replaces the hover ring if both). |
| **Can't reach** | Photo at 40% strength (35% in high contrast), made by laying the Background colour over it; the chip in the bottom-left corner (6 px in), a tick box and a selection frame all stay at **full strength**. Chip: "Can't reach" chip colours (2.1), Small Semibold, 2 / 6 padding, radius 4. |
| **Video** (Stretch) | Chip bottom-left: Ink fill, white play icon (14 px) and "Video" in Small Semibold. |
| **While selecting, not selected** | A tick box in the top-right corner (6 px in from the edges), empty. Click anywhere on the photo toggles it. |
| **Selected** | A **4 px Selection frame** drawn inside the photo's edge, with a 2 px white line inside it (so the frame shows on dark photos), and the tick box filled with Selection colour, white tick, white edge. |
| During a scan lock | Under the Veil; selection frames and ticks stay visible. |

### 7.7 Top bar, path row and headings

- **Top bar:** Surface fill, 1 px Edge below, 10 / 16 padding, items 12 apart, at least 64 tall.
  Order and contents as UX 3.1. **+ Add a folder** is Primary with a plus icon; **Select** and
  **Search** are Secondary.
- **How the top bar wraps** (any text size, any width): it has two groups. **Show by** (label
  and its four choices) is the first group and always stays together at the left of the first
  row. **Search box + Search, Select, + Add a folder** form the second group, always
  right-aligned. If the second group doesn't fit beside Show by, **the whole group moves to the
  next row**, still right-aligned. If it still doesn't fit there, it wraps inside itself, the
  **last items going down first** (+ Add a folder, then Select); the search box and its Search
  button are never split and never shrunk. Without the search box (no AI) the same rule
  applies. In practice, with the search box: one row from about 1470 wide (normal text); two
  rows at 1024 to 1440; with Larger text, two rows at 1440 and three at 1024.
- **Path row:** on Background, 12 / 16 padding. **‹ Up to …** or **‹ Back to …** (Secondary
  with chevron icon), then the path in Heading type (7.2 Path part). Under it, the full place on
  the computer in Small Muted. The row wraps; the place always gets its own line.
- **Photo view path:** "My photos › 2019 › December" is **plain Heading text, not buttons**
  (no edges, separators Muted like elsewhere); the way out is **‹ Back to …**. "photo 2 of 212"
  follows it, 12 apart, in Body Muted, and wraps onto the next line if needed.
- **Section heading** ("Photos in this folder", "Date not known"): Heading type, 24 above, 8
  below. The one-line reason under loose-photo headings ("These photos don't have the date they
  were taken saved in them.") is Body Muted, directly under the heading.
- **Screen heading** ("Settings", "Folders", "Album: Holiday", "Photos of "cat""): Title type,
  24 from the top of the content area; on the album screen, "24 photos" in Body Muted beside it.

### 7.8 Selection bar

Replaces the top bar while selecting (UX 3.3). **Ink fill**, edge to edge, 12 / 16 padding,
items 12 apart.

- "**Selecting photos**" in Heading, white, followed by the count "**12 photos selected**" in
  Heading inside a **white chip** (radius 6, 4 / 12 padding, Ink words; in high contrast a black
  chip with white words). These two always stay together at the left of the first row.
  *Reason:* the count is what the user checks most; the chip makes it the brightest thing on
  the bar.
- Then, right-aligned as one group: the search box (AI edition, same size and hint as 7.4) with
  **Search**, **Add to album…** (On Ink, main), **Stop selecting** and **+ Add a folder** (On
  Ink). The group wraps exactly as the top bar's second group (7.7).
- The helper line, always on its own last row, in Small, Ink muted.
- **Add to album…** with 0 selected: On Ink greyed out (transparent, Ink line edge, Ink disabled
  words).
- **During a scan lock:** the bar stays Ink (so the mode is still obvious) and the count chip
  stays white; every button on it takes the On Ink greyed-out look, the search box the
  greyed-out look, and the Veil covers it.

### 7.9 Dialogs

- **Scrim** over the whole window. Dialog: Surface fill, radius 12, shadow 3 (high contrast: no
  shadow, 3 px white edge), 24 padding, 560 wide (680 larger).
- Title in Title type, 12 below it; text in Body; a reassurance sentence that the UX marks bold
  ("Nothing on your computer will be moved, changed or deleted.") in Body Semibold. Names in the
  text in Semibold (4.1).
- **Yellow boxes** (D-08: "37 of its photos are in your albums…" and "Photopher will also
  forget…") are **notes** (7.10) without a button, each with its own warning icon, the full width
  of the dialog. When both show, they are two separate boxes, **8 apart**, in the UX's order,
  with 12 above the first and below the last (decision V-D51): two boxes say "two different
  things you lose", which one merged box would blur.
- **Places in dialogs** (D-07, D-13, D-16, D-17) are Small Muted text (7.4); a folder the user
  chose is always called by its name in Photopher, in Semibold.
- Buttons: right-aligned row, 24 above, 12 apart, safe button first (left) as the UX says.
- **Where a dialog sits** (decision V-D49): centred in the window when it opens; after that its
  **top stays where it is** while it is open. If its content grows or shrinks (a reason line
  under a name box comes or goes; D-08's boxes come or go after a lock), only its bottom edge
  moves, so nothing the user is looking at or typing in jumps. Checked by `measure.sh`, "name
  box".
- **Long dialogs** (decision V-D50): at most 90% of the window's height. If the content is
  taller, the **title stays at the top and the button row at the bottom**, and only the text
  between them scrolls (with the always-visible scroll bar, 7.13), so the buttons are always in
  view. Checked at 1024 × 640 in both text sizes by `measure.sh`, "dialog buttons".
- **Ordinary dialogs** (D-01, D-02, D-03, D-07, D-10, D-13, D-15, D-16, D-17): main button
  Primary, others Secondary. **D-15 "Photopher has to close"** has one button, **Close
  Photopher**, Primary; no icon, no red (it asks nothing risky of the user, and the words
  reassure). It is drawn **above everything**, including a scan lock's busy sign and progress
  panel, a frozen dialog and full window mode (where its scrim lies over the Stage); it is never
  frozen (decision V-D56).
- **Risky dialogs** (D-04, D-08, D-11, D-12): the safe button is **Primary** and the action
  button is **Caution** (7.2). This is how the owner's decision in ux.md §2.2 ("the safe choice
  is emphasised and the action is a caution") looks.
- **D-10 skipped items:** each item is a block with a 1 px Edge line under it: name in Body
  Semibold, place in Small Muted, reason in Body.
- **Frozen during a scan lock** (UX 3.4): the dialog stays exactly where it is. Behind it, the
  screen takes the scan-lock look (7.1): every control greyed out and the **Veil** over the side
  bar and main column, with the scrim on top as before. A band across the dialog's top, **Ink
  fill**, edge to edge inside the dialog's rounded top, 12 / 24 padding, holds a small 22 px
  spinner (3 px ring in Ink line, white arc) and "Please wait: Photopher is checking a folder.
  You can carry on in a moment." in Body, white. Every button and text box in it takes the
  greyed-out look; what the user typed or marked stays visible.
- **Order from the bottom during a lock with a dialog open:** the screen, the Veil, the scrim,
  the frozen dialog, and the **progress panel on top**. The progress bar must always be visible
  (REQ-NFR-USE-06), so on a short window (or with Larger text) the panel may cover the top of the
  dialog, including its band, until the lock ends (trade-off V-T16). The busy sign is drawn
  above the dialog in the same way.
- **D-11 during a lock** (Stretch): looks like any risky dialog, not frozen; it is above the
  progress panel.

### 7.10 Notes, banners and message bars

| Control | Look |
|---|---|
| **Yellow box** (in D-08 only: the albums box and the forgetting box) | Warning fill, 1 px Warning edge with a 6 px left bar, radius 6, 12 / 16 padding, warning icon in Warning edge colour, text in Body (the first clause Semibold as in the UX). No button. Full width of the dialog. Two boxes: 8 apart (7.9). |
| **Grey note** ("Some items were skipped the last time Photopher checked your folders.", **See which**, on the Folders screen) | Same shape, Surface fill, Border edge and left bar, info icon in Text. |
| **Banner** (M-08, "can't be reached") | Same shape, Error fill, Error edge and left bar, alert icon 24 px in Error, first sentence Semibold, **Go to Folders** Secondary on the right (not on the Folders screen itself, where the banner adds "If you no longer have it, you can stop using it below." and has no button). At the top of My photos (above the path row) and of the Folders screen. Several folders: one line each, in the same banner. The first sentence names the folder by its name in Photopher, all Semibold ("**Holiday snaps can't be reached right now.**"). |
| **Message bar** (M-01 to M-32 except M-04, M-08 to M-10, M-21, M-23, M-24 and M-30) | **Ink fill**, radius 8, shadow 2, 16 from the content area's left, right and bottom edges (it never covers the side bar). Each message is a row: text in Body white (names in Semibold, see V-D12), buttons on the right (On Ink; **OK** is On Ink main). Rows are at least 68 tall with 12 / 16 padding. **Stacked notices** (UX 3.5) are rows in one bar, divided by a 1 px **Ink line** (`#747E8A`), in the UX's fixed order, the action message last. The content area gets extra space at its bottom equal to the bar's height, so the last row of photos can always be seen above it. In the photo view the bar never covers a button: see 7.14, "The message bar in the photo view". High contrast: white bar, black words, black dividers, 3 px white edge with a 3 px black outline. |
| Row status in Images left out (M-04) | See 7.16. |
| M-21, M-30 (reason under a name box) | See 7.4. |
| Problems in Photopher itself (M-25 to M-29) | Ordinary notices in the message bar, exactly like the others: no icon, no red. The disk's name ("**C:**") and file names are Semibold like any name (4.1). They are first in the stack (ux.md 3.5). |
| M-09 / M-10 / "Loading…" (in place of the photo) | A box in the photo area, up to 560 wide, Surface fill, 2 px **dashed** Border edge, radius 8, 32 padding, centred text: first sentence in Heading, the rest in Body. "Loading…" is Body Muted only. |

### 7.11 Busy sign and progress panel

- **Busy sign** (first second of any lock): a card centred in the content area (not the whole
  window), Surface fill, 2 px Edge, radius 12, shadow 3, 20 / 32 padding. Inside: a 40 px
  spinner (5 px ring in Edge colour with a quarter-turn arc in Accent) and "**Please wait**" in
  Heading under it. Sits above the Veil.
- **Progress panel** (after about a second): replaces the busy sign, fixed at the top of the
  main column (above the top bar or selection bar, which stay greyed out under the Veil), 16
  from the top, left and right, Surface fill, **2 px Accent edge**, radius 8, shadow 2, 16 / 20
  padding. Above the Veil (and above a frozen dialog, 7.9). Its lines, top to bottom, follow the
  UX's section 6 table, in one of two layouts:

  | Line | **First scan** | **Every other lock** (startup check, folder added, looking for new photos, folder can be reached again, edit saved) |
  |---|---|---|
  | 1 | Heading: "Please wait: Photopher is looking for your photos." | Heading: the lock's heading, e.g. "Please wait: Photopher is looking for photos in Holidays." |
  | 2 | Body: "Finding photos and making small previews of them." (AI edition: "…, making small previews and working out what is in them.") | Body: the lock's second line from ux.md section 6, e.g. "You can look around once this is finished." or "Checking your folders for photos that were added, changed or deleted. You can look around once this is finished." |
  | 3 | The progress bar, 12 above and 8 below | The progress bar, 12 above and 8 below |
  | 4 | "**1,250 of about 8,000**" in Body Semibold, then " · You can look around once this is finished." in Body, on the same line (wrapping if needed) | "**3,214 of about 8,000**" in Body Semibold, alone |

  The **progress bar**: 24 tall (28 larger), full width of the panel, Surface track, 2 px Border
  edge, radius 4, Accent fill growing from the left, no stripes. The count uses equal-width
  digits. The heading is all Semibold, so a folder name in it ("Holidays") needs no extra mark.
- High contrast: black panel, cyan edge and bar fill, white track edge, white words.
- The panel never has a close or cancel button (UX gives none).
- **Behind the panel**, tiles and photos appear and fill in as they are found, with no animation;
  a tile still filling in shows its count as "230 photos so far" (the usual Small Muted count
  text) and Disabled fill in its collage cells that have no preview yet. Mockup:
  `mockups/my-photos-locked.html`.

### 7.12 Screens not mocked up here

Use the same parts:

- **Welcome (S-01):** the whole window has the **Glow** (2.3); a centred column 720 wide, 48
  from the top, with no card behind it; control edges in Border on tint. Title in
  Display; the reassurance line in Body Semibold; "Where are your photos?" in Title; Welcome
  rows (7.3), 8 apart; **Choose a different folder…** Secondary; then **Look for photos in 2
  folders** Primary at 56 tall (64 larger) with **Not now** Secondary beside it.
- **Welcome after Photopher had to start again (M-33):** the **start-again box** sits at the top
  of the column, 24 above "Welcome to Photopher" (decision V-D59): **Surface (white) fill, 2 px
  Accent edge with a 6 px Accent left bar**, radius 6, 16 / 20 padding, the info circle icon
  (24 px, Accent) at its top left, "**Photopher had to start again.**" in Heading, then the rest
  in Body, Text colour, 4 below. No button, no shadow. White on the glow and the blue edge make
  it the first thing seen; blue, the app's own colour, not yellow or red, because it reassures
  ("Your photos on your computer are safe") rather than warns. High contrast: black fill, 2 px
  cyan edge and 6 px cyan bar, cyan icon. Sample: `components.html`, section 15.
- **Album (S-04):** Title heading with "24 photos" Muted; **Select**, **Rename album**, **Delete
  album** all Secondary in the top bar area (Delete album is Secondary here; only the dialog's
  button is Caution, because pressing it here only opens a question).
- **Folders (S-06):** page 24 padding, max 980 wide. Title; the two intro lines in Body, 8
  apart (the second names **Look for new photos** in Semibold); **+ Add a folder** Primary; the
  banner M-08 if a folder can't be reached (7.10). Each folder is a row card (Surface, 2 px
  Edge, radius 8, 12 / 16 padding): its name in Photopher in Heading, place in Small Muted,
  status in Body ("0 photos" looks like any count). When two folders in the list have the same
  place on different drives, each place line adds " · on the drive Foo" in the same Small Muted
  text, the drive's name Regular like the rest of the place (it is part of the place, not a name
  in Photopher; decision V-D61). **The online-only line (M-34)**, "Some or all of its photos are
  kept only online, so Photopher can't show them.", is one more line under the status, 4 below,
  in **Body Muted**, with no icon, edge or fill (decision V-D60): it is a plain fact, not a
  warning (ux.md S-06). For a folder that is itself kept only online (ux.md UX-04), the row has
  no status line, so the M-34 line sits directly under the place, 4 below, with the same look. Each row's buttons, **Change name** then **Stop using this folder**, are both
  Secondary, 12 apart, on the right (they wrap under the text as a pair if needed). A row that
  can't be reached gets a 6 px Error left bar and "**Can't be reached right now.**" in Semibold.
  **Photopher copies** (Stretch) has no button; "Always included." in Muted.
  The "Some items were skipped…" line is a grey note (7.10) with **See which**. Mockup:
  `mockups/dialog-stop-using.html#none`; samples of the online-only line and drive names:
  `components.html`, section 9.
- **Settings (S-07):** page as Folders, max 860 wide. Each section, 24 apart: the section name
  in Heading; then its explanation in Body Muted, 4 below ("Makes text and buttons stand out
  more clearly."); then, **under Text size and under High
  contrast only, and only where the computer has that setting** (UX-23), the line "This starts
  the same as your computer's own setting. If you change it here, Photopher keeps your choice."
  in **Body Muted**, 4 below what is above it (Text size has no explanation, so there it sits
  directly under the heading); then the choice cards (7.3), 12 below. Where the computer has no
  such setting, the line is left out and nothing is drawn in its place (decision V-D17).
  "About Photopher" is plain Body. During a scan lock every choice is greyed out (the chosen
  one keeps its tick). When the computer's setting changes while Settings is open, the chosen
  card simply changes, with no animation (section 9).
- **Settings, Full window section** (REQ-SETTINGS-04, UX-30): like the other sections, "Full
  window" in Heading, then one line in Body Muted, 4 below: normally "Photopher shows a short
  explanation each time you use full window." with nothing under it. After the user chose
  **Don't show this again**: "You chose not to see the explanation when you use full window."
  and, 12 below, **Show the explanation again** as a Secondary button (not a choice card: it is
  a one-off action, not a setting with options). Pressing it replaces the button, in the same
  frame, with the line "Done. The explanation will be shown the next time you use full
  window." in Body Muted (no tick, no message bar, no animation). During a scan lock the button
  takes the greyed-out look like everything else.
- **Images left out (S-12):** see 7.16.
- **Search results (S-08, Stretch):** as an album: Title heading, count in Muted, photo grid.
  "No photos found…" is an empty state.
- **Edit (S-09, Stretch):** bar with **‹ Back to photo** and "Editing IMG_1234.JPG" in Heading
  (all Semibold, so the file name needs no extra mark); a tools row of Secondary buttons with
  icons (turn-left and turn-right arrows, crop); **Save as a copy** Primary and **Change the
  original…** Secondary on the right. The "Your original photo is not changed…" line in Body.
  **Crop frame:** 2 px white line with a 1 px Ink line outside it, four 20 × 20 corner handles
  (white fill, 2 px Ink edge; cyan fill and black edge in high contrast), the area outside the
  crop dimmed with black at 50%. **Use this crop** Primary, **Cancel crop** Secondary.
- **Video player (S-03, Stretch):** **Play** / **Pause** as a Primary button with the play icon,
  centred under the video. In full window mode, see 7.15.
- **Empty states (UX-28):** a block centred in the content area, max 560 wide, 48 from the top,
  filled with the **Glow** (2.3), radius 12, 32 / 40 padding, no edge (high contrast: black with
  a 2 px white edge): heading in Title, text in Body, then the button 24 below (Primary for
  **+ Add a folder** / **+ Add another folder**, Secondary otherwise, with a Border on tint
  edge). The side bar's "No albums yet." is Small Muted on the side bar tint. Sample:
  `components.html`, section 15. On **Images left out** with nothing waiting, the block holds only
  its text (the screen's own Title heading is above it) and sits 16 under that heading, left-aligned
  with it rather than centred (decision V-D58); the Stretch button follows 24 below.

### 7.13 Hover text, scroll bars

- **Hover text** (folder's full place, REQ-GROUP-13): Ink fill, white Small text, radius 4,
  4 / 8 padding, shown about half a second after the pointer stops, 8 below the pointer, no
  fade. Never holds anything that isn't also on screen elsewhere (UX T-06).
- **Scroll bars:** always visible while an area can scroll, 12 wide (14 larger), track
  Background, thumb Border colour with radius 6 (the thumb meets 3:1 on its track, 3.56:1);
  thumb Text colour on hover. High contrast: track black, thumb white. No arrows at the ends,
  no fading out, no overlay scroll bars that appear only on hover.

### 7.14 Photo view: normal and narrow layouts

The photo view has two arrangements of the **same parts** (ux.md S-03, UX-08 "Narrow window",
`06-photo-view.html#narrow`). Every button, word, greyed-out rule and variation is the same in
both; only where things sit changes. The path row (7.7) is the same in both and **never
scrolls**; only the area under it scrolls. Mockup: `mockups/photo-view.html` (it picks the
layout from the window width with the rule below; `?narrow` forces the narrow one).

**Switch rule** (decision V-D22). ux.md asks for the narrow layout "when the photo would
otherwise be narrower than about half the content area". Made exact:

- In the normal layout the **photo area** (the space between Previous and Next) is the content
  width minus the page padding (16 + 16), Previous and Next with their gaps (2 × (88 + 12)) and
  the details panel with its gap (280 + 12): **content − 524**. With Larger text:
  2 × (104 + 12) and 320 + 12, so **content − 596**.
- The narrow layout is used when that photo area would be **less than half the content width**:
  a content area **narrower than 1048** (Larger text: **narrower than 1192**). With the side bar
  (232, or 272 with Larger text) that is a window **narrower than 1280** (Larger text:
  **narrower than 1464**). At exactly 1048 (1192) the normal layout is used.
- The content width is measured **without** any scroll bar, so a scroll bar appearing or going
  can never flip the layout. The rule uses widths only, never the photo's shape, so the layout
  never changes from one photo to the next.
- The switch happens at once while the window is being resized, and when Larger text is turned
  on or off; no animation, no message. After a switch the scrolling area is at the top.
- Like every size in this guide, these are in the same pixels as the rest of the layout, so
  display scaling moves them with everything else.

What the rule gives (measured by `checks/measure.sh`; a 3:2 landscape photo; no message
showing; "photo" is the photo itself, inside its area):

| Window | Normal text | Larger text |
|---|---|---|
| 1024 × 640 | narrow: photo 563 × 375 | narrow: photo 461 × 307 |
| 1024 × 700 | narrow: photo **653 × 435** (the normal layout would give 268 wide) | narrow: photo **551 × 367** (normal layout: 156 wide) |
| 1279 × 800 | narrow: photo 803 × 535 | narrow: photo 758 × 505 |
| 1280 × 800 | normal: photo 524 × 349 | narrow: photo 758 × 505 |
| 1366 × 768 | normal: photo 610 × 407 | narrow: photo 710 × 473 |
| 1440 × 900 | normal: photo 684 × 456 | narrow: photo 908 × 605 |
| 1920 × 1080 | normal: photo 1164 × 776 | normal: photo 1052 × 701 |

In every one of these, in both layouts and both text sizes, the **button row and its reason
line are fully in view** when the view opens and while a one- or two-row message shows, and the
photo area, Previous and Next have exactly the same size and place for an ordinary, an
unreachable and a damaged photo (owner decisions, ux.md UX-08; both checked by `measure.sh`).

**Accepted jump at the switch** (owner decision, trade-off V-T19). Widening a window past the
switch point gives a *smaller* photo for a moment, because the normal layout puts Previous, Next
and the details panel beside the photo: 1279 × 800 gives 803 × 535 (narrow), 1280 × 800 gives
524 × 349 (normal). The rule stays as it is.

**Keeping the button row in view** (owner decision, ux.md UX-08; decision V-D28). In both
layouts the photo area's height gives way so that, under the path row, there is always room for:
12 above the photo area, the photo area, 12, **the button row at its real height** (one row of
44, or 52 with Larger text; more if its buttons wrap, for example with **Take out of this
album** in a narrow window), 8, **the reason line** (one Body line, always kept, V-D30), 12,
**the message bar's room** and 16 below it. The message bar's room is one bar row (68, or 76 with
Larger text) and is kept whether or not a message is showing, so nothing moves when one appears.
If the bar is taller than one row (two notices stacked, or text that wraps), the room grows to
the bar's real height while it shows, and the photo area shrinks by the difference at that
moment: this is the only time the photo area changes size (trade-off V-T17). The photo area is
never less than 160 tall; down to the smallest window this guide is designed for (1024 × 640,
Larger text, two stacked messages: photo area 222 tall) that floor is never reached.

**Nothing in the photo view changes size from photo to photo.** The button row's buttons depend
only on how the view was opened (from an album or not) and on whether it is a video, never on
the photo. The reason ("Can't reach this photo right now") goes on the reason line, which is kept
whether or not there is a reason, so an unreachable or damaged photo doesn't move anything
(V-D30). The path row's height is worked out for the longest count in the sequence ("photo 212
of 212"), so a longer "photo N of M" never makes it wrap differently from one photo to the next.

**Where the photo sits** (decision V-D31). In both layouts the photo is fitted inside its area,
keeping its shape, **centred across** the area and **at its bottom edge**, with no edge, rounding
or shadow; the Background shows around it. So the button row is always directly under the photo
(12 below it), whatever the photo's shape, and the area itself, with Previous and Next, never
moves. The message box (can't reach, damaged, "Loading…", 7.10) sits the same way, at the bottom
of the area.

**Show in full window** (ux.md UX-08, UX-29; decision V-D32). The last button in the row, in
every variant (ordinary, from an album, can't reach, damaged, video) and in both layouts. It is
an ordinary **Secondary** button with no icon, set **24** from the button before it where the
others are 12 apart, because it changes the view rather than acting on the photo. It is never
greyed out for an unreachable or damaged photo (the full window shows the same message box);
it is greyed out only during a scan lock, like everything else. If the row wraps, it wraps as
a unit and starts the new line at the row's left edge; the reason line stays under the whole
row, 8 below its last line. The extra button doesn't change any photo size in the table above:
in the ordinary, unreachable, damaged and video rows it still fits on one line down to 1024
wide. The album row (with **Take out of this album**) wraps to two lines at some widths
(measured: normal text at 1024 and at 1280 to 1366; Larger text at 1024 to 1100 and at 1464);
the photo height already allows for the row's real height, so the buttons stay in view.

**Normal layout.** Under the path row, 12 / 16 / 0 padding: **Previous** (big step, 7.2) |
photo area | **Next** | details panel (280 / 320 wide, top-aligned), all 12 apart. The photo area
takes all the height left by the rule above. The button row sits 12 under the photo area,
starting at its left edge, 12 between buttons, wrapping if needed; then the reason line; then
the message bar's room. If the window is too short for a 160-tall photo area, the area under the
path row scrolls.

**Narrow layout:**

| Part | Look |
|---|---|
| **Path row** | As 7.7, with 12 padding below it and a **1 px Edge line** along its bottom (2 px white in high contrast), which shows where the scrolling area starts (decision V-D26). |
| **Scrolling area** | Background fill; 12 padding at the top, 16 left and right, 16 at the bottom (below the lowest part). The scroll bar's space (12, or 14 with Larger text) is **always kept** at its right edge, even when nothing scrolls, so the photo's width never changes. |
| **Photo area** | Directly under the path row (12 below its line). **Width:** the content width − 32 − the scroll bar's space. **Height:** everything "Keeping the button row in view" leaves, so the whole photo, the button row and the reason line are in view when the view opens (decision V-D23). Background fill. The photo sits in it as "Where the photo sits" says. The area is the **same size for every photo**, so nothing under it moves while stepping through. The message box, a video and its **Play / Pause** button sit inside it exactly as in the normal layout. |
| **Button row** | 12 under the photo area, left-aligned, the same buttons and order as the normal layout (**Copy picture** / **Copy video** Primary, **Add to album…**, **Take out of this album** when opened from an album, **Edit**, then **Show in full window** 24 apart), 12 apart, wrapping if needed. Then the **reason line**, 8 below: "Can't reach this photo right now." in Body Muted when there is a reason, empty but still kept when there isn't (V-D30). |
| **Step row** | 16 under the reason line (this is the only part that may need scrolling to): **‹ Previous**, the details panel, **Next ›**, left to right. Previous and Next are ordinary-height Secondary buttons, **128 × 44** (Larger text **160 × 52**), both the same width (decision V-D24), at the two ends, **aligned to the top of the row**, so a details panel that is taller for one photo than another never moves them. Chevron icon before "Previous" and after "Next", pointing the way each goes (V-D27). Greyed out at the first or last photo, as usual. |
| **Details panel** | Fills the space between Previous and Next, 12 from each. Same card as the normal layout (Surface, 2 px Edge, radius 8, 16 padding, field names in Small Semibold Muted, values in Body). Fields go in **two columns** when each column can be at least **240** wide (**300** with Larger text), otherwise one; 16 between columns, 12 between fields; order Date taken, Folder, Camera, File name, filling each row left to right (decision V-D25). A long place on the computer breaks after a "\" where it can, and anywhere only if one part is longer than the line. |

**Scrolling (narrow layout).** Everything under the path row scrolls together: photo area,
button row and step row.

- The scroll bar is the ordinary one (7.13): 12 wide (14 Larger), at the right edge of the
  scrolling area, running from the path row's line to the bottom of the area. It is shown
  whenever the parts are taller than the area, which is the sign that there is more below.
- No shadows, fades or "more below" hints at the edges (they would look like part of the
  photo), and nothing else is pinned.
- The photo view opens scrolled to the top, with the photo and its button row in view; only the
  Previous / details / Next row may be below. **Previous** and **Next** (buttons, arrow keys or
  the mouse's back button) keep the scroll position, so the button the user clicked stays under
  the pointer.
- The mouse wheel, touchpad and scroll bar move the area by the computer's usual step, with no
  smoothing or animation added (section 9). When the keyboard focus moves to a button that is
  out of view, the area jumps (instantly) just far enough to show it with its whole focus ring
  and 8 to spare.

**The message bar in the photo view.** The bar looks as 7.10 says and is in the same place. It
never covers a button:

- **Normal layout:** its room is always kept under the button row (see above).
- **Narrow layout:** while a message shows, the scrolling area **ends 12 above the bar**, so no
  part ever sits behind it. Because the photo already left room for the bar, the button row's
  bottom is exactly at the scrolling area's new bottom: the buttons stay fully in view and
  nothing moves. Only the step row (Previous / details / Next) is then below, reached by
  scrolling.
- A bar taller than one row: see "Keeping the button row in view".

**Every other state** (greyed out, focus, scan lock under the veil, high contrast, Larger text)
looks exactly as in sections 3 and 7.1 to 7.13.

### 7.15 Full window mode (S-11)

Full window mode (ux.md S-11, UX-29) shows one photo as large as the **app's window** allows,
with nothing else but **Leave full window**, and Previous / Next when the pointer is near an
edge. The window keeps its own frame; the computer's taskbar stays. Mockup:
`mockups/full-window.html` (states, plus `?hc` and `?large`); component samples in
`components.html`, section 16.

**The background (Stage).** The whole of the app's window is **Stage `#16191D`**, a near-black
with a hint of blue (black `#000000` in high contrast). *Reason (V-D33):* a photo is judged
best on a dark, plain surround; the light Background would glare around a dark photo and make a
pale one look washed out; near-black rather than pure black avoids the photo looking cut out of
a hole. This is the one dark screen in the app, and it is only ever entered on purpose.

**The photo.** The whole photo, the right way up, as large as the window allows while keeping
its shape, centred both ways, **edge to edge with no margin**: it touches the window's edge on
two sides and has Stage on the other two. No rounding, edge or shadow. Controls sit over it.
The photo never moves or resizes except when the window does, or when stepping to another
photo (which replaces it at once, with no animation).

**Leave full window** (always visible). A Secondary button with the words "Leave full window"
and no icon, **16 from the top and right** of the window. Over the photo it has a white
Surface fill, a 2 px **Text** edge (not Border) and **shadow 2**: the white fill stands out on
a dark photo or the Stage, the near-black edge stands out on a white photo, and the shadow lifts
it off a busy one (V-D34). Hover: Hover fill, Text edge. Pressed: Pressed fill. Focused (only if it
ever takes keyboard focus, for example from a screen reader; Tab does nothing in this mode, as
UX-29 says): a **3 px white ring 2 px outside, with a 2 px Text halo outside the ring**, so focus
shows on both dark and light photos. It is the top of everything on the screen: nothing (explanation,
notice, panel, busy sign) ever covers it. During a scan lock it takes the greyed-out look
(Disabled fill, Disabled edge, Disabled words) but **keeps its shadow**, so it stays visible
on a light photo. High contrast: black fill, 2 px white edge, white words, with a 2 px black
outline outside the edge; hover cyan edge and words; focus magenta ring with a black halo;
greyed out: dashed `#A6A6A6` edge and words.

**Edge strips and Previous / Next.** The left and right **edge strips** are **120** wide
(**136** with Larger text) and run from **76** below the top of the window (84 Larger) to the
bottom, so a strip never overlaps Leave full window. They are invisible: no tint, line or
arrow is drawn for them. When the pointer enters a strip, the control for **that side only**
slides in:

- **Previous** / **Next** look like the photo view's big step buttons (7.2): **88 × 160**
  (104 × 184 Larger), chevron above the word, but with the full-window treatment above (white
  fill, 2 px Text edge, shadow 2). Vertically centred in the window; **16 from the window's
  edge** when in.
- **Slide in:** from just outside the window's edge to its place, **200 ms, easing out**
  (fast start, gentle stop; for example a cubic curve 0, 0, 0.2, 1). **Slide out:** back past
  the edge, **150 ms, easing in** (0.4, 0, 1, 1), starting **300 ms** after the pointer leaves
  the strip (and the control itself), so a pointer that wobbles across the strip's inner edge
  doesn't make it flicker. A control already moving reverses from where it is. The control is
  clickable from the moment it starts to move in. Only position moves: no fade, scale or bounce.
- **Keyboard:** nothing but the pointer brings Previous / Next in. Tab does not move to them
  (UX-29: in full window mode the arrow keys step and Esc leaves; other keys do nothing), so
  they have no focused look here.
- **Greyed out at the ends:** at the first photo Previous, at the last Next, still slides in
  when the pointer is near, with the greyed-out look (Disabled fill and edge, Disabled words,
  Regular weight; dashed in high contrast) **and its shadow**. It does nothing when clicked and
  shows no notice (UX-29). With only one photo, both are greyed out.
- High contrast: as Leave full window.
- If the computer is set to show fewer animations, they appear and go **at once** (no slide), with
  the same 300 ms wait before going.

**The explanation (D-14).** A dialog-shaped box in the middle of the window, **over the photo
with no scrim** (the photo stays at full strength, and nothing is blocked: Leave full window
still works): Surface fill, 2 px Border edge (so its edge shows on a white photo), radius 12,
shadow 3, 24 padding, 560 wide (680 Larger), never wider than the window less both edge strips,
so it never covers Previous / Next. Title "Full window" in Title, 12 below; text in Body; the two
bullets as a list with 24 indent and 8 between, their opening words Semibold (as the UX bolds
them); buttons right-aligned 24 below, 12 apart: **Don't show this again** Secondary, then **OK**
Primary (V-D35). If the window is too short, the box's text scrolls inside it; it never covers
the top 76. High contrast: black, 3 px white edge, no shadow. **During a scan lock** it freezes
exactly like a frozen dialog (7.9): the Ink "Please wait…" band across its top, both buttons
greyed out; the progress panel is drawn above it, so on a short window or with Larger text it
can cover the box's top and band until the lock ends, exactly as for any frozen dialog (V-T16,
V-U02).

**The first / last notice (M-23).** A small card **centred near the bottom**, 24 above the
window's bottom edge: Surface fill, **2 px Text edge**, radius 8, shadow 2, 12 / 16 padding,
up to 560 wide; the words ("This is the first photo." / "This is the last photo." / "This is
the only photo here.") in Body, then **OK** Primary 16 to their right (wrapping under them only
if needed). Text edge rather than Border so it stands out on a white photo. No icon (it is
information, not a warning), no timer, no animation: it appears and goes at once (V-D36). With a
video, it sits 16 above the Play / Pause button. High contrast: black card, 3 px white edge with
a 3 px black outline (as the message bar), white words, white Primary.

**In place of the photo (M-09, M-10).** The photo view's message box (7.10) in the middle of the
window: Surface fill, 2 px dashed Border edge, radius 8, 32 padding, up to 560 wide (never
wider than the window less both strips), the first sentence in Heading and the rest in Body.
The wording is the full-window one from ux.md (for example "This photo can't be reached right
now." / "It is in **D:\Photos**, which isn't connected. Plug the drive back in to see it."). Leave
full window and the edge controls work as usual.

**Loading (UX-29).** While the photo is still being read, the same box as the photo view's
"Loading…" (7.10): Surface fill, 2 px dashed Border edge, radius 8, 32 padding, "Loading…" in
Body Muted, centred in the window (no spinner, V-T07). High contrast: black with a dashed white
edge, `#D9D9D9` words. Leave full window and the edge controls work as usual.

**Video (Stretch).** One **Play** / **Pause** button, **Primary** with the play (or pause) icon,
centred, 24 above the window's bottom edge, over the video, with a **2 px white ring** outside
its edge and shadow 2 so the blue shows on a dark video. It is always shown (not on hover), and
greys out during a lock like every other control (ux.md 3.4; allowed on screen by
REQ-BROWSE-10).

**During a scan lock** (ux.md UX-29; REQ-BROWSE-10):

- The **Veil** for this screen is **Stage at 60%** over the photo (black at 60% in high
  contrast), so the photo dims but stays recognisable, as content does under the Veil elsewhere.
- The **busy sign** (7.11) sits centred in the window, above the Veil; after about a second the
  **progress panel** replaces it at the **top left**: 16 from the top and left, up to 720 wide,
  always ending at least 16 short of Leave full window, which it never covers. Same look and
  lines as 7.11 (Surface, 2 px Accent edge, radius 8, shadow 2).
- **Leave full window** stays visible on top, greyed out (above). Previous / Next don't slide in
  (if one was in, it slides out). The arrow keys and the strips do nothing.
- An open explanation freezes (above); a first / last notice goes away at once.

**What is not shown here:** the side bar, top bar, path row, details panel, the photo view's
buttons, the **message bar** (notices wait until the user leaves, ux.md §3.5), hover text, and
any scroll bar.

**Larger text.** Leave full window, the edge controls, the explanation, the notice and the
progress panel take their Larger sizes (5.2); the edge strips widen to 136 and start 84 down.
The photo is not enlarged or shrunk by text size.

### 7.16 Images left out (S-12)

The one review screen for left-out images (ux.md S-12, UX-10, UX-11). Mockup:
`mockups/images-left-out.html` (variants, `?narrow`, `?hc`, `?large`); samples in
`components.html`, section 17.

**Page.** Content area, Background, 24 padding, no maximum width (the picture area uses the
room). Top to bottom: **"Images left out"** in Title; the explanation in Body, at most 780 wide,
12 below (the button names in it Semibold, 4.1); the count line ("12 images, in 3 folders", "No
images left to check") in **Body Semibold** with equal-width digits; then the list and the
picture area, 16 below. No Up or Back button (ux.md 4.1). The whole page scrolls with the
ordinary scroll bar.

**Two layouts** (decision V-D52), chosen from the content area's width only, like the photo view
(never from the images), switching at once with no animation:

- **Wide** (content area at least 1028 wide, window at least 1260; Larger text 1186 / 1458): the
  **list column, 624 wide** (740 Larger), on the left; the **picture area** on the right, 24
  away, taking the rest of the width (at least 320, or 360 Larger). The list's width is what one
  row needs with a 240-wide file name (280 Larger) and its three buttons on one line, so wider
  windows give the extra room to the picture.
- **Narrow** (below that): the list takes the full width, and the picture area appears **inside
  the list, directly under the row being shown** (ux.md UX-10), the full width of the list
  card. Before anything is shown, the start line "Press **Show** next to an image to see it
  here." sits in Body Muted under the count line, 8 below (decision V-D55); it goes once a row
  is shown.

**Folder headings.** Each folder that directly holds waiting images: its heading on Background,
24 above (none above the first), 8 below: the name path ("Pictures › WhatsApp › Sent", the first
part being the name in Photopher) in **Tile name** type, wrapping; the place in Small Muted
under it. A folder that can't be reached adds " (can't be reached right now)" on the same line
in **Body Regular**, Text colour. At the heading's right end, level with its last line, the
**None of these are photos** button (Secondary; ux.md UX-10 step 7, decision V-D57). It shows
on every heading with at least one image still waiting, and goes from a heading once every image
under it has been marked one by one; it
wraps under the name, left-aligned, when there is no room beside it. After it is pressed, its
place holds the status "7 images marked as not photos." ("1 image marked as not a photo." for
one; M-04) in Body Semibold with a tick icon, and one **Undo** (Secondary), 12 apart; the
folder's rows show "Marked as not a photo." with a tick and no Undo of their own (the one Undo
is on the heading). During a scan lock the button and Undo are greyed out like everything else. The Stretch panel's headings have no such button.

**Rows.** Each folder's rows sit in one **row card**: Surface, 2 px Edge, radius 8, rows divided
by a 1 px Edge line (2 px white in high contrast). A row: at least 56 tall (64 Larger), 6 / 12
padding; the **file name** in Body, Text, wrapping (anywhere, if one part is longer than the
line); then its buttons **Show**, **It's a photo**, **Not a photo**, all Secondary, 12 apart, on
the right. When the name and buttons don't fit on one line, the buttons move together under the
name, left-aligned (decision V-D53). No previews in the list.

| Row state | Look |
|---|---|
| Normal | As above. |
| **Being shown** | Chosen fill, and a 6 px Accent bar inside its left edge (as the current side bar item); the buttons keep their look. In high contrast: cyan fill, black words, black buttons. Only one row at a time, across both lists. |
| **Marked** (M-04) | The file name stays (Text). In place of the three buttons: the status "Marked as a photo. It is now in My photos." / "Marked as not a photo." in **Body Semibold** with a tick icon before it, then **Undo** (Secondary), 12 apart. If they don't fit beside the name, they go under it, left-aligned. No fill change: the words and the tick say it. |
| Hover, pressed, focus | On the buttons only (7.1); the row itself is not a button. |
| During a scan lock | Every button (Undo included) greyed out, under the Veil. Rows that appear or go do so with no animation. |

**The picture area** (decision V-D55). A card: Surface, 2 px Edge, radius 8, 16 padding. Inside:
the **image box** (Background fill, radius 4) with the image fitted inside it, keeping its shape,
centred, no edge or shadow; then the **file name** in Body Semibold, 8 below, wrapping.

- **Wide layout:** the card's top is level with the first folder heading. Its height is set when
  the screen opens (and when the window or text size changes): from where it starts to **16
  above the bottom** of the content area. While the list scrolls, it **stays in view**, 16 from
  the top of the content area, at the same height. While a message bar shows, it ends 12 above
  the bar. Checked by `measure.sh`, "S-12 layout".
- **Narrow layout:** the card's padding is 12 and it has no edge of its own (it is part of the
  list card, with Edge lines above and below). Its image box is as tall as the content area's
  visible height less the shown row, 16 above it, the picture's padding, the name line and 16
  below (never under 200), so the row and its whole picture fit in view together. Pressing
  **Show** moves the list, at once, so the row is 16 below the top of the content area.
- **Before anything is shown** (wide layout): the image box holds the photo view's dashed
  message box (7.10) with "Press **Show** next to an image to see it here." in Body Muted.
- **Can't be shown / can't be reached / file gone:** the same dashed message box in the image
  box, first sentence in Heading, the rest in Body (as M-09 / M-10). Dashed means "there is no
  picture here".

**The Stretch panel "Images you said are not photos"** (REQ-SCAN-28, ux.md UX-11; decision
V-D54). Under the list, 24 below: the button **Show images you said are not photos (5)**
(Secondary); once pressed it reads **Hide images you said are not photos** and the panel appears
24 below it. The panel is set apart three ways, none of them colour alone: a **grey panel**
(Aside fill `#E5E8ED`, 2 px Border edge, **6 px Border left bar**, radius 8, 16 / 20 padding);
its own heading "**Images you said are not photos**" in **Heading** type; and the explanation
line in Body under it. Inside, folder headings and row cards exactly as in the first list
(rows keep their white Surface, so their buttons don't look greyed out), with **Show** and
**It's a photo** only, and no heading button. The panel is inside the list column, so the one
picture area serves both lists (ux.md S-12). High contrast: black panel, 2 px white edge, 6 px white
left bar.

**No images waiting:** the empty-state block (7.12), then the Stretch button if there are any.
The side bar entry reads "No images left out" (7.5).

**Larger text.** Everything takes its Larger size; the layout switch moves to the wider window
(5.2); rows wrap their buttons under the name sooner. Nothing is cut off.

---

## 8. Icons

- Icons are used **only next to words**, never alone (UX principle 3). The words always say the
  whole thing; the icon is a quick visual anchor.
- **Style:** simple line icons, 2 px strokes (2.5 to 3 px for chevrons and ticks so they hold up
  small), round ends, drawn on a 24 grid and shown at 20 px (24 larger) in the same colour as
  the words beside them. Filled shapes only for the play triangle.
- **Set** (the whole set; don't add more without a reason):

| Icon | Where |
|---|---|
| Plus | **+ Add a folder**, **+ New album**, **+ New album…** |
| Chevron left | **‹ Up to …**, **‹ Back to …**, **Previous** (also in full window mode) |
| Chevron right | **Next** |
| Tick | Chosen choices, ticked tick boxes, selected photos, "Already in this album", marked rows and folder headings in Images left out |
| Warning triangle | Yellow boxes in D-08; the side bar's left-out entry while images are waiting |
| Look again (a circular arrow with its head at the top right) | **Look for new photos** only |
| Info circle | Grey notes |
| Alert circle | Red banner, M-21 error line |
| Play triangle | "Video" chip, **Play** (Stretch) |
| Pause (two upright bars) | **Pause** (Stretch), in the photo view and in full window mode |
| Turn left / Turn right, Crop | Edit tools (Stretch) |
| Spinner | Busy sign and frozen dialogs only |

- The "›" between path parts and in combined folder names is a **text character**, not an icon,
  because it is part of the name the user reads.
- No logo or decorative illustration inside the app.

---

## 9. Motion

Motion is used only to say "something is happening", never for decoration.

| What | How | Duration |
|---|---|---|
| Busy sign spinner (and the small one in frozen dialogs) | Rotates steadily | One turn per second, continuous |
| Progress bar fill | Grows smoothly to each new value | 200 ms, even speed |
| Dialog appearing / closing | Fades in / out (scrim and dialog together); no zoom or slide | 120 ms |
| Message bar row appearing | Fades in; no slide | 150 ms |
| Busy sign → progress panel | The sign disappears and the panel appears in the same frame | instant |
| Hover and pressed colour changes | Cross-fade | 80 ms |
| Full window: Previous / Next **sliding in** from the window's edge (the owner asked for it, so the user sees where the control came from) | Moves in, easing out (0, 0, 0.2, 1); only position changes | 200 ms |
| Full window: Previous / Next **sliding out** | Moves out past the edge, easing in (0.4, 0, 1, 1), 300 ms after the pointer leaves | 150 ms |

**Never animated:** marking a row or a whole folder in Images left out (and Undo), showing an
image in its picture area, the picture area moving under a row in the narrow layout and the list
jumping to it, rows appearing or going during a lock, the side bar's count changing, a reason
line under a name box coming or going (the dialog's bottom simply moves),
going into or out of a group, changing Show by, Previous / Next in the photo
view, opening or leaving the photo view, ticking or unticking a photo, the selection bar
appearing or going, tiles and photos appearing during a scan, previews arriving (they simply
replace the grey block), the progress panel going away at the end of a lock, scrolling jumps
(Back returns to the scroll position instantly), **switching between normal and high contrast
or between Normal and Larger text** (whether the user chose it or Photopher is following the
computer's own setting: the whole window changes in one frame, with no message, as UX-23 says),
**switching the photo view between its normal and narrow layouts** (7.14), scrolling with the
wheel or to a focused button, **going into or out of full window mode**, stepping photos in
full window mode, the explanation (D-14) and the first / last notice (M-23) appearing or going
(they appear at once: they are not dialogs with a scrim), Leave full window (it never moves or
fades),
and anything in high contrast other than the spinner and progress bar. Messages never fade away
on their own (UX T-04).

If the computer is set to show fewer animations, every fade, the progress bar's glide and the
full-window slide become instant; the spinner keeps turning, because it is the busy sign itself.

---

## 10. Trade-offs (clarity over polish)

Each of these gives up some polish for clarity (REQ-NFR-USE-04).

| ID | Choice | Polish given up | Why |
|---|---|---|---|
| V-T01 | Every clickable thing has a visible 2 px edge: buttons, path parts, side bar items, choices. No flat or text-only buttons, no links. | A lighter, airier, more "modern" look | The user can see what can be clicked without hovering. |
| V-T02 | Greyed-out words stay readable (4.64:1), with the grey fill, lighter edge and regular weight showing "greyed out" (plus a dashed edge in high contrast) | A stronger "faded" look for unavailable things | The user can still read what a greyed-out button is (for example **Copy picture** with "Can't reach this photo right now" under it). |
| V-T03 | Chosen choices show a tick icon as well as colour and an edge | Minimal segmented buttons | Doesn't depend on seeing colour (WCAG 1.4.1), and "tick = on" is familiar. |
| V-T04 | Light neutral background, not a dark gallery look | Photos "pop" less dramatically | Dark interfaces are harder to read for many older users, and the light look matches everyday Windows apps. |
| V-T05 | In risky dialogs the **safe** button is the filled one, and the risky action is red-outlined (the look of the owner's decision in ux.md §2.2) | The action the user came to do is less prominent | The eye, and a hesitant click, go first to the choice that loses nothing; red marks the button that loses something. |
| V-T06 | No animation for moving between groups, stepping photos, tiles appearing, or switching contrast and text size | A smoother, more fluid feel | Instant changes never leave the user wondering whether the app is still busy, and nothing moves while she is aiming. |
| V-T07 | The spinner is reserved for scan locks; a photo still loading shows only "Loading…" or a grey block | A livelier loading look | "Spinner" always means "please wait, everything is locked", and never anything else. |
| V-T08 | Scroll bars are always visible | A cleaner edge | Shows there is more below; hidden scroll bars are easy to miss. |
| V-T09 | High contrast drops all shadows, tints and soft fills; everything is black, white, cyan and yellow with 2 px edges | A softer, branded look in high contrast | Maximum separation, which is the point of that mode. |
| V-T10 | With Larger text, tiles keep their width and names wrap, so tiles get taller and fewer fit on screen; the top bar and selection bar wrap onto more rows | A tidy, single-row layout | Nothing is ever cut off with "…" (REQ-NFR-USE-07). |
| V-T11 | Names in running text are Semibold, not italic, and there are no italics anywhere | The typographic convention of italic names | Italics are harder to read for older eyes and at small sizes. |
| V-T12 | The message bar and selection bar are dark, heavy bars | A lighter, more unified palette | These two must never be missed (UX T-04, T-08). |
| V-T13 | The progress panel has a strong blue edge and sits above the top bar | A quieter, inline progress indicator | The user must see at a glance why nothing responds (UX T-07). |
| V-T14 | Edge-to-edge, square-ish shapes; small radii (4 to 12), no pill buttons | A softer, friendlier rounded look | Square-ish buttons read as buttons on Windows; pills read as tags. |
| V-T15 | The search box is always wide enough for its whole hint (360, or 440 with Larger text), so in the AI edition the top bar takes two rows at most window widths (three at 1024 with Larger text) | A compact one-row top bar | A cut-off hint ("…birthday ca") looks broken and hides the example that teaches the user what to type. |
| V-T16 | During a lock the progress panel is drawn above a frozen dialog, so on a short window it can cover the dialog's top and its "Please wait" band | Every part of the frozen dialog always visible | The progress bar must always be visible (REQ-NFR-USE-06), and nothing in the dialog can be used until the lock ends anyway. |
| V-T17 | To keep the button row in view, the photo always leaves room for a one-row message bar, even when none is showing; a taller bar (two stacked notices, wrapped text) makes the photo shrink while it shows | Up to 96 more height for the photo when no message shows (104 with Larger text), and a photo that never changes size | Owner decision: the main actions must never be out of view or behind the bar. Reserving one row always means the common case (one message, such as "Copied…") moves nothing; reserving for the rare tall bar would make every photo smaller all the time. |
| V-T18 | The photo area is one fixed size for every photo (in the narrow layout: full width, and as tall as the window allows after the buttons) | Each photo using all the space it could, and no empty band beside or above it | Previous, Next and the buttons stay in the same place from photo to photo, as ux.md asks. A photo of a shape other than the area's has Background beside or above it. |
| V-T19 | Widening the window past the switch point (1280, or 1464 with Larger text) gives a smaller photo: 1279 × 800 → 803 × 535, 1280 × 800 → 524 × 349 | A photo that only ever grows as the window grows | Owner decision: one simple switch rule; Previous, Next and the details panel beside the photo are worth it in a wide window. |
| V-T20 | A reason line is always kept under the photo view's buttons, empty for most photos | 32 (38 with Larger text) more height for the photo | Without it, the reason appearing for an unreachable or damaged photo would move the photo, Previous and Next (V-D30). |
| V-T21 | Previous / Next in full window mode slide in only near an edge (as the UX designs it); nothing marks the strips | Always-visible arrows on top of the photo | Owner decision: the photo fills the window. The explanation tells the user about the edges, and the arrow keys always work; Leave full window, the way out, never hides. |
| V-T22 | Leave full window and the edge controls are bright white buttons with a dark edge and a shadow, over the photo | A dimmer, "see-through" control that disturbs the photo less | It must be found at once on any photo, light or dark (REQ-BROWSE-10); a see-through control vanishes on a busy photo. |
| V-T24 | The pale example in an empty name box is ordinary Muted hint text (7.41:1), not a very pale grey | The softer "ghost" look the word "pale" suggests | It must be readable (WCAG), and "For example:", the grey reason line and the greyed-out button already show nothing has been typed. |
| V-T25 | Images left out uses its wide layout only from a 1260 window (1458 with Larger text); below that the picture appears under its row and the list scrolls more | The picture always beside the list | A row's three buttons and a readable file name need 624 (740), and a picture narrower than 320 (360) is too small to judge. |
| V-T26 | A dialog doesn't re-centre when its content grows (a reason line appears): it grows downwards | A dialog that is always perfectly centred | The box the user is typing in never moves under them. |
| V-T27 | The S-12 Stretch panel is a heavy grey block with a thick left edge and its own heading | A lighter divider between the two lists | REQ-SCAN-28 asks for the two lists to be clearly told apart; a thin line or a colour alone could be missed. |
| V-T23 | On the lavender side bar, side bar items use a darker edge (Border on tint), and a greyed-out item's lighter edge almost disappears into the tint (1.26:1), leaving its grey fill and readable words to show it | The softer look of light item edges; a fully outlined greyed-out item | The tint is kept as the owner chose it; every control edge keeps 3:1, and greyed-out controls are exempt as everywhere (their words keep 4.64:1). |

---

## 11. Requirement coverage

| Requirement | How this guide serves it |
|---|---|
| REQ-NFR-USE-02 (obvious to use, big controls) | 44 px minimum targets (52 larger); every control edged and labelled (7.2, V-T01); a single blue meaning "chosen". |
| REQ-NFR-USE-04 (clarity before polish) | Section 10 lists every trade-off. |
| REQ-NFR-USE-06 (busy sign, progress bar) | 7.1 scan-lock state, 7.11 busy sign and progress panel (both layouts), 7.9 (panel always on top), 9 motion (spinner always turns). |
| REQ-NFR-USE-07 (larger text) | Larger column of the type scale (4.2), larger sizes (5.2), wrap rules so nothing is cut off (4.2, 7.4, 7.7, 7.8); the photo view switches to its narrow layout at a wider window with Larger text, so the photo doesn't shrink as the controls grow (7.14); `mockups/my-photos-large.html`, and `?large` on every mockup. |
| REQ-NFR-USE-08 (high contrast) | Section 3, with ratios; dashed disabled edges and a unique focus colour; `mockups/my-photos-hc.html`, `?hc` on every mockup, and the high-contrast half of `components.html`. |
| REQ-NFR-USE-12 (works fully at 1024 × 640, normal and Larger text; no largest size) | 5.2 smallest window row and V-D29; the top bar, selection bar and button rows wrap rather than cut off (7.7, 7.8, V-T10); the photo view's narrow layout and "keep buttons in view" rule (7.14), measured by `checks/measure.sh` at 1024 × 640 and up to 1920 × 1080 in both text sizes; the side bar's pinned group, dialog buttons and the Images left out layout checked there too (7.5, 7.9, 7.16); every mockup rendered at 1024 × 700 and 1440 × 900. |
| REQ-NFR-USE-11 (follow the computer's own text size and contrast settings) | The look is the same whether a mode was chosen by the user or by following the computer: one Larger size (4.2, V-D16), one high-contrast palette (3). Switching follows instantly with no animation or message (9). The Settings line under Text size and High contrast has its own style and is left out where the computer has no such setting (7.12, V-D17). |
| REQ-NFR-USE-01, 09 (plain words, English) | No visual element carries words of its own; all words come from the UX wording guide. |
| REQ-NFR-USE-10 (other languages later) | Buttons and tiles grow and wrap with their words; the search box is sized from its hint, not fixed (7.4); no fixed-width labels. |
| REQ-NFR-USE-03, 05, REQ-EDIT-05 (no surprises, confirm before changing an original) | Caution style and safe-button-primary rule for D-04, D-08, D-11, D-12 (7.2, 7.9, V-T05), as ux.md §2.2 decides. |
| REQ-NFR-OFF-01, 02 (offline, everything in the installer) | Only the system's own font; icons are simple shapes in the app; nothing downloaded. |
| REQ-NFR-PLAT-07 (nothing rules out macOS and Linux) | Font fallback order (4.1); no Windows-only visual effects. |
| REQ-SCAN-26 (scan lock) | Veil, greyed-out controls, frozen dialogs with the screen behind greyed out, selection bar during a lock (7.1, 7.8, 7.9). |
| REQ-SCAN-20 (one place, count in plain words next to the way in, by folder) | Side bar left-out entry with its count, greyed but still counting while unavailable (7.5); Images left out screen: headings, rows, row states, picture area, both layouts, "None of these are photos" (7.16). |
| REQ-GROUP-01, 04 (tiles depend only on photos) | No left-out marks on tiles; every tile has a collage (7.6). |
| REQ-SCAN-09 (look for new photos when asked) | Look for new photos in the side bar's pinned group, always in view (7.5); its progress panel (7.11). |
| REQ-SCAN-21, 33 (stop using; names in Photopher) | D-08 with up to two yellow boxes (7.9, 7.10); name boxes with place, reason line and example hint (7.4); names on tiles and in the banner (7.6, 7.10). |
| REQ-SCAN-30 (one plain line for files kept only online) | The M-34 line on a Folders row: Body Muted, no icon (7.12, V-D60). |
| REQ-NFR-REL-02 (start again as on first use) | The start-again box M-33 on the Welcome screen (7.12, V-D59). |
| REQ-SCAN-01 (the same place on a different drive is a separate folder) | The drive's name added to the place line on Folders; the other-drive line in D-16 / D-07 (7.4, 7.12, V-D61). |
| REQ-NFR-REL-01 (Photopher's own failures) | M-25 to M-29 as ordinary notices, first in the stack (7.10); D-15 above everything (7.9). |
| REQ-SCAN-23 (unavailable photos) | Faded photos and collages with a full-strength "Can't reach" chip; red banner; red-barred Folders row; dashed message box in the photo view. |
| REQ-SCAN-28 (Stretch, images you said are not photos, clearly told apart) | The grey panel with its own heading and thick left edge (7.16, V-T27). |
| REQ-GROUP-02, 11 (where am I, combined chains) | Path parts as buttons; a combined chain is one button; photo view path as plain text (7.7). |
| REQ-GROUP-07 (loose photos clearly labelled) | Section heading plus Muted reason line (7.7). |
| REQ-GROUP-12 (Stretch, copies group) | White strip on its tile. |
| REQ-GROUP-13 (hover shows full path) | Hover text style (7.13). |
| REQ-BROWSE-01, 02, 06 (previews, photo view, greyed Previous / Next) | Photo tile sizes, photo view layout, big step buttons with the greyed-out state; the narrow layout keeps the photo large in a narrow window (7.14). |
| REQ-BROWSE-09 (Stretch, video symbol) | Ink "Video" chip with play icon. |
| REQ-ALBUM-07, 11 (selecting, visible Select) | Selection bar (7.8), selected-photo frame and tick (7.6), **Select** always a visible Secondary button. |
| REQ-SETTINGS-02 (Settings) | Settings sections and choice cards (7.3, 7.12). |
| REQ-BROWSE-10 (full window mode: the photo alone, Show in full window, Leave full window always visible, and the only things allowed on screen) | 7.14: Show in full window, last and 24 apart, measured with the buttons in view. 7.15: Stage background, photo fit, Leave full window that stands out on any photo, what is hidden, the message box and "Loading…" in place of the photo, video Play / Pause; 2.2 ratios. |
| REQ-BROWSE-10 with REQ-SCAN-26, REQ-NFR-USE-06 (scan lock in full window mode) | 7.15: Veil, busy sign, progress panel at the top left, greyed-out Leave full window and Play / Pause, frozen explanation. |
| REQ-BROWSE-11 (the explanation, "Don't show this again") | 7.15: the explanation over the photo, no scrim, its buttons; 7.12: the Settings Full window section and Show the explanation again. |
| REQ-BROWSE-12 (stepping in full window mode: arrow keys, edge Previous / Next) | 7.15: edge strips, sliding Previous / Next, greyed out at the ends; 9 motion. |
| REQ-BROWSE-13 (the first / last notice) | 7.15: the notice card near the bottom middle, its OK. |
| REQ-BROWSE-06 (step next / previous in the photo view, including the arrow keys) | 7.2 big step buttons, 7.14 narrow Previous / Next, greyed out at the ends. |
| REQ-SETTINGS-02, 04 (Full window section in Settings) | 7.12: the section's lines, Show the explanation again, the "Done." line. |
| Owner's request for colourful polish | 2.3 and 6.4: the side bar tint and the glow, AA kept everywhere, flat in high contrast. |

---

## 12. Visual decisions

Each is applied above; listed here with its one-line reason.

| ID | Decision | Reason |
|---|---|---|
| V-D01 | One blue (`#1A56B8`) means "on / chosen / selected" everywhere, and also fills the primary button | One colour, one meaning; primary and chosen are told apart by the chosen tint and tick. |
| V-D02 | No text-only links; every clickable thing is a bordered button | See V-T01. |
| V-D03 | Chosen choices get a tick icon | See V-T03. |
| V-D04 | Risky dialogs: safe button Primary (filled), action button Caution (red outline) | This is how the owner's decision in ux.md §2.2 looks; see V-T05. |
| V-D05 | Focus ring is Text-coloured (magenta in high contrast), 3 px, 2 px outside | Can't be confused with blue "chosen" or grey hover. |
| V-D06 | Disabled words kept at 4.5:1 or better | See V-T02. |
| V-D07 | Selected photo: 4 px blue frame with a white inner line, plus a filled tick | Shows on light and dark photos alike; not colour alone. |
| V-D08 | Selection count sits in a white chip on the dark bar | It is the number the user checks most. |
| V-D09 | Thick 6 px left bars on notes, banners and the current side bar item | Gives each a strong edge the eye can find, without heavy full borders. |
| V-D10 | High contrast inverts the dark bars to white, uses cyan for chosen, yellow for warnings, white for primary | Four distinct, very bright signals on black, none reused. |
| V-D11 | Spinner only for scan locks | See V-T07. |
| V-D12 | Names in running text in Semibold, never italics; no extra mark inside already-Semibold lines | See V-T11. |
| V-D13 | Icons added to notes and banners (warning, info, alert) | A second cue besides colour, important in high contrast. |
| V-D14 | Larger text is ×1.25 on every step, spacing unchanged, photos not enlarged | Text is what needs to grow; photo size is a separate matter. |
| V-D15 | Segoe UI, two weights only | The user's everyday Windows font; two weights keep hierarchy simple. |
| V-D16 | Larger text is one fixed size, whatever text-size percentage the computer is set to; the computer's setting only switches it on | Matches UX-23's single Larger choice (REQ-NFR-USE-07), and stops the two from multiplying into text too big for the layout. |
| V-D17 | The "your computer's own setting" line in Settings is Body Muted, 4 below the explanation, and simply absent (no gap) where the computer has no such setting | It explains, it is not needed to act, so it is quieter than the choices but still full Body size for easy reading. |
| V-D18 | The search box is sized from its hint, and the top bar and selection bar wrap in fixed groups (Show by / the count stay left; the tools group moves down whole) | Keeps the hint whole and keeps related controls together at every width and text size. |
| V-D19 | The progress panel is drawn above everything, even a frozen dialog | See V-T16. |
| V-D20 | High contrast: Caution pressed is a solid `#FF7B7B` fill with black words; Primary pressed looks the same as Primary hovered | Gives pressed a clear look where a darker shade isn't possible without losing contrast. |
| V-D21 | Stacked-message divider (Ink line) is `#747E8A` | Meets 3:1 against Ink, so stacked messages are clearly separate. |
| V-D22 | Photo view switches to the narrow layout when the content area is narrower than 1048 (1192 with Larger text): window 1280 (1464) | The exact point where the normal layout's photo area falls below half the content width, as ux.md asks; measured without scroll bars and never from the photo's shape, so it can't flicker. |
| V-D23 | Narrow photo area: full content width, and as tall as the space leaves after the button row, reason line and message room (no fixed shape) | The height rule alone keeps the area the same for every photo; a fixed shape (such as 3:2) would only make upright photos smaller. |
| V-D24 | Narrow Previous / Next: 128 × 44 (160 × 52), both the same width | The wider label, "Previous" (62 px measured; 77 Larger), + icon 20 (24) + gap 8 + padding 2 × 16 (20) + edges 4 = 126 (153), rounded up to a multiple of 8. Equal widths keep the row balanced. |
| V-D25 | Narrow details panel: two columns when each can be at least 240 (300) wide, else one | Narrower columns broke dates and places onto many short lines (seen at 1024 wide). |
| V-D26 | Narrow layout: a 1 px Edge line under the path row | Shows where the scrolling starts, so content sliding under the path row doesn't look cut off by mistake. |
| V-D27 | Narrow Next's chevron goes after the word ("Next ›"), Previous's before ("‹ Previous") | Each arrow points the way it goes, as the wireframe shows; in the normal layout both sit above the word. |
| V-D28 | "Keep buttons in view" is met by sizing the photo from the button row's real height, its reason line, and a one-row message bar's room (68 / 76), kept always; a taller bar takes more room only while it shows | Meets the owner's decision with and without a message, without the photo jumping when the usual one-row message appears. |
| V-D29 | The layout is designed and checked for windows down to **1024 × 640**, in normal and Larger text, and at every larger size | Required by **REQ-NFR-USE-12**. 1024 × 640 is a 1280 × 800 screen at 125% display scaling, and leaves room for the taskbar and title bar on a 1366 × 768 laptop, the smallest screens in common use. Below it things still wrap and scroll, but it isn't designed or checked. |
| V-D30 | The reason for greyed-out photo view buttons goes on its own line under the button row, and that line is always kept | The photo area, Previous and Next must not move from photo to photo (ux.md UX-08); a reason that sometimes appears beside the buttons and wraps would move them. |
| V-D31 | The photo sits at the bottom of its area, centred across it | The button row is then always directly under the photo (ux.md "under the photo"), while the area and Previous / Next stay put. |
| V-D32 | **Show in full window** is a plain Secondary button, 24 apart from the others (12 elsewhere), never greyed out except in a lock | "Set a little apart" (ux.md) without a divider line, which could read as the edge of something; it works even when the photo can't be shown, since full window shows the same message. |
| V-D33 | Full window background is near-black Stage `#16191D` | Photos are judged best on a dark plain surround; near-black avoids a "hole" look; only this screen is dark. |
| V-D34 | Controls over the photo: white fill, 2 px Text edge, shadow 2; focus is a white ring with a dark halo | One of white / near-black always contrasts with any photo; the shadow separates it from busy detail. |
| V-D35 | In the explanation, **OK** is Primary and **Don't show this again** Secondary | OK is what nearly everyone should press; turning the explanation off is the less usual choice and can be undone in Settings. |
| V-D36 | The first / last notice is a small white card near the bottom middle with a Text edge, Primary OK, no icon | It must be seen on any photo without hiding it; it is information, not a warning. |
| V-D37 | Edge strips 120 wide (136 Larger), starting below the top 76 (84) | Wide enough to hit easily with an unsteady mouse; starting below Leave full window keeps the two from overlapping. |
| V-D38 | Edge controls are the photo view's big steps (88 × 160; 104 × 184), 16 from the edge | The user already knows them from the photo view; tall shapes are easy to hit near an edge. |
| V-D39 | Slide in 200 ms easing out; slide out 150 ms easing in, after a 300 ms wait; position only | Quick enough not to keep the user waiting; the wait stops flicker from a wobbling pointer; no fade so the control is fully solid while it shows. |
| V-D40 | During a lock in full window mode, the Veil is Stage at 60% and the progress panel sits at the top left, up to 720 wide | Same meaning as the Veil elsewhere; the panel never covers Leave full window (ux.md). |
| V-D41 | Video Play / Pause in full window is Primary with a white ring, always shown | It is the only action on a video; the ring keeps the blue visible on a dark video. |
| V-D42 | Side bar tint: `#ECEFFC` at the top to `#E4DDF7` at the bottom | The owner's choice of colour polish, strong enough that the lavender is plain next to the grey content area. |
| V-D43 | Glow: `#D3E1FB` to `#E1D5F7`, top left to bottom right, on the Welcome window and inside empty-state blocks only | The owner's choice of colour polish, at the strength the owner asked for; kept to the two places that are never controls. |
| V-D44 | Controls on a tint use **Border on tint** `#6E7480` | At the lavender ends Border falls below 3:1 (2.96:1 on the side bar tint, 2.78:1 on the glow), so the edge colour is adjusted and the tint kept. |
| V-D45 | **Look for new photos** looks like a Secondary button (white fill, centred Label words, the look-again icon), 16 above the places | It is an action among places; white fill, centring and an icon tell it apart without colour, and the gap separates it from the places it sits above. |
| V-D46 | The left-out entry is an ordinary place item with a warning triangle while images are waiting; greyed out, it keeps its count | Yellow already means "have a look at this"; a yellow fill would fight the blue "current" look. The count must stay readable (ux.md UX-10). |
| V-D47 | Side bar in three parts: My photos, the scrolling album list, and the pinned group at the bottom | ux.md says the bottom entries are always in view however long the album list is. |
| V-D48 | Reason line under a name box: plain Body Muted with no icon for guidance (empty, 40 letters); Error Semibold with the alert icon, and an Error box edge, when the name can't be used | Red only when something is actually wrong; an empty box at the start is not a mistake. |
| V-D49 | A dialog's top stays where it opened; content changes move only its bottom | The name box never jumps while the user types. |
| V-D50 | In a long dialog the title and buttons stay and the text between scrolls | The buttons are always in view, even with two yellow boxes at 1024 × 640 and Larger text. |
| V-D51 | Two yellow boxes in D-08 are two separate boxes, 8 apart, each with its icon | They are two different losses; one box would hide the second. |
| V-D52 | Images left out: wide layout from a 1028 content area (1186 Larger); list 624 (740), picture area the rest, at least 320 (360) | The list's width fits a readable name and the three buttons on one line; extra width goes to the picture. |
| V-D53 | Images left out rows: in one card per folder; buttons wrap together under the name; the row being shown has the Chosen fill and Accent bar; a marked row shows a ticked status and Undo | The same "chosen" look as the side bar; status in words, not colour. |
| V-D54 | The Stretch panel: Aside fill `#E5E8ED`, 2 px Border edge, 6 px left bar, its own Heading | Clearly told apart (REQ-SCAN-28) by shape and words, not colour alone; a neutral grey that is not the Disabled fill. |
| V-D55 | Picture area: a white card that stays in view, sized when the screen opens; the start line in a dashed box; in the narrow layout under the row, with the list moved so both are in view | The image is always seen whole, next to or under the row it belongs to. |
| V-D56 | D-15 "Photopher has to close": an ordinary dialog, one Primary button, above everything, never frozen | It is the only way on; red would add alarm without giving a choice. |
| V-D57 | **None of these are photos**: Secondary, at the right end of its folder heading; after it, a ticked status and one Undo in its place | It acts on the folder, so it sits with the folder's name, apart from the row buttons; same status-and-Undo pattern as a row. |
| V-D58 | Images left out with nothing waiting: the empty-state glow block under the screen heading, left-aligned, holding only the text | The screen already has its Title; centring a second heading-less block would float oddly. |
| V-D59 | The start-again box (M-33): white fill, 2 px Accent edge with a 6 px left bar, info icon, Heading first line, at the top of the Welcome column | It must be seen first but reassure: blue is the app's own colour; yellow or red would alarm. |
| V-D60 | The online-only line (M-34) on a Folders row is Body Muted, with no icon or box | The UX asks for one plain, quiet line, not a warning. |
| V-D61 | The drive's name in a place line stays Small Muted Regular; the other-drive line in D-16 / D-07 is Body Text, no box, after the reason line | The drive's name is part of the place, not a name in Photopher; the reason line stays next to its box. |

---

## 13. UX changes

Very minor changes the look needed. Each names the UX item and wireframe it supersedes. None
changes a flow, a screen's layout, a control, or what any wording means.

| # | Change | Supersedes | Why |
|---|---|---|---|
| V-U01 | The search box in the **selection bar** shows the full hint "Search, for example: cat, beach, birthday cake", the same as the top bar (ux.md 3.1). | The shortened hint "Search, for example: cat" in `07-selecting.html` (ux.md 3.3 gives no hint of its own). | It is the same search box; one hint everywhere, sized to fit (7.4). |
| V-U02 | On a short window, or with Larger text, the progress panel can cover the top of a **frozen dialog**, including the line "Please wait: Photopher is checking a folder…", until the lock ends. | ux.md 3.4, "A line at the top of the dialog says…", which implies the line is always visible; `02-scanning.html` does not show a frozen dialog. | The progress bar must always be visible (REQ-NFR-USE-06); see V-T16. Keeping the band always visible as well would need a layout change (for example, moving the dialog below the panel during a lock), which this guide does not propose. |

Notes (not changes): the wireframes `03`, `04`, `05`, `05b` and `09` show the shorter top-bar
hint "Search, for example: cat, beach"; this guide follows the wording in ux.md 3.1. The
emphasis in the four risky dialogs is the owner's decision in ux.md §2.2, not a change made
here. The emphasis in D-14 and M-23 (which button is filled) is left to the visual design by
the wireframe `16-full-window.html`, so V-D35 and V-D36 are decisions, not changes.

**Conflict in the inputs (followed the wireframe).** ux.md §4.2 rule 3 says "Every part of the
'where am I' path is a button". In the photo view, though, the wireframe `06-photo-view.html`
shows the path ("My photos › 2019 › December") as plain text, with **‹ Back to …** as the way
out, and ux.md UX-08 describes it the same way. This guide follows the wireframe and UX-08
(7.7, "Photo view path").
