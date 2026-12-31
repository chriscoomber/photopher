# Photopher: high-level design and test strategy (Step 3)

> **What this document is.** How Photopher is built: its parts, what each part owns, how the
> parts talk, what is stored where, which threads do what, and how it is tested. It is built
> from `docs/01-requirements.md`, `docs/02-ux/` (including `visual/`) and the ADRs in
> `docs/adr/`. It states the current design. Class-level detail lives in the code and its KDoc.
>
> **IDs.** Components are `C-…` (section 2). Other items are cited by their own IDs:
> requirements (`REQ-…`), UX items (`UX-nn`, `S-nn`, `D-nn`, `M-nn`, `T-nn`), visual items (`V-…`)
> and ADRs. Open questions are `HQ-nn` (section 11). An ID is never reused; retired IDs are listed
> in section 11. This document cites only the documents above it.

## Contents

1. Context
2. Components: 2.1 Modules · 2.2 Component diagram · 2.3 Component catalogue · 2.4 Ports
3. Data model
4. Key runtime flows
5. Threading and concurrency
6. Cross-cutting concerns: 6.1 Errors and Photopher's own failures · 6.2 Backup and repair ·
   6.3 Logging · 6.4 Settings · 6.5 Performance · 6.6 Disk use · 6.7 Editions · 6.8 Visual
   style and the shared theme · 6.9 Words and languages · 6.10 Offline and files stored only
   online · 6.11 Safety of originals · 6.12 Platforms · 6.13 Build, packaging and build checks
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
        app["Photopher process<br/>JVM + Compose window"]
        tracked[("Tracked local folders<br/>user's originals, read-only to the app")]
        copies[("Photopher copies folder<br/>Stretch: EDIT")]
        appdata[("App data folder<br/>catalog, backup, previews, settings, logs")]
        os["OS services<br/>folder picker, clipboard, drive details,<br/>accessibility settings, known folders, file attributes"]
        others["Other programs<br/>email, documents, Explorer"]
    end
    installer[["Installer .msi<br/>two editions"]]

    user -- mouse, keyboard --> app
    app -- window --> user
    installer -- installs once --> app
    app -- "reads, never writes*" --> tracked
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
| The user | Clicks, keys, the window, folder choices, folder names | both |
| Tracked folders | Directory listings, file attributes, file bytes | in (read only) |
| App data folder | Catalog, its backup, preview store, settings, logs, AI embeddings | both |
| Copies folder (Stretch) | New edited copies | out |
| OS clipboard | A picture (or, Stretch, a video file) | out |
| OS folder picker | The chosen folder | in |
| OS drive details | A drive's identity (volume serial) and label | in |
| OS accessibility settings | High contrast on/off, text larger than standard, fewer animations | in |
| OS known folders | Places of Pictures, Desktop, Downloads | in |
| Installer | The app, its Java runtime, native libraries, AI model (AI edition), country data, licence notice | in, once |
| Network | **Nothing, ever** (REQ-NFR-OFF-01) | none |

Photopher works with **local folders only**. Folders kept in sync with an online service are not
supported. The one related behaviour is a safety net: a file the OS marks as stored only online is
never opened and is treated as absent (REQ-SCAN-30, 6.10).

Photopher **does not watch folders** while it runs (REQ-SCAN-09, ADR 0008). Changes made by other
programs are taken in only at these times:
- the startup check;
- when a tracked folder becomes reachable again;
- when the user presses **Look for new photos**.

---

## 2. Components

### 2.1 Modules

Gradle modules keep dependencies pointing inwards and leave the AI code out of one edition
(ADR 0004).

