# F02 First run: find the photos in the suggested folders (LLD)

Step 4b. Inputs: `docs/04-features.md` (F02 and section 4), `docs/03-hld.md`, the ADRs it cites,
`docs/02-ux/` items cited by F02, `docs/changes.md`, the code on `main` after F01, `CLAUDE.md`.

From `docs/changes.md`:
- **CHG-02** touches REQ-NFR-PERF-01 and REQ-NFR-DISK-01. Their timing is measured on 2 cores,
  which is acceptance criterion 12; the task the owner runs is in 14.
- **CHG-01** (no CI) changes nothing here.
- No entry touches a UX item F02 cites.

REQ-GROUP-09's photo order was quoted by the coordinator at the pre-review, because the requirement
is not among this step's inputs: "Photos are ordered by their exact date and time taken, newest
first. If two photos have exactly the same date and time, they are ordered by full file path, A to
Z. Photos with no date taken are treated as the oldest, so they come after all the dated photos.
Photos with no date taken are ordered among themselves by full file path, A to Z."

**Step 4c revision.** Answers the gaps the test authors returned and records what the implementer
found when trying section 17. No scope was added. The changed places are: D20, D27, D34, D35; 3.2
to 3.7; 4.1, 4.3, 4.7 to 4.10; 5.2 to 5.5; 7.1, 7.2; 8.2; 10; 11; 12.1 to 12.6; 13.3; 14; 17.

**Step 4c/4d review revision.** States what happens on two unexpected-exception paths the reviewer
found with no stated behaviour: a Welcome load or save that throws, and a catalog read that throws
at start-up after the stores have opened. No scope was added and no string was added. The changed
places are: D36, D37 (new); 2.4 (Q3, deferred); 3.6 (`WelcomeState`), 3.7 (`AppRoot.open`); 4.5; 4.10 (step 5, reads
reordered); 6.2; 9 (HLD 6.1 line); 11; 12.5 (`WelcomeStateTest`), 12.7 (new: app-shared); 13.2
(`AppRootStartupOrderTest`); 14 (`AppRoot.kt`, `AppRootTest.kt`, new `WelcomeState.kt` row).

Requirement, UX and component IDs appear in this document only. None of them may appear in code,
KDoc or test names.

The labels D1 to D37 (decisions), Q2 and Q3 (questions; Q1 was closed at the pre-review) and LLD-T1 to
LLD-T7 (trade-offs) are
numbers local to this document, not register IDs. They have no hyphen, so D5 here is not the
dialog D-05.

## Contents

1. Summary
2. Decisions (deferred questions and other in-remit choices)
3. Classes and interfaces
4. Behaviour
5. Persistence changes
6. UI: screens, states, strings and tokens
7. Theme and kit
8. Strings and the pseudo-language
9. HLD sections the implementer reads
10. Threading
11. Error cases
12. Unit test list
13. Integration, UI and end-to-end tests
14. Changes to existing code
15. Disk space
16. Trade-offs (clarity over polish)
17. Unproven until built

---

## 1. Summary

F02 replaces the walking skeleton with the first real screens:
- **Welcome.** It suggests Pictures, Desktop and Downloads, with their names filled in, and tracks
  the ones the user ticks.
- **The first scan.** It runs as a scan lock: a busy sign, then a progress panel, with all input
  ignored.
- **My photos.** It shows one tile per tracked folder that holds photos, filling in as photos are
  found.

Under the screens it completes the scanner for new files:
- the walker rules (hidden and system folders, files and folders stored only online);
- skipped items;
- folder chains with parent links;
- change sets.

Around the scanner it adds:
- the C-Files guard (allowed places and online-only);
- drive identity, known folders and the online-only probe, behind `platform` ports;
- the work queue, the library snapshot and the folder top level of grouping;
- the theme in four combinations, the kit controls these screens need, strings with plurals, and
  a pseudo-language.

---

## 2. Decisions

### 2.1 Deferred question 1: opening size and a hard minimum

- **Opening size.** The window opens at **1280 × 800**, centred. If the screen's usable area
  (`GraphicsEnvironment.maximumWindowBounds`, which leaves out the taskbar) is smaller in either
  direction, that direction takes the usable size instead. Reasons:
  - 1280 is the photo view's switch point (style guide 5.2), so a first-time user sees the normal
    layout later;
  - 1280 × 800 is the screen size whose 125% view gives the designed 1024 × 640 (V-D29);
  - it fits every common laptop screen at 100% scaling.
- **Hard minimum: yes.** The window can't be made smaller than a **content area of 1024 × 640**.
  The AWT minimum size is 1024 × 640 plus the frame's insets, read once the window is showing.
  Reason: V-D29 designs and checks the layout down to 1024 × 640 only. Below that size nothing is
  checked, so the app does not allow it.
  - On a screen whose usable area is smaller than that, the minimum is clamped to the usable area,
    so the window always fits.
- **The size is not remembered** between runs. There is no setting for it until Settings exists.
  The window opens at the same size every time.

### 2.2 Deferred question 2: the panel before anything is found

While `aboutTotal == 0`:
- the bar is drawn **empty**;
- line 4 shows **only** "You can look around once this is finished." (no count, no "·").

As soon as the walker has found one file, line 4 becomes "**0 of about 1** · You can look around
once this is finished." and keeps counting.

Reasons:
- "0 of about 0" reads as "there is nothing to do".
- The panel appears only after one second, so in practice the walker has almost always found
  files by then. This state lasts a moment, if it shows at all.
- ux.md section 6 says the panel "always shows a number". This is the one exception, recorded as
  trade-off LLD-T1 (16) so the owner can overrule it.

### 2.3 Other in-remit decisions (one line each)

