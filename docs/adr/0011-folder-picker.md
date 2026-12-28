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

## Amended (2026-12-28): how it is used, as built
- **Versions and artefact.** `io.github.vinceglb:filekit-dialogs` 0.17.1 (MIT), the plain artefact
  rather than the Compose one: the picker is called from the `platform` module, which has no
  Compose. It brings JNA and JNA Platform 5.19.1 (Apache-2.0 or LGPL-2.1-or-later),
  `filekit-core` (MIT), kotlinx-io and kotlinx-serialization-core (Apache-2.0), AndroidX
  Annotation (Apache-2.0), JSpecify (Apache-2.0), and, for the Linux XDG portal only, dbus-java
  (MIT) with SLF4J API (MIT). All are on ADR 0003's list and pass the licence check; the versions
  are pinned in the version catalogue.
- **Modal to the window, as documented.** `FileKit.openDirectoryPicker(directory = null,
  dialogSettings = FileKitDialogSettings(parent = FileKitDialogParent.awt(window)))`. Tried before
  building on it: the dialog is owned by the Compose window, the window is disabled while it is open,
  it returns the folder confirmed, and cancelling returns null. FileKit runs the dialog on its own
  thread with COM initialised there; nothing else is needed (no `FileKit.init` for this call).
- **What it returns.** The Windows dialog returns the item's parsing name, so a place that is not a
  folder on a drive (a library, "This PC") can come back. C-FolderPicker gives nothing for anything
  that is not an absolute path, and C-Tracking's check refuses anything that is not a folder.
- **Native part.** JNA's only native file on Windows is `jnidispatch.dll`, taken from the pinned JNA
  jar into `natives\` like sqlite-jdbc's. Tried before building on it: with `jna.boot.library.path`
  set to that folder and `jna.nounpack=true`, JNA loads it from there and writes nothing to the
  temporary folder. The exact native file set check lists it.
