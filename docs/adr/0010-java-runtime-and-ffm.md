# ADR 0010: Bundled Java runtime: JDK 25, FFM API for native calls

- **Status:** Proposed
- **Date:** 2026-12-12

## Context
ADR 0001 bundles a Java runtime. Photopher needs a few native calls: libheif (ADR 0009), and
Windows APIs for directory listings with reparse tags and file attributes (links, and files stored
only online, REQ-SCAN-17, 30), drive identity and label (`GetVolumePathNameW`,
`GetVolumeInformationW`; ADR 0008), known folders and accessibility settings. The JDK's Foreign Function &
Memory (FFM) API is final from JDK 22; JDK 25 is the current long-term-support release.

## Decision
- Build with and bundle **JDK 25 (LTS)**, using the Compose Gradle plugin's `jpackage`-based
  distributions with a trimmed runtime.
- Make every native call of our own through the **FFM API** (`java.lang.foreign`). Bindings for
  libheif's C header are generated as **Java** sources by **jextract** at build time; the few
  Windows API calls are small, typed FFM downcalls inside the `platform` module's Windows
  implementations.
- The runtime's licence is GPLv2 with the Classpath Exception, which ADR 0003 allows.

## Alternatives considered
- **JDK 21 (LTS):** FFM is a preview there, needing preview flags in a shipped app.
- **JNA:** an extra dependency doing what the JDK now does (it may still arrive transitively
  through the folder picker, ADR 0011).
- **JNI with hand-written C:** a C toolchain for our own glue code.

## Consequences
- The Kotlin and Compose versions chosen in the walking skeleton must support running on JDK 25.
- jextract is a build-time tool only; its generated Java sources become part of our code.
- FFM needs `--enable-native-access` for the app's modules, set in the launcher options.
