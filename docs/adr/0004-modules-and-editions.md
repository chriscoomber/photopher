# ADR 0004: Gradle modules and how the two editions are built

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
ADR 0002 asks for two editions from one codebase, with the AI code behind an interface so the
standard edition "simply lacks an implementation". CLAUDE.md asks for single-role components,
interfaces at boundaries that need testing, and one composition root. The standard edition must
contain no AI model and no AI features (REQ-AI-01).

## Decision
- Split the code into Gradle (Kotlin DSL) modules whose dependencies point inwards:
  `core` (domain, pure rules, ports) ← `services`, `data`, `media`, `platform`, `ai`; `ui`
  depends on `core` and `services`.
- **`app-shared`** holds the one composition root (C-Root) and the window bootstrap. It takes an
  `EditionFeatures` value: the list of `PhotoAnalyzer`s the scan runs, and an optional
  `PhotoSearch`.
- **`app-standard`** and **`app-ai`** each hold only a `main` that builds its `EditionFeatures`
  (empty and null, or the CLIP embedder and search) and calls `app-shared`, plus its installer
  configuration (Compose `nativeDistributions`). Only `app-ai` depends on `ai`. Nothing is
  duplicated between them except installer settings that must differ (name, upgrade code, heap
  limit).
- The UI shows search only when a `PhotoSearch` is present.
- A build check asserts that the standard edition's distribution contains no ONNX Runtime library
  and no model file.

## Alternatives considered
- **One module with a Gradle property that switches source sets:** fewer modules, but the edition
  difference would be hidden in build logic and not enforced by the compiler.
- **Runtime plug-in discovery (ServiceLoader):** more indirection than two editions need.
- **Feature flag in one binary:** the standard edition would still ship the AI code and model.
- **Composition root duplicated in each `app-*` module:** two copies of the wiring to keep in step.

## Consequences
- The compiler stops `core` and `services` from using UI, storage or OS code directly.
- Every edition-specific behaviour must come through a port, which keeps "behave identically
  apart from AI" (REQ-AI-01) visible.
- Two installer configurations to maintain.
