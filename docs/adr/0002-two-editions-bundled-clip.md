# ADR 0002: Two editions, with AI tagging via a bundled CLIP model

- **Status:** Accepted
- **Date:** 2026-12-10

## Context
AI tagging (e.g. "cat", "holiday") is a stretch goal and must run offline. A CLIP model can
tag with free-text labels, which suits holiday-style tags that fixed-label classifiers can't
produce. CLIP adds roughly 150–350 MB to the install. We considered letting users download and
link their own models through a generic "model pack" format. The owner chose not to spend effort
on that for now.

## Decision
Ship **two editions** from the same codebase:
- **Photopher**: no AI tagging and no model.
- **Photopher with AI**: bundles one CLIP model and ONNX Runtime to run it.

No user-supplied or alternative models.

## Alternatives considered
- **User-linked model packs** (manifest + ONNX files, an adapter per model family): flexible,
  but more design and testing work than the stretch goal justifies today.
- **One edition, always bundling CLIP:** simpler release, but a much bigger download for users
  who don't want AI.
- **Fixed-label classifier (e.g. MobileNet):** tiny, but can't produce tags like "holiday".

## Consequences
- The build produces two installer variants. The HLD must define how AI code is included or
  excluded (e.g. a Gradle flag or separate module).
- The tagging code should sit behind an interface, so the no-AI edition simply lacks an
  implementation. This also keeps the door open to user-linked models later.
- Model choice (which CLIP variant) and its licence are decided when the AI feature is designed.
