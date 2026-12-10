# Photopher: Project Brief

> **What this document is.** The owner's original brief, plus every decision made while
> clarifying it (Step 0). It is the **only input** to Step 1 (Requirements).
>
> If anything here is ambiguous or contradictory, do not guess. List it as an open question
> for the owner.

---

## 1. Original brief

A desktop app which lets you quickly find and sort the photos on your device.

### Main features

1. Scan device: smartly filter for photos vs other image assets.
2. Sort, categorise and view photos. Sortable by date, or other metadata, which is extracted
   from the file metadata or image metadata.
3. Files remain where they are on the system. The app just tracks where they are.
4. Share (clipboard, make copy).
5. *(Stretch)* Basic image manipulation, such as rotation and crop.
6. *(Stretch)* Analyse photos using an offline AI model to determine likely tags, e.g. cat, holiday.
7. Windows.
8. *(Stretch)* Mac and Linux.
9. Offline only. Download the app once and done.

### Conditions on the code

1. Well commented and readable: comments wherever the code itself isn't obvious to a human,
   and at interface boundaries such as important functions or classes.
2. Made up of well-defined classes with well-defined roles.
3. Use data classes (or equivalent) where it makes sense.
4. Use annotations or codegen wherever it reduces logical complexity or boilerplate.
5. Don't over-use subclassing.
6. Stick to well-known libraries, used in an unsurprising way.
7. Language preference (resolved: **Kotlin**, see ADR 0001).

---

## 2. Clarifications and decisions (Step 0)

### 2.1 Who it's for
- The target user is **non-technical**, e.g. the owner's mother.
- **Clarity first, polish second.** Whenever a design or implementation choice gives up polish
  for clarity, flag it to the owner.

### 2.2 Platform and distribution
- Kotlin + Compose Multiplatform for Desktop (ADR 0001).
- Windows is the primary platform. macOS and Linux come from the same codebase, and CI builds
  and tests all three.
- Distributed as native installers with the Java runtime bundled.
- **No network access at runtime, ever.**
- Open source: a public GitHub repository, MIT licence.
- LGPL dependencies are acceptable if they give us better libraries (ADR 0003). The owner
  isn't planning to monetise the app.

### 2.3 Scanning and tracking
- The user **picks folders** to track. The app **suggests likely ones** (e.g. Pictures,
  Desktop, Downloads, OneDrive, phone-backup folders).
- **Never scan whole drives.**
- Adding a new folder must be easy.
- **On startup:** rescan all tracked folders.
- **While running:** watch tracked folders live for added, changed and removed files.
- Smartly filter photos from other image assets (icons, UI graphics, etc.). The exact
  heuristics are for the requirements and design stages.
- Initial formats: **JPEG, PNG, HEIC, WebP**.
- Stretch goals, each a separate low-priority feature: **RAW** formats, **videos**.
- Original files are never moved, renamed or deleted by scanning or tracking.

### 2.4 Missing files
- If a file is deleted, or moved outside the tracked folders, it simply **disappears from the
  app**. No attempt is made to relocate it.

### 2.5 Scale
- **Target: 50,000 photos.** 10,000 is the minimum acceptable.
- The cost the owner cares about is the **thumbnail cache's disk use**. Offer the user a setting
  for **thumbnail quality** (trading disk space for sharpness).

### 2.6 Browsing, sorting and grouping
- Grouping works like **"choose a column to sort by, with reasonable groupings"**.
- Groups are shown as tiles. Each tile shows a **mini-collage** of photos in the group, plus
  the group's name.
- Clicking a group **navigates into it**:
  - **Date taken:** list of years → months within a year → and so on down to photos.
  - **Folder location:** the folder hierarchy. **Automatically skip down** through levels
    where there is only one interesting subfolder.
  - **Other metadata:** e.g. camera model. Which fields, and how they group, is for the
    requirements.
- **Albums:** user-created, **flat** (no sub-albums). The user can associate photos with albums.
- **No map view.**
- Separate feature: **resolve photo location to a country name** (offline), with the country
  used as a group.

### 2.7 Sharing
- Copy a photo to the **clipboard**.
- **Make a copy** of a photo.
- All copies go into a **folder managed by the app**, never next to the original file.

### 2.8 Editing (stretch)
- **Rotate** and **crop**.
- Edits are stored **non-destructively**. The user can then choose to:
  - **apply in place** (overwrite the original file), or
  - **make a copy** (into the app-managed folder).
- Rotation: changing the **EXIF orientation flag** is sufficient for now.

### 2.9 AI tagging (stretch)
- Uses a **CLIP** model, run fully offline.
- **Two builds:** *Photopher* (no AI) and *Photopher with AI* (CLIP bundled).
- A bigger installer for the AI build is acceptable.
- No user-supplied or alternative models for now. Keep it simple.

### 2.10 Explicitly out of scope (possible future features)
- Duplicate detection (future: find duplicates, offer to stop tracking or delete one).
- Map view.
- User-supplied or alternative AI models.
- Whole-drive scanning.
- Relocating moved files.

---

## 3. Open questions for Step 1

Known gaps the requirements stage should resolve with the owner:

1. Albums: can a photo belong to **one** album or **many**?
2. Is the app-managed copies folder in a fixed location, or can the user choose it?
3. Do **screenshots** count as photos? What else counts as a "non-photo" image asset?
4. Crop "applied in place" on JPEG means re-encoding, which slightly loses quality.
   Is that acceptable?
5. How should the app behave while the first (long) scan is still running?
