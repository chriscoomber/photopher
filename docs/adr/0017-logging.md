# ADR 0017: Logging: SLF4J with Logback to local files

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
Developers and the owner need diagnostics (skipped files, lock timings, unexpected errors)
without any network reporting (REQ-NFR-OFF-01) and without unbounded disk use.

## Decision
Use the **SLF4J** API (MIT) with **Logback** (EPL-1.0 / LGPL-2.1 dual) as the backend, configured
by a bundled `logback.xml` to write rolling files in app data `logs\` (size-capped, a few files of
a few MB). An uncaught exception handler logs and ends the failed job. Nothing reads or shows logs
in the UI.

## Alternatives considered
- **java.util.logging:** no dependency, but a clumsier API and file rotation configuration; most
  JVM libraries already log to SLF4J, so their messages would be lost or need a bridge.
- **Log4j 2:** heavier, and no benefit here.

## Consequences
- Library log output (for example from SQLDelight's driver or FileKit) lands in the same files.
- Logs may contain file paths of the user's photos; they stay on the user's computer.