| # | Decision | Reason |
|---|---|---|
| D1 | No top bar in F02. The path row is the first thing in the main column. | None of the top bar's controls exist yet (F06, F07, F12). An empty bar would look broken. When F06 adds the top bar, the path row moves down by the top bar's height (trade-off LLD-T2). |
| D2 | While nothing is ticked, the main button reads "Look for photos in 0 folders", greyed out. | The plural "other" form. The UX shows the button with its number and greyed out at zero. |
| D3 | Tiles are sorted A to Z by name with a `java.text.Collator` for the UI's locale at `SECONDARY` strength. Ties go to the name key, then to `TrackedFolderId`. | Ignores capitals and sorts accented letters next to plain ones, as a non-technical user expects. The tie-breaks make the order deterministic. |
| D4 | The four collage photos are the first four covered photos in REQ-GROUP-09's order (quoted in the header):<br>1. date taken, newest first;<br>2. photos with no date after all dated ones;<br>3. equal dates, and undated photos among themselves, by full file path A to Z.<br>**The path comparison is plain, not a Collator.** The sort key is the photo's full path key: its folder's `pathKey`, then the folder path's own separator, then the file's `nameKey`. Keys are compared with `String.compareTo` (UTF-16 order). Remaining ties go to drive identity, then `PhotoId`. | Path keys are already case-folded the way Windows compares names, so "A to Z" ignores capitals. A plain comparison is fast over 50,000 photos and gives the same order on every computer. A path tie only decides between photos taken in the same second, where a locale-aware order buys the user nothing. |
| D5 | A collage position with no photo (a folder with fewer than 4 photos) keeps the tile's own Surface fill: nothing is drawn. | Keeps the Disabled fill meaning only "preview not ready yet" (7.11). The style guide is silent here. |
| D6 | Tiles have no hover, press or focus look in F02, and are not focusable. | They can't be opened until F03. A hover look would promise a click that does nothing. |
| D7 | Every tile's count reads "N photos so far" while **any** lock is on, and "N photos" otherwise. | Style guide 7.11: "a tile still filling in". In F02 only the first scan locks. |
| D8 | With tracked folders and no tile: during a lock the content area is empty under the path row; after the lock it shows the "nothing found" empty state. | The "We didn't find any photos…" state must not show while the scan is still looking (UX-02 step 4: it shows "if nothing was found"). |
| D9 | The busy sign becomes the panel exactly **1000 ms** after `Locked.startedAt`, measured with the injected `Clock`. | "About a second" (ux.md 3.4), made exact so tests can check it. |
| D10 | Suggested names: the folder's own name (its last path part), cut to 40 characters (code points). If two would clash (same name key), the later one gets " (2)", " (3)", …, with the base cut so the whole stays within 40. A path with no last part uses the path text without its trailing separator. | REQ-SCAN-33's rules applied to suggestions. A clash needs two known folders with the same last name (rare). The user can rename later. |
| D11 | A known folder is suggested only if it exists as a directory (not a link) **and** `DriveInfo.driveAt` gives its drive. The suggestion carries the drive details it was checked with. | A folder whose drive can't be identified can't be tracked (the probe needs the identity), so it is never offered. This removes a failure path with no UX. A known folder that is itself a junction or symbolic link is never suggested (trade-off LLD-T6). |
| D12 | Two known folders with the same path key give one suggestion: the first in Pictures, Desktop, Downloads order. | Both rows would track the same place. |
| D13 | `reached_by_outer` looks at the folders **between** the innermost containing tracked folder (left out) and the new folder (**included**). If any of them is hidden or system, or can't be read with `attributes`, the flag is false. | The outer walk never enters a hidden new folder either. "Unknown" falls back to the new folder being its own top-level group, which double-counts nothing. |
| D14 | Existing tracked folders inside a newly chosen folder do not get their flag updated in F02. | Unreachable in F02: Welcome only shows while no folder is tracked, and nothing else adds folders. F06 adds this together with `add`. |
| D15 | A read that fails for a reason other than `NotAllowed`, `Absent` or `Refused`, while the root is still reachable, is recorded with reason `NOT_ALLOWED`. | The bytes were never seen, so "damaged" would be wrong. The two stored reasons are all the catalog allows. Deferred question Q2 for F18, which words D-10. |
| D16 | Before writing a root's skipped items, the scanner probes the root again. If it is unreachable, nothing is written. | A drive pulled mid-walk would otherwise record every folder after the pull as skipped. This matches "probe again before marking anything missing" (HLD 4.2). |
| D17 | `list(dir)` reads the directory's own entry first (one attribute call). A missing entry gives `Absent`. A `Link` gives `Absent`. A directory stored only online gives `OnlineOnlyFolder`. | The guard's checks for `list` match those for `read`, and a tracked folder that is a junction is never listed through. **Cost:** one extra `GetFileAttributesExW` call per listed folder. A 10,000-photo library has a few hundred folders, so it adds well under a second to the first scan, which the owner's timing check (criterion 12) includes. |
| D18 | C-Root creates one `AllowedPlaceSet`, which implements `AllowedPlaces`. It injects the set into C-Files as the read-only `AllowedPlaces` port, and into C-Tracking as the class with `replaceAll` and `add`. C-Tracking is then the only code with the writable type. | It breaks the construction cycle (C-Files needs the places, and C-Tracking needs C-Files' `attributes`). "Only C-Tracking writes" is enforced by type: everything else sees only `AllowedPlaces`. C-Root holds the writable type only to construct it. |
| D19 | Windows system-library lookups for drives and known folders live in one new file, `platform/src/main/kotlin/photopher/platform/windows/SystemLibraries.kt`, which becomes a named owner in the file-opening rule. | Neither call opens a user file, but the rule matches `SymbolLookup.libraryLookup`. One named owner keeps the exception visible (HLD 7.2). |
| D20 | Pseudo-language: generated into the **main** resources under the language tag `en-XA` (folder `values-en-rXA`), through `compose.resources { customDirectory("main", …) }` pointing at a generated copy of `composeResources` plus `values-en-rXA`. The pseudo strings ship. | HLD 6.9 leaves this choice to the LLD once tried. Tried (4c): a `uiTest`-only folder can't work, because the resource accessors are generated at build time from the main folders. `rXA` is accepted, and `Locale.setDefault(en-XA)` selects it. |
| D21 | Volume identity text: the volume serial as 8 upper-case hex digits (`"%08X"` of the unsigned 32-bit value). Portable stub: `"root:" + path.root`. | A stable, readable key. The stub is never used on Windows. |
| D22 | The theme source rules allow `0.dp`. | Zero is "no size", not a design value. |
| D23 | `appScope` uses `SupervisorJob() + Dispatchers.IO`, not the limited IO view. | Long-lived coordination (work queue, library collectors) must never queue behind file reads, and must never use `Default` (HLD 4.16). |
| D24 | The change-set and `stored` flows have a buffer of **64** emissions each, with `onBufferOverflow = SUSPEND`. | Bounded, never dropped (HLD 5). 64 batch-sized change sets is far more than a collector falls behind in practice. |
| D25 | C-ThumbCache holds at most **64 MB** of decoded previews. A 240 × 240 RGBA preview is 230,400 bytes, so about 290 previews. | About three screens of 1024 × 640 collages and photo tiles, with room to scroll back. |
| D26 | The top level lays tiles out with a non-lazy wrapping layout (the kit's `TileFlow`) in a vertical scroll, not a lazy grid. | At most one tile per tracked folder (tens). Each row must take its tallest tile's height (style guide 4.2), which a lazy grid row can't give its items. Cells off screen stay loaded, which at this size costs little. |
| D27 | During a lock the scroll wheel is consumed too. | HLD: every pointer event is consumed at the root in the initial pass. This keeps "nothing responds" simple and certain. Owner (step 4b gate): the aim is only that the user can't act on the app during a lock; if letting the wheel through turns out simpler to build, that is acceptable too. **Consumption stops only handlers that skip consumed changes** (`pointerInput` with the usual consumed checks, every Foundation clickable). `Modifier.onPointerEvent(PointerEventType.Press)` still fires under the gate, so the later back-button feature must use a handler that respects consumption, or read `LocalInputLocked`. |
| D28 | A Welcome press is ignored while its save is running, with no visual change. A save takes milliseconds. | Prevents a double write, without a greyed-out flash. |
| D29 | Welcome spacing, which the style guide leaves open:<br>- title → lead 8;<br>- lead and reassurance as two lines with no gap;<br>- → heading 24;<br>- heading → instruction 8;<br>- → first row 16;<br>- rows 8 apart (7.12);<br>- last row → buttons 24;<br>- buttons 12 apart, wrapping. | Uses the spacing scale (5.1): S2 within a group, S5 between groups, S3 between buttons. |
| D30 | Start problems are **reworded now** in ux.md section 7's plain words (8.1), and marked **interim until F23**. They move to `photopher.app.start`, with string keys `start_*`. The technical detail (path, exception) goes to stderr only, never on screen. | They must still show (C-Root), and C-Skeleton is removed. The old texts used "catalog" and "HEIC decoder", against the wording guide. The owner sees the new texts at the gate. |
| D31 | **The lock is on as soon as a job is accepted.** `WorkQueue` implements `LockJobs`. `send(job)` sets `lockState` to `Locked(job.kind, 0, 0, clock.now())` synchronously when it is `Idle`, before it returns. A separate `LockJobChannel` is no longer used. | `Welcome.complete` returns only after `send`, so when Welcome switches to My photos the lock is already visible. "We didn't find any photos…" can't flash in between. Waiting in the UI for a non-Idle state instead could miss a lock that has already ended. |
| D32 | **Progress is merged atomically and monotonically** by `MonotonicProgress`. Under one lock it computes:<br>- `total' = max(total, incoming.total)`;<br>- `done' = min(max(done, incoming.done), total')`;<br>and forwards `(done', total')` inside the same lock, only when it changed. | `SummaryCounter.change` builds its snapshot inside its lock but reports outside it, so two snapshots can arrive swapped. The merge makes order irrelevant. Forwarding inside the lock keeps the lock state in order too (it is a non-blocking `StateFlow` write). |
| D33 | **Hand pointer** over every enabled clickable kit control: buttons, Welcome rows and side bar place items, including the current one. No hand when greyed out or locked. No hand over tiles in F02 (they can't be clicked). | Style guide 7.1. |
| D34 | **Time limit on suggestion checks.** The checks run in a scope **detached from the caller** and owned by `Tracking`: `CoroutineScope(SupervisorJob() + io)`, made once in its constructor. First `suggested()` is started there and given 2 s. Then each known folder's check (`attributes` plus `driveAt`) is started there as its own `async`, all in parallel, against **one shared deadline** of 2 s from when the folder checks start. At the deadline, a check whose `isCompleted` is true is kept. A check that is not complete drops that folder, and if `suggested()` is not complete, nothing is suggested. A check is never awaited past the deadline. So a blocked folder check costs about 2 s. The worst case, just under 4 s, needs `suggested()` to finish just inside its own 2 s and then a folder check to block. The blocked call finishes on its IO thread in the background, and its result is ignored. | A folder redirected to a network share that can't be reached can block those calls for tens of seconds. Blocking calls can't be cancelled, only stopped being waited for. Tried (4c): `async` children of the caller's scope make `withTimeoutOrNull` wait for the blocked call (8 s measured), so the checks must not be the caller's children. With the detached scope and the shared deadline, the measured wait was 2,017 ms, and the fast results were kept. |
| D35 | **`GetVolumePathNameW` buffer:** 32,768 UTF-16 units (the longest Windows path), and the path is passed as given. Its KDoc states the risk: for a path longer than 260 characters while Windows' long-path setting is off, the call may fail, and then `driveAt` returns null. The folder is then not suggested, or probes unreachable. | Known folders are short in practice. Prefixing with `\\?\` changes what the call returns (unproven), so it is not used. Tried (4c): with the setting off, a 491-character plain path still gave the right root (`C:\`, one volume). The null case is kept as the worst case. |
| D36 | **Unexpected failures on Welcome.** `WelcomeState` catches a throwable from `suggestions()`, `complete()` or `skip()` when it is an `Exception` other than `CancellationException`, or a `LinkageError` (which covers `UnsatisfiedLinkError`, `NoClassDefFoundError` and `ExceptionInInitializerError`, the ways a missing system library shows). A failed load gives `Ready(emptyList())`, which is the "no suggestions" view that the 2 s limit already gives (only **Not now**). A failed save works like the full-disk case: the screen stays, the buttons work again, `onFinished` is not called. Each writes one `reportProblem` line. Other `Error`s (`OutOfMemoryError`, `StackOverflowError` and the like) and `CancellationException` are not caught. **Interim until F23**, which brings C-Failures: HLD 6.1 routes an unexpected exception in a user action outside a lock to D-15, and F23 replaces the failed-save behaviour with that (question 3 covers the failed load). | A failure to find suggestions is not worth stopping the user over: Welcome stays usable and folders can be added later (F06), which is how 11 already treats a timeout. Waiting on Loading for ever, or crashing on Main, would be worse. A linkage failure comes from the system library lookups (D19) and leaves the app sound. Other errors mean the runtime itself is in trouble; HLD 6.1 puts `OutOfMemoryError` under "anything else", where the process ends, so they are left uncaught. Cancellation is the scope ending (the window closing) and is not a problem. No new string: F02 has no D-15 and no M-26, so the failed save is handled like the full disk. |
| D37 | **Start-up reads after the stores open.** In `AppRoot.open`, the catalog reads after the stores have opened (`tracking.loadAllowedPlaces()`, `welcome.isCompleted()`, `library.start`) run in that order, **before** `workQueue.start`. A throwable from them, caught by the rule of D36, closes the opened stores (as a failed open already does), and `open` returns `Failed(StartProblem.CatalogUnusable(detail))`, with `detail` = `"could not read at start-up: "` followed by the throwable's `toString()`. The window shows the existing start-problem text for the catalog (6.6, `start_catalog`). | Every one of these reads is a catalog read, so the catalog start problem is the true reason, and its text ("it couldn't open its own information about your photos.") fits a catalog that opened but can't be read. Reading whether Welcome is completed before the library starts (it was after the work queue started) means a failure leaves nothing long-running in `appScope` over closed stores: `library.start` launches its collectors only after its own read succeeds. It is a read, so "nothing writes before the library starts" still holds. Like every start problem, this is interim until F23 (D30), when C-Repair and C-Failures handle start-up. |

### 2.4 Open questions

| # | Question | Kind |
|---|---|---|
| Q2 | Which reason should D-10 show for a file that could not be read for a reason other than damage or permission (for example, another program has it open)? F02 stores `NOT_ALLOWED` (D15). | **deferred** (F18) |
| Q3 | When suggestions can't be worked out because of an unexpected exception, should Welcome keep showing "no suggestions" (only **Not now**, as F02 does, D36), or should it go to D-15 as HLD 6.1 routes unexpected exceptions in a service outside a lock? F02 has no D-15, so it uses the first. | **deferred** (F23) |

Nothing is blocking.

---

## 3. Classes and interfaces

Kotlin signatures for public types at module and port boundaries. Internal pieces are named in one
line each. KDoc is required on all of these (coding rule 2); this document states their contracts
in prose.

### 3.1 Class diagram

```mermaid
classDiagram
    direction LR
    class Welcome { isCompleted() complete(chosen) skip() }
    class Tracking { loadAllowedPlaces() suggestions() addSuggested(chosen, completingWelcome) }
    class AllowedPlaceSet
    class WorkQueue { lockState outcomes send(job) start(scope) }
    class Scanner { reconcile(scope, progress) run(job, progress) }
    class Reachability { probe(root) }
    class ScanPipeline
    class Library { snapshot start(scope) }
    class Grouping { folderTopLevel(snapshot) }
    class LocalFiles
    class CatalogDb
    class ThumbStore
    class ShellState
    class WelcomeState
    class BrowseState
    class ThumbCache
    WelcomeActions <|.. Welcome
    FolderTracking <|.. Tracking
    AllowedPlaces <|.. AllowedPlaceSet
    JobRunner <|.. Scanner
    LockJobs <|.. WorkQueue
    FileSystemPort <|.. LocalFiles
    CatalogReader <|.. CatalogDb
    CatalogWriter <|.. CatalogDb
    ThumbnailStore <|.. ThumbStore
    Welcome --> FolderTracking
    Welcome --> LockJobs
    Tracking --> KnownFolders
    Tracking --> DriveInfo
    Tracking --> FileSystemPort
    Tracking --> AllowedPlaceSet
    Tracking --> CatalogWriter
    LocalFiles --> AllowedPlaces
    LocalFiles --> OnlineOnlyProbe
    WorkQueue --> JobRunner
    Scanner --> ScanPipeline
    Scanner --> Reachability
    Reachability --> DriveInfo
    Library --> CatalogReader
    Library --> CatalogWriter : changes
    WelcomeState --> FolderTracking
    WelcomeState --> WelcomeActions
    BrowseState --> Library : snapshot
    BrowseState --> Grouping
    ShellState --> WorkQueue : lockState
    ThumbCache --> ThumbnailStore
```

### 3.2 core

#### `photopher.core.place` (additions)

```kotlin
@JvmInline value class TrackedFolderId(val value: Long)
@JvmInline value class FolderId(val value: Long)

/** True when [inner] is this place or lies inside it: equal keys, or [inner] starts with this key
 *  followed by [separator]. A key that already ends with [separator] (a drive top) needs only the prefix. */
fun PathKey.covers(inner: PathKey, separator: Char = java.io.File.separatorChar): Boolean

/** An immutable list of allowed places, compared by path key with a separator boundary. */
class PlaceList(paths: Collection<Path>, pathKeys: PathKeyPolicy) : AllowedPlaces {
    override fun allows(path: Path): Boolean
}
```

#### `photopher.core.ports` (new ports)

```kotlin
/** Whether the file port may list or read [path]. Pure, thread-safe, no I/O. */
fun interface AllowedPlaces { fun allows(path: Path): Boolean }

/** The raw attribute bits a lister read for an entry (Windows FILE_ATTRIBUTE_* values). */
@JvmInline value class RawAttributeBits(val value: Int)

/** Whether an entry is stored only online, from attributes already read. Never opens or calls the system. */
fun interface OnlineOnlyProbe {
    /** @param bits null when the lister has no raw bits (portable lister): the answer is then false */
    fun isOnlineOnly(path: Path, kind: EntryKind, bits: RawAttributeBits?): Boolean
}

data class DriveDetails(val identity: DriveIdentity, val label: String?)  // label null when empty

interface DriveInfo {
    /** The drive holding [path], or null when it can't be read (no such drive, call failed). Switches to IO. */
    suspend fun driveAt(path: Path): DriveDetails?
}

enum class KnownFolderKind { PICTURES, DESKTOP, DOWNLOADS }
data class KnownFolder(val kind: KnownFolderKind, val path: Path)

interface KnownFolders {
    /** The known folders the system reports, in Pictures, Desktop, Downloads order; absolute, normalised.
     *  A folder the system can't give is left out. Existence is not checked here. */
    suspend fun suggested(): List<KnownFolder>
    /** The sync roots named by the environment (OneDrive, OneDriveConsumer, OneDriveCommercial);
     *  absolute, normalised; blank or relative values left out. */
    suspend fun syncRoots(): List<Path>
    /** The Pictures folder, or null. */
    suspend fun pictures(): Path?   // not used by F02; kept for the copies folder (Stretch), as the HLD lists it
}

/** Accepts lock jobs. Implemented by the work queue, which turns the lock on before send returns. */
fun interface LockJobs { suspend fun send(job: LockJob) }

/** Runs lock jobs of [kinds]. */
interface JobRunner {
    val kinds: Set<LockKind>
    suspend fun run(job: LockJob, progress: LockProgress): JobResult
}

fun interface LockProgress { fun update(done: Int, aboutTotal: Int) }

/** Wall-clock time; tests tie it to virtual time. */
fun interface Clock { fun now(): java.time.Instant }
object SystemClock : Clock
```

#### `photopher.core.files` (changes)

- `DirEntry` gains `val onlineOnly: Boolean = false`. Its other fields and `fingerprint` are
  unchanged.
- `ListResult` gains `data object OnlineOnlyFolder` and `data object Refused`.
- `FileResult<T>` gains `data object Refused : FileResult<Nothing>`.

#### `photopher.core.work`

```kotlin
enum class LockKind { FIRST_SCAN }

sealed interface LockJob {
    val kind: LockKind
    data class FirstScan(val folders: List<TrackedFolderId>) : LockJob { override val kind get() = LockKind.FIRST_SCAN }
}

sealed interface LockState {
    data object Idle : LockState
    /** [done] never exceeds [aboutTotal]; neither decreases within one job. [startedAt] is when the
     *  job was accepted (the lock goes on at once, before the job runs). */
    data class Locked(val kind: LockKind, val done: Int, val aboutTotal: Int, val startedAt: Instant) : LockState
}

sealed interface JobResult {
    data class Done(val result: ScanResult.Finished) : JobResult
    data object DiskFull : JobResult
}

enum class StopReason { DISK_FULL, UNEXPECTED }

sealed interface LockOutcome {
    val job: LockJob
    data class Finished(override val job: LockJob, val result: ScanResult.Finished) : LockOutcome
    data class JobStopped(override val job: LockJob, val reason: StopReason) : LockOutcome
}
```

#### `photopher.core.scan`

```kotlin
enum class RootState { REACHABLE, UNREACHABLE }
enum class SkippedKind { FILE, FOLDER }
enum class SkipReason { DAMAGED, NOT_ALLOWED }

/** Something a scan could not read. [path] is the full path as the OS gave it. */
data class SkippedItem(val drive: DriveIdentity, val path: String, val kind: SkippedKind, val reason: SkipReason)

sealed interface ScanResult {
    data class Finished(
        val unreachable: List<TrackedFolderId>,   // probed unreachable at the start: not walked
        val goneDuringScan: List<TrackedFolderId>, // became unreachable part-way: stopped
        val newPhotos: Int,
        val skippedItems: Int,
    ) : ScanResult
    data object StoppedDiskFull : ScanResult
}
```

#### `photopher.core.library`

```kotlin
/** [nameKey] is the file name's path key; with the folder's path key it gives the full path key used by the photo order. */
data class PhotoSummary(val id: PhotoId, val folder: FolderId, val nameKey: PathKey, val takenAt: LocalDateTime?)
data class FolderNode(val id: FolderId, val drive: DriveIdentity, val path: String, val pathKey: PathKey, val parent: FolderId?)
data class TrackedFolder(
    val id: TrackedFolderId, val drive: DriveIdentity, val path: String, val pathKey: PathKey,
    val name: String, val reachedByOuter: Boolean,
)
data class AppState(val welcomeCompleted: Boolean, val startedAgain: Boolean)

/** What the catalog holds for the snapshot: present photos whose effective verdict is photo. */
data class LibraryContents(val photos: List<PhotoSummary>, val folders: List<FolderNode>, val trackedFolders: List<TrackedFolder>)

/** One committed catalog transaction's changes, with the values the snapshot needs. Later
 *  features add fields with empty defaults. */
data class ChangeSet(
    val photosAdded: List<PhotoSummary> = emptyList(),
    val photosChanged: List<PhotoSummary> = emptyList(),
    val foldersPut: List<FolderNode> = emptyList(),        // new rows and rows whose parent link changed
    val trackedFoldersAdded: List<TrackedFolder> = emptyList(),
    val skippedItemsReplaced: Boolean = false,
    val appState: AppState? = null,                        // set when the transaction changed it
)

/** Immutable. [version] 0 is the empty snapshot before loading; each publication adds 1. */
data class LibrarySnapshot(
    val version: Long,
    val photos: Map<PhotoId, PhotoSummary>,
    val folders: Map<FolderId, FolderNode>,
    val trackedFolders: List<TrackedFolder>,  // ordered by id
) { companion object { val EMPTY: LibrarySnapshot } }
```

#### `photopher.core.tracking`

```kotlin
/** A folder offered on Welcome: where it is, its filled-in name and the drive it was checked on. */
data class Suggestion(val kind: KnownFolderKind, val path: Path, val name: String, val drive: DriveDetails)

/** A folder to record as tracked. */
data class NewTrackedFolder(
    val drive: DriveDetails, val path: String, val name: String, val nameKey: String,
    val reachedByOuter: Boolean, val addedAtMillis: Long,
)

object NameRules {
    const val MAX_LENGTH = 40          // code points
    /** Comparison key: end whitespace dropped, then upper-cased and lower-cased with Locale.ROOT. */
    fun nameKey(text: String): String
    /** [text] with end whitespace dropped and cut to [MAX_LENGTH] code points. */
    fun fit(text: String): String
}
```

`checkFolderName` and `NameCheck` come with F06.

#### `photopher.core.grouping`

```kotlin
/** One group tile. [collage] holds 1 to 4 photo IDs in collage order. [place] is the folder's full path. */
data class GroupTile(val trackedFolder: TrackedFolderId, val name: String, val photoCount: Int, val collage: List<PhotoId>, val place: String)

/** What one level of My photos shows. At the folder top level [photos] is empty. */
data class GroupLevel(val tiles: List<GroupTile>, val photos: List<PhotoId>)

/** Pure. One instance per UI locale. */
class Grouping(private val nameOrder: Comparator<String>) {
    /** The top level shown by Folder. */
    fun folderTopLevel(snapshot: LibrarySnapshot): GroupLevel
    companion object { fun nameOrderFor(locale: Locale): Comparator<String> }  // Collator, SECONDARY
}
```

`level(snapshot, showBy, key)` arrives with F03 and F07. They add a place parameter; the output
shape stays `GroupLevel`.

#### `photopher.core.appearance`

```kotlin
data class Appearance(val highContrast: Boolean, val largerText: Boolean, val fewerAnimations: Boolean) {
    companion object { val DEFAULT = Appearance(highContrast = false, largerText = false, fewerAnimations = false) }
}
```

#### Port changes (`Ports.kt`)

```kotlin
interface CatalogWriter {
    /** Every committed transaction's change set, emitted on the writer context after the commit, in
     *  commit order; buffer 64, suspends the writing call when full; never dropped while collected. */
    val changes: SharedFlow<ChangeSet>

    /** One transaction: for each item, its folder chain from [chainFrom] (the tracked folder's path, same
     *  drive) down to the item's folder, with parent links (5.3), then the row (insert, or update in place
     *  keeping ID and choice). Photo IDs in the items' order. DiskFull changes nothing.
     *  @throws IllegalArgumentException when an item's folder is not [chainFrom] or inside it */
    suspend fun putImagesAt(chainFrom: String, items: List<ImageAtLocation>): SaveResult<List<PhotoId>>

    /** One transaction: drive rows (insert, or refresh the label), tracked-folder rows, and when
     *  [completingWelcome] the app state's Welcome flag set and started-again cleared. IDs in order. */
    suspend fun addTrackedFolders(folders: List<NewTrackedFolder>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>>

    /** Sets Welcome completed and clears started-again, alone. */
    suspend fun completeWelcome(): SaveResult<Unit>

    /** One transaction: deletes the skipped items on [drive] whose path key [under] covers, except those
     *  covered by any of [except], then inserts [items] with [foundAtMillis]. */
    suspend fun replaceSkippedItems(
        drive: DriveIdentity, under: String, except: List<String>, items: List<SkippedItem>, foundAtMillis: Long,
    ): SaveResult<Unit>
}

interface CatalogReader {
    // existing: image(id), storedFilesIn(drive, folderPath)
    suspend fun loadLibrary(): LibraryContents
    suspend fun trackedFolders(): List<TrackedFolder>      // ordered by id
    suspend fun appState(): AppState
}

interface ThumbnailStore {
    // existing members unchanged
    /** The photo IDs each committed preview transaction stored, emitted on the writer context after the
     *  commit; buffer 64, suspends when full. Nothing is emitted for DiskFull. */
    val stored: SharedFlow<Set<PhotoId>>
}
```

- `putImageAt` (single item) is **removed**. Only the skeleton used it, and it wrote folders with no
  parent.
- `putImagesAt(items)` is replaced by the form above.

#### `photopher.core.concurrency.AppDispatchers`

It gains `val library: CoroutineDispatcher`:
- the snapshot's one mutator context, `Dispatchers.IO.limitedParallelism(1)`;
- placed after `writer` in the constructor, so the order is `AppDispatchers(io, cpu, writer, library, ai)`.

### 3.3 services

```kotlin
package photopher.services.tracking

/** What Welcome needs of tracking. */
interface FolderTracking {
    suspend fun suggestions(): List<Suggestion>
    /** Tracks [chosen] in one catalog transaction (with the Welcome flag when [completingWelcome]),
     *  then adds them to the allowed places, before returning. DiskFull changes nothing. */
    suspend fun addSuggested(chosen: List<Suggestion>, completingWelcome: Boolean): SaveResult<List<TrackedFolderId>>
}

/** The allowed places, swapped atomically. Only Tracking is given this type; everyone else gets the
 *  read-only [AllowedPlaces] port. Thread-safe. */
class AllowedPlaceSet(pathKeys: PathKeyPolicy) : AllowedPlaces {
    override fun allows(path: Path): Boolean
    fun replaceAll(paths: Collection<Path>)
    fun add(paths: Collection<Path>)
}

class Tracking(
    knownFolders: KnownFolders, files: FileSystemPort, drives: DriveInfo,
    catalogReader: CatalogReader, catalogWriter: CatalogWriter,
    allowed: AllowedPlaceSet, pathKeys: PathKeyPolicy, clock: Clock, io: CoroutineDispatcher,
) : FolderTracking {
    /** Loads every tracked folder's path into [allowed]. Called once at start-up, before any read. */
    suspend fun loadAllowedPlaces()
}
```

`Tracking` owns the detached check scope of D34 (`CoroutineScope(SupervisorJob() + io)`). It lives as
long as the app and is never cancelled: a blocked check left in it ends when its system call returns.

Internal pieces of Tracking:
- `SuggestionRule`: pure; known folders and sync roots in, kept folders out (sync-root drop,
  duplicates).
- `SuggestionNamer`: pure; names, clash suffixes, the 40 limit.
- `ReachedByOuter`: works out the flag from attributes.

```kotlin
package photopher.services.welcome

interface WelcomeActions {
    /** Tracks [chosen] (not empty) and completes Welcome in one transaction, then sends FirstScan. */
    suspend fun complete(chosen: List<Suggestion>): SaveResult<Unit>
    /** Completes Welcome with nothing tracked. Sends nothing. */
    suspend fun skip(): SaveResult<Unit>
}

class Welcome(tracking: FolderTracking, catalogReader: CatalogReader, catalogWriter: CatalogWriter, lockJobs: LockJobs) : WelcomeActions {
    suspend fun isCompleted(): Boolean
}
```

```kotlin
package photopher.services.work

/** The scan lock. It owns the lock-job channel (unlimited), so it is also the send side. */
class WorkQueue(
    runners: List<JobRunner>, clock: Clock,
    reportProblem: (String) -> Unit = { System.err.println(it) },
) : LockJobs {
    val lockState: StateFlow<LockState>
    /** Replay 0, buffer 16. */
    val outcomes: SharedFlow<LockOutcome>
    /** Accepts [job]. When the lock is Idle it becomes Locked(job.kind, 0, 0, now) before this returns. Never suspends for long. */
    override suspend fun send(job: LockJob)
    /** Starts taking jobs in [scope]; returns the taking coroutine's Job. Call once. */
    fun start(scope: CoroutineScope): Job
}
```

```kotlin
package photopher.services.scan

data class ScanRoot(val path: Path, val drive: DriveIdentity, val trackedFolder: TrackedFolderId)   // gains trackedFolder

/** The on-demand probe. */
class Reachability(files: FileSystemPort, drives: DriveInfo) {
    /** REACHABLE when attributes(root.path) is a DIRECTORY entry and driveAt(root.path) has root.drive. Runs on the caller's context. */
    suspend fun probe(root: ScanRoot): RootState
}

class Scanner(
    pipeline: ScanPipeline, reachability: Reachability,
    catalogReader: CatalogReader, catalogWriter: CatalogWriter, clock: Clock,
    reportProblem: (String) -> Unit = { System.err.println(it) },
) : JobRunner {
    override val kinds: Set<LockKind>  // FIRST_SCAN
    suspend fun reconcile(scope: ScanScope, progress: LockProgress): ScanResult
    override suspend fun run(job: LockJob, progress: LockProgress): JobResult
}
```

Pipeline changes (same classes and stages):
- `ScanPipeline.run(scope: ScanScope, rootCheck: RootCheck = RootCheck.ALWAYS_REACHABLE, progress: ProgressSink = ProgressSink.NONE)`.
  `progress` is last, so a trailing lambda is the progress sink. Callers that pass both name both.
- `fun interface RootCheck { suspend fun stillReachable(root: ScanRoot): Boolean }`.
- `PipelineSummary` gains `dropped: Int = 0` (the final value of the progress count below) and a
  computed `val decided: Int get() = walk.unchanged + rowsWritten + dropped`. This is the final
  `decided` the Scanner adds up (4.7 item 4). It equals the last `PipelineProgress.decided`, but it
  is read under the counter's lock, so it never depends on the order snapshots arrive in.
- `PipelineResult.Finished` gains `skipped: List<SkippedItem> = emptyList()`,
  `goneRoots: Set<TrackedFolderId> = emptySet()` and `refused: Int = 0`.
- `PipelineProgress` gains `dropped: Int = 0`: files found and then decided without a row (damaged,
  skipped, absent at read). It also gains a **new** computed property, `val decided: Int get() = unchanged + written + dropped`.
- `PipelineResult.Finished` also gains `inserted: Int = 0`: rows actually inserted by committed
  batches. A NEW file that is later found damaged is not counted.
- `walkOnly` and `processOnly` keep their signatures.
- `internal class MonotonicProgress(target: LockProgress) : LockProgress` in `photopher.services.scan`,
  used by `Scanner`: the atomic monotonic merge of D32 (`update(done, aboutTotal)` under one lock,
  forwarding to `target` only when the merged value changed). Tested on its own (12.2).

```kotlin
package photopher.services.library

class Library(
    catalogReader: CatalogReader, changes: SharedFlow<ChangeSet>, lockState: StateFlow<LockState>, dispatcher: CoroutineDispatcher,
) {
    val snapshot: StateFlow<LibrarySnapshot>   // EMPTY until start
    /** Loads from the catalog, subscribes to [changes], then returns; collecting continues in [scope]
     *  on [dispatcher]. A change set emitted after start returns is never missed. Call once. */
    suspend fun start(scope: CoroutineScope)
}
```

Internal:
- `WorkingModel` (mutable maps).
- `PublicationThrottle`, a pure class tested on its own (12.2), internal to `photopher.services.library`.
  The caller supplies the times (coroutine time; `testScheduler.currentTime` in tests). It holds no
  state: `Library` keeps the last publication time, whether a publication is scheduled, and whether
  anything changed since the last publication.

```kotlin
internal sealed interface PublishDecision {
    data object PublishNow : PublishDecision            // a scheduled publication, if any, is cancelled
    data class ScheduleAt(val atMillis: Long) : PublishDecision
    data object NoAction : PublishDecision
}

internal class PublicationThrottle(private val intervalMillis: Long = 300) {
    /** After a change set changed the model. */
    fun onChange(nowMillis: Long, lastPublishedAtMillis: Long, locked: Boolean, scheduled: Boolean): PublishDecision
    /** When the lock goes from Locked to Idle. */
    fun onLockEnded(changedSincePublication: Boolean): PublishDecision
}
```

  - `onChange`: not locked → `PublishNow`; locked and `now - last >= interval` → `PublishNow`;
    locked, sooner, and `scheduled` → `NoAction` (the change joins it); otherwise
    `ScheduleAt(last + interval)`.
  - `onLockEnded`: `changedSincePublication` → `PublishNow`; otherwise `NoAction`.

### 3.4 data

- **`CatalogDb`** implements the new reader and writer members.
  - `changes` is a `MutableSharedFlow<ChangeSet>(replay = 0, extraBufferCapacity = 64)`, emitted
    with `emit` on the writer context after each commit.
  - `GENERATION` becomes **2**.
- **`ThumbStore`**: `stored` works the same way, after `put` and `putAll` commits.
  - Its `GENERATION` stays 1: its schema is unchanged.
  - It is emptied by the catalog's new identity anyway.

### 3.5 platform

```kotlin
package photopher.platform.files
object PlatformFiles {
    /** The guarded file port. */
    fun forOs(os: OsFamily, io: CoroutineDispatcher, allowed: AllowedPlaces, probe: OnlineOnlyProbe = onlineOnlyProbe(os)): FileSystemPort
    fun onlineOnlyProbe(os: OsFamily): OnlineOnlyProbe
    fun rawAttributeReader(os: OsFamily): RawAttributeReader   // unchanged
}

package photopher.platform
object PlatformPorts {
    fun drives(os: OsFamily, io: CoroutineDispatcher): DriveInfo
    fun knownFolders(os: OsFamily, io: CoroutineDispatcher, env: (String) -> String?, userHome: String): KnownFolders
}
```

Internal pieces:

| Piece | Package | Role |
|---|---|---|
| `LocalFiles` | `files` | `internal class LocalFiles(lister: Lister, io: CoroutineDispatcher, allowed: AllowedPlaces, probe: OnlineOnlyProbe, maxReadBytes: Long = Int.MAX_VALUE - 8L)`. `allowed` and `probe` have **no defaults**: a default that let everything through would switch the guard off silently. Existing callers pass them (14). Does the guard (4.3). |
| `PlaceGuard` | `files` | Guard steps 1 and 2. |
| `WindowsOnlineOnlyProbe` | `files` | The bit rule. |
| `PortableOnlineOnlyProbe` | `files` | Always false. |
| `SystemLibraries` | `windows` | `kernel32`, `shell32` and `ole32` lookups (D19). |
| `WindowsDrives` | `windows` | `GetVolumePathNameW` and `GetVolumeInformationW`. |
| `WindowsKnownFolders` | `windows` | `SHGetKnownFolderPath` and `CoTaskMemFree`, plus the environment for sync roots. |
| `PortableDrives` | `platform` | The portable stub for drives. |
| `PortableKnownFolders` | `platform` | `~/Pictures`, `~/Desktop`, `~/Downloads`; no sync roots. |

### 3.6 ui

```kotlin
package photopher.ui.app
/** Everything the window content needs, built by the composition root. */
data class UiParts(
    val tracking: FolderTracking, val welcome: WelcomeActions,
    val lockState: StateFlow<LockState>, val snapshot: StateFlow<LibrarySnapshot>,
    val previews: ThumbnailStore, val dispatchers: AppDispatchers, val clock: Clock,
    val startOnWelcome: Boolean,
)
@Composable fun PhotopherApp(parts: UiParts, appearance: Appearance)

sealed interface WindowScreen { data object Welcome : WindowScreen; data object MyPhotos : WindowScreen }
/** Main thread only. leaveWelcome() moves Welcome to MyPhotos once; it is never undone and does nothing on MyPhotos. */
class WindowScreenState(startOnWelcome: Boolean) { val screen: StateFlow<WindowScreen>; fun leaveWelcome() }
```

```kotlin
package photopher.ui.shell
sealed interface LockOverlay {
    data object None : LockOverlay
    data object BusySign : LockOverlay
    /** [fraction] in 0..1 (0 when aboutTotal is 0); [count] null while aboutTotal is 0. */
    data class Panel(val kind: LockKind, val fraction: Float, val count: ProgressCount?) : LockOverlay
}
data class ProgressCount(val done: Int, val aboutTotal: Int)

class ShellState(lockState: StateFlow<LockState>, clock: Clock, scope: CoroutineScope) {
    val overlay: StateFlow<LockOverlay>
    val locked: StateFlow<Boolean>
}

/** Pure rule: during a lock no input is allowed. Later dialogs that work over a lock extend it. */
object InputGate { fun allows(lock: LockState): Boolean }
fun Modifier.inputGate(locked: Boolean): Modifier   // consumes every pointer event in the initial pass while locked
```

```kotlin
package photopher.ui.welcome
data class WelcomeRow(val suggestion: Suggestion, val ticked: Boolean)
sealed interface WelcomeView {
    data object Loading : WelcomeView
    data class Ready(val rows: List<WelcomeRow>) : WelcomeView {
        val tickedCount: Int
        val mainButtonEnabled: Boolean   // tickedCount > 0
        val hasSuggestions: Boolean      // rows not empty
    }
}
class WelcomeState(tracking: FolderTracking, actions: WelcomeActions, onFinished: () -> Unit, scope: CoroutineScope,
                   reportProblem: (String) -> Unit = { System.err.println(it) }) {
    val view: StateFlow<WelcomeView>
    fun load()                      // idempotent
    fun toggle(path: Path)
    fun lookForPhotos()             // does nothing while no row is ticked (no call, view unchanged)
    fun notNow()
}
```

`WelcomeState` failure handling (D36). "Caught" below means an `Exception` other than
`CancellationException`, or a `LinkageError`; anything else propagates unchanged.
- `load()`: a caught throwable from `tracking.suggestions()` sets `view` to `Ready(emptyList())` and
  calls `reportProblem` once with `"Photopher could not find the folders to suggest: "` followed by
  the throwable's `toString()`. A later `load()` still does nothing.
- `lookForPhotos()` / `notNow()`: a caught throwable from `actions.complete(...)` or `actions.skip()`
  leaves `view` as it was, does not call `onFinished`, ends the "saving" guard (D28) so a later
  press saves again, and calls `reportProblem` once with `"Photopher could not save: "` followed by
  the throwable's `toString()`.
- KDoc on the class states both.

```kotlin
package photopher.ui.browse
sealed interface BrowseView {
    data object Loading : BrowseView
    data object NoFolders : BrowseView
    data object StillLooking : BrowseView
    data object NothingFound : BrowseView
    data class Tiles(val tiles: List<GroupTile>, val soFar: Boolean) : BrowseView
}
class BrowseState(snapshot: StateFlow<LibrarySnapshot>, lockState: StateFlow<LockState>, grouping: Grouping,
                  cpu: CoroutineDispatcher, scope: CoroutineScope) {
    val view: StateFlow<BrowseView>
}
```

How `view` is chosen. `level` is the grouping result of the latest snapshot whose computation has
finished; it is recomputed only when the snapshot's version changes, while a lock change only
re-picks the view from the stored `level`.

| Condition (first match wins) | `view` |
|---|---|
| snapshot version 0, or no computation finished yet | `Loading` (the initial value) |
| `level.tiles` not empty | `Tiles(tiles, soFar = lock is Locked)` |
| lock is `Locked` | `StillLooking`, **whether or not tracked folders exist yet** |
| no tracked folders | `NoFolders` |
| otherwise | `NothingFound` |

The third row covers the moment after Welcome: the lock is on (D31) before the library has published
the new tracked folders, and "No photos yet." must not flash then. In production version 0 is never
seen, because `Library.start` publishes version 1 before the UI exists.

```kotlin

fun interface PreviewDecoder { suspend fun decode(jpeg: ByteArray): ImageBitmap? }
/** Decodes on [cpu] with Image.makeFromEncoded(...).toComposeImageBitmap(); bytes Skia can't decode
 *  (IllegalArgumentException) give null. */
class SkiaPreviewDecoder(cpu: CoroutineDispatcher) : PreviewDecoder

class ThumbCache(store: ThumbnailStore, decoder: PreviewDecoder, io: CoroutineDispatcher, maxBytes: Long = 64L * 1024 * 1024) {
    /** The decoded preview if in memory, without loading. Thread-safe. */
    fun cached(id: PhotoId): ImageBitmap?
    /** The preview: from memory; else read on IO and decoded; when none is stored yet, suspends until
     *  the store's `stored` names [id], then loads. Cancelling the caller cancels the load. */
    suspend fun preview(id: PhotoId): ImageBitmap?
}
```

`preview` returns null only when the decoder can't decode the stored bytes. The failure is **not
remembered**: nothing goes into memory, and a later `preview(id)` call reads the store and decodes
again (null again unless the stored bytes changed). One call does not retry or wait on `stored` after
a failed decode. The cell keeps the not-ready fill.

Strings: `photopher.ui.strings.Res` (generated) and `object Formats { fun count(value: Int, locale: Locale = Locale.getDefault()): String }`,
which formats integers with the locale's grouping separators.

The theme and kit packages are in section 7.

### 3.7 app-shared

- **`AppRoot`** becomes the full composition root (4.10).

```kotlin
package photopher.app

/** The platform pieces the root wires; tests pass fakes. [files] builds the guarded port for the given places. */
data class PlatformParts(
    val files: (AllowedPlaces) -> FileSystemPort,
    val drives: DriveInfo,
    val knownFolders: KnownFolders,
)

class AppRoot(
    dirs: AppDirs, dispatchers: AppDispatchers, pathKeys: PathKeyPolicy, openers: RootOpeners, platform: PlatformParts,
) : AutoCloseable {
    /** Opens the stores, wires everything and starts the library and the work queue in [appScope] (4.10).
     *  A catalog read that fails after the stores opened closes them and gives Failed(CatalogUnusable) (D37). */
    suspend fun open(appScope: CoroutineScope): RootOpenResult
    override fun close()
}

sealed interface RootOpenResult {
    data class Opened(val parts: UiParts) : RootOpenResult
    data class Failed(val problem: StartProblem) : RootOpenResult
}
```

  - The launcher builds the production `PlatformParts` from
    `{ allowed -> PlatformFiles.forOs(os, io, allowed) }`, `PlatformPorts.drives(os, io)` and
    `PlatformPorts.knownFolders(os, io, System::getenv, userHome)`, and calls `open` inside
    `runBlocking`.
- **`StartProblem`** moves to `photopher.app.start`, unchanged.
- **`StartProblemScreen`** (a thin composable from kit text) shows it.
- **`ScanWiring.build`** gains `drives: DriveInfo`. `ScanAssembly` gains `scanner: Scanner`.

---

## 4. Behaviour

### 4.1 Suggestions (Tracking.suggestions)

On IO:
1. `known = knownFolders.suggested()` and
   `syncKeys = syncRoots().map { pathKeys.keyOf(it.toString()) }`. Path keys throughout are
   `pathKeys.keyOf(path.toString())`. The `suggested()` call is started in Tracking's detached scope
   and given 2 s (D34): if it has not completed by then, return no suggestions.
2. Drop a known folder whose path key **equals** a sync-root key. Only equality counts: a folder
   inside a sync root is kept.
3. Drop a known folder whose path key equals an earlier kept one (D12).
4. For each remaining folder (checked in parallel, each in its own `async` in Tracking's detached
   scope, all against one shared 2 s deadline per D34; at the deadline only checks whose
   `isCompleted` is true are read; results are kept in Pictures, Desktop, Downloads order):
   - keep it only if `files.attributes(path)` is `Ok` with `kind == DIRECTORY` (not `LINK`, not
     `FILE`), and `drives.driveAt(path)` is not null (D11);
   - a check that times out drops the folder;
   - `onlineOnly` does not matter here.
5. Names (D10):
   - `base = NameRules.fit(path.fileName?.toString() ?: path.toString().trimEnd('\\', '/'))`;
   - the taken keys are `NameRules.nameKey` of every tracked folder's name (`catalogReader.trackedFolders()`)
     plus the names already given to earlier suggestions;
   - while `nameKey(candidate)` is taken, try `fit(base cut so that base + suffix ≤ 40) + " (n)"`
     for n = 2, 3, …
6. Return `Suggestion(kind, path, name, drive)` in order.

`attributes` is the only file call, and it is unguarded. Nothing is opened.

### 4.2 Tracking the chosen folders (Tracking.addSuggested)

1. For each chosen suggestion `c` (in the order given):
   - `nameKey = NameRules.nameKey(c.name)`;
   - `reachedByOuter` per D13: find the innermost folder `u` among the existing tracked folders and
     the other chosen suggestions on the **same drive identity** whose path key covers `c`'s path key
     and is not equal to it;
   - if there is none, the flag is false;
   - otherwise, for each folder from just below `u` down to and including `c.path`, call
     `files.attributes`. If any result is not `Ok`, or is `hidden` or `system`, the flag is false.
     Otherwise it is true.
2. Call `catalogWriter.addTrackedFolders(folders, completingWelcome)`, with
   `addedAtMillis = clock.now().toEpochMilli()`.
   - `DiskFull` returns `DiskFull`, and `allowed` is unchanged.
3. On `Ok(ids)`: `allowed.add(chosen paths)`, **then** return `Ok(ids)`. This happens after the
   commit and before the caller can send a job.

Precondition: the names are unique by key among the chosen and the tracked folders, which
`suggestions()` guarantees. A clash makes the writer throw (UNIQUE `name_key`).

### 4.3 The C-Files guard (LocalFiles)

**`read(path)`:**
1. `require(path.isAbsolute && path == path.normalize())`. This is `IllegalArgumentException`: a
   programming error.
2. If `allowed.allows(path)` is false, return `Refused`. The lister is not asked.
3. `entry = lister.entry(path)`:
   - `Absent` → `Absent`, `NotAllowed` → `NotAllowed`, `Failed` → `Failed`;
   - kind `LINK` → `Absent`;
   - `probe.isOnlineOnly(path, kind, raw bits)` → `Absent`;
   - size above `maxReadBytes` → `Failed("too large to read")`.
4. `Files.readAllBytes(path)`, with the existing exception mapping.

**`list(dir)`:**
1. The same step 1.
2. The same step 2, giving `ListResult.Refused`.
3. `lister.entry(dir)`:
   - `Absent`, `NotAllowed` and `Failed` map across;
   - `LINK` → `Absent`;
   - `FILE` → `Absent`, and nothing is listed: the folder is no longer there as a folder. For a
     root, the walker's `rootCheck` then finds it unreachable, as `Reachability` treats a file;
   - `kind == DIRECTORY` and online-only → `OnlineOnlyFolder`, and the folder is not listed (D17);
   - a drive top keeps the existing special case (`attributes` reports it as a directory).
4. List it. Every entry gets `onlineOnly = probe.isOnlineOnly(dir.resolve(name), kind, raw bits)`.

**`attributes(path)`:** no guard. It reads the entry, as before, and sets `onlineOnly` with the
probe.

**WindowsOnlineOnlyProbe:**
- `bits == null` → false;
- `FILE`: true when the bits contain any of `RECALL_ON_DATA_ACCESS` (0x400000), `RECALL_ON_OPEN`
  (0x40000) or `OFFLINE` (0x1000);
- `DIRECTORY`: true when they contain `RECALL_ON_DATA_ACCESS`;
- `LINK` → false.

### 4.4 Drives and known folders (Windows)

**`WindowsDrives.driveAt(path)`**, on IO:
1. `GetVolumePathNameW(path, buf, 32768)` gives the volume root. A return of 0 gives null. The
   path is passed as given; the long-path limit is in the KDoc (D35).
2. `GetVolumeInformationW(root, labelBuf, 261, &serial, null, null, null, 0)`. A return of 0 gives
   null.
3. Identity: `"%08X".format(serial unsigned)`. Label: the buffer's text, or null when empty.

**`WindowsKnownFolders.suggested()`:** for each kind in order:
- call `SHGetKnownFolderPath(&FOLDERID, KF_FLAG_DONT_VERIFY (0x00004000), null, &out)`, so the
  call does not check that the folder exists (which could block on a network share; existence is
  C-Tracking's check). The folder ID is passed as a pointer to a
  16-byte GUID struct;
- a non-zero HRESULT leaves that kind out;
- the string is read, then always freed with `CoTaskMemFree(out)`;
- the path is made absolute and normalised.

The GUIDs:

| Kind | GUID |
|---|---|
| Pictures | `{33E28130-4E1E-4676-835A-98395C3BC3BB}` |
| Desktop | `{B4BFCC3A-DB2C-424C-B029-7FE99A87C641}` |
| Downloads | `{374DE290-123F-4565-9164-39C4925E467B}` |

Write them as numeric `Data1..Data4` fields, not as hyphenated strings.

**`syncRoots()`** reads `OneDrive`, `OneDriveConsumer` and `OneDriveCommercial` through the injected
`env`. Blank values and values that are not absolute paths are dropped. The rest are normalised and
deduplicated.

**Portable stubs:**
- `PortableDrives.driveAt` gives `DriveDetails(DriveIdentity("root:" + path.root), null)`, or null
  when `path.root` is null.
- `PortableKnownFolders` gives `userHome/Pictures`, `Desktop` and `Downloads`, with no sync roots.

### 4.5 Welcome (services)

- **`isCompleted()`** = `catalogReader.appState().welcomeCompleted`.
- **`complete(chosen)`:**
  1. `require(chosen.isNotEmpty())`.
  2. `tracking.addSuggested(chosen, completingWelcome = true)`. `DiskFull` → return `DiskFull`, and
     nothing is sent.
  3. `Ok(ids)` → `lockJobs.send(LockJob.FirstScan(ids))` → `Ok(Unit)`.
- **`skip()`** = `catalogWriter.completeWelcome()`. Nothing is sent.
- **Closing the window on Welcome** calls nothing, so nothing is written.
- `Welcome` itself catches nothing: an exception from `addSuggested`, `completeWelcome` or `send`
  reaches the caller, and `WelcomeState` handles it (3.6, D36).

### 4.6 Work queue

The work queue owns an unlimited `Channel<LockJob>` and a count of accepted jobs not yet ended
(`pending`, guarded by one lock).

- **`send(job)` (D31).** Under the lock:
  1. `pending += 1`;
  2. if `lockState` is `Idle`, set `lockState = Locked(job.kind, 0, 0, clock.now())`;
  3. `trySend` the job to the channel (it never fails on an unlimited channel).

  It returns only after this, so a caller that sent a job sees `Locked` at once.
- **`start(scope)`** launches one coroutine that loops `for (job in channel)`.
- **Per job:**
  1. Find the runner whose `kinds` contains `job.kind`. If there is none, report a problem and end
     the job as below with `JobStopped(job, UNEXPECTED)`.
  2. Set `lockState = Locked(job.kind, 0, 0, startedAt)`. `startedAt` is kept from the lock
     already on: the accept time for the first job, or the previous job's end for a queued one.
  3. Call `runner.run(job, progress)`. `progress.update(done, aboutTotal)` sets
     `lockState = locked.copy(done = done, aboutTotal = aboutTotal)`. The scanner already merges
     monotonically (D32), so the work queue just stores the values.
  4. Result:
     - `Done(r)` → `Finished(job, r)`;
     - `DiskFull` → `JobStopped(job, DISK_FULL)` and the problem is reported;
     - any exception except `CancellationException` → `JobStopped(job, UNEXPECTED)` and the problem
       is reported, with the exception's class and message.
  5. **Order at the end:** under the lock, `pending -= 1`. If `pending == 0`, set
     `lockState = Idle`; otherwise the lock stays on as `Locked(kind, 0, 0, clock.now())`. Then
     `outcomes.emit(outcome)`. So the lock ends before the outcome whenever no other job is waiting.
- **Cancellation:**
  - `lockState` returns to `Idle` in a `finally`;
  - no outcome is emitted, and the exception is rethrown;
  - jobs still queued are not run.
- **The next job** starts only after the previous one has ended.
- **No `LockJobChannel`.** C-Root passes the work queue itself as `LockJobs` to `Welcome`.

### 4.7 Scanner

**`run(job, progress)`:**
1. `FirstScan(folders)` → `trackedFolders()` filtered to `folders` in the **job's order**. IDs with
   no row are left out.
2. Roots: `ScanRoot(Path.of(t.path), t.drive, t.id)`.
3. `reconcile(ScanScope(roots), progress)`:
   - `Finished(r)` → `Done(r)`;
   - `StoppedDiskFull` → `DiskFull`.

**`reconcile(scope, progress)`.** For each root in order:

1. **Probe.**
   - `UNREACHABLE` → add the root to `unreachable`, write nothing, and move to the next root.
2. **Run the pipeline** over `ScanScope(listOf(root))`, with:
   - a sink that maps `PipelineProgress` to `merged.update(doneBefore + p.decided, totalBefore + p.found)`,
     where `doneBefore` and `totalBefore` are the sums over finished roots, and
     `merged = MonotonicProgress(progress)` is created once per `reconcile` (D32). Snapshots may
     arrive out of order from `SummaryCounter`, which reports outside its own lock; the merge makes
     that harmless;
   - `rootCheck` = `reachability.probe(root) == REACHABLE`.
3. **Pipeline result:**
   - `StoppedDiskFull` → return `StoppedDiskFull` at once, with no further roots and no skipped
     write.
   - The root in `goneRoots` → add it to `goneDuringScan`, write no skipped items, and go to the
     next root.
   - Otherwise:
     - probe again (D16). If unreachable, add the root to `goneDuringScan` and write nothing;
     - else call `replaceSkippedItems(root.drive, root.path.toString(), except, skipped, clock.now().toEpochMilli())`.
       `except` = the paths of tracked folders on the same drive, strictly inside this root, with
       `reachedByOuter == false`;
     - `DiskFull` → return `StoppedDiskFull`.
4. **Totals.** Add `summary.walk.found` to `totalBefore` and `summary.decided` (3.3) to
   `doneBefore`, from the pipeline's final summary. For a root that went away mid-scan, `decided < found`, and that gap stays: from
   then on `done` stays behind `aboutTotal` by that root's undecided files until the lock ends.
   This is accepted. The panel then ends short of full, and the lock still ends.
5. **Refusals.** If the pipeline's `refused > 0`, call `reportProblem` once per root, naming the
   count and the root ("a scan met N refused reads under …; this is a bug").

**Result:** `Finished(unreachable, goneDuringScan, newPhotos, skippedItems)`.
- `newPhotos` is the sum of the pipeline's `inserted`: rows **actually inserted** by committed
  catalog batches (items whose location had no stored row when the batch was written). A NEW file
  found damaged, or dropped later, is not counted.
- `skippedItems` counts the items written.

**Cancellation** propagates. Committed batches stay, and the skipped write of the root in progress
does not happen.

**Walker rules** (inside `Walker`, below and at the root). A root's listing:

| Result | What happens |
|---|---|
| `Listed` | Walk. |
| `OnlineOnlyFolder` | Nothing is listed. No skipped item. The walk counts as finished (its skipped list is empty). |
| `Absent` | `rootCheck`: unreachable → `goneRoots`. Reachable → finished, with nothing found. |
| `NotAllowed`, `Failed` or `Refused` | Skipped `FOLDER`, `NOT_ALLOWED`. `Refused` also adds 1 to `refused`. |

For each entry of a listed folder:

| Entry | What happens |
|---|---|
| `LINK` | Passed by (as now). |
| `DIRECTORY` with `hidden` or `system` | Not entered, not counted, no skipped item. |
| `DIRECTORY` with `onlineOnly` | Not listed, no skipped item. |
| Other `DIRECTORY` | Pushed on the stack. When listed: `NotAllowed`, `Failed` or `Refused` gives a skipped `FOLDER` `NOT_ALLOWED` (and `refused += 1` for `Refused`). `Absent` is ignored (it went). `OnlineOnlyFolder` is ignored. |
| `FILE` with `onlineOnly` | Passed by: not found, not counted. |
| `FILE` that is a candidate (`SupportedFiles.isCandidate`) | Found (`found += 1`), compared and sent on as now. |
| Other `FILE` | Passed by (counted as other type, as now). |

The root itself is always listed, whatever its hidden or system flags.

**Reader results:**

| Read result | Outcome |
|---|---|
| `Ok` | Processed. |
| `Absent` | Dropped. No row, no skipped item. |
| `NotAllowed` | Skipped `FILE` `NOT_ALLOWED`. |
| `Refused` | Skipped `FILE` `NOT_ALLOWED`, and `refused += 1`. |
| `Failed` | `rootCheck`: unreachable → stop this root. The walker and readers are cancelled, files in flight are dropped, the root is put in `goneRoots`, and anything still to be written is not written. Reachable → skipped `FILE` `NOT_ALLOWED` (D15). |

**Processors.** `Damaged` from details, decode or render → skipped `FILE` `DAMAGED`, no row.

**Counts.** Every dropped or skipped file adds 1 to `dropped`. `walk.foldersNotListed` counts every
`list` call, root or below, whose result is not `Listed`, whatever happens next (so an `Absent` root
that `rootCheck` finds reachable still counts 1). Folders never asked to list (hidden, system or
online-only entries) are not counted.

**Batch writer.** It calls `putImagesAt(chainFrom = root.path.toString(), items)`, then
`previews.putAll`, as now.

**Progress invariants** (what the lock sees, after `MonotonicProgress`):
- `aboutTotal` never decreases;
- `done` never decreases and never exceeds `aboutTotal`;
- after a root finishes normally, its `decided == found`.

### 4.8 Library

**`start(scope)`:**
1. `contents = catalogReader.loadLibrary()`.
2. Build the working model and publish version 1. This **is** a publication: its time is the
   first "last publication time" for the 300 ms rule.
3. Launch on `dispatcher` a collector of `changes` that is **subscribed before `start` returns**
   (use `onSubscription` to complete a signal that `start` awaits).
4. Launch a collector of `lockState`.

**Applying a change set** (on `dispatcher`), with no catalog read:
- `photosAdded` and `photosChanged`: put the summary under its ID;
- `foldersPut`: put the node under its ID (replacing the parent link);
- `trackedFoldersAdded`: put it under its ID;
- other fields: nothing for F02.

**Publishing** copies the working model into a new `LibrarySnapshot(version + 1, …)`, with tracked
folders sorted by ID. Rules:
- **Idle:** publish after each change set that changed the model.
- **Locked:**
  - if at least 300 ms have passed since the last publication, publish now;
  - otherwise schedule one publication at `last + 300 ms`, unless one is already scheduled;
  - more change sets before then join that publication.
- **Lock ends** (`Locked` → `Idle`): if anything changed since the last publication, publish at
  once and cancel any scheduled publication.

The decision of each step is `PublicationThrottle`'s (3.3). `Library` applies it and runs the
scheduled publication with `delay` on its dispatcher. Time is coroutine time, so tests run it in
virtual time.

### 4.9 Grouping: folder top level

**Inputs:** `snapshot`. Comparisons use path keys and drive identity.

1. **Top-level tracked folders:** `t` is top level if `!t.reachedByOuter`, or if no other tracked
   folder on the same drive covers `t.pathKey` (with `covers`, not equal). Every `covers` call here
   uses its default separator, `File.separatorChar`: the catalog's paths come from this computer.
2. **The covering tile of each folder node `f`:**
   - start with the innermost tracked folder `t` on `f.drive` that covers `f.pathKey`. If there is
     none, `f` belongs to no tile;
   - while `t` is not top level, move to the innermost tracked folder on the same drive that covers
     `t.pathKey` and is not `t`. If there is none, `t` counts as top level.
3. **The tile of each photo** is the tile of its folder.
4. **For each top-level `t` with at least one photo:**
   - `photoCount` = the number of its photos;
   - `collage` = its photos sorted by the photo order, first `min(4, count)`. The photo order
     (D4, REQ-GROUP-09) is a comparator over `(takenAt, fullPathKey, drive identity, PhotoId)`:
     1. dated photos before undated ones;
     2. among dated photos, `takenAt` descending (newest first, compared exactly with
        `LocalDateTime.compareTo`);
     3. then `fullPathKey` ascending with `String.compareTo`, where
        `fullPathKey = folder.pathKey.value + separator + photo.nameKey.value`, and `separator` is
        `'\\'` when the folder's path contains a backslash, else `'/'`;
     4. then drive identity ascending, then `PhotoId` ascending;
   - `name = t.name`, `place = t.path`.
5. **Tiles** are sorted by `nameOrder` on `name`, then by `NameRules.nameKey(name)`, then by
   `trackedFolder.value`.

Folders with no covering tracked folder are ignored. A top-level tracked folder with no photo gives
no tile.

The work is proportional to folders × tracked folders plus photos; it is called on the CPU context.

### 4.10 Startup and shutdown (C-Root)

`launchPhotopher`, on the calling thread, never the UI thread:

1. **Locate app data.** On failure, show the start-problem window.
2. Set the native library paths.
3. `ProductionDispatchers.create()` (now with `library`).
4. `appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)` (D23).
5. `AppRoot.open(appScope)`, blocking through `runBlocking`:
   1. open the catalog, then the previews, then load libheif (as now; failures give
      `StartProblem`);
   2. `allowed = AllowedPlaceSet(pathKeys)`, the probe, `files = PlatformFiles.forOs(os, io, allowed, probe)`,
      drives, known folders;
   3. `tracking`, the scan wiring (the pipeline, `Reachability`, `Scanner`),
      `workQueue = WorkQueue(listOf(scanner), clock)`, `library`, `welcome` (with `workQueue` as its
      `LockJobs`);
   4. `tracking.loadAllowedPlaces()`;
   5. `startOnWelcome = !welcome.isCompleted()` (moved before the library starts, D37);
   6. `library.start(appScope)`;
   7. `workQueue.start(appScope)`;
   8. return `UiParts`.

   Steps 4 to 6 read the catalog. If one throws (caught by the rule of D36: an `Exception` other
   than `CancellationException`, or a `LinkageError`), the later steps are not run, the opened stores
   (catalog, previews, libheif) are closed, a later `close()` does nothing more, and `open` returns
   `Failed(StartProblem.CatalogUnusable("could not read at start-up: " + throwable.toString()))`.
   The launcher then prints the problem on stderr and shows the start-problem window (6.6) with
   `start_catalog`, as for a catalog that can't be opened. Nothing long-running is left in
   `appScope`: the work queue has not started, and `library.start` launches its collectors only after
   its own read succeeds. `CancellationException` and other `Error`s propagate as before.
6. Start the analyzers' preparation (as now).
7. `application { Window(...) }`:
   - opening size and minimum per 2.1;
   - title `app_name`;
   - `onPreviewKeyEvent` blocks (returns true) when
     `lockState.value is Locked && !(event.isAltPressed && event.key == Key.F4)`. Alt+F4 must be let
     through by name: tried (4c), returning true **does** stop Alt+F4. Closing always works during a
     lock (owner); what was committed stays;
   - inside `PhotopherApp`, the root's `Modifier.onPreviewKeyEvent` passes key-down events to
     `FocusVisibility.onKeyDown` and returns false, and its pointer handler (initial pass) calls
     `FocusVisibility.onPointerPress()` on every press before the input gate consumes it (7.2);
   - content `PhotopherTheme(Appearance.DEFAULT) { PhotopherApp(parts, Appearance.DEFAULT) }`, or
     the start-problem screen.
8. **After the window closes:** cancel `appScope` and wait up to 5 s, close the analyzers, then the
   root (the stores). This is as now.

Nothing writes between opening the stores and `library.start`. The allowed places are loaded
before anything can read a user file.

---

## 5. Persistence changes

### 5.1 Catalog generation

`CatalogDb.GENERATION = 2`:
- an existing generation-1 catalog is replaced by an empty one with a new identity;
- `previews.db` is then emptied by the identity rule.

No migration (before the first release, HLD 3.6).

### 5.2 New tables

**`app_state`:**

| Column | Type | Rule |
|---|---|---|
| `id` | INTEGER PRIMARY KEY | `CHECK (id = 1)` |
| `welcome_completed` | INTEGER NOT NULL | 0 or 1, default 0 |
| `started_again` | INTEGER NOT NULL | 0 or 1, default 0 |

- The schema creation inserts the one row `(1, 0, 0)`.
- `appState()` reads it.

**`skipped_item`:**

| Column | Type | Rule |
|---|---|---|
| `id` | INTEGER PRIMARY KEY | |
| `drive_id` | INTEGER NOT NULL | FK `drive(id)` |
| `path` | TEXT NOT NULL | as the OS gave it |
| `path_key` | TEXT NOT NULL | from `PathKeyPolicy` |
| `kind` | TEXT NOT NULL | `CHECK IN ('FILE','FOLDER')` |
| `reason` | TEXT NOT NULL | `CHECK IN ('DAMAGED','NOT_ALLOWED')` |
| `found_at` | INTEGER NOT NULL | epoch ms |

Constraint: `UNIQUE (drive_id, path_key)`. The replace deletes the whole region first, so the
constraint holds.

F02 has no port read for skipped items (F18 adds it). The data integration tests read the
`skipped_item` table directly, by the column names above.

The existing tables keep their columns. `tracked_folder.kind` is always `USER` in F02.

### 5.3 What each new write must do

**`putImagesAt(chainFrom, items)`.** One transaction. For each distinct item folder `F`, the chain
is `chainFrom`, then each folder below it, down to `F`. For each folder `C` in the chain, top down:
- insert the row if absent (drive, path, key, `holds_online_only` 0);
- set its `parent_id`:
  - for the chain's first folder (`chainFrom`): the row of its parent path on the same drive if one
    exists, else unchanged (null for a new row);
  - for every other folder: the row of the previous folder in the chain;
- a row whose `parent_id` changes, or a new row, goes into `foldersPut`.

Then upsert the images as now. An inserted image goes into `photosAdded` and an updated one into
`photosChanged`. Each `PhotoSummary` holds the row's folder ID, `name_key` and `taken_at`. Emit one change set
after commit.

Order in the change set:
- `foldersPut`: each folder once, in the order first written: chains are walked in the items'
  order, each chain top down;
- `photosAdded` and `photosChanged`: in the items' order.

`items` empty: returns `Ok(emptyList())`, runs no transaction, writes nothing (not even the
`chainFrom` row) and emits no change set.

**`addTrackedFolders(folders, completingWelcome)`.** One transaction:
- each drive is inserted if absent, or its label is updated;
- each tracked folder is inserted with `kind = USER`;
- if `completingWelcome`: set `welcome_completed = 1, started_again = 0`.

Return the IDs in order. The change set carries `trackedFoldersAdded`, plus `appState` when it
changed. On `SQLITE_FULL`, nothing is changed and the result is `DiskFull`. A `name_key` or
location clash is an exception (a programming error).

**`completeWelcome()`.** Sets the flags as above. The change set carries `appState`.

**`replaceSkippedItems(drive, under, except, items, foundAt)`.** One transaction:
1. Find the drive row. If it is absent, insert it with a null label.
2. Delete every `skipped_item` on it whose `path_key` is covered by `keyOf(under)` and not covered
   by any `keyOf(except[i])`. Coverage is computed in Kotlin with `PathKey.covers`, on the rows of
   that drive read inside the transaction.
3. Insert `items`.

The change set has `skippedItemsReplaced = true`.

### 5.4 New reads

| Read | Returns |
|---|---|
| `loadLibrary()` | **Photos:** every `image_file` row with `presence = PRESENT` and effective verdict photo (`user_verdict = 'PHOTO'`, or `user_verdict IS NULL AND auto_verdict = 'PHOTO'`), as `PhotoSummary(id, folder_id, name_key, taken_at)`. **Folders:** every folder row as a `FolderNode` with its drive's identity. **Tracked folders:** every row as a `TrackedFolder`, ordered by ID. |
| `trackedFolders()` | The same tracked-folder list. |
| `appState()` | The row. Defaults `(false, false)` if it is somehow missing. |

### 5.5 Change-set emission

- Emitted inside the writer context, after the transaction commits and before the write call
  returns, with `changes.emit(...)`.
- A slow collector makes the **writing call** wait, not the writer thread (tried, 4c): while one
  call is suspended in `emit`, another call's transaction can run and commit on the writer.
- **Order still matches commit order, with no mutex.** Commits happen one at a time on the
  single-thread writer, each followed at once by its `emit` call on that thread, and suspended
  emitters are resumed first in, first out. So change sets reach collectors in commit order, which is
  all `Library` needs. Transactions never overlap, since the writer has one thread. The
  `CatalogDbFirstRunTest` case "change sets arrive in commit order" checks this with a slow collector
  and two concurrent writes.
- Nothing is emitted for a transaction that rolled back.

---

## 6. UI: screens, states, strings and tokens

Token names refer to section 7. Exact strings come from section 8.

### 6.1 Window and frame (C-Shell; ux.md section 2; style guide 7.5, 7.7; V-D42, V-D44, V-D47)

**Layout:**
- the side bar on the left (`sizes.sideBarWidth`, 232 / 272 larger), full height;
- the main column on the right holds the path row (6.4), then the content area.

**Side bar** (V-D42, V-D44, V-D47, 7.5):
- **Fill:** `colors.sideBarTint` (vertical gradient `#ECEFFC` at the top to `#E4DDF7` at the
  bottom; flat black in high contrast).
- **Right edge:** 1 px `colors.edge` (2 px `#FFFFFF` in high contrast), from `shapes.dividerWidth`.
- **Padding:** 16 top and bottom, 12 left and right (`spacing.s4` / `spacing.s3`).
- **Content:** only the **My photos** place item (§4 rule 11). It stays at the top, where it will
  sit when the other parts arrive.

**My photos place item:**
- full width, at least `sizes.minTarget` (44 / 52) tall;
- `colors.background` fill, 2 px `colors.borderOnTint` edge, radius `shapes.control` (6);
- text "My photos" in `type.bodySemibold`, left-aligned, padding 8 / 12 / 8 / 16 (top, right,
  bottom, left).

| State | Look |
|---|---|
| **Current** (always, in F02) | `colors.chosen` fill, 2 px `colors.chosenEdge`, a 6 px `colors.accent` bar on its inside left (`shapes.leftBar`); words in `colors.onChosen`. V-D09. |
| Hovered (not current) | `colors.hover` fill, `colors.hoverEdge`, `colors.hoverText`, 80 ms cross-fade. |
| Pressed (not current) | `colors.pressed` fill, `colors.pressedEdge`, `colors.pressedText`. |
| Focused | Focus ring: 3 px `colors.focusRing`, 2 px outside, radius 6 + 2. Drawn on top of any other state. V-D05. |
| Locked | Disabled look: `colors.disabledFill`, `colors.disabledEdge` (dashed in high contrast), `colors.disabledText`, words drop to Regular (`type.body`), no bar. V-D06. |

**Which state wins:**
1. Locked (greyed out) beats everything.
2. Current beats hovered and pressed: a current item keeps the Current look under the pointer, as
   the mockup's `.current` overrides `:hover`.
3. Then pressed beats hovered.
4. The focus ring adds to whichever look is showing.

**Pointer:** the hand pointer shows over the item while it is enabled, including when current
(D33). There is no hand when locked.

Clicking it does nothing: My photos is already showing.

**Veil, busy sign and panel:** see 6.5.

### 6.2 Welcome (S-01; UX-01; style guide 7.3, 7.12; V-D43, V-D44)

**Layout:**
- the whole window has `colors.glow` (diagonal `#D3E1FB` top left to `#E1D5F7` bottom right; flat
  black in high contrast);
- no side bar;
- the kit control `WelcomeColumn` (7.2) does the column: centred, `sizes.welcomeColumnWidth` (720)
  wide or the window width less 2 × `spacing.s4` if narrower, starting `spacing.s7` (48) from the
  top, scrolling vertically when taller than the window (scroll bar per 7.13); the screen passes
  only its content;
- no card.

Content top to bottom, with the gaps of D29:

| Element | Text | Style |
|---|---|---|
| Title | "Welcome to Photopher" | `type.display`, `colors.text` |
| Lead | "Photopher shows you the photos that are already on your computer." | `type.body` |
| Reassurance (next line, no gap) | "It never moves, changes or deletes them." | `type.bodySemibold` |
| Heading | "Where are your photos?" | `type.title` |
| Instruction | "We found these folders on your computer. Tick the ones you'd like Photopher to look in." | `type.body` |
| Rows | one per suggestion, in order | Welcome row (below) |
| Buttons | main button, then **Not now** beside it, `spacing.s3` apart, wrapping onto a new line if needed | below |

**Welcome row** (7.3, V-D03):
- full column width, at least `sizes.welcomeRowMinHeight` (64) tall;
- `colors.surface` fill, 2 px `colors.borderOnTint` (V-D44), radius `shapes.card` (8);
- padding 12 / 16, gap 16 between the tick box and the text.

Content:
- **Tick box:** `sizes.tickBox` (28 / 32), radius `shapes.small` (4), `colors.tickBoxFill`, 2 px
  `colors.tickBoxEdge`.
- **Text column:** the name in `type.tileName` (`colors.text`), and under it the place
  (`suggestion.path.toString()`) in `type.small` and `colors.mutedText`. Both wrap.

| State | Look |
|---|---|
| Not ticked | As above. |
| Ticked | Row: `colors.chosen` fill, 2 px `colors.chosenEdge`; the place in `colors.onChosen` (Text). Tick box: `colors.tickedFill` and `colors.tickedEdge`, with a tick icon in `colors.tickMark`. |
| Hovered | `colors.hover` fill and `colors.hoverEdge` (ticked rows keep the Chosen fill). |
| Focused | The focus ring goes round the **whole row**. |

The whole row is the click target. Space or Enter on a focused row toggles it.

**Main button:**
- Primary (7.2), `sizes.primaryTallHeight` (56 / 64) tall;
- text from the plural "Look for photos in %1$s folder(s)", with the ticked count formatted by
  `Formats.count`;
- greyed out (Disabled look) while 0 are ticked: "Look for photos in 0 folders" (D2);
- edge on the glow: the Primary edge is Accent, unaffected by the tint rule.

**Not now:** Secondary (7.2), `sizes.minTarget` tall, edge `colors.borderOnTint`.

**States of `WelcomeView`:**

| View | Shows |
|---|---|
| `Loading` | Title, lead and reassurance, which need no data. No heading, rows or buttons yet. It usually lasts milliseconds, and at most about 2 s when a known folder is on a network share that can't be reached (D34). |
| `Ready`, with suggestions | Everything above. |
| `Ready`, no suggestions | Title, lead and reassurance, then **Not now** alone, `spacing.s5` below. No heading, instruction, rows or main button. This is also what shows when the suggestions could not be worked out at all (D36). |

**Actions:**
- the main button calls `lookForPhotos()`;
- **Not now** calls `notNow()`;
- on success, `onFinished` switches the window to My photos. After `complete`, the lock is already
  `Locked` (D31), so My photos opens under the veil and busy sign, never on "We didn't find any
  photos…";
- on `DiskFull`, or when the save throws (D36), the screen stays as it was and the buttons work
  again (11). No message on screen in F02.

### 6.3 My photos content (S-02 top level; ux.md 3.2; style guide 7.6, 7.12)

`BrowseView`, shown in the content area under the path row:

**`Loading`:** nothing.

**`NoFolders` — empty state "No folders chosen" (UX-28):**
- Heading: "No photos yet."
- Body: "Tell Photopher which folder your photos are in."
- No button (F06 adds it).

**`StillLooking`:** nothing under the path row (D8). The busy sign or panel shows above it.

**`NothingFound` — empty state "Folders chosen, nothing found" (UX-28, UX-02):**
- Heading: "We didn't find any photos in your folders."
- Body: "Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots."
- No button. The third sentence comes with F16, the button with F06, the left-out line with F08.

**Empty-state block** (7.12, V-D43):
- centred horizontally, max `sizes.emptyStateMaxWidth` (560) wide (narrower windows: the content
  width less 2 × 16), `spacing.s7` (48) from the top of the content area;
- fill `colors.glow`, radius `shapes.dialog` (12), padding 32 vertical and 40 horizontal, no edge;
- high contrast: black fill and a 2 px `#FFFFFF` edge (`shapes.emptyStateEdge`, 0 in normal);
- text centred: the heading in `type.title`, 8 below it the body in `type.body`, both
  `colors.text`.

**`Tiles(tiles, soFar)`:**
- tiles flow in rows, 16 apart horizontally and vertically (`spacing.s4`), with 16 page padding
  (`spacing.s4`) and 8 above the first row;
- each row's tiles take the height of the tallest (D26);
- the area scrolls vertically, with the scroll bar of 7.13 (12 / 14 wide, track `colors.background`,
  thumb `colors.border` with radius 6, thumb `colors.text` on hover; high contrast: black track,
  white thumb).

**Group tile** (7.6, D5, D6):
- width `sizes.groupTileWidth` (180); `colors.surface` fill; 2 px `colors.edge`; radius
  `shapes.card` (8); shadow `elevation.level1`; padding 8.
- **Collage:** `sizes.collage` (160) square, radius `shapes.small` (4), clipped. A 2 × 2 grid with
  `sizes.collageGap` (2) gaps; each cell is `sizes.collageCell` (79).
- Cell `i` shows `collage[i]` when it exists.

| Cell | Look |
|---|---|
| Preview loaded | The preview, `ContentScale.Crop`. |
| Not loaded yet | `colors.previewNotReadyFill` (Disabled fill). High contrast: black with a 2 px dashed `#A6A6A6` edge (`colors.previewNotReadyEdge`, dashed). |
| No photo (index ≥ count) | Nothing drawn (D5). |

- 8 below the collage: the name in `type.tileName`, `colors.text`. It wraps and is never cut off.
- 4 below the name (`spacing.s1`): the count in `type.small`, `colors.mutedText`, with tabular
  digits:
  - `soFar = false`: plural "%1$s photo" / "%1$s photos";
  - `soFar = true`: plural "%1$s photo so far" / "%1$s photos so far";
  - the number is formatted by `Formats.count`.
- No hover, press or focus states (D6). Under a lock, tiles look the same: the veil covers them.

Each cell asks `ThumbCache` for its preview with a coroutine tied to the cell's composition. Leaving
composition cancels the load.

### 6.4 Path row (style guide 7.7)

- On `colors.background`, padding 12 / 16, at least `sizes.pathRowMinHeight` (56) tall.
- It contains "My photos" as plain text in `type.heading`, `colors.text`: the current part, not a
  button, with no edge.
- No place line under it at the top level.

### 6.5 Scan lock: veil, busy sign, progress panel (S-10; ux.md 3.4, section 6; style guide 7.1, 7.11; V-D11, V-D19; T-07, T-12)

**Veil.** When `locked`:
- `colors.veil` (Background at 60%; black at 60% in high contrast) covers the side bar and the main
  column;
- every kit control shows the Disabled look by reading `LocalInputLocked`;
- input is consumed (C-InputGate).

**`LockOverlay.BusySign`** (7.11):
- a card centred horizontally in the **content area** (the main column under the path row), its
  centre at 45% of that area's height;
- `colors.surface` fill, 2 px `colors.edge`, radius `shapes.dialog` (12), `elevation.level3`;
- padding 20 vertical and 32 horizontal.

Inside:
- the spinner: `sizes.spinner` (40) with a `sizes.spinnerRing` (5) ring in `colors.edge` and a
  quarter-turn arc in `colors.accent`, one turn per `motion.spinnerTurnMillis` (1000 ms),
  continuous, also with fewer animations;
- 8 below: "Please wait" in `type.heading`, centred.

**`LockOverlay.Panel(kind, fraction, count)`** (7.11, V-D19):
- placement: the top of the main column, over the path row, `spacing.s4` (16) from its top, left
  and right edges; above the veil;
- `colors.surface` fill, 2 px `colors.accent` edge, radius `shapes.card` (8), `elevation.level2`;
- padding 16 vertical and 20 horizontal;
- no close button.

Lines for `FIRST_SCAN`:

| Line | Content | Style |
|---|---|---|
| 1 | "Please wait: Photopher is looking for your photos." | `type.heading` |
| 2 (4 below) | "Finding photos and making small previews of them." | `type.body` |
| 3 (12 above, 8 below) | Progress bar | below |
| 4, with `count` | "**1,250 of about 8,000**" then a space, then "· You can look around once this is finished." on the same line, wrapping if needed | count in `type.bodySemibold` with tabular digits; the rest `type.body` |
| 4, `count == null` | "You can look around once this is finished." | `type.body` (2.2) |

The AI edition's line 2 is F31.

**Progress bar:**
- full panel width, `sizes.progressBarHeight` (24 / 28) tall;
- track `colors.surface`, 2 px `colors.border` edge, radius `shapes.small` (4);
- fill `colors.accent` from the left, `fraction` wide, no stripes;
- the fill animates to each new fraction over `motion.progressBarMillis` (200 ms, linear), instantly
  with fewer animations;
- it starts at the current fraction when the panel appears.

**High contrast:** black panel, `#3FF0FF` edge and bar fill, white track edge, white words. This
comes from the tokens.

**Transitions** (V-T06):
- busy sign → panel in the same frame;
- the panel goes at once when the lock ends;
- no animation on tiles appearing.

**Window close:** the close button is system-owned and always works. Closing during the lock
cancels `appScope`. What was committed stays.

### 6.6 Start-problem window

- Plain `colors.background`, padding `spacing.s5`.
- Text, each in `type.body`, 8 apart:
  1. `start_failed` with the reason substituted;
  2. the line `start_photos_safe`.
  The keys are in 8.1. The wording is interim until F23 (D30).
- The technical detail (path, exception message) is printed on stderr, never shown.
- No other control. It is closed with the window's close button.

---

## 7. Theme and kit

### 7.1 Theme (`photopher.ui.theme`)

```kotlin
data class PhotopherThemeValues(
    val colors: PhotopherColors, val type: PhotopherType, val sizes: PhotopherSizes,
    val spacing: PhotopherSpacing, val shapes: PhotopherShapes, val elevation: PhotopherElevation, val motion: PhotopherMotion,
)
object Theme {
    fun of(appearance: Appearance): PhotopherThemeValues      // pure; four combinations from two palettes x two size sets
    val colors: PhotopherColors @Composable get()            // and type, sizes, spacing, shapes, elevation, motion
}
@Composable fun PhotopherTheme(appearance: Appearance, content: @Composable () -> Unit)

/** [style] with equal-width digits. Top level in this package. */
fun tabular(style: TextStyle): TextStyle

data class TintGradient(val start: Color, val end: Color, val direction: TintDirection)
enum class TintDirection { TOP_TO_BOTTOM, TOP_LEFT_TO_BOTTOM_RIGHT }

/** One shadow level. High contrast uses [None]. */
sealed interface ShadowSpec {
    data object None : ShadowSpec
    data class Drop(val offsetY: Dp, val blur: Dp, val color: Color) : ShadowSpec
}
```

**Token types** (every group is a `data class` of `val`s named exactly as the tables below, in
camelCase; a table cell "`a` / `b`" is two properties `a` and `b`):

| Group | Property types |
|---|---|
| `PhotopherColors` | `Color`, except `sideBarTint` and `glow` (`TintGradient`; flat = both ends the same, direction `TOP_TO_BOTTOM`) and `fadedPhotoStrength` (`Float`). A colour the table gives as "none" is `Color.Transparent`; the kit draws no edge or outline for a transparent colour. Widths and dashes written in a colour cell ("3 px", "dashed") are not part of the colour: they come from `PhotopherShapes`, or from the feature that first draws that token. |
| `PhotopherType` | `TextStyle` |
| `PhotopherSizes` | `Dp` |
| `PhotopherSpacing` | `Dp`: `s1` … `s7` |
| `PhotopherShapes` | `Dp` for the radii and widths; `disabledEdgeDashed: Boolean`. The kit builds `RoundedCornerShape` from the radii. |
| `PhotopherElevation` | `level1`, `level2`, `level3: ShadowSpec`. **High contrast: every level is `ShadowSpec.None`.** |
| `PhotopherMotion` | `Int` milliseconds: `spinnerTurnMillis`, `progressBarMillis`, `dialogMillis`, `messageMillis`, `hoverMillis`, `slideInMillis`, `slideOutMillis`, `slideOutDelayMillis`; plus `slideInEasing` and `slideOutEasing: Easing` (`CubicBezierEasing`). The progress bar is always `LinearEasing`. |

- `PhotopherTheme` provides each group through a `staticCompositionLocalOf`.
- It also provides `LocalDensity` with the incoming density and **`fontScale = 1f`**: larger text
  swaps tokens instead.
- **Rules:**
  - only kit composables read `Theme.colors`, `Theme.type` and `Theme.sizes`. A screen that needs a
    size-bound layout (the Welcome column, the empty-state block, the tile flow) uses a kit control
    for it (7.2), never the sizes;
  - screens use kit controls and `Theme.spacing`;
  - each group's KDoc names its style guide section (2, 3, 4, 5, 6, 9).

**`PhotopherColors`** (every value is a `Color`; tints are `TintGradient(start, end, direction)`
with direction `TOP_TO_BOTTOM` or `TOP_LEFT_TO_BOTTOM_RIGHT`, or `flat(color)`):

| Token | Normal | High contrast |
|---|---|---|
| `background` | `#F4F5F7` | `#000000` |
| `surface` | `#FFFFFF` | `#000000` |
| `text` | `#1A1D21` | `#FFFFFF` |
| `mutedText` | `#50565E` | `#D9D9D9` |
| `accent` | `#1A56B8` | `#3FF0FF` |
| `accentHover` | `#164A9E` | `#3FF0FF` |
| `accentPressed` | `#123D82` | `#3FF0FF` |
| `primaryFill` / `primaryEdge` / `primaryText` | accent / accent / `#FFFFFF` | `#FFFFFF` / `#FFFFFF` / `#000000` |
| `primaryHoverFill` / `primaryHoverEdge` / `primaryHoverText` | accentHover / accentHover / `#FFFFFF` | `#3FF0FF` / `#3FF0FF` / `#000000` |
| `primaryPressedFill` / `primaryPressedEdge` / `primaryPressedText` | accentPressed / accentPressed / `#FFFFFF` | `#3FF0FF` / `#3FF0FF` / `#000000` |
| `chosen` / `chosenEdge` / `onChosen` | `#DCE8FB` / accent / text | `#3FF0FF` / `#3FF0FF` / `#000000` |
| `hover` / `hoverEdge` / `hoverText` | `#E8EEF7` / text / text | `#000000` / `#3FF0FF` / `#3FF0FF` |
| `pressed` / `pressedEdge` / `pressedText` | `#D5DFEE` / text / text | `#3FF0FF` / `#3FF0FF` / `#000000` |
| `border` | `#7A828C` | `#FFFFFF` |
| `edge` | `#C3C8CF` | `#FFFFFF` |
| `borderOnTint` | `#6E7480` | `#FFFFFF` |
| `warningFill` / `warningEdge` / `onWarning` | `#FFF3C4` / `#8A6100` / text | `#FFE600` / `#FFE600` / `#000000` |
| `error` | `#B42318` | `#FF7B7B` |
| `errorFill` | `#FDECEA` | `#000000` |
| `errorPressed` / `onErrorPressed` | `#F9D3CF` / error | `#FF7B7B` / `#000000` |
| `selection` / `selectionInner` | `#1A56B8` / `#FFFFFF` | `#3FF0FF` / `#000000` |
| `disabledFill` / `disabledText` / `disabledEdge` | `#ECEEF1` / `#646B73` / `#C4C9CF` | `#000000` / `#A6A6A6` / `#A6A6A6` |
| `ink` / `onInk` / `inkMuted` | `#1F2733` / `#FFFFFF` / `#C9D1DB` | `#FFFFFF` / `#000000` / `#000000` |
| `inkHover` / `inkLine` / `inkDisabledText` | `#36404D` / `#747E8A` / `#A9B2BD` | `#3FF0FF` / `#000000` / `#595959` |
| `tickBoxFill` / `tickBoxEdge` | surface / text | `#000000` / `#FFFFFF` |
| `tickedFill` / `tickedEdge` / `tickMark` | accent / accent / `#FFFFFF` | `#3FF0FF` / `#000000` / `#000000` |
| `focusRing` | text (`#1A1D21`) | `#FF7BFF` |
| `focusRingOnInk` | `#FFFFFF` | `#000000` |
| `previewNotReadyFill` / `previewNotReadyEdge` | disabledFill / none | `#000000` / `#A6A6A6` (dashed) |
| `cantReachChipFill` / `cantReachChipText` | `#FFFFFF` / `#1A1D21` | `#FFFFFF` / `#000000` |
| `cautionHoverFill` / `cautionPressedFill` / `cautionPressedText` | errorFill / errorPressed / error | `#000000` / `#FF7B7B` / `#000000` |
| `onInkMainFill` / `onInkMainEdge` / `onInkMainText` | `#FFFFFF` / `#FFFFFF` / ink | `#000000` / `#000000` / `#FFFFFF` |
| `onInkMainHoverFill` / `onInkMainHoverText` | inkHover / `#FFFFFF` | `#3FF0FF` / `#000000` |
| `inkHoverEdge` | `#FFFFFF` | `#000000` |
| `countChipFill` / `countChipText` | `#FFFFFF` / ink | `#000000` / `#FFFFFF` |
| `selectionBarSearchFill` / `selectionBarSearchText` / `selectionBarSearchHint` / `selectionBarSearchEdge` | surface / text / mutedText / `#FFFFFF` | `#000000` / `#FFFFFF` / `#D9D9D9` / `#000000` |
| `yellowNoteButtonFill` / `yellowNoteButtonEdge` / `yellowNoteButtonText` | surface / border / text (an ordinary Secondary) | `#000000` / `#000000` / `#FFFFFF` |
| `yellowNoteButtonHoverFill` / `yellowNoteButtonHoverText` | hover / text | `#3FF0FF` / `#000000` |
| `yellowNoteIcon` | warningEdge | `#000000` |
| `smallSpinnerOnInkTrack` / `smallSpinnerOnInkArc` | inkLine / onInk | `#A6A6A6` / `#000000` |
| `hoverTextFill` / `hoverTextText` / `hoverTextOutline` | ink / `#FFFFFF` / none | `#FFFFFF` / `#000000` / `#000000` (2 px) |
| `messageBarEdge` / `messageBarOutline` | none / none | `#FFFFFF` 3 px / `#000000` 3 px outside it |
| `messageBoxEdge` | border, 2 px **dashed** | `#FFFFFF`, 2 px dashed |
| `fadedPhotoStrength` (a Float, used as the alpha of the photo under a `background` overlay) | 0.40 | 0.35 |
| `veil` | background at alpha 0.60 | `#000000` at 0.60 |
| `scrim` | text at alpha 0.50 | `#000000` at 0.75 |
| `aside` | `#E5E8ED` | `#000000` |
| `stage` | `#16191D` | `#000000` |
| `sideBarTint` | `#ECEFFC` → `#E4DDF7`, top to bottom | flat `#000000` |
| `glow` | `#D3E1FB` → `#E1D5F7`, top left to bottom right | flat `#000000` |

**Deferred to the feature that first draws them.** Each brings its tokens into this group with the
values from the style guide:
- the left-out entry's warning-icon colours per state (F08);
- the dialog's 3 px white edge in high contrast (the first dialog feature);
- the full-window controls' fill, edge and outer outline, and the Stage veil (full window mode);
- the selection tick box's white edge on a selected photo (F12).

Every other colour role of style guide 2.1 and 3 is in the table above. The contrast test's rows
(12.5) use only tokens in this table.

**`PhotopherType`.** Font family: Segoe UI Variable Text, then Segoe UI, with weights 400 and 600
only (V-D15). Compose's `FontFamily(name)` has no fallback, so the family is picked once, when the
type group is built: "Segoe UI Variable Text" when
`FontMgr.default.matchFamilyStyle("Segoe UI Variable Text", FontStyle.NORMAL) != null`, else
"Segoe UI" (tried, 4c).

Each step is a `TextStyle` with `fontSize`, fixed `lineHeight` (both in `sp`), `fontWeight`, and
`lineHeightStyle` trimming none:

| Token | Normal (size / line / weight) | Larger |
|---|---|---|
| `display` | 32 / 40 / 600 | 40 / 50 / 600 |
| `title` | 24 / 32 / 600 | 30 / 40 / 600 |
| `heading` | 20 / 28 / 600 | 25 / 34 / 600 |
| `tileName` | 18 / 24 / 600 | 22 / 30 / 600 |
| `body` | 16 / 24 / 400 | 20 / 30 / 400 |
| `bodySemibold` | 16 / 24 / 600 | 20 / 30 / 600 |
| `label` | 16 / 20 / 600 | 20 / 26 / 600 |
| `labelDisabled` | 16 / 20 / 400 | 20 / 26 / 400 |
| `small` | 14 / 20 / 400 | 18 / 26 / 400 |
| `smallSemibold` | 14 / 20 / 600 | 18 / 26 / 600 |

`tabular(style)` adds `fontFeatureSettings = "tnum"`.

**`PhotopherSizes`** (dp; style guide 5.2):

| Token | Normal | Larger |
|---|---|---|
| `minTarget` | 44 | 52 |
| `buttonPaddingH` | 16 | 20 |
| `icon` | 20 | 24 |
| `tickBox` | 28 | 32 |
| `primaryTallHeight` | 56 | 64 |
| `welcomeRowMinHeight` | 64 | 64 |
| `welcomeColumnWidth` | 720 | 720 |
| `emptyStateMaxWidth` | 560 | 560 |
| `groupTileWidth` | 180 | 180 |
| `collage` | 160 | 160 |
| `collageCell` | 79 | 79 |
| `collageGap` | 2 | 2 |
| `photoTile` | 120 | 120 |
| `sideBarWidth` | 232 | 272 |
| `topBarMinHeight` | 64 | 76 |
| `pathRowMinHeight` | 56 | 56 |
| `textBoxHeight` | 44 | 52 |
| `searchBoxWidth` | 360 | 440 |
| `progressBarHeight` | 24 | 28 |
| `spinner` | 40 | 40 |
| `spinnerRing` | 5 | 5 |
| `dialogWidth` / `dialogMinWidth` | 560 / 360 | 680 / 360 |
| `scrollBarWidth` | 12 | 14 |
| `photoViewSwitchContentWidth` | 1048 | 1192 |
| `bigStepWidth` / `bigStepMinHeight` | 88 / 160 | 104 / 160 |
| `narrowStepWidth` / `narrowStepHeight` | 128 / 44 | 160 / 52 |
| `detailsPanelWidth` | 280 | 320 |
| `reasonLineHeight` | 24 | 30 |
| `messageRoom` | 68 | 76 |
| `fullWindowStripWidth` / `fullWindowStripTop` | 120 / 76 | 136 / 84 |
| `fullWindowStepWidth` / `fullWindowStepHeight` | 88 / 160 | 104 / 184 |
| `leftOutSwitchContentWidth` / `leftOutListWidth` / `leftOutPictureMinWidth` | 1028 / 624 / 320 | 1186 / 740 / 360 |
| `settingsCardMinWidth` / `settingsCardMaxWidth` / `settingsCardMinHeight` | 200 / 280 / 64 | 200 / 280 / 64 |
| `progressPanelMaxWidthFullWindow` | 720 | 720 |

Window sizes, used by C-Root and the UI tests: `object WindowSizes { val opening = DpSize(1280, 800); val smallestContent = DpSize(1024, 640) }`,
in the theme package because literal sizes may live only there.

**`PhotopherSpacing`:** `s1` 4, `s2` 8, `s3` 12, `s4` 16, `s5` 24, `s6` 32, `s7` 48. The same in
every combination.

**`PhotopherShapes`:**
- radii: `dialog` 12, `card` 8, `control` 6, `small` 4;
- widths:
  - `controlEdge` 2;
  - `dividerWidth` 1 (high contrast 2);
  - `leftBar` 6;
  - `focusRing` 3 and `focusGap` 2;
  - `cautionActiveEdge` 3;
  - `emptyStateEdge` 0 (high contrast 2);
- `disabledEdgeDashed`: false (high contrast true).

**`PhotopherElevation`:**

| Level | Normal | High contrast |
|---|---|---|
| `level1` | y 1, blur 2, `text` at 12% | `ShadowSpec.None` |
| `level2` | y 2, blur 6, 16% | `ShadowSpec.None` |
| `level3` | y 8, blur 24, 24% | `ShadowSpec.None` |

The kit draws a `Drop` with `Modifier.dropShadow(shape, Shadow(radius = blur, color, offset = (0, offsetY)))`,
which needs a file-level `@OptIn(ExperimentalComposeUiApi::class)` (tried, 4c: it draws all three
levels).

**`PhotopherMotion`:**
- `spinnerTurnMillis` 1000;
- `progressBarMillis` 200 (linear);
- `dialogMillis` 120;
- `messageMillis` 150;
- `hoverMillis` 80;
- `slideInMillis` 200 with easing (0, 0, 0.2, 1);
- `slideOutMillis` 150 with easing (0.4, 0, 1, 1) and `slideOutDelayMillis` 300;
- `reduced`: when `appearance.fewerAnimations`, every animation duration except `spinnerTurnMillis`
  is 0. **`slideOutDelayMillis` stays 300**: it is a wait before the slide, not motion, and style
  guide 9 makes only the fades, the bar's glide and the slide itself instant.

**Four combinations.** `Theme.of` picks the palette from `highContrast`, the type and sizes from
`largerText`, and motion from `fewerAnimations`. Shapes and elevation follow `highContrast`.

### 7.2 Kit (`photopher.ui.kit`)

Controls take a kind and a state, never a colour or size:

| Control | What it is |
|---|---|
| `KitText(text: String or AnnotatedString, kind: TextKind, tone: TextTone = NORMAL, align, tabularDigits = false, userData = false)` | `TextKind`: DISPLAY, TITLE, HEADING, TILE_NAME, BODY, BODY_SEMIBOLD, LABEL, SMALL, SMALL_SEMIBOLD. `TextTone`: NORMAL, MUTED, ON_CHOSEN. |
| `KitButton(text, kind: ButtonKind, enabled = true, tall = false, onTint = false, onClick)` | `ButtonKind`: PRIMARY, SECONDARY. It has every state of 7.1 and 7.2: hovered, pressed, focused, greyed out. It reads `LocalInputLocked`: when locked, greyed out and no clicks. |
| `TickRow(name, place, ticked, onToggle)` | The Welcome row. |
| `PlaceItem(text, current, onClick)` | The side bar item. |
| `GroupTileView(tile: GroupTile, countText: String, cell: @Composable (PhotoId) -> Unit)` | Plus `CollageCell(bitmap: ImageBitmap?)`. |
| `EmptyStateBlock(heading, body)` | |
| `BusySign()`, `ProgressPanel(heading, secondLine, fraction, countText: String?, note: String)`, `Veil()` | |
| `SideBarFrame(content)`, `PathRow(text)`, `GlowBackground(content)`, `KitVerticalScroll(content)` | `KitVerticalScroll` holds the scroll bar. |
| `WelcomeColumn(content)` | The centred Welcome column of 6.2: its width, margins and top offset come from the theme; it scrolls. |
| `TileFlow(tiles: List<T>, tile: @Composable (T) -> Unit)` | The non-lazy wrapping tile layout of D26: rows of `sizes.groupTileWidth` items, 16 apart, each row as tall as its tallest tile. |
| Hand pointer | Every enabled clickable kit control sets the hand pointer (`PointerIcon.Hand`). Greyed-out or locked controls set the default pointer (D33). |
| `LocalInputLocked: ProvidableCompositionLocal<Boolean>` | |
| `LocalFocusVisible: ProvidableCompositionLocal<Boolean>` and `FocusVisibility` | Focus rings show only after keyboard input. `FocusVisibility` (below) is a plain state holder, made at the window root and fed by the key and pointer handlers of 4.10 step 7; the root provides `LocalFocusVisible` from its `visible` flow. Kit controls draw the focus ring only when focused **and** `LocalFocusVisible.current` is true. |

```kotlin
package photopher.ui.kit

/** Whether focus rings show. Starts false. Main thread only; no Compose needed to use or test it. */
class FocusVisibility {
    val visible: StateFlow<Boolean>
    /** A key went down. Key.Tab, Key.DirectionUp/Down/Left/Right, Key.Spacebar, Key.Enter and
     *  Key.NumPadEnter set visible to true; any other key leaves it as it was. */
    fun onKeyDown(key: Key)
    /** Any pointer button went down: visible becomes false. */
    fun onPointerPress()
}
```

The caller passes only key-down events (`KeyEventType.KeyDown`); key-up events are not passed.

Icons (style guide 8) are drawn with `Canvas` paths:
- the tick, 2.5 px stroke, round ends, on a 24 grid, at `sizes.icon`;
- the spinner ring and arc.

---

## 8. Strings and the pseudo-language

### 8.1 Resource keys (`ui/src/main/composeResources/values/strings.xml`)

| Key | Value | Where |
|---|---|---|
| `app_name` | Photopher | window title (existing) |
| `welcome_title` | Welcome to Photopher | S-01 |
| `welcome_lead` | Photopher shows you the photos that are already on your computer. | S-01 |
| `welcome_reassurance` | It never moves, changes or deletes them. | S-01 |
| `welcome_heading` | Where are your photos? | S-01 |
| `welcome_instruction` | We found these folders on your computer. Tick the ones you'd like Photopher to look in. | S-01 |
| plurals `welcome_look_for_photos` | one: `Look for photos in %1$s folder`; other: `Look for photos in %1$s folders` | S-01 main button |
| `welcome_not_now` | Not now | S-01 |
| `my_photos` | My photos | side bar item and path row |
| `empty_no_folders_heading` | No photos yet. | UX-28 |
| `empty_no_folders_body` | Tell Photopher which folder your photos are in. | UX-28 |
| `empty_nothing_found_heading` | We didn't find any photos in your folders. | UX-28, UX-02 |
| `empty_nothing_found_body` | Photopher only shows photos (JPEG, PNG and some other kinds), not icons or screenshots. | UX-28, UX-02 |
| plurals `tile_photo_count` | one: `%1$s photo`; other: `%1$s photos` | tile count |
| plurals `tile_photo_count_so_far` | one: `%1$s photo so far`; other: `%1$s photos so far` | tile count during a lock (7.11) |
| `busy_please_wait` | Please wait | busy sign |
| `first_scan_heading` | Please wait: Photopher is looking for your photos. | panel line 1 (ux.md section 6) |
| `first_scan_second_line` | Finding photos and making small previews of them. | panel line 2 |
| `progress_count` | %1$s of about %2$s | panel line 4, Semibold |
| `first_scan_note_after_count` | · You can look around once this is finished. | panel line 4, after the count and a space |
| `first_scan_note_alone` | You can look around once this is finished. | panel line 4 before anything is found |
| `start_failed` | Photopher couldn't start, because %1$s | start-problem window (interim until F23) |
| `start_app_data` | it couldn't find the folder where it keeps its own information. | %1$s of `start_failed` |
| `start_app_data_not_writable` | it couldn't make the folder where it keeps its own information. | ditto |
| `start_bundled_files` | some of its own files are missing. Please install Photopher again. | ditto |
| `start_catalog` | it couldn't open its own information about your photos. | ditto |
| `start_previews` | it couldn't open its small previews of your photos. | ditto |
| `start_heic` | it couldn't load the part that reads photos from iPhones. | ditto |
| `start_photos_safe` | Your photos on your computer have not been touched. | second line of the start-problem window |

- Every `skeleton_*` key is removed.
- The plural quantity is the raw integer. The `%1$s` argument is `Formats.count(n)`.
- Apostrophes are written as `&#39;` or `\'`, as Compose resources require.
- Wording guide (ux.md section 7): "preview", never "thumbnail"; numbers with separators.

### 8.2 Pseudo-language

**Generation.** A Gradle task `generatePseudoStrings` in `ui` writes a generated copy of
`src/main/composeResources` with `values-en-rXA/strings.xml` added, made from `values/strings.xml`.
`compose.resources { customDirectory("main", …) }` points at that copy, so the pseudo strings are
in the main resources and ship (D20). Each value, including each plural item:
- letters are swapped for accented forms (a→á, e→é, i→í, o→ó, u→ú, c→ç, n→ñ, and capitals the same
  way);
- placeholders (`%1$s`, `%2$s`, `%d`) and XML entities are left unchanged;
- `~` is appended, as many as 40% of the letter count, rounded up;
- the whole value is wrapped in `[` and `]`.

**Use.** The UI test run sets `Locale.setDefault(Locale.forLanguageTag("en-XA"))` before
composition. It checks that the layout-fit checks still pass, and that every visible text node
starts with `[` and ends with `]`, **except** nodes marked as the user's own data.

`KitText` takes `userData: Boolean = false` and sets a test semantics property `UserData` when it is
true. The check skips exactly these nodes:
- Welcome row names (suggestion names);
- Welcome row places (paths);
- group tile names (friendly names).

Counts are not user data: they come from resource strings ("12 photos", "1,250 of about 8,000") and
are bracketed like any other text.

---

## 9. HLD sections the implementer reads

- **2.1** Modules.
- **2.3** Component catalogue: C-Domain, C-NameRules, C-Grouping (with "Built in steps"),
  C-WorkQueue, C-Scanner, C-Reachability, C-Library, C-Tracking, C-Welcome, the C-Scanner notes,
  "C-Scanner's pipeline", "Completing the scanner, in steps", the C-Tracking and C-Library notes,
  C-CatalogDb with "What the first-run feature adds", C-ThumbStore, C-Files with "How C-Files is
  built", C-OnlineOnlyProbe, C-Drives, C-KnownFolders, C-Theme, C-Kit, C-Strings, C-Shell,
  C-InputGate with "How the lock reaches every control", C-ThumbCache, C-WelcomeUi, C-BrowseUi,
  "What the first-run feature builds of the UI", C-Root, C-PerfReport, C-SourceRules, C-Skeleton
  (to remove).
- **2.4** Ports.
- **3.2** Catalog entities (folder rows, covered, path keys, skipped items).
- **3.6** Schema changes before the first release.
- **4.2** Notes. **4.5** Previews coming into view. **4.16** The first run.
- **5** Threading and concurrency.
- **6.1** (expected failures as values, and the failure table: which unexpected failures end the
  app, D36), **6.6**, **6.8**, **6.9**, **6.10**, **6.11**.
- **7.2** rows: C-Grouping, C-Scanner, C-WorkQueue, C-Files/C-OnlineOnlyProbe/C-Drives, C-Library,
  C-Welcome, C-ThumbCache, C-Tracking, C-CatalogDb, C-ThumbStore, Safety of originals, Theme,
  Source rules; "The file-opening rule"; "C-Scanner unit tests: the pipeline" and "the first-run
  feature's rules"; "C-Scanner integration temp trees".
- **7.3** UI tests.

---

## 10. Threading

| Piece | Context | Notes |
|---|---|---|
| Start-up (`AppRoot.open`) | the calling (main) thread, through `runBlocking` | Never the UI thread. |
| `appScope` | `SupervisorJob() + Dispatchers.IO` | Cancelled on window close. Never `Default`. |
| `WorkQueue` loop | `appScope` (IO) | One coroutine. The runner switches context itself. |
| `WorkQueue.send` | the caller's context (Main from `WelcomeState` via `Welcome.complete`) | Sets the lock under a short lock and `trySend`s; never blocks or waits for the loop. |
| `MonotonicProgress.update` | any thread (pipeline stages report from IO and CPU workers) | Merges and forwards under one lock; the forward is a `StateFlow` value set, so it never suspends. |
| Known-folder and drive checks in `suggestions` | Tracking's own detached scope, `CoroutineScope(SupervisorJob() + io)`: `suggested()` with its own 2 s, then one `async` per folder against one shared 2 s deadline; only completed checks are read | Not children of the caller, so the caller never waits for a blocked call. A timed-out call's thread keeps running until the system call returns; its result is ignored (D34). Cancelling the caller does not cancel the checks. |
| Scanner and pipeline | as F01: walker and readers on `io`, processors on `cpu`, analyzers on `ai`, batch writes on `writer` | The probe runs on the caller's context. `Reachability` calls `attributes` (IO) and `driveAt` (IO). |
| `Tracking.suggestions` and `addSuggested` | switch to `io` for the port calls | The writer calls run on `writer` inside `CatalogDb`. |
| `CatalogDb` writes and the `changes` emit | `writer` | When the buffer is full the emit suspends the writing call, not the writer thread; emits stay in commit order (5.5). |
| `ThumbStore` writes and the `stored` emit | `writer` | |
| `Library` apply and publish | `library` (`IO.limitedParallelism(1)`) | The only mutator. Throttle delays run there too. |
| `BrowseState` grouping | `cpu`, from a `mapLatest` on snapshot versions | A newer snapshot cancels an older computation. |
| `ThumbCache` | store read on `io`, decode on `cpu` (inside `SkiaPreviewDecoder`) | Called from cell coroutines on Main. Cancelling a cell cancels its read, decode and `stored` wait. |
| State holders (`ShellState`, `WelcomeState`, `BrowseState`, `WindowScreenState`) | Main, created in composition with `rememberCoroutineScope()` | Never block. Services are `suspend`. |
| `KnownFolders` and `DriveInfo` (Windows) | switch to `io` | FFM calls are blocking and short. |

**Cancellation:**
- Closing the window cancels `appScope`. The work queue's `finally` sets `Idle` and no outcome is
  emitted.
- The scanner stops between files. A batch whose catalog transaction committed keeps its rows; its
  previews may be missing, and the next check makes them (F05).
- The `runBlocking` shutdown waits up to 5 s, as now.

---

## 11. Error cases

| Failure | Where | How it surfaces |
|---|---|---|
| Disk full when completing Welcome | `Welcome.complete` → `DiskFull` | S-01 stays as it was. Buttons work again. A line on stderr ("could not save: the disk is full"). F23 adds M-26. Nothing is tracked and no job is sent. |
| Disk full on **Not now** | `Welcome.skip` → `DiskFull` | The same: stays on S-01, with a stderr line. |
| Disk full during the scan | pipeline or skipped write → `StoppedDiskFull` → `JobStopped(DISK_FULL)` | The lock ends. Committed rows and previews stay. A stderr line. M-25 comes with F23. |
| Exception in a job | `WorkQueue` | `JobStopped(UNEXPECTED)`, the lock ends, a stderr line with the exception class and message. The next job runs. |
| A suggested folder deleted or unplugged before the scan | `Reachability.probe` → `UNREACHABLE` | Not walked, nothing written, named in `ScanResult.unreachable`. Its tile is absent (no photos). |
| Root gone mid-scan | `rootCheck` after a `Failed` read, an `Absent` root listing, or the probe before the skipped write | That root stops. Nothing more is written for it. It is named in `goneDuringScan`. |
| Damaged file | processors | Skipped item `DAMAGED`, no row. The scan goes on. |
| Folder that can't be listed | walker | Skipped item `FOLDER` `NOT_ALLOWED`. The walk goes on. |
| File that can't be read | readers | `NotAllowed`, or `Failed` with the root still there, give skipped item `FILE` `NOT_ALLOWED`. |
| `Refused` during a scan | walker or readers | Treated as a skipped item, plus a stderr line per root. A unit test asserts it never happens in a normal scan. |
| A path that is not absolute and normalised, passed to `list` or `read` | `LocalFiles` | `IllegalArgumentException` (a programming error). |
| Tracked-folder name or location clash | `CatalogDb.addTrackedFolders` | An exception, which is a programming error: `suggestions()` prevents it. |
| A known folder the system can't give, or whose drive can't be read | `KnownFolders`, `Tracking` | The row is not suggested. |
| A known folder whose check takes over 2 s (for example on a network share that has gone) | `Tracking.suggestions` (D34) | That folder is not suggested; the others are. Welcome shows its title and lead meanwhile. If finding the known folders itself takes over 2 s, Welcome shows no suggestions (only **Not now**). No message: the user can add folders later (F06). |
| A path over 260 characters without Windows' long-path setting, if the call fails (one machine measured it working) | `WindowsDrives.driveAt` → null (D35) | The folder is treated as having no readable drive: not suggested, or unreachable for a probe. |
| A start problem's technical detail | `StartProblemScreen` | Printed on stderr only; the window shows the plain reason (6.6). |
| A preview that can't be decoded | `ThumbCache` → null | The cell keeps the not-ready fill. Not remembered: a later request reads and decodes again (3.6). |
| A start problem (stores, libheif, app data) | `AppRoot.open` → `Failed` | The start-problem window (6.6). |
| Suggestions can't be worked out: `Tracking.suggestions` throws (for example a system library that fails to link, a `LinkageError`, or a catalog read that fails) | `WelcomeState.load` (D36) | Welcome shows the no-suggestions view: title, lead and reassurance, then only **Not now**. A stderr line ("could not find the folders to suggest:" and the exception). No message on screen (question 3, F23). |
| Saving the Welcome choice throws (for example the name clash above, or a catalog write failing other than a full disk) | `Welcome.complete` / `Welcome.skip` → `WelcomeState` (D36) | As for a full disk: S-01 stays as it was, the buttons work again, `onFinished` is not called, a stderr line ("could not save:" and the exception). Interim until F23 (D-15 per HLD 6.1). |
| A catalog read fails at start-up after the stores opened (`loadAllowedPlaces`, `isCompleted`, the library's first load) | `AppRoot.open` (D37) | The stores are closed. `Failed(CatalogUnusable)`: the start-problem window with "Photopher couldn't start, because it couldn't open its own information about your photos." and "Your photos on your computer have not been touched." (6.6). The detail goes to stderr. |
| Any other `Error` (for example `OutOfMemoryError`), on Welcome or at start-up | not caught (D36) | Propagates: the app ends, as HLD 6.1's "anything else". |

---

## 12. Unit test list

Kotlin tests use backtick names. Fakes live in each module's `src/test`. The existing
`PipelineFakes.kt` gains:
- the new port members;
- `FakeTree` flags for hidden, system, online-only and failed reads;
- an optional fake guard (`allowed: AllowedPlaces?`) that returns `Refused` outside the places.

### 12.1 core

**`PathKeyCoversTest`**
- `a place covers itself`
- `a place covers a folder below it after a separator`
- `a place does not cover a sibling that only shares its first letters`
- `a place does not cover its parent`
- `a drive top covers everything on it`

**`PlaceListTest`**
- `allows a file inside an allowed place`
- `allows the allowed place itself`
- `refuses a folder whose name only starts like an allowed place`
- `refuses a path outside every place`
- `compares with the path key policy, so capitals do not matter on Windows`
- `an empty list refuses everything`

**`NameRulesTest`**
- `the name key drops spaces at both ends`
- `the name key ignores capitals`
- `the name key treats sharp s and double s as the same`
- `the name key keeps inner spaces`
- `fitting cuts a name to forty letters`
- `fitting never splits a letter made of two characters`
- `fitting drops spaces at both ends before cutting`

**`GroupingFolderTopLevelTest`**
- `one tile per tracked folder that holds photos`
- `a tracked folder with no photos has no tile`
- `the count includes photos in sub-folders`
- `a tracked folder inside another and reached by its walk has no tile of its own and its photos count in the outer tile`
- `a tracked folder inside a hidden folder of another is its own tile and its photos are not in the outer tile`
- `a tracked folder flagged as reached but with no folder around it is a tile of its own`
- `the same place on two drives gives two tiles`
- `a folder covered by no tracked folder is ignored`
- `tiles are in A to Z order of their names ignoring capitals`
- `accented names sort next to plain ones`
- `equal names keep a fixed order by folder`
- `the collage holds the four newest photos by date taken`
- `undated photos come after dated ones in the collage`
- `photos taken at the same moment are ordered by full path from A to Z`
- `undated photos are ordered among themselves by full path from A to Z`
- `full paths compare ignoring capitals`
- `the path order compares letters plainly without language rules`
- `photos with the same date and path keep a fixed order by photo ID`
- `a tile with fewer than four photos has a shorter collage`
- `a tile carries its folder's name and place`

### 12.2 services

**`TrackingSuggestionsTest`**
- `suggests Pictures, Desktop and Downloads in that order`
- `leaves out a known folder that does not exist`
- `leaves out a known folder that is a file`
- `leaves out a known folder that is a link`
- `leaves out a known folder whose drive can't be read`
- `keeps a folder redirected into OneDrive with its real place`
- `never suggests a known folder that is itself a sync root, whatever its capitals`
- `gives two known folders at the same place one suggestion`
- `still suggests a folder stored only online`
- `names each suggestion after its own folder`
- `gives a clashing name a number so every name is different`
- `avoids names already used by tracked folders`
- `cuts a long folder name to forty letters`
- `names a folder with no last part after its path`
- `checks existence with attributes only and lists or reads nothing`
- `drops a known folder whose check takes longer than two seconds and keeps the others` (virtual
  time; the fake `attributes` for one folder suspends forever; `Tracking`'s `io` is the test
  dispatcher, so its detached scope runs in virtual time)
- `checks the known folders at the same time, so one slow folder delays the list by at most two seconds`
- `gives no suggestions when finding the known folders takes longer than two seconds`
- `a check that ignores cancellation still lets the list come back after two seconds` (the fake
  `attributes` for one folder runs `withContext(NonCancellable) { delay(10.seconds) }`; the call
  returns at virtual time 2 s with the other folders)

**`TrackingAddTest`**
- `writes every chosen folder in one call with its drive, label, name and name key`
- `passes the Welcome flag through to the write`
- `adds the folders to the allowed places after the write and before returning`
- `a full disk leaves the allowed places unchanged`
- `a folder with no tracked folder around it is not reached by an outer walk`
- `a folder inside another chosen folder with nothing hidden between is reached`
- `a folder under a hidden folder of another is not reached`
- `a folder under a system folder of another is not reached`
- `a hidden folder inside another is not reached`
- `a folder between that can't be read counts as not reached`
- `a folder on another drive at a containing place is not reached`
- `loading the allowed places takes every tracked folder`
- `nothing is allowed before the places are loaded`

**`AllowedPlaceSetTest`**
- `adding places allows them`
- `replacing all places drops the old ones`
- `readers on other threads see either the old or the new set, never a mix`. Deterministic form:
  places A and B (B not inside A). One writer thread alternates `replaceAll(listOf(A))` and
  `replaceAll(listOf(A, B))` 10,000 times. Four reader threads each loop 100,000 times, reading
  `allows(b)` and then `allows(a)`. Since both sets contain A, a reader must never see A refused;
  the test asserts that the count of `allows(a) == false` is exactly 0. All threads start on a
  `CountDownLatch`, and the test joins them with a 30 s limit.

**`WelcomeTest`**
- `completing tracks the chosen folders and the Welcome flag in one write, then sends a first scan for them`
- `the first scan is sent only after the folders are allowed`
- `a full disk when completing sends nothing`
- `not now writes the Welcome flag only and sends nothing`
- `a full disk on not now reports it`
- `Welcome is completed once the catalog says so`
- `completing with nothing chosen is refused`

**`WorkQueueTest`** (virtual time)
- `runs one job at a time`
- `a job locks with its kind and the time it was accepted`
- `progress from the runner updates the lock state`
- `the lock ends before the outcome is emitted`
- `a finished job emits its result`
- `a full disk ends the lock and emits a stopped outcome for a full disk`
- `an exception ends the lock, emits a stopped outcome and reports the problem`
- `the next job still runs after one that failed`
- `a job no runner takes is stopped as unexpected`
- `cancelling ends the lock and emits nothing`
- `the lock is on as soon as a job is accepted, before it runs` (send, then read `lockState.value`
  before the work queue is started: it is `Locked` with the job's kind and the accept time)
- `the lock stays on between two queued jobs` (collect every `lockState` value in virtual time:
  no `Idle` between the first job's end and the second job's start)
- `jobs run in the order they were sent`

**`MonotonicProgressTest`**
- `progress snapshots arriving out of order never lower the total or the done count` (send
  (5, 10), then (3, 8): the target last saw (5, 10))
- `done is capped at the total` (send (12, 10): the target sees (10, 10))
- `an unchanged value is not forwarded again`
- `updates from many threads leave the highest values` (eight threads, each sending 10,000
  increasing values; the target's recorded sequence never decreases in either number, and ends at
  the highest sent)

**`ReachabilityTest`**
- `a folder that exists on its recorded drive is reachable`
- `a folder that is gone is unreachable`
- `a folder on a drive with another identity is unreachable`
- `a folder whose drive can't be read is unreachable`
- `a path that is a file is unreachable`
- `a path that is a link is unreachable`

**`ScannerFirstRunTest`** (fake tree, fake catalog and previews, fake drives, test dispatchers)
- `finds photos at any depth in all four formats whatever the extension's case`
- `passes by files of other types`
- `does not enter hidden folders below the root, counts nothing in them and records no skipped item`
- `does not enter system folders below the root, counts nothing in them and records no skipped item`
- `walks a hidden root`
- `never opens a file stored only online and does not count it`
- `never lists a folder stored only online and records no skipped item`
- `a root stored only online is not listed and the scan finishes`
- `records a damaged file as a skipped item and gives it no row`
- `records a file that does not decode as damaged`
- `records a folder it may not list as a skipped folder and finds every other photo`
- `records a folder whose listing failed as a skipped folder`
- `records a file it may not read as a skipped item`
- `records a file whose read failed as a skipped item when its tracked folder is still there`
- `stops on a tracked folder that is gone when a read fails and records nothing for it`
- `walks the next tracked folder after one that went away`
- `a file gone at read time gets no row and is not a skipped item`
- `replaces a tracked folder's skipped items in one write when its walk finishes`
- `the skipped items written leave out the places of tracked folders inside it that its walk does not reach`
- `a scan cancelled part-way writes no skipped items`
- `a tracked folder unreachable at the start is not walked, writes nothing and is named in the result`
- `a tracked folder that becomes unreachable before its skipped items are written gets none written`
- `the job still finishes when a tracked folder is unreachable`
- `a refused listing becomes a skipped folder and the walk goes on`
- `a refused read becomes a skipped item and the problem is reported`
- `a scan of tracked folders through the guard meets no refusal`
- `writes every row as a photo`
- `writes each batch with the tracked folder as the start of its folder chain`
- `the total only grows and the done count never passes it, across every tracked folder`
- `done equals the total when every tracked folder finished`
- `a full disk stops the scan and walks no further tracked folder`
- `a full disk on the skipped items write stops the scan`
- `the first scan job is resolved to its tracked folders in the job's order`
- `an unknown tracked folder in the job is left out`
- `counts new photos and skipped items in the result`
- `a new file found damaged is not counted as a new photo`
- `a file already in the catalog is not counted as a new photo`
- `progress reaches the lock through the monotonic merge` (a fake pipeline that reports (5, 10) then
  (3, 8): the lock's last values are (5, 10))
- `a tracked folder that went away part-way leaves done short of the total and the job still finishes`

The existing `ScanPipelineTest` tests must still pass, updated only for the changed signatures
(`ScanRoot` gains its tracked folder, and `putImagesAt` gains `chainFrom`).

**`LibraryTest`** (virtual time; fake reader that records calls; a `MutableSharedFlow` of change sets)
- `loading builds the first snapshot from the catalog's photos, folders and tracked folders`
- `a change set emitted right after start is applied`
- `applies added photos without reading the catalog`
- `applies changed photos`
- `applies new folders and changed parent links`
- `applies added tracked folders with their names and reached flag`
- `publishes at once when no lock is on`
- `publishes at most once every three hundred milliseconds during a lock`
- `the last change during a lock is published within three hundred milliseconds`
- `publishes a pending change at once when the lock ends`
- `does not publish again when a lock ends with nothing pending`
- `each publication raises the version by one`
- `applies and publishes on the library dispatcher`
- `loaded and added photos carry their file name key`
- `the first snapshot counts as a publication for the three hundred millisecond rule` (lock on,
  a change 100 ms after `start`: published at 300 ms, not at once)

**`PublicationThrottleTest`** (pure, times passed in; the signature is in 3.3)
- `publishes now when no lock is on` (`onChange` → `PublishNow`)
- `publishes now during a lock when three hundred milliseconds have passed` (also at exactly 300)
- `schedules one publication at the last publication plus three hundred milliseconds otherwise`
- `does not schedule a second publication while one is waiting` (`NoAction`)
- `publishes now when the lock ends with a change pending` (`onLockEnded(true)`)
- `does nothing when the lock ends with nothing pending` (`onLockEnded(false)` → `NoAction`)

### 12.3 platform

**`LocalFilesGuardTest`** (fake lister, fake probe, real temp files where an open must be told
apart)
- `refuses a read outside the allowed places without asking the lister`
- `refuses a listing outside the allowed places`
- `rejects a relative path`
- `rejects a path that is not normalised`
- `reads a file inside an allowed place`
- `a path that only starts like an allowed place is refused`
- `a link at read time gives absent and the file is not read` (a real file exists and the lister
  says link)
- `a file the probe marks as online only gives absent and is not read`
- `a missing entry gives absent`
- `lists entries with the probe's online-only flag`
- `a folder the probe marks as online only is reported as such and not listed`
- `a folder that is a link is not listed`
- `a listing of a path that is a file gives absent and lists nothing`
- `attributes answer outside the allowed places`
- `attributes carry the online-only flag`
- `a file larger than the limit is not read`

**`WindowsOnlineOnlyProbeTest`**
- `a file recalled on data access is online only`
- `a file recalled on open is online only`
- `an offline file is online only`
- `a folder recalled on data access is online only`
- `a folder with only the offline bit is not online only`
- `a folder with only the recall on open bit is not online only`
- `an entry with no bits is on this computer`
- `a link is never online only`

**`PortableOnlineOnlyProbeTest`**
- `nothing is online only`

**`WindowsKnownFoldersSyncRootsTest`**
- `takes the three OneDrive variables`
- `drops blank values`
- `drops relative values`
- `gives one entry for two variables naming the same folder`

**`PortableStubsTest`**
- `the portable known folders are under the home folder`
- `the portable drive is named by the path's root`
- `a path with no root has no drive`

### 12.4 data (in `integrationTest`: real SQLite)

These are integration tests because the data module's tests use real SQLite. They are listed here
because they are the contracts' tests.

**`CatalogDbFirstRunTest`**
- `a new catalog has Welcome not completed and has not started again`
- `completing Welcome sets it and clears started again`
- `adding tracked folders writes drives, labels, folders and the Welcome flag in one transaction`
- `adding tracked folders returns their IDs in order`
- `a full disk when adding tracked folders changes nothing`
- `adding a folder on a known drive refreshes its label`
- `a second folder with the same name key is refused`
- `writing images creates every folder from the tracked folder down with parent links`
- `writing no images writes nothing and emits nothing`
- `a change set lists new folders top down in the order the images first reach them`
- `writing images in a folder outside the start of the chain is refused as a programming error`
  (`putImagesAt` throws `IllegalArgumentException`, and nothing is written)
- `loading the library gives each photo its file name key`
- `the tracked folder's row links to its parent's row when that row exists`
- `an inner tracked folder's row is linked when an outer walk writes its parent`
- `loading the library gives present photos only`
- `loading the library leaves out images whose verdict is not photo`
- `loading the library gives folders with their drives and tracked folders by ID`
- `replacing skipped items replaces only those under the folder`
- `replacing skipped items keeps those under the excepted folders`
- `a full disk when replacing skipped items keeps the old ones`
- `each committed transaction emits one change set after the commit`
- `a change set carries the summaries of added and changed photos`
- `a change set carries new folders and changed parent links`
- `a change set carries added tracked folders with their names`
- `change sets arrive in commit order` (a slow collector and two writes started concurrently: the
  change sets arrive in the order the transactions committed)
- `a slow collector makes the writing call wait and loses nothing`
- `a transaction that fails emits nothing`
- `a catalog of the previous generation is replaced by an empty one with a new identity`

**`ThumbStoreStoredTest`**
- `stored names exactly the photos of each committed transaction`
- `stored is emitted after the commit`
- `nothing is emitted for a full disk`

### 12.5 ui (`ui/src/test`)

**`ShellStateTest`** (virtual time; clock tied to the test scheduler)
- `shows nothing when idle`
- `shows the busy sign as soon as a lock starts`
- `replaces the busy sign with the panel one second after the lock started`
- `a lock that ends within a second never shows the panel`
- `a lock already older than a second shows the panel at once`
- `the panel follows the done count and the total`
- `the panel shows no count while nothing has been found`
- `the bar is empty while nothing has been found`
- `the panel goes as soon as the lock ends`
- `a new lock starts with the busy sign again`

**`InputGateTest`**
- `allows input when idle`
- `allows no input during a lock`

**`WelcomeStateTest`**
- `loads the suggestions with none ticked, in order`
- `ticking a row ticks it and unticking unticks it`
- `the main button is enabled only while a row is ticked`
- `counts the ticked rows`
- `looking for photos passes the ticked suggestions in their order and finishes`
- `a full disk keeps the screen and lets the user press again`
- `not now skips and finishes`
- `a second press while saving is ignored`
- `looking for photos with nothing ticked does nothing`
- `with no suggestions there are no rows`
- `loading twice loads once`
- `suggestions that fail to load show no suggestions and report the problem`
- `a system library that fails to link while loading shows no suggestions`
- `a save that fails keeps the screen, reports the problem and lets the user press again`
- `a not now that fails keeps the screen, reports the problem and lets the user press again`
- `a cancelled load is not reported as a problem`
- `an error other than a linkage error is not caught` (an `OutOfMemoryError` from the fake reaches
  the scope's exception handler, and `view` stays `Loading`)

**`BrowseStateTest`**
- `shows the no folders state when nothing is tracked`
- `shows tiles from the snapshot`
- `marks counts as so far during a lock`
- `shows loading until the first snapshot is worked out`
- `shows nothing yet while a lock is on and no tile exists`
- `shows nothing yet during a lock even before the tracked folders arrive`
- `shows the nothing found state after the lock when no tile exists`
- `works out the level only when the snapshot's version changes`
- `works out the level on the CPU dispatcher`

**`ThumbCacheTest`**
- `gives a preview from memory without reading the store`
- `reads the store on the IO dispatcher and decodes`
- `keeps previews within the byte limit, dropping the least recently used`
- `a photo with no preview yet is loaded when stored names it`
- `a photo with no preview yet is not read again until stored names it`
- `a preview stored between the read and the wait is not missed`
- `cancelling a load cancels the read and the wait`
- `a preview that can't be decoded gives nothing and is read again next time`

**`SkiaPreviewDecoderTest`** (fixture JPEGs under `ui/src/test/resources`)
- `decodes a stored preview to an image of its size`
- `gives nothing for bytes that are not an image`
- `decodes on the CPU dispatcher` (a recording dispatcher)

**`WindowScreenStateTest`**
- `starts on Welcome when told to`
- `starts on My photos otherwise`
- `leaving Welcome switches to My photos`
- `leaving Welcome again changes nothing`

**`FormatsTest`**
- `counts get the locale's grouping separators`
- `small counts have no separator`

**`FocusVisibilityTest`** (plain, no composition)
- `focus is hidden at first`
- `focus shows after a key that moves or presses` (Tab, each arrow, Space, Enter, keypad Enter)
- `focus hides after a pointer press`
- `other keys leave focus as it was`

**`ThemeTest`** (no reflection: kotlin-reflect is not a dependency. The test lists every token
explicitly as a property reference with its expected values, so the list is compile-checked: a
renamed or missing token fails to compile.)
- `every combination is complete`: for each of the four appearances (normal, larger text, high
  contrast, both), every listed token has a value; no colour is `Color.Unspecified`, no size is
  `Dp.Unspecified`, every type step has a size, line height and weight.
- `the normal colours are the design's normal palette` and `the high contrast colours are the
  design's high contrast palette` (the two columns of 7.1)
- `larger text multiplies each type step as the style guide's table says`
- `larger text changes sizes and leaves spacing alone` (sizes differ only where 7.1 says)
- `high contrast changes colours and removes shadows` (every elevation level is `ShadowSpec.None`)
- `fewer animations makes every duration zero except the spinner's` (and `slideOutDelayMillis`
  stays 300, 7.1)

"The font scale stays one" needs a composition, so it is a UI test (13.3).

**`ContrastTest`**
- `normal text pairs meet their stated ratios`
- `normal edge pairs meet their stated ratios`
- `tint pairs meet their stated ratios at the worse end of each blend`
- `high contrast pairs meet their stated ratios`

Each case recomputes the WCAG ratio from the tokens and checks it within 0.01 of the ratio below
(style guide 2.2, 2.3 and 3.1). Pairs are written foreground / background, as token names.

Normal text pairs:

| Pair | Ratio |
|---|---|
| `text` / `surface` | 16.91 |
| `text` / `background` | 15.50 |
| `text` / `chosen` | 13.67 |
| `text` / `hover` | 14.50 |
| `text` / `pressed` | 12.57 |
| `text` / `warningFill` | 15.19 |
| `text` / `errorFill` | 14.78 |
| `mutedText` / `surface` | 7.41 |
| `mutedText` / `background` | 6.79 |
| `mutedText` / `warningFill` | 6.65 |
| `primaryText` / `primaryFill` | 6.84 |
| `primaryHoverText` / `primaryHoverFill` | 8.37 |
| `primaryPressedText` / `primaryPressedFill` | 10.41 |
| `accent` / `surface` | 6.84 |
| `error` / `surface` | 6.57 |
| `error` / `errorFill` | 5.74 |
| `error` / `errorPressed` | 4.77 |
| `disabledText` / `disabledFill` | 4.64 |
| `disabledText` / `surface` | 5.39 |
| `onInk` / `ink` | 15.04 |
| `onInkMainText` / `onInkMainFill` | 15.04 |
| `inkMuted` / `ink` | 9.75 |
| `onInkMainHoverText` / `onInkMainHoverFill` | 10.51 |
| `text` / `aside` | 13.76 |
| `mutedText` / `aside` | 6.03 |
| `inkDisabledText` / `ink` | 7.01 |

Normal edge pairs:

| Pair | Ratio |
|---|---|
| `border` / `surface` | 3.88 |
| `border` / `background` | 3.56 |
| `chosenEdge` / `chosen` | 5.53 |
| `selection` / `background` | 6.27 |
| `selection` / `surface` | 6.84 |
| `warningEdge` / `warningFill` | 4.97 |
| `warningEdge` / `surface` | 5.54 |
| `error` / `background` | 6.02 |
| `focusRing` / `surface` | 16.91 |
| `focusRing` / `background` | 15.50 |
| `focusRingOnInk` / `ink` | 15.04 |
| `inkLine` / `ink` | 3.64 |
| `border` / `aside` | 3.16 |
| `warningEdge` / `background` | 5.07 |
| `warningEdge` / `chosen` | 4.47 |
| `warningEdge` / `hover` | 4.74 |
| `warningEdge` / `pressed` | 4.12 |

Tint pairs (normal). The ratio is computed against both ends of the tint; the **lower** of the two
must be within 0.01 of the figure:

| Foreground | `sideBarTint` | `glow` |
|---|---|---|
| `text` | 12.87 | 12.13 |
| `mutedText` | 5.64 | 5.31 |
| `borderOnTint` | 3.57 | 3.36 |
| `accent` | 5.21 | 4.91 |
| `focusRing` | 12.87 | 12.13 |

High contrast pairs:

| Pair | Ratio |
|---|---|
| `text` / `background` | 21.00 |
| `primaryText` / `primaryFill` | 21.00 |
| `mutedText` / `background` | 14.87 |
| `onChosen` / `chosen` | 15.11 |
| `accent` / `background` | 15.11 |
| `onWarning` / `warningFill` | 16.57 |
| `error` / `background` | 8.37 |
| `cautionPressedText` / `cautionPressedFill` | 8.37 |
| `disabledText` / `disabledFill` | 8.62 |
| `inkDisabledText` / `ink` | 7.00 |
| `focusRing` / `background` | 9.52 |

If a recomputed ratio misses its figure, report it: the token or the style guide is wrong, and the
figure is not changed to fit.

### 12.6 tools:source-rules (Java; names in `@DisplayName`)

**`ThemeRulesTest`:**
- `@DisplayName("flags a colour written outside the theme package")`
- `@DisplayName("allows colours inside the theme package")`
- `@DisplayName("flags a named colour constant outside the theme package")`
- `@DisplayName("flags a font size outside the theme package")`
- `@DisplayName("flags a text style built outside the theme package")`
- `@DisplayName("flags a literal size outside the theme and kit packages")`
- `@DisplayName("allows literal sizes in the theme and kit packages")`
- `@DisplayName("allows a zero size anywhere")`
- `@DisplayName("passes on the shipped source")`

**`SourceSetCoverageTest`:**
- `@DisplayName("covers the ui test source set")`
- `@DisplayName("applies the theme rules to every shipped main source set")`

**`FileOpeningRuleTest`:**
- `@DisplayName("allows system library lookups in the Windows system libraries file")`

**The rule's shape** (package-private, mirroring `FileOpeningRule`):
- `final class ThemeRule` with `static boolean inScope(Path relative)` (a shipped module's main
  Kotlin or Java source, as `FileOpeningRule.inScope`) and
  `static List<String> findMatches(Path root, Path file)` returning `path:line: text`, with the
  path relative to `root` and its exemptions applied by that relative path;
- the patterns live in `Rules` beside the others;
- `SourceSetCoverage.Rule` gains `THEME`, which covers every shipped `main` set.

Theme rule patterns. A text match on raw lines, like every other rule: **no rule strips comments**
(`Rules.findMatches` scans each line as written). So comments and KDoc outside the theme package
must not contain the patterns either; write "16 dp" in prose, not the code form. The patterns:
- colours: `Color(0x`, `Color(red`, `Color.(Red|Blue|Black|White|Gray|…)` and `Color(` followed
  by a number;
- font sizes: a number followed by `.sp`;
- text styles: `TextStyle(`;
- literal sizes: a non-zero number followed by `.dp`.

Exempt:
- colours, font sizes and text styles inside `ui/src/main/kotlin/photopher/ui/theme/`;
- literal sizes inside `.../ui/theme/` and `.../ui/kit/`.

### 12.7 app-shared (`app-shared/src/test`)

**`AppRootTest`** (added cases; the catalog mock throws from the named read):
- `a catalog read that fails while loading the allowed places gives the catalog start problem`
- `a catalog read that fails while checking whether Welcome is done gives the catalog start problem`
- `a catalog read that fails while the library loads gives the catalog start problem`
- `a failed start-up read closes the stores it opened`
- `closing the root after a failed start-up read closes nothing twice`
- `a failed start-up read leaves no work running in the app scope` (the scope's job has no active
  children after `open` returns `Failed`)
- `a start-up read problem names the exception in its detail`

---

## 13. Integration, UI and end-to-end tests

### 13.1 platform `integrationTest`

**`WindowsDrivesTest`:**
- `a temp folder's drive has an identity of eight hex digits`
- `two folders on the same drive have the same identity`
- `the system drive's label is read` (null allowed when it has none)
- `a drive letter that is not there has no drive`

**`WindowsKnownFoldersTest`:**
- `the known folders of this computer come back as real, existing places`
- `the folder string is freed after every successful lookup`. Deterministic form:
  `WindowsKnownFolders` takes an internal `freeTaskMemory: (MemorySegment) -> Unit` seam that
  defaults to the `CoTaskMemFree` downcall. The test wraps the real downcall in a counter, calls
  `suggested()` 100 times, and asserts the free count equals the number of lookups that returned
  `S_OK` (counted through a wrapping `lookup` seam), and that each freed address is the one the
  lookup returned.

**`LocalFilesGuardRealTest`:**
- `a guarded read of a file in an allowed temp folder succeeds`
- `a guarded read outside it is refused`
- `a symbolic link and a junction inside an allowed folder read as absent`

Links are made with `mklink` or `Files.createSymbolicLink`. Where the machine refuses, the test is
skipped with the reason, as F01's tests do.

### 13.2 services and app-shared `integrationTest`

**`ScanWiringTest`** (updated: allowed places and drives):
- `a first scan through the wired scanner over a temp tree finds every photo and meets no refusal`
- `nothing outside the tracked folder is listed or read` (a recording decorator over the real
  guarded port)
- `hidden and system folders in a temp tree are skipped and not recorded`
- `a folder without read permission is recorded as a skipped folder`
- `a non-link reparse-point file is sent to be read and becomes a skipped item`

**`LibraryCatalogTest`:**
- `a scan's change sets give the same snapshot as loading the catalog afterwards`

**`WelcomeCatalogTest`:**
- `after a restart Welcome is skipped and the tracked folders are there`

**`AppRootStartupOrderTest`** (app-shared; a temp app-data folder, a fake `KnownFolders`, and
recording decorators over the reader and the work queue's runner list):
- `the allowed places are loaded before the library starts`
- `the library starts before the work queue starts`
- `whether Welcome is completed is read before the library starts`
- `opens on Welcome when the catalog says Welcome is not completed`
- `opens on My photos when the catalog says Welcome is completed`
- `a scan started straight after opening reads files in tracked folders without a refusal`

### 13.3 UI tests (`ui/src/uiTest`, `runComposeUiTest` on JUnit)

**Flows:**
- `the welcome screen shows its wording and one row per suggestion, none ticked`
- `the main button counts the ticks with the right plural and is greyed out with none`
- `not now opens My photos with the no photos yet state`
- `pressing the main button opens My photos`
- `pressing the main button never shows the nothing found state before the lock` (a real
  `WorkQueue` whose runner suspends until released; record every `BrowseView` from the moment of
  the press: `NothingFound` never appears before the runner is released)
- `the busy sign shows at once and the panel after a second`
- `the panel shows the heading, second line and a separated count`
- `during a lock no click, key, long-click or back button does anything`: a test content inside the
  shell with a kit button and a lazy grid of clickable items, each counting clicks.
- `during a lock every control looks greyed out` (semantics of disabled kit controls)
- `tiles appear and their collages fill in as the snapshot changes`
- `tile counts read so far during a lock`
- `the nothing found state shows after a lock with no photos`
- `the font scale stays one` (inside `PhotopherTheme`, `LocalDensity.current.fontScale` is 1 even
  when the incoming density's font scale is not)

Entry point (tried, 4c): `androidx.compose.ui.test.v2.runDesktopComposeUiTest(width = 1024, height = 640)`,
which gives density 1 and font scale 1 and needs no JUnit rule.

**Layout fit:** at a content size of 1024 × 640, density 1, in each of the four appearances (one
parameterised test per screen state):
- the welcome screen with three suggestions with long names and long places;
- the welcome screen with none;
- the welcome screen while loading;
- My photos with 12 tiles with long names;
- both empty states;
- the lock with the busy sign;
- the lock with the panel showing "1,250 of about 8,000".

Checks:
- required controls are displayed and inside the window;
- no text node is clipped (`TextLayoutResult.hasVisualOverflow` is false, read through a test
  semantics property set by `KitText`).

**Pseudo-language run:** the same states under `en-XA`. Every visible text is bracketed except the
nodes marked as user data (8.2: Welcome row names and places, tile names), and the layout-fit
checks still pass.

### 13.4 End to end (`app-standard/src/endToEndTest`; replaces `SkeletonEndToEndTest`)

These run the wired `AppRoot`:
- with a temp app data folder;
- with a fake `KnownFolders` pointing at temp folders filled with the media fixtures
  (`media/src/test/resources`) in nested folders, including a hidden folder and mixed extension
  case.

Tests:
- `a first start shows Welcome with the existing suggested folders`
- `completing Welcome tracks the folders and the first scan finds their photos`
- `after a restart Welcome is not shown and the same tiles come from the catalog`
- `not now is remembered across a restart with nothing tracked`
- `closing on Welcome tracks nothing and Welcome shows again`
- `no file outside the tracked folders is opened, apart from existence checks of the suggested folders`.
  A recording `FileSystemPort` decorator is passed through `PlatformParts`. Every `list` and `read`
  path must be inside a tracked folder. Every `attributes` path must be a suggested folder, a
  folder inside a tracked folder, or a root being probed.
- **Safety of originals:** `a first scan leaves every original unchanged and adds no file`.
  - Before and after the scan, it records each file's SHA-256, name, relative path and modified
    time, and the set of all paths, in every tracked folder.
  - The two must be equal.

The end-to-end tests drive the services through `UiParts` (`welcome.complete`) and wait for the
lock to end (`lockState` back to `Idle` after `Locked`, at most 60 s). No window is opened.

---

## 14. Changes to existing code

| Where | Change |
|---|---|
| `core/.../files/DirEntry.kt` | `onlineOnly` flag. `ListResult.OnlineOnlyFolder` and `ListResult.Refused`. `FileResult.Refused`. Every exhaustive `when` over these gains branches: `LocalFiles`, `FileReaders`, `Walker`, the perf tools. |
| `core/.../ports/Ports.kt` | `CatalogWriter` and `CatalogReader` members per 3.2. `putImageAt` removed. `ThumbnailStore.stored`. New ports file(s) for `AllowedPlaces`, `OnlineOnlyProbe`, `DriveInfo`, `KnownFolders`, `LockJobs`, `JobRunner`, `LockProgress`, `Clock`. |
| `core/.../concurrency/AppDispatchers.kt` | `library` added. Every construction updates, including `dispatchersOf` in test fakes. |
| `core` | New packages: `work`, `scan`, `library`, `tracking`, `grouping`, `appearance`. `place` additions. |
| `services/.../scan/*` | Walker rules, reader results, skipped items, `RootCheck`, `goneRoots`, `refused`, `dropped`, `chainFrom` in the batch writer, `ScanRoot.trackedFolder`. New `Scanner` and `Reachability`. |
| `services` | New packages `tracking`, `welcome`, `work`, `library`. |
| `data/.../db/Catalog.sq` | `app_state` (with its row), `skipped_item`, and the new queries (5.3, 5.4). |
| `data/.../catalog/CatalogDb.kt` | The new members, `changes`, the folder-chain write, `GENERATION = 2`. |
| `data/.../previews/ThumbStore.kt` | `stored`. |
| `platform/.../files/LocalFiles.kt` | The guard and the online-only flag (4.3). New required constructor parameters `allowed` and `probe` (3.5). `PlatformFiles.forOs` takes `allowed` and `probe`. |
| `platform/src/integrationTest/.../LocalFilesReadTest.kt`, `WindowsListerTest.kt` | Pass `allowed` (a place list holding the test's temp folder) and `probe` (`PlatformFiles.onlineOnlyProbe(os)`) to `LocalFiles`. |
| `services/.../scan/ScanPipeline.kt`, `ScanTypes.kt` | `run(scope, rootCheck, progress)` (3.3). `PipelineSummary.dropped` and `decided`. |
| `platform` | `windows/SystemLibraries.kt`, `WindowsDrives`, `WindowsKnownFolders`, the probes, the portable stubs, `PlatformPorts`. |
| `ui/build.gradle.kts` | A `uiTest` JVM test suite: dependencies `org.jetbrains.compose.ui:ui-test` (ADR 0018), JUnit, coroutines-test, and Skia's Windows runtime (`libs.skiko.awt.runtime.windows.x64`). The **`test`** source set also gets that Skia runtime as a test dependency: `SkiaPreviewDecoderTest` calls `Image.makeFromEncoded` and builds `ImageBitmap`s, which load Skia's native library. The `generatePseudoStrings` task, and `compose.resources { customDirectory("main", …) }` pointing at its output (D20, 8.2). |
| `gradle/libs.versions.toml` | A `compose-ui-test` library entry, version from the Compose plugin. |
| `ui/src/main/composeResources/values/strings.xml` | Keys per 8.1. `skeleton_*` removed. `skeleton_start_*` renamed to `start_*`. |
| `ui/src/main/kotlin` | `theme`, `kit`, `strings` (`Formats`), `shell`, `welcome`, `browse`, `app`. |
| `app-shared/.../Launcher.kt` | `appScope` on IO (D23). Window size and minimum (2.1). `onPreviewKeyEvent` gate that lets Alt+F4 through (4.10). Builds `PlatformParts`; calls `AppRoot.open` in `runBlocking`. `PhotopherTheme` + `PhotopherApp`, or `StartProblemScreen`. |
| `app-shared/.../AppRoot.kt` | Full wiring and startup order (4.10). `PlatformParts` injection; `open` becomes `suspend` and takes `appScope` (3.7). `RootOpenResult.Opened(UiParts)`. **Review revision:** `isCompleted()` is read before `library.start`; a throwing start-up read closes the stores and gives `Failed(CatalogUnusable)` (D37). |
| `ui/.../welcome/WelcomeState.kt` | **Review revision:** catches a throwing load or save per D36 (3.6). |
| `app-shared/.../ScanWiring.kt` | Builds `Reachability` and `Scanner`. Takes `drives`. `ScanAssembly.scanner`. |
| `app-shared/.../ProductionDispatchers.kt` | Creates `library = Dispatchers.IO.limitedParallelism(1)`. |
| `app-shared/src/test/kotlin/photopher/app/AppRootTest.kt` | Updated: `open` returns `RootOpenResult.Opened(UiParts)`; its existing cases check the stores through `UiParts` and pass a fake `KnownFolders` through `PlatformParts`. Startup order cases are in `AppRootStartupOrderTest` (13.2). **Review revision:** the start-up read failure cases of 12.7. |
| `app-shared/src/test/kotlin/photopher/app/ProductionDispatchersTest.kt` | Updated: also checks that `library` runs one task at a time. |
| `app-shared/.../skeleton/*` | **Removed:** the code, its tests in `app-shared/src/test/.../skeleton`, and the resources `app-shared/src/main/resources/photopher/app/skeleton/samples/*`. `StartProblem` moves to `photopher.app.start`. |
| `licences/bundled-parts.json` | Remove the two `classpath:photopher/app/skeleton/samples/...` entries, or C-Licences fails on the changed bundle. |
| `app-standard/src/endToEndTest/.../SkeletonEndToEndTest.kt` | Replaced by the first-run end-to-end tests (13.4). |
| `app-shared/src/integrationTest/.../ScanWiringTest.kt`, `ScanWiringTreeCasesTest.kt` | Pass allowed places and drives. Updated for `chainFrom` and `ScanRoot`. New cases per 13.2. |
| `tools/perf-report/.../PerfRun.kt` | **First scan and rescans:** record the library as a tracked folder with `catalogWriter.addTrackedFolders` (name "Generated library", the real `DriveDetails` from `PlatformPorts.drives(os, io).driveAt(library)`, `completingWelcome = false`). Build files with `PlatformFiles.forOs(os, io, PlaceList(listOf(library), pathKeys))`. Run `assembly.scanner.reconcile(ScanScope(listOf(ScanRoot(library, drive.identity, id))), progress)`. **Unchanged:** `walkOnly` and `processOnly` keep the stages; their roots use the same `ScanRoot`. |
| `tools/source-rules` | `Rules.java`: theme patterns. New `ThemeRule` (12.6). `SourceSetCoverage`: `uiTest` in `SET_NAMES`, `Rule.THEME` applied to shipped `main` sets. `FileOpeningRule.ALLOWED_OWNERS`: add `platform/src/main/kotlin/photopher/platform/windows/SystemLibraries.kt`, reason "loads Windows system libraries for drive details and known folders; neither call opens a user file". Matcher tests per 12.6. |
| Test fakes (`PipelineFakes.kt`, data and app-shared fakes) | Implement the new port members. `FakeTree` gains hidden, system, online-only, failed-read and optional-guard support. |

**The owner's check for criterion 12 (CHG-02).** The task is the existing one, unchanged in its
options:

```
gradlew :app-standard:perfReport -PperfTarget=<an empty folder outside the repository>
```

- `perfCount` defaults to 10000 and `perfSeed` to 1.
- It runs under the two-core launcher (`TwoCoreRunTask`).
- The report's header must show 4 logical processors and 3 CPU workers.
- After F02 it measures the first scan through `Scanner.reconcile` over the guarded port (the
  `PerfRun.kt` row above), so it includes the guard, the online-only checks and the per-folder
  extra entry call (D17).

**Launcher option.** The FFM calls in `platform/windows` need native access. The launcher already
passes `--enable-native-access` for the app's modules (ADR 0010). Check that it covers the
`platform` module's classes. It already does for the F01 lister, which lives in the same module.

---

## 15. Disk space

**What F02 writes on a first scan:**
- one catalog row per supported image;
- one folder row per folder on a chain;
- one preview per photo;
- the skipped items.

**Estimate**, with HLD 6.6 as its basis:
- previews average 18.4 KB measured, about 22 KB on disk with SQLite page slack;
- the catalog compacts to about 1.5 MB at 10,000 photos, and is about 3 to 6 MB live with the WAL
  and free pages.

| Library | Previews on disk | Catalog | Total |
|---|---|---|---|
| 10,000 photos | ≈ 0.20 to 0.22 GB | ≈ 5 MB | ≈ 0.23 GB |
| 50,000 photos | ≈ 1.0 GB | 10 to 30 MB | ≈ 1.05 GB |

**Free-space check: none before starting**, by design:
- the scan can't know how many photos it will find until it has walked;
- a full disk is a value from the first write (`SaveResult.DiskFull`);
- the lock ends with `JobStopped(DISK_FULL)`, and every committed batch stays;
- the next check (F05) finishes the work once space is freed.

The user-facing message comes with F23 (M-25).

---

## 16. Trade-offs (clarity over polish)

**Implemented from the UX and the style guide:**
- T-07: the large wordy panel after one second.
- T-11: large buttons with words.
- T-12: the busy sign at once for every lock.
- V-T01: a visible 2 px edge on every control.
- V-T02: greyed-out words stay readable.
- V-T03: a tick as well as colour on ticked Welcome rows.
- V-T06: no animation for tiles appearing.
- V-T07: the spinner only for locks; a grey cell for a preview not loaded.
- V-T09: high contrast drops shadows and tints.
- V-T10: with larger text, tiles keep their width and names wrap.
- V-T13: the panel has a strong blue edge and sits at the top.
- V-T14: small radii, no pills.
- V-T23: greyed-out side bar items lose most of their edge on the tint.

**Added by this LLD:**

| ID | Choice | Polish given up | Why |
|---|---|---|---|
| LLD-T1 | Before anything is found, the panel's line 4 shows only "You can look around once this is finished.", with no count, and the bar is empty (2.2). | Line 4 changes width when the first count appears, and ux.md's "always a number" has a short exception. | "0 of about 0" could read as "there is nothing to do". The moment is usually never seen, because the panel waits a second. |
| LLD-T2 | No top bar in F02 (D1). | When F06 adds the top bar, the path row and tiles move down by its height: a visible change between versions. | An empty white bar with no controls would look broken. Nothing ships before the Musts are complete. |
| LLD-T3 | Tiles have no hover look until they can be opened (D6). | Tiles feel less "alive" under the pointer in F02. | A hover look that promises a click which does nothing would surprise the user. |
| LLD-T4 | Collage positions with no photo keep the Surface colour (white; black in high contrast) (D5). | A one-photo folder's tile looks emptier than a four-photo one. | Grey keeps one meaning: "preview not ready yet". |
| LLD-T5 | The scroll wheel is blocked during a lock too (D27). | The user can't scroll to watch tiles appear further down. | "Nothing responds" stays simple and certain. The panel says when she can look around. |
| LLD-T6 | A Pictures, Desktop or Downloads folder that is itself a junction or symbolic link is never suggested (D11). | Such a user sees one suggestion fewer, and must add the real folder later (F06). | Links are never followed anywhere in the app, so the photos can't be counted twice or reached outside a chosen place. |
| LLD-T7 | Start problems are shown in plain words with no technical detail; the detail goes to the error output only (D30). | Someone helping the user can't read the exact cause off the window. | The user can't act on a path or an error name; the plain reason and "your photos have not been touched" are what she needs. F23 brings the final wording. |

---

## 17. Unproven until built

The implementer tries these first, in this order. If one fails, report it before building on it.

1. **Known-folder downcalls.** `SHGetKnownFolderPath`, with the folder ID passed as a pointer to a
   16-byte GUID struct, flags `KF_FLAG_DONT_VERIFY` and a null token, returns the redirected place
   without COM initialisation and without touching the folder. The string is freed with
   `CoTaskMemFree` from `ole32`. The GUID values in 4.4 are correct.
**Status after the implementer's trials (4c):** every item below held, with the corrections now
written into the sections named. Items 9 and 10 are still checks to keep: 9 is the owner's, and 10
is a test case.

2. **Drive calls.** `GetVolumePathNameW` (buffer 32,768) and `GetVolumeInformationW` through FFM
   give the volume root, the serial and the label. **Held.** With the long-path setting off, a
   491-character plain path still gave the right root on the one volume measured (D35).
3. **Root input consumption.** Consuming every pointer event in the initial pass at the window root
   stops all Foundation controls' clicks and long-clicks, including inside lazy grids.
   `Window(onPreviewKeyEvent)` returning true stops every key. **Held, with two corrections:**
   - returning true **does** stop Alt+F4, so the key gate lets Alt+F4 through by name (4.10 step 7).
     Closing with that gate was confirmed;
   - consumption stops only handlers that skip consumed changes. `Modifier.onPointerEvent(Press)`
     still fires, so the mouse back button is stopped only if its later handler respects
     consumption (D27).
11. **Timed-out native calls.** A blocked call on an unreachable share cannot be cancelled. **Held,
    with a correction:** `async` children of the caller's scope made `withTimeoutOrNull` wait for the
    blocked call (8 s measured). The detached scope and shared deadline of D34 returned in 2,017 ms
    with the fast results kept. The blocked IO thread is a leak of one thread until the call
    returns, which is accepted.
4. **Font.** **Held.** `FontFamily(name)` has no fallback, so the family is picked with
   `FontMgr.default.matchFamilyStyle` (7.1). `fontFeatureSettings = "tnum"` gives equal-width digits.
5. **Pseudo-language folder.** **Held through the fallback.** A `uiTest`-only folder can't work
   (accessors are generated at build time); the main resources' custom directory works, `rXA` is
   accepted, and `Locale.setDefault(en-XA)` selects it (D20, 8.2).
6. **UI-test size and density.** **Held:** `androidx.compose.ui.test.v2.runDesktopComposeUiTest(width = 1024, height = 640)`
   gives density 1 and font scale 1, with no JUnit rule (13.3).
7. **Window minimum.** Setting `window.minimumSize` (AWT, logical pixels) to 1024 × 640 plus the
   frame insets, once the Compose window is showing, keeps the content area at 1024 × 640 or more
   at every display scale. The opening size from `rememberWindowState(size = …)` is the outer
   window size.
8. **Shadows.** **Held:** `Modifier.dropShadow(shape, Shadow(radius, color, offset))`, with a
   file-level `ExperimentalComposeUiApi` opt-in, draws the three levels. No Skia fallback is needed
   (7.1).
9. **Cloud files kept locally** (from the HLD). An ordinary NIO read of a cloud file kept on the
   computer reads it normally. This is the owner's check with a real OneDrive folder (HLD 7.5,
   check 4). Automated tests can't make one.
10. **Change-set back-pressure.** `MutableSharedFlow.emit` with `extraBufferCapacity = 64` and
    `SUSPEND` makes the writing call wait for a slow subscriber and drops nothing. Tried (4c): it
    suspends the emitting coroutine, not the writer thread, and order stays first in, first out
    (5.5). The `CatalogDbFirstRunTest` cases still show it, order included.
