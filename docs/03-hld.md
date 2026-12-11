# Photopher: high-level design and test strategy (Step 3)

> **What this document is.** How Photopher is built: its parts, what each part owns, how the
> parts talk, what is stored where, which threads do what, and how it is tested. It is built
> from `docs/01-requirements.md`, `docs/02-ux/` (including `visual/`) and the ADRs in
> `docs/adr/`. It states the current design. Class-level detail belongs in the per-feature LLDs
> (`docs/lld/`).
>
> **IDs.** Components are `C-…` (section 2). Requirements (`REQ-…`), UX items (`UX-nn`, `S-nn`,
> `D-nn`, `M-nn`, `T-nn`), visual items (`V-…`) and ADRs are cited by their own IDs. Open
> questions are `HQ-nn` (section 11); an ID is never reused.

## Contents

1. Context
2. Components: 2.1 Modules · 2.2 Component diagram · 2.3 Component catalogue · 2.4 Ports
3. Data model
4. Key runtime flows
5. Threading and concurrency
6. Cross-cutting concerns: 6.1 Errors and Photopher's own failures · 6.2 Backup and repair ·
   6.3 Logging · 6.4 Settings · 6.5 Performance · 6.6 Disk use · 6.7 Editions · 6.8 Visual
   style and the shared theme · 6.9 Words and languages · 6.10 Offline and files stored only
   online · 6.11 Safety of originals · 6.12 Platforms
7. Test strategy
8. Traceability: requirements to components
9. Decisions deferred to stretch features
10. ADR index
11. Open questions

---

## 1. Context

Photopher is a single desktop process. Everything it touches is on the user's own computer.

```mermaid
flowchart LR
    user([The user])
    subgraph pc[The user's computer]
        app[Photopher process<br/>JVM + Compose window]
        tracked[(Tracked local folders<br/>user's originals, read-only to the app)]
        copies[(Photopher copies folder<br/>Stretch: EDIT)]
        appdata[(App data folder<br/>catalog, backup, previews, settings, logs)]
        os[OS services<br/>folder picker, clipboard, file-change<br/>notifications, device removal, accessibility<br/>settings, known folders, file attributes]
        others[Other programs<br/>email, documents, Explorer]
    end
    installer[[Installer .msi<br/>two editions]]

    user -- mouse, keyboard --> app
    app -- window --> user
    installer -- installs once --> app
    app -- reads, never writes* --> tracked
    app -- writes edited copies --> copies
    app -- reads and writes --> appdata
    app <--> os
    others -- change files in --> tracked
    others -- paste from --> os
```

\* The only writes in a tracked folder are the Stretch "change the original" action after the
user confirms, including its one hidden temporary file (REQ-EDIT-05, REQ-NFR-SAFE-01, 02).

| Outside party | What crosses the boundary | Direction |
|---|---|---|
| The user | Clicks, keys, the window, folder choices | both |
| Tracked folders | Directory listings, file attributes, file bytes, change notifications | in (read only) |
| App data folder | Catalog, its backup, preview store, settings, logs, AI embeddings | both |
| Copies folder (Stretch) | New edited copies | out |
| OS clipboard | A picture (or, Stretch, a video file) | out |
| OS folder picker | The chosen folder | in |
| OS device notifications | "This drive is about to be removed" | in |
| OS accessibility settings | High contrast on/off, text larger than standard, fewer animations | in |
| OS known folders | Places of Pictures, Desktop, Downloads | in |
| Installer | The app, its Java runtime, native libraries, AI model (AI edition), country data, licence notice | in, once |
| Network | **Nothing, ever** (REQ-NFR-OFF-01) | none |

Photopher works with **local folders only**. Folders kept in sync with an online service are not
supported; the one related behaviour is a safety net: a file the OS marks as stored only online
is never opened and is treated as absent (REQ-SCAN-30, 6.10).

---

## 2. Components

### 2.1 Modules

Gradle modules keep dependencies pointing inwards and leave the AI code out of one edition
(ADR 0004).

| Module | Holds | May depend on |
|---|---|---|
| `core` | Domain types, pure rules (classifier, grouping, ordering, path keys), **ports** (interfaces at boundaries) | Kotlin stdlib, kotlinx.coroutines (types only) |
| `services` | Application services: scan pipeline, work queue and scan lock, change intake, library snapshot, albums, tracking, review, photo access, settings and appearance, failure reporting, startup repair | `core` |
| `data` | SQLite catalog and preview store (SQLDelight), backup, settings file, app data locations, session marker | `core` |
| `media` | Metadata reading, image decoding (Skia, libheif), preview making, country lookup | `core` |
| `platform` | File system gateway, online-only probe, file watcher, reachability, device removal, OS integrations (Windows implementations; portable stubs for macOS and Linux) | `core` |
| `ui` | Theme, UI kit, strings, screens and their state holders, navigation, selection, messages, input gate, key routing | `core`, `services` |
| `ai` | CLIP model, tokenizer, embedder, embedding store, search (AI edition only) | `core` |
| `app-shared` | The composition root and window bootstrap shared by both editions | all except `ai` |
| `app-standard`, `app-ai` | One `main` and one installer configuration per edition; each builds its `EditionFeatures` and calls `app-shared` | `app-shared` (`app-ai` also `ai`) |
| `tools:perf-dataset` | Generator for the large test library (never shipped) | `core` |

```mermaid
flowchart TB
    appStd[app-standard] --> shared[app-shared]
    appAi[app-ai] --> shared
    appAi --> ai
    shared --> ui & services & data & media & platform
    ui --> services --> core
    data --> core
    media --> core
    platform --> core
    ai --> core
```

### 2.2 Component diagram

```mermaid
flowchart TB
    subgraph UI[ui]
        Shell[C-Shell]
        Gate[C-InputGate]
        Keys[C-KeyRouting]
        Screens["Screens: C-WelcomeUi, C-BrowseUi, C-PhotoUi,<br/>C-FullWindowUi, C-AlbumUi, C-FoldersUi, C-SettingsUi,<br/>C-ReviewUi, C-Dialogs, C-SearchUi*, C-EditUi*"]
        Nav[C-Nav]
        Sel[C-Selection]
        Msg[C-Messages]
        After[C-AfterLock]
        ThumbCache[C-ThumbCache]
        Theme[C-Theme]
        Kit[C-Kit]
        Strings[C-Strings]
    end
    subgraph SV[services]
        WQ[C-WorkQueue]
        Scan[C-Scanner]
        Intake[C-ChangeIntake]
        Lib[C-Library]
        Track[C-Tracking]
        Albums[C-Albums]
        Review[C-Review]
        PA[C-PhotoAccess]
        Share[C-Share]
        Prefs[C-Prefs]
        Appear[C-Appearance]
        Fail[C-Failures]
        Repair[C-Repair]
        Edit[C-Edit*]
    end
    subgraph CO[core]
        Domain[C-Domain]
        Classifier[C-Classifier]
        Grouping[C-Grouping]
    end
    subgraph DA[data]
        Dirs[C-AppDirs]
        Cat[C-CatalogDb]
        Backup[C-Backup]
        Session[C-SessionMarker]
        TS[C-ThumbStore]
        SF[C-SettingsFile]
    end
    subgraph ME[media]
        Meta[C-Metadata]
        Dec[C-Decoder]
        Heif[C-Heif]
        TM[C-ThumbMaker]
        Country[C-Country]
    end
    subgraph PL[platform]
        Files[C-Files]
        Online[C-OnlineOnlyProbe]
        Watch[C-Watcher]
        Reach[C-Reach]
        Known[C-KnownFolders]
        Look[C-SystemLook]
        Picker[C-FolderPicker]
        Clip[C-Clipboard]
        Inst[C-Instance]
    end
    subgraph AI["ai (AI edition only)"]
        Embedder[C-Embedder]
        ClipModel[C-ClipModel]
        Tok[C-Tokenizer]
        EmbDb[C-EmbeddingDb]
        Search[C-SemanticSearch]
    end
    Root[C-Root] -.wires.-> UI & SV & DA & ME & PL & AI

    Screens --> Kit --> Theme
    Screens --> Strings
    Shell --> Gate & Keys & Msg
    Screens --> Nav & Sel & Msg
    After --> Nav & Sel & Msg
    Screens --> ThumbCache --> TS
    Screens --> Grouping
    Gate --> WQ
    After --> WQ
    Screens --> Lib & Track & Albums & Review & PA & Share & Prefs
    Fail --> Msg
    Theme --> Appear
    Appear --> Prefs & Look
    Prefs --> SF
    WQ -. runs jobs via JobRunner .-> Scan & TM & Edit
    WQ -. ensureWatched .-> Intake
    Intake --> Watch & Reach & Scan
    Intake -. submits jobs .-> WQ
    Track -. submits jobs .-> WQ
    Track --> Cat & Picker & Known & Files
    Scan --> Files & Meta & Classifier & TM & Country & Cat
    Files --> Online
    Scan -. analyzer stage .-> Embedder
    TM --> Dec & TS
    Dec --> Heif
    PA --> Dec & Files
    Share --> PA & Clip
    Cat -. change sets .-> Lib
    Albums --> Cat
    Review --> Cat & TM & Dec
    Repair --> Cat & Backup & Session & SF
    Embedder --> ClipModel & EmbDb
    Search --> ClipModel & Tok & EmbDb
    Screens -. AI edition .-> Search
    Edit --> PA & Files
```

`*` Stretch. Solid arrows mean "calls". "Submits jobs" is a send on the shared lock-job channel
(5), so the work queue and the components that feed it do not depend on each other. Most arrows
into `data`, `media` and `platform` go through a port interface defined in `core` (2.4).

### 2.3 Component catalogue

Each component has one responsibility. Interfaces are indicative and settled in the LLDs.

#### core

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Domain** | The shared vocabulary. | `PhotoId`, `FolderId`, `AlbumId` (value classes); `PathKey` (value class, see 3.2); `PhotoSummary`; `FolderNode`; `ShowBy`; `GroupKey` (sealed); `Verdict` (Photo, LeftOut, NotPhoto); `ReadResult` problems (sealed: Unreachable, Damaged, NotAllowed, Absent); `Appearance`; `LockKind`; `LockJob` (sealed); `AppFailure` (sealed) | — |
| **C-Classifier** | Decide whether an image file is a photo or a non-photo image (REQ-SCAN-07). Pure, best effort. | `classify(facts: ImageFacts): Verdict` | C-Domain |
| **C-Grouping** | Turn a library snapshot into what one level of My photos shows, for any Show by: group tiles (name, photo count including sub-groups, collage photo IDs, left-out and not-a-photo counts, full folder place), the level's own photos, loose photos with their reason. Owns the fixed ordering (REQ-GROUP-09), the folder hide rule, chain combining **at every level including the top level** (REQ-GROUP-04, 05, 11, REQ-SCAN-27: a tracked `Phone backup` holding only `DCIM › Camera` is one top-level tile "Phone backup › DCIM › Camera"), the copies-folder exception, and "nearest level that still exists". Pure, cached per snapshot version. | `level(snapshot, showBy, key)`; `photoSequence(snapshot, showBy, key, part)`; `nearestExisting(...)`; `breadcrumb(...)` | C-Domain |

