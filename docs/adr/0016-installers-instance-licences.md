# ADR 0016: Installers, single instance, native libraries and the third-party licence notice

- **Status:** Accepted
- **Date:** 2026-12-12

## Context
A non-technical user must install by running one installer with nothing else to install
(REQ-NFR-PLAT-03, REQ-NFR-OFF-02). There are two editions (ADR 0002). Installers must include a
third-party licence notice, and only licences allowed by ADR 0003 may be bundled
(REQ-NFR-PLAT-05). Both editions share app data (ADR 0005), so they must not run at the same time.
No network may be used, not even loopback TCP (REQ-NFR-OFF-01). Only Windows can be built and
tested (REQ-NFR-PLAT-06, 08, 10).

## Decision
- **Installers:** the Compose Gradle plugin's native distributions (jpackage). One **per-user
  `.msi`** per edition ("Photopher", "Photopher with AI"), each with its own upgrade code, Start
  menu shortcut and no administrator rights needed. Each bundles the trimmed JDK 25 runtime, the
  native libraries, the country data and (AI) the model. Heap limit set in the launcher: 1 GB
  standard, 2 GB AI. macOS and Linux installers are not built.
- **Native libraries are bundled, never unpacked at runtime.** sqlite-jdbc, ONNX Runtime and JNA
  unpack their native code to `%TEMP%` by default; their DLLs are placed in the install folder's
  `natives\` and the launcher sets `org.sqlite.lib.path` / `org.sqlite.lib.name`,
  `onnxruntime.native.path`, and `jna.boot.library.path` with `jna.nounpack=true`. libheif and
  libde265 are loaded from the same folder by FFM; Skiko's library is placed by Compose's
  packaging.
- **Licence check and notice:** the **gradle-license-report** plugin (`com.github.jk1`,
  Apache-2.0) lists every runtime dependency with its licence, fails the build on a licence
  outside ADR 0003, and produces the notice. Native libraries, the model and data files are listed
  in a curated file merged in. **The bundled native file set must match the curated list exactly**
  (no extra or missing DLL), which also proves libheif ships decode-only (ADR 0009). The notice and
  each LGPL library's licence text are installed with the app.
- **Single instance:** an exclusive file lock on `instance.lock` in app data.
  - A second launch touches a `wake` file and exits.
  - The running app checks that file's modified time once a second, and brings its window to the
    front when it changes, with no message (owner decision at the Step 3 review).
  - No loopback TCP or other sockets, and no file watching (ADR 0008).

## Alternatives considered
- **Per-machine installer:** needs administrator rights a home user may not have.
- **MSIX / Store distribution:** signing and Store processes are more than the project needs now.
- **Loopback TCP for single instance:** a network connection under REQ-NFR-OFF-01's monitoring.
- **Hand-maintained notice:** would drift from the real dependency set.

## Consequences
- WiX is needed on the Windows build machine (jpackage requirement).
- Unsigned installers show a SmartScreen warning; code signing is a later owner decision.
- The edition contents check (ADR 0004) runs alongside the licence check.

## Amended (2026-12-15)
- The bundled native files (and, in the AI edition, the model) are Compose app resources, in
  `natives\` (and `models\`) inside the install folder's app resources (HLD 6.13).
- The library path properties (`org.sqlite.lib.path` / `org.sqlite.lib.name`,
  `onnxruntime.native.path`, `jna.boot.library.path` with `jna.nounpack=true`) are set by the
  composition root as the first thing `main` does, from the app resources folder Compose reports,
  instead of in the launcher's options. The launcher is not used when the app runs from Gradle, and
  this way both load the same files. The launcher keeps the heap limit and
  `--enable-native-access`.
- **Install folders are apart from app data.** A per-user jpackage installer defaults to
  `%LOCALAPPDATA%\<package name>`, which for the standard edition is the app data folder
  `%LOCALAPPDATA%\Photopher\` (ADR 0005). Each edition therefore sets an explicit install
  subfolder through jpackage's install-directory option: `%LOCALAPPDATA%\Programs\Photopher\` and
  `%LOCALAPPDATA%\Programs\Photopher with AI\`, Windows' usual place for per-user programs. The
  package names (Start menu entry, launcher) are unchanged, and app data stays where ADR 0005 puts
  it. Uninstalling removes only the install folder. The actual paths are verified on the first
  installer build (HLD 6.13, 7.5). If the subfolder can't be set in a documented way, the
  implementer returns it as an open question; the fallback, a different app data folder name,
  would change ADR 0005.

## Amended again (2026-12-15): single-level install folders
This replaces the install folder paths in the amendment above.
- **Decision (owner):** each edition installs into a single-level folder directly under
  `%LOCALAPPDATA%`: standard `%LOCALAPPDATA%\Photopher App\`, AI `%LOCALAPPDATA%\Photopher with AI\`.
  Both are set explicitly through Compose's `windows { installationPath }` (jpackage's
  install-directory option). Package names, the Start menu entries and the app data folder
  (`%LOCALAPPDATA%\Photopher\`, ADR 0005) are unchanged.
- **Why:** a two-level path such as `Programs\Photopher` can't be built with jpackage's per-user MSI
  through Compose's DSL. Written with a backslash, jpackage's argument file drops it
  (`ProgramsPhotopher`); escaped or written with `/`, WiX `light.exe` fails with LGHT0204 / ICE64
  because the intermediate per-user folder is not in the RemoveFile table. Fixing that needs a
  custom WiX resource override (jpackage `--resource-dir`), which Compose's DSL doesn't offer.
- **Rejected:** moving the app data folder (would change ADR 0005 and gains nothing over a
  different install folder name); custom WiX overrides (unsupported by the DSL, fragile, and
  harder to review than a folder name).
- **Consequence:** the install folders are not under `%LOCALAPPDATA%\Programs\`, Windows' usual
  place for per-user programs. The user never needs to find them (Start menu, Settings › Apps),
  so this costs nothing visible.
