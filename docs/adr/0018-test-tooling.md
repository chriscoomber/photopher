# ADR 0018: Test tooling

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
CLAUDE.md fixes JUnit 5, kotlin.test and MockK. The HLD's test strategy also needs coroutine time
control, Compose UI tests, and a way to generate a large, realistic photo library with varied
photo details (HLD 7.4) without real user photos. CI runs on Windows only.

## Decision
- **kotlinx-coroutines-test** (Apache-2.0, part of kotlinx.coroutines) for virtual time and test
  dispatchers.
- **Compose Multiplatform UI testing** (`org.jetbrains.compose.ui:ui-test`, Apache-2.0) with the
  JUnit-independent `runComposeUiTest` entry point, so UI tests run under JUnit 5.
- **Apache Commons Imaging** (Apache-2.0) in the dev-only `tools:perf-dataset` module, to write
  EXIF details into generated JPEGs. Never shipped. (Also the likely EXIF rewriter for the EDIT
  stretch feature, decided then.)
- No screenshot-comparison library for now: layout is checked by bounds and clipping assertions at
  1024 × 640 in both text sizes and both contrasts.

## Alternatives considered
- **Turbine** for Flow tests: convenient, but kotlinx-coroutines-test covers the need.
- **Screenshot tests (for example Roborazzi):** need golden images per font and platform; can be
  added later by ADR.
- **Real photo corpus for the large library:** licensing and size make it impractical; synthetic
  pictures decode at the same cost.

## Consequences
- The perf dataset generator is a small dev tool with its own unit tests.

## Amended (CHG-01, 2026-12-12)
There is no CI. The tests run on the development machine, on Windows only (HLD 7.6). The tooling
choices stand.

## Amended (2026-12-15)
- The generated library includes HEIC without an encoder: the generator copies one committed HEIC
  template and patches each copy's Exif date, make and model in place at the same length, with a
  small box reader of its own (HLD 7.4). No library is added.
- The pictures don't need to look real. They get photo-like texture so file and preview sizes are
  representative, and they replace the owner-provided "realistic set" for the disk budget check.
- Every generated file is made on demand outside the repository and never committed.