#### services

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-WorkQueue** | The **scan lock**. Takes lock jobs from the lock-job channel and runs them **one at a time** through the matching `JobRunner`; before a job that looks at folders it asks `WatchControl` to make sure those roots are watched (so no change is missed during the job); publishes the lock state; emits what changed when a job ends. Merges ChangesNoticed jobs that queue up. Knows nothing of how a job does its work. (ADR 0012) | `lockState: StateFlow<LockState>`; `outcomes: SharedFlow<LockOutcome>` | lock-job channel (receive side), `List<JobRunner>`, `WatchControl` port |
| **C-Scanner** | Bring the catalog in line with the tracked folders: walk, compare with the catalog, read details of new and changed files, classify, make previews, run edition analyzers, remove what has gone. Also offers a **read-only diff** (no lock, no writes) used to decide whether a change needs a lock. Idempotent and resumable. Implements the `JobRunner` for FirstScan, StartupCheck, FolderAdded, ChangesNoticed, ReachableAgain. | `reconcile(scope, progress): ScanResult`; `diff(scope): ScopeDiff` | ports: `FileSystemPort`, `MetadataReader`, `ThumbnailMaker`, `CountryLocator`, `CatalogReader`, `CatalogWriter`, `List<PhotoAnalyzer>`; C-Classifier |
| **C-ChangeIntake** | The **one owner of "something changed while running"** and of **reachability**. Starts and stops watches for tracked, reachable roots (implements `WatchControl`); buffers file-change events at all times, including during a lock; debounces them into dirty folders; runs `C-Scanner.diff` on them and submits a ChangesNoticed job **only if something really changed**; receives reachability changes, records them through the catalog writer (so C-Library shows photos faded or normal), and submits ReachableAgain when a root comes back. | implements `WatchControl.ensureWatched(roots)`; sends to the lock-job channel | `FileChangeSource`, `ReachabilitySource` ports; C-Scanner (diff); `CatalogWriter` |
| **C-Library** | The in-memory, read-only **library snapshot**: every photo's summary, the folder tree with per-folder counts, tracked roots and their reachability. Built from the catalog at startup; then changed **only** by applying the catalog writer's change sets; republished at most every 300 ms during a lock and at once otherwise. | `snapshot: StateFlow<LibrarySnapshot>` | `CatalogReader`, catalog change sets |
| **C-Tracking** | Which folders are tracked: suggestions (Pictures, Desktop, Downloads where they exist, REQ-SCAN-02), add checks (already tracked, inside a tracked folder, top of a drive), stopping (impact report), the copies folder always tracked (Stretch). **Holds a folder picked during a lock** and submits it when the lock ends (ux.md 3.4). | `suggestions()`, `checkAdd(path)`, `add(path)`, `stopImpact(folder)`, `stop(folder)` | `KnownFolders`, `FolderPicker`, `FileSystemPort`, `CatalogWriter` ports; lock-job channel; C-WorkQueue (lock state); C-Library |
| **C-Albums** | Create, rename, delete albums; add and take out photos; name rules; undo. | `create`, `rename`, `delete`, `add(photos, album): AddResult`, `takeOut`, `undo`, `checkName` | `CatalogWriter`; C-Library |
| **C-Review** | Left-out and not-a-photo lists per folder, marking, remembering choices (REQ-SCAN-20, 25, 28). Marking as a photo makes its preview straight away, with no lock (UX-10). | `leftOut(folder)`, `notPhotos(folder)` (Stretch), `apply(marks)`, `previewOnRequest(path)` | `CatalogWriter`, `ThumbnailMaker`, `ImageDecoder` |
| **C-PhotoAccess** | Load a photo for the large view, full window mode and the clipboard, the right way up, scaled to the size asked for; plain results when it can't. Prefetches previous and next. A photo whose file has become stored only online gets `Absent` and C-PhotoAccess asks C-ChangeIntake to check its folder now (6.10). | `load(id, maxSize): ImageResult` (Loaded, Unreachable, Damaged, Absent); `prefetch(ids)` | `ImageDecoder`, C-Library, C-ChangeIntake |
| **C-Share** | Copy a photo to the clipboard as a picture, at most 24 megapixels (larger photos are scaled down for the copy, 6.5); Stretch: a video as its file. | `copy(id): CopyResult` | C-PhotoAccess, `Clipboard` port |
| **C-Prefs** | The user's settings and their rules (6.4). | `settings: StateFlow<Settings>`; `update(transform): SaveResult` | `SettingsFile` port |
| **C-Appearance** | The appearance in force (high contrast, larger text, fewer animations) from the user's choices and the computer's own settings (REQ-NFR-USE-11). | `appearance: StateFlow<Appearance>` | C-Prefs, `SystemAppearance` port |
| **C-Failures** | Turn Photopher's own failures into what the user sees (REQ-NFR-REL-01): disk full during a lock (M-25) or on a user action (M-26) or on its own work outside a lock (M-25 "no work stopped"), a lock job stopped by something unexpected (M-27), something Photopher can't carry on from (D-15), and at startup "stopped unexpectedly last time" (M-28) or "repaired" (M-29). Classifies exceptions and SQLite errors (disk full, damaged data, other). Keeps M-25 to one at a time. (6.1) | `report(failure: AppFailure)`; `classify(throwable): AppFailure` | C-Messages and C-Dialogs (through a `UserNotices` port), C-SessionMarker |
| **C-Repair** | At startup, before anything else reads app data: check the catalog and settings are undamaged; if damaged (or a repair was requested while running), restore from the backup; if undamaged, ask C-Backup to keep a new backup (a "clean start"). Reports the outcome for M-29. (6.2, ADR 0019) | `checkAndRepair(): RepairOutcome` (Clean, Repaired, NoUsableBackup) | C-CatalogDb, C-Backup, C-SettingsFile, C-SessionMarker |
| **C-Edit** (Stretch) | Pending edits, saving a copy, changing the original safely with its one hidden temporary file, and the startup check for an interrupted change (section 9). Implements the `JobRunner` for EditSaved and submits that job. | — | C-PhotoAccess, `FileSystemPort`, lock-job channel |

#### data

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-AppDirs** | Where Photopher keeps its own files, and where the copies folder is (ADR 0005). | `appData`, `catalogFile`, `backupDir`, `previewFile`, `settingsFile`, `logDir`, `nativeDir`, `copiesFolder` (Stretch) | — |
| **C-CatalogDb** | The SQLite catalog (SQLDelight). Owns schema and migrations. Implements `CatalogReader` and `CatalogWriter`. **The single writer**: every write runs on it, and after each committed transaction it emits a `ChangeSet` (photos added, changed, removed; folders; albums; verdicts; reachability, which is not stored) that C-Library applies. Disk-full and damaged-data SQLite errors come back as results. | SQLDelight queries behind the two ports; `changes: SharedFlow<ChangeSet>` | sqlite-jdbc, SQLDelight |
| **C-Backup** | Keep the backup of the catalog and settings taken at each clean start, and give it back for a restore. Never replaces the last good backup until the new one is complete. | `takeBackup(): BackupResult`; `latestUsable(): Backup?` (ready to keep more than one, OQ-44) | sqlite-jdbc (`VACUUM INTO`), C-AppDirs |
| **C-SessionMarker** | Tell whether the last run ended unexpectedly: a marker file created at start and removed at a normal close; also the "repair requested" marker written when damage is found while running. | `startSession(): LastRun` (Normal, StoppedUnexpectedly, RepairRequested); `endSession()`; `requestRepair()` | file in app data |
| **C-ThumbStore** | The preview store: one small square JPEG per photo, in its own SQLite file, through SQLDelight (ADR 0006). | `get(id)`, `put(id, pathKey, fingerprint, quality, bytes)`, `delete(ids)`, `staleFor(quality)`, `pruneNotIn(catalog)` | SQLDelight, sqlite-jdbc |
| **C-SettingsFile** | Read and write `settings.json` atomically (kotlinx.serialization); reports a damaged file to C-Repair instead of silently using defaults. | `load(): SettingsLoad` (Ok, Missing, Damaged), `save(settings): SaveResult` | kotlinx.serialization |

#### media

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Metadata** | Read a photo's own recorded details from bytes given by C-Files: date taken, camera, GPS, orientation, pixel size, classifier facts (REQ-BROWSE-04). Never uses file dates for the photo's date. | `read(source): MetadataResult` | metadata-extractor |
| **C-Decoder** | Decode a supported image to pixels, the right way up, optionally scaled down. JPEG, PNG, WebP through Skia; HEIC through C-Heif (ADR 0009). Format detected from bytes. Reads only through C-Files. | `decode(id or path, maxSize): DecodeResult` | Skia (Skiko), C-Heif, `FileSystemPort` |
| **C-Heif** | The HEIC boundary: decode HEIC **from bytes** (read by C-Files, never opening the path itself) through the bundled libheif, via the FFM API; uses the file's embedded thumbnail when large enough. | `decode(bytes, maxSize)` | libheif + libde265 (native, decode only), JDK FFM |
| **C-ThumbMaker** | Make one preview: decode at reduced size, orient, centre-crop to a square, encode JPEG at the size and quality for the current setting and display scale (6.6), store it. Implements the `JobRunner` for RemakePreviews. | `make(id, quality): ThumbResult` | C-Decoder, C-ThumbStore |
| **C-Country** (Should) | Country from a GPS position, offline: containing country, else closest (REQ-GROUP-08). | `countryAt(lat, lon)` | JTS, bundled Natural Earth data (ADR 0014) |

#### platform

Each is a port implementation. Windows has the real one; macOS and Linux have a portable stub
(6.12 gives the "how it could work" line REQ-NFR-PLAT-07 asks for).

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Files** | The **only** way the app reads the user's files. Lists directories (with each entry's size, modified time, hidden/system flags and online-only flag) without following links or junctions; reads attributes; opens files for reading. **Guards every open**: refuses paths outside the allowed places (tracked roots, the copies folder, app data; plus existence checks of suggested folders), and **asks C-OnlineOnlyProbe immediately before every open**, returning `Absent` for a file stored only online (REQ-SCAN-30). No component opens a user file any other way. | `FileSystemPort`: `list(dir)`, `attributes(path)`, `read(path): ReadResult<Bytes>`, `openStream(path): ReadResult<Stream>`, `exists(path)`, `isDriveRoot(path)` | JDK NIO, C-OnlineOnlyProbe |
| **C-OnlineOnlyProbe** | Tell, **from attributes only, never by opening**, whether a file is stored only online. Windows: `GetFileAttributesW` via FFM, checking `RECALL_ON_DATA_ACCESS`, `RECALL_ON_OPEN` and `OFFLINE`. The one identified place for this Windows-specific rule. Other platforms: always "on this computer". | `isOnlineOnly(path): Boolean` | JDK FFM (Windows) |
| **C-Watcher** | Deliver raw change events for watched roots. Windows: one recursive `WatchService` registration per root (`FILE_TREE`); for roots on removable drives, also listens for the OS "query remove" device notification and closes that root's watch so the drive can be ejected (ADR 0008). | `FileChangeSource`: `watch(root)`, `unwatch(root)`, `events: Flow<ChangeEvent>` | JDK `WatchService`, JDK FFM (device notifications) |
| **C-Reach** | Detect tracked roots becoming unreachable or reachable, by checking each root's existence every 3 seconds, and at once on a device-removal notification. Detection only: C-ChangeIntake owns the state. | `ReachabilitySource.changes: Flow<ReachChange>` | C-Files |
| **C-KnownFolders** | Find the Pictures, Desktop and Downloads folders that exist, including redirected ones (Windows `SHGetKnownFolderPath` via FFM). | `KnownFolders.suggested()`, `pictures()` | JDK FFM (Windows) |
| **C-SystemLook** | The computer's own appearance settings and their changes (Windows: `win.highContrast.on` desktop property, accessibility text scale, client-area animations). | `SystemAppearance.current: StateFlow<SystemLook>` | AWT, JDK FFM (Windows) |
| **C-FolderPicker** | The computer's own folder picker (ADR 0011). | `pickFolder(): Path?` | FileKit |
| **C-Clipboard** | Put a picture (Stretch: a file) on the clipboard. | `putImage`, `putFile` | AWT clipboard |
| **C-Instance** | Only one Photopher at a time; a second launch brings the running window to the front (ADR 0016; HQ-06). | `acquireOrSignal()`, `activationRequests` | file lock and wake file |

