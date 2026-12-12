# ADR 0011: Native folder picker: FileKit

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
The user adds a folder with "the computer's own folder picker" (ux.md, REQ-SCAN-01: without
typing a path). AWT's `FileDialog` cannot pick folders on Windows, and Swing's `JFileChooser` is
not the computer's own picker and looks foreign to a non-technical user.

## Decision
Use **FileKit** (`io.github.vinceglb:filekit-dialogs`, **MIT**), a Compose Multiplatform library
that opens each platform's native picker (`IFileOpenDialog` with folder picking on Windows; it
also supports `NSOpenPanel` and the XDG portal). It is called from C-FolderPicker behind the
`FolderPicker` port, as its documentation shows (a suspend call returning the chosen directory or
null).

Its transitive dependencies (JNA, Apache-2.0 / LGPL-2.1) are checked by the build's licence check
(ADR 0016). JNA's native part is bundled, not unpacked at runtime (`jna.boot.library.path`,
`jna.nounpack`).

## Alternatives considered
- **`JFileChooser`:** no dependency, but not the computer's own picker.
- **LWJGL with nativefiledialog or tinyfiledialogs:** licences allowed by ADR 0003, but a large
  native dependency set for one dialog, and a less direct API for a Compose app.
- **Our own FFM/COM implementation:** possible, but COM through FFM is intricate code for a solved
  problem. It stays the fallback if FileKit ever becomes unsuitable.

## Consequences
- The picker is modal to the window. If a scan lock is on when the user picks a folder, C-Tracking
  holds the choice and adds it when the lock ends (ux.md 3.4).
- One more dependency, isolated behind one port.
