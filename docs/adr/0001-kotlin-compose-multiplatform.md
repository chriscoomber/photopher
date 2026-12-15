# ADR 0001: Kotlin with Compose Multiplatform for Desktop

- **Status:** Accepted
- **Date:** 2026-12-10

## Context
Photopher is a desktop app. Windows is required; macOS and Linux are wanted if they come cheaply.
It must install once and run fully offline. The owner's language preference, in order, is:
Kotlin, Rust, Java, JavaScript, Python, C++. The owner already knows Gradle but not Compose.

## Decision
Use **Kotlin** with **Compose Multiplatform (Desktop)**, built with **Gradle (Kotlin DSL)**,
and packaged with the Compose Gradle plugin's native distributions (`.msi`, `.dmg`, `.deb`).
These bundle a Java runtime, so users install nothing else.

## Alternatives considered
- **Rust + Tauri:** the UI would be HTML/JS, so the project would use two languages.
- **Rust + egui / Slint:** less mature for an image-heavy, virtualised grid UI.
- **Kotlin/Java + JavaFX:** viable, but an older UI model that transfers less to other work.
- **Electron (JS):** large footprint, and lower on the owner's language list.

## Consequences
- One codebase targets Windows, macOS and Linux. CI can build and test all three.
- Full access to JVM libraries (metadata-extractor, SQLite JDBC, ONNX Runtime Java).
- The owner learns Compose along the way. Explanations happen in conversation, not in the
  design docs.
- Installers are larger than a native app (~80–120 MB with the runtime). The owner accepts this.
- HEIC decoding has no built-in JVM support and needs a library. To be decided by ADR during
  the HLD, and proven in the walking skeleton.

## Amended (CHG-01, 2026-12-12)
There is no CI. "CI can build and test all three" no longer applies: builds and tests run on the
development machine, on Windows only (HLD 7.6). The one codebase still keeps macOS and Linux
possible (HLD 6.12).