#### ui

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Theme** | The **one** source of every colour, type step, size, spacing, shape, elevation and motion value, in four combinations (6.8). | `PhotopherTheme(appearance)`; `Theme.*` CompositionLocals | C-Appearance |
| **C-Kit** | Shared controls in every state (style guide section 7). Screens build only from these. | composables taking kind + state + callbacks | C-Theme, Compose Foundation |
| **C-Strings** | Every word the user sees, in resources with generated accessors; plurals; number and date formats (6.9). | `Res.string.*`, `Formats` | Compose resources |
| **C-Shell** | The window frame: side bar, top bar or selection bar, content area, message area, the scan lock overlay (veil, busy sign at once, progress panel after about 1 s), window close handling (D-11 Stretch). | `ShellState` | C-WorkQueue, C-InputGate, C-KeyRouting, C-Messages, C-Kit |
| **C-InputGate** | Decide whether input is allowed: during a lock nothing works (controls, shortcuts, long-click, mouse back button), except the window's close button, D-11 (Stretch) and D-15. | `allows(input): Boolean`; modifier applied at the window root | C-WorkQueue, C-Dialogs |
| **C-KeyRouting** | Keyboard and mouse-button meanings by context (ux.md 4.2 rule 9): Escape order, arrows, Ctrl+C, mouse back button. | `route(event): Action?` | C-Nav, C-Selection, C-Dialogs |
| **C-Nav** | Where the user is: side bar section, My photos place and scroll positions, photo view source set and position, full window mode, Edit; Up versus Back. | `NavState` | C-Grouping, C-Library |
| **C-Selection** | The selection across groups, albums and search; undo of Stop selecting; pruning after a lock. | `SelectionState` | — |
| **C-Messages** | The message area rules of ux.md 3.5, including the order of M-25 to M-29 at the top of the stack and the hold-back in full window mode. | `MessagesState` | — |
| **C-AfterLock** | Apply a lock's outcome to the UI: frozen dialogs, removed open photo, nearest existing group, selection pruning, M-05, M-06, M-07, M-18, M-19, M-22. | `onOutcome(outcome)` | C-WorkQueue, C-Nav, C-Selection, C-Messages, C-Grouping |
| **C-ThumbCache** | In-memory LRU of decoded previews (bounded by bytes), loaded off the UI thread. | `preview(id)` | C-ThumbStore |
| **C-WelcomeUi** | S-01 (UX-01). | screen + state holder | C-Tracking, C-Prefs |
| **C-BrowseUi** | S-02 at any level and Show by (UX-06, UX-07, UX-28), banner M-08. | screen + state holder | C-Grouping, C-Library, C-Nav, C-Selection, C-ThumbCache |
| **C-PhotoUi** | S-03, both layouts (UX-08, UX-09). | screen + state holder | C-PhotoAccess, C-Share, C-Albums, C-Nav |
| **C-FullWindowUi** | S-11 with D-14 and M-23 (UX-29). | screen + state holder | C-PhotoAccess, C-Prefs, C-Nav |
| **C-AlbumUi** | S-04, S-05, D-01 to D-04 (UX-12 to UX-17). | screens + state holders | C-Albums, C-Selection |
| **C-FoldersUi** | S-06, D-07, D-08, D-10, D-13 (UX-04, UX-05, UX-19, UX-20). | screen + state holder | C-Tracking, C-Library |
| **C-SettingsUi** | S-07, D-09 (UX-22, UX-23, UX-30). | screen + state holder | C-Prefs, C-Appearance |
| **C-ReviewUi** | D-05, D-06 (UX-10, UX-11). | dialog + state holder | C-Review |
| **C-Dialogs** | One dialog at a time over a scrim; freezing during a lock; D-11 and D-15 as the only dialogs that open during a lock; D-15 above everything including full window mode. | `DialogHost` | C-WorkQueue, C-Kit |
| **C-SearchUi** (Stretch, AI) | Search box and S-08 (UX-24); present only if a `PhotoSearch` is provided. | screen + state holder | `PhotoSearch` port |
| **C-EditUi** (Stretch) | S-09, D-11, D-12 (UX-25 to UX-27). | screen + state holder | C-Edit |

#### ai (AI edition only)

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-ClipModel** | Run the bundled CLIP image and text encoders in ONNX Runtime (ADR 0015). | `imageEmbedding(pixels)`, `textEmbedding(tokens)` | ONNX Runtime |
| **C-Tokenizer** | CLIP's byte-pair tokenizer. | `tokenize(text)` | bundled vocabulary |
| **C-Embedder** | The scan's AI stage (`PhotoAnalyzer`): image embedding per new or changed photo (REQ-AI-02). | `analyze(photo, pixels)` | C-ClipModel, C-EmbeddingDb |
| **C-EmbeddingDb** | Embeddings in their own SQLite file (SQLDelight), loaded into memory for search; prunes embeddings of photos no longer in the catalog at startup. | `put`, `delete`, `pruneNotIn(catalog)`, `all()` | SQLDelight, sqlite-jdbc |
| **C-SemanticSearch** | Search by words: cosine similarity, fixed good-match level, best first (REQ-AI-04, 05). Implements `PhotoSearch`. | `search(text)` | C-ClipModel, C-Tokenizer, C-EmbeddingDb, C-Library |

#### app, build and tools

| ID | Responsibility | Depends on |
|---|---|---|
| **C-Root** | The composition root in `app-shared`: creates every component once, wires ports, creates the lock-job channel, runs the startup sequence (4.1), opens the window, shuts down cleanly. Edition `main`s pass `EditionFeatures` (analyzers, optional search). The only place that knows concrete classes. | everything |
| **C-Logging** | Local rotating logs; uncaught exception handlers feeding C-Failures (ADR 0017). | SLF4J, Logback |
| **C-Build** | Gradle build of both editions and their Windows installers, bundled runtime and native libraries placed so nothing is unpacked at runtime (ADR 0004, 0016). | Gradle, Compose plugin |
| **C-Licences** | Lists every bundled part with its licence, fails the build on a licence outside ADR 0003, checks the bundled native files match the curated list exactly, and checks the standard edition contains no AI parts (ADR 0016). | gradle-license-report |
| **C-CI** | Windows continuous integration (7.6). | — |
| **C-PerfData** | Dev-only large test library generator (7.4). | Apache Commons Imaging |

### 2.4 Ports

| Port | Implemented by | Why it is a port |
|---|---|---|
| `FileSystemPort` | C-Files | Temp folders and a recording fake in tests; the allowed-places and online-only guards live behind it. |
| `OnlineOnlyProbe` | C-OnlineOnlyProbe | Online-only files can't be made in CI; a fake marks files as online only. |
| `FileChangeSource`, `ReachabilitySource` | C-Watcher, C-Reach | Platform-specific; fakes drive change flows. |
| `WatchControl` | C-ChangeIntake | Lets the work queue ensure roots are watched before a job without depending on the intake. |
| `JobRunner` | C-Scanner, C-ThumbMaker, C-Edit (Stretch) | The work queue sequences jobs without knowing how each works. |
| `MetadataReader`, `ImageDecoder`, `ThumbnailMaker` | C-Metadata, C-Decoder, C-ThumbMaker | Library and native boundaries. |
| `CountryLocator` | C-Country (Should); "no country" until then | Optional feature. |
| `CatalogReader`, `CatalogWriter` | C-CatalogDb | Storage boundary; the writer is the single source of change sets. |
| `ThumbnailStore`, `SettingsFile`, `BackupStore`, `SessionMarker` | C-ThumbStore, C-SettingsFile, C-Backup, C-SessionMarker | Storage boundaries; failure cases are injected in tests. |
| `KnownFolders`, `FolderPicker`, `Clipboard`, `SystemAppearance` | platform components | OS boundaries. |
| `UserNotices` | C-Messages + C-Dialogs (through the UI layer) | Lets C-Failures (services) reach the UI without depending on it. |
| `PhotoAnalyzer`, `PhotoSearch` | C-Embedder, C-SemanticSearch (AI edition only) | Edition boundary (ADR 0002). |
| `Clock` | system clock | Timing rules tested in virtual time. |

---

## 3. Data model

### 3.1 What is stored where

