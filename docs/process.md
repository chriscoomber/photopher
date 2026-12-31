# Development Process

Photopher is built in **layered steps**. Each layer is written by a dedicated agent that sees
**only the layer(s) above it**: the *clean-room* approach. If a downstream agent can't do
its job from its inputs, that is a defect in the upstream document. The fix goes upstream, not
into a guess.

```
Brief ──▶ Requirements ──▶ UX ──▶ Visual ──▶ HLD (+ test strategy) ──▶ Feature slices
                                                                          │
                              ┌───────────────────────────────────────────┘
                              ▼   (per feature)
                         Build the feature: HLD additions + tests + code (one agent)
                                                    │
                                                    ▼
                                      Developer docs, User docs
```

---

## 1. Steps, agents and inputs

The "Reads" column is the clean-room contract. An agent reads **only** those documents, plus
`CLAUDE.md`, which every agent gets automatically.

| Step | What | Agent (`.claude/agents/`) | Reads | Writes |
|---|---|---|---|---|
| 0 | Clarify the brief and process | *(owner + main session)* | n/a | `docs/00-brief.md`, this file, `CLAUDE.md`, agents, ADRs |
| 1 | Requirements | `requirements-analyst` | `00-brief.md` | `docs/01-requirements.md` |
| 2 | UX design | `ux-designer` | `01-requirements.md` | `docs/02-ux/` (flows + HTML mockups) |
| 2b | Visual design | `visual-designer` | `01-requirements.md`, `02-ux/` | `docs/02-ux/visual/` (style guide + polished mockups) |
| 3a | High-level design | `architect` | `01`, `02-ux/`, `docs/adr/` | `docs/03-hld.md`, new ADRs |
| 3b | Test strategy | `architect` | as 3a | section of `03-hld.md` |
| 4 | Define feature slices | `feature-planner` | `01`, `02-ux/`, `changes.md`, `03-hld.md`, `docs/adr/`, the database schema files (`*.sq`) | `docs/04-features.md` |
| 4a | Build feature *Fnn*: HLD additions, code, all automated tests | `feature-builder` | *Fnn* in `04-features.md`, the `03-hld.md` sections it needs, `02-ux/` items by ID (see below), `changes.md`, `docs/adr/`, `docs/perf/`, existing code | `03-hld.md`, `src/…`, tests |
| 5 | Developer docs | `tech-writer` | `03-hld.md`, code | `README.md`, `CONTRIBUTING.md`, `docs/dev/` |
| 6 | User docs | `tech-writer` | `02-ux/`, `changes.md`, the running app | `docs/user/` |
| any | Pre-review check | `reviewer` | the step's inputs + output + `CLAUDE.md` (for a feature, see §2 step 5) | findings (in chat) |

