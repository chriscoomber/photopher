# ADR 0003: Dependency licence policy

- **Status:** Accepted
- **Date:** 2026-12-10 (allowed list widened 2026-12-11)

## Context
Photopher is open source under MIT. Some useful libraries (e.g. for HEIC decoding) are LGPL.
The owner doesn't plan to monetise the app, and is happy to accept copyleft obligations if
that gets us better libraries.

The key distinction:
- **LGPL** applies to the *library*. An MIT app may use an LGPL library unchanged, as long as
  we ship the library's licence and the user can swap in their own build of it. JVM jars and
  separately bundled native libraries (`.dll`/`.so`/`.dylib`) satisfy this naturally.
- **GPL** applies to the *whole program* that links it. Using a GPL library would require
  relicensing Photopher as GPL.

## Decision
- Photopher stays **MIT**.
- Dependencies may be **MIT, Apache-2.0, BSD, EPL or LGPL**, used unmodified and kept as
  separate, replaceable files.
- Also allowed, because they place no conditions on an MIT app beyond keeping the notice:
  - **other permissive licences**: zlib, libpng, IJG (libjpeg), the FreeType Project
    Licence, the ICU/Unicode licence, ISC and BSL-1.0 (many of these already come inside
    Compose's Skia);
  - **public domain** (e.g. SQLite, Natural Earth map data);
  - **GPL with the Classpath Exception**, used unmodified (e.g. the bundled Java runtime). The
    exception lets an independent program link to it without becoming GPL.
- Any other **GPL / AGPL** dependency is not allowed by default. If one is clearly the best option,
  raise it with the owner as its own ADR (it would mean relicensing).
- Installers include a third-party licences notice listing every bundled dependency and its
  licence.

## Consequences
- LGPL options (e.g. libheif bindings) are on the table for HEIC.
- The HLD must include producing the third-party notice in the build.
- **Patents are separate from copyright licences.** HEVC (used by HEIC) is patent-encumbered.
  The HEIC ADR should note how the chosen decoder deals with this (e.g. relying on an OS
  codec versus bundling a decoder).
