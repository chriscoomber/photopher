# ADR 0009: Image decoding: Skia for JPEG, PNG, WebP; bundled decode-only libheif for HEIC

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
Photopher must show JPEG, PNG, HEIC and WebP (REQ-SCAN-06), the right way up, make previews for
up to 50,000 photos within the first-scan budget on a 2-core computer (REQ-NFR-PERF-01, 05), and
work from the installer with no downloads (REQ-NFR-OFF-02). The JDK has no HEIC or WebP support.
ADR 0001 says HEIC needs a library decided here; ADR 0003 asks how the decoder deals with HEVC
patents. Every read of a user file must go through the guarded file gateway (REQ-SCAN-17,
REQ-SCAN-30).

## Decision
- **JPEG, PNG and WebP are decoded with Skia** through Skiko (`org.jetbrains.skia`), which Compose
  for Desktop already bundles (Skiko Apache-2.0; Skia BSD-3-Clause; it contains libjpeg-turbo
  and libwebp under permissive licences). Previews are scaled with Skia's high-quality sampling and
  encoded as JPEG with Skia. Format is detected from the bytes.
- **HEIC is decoded with libheif + libde265**, both **LGPL-3.0**, bundled as separate, unmodified
  DLLs, called through the JDK's **FFM API** (ADR 0010). libheif is built **decode-only with
  libde265**: no x265 or other encoders, no other decoder plugins, no plugin loading. A build check
  fails if the bundled native files differ from the curated list (ADR 0016).
- **All decoders work from bytes** read by the file gateway (Skia `Data`, libheif
  `heif_context_read_from_memory_without_copy`), so no decoder opens a path itself.
- libheif applies the container's rotation; for HEIC the EXIF orientation is **not** applied
  again. When a HEIC's own thumbnail is at least the preview size, it is used for the preview.
- For JPEG, PNG and WebP, orientation comes from the photo's details (metadata-extractor).
- **RAW (Stretch)** is decided with that feature (embedded JPEG preview, or LibRaw, LGPL).
- **Patents:** bundling libde265 means Photopher ships an HEVC decoder, which is patent-encumbered
  in some countries. **Bundling libheif and libde265, and this patent position, were accepted by
  the owner at the Step 3 review.**

## Alternatives considered
- **ImageIO + TwelveMonkeys:** pure Java, but several times slower than libjpeg-turbo on 12 MP
  JPEGs, which matters on a 2-core computer; Skia is already in the app.
- **Windows Imaging Component for HEIC:** no codec shipped, but it needs the HEVC Video
  Extensions, often not installed, so HEIC photos would not show on many computers.
- **FFmpeg for HEIC:** much larger; its build options decide LGPL or GPL.

## Consequences
- The walking skeleton must prove a HEIC preview on Windows with the bundled libraries.
- CI builds the decode-only libheif and libde265 (vcpkg, cached); the installer ships them as
  separate files with their licence texts (user-replaceable, ADR 0003).
- A malformed file that crashes libheif ends the process; that is reported as "stopped
  unexpectedly" at the next start (REQ-NFR-REL-01, M-28).
- Skiko's codec API is used as documented, behind the `ImageDecoder` port.

## Amended (CHG-01, 2026-12-12)
There is no CI. The decode-only libheif and libde265 are built **on the development machine** by
vcpkg, from a manifest in the repository that pins the versions and the decode-only feature set.
The result is cached locally outside the build folders and rebuilt only when the manifest changes;
the DLLs are not committed (HLD 7.6). The development machine needs vcpkg and the Visual C++ build
tools; neither is shipped. Everything else in this ADR stands.

## Amended (2026-12-15)
"No x265 or other encoders" holds for the **shipped** build: the libheif and libde265 that are
bundled, tested as the app's decoder, and checked against the curated native file set. A separate
libheif build with an HEVC encoder is allowed on the development machine only, to make the
project's own HEIC fixtures, samples and template (ADR 0021). It is never bundled, never part of
the shipped vcpkg manifest or cache, and no shipped module depends on it.
