# Photopher: instructions for every agent

Photopher is an offline desktop app for finding, browsing and sorting the photos already on
a user's computer. It tracks photos where they are. It never moves or reorganises them.

**Read `docs/process.md` before doing anything.** It defines the steps, which agent does
what, and the clean-room rule about which documents you may read.

## Where things are

| Path | Contents |
|---|---|
| `docs/00-brief.md` | Owner's brief + Step 0 decisions |
| `docs/01-requirements.md` | Requirements (Step 1) |
| `docs/02-ux/` | UX flows and HTML mockups (Step 2) |
| `docs/02-ux/visual/` | Visual style guide and polished mockups (Step 2b) |
| `docs/03-hld.md` | High-level design + test strategy (Step 3) |
| `docs/changes.md` | Changes to the frozen requirements and UX baseline (wins over them) |
| `docs/04-features.md` | Feature slice definitions (Step 4) |
| `docs/lld/` | Low-level designs for F00–F02 (history only; later features have none, see `docs/process.md` §1) |
| `docs/adr/` | Architecture decision records |
| `docs/perf/` | Measured performance runs (the owner's `perfReport` output) |
| `.claude/agents/` | Agent role definitions |

## Process rules

- Respect the clean room: read only the inputs your step lists in `docs/process.md`.
- Limit any search over `docs/` to the files your step may read (an include list or glob), so
  decision logs and other out-of-bounds files never show up in results.
- Never invent an answer to a gap in your inputs. Return it as an open question, marked
  **blocking** or **deferred** (`docs/process.md` §2, step 4).
- If something about the process itself got in your way, add a **Process suggestions** section
  to your final report. For each suggestion give: what to change, why (what went wrong or was
  awkward in this step), and the expected benefit. Keep these apart from open questions, which
  are about the product. Never change the process yourself: the owner decides
  (`docs/process.md` §6).
- Stop at review gates. The owner reviews every step before it merges.
- Branches: `step-<n>-<name>` or `feature/Fnn-<name>`. Never commit to `main` directly;
  merge only after owner approval. **Never push.**
- Requirement/feature IDs (`REQ-…`, `UX-…`, `Fnn`) appear in documents only, **never in code,
  comments or test names**.
- **ID register.** Each kind of ID has its own prefix, so any document can cite any ID without
  ambiguity. Before inventing a new kind of ID, pick a prefix not listed here and add it to this
  table in your output (the owner approves it at the gate). Once code exists, a new prefix
  also needs its pattern (and a matcher test) in the source rule that keeps IDs out of code.

  | Prefix | Meaning | Defined in |
  |---|---|---|
  | `REQ-<AREA>-nn`, `REQ-NFR-<AREA>-nn` | Requirement | `01-requirements.md` |
  | `OQ-nn` | Requirements open question | `01-requirements.md` |
  | `UX-nn` | User flow | `02-ux/ux.md` |
  | `S-nn` | Screen | `02-ux/ux.md` |
  | `D-nn` | Dialog | `02-ux/ux.md` |
  | `M-nn` | Message, bar or banner | `02-ux/ux.md`; from M-35, `changes.md` |
  | `T-nn` | UX trade-off | `02-ux/ux.md` |
  | `Q-nn` | UX open question | `02-ux/ux.md` |
  | `V-Dnn` | Visual decision | `02-ux/visual/style-guide.md` |
  | `V-Tnn` | Visual trade-off | `02-ux/visual/style-guide.md` |
  | `V-Unn` | Minor UX change made in visual design | `02-ux/visual/style-guide.md` |
  | `C-…` | HLD component | `03-hld.md` |
  | `HQ-nn` | HLD open question | `03-hld.md` |
  | `CHG-nn` | Change to the frozen baseline | `changes.md` |
  | `Fnn` | Feature slice | `04-features.md` |
  | `ADR NNNN` | Architecture decision record | `docs/adr/NNNN-title.md` |

## Product principles

- **The user is non-technical** (think: the owner's mum). Plain words, big obvious controls,
  no jargon, no surprises.
- **Clarity first, polish second.** When you trade polish for clarity, say so explicitly in
  your output so the owner can decide.
- **Offline, always.** No network calls of any kind at runtime: no telemetry, update checks or
  downloads.
- **Originals are sacred.** Never move, rename, modify or delete a user's original file except
  through an explicit user action that the user confirms (e.g. "apply edit in place").
  Copies go to the app-managed folder, never next to the original.

## Tech stack

Kotlin · Compose Multiplatform (Desktop) · Gradle (Kotlin DSL) · kotlinx.coroutines ·
SQLite via SQLDelight · metadata-extractor · JUnit 5 / kotlin.test · MockK.
AI edition only: ONNX Runtime + CLIP.

Adding any other library needs an ADR, and must be a well-known library used in the way its
documentation shows. Allowed licences: MIT, Apache-2.0, BSD, EPL, LGPL, other permissive
licences (zlib, libpng, IJG, FreeType, ICU/Unicode, ISC, BSL-1.0), public domain, and GPL with
the Classpath Exception (e.g. the bundled Java runtime). No other GPL/AGPL without the owner's
explicit approval (ADR 0003).

## Coding rules

1. **Readable first.** Name things so the code explains *what*. Comment the *why* wherever it
   isn't obvious to a human reader.
2. **KDoc at boundaries.** Every public class, interface and important function gets KDoc
   saying what it is for, its contract and any threading or side-effect behaviour.
3. **One role per class.** Small classes with a clear single responsibility. If a class name
   needs "And" or "Manager" to describe it, split it.
4. **Data classes for data.** Use `data class` for values, `value class` for typed IDs/wrappers,
   and `sealed interface` for closed sets of states or results.
5. **Let codegen/annotations remove boilerplate.** E.g. SQLDelight for queries,
   `@Serializable` for serialised settings. Don't hand-write what a standard tool generates.
6. **Composition over inheritance.** Prefer interfaces plus constructor-injected collaborators.
   No abstract base-class hierarchies. Subclass only when a framework requires it.
7. **No hidden global state.** Pass dependencies through constructors. Wire them in one place
   (the composition root at app startup).
8. **Unsurprising library use.** Use libraries idiomatically. No clever wrappers around them
   unless they isolate a boundary we need to test or swap.
9. **Errors are explicit.** Expected failures (unreadable file, missing folder) are modelled as
   results or states, not swallowed exceptions.

## Testing rules

- Every class containing logic has unit tests.
- Test names describe behaviour, using backtick names:
  `` `skips folders it has no permission to read` ``. In Java, put the same name in
  `@DisplayName`.
- `@Test` functions return `Unit` (Java: `void`); JUnit silently skips any other. A source rule
  checks this.
- Tests never touch real user folders. Use temp directories and fixture images under
  `src/test/resources`.
- UI composables keep logic in testable state holders. Composables themselves stay thin.
