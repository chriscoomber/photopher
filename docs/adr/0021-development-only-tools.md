# ADR 0021: Development-only tools: an HEVC encoder for the fixture maker, and the one-off CLIP export

- **Status:** Proposed (Step 4a for the walking skeleton; owner approves at the gate). The x265
  fallback below is **pending the owner's explicit approval** (ADR 0003).
- **Date:** 2026-12-15

## Context
Two things the project must make need tools outside the CLAUDE.md stack:

- **HEIC files.** The tests need committed HEIC fixtures, the walking skeleton bundles a HEIC
  sample, and the generated library copies one committed HEIC template (HLD 7.4). Making a HEIC
  needs an HEVC encoder. The shipped libheif is decode-only (ADR 0009), and an outside HEIC would
  need a licence on ADR 0003's list that the owner vouches for.
- **The CLIP image encoder file.** The AI edition bundles the int8 ONNX export of OpenAI's CLIP
  ViT-B/32 (ADR 0015). It is about 150 MB, so it is not committed. Making it from OpenAI's
  published weights (MIT) needs Python with PyTorch, onnx and onnxruntime, once per machine.

Neither tool ships, links into shipped code or runs in the app. ADR 0003 governs what the app
bundles and links; it still matters here because the files these tools produce are committed or
bundled.

## Decision
- **Both tools run only on the development machine.** They are never bundled, never part of the
  shipped vcpkg manifest or cache, and no shipped module's runtime classpath or `natives\` folder
  includes them. The build checks (HLD 6.13: licences, exact native file set, edition contents)
  keep proving that for the shipped side.
- **Files they produce are the project's own (MIT):** the fixtures, the bundled samples, the HEIC
  template and the exported, quantised model. An encoder's or exporter's licence does not pass to
  what it produces. The model keeps OpenAI's MIT licence for the weights; the notice lists it
  (ADR 0015).
- **HEVC encoder for the fixture maker:**
  - a **separate vcpkg build of libheif with an HEVC encoder plugin**, in its own manifest and
    local cache, apart from the shipped decode-only build (ADR 0009, amended);
  - the encoder is **kvazaar** (BSD-3-Clause since v2.0, on ADR 0003's list), through libheif's
    `WITH_KVAZAAR` plugin. Whether vcpkg's libheif port exposes a kvazaar feature is unverified; an
    **overlay port** in the repository, pinned like the main manifest, is acceptable;
  - **x265 (GPL-2.0) is the fallback only** if kvazaar can't be built on the development machine
    or the files it makes don't decode with the shipped libheif and libde265. GPL is outside ADR
    0003's default list, so using x265 needs the **owner's explicit approval** first; until then it
    is not used;
  - only the fixture maker loads it. The fixture maker's code is development-only and its output is
    committed, so the encoder is needed only when those files are made again.
- **One-off CLIP export** in `tools/clip-export/` (not a Gradle module): Python with PyTorch
  (BSD-3-Clause), onnx (Apache-2.0), onnxruntime (MIT) and OpenAI's CLIP package (MIT), at pinned
  versions. It exports and quantises the image encoder into the local model cache. The build
  checks the file against a SHA-256 pinned in the repository and stops with a message pointing to
  the export's instructions when it is missing or different.
- Both download only at build time on the development machine, like Gradle and vcpkg. The app
  never does (REQ-NFR-OFF-01).

## Alternatives considered
- **A HEIC from outside the project:** the owner would have to find one under an allowed licence
  and vouch for it; it couldn't be remade with other pixels or Exif.
- **x265 as the first choice:** simpler (vcpkg's libheif port offers an x265 feature), but GPL needs
  the owner's approval, and kvazaar does the job under BSD.
- **Windows' own HEIF encoder (WIC with the HEVC Video Extensions):** not installed everywhere,
  not scriptable from the build without more native code, and a paid extension on some machines.
- **A published third-party ONNX export of CLIP:** its own licence and provenance would need the
  owner's check, and it might not match the int8 variant ADR 0015 names.
- **Committing the model file:** about 150 MB in Git history for every model change.

## Consequences
- The development machine needs Python and the pinned packages once for the export, and the
  encoder build only when fixtures are remade (HLD 7.6).
- "A clean checkout builds both editions in one command" holds after the one-off model export has
  been run on that machine.
- The export's bytes are not guaranteed identical between runs; a lost cache means a deliberate
  update of the pinned checksum.
- HEVC is patent-encumbered (ADR 0009). The encoder is used privately to make test files; nothing
  that encodes HEVC ships.
- The Python packages pull further packages of their own. They are not reviewed one by one, because
  nothing from them ships; only the model's own licence chain (OpenAI, MIT) reaches the installer.
