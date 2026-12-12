# ADR 0015: AI edition: CLIP ViT-B/32 int8 via ONNX Runtime, stored embeddings, cosine search

- **Status:** Accepted (Stretch; search quality of the int8 variant confirmed when the AI feature
  is designed)
- **Date:** 2026-12-12

## Context
ADR 0002 bundles one CLIP model and ONNX Runtime in the AI edition, adding "roughly 150–350 MB".
Tagging must be part of the scan (REQ-AI-02), search any English word or phrase with no fixed
list (REQ-AI-04), order results by relevance if possible (REQ-AI-05), never write near originals
(REQ-AI-03), and fit the AI first-scan limits (10,000 in 48 min, 50,000 in 4 h; about 288 ms per
photo) on a 2-core computer.

## Decision
- **Model:** OpenAI **CLIP ViT-B/32** (MIT licence for code and weights), both encoders, about
  151 million parameters: about 600 MB in fp32, 300 MB in fp16, **150 MB in int8**.
- **Ship the int8 (dynamically quantised) ONNX export** of both encoders, about 150 MB. It is the
  only variant that is fast on an old CPU (ONNX Runtime's CPU support for fp16 is limited) and it
  sits at the low end of ADR 0002's 150–350 MB. If fixtures show its search quality is not good
  enough, the fallback is fp16 weights (about 300 MB, still inside ADR 0002's range).
- **Runtime:** **ONNX Runtime Java** (MIT), CPU execution provider, 2 intra-op threads; its native
  library is bundled and loaded via `onnxruntime.native.path`, not unpacked.
- **Tags are embeddings.** Each photo's image embedding (512 floats) is stored in `embeddings.db`.
  No words are stored, so there is no fixed list.
  - Each embedding is keyed by photo ID (ADR 0007).
  - Each records the staleness fingerprint of the file it came from, and the model version.
  - An embedding is remade when the photo is edited (same photo, changed file).
  - It is deleted when the photo becomes missing or is forgotten.
  - It is remade when a missing photo comes back. The same file gives the same embedding, so the
    photo's tags are as they were (REQ-SCAN-32), without paying to store embeddings of photos
    that may never return.
  - Orphans are pruned at startup after a repair.
- **Search:** CLIP's byte-pair tokenizer (vocabulary bundled; our own small tokenizer, tested
  against reference token lists), text embedding, cosine similarity with every stored embedding in
  memory, results above one fixed "good match" level, **ordered by similarity** (relevance is
  provided, so REQ-AI-05's date-order fallback is not used).
- The embedder is a `PhotoAnalyzer` stage in the scan, reusing the pixels decoded for the preview.

## Alternatives considered
- **fp32 export (about 600 MB):** best quality but over ADR 0002's size range, and slowest.
- **Pre-computed fixed tag list:** against "no fixed list".
- **Larger CLIP models:** several times slower on an old CPU.
- **Vector index library:** brute force over 50,000 × 512 floats takes tens of milliseconds.

## Consequences
- AI edition installer grows by about 150 MB plus ONNX Runtime.
- Estimated about 80 to 125 ms of one core per photo for the image encoder, inside the doubled
  limit (HLD 6.5).
- A model change bumps the embeddings' model version, and the next startup check recomputes them.