**Models.** Each agent's frontmatter sets its model. The `feature-builder`, `architect`,
`feature-planner` and the requirements and design agents run on Opus; the `reviewer` and
`tech-writer` run on Sonnet. The main session uses `Explore` on Haiku for lookups ("list every
place M-34 is cited") rather than reading documents itself.

**How a feature is built (step 4a).** From F03 on, one `feature-builder` agent builds the whole
feature in one session: it adds to the HLD, writes the unit tests and then the code, writes the
other automated tests, and runs everything. This replaces the earlier split (architect for HLD
additions, LLD writer, test author, implementer), which cost too many tokens: every agent
started cold, re-read the same large documents, and passed work on through a long LLD.

- **No LLD.** The code and its KDoc are the detailed design. The LLDs in `docs/lld/` for F00–F02
  are kept as history; no step reads them.
- **Read by section and by ID.** The builder reads the HLD's contents and then only the sections
  it needs, and looks up the UX items the feature cites (and what they cite) by ID, applying the
  `CHG-…` entries that touch them. It doesn't read either end to end.
- **Which document wins.** `docs/02-ux/` (as amended by `changes.md`) wins for wording,
  behaviour and look; the HLD wins for architecture; the builder decides code structure. If UX
  and HLD conflict, the builder raises it. It doesn't pick one.
- **"Left to the LLD."** Where the HLD, a feature section or an ADR leaves a choice to the LLD,
  the builder now makes it and lists it as an assumption.
- **Tests first, in the same agent.** For each class with logic, the builder writes its unit
  tests before its code and sees them fail (for a new class, failing to compile counts). This
  keeps the habit of TDD; what is lost is an independent test author who never sees the code.
- **Assumptions are written down.** The builder's report lists every decision a reader of the
  HLD and the feature section couldn't predict, one line each. The main session copies the list
  into the merge commit. Assumptions that later features depend on also go into the HLD.
- **Quiet builds.** The builder and the reviewer send Gradle and test output to a log file and
  read only the result, the errors and the failing tests, never the full log. Test counts and
  skip reasons come from the test result files.
- **Stop early when the design shifts.** The builder stops and reports before writing code if
  the feature forces a change to an existing HLD decision or ADR, or it has a blocking question.
  Otherwise there is one gate, at the end.

**Existing code is always readable** by downstream agents. Once written, the code is the source
of truth for what exists. Upstream *documents* outside an agent's "Reads" column are off limits.

> **Honest caveat:** the clean room is enforced by the agents' instructions, not by tooling.
> An agent with a `Read` tool *could* open any file. The `reviewer` flags invented scope
> (anything with no upstream ID behind it); it doesn't audit where knowledge came from.
> To keep out-of-bounds files (decision logs, other steps' documents) out of search results,
> agents limit any search over `docs/` to the files their step may read (an include list or
> glob).

---

## 2. How a step runs

**The main session's role.** The session the owner types into is the owner's liaison. It
delegates steps, relays questions and keeps the process moving, and it has two standing duties:

- **Agents decide within their remit; the main session triages.** Step agents make the calls
  that are theirs to make (e.g. a UX detail the requirements leave open) and list them. No
  upstream agent decides what a downstream agent may decide. At a gate the main session brings
  the owner requirement changes, product decisions and anything risky, and summarises in-remit
  decisions briefly instead of asking about each one.
- **Push back on the owner.** Before passing an owner suggestion or decision downstream, the
  main session weighs it against the product principles and its cost to the design. It says
  plainly where it disagrees or sees a simpler option, with a recommendation, before or as it
  acts. The owner still decides.

1. **Fresh session.** Start each feature (and each earlier step) in a new Claude Code session
   in this folder, so its context is clean. `CLAUDE.md` loads automatically. Every turn re-sends
   the whole conversation, and after a break of more than an hour none of it is cached, so a
   session that runs on across features gets dearer with every message. Fix rounds and the gate
   for the same feature stay in its session.
2. **Branch.** The main session creates a branch: `step-<n>-<name>` (e.g. `step-1-requirements`)
   or `feature/Fnn-<name>` for step 4a.
3. **Delegate.** The main session hands the step to the named agent, giving it only the
   inputs listed above. Every **revision brief** includes a "what changed" list: the upstream
   IDs added, changed, withdrawn or retired since the agent's last round, because agents
   without a shell can't diff the files themselves. Where a brief conflicts with an earlier
   owner instruction, the brief says which one wins.
   A **step 4a brief** may continue the same `feature-builder` agent for fix rounds (it keeps
   its context, so it doesn't re-read its inputs); a new agent is started only for a new
   feature.
   **Quote, don't just cite.** When the HLD (step 4a) or a feature section (step 4) leaves a
   choice to the builder by citing a requirement, it quotes the rule itself with its ID, because
   the feature builder can't read the requirements.
4. **Questions go back to the owner.** Agents can't talk to the owner directly. If an input is
   insufficient, the agent stops and returns its **open questions**, and the main session asks
   the owner. Agents never invent answers.
   Decisions inside an agent's own remit (e.g. UX details the requirements leave open) are not
   gaps: the agent makes them and lists them in its output. At the gate the main session uses
   its judgement on which of those, and which open questions, the owner needs to see.
   **Blocking or deferred.** The agent marks each open question **blocking** (it can't produce
   a sound output without an answer) or **deferred** (it can be decided when the feature that
   needs it is built, with real behaviour to look at). The main session brings only blocking
   questions to the gate. Deferred questions go into `04-features.md` under the feature where
   they matter (the feature planner places them; before Step 4 exists, the main session keeps
   them for it) and are answered while that feature is built. The feature builder may promote a
   deferred question to blocking if it turns out to affect the architecture.
   Agents may also return **process suggestions** (see §6).
   **Agents never stage or commit**; the main session commits. When agents work in parallel,
   the main session checks what is staged (`git diff --cached --stat`) before every commit, so
   each commit holds only its own changes.
5. **Pre-review.** The `reviewer` agent checks the output against its inputs and `CLAUDE.md`.
   The main session has the step's agent fix what it finds. **For a feature, the reviewer runs
   once, on the diff** (`git diff main...HEAD`), before the first gate. It reads the diff, the
   feature's section, the UX items the feature cites, the HLD sections the diff touches and
   `CLAUDE.md`, not every document. The main session's brief includes the builder's assumptions
   list in full, so the reviewer can check it. It doesn't run again after fix rounds.
   **Small changes skip the agent and the reviewer.** A wording fix, a single value or a
   cross-reference that doesn't change behaviour is made by the main session directly; the
   owner sees it in the gate diff. When an upstream change only renames values whose places
   the upstream agent has already listed, the downstream revision may be a short patch of just
   those places rather than a full pass.
   **Unproven until built.** A design decision that rests on a build tool's or third-party
   package's detailed behaviour is marked so, and the feature builder tries it first, before
   code is built on it.
6. **Review gate (owner).** The main session stops and asks the owner to review the branch's
   diff. The owner comments in chat, the agent addresses the comments, and the cycle repeats
   until the owner approves.
   - **One round per gate.** The main session gathers all feedback for a round (the owner's
     answers and comments, and the reviewer's findings) and sends it to the agent as a single
     message, not piece by piece. Where the reviewer has findings that need an owner decision,
     the main session asks the owner first and sends both together.
   - **Light checks between rounds.** The `reviewer` does one full pre-review before the
     first gate. For document steps it does one more just before the owner's final approval;
     for a feature it doesn't (the main session checks the fixes and that the build and tests
     are green). On the rounds in
     between, the main session checks only that the agent applied the round's feedback and
     that the document's IDs are unique and its cross-references resolve. The reviewer stays
     a separate agent so that its check is independent of the main session, which has seen
     everything.
   - **A small library for the next builder.** For a feature's owner check, the main session also
     leaves a small throwaway library in the check's folder under `build/owner-check/`: a few made
     pictures in `pictures`, beside an `appdata` that tracks only that folder. The next builder starts
     the app on a copy of it. The check itself may use another library, such as the 10,000 photos.
7. **Merge.** On approval, the main session commits and merges into `main` (`--no-ff`, so each
   step stays visible as one unit in history). **Only the owner pushes** to GitHub.

---

## 3. Conventions for documents

- **IDs live in documents only.** Requirements (`REQ-SCAN-01`), UX flows (`UX-03`), features
  (`F07`) and HLD components reference each other by ID, so we can check coverage:
  - every requirement lands in at least one feature;
  - nothing appears downstream without an upstream reason.
- **One prefix per kind of ID.** The ID register in `CLAUDE.md` lists the prefixes in use; a
  step that invents a new kind of ID adds its prefix there.
- **Code and tests never mention these IDs.** Code describes behaviour, not where the
  behaviour came from.
- **Write for a competent reader.** Documents assume the developer already knows Kotlin, Gradle,
  Compose and the chosen libraries. Explanations for the owner happen in conversation, not in
  the docs.
- **Specs say what is true now; history goes in a decision log.** Each source-of-truth
  document (`01-requirements.md`, `02-ux/ux.md`, `02-ux/visual/style-guide.md`) states only
  the current design, with a one-line reason where the reason matters. Review history
  (revision notes, round-by-round decisions "for the owner to check", closed questions,
  "was X, now Y") goes in its decision log beside it: `01-requirements-decisions.md`,
  `02-ux/ux-decisions.md`, `02-ux/visual/style-decisions.md`. **Decision logs are never an
  input to another step**, even where a step reads the folder they sit in; only the document's
  own agent and the owner read them.
- **Frozen baseline; later changes recorded once.** Since Step 3 merged, `01-requirements.md`
  and `02-ux/` (with `visual/` and the mockups) are a frozen baseline. When a later step changes
  something they say (e.g. a requirement found too onerous at design time), the owner approves
  a short entry in `docs/changes.md` (`CHG-nn`) and the baseline is not edited. An entry that adds
  a control also gives the words of any message it shows (with an `M-nn`) and what the user sees
  after pressing it, or says "left to the feature planner". `changes.md`
  wins over the frozen documents and is an input wherever they are. `03-hld.md` is not frozen:
  the architect keeps updating it as features land. A revision brief lists the `CHG-…` entries
  that touch the IDs the step uses. Steps 1, 2 and 2b run again only for a **re-baseline**: the
  owner asks for the frozen documents to be updated in one pass (e.g. before user docs) and the
  entries folded in.
- **Retired IDs.** An ID that is withdrawn, retired or closed is never reused. Each spec
  (including `03-hld.md`) keeps a one-line "Retired: …" list of such IDs, with no "was …"
  text and no copy of the old design; the history is in the decision log.
- **Traceability runs upstream.** A document cites the IDs of the documents above it, never
  those below it (e.g. requirements never cite `UX-…`).
- **Record decisions as ADRs.** Any significant or hard-to-reverse choice (framework, library,
  storage format) gets a short ADR in `docs/adr/NNNN-title.md`: context, decision,
  alternatives, consequences.
- **Developer docs grow per feature** (KDoc + HLD updates). Step 5 stitches them into
  README/CONTRIBUTING.

---

## 4. Tests first

The F02 trial split step 4c between a test author and an implementer. From F03 on, the feature
builder writes each class's unit tests before its code, in the same session (§1, "How a feature
is built").

---

## 5. Feature 0: walking skeleton

The first feature slice is a **walking skeleton**: the smallest end-to-end app that proves
the toolchain on Windows. It includes a window, the database, reading one photo's metadata,
showing one thumbnail (including a HEIC), and building installers (both editions). There is no
CI: the build, tests and installers run on the development machine.

The second slice is the **performance baseline**. It runs the performance dataset generator and
reports real timings for 10,000 photos (first scan, startup rescan, previews) in both editions,
so the owner sees real numbers before feature planning relies on the HLD's estimates. Real
features build on both.

**Build first, then plan in small batches.** Step 4 writes the full feature list at one line
per feature (so every requirement is still covered) but details only F00 and the next two or
three features. F00 and F01 are built and merged before any more features are detailed; after that,
the feature planner details the next two or three just before they are built, using what the
built ones showed.

**Planned ahead of the build.** Where a section relies on a feature that isn't built yet, the
planner marks it "check when Fnn is built". After each merge, before the next feature starts, the
main session checks only those lines and the next section's scope against what was built. It makes
small corrections itself and sends anything larger to the feature planner. The sections are not
detailed again.

**Design up front only what is costly to change later**: the data model, photo identity, the
"originals are sacred" guarantee and module boundaries (already in the HLD and ADRs). Edge
cases, wording and unusual folder types are settled when they show up in a running build.

macOS and Linux are not built or tested: we have no way to test them. The design must still
not rule them out (REQ-NFR-PLAT-07), so the HLD keeps them in mind and the code keeps
platform-specific parts behind clear boundaries.

---

## 6. Suggesting changes to the process

Any agent, and the main session, may suggest a change to this process: to a step, an agent's
role, a document convention, or `CLAUDE.md`. Examples: a missing input that kept causing open
questions, a step that would work better split or merged, a check the reviewer should make.

- **How.** The agent adds a short **Process suggestions** section to its final report: what to
  change, why (what went wrong or was awkward in this step), and the expected benefit. Keep
  suggestions separate from open questions: open questions are about the product, suggestions
  are about how we work.
- **Never act on it yourself.** An agent doesn't edit this file, `CLAUDE.md` or
  `.claude/agents/` to apply its own suggestion, and doesn't change how it works in the current
  step because of it.
- **The main session relays.** It passes each suggestion to the owner at the next review gate,
  with its own view (agree, disagree, or needs discussion).
- **The owner decides.** Approved changes are made by the main session on their own commit
  (`Process: …`), so process history stays easy to find. Rejected suggestions are dropped.