| Module | Holds | May depend on |
|---|---|---|
| `core` | Domain types, pure rules (classifier, identity, names, grouping, ordering, path keys), **ports** (interfaces at boundaries) | Kotlin stdlib, kotlinx.coroutines (types only), kotlinx.serialization's core (the `@Serializable` mark on `Settings` only; the JSON format is `data`'s) |
| `services` | Application services: scan pipeline, work queue and scan lock, reachability, gone files, library snapshot, albums, tracking, review, photo access, settings and appearance, failure reporting, startup repair | `core` |
| `data` | SQLite catalog and preview store (SQLDelight), backup, settings file, app data locations, session marker | `core` |
| `media` | Metadata reading, image decoding (Skia, libheif), preview making, country lookup | `core` |
| `platform` | File system gateway, online-only probe, drive details, OS integrations (Windows implementations; portable stubs for macOS and Linux) | `core` |
| `ui` | Theme, UI kit, strings, screens and their state holders, navigation, selection, messages, input gate, key routing | `core`, `services` |
| `ai` | CLIP model, tokenizer, embedder, embedding store, search (AI edition only) | `core` |
| `app-shared` | The composition root and window bootstrap shared by both editions | all except `ai` |
| `app-standard`, `app-ai` | One `main` and one installer configuration per edition. Each builds its `EditionFeatures` and calls `app-shared`. Outside the main source set: the edition's end-to-end tests and its `perfReport` entry (7.6) | `app-shared` (`app-ai` also `ai`); the `perfReport` source set also `tools:perf-report` |
| `tools:perf-dataset` | C-PerfData: the generator of the large test library (never shipped) | `core`, `platform` (C-Files' attribute read, for the synced-folder refusal, 7.4), Skiko, Apache Commons Imaging (ADR 0018); its tests also `media` |
| `tools:perf-report` | C-PerfReport: the timing harness, the same for both editions (never shipped) | `app-shared`, `tools:perf-dataset`, `tools:two-cores`, `tools:photo-texture` |
| `tools:photo-texture` | The photo-like texture drawing, written once and shared by the generator, the harness's scaled-decoding check and the fixture maker's HEIC template (7.4) (never shipped) | Skiko |
| `tools:two-cores` | The development-only launcher that starts a process limited to 2 cores (5), used by the `perfReport` tasks and for the owner's limited app runs (never shipped) | JDK FFM (processor topology) |
| `tools:source-rules` | The source-rule tests (7.2): plain JUnit tests that read every first-party source folder (never shipped) | — |

**Tools and the shipped modules.** No shipped module's main source set depends on a `tools` module.
Only each edition's `perfReport` source set does. It is meant to sit on no runtime classpath that
the edition checks read (6.13), so the standard edition's contents check is unaffected.
The edition convention plugin gives the `perfReport` source set its own configurations, so it stays
off the `runtimeClasspath` configuration the checks resolve (built in the performance baseline,
with the edition contents check passing). C-PerfReport has no edition of its own: each edition's entry
passes it the `EditionFeatures` that edition's `main` builds, so the standard run has no `ai`
module on its classpath at all.

**Source rules cover the tools too.** The `tools` modules and the editions'
`perfReport` source sets are outside the file-opening rule (7.2), but every other source rule
(IDs, networking) scans them. The rules' coverage names every source set, so a new one is never
silently skipped.

The build logic itself (C-Build, C-Licences) is not a code module: it lives in Gradle convention
plugins in an included `build-logic` build, applied by the modules above (6.13).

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
        After[C-AfterChange]
        ThumbCache[C-ThumbCache]
        Theme[C-Theme]
        Kit[C-Kit]
        Strings[C-Strings]
    end
    subgraph SV[services]
        WQ[C-WorkQueue]
        Scan[C-Scanner]
        Reach[C-Reachability]
        Gone[C-GoneFile]
        Lib[C-Library]
        Track[C-Tracking]
        Welcome[C-Welcome]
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
        Identity[C-IdentityRule]
        Names[C-NameRules]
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
        Drives[C-Drives]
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
    Shell -. Look for new photos .-> WQ
    Fail --> Msg
    Theme --> Appear
    Appear --> Prefs & Look
    Prefs --> SF
    WQ -. runs jobs via JobRunner .-> Scan & Edit
    Reach --> Files & Drives
    Reach -. ReachableAgain .-> WQ
    Lib --> Reach
    Track -. submits jobs .-> WQ
    Track --> Cat & Picker & Known & Files & Drives & Names
    Screens --> Welcome
    Welcome --> Track & Cat
    Welcome -. FirstScan .-> WQ
    Files -. AllowedPlaces port .-> Track
    TS -. previews stored .-> ThumbCache
    Albums --> Names
    Scan --> Files & Meta & Classifier & Identity & TM & Country & Cat & Reach
    Files --> Online
    Scan -. analyzer stage .-> Embedder
    TM --> Dec & TS
    Dec --> Heif
    PA --> Dec & Files
    After & Screens --> Gone
    Gone --> Reach & Cat
    Share --> PA & Clip
    Cat -. change sets .-> Lib & TS & EmbDb
    Albums --> Cat
    Review --> Cat & TM & Dec
    Repair --> Cat & Backup & Session & SF
    Embedder --> ClipModel & EmbDb
    Search --> ClipModel & Tok & EmbDb
    Screens -. AI edition .-> Search
    Edit --> PA & Files
```

`*` Stretch.
- Solid arrows mean "calls".
- Dotted arrows into C-WorkQueue mean a send on the shared lock-job channel, through the `LockJobs`
  port (5). So the work queue and the components that feed it don't depend on each other.
- "Change sets" are the catalog writer's notifications after each committed transaction. C-Library
  and the derived stores (previews, embeddings) follow them.
- "Previews stored" is C-ThumbStore's notification after each committed preview transaction, which
  C-ThumbCache uses to fill cells it found empty (4.16).
- "AllowedPlaces port" points the guard inside C-Files at C-Tracking's set of tracked places,
  through a `core` port, so `platform` does not depend on `services` (2.3, C-Files).
- Most arrows into `data`, `media` and `platform` go through a port interface defined in `core`
  (2.4).

### 2.3 Component catalogue

Each component has one responsibility. Interfaces are indicative and settled in the LLDs.

#### core

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Domain** | The shared vocabulary. | Value classes: `PhotoId`, `FolderId`, `TrackedFolderId`, `DriveId`, `AlbumId`, `PathKey` (3.2). `Location`. `PhotoSummary`. `FolderNode`. `ShowBy`. `GroupKey` (sealed). `Settings`. `Verdict` (Photo, LeftOut, NotPhoto). `Presence` (Present, Missing). `RootState` (Reachable, Unreachable). `ReadResult` problems (sealed: Unreachable, Damaged, NotAllowed, Absent). `Appearance`. `LockKind`. `LockJob` (sealed). `LockState`, `LockOutcome`. `ChangeSet`. `LibrarySnapshot`. `SkippedItem`. `KnownFolder`, `Suggestion`. `SaveResult` (Ok, DiskFull). `AppFailure` (sealed). File-gateway values (2.3, C-Files): `DirEntry`, `ListResult`, `FileResult` | — |
| **C-Classifier** | Decide whether an image file is a photo or a non-photo image (REQ-SCAN-07). Pure, best effort (its rule is below the table). | `classify(facts: ImageFacts): Judgement` (photo, left out, or left out if see-through, which the caller looks at) | C-Domain |
| **C-IdentityRule** | Decide whether a changed file at a known location is **the same photo, edited** or **a different photo** (REQ-SCAN-31, ADR 0007). It compares the stored and new date taken, camera make and camera model. An unrecorded date on either side means different. Pure. | `judge(before: IdentityDetails, now: IdentityDetails): SameOrDifferent` | C-Domain |
| **C-NameRules** | The name rules for albums (REQ-ALBUM-01, 09) and tracked folders' friendly names (REQ-SCAN-33): drop end spaces, not empty, at most 40 characters, unique ignoring case and end spaces, not the copies group's name (Stretch). Gives each name its comparison key. Pure. | `checkFolderName(text, others)` (when a name is changed, `others` leaves out the folder's own), `checkAlbumName(...)`: `NameCheck` (Ok, Empty, Taken, TooLong, Reserved); `nameKey(text)` | C-Domain |
| **C-Grouping** | Turn a library snapshot into what one level of My photos shows, for any Show by (more below the table). Pure, cached per snapshot version. | `level(snapshot, key)` (the key says which Show by); `photoSequence(snapshot, key)`; `nearestExisting(...)`; `levelOrNearest(...)`; `breadcrumb(...)`; `folderNames(snapshot, folder)`; `countPerGroup(snapshot, photos)`; `chosenFolders(snapshot)` | C-Domain |

C-Grouping's output for one level:
- its key;
- group tiles, each with its name, photo count (including sub-groups), collage photo IDs and, for a
  folder, its full place;
- its photos: the group's own, or loose ones (no date, camera or model known). The key says which, and
  so which heading and reason they get;
- where headings go among its photos, for the one level that has more than one: the list of all photos.

It owns these rules:
- the fixed ordering (REQ-GROUP-09);
- the folder hide rule. **Folder groups depend only on photos**: left-out and ignored images play
  no part (REQ-GROUP-04, 05, 11);
- chain combining at every level, including the top (REQ-SCAN-27). For example, a tracked
  `Phone backup` holding only `DCIM › Camera` is one top-level tile, "Phone backup › DCIM ›
  Camera";
- which tracked folders are top-level groups: every tracked folder not covered by another, **plus
  a tracked folder that sits inside a hidden or system folder of another tracked folder**
  (REQ-SCAN-27, 29, REQ-GROUP-04). Such a folder's photos appear only under its own top-level
  group, because the outer folder's scan never enters the hidden or system folder. **A top-level
  group's root folder is never also a sub-folder of another group**, even when a folder row still
  links it there (a folder between them became hidden after it was walked), so each photo shows
  once;
- naming: top-level folder tiles and the first breadcrumb part use the tracked folder's friendly
  name; everything below uses real folder names (REQ-SCAN-33);
- the rows of the Folders screen: every tracked folder, A to Z by friendly name, with the count of the
  photos at any depth under it (for a top-level group, its tile's) and, when the walk of a tracked folder around it
  reaches it, the friendly name of the innermost such folder, as M-19 names it;
- the copies-folder exception;
- "nearest level that still exists".

**Built in steps.** The first-run feature builds only the top level shown by Folder: one tile per
top-level tracked folder that covers at least one present photo, A to Z by friendly name (how
names are compared for that order is the LLD's), with the photo count of everything it covers and the collage photo
IDs. Chains, the hide rule below the top level, other Show by values and photo
sequences come with the features that show them; each is added inside C-Grouping without changing
the shape of its output. Which four photos make a collage follows REQ-GROUP-09's fixed ordering
(LLD).

**Browsing by folder** adds every folder level:
- **Keys and places.** A folder level's key is `GroupKey.Folder(folderId)`, the folder it shows (for a
  chain, its last folder). The user's place is the list of keys of the path parts after "My photos"
  (empty at the top level). `level(snapshot, key)` gives the level, or nothing when that key is not
  a level now (its folder is gone, holds no photos at any depth, or sits inside a chain);
  `nearestExisting(snapshot, place)` gives the deepest key of the place that is still a level (or
  the top level), and `levelOrNearest(snapshot, place)` gives that level directly; `photoSequence(snapshot, key)` is the level's own photos in the fixed order.
- **A level carries its path and place**: the path parts (each a name and the key it opens; a chain
  is one part) and the folder's full place on the computer, so the path row needs no second call.
- **The folder tree comes from the folder rows' parent links** (3.2). A top-level tracked folder's
  tile is its own folder row and everything below it by parent links. So a tracked folder inside
  another and reached by its walk shows under its real name inside the outer one, and one inside
  a hidden or system folder of another is reached from its own tile only (no row exists for the
  skipped folder).
- **Chains**: from a folder, while it has no photos of its own and exactly one sub-folder holding
  photos, the chain goes on into that sub-folder. The tile and the path part are named with the
  parts joined by " › "; the first part at the top level is the friendly name, every other part
  the real folder name. A folder strictly inside a chain is not a level.
- **Collages**: the first four photos of the group in the fixed photo order, across its sub-folders.
  A tile with fewer than four photos leaves the other cells as the plain tile (style guide 7.6
  says nothing of empty cells).
- **Cached per snapshot.** The work that grows with the library (each folder's own photos sorted,
  counts and collages up the tree) is done once per snapshot and kept for the last snapshot; each
  level is then read from it in time that grows only with that level's own size.

**Browsing by date taken and by camera** adds these levels, in the same output shape:
- **Keys.** `GroupKey` is a closed set: `Folder`, `Year`, `Month` (with its year), `CameraMake`,
  `CameraModel` (with its make), and `Top(showBy)`, the top level of one Show by. Every key says
  which Show by it belongs to, so every level, the top level included, is named by one key.
- **Levels.** By date: years, then months, newest first; a month's photos. A year with one month keeps
  that month's tile (chains are for folders only). By camera: makes, then models, A to Z with
  `NameOrder`; a model's photos. A group is one exact name as recorded, so "SAMSUNG" and "samsung"
  are two groups, side by side.
- **Loose photos are the photos of the level they sit in**: `Top(DateTaken)` holds the undated ones,
  `Top(Camera)` those with no make (even with a model recorded), `CameraMake` those of the make with no
  model. No level has both loose photos and photos of its own, so a level has one list of photos, its
  key says which heading and reason they get, and the same key is the photo view's source for them.
- **Names.** A year is its digits; a month is its name in the UI language, from Java's language data
  (6.9); makes and models are as recorded. These tiles and levels have no place on the computer.
- **Every photo of the snapshot is reached once** in each Show by.
- **Cached per snapshot, per Show by.** The photos are put in the fixed order once per snapshot, and
  each Show by's groups are worked out from that order the first time it is asked for, so a scan's
  snapshots cost only the Show by on screen.

**All photos in one list** (CHG-09) adds one level:
- **Key.** `Top(AllPhotos)`, the only level of its Show by: no tiles, no path parts, nothing under it. Its
  photos are every photo of the snapshot in the fixed order, so the photo view and full window mode step
  through all of them with nothing special there.
- **Headings.** The level also gives `headings`: for each, the photo it goes before and its month (with the
  year), or no month for the undated photos, which are last. A month without photos has none. Every other
  level leaves this empty, and its key still says which one heading it has. C-Grouping gives months, not words.
- **Cost.** One pass over the photos already in order, once per snapshot, on the CPU context as every level.

**How names are put in A to Z order** (decided with browsing by folder; every later list of names uses the same
comparator: friendly names, camera makes and models, albums). C-Grouping's `NameOrder` compares
in the UI language's order, ignoring capitals and accents (a collator at secondary strength), and
compares runs of digits by their value, so "Trip 2" comes before "Trip 10". Names it finds equal
are then ordered by the exact text, and folder tiles then by the full path key and the folder
row's ID, so the order never changes between runs.

C-Classifier's rule, in order:
1. **Camera details recorded in the image: always a photo.** A camera make or model, or anything else
   only a camera or phone records (exposure time, aperture, focal length, ISO, lens, GPS position).
   A recorded date alone is not one: phones date their screenshots too.
2. **Otherwise left out only on a clear sign:**
   - a screenshot: the image's own comment says "Screenshot", or its file name starts with
     "Screenshot" or "Screen Shot";
   - a tiny image (a short side of at most 64 pixels), in any format;
   - an icon: at most 256 pixels a side, with a small palette or with see-through parts;
   - a messaging app's sticker: a square WebP of at most 512 pixels with see-through parts.
3. **In doubt, a photo.** Leaving out a real photo is the worse mistake, so larger pictures with
   see-through parts or few colours (edited pictures, scans) are photos. So a PNG over 256 pixels is
   shown unless it is marked as a screenshot, and larger app icons get through (owner decision).

It judges what C-Metadata reads from the file's header and recorded details, and the file's name.
The folder's name is never a sign. **Nothing is decoded to judge it, with one narrow exception:** a
header says only that a picture *may* have see-through parts, and many programs save solid photos that
way. So when that is the only thing that would leave an image out (rule 2's last two signs), C-Classifier
answers "left out if see-through" and the scan looks at the pixels (`SeeThroughCheck`, C-Decoder). All
solid, or not decodable, means a photo.

#### services

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-WorkQueue** | The **scan lock** (ADR 0012). It takes lock jobs from the lock-job channel and runs them **one at a time** through the matching `JobRunner`. Queued ReachableAgain jobs merge into one. It publishes the lock state, and emits what changed when a job ends. It knows nothing of how a job does its work. | `lockState: StateFlow<LockState>`; `outcomes: SharedFlow<LockOutcome>` | lock-job channel (receive side), `List<JobRunner>`, `LibraryCatchUp` |
| **C-Scanner** | Bring the catalog in line with the reachable tracked folders in a scope, applying ADR 0007's identity rule (details below the table). Idempotent and resumable. It is the `JobRunner` for FirstScan, StartupCheck, FolderAdded, LookForNewPhotos and ReachableAgain. | `reconcile(scope, progress): ScanResult`; its pipeline (below the table) | ports: `FileSystemPort`, `MetadataReader`, `SeeThroughCheck`, `ImageDecoder`, `ThumbnailMaker`, `ThumbnailStore`, `CountryLocator`, `CatalogReader`, `CatalogWriter`, `List<PhotoAnalyzer>`; C-Classifier, C-IdentityRule, C-Reachability (probe) |
| **C-Reachability** | The **one owner of whether each tracked folder can be reached** (ADR 0008). Every 3 seconds it probes each tracked folder: the folder exists, and the drive there has the identity recorded when it was tracked. It publishes each tracked folder's `RootState`. When a folder goes from unreachable to reachable it sends ReachableAgain, unless a running job found the change. It also offers an on-demand probe, built first (with the completed scanner, which needs it) and used alone until polling arrives. | `states: StateFlow<Map<TrackedFolderId, RootState>>`; `probe(root): RootState` | `FileSystemPort`, `DriveInfo` ports; `LockJobs`; `Clock` |
| **C-GoneFile** | When a user action finds a photo's (or left-out image's) file gone or stored only online, it probes the tracked folder and takes that one photo out (details below the table). No lock, and no other file is checked (REQ-SCAN-09, UX-33). | `markGone(photoId): SaveResult<GoneResult>` (MarkedMissing with the file name, AlreadyGone, FolderUnreachable, StillThere) | C-Reachability (probe), `FileSystemPort`, `CatalogReader`, `CatalogWriter` |
| **C-Library** | The in-memory, read-only **library snapshot**: every **present** photo's summary, the folder tree with per-folder photo counts, album memberships, the tracked folders with their friendly names, reachability and "holds files stored only online" flag, and the count of left-out images waiting for review. Missing photos are not in it. It is built from the catalog at startup, then changed only by applying the catalog writer's change sets and C-Reachability's states. It republishes at most every 300 ms during a lock, and at once otherwise. | `snapshot: StateFlow<LibrarySnapshot>` | `CatalogReader`, catalog change sets, C-Reachability |
| **C-Tracking** | Which folders are tracked and what they are called (details below the table). It is the only writer of tracked folders, and so it also keeps the **allowed places** C-Files' guard reads. | `suggestions()`, `pick()`, `checkAdd(path)`, `add(path, name)`, `addSuggested(chosen, completingWelcome)`, `rename(root, name)`, `stopImpact(library, root)`, `stop(root)`; implements `AllowedPlaces` | `KnownFolders`, `FolderPicker`, `FileSystemPort`, `DriveInfo`, `CatalogReader`, `CatalogWriter` ports; C-NameRules; `LockJobs`; C-WorkQueue (lock state); C-Library |
| **C-Welcome** | Whether Welcome has been completed, and completing it (S-01): with the chosen suggestions tracked, or with nothing tracked (**Not now**). The suggestions and the Welcome-completed flag are written in **one** catalog transaction, through C-Tracking, so closing the window part-way never leaves folders tracked with Welcome still to show. After that commit it sends FirstScan for the folders just tracked. Once C-Repair can set the started-again flag (M-33), completing Welcome also clears it; until then there is nothing to clear. | `isCompleted(): Boolean`; `complete(chosen: List<Suggestion>): SaveResult`; `skip(): SaveResult` | C-Tracking, `CatalogReader`, `CatalogWriter`, `LockJobs` |
| **C-Albums** | Create, rename and delete albums; add photos and take them out; undo. Built first: make (with a first photo or none), add one photo, and undo of an add; then taking one photo out and its undo, renaming and deleting; then adding several photos at once. | `make(name, photos)`, `rename(id, name)`, `delete(id)`, `add(album, photos)`, `undoAdd(album, photos)`, `takeOut(place)`, `undoTakeOut(place)` | `AlbumWriter`; C-NameRules; `Clock` |
| **C-Review** | The left-out images review (S-12; REQ-SCAN-20, 25, 28; details below the table). | `leftOut(): ReviewList`, `notPhotos(): ReviewList` (Stretch), `markPhoto(id)`, `markNotPhotos(ids)` (one row, or a folder's), `takeOut(id)` (from the photo view), `undo(mark)`, `show(id, maxSize)` | `CatalogReader`, `CatalogWriter`, `ThumbnailMaker`, `ThumbnailStore`, `ImageDecoder` |
| **C-PhotoAccess** | Load a photo for the large view, full window mode and the clipboard, the right way up, scaled to the size asked for, with plain results when it can't. It prefetches the previous and next photos. **The file is decoded as it is now**, so a file changed since the last check opens in its changed form, its orientation read from the file. A file that isn't there, or is stored only online, gives `NotThere`; **loading marks nothing** (4.10). It also reads a photo's **facts** for the details panel from the catalog (more below the table). | `load(id, target): ImageResult` (Loaded, Damaged, NotThere; later Unreachable); `prefetch(ids, target)`; `facts(id): PhotoFacts?` | `CatalogReader` (where the file is, its recorded details), `FileSystemPort`, `MetadataReader` (the orientation as the file is now), `ImageDecoder`, C-Library |
| **C-Share** | Copy a photo to the clipboard as a picture, at most 24 megapixels (larger photos are scaled down for the copy, 6.5). Stretch: a video as its file. | `copy(id): CopyResult` (Copied, Damaged, NotThere, ClipboardBusy; later Unreachable) | C-PhotoAccess, `Clipboard` port |
| **C-Prefs** | The user's settings and their rules (6.4). Loaded once at start. Updates run one at a time: saved first, and only then the new value of `settings`; an update that changes nothing writes nothing. | `load(file)`; `settings: StateFlow<Settings>`; `update(transform): SaveResult` | `SettingsFile` port |
| **C-Appearance** | The appearance in force (high contrast, larger text, fewer animations), from the user's choices and the computer's own settings (REQ-NFR-USE-11). | `appearance: StateFlow<Appearance>` | C-Prefs, `SystemAppearance` port |
| **C-Failures** | Turn Photopher's own failures into what the user sees (REQ-NFR-REL-01, 6.1; list below the table). It classifies exceptions and SQLite errors as disk full, damaged data or other, and keeps M-25 to one at a time. | `report(failure: AppFailure)`; `classify(throwable): AppFailure` | C-Messages and C-Dialogs (through a `UserNotices` port), C-SessionMarker |
| **C-Repair** | At startup, after the window has opened (4.1) and before the catalog is used or settings are written, check the catalog and the settings **separately** (6.2, ADR 0019). Each damaged part is restored from its backup; with no usable backup of that part, only that part is reset (settings to defaults, silently; the catalog afresh, with M-33). If nothing is damaged, ask C-Backup to keep a new backup (a "clean start"). | `checkAndRepair(): RepairOutcome` with one result per part: catalog (Clean, Restored, StartedAfresh) and settings (Clean, Restored, ResetToDefaults) | C-CatalogDb, C-Backup, C-SettingsFile, C-SessionMarker |
| **C-Edit** (Stretch) | Pending edits, saving a copy, changing the original safely with its one hidden temporary file, and the startup check for an interrupted change (section 9). It is the `JobRunner` for EditSaved, which always keeps the photo's identity, and it submits that job. | — | C-PhotoAccess, `FileSystemPort`, `LockJobs` |

C-Scanner, for each reachable tracked folder in the scope:
- probes the folder before walking it, and again before marking anything missing;
- walks the folder;
- compares each file's staleness fingerprint with the catalog;
- reads the details of new and changed files;
- decides same-or-different for changed files with C-IdentityRule;
- classifies, unless the user's choice or the copies folder decides;
- makes previews and runs the edition's analyzers;
- marks absent files **missing**, except rows that another tracked folder covers through a path
  this walk does not enter (a tracked folder inside a hidden or system folder of this one). Those
  rows belong to that folder's own walk, so they never flip between missing and present;
- records, per folder, whether it directly holds any supported file or any folder stored only
  online, or is itself a tracked folder stored only online (`FOLDER.holds_online_only`). A folder
  stored only online is never listed (2.3, C-Files). C-Library derives each tracked folder's flag from the
  folders it covers, so a nested tracked folder has its own flag and the outer folder's flag
  includes it. This drives the Folders line (REQ-SCAN-30); nothing else about those files is kept.

**C-Scanner's pipeline.** The walk-and-process part of C-Scanner is built first, for the
performance baseline. The first-run feature then completes C-Scanner on top of it (the rules
above, probes, missing marking, skipped items, change sets) without replacing it. A scope given to
the pipeline is a list of root folders, each with its drive identity: the performance baseline
passes its generated library with a placeholder identity; later, each tracked folder brings its
recorded drive. The stages each have one role and are joined by bounded channels (5):

1. **Walker** (one coroutine, on IO). It lists folders depth first through `FileSystemPort` and goes
   into `Directory` entries only (a `Link` is never entered). For each file it reads, in bulk per
   folder or per scope (the LLD decides which), the catalog's stored fingerprint and photo ID
   (`CatalogReader`), and the fingerprint each photo's stored preview was made for
   (`ThumbnailStore`, the same comparison as `staleOrMissing`). A file is **unchanged** only when
   its fingerprint matches the catalog's **and** it has a preview made for that fingerprint. Every
   other file goes on: new, changed, with no preview, or with a stale one. This holds from the performance baseline
   on. It counts what it finds as it goes, for the early "about" total.
2. **Readers** (up to 8, on IO). Each reads one file's bytes, once, through C-Files.
3. **Processors** (up to 3, on CPU). Each reads the details (`MetadataReader`), then **decodes once**
   at the preview's cover size (`ImageDecoder`: orientation applied, scaled decoding or a HEIC
   thumbnail where possible, 6.5), then renders the preview JPEG (`ThumbnailMaker.render`). Nothing
   is stored here.
4. **Analyzers** (AI edition only, on the AI context). Each `PhotoAnalyzer` gets the same decoded
   picture; nothing is decoded a second time.
5. **Batch writer** (one coroutine; its writes run on the writer context). It collects results into
   batches of a few hundred, and also writes a part batch after about a second so progress keeps
   moving. For each batch it writes one catalog transaction, which gives the rows their photo IDs.
   Then it writes one preview transaction (and later one embedding transaction) keyed by those IDs.
   The catalog goes first. A stop between the two, whether a cancel or the process ending, leaves
   rows whose previews are missing, or, for a changed file, made for its old fingerprint. The next
   run's walker finds each of those previews missing or stale and sends the file on again. The row
   is updated in place and the preview made for the current fingerprint.

More rules for the pipeline:
- **Per-file problems** (damaged bytes, a failed read) become a per-file result, never a stopped
  scan. The decoded picture is let go as soon as the preview and the analyzers have it.
- **The stages are separate classes**, so the timing harness can also run the walker alone and the
  processors alone on chosen files (6.5).
- **The performance baseline's part applies no rules.** It does no classification (rows are written
  as photos), identity, presence, hidden or system skipping, or guards. Its comparison is the
  fingerprint plus a preview made for that fingerprint (stage 1), and a changed file is updated in place. The
  first-run feature adds these inside the same stages. The walker's comparison becomes the full
  decision of what each file needs (4.2: missing rows coming back, a missing embedding too), and
  the writer gains missing marking and change sets.

**Completing the scanner, in steps.** The first-run feature completes C-Scanner for **new files**;
the startup check's feature adds identity, presence and missing marking; later features add the
classifier, the online-only Folders line and the skipped-item messages. Each step adds rules inside
the existing stages and keeps their channels and contexts. What the first-run step adds:
- **C-Scanner wraps the pipeline** and is the `JobRunner` for FirstScan. For each tracked folder in
  the scope it probes the folder (C-Reachability's on-demand probe: the folder exists and its drive
  has the recorded identity), runs the pipeline over it, and returns a `ScanResult`. A scope root
  carries its `TrackedFolderId` as well as its path and drive identity. The probe comes in with
  this step because C-Scanner already depends on it (2.3 table); it is a few calls over C-Files'
  `attributes` and C-Drives, with no polling.
- **A tracked folder the probe finds unreachable** (for example a suggested folder deleted or
  unplugged between Welcome and the scan) is left as it is: it is not walked, nothing is written
  for it, it is not a skipped item and the job does not fail; the `ScanResult` names it among the
  folders that couldn't be reached. It stays tracked, holds no photos, so it has no tile, and the
  next check that reaches it walks it. (Showing it as unreachable comes with reachability.)
- **A `Refused` listing or read** never happens in normal running: the scope's roots are tracked
  folders, so everything below them is allowed, and a folder can only stop being tracked outside a
  lock. So a `Refused` during a scan means a bug. It is still handled as a result, not thrown:
  it is treated like a folder or file that can't be read (a skipped item) and the walk goes on,
  so one bug never stops a scan or touches a file. It is logged once C-Logging exists, and a unit
  test fails if a scan of a tracked folder meets one.
- **The walker's rules:** below the root, a `Directory` entry with the hidden or system flag is
  not entered and not counted, and is not a skipped item; the root itself is always walked, even
  when hidden (REQ-SCAN-29). A `File` entry stored only online is passed by as if absent; a
  `Directory` entry stored only online is not listed (the online-only flag on each entry, 2.3,
  C-Files). A folder that can't be listed (`NotAllowed` or `Failed`) becomes a skipped folder.
- **Folder rows.** The writer creates the row of every folder between the tracked folder and each
  folder that directly holds an image, with its parent link (3.2), in the same transaction as the
  images, so the folder tree in the snapshot is complete within each tracked folder.
- **Skipped items.** A read that fails with `NotAllowed`, or a file whose details, decode or render
  give `Damaged`, is a skipped item (`NOT_ALLOWED` or `DAMAGED`). A read that fails for another
  reason re-probes the tracked folder first (4.2): if the folder is gone, the scanner stops on that
  folder and records nothing more for it; otherwise the file is a skipped item too. A damaged file
  gets no catalog row, only its skipped item. When a tracked folder's walk finishes, its skipped items
  replace the ones recorded for it, in one transaction; a walk that is stopped part-way leaves the
  earlier list as it was. Nothing shows them until the skipped-items feature.
- **Every row is a photo** (`auto_verdict = PHOTO`) until the classifier arrives (its step is below).
- **Change sets.** Every catalog transaction the scanner causes emits its change set (2.3,
  C-CatalogDb), which C-Library follows.
- **Progress.** The pipeline's counts feed the lock state (`done` and `aboutTotal`, ADR 0012):
  `aboutTotal` is the walker's found count so far, and `done` is every found file that has been
  decided (unchanged, written, damaged or skipped). The panel shows them; what it shows before the
  walker has found anything is left to the LLD (it changes no contract here).

What the startup check's step adds (identity, presence and missing marking; ADR 0007). It applies to
every job from then on, the first scan included:
- **C-Scanner is also the `JobRunner` for StartupCheck.** Its scope is every tracked folder, read
  from the catalog when the job runs, **less each tracked folder that another tracked folder's walk
  reaches** (`reached_by_outer` true): that walk already covers its rows and skipped items, so its
  files are not walked and counted twice.
- **The walker's full decision.** The catalog's stored files of a folder now carry each row's
  presence and identity (date taken, make, model). For each listed file:
  - no row: **new**;
  - a `MISSING` row with the same fingerprint: **returned** (read once to remake its preview; the row
    becomes present again with its ID);
  - another fingerprint, whatever the presence: **changed** (read once, judged by C-IdentityRule);
  - the same fingerprint with no preview, or one made for another fingerprint: read again and the row
    updated in place (as before);
  - otherwise **unchanged**, not opened.
- **Identity.** A processor judges a changed file as soon as its details are read: **Same** updates
  the row in place, keeping its ID (a `MISSING` row becomes present again); **Different** makes the
  writer delete the old row and insert a new one in the same catalog transaction. Dates are compared
  as the catalog stores them (to the second). A changed file that can't be read or is damaged now
  leaves its row exactly as it was.
- **What the walk did not find.** For each tracked folder, the walker records the folders it listed,
  the present rows of a listed folder whose file it did not list as a supported local file (gone,
  stored only online, now a folder or a link), and the places whose rows must stay as they are: each
  folder it could not list (`NotAllowed`, `Failed`, `Refused`, or the root itself `Absent`) and each
  tracked folder strictly inside it that its walk does not reach (`reached_by_outer` false). A read
  that returns `Absent` adds that file's present row to what was not found. A folder stored only
  online is not listed, so the rows under it are not found (REQ-SCAN-30).
- **Missing marking**, once the tracked folder's walk has finished and C-Reachability's probe says it
  is still reachable on its own drive: one catalog transaction marks `MISSING` every present row the
  tracked folder covers that is under no kept place and was either not found in a listed folder or
  sits in a folder the walk did not list. It then writes the skipped items, as before. A folder that
  went during the check (the probe, or the walk's own gone check) marks nothing missing and writes no
  skipped items.
- **A known file that can't be read now** (damaged, not allowed, a failed read with the folder still
  there, or in a folder that can't be listed) keeps its row unchanged and present, and is a skipped
  item (the folder as one skipped item). `MISSING` keeps meaning gone or stored only online (3.2).
  A missing row whose file is back but can't be read stays missing; a later check that reads it
  finds it changed or returned.
- **Counts.** `ScanResult.Finished` also counts the rows made missing and the rows replaced, and a
  replaced row counts as a new photo (4.2's M-31 summary).

What the add-a-folder step adds:
- **C-Scanner is also the `JobRunner` for FolderAdded.** Its scope is the added folder alone, even
  when another tracked folder's walk reaches it: its files are then already rows, found unchanged,
  so the lock is short.
- **`reached_by_outer` kept up to date.** After each tracked folder's walk, once the probe says it
  is still reachable and **before** missing marking, the scanner works out the flag again for every
  tracked folder whose innermost containing tracked folder is the one just walked (the same
  attribute reads as C-Tracking's, nothing opened) and writes any change in one transaction, with a
  change set C-Library follows. Missing marking then keeps the rows of a folder that has just become
  unreached, so they never flip to missing and back. A tracked folder that is no longer there keeps
  its flag, so the walk still marks its rows missing.
- **Inner folders linked into the outer tree.** Each tracked folder the walk reaches is then linked
  into the walked folder's tree (`CatalogWriter.linkInnerFolders`: the folder rows between them
  written, parent links corrected, one transaction, change set `foldersPut`). Without it, a folder
  added around known folders finds their rows unchanged, writes nothing for them, and its group
  would not hold their photos.
- **M-19's figures.** For FolderAdded, `ScanResult.Finished` carries the added folder's summary: the
  number of present photos it covers, less those of tracked folders inside it that are not reached
  (the number its tile shows), or, when a containing tracked folder's walk reaches it, that folder's
  friendly name ("already in Photopher").

What the left-out images step adds:
- **Judging.** A processor judges each file it reads (new, changed or returned) with C-Classifier as
  soon as its details are read and **before decoding for the preview**. Only for the small images
  C-Classifier can't settle does it first look at the pixels, from the bytes already read (one that is
  a photo is then decoded again for its preview). A left-out image gets no preview and is not analysed; only its row is written. So a broken image that is left out
  is not noticed as damaged, but one that needed the look is a damaged photo.
- **The verdict is judged afresh on every read, and the user's own choice then wins.** The filter's verdict
  is stored for every file read. Whether the file gets a preview (and counts as a new photo) follows the
  result, her choice included; the stored files of a folder carry her choice for this. A different file at
  a known place starts with no choice.
- **The walker's "unchanged" rule** is now: present, the same fingerprint, and **a preview if it is a
  photo**. The stored files of a folder carry each row's effective verdict, so an unchanged left-out
  image is never opened again.
- **Counts.** `ScanResult.newPhotos` counts only new rows judged photos, and `newLeftOut` only new rows judged no photos. In both a different file at a
  known place is new and an image that came back is not. M-19's figures also carry the
  number of left-out images the added folder covers, counted the same way as its photos, so images
  Photopher already knew are included.

C-Scanner itself stays free of UI and of the work queue: it reports progress through the
`ProgressSink` its runner is given, and its result through `ScanResult`.

C-GoneFile marks one row missing, through the catalog writer, only when all of these hold; it opens nothing:
- **every** tracked folder that covers the file (one can lie inside another) is reachable on its own drive, both
  before its file is looked at and after, so a drive pulled out in between marks nothing;
- the file isn't there, is stored only online, or is a link now: what the scanner would find gone too. A file that is
  locked, not allowed to be read or damaged is **still there**.

The write itself checks that the row is still present and says whether it changed it, so of a check and a user action that
both find a photo gone, only one takes it out (4.10). A full disk is a value and changes nothing.

C-Tracking covers:
- suggestions, with their names filled in (REQ-SCAN-02, 33);
- add checks, returned as an `AddCheck`: already tracked (same drive and place), inside a tracked
  folder, the top of a drive (with its label), and **`SamePlaceOnOtherDrive(existing)`**, which
  carries the existing tracked folder (its friendly name and its drive's stored label) so D-16 or
  D-07 can show their extra line. The folder is still added as a separate tracked folder
  (REQ-SCAN-01, 23);
- adding, with the friendly name, the drive's identity and **label** recorded (the label is
  refreshed whenever the drive is seen again, so S-06 can say which drive a folder is on while
  that drive is unplugged). Where two tracked drives share a label, C-FoldersUi uses the UX's
  fallback (left open for the UX step);
- adding also works out **`reached_by_outer`** for the new folder when it lies inside another
  tracked folder on the same drive: from the hidden and system bits of the folders between the
  outer folder and the new one (attributes only, nothing opened). It is false if any of them is
  hidden or system, so a folder inside a hidden folder is its own top-level group from the moment
  it is added. Later walks of the outer folder keep the flag up to date. A new outer folder added
  around existing tracked folders sets the flag for each of them the same way;
- renaming, with no lock, no file access and no change to the allowed places (`FolderNaming`, the port C-FoldersUi uses);
- stopping: the impact report for D-08, then forgetting (4.8), with no lock and no file access (`FolderStopping`, the port C-FoldersUi uses);
- the copies folder, always tracked (Stretch);
- **holding a folder picked during a lock**, and continuing when the lock ends (ux.md 3.4).

More on C-Tracking:
- **Suggestions** come from `KnownFolders` (Pictures, Desktop, Downloads, in that order). Each
  must exist, checked with `attributes(path)`, which opens nothing. A known folder that is itself a
  sync root is dropped: `KnownFolders` also returns the sync roots named by the user's environment
  (OneDrive's `OneDrive`, `OneDriveConsumer`, `OneDriveCommercial`), and the rule compares path
  keys. So Pictures redirected **inside** OneDrive is suggested, and the OneDrive folder itself
  never is. The rule is pure, so a fake `KnownFolders` tests every case.
  A known folder that is itself stored only online is still suggested: its attributes say it
  exists, and REQ-SCAN-30's rule applies at the scan, not at Welcome. Its scan does not list it
  (2.3, C-Files), so it gets no tile, and if it is the only folder chosen My photos shows the
  "nothing found" empty state. It is walked at the first check after its contents come back; the
  Folders line that explains it comes with the online-only note feature. Each suggestion's name is
  filled in by C-NameRules' rules, unique among the suggestions and the tracked folders.
- **`addSuggested(chosen, completingWelcome)`** prepares each chosen suggestion exactly as `add`
  does (drive identity and label from `DriveInfo`, name and name key, `reached_by_outer`), then
  writes them all in one catalog transaction, together with the Welcome-completed flag when
  C-Welcome asks for it. A full disk changes nothing.
- **Allowed places.** C-Tracking keeps the set of tracked places (each tracked folder's path key,
  plus the copies folder; the guard compares paths only, and which drive is there stays
  C-Reachability's question) in memory, loaded from the catalog at startup by C-Root, before
  C-Files serves any read. It updates the set right after each tracked-folder transaction commits:
  **adding** updates it before any job for the new folder is sent, so the scan's first read is
  already allowed; **stopping** removes the folder only after its transaction commits, and one entry only, as the same place can
  be tracked on two drives. The set is
  immutable and swapped atomically, so the guard reads it from any thread with no lock. It
  implements the `core` port `AllowedPlaces` (`allows(path): Boolean`), which C-Files' guard asks
  (2.3, C-Files; 2.4).
- **Adding a folder** (built with the add-a-folder feature). The UI asks `FolderPicker` for a folder
  and passes it to `checkAdd(path)`, which reads only attributes and drive details and gives an
  `AddCheck`:
  - `AlreadyTracked(folder)`: a tracked folder has the same drive identity and path key (D-13);
  - `DriveTop`: `isDriveTop` says so. **Interim until the whole-drive feature (D-07):** nothing is
    added and nothing is shown, from My photos and Welcome alike, so a drive is never tracked
    without its warning;
  - `CanAdd(picked)`: the folder with its drive details, its path key, its own name cut to 40
    characters (the filled-in name) and the friendly names in use, for D-16's checks;
  - `CantUse`: the path is not a folder (its attributes say so) or its drive can't be read; nothing
    happens, as for a cancelled picker, and a developer line says why.

  `add(picked, name)` works out the new folder's `reached_by_outer` from its innermost containing
  tracked folder on the same drive, and for every tracked folder inside the new one whose
  innermost containing folder is now the new one, its flag towards the new one (attributes only).
  It writes the tracked folder, its drive's label and those flag changes in **one** catalog
  transaction (a full disk changes nothing), adds the folder to the allowed places, then sends
  `FolderAdded(folder, name)`. The same-place-on-another-drive check is the whole-drive feature's;
  until then such a folder is simply added as a separate one.
- **Welcome's picked folders** go through the same `checkAdd`. A picked folder becomes a
  `Suggestion` with no known-folder kind, tracked by `addSuggested` with the ticked suggestions.

C-Library:
- **Loading and following.** C-Root has C-Library load the snapshot from the catalog (present photos
  only) after C-Repair and migrations and **before anything else can write** (4.1, 4.16), and
  C-Library collects the change sets from then on. So no change set is missed between the load and the first write.
- **Applying.** C-Library keeps a private working model and applies each change set to it as it
  arrives. Change sets carry the values that changed (2.3, C-CatalogDb), so applying them needs no
  catalog read. Publishing copies the working model into a new immutable snapshot with a version
  number, at most every 300 ms while a lock is on and at once otherwise, and once more when a lock
  ends, so the last batch always shows.
- **Up to date on request** (`upToDate()`). C-CatalogDb puts a **mark** among its change sets (the `ChangeMarks` port), behind those of every
  write that has returned; when C-Library meets the mark it has applied them all, publishes what still waits, and answers. Watching for "the next snapshot" would not do: a
  job may change nothing, and a `StateFlow` skips values. The answer also names the photos whose **files** took them away since the
  last request: made missing, replaced, or changed and now left out by the classifier. What the user took out herself, or that belonged to a folder she stopped using, is never among them.
  And it names the photos still there whose files were read again. Waiting for it took 2 to 5 ms with 10,000 photos just written or just gone (one throwaway timing).
- **A photo's summary has its file name**, because M-06 names a photo whose row is deleted when a different file took its place. (Estimate: about 3 MB at 50,000 photos.)
- **Cost (estimate, not measured).** Publishing copies the snapshot's arrays and maps, up to about
  25 MB of objects at 50,000 photos per copy. Estimated at a few milliseconds plus the garbage it
  leaves, so the 300 ms cadence should cost about 1 to 2% of one core during a scan. If a later
  timing shows more, the working model can keep unchanged parts shared between snapshots
  (structural sharing) without changing C-Library's contract.
- **Contents, in steps.** The first-run feature puts in present photos (ID, folder, the details
  ordering needs), the folder rows with their parent links, and the tracked folders with their
  friendly names and `reached_by_outer`. The startup check adds the presence kinds of change set:
  photos made missing, replaced or removed leave the snapshot, and returned photos come back with
  their summaries. The left-out images step adds the **left-out count**: the working model keeps the
  IDs of the present left-out images, loaded with the snapshot and then kept by the change sets, so
  the count never needs the catalog. Making albums adds the **albums**, each with the photos shown in
  it (below). Reachability and the online-only flag join with their features.
- **An album's places outlive its photos' coming and going.** The working model keeps **every** album
  place the catalog has, also those of images that are missing or are no photos now, and publishes only
  those whose photo is in the snapshot. So a photo that becomes one again (by a mark, an Undo, or a check
  that judges or finds it again) is back in its albums without its change set saying so. A place goes only
  when it is taken back or out, its image's row is deleted (replaced or removed), as the catalog's cascade does, or
  its album is deleted.

C-WorkQueue:
- **One job at a time**, from the lock-job channel (5). FirstScan arrives with the first-run
  feature, StartupCheck (`LockKind.STARTUP_CHECK`, no arguments: its scope is read when it runs)
  with the startup check; the other kinds join with their features.
- **The lock state** is `Idle` or `Locked(kind, done, aboutTotal, startedAt)` (ADR 0012). The runner's
  progress updates it; it is a `StateFlow`, so a fast scan's many updates are conflated and the UI
  draws only the latest.
- **The lock always ends.** A job that finishes, is stopped by a full disk, or throws ends the lock
  and emits its `LockOutcome` (`JobStopped(DiskFull | Unexpected)` for the last two). Until
  C-Failures exists, a stopped job is reported only on the error output; the lock still ends, so the
  window never stays locked. Cancellation (the window closing) is not a failure and emits nothing.
- **The lock ends only when the library has caught up.** Before and after each job the queue asks C-Library to be up to date
  (`LibraryCatchUp`), then ends the lock, then emits the outcome. So the outcome brings a snapshot with **all** of the job's changes and none
  made after the lock, also when the job stopped early. If the library can't catch up, that is reported, the lock still ends, and the outcome tells of no changes.

C-Review:
- lists left-out images by folder, with headings of the friendly name plus real folder names;
  ignored images too (Stretch). The list is read from the catalog through `CatalogReader` (the
  snapshot holds only photos and the count), and re-read when a change set touches images;
- marks an image as a photo or not a photo **at once, with no lock**, and makes a new photo's
  preview in the background;
- **"None of these are photos"**, offered on every folder heading with at least one waiting
  image, marks every image of that folder still waiting
  for review as not a photo, in **one catalog write and one change set**, with no lock. The mark
  records exactly which images it changed, so its Undo puts back only those;
- **takes a photo out of My photos** from the photo view (CHG-03): it joins the images waiting in S-12;
- offers undo of each mark: one from S-12 (single or whole folder) while S-12 is open, one from the photo
  view while its message shows. **Undo restores the choice each image had before that mark**, which may be
  none, and only on images that are still present and still have the choice the mark gave them;
- shows an image on request. A file that isn't there gives `NotThere`, and C-ReviewUi asks C-GoneFile about it.

What the left-out images step builds of it: the list and showing an image. Folder headings come from
C-Grouping (`folderHeading`), which knows the top-level groups. Showing reads and decodes exactly as
C-PhotoAccess does (one shared reader: guarded read, orientation from the bytes, decode to fit), but
keeps nothing in memory afterwards. An image that isn't there is settled by C-GoneFile, which C-ReviewUi asks (4.9).
Until the unreachable feature, every other problem gives `Damaged` and the row stays. The list is read each time S-12 opens, and again when the library changes
(4.9).

What the marking step builds of it. Two parts, one role each: the list (`Review`) and the marks (`Marks`,
behind the `ImageMarks` interface that S-12 and the photo view share). Every mark is one catalog write
that names the verdict the images must have now (waiting, or photo), so an image that is no longer in that
state is left alone; it returns the images changed, each with its choice before and after, and that record
is what Undo gives back to the catalog. A full disk is a value and changes nothing.

An image that becomes a photo, by **It's a photo** or by Undo, gets its preview in the background, in the
application's scope, straight after the save: read through C-Files, its orientation from those bytes, made
and stored by C-ThumbMaker under the file's fingerprint as it is now (a file changed since the last
check is still read again as a changed one by the next, as its row has the old details). One stored only
online is not read. If it can't be made the choice stands and the next check makes it, because a photo without a preview is not "unchanged". After storing, the
catalog is asked again and a preview of an image that is no longer a photo is removed. Two previews of one
image are never made side by side, so an old one's removal can't take a newer one with it.

C-Failures shows:
- disk full during a lock (M-25), on a user action (M-26), or on its own work outside a lock (M-25
  "no work stopped");
- a lock job stopped by something unexpected (M-27);
- an unexpected failure outside a lock that it can't carry on from (D-15);
- at startup: "stopped unexpectedly last time" (M-28) or "repaired" (M-29). Neither is shown when
  the catalog started afresh: M-33 is not a notice but a box on S-01, owned by C-WelcomeUi. A
  silent settings reset shows nothing.

C-PhotoAccess and C-Share (built with the photo view):
- **Loading** a photo reads where its file is from the catalog (`CatalogReader.image`), reads the
  file through C-Files, reads its orientation from those bytes (`MetadataReader`), and decodes it
  through C-Decoder at the target. The view's target is a fit-within box the size of the largest
  screen in real pixels (its logical size times its display scale; full HD when no screen is
  known), chosen once at start by C-Root, so resizing or moving the window never decodes again:
  the photo area only ever draws the picture smaller, with high-quality filtering.
- **Prefetching** decodes the previous and next photos in the application scope and keeps them,
  with the photo last loaded, in a cache of at most three pictures (6.5, memory). A new prefetch
  cancels and drops the pictures of photos that are no longer neighbours. A cached picture is used
  only if the file's size and modified time (C-Files' `attributes`, which opens nothing) are what
  they were when it was read, and it is not stored only online or a link now, so a file changed meanwhile is still decoded as it is now. A load
  asked for while the same photo's prefetch is running waits for that prefetch rather than
  decoding twice.
- **A file that isn't there or is stored only online gives `NotThere`.** A neighbour read ahead that gives it is
  not kept: it is looked for again if she steps to it.
- **Until the unreachable feature** (C-Reachability's states in the photo view), every other problem reading the
  file (not allowed, the guard refusing, a failed read) and every problem decoding it gives `Damaged`;
  `Unreachable` arrives with that feature.
- **Facts** for the details panel come from the catalog row: date taken, camera make and model,
  the file name and the folder's place, as recorded at the last check (REQ-SCAN-09: the details
  are brought up to date at the next check). The folder's real names from the top-level tracked
  folder down come from C-Grouping's `folderNames`, so they never use the folder's name in
  Photopher (REQ-SCAN-33).
- **Copying** loads the photo at most 24 megapixels (`TargetSize.AtMostPixels`), never from the
  view's cache, and puts it on the clipboard through the `Clipboard` port. AWT converts it to
  every clipboard format at once when it is put on, which the development machine measured at
  about 1.7 s for 12 megapixels and 3 s for 24 megapixels; the copy runs off the UI thread, and
  M-01 shows when it is done. While one copy runs, another request is ignored.
- **Unexpected exceptions** (a catalog read that throws) are not caught here; they reach the
  caller's coroutine scope and so the app's uncaught-failure handling (6.1), until C-Failures
  takes over user actions.

#### data

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-AppDirs** | Where Photopher keeps its own files, where its bundled files are, and where the copies folder is (ADR 0005). The app data root is given to it by C-Root, so tests pass a temp folder. `nativeDir` and `modelDir` are inside the app's resources folder, read from the `compose.application.resources.dir` property, which Compose sets both in the installed app and when run from Gradle (6.13). | `appData`, `catalogFile`, `backupDir`, `previewFile`, `settingsFile`, `logDir`, `nativeDir`, `modelDir` (AI), `copiesFolder` (Stretch) | — |
| **C-CatalogDb** | The SQLite catalog (SQLDelight; more below the table). It owns the schema and migrations, the store's development generation and its catalog identity (3.6), and implements `CatalogReader` and `CatalogWriter`. Disk-full and damaged-data SQLite errors come back as results. | SQLDelight queries behind the two ports, including a batch write (one transaction, the batch's photo IDs in order) and the stored fingerprints of a folder or scope; `changes: SharedFlow<ChangeSet>`; `identity`; `quickCheck()` and `compactCopy(to)` (C-Repair's and C-Backup's operations, timed by the performance baseline before those exist) | sqlite-jdbc, SQLDelight |
| **C-Backup** | Keep the backup of the catalog and settings taken at each clean start, and give it back for a restore. It never replaces the last good backup until the new one is complete. | `takeBackup(): BackupResult`; `latestUsable(): Backup?` | sqlite-jdbc (`VACUUM INTO`), C-AppDirs |
| **C-SessionMarker** | Tell whether the last run ended unexpectedly: a marker file created at start and removed at a normal close. Also the "repair requested" marker, written when damage is found while running. | `startSession(): LastRun` (Normal, StoppedUnexpectedly, RepairRequested); `endSession()`; `requestRepair()` | file in app data |
| **C-ThumbStore** | The preview store: one 240 px square JPEG per **present photo**, in its own SQLite file, through SQLDelight (ADR 0006). It follows the catalog's change sets: a preview is deleted when its photo is removed, becomes missing, or stops being a photo. It is opened with the catalog's identity and starts empty when that differs from the one it recorded (3.6). | `open(catalogIdentity)`, `get(id)`, `put(id, locationKey, fingerprint, bytes)`, `putAll(previews)` (one transaction, for the scanner's batches), the fingerprint each of a set of photos' previews was made for (for the walker; the same comparison as `staleOrMissing`), `staleOrMissing(catalog)`, `pruneOrphans(catalog)`; `stored: SharedFlow<Set<PhotoId>>`, the photos whose previews each committed transaction stored; `followCatalog(changes, scope)` (returns once subscribed) | SQLDelight, sqlite-jdbc |
| **C-SettingsFile** | Read and write `settings.json` atomically (kotlinx.serialization). It reports a damaged file to C-Repair instead of silently using defaults. A file that can't be read, or doesn't parse (an unknown value included), is Damaged; a setting it doesn't know is ignored, and one that is missing has its default. | `load(): SettingsLoad` (Ok, Missing, Damaged), `save(settings): SaveResult` | kotlinx.serialization |

C-CatalogDb is **the single writer**. Every write runs on it. After each committed transaction it
emits a `ChangeSet`, which C-Library and the derived stores apply. A change set lists:
- photos added, changed, replaced, made missing (by a check, or apart from those, found gone on use, 4.10), returned and removed;
- folders and tracked folders, with their names;
- albums;
- verdicts.

The change-set contract:
- **Values, not just IDs.** A change set carries what its transaction wrote that the snapshot needs
  (for an added or changed photo, its `PhotoSummary`; for a folder, its drive, path key and parent;
  for a tracked folder, its name and `reached_by_outer`), so C-Library applies it without reading
  the catalog back. Kinds of change with nothing the snapshot needs carry IDs only.
- **Order and delivery.** It is emitted on the writer context after the commit, in commit order,
  and never dropped. A slow collector makes the writer wait at its next emit (a bounded buffer),
  which slows the scan rather than losing a change.
- **Previews come after.** A batch's change set is emitted when its catalog transaction commits,
  before its previews are stored (C-Scanner's pipeline). A collage cell asked for in between finds
  no preview; C-ThumbCache fills it when C-ThumbStore's `stored` names that photo (4.16).

**What the first-run feature adds to the catalog.** The `APP_STATE` row (Welcome completed; the
started-again flag's column is there from the start, set only once C-Repair exists) and the
`SKIPPED_ITEM` table; writes for tracked folders (with the Welcome flag in the same transaction),
folder chains with parent links, a tracked folder's skipped items replaced in one transaction, and
change sets; reads for the snapshot's load, the tracked folders and the app state. It raises the
catalog's development generation (3.6), which also empties the preview store through the new
catalog identity.

**What the startup check adds to the catalog.** No schema change. The stored files of a folder carry
each row's presence and identity details. The batch write classifies each row as it writes it:
inserted (**added**), updated while present (**changed**), updated while `MISSING` (**returned**,
present again with its summary), or a different file at a known location (the old row deleted and a
new one inserted: the old ID is **replaced**, the new row **added**). A missing-marking write takes
one tracked folder's walk findings (3.2, "Presence"; C-Scanner) and marks the rows in one
transaction, emitting the IDs **made missing**. **Removed** (a row deleted with no new one in its
place) comes only from stopping to use a folder. Kinds the
snapshot only drops (made missing, replaced, removed) carry IDs only.

**What the left-out images step adds to the catalog.** No schema change: the verdict columns are
already there. The batch write stores each row's verdict. A row it leaves present and left out is
listed by ID in the change set (**left out**), whether it is new or was a photo before; a row she said is no photo is
listed (**not a photo**) only when it was missing and is back; a row judged a
photo is listed as added, changed or returned, with its summary. Reads: the left-out images with their
folders for S-12, the IDs of the present ones for the snapshot's load, and a tracked folder's counts
of photos and left-out images. The development generation is raised once, so that every image is
judged (3.6).

**What marking adds to the catalog.** `user_verdict` gains the value `LEFT_OUT` (3.2), so the development
generation is raised. Two writes: give a set of images a choice, and undo that. Both emit one change set by
what each image now is: a photo is listed as **added** with its summary, a waiting image as **left out**, and
one she said is no photo as **not a photo** (new, IDs only: the snapshot and the preview store drop it). The
reads behind the left-out count and list go by the effective verdict; the list can also be asked for given
images that no longer wait, which S-12 uses for the rows she has marked.

**What making albums adds to the catalog.** The tables `ALBUM` and `ALBUM_PHOTO` (3.2), so the development
generation is raised. A port of their own, `AlbumWriter`, implemented by C-CatalogDb beside `CatalogWriter`:
the scanner and the marks have no use for it. Three writes, each one transaction: make an album, with its
first photo or with none; put a photo in an album; take that back. Only a present photo can be put in, and a
place that is there already is left alone: the write says whether it added anything. A change set lists new
albums (with their first photo) and album places added and removed. The snapshot's load reads every album
and every place.

**What tidying albums adds to the catalog.** No schema change. `AlbumWriter` gains three writes, each one
transaction. **Rename** keeps the album's row and places. **Delete** takes the album and all its places, also those
of images not shown now, and touches no image row. **Put back**, the undo of a take-out, differs from putting a photo
in: it also takes an image that is missing or no photo by now, so the photo is in the album again if its file
returns. Each says whether it changed anything. A change set lists albums **renamed** (with the new name) and
**deleted**; whoever follows drops a deleted album's places with it.

**What renaming a tracked folder asks of the catalog.** No schema change: one row gets a new name and name key, in
one transaction. The change set lists the folder as it now is, among the tracked folders changed.

**What stopping to use a folder asks of the catalog.** No schema change. One write forgets a tracked folder (4.8). Its change set
lists the photos and left-out images **removed**, missing ones too; the folder rows removed; those that stay with their parent link
cleared; the tracked folders whose flag changed; and the tracked folder removed. One read says whether any present image under
a place, but for other places in it, has a choice.

**What adding a selection asks of the catalog.** No schema change. Making an album, putting photos in and taking them
back take a **set** of photos, one photo being a set of one, and stay one transaction and one change set each. Putting
in says which photos it added and which were in the album already; one that is no present photo by then is neither.

**C-ThumbStore follows the change sets.** C-Root starts its follower right after C-Library has
subscribed and before anything can write (4.17). For each change set with photos made missing,
replaced or removed, or images left out or not photos, it deletes their previews in one transaction of its own on the writer context
(section 5, "Notifications"). A preview deleted late, after the same photo's returned preview was
already stored, is found missing by the next check and made again. A deletion that fails (disk
full, or anything else SQLite throws) is written to the error output and following goes on: a
preview left behind is only an unused row, and the walker never trusts a missing row's preview.

#### media

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Metadata** | Read a photo's own recorded details from bytes given by C-Files: date taken, camera, GPS, orientation, pixel size, classifier facts (REQ-BROWSE-04). It never uses file dates for the photo's date. | `read(source): MetadataResult` | metadata-extractor |
| **C-Decoder** | Decode a supported image to pixels, the right way up, optionally scaled down. JPEG, PNG and WebP through Skia; HEIC through C-Heif (ADR 0009). The format is detected from the bytes. Its core works on bytes already read; its path form reads only through C-Files. A JPEG is decoded at a reduced scale when the target allows it and Skiko offers it (6.5). | `decode(bytes, orientation, target): DecodeResult`, where the target is a cover size (previews), a fit-within size (views; it may arrive with the performance baseline's photo-open timing) or a most-pixels size (the clipboard copy's 24 megapixels; never scaled up); `SeeThroughCheck.look(bytes)`: see-through, solid or unreadable (a pixel counts when it is more see-through than solid); `decode(path, target)` (reads through `FileSystemPort`, from the performance baseline) | Skia (Skiko), C-Heif, `FileSystemPort` |
| **C-Heif** | The HEIC boundary. It decodes HEIC **from bytes** (read by C-Files; it never opens the path itself) through the bundled libheif, via the FFM API. It uses the file's embedded thumbnail when that is large enough. | `decode(bytes, maxSize)` | libheif + libde265 (native, decode only), JDK FFM |
| **C-ThumbMaker** | Make one preview: decode at reduced size, orient, centre-crop to a 240 × 240 square, encode JPEG at the one fixed quality (6.6), and store it. It takes the bytes its caller already read (C-Review reads the file of an image that becomes a photo). The scanner uses only its **render** step (crop and encode a picture already decoded) and stores previews in its writer's batches (C-Scanner's pipeline), so a file is read and decoded once. | `make(id, source): ThumbResult`; `render(picture): preview JPEG or Damaged` | C-Decoder, C-ThumbStore |
| **C-Country** (Should) | Country from a GPS position, offline: the containing country, else the closest (REQ-GROUP-08). | `countryAt(lat, lon)` | JTS, bundled Natural Earth data (ADR 0014) |

#### platform

Each is a port implementation. Windows has the real one; macOS and Linux have a portable stub
(6.12 gives the "how it could work" line REQ-NFR-PLAT-07 asks for).

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Files** | The **only** way the app reads the user's files (more below the table). No component opens a user file any other way. | `FileSystemPort`: `list(dir)`, `attributes(path)`, `read(path): ReadResult<Bytes>`, `openStream(path): ReadResult<Stream>`, `exists(path)` | JDK NIO, C-OnlineOnlyProbe, `AllowedPlaces` port (C-Tracking) |
| **C-OnlineOnlyProbe** | Tell **from attributes only, never by opening** whether a file or folder is stored only online. On Windows: the attribute bits from the listing or `GetFileAttributesW` via FFM (never following a link), checking `RECALL_ON_DATA_ACCESS`, `RECALL_ON_OPEN` and `OFFLINE`; for a folder, `RECALL_ON_DATA_ACCESS`. This is the one identified place for this Windows-specific rule. On other platforms: always "on this computer". C-Files asks it for **every listed entry** and **before every open**, passing the path and the attribute bits it already holds, so the real probe makes no extra system call and a test fake can decide by path alone. | `isOnlineOnly(path, bits): Boolean` (the bits' type is the LLD's) | JDK FFM (Windows) |
| **C-Drives** | Drive details for a place on the computer: the drive's **identity** and **label**, and whether a path is the top of a drive (ADR 0008). On Windows: `GetVolumePathNameW` and `GetVolumeInformationW` via FFM (the volume serial number and the volume label). This is the one identified place for drive details (REQ-NFR-PLAT-07). Neither call opens a user file, so neither is guarded. The first-run feature uses identity and label. The drive top check came with the add-a-folder feature, for its interim (2.3, C-Tracking): on Windows a path is a drive top when it is its own volume path (`GetVolumePathNameW`), so a volume mounted in a folder counts too; the portable stub says so for a path with no name parts. | `DriveInfo`: `driveAt(path): DriveDetails?` (identity, label?), `isDriveTop(path)` | JDK FFM (Windows) |
| **C-KnownFolders** | Find the Pictures, Desktop and Downloads folders, including redirected ones, such as those inside OneDrive, which are still suggested (Windows `SHGetKnownFolderPath` via FFM, the string freed with `CoTaskMemFree`). It also names the sync roots the user's environment gives (OneDrive's three variables), so C-Tracking can drop a known folder that is a sync root itself. Whether each folder exists is C-Tracking's check. **Unproven until built:** the hand-written downcalls (the folder ID passed as a GUID struct, the returned string freed), with no COM initialisation needed, returning the redirected place. | `KnownFolders.suggested(): List<KnownFolder>` (kind and path, in Pictures, Desktop, Downloads order), `syncRoots()`, `pictures()` | JDK FFM (Windows) |
| **C-SystemLook** | The computer's own appearance settings and their changes. On Windows: the `win.highContrast.on` desktop property, the accessibility text scale and client-area animations. | `SystemAppearance.current: StateFlow<SystemLook>` | AWT, JDK FFM (Windows) |
| **C-FolderPicker** | The computer's own folder picker (ADR 0011), modal to the window: FileKit's directory picker with the Compose window as its dialog parent (C-Root passes the window once it exists). It gives an absolute, normalised path to a folder, or nothing: cancelled, a place that is not a folder on a drive (a library, "This PC"), or the picker failing (said on the error output). A portable stub that picks nothing stands in where there is no window. | `pickFolder(): Path?` | FileKit (JNA) |
| **C-Clipboard** | Put a picture (Stretch: a file) on the clipboard. The picture goes on as an **opaque** AWT image, so AWT offers it as PNG, JPEG (JFIF) and a device-independent bitmap (Windows adds its own bitmap and metafile forms); an image with an alpha channel would lose the JPEG form. Another program holding the clipboard is retried briefly, then reported as busy. | `putImage(picture): ClipboardResult` (Put, Busy); `putFile` (Stretch) | AWT clipboard |
| **C-Instance** | Only one Photopher at a time. A second launch brings the running window to the front, with no message (ADR 0016). | `acquireOrSignal(appData): InstanceStart` (First, AlreadyRunning, Unavailable); `activationRequests: Flow<Unit>` (details below the table) | file lock and wake file; `ForegroundHandover` port (Windows `user32` via FFM; a stub elsewhere) |

C-Files:
- **lists directories** without following links or junctions, giving each entry's size, modified
  time, hidden and system flags, reparse tag and online-only flag, all from the listing's own data
  (on Windows, `FindFirstFileExW` / `FindNextFileW` via FFM);
- **tells links from files and folders by reparse tag**, not by NIO's `isRegularFile` / `isOther`:
  - only `IO_REPARSE_TAG_SYMLINK` and `IO_REPARSE_TAG_MOUNT_POINT` (symbolic links and junctions)
    are excluded: never followed or read;
  - every other reparse point, including cloud-tagged ones (OneDrive and similar), is an ordinary
    **file** or **directory** by its directory attribute. A cloud-tagged file is read when
    C-OnlineOnlyProbe says its contents are local, and is absent otherwise. A cloud-tagged
    directory is walked like any directory, unless it is stored only online (below);
- **never lists a folder stored only online** (REQ-SCAN-30): a directory whose attributes say its
  contents are online only (`FILE_ATTRIBUTE_RECALL_ON_DATA_ACCESS` on Windows, read from the
  parent's listing or with `NOFOLLOW_LINKS`) is returned as `OnlineOnlyFolder` instead of being
  listed. This includes a tracked folder itself. The scanner treats it as present but not walked:
  it sets that folder's online-only flag (the M-34 line), is not a group and is not a skipped
  item. Known rows under it become missing, like any file stored only online (REQ-SCAN-32), and
  come back as the same photos when its contents return and the next check walks it;
- **reads attributes** without opening anything: from the listing's data, or with
  `NOFOLLOW_LINKS` (on Windows, `GetFileAttributesExW`), never through a call that follows or
  opens the file;
- **opens files for reading, and guards every open**:
  - it refuses to list or read paths outside the allowed places: the tracked folders and the copies
    folder. App data is never read through C-Files (its owners open their own files, 7.2), and
    existence checks of suggested folders use `attributes`, which opens nothing;
  - it **asks C-OnlineOnlyProbe immediately before every open**, and returns `Absent` for a file
    stored only online (REQ-SCAN-30).

**How C-Files is built.** The listing and plain reads come with the performance baseline. The
online-only flag and the guard come when the scanner is completed.
- **What a listing gives.** `list(dir)` returns the directory's entries, or the reason it could not
  be listed: absent, not allowed, another failure, and, with the guard, `OnlineOnlyFolder` and
  `Refused`. Each entry is a `core` value: name, kind (`File`, `Directory` or `Link`), size,
  modified time and the hidden, system and online-only flags (the online-only flag joins with the
  probe). `read(path)` gives the bytes or `Absent`, `NotAllowed`, `Failed` and, with the guard,
  `Refused`. The modified time is in epoch
  milliseconds, truncated, as the catalog stores it. A `Link` is reported so the walker can pass it
  by; it is never followed or read.
- **Two parts inside C-Files, one role each:**
  - **A lister per platform** returns the raw listing data.
    - Windows: `FindFirstFileExW` (with `FindExInfoBasic` and `FIND_FIRST_EX_LARGE_FETCH`), then
      `FindNextFileW` and `FindClose`, as hand-written FFM downcalls (ADR 0010). Each
      `WIN32_FIND_DATAW` gives the attribute bits, size, last-write time and, for a reparse point,
      the reparse tag (in `dwReserved0`). Paths go in the `\\?\` form so long paths work
      (`\\?\UNC\` for network paths). That prefix turns off Windows' path normalisation, so the
      lister takes only absolute, normalised paths (detail for the LLD). The Windows error code is
      taken with the FFM linker's call-state capture, because the JVM may overwrite it. The struct layout, these options, the tag in `dwReserved0`
      and the error capture were proven in the performance baseline (real-folder tests, including
      links and test reparse tags, and the 10,000-file walks).
    - Portable stub (macOS, Linux): `Files.newDirectoryStream` with
      `readAttributes(..., NOFOLLOW_LINKS)`. Hidden means the name starts with "."; there is no
      system flag. It is never used on Windows, where NIO can't tell a junction from a folder.
  - **A pure entry rule** turns raw data into the `core` entry. It decides the kind from the
    directory bit and the reparse tag (the list above), sets the flags, and does the one
    conversion from the Windows file time to milliseconds. Unit tests cover every reparse-tag case
    with raw data, so the decision is tested whether or not the test machine can make links. How
    real-file tests cover links is settled in the LLD.
- **Raw bits stay available.** The Windows lister keeps each entry's raw attribute bits inside
  `platform`. C-OnlineOnlyProbe can then decide from the listing's own data, with no further system
  call.
- **Attributes of one path.** `attributes(path)` (Windows `GetFileAttributesExW`) goes through the
  same entry rule. A fingerprint taken from it agrees with one taken from a listing.
- **Reads.** `read(path)` reads the whole file into memory with NIO. It returns the bytes or a
  `ReadResult` problem. The scanner reads each file once and passes the bytes on (C-Scanner's
  pipeline).
- **Attributes of a drive top.** A path with no name parts (a drive top, or a network share's top)
  can't be found by `FindFirstFileExW`, so `attributes(path)` reports it as a directory without
  asking the system for it.
- **The guard** is a layer inside C-Files over `list` and `read`, added when the scanner is
  completed. `attributes` is not guarded, because it opens nothing; that is how suggestions'
  existence is checked and how `reached_by_outer` reads the folders between two tracked folders.
  For each `read(path)` it does, in this order:
  1. the path must be absolute and normalised (otherwise a programming error);
  2. the path must lie in an allowed place (`AllowedPlaces`, kept by C-Tracking), compared by path
     key with a separator boundary, as the covered rule does (3.2). Otherwise the result is
     `Refused`: nothing is opened, and the refusal is logged once C-Logging exists. Nothing asks for
     such a path in normal running, so `Refused` marks a bug, or a view's read racing with stopping a folder outside
     a lock (a scan treats it as a skipped item, 2.3 "Completing the scanner");
  3. the path's own entry is read without following it, with the same call the size check before a
     read already makes (so the guard adds no system call). Nothing there gives `Absent`; a `Link`
     gives `Absent` (it is not a file Photopher reads); stored only online, decided by
     C-OnlineOnlyProbe from that entry's bits, gives `Absent`;
  4. only then is the file opened and read, with an **ordinary** open, so a cloud file kept on the
     computer reads through its sync client as any program would read it.

  `list(dir)` checks steps 1 and 2 the same way, and reports a directory stored only online as
  `OnlineOnlyFolder` instead of listing it.
- **Not following a link at open time** is therefore the check in step 3, not an open that refuses
  links: an open with `NOFOLLOW_LINKS` would open a cloud file's reparse point itself rather than its
  contents. A link put in place in the moment between step 3 and step 4 would still be followed for
  that one read. This is accepted: what the guard protects against is links and online-only files
  that are already there, and a read never changes anything.
  **Unproven until built:** that an ordinary NIO read of a cloud file kept on the computer reads it
  normally. Automated tests can't make one (the performance baseline found that Windows
  refuses to read a file carrying a test reparse tag, and to list a folder carrying one), so the owner's check with a real
  OneDrive folder confirms it (7.5, check 4).
- **The timing harness** passes its generated library as the one allowed place, from the completed
  scanner on.
- **Source rule.** Outside C-Files, shipped code never opens, reads or lists a file by path, apart
  from a short named list of owners of the app's own files (7.2).

C-Instance (built with the startup check; ADR 0016):
- **The lock.** `acquireOrSignal(appData)` opens `instance.lock` in app data and takes an exclusive
  `FileChannel` lock on it without waiting. C-Root calls it as soon as the app data folder is found,
  before any store is opened or any window made (4.1, first step), through a small gate that runs
  the rest of start-up only when this Photopher may run (so a test shows `AlreadyRunning` opens
  nothing). The result is `First` (the lock is held until the app has closed its stores; the OS
  lets it go if the process dies), `AlreadyRunning` or `Unavailable`. Both editions share app data (ADR 0005), so this also keeps them from running at
  once.
- **A second launch** (`AlreadyRunning`) first hands its right to bring a window to the front to
  whichever process asks next (`ForegroundHandover`, 2.4), then sets `wake`'s modified time to now
  (creating the file if needed, and always later than the time it had), and exits without opening a
  store or a window. If touching `wake` fails, it says so on the error output and still exits: a
  second Photopher would be worse than a window that stays behind.
- **The running Photopher** reads `wake`'s modified time once a second on IO (`activationRequests`,
  a flow that emits each time the time differs from the last one seen; the first reading is taken
  when the lock is acquired). C-Root brings the window to the front on each: shown again if
  minimised (keeping it maximised if it was), then to the front and focused. Nothing else changes,
  so a lock, an open photo or a dialog stay exactly as they were, and no message is shown.
- **Why the handover.** Windows lets a process take the foreground only in certain conditions, and
  the running Photopher is not the process the user just started, so on its own it may only flash
  its taskbar button. The process the user started may pass the right on before it exits:
  `AllowSetForegroundWindow(ASFW_ANY)` from `user32`, through FFM. It changes nothing when Windows
  already allows the running Photopher to come forward. The portable stub does nothing.
- **When the lock can't be taken** for another reason (the file can't be created or opened), the
  result is `Unavailable`: Photopher starts as usual, without the single-instance guard, and says
  why on the error output (C-Logging later). Refusing to start would leave her with no Photopher at
  all for a problem she can't fix.
- **No sockets and no file watching** (ADR 0016, ADR 0008). C-Instance joins the file-opening rule's
  named owners (7.2); its `user32` lookup is one of the native library loaders there.

#### ui

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-Theme** | The **one** source of every colour, type step, size, spacing, shape, elevation and motion value, in four combinations (6.8). | `PhotopherTheme(appearance)`; `Theme.*` CompositionLocals | C-Appearance (until it exists, the default appearance from C-Root) |
| **C-Kit** | Shared controls in every state (style guide section 7). Screens build only from these. | composables taking kind + state + callbacks | C-Theme, Compose Foundation |
| **C-Strings** | Every word the user sees, in resources with generated accessors; plurals; number and date formats (6.9). | `Res.string.*`, `Formats` | Compose resources |
| **C-Shell** | The window frame and the lock overlay (details below the table). | `ShellState` | C-WorkQueue, `LockJobs`, C-Library, C-InputGate, C-KeyRouting, C-Messages, C-Kit |
| **C-InputGate** | Decide whether input is allowed. During a lock nothing works (controls, shortcuts, long-click, the mouse back button), except the window's close button, D-11 (Stretch) and D-15. | `allows(input): Boolean`; modifier applied at the window root | C-WorkQueue, C-Dialogs |
| **C-KeyRouting** | Keyboard and mouse-button meanings by context (ux.md 4.2 rule 9): Escape order, arrows, Ctrl+C, the mouse back button. | `route(event): Action?` | C-Nav, C-Selection, C-Dialogs |
| **C-Nav** | Where the user is: side bar section, place and scroll positions in My photos, the photo view's source set and position, full window mode, Edit; Up versus Back. | `NavState` | C-Grouping, C-Library |
| **C-Selection** | The selection across groups, albums and search, and how many of it each group holds (details below the table). | `SelectionState`, `SelectedPerGroup` | C-Library, C-Grouping |
| **C-Messages** | The message area rules of ux.md 3.5, including the order of notices (M-29, M-28, M-25, M-27 first) and holding notices back in full window mode. | `MessagesState` | — |
| **C-AfterChange** | Apply to the UI a change that removed photos or folders (details below the table). | follows `outcomes`; `hasGone(place, use): Boolean`, for a photo with no file | C-WorkQueue, C-GoneFile, C-Nav, C-Selection (from M-07 on), C-Messages, C-Grouping, C-PhotoUi (photos whose files changed) |
| **C-ThumbCache** | In-memory LRU of decoded previews (bounded by bytes), loaded off the UI thread: read on IO, decoded on CPU. A photo with no stored preview yet is not remembered as missing: the cache asks again when C-ThumbStore's `stored` names it (4.16). A preview it already holds is dropped whenever `stored` names that photo again, and a cell showing it loads the new one, so a preview remade by a check replaces the one drawn earlier. | `previews(id): Flow<ImageBitmap?>` (the current preview, then each remade one); `followStored()`, the one listener to `stored` for every cell, run beside the grid on IO: it drops held previews `stored` names again and tells the cells showing them, so no cell subscribes to `stored` and the store's announcements never wait on the UI thread | C-ThumbStore |
| **C-WelcomeUi** | S-01 (UX-01), with the suggestions' names filled in; the box **M-33** at the top of S-01 while the persisted "started again" flag is set (UX-31 D5). | screen + state holder | C-Tracking (suggestions), C-Welcome |
| **C-BrowseUi** | S-02 at any level, and Show by (UX-06, UX-07, UX-28); banner M-08. | screen + state holder | C-Grouping, C-Library, C-Nav, C-Selection, C-ThumbCache |
| **C-PhotoUi** | S-03, both layouts (UX-08, UX-09). | screen + state holder | C-PhotoAccess, C-Share, C-Albums, C-Nav, C-AfterChange |
| **C-FullWindowUi** | S-11 with D-14 and M-23 (UX-29). | screen + state holder | C-PhotoAccess, C-Prefs, C-Nav, C-AfterChange |
| **C-AlbumUi** | S-04, S-05, D-01 to D-04 (UX-12 to UX-17). | screens + state holders | C-Albums, C-Selection |
| **C-FoldersUi** | S-06; D-07 (whole drive, with naming), D-08 (every variant, including a folder that can't be reached), D-10, D-13, D-16 and D-07 (including their extra line for the same place on a different drive, from `SamePlaceOnOtherDrive`), D-17 (UX-04, UX-05, UX-19, UX-20, UX-32); M-30; the M-34 line on a row whose tracked folder holds files or folders stored only online (REQ-SCAN-30, from the snapshot's flag); on rows that share a place with another tracked folder, the drive's stored label, also while that drive is unplugged, with the UX's fallback when two drives share a label. | screen + state holder | C-Tracking, C-Library, C-Grouping (the rows), C-NameRules, C-Nav, C-InputGate, C-WorkQueue (lock state) |
| **C-SettingsUi** | S-07 (UX-23, UX-30). | screen + state holder | C-Prefs, C-Appearance |
| **C-ReviewUi** | S-12 (UX-10, UX-11): the list by folder, the picture area, row marks with **Undo** (M-04). | screen + state holder | C-Review, C-GoneFile |
| **C-Dialogs** | One dialog at a time over a scrim; freezing during a lock; D-11 and D-15 as the only dialogs that open during a lock; D-15 above everything, including full window mode. | `DialogHost` | C-WorkQueue, C-Kit |
| **C-SearchUi** (Stretch, AI) | The search box and S-08 (UX-24). Present only if a `PhotoSearch` is provided. | screen + state holder | `PhotoSearch` port |
| **C-EditUi** (Stretch) | S-09, D-11, D-12 (UX-25 to UX-27). | screen + state holder | C-Edit |

C-Shell is:
- **the side bar**, including **Look for new photos** (`LookForNewPhotosFlow` sends LookForNewPhotos through `LockJobs`;
  greyed out with no tracked folders and while selecting) and the left-out entry, whose label is the count from the
  snapshot;
- the top bar or selection bar;
- the content area and the message area;
- the scan lock overlay: the veil, the busy sign at once, the progress panel after about 1 s, its
  heading and second line chosen by the lock's kind (ux.md section 6; the first scan's layout or
  every other lock's, style guide 7.11);
- window close handling (D-11, Stretch).

C-AfterChange applies:
- **after a lock**: an open photo whose file changed is read again; M-06 and M-18 (4.3); M-19; M-31. Later: M-05, and, for a lock
  that starts by itself, frozen dialogs and dropping photos that went from the selection, with M-07;
- **after a file is found gone on use** (UX-33): back to the set the photo was opened from, leaving
  full window mode, and M-32 (with M-18 if its group emptied). With editing, also dropping a pending edit. The selection needs nothing: no photo can be
  opened while selecting.

**How the lock reaches every control.** C-InputGate is applied **once**, at the window root: it
consumes pointer events (clicks, long-clicks, the mouse back button) in the initial pass, and key
events in the window's preview key handler, while the lock state is `Locked`; the window's close
button is outside Compose and keeps working. The lock state also reaches C-Kit through a
CompositionLocal, so every kit control draws its unavailable look by itself during a lock, and no
screen checks the lock. **Unproven until built:** that root-level consumption in the initial pass
stops every Foundation control's clicks, long-clicks and the back button, including inside lazy
grids.

**What the first-run feature builds of the UI.**
- C-Shell: the window frame, the side bar with **My photos** only, the content area and the lock
  overlay (the busy sign at once, the panel after about a second, timed with the injected `Clock`).
- C-WelcomeUi (S-01) without the folder picker and M-33; C-BrowseUi at the top level shown by
  Folder, with its empty states.
- C-Theme with all four combinations, the kit controls these screens use, and C-Strings.
- The appearance in force is the default (normal text, normal contrast), passed by C-Root, until
  C-Appearance arrives; the other three combinations exist so the layout-fit tests run in all four
  (7.3).

**What browsing by folder builds of the UI.**
- **C-Nav** (`NavState`): the place in My photos (the path keys) and each level's scroll position.
  It works out the shown level from the snapshot and the place on the CPU context, through
  C-Grouping, and keeps the place valid: when the snapshot changes, a place that is no longer a
  level becomes `nearestExisting`, and a path that changed shape (a chain that split) is taken
  from the new level. Opening a tile starts the new level at the top; Up and path parts restore
  the remembered position of the level they go to; positions of levels below the place are
  forgotten. Main thread only.
- **C-BrowseUi**: `BrowseState` picks the view (empty states, still looking, or a level) from
  C-Nav's level and the lock. The level is one lazy grid: the group tiles in one full-width item
  (wrapping rows, so each row takes its tallest tile's height), the "Photos in this folder"
  heading, then one item per photo, 120 square. Scroll positions are the grid's first item and
  offset, so they survive a window resize.
- **C-KeyRouting**: Escape and the mouse's back button mean Up in My photos, and nothing at the
  top level or during a lock (the window's key gate already stops keys then; the routing checks
  again so a test without the window gets the same answer).
- **C-Kit**: the path row (**‹ Up to …**, path parts as buttons, the current part as plain text,
  the full place in small text), group tiles that open (hover, press and focus looks, hover text
  after about half a second, none during a lock), and photo tiles (they open the photo view,
  below).

**What the photo view builds of the UI** (opened from a folder group; loose photos, albums and
search add their own sources later).
- **C-Nav** also holds the **open photo**: the group it was opened from (its `GroupKey`) and the
  photo on screen. Opening a photo tile sets it; Previous, Next and the arrows move it; Back clears
  it. The level and its scroll position are untouched meanwhile, so Back shows the same level at
  the same place. If a new snapshot no longer has the open photo in its group's sequence, the
  photo view closes back to the group (the messages for that case come with the lock rules).
- **C-PhotoUi** (`PhotoViewState`): from the snapshot and the open photo it works out, on the CPU
  context, the group's photo sequence (`photoSequence`), the position ("photo N of M"), the path
  and the group's name for **‹ Back to …**, and the folder's real names (`folderNames`). It asks
  C-PhotoAccess for the picture (a grey "Loading…" box until it comes) and the facts, and
  prefetches the neighbours. A picture that comes back `Damaged` shows M-10, greys out
  **Copy picture** and fills the reason line (M-24). **Copy picture** and Ctrl+C go through
  C-Share; Ctrl+C on a damaged photo shows M-11 and copies nothing. Results of a photo the user
  has already left are dropped.
- **The two layouts** are one custom layout in C-Kit. The switch is a pure rule on the content
  width (style guide 7.14), and the photo area's height is what is left after the button row's
  measured height, the reason line and the message room (one bar row, or the bar's real height
  while a taller bar shows). In the narrow layout the area under the path row scrolls, keeps its
  position across Previous and Next, and ends above the bar while a message shows.
- **C-Messages** (`MessagesState`), first version: one action message at a time (M-01, M-11), held
  at the window level so moving between views never removes it; a new one replaces it, **OK**
  removes it. The message bar is a C-Kit control in C-Shell's message area, over the bottom of
  the main column; My photos' grid gets extra room at its bottom while it shows.
- **C-KeyRouting**: in the photo view, Escape and the mouse's back button are Back, the left and
  right arrows are Previous and Next (nothing at the ends), and Ctrl+C is Copy; nothing during a
  lock.
- **C-Kit**: photo tiles open the photo view (hover ring, focus ring, Enter or Space), the photo
  view's path row (**‹ Back to …**, the path as plain heading text, "photo N of M"), the big and
  narrow Previous and Next buttons, the photo with its message box, the details panel (one or two
  columns), the reason line, and the message bar with its **OK** button.

**What adding a folder builds of the UI.**
- **The top bar** (C-Shell, C-Kit) above the path row at every level of My photos, with **+ Add a
  folder** as its only item until Show by, Select and Search arrive, already in the place the style
  guide gives it (the right-aligned second group, last), so nothing moves later.
- **C-Dialogs** (`DialogHost`): at most one dialog at a time, drawn over the whole window on a
  scrim that is hit by every click, so nothing behind it can be used (it does not consume the
  events, which would cancel the dialog's own clicks). A dialog is centred when it opens and then keeps its top where it is while its
  content grows or shrinks; a dialog taller than 90% of the window keeps its title and buttons and
  scrolls what lies between (V-D49, V-D50). Each open dialog names its safe action and its main
  action (with whether the main one works now).
- **C-KeyRouting**: with a dialog open, Escape is its safe action and, in its name box, Enter is its
  main action when that is not greyed out (elsewhere Enter presses the control with the focus, see "The keyboard in
  a dialog"). The mouse's back button is the same as Escape, wherever the pointer is. Nothing else routes, except the
  left and right arrows in the full window explanation, which close it and step. During a lock neither does anything. This comes first in
  the Escape order (ux.md 4.2 rule 9) and applies on Welcome too.
- **The add-a-folder flow** (a state holder in C-BrowseUi, used by the top bar and the empty states):
  picker, `checkAdd`, then D-13 or D-16 (C-NameRules checks the name as she types), then
  C-Tracking's `add`. The picking and checking part is shared with Welcome. It ignores a press
  during a lock and while a pick, a dialog or an add is under way. D-16 closes before `add` is
  called, so the lock never starts under an open dialog. An unexpected exception from the picker,
  the check or the add tracks nothing and is reported on the error output (C-Failures later); a
  full disk does the same until M-26 exists.
- **Welcome's other folder** (C-WelcomeUi): **Choose a different folder…** (or **Choose a
  folder…** when nothing is suggested) runs the same picker and check, then D-16 with **Add to the
  list**, checking the name against every row; the folder becomes a new ticked row. A folder that
  is already a row (same drive, same path key) is ticked instead, with no dialog. When nothing was
  suggested, the screen keeps "Choose a folder where your photos are" in place of the "We found
  these folders" line; once a folder is picked it shows the picked rows with **Choose a different
  folder…**, the main button and **Not now**, as on the usual Welcome.
- **C-Messages, notices** (ux.md 3.5): the message area holds the stack of notices and the one
  action message. A notice stays until its **OK**; the same notice is never added twice at once; the
  stack is always in the fixed order of 3.5, whatever order notices arrive in, with the action
  message below it. The order is one rule over every kind of notice, including those later features
  raise. The set of notices is closed (sealed), so each feature that adds one must give it its row in
  the message bar or the build fails. Other buttons on a notice (**Show them**) leave it in place.
  In full window mode the message area isn't drawn: what is in it, or raised meanwhile, shows on leaving.
- **C-AfterChange, its first part**: it follows the work queue's outcomes and turns a finished
  FolderAdded into M-19 from the scanner's summary: photos found (with **Show them**), nothing
  found, or already in Photopher inside the named folder. **Show them** closes any open photo and
  goes to the folder's top-level group (a combined chain's group included) through C-Nav; if the
  folder is no longer a top-level group it goes to the top level. A stopped job adds nothing until
  M-25 and M-27 exist.
- **The lock panel** for FolderAdded: the lock state carries the added folder's friendly name, for
  its heading.

**What Show by builds of the UI.**
- **C-Nav**: the place is the Show by and the path keys under its top level. It starts at the top
  level of the Show by it is given. `changeShowBy` goes to the top level of another one, scrolled to
  the top; the positions of the grouping left are forgotten, and nothing leads back to it. Until the
  new level has been worked out the old one stays on screen, but clicks on it are ignored. The open
  photo's source is the key of the level it was opened from, the top level included, so loose
  photos step as a set of their own. **‹ Back to …** names that level ("My photos" for the top).
- **Changing Show by** (`ShowByChoice`, a state holder in C-BrowseUi used by the top bar and by
  C-AfterChange): the choice goes through C-Prefs, and only once it is saved does C-Nav move.
  Changes run one after another, so the last button pressed wins. Pressing the choice in force does
  nothing. A save that fails, for a full disk or anything unexpected, changes nothing and is reported
  on the error output until M-26 exists. The chosen button follows the level on screen, so the button
  and the content change in the same frame.
- **C-AfterChange**: **Show them** first saves Show by as Folder through `ShowByChoice`, then goes to the
  folder's group in one move; if it can't be saved she stays where she is, an open photo included.
  The group is found on the CPU context, and again if the library changed meanwhile. A click elsewhere
  in that moment gives way to it, since Folder is saved by then; a later Show by press wins.
- **C-Shell**: Show by is the top bar's first group, on the empty states too; the photo view has no
  top bar.
- **C-Kit**: joined choices (one of a set, shared edges, a tick on the chosen one), and a section
  heading with an optional reason line.

**What the list of all photos builds of the UI** (CHG-09).
- **C-BrowseUi**: a level with headings is drawn as one lazy grid of photo cells, each part under its own
  full-width heading. The other levels are the same grid with at most two parts: the group tiles as one full-width block
  with no cells under it, then the photos under their heading. Scroll positions count that block and the headings as items.
- **C-Kit, the grid with headings and its scroll bar.** The scroll bar is Compose's own, drawn and dragged as
  everywhere, but it is told where it is by **our own position sums**, through Compose's public
  `ScrollbarAdapter`. *Reason:* the standard sums take the number of rows to be items ÷ columns, which holds
  only when every row is full. With a heading or a part-filled row they are wrong: a drag never reached the
  end, or threw the bar off its track. With group tiles over thousands of photos the bar slipped from under the pointer. The grid of an
  album keeps the standard sums, which are right for photos under one heading.
  - **One source for the heights.** The grid works out its columns and the height of each heading and of the block of group tiles (measured from
    the theme's type, the words wrapped at the width they get) before it is laid out, gives them and the cells exactly those heights,
    and the sums add up the same numbers. So they are right also for tiles not drawn yet, as when coming back deep into a folder. The
    height of the block follows the layout of a group tile, so whatever changes how tall a tile is (a new line of text, say) must change both.
    UI tests compare the sums with the laid-out grid, and the block's height with the one the tiles take by themselves.
  - **When the sums are made.** Once per list, width and appearance, in time that grows with the number of
    headings. Scrolling only looks a position up.
- **What stays in view when the list changes.** At the very top the grid stays at the top, so newer photos show
  there. Anywhere else the first photo or heading in view stays where it is, however many photos came before it; when that one is gone,
  the next one that is still there takes its place. The kit does this itself, because the lazy grid finds its place again only
  among items close by, and at the top would keep the old first item instead.
- **C-Nav, C-KeyRouting, C-PhotoUi, C-FullWindowUi, C-Selection** need no change: the list is a top level like any other.

**What the left-out images step builds of the UI.**
- **C-Nav**: which side bar place is showing (4.9). **Show them** goes back to My photos; a Show by
  change that is saved late leaves the user in Images left out.
- **C-Shell**: the side bar's entry, pinned at the bottom, reads its count straight from the snapshot,
  so it follows the images found during a lock while it is greyed out.
- **C-ReviewUi** (`ReviewState`): reads the list each time S-12 opens, and drops the list and the image
  shown, and cancels their reads, when it closes. The list draws only the rows in view, in both layouts; the
  layout follows from the content width alone. In the wide layout the picture card is drawn over the
  scrolling page, so it stays in view and the wheel still scrolls the page. An image that can't be
  read shows as damaged; an unexpected failure is not caught, as in the photo view.
- **C-BrowseUi**: the "nothing found" state carries the left-out count and **Check them**. Empty
  states scroll when the window is too short for them.
- **C-AfterChange**: M-19 has a fourth outcome, "only left-out images", chosen when the folder has no
  photos and is not already inside another; **Check them** only moves, and the notice stays.
- **C-Kit**: a place item with a warning triangle, the review page (heading, rows in one card per
  folder, picture area in both layouts), and one more line in the empty-state block.

**What marking images builds of the UI.**
- **C-ReviewUi**: `ReviewState` holds the marks of this visit and draws them over the list (4.9).
- **C-PhotoUi**: **Not a photo**, after **Copy picture**, and the move to the next photo (4.10).
- **C-Messages**: M-35, the first action message with an **Undo**. It carries the mark it undoes. It goes on
  its **OK**, on the next action message, on its **Undo**, and when S-12 marks the same image (an Undo left
  there would do nothing; a departure from ux.md 3.5).
- **A double-click counts once.** What sits under the pointer changes when a mark is made (the next photo, or
  **Undo** where **Not a photo** was), and rows can move, so for half a second after a mark or an Undo
  another one is ignored. One rule and one guard for the photo view's button, M-35's **Undo** (the message can
  cover S-12's rows) and S-12's marks and Undos.
- **A mark or Undo that can't be saved**, for a full disk or anything unexpected, changes nothing on screen
  and is reported on the error output until M-26 exists.
- **C-Kit**: a row and a folder heading end in either buttons or a ticked status with an optional **Undo**. The
  keyboard's focus moves to the button that takes the pressed one's place.

**What making albums builds of the UI.**
- **C-Nav**: an album is a third kind of side bar place. It opens at its top; its scroll position is kept only
  while one of its photos is open. The open photo's source is a level of My photos or an album. Going to an
  album closes an open photo and keeps My photos' place, as Images left out does. In an album Escape and the
  back button do nothing.
- **C-AlbumUi**: `AlbumsState` works out on the CPU context, from each snapshot, the list for the side bar and
  the album on screen. `AlbumFlow` is the one way to make an album or add a photo: it holds the open dialog
  (D-01 or D-02), saves, and opens the new album or shows M-02. The dialog closes before the save.
- **C-PhotoUi**: **Add to album…**, and the photo sequence, path and Back of an album. **Not a photo** is not
  shown there.
- **C-Messages**: M-02 is the second message with an **Undo**. M-35 knows whether the photo was in an album.
  A message's button goes with its message, so pressing one gives the focus back to the window: Escape and the
  arrow keys go on working.
- **The double-press guard** also covers opening D-01 and leaving either dialog, because each puts something
  else under the pointer.
- **C-Shell**: the side bar's middle part, which scrolls by itself so the pinned part stays in view.
- **C-Kit**: the album row of D-01, a place item with a plus icon, and an empty state whose text has names in it. A dialog's
  body that scrolls leaves room for its scroll bar.
- **The keyboard in a dialog** (every dialog, in C-Kit and the window root). The focus is on a control of the
  dialog from the start, and Tab, Shift+Tab and the arrow keys never take it out, so no key acts on the window
  behind. Enter presses the button or row with the focus; in a name box it presses the main button, and does
  nothing while that is greyed out. Held down, Enter does one thing only, also when that closes the dialog.
  When a dialog closes, the focus goes back to the button that opened it, or to the window when that has gone.

**What selecting builds of the UI.**
- **C-Selection**: `SelectionState` holds the ticked photos, or nothing while not selecting, and is the one way in and out:
  **Select**, a long-click, a click on a photo, and **Stop selecting** or Escape, which end it at once. It doesn't look at the
  library: nothing she can do while selecting starts a lock or takes a photo out. Only a change still being saved when she starts
  can, and then adding leaves out the photo that has gone. A feature that lets a lock start, or a photo go, while she is
  selecting must drop those photos from the selection (M-07).
- **Ticking redraws one tile and the count.** Each tile watches only whether its own photo is ticked; the grid, the level
  and the window's frame watch only whether she is selecting. No level is read or worked out again.
- **How many are selected in each group**: C-Grouping counts the ticked photos into every group they are in, at every level and for
  every Show by, on the CPU context when the selection or the library changes. The cost grows with the selection, and going to
  another level needs nothing new. Each group tile watches only its own number, so a tick redraws only the tiles of the groups
  that hold the photo. The tile always keeps room for the longest its count can become, so it never changes height.
- **C-AlbumUi**: D-01 and D-02 work on "the photos to add": the open photo or the selection. Selecting stops only once the
  add is saved, so with a full disk she is still selecting.
- **C-KeyRouting**: Escape is **Stop selecting** after a dialog and before Up; the mouse's back button is as without selecting.
- **C-Shell, C-Kit**: the selection bar in place of the top bar; Show by at the right end of the path row; the side bar's
  greyed-out entries and their line, last in the pinned part; **Check them** (M-19 and the empty state) greyed out while
  selecting; **+ Add a folder** hidden, on the bar and in the empty states. The bars change around one grid that stays, so its scroll position does too.
  A bar's right-hand group moves to a row of its own as a whole when it doesn't fit. The grid always keeps room for about a
  row of photos: under a very long path in a small window, the path row scrolls by itself.
- **A double-click while selecting counts once**, by the place and time of the mouse presses, not by the double-press guard:
  that one ignores every press on the photos for half a second, which would lose quick ticks. A second press within half a
  second and closer than the gap between two photos is ignored on the photos and tiles while selecting, and everywhere in the
  window when the first one started or stopped selecting. When both presses were on photos, and on different ones, both count:
  the photos had moved under the pointer in between, as by a scroll. So nothing that ticks, and neither
  **Select** nor **Stop selecting**, may use the double-press guard. That guard now also covers the bars over the photos, as
  D-01 can cover them.

**What full window mode builds of the UI.**
- **C-Nav** also holds whether the open photo fills the window. It never does without an open photo, so whatever
  closes the photo view (its photo gone, another place) ends the mode too. Settings is a fourth kind of side bar
  place; there Escape and the back button do nothing.
- **C-FullWindowUi** has no set of photos of its own. It steps through `PhotoSteps`, a small interface of the photo
  view, whose answer says whether there was a photo on that side, none, or none on either side (M-23's three
  wordings). So a new set of photos needs building in the photo view only. It draws the photo view's picture, boxes
  and prefetching, at the window's size.
- **Every quick step counts**: a step starts from the photo last stepped to, not from the one drawn. No step, and
  neither the hold after a dialog nor the double-press guard, waits for anything in the mode, also just after D-14.
- `EdgeControlsState` holds which edge control is in, with the 300 ms before it goes; `EdgeStrips` is the pure rule
  for where the pointer counts as near an edge.
- **C-Shell**: the screen in the mode replaces the side bar and content; their scroll positions are kept for the
  return. A second press at the same spot within half a second of entering or leaving is ignored, so a double-click on
  **Show in full window** can't act on what comes under the pointer, nor one on **Leave full window**.
- **C-KeyRouting**: full window mode comes after selecting and before Back in the Escape order. The controls in the mode
  take no keyboard focus, so Tab, Enter and Space do nothing there. On leaving, the focus goes to the window, not back to
  **Show in full window**: Escape and the arrows work at once, and the first Tab starts from the top. The back button is seen before any control
  under the pointer, on Welcome's dialogs too.
- **D-14** is an ordinary dialog to the window root and the keyboard, but has no scrim, and the controls of the mode
  stay usable around it. D-15 must come above it.
- **C-SettingsUi**: the page as sections, of which this builds Full window and About. Later settings add a section each.
- **C-Prefs**: the choice is saved before it counts. When that fails, D-14 still closes and shows again next time.
- **C-Kit**: a button's words may wrap, with ordinary line spacing and padding, so **‹ Back to …** fits any album's name.
  With **Show in full window** the photo view's buttons take two lines more often. So that they stay clear of the message
  bar with a very long name and larger text, the photo area may shrink to 112 there (the style guide's 160 was
  "never reached" before). In an area under 160 the box in a photo's place has 16 above and below its words instead of 32,
  so they are never cut off, and the area has the same size for every photo. Narrow Previous and Next grow together when their words wrap.

**What the Folders screen builds of the UI.**
- **C-Nav**: Folders is one more side bar place; there Escape and the back button do nothing.
- **C-FoldersUi**: the rows come from C-Grouping, worked out on the CPU context for each new snapshot, and only while Folders
  is showing. So a row appears, and its count rises, during the lock that adds the folder. Adding goes through the flow My photos
  uses. Built so far: S-06 with its rows, **+ Add a folder** and the empty state, D-17 and D-08 but for its variant about a folder
  that can't be reached. Each later row line (a folder that can't be reached, skipped items) is added to the row by its own feature.
- **The row's two buttons** stand beside the words, or together under them where the words would get less than 280. That depends on
  the row's width and the text size only, so every row looks the same.
- **D-08** opens once the impact is known, a moment after the press, and not if she has moved on by then. If the impact can't be
  worked out it doesn't open, as it could not warn her. It closes before the folder is stopped. When the row goes with the focus,
  the window takes the focus, so keys still arrive.
- **D-17** is D-16's dialog with another title, explanation and main button. It closes before the name is saved. Nothing tells
  the screens: they follow the snapshot. A failed save leaves the name as it was.
- **A double-click counts once around D-08, D-13, D-16 and D-17**: a second press at the same spot within half a second is ignored
  everywhere when one of them has opened or closed in between. It is the rule for selecting and full window mode, not the
  double-press guard. D-14 is not included, as quick steps must count there; album dialogs keep the guard.
  **A dialog that a row or page button opens later must be added to this list**, or the second click of a double-click can press
  a button in it.

#### ai (AI edition only)

| ID | Responsibility | Public interface (indicative) | Depends on |
|---|---|---|---|
| **C-ClipModel** | Run the bundled CLIP image and text encoders in ONNX Runtime (ADR 0015). | `imageEmbedding(pixels)`, `textEmbedding(tokens)` | ONNX Runtime |
| **C-Tokenizer** | CLIP's byte-pair tokenizer. | `tokenize(text)` | bundled vocabulary |
| **C-Embedder** | The scan's AI stage (`PhotoAnalyzer`): an image embedding for each new, edited or returning photo (REQ-AI-02). It works on the processors' already-decoded picture (short side 240), resized and centre-cropped to the encoder's 224 × 224 input, so nothing is decoded twice. Until C-EmbeddingDb exists, the embedding is worked out (so the performance baseline times it) and not kept. | `prepare()`; `analyze(photo, picture)` | C-ClipModel, C-EmbeddingDb |
| **C-EmbeddingDb** | Embeddings in their own SQLite file (SQLDelight), keyed by photo ID, loaded into memory for search. It follows the catalog's change sets: an embedding is deleted when its photo is removed or becomes missing. Orphans are pruned after a repair. It is opened with the catalog's identity and starts empty when that differs from the one it recorded (3.6). | `open(catalogIdentity)`, `put`, `pruneOrphans(catalog)`, `all()` | SQLDelight, sqlite-jdbc |
| **C-SemanticSearch** | Search by words: cosine similarity, a fixed good-match level, best first (REQ-AI-04, 05). It implements `PhotoSearch` and searches only photos in the snapshot. | `search(text)` | C-ClipModel, C-Tokenizer, C-EmbeddingDb, C-Library |

#### app, build and tools

| ID | Responsibility | Depends on |
|---|---|---|
| **C-Root** | The composition root in `app-shared`. It creates every component once, wires the ports, creates the lock-job channel, runs the startup sequence (4.1), opens the window and shuts down cleanly. It loads the settings (C-Prefs) before it opens the stores and hands them to the window, so My photos' first level is already the saved Show by. Edition `main`s pass `EditionFeatures` (analyzers, optional search). It is the only place that knows concrete classes. Its **scan wiring** (its own small part, from the performance baseline) builds C-Scanner's pipeline with its real collaborators: C-Files for the platform, C-Metadata, C-Decoder, C-ThumbMaker, C-CatalogDb, C-ThumbStore, the edition's analyzers and the work contexts. It passes the preview's edge from C-ThumbMaker's fixed size into the pipeline's settings, because `services` can't see `media`. From the completed scanner on, the wiring builds C-Scanner (the pipeline plus its rules, C-Reachability's probe, and C-Files with its guard over `AllowedPlaces`). C-PerfReport uses the same wiring, so it has none of its own. Startup problems that stop the app before any screen can work (no app data folder, the bundled files missing, a store that won't open, libheif not loading) are shown in a plain window of their own, built from C-Kit and C-Strings, until C-Repair and C-Failures take over the cases they cover. | everything |
| **C-Logging** | Local rotating logs; uncaught exception handlers feeding C-Failures (ADR 0017). | SLF4J, Logback |
| **C-Build** | Gradle build of both editions and their Windows installers, run on the development machine (7.6). It builds the decode-only libheif and libde265 with vcpkg from a recipe pinned in the repository (ADR 0009). The bundled runtime and native libraries are placed so nothing is unpacked at runtime (ADR 0004, 0016; layout in 6.13). Each edition installs into its own single-level folder under `%LOCALAPPDATA%` (`Photopher App`, `Photopher with AI`), apart from app data (6.13). Development-only tools (the fixture maker's HEIC encoder, the one-off CLIP export) never reach a shipped build (ADR 0021). Convention plugins in `build-logic`. | Gradle, Compose plugin, vcpkg, jextract |
| **C-Licences** | Lists every bundled part with its licence, and fails the build on a licence outside ADR 0003. Checks that the bundled native files match the curated list exactly, and that the standard edition contains no AI parts (ADR 0016). Checks that the project's own `LICENSE` is MIT. Convention plugin in `build-logic`, attached to `check` (6.13). | gradle-license-report |
| **C-SourceRules** | The source-rule tests of 7.2, in `tools:source-rules`: each rule is a test that scans first-party source and fails with the file and line. Rules arrive with what they guard (no networking and no IDs from the start; file opening with C-Files, from the performance baseline; theme rules with C-Theme). | JUnit 5 |
| **C-PerfData** | Dev-only generator of the large test library (7.4): `generatePerfLibrary` makes it, or reuses one made with the same seed and count, in a target folder outside the repository, and `--mutate` changes it. It refuses targets it must not write to (including folders kept in sync with an online service), and writes or changes nothing it did not make. | C-Files (attribute read), Skiko, Apache Commons Imaging (ADR 0018) |
| **C-PerfReport** | Dev-only timing harness, `perfReport` (6.5, 4.15). It starts as the app does: C-AppDirs with its own app data folder in the generated library's run folder (never the user's), the native library paths, `ProductionDispatchers`. It builds the pipeline through C-Root's scan wiring, so it times the app's own code. It runs one edition per process, with the `EditionFeatures` of that edition's `main`. It times each measurement in 6.5, compares each with its target or estimate in plain words, and prints and saves the report. From the completed scanner on, its first scan and rescans run C-Scanner's `reconcile` (one scope root: the generated library, with its real drive identity from C-Drives, since the probe checks it, and the library as the one allowed place), so the timing includes the scanner's rules; the walker-alone and processors-alone timings still use the stages. Its estimate constants follow 6.5's table. | C-Root (scan wiring), C-PerfData, C-Drives |
| **C-Skeleton** (temporary) | The walking skeleton's window content (4.14): on start, it takes in the two bundled sample photos and shows each preview with its date taken and camera, read back from the stores. It lives in its own package in `app-shared`, with its samples as classpath resources of that package, so removing it removes them. Its screen is a thin composable over a state holder, built on Compose Foundation (no Material). **Removed by the first feature that shows a UX screen** (4.14), the first-run feature. | `MetadataReader`, `ThumbnailMaker`, `CatalogReader`, `CatalogWriter`, `ThumbnailStore`; C-Strings |

**What tidying albums builds of the UI.**
- **C-PhotoUi**: **Take out of this album**, in the place **Not a photo** has for a photo opened from My photos. Both
  use one mechanism for moving on, going back on Undo, double-clicks and failed saves (4.10). The photo view holds
  this rather than `AlbumFlow`, because it is what moves.
- **C-AlbumUi**: `AlbumFlow` also holds D-03 and D-04 and saves what they ask. A deletion moves to My photos only if
  the album is still the place on screen.
- **C-Messages**: M-03 is the third message with an **Undo**. M-15 has none; as an action message it replaces any M-02
  or M-03. A message keeps the album's name as it was when the message came.
- **C-Shell**: **Rename album** and **Delete album** take the place Show by has in the top bar, so **+ Add a folder** stays
  where it is.
- **C-Kit**: the Caution button. A risky dialog has a Primary safe button, first and with the focus as it opens, and a
  Caution one for the action (D-08 too; later D-11 and D-12). D-08's yellow box is a kit part of its own (`YellowNote`).
- **The double-press guard** also covers opening D-03 and D-04 and the deletion itself. While it holds, a mouse press on
  the photos under the top bar (My photos and albums) is ignored, so the second click of a double-click opens no tile
  that a dialog covered. S-12 is left out, as this would swallow quick marking of one image after another.

**What a photo found gone builds of the UI.**
- **C-AfterChange**: a second part, `GoneOnUse`, which C-PhotoUi asks when a load or copy gives `NotThere` (4.10). It is a class of its
  own because the photo view needs it, while the part that follows locks needs the photo view.
- **C-Messages**: at most one M-32; the next takes its place (CHG-12). C-Shell draws it.
- **C-PhotoUi**: goes on showing "Loading…" until it is known whether the file has gone.
- **C-ReviewUi**: UX-10's words take the row's place in the narrow layout, the picture card in the wide one, and stand above the empty state when no
  image is left. No M-32 there.
- **The double-press guard** also holds from the moment an open photo is known to have gone, whoever closes the view, since its neighbour moves
  under the pointer; and while it holds, **OK** on M-32 and M-18 does nothing. In S-12 it holds from when an image is known to have gone, and only then
  is **Show** ignored; quick presses of **Show** otherwise all count.
- **C-Shell**: when a row of S-12 goes with the button that had the focus, the window takes the focus.

**What looking for new photos builds of the UI.**
- **C-Shell**: `LookForNewPhotosFlow`, the button's press (4.3), and the lock's words. When the lock greyed out the button that had the focus, the window takes the
  focus as the lock ends, so keys work at once. This holds for every lock.
- **C-AfterChange**: M-31, and passing on the photos whose files changed. M-18 serves for a folder too (CHG-14).
- **C-Messages**: at most one M-31. The next look, or its press, takes it away.
- **C-PhotoUi**: reading the open photo again without going through "Loading…". C-PhotoAccess needs no change: it uses a kept picture only while its file is as it was and not stored only online.
- **C-ReviewUi**: no change: the list is read again for each new snapshot. C-CatalogDb no longer lists a marked image whose file has gone, so its row drops out (4.9).
- **C-Selection**: no change, as no lock can start while she is selecting yet.
- **C-Kit**: the side bar's action button with the look-again icon; several more lines in the empty-state block.

### 2.4 Ports

| Port | Implemented by | Why it is a port |
|---|---|---|
| `FileSystemPort` | C-Files | Temp folders and a recording fake in tests (the fake shows which files were read, so "unchanged files are not opened" is tested). The allowed-places and online-only guards live behind it. Its listing entries are platform-neutral `core` values (2.3, C-Files). |
| `OnlineOnlyProbe` | C-OnlineOnlyProbe | Online-only files can't be made by automated tests. A fake marks files as online only. C-Files takes it as a constructor collaborator, so the real C-Files over a temp folder can be tested with the fake. |
| `AllowedPlaces` | C-Tracking | The guard in `platform` must not depend on `services`. A fake gives any set of places, so "nothing outside the tracked folders is opened" is tested at the port. |
| `DriveInfo` | C-Drives | Drives can't be swapped by automated tests. A fake gives any identity and label for any place, so "a different drive under the same letter" is tested. |
| `LibraryCatchUp`, `ChangeMarks` | C-Library, C-CatalogDb | The work queue waits for the library without depending on it, and the library for the catalog's change sets. |
| `LockJobs` | the send side of the lock-job channel (C-Root) | Components that start lock jobs don't depend on the work queue. |
| `JobRunner` | C-Scanner, C-Edit (Stretch) | The work queue sequences jobs without knowing how each works. |
| `MetadataReader`, `ImageDecoder`, `ThumbnailMaker` | C-Metadata, C-Decoder, C-ThumbMaker | Library and native boundaries. |
| `CountryLocator` | C-Country (Should); "no country" until then | Optional feature. |
| `CatalogReader`, `CatalogWriter`, `AlbumWriter` | C-CatalogDb | Storage boundary. The writers share one transaction queue and are the single source of change sets. |
| `ThumbnailStore`, `SettingsFile`, `BackupStore`, `SessionMarker` | C-ThumbStore, C-SettingsFile, C-Backup, C-SessionMarker | Storage boundaries. Failure cases are injected in tests. |
| `KnownFolders`, `FolderPicker`, `Clipboard`, `SystemAppearance` | platform components | OS boundaries. A fake `FolderPicker` gives any folder, or nothing, so the add-a-folder flow is tested without a window. A fake `KnownFolders` gives any known folders and sync roots, so the suggestion rule (C-Tracking) is tested with folders redirected into OneDrive. A recording fake `Clipboard` lets the tests copy without touching the computer's real clipboard. |
| `UserNotices` | C-Messages + C-Dialogs (through the UI layer) | Lets C-Failures (services) reach the UI without depending on it. |
| `PhotoAnalyzer`, `PhotoSearch` | C-Embedder, C-SemanticSearch (AI edition only) | Edition boundary (ADR 0002). `PhotoAnalyzer` has `prepare()` and, from the performance baseline, `analyze(photo, picture)` on the processors' decoded picture. |
| `Clock` | system clock | Timing rules tested in virtual time. |
| `ForegroundHandover` | C-Instance (Windows `user32`; a portable stub that does nothing). It lives in `platform` beside C-Instance, its only user, not in `core` | The OS rule for which process may bring a window to the front is Windows-specific (REQ-NFR-PLAT-07). A recording fake shows that a second launch hands the right over before it signals. |

---

## 3. Data model

### 3.1 What is stored where

All of Photopher's own data is in one app data folder outside every tracked folder
(REQ-NFR-DISK-02; ADR 0005): `%LOCALAPPDATA%\Photopher\` on Windows.

The **install folders are elsewhere** and never overlap it (6.13; ADR 0016): the standard edition
installs into `%LOCALAPPDATA%\Photopher App\` and the AI edition into
`%LOCALAPPDATA%\Photopher with AI\`. Uninstalling removes only that folder; the app data stays
(ADR 0005).

| File | Format | Owner | Holds |
|---|---|---|---|
| `catalog.db` | SQLite (WAL), SQLDelight schema, edited in place until the first release and migrated after it (3.6) | C-CatalogDb | Drives, tracked folders with their friendly names, folders, images (present and missing) with their details and the user's choices, albums, skipped items, app-state flags (Welcome completed, started again) |
| `backup\catalog.db`, `backup\settings.json` | Compact SQLite copy, JSON copy | C-Backup | The app data as at the last clean start (REQ-NFR-REL-02; 6.2) |
| `previews.db` | SQLite, SQLDelight | C-ThumbStore | One square preview per present photo (ADR 0006) |
| `embeddings.db` | SQLite, AI edition only | C-EmbeddingDb | One image embedding per present photo |
| `settings.json` | JSON, kotlinx.serialization, written atomically | C-SettingsFile | Settings (6.4) |
| `logs\` | Rolling text logs | C-Logging | Diagnostics |
| `session.open`, `repair.requested` | Marker files | C-SessionMarker | Unexpected stop; repair needed |
| `instance.lock`, `wake` | Marker files | C-Instance | Single instance |
| `natives\` (in the install folder's app resources, not app data; 6.13) | DLLs | C-Build | sqlite-jdbc, libheif, libde265, ONNX Runtime (AI), JNA (6.12) |
| `models\` (AI edition; in the install folder's app resources, not app data) | ONNX files | C-Build | The CLIP encoders (ADR 0015) |
| `edit-journal.json` (Stretch) | JSON | C-Edit | An in-progress "change the original" (section 9) |

Both editions share the app data folder (ADR 0005). The **copies folder** (Stretch) is
`Pictures\Photopher copies`, in the user's own Pictures folder.

### 3.2 Catalog entities

```mermaid
erDiagram
    DRIVE {
        int id PK
        text identity UK "volume serial on Windows"
        text label "last seen volume label, nullable"
    }
    TRACKED_FOLDER {
        int id PK
        int drive_id FK
        text path "as given by the OS"
        text path_key "unique with drive_id"
        text name "friendly name, null for the copies folder"
        text name_key UK "comparison key of the name"
        text kind "USER or COPIES"
        int reached_by_outer "0 or 1, set on add, then by walks of a containing tracked folder"
        int added_at
    }
    FOLDER {
        int id PK
        int drive_id FK
        text path
        text path_key "unique with drive_id"
        int parent_id FK "the parent folder's row, null when the parent has none"
        int holds_online_only "0 or 1, set at each walk"
    }
    IMAGE_FILE {
        int id PK "PhotoId, AUTOINCREMENT"
        int folder_id FK
        text name "file name as on disk"
        text name_key "unique with folder_id, the location"
        text presence "PRESENT or MISSING"
        int size_bytes "staleness fingerprint"
        int modified_at "staleness fingerprint"
        text format "JPEG PNG HEIC WEBP"
        text auto_verdict "PHOTO or LEFT_OUT"
        text user_verdict "PHOTO, LEFT_OUT, NOT_PHOTO or null"
        text taken_at "identity, as recorded, nullable"
        text camera_make "identity, nullable"
        text camera_model "identity, nullable"
        real latitude "nullable"
        real longitude "nullable"
        text country_code "nullable, Should"
        int width "nullable, may be unknown"
        int height "nullable, may be unknown"
        int orientation
        int details_version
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
        int id PK
        int drive_id FK
        text path
        text path_key
        text kind "FILE or FOLDER"
        text reason "DAMAGED or NOT_ALLOWED"
        int found_at
    }
    APP_STATE {
        int welcome_completed "0 or 1"
        int started_again "0 or 1, set when the catalog starts afresh, cleared when Welcome is completed"
    }
    DRIVE ||--o{ TRACKED_FOLDER : holds
    DRIVE ||--o{ FOLDER : holds
    FOLDER ||--o{ FOLDER : contains
    FOLDER ||--o{ IMAGE_FILE : "directly holds"
    ALBUM ||--o{ ALBUM_PHOTO : has
    IMAGE_FILE ||--o{ ALBUM_PHOTO : "is in"
```

The rules the model carries are below (ADR 0007, ADR 0008).

**Identity and location**
- **A photo is one `IMAGE_FILE` row** with a surrogate `PhotoId`. Every supported image in a
  tracked folder has a row: photos, left-out images and ignored images (REQ-SCAN-31 applies to all
  of them).
- **Everything the user made, and everything derived, hangs off that ID**: album membership, the
  user's choice (`user_verdict`), the preview and the embedding.
- **The location** is the folder row plus the file name key, unique together. A folder row is
  unique by drive and path key, so a location belongs to its drive. A tracked folder is unique by
  drive and path key too, so the same place on a different drive is a separate tracked folder
  (REQ-SCAN-01, 23), and their locations never collide.
- **Nested tracked folders on the same drive share rows**, so each file has one row however
  tracked folders overlap (REQ-SCAN-12).
- **Folder rows and their parents.** A walk writes the row of every folder between its tracked
  folder and each folder that directly holds an image (and no other folders). `parent_id` points at
  the row of the folder's own parent folder when that parent has a row, and is null otherwise: at
  the top of a tracked folder that no other tracked folder's walk reaches, and for a tracked folder
  until an outer tracked folder's walk writes its parent's row and links it. So within any tracked
  folder the parent links are complete, and the folder tree in the snapshot is built from them.
- **Covered.** A tracked folder **covers** a row when both are on the same drive, the row's folder
  path key starts with the tracked folder's path key **followed by a separator, or is equal to
  it** (so `C:\PICS` does not cover `C:\PICSOLD`), and the tracked folder's walk reaches it, that
  is, no hidden or system folder lies between them (REQ-SCAN-29).
  - `TRACKED_FOLDER.reached_by_outer` says whether a containing tracked folder's walk reaches it.
    C-Tracking sets it when either folder is added, from the hidden and system bits of the folders
    between them (attributes only); each walk of the containing folder then keeps it up to date. A tracked folder inside a hidden or system folder of
    another is not reached: it covers its own rows alone, and it is its own top-level group
    (REQ-SCAN-27, REQ-GROUP-04).
  - "Covered" decides top-level groups, which rows stopping tracking keeps (4.8), and which rows a
    walk may mark missing (4.2).
- **Path keys** are computed in Kotlin by C-Domain's `PathKey` policy, not by SQLite's `NOCASE`
  (which folds only ASCII).
  - On Windows, every UTF-16 unit is mapped with `Character.toUpperCase(char)` (simple case
    mapping, as NTFS compares names), with no Unicode normalisation (NTFS does not normalise).
  - On macOS and Linux, the path is used unchanged.
- **The location key** stored beside previews and embeddings is the drive identity plus the
  file's path key.

**Fingerprints and choices**
- **Two fingerprints.**
  - Size and modified time say whether the file has changed (staleness).
  - Date taken, make and model say whether a changed file is still the same photo (identity),
    decided by C-IdentityRule.
- **The effective verdict** is, in order:
  1. Photo, if the image is in the copies folder;
  2. otherwise the user's choice;
  3. otherwise the classifier's.

  Only present photos get previews and embeddings.
- **The user's choice** is one of three, and gives the image one of three states:

  | Choice | Set by | The image is |
  |---|---|---|
  | none | – | what the classifier says: a photo, or waiting |
  | `PHOTO` | **It's a photo** | a photo |
  | `LEFT_OUT` | **Not a photo** in the photo view (CHG-03) | waiting to be checked: counted and listed in S-12 |
  | `NOT_PHOTO` | **Not a photo** or **None of these are photos** in S-12 | in neither place: not shown, counted or listed |

  Every count and list of left-out images means the present waiting ones.

**Presence**
- **`PRESENT`** means the file was there at the last check, or at the last use of the file.
- **`MISSING`** means a reachable check, or a use of the file, found it gone or stored only online.
  - A missing row keeps its albums and choice.
  - It is not in the library snapshot, so it is never shown, counted or searched.
  - Its preview and embedding are deleted, and remade if it comes back.
- **A known file a check can't read** (damaged, not allowed, a failed read, or in a folder that
  can't be listed) is **not** marked missing: its row stays as it was, shown, and the check records
  a skipped item for it (the folder as one item). Opening it shows the damaged-photo box (M-10).
  So a check tells "not there" from "there but not readable", for every known row under a folder it
  can't list too.
- **Unavailable is not stored.** It is a present row whose covering tracked folders can't be
  reached right now (C-Reachability). Rows under an unreachable tracked folder are never changed by
  a check (REQ-SCAN-23).

**When rows are deleted**
- **A row is deleted only when:**
  - a different file takes its location; or
  - its folder stops being tracked and no remaining tracked folder covers it.

  There is no time limit. Deleting a row deletes its album links (cascade), and the derived stores
  delete its preview and embedding when they see the change set.
- **IDs are never reused** in normal running (`AUTOINCREMENT`). Previews and embeddings also store
  the location key and fingerprint, so stale ones are found after a restore (6.2).
- **Skipped items** list what the last check could not read, for D-10, known files included.
  Hidden and system folders, and online-only files, are never skipped items.

### 3.3 A photo's lifecycle

```mermaid
stateDiagram-v2
    [*] --> Present : a check finds a file at a new location
    Present --> Present : file edited, identity matches, details and preview refreshed
    Present --> Unavailable : its tracked folder can't be reached
    Unavailable --> Present : reachable again, same file found
    Unavailable --> Missing : reachable again, file gone
    Present --> Missing : file gone or stored only online, at a check or on use
    Missing --> Present : same file back at the same location
    Present --> [*] : different file at the location, or folder no longer tracked
    Missing --> [*] : different file at the location, or folder no longer tracked
    Unavailable --> [*] : folder no longer tracked
```

"Same file" means an unchanged fingerprint, or a changed fingerprint whose identity matches
(C-IdentityRule). When a different file appears at a location, the old row is forgotten and a new
row is made in the same transaction. A photo moved inside the tracked folders is a new photo at
its new place, and the old one becomes missing (REQ-SCAN-10).

### 3.4 The same place on two drives

The same place on a different drive can be a separate tracked folder (REQ-SCAN-01, 23).
- Tracked folders are unique by drive plus path, and folders are keyed by drive, so the two never
  share rows.
- C-Tracking's `checkAdd` returns `SamePlaceOnOtherDrive(existing)`, carrying the existing
  tracked folder, so D-16 (or D-07) shows its extra line. The new folder is then added and named
  like any other. The two need different friendly names (REQ-SCAN-33).
- **`DRIVE.label`** stores each drive's volume label, recorded on add and refreshed whenever the
  drive is seen. So S-06 can say which drive each of the two folders is on, even while that drive
  is unplugged. When two drives share a label (or have none), C-FoldersUi uses the UX's fallback,
  which the UX step decides.
- Each is reachable only when its own drive is in place. Both appear as top-level groups under
  their own names.

### 3.5 In-memory state that is not persisted

| State | Owner | Lifetime |
|---|---|---|
| Library snapshot | C-Library | Process |
| Lock state | C-WorkQueue | Process |
| Each tracked folder's reachability | C-Reachability | Process |
| Folder picked during a lock | C-Tracking | Until the lock ends |
| Allowed places (a copy of the tracked places, for the guard) | C-Tracking | Process, loaded from the catalog at start |
| Decoded previews | C-ThumbCache | Process, bounded by bytes |
| Marks with Undo on S-12 | C-ReviewUi | While S-12 is open |
| The photo view's last **Not a photo**, for its Undo | C-Messages (in M-35) | While M-35 shows |
| The photos last added to or taken out of an album, for its Undo | C-Messages (in M-02 or M-03) | While that message shows |
| The album on screen, and its scroll position while one of its photos is open | C-Nav | While that album is showing |
| Show by, the place in it, scroll positions, the open photo, the level it was opened from and whether it fills the window | C-Nav | Process (Show by also in settings) |
| Prefetched pictures (at most three) | C-PhotoAccess | Process |
| Selection, messages | C-Selection, C-Messages | Process |
| D-14 and M-23 while open | C-FullWindowUi | One visit to full window mode |
| "Done." after asking for D-14 again | C-SettingsUi | While Settings is showing |
| Pending edit (Stretch) | C-Edit | Edit session |

### 3.6 Schema changes before and after the first release

(ADR 0020)

The **first release** is the first installer the owner gives anyone to use as their own photo
app. The owner marks it; until then, the only app data in existence is on the development machine.

- **Before the first release, the schemas are edited in place, never migrated.** Each feature
  that needs a table or column changes the SQLDelight schema files directly. There are no
  migration files.
- **Each store records a development generation** in its file (`catalog.db`, `previews.db`, later
  `embeddings.db`), kept apart from SQLDelight's own schema version. Any feature that changes a schema
  raises that store's generation. So may one that changes no schema but needs **stored judgements
  made again** (for example when the photo filter first arrives, or its rules change): unchanged files
  are never opened again, so only a fresh catalog has every image judged.
- **A file whose generation differs is replaced by an empty one** when its owner (C-CatalogDb,
  C-ThumbStore, C-EmbeddingDb) opens it. This happens before C-Repair's checks, is not damage,
  sets no started-again flag and shows nothing. It only ever meets the owner's own development
  data.
- **The stores keyed by photo ID follow the catalog file.** Previews and embeddings are keyed by
  the catalog's photo IDs, which a new catalog hands out again from 1, so they are only valid
  with the catalog file they were made for. This holds before and after the first release:
  - each `catalog.db` records a random **catalog identity**, made when the file is created: on
    first use, when a generation change replaces it, and when C-Repair creates an empty one with
    no usable backup. A restore from the backup brings back the backed-up file's identity;
  - `previews.db` and `embeddings.db` each record the identity of the catalog they were filled
    for. C-Root opens the catalog first (after C-Repair and any migrations) and passes its
    identity when it opens C-ThumbStore and C-EmbeddingDb;
  - a store whose recorded identity differs is replaced by an empty one, in the same quiet way as
    a generation change, and the startup check fills it again. A store's own generation change
    empties only that store.

  So a reset catalog never meets previews or embeddings of photos it doesn't hold, whatever order
  the files were last written in. After a restore the identity matches, and the stale entries
  are pruned by location key and fingerprint (ADR 0019).
- **At the first release:**
  - the released schema becomes each store's SQLDelight version 1, the baseline;
  - generations are no longer raised. The released build replaces a file that carries any
    development generation with an empty one, so development data is never taken for a user's;
  - from then on every schema change ships a forward-only SQLDelight migration, and 7.2's test
    runs every migration from every **released** schema.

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
    participant Reach as C-Reachability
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
    Root->>Root: parse settings for the appearance only, defaults if they don't parse, nothing written
    Root->>Shell: open window in the starting state, busy sign now, panel after about 1 s, startup heading
    Root->>Rep: checkAndRepair(), on IO
    Rep->>Rep: check the catalog (quick_check, full integrity_check if repair was requested)
    alt catalog damaged
        alt usable catalog backup
            Rep->>Bak: restore catalog
        else no usable catalog backup
            Rep->>Rep: set catalog aside, create an empty one, set the started-again flag
        end
    else catalog healthy
        Rep->>Rep: keep it, clear any repair request
    end
    Rep->>Rep: check the settings (parse)
    alt settings damaged
        alt usable settings backup
            Rep->>Bak: restore settings
        else no usable settings backup
            Rep->>Rep: reset settings to defaults, no message
        end
    end
    opt both parts healthy (a clean start)
        Rep->>Bak: takeBackup()
    end
    Rep-->>Root: outcome per part
    Root->>Root: migrate schema, load settings
    Root->>Root: open the preview and (AI) embedding stores with the catalog's identity, empty ones if it differs (3.6)
    Root->>Root: load C-Tracking's allowed places from the catalog, before any user file is read
    Root->>Reach: probe every tracked folder once, no jobs sent
    Root->>Lib: load snapshot from catalog, present photos only, then follow change sets
    Root->>Shell: show Welcome (with M-33 if started again) if Welcome is not completed, else My photos at the top level, still under the busy sign
    Root->>WQ: send StartupCheck (if any folder is tracked)
    Root->>Reach: start polling every 3 s
    WQ->>Shell: lock on (busy sign now, panel after about 1 s)
    WQ->>WQ: run the scanner over every reachable tracked folder
    WQ-->>Shell: lock off, outcome
    Root->>Fail: M-29 if any part was restored from backup, else M-28 if StoppedUnexpectedly, nothing if the catalog started afresh (M-33 covers it)
```

- **The window opens first**, in a starting state that looks like the startup check's lock: the
  busy sign at once, the panel after about a second, under the startup heading (UX-31 D1). The
  integrity check, any repair, the backup and migrations run behind it, then the startup check
  continues under the same lock, so the user sees one wait.
- **Until the window-first starting state exists (repair feature), the order differs** (a deliberate
  change, made with the startup check; 4.17): the window opens after the stores open and the
  snapshot loads, and C-Root sends StartupCheck **before** the window first shows, so its lock is
  already on when the window appears and no input gets in before it. The repair feature revisits
  this when it opens the window first in the starting state.
- **How long the wait before the check is.** Measured in the performance baseline (`docs/perf/`,
  2 cores of the development machine): `quick_check` plus `VACUUM INTO` took 48 ms (standard) and
  209 ms (AI) on the 10,000-photo catalog, whose compacted copy is 1.5 MB. Scaled to 50,000 photos
  that is about **0.25 to 1 s**. Later features add columns and tables (albums, verdicts, country),
  so allow up to about 2 s at 50,000. A repair adds one copy of the backup, well under 1 s.
- **Settings before repair.** Only the appearance is taken from `settings.json` to open the window,
  by parsing it; nothing is written and nothing else reads app data before C-Repair.
- **Missing photos are already hidden**, because presence is stored. Notices after the check follow
  ux.md 3.5's order: M-29 (instead of M-28), then M-08, M-05 and M-20.
- **Only what is damaged is reset** (REQ-NFR-REL-02):
  - settings damaged with no usable backup: reset to defaults with no message; the catalog is
    kept;
  - catalog damaged with no usable backup: an empty catalog, the app starts as on first use, and
    S-01 shows **M-33** (owned by C-WelcomeUi, not a message-bar notice). Undamaged settings are
    kept;
  - a `repair.requested` marker alone never sets aside a catalog: it triggers a full
    `integrity_check`, and a catalog that passes is kept.

### 4.2 Checking a scope (first scan, startup check, folder added, look for new photos, reachable again)

```mermaid
sequenceDiagram
    autonumber
    participant WQ as C-WorkQueue
    participant Scan as C-Scanner
    participant Reach as C-Reachability
    participant Files as C-Files
    participant Meta as C-Metadata
    participant Id as C-IdentityRule
    participant Cls as C-Classifier
    participant TM as C-ThumbMaker
    participant An as PhotoAnalyzer, AI only
    participant W as C-CatalogDb writer
    participant Lib as C-Library
    WQ->>Scan: reconcile(scope)
    loop each tracked folder in scope
        Scan->>Reach: probe(root)
        alt unreachable
            Scan->>Scan: leave its rows as they are, note it for M-31
        else reachable
            par walker on IO
                Scan->>Files: list folders, no links followed
                Files-->>Scan: entries with size, modified time, hidden, system, online-only
                Scan->>Scan: skip hidden and system folders below the root
                Scan->>Scan: online-only files count as absent, online-only folders are not listed
                Scan->>Scan: compare with catalog, new, same fingerprint, changed, absent
            and processors on CPU
                loop each new or changed file
                    Scan->>Files: read(path), guarded
                    Scan->>Meta: read details
                    opt changed file at a known location
                        Scan->>Id: judge(stored identity, new identity)
                        Note over Scan,Id: Same means edited, Different means forget old row and make a new one
                    end
                    Scan->>Cls: classify, then the copies folder or the user's choice wins
                    opt effective verdict is Photo
                        Scan->>TM: make preview
                        opt AI edition
                            Scan->>An: analyze(pixels already decoded)
                        end
                    end
                    Scan->>W: insert, update or replace row
                end
            end
            Scan->>Reach: probe(root) again
            opt still reachable on its own drive
                Scan->>W: mark absent rows MISSING, except rows under a tracked folder this walk did not reach
                Scan->>W: mark returning rows PRESENT, record reached_by_outer and holds_online_only
            end
        end
    end
    W-->>Lib: change sets, snapshot republished at most every 300 ms
    Scan-->>WQ: ScanResult with removed, replaced, made missing, summary
```

Notes:

- **The diagram follows one file.** In the running pipeline (2.3, C-Scanner's pipeline) the file is
  decoded once. The processor renders its preview, and the analyzers get the same decoded picture.
  The writer then stores the row, and after it the preview (and embedding), in batches.
- **Unchanged files are not opened.** Unchanged means the same fingerprint and, for a photo, a present
  preview and, in the AI edition, a present embedding. A left-out image has neither, so for it the
  fingerprint is enough. A missing row whose file is back with the same
  fingerprint becomes present again; its preview and embedding are remade.
- **Every listed file's online-only flag is read on every walk.** This is an attribute read, never
  an open.
- **A changed file** is opened once. Its details go to C-IdentityRule.
  - **Same:** the row keeps its ID, albums and choice. Its details, preview and embedding are
    refreshed. Where the user made no choice, the classifier judges it again (REQ-SCAN-31).
  - **Different:** one transaction deletes the old row (its albums and choice go with it) and
    inserts a new one. The change set says "replaced", so the UI treats the old photo as removed
    (REQ-SCAN-26).
- **The root the user picked is always scanned**, even if hidden or inside a hidden or system
  folder of another tracked folder (REQ-SCAN-29).
- **Rows under a tracked folder this walk did not reach** (one inside a hidden or system folder of
  this root) are never marked missing by this walk. Only that tracked folder's own walk changes
  them, so they never flip between missing and present.
- **A read that returns `Absent`** (the file went, or became stored only online, between the listing
  and the read) makes the row missing, as if the listing had not shown it. It is not a skipped
  item.
- **If a read fails for another reason, the tracked folder is probed again.**
  - If the folder has gone, for example a drive pulled out during the check, the scanner stops on
    that folder with no skipped items and nothing marked missing.
  - Otherwise the file becomes a skipped item (REQ-SCAN-11).
- **Writes are batched** in transactions of a few hundred rows. Closing mid-scan loses at most the
  current batch, and the next check finishes the work.
- **Job failures.** A disk-full or unexpected failure of the job itself ends the lock with a
  `JobStopped` outcome, and C-Failures shows M-25 or M-27 (UX-31 A, B). What was committed stays.
- **The outcome's look-for-new-photos summary** (M-31) counts:
  - new photos: new rows judged photos, including a different file at a known location;
  - new left-out images;
  - the tracked folders that couldn't be reached.

  A missing photo that comes back is not counted as new.

### 4.3 Look for new photos

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Shell as C-Shell
    participant WQ as C-WorkQueue
    participant Scan as C-Scanner
    participant Lib as C-Library
    participant After as C-AfterChange
    participant Msg as C-Messages
    User->>Shell: Look for new photos (side bar)
    Shell->>WQ: send LookForNewPhotos, through LockJobs
    WQ->>Shell: lock on, heading for looking for new photos
    WQ->>Scan: reconcile(every tracked folder)
    Note over Scan: as 4.2, unreachable folders are left as they are
    Scan-->>WQ: ScanResult with summary
    WQ->>Lib: up to date, please
    Lib-->>WQ: snapshot with every change, photos whose files went or changed
    WQ->>Shell: lock off
    WQ-->>After: outcome, with both
    After->>After: read the open photo again if its file changed
    After->>Msg: M-06 and M-18 as needed, then M-31
```

**What has gone, after any lock.** C-AfterChange decides M-06 and M-18 from three things only: where she was, the outcome's snapshot, and
the photos whose files went (2.3, C-Library).
- **Where she was** comes from C-Nav. The library can move her during the lock (the photo view closes, a level gives way to the nearest one)
  or a moment after it, so C-Nav remembers each such move with the version of the snapshot that caused it. Where she was is where she stood before
  the first move newer than the lock's start, or where she stands now if there is none.
- **M-06**: the photo she had open is among those that went. It names the album if she had opened it from one.
- **M-18**: she was in My photos, some photo that went belonged to her group, and the snapshot has no photo in that group at any depth. The same rule serves for a photo found gone on use (4.10). So a group with a new path, or
  one inside a combined chain, is not empty; and a group she emptied herself brings no message.

**The open photo's file has changed, after any lock.** The snapshot can't show this: nothing in the photo's summary need differ. So the outcome also
has the photos whose files were read again. If the open one is among them, the photo view reads its picture and details again and keeps
the old ones on screen until the new ones are ready.

**The start.** There is no confirmation, and the user stays where they were (UX-18). The button is greyed out when no folder is tracked, while
selecting (CHG-13), during a lock and while editing. A press also does nothing while a dialog's flow is under way: a folder
being picked, checked, added or stopped, or any dialog open, about to open or having its answer saved. Each such flow (`DialogFlow`) says so itself from the press
that begins it to its end, and `LookForNewPhotosFlow` asks all of them. **A flow with a dialog that is added later must join that list.** The other direction
needs no list: sending puts the lock on before the press returns, and every flow looks at the lock before it begins and before it opens a dialog.

**M-31.** The scanner names every tracked folder it couldn't look in: roots that were unreachable or went away part-way, the tracked folders inside those,
and a tracked folder that has gone from inside a root that was walked. When that is all of them, M-31 says only that none could be reached,
unless something was found or left out before the last one went away: then it gives the numbers and names them all. A press takes
away the M-31 of the look before (CHG-12). A look that stops early says nothing until M-25 and M-27 exist.

### 4.4 A drive unplugged, plugged back in, or swapped

```mermaid
sequenceDiagram
    autonumber
    participant Reach as C-Reachability
    participant Files as C-Files
    participant Drives as C-Drives
    participant Lib as C-Library
    participant WQ as C-WorkQueue
    loop every 3 s, each tracked folder R
        Reach->>Files: exists(R)
        Reach->>Drives: driveAt(R)
        Reach->>Reach: compare identity with the one recorded for R
    end
    alt R gone, or another drive where R's drive was
        Reach->>Lib: R Unreachable
        Lib->>Lib: R's photos shown faded, banner M-08
        Note over Reach,Lib: nothing on another drive is read as R's
    else R reachable again on its own drive
        Reach->>Lib: R Reachable
        Reach->>WQ: send ReachableAgain(R), queued ones merge
        WQ->>WQ: reconcile R as in 4.2, panel names R by its friendly name
    end
```

- **One state, one wording.** A folder that is gone and a folder with another drive in its place
  are both just `Unreachable`; M-08 has one wording whatever the reason (REQ-SCAN-23). The
  drive-identity check stays, because it is what stops another drive's files being taken in.
- **No lock** is needed to show a folder as unreachable, and nothing is added or removed.
- **No handle is held** on any drive, so "Safely remove" works.
- **A drive under a new letter** is not looked for: its tracked folder stays unreachable
  (REQ-SCAN-23).
- **A tracked folder that was deleted or renamed** is unreachable in the same way (UX-19).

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

Showing previews never touches the original, so nothing is checked then (UX-33). A preview may
be out of date if another program changed the photo since the last check.

### 4.6 Going into groups and back

```mermaid
sequenceDiagram
    autonumber
    participant UI as C-BrowseUi
    participant Nav as C-Nav
    participant G as C-Grouping
    participant Lib as C-Library
    UI->>Nav: open group tile (GroupKey)
    Nav->>Nav: keep scroll position of this level; the new one starts at the top
    Nav->>G: level(snapshot, key), on the CPU context
    G-->>Nav: GroupLevel with its path (a chain is one part) and place, from the per-snapshot work
    Nav-->>UI: shown level
    UI->>Nav: Up, path part, Escape, mouse back button, or Show by change
    Note over UI,Nav: a Show by change is saved through C-Prefs first, and starts at the top (2.3)
    Nav->>G: level(...), restore remembered scroll
    Lib-->>Nav: new snapshot, after a lock, a rename or a change with no lock
    Nav->>G: level(...) again, nearestExisting(...) if the key is gone
    Nav->>Nav: place becomes the shown level's path
```

The grid's cells load previews through C-ThumbCache while they are composed. A cell scrolled out
of the lazy grid leaves composition, which cancels its load (4.5).

### 4.7 Adding and naming a folder

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as C-BrowseUi or C-FoldersUi
    participant Track as C-Tracking
    participant Pick as C-FolderPicker
    participant Drives as C-Drives
    participant W as C-CatalogDb writer
    participant WQ as C-WorkQueue
    User->>UI: + Add a folder
    UI->>Track: pick()
    Track->>Pick: pickFolder()
    Pick-->>Track: path, or cancelled and nothing happens
    alt a lock is on when the picker returns
        Track->>Track: hold the choice until the lock ends, then continue
    end
    Track->>Drives: driveAt(path), isDriveTop(path)
    Track->>Track: checkAdd(path)
    alt AlreadyTracked
        UI->>User: D-13 with its friendly name, no lock
    else WholeDrive
        UI->>User: D-07, name filled with the drive label if it has one
    else Ok
        UI->>User: D-16, name filled with the folder's own name, first 40 characters
    end
    opt the check also found SamePlaceOnOtherDrive(existing)
        UI->>User: D-16 or D-07 adds its extra line naming the existing folder and its drive (3.4)
    end
    User->>UI: types or accepts a name, M-30 explains any rule broken
    UI->>Track: add(path, name)
    Track->>Track: work out reached_by_outer from the hidden and system bits between any containing tracked folder and this one
    Track->>W: store tracked folder with drive identity, drive label, name and reached_by_outer, M-26 if the disk is full
    Track->>WQ: send FolderAdded(folder)
    WQ-->>UI: outcome with the summary for M-19
```

- Names are checked by C-NameRules as the user types.
- A name that is already taken stops the folder being added until the name is changed.
- **Renaming** (D-17, UX-32) is `C-Tracking.rename`: one writer update, no lock. The change set
  updates the snapshot, so the Folders row, the top-level tile, the breadcrumb and M-08 change at
  once.
- **A folder inside a tracked folder** is stored with its own name. Its scan finds every row
  already there.
- **Built with the add-a-folder feature:** everything above except the lock-held pick (the
  unreachable-folders feature), D-07 and the other-drive line (the whole-drive feature), and renaming and
  C-FoldersUi, which came with the Folders screen. Until D-07 exists a picked drive top adds nothing and shows nothing (2.3,
  C-Tracking). The picker runs on FileKit's own thread; the UI only waits for it.

### 4.8 Stopping using a folder

**Which photos go** is worked out from the tracked folders alone, by one pure rule in `core` (`StopPlan`) that the dialog and the
catalog's write both use, so what is said is what happens. No file or folder is read, so it also works for a folder that has gone.
- **Still inside.** The nearest tracked folder around it on the same drive, when its walk really reaches the folder
  (`reached_by_outer`, which always speaks of the nearest one). Then everything stays, and only the tracked row goes. A folder
  inside a *hidden* folder of another is not still inside it.
- **Otherwise** everything at or below its place goes, but for the places of the tracked folders inside it, whether or not it
  reached them.
- **The flags after it.** The nearest folder around those next inside is now the one around the stopped folder. It reaches them only
  if it reached the stopped folder and that one reached them; otherwise their flag becomes false, and they are top-level tiles.

1. **Impact** (`FolderStopping.stopImpact`), for D-08's variants. It speaks only of what the user can see (REQ-SCAN-21):
   - from the snapshot: how many of the photos that would go are **in at least one album**, each counted once, and those albums;
     the folder it is still inside; the tracked folders right inside it that it reached, whose photos stay. A folder inside one of
     those, or one it never reached, is not named;
   - from the catalog, through `CatalogReader`, as the snapshot doesn't hold the choices: whether she made a choice about any
     **present** image that would go.

   Choices on missing images, and missing photos in albums, are forgotten too but make no box appear.
2. **On confirm, one writer transaction** (`CatalogWriter.forgetTrackedFolder`):
   - sets the flags above;
   - removes every image row in the folders that go, **present or missing**, with their album places (cascade) and choices;
   - removes those folder rows. A folder that stays and hung under one of them hangs under nothing: its parent link is cleared first;
   - removes the skipped items that go;
   - removes the tracked folder's row, and the drive's row if no tracked folder, folder row or skipped item uses it.
3. **Afterwards.** The change set updates the snapshot at once. No folder is looked at, so there is no lock.
   - The place leaves the allowed places after the commit; what is inside another tracked folder can still be read.
   - C-ThumbStore, and later the embeddings, delete those photos' previews when they see the change set.
     **Known limit:** closing the app, or a full disk, between the commit and that deletion can leave some previews behind. They are
     never shown, and stay until the orphan pruning that comes with catalog repair (ADR 0006, ADR 0019).
   - Freed pages in `catalog.db` and `previews.db` may still hold the old bytes until they are used again (6.6).
   - M-16 replaces any action message showing. The M-19 notices that name the folder, as the one added or as the one another lies
     inside, go; they are matched by the folder's ID, so also after a new name.
   - Where the user was in My photos is found again as after any change (4.6), with no message.
   - Adding the folder again later is like the first time: new rows, no albums, no choices (REQ-SCAN-21).
   - A full disk means nothing changed. M-26 comes with its feature; until then it is only logged.

### 4.9 The left-out images review (S-12, no lock)

```mermaid
sequenceDiagram
    autonumber
    participant R as C-ReviewUi
    participant Rev as C-Review
    participant Dec as C-Decoder
    participant Gone as C-GoneFile
    participant TM as C-ThumbMaker
    participant W as C-CatalogDb writer
    R->>Rev: leftOut(), read from the catalog, grouped by folder, headings by friendly name
    R->>Rev: show(id) on Show
    Rev->>Dec: decode(path, fit picture area), not stored, guarded read
    alt file gone or stored only online
        Rev-->>R: NotThere
        R->>Gone: markGone(id)
        Gone-->>R: gone, so the row and count go and the picture area explains
    end
    R->>Rev: markPhoto(id) on It's a photo
    Rev->>W: store user choice PHOTO, M-26 if the disk is full
    W-->>R: change set, count goes down, photo appears in its groups
    Rev->>TM: make its preview in the background, within 5 s
    R->>Rev: undo(mark) while S-12 is open
    Rev->>W: restore each image's earlier choice, the preview goes with the change set
```

- **Not a photo** stores `NOT_PHOTO` in the same way.
- **None of these are photos** (on every folder heading with at least one waiting image) stores
  `NOT_PHOTO` for the folder's images that are listed as waiting, in one transaction, so one change set
  updates the count once. The returned mark lists the images it changed, each with its earlier choice; Undo
  restores exactly those in one transaction. A full disk changes nothing and gives M-26.
- **Undo restores the earlier choice**, it doesn't clear it: an image taken out in the photo view and then
  marked here is waiting again after Undo, where the classifier alone would make it a photo.
- **The way in** shows the left-out count from the snapshot: present images whose effective verdict
  is left out, including those in unreachable folders.
- **The list itself** comes from the catalog, not the snapshot: C-Review re-reads it when a change
  set touches images (during a lock, at most as often as the snapshot is republished).
  - The signal is the new snapshot itself, so the headings are worked out from the same library. So C-Library also publishes one when
    an image she said is no photo goes, or comes back, though the snapshot holds nothing of it: its marked row goes, or is back.
  - Each read also asks for the images she marked during this visit, or is marking now, so their rows keep
    their places by the same ordering rule; the screen draws their status over them. A read that began before
    a mark is done again. Leaving S-12 forgets the marks.
  - An image shown whose row has gone gives way to the start line, unless it was **Show** that found it gone: then UX-10's words
    stay until another image is shown or she leaves, also when a check took it out a moment before.
  - Pressing **Show** on another image meanwhile doesn't stop the first from being taken out; it only goes unsaid.
- **During a lock** the screen is greyed out like any other. Rows with **Undo** keep it, and the
  list follows the change sets.
- **Built first** (with the filter): the way in, the list, and Show. Showing one image cancels the one
  still loading. The picture is held only by the screen's state and goes when another is shown or S-12
  closes.
- **C-Nav holds which side bar section is showing** (My photos or Images left out). Going to Images
  left out closes an open photo and keeps My photos' place and scroll positions, so My photos returns
  to the same group.

**Adding a photo to an album** (no lock, no file is touched). **Add to album…** opens D-01 from the snapshot's
albums. Choosing one closes it and C-Albums puts the photo in, in one catalog write; its change set brings the new
count to the side bar's album and D-01, and M-02 shows with the place it can take back. **New album…** swaps D-01 for D-02, and
**Make album** then makes the album with the photo in it, also in one write. **Cancel** closes either dialog and
nothing is added. A save that fails changes nothing on screen and is reported on the error output until M-26 exists.

**Adding a selection to an album** is the same flow for a set of photos, still one catalog write. D-01 greys out an album only when it
holds every selected photo. Once saved, selecting stops and M-02 says how many were added and how many were there
already. Its **Undo** takes out only those added, in one write, and leaves her where she is.

**Tidying an album** (no lock, no file is touched). Each is one catalog write, and what is on screen follows its change set.
- **Taking a photo out** works as **Not a photo** does (4.10), but the photo leaves this album only. Its **Undo** puts it
  back; its place among the photos comes from the usual photo order, so nothing about the place needs remembering. If
  its file has gone since, the album has it again but the view doesn't move, also if the file returns.
- **Renaming** changes the name in the snapshot, from which the side bar, the heading, D-01 and **‹ Back to …** all read it.
- **Deleting** asks first with D-04, which counts the photos shown. Then C-Nav goes to My photos at the group and scroll
  position it kept, and M-15 shows.

### 4.10 Opening a photo, stepping, full window mode, and a file that has gone

C-PhotoUi asks for the photo sequence (from C-Grouping, the album or the search result) and asks
C-PhotoAccess for the picture at the display size, with the previous and next photos prefetched.
Full window mode steps through the photo view's own sequence and position (2.3), so leaving shows the photo reached. The sequence is recomputed from each new
snapshot.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as C-PhotoUi or C-FullWindowUi
    participant PA as C-PhotoAccess
    participant Files as C-Files
    participant Gone as C-GoneFile
    participant Reach as C-Reachability
    participant W as C-CatalogDb writer
    participant After as C-AfterChange
    User->>UI: open, Previous, Next, arrow key
    UI->>PA: load(photoId, view size)
    PA->>Files: read(path), guarded
    alt bytes
        PA-->>UI: Loaded, decoded as the file is now
    else tracked folder unreachable
        PA-->>UI: Unreachable, M-09 and M-24
    else damaged
        PA-->>UI: Damaged, M-10 and M-24
    else not there, or stored only online
        PA-->>UI: NotThere, nothing marked
        UI->>After: gone on Open, Show or Copy?
        After->>Gone: markGone(photoId)
        Gone->>Reach: probe every root that covers it
        alt reachable on its own drive
            Gone->>W: set presence MISSING, no lock
            W-->>W: change set, photo leaves snapshot, preview and embedding deleted
            Gone-->>After: MarkedMissing
            After->>After: back to the set it was opened from, leave full window mode
            After->>After: drop pending edit (with editing), nearest group if emptied
            After-->>UI: M-32 (and M-18 if its group emptied)
        else a check took it out first
            Gone-->>After: AlreadyGone, so the message after that check explains it
        else not reachable
            Gone-->>After: FolderUnreachable, so it stays, M-10 until M-09 exists
        end
    end
```

- **Loading never marks.** Only what the user does (opening, stepping to, copying, **Show**) asks C-GoneFile, so reading the neighbours ahead
  can't take out a photo she never went to.
- **Exactly one explanation for each photo.** The catalog's single writer lets one change take the photo out. If it was the user's action, its
  change set says so (`photosFoundGone`) and C-Library leaves the photo out of what the next lock's outcome says went, so M-32 tells and M-06 doesn't. If it
  was a check, `markGone` gives AlreadyGone, nothing more is said, and M-06 tells. This needs no agreement about timing between them.
- **Going back and the messages come in one step**, without waiting for the snapshot. M-18 is worked out as after a lock (4.3), from where she
  was before the photo went.
- **It is finished also when the photo view closes first**, as the library may close it before the answer comes: it runs in the window's scope.
- **Copying a photo already shown as damaged** (Ctrl+C) doesn't try the copy, but does ask whether its file has gone since.
- **A copy that finds the file gone after she has stepped on** takes the photo out and says so; she stays on the photo she is on.
- **It can't be saved** (a full disk): the photo stays and is shown as damaged; the next check finds it gone.

- **Copy picture, Ctrl+C, and later Edit and (Stretch) Save as a copy and Change the original** use the same
  path, with the action passed to C-AfterChange for M-32's wording.
- **Not a photo** (CHG-03) goes through C-Review's `takeOut`, with no lock. The view stays on the photo until a
  snapshot without it arrives, then steps to the next photo of the sequence it had, or the previous one if
  it was the last; with neither, the photo view closes and C-Nav shows the level, or the nearest one that
  still exists. So the new photo and its "N of M" change together. M-35 shows once the choice is saved. Its
  **Undo** puts the photo back in its place. If the user is still on the photo the view had stepped to, it returns
  to the one put back, as soon as a snapshot has it again; the view stays as it is until then, and any move of
  hers in between wins. Anywhere else, and after a set's only photo (the view had closed), she stays where she
  is. So the undo write says whether it changed anything: one that didn't moves nothing.
- **Until the photo view's unreachable state exists**, the photo view shows the
  damaged case (M-10, M-24's damaged wording) for a file whose tracked folder can't be reached.
- **Nothing about "online" is ever shown** (REQ-SCAN-30).
- **A file that is there but has changed** opens as it is now, with nothing said. Whether it is
  still the same photo, and its preview and details, are settled at the next check
  (REQ-SCAN-09).

### 4.11 Copy to the clipboard

```mermaid
sequenceDiagram
    autonumber
    participant UI as C-PhotoUi
    participant Share as C-Share
    participant PA as C-PhotoAccess
    participant Clip as C-Clipboard
    participant After as C-AfterChange
    UI->>Share: copy(photoId) from the button or Ctrl+C
    Share->>PA: load(photoId, at most 24 megapixels)
    alt Loaded
        Share->>Clip: putImage(the right way up)
        Share-->>UI: Copied, M-01
    else Unreachable or Damaged
        Share-->>UI: reason, button greyed with M-24, Ctrl+C shows M-11
    else NotThere
        Share-->>UI: nothing copied
        UI->>After: gone on Copy, M-32 couldn't copy (4.10)
    else ClipboardBusy
        Share-->>UI: nothing copied, M-11 without a reason
    end
```

Another program holding the clipboard is rare and brief: C-Clipboard tries again a few times
within about half a second before it reports `Busy`.

### 4.12 Appearance changes, search, shutdown

- **The computer's appearance settings change**: C-SystemLook emits, C-Appearance combines the new
  settings with the user's choices, and C-Theme recomposes the window in one frame, during a lock
  too.
- **Search (AI, Stretch)**:
  1. tokenize and embed the words;
  2. compute cosine similarity against the in-memory embedding matrix;
  3. keep matches above the fixed good-match level, ordered by score.

  Only photos in the snapshot are searched. The search re-runs when the snapshot changes during a
  lock (ux.md 3.4).
- **Shutdown**: closing the window is allowed at any time. What the user has already asked to
  have saved is saved first; then the application scope is cancelled:
  - the scan stops;
  - the open transaction rolls back;
  - the databases close;
  - C-SessionMarker removes `session.open`;
  - the instance lock is released;
  - the process ends.

  The window goes at once; the rest waits up to five seconds in all for the saves and for running
  work to stop. Work still running then is cut off by the process ending, with nothing closed under it. Compose must be told
  not to end the process itself when the window closes, or none of this runs.

  The window's own coroutines are cancelled as it closes, so a save must not depend on them. C-Root
  hands the window every service that saves for the user wrapped so that each save runs to its end in
  a scope of its own (`UserSaves`). **A new service the window saves through needs the same wrapping.**
  C-GoneFile is left out on purpose: she didn't ask for that write, and if closing cuts it off, the next start's check finds the same.

  With an unsaved edit (Stretch), D-11 is shown first.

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
        Fail->>UI: M-25
    else a user action
        Src-->>Fail: report(DiskFull, user action), nothing changed
        Fail->>UI: M-26
    else Photopher's own work outside a lock
        Fail->>UI: M-25 no-work-stopped wording, once until OK
    end
    Src->>Fail: unexpected exception inside a lock job
    Fail->>UI: M-27, the lock ends, photos found so far stay
    Src->>Fail: unexpected exception in a user action or service outside a lock, or damaged data
    Fail->>Sess: requestRepair() if data is damaged
    Fail->>UI: D-15 Photopher has to close, over everything
    UI-->>Fail: Close Photopher
    Fail->>Fail: close without removing session.open, so M-28 or M-29 shows next time
```

### 4.14 The walking skeleton (temporary)

Before any UX screen exists, C-Root wires only what the skeleton needs and fills the window with
C-Skeleton. The flow proves the whole path from bytes to a stored preview and stored details,
read back, in both editions.

```mermaid
sequenceDiagram
    autonumber
    participant Main as Edition main
    participant Root as C-Root
    participant Dirs as C-AppDirs
    participant Cat as C-CatalogDb
    participant TS as C-ThumbStore
    participant Sk as C-Skeleton
    participant Meta as C-Metadata
    participant TM as C-ThumbMaker
    Main->>Root: start(EditionFeatures)
    Root->>Dirs: resolve app data and the bundled native folder
    Root->>Root: point sqlite-jdbc and (AI) ONNX Runtime at natives, before either loads (6.13)
    Root->>Cat: open catalog.db, an empty one if its generation differs (3.6)
    Root->>TS: open previews.db with the catalog's identity, an empty one if its generation or that identity differs (3.6)
    Root->>Sk: open the window titled from C-Strings, content empty while working
    opt AI edition
        Root->>Root: launch the AI analyzer's preparation on the AI context, which opens C-ClipModel's session on the image encoder, held unused until shutdown
    end
    loop each bundled sample, on IO and CPU
        Sk->>Sk: read the sample's bytes from its classpath resource
        Sk->>Meta: read(bytes)
        Sk->>Cat: write the sample's row through the writer, the same row every start
        Sk->>TM: make(id, bytes)
        TM->>TS: put the 240 px preview
    end
    Sk->>Cat: read each row back
    Sk->>TS: get each preview back
    Sk-->>Root: state shows two previews, each with date taken and camera
```

- **The samples are not user files.** They are resources of the app, read as bytes, so the C-Files
  guard does not apply and nothing is unpacked to disk. The same code reads them from Gradle and
  from the installed app.
- **Their catalog rows hang off one placeholder drive and folder** that stand for the bundled
  samples. Each start writes the same rows again, so the catalog does not grow. The first feature
  that adds the real first run raises the catalog's and the preview store's development
  generation (3.6), so no sample row reaches its catalog.
- **Threading follows section 5 from the start.** C-Root creates the application scope and the
  IO, CPU and writer contexts. Every catalog and preview write goes through the one writer, and the
  UI thread never waits on a file or a decode.
- **The AI edition loads ONNX Runtime at start.** `app-ai`'s `main` only passes its analyzer in
  `EditionFeatures` (ADR 0004); C-Root launches the analyzer's preparation from its launch path,
  on the AI context, never on the UI thread. It opens an ONNX Runtime session on the bundled
  image encoder and nothing uses it, so the owner can see ONNX Runtime load from the install
  folder's `natives\`, not `%TEMP%`. It costs the AI edition's start some time and memory (about
  a second, and roughly the encoder's size) until a feature uses the model.
- **What is not wired yet:** C-Files, C-Repair, C-SessionMarker, C-Instance, C-Logging, settings
  and the theme. Startup in 4.1 grows into place as those arrive; 4.1 is the target, not this
  flow.

### 4.15 A performance baseline run (development only)

One run times one edition. The owner runs it for each edition in turn, never both at once.

```mermaid
sequenceDiagram
    autonumber
    actor Owner
    participant L as 2-core launcher
    participant PR as C-PerfReport
    participant PD as C-PerfData
    participant Root as C-Root scan wiring
    participant Pipe as C-Scanner pipeline
    participant St as C-CatalogDb and C-ThumbStore
    Owner->>L: perfReport for one edition, with target, count and seed
    L->>PR: start a JVM already limited to 2 cores, with the edition's classpath, heap limit and app resources
    PR->>PR: record the run conditions, logical processors seen, worker counts
    PR->>PD: generate or reuse the library, restoring it if an earlier run mutated it
    PD-->>PR: library and manifest
    PR->>PR: new run folder with fresh app data, native library paths set
    PR->>Root: scan wiring with the run's app data, dispatchers and the edition's features
    Root-->>PR: pipeline and collaborators
    PR->>Pipe: walker alone over the library
    PR->>Pipe: first scan of the whole library, heap and process memory sampled
    Pipe->>St: batches of rows, then their previews
    PR->>Pipe: processors alone on the manifest's JPEG photos, then its HEIC photos
    PR->>St: average stored preview size, one screenful of previews cold then warm
    PR->>St: quickCheck and compactCopy on the catalog
    PR->>Pipe: rescan with no changes
    PR->>PD: mutate a small share
    PR->>Pipe: rescan after the changes
    PR->>PR: photo open decodes, scaled decoding check, preview quality sweep
    PR-->>Owner: report with each number beside its target or estimate, also saved in the run folder
```

- **Nothing of the user's is touched.** The app data is a fresh folder under the generated
  library's `runs\` folder (7.4), and only the generated library is read. A target under a
  folder kept in sync with an online service is refused before anything is written (7.4).
- **The end of the run.** The report closes with:
  - the target's size, and that the owner deletes it when finished;
  - whether antivirus scanning and indexing were found to be excluded for the target, with a
    recommendation to exclude it from both.
- **The mutation stays** in the library after the run; the next run that needs the original
  library has C-PerfData put it back first (7.4).
- **"Cold" previews** means the preview store closed and opened again, so SQLite's own cache is
  empty, and nothing decoded yet. The operating system's file cache can't be emptied without
  administrator rights, so the report says the disk may still be warm.

### 4.16 The first run (the part of 4.1 and 4.2 the first-run feature builds)

The first-run feature builds startup without repair, the session marker, the single instance, the
startup check or reachability polling. 4.1 stays the target; each of those slots in later at the
place 4.1 shows.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Root as C-Root
    participant Track as C-Tracking
    participant Lib as C-Library
    participant Wel as C-Welcome
    participant UI as C-WelcomeUi and C-BrowseUi
    participant WQ as C-WorkQueue
    participant Scan as C-Scanner
    participant W as C-CatalogDb writer
    participant TS as C-ThumbStore
    participant Cache as C-ThumbCache
    Root->>Root: locate app data, set native library paths, open catalog then previews, load libheif
    Root->>Track: load the allowed places from the catalog
    Root->>Lib: load the snapshot, present photos only, then follow change sets
    Root->>WQ: start taking lock jobs
    Root->>Wel: isCompleted()
    alt Welcome not completed
        Root->>UI: show S-01 with the suggestions from C-Tracking
        User->>UI: ticks folders, presses the main button
        UI->>Wel: complete(chosen)
        Wel->>Track: addSuggested(chosen, completingWelcome)
        Track->>W: tracked folders, drive identities and labels, names, Welcome completed, one transaction
        W-->>Lib: change set, tracked folders
        Track->>Track: add the new folders to the allowed places
        Wel->>WQ: send FirstScan(new folders), through LockJobs
    else completed
        Root->>UI: show My photos at the top level
    end
    WQ->>UI: lock on, busy sign at once, panel after about 1 s
    WQ->>Scan: reconcile(new folders, progress)
    loop each batch
        Scan->>W: folder rows and photo rows, one transaction
        W-->>Lib: change set with the new photos' summaries
        Lib-->>UI: snapshot at most every 300 ms, tiles appear and fill in
        Scan->>TS: the batch's previews, one transaction
        TS-->>Cache: stored(photo IDs), empty collage cells load
    end
    Scan->>W: the tracked folder's skipped items, one transaction
    Scan-->>WQ: ScanResult
    WQ-->>UI: lock off, outcome
    Lib-->>UI: final snapshot
```

- **Not now** calls `C-Welcome.skip()`: the Welcome-completed flag alone, no job, and My photos shows
  its empty state. Closing the window on S-01 writes nothing, so S-01 shows again next time.
- **Restarting** shows the tracked folders and their photos from the catalog through the snapshot,
  with no scan, until the startup check exists. A first scan closed part-way leaves what it
  committed; the startup check finishes it later.
- **Nothing writes between opening the stores and C-Library's load** (C-Library, 2.3), and the
  allowed places are loaded before anything can read a user file.
- **The application scope** follows section 5: its own coroutines run on IO or Main, never on
  `Dispatchers.Default`, because it holds long-lived coroutines (the work queue, C-Library) that
  must not queue behind decoding.

### 4.17 The startup check (the part of 4.1 and 4.2 the startup-check feature builds)

The startup-check feature adds the single instance, the startup check and the scanner's identity
and presence rules to 4.16. Repair, the session marker, the window-first starting state, reachability
polling and the notices after the check still slot in later at the places 4.1 shows.

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant Root as C-Root
    participant Inst as C-Instance
    participant TS as C-ThumbStore
    participant Lib as C-Library
    participant WQ as C-WorkQueue
    participant Scan as C-Scanner
    participant W as C-CatalogDb writer
    participant UI as C-Shell and C-BrowseUi
    Root->>Root: locate app data
    Root->>Inst: acquireOrSignal(appData)
    alt another Photopher holds the lock
        Inst->>Inst: hand over the right to come to the front, touch wake
        Root->>Root: exit, no store opened, no window
    end
    Root->>Root: load settings.json (defaults if missing or damaged), so the first level is the saved Show by
    Root->>Root: set native library paths, open catalog then previews, load libheif
    Root->>Root: load the allowed places, whether Welcome is done, and whether any folder is tracked (catalog reads)
    Root->>Lib: load the snapshot, present photos only, then follow change sets
    Root->>TS: follow change sets (delete previews of photos made missing, replaced or removed)
    Root->>WQ: start taking lock jobs
    opt at least one folder was tracked (read before the snapshot load, sent after it)
        Root->>WQ: send StartupCheck, the lock goes on before send returns
    end
    Root->>UI: open the window on My photos at the top level, already locked, busy sign then panel after about 1 s
    Root->>Inst: collect activationRequests, bring the window to the front on each
    WQ->>Scan: reconcile(every tracked folder no other tracked folder's walk reaches)
    loop each tracked folder
        Scan->>Scan: probe, unreachable ones are left as they are
        Scan->>W: batches of new, changed, returned and replaced rows, then their previews
        W-->>Lib: change sets, photos appear, update and come back as found
        Scan->>Scan: probe again
        opt still reachable on its own drive
            Scan->>W: mark rows the walk did not find MISSING, one transaction
            W-->>Lib: made missing, photos disappear
            W-->>TS: made missing, their previews deleted
            Scan->>W: the tracked folder's skipped items, one transaction
        end
    end
    Scan-->>WQ: ScanResult
    WQ-->>UI: lock off, nothing said
```

- **When it is sent.** C-Root reads whether any folder is tracked with its other start-up catalog
  reads, before C-Library loads its snapshot, so a failed read stops start-up before anything runs
  (4.1). It sends StartupCheck only after the snapshot is loaded and C-Library and C-ThumbStore
  follow the change sets, and after C-WorkQueue has started.
- **No folder tracked** (Welcome not completed, or **Not now**): no job and no lock; the window opens
  as before.
- **Analyzers (AI edition)** may still be loading their model when the check reaches them. Each one
  prepares, once, before its first analysis (C-Root wraps them so), so no photo is analysed by an
  analyzer with nothing loaded.
- **Closing the window during the check** cancels it like any job (section 5). What was committed
  stays, and the next start's check carries on: unchanged files with their previews are not read
  again, and work a stopped first scan left (rows without previews, files with no row) is finished,
  because the startup check is the same reconcile.
- **A second launch during the check** brings the window to the front with the lock still on;
  nothing about the lock changes. Bringing the window forward never looks at the lock: the input
  gate stops the user's input only, not the window's own calls.
- **Interim, until the reachability feature:** the photos of a tracked folder that can't be reached
  at start stay shown as before, not faded and with no banner, and opening one shows M-10.
- **No notices after the check** come with this feature (they arrive with their features, 4.1).

---

## 5. Threading and concurrency

kotlinx.coroutines throughout. No component starts its own threads, except libraries that manage
their own (Skia, ONNX Runtime).

| Context | What runs there | Rule |
|---|---|---|
| **UI** (`Dispatchers.Main`, the AWT event thread) | Compose, all state holders | Never blocks. Services are `suspend` and switch context themselves. |
| **IO** (`Dispatchers.IO.limitedParallelism(8)`) | Directory walking, attribute and online-only reads, file reads, preview store reads, settings, reachability probes | Bounded, so a whole-drive scan can't flood the disk. |
| **CPU** (`Dispatchers.Default.limitedParallelism(3)` on the reference computer: hardware threads − 1, at least 1) | Decoding, scaling, encoding, libheif, large grouping computations | Leaves room for the UI. Each libheif decode has its own context. |
| **Writer** (`Dispatchers.IO.limitedParallelism(1)`) | Every write to `catalog.db`, `previews.db` and `embeddings.db`; emits change sets and C-ThumbStore's `stored` | Single writer: SQLite allows one, and change sets stay ordered. Reads use separate connections (WAL). |
| **Library** (one coroutine, on its own `Dispatchers.IO.limitedParallelism(1)`) | Applies change sets and reachability states, publishes snapshots | The only mutator of the snapshot model. On a view of IO, not of `Default`, so it never waits behind the scan's decoding on the CPU context. `AppDispatchers` gains this `library` context, created by `ProductionDispatchers` with the others and replaced by a test dispatcher in tests. |
| **AI** (one coroutine; ONNX intra-op threads = 2, inter-op 1) | CLIP inference | Shares the CPU budget (6.5). Intra-op threads don't spin while waiting (ONNX Runtime's `session.intra_op.allow_spinning` set to off). Otherwise they would take time from the 3 CPU workers on the 4 logical processors. The setting is applied in C-ClipModel's session options; **still unproven:** its effect, which no run has measured on its own (the AI baseline run met its target with it on). |
| **Work queue** (one coroutine) | Runs lock jobs one at a time | Never two locks at once. |
| **Reachability** (one coroutine) | Polls every 3 s on IO; sends ReachableAgain | Never blocks on the queue. A probe asked for by a job or C-GoneFile runs on the caller's context. |
| **Instance** (one coroutine, application scope) | Reads the wake file's modified time every 1 s on IO; brings the window to the front on Main | Never touches the lock state or the stores. |

**The lock-job channel.** C-Root creates one channel. C-WorkQueue receives from it. C-Root,
C-Tracking, C-Reachability, C-Shell (Look for new photos) and C-Edit send to it through
`LockJobs`. With `JobRunner` and `LockJobs` as ports, the work queue depends on no component that
feeds it.

**Notifications.** Change sets (C-CatalogDb) and `stored` (C-ThumbStore) are emitted on the writer
context after each commit, in order, never dropped; a slow collector makes the writer wait at its
next emit. Their collectors (C-Library, the derived stores, C-ThumbCache) never block the writer
while it waits: a collector that writes does so through its own writer call after it has received
the notification.

**Pipeline and back-pressure.** The pipeline runs walker → readers → processors (→ analyzers) →
batch writer, joined by bounded channels (stages in 2.3, C-Scanner's pipeline).
- **The walker runs ahead.** Its queue holds small items, so it can run far ahead and give the
  "about" total early.
- **File bytes are bounded.** The queue between readers and processors holds file bytes, so it is
  short: about two items per CPU worker. At most (8 reads in flight + that queue) files' bytes are
  in memory, about 60 MB with 12 MP photos.
- **The writer's queue** holds finished results (a preview is about 20 KB) up to one batch.
- **Full-size decoding uses native memory.** Skia and libheif decode outside the Java heap: about
  48 MB per CPU worker for a 12 MP picture decoded at full size. So the performance baseline
  reports process memory as well as heap (6.5).
- **Memory stays flat at 50,000 photos.** Nothing in the pipeline grows with the library except
  the walker's fingerprints for the folder or scope it is comparing, its count, and, for missing
  marking, the set of folders each tracked folder's walk listed and the IDs of rows it did not find
  (small: they grow with folders and with deleted files, not with photos).

**Which threads run what.** Each stage runs on its own context. The coroutines that only
coordinate (starting stages, moving items between channels, the application scope's own work) run
on IO or Main, **never on `Dispatchers.Default`**. The CPU and AI contexts are views of
`Dispatchers.Default`, whose thread count is the number of logical processors. Under the 2-core
limit that is 4, and the CPU context (3) and the AI context (1) can keep all 4 busy with blocking
native work, so anything else queued on `Default` would wait.

**Limiting Photopher to 2 cores** (CHG-02, 6.5). The limit is the process's processor affinity, and
it must be in force **before the JVM starts**. The JVM sizes its view of the processors, its
garbage-collector threads and `Dispatchers.Default` when it starts. The app's CPU context (hardware
threads − 1, so 3 on 4 logical processors) and ONNX Runtime's pools follow from those numbers.
- **Applied from outside.** A development-only launcher applies the limit and starts the process.
  Neither the app nor the timing harness changes its own affinity.
- **Shown in the report.** The harness prints what it sees (logical processors, CPU and IO worker
  counts), so a run that is not limited says so.
- **Confirmed in the performance baseline's runs:** HotSpot on Windows takes its processor count
  from an affinity set before start, and a process started this way from a Gradle task gets the
  launcher's affinity (both runs saw 4 logical processors, under the mask `3C`, with 3 CPU workers).
- **Left to the LLD:** which cores, and the launcher's exact form. The same launcher also starts the
  app itself, limited, for the owner's checks.

**One update path for the snapshot.** C-Library applies two inputs, on its one coroutine:
- the catalog writer's change sets, from scans, albums, choices, renaming, stopping a folder and
  gone files;
- C-Reachability's states.

Every change becomes a new immutable snapshot, so the UI never sees a half-applied batch.

**Changes outside a lock.** These go through the single writer like everything else, and the UI
only offers them outside a lock:
- user actions: albums, marks in S-12, renaming, stopping a folder;
- a gone file being marked missing.

**The lock is a state, not a mutex.** C-InputGate and C-Dialogs read `LockState`.

**What waits behind the scan.** During a scan the CPU context's 3 workers are busy with decoding,
so other CPU work queues behind them:
- C-Grouping's level for a new snapshot, and C-ThumbCache's preview decodes, each wait at most for
  one file's processing before a worker takes them: about 20 ms per file per worker in the
  standard edition and 50 ms in the AI edition (6.5), up to about 300 ms for a HEIC decoded in
  full; inside the 5 s preview target;
- C-Library, the writer and the work queue are on views of IO, so they don't wait for the CPU
  context at all;
- the UI thread is outside both pools.

**Timing.** The busy sign and panel timing and the reachability interval use an injected `Clock`,
so tests run them in virtual time.

**Cancellation and failure.** There is one application scope with a `SupervisorJob`, cancelled on
window close, after the user's saves, which have a scope of their own, have finished (4.12). A failure in a job is caught at the job boundary and reported to C-Failures; it does
not cancel siblings.

---

## 6. Cross-cutting concerns

### 6.1 Errors and Photopher's own failures

- **Expected failures are values** (CLAUDE.md rule 9): `ReadResult` problems, `ImageResult`,
  `CopyResult`, `GoneResult`, `SaveResult` (Ok, DiskFull), `AddCheck`, `NameCheck`,
  `RepairOutcome`. The UI maps each to the ux.md wording.
- **Problems with the user's files** never stop a scan (REQ-SCAN-11). Per-file failure boundaries
  turn them into skipped items (D-10, M-05).
- **Photopher's own failures** (REQ-NFR-REL-01) go to C-Failures, which classifies and routes them
  (4.13). D-15 is used only where it is simple: a failure caught at a service boundary outside a
  lock.

| Failure | Detected by | User sees | Can D-15 show before closing? |
|---|---|---|---|
| Disk full during a lock job | `SaveResult.DiskFull` (SQLite `SQLITE_FULL`, `IOException` with no space) | Lock ends, M-25 | Not needed: Photopher carries on |
| Disk full on a user action | same | Change not made, M-26 | Not needed |
| Disk full on Photopher's own work outside a lock (the preview after marking, the startup backup) | same | M-25 "no work stopped", once until OK | Not needed |
| Unexpected exception inside a lock job | job boundary | Lock ends, M-27 | Not needed: Photopher carries on |
| Unexpected exception in a user action or background service outside a lock | service boundary, coroutine exception handler | D-15 (its state can't be trusted) | **Yes** |
| App data found damaged while running (`SQLITE_CORRUPT`, `SQLITE_NOTADB`) | C-CatalogDb result | D-15; `repair.requested` written; repaired at the next start, then M-29 | **Yes** |
| Anything else (see below) | The uncaught exception handler logs it if it can, and the process ends | Nothing at the time; M-28 (or M-29) at the next start, because `session.open` is still there | **No** |
| App data found damaged at start | C-Repair | Restored under the startup busy sign and panel, then M-29. With no usable backup: damaged settings reset to defaults with no message; a damaged catalog starts afresh, with M-33 on S-01 (C-WelcomeUi) | Not needed |

"Anything else" covers:
- an exception while drawing the UI or handling a UI event;
- `OutOfMemoryError`;
- a crash inside native code (libheif, ONNX Runtime, Skia);
- a JVM fatal error;
- the process being killed;
- power loss.

Further rules:
- **Native code** is called on worker threads. Its error codes become `Damaged`. A native crash
  can't be caught in-process; it is covered by M-28 at the next start (UX-31 C2).
- **Damaged previews or embeddings** are not the user's data (REQ-NFR-REL-02 lists the catalog,
  albums, choices and settings). The file is recreated empty, and the startup check remakes it
  under the usual panel, with no notice.
- **No failure affects an original** (REQ-NFR-SAFE-01). Nothing is sent anywhere (REQ-NFR-OFF-01).

### 6.2 Backup and repair

(REQ-NFR-REL-02, ADR 0019)

- **What**: `catalog.db` and `settings.json`. The catalog holds the tracked folders and their
  names, folders, photos including missing ones, choices, albums and skipped items. Previews and
  embeddings are derived data, and are rebuilt instead.
- **Where**: `backup\` inside the app data folder, never in a tracked folder (REQ-NFR-DISK-02).
- **When**: at every **clean start**, before schema migration and before anything changes this
  session. A clean start is one where C-Repair finds that:
  - the catalog passes SQLite's `quick_check` (and `integrity_check` when a repair was requested);
  - the catalog opens with the expected schema family;
  - `settings.json` parses (or is missing on first use).

  The two parts are backed up together, but checked, restored and reset **separately**.
- **How**: `VACUUM INTO` a temporary file in `backup\`, then an atomic rename over the previous
  backup. Settings are copied the same way. The previous backup is replaced only once the new one
  is complete, so there is always one usable backup after the first clean start.
- **Disk use**: about the catalog's size, compacted. Measured in the performance baseline at
  1.5 MB for 10,000 photos (about 150 bytes a photo with that build's columns); with the columns
  and tables later features add, about 10 to 15 MB at 50,000. Each remembered missing photo is one
  such row. One backup is kept.
- **Time**: the check and the backup run behind the startup busy sign (4.1): measured 48 to 209 ms
  at 10,000 photos, so about 0.25 to 1 s at 50,000, up to about 2 s once the catalog has all its
  tables (4.1).
- **Damage detection at start**, per part:
  - the catalog is damaged if it fails to open, or `quick_check` is not "ok". A `repair.requested`
    marker (written when damage was met while running) does not by itself mean damage: it makes
    C-Repair run the full `integrity_check`, and a catalog that passes is kept and the marker
    cleared;
  - the settings are damaged if `settings.json` exists but does not parse.

  Settings damage never touches a healthy catalog, and catalog damage never touches healthy
  settings.
- **Restore**, for each damaged part with a usable backup:
  1. The damaged file is moved aside and its backup is copied into place.
  2. Migrations run, and startup carries on as normal with the startup check (UX-31 D).
  3. After a catalog restore, previews and embeddings whose photo ID, location key and fingerprint
     no longer match a catalog row are pruned.
  4. After the check, M-29 is shown.

  The startup check brings presence up to date, so photos that went missing since the backup are
  hidden again by the time the lock ends.
- **No usable backup of a damaged part** (no backup yet, or the backup damaged too; REQ-NFR-REL-02):
  - **settings only**: `settings.json` is set aside and replaced by defaults, with no message
    (REQ-NFR-REL-01). The catalog, with its folders, names, albums and choices, is kept;
  - **catalog**: `catalog.db` is set aside and an empty catalog is created with the
    **started-again** flag set (3.2, `APP_STATE`). The app starts as on first use: S-01 with the
    box **M-33** (C-WelcomeUi), and no M-28 or M-29. Undamaged settings are kept. The flag is
    cleared only when Welcome is completed, so M-33 shows again if the user closes the window on
    S-01 (UX-31 D5).

  A first start with no app data at all is simply a first start, not damage.
- **Unexpected stop detection**: `session.open` is created at start and removed at a normal close
  (including closing during a lock). If it is present at the next start, M-28 is due (or M-29,
  which covers both).

### 6.3 Logging

Logging is local only (ADR 0017): SLF4J with Logback, rolling files in `logs\`.
- INFO: lock start and end, with counts and durations; reachability changes.
- WARN: skipped items.
- ERROR: unexpected failures, with stack traces.

Nothing is ever sent anywhere, and nothing in the UI shows logs.

### 6.4 Settings

One `@Serializable` `Settings` class in `settings.json`, written via a temporary file in app data
and an atomic move.

| Setting | Values | Default | Requirement |
|---|---|---|---|
| Show by | Folder, DateTaken, Camera, Country, AllPhotos | Folder | REQ-BROWSE-03, REQ-SETTINGS-02 |
| Text size | FollowComputer, UserChoice(Normal / Larger) | FollowComputer | REQ-NFR-USE-07, 11 |
| High contrast | FollowComputer, UserChoice(Off / On) | FollowComputer | REQ-NFR-USE-08, 11 |
| Full window explanation | true, false (`explainFullWindow`) | true (shown) | REQ-BROWSE-11, REQ-SETTINGS-04 |

These four are exactly the settings REQ-NFR-REL-02 resets to defaults when they are damaged with no
usable backup. Previews have one fixed quality, with no setting (6.6, REQ-NFR-DISK-01).

Tracked folders, their friendly names and albums are in the catalog, as are two app-state flags
(`APP_STATE`): **Welcome completed** and **started again** (M-33). Keeping them in the catalog
means a settings reset never sends the user back to Welcome, and a fresh catalog always starts
with Welcome. A setting that can't be saved
(disk full) is not changed on screen, and M-26 is shown (UX-31 A2).

**Built in steps.** Show by arrives first, with the file itself; each later setting is one more
property with a default, so an older file still loads. The names written in the file are fixed
separately from the code's names (`allPhotos` for the list of all photos). A choice this version doesn't know, such as one written by a
later version, counts as not set: that setting gets its default and the others are kept. The file is written to `settings.json.tmp`, flushed to the disk, then
moved over the old one. **Interim until C-Repair:** a damaged file gives the defaults, nothing is said
or written at start, and the next setting saved replaces it. **Until M-26 exists** a setting that
can't be saved is reported on the error output only. Both editions share the file, and a setting an
edition doesn't know is dropped when it saves.

### 6.5 Performance

The reference computer is a mid-range laptop about 10 years old with **2 cores (4 threads)**, an
SSD and Windows 11. The design and the estimates below are sized for it. "CPU ms" is time on one
core. With 3 worker threads on 2 cores with hyper-threading, about 2.3 cores' worth of work runs
in parallel.

**Where the estimates are confirmed.** The performance baseline and the owner's checks (7.5) time
the generated library (7.4), JPEG and HEIC, on the **owner's development machine with Photopher
limited to 2 cores** (processor affinity: 2 physical cores, their 4 logical processors where the
machine has hyper-threading), which stands in for the reference computer (CHG-02). Its cores may
still be faster than the reference laptop's, so a target passed with little margin is reported as
such.

**What the estimates rest on.** The figures below are the performance baseline's measured runs
(`docs/perf/F01-baseline.md`: the generated 10,000-photo library, 12 MP, both editions, on the
development machine's AMD Ryzen 5 7600X limited to 2 cores, mask `3C`). Figures at 50,000 are scaled from
10,000 and marked so. The development machine's cores are much faster than a 10-year-old laptop's
(perhaps 2 to 3 times per core); since CHG-02 it is the machine the targets are checked on, so the
margins are stated for it, and a margin under about 3 would be worth a second look on slower
hardware.

| Target | Design | Estimate (measured unless marked) | Assessment |
|---|---|---|---|
| Standard first scan: 10,000 in 24 min, 50,000 in 2 h = **144 ms per photo** (REQ-NFR-PERF-01, 05) | Header-only metadata; Skia (libjpeg-turbo) with scaled JPEG decoding; HEIC embedded thumbnails where large enough; 3 CPU workers | **8.5 ms per photo** wall, 22.6 ms process CPU (10,000 in about 85 s; 50,000 in about 7 min, worked out). Processor stage alone: JPEG 23 ms CPU, HEIC by its thumbnail 8 ms CPU. If every photo were 48 MP: about 35 ms per photo (worked out from decode times). A HEIC decoded in full (no thumbnail large enough) costs about 300 ms; if 10% of photos took that route, about 12 ms more per photo (worked out) | **Met, about 17× margin** (about 4× if every photo were 48 MP). |
| AI first scan: 10,000 in 48 min, 50,000 in 4 h = **288 ms per photo** | As above, plus CLIP ViT-B/32 int8 sharing the CPU | **16.5 ms per photo** wall, 52 ms process CPU (50,000 in about 14 min, worked out). Processor and analyzer stages alone: JPEG 54 ms CPU, HEIC 34 ms CPU; if every photo were 48 MP, about 67 ms per photo | **Met, about 17× margin.** |
| Startup check, and **Look for new photos**, with few changes: under 5 min (REQ-NFR-PERF-03) | Walk plus attributes (including the online-only flag) only. Unchanged files are not opened. Changed files are opened once for the identity check | With a warm file cache: walk alone 0.5 to 0.7 s at 10,000; rescan with no changes about **3.5 to 4 s at 50,000** (worked out); each changed file read again adds about as much as a first-scan file (the 1% rescan read 83 files in about 0.4 s more). After a restart the file cache is cold, which was not measured; **15 to 45 s at 50,000** is the cold-cache bound (estimate) | **Met, large margin.** |
| No noticeable lag browsing or changing Show by (REQ-NFR-PERF-02) | In-memory snapshot of present photos only, at about 400 to 600 bytes per photo (20 to 30 MB at 50,000); linear grouping cached per snapshot version; lazy grids | Grouping 50,000: **tens of ms**. A throwaway timing while browsing by folder was built (warm, one thread, not under the 2-core limit, generated folder tree) took about 15 to 20 ms for the per-snapshot work at 50,000 and 3 to 6 ms at 10,000, then well under 1 ms per level. With Show by built, the same kind of timing gave about 20 ms at 50,000 and 3 to 4 ms at 10,000 for the first level of each Show by (the first call of a fresh process took up to about 35 ms). Not yet measured by `perfReport` | **Achievable.** |
| Previews within 5 s | Pre-made, memory LRU, `previews.db` on the SSD | One screenful of 100 previews read and decoded one after another: **136 to 180 ms** across both editions and cold and warm passes; estimate **under 200 ms** per screenful. Decoding, not reading, is most of it (the warm pass, with SQLite's cache full, was no faster), so C-ThumbCache's decoded LRU is what makes returning to a screenful cheap | **Met, large margin.** |
| Photo open within 10 s | Decode scaled to the view, neighbours prefetched | 12 MP to 1920 × 1080: JPEG about **40 to 60 ms**, HEIC (full decode) about **300 ms** | **Met, large margin.** |
| Memory at 50,000 (REQ-NFR-PERF-04) | Snapshot 20 to 30 MB; preview LRU 128 MB; at most 3 full pictures; clipboard copy capped at 24 MP (about 100 MB while copying); AI: embeddings 100 MB plus the model, about 150 MB | During the first scan of 10,000: peak heap 371 MB standard, 343 MB AI; peak committed process memory 693 MB and 899 MB (with native memory). Heap limit 1 GB standard, 2 GB AI | **Met** for the scan; the snapshot and LRU at 50,000 are still estimates. |
| Reachability polling | One existence check and one volume call per tracked folder every 3 s | Well under 1 ms of CPU per poll (estimate) | **Negligible.** |

**The first-run feature's first scan** (its owner check: 10,000 photos in under 24 minutes,
standard edition, 2 cores). The measured baseline supports it with about a 17× margin. What the
first-run feature adds to each file's cost is small against 8.5 ms:
- the guard: no extra system call, because the size check before each read already reads the
  path's own entry (2.3, C-Files);
- the walker's hidden and system rule and the online-only flag: data already in the listing;
- folder rows, skipped items and change sets: a few more statements per catalog transaction of 256
  rows;
- C-Library applying change sets and republishing at most every 300 ms (estimated at 1 to 2% of a core,
  2.3), and the window drawing the top-level tiles.

So no architectural change is needed for it. It is checked with `perfReport` in the standard
edition, whose first scan runs the completed C-Scanner (C-PerfReport, 2.3). Timing it
in the running app instead would need the generated library inside a suggested folder (Pictures,
Desktop or Downloads, if that folder is a plain local one), because there is no folder picker until
the add-a-folder feature. The scanner skips the generated library's hidden folders, so a first
scan processes fewer files than the library holds; per-photo figures are unaffected.

There is no time limit for showing changes made by other programs, because they are taken in only
at the set times (REQ-SCAN-09, REQ-NFR-PERF-02).

**How the performance baseline measures** (C-PerfReport, flow 4.15). It runs on the generated
10,000-photo library (7.4), once per edition, under the 2-core limit (5).

| Measurement | How | Checked against |
|---|---|---|
| First scan | The whole pipeline over the library, from fresh app data: wall time, wall ms per photo, process CPU ms per photo, peak heap, peak process memory | Standard 144 ms per photo, AI 288; heap limit 1 GB standard, 2 GB AI; the wall-time and CPU estimates in the table above |
| Per format | The processor stage alone (with the analyzer stage in the AI edition), with the app's worker counts, on the manifest's JPEG photos, then its HEIC photos: wall and process CPU ms per photo; which HEIC path made the previews (embedded thumbnail or full image) | The per-format estimates in the table above |
| Walk | The walker alone over the library | Part of the startup check estimate |
| Startup rescan | The pipeline again with no changes; then again after `--mutate` with a small share changed (changed files opened once) | Under 5 min at 50,000; the estimate in the table above |
| Previews | One screenful (the LLD sets the count from the photo grid), read from `previews.db` and decoded with Skia, cold and warm (4.15) | Within 5 s; estimate under 200 ms |
| Preview size | Average stored preview of the manifest's photos (non-photos and damaged files left out) | At most 19 KB (6.6) |
| Photo open | One JPEG and one HEIC (full image), read through C-Files and decoded at a typical view size through C-Decoder | Within 10 s; the estimate in the table above |
| Startup safety work | `quickCheck()` and `compactCopy(to)` on the catalog the first scan made | Estimate under 0.5 s at 10,000 (4.1, 6.2) |
| Scaled decoding | JPEG decode to the preview's cover size with and without scaled decoding, on generated 12 MP and 48 MP pictures (made in memory, not in the library) | The 24 to 48 MP risk in the first-scan estimate (above) |

- **Words beside each number.** Against a target, the margin is the target divided by the measured
  value:
  - at least 1.5: "within target";
  - 1.0 to 1.5: "within target, little margin" (the development machine's cores may be faster than
    the reference laptop's, as said above);
  - below 1.0: "misses target".

  Against an estimate, the words are "as estimated" or "slower than estimated (n times)".
- **From 10,000 to 50,000.** The 10,000-photo numbers are also scaled to 50,000 for the targets set
  at 50,000. They are marked as worked out, not measured; the 50,000 run comes later.
- **Run conditions** head the report: edition, logical processors seen, CPU and IO workers, heap
  limit, Java version, processor name, the library's seed, count and generator version, and
  whether scaled decoding was used, whether the library folder is marked not to be indexed, and
  whether the target is excluded from antivirus real-time scanning ("unknown" when that can't be
  read, 7.4). The report is printed and saved in the run folder, so it can
  be pasted into the gate report.
- **Estimates in the harness.** The estimates `perfReport` prints beside each number are constants
  in C-PerfReport that follow the table above; when an estimate here changes, the next change to
  the harness updates its constant.
- **How things are measured.** Process CPU time comes from the JDK's
  `com.sun.management.OperatingSystemMXBean`, which counts every thread of the process, native
  ones too (the baseline's AI run, at about 3.2 cores' worth of CPU time per unit of wall time,
  includes ONNX Runtime's threads). Peak heap comes from the heap memory pools' peak
  usage. Process memory is the committed memory, sampled while the scan runs.
- **What the baseline's scan leaves out.** Since the startup check, rescans run the scanner's
  identity and presence rules: the rescan after `--mutate` marks its deleted files missing and
  replaces the files whose identity changed, and the report says how many of each. Damaged files are
  still read again at every rescan (a damaged file has no row, so nothing tells the walker it was found damaged before; the cost
  grows only with the number of damaged files, and reading again is what finds a repaired file), and
  the report says so.
- **The photo filter in the baseline.** The first scan judges every image, so left-out images are read
  but get no preview, and only small ones that may be see-through are decoded. The figures per
  file count every file read, those included.
  From the manifest, the report says how many photos were left out by mistake and how many non-photos
  were shown as photos. The library's web graphics (800 × 600 PNG with no sign) and its icons
  (256 × 256 PNG, drawn on solid white) are expected among the latter.

**Stopping to use a folder of 10,000 photos** (measured on the development machine limited to 2 cores, with 20 albums, 800 choices and
10,000 previews; four runs each). From the confirmed press to the rows of S-06 worked out:
- about 0.08 s, or 0.13 s with 39,000 other photos in the library; the transaction itself takes about 0.07 s;
- about 0.3 s when the photos are in 3,000 folders. The time for the folder rows grows faster than their number, as parent links have
  no index: an index is the first thing to try if a library with far more folders is slow;
- the previews are gone 0.3 to 0.6 s after the press, in a transaction of its own that holds up only other writes;
- the read behind D-08's box about choices takes about 0.02 s.

**Scaled JPEG decoding.** libjpeg-turbo inside Skia can decode at 1/8 steps of full size. C-Decoder
uses this for any reduced-size JPEG decode if both hold:
- Skiko's documented codec API offers it;
- the check above shows it faster.

It chooses the smallest step whose short side is still at least the target, so previews lose no
sharpness. Otherwise C-Decoder decodes at full size and then scales. The performance baseline
found that Skiko offers it and that it is about 4 times faster (12 MP to a preview: 17 ms instead
of 67 ms; 48 MP: 68 ms instead of 270 ms), so it is in use.

### 6.6 Disk use and previews

Previews have **one fixed quality** (ADR 0006).
- They are square, centre-cropped JPEGs, **240 × 240 pixels**, twice the 120 px photo tile, so
  they stay sharp up to a 200% display scale.
- The JPEG quality is **89**, fixed in the performance baseline as the highest value that keeps the
  generated library's average at or under **19 KB** (10% under REQ-NFR-DISK-01's 21 KB). Known
  limit: generated pictures may compress differently from real photos; they are given photo-like
  texture so preview sizes are representative (7.4).
- The measured average is **18.4 KB** ("within target, little margin": 3% under 19 KB). So the
  previews' own bytes come to about 0.92 GB at 50,000 photos. On disk, `previews.db` is somewhat
  larger, because each preview fills whole SQLite pages: with 4 KB pages, a preview spans about
  five overflow pages and leaves, on average, about half a page unused, so roughly 1.0 GB at 50,000
  (worked out, not measured; HQ-11).

**How the quality is fixed** (in the performance baseline):
1. C-PerfReport renders previews of the generated library's photos (from the manifest, JPEG and
   HEIC in the library's proportion) with C-ThumbMaker's render step, at a range of qualities (for
   example 70 to 90). It stores none of them, and prints the average size for each quality.
2. The highest quality whose average is at most 19 KB becomes C-ThumbMaker's constant. That
   constant is the only place the quality is set. The render step accepts another quality only so
   the harness can try several.
3. The first scan then stores previews at that constant, and the stored average (6.5) is the number
   checked.

The sweep is run with the JPEG decoding route that is in force, because the route changes preview
sizes (scaled decoding gives slightly smaller ones, so it allows a higher quality). So the route is
settled first and the quality confirmed after it; a change of decoding route repeats the sweep.

**Previews exist only for present photos.**
- A missing photo's preview is deleted, and remade if the photo comes back.
- A left-out image never gets one.

So kept data for missing photos adds nothing to the preview budget (REQ-NFR-DISK-01's last
point). The average is reported by `perfReport` on the generated library and checked in the
performance baseline (7.2). How sharp previews look is checked by the owner on the development
machine's screen (7.5).

**Other app data at 50,000 photos:**
- the catalog: about 10 to 30 MB, depending on free pages and the write-ahead log (its compacted
  copy measured 1.5 MB at 10,000 photos with the performance baseline's columns; later columns and
  tables add some);
- its compacted backup: about 10 to 15 MB;
- embeddings: about 100 MB (AI edition, present photos only).

**Growth from remembered missing photos** (REQ-SCAN-32, ADR 0007).
- Each missing photo keeps only its catalog row, about 0.2 to 0.3 KB with indexes and album links
  (from the measured 150 bytes a row, compacted). It appears once in the catalog and once in the
  backup.
- For example, renaming a folder of 10,000 photos inside a tracked folder adds about 2 to 3 MB to
  each. Even a whole 50,000-photo library gone missing adds about 10 to 15 MB to each.
- There is no time limit. The space is freed when the folder stops being tracked, or when
  different files take the locations.
- **Freed space is used again, not given back.** After a folder is stopped `catalog.db` and `previews.db` keep their size; SQLite
  fills the freed pages with the next photos and previews. Nothing compacts them.

### 6.7 The two editions

(ADR 0002, ADR 0004)

- `app-ai`'s `main` passes `EditionFeatures(analyzers = [C-Embedder], search = C-SemanticSearch)`;
  `app-standard`'s passes `EditionFeatures(analyzers = [], search = null)`. Everything else is in
  `app-shared`.
- C-Shell shows the search box only when a `PhotoSearch` is present. The first-scan panel's second
  line follows the same flag.
- The standard edition is built from a module graph without `ai`. C-Licences checks that its
  distribution has no ONNX Runtime or model file (REQ-AI-01).
- There are two Windows installers, each with its own upgrade code. They share app data, and
  C-Instance keeps them from running together.

### 6.8 Visual style: one shared theme

The style guide's values become **one theme** that every screen uses (ADR 0013).

| Token group | Contents | Varies with |
|---|---|---|
| `PhotopherColors` | Every colour role in the style guide, including tints as gradient definitions | Normal / high contrast |
| `PhotopherType` | Every type step: size, fixed line height, weight; the system font and fallbacks; tabular digits | Normal / larger text |
| `PhotopherSizes` | Targets, paddings, icons, tick box, bars, text boxes, search box, photo view widths and switch points, dialogs, progress bar, full window strips and controls | Normal / larger text |
| `PhotopherSpacing` | The spacing steps | Nothing |
| `PhotopherShapes` | Radii, and border widths and styles by role, including greyed-out edges in high contrast | Normal / high contrast |
| `PhotopherElevation` | Shadow levels | High contrast removes them |
| `PhotopherMotion` | Durations and easings, and a `reduced` flag | Fewer animations |

- **Four combinations.** `Theme.of(appearance)` builds them from two palettes and two size sets,
  written once. Each group notes the style guide section its values come from, so a style guide
  update changes values, not structure.
- **One place reads the tokens.** `PhotopherTheme(appearance)` provides them through
  CompositionLocals at the window root.
  - **Only C-Kit reads colours, type and sizes.** Screens compose kit controls and use
    `Theme.spacing`.
  - Controls take a kind and a state, never a colour or size.
  - An appearance change redraws every screen in one frame (REQ-NFR-USE-11).
- **Foundation, not Material.** The kit is built on Compose Foundation (ADR 0013).
- **Larger text** swaps tokens; Compose `fontScale` stays 1. Display scaling applies through
  density.
- **The system font.** `PhotopherType` names the style guide's system font by family (Segoe UI
  Variable, then Segoe UI) and its two weights, with tabular digits through the text style's font
  feature setting. **Unproven until built:** that Compose Desktop's Skia font manager finds Segoe
  UI Variable by family name and gives its Semibold weight from the variable font (otherwise the
  static Segoe UI faces are used), and that the tabular-digits feature takes effect. The kit's
  first text control proves both.
- **The lock's look.** C-Kit reads the lock state from a CompositionLocal set at the window root
  (2.3, "How the lock reaches every control"), so the unavailable look is one rule in the kit, not
  a check in every screen.
- **Enforcement.**
  - A source-scan test fails on colours, font sizes or text styles outside the theme package, and
    on literal sizes outside the theme and kit.
  - A test recomputes the style guide's contrast ratios from the tokens.

### 6.9 Words and languages

- All user-facing text is in C-Strings' resources, with plurals and placeholders.
- Numbers and dates are formatted for the language. Month names, on tiles, in headings and in a photo's
  details, come from Java's own language data, not from resources; C-Grouping is made for the UI
  language because it names the month groups.
- "a" or "an" before a camera's name is chosen by its first letter, with one string for each.
- Country names come from resources keyed by ISO code.
- Friendly names are the user's own text and are never translated. The copies group's fixed name
  comes from the resources.
- Adding a language means adding one resource folder (REQ-NFR-USE-10).
- **The pseudo-language** (7.3, "Wording") is generated from the base strings by a build task
  (accented letters, longer text, bracketed ends) and selected in the UI tests by setting the
  default locale. **Unproven until built:** whether Compose resources pick up a strings folder
  that only the UI tests' source set holds. If they read only the main resources, the
  pseudo-language is generated into them under a language tag no computer uses (such as `en-XA`),
  which ships harmlessly; the LLD decides once it has been tried.
- AI search is in English (REQ-NFR-USE-09).

### 6.10 Offline and files stored only online

- **No network.**
  - No component opens a network connection (REQ-NFR-OFF-01).
  - Single-instance signalling uses files, not loopback TCP (ADR 0016).
  - Fonts are the system's. The model and country data are bundled.
  - A source-scan test fails on `java.net` socket, URL-connection or HTTP client types in
    first-party code, and the owner's release check watches network activity (7.5).
- **The REQ-SCAN-30 safety net is in one place.** C-OnlineOnlyProbe is the only code that knows the
  Windows attribute rule. C-Files consults it:
  - (a) **for every listed file on every walk**, so the scanner treats online-only files as absent
    (not shown, counted or reported);
  - (b) **immediately before every open**, whoever asks, returning `Absent`. Only three components
    open user files through C-Files: C-Scanner (bytes for C-Metadata and C-Classifier), C-Decoder
    (for previews, the photo view, the clipboard and S-12, on behalf of C-ThumbMaker,
    C-PhotoAccess, C-Share and C-Review) and C-Edit (Stretch). C-Metadata and C-Heif work only on
    bytes they are given.

  There is no other way to open a user file.
- **Cloud files and folders that are on the computer** are reparse points with a cloud tag. C-Files
  treats them as ordinary files and directories when their contents are local; only symbolic
  links and junctions are excluded, by reparse tag (2.3).
- **A folder stored only online is never listed or walked** (REQ-SCAN-30), even the folder the
  user picked to track. It is not a group and not a skipped item; it is walked at the first check
  after its contents come back.
- **The Folders line** (M-34, REQ-SCAN-30): the walk records which folders directly hold files
  stored only online, or are themselves stored only online, or directly hold such a folder (3.2).
  C-FoldersUi shows the line for a tracked folder whose covered folders include any. It updates at
  each check, and goes when there are none. Nothing else is shown, counted or opened.
- **A known photo that becomes online-only** is never opened. It becomes **missing** (not
  forgotten):
  - at the next check of its folder; or
  - at once, if the user tries something that needs its file (4.10).

  It keeps its albums and choice. When its contents come back, it is the same photo, because the
  fingerprint is unchanged, or a changed fingerprint matches by identity.
- Apart from the Folders line, nothing in the UX mentions any of this. The copies folder is covered
  the same way.

### 6.11 Safety of originals

- **Read-only by construction**: C-Files has no write, move, rename or delete for tracked folders.
  The only writers of user-visible files are C-Edit's copy writer (copies folder) and its in-place
  writer (Stretch, after D-12). Each is tested separately.
- **The one temporary file** (Stretch, REQ-EDIT-05, REQ-NFR-SAFE-02, 03):
  - While a confirmed "change the original" runs, C-Edit writes the new picture to one hidden file
    in the photo's own folder. It is named so it is not a supported image type (for example
    `.~photopher-<id>.tmp`, with the hidden attribute set).
  - C-Edit then replaces the original with it in one atomic move.
  - The file's exact path is in the edit journal before it is created. It is deleted on
    completion or failure, and at the next start if the app stopped part-way.
  - The scanner ignores it because of its type, so it never appears as a photo or a left-out image
    (UX-27, "the hidden working file").
  - EditSaved then refreshes that photo's row, keeping its identity (REQ-SCAN-31).
- **Allowed places guard**, and no following of links (REQ-SCAN-17).
- **Friendly names** never rename anything on disk (REQ-SCAN-33).
- **Proven by test**: the before-and-after hash test (7.2).

### 6.12 Platforms

Windows 11 is the only platform built and tested. macOS and Linux can't be tested with the
project's equipment (REQ-NFR-PLAT-06, 08, 10 are Stretch). REQ-NFR-PLAT-07 still holds:
- every library in the shared code is documented as supporting Windows, macOS and Linux;
- every platform-specific part sits behind a port in the `platform` module, with a portable stub
  in code.

| Part | Windows | How it could work on macOS and Linux |
|---|---|---|
| C-OnlineOnlyProbe | `GetFileAttributesW` recall and offline bits | macOS: iCloud's `NSURLUbiquitousItemDownloadingStatusKey`. Linux: no common equivalent, so treat files as local. |
| C-Drives (identity, label, drive top) | `GetVolumePathNameW`, `GetVolumeInformationW`: volume serial and label | macOS: the volume UUID and name from `URL` resource values. Linux: the file system UUID and label of the mount (`/dev/disk/by-uuid`, `/dev/disk/by-label`), with mount points from `/proc/mounts`. |
| C-Reachability | Portable code over C-Files and C-Drives | The same. |
| Directory listing (C-Files) | `FindFirstFileExW` / `FindNextFileW` through FFM: attributes, size, times and reparse tag from the listing itself | The portable stub: `Files.newDirectoryStream` with attributes read with `NOFOLLOW_LINKS` (2.3, C-Files) |
| Hidden and system folders | Hidden or system attribute bits from the directory listing's own data | Name starts with "." (REQ-SCAN-29). macOS can also read the hidden flag. |
| Links and junctions (C-Files) | Reparse tag from the listing: `IO_REPARSE_TAG_SYMLINK`, `IO_REPARSE_TAG_MOUNT_POINT` excluded; every other tag, including cloud tags, treated as an ordinary file or directory by its directory attribute; a directory with `RECALL_ON_DATA_ACCESS` never listed | `lstat` with `NOFOLLOW_LINKS`: symbolic links excluded. |
| C-KnownFolders | `SHGetKnownFolderPath` | `~/Pictures`, `~/Desktop`, `~/Downloads`; XDG user dirs on Linux. |
| C-SystemLook | `win.highContrast.on`, text scale, animation setting | macOS `NSWorkspace` accessibility options; GNOME `org.gnome.desktop.a11y.interface` keys. |
| Path keys | Upper-case per UTF-16 unit | Path unchanged (case-sensitive file systems). macOS's default case-insensitive volumes could use the Windows rule. |
| Native libraries (libheif, libde265, sqlite-jdbc, JNA, ONNX Runtime) | Bundled DLLs; libheif and libde265 built on the development machine (7.6) | The same libraries exist as `.dylib` and `.so`. |
| C-FolderPicker | FileKit (IFileOpenDialog) | FileKit (NSOpenPanel, XDG portal). |
| Fonts | Segoe UI Variable / Segoe UI | System font / desktop sans-serif (style guide). |

**Native libraries are never unpacked at runtime.**
- sqlite-jdbc, ONNX Runtime and JNA unpack to `%TEMP%` by default. C-Build bundles their DLLs in
  `natives\` (6.13), and C-Root sets the documented properties to that folder as the first thing
  the edition's `main` does, before any of those libraries loads:
  - `org.sqlite.lib.path` / `org.sqlite.lib.name`;
  - `onnxruntime.native.path`;
  - `jna.boot.library.path`, with `jna.nounpack=true`.

  Setting them in `main` rather than in the launcher's options means the same paths apply when the
  app runs from Gradle, where the launcher is not used (ADR 0016, amended).
- libheif is loaded by FFM from the same folder, **libde265 first**, so Windows finds libheif's
  dependency already loaded without any change to the search path.
- Skiko's library is placed by Compose's packaging (`skiko.library.path`).

### 6.13 Build, packaging and build checks

**Bundled files.** Each edition's bundled files are Compose **app resources**
(`nativeDistributions` `appResourcesRootDir`). Compose copies them into the install folder and,
both in the installed app and when run from Gradle, gives their folder to the app in
`compose.application.resources.dir`, which C-AppDirs reads.

| Folder in the app resources | Standard | AI | Comes from |
|---|---|---|---|
| `natives\` | sqlite-jdbc's DLL, JNA's DLL, libheif, libde265 | the same, plus ONNX Runtime's DLLs | sqlite-jdbc's, JNA's and ONNX Runtime's DLLs taken from their own jars at build time; libheif and libde265 from the local vcpkg cache (7.6) |
| `models\` | — | the CLIP encoders (ADR 0015) | a local cache outside the build folders, pinned by checksum, filled once by the one-off model export (7.6, ADR 0021) |
| licence notice and LGPL licence texts | yes | yes | C-Licences |

- `app-shared`'s build logic supplies the common part; `app-ai` adds its extras. So the standard
  edition's folders are built from a graph with no `ai` module and no ONNX Runtime dependency.
- JNA's DLL (`jnidispatch.dll`, taken from the pinned JNA jar like sqlite-jdbc's) is in `natives\` from the add-a-folder feature, when FileKit brought JNA (6.12, ADR 0011).
- Integration tests that need native code (for example C-Heif's) get the same `natives\` folder
  from C-Build, so tests and the app load the same files.
- The launcher options carry only what can't be set from `main`: the heap limit and
  `--enable-native-access` (ADR 0010).

**Install folders** (ADR 0016). A per-user jpackage installer puts the app in
`%LOCALAPPDATA%\<install folder name>`, and the install folder name defaults to the package name.
For the standard edition that would be `%LOCALAPPDATA%\Photopher\`, the app data folder. So each
edition sets its own **single-level** install folder name, and the package name (which also names
the Start menu entry and the launcher) stays as it is:

| Edition | Package name | Install folder | App data |
|---|---|---|---|
| Standard | `Photopher` | `%LOCALAPPDATA%\Photopher App\` | `%LOCALAPPDATA%\Photopher\` (shared) |
| AI | `Photopher with AI` | `%LOCALAPPDATA%\Photopher with AI\` | `%LOCALAPPDATA%\Photopher\` (shared) |

- Neither install folder is inside the app data folder or contains it, and the two editions'
  install folders are apart.
- The install folder name is set through the Compose DSL's Windows install path
  (`windows { installationPath }`, which is jpackage's install-directory option), in both editions,
  so neither relies on the package-name default. It is one folder name with no path separator:
  jpackage's per-user MSI supports only that without a custom WiX template, and custom WiX
  templates are not used.
- Uninstalling removes only the install folder. App data stays (ADR 0005).
- **To verify on the first installer build:** the actual install path of both editions, that the
  app data folder holds no installed file, and that uninstalling leaves `%LOCALAPPDATA%\Photopher\`
  untouched (7.5, check 10).

**How the build checks attach.** Each check is a Gradle task that root `check` depends on
(7.6), so one command proves them all:

| Check | Looks at | Fails when |
|---|---|---|
| Licences (C-Licences) | Each edition's runtime classpath, plus the curated list of native libraries, model and data files, and any bundled sample or template images | A licence is outside ADR 0003, or a bundled part is missing from the list; the project's own `LICENSE` is not MIT |
| Exact native file set (C-Licences) | Each edition's prepared `natives\` folder against that edition's curated list | Any file is missing or extra |
| Edition contents (C-Licences) | `app-standard`'s runtime classpath and prepared app resources | It holds the `ai` module, ONNX Runtime, or any model file |
| Source rules (C-SourceRules) | Every first-party source folder | A rule in 7.2 is broken |

The edition checks resolve the edition's `runtimeClasspath`. The edition's end-to-end and
`perfReport` source sets are not on it (2.1), so neither the timing harness nor the tools can reach a shipped build.

The checks read the **prepared** files Compose packages (the distributable's inputs), not the
`.msi`, so `check` does not build installers. The installers are built by their own task (7.6),
from the same prepared files.

---

## 7. Test strategy

### 7.1 Levels at a glance

| Level | What it proves | Where | Runs |
|---|---|---|---|
| Unit | Logic in every class with logic (CLAUDE.md) | `src/test` of each module | Gradle `check` |
| Integration | Real SQLite, real files in temp folders, real decoders and native libraries, real settings and backup files | `src/integrationTest` of `services`, `data`, `media`, `platform`, `ai` | Gradle `check` |
| UI | Screens and flows against fake services: wording, states, keyboard, lock gating, layout fit at 1024 × 640 | `src/uiTest` of `ui` | Gradle `check` |
| End to end | The wired app on a temp library: first run to browsing in both editions; the startup check after files change while closed; Look for new photos after files change; repair after a damaged catalog | `app-standard`, `app-ai` | Gradle `check` |
| Build checks | Licences, exact native file set, edition contents | Gradle tasks | Gradle `check` |
| Installers | Both editions' `.msi` build | Compose packaging tasks | When an installer is wanted |
| Look of the screens | **Not checked by a test.** `:ui:screenSheets` draws the layout-fit states by name, each as one picture of the four appearance combinations at 1024 × 640, for a person or agent to look at. Nothing is compared | `src/uiTest` of `ui` | On demand |
| Performance | **Not automated** (requirements section 3.1). `perfReport` prints timings on the generated library for the owner (6.5). The generator and the harness have ordinary unit tests, which run in `check` | `tools:perf-dataset` (generator), `tools:perf-report` (harness), run through each edition's `perfReport` entry | On demand |
| Manual | Owner's release checks (7.5) | Checklist | Before each release |

Everything runs on the development machine, on Windows 11 only (7.6).

**Hardest end-to-end case first.** A feature that changes which folders are tracked, or how
tracked folders sit inside one another, writes its hardest end-to-end case before the code it
tests: for adding a folder, a folder added *around* tracked folders, with the hash survey. Design
gaps in walking and grouping show up there, and they are cheaper to fix before the rest is built.

### 7.2 Unit and integration tests by area

| Area | Unit (fakes, virtual time) | Integration (real parts) |
|---|---|---|
| C-Classifier | Each rule, with facts tables | Expected verdicts on the fixture corpus, read through C-Metadata and, where needed, the look at the pixels: those that must pass, and those in doubt, whose verdicts are written down so a change of rule shows |
| C-Instance | With the lock held (a temp app data folder), a second start touches `wake`, hands the foreground right over first, and opens nothing else; the running one emits one activation request within about a second of `wake` changing (virtual time), also during a lock, and none while it does not change; a lock file that can't be made gives Unavailable; the window rule keeps a maximised window maximised when it is shown again | Two real processes: the second finds the lock held while the first runs, and takes it once the first has ended |
| C-IdentityRule | Same date and camera gives Same; changed date, make or model gives Different; make or model unrecorded on both sides counts as a match; no date before, now or both gives Different | — (pure) |
| C-NameRules | End spaces dropped; empty and spaces-only; 40 characters; taken, ignoring case and end spaces; a folder's own current name is not "taken"; the copies group's name is reserved; album rules | — (pure) |
| C-Grouping | Ordering, including the name order (capitals, accents and digit runs by value); date, camera and country levels; the list of all photos and where its month headings go; loose photos; the hide rule; chain combining, including a top-level chain and a chain splitting; friendly names at the top level and in the first breadcrumb part only; nested tracked folders under real names; **a tracked folder inside a hidden or system folder of another is its own top-level group under its friendly name**; the copies folder; **left-out images never change folder groups**; counts include unavailable photos and exclude missing ones; collages; `nearestExisting`; sequences | — (pure) |
| C-Scanner | The pipeline (list below the table); identity and missing (list below the table); other cases (list below the table) | Temp trees (list below the table); the pipeline over a temp tree of media fixtures with real stores and decoders |
| C-Reachability | Reachable and Unreachable from a fake `DriveInfo` (folder gone, or another identity at the place); **a different drive under the same letter is unreachable and nothing on it is read**; back on its own drive sends one ReachableAgain; several at once merge; a change found by a job's probe sends nothing; polling interval in virtual time | Real temp folder deleted and recreated (stands in for unplugging); the real C-Drives reads the identity of the temp folder's drive |
| C-GoneFile | Gone file in a reachable folder is marked missing, with no lock and no other file read; one stored only online or now a link too, never opened; unreachable folder, also only the outer or inner of two and one that goes during the check, gives FolderUnreachable and changes nothing; locked, denied and damaged files stay; a full disk changes nothing | With real SQLite: the photo leaves the snapshot and its preview is deleted. **With the real scanner, work queue, library and the window's state holders: one explanation each, with the photo found gone before, during and after a look, at both sides of the scan's write, and at a spread of moments** |
| C-WorkQueue | One job at a time; ReachableAgain merging; lock state timing (virtual time); `JobStopped` outcome on disk full or exception, and the lock ends in both cases; cancellation emits nothing; the lock lasts until the library has caught up, also after a stopped job; the M-31 summary | With C-Scanner and real SQLite; **with C-Library held back past the scan's end, the outcome still has every change** |
| C-Files, C-OnlineOnlyProbe, C-Drives | The entry rule from raw listing data: every reparse-tag case, the hidden and system bits, the file-time conversion; allowed-places guard; probe consulted before every read; decision from attribute bits; link versus file decided by reparse tag | Windows lister on a temp folder: each entry's size, modified time and hidden and system flags, the same as `attributes(path)` gives, and a long path (over 260 characters) listed; the portable stub on a temp folder (it runs on Windows too, without junction cases); attributes of a real file; **a reparse-point file that is not a link (made with a test reparse tag, standing in for a cloud file kept locally) is listed as a `File`, and a non-link reparse-point directory (test tag) is listed as a `Directory`, while a symbolic link and a junction are listed as `Link` and not followed**. Windows refuses to read a file with a test tag and to list a folder with one (there is no filter driver for the tag), so real tests prove the **kind** C-Files gives, and what the scanner then does with an ordinary file or directory is proven with the fake `FileSystemPort`; reading a real cloud file kept locally is the owner's check (7.5, check 4). How links are made on the development machine, or skipped with a stated reason where they can't be, is settled in the LLD; the entry rule's unit tests cover every case either way; a directory the fake probe marks as stored only online is never listed, sets the online-only flag, and is not a skipped item, including when it is the tracked folder itself; attribute reads never open the file (a recording fake); every open goes through the guard; the guard refuses a read or listing outside the fake `AllowedPlaces` before opening anything, gives `Absent` for a link or an online-only file at read time, and leaves `attributes` unguarded; the drive top and label of the system drive; the known folders of the development machine come back as real, existing places |
| C-Library | Applying each kind of change set and reachability state, with no catalog read; missing photos never in the snapshot; left-out count; a tracked folder's online-only flag derived from its covered folders, nested folders included; publication throttling, and one more publication when a lock ends; up to date on request: waiting changes published, nothing changed, what went by its cause, and an error once it no longer follows | Load from a real catalog with missing rows; a scan's change sets give the same snapshot as loading the catalog afterwards |
| C-Welcome | Completing with chosen suggestions writes the folders and the flag in one transaction and then sends FirstScan; **Not now** writes the flag only; a full disk changes nothing and sends nothing; nothing written means Welcome shows again | With real SQLite: after a restart, Welcome is skipped and the tracked folders are there |
| C-PhotoAccess, C-Share, C-Clipboard | Loading decodes the file as it is now with the orientation read from it; a file that is not there or stored only online gives NotThere and marks nothing, every other read or decode problem gives Damaged (until the unreachable feature); prefetching keeps at most three pictures, drops pictures that are no longer neighbours, waits for a running prefetch instead of decoding twice, and decodes again when the file's size or modified time changed; facts from the catalog row; the copy asks for at most 24 megapixels, reports Damaged without touching the clipboard, and passes a busy clipboard on; the clipboard picture is opaque and upright, with a busy clipboard tried again a few times | With real decoders and temp files: every orientation fixture and the rotated HEIC load upright; a file changed after the scan loads as it is now; a truncated file gives Damaged and a deleted one NotThere; a copy of a large picture is scaled to at most 24 megapixels |
| C-ThumbCache | LRU bounded by bytes; loads off the UI thread; a photo with no preview yet is asked for again when `stored` names it, and never otherwise; a preview already drawn is replaced when `stored` names its photo again, and the old one is not served from memory afterwards; loads for cells that leave the view are cancelled | — |
| C-Tracking | Add checks, including the drive top with and without a label, already tracked, inside a tracked folder, and the same place on another drive (`SamePlaceOnOtherDrive` carries the existing folder and its drive's stored label, and the folder is added as a separate one); the drive label is stored on add and refreshed when the drive is seen; **`reached_by_outer` is set on add**: false for a folder added inside a hidden or system folder of a tracked folder, true otherwise, and set for existing inner folders when an outer folder is added; rename with no lock; **suggestions**: Pictures, Desktop and Downloads in that order, a missing one left out, one redirected into OneDrive kept with its real place, a sync root itself never suggested, names filled in and unique; **allowed places** updated after the commit and before any job is sent, and removed only after a stop commits; **stopping**: which photos go, which stay and which flags change, for each folder of two and three inside each other, reached or not; the impact counts a photo in several albums once, and the choices come from the catalog, present images only; no file or folder is looked at; folder picked during a lock held until it ends | **Stopping tracking forgets everything**: albums, choices and missing rows go, and adding the folder again gives new photos with no albums and fresh judgements; a nested tracked folder keeps everything when its outer folder is stopped |
| C-Prefs, C-SettingsFile | An update is saved before it shows; a full disk or an unexpected error changes nothing; an update that changes nothing isn't written; updates run in order | A round trip through the real file; missing gives the defaults; a file that can't be read or understood is Damaged, and the next save replaces it; a save that can't replace the file leaves it as it was, with no temporary file left |
| C-Albums, C-Review | Rules; undo; disk full gives no change and the right result; S-12 marks take effect at once and undo restores each image's earlier choice; a photo taken out in the photo view waits in S-12; a preview is made for an image that becomes a photo and none is left for one that stopped being one meanwhile; "None of these are photos" marks only that folder's waiting images in one write and one change set, and its undo restores exactly those | Real catalog cascades; after any mix of marks and undos, and after taking out, putting back, renaming and deleting, the snapshot from change sets equals a fresh load; choices follow the identity rule for each of the three choices at a later check. **Albums:** over real files and the wired scan, a photo in two albums leaves and rejoins both for a mark and its Undo, **It's a photo**, a deletion and a restore, and an edit; one replaced or moved is in none; after each the snapshot from change sets equals a fresh load |
| C-Appearance | Every combination of user choice, computer setting and "no such setting", while running | — |
| C-Failures | Classification of exceptions and SQLite codes; routing to M-25, M-26, M-27, D-15, M-28 and M-29; one M-25 at a time; **no M-28 or M-29 after the catalog started afresh, and nothing after a silent settings reset** | — |
| C-WelcomeUi | M-33 shows while the started-again flag is set; it shows again after closing the window on S-01; completing Welcome clears it | — |
| C-Repair, C-Backup, C-SessionMarker | Outcomes per part: catalog clean, restored or started afresh; settings clean, restored or reset; **settings-only damage keeps a healthy catalog**; **`repair.requested` with a catalog that passes `integrity_check` keeps it**; catalog afresh keeps healthy settings | Real files (list below the table) |
| C-CatalogDb | — | From the first release, every migration from every earlier released schema (3.6); before it, a file with another development generation is replaced by an empty one with a new catalog identity; cascades; location uniqueness with non-ASCII case pairs; tracked folder name uniqueness; `SQLITE_FULL` simulated with a size-limited database; a batch write gives each row's photo ID in order and, on a full disk, changes nothing; the stored fingerprints of a folder; `quickCheck()` and `compactCopy(to)` on a real file |
| C-ThumbStore, C-EmbeddingDb | Follow change sets: delete on removed, missing, replaced or no longer a photo (C-ThumbStore's follower runs against real SQLite, so its test is an integration test); C-ThumbStore's `stored` names exactly the photos of each committed transaction, after the commit | Real files; a store filled for another catalog identity, or with another development generation, opens empty (3.6) |
| C-Metadata, C-Decoder, C-Heif, C-ThumbMaker | Orientation and crop maths | Every fixture; all 8 EXIF orientations; HEIC rotation applied once; damaged gives Damaged; C-Heif decodes from bytes; C-PhotoAccess decodes a changed file as it is now; with scaled JPEG decoding in use, every orientation fixture still comes out upright with a short side at least the target; the render step gives a 240 × 240 JPEG from an already-decoded picture |
| C-PerfData | The same seed and count give the same names, folders, details and modified times; each file depends only on its index, so one can be made again alone; refusals (a target inside the repository or containing it, a folder holding anything else, a folder that can't be listed, not enough free space for the worked-out size); reuse, and restoring after a mutation; each kind of mutation, and a restored file has its old fingerprint; the mix and tree shape of 7.4 within tolerance | Generated JPEGs' Exif (date, make, model, orientation, GPS) read back with C-Metadata; a patched HEIC copy reads back its date, make and model (and no date for an undated copy) with C-Metadata, and decodes with C-Decoder |
| C-PerfReport | The photo filter's counts against the manifest; the words for each margin; scaling from 10,000 to 50,000; choosing the highest quality whose average is at most 19 KB; the run-conditions header, including a run that is not limited to 2 cores | — (it is the performance run itself) |
| Disk budget (REQ-NFR-DISK-01) | — | Not an automated test: `perfReport` gives the average preview bytes per photo on the generated library at the fixed size and quality (at most 19 KB), checked in the performance baseline. Size and quality are constants, so it is re-measured only when they change. |
| C-Country | Containment, closest at sea, borders | Bundled data loads |
| AI components | Ranking and threshold with fake embeddings; tokenizer reference lists; orphan pruning | The cat fixture is found by "cat"; a returning missing photo is found again after the check |
| Safety of originals | — | Hash before and after a full scenario: content, name, place and modified time unchanged, and no file added (REQ-NFR-SAFE-01, 02, REQ-NFR-DISK-02). The scenario grows with the features: the first scan, then opening and copying every photo found (with a recording fake clipboard), then startup checks after files are added, changed in place, replaced, deleted, put back and moved, then adding folders inside a tracked folder, around tracked folders and inside a hidden folder of one, and opening Images left out and showing every image, then every kind of mark and its Undo, then opening, copying and showing photos and images whose files have gone, and checking after they are put back |
| Theme | Contrast ratios recomputed from tokens; all four combinations complete | — |
| Source rules (C-SourceRules) | Fails on: colours, font sizes or text styles outside the theme; literal sizes outside the theme and kit; `java.net` networking; requirement, UX or feature IDs in code or test names; file opening outside C-Files (scope below the table); the first version of Compose's UI test runner, which lets window code run on background threads (use the one in `v2`). "First-party" means the project's own source folders, including tests and build logic, but not jextract's generated bindings | — |

**The file-opening rule** (from the performance baseline). It keeps C-Files the only way to the
user's files (6.10, 6.11).
- **Scope.** The main source sets of the shipped modules (`core`, `services`, `data`, `media`,
  `platform`, `ui`, `ai`, `app-*`). These are outside it:
  - tests;
  - `tools` (including `tools:perf-report`, `tools:perf-dataset` and the editions' `perfReport`
    source sets);
  - `build-logic`;
  - the fixture maker.

  They never meet user files (tests use temp folders), and they must make files. They are still
  scanned by every other source rule (IDs, networking).
- **No source set is skipped silently.** The rules' coverage names every source set, and says
  which rules apply to it. A source set that isn't named fails the rules' own test, so a new one
  can't slip through unscanned.
- **What it fails on.** Any API that opens, reads, lists or walks a file or folder by path. That
  covers the JDK's `Files` read, channel, stream, list and walk calls, `FileInputStream`,
  `FileReader`, `RandomAccessFile`, `FileChannel.open`, `File.list` and `File.listFiles`, and
  library calls that take a file path (for example Skia's `Data.makeFromFileName`). It also covers
  Windows `CreateFileW` and `FindFirstFile*` bindings. The exact list is in the LLD and the rule's
  own matcher tests.
- **Where it is allowed.** In C-Files' package, and in a short named list of owners of the app's own
  files, each with its reason in the rule:
  - the `data` stores and the settings, backup and session marker files;
  - C-AppDirs;
  - C-Instance;
  - C-Logging's set-up;
  - C-ClipModel's model file;
  - the native library loaders.

  A new entry in that list is a design decision for the LLD, never a quiet exception.
- **Limit.** Like the networking rule, it matches text. It can't see a call made through an alias.
  The safety-of-originals hash test and review cover what it misses.

**C-Scanner unit tests: the pipeline** (fakes, test dispatchers):
- new files go through every stage, and each file is read once;
- files whose fingerprint is unchanged and whose preview is there are never read (the recording
  fake); a file with an unchanged fingerprint but no preview, or a preview made for another
  fingerprint, is read once and gets a preview for its current fingerprint;
- a changed file is read once and its row updated in place (until the identity rule arrives);
- a `Link` entry is never entered or read;
- when processors are slow, readers wait: file bytes held never exceed the bound in 5;
- one batch writes its catalog rows first, then the previews under the IDs those rows got;
- a part batch is written after the time limit;
- a damaged or unreadable file gives a per-file result, and the scan goes on;
- the analyzers get the same decoded picture as the preview, and with no analyzers there is no
  analyzer stage;
- cancelling keeps the batches already committed, and a second run finishes the rest. This is
  tested at each cut point, driven by the fake stores: before a batch's catalog transaction,
  between the catalog and preview transactions, and after both. After the second run, every file
  has exactly one row and one preview, and no file whose row and preview were both committed is
  read again.
- the changed-file variant of that test: start from a file whose catalog row and preview are from
  an earlier run, change the file, and cut between the catalog and preview transactions. After the
  second run, its preview is the new one, made for the new fingerprint.

**C-Scanner unit tests: identity and missing** (ADR 0007):
- **a replaced file is forgotten**: a new ID, and the old albums and choice are gone;
- **a file restored unchanged (Recycle Bin) returns to its albums**;
- **an edited file whose date and camera match keeps its ID and albums**;
- **an undated changed file becomes a new photo**;
- an unchanged undated file stays the same photo;
- a moved file is a new photo, and the old one is missing;
- a file that became online-only is missing, never opened, and comes back as the same photo;
- missing photos have no preview;
- a changed left-out image with no user choice is judged again; one with a choice keeps it if it
  matches.

**C-Scanner unit tests: other cases:**
- overlapping tracked folders give one row;
- **a folder stored only online is never listed**, its known rows become missing, and they return as
  the same photos when it is local again;
- **a tracked folder inside a hidden folder of another**: the outer walk never marks its rows
  missing, so two checks in a row leave them present; its own walk marks them missing when they
  go;
- the covered rule stops at folder boundaries (`C:\PICS` does not cover `C:\PICSOLD`);
- a read that returns `Absent` makes the row missing, not a skipped item;
- the online-only flag is set for the folder that holds such a file, and cleared when none remain;
- an unreachable tracked folder is untouched;
- **a tracked folder that disappears mid-scan has nothing marked missing**;
- hidden and system folders below the root are skipped; the picked root is scanned even if hidden;
- a damaged file becomes a skipped item;
- the analyzer runs only for photos;
- the scan resumes after cancellation.

**C-Scanner unit tests: the first-run feature's rules** (with a recording fake `FileSystemPort`, a
fake probe and fake `AllowedPlaces`):
- every row is written as a photo; folder rows come with their parent links up to the tracked
  folder;
- a damaged file and a folder that can't be listed become skipped items, replaced as one list when
  the tracked folder's walk finishes and left as they were when it stops part-way;
- a read that fails for another reason re-probes the tracked folder, and a folder gone mid-scan
  records nothing;
- a tracked folder the probe finds unreachable is not walked, writes nothing, is no skipped item,
  and is named in the `ScanResult`; the job still finishes;
- no scan of tracked folders meets a `Refused`; a forced one becomes a skipped item and the walk
  goes on;
- the lock's progress: `aboutTotal` only grows, and `done` never passes it;
- each catalog transaction emits its change set.

**C-Scanner unit tests: the startup check's rules** (fakes, as above; the identity and missing lists
above are part of it):
- the scope is every tracked folder, less one that another's walk reaches;
- a known file that is damaged or can't be read now, and every known file under a folder that can't
  be listed, keeps its row present and unchanged and is a skipped item (the folder as one item);
  once readable it is judged as changed or unchanged;
- a missing row whose file is back with the same fingerprint is read once and is present again with
  its ID; one whose file is back changed is judged;
- a recording `FileSystemPort` sees no unchanged file opened and each changed file opened once;
- the cut-point tests above, run as a first scan closed part-way and then a startup check;
- change sets: made missing, returned and replaced, each with what C-Library needs.

**C-Scanner integration temp trees:**
- subfolders and nested tracked folders;
- a folder without read permission (ACL);
- a hidden folder and a system folder;
- a symbolic link and a junction (not followed), and a non-link reparse-point file made with a
  test tag (taken as a file and sent to be read; Windows refuses the read, so with its tracked
  folder still there it becomes a skipped item, and every other photo is found);
- a tracked folder inside a hidden folder of another tracked folder;
- damaged and mislabelled files;
- mixed extension case;
- a file replaced by another between two checks;
- a file deleted and put back.

The full scenario for the safety-of-originals test covers: scan, Look for new photos, browse,
albums, clipboard, rename and stop tracking, marks, tagging and repair. Renaming is covered: after new names for a folder, one inside
it and one inside its hidden folder, every file is as it was, and so are photos, albums and choices, also after a restart.
Stopping is covered, with albums and choices: each of two and of three folders inside each other, one inside a hidden folder, one gone from the computer, and
adding again; each time no file is read, the next start's check changes nothing, and its library equals the one before it.

**C-Repair, C-Backup and C-SessionMarker integration tests, with real files:**
- a backup is taken at a clean start;
- a corrupted `catalog.db` (bytes overwritten) is restored, and startup continues;
- a damaged `settings.json` is restored; with no settings backup it is reset to defaults and the
  catalog is untouched;
- a damaged catalog with a damaged backup starts afresh with the started-again flag set, and the
  existing settings are kept;
- a backup interrupted mid-write leaves the previous one usable;
- stale previews are pruned by photo ID, location key and fingerprint;
- `session.open` left behind gives StoppedUnexpectedly.

### 7.3 UI tests

Compose Multiplatform UI testing (`runComposeUiTest`) on JUnit 5, with fake services. End to end, the choice about D-14
lasts over a restart, both ways.

- **Flows**:
  - the main paths and UI variations of each UX flow;
  - Escape order and the mouse back button (ux.md 4.2 rule 9);
  - selection and its undo;
  - message stacking order, including M-25 to M-29, M-31 and M-32, and holding notices back in
    full window mode (3.5);
  - Up versus Back;
  - full window mode: the photo's place and size in the window, stepping in each kind of set, quick steps, the edge
    controls and their 300 ms in virtual time, M-23's three wordings and what removes it, every way of closing D-14
    and of leaving, and the same scroll position after Back;
  - the back button in every dialog, over its name box and beside it, on Welcome, while selecting and during a lock;
  - Settings: the three states of the explanation, a full disk, a lock, and Undo of a selection pressed there;
  - browsing by folder: into tiles and chains, path parts, Up, Escape and the mouse back button,
    the scroll position kept per level, hover text, and previews filling in while a folder of
    several thousand photos is scrolled, with the loads of cells scrolled away cancelled (a fake
    preview store counts loads started and cancelled);
  - the photo view: opening a photo tile, the details, "photo N of M", Previous, Next and the
    arrows (greyed out and doing nothing at the ends), Back, Escape and the mouse's back button to
    the same level and scroll position, "Loading…", a damaged photo (M-10, M-24, Ctrl+C with M-11),
    Copy and Ctrl+C with M-01, one action message at a time that survives moving between views,
    and the narrow layout keeping its scroll position across Previous and Next.
- **Show by**: each choice from the top level, inside a group and on the empty states; both new
  groupings down to their photos, with every heading and reason; **Up** and the path's parts by date
  and by camera, Escape and the back button by date; by date, the same scroll position after going up
  from a year and after going back from a loose photo; in a month, a model and each loose set, the
  arrow keys, **Next** and **Previous** stepping to both ends and no further; **Show them** switching
  to Folder; a failed save changing nothing; greyed out during the startup check's and an added
  folder's lock while the years on screen fill in. End to end, each choice is there at the next
  start, under the startup check's lock.
- **All photos in one list**: the headings and the order; stepping across a month's end and into the undated photos, in the
  photo view and full window mode; the same scroll position after Back and after every other place, deep in the list; new photos while at the top
  and further down, also hundreds at once; selecting. **The scroll bar**, with 10,000 photos: dragged from end to end and back in small and large
  steps, on uneven months and on 600 months of one photo, at the usual and the smallest window: the pointer stays on the bar and both
  ends are reached. Also while photos arrive, and at 125, 150 and 200 % display scaling. The position sums equal the laid-out grid for
  every heading and photo in view, in all four appearances, with the reason wrapped, after a resize and while selecting.
- **Folder naming**: D-16, D-17 and D-07 with M-30's reasons; a drive with and without a label.
  Renaming updates the Folders row, the top-level tile and the breadcrumb at once.
- **Folders**: the rows' order, places and counts, a folder inside another and one inside a hidden folder; the empty state;
  adding from both, with the new row and its rising count during the lock, and **Show them**; D-17 with each reason, its own
  name in other capitals, Cancel, Escape and the back button; double-clicks on **Change name** and on both buttons of D-17 at many
  window heights, some with a row's button under **Change name**; the tile, path, **Up** and a chain after a new name, and the
  details with the real one; a full disk; a lock; greyed out while selecting; Undo of a selection pressed there.
- **Stopping to use a folder**: every variant of D-08's words; Cancel, Escape, the back button and Enter; what is gone afterwards in the
  rows, tiles, albums and S-12; the place in My photos; no folder left; M-16 in place of a message with Undo, and which M-19 notices go;
  double-clicks as for D-17; the focus when the row goes; a press while D-08 is being worked out; a full disk; a lock.
- **Looking for new photos**: the button on every screen, greyed out without folders and while selecting; the panel over every screen; every form of M-31,
  one at a time; every moment of a flow with a dialog, and no such flow once a look is accepted; the open photo changed, gone, and gone from an album; the
  scroll position; keys at once after the lock; S-12's marked, new and gone rows; M-06, M-18 and M-31 together.
- **S-12**: the way in and its count, also during a lock; the list, singular and empty; **Show** in both
  layouts (the wide one at the narrowest width that shows it), the picture staying in view while the
  list scrolls, a damaged image; back to the same group and scroll position; Escape and the back
  button doing nothing; **Check them** from M-19 and the empty state. With marking: marks and Undo on the row; "None of these are photos" per
  folder, with its Undo; the list read again while marked rows are on screen; a double-click; greyed out during a lock and while selecting.
- **Albums**: making one from the side bar and from D-01 (with its photo), every reason in D-02; D-01's list, counts
  and greyed-out rows; M-02 and its Undo, also after moving elsewhere and when it takes the open photo out of the
  album on screen; the album screen full and empty; stepping, Back and the scroll position; My photos' place kept;
  M-35's sentence about albums; everything greyed out during a lock; **Show them** from an album.
- **Tidying albums**: taking out the first, a middle, the last and the only photo, M-03 and its Undo on the photo moved to
  and from elsewhere; D-03 with each reason and a change of capitals; D-04 with several photos, one and none, its focus on
  **Cancel** and what Enter does; My photos' place after a deletion; double-clicks on every button, none of which may open
  a tile behind a dialog; a full disk; a lock.
- **Selecting**: ticks across a folder, a month and an album; quick ticks, double-clicks on a photo, a tile, **Select** and **Stop
  selecting**; what is greyed out or hidden, in the empty states too; Escape and the back button; the scroll position kept on
  starting and stopping; adding, with some there already, to a new album, cancelled, with a full disk, and its Undo; how many are
  selected in each group, at each level and Show by, with the tile's height unchanged; a tick draws only the photo's tile again,
  and only the tiles of its groups.
- **Not a photo in the photo view**: what is shown next in a folder, a month, a model and a loose set, and after the
  only photo; M-35 and its Undo, across moving around, a lock and a mark of the same image in S-12; a
  double-click taking out one photo; a full disk changing nothing.
- **Gone file** (UX-33): from a tile, the photo view, full window mode, Copy and (later) Edit, the user returns to
  the set the photo was opened from, at the same scroll position, with M-32 (and M-18 when the group empties); three in a row leave one
  M-32; a double-click opens nothing else; keys work at once. In S-12, in both layouts, the row goes and the words stay until another image is shown.
  End to end, with real files: originals unchanged, and photos back after a look or a restart when their files are.
- **Scan lock gating** (C-InputGate):
  - every control, shortcut, long-click and the mouse back button does nothing;
  - dialogs freeze and keep their content;
  - D-15 can open over a lock and over full window mode, and its only button works;
  - after the lock, C-AfterChange's outcomes apply.
- **Layout fit** (REQ-NFR-USE-07, 12): every screen and dialog at 1024 × 640 (the test's content
  size fixed at that size with a density of 1; **unproven until built:** which `ui-test` entry point
  fixes the size and density while staying JUnit-independent, ADR 0018), in normal and larger
  text, normal and high contrast:
  - required controls are displayed and inside the window;
  - no text is clipped;
  - the photo view's button row is in view. The normal photo view layout can't appear at 1024 wide
    (the switch rule gives the narrow one below 1280, or 1464 with larger text), so it is checked
    at the narrowest width that shows it, 640 tall.
- **Wording**: a pseudo-language run checks that every visible string is translated and still fits.
- **Appearance switching**: a fake computer setting change recomposes in one frame, during a lock
  too.

### 7.4 Fixtures and test data

Fixtures hold only data the app can produce. For example, a folder's name in Photopher is at most
40 letters (C-NameRules), so layout-fit fixtures test long names at that limit, and the long
place is the folder path, which has no limit.

| Set | Contents | Where |
|---|---|---|
| Format fixtures | One of each format with known details; upper and lower case extensions; a PNG named `.jpg` | `media/src/test/resources` |
| Orientation fixtures | JPEG with each EXIF orientation; HEIC with rotation in the container | same |
| Classifier fixtures | Three folders: `camera` (camera details, so always photos), `clear` (icons, interface graphics, marked screenshots) and `doubt` (messaging-app photos, scans, edited pictures, unmarked screenshots). All drawn by the fixture maker | `media` test resources |
| Identity fixtures | A photo and the same photo re-saved rotated (same date and camera); the same photo with a changed date; with a changed model; an undated PNG and an edited copy of it | `media`, `services` test resources |
| Problem fixtures | Truncated JPEG, zero-byte file, random bytes with an image extension, broken HEIC | `media` test resources |
| Details fixtures | GPS in several countries and at sea; make without model; no date; equal date-times | `media` test resources |
| AI fixtures | A cat, a dog, a beach, a birthday cake; tokenizer reference lists | `ai` test resources |
| Folder trees | Built in code in `@TempDir`: nested roots, chains, left-out-only folders, permission-denied, hidden and system folders, links, files replaced and restored | test code |
| Drives | A fake `DriveInfo` with any identity and label per place | test code |
| Damaged app data | Built in code: a catalog with overwritten pages, a truncated settings file, an interrupted backup | test code |
| **Generated large library** (C-PerfData) | Built by `generatePerfLibrary --count n --target <dir> --seed s` (10,000 for the performance baseline, 50,000 later; details below the table) | Generator code and its one HEIC template in `tools/perf-dataset`; the library itself only under `<dir>` |

The generated large library:
- **Generated on demand, never committed.** Every file in it (JPEG, PNG and HEIC alike) is made
  when a performance run needs it, under a target folder outside the repository. Only the
  generator code and its single template file are committed.
- **Folder tree:** realistic, with years, events, phone backups, chains, a few huge folders and
  some hidden folders.
- **Mix:** about 85% JPEG at 12 MP with varied EXIF (20 years of dates, 15 makes and models, GPS
  for 60%, all orientations); 8% HEIC; 5% non-photos (icons, screenshots, PNG); 1% undated; 0.1%
  damaged.
- **JPEG and PNG pictures:** synthetic, each unique, and they decode at real cost. They don't
  need to look real, but they get photo-like texture (gradients, shapes and noise at several
  scales, since fine noise alone averages away at 240 px) so that file and preview sizes are
  representative. Known limit, accepted by the owner: they may still compress differently from
  real photos, which affects the disk budget figure (6.6).
- **HEIC pictures, without an encoder.** The generator copies one committed HEIC template and
  patches each copy's Exif in place, at the same length, so no offset in the file moves:
  - the DateTimeOriginal digits;
  - make and model, chosen from variants padded to the template's own string lengths.

  Each copy is then unique in content, in its identity fingerprint (ADR 0007), and in date and
  camera (the copies share one file size, which is harmless: the staleness fingerprint only
  compares a file with its own row), and decodes at real cost. All copies show the same pixels,
  which is fine for timing: libheif keeps no cache across files. An undated copy has its date
  digits overwritten with spaces, which C-Metadata reads as no date. Make and model variants are
  padded with NULs, which C-Metadata trims. Conditions on the template and the patcher:
  - The Exif is an item of the HEIC's `meta` box, located through `iinf` and `iloc` (usually in
    `mdat`, possibly in `idat`, possibly in more than one extent); its payload starts with a
    4-byte offset to the TIFF header. The generator finds it with a small box reader of its own
    and writes only inside that item. No library is needed.
  - The template must already contain DateTimeOriginal, Make and Model in its Exif, at lengths
    the variants fit, and no XMP date that C-Metadata would read instead.
  - It must be a full-size phone photo (about 12 MP, tiled as phones write it), or the decode
    cost is not real. Whether it carries an embedded thumbnail decides which preview path is
    timed (6.5), so it should match what phones write.
  - The box reader works on the real template, and every patched field reads back through
    C-Metadata: the generator's tests check both (7.2), and the performance baseline scanned the
    patched copies.

  **Where the template comes from.** The fixture maker makes it with the development-only HEVC
  encoder (ADR 0021). It has the generator's photo-like texture: the texture code is written once
  and shared, not copied, and the LLD decides where it lives. The template has about 12 MP, long
  Make and Model fields, a DateTimeOriginal, no DateTimeDigitized and no XMP. It carries an
  embedded thumbnail whose short side is at least 240 px, as phones write. It is committed once in
  `tools/perf-dataset`, with its source recorded beside it (below). It is tiled as a grid, as
  phones write it, if the pinned libheif's encoder interface can write a grid image (**unproven
  until built**). Otherwise it is one coded image, and the report says so. Only the photo-open
  timing depends on this, because previews come from the thumbnail.

  The performance baseline confirmed that the template's embedded thumbnail is large enough (all
  500 sampled HEIC previews took the thumbnail route) and that its Exif reads back through
  C-Metadata.

  The fixture maker checks a remade template the same way, with C-Metadata and the shipped
  decoder, before it is committed.
- **Size:** about 2.5 MB per 12 MP picture with this texture: the 10,000-file library (the minimum,
  `--count 10000`) measured about 25 GB with its run folders, so about 125 GB at 50,000. The
  generator works the size out from its plan before writing anything, and the harness prints it.
- **Changes:** a `--mutate` option changes, deletes, replaces and restores a given share of files,
  for timing Look for new photos:
  - a **changed** file keeps its date and camera, with new bytes (same photo, ADR 0007);
  - a **replaced** file gets a different date (a different photo);
  - **deleted** files go;
  - **restored** files are ones deleted in an earlier round, put back exactly as they were, with
    the same fingerprint (the Recycle Bin case).

  HEIC copies are changed by patching their Exif again, never by re-encoding. Each round is decided
  by the seed and the round number, and the marker records the rounds.
- **Not used by automated tests**; it is made on demand for the performance baseline and the
  owner's checks. HEIC test fixtures (above) are separate and unaffected.

**Life cycle of the generated library.**
- **What is in the target folder.** A target `<dir>` holds only:
  - `library\`, the folder that is scanned;
  - a marker file, with the generator version, seed, count, mutation rounds and whether generation
    finished;
  - a manifest listing every file: its path, kind (photo, non-photo or damaged), format, and the
    details it records;
  - `runs\`, where each timing run gets its own app data and report.

  The owner deletes the whole folder when finished. Every run ends by saying how big it is and that
  it is the owner's to delete; nothing deletes it automatically.
- **Every file depends only on (generator version, seed, index).** That fixes its folder, name,
  details, pixels and **modified time**: the time is set explicitly, not left as the time of
  writing. So:
  - the same seed and count give the same library;
  - an interrupted generation picks up where it stopped;
  - a mutated file can be made again exactly;
  - a restored file has its old fingerprint.
- **Reuse.** A run asking for a seed and count reuses a target whose marker matches the generator
  version, seed and count and says generation finished. A walk first confirms that every file in
  the manifest is there with its size. A mutated library is put back to its original state first.
  A target made by an older generator version is generated again in place, since it holds only
  what the generator made.
- **Refusals, before anything is written:**
  - a target inside the repository, or one that contains it (the build passes the repository's
    root). Paths are compared after resolving them to their real form, which does not see through
    a `subst` drive letter; that miss is known and accepted for a development tool;
  - a target that exists and holds anything besides the generator's own marker, manifest,
    `library\` and `runs\` (a new or empty folder is fine), or that exists but can't be listed;
  - a target whose drive has less free space than the library's worked-out size;
  - a target under a folder kept in sync with an online service (OneDrive and similar). This
    includes Documents, Pictures or Desktop when they have been redirected into OneDrive. The sync
    client would upload about 25 GB, and it could turn files into online-only placeholders in the
    middle of a run.

  **Refuse, never warn, and no override.** The owner can always pick a plain folder.

  **How a synced folder is found, offline:**
  - the target lies under a sync root named by the user's environment (OneDrive's `OneDrive`,
    `OneDriveConsumer` and `OneDriveCommercial` variables);
  - or the target, or any of its existing parent folders, carries a cloud reparse tag or the
    recall attribute bits, read through C-Files' attribute read. For this, `tools:perf-dataset`
    also depends on `platform`.

  **Unproven until built:** that this finds every sync client the development machine has, other
  than OneDrive (Dropbox, Google Drive). Any it misses are named in the LLD.

  The generator never changes or deletes a file that is not in its manifest.
- **Scanners that slow the timings.** Antivirus real-time scanning and the Windows search indexer
  both read new files, so they can slow generation and blur the timings.
  - The run-conditions header (6.5) records what can be found out offline:
    - whether the library folder has the "not content indexed" attribute, read through C-Files;
    - whether the target is excluded from Microsoft Defender's real-time scanning. Reading that
      exclusion list usually needs administrator rights, so this is usually reported as
      "unknown". **Unproven until built:** what a standard account can read.
  - The note at the end of each run recommends excluding the target from both, and says what was
    found.
- **Pictures.** JPEGs are drawn and encoded with Skia, at a quality like a phone's. Their Exif
  (date, make, model, orientation, GPS) is written with Apache Commons Imaging (ADR 0018). **Unproven
  until built:** that every field it writes reads back through C-Metadata; the generator's tests
  check it. Hidden folders get NIO's `dos:hidden` attribute.
- **Generation is not timed.** It may use every core.

Tests never touch real user folders.

**Where committed images come from** (fixtures, the skeleton's samples, the HEIC template). Which
images to use is left to the LLDs that need them; each must respect these rules:
- each image is made by the project, or found under a licence on ADR 0003's list (public domain
  counts; a licence not on the list needs the owner). Images the project encodes with its
  development-only HEIC encoder are its own (ADR 0021);
- its source and licence are recorded beside it in the repository. Images that ship in an
  installer (the skeleton's samples) are also on C-Licences' curated list, so they appear in the
  notice and the licence check sees them;
- an image used in more than one place is committed **once**, in a folder the modules' builds
  reference as a resource folder. Shipped code never depends on a `tools` module to get one;
- no image of an identifiable person, and none that would put a private place or date in the
  repository.

### 7.5 Manual checks (owner)

On the owner's development machine, with Photopher limited to 2 cores for every timing (6.5, CHG-02):

1. REQ-NFR-PERF-01 to 05 with the generated 10,000 and 50,000 libraries (JPEG and HEIC), in both
   editions, including Look for new photos after `--mutate` (`perfReport` gives supporting
   numbers, including the average preview size). How sharp previews look on the machine's
   screen.
2. REQ-SHARE-01: paste into Outlook (or Mail), Word and a chat app.
3. REQ-NFR-OFF-01: every feature with network activity watched, and with the network unplugged.
4. REQ-SCAN-30: a folder with a file made online-only by its sync client: it is never downloaded
   and never shown; the Folders line appears after the next check and goes once no such file
   remains; a locally kept OneDrive file is shown like any other; making an online-only file local
   again brings it back in its albums.
5. REQ-SCAN-23 and ADR 0008:
   - a USB drive unplugged and plugged back in, while running and while closed;
   - **a different USB drive under the same letter stays "can't be reached"** (M-08), and nothing
     on it is shown;
   - "Safely remove" works while Photopher runs;
   - whether polling keeps a sleeping external hard disk awake.
6. REQ-SCAN-32: delete a photo that is in an album, press Look for new photos, restore it from the
   Recycle Bin, press Look for new photos again: it is back in the album.
7. REQ-SCAN-17: Process Monitor during a scan; this also confirms nothing is unpacked to `%TEMP%`.
8. REQ-NFR-USE-02 tasks with a non-technical tester; Windows high contrast and text size settings.
9. REQ-NFR-REL-01, 02: a nearly full disk; killing the process during a scan (M-28 at the next
   start); a deliberately damaged catalog (repaired, M-29).
10. Installers: install, upgrade and uninstall, for both editions, on a standard user account. Each
    edition installs into its own folder (`%LOCALAPPDATA%\Photopher App\`,
    `%LOCALAPPDATA%\Photopher with AI\`), never into the app data folder, and uninstalling leaves
    the app data in place (6.13).

### 7.6 Running the build locally

There is no continuous integration (CHG-01). The build, the automated tests and the installers run
on the development machine, Windows 11 only. macOS and Linux are not built or tested (owner
decision; REQ-NFR-PLAT-06, 08, 10). Section 6.12 keeps them possible.

| Gradle task (indicative) | What it does |
|---|---|
| `check` (root) | Builds both editions; runs unit, integration (with the native libheif), UI, end-to-end and source-rule tests; runs the licence check, the exact native file set check and the edition contents check (6.13) |
| The Compose MSI packaging task in `app-standard` and `app-ai` | Builds each edition's `.msi` |
| The native libraries task (C-Build) | Builds libheif and libde265 decode-only with vcpkg (below) |
| `generatePerfLibrary` (`tools:perf-dataset`) | Makes, reuses or mutates the generated library (7.4), on demand |
| `perfReport` in `app-standard` and in `app-ai`, and a root task that runs them one after the other, never together | Runs C-PerfReport for that edition (6.5, 4.15) in its own JVM, started through the 2-core launcher (5). The JVM gets the edition's runtime classpath and `EditionFeatures`, and the edition's launcher options (heap limit, native access), taken from the edition's build settings rather than copied. It also gets the edition's prepared app resources (natives, model) and Skia's library folder, set up the same way as for the end-to-end tests. The run's app data is in the target's `runs\` folder. Built and run in the performance baseline: the task starts the process under the 2-core launcher with its affinity (both reports show the mask and 4 logical processors), with the edition's classpath, options and prepared resources, and its source set stays off the edition's checked runtime classpath (2.1) |
| The fixture maker task | Draws the committed test fixtures, the bundled samples and the HEIC template (7.4), on demand, with the development-only HEIC encoder (below) |

**Native libraries** (ADR 0009):
- vcpkg builds libheif and libde265 on the development machine from a manifest in the repository
  that pins the versions (a vcpkg baseline) and the decode-only feature set.
- The built DLLs are kept in a local cache outside the build folders, so `clean` does not rebuild
  them; they are rebuilt only when the manifest changes. They are not committed to Git: the pinned
  manifest is enough to make them again on a new machine.
- The development machine needs vcpkg and the Visual C++ build tools. Neither is shipped.
- The packaging and integration tests take the DLLs from the cache, and the native file set check
  compares them with the curated list (ADR 0016).

**Development-only tools** (ADR 0021). Two tools sit outside the app's stack. They run only on the
development machine, are never bundled and never part of the shipped vcpkg build, and what they
produce is the project's own (MIT):
- **The HEIC encoder for the fixture maker.** A second, separate vcpkg build of libheif with an
  HEVC encoder, in its own local cache. kvazaar (BSD-3-Clause) is the encoder; x265 only if
  kvazaar can't be built or its output won't decode, and only with the owner's approval (ADR
  0021). Only the fixture maker loads it; no shipped module or test of shipped code depends on it.
  The files it makes (fixtures, samples, the HEIC template) are committed, so it is needed only
  when they are made again.
- **The one-off CLIP export** (`tools/clip-export/`, not a Gradle module): Python with PyTorch,
  onnx, onnxruntime and OpenAI's CLIP package, at pinned versions. Run once per machine (and again
  only when the model changes), it writes the int8 image encoder into the model cache; the build
  checks the file's pinned SHA-256 (ADR 0015).

**Everything the development machine needs** besides Gradle's own downloads: JDK 25, vcpkg with
the Visual C++ build tools, jextract (ADR 0010), WiX (ADR 0016), the model file in its local cache
(made by the one-off CLIP export, for the AI edition), and, only to remake fixtures, the
development-only HEIC encoder build. A missing one stops the task that needs it with a message
saying which. Gradle, vcpkg and the one-off export download at build time only; the app never
does (6.10).

**"A clean checkout builds both editions in one command"** holds once the one-off CLIP export
has been run on that machine: the model file is not in Git (about 150 MB) and the export is a
separate, manual step. With the tools above installed, everything else is fetched or built by
the one command.

JDK 25 is the build and bundled runtime (ADR 0010). The walking skeleton proves this whole local
build on Windows: both editions, the native libraries, and both installers.

---

## 8. Traceability: requirements to components

Every current requirement maps to at least one component, or is marked not applicable with the
reason. Requirements retired upstream (including REQ-NFR-PLAT-02 and 09, retired by CHG-01) have
no rows.

### 8.1 SCAN

| Requirement | Components |
|---|---|
| REQ-SCAN-01 | C-Tracking, C-FolderPicker, C-NameRules, C-WorkQueue, C-Scanner, C-FoldersUi, C-WelcomeUi, C-Welcome |
| REQ-SCAN-02 | C-KnownFolders, C-Tracking, C-WelcomeUi, C-Welcome |
| REQ-SCAN-03 | C-Shell, C-Tracking, C-FoldersUi |
| REQ-SCAN-04 | C-Tracking, C-Files (allowed places) |
| REQ-SCAN-05 | C-Scanner, C-Files |
| REQ-SCAN-06 | C-Scanner, C-Decoder, C-Heif, C-Metadata |
| REQ-SCAN-07 | C-Classifier, C-Scanner, C-CatalogDb |
| REQ-SCAN-08 | C-Root, C-WorkQueue, C-Scanner, C-IdentityRule |
| REQ-SCAN-09 | C-Shell (Look for new photos), C-WorkQueue, C-Scanner, C-Reachability, C-GoneFile, C-PhotoAccess, C-AfterChange, C-Messages |
| REQ-SCAN-10 | C-Scanner, C-IdentityRule, C-CatalogDb (presence), C-Library |
| REQ-SCAN-11 | C-Scanner, C-Files, C-Decoder, C-Metadata |
| REQ-SCAN-12 | C-CatalogDb (unique location, shared rows), C-Tracking, C-Grouping |
| REQ-SCAN-13 | C-Files (no write operations), C-Scanner |
| REQ-SCAN-14 (Stretch) | C-Decoder (deferred, section 9) |
| REQ-SCAN-15 (Stretch) | C-Scanner, C-Decoder (deferred, section 9) |
| REQ-SCAN-16 | C-WelcomeUi, C-Welcome, C-Tracking |
| REQ-SCAN-17 | C-Files (allowed places guard), C-Tracking (keeps the allowed places) |
| REQ-SCAN-18 | C-Scanner, C-GoneFile |
| REQ-SCAN-19 | C-Scanner, C-CatalogDb (skipped items), C-Messages, C-FoldersUi |
| REQ-SCAN-20 | C-Review, C-ReviewUi, C-Shell (count), C-Library (count), C-Grouping (photos only) |
| REQ-SCAN-21 | C-Tracking, C-CatalogDb, C-ThumbStore, C-EmbeddingDb, C-FoldersUi |
| REQ-SCAN-23 | C-Reachability, C-Drives, C-Tracking (drive recorded), C-Library, C-Scanner, C-PhotoAccess, C-GoneFile, C-BrowseUi, C-PhotoUi, C-FoldersUi |
| REQ-SCAN-24 | C-Drives (drive top, label), C-Tracking, C-FoldersUi, C-Scanner (hidden and system folders skipped) |
| REQ-SCAN-25 | C-Review, C-ThumbMaker, C-CatalogDb |
| REQ-SCAN-26 | C-WorkQueue, C-Shell, C-InputGate, C-Dialogs, C-AfterChange, C-Library, C-GoneFile, C-Kit, C-ThumbCache (collages filling in during a lock) |
| REQ-SCAN-27 | C-Grouping, C-Scanner (reached_by_outer) |
| REQ-SCAN-28 (Stretch) | C-Review, C-ReviewUi |
| REQ-SCAN-29 | C-Files (hidden and system flags), C-Scanner, C-Grouping (tracked folder inside a skipped folder) |
| REQ-SCAN-30 | C-OnlineOnlyProbe, C-Files (guard on every open, flag on every walk, online-only folders never listed), C-Scanner (per-folder flag), C-Library, C-FoldersUi (M-34), C-GoneFile, C-PhotoAccess |
| REQ-SCAN-31 | C-IdentityRule, C-Scanner, C-CatalogDb (surrogate ID, fingerprints), C-Edit (Stretch, keeps identity) |
| REQ-SCAN-32 | C-CatalogDb (presence), C-Scanner, C-GoneFile, C-Library, C-ThumbStore, C-EmbeddingDb |
| REQ-SCAN-33 | C-NameRules, C-Tracking, C-Drives (label), C-CatalogDb, C-Grouping, C-FoldersUi, C-WelcomeUi, C-ReviewUi, C-Messages |

### 8.2 BROWSE

| Requirement | Components |
|---|---|
| REQ-BROWSE-01 | C-ThumbMaker, C-ThumbStore, C-ThumbCache, C-BrowseUi |
| REQ-BROWSE-02 | C-PhotoAccess, C-PhotoUi, C-Nav, C-AfterChange |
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
| REQ-GROUP-04 | C-Grouping (friendly names, photos only, tracked folders inside skipped folders as top-level groups), C-CatalogDb |
| REQ-GROUP-05 | C-Grouping |
| REQ-GROUP-06 | C-Grouping, C-Metadata |
| REQ-GROUP-07 | C-Grouping, C-BrowseUi, C-Library (missing photos excluded) |
| REQ-GROUP-08 (Should) | C-Country, C-Scanner, C-Grouping |
| REQ-GROUP-09 | C-Grouping |
| REQ-GROUP-11 | C-Grouping, C-Nav |
| REQ-GROUP-12 (Stretch) | C-Grouping, C-Tracking, C-AppDirs, C-NameRules (reserved name) |
| REQ-GROUP-13 (Should) | C-Kit, C-BrowseUi |

### 8.4 ALBUM

| Requirement | Components |
|---|---|
| REQ-ALBUM-01 | C-Albums, C-NameRules, C-AlbumUi |
| REQ-ALBUM-02 | C-CatalogDb, C-Albums |
| REQ-ALBUM-03 | C-Albums, C-AlbumUi, C-PhotoUi |
| REQ-ALBUM-04 | C-Albums, C-PhotoUi |
| REQ-ALBUM-05 | C-AlbumUi, C-Albums, C-Library (present photos only) |
| REQ-ALBUM-06 | C-CatalogDb (memberships kept for missing photos), C-Scanner, C-Backup, C-Repair |
| REQ-ALBUM-07 | C-Selection, C-Shell, C-AfterChange |
| REQ-ALBUM-08 | C-Albums, C-AlbumUi |
| REQ-ALBUM-09 | C-Albums, C-NameRules, C-AlbumUi |
| REQ-ALBUM-10 | C-Albums, C-AlbumUi |
| REQ-ALBUM-11 | C-Shell, C-Kit |

### 8.5 SHARE

| Requirement | Components |
|---|---|
| REQ-SHARE-01 | C-Share, C-PhotoAccess, C-Clipboard, C-PhotoUi |
| REQ-SHARE-03 (Stretch) | C-Edit, C-AppDirs |
| REQ-SHARE-05 (Stretch) | C-Tracking, C-CatalogDb, C-Grouping |
| REQ-SHARE-06 (Stretch) | C-Edit, C-Albums |

### 8.6 EDIT (Stretch)

| Requirement | Components |
|---|---|
| REQ-EDIT-01 | C-Edit, C-EditUi |
| REQ-EDIT-02 | C-Edit, C-EditUi |
| REQ-EDIT-03 | C-Edit, C-EditUi, C-Shell |
| REQ-EDIT-04 | C-Edit |
| REQ-EDIT-05 | C-Edit, C-EditUi, C-WorkQueue (EditSaved keeps identity) |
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
| REQ-SETTINGS-02 | C-Prefs, C-SettingsFile, C-CatalogDb (tracked folders and friendly names), C-Backup |
| REQ-SETTINGS-04 | C-Prefs, C-SettingsUi |

### 8.9 Non-functional

| Requirement | Components |
|---|---|
| REQ-NFR-PERF-01 | C-Scanner, C-Files, C-ThumbMaker, C-Decoder, C-Library, C-PerfData, C-PerfReport (6.5) |
| REQ-NFR-PERF-02 | C-Library, C-Grouping, C-ThumbCache, C-PhotoAccess, C-PerfReport (previews, photo open) |
| REQ-NFR-PERF-03 | C-Scanner, C-Files, C-WorkQueue (startup check and Look for new photos), C-PerfReport |
| REQ-NFR-PERF-04 | C-Library, C-ThumbCache, C-Share (copy cap), C-Build (heap limit) |
| REQ-NFR-PERF-05 | C-Scanner, C-Embedder, C-ClipModel, C-PerfReport |
| REQ-NFR-DISK-01 | C-ThumbMaker (fixed size and quality), C-ThumbStore (present photos only), C-PerfReport (quality sweep and average size, 6.6) |
| REQ-NFR-DISK-02 | C-AppDirs, C-Backup |
| REQ-NFR-OFF-01 | All (no networking); C-Instance; C-Licences; C-OnlineOnlyProbe; C-SourceRules |
| REQ-NFR-OFF-02 | C-Build |
| REQ-NFR-PLAT-01 | All; Windows implementations in `platform` |
| REQ-NFR-PLAT-03 | C-Build |
| REQ-NFR-PLAT-04 | C-Build |
| REQ-NFR-PLAT-05 | C-Licences |
| REQ-NFR-PLAT-06 (Stretch) | Not built: no macOS or Linux installer can be tested. C-Build's configuration is where they would go (6.12) |
| REQ-NFR-PLAT-07 | `platform` module ports and stubs (C-Files' listing, C-OnlineOnlyProbe, C-Drives and others), library choices (6.12) |
| REQ-NFR-PLAT-08 (Stretch) | Not built: only Windows is built and tested (7.6) |
| REQ-NFR-PLAT-10 (Stretch) | Not built: only Windows is built and tested (7.6) |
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
| REQ-NFR-REL-01 | C-Failures, C-SessionMarker, C-Messages, C-Dialogs, C-WelcomeUi (M-33), C-Repair (silent settings reset), C-Logging |
| REQ-NFR-REL-02 | C-Repair (each part checked, restored or reset separately), C-Backup, C-SessionMarker, C-SettingsFile, C-CatalogDb (app-state flags), C-Welcome (clears the started-again flag), C-WelcomeUi (M-33), C-Root (window first, 4.1) |

---

## 9. Decisions deferred to stretch features

| Feature | What is fixed now | What is decided later |
|---|---|---|
| **EDIT** (REQ-EDIT-*, REQ-SHARE-03, 05, 06) | See the list below the table. | Which formats can be changed safely in place (likely JPEG: rotation by the orientation tag, crop by re-encoding); the EXIF rewriting library (likely Apache Commons Imaging); the format of copies made from HEIC and WebP. |
| **RAW** (REQ-SCAN-14) | A new route in C-Decoder. | The embedded full-size JPEG preview (Skia) or LibRaw (LGPL). |
| **Video** (REQ-SCAN-15, REQ-BROWSE-08, 09) | Video rows with a `VIDEO` format; a `VideoPlayer` port; C-Clipboard `putFile`. | The playback library. VLCJ is GPL (needs the owner's approval). JavaFX Media is GPL with the Classpath Exception (allowed by ADR 0003). An LGPL FFmpeg build is another route. |
| **Moves keeping identity** (REQ-SCAN-31, not required) | Surrogate photo IDs (ADR 0007), so a row's location can be re-pointed. | Whether, and by what evidence, a moved file is recognised. |
| **Finding a drive under a new letter** (REQ-SCAN-23, not required) | Drive identity is stored (ADR 0008). | Whether to search other drive letters for the recorded identity. |
| **Country** (REQ-GROUP-08, Should) | ADR 0014. | — |
| **AI** (REQ-AI-*) | ADR 0015. | Confirm the int8 variant's search quality on fixtures; tune the good-match level. |

What is fixed now for EDIT:
- C-Edit and C-EditUi;
- the copies folder's place (ADR 0005), and its fixed group name;
- EditSaved is a lock job run by C-Edit's `JobRunner`, and **keeps the photo's identity**;
- the edit journal and the one hidden temporary file (6.11);
- startup removes a left-behind temporary file and shows M-20;
- copies are always photos;
- a gone file on save gives M-32 (4.10);
- a full disk while saving a copy gives M-26, and keeps the user in Edit.

---

## 10. ADR index

| ADR | Decision |
|---|---|
| 0001 | Kotlin with Compose Multiplatform for Desktop (existing) |
| 0002 | Two editions, with AI tagging via a bundled CLIP model (existing) |
| 0003 | Dependency licence policy (existing) |
| 0004 | Gradle modules and how the two editions are built |
| 0005 | App data location, catalog storage (drives, tracked folders with friendly names), settings file, copies folder place |
| 0006 | Previews as fixed-size square JPEGs in their own SQLite file |
| 0007 | Photo identity: location plus file, a surrogate ID, presence, and two fingerprints |
| 0008 | No file watching; changes taken in by full checks; reachability by polling with drive identity |
| 0009 | Image decoding: Skia for JPEG, PNG and WebP; bundled decode-only libheif for HEIC |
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
| 0020 | Schemas edited in place until the first release, then migrated; stores keyed by photo ID follow the catalog file |
| 0021 | Development-only tools: an HEVC encoder for the fixture maker, and the one-off CLIP export |

---

## 11. Open questions

- **HQ-11 (deferred, to the next check of the disk budget, such as the 50,000-photo run).**
  REQ-NFR-DISK-01's 21 KB per photo: is it the previews' own bytes (measured 18.4 KB, which
  `perfReport` checks against 19 KB), or the size of `previews.db` on disk per photo? SQLite's page
  slack is worked out at about 2 KB a preview with 4 KB pages (6.6), so the file would be about
  20.4 KB per photo: still under 21 KB, but under the 19 KB safety line only for the bytes. If the
  file's size is what counts, the options are a lower quality (88 gave 17.6 KB), or measuring the
  file and checking that instead. Nothing in the first-run feature depends on the answer.

**Retired:** HQ-01 to HQ-10.