All of Photopher's own data is in one app data folder outside every tracked folder
(REQ-NFR-DISK-02; ADR 0005): `%LOCALAPPDATA%\Photopher\` on Windows.

| File | Format | Owner | Holds |
|---|---|---|---|
| `catalog.db` | SQLite (WAL), SQLDelight schema with migrations | C-CatalogDb | Tracked folders, folders, image files and their details, user verdicts, albums, skipped items |
| `backup\catalog.db`, `backup\settings.json` | Compact SQLite copy, JSON copy | C-Backup | The app data as at the last clean start (REQ-NFR-REL-02; 6.2) |
| `previews.db` | SQLite, SQLDelight | C-ThumbStore | One square preview per photo (ADR 0006) |
| `embeddings.db` | SQLite, AI edition only | C-EmbeddingDb | One image embedding per photo |
| `settings.json` | JSON, kotlinx.serialization, written atomically | C-SettingsFile | Settings (6.4) |
| `logs\` | Rolling text logs | C-Logging | Diagnostics |
| `session.open`, `repair.requested` | Marker files | C-SessionMarker | Unexpected stop; repair needed |
| `instance.lock`, `wake` | Marker files | C-Instance | Single instance |
| `natives\` (in the install folder, not app data) | DLLs | C-Build | sqlite-jdbc, libheif, libde265, ONNX Runtime (AI), JNA (6.12) |
| `edit-journal.json` (Stretch) | JSON | C-Edit | An in-progress "change the original" (section 9) |

Both editions share the app data folder (ADR 0005). The **copies folder** (Stretch) is
`Pictures\Photopher copies` in the user's own Pictures folder.

### 3.2 Catalog entities

```mermaid
erDiagram
    TRACKED_FOLDER {
        int id PK
        text path "as given by the OS"
        text path_key UK "case key, see below"
        text kind "USER or COPIES"
        int added_at
    }
    FOLDER {
        int id PK
        text path
        text path_key UK
        int parent_id FK "null for a tracked root's own folder"
    }
    IMAGE_FILE {
        int id PK "PhotoId, AUTOINCREMENT"
        text path
        text path_key UK "identity of the photo"
        int folder_id FK
        int size_bytes "fingerprint part 1"
        int modified_at "fingerprint part 2, change detection only"
        text format "JPEG PNG HEIC WEBP"
        text auto_verdict "PHOTO or LEFT_OUT"
        text taken_at "local date-time as recorded, nullable"
        text camera_make "nullable"
        text camera_model "nullable"
        real latitude "nullable"
        real longitude "nullable"
        text country_code "nullable, Should"
        int width
        int height
        int orientation
        int details_version
    }
    USER_VERDICT {
        text path_key PK "kept when the folder stops being tracked"
        text verdict "PHOTO or NOT_PHOTO"
    }
    ALBUM {
        int id PK
        text name
        text name_key UK
        int created_at
    }
    ALBUM_PHOTO {
        int album_id FK
        int image_id FK "cascade delete"
        int added_at
    }
    SKIPPED_ITEM {
        text path_key PK
        text path
        text kind "FILE or FOLDER"
        text reason "DAMAGED or NOT_ALLOWED"
        int found_at
    }
    FOLDER ||--o{ FOLDER : contains
    FOLDER ||--o{ IMAGE_FILE : "directly holds"
    ALBUM ||--o{ ALBUM_PHOTO : has
    IMAGE_FILE ||--o{ ALBUM_PHOTO : "is in"
```

Rules the model carries (ADR 0007):

- **A photo is its path.** One row per original file, however tracked folders overlap
  (REQ-SCAN-12). A moved file is a removed row plus a new row, so it leaves its albums; a file
  changed in place keeps its row and albums (REQ-SCAN-10).
- **Path keys.** Paths are matched by `path_key`, computed in Kotlin by C-Domain's `PathKey`
  policy, not by SQLite's `NOCASE` (which folds only ASCII). Windows: every UTF-16 unit mapped
  with `Character.toUpperCase(char)` (simple case mapping, as NTFS compares names), no Unicode
  normalisation (NTFS does not normalise). macOS and Linux: the path unchanged. A unique index on
  `path_key` enforces one row per file.
- **Effective verdict**: Photo if in the copies folder; else the user's verdict; else the
  classifier's. Only photos get previews.
- **User verdicts** are keyed by path key and never deleted with the folder (REQ-SCAN-21).
- **Absent files are removed.** A file that is gone, is stored only online (REQ-SCAN-30), or
  lies in a hidden or system folder below a tracked root (REQ-SCAN-29) has no row; a known row
  for such a file is removed at the next check of its folder, exactly like a deleted file.
- **Unavailable is not stored.** Reachability is runtime state, carried in change sets. Rows of
  an unreachable root are untouched (REQ-SCAN-23).
- **Removing an image row** removes its album memberships (cascade), its preview and (AI) its
  embedding. `AUTOINCREMENT` keeps IDs from being reused in normal running; previews and
  embeddings also store the path key, so stale ones are found after a restore (6.2).
- **Skipped items** list what the last check could not read, for D-10. Hidden and system
  folders and online-only files are never skipped items.

### 3.3 In-memory state that is not persisted

| State | Owner | Lifetime |
|---|---|---|
| Library snapshot | C-Library | Process |
| Lock state | C-WorkQueue | Process |
| Root reachability | C-ChangeIntake (published through change sets) | Process |
| Buffered change events, dirty folders | C-ChangeIntake | Process |
| Folder picked during a lock | C-Tracking | Until the lock ends |
| Navigation, scroll positions | C-Nav | Process (Show by also in settings) |
| Selection, messages | C-Selection, C-Messages | Process |
| Pending edit (Stretch) | C-Edit | Edit session |

---

## 4. Key runtime flows

Sequence diagrams use commas, never semicolons, in messages.

### 4.1 Startup, repair and the startup check

```mermaid
sequenceDiagram
    autonumber
    participant Root as C-Root
    participant Inst as C-Instance
    participant Rep as C-Repair
    participant Sess as C-SessionMarker
    participant Bak as C-Backup
    participant Lib as C-Library
    participant Shell as C-Shell
    participant WQ as C-WorkQueue
    participant Fail as C-Failures
    Root->>Inst: acquireOrSignal()
    alt another Photopher is running
        Inst-->>Root: signalled, it comes to the front
        Root->>Root: exit
    end
    Root->>Sess: startSession()
    Sess-->>Root: last run Normal, StoppedUnexpectedly or RepairRequested
    Root->>Rep: checkAndRepair()
    alt catalog or settings damaged, or repair requested
        Rep->>Bak: latestUsable()
        Rep->>Rep: set damaged files aside, put backup in place
        Rep-->>Root: Repaired (or NoUsableBackup, see OQ-44)
    else undamaged (a clean start)
        Rep->>Bak: takeBackup()
        Rep-->>Root: Clean
    end
    Root->>Root: migrate schema, load settings, start appearance
    Root->>Lib: load snapshot from catalog
    Root->>Shell: open window, Welcome if not completed, else My photos at the top level
    Root->>WQ: send StartupCheck (if any folder is tracked)
    WQ->>Shell: lock on (busy sign now, panel after about 1 s)
    WQ->>WQ: ensureWatched(reachable roots), then run the scanner
    WQ-->>Shell: lock off, outcome
    Root->>Fail: report M-29 if Repaired, else M-28 if StoppedUnexpectedly
```

The window opens before the check, so the user sees their photos at once, greyed out under the
lock (UX-03). Notices after the check follow ux.md 3.5's order (M-29 instead of M-28, then M-05,
M-20).

### 4.2 Scanning a scope (first scan, startup check, folder added, changes noticed, reachable again)

```mermaid
sequenceDiagram
    autonumber
    participant WQ as C-WorkQueue
    participant Int as C-ChangeIntake
    participant Scan as C-Scanner
    participant Files as C-Files
    participant Meta as C-Metadata
    participant Cls as C-Classifier
    participant TM as C-ThumbMaker
    participant An as PhotoAnalyzer, AI only
    participant W as C-CatalogDb writer
    participant Lib as C-Library
    WQ->>Int: ensureWatched(roots in scope)
    Note over Int: events from now on are buffered
    WQ->>Scan: reconcile(scope)
    par walker on IO
        Scan->>Files: list folders in scope, no links followed
        Files-->>Scan: entries with size, modified time, hidden, system, online-only
        Scan->>Scan: skip hidden and system folders below the root
        Scan->>Scan: treat online-only files as absent
        Scan->>Scan: diff with catalog, new, changed, gone, unchanged
    and processors on CPU
        loop each new or changed supported file
            Scan->>Files: read(path), guarded
            alt Absent (became online-only) or Damaged
                Scan->>W: remove row, or record skipped item if damaged
            else bytes
                Scan->>Meta: read details
                Scan->>Cls: classify, unless a user verdict or the copies folder decides
                opt effective verdict is Photo
                    Scan->>TM: make preview
                    opt AI edition
                        Scan->>An: analyze(pixels already decoded)
                    end
                end
                Scan->>W: upsert row
            end
        end
    end
    Scan->>W: delete rows of absent files in reachable folders
    W-->>Lib: change sets, snapshot republished at most every 300 ms
    Scan-->>WQ: ScanResult
    WQ-->>Int: lock off, buffered dirty folders are diffed next
```

Notes:

- Unchanged files (same fingerprint, preview present at the current quality, embedding present
  in the AI edition) are not opened. Every listed file's online-only flag is read on every walk
  (an attribute read, never an open).
- The root a user picked is always scanned, even if hidden (REQ-SCAN-29).
- Writes are batched in transactions of a few hundred rows; closing mid-scan loses at most the
  current batch, and the next check finishes the work.
- A failure inside one file's processing becomes a skipped item (REQ-SCAN-11). A disk-full or
  unexpected failure of the job itself ends the lock with a `JobStopped` outcome, and C-Failures
  shows M-25 or M-27 (UX-31 A, B). What was committed stays.

### 4.3 Changes noticed while running

```mermaid
sequenceDiagram
    autonumber
    participant OS as OS file notifications
    participant Watch as C-Watcher
    participant Int as C-ChangeIntake
    participant Scan as C-Scanner
    participant WQ as C-WorkQueue
    participant After as C-AfterLock
    OS->>Watch: created, modified, deleted, renamed, attributes changed
    Watch->>Int: ChangeEvent(path)
    Int->>Int: ignore unsupported file types, mark parent folder dirty
    Int->>Int: wait for 1 s with no new events, at most 3 s, and for any lock to end
    Int->>Scan: diff(dirty folders), read-only, no lock
    alt nothing really changed
        Int->>Int: drop the dirty set, no lock
    else something changed
        Int->>WQ: send ChangesNoticed(dirty folders)
        WQ->>Scan: reconcile(dirty folders)
        Scan-->>WQ: ScanResult with removed photos, removed folders, skipped
        WQ->>After: outcome
        After->>After: removed open photo, pruned selection, nearest group, M-06, M-07, M-18, M-22
    end
```

A dirty folder is reconciled by listing it, so the result is right whatever the order or
completeness of OS events: a deleted sub-folder removes everything under it; a renamed folder is
a removed folder plus a new one; a folder that became hidden loses its photos; a file that became
stored only online (an attribute change) drops out. Overflow marks the whole root dirty. Folders
inside hidden or system folders are never reconciled. The debounce keeps each change within
REQ-SCAN-09's 10 seconds per photo, and the diff means a burst of irrelevant activity never
locks the window.

### 4.4 A drive unplugged and plugged back in

```mermaid
sequenceDiagram
    autonumber
    participant OS as OS device notifications
    participant Watch as C-Watcher
    participant Reach as C-Reach
    participant Int as C-ChangeIntake
    participant W as C-CatalogDb writer
    participant WQ as C-WorkQueue
    OS->>Watch: query remove for the drive holding root R
    Watch->>Watch: close R's watch so the drive can be ejected
    Reach->>Int: R unreachable (from the device notice or the 3 s check)
    Int->>W: record reachability R false, not stored
    W-->>W: change set, C-Library shows R's photos faded, banner M-08
    Note over Int: no lock, nothing is added or removed
    Reach->>Int: R reachable again
    Int->>W: record reachability R true
    Int->>WQ: send ReachableAgain(R), shown as a changes-noticed lock
    WQ->>Int: ensureWatched(R), then reconcile R
```

### 4.5 Previews coming into view

```mermaid
sequenceDiagram
    autonumber
    participant Grid as C-BrowseUi lazy grid
    participant Cache as C-ThumbCache
    participant TS as C-ThumbStore
    Grid->>Cache: preview(photoId) for each visible tile and collage cell
    alt in memory
        Cache-->>Grid: ImageBitmap
    else not in memory
        Cache-->>Grid: null, grey block (V-T07)
        Cache->>TS: get(photoId) on IO
        TS-->>Cache: JPEG bytes
        Cache->>Cache: decode with Skia, put in LRU
        Cache-->>Grid: ImageBitmap, state update
    end
    Note over Grid,Cache: tiles that scroll out of view cancel their pending loads
```

### 4.6 Going into groups and back

```mermaid
sequenceDiagram
    autonumber
    participant UI as C-BrowseUi
    participant Nav as C-Nav
    participant G as C-Grouping
    participant Lib as C-Library
    UI->>Nav: open group tile (GroupKey)
    Nav->>Nav: remember scroll position of this level
    Nav->>G: level(snapshot, showBy, key)
    G-->>Nav: GroupLevel, cached per snapshot version
    Nav-->>UI: place, level, breadcrumb with combined chains as one part
    UI->>Nav: Up, path part or Show by change
    Nav->>G: level(...), restore remembered scroll
    Lib-->>Nav: new snapshot, during or after a lock
    Nav->>G: level(...) again, nearestExisting(...) if the key is gone
```

### 4.7 Adding a folder

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as C-BrowseUi or C-FoldersUi
    participant Track as C-Tracking
    participant Pick as C-FolderPicker
    participant WQ as C-WorkQueue
    User->>UI: + Add a folder
    UI->>Track: pick()
    Track->>Pick: pickFolder()
    Pick-->>Track: path, or cancelled and nothing happens
    alt a lock is on when the picker returns
        Track->>Track: hold the choice until the lock ends, then continue
    end
    Track->>Track: checkAdd(path)
    alt AlreadyTracked
        UI->>User: D-13, no lock
    else WholeDrive
        UI->>User: D-07, Cancel tracks nothing
    end
    Track->>Track: store the tracked folder, M-26 if the disk is full
    Track->>WQ: send FolderAdded(path)
    WQ-->>UI: outcome with the summary for M-19
```

### 4.8 Stopping using a folder

C-Tracking computes the impact from the snapshot for D-08's variants. On confirm, one writer
transaction removes the tracked folder row, the image rows not under any remaining root (album
links cascade), folder rows and skipped items under it; user verdicts stay. Previews and
embeddings of removed rows go after the transaction. No folder is looked at, so no lock; the
change set updates the snapshot at once. A full disk means nothing changed and M-26.

### 4.9 Reviewing left-out images (no lock)

```mermaid
sequenceDiagram
    autonumber
    participant R as C-ReviewUi
    participant Rev as C-Review
    participant Dec as C-Decoder
    participant TM as C-ThumbMaker
    participant W as C-CatalogDb writer
    R->>Rev: leftOut(folder)
    R->>Rev: previewOnRequest(path) on Show
    Rev->>Dec: decode(path, fit preview pane), not stored, guarded read
    R->>Rev: apply(marks) on Close
    Rev->>W: store user verdicts, M-26 if the disk is full
    Rev->>TM: previews for images marked as photos, background, within 5 s
    W-->>R: change set, counts and notes update
```

If a lock starts while D-05 is open, the dialog freezes with its marks kept; after the lock,
rows for images that have gone are dropped and the marks apply on Close.

### 4.10 Opening a photo, stepping, full window mode

C-PhotoUi asks C-Grouping (or the album, or the search result) for the photo sequence and
C-PhotoAccess for the picture at the display size, with previous and next prefetched. Full window
mode reuses the sequence and position. The sequence is recomputed from each new snapshot.

If the file has become stored only online since the last check, C-Files returns `Absent` without
opening it. C-PhotoAccess reports `Absent`, the view shows "Loading…" (as for any picture not yet
read), and C-ChangeIntake checks that folder at once: the photo drops out like a deleted photo,
with the usual M-06 after the lock if it was open (REQ-SCAN-30; nothing about "online" is ever
shown). The same applies to Copy picture and Ctrl+C.

### 4.11 Copy to the clipboard

```mermaid
sequenceDiagram
    autonumber
    participant UI as C-PhotoUi
    participant Share as C-Share
    participant PA as C-PhotoAccess
    participant Clip as C-Clipboard
    UI->>Share: copy(photoId) from the button or Ctrl+C
    Share->>PA: load(photoId, at most 24 megapixels)
    alt Loaded
        Share->>Clip: putImage(the right way up)
        Share-->>UI: Copied, M-01
    else Unreachable or Damaged
        Share-->>UI: reason, button greyed with M-24, Ctrl+C shows M-11
    else Absent
        Share-->>UI: nothing copied, folder checked at once as in 4.10
    end
```

### 4.12 Appearance changes, preview quality, search, shutdown

- **Computer's appearance settings change**: C-SystemLook emits, C-Appearance combines with the
  user's choices, C-Theme recomposes the window in one frame, during a lock too.
- **Preview quality change**: D-09 confirms, C-Prefs saves, a RemakePreviews job runs C-ThumbMaker
  over every stale preview with progress. Interruption is finished by the next startup check.
- **Search (AI, Stretch)**: tokenize, embed, cosine similarity against the in-memory embedding
  matrix, keep above the fixed good-match level, order by score; re-run when the snapshot
  changes during a lock (ux.md 3.4).
- **Shutdown**: closing the window (allowed at any time) cancels the application scope: the scan
  stops, the open transaction rolls back, databases close, C-SessionMarker removes
  `session.open`, the instance lock is released. With an unsaved edit (Stretch), D-11 first.

### 4.13 Photopher's own failures

```mermaid
sequenceDiagram
    autonumber
    participant Src as Any service or job
    participant W as C-CatalogDb writer
    participant Fail as C-Failures
    participant UI as UserNotices (C-Messages, C-Dialogs)
    participant Sess as C-SessionMarker
    Src->>W: write
    W-->>Src: DiskFull
    alt inside a lock job
        Src->>Fail: report(DiskFull, lock kind), job ends
        Fail->>UI: M-25 with the lock-kind wording
    else a user action
        Src-->>Fail: report(DiskFull, user action), nothing changed
        Fail->>UI: M-26
    else Photopher's own work outside a lock
        Fail->>UI: M-25 no-work-stopped wording, once until OK
    end
    Src->>Fail: unexpected exception inside a lock job
    Fail->>UI: M-27, the lock ends, photos found so far stay
    Src->>Fail: damaged data found while running, or an error it can't carry on from
    Fail->>Sess: requestRepair() if data is damaged
    Fail->>UI: D-15 Photopher has to close, over everything
    UI-->>Fail: Close Photopher
    Fail->>Fail: close without removing session.open, so M-28 or M-29 shows next time
```

---

## 5. Threading and concurrency

kotlinx.coroutines throughout. No component starts its own threads, except libraries that manage
their own (Skia, ONNX Runtime, the JDK watch service) and C-Watcher's one message thread for
device notifications on Windows.

| Context | What runs there | Rule |
|---|---|---|
| **UI** (`Dispatchers.Main`, the AWT event thread) | Compose, all state holders | Never blocks; services are `suspend` and switch context themselves. |
| **IO** (`Dispatchers.IO.limitedParallelism(8)`) | Directory walking, attribute and online-only reads, file reads, preview store reads, settings, reachability checks, diffs | Bounded so a whole-drive scan can't flood the disk. |
| **CPU** (`Dispatchers.Default.limitedParallelism(3)` on the reference computer: hardware threads − 1, at least 1) | Decoding, scaling, encoding, libheif, large grouping computations | Leaves room for the UI. Each libheif decode has its own context. |
| **Writer** (one coroutine, `limitedParallelism(1)`) | Every write to `catalog.db`, `previews.db`, `embeddings.db`; emits change sets | Single writer: SQLite allows one, and change sets stay ordered. Reads use separate connections (WAL). |
| **Library** (one coroutine) | Applies change sets, publishes snapshots | The only mutator of the snapshot model. |
| **AI** (one coroutine; ONNX intra-op threads = 2) | CLIP inference | Shares the CPU budget (6.5). |
| **Work queue** (one coroutine) | Runs lock jobs one at a time | Never two locks at once. |
| **Change intake** (one coroutine) | Event buffering, debounce, diffs, reachability | Submits jobs; never blocks on the queue. |

**The lock-job channel.** C-Root creates one channel. C-WorkQueue receives from it; C-ChangeIntake,
C-Tracking, C-Root and C-Edit send to it. With `WatchControl` and `JobRunner` as ports, the work
queue depends on no component that feeds it.

**Pipeline and back-pressure.** walker → processors → writer, joined by bounded channels. The
walker runs ahead and gives the "about" total early; memory stays flat at 50,000 photos.

**One update path for the snapshot.** Every change the UI sees (scans, albums, verdicts, stopping
a folder, reachability) goes writer → change set → C-Library → new immutable snapshot. The UI
never sees a half-applied batch.

**The lock is a state, not a mutex.** C-InputGate and C-Dialogs read `LockState`. User actions
that write can only happen outside a lock because the UI doesn't offer them during one; they
still go through the single writer.

**Timing.** Busy sign and panel timing, debounce and reachability intervals use an injected
`Clock`, so tests run them in virtual time.

**Cancellation and failure.** One application scope with a `SupervisorJob`, cancelled on window
close. A failure in a job is caught at the job boundary and reported to C-Failures; it does not
cancel siblings.

---

## 6. Cross-cutting concerns

### 6.1 Errors and Photopher's own failures

- **Expected failures are values** (CLAUDE.md rule 9): `ReadResult` problems, `ImageResult`,
  `CopyResult`, `SaveResult` (Ok, DiskFull), `AddCheck`, `NameCheck`, `RepairOutcome`. The UI maps
  each to the ux.md wording.
- **Problems with the user's files** never stop a scan (REQ-SCAN-11): per-file failure boundaries
  turn them into skipped items (D-10, M-05).
- **Photopher's own failures** (REQ-NFR-REL-01) go to C-Failures, which classifies and routes
  them (4.13):

| Failure | Detected by | User sees | Can D-15 show before closing? |
|---|---|---|---|
| Disk full during a lock job | `SaveResult.DiskFull` (SQLite `SQLITE_FULL`, `IOException` with no space) | Lock ends, M-25 (wording by lock kind) | Not needed: Photopher carries on |
| Disk full on a user action | same | Change not made, M-26 | Not needed |
| Disk full on Photopher's own work outside a lock (preview after marking, the startup backup) | same | M-25 "no work stopped", once until OK | Not needed |
| Unexpected exception inside a lock job | job boundary | Lock ends, M-27 | Not needed: Photopher carries on |
| Unexpected exception in a user action or background service outside a lock | service boundary, coroutine exception handler | D-15 (state can't be trusted) | **Yes** |
| Exception during composition or in a UI event | Compose window exception handler | D-15, drawn in a fresh minimal composition in the same window (kit and strings only, no app state) | **Yes, best effort**; if that fails too, the app closes and M-28 shows next start |
| App data found damaged while running (`SQLITE_CORRUPT`, `SQLITE_NOTADB`) | C-CatalogDb result | D-15; `repair.requested` written; repaired at next start, then M-29 | **Yes** |
| `OutOfMemoryError` | uncaught handler | D-15 if memory allows | **Sometimes**; otherwise M-28 next start |
| Crash inside native code (libheif, ONNX Runtime, Skia), JVM fatal error, process killed, power loss | nothing at the time | Nothing at the time; M-28 (or M-29) next start, from `session.open` still present | **No** |
| App data found damaged at start | C-Repair | Repaired silently under the startup panel, then M-29 | Not needed |

- **Native code** is called on worker threads; error codes become `Damaged`. A native crash can't
  be caught in-process; it is covered by M-28 at the next start (UX-31 C2).
- **Damaged previews or embeddings** are not the user's data (REQ-NFR-REL-02 lists catalog,
  albums, verdicts, settings): the file is recreated empty and the startup check remakes it under
  the usual panel, with no notice.
- No failure affects an original (REQ-NFR-SAFE-01); nothing is sent anywhere (REQ-NFR-OFF-01).

### 6.2 Backup and repair

(REQ-NFR-REL-02, ADR 0019)

- **What**: `catalog.db` (folders, photos, verdicts, albums, skipped items) and `settings.json`.
  Previews and embeddings are derived data and are rebuilt instead.
- **Where**: `backup\` inside the app data folder, never in a tracked folder (REQ-NFR-DISK-02).
- **When**: at every **clean start**: after C-Repair finds the catalog passes SQLite's
  `quick_check`, opens with the expected schema family, and `settings.json` parses (or is
  missing on first use), and before schema migration and before anything changes this session.
- **How**: `VACUUM INTO` a temporary file in `backup\`, then an atomic rename over the previous
  backup; settings copied the same way. The previous backup is replaced only once the new one is
  complete, so there is always one usable backup after the first clean start.
- **Disk use**: about the catalog's size, compacted: about 5 MB at 10,000 photos and 25 MB at
  50,000. One backup is kept (C-Backup can keep more; see OQ-44).
- **Damage detection at start**: the catalog fails to open, `quick_check` is not "ok", or
  `repair.requested` is present; or `settings.json` exists but does not parse.
- **Restore**: damaged files are moved aside, the backup is copied into place, migrations run, and
  startup carries on as normal with the startup check (UX-31 D). Previews and embeddings whose
  `(id, path_key)` no longer match a catalog row are pruned. After the check, M-29.
- **No usable backup** (first start, or the backup damaged too): `RepairOutcome.NoUsableBackup`.
  This is **OQ-44**, still open with the owner. The design fits either answer: (a) start afresh as
  on first use (the damaged files are set aside, an empty catalog is created, the Welcome screen
  shows) with a notice to be designed by UX; or (b) C-Backup keeps several generations and C-Repair
  tries them newest first before falling back to (a). Only C-Backup's retention count and one UX
  notice change.
- **Unexpected stop detection**: `session.open` is created at start and removed at a normal close
  (including closing during a lock). If it is present at the next start, M-28 is due (or M-29,
  which covers both).

### 6.3 Logging

Local only (ADR 0017): SLF4J with Logback, rolling files in `logs\`. INFO for lock start and end
with counts and durations, WARN for skipped items, ERROR for unexpected failures with stack
traces. Nothing is ever sent anywhere and nothing in the UI shows logs.

### 6.4 Settings

One `@Serializable` `Settings` class in `settings.json`, written via a temporary file in app data
and an atomic move.

| Setting | Values | Default | Requirement |
|---|---|---|---|
| Preview quality | Smaller, Normal, Sharper | Normal | REQ-SETTINGS-01 |
| Show by | Folder, DateTaken, Camera, Country | Folder | REQ-BROWSE-03, REQ-SETTINGS-02 |
| Text size | FollowComputer, UserChoice(Normal / Larger) | FollowComputer | REQ-NFR-USE-07, 11 |
| High contrast | FollowComputer, UserChoice(Off / On) | FollowComputer | REQ-NFR-USE-08, 11 |
| Full window explanation | Show, DontShow | Show | REQ-BROWSE-11, REQ-SETTINGS-04 |
| Welcome completed | true / false | false | UX-01 |

Tracked folders and albums are in the catalog. A setting that can't be saved (disk full) is not
changed on screen, and M-26 is shown (UX-31 A2).

### 6.5 Performance

The reference computer is a mid-range laptop about 10 years old with **2 cores (4 threads)**, an
SSD and Windows 11. These are **estimates, to be confirmed in the walking skeleton** with the
generated library (7.4). "CPU ms" is time on one core; with 3 worker threads on 2 cores with
hyper-threading, about 2.3 cores' worth of work runs in parallel.

| Target | Design | Estimate | Assessment |
|---|---|---|---|
| Standard first scan: 10,000 in 24 min, 50,000 in 2 h = **144 ms per photo** (REQ-NFR-PERF-01, 05) | Header-only metadata; Skia (libjpeg-turbo); HEIC embedded thumbnails where large enough; 3 CPU workers | JPEG 12 MP about 150 CPU ms (decode, scale, encode, details), HEIC about 500; with 10% HEIC about 185 CPU ms, about **80 ms per photo** wall | **Achievable**, about 1.8× margin. Risk: 24 to 48 MP phone photos decode 2 to 4× slower; libjpeg-turbo scaled decoding, if Skiko exposes it, removes most of that (to check in the walking skeleton). |
| AI first scan: 10,000 in 48 min, 50,000 in 4 h = **288 ms per photo** | As above plus CLIP ViT-B/32 int8 sharing the CPU | Plus about 80 to 125 CPU ms, about **115 to 135 ms per photo** wall | **Achievable**, about 2× margin. |
| Startup check with few changes under 5 min (REQ-NFR-PERF-03) | Walk plus attributes (including the online-only flag) only; unchanged files not opened | 50,000 files: about **15 to 45 s** | **Achievable.** |
| No noticeable lag browsing, changing Show by (REQ-NFR-PERF-02) | In-memory snapshot at about 400 to 600 bytes per photo (20 to 30 MB at 50,000); linear grouping cached per snapshot version; lazy grids | Grouping 50,000: **tens of ms** | **Achievable.** |
| Previews within 5 s | Pre-made, memory LRU, `previews.db` on SSD | **under 100 ms** per screenful | **Achievable.** |
| Photo open within 10 s | Decode scaled to the view, neighbours prefetched | JPEG under 0.5 s, HEIC under 1.5 s | **Achievable.** |
| A change within 10 s per photo (REQ-SCAN-09) | 1 s debounce (at most 3 s), diff, then reconcile | About **2 to 4 s** for one photo | **Achievable.** |
| Memory at 50,000 (REQ-NFR-PERF-04) | Snapshot 20 to 30 MB; preview LRU 128 MB; at most 3 full pictures; clipboard copy capped at 24 MP (about 100 MB while copying); AI: embeddings 100 MB plus model about 150 MB | Heap limit 1 GB standard, 2 GB AI | **Achievable.** |

### 6.6 Disk use and preview sizes

Previews are square, centre-cropped JPEGs (ADR 0006). The edge in pixels follows the window's
display scale *s* at the time the preview is made, so each step differs visibly on a typical
100% to 150% laptop display, with a cap that keeps every step inside its budget whatever the
scale:

| Quality | Edge | JPEG quality | At 100% / 125% / 150% | Budget (REQ-NFR-DISK-01) | Expected average |
|---|---|---|---|---|---|
| Smaller | 120 × *s*, capped at 160 | 70 | 120 / 150 / 160 (a little soft at 150%) | 10.5 KB | about 5 to 8 KB |
| Normal | 180 × *s*, capped at 240 | 82 | 180 / 225 / 240 | 21 KB | about 12 to 18 KB |
| Sharper | 240 × *s*, capped at 360 | 90 | 240 / 300 / 360 | 63 KB | about 30 to 55 KB |

A display-scale change does not remake previews (no lock); new previews follow the new scale.
`previews.db` is vacuumed after RemakePreviews. The disk budget is checked by an automated test
(7.2); how sharp the steps look is not tested. Other app data at 50,000 photos: catalog about
25 to 50 MB (depending on free pages and the write-ahead log), its compacted backup about 25 MB,
embeddings about 100 MB (AI edition).

### 6.7 The two editions

(ADR 0002, ADR 0004)

- `app-ai`'s `main` passes `EditionFeatures(analyzers = [C-Embedder], search = C-SemanticSearch)`;
  `app-standard`'s passes `EditionFeatures(analyzers = [], search = null)`. Everything else is
  `app-shared`.
- C-Shell shows the search box only when a `PhotoSearch` is present; the first-scan panel's second
  line follows the same flag.
- The standard edition is built from a module graph without `ai`; C-Licences checks its
  distribution has no ONNX Runtime or model file (REQ-AI-01).
- Two Windows installers, each with its own upgrade code; shared app data; C-Instance keeps them
  from running together.

### 6.8 Visual style: one shared theme

The style guide's values become **one theme** that every screen uses (ADR 0013).

| Token group | Contents | Varies with |
|---|---|---|
| `PhotopherColors` | Every role in style guide 2.1, including the tints as gradient definitions | Normal / high contrast (section 3) |
| `PhotopherType` | Display to Small: size, fixed line height, weight; Segoe UI and fallbacks (4.1); tabular digits | Normal / larger text (4.2) |
| `PhotopherSizes` | Targets, paddings, icons, tick box, bars, text boxes, search box, photo view widths and switch points, dialogs, progress bar, full window strips and controls (5.2) | Normal / larger text |
| `PhotopherSpacing` | S1 to S7 (5.1) | Nothing |
| `PhotopherShapes` | Radii and border widths and styles by role (6.1, 6.2), dashed greyed-out edges in high contrast | Normal / high contrast |
| `PhotopherElevation` | Shadow levels 1 to 3 (6.3) | High contrast removes them |
| `PhotopherMotion` | Durations and easings (section 9), `reduced` flag | Fewer animations |

- `Theme.of(appearance)` builds the four combinations from two palettes and two size sets, written
  once, with the style guide's section numbers beside each group.
- `PhotopherTheme(appearance)` provides them through CompositionLocals at the window root. **Only
  C-Kit reads colours, type and sizes**; screens compose kit controls and use `Theme.spacing`.
  Controls take a kind and a state, never a colour or size. An appearance change redraws every
  screen in one frame (REQ-NFR-USE-11).
- The kit is built on Compose Foundation, not Material (ADR 0013).
- Larger text swaps tokens; Compose `fontScale` stays 1 (V-D16). Display scaling applies through
  density.
- **Enforcement**: a source-scan test fails on colours, font sizes or text styles outside the theme
  package, and on literal sizes outside the theme and kit; a test recomputes the style guide's
  contrast ratios from the tokens.

### 6.9 Words and languages

All user-facing text is in C-Strings' resources (plurals, placeholders); numbers and dates are
formatted for the language; country names come from resources keyed by ISO code. Adding a
language means adding one resource folder (REQ-NFR-USE-10). AI search is English (REQ-NFR-USE-09).

### 6.10 Offline and files stored only online

- No component opens a network connection (REQ-NFR-OFF-01). Single-instance signalling uses
  files, not loopback TCP (ADR 0016). Fonts are the system's; model and country data are bundled.
- A source-scan test fails on `java.net` socket, URL-connection or HTTP client types in
  first-party code; the owner's release check watches network activity (7.5).
- **REQ-SCAN-30 safety net, in one place**: C-OnlineOnlyProbe is the only code that knows the
  Windows attribute rule. C-Files consults it (a) for **every listed file on every walk**, so the
  scanner treats online-only files as absent (not shown, counted or reported), and (b)
  **immediately before every open**, whoever asks (scanner, C-PhotoAccess, C-Share, C-Review,
  C-Decoder, C-Heif, C-Metadata, C-Edit), returning `Absent`. There is no other way to open a user
  file. A known photo that becomes online-only is never opened; it drops out at the next check of
  its folder, which happens at once if the user tries to open or copy it (4.10), or through the
  attribute-change notification. Nothing in the UX mentions it. The copies folder is covered the
  same way.

### 6.11 Safety of originals

- **Read-only by construction**: C-Files has no write, move, rename or delete for tracked folders.
  The only writers of user-visible files are C-Edit's copy writer (copies folder) and in-place
  writer (Stretch, after D-12), each separately tested.
- **The one temporary file** (Stretch, REQ-EDIT-05, REQ-NFR-SAFE-02, 03): while a confirmed "change
  the original" runs, C-Edit writes the new picture to one hidden file in the photo's own folder,
  named so it is not a supported image type (for example `.~photopher-<id>.tmp`, hidden
  attribute set), then replaces the original with it in one atomic move. Its exact path is in the
  edit journal before it is created; it is deleted on completion or failure, and at the next start
  if the app stopped part-way. The scanner and watcher ignore it because of its type, so it never
  appears as a photo or a left-out image (UX-27 "the hidden working file").
- **Allowed places guard** and no following of links (REQ-SCAN-17).
- **Proven by test**: the before/after hash test (7.2).

### 6.12 Platforms

Windows 11 is the only platform built and tested; macOS and Linux can't be tested with the
project's equipment (REQ-NFR-PLAT-06, 08, 10 Stretch). REQ-NFR-PLAT-07 still holds: every library
in the shared code is documented as supporting Windows, macOS and Linux, and every
platform-specific part sits behind a port in the `platform` module, with a portable stub in code.

| Part | Windows | How it could work on macOS and Linux |
|---|---|---|
| C-OnlineOnlyProbe | `GetFileAttributesW` recall/offline bits | macOS: iCloud's `NSURLUbiquitousItemDownloadingStatusKey`; Linux: no common equivalent, treat files as local. |
| C-Watcher | Recursive `WatchService` (`FILE_TREE`) plus device query-remove | macOS: FSEvents through a native binding; Linux: inotify, one registration per folder (JDK `WatchService`). |
| C-Reach, drive roots | Existence checks; `C:\`, `E:\` | Volume roots under `/Volumes` (macOS) and mount points from `/proc/mounts` (Linux). |
| Hidden and system folders | DOS hidden or system attribute (documented `DosFileAttributes`) | Name starts with "." (REQ-SCAN-29); macOS can also read the hidden flag. |
| C-KnownFolders | `SHGetKnownFolderPath` | `~/Pictures`, `~/Desktop`, `~/Downloads`; XDG user dirs on Linux. |
| C-SystemLook | `win.highContrast.on`, text scale, animation setting | macOS `NSWorkspace` accessibility options; GNOME `org.gnome.desktop.a11y.interface` keys. |
| Path keys | Upper-case per UTF-16 unit | Path unchanged (case-sensitive file systems); macOS's default case-insensitive volumes could use the Windows rule. |
| Native libraries (libheif, libde265, sqlite-jdbc, ONNX Runtime) | Bundled DLLs, built in CI | The same libraries exist as `.dylib` and `.so`. |
| C-FolderPicker | FileKit (IFileOpenDialog) | FileKit (NSOpenPanel, XDG portal). |
| Fonts | Segoe UI Variable / Segoe UI | System font / desktop sans-serif (style guide 4.1). |

**Native libraries are never unpacked at runtime.** sqlite-jdbc, ONNX Runtime and JNA unpack to
`%TEMP%` by default. C-Build bundles their DLLs in the install folder's `natives\` and the launcher
sets the documented properties: `org.sqlite.lib.path` / `org.sqlite.lib.name`,
`onnxruntime.native.path`, `jna.boot.library.path` with `jna.nounpack=true`; libheif is loaded by
FFM from the same folder; Skiko's library is placed by Compose's packaging (`skiko.library.path`).

---

## 7. Test strategy

### 7.1 Levels at a glance

| Level | What it proves | Where | Runs |
|---|---|---|---|
| Unit | Logic in every class with logic (CLAUDE.md) | `src/test` of each module | Every change |
| Integration | Real SQLite, real files in temp folders, real decoders and native libraries, real watching, real settings and backup files | `src/integrationTest` of `services`, `data`, `media`, `platform`, `ai` | Every change |
| UI | Screens and flows against fake services: wording, states, keyboard, lock gating, layout fit at 1024 × 640 | `src/uiTest` of `ui` | Every change |
| End to end | The wired app on a temp library: first run to browsing, both editions; repair after a damaged catalog | `app-standard`, `app-ai` | Every change |
| Build checks | Licences, exact native file set, edition contents, installer builds | Gradle tasks | Every change; installers on main and nightly |
| Performance | **Not automated** (requirements section 3.1). `perfReport` prints timings on the generated library for the owner. | `tools:perf-dataset` | On demand |
| Manual | Owner's release checks (7.5) | Checklist | Before each release |

All automated tests run on Windows 11 only (7.6).

### 7.2 Unit and integration tests by area

| Area | Unit (fakes, virtual time) | Integration (real parts) |
|---|---|---|
| C-Classifier | Each rule with facts tables | Fixture corpus expected verdicts |
| C-Grouping | Ordering; date, camera, country levels; loose photos; hide rule; chain combining including a top-level chain; copies folder; left-out-only folders; counts; collages; `nearestExisting`; sequences | — (pure) |
| C-Scanner | Reconcile diffs; overlapping roots give one row; unreachable root untouched; **file stored only online is never opened and never counted**; **file that became online-only is removed and never opened**; hidden and system folders below the root skipped, the picked root scanned even if hidden; damaged becomes skipped; analyzer only for photos; resumable after cancellation; read-only `diff` writes nothing | Temp trees: subfolders, nested roots, a folder without read permission (ACL), a hidden folder and a system folder, a symbolic link and a junction (not followed), damaged and mislabelled files, mixed extension case |
| C-WorkQueue | One job at a time; ChangesNoticed merging; `ensureWatched` called before each folder job; lock state timing (virtual time); `JobStopped` outcome on disk full or exception | With C-Scanner and real SQLite |
| C-ChangeIntake | Debounce; buffering during a lock and submitting after; diff-before-lock (no lock when nothing changed); overflow marks the root dirty; reachability recorded and ReachableAgain submitted | With real `WatchService`: a file added during a running scan is picked up by the next ChangesNoticed |
| C-Watcher, C-Reach | — | Real `WatchService` on temp folders: add, change, delete, rename files and folders, attribute changes; root deleted and recreated (stands in for unplugging). Device query-remove: manual (7.5). |
| C-Files, C-OnlineOnlyProbe | Allowed-places guard; probe consulted before every read; decision from attribute bits | Windows: attributes of a real file; recording fake proves every open goes through the guard |
| C-Library | Applying each kind of change set; publication throttling | Load from a real catalog |
| C-Tracking | Add checks; stop impact; folder picked during a lock held until it ends | Stop and re-add keeps user verdicts, not albums |
| C-Albums, C-Review, C-Prefs | Rules; undo; disk full gives no change and the right result | Real catalog cascades; settings round trip |
| C-Appearance | Every combination of user choice, computer setting and "no such setting", while running | — |
| C-Failures | Classification of exceptions and SQLite codes; routing to M-25/26/27, D-15, M-28/29; one M-25 at a time | — |
| C-Repair, C-Backup, C-SessionMarker | Outcomes for clean, damaged, repair requested, no usable backup | Real files: backup taken at clean start; a corrupted `catalog.db` (bytes overwritten) is restored and the startup continues; damaged `settings.json` restored; a backup interrupted mid-write leaves the previous one usable; stale previews pruned by `(id, path_key)`; `session.open` left behind gives StoppedUnexpectedly |
| C-CatalogDb | — | Every migration from every earlier schema; cascades; path-key uniqueness with non-ASCII case pairs; `SQLITE_FULL` simulated with a size-limited database |
| C-Metadata, C-Decoder, C-Heif, C-ThumbMaker | Orientation and crop maths; edge for quality and scale | Every fixture; all 8 EXIF orientations; HEIC rotation applied once; damaged gives Damaged; C-Heif decodes from bytes |
| Disk budget (REQ-NFR-DISK-01) | — | Average preview bytes per photo on the realistic set at each quality, at scale 1.5 (the caps), under 10.5 / 21 / 63 KB with 10% margin |
| C-Country | Containment, closest at sea, borders | Bundled data loads |
| AI components | Ranking and threshold with fake embeddings; tokenizer reference lists; orphan pruning | The cat fixture is found by "cat" |
| Safety of originals | — | Hash before and after a full scenario (scan, watch, browse, albums, clipboard, stop tracking, marks, tagging, repair): content, name, place and modified time unchanged, no file added (REQ-NFR-SAFE-01, 02, REQ-NFR-DISK-02) |
| Theme | Contrast ratios recomputed from tokens; four combinations complete | — |
| Source rules | No colours, font sizes or text styles outside the theme; no literal sizes outside theme and kit; no `java.net` networking; no requirement or feature IDs in code or test names; no file opening outside C-Files | — |

### 7.3 UI tests

Compose Multiplatform UI testing (`runComposeUiTest`) on JUnit 5, with fake services.

- **Flows**: main paths and UI variations of each UX flow; Escape order and mouse back button
  (ux.md 4.2 rule 9); selection and its undo; message stacking order including M-25 to M-29 and
  the full-window hold-back (3.5); Up versus Back; full window keys, strips and M-23; D-14.
- **Scan lock gating** (C-InputGate): every control, shortcut, long-click and mouse back button
  does nothing; dialogs freeze and keep their content; D-15 can open over a lock and full window
  mode and its only button works; after the lock, C-AfterLock's outcomes.
- **Layout fit** (REQ-NFR-USE-07, 12): every screen and dialog at 1024 × 640, normal and larger
  text, normal and high contrast: required controls displayed and inside the window, no clipped
  text, the photo view's button row in view.
- **Wording**: a pseudo-language run checks every visible string is translated and still fits.
- **Appearance switching**: a fake computer setting change recomposes in one frame, during a lock
  too.

### 7.4 Fixtures and test data

| Set | Contents | Where |
|---|---|---|
| Format fixtures | One of each format with known details; upper and lower case extensions; a PNG named `.jpg` | `media/src/test/resources` |
| Orientation fixtures | JPEG with each EXIF orientation; HEIC with rotation in the container | same |
| Classifier fixtures | Camera photos with and without details; messaging-app photos; icons; UI graphics; screenshots | `core`, `media` test resources |
| Problem fixtures | Truncated JPEG, zero-byte file, random bytes with an image extension, broken HEIC | `media` test resources |
| Details fixtures | GPS in several countries and at sea; make without model; no date; equal date-times | `media` test resources |
| Realistic set | About 200 photos at 12 to 48 MP (owner-provided or permissively licensed) for the disk budget | `media/src/integrationTest/resources` (Git LFS if large) |
| AI fixtures | A cat, a dog, a beach, a birthday cake; tokenizer reference lists | `ai` test resources |
| Folder trees | Built in code in `@TempDir`: nested roots, chains, left-out-only folders, permission-denied, hidden and system folders, links | test code |
| Damaged app data | Built in code: a catalog with overwritten pages, a truncated settings file, an interrupted backup | test code |
| **Generated large library** (C-PerfData) | `generatePerfLibrary --count 50000 --target <dir> --seed n`: realistic folder tree (years, events, phone backups, chains, a few huge folders, some hidden folders); about 85% JPEG at 12 MP with varied EXIF (20 years of dates, 15 makes and models, GPS for 60%, all orientations), 8% HEIC, 5% non-photos (icons, screenshots), 1% undated, 0.1% damaged. Synthetic pictures, each unique, decode at real cost. About 40 GB at 50,000; `--count 10000` for the minimum. Not used by CI. | `tools/perf-dataset` |

Tests never touch real user folders.

### 7.5 Manual checks (owner)

On the reference computer:

1. REQ-NFR-PERF-01 to 05 with the generated 10,000 and 50,000 libraries, both editions
   (`perfReport` gives supporting numbers).
2. REQ-SHARE-01: paste into Outlook (or Mail), Word and a chat app.
3. REQ-NFR-OFF-01: every feature with network activity watched and with the network unplugged.
4. REQ-SCAN-30: a folder with a file made online-only by its sync client: never downloaded, never
   shown.
5. REQ-SCAN-23 and ADR 0008: a USB drive unplugged and plugged back in while running and while
   closed; **"Safely remove" works while Photopher runs**.
6. REQ-SCAN-17: Process Monitor during a scan; also confirms nothing is unpacked to `%TEMP%`.
7. REQ-NFR-USE-02 tasks with a non-technical tester; Windows high contrast and text size settings.
8. REQ-NFR-REL-01, 02: a nearly full disk; killing the process during a scan (M-28 next start);
   a deliberately damaged catalog (repaired, M-29).
9. Installers: install, upgrade, uninstall, both editions, standard user account.

### 7.6 CI

Windows 11 only. macOS and Linux are not built or tested (owner decision, REQ-NFR-PLAT-06, 08,
10); 6.12 keeps them possible.

| Job | When |
|---|---|
| Build both editions | every change |
| Unit, integration (with native libheif), UI and end-to-end tests | every change |
| Licence check, exact native file set, edition contents | every change |
| Installers (`.msi`, both editions) | main branch and nightly |
| Native libraries (libheif and libde265 decode-only via vcpkg) | separate cached job, rebuilt when its recipe changes |

JDK 25 is the build and bundled runtime (ADR 0010). The walking skeleton proves this pipeline on
Windows.

---

## 8. Traceability: requirements to components

Every requirement maps to at least one component, or is marked not applicable with the reason.

### 8.1 SCAN

| Requirement | Components |
|---|---|
| REQ-SCAN-01 | C-Tracking, C-FolderPicker, C-WorkQueue, C-Scanner, C-FoldersUi, C-WelcomeUi |
| REQ-SCAN-02 | C-KnownFolders, C-Tracking, C-WelcomeUi |
| REQ-SCAN-03 | C-Shell, C-Tracking, C-FoldersUi |
| REQ-SCAN-04 | C-Tracking, C-Files (allowed places) |
| REQ-SCAN-05 | C-Scanner, C-Files |
| REQ-SCAN-06 | C-Scanner, C-Decoder, C-Heif, C-Metadata |
| REQ-SCAN-07 | C-Classifier, C-Scanner, C-CatalogDb |
| REQ-SCAN-08 | C-Root, C-WorkQueue, C-Scanner |
| REQ-SCAN-09 | C-ChangeIntake, C-Watcher, C-WorkQueue, C-Scanner, C-AfterLock |
| REQ-SCAN-10 | C-Scanner, C-CatalogDb, C-Library |
| REQ-SCAN-11 | C-Scanner, C-Files, C-Decoder, C-Metadata |
| REQ-SCAN-12 | C-CatalogDb (path keys), C-Tracking, C-Grouping |
| REQ-SCAN-13 | C-Files (no write operations), C-Scanner |
| REQ-SCAN-14 (Stretch) | C-Decoder (deferred, section 9) |
| REQ-SCAN-15 (Stretch) | C-Scanner, C-Decoder (deferred, section 9) |
| REQ-SCAN-16 | C-WelcomeUi, C-Tracking |
| REQ-SCAN-17 | C-Files (allowed places guard), C-Tracking |
| REQ-SCAN-18 | C-Scanner |
| REQ-SCAN-19 | C-Scanner, C-CatalogDb (skipped items), C-Messages, C-FoldersUi |
| REQ-SCAN-20 | C-Review, C-ReviewUi, C-Grouping, C-BrowseUi |
| REQ-SCAN-21 | C-Tracking, C-CatalogDb (user verdicts kept), C-FoldersUi |
| REQ-SCAN-22 | Not applicable: withdrawn (see REQ-SCAN-30) |
| REQ-SCAN-23 | C-ChangeIntake, C-Reach, C-Watcher, C-Library, C-PhotoAccess, C-BrowseUi, C-PhotoUi, C-FoldersUi |
| REQ-SCAN-24 | C-Files (drive root), C-Tracking, C-FoldersUi, C-Scanner (hidden and system folders skipped) |
| REQ-SCAN-25 | C-Review, C-ThumbMaker, C-CatalogDb |
| REQ-SCAN-26 | C-WorkQueue, C-Shell, C-InputGate, C-Dialogs, C-AfterLock, C-Library, C-Kit |
| REQ-SCAN-27 | C-Grouping |
| REQ-SCAN-28 (Stretch) | C-Review, C-ReviewUi, C-Grouping |
| REQ-SCAN-29 | C-Files (hidden and system flags), C-Scanner, C-ChangeIntake |
| REQ-SCAN-30 | C-OnlineOnlyProbe, C-Files (guard on every open, flag on every walk), C-Scanner, C-PhotoAccess, C-ChangeIntake |

### 8.2 BROWSE

| Requirement | Components |
|---|---|
| REQ-BROWSE-01 | C-ThumbMaker, C-ThumbStore, C-ThumbCache, C-BrowseUi |
| REQ-BROWSE-02 | C-PhotoAccess, C-PhotoUi, C-Nav, C-AfterLock |
| REQ-BROWSE-03 | C-BrowseUi, C-Prefs, C-Grouping |
| REQ-BROWSE-04 | C-Metadata |
| REQ-BROWSE-05 | C-Grouping |
| REQ-BROWSE-06 | C-Grouping, C-PhotoUi, C-KeyRouting |
| REQ-BROWSE-07 | C-PhotoUi, C-Library |
| REQ-BROWSE-08 (Stretch) | Deferred (section 9) |
| REQ-BROWSE-09 (Stretch) | C-Kit, C-BrowseUi |
| REQ-BROWSE-10 | C-FullWindowUi, C-Kit, C-Shell |
| REQ-BROWSE-11 | C-FullWindowUi, C-Prefs |
| REQ-BROWSE-12 | C-FullWindowUi, C-KeyRouting |
| REQ-BROWSE-13 | C-FullWindowUi |

### 8.3 GROUP

| Requirement | Components |
|---|---|
| REQ-GROUP-01 | C-Grouping, C-Kit, C-BrowseUi |
| REQ-GROUP-02 | C-Nav, C-Grouping, C-BrowseUi |
| REQ-GROUP-03 | C-Grouping, C-Metadata |
| REQ-GROUP-04 | C-Grouping, C-CatalogDb |
| REQ-GROUP-05 | C-Grouping |
| REQ-GROUP-06 | C-Grouping, C-Metadata |
| REQ-GROUP-07 | C-Grouping, C-BrowseUi |
| REQ-GROUP-08 (Should) | C-Country, C-Scanner, C-Grouping |
| REQ-GROUP-09 | C-Grouping |
| REQ-GROUP-10 | Not applicable: merged into REQ-GROUP-08 |
| REQ-GROUP-11 | C-Grouping, C-Nav |
| REQ-GROUP-12 (Stretch) | C-Grouping, C-Tracking, C-AppDirs |
| REQ-GROUP-13 (Should) | C-Kit, C-BrowseUi |

### 8.4 ALBUM

| Requirement | Components |
|---|---|
| REQ-ALBUM-01 | C-Albums, C-AlbumUi |
| REQ-ALBUM-02 | C-CatalogDb, C-Albums |
| REQ-ALBUM-03 | C-Albums, C-AlbumUi, C-PhotoUi |
| REQ-ALBUM-04 | C-Albums, C-PhotoUi |
| REQ-ALBUM-05 | C-AlbumUi, C-Albums |
| REQ-ALBUM-06 | C-CatalogDb, C-Scanner, C-Backup, C-Repair |
| REQ-ALBUM-07 | C-Selection, C-Shell, C-AfterLock |
| REQ-ALBUM-08 | C-Albums, C-AlbumUi |
| REQ-ALBUM-09 | C-Albums, C-AlbumUi |
| REQ-ALBUM-10 | C-Albums, C-AlbumUi |
| REQ-ALBUM-11 | C-Shell, C-Kit |

### 8.5 SHARE

| Requirement | Components |
|---|---|
| REQ-SHARE-01 | C-Share, C-PhotoAccess, C-Clipboard, C-PhotoUi |
| REQ-SHARE-02 | Not applicable: withdrawn |
| REQ-SHARE-03 (Stretch) | C-Edit, C-AppDirs |
| REQ-SHARE-04 | Not applicable: withdrawn |
| REQ-SHARE-05 (Stretch) | C-Tracking, C-CatalogDb, C-Grouping |
| REQ-SHARE-06 (Stretch) | C-Edit, C-Albums |

### 8.6 EDIT (Stretch)

| Requirement | Components |
|---|---|
| REQ-EDIT-01 | C-Edit, C-EditUi |
| REQ-EDIT-02 | C-Edit, C-EditUi |
| REQ-EDIT-03 | C-Edit, C-EditUi, C-Shell |
| REQ-EDIT-04 | C-Edit |
| REQ-EDIT-05 | C-Edit, C-EditUi, C-WorkQueue |
| REQ-EDIT-06 | C-Edit, C-WorkQueue, C-Failures (M-26) |

### 8.7 AI (Stretch)

| Requirement | Components |
|---|---|
| REQ-AI-01 | C-Build, C-Root, C-Licences |
| REQ-AI-02 | C-Embedder, C-ClipModel, C-EmbeddingDb, C-Scanner |
| REQ-AI-03 | C-EmbeddingDb, C-Files |
| REQ-AI-04 | C-SemanticSearch, C-Tokenizer, C-SearchUi |
| REQ-AI-05 | C-SemanticSearch |

### 8.8 SETTINGS

| Requirement | Components |
|---|---|
| REQ-SETTINGS-01 | C-Prefs, C-WorkQueue, C-ThumbMaker, C-SettingsUi |
| REQ-SETTINGS-02 | C-Prefs, C-SettingsFile, C-CatalogDb, C-Backup |
| REQ-SETTINGS-03 | C-SettingsUi |
| REQ-SETTINGS-04 | C-Prefs, C-SettingsUi |

### 8.9 Non-functional

| Requirement | Components |
|---|---|
| REQ-NFR-PERF-01 | C-Scanner, C-ThumbMaker, C-Decoder, C-Library, C-PerfData (6.5) |
| REQ-NFR-PERF-02 | C-Library, C-Grouping, C-ThumbCache, C-PhotoAccess, C-ChangeIntake |
| REQ-NFR-PERF-03 | C-Scanner |
| REQ-NFR-PERF-04 | C-Library, C-ThumbCache, C-Share (copy cap), C-Build (heap limit) |
| REQ-NFR-PERF-05 | C-Scanner, C-Embedder |
| REQ-NFR-DISK-01 | C-ThumbMaker, C-ThumbStore |
| REQ-NFR-DISK-02 | C-AppDirs, C-Backup |
| REQ-NFR-OFF-01 | All (no networking); C-Instance; C-Licences; C-OnlineOnlyProbe |
| REQ-NFR-OFF-02 | C-Build |
| REQ-NFR-PLAT-01 | All; Windows implementations in `platform` |
| REQ-NFR-PLAT-02 | C-CI |
| REQ-NFR-PLAT-03 | C-Build |
| REQ-NFR-PLAT-04 | C-Build |
| REQ-NFR-PLAT-05 | C-Licences |
| REQ-NFR-PLAT-06 (Stretch) | Not built: no macOS or Linux installer can be tested; C-Build's configuration is where they would go (6.12) |
| REQ-NFR-PLAT-07 | `platform` module ports and stubs, library choices (6.12) |
| REQ-NFR-PLAT-08 (Stretch) | Not built: C-CI is Windows only (7.6) |
| REQ-NFR-PLAT-09 | C-CI |
| REQ-NFR-PLAT-10 (Stretch) | Not built: C-CI is Windows only (7.6) |
| REQ-NFR-USE-01 | C-Strings |
| REQ-NFR-USE-02 | C-Kit, C-Theme |
| REQ-NFR-USE-03 | C-Files, C-Edit, C-Failures |
| REQ-NFR-USE-04 | Not applicable to the architecture: it is about recording design trade-offs (ux.md section 8, style guide section 10) |
| REQ-NFR-USE-05 (Must, applies once EDIT exists) | C-EditUi (D-12) |
| REQ-NFR-USE-06 | C-WorkQueue, C-Shell, C-Kit |
| REQ-NFR-USE-07 | C-Theme, C-Appearance |
| REQ-NFR-USE-08 | C-Theme, C-Appearance |
| REQ-NFR-USE-09 | C-Strings |
| REQ-NFR-USE-10 | C-Strings |
| REQ-NFR-USE-11 | C-SystemLook, C-Appearance, C-Prefs |
| REQ-NFR-USE-12 | C-Kit, C-Theme, all screen components |
| REQ-NFR-SAFE-01 | C-Files, C-Edit |
| REQ-NFR-SAFE-02 | C-Files, C-AppDirs, C-Edit (one temporary file) |
| REQ-NFR-SAFE-03 (Stretch) | C-Edit |
| REQ-NFR-REL-01 | C-Failures, C-SessionMarker, C-Messages, C-Dialogs, C-Logging |
| REQ-NFR-REL-02 | C-Repair, C-Backup, C-SessionMarker, C-SettingsFile |

---

## 9. Decisions deferred to stretch features

| Feature | What is fixed now | What is decided later |
|---|---|---|
| **EDIT** (REQ-EDIT-*, REQ-SHARE-03, 05, 06) | C-Edit, C-EditUi; copies folder place (ADR 0005); EditSaved is a lock job run by C-Edit's `JobRunner`; the edit journal and the one hidden temporary file (6.11); startup removes a left-behind temporary file and shows M-20; copies are always photos; a full disk while saving a copy gives M-26 and keeps the user in Edit. | Formats changed safely in place (likely JPEG: rotation by orientation tag, crop by re-encoding); the EXIF rewriting library (Apache Commons Imaging likely); the format of copies from HEIC and WebP. |
| **RAW** (REQ-SCAN-14) | A new route in C-Decoder. | Embedded full-size JPEG preview (Skia) or LibRaw (LGPL). |
| **Video** (REQ-SCAN-15, REQ-BROWSE-08, 09) | Video rows with a `VIDEO` format; a `VideoPlayer` port; C-Clipboard `putFile`. | The playback library. VLCJ is GPL (needs the owner's approval); JavaFX Media is GPL with the Classpath Exception (allowed by ADR 0003); an LGPL FFmpeg build is another route. |
| **Country** (REQ-GROUP-08, Should) | ADR 0014. | — |
| **AI** (REQ-AI-*) | ADR 0015. | Confirm the int8 variant's search quality on fixtures; tune the good-match level. |

---

## 10. ADR index

| ADR | Decision |
|---|---|
| 0001 | Kotlin with Compose Multiplatform for Desktop (existing) |
| 0002 | Two editions, with AI tagging via a bundled CLIP model (existing) |
| 0003 | Dependency licence policy (existing) |
| 0004 | Gradle modules and how the two editions are built |
| 0005 | App data location, catalog storage, settings file, copies folder place |
| 0006 | Previews as square JPEGs in their own SQLite file |
| 0007 | Photo identity by path; absent files; change detection by size and modified time |
| 0008 | File watching by change intake and dirty-folder reconcile, and reachability |
| 0009 | Image decoding: Skia for JPEG, PNG, WebP; bundled decode-only libheif for HEIC |
| 0010 | Bundled Java runtime: JDK 25, FFM API for native calls |
| 0011 | Native folder picker: FileKit |
| 0012 | Scan lock as a serial work queue with an immutable library snapshot |
| 0013 | UI kit on Compose Foundation with one token theme; strings in Compose resources |
| 0014 | Country lookup: Natural Earth boundaries with JTS |
| 0015 | AI edition: CLIP ViT-B/32 int8 via ONNX Runtime, stored embeddings, cosine search |
| 0016 | Installers, single instance, native libraries and the third-party licence notice |
| 0017 | Logging: SLF4J with Logback to local files |
| 0018 | Test tooling |
| 0019 | App data backup at clean start and automatic repair |

---

## 11. Open questions

| ID | Question | IDs involved | Options | Recommendation |
|---|---|---|---|---|
| HQ-06 | **Starting Photopher a second time** (for the UX step). Only one Photopher can run at a time (both editions share their data). When the user starts it again while it is running, the design brings the running window to the front. This is user-visible behaviour that the UX does not describe. | ADR 0016, C-Instance, REQ-NFR-USE-03 | (a) Bring the running window to the front, with no message. (b) Also show a short notice in it. (c) Something else. | (a): it is what most desktop apps do, and it says nothing technical. |

OQ-44 (damaged data with no usable backup) is open with the owner in the requirements; the
design fits either answer (6.2).
